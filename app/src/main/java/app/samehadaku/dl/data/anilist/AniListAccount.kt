package app.samehadaku.dl.data.anilist

import android.content.Context
import android.net.Uri
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

@Singleton
class AniListAccount @Inject constructor(@ApplicationContext private val context: Context) {
    // Separate from exported preferences. Never put the bearer token in WorkManager.
    private val prefs = context.getSharedPreferences("anilist_account", Context.MODE_PRIVATE)
    private val active = MutableStateFlow(prefs.contains("token"))
    val connected = active.asStateFlow()

    fun authorizationUri(): Uri {
        val state = UUID.randomUUID().toString()
        prefs.edit().putString("state", state).putLong("started", System.currentTimeMillis()).apply()
        // The implicit grant uses the callback registered for this client on AniList.
        return Uri.parse("https://anilist.co/api/v2/oauth/authorize").buildUpon()
            .appendQueryParameter("client_id", "62411")
            .appendQueryParameter("response_type", "token")
            .appendQueryParameter("state", state).build()
    }

    @Synchronized
    fun accept(uri: Uri): Boolean {
        if (uri.scheme != "sakura" || uri.encodedAuthority != "anilist" || !uri.path.isNullOrEmpty()) return false
        val expected = prefs.getString("state", null) ?: return false
        val params = Uri.parse("https://localhost/?" + uri.encodedFragment.orEmpty())
        if ((params.getQueryParameter("state") ?: uri.getQueryParameter("state")) != expected) return false
        prefs.edit().remove("state").apply()
        if (System.currentTimeMillis() - prefs.getLong("started", 0) !in 0L..900_000L) return false
        val token = params.getQueryParameter("access_token")?.takeIf { it.isNotBlank() } ?: return false
        prefs.edit().putString("token", token).putString("session", UUID.randomUUID().toString()).apply()
        active.value = true
        return true
    }

    @Synchronized
    fun disconnect() {
        prefs.edit().clear().apply()
        active.value = false
    }

    @Synchronized
    internal fun expire(session: String) {
        if (session == prefs.getString("session", null)) disconnect()
    }

    @Synchronized
    internal fun token(session: String): String? =
        if (session == prefs.getString("session", null)) prefs.getString("token", null) else null

    fun completed(title: String, number: Double?) {
        val session = prefs.getString("session", null) ?: return
        val episode = number?.toInt() ?: return
        if (title.isBlank() || episode < 1 || episode.toDouble() != number) return
        val work = OneTimeWorkRequestBuilder<AniListProgressWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInputData(workDataOf("session" to session, "title" to title.take(256), "episode" to episode))
            .build()
        WorkManager.getInstance(context).enqueue(work)
    }
}
