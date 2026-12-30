package app.samehadaku.dl.data.download

import app.samehadaku.dl.domain.model.DownloadState
import app.samehadaku.dl.domain.model.DownloadTask

/**
 * Pure scheduling rules for the download queue. Kept outside [DownloadQueue] so
 * parallel slots and task selection can be unit tested without Android.
 */
object DownloadQueuePolicy {

    /** How many new downloads may start right now. */
    fun freeSlots(activeCount: Int, concurrency: Int): Int =
        (concurrency.coerceAtLeast(1) - activeCount.coerceAtLeast(0)).coerceAtLeast(0)

    /** First queued task that has no running job yet, in list order. */
    fun nextQueued(tasks: List<DownloadTask>, activeIds: Set<String>): DownloadTask? =
        tasks.firstOrNull { task ->
            task.state == DownloadState.QUEUED && task.id !in activeIds
        }

    /**
     * Tasks that can start in parallel right now, in queue order, without
     * exceeding [concurrency] including the tasks already [activeIds].
     */
    fun nextBatch(
        tasks: List<DownloadTask>,
        activeIds: Set<String>,
        concurrency: Int,
    ): List<DownloadTask> {
        val slots = freeSlots(activeIds.size, concurrency)
        if (slots == 0) return emptyList()
        val taken = activeIds.toMutableSet()
        val batch = mutableListOf<DownloadTask>()
        while (batch.size < slots) {
            val next = nextQueued(tasks, taken) ?: break
            taken += next.id
            batch += next
        }
        return batch
    }

    const val MAX_NETWORK_RETRIES = 5

    /** A failure during a lost or switched network is worth another try. */
    fun shouldRetryForNetwork(
        state: DownloadState,
        online: Boolean,
        networkChanged: Boolean,
        retries: Int,
    ): Boolean =
        (state == DownloadState.FAILED || state == DownloadState.SKIPPED) &&
            (!online || networkChanged) &&
            retries < MAX_NETWORK_RETRIES
}
