package app.samehadaku.dl.data.download

/** When downloads may run. Unmetered networks (normally Wi-Fi) are always allowed. */
enum class DownloadRule(val label: String, private val mobileHours: IntRange) {
    ANY("Bebas", 0..23),
    WIFI_ONLY("Wi-Fi", IntRange.EMPTY),
    NIGHT_00_06("00–06", 0..5),
    NIGHT_01_06("01–06", 1..5),
    ;

    fun allows(unmetered: Boolean, hour: Int): Boolean = unmetered || hour in mobileHours

    companion object {
        fun fromName(name: String?): DownloadRule = entries.firstOrNull { it.name == name } ?: ANY
    }
}
