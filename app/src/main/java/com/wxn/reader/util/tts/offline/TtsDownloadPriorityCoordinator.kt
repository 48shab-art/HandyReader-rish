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
import com.wxn.base.util.Logger
import com.wxn.reader.MainActivity
import com.wxn.reader.R
import com.wxn.reader.data.source.local.PerfColorTelemetry
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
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
 * - `DOWNLOAD_ACTIVE_NOTIFICATION_ID` (22001): Single live progress notification with Pause/Resume + Cancel actions.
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
    private val completedTotalBytes = AtomicLong(0L)

    @Volatile
    private var isDownloadsPaused: Boolean = false

    private val _isDownloadsPausedFlow = MutableStateFlow(false)
    val isDownloadsPausedFlow: StateFlow<Boolean> = _isDownloadsPausedFlow.asStateFlow()

    @Volatile
    private var lastActiveChapterTitle: String = ""

    @Volatile
    private var lastActiveCompletedChunks: Int = 0

    @Volatile
    private var lastActiveTotalChunks: Int = 1

    private val notificationManager: NotificationManager by lazy {
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    private fun createOpenAppPendingIntent(requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_OFFLINE_DOWNLOADS, true)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun clearPausedFlagAndNotification() {
        isDownloadsPaused = false
        _isDownloadsPausedFlow.value = false
        runCatching { notificationManager.cancel(DOWNLOAD_PAUSED_NOTIFICATION_ID) }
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
                if (liveActiveCount.get() > 0 || isDownloadsPaused) {
                    delay(120L)
                    continue
                }
                val granted = synchronized(queueLock) {
                    if (liveActiveCount.get() > 0 || isDownloadsPaused) {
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

    fun onWorkEnqueued(workKey: String) {
        clearPausedFlagAndNotification()
        activeWorkIds.add(workKey)
        ensureDownloadChannel()
    }

    fun onWorkStarted(workKey: String) {
        clearPausedFlagAndNotification()
        activeWorkIds.add(workKey)
        ensureDownloadChannel()
    }

    fun onWorkRemovedFromQueue(workKey: String) {
        releaseChunkTurn(workKey)
        activeWorkIds.remove(workKey)
        if (activeWorkIds.isEmpty()) {
            clearAllSessionState()
        }
    }

    fun onWorkFinished(workKey: String, succeeded: Boolean, chapterTitle: String, savedBytes: Long, errorMsg: String?) {
        releaseChunkTurn(workKey)
        if (isDownloadsPaused && !succeeded && errorMsg.isNullOrBlank()) {
            // Worker stopped due to user Pause; preserve session counts and keep Paused notification (22003)
            return
        }
        activeWorkIds.remove(workKey)
        if (succeeded) {
            val doneCount = completedChapterCount.incrementAndGet()
            val totalBytes = completedTotalBytes.addAndGet(savedBytes.coerceAtLeast(0L))
            val remaining = activeWorkIds.size
            postSummaryNotification(
                doneCount = doneCount,
                totalBytes = totalBytes,
                lastChapterTitle = chapterTitle,
                remainingQueued = remaining,
                errorMsg = null,
            )
            if (remaining == 0 && !isDownloadsPaused) {
                notificationManager.cancel(DOWNLOAD_ACTIVE_NOTIFICATION_ID)
                completedChapterCount.set(0)
                completedTotalBytes.set(0L)
            }
        } else if (!errorMsg.isNullOrBlank()) {
            postSummaryNotification(
                doneCount = completedChapterCount.get(),
                totalBytes = completedTotalBytes.get(),
                lastChapterTitle = chapterTitle,
                remainingQueued = activeWorkIds.size,
                errorMsg = errorMsg,
            )
            if (activeWorkIds.isEmpty() && !isDownloadsPaused) {
                notificationManager.cancel(DOWNLOAD_ACTIVE_NOTIFICATION_ID)
                completedChapterCount.set(0)
                completedTotalBytes.set(0L)
            }
        } else if (activeWorkIds.isEmpty() && !isDownloadsPaused) {
            notificationManager.cancel(DOWNLOAD_ACTIVE_NOTIFICATION_ID)
            completedChapterCount.set(0)
            completedTotalBytes.set(0L)
        }
    }

    fun setPausedState(paused: Boolean, pausedQueueCount: Int = 0) {
        if (!paused) {
            clearPausedFlagAndNotification()
            PerfColorTelemetry.recordDownloadNotifEvent("download resume", failed = false)
            return
        }
        isDownloadsPaused = true
        _isDownloadsPausedFlow.value = true
        runCatching { notificationManager.cancel(DOWNLOAD_ACTIVE_NOTIFICATION_ID) }
        if (!canPostNotifications()) {
            PerfColorTelemetry.recordDownloadNotifEvent("download pause (notif skipped: POST_NOTIFICATIONS denied)", failed = true)
            return
        }
        ensureDownloadChannel()
        val title = lastActiveChapterTitle.ifBlank { context.getString(R.string.tts_download_notif_title) }
        val safeTotal = lastActiveTotalChunks.coerceAtLeast(1)
        val pct = ((lastActiveCompletedChunks.toFloat() / safeTotal.toFloat()) * 100f).toInt().coerceIn(0, 100)
        val queueSuffix = if (pausedQueueCount > 1) " · +${pausedQueueCount - 1} queued" else ""
        val contentText = if (lastActiveCompletedChunks > 0) {
            "Paused at $pct%$queueSuffix"
        } else {
            "Paused$queueSuffix"
        }
        val resumeIntent = Intent(context, OfflineDownloadCancelReceiver::class.java).apply {
            action = OfflineDownloadCancelReceiver.ACTION_RESUME_DOWNLOADS
        }
        val resumePendingIntent = PendingIntent.getBroadcast(
            context,
            DOWNLOAD_PAUSED_NOTIFICATION_ID + 2,
            resumeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val cancelIntent = Intent(context, OfflineDownloadCancelReceiver::class.java).apply {
            action = OfflineDownloadCancelReceiver.ACTION_CANCEL_ALL_DOWNLOADS
        }
        val cancelPendingIntent = PendingIntent.getBroadcast(
            context,
            DOWNLOAD_PAUSED_NOTIFICATION_ID,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(context, DOWNLOAD_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tts_notification)
            .setContentTitle("${context.getString(R.string.tts_download_notif_title)} · $title")
            .setContentText(contentText)
            .setContentIntent(createOpenAppPendingIntent(DOWNLOAD_PAUSED_NOTIFICATION_ID + 10))
            .setOngoing(false)
            .setOnlyAlertOnce(true)
            .setProgress(100, pct, false)
            .addAction(
                R.drawable.ic_media_play,
                context.getString(R.string.tts_action_play),
                resumePendingIntent,
            )
            .addAction(
                R.drawable.ic_media_stop,
                context.getString(R.string.cancel),
                cancelPendingIntent,
            )
            .build()
        try {
            notificationManager.notify(DOWNLOAD_PAUSED_NOTIFICATION_ID, notif)
            PerfColorTelemetry.recordDownloadNotifEvent("download pause posted id=$DOWNLOAD_PAUSED_NOTIFICATION_ID pct=$pct", failed = false)
        } catch (t: Throwable) {
            Logger.w("TtsDownloadPriorityCoordinator: paused notify failed: ${t.message}")
            PerfColorTelemetry.recordDownloadNotifEvent("download pause notify failed: ${t.message}", failed = true)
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
        lastActiveChapterTitle = chapterTitle
        lastActiveCompletedChunks = completedChunks
        lastActiveTotalChunks = totalChunks.coerceAtLeast(1)

        val safeTotal = totalChunks.coerceAtLeast(1)
        val pct = ((completedChunks.toFloat() / safeTotal.toFloat()) * 100f).toInt().coerceIn(0, 100)
        val queuedOthers = (activeWorkIds.size - 1).coerceAtLeast(0)
        val queueSuffix = if (queuedOthers > 0) " · +$queuedOthers queued" else ""
        val etaSuffix = etaSeconds?.takeIf { it > 0L }?.let { eta ->
            val mins = eta / 60L
            val secs = eta % 60L
            if (mins > 0L) " · ~${mins}m ${secs}s left" else " · ~${secs}s left"
        }.orEmpty()

        val progressText = if (indeterminate || completedChunks <= 0) {
            "Preparing…$queueSuffix"
        } else {
            "$pct%$etaSuffix$queueSuffix"
        }

        val pauseIntent = Intent(context, OfflineDownloadCancelReceiver::class.java).apply {
            action = OfflineDownloadCancelReceiver.ACTION_PAUSE_DOWNLOADS
        }
        val pausePendingIntent = PendingIntent.getBroadcast(
            context,
            DOWNLOAD_ACTIVE_NOTIFICATION_ID + 1,
            pauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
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
            .setContentText(progressText)
            .setContentIntent(createOpenAppPendingIntent(DOWNLOAD_ACTIVE_NOTIFICATION_ID + 11))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, pct, indeterminate)
            .addAction(
                R.drawable.ic_media_pause,
                context.getString(R.string.tts_action_pause),
                pausePendingIntent,
            )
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
        clearPausedFlagAndNotification()
        if (!canPostNotifications()) {
            PerfColorTelemetry.recordDownloadNotifEvent("active skipped: POST_NOTIFICATIONS denied", failed = true)
            return
        }
        ensureDownloadChannel()
        try {
            notificationManager.notify(
                DOWNLOAD_ACTIVE_NOTIFICATION_ID,
                buildActiveProgressNotification(chapterTitle, completedChunks, totalChunks, indeterminate, etaSeconds),
            )
            PerfColorTelemetry.recordDownloadNotifEvent("active posted $completedChunks/$totalChunks", failed = false)
        } catch (t: Throwable) {
            Logger.w("TtsDownloadPriorityCoordinator: active notify failed: ${t.message}")
            PerfColorTelemetry.recordDownloadNotifEvent("active notify failed: ${t.message}", failed = true)
        }
    }

    private fun postSummaryNotification(
        doneCount: Int,
        totalBytes: Long,
        lastChapterTitle: String,
        remainingQueued: Int,
        errorMsg: String?,
    ) {
        clearPausedFlagAndNotification()
        if (!canPostNotifications()) {
            PerfColorTelemetry.recordDownloadNotifEvent("summary skipped: POST_NOTIFICATIONS denied", failed = true)
            return
        }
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
            .setContentIntent(createOpenAppPendingIntent(DOWNLOAD_SUMMARY_NOTIFICATION_ID + 10))
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setOngoing(false)
        if (!errorMsg.isNullOrBlank()) {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(errorMsg))
        }
        try {
            notificationManager.notify(DOWNLOAD_SUMMARY_NOTIFICATION_ID, builder.build())
            PerfColorTelemetry.recordDownloadNotifEvent(
                if (errorMsg.isNullOrBlank()) "summary posted done=$doneCount" else "summary posted fail",
                failed = !errorMsg.isNullOrBlank(),
            )
        } catch (t: Throwable) {
            Logger.w("TtsDownloadPriorityCoordinator: summary notify failed: ${t.message}")
            PerfColorTelemetry.recordDownloadNotifEvent("summary notify failed: ${t.message}", failed = true)
        }
    }

    fun clearAllSessionState() {
        isDownloadsPaused = false
        _isDownloadsPausedFlow.value = false
        pendingQueue.clear()
        synchronized(queueLock) {
            activeBackgroundKey = null
        }
        activeWorkIds.clear()
        completedChapterCount.set(0)
        completedTotalBytes.set(0L)
        lastActiveChapterTitle = ""
        lastActiveCompletedChunks = 0
        lastActiveTotalChunks = 1
        runCatching { notificationManager.cancel(DOWNLOAD_ACTIVE_NOTIFICATION_ID) }
        runCatching { notificationManager.cancel(DOWNLOAD_PAUSED_NOTIFICATION_ID) }
    }

    private fun ensureDownloadChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { notificationManager.deleteNotificationChannel(LEGACY_DOWNLOAD_CHANNEL_ID_V1) }
            runCatching { notificationManager.deleteNotificationChannel(LEGACY_DOWNLOAD_CHANNEL_ID_V2) }
            val channel = NotificationChannel(
                DOWNLOAD_CHANNEL_ID,
                context.getString(R.string.tts_download_notif_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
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

        private const val LEGACY_DOWNLOAD_CHANNEL_ID_V1 = "tts_offline_download_channel"
        private const val LEGACY_DOWNLOAD_CHANNEL_ID_V2 = "tts_offline_download_channel_v2"
        const val DOWNLOAD_CHANNEL_ID = "tts_offline_download_channel_v3"
        const val DOWNLOAD_ACTIVE_NOTIFICATION_ID = 22001
        const val DOWNLOAD_SUMMARY_NOTIFICATION_ID = 22002
        const val DOWNLOAD_PAUSED_NOTIFICATION_ID = 22003
        const val EXTRA_OPEN_OFFLINE_DOWNLOADS = "extra_open_offline_downloads"

        @Volatile
        var activeDownloadManager: OfflineTtsDownloadManager? = null
    }
}
