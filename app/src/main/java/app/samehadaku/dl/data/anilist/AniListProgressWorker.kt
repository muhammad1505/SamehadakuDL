package app.samehadaku.dl.data.anilist

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.samehadaku.dl.data.network.HttpClientFactory
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.json.JSONException

@EntryPoint
@InstallIn(SingletonComponent::class)
interface AniListSyncDependencies {
    fun account(): AniListAccount
    fun metadata(): AniListMetadataRepository
    fun http(): HttpClientFactory
}

class AniListProgressWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private val deps = EntryPointAccessors.fromApplication(applicationContext, AniListSyncDependencies::class.java)

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        // Two offline completions can arrive out of order when the device reconnects.
        lock.withLock {
            val session = inputData.getString("session") ?: return@withLock Result.failure()
            val token = deps.account().token(session) ?: return@withLock Result.success()
            val episode = inputData.getInt("episode", 0)
            val title = inputData.getString("title") ?: return@withLock Result.failure()
            try {
                val lookup = deps.metadata().findSeason(listOf(title)) ?: return@withLock retryLater()
                val media = lookup.media ?: return@withLock Result.success()
                val variables = JSONObject().put("id", media.id)
                val remote = request(token, QUERY, variables).getJSONObject("Media")
                val entry = remote.optJSONObject("mediaListEntry")
                val total = remote.optInt("episodes")
                val status = nextListStatus(episode, total, entry?.optInt("progress") ?: 0, entry?.optString("status"))
                    ?: return@withLock Result.success()
                if (deps.account().token(session) != token) return@withLock Result.success()
                variables.put("progress", episode)
                variables.put("status", status)
                request(token, SAVE, variables).getJSONObject("SaveMediaListEntry")
                Result.success()
            } catch (e: ApiFailure) {
                if (e.code == 401) deps.account().expire(session)
                if (e.code == 429 || e.code >= 500) retryLater() else Result.failure()
            } catch (_: IOException) {
                retryLater()
            } catch (_: JSONException) {
                Result.failure()
            }
        }
    }

    private fun retryLater() = if (runAttemptCount < 6) Result.retry() else Result.failure()

    private fun request(token: String, query: String, variables: JSONObject): JSONObject {
        val payload = JSONObject().put("query", query).put("variables", variables)
        val request = Request.Builder().url("https://graphql.anilist.co")
            .header("Authorization", "Bearer $token")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        return deps.http().plainClient.newCall(request).execute().use {
            if (!it.isSuccessful) throw ApiFailure(it.code)
            val response = JSONObject(it.body?.string().orEmpty())
            if (response.has("errors")) throw ApiFailure(response.getJSONArray("errors").getJSONObject(0).optInt("status", 400))
            response.getJSONObject("data")
        }
    }

    private class ApiFailure(val code: Int) : IOException()

    private companion object {
        val lock = Mutex()
        const val QUERY = "query(\$id:Int!){Media(id:\$id,type:ANIME){episodes mediaListEntry{progress status}}}"
        const val SAVE = "mutation(\$id:Int!,\$progress:Int!,\$status:MediaListStatus!){SaveMediaListEntry(mediaId:\$id,progress:\$progress,status:\$status){id}}"
    }
}

/** A rewatch keeps its own status. An existing completion stays final. */
internal fun nextListStatus(episode: Int, total: Int, progress: Int, status: String?): String? {
    if (episode <= progress || episode <= 0 || (total > 0 && episode > total) || status == "COMPLETED") return null
    return when {
        episode == total -> "COMPLETED"
        status == "REPEATING" -> "REPEATING"
        else -> "CURRENT"
    }
}
