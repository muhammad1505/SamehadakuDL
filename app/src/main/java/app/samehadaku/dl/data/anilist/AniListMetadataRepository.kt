package app.samehadaku.dl.data.anilist

import app.samehadaku.dl.core.Names
import app.samehadaku.dl.data.network.HttpClientFactory
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

data class AniListAnimeMetadata(
    val id: Int,
    val title: String,
    val totalEpisodes: Int,
)

/** `null` means the request failed; a non-null result with no media means no exact title match. */
data class AniListLookupResult(
    val media: AniListAnimeMetadata?,
)

/** Public metadata needs no AniList login or user token. */
@Singleton
class AniListMetadataRepository @Inject constructor(
    private val http: HttpClientFactory,
) {

    private val apiClient = http.plainClient.newBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var retryAfterMillis = 0L

    suspend fun findSeason(
        sourceTitles: List<String>,
        savedAniListId: Int? = null,
    ): AniListLookupResult? = withContext(Dispatchers.IO) {
        val titles = sourceTitles.map(String::trim).filter(String::isNotBlank).distinct()
        if (savedAniListId == null && titles.isEmpty()) return@withContext null
        if (System.currentTimeMillis() < retryAfterMillis) return@withContext null

        val queryTitle = titles.firstOrNull().orEmpty()
        val query = if (savedAniListId != null) ID_QUERY else SEARCH_QUERY
        val variables = if (savedAniListId != null) {
            JSONObject().put("id", savedAniListId)
        } else {
            JSONObject().put("search", queryTitle)
        }
        val payload = JSONObject()
            .put("query", query)
            .put("variables", variables)
            .toString()
        val request = Request.Builder()
            .url(API_URL)
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .header("User-Agent", USER_AGENT)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        try {
            apiClient.newCall(request).execute().use { response ->
                if (response.code == HTTP_TOO_MANY_REQUESTS) {
                    val retryAfterSeconds = response.header("Retry-After")
                        ?.toLongOrNull()
                        ?.coerceIn(1, MAX_RETRY_AFTER_SECONDS)
                        ?: DEFAULT_RETRY_AFTER_SECONDS
                    retryAfterMillis = System.currentTimeMillis() + retryAfterSeconds * 1000L
                    return@withContext null
                }
                if (!response.isSuccessful) {
                    retryAfterMillis = System.currentTimeMillis() + ERROR_RETRY_AFTER_MILLIS
                    return@withContext null
                }
                val body = response.body?.string()?.takeIf(String::isNotBlank)
                    ?: return@withContext null
                val root = JSONObject(body)
                if (root.has("errors")) {
                    retryAfterMillis = System.currentTimeMillis() + ERROR_RETRY_AFTER_MILLIS
                    return@withContext null
                }
                val data = root.optJSONObject("data") ?: return@withContext null

                if (savedAniListId != null) {
                    val saved = data.optJSONObject("Media")?.toMetadata()
                    return@withContext AniListLookupResult(saved?.takeIf { it.id == savedAniListId })
                }

                val media = data.optJSONObject("Page")
                    ?.optJSONArray("media")
                    ?: return@withContext AniListLookupResult(null)
                val match = (0 until media.length())
                    .mapNotNull { index -> media.optJSONObject(index)?.toCandidate() }
                    .firstOrNull { candidate ->
                        AniListTitleMatchPolicy.isExactSeasonMatch(titles, candidate.titles)
                    }
                AniListLookupResult(match?.metadata)
            }
        } catch (error: IOException) {
            retryAfterMillis = System.currentTimeMillis() + ERROR_RETRY_AFTER_MILLIS
            throw error
        }
    }

    private fun JSONObject.toCandidate(): Candidate? {
        val metadata = toMetadata() ?: return null
        val titleObject = optJSONObject("title")
        val titles = buildList {
            listOf("romaji", "english", "native", "userPreferred").forEach { key ->
                titleObject?.optString(key)?.takeIf { it.isNotBlank() && it != "null" }
                    ?.let(::add)
            }
            optJSONArray("synonyms")?.let { synonyms ->
                for (index in 0 until synonyms.length()) {
                    synonyms.optString(index).takeIf(String::isNotBlank)?.let(::add)
                }
            }
        }
        return Candidate(metadata, titles)
    }

    private fun JSONObject.toMetadata(): AniListAnimeMetadata? {
        val id = optInt("id", 0).takeIf { it > 0 } ?: return null
        val titleObject = optJSONObject("title")
        val title = sequenceOf("userPreferred", "english", "romaji", "native")
            .mapNotNull { key -> titleObject?.optString(key)?.takeIf { it.isNotBlank() && it != "null" } }
            .firstOrNull()
            .orEmpty()
        return AniListAnimeMetadata(
            id = id,
            title = title,
            totalEpisodes = optInt("episodes", 0).coerceIn(0, MAX_EPISODES),
        )
    }

    private data class Candidate(
        val metadata: AniListAnimeMetadata,
        val titles: List<String>,
    )

    private companion object {
        const val API_URL = "https://graphql.anilist.co"
        const val USER_AGENT = "SaKura-SamehadakuDL"
        const val HTTP_TOO_MANY_REQUESTS = 429
        const val DEFAULT_RETRY_AFTER_SECONDS = 60L
        const val MAX_RETRY_AFTER_SECONDS = 3600L
        const val ERROR_RETRY_AFTER_MILLIS = 60_000L
        const val MAX_EPISODES = 5000
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        val ID_QUERY = """
            query EpisodeMetadata(${'$'}id: Int) {
              Media(id: ${'$'}id, type: ANIME) {
                id title { romaji english native userPreferred } episodes
              }
            }
        """.trimIndent()
        val SEARCH_QUERY = """
            query EpisodeMetadata(${'$'}search: String) {
              Page(page: 1, perPage: 10) {
                media(search: ${'$'}search, type: ANIME, isAdult: false, sort: SEARCH_MATCH) {
                  id
                  title { romaji english native userPreferred }
                  synonyms
                  episodes
                }
              }
            }
        """.trimIndent()
    }
}

internal object AniListTitleMatchPolicy {
    fun isExactSeasonMatch(sourceTitles: Iterable<String>, aniListTitles: Iterable<String>): Boolean =
        sourceTitles.any { sourceTitle ->
            aniListTitles.any { aniListTitle -> Names.sameAnime(sourceTitle, aniListTitle) }
        }
}
