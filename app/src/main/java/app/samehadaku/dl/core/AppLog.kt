package app.samehadaku.dl.core

import android.content.Context
import android.util.Log
import java.io.File
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber

/**
 * In-app diagnostic log. Timber forwards every decision made by the downloader here,
 * and the settings screen can show or share it without requiring a computer.
 *
 * Only the most recent lines are kept, bounded by both line count and total text
 * size so a burst of stack traces cannot hold megabytes in memory. The file is the
 * source used after a restart, so a problem that happened just before the app was
 * closed is still reportable.
 */
object AppLog {

    private const val MAX_ENTRIES = 1_200
    private const val MAX_IN_MEMORY_CHARS = 256 * 1024
    private const val MAX_LINE_CHARS = 12_000
    private const val MAX_FILE_BYTES = 512 * 1024L

    private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    private val _lines = MutableStateFlow<List<String>>(emptyList())
    val lines: StateFlow<List<String>> = _lines.asStateFlow()

    private val writeLock = Any()
    private val writer = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "app-log-writer").apply { isDaemon = true }
    }

    @Volatile
    private var file: File? = null

    /** Recorded order, so an async snapshot rewrite does not duplicate newer lines. */
    private var sequence = 0L
    private var memorySequence = 0L
    private var writtenSequence = 0L

    fun init(context: Context) {
        if (file != null) return
        val target = File(context.filesDir, "samehadaku.log")
        val restored = runCatching {
            if (target.exists()) target.readLines() else emptyList()
        }.getOrDefault(emptyList())
        synchronized(this) {
            if (file != null) return
            file = target
            _lines.value = trimLines(restored)
        }
    }

    fun clear() {
        synchronized(this) {
            val clearedUpTo = sequence
            _lines.value = emptyList()
            memorySequence = clearedUpTo
            val target = file ?: return
            // Run on the same writer so an older queued append cannot reappear
            // after the clear completes.
            writer.execute {
                synchronized(writeLock) {
                    writtenSequence = maxOf(writtenSequence, clearedUpTo)
                    runCatching { target.writeText("") }
                }
            }
        }
    }

    fun text(): String = _lines.value.joinToString("\n")

    fun record(priority: Int, tag: String?, message: String?, throwable: Throwable?) {
        val line = formatLine(priority, tag, message, throwable) ?: return
        synchronized(this) {
            val seq = ++sequence
            memorySequence = seq
            _lines.value = trimLines(_lines.value + line)
            val target = file ?: return
            writer.execute {
                synchronized(writeLock) {
                    if (seq > writtenSequence) {
                        runCatching { writeLine(target, line, seq) }
                    }
                }
            }
        }
    }

    /**
     * Fatal crashes never reach Timber, so a report used to leave no trace in the
     * in-app log. Writing the throwable before the process dies keeps the cause
     * available the next time the app opens.
     */
    fun installCrashHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { recordFatal(thread, throwable) }
            if (previous != null) previous.uncaughtException(thread, throwable) else throw throwable
        }
    }

    private fun recordFatal(thread: Thread, throwable: Throwable) {
        val line = formatLine(Log.ERROR, "Crash", "Thread ${thread.name}", throwable) ?: return
        var seq = 0L
        val target = synchronized(this) {
            seq = ++sequence
            memorySequence = seq
            _lines.value = trimLines(_lines.value + line)
            file
        } ?: return
        // The process is about to die, so this write cannot wait in the queue.
        synchronized(writeLock) {
            runCatching { writeLine(target, line, seq) }
        }
    }

    private fun formatLine(
        priority: Int,
        tag: String?,
        message: String?,
        throwable: Throwable?,
    ): String? {
        val body = buildString {
            if (!message.isNullOrBlank()) append(message)
            if (throwable != null) {
                if (isNotEmpty()) append('\n')
                val dnsFailure = throwable.dnsFailure()
                if (dnsFailure != null) {
                    // DNS outages repeat for every mirror and every subscription.
                    // One concise cause is enough; a stack trace would evict the
                    // more useful entries from the in-app log.
                    append("DNS: ${dnsFailure.message ?: "host tidak dapat ditemukan"}")
                } else {
                    append(Log.getStackTraceString(throwable).trimEnd())
                }
            }
        }
        if (body.isBlank()) return null
        val timestamp = synchronized(timeFormat) { timeFormat.format(Date()) }
        val line = "$timestamp ${priorityLabel(priority)}/${tag ?: "App"}: $body"
        return if (line.length > MAX_LINE_CHARS) {
            line.take(MAX_LINE_CHARS) + "…"
        } else {
            line
        }
    }

    private fun trimLines(input: List<String>): List<String> {
        if (input.isEmpty()) return emptyList()
        val kept = ArrayList<String>(minOf(input.size, MAX_ENTRIES))
        var chars = 0
        for (index in input.indices.reversed()) {
            if (kept.size >= MAX_ENTRIES) break
            val line = input[index]
            val cost = line.length + 1
            if (kept.isNotEmpty() && chars + cost > MAX_IN_MEMORY_CHARS) break
            chars += cost
            kept.add(line)
        }
        kept.reverse()
        return kept
    }

    /** Caller holds [writeLock]. */
    private fun writeLine(target: File, line: String, seq: Long) {
        if (!target.exists() || target.length() + line.length >= MAX_FILE_BYTES) {
            val (snapshot, snapshotSeq) = synchronized(this) {
                _lines.value to memorySequence
            }
            target.writeText(if (snapshot.isEmpty()) "" else snapshot.joinToString("\n") + "\n")
            writtenSequence = maxOf(writtenSequence, snapshotSeq)
        } else {
            target.appendText(line + "\n")
            writtenSequence = maxOf(writtenSequence, seq)
        }
    }

    private fun Throwable.dnsFailure(): UnknownHostException? =
        generateSequence(this) { it.cause }
            .filterIsInstance<UnknownHostException>()
            .firstOrNull()

    private fun priorityLabel(priority: Int): String = when (priority) {
        Log.VERBOSE -> "V"
        Log.DEBUG -> "D"
        Log.INFO -> "I"
        Log.WARN -> "W"
        Log.ERROR -> "E"
        else -> "?"
    }

    /** Timber tree that keeps every log line available inside the app. */
    class Tree : Timber.Tree() {
        override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
            record(priority, tag, message, t)
        }
    }
}
