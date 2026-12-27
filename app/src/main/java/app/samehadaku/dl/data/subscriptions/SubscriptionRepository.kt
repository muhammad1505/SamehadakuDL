package app.samehadaku.dl.data.subscriptions

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.samehadaku.dl.core.EpisodeNumbers
import app.samehadaku.dl.core.Names
import app.samehadaku.dl.core.SubscriptionPolicy
import app.samehadaku.dl.core.UrlUtils
import app.samehadaku.dl.domain.model.Subscription
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlin.math.floor
import org.json.JSONArray
import org.json.JSONObject

data class ImportSummary(
    val imported: Int,
    val updated: Int,
    val skipped: Int,
)

@Singleton
class SubscriptionRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {

    val subscriptions: Flow<List<Subscription>> = dataStore.data.map { preferences ->
        parseSubscriptions(preferences[KEY_SUBSCRIPTIONS])
    }

    suspend fun currentSubscriptions(): List<Subscription> = subscriptions.first()

    /** Portable backup compatible with the script importer. */
    suspend fun exportForBackup(): String {
        val items = currentSubscriptions()
        val progress = JSONObject()
        items.forEach { subscription ->
            progress.put(
                subscription.name,
                JSONObject().apply {
                    put("last", episodeJsonValue(subscription.lastEpisode))
                    put("url", subscription.animeUrl)
                    put("total", subscription.totalEpisodes)
                    put("availableEpisodeCount", subscription.availableEpisodeCount)
                    put("aniListId", subscription.aniListId)
                    put("aniListCheckedAt", subscription.aniListCheckedAt)
                    put("aniListMatchVersion", subscription.aniListMatchVersion)
                    put("finished", subscription.seriesFinished)
                    put(
                        "downloadedEpisodes",
                        JSONArray(subscription.downloadedEpisodes.sorted().map(::episodeJsonValue)),
                    )
                },
            )
        }
        return JSONObject().apply {
            put("version", 1)
            put("exported_at", System.currentTimeMillis())
            put("subs", JSONArray(items.map { it.name }))
            put("progress", progress)
        }.toString(2)
    }

    /** Adds a new subscription or merges it with an existing one (by slug). */
    suspend fun addOrUpdate(subscription: Subscription): Boolean {
        var created = false
        dataStore.edit { preferences ->
            val current = parseSubscriptions(preferences[KEY_SUBSCRIPTIONS]).toMutableList()
            val index = current.indexOfFirst { it.slug.equals(subscription.slug, ignoreCase = true) }
            if (index >= 0) {
                val existing = current[index]
                current[index] = existing.copy(
                    name = subscription.name.ifBlank { existing.name },
                    animeUrl = subscription.animeUrl.ifBlank { existing.animeUrl },
                    lastEpisode = maxOf(existing.lastEpisode, subscription.lastEpisode),
                    totalEpisodes = SubscriptionPolicy.mergeTotalEpisodes(
                        existingTotal = existing.totalEpisodes,
                        detectedTotal = subscription.totalEpisodes,
                        existingFinished = existing.seriesFinished,
                    ),
                    availableEpisodeCount = subscription.availableEpisodeCount
                        .takeIf { it > 0 } ?: existing.availableEpisodeCount,
                    aniListId = subscription.aniListId ?: existing.aniListId,
                    aniListCheckedAt = maxOf(existing.aniListCheckedAt, subscription.aniListCheckedAt),
                    aniListMatchVersion = maxOf(
                        existing.aniListMatchVersion,
                        subscription.aniListMatchVersion,
                    ),
                    seriesFinished = subscription.seriesFinished || existing.seriesFinished,
                    downloadedEpisodes = SubscriptionPolicy.normalizeDownloadedEpisodes(
                        existing.downloadedEpisodes + SubscriptionPolicy.normalizeDownloadedEpisodes(
                            subscription.downloadedEpisodes.takeIf { it.isNotEmpty() },
                            subscription.lastEpisode,
                        ),
                        maxOf(existing.lastEpisode, subscription.lastEpisode),
                    ),
                    updatedAt = System.currentTimeMillis(),
                )
            } else {
                current.add(
                    subscription.copy(
                        downloadedEpisodes = SubscriptionPolicy.normalizeDownloadedEpisodes(
                            subscription.downloadedEpisodes.takeIf { it.isNotEmpty() },
                            subscription.lastEpisode,
                        ),
                    ),
                )
                created = true
            }
            preferences[KEY_SUBSCRIPTIONS] = serialize(current)
        }
        return created
    }

    suspend fun remove(slug: String) {
        dataStore.edit { preferences ->
            val current = parseSubscriptions(preferences[KEY_SUBSCRIPTIONS])
            val filtered = current.filterNot { it.slug.equals(slug, ignoreCase = true) }
            if (filtered.size != current.size) {
                preferences[KEY_SUBSCRIPTIONS] = serialize(filtered)
            }
        }
    }

    /** Drops every subscription at once; downloaded files are not touched. */
    suspend fun removeAll() {
        dataStore.edit { preferences ->
            preferences[KEY_SUBSCRIPTIONS] = serialize(emptyList())
        }
    }

    /** Manual correction, like "menu subscribe > atur episode terakhir" in the script. */
    suspend fun setLastEpisode(slug: String, episodeNumber: Double) {
        dataStore.edit { preferences ->
            val current = parseSubscriptions(preferences[KEY_SUBSCRIPTIONS]).toMutableList()
            val index = current.indexOfFirst { it.slug.equals(slug, ignoreCase = true) }
            if (index >= 0) {
                current[index] = current[index].copy(
                    lastEpisode = episodeNumber.coerceAtLeast(0.0),
                    downloadedEpisodes = SubscriptionPolicy.normalizeDownloadedEpisodes(
                        episodes = null,
                        lastEpisode = episodeNumber,
                    ),
                    updatedAt = System.currentTimeMillis(),
                )
                preferences[KEY_SUBSCRIPTIONS] = serialize(current)
            }
        }
    }

    /** Number of episodes the anime will have; 0 clears it again. */
    suspend fun setTotalEpisodes(slug: String, totalEpisodes: Int) {
        dataStore.edit { preferences ->
            val current = parseSubscriptions(preferences[KEY_SUBSCRIPTIONS]).toMutableList()
            val index = current.indexOfFirst { it.slug.equals(slug, ignoreCase = true) }
            if (index >= 0) {
                current[index] = current[index].copy(
                    totalEpisodes = SubscriptionPolicy.normalizeTotalEpisodes(totalEpisodes),
                    seriesFinished = totalEpisodes > 0,
                    updatedAt = System.currentTimeMillis(),
                )
                preferences[KEY_SUBSCRIPTIONS] = serialize(current)
            }
        }
    }

    /** Refreshes site/AniList metadata without discarding a known or manual total. */
    suspend fun updateDetectedMetadata(
        slug: String,
        totalEpisodes: Int,
        availableEpisodeCount: Int,
        seriesFinished: Boolean,
        aniListId: Int? = null,
        aniListCheckedAt: Long = 0L,
        aniListMatchVersion: Int = 0,
        clearAniListId: Boolean = false,
    ) {
        val total = SubscriptionPolicy.normalizeTotalEpisodes(totalEpisodes)
        val available = SubscriptionPolicy.normalizeTotalEpisodes(availableEpisodeCount)
        dataStore.edit { preferences ->
            val current = parseSubscriptions(preferences[KEY_SUBSCRIPTIONS]).toMutableList()
            val index = current.indexOfFirst { it.slug.equals(slug, ignoreCase = true) }
            if (index >= 0) {
                val existing = current[index]
                val updated = existing.copy(
                    totalEpisodes = SubscriptionPolicy.mergeTotalEpisodes(
                        existingTotal = existing.totalEpisodes,
                        detectedTotal = total,
                        existingFinished = existing.seriesFinished,
                    ),
                    availableEpisodeCount = available,
                    aniListId = when {
                        aniListId != null -> aniListId
                        clearAniListId -> null
                        else -> existing.aniListId
                    },
                    aniListCheckedAt = maxOf(existing.aniListCheckedAt, aniListCheckedAt),
                    aniListMatchVersion = maxOf(
                        existing.aniListMatchVersion,
                        aniListMatchVersion,
                    ),
                    seriesFinished = existing.seriesFinished || seriesFinished,
                    updatedAt = System.currentTimeMillis(),
                )
                if (updated != existing) {
                    current[index] = updated
                    preferences[KEY_SUBSCRIPTIONS] = serialize(current)
                }
            }
        }
    }

    /** Called whenever a download finishes, so "Lanjutkan" never repeats an episode. */
    suspend fun recordDownloadedEpisode(slug: String, episodeNumber: Double) {
        if (!episodeNumber.isFinite() || episodeNumber <= 0.0) return
        dataStore.edit { preferences ->
            val current = parseSubscriptions(preferences[KEY_SUBSCRIPTIONS]).toMutableList()
            val index = current.indexOfFirst { it.slug.equals(slug, ignoreCase = true) }
            if (index >= 0) {
                val existing = current[index]
                val downloadedEpisodes = SubscriptionPolicy.normalizeDownloadedEpisodes(
                    existing.downloadedEpisodes + episodeNumber,
                    existing.lastEpisode,
                )
                val lastEpisode = maxOf(existing.lastEpisode, episodeNumber)
                if (downloadedEpisodes != existing.downloadedEpisodes || lastEpisode != existing.lastEpisode) {
                    current[index] = existing.copy(
                        lastEpisode = lastEpisode,
                        downloadedEpisodes = downloadedEpisodes,
                        updatedAt = System.currentTimeMillis(),
                    )
                    preferences[KEY_SUBSCRIPTIONS] = serialize(current)
                }
            }
        }
    }

    /**
     * Imports `SaKura_subs.json` written by the Python downloader (the older
     * `samehadaku_subs.json` name is still accepted): `subs` holds anime names,
     * `progress` holds `{last, url}` per name and may also preserve this app's
     * total, completion flag, and exact downloaded episode numbers.
     */
    suspend fun importFromScript(json: String): ImportSummary {
        val (parsed, skipped) = parseScriptJson(json)
        if (parsed.isEmpty()) {
            throw IllegalArgumentException(
                "Tidak ada langganan yang bisa diimpor dari file ini.",
            )
        }
        var imported = 0
        var updated = 0
        dataStore.edit { preferences ->
            val current = parseSubscriptions(preferences[KEY_SUBSCRIPTIONS]).toMutableList()
            for (subscription in parsed) {
                val index = current.indexOfFirst {
                    it.slug.equals(subscription.slug, ignoreCase = true)
                }
                if (index >= 0) {
                    val existing = current[index]
                    current[index] = existing.copy(
                        name = subscription.name.ifBlank { existing.name },
                        animeUrl = subscription.animeUrl.ifBlank { existing.animeUrl },
                        lastEpisode = maxOf(existing.lastEpisode, subscription.lastEpisode),
                        totalEpisodes = SubscriptionPolicy.mergeTotalEpisodes(
                            existingTotal = existing.totalEpisodes,
                            detectedTotal = subscription.totalEpisodes,
                            existingFinished = existing.seriesFinished,
                        ),
                        availableEpisodeCount = subscription.availableEpisodeCount
                            .takeIf { it > 0 } ?: existing.availableEpisodeCount,
                        aniListId = subscription.aniListId ?: existing.aniListId,
                        aniListCheckedAt = maxOf(existing.aniListCheckedAt, subscription.aniListCheckedAt),
                        aniListMatchVersion = maxOf(
                            existing.aniListMatchVersion,
                            subscription.aniListMatchVersion,
                        ),
                        seriesFinished = subscription.seriesFinished || existing.seriesFinished,
                        downloadedEpisodes = SubscriptionPolicy.normalizeDownloadedEpisodes(
                            existing.downloadedEpisodes + subscription.downloadedEpisodes,
                            maxOf(existing.lastEpisode, subscription.lastEpisode),
                        ),
                        updatedAt = System.currentTimeMillis(),
                    )
                    updated++
                } else {
                    current.add(subscription)
                    imported++
                }
            }
            preferences[KEY_SUBSCRIPTIONS] = serialize(current)
        }
        return ImportSummary(imported = imported, updated = updated, skipped = skipped)
    }

    private fun parseScriptJson(json: String): Pair<List<Subscription>, Int> {
        val root = try {
            JSONObject(json)
        } catch (error: Exception) {
            throw IllegalArgumentException("File bukan JSON langganan yang valid.")
        }
        val subs = root.optJSONArray("subs") ?: throw IllegalArgumentException(
                "File tidak berisi daftar \"subs\". Pilih SaKura_subs.json dari script.",
        )
        if (subs.length() == 0) {
            throw IllegalArgumentException("Daftar langganan di file kosong.")
        }
        val home = root.optString("home").trim().trimEnd('/')
        val progress = root.optJSONObject("progress") ?: JSONObject()

        var skipped = 0
        val parsed = mutableListOf<Subscription>()
        for (index in 0 until subs.length()) {
            val name = subs.optString(index).trim()
            if (name.isBlank()) {
                skipped++
                continue
            }
            val entry = progress.optJSONObject(name)
            val last = entry?.optNonNegativeDouble("last") ?: 0.0
            val totalEpisodes = SubscriptionPolicy.normalizeTotalEpisodes(
                entry?.optInt("total", 0) ?: 0,
            )
            val availableEpisodeCount = SubscriptionPolicy.normalizeTotalEpisodes(
                entry?.optInt("availableEpisodeCount", 0) ?: 0,
            )
            val aniListId = entry?.optInt("aniListId", 0)?.takeIf { it > 0 }
            val aniListCheckedAt = entry?.optLong("aniListCheckedAt", 0L) ?: 0L
            val aniListMatchVersion = entry?.optInt("aniListMatchVersion", 0) ?: 0
            val downloaded = entry?.optJSONArray("downloadedEpisodes")?.let { saved ->
                List(saved.length()) { index -> saved.optDouble(index, 0.0) }
                    .filter { it.isFinite() }
            }
            val rawUrl = entry?.optString("url").orEmpty().trim()
            val url = when {
                rawUrl.isNotBlank() -> UrlUtils.normalizeUrl(rawUrl)
                home.isNotBlank() -> "$home/anime/${Names.toSlug(name)}/"
                else -> ""
            }
            if (url.isBlank()) {
                skipped++
                continue
            }
            val slug = UrlUtils.lastPathSegment(url).ifBlank { Names.toSlug(name) }
            if (slug.isBlank()) {
                skipped++
                continue
            }
            parsed.add(
                Subscription(
                    name = name,
                    animeUrl = url,
                    slug = slug,
                    lastEpisode = last.coerceAtLeast(0.0),
                    totalEpisodes = totalEpisodes,
                    availableEpisodeCount = availableEpisodeCount,
                    aniListId = aniListId,
                    aniListCheckedAt = aniListCheckedAt,
                    aniListMatchVersion = aniListMatchVersion,
                    seriesFinished = entry?.optBoolean("finished", totalEpisodes > 0) ?: false,
                    downloadedEpisodes = SubscriptionPolicy.normalizeDownloadedEpisodes(
                        downloaded,
                        last,
                    ),
                ),
            )
        }
        return parsed to skipped
    }

    private fun episodeJsonValue(number: Double): Any =
        if (number.isFinite() && number == floor(number) &&
            kotlin.math.abs(number) <= Int.MAX_VALUE.toDouble()
        ) {
            number.toInt()
        } else {
            number
        }

    private fun JSONObject.optNonNegativeDouble(key: String): Double? =
        optDouble(key, 0.0).takeIf { it.isFinite() && it > 0.0 }

    private fun serialize(items: List<Subscription>): String {
        val array = JSONArray()
        items.sortedBy { it.name.lowercase() }.forEach { subscription ->
            array.put(
                JSONObject().apply {
                    put("name", subscription.name)
                    put("url", subscription.animeUrl)
                    put("slug", subscription.slug)
                    put("last", episodeJsonValue(subscription.lastEpisode))
                    put("total", subscription.totalEpisodes)
                    put("availableEpisodeCount", subscription.availableEpisodeCount)
                    put("aniListId", subscription.aniListId)
                    put("aniListCheckedAt", subscription.aniListCheckedAt)
                    put("aniListMatchVersion", subscription.aniListMatchVersion)
                    put("finished", subscription.seriesFinished)
                    put(
                        "downloadedEpisodes",
                        JSONArray(subscription.downloadedEpisodes.sorted().map(::episodeJsonValue)),
                    )
                    put("added", subscription.addedAt)
                    put("updated", subscription.updatedAt)
                },
            )
        }
        return array.toString()
    }

    private fun parseSubscriptions(raw: String?): List<Subscription> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val url = item.optString("url")
                    val slug = item.optString("slug").ifBlank { UrlUtils.lastPathSegment(url) }
                    if (slug.isBlank()) continue
                    val totalEpisodes = SubscriptionPolicy.normalizeTotalEpisodes(
                        item.optInt("total", 0),
                    )
                    val availableEpisodeCount = SubscriptionPolicy.normalizeTotalEpisodes(
                        item.optInt("availableEpisodeCount", 0),
                    )
                    val aniListId = item.optInt("aniListId", 0).takeIf { it > 0 }
                    val lastEpisode = item.optNonNegativeDouble("last") ?: 0.0
                    val downloaded = item.optJSONArray("downloadedEpisodes")?.let { saved ->
                        List(saved.length()) { index -> saved.optDouble(index, 0.0) }
                            .filter { it.isFinite() }
                    }
                    add(
                        Subscription(
                            name = item.optString("name").ifBlank { Names.fromSlug(slug) },
                            animeUrl = url,
                            slug = slug,
                            lastEpisode = lastEpisode,
                            totalEpisodes = totalEpisodes,
                            availableEpisodeCount = availableEpisodeCount,
                            aniListId = aniListId,
                            aniListCheckedAt = item.optLong("aniListCheckedAt", 0L),
                            aniListMatchVersion = item.optInt("aniListMatchVersion", 0),
                            // Older saved totals were entered manually and should keep
                            // the existing auto-unsubscribe behavior after upgrade.
                            seriesFinished = item.optBoolean("finished", totalEpisodes > 0),
                            downloadedEpisodes = SubscriptionPolicy.normalizeDownloadedEpisodes(
                                downloaded,
                                lastEpisode,
                            ),
                            addedAt = item.optLong("added", 0L),
                            updatedAt = item.optLong("updated", 0L),
                        ),
                    )
                }
            }.sortedBy { it.name.lowercase() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private companion object {
        val KEY_SUBSCRIPTIONS = stringPreferencesKey("subscriptions_v1")
    }
}
