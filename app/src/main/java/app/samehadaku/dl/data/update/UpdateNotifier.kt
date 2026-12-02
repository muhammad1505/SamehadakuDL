package app.samehadaku.dl.data.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.samehadaku.dl.MainActivity
import app.samehadaku.dl.R
import app.samehadaku.dl.data.notifications.NotificationRepository
import app.samehadaku.dl.domain.model.AppNotificationKind
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import timber.log.Timber

/**
 * Announces a published release while the app is closed. The same entry is
 * stored in the notification inbox so the Beranda bell can reopen it later.
 */
@Singleton
class UpdateNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val inbox: NotificationRepository,
) {

    suspend fun notifyUpdateAvailable(release: AppRelease) {
        val title = "Pembaruan ${release.version} tersedia"
        val text = release.notes.firstOrNull()
            ?: "Ketuk untuk melihat dan mengunduh versi terbaru."
        val bigText = buildString {
            if (release.notes.isNotEmpty()) {
                append(release.notes.joinToString("\n") { note -> "• $note" })
                append("\n\n")
            }
            append("Ketuk notifikasi ini untuk mengunduh dan memasang APK terbaru.")
        }
        inbox.add(
            kind = AppNotificationKind.INFO,
            title = title,
            message = bigText,
            route = MainActivity.ROUTE_SETTINGS,
        )
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        ensureChannel()
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_OPEN_ROUTE, MainActivity.ROUTE_SETTINGS)
            // The dialog asks GitHub again, so tapping the notification answers
            // with the download sheet instead of an empty settings card.
            putExtra(MainActivity.EXTRA_CHECK_UPDATE, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .build()
        runCatching { manager.notify(NOTIFICATION_ID, notification) }
            .onFailure { Timber.w(it, "Failed to post update notification") }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Pembaruan aplikasi",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Rilis baru Samehadaku DL yang bisa diunduh langsung dari aplikasi."
        }
        manager.createNotificationChannel(channel)
    }

    private companion object {
        const val CHANNEL_ID = "app_updates"
        const val NOTIFICATION_ID = 4204
    }
}
