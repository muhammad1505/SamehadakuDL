package app.samehadaku.dl.data.subscriptions

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import app.samehadaku.dl.domain.model.Subscription
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubscriptionRepositoryTest {

    private val key = stringPreferencesKey("subscriptions_v1")

    private class FakeDataStore : DataStore<Preferences> {
        private val state = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> = state
        override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences,
        ): Preferences {
            val updated = transform(state.value)
            state.value = updated
            return updated
        }
    }

    private fun legacyJson(
        last: Any,
        downloadedEpisodes: Any? = null,
    ): String = JSONArray().put(
        JSONObject().apply {
            put("name", "Blue Lock")
            put("url", "https://v2.samehadaku.how/anime/blue-lock/")
            put("slug", "blue-lock")
            put("last", last)
            put("total", 12)
            put("finished", false)
            if (downloadedEpisodes != null) put("downloadedEpisodes", downloadedEpisodes)
        },
    ).toString()

    @Test
    fun `reads old records with integer last and downloaded episodes`() = runBlocking {
        val store = FakeDataStore()
        store.edit {
            it[key] = legacyJson(last = 12, downloadedEpisodes = JSONArray(listOf(1, 3, 12)))
        }
        val subscription = SubscriptionRepository(store).currentSubscriptions().single()

        assertEquals(12.0, subscription.lastEpisode, 0.0)
        assertEquals(setOf(1.0, 3.0, 12.0), subscription.downloadedEpisodes)
    }

    @Test
    fun `old records without exact episodes expand whole numbers through last`() = runBlocking {
        val store = FakeDataStore()
        store.edit { it[key] = legacyJson(last = 7) }
        val subscription = SubscriptionRepository(store).currentSubscriptions().single()

        assertEquals(7.0, subscription.lastEpisode, 0.0)
        assertEquals((1..7).map { it.toDouble() }.toSet(), subscription.downloadedEpisodes)
    }

    @Test
    fun `records fractional specials without overwriting the whole episode`() = runBlocking {
        val store = FakeDataStore()
        store.edit {
            it[key] = legacyJson(
                last = 12.5,
                downloadedEpisodes = JSONArray(listOf(12, 12.5)),
            )
        }
        val repository = SubscriptionRepository(store)

        val subscription = repository.currentSubscriptions().single()

        assertEquals(12.5, subscription.lastEpisode, 0.0)
        assertEquals(setOf(12.0, 12.5), subscription.downloadedEpisodes)
        val saved = JSONArray(store.data.first()[key])
            .getJSONObject(0)
            .getJSONArray("downloadedEpisodes")
        val savedValues = (0 until saved.length()).map { saved.getDouble(it) }
        assertEquals(setOf(12.0, 12.5), savedValues.toSet())
        assertEquals(12.5, saved.getDouble(saved.length() - 1), 0.0)
    }

    @Test
    fun `recording 12_5 keeps 12 downloaded and advances last`() = runBlocking {
        val store = FakeDataStore()
        store.edit {
            it[key] = legacyJson(last = 12, downloadedEpisodes = JSONArray((1..12).toList()))
        }
        val repository = SubscriptionRepository(store)

        repository.recordDownloadedEpisode("blue-lock", 12.5)

        val subscription = repository.currentSubscriptions().single()
        assertEquals(12.5, subscription.lastEpisode, 0.0)
        assertTrue(12.0 in subscription.downloadedEpisodes)
        assertTrue(12.5 in subscription.downloadedEpisodes)

        val exported = JSONObject(repository.exportForBackup())
            .getJSONObject("progress")
            .getJSONObject("Blue Lock")
        assertEquals(12.5, exported.getDouble("last"), 0.0)
        val exportedArray = exported.getJSONArray("downloadedEpisodes")
        val exportedEpisodes = (0 until exportedArray.length())
            .map { exportedArray.getDouble(it) }
        assertTrue(12.0 in exportedEpisodes)
        assertTrue(12.5 in exportedEpisodes)
    }

    @Test
    fun `whole episode numbers stay integers in saved and exported json`() = runBlocking {
        val store = FakeDataStore()
        val repository = SubscriptionRepository(store)

        repository.addOrUpdate(
            Subscription(
                name = "One Piece",
                animeUrl = "https://v2.samehadaku.how/anime/one-piece/",
                slug = "one-piece",
                lastEpisode = 12.0,
                totalEpisodes = 12,
                downloadedEpisodes = (1..12).map { it.toDouble() }.toSet(),
            ),
        )

        val saved = JSONArray(store.data.first()[key]).getJSONObject(0)
        assertEquals(12, saved.get("last"))
        assertEquals(12, saved.getJSONArray("downloadedEpisodes").get(11))

        val exported = JSONObject(repository.exportForBackup())
            .getJSONObject("progress")
            .getJSONObject("One Piece")
        assertEquals(12, exported.get("last"))
        assertEquals(12, exported.getJSONArray("downloadedEpisodes").get(11))
    }

    @Test
    fun `imports script backup with fractional episode numbers`() = runBlocking {
        val store = FakeDataStore()
        val repository = SubscriptionRepository(store)
        val backup = JSONObject().apply {
            put("version", 1)
            put("subs", JSONArray(listOf("Blue Lock")))
            put("home", "https://v2.samehadaku.how")
            put(
                "progress",
                JSONObject().put(
                    "Blue Lock",
                    JSONObject().apply {
                        put("last", 12.5)
                        put("url", "https://v2.samehadaku.how/anime/blue-lock/")
                        put("total", 12)
                        put("downloadedEpisodes", JSONArray(listOf(12, 12.5)))
                    },
                ),
            )
        }

        val summary = repository.importFromScript(backup.toString())

        assertEquals(1, summary.imported)
        val subscription = repository.currentSubscriptions().single()
        assertEquals(12.5, subscription.lastEpisode, 0.0)
        assertEquals(setOf(12.0, 12.5), subscription.downloadedEpisodes)
    }
}
