package app.samehadaku.dl.data.subscriptions

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.samehadaku.dl.domain.model.Subscription
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SubscriptionRepositoryTest {

    @Test
    fun `legacy subscription data reads and saves AniList metadata compatibly`() = runBlocking {
        val dataFile = Files.createTempDirectory("samehadaku-subscriptions").resolve("prefs").toFile()
        val dataStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
            produceFile = { dataFile },
        )
        val key = stringPreferencesKey("subscriptions_v1")
        dataStore.edit { preferences ->
            preferences[key] = """[{"name":"One Piece","url":"https://example.test/anime/one-piece/","slug":"one-piece","last":4,"total":12,"finished":false}]"""
        }

        val repository = SubscriptionRepository(dataStore)
        val legacy = repository.currentSubscriptions().single()
        assertEquals(12, legacy.totalEpisodes)
        assertEquals(0, legacy.availableEpisodeCount)
        assertNull(legacy.aniListId)
        assertEquals(0L, legacy.aniListCheckedAt)

        repository.addOrUpdate(
            legacy.copy(
                totalEpisodes = 24,
                availableEpisodeCount = 12,
                aniListId = 21,
                aniListCheckedAt = 1_700_000_000_000L,
            ),
        )
        val updated = repository.currentSubscriptions().single()
        assertEquals(24, updated.totalEpisodes)
        assertEquals(12, updated.availableEpisodeCount)
        assertEquals(21, updated.aniListId ?: 0)
        assertEquals(1_700_000_000_000L, updated.aniListCheckedAt)

        dataFile.delete()
        dataFile.parentFile?.delete()
        Unit
    }
}
