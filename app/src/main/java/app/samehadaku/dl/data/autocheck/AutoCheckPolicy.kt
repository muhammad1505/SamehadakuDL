package app.samehadaku.dl.data.autocheck

import java.util.concurrent.TimeUnit

/** WorkManager refuses periodic work shorter than 15 minutes. */
internal const val MIN_AUTO_CHECK_MINUTES = 15

/**
 * Whether the resume safety net should enqueue a one-off check.
 *
 * Kept free of Android classes so the boundary cases can be unit tested. A
 * zero timestamp means the app has never checked; a clock that moved backwards
 * is treated as "not due" instead of starting an endless retry.
 */
internal fun isAutoCheckDue(
    lastCheckAt: Long,
    now: Long,
    intervalMinutes: Int,
): Boolean {
    if (lastCheckAt <= 0L) return true
    val interval = TimeUnit.MINUTES.toMillis(
        intervalMinutes.coerceAtLeast(MIN_AUTO_CHECK_MINUTES).toLong(),
    )
    return now - lastCheckAt >= interval
}

/** Upper bound for the pause after repeated failures: six hours. */
internal const val MAX_AUTO_CHECK_BACKOFF_MINUTES = 6 * 60

/**
 * How long automatic checks stay parked after [streak] consecutive failures.
 *
 * One failure waits half an hour, then the wait doubles up to the six hour cap.
 * A single success clears the streak, so a short outage never pushes the next
 * check far away once the site answers again.
 */
internal fun autoCheckBackoffMinutes(streak: Int): Long {
    if (streak <= 0) return 0L
    val minutes = 30L shl (streak - 1).coerceAtMost(4)
    return minutes.coerceAtMost(MAX_AUTO_CHECK_BACKOFF_MINUTES.toLong())
}

/** Whether the automatic check is still parked after earlier failures. */
internal fun isAutoCheckDeferred(now: Long, deferUntil: Long): Boolean =
    deferUntil > 0L && now < deferUntil
