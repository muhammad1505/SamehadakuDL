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
import org.json.JSONException
import org.json.JSONObject

data class AniListAnimeMetadata(
    val id: Int,
    val title: String,
    val totalEpisodes: Int,
    val status: String? = null,
    val malId: Int = 0,
) {
    /** AniList marks a season FINISHED only after its last episode aired. */
    val isFinishedAiring: Boolean
        get() = status.equals("FINISHED", ignoreCase = true)
}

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

        if (savedAniListId != null) {
            when (
                val result = query(
                    query = ID_QUERY,
                    variables = JSONObject().put("id", savedAniListId),
                )
            ) {
                is QueryResult.Success -> {
                    val saved = result.data.optJSONObject("Media")
                        ?.toMetadata()
                        ?.takeIf { it.id == savedAniListId }
                    if (saved != null) return@withContext AniListLookupResult(saved)
                    // A deleted or changed AniList id falls back to a fresh title search.
                }
                QueryResult.Failed -> return@withContext null
            }
        }

        if (titles.isEmpty()) return@withContext AniListLookupResult(null)
        for (queryTitle in AniListTitleMatchPolicy.searchQueries(titles.first())) {
            when (
                val result = query(
                    query = SEARCH_QUERY,
                    variables = JSONObject().put("search", queryTitle),
                )
            ) {
                is QueryResult.Success -> {
                    val media = result.data.optJSONObject("Page")
                        ?.optJSONArray("media")
                        ?: continue
                    val match = (0 until media.length())
                        .mapNotNull { index -> media.optJSONObject(index)?.toCandidate() }
                        .firstOrNull { candidate ->
                            AniListTitleMatchPolicy.isExactSeasonMatch(titles, candidate.titles)
                        }
                    if (match != null) return@withContext AniListLookupResult(match.metadata)
                }
                QueryResult.Failed -> return@withContext null
            }
        }
        return@withContext AniListLookupResult(null)
    }

    private fun query(query: String, variables: JSONObject): QueryResult {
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
                    return QueryResult.Failed
                }
                if (!response.isSuccessful && response.code != HTTP_NOT_FOUND) {
                    retryAfterMillis = System.currentTimeMillis() + ERROR_RETRY_AFTER_MILLIS
                    return QueryResult.Failed
                }
                val body = response.body?.string()?.takeIf(String::isNotBlank)
                if (body == null) {
                    retryAfterMillis = System.currentTimeMillis() + ERROR_RETRY_AFTER_MILLIS
                    return QueryResult.Failed
                }
                val root = JSONObject(body)
                val missingMedia = isMissingMedia(root)
                if ((root.has("errors") || !response.isSuccessful) && !missingMedia) {
                    retryAfterMillis = System.currentTimeMillis() + ERROR_RETRY_AFTER_MILLIS
                    return QueryResult.Failed
                }
                val data = root.optJSONObject("data")
                if (data == null) {
                    retryAfterMillis = System.currentTimeMillis() + ERROR_RETRY_AFTER_MILLIS
                    return QueryResult.Failed
                }
                return QueryResult.Success(data)
            }
        } catch (error: IOException) {
            retryAfterMillis = System.currentTimeMillis() + ERROR_RETRY_AFTER_MILLIS
            throw error
        } catch (_: JSONException) {
            retryAfterMillis = System.currentTimeMillis() + ERROR_RETRY_AFTER_MILLIS
            return QueryResult.Failed
        }
    }

    /**
     * AniList answers a deleted or invalid id with an error plus `data.Media: null`.
     * That is a definitive "no such media", not a transient failure, so the caller
     * may fall back to a title search instead of waiting for the retry backoff.
     */
    private fun isMissingMedia(root: JSONObject): Boolean {
        val data = root.optJSONObject("data") ?: return false
        return data.has("Media") && data.isNull("Media")
    }

    private sealed interface QueryResult {
        data class Success(val data: JSONObject) : QueryResult
        data object Failed : QueryResult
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
            malId = optInt("idMal", 0),
            title = title,
            totalEpisodes = optInt("episodes", 0).coerceIn(0, MAX_EPISODES),
            status = optString("status")
                .takeIf { it.isNotBlank() && it != "null" },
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
        const val HTTP_NOT_FOUND = 404
        const val DEFAULT_RETRY_AFTER_SECONDS = 60L
        const val MAX_RETRY_AFTER_SECONDS = 3600L
        const val ERROR_RETRY_AFTER_MILLIS = 60_000L
        const val MAX_EPISODES = 5000
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        val ID_QUERY = """
            query EpisodeMetadata(${'$'}id: Int) {
              Media(id: ${'$'}id, type: ANIME) {
                id idMal title { romaji english native userPreferred } episodes status
              }
            }
        """.trimIndent()
        val SEARCH_QUERY = """
            query EpisodeMetadata(${'$'}search: String) {
              Page(page: 1, perPage: 10) {
                media(search: ${'$'}search, type: ANIME, isAdult: false, sort: SEARCH_MATCH) {
                  id
                  idMal
                  title { romaji english native userPreferred }
                  synonyms
                  episodes
                  status
                }
              }
            }
        """.trimIndent()
    }
}

internal object AniListTitleMatchPolicy {
    /** Bump when title/search matching changes so saved no-match caches retry. */
    const val MATCH_VERSION = 1

    fun isExactSeasonMatch(sourceTitles: Iterable<String>, aniListTitles: Iterable<String>): Boolean =
        sourceTitles.any { sourceTitle ->
            aniListTitles.any { aniListTitle -> Names.sameAnime(sourceTitle, aniListTitle) }
        }

    /**
     * AniList's search rejects shorthand such as `Oshi no Ko S2` and noisy page
     * titles such as `... Subtitle Indonesia`, while `Season 2` finds the season.
     * The exact season check still compares the full original source titles.
     */
    fun searchQuery(sourceTitle: String): String = sourceTitle
        .replace(ORDINAL_SEASON) { "Season ${it.groupValues[1]}" }
        .replace(SEASON_NUMBER) { "Season ${it.groupValues[1]}" }
        .replace(SHORT_SEASON) { "Season ${it.groupValues[1]}" }
        .replace(SEARCH_NOISE, " ")
        .replace(WHITESPACE, " ")
        .trim()
        .ifBlank { sourceTitle.trim() }

    /**
     * AniList treats a joined romanization as a different search term
     * (`Ao Ashi Season 2` finds nothing while `AoAshi Season 2` finds the season).
     * Try the normalized title first and a joined base fallback only when it
     * produced no exact match.
     */
    fun searchQueries(sourceTitle: String): List<String> {
        val primary = searchQuery(sourceTitle)
        val season = SEASON_TAIL.find(primary)
        val compact = if (season != null) {
            val base = primary.substring(0, season.range.first).replace(WHITESPACE, "")
            if (base.isBlank()) primary else "$base ${season.value}"
        } else {
            primary.replace(WHITESPACE, "")
        }
        return if (compact.isBlank() || compact == primary) {
            listOf(primary)
        } else {
            listOf(primary, compact)
        }
    }

    private val SEASON_TAIL = Regex("\\bSeason\\s+\\d+$", RegexOption.IGNORE_CASE)
    private val ORDINAL_SEASON =
        Regex("\\b(\\d+)(?:st|nd|rd|th)\\s*[-_.]?\\s*season\\b", RegexOption.IGNORE_CASE)
    private val SEASON_NUMBER =
        Regex("\\bseason\\s*[-_.]?\\s*(\\d+)\\b", RegexOption.IGNORE_CASE)
    private val SHORT_SEASON = Regex("\\bs\\s*[-_.]?\\s*(\\d+)\\b", RegexOption.IGNORE_CASE)
    private val SEARCH_NOISE = Regex(
        "\\b(?:nonton|download|streaming|lengkap|batch|anime|sub|subtitle|indonesia|indo)\\b",
        RegexOption.IGNORE_CASE,
    )
    private val WHITESPACE = Regex("\\s+")
}
