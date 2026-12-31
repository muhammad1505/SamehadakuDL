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
        prefs.edit().putLong("started", System.currentTimeMillis()).apply()
        // AniList documents only client_id and response_type for the implicit grant and
        // does not promise to return a state value, so none is sent or required.
        return Uri.parse("https://anilist.co/api/v2/oauth/authorize").buildUpon()
            .appendQueryParameter("client_id", "62411")
            .appendQueryParameter("response_type", "token").build()
    }

    @Synchronized
    fun accept(uri: Uri): Boolean {
        if (uri.scheme != "sakura" || uri.encodedAuthority != "anilist") return false
        if (uri.path.orEmpty().trim('/').isNotEmpty()) return false
        // Only accept a token shortly after the user tapped "Hubungkan", and only once.
        val started = prefs.getLong("started", 0L)
        if (started == 0L || System.currentTimeMillis() - started !in 0L..900_000L) return false
        val params = Uri.parse("https://localhost/?" + uri.encodedFragment.orEmpty())
        val token = params.getQueryParameter("access_token")?.takeIf { it.isNotBlank() } ?: return false
        prefs.edit().remove("started").apply()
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
