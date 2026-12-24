package com.vidsave.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

/** Keeps the app alive while a video downloads, so people can leave the app or lock the phone. */
class DownloadService : Service() {
    private val wakeLock by lazy {
        getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "VidSave:download")
    }

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(PROGRESS_ID, notification(this, "Downloading video…").setOngoing(true).build())
        if (!wakeLock.isHeld) wakeLock.acquire(MAX_WAKE_MS)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        if (wakeLock.isHeld) wakeLock.release()
    }

    companion object {
        private const val PROGRESS_ID = 1
        private const val MAX_WAKE_MS = 2 * 60 * 60 * 1000L

        // Not tied to the screen: closing it doesn't cancel the download.
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        /** Downloads the video and returns its file name. */
        suspend fun download(context: Context, link: String, onStatus: (String) -> Unit): String {
            val service = Intent(context, DownloadService::class.java)
            context.startService(service)
            return scope.async {
                try {
                    val video = VideoDownloader(context).download(link) { status ->
                        scope.launch(Dispatchers.Main) { onStatus(status) }
                    }
                    val open = Intent(Intent.ACTION_VIEW, video.uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    notifyResult(context, "Saved to Downloads", video.name, open)
                    video.name
                } catch (e: Exception) {
                    notifyResult(context, "Download failed", e.message.orEmpty(), Intent(context, MainActivity::class.java))
                    throw e
                } finally {
                    context.stopService(service)
                }
            }.await()
        }

        private fun notifyResult(context: Context, title: String, text: String, onTap: Intent) {
            val id = System.currentTimeMillis().toInt()
            val tap = PendingIntent.getActivity(context, id, onTap, PendingIntent.FLAG_IMMUTABLE)
            context.getSystemService(NotificationManager::class.java)
                .notify(id, notification(context, title).setContentText(text).setContentIntent(tap).setAutoCancel(true).build())
        }

        private fun notification(context: Context, title: String): Notification.Builder {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel("downloads", "Downloads", NotificationManager.IMPORTANCE_LOW),
            )
            return Notification.Builder(context, "downloads")
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(title)
        }
    }
}
