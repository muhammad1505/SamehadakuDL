package app.samehadaku.dl.data.backup

import app.samehadaku.dl.BuildConfig
import app.samehadaku.dl.data.playback.PlaybackPositionStore
import app.samehadaku.dl.data.settings.SettingsRepository
import app.samehadaku.dl.data.subscriptions.SubscriptionRepository
import javax.inject.Inject
import javax.inject.Singleton
import org.json.JSONArray
import org.json.JSONObject

data class RestoreSummary(
    val settings: Int,
    val history: Int,
    val subscriptionsImported: Int,
    val subscriptionsUpdated: Int,
    val subscriptionsSkipped: Int,
)

/**
 * One JSON file with the user's data: preferences, watch history and followed
 * anime. Device-local items stay out: the SAF folder permission belongs to one
 * installation, and Smart Storage markers are tied to files on this phone.
 */
@Singleton
class BackupRepository @Inject constructor(
    private val settings: SettingsRepository,
    private val positions: PlaybackPositionStore,
    private val subscriptions: SubscriptionRepository,
) {

    suspend fun exportJson(): String = JSONObject().apply {
        put("app", APP_ID)
        put("schema", SCHEMA)
        put("created_at", System.currentTimeMillis())
        put("version_name", BuildConfig.VERSION_NAME)
        put("settings", JSONObject(settings.exportSettingsJson()))
        put("watch_history", JSONArray(positions.exportJson()))
        put("subscriptions", JSONObject(subscriptions.exportForBackup()))
    }.toString(2)

    /**
     * Restores a backup written by [exportJson]. Data already on the phone is
     * merged, not replaced: newer watch positions win and subscriptions keep the
     * highest last episode.
     */
    suspend fun restoreJson(raw: String): RestoreSummary {
        val root = runCatching { JSONObject(raw) }.getOrElse {
            throw IllegalArgumentException("File bukan backup SaKura yang valid.")
        }
        if (root.optString("app") != APP_ID &&
            !root.has("settings") &&
            !root.has("watch_history")
        ) {
            throw IllegalArgumentException("File ini bukan backup SaKura.")
        }
        val schema = root.optInt("schema", 1)
        if (schema > SCHEMA) {
            throw IllegalArgumentException(
                "Backup dibuat versi aplikasi yang lebih baru. Perbarui aplikasi dulu.",
            )
        }
        val settingsApplied = root.optJSONObject("settings")
            ?.let { block -> settings.restoreSettingsJson(block.toString()) }
            ?: 0
        val history = root.optJSONArray("watch_history")
            ?.let { block -> positions.restoreJson(block.toString()) }
            ?: 0
        var imported = 0
        var updated = 0
        var skipped = 0
        val subs = root.optJSONObject("subscriptions")
        val subList = subs?.optJSONArray("subs")
        if (subs != null && subList != null && subList.length() > 0) {
            val summary = subscriptions.importFromScript(subs.toString())
            imported = summary.imported
            updated = summary.updated
            skipped = summary.skipped
        }
        return RestoreSummary(
            settings = settingsApplied,
            history = history,
            subscriptionsImported = imported,
            subscriptionsUpdated = updated,
            subscriptionsSkipped = skipped,
        )
    }

    private companion object {
        const val APP_ID = "app.samehadaku.dl"
        const val SCHEMA = 1
    }
}
