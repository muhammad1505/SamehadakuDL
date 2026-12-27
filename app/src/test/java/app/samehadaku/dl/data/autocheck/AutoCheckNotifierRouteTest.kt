package app.samehadaku.dl.data.autocheck

import app.samehadaku.dl.core.EpisodeNumbers
import app.samehadaku.dl.domain.model.Episode
import app.samehadaku.dl.domain.model.Subscription
import app.samehadaku.dl.domain.usecase.SubscriptionCheck
import app.samehadaku.dl.domain.usecase.SubscriptionCheckResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutoCheckNotifierRouteTest {

    private fun subscription(name: String) = Subscription(
        name = name,
        animeUrl = "https://samehadaku.how/anime/${name.lowercase()}/",
        slug = name.lowercase(),
        lastEpisode = 3.0,
    )

    private fun episode(number: Double) = Episode(
        number = number,
        url = "https://samehadaku.how/${EpisodeNumbers.format(number)}-episode/",
        slug = "",
    )

    @Test
    fun `picks the newest episode of the first anime with new episodes`() {
        val result = SubscriptionCheckResult(
            checks = listOf(
                SubscriptionCheck(
                    subscription("Blue Lock"),
                    listOf(episode(4.0), episode(5.0)),
                ),
                SubscriptionCheck(
                    subscription("Ao Ashi"),
                    listOf(episode(2.0)),
                ),
            ),
        )
        assertEquals("https://samehadaku.how/5-episode/", latestNewEpisodeUrl(result))
    }

    @Test
    fun `returns null when no new episode was found`() {
        assertNull(latestNewEpisodeUrl(SubscriptionCheckResult()))
    }

    @Test
    fun `skips episodes without a page url`() {
        val result = SubscriptionCheckResult(
            checks = listOf(
                SubscriptionCheck(
                    subscription("Blue Lock"),
                    listOf(Episode(number = 5.0, url = " ", slug = "")),
                ),
            ),
        )
        assertNull(latestNewEpisodeUrl(result))
    }
}
