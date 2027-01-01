package com.wxn.reader.presentation.pdfReader

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionGoTo
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDNamedDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.wxn.base.bean.Book
import com.wxn.base.bean.BookChapter
import com.wxn.base.bean.Bookmark
import com.wxn.base.bean.DownloadFileType
import com.wxn.base.bean.Locator
import com.wxn.base.bean.PlayerButtonStyle
import com.wxn.base.bean.ReaderText
import com.wxn.base.bean.TTSEngineType
import com.wxn.base.bean.TtsConfig
import com.wxn.base.bean.TtsFallbackPolicy
import com.wxn.base.bean.TtsHighlightStyle
import com.wxn.base.bean.TtsPlaybackStatus
import com.wxn.base.ext.toStringColor
import com.wxn.base.util.Coroutines
import com.wxn.base.util.Logger
import com.wxn.base.util.PathUtil
import com.wxn.base.util.ToastUtil
import com.wxn.base.util.launchIO
import com.wxn.bookparser.parser.pdf.PdfTextCleaner
import com.wxn.bookread.data.model.TextChapter
import com.wxn.bookread.data.model.TextLine
import com.wxn.bookread.data.model.TextPage
import com.wxn.bookread.data.model.preference.ReaderPreferences
import com.wxn.bookread.data.model.preference.TtsPreferences
import com.wxn.bookread.data.source.local.ReaderPreferencesUtil
import com.wxn.bookread.data.source.local.TtsPreferencesUtil
import com.wxn.reader.BuildConfig
import com.wxn.reader.R
import com.wxn.reader.data.dto.ReadingStatus
import com.wxn.reader.data.model.AppPreferences
import com.wxn.reader.data.model.ThemePreferences
import com.wxn.reader.data.source.local.AppPreferencesUtil
import com.wxn.reader.data.source.local.ThemePreferencesUtil
import com.wxn.reader.domain.model.TTSModelData
import com.wxn.reader.domain.repository.TTSModelsRepository
import com.wxn.reader.domain.repository.TranslateRepository
import com.wxn.reader.domain.use_case.bookmarks.AddBookmarkUseCase
import com.wxn.reader.domain.use_case.bookmarks.DeleteBookmarkUseCase
import com.wxn.reader.domain.use_case.bookmarks.GetBookmarksForBookUseCase
import com.wxn.reader.domain.use_case.books.DeleteBookUseCase
import com.wxn.reader.domain.use_case.books.GetBookByIdUseCase
import com.wxn.reader.domain.use_case.books.IncrementReadingTimeUseCase
import com.wxn.reader.domain.use_case.books.UpdateBookUseCase
import com.wxn.reader.domain.use_case.books.UpdatePdfProgressFieldsUseCase
import com.wxn.reader.domain.use_case.reading_activity.AddReadingActivityUseCase
import com.wxn.reader.domain.use_case.reading_activity.GetReadingActivityByDateUseCase
import com.wxn.reader.domain.use_case.reading_activity.IncrementReadingActivityTimeUseCase
import com.wxn.reader.domain.use_case.reading_progress.GetReadingProgressUseCase
import com.wxn.reader.events.VolumeEventBus
import com.wxn.reader.presentation.bookReader.util.TtsPlayerPanelStatus
import com.wxn.reader.presentation.mainReader.MainReadViewModel
import com.wxn.reader.service.TtsEngineStatus
import com.wxn.reader.service.TtsState
import com.wxn.reader.service.TtsStateHolder
import com.wxn.reader.service.toLocalizedString
import com.wxn.reader.util.FileAccessValidator
import com.wxn.reader.util.LanguageInfo
import com.wxn.reader.util.LanguageUtil
import com.wxn.reader.util.PdfBitmapConverter
import com.wxn.reader.util.TtsServiceController
import com.wxn.reader.util.translation.BookTranslationManager
import com.wxn.reader.util.translation.CachedTranslation
import com.wxn.reader.util.translation.HindiTranslationStyle
import com.wxn.reader.util.translation.TranslationDisplayMode
import com.wxn.reader.util.translation.TranslationEngine
import com.wxn.reader.util.tts.EdgeTtsClient
import com.wxn.reader.util.tts.EdgeVoiceOption
import com.wxn.reader.util.tts.GeminiModelCapacity
import com.wxn.reader.util.tts.GeminiPcmPolish
import com.wxn.reader.util.tts.GeminiTtsClient
import com.wxn.reader.util.tts.GeminiTtsCredentialStore
import com.wxn.reader.util.tts.GeminiVoiceOption
import com.wxn.reader.util.tts.TtsChunkCache
import com.wxn.reader.util.tts.TtsNavigator
import com.wxn.reader.util.tts.TtsTextPreprocessor
import com.wxn.reader.util.tts.TtsVoiceCatalog
import com.wxn.reader.util.tts.TtsVoicePreviewPlayer
import com.wxn.reader.util.tts.offline.AudiobookExporter
import com.wxn.reader.util.tts.offline.OfflineChapterDownloadState
import com.wxn.reader.util.tts.offline.OfflineChapterManifest
import com.wxn.reader.util.tts.offline.OfflineTtsDownloadManager
import com.wxn.reader.util.tts.offline.OfflineTtsRepository
import com.wxn.reader.util.tts.offline.OfflineTtsMode
import com.wxn.reader.util.tts.offline.ScopedChapterDownloadStatus
import com.wxn.reader.util.tts.offline.TtsDownloadPriorityCoordinator
import com.wxn.reader.util.tts.offline.VoicePoolIdentity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject
import kotlin.math.round

enum class PdfScrollMode { VERTICAL, HORIZONTAL }

enum class PdfPageTint(val label: String) {
    PAPER_WHITE("Paper White"),
    WARM_CREAM("Warm Cream"),
    NIGHT_DARK("Night Dark"),
    WARM_DARK("Warm Dark"),
    AMOLED_BLACK("AMOLED Black");

    val isLight: Boolean
        get() = this == PAPER_WHITE || this == WARM_CREAM

    companion object {
        fun fromPersisted(raw: String?): PdfPageTint = when (raw) {
            PAPER_WHITE.name, "NONE", "STANDARD" -> PAPER_WHITE
            WARM_CREAM.name, "SEPIA" -> WARM_CREAM
            NIGHT_DARK.name, "DARK" -> NIGHT_DARK
            WARM_DARK.name, "DARK_SEPIA" -> WARM_DARK
            AMOLED_BLACK.name -> AMOLED_BLACK
            else -> PAPER_WHITE
        }
    }
}

data class PdfChapterSection(
    val index: Int,
    val title: String,
    val startPage: Int, // 0-based inclusive
    val endPage: Int,   // 0-based inclusive
)

@Serializable
data class CachedPdfChapterContent(
    val chapterIndex: Int,
    val paragraphs: List<String>,
    val paragraphPages: List<Int>,
    val skippedNoiseCount: Int = 0,
)

@HiltViewModel
class PdfReaderViewModel @Inject constructor(
    private val appPrefsUtil: AppPreferencesUtil,
    private val themePreferencesUtil: ThemePreferencesUtil,
    private val getBookByIdUseCase: GetBookByIdUseCase,
    private val pdfBitmapConverter: PdfBitmapConverter,
    private val updateBookUseCase: UpdateBookUseCase,
    private val updatePdfProgressFieldsUseCase: UpdatePdfProgressFieldsUseCase,
    private val getReadingProgressUseCase: GetReadingProgressUseCase,
    private val addOrUpdateReadingActivityUseCase: AddReadingActivityUseCase,
    private val getReadingActivityByDateUseCase: GetReadingActivityByDateUseCase,
    private val incrementReadingTimeUseCase: IncrementReadingTimeUseCase,
    private val incrementReadingActivityTimeUseCase: IncrementReadingActivityTimeUseCase,
    private val deleteBookUseCase: DeleteBookUseCase,
    private val getBookmarksForBookUseCase: GetBookmarksForBookUseCase,
    private val addBookmarkUseCase: AddBookmarkUseCase,
    private val deleteBookmarkUseCase: DeleteBookmarkUseCase,
    private val readerPrefsUtil: ReaderPreferencesUtil,
    val ttsPreferencesUtil: TtsPreferencesUtil,
    private val ttsModelsRepository: TTSModelsRepository,
    private val geminiTtsCredentialStore: GeminiTtsCredentialStore,
    private val offlineTtsDownloadManager: OfflineTtsDownloadManager,
    private val offlineTtsRepository: OfflineTtsRepository,
    private val ttsVoicePreviewPlayer: TtsVoicePreviewPlayer,
    private val ttsStateHolder: TtsStateHolder,
    private val ttsServiceController: TtsServiceController,
    private val translateRepository: TranslateRepository,
    val savedStateHandle: SavedStateHandle,
    val context: Application,
) : AndroidViewModel(context) {

    private val pdfPrefs = context.applicationContext.getSharedPreferences("pdf_reader_prefs", Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _book = MutableStateFlow<Book?>(null)
    val book = _book.asStateFlow()

    private val _pdfPages = MutableStateFlow<List<Bitmap?>>(emptyList())
    val pdfPages = _pdfPages.asStateFlow()

    private val _previewPages = MutableStateFlow<List<Bitmap?>>(emptyList())
    val previewPages = _previewPages.asStateFlow()

    private val sharpRenderedPages = mutableSetOf<Int>()

    private val _isLoading = MutableStateFlow(true)
    val isLoading = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage = _errorMessage.asStateFlow()

    private val _isDeleting = MutableStateFlow(false)
    val isDeleting: StateFlow<Boolean> = _isDeleting.asStateFlow()

    private val _backgroundColor = MutableStateFlow(Color.White)
    val backgroundColor = _backgroundColor.asStateFlow()

    private val _pageCount = MutableStateFlow(0)
    val pageCount = _pageCount.asStateFlow()

    private val _pageOffset = MutableStateFlow(0)
    var pageOffset = _pageOffset.asStateFlow()

    private val _initialPage = MutableStateFlow(0)
    val initialPage = _initialPage.asStateFlow()

    private val _currentPage = MutableStateFlow(0)
    val currentPage: StateFlow<Int> = _currentPage.asStateFlow()

    private val _pdfId = MutableStateFlow<Long>(-1)

    private var contentUri: Uri? = null
    private val pageRenderJobs = mutableMapOf<Int, kotlinx.coroutines.Job>()
    private val _failedPages = MutableStateFlow<Set<Int>>(emptySet())
    val failedPages = _failedPages.asStateFlow()

    private var readingStartTime: Long = 0
    private var lastSaveTime: Long = 0

    private val _appPreferences = MutableStateFlow<AppPreferences?>(null)
    val appPreferences: StateFlow<AppPreferences?> = _appPreferences.asStateFlow()

    private val _themePreferences = MutableStateFlow<ThemePreferences?>(null)
    val themePreferences: StateFlow<ThemePreferences?> = _themePreferences.asStateFlow()

    private val _readerPreferences =
        MutableStateFlow<ReaderPreferences>(ReaderPreferencesUtil.defaultPreferences)
    val readerPreferences: StateFlow<ReaderPreferences> = _readerPreferences.asStateFlow()

    // Unified PDF Reader modes & TOC state (never implicitly darkened by system dark mode)
    private val _scrollMode = MutableStateFlow(
        runCatching {
            PdfScrollMode.valueOf(pdfPrefs.getString("scroll_mode", PdfScrollMode.VERTICAL.name) ?: PdfScrollMode.VERTICAL.name)
        }.getOrDefault(PdfScrollMode.VERTICAL)
    )
    val scrollMode: StateFlow<PdfScrollMode> = _scrollMode.asStateFlow()

    private val _pageTint = MutableStateFlow(
        PdfPageTint.fromPersisted(pdfPrefs.getString("page_tint", PdfPageTint.PAPER_WHITE.name))
    )
    val pageTint: StateFlow<PdfPageTint> = _pageTint.asStateFlow()

    private val _isReadingTextMode = MutableStateFlow(false)
    val isReadingTextMode: StateFlow<Boolean> = _isReadingTextMode.asStateFlow()

    private val _readingTextFontSizeSp = MutableStateFlow(
        pdfPrefs.getFloat("font_size_sp", 18f).coerceIn(14f, 28f)
    )
    val readingTextFontSizeSp: StateFlow<Float> = _readingTextFontSizeSp.asStateFlow()

    private val _readingTextLineHeightMult = MutableStateFlow(
        pdfPrefs.getFloat("line_height_mult", 1.6f).coerceIn(1.2f, 2.1f)
    )
    val readingTextLineHeightMult: StateFlow<Float> = _readingTextLineHeightMult.asStateFlow()

    private val _readingHeadingScale = MutableStateFlow(
        pdfPrefs.getFloat("heading_scale", 1.25f).coerceIn(1.0f, 2.0f)
    )
    val readingHeadingScale: StateFlow<Float> = _readingHeadingScale.asStateFlow()

    private val initElapsedMs = SystemClock.elapsedRealtime()
    val openedAtElapsedMs: Long get() = initElapsedMs

    @Volatile
    private var hasResolvedInitialPage: Boolean = false

    @Volatile
    var wasInitialPageWarmHit: Boolean = false

    @Volatile
    private var initialPagesStarted: Boolean = false

    private val ttsUiPrefs by lazy {
        context.applicationContext.getSharedPreferences("tts_player_ui_prefs", Context.MODE_PRIVATE)
    }

    private val _autoMinimizeFixedPages = MutableStateFlow(
        ttsUiPrefs.getBoolean("auto_minimize_fixed", true),
    )
    val autoMinimizeFixedPages: StateFlow<Boolean> = _autoMinimizeFixedPages.asStateFlow()

    private val _isTtsPlayerMinimized = MutableStateFlow(false)
    val isTtsPlayerMinimized: StateFlow<Boolean> = _isTtsPlayerMinimized.asStateFlow()

    fun setTtsPlayerMinimized(minimized: Boolean) {
        _isTtsPlayerMinimized.value = minimized
        val bookId = _book.value?.id ?: _pdfId.value
        if (bookId > 0L) {
            ttsUiPrefs.edit().putBoolean("book_minimized_$bookId", minimized).apply()
        }
    }

    fun setAutoMinimizeFixedPages(enabled: Boolean) {
        _autoMinimizeFixedPages.value = enabled
        ttsUiPrefs.edit().putBoolean("auto_minimize_fixed", enabled).apply()
        if (enabled && ttsSessionActiveForPdf && (_scrollMode.value == PdfScrollMode.HORIZONTAL || !_isReadingTextMode.value)) {
            _isTtsPlayerMinimized.value = true
        }
    }

    private fun syncMinimizeDefaultForPdf() {
        val bookId = _book.value?.id ?: _pdfId.value
        val isFixed = !_isReadingTextMode.value || _scrollMode.value == PdfScrollMode.HORIZONTAL
        val defaultMin = isFixed && _autoMinimizeFixedPages.value
        _isTtsPlayerMinimized.value = if (bookId > 0L && ttsUiPrefs.contains("book_minimized_$bookId")) {
            ttsUiPrefs.getBoolean("book_minimized_$bookId", defaultMin)
        } else {
            defaultMin
        }
    }

    private val _bookmarks = MutableStateFlow<List<Bookmark>>(emptyList())
    val bookmarks: StateFlow<List<Bookmark>> = _bookmarks.asStateFlow()

    val isBookmarked: StateFlow<Boolean> = combine(_bookmarks, _currentPage) { list, page ->
        val pageId = "pdf_page_$page"
        list.any { bm ->
            bm.locatorInfo?.let { loc -> loc.id == pageId || loc.startParagraphIndex == page } == true
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _pdfChapters = MutableStateFlow<List<PdfChapterSection>>(emptyList())
    val pdfChapters: StateFlow<List<PdfChapterSection>> = _pdfChapters.asStateFlow()

    private val _drawerBookChapters = MutableStateFlow<List<BookChapter>>(emptyList())
    val drawerBookChapters: StateFlow<List<BookChapter>> = _drawerBookChapters.asStateFlow()

    private val _activeChapterIndex = MutableStateFlow(0)
    val activeChapterIndex: StateFlow<Int> = _activeChapterIndex.asStateFlow()

    private val _isExtractingChapter = MutableStateFlow(false)
    val isExtractingChapter: StateFlow<Boolean> = _isExtractingChapter.asStateFlow()

    private val _chapterExtractError = MutableStateFlow<String?>(null)
    val chapterExtractError: StateFlow<String?> = _chapterExtractError.asStateFlow()

    private val _activeChapterContent = MutableStateFlow<CachedPdfChapterContent?>(null)
    val activeChapterContent: StateFlow<CachedPdfChapterContent?> = _activeChapterContent.asStateFlow()

    private var repeatedHeadersCache: Set<String> = emptySet()

    // Translation state (chapter-scoped permanent disk cache)
    private val _showTranslateSheet = MutableStateFlow(false)
    val showTranslateSheet: StateFlow<Boolean> = _showTranslateSheet.asStateFlow()

    private val _targetLang = MutableStateFlow(BookTranslationManager.getSavedTargetLang(context))
    val targetLang: StateFlow<String> = _targetLang.asStateFlow()

    private val _engine = MutableStateFlow(
        BookTranslationManager.getSavedEngine(context, translateRepository.getGeminiApiKeys().isNotEmpty())
    )
    val engine: StateFlow<TranslationEngine> = _engine.asStateFlow()

    private val _displayMode = MutableStateFlow(TranslationDisplayMode.ORIGINAL)
    val displayMode: StateFlow<TranslationDisplayMode> = _displayMode.asStateFlow()

    private val _hindiStyle = MutableStateFlow(BookTranslationManager.getHindiTranslationStyle(context))
    val hindiStyle: StateFlow<HindiTranslationStyle> = _hindiStyle.asStateFlow()

    private val _skipFootnotesInAudio = MutableStateFlow(BookTranslationManager.isSkipFootnotesInAudio(context))
    val skipFootnotesInAudio: StateFlow<Boolean> = _skipFootnotesInAudio.asStateFlow()

    private val _cachedTranslation = MutableStateFlow<CachedTranslation?>(null)
    val cachedTranslation: StateFlow<CachedTranslation?> = _cachedTranslation.asStateFlow()

    private val _isTranslating = MutableStateFlow(false)
    val isTranslating: StateFlow<Boolean> = _isTranslating.asStateFlow()

    private val _translateStatus = MutableStateFlow<String?>(null)
    val translateStatus: StateFlow<String?> = _translateStatus.asStateFlow()

    private val _translateError = MutableStateFlow<String?>(null)
    val translateError: StateFlow<String?> = _translateError.asStateFlow()

    val hasGeminiKeysForTranslation: Boolean
        get() = translateRepository.getGeminiApiKeys().isNotEmpty() || geminiTtsCredentialStore.getApiKeys().isNotEmpty()

    // Real TtsPlayer state
    private val _ttsPrefs = MutableStateFlow<TtsPreferences?>(null)
    val ttsPrefs: StateFlow<TtsPreferences?> = _ttsPrefs.asStateFlow()

    private val _ttsPanelStatus = MutableStateFlow(TtsPlayerPanelStatus.PanelClose)
    val ttsPanelStatus: StateFlow<TtsPlayerPanelStatus> = _ttsPanelStatus.asStateFlow()

    private val _ttsPlayStatus = MutableStateFlow(TtsPlaybackStatus.IDLE)
    val ttsPlayStatus: StateFlow<TtsPlaybackStatus> = _ttsPlayStatus.asStateFlow()

    private val _ttsSpeed = MutableStateFlow(1.0f)
    val ttsSpeed: StateFlow<Float> = _ttsSpeed.asStateFlow()

    private val _ttsPitch = MutableStateFlow(1.0f)
    val ttsPitch: StateFlow<Float> = _ttsPitch.asStateFlow()

    private val _ttsPlayTimes = MutableStateFlow(0.0f)
    val ttsPlayTimes: StateFlow<Float> = _ttsPlayTimes.asStateFlow()

    private val _ttsLanguage = MutableStateFlow(LanguageUtil.languageMaps[1])
    val ttsLanguage: StateFlow<LanguageInfo?> = _ttsLanguage.asStateFlow()

    private val _localTtsModels = MutableStateFlow<List<TTSModelData>>(emptyList())
    val localTtsModels: StateFlow<List<TTSModelData>> = _localTtsModels.asStateFlow()

    private val _ttsErrorBanner = MutableStateFlow<MainReadViewModel.TtsErrorBanner?>(null)
    val ttsErrorBanner: StateFlow<MainReadViewModel.TtsErrorBanner?> = _ttsErrorBanner.asStateFlow()

    private val _batchDownloadState = MutableStateFlow(MainReadViewModel.BatchChapterDownloadState())
    val batchDownloadState: StateFlow<MainReadViewModel.BatchChapterDownloadState> = _batchDownloadState.asStateFlow()
    private var batchDownloadJob: Job? = null
    private var seekDebounceJob: Job? = null
    private var voiceSwitchDebounceJob: Job? = null
    private var ttsSessionActiveForPdf = false

    val geminiApiKey: StateFlow<String> = geminiTtsCredentialStore.apiKeyFlow
    val geminiModelCapacity: StateFlow<Map<String, GeminiModelCapacity>> = geminiTtsCredentialStore.modelCapacityFlow
    val regionalGeminiVoices: StateFlow<List<GeminiVoiceOption>> = TtsVoiceCatalog.regionalGeminiVoicesFlow
    val playingPreviewVoiceId: StateFlow<String?> = ttsVoicePreviewPlayer.playingVoiceId
    val loadingPreviewVoiceId: StateFlow<String?> = ttsVoicePreviewPlayer.loadingVoiceId
    val previewError: StateFlow<String?> = ttsVoicePreviewPlayer.previewError
    val availablePreviewKeys: StateFlow<Set<String>> = ttsVoicePreviewPlayer.availablePreviewKeys
    val ttsState: StateFlow<TtsState> = ttsStateHolder.state

    init {
        val pdfId = savedStateHandle.get<String>("bookId")?.toLongOrNull()
        val pdfUri = savedStateHandle.get<String>("bookUri")

        viewModelScope.launch {
            readerPrefsUtil.readerPrefsFlow.stateIn(viewModelScope).collect { pref ->
                _readerPreferences.value = pref
                VolumeEventBus.volumeKeyPageTurning = pref.volumeKeyPageTurning
            }
        }

        viewModelScope.launch {
            appPrefsUtil.appPrefsFlow.stateIn(viewModelScope).collect { pref ->
                _appPreferences.value = pref
                Logger.d("PdfReaderViewModel::init appPreferences[$pref]")
            }
        }

        viewModelScope.launch {
            themePreferencesUtil.themePrefsFlow.collect { pref ->
                _themePreferences.value = pref
            }
        }

        viewModelScope.launch {
            ttsPreferencesUtil.ttsPreferencesFlow.stateIn(viewModelScope).collect { pref ->
                _ttsPrefs.value = pref
                _ttsSpeed.value = pref.speed
                _ttsPitch.value = pref.pitch
                _ttsLanguage.value = LanguageInfo.fromCode(pref.localeCode)
                if (pref.ttsEngineType == TTSEngineType.OFFLINE_NEURAL_AI && _localTtsModels.value.isEmpty()) {
                    loadLocalTtsModels()
                }
            }
        }

        viewModelScope.launch {
            ttsStateHolder.state.collect { state ->
                if (!ttsSessionActiveForPdf) return@collect
                _ttsPlayStatus.value = state.ttsPlayerStatus
                if (state.timerExpired) {
                    _ttsPlayTimes.value = 0.0f
                    ttsStateHolder.resetTimerElapsed()
                }
                state.error?.let { err ->
                    val msg = err.toLocalizedString(context)
                    _ttsErrorBanner.value = MainReadViewModel.TtsErrorBanner(
                        message = msg,
                        isApiKeyMissing = err is com.wxn.reader.service.TtsError.ApiKeyMissing,
                    )
                    ttsStateHolder.clearError()
                }
                // Keep active page synced to the spoken paragraph's PDF page
                val spokenPara = state.currentLocator?.startParagraphIndex
                val content = _activeChapterContent.value
                if (spokenPara != null && content != null && state.currentChapterIndex == _activeChapterIndex.value) {
                    val pageIdx = content.paragraphPages.getOrNull(spokenPara)
                    if (pageIdx != null && pageIdx in 0 until _pageCount.value && pageIdx != _currentPage.value) {
                        _currentPage.value = pageIdx
                    }
                }
            }
        }

        viewModelScope.launch {
            _isLoading.value = true
            if (pdfId != null && pdfUri != null) {
                com.wxn.reader.presentation.bookReader.BookOpenPreWarmer.isReaderActive = true
                com.wxn.reader.data.source.local.PerfColorTelemetry.markReaderInit(pdfId)
                _pdfId.value = pdfId
                _displayMode.value = BookTranslationManager.getSavedBookDisplayMode(context, pdfId)
                contentUri = Uri.parse(pdfUri)
                _book.value = getBookByIdUseCase(pdfId)

                val src = _book.value?.source.orEmpty()
                val fileResult = FileAccessValidator.check(context, pdfUri, src)
                if (fileResult != FileAccessValidator.Result.ACCESSIBLE) {
                    _errorMessage.value = when (fileResult) {
                        FileAccessValidator.Result.FILE_NOT_FOUND ->
                            context.getString(R.string.file_deleted_externally_simple)
                        else -> context.getString(R.string.file_not_accessible)
                    }
                    _isLoading.value = false
                    return@launch
                }

                initializePdfInfo()

                launch {
                    getBookmarksForBookUseCase(pdfId).collect { marks ->
                        _bookmarks.value = marks
                    }
                }

                if (pdfId >= 0) {
                    _appPreferences.value?.let { pref ->
                        if (pref.lastBookId != pdfId) {
                            viewModelScope.launch {
                                appPrefsUtil.updateAppPreferences(pref.copy(lastBookId = pdfId))
                            }
                        }
                    }
                }

                startReadingSession()
            } else {
                _errorMessage.value = context.getString(R.string.pdf_invalid_id_or_uri)
                _isLoading.value = false
            }
        }

        viewModelScope.launch {
            VolumeEventBus.volumeUpEvents.collect {
                onVolumeUp()
            }
        }

        viewModelScope.launch {
            VolumeEventBus.volumeDownEvents.collect {
                onVolumeDown()
            }
        }
    }

    private fun onVolumeUp() {
        if (!_readerPreferences.value.volumeKeyPageTurning) return
        if (ttsStateHolder.state.value.ttsPlayerStatus.isPlaying ||
            com.wxn.reader.util.translation.TranslatedAudioPlayer.isPlaying()
        ) return
        _pageOffset.value = -1
    }

    private fun onVolumeDown() {
        if (!_readerPreferences.value.volumeKeyPageTurning) return
        if (ttsStateHolder.state.value.ttsPlayerStatus.isPlaying ||
            com.wxn.reader.util.translation.TranslatedAudioPlayer.isPlaying()
        ) return
        _pageOffset.value = 1
    }

    fun resetPageOffset() {
        _pageOffset.value = 0
    }

    private suspend fun initializePdfInfo() {
        try {
            val uri = contentUri ?: throw IOException("PDF URI not set")
            val total = pdfBitmapConverter.getPageCount(uri)
            _pageCount.value = total
            _pdfPages.value = List(total) { null }
            sharpRenderedPages.clear()

            val savedProgress = getReadingProgressUseCase(_pdfId.value)
            val savedPage = (savedProgress.toIntOrNull() ?: 0).coerceIn(0, (total - 1).coerceAtLeast(0))
            _initialPage.value = savedPage
            _currentPage.value = savedPage
            hasResolvedInitialPage = true

            val cachedBitmap = PdfInitialPageCache.get(_pdfId.value, savedPage)
            val previewSlots = MutableList<Bitmap?>(total) { null }
            val sharpSlots = MutableList<Bitmap?>(total) { null }
            if (cachedBitmap != null) {
                previewSlots[savedPage] = cachedBitmap
                wasInitialPageWarmHit = true
            } else {
                wasInitialPageWarmHit = false
            }
            _previewPages.value = previewSlots
            _pdfPages.value = sharpSlots

            val activeBook = _book.value
            com.wxn.reader.data.source.local.PerfColorTelemetry.markBookLoaded(
                bookId = _pdfId.value,
                title = activeBook?.title.orEmpty(),
                fileType = "PDF",
                warmHit = wasInitialPageWarmHit,
                loadMs = SystemClock.elapsedRealtime() - initElapsedMs,
                chapterIndex = savedPage + 1,
                chapterName = "p${savedPage + 1}",
                chaptersCount = total,
            )

            _isLoading.value = false
            loadInitialPages()
            if (BuildConfig.DEBUG) {
                android.util.Log.d(
                    "StartupPerf",
                    "PDF metadata ready in ${SystemClock.elapsedRealtime() - initElapsedMs}ms (pages=$total, warm=$wasInitialPageWarmHit)",
                )
            }

            // Read ONLY lightweight TOC outline (zero upfront full-book text extraction)
            loadLightweightToc(total)
        } catch (e: Exception) {
            _errorMessage.value = context.getString(R.string.pdf_failed_to_load, e.message)
            _isLoading.value = false
        }
    }

    private fun loadLightweightToc(totalPages: Int) {
        if (totalPages <= 0) return
        val filePath = _book.value?.filePath ?: contentUri?.toString().orEmpty()
        if (filePath.isBlank() && contentUri == null) return

        viewModelScope.launchIO {
            val sections = runCatching {
                extractLightweightTocSections(filePath, totalPages)
            }.getOrElse { err ->
                Logger.w("PdfReaderViewModel::loadLightweightToc failed: ${err.message}")
                buildFallbackPageSections(totalPages)
            }
            _pdfChapters.value = sections
            val bid = _book.value?.id ?: _pdfId.value
            _drawerBookChapters.value = sections.map { sec ->
                BookChapter(
                    chapterIndex = sec.index,
                    bookId = bid,
                    chapterName = sec.title,
                    chapterUrl = "${sec.startPage}:${sec.endPage}",
                )
            }
            updateActiveChapterFromPage(_currentPage.value)
        }
    }

    private fun extractLightweightTocSections(filePath: String, totalPages: Int): List<PdfChapterSection> {
        PDFBoxResourceLoader.init(context.applicationContext)
        val inputStream = openPdfInputStream(filePath)
            ?: contentUri?.let { runCatching { context.contentResolver.openInputStream(it) }.getOrNull() }
            ?: return buildFallbackPageSections(totalPages)
        return inputStream.use { stream ->
            PDDocument.load(stream, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                val outline = doc.documentCatalog?.documentOutline
                    ?: return@use buildFallbackPageSections(totalPages)
                val firstChild = outline.firstChild
                    ?: return@use buildFallbackPageSections(totalPages)

                val pageObjectMap = HashMap<COSBase, Int>(totalPages)
                var idx = 0
                for (page in doc.pages) {
                    pageObjectMap[page.cosObject] = idx++
                }

                val rawEntries = mutableListOf<Triple<String, Int, Int>>()
                collectOutlineItems(doc, firstChild, pageObjectMap, totalPages, depth = 0, out = rawEntries)

                val cleaned = rawEntries
                    .filter { it.second in 0 until totalPages && it.first.isNotBlank() }
                    .sortedWith(compareBy<Triple<String, Int, Int>> { it.second }.thenBy { it.third })
                    .distinctBy { it.first.lowercase() to it.second }

                // Fall back to 10-page sections ONLY when the PDF genuinely has no embedded outline
                if (cleaned.isEmpty()) {
                    return@use buildFallbackPageSections(totalPages)
                }

                val sections = mutableListOf<PdfChapterSection>()
                if (cleaned.first().second > 0) {
                    sections.add(
                        PdfChapterSection(
                            index = 0,
                            title = "Opening (Pages 1–${cleaned.first().second})",
                            startPage = 0,
                            endPage = cleaned.first().second - 1,
                        )
                    )
                }
                cleaned.forEachIndexed { i, (title, startPage, _) ->
                    val nextDifferentStart = cleaned
                        .drop(i + 1)
                        .firstOrNull { it.second > startPage }
                        ?.second
                        ?: totalPages
                    val endPage = (nextDifferentStart - 1).coerceAtLeast(startPage).coerceAtMost(totalPages - 1)
                    sections.add(
                        PdfChapterSection(
                            index = sections.size,
                            title = title,
                            startPage = startPage,
                            endPage = endPage,
                        )
                    )
                }
                sections
            }
        }
    }

    private fun collectOutlineItems(
        doc: PDDocument,
        startItem: PDOutlineItem?,
        pageObjectMap: Map<COSBase, Int>,
        totalPages: Int,
        depth: Int,
        out: MutableList<Triple<String, Int, Int>>,
    ) {
        if (depth > 5 || out.size >= 600) return
        var item = startItem
        while (item != null && out.size < 600) {
            val title = item.title?.replace(Regex("""\s+"""), " ")?.trim().orEmpty()
            val pageIdx = resolveOutlinePageIndex(doc, item, pageObjectMap, totalPages)
            if (title.isNotEmpty() && pageIdx in 0 until totalPages) {
                out.add(Triple(title, pageIdx, out.size))
            }
            if (item.hasChildren()) {
                collectOutlineItems(doc, item.firstChild, pageObjectMap, totalPages, depth + 1, out)
            }
            item = item.nextSibling
        }
    }

    private fun resolveOutlinePageIndex(
        doc: PDDocument,
        item: PDOutlineItem,
        pageObjectMap: Map<COSBase, Int>,
        totalPages: Int,
    ): Int {
        runCatching {
            item.findDestinationPage(doc)?.let { page ->
                pageObjectMap[page.cosObject]?.let { return it }
                val idx = doc.pages.indexOf(page)
                if (idx in 0 until totalPages) return idx
            }
        }

        val dest = runCatching {
            item.destination ?: (item.action as? PDActionGoTo)?.destination
        }.getOrNull() ?: return -1

        val pageDest: PDPageDestination? = when (dest) {
            is PDPageDestination -> dest
            is PDNamedDestination -> runCatching {
                doc.documentCatalog?.findNamedDestinationPage(dest)
            }.getOrNull()
            else -> null
        }

        if (pageDest != null) {
            runCatching {
                pageDest.page?.let { page ->
                    pageObjectMap[page.cosObject]?.let { return it }
                    val idx = doc.pages.indexOf(page)
                    if (idx in 0 until totalPages) return idx
                }
            }
            runCatching {
                val retrieved = pageDest.retrievePageNumber()
                if (retrieved in 0 until totalPages) return retrieved
            }
            runCatching {
                val num = pageDest.pageNumber
                if (num in 0 until totalPages) return num
            }
        }
        return -1
    }

    private fun buildFallbackPageSections(totalPages: Int): List<PdfChapterSection> {
        if (totalPages <= 0) return emptyList()
        val sectionSize = 2
        val sections = mutableListOf<PdfChapterSection>()
        var start = 0
        var idx = 0
        while (start < totalPages) {
            val end = (start + sectionSize - 1).coerceAtMost(totalPages - 1)
            val label = if (start == end) {
                "Section ${idx + 1} (Page ${start + 1})"
            } else {
                "Section ${idx + 1} (Pages ${start + 1}–${end + 1})"
            }
            sections.add(
                PdfChapterSection(
                    index = idx,
                    title = label,
                    startPage = start,
                    endPage = end,
                )
            )
            start = end + 1
            idx++
        }
        return sections
    }

    private fun openPdfInputStream(filePath: String): InputStream? {
        return if (filePath.startsWith("content://") || filePath.startsWith("file://")) {
            context.contentResolver.openInputStream(Uri.parse(filePath))
        } else {
            File(filePath).takeIf { it.exists() }?.inputStream()
        }
    }

    private fun chapterCacheFile(bookId: Long, chapterIndex: Int): File {
        val dir = File(context.applicationContext.filesDir, "pdf_chapters/$bookId")
        return File(dir, "chapter_${chapterIndex}.json")
    }

    private fun loadCachedChapterFromDisk(bookId: Long, chapterIndex: Int): CachedPdfChapterContent? {
        if (bookId <= 0L) return null
        return runCatching {
            val file = chapterCacheFile(bookId, chapterIndex)
            if (!file.exists() || file.length() == 0L) return null
            val decoded = json.decodeFromString(CachedPdfChapterContent.serializer(), file.readText())
            decoded.copy(
                paragraphs = decoded.paragraphs.map { PdfTextCleaner.rejoinInlineSplitWords(it) }
            )
        }.getOrNull()
    }

    private fun saveCachedChapterToDisk(bookId: Long, content: CachedPdfChapterContent) {
        if (bookId <= 0L) return
        runCatching {
            val file = chapterCacheFile(bookId, content.chapterIndex)
            file.parentFile?.mkdirs()
            file.writeText(json.encodeToString(CachedPdfChapterContent.serializer(), content))
        }.onFailure {
            Logger.w("PdfReaderViewModel::saveCachedChapterToDisk failed: ${it.message}")
        }
    }

    fun setScrollMode(mode: PdfScrollMode) {
        _scrollMode.value = mode
        pdfPrefs.edit().putString("scroll_mode", mode.name).apply()
    }

    fun setPageTint(tint: PdfPageTint) {
        _pageTint.value = tint
        pdfPrefs.edit().putString("page_tint", tint.name).apply()
    }

    fun setReadingTextFontSizeSp(size: Float) {
        val clamped = size.coerceIn(14f, 28f)
        _readingTextFontSizeSp.value = clamped
        pdfPrefs.edit().putFloat("font_size_sp", clamped).apply()
    }

    fun setReadingTextLineHeightMult(mult: Float) {
        val clamped = mult.coerceIn(1.2f, 2.1f)
        _readingTextLineHeightMult.value = clamped
        pdfPrefs.edit().putFloat("line_height_mult", clamped).apply()
    }

    fun setReadingHeadingScale(scale: Float) {
        val clamped = scale.coerceIn(1.0f, 2.0f)
        _readingHeadingScale.value = clamped
        pdfPrefs.edit().putFloat("heading_scale", clamped).apply()
    }

    fun updateKeepScreenOn(enabled: Boolean) {
        _readerPreferences.value = _readerPreferences.value.copy(keepScreenOn = enabled)
        viewModelScope.launch {
            readerPrefsUtil.updateKeepScreenOn(enabled)
        }
    }

    fun updateVolumeKeyPageTurning(enabled: Boolean) {
        VolumeEventBus.volumeKeyPageTurning = enabled
        _readerPreferences.value = _readerPreferences.value.copy(volumeKeyPageTurning = enabled)
        viewModelScope.launch {
            readerPrefsUtil.updateVolumeKeyPageTurning(enabled)
        }
    }

    fun syncActiveChapterToCurrentPage() {
        updateActiveChapterFromPage(_currentPage.value)
    }

    fun toggleBookmark() {
        val bookId = _book.value?.id ?: _pdfId.value
        if (bookId <= 0L) return
        val page = _currentPage.value
        val pageId = "pdf_page_$page"
        val existing = _bookmarks.value.filter { bm ->
            bm.locatorInfo?.let { loc -> loc.id == pageId || loc.startParagraphIndex == page } == true
        }
        viewModelScope.launch {
            if (existing.isNotEmpty()) {
                existing.forEach { deleteBookmarkUseCase(it) }
            } else {
                val total = _pageCount.value.coerceAtLeast(1)
                val chIdx = findChapterIndexForPage(page)
                val locator = Locator(
                    id = pageId,
                    chapterIndex = chIdx,
                    startParagraphIndex = page,
                    text = "Page ${page + 1} · ${currentChapterTitle()}",
                    progression = (page + 1).toDouble() / total.toDouble(),
                )
                val bookmark = Bookmark(
                    bookId = bookId,
                    chapterIndex = chIdx,
                    locator = locator.toJsonString(),
                    dateAndTime = System.currentTimeMillis(),
                    color = Color(0xFF1E88E5).toStringColor(),
                )
                addBookmarkUseCase(bookmark)
            }
        }
    }

    fun enterReadingTextMode() {
        _isReadingTextMode.value = true
        val chIdx = findChapterIndexForPage(_currentPage.value)
        _activeChapterIndex.value = chIdx
        viewModelScope.launch {
            ensureChapterExtracted(chIdx)
            refreshCachedTranslationForChapter(chIdx)
        }
    }

    fun exitReadingTextMode() {
        _isReadingTextMode.value = false
    }

    fun selectChapter(chapter: BookChapter) {
        val section = _pdfChapters.value.getOrNull(chapter.chapterIndex) ?: return
        _activeChapterIndex.value = section.index
        _currentPage.value = section.startPage
        onCurrentPageChanged(section.startPage)
        if (_isReadingTextMode.value) {
            viewModelScope.launch {
                ensureChapterExtracted(section.index)
                refreshCachedTranslationForChapter(section.index)
            }
        }
    }

    fun jumpToPage(page0Based: Int) {
        val total = _pageCount.value
        if (total <= 0) return
        val clamped = page0Based.coerceIn(0, total - 1)
        _currentPage.value = clamped
        onCurrentPageChanged(clamped)
        val chIdx = findChapterIndexForPage(clamped)
        if (chIdx != _activeChapterIndex.value) {
            _activeChapterIndex.value = chIdx
            if (_isReadingTextMode.value) {
                viewModelScope.launch {
                    ensureChapterExtracted(chIdx)
                    refreshCachedTranslationForChapter(chIdx)
                }
            }
        }
    }

    fun updateCurrentPageFromOriginalView(page0Based: Int) {
        val total = _pageCount.value
        if (total <= 0) return
        val clamped = page0Based.coerceIn(0, total - 1)
        _currentPage.value = clamped
        onCurrentPageChanged(clamped)
        updateActiveChapterFromPage(clamped)
    }

    fun updateCurrentPageFromReadingScroll(page0Based: Int) {
        val total = _pageCount.value
        if (total <= 0) return
        val clamped = page0Based.coerceIn(0, total - 1)
        if (_currentPage.value != clamped) {
            _currentPage.value = clamped
            onCurrentPageChanged(clamped)
        }
    }

    private fun updateActiveChapterFromPage(page0Based: Int) {
        val chIdx = findChapterIndexForPage(page0Based)
        if (_activeChapterIndex.value != chIdx) {
            _activeChapterIndex.value = chIdx
            viewModelScope.launch {
                refreshCachedTranslationForChapter(chIdx)
            }
        }
    }

    private fun findChapterIndexForPage(page0Based: Int): Int {
        val chapters = _pdfChapters.value
        if (chapters.isEmpty()) return 0
        return chapters.lastOrNull { page0Based in it.startPage..it.endPage }?.index
            ?: chapters.lastOrNull { it.startPage <= page0Based }?.index
            ?: 0
    }

    fun currentChapterTitle(): String {
        val ch = _pdfChapters.value.getOrNull(_activeChapterIndex.value)
        return ch?.title ?: "Page ${_currentPage.value + 1}"
    }

    /**
     * Lazily extracts & cleans ONLY the active chapter on Dispatchers.IO, stitching
     * mid-sentence page breaks and caching permanently on disk.
     */
    suspend fun ensureChapterExtracted(chapterIndex: Int): CachedPdfChapterContent? {
        val existing = _activeChapterContent.value
        if (existing != null && existing.chapterIndex == chapterIndex && existing.paragraphs.isNotEmpty()) {
            return existing
        }

        val bookId = _book.value?.id ?: _pdfId.value
        val diskCached = withContext(Dispatchers.IO) {
            loadCachedChapterFromDisk(bookId, chapterIndex)
        }
        if (diskCached != null && diskCached.paragraphs.isNotEmpty()) {
            _activeChapterContent.value = diskCached
            _chapterExtractError.value = null
            return diskCached
        }

        val section = _pdfChapters.value.getOrNull(chapterIndex)
            ?: PdfChapterSection(
                index = 0,
                title = "Document",
                startPage = 0,
                endPage = (_pageCount.value - 1).coerceAtLeast(0),
            )
        val filePath = _book.value?.filePath ?: contentUri?.toString().orEmpty()
        if (filePath.isBlank()) {
            _chapterExtractError.value = "PDF file path unavailable."
            return null
        }

        _isExtractingChapter.value = true
        _chapterExtractError.value = null

        val result = withContext(Dispatchers.IO) {
            extractAndStitchChapter(bookId, filePath, section)
        }

        _isExtractingChapter.value = false
        return if (result.first != null) {
            _activeChapterContent.value = result.first
            result.first
        } else {
            _activeChapterContent.value = null
            _chapterExtractError.value = result.second ?: "No readable text found in this chapter."
            null
        }
    }

    private fun extractAndStitchChapter(
        bookId: Long,
        filePath: String,
        section: PdfChapterSection,
    ): Pair<CachedPdfChapterContent?, String?> {
        var inputStream: InputStream? = null
        return try {
            PDFBoxResourceLoader.init(context.applicationContext)
            inputStream = openPdfInputStream(filePath)
                ?: return null to "Unable to open PDF file."

            PDDocument.load(inputStream, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
                val totalPages = doc.numberOfPages
                if (totalPages <= 0) return null to "PDF has no pages."

                val start1Based = (section.startPage + 1).coerceIn(1, totalPages)
                val end1Based = (section.endPage + 1).coerceIn(start1Based, totalPages)
                val stripper = PDFTextStripper()

                val repeatedHeaders = if (repeatedHeadersCache.isNotEmpty()) {
                    repeatedHeadersCache
                } else {
                    val sampleStart = (start1Based - 2).coerceAtLeast(1)
                    val sampleEnd = (sampleStart + 11).coerceAtMost(totalPages)
                    val samples = mutableListOf<String>()
                    for (p in sampleStart..sampleEnd) {
                        stripper.startPage = p
                        stripper.endPage = p
                        samples.add(stripper.getText(doc))
                    }
                    PdfTextCleaner.findRepeatedHeadersFooters(samples, minOccurrences = 3).also {
                        if (it.isNotEmpty()) repeatedHeadersCache = it
                    }
                }

                val stitchedParagraphs = mutableListOf<String>()
                val paragraphPages = mutableListOf<Int>()
                var totalSkippedNoise = 0

                for (page1Based in start1Based..end1Based) {
                    stripper.startPage = page1Based
                    stripper.endPage = page1Based
                    val rawText = stripper.getText(doc)
                    val cleaned = PdfTextCleaner.cleanPageText(rawText, repeatedHeaders)
                    totalSkippedNoise += cleaned.skippedNoiseLines
                    val page0Based = page1Based - 1

                    cleaned.paragraphs.forEachIndexed { idx, para ->
                        if (idx == 0 && stitchedParagraphs.isNotEmpty()) {
                            val prev = stitchedParagraphs.last()
                            val stitched = tryStitchAcrossPageBreak(prev, para)
                            if (stitched != null) {
                                stitchedParagraphs[stitchedParagraphs.lastIndex] = stitched
                                return@forEachIndexed
                            }
                        }
                        stitchedParagraphs.add(para)
                        paragraphPages.add(page0Based)
                    }
                }

                if (stitchedParagraphs.isEmpty()) {
                    return null to "No embedded text found in this section."
                }

                val cached = CachedPdfChapterContent(
                    chapterIndex = section.index,
                    paragraphs = stitchedParagraphs,
                    paragraphPages = paragraphPages,
                    skippedNoiseCount = totalSkippedNoise,
                )
                saveCachedChapterToDisk(bookId, cached)
                cached to null
            }
        } catch (e: Exception) {
            null to (e.message ?: "Failed to extract text from PDF chapter.")
        } finally {
            runCatching { inputStream?.close() }
        }
    }

    private fun tryStitchAcrossPageBreak(prevPara: String, nextPara: String): String? {
        if (prevPara == PdfTextCleaner.SKIPPED_PLACEHOLDER ||
            nextPara == PdfTextCleaner.SKIPPED_PLACEHOLDER
        ) {
            return null
        }
        if (PdfTextCleaner.isFootnoteBlock(prevPara) || PdfTextCleaner.isFootnoteBlock(nextPara)) {
            return null
        }
        val prevTrimmed = prevPara.trimEnd()
        val nextTrimmed = nextPara.trimStart()
        if (prevTrimmed.isEmpty() || nextTrimmed.isEmpty()) return null

        val firstChar = nextTrimmed.first()
        val lastChar = prevTrimmed.last()

        // Hyphenated word split across page boundary
        if (prevTrimmed.length >= 2 && lastChar == '-' && prevTrimmed[prevTrimmed.length - 2].isLetter() &&
            firstChar.isLetter() && firstChar.isLowerCase()
        ) {
            return prevTrimmed.dropLast(1) + nextTrimmed
        }

        // Mid-word non-hyphenated split across page boundary (e.g., "Eigh" | "teenth")
        val trailingWord = prevTrimmed.takeLastWhile { it.isLetter() }
        val leadingWord = nextTrimmed.takeWhile { it.isLetter() }
        val hasBoundary = trailingWord.isNotEmpty() &&
            (prevTrimmed.length == trailingWord.length ||
                prevTrimmed[prevTrimmed.length - trailingWord.length - 1].isWhitespace())
        if (trailingWord.length >= 2 &&
            hasBoundary &&
            leadingWord.isNotEmpty() &&
            PdfTextCleaner.shouldRejoinSplitWord(trailingWord, leadingWord, acrossLineBreak = true)
        ) {
            return prevTrimmed + nextTrimmed
        }

        val sentenceEndChars = setOf('.', '!', '?', '।', '॥', ':', ';', '"', '\'', '”', '’', '»', ')')
        val endsSentence = lastChar in sentenceEndChars
        val startsContinuation = firstChar.isLowerCase() || firstChar == ',' || firstChar == ';' || firstChar == ')'
        return if (!endsSentence || startsContinuation) {
            PdfTextCleaner.rejoinInlineSplitWords("$prevTrimmed $nextTrimmed")
        } else {
            null
        }
    }

    // ---- Translation ----

    private suspend fun refreshCachedTranslationForChapter(chapterIndex: Int) {
        val bid = _book.value?.id ?: _pdfId.value
        val lang = _targetLang.value
        _cachedTranslation.value = if (bid > 0L) {
            withContext(Dispatchers.IO) {
                BookTranslationManager.loadCachedTranslation(
                    context = context,
                    bookId = bid,
                    chapterOrPageIndex = chapterIndex,
                    targetLang = lang,
                )
            }
        } else {
            null
        }
    }

    fun openTranslateSheet() {
        val chIdx = findChapterIndexForPage(_currentPage.value)
        _activeChapterIndex.value = chIdx
        _translateError.value = null
        _showTranslateSheet.value = true
        viewModelScope.launch {
            refreshCachedTranslationForChapter(chIdx)
        }
    }

    fun dismissTranslateSheet() {
        _showTranslateSheet.value = false
    }

    fun setTargetLang(langCode: String) {
        _targetLang.value = langCode
        BookTranslationManager.saveTargetLang(context, langCode)
        _translateError.value = null
        viewModelScope.launch {
            refreshCachedTranslationForChapter(_activeChapterIndex.value)
        }
    }

    fun setEngine(newEngine: TranslationEngine) {
        _engine.value = newEngine
        BookTranslationManager.saveEngine(context, newEngine)
        _translateError.value = null
    }

    fun setDisplayMode(mode: TranslationDisplayMode) {
        _displayMode.value = mode
        _translateError.value = null
        val bid = _book.value?.id ?: _pdfId.value
        BookTranslationManager.saveBookDisplayMode(context, bid, mode)
    }

    fun setSkipFootnotesInAudio(skip: Boolean) {
        _skipFootnotesInAudio.value = skip
        BookTranslationManager.setSkipFootnotesInAudio(context, skip)
    }

    fun setHindiStyle(style: HindiTranslationStyle) {
        _hindiStyle.value = style
        BookTranslationManager.saveHindiTranslationStyle(context, style)
        _translateError.value = null
        viewModelScope.launch {
            refreshCachedTranslationForChapter(_activeChapterIndex.value)
        }
    }

    fun triggerTranslate(forceRefresh: Boolean) {
        if (_isTranslating.value) return
        val bid = _book.value?.id ?: _pdfId.value
        val chIdx = _activeChapterIndex.value
        val existingCache = _cachedTranslation.value
        if (!forceRefresh && existingCache != null &&
            existingCache.targetLang.equals(_targetLang.value, ignoreCase = true) &&
            existingCache.chapterOrPageIndex == chIdx &&
            (!_targetLang.value.equals("hi", ignoreCase = true) ||
                existingCache.hindiStyle == _hindiStyle.value.name)
        ) {
            if (_displayMode.value == TranslationDisplayMode.ORIGINAL) {
                _displayMode.value = TranslationDisplayMode.TRANSLATED
            }
            BookTranslationManager.saveBookDisplayMode(context, bid, _displayMode.value)
            _isReadingTextMode.value = true
            _showTranslateSheet.value = false
            return
        }

        viewModelScope.launch {
            _isTranslating.value = true
            _translateError.value = null
            _translateStatus.value = "Extracting active chapter..."
            val extracted = ensureChapterExtracted(chIdx)
            val sourceParas = extracted?.paragraphs.orEmpty()
            if (sourceParas.isEmpty()) {
                _isTranslating.value = false
                _translateStatus.value = null
                _translateError.value = "No embedded text found in this chapter."
                return@launch
            }
            val keys = translateRepository.getGeminiApiKeys().ifEmpty { geminiTtsCredentialStore.getApiKeys() }
            val result = BookTranslationManager.translateParagraphs(
                context = context,
                bookId = bid,
                chapterOrPageIndex = chIdx,
                originalParagraphs = sourceParas,
                targetLang = _targetLang.value,
                engine = _engine.value,
                geminiApiKeys = keys,
                sourceLang = _book.value?.language ?: "en",
                bookFormat = "PDF",
                forceRefresh = forceRefresh,
                hindiStyle = _hindiStyle.value,
                onStatus = { status -> _translateStatus.value = status },
            )
            result.fold(
                onSuccess = { cached ->
                    _cachedTranslation.value = cached
                    if (_displayMode.value == TranslationDisplayMode.ORIGINAL) {
                        _displayMode.value = TranslationDisplayMode.TRANSLATED
                    }
                    BookTranslationManager.saveBookDisplayMode(context, bid, _displayMode.value)
                    _isReadingTextMode.value = true
                    _isTranslating.value = false
                    _translateStatus.value = cached.fallbackNotice
                    _showTranslateSheet.value = false
                    if (!cached.fallbackNotice.isNullOrBlank()) {
                        android.widget.Toast.makeText(context, cached.fallbackNotice, android.widget.Toast.LENGTH_LONG).show()
                    }
                },
                onFailure = { err ->
                    val mapped = com.wxn.reader.util.ErrorReportManager.recordAndMap(
                        context = context,
                        throwable = err,
                        bookFormat = "PDF",
                        modelCalled = if (_engine.value == TranslationEngine.SMART_AI) {
                            BookTranslationManager.GEMINI_TEXT_MODEL
                        } else {
                            "mlkit-offline"
                        },
                    )
                    _isTranslating.value = false
                    _translateStatus.value = null
                    _translateError.value = mapped.userMessage
                },
            )
        }
    }

    fun translateOfflineInstead() {
        setEngine(TranslationEngine.OFFLINE)
        _translateStatus.value = "Smart AI busy — translating offline..."
        triggerTranslate(forceRefresh = true)
    }

    // ---- Real TtsPlayer Playback & Controls ----

    @OptIn(UnstableApi::class)
    fun toggleListen() {
        val status = _ttsPlayStatus.value
        if (ttsSessionActiveForPdf && (status.isPlaying || status.isPending)) {
            stopTts()
            return
        }
        startListenCurrentChapter(startParagraphIndex = 0)
    }

    @OptIn(UnstableApi::class)
    fun startListenFromTranslateSheet() {
        val bid = _book.value?.id ?: _pdfId.value
        if (_displayMode.value == TranslationDisplayMode.ORIGINAL) {
            _displayMode.value = TranslationDisplayMode.TRANSLATED
            BookTranslationManager.saveBookDisplayMode(context, bid, TranslationDisplayMode.TRANSLATED)
        }
        _showTranslateSheet.value = false
        startListenCurrentChapter(startParagraphIndex = 0)
    }

    private fun splitIntoSentenceBlocks(
        paragraph: String,
        maxSentences: Int = 3,
        maxChars: Int = 260,
    ): List<Triple<String, Int, Int>> {
        val trimmed = paragraph.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (trimmed.length <= maxChars) {
            return listOf(Triple(trimmed, 0, trimmed.length))
        }
        val sentenceRegex = Regex("""[^.!?।॥]+(?:[.!?।॥]+["”’')\]]*|$)""")
        val matches = sentenceRegex.findAll(trimmed).toList()
        if (matches.size <= 1) {
            return listOf(Triple(trimmed, 0, trimmed.length))
        }
        val blocks = ArrayList<Triple<String, Int, Int>>()
        var blockStart = -1
        var blockEnd = 0
        var sentenceCount = 0
        for (m in matches) {
            val sStart = m.range.first
            val sEnd = m.range.last + 1
            if (trimmed.substring(sStart, sEnd).isBlank()) continue
            if (blockStart < 0) {
                blockStart = sStart
                blockEnd = sEnd
                sentenceCount = 1
            } else {
                val wouldExceed = (sEnd - blockStart > maxChars) || (sentenceCount >= maxSentences)
                if (wouldExceed) {
                    val text = trimmed.substring(blockStart, blockEnd).trim()
                    if (text.isNotEmpty()) blocks.add(Triple(text, blockStart, blockEnd))
                    blockStart = sStart
                    blockEnd = sEnd
                    sentenceCount = 1
                } else {
                    blockEnd = sEnd
                    sentenceCount++
                }
            }
        }
        if (blockStart >= 0) {
            val text = trimmed.substring(blockStart, blockEnd).trim()
            if (text.isNotEmpty()) blocks.add(Triple(text, blockStart, blockEnd))
        }
        return if (blocks.isEmpty()) listOf(Triple(trimmed, 0, trimmed.length)) else blocks
    }

    @OptIn(UnstableApi::class)
    fun startListenCurrentChapter(startParagraphIndex: Int = 0, forceActiveVoice: Boolean = false) {
        val chIdx = findChapterIndexForPage(_currentPage.value)
        _activeChapterIndex.value = chIdx
        _isReadingTextMode.value = true
        syncMinimizeDefaultForPdf()
        _ttsPanelStatus.value = TtsPlayerPanelStatus.PanelShowPlayer
        _ttsErrorBanner.value = null
        _ttsPlayStatus.value = TtsPlaybackStatus.PENDING_PLAYING
        ttsSessionActiveForPdf = true

        viewModelScope.launch {
            val content = ensureChapterExtracted(chIdx)
            if (content == null || content.paragraphs.isEmpty()) {
                _ttsPlayStatus.value = TtsPlaybackStatus.IDLE
                _ttsPanelStatus.value = TtsPlayerPanelStatus.PanelClose
                ToastUtil.show("No embedded text found in this chapter.")
                return@launch
            }
            refreshCachedTranslationForChapter(chIdx)

            val wantTranslated = _displayMode.value != TranslationDisplayMode.ORIGINAL
            if (wantTranslated) {
                val existing = _cachedTranslation.value
                val needsTranslate = existing == null ||
                    !existing.targetLang.equals(_targetLang.value, ignoreCase = true) ||
                    existing.chapterOrPageIndex != chIdx ||
                    existing.translatedParagraphs.isEmpty()
                if (needsTranslate) {
                    val bid = _book.value?.id ?: _pdfId.value
                    val keys = translateRepository.getGeminiApiKeys().ifEmpty { geminiTtsCredentialStore.getApiKeys() }
                    _isTranslating.value = true
                    _translateStatus.value = "Translating for Listen..."
                    val trResult = BookTranslationManager.translateParagraphs(
                        context = context,
                        bookId = bid,
                        chapterOrPageIndex = chIdx,
                        originalParagraphs = content.paragraphs,
                        targetLang = _targetLang.value,
                        engine = _engine.value,
                        geminiApiKeys = keys,
                        sourceLang = _book.value?.language ?: "en",
                        bookFormat = "PDF",
                        forceRefresh = false,
                        hindiStyle = _hindiStyle.value,
                        onStatus = { status -> _translateStatus.value = status },
                    )
                    _isTranslating.value = false
                    _translateStatus.value = null
                    val translated = trResult.getOrElse { err ->
                        val mapped = com.wxn.reader.util.ErrorReportManager.recordAndMap(
                            context = context,
                            throwable = err,
                            bookFormat = "PDF",
                            modelCalled = if (_engine.value == TranslationEngine.SMART_AI) {
                                BookTranslationManager.GEMINI_TEXT_MODEL
                            } else {
                                "mlkit-offline"
                            },
                        )
                        _ttsPlayStatus.value = TtsPlaybackStatus.IDLE
                        _ttsPanelStatus.value = TtsPlayerPanelStatus.PanelClose
                        ttsSessionActiveForPdf = false
                        ToastUtil.show(mapped.userMessage)
                        return@launch
                    }
                    _cachedTranslation.value = translated
                    if (!translated.fallbackNotice.isNullOrBlank()) {
                        ToastUtil.show(translated.fallbackNotice)
                    }
                }
            }

            val useTranslated = wantTranslated &&
                _cachedTranslation.value != null &&
                _cachedTranslation.value!!.translatedParagraphs.isNotEmpty()
            val rawParagraphs = if (useTranslated) {
                _cachedTranslation.value!!.translatedParagraphs
            } else {
                content.paragraphs
            }

            val skipFootnotes = _skipFootnotesInAudio.value
            val filteredBottomIndex = if (skipFootnotes) {
                var idx = rawParagraphs.lastIndex
                while (idx > 0) {
                    val p = rawParagraphs[idx].trim()
                    if (p == PdfTextCleaner.SKIPPED_PLACEHOLDER || PdfTextCleaner.isFootnoteBlock(p)) {
                        idx--
                    } else {
                        break
                    }
                }
                idx
            } else {
                rawParagraphs.lastIndex
            }

            val lines = ArrayList<TextLine>()
            val readerTexts = ArrayList<ReaderText>(rawParagraphs.size)
            rawParagraphs.forEachIndexed { displayIdx, p ->
                val trimmed = p.trim()
                readerTexts.add(ReaderText.Text(line = trimmed))
                val include = displayIdx <= filteredBottomIndex &&
                    trimmed.isNotEmpty() &&
                    trimmed != PdfTextCleaner.SKIPPED_PLACEHOLDER
                if (include) {
                    splitIntoSentenceBlocks(trimmed).forEach { (blockText, startOff, endOff) ->
                        lines.add(
                            TextLine(
                                text = blockText,
                                paragraphIndex = displayIdx,
                                charStartOffset = startOff,
                                charEndOffset = endOff,
                            )
                        )
                    }
                }
            }

            if (lines.isEmpty()) {
                _ttsPlayStatus.value = TtsPlaybackStatus.IDLE
                _ttsPanelStatus.value = TtsPlayerPanelStatus.PanelClose
                ToastUtil.show("Nothing to read aloud in this chapter.")
                return@launch
            }

            val chapterTitle = currentChapterTitle()
            val totalChapters = _pdfChapters.value.size.coerceAtLeast(1)
            val joined = lines.joinToString("\n") { it.text }
            val textPage = TextPage(
                index = 0,
                text = joined,
                title = chapterTitle,
                textLines = lines,
                pageSize = 1,
                chapterSize = totalChapters,
                chapterIndex = chIdx,
            )
            val textChapter = TextChapter(
                position = chIdx,
                title = chapterTitle,
                chapterId = chIdx.toLong(),
                pages = listOf(textPage),
                pageLines = listOf(lines.size),
                pageLengths = listOf(joined.length),
                chaptersSize = totalChapters,
                readerTexts = readerTexts,
            )

            val currentBook = _book.value
            if (currentBook != null) {
                ttsStateHolder.update {
                    it.copy(
                        bookId = currentBook.id,
                        bookTitle = formatPdfDisplayTitle(currentBook.title, currentBook.filePath),
                        bookCover = currentBook.coverImage,
                        bookFileType = currentBook.fileType,
                    )
                }
            }
            ttsServiceController.startService(context)
            val ttsConfig = buildTtsConfig(
                overrideLang = if (useTranslated) _targetLang.value else null,
            )
            val ok = ttsServiceController.setSpeakConfigsAndPlay(
                context = context,
                chapter = textChapter,
                page = textPage,
                bookTitle = formatPdfDisplayTitle(currentBook?.title, currentBook?.filePath),
                chapterTitle = chapterTitle,
                bookCover = currentBook?.coverImage,
                bookUri = currentBook?.filePath.orEmpty(),
                chapterSize = totalChapters,
                ttsConfig = ttsConfig,
                bookId = currentBook?.id ?: 0L,
                bookFileType = currentBook?.fileType ?: "pdf",
            )
            if (!ok) {
                _ttsPlayStatus.value = TtsPlaybackStatus.PAUSED
                _ttsErrorBanner.value = MainReadViewModel.TtsErrorBanner("Unable to start audio playback.")
            } else if (startParagraphIndex > 0) {
                delay(150L)
                ttsServiceController.seekToParagraph(context, startParagraphIndex)
            }
        }
    }

    @OptIn(UnstableApi::class)
    fun resumeTtsPlaying() {
        if (ttsStateHolder.state.value.ttsEngineStatus == TtsEngineStatus.READY && ttsSessionActiveForPdf) {
            ttsServiceController.resume(context)
        } else {
            startListenCurrentChapter()
        }
    }

    @OptIn(UnstableApi::class)
    fun pauseTtsPlaying() {
        ttsServiceController.pause(context)
    }

    @OptIn(UnstableApi::class)
    fun stopTts() {
        ttsSessionActiveForPdf = false
        _ttsErrorBanner.value = null
        _ttsPlayStatus.value = TtsPlaybackStatus.IDLE
        _ttsPanelStatus.value = TtsPlayerPanelStatus.PanelClose
        ttsStateHolder.stopPlaying()
        ttsServiceController.stop(context)
    }

    @OptIn(UnstableApi::class)
    fun setTtsSpeed(speed: Float) {
        val valid = (round(speed * 100) / 100f)
            .coerceIn(TtsNavigator.TTS_MIN_SPEED, TtsNavigator.TTS_MAX_SPEED)
        _ttsSpeed.value = valid
        ttsServiceController.setSpeed(context, valid)
    }

    @OptIn(UnstableApi::class)
    fun setTtsPitch(pitch: Float) {
        _ttsPitch.value = pitch
        ttsServiceController.setPitch(context, pitch)
    }

    @OptIn(UnstableApi::class)
    fun setTtsPlayTime(duration: Float) {
        _ttsPlayTimes.value = duration
        ttsServiceController.setPlayTime(context, duration)
    }

    @OptIn(UnstableApi::class)
    fun setTtsLanguage(lang: LanguageInfo) {
        _ttsLanguage.value = lang
        ttsServiceController.setLanguage(context, lang.locale)
    }

    @OptIn(UnstableApi::class)
    fun setTtsSpeakerIndex(index: Int) {
        ttsServiceController.setSpeakerIndex(context, index)
        selectSpeaker(index)
    }

    @OptIn(UnstableApi::class)
    fun skipToNextUtterance() {
        ttsServiceController.skipToNextUtterance(context)
    }

    @OptIn(UnstableApi::class)
    fun skipToPreviousUtterance() {
        ttsServiceController.skipToPreviousUtterance(context)
    }

    @OptIn(UnstableApi::class)
    fun seekToParagraph(paragraphIndex: Int) {
        if (!ttsSessionActiveForPdf || _ttsPlayStatus.value == TtsPlaybackStatus.IDLE) {
            startListenCurrentChapter(startParagraphIndex = paragraphIndex)
        } else {
            ttsServiceController.seekToParagraph(context, paragraphIndex)
        }
    }

    @OptIn(UnstableApi::class)
    fun seekTtsToProgress(progress: Float) {
        if (ttsStateHolder.state.value.speakingSentences.isEmpty()) return
        val clamped = progress.coerceIn(0f, 1f)
        seekDebounceJob?.cancel()
        seekDebounceJob = viewModelScope.launch {
            delay(350L)
            ttsServiceController.seekToProgress(context, clamped)
        }
    }

    fun setTtsPanelStatus(status: TtsPlayerPanelStatus) {
        _ttsPanelStatus.value = status
    }

    fun dismissTtsErrorBanner() {
        _ttsErrorBanner.value = null
    }

    fun dismissTtsNotice() {
        ttsStateHolder.clearNotice()
    }

    fun clearVoicePreviewError() {
        ttsVoicePreviewPlayer.clearError()
    }

    fun toggleGeminiVoicePreview(voice: GeminiVoiceOption, model: String, stylePrompt: String) {
        ttsVoicePreviewPlayer.toggleGeminiPreview(voice, model, stylePrompt)
    }

    fun toggleEdgeVoicePreview(voice: EdgeVoiceOption) {
        ttsVoicePreviewPlayer.toggleEdgePreview(voice)
    }

    fun toggleOfflineNeuralPreview(modelName: String, speakerId: Int) {
        ttsVoicePreviewPlayer.toggleOfflineNeuralPreview(modelName, speakerId)
    }

    fun loadLocalTtsModels() {
        viewModelScope.launchIO {
            ttsModelsRepository.getDownloadedModels().stateIn(viewModelScope).firstOrNull()?.let {
                _localTtsModels.value = it
            }
        }
    }

    fun getSupportedLanguages(): List<LanguageInfo> {
        return ttsStateHolder.state.value.supportedLanguages.map { locale ->
            LanguageInfo(
                id = System.nanoTime(),
                lang = locale.displayLanguage,
                country = locale.displayCountry,
                code = locale.language,
                locale = locale,
                displayName = locale.displayName,
            )
        }
    }

    private fun restartPlaybackIfActive(wasPlaying: Boolean, debounced: Boolean = false) {
        ttsStateHolder.updateEngineInitState(TtsEngineStatus.IDLE)
        if (!wasPlaying || !ttsSessionActiveForPdf) return
        voiceSwitchDebounceJob?.cancel()
        if (!debounced) {
            pauseTtsPlaying()
            startListenCurrentChapter(forceActiveVoice = true)
            return
        }
        voiceSwitchDebounceJob = viewModelScope.launch {
            delay(900L)
            pauseTtsPlaying()
            startListenCurrentChapter(forceActiveVoice = true)
        }
    }

    fun updateTTSEngineType(engineType: TTSEngineType) {
        viewModelScope.launch {
            val prefs = _ttsPrefs.value ?: return@launch
            _ttsErrorBanner.value = null
            ttsPreferencesUtil.updatePreferences(
                prefs.copy(
                    ttsEngineType = engineType,
                    isFirstAiTtsSelection = if (engineType == TTSEngineType.OFFLINE_NEURAL_AI) false else prefs.isFirstAiTtsSelection,
                )
            )
            ttsStateHolder.setDailyGeminiLimitReached(false)
            if (engineType == TTSEngineType.OFFLINE_NEURAL_AI) {
                loadLocalTtsModels()
            }
            val wasPlaying = _ttsPlayStatus.value.isPlaying || _ttsPlayStatus.value.isPending
            restartPlaybackIfActive(wasPlaying, debounced = true)
        }
    }

    fun updateGeminiModel(model: String) {
        viewModelScope.launchIO {
            val prefs = _ttsPrefs.value ?: return@launchIO
            ttsPreferencesUtil.updatePreferences(prefs.copy(geminiModel = model))
            val wasPlaying = _ttsPlayStatus.value.isPlaying || _ttsPlayStatus.value.isPending
            restartPlaybackIfActive(wasPlaying, debounced = true)
        }
    }

    fun updateGeminiVoice(voice: String) {
        viewModelScope.launchIO {
            val prefs = _ttsPrefs.value ?: return@launchIO
            ttsPreferencesUtil.updatePreferences(prefs.copy(geminiVoice = voice))
            val wasPlaying = _ttsPlayStatus.value.isPlaying || _ttsPlayStatus.value.isPending
            restartPlaybackIfActive(wasPlaying, debounced = true)
        }
    }

    fun updateEdgeVoice(shortName: String) {
        viewModelScope.launchIO {
            val prefs = _ttsPrefs.value ?: return@launchIO
            ttsPreferencesUtil.updatePreferences(prefs.copy(edgeVoice = shortName))
            val wasPlaying = _ttsPlayStatus.value.isPlaying || _ttsPlayStatus.value.isPending
            restartPlaybackIfActive(wasPlaying, debounced = true)
        }
    }

    fun selectTtsModel(model: TTSModelData, onCompleted: () -> Unit = {}) {
        viewModelScope.launchIO {
            val prefs = _ttsPrefs.value ?: return@launchIO
            ttsPreferencesUtil.updatePreferences(prefs.copy(selectedTTSModel = model.name, selectedSpeaker = 0))
            val wasPlaying = _ttsPlayStatus.value.isPlaying || _ttsPlayStatus.value.isPending
            restartPlaybackIfActive(wasPlaying, debounced = true)
            withContext(Dispatchers.Main) { onCompleted() }
        }
    }

    fun selectSpeaker(speakerId: Int) {
        viewModelScope.launchIO {
            val prefs = _ttsPrefs.value ?: return@launchIO
            ttsPreferencesUtil.updatePreferences(prefs.copy(selectedSpeaker = speakerId))
            val wasPlaying = _ttsPlayStatus.value.isPlaying || _ttsPlayStatus.value.isPending
            restartPlaybackIfActive(wasPlaying, debounced = true)
        }
    }

    fun toggleDualVoice() {
        viewModelScope.launchIO {
            val prefs = _ttsPrefs.value ?: return@launchIO
            val next = !prefs.dualVoiceHindiDialogue
            val updated = prefs.copy(dualVoiceHindiDialogue = next)
            _ttsPrefs.value = updated
            ttsPreferencesUtil.updatePreferences(updated)
            val wasPlaying = _ttsPlayStatus.value.isPlaying || _ttsPlayStatus.value.isPending
            restartPlaybackIfActive(wasPlaying)
        }
    }

    fun switchToEdgeFromGeminiLimit() {
        ttsStateHolder.setDailyGeminiLimitReached(false)
        ttsStateHolder.clearNotice()
        updateTTSEngineType(TTSEngineType.EDGE_TTS)
    }

    fun switchToActiveVoiceFromSaved() {
        ttsStateHolder.showSavedVoicePill(null, null)
        pauseTtsPlaying()
        startListenCurrentChapter(forceActiveVoice = true)
    }

    fun updatePlayerButtonStyle(style: PlayerButtonStyle) {
        viewModelScope.launchIO {
            val prefs = _ttsPrefs.value ?: return@launchIO
            ttsPreferencesUtil.updatePreferences(prefs.copy(playerButtonStyle = style))
        }
    }

    fun updateTtsHighlightStyle(style: TtsHighlightStyle) {
        viewModelScope.launchIO {
            val prefs = _ttsPrefs.value ?: return@launchIO
            ttsPreferencesUtil.updatePreferences(prefs.copy(highlightStyle = style))
        }
    }

    fun setAutoScrollWithNarration(enabled: Boolean) {
        viewModelScope.launchIO {
            val prefs = _ttsPrefs.value ?: return@launchIO
            ttsPreferencesUtil.updatePreferences(prefs.copy(autoScrollWithNarration = enabled))
        }
    }

    fun setHighlightSyncOffsetSec(offsetSec: Float) {
        val clamped = (round(offsetSec * 10f) / 10f).coerceIn(-2.0f, 2.0f)
        viewModelScope.launchIO {
            val prefs = _ttsPrefs.value ?: return@launchIO
            ttsPreferencesUtil.updatePreferences(prefs.copy(highlightSyncOffsetSec = clamped))
        }
    }

    // ---- Chapter Offline Downloads ----

    private fun identityFor(prefs: TtsPreferences, engineOverride: TTSEngineType? = null): VoicePoolIdentity {
        return when (engineOverride ?: prefs.ttsEngineType) {
            TTSEngineType.GEMINI -> VoicePoolIdentity(
                engine = TTSEngineType.GEMINI.name,
                model = prefs.geminiModel.ifBlank { TtsPreferences.DEFAULT_GEMINI_MODEL },
                voice = prefs.geminiVoice.ifBlank { TtsPreferences.DEFAULT_GEMINI_VOICE },
                displayLabel = TtsVoiceCatalog.findGeminiVoice(prefs.geminiVoice).displayName,
            )
            TTSEngineType.OFFLINE_NEURAL_AI -> {
                val model = prefs.selectedTTSModel.orEmpty().ifBlank { "default" }
                VoicePoolIdentity(
                    engine = TTSEngineType.OFFLINE_NEURAL_AI.name,
                    model = model,
                    voice = "spk${prefs.selectedSpeaker}",
                    displayLabel = model,
                )
            }
            TTSEngineType.EDGE_TTS, TTSEngineType.SYSTEM -> {
                val v = prefs.edgeVoice.ifBlank { TtsPreferences.DEFAULT_EDGE_VOICE }
                VoicePoolIdentity(
                    engine = TTSEngineType.EDGE_TTS.name,
                    model = "neural",
                    voice = v,
                    displayLabel = TtsVoiceCatalog.edgeVoices.firstOrNull { it.shortName == v }?.displayName ?: v,
                )
            }
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observeScopedOfflineChapterStatuses(): Flow<Map<Int, ScopedChapterDownloadStatus>> {
        return combine(
            combine(_book, _pdfId) { b, id -> b?.id ?: id },
            ttsPrefs.filterNotNull(),
        ) { bookId, prefs ->
            bookId to prefs
        }.flatMapLatest { (bookId, prefs) ->
            if (bookId <= 0L) {
                flowOf(emptyMap())
            } else {
                offlineTtsDownloadManager.observeBookScopedStatus(
                    bookId = bookId,
                    activeIdentity = identityFor(prefs),
                    geminiIdentity = identityFor(prefs, TTSEngineType.GEMINI),
                    edgeIdentity = identityFor(prefs, TTSEngineType.EDGE_TTS),
                    offlineIdentity = identityFor(prefs, TTSEngineType.OFFLINE_NEURAL_AI),
                )
            }
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observeDownloadedVoiceTags(): Flow<Set<String>> {
        return combine(_book, _pdfId) { b, id -> b?.id ?: id }
            .flatMapLatest { bookId ->
                offlineTtsDownloadManager.observeDownloadedVoiceTags(bookId)
            }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observeSavedLanguageEngineBadges(): Flow<Map<Int, List<String>>> {
        return combine(_book, _pdfId) { b, id -> b?.id ?: id }
            .flatMapLatest { bookId ->
                if (bookId <= 0L) {
                    flowOf(emptyMap())
                } else {
                    offlineTtsDownloadManager.observeBookStatus(bookId).map {
                        withContext(Dispatchers.IO) {
                            val cache = TtsChunkCache(context)
                            val bookDir = File(cache.rootDir, "$bookId")
                            if (!bookDir.exists()) return@withContext emptyMap()
                            val out = HashMap<Int, List<String>>()
                            for (chDir in bookDir.listFiles().orEmpty().filter { it.isDirectory }) {
                                val chIdx = chDir.name.toIntOrNull() ?: continue
                                val badges = cache.listSavedLanguageEngineBadges(bookId, chIdx)
                                if (badges.isNotEmpty()) out[chIdx] = badges
                            }
                            out
                        }
                    }
                }
            }
    }

    fun downloadOfflineChapterWithLang(chapterIndex: Int, mode: OfflineTtsMode, audioLang: String) {
        if (audioLang.equals("orig", ignoreCase = true) || audioLang.isBlank()) {
            downloadOfflineChapter(chapterIndex, mode)
            return
        }
        val bookId = _book.value?.id ?: _pdfId.value
        if (bookId <= 0L) return
        val prefs = _ttsPrefs.value
        val langOpt = BookTranslationManager.findLanguage(audioLang)
        val useGemini = mode == OfflineTtsMode.HIGH_QUALITY_GEMINI
        val engineName = if (useGemini) TTSEngineType.GEMINI.name else TTSEngineType.EDGE_TTS.name
        val modelName = if (useGemini) (prefs?.geminiModel ?: TtsPreferences.DEFAULT_GEMINI_MODEL) else "default"
        val voiceTag = if (useGemini) {
            "${GeminiTtsClient.sanitizeCoreVoiceName(prefs?.geminiVoice)}_lang_${langOpt.code}"
        } else {
            langOpt.preferredEdgeVoice
        }

        viewModelScope.launchIO {
            val content = ensureChapterExtracted(chapterIndex)
            val paragraphs = content?.paragraphs.orEmpty()
            if (paragraphs.isEmpty()) {
                withContext(Dispatchers.Main) { ToastUtil.show("No embedded text found in chapter.") }
                return@launchIO
            }
            val cachedTr = BookTranslationManager.loadCachedTranslation(
                context = context,
                bookId = bookId,
                chapterOrPageIndex = chapterIndex,
                targetLang = langOpt.code,
            )
            val translatedParagraphs = if (cachedTr != null && cachedTr.translatedParagraphs.isNotEmpty()) {
                cachedTr.translatedParagraphs
            } else {
                val keys = geminiTtsCredentialStore.getApiKeys()
                val trEngine = BookTranslationManager.getSavedEngine(context, hasGeminiKeys = keys.isNotEmpty())
                withContext(Dispatchers.Main) { ToastUtil.show("Translating chapter to ${langOpt.displayName}…") }
                val res = BookTranslationManager.translateParagraphs(
                    context = context,
                    bookId = bookId,
                    chapterOrPageIndex = chapterIndex,
                    originalParagraphs = paragraphs,
                    targetLang = langOpt.code,
                    engine = trEngine,
                    geminiApiKeys = keys,
                    sourceLang = _book.value?.language ?: "en",
                )
                val tr = res.getOrNull()
                if (tr == null || tr.translatedParagraphs.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        ToastUtil.show(res.exceptionOrNull()?.message ?: "Translation failed.")
                    }
                    return@launchIO
                }
                tr.translatedParagraphs
            }

            val chunks = buildList {
                val sb = StringBuilder()
                for (p in translatedParagraphs) {
                    val t = p.trim()
                    if (t.isEmpty() || t == PdfTextCleaner.SKIPPED_PLACEHOLDER) continue
                    if (sb.length + t.length > 360 && sb.isNotEmpty()) {
                        add(sb.toString().trim())
                        sb.clear()
                    }
                    if (sb.isNotEmpty()) sb.append("\n")
                    sb.append(t)
                }
                if (sb.isNotEmpty()) add(sb.toString().trim())
            }
            if (chunks.isEmpty()) return@launchIO

            val cache = TtsChunkCache(context)
            val geminiKeys = geminiTtsCredentialStore.getApiKeys()
            var succeeded = 0
            chunks.forEachIndexed { idx, chunkText ->
                runCatching {
                    val preparedChunkText = TtsTextPreprocessor.applyCustomPronunciations(
                        chunkText,
                        prefs?.customPronunciationsJson,
                    )
                    if (useGemini && geminiKeys.isNotEmpty()) {
                        val polishEnabled = prefs?.studioVoicePolish ?: true
                        val res = GeminiTtsClient.synthesizeWithRotationDetailed(
                            text = preparedChunkText,
                            apiKeys = geminiKeys,
                            model = modelName,
                            voice = GeminiTtsClient.sanitizeCoreVoiceName(prefs?.geminiVoice),
                            stylePrompt = "Speak naturally in ${langOpt.displayName}.",
                        )
                        val processedAudio = if (polishEnabled) {
                            GeminiPcmPolish.polish(res.audio)
                        } else {
                            GeminiPcmPolish.applyEdgeFades(res.audio)
                        }
                        cache.put(
                            key = TtsChunkCache.CacheKey(bookId, chapterIndex, idx, engineName, modelName, voiceTag),
                            audio = processedAudio,
                            totalChunksInChapter = chunks.size,
                            pcmPolished = polishEnabled,
                            polishVersion = if (polishEnabled) GeminiPcmPolish.POLISH_VERSION else 0,
                        )
                    } else {
                        val res = EdgeTtsClient.synthesizeWithBoundaries(
                            text = preparedChunkText,
                            voiceShortName = langOpt.preferredEdgeVoice,
                            locale = langOpt.ttsLocaleTag,
                        )
                        cache.put(
                            key = TtsChunkCache.CacheKey(
                                bookId,
                                chapterIndex,
                                idx,
                                TTSEngineType.EDGE_TTS.name,
                                "default",
                                langOpt.preferredEdgeVoice,
                            ),
                            audio = res.audio,
                            boundaries = res.boundaries,
                            totalChunksInChapter = chunks.size,
                        )
                    }
                    succeeded++
                }.onFailure {
                    Logger.w("PdfReaderViewModel: translated audio chunk $idx failed: ${it.message}")
                }
            }

            if (succeeded > 0) {
                val finalEngine = if (useGemini && geminiKeys.isNotEmpty()) engineName else TTSEngineType.EDGE_TTS.name
                val finalModel = if (finalEngine == TTSEngineType.GEMINI.name) modelName else "default"
                val finalVoice = if (finalEngine == TTSEngineType.GEMINI.name) voiceTag else langOpt.preferredEdgeVoice
                val poolDir = cache.poolDirFor(
                    TtsChunkCache.CacheKey(bookId, chapterIndex, 0, finalEngine, finalModel, finalVoice)
                )
                val mf = File(poolDir, TtsChunkCache.MANIFEST_FILE_NAME)
                if (mf.exists()) {
                    val existing = runCatching { OfflineChapterManifest.fromJsonString(mf.readText()) }.getOrNull()
                    if (existing != null) {
                        val chTitle = _pdfChapters.value.getOrNull(chapterIndex)?.title.orEmpty()
                        mf.writeText(existing.copy(pinned = true, chapterTitle = chTitle).toJsonString())
                    }
                }
                offlineTtsRepository.notifyPoolChanged()
                withContext(Dispatchers.Main) {
                    ToastUtil.show("Saved ${langOpt.displayName} audio offline")
                }
            }
        }
    }

    fun downloadOfflineChapter(chapterIndex: Int, mode: OfflineTtsMode) {
        val bookId = _book.value?.id ?: _pdfId.value
        if (bookId <= 0L) return
        val prefs = _ttsPrefs.value
        val targetFolderName = if (prefs != null) {
            val engine = when (mode) {
                OfflineTtsMode.HIGH_QUALITY_GEMINI -> TTSEngineType.GEMINI
                OfflineTtsMode.FAST_EDGE -> TTSEngineType.EDGE_TTS
                OfflineTtsMode.OFFLINE_NEURAL_AI -> TTSEngineType.OFFLINE_NEURAL_AI
            }
            val id = identityFor(prefs, engine)
            TtsChunkCache.poolFolderName(id.engine, id.model, id.voice)
        } else {
            "default"
        }
        offlineTtsDownloadManager.downloadChapter(
            bookId = bookId,
            chapterIndex = chapterIndex,
            mode = mode,
            priority = TtsDownloadPriorityCoordinator.PRIORITY_1_NEXT_CHAPTER_UP,
            targetFolderName = targetFolderName,
        )
    }

    fun downloadAllOfflineChapters(mode: OfflineTtsMode) {
        val bookId = _book.value?.id ?: _pdfId.value
        if (bookId <= 0L) return
        val chapters = _drawerBookChapters.value
        if (chapters.isEmpty()) return
        val prefs = _ttsPrefs.value
        val engine = when (mode) {
            OfflineTtsMode.HIGH_QUALITY_GEMINI -> TTSEngineType.GEMINI
            OfflineTtsMode.FAST_EDGE -> TTSEngineType.EDGE_TTS
            OfflineTtsMode.OFFLINE_NEURAL_AI -> TTSEngineType.OFFLINE_NEURAL_AI
        }
        val identity = prefs?.let { identityFor(it, engine) }
        val targetFolderName = identity?.let {
            TtsChunkCache.poolFolderName(it.engine, it.model, it.voice)
        } ?: "default"

        val pendingIndices = chapters
            .map { it.chapterIndex }
            .distinct()
            .filter { chIdx ->
                offlineTtsDownloadManager.getChapterStatus(bookId, chIdx, identity) !is OfflineChapterDownloadState.Downloaded
            }
        if (pendingIndices.isEmpty()) {
            ToastUtil.show("All chapters are already downloaded")
            return
        }

        batchDownloadJob?.cancel()
        batchDownloadJob = Coroutines.scope().launchIO {
            val total = pendingIndices.size
            _batchDownloadState.value = MainReadViewModel.BatchChapterDownloadState(
                isDownloading = true,
                completedCount = 0,
                totalCount = total,
            )
            try {
                pendingIndices.forEachIndexed { idx, chIdx ->
                    val priority = if (idx == 0) {
                        TtsDownloadPriorityCoordinator.PRIORITY_1_NEXT_CHAPTER_UP
                    } else {
                        TtsDownloadPriorityCoordinator.PRIORITY_2_QUEUED_CHAPTERS
                    }
                    offlineTtsDownloadManager.downloadChapter(
                        bookId = bookId,
                        chapterIndex = chIdx,
                        mode = mode,
                        priority = priority,
                        targetFolderName = targetFolderName,
                    )
                    var sawActive = false
                    offlineTtsDownloadManager.observeBookStatus(bookId).first { statusMap ->
                        when (val st = statusMap[chIdx]) {
                            is OfflineChapterDownloadState.Queued,
                            is OfflineChapterDownloadState.Downloading -> {
                                sawActive = true
                                false
                            }
                            is OfflineChapterDownloadState.Downloaded,
                            is OfflineChapterDownloadState.Failed -> sawActive || st is OfflineChapterDownloadState.Downloaded
                            is OfflineChapterDownloadState.NotDownloaded -> sawActive
                            else -> false
                        }
                    }
                    _batchDownloadState.value = MainReadViewModel.BatchChapterDownloadState(
                        isDownloading = true,
                        completedCount = idx + 1,
                        totalCount = total,
                    )
                }
            } finally {
                _batchDownloadState.value = MainReadViewModel.BatchChapterDownloadState()
            }
        }
    }

    fun cancelAllOfflineChapterDownloads() {
        val bookId = _book.value?.id ?: _pdfId.value
        _batchDownloadState.value = MainReadViewModel.BatchChapterDownloadState()
        batchDownloadJob?.cancel()
        batchDownloadJob = null
        if (bookId > 0L) {
            offlineTtsDownloadManager.cancelBookDownloads(bookId)
        }
    }

    fun cancelOfflineChapterDownload(chapterIndex: Int) {
        val bookId = _book.value?.id ?: _pdfId.value
        if (bookId > 0L) {
            offlineTtsDownloadManager.cancelChapterDownload(bookId, chapterIndex)
        }
    }

    fun deleteOfflineChapter(chapterIndex: Int) {
        val bookId = _book.value?.id ?: _pdfId.value
        if (bookId <= 0L) return
        val prefs = _ttsPrefs.value
        if (prefs != null) {
            val id = identityFor(prefs)
            offlineTtsDownloadManager.deleteChapter(bookId, chapterIndex, id.engine, id.voice, id.model)
        } else {
            offlineTtsDownloadManager.deleteChapter(bookId, chapterIndex)
        }
    }

    fun rebuildOfflineChapter(chapterIndex: Int) {
        val bookId = _book.value?.id ?: _pdfId.value
        if (bookId <= 0L) return
        val engineType = _ttsPrefs.value?.ttsEngineType ?: TTSEngineType.EDGE_TTS
        offlineTtsDownloadManager.rebuildChapter(bookId, chapterIndex, engineType)
    }

    fun exportOfflineChapterAudiobook(chapterIndex: Int, chapterTitle: String) {
        val bookId = _book.value?.id ?: _pdfId.value
        if (bookId <= 0L) return
        val currentBook = _book.value
        viewModelScope.launchIO {
            val result = AudiobookExporter.exportChapter(
                    context = context,
                    offlineRepo = offlineTtsRepository,
                bookId = bookId,
                chapterIndex = chapterIndex,
                bookTitle = formatPdfDisplayTitle(currentBook?.title, currentBook?.filePath),
                bookAuthor = currentBook?.author.orEmpty(),
                chapterTitle = chapterTitle,
            )
            withContext(Dispatchers.Main) {
                ToastUtil.show(
                    result.fold(
                        onSuccess = { exported ->
                            context.getString(R.string.tts_export_audiobook_success, exported.audioFileName)
                        },
                        onFailure = { err ->
                            context.getString(R.string.tts_export_audiobook_failed, err.message ?: "Unknown error")
                        },
                    )
                )
            }
        }
    }

    private suspend fun buildTtsConfig(overrideLang: String? = null): TtsConfig {
        val ttsPref = ttsPreferencesUtil.ttsPreferencesFlow.firstOrNull()
        val ttsEngineType = ttsPref?.ttsEngineType ?: TTSEngineType.EDGE_TTS
        val engineType = ttsEngineType.engineCode
        val speed = (ttsPref?.speed ?: 1.0f).coerceIn(TtsNavigator.TTS_MIN_SPEED, TtsNavigator.TTS_MAX_SPEED)
        val pitch = (ttsPref?.pitch ?: 1.0f).coerceIn(TtsNavigator.TTS_MIN_PITCH, TtsNavigator.TTS_MAX_PITCH)
        val lang = overrideLang ?: ttsPref?.localeCode ?: _appPreferences.value?.language ?: "en"
        val engineModel = ttsPref?.selectedTTSModel.orEmpty()
        val speaker = ttsPref?.selectedSpeaker ?: 0

        var modelType = ""
        var modelLocale = ""
        var speakerNum = 0
        var modelDir = ""
        val baseDataTriples = mutableListOf<Triple<String, String, String>>()
        if (engineType == 1 && engineModel.isNotEmpty()) {
            ttsModelsRepository.getLocalModelByName(engineModel)?.let { modelData ->
                modelType = modelData.type
                modelLocale = modelData.locale
                speakerNum = modelData.speakers_num
                modelData.base.orEmpty().forEach { baseData ->
                    val fileId = baseData.name
                    val url = baseData.url
                    var localPath = ""
                    val dirFile = File(PathUtil.getDownloadDir(context, DownloadFileType.TTS_DEPENDENCY), fileId)
                    if (dirFile.exists() && dirFile.canRead() && dirFile.isDirectory) {
                        localPath = dirFile.absolutePath
                    }
                    if (localPath.isEmpty()) {
                        val fn = if (fileId.endsWith(".onnx")) fileId else "$fileId.onnx"
                        val f = File(PathUtil.getDownloadDir(context, DownloadFileType.TTS_DEPENDENCY), fn)
                        if (f.exists() && f.canRead() && f.isFile) {
                            localPath = f.absolutePath
                        }
                    }
                    if (localPath.isNotEmpty() && url.isNotEmpty() && fileId.isNotEmpty()) {
                        baseDataTriples.add(Triple(fileId, url, localPath))
                    }
                }
            }
            val modelDirName = "$modelType-$modelLocale-$engineModel"
            val engineModelDir = File(PathUtil.getDownloadDir(context, DownloadFileType.TTS_MODEL), modelDirName)
            if (engineModelDir.exists()) {
                modelDir = engineModelDir.absolutePath
            } else {
                val parent = PathUtil.getDownloadDir(context, DownloadFileType.TTS_MODEL)
                parent.listFiles()?.firstOrNull {
                    it.name.contains(engineModel) && it.isDirectory && it.name.startsWith(modelType)
                }?.let { modelDir = it.absolutePath }
            }
        }

        val resolvedEdgeVoice = if (!overrideLang.isNullOrBlank()) {
            BookTranslationManager.findLanguage(overrideLang).preferredEdgeVoice
        } else {
            ttsPref?.edgeVoice ?: TtsPreferences.DEFAULT_EDGE_VOICE
        }

        return TtsConfig(
            engineType = engineType,
            engineModel = engineModel,
            modelType = modelType,
            modelDir = modelDir,
            baseDatas = baseDataTriples,
            speakerNum = speakerNum,
            speaker = speaker,
            speed = speed,
            pitch = pitch,
            language = if (engineType == 1 && engineModel.isNotEmpty()) modelLocale else lang,
            geminiApiKey = geminiTtsCredentialStore.getApiKey(),
            geminiModel = ttsPref?.geminiModel ?: TtsPreferences.DEFAULT_GEMINI_MODEL,
            geminiVoice = ttsPref?.geminiVoice ?: TtsPreferences.DEFAULT_GEMINI_VOICE,
            geminiStylePrompt = ttsPref?.geminiStylePrompt.orEmpty(),
            edgeVoice = resolvedEdgeVoice,
            bookId = _book.value?.id ?: 0L,
            fallbackPolicy = ttsPref?.fallbackPolicy ?: TtsFallbackPolicy.AUTO_SWITCH_EDGE,
            dualVoiceHindiDialogue = if (ttsEngineType == TTSEngineType.GEMINI) false else (ttsPref?.dualVoiceHindiDialogue ?: false),
            hindiDialogueVoice = ttsPref?.hindiDialogueVoice ?: TtsPreferences.DEFAULT_HINDI_VOICE,
            geminiApiKeys = geminiTtsCredentialStore.getApiKeys(),
            devanagariHinglishAudio = ttsPref?.devanagariHinglishAudio ?: true,
            customPronunciationsJson = ttsPref?.customPronunciationsJson.orEmpty(),
            audioPoolMaxMb = ttsPref?.audioPoolMaxMb ?: TtsPreferences.DEFAULT_AUDIO_POOL_MAX_MB,
            highlightSyncOffsetMs = round((ttsPref?.highlightSyncOffsetSec ?: 0.0f) * 1000f).toLong(),
            studioVoicePolish = ttsPref?.studioVoicePolish ?: true,
        )
    }

    // ---- Bitmap Paging & Progress Persistence ----

    suspend fun removeCurrentBook(): Boolean = withContext(Dispatchers.IO) {
        _isDeleting.value = true
        try {
            _book.value?.let { deleteBookUseCase.invoke(it) }
            _book.value = null
            true
        } catch (e: Exception) {
            Logger.e("PdfReaderViewModel:removeCurrentBook failed", e)
            false
        } finally {
            _isDeleting.value = false
        }
    }

    fun loadInitialPages() {
        if (initialPagesStarted) return
        initialPagesStarted = true
        viewModelScope.launch {
            updateReadingTime()
            onCurrentPageChanged(_initialPage.value)
        }
    }

    fun loadPage(index: Int) {
        if (index < 0 || index >= _pageCount.value) return
        val uri = contentUri ?: return
        val currentPages = _pdfPages.value
        if (index in sharpRenderedPages && index < currentPages.size && currentPages[index] != null) return
        if (pageRenderJobs[index]?.isActive == true) return
        _failedPages.value = _failedPages.value - index

        pageRenderJobs[index] = viewModelScope.launch {
            try {
                val metrics = context.resources.displayMetrics
                val bid = _book.value?.id ?: _pdfId.value
                // 1. Fast lower-res preview pass if no preview exists yet (keep preview layer intact until sharp arrives)
                val existingPreview = _previewPages.value.getOrNull(index)
                if (existingPreview == null) {
                    val preview = pdfBitmapConverter.pdfToBitmap(
                        uri,
                        index,
                        metrics.widthPixels,
                        metrics.heightPixels,
                        qualityScale = 0.85f,
                    )
                    val previewUpdated = _previewPages.value.toMutableList()
                    if (index < previewUpdated.size && previewUpdated[index] == null) {
                        previewUpdated[index] = preview
                        _previewPages.value = previewUpdated
                    }
                    if (index == _initialPage.value && bid > 0L) {
                        PdfInitialPageCache.put(bid, index, preview)
                    }
                }

                // 2. Sharpen to full 2x display resolution while keeping the preview visible underneath
                val sharp = pdfBitmapConverter.pdfToBitmap(
                    uri,
                    index,
                    metrics.widthPixels,
                    metrics.heightPixels,
                    qualityScale = 2.0f,
                )
                val sharpUpdated = _pdfPages.value.toMutableList()
                if (index < sharpUpdated.size) {
                    sharpUpdated[index] = sharp
                    sharpRenderedPages.add(index)
                    _pdfPages.value = sharpUpdated
                }
                if (index == _initialPage.value && bid > 0L) {
                    PdfInitialPageCache.put(bid, index, sharp)
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (e: Exception) {
                com.wxn.reader.util.ErrorReportManager.recordAndMap(
                    context = context,
                    throwable = e,
                    bookFormat = "PDF",
                    modelCalled = "pdf-renderer",
                )
                Logger.e("PdfReaderViewModel::loadPage($index) failed", e)
                _failedPages.value = _failedPages.value + index
            } finally {
                pageRenderJobs.remove(index)
            }
        }
    }

    fun onCurrentPageChanged(currentPage: Int) {
        if (_pageCount.value == 0) return

        val windowStart = (currentPage - CACHE_RADIUS).coerceAtLeast(0)
        val windowEnd = (currentPage + CACHE_RADIUS).coerceAtMost(_pageCount.value - 1)

        val outOfWindowJobs = pageRenderJobs.keys.filter { it < windowStart || it > windowEnd }
        for (idx in outOfWindowJobs) {
            pageRenderJobs.remove(idx)?.cancel()
        }

        val currentList = _pdfPages.value
        val indicesToEvict = mutableListOf<Int>()
        for (i in currentList.indices) {
            if ((i < windowStart || i > windowEnd) && currentList[i] != null) {
                indicesToEvict.add(i)
            }
        }
        if (indicesToEvict.isNotEmpty()) {
            val updated = currentList.toMutableList()
            for (i in indicesToEvict) {
                updated[i] = null
                sharpRenderedPages.remove(i)
            }
            _pdfPages.value = updated
        }

        val currentPreviewList = _previewPages.value
        val previewEvict = mutableListOf<Int>()
        for (i in currentPreviewList.indices) {
            if ((i < windowStart || i > windowEnd) && currentPreviewList[i] != null) {
                previewEvict.add(i)
            }
        }
        if (previewEvict.isNotEmpty()) {
            val updatedPreviews = currentPreviewList.toMutableList()
            for (i in previewEvict) {
                updatedPreviews[i] = null
            }
            _previewPages.value = updatedPreviews
        }

        for (i in windowStart..windowEnd) {
            loadPage(i)
        }
    }

    fun saveReadingProgress(currentPage: Int) {
        if (!hasResolvedInitialPage || _pageCount.value <= 0) return
        viewModelScope.launch {
            _book.value?.let { book ->
                val currentTime = System.currentTimeMillis()
                lastSaveTime = currentTime

                val rawProgression = when {
                    _pageCount.value == 1 -> 100f
                    _pageCount.value > 1 -> {
                        val denom = (_pageCount.value - 1).coerceAtLeast(1)
                        ((currentPage.toFloat() / denom.toFloat()) * 100f).coerceIn(0f, 100f)
                    }
                    else -> 0f
                }
                val newProgression = if (rawProgression <= 0f && book.progress > 0f && currentPage > 0) {
                    book.progress.takeIf { it.isFinite() }?.coerceIn(0f, 100f) ?: 0f
                } else {
                    rawProgression
                }

                val newReadingStatus = if (newProgression >= 99.5f) {
                    ReadingStatus.FINISHED
                } else {
                    ReadingStatus.IN_PROGRESS
                }

                updateReadingTime()

                updatePdfProgressFieldsUseCase(
                    bookId = book.id,
                    locator = currentPage.toString(),
                    progress = newProgression,
                    readingStatus = newReadingStatus,
                    endReadingDate = if (newReadingStatus == ReadingStatus.FINISHED) currentTime else null
                )

                val updatedBook = book.copy(
                    locator = currentPage.toString(),
                    progress = newProgression,
                    readingStatus = newReadingStatus.value,
                    endReadingDate = if (newReadingStatus == ReadingStatus.FINISHED) currentTime else null
                )
                _book.value = updatedBook
            }
        }
    }

    suspend fun updateReadingTime(force: Boolean = false) {
        val currentTime = System.currentTimeMillis()
        if (lastSaveTime != 0L) {
            val sessionDuration = currentTime - lastSaveTime
            if (force || sessionDuration >= 3000) {
                updateBookReadingTime(sessionDuration)
                updateReadingActivity(sessionDuration)
                lastSaveTime = currentTime
            }
        } else {
            lastSaveTime = currentTime
        }
    }

    private suspend fun updateBookReadingTime(sessionDuration: Long) {
        _book.value?.id?.let { bookId ->
            incrementReadingTimeUseCase(bookId, sessionDuration)
        }
    }

    private suspend fun updateReadingActivity(sessionDuration: Long) {
        val currentDate = Calendar.getInstance().apply {
            timeInMillis = System.currentTimeMillis()
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        incrementReadingActivityTimeUseCase.invoke(currentDate, sessionDuration)
    }

    private fun startReadingSession() {
        readingStartTime = System.currentTimeMillis()
        lastSaveTime = readingStartTime
        _book.value?.let { book ->
            if (book.startReadingDate == null) {
                updateBook(book.copy(startReadingDate = readingStartTime))
            }
        }
    }

    private fun updateBook(updatedBook: Book) {
        viewModelScope.launch {
            var updatedBook2 = updatedBook
            if (updatedBook.progress.isFinite() && updatedBook.progress >= 99.5f) {
                updatedBook2 = updatedBook.copy(readingStatus = ReadingStatus.FINISHED.value)
            }
            updateBookUseCase(updatedBook2)
            _book.value = updatedBook2
        }
    }

    override fun onCleared() {
        com.wxn.reader.presentation.bookReader.BookOpenPreWarmer.isReaderActive = false
        super.onCleared()
        pageRenderJobs.values.forEach { it.cancel() }
        pageRenderJobs.clear()
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            pdfBitmapConverter.close()
        }
        _pdfPages.value = emptyList()
        _previewPages.value = emptyList()
        sharpRenderedPages.clear()
        _failedPages.value = emptySet()
    }

    companion object {
        private const val CACHE_RADIUS = 2

        fun formatPdfDisplayTitle(rawTitle: String?, filePath: String?): String {
            val candidate = rawTitle?.trim()?.takeIf { it.isNotBlank() }
                ?: filePath?.substringAfterLast('/')?.substringBefore('?')?.trim().orEmpty()
            if (candidate.isBlank()) return "Document"
            val withoutExt = candidate.replace(Regex("""\.pdf$""", RegexOption.IGNORE_CASE), "").trim()
            val hasHyphenOrUnderscoreFilename =
                (withoutExt.contains('-') || withoutExt.contains('_')) && !withoutExt.contains(' ')
            val cleaned = if (hasHyphenOrUnderscoreFilename) {
                withoutExt.replace(Regex("""[-_]+"""), " ")
            } else {
                withoutExt.replace('_', ' ')
            }.replace(Regex("""\s+"""), " ").trim()
            if (cleaned.isBlank()) return candidate
            return cleaned.split(' ').joinToString(" ") { word ->
                if (word.length <= 1) word.uppercase(Locale.getDefault())
                else if (word.all { it.isLowerCase() }) {
                    word.replaceFirstChar { it.titlecase(Locale.getDefault()) }
                } else {
                    word
                }
            }
        }
    }
}
