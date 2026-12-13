package app.samehadaku.dl.data.autocheck

import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.delay

/**
 * Process-wide guard so the periodic worker and the one-off "check now" worker
 * never hit the site at the same time.
 *
 * WorkManager treats the periodic and one-time unique works as separate chains,
 * so the operating system is free to run both. When that happened, the log showed
 * two simultaneous "Detect episodes" waves and the followers were checked twice.
 * The second worker now exits immediately; the run that is already in progress
 * updates the timestamp and posts the notifications.
 */
internal object AutoCheckGate {

    private val running = AtomicBoolean(false)

    val isRunning: Boolean get() = running.get()

    fun tryEnter(): Boolean = running.compareAndSet(false, true)

    fun exit() {
        running.set(false)
    }

    /**
     * Waits until the running check releases the gate, or [timeoutMillis] passes.
     * Pull-to-refresh uses this so it can continue once the background check
     * ends instead of failing at once with "Pemeriksaan lain sedang berjalan".
     */
    suspend fun awaitIdle(timeoutMillis: Long): Boolean {
        require(timeoutMillis >= 0L) { "timeoutMillis must not be negative" }
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (running.get()) {
            val remaining = deadline - System.currentTimeMillis()
            if (remaining <= 0L) return false
            delay(minOf(POLL_MILLIS, remaining))
        }
        return true
    }

    private const val POLL_MILLIS = 250L
}
