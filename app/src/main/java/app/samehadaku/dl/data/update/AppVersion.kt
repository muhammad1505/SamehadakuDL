package app.samehadaku.dl.data.update

/** One published release, prepared for the in-app updater. */
data class AppRelease(
    val version: String,
    val title: String,
    val notes: List<String>,
    val apkUrl: String,
    val apkSize: Long,
    val checksumsUrl: String?,
)

/**
 * Version comparison for tags such as `v2.7.19` and `BuildConfig.VERSION_NAME`.
 *
 * Only the leading numeric parts matter; any suffix is ignored so a tag like
 * `v2.7.19-beta` never outranks the plain numeric build it was cut from. Kept
 * free of Android and network classes so the tricky boundaries are unit tested.
 */
object AppVersion {

    /** `"v2.7.19"` and `"2.7.19"` both become `"2.7.19"`; null when unparsable. */
    fun normalize(raw: String): String? {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
        return Regex("^(\\d+(?:\\.\\d+)*)").find(cleaned)?.value
    }

    fun parts(raw: String): List<Int> =
        normalize(raw)?.split('.')?.mapNotNull { part -> part.toIntOrNull() }.orEmpty()

    /** Negative when [left] is older, 0 when equal, positive when newer. */
    fun compare(left: String, right: String): Int {
        val leftParts = parts(left)
        val rightParts = parts(right)
        val size = maxOf(leftParts.size, rightParts.size)
        for (index in 0 until size) {
            val difference =
                (leftParts.getOrNull(index) ?: 0) - (rightParts.getOrNull(index) ?: 0)
            if (difference != 0) return difference
        }
        return 0
    }

    fun isNewer(candidate: String, current: String): Boolean =
        parts(candidate).isNotEmpty() && compare(candidate, current) > 0
}
