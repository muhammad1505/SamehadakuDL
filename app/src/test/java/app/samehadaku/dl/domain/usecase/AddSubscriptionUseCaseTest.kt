package app.samehadaku.dl.domain.usecase

import app.samehadaku.dl.data.network.FetchFailureException
import app.samehadaku.dl.domain.model.DetectionResult
import app.samehadaku.dl.domain.model.Episode
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class AddSubscriptionUseCaseTest {

    private fun detection(isListPage: Boolean) = DetectionResult(
        sourceUrl = "https://samehadaku.casa/anime/baru/",
        finalUrl = "https://samehadaku.casa/anime/baru/",
        animeSlug = "baru",
        episodes = listOf(
            Episode(
                number = 1.0,
                url = "https://samehadaku.casa/baru-episode-1/",
                slug = "baru-episode-1",
            ),
        ),
        isListPage = isListPage,
    )

    @Test
    fun `anime page with one episode can be followed`() {
        requireFollowableListPage(detection(isListPage = true))
    }

    @Test
    fun `single episode url is rejected with list page hint`() {
        try {
            requireFollowableListPage(detection(isListPage = false))
            fail("Expected FetchFailureException")
        } catch (error: FetchFailureException) {
            assertEquals(
                "Tempel URL halaman anime (contoh: .../anime/judul/), bukan URL satu episode.",
                error.message,
            )
        }
    }
}
