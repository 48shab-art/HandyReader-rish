package com.wxn.reader.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.MediaStyleNotificationHelper
import com.wxn.base.bean.EngineModelConfig
import com.wxn.base.bean.Locator
import com.wxn.base.bean.ReaderText
import com.wxn.base.bean.SpeakSentence
import com.wxn.base.bean.TTSEngineType
import com.wxn.base.bean.TtsConfig
import com.wxn.base.bean.TtsPlaybackStatus
import com.wxn.base.util.BreakParagraphUtil
import com.wxn.base.util.Logger
import com.wxn.base.util.PathUtil
import com.wxn.base.util.launchIO
import com.wxn.base.util.launchMain
import com.wxn.base.util.toLocale
import com.wxn.bookparser.TextParser
import com.wxn.bookread.data.model.TextChapter
import com.wxn.bookread.data.model.TextPage
import com.wxn.bookread.data.source.local.TtsPreferencesUtil
import com.wxn.reader.MainActivity
import com.wxn.reader.R
import com.wxn.reader.data.source.local.AppPreferencesUtil
import com.wxn.reader.data.source.local.PerfColorTelemetry
import com.wxn.reader.util.ErrorReportManager
import com.wxn.reader.domain.repository.BooksRepository
import com.wxn.reader.domain.repository.ChaptersRepository
import com.wxn.reader.domain.use_case.chapters.BookHelper
import com.wxn.reader.ui.theme.stringResource
import com.wxn.reader.util.EditorialCoverGenerator
import com.wxn.reader.util.tts.CloudTtsAudioEngine
import com.wxn.reader.util.tts.TtsChunkCache
import com.wxn.reader.util.tts.TtsNavigator
import com.wxn.reader.util.tts.TtsResumeStore
import com.wxn.reader.util.tts.TtsVoicePreviewPlayer
import com.wxn.reader.util.tts.offline.OfflineTtsRepository
import com.wxn.reader.util.tts.offline.TtsDownloadPriorityCoordinator
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.firstOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import javax.inject.Inject

@UnstableApi
@AndroidEntryPoint
class TtsPlaybackService : MediaSessionService() {

    private var notification: Notification? = null

    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    inner class TtsBinder : Binder() {
        fun getService(): TtsPlaybackService = this@TtsPlaybackService

        // 暴露核心方法（可逐步添加）
        fun pause(): Boolean = pauseTts().let { true }
        fun stop(): Boolean = stopTts().let { true }
        fun skipNext(): Boolean = skipNextTts().let { true }
        fun skipPrev(): Boolean = skipPrevTts().let { true }
    }

    companion object {
        const val NOTIFICATION_CHANNEL_ID = "tts_playback_channel_v2"
        const val NOTIFICATION_ID = 1007

        const val ACTION_PAUSE = "com.wxn.reader.action.PAUSE_TTS"

        const val ACTION_RESUME = "com.wxn.reader.action.RESUME_TTS"
        const val ACTION_STOP = "com.wxn.reader.action.STOP_TTS"

        const val ACTION_TO_PREV = "com.wxn.reader.action.SKIP_TO_PREV"

        const val ACTION_TO_NEXT = "com.wxn.reader.action.SKIP_TO_NEXT"

        const val ACTION_SET_SPEAK_DATA = "com.wxn.reader.action.SET_SPEAK_DATA"

        const val ACTION_SET_SPEED = "com.wxn.reader.action.SET_SPEED"

        const val ACTION_SET_PITCH = "com.wxn.reader.action.SET_PITCH"

        const val ACTION_SET_LANGUAGE = "com.wxn.reader.action.SET_LANGUAGE"

        const val ACTION_SET_SPEAKER = "com.wxn.reader.action.SET_SPEAKER"

        const val ACTION_SET_CONFIG = "com.wxn.reader.action.SET_CONFIG"

        const val ACTION_SEEK_TO_SENTENCE = "com.wxn.reader.action.SEEK_TO_SENTENCE"

        const val ACTION_SEEK_TO_PARAGRAPH = "com.wxn.reader.action.SEEK_TO_PARAGRAPH"

        const val ACTION_SEEK_TO_PROGRESS = "com.wxn.reader.action.SEEK_TO_PROGRESS"

        const val ACTION_SEEK_TO_POSITION_MS = "com.wxn.reader.action.SEEK_TO_POSITION_MS"

        const val EXTRA_SPEED = "extra_speed"

        const val EXTRA_PITCH = "extra_pitch"

        const val EXTRA_LANG = "extra_lang"

        const val EXTRA_SPEAKER_INDEX = "extra_speaker_index"

        const val EXTRA_CONFIG = "extra_config"

        const val EXTRA_SENTENCE_INDEX = "extra_sentence_index"

        const val EXTRA_PARAGRAPH_INDEX = "extra_paragraph_index"

        const val EXTRA_CHAR_OFFSET = "extra_char_offset"

        const val EXTRA_PROGRESS = "extra_progress"

        const val EXTRA_POSITION_MS = "extra_position_ms"

//        fun getSupportedTtsLanguage(context: Context): Set<Locale> {
//            return Speech.init(context, null).supportedTtsLanguages?.map { locale ->
//                Locale.forLanguageTag(locale.language)
//            }?.distinct()?.toSet() ?: emptySet()
//        }

        fun calcSpeakSentences(
            theChapter: TextChapter?,
            thePage: TextPage?,
            language: Locale
        ): Pair<Int, List<SpeakSentence>>? {
            if (theChapter == null) {
                Logger.e("PageViewController:readPage:theChapter is null")
                return null
            }
            val startChapterIndex = theChapter.position
            Logger.d("TtsPlaybackService:calcSpeakSentences:startChapterIndex=$startChapterIndex")

            val totalSentences = arrayListOf<SpeakSentence>()
            for ((pIndex, paragraph) in theChapter.readerTexts.withIndex()) {
                if (paragraph is ReaderText.Chapter || paragraph is ReaderText.Text) {
                    val paragraphText = when (paragraph) {
                        is ReaderText.Chapter -> {
                            paragraph.title
                        }

                        is ReaderText.Text -> {
                            paragraph.line
                        }

                        else -> {
                            return null
                        }
                    }
                    totalSentences.addAll(
                        BreakParagraphUtil.buildParagraphSentences(
                            paragraph = paragraphText,
                            language = language,
                            chapterIndex = startChapterIndex,
                            paragraphIndex = pIndex,
                        )
                    )
                }
            }

            var initStartSentenceIndex = 0
            if (thePage != null && thePage.text.isNotEmpty() && thePage.index > 0) {
                Logger.d("TtsPlaybackService:calcSpeakSentences:startPageIndex=${thePage.index}")
                var pageStartParagraph = 0
                for (tline in thePage.textLines) {
                    if (!tline.isImage && !tline.isLine && tline.text.isNotEmpty()) {
                        pageStartParagraph = tline.paragraphIndex
                        break
                    }
                }
                for ((sIndex, sentence) in totalSentences.withIndex()) {
                    if (sentence.locator.startParagraphIndex >= pageStartParagraph) {
                        initStartSentenceIndex = sIndex
                        break
                    }
                }
            }
            Logger.d("TtsPlaybackService:calcSpeakSentences:initStartSentenceIndex=${initStartSentenceIndex}")

            return initStartSentenceIndex to totalSentences
        }
    }

    @Inject
    lateinit var ttsStateHolder: TtsStateHolder

    @Inject
    lateinit var chunkCache: TtsChunkCache

    @Inject
    lateinit var offlineRepo: OfflineTtsRepository

    @Inject
    lateinit var resumeStore: TtsResumeStore

    @Inject
    lateinit var voicePreviewPlayer: TtsVoicePreviewPlayer

    @Inject
    lateinit var priorityCoordinator: TtsDownloadPriorityCoordinator

    @Inject
    lateinit var booksRepository: BooksRepository

    @Inject
    lateinit var chaptersRepository: ChaptersRepository

    @Inject
    lateinit var textParser: TextParser

    @Inject
    lateinit var appPreferencesUtil: AppPreferencesUtil

    private val scope = CoroutineScope(
        SupervisorJob() +
                Dispatchers.Main +
                CoroutineExceptionHandler { _, throwable ->
                    Logger.e(throwable)
                }
    )

    private var mediaSession: MediaSession? = null

    private var forwardingPlayer: TtsForwardingPlayer? = null

    private var ttsNavigator: TtsNavigator? = null

    private var notificationManager: NotificationManager? = null

    private var audioFocusRequest: AudioFocusRequest? = null
    private var audioFocusChangeListener: AudioManager.OnAudioFocusChangeListener? = null

    @Volatile
    private var hasAudioFocus = false

    @Volatile
    private var isNoisyReceiverRegistered = false

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                val st = ttsStateHolder.state.value
                if (st.isPlaying || st.ttsPlayerStatus == TtsPlaybackStatus.PENDING_PLAYING || st.isBuffering) {
                    Logger.i("TtsPlaybackService: ACTION_AUDIO_BECOMING_NOISY -> pausing TTS")
                    pausedByFocusLoss = false
                    pauseTts()
                }
            }
        }
    }

    // True when the current pause was triggered by a transient audio-focus loss
    // (e.g. an incoming call). Lets us auto-resume on focus gain without resuming
    // a pause the user requested manually.
    private var pausedByFocusLoss = false

    private fun loadNextChapterInBackground(bookId: Long, chapterIndex: Int) {
        scope.launchIO {
            try {
                val book = booksRepository.getBookById(bookId) ?: run {
                    serviceCallback.onPlaybackComplete(true, null)
                    return@launchIO
                }
                var chapter = chaptersRepository.getChapter(bookId, chapterIndex).firstOrNull()
                if (chapter == null) {
                    chapter = BookHelper.getChapters(applicationContext, bookId, book.filePath, textParser)
                        .firstOrNull { it.chapterIndex == chapterIndex }
                }
                if (chapter == null) {
                    serviceCallback.onPlaybackComplete(true, null)
                    return@launchIO
                }
                val rawTexts = BookHelper.loadChapterContent(applicationContext, book, chapter, textParser)
                val readerTexts = BookHelper.disposeContent(appPreferencesUtil, chapter, rawTexts)
                val locale = book.language?.takeIf { it.isNotBlank() }?.toLocale()
                    ?: ttsStateHolder.state.value.language
                val sentences = ArrayList<SpeakSentence>()
                for ((pIndex, paragraph) in readerTexts.withIndex()) {
                    val paragraphText = when (paragraph) {
                        is ReaderText.Chapter -> paragraph.title
                        is ReaderText.Text -> paragraph.line
                        else -> null
                    } ?: continue
                    if (paragraphText.isBlank()) continue
                    sentences.addAll(
                        BreakParagraphUtil.buildParagraphSentences(
                            paragraph = paragraphText,
                            language = locale,
                            chapterIndex = chapterIndex,
                            paragraphIndex = pIndex,
                        )
                    )
                }
                if (sentences.isEmpty()) {
                    serviceCallback.onPlaybackComplete(true, null)
                    return@launchIO
                }
                ttsStateHolder.update {
                    it.copy(
                        speakingSentences = sentences,
                        currentSentenceIndex = 0,
                        currentChapterIndex = chapterIndex,
                        chapterTitle = chapter.chapterName,
                        currentLocator = sentences.first().locator,
                    )
                }
                ttsNavigator?.setSpeakSentences(sentences, 0)
                scope.launchMain {
                    updateState(ttsStateHolder.state.value)
                }
            } catch (t: Throwable) {
                Logger.e("TtsPlaybackService: background next chapter failed: ${t.message}", t)
                serviceCallback.onPlaybackComplete(false, t.message)
            }
        }
    }

    private var lastCoverKey: String? = null
    private var lastCoverBitmap: Bitmap? = null
    private var lastArtworkData: ByteArray? = null
    private var lastMetadataKey: Triple<String, String, String>? = null
    private var lastMetadataDurationMs: Long = -1L
    private data class NotifKey(
        val isPlaying: Boolean,
        val isBuffering: Boolean,
        val bookTitle: String,
        val chapterTitle: String,
    )
    private var lastNotifKey: NotifKey? = null

    // 简化的回调实现
    private val serviceCallback = object : SimpleTtsCallback {
        override fun checkTimer(): Boolean {
            val state = ttsStateHolder.state.value
            val duration = state.timeDuration
            if (duration <= 0) return true

            if (state.playSessionStartMs == 0L) {
                ttsStateHolder.startTimerSession() //设置本次播放会话的起始时间戳
            }

            val currentState = ttsStateHolder.state.value
            val playedMs = currentState.timePlayedMs + if (currentState.playSessionStartMs > 0) {
                System.currentTimeMillis() - currentState.playSessionStartMs
            } else {
                0
            }
            Logger.d("TtsPlaybackService:checkTimer:playedMs = $playedMs, duration = $duration")
            return playedMs < duration
        }

        override fun onTimerExpired() {
            Logger.i("TtsPlaybackService:onTimerExpired: 定时器到期，停止播放")
            ttsStateHolder.expiredTimer()
            stopTts()
        }

        override fun onSentenceComplete(locator: Locator, sentenceIndex: Int, markPlaying: Boolean) {
            // 更新全局状态
            ttsStateHolder.updateProgress(
                locator = locator,
                sentenceIndex = sentenceIndex,
                markPlaying = markPlaying
            )
        }

        override fun loadNextChapter(currentChapterIndex: Int): TextChapter? {
            Logger.i("TtsPlaybackService: 需要加载下一章: currentChapterIndex=$currentChapterIndex")
            val nextChapterIndex = currentChapterIndex + 1
            val currentState = ttsStateHolder.state.value
            ttsStateHolder.update { it.copy(currentChapterIndex = nextChapterIndex) }
            if (!currentState.hasReaderAttached && currentState.bookId > 0L) {
                loadNextChapterInBackground(currentState.bookId, nextChapterIndex)
            }
            return null
        }

        override fun onPlaybackComplete(success: Boolean, errorMessage: String?) {
            Logger.i("TtsPlaybackService: 播放完成: success=$success, error=$errorMessage")
            if (success) {
                stopTts()
            } else {
                ttsStateHolder.reportError(
                    TtsError.PlaybackFailed(reason = errorMessage), applicationContext
                )
            }
            // 如果没有播放内容，停止服务
            stopServiceIfIdle()
        }
    }

    override fun onCreate() {
        super.onCreate()
        Logger.i("TtsPlaybackService: 创建")
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        createNotificationChannel()

        // 初始化TTS导航器
        initTtsNavigator()

        // 初始化媒体会话
        initMediaSession()
        // 必须在onCreate中调用startForeground，以防止ForegroundServiceDidNotStartInTimeException
        // 即使没有通知权限，也应该调用，系统会处理（通知不显示，但服务能正常启动）
        ensureForeground()

        // 请求音频焦点
        initAudioFocus()

        updateState(ttsStateHolder.state.value)
    }

    val binder = TtsBinder()
    override fun onBind(intent: Intent?): IBinder {
        super.onBind(intent)
        return binder
    }

    // 在 TtsPlaybackService 中状态变化时更新显示
    fun updateState(state: TtsState) {
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            android.os.Handler(android.os.Looper.getMainLooper()).post { updateState(state) }
            return
        }
        Logger.d("TtsPlaybackService: 收到状态更新")
        updatePlayerMetadata(state)
        updateNotification(state)

        runCatching {
            mediaSession?.player?.let { p ->
                if (state.isPlaying && !state.isBuffering) {
                    acquireAudioFocus()
                    if (!p.playWhenReady) {
                        p.play()
                    }
                } else if (p.playWhenReady && (state.isBuffering || !state.isPlaying)) {
                    p.pause()
                }
            }
        }

        val activePlayback = state.isPlaying || state.ttsPlayerStatus == TtsPlaybackStatus.PENDING_PLAYING || state.isBuffering
        if (activePlayback) {
            acquireWakeLock()
            registerNoisyReceiver()
        } else {
            releaseWakeLock()
            unregisterNoisyReceiver()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        Logger.i("TtsPlaybackService: 收到命令")

        // 再次确保前台状态，因为startForegroundService可能被多次调用
        ensureForeground()

        intent?.let { handleCommand(it) }

        return START_STICKY
    }

    private fun registerNoisyReceiver() {
        if (isNoisyReceiverRegistered) return
        runCatching {
            val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            ContextCompat.registerReceiver(
                this,
                becomingNoisyReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            isNoisyReceiverRegistered = true
        }.onFailure {
            Logger.w("TtsPlaybackService: registerNoisyReceiver failed: ${it.message}")
        }
    }

    private fun unregisterNoisyReceiver() {
        if (!isNoisyReceiverRegistered) return
        runCatching {
            unregisterReceiver(becomingNoisyReceiver)
        }
        isNoisyReceiverRegistered = false
    }

    // Explicitly acquire audio focus when playback (re)starts. This must NOT rely on
    // the TtsState.isPlaying snapshot: at the point playback is kicked off the status is
    // still PENDING_PLAYING (PLAYING is only set later from sentence-progress callbacks),
    // so requesting focus off isPlaying would silently never happen and we would never
    // receive focus-loss callbacks for incoming calls.
    private fun acquireAudioFocus() {
        if (hasAudioFocus) return
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (audioFocusRequest == null) {
                initAudioFocus()
            }
            audioFocusRequest?.let { request ->
                val result = audioManager.requestAudioFocus(request)
                hasAudioFocus = (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
                Logger.i("Audio focus request result (API >= O): $result, hasAudioFocus=$hasAudioFocus")
            }
        } else {
            if (audioFocusChangeListener == null) {
                initAudioFocus()
            }
            audioFocusChangeListener?.let { listener ->
                @Suppress("DEPRECATION")
                val result = audioManager.requestAudioFocus(
                    listener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN,
                )
                hasAudioFocus = (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
            }
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            block()
        } else {
            android.os.Handler(android.os.Looper.getMainLooper()).post(block)
        }
    }

    private fun initAudioFocus() {
        val listener = AudioManager.OnAudioFocusChangeListener { focusChange ->
            when (focusChange) {
                // Permanent loss (another app took focus for good): pause and do
                // not arm auto-resume — no AUDIOFOCUS_GAIN will follow.
                AudioManager.AUDIOFOCUS_LOSS -> {
                    hasAudioFocus = false
                    pausedByFocusLoss = false
                    pauseTts()
                }
                // Transient loss such as an incoming call. We also treat the
                // "can duck" case as a full pause: spoken content is useless at a
                // ducked volume, and setWillPauseWhenDucked(true) normally turns
                // ducking into a plain transient loss anyway. Arm auto-resume
                // if playing, pending, or buffering so calls during buffering
                // are never talked over.
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    val st = ttsStateHolder.state.value
                    if (st.isPlaying || st.ttsPlayerStatus == TtsPlaybackStatus.PENDING_PLAYING || st.isBuffering) {
                        pausedByFocusLoss = true
                        pauseTts()
                    }
                }
                // Focus regained (e.g. the call ended): resume only if we are the
                // ones who paused because of the focus loss.
                AudioManager.AUDIOFOCUS_GAIN -> {
                    hasAudioFocus = true
                    if (pausedByFocusLoss) {
                        pausedByFocusLoss = false
                        resumeTts()
                    }
                }
            }
        }
        audioFocusChangeListener = listener
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest =
                AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(
                        android.media.AudioAttributes.Builder()
                            .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    // Speech must not be ducked to a low volume; ask the framework to
                    // send us a transient loss (so we pause) instead of auto-ducking.
                    .setWillPauseWhenDucked(true)
                    .setOnAudioFocusChangeListener(
                        listener,
                        android.os.Handler(android.os.Looper.getMainLooper()),
                    )
                    .build()
        }
    }

    private var isForegroundStarted = false
    private fun ensureForeground() {
        if (isForegroundStarted) return

        val notif = buildNotification()
        notification = notif

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notif,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notif)
            }
            isForegroundStarted = true
        } catch( ex : Exception) {
            // Android 12+：后台状态下 startForeground 会抛 ForegroundServiceStartNotAllowedException
            // （进程被回收后经 START_STICKY 重启 / 应用已死时点击媒体通知拉起）。
            // 此时无法作为前台服务运行，必须优雅停止，否则崩溃。
            Logger.w("TtsPlaybackService: 后台无法启动前台服务，停止服务: ${ex.message}")
            stopSelf()
            isForegroundStarted = false
        }
    }

    fun pauseTts() {
        Logger.i("TtsPlaybackService: pauseTts")
        scope.launchMain {
            unregisterNoisyReceiver()
            ttsStateHolder.pauseTimerSession()
            ttsNavigator?.pause()
            mediaSession?.player?.pause()
            ttsStateHolder.pausedPlay()
            updateState(ttsStateHolder.state.value)
        }
    }

    fun resumeTts() {
        Logger.i("TtsPlaybackService: resumeTts")
        // Once playback resumes there is no pending focus-loss pause to recover from.
        pausedByFocusLoss = false
        scope.launchMain {
            val st = ttsStateHolder.state.value
            val isCloud = st.engineType == TTSEngineType.GEMINI.engineCode ||
                st.engineType == TTSEngineType.EDGE_TTS.engineCode
            if (!isCloud) {
                acquireAudioFocus()
            }
            registerNoisyReceiver()
            ttsStateHolder.startPlaying()
            ttsStateHolder.startTimerSession()
            ttsNavigator?.resume()
            if (!isCloud) {
                mediaSession?.player?.play()
            }
            updateState(ttsStateHolder.state.value)
        }
    }

    /****
     * 停止TTS播放
     * 停止引擎的运行
     * 停止TTS服务, 停止通知栏通知
     */
    fun stopTts() {
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            android.os.Handler(android.os.Looper.getMainLooper()).post { stopTts() }
            return
        }
        Logger.i("TtsPlaybackService: stopTts")
        pausedByFocusLoss = false
        unregisterNoisyReceiver()
        ttsStateHolder.stopPlaying()
        ttsNavigator?.stop()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        isForegroundStarted = false
        //--------------------
        notificationManager?.cancel(NOTIFICATION_ID)
        scope.cancel()
        ttsNavigator?.shutdown()
        releaseWakeLock()
        releaseAudioFocus()
        mediaSession?.let {
            it.player.stop()
            it.player.release()
            it.release()
        }
        mediaSession = null
        forwardingPlayer = null
        ttsNavigator = null
        //---------------------

        stopSelf()
    }

    fun skipPrevTts() {
        Logger.i("TtsPlaybackService: skipPrevTts")
        scope.launchMain {
            ttsNavigator?.skipToPreviousUtterance()
            updateState(ttsStateHolder.state.value)
        }
    }

    fun skipNextTts() {
        Logger.i("TtsPlaybackService: skipNextTts")
        scope.launchMain {
            ttsNavigator?.skipToNextUtterance()
            updateState(ttsStateHolder.state.value)
        }
    }

    fun seekToSentenceTts(sentenceIndex: Int) {
        Logger.i("TtsPlaybackService: seekToSentenceTts=$sentenceIndex")
        scope.launchMain {
            ttsNavigator?.seekToSentence(sentenceIndex)
            updateState(ttsStateHolder.state.value)
        }
    }

    fun seekToParagraphTts(paragraphIndex: Int, charOffset: Int = -1) {
        Logger.i("TtsPlaybackService: seekToParagraphTts=$paragraphIndex, charOffset=$charOffset")
        scope.launchMain {
            ttsNavigator?.seekToParagraph(paragraphIndex, charOffset)
            updateState(ttsStateHolder.state.value)
        }
    }

    fun seekToProgressTts(progress: Float) {
        Logger.i("TtsPlaybackService: seekToProgressTts=$progress")
        scope.launchMain {
            ttsNavigator?.seekToProgress(progress)
            updateState(ttsStateHolder.state.value)
        }
    }

    fun seekToPositionMsTts(positionMs: Long) {
        Logger.i("TtsPlaybackService: seekToPositionMsTts=$positionMs")
        scope.launchMain {
            ttsNavigator?.seekToPositionMs(positionMs)
            updateState(ttsStateHolder.state.value)
        }
    }

    private fun handleCommand(intent: Intent) {
        val navigator = ttsNavigator ?: run {
            Logger.w("TtsPlaybackService: TTSNavigator未初始化")
            return
        }
        when (intent.action) {

            ACTION_RESUME -> {
                resumeTts()
            }

            ACTION_PAUSE -> {
                pauseTts()
            }

            ACTION_STOP -> {
                stopTts()
            }

            ACTION_TO_PREV -> {
                skipPrevTts()
            }

            ACTION_TO_NEXT -> {
                skipNextTts()
            }

            ACTION_SEEK_TO_SENTENCE -> {
                val targetIndex = intent.getIntExtra(EXTRA_SENTENCE_INDEX, 0)
                seekToSentenceTts(targetIndex)
            }

            ACTION_SEEK_TO_PARAGRAPH -> {
                val paragraphIndex = intent.getIntExtra(EXTRA_PARAGRAPH_INDEX, 0)
                val charOffset = intent.getIntExtra(EXTRA_CHAR_OFFSET, -1)
                seekToParagraphTts(paragraphIndex, charOffset)
            }

            ACTION_SEEK_TO_PROGRESS -> {
                val progress = intent.getFloatExtra(EXTRA_PROGRESS, 0f)
                seekToProgressTts(progress)
            }

            ACTION_SEEK_TO_POSITION_MS -> {
                val posMs = intent.getLongExtra(EXTRA_POSITION_MS, 0L)
                seekToPositionMsTts(posMs)
            }

            ACTION_SET_SPEAK_DATA -> {
                Logger.i("处理命令: SET_SPEAK_DATA")
                val speakSentences = ttsStateHolder.getSentences()
                val startIndex = ttsStateHolder.getCurrentPosition().second
                navigator.setSpeakSentences(speakSentences, startIndex)
                // New chapter data (e.g. an auto-advance to the next chapter) has just updated
                // bookTitle/chapterTitle in the state. Refresh the MediaSession metadata + the
                // notification so external surfaces (lock screen, Bluetooth player) show the new
                // chapter instead of the one that was playing when playback started.
                updateState(ttsStateHolder.state.value)
            }

            ACTION_SET_SPEED -> {
                val speed = intent.getFloatExtra(EXTRA_SPEED, 1.0f)
                Logger.i("处理命令: SET_SPEED = $speed")
                navigator.setSpeed(speed)
                ttsStateHolder.update { it.copy(speed = speed) }
                updateState(ttsStateHolder.state.value)
            }

            ACTION_SET_PITCH -> {
                val pitch = intent.getFloatExtra(EXTRA_PITCH, 1.0f)
                Logger.i("处理命令: SET_PITCH = $pitch")
                navigator.setPitch(pitch)
                ttsStateHolder.update { it.copy(pitch = pitch) }
            }

            ACTION_SET_LANGUAGE -> {
                val locale = intent.getSerializableExtra(EXTRA_LANG) as? Locale
                Logger.i("处理命令: SET_LANGUAGE = $locale")
                if (locale != null) {
                    val success = navigator.setLanguage(locale) { success ->
                        if (success) {
                            ttsStateHolder.update { it.copy(language = locale) }
                        } else {
                            ttsStateHolder.reportError(
                                TtsError.LanguageNotSupported(locale),
                                applicationContext
                            )
                        }
                    }
                }
            }

            ACTION_SET_SPEAKER -> {
                val speakerIndex = intent.getIntExtra(EXTRA_SPEAKER_INDEX, 0)
                Logger.i("处理命令: SET_SPEAKER = $speakerIndex")
                navigator.setSpeakerIndex(speakerIndex)
            }

            ACTION_SET_CONFIG -> {
                val speakSentences = ttsStateHolder.getSentences()
                val startIndex = ttsStateHolder.getCurrentPosition().second

                val config = intent.getParcelableExtra<TtsConfig>(EXTRA_CONFIG)
                if (config != null) {
                    navigator.setSpeakCallback(navigatorCallback)
                    val isCloud = config.engineType == TTSEngineType.GEMINI.engineCode ||
                        config.engineType == TTSEngineType.EDGE_TTS.engineCode

                    val cloudCfg = if (isCloud) {
                        CloudTtsAudioEngine.Config(
                            engineType = TTSEngineType.fromCode(config.engineType),
                            speed = config.speed,
                            geminiApiKey = config.geminiApiKey,
                            geminiModel = config.geminiModel,
                            geminiVoice = config.geminiVoice,
                            geminiStylePrompt = config.geminiStylePrompt,
                            edgeVoice = config.edgeVoice,
                            bookId = config.bookId,
                            fallbackPolicy = config.fallbackPolicy,
                            dualVoiceHindiDialogue = config.engineType == TTSEngineType.GEMINI.engineCode &&
                                config.dualVoiceHindiDialogue,
                            hindiDialogueVoice = config.hindiDialogueVoice,
                            geminiApiKeys = config.geminiApiKeys,
                            devanagariHinglishAudio = config.devanagariHinglishAudio,
                            customPronunciationsJson = config.customPronunciationsJson,
                            audioPoolMaxMb = config.audioPoolMaxMb,
                            highlightSyncOffsetMs = config.highlightSyncOffsetMs,
                            overrideVoiceKey = config.overrideVoiceKey,
                            studioVoicePolish = config.studioVoicePolish,
                        )
                    } else null

                    ttsStateHolder.updateEngineInitState(TtsEngineStatus.INITIALIZING)
                    navigator.setEngineInfo(
                        config.engineType,
                        if (config.engineType == TTSEngineType.OFFLINE_NEURAL_AI.engineCode) {
                            EngineModelConfig(
                                engineModel = config.engineModel,
                                modelType = config.modelType,
                                baseDatas = config.baseDatas,
                                speakerNum = config.speakerNum,
                                speaker = config.speaker,
                                language = config.language,
                                modelDir = config.modelDir
                            )
                        } else null,
                        config.speed,
                        config.pitch,
                        Locale.forLanguageTag(config.language),
                        config.speaker,
                        cloudCfg,
                    ) { initStatus ->
                        ttsStateHolder.updateEngineInitState(initStatus)

                        if (initStatus == TtsEngineStatus.READY) {
                            Logger.d("TtsPlaybackService::initStatus=$initStatus,then invoke play")
                            if (config.engineType == 0) {
                                // Query supported languages only AFTER the engine is READY.
                                // Previously this ran concurrently with setEngineInfo(): both paths
                                // called into engine init, each opened a TextToSpeech connection to
                                // the system engine, and the orphaned one was never shut down -
                                // keeping the engine process bound forever (the orea leak).
                                navigator.getSupportedLanguage { languages ->
                                    if (languages.isNotEmpty()) {
                                        ttsStateHolder.updateLanguages(languages)
                                    }
                                }
                            }
                            scope.launchMain {
                                ttsStateHolder.startTimerSession()
                                if (!isCloud) {
                                    acquireAudioFocus()
                                }
                                navigator.play()
                                if (!isCloud) {
                                    mediaSession?.player?.play()
                                }
                                updateState(ttsStateHolder.state.value)
                            }
                        } else if (initStatus == TtsEngineStatus.FAILED) {
                            scope.launchMain {
                                ttsStateHolder.update {
                                    it.copy(ttsPlayerStatus = TtsPlaybackStatus.PAUSED)
                                }
                                updateState(ttsStateHolder.state.value)
                            }
                        }
                    }
                    // Route sentences after setEngineInfo has set activeEngineTypeCode synchronously
                    navigator.setSpeakSentences(speakSentences, startIndex)
                } else {
                    navigator.setSpeakSentences(speakSentences, startIndex)
                }
            }
        }
    }

    private val navigatorCallback = object : TtsNavigator.SuspendSpeakCallback {
        override fun onTimer(): Boolean {
            return serviceCallback.checkTimer()
        }

        override fun onSpeakSentence(
            locator: Locator,
            sentenceIndex: Int
        ) {
            val status = ttsStateHolder.state.value.ttsPlayerStatus
            val markPlaying = ttsNavigator?.isPlaying() == true ||
                status == TtsPlaybackStatus.PENDING_PLAYING
            serviceCallback.onSentenceComplete(locator, sentenceIndex, markPlaying)
        }

        override fun onSpeakNextChapter(nextChapterIndex: Int): Boolean {
            val current = ttsStateHolder.state.value
            val chapterSize = current.chapterSize
            return if (nextChapterIndex >= chapterSize) {
                false
            } else {
                serviceCallback.loadNextChapter(nextChapterIndex - 1)
                true
            }
        }

        override fun onFinished(status: Int) {
            when (status) {
                TtsNavigator.STATUS_NORMAL_FINISH -> {
                    serviceCallback.onPlaybackComplete(true, null)
                }

                TtsNavigator.STATUS_TIMER_EXPIRED -> {
                    serviceCallback.onTimerExpired()
                }

                else -> {
                    val reason = "TtsPlaybackService play_error status=$status"
                    Logger.e(reason)
                    PerfColorTelemetry.recordAudioEvent(reason, isError = true)
                    ErrorReportManager.recordRaw(
                        context = applicationContext,
                        bookFormat = "TTS",
                        modelCalled = "TTS_SERVICE",
                        httpCode = null,
                        rawError = reason,
                    )
                    serviceCallback.onPlaybackComplete(
                        false,
                        stringResource(R.string.play_error, status)
                    )
                }
            }
        }

        override fun onError(message: String, isApiKeyMissing: Boolean, isNetworkIssue: Boolean) {
            val err = when {
                isApiKeyMissing -> TtsError.ApiKeyMissing
                isNetworkIssue -> TtsError.NetworkError(url = null)
                else -> TtsError.PlaybackFailed(reason = message)
            }
            ttsStateHolder.reportError(err, applicationContext)
            scope.launchMain {
                updateState(ttsStateHolder.state.value)
            }
        }

        override fun onPlaybackProgress(
            chunkIndex: Int,
            paragraphIndex: Int,
            sentenceIndex: Int,
            chunkPositionMs: Long,
            chunkDurationMs: Long,
            chapterPositionMs: Long,
            chapterDurationMs: Long,
        ) {
            ttsStateHolder.updatePlaybackTiming(
                chunkIndex = chunkIndex,
                paragraphIndex = paragraphIndex,
                chunkPositionMs = chunkPositionMs,
                chunkDurationMs = chunkDurationMs,
                chapterPositionMs = chapterPositionMs,
                chapterDurationMs = chapterDurationMs,
            )
            scope.launchMain {
                val state = ttsStateHolder.state.value
                val validDuration = resolveValidDurationMs(state)
                forwardingPlayer?.updatePlaybackTiming(
                    positionMs = chapterPositionMs,
                    durationMs = validDuration,
                    bufferedMs = validDuration,
                    speed = state.speed,
                )
                if (lastMetadataDurationMs <= 0L || kotlin.math.abs(validDuration - lastMetadataDurationMs) > 2000L) {
                    updatePlayerMetadata(state)
                }
            }
        }

        override fun onNonBlockingNotice(message: String) {
            ttsStateHolder.showNotice(message)
        }

        override fun onBufferingChanged(isBuffering: Boolean) {
            ttsStateHolder.updateBuffering(isBuffering)
            forwardingPlayer?.setBuffering(isBuffering)
            scope.launchMain {
                updateState(ttsStateHolder.state.value)
            }
        }

        override fun onActiveEngineChanged(engine: TTSEngineType) {
            ttsStateHolder.updateActiveEngine(engine)
            scope.launchMain {
                updateState(ttsStateHolder.state.value)
            }
        }

        override fun onActiveModelChanged(model: String) {
            ttsStateHolder.updateActiveGeminiModel(model)
            scope.launchMain {
                updateState(ttsStateHolder.state.value)
            }
        }

        override fun onDailyLimitReached(reached: Boolean) {
            ttsStateHolder.setDailyGeminiLimitReached(reached)
        }
    }

    private fun initTtsNavigator() {
        Logger.i("初始化TtsNavigator")
        ttsNavigator = TtsNavigator(
            context = applicationContext,
            ttsPreferencesUtil = TtsPreferencesUtil(context = applicationContext),
            chunkCache = chunkCache,
            offlineRepo = offlineRepo,
            resumeStore = resumeStore,
            voicePreviewPlayer = voicePreviewPlayer,
            priorityCoordinator = priorityCoordinator,
        ).apply {
            setSpeakCallback(navigatorCallback)
        }
    }

    private fun initMediaSession() {
        Logger.i("初始化MediaSession")
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                    .build(), false // 关键：禁止自动请求焦点
            )
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        val silenceUri = Uri.fromFile(PathUtil.getDummyWavFile(applicationContext))
        val dummyItem = MediaItem.Builder()
            .setMediaId("tts_session_item")
            .setUri(silenceUri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle("TTS Playback")
                    .setDurationMs(60_000L)
                    .build()
            )
            .build()
        player.setMediaItems(listOf(dummyItem))
        player.repeatMode = Player.REPEAT_MODE_ONE
        player.prepare()

        val wrapper = TtsForwardingPlayer(
            player = player,
            onSeekToPositionMs = { posMs -> seekToPositionMsTts(posMs) },
            onSkipToNext = { skipNextTts() },
            onSkipToPrevious = { skipPrevTts() },
        )
        forwardingPlayer = wrapper
        mediaSession = MediaSession.Builder(this, wrapper)
            .setId("tts_playback_session")
            .setCallback(TtsMediaSessionCallback(applicationContext, ttsStateHolder, this))
            .build()
    }

    private fun createAction(
        action: String,
        iconRes: Int,
        title: String
    ): NotificationCompat.Action {
        val intent = Intent(this, TtsPlaybackService::class.java).apply {
            this.action = action
        }

        val pendingIntent = PendingIntent.getService(
            this,
            action.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Action.Builder(iconRes, title, pendingIntent).build()
    }

    private fun resolveCoverBitmap(state: TtsState): Bitmap? {
        val coverKey = "notif_v2|${state.bookCover.orEmpty()}|${state.bookTitle}|${state.bookFileType}|${state.autoGenerateEditorialCovers}"
        if (coverKey == lastCoverKey && lastCoverBitmap != null) {
            return lastCoverBitmap
        }
        lastCoverKey = coverKey

        val isAutoCover = EditorialCoverGenerator.isAutoGeneratedCover(
            this,
            state.bookCover,
            state.bookFileType,
        )

        val resolved: Bitmap? = if (isAutoCover) {
            if (state.autoGenerateEditorialCovers || state.bookTitle.isNotBlank()) {
                EditorialCoverGenerator.generateNotificationBannerBitmap(
                    title = state.bookTitle,
                    author = "",
                    fileType = state.bookFileType,
                )
            } else {
                null
            }
        } else {
            val decoded = state.bookCover?.takeIf { it.isNotBlank() }?.let { path ->
                val cleanPath = if (path.startsWith("file://")) path.removePrefix("file://") else path
                val file = File(cleanPath)
                if (file.exists()) {
                    try {
                        BitmapFactory.decodeFile(cleanPath)
                    } catch (e: Exception) {
                        Logger.e("Error loading book cover: ${e.message}")
                        null
                    }
                } else {
                    Logger.w("Book cover file not found: $cleanPath")
                    null
                }
            }
            if (decoded != null) {
                try {
                    EditorialCoverGenerator.frameCoverForNotification(decoded)
                } finally {
                    decoded.recycle()
                }
            } else if (state.autoGenerateEditorialCovers && state.bookTitle.isNotBlank()) {
                EditorialCoverGenerator.generateNotificationBannerBitmap(
                    title = state.bookTitle,
                    author = "",
                    fileType = state.bookFileType,
                )
            } else {
                null
            }
        }

        lastCoverBitmap = resolved
        lastArtworkData = resolved?.let { bitmap ->
            try {
                ByteArrayOutputStream().use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 86, stream)
                    stream.toByteArray()
                }
            } catch (e: Exception) {
                Logger.e("Failed to compress artwork: ${e.message}")
                null
            }
        }
        return resolved
    }

    private fun resolveValidDurationMs(state: TtsState): Long {
        if (state.chapterDurationMs > 0L) {
            return state.chapterDurationMs.coerceAtLeast(1000L)
        }
        val chars = state.speakingSentences.sumOf { it.sentence.length.coerceAtLeast(1) }
        return if (chars > 0) {
            (chars * 66.7).toLong().coerceAtLeast(1000L)
        } else {
            60_000L
        }
    }

    private fun createContentIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildNotification(newState: TtsState? = null): Notification {
        val state = newState ?: ttsStateHolder.state.value
        Logger.d("TtsPlaybackService:buildNotification:isPlaying=${state.isPlaying}")

        val nextAction = createAction(
            ACTION_TO_NEXT,
            R.drawable.ic_media_next, getString(R.string.tts_action_next)
        )
        val prevAction = createAction(
            ACTION_TO_PREV,
            R.drawable.ic_media_previous, getString(R.string.tts_action_prev)
        )

        val playPauseAction = if (state.isPlaying) {
            createAction(
                ACTION_PAUSE,
                R.drawable.ic_media_pause,
                getString(R.string.tts_action_pause)
            )
        } else {
            createAction(
                ACTION_RESUME,
                R.drawable.ic_media_play,
                getString(R.string.tts_action_play)
            )
        }

        val stopAction =
            createAction(ACTION_STOP, R.drawable.ic_media_stop, getString(R.string.tts_action_stop))

        val title = if (state.bookTitle.isNotEmpty() && state.chapterTitle.isNotEmpty()) {
            "${state.bookTitle} - ${state.chapterTitle}"
        } else {
            getString(R.string.tts_notification_title)
        }

        val contentText = if (state.isBuffering) {
            if (state.chapterTitle.isNotEmpty()) "Loading… · ${state.chapterTitle}" else "Loading…"
        } else {
            state.chapterTitle
        }

        val builder = NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tts_notification)
            .setLargeIcon(resolveCoverBitmap(state))
            .setContentTitle(title)
            .setContentText(contentText)
            .addAction(prevAction)
            .addAction(playPauseAction)
            .addAction(nextAction)
            .addAction(stopAction)
            .setContentIntent(createContentIntent())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)

        mediaSession?.let { session ->
            builder.setStyle(
                MediaStyleNotificationHelper.MediaStyle(session)
                    .setShowActionsInCompactView(0, 1, 2)
            )
        }

        return builder.build()
    }

    private fun updateNotification(state: TtsState) {
        val notifKey = NotifKey(state.isPlaying, state.isBuffering, state.bookTitle, state.chapterTitle)
        if (notifKey == lastNotifKey) return
        lastNotifKey = notifKey
        try {
            notificationManager?.notify(NOTIFICATION_ID, buildNotification(state))
        } catch (e: Exception) {
            Logger.e("更新通知失败: ${e.message}")
        }
    }

    private fun updatePlayerMetadata(state: TtsState) {
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            android.os.Handler(android.os.Looper.getMainLooper()).post { updatePlayerMetadata(state) }
            return
        }
        val player = mediaSession?.player ?: return
        val validDurationMs = resolveValidDurationMs(state)
        forwardingPlayer?.setBuffering(state.isBuffering)
        forwardingPlayer?.updatePlaybackTiming(
            positionMs = state.chapterPositionMs,
            durationMs = validDurationMs,
            bufferedMs = validDurationMs,
            speed = state.speed,
        )

        val metadataKey = Triple(state.bookTitle, state.chapterTitle, state.bookCover.orEmpty())
        val durationChanged = lastMetadataDurationMs <= 0L ||
            kotlin.math.abs(validDurationMs - lastMetadataDurationMs) > 2000L
        if (metadataKey == lastMetadataKey && !durationChanged) {
            return
        }
        lastMetadataKey = metadataKey
        lastMetadataDurationMs = validDurationMs

        resolveCoverBitmap(state)

        // 构建新的 MediaMetadata
        val metadata = MediaMetadata.Builder()
            .setTitle(state.bookTitle)
            .setArtist(state.chapterTitle)
            .setDescription(state.currentLocator?.text.orEmpty())
            .apply {
                lastArtworkData?.let {
                    setArtworkData(it, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                }
            }
            .setDurationMs(validDurationMs)
            .build()

        // 获取当前 MediaItem，或在没有时创建一个带静音 URI 的基础 item
        val currentItem = player.currentMediaItem
        val silenceUri = Uri.fromFile(PathUtil.getDummyWavFile(applicationContext))
        val newItem = (currentItem?.buildUpon() ?: MediaItem.Builder()
            .setMediaId("tts_playback")
            .setUri(silenceUri))
            .setMediaMetadata(metadata)
            .build()

        // 替换当前 MediaItem
        runCatching {
            val currentIndex = player.currentMediaItemIndex
            player.replaceMediaItems(currentIndex, currentIndex + 1, listOf(newItem))
        }
    }

    override fun onDestroy() {
        Logger.i("TtsPlaybackService: 销毁")
        unregisterNoisyReceiver()

        notificationManager?.cancel(NOTIFICATION_ID)

        scope.cancel()

        val sessionToRelease = mediaSession
        mediaSession = null
        if (sessionToRelease != null) {
            runOnMain {
                runCatching {
                    sessionToRelease.player.stop()
                    sessionToRelease.player.release()
                    sessionToRelease.release()
                }
            }
        }
        ttsNavigator?.stop()
        ttsNavigator?.shutdown()
        ttsNavigator = null

        ttsStateHolder.stopPlaying()

        releaseWakeLock()
        releaseAudioFocus()
        super.onDestroy()
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            android.os.Handler(android.os.Looper.getMainLooper()).post { onTimeout(startId, fgsType) }
            return
        }
        Logger.w("TtsPlaybackService: onTimeout startId=$startId fgsType=$fgsType")
        pausedByFocusLoss = false
        unregisterNoisyReceiver()
        ttsStateHolder.pauseTimerSession()
        ttsNavigator?.pause()
        mediaSession?.player?.pause()
        ttsStateHolder.pausedPlay()
        releaseWakeLock()
        releaseAudioFocus()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        isForegroundStarted = false
        stopSelf()
        super.onTimeout(startId, fgsType)
    }

    // Add helper method for self-stopping
    fun stopServiceIfIdle() {
        runOnMain {
            ttsNavigator?.let { navigator ->
                if (!navigator.isPlaying()) {
                    stopSelf()
                }
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                getString(R.string.tts_notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.tts_notification_channel_description)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setSound(null, null)
                enableVibration(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld != true) {
            val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "HandyReader::TtsWakeLock"
            ).apply {
                setReferenceCounted(false)
                acquire(3 * 60 * 60 * 1000L)
            }
            Logger.d("TtsPlaybackService: WakeLock acquired")
        }
        if (wifiLock?.isHeld != true) {
            val wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            if (wifiManager != null) {
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    @Suppress("DEPRECATION")
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wifiManager.createWifiLock(mode, "HandyReader::TtsWifiLock").apply {
                    setReferenceCounted(false)
                    acquire()
                }
                Logger.d("TtsPlaybackService: WifiLock acquired")
            }
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let {
            if (it.isHeld) {
                it.release()
                Logger.d("TtsPlaybackService: WakeLock released")
            }
        }
        wakeLock = null
        wifiLock?.let {
            if (it.isHeld) {
                it.release()
                Logger.d("TtsPlaybackService: WifiLock released")
            }
        }
        wifiLock = null
    }

    private fun releaseAudioFocus() {
        hasAudioFocus = false
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { request ->
                val result = audioManager.abandonAudioFocusRequest(request)
                Logger.i("Audio focus abandon result (API >= O): $result")
            }
        } else {
            audioFocusChangeListener?.let { listener ->
                @Suppress("DEPRECATION")
                val result = audioManager.abandonAudioFocus(listener)
                Logger.i("Audio focus abandon result (API < O): $result")
            }
        }
    }

    private fun shouldShowNotification(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        }
        return true
    }
}
