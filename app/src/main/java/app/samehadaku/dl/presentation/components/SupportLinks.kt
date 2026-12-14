package app.samehadaku.dl.presentation.components

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Voluntary support links. The app never sells anything in-app: opening the
 * reminder hands the page to the browser, so no payment code runs inside SaKura.
 */
object SupportLinks {
    const val SAWERIA_URL = "https://saweria.co/muhammad1505"

    fun openSaweria(context: Context) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(SAWERIA_URL))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}
