package app.samehadaku.dl.data.skip

import app.samehadaku.dl.data.anilist.AniListMetadataRepository
import app.samehadaku.dl.data.network.HttpClientFactory
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONException
import org.json.JSONObject
import timber.log.Timber

data class SkipInterval(val label: String, val startMs: Long, val endMs: Long)

/** Opening/ending times from the AniSkip community database, keyed by MyAnimeList id. */
@Singleton
class AniSkipRepository @Inject constructor(
    private val clients: HttpClientFactory,
    private val aniList: AniListMetadataRepository,
) {
    private val cache = ConcurrentHashMap<String, List<SkipInterval>>()

    suspend fun find(title: String, folder: String, durationMs: Long): List<SkipInterval> =
        withContext(Dispatchers.IO) {
            val (anime, episode) = AniSkipParser.episodeOf(title, folder)
                ?: return@withContext emptyList()
            val seconds = durationMs / 1000
            val key = "$anime|$episode|$seconds"
            cache[key]?.let { return@withContext it }
            try {
                val malId = aniList.findSeason(listOf(anime))?.media?.malId ?: 0
                if (malId <= 0) return@withContext emptyList()
                val url = "https://api.aniskip.com/v2/skip-times/$malId/$episode" +
                    "?types[]=op&types[]=ed&types[]=mixed-op&types[]=mixed-ed&episodeLength=$seconds"
                clients.plainClient.newCall(Request.Builder().url(url).build()).execute()
                    .use { response ->
                        val found = when {
                            response.isSuccessful ->
                                AniSkipParser.intervals(response.body?.string().orEmpty())
                            response.code == 404 -> emptyList()
                            else -> return@withContext emptyList()
                        }
                        cache[key] = found
                        found
                    }
            } catch (error: IOException) {
                Timber.w("AniSkip gagal: %s", error.message)
                emptyList()
            } catch (error: JSONException) {
                Timber.w("AniSkip: jawaban tidak dikenali")
                emptyList()
            }
        }
}

internal object AniSkipParser {
    private val EPISODE = Regex("""(?i)^(.*?)[\s\-–:]*\bEpisode\s+(\d+(?:\.\d+)?)""")

    fun episodeOf(title: String, folder: String): Pair<String, Int>? {
        val match = EPISODE.find(title) ?: return null
        val number = match.groupValues[2].toIntOrNull() ?: return null
        val anime = match.groupValues[1].trim().ifBlank { folder.trim() }
        return if (anime.isBlank()) null else anime to number
    }

    fun intervals(json: String): List<SkipInterval> {
        val results = JSONObject(json).optJSONArray("results") ?: return emptyList()
        return (0 until results.length()).mapNotNull { index ->
            val item = results.optJSONObject(index) ?: return@mapNotNull null
            val range = item.optJSONObject("interval") ?: return@mapNotNull null
            val opening = item.optString("skipType").endsWith("op")
            val start = (range.optDouble("startTime", 0.0) * 1000).roundToLong()
            val end = (range.optDouble("endTime", 0.0) * 1000).roundToLong()
            SkipInterval(if (opening) "Lewati Opening" else "Lewati Ending", start, end)
                .takeIf { end > start }
        }
    }
}
