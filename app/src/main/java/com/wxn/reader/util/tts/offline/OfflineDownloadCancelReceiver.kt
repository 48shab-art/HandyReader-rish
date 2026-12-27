package com.wxn.reader.util.tts.offline

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.WorkManager

/**
 * Handles Cancel, Pause, and Resume actions from the Chrome-style offline TTS download notification.
 */
class OfflineDownloadCancelReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            ACTION_CANCEL_ALL_DOWNLOADS -> {
                val manager = TtsDownloadPriorityCoordinator.activeDownloadManager
                if (manager != null) {
                    manager.cancelAllDownloads()
                } else {
                    WorkManager.getInstance(context).cancelAllWorkByTag(OfflineTtsDownloadWorker.TAG_ALL_OFFLINE_TTS)
                    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    runCatching { nm?.cancel(TtsDownloadPriorityCoordinator.DOWNLOAD_ACTIVE_NOTIFICATION_ID) }
                    runCatching { nm?.cancel(TtsDownloadPriorityCoordinator.DOWNLOAD_PAUSED_NOTIFICATION_ID) }
                }
            }
            ACTION_PAUSE_DOWNLOADS -> {
                val manager = TtsDownloadPriorityCoordinator.activeDownloadManager
                if (manager != null) {
                    manager.pauseAllDownloads()
                } else {
                    WorkManager.getInstance(context).cancelAllWorkByTag(OfflineTtsDownloadWorker.TAG_ALL_OFFLINE_TTS)
                }
            }
            ACTION_RESUME_DOWNLOADS -> {
                TtsDownloadPriorityCoordinator.activeDownloadManager?.resumeAllDownloads()
            }
        }
    }

    companion object {
        const val ACTION_CANCEL_ALL_DOWNLOADS = "com.wxn.reader.action.CANCEL_ALL_OFFLINE_TTS_DOWNLOADS"
        const val ACTION_PAUSE_DOWNLOADS = "com.wxn.reader.action.PAUSE_OFFLINE_TTS_DOWNLOADS"
        const val ACTION_RESUME_DOWNLOADS = "com.wxn.reader.action.RESUME_OFFLINE_TTS_DOWNLOADS"
    }
}
