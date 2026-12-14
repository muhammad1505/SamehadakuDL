package app.samehadaku.dl.core

import java.time.Instant
import java.time.ZoneId

/**
 * Rate limit for the voluntary Saweria prompt.
 *
 * The reminder is deliberately capped so it cannot turn into a nag: at most
 * [MAX_PER_DAY] prompts per local calendar day, separated by [MIN_GAP_MS].
 * The day boundary follows the device time zone rather than UTC so the count
 * resets at local midnight.
 */
object SupportReminderPolicy {
    const val MAX_PER_DAY = 3

    /** Four hours between prompts, so three prompts span a waking day. */
    const val MIN_GAP_MS = 4L * 60L * 60L * 1000L

    fun localDay(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate().toEpochDay()

    fun shouldShow(
        nowMillis: Long,
        lastShownAt: Long,
        lastShownDay: Long,
        shownCount: Int,
        today: Long,
    ): Boolean {
        if (nowMillis <= 0L) return false
        val shownToday = if (lastShownDay == today) shownCount.coerceAtLeast(0) else 0
        if (shownToday >= MAX_PER_DAY) return false
        if (lastShownAt <= 0L) return true
        // A backwards clock also fails this check, which prevents a burst of
        // prompts after the user changes the device time.
        return nowMillis - lastShownAt >= MIN_GAP_MS
    }
}
