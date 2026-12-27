package app.samehadaku.dl.data.download

import app.samehadaku.dl.data.network.HttpClientFactory
import app.samehadaku.dl.domain.model.Host
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import timber.log.Timber

/** One byte range of a file, downloaded over its own connection. */
data class Segment(val start: Long, val endInclusive: Long) {
    val length: Long get() = endInclusive - start + 1L
}

/**
 * Splits [totalBytes] into at most [connections] contiguous ranges covering the file
 * exactly once. Files too small for the requested connection count collapse into a
 * single range, so a short clip never opens needless sockets.
 */
fun planSegments(
    totalBytes: Long,
    connections: Int,
    minChunkBytes: Long = MIN_TURBO_CHUNK_BYTES,
): List<Segment> {
    if (totalBytes <= 0L) return emptyList()
    val requested = connections.coerceIn(1, MAX_TURBO_CONNECTIONS)
    if (requested <= 1) return listOf(Segment(0L, totalBytes - 1L))
    val evenChunk = totalBytes / requested
    if (evenChunk < minChunkBytes) {
        val bySize = (totalBytes / minChunkBytes).toInt().coerceIn(1, requested)
        return splitEvenly(totalBytes, bySize)
    }
    return splitEvenly(totalBytes, requested)
}

private fun splitEvenly(totalBytes: Long, count: Int): List<Segment> {
    val chunk = totalBytes / count
    val segments = ArrayList<Segment>(count)
    var start = 0L
    for (index in 0 until count) {
        val endExclusive = if (index == count - 1) totalBytes else start + chunk
        if (endExclusive > start) segments += Segment(start, endExclusive - 1L)
        start = endExclusive
    }
    return segments
}

/** Size and validators returned by a one-byte range probe. */
data class TurboProbe(
    val totalBytes: Long,
    val etag: String?,
    val lastModified: String?,
)

sealed interface TurboResult {
    data object Done : TurboResult
    /** The server cannot serve ranges (or the file changed); discard the part. */
    data object Unsupported : TurboResult
    /** Network stopped mid-transfer; the part and segment progress stay for resume. */
    data class Interrupted(val reason: String) : TurboResult
}

/**
 * Downloads one file over several byte ranges at once.
 *
 * A single TCP connection rarely saturates a modern mobile link, so a large episode
 * is fetched as up to [MAX_TURBO_CONNECTIONS] parallel ranges and written into the
 * same `.part` file at fixed offsets. Segment progress is stored in the sidecar
 * metadata; a paused or killed download resumes only the missing bytes instead of
 * trusting the preallocated file length.
 */
@Singleton
class TurboDownloader @Inject constructor(
    private val clients: HttpClientFactory,
) {

    /** Total size when the host honours byte ranges, otherwise null. */
    suspend fun probe(url: String, headers: Map<String, String>): TurboProbe? =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(url)
                .apply { headers.forEach { (name, value) -> header(name, value) } }
                .header("Range", "bytes=0-0")
                .build()
            val call = clients.downloadClient.newCall(request)
            val watcher = cancelCallOnCancellation(call)
            try {
                call.execute().use { response ->
                    if (response.code != 206) {
                        Timber.i("Turbo dilewati: HTTP %d untuk %s", response.code, url)
                        return@withContext null
                    }
                    val range = parseContentRange(response.header("Content-Range"))
                    val total = range?.takeIf { it.start == 0L }
                        ?.totalBytes
                        ?.takeIf { it > 0L }
                    if (total == null) {
                        Timber.i("Turbo dilewati: Content-Range tidak valid untuk %s", url)
                        return@withContext null
                    }
                    TurboProbe(
                        totalBytes = total,
                        etag = response.header("ETag"),
                        lastModified = response.header("Last-Modified"),
                    )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Timber.w(error, "Probe turbo gagal untuk %s", url)
                null
            } finally {
                watcher.cancel()
            }
        }

    /**
     * Fetches the remaining ranges of [meta] into [partFile]. Progress is persisted
     * to the sidecar as segments advance, so the same call after pause/resume skips
     * finished ranges and never exposes a preallocated but empty file as complete.
     */
    suspend fun download(
        url: String,
        headers: Map<String, String>,
        partFile: File,
        meta: PartialDownloadMeta,
        connections: Int,
        host: Host,
        fileName: String,
        listener: DownloadProgressListener,
    ): TurboResult = withContext(Dispatchers.IO) {
        val totalBytes = meta.totalBytes
        // A preallocated `.part` can end up shorter than the file after a kill or a
        // filesystem hiccup. Segment progress recorded before that cannot be trusted:
        // extending the file would leave holes that look like finished ranges.
        val hasRecordedProgress = meta.segments.any { it.written > 0L }
        val fileIntact = if (!hasRecordedProgress) {
            true
        } else {
            partFile.isFile && partFile.length() >= totalBytes
        }
        val segments = if (fileIntact &&
            PartialDownloads.segmentsCover(meta.segments, totalBytes) &&
            meta.segments.size > 1
        ) {
            meta.segments
        } else {
            planSegments(totalBytes, connections)
                .map { PartialSegment(it.start, it.endInclusive, 0L) }
        }
        if (segments.size <= 1) return@withContext TurboResult.Unsupported

        partFile.parentFile?.mkdirs()
        try {
            RandomAccessFile(partFile, "rw").use { file ->
                if (file.length() != totalBytes) file.setLength(totalBytes)
            }
        } catch (error: Exception) {
            Timber.w(error, "Tidak dapat menyiapkan file turbo %s", fileName)
            return@withContext TurboResult.Unsupported
        }

        val lock = Any()
        val progress = LongArray(segments.size) { segments[it].written.coerceIn(0L, segments[it].length) }

        fun snapshot(): PartialDownloadMeta = synchronized(lock) {
            PartialDownloadMeta(
                sourceId = meta.sourceId,
                totalBytes = totalBytes,
                encrypted = false,
                turbo = true,
                etag = meta.etag,
                lastModified = meta.lastModified,
                segments = segments.mapIndexed { index, segment ->
                    segment.copy(written = progress[index].coerceIn(0L, segment.length))
                },
            )
        }

        fun persist() {
            synchronized(lock) {
                PartialDownloads.save(partFile, snapshot())
            }
        }

        persist()
        val downloaded = AtomicLong(progress.sum())
        var unsupported = false
        var interruptedReason: String? = null

        try {
            coroutineScope {
                val reporter = launch {
                    var lastBytes = downloaded.get()
                    var lastAt = System.currentTimeMillis()
                    while (isActive) {
                        delay(PROGRESS_INTERVAL_MS)
                        persist()
                        val current = downloaded.get()
                        val now = System.currentTimeMillis()
                        val elapsed = (now - lastAt).coerceAtLeast(1L)
                        val speed = ((current - lastBytes) * 1000L / elapsed).coerceAtLeast(0L)
                        listener.onProgress(
                            DownloadProgress(current, totalBytes, speed, host, fileName),
                        )
                        lastBytes = current
                        lastAt = now
                    }
                }
                try {
                    segments.mapIndexed { index, segment ->
                        async {
                            fetchSegment(
                                url = url,
                                headers = headers,
                                partFile = partFile,
                                segment = segment,
                                progress = progress,
                                lock = lock,
                                index = index,
                                totalBytes = totalBytes,
                                meta = meta,
                            ) { bytes ->
                                downloaded.addAndGet(bytes)
                            }
                        }
                    }.awaitAll()
                } finally {
                    reporter.cancel()
                }
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (unsupportedError: RangeUnsupportedException) {
            Timber.i(
                "Unduhan turbo tidak didukung untuk %s: %s",
                fileName,
                unsupportedError.message,
            )
            unsupported = true
        } catch (changed: SourceChangedException) {
            Timber.i("Sumber turbo berubah untuk %s: %s", fileName, changed.message)
            unsupported = true
        } catch (error: Exception) {
            Timber.w(error, "Unduhan turbo terputus untuk %s", fileName)
            interruptedReason = error.message ?: "koneksi terputus"
        } finally {
            persist()
        }

        if (unsupported) return@withContext TurboResult.Unsupported
        val complete = synchronized(lock) {
            segments.indices.all { index -> progress[index] >= segments[index].length }
        }
        if (!complete) {
            return@withContext TurboResult.Interrupted(
                interruptedReason ?: "Unduhan turbo belum selesai",
            )
        }
        runCatching {
            RandomAccessFile(partFile, "rw").use { it.fd.sync() }
        }
        listener.onProgress(DownloadProgress(totalBytes, totalBytes, 0L, host, fileName))
        return@withContext TurboResult.Done
    }

    private suspend fun fetchSegment(
        url: String,
        headers: Map<String, String>,
        partFile: File,
        segment: PartialSegment,
        progress: LongArray,
        lock: Any,
        index: Int,
        totalBytes: Long,
        meta: PartialDownloadMeta,
        onBytes: (Long) -> Unit,
    ) {
        var written = synchronized(lock) { progress[index] }
            .coerceIn(0L, segment.length)
        var failures = 0
        var lastError: Exception? = null

        while (written < segment.length) {
            val start = segment.start + written
            val request = Request.Builder()
                .url(url)
                .apply { headers.forEach { (name, value) -> header(name, value) } }
                .header("Range", "bytes=$start-${segment.endInclusive}")
                .build()
            val call = clients.downloadClient.newCall(request)
            val watcher = cancelCallOnCancellation(call)
            try {
                call.execute().use { response ->
                    if (response.code != 206) {
                        if (response.code == 200 || response.code == 416 ||
                            response.code == 404 || response.code == 410 ||
                            response.code == 451
                        ) {
                            throw RangeUnsupportedException(
                                "Host menolak rentang byte (HTTP ${response.code})",
                            )
                        }
                        throw IOException("HTTP ${response.code}")
                    }
                    val range = parseContentRange(response.header("Content-Range"))
                        ?: throw SourceChangedException("Content-Range tidak valid")
                    if (range.start != start) {
                        throw SourceChangedException("Rentang byte tidak cocok")
                    }
                    if (range.totalBytes == null || range.totalBytes != totalBytes) {
                        throw SourceChangedException("Ukuran file di server berubah")
                    }
                    if (range.endInclusive > segment.endInclusive ||
                        range.endInclusive < range.start
                    ) {
                        throw SourceChangedException("Rentang byte di luar segmen")
                    }
                    if (!meta.validatorsMatch(
                            response.header("ETag"),
                            response.header("Last-Modified"),
                        )
                    ) {
                        throw SourceChangedException("File di server berubah")
                    }
                    val body = response.body ?: throw IOException("Respons kosong dari host")
                    val expectedBytes = range.endInclusive - range.start + 1L
                    var received = 0L
                    body.byteStream().use { input ->
                        RandomAccessFile(partFile, "rw").use { file ->
                            file.seek(start)
                            val buffer = ByteArray(BUFFER_SIZE)
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = input.read(buffer)
                                if (read == -1) break
                                if (written + read > segment.length) {
                                    throw SourceChangedException("Data melebihi rentang byte")
                                }
                                file.write(buffer, 0, read)
                                written += read
                                received += read
                                synchronized(lock) { progress[index] = written }
                                onBytes(read.toLong())
                            }
                            if (written >= segment.length) {
                                runCatching { file.fd.sync() }
                            }
                        }
                    }
                    if (received != expectedBytes) {
                        throw IOException("Segmen terputus sebelum selesai")
                    }
                }
                if (written >= segment.length) return
                // A valid 206 that covered fewer bytes than requested still made
                // progress; ask for the rest right away without spending a retry.
                failures = 0
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (unsupported: RangeUnsupportedException) {
                throw unsupported
            } catch (changed: SourceChangedException) {
                throw changed
            } catch (error: Exception) {
                currentCoroutineContext().ensureActive()
                lastError = error
                failures++
                Timber.w(
                    error,
                    "Segmen %d-%d gagal pada percobaan %d",
                    segment.start,
                    segment.endInclusive,
                    failures,
                )
                if (failures >= SEGMENT_ATTEMPTS) {
                    throw IOException(
                        lastError?.message ?: "Segmen tidak dapat diunduh",
                        lastError,
                    )
                }
                delay(RETRY_DELAY_MS)
            } finally {
                watcher.cancel()
            }
        }
    }

    private class RangeUnsupportedException(message: String) : Exception(message)
    private class SourceChangedException(message: String) : Exception(message)

    private companion object {
        const val SEGMENT_ATTEMPTS = 3
        const val RETRY_DELAY_MS = 400L
        const val BUFFER_SIZE = 64 * 1024
        const val PROGRESS_INTERVAL_MS = 500L
    }
}

/** Range below this size is not worth its connection. */
const val MIN_TURBO_CHUNK_BYTES: Long = 4L * 1024 * 1024

/** Upper bound on simultaneous connections for one file. */
const val MAX_TURBO_CONNECTIONS: Int = 6

/** Connections used when the turbo option is enabled. */
const val TURBO_CONNECTIONS: Int = 4

/** Files smaller than this are left to the ordinary one-connection path. */
const val MIN_TURBO_TOTAL_BYTES: Long = 8L * 1024 * 1024
