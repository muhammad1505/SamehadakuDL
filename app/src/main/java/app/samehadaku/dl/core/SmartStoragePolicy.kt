package app.samehadaku.dl.core

/**
 * Pure rules for Smart Storage. Keeping them here makes the risky parts (when an
 * episode counts as watched and when a file may be deleted) testable without
 * Android, a DataStore or a real file.
 */
object SmartStoragePolicy {

    /**
     * Grace periods offered in Settings, in minutes. Short options let a watched
     * episode be reclaimed the same day; the default stays three days.
     */
    val graceMinuteOptions = listOf(60, 360, 720, 1440, 4320, 10080, 20160)
    const val defaultGraceMinutes = 4320

    /** Storage caps in GB; 0 disables the cap. */
    val storageLimitOptions = listOf(0, 5, 10, 20)
    const val defaultStorageLimitGb = 0

    /**
     * External players only give us wall-clock time, so a sitting that covers at
     * least 80% of the duration is treated as an estimate for manual
     * confirmation. One sitting longer than 300% of the duration is discarded
     * as unreliable (the player was probably left open or paused).
     */
    const val minWatchRatio = 0.8
    const val maxWatchRatio = 3.0

    /** Completion threshold reported by the internal Media3 player. */
    const val internalWatchRatio = 0.9

    private const val minuteMillis = 60L * 1000L

    fun normalizeGraceMinutes(minutes: Int): Int {
        val candidate = minutes.coerceAtLeast(1)
        return graceMinuteOptions.minByOrNull { option ->
            kotlin.math.abs(option - candidate)
        } ?: defaultGraceMinutes
    }

    /** Human label for one grace option, e.g. `1 jam`, `12 jam`, `3 hari`. */
    fun graceLabel(minutes: Int): String {
        val value = normalizeGraceMinutes(minutes)
        return when {
            value < 60 -> "$value menit"
            value % 1440 == 0 -> "${value / 1440} hari"
            else -> "${value / 60} jam"
        }
    }

    fun normalizeStorageLimitGb(gigabytes: Int): Int {
        val candidate = gigabytes.coerceAtLeast(0)
        return storageLimitOptions.minByOrNull { option ->
            kotlin.math.abs(option - candidate)
        } ?: defaultStorageLimitGb
    }

    /** Bytes to reclaim when the watched markers exceed an optional size cap. */
    fun excessBytes(totalBytes: Long, limitGb: Int): Long {
        val limit = normalizeStorageLimitGb(limitGb)
        if (limit <= 0 || totalBytes <= 0L) return 0L
        val limitBytes = limit.toLong() * 1024L * 1024L * 1024L
        return (totalBytes - limitBytes).coerceAtLeast(0L)
    }

    /** Whether the grace period since the watched marker has fully elapsed. */
    fun isDue(watchedAt: Long, now: Long, graceMinutes: Int): Boolean {
        if (watchedAt <= 0L || now < watchedAt) return false
        val graceMillis = normalizeGraceMinutes(graceMinutes).toLong() * minuteMillis
        return now - watchedAt >= graceMillis
    }

    /**
     * Automatic cleanup waits for the grace period, but an explicit user action
     * may delete a watched episode immediately. Invalid or future markers stay
     * protected even when the user asks for immediate cleanup.
     */
    fun shouldDelete(
        watchedAt: Long,
        now: Long,
        graceMinutes: Int,
        ignoreGrace: Boolean = false,
    ): Boolean {
        if (watchedAt <= 0L || now < watchedAt) return false
        return ignoreGrace || isDue(watchedAt, now, graceMinutes)
    }

    /**
     * Time from one sitting that may be credited. A sitting far longer than the
     * video is more likely a paused or abandoned player than real watching, so
     * it counts as zero instead of becoming a false marker.
     */
    fun usableSessionMs(sessionMs: Long, durationMs: Long): Long {
        if (sessionMs <= 0L || durationMs <= 0L) return 0L
        val ceiling = (durationMs * maxWatchRatio).toLong()
        return if (sessionMs > ceiling) 0L else sessionMs
    }

    /** Accumulated estimate, not one wall-clock span, reaches the external target. */
    fun countsAsWatched(watchedMs: Long, durationMs: Long): Boolean {
        if (watchedMs <= 0L || durationMs <= 0L) return false
        return watchedMs >= durationMs * minWatchRatio
    }

    /** True when the internal player reached the real completion threshold. */
    fun countsAsInternalWatched(positionMs: Long, durationMs: Long): Boolean {
        if (positionMs <= 0L || durationMs <= 0L) return false
        return positionMs >= durationMs * internalWatchRatio
    }

    /**
     * Position that is safe to resume from. When the duration is known, positions
     * at or beyond the completion threshold (or past the end) are rejected so a
     * stale or mismatched save can never mark a freshly opened file watched.
     */
    fun resumablePositionMs(positionMs: Long, durationMs: Long): Long {
        if (positionMs <= 0L) return 0L
        if (durationMs <= 0L) return positionMs
        if (positionMs >= durationMs) return 0L
        if (countsAsInternalWatched(positionMs, durationMs)) return 0L
        return positionMs
    }

    /** Timestamp at which a watched marker becomes eligible for cleanup. */
    fun dueAt(watchedAt: Long, graceMinutes: Int): Long {
        if (watchedAt <= 0L) return 0L
        return watchedAt + normalizeGraceMinutes(graceMinutes).toLong() * minuteMillis
    }

    /**
     * A recorded size is required so a file can be compared byte-for-byte before
     * it is deleted. Unknown or zero-sized files stay watched but are never
     * removed automatically.
     */
    fun hasUsableSize(recordedSize: Long): Boolean = recordedSize > 0L

    /** Safe folder name used by both the download writer and the watched store. */
    fun normalizeFolder(folderName: String): String =
        UrlUtils.fileNameSafe(folderName).ifBlank { "SaKura" }

    /** Stable identity for one downloaded file; used by the UI and the store. */
    fun key(folderName: String, fileName: String): String =
        "${normalizeFolder(folderName)}\u0000$fileName"

    /**
     * Names generated by [app.samehadaku.dl.data.download.Downloader]: the current
     * `<Judul Anime> Episode <n>.<ext>` and the old
     * `<episodeSlug>_<FORMAT>_<resolution>.<ext>`.
     * The patterns are intentionally strict: they only recognize downloads that
     * predate the provenance registry, never arbitrary user videos.
     */
    private val downloadNamePatterns = listOf(
        Regex(
            "^.+[ _-]episode[ _-]?\\d{1,4}\\." +
                "(?:mkv|mp4|webm|avi|mov|m4v|ts)$",
            RegexOption.IGNORE_CASE,
        ),
        Regex(
            "^.+_(?:MKV|MP4|X265)_(?:360p|480p|720p|1080p|HD)\\." +
                "(?:mkv|mp4|webm|avi|mov|m4v|ts)$",
            RegexOption.IGNORE_CASE,
        ),
    )

    /** True when the name matches the file name this app's downloader generates. */
    fun looksLikeAppDownloadName(fileName: String): Boolean {
        val name = fileName.trim()
        return EpisodeFiles.isVideo(name) && downloadNamePatterns.any { it.matches(name) }
    }
}
