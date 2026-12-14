package app.samehadaku.dl.presentation.player

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

/**
 * Screencast helper.
 *
 * SaKura has no Cast receiver of its own, and its streams need the app as a
 * referer, so the player explains mirroring and hands the user to the system
 * cast panel instead of pretending to push the video to a TV.
 */
internal object CastSupport {

    /** Opens the system cast settings, or a nearby page when that one is missing. */
    fun openSystemCastSettings(context: Context): Boolean {
        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                add(Intent(Settings.ACTION_CAST_SETTINGS))
            }
            add(Intent(Settings.ACTION_WIRELESS_SETTINGS))
            add(Intent(Settings.ACTION_SETTINGS))
        }
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(intent) }.isSuccess) return true
        }
        return false
    }
}
