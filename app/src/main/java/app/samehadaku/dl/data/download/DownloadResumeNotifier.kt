package app.samehadaku.dl.data.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.samehadaku.dl.MainActivity
import app.samehadaku.dl.R
import timber.log.Timber

/**
 * Tells the user that downloads survived a reboot but the platform refuses to
 * launch a dataSync foreground service straight from BOOT_COMPLETED (Android 15+).
 * Tapping the notification opens the download queue in the foreground, where the
 * normal service start is allowed and the queued tasks continue from their `.part`.
 */
object DownloadResumeNotifier {

    private const val NOTIFICATION_ID = 2003
    private const val REQUEST_OPEN = 3005

    fun notifyPending(context: Context, count: Int) {
        if (count <= 0) return
        ensureChannel(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_ROUTE, MainActivity.ROUTE_QUEUE)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_OPEN,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, DownloadService.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle("Unduhan menunggu dilanjutkan")
            .setContentText("$count episode belum selesai. Ketuk untuk melanjutkan.")
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .addAction(0, "Lanjutkan", pendingIntent)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (error: SecurityException) {
            // Notification permission denied: opening the app still resumes the queue.
            Timber.w(error, "Izin notifikasi ditolak untuk pengingat lanjut unduhan")
        }
    }

    fun cancel(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID) }
    }

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(DownloadService.CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            DownloadService.CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notification_channel_description)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }
}
