package app.samehadaku.dl.core

import java.math.BigDecimal
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Episode numbers can be fractional (`12.5` specials). They are kept as Double so
 * `12` and `12.5` stay distinct, but the UI, file names and old integer JSON still
 * need the shortest whole-number form.
 */
object EpisodeNumbers {

    const val MAX_TRACKED = 5000.0

    fun format(value: Double): String {
        if (!value.isFinite()) return "0"
        if (value == floor(value) && kotlin.math.abs(value) <= Long.MAX_VALUE.toDouble()) {
            return value.toLong().toString()
        }
        return runCatching {
            BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
        }.getOrDefault(value.toString())
    }

    /** Accepts a plain number with `.` or `,` as decimal separator. */
    fun parse(raw: String?): Double? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        return text.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    /** Every episode number through [last] for legacy records that only saved one number. */
    fun through(last: Double): Set<Double> {
        if (!last.isFinite() || last <= 0.0) return emptySet()
        val whole = floor(last).toInt().coerceIn(0, MAX_TRACKED.toInt())
        val result = LinkedHashSet<Double>()
        for (number in 1..whole) result += number.toDouble()
        if (last > whole && last <= MAX_TRACKED) result += last
        return result
    }

    fun missingWholeNumbers(
        first: Double,
        last: Double,
        known: Set<Double>,
        limit: Int = Int.MAX_VALUE,
    ): List<Double> {
        val start = ceil(first).toInt().coerceAtLeast(1)
        val end = floor(last).toInt()
        if (start > end) return emptyList()
        val result = mutableListOf<Double>()
        for (number in start..end) {
            val value = number.toDouble()
            if (value !in known) {
                result += value
                if (result.size >= limit) break
            }
        }
        return result
    }
}
