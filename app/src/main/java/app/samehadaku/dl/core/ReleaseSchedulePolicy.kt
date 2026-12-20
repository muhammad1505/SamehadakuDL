package app.samehadaku.dl.core

import app.samehadaku.dl.domain.model.ReleaseScheduleItem
import java.util.Calendar

/** Rules for the cached weekly release schedule shown on the Jadwal screen. */
object ReleaseSchedulePolicy {

    /**
     * A cached schedule is shown immediately while a fresh copy is fetched in the
     * background. After a week the data is too old to display without a warning,
     * so it is ignored and the screen waits for the network again.
     */
    const val cacheMaxAgeMs = 7L * 24L * 60L * 60L * 1000L

    /** Allows for a small clock adjustment between saving and reading the cache. */
    const val clockToleranceMs = 5L * 60L * 1000L

    fun isCacheUsable(savedAt: Long, now: Long): Boolean =
        savedAt > 0L &&
            savedAt <= now + clockToleranceMs &&
            now - savedAt <= cacheMaxAgeMs

    /** Indonesian day name for a timestamp, matching the schedule's day labels. */
    fun dayName(timestampMs: Long): String = when (
        Calendar.getInstance().apply { timeInMillis = timestampMs }.get(Calendar.DAY_OF_WEEK)
    ) {
        Calendar.MONDAY -> "Senin"
        Calendar.TUESDAY -> "Selasa"
        Calendar.WEDNESDAY -> "Rabu"
        Calendar.THURSDAY -> "Kamis"
        Calendar.FRIDAY -> "Jumat"
        Calendar.SATURDAY -> "Sabtu"
        else -> "Minggu"
    }

    /** True when a schedule row airs on the day [nowMillis] falls on. */
    fun isToday(day: String, nowMillis: Long = System.currentTimeMillis()): Boolean =
        day.equals(dayName(nowMillis), ignoreCase = true)

    /**
     * Today's rows from one or several sites, with the same anime listed on
     * both sites shown only once. The first entry wins.
     */
    fun today(
        items: List<ReleaseScheduleItem>,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<ReleaseScheduleItem> = items
        .filter { item -> isToday(item.day, nowMillis) }
        .distinctBy { item ->
            Names.normalizedAnimeKey(item.title).ifBlank { item.title.lowercase() }
        }
}
