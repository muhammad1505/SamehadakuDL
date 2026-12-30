package app.samehadaku.dl.data.settings

import app.samehadaku.dl.data.download.DownloadRule
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.samehadaku.dl.core.HistoryRetention
import app.samehadaku.dl.core.SupportReminderPolicy
import app.samehadaku.dl.domain.model.Host
import app.samehadaku.dl.domain.model.QualityPreference
import app.samehadaku.dl.domain.model.VideoFormat
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {

    val recentUrls: Flow<List<String>> = dataStore.data.map { preferences ->
        parseRecentUrls(preferences[KEY_RECENT_URLS])
    }

    val lastSeenVersion: Flow<String?> = dataStore.data.map { preferences ->
        preferences[KEY_LAST_SEEN_VERSION]
    }

    val concurrency: Flow<Int> = dataStore.data.map { preferences ->
        (preferences[KEY_CONCURRENCY] ?: 1).coerceIn(1, 3)
    }

    /**
     * Lets a download use the closest available quality when the exact saved
     * format/resolution is not uploaded yet. On by default so followed anime keep
     * downloading even when the uploader changes format between episodes.
     */
    val qualityDowngrade: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[KEY_QUALITY_DOWNGRADE] ?: true
    }

    val downloadTreeUri: Flow<String?> = dataStore.data.map { preferences ->
        preferences[KEY_DOWNLOAD_TREE_URI]
    }

    /** Last quality the user downloaded with; reused on the next download/continue. */
    val qualityPreference: Flow<QualityPreference?> = dataStore.data.map { preferences ->
        parseQualityPreference(preferences[KEY_QUALITY_PREFERENCE])
    }

    /** Periodic background check of followed anime; on by default. */
    val autoCheckEnabled: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[KEY_AUTO_CHECK_ENABLED] ?: true
    }

    /**
     * How often followed anime are checked, in minutes. Reads the old hours key for
     * installs that still have a value from before the interval could go below 1 hour.
     */
    val autoCheckIntervalMinutes: Flow<Int> = dataStore.data.map { preferences ->
        val stored = preferences[KEY_AUTO_CHECK_INTERVAL_MINUTES]
            ?: preferences[KEY_AUTO_CHECK_INTERVAL_HOURS]?.times(60)
            ?: DEFAULT_AUTO_CHECK_MINUTES
        stored.coerceIn(MIN_AUTO_CHECK_MINUTES, MAX_AUTO_CHECK_MINUTES)
    }

    val lastAutoCheckAt: Flow<Long> = dataStore.data.map { preferences ->
        preferences[KEY_LAST_AUTO_CHECK_AT] ?: 0L
    }

    /**
     * Last check that actually reached the site. [lastAutoCheckAt] also moves
     * when the device is offline or Cloudflare blocks the request, which is the
     * right value for scheduling, but it is not a successful check.
     */
    val lastAutoCheckSuccessAt: Flow<Long> = dataStore.data.map { preferences ->
        preferences[KEY_LAST_AUTO_CHECK_SUCCESS_AT] ?: 0L
    }

    /** Consecutive failed checks; 0 means the last run reached the site. */
    val autoCheckFailureStreak: Flow<Int> = dataStore.data.map { preferences ->
        (preferences[KEY_AUTO_CHECK_FAILURE_STREAK] ?: 0).coerceAtLeast(0)
    }

    /** Epoch millis before which automatic checks stay parked. */
    val autoCheckDeferUntil: Flow<Long> = dataStore.data.map { preferences ->
        preferences[KEY_AUTO_CHECK_DEFER_UNTIL] ?: 0L
    }

    /** Version last announced by the background update check. */
    val updateNotifiedVersion: Flow<String?> = dataStore.data.map { preferences ->
        preferences[KEY_UPDATE_NOTIFIED_VERSION]
    }

    /** Version already shown in the in-app update dialog. */
    val updateShownVersion: Flow<String?> = dataStore.data.map { preferences ->
        preferences[KEY_UPDATE_SHOWN_VERSION]
    }

    /** Last time the updater looked up the newest release on GitHub. */
    val updateLastCheckAt: Flow<Long> = dataStore.data.map { preferences ->
        preferences[KEY_UPDATE_LAST_CHECK_AT] ?: 0L
    }

    /** Last failed automatic update lookup, used for a short retry cooldown. */
    val updateLastFailureAt: Flow<Long> = dataStore.data.map { preferences ->
        preferences[KEY_UPDATE_LAST_FAILURE_AT] ?: 0L
    }

    /** Version the user asked to be reminded about later, and when to do it. */
    val updateSnoozeUntil: Flow<Long> = dataStore.data.map { preferences ->
        preferences[KEY_UPDATE_SNOOZE_UNTIL] ?: 0L
    }

    /** Automatic retry of downloads that failed because a host link was dead. */
    val failedRetryEnabled: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[KEY_FAILED_RETRY_ENABLED] ?: true
    }

    /**
     * Splits one large file across several range connections. Hosts without byte
     * range support are unaffected because downloads fall back to one connection.
     */
    val turboDownloads: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[KEY_TURBO_DOWNLOADS] ?: true
    }

    /**
     * How many days finished downloads stay in the history list; 0 keeps every
     * entry. Only the list is trimmed, downloaded files are never deleted here.
     */
    val downloadRule: Flow<DownloadRule> = dataStore.data.map { preferences ->
        DownloadRule.fromName(preferences[KEY_DOWNLOAD_RULE])
    }

    val historyAutoClearDays: Flow<Int> = dataStore.data.map { preferences ->
        HistoryRetention.normalizedDays(preferences[KEY_HISTORY_AUTO_CLEAR_DAYS] ?: 0)
    }

    /**
     * Drops a row from the history list right after its download finishes. The
     * downloaded file stays untouched; only the list entry is removed.
     */
    val historyClearOnDone: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[KEY_HISTORY_CLEAR_ON_DONE] ?: false
    }

    /** Stops following an anime once every episode is downloaded and cleaned up. */
    val autoUnsubscribeFinished: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[KEY_AUTO_UNSUBSCRIBE_FINISHED] ?: true
    }

    suspend fun addRecentUrl(url: String) {
        val current = recentUrls.first()
        val updated = (listOf(url) + current.filterNot { it.equals(url, ignoreCase = true) })
            .take(MAX_RECENT_URLS)
        val json = JSONArray(updated).toString()
        dataStore.edit { it[KEY_RECENT_URLS] = json }
    }

    suspend fun removeRecentUrl(url: String) {
        val current = recentUrls.first()
        val updated = current.filterNot { it.equals(url, ignoreCase = true) }
        dataStore.edit { it[KEY_RECENT_URLS] = JSONArray(updated).toString() }
    }

    suspend fun clearRecentUrls() {
        dataStore.edit { it.remove(KEY_RECENT_URLS) }
    }

    suspend fun shouldShowChangelog(version: String): Boolean =
        lastSeenVersion.first() != version

    suspend fun markChangelogSeen(version: String) {
        dataStore.edit { it[KEY_LAST_SEEN_VERSION] = version }
    }

    suspend fun setConcurrency(value: Int) {
        dataStore.edit { it[KEY_CONCURRENCY] = value.coerceIn(1, 3) }
    }

    suspend fun setQualityDowngrade(enabled: Boolean) {
        dataStore.edit { it[KEY_QUALITY_DOWNGRADE] = enabled }
    }

    suspend fun setDownloadTreeUri(uri: String?) {
        dataStore.edit { preferences ->
            if (uri == null) {
                preferences.remove(KEY_DOWNLOAD_TREE_URI)
            } else {
                preferences[KEY_DOWNLOAD_TREE_URI] = uri
            }
        }
    }

    suspend fun currentConcurrency(): Int = concurrency.first()

    suspend fun currentQualityDowngrade(): Boolean = qualityDowngrade.first()

    suspend fun currentDownloadTreeUri(): String? = downloadTreeUri.first()

    suspend fun saveQualityPreference(format: VideoFormat, resolution: String, host: Host) {
        val json = JSONObject().apply {
            put("format", format.label)
            put("resolution", resolution)
            put("host", host.name)
        }.toString()
        dataStore.edit { it[KEY_QUALITY_PREFERENCE] = json }
    }

    suspend fun currentQualityPreference(): QualityPreference? = qualityPreference.first()

    suspend fun clearQualityPreference() {
        dataStore.edit { it.remove(KEY_QUALITY_PREFERENCE) }
    }

    suspend fun setAutoCheckEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_AUTO_CHECK_ENABLED] = enabled }
    }

    suspend fun setAutoCheckIntervalMinutes(minutes: Int) {
        dataStore.edit {
            it[KEY_AUTO_CHECK_INTERVAL_MINUTES] =
                minutes.coerceIn(MIN_AUTO_CHECK_MINUTES, MAX_AUTO_CHECK_MINUTES)
        }
    }

    suspend fun setLastAutoCheckAt(epochMillis: Long) {
        dataStore.edit { it[KEY_LAST_AUTO_CHECK_AT] = epochMillis }
    }

    suspend fun setLastAutoCheckSuccessAt(epochMillis: Long) {
        dataStore.edit { it[KEY_LAST_AUTO_CHECK_SUCCESS_AT] = epochMillis }
    }

    suspend fun setFailedRetryEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_FAILED_RETRY_ENABLED] = enabled }
    }

    suspend fun currentFailedRetryEnabled(): Boolean = failedRetryEnabled.first()

    suspend fun setDownloadRule(rule: DownloadRule) {
        dataStore.edit { it[KEY_DOWNLOAD_RULE] = rule.name }
    }

    suspend fun setHistoryAutoClearDays(days: Int) {
        dataStore.edit {
            it[KEY_HISTORY_AUTO_CLEAR_DAYS] = HistoryRetention.normalizedDays(days)
        }
    }

    suspend fun currentHistoryAutoClearDays(): Int = historyAutoClearDays.first()

    suspend fun setHistoryClearOnDone(enabled: Boolean) {
        dataStore.edit { it[KEY_HISTORY_CLEAR_ON_DONE] = enabled }
    }

    suspend fun currentHistoryClearOnDone(): Boolean = historyClearOnDone.first()

    suspend fun setAutoUnsubscribeFinished(enabled: Boolean) {
        dataStore.edit { it[KEY_AUTO_UNSUBSCRIBE_FINISHED] = enabled }
    }

    suspend fun currentAutoUnsubscribeFinished(): Boolean = autoUnsubscribeFinished.first()

    suspend fun setTurboDownloads(enabled: Boolean) {
        dataStore.edit { it[KEY_TURBO_DOWNLOADS] = enabled }
    }

    suspend fun currentTurboDownloads(): Boolean = turboDownloads.first()

    suspend fun currentAutoCheckEnabled(): Boolean = autoCheckEnabled.first()

    suspend fun currentAutoCheckIntervalMinutes(): Int = autoCheckIntervalMinutes.first()

    suspend fun currentLastAutoCheckAt(): Long = lastAutoCheckAt.first()

    suspend fun currentLastAutoCheckSuccessAt(): Long = lastAutoCheckSuccessAt.first()

    suspend fun currentAutoCheckFailureStreak(): Int = autoCheckFailureStreak.first()

    suspend fun currentAutoCheckDeferUntil(): Long = autoCheckDeferUntil.first()

    /** One more failed run: the streak grows and the next check is parked until [deferUntil]. */
    suspend fun recordAutoCheckFailure(deferUntil: Long) {
        dataStore.edit { preferences ->
            preferences[KEY_AUTO_CHECK_FAILURE_STREAK] =
                (preferences[KEY_AUTO_CHECK_FAILURE_STREAK] ?: 0) + 1
            preferences[KEY_AUTO_CHECK_DEFER_UNTIL] = deferUntil.coerceAtLeast(0L)
        }
    }

    suspend fun clearAutoCheckFailure() {
        dataStore.edit { preferences ->
            preferences.remove(KEY_AUTO_CHECK_FAILURE_STREAK)
            preferences.remove(KEY_AUTO_CHECK_DEFER_UNTIL)
        }
    }

    suspend fun currentUpdateLastCheckAt(): Long = updateLastCheckAt.first()

    suspend fun setUpdateLastCheckAt(epochMillis: Long) {
        dataStore.edit { preferences -> preferences[KEY_UPDATE_LAST_CHECK_AT] = epochMillis }
    }

    suspend fun currentUpdateLastFailureAt(): Long = updateLastFailureAt.first()

    suspend fun setUpdateLastFailureAt(epochMillis: Long) {
        dataStore.edit { preferences -> preferences[KEY_UPDATE_LAST_FAILURE_AT] = epochMillis }
    }

    suspend fun currentUpdateSnoozeUntil(): Long = updateSnoozeUntil.first()

    /** Version already announced by the background check, so it is not repeated. */
    suspend fun currentUpdateNotifiedVersion(): String? = updateNotifiedVersion.first()

    suspend fun setUpdateNotifiedVersion(version: String) {
        dataStore.edit { preferences -> preferences[KEY_UPDATE_NOTIFIED_VERSION] = version }
    }

    suspend fun currentUpdateShownVersion(): String? = updateShownVersion.first()

    /** Rate-limited voluntary support prompt; see [SupportReminderPolicy]. */
    suspend fun shouldShowSupportReminder(nowMillis: Long): Boolean {
        val preferences = dataStore.data.first()
        return SupportReminderPolicy.shouldShow(
            nowMillis = nowMillis,
            lastShownAt = preferences[KEY_SUPPORT_REMINDER_LAST_AT] ?: 0L,
            lastShownDay = preferences[KEY_SUPPORT_REMINDER_DAY] ?: Long.MIN_VALUE,
            shownCount = preferences[KEY_SUPPORT_REMINDER_COUNT] ?: 0,
            today = SupportReminderPolicy.localDay(nowMillis),
        )
    }

    suspend fun markSupportReminderShown(nowMillis: Long) {
        val today = SupportReminderPolicy.localDay(nowMillis)
        dataStore.edit { preferences ->
            val shownToday = if (
                (preferences[KEY_SUPPORT_REMINDER_DAY] ?: Long.MIN_VALUE) == today
            ) {
                preferences[KEY_SUPPORT_REMINDER_COUNT] ?: 0
            } else {
                0
            }
            preferences[KEY_SUPPORT_REMINDER_DAY] = today
            preferences[KEY_SUPPORT_REMINDER_COUNT] = shownToday + 1
            preferences[KEY_SUPPORT_REMINDER_LAST_AT] = nowMillis.coerceAtLeast(0L)
        }
    }

    /** The dialog and the background notification keep separate markers. */
    suspend fun setUpdateShownVersion(version: String) {
        dataStore.edit { preferences -> preferences[KEY_UPDATE_SHOWN_VERSION] = version }
    }

    /** "Ingatkan nanti" clears the marker so the same version is shown again. */
    suspend fun clearUpdateShownVersion() {
        dataStore.edit { preferences -> preferences.remove(KEY_UPDATE_SHOWN_VERSION) }
    }

    /** "Ingatkan nanti": the same version stays quiet until [until]. */
    suspend fun snoozeUpdate(version: String, until: Long) {
        dataStore.edit { preferences ->
            preferences[KEY_UPDATE_SNOOZED_VERSION] = version
            preferences[KEY_UPDATE_SNOOZE_UNTIL] = until.coerceAtLeast(0L)
        }
    }

    /** User-facing preferences for the full backup; device-bound values stay out. */
    suspend fun exportSettingsJson(): String = JSONObject().apply {
        put("concurrency", currentConcurrency())
        put("quality_downgrade", currentQualityDowngrade())
        val preference = currentQualityPreference()
        put("quality_automatic", preference == null)
        preference?.let { value ->
            put(
                "quality_preference",
                JSONObject().apply {
                    put("format", value.format.label)
                    put("resolution", value.resolution)
                    put("host", value.host.name)
                },
            )
        }
        put("auto_check_enabled", currentAutoCheckEnabled())
        put("auto_check_interval_minutes", currentAutoCheckIntervalMinutes())
        put("failed_retry_enabled", currentFailedRetryEnabled())
        put("turbo_downloads", currentTurboDownloads())
        put("download_rule", downloadRule.first().name)
        put("history_auto_clear_days", currentHistoryAutoClearDays())
        put("history_clear_on_done", currentHistoryClearOnDone())
        put("auto_unsubscribe_finished", currentAutoUnsubscribeFinished())
    }.toString()

    /** Restores known preferences from a backup; unknown keys are ignored. */
    suspend fun restoreSettingsJson(raw: String): Int {
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return 0
        var applied = 0
        if (root.has("concurrency")) {
            setConcurrency(root.optInt("concurrency", 1))
            applied++
        }
        if (root.has("quality_downgrade")) {
            setQualityDowngrade(root.optBoolean("quality_downgrade", true))
            applied++
        }
        val pref = root.optJSONObject("quality_preference")
        if (pref != null) {
            val format = VideoFormat.fromLabel(pref.optString("format"))
            val resolution = pref.optString("resolution").trim()
            val host = Host.entries.firstOrNull { it.name == pref.optString("host") }
            if (format != null && resolution.isNotBlank() && host != null) {
                saveQualityPreference(format, resolution, host)
                applied++
            }
        } else if (root.optBoolean("quality_automatic", false)) {
            clearQualityPreference()
            applied++
        }
        if (root.has("auto_check_enabled")) {
            setAutoCheckEnabled(root.optBoolean("auto_check_enabled", true))
            applied++
        }
        if (root.has("auto_check_interval_minutes")) {
            setAutoCheckIntervalMinutes(root.optInt("auto_check_interval_minutes", DEFAULT_AUTO_CHECK_MINUTES))
            applied++
        }
        if (root.has("failed_retry_enabled")) {
            setFailedRetryEnabled(root.optBoolean("failed_retry_enabled", true))
            applied++
        }
        if (root.has("turbo_downloads")) {
            setTurboDownloads(root.optBoolean("turbo_downloads", true))
            applied++
        }
        if (root.has("download_rule")) {
            setDownloadRule(DownloadRule.fromName(root.optString("download_rule")))
        }
        if (root.has("history_auto_clear_days")) {
            setHistoryAutoClearDays(root.optInt("history_auto_clear_days", 0))
            applied++
        }
        if (root.has("history_clear_on_done")) {
            setHistoryClearOnDone(root.optBoolean("history_clear_on_done", false))
            applied++
        }
        if (root.has("auto_unsubscribe_finished")) {
            setAutoUnsubscribeFinished(root.optBoolean("auto_unsubscribe_finished", true))
            applied++
        }
        return applied
    }

    private fun parseQualityPreference(raw: String?): QualityPreference? {
        if (raw.isNullOrBlank()) return null
        return try {
            val json = JSONObject(raw)
            val format = VideoFormat.fromLabel(json.optString("format")) ?: return null
            val resolution = json.optString("resolution").trim().ifBlank { return null }
            val host = Host.entries.firstOrNull { it.name == json.optString("host") } ?: return null
            QualityPreference(format = format, resolution = resolution, host = host)
        } catch (_: Exception) {
            null
        }
    }

    private fun parseRecentUrls(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val value = array.optString(index)
                    if (value.isNotBlank()) add(value)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private companion object {
        const val MAX_RECENT_URLS = 10
        const val DEFAULT_AUTO_CHECK_MINUTES = 60

        /** WorkManager refuses periodic work shorter than 15 minutes. */
        const val MIN_AUTO_CHECK_MINUTES = 15
        const val MAX_AUTO_CHECK_MINUTES = 24 * 60
        val KEY_RECENT_URLS = stringPreferencesKey("recent_urls")
        val KEY_LAST_SEEN_VERSION = stringPreferencesKey("last_seen_version")
        val KEY_CONCURRENCY = intPreferencesKey("concurrency")
        val KEY_QUALITY_DOWNGRADE = booleanPreferencesKey("quality_downgrade")
        val KEY_DOWNLOAD_TREE_URI = stringPreferencesKey("download_tree_uri")
        val KEY_QUALITY_PREFERENCE = stringPreferencesKey("quality_preference")
        val KEY_AUTO_CHECK_ENABLED = booleanPreferencesKey("auto_check_enabled")
        val KEY_AUTO_CHECK_INTERVAL_MINUTES = intPreferencesKey("auto_check_interval_minutes")
        val KEY_AUTO_CHECK_INTERVAL_HOURS = intPreferencesKey("auto_check_interval_hours")
        val KEY_LAST_AUTO_CHECK_AT = longPreferencesKey("last_auto_check_at")
        val KEY_LAST_AUTO_CHECK_SUCCESS_AT = longPreferencesKey("last_auto_check_success_at")
        val KEY_AUTO_CHECK_FAILURE_STREAK = intPreferencesKey("auto_check_failure_streak")
        val KEY_AUTO_CHECK_DEFER_UNTIL = longPreferencesKey("auto_check_defer_until")
        val KEY_UPDATE_LAST_CHECK_AT = longPreferencesKey("update_last_check_at")
        val KEY_UPDATE_LAST_FAILURE_AT = longPreferencesKey("update_last_failure_at")
        val KEY_UPDATE_SNOOZED_VERSION = stringPreferencesKey("update_snoozed_version")
        val KEY_UPDATE_SNOOZE_UNTIL = longPreferencesKey("update_snooze_until")
        val KEY_UPDATE_NOTIFIED_VERSION = stringPreferencesKey("update_notified_version")
        val KEY_UPDATE_SHOWN_VERSION = stringPreferencesKey("update_shown_version")
        val KEY_SUPPORT_REMINDER_LAST_AT = longPreferencesKey("support_reminder_last_at")
        val KEY_SUPPORT_REMINDER_DAY = longPreferencesKey("support_reminder_day")
        val KEY_SUPPORT_REMINDER_COUNT = intPreferencesKey("support_reminder_count")
        val KEY_FAILED_RETRY_ENABLED = booleanPreferencesKey("failed_retry_enabled")
        val KEY_DOWNLOAD_RULE = stringPreferencesKey("download_rule")
        val KEY_HISTORY_AUTO_CLEAR_DAYS = intPreferencesKey("history_auto_clear_days")
        val KEY_HISTORY_CLEAR_ON_DONE = booleanPreferencesKey("history_clear_on_done")
        val KEY_AUTO_UNSUBSCRIBE_FINISHED = booleanPreferencesKey("auto_unsubscribe_finished")
        val KEY_TURBO_DOWNLOADS = booleanPreferencesKey("turbo_downloads")
    }
}
