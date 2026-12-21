package com.wxn.reader.util.tts.offline

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.wxn.reader.R
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 4-Tier Priority Coordinator & Unified Chrome-Style 2-ID Notification Manager:
 *
 * Priority Tiers (lower number = higher priority):
 * - Priority 0 (`PRIORITY_0_LIVE_NOW_PLAYING`): Live Now Playing + single lazy lookahead.
 *   Preempts all background downloads immediately between chunks.
 * - Priority 1 (`PRIORITY_1_NEXT_CHAPTER_UP`): Next Chapter Up / user single-chapter download.
 * - Priority 2 (`PRIORITY_2_QUEUED_CHAPTERS`): Queued multi-chapter background downloads.
 * - Priority 3 (`PRIORITY_3_BACKGROUND_PRECACHE`): Background pre-cache / deferred retries.
 *
 * Notifications use strictly 2 fixed IDs across all chapter downloads (Chrome-style):
 * - `DOWNLOAD_ACTIVE_NOTIFICATION_ID` (22001): Single live progress notification with Cancel action.
 * - `DOWNLOAD_SUMMARY_NOTIFICATION_ID` (22002): Single summary/completion/failure notification.
 */
@Singleton
class TtsDownloadPriorityCoordinator @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val liveActiveCount = AtomicInteger(0)
    private val _isLivePriorityActive = MutableStateFlow(false)
    val isLivePriorityActive: StateFlow<Boolean> = _isLivePriorityActive.asStateFlow()

    private data class BackgroundRequest(
        val workKey: String,
        val priority: Int,
        val enqueuedSeq: Long,
    )

    private val seqGenerator = AtomicInteger(0)
    private val pendingQueue = ConcurrentHashMap<String, BackgroundRequest>()

    @Volatile
    private var activeBackgroundKey: String? = null

    private val queueLock = Any()

    // Session summary tracking for unified Chrome-style 2-ID notifications
    private val activeWorkIds = ConcurrentHashMap.newKeySet<String>()
    private val completedChapterCount = AtomicInteger(0)
    private var completedTotalBytes: Long = 0L

    private val notificationManager: NotificationManager by lazy {
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    fun beginLiveSynthesis() {
        val c = liveActiveCount.incrementAndGet()
        if (c > 0) {
            _isLivePriorityActive.value = true
        }
    }

    fun endLiveSynthesis() {
        val c = liveActiveCount.decrementAndGet().coerceAtLeast(0)
        if (c == 0) {
            _isLivePriorityActive.value = false
        }
    }

    suspend fun <T> withLivePriority(block: suspend () -> T): T {
        beginLiveSynthesis()
        try {
            return block()
        } finally {
            endLiveSynthesis()
        }
    }

    /**
     * Enforces the 4-tier priority order before a background worker synthesizes a chunk.
     * Priority 0 live synthesis always preempts; higher-priority queued downloads (1 < 2 < 3)
     * run ahead of lower-priority ones.
     */
    suspend fun awaitChunkTurn(
        priority: Int,
        workKey: String,
        isStoppedCheck: () -> Boolean,
    ) {
        val clampedPriority = priority.coerceIn(PRIORITY_1_NEXT_CHAPTER_UP, PRIORITY_3_BACKGROUND_PRECACHE)
        val seq = seqGenerator.incrementAndGet().toLong()
        pendingQueue[workKey] = BackgroundRequest(workKey, clampedPriority, seq)
        try {
            while (!isStoppedCheck()) {
                if (liveActiveCount.get() > 0) {
                    delay(120L)
                    continue
                }
                val granted = synchronized(queueLock) {
                    if (liveActiveCount.get() > 0) {
                        false
                    } else if (activeBackgroundKey == workKey) {
                        true
                    } else if (activeBackgroundKey == null) {
                        val best = pendingQueue.values.minWithOrNull(
                            compareBy<BackgroundRequest> { it.priority }.thenBy { it.enqueuedSeq }
                        )
                        if (best == null || best.workKey == workKey) {
                            activeBackgroundKey = workKey
                            true
                        } else {
                            false
                        }
                    } else {
                        false
                    }
                }
                if (granted) return
                delay(150L)
            }
        } finally {
            pendingQueue.remove(workKey)
        }
    }

    fun releaseChunkTurn(workKey: String) {
        pendingQueue.remove(workKey)
        synchronized(queueLock) {
            if (activeBackgroundKey == workKey) {
                activeBackgroundKey = null
            }
        }
    }

    fun onWorkStarted(workKey: String) {
        activeWorkIds.add(workKey)
        ensureDownloadChannel()
    }

    fun onWorkFinished(workKey: String, succeeded: Boolean, chapterTitle: String, savedBytes: Long, errorMsg: String?) {
        releaseChunkTurn(workKey)
        activeWorkIds.remove(workKey)
        if (succeeded) {
            val doneCount = completedChapterCount.incrementAndGet()
            completedTotalBytes += savedBytes.coerceAtLeast(0L)
            val remaining = activeWorkIds.size
            postSummaryNotification(
                doneCount = doneCount,
                totalBytes = completedTotalBytes,
                lastChapterTitle = chapterTitle,
                remainingQueued = remaining,
                errorMsg = null,
            )
            if (remaining == 0) {
                notificationManager.cancel(DOWNLOAD_ACTIVE_NOTIFICATION_ID)
                completedChapterCount.set(0)
                completedTotalBytes = 0L
            }
        } else if (!errorMsg.isNullOrBlank()) {
            postSummaryNotification(
                doneCount = completedChapterCount.get(),
                totalBytes = completedTotalBytes,
                lastChapterTitle = chapterTitle,
                remainingQueued = activeWorkIds.size,
                errorMsg = errorMsg,
            )
            if (activeWorkIds.isEmpty()) {
                notificationManager.cancel(DOWNLOAD_ACTIVE_NOTIFICATION_ID)
                completedChapterCount.set(0)
                completedTotalBytes = 0L
            }
        } else if (activeWorkIds.isEmpty()) {
            notificationManager.cancel(DOWNLOAD_ACTIVE_NOTIFICATION_ID)
        }
    }

    fun buildActiveProgressNotification(
        chapterTitle: String,
        completedChunks: Int,
        totalChunks: Int,
        indeterminate: Boolean,
        etaSeconds: Long? = null,
    ): Notification {
        ensureDownloadChannel()
        val safeTotal = totalChunks.coerceAtLeast(1)
        val pct = ((completedChunks.toFloat() / safeTotal.toFloat()) * 100f).toInt().coerceIn(0, 100)
        val queuedOthers = (activeWorkIds.size - 1).coerceAtLeast(0)
        val queueSuffix = if (queuedOthers > 0) " · +$queuedOthers queued" else ""
        val etaSuffix = etaSeconds?.takeIf { it > 0L }?.let { eta ->
            val mins = eta / 60L
            val secs = eta % 60L
            if (mins > 0L) " · ~${mins}m ${secs}s left" else " · ~${secs}s left"
        }.orEmpty()

        val baseText = context.getString(
            R.string.tts_download_notif_progress,
            completedChunks.coerceIn(0, safeTotal),
            safeTotal,
            pct,
        )

        val cancelIntent = Intent(context, OfflineDownloadCancelReceiver::class.java).apply {
            action = OfflineDownloadCancelReceiver.ACTION_CANCEL_ALL_DOWNLOADS
        }
        val cancelPendingIntent = PendingIntent.getBroadcast(
            context,
            DOWNLOAD_ACTIVE_NOTIFICATION_ID,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(context, DOWNLOAD_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tts_notification)
            .setContentTitle("${context.getString(R.string.tts_download_notif_title)} · $chapterTitle")
            .setContentText(baseText + etaSuffix + queueSuffix)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, pct, indeterminate)
            .addAction(
                R.drawable.ic_media_stop,
                context.getString(R.string.cancel),
                cancelPendingIntent,
            )
            .build()
    }

    fun postActiveProgress(
        chapterTitle: String,
        completedChunks: Int,
        totalChunks: Int,
        indeterminate: Boolean,
        etaSeconds: Long? = null,
    ) {
        if (!canPostNotifications()) return
        runCatching {
            notificationManager.notify(
                DOWNLOAD_ACTIVE_NOTIFICATION_ID,
                buildActiveProgressNotification(chapterTitle, completedChunks, totalChunks, indeterminate, etaSeconds),
            )
        }
    }

    private fun postSummaryNotification(
        doneCount: Int,
        totalBytes: Long,
        lastChapterTitle: String,
        remainingQueued: Int,
        errorMsg: String?,
    ) {
        if (!canPostNotifications()) return
        ensureDownloadChannel()
        val kb = totalBytes / 1024.0
        val sizeStr = if (kb >= 1024.0) {
            String.format(Locale.US, "%.1f MB", kb / 1024.0)
        } else {
            String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
        }
        val title: String
        val text: String
        if (!errorMsg.isNullOrBlank()) {
            title = lastChapterTitle
            text = context.getString(R.string.tts_download_notif_failed, errorMsg)
        } else if (doneCount <= 1 && remainingQueued == 0) {
            title = lastChapterTitle
            text = context.getString(R.string.tts_download_notif_done, sizeStr)
        } else {
            title = context.getString(R.string.tts_download_notif_title)
            val rem = if (remainingQueued > 0) " · $remainingQueued remaining" else ""
            text = "$doneCount chapters ready offline ($sizeStr)$rem"
        }

        val builder = NotificationCompat.Builder(context, DOWNLOAD_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tts_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setOngoing(false)
        if (!errorMsg.isNullOrBlank()) {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(errorMsg))
        }
        runCatching {
            notificationManager.notify(DOWNLOAD_SUMMARY_NOTIFICATION_ID, builder.build())
        }
    }

    fun clearAllSessionState() {
        pendingQueue.clear()
        synchronized(queueLock) {
            activeBackgroundKey = null
        }
        activeWorkIds.clear()
        completedChapterCount.set(0)
        completedTotalBytes = 0L
        runCatching { notificationManager.cancel(DOWNLOAD_ACTIVE_NOTIFICATION_ID) }
    }

    private fun ensureDownloadChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                DOWNLOAD_CHANNEL_ID,
                context.getString(R.string.tts_download_notif_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            )
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun canPostNotifications(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
    }

    companion object {
        const val PRIORITY_0_LIVE_NOW_PLAYING = 0
        const val PRIORITY_1_NEXT_CHAPTER_UP = 1
        const val PRIORITY_2_QUEUED_CHAPTERS = 2
        const val PRIORITY_3_BACKGROUND_PRECACHE = 3

        const val DOWNLOAD_CHANNEL_ID = "tts_offline_download_channel"
        const val DOWNLOAD_ACTIVE_NOTIFICATION_ID = 22001
        const val DOWNLOAD_SUMMARY_NOTIFICATION_ID = 22002
    }
}
