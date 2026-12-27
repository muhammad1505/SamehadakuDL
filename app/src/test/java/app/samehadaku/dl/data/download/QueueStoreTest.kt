package app.samehadaku.dl.data.download

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import app.samehadaku.dl.domain.model.DownloadState
import app.samehadaku.dl.domain.model.DownloadTask
import app.samehadaku.dl.domain.model.Host
import app.samehadaku.dl.domain.model.VideoFormat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class QueueStoreTest {

    private val key = stringPreferencesKey("download_queue")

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

    private fun task(id: String, episode: Double) = DownloadTask(
        id = id,
        episodeUrl = "https://v2.samehadaku.how/blue-lock-episode-$episode/",
        episodeNumber = episode,
        animeSlug = "blue-lock",
        format = VideoFormat.MKV,
        resolution = "1080p",
        preferredHost = Host.PIXELDRAIN,
        state = DownloadState.PAUSED,
        bytesDone = 100L,
        totalBytes = 1_000L,
    )

    @Test
    fun `saves fractional episodes and reads them back`() = runBlocking {
        val store = FakeDataStore()
        val queueStore = QueueStore(store)
        val tasks = listOf(task("a", 12.0), task("b", 12.5))

        queueStore.save(tasks)

        val raw = store.data.first()[key].orEmpty()
        val array = JSONArray(raw)
        assertEquals(2, array.length())
        assertEquals(12, array.getJSONObject(0).get("episodeNumber"))
        assertEquals(12.5, array.getJSONObject(1).getDouble("episodeNumber"), 0.0)

        val loaded = queueStore.load()
        assertEquals(listOf("a", "b"), loaded.map { it.id })
        assertEquals(listOf(12.0, 12.5), loaded.map { it.episodeNumber })
    }

    @Test
    fun `loads legacy integer episode numbers`() = runBlocking {
        val store = FakeDataStore()
        val legacy = JSONArray().put(
            JSONObject().apply {
                put("id", "old")
                put("episodeUrl", "https://v2.samehadaku.how/blue-lock-episode-7/")
                put("episodeNumber", 7)
                put("animeSlug", "blue-lock")
                put("format", "MKV")
                put("resolution", "720p")
                put("preferredHost", "PIXELDRAIN")
                put("state", "PAUSED")
                put("bytesDone", 5L)
                put("totalBytes", 10L)
                put("failureReasons", JSONArray())
            },
        )
        store.edit { it[key] = legacy.toString() }

        val loaded = QueueStore(store).load().single()

        assertEquals(7.0, loaded.episodeNumber, 0.0)
        assertEquals(DownloadState.PAUSED, loaded.state)
    }

    @Test
    fun `missing episode number falls back to one`() = runBlocking {
        val store = FakeDataStore()
        val legacy = JSONArray().put(
            JSONObject().apply {
                put("id", "old")
                put("episodeUrl", "https://v2.samehadaku.how/blue-lock-episode-1/")
                put("animeSlug", "blue-lock")
                put("format", "MKV")
                put("resolution", "720p")
                put("preferredHost", "PIXELDRAIN")
                put("state", "PAUSED")
                put("failureReasons", JSONArray())
            },
        )
        store.edit { it[key] = legacy.toString() }

        assertEquals(1.0, QueueStore(store).load().single().episodeNumber, 0.0)
    }
}
