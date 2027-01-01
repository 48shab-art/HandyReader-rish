package com.wxn.reader.util.tts

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.wxn.base.bean.EngineModelConfig
import com.wxn.base.bean.Locator
import com.wxn.base.bean.SpeakSentence
import com.wxn.base.bean.TTSEngineType
import com.wxn.base.util.Coroutines
import com.wxn.base.util.Logger
import com.wxn.base.util.ToastUtil
import com.wxn.base.util.launchIO
import com.wxn.base.util.withMain
import com.wxn.bookread.data.source.local.TtsPreferencesUtil
import com.wxn.reader.data.source.local.PerfColorTelemetry
import com.wxn.reader.service.TtsEngineStatus
import com.wxn.reader.service.TtsStateHolder
import com.wxn.reader.ui.theme.stringResource
import com.wxn.reader.util.ErrorReportManager
import com.wxn.reader.util.LanguageUtil
import com.wxn.reader.util.tts.offline.OfflineTtsRepository
import com.wxn.reader.util.tts.offline.TtsDownloadPriorityCoordinator
import net.gotev.speech.engine.SherpaOnnxEngine
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import net.gotev.speech.OnShutdownListener
import net.gotev.speech.Speech
import net.gotev.speech.TextToSpeechCallbackAdapter
import net.gotev.speech.engine.PlayErrorCode
import java.util.Locale
import kotlin.math.round
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine


class TtsNavigator(
    val context: Context,
    val ttsPreferencesUtil: TtsPreferencesUtil,
    private val chunkCache: TtsChunkCache? = null,
    private val offlineRepo: OfflineTtsRepository? = null,
    private val resumeStore: TtsResumeStore? = null,
    private val voicePreviewPlayer: TtsVoicePreviewPlayer? = null,
    private val priorityCoordinator: TtsDownloadPriorityCoordinator? = null,
) : ITtsNavigator, DefaultLifecycleObserver {

    private data class EngineConfig(
        val engineType: Int,
        val modelConfig: EngineModelConfig?,
        val speed: Float,
        val pitch: Float,
        val language: Locale,
        val speakerIndex: Int
    )

    private var lastEngineConfig: EngineConfig? = null
    private var shutdownTimerJob: Job? = null
    private val INACTIVITY_TIMEOUT_MS = 60_000L // 60s

    // Tracks the in-flight async Speech.init(...) job so shutdown() can cancel it.
    private var engineInitJob: Job? = null

    // Set for good once shutdown() has been called on this instance. Read from both the
    // main thread (shutdown/stop callers) and the IO dispatcher (engine-init callbacks),
    // so it guards against Speech.init(...) completing right after teardown and leaving a
    // live, never-to-be-released TextToSpeech engine bound to the system TTS service.
    @Volatile
    private var isShutdown = false

    companion object {
        const val TTS_MIN_SPEED = 0.25f
        const val TTS_MAX_SPEED = 3f
        const val TTS_MIN_PITCH = 0.25f
        const val TTS_MAX_PITCH = 3f

        const val TTS_PLAY_MIN_TIMES = 0.0f //
        const val TTS_PLAY_MAX_TIMES = 2.0f

        const val STATUS_NORMAL_FINISH = 0  //正常结束
        const val STATUS_ERROR = -1  //出错结束

        const val STATUS_TIMER_EXPIRED  = 2 // 定时器计时到期
    }

    interface SuspendSpeakCallback {

        fun onTimer() : Boolean

        fun onSpeakSentence(locator: Locator, sentenceIndex: Int)
        fun onSpeakNextChapter(nextChapterIndex: Int): Boolean
        fun onFinished(status: Int)
        fun onError(message: String, isApiKeyMissing: Boolean = false, isNetworkIssue: Boolean = false) {}
        fun onPlaybackProgress(
            chunkIndex: Int,
            paragraphIndex: Int,
            sentenceIndex: Int,
            chunkPositionMs: Long,
            chunkDurationMs: Long,
            chapterPositionMs: Long,
            chapterDurationMs: Long,
        ) {}
        fun onNonBlockingNotice(message: String) {}
        fun onActiveEngineChanged(engine: TTSEngineType) {}
        fun onActiveModelChanged(model: String) {}
        fun onDailyLimitReached(reached: Boolean) {}
        fun onBufferingChanged(isBuffering: Boolean) {}
    }

    private var ttsLocale: Locale = LanguageUtil.LANG_EN.locale
    private var speed = 1.0f
    private var pitch = 1.0f
    private val curSentences = mutableListOf<SpeakSentence>()

    // * 这个是正在加载的位置, 而不是播放的位置,
    @Volatile
    private var playSentenceIndex: Int = 0

    // * 当前正在播放的位置
    @Volatile
    private var speechSentenceIndex: Int = 0

    private var callback: SuspendSpeakCallback? = null
    private val scope = Coroutines.mainScope() // 播放队列：无限制通道，外部向其中发送句子
    private var syncOffsetObserverJob: Job? = null
    private val sentenceChannel = Channel<SpeakSentence>(UNLIMITED)
    private var playJob: Job? = null

    private val mutex = Mutex()

    // Serializes engine creation. Both ensureEngineInitialized() (called on demand by play /
    // setSpeed / setPitch / setLanguage / setSpeakerIndex / getSupportedLanguage) and
    // setEngineInfo() create the engine when `speech == null`. Without a lock two of them can
    // pass the null-check concurrently, each open a TextToSpeech connection to the system engine,
    // and `speech` keeps only the last one assigned - orphaning the other so shutdown() can never
    // release it, leaving the engine process bound forever. Hold this across the check + creation.
    private val engineInitMutex = Mutex()
    private val cloudSwitchMutex = Mutex()
    private val playbackMutex = Mutex()
    private val playbackGenerationId = AtomicLong(0L)

    private val engineInitDeferredRef = AtomicReference(CompletableDeferred<Unit>())

    private var speech: Speech? = null

    @Volatile
    private var activeEngineTypeCode: Int = 0

    @Volatile
    private var pendingSentencesSnapshot: Pair<List<SpeakSentence>, Int>? = null

    private var cloudEngine: CloudTtsAudioEngine? = null

    private val cloudListener = object : CloudTtsAudioEngine.Listener {
        override fun onCheckTimer(): Boolean = callback?.onTimer() ?: true

        override fun onTimerExpired() {
            callback?.onFinished(STATUS_TIMER_EXPIRED)
        }

        override fun onSpeakLocator(locator: Locator, sentenceIndex: Int) {
            speechSentenceIndex = sentenceIndex
            playSentenceIndex = sentenceIndex
            callback?.onSpeakSentence(locator, sentenceIndex)
        }

        override fun onNeedNextChapter(nextChapterIndex: Int): Boolean {
            return callback?.onSpeakNextChapter(nextChapterIndex) ?: false
        }

        override fun onFinishedNormal() {
            callback?.onFinished(STATUS_NORMAL_FINISH)
        }

        override fun onError(message: String, isApiKeyMissing: Boolean, isNetworkIssue: Boolean) {
            callback?.onError(message, isApiKeyMissing, isNetworkIssue)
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
            callback?.onPlaybackProgress(
                chunkIndex = chunkIndex,
                paragraphIndex = paragraphIndex,
                sentenceIndex = sentenceIndex,
                chunkPositionMs = chunkPositionMs,
                chunkDurationMs = chunkDurationMs,
                chapterPositionMs = chapterPositionMs,
                chapterDurationMs = chapterDurationMs,
            )
        }

        override fun onActiveSentenceTiming(
            sentenceIndex: Int,
            positionMs: Long,
            durationMs: Long,
            playbackRate: Float,
            syncedAtElapsedMs: Long,
        ) {
            TtsStateHolder.activeInstance?.updateActiveSentenceTiming(
                sentenceIndex = sentenceIndex,
                positionMs = positionMs,
                durationMs = durationMs,
                playbackRate = playbackRate,
                syncedAtElapsedMs = syncedAtElapsedMs,
            )
        }

        override fun onNonBlockingNotice(message: String) {
            callback?.onNonBlockingNotice(message)
        }

        override fun onActiveEngineChanged(engine: TTSEngineType) {
            callback?.onActiveEngineChanged(engine)
        }

        override fun onActiveModelChanged(model: String) {
            callback?.onActiveModelChanged(model)
        }

        override fun onDailyLimitReached(reached: Boolean) {
            callback?.onDailyLimitReached(reached)
        }

        override fun onBufferingChanged(isBuffering: Boolean) {
            callback?.onBufferingChanged(isBuffering)
        }

        override fun onFallbackToSystemTts(sentenceIndex: Int) {
            Logger.i("TtsNavigator: onFallbackToSystemTts at sentenceIndex=$sentenceIndex")
            cloudEngine?.pause()
            activeEngineTypeCode = TTSEngineType.SYSTEM.engineCode
            callback?.onActiveEngineChanged(TTSEngineType.SYSTEM)
            speechSentenceIndex = sentenceIndex.coerceIn(0, (curSentences.size - 1).coerceAtLeast(0))
            playSentenceIndex = speechSentenceIndex
            callback?.onNonBlockingNotice("Offline policy — playing with System TTS")
            val lang = lastEngineConfig?.language ?: ttsLocale
            setEngineInfo(
                engineType = TTSEngineType.SYSTEM.engineCode,
                modelConfig = null,
                speed = speed,
                pitch = pitch,
                language = lang,
                speakerIndex = 0,
                cloudConfig = null,
            ) { initStatus ->
                if (initStatus == TtsEngineStatus.READY && !isShutdown) {
                    scope.launchIO {
                        restartChannel(needResume = false, forceResume = true)
                    }
                }
            }
        }
    }

    private fun isCloudEngineActive(): Boolean {
        val lastCode = lastEngineConfig?.engineType
        return activeEngineTypeCode == TTSEngineType.GEMINI.engineCode ||
            activeEngineTypeCode == TTSEngineType.EDGE_TTS.engineCode ||
            lastCode == TTSEngineType.GEMINI.engineCode ||
            lastCode == TTSEngineType.EDGE_TTS.engineCode
    }

    init {
        scope.launch {
            ProcessLifecycleOwner.get().lifecycle.addObserver(this@TtsNavigator)
        }
    }

    private fun startShutdownTimer() {
        shutdownTimerJob?.cancel()
        shutdownTimerJob = scope.launchIO {
            Logger.d("TtsNavigator: starting shutdown timer for ${INACTIVITY_TIMEOUT_MS / 1000}s")
            delay(INACTIVITY_TIMEOUT_MS)
            if (speech != null && !isPlaying()) {
                Logger.i("TtsNavigator: inactivity timer expired, releasing engine")
                releaseEngine()
            }
        }
    }

    private fun resetShutdownTimer() {
        if (shutdownTimerJob != null) {
            startShutdownTimer()
        }
    }

    private fun cancelShutdownTimer() {
        shutdownTimerJob?.cancel()
        shutdownTimerJob = null
    }

    private fun releaseEngine() {
        Logger.i("TtsNavigator: releasing engine")
        speech?.shutdown(null)
        speech = null
        cancelShutdownTimer()
    }

    /**
     * Must be called right after a Speech.init(...) completion callback fires. If shutdown()
     * ran while that init was in flight, the engine it just created would otherwise be left
     * live and bound with nothing left to ever release it - this closes that window.
     */
    private fun releaseEngineIfShutdownRequested() {
        if (isShutdown && speech != null) {
            Logger.w("TtsNavigator: engine finished initializing after shutdown, releasing it immediately")
            speech?.shutdown(null)
            speech = null
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        super.onStop(owner)
        Logger.i("TtsNavigator: App went to background, releasing engine if not playing")
        if (!isPlaying()) {
            releaseEngine()
        }
    }

    private suspend fun ensureEngineInitialized(): Boolean {
        if (speech != null) return true
        if (isShutdown) return false

        return engineInitMutex.withLock {
            // Re-check under the lock: setEngineInfo() or another on-demand caller may have
            // created the engine while we waited. Creating a second one here would leak a
            // TextToSpeech connection (see engineInitMutex).
            if (speech != null) return@withLock true
            if (isShutdown) return@withLock false
            val config = lastEngineConfig ?: return@withLock false

            Logger.i("TtsNavigator: re-initializing engine on demand")
            val deferred = CompletableDeferred<Unit>()
            engineInitDeferredRef.set(deferred)

            suspendCancellableCoroutine { continuation ->
                val job = scope.launchIO {
                    if (config.engineType == 1) {
                        if (validTtsConfig(config.engineType, config.modelConfig)) {
                            speech = Speech.init(context, config.engineType, config.modelConfig, config.speed, config.pitch, config.language, config.speakerIndex) { status ->
                                handleInitResult(deferred, status, "SherpaOnnx")
                                releaseEngineIfShutdownRequested()
                                if (continuation.isActive) continuation.resume(status == TextToSpeech.SUCCESS && !isShutdown)
                            }
                        } else {
                            handleInitResult(deferred, TextToSpeech.ERROR, "SherpaOnnx")
                            if (continuation.isActive) continuation.resume(false)
                        }
                    } else {
                        speech = Speech.init(context, config.speed, config.pitch, config.language) { status ->
                            handleInitResult(deferred, status, "BaseTTS")
                            releaseEngineIfShutdownRequested()
                            if (continuation.isActive) continuation.resume(status == TextToSpeech.SUCCESS && !isShutdown)
                        }
                    }
                }
                engineInitJob = job
                // Best-effort: if the job hasn't started the synchronous Speech.init(...) call yet,
                // this prevents it from starting at all. If it already has, releaseEngineIfShutdownRequested()
                // inside the onInit callback above is the guaranteed fallback.
                continuation.invokeOnCancellation { job.cancel() }
            }
        }
    }

    private suspend fun <T> withState(block: suspend () -> T): T = mutex.withLock { block() }

    private suspend fun replaceSentences(sentences: List<SpeakSentence>, startIndex: Int) {
        Logger.d("TtsNavigator:replaceSentences:sentences.size=${sentences.size},startIndex=$startIndex")
        curSentences.clear()
        curSentences.addAll(sentences)
        speechSentenceIndex = startIndex
        playSentenceIndex = startIndex
    }

    override fun skipToPreviousUtterance(): Boolean {
        Logger.i("TtsNavigator:skipToPreviousUtterance")
        resetShutdownTimer()
        if (isCloudEngineActive()) {
            return cloudEngine?.skipToPreviousParagraph() ?: false
        }
        val targetIndex = findPreviousParagraphStartIndex()
        if (targetIndex < 0) {
            Logger.i("TtsNavigator:skipToPreviousUtterance:at start, pass")
            return false
        }
        val genId = playbackGenerationId.incrementAndGet()
        val wasSpeaking = speech?.isSpeaking == true || playJob?.isActive == true
        playJob?.cancel()
        speech?.stopTextToSpeech()
        scope.launchIO {
            playbackMutex.withLock {
                if (playbackGenerationId.get() != genId) return@withLock
                withState {
                    speechSentenceIndex = targetIndex
                    playSentenceIndex = targetIndex
                    curSentences.getOrNull(targetIndex)?.let {
                        callback?.onSpeakSentence(it.locator, targetIndex)
                    }
                }
                restartChannelLocked(needResume = wasSpeaking, genId = genId)
            }
        }
        return true
    }

    override fun skipToNextUtterance(): Boolean {
        Logger.i("TtsNavigator:skipToNextUtterance")
        resetShutdownTimer()
        if (isCloudEngineActive()) {
            return cloudEngine?.skipToNextParagraph() ?: false
        }
        val targetIndex = findNextParagraphStartIndex()
        if (targetIndex < 0) {
            Logger.w("TtsNavigator:skipToNextUtterance:at end, pass")
            return false
        }
        val genId = playbackGenerationId.incrementAndGet()
        val wasSpeaking = speech?.isSpeaking == true || playJob?.isActive == true
        playJob?.cancel()
        speech?.stopTextToSpeech()
        scope.launchIO {
            playbackMutex.withLock {
                if (playbackGenerationId.get() != genId) return@withLock
                withState {
                    speechSentenceIndex = targetIndex
                    playSentenceIndex = targetIndex
                    curSentences.getOrNull(targetIndex)?.let {
                        callback?.onSpeakSentence(it.locator, targetIndex)
                    }
                }
                restartChannelLocked(needResume = wasSpeaking, genId = genId)
            }
        }
        return true
    }

    override fun seekToSentence(sentenceIndex: Int): Boolean {
        Logger.i("TtsNavigator:seekToSentence:$sentenceIndex")
        resetShutdownTimer()
        if (isCloudEngineActive()) {
            return cloudEngine?.seekToSentenceIndex(sentenceIndex) ?: false
        }
        if (curSentences.isEmpty()) return false
        val clamped = sentenceIndex.coerceIn(0, curSentences.lastIndex)
        val genId = playbackGenerationId.incrementAndGet()
        val wasSpeaking = speech?.isSpeaking == true || playJob?.isActive == true
        playJob?.cancel()
        speech?.stopTextToSpeech()
        scope.launchIO {
            playbackMutex.withLock {
                if (playbackGenerationId.get() != genId) return@withLock
                withState {
                    speechSentenceIndex = clamped
                    playSentenceIndex = clamped
                    curSentences.getOrNull(clamped)?.let {
                        callback?.onSpeakSentence(it.locator, clamped)
                    }
                }
                restartChannelLocked(needResume = wasSpeaking, genId = genId)
            }
        }
        return true
    }

    override fun seekToParagraph(paragraphIndex: Int, charOffset: Int): Boolean {
        Logger.i("TtsNavigator:seekToParagraph:$paragraphIndex, charOffset=$charOffset")
        resetShutdownTimer()
        if (isCloudEngineActive()) {
            return cloudEngine?.seekToParagraph(paragraphIndex, charOffset) ?: false
        }
        if (curSentences.isEmpty()) return false
        val targetIndex = (if (charOffset >= 0) {
            curSentences.indexOfFirst {
                it.locator.startParagraphIndex == paragraphIndex &&
                    charOffset in it.locator.startTextOffset until maxOf(it.locator.startTextOffset + 1, it.locator.endTextOffset)
            }.takeIf { it >= 0 }
        } else {
            null
        }) ?: curSentences.indexOfFirst {
            it.locator.startParagraphIndex == paragraphIndex
        }.takeIf { it >= 0 } ?: curSentences.indexOfFirst {
            it.locator.startParagraphIndex > paragraphIndex
        }.takeIf { it >= 0 } ?: curSentences.lastIndex
        return seekToSentence(targetIndex)
    }

    override fun seekToProgress(progress: Float): Boolean {
        Logger.i("TtsNavigator:seekToProgress:$progress")
        resetShutdownTimer()
        if (isCloudEngineActive()) {
            return cloudEngine?.seekToProgress(progress) ?: false
        }
        if (curSentences.isEmpty()) return false
        val clamped = progress.coerceIn(0f, 1f)
        val targetIndex = kotlin.math.round(clamped * curSentences.lastIndex)
            .toInt()
            .coerceIn(0, curSentences.lastIndex)
        return seekToSentence(targetIndex)
    }

    override fun seekToPositionMs(positionMs: Long): Boolean {
        Logger.i("TtsNavigator:seekToPositionMs:$positionMs")
        resetShutdownTimer()
        if (isCloudEngineActive()) {
            return cloudEngine?.seekToPositionMs(positionMs) ?: false
        }
        if (curSentences.isEmpty()) return false
        val totalDurMs = estimateSystemChapterDurationMs(curSentences).coerceAtLeast(1L)
        val progress = (positionMs.toFloat() / totalDurMs.toFloat()).coerceIn(0f, 1f)
        return seekToProgress(progress)
    }

    private fun estimateSystemChapterDurationMs(sentences: List<SpeakSentence>): Long {
        if (sentences.isEmpty()) return 0L
        val chars = sentences.sumOf { it.sentence.length.coerceAtLeast(1) }
        return (chars * 66.7).toLong().coerceAtLeast(1000L)
    }

    private fun findPreviousParagraphStartIndex(): Int {
        val list = curSentences
        if (list.isEmpty() || speechSentenceIndex <= 0) return -1
        val curIdx = speechSentenceIndex.coerceIn(0, list.lastIndex)
        val curPara = list[curIdx].locator.startParagraphIndex
        // Walk backwards to find the previous paragraph
        var prevParaEnd = curIdx - 1
        while (prevParaEnd >= 0 && list[prevParaEnd].locator.startParagraphIndex == curPara) {
            prevParaEnd--
        }
        if (prevParaEnd < 0) {
            // Already in the first paragraph; jump to start of first paragraph if not at 0
            return if (curIdx > 0) 0 else -1
        }
        val targetPara = list[prevParaEnd].locator.startParagraphIndex
        var prevParaStart = prevParaEnd
        while (prevParaStart > 0 && list[prevParaStart - 1].locator.startParagraphIndex == targetPara) {
            prevParaStart--
        }
        return prevParaStart
    }

    private fun findNextParagraphStartIndex(): Int {
        val list = curSentences
        if (list.isEmpty() || speechSentenceIndex >= list.lastIndex) return -1
        val curIdx = speechSentenceIndex.coerceIn(0, list.lastIndex)
        val curPara = list[curIdx].locator.startParagraphIndex
        for (i in (curIdx + 1) until list.size) {
            if (list[i].locator.startParagraphIndex != curPara) {
                return i
            }
        }
        return (curIdx + 1).takeIf { it < list.size } ?: -1
    }

    override fun setSpeakSentences(sentences: List<SpeakSentence>, startSentenceIndex: Int) {
        Logger.i("TtsNavigator::setSpeakSentences:sentences.size=${sentences.size},startSentenceIndex=$startSentenceIndex")
        resetShutdownTimer()
        val snapshot = sentences.toList()
        pendingSentencesSnapshot = snapshot to startSentenceIndex
        if (isCloudEngineActive()) {
            scope.launchIO {
                cloudSwitchMutex.withLock {
                    if (!isCloudEngineActive()) return@withLock
                    withState {
                        replaceSentences(snapshot, startSentenceIndex)
                        pendingSentencesSnapshot = null
                    }
                    try {
                        cloudEngine?.setSentences(snapshot, startSentenceIndex)
                    } catch (t: Throwable) {
                        Logger.e("TtsNavigator: cloudEngine.setSentences failed: ${t.message}", t)
                    }
                }
            }
            return
        }
        scope.launchIO {
            if (isCloudEngineActive()) {
                cloudSwitchMutex.withLock {
                    if (!isCloudEngineActive()) return@withLock
                    withState {
                        replaceSentences(snapshot, startSentenceIndex)
                        pendingSentencesSnapshot = null
                    }
                    try {
                        cloudEngine?.setSentences(snapshot, startSentenceIndex)
                    } catch (t: Throwable) {
                        Logger.e("TtsNavigator: cloudEngine.setSentences (late cloud switch) failed: ${t.message}", t)
                    }
                }
                return@launchIO
            }
            withState {
                if (isCloudEngineActive()) return@withState
                replaceSentences(snapshot, startSentenceIndex)
                pendingSentencesSnapshot = null
            }
            if (!isCloudEngineActive()) {
                restartChannel(false)
            }
        }
    }

    override fun setSpeakCallback(callback: SuspendSpeakCallback?) {
        this.callback = callback
    }

    override fun play() {
        Logger.i("TtsNavigator:play")
        cancelShutdownTimer()
        if (isCloudEngineActive()) {
            playJob?.cancel()
            playJob = null
            scope.launchIO {
                cloudSwitchMutex.withLock {
                    if (!isCloudEngineActive()) return@withLock
                    val engine = cloudEngine
                    if (engine == null) {
                        Logger.e("TtsNavigator: cloudEngine is null while cloud engine active ($activeEngineTypeCode)")
                        callback?.onError("TTS engine is still initializing. Please try again.", false, false)
                        return@withLock
                    }
                    try {
                        engine.play()
                    } catch (t: Throwable) {
                        Logger.e("TtsNavigator: cloudEngine.play failed: ${t.message}", t)
                        callback?.onError(t.message ?: "Cloud TTS failed", false, false)
                    }
                }
            }
            return
        }
        val genId = playbackGenerationId.incrementAndGet()
        playJob?.cancel()
        Logger.i("TtsNavigator:play:cancel old playJob (genId=$genId)")
        playJob = scope.launchIO {
            Logger.i("TtsNavigator:play:into io coroutine and then wait for init")
            if (isCloudEngineActive() || playbackGenerationId.get() != genId) return@launchIO
            if (!ensureEngineInitialized()) {
                if (isCloudEngineActive() || playbackGenerationId.get() != genId) return@launchIO
                val reason = "TtsNavigator STATUS_ERROR(-1): engine initialization failed"
                Logger.e(reason)
                PerfColorTelemetry.recordAudioEvent(reason, isError = true)
                ErrorReportManager.recordRaw(context = context, bookFormat = "TTS", modelCalled = "TTS_NAV", httpCode = null, rawError = reason)
                if (playbackGenerationId.get() == genId) callback?.onFinished(STATUS_ERROR)
                return@launchIO
            }
            waitForInit()
            if (isCloudEngineActive() || playbackGenerationId.get() != genId) return@launchIO
            Logger.i("TtsNavigator:play: engine init is success, then continue")

            val (canPlay, sentences, startIndex) = withState {
                if (curSentences.isEmpty()) {
                    Triple(false, emptyList<SpeakSentence>(), 0)
                } else {
                    if (playSentenceIndex < 0 || playSentenceIndex >= curSentences.size) {
                        Logger.w("TtsNavigator:play: clamping stale playSentenceIndex=$playSentenceIndex for size=${curSentences.size}")
                        playSentenceIndex = 0
                    }
                    Triple(true, curSentences, playSentenceIndex)
                }
            }
            Logger.d("TtsNavigator::canPlay=$canPlay,sentences.size=${sentences.size},startIndex=$startIndex")

            if (!canPlay) {
                val reason = "TtsNavigator STATUS_ERROR(-1): sentences empty (idx=$playSentenceIndex, size=${curSentences.size})"
                Logger.e(reason)
                PerfColorTelemetry.recordAudioEvent(reason, isError = true)
                ErrorReportManager.recordRaw(context = context, bookFormat = "TTS", modelCalled = "TTS_NAV", httpCode = null, rawError = reason)
                if (playbackGenerationId.get() == genId) callback?.onFinished(STATUS_ERROR)
                return@launchIO
            }

            // 标记是否请求了下一章
            if (speech?.engineType == 0) {
                speech?.setTextToSpeechQueueMode(TextToSpeech.QUEUE_ADD)
                speech?.setAudioStream(AudioManager.STREAM_MUSIC)
            }

            for (sentence in sentenceChannel) {
                Logger.d("TtsNavigator::play:get sentence[$sentence], isActive=$isActive")
                // 检查是否被取消
                if (!isActive || playbackGenerationId.get() != genId) {
                    if (playbackGenerationId.get() == genId) callback?.onFinished(STATUS_NORMAL_FINISH)
                    break
                }

                if (callback?.onTimer() != true) {
                    Logger.d("TtsNavigator::play:onSpeakSentence return false, over the time limit.")
                    // 超过播放时长限制,正常退出
                    if (playbackGenerationId.get() == genId) callback?.onFinished(STATUS_TIMER_EXPIRED)
                    break
                }

                // Pre-buffer 2-3 upcoming sentences on a background thread for local sherpa-onnx
                if (speech?.engineType == 1) {
                    val nextStart = (playSentenceIndex + 1).coerceAtLeast(0)
                    if (nextStart < curSentences.size) {
                        val upcoming = curSentences.subList(
                            nextStart,
                            minOf(nextStart + 3, curSentences.size),
                        ).toList()
                        speech?.prebuffer(upcoming)
                    }
                }

                // 播放句子（挂起直到播放完成）
                resetShutdownTimer()
                val result = innerPlay(sentence, genId)

                Logger.d("TtsNavigator::play:play result=[$result],check agian:isActive=$isActive")
                if (!isActive || playbackGenerationId.get() != genId) { // 播放过程中可能被取消（如暂停）
                    if (playbackGenerationId.get() == genId) callback?.onFinished(STATUS_NORMAL_FINISH)
                    break
                }

                when (result) {
                    1 -> {
                        // 播放成功，索引自增
                        withState {
                            playSentenceIndex++
                        }
                    }
                    0 -> {
                        callback?.onFinished(STATUS_NORMAL_FINISH)
                        break
                    }
                    else -> {
                        // 播放出错
                        val reason = "TtsNavigator STATUS_ERROR(-1): innerPlay returned $result (engine=${speech?.engineType})"
                        Logger.e(reason)
                        PerfColorTelemetry.recordAudioEvent(reason, isError = true)
                        ErrorReportManager.recordRaw(context = context, bookFormat = "TTS", modelCalled = "TTS_NAV", httpCode = null, rawError = reason)
                        callback?.onFinished(STATUS_ERROR)
                        break
                    }
                }
            }
        }
    }

    /***
     * //更新播放位置, 当设置了播放时长控制,则检测是否已经达到或者超过了播放时长,是,则中断播放
     */
    private fun whenSentenceStart(utteranceId: String?) {
        Logger.i("TtsNavigator::whenSentenceStart:utteranceId=$utteranceId")
        if (!utteranceId.isNullOrEmpty()) {
            var targetSentence: SpeakSentence? = null
            var targetIndex: Int = -1

            val sentences = curSentences
            for ((index, sentence) in sentences.withIndex()) {
                if (sentence.locator.id == utteranceId) {
                    targetSentence = sentence
                    targetIndex = index
                    break
                }
            }
            if (targetIndex >= 0 && targetSentence != null) {
                Logger.i("TtsNavigator::whenSentenceStart: update play locator[${targetSentence}] and index[$targetIndex]")
                //更新播放位置,  让界面高亮当前播放位置
                // 当设置了播放时长控制,则检测是否已经达到或者超过了播放时长,是,则中断播放
                scope.launchIO {
                    withState {
                        speechSentenceIndex = targetIndex
                    }
                }
                callback?.onSpeakSentence(targetSentence.locator, targetIndex)
                val totalDurMs = estimateSystemChapterDurationMs(sentences)
                val charsBefore = sentences.take(targetIndex).sumOf { it.sentence.length.coerceAtLeast(1) }
                val totalChars = sentences.sumOf { it.sentence.length.coerceAtLeast(1) }.coerceAtLeast(1)
                val chapterPosMs = ((totalDurMs * charsBefore.toLong()) / totalChars.toLong()).coerceIn(0L, totalDurMs)
                callback?.onPlaybackProgress(
                    chunkIndex = 0,
                    paragraphIndex = targetSentence.locator.startParagraphIndex,
                    sentenceIndex = targetIndex,
                    chunkPositionMs = chapterPosMs,
                    chunkDurationMs = totalDurMs,
                    chapterPositionMs = chapterPosMs,
                    chapterDurationMs = totalDurMs,
                )
                val estSentenceDurationMs = (targetSentence.sentence.length.coerceAtLeast(1) * 66.7)
                    .toLong()
                    .coerceAtLeast(240L)
                TtsStateHolder.activeInstance?.updateActiveSentenceTiming(
                    sentenceIndex = targetIndex,
                    positionMs = 0L,
                    durationMs = estSentenceDurationMs,
                    playbackRate = speed.coerceIn(0.25f, 3.0f),
                    syncedAtElapsedMs = SystemClock.elapsedRealtime(),
                )
            }
        }
    }

    /****
     * 播放完成一句之后,
     * 检测是否到达了这一章节的最后一句, 如果是,返回true
     */
    private fun whenSentencePlayEnd(utteranceId: String?): Boolean {
        Logger.i("TtsNavigator::whenSentencePlayEnd:utteranceId=$utteranceId")

        if (utteranceId.isNullOrEmpty()) {
            return false
        }

        var targetSentence: SpeakSentence? = null
        var targetIndex: Int = -1
        val sentences = curSentences
        for ((index, sentence) in sentences.withIndex()) {
            if (sentence.locator.id == utteranceId) {
                targetSentence = sentence
                targetIndex = index
                break
            }
        }

        if (targetIndex < 0 || targetSentence == null) {
            return false
        }

        var chapterRequested = false
        // 如果已到列表末尾，请求下一章
        if (targetIndex >= sentences.size - 1) {
            val nextChapterIndex = targetSentence.locator.chapterIndex + 1
            //去尝试加载下一章节
            val shouldContinue = callback?.onSpeakNextChapter(nextChapterIndex) == true
            Logger.i("TtsNavigator::whenSentencePlayEnd: reach chapter end, shouldContinue=$shouldContinue")
            if (!shouldContinue) {
                // 没有下一章，正常结束
                callback?.onFinished(STATUS_NORMAL_FINISH)
            } else {
                chapterRequested = true
                // 等待外部调用 setSpeakSentences 追加新句子
                // 此时通道为空，for 循环会挂起，直到新句子到来
            }
        }
        return chapterRequested
    }

    private suspend fun innerPlay(text: SpeakSentence, genId: Long): Int {
        Logger.d("TtsNavigator::innerPlay:text[$text]")
        if (playbackGenerationId.get() != genId) return 0
        val prefs = ttsPreferencesUtil.ttsPreferencesFlow.firstOrNull()
        var spokenText = TtsTextPreprocessor.applyCustomPronunciations(
            text.sentence,
            prefs?.customPronunciationsJson,
        )
        if (prefs?.devanagariHinglishAudio == true) {
            val isEnglishSherpa = activeEngineTypeCode == TTSEngineType.OFFLINE_NEURAL_AI.engineCode &&
                TtsTextPreprocessor.isSingleLanguageEnglishSherpaModel(
                    lastEngineConfig?.language?.toLanguageTag(),
                    lastEngineConfig?.modelConfig?.engineModel,
                )
            val isNonMultilingualEnglishEdge = activeEngineTypeCode == TTSEngineType.EDGE_TTS.engineCode &&
                TtsVoiceCatalog.isNonMultilingualEnglishEdgeVoice(prefs.edgeVoice)
            if (!isEnglishSherpa && !isNonMultilingualEnglishEdge) {
                val keys = GeminiTtsCredentialStore(context).getApiKeys()
                if (keys.isNotEmpty()) {
                    spokenText = TtsTextPreprocessor.convertHinglishToDevanagariCached(context, spokenText, keys)
                }
            }
        }
        if (playbackGenerationId.get() != genId) return 0
        val payloadSentence = if (spokenText == text.sentence) text else text.copy(sentence = spokenText)
        val start = System.currentTimeMillis()
        return suspendCancellableCoroutine { coroutination ->
            speech?.say(
                payloadSentence,
                if (speech?.engineType == 0) {
                    object : TextToSpeechCallbackAdapter() {
                        override fun onStart(utteranceId: String?) {
                            if (playbackGenerationId.get() != genId) return
                            Logger.d("TtsNavigator::innerPlay say callback onStart:$utteranceId")
                            whenSentenceStart(utteranceId)
                        }

                        override fun onCompleted(utteranceId: String?) {
                            if (playbackGenerationId.get() != genId) {
                                if (coroutination.isActive) coroutination.resume(0)
                                return
                            }
                            val duration = System.currentTimeMillis() - start
                            Logger.d("TtsNavigator::innerPlay say callback onCompleted duration[${duration}ms], $utteranceId")
                            whenSentencePlayEnd(utteranceId)
                            if (coroutination.isActive) coroutination.resume(1)
                        }

                        override fun onError(utteranceId: String?, code: PlayErrorCode) {
                            val duration = System.currentTimeMillis() - start
                            Logger.d("TtsNavigator::innerPlay say callback onError duration[${duration}ms], code=$code, $utteranceId")
                            if (coroutination.isActive) coroutination.resume(0)
                        }
                    }
                } else {
                    object : TextToSpeechCallbackAdapter() {
                        override fun onPrepare(utteranceId: String?) {
                            if (playbackGenerationId.get() != genId) {
                                if (coroutination.isActive) coroutination.resume(0)
                                return
                            }
                            Logger.d("TtsNavigator::innerPlay say callback onPrepare:$utteranceId")
                            if (coroutination.isActive) coroutination.resume(1) //这个时候返回, 让外部继续执行,去将下一段文本转换成音频流
                        }

                        override fun onStart(utteranceId: String?) {
                            super.onStart(utteranceId)
                            if (playbackGenerationId.get() != genId) return
                            whenSentenceStart(utteranceId)
                        }

                        override fun onCompleted(utteranceId: String?) {
                            super.onCompleted(utteranceId)
                            if (playbackGenerationId.get() != genId) return
                            whenSentencePlayEnd(utteranceId)
                        }

                        override fun onError(utteranceId: String?, code: PlayErrorCode) {
                            super.onError(utteranceId, code)
                            Logger.w("TtsNavigator::innerPlay say callback onError, code=$code, $utteranceId")
                            val errCode = when(code) {
                                PlayErrorCode.PlayErrorShuttingDown,
                                    PlayErrorCode.PlayErrorStop,
                                    PlayErrorCode.PlayErrorTtsIsNull -> {
                                        0
                                    }
                                else -> -1
                            }
                            if (coroutination.isActive) coroutination.resume(errCode)
                        }
                    }
                }
            )
        }
    }

    override fun setSpeed(speed: Float) {
        Logger.i("TtsNavigator::setSpeed:speed=$speed, oldSpeed=${this.speed}")
        resetShutdownTimer()
        val speechSpeed = (round(speed * 100) / 100f).coerceIn(TTS_MIN_SPEED, TTS_MAX_SPEED)
        if (speechSpeed != this.speed) {
            this.speed = speechSpeed
            lastEngineConfig = lastEngineConfig?.copy(speed = speechSpeed)
            scope.launch {
                ttsPreferencesUtil.ttsPreferencesFlow.firstOrNull()?.let { preferences ->
                    ttsPreferencesUtil.updatePreferences(
                        preferences.copy(
                            speed = speechSpeed
                        )
                    )
                }
            }
            if (isCloudEngineActive()) {
                cloudEngine?.setSpeed(speechSpeed)
                return
            }
            scope.launchIO {
                Logger.d("TtsNavigator::setSpeed: try to wait engine init")
                if (!ensureEngineInitialized()) return@launchIO
                waitForInit()
                Logger.d("TtsNavigator::setSpeed: engine init done, continue")
                if (speech?.setTextToSpeechRate(speechSpeed) == TextToSpeech.SUCCESS) {
                    Logger.d("TtsNavigator::setSpeed: success")
                    restartChannel()
                } else {
                    Logger.e("TtsNavigator::setSpeed:set speed failed.")
                }
            }
        }
    }

    private suspend fun restartChannel(needResume: Boolean = true, forceResume: Boolean = false) {
        val genId = playbackGenerationId.incrementAndGet()
        playbackMutex.withLock {
            if (playbackGenerationId.get() != genId) return@withLock
            restartChannelLocked(needResume, forceResume, genId)
        }
    }

    private suspend fun restartChannelLocked(
        needResume: Boolean = true,
        forceResume: Boolean = false,
        genId: Long = playbackGenerationId.get(),
    ) {
        Logger.i("TtsNavigator::restartChannel::needResume=$needResume, genId=$genId")
        val isPlaying = isPlaying()
        if (forceResume || (isPlaying && needResume)) {
            pauseAndWait()
        }
        if (playbackGenerationId.get() != genId) return
        val (sentences, startIndex) = withState {
            playSentenceIndex = speechSentenceIndex
            Pair(curSentences.toList(), speechSentenceIndex)
        }
        // 清空通道
        while (sentenceChannel.tryReceive().isSuccess) {  /*do nothing*/ }

        val size = sentences.size
        if (size > 0 && startIndex in 0 until size) {
            sentences.drop(startIndex).forEach {
                sentenceChannel.trySend(it)
            }
        }
        if ((forceResume || (isPlaying && needResume)) && playbackGenerationId.get() == genId) {
            play()
        }
    }

    override fun setPitch(pitch: Float) {
        Logger.i("TtsNavigator:setPitch:pitch[$pitch],ttsPitch[${this.pitch}]]")
        resetShutdownTimer()

        val speechPitch = (round(pitch * 100) / 100f).coerceIn(TTS_MIN_PITCH, TTS_MAX_PITCH)
        if (speechPitch != this.pitch) {
            this.pitch = speechPitch
            lastEngineConfig = lastEngineConfig?.copy(pitch = speechPitch)
            scope.launch {
                ttsPreferencesUtil.ttsPreferencesFlow.firstOrNull()?.let { preferences ->
                    ttsPreferencesUtil.updatePreferences(
                        preferences.copy(
                            pitch = speechPitch
                        )
                    )
                }
            }
            scope.launchIO {
                Logger.d("TtsNavigator:setPitch: try to wait engine init")
                if (!ensureEngineInitialized()) return@launchIO
                waitForInit()
                Logger.d("TtsNavigator:setPitch: engine init done, continue")
                if (speech?.setTextToSpeechPitch(speechPitch) == TextToSpeech.SUCCESS) {
                    Logger.d("TtsNavigator:setPitch success")
                    restartChannel()
                } else {
                    Logger.e("TtsNavigator::setPitch:set pitch failed.")
                }
            }
        }
    }

    override fun getSupportedLanguage(onDataCollect: (Set<Locale>) -> Unit) {
        scope.launchIO {
            if (!ensureEngineInitialized()) {
                onDataCollect.invoke(emptySet())
                return@launchIO
            }
            waitForInit()
            val locales = speech?.supportedTtsLanguages
            onDataCollect.invoke(locales ?: emptySet<Locale>())
        }
    }

    override fun setLanguage(newlocale: Locale, onLanguageChanged: (Boolean) -> Unit) {
        Logger.i("TtsNavigator:setLanguage:newLocale[${newlocale.language}],ttsLocale[${ttsLocale.language}]]")
        resetShutdownTimer()
        scope.launchIO {
            Logger.i("TtsNavigator:setLanguage: try to wait engine init")
            if (!ensureEngineInitialized()) {
                onLanguageChanged.invoke(false)
                return@launchIO
            }
            waitForInit()
            Logger.i("TtsNavigator:setLanguage: engine init done, continue")
            if (newlocale != this@TtsNavigator.ttsLocale) {
                val status = speech?.setLocale(newlocale) ?: -1
                Logger.i("TtsNavigator:setLanguage done, status=$status, language=$newlocale")
                if (status < 0) {
                    Logger.e(
                        "TtsNavigator::setLanguage::language not support[${
                            when (status) {
                                -1 -> "LANG_MISSING_DATA"
                                -2 -> "LANG_NOT_SUPPORTED"
                                else -> "OTHER ISSUE"
                            }
                        }]"
                    )
                    onLanguageChanged.invoke(false)
                }

                this@TtsNavigator.ttsLocale = newlocale
                restartChannel()

                Logger.d("TtsNavigator::setLanguage::newlocale[$newlocale], supportLanguage[$status]")
                scope.launch {
                    ttsPreferencesUtil.ttsPreferencesFlow.firstOrNull()?.let { preferences ->
                        ttsPreferencesUtil.updatePreferences(
                            preferences.copy(
                                localeCode = newlocale.language
                            )
                        )
                    }
                }
            }
            onLanguageChanged.invoke(true)
        }
    }

    override fun setSpeakerIndex(index: Int) {
        Logger.i("TtsNavigator:setSpeakerIndex:index=$index")
        resetShutdownTimer()
        scope.launchIO {
            Logger.i("TtsNavigator:setSpeakerIndex: try to wait engine init")
            if (!ensureEngineInitialized()) return@launchIO
            waitForInit()
            Logger.i("TtsNavigator:setSpeakerIndex: engine init done, continue")
            speech?.setSpeakerIndex(index)
            restartChannel()
            Logger.d("TtsNavigator:setSpeakerIndex:done")
        }
    }

    override fun setEngineInfo(
        engineType: Int,
        modelConfig: EngineModelConfig?,
        speed: Float,
        pitch: Float,
        language: Locale,
        speakerIndex: Int,
        cloudConfig: CloudTtsAudioEngine.Config?,
        onInit: (TtsEngineStatus) -> Unit) {
        Logger.i("TtsNavigator:setEngineInfo:engineType=$engineType,config=$modelConfig," +
                "speed=$speed,pitch=$pitch,language=$language,speakerIndex=$speakerIndex")
        val validSpeed = (round(speed * 100) / 100f).coerceIn(TTS_MIN_SPEED, TTS_MAX_SPEED)
        val validPitch = (round(pitch * 100) / 100f).coerceIn(TTS_MIN_PITCH, TTS_MAX_PITCH)
        this.speed = validSpeed
        this.pitch = validPitch
        this.activeEngineTypeCode = engineType
        lastEngineConfig = EngineConfig(engineType, modelConfig, validSpeed, validPitch, language, speakerIndex)
        cancelShutdownTimer()

        val isCloud = engineType == TTSEngineType.GEMINI.engineCode ||
            engineType == TTSEngineType.EDGE_TTS.engineCode

        if (isCloud) {
            scope.launchIO {
                cloudSwitchMutex.withLock {
                    try {
                        if (isShutdown) return@withLock
                        playbackGenerationId.incrementAndGet()
                        playJob?.cancel()
                        playJob = null
                        val oldSpeech = speech
                        speech = null
                        runCatching { oldSpeech?.shutdown(null) }

                        val resolvedConfig = cloudConfig ?: CloudTtsAudioEngine.Config(
                            engineType = TTSEngineType.fromCode(engineType),
                            speed = validSpeed,
                            geminiApiKey = "",
                            geminiModel = "gemini-3.8-flash-tts",
                            geminiVoice = "Kore",
                            geminiStylePrompt = "",
                            edgeVoice = "en-US-AriaNeural",
                        )

                        if (engineType == TTSEngineType.GEMINI.engineCode && resolvedConfig.geminiApiKey.isBlank()) {
                            val firstChapter = curSentences.firstOrNull()?.locator?.chapterIndex
                            val isOfflineReady = resolvedConfig.bookId > 0L && firstChapter != null &&
                                offlineRepo?.isChapterDownloaded(
                                    resolvedConfig.bookId,
                                    firstChapter,
                                    engine = TTSEngineType.GEMINI.name,
                                ) == true
                            if (!isOfflineReady) {
                                runCatching { cloudEngine?.stop() }
                                callback?.onError(
                                    message = "Gemini API key is missing. Add it in TTS Settings.",
                                    isApiKeyMissing = true,
                                    isNetworkIssue = false,
                                )
                                onInit(TtsEngineStatus.FAILED)
                                return@withLock
                            }
                        }

                        val engine = cloudEngine ?: CloudTtsAudioEngine(
                            chunkCache = chunkCache,
                            offlineRepo = offlineRepo,
                            resumeStore = resumeStore,
                            voicePreviewPlayer = voicePreviewPlayer,
                            priorityCoordinator = priorityCoordinator,
                        ).also { cloudEngine = it }
                        engine.setListener(cloudListener)
                        // Pause active playback cleanly before swapping engine config
                        if (engine.isPlaying()) {
                            engine.pause()
                        }
                        engine.updateConfig(resolvedConfig)
                        if (syncOffsetObserverJob == null) {
                            syncOffsetObserverJob = scope.launch {
                                ttsPreferencesUtil.ttsPreferencesFlow.collect { prefs ->
                                    cloudEngine?.setHighlightSyncOffsetMs(
                                        kotlin.math.round(prefs.highlightSyncOffsetSec * 1000f).toLong()
                                    )
                                }
                            }
                        }
                        val (sentencesSnapshot, startIdxSnapshot) = withState {
                            val pending = pendingSentencesSnapshot
                            if (pending != null) {
                                replaceSentences(pending.first, pending.second)
                                pendingSentencesSnapshot = null
                                pending.first to pending.second
                            } else {
                                curSentences.toList() to speechSentenceIndex
                            }
                        }
                        val savedResume = if (resolvedConfig.bookId > 0L) resumeStore?.get(resolvedConfig.bookId) else null
                        val chapterIdx = sentencesSnapshot.firstOrNull()?.locator?.chapterIndex
                        val targetVoiceBase = when (resolvedConfig.engineType) {
                            TTSEngineType.GEMINI -> "${resolvedConfig.geminiModel}_${resolvedConfig.geminiVoice}"
                            else -> resolvedConfig.edgeVoice
                        }
                        val resumeMatchesEngine = savedResume != null &&
                            savedResume.engine == resolvedConfig.engineType.name &&
                            (savedResume.voice.isBlank() || savedResume.voice.startsWith(targetVoiceBase))
                        val shouldResumeExact = resumeMatchesEngine &&
                            savedResume != null &&
                            chapterIdx != null &&
                            savedResume.chapterIndex == chapterIdx &&
                            kotlin.math.abs(savedResume.sentenceIndex - startIdxSnapshot) <= 6
                        if (shouldResumeExact && savedResume != null) {
                            engine.setSentences(
                                sentences = sentencesSnapshot,
                                startSentenceIndex = savedResume.sentenceIndex,
                                resumeChunkIndex = savedResume.chunkIndex,
                                resumePositionMs = savedResume.currentPositionMs,
                            )
                        } else {
                            engine.setSentences(sentencesSnapshot, startIdxSnapshot)
                        }
                        onInit(if (isShutdown) TtsEngineStatus.FAILED else TtsEngineStatus.READY)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        Logger.e("TtsNavigator: cloud setEngineInfo failed: ${t.message}", t)
                        callback?.onError("Failed to initialize TTS engine: ${t.message ?: "Unknown error"}", false, false)
                        onInit(TtsEngineStatus.FAILED)
                    }
                }
            }
            return
        }

        // Switching to System / Sherpa: stop cloud engine cleanly
        runCatching { cloudEngine?.stop() }

        scope.launchIO {  //切换到协程中执行
            if (isShutdown) return@launchIO
            val oldEngineType = speech?.engineType ?: -1
            val oldModelConfig = speech?.config
            if (oldEngineType != engineType) {  //系统引擎 <-->  Sherpa引擎  两者之间切换
                if (oldEngineType == -1 || speech == null) {  //还没有引擎 ,第一次初始化引擎
                    engineInitMutex.withLock {
                        if (speech != null) {
                            // A concurrent on-demand initializer created the engine while we waited
                            // for the lock; reuse it instead of opening a second connection.
                            onInit(if (isShutdown) TtsEngineStatus.FAILED else TtsEngineStatus.READY)
                        } else {
                            val newDeferred = CompletableDeferred<Unit>()
                            engineInitDeferredRef.set(newDeferred)

                            if (engineType == 1) {
                                if (validTtsConfig(engineType, modelConfig)) {
                                    SherpaOnnxEngine.onAudioGenerated = { samples, sampleRate, modelName, spk ->
                                        val voiceKey = "${modelName}_spk${spk}"
                                        if (voicePreviewPlayer != null &&
                                            sampleRate > 0 &&
                                            samples.size >= sampleRate * 2 &&
                                            !voicePreviewPlayer.hasBookPreviewClip(TTSEngineType.OFFLINE_NEURAL_AI, voiceKey)
                                        ) {
                                            val pcmBytes = ByteArray(samples.size * 2)
                                            for (i in samples.indices) {
                                                val s = (samples[i].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                                                pcmBytes[i * 2] = (s.toInt() and 0xFF).toByte()
                                                pcmBytes[i * 2 + 1] = ((s.toInt() ushr 8) and 0xFF).toByte()
                                            }
                                            voicePreviewPlayer.saveBookPreviewClipIfMissing(
                                                engine = TTSEngineType.OFFLINE_NEURAL_AI,
                                                voiceId = voiceKey,
                                                audio = PcmAudio(pcmBytes = pcmBytes, sampleRate = sampleRate, channelCount = 1),
                                            )
                                        }
                                    }
                                    speech = Speech.init(context, engineType, modelConfig, speed, pitch, language, speakerIndex) { status ->
                                        handleInitResult(newDeferred, status, "SherpaOnnx") //  通知等待者
                                        releaseEngineIfShutdownRequested()
                                        onInit(if (status == TextToSpeech.SUCCESS && !isShutdown) TtsEngineStatus.READY else TtsEngineStatus.FAILED)
                                    }
                                } else {
                                    onInit(TtsEngineStatus.NEED_MODEL)
                                    ToastUtil.showLong(stringResource(com.wxn.reader.R.string.err_no_valid_engine_model))
                                    handleInitResult(newDeferred, TextToSpeech.ERROR, "SherpaOnnx")
                                }
                            } else {
                                speech = Speech.init(context, speed, pitch, language) { status ->
                                    handleInitResult(newDeferred, status, "BaseTTS")
                                    releaseEngineIfShutdownRequested()
                                    onInit(if (status == TextToSpeech.SUCCESS && !isShutdown) TtsEngineStatus.READY else TtsEngineStatus.FAILED)
                                }
                            }
                        }
                    }
                } else {  //有其他引擎, 先关闭其他引擎
                    if (isPlaying()) {
                        pause()         // 会停止speech ,但是不会清空 sentences
                    }

                    val oldDeferred = engineInitDeferredRef.get()
                    // 尝试取消旧的初始化（如果还在进行中）
                    if (!oldDeferred.isCompleted) {
                        oldDeferred.completeExceptionally(
                            CancellationException("Engine switching from $oldEngineType to $engineType")
                        )
                    }
                    val newDeferred = CompletableDeferred<Unit>()
                    engineInitDeferredRef.set(newDeferred)

                    val oldSpeech = speech
                    speech = null    // 先断开引用，防止其他线程访问
                    oldSpeech?.shutdown {
                        scope.launchIO {
                            delay(30)
                            Logger.i("TtsNavigator:setEngineInfo:wait shutdown last Engine then start new Engine.")
                            if (isShutdown) return@launchIO

                            if (engineType == 1) {
                                if (validTtsConfig(engineType, modelConfig)) {
                                    SherpaOnnxEngine.onAudioGenerated = { samples, sampleRate, modelName, spk ->
                                        val voiceKey = "${modelName}_spk${spk}"
                                        if (voicePreviewPlayer != null &&
                                            sampleRate > 0 &&
                                            samples.size >= sampleRate * 2 &&
                                            !voicePreviewPlayer.hasBookPreviewClip(TTSEngineType.OFFLINE_NEURAL_AI, voiceKey)
                                        ) {
                                            val pcmBytes = ByteArray(samples.size * 2)
                                            for (i in samples.indices) {
                                                val s = (samples[i].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                                                pcmBytes[i * 2] = (s.toInt() and 0xFF).toByte()
                                                pcmBytes[i * 2 + 1] = ((s.toInt() ushr 8) and 0xFF).toByte()
                                            }
                                            voicePreviewPlayer.saveBookPreviewClipIfMissing(
                                                engine = TTSEngineType.OFFLINE_NEURAL_AI,
                                                voiceId = voiceKey,
                                                audio = PcmAudio(pcmBytes = pcmBytes, sampleRate = sampleRate, channelCount = 1),
                                            )
                                        }
                                    }
                                    speech = Speech.init(context, engineType, modelConfig, speed, pitch, language, speakerIndex) { status ->
                                        handleInitResult(newDeferred, status, "SherpaOnnx") //  通知等待者
                                        releaseEngineIfShutdownRequested()
                                        onInit(if (status == TextToSpeech.SUCCESS && !isShutdown) TtsEngineStatus.READY else TtsEngineStatus.FAILED)
                                    }
                                } else {
                                    onInit(TtsEngineStatus.NEED_MODEL)
                                    ToastUtil.showLong(stringResource(com.wxn.reader.R.string.err_no_valid_engine_model))
                                    handleInitResult(newDeferred, TextToSpeech.ERROR, "SherpaOnnx")
                                }
                            } else {
                                speech = Speech.init(context, speed, pitch, language) { status ->
                                    handleInitResult(newDeferred, status, "BaseTTS")
                                    releaseEngineIfShutdownRequested()
                                    onInit(if (status == TextToSpeech.SUCCESS && !isShutdown) TtsEngineStatus.READY else TtsEngineStatus.FAILED)
                                }
                            }
                        }
                    }
                }
            } else if (engineType == 1 &&
                oldModelConfig?.engineModel != modelConfig?.engineModel &&
                !modelConfig?.engineModel.isNullOrEmpty()
            ) { //Sherpa引擎  模型切换

                if (isPlaying()) {
                    pause()
                }

                val oldDeferred = engineInitDeferredRef.get()
                // 尝试取消旧的初始化（如果还在进行中）
                if (!oldDeferred.isCompleted) {
                    oldDeferred.completeExceptionally(
                        CancellationException("Engine switching from $oldEngineType to $engineType")
                    )
                }

                val newDeferred = CompletableDeferred<Unit>()
                engineInitDeferredRef.set(newDeferred)

                Logger.i("TtsNavigator:setEngineInfo: shutdown last SherpaEngine then start new Engine.")

                val oldSpeech = speech
                speech = null
                oldSpeech?.shutdown {
                    scope.launchIO {
                        delay(30)
                        if (isShutdown) return@launchIO

                        if (validTtsConfig(engineType, modelConfig)) {
                            speech = Speech.init(context, engineType, modelConfig, speed, pitch, language, speakerIndex) { status ->
                                handleInitResult(newDeferred, status, "SherpaOnnx") //  通知等待者
                                releaseEngineIfShutdownRequested()
                                onInit(if (status == TextToSpeech.SUCCESS && !isShutdown) TtsEngineStatus.READY else TtsEngineStatus.FAILED)
                            }
                        } else {
                            onInit(TtsEngineStatus.NEED_MODEL)
                            ToastUtil.showLong(stringResource(com.wxn.reader.R.string.err_no_valid_engine_model))
                            handleInitResult(newDeferred, TextToSpeech.ERROR, "SherpaOnnx")
                        }
                    }
                }
            } else {  //相同的引擎,不用操作,直接返回
                onInit(TtsEngineStatus.READY)
            }
        }
    }

    /***
     * 检测, 引擎,模型,语音 是否匹配
     */
    private fun validTtsConfig(engineType: Int, engineModelConfig: EngineModelConfig?): Boolean {
        engineModelConfig ?: return false
        if (engineType == 1 &&
            (engineModelConfig.engineModel.isEmpty() ||
                    engineModelConfig.modelType.isEmpty() ||
                    engineModelConfig.modelDir.isEmpty())
        ) {
            Logger.d(
                "MainReadViewModel:validTtsConfig:engineModel=${engineModelConfig.engineModel}," +
                        "modelType=${engineModelConfig.modelType}, maybe null##"
            )
            return false
        }

        val baseDatas = engineModelConfig.baseDatas
        var ret = true
        for (baseData in baseDatas) {
            if (baseData.first.isEmpty() || baseData.second.isEmpty()) {
                ret = false
                break
            }
        }
        return ret
    }

    private fun handleInitResult(
        deferred: CompletableDeferred<Unit>,
        status: Int,
        engineName: String
    ) {
        if (status == TextToSpeech.SUCCESS) {
            Logger.d("TtsNavigator::initSuccess: $engineName")
            deferred.complete(Unit)
        } else {
            Logger.e("TtsNavigator::initFailed: $engineName, status=$status")
            val errorMessage = when (status) {
                TextToSpeech.ERROR -> "TTS引擎初始化失败，请检查系统TTS设置"
                else -> "TTS初始化失败: $engineName 返回状态 $status"
            }
            deferred.completeExceptionally(
                RuntimeException(errorMessage)
            )
        }
    }

    override fun pause() {
        Logger.i("TtsNavigator::pause")
        playbackGenerationId.incrementAndGet()
        playJob?.cancel()
        playJob = null
        cloudEngine?.pause()
        speech?.stopTextToSpeech()
        startShutdownTimer()
    }

    private suspend fun pauseAndWait() {
        Logger.i("TtsNavigator::pauseAndWait")
        playJob?.cancel()
        playJob = null
        cloudEngine?.pause()
        speech?.stopAndWait()
        startShutdownTimer()
    }

    override fun resume() {
        Logger.i("TtsNavigator::resume: playSentenceIndex=$playSentenceIndex, speechSentenceIndex=$speechSentenceIndex")
        if (isCloudEngineActive()) {
            cancelShutdownTimer()
            scope.launchIO {
                cloudSwitchMutex.withLock {
                    try {
                        cloudEngine?.play()
                    } catch (t: Throwable) {
                        Logger.e("TtsNavigator: cloudEngine.resume failed: ${t.message}", t)
                        callback?.onError(t.message ?: "Cloud TTS resume failed", false, false)
                    }
                }
            }
            return
        }
        if (playSentenceIndex > speechSentenceIndex) {
            playSentenceIndex = speechSentenceIndex //同步TTS加载序列号 和 播放序列号
        }
        scope.launchIO {
            restartChannel(false, true) //强制刷新并开始播放
        }
    }

    override fun stop() {
        Logger.i("TtsNavigator::stop")
        playbackGenerationId.incrementAndGet()
        playJob?.cancel()
        playJob = null
        pendingSentencesSnapshot = null
        cloudEngine?.stop()
        speech?.stopTextToSpeech()
        startShutdownTimer()

        scope.launchIO {
            withState {
                // 清空通道
                while (sentenceChannel.tryReceive().isSuccess) { /*do nothing*/ }

                curSentences.clear()
                playSentenceIndex = 0
                speechSentenceIndex = 0
            }
        }
    }

    override fun shutdown(listener: OnShutdownListener?) {
        Logger.i("TtsNavigator:shutdown")
        isShutdown = true
        playJob?.cancel()
        engineInitJob?.cancel()
        cancelShutdownTimer()
        pendingSentencesSnapshot = null
        cloudEngine?.shutdown()
        cloudEngine = null

        // 关闭 Channel
        try {
            sentenceChannel.close()
        } catch (e: Exception) {
            Logger.w("Failed to close sentence channel: ${e.message}")
        }
        //  清理状态
        scope.launchIO {
            withState {
                curSentences.clear()
                playSentenceIndex = 0
                speechSentenceIndex = 0
                callback = null
            }
        }
        speech?.shutdown(listener)
        speech = null
        scope.launch {
            ProcessLifecycleOwner.get().lifecycle.removeObserver(this@TtsNavigator)
        }
        Logger.i("TtsNavigator:shutdown completed")
    }

    fun isPlaying(): Boolean {
        val isPlaying = if (isCloudEngineActive()) {
            cloudEngine?.isPlaying() == true
        } else {
            speech?.isSpeaking == true && playJob?.isActive == true
        }
        Logger.i("TtsNavigator::isPlaying[$isPlaying]")
        return isPlaying
    }

    private suspend fun waitForInit(timeoutMs: Long = 5000L) {
        val deferred = engineInitDeferredRef.get()
        try {
            withTimeout(timeoutMs) {
                deferred.await()
            }
        } catch (e: TimeoutCancellationException) {
            Logger.e("TTS initialization timeout after ${timeoutMs}ms")
            throw RuntimeException("TTS initialization timeout", e)
        } catch (e: CancellationException) {
            Logger.w("TTS initialization cancelled: ${e.message}")
            throw e
        }
    }
}