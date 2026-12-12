package app.samehadaku.dl.data.calendar

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.samehadaku.dl.core.ReleaseSchedulePolicy
import app.samehadaku.dl.domain.model.ReleaseScheduleItem
import app.samehadaku.dl.domain.model.SourceSite
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

/**
 * Stores the last successful schedule per site so the Jadwal screen can paint
 * immediately instead of waiting for the site's paginated schedule again.
 * The cache is only a head start: the view model always refreshes it in the
 * background, and [ReleaseSchedulePolicy] drops entries older than a week.
 */
@Singleton
class ReleaseScheduleCache @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {

    private data class Entry(
        val items: List<ReleaseScheduleItem>,
        val savedAt: Long,
    )

    private val memory = ConcurrentHashMap<SourceSite, Entry>()

    suspend fun read(
        site: SourceSite,
        now: Long = System.currentTimeMillis(),
    ): List<ReleaseScheduleItem> {
        val cached = memory[site]
        if (cached != null) {
            if (ReleaseSchedulePolicy.isCacheUsable(cached.savedAt, now)) return cached.items
            memory.remove(site)
        }

        val preferences = try {
            dataStore.data.first()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Timber.d(error, "Jadwal %s tidak dapat dibaca dari cache", site.name)
            return emptyList()
        }

        val savedAt = preferences[savedAtKey(site)] ?: return emptyList()
        if (!ReleaseSchedulePolicy.isCacheUsable(savedAt, now)) return emptyList()
        val raw = preferences[payloadKey(site)] ?: return emptyList()
        val items = try {
            decode(raw)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Timber.d(error, "Isi cache jadwal %s rusak", site.name)
            return emptyList()
        }
        if (items.isEmpty()) return emptyList()
        memory[site] = Entry(items, savedAt)
        return items
    }

    suspend fun write(site: SourceSite, items: List<ReleaseScheduleItem>) {
        if (items.isEmpty()) return
        val savedAt = System.currentTimeMillis()
        memory[site] = Entry(items, savedAt)
        try {
            dataStore.edit { preferences ->
                preferences[payloadKey(site)] = encode(items)
                preferences[savedAtKey(site)] = savedAt
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            // A cache write must never turn a successful schedule load into an error.
            Timber.d(error, "Jadwal %s tidak dapat disimpan ke cache", site.name)
        }
    }

    private fun encode(items: List<ReleaseScheduleItem>): String {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("day", item.day)
                    put("title", item.title)
                    put("time", item.time.orEmpty())
                    put("episode", item.episode.orEmpty())
                    put("status", item.status.orEmpty())
                    put("url", item.url.orEmpty())
                    put("coverUrl", item.coverUrl.orEmpty())
                    put("rating", item.rating.orEmpty())
                },
            )
        }
        return array.toString()
    }

    private fun decode(raw: String): List<ReleaseScheduleItem> {
        val array = JSONArray(raw)
        return buildList {
            for (index in 0 until array.length()) {
                val json = array.optJSONObject(index) ?: continue
                val day = json.optString("day").trim()
                val title = json.optString("title").trim()
                if (day.isBlank() || title.isBlank()) continue
                add(
                    ReleaseScheduleItem(
                        day = day,
                        title = title,
                        time = json.optString("time").takeIf(String::isNotBlank),
                        episode = json.optString("episode").takeIf(String::isNotBlank),
                        status = json.optString("status").takeIf(String::isNotBlank),
                        url = json.optString("url").takeIf(String::isNotBlank),
                        coverUrl = json.optString("coverUrl").takeIf(String::isNotBlank),
                        rating = json.optString("rating").takeIf(String::isNotBlank),
                    ),
                )
            }
        }
    }

    private fun payloadKey(site: SourceSite) =
        stringPreferencesKey("release_schedule_v1_${site.name.lowercase()}")

    private fun savedAtKey(site: SourceSite) =
        longPreferencesKey("release_schedule_v1_saved_at_${site.name.lowercase()}")
}
