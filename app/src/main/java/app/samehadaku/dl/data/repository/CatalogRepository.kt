package app.samehadaku.dl.data.repository

import app.samehadaku.dl.domain.model.AnimeSearchResult
import app.samehadaku.dl.domain.model.CatalogMode
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import timber.log.Timber

/**
 * Beranda catalog with both sites at once. Samehadaku and Kuramanime are read in
 * parallel and interleaved, so neither source can bury the other; a site that fails
 * only removes its own cards.
 */
@Singleton
class CatalogRepository @Inject constructor(
    private val samehadaku: SiteRepositoryImpl,
    private val kuramanime: KuramanimeRepository,
) {

    suspend fun load(mode: CatalogMode, page: Int = 1): List<AnimeSearchResult> = coroutineScope {
        val samehadakuPage = async { resultOf { samehadaku.loadCatalog(mode, page) } }
        val kuramanimePage = async { resultOf { kuramanime.loadCatalog(mode, page) } }
        val first = samehadakuPage.await()
        val second = kuramanimePage.await()

        val merged = interleave(
            first.getOrNull().orEmpty(),
            second.getOrNull().orEmpty(),
        ).distinctBy { it.slug }

        if (merged.isNotEmpty()) {
            merged
        } else {
            (first.exceptionOrNull() ?: second.exceptionOrNull())?.let { throw it }
            emptyList()
        }
    }

    private fun interleave(
        first: List<AnimeSearchResult>,
        second: List<AnimeSearchResult>,
    ): List<AnimeSearchResult> {
        val merged = ArrayList<AnimeSearchResult>(first.size + second.size)
        for (index in 0 until maxOf(first.size, second.size)) {
            first.getOrNull(index)?.let { merged += it }
            second.getOrNull(index)?.let { merged += it }
        }
        return merged
    }

    private inline fun <T> resultOf(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        Timber.w(error, "Katalog salah satu situs gagal")
        Result.failure(error)
    }
}
