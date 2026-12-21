package com.wxn.reader.util.tts.offline

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.WorkManager

/**
 * Cancels active/queued offline TTS chapter downloads when the user taps Cancel
 * on the Chrome-style download notification.
 */
class OfflineDownloadCancelReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == ACTION_CANCEL_ALL_DOWNLOADS) {
            WorkManager.getInstance(context).cancelAllWorkByTag(OfflineTtsDownloadWorker.TAG_ALL_OFFLINE_TTS)
        }
    }

    companion object {
        const val ACTION_CANCEL_ALL_DOWNLOADS = "com.wxn.reader.action.CANCEL_ALL_OFFLINE_TTS_DOWNLOADS"
    }
}
