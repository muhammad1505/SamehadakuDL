package app.samehadaku.dl.data.update

import java.util.concurrent.TimeUnit

/**
 * Rate limit for the automatic release lookup on app resume.
 *
 * A successful lookup is cached for a few hours. A failed lookup (usually the
 * device is offline) still stores its attempt time with a shorter cooldown, so
 * returning to the app does not repeat the same failing request on every resume
 * while still allowing a quick retry once the connection comes back.
 */
internal object UpdateCheckPolicy {
    val LOOKUP_INTERVAL_MS: Long = TimeUnit.HOURS.toMillis(3)
    val FAILURE_RETRY_MS: Long = TimeUnit.MINUTES.toMillis(15)

    fun shouldLookup(
        now: Long,
        lastSuccessAt: Long,
        lastFailureAt: Long,
    ): Boolean {
        val lastAttempt = maxOf(lastSuccessAt, lastFailureAt)
        if (lastAttempt <= 0L) return true
        val cooldown = if (lastFailureAt > lastSuccessAt) {
            FAILURE_RETRY_MS
        } else {
            LOOKUP_INTERVAL_MS
        }
        // A backwards clock also fails this comparison, preventing a burst of
        // requests after the device time changes.
        return now - lastAttempt >= cooldown
    }
}
