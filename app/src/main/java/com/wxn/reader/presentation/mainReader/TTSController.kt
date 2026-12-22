package com.wxn.reader.presentation.mainReader

import android.content.Context
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import com.wxn.base.bean.Book
import com.wxn.base.bean.Locator
import com.wxn.base.bean.TtsConfig
import com.wxn.base.bean.TtsPlaybackStatus
import com.wxn.base.util.Coroutines
import com.wxn.base.util.Logger
import com.wxn.base.util.launchIO
import com.wxn.base.util.launchMain
import com.wxn.base.util.toLocale
import com.wxn.bookread.data.model.SpeekBookStatus
import com.wxn.bookread.data.model.TextChapter
import com.wxn.bookread.data.model.TextPage
import com.wxn.bookread.provider.ChapterProvider
import com.wxn.reader.R
import com.wxn.reader.service.TtsEngineStatus
import com.wxn.reader.service.TtsError
import com.wxn.reader.service.TtsState
import com.wxn.reader.service.TtsStateHolder
import com.wxn.reader.service.toLocalizedString
import com.wxn.reader.util.LanguageInfo
import com.wxn.reader.util.TtsServiceController
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
abstract class TTSController(
    open val context: Context,
    open var ttsStateHolder: TtsStateHolder,
    open var ttsServiceController: TtsServiceController,
) {

    open var book: Book? = null

    val scope = Coroutines.scope()

    @Volatile
    protected var autoPageTurnPausedByUser: Boolean = false

    @Volatile
    protected var expectedProgrammaticChapter: Int = -1

    @Volatile
    protected var expectedProgrammaticPage: Int = -1

    @Volatile
    protected var expectedProgrammaticUntilMs: Long = 0L

    open fun resumeAutoPageTurn() {
        autoPageTurnPausedByUser = false
    }

    open fun isPaginatedModeActive(): Boolean = false

    open fun turnToNextPaginatedPage(animated: Boolean = true): Boolean = false

    //--------------------------TTS methods------------------------
    @OptIn(UnstableApi::class)
    fun resumeTtsPlaying(): Boolean {
        resumeAutoPageTurn()
        val hasInit = (ttsStateHolder.state.value.ttsEngineStatus == TtsEngineStatus.READY)
        Logger.d("TTSController::resumeTtsPlaying::hasInit=$hasInit")
        return if (hasInit) {
            ttsServiceController.resume(context)
            true
        } else {
            // 检查TTS是否可用
            if (!isTtsAvailable()) {
                showErrorToast(context.getString(R.string.tts_error_unavailable))
                return false
            }
            false
        }
    }
    
    private fun isTtsAvailable(): Boolean {
        val engineCode = ttsStateHolder.state.value.engineType
        if (engineCode != 0) return true
        return try {
            // Query installed TTS engines through PackageManager rather than constructing a
            // TextToSpeech. The TextToSpeech constructor binds to the default engine
            // asynchronously; calling shutdown() on the next line (before onInit fires) races
            // the bind and can leave an orphaned ServiceConnection that keeps the system TTS
            // engine alive with nothing left to release it. The manifest already declares a
            // <queries> entry for android.intent.action.TTS_SERVICE, so these services stay
            // visible under package-visibility filtering (API 30+).
            val intent = android.content.Intent(android.speech.tts.TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE)
            context.packageManager.queryIntentServices(intent, 0).isNotEmpty()
        } catch (e: Exception) {
            Logger.e("检查TTS可用性失败: ${e.message}")
            false
        }
    }
    @OptIn(UnstableApi::class)
    fun pauseTtsPlaying() =
        ttsServiceController.pause(context)
    @OptIn(UnstableApi::class)
    fun stopTts() {
        stopReadPageNew()
    }

    @OptIn(UnstableApi::class)
    fun startTtsService() = ttsServiceController.startService(context)

    @OptIn(UnstableApi::class)
    fun setTtsLanguage(lang: LanguageInfo) =
        ttsServiceController.setLanguage(context, lang.locale)

    @OptIn(UnstableApi::class)
    fun setTtsPitch(pitch: Float) =
        ttsServiceController.setPitch(context, pitch)

    @OptIn(UnstableApi::class)
    fun setTtsSpeed(speed: Float) =
        ttsServiceController.setSpeed(context, speed)

    fun setTtsBookInfo(book: Book) {
        ttsStateHolder.update {
            it.copy(
                bookId = book.id,
                bookTitle = book.title,
                bookCover = book.coverImage,
                bookFileType = book.fileType,
                bookLocale = book.language?.toLocale()
            )
        }
    }

    @OptIn(UnstableApi::class)
    fun setTtsTimer(timer: Float) =
        ttsServiceController.setPlayTime(context, timer)
    @OptIn(UnstableApi::class)
    fun skipToNextUtterance() {
        resumeAutoPageTurn()
        ttsServiceController.skipToNextUtterance(context)
    }
    @OptIn(UnstableApi::class)
    fun skipToPreviousUtterance() {
        resumeAutoPageTurn()
        ttsServiceController.skipToPreviousUtterance(context)
    }
    @OptIn(UnstableApi::class)
    fun seekToSentence(sentenceIndex: Int) {
        resumeAutoPageTurn()
        ttsServiceController.seekToSentence(context, sentenceIndex)
    }
    @OptIn(UnstableApi::class)
    fun seekToParagraph(paragraphIndex: Int, charOffset: Int = -1) {
        resumeAutoPageTurn()
        ttsServiceController.seekToParagraph(context, paragraphIndex, charOffset)
    }
    @OptIn(UnstableApi::class)
    fun seekToProgress(progress: Float) {
        resumeAutoPageTurn()
        ttsServiceController.seekToProgress(context, progress)
    }
    @OptIn(UnstableApi::class)
    fun setSpeakerIndex(index: Int) =
        ttsServiceController.setSpeakerIndex(context, index)

    //    ----------------------------------
    @Volatile
    open var speakingStatus: SpeekBookStatus = SpeekBookStatus()
    @OptIn(UnstableApi::class)
    open fun stopReadPageNew() {
        Logger.i("PageViewController::stopReadPageNew")
        speakingStatus = SpeekBookStatus(highlightStyle = ttsStateHolder.state.value.highlightStyle)
        syncTtsPlayStatus(TtsPlaybackStatus.IDLE)
        ttsStateHolder.stopPlaying()
        scope.launchMain {
            refreshView()
        }
        ttsServiceController.stop(context)
    }

    fun showErrorToast(msg: String) {
        scope.launchMain {
            try {
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Logger.e("显示错误提示失败: ${e.message}")
            }
        }
    }

    private var ttsStateCollector: Job? = null

    /**
     * 初始化TTS状态监听
     */
    private fun initTtsStateListener() {
        ttsStateHolder.setReaderAttached(true)
        // 取消现有的监听
        ttsStateCollector?.cancel()

        ttsStateCollector = scope.launchIO {
            ttsStateHolder.state.collect { state ->
                handleTtsStateChange(state)
            }
        }
    }


    fun reattachActiveTtsSession() {
        ttsStateHolder.setReaderAttached(true)
        val cur = ttsStateHolder.state.value
        speakingStatus = if (cur.ttsPlayerStatus != TtsPlaybackStatus.IDLE) {
            SpeekBookStatus(
                speakingStatus = cur.ttsPlayerStatus,
                readBookLocator = cur.currentLocator,
                playSentenceIndex = cur.currentSentenceIndex,
                highlightStyle = cur.highlightStyle,
            )
        } else {
            SpeekBookStatus(highlightStyle = cur.highlightStyle)
        }
        initTtsStateListener()
        refreshView()
    }

    open fun clear(ownerToken: Long? = null) {
        ttsStateHolder.setReaderAttached(false)
        if (ttsStateHolder.state.value.ttsPlayerStatus == TtsPlaybackStatus.IDLE) {
            stopTts()
        }
        ttsStateCollector?.cancel()
        ttsStateCollector = null
        Logger.i("PageViewController:clear()")
    }

    /**
     * 处理TTS状态变化
     */
    private fun handleTtsStateChange(state: TtsState) {
        Logger.i("PageViewController::handleTtsStateChange")

        //计时器计时结束
        if (state.timerExpired) {
            onTimerExpired()
            ttsStateHolder.resetTimerElapsed()
        }

        // 播放状态变化或高亮样式变化
        val statusChanged = state.ttsPlayerStatus != speakingStatus.speakingStatus
        val styleChanged = state.highlightStyle != speakingStatus.highlightStyle
        if (statusChanged || styleChanged) {
            Logger.d("TTSController::handleTtsStateChange::new ttsPlayerStatus update[${state.ttsPlayerStatus}], style=${state.highlightStyle}")
            speakingStatus = if (state.ttsPlayerStatus != TtsPlaybackStatus.IDLE) {
                speakingStatus.copy(
                    speakingStatus = state.ttsPlayerStatus,
                    highlightStyle = state.highlightStyle,
                )
            } else {
                SpeekBookStatus(highlightStyle = state.highlightStyle)
            }
            if (statusChanged) {
                syncTtsPlayStatus(state.ttsPlayerStatus)
            }
            scope.launchMain {
                refreshView()
            }
        }

        // 错误处理
        state.error?.let { error ->
            handleTtsError(error)
            ttsStateHolder.clearError() // 消费错误
        }

        // 检测章节请求：当TTS请求的章节索引大于当前索引时，提供下一章
        val nextChapterIndex = state.currentChapterIndex
        val locator = speakingStatus.readBookLocator
        if (locator != null && nextChapterIndex > locator.chapterIndex && state.isPlaying) {
            Logger.i("检测到TTS请求章节 ${nextChapterIndex}，自动提供")
            speakingStatus = speakingStatus.copy(
                readBookLocator = locator.copy(chapterIndex = nextChapterIndex)
            )
            scope.launchIO {
                provideNextChapterToTts(nextChapterIndex)
            }
        }

        // 进度更新
        if (state.ttsPlayerStatus == TtsPlaybackStatus.IDLE) {
            if (speakingStatus.readBookLocator != null) {
                speakingStatus = SpeekBookStatus(highlightStyle = state.highlightStyle)
                scope.launchMain { refreshView() }
            }
        } else state.currentLocator?.let { locator ->
            Logger.d("PageViewController::handleTtsStateChange::locator update[$locator]")
            if (locator.chapterIndex !=  durChapterIndex ||
                locator.startParagraphIndex != speakingStatus.readBookLocator?.startParagraphIndex ||
                locator.startTextOffset != speakingStatus.readBookLocator?.startTextOffset ||
                locator.endTextOffset != speakingStatus.readBookLocator?.endTextOffset ||
                state.currentSentenceIndex != speakingStatus.playSentenceIndex
            ) {

                val newSentenceIndex = state.currentSentenceIndex
                speakingStatus = speakingStatus.copy(
                    readBookLocator = locator,
                    playSentenceIndex = newSentenceIndex
                )
                scope.launchMain {
                    refreshView()
                }
                updateReadingPosition(locator)
                scope.launch {
                    updateReadingTime()
                }
            }
        }
    }


    /**
     * 处理TTS错误
     */
    private fun handleTtsError(error: TtsError) {
        val msg = error.toLocalizedString(context)
        Logger.e("TTS错误: $msg")

        when (error) {
            is TtsError.ChapterLoadFailed -> {
                onTtsErrorMessage(msg, false)
                showErrorToast(msg)
                stopReadPageNew()
            }

            is TtsError.LanguageNotSupported -> {
                onTtsErrorMessage(msg, false)
                showErrorToast(msg)
            }

            is TtsError.PlaybackFailed -> {
                onTtsErrorMessage(msg, false)
            }

            is TtsError.ServiceNotStarted -> {
                onTtsErrorMessage(msg, false)
                showErrorToast(msg)
            }

            is TtsError.EngineNotReady -> {
                onTtsErrorMessage(msg, false)
            }

            is TtsError.ApiKeyMissing -> {
                onTtsErrorMessage(msg, true)
            }

            is TtsError.NetworkError -> {
                onTtsErrorMessage(msg, false)
            }
        }
    }

    /**
     * 开始朗读页面（新版本）
     * @param onFinished  回调状态: -1: 章节没有内容;
     *                             -2: 设置播放数据失败;
     *                             -3: 播放被停止了,
     *                             -4: 引擎初始化失败
     *                             -5: 引擎需要加载模型
     *                             1: 引擎初始化成功
     */
    /**
     * Optional hook allowing subclasses (e.g. MainReadViewModel) to supply a translated
     * TextChapter when Translated or Bilingual reading mode is active.
     */
    open fun resolveTtsChapter(baseChapter: TextChapter): TextChapter = baseChapter

    /**
     * Optional hook returning the starting TextPage to use for TTS (null = start of resolved chapter).
     */
    open fun resolveTtsStartPage(resolvedChapter: TextChapter, basePage: TextPage?): TextPage? = basePage

    @OptIn(UnstableApi::class)
    suspend fun readPageNew(ttsConfig: TtsConfig, onFinished: (StartTtsFinishedStatus) -> Unit) {
        Logger.i("PageViewController::readPageNew")
        resumeAutoPageTurn()
        val baseChapter = textChapter(0) ?: run {
            Logger.e("当前章节为空")
            onFinished(StartTtsFinishedStatus.NoChapterData)
            return
        }

        val curChapter = resolveTtsChapter(baseChapter)
        val curPage = resolveTtsStartPage(curChapter, currentPage())

        // 2. 设置播放数据
        val success = ttsServiceController.setSpeakConfigsAndPlay(
            context,
            curChapter,
            curPage,
            bookTitle = book?.title ?: "",
            chapterTitle = curChapter.title,
            bookCover = book?.coverImage,
            bookUri = book?.filePath ?: "",
            chapterSize = curChapter.chaptersSize,
            ttsConfig,
            bookId = book?.id ?: 0L,
            bookFileType = book?.fileType ?: "",
        )

        if (!success) {
            Logger.e("设置播放数据失败")
            onFinished(StartTtsFinishedStatus.SetDataFail)
            return
        }

        scope.launch {
            ttsStateHolder.state
                .filter { it.ttsEngineStatus != TtsEngineStatus.IDLE &&
                            it.ttsEngineStatus != TtsEngineStatus.INITIALIZING
                }  //监听引擎初始化状态
                .first()
                .let {
                    if(it.ttsEngineStatus == TtsEngineStatus.READY) {
                        onFinished(StartTtsFinishedStatus.EngineInitSuccess)
                    } else if (it.ttsEngineStatus == TtsEngineStatus.FAILED) {
                        onFinished(StartTtsFinishedStatus.EngineInitFail)
                    } else if (it.ttsEngineStatus == TtsEngineStatus.NEED_MODEL) {
                        onFinished(StartTtsFinishedStatus.EngineFailByNeedModel)
                    }
                }
        }
        // 4. 监听播放完成
        scope.launch {
            ttsStateHolder.state
                .filter { !it.isPlaying && it.error == null }
                .first()
                .let {
                    Logger.d("TTSController::readPageNew:TTS play done.")
                    onFinished(StartTtsFinishedStatus.PlayStopFail)//播放被停止了,
                }
        }
        initTtsStateListener()
    }

    /**
     * 更新阅读位置
     */
    private fun updateReadingPosition(locator: Locator) {
        Logger.d("PageViewController::updateReadingPosition:locator=$locator")
        val chapterIndex = locator.chapterIndex

        // Find the page containing the spoken offset
        val textChapter = getCachedChapter(chapterIndex) ?: return
        var speakingPageIndex = -1
        for (page in textChapter.pages) {
            val linesInParagraph = page.textLines.filter { textLine ->
                textLine.paragraphIndex == locator.startParagraphIndex
            }

            if (linesInParagraph.isNotEmpty()) {
                for (line in linesInParagraph) {
                    if (line.paragraphIndex == locator.startParagraphIndex &&
                        locator.startTextOffset >= line.charStartOffset &&
                        locator.startTextOffset < line.charEndOffset
                    ) {
                        speakingPageIndex = page.index
                        break
                    }
                }
                if (speakingPageIndex < 0) {
                    val boundaryLine = linesInParagraph.lastOrNull { locator.startTextOffset >= it.charStartOffset }
                        ?: linesInParagraph.firstOrNull { locator.startTextOffset <= it.charEndOffset }
                    if (boundaryLine != null) {
                        speakingPageIndex = page.index
                    }
                }
            }

            if (speakingPageIndex >= 0) break
        }

        if (speakingPageIndex >= 0) {
            if (isPaginatedModeActive()) {
                if (autoPageTurnPausedByUser) return
                val curChapter = durChapterIndex
                val curPage = durChapterPos()
                if (chapterIndex == curChapter && speakingPageIndex == curPage) return

                expectedProgrammaticChapter = chapterIndex
                expectedProgrammaticPage = speakingPageIndex
                expectedProgrammaticUntilMs = System.currentTimeMillis() + 1500L

                val isNextAdjacentPage =
                    (chapterIndex == curChapter && speakingPageIndex == curPage + 1) ||
                        (chapterIndex == curChapter + 1 &&
                            speakingPageIndex == 0 &&
                            curPage >= (textChapter(0)?.lastIndex ?: 0))
                if (isNextAdjacentPage) {
                    scope.launchMain {
                        if (!turnToNextPaginatedPage(animated = true)) {
                            changeChapterAndPage(chapterIndex, speakingPageIndex, newProgress = -1.0)
                        }
                    }
                } else {
                    changeChapterAndPage(chapterIndex, speakingPageIndex, newProgress = -1.0)
                }
            } else {
                changeChapterAndPage(chapterIndex, speakingPageIndex, newProgress = -1.0)
            }
        }
    }

    fun getCachedChapter(targetChapterIndex: Int): TextChapter? {
        val nextChapter = textChapter(1)
        val currentChapter = textChapter(0)
        val prevChapter = textChapter(-1)
        val chapter = when (targetChapterIndex) {
            nextChapter?.position -> nextChapter
            currentChapter?.position -> currentChapter
            prevChapter?.position -> prevChapter
            else -> null
        }
        // A cached slot may have been paginated before a later style change (font size, etc.)
        // landed. Reject a stale hit so callers fall back to a fresh pagination instead of
        // using a chapter laid out for a different style.
        return chapter?.takeIf { it.styleVersion == ChapterProvider.styleVersion.get() }
    }

    @OptIn(UnstableApi::class)
    private suspend fun provideNextChapterToTts(requestedChapterIndex: Int) {
        Logger.i("PageViewController::provideNextChapterToTts,$requestedChapterIndex")

        // 从缓存获取或加载章节
        val chapter = getCachedChapter(requestedChapterIndex)

        if (chapter != null) {
            Logger.i("从缓存提供章节: index=${chapter.position}")
            // 通过TtsServiceController发送章节到服务
            ttsServiceController.setSpeakStartChapterAndPage(
                context, chapter,
                null,
                bookTitle = book?.title ?: "",
                chapterTitle = chapter.title,
                bookCover = book?.coverImage,
                bookUri = book?.filePath ?: "",
                chapterSize = chapter.chaptersSize,
                bookId = book?.id ?: 0L,
                bookFileType = book?.fileType ?: "",
            )
        } else {
            Logger.w("缓存中没有章节 $requestedChapterIndex，尝试加载")
            try {
                val loadedChapter =
                    loadChapter(requestedChapterIndex, upContent = false, resetPageOffset = false)
                // 等待加载完成后再次尝试提供
                if (loadedChapter != null) {
                    Logger.i("加载后提供章节: index=${loadedChapter.position}")
                    ttsServiceController.setSpeakStartChapterAndPage(
                        context, loadedChapter, null,
                        bookTitle = book?.title ?: "",
                        chapterTitle = loadedChapter.title,
                        bookCover = book?.coverImage,
                        bookUri = book?.filePath ?: "",
                        chapterSize = loadedChapter.chaptersSize,
                        bookId = book?.id ?: 0L,
                        bookFileType = book?.fileType ?: "",
                    )
                } else {
                    Logger.e("加载章节失败: $requestedChapterIndex")
                    ttsStateHolder.reportError(
                        TtsError.ChapterLoadFailed(requestedChapterIndex),
                        context
                    )
                }
            } catch (e: Exception) {
                Logger.e("加载章节异常: ${e.message}")
                ttsStateHolder.reportError(
                    TtsError.ChapterLoadFailed(requestedChapterIndex),
                    context
                )
            }
        }
    }

    abstract fun refreshView()

    abstract suspend fun loadChapter(
        requestedChapterIndex: Int,
        upContent: Boolean = true,
        resetPageOffset: Boolean,
        assignToSlot: Boolean = true
    ): TextChapter?


    /***
     * 当前章节索引
     */
    abstract var durChapterIndex: Int

    /***
     * 当前章节中正在显示的页面的索引
     */
    abstract fun durChapterPos(): Int


    abstract suspend fun updateReadingTime()

    abstract fun changeChapterAndPage(
        newChapterIndex: Int,
        newPageIndex: Int,
        newProgress: Double = 0.0
    ): Boolean

    abstract fun textChapter(chapterOnDur: Int): TextChapter?

    abstract fun currentPage(): TextPage?

    abstract fun syncTtsPlayStatus(ttsPlaybackStatus: TtsPlaybackStatus)

    abstract fun onTimerExpired()

    open fun onTtsErrorMessage(message: String?, isApiKeyMissing: Boolean) {}
}