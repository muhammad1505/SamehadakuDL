package app.samehadaku.dl.data.download

import app.samehadaku.dl.domain.model.DownloadState
import app.samehadaku.dl.domain.model.DownloadTask
import app.samehadaku.dl.domain.model.Host
import app.samehadaku.dl.domain.model.VideoFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadQueuePolicyTest {

    private fun task(
        id: String,
        state: DownloadState = DownloadState.QUEUED,
    ) = DownloadTask(
        id = id,
        episodeUrl = "https://v2.samehadaku.how/blue-lock-episode-$id/",
        episodeNumber = 1.0,
        animeSlug = "blue-lock",
        format = VideoFormat.MKV,
        resolution = "1080p",
        preferredHost = Host.PIXELDRAIN,
        state = state,
    )

    @Test
    fun `free slots respect concurrency and active jobs`() {
        assertEquals(2, DownloadQueuePolicy.freeSlots(activeCount = 0, concurrency = 2))
        assertEquals(1, DownloadQueuePolicy.freeSlots(activeCount = 1, concurrency = 2))
        assertEquals(0, DownloadQueuePolicy.freeSlots(activeCount = 2, concurrency = 2))
        assertEquals(0, DownloadQueuePolicy.freeSlots(activeCount = 3, concurrency = 2))
        // Invalid values never produce more than one parallel slot.
        assertEquals(1, DownloadQueuePolicy.freeSlots(activeCount = 0, concurrency = 0))
        assertEquals(1, DownloadQueuePolicy.freeSlots(activeCount = -1, concurrency = 0))
    }

    @Test
    fun `next queued skips active, paused, and finished tasks`() {
        val tasks = listOf(
            task("a", DownloadState.DOWNLOADING),
            task("b", DownloadState.PAUSED),
            task("c", DownloadState.DONE),
            task("d", DownloadState.QUEUED),
            task("e", DownloadState.QUEUED),
        )

        assertEquals("d", DownloadQueuePolicy.nextQueued(tasks, setOf("a"))?.id)
        assertEquals("e", DownloadQueuePolicy.nextQueued(tasks, setOf("a", "d"))?.id)
        assertNull(DownloadQueuePolicy.nextQueued(tasks, setOf("a", "d", "e")))
        assertNull(
            DownloadQueuePolicy.nextQueued(
                listOf(task("p", DownloadState.PAUSED), task("f", DownloadState.FAILED)),
                emptySet(),
            ),
        )
    }

    @Test
    fun `parallel batch starts queued tasks in order up to the limit`() {
        val tasks = listOf(
            task("a", DownloadState.DOWNLOADING),
            task("b", DownloadState.QUEUED),
            task("c", DownloadState.PAUSED),
            task("d", DownloadState.QUEUED),
            task("e", DownloadState.QUEUED),
        )

        assertEquals(
            listOf("b", "d"),
            DownloadQueuePolicy.nextBatch(tasks, activeIds = setOf("a"), concurrency = 3)
                .map { it.id },
        )
        assertEquals(
            listOf("b"),
            DownloadQueuePolicy.nextBatch(tasks, activeIds = setOf("a"), concurrency = 2)
                .map { it.id },
        )
        assertEquals(
            emptyList<String>(),
            DownloadQueuePolicy.nextBatch(tasks, activeIds = setOf("a", "b"), concurrency = 2)
                .map { it.id },
        )
        assertEquals(
            listOf("b", "d", "e"),
            DownloadQueuePolicy.nextBatch(tasks, activeIds = emptySet(), concurrency = 3)
                .map { it.id },
        )
    }
}
