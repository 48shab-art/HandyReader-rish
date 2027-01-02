package com.wxn.reader.presentation.mainReader

import android.app.Application
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.runtime.Stable
import androidx.core.graphics.toRect
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.spreada.utils.chinese.ZHConverter
import com.wxn.base.bean.Book
import com.wxn.base.bean.BookChapter
import com.wxn.base.bean.Bookmark
import com.wxn.base.bean.DownloadFileType
import com.wxn.base.bean.Locator
import com.wxn.base.bean.ReaderText
import com.wxn.base.bean.PlayerButtonStyle
import com.wxn.base.bean.TTSEngineType
import com.wxn.base.bean.TtsConfig
import com.wxn.base.bean.TtsFallbackPolicy
import com.wxn.base.bean.TtsHighlightStyle
import com.wxn.base.bean.TtsPlaybackStatus
import com.wxn.base.exception.NotTextFileException
import com.wxn.base.ext.statusBarHeight
import com.wxn.base.ext.toStringColor
import com.wxn.base.ext.sysIsDarkMode
import com.wxn.base.util.BrightnessHelper
import com.wxn.base.util.Coroutines
import com.wxn.base.util.Logger
import com.wxn.base.util.PathUtil
import com.wxn.base.util.ToastUtil
import com.wxn.base.util.launchIO
import com.wxn.base.util.launchMain
import com.wxn.bookparser.BookParserEngine
import com.wxn.bookparser.TextParser
import com.wxn.bookparser.domain.file.BookCacheManager
import com.wxn.bookparser.domain.file.BookMemoryCache
import com.wxn.bookparser.parser.epub.EpubTocParser
import com.wxn.bookparser.parser.txt.TxtCharsetDetector
import com.wxn.bookread.data.model.InfoBarSlots
import com.wxn.bookread.data.model.InfoBarSpec
import com.wxn.bookread.data.model.TextChapter
import com.wxn.bookread.data.model.TextLine
import com.wxn.bookread.data.model.TextPage
import com.wxn.bookread.data.model.config.ConfigReadingProgression
import com.wxn.bookread.data.model.preference.ReadTipPreferences
import com.wxn.bookread.data.model.preference.ReaderPreferences
import com.wxn.bookread.data.model.preference.TranslatorPreferences
import com.wxn.bookread.data.model.preference.TtsPreferences
import com.wxn.bookread.data.model.preference.applyTo
import com.wxn.reader.data.dto.toReaderPreferences
import com.wxn.reader.data.dto.toReaderThemeConfigEntity
import com.wxn.reader.data.dto.differsFrom
import com.wxn.bookread.data.source.local.ReadTipPreferencesUtil
import com.wxn.bookread.data.source.local.ReaderPreferencesUtil
import com.wxn.bookread.data.source.local.TranslatorPrefsUtil
import com.wxn.bookread.data.source.local.TtsPreferencesUtil
import com.wxn.bookread.provider.ChapterProvider
import com.wxn.bookread.ui.PageView
import com.wxn.reader.presentation.mainReader.autoread.AutoReadController
import com.wxn.reader.presentation.mainReader.autoread.AutoReadSessionScrollTracker
import com.wxn.reader.presentation.mainReader.autoread.AutoReadState
import com.wxn.reader.presentation.mainReader.autoread.AutoReadStatus
import com.wxn.reader.presentation.mainReader.autoread.AutoReadViewPolicy
import com.wxn.reader.presentation.mainReader.autoread.FabDockUiState
import com.wxn.reader.BookApplication
import com.wxn.reader.BuildConfig
import com.wxn.reader.R
import com.wxn.reader.data.dto.FileType
import com.wxn.reader.data.dto.PerBookMetaEntity
import com.wxn.reader.data.dto.ReadingStatus
import com.wxn.reader.data.model.AppPreferences
import com.wxn.reader.data.model.DictionaryPreferences
import com.wxn.reader.data.model.TranslatorItem
import com.wxn.reader.data.model.WordResult
import com.wxn.reader.data.source.local.AppPreferencesUtil
import com.wxn.reader.data.source.local.BatteryOptimazePrefsUtil
import com.wxn.reader.data.source.local.DictionaryPrefsUtil
import com.wxn.reader.data.source.local.GuidePrefUtil
import com.wxn.reader.domain.model.AnnotationType
import com.wxn.reader.domain.model.BookAnnotation
import com.wxn.reader.domain.model.LinkedContent
import com.wxn.reader.domain.model.Note
import com.wxn.reader.domain.model.TTSModelData
import com.wxn.reader.domain.repository.TTSModelsRepository
import com.wxn.reader.util.toAndroidBitmap
import com.wxn.reader.domain.use_case.annotations.AddAnnotationUseCase
import com.wxn.reader.domain.use_case.annotations.DeleteAnnotationUseCase
import com.wxn.reader.domain.use_case.annotations.GetAnnotationsUseCase
import com.wxn.reader.domain.use_case.annotations.UpdateAnnotationUseCase
import com.wxn.reader.domain.use_case.bookmarks.AddBookmarkUseCase
import com.wxn.reader.domain.use_case.bookmarks.DeleteBookmarkUseCase
import com.wxn.reader.domain.use_case.bookmarks.GetBookmarksForBookUseCase
import com.wxn.reader.domain.use_case.books.GetBookByIdUseCase
import com.wxn.reader.domain.use_case.books.IncrementReadingTimeUseCase
import com.wxn.reader.domain.use_case.books.DeleteBookUseCase
import com.wxn.reader.domain.use_case.books.UpdateBookUseCase
import com.wxn.reader.domain.use_case.books.UpdateEndReadingDateAndStatusUseCase
import com.wxn.reader.domain.use_case.books.UpdateReadingStatusUseCase
import com.wxn.reader.domain.use_case.books.UpdateStartReadingDateUseCase
import com.wxn.reader.domain.use_case.chapters.BookHelper
import com.wxn.reader.domain.use_case.chapters.ChaptersIndexValidator
import com.wxn.reader.domain.use_case.chapters.GetChaptersByBookIdUserCase
import com.wxn.reader.domain.use_case.chapters.InsertChaptersUserCase
import com.wxn.reader.domain.use_case.chapters.ReplaceChaptersByBookIdUseCase
import com.wxn.reader.domain.use_case.font.FontListItem
import com.wxn.reader.domain.use_case.font.GetFontsUseCase
import com.wxn.reader.domain.use_case.font.ImportFontUseCase
import com.wxn.reader.domain.use_case.search.SearchInBookUseCase
import com.wxn.reader.domain.use_case.search.SearchResultItem
import com.wxn.reader.domain.use_case.search.SearchInBookUseCase.SearchProgress
import com.wxn.reader.domain.repository.TranslateRepository
import com.wxn.reader.domain.repository.DictionaryRepository
import com.wxn.reader.domain.repository.VocabularyRepository
import com.wxn.reader.data.remote.api.Constants
import com.wxn.reader.data.remote.dto.SupportedLanguage
import com.wxn.reader.domain.use_case.notes.AddNoteUseCase
import com.wxn.reader.domain.use_case.notes.DeleteNoteUseCase
import com.wxn.reader.domain.use_case.notes.GetNotesForBookUseCase
import com.wxn.reader.domain.use_case.notes.UpdateNoteUseCase
import com.wxn.reader.domain.use_case.reading_activity.IncrementReadingActivityTimeUseCase
import com.wxn.reader.events.VolumeEventBus
import com.wxn.reader.presentation.bookReader.BookOpenMemoryCache
import com.wxn.reader.presentation.bookReader.BookReaderUiState
import com.wxn.reader.presentation.bookReader.components.modals.ReadUiEditType
import com.wxn.reader.presentation.bookReader.util.TtsPlayerPanelStatus
import com.wxn.reader.presentation.mainReader.helpers.JumpHelper
import com.wxn.reader.service.TtsEngineStatus
import com.wxn.reader.service.TtsState
import com.wxn.reader.ui.theme.stringResource
import com.wxn.reader.util.FileAccessValidator
import com.wxn.reader.util.BatteryOptimizationHelper
import com.wxn.reader.util.ImageUtils
import com.wxn.base.util.LanguageDetector
import com.wxn.reader.util.LanguageInfo
import com.wxn.reader.util.LanguageUtil
import com.wxn.reader.util.DictionaryHelper
import com.wxn.reader.util.EditorialCoverGenerator
import com.wxn.reader.util.MarkdownStudioConverter
import com.wxn.reader.util.TranslatorHelper
import com.wxn.reader.util.tts.BookVoiceMemory
import com.wxn.reader.util.tts.EdgeTtsClient
import com.wxn.reader.util.tts.EdgeVoiceOption
import com.wxn.reader.util.tts.GeminiKeyHealth
import com.wxn.reader.util.tts.GeminiModelCapacity
import com.wxn.reader.util.tts.GeminiTtsClient
import com.wxn.reader.util.tts.GeminiTtsCredentialStore
import com.wxn.reader.util.tts.GeminiVoiceOption
import com.wxn.reader.util.tts.ParagraphHashCacheGuard
import com.wxn.reader.util.tts.PerBookVoiceStore
import com.wxn.reader.util.tts.TtsChunkCache
import com.wxn.reader.util.tts.TtsNavigator
import com.wxn.reader.util.tts.TtsVoiceCatalog
import com.wxn.reader.util.tts.TtsVoicePreviewPlayer
import com.wxn.reader.util.tts.data.Speaker
import com.wxn.reader.util.tts.offline.AudiobookExporter
import com.wxn.reader.util.tts.offline.OfflineChapterDownloadState
import com.wxn.reader.util.tts.offline.OfflineChapterManifest
import com.wxn.reader.util.tts.offline.OfflineTtsDownloadManager
import com.wxn.reader.util.tts.offline.OfflineTtsMode
import com.wxn.reader.util.tts.offline.OfflineTtsRepository
import com.wxn.reader.util.tts.offline.SavedChapterVoiceInfo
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import kotlin.concurrent.Volatile
import kotlin.random.Random
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.wxn.bookread.ext.BitmapExt
import com.wxn.reader.data.source.local.QuoteCardPreferencesUtil
import com.wxn.reader.data.source.local.dao.PerBookMetaDao
import com.wxn.reader.data.source.local.dao.PerBookThemeOverrideDao
import com.wxn.reader.data.source.local.dao.ReaderThemeConfigDao
import com.wxn.reader.data.repository.PerBookConfigRepository
import com.wxn.bookread.data.model.preference.BookColorMode
import com.wxn.bookread.data.model.preference.ReaderThemeMode
import com.wxn.reader.ui.theme.ReaderThemePresets

enum class SearchSheetState { HIDDEN, EXPANDED, MINIMIZED }

enum class TtsPlayerDockStage {
    FULL,
    MINI_PILL,
    CORNER_CIRCLE,
}

data class QuickEditUiState(
    val isVisible: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val bookTitle: String = "",
    val fileExtension: String = "md",
    val initialText: String = "",
    val initialCursorOffset: Int = 0,
    val charsetName: String = "UTF-8",
)

@HiltViewModel
@Stable
class MainReadViewModel @Inject constructor(
    val context: Application,

    private val appPrefsUtil: AppPreferencesUtil,
    private val readerPrefsUtil: ReaderPreferencesUtil,
    private val readerTipPrefsUtil: ReadTipPreferencesUtil,
    private val batteryOptimazePrefsUtil: BatteryOptimazePrefsUtil,
    private val guidePrefUtil: GuidePrefUtil,
    private val translatorPrefsUtil: TranslatorPrefsUtil,
    private val dictionaryPrefsUtil: DictionaryPrefsUtil,

    private val getBookByIdUseCase: GetBookByIdUseCase,
    private val updateBookUseCase: UpdateBookUseCase,

    // 选择性更新 UseCase
    private val updateReadingStatusUseCase: UpdateReadingStatusUseCase,
    private val updateStartReadingDateUseCase: UpdateStartReadingDateUseCase,
    private val updateEndReadingDateAndStatusUseCase: UpdateEndReadingDateAndStatusUseCase,

    private val getAnnotationsUseCase: GetAnnotationsUseCase,
    private val addAnnotationUseCase: AddAnnotationUseCase,
    private val updateAnnotationUseCase: UpdateAnnotationUseCase,
    private val deleteAnnotationUseCase: DeleteAnnotationUseCase,
    private val getNotesForBookUseCase: GetNotesForBookUseCase,
    private val addNotesUseCase: AddNoteUseCase,
    private val updateNoteUseCase: UpdateNoteUseCase,
    private val deleteNoteUseCase: DeleteNoteUseCase,

    private val getBookmarksForBookUseCase: GetBookmarksForBookUseCase,
    private val addBookmarksUseCase: AddBookmarkUseCase,
    private val deleteBookmarkUseCase: DeleteBookmarkUseCase,

    private val getChaptersByBookIdUserCase: GetChaptersByBookIdUserCase,
    private val insertChaptersUserCase: InsertChaptersUserCase,
    private val replaceChaptersByBookIdUseCase: ReplaceChaptersByBookIdUseCase,
    private val incrementReadingTimeUseCase: IncrementReadingTimeUseCase,
    private val incrementReadingActivityTimeUseCase: IncrementReadingActivityTimeUseCase,

    private val getFontsUseCase: GetFontsUseCase,
    private val importFontUseCase: ImportFontUseCase,

    private val textParser: TextParser,
    val pageController: PageViewController,


    val ttsPreferencesUtil: TtsPreferencesUtil,
    val ttsModelsRepository: TTSModelsRepository,
    private val geminiTtsCredentialStore: GeminiTtsCredentialStore,
    private val offlineTtsDownloadManager: OfflineTtsDownloadManager,
    private val offlineTtsRepository: OfflineTtsRepository,
    private val ttsVoicePreviewPlayer: TtsVoicePreviewPlayer,
    private val perBookVoiceStore: PerBookVoiceStore,

    private val translateRepository: TranslateRepository,

    private val dictionaryRepository: DictionaryRepository,

    private val vocabularyRepository: VocabularyRepository,

    private val searchInBookUseCase: SearchInBookUseCase,

    private val deleteBookUseCase: DeleteBookUseCase,

    private val quoteCardPrefsUtil: QuoteCardPreferencesUtil,

    private val readerThemeConfigDao: ReaderThemeConfigDao,

    // ★ v11 per-book 阅读配置(见设计方案 §三)
    private val perBookMetaDao: PerBookMetaDao,
    private val perBookThemeOverrideDao: PerBookThemeOverrideDao,
    private val perBookConfigRepo: PerBookConfigRepository,

    private val reviewPromptManager: com.wxn.reader.domain.ReviewPromptManager,

    // ★ v12 TXT 统一字节偏移方案（plan-txt-unify-byte-offset.md §3.3.4.2 / §3.5.1）：
    // 用于在 replaceChaptersByBookIdUseCase 后回填 BookEntity.txtCharset。
    private val txtBookMetaStore: com.wxn.bookparser.parser.txt.TxtBookMetaStore,
    private val txtCharsetDetector: TxtCharsetDetector,

    savedStateHandle: SavedStateHandle,
) : AndroidViewModel(context), PageViewController.OnClickListener {

    //给连续垂直滚动模式用的
    val pageProvider : ContinuousPageProvider = ContinuousPageProvider(pageController)

    // ==================== 自动阅读（docs/plans/2026-09-05-plan-auto-reading.md v5） ====================

    private val _showAutoReadSheet = MutableStateFlow(false)
    val showAutoReadSheet: StateFlow<Boolean> = _showAutoReadSheet.asStateFlow()

    /** 弹窗"当前页约 N 秒"换算用：当前页字符数（CJK 即字数；西文按字符计，速度语义单调一致） */
    private val _autoReadPageChars = MutableStateFlow(0)
    val autoReadPageChars: StateFlow<Int> = _autoReadPageChars.asStateFlow()

    /** 自动阅读呈现方式（会话内存态，不落盘——v2 裁决）：0=自动滚动, 1=覆盖翻页。
     *  进入时由 [AutoReadViewPolicy.deriveAutoReadMode] 派生初始化；弹窗二选一仅改内存与会话内视图，退出随会话消失。 */
    private val _autoReadMode = MutableStateFlow(1)
    val autoReadMode: StateFlow<Int> = _autoReadMode.asStateFlow()

    /** 会话视图权威值状态机（F2）：恢复基准 + 会话内权威值 + 会话代际号（陈旧协程防护，方案 §4.4）。
     *  VM 是会话内唯一的 scroll 写入方——任何路径（弹窗二选一/ReaderSettings 手动切换）的视图
     *  切换都必须经 [updateScrollType] 钩子推进 tracker。不读 readerPreferences.value：
     *  其经 DataStore 异步发射存在滞后，按旧值判等会漏切/漏恢复（N11/N12）。 */
    private val sessionTracker = AutoReadSessionScrollTracker()

    val autoReadController = AutoReadController(
        scope = viewModelScope,
        speedCharsPerMin = { readerPreferences.value.autoReadSpeed },
        isScrollMode = { readerPreferences.value.scroll == 6 },
        currentPageChars = { pageController.currentPage()?.text?.length ?: 0 },
        commitNextPage = {
            // factory 为 null 仅发生在视图切换销毁窗口（真机验收修订①的切换路径），非书末：
            // 返回 true 跳过本次提交继续运行，待新视图就绪后自然续推；真正的书末由 hasNext() 返回 false
            pageController.pageFactory?.moveToNext(true) ?: true
        },
        isChapterLoading = { pageController.isChapterLoading() },
        onBookEnd = {
            finishAutoReadSession()   //书末自动停止也须恢复手动翻页模式（四轮 N1 统一路径）
            ToastUtil.show(R.string.end_of_book)
        },
        onFrame = { fraction ->
            if (readerPreferences.value.scroll != 6) {
                pageController.autoPageProgressFraction = fraction
                (pageController.callBack as? PageView)?.invalidate()
            }
        },
    )

    val autoReadState: StateFlow<AutoReadState> = autoReadController.state
    val isAutoReadActive: Boolean get() = autoReadController.isActive

    /** 自动阅读 FAB 位置/吸附状态（真机验收第二轮 P2，方案 §3.2，审查 R6/R7）：会话级，存 VM 不存页面 */
    private val _fabDock = MutableStateFlow(FabDockUiState())
    val fabDock: StateFlow<FabDockUiState> = _fabDock.asStateFlow()

    /** 拖拽逐帧上报 / 释放落位、吸附弹出统一走此入口（吸附态 x 渲染期派生，VM 不感知父尺寸） */
    fun updateFabDock(state: FabDockUiState) {
        _fabDock.value = state
    }

    /** E1：进程内去重，保证同一本书在一次进程生命周期内只通知一次"读完"（两条 FINISHED 路径共享）。 */
    private val notifiedBookIds = java.util.Collections.synchronizedSet(HashSet<Long>())

    private val _appPreferences = MutableStateFlow<AppPreferences?>(cachedAppPrefs)
    val appPreferences: StateFlow<AppPreferences?> = _appPreferences.asStateFlow()

    private val _readerPreferences =
        MutableStateFlow<ReaderPreferences>(cachedGlobalReaderPrefs ?: ReaderPreferencesUtil.defaultPreferences)
    val readerPreferences: StateFlow<ReaderPreferences> = _readerPreferences.asStateFlow()

    private val _translatorPrefs = MutableStateFlow<TranslatorPreferences>(TranslatorPrefsUtil.defaultPreferences)
    val translatorPrefs: StateFlow<TranslatorPreferences> = _translatorPrefs.asStateFlow()

    private val _downloadedFonts = MutableStateFlow<List<FontListItem>>(emptyList())
    val downloadedFonts: StateFlow<List<FontListItem>> = _downloadedFonts.asStateFlow()

    private val _uiState = MutableStateFlow<BookReaderUiState>(BookReaderUiState.Loading)
    val uiState: StateFlow<BookReaderUiState> = _uiState.asStateFlow()

    private val _book = MutableStateFlow<Book?>(null)
    val book: StateFlow<Book?> = _book.asStateFlow()

    private val _isDeleting = MutableStateFlow(false)
    val isDeleting: StateFlow<Boolean> = _isDeleting.asStateFlow()

    /**
     * 入口预传的封面，仅供 MainReadScreen 的 BookCover 显示使用。
     * 来源：路由参数 coverImage（本地路径 / content:// / 远程 URL）。
     *
     * 注意：书摘卡片预加载（preloadCoverBitmap）不消费此字段，
     * 它读取的是 _book.value?.coverImage（DB 中解析出的本地封面）。
     * 两者职责分离，不可混用。
     */
    private val _displayCover = MutableStateFlow<String?>(null)
    val displayCover: StateFlow<String?> = _displayCover.asStateFlow()
    private val _displayTitle = MutableStateFlow<String?>(null)
    val displayTitle: StateFlow<String?> = _displayTitle.asStateFlow()

    private val _displayAuthor = MutableStateFlow<String?>(null)
    val displayAuthor: StateFlow<String?> = _displayAuthor.asStateFlow()


    private val _currentBookId = MutableStateFlow<Long?>(null)
    val currentBookId: StateFlow<Long?> = _currentBookId.asStateFlow()

    // ===== ★ v11 per-book 阅读配置（见设计方案 §三.1）=====
    /**
     * 单一 meta 真相源（R2 ❸）：effective 流与 [_perBookMeta] 缓存共享同一上游 Flow。
     * 冷流 → shareIn 转热流，replay=1 让后订阅者立刻拿到当前值。
     * 避免两个独立订阅 emit 顺序不保证导致开关切换瞬间 UI 与生效态闪烁。
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val perBookMetaFlow: Flow<PerBookMetaEntity?> = currentBookId
        .filterNotNull()
        .flatMapLatest { perBookMetaDao.observeByBookId(it) }
        .distinctUntilChanged()
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5000), replay = 1)

    /** 缓存：从同一 [perBookMetaFlow] 喂给 StateFlow，供 isPerBookMode / perBookThemeId 同步读取。 */
    private val _perBookMeta = MutableStateFlow<PerBookMetaEntity?>(null)
    private val isPerBookMode: Boolean get() = _perBookMeta.value?.overrideEnabled == true
    private val perBookThemeId: String? get() = _perBookMeta.value?.selectedThemeId

    /** UI 窄接口（R2 ❽）：不暴露 PerBookMetaEntity，仅暴露开关布尔态。 */
    val isPerBookEnabled: StateFlow<Boolean> = _perBookMeta
        .map { it?.overrideEnabled == true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    /** 首次 OFF→ON 提示（仿 showSearchFabGuide）。null=不显示，true=显示提示。 */
    private val _showPerBookTip = MutableStateFlow<Boolean?>(null)
    val showPerBookTip: StateFlow<Boolean?> = _showPerBookTip.asStateFlow()

    /**
     * effective 流（v12 全量快照模式）：
     * - currentBookId==null（进程恢复期）或 overrideEnabled=false 或 meta==null → 纯全局 DataStore。
     * - overrideEnabled=true + selectedThemeId 非空 →
     *     snapshot[book,theme] 存在 → 用快照的 17 主题字段覆盖 global，保留非主题字段；
     *     snapshot 不存在         → 用该主题 preset 兜底（applyTo），或退回 global。
     *
     * **冻结范围**（P-CORE-1）：17 个主题字段（视觉+排版+对齐）来自 per-book 快照——全局改这些字段
     * **不影响**已开启 per-book 的书（独立冻结）。非主题字段（brightness/keepScreenOn/colorHistory/翻页等）
     * 仍从 global 取，全局改这些字段 per-book 书**跟随**（这些字段不属于主题范畴）。
     *
     * **v12 vs v11**：删除了同主题/异主题基线分支 + overrideWith delta 合并。
     * snapshot 本身已是全量，无需再叠加 delta。preset 兜底分支处理"切到无快照的新主题"场景。
     *
     * **冷启动时序**（R2 ❼）：currentBookId 为 null 时直接走全局 readerPrefsFlow（与原行为一致，
     * 保证冷启动即渲染默认 prefs）；bookId 就绪后由 meta 驱动重算。
     *
     * **渲染层注入**：effective 流的最终值由 [applyReaderPreferences] 推入 `_effectiveOverride`，
     * 渲染层（ChapterProvider 等）通过 `readerPrefsFlow` 透明读取。
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val effectiveReaderPrefsFlow: Flow<ReaderPreferences> = currentBookId
        .flatMapLatest { bookId ->
            if (bookId == null) {
                // 进程恢复期：无 bookId，直接全局（保持原 init collector 的即时代入行为）
                readerPrefsUtil.rawReaderPrefsFlow
            } else {
                // bookId 就绪：直接订阅 meta（不依赖 shareIn 的 perBookMetaFlow，避免 hot flow 时序问题）
                perBookMetaDao.observeByBookId(bookId).distinctUntilChanged().flatMapLatest { meta ->
                    if (meta?.overrideEnabled == true && meta.selectedThemeId != null) {
                        val themeId = meta.selectedThemeId
                        combine(
                            readerPrefsUtil.rawReaderPrefsFlow,
                            perBookThemeOverrideDao.observeByBookIdAndTheme(bookId, themeId).distinctUntilChanged()
                        ) { global, snapshot ->

                            val base = if (snapshot != null) {
                                snapshot.toReaderPreferences(global)
                            } else {
                                ReaderThemePresets.getPresetById(themeId)?.applyTo(global) ?: global
                            }
                            val mode = meta.readerThemeMode?.let {
                                runCatching {
                                    ReaderThemeMode.valueOf(it)
                                }.getOrNull()
                            }
                            if (mode != null) base.copy(readerThemeMode = mode) else base
                        }
                    } else {
                        readerPrefsUtil.rawReaderPrefsFlow
                    }
                }
            }
        }

    /**
     * ★ v12 修复：per-book 模式下 saveSnapshot 的基准 baseline。
     *
     * **Bug 根因**：原 14 处写入分支用 `rawReaderPrefsFlow`（全局值）作基准，但 saveSnapshot 是整行 REPLACE，
     * 全局基准会把 per-book 此前独立冻结的其余 16 字段冲刷成全局值（例如改对齐会重置字体、改字色会重置背景）。
     *
     * **正确基准** = 当前 per-book effective 偏好：
     *   - snapshot 存在 → 读 snapshot（保留 per-book 已冻结的全部 17 字段）
     *   - snapshot 不存在 → preset 兜底（applyTo(global)，保留非主题字段）
     * 与 [effectiveReaderPrefsFlow] 的算式完全一致，保证"读-改-写"基准 = 渲染层实际看到的值。
     *
     * **必须 suspend**：snapshot 来自 Room 查表；global 来自 DataStore。
     * **仅 per-book 分支调用**：调用方已保证 `isPerBookMode && themeId != null`。
     */
    private suspend fun currentEffectivePrefs(bookId: Long, themeId: String): ReaderPreferences {
        val global = readerPrefsUtil.rawReaderPrefsFlow.firstOrNull()
            ?: ReaderPreferencesUtil.defaultPreferences  // 极端：DataStore 尚未就绪，退回默认（与 effective 流兜底一致）
        val snapshot = perBookThemeOverrideDao.getByBookIdAndTheme(bookId, themeId)
        return if (snapshot != null) snapshot.toReaderPreferences(global)
        else com.wxn.reader.ui.theme.ReaderThemePresets.getPresetById(themeId)?.applyTo(global) ?: global
    }

    /**
     * ★ per-book 写操作统一包装（P-CRASH-2）：
     * 14 个 per-book 写函数共用此包装，捕获 Room/DataStore 异常，失败时记录日志 + Toast，
     * 避免异常传播到 CoroutineExceptionHandler 导致崩溃。
     *
     * 绑定 [viewModelScope]（VM 生命周期），保持 Main.immediate dispatcher（UI 相关），
     * 不复用 base/util/Coroutines.kt 的 launchIO/launchMain（那些用 application scope 且无 Toast）。
     */
    private fun launchPerBookWrite(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: Exception) {
                Logger.e("MainReadViewModel::perBookWrite failed: ${e.message}", e)
                ToastUtil.show(R.string.theme_update_failed)
            }
        }
    }

    private var pageControllerOwnerToken: Long = 0L

    //显示总的菜单弹窗
    private val _showMenu = MutableStateFlow<Boolean>(false)
    val showMenu: StateFlow<Boolean> = _showMenu.asStateFlow()

    private val _isDrawerOpen = MutableStateFlow<Boolean>(false)
    val isDrawerOpen: StateFlow<Boolean> = _isDrawerOpen.asStateFlow()

    private val _isShowTextToolbar = MutableStateFlow<Boolean>(false)
    private val _selectionVisibleOnPage = MutableStateFlow<Boolean>(false)
    val showTextToolbar: StateFlow<Boolean> = combine(
        _isShowTextToolbar,
        _selectionVisibleOnPage
    ) { isOpen, isVisible -> isOpen && isVisible }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        false
    )

    /** TextToolbar 触摸激活标志：防止工具栏上的触摸事件穿透到阅读区 pointerInput -- 针对滚动模式 */
    private val _isToolbarTouchActive = MutableStateFlow(false)
    val isToolbarTouchActive: StateFlow<Boolean> = _isToolbarTouchActive.asStateFlow()

    fun setToolbarTouchActive(active: Boolean) {
        _isToolbarTouchActive.value = active
    }
    private val _textToolbarRect = MutableStateFlow<Rect>(Rect(0, 0, 0, 0))
    val textToolbarRect: StateFlow<Rect> = _textToolbarRect.asStateFlow()

    private val _isShowColorSelectionPanel = MutableStateFlow<Boolean>(false)
    val showColorSelectionPanel: StateFlow<Boolean> = _isShowColorSelectionPanel.asStateFlow()

    private val _showReadBgList = MutableStateFlow<Boolean>(false)
    val showReadBgList: StateFlow<Boolean> = _showReadBgList.asStateFlow()

    private fun isMarkdownOrTextBook(book: Book?): Boolean {
        if (book == null) return false
        val ft = FileType.stringToFileType(book.fileType)
        if (ft == FileType.MD || ft == FileType.TXT) return true
        val ext = book.filePath.substringAfterLast('.', "").substringBefore('?').substringBefore('#').lowercase()
        return ext == "md" || ext == "markdown" || ext == "txt"
    }

    private fun computeMdTxtProgression(chapterIndex: Int, pageIndex: Int, pageSize: Int): Double {
        val totalChapters = allChapters.size.coerceAtLeast(1)
        val safeChapter = chapterIndex.coerceIn(0, totalChapters - 1)
        val safePageSize = pageSize.coerceAtLeast(1)
        val safePage = pageIndex.coerceIn(0, safePageSize - 1)
        return if (totalChapters == 1) {
            if (safePageSize <= 1) 0.0 else (safePage.toDouble() / (safePageSize - 1).toDouble()).coerceIn(0.0, 1.0)
        } else {
            val chapterStart = safeChapter.toDouble() / totalChapters.toDouble()
            val chapterSpan = 1.0 / totalChapters.toDouble()
            val inChapter = if (safeChapter == totalChapters - 1 && safePage >= safePageSize - 1) {
                1.0
            } else {
                safePage.toDouble() / safePageSize.toDouble()
            }
            (chapterStart + chapterSpan * inChapter).coerceIn(0.0, 1.0)
        }
    }

    private fun isChapterProgressionValid(
        chapter: TextChapter?,
        chapterIndex: Int,
    ): Boolean {
        if (chapter == null) return false
        if (chapter.totalWordCount <= 0L || chapter.wordCount > chapter.totalWordCount) return false
        if (chapter.chapterProgress !in 0f..1.0f) return false
        if (chapterIndex > 0 && chapter.chapterProgress <= 0f) return false
        return true
    }

    private fun sanitizeProgression(
        raw: Double,
        chapterIndex: Int,
        pageIndex: Int,
        pageSize: Int,
    ): Double {
        val totalChapters = allChapters.size.coerceAtLeast(1)
        val safeChapter = chapterIndex.coerceIn(0, totalChapters - 1)
        val invalidNonLastFinished = totalChapters > 1 && safeChapter < totalChapters - 1 && raw >= 0.995
        val invalidZeroMidBook = safeChapter > 0 && raw <= 0.0
        if (!raw.isFinite() || raw < 0.0 || raw > 1.0001 || invalidNonLastFinished || invalidZeroMidBook) {
            return computeMdTxtProgression(safeChapter, pageIndex, pageSize)
        }
        return raw.coerceIn(0.0, 1.0)
    }

    private fun resolveChapterProgression(
        chapter: TextChapter?,
        rawProgression: Double,
        chapterIndex: Int,
        pageIndex: Int,
        pageSize: Int,
    ): Double {
        if (!isChapterProgressionValid(chapter, chapterIndex)) {
            return computeMdTxtProgression(chapterIndex, pageIndex, pageSize)
        }
        return sanitizeProgression(rawProgression, chapterIndex, pageIndex, pageSize)
    }

    data class BatchChapterDownloadState(
        val isDownloading: Boolean = false,
        val isPaused: Boolean = false,
        val completedCount: Int = 0,
        val totalCount: Int = 0,
    )

    private val _batchDownloadState = MutableStateFlow(BatchChapterDownloadState())
    val batchDownloadState: StateFlow<BatchChapterDownloadState> = _batchDownloadState.asStateFlow()

    val isDownloadsPaused: StateFlow<Boolean>
        get() = offlineTtsDownloadManager.isDownloadsPaused

    private var batchDownloadJob: Job? = null

    private val initElapsedMs = SystemClock.elapsedRealtime()

    private val ttsUiPrefs by lazy {
        context.getSharedPreferences("tts_player_ui_prefs", Context.MODE_PRIVATE)
    }

    private val _autoMinimizeFixedPages = MutableStateFlow(true)
    val autoMinimizeFixedPages: StateFlow<Boolean> = _autoMinimizeFixedPages.asStateFlow()

    private val _ttsPlayerDockStage = MutableStateFlow(TtsPlayerDockStage.FULL)
    val ttsPlayerDockStage: StateFlow<TtsPlayerDockStage> = _ttsPlayerDockStage.asStateFlow()

    private val _isTtsPlayerMinimized = MutableStateFlow(false)
    val isTtsPlayerMinimized: StateFlow<Boolean> = _isTtsPlayerMinimized.asStateFlow()

    fun setTtsPlayerDockStage(stage: TtsPlayerDockStage, persistMinimized: Boolean = true) {
        _ttsPlayerDockStage.value = stage
        val minimized = stage != TtsPlayerDockStage.FULL
        _isTtsPlayerMinimized.value = minimized
        if (persistMinimized) {
            val bookId = _book.value?.id ?: _currentBookId.value ?: 0L
            if (bookId > 0L) {
                ttsUiPrefs.edit().putBoolean("book_minimized_$bookId", minimized).apply()
            }
        }
    }

    fun setTtsPlayerMinimized(minimized: Boolean) {
        setTtsPlayerDockStage(
            stage = if (minimized) TtsPlayerDockStage.MINI_PILL else TtsPlayerDockStage.FULL,
            persistMinimized = true,
        )
    }

    fun setAutoMinimizeFixedPages(enabled: Boolean) {
        _autoMinimizeFixedPages.value = enabled
        ttsUiPrefs.edit().putBoolean("auto_minimize_fixed", enabled).apply()
        if (enabled && _readerPreferences.value.scroll != 6 && _ttsPlayStatus.value.isPlaying) {
            setTtsPlayerDockStage(TtsPlayerDockStage.MINI_PILL, persistMinimized = false)
        }
    }

    private fun syncMinimizeDefaultForCurrentBook() {
        val bookId = _book.value?.id ?: _currentBookId.value ?: 0L
        val isFixedPage = _readerPreferences.value.scroll != 6
        val defaultMin = isFixedPage && _autoMinimizeFixedPages.value
        val minimized = if (bookId > 0L && ttsUiPrefs.contains("book_minimized_$bookId")) {
            ttsUiPrefs.getBoolean("book_minimized_$bookId", defaultMin)
        } else {
            defaultMin
        }
        setTtsPlayerDockStage(
            stage = if (minimized) TtsPlayerDockStage.MINI_PILL else TtsPlayerDockStage.FULL,
            persistMinimized = false,
        )
    }

    fun closeAllReaderMenusForListen() {
        _showMenu.value = false
        _isDrawerOpen.value = false
        _showReaderSettings.value = false
        _showReaderUISettings.value = false
        _showReadBgList.value = false
        _showAutoReadSheet.value = false
        _showTranslatePanel.value = false
        _showTranslatePicker.value = false
        _showDictionaryPanel.value = false
        _showDictionaryPicker.value = false
        _searchSheetState.value = SearchSheetState.HIDDEN
        _chapterTranslationState.update { it.copy(isSheetVisible = false) }
    }

    private fun yieldTtsPlayerForReaderMenu() {
        if (_ttsPanelStatus.value == TtsPlayerPanelStatus.PanelClose) return
        if (_ttsPlayerDockStage.value != TtsPlayerDockStage.FULL) return
        val isActive = _ttsPlayStatus.value.isPlaying ||
            _ttsPlayStatus.value == TtsPlaybackStatus.PENDING_PLAYING ||
            _chapterTranslationState.value.isPlayingTranslatedAudio
        if (isActive) {
            setTtsPlayerDockStage(TtsPlayerDockStage.MINI_PILL, persistMinimized = false)
        } else {
            setTtsPanelStatus(TtsPlayerPanelStatus.PanelClose)
        }
    }

    private val _showProgressBar = MutableStateFlow(false)
    val showProgressBar: StateFlow<Boolean> = _showProgressBar.asStateFlow()

    private val _showReaderSettings = MutableStateFlow<Boolean>(false)
    val showReaderSettings: StateFlow<Boolean> = _showReaderSettings.asStateFlow()

    private val _showReaderUISettings = MutableStateFlow<Boolean>(false)
    val showReaderUISettings: StateFlow<Boolean> = _showReaderUISettings.asStateFlow()

    //
    private val _showNoteDialog = MutableStateFlow<Boolean>(false)
    val showNoteDialog: StateFlow<Boolean> = _showNoteDialog.asStateFlow()

    private val _noteDialogSelectedText = MutableStateFlow<String>("")
    val noteDialogSelectedText: StateFlow<String> = _noteDialogSelectedText.asStateFlow()

    //选中的笔记
    private val _selectedNote = MutableStateFlow<Note?>(null)
    val selectedNote: StateFlow<Note?> = _selectedNote.asStateFlow()

    //笔记列表
    private val _notes = MutableStateFlow<List<Note>>(emptyList())
    val notes: StateFlow<List<Note>> = _notes.asStateFlow()

    //书签列表
    private val _bookmarks = MutableStateFlow<List<Bookmark>>(emptyList())
    val bookmarks: StateFlow<List<Bookmark>> = _bookmarks.asStateFlow()

    //注释列表
    private val _annotations = MutableStateFlow<List<BookAnnotation>>(emptyList())
    val annotations: StateFlow<List<BookAnnotation>> = _annotations.asStateFlow()

    //高亮列表
    private val _highlights = MutableStateFlow<List<BookAnnotation>>(emptyList())
    val highlights: StateFlow<List<BookAnnotation>> = _highlights.asStateFlow()
    //下划线列表
    private val _underlines = MutableStateFlow<List<BookAnnotation>>(emptyList())
    val underlines: StateFlow<List<BookAnnotation>> = _underlines.asStateFlow()

    //选中的注释
    private val _selectedAnnotation = MutableStateFlow<BookAnnotation?>(null)
    val selectedAnnotation: StateFlow<BookAnnotation?> = _selectedAnnotation.asStateFlow()

    var checkedAnnotations: ArrayList<BookAnnotation> = arrayListOf()

    private val _clickedLinkContent = MutableStateFlow<LinkedContent?>(null)
    val clickedLinkContent: StateFlow<LinkedContent?> = _clickedLinkContent.asStateFlow()

    private val _isBookmarked = MutableStateFlow<Boolean>(false)
    val isBookmarked: StateFlow<Boolean> = _isBookmarked.asStateFlow()

    // ==================== 书摘分享卡片状态（扩展，不新建独立 VM） ====================
    private val _quoteCardState = MutableStateFlow(
        com.wxn.reader.presentation.shareQuoteCard.model.QuoteCardUiState()
    )
    val quoteCardState: StateFlow<com.wxn.reader.presentation.shareQuoteCard.model.QuoteCardUiState> =
        _quoteCardState.asStateFlow()

    /** 可取消的渲染任务（防切样式/ dismiss 时的竞态） */
    private var renderJob: kotlinx.coroutines.Job? = null

    /**
     * 一次性快照当前选中文本 + 书籍信息 → [QuoteCardData]。
     *
     * 顺序：先快照（防御性，对齐 showTranslatePanel 范式），再由调用方关闭 toolbar。
     * 后续不响应 book 变化（数据快照，防 U-20 竞态）。
     */
    fun snapshotQuoteData() {
        val currentBook = _book.value
        val rawText = selectedLocator?.text.orEmpty()
        if (rawText.isBlank()) {
            _quoteCardState.value = _quoteCardState.value.copy(
                phase = com.wxn.reader.presentation.shareQuoteCard.model.QuotePhase.ERR_DATA,
                errorCode = com.wxn.reader.presentation.shareQuoteCard.model.QuoteErrorCode.DATA_MISSING
            )
            return
        }
        val chapterIdx = _curChapterIndex.value
        val chapterName = _curChapterName.value
        val denoised = com.wxn.reader.presentation.shareQuoteCard.model.QuoteCardTextProcessor
            .denoise(rawText, chapterName)
        val data = com.wxn.reader.presentation.shareQuoteCard.model.QuoteCardData(
            rawQuoteText = rawText,
            defaultEditableText = denoised,
            bookTitle = currentBook?.title ?: "",
            bookAuthor = currentBook?.author,
            chapterName = chapterName.takeIf { it.isNotBlank() },
            chapterIndex = chapterIdx,
            coverPath = currentBook?.coverImage,
            readingProgress = (_readProgression.value.takeIf { it.isFinite() }?.coerceIn(0.0, 1.0)?.times(100.0) ?: 0.0).toFloat(),
            bookFileType = currentBook?.fileType ?: "",
            createdAt = System.currentTimeMillis()
        )
        // 快照后立即清理选区，防 Surface 叠加后选区手柄穿透（S3）
        selectedLocator = null
        textToolbarOpen(false)
        cancelTextSelected()
        // 恢复持久化 Config + 写入快照数据
        viewModelScope.launch {
            val savedConfig = quoteCardPrefsUtil.configFlow.firstOrNull()
                ?: com.wxn.reader.presentation.shareQuoteCard.model.QuoteCardConfig()
            _quoteCardState.value = _quoteCardState.value.copy(
                data = data,
                config = savedConfig,
                coverBitmap = null,
                phase = com.wxn.reader.presentation.shareQuoteCard.model.QuotePhase.DATA_PREPARE,
                errorCode = null
            )
            // 异步预加载封面 Bitmap（Coil，软件位图）
            preloadCoverBitmap(data.coverPath)
            _quoteCardState.value = _quoteCardState.value.copy(
                phase = com.wxn.reader.presentation.shareQuoteCard.model.QuotePhase.DIALOG_OPEN
            )
        }
    }

    /** 异步预加载封面为软件位图 ImageBitmap（BitmapFactory 天然返回软件位图，无 HwBitmap 问题） */
    private suspend fun preloadCoverBitmap(coverPath: String?) {
        if (coverPath.isNullOrBlank()) return
        runCatching {
            withContext(kotlinx.coroutines.Dispatchers.IO) {
                val bitmap = BitmapExt.loadCoverBitmap(context, coverPath)
                if (bitmap != null) {
                    _quoteCardState.value = _quoteCardState.value.copy(
                        coverBitmap = bitmap.asImageBitmap()
                    )
                }
            }
        }.onFailure {
            Logger.w("MainReadViewModel::preloadCoverBitmap failed: $it")
            _quoteCardState.value = _quoteCardState.value.copy(
                errorCode = com.wxn.reader.presentation.shareQuoteCard.model.QuoteErrorCode.COVER_LOAD_FAIL
            )
        }
    }

    fun updateQuoteCardConfig(config: com.wxn.reader.presentation.shareQuoteCard.model.QuoteCardConfig) {
        _quoteCardState.value = _quoteCardState.value.copy(config = config)
        viewModelScope.launch {
            quoteCardPrefsUtil.saveConfig(config)
        }
    }

    fun setQuoteCardPhase(phase: com.wxn.reader.presentation.shareQuoteCard.model.QuotePhase) {
        _quoteCardState.value = _quoteCardState.value.copy(phase = phase)
    }

    fun setQuoteCardError(errorCode: com.wxn.reader.presentation.shareQuoteCard.model.QuoteErrorCode?) {
        _quoteCardState.value = _quoteCardState.value.copy(
            errorCode = errorCode,
            phase = if (errorCode != null && errorCode.isSevere) {
                when (errorCode) {
                    com.wxn.reader.presentation.shareQuoteCard.model.QuoteErrorCode.RENDER_OOM,
                    com.wxn.reader.presentation.shareQuoteCard.model.QuoteErrorCode.RENDER_TIMEOUT ->
                        com.wxn.reader.presentation.shareQuoteCard.model.QuotePhase.ERR_RENDER
                    else -> _quoteCardState.value.phase
                }
            } else _quoteCardState.value.phase
        )
    }

    fun setRenderJob(job: kotlinx.coroutines.Job?) {
        renderJob = job
    }

    /**
     * 渲染卡片并分享（系统 chooser）。
     * 守卫：RENDERING 中 → Snackbar；文本空 → 错误；文本过短 → 错误。
     */
    fun renderAndShare() {
        val state = _quoteCardState.value
        if (state.phase == com.wxn.reader.presentation.shareQuoteCard.model.QuotePhase.RENDERING) return
        val data = state.data ?: return
        val quoteText = data.defaultEditableText
        if (quoteText.isBlank()) {
            setQuoteCardError(com.wxn.reader.presentation.shareQuoteCard.model.QuoteErrorCode.QUOTE_EDIT_EMPTY)
            return
        }
        if (com.wxn.reader.presentation.shareQuoteCard.model.QuoteCardTextProcessor.isTooShort(quoteText)) {
            setQuoteCardError(com.wxn.reader.presentation.shareQuoteCard.model.QuoteErrorCode.TEXT_TOO_SHORT)
            return
        }
        cancelRenderJob()
        renderJob = viewModelScope.launch {
            _quoteCardState.value = _quoteCardState.value.copy(phase = com.wxn.reader.presentation.shareQuoteCard.model.QuotePhase.RENDERING, errorCode = null)
            delay(50)  // R6 Loading 文字先绘制一帧
            try {
                val width = state.config.ratio.width
                val height = state.config.ratio.height
                val fontFamily = resolveFontFamilyForCard(data)
                val activity = BookApplication.app.topActivity
                if (activity == null) {
                    setQuoteCardError(com.wxn.reader.presentation.shareQuoteCard.model.QuoteErrorCode.RENDER_TIMEOUT)
                    _quoteCardState.value = _quoteCardState.value.copy(phase = com.wxn.reader.presentation.shareQuoteCard.model.QuotePhase.DIALOG_OPEN)
                    return@launch
                }
                val bitmap = com.wxn.reader.util.QuoteCardCapture.capture(
                    context = activity,
                    data = data,
                    editableText = quoteText,
                    config = state.config,
                    coverBitmap = state.coverBitmap,
                    fontFamily = fontFamily,
                    width = width,
                    height = height
                )
                if (bitmap == null) {
                    setQuoteCardError(com.wxn.reader.presentation.shareQuoteCard.model.QuoteErrorCode.RENDER_TIMEOUT)
                    _quoteCardState.value = _quoteCardState.value.copy(phase = com.wxn.reader.presentation.shareQuoteCard.model.QuotePhase.DIALOG_OPEN)
                    return@launch
                }
                val androidBitmap = bitmap.toAndroidBitmap()
                try {
                    val uri = com.wxn.reader.util.ShareQuoteCardUtil.saveBitmapToCacheUri(context, androidBitmap)
                    if (uri == null) {
                        setQuoteCardError(com.wxn.reader.presentation.shareQuoteCard.model.QuoteErrorCode.RENDER_OOM)
                        _quoteCardState.value = _quoteCardState.value.copy(phase = com.wxn.reader.presentation.shareQuoteCard.model.QuotePhase.DIALOG_OPEN)
                        return@launch
                    }
                    val caption = com.wxn.reader.util.ShareQuoteCardUtil.buildShareCaption(data, quoteText)
                    try {
                        com.wxn.reader.util.ShareQuoteCardUtil.shareImage(context, uri, caption, context.getString(com.wxn.reader.R.string.share))
                    } catch (e: android.content.ActivityNotFoundException) {
                        // 真正无可接收分享的 App
                        setQuoteCardError(com.wxn.reader.presentation.shareQuoteCard.model.QuoteErrorCode.NO_SHARE_TARGET)
                    } catch (e: Exception) {
                        // 其他异常（FLAG/URI 权限等），log 区分根因，用户面统一提示
                        com.wxn.base.util.Logger.w("MainReadViewModel::renderAndShare shareImage failed: ${e.message}")
                        setQuoteCardError(com.wxn.reader.presentation.shareQuoteCard.model.QuoteErrorCode.NO_SHARE_TARGET)
                    }
                    _quoteCardState.value = _quoteCardState.value.copy(phase = com.wxn.reader.presentation.shareQuoteCard.model.QuotePhase.SHARE_CHOOSER)
                } finally {
                    // 渲染临时图写完即可回收（saveBitmapToCacheUri 已拷贝到文件）
                    if (!androidBitmap.isRecycled) androidBitmap.recycle()
                }
            } catch (e: OutOfMemoryError) {
                setQuoteCardError(com.wxn.reader.presentation.shareQuoteCard.model.QuoteErrorCode.RENDER_OOM)
                _quoteCardState.value = _quoteCardState.value.copy(phase = com.wxn.reader.presentation.shareQuoteCard.model.QuotePhase.DIALOG_OPEN)
            } catch (e: Exception) {
                com.wxn.base.util.Logger.w("MainReadViewModel::renderAndShare failed: ${e.message}")
                setQuoteCardError(com.wxn.reader.presentation.shareQuoteCard.model.QuoteErrorCode.DATA_MISSING)
                _quoteCardState.value = _quoteCardState.value.copy(phase = com.wxn.reader.presentation.shareQuoteCard.model.QuotePhase.DIALOG_OPEN)
            }
        }
    }

    /**
     * 渲染卡片并保存到系统相册。
     */
    fun renderAndSave() {
        val state = _quoteCardState.value
        if (state.phase == com.wxn.reader.presentation.shareQuoteCard.model.QuotePhase.RENDERING) return
        val data = state.data ?: return
        val quoteText = data.defaultEditableText
        if (quoteText.isBlank()) {
            setQuoteCardError(com.wxn.reader.presentation.shareQuoteCard.model.QuoteErrorCode.QUOTE_EDIT_EMPTY)
            return
        }
        if (com.wxn.reader.presentation.shareQuoteCard.model.QuoteCardTextProcessor.isTooShort(quoteText)) {
            setQuoteCardError(com.wxn.reader.presentation.shareQuoteCard.model.QuoteErrorCode.TEXT_TOO_SHORT)
            return
        }
        cancelRenderJob()
        renderJob = viewModelScope.launch {
            _quoteCardState.value = _quoteCardState.value.copy(phase = com.wxn.reader.presentation.shareQuoteCard.model.QuotePhase.RENDERING, errorCode = null)
            delay(50)
            try {
                val width = state.config.ratio.width
                val height = state.config.ratio.height
                val fontFamily = resolveFontFamilyForCard(data)
                val activity = BookApplication.app.topActivity
                if (activity == null) {
                    setQuoteCardError(com.wxn.reader.presentation.shareQuoteCard.model.QuoteErrorCode.RENDER_TIMEOUT)
                    _quoteCardState.value = _quoteCardState.value.copy(phase = com.wxn.reader.presentation.shareQuoteCard.model.QuotePhase.DIALOG_OPEN)
                    return@launch
                }
                val bitmap = com.wxn.reader.util.QuoteCardCapture.capture(
                    context = activity,
                    data = data,
                    editableText = quoteText,
                    config = state.config,
                    coverBitmap = state.coverBitmap,
                    fontFamily = fontFamily,
                    width = width,
                    height = height
                )
                if (bitmap == null) {
                    setQuoteCardError(com.wxn.reader.presentation.shareQuoteCard.model.QuoteErrorCode.RENDER_TIMEOUT)
                    _quoteCardState.value = _quoteCardState.value.copy(phase = com.wxn.reader.presentation.shareQuoteCard.model.QuotePhase.DIALOG_OPEN)
                    return@launch
                }
                val androidBitmap = bitmap.toAndroidBitmap()
                try {
                    val success = com.wxn.reader.util.ShareQuoteCardUtil.saveToGallery(context, androidBitmap)
                    if (success) {
                        _quoteCardState.value = _quoteCardState.value.copy(phase = com.wxn.reader.presentation.shareQuoteCard.model.QuotePhase.SAVED)
                    } else {
                        setQuoteCardError(com.wxn.reader.presentation.shareQuoteCard.model.QuoteErrorCode.GALLERY_IO)
                        _quoteCardState.value = _quoteCardState.value.copy(phase = com.wxn.reader.presentation.shareQuoteCard.model.QuotePhase.DIALOG_OPEN)
                    }
                } finally {
                    // 保存完即可回收临时渲染图
                    if (!androidBitmap.isRecycled) androidBitmap.recycle()
                }
            } catch (e: OutOfMemoryError) {
                setQuoteCardError(com.wxn.reader.presentation.shareQuoteCard.model.QuoteErrorCode.RENDER_OOM)
                _quoteCardState.value = _quoteCardState.value.copy(phase = com.wxn.reader.presentation.shareQuoteCard.model.QuotePhase.DIALOG_OPEN)
            } catch (e: Exception) {
                com.wxn.base.util.Logger.w("MainReadViewModel::renderAndSave failed: ${e.message}")
                setQuoteCardError(com.wxn.reader.presentation.shareQuoteCard.model.QuoteErrorCode.GALLERY_IO)
                _quoteCardState.value = _quoteCardState.value.copy(phase = com.wxn.reader.presentation.shareQuoteCard.model.QuotePhase.DIALOG_OPEN)
            }
        }
    }

    /** 解析当前阅读字体为卡片用的 FontFamily */
    private fun resolveFontFamilyForCard(data: com.wxn.reader.presentation.shareQuoteCard.model.QuoteCardData): androidx.compose.ui.text.font.FontFamily? {
        if (data.bookFileType.isEmpty()) return null
        val prefs = _readerPreferences.value
        val typeface = com.wxn.reader.util.ShareQuoteCardUtil.resolveTypeface(
            context, prefs.font, prefs.fontVariant
        )
        return androidx.compose.ui.text.font.FontFamily(typeface)
    }

    fun cancelRenderJob() {
        renderJob?.cancel()
        renderJob = null
    }

    /**
     * Dialog dismiss 时调用：置 null + recycle 旧 coverBitmap。
     * 调用时机由 ReaderView 保证——exit 动画结束 + delay(280ms) 后调用，Composable 已 unmount，
     * 此时 recycle 安全（无 Composable 引用）。
     */
    fun clearQuoteCardBitmaps() {
        cancelRenderJob()
        val oldCover = _quoteCardState.value.coverBitmap
        _quoteCardState.value = _quoteCardState.value.copy(
            coverBitmap = null,
            phase = com.wxn.reader.presentation.shareQuoteCard.model.QuotePhase.IDLE
        )
        oldCover?.asAndroidBitmap()?.takeIf { !it.isRecycled }?.recycle()
    }

    /**
     * 分享 chooser 关闭后（onResume）重置 phase，避免按钮永久 disabled（S2）。
     * 仅当停留在 SHARE_CHOOSER 时才重置。
     */
    fun resetPhaseIfSharing() {
        if (_quoteCardState.value.phase == com.wxn.reader.presentation.shareQuoteCard.model.QuotePhase.SHARE_CHOOSER) {
            _quoteCardState.value = _quoteCardState.value.copy(
                phase = com.wxn.reader.presentation.shareQuoteCard.model.QuotePhase.DIALOG_OPEN
            )
        }
    }

    // ==================== 书摘分享卡片状态 END ====================

    //翻译面板状态
    private val _showTranslatePanel = MutableStateFlow(false)
    val showTranslatePanel: StateFlow<Boolean> = _showTranslatePanel.asStateFlow()

    private val _translateSelectedText = MutableStateFlow("")
    val translateSelectedText: StateFlow<String> = _translateSelectedText.asStateFlow()

    private val _targetLang = MutableStateFlow("")
    val targetLang: StateFlow<String> = _targetLang.asStateFlow()

    private val _translatedText = MutableStateFlow<String?>(null)
    val translatedText: StateFlow<String?> = _translatedText.asStateFlow()

    private val _supportedLanguages = MutableStateFlow<List<SupportedLanguage>>(emptyList())
    val supportedLanguages: StateFlow<List<SupportedLanguage>> = _supportedLanguages.asStateFlow()



    /***
     * 翻译状态：
     * IDEL状态 0
     * 翻译中  1
     * 翻译成功 2
     * 翻译错误 3
     */
    enum class TranslateStatus{
        IDEL,
        TRANSLATING,
        TRANSLATED,
        ERROR
    }

    data class TranslatedChapterBlock(
        val chapterIndex: Int,
        val chapterTitle: String,
        val targetLang: String,
        val originalParagraphs: List<String>,
        val translatedParagraphs: List<String>,
        val isTranslated: Boolean,
        val isPrefetching: Boolean = false,
        val cachedTranslation: com.wxn.reader.util.translation.CachedTranslation? = null,
    )

    data class ChapterTranslationUiState(
        val isSheetVisible: Boolean = false,
        val targetLang: String = "hi",
        val engine: com.wxn.reader.util.translation.TranslationEngine = com.wxn.reader.util.translation.TranslationEngine.SMART_AI,
        val displayMode: com.wxn.reader.util.translation.TranslationDisplayMode = com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL,
        val bilingualAudioMode: com.wxn.reader.util.translation.BilingualAudioMode = com.wxn.reader.util.translation.BilingualAudioMode.TRANSLATED_ONLY,
        val hindiStyle: com.wxn.reader.util.translation.HindiTranslationStyle = com.wxn.reader.util.translation.HindiTranslationStyle.NATURAL_MIXED,
        val skipFootnotesInAudio: Boolean = true,
        val isTranslating: Boolean = false,
        val statusMessage: String? = null,
        val errorMessage: String? = null,
        val cachedTranslation: com.wxn.reader.util.translation.CachedTranslation? = null,
        val isPlayingTranslatedAudio: Boolean = false,
        val activeChapterIndex: Int = 0,
        val chapterWindow: List<TranslatedChapterBlock> = emptyList(),
        val pendingReadyChapterIndex: Int? = null,
        val pendingReadyLangName: String? = null,
        val jumpToChapterSeq: Long = 0L,
        val jumpToChapterIndex: Int? = null,
    )

    private val _chapterTranslationState = MutableStateFlow(ChapterTranslationUiState())
    val chapterTranslationState: StateFlow<ChapterTranslationUiState> = _chapterTranslationState.asStateFlow()

    private var chapterTranslateJob: Job? = null
    private var translatedAudioJob: Job? = null
    private var prefetchChapterJob: Job? = null
    private var prefetchTargetChapterIndex: Int? = null
    private var windowLoadJob: Job? = null
    private val pendingReadyByChapter = java.util.concurrent.ConcurrentHashMap<Int, com.wxn.reader.util.translation.CachedTranslation>()
    private var translatedJumpSeqCounter = 0L

    private val _translateStatus = MutableStateFlow(TranslateStatus.IDEL)
    val translateStatus: StateFlow<TranslateStatus> = _translateStatus.asStateFlow()

    private var _isLoadingLanguages = false

    private val _showTranslatePicker = MutableStateFlow(false)
    val showTranslatePicker: StateFlow<Boolean> = _showTranslatePicker.asStateFlow()

    private val _translatorItems = MutableStateFlow<List<TranslatorItem>>(emptyList())
    val translatorItems: StateFlow<List<TranslatorItem>> = _translatorItems.asStateFlow()

    enum class DictionaryStatus { IDLE, LOADING, SUCCESS, NOT_FOUND, ERROR }

    data class DictionaryHistoryEntry(
        val word: String,
        val lang: String
    )

    private val _showDictionaryPanel = MutableStateFlow(false)
    val showDictionaryPanel: StateFlow<Boolean> = _showDictionaryPanel.asStateFlow()

    private val _dictionaryResult = MutableStateFlow<WordResult?>(null)
    val dictionaryResult: StateFlow<WordResult?> = _dictionaryResult.asStateFlow()

    private val _dictionaryStatus = MutableStateFlow(DictionaryStatus.IDLE)
    val dictionaryStatus: StateFlow<DictionaryStatus> = _dictionaryStatus.asStateFlow()

    private val _dictionaryPrefs = MutableStateFlow(DictionaryPreferences())
    val dictionaryPrefs: StateFlow<DictionaryPreferences> = _dictionaryPrefs.asStateFlow()
    private val preferredDictLang: String? get() = _dictionaryPrefs.value.lastDictLang.ifBlank { null }

    private val _showDictionaryPicker = MutableStateFlow(false)
    val showDictionaryPicker: StateFlow<Boolean> = _showDictionaryPicker.asStateFlow()

    private val _dictionaryItems = MutableStateFlow<List<TranslatorItem>>(emptyList())
    val dictionaryItems: StateFlow<List<TranslatorItem>> = _dictionaryItems.asStateFlow()


    private val _brightness = MutableStateFlow(0.5f)
    val brightness : StateFlow<Float> = _brightness.asStateFlow()

    private var lastSyncedBrightness: Float = 0.0f
    private var lastSyncedBrightnessSet: Boolean = false
    @Volatile
    private var isBrightnessCommitting: Boolean = false

    // Q-06 防重入：主题切换期间忽略新的切换请求，避免快速连点导致 Room 存档污染。
    @Volatile
    private var isThemeSwitching: Boolean = false

    // * 号标识：被用户微调过的主题 id 集合（字段级判定：值偏离预设才算微调，非"Room 有存档"）。
    //
    // 写者职责分离（避免双写者竞态）：
    // - 【活跃主题】由 readerPrefsFlow 收集器（见 init）实时派生：用户改设置→出现 / 拖回预设→消失 / reset 后消失。
    // - 【非活跃主题】由 [refreshModifiedThemeIds] 用 Room 存档比对预设维护：切换走时 saveCurrent 写入存档，
    //   值等于预设的行会被 differsFrom 过滤。
    // 两条路径各管一半，永不交叉。UI 面板打开/切换/重置后主动调 [refreshModifiedThemeIds] 同步非活跃部分。
    private val _modifiedThemeIds = MutableStateFlow<Set<String>>(emptySet())
    val modifiedThemeIds: StateFlow<Set<String>> = _modifiedThemeIds.asStateFlow()

    private val _dictionaryLang = MutableStateFlow("en")
    val dictionaryLang: StateFlow<String> = _dictionaryLang.asStateFlow()

    private val _dictionaryWord = MutableStateFlow("")
    val dictionaryWord: StateFlow<String> = _dictionaryWord.asStateFlow()

    private var lookupJob: Job? = null
    private val lookupRequestId = AtomicLong(0L)

    private var translateJob: Job? = null
    private val translateRequestId = AtomicLong(0L)

    private var historyList = mutableListOf<DictionaryHistoryEntry>()
    private var historyIndex = -1

    private val _canGoBack = MutableStateFlow(false)
    val canGoBack: StateFlow<Boolean> = _canGoBack.asStateFlow()

    private val _canGoForward = MutableStateFlow(false)
    val canGoForward: StateFlow<Boolean> = _canGoForward.asStateFlow()

    private var currentDayStartTime = 0L

    private var isReadingSessionActive = false
    private var lastLocatorChangeTime = 0L

    private var allChapters = arrayListOf<BookChapter>()

    @Volatile
    private var cachedChaptersSnapshot: List<BookChapter> = emptyList()

    @Volatile
    private var chapterByIndexCache: Map<Int, BookChapter> = emptyMap()

    @Volatile
    private var chapterPosByIndexCache: Map<Int, Int> = emptyMap()

    private fun replaceAllChapters(chapters: List<BookChapter>) {
        allChapters.clear()
        if (chapters.isNotEmpty()) {
            allChapters.addAll(chapters)
        }
        if (chapters.isEmpty()) {
            cachedChaptersSnapshot = emptyList()
            chapterByIndexCache = emptyMap()
            chapterPosByIndexCache = emptyMap()
            return
        }
        val snapshot = ArrayList(chapters)
        val byIdx = HashMap<Int, BookChapter>(snapshot.size * 2)
        val posByIdx = HashMap<Int, Int>(snapshot.size * 2)
        for (i in 0 until snapshot.size) {
            val ch = snapshot[i]
            byIdx[ch.chapterIndex] = ch
            posByIdx[ch.chapterIndex] = i
        }
        cachedChaptersSnapshot = snapshot
        chapterByIndexCache = byIdx
        chapterPosByIndexCache = posByIdx
    }

    private suspend fun maybeEnrichEpubChaptersOnIo(
        bookId: Long,
        bookUri: String?,
        chapters: List<BookChapter>,
    ): List<BookChapter>? {
        if (bookId <= 0L || bookUri.isNullOrBlank() || chapters.isEmpty()) return null
        val lowerUri = bookUri.substringBefore('?').substringBefore('#').lowercase()
        val isEpub = lowerUri.endsWith(".epub") ||
            _book.value?.fileType?.equals("epub", ignoreCase = true) == true
        if (!isEpub) return null
        val rawPath = runCatching {
            com.wxn.bookparser.domain.file.CachedFileCompat
                .fromUri(context, Uri.parse(bookUri))
                .rawFile?.absolutePath
        }.getOrNull() ?: return null
        val enriched = EpubTocParser.enrichChaptersIfNeeded(rawPath, bookId, chapters) ?: return null
        if (enriched.size < chapters.size) return null
        for (i in chapters.indices) {
            val origUrl = chapters[i].chapterUrl
            if (!origUrl.isNullOrBlank() && enriched[i].chapterUrl != origUrl) {
                Logger.w("maybeEnrichEpubChaptersOnIo: refused chapterUrl rewrite at idx=$i for bookId=$bookId")
                return null
            }
        }
        runCatching { replaceChaptersByBookIdUseCase(bookId, enriched) }
        return enriched
    }

    val _showOutChapters = MutableStateFlow<List<BookChapter>>(emptyList())

    val showOutChapters : StateFlow<List<BookChapter>> = _showOutChapters.asStateFlow()

    private val _readProgression = MutableStateFlow<Double>(0.0)
    val readProgression: StateFlow<Double> = _readProgression.asStateFlow()

    private val _curChapterIndex = MutableStateFlow<Int>(0)
    val curChapterIndex: StateFlow<Int> = _curChapterIndex.asStateFlow()

    private val _curChapterName = MutableStateFlow<String>("")
    val curChapterName: StateFlow<String> = _curChapterName.asStateFlow()

    // ==== 阅读信息条（ReadTip，全局配置，不参与 per-book 覆盖）====
    private val _readTipPreferences = MutableStateFlow<ReadTipPreferences?>(cachedReadTipPrefs)
    val readTipPreferences: StateFlow<ReadTipPreferences?> = _readTipPreferences.asStateFlow()

    /** 翻页模式页码状态：index 为 0 基（展示时 +1）；滚动模式不消费该状态（页码槽降级为总进度） */
    data class InfoBarPage(val index0Based: Int, val pageSize: Int)
    private val _infoBarPage = MutableStateFlow<InfoBarPage?>(null)
    val infoBarPage: StateFlow<InfoBarPage?> = _infoBarPage.asStateFlow()

    /** 滚动模式最近一次页码缓存：refreshInfoBarPage 在滚动模式下重放（见其注释） */
    private var lastScrollInfoBarPage: InfoBarPage? = null

    @Volatile
    private var lastAppliedInfoBarReserve = 0

    private val _outHref = MutableStateFlow<String>("")
    val outHref: StateFlow<String> = _outHref.asStateFlow()
    private val _showOutHrefDialog = MutableStateFlow(false)
    val showOutHrefDialog: StateFlow<Boolean> = _showOutHrefDialog.asStateFlow()

    //tts
    //tts  面板控制, 0-关闭,
    // 1-打开显示主播放控制;
    // 2-显示TTS设置;
    // 3-显示语言选择界面;
    // 4-显示引擎切换选择界面;
    // 5-显示模型切换选择界面;
    // 6-显示语音切换选择界面
    private val _ttsPanelStatus = MutableStateFlow(TtsPlayerPanelStatus.PanelClose)
    val ttsPanelStatus: StateFlow<TtsPlayerPanelStatus> = _ttsPanelStatus.asStateFlow()

    //tts
    private val _enableTts = MutableStateFlow(false)
    val enableTts: StateFlow<Boolean> = _enableTts.asStateFlow()

    private val _ttsPlayStatus = MutableStateFlow(TtsPlaybackStatus.IDLE)
    val ttsPlayStatus: StateFlow<TtsPlaybackStatus> = _ttsPlayStatus.asStateFlow()

    private val _ttsSpeed = MutableStateFlow(1.0f)
    val ttsSpeed: StateFlow<Float> = _ttsSpeed.asStateFlow()

    private val _showTimerExpired = MutableStateFlow(false)
    val showTimerExpired: StateFlow<Boolean> = _showTimerExpired.asStateFlow()

    private val _ttsPitch = MutableStateFlow(1.0f)
    val ttsPitch: StateFlow<Float> = _ttsPitch.asStateFlow()

    private val _ttsLanguage = MutableStateFlow(LanguageUtil.languageMaps[1])
    val ttsLanguage: StateFlow<LanguageInfo?> = _ttsLanguage.asStateFlow()

    private val _ttsPrefs = MutableStateFlow<TtsPreferences?>(null)
    val ttsPrefs: StateFlow<TtsPreferences?> = _ttsPrefs.asStateFlow()

    private val _ttsPlayTimes = MutableStateFlow(0.0f)
    val ttsPlayTimes: StateFlow<Float> = _ttsPlayTimes.asStateFlow()

    val geminiApiKey: StateFlow<String> = geminiTtsCredentialStore.apiKeyFlow
    val geminiBucketHealth: StateFlow<Map<Pair<String, String>, GeminiKeyHealth>> =
        geminiTtsCredentialStore.bucketHealthFlow
    val geminiModelCapacity: StateFlow<Map<String, GeminiModelCapacity>> =
        geminiTtsCredentialStore.modelCapacityFlow
    val regionalGeminiVoices: StateFlow<List<GeminiVoiceOption>> = TtsVoiceCatalog.regionalGeminiVoicesFlow
    val playingPreviewVoiceId: StateFlow<String?> = ttsVoicePreviewPlayer.playingVoiceId
    val loadingPreviewVoiceId: StateFlow<String?> = ttsVoicePreviewPlayer.loadingVoiceId
    val previewError: StateFlow<String?> = ttsVoicePreviewPlayer.previewError
    val availablePreviewKeys: StateFlow<Set<String>> = ttsVoicePreviewPlayer.availablePreviewKeys
    val ttsState: StateFlow<TtsState> = pageController.ttsStateHolder.state

    data class TtsErrorBanner(
        val message: String,
        val isApiKeyMissing: Boolean = false,
        val isOffline: Boolean = false,
    )

    private val _ttsErrorBanner = MutableStateFlow<TtsErrorBanner?>(null)
    val ttsErrorBanner: StateFlow<TtsErrorBanner?> = _ttsErrorBanner.asStateFlow()

    private val _showSoftNotifPrompt = MutableStateFlow(false)
    val showSoftNotifPrompt: StateFlow<Boolean> = _showSoftNotifPrompt.asStateFlow()

    private val _showClickAreaMode = MutableStateFlow(-1)
    val showClickAreaMode: StateFlow<Int> = _showClickAreaMode.asStateFlow()

    private val _leftHandMode = MutableStateFlow(false)
    val leftHandMode: StateFlow<Boolean> = _leftHandMode.asStateFlow()

    // 阅读引导页显示状态
    private val _showReaderGuide = MutableStateFlow(false)
    val showReaderGuide: StateFlow<Boolean> = _showReaderGuide.asStateFlow()

    private val _localTTSModels = MutableStateFlow<List<TTSModelData>>(emptyList())
    val localTTSModels: StateFlow<List<TTSModelData>> = _localTTSModels.asStateFlow()

    private val _currentSpeakers = MutableStateFlow<List<Speaker>>(emptyList())
    val currentSpeakers: StateFlow<List<Speaker>> = _currentSpeakers.asStateFlow()

    private val _showBatteryOptimizationDialog = MutableStateFlow(false)
    val showBatteryOptimizationDialog: StateFlow<Boolean> = _showBatteryOptimizationDialog.asStateFlow()

    private var _editingColorType = MutableStateFlow(ReadUiEditType.ColorType_BACKGROUND)
    val editingType: StateFlow<ReadUiEditType> = _editingColorType.asStateFlow()

    private val _showFontName = MutableStateFlow<String>("")
    val showFontName: StateFlow<String> = _showFontName.asStateFlow()

    private val _showHeadingFontName = MutableStateFlow<String>("")
    val showHeadingFontName: StateFlow<String> = _showHeadingFontName.asStateFlow()

    private val _searchSheetState = MutableStateFlow(SearchSheetState.HIDDEN)
    val searchSheetState: StateFlow<SearchSheetState> = _searchSheetState.asStateFlow()

    private val _showSearchFabGuide = MutableStateFlow(false)
    val showSearchFabGuide: StateFlow<Boolean> = _showSearchFabGuide.asStateFlow()

    /** 自动阅读 FAB 首次引导（第二轮 P3）：初值由偏好决定；隐藏仅经 dismissAutoReadFabGuide（用户处置） */
    private val _showAutoReadFabGuide = MutableStateFlow(false)
    val showAutoReadFabGuide: StateFlow<Boolean> = _showAutoReadFabGuide.asStateFlow()

    private val _quickEditState = MutableStateFlow(QuickEditUiState())
    val quickEditState: StateFlow<QuickEditUiState> = _quickEditState.asStateFlow()

    data class NavigationLoadingState(
        val isLoading: Boolean = false,
        val targetChapterIndex: Int = -1,
        val targetChapterName: String = "",
    )

    private val _navigationLoading = MutableStateFlow(NavigationLoadingState())
    val navigationLoading: StateFlow<NavigationLoadingState> = _navigationLoading.asStateFlow()

    private val _continuousScrollLoading = MutableStateFlow(false)
    val continuousScrollLoading: StateFlow<Boolean> = _continuousScrollLoading.asStateFlow()

    private val _searchProgress = MutableStateFlow(SearchProgress())
    val searchProgress: StateFlow<SearchProgress> = _searchProgress.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private var searchJob: Job? = null
    private var isNavigatingToResult = false

    companion object {
        private const val LOADING_SHOW_DELAY_MS = 300L
        private const val LOADING_MIN_DISPLAY_MS = 500L
        private const val LOADING_TIMEOUT_MS = 18_000L

        @Volatile
        private var cachedGlobalReaderPrefs: ReaderPreferences? = null

        @Volatile
        private var cachedAppPrefs: AppPreferences? = null

        @Volatile
        private var cachedReadTipPrefs: ReadTipPreferences? = null

        @Volatile
        private var pendingAutoListenBookId: Long = -1L

        @Volatile
        private var pendingAutoEditBookId: Long = -1L

        data class PendingOfflineOpen(
            val bookId: Long,
            val chapterIndex: Int,
            val savedVoice: SavedChapterVoiceInfo,
            val autoPlay: Boolean,
        )

        @Volatile
        private var pendingOfflineOpen: PendingOfflineOpen? = null

        fun requestAutoListen(bookId: Long) {
            if (bookId > 0L) pendingAutoListenBookId = bookId
        }

        fun clearAutoListen() {
            pendingAutoListenBookId = -1L
        }

        fun requestAutoEdit(bookId: Long) {
            if (bookId > 0L) pendingAutoEditBookId = bookId
        }

        fun clearAutoEdit() {
            pendingAutoEditBookId = -1L
        }

        fun requestOfflineOpen(
            bookId: Long,
            chapterIndex: Int,
            savedVoice: SavedChapterVoiceInfo,
            autoPlay: Boolean = false,
        ) {
            if (bookId > 0L && chapterIndex >= 0) {
                pendingOfflineOpen = PendingOfflineOpen(
                    bookId = bookId,
                    chapterIndex = chapterIndex,
                    savedVoice = savedVoice,
                    autoPlay = autoPlay,
                )
            }
        }

        fun clearOfflineOpen() {
            pendingOfflineOpen = null
        }
    }

    @Volatile
    private var lockedOfflineVoiceForChapter: Pair<Int, SavedChapterVoiceInfo>? = null

    private fun consumePendingOfflineOpen(bookId: Long) {
        val req = pendingOfflineOpen ?: return
        if (bookId <= 0L || req.bookId != bookId) return
        pendingOfflineOpen = null
        lockedOfflineVoiceForChapter = req.chapterIndex to req.savedVoice
        viewModelScope.launchMain {
            val targetExists = allChapters.isEmpty() || allChapters.any { it.chapterIndex == req.chapterIndex }
            if (targetExists && pageController.durChapterIndex != req.chapterIndex) {
                pageController.changeChapter(req.chapterIndex)
            }
            if (req.autoPlay && _enableTts.value) {
                val hasNotifPermission = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    androidx.core.content.ContextCompat.checkSelfPermission(
                        context,
                        android.Manifest.permission.POST_NOTIFICATIONS,
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                } else {
                    true
                }
                if (hasNotifPermission) {
                    if (req.chapterIndex != pageController.durChapterIndex) {
                        delay(250L)
                    }
                    ttsPlay()
                } else {
                    requestSoftNotifPromptIfNeeded()
                }
            }
        }
    }

    private fun consumePendingAutoEdit(bookId: Long) {
        if (bookId <= 0L || pendingAutoEditBookId != bookId) return
        pendingAutoEditBookId = -1L
        viewModelScope.launchMain {
            openQuickEdit()
        }
    }

    private fun consumePendingAutoListen(bookId: Long) {
        if (bookId <= 0L || pendingAutoListenBookId != bookId) return
        pendingAutoListenBookId = -1L
        if (!_enableTts.value) return
        val hasNotifPermission = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        if (!hasNotifPermission) {
            requestSoftNotifPromptIfNeeded()
            return
        }
        viewModelScope.launchMain {
            if (_ttsPlayStatus.value == TtsPlaybackStatus.IDLE) {
                toggleTts()
            }
        }
    }

    private fun hasShownSoftNotifPrompt(): Boolean {
        return context.getSharedPreferences("app_ui_hints", Context.MODE_PRIVATE)
            .getBoolean("soft_notif_prompt_shown", false)
    }

    fun markSoftNotifPromptShown() {
        context.getSharedPreferences("app_ui_hints", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("soft_notif_prompt_shown", true)
            .apply()
    }

    fun requestSoftNotifPromptIfNeeded(): Boolean {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) return false
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.POST_NOTIFICATIONS,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (granted || hasShownSoftNotifPrompt()) return false
        _showSoftNotifPrompt.value = true
        return true
    }

    fun dismissSoftNotifPrompt(playAfter: Boolean = false) {
        markSoftNotifPromptShown()
        _showSoftNotifPrompt.value = false
        if (playAfter && _ttsPlayStatus.value != TtsPlaybackStatus.PLAYING) {
            ttsPlay()
        }
    }

    private var loadingShowJob: Job? = null
    private var loadingTimeoutJob: Job? = null
    private var loadingMinDisplayJob: Job? = null
    private var loadingShowTimestamp: Long = 0L
    private var pendingLoadingTargetIndex: Int = -1

    private var scrollLoadingShowJob: Job? = null
    private var scrollLoadingTimeoutJob: Job? = null
    private var scrollLoadingMinDisplayJob: Job? = null
    private var scrollLoadingShowTimestamp: Long = 0L

    private var _returnLocator = MutableStateFlow<Locator?>(null)
    val returnLocator: StateFlow<Locator?> = _returnLocator.asStateFlow()

    private val _returnChapterName = MutableStateFlow("")
    val returnChapterName: StateFlow<String> = _returnChapterName.asStateFlow()

    private suspend fun fetchBook(bookId: Long): Boolean {
        try {
            val loadedBook = getBookByIdUseCase(bookId)
            if (loadedBook != null) {
                val autoEditorial = ttsPreferencesUtil.ttsPreferencesFlow.firstOrNull()?.autoGenerateEditorialCovers ?: true
                val generatedCover = if (autoEditorial) {
                    EditorialCoverGenerator.ensureCoverForBook(context, loadedBook)
                } else {
                    loadedBook.coverImage
                }
                val theBook = if (!generatedCover.isNullOrBlank() && generatedCover != loadedBook.coverImage) {
                    val updated = loadedBook.copy(coverImage = generatedCover)
                    runCatching { updateBookUseCase(updated) }
                    _displayCover.value = generatedCover
                    updated
                } else {
                    loadedBook
                }
                _book.value = theBook
                restorePerBookVoiceMemory(theBook.id)
                // CR-1 修复：此处不设 LOAD_SUCCESS。章节由 resetBook 回调异步加载，
                // 过早设 LOAD_SUCCESS 会让封面 overlay 消失、暴露尚未就绪的 ReaderView → 空白屏闪现。
                // LOAD_SUCCESS 统一由 resetBook 回调（成功）或此处 else/catch（失败）设置。
                Logger.d("MainReadViewModel:fetchBook: book loaded from DB")
            } else {
                // A2 修复：book 为 null（DB 无记录）→ Error，不返回 true（否则 uiState 永久停在 Loading = 永久 spinner）
                _uiState.value = BookReaderUiState.Error(
                    context.getString(R.string.book_file_not_found)
                )
                Logger.w("MainReadViewModel:fetchBook: book not found in DB, bookId=$bookId")
                return false
            }
            loadAnnotations(bookId)
            loadNotes(bookId)
            loadBookmarks(bookId)

            return true
        } catch (e: Exception) {
            // R2 修订：e.message 只进 Logger，UI 显示友好文案（11 种语言可本地化）
            Logger.e("MainReadViewModel:fetchBook failed: ${e.message}", e)
            _uiState.value = BookReaderUiState.Error(
                context.getString(R.string.book_file_not_found)
            )
        }
        return false
    }

    /**
     * 从书库移除当前书籍（软删除）。返回 true 表示删除成功。
     * 调用方应在协程中通过返回值决定是否导航回首页。
     *
     * ★ 修复：早期错误路径（如 [NotTextFileException]、文件不可访问等）在 [fetchBook] 之前
     * 即 `return@launchIO`，此时 [_book] 尚未填充，原实现 `_book.value?.let{}` 会静默跳过删除，
     * 导致"Remove from library"按下后书籍仍在书库中。此处用 [_currentBookId] 兜底，
     * 它在 [bookload] 入口（L1302）即写入，覆盖所有错误路径。
     */
    suspend fun removeCurrentBook(): Boolean = withContext(Dispatchers.IO) {
        _isDeleting.value = true
        try {
            // 优先用已加载的 _book；为空时（早期错误路径）按 _currentBookId 现取一次。
            val bookToDelete = _book.value
                ?: _currentBookId.value?.let { getBookByIdUseCase(it) }
            if (bookToDelete == null) {
                Logger.w("MainReadViewModel:removeCurrentBook: no book to delete (book and currentBookId both null)")
                false
            } else {
                BookMemoryCache.invalidate(bookToDelete.id)
                BookOpenMemoryCache.invalidate(bookToDelete.id)
                deleteBookUseCase.invoke(bookToDelete)
                _book.value = null
                true
            }
        } catch (e: Exception) {
            Logger.e("MainReadViewModel:removeCurrentBook failed", e)
            false
        } finally {
            _isDeleting.value = false
        }
    }


    private fun resetCurrentDayStartTime() {
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        currentDayStartTime = calendar.timeInMillis

    }

    /**
     * 应用 [ReaderPreferences] 到 [_readerPreferences]，保留原 init collector 的全部 6 个副作用（见设计方案 §三.1）。
     *
     * 抽出此函数是为让 effective 流（per-book 开启时合并 delta）驱动 [_readerPreferences]，
     * 而非原来直接收集全局 readerPrefsFlow。副作用清单（丢失任一会致功能退化）：
     * 1. `_readerPreferences.value = pref`
     * 2. `VolumeEventBus.volumeKeyPageTurning`
     * 3. 写 `_showFontName`
     * 4. `BrightnessHelper` 亮度同步
     * 5. **`oldPref != pref` diff → pageController.updateBg()/updatePageViews()`**（唯一重排触发器）
     * 6. 活跃主题 `*` 标记实时维护（per-book 模式下改为按 delta 判定，见下方分支）
     *
     * @param newPref effective 流算出的最终生效偏好（全局或 基线∪delta）
     *
     * suspend: pageController.updatePageViews() now awaits the on-screen chapter's repagination
     * before redrawing (fixes the mis-sized flash while dragging the font-size slider), so this
     * needs to be suspend too. Its only caller is the effectiveReaderPrefsFlow collector below,
     * already inside a coroutine — Flow.collect naturally serializes/conflates rapid emissions,
     * so a slower device just lags slightly behind the slider instead of flashing.
     */
    private var hasAppliedInitialReaderPrefs = false

    private suspend fun applyReaderPreferences(newPref: ReaderPreferences) {
        val oldPref = _readerPreferences.value
        val isInitialSync = !hasAppliedInitialReaderPrefs
        hasAppliedInitialReaderPrefs = true
        if (!isPerBookMode) {
            cachedGlobalReaderPrefs = newPref
        }
        _readerPreferences.value = newPref
        // ★ v11 per-book：推入 override 层，让渲染层（ChapterProvider 等）通过 readerPrefsFlow 自动拿到 effective 值
        readerPrefsUtil.setEffectiveOverride(newPref)
        VolumeEventBus.volumeKeyPageTurning = newPref.volumeKeyPageTurning

        _showFontName.value = formatFontDisplayName(
            font = newPref.font.ifEmpty { "sans_serif" },
            fontVariant = newPref.fontVariant
        )
        _showHeadingFontName.value = if (newPref.headingFont.isBlank()) {
            context.getString(R.string.heading_font_match_body)
        } else {
            formatFontDisplayName(
                font = newPref.headingFont,
                fontVariant = newPref.headingFontVariant
            )
        }

        if (isBrightnessCommitting) {
            lastSyncedBrightness = newPref.brightness
            lastSyncedBrightnessSet = newPref.brightnessSet
            isBrightnessCommitting = false
        } else if (newPref.brightnessSet != lastSyncedBrightnessSet ||
            (newPref.brightnessSet && newPref.brightness != lastSyncedBrightness)) {
            lastSyncedBrightness = newPref.brightness
            lastSyncedBrightnessSet = newPref.brightnessSet
            if (newPref.brightnessSet) {
                val bv = newPref.brightness.coerceIn(0.0f, 1.0f)
                _brightness.value = bv
                BookApplication.app.topActivity?.let { act ->
                    BrightnessHelper.setWindowBrightness(act, bv)
                }
            } else {
                BookApplication.app.topActivity?.let { act ->
                    BrightnessHelper.restoreSystemBrightness(act)
                    _brightness.value = BrightnessHelper.getSystemBrightnessSliderValue(
                        act.contentResolver, fallback = 0.5f
                    )
                }
            }
        }

        if (oldPref != newPref) {
            // Skip redundant ChapterProvider.upStyle + chapter repagination on initial global sync
            // when ChapterProvider & BookOpenMemoryCache already share the active global style.
            val skipInitialWarmRelayout = isInitialSync &&
                !isPerBookMode &&
                (ChapterProvider.styleVersion.get() > 0 || pageController.curTextChapter != null)

            val isLayoutChange =
                oldPref.fontSize != newPref.fontSize ||
                oldPref.titleSize != newPref.titleSize ||
                oldPref.font != newPref.font ||
                oldPref.fontVariant != newPref.fontVariant ||
                oldPref.headingFont != newPref.headingFont ||
                oldPref.headingFontVariant != newPref.headingFontVariant ||
                oldPref.keepHeadingsDistinct != newPref.keepHeadingsDistinct ||
                oldPref.letterSpacing != newPref.letterSpacing ||
                oldPref.lineHeight != newPref.lineHeight ||
                oldPref.pageHorizontalMargins != newPref.pageHorizontalMargins ||
                oldPref.pageVerticalMargins != newPref.pageVerticalMargins ||
                oldPref.paragraphIndent != newPref.paragraphIndent ||
                oldPref.paragraphSpacing != newPref.paragraphSpacing ||
                oldPref.titleTopSpacing != newPref.titleTopSpacing ||
                oldPref.titleBottomSpacing != newPref.titleBottomSpacing ||
                oldPref.forceAlignOverride != newPref.forceAlignOverride ||
                oldPref.userTextAlign != newPref.userTextAlign ||
                oldPref.columns != newPref.columns ||
                oldPref.textColor != newPref.textColor ||
                oldPref.bookColorMode != newPref.bookColorMode ||
                oldPref.scroll != newPref.scroll ||
                oldPref.animationSpeed != newPref.animationSpeed ||
                oldPref.clickAreaMode != newPref.clickAreaMode ||
                oldPref.leftHandedMode != newPref.leftHandedMode

            val isInvertPageTurnChange = oldPref.invertPageTurn != newPref.invertPageTurn

            // 信息条预留字段先行写入（review R2-S6）：预留仅依赖 scroll 与 tip，
            // tip 不变时非 scroll 字段不改变预留值；isLayoutChange 的 updatePageViews
            // 经 upStyle→upVisibleSize 读取新值，单次重排同时生效（消除双重重排与预留滞留）。
            _readTipPreferences.value?.let { applyInfoBarReserve(it, skipRelayout = true) }

            val isBgOnlyChange =
                (oldPref.backgroundColor != newPref.backgroundColor ||
                oldPref.backgroundImage != newPref.backgroundImage) && !isLayoutChange

            if (!skipInitialWarmRelayout) {
                when {
                    isLayoutChange -> {
                        if (ChapterProvider.viewWidth > 0 && ChapterProvider.viewHeight > 0) {
                            pageController.updatePageViews(newPref)
                        } else {
                            ChapterProvider.upStyle(context, newPref)
                        }
                    }
                    isBgOnlyChange -> pageController.updateBg()
                    isInvertPageTurnChange -> pageController.updatePageControl()
                    else -> Logger.d("applyReaderPreferences: non-layout/non-bg field changed, skip pageController refresh")
                }
            }

            // 信息条页码状态随排版变化刷新（轻量，不重排）
            refreshInfoBarPage()
        }

        // 活跃主题 * 号实时派生（写者职责：active 分支的唯一写者）。
        // v12 统一口径：* = effective prefs 比对预设（differsFrom）。
        // per-book 模式下 newPref 是 effective 值（已加载快照），differsFrom 正确反映"这本书在该主题下是否改过"；
        // 全局模式下 newPref 是全局 DataStore 值，逻辑不变。
        // 注意：differsFrom 排除对齐字段——per-book 改对齐不触发 *，与全局行为一致。
        val activeId = newPref.readerThemeId
        if (activeId != null) {
            val preset = com.wxn.reader.ui.theme.ReaderThemePresets.getPresetById(activeId)
            if (preset != null) {
                val activeModified = newPref.toReaderThemeConfigEntity(activeId).differsFrom(preset)
                _modifiedThemeIds.update { set ->
                    if (activeModified) set + activeId else set - activeId
                }
            }
        }
    }

    @Volatile
    var wasLastOpenWarmHit: Boolean = false

    init {
        val openedBookId = savedStateHandle.get<String>("bookId")?.toLongOrNull()
        val bookUri = savedStateHandle.get<String>("bookUri")
        // Navigation 2.8.7 会自动 URL 解码路径参数，禁止手动 Uri.decode（F4），与 bookUri 处理方式一致
        val openedCoverImage = savedStateHandle.get<String>("coverImage")?.takeUnless { it == "none" }
        val openedTitle = savedStateHandle.get<String>("title")?.takeUnless { it == "none" }
        val openedAuthor = savedStateHandle.get<String>("author")?.takeUnless { it == "none" }
        _displayCover.value = openedCoverImage
        _displayTitle.value = openedTitle
        _displayAuthor.value = openedAuthor

        // 默认选中保障（需求 6 前提）：始终有选中主题。首启 readerThemeId==null → 按模式选默认主题。
        // - LIGHT/ AUTO(系统亮) → default（亮）
        // - DARK / AUTO(系统暗) → amoled_black（暗，与 default 配对）
        // 一次性执行（.first()），不随 Flow emit 重复触发，避免与 switchTheme 写 DataStore 形成递归。
        viewModelScope.launch(Dispatchers.IO) {
            delay(450L)
            val first = readerPrefsUtil.rawReaderPrefsFlow.firstOrNull() ?: return@launch
            if (first.readerThemeId == null) {
                val effectiveDark = when (first.readerThemeMode) {
                    ReaderThemeMode.LIGHT -> false
                    ReaderThemeMode.DARK -> true
                    ReaderThemeMode.AUTO -> BookApplication.app.sysIsDarkMode()
                }
                val defaultId = if (effectiveDark) com.wxn.reader.ui.theme.ReaderThemePresets.ID_AMOLED_BLACK
                else com.wxn.reader.ui.theme.ReaderThemePresets.ID_DEFAULT
                switchTheme(defaultId)
            }
        }

        viewModelScope.launch {
            // ★ v11 per-book：数据源从全局 readerPrefsFlow 改为 effective 流（per-book 开启时合并 delta）。
            // effective 流在 per-book 关闭时等价于 readerPrefsFlow，保留原有全部行为。
            // 冷启动时序（R2 ❼）：effective 流首启要等 currentBookId emit 非 null + meta 查询返回，
            // 中间窗口 _readerPreferences 保持初始值 defaultPreferences；pageController 此时已初始化。
            effectiveReaderPrefsFlow
                .flowOn(Dispatchers.IO)
                .collect { pref -> applyReaderPreferences(pref) }
        }

        viewModelScope.launch {
            // 阅读信息条（ReadTip）配置流：独立 DataStore，与排版偏好互不影响。
            // 预留变化的重排由 applyInfoBarReserve 内部判定（仅在值变化且书已加载时显式触发）。
            var isFirstTipEmission = true
            readerTipPrefsUtil.readTIpPreferencesFlow
                .flowOn(Dispatchers.IO)
                .collect { tip ->
                    val skipInitial = isFirstTipEmission
                    isFirstTipEmission = false
                    cachedReadTipPrefs = tip
                    _readTipPreferences.value = tip
                    refreshInfoBarPage()
                    applyInfoBarReserve(tip, skipRelayout = skipInitial)
                }
        }

        // ★ v11 per-book：单一 meta 数据源喂缓存（R2 ❸）——effective 流与 _perBookMeta 共享同一 perBookMetaFlow。
        perBookMetaFlow
            .flowOn(Dispatchers.IO)
            .onEach { _perBookMeta.value = it }
            .launchIn(viewModelScope)

        // ★ v12 per-book：非活跃主题的 * 标记持续订阅（R2 ❻ + R3 切书清残留）。
        // v12 统一口径：* = 该 (book,theme) 快照 differsFrom(preset)（与活跃主题判定一致）。
        @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
        viewModelScope.launch(Dispatchers.IO) {
            delay(420L)
            currentBookId.filterNotNull().flatMapLatest { bookId ->
                // R3：切书时先清 per-book 残留 *（旧书的 nonActive 不应带到新书）
                _modifiedThemeIds.value = emptySet()
                perBookThemeOverrideDao.observeByBookId(bookId)
            }.collect { allOverrides ->
                if (isPerBookMode) {
                    val activeId = perBookThemeId
                    val nonActive = allOverrides
                        .filter { e -> e.themeId != activeId }
                        .filter { e ->
                            com.wxn.reader.ui.theme.ReaderThemePresets.getPresetById(e.themeId)
                                ?.let { e.toReaderThemeConfigEntity().differsFrom(it) } == true
                        }
                        .map { it.themeId }
                        .toSet()
                    _modifiedThemeIds.update { cur -> cur.filter { it == activeId }.toSet() + nonActive }
                }
                // 全局口径下此 collector 不参与（非活跃 * 仍由 refreshModifiedThemeIds 快照维护）
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            _autoMinimizeFixedPages.value = ttsUiPrefs.getBoolean("auto_minimize_fixed", true)
            val savedTargetLang = com.wxn.reader.util.translation.BookTranslationManager.getSavedTargetLang(context)
            val savedEngine = com.wxn.reader.util.translation.BookTranslationManager.getSavedEngine(
                context,
                hasGeminiKeys = geminiTtsCredentialStore.getApiKeys().isNotEmpty(),
            )
            val savedBilingualMode = com.wxn.reader.util.translation.BookTranslationManager.getBilingualAudioMode(context)
            val savedHindiStyle = com.wxn.reader.util.translation.BookTranslationManager.getHindiTranslationStyle(context)
            val savedSkipFootnotes = com.wxn.reader.util.translation.BookTranslationManager.isSkipFootnotesInAudio(context)
            _chapterTranslationState.update { state ->
                state.copy(
                    targetLang = if (!perBookVoiceRestored) savedTargetLang else state.targetLang,
                    engine = if (!perBookVoiceRestored) savedEngine else state.engine,
                    bilingualAudioMode = savedBilingualMode,
                    hindiStyle = savedHindiStyle,
                    skipFootnotesInAudio = savedSkipFootnotes,
                )
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            delay(450L)
            translatorPrefsUtil.transilatorPrefsFlow.collect { pref ->
                _translatorPrefs.value = pref
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            appPrefsUtil.appPrefsFlow.collect { pref ->
                cachedAppPrefs = pref
                _appPreferences.value = pref
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            var deferredModelLoadScheduled = false
            ttsPreferencesUtil.ttsPreferencesFlow.collect { pref ->
                _ttsPitch.value = pref.pitch
                _ttsSpeed.value = pref.speed
                _ttsLanguage.value = LanguageInfo.fromCode(pref.localeCode)
                _ttsPrefs.value = pref
                if (pref.ttsEngineType == TTSEngineType.OFFLINE_NEURAL_AI &&
                    _localTTSModels.value.isEmpty() &&
                    !deferredModelLoadScheduled
                ) {
                    deferredModelLoadScheduled = true
                    launch {
                        delay(420L)
                        loadLocalTtsModels()
                    }
                }
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            delay(450L)
            dictionaryPrefsUtil.dictionaryPrefsFlow.collect { prefs ->
                _dictionaryPrefs.value = prefs
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            delay(450L)
            getFontsUseCase().collect { list ->
                _downloadedFonts.value = list.filter { it.isDownloaded }
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            delay(450L)
            _showSearchFabGuide.value = !guidePrefUtil.isSearchFabGuideShown()
            _showAutoReadFabGuide.value = !guidePrefUtil.isAutoReadFabGuideShown()
        }

        if (ChapterProvider.readerPreferencesUtil == null) {
            ChapterProvider.init(context, readerTipPrefsUtil, readerPrefsUtil)
        }
        resetCurrentDayStartTime()

        com.wxn.reader.presentation.bookReader.BookOpenPreWarmer.isReaderActive = true
        com.wxn.reader.data.source.local.PerfColorTelemetry.markReaderInit(openedBookId ?: -1L)
        val warmEntry = openedBookId?.let { id ->
            BookOpenMemoryCache.get(
                bookId = id,
                expectedFilePath = bookUri,
                styleVersion = ChapterProvider.styleVersion.get(),
                layoutWidth = ChapterProvider.viewWidth,
                layoutHeight = ChapterProvider.viewHeight,
            )
        }
        val warmActiveChapter = warmEntry?.activeTextChapter?.takeIf { it.pages.isNotEmpty() }

        if (warmEntry != null && warmActiveChapter != null && BookParserEngine.retryLoad()) {
            val warmBook = warmEntry.book
            wasLastOpenWarmHit = true
            _currentBookId.value = warmBook.id
            _book.value = warmBook
            if (_displayCover.value.isNullOrEmpty() && !warmBook.coverImage.isNullOrEmpty()) {
                _displayCover.value = warmBook.coverImage
            }
            replaceAllChapters(warmEntry.chapters)
            _showOutChapters.value = cachedChaptersSnapshot
            stopAutoReadInternal()
            pageControllerOwnerToken = pageController.resetBookWithWarmCache(
                book = warmBook,
                chaptersCount = allChapters.size,
                cachedActiveChapter = warmActiveChapter,
            )
            _uiState.value = BookReaderUiState.LOAD_SUCCESS
            val openDurationMs = SystemClock.elapsedRealtime() - initElapsedMs
            com.wxn.reader.data.source.local.PerfColorTelemetry.markBookLoaded(
                bookId = warmBook.id,
                title = warmBook.title,
                fileType = warmBook.fileType,
                warmHit = true,
                loadMs = openDurationMs,
                chapterIndex = pageController.durChapterIndex,
                chapterName = getChapterName(pageController.durChapterIndex),
                chaptersCount = allChapters.size,
            )
            if (BuildConfig.DEBUG) {
                android.util.Log.d(
                    "StartupPerf",
                    "EPUB warm open LOAD_SUCCESS in ${openDurationMs}ms (bookId=${warmBook.id})",
                )
            }
            val isMdOrTxt = isMarkdownOrTextBook(warmBook)
            val warmProgressValid = warmBook.progress.isFinite() &&
                warmBook.progress in 0.01f..100f &&
                (pageController.durChapterIndex >= (allChapters.size - 1).coerceAtLeast(0) || warmBook.progress < 99.5f)
            _readProgression.value = if (warmProgressValid) {
                (warmBook.progress / 100.0).coerceIn(0.0, 1.0)
            } else {
                resolveChapterProgression(
                    chapter = warmActiveChapter,
                    rawProgression = pageController.progression,
                    chapterIndex = pageController.durChapterIndex,
                    pageIndex = pageController.durPageIndex,
                    pageSize = warmActiveChapter.pageSize,
                )
            }
            _enableTts.value = !pageController.currentPage()?.text.isNullOrEmpty()
            _showProgressBar.value = isMdOrTxt || warmBook.wordCount > 0L
            consumePendingOfflineOpen(warmBook.id)
            consumePendingAutoListen(warmBook.id)
            consumePendingAutoEdit(warmBook.id)

            val needsLayoutRefresh = warmEntry.styleVersion != ChapterProvider.styleVersion.get() ||
                (ChapterProvider.viewWidth > 0 && ChapterProvider.viewHeight > 0 &&
                    (kotlin.math.abs(warmEntry.layoutWidth - ChapterProvider.viewWidth) > 2 ||
                        kotlin.math.abs(warmEntry.layoutHeight - ChapterProvider.viewHeight) > 2))

            viewModelScope.launchIO {
                val freshBook = runCatching { getBookByIdUseCase(warmBook.id) }.getOrNull()
                var triggeredLayoutRefresh = false
                if (freshBook != null) {
                    val fileResult = FileAccessValidator.check(context, bookUri, freshBook.source)
                    if (fileResult != FileAccessValidator.Result.ACCESSIBLE) {
                        _uiState.value = BookReaderUiState.Error(
                            when (fileResult) {
                                FileAccessValidator.Result.FILE_NOT_FOUND ->
                                    context.getString(R.string.file_deleted_externally_simple)
                                else -> context.getString(R.string.file_not_accessible)
                            }
                        )
                        return@launchIO
                    }
                    if (freshBook != _book.value) {
                        _book.value = freshBook
                    }
                    val chapterChanged = freshBook.scrollIndex.coerceIn(0, (allChapters.size - 1).coerceAtLeast(0)) != warmEntry.activeChapterIndex
                    if (chapterChanged) {
                        triggeredLayoutRefresh = true
                        pageControllerOwnerToken = pageController.resetBookActiveChapterFirst(freshBook, allChapters.size) { ok ->
                            if (ok) {
                                pageController.curTextChapter?.let { loaded ->
                                    BookOpenMemoryCache.put(
                                        book = freshBook,
                                        chapters = allChapters,
                                        activeChapterIndex = pageController.durChapterIndex,
                                        activeTextChapter = loaded,
                                        styleVersion = ChapterProvider.styleVersion.get(),
                                        layoutWidth = ChapterProvider.viewWidth,
                                        layoutHeight = ChapterProvider.viewHeight,
                                    )
                                }
                                viewModelScope.launchIO {
                                    delay(420L)
                                    pageController.loadAdjacentChaptersInBackground()
                                }
                            }
                        }
                    } else if (needsLayoutRefresh && ChapterProvider.viewWidth > 0 && ChapterProvider.viewHeight > 0) {
                        triggeredLayoutRefresh = true
                        pageController.updatePageViews(_readerPreferences.value, resetPageOffset = false)
                        pageController.curTextChapter?.let { loaded ->
                            BookOpenMemoryCache.put(
                                book = freshBook,
                                chapters = allChapters,
                                activeChapterIndex = pageController.durChapterIndex,
                                activeTextChapter = loaded,
                                styleVersion = ChapterProvider.styleVersion.get(),
                                layoutWidth = ChapterProvider.viewWidth,
                                layoutHeight = ChapterProvider.viewHeight,
                            )
                        }
                    }
                }
                delay(420L)
                if (!triggeredLayoutRefresh) {
                    pageController.loadAdjacentChaptersInBackground()
                }
                pageController.loadUserOverlaysInBackground(warmBook.id)
                if (warmBook.fileType.equals("epub", ignoreCase = true) ||
                    bookUri?.substringBefore('?')?.substringBefore('#')?.lowercase()?.endsWith(".epub") == true
                ) {
                    val enriched = maybeEnrichEpubChaptersOnIo(warmBook.id, bookUri, cachedChaptersSnapshot)
                    if (enriched != null) {
                        withContext(Dispatchers.Main) {
                            replaceAllChapters(enriched)
                            _showOutChapters.value = cachedChaptersSnapshot
                        }
                        if (!bookUri.isNullOrBlank()) {
                            BookMemoryCache.putChapters(warmBook.id, bookUri, cachedChaptersSnapshot)
                        }
                    }
                }
                kickOffBackgroundBookSetup(warmBook, isMdOrTxt)
            }
        } else {
        viewModelScope.launchIO {
            Logger.d("MainReadViewModel:bookload:init start， OPEN t0 @ ${System.currentTimeMillis()}，openedBookId=$openedBookId")
            val bookId = openedBookId ?: return@launchIO
            _currentBookId.value = bookId
            if (!BookParserEngine.retryLoad()) {
                Logger.w("MainReadViewModel: Native library not available")
                return@launchIO
            }

            Logger.i("MainReadViewModel:bookload:init::bookId=$bookId")
            replaceAllChapters(emptyList())
            val memoryChapters = BookMemoryCache.getChapters(bookId, bookUri)
            val chapters = memoryChapters ?: getChaptersByBookIdUserCase.invoke(bookId).firstOrNull().orEmpty()
            replaceAllChapters(chapters)
            val isTxtBookUri = bookUri?.substringBefore('?')?.substringBefore('#')
                ?.lowercase()?.endsWith(".txt") == true
            val needsMigrationRescan = (isTxtBookUri || bookUri.isNullOrBlank()) &&
                textParser.needsRescanForMigration(allChapters)
            if (allChapters.isEmpty() ||
                !ChaptersIndexValidator.isValid(allChapters) ||
                needsMigrationRescan
            ) {
                Logger.d("MainReaderViewModel:bookload:rescan chapters triggered:${System.currentTimeMillis()}")
                BookMemoryCache.invalidate(bookId)
                BookOpenMemoryCache.invalidate(bookId)
                val effectiveUri = bookUri?.takeIf { it.isNotBlank() }
                    ?: runCatching { getBookByIdUseCase(bookId)?.filePath }.getOrNull()
                val reparsed = try {
                    BookHelper.getChapters(context, bookId, effectiveUri, textParser)
                } catch (e: NotTextFileException) {
                    Logger.e("MainReadViewModel:bookload: not a text file: ${e.message}")
                    _uiState.value = BookReaderUiState.Error(
                        context.getString(R.string.txt_not_a_text_file)
                    )
                    return@launchIO
                } catch (e: Exception) {
                    Logger.e("MainReadViewModel:bookload: reparse chapters failed: ${e.message}", e)
                    if (allChapters.isEmpty()) {
                        _uiState.value = BookReaderUiState.Error(
                            context.getString(R.string.chapter_load_failed)
                        )
                    }
                    emptyList()
                }
                if (reparsed.isNotEmpty()) {
                    val previousChapters = cachedChaptersSnapshot
                    replaceAllChapters(reparsed)
                    Logger.d("MainReaderViewModel:bookload:load all chapters from book file:${System.currentTimeMillis()}")
                    var dbWriteOk = true
                    try {
                        replaceChaptersByBookIdUseCase(bookId, reparsed)
                    } catch (e: Exception) {
                        dbWriteOk = false
                        replaceAllChapters(previousChapters)
                        Logger.e("MainReadViewModel: replaceChapters DB write failed, rolled back memory", e)
                    }

                    if (dbWriteOk) {
                        textParser.lastScanCharsetName(bookId)?.let { charsetName ->
                            runCatching { txtBookMetaStore.updateCharset(bookId, charsetName) }
                        }
                    }
                }
            }
            val effectiveTocUri = bookUri?.takeIf { it.isNotBlank() }
                ?: runCatching { getBookByIdUseCase(bookId)?.filePath }.getOrNull()
            val enrichedEpubChapters = maybeEnrichEpubChaptersOnIo(bookId, effectiveTocUri, cachedChaptersSnapshot)
            if (enrichedEpubChapters != null) {
                replaceAllChapters(enrichedEpubChapters)
            }
            _showOutChapters.value = cachedChaptersSnapshot
            if (cachedChaptersSnapshot.isNotEmpty() && !bookUri.isNullOrBlank()) {
                BookMemoryCache.putChapters(bookId, bookUri, cachedChaptersSnapshot)
            }

            val loadedBook = runCatching { getBookByIdUseCase(bookId) }.getOrNull()
            if (loadedBook == null) {
                _uiState.value = BookReaderUiState.Error(
                    context.getString(R.string.book_file_not_found)
                )
                Logger.w("MainReadViewModel:bookload: book not found in DB, bookId=$bookId")
                return@launchIO
            }

            val fileResult = FileAccessValidator.check(
                context, bookUri, loadedBook.source
            )
            if (fileResult != FileAccessValidator.Result.ACCESSIBLE) {
                _uiState.value = BookReaderUiState.Error(
                    when (fileResult) {
                        FileAccessValidator.Result.FILE_NOT_FOUND ->
                            context.getString(R.string.file_deleted_externally_simple)
                        else -> context.getString(R.string.file_not_accessible)
                    }
                )
                return@launchIO
            }

            val maxChapterIdx = (allChapters.size - 1).coerceAtLeast(0)
            val clampedScrollIndex = loadedBook.scrollIndex.coerceIn(0, maxChapterIdx)
            val clampedScrollOffset = if (clampedScrollIndex != loadedBook.scrollIndex) 0 else loadedBook.scrollOffset.coerceAtLeast(0)
            val normalizedProgress = loadedBook.progress.takeIf { it.isFinite() }?.coerceIn(0f, 100f) ?: 0f
            val safeBook = if (
                clampedScrollIndex != loadedBook.scrollIndex ||
                clampedScrollOffset != loadedBook.scrollOffset ||
                normalizedProgress != loadedBook.progress
            ) {
                val repaired = loadedBook.copy(
                    scrollIndex = clampedScrollIndex,
                    scrollOffset = clampedScrollOffset,
                    progress = normalizedProgress,
                )
                runCatching {
                    pageController.updateProgressFieldsUseCase(
                        bookId = repaired.id,
                        lastOpened = repaired.lastOpened ?: System.currentTimeMillis(),
                        scrollIndex = clampedScrollIndex,
                        scrollOffset = clampedScrollOffset,
                        progress = normalizedProgress,
                    )
                }
                repaired
            } else {
                loadedBook
            }

            _book.value = safeBook
            val cover = safeBook.coverImage
            if (_displayCover.value.isNullOrEmpty() && !cover.isNullOrEmpty()) {
                _displayCover.value = cover
            }

            if (openedBookId >= 0) {
                _appPreferences.value?.let { pref ->
                    if (pref.lastBookId != openedBookId) {
                        viewModelScope.launchIO {
                            delay(420L)
                            if (com.wxn.reader.navigation.BookTransitionState.isCloseInFlight ||
                                (com.wxn.reader.navigation.BookTransitionState.activeBookId > 0L &&
                                    com.wxn.reader.navigation.BookTransitionState.activeBookId != openedBookId)
                            ) {
                                return@launchIO
                            }
                            val latestPref = _appPreferences.value ?: pref
                            if (latestPref.lastBookId != openedBookId) {
                                appPrefsUtil.updateAppPreferences(latestPref.copy(lastBookId = openedBookId))
                            }
                        }
                    }
                }
            }

            Logger.d("MainReaderViewModel:bookload:load active chapter first:${System.currentTimeMillis()}")
            val initWatchdogJob = viewModelScope.launch {
                delay(LOADING_TIMEOUT_MS)
                if (_uiState.value is BookReaderUiState.Loading) {
                    Logger.e("MainReadViewModel:bookload: init load watchdog timeout (${LOADING_TIMEOUT_MS}ms), force Error")
                    _uiState.value = BookReaderUiState.Error(context.getString(R.string.chapter_load_failed))
                }
            }
            stopAutoReadInternal()
            fun handleActiveChapterResult(targetBook: Book, success: Boolean, allowFallbackZero: Boolean) {
                if (success) {
                    initWatchdogJob.cancel()
                    Logger.d("MainReadViewModel:bookload: LOAD_SUCCESS @ ${System.currentTimeMillis()}")
                    wasLastOpenWarmHit = false
                    pageController.hasFinishedInitialPosition = true
                    _uiState.value = BookReaderUiState.LOAD_SUCCESS
                    if (BuildConfig.DEBUG) {
                        android.util.Log.d(
                            "StartupPerf",
                            "EPUB cold open LOAD_SUCCESS in ${SystemClock.elapsedRealtime() - initElapsedMs}ms (bookId=${targetBook.id})",
                        )
                    }

                    com.wxn.reader.data.source.local.PerfColorTelemetry.markBookLoaded(
                        bookId = targetBook.id,
                        title = targetBook.title,
                        fileType = targetBook.fileType,
                        warmHit = false,
                        loadMs = -1L,
                        chapterIndex = pageController.durChapterIndex,
                        chapterName = getChapterName(pageController.durChapterIndex),
                        chaptersCount = allChapters.size,
                    )
                    val isMdOrTxt = isMarkdownOrTextBook(targetBook)
                    val totalChapters = allChapters.size.coerceAtLeast(1)
                    val curChIdx = pageController.durChapterIndex.coerceIn(0, totalChapters - 1)
                    val coldProgressValid = targetBook.progress.isFinite() &&
                        targetBook.progress in 0.01f..100f &&
                        (totalChapters <= 1 || curChIdx >= totalChapters - 1 || targetBook.progress < 99.5f)
                    _readProgression.value = if (coldProgressValid) {
                        (targetBook.progress / 100.0).coerceIn(0.0, 1.0)
                    } else {
                        resolveChapterProgression(
                            chapter = pageController.curTextChapter,
                            rawProgression = pageController.progression,
                            chapterIndex = pageController.durChapterIndex,
                            pageIndex = pageController.durPageIndex,
                            pageSize = pageController.curTextChapter?.pageSize ?: 1,
                        )
                    }
                    _enableTts.value = !pageController.currentPage()?.text.isNullOrEmpty()
                    _showProgressBar.value = isMdOrTxt || targetBook.wordCount > 0L
                    consumePendingOfflineOpen(targetBook.id)
                    consumePendingAutoListen(targetBook.id)
                    consumePendingAutoEdit(targetBook.id)

                    val snapshotChapter = pageController.curTextChapter
                    val snapshotChapterIdx = pageController.durChapterIndex
                    val snapshotStyleVersion = ChapterProvider.styleVersion.get()
                    val snapshotW = ChapterProvider.viewWidth
                    val snapshotH = ChapterProvider.viewHeight

                    viewModelScope.launchIO {
                        if (snapshotChapter != null) {
                            BookOpenMemoryCache.put(
                                book = targetBook,
                                chapters = allChapters,
                                activeChapterIndex = snapshotChapterIdx,
                                activeTextChapter = snapshotChapter,
                                styleVersion = snapshotStyleVersion,
                                layoutWidth = snapshotW,
                                layoutHeight = snapshotH,
                            )
                        }
                        delay(380L)
                        pageController.loadAdjacentChaptersInBackground()
                        pageController.loadUserOverlaysInBackground(targetBook.id)
                        kickOffBackgroundBookSetup(targetBook, isMdOrTxt)
                    }
                } else if (allowFallbackZero && targetBook.scrollIndex > 0 && allChapters.isNotEmpty()) {
                    Logger.w("MainReadViewModel:bookload: chapter ${targetBook.scrollIndex} failed, retrying chapter 0")
                    val fallbackBook = targetBook.copy(scrollIndex = 0, scrollOffset = 0)
                    _book.value = fallbackBook
                    pageControllerOwnerToken = pageController.resetBookActiveChapterFirst(
                        book = fallbackBook,
                        chaptersCount = allChapters.size,
                    ) { fallbackSuccess ->
                        handleActiveChapterResult(fallbackBook, fallbackSuccess, allowFallbackZero = false)
                    }
                } else {
                    initWatchdogJob.cancel()
                    Logger.e("MainReadViewModel:bookload: chapter load failed")
                    _uiState.value = BookReaderUiState.Error(
                        context.getString(R.string.chapter_load_failed)
                    )
                }
            }
            pageControllerOwnerToken = pageController.resetBookActiveChapterFirst(
                book = safeBook,
                chaptersCount = allChapters.size,
            ) { success ->
                handleActiveChapterResult(safeBook, success, allowFallbackZero = true)
            }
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

    private suspend fun kickOffBackgroundBookSetup(book: Book, isMdOrTxt: Boolean) {
        val bookId = book.id
        runCatching {
            val autoEditorial = ttsPreferencesUtil.ttsPreferencesFlow.firstOrNull()?.autoGenerateEditorialCovers ?: true
            val generatedCover = if (autoEditorial) {
                EditorialCoverGenerator.ensureCoverForBook(context, book)
            } else {
                book.coverImage
            }
            if (!generatedCover.isNullOrBlank() && generatedCover != book.coverImage) {
                val updated = book.copy(coverImage = generatedCover)
                runCatching { updateBookUseCase(updated) }
                _displayCover.value = generatedCover
                _book.value = updated
            }
        }
        runCatching { restorePerBookVoiceMemory(bookId) }
        runCatching { loadAnnotations(bookId) }
        runCatching { loadNotes(bookId) }
        runCatching { loadBookmarks(bookId) }
        if (!isMdOrTxt && book.wordCount == 0L) {
            loadChapterWords()
        }
        val activeTts = pageController.ttsStateHolder.state.value
        if (activeTts.ttsPlayerStatus != TtsPlaybackStatus.IDLE && activeTts.bookId == bookId) {
            pageController.reattachActiveTtsSession()
            _ttsPlayStatus.value = activeTts.ttsPlayerStatus
            setTtsPanelStatus(TtsPlayerPanelStatus.PanelShowPlayer)
            activeTts.currentLocator?.let { syncedLoc ->
                viewModelScope.launchIO {
                    navigateTo(syncedLoc)
                }
            }
        }
    }

    private fun onVolumeUp() {
        if (_navigationLoading.value.isLoading || pendingLoadingTargetIndex >= 0) return
        if (_readerPreferences.value.volumeKeyPageTurning) {
            pageController.animToPrev()
        }
    }

    private fun onVolumeDown() {
        if (_navigationLoading.value.isLoading || pendingLoadingTargetIndex >= 0) return
        if (_readerPreferences.value.volumeKeyPageTurning) {
            pageController.animToNext()
        }
    }

    private fun loadChapterWords() {
        viewModelScope.launchIO {
            try {
                delay(1500)
                pageController.calcChaptersWords()
                // 同步 wordCount 到 _book.value（防止被 onPageChange 的 copy() 覆盖）
                val totalWordCount = pageController.curTextChapter?.totalWordCount ?: 0L
                if (totalWordCount > 0L) {
                    _book.value?.let { currentBook ->
                        if (currentBook.wordCount != totalWordCount) {
                            _book.value = currentBook.copy(wordCount = totalWordCount)
                        }
                        // 刷新 allChapters：calcChaptersWords 已将 wordCount + chapterProgress 写入 DB
                        val updated = getChaptersByBookIdUserCase.invoke(currentBook.id).firstOrNull().orEmpty()
                        if (updated.isNotEmpty()) {
                            replaceAllChapters(updated)
                        }
                    }
                    _showProgressBar.value = true
                    _readProgression.value = resolveChapterProgression(
                        chapter = pageController.curTextChapter,
                        rawProgression = pageController.progression,
                        chapterIndex = pageController.durChapterIndex,
                        pageIndex = pageController.durPageIndex,
                        pageSize = pageController.curTextChapter?.pageSize ?: 1,
                    )
                }
            } finally {
                // 兜底：calcChaptersWords 后 totalWordCount 仍为 0（纯图片书/空书），
                // 从 DB 读取最新 progression 作为显示值
                if (pageController.curTextChapter?.totalWordCount ?: 0L == 0L) {
                    val bookId = _book.value?.id ?: return@launchIO
                    val freshBook = getBookByIdUseCase(bookId) ?: return@launchIO
                    val totalChapters = allChapters.size.coerceAtLeast(1)
                    val curChIdx = pageController.durChapterIndex.coerceIn(0, totalChapters - 1)
                    val freshValid = freshBook.progress.isFinite() &&
                        freshBook.progress in 0.01f..100f &&
                        (totalChapters <= 1 || curChIdx >= totalChapters - 1 || freshBook.progress < 99.5f)
                    _readProgression.value = if (freshValid) {
                        (freshBook.progress / 100.0).coerceIn(0.0, 1.0)
                    } else {
                        resolveChapterProgression(
                            chapter = pageController.curTextChapter,
                            rawProgression = pageController.progression,
                            chapterIndex = pageController.durChapterIndex,
                            pageIndex = pageController.durPageIndex,
                            pageSize = pageController.curTextChapter?.pageSize ?: 1,
                        )
                    }
                }
            }
        }
    }

    internal fun handleNavigationLoadingStart(targetChapterIndex: Int, immediate: Boolean = false) {
        if (pageController.getCachedChapter(targetChapterIndex) != null ||
            pageController.curTextChapter?.position == targetChapterIndex
        ) {
            return
        }
        Logger.d("MainReadViewModel::handleNavigationLoadingStart: targetChapterIndex=$targetChapterIndex, immediate=$immediate")
        cancelNavLoadingJobs()
        pendingLoadingTargetIndex = targetChapterIndex
        val chapterName = getChapterName(targetChapterIndex)

        if (immediate) {
            loadingShowTimestamp = System.currentTimeMillis()
            _navigationLoading.value = NavigationLoadingState(
                isLoading = true,
                targetChapterIndex = targetChapterIndex,
                targetChapterName = chapterName,
            )
            startTimeoutJob()
        } else {
            loadingShowJob = viewModelScope.launch {
                delay(LOADING_SHOW_DELAY_MS)
                if (pendingLoadingTargetIndex == targetChapterIndex
                    && pageController.durChapterIndex == targetChapterIndex) {
                    loadingShowTimestamp = System.currentTimeMillis()
                    _navigationLoading.value = NavigationLoadingState(
                        isLoading = true,
                        targetChapterIndex = targetChapterIndex,
                        targetChapterName = chapterName,
                    )
                    startTimeoutJob()
                }
            }
        }
    }

    internal fun handleNavigationLoadingComplete(chapterIndex: Int) {
        Logger.d("MainReadViewModel::handleNavigationLoadingComplete: chapterIndex=$chapterIndex")
        if (_navigationLoading.value.targetChapterIndex != chapterIndex
            && pendingLoadingTargetIndex != chapterIndex) {
            return
        }
        dismissLoadingWithMinDisplay()
    }

    internal fun handleNavigationLoadingError(chapterIndex: Int) {
        Logger.e("MainReadViewModel::handleNavigationLoadingError: chapterIndex=$chapterIndex")
        if (_navigationLoading.value.targetChapterIndex == chapterIndex
            || pendingLoadingTargetIndex == chapterIndex) {
            cancelNavLoadingJobs()
            _navigationLoading.value = NavigationLoadingState()
            ToastUtil.show(R.string.chapter_load_failed)
        }
    }

    private fun startTimeoutJob() {
        loadingTimeoutJob = viewModelScope.launch {
            delay(LOADING_TIMEOUT_MS)
            Logger.w("MainReadViewModel::navigation loading timeout, force dismiss")
            cancelNavLoadingJobs()
            _navigationLoading.value = NavigationLoadingState()
            ToastUtil.show(R.string.chapter_load_failed)
        }
    }

    private fun dismissLoadingWithMinDisplay() {
        cancelNavLoadingJobs()
        if (!_navigationLoading.value.isLoading) {
            return
        }
        val elapsed = System.currentTimeMillis() - loadingShowTimestamp
        if (elapsed >= LOADING_MIN_DISPLAY_MS) {
            _navigationLoading.value = NavigationLoadingState()
        } else {
            val remaining = LOADING_MIN_DISPLAY_MS - elapsed
            loadingMinDisplayJob = viewModelScope.launch {
                delay(remaining)
                _navigationLoading.value = NavigationLoadingState()
            }
        }
    }

    private fun cancelNavLoadingJobs() {
        loadingShowJob?.cancel()
        loadingShowJob = null
        loadingTimeoutJob?.cancel()
        loadingTimeoutJob = null
        loadingMinDisplayJob?.cancel()
        loadingMinDisplayJob = null
        pendingLoadingTargetIndex = -1
    }

    private fun cancelScrollLoadingJobs() {
        scrollLoadingShowJob?.cancel()
        scrollLoadingShowJob = null
        scrollLoadingTimeoutJob?.cancel()
        scrollLoadingTimeoutJob = null
        scrollLoadingMinDisplayJob?.cancel()
        scrollLoadingMinDisplayJob = null
    }

    private fun cancelLoadingJobs() {
        cancelNavLoadingJobs()
        cancelScrollLoadingJobs()
    }

    override fun onContinuousScrollLoadingChanged(isLoading: Boolean) {
        if (isLoading) {
            // Once content is painted in LOAD_SUCCESS with pages present, never regress to a blocking overlay.
            if (_uiState.value is BookReaderUiState.LOAD_SUCCESS && pageProvider.mergedPages.value.isNotEmpty()) {
                return
            }
            cancelScrollLoadingJobs()
            scrollLoadingShowJob = viewModelScope.launch {
                delay(LOADING_SHOW_DELAY_MS)
                if (_uiState.value is BookReaderUiState.LOAD_SUCCESS && pageProvider.mergedPages.value.isNotEmpty()) {
                    return@launch
                }
                scrollLoadingShowTimestamp = System.currentTimeMillis()
                _continuousScrollLoading.value = true
                scrollLoadingTimeoutJob = viewModelScope.launch {
                    delay(LOADING_TIMEOUT_MS)
                    Logger.w("MainReadViewModel::continuous scroll loading timeout")
                    cancelScrollLoadingJobs()
                    _continuousScrollLoading.value = false
                }
            }
        } else {
            scrollLoadingShowJob?.cancel()
            scrollLoadingShowJob = null
            dismissContinuousScrollLoadingMinDisplay()
        }
    }

    private fun dismissContinuousScrollLoadingMinDisplay() {
        cancelScrollLoadingJobs()
        if (!_continuousScrollLoading.value) return
        val elapsed = System.currentTimeMillis() - scrollLoadingShowTimestamp
        if (elapsed >= LOADING_MIN_DISPLAY_MS) {
            _continuousScrollLoading.value = false
        } else {
            scrollLoadingMinDisplayJob = viewModelScope.launch {
                delay(LOADING_MIN_DISPLAY_MS - elapsed)
                _continuousScrollLoading.value = false
            }
        }
    }

    fun resetReadingSession() {
        isReadingSessionActive = false
        lastLocatorChangeTime = 0L
    }

    override fun onCleared() {
        com.wxn.reader.presentation.bookReader.BookOpenPreWarmer.isReaderActive = false
        autoReadController.stop()
        // v2（仲裁方案 §3.2.4 + 审查 N10）：离开阅读页时自动阅读可能仍在运行（H-9 路径）。
        // viewModelScope 已取消 → updateScrollType（launch 于 viewModelScope）不可用，
        // 持久化恢复改走应用级作用域；揭页状态对单例 PageViewController 同步复位，
        // 防止 isAutoPage/fraction 泄漏进下一次阅读会话（PageViewController 为 @Singleton）。
        pageController.isAutoPage = false
        pageController.autoPageProgressFraction = 0f
        (pageController.callBack as? PageView)?.invalidate()
        //与 finishAutoReadSession 对称（F2）：exit() 自带幂等复位（六轮 N15 语义）；
        //viewModelScope 已取消 → 恢复走应用级作用域直连 readerPrefsUtil（不经 updateScrollType 钩子）
        sessionTracker.exit()?.let { original ->
            Coroutines.scope().launch { readerPrefsUtil.updateScrollType(original) }
        }
        searchJob?.cancel()
        prefetchChapterJob?.cancel()
        windowLoadJob?.cancel()
        Logger.i("MainReadViewModel::onCleared:ownerToken=$pageControllerOwnerToken")
        pageController.navigationLoadingListener = null
        if (pageController.clickListener === this) {
            pageController.clickListener = null
        }
        if (pageController.callBack === pageProvider) {
            pageController.callBack = null
        }
        cancelLoadingJobs()
        pageController.clear(pageControllerOwnerToken)
        pageController.scope.launchIO { pageProvider.clear() }
        currentDayStartTime = 0
//        _initialLocator.value = null
        _currentBookId.value = null
        // O2 修订：删除 _uiState = Loading 复位。新 VM init 时 _uiState 初始值本就是 Loading，
        // 复位是冗余的；且 Activity 销毁重建时与 rememberSaveable 持久化的 showState 冲突。
        _book.value = null
        isReadingSessionActive = false
        lastLocatorChangeTime = 0L

        // K4：通知触发2评估（HomeViewModel 收到后检查连续天数）
        reviewPromptManager.notifyReadingSessionEnded()

        super.onCleared()
        Logger.i("MainReadViewModel::onCleared")
    }

    override fun onCenterClick() {
        _showMenu.value = !_showMenu.value
    }

    override fun hideMenu() {
        _showMenu.value = false
    }

    override fun showMenu() {
        _showMenu.value = true
    }

    fun onChapterClick(chapter: BookChapter) {
        com.wxn.reader.data.source.local.PerfColorTelemetry.markManualChapterJump()
        val totalChapters = allChapters.size.coerceAtLeast(1)
        val safeChapterIdx = chapter.chapterIndex.coerceIn(0, totalChapters - 1)
        val isMdOrTxt = isMarkdownOrTextBook(_book.value)
        val validChapterProg = !isMdOrTxt &&
            chapter.chapterProgress.isFinite() &&
            chapter.chapterProgress in 0f..1.0f &&
            (safeChapterIdx == 0 || chapter.chapterProgress > 0f) &&
            (totalChapters <= 1 || safeChapterIdx >= totalChapters - 1 || chapter.chapterProgress < 0.995f)
        val immediateProg = if (validChapterProg) {
            chapter.chapterProgress.toDouble().coerceIn(0.0, 1.0)
        } else {
            computeMdTxtProgression(safeChapterIdx, 0, 1)
        }
        _curChapterIndex.value = safeChapterIdx
        _curChapterName.value = chapter.chapterName.ifBlank { getChapterName(safeChapterIdx) }
        _readProgression.value = immediateProg
        pageController.changeChapter(chapter.chapterIndex)
        if (_chapterTranslationState.value.displayMode != com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL) {
            cancelChapterPrefetch(clearPendingReady = true)
            loadTranslatedChapterWindow(anchorChapterIndex = chapter.chapterIndex, resetScroll = true)
        }
    }

    /***
     * 点击link链接跳转到对应章节
     */
    override fun onLinkClick(href: String?, clickX: Float, clickY: Float) {
        Logger.d("MainReaderViewModel::onLinkClick:href=$href")
        if (!href.isNullOrEmpty()) {
            if (href.startsWith("http")) {
                //跳转到h5界面显示
                _outHref.value = href
                _showOutHrefDialog.value = true
            } else {
                val curIndex = curChapterIndex.value
                val currentChapter: BookChapter? = chapterByIndexCache[curIndex]
                if (currentChapter == null) {
                    Logger.d("MainReaderViewModel::onLinkClick:currentChapter is null")
                    return
                }
                val currentChapterSrc = currentChapter.srcName
                if (currentChapterSrc.isNullOrEmpty()) {
                    Logger.e("MainReaderViewModel::onLinkClick:currentChapter src is null")
                    return
                }

                // 检查 href 是否与某个章节的 srcName 完全匹配（章节级链接）
                val directChapterMatch = cachedChaptersSnapshot.firstOrNull {
                    it.srcName?.equals(href, ignoreCase = true) == true
                }
                if (directChapterMatch != null) {
                    Logger.i("MainReaderViewModel::onLinkClick:href matches chapter srcName, chapter=${directChapterMatch.chapterIndex}")
                    if (directChapterMatch.chapterIndex != curIndex) {
                        pageController.changeChapter(directChapterMatch.chapterIndex)
                    } else {
                        pageController.gotoChapterStart()
                    }
                    return
                }

                // 解析 href 的文件名部分，判断是否为同章节锚点
                val (hrefSrcName, _) = JumpHelper.parseHrefForFileCheck(href)
                val isSameFileLink = JumpHelper.isSameFile(hrefSrcName, currentChapterSrc) //同一个章节中的锚点

                val linkContent: String? = if (isSameFileLink) {
                    pageController.findLinkContent(href)
                } else {
                    null
                }
                //TODO 这里是否显示注释的弹窗， 需要有更完善的判断机制
                if (!linkContent.isNullOrEmpty()) {                                                 //本章节中的注释
                    Logger.d("MainReadViewModel:onLinkClick:linkContent=${linkContent}")
                    if (clickX >= 0 && clickY >= 0) {
                        _clickedLinkContent.value = LinkedContent(linkContent, clickX, clickY)
                    }
                } else {                                                                            //需要跳转到其他章节
                    var targetSrcName = ""
                    var targetAnchorId = ""
                    if (href.contains("#")) {
                        val hrefParts = href.split("#")
                        if (hrefParts.size == 2) {
                            targetSrcName = hrefParts[0]
                            targetAnchorId = hrefParts[1]
                        }
                    } else {
                        targetSrcName = href
                    }

                    val chapters = cachedChaptersSnapshot
                    if (chapters.isEmpty()) {
                        Logger.w("MainReaderViewModel::onLinkClick:chapters not loaded yet, skip")
                        return
                    }

                    val targetChapter = JumpHelper.findTargetChapter(chapters, targetSrcName, targetAnchorId, href)
                    if (targetChapter != null) {
                        Logger.i("MainReaderViewModel::onLinkClick:found target chapter=${targetChapter.chapterIndex}, srcName=${targetChapter.srcName}")

                        if (targetChapter.chapterIndex == curIndex) { //目标章节就是当前章节
                            if (targetAnchorId.isNotEmpty()) { //而且其锚点id不为空，则在当前章节中跳转到锚点
                                pageController.locateAnchorInCurrentChapter(targetAnchorId)
                            }
                        } else { //不是当前章节
                            if (targetAnchorId.isNotEmpty()) {  //有锚点，则先跳转到章节，然后在解析到章节数据之后，再跳转到目标锚点页面位置
                                pageController.changeChapterWithAnchor(targetChapter.chapterIndex, targetAnchorId)
                            } else {  //没有锚点，则直接跳转到目前章节即可
                                pageController.changeChapter(targetChapter.chapterIndex)
                            }
                        }
                    } else {
                        Logger.w("MainReaderViewModel::onLinkClick:href=$href, no target chapter found")
                    }
                }
            }
        }
    }



    /***
     * 滑动切换界面，或者跳转切换界面时，通知进度刷新
     */
    override fun onPageChange() {
        autoReadController.onPageCommitted()
        _autoReadPageChars.value = pageController.currentPage()?.text?.length ?: 0
        val curChapter = pageController.textChapter(0)
        val curChapterIndex = pageController.durChapterIndex
        val curPageInChpaterIndex = pageController.durPageIndex
        Logger.d("MainReadViewModel:onPageChange:chapter.index=${curChapterIndex},page.index=${pageController.durPageIndex}")
        val isMdOrTxt = isMarkdownOrTextBook(_book.value)
        if (isMdOrTxt) {
            _showProgressBar.value = true
        }
        val newProgression = resolveChapterProgression(
            chapter = curChapter,
            rawProgression = pageController.progression,
            chapterIndex = curChapterIndex,
            pageIndex = curPageInChpaterIndex,
            pageSize = curChapter?.pageSize ?: 1,
        )

        if (curChapter != null) {
            _readProgression.value = newProgression
            _curChapterIndex.value = curChapterIndex
            _curChapterName.value = curChapter.title
            _isBookmarked.value =
                (curChapter.pages.getOrNull(pageController.durPageIndex)?.bookmarkId ?: -1) > 0
            _enableTts.value = !pageController.currentPage()?.text.isNullOrEmpty()
            refreshInfoBarPage()
            val activeBook = _book.value
            val curBookId = activeBook?.id
            val safeProgression = if (newProgression.isFinite()) newProgression.coerceIn(0.0, 1.0) else 0.0
            val rawProgress = (safeProgression * 100.0).toFloat().coerceIn(0f, 100f)
            val fallbackProgress = activeBook?.progress?.takeIf { it.isFinite() }?.coerceIn(0f, 100f) ?: 0f
            val hasCorruptedProgress = activeBook != null && (!activeBook.progress.isFinite() || activeBook.progress > 100f)
            val safeProgress = if (
                rawProgress <= 0f &&
                fallbackProgress in 0.01f..100f &&
                (!pageController.hasFinishedInitialPosition || curChapterIndex > 0 || curPageInChpaterIndex > 0)
            ) {
                fallbackProgress
            } else {
                rawProgress
            }
            if (curBookId != null && activeBook != null) {
                val shouldUpdateBook = hasCorruptedProgress ||
                    kotlin.math.abs(activeBook.progress - safeProgress) >= 0.05f ||
                    activeBook.scrollIndex != curChapterIndex ||
                    activeBook.scrollOffset != curPageInChpaterIndex
                if (shouldUpdateBook) {
                    _book.value = activeBook.copy(
                        progress = safeProgress,
                        scrollIndex = curChapterIndex,
                        scrollOffset = curPageInChpaterIndex,
                    )
                }
                val needsDbSync = isMdOrTxt ||
                    hasCorruptedProgress ||
                    kotlin.math.abs(activeBook.progress - safeProgress) >= 0.1f
                if (needsDbSync && !(safeProgress <= 0f && fallbackProgress > 0f && !pageController.hasFinishedInitialPosition)) {
                    viewModelScope.launchIO {
                        pageController.updateProgressFieldsUseCase(
                            bookId = curBookId,
                            lastOpened = System.currentTimeMillis(),
                            scrollIndex = curChapterIndex,
                            scrollOffset = curPageInChpaterIndex,
                            progress = safeProgress,
                        )
                    }
                }
            }
        }

        val isLastPage = if (curChapter != null) {
                (curChapterIndex >= curChapter.chaptersSize - 1 && curPageInChpaterIndex >= curChapter.pageSize - 1)
            } else {
                false
            }
        val totalChapters = allChapters.size.coerceAtLeast(curChapter?.chaptersSize ?: 1)
        val isGenuineFinished = newProgression >= 0.995 &&
            (totalChapters <= 1 || curChapterIndex >= totalChapters - 1)

        _selectionVisibleOnPage.value = pageController.isSelectionOnCurrentPage()

        viewModelScope.launchIO {
            if (isReadingSessionActive) {
                updateReadingTime()
            } else {
                isReadingSessionActive = true
                lastLocatorChangeTime = System.currentTimeMillis()
            }
            updateStartReadingDate() //尝试更新开始阅读时间

            if (isGenuineFinished || (isLastPage && newProgression >= 0.995)) {  //尝试更新结束阅读时间
                updateEndReadingDate()
                // F1：此分支在 curBook(:1458) 声明之前，作用域内无 curBook，单独读取 _book.value
                // E1：进程内 Set 去重，防与 isLastPage 分支重复通知
                // P1-2：仅 readingStatus 非 FINISHED 时触发（跨 session 重复打开已读完的书不再误触发）
                val book = _book.value
                if (book != null
                    && book.readingStatus != ReadingStatus.FINISHED.value
                    && notifiedBookIds.add(book.id)) {
                    reviewPromptManager.notifyBookFinished(book.id, book.wordCount)
                }
            }

            var curBook = _book.value ?: return@launchIO
            val readingStatus = curBook.readingStatus ?: 0

            //更新阅读状态
            if (readingStatus == 0) {
                val targetStatus = if (isGenuineFinished || isLastPage) {
                    ReadingStatus.FINISHED
                } else {
                    ReadingStatus.IN_PROGRESS
                }
                curBook = curBook.copy(readingStatus = targetStatus.value)
                _book.value = curBook
                updateReadingStatusUseCase(curBook.id, targetStatus)
            } else if ((isGenuineFinished || isLastPage) && readingStatus != ReadingStatus.FINISHED.value) {
                curBook = curBook.copy(readingStatus = ReadingStatus.FINISHED.value)
                _book.value = curBook
                updateReadingStatusUseCase(curBook.id, ReadingStatus.FINISHED)
                // E1：isLastPage 跃迁为 FINISHED 的那一刻发 trigger（D5 best-effort）
                if (notifiedBookIds.add(curBook.id)) {
                    reviewPromptManager.notifyBookFinished(curBook.id, curBook.wordCount)
                }
            } else if (!isGenuineFinished && !isLastPage && readingStatus == ReadingStatus.FINISHED.value) {
                curBook = curBook.copy(readingStatus = ReadingStatus.IN_PROGRESS.value)
                _book.value = curBook
                updateReadingStatusUseCase(curBook.id, ReadingStatus.IN_PROGRESS)
            }
        }
    }

    @Volatile
    private var selectedLocator: Locator? = null

    private var pendingSentenceText: String? = null

    /***
     * click one annotation then show out TextToolbar
     */
    override fun onCheckedAnnotation(annotationIds: List<String>, rect: RectF) {
        Logger.d("MainReadViewModel::onCheckedAnnotation:annotationIds=$annotationIds,retc=$rect")
        viewModelScope.launch {
            val curAnnotations = _annotations.firstOrNull() ?: return@launch
            val targetAnnotations = curAnnotations.filter {
                annotationIds.contains(it.id.toString())
            }
            if (targetAnnotations.isNotEmpty()) {
                checkedAnnotations.clear()
                checkedAnnotations.addAll(targetAnnotations)

                val targetAnnotation = targetAnnotations.firstOrNull()
                _selectedAnnotation.value = targetAnnotation
                val locator = targetAnnotation?.locatorInfo ?: return@launch
                selectedLocator = locator
                _textToolbarRect.value = rect.toRect()
                showColorSelectionPanel(true)
                textToolbarOpen(true)
            }
        }
    }

    override fun onCheckedNote(noteId: String, rect: RectF) {
        viewModelScope.launch {
            val curNotes = _notes.firstOrNull() ?: return@launch
            val targetNote = curNotes.firstOrNull {
                it.id == noteId.toLongOrNull()
            }
            if (targetNote != null) {
                _selectedNote.value = targetNote
            }
            Logger.d("MainReadViewModel::onCheckedNote::noteId=$noteId,targetNote[$targetNote]")
        }
    }

    private var checkedAnnotationJob: Job? = null

    fun onContinuousScrollCheckedAnnotation(annotationIds: List<String>, rect: RectF) {
        checkedAnnotationJob?.cancel()
        checkedAnnotationJob = viewModelScope.launch {
            val curAnnotations = _annotations.firstOrNull() ?: return@launch
            val targetAnnotations = curAnnotations.filter {
                annotationIds.contains(it.id.toString())
            }
            if (targetAnnotations.isNotEmpty()) {
                checkedAnnotations.clear()
                checkedAnnotations.addAll(targetAnnotations)
                _selectedAnnotation.value = targetAnnotations.firstOrNull()
                _textToolbarRect.value = rect.toRect()
                showColorSelectionPanel(true)
                _isShowTextToolbar.value = true
                _selectionVisibleOnPage.value = true
                targetAnnotations.firstOrNull()?.locatorInfo?.let { selectedLocator = it }
                hideMenu()
            }
        }
    }

    /***
     * 点选不同的TextToolbar 按钮时，
     * 判断当前选中的标注是否 是 对应的标注
     */
    fun onShowTextAnnotationAction(type: AnnotationType) {
        viewModelScope.launch {
            if (_selectedAnnotation.value?.type != type) {
                _selectedAnnotation.value = checkedAnnotations.firstOrNull {
                    it.type == type
                }
            }
        }
    }

    override fun onSelectedText(startX: Float, startY: Float, endX: Float, endY: Float) {

        val rect = Rect(startX.toInt(), startY.toInt(), endX.toInt(), endY.toInt())
        _textToolbarRect.value = rect

        selectedLocator = null
        pendingSentenceText = null
        val locator = this.pageController.getSelectedLocator()
        if (locator != null) {
            selectedLocator = locator
            pendingSentenceText = extractSentenceText(locator)
        }
        Logger.d("MainReadViewModel:onSelectedText:[$selectedLocator],rect=$rect")
        if (selectedLocator != null) {
            showColorSelectionPanel(false)
            textToolbarOpen(true)
            hideMenu()
        }
    }

    fun onContinuousScrollTextSelected(
        startX: Float, startY: Float,
        endX: Float, endY: Float
    ) {
        onSelectedText(
            startX, startY,
            endX, endY
        )
        _selectionVisibleOnPage.value = true
    }

    fun handleHighlight(color: ComposeColor) {
        val bookid = _currentBookId.value ?: return
        val locator = selectedLocator ?: return
        Logger.d("MainReadViewModel:handleHighlight,locator=$locator")
        selectedLocator = null
        val colorStr: String = color.toStringColor()
        viewModelScope.launch {
            textToolbarOpen(false)
            cancelTextSelected()
            val conflictAnnotations = emptyList<BookAnnotation>()
            val newAnnotation = BookAnnotation(
                bookId = bookid,
                locator = locator.toJsonString(),
                color = colorStr,
                note = null,
                type = AnnotationType.HIGHLIGHT
            )
            val annotationId = addAnnotationUseCase(newAnnotation)
            val newAnnotation2 = newAnnotation.copy(id = annotationId)
            _annotations.value += newAnnotation2
            _selectedAnnotation.value = newAnnotation2
            currentBookId.value?.let { loadAnnotations(it) }
            pageController.updateChapter(newAnnotation2, null, null, conflictAnnotations)
            updateHighlinesAndUnderlines()
        }
    }

    fun updateHighlinesAndUnderlines() {
        _highlights.value = _annotations.value.filter {
            it.type == AnnotationType.HIGHLIGHT
        }.reversed()

        _underlines.value = _annotations.value.filter {
            it.type == AnnotationType.UNDERLINE
        }.reversed()
    }

    fun handleNote() {
        _showNoteDialog.value = true
    }

    fun handleUnderline(color: ComposeColor) {
        Logger.d("MainReadViewModel:handleUnderline")
        val bookid = _currentBookId.value ?: return
        val locator = selectedLocator ?: return
        val colorStr: String = color.toStringColor()
        Logger.d("MainReadViewModel:handleUnderline:bookid=$bookid, locator=${locator}, color=$colorStr")
        selectedLocator = null
        viewModelScope.launch {
            textToolbarOpen(false)
            cancelTextSelected()
            val conflictAnnotations = emptyList<BookAnnotation>()

            val newAnnotation = BookAnnotation(
                bookId = bookid,
                locator = locator.toJsonString(),
                color = colorStr,
                note = null,
                type = AnnotationType.UNDERLINE
            )
            val annotationId = addAnnotationUseCase(newAnnotation)
            val newAnnotation2 = newAnnotation.copy(id = annotationId)
            _annotations.value += newAnnotation2
            _selectedAnnotation.value = newAnnotation2
            currentBookId.value?.let { loadAnnotations(it) }
            pageController.updateChapter(newAnnotation2, null, null, conflictAnnotations)
            updateHighlinesAndUnderlines()

        }
    }

    override fun onSelectedCancel() {
        Logger.i("MainReadViewModel::onSelectedCancel")
        textToolbarOpen(false)
        _textToolbarRect.value = Rect(0, 0, 0, 0)
    }

    override suspend fun updateReadingTime(force: Boolean) {
        val currentTime = System.currentTimeMillis()
        if (lastLocatorChangeTime != 0L) {
            val sessionDuration = currentTime - lastLocatorChangeTime
            if (force || sessionDuration >= 3000) {
                updateBookReadingTime(sessionDuration)
                updateReadingActivity(sessionDuration)
                lastLocatorChangeTime = currentTime
            }
        } else {
            lastLocatorChangeTime = currentTime
        }
    }

    private suspend fun updateStartReadingDate() {
        val book = _book.value ?: return
        if (book.startReadingDate == null) {
            val startDate = System.currentTimeMillis()
            updateStartReadingDateUseCase(book.id, startDate)
            _book.value = book.copy(startReadingDate = startDate)
        }
    }

    private suspend fun updateEndReadingDate() {
        val book = _book.value ?: return
        if (book.endReadingDate == null) {
            val endDate = System.currentTimeMillis()
            updateEndReadingDateAndStatusUseCase(book.id, endDate, ReadingStatus.FINISHED)
            _book.value =
                book.copy(endReadingDate = endDate, readingStatus = ReadingStatus.FINISHED.value)
        }
    }

    private suspend fun updateBookReadingTime(sessionDuration: Long) {
        currentBookId.value?.let { bookId ->
            incrementReadingTimeUseCase(bookId, sessionDuration)
        }
    }

    private suspend fun updateReadingActivity(sessionDuration: Long) {
        // 每次重新计算当前日期，避免跨天问题
        val currentDate = Calendar.getInstance().apply {
            timeInMillis = System.currentTimeMillis()
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        incrementReadingActivityTimeUseCase(currentDate, sessionDuration)
    }

    private var lastCachedScrollBookId: Long = -1L
    private var lastCachedScrollChapter: Int = -1
    private var lastCachedScrollPage: Int = -1
    @Volatile
    private var lastScrollDbSyncTimeMs: Long = 0L
    @Volatile
    private var lastScrollDbSyncedProgress: Float = -1f

    fun persistScrollProgressOnExit(chapterIndex: Int, pageIndex: Int) {
        val activeBook = _book.value ?: return
        val bookId = activeBook.id
        if (bookId <= 0L) return
        val targetChapter = pageController.getCachedChapter(chapterIndex)
            ?: pageController.curTextChapter?.takeIf { it.position == chapterIndex }
        val pageSize = targetChapter?.pageSize ?: 1
        val resolvedProg = resolveChapterProgression(
            chapter = targetChapter,
            rawProgression = _readProgression.value,
            chapterIndex = chapterIndex,
            pageIndex = pageIndex,
            pageSize = pageSize,
        )
        val safeProgress = (resolvedProg * 100.0).toFloat().coerceIn(0f, 100f)
        val totalChapters = allChapters.size.coerceAtLeast(targetChapter?.chaptersSize ?: 1)
        val isGenuineFinished = resolvedProg >= 0.995 && (totalChapters <= 1 || chapterIndex >= totalChapters - 1)
        viewModelScope.launchIO {
            pageController.updateProgressFieldsUseCase(
                bookId = bookId,
                lastOpened = System.currentTimeMillis(),
                scrollIndex = chapterIndex.coerceAtLeast(0),
                scrollOffset = pageIndex.coerceAtLeast(0),
                progress = safeProgress,
            )
            if (!isGenuineFinished && activeBook.readingStatus == ReadingStatus.FINISHED.value) {
                updateReadingStatusUseCase(bookId, ReadingStatus.IN_PROGRESS)
            } else if (isGenuineFinished && activeBook.readingStatus != ReadingStatus.FINISHED.value) {
                updateReadingStatusUseCase(bookId, ReadingStatus.FINISHED)
            }
        }
    }

    fun updateReadingProgressionFromScroll(
        chapterIndex: Int,
        pageIndex: Int,
        pageSize: Int,
        inPageFraction: Double = 0.0,
        chapterTitle: String? = null,
    ) {
        val safePageSize = pageSize.coerceAtLeast(1)
        val safePageIdx = pageIndex.coerceIn(0, safePageSize - 1)
        val safeInPage = if (inPageFraction.isFinite()) inPageFraction.coerceIn(0.0, 1.0) else 0.0
        val targetScrollChapter = pageController.getCachedChapter(chapterIndex)
            ?: pageController.curTextChapter?.takeIf { it.position == chapterIndex }
            ?: pageController.textChapter(0)?.takeIf { it.position == chapterIndex }

        val computedProgression = if (targetScrollChapter != null &&
            targetScrollChapter.totalWordCount > 0L &&
            targetScrollChapter.wordCount <= targetScrollChapter.totalWordCount
        ) {
            val chapterStart = targetScrollChapter.chapterProgress.toDouble()
                .takeIf { it in 0.0..1.0 && (chapterIndex == 0 || it > 0.0) }
            if (chapterStart != null) {
                val effectivePageCount = targetScrollChapter.pages.size.coerceAtLeast(safePageSize).coerceAtLeast(1)
                val chapterShare = (targetScrollChapter.wordCount.toDouble() /
                    targetScrollChapter.totalWordCount.toDouble()).coerceIn(0.0, 1.0 - chapterStart)
                val inChapterFrac = if (effectivePageCount > 1) {
                    ((safePageIdx + safeInPage) / effectivePageCount.toDouble()).coerceIn(0.0, 1.0)
                } else {
                    safeInPage
                }
                (chapterStart + chapterShare * inChapterFrac).coerceIn(0.0, 1.0)
            } else {
                -1.0
            }
        } else {
            val totalChapters = allChapters.size.coerceAtLeast(1)
            val safeChapter = chapterIndex.coerceIn(0, totalChapters - 1)
            if (totalChapters == 1) {
                ((safePageIdx + safeInPage) / safePageSize.toDouble()).coerceIn(0.0, 1.0)
            } else {
                val chapterStart = safeChapter.toDouble() / totalChapters.toDouble()
                val chapterSpan = 1.0 / totalChapters.toDouble()
                val inChapter = ((safePageIdx + safeInPage) / safePageSize.toDouble()).coerceIn(0.0, 1.0)
                (chapterStart + chapterSpan * inChapter).coerceIn(0.0, 1.0)
            }
        }

        updateProgressionFromScroll(
            progression = computedProgression,
            chapterIndex = chapterIndex,
            pageIndex = safePageIdx,
            chapterTitle = chapterTitle,
        )
    }

    fun jumpRelativeChapterFromToolbar(delta: Int): Boolean {
        val chapters = cachedChaptersSnapshot.ifEmpty { allChapters }
        if (chapters.isEmpty()) return false
        val currentChIdx = _curChapterIndex.value.takeIf { it >= 0 } ?: pageController.durChapterIndex
        val currentPos = chapterPosByIndexCache[currentChIdx]
            ?: chapters.indexOfFirst { it.chapterIndex == currentChIdx }.takeIf { it >= 0 }
            ?: currentChIdx.coerceIn(0, chapters.lastIndex)
        val targetPos = (currentPos + delta).coerceIn(0, chapters.lastIndex)
        if (targetPos == currentPos) return false
        val targetChapter = chapters[targetPos]
        val targetChapterIndex = targetChapter.chapterIndex
        val immediateProg = targetChapter.chapterProgress.toDouble()
            .takeIf { it.isFinite() && it in 0.0..1.0 && (targetChapterIndex == 0 || it > 0.0) }
            ?: (targetPos.toDouble() / chapters.size.coerceAtLeast(1).toDouble()).coerceIn(0.0, 1.0)

        _curChapterIndex.value = targetChapterIndex
        _curChapterName.value = targetChapter.chapterName.ifBlank { getChapterName(targetChapterIndex) }
        _readProgression.value = immediateProg
        _showProgressBar.value = true

        if (_readerPreferences.value.scroll == 6) {
            pageProvider.setPendingJump(targetChapterIndex, 0)
        }
        pageController.changeChapter(targetChapterIndex, immediateProg)
        if (_chapterTranslationState.value.displayMode != com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL) {
            cancelChapterPrefetch(clearPendingReady = true)
            loadTranslatedChapterWindow(anchorChapterIndex = targetChapterIndex, resetScroll = true)
        }
        return true
    }

    fun updateProgressionFromScroll(progression: Double, chapterIndex: Int, pageIndex: Int, chapterTitle: String? = null) {
        val isMdOrTxt = isMarkdownOrTextBook(_book.value)
        if (isMdOrTxt && !_showProgressBar.value) {
            _showProgressBar.value = true
        }
        val targetChapter = pageController.getCachedChapter(chapterIndex)
            ?: pageController.curTextChapter?.takeIf { it.position == chapterIndex }
            ?: pageController.textChapter(0)?.takeIf { it.position == chapterIndex }
        val pageSize = targetChapter?.pageSize
            ?: pageProvider.mergedPages.value.firstOrNull { it.chapterIndex == chapterIndex }?.chapterPageSize
            ?: 1
        val resolvedProgression = resolveChapterProgression(
            chapter = targetChapter,
            rawProgression = progression,
            chapterIndex = chapterIndex,
            pageIndex = pageIndex,
            pageSize = pageSize,
        )
        if (_readProgression.value != resolvedProgression) {
            _readProgression.value = resolvedProgression
        }
        if (_curChapterIndex.value != chapterIndex) {
            _curChapterIndex.value = chapterIndex
        }
        val activeBook = _book.value
        val resolvedChapterName = chapterTitle ?: getChapterName(chapterIndex)
        com.wxn.reader.data.source.local.PerfColorTelemetry.onChapterDisplayed(
            bookId = activeBook?.id ?: -1L,
            chapterIndex = chapterIndex,
            chapterName = resolvedChapterName,
        )
        if (chapterTitle != null) {
            if (_curChapterName.value != chapterTitle) _curChapterName.value = chapterTitle
        } else {
            val chapter = pageController.textChapter(0)
            if (chapter != null && _curChapterName.value != chapter.title) {
                _curChapterName.value = chapter.title
            }
        }
        val chapter = pageController.textChapter(0)
        if (chapter != null && chapter.position == chapterIndex) {
            val bookmarked = (chapter.pages?.getOrNull(pageIndex)?.bookmarkId ?: -1) > 0
            if (_isBookmarked.value != bookmarked) _isBookmarked.value = bookmarked
        }
        val activeBookId = activeBook?.id ?: -1L
        val safeProgress = (resolvedProgression * 100.0).toFloat().coerceIn(0f, 100f)
        val totalChapters = allChapters.size.coerceAtLeast(targetChapter?.chaptersSize ?: 1)
        val isGenuineFinished = resolvedProgression >= 0.995 && (totalChapters <= 1 || chapterIndex >= totalChapters - 1)
        if (activeBook != null) {
            val nextStatus = when {
                isGenuineFinished -> ReadingStatus.FINISHED.value
                activeBook.readingStatus == ReadingStatus.FINISHED.value -> ReadingStatus.IN_PROGRESS.value
                (activeBook.readingStatus ?: 0) == 0 -> ReadingStatus.IN_PROGRESS.value
                else -> activeBook.readingStatus
            }
            if (kotlin.math.abs(activeBook.progress - safeProgress) >= 0.05f ||
                activeBook.scrollIndex != chapterIndex ||
                activeBook.scrollOffset != pageIndex ||
                activeBook.readingStatus != nextStatus
            ) {
                _book.value = activeBook.copy(
                    progress = safeProgress,
                    scrollIndex = chapterIndex,
                    scrollOffset = pageIndex,
                    readingStatus = nextStatus,
                )
            }
            val nowMs = System.currentTimeMillis()
            if (activeBookId > 0L &&
                (nowMs - lastScrollDbSyncTimeMs >= 1500L ||
                    lastScrollDbSyncedProgress < 0f ||
                    kotlin.math.abs(lastScrollDbSyncedProgress - safeProgress) >= 1f ||
                    activeBook.readingStatus != nextStatus)
            ) {
                lastScrollDbSyncTimeMs = nowMs
                lastScrollDbSyncedProgress = safeProgress
                val prevStatus = activeBook.readingStatus
                viewModelScope.launchIO {
                    pageController.updateProgressFieldsUseCase(
                        bookId = activeBookId,
                        lastOpened = nowMs,
                        scrollIndex = chapterIndex,
                        scrollOffset = pageIndex,
                        progress = safeProgress,
                    )
                    if (nextStatus != null && nextStatus != prevStatus) {
                        val statusEnum = if (nextStatus == ReadingStatus.FINISHED.value) {
                            ReadingStatus.FINISHED
                        } else {
                            ReadingStatus.IN_PROGRESS
                        }
                        updateReadingStatusUseCase(activeBookId, statusEnum)
                    }
                }
            }
        }
        val activeTextChapter = targetChapter ?: pageController.curTextChapter
        if (activeBook != null &&
            activeTextChapter != null &&
            allChapters.isNotEmpty() &&
            activeTextChapter.pages.isNotEmpty() &&
            (activeBookId != lastCachedScrollBookId ||
                chapterIndex != lastCachedScrollChapter ||
                pageIndex != lastCachedScrollPage)
        ) {
            lastCachedScrollBookId = activeBookId
            lastCachedScrollChapter = chapterIndex
            lastCachedScrollPage = pageIndex
            val snapshotChapters = cachedChaptersSnapshot
            val styleVer = ChapterProvider.styleVersion.get()
            val w = ChapterProvider.viewWidth
            val h = ChapterProvider.viewHeight
            viewModelScope.launch(Dispatchers.Default) {
                BookOpenMemoryCache.put(
                    book = activeBook.copy(
                        scrollIndex = chapterIndex,
                        scrollOffset = pageIndex,
                        progress = safeProgress,
                    ),
                    chapters = snapshotChapters,
                    activeChapterIndex = chapterIndex,
                    activeTextChapter = activeTextChapter,
                    styleVersion = styleVer,
                    layoutWidth = w,
                    layoutHeight = h,
                )
            }
        }
    }

    fun retryLoadCurrentBook() {
        val currentBook = _book.value
        val bookId = currentBook?.id ?: _currentBookId.value ?: return
        if (bookId <= 0L) return
        _uiState.value = BookReaderUiState.Loading
        viewModelScope.launchIO {
            val loadedBook = currentBook ?: runCatching { getBookByIdUseCase(bookId) }.getOrNull()
            if (loadedBook == null) {
                _uiState.value = BookReaderUiState.Error(context.getString(R.string.book_file_not_found))
                return@launchIO
            }
            if (allChapters.isEmpty()) {
                val reparsed = runCatching {
                    BookHelper.getChapters(context, loadedBook.id, loadedBook.filePath, textParser)
                }.getOrNull().orEmpty()
                if (reparsed.isEmpty()) {
                    _uiState.value = BookReaderUiState.Error(context.getString(R.string.chapter_load_failed))
                    return@launchIO
                }
                val enriched = maybeEnrichEpubChaptersOnIo(loadedBook.id, loadedBook.filePath, reparsed) ?: reparsed
                replaceAllChapters(enriched)
                _showOutChapters.value = cachedChaptersSnapshot
            }
            val watchdog = viewModelScope.launch {
                delay(LOADING_TIMEOUT_MS)
                if (_uiState.value is BookReaderUiState.Loading) {
                    _uiState.value = BookReaderUiState.Error(context.getString(R.string.chapter_load_failed))
                }
            }
            pageControllerOwnerToken = pageController.resetBookActiveChapterFirst(
                book = loadedBook,
                chaptersCount = allChapters.size,
            ) { success ->
                watchdog.cancel()
                if (success) {
                    _uiState.value = BookReaderUiState.LOAD_SUCCESS
                    pageController.curTextChapter?.let { loadedChapter ->
                        BookOpenMemoryCache.put(
                            book = loadedBook,
                            chapters = cachedChaptersSnapshot,
                            activeChapterIndex = pageController.durChapterIndex,
                            activeTextChapter = loadedChapter,
                            styleVersion = ChapterProvider.styleVersion.get(),
                            layoutWidth = ChapterProvider.viewWidth,
                            layoutHeight = ChapterProvider.viewHeight,
                        )
                    }
                    viewModelScope.launchIO { pageController.loadAdjacentChaptersInBackground() }
                } else {
                    _uiState.value = BookReaderUiState.Error(context.getString(R.string.chapter_load_failed))
                }
            }
        }
    }

    /***
     * 拖动阅读进度条来改变阅读位置
     */
    fun changePageByProgress(newProgress: Double): Boolean {
        val clamped = newProgress.coerceIn(0.0, 1.0)
        if (isMarkdownOrTextBook(_book.value)) {
            val chapters = cachedChaptersSnapshot
            val totalChapters = chapters.size.coerceAtLeast(1)
            val scaled = clamped * totalChapters
            val targetIdx = scaled.toInt().coerceIn(0, totalChapters - 1)
            val targetChapterIndex = chapters.getOrNull(targetIdx)?.chapterIndex ?: targetIdx
            val inChapterFraction = if (totalChapters == 1) {
                clamped
            } else {
                (scaled - targetIdx).coerceIn(0.0, 1.0)
            }
            if (targetChapterIndex == pageController.durChapterIndex) {
                val pageSize = pageController.curTextChapter?.pageSize ?: 0
                val targetPage = if (pageSize > 1) {
                    kotlin.math.round((pageSize - 1) * inChapterFraction).toInt().coerceIn(0, pageSize - 1)
                } else {
                    0
                }
                if (_readerPreferences.value.scroll == 6) {
                    pageController.setPageIndex(targetPage)
                    pageProvider.setPendingJump(targetChapterIndex, targetPage)
                    pageProvider.upContent(0, false)
                } else {
                    pageController.setPageIndex(targetPage)
                    pageController.callBack?.upContent()
                }
            } else {
                if (_readerPreferences.value.scroll == 6) {
                    pageProvider.setPendingJump(targetChapterIndex, 0)
                }
                pageController.changeChapter(targetChapterIndex)
                if (_chapterTranslationState.value.displayMode != com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL) {
                    cancelChapterPrefetch(clearPendingReady = true)
                    loadTranslatedChapterWindow(anchorChapterIndex = targetChapterIndex, resetScroll = true)
                }
            }
            _readProgression.value = clamped
            _showProgressBar.value = true
            return true
        }
        val curTextChapter = pageController.curTextChapter ?: return false
        val chapters = cachedChaptersSnapshot
        val hasWordCount = if (curTextChapter.totalWordCount > 0L) {
            true
        } else {
            val bookWordCount = _book.value?.wordCount ?: 0L //防止 wordCount 还没有同步的问题
            if (bookWordCount > 0L) {
                curTextChapter.totalWordCount = bookWordCount
                true
            } else {
                false
            }
        }
        val hasChapterProgress = chapters.isNotEmpty() &&
            chapters.all { it.chapterProgress.isFinite() && it.chapterProgress in 0f..1.0f } &&
            chapters.any { it.chapterProgress > 0f }
        if (!hasWordCount || !hasChapterProgress) {
            if (chapters.isEmpty()) {
                ToastUtil.show(stringResource(R.string.is_load_chapter_info))
                return false
            }
            val totalChapters = chapters.size
            val scaled = clamped * totalChapters
            val targetIdx = scaled.toInt().coerceIn(0, totalChapters - 1)
            val targetChapterIndex = chapters[targetIdx].chapterIndex
            val inChapterFraction = if (totalChapters == 1) {
                clamped
            } else {
                (scaled - targetIdx).coerceIn(0.0, 1.0)
            }
            if (targetChapterIndex == pageController.durChapterIndex) {
                val pageSize = curTextChapter.pageSize
                val targetPage = if (pageSize > 1) {
                    kotlin.math.round((pageSize - 1) * inChapterFraction).toInt().coerceIn(0, pageSize - 1)
                } else {
                    0
                }
                pageController.setPageIndex(targetPage)
                if (_readerPreferences.value.scroll == 6) {
                    pageProvider.setPendingJump(targetChapterIndex, targetPage)
                    pageProvider.upContent(0, false)
                } else {
                    pageController.callBack?.upContent()
                }
            } else {
                if (_readerPreferences.value.scroll == 6) {
                    pageProvider.setPendingJump(targetChapterIndex, 0)
                }
                pageController.changeChapter(targetChapterIndex, if (hasWordCount) clamped else -1.0)
                if (_chapterTranslationState.value.displayMode != com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL) {
                    cancelChapterPrefetch(clearPendingReady = true)
                    loadTranslatedChapterWindow(anchorChapterIndex = targetChapterIndex, resetScroll = true)
                }
            }
            _readProgression.value = clamped
            _showProgressBar.value = true
            return true
        }
        var targetChapter: BookChapter? = null
        for (index in 0 until chapters.size) {
            val startProgress: Double = chapters[index].chapterProgress.toDouble()
            val endProgress: Double = if (index < chapters.size - 1) {
                chapters[index + 1].chapterProgress.toDouble()
            } else {
                1.001
            }
            if (clamped >= startProgress && clamped < endProgress) {
                targetChapter = chapters[index]
            }
        }
        if (targetChapter == null && chapters.isNotEmpty()) {
            val fallbackIdx = (clamped * chapters.size).toInt().coerceIn(0, chapters.lastIndex)
            targetChapter = chapters[fallbackIdx]
        }
        Logger.d("MainReadViewModel::changePageByProgress:newProgress[$clamped],targetChapterIndex=${targetChapter?.chapterIndex}")
        targetChapter?.chapterIndex?.let { newChapterIndex ->
            pageController.changeChapter(newChapterIndex, clamped)
            if (_chapterTranslationState.value.displayMode != com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL) {
                cancelChapterPrefetch(clearPendingReady = true)
                loadTranslatedChapterWindow(anchorChapterIndex = newChapterIndex, resetScroll = true)
            }
        }
        _readProgression.value = clamped
        return true
    }

    fun textToolbarOpen(open: Boolean = true) {
        _isShowTextToolbar.value = open
        if (open) {
            _selectionVisibleOnPage.value = pageController.isSelectionOnCurrentPage()
        } else {
            _selectionVisibleOnPage.value = false
        }
    }

    fun showColorSelectionPanel(open: Boolean = true) {
        _isShowColorSelectionPanel.value = open
    }

    fun readerUISettingsOpen(open: Boolean = true) {
        if (open) {
            yieldTtsPlayerForReaderMenu()
            _isDrawerOpen.value = false
            _showReaderSettings.value = false
            _chapterTranslationState.update { it.copy(isSheetVisible = false) }
        }
        _showReaderUISettings.value = open
    }

    fun readerSettingsOpen(open: Boolean = true) {
        if (open) {
            yieldTtsPlayerForReaderMenu()
            _isDrawerOpen.value = false
            _showReaderUISettings.value = false
            _chapterTranslationState.update { it.copy(isSheetVisible = false) }
        }
        _showReaderSettings.value = open
        if (open) {
            loadTranslatorItems()
            loadDictionaryItems()
        }
    }

    fun showReadBgList(open: Boolean = true) {
        _showReadBgList.value = open
    }

    fun noteDialogOpen(open: Boolean = true) {
        _showNoteDialog.value = open
    }

    fun clearSelectedNote() {
        _selectedNote.value = null
    }

    private var notesJob: Job? = null
    private var bookmarksJob: Job? = null
    private var annotationsJob: Job? = null

    /***
     * 加载笔记列表
     */
    private fun loadNotes(bookId: Long) {
        notesJob?.cancel()
        notesJob = viewModelScope.launch(Dispatchers.IO) {
            getNotesForBookUseCase(bookId).collect { updatedNotes ->
                _notes.value = updatedNotes.reversed()
            }
        }
    }

    /**
     * 加载书签列表
     */
    private fun loadBookmarks(bookId: Long) {
        bookmarksJob?.cancel()
        bookmarksJob = viewModelScope.launch(Dispatchers.IO) {
            getBookmarksForBookUseCase(bookId).collect { bookmarks ->
                _bookmarks.value = bookmarks.reversed()
            }
        }
    }

    /**
     * 更新笔记
     */
    fun updateNote(note: Note) {
        viewModelScope.launch {
            updateNoteUseCase(note)
            // Update the notes list immediately
            _notes.update { currentNotes ->
                currentNotes.map { if (it.id == note.id) note else it }
            }
            // Update the selected note if it's the one being edited
            _selectedNote.update { selectedNote ->
                if (selectedNote?.id == note.id) note else selectedNote
            }
            pageController.updateChapterByUpdateNote(note)
        }
    }

    /***
     * 删除笔记
     */
    fun deleteNote(note: Note) {
        viewModelScope.launch {
            deleteNoteUseCase(note)
            currentBookId.value?.let { loadNotes(it) }
            pageController.updateChapter(null, null, note, emptyList())
        }
    }

    fun addNote(noteText: String, color: ComposeColor) {
        val locator = selectedLocator ?: return
        val bookId = _currentBookId.value ?: return
        val noteColor = color.toStringColor()
        val newNote = Note(
            bookId = bookId,
            locator = locator.toJsonString(),
            selectedText = locator.text,
            note = noteText,
            color = noteColor,
            createdAt = System.currentTimeMillis(),
        )
        viewModelScope.launch {
            val newNoteId = addNotesUseCase(newNote)
            currentBookId.value?.let {
                loadNotes(it)
            }
            val newNote2 = newNote.copy(id = newNoteId)
            pageController.updateChapter(null, newNote2, null, emptyList())
            textToolbarOpen(false)
            cancelTextSelected()
            selectedLocator = null
        }
    }

    /***
     * 加载注释列表
     */
    private fun loadAnnotations(bookId: Long) {
        annotationsJob?.cancel()
        annotationsJob = viewModelScope.launch(Dispatchers.IO) {
            getAnnotationsUseCase(bookId).collect { annotationsList ->
                _annotations.value = annotationsList
                updateHighlinesAndUnderlines()
            }
        }
    }

    /***
     * 移除书签
     */
    fun deleteBookmark(bookmark: Bookmark? = null) {
        Logger.i("MainReadViewModel:deleteBookmark")
        viewModelScope.launch {
            val mark = if (bookmark == null) {
                val bookmarkId =
                    pageController.curTextChapter?.pages?.getOrNull(pageController.durPageIndex)?.bookmarkId
                        ?: return@launch
                _bookmarks.value.firstOrNull {
                    it.id == bookmarkId
                }
            } else {
                bookmark
            }
            Logger.d("MainReadViewModel:deleteBookmark:markid=${mark?.id}")
            if (mark != null) {
                deleteBookmarkUseCase(mark)
                currentBookId.value?.let { loadBookmarks(it) }
                if (pageController.updateChapterByDelBookmark(mark)) {
                    val isBookmarked =
                        (pageController.curTextChapter?.pages?.getOrNull(pageController.durPageIndex)?.bookmarkId
                            ?: -1) > 0
                    _isBookmarked.value = isBookmarked
                    Logger.d("MainReadViewModel:deleteBookmark:_isBookmarked=${isBookmarked}")
                }
            }
        }
    }

    fun addBookmark() {
        Logger.i("MainReadViewModel:addBookmark")
        val bookid = _currentBookId.value ?: return
        pageController.getCurrentPageLocator()?.let { locator ->
            viewModelScope.launch {
                val currentTime = System.currentTimeMillis()
                val newBookmark = Bookmark(
                    locator = locator.toJsonString(),
                    chapterIndex = locator.chapterIndex,
                    bookId = bookid,
                    dateAndTime = currentTime,
                    color = ComposeColor.Blue.toStringColor()
                )
                val newBookmarkId = addBookmarksUseCase(newBookmark)
                val newBookmark2 = newBookmark.copy(id = newBookmarkId)
                Logger.i("MainReadViewModel:addBookmark[${newBookmark2}]")
                currentBookId.value?.let { loadBookmarks(it) }
                if (pageController.updateChapterByAddBookmark(newBookmark2)) {
                    val isBookmarked =
                        (pageController.curTextChapter?.pages?.getOrNull(pageController.durPageIndex)?.bookmarkId
                            ?: -1) > 0
                    Logger.d("MainReadViewModel:addBookmark:isBookmarked[${isBookmarked}]")
                    _isBookmarked.value = isBookmarked
                }
            }
        }
    }

    /***
     * 删除注释
     */
    fun deleteAnnotation(annotation: BookAnnotation) {
        Logger.d("MainReaderViewModel::deleteAnnotation:${annotation}")
        viewModelScope.launch {
            deleteAnnotationUseCase(annotation)
            _annotations.update { currentAnnotations ->
                currentAnnotations.filter { it.id != annotation.id }
            }
            _selectedAnnotation.value = null
            currentBookId.value?.let { loadAnnotations(it) }
            pageController.updateChapter(null, null, null, arrayListOf(annotation))
            updateHighlinesAndUnderlines()
        }
    }

    /***
     * 更新注释
     */
    fun updateAnnotation(annotation: BookAnnotation) {
        Logger.d("MainReaderViewModel::updateAnnotation:$annotation")
        viewModelScope.launch {
            updateAnnotationUseCase(annotation)
            _annotations.update { currentAnnotations ->
                currentAnnotations.map { if (it.id == annotation.id) annotation else it }
            }
            _selectedAnnotation.value = annotation
            currentBookId.value?.let { loadAnnotations(it) }
            pageController.updateChapterByUpdateAnnotation(annotation)
            updateHighlinesAndUnderlines()
        }
    }

    fun resetReaderUIPreferences() {
        viewModelScope.launch {
            readerPrefsUtil.resetReadUiPreferences()
        }
    }

    /**
     * 切换阅读主题（switchTheme）。
     *
     * 流程（O-01 保留 Room 存档 + Q-06 防重入 + L-02 回滚）：
     * 1. 防重入：[isThemeSwitching] 为 true 时直接返回。
     * 2. saveCurrent：若当前有主题且与目标不同，把当前偏好存入 Room（reader_theme_configs）。
     * 3. loadTarget：从 Room 读取目标主题存档；无存档则用预设默认值（ReaderThemePresets）。
     * 4. 单次批量写：[ReaderPreferencesUtil.updatePreferences]（Q-10 禁逐字段 setter，避免 N 次磁盘写+upStyle 卡顿）。
     *    批量写触发单次 Flow emit → collector → updatePageViews(resetPageOffset=false) 保留阅读位置（L-01/F4-01）。
     * 5. 异常处理：catch 记录日志 + Toast 反馈（R-03）；Room 存档已写入则幂等无害（L-05 回滚顺序正确）。
     */
    fun switchTheme(themeId: String) {
        if (isThemeSwitching) return  // Q-06
        viewModelScope.launch {
            isThemeSwitching = true
            try {
                if (isPerBookMode) {
                    // ★ v12 per-book：只更新 meta.selectedThemeId，effective 流自动按新 (bookId, themeId) 重算
                    // P-CONCUR-2：不预建 snapshot 行——切到无快照的新主题时，effective 流走 preset 兜底，
                    // 用户看到该主题 preset 默认值（正确行为：切到一个没改过的主题，本就该看 preset）。
                    // 用户改设置时 saveSnapshot 自然建行。
                    // P-CONCUR-3：upsert 失败时回滚乐观更新（外层 catch 不回滚 _perBookMeta，需内层处理）
                    val bookId = currentBookId.value ?: return@launch
                    val meta = perBookMetaDao.getByBookId(bookId) ?: return@launch
                    if (meta.selectedThemeId != themeId) {
                        val newMeta = meta.copy(selectedThemeId = themeId, updatedAt = System.currentTimeMillis())
                        try {
                            _perBookMeta.value = newMeta  // 乐观更新，消除 Room 回调窗口
                            perBookMetaDao.upsert(newMeta)
                        } catch (e: Exception) {
                            _perBookMeta.value = meta  // 回滚乐观更新
                            throw e  // 重新抛出，由外层 catch 记录日志 + Toast
                        }
                    }
                    // * 标记由 applyReaderPreferences 自动维护（effective 流重算后 differsFrom 判定）
                } else {
                    // 1. saveCurrent：存档当前主题（先 Room，保证 DataStore 失败时存档幂等无害）
                    val cur = readerPrefsUtil.rawReaderPrefsFlow.firstOrNull() ?: return@launch
                    val curThemeId = cur.readerThemeId
                    if (curThemeId != null && curThemeId != themeId) {
                        readerThemeConfigDao.upsert(cur.toReaderThemeConfigEntity(curThemeId))
                    }

                    // 2. loadTarget：Room 存档 or 预设默认值
                    val target = readerThemeConfigDao.getByThemeId(themeId)?.toReaderPreferences(cur)
                        ?: com.wxn.reader.ui.theme.ReaderThemePresets.getPresetById(themeId)?.applyTo(cur)
                        ?: run {
                            Logger.w("MainReadViewModel::switchTheme unknown themeId=$themeId")
                            return@launch
                        }

                    // 3. 单次批量写（Q-10）
                    readerPrefsUtil.updatePreferences(target)
                    // 4. 刷新 * 号标识的非活跃部分
                    refreshModifiedThemeIds()
                }
            } catch (e: Exception) {
                Logger.e("MainReadViewModel::switchTheme failed: ${e.message}", e)
                ToastUtil.show(R.string.theme_update_failed)
            } finally {
                isThemeSwitching = false
            }
        }
    }

    /**
     * 切换阅读主题模式（LIGHT/DARK/AUTO，需求 3 核心）。
     *
     * **per-book 模式**：mode 与 [selectedThemeId] 一起作为 per-book 字段存于 [PerBookMetaEntity]，
     * 写 meta 不污染全局 DataStore。effective 流按新 meta.readerThemeMode 重算，自动驱动
     * SegmentedButton 选中态 / 主题过滤 / AUTO LaunchedEffect。
     *
     * **全局模式**：mode 写全局 DataStore，所有非 per-book 书跟随。
     *
     * 两分支共同尾段：若当前主题 isDark 与新模式不符 → switchTheme 到新模式的默认主题
     *（切亮→default / 切暗→amoled_black）。per-book 分支用 [perBookThemeId] 判明暗
     *（全局 readerThemeId 在 per-book 下不更新，已陈旧）。
     */
    fun updateReaderThemeMode(mode: ReaderThemeMode) {
        viewModelScope.launch {
            try {
                val newIsDark = when (mode) {
                    ReaderThemeMode.LIGHT -> false
                    ReaderThemeMode.DARK -> true
                    ReaderThemeMode.AUTO ->
                        BookApplication.app.sysIsDarkMode()
                }
                if (isPerBookMode) {
                    // ★ per-book：写 meta.readerThemeMode（不污染全局 DataStore）。
                    // 对齐 switchTheme/togglePerBookOverride 的乐观更新 + try-catch 回滚范式。
                    // P-CONCUR-3：upsert 失败时回滚 _perBookMeta，避免 UI/DB 状态分裂。
                    val bookId = currentBookId.value ?: return@launch
                    val meta = perBookMetaDao.getByBookId(bookId) ?: return@launch
                    if (meta.readerThemeMode != mode.name) {
                        val newMeta = meta.copy(
                            readerThemeMode = mode.name,
                            updatedAt = System.currentTimeMillis()
                        )
                        try {
                            _perBookMeta.value = newMeta  // 乐观更新，消除 Room 回调窗口
                            perBookMetaDao.upsert(newMeta)
                        } catch (e: Exception) {
                            _perBookMeta.value = meta  // 回滚乐观更新
                            throw e  // 重新抛出，由外层 catch 记录日志
                        }
                    }
                    // effective 流会按新 meta.readerThemeMode 重算，自动驱动 SegmentedButton/主题过滤/AUTO LaunchedEffect。
                    // 模式与当前主题明暗不符 → switchTheme 到新模式的默认主题（switchTheme 内部走 per-book 分支）。
                    val activeThemeId = perBookThemeId
                    val curIsDark = com.wxn.reader.ui.theme.ReaderThemePresets.getById(activeThemeId)?.preset?.isDark
                    if (curIsDark != null && curIsDark != newIsDark) {
                        val defaultTarget = if (newIsDark) com.wxn.reader.ui.theme.ReaderThemePresets.ID_AMOLED_BLACK
                        else com.wxn.reader.ui.theme.ReaderThemePresets.ID_DEFAULT
                        switchTheme(defaultTarget)
                    }
                } else {
                    // 全局模式：写全局 DataStore + 可能 switchTheme（原逻辑）
                    val cur = readerPrefsUtil.rawReaderPrefsFlow.firstOrNull() ?: return@launch
                    readerPrefsUtil.updateReaderThemeMode(mode)
                    val curIsDark = com.wxn.reader.ui.theme.ReaderThemePresets.getById(cur.readerThemeId)?.preset?.isDark
                    if (curIsDark != null && curIsDark != newIsDark) {
                        val defaultTarget = if (newIsDark) com.wxn.reader.ui.theme.ReaderThemePresets.ID_AMOLED_BLACK
                        else com.wxn.reader.ui.theme.ReaderThemePresets.ID_DEFAULT
                        switchTheme(defaultTarget)
                    }
                }
            } catch (e: Exception) {
                Logger.e("MainReadViewModel::updateReaderThemeMode failed: ${e.message}", e)
            }
        }
    }

    /**
     * 重置当前选中主题为预设默认值。始终有选中主题，故 readerThemeId 必非空。
     *
     * 三步顺序执行（同协程，禁止再 launch，消除 fire-and-forget 竞态）：
     * 1. 删除该主题 Room 存档（resetToThemeDefaults 原逻辑）
     * 2. 写入预设默认值到 DataStore
     * 3. 刷新非活跃主题的 * 号标识（DataStore 已写入，collector 会同步移除活跃主题的 * 号）
     *
     * 互斥守卫：[isThemeSwitching] 期间直接返回，避免切+重置并发污染 Room 存档。
     */
    fun resetCurrentTheme() {
        if (isThemeSwitching) return  // 与 switchTheme 对称的互斥守卫
        viewModelScope.launch {
            try {
                if (isPerBookMode) {
                    // ★ v12 per-book：删行 + effective 流走 preset 兜底（P-CORE-2）
                    // 删行后 snapshot 不存在 → effective 流用该主题 preset.applyTo(global) 兜底 → 显示 preset 默认值
                    // → differsFrom(preset) = false → applyReaderPreferences 自动清 *
                    // 不写"伪 reset 快照"（applyTo 不碰对齐字段，会导致对齐改动未被重置）
                    val bookId = currentBookId.value ?: return@launch
                    val themeId = perBookThemeId ?: return@launch
                    perBookThemeOverrideDao.clearForTheme(bookId, themeId)
                    // * 标记由 applyReaderPreferences 自动维护（effective 流重算后 differsFrom=false → 清 *）
                } else {
                    val cur = readerPrefsUtil.rawReaderPrefsFlow.firstOrNull() ?: return@launch
                    val themeId = cur.readerThemeId
                    if (themeId == null) {
                        Logger.w("MainReadViewModel::resetCurrentTheme no theme selected")
                        return@launch
                    }
                    val preset = com.wxn.reader.ui.theme.ReaderThemePresets.getPresetById(themeId)
                    // 无论如何先删存档（resetToThemeDefaults 原逻辑）
                    readerThemeConfigDao.deleteByThemeId(themeId)
                    if (preset != null) {
                        readerPrefsUtil.updatePreferences(preset.applyTo(cur))
                    } else {
                        // preset 缺失（极罕见，如旧版本残留 id）：仅清存档，不强写未知预设
                        Logger.w("MainReadViewModel::resetCurrentTheme preset not found for $themeId, only cleared archive")
                    }
                    // 三步必须在同一协程顺序执行：DataStore 已写入后才刷新，消除旧值竞态
                    refreshModifiedThemeIds()
                }
            } catch (e: Exception) {
                Logger.e("MainReadViewModel::resetCurrentTheme failed: ${e.message}", e)
                ToastUtil.show(R.string.theme_update_failed)
            }
        }
    }

    /**
     * AUTO 模式下系统明暗变化时，切到配对主题（需求 3）。
     * 仅当 mode==AUTO 且当前主题 isDark 与系统 isDark 不符时才切。
     * UI 层 LaunchedEffect(isSystemInDarkTheme()) 调用，debounce 由 UI 层处理。
     */
    fun applyAutoModeSwitch(systemIsDark: Boolean) {
        viewModelScope.launch {
            try {
                val cur = readerPrefsUtil.rawReaderPrefsFlow.firstOrNull() ?: return@launch
                if (cur.readerThemeMode != ReaderThemeMode.AUTO) return@launch

                val effectiveMode = if (isPerBookMode) {
                    _perBookMeta.value?.readerThemeMode?.let {
                        runCatching {
                            ReaderThemeMode.valueOf(it)
                        }.getOrNull()
                    } ?: cur.readerThemeMode
                } else cur.readerThemeMode
                if (effectiveMode != ReaderThemeMode.AUTO) return@launch

                if (isPerBookMode) {
                    // ★ v11 per-book：以 meta.selectedThemeId 为当前主题判断配对
                    val curThemeId = perBookThemeId ?: return@launch
                    val curEntry = ReaderThemePresets.getById(curThemeId) ?: return@launch
                    if (curEntry.preset.isDark == systemIsDark) return@launch
                    val paired = ReaderThemePresets.getPairedThemeId(curThemeId) ?: return@launch
                    switchTheme(paired)   // switchTheme 内部会再走 per-book 分支
                } else {
                    val curEntry = ReaderThemePresets.getById(cur.readerThemeId) ?: return@launch
                    if (curEntry.preset.isDark == systemIsDark) return@launch
                    val paired = ReaderThemePresets.getPairedThemeId(cur.readerThemeId ?: return@launch)
                    if (paired != null) switchTheme(paired)
                }
            } catch (e: Exception) {
                Logger.e("MainReadViewModel::applyAutoModeSwitch failed: ${e.message}", e)
            }
        }
    }

    /**
     * 刷新 * 号标识的【非活跃主题】部分（被微调过的非当前主题集合）。UI 在面板打开、切换主题、重置主题后调用。
     *
     * 写者职责分离（避免双写者竞态）：
     * - 【本函数负责非活跃主题】：用 Room 存档逐字段比对预设（[ReaderThemeConfigEntity.differsFrom]）。
     *   切走时 saveCurrent 无条件写入存档，但值等于预设的行会被 differsFrom 过滤，不再误判为已修改。
     * - 【活跃主题由 collector 实时派生】：见本类 init 中的 readerPrefsFlow 收集器，
     *   那里用实时 prefs 比对预设（Room 行可能缺失/过期，非真值源）。
     *
     * 本函数只替换集合中的非活跃部分，保留活跃主题的实时值，两条路径永不交叉。
     */
    fun refreshModifiedThemeIds() {
        viewModelScope.launch {
            try {
                val cur = readerPrefsUtil.rawReaderPrefsFlow.firstOrNull() ?: return@launch
                val bookId = currentBookId.value
                // P-BUG-2：per-book 模式用 perBookThemeId 作活跃主题口径（与 init collector L1213 一致）；
                // 全局模式用 cur.readerThemeId。原代码两处口径冲突导致活跃 per-book 主题被误判为非活跃。
                val activeId = if (isPerBookMode && bookId != null) perBookThemeId ?: cur.readerThemeId
                               else cur.readerThemeId
                // v12：per-book 模式读 per-book 快照表，全局模式读 Room 归档（原逻辑）
                val nonActive = if (isPerBookMode && bookId != null) {
                    // per-book：读 per_book_theme_overrides 快照，逐行 toReaderThemeConfigEntity().differsFrom(preset)
                    perBookThemeOverrideDao.observeByBookId(bookId).firstOrNull()
                        ?.asSequence()
                        ?.filter { it.themeId != activeId }
                        ?.filter { e ->
                            com.wxn.reader.ui.theme.ReaderThemePresets.getPresetById(e.themeId)
                                ?.let { e.toReaderThemeConfigEntity().differsFrom(it) } == true
                        }
                        ?.map { it.themeId }
                        ?.toSet()
                        ?: emptySet()
                } else {
                    // 全局：Room 存档逐字段比对预设
                    readerThemeConfigDao.getAll()
                        .asSequence()
                        .filter { it.themeId != activeId }
                        .filter { e ->
                            com.wxn.reader.ui.theme.ReaderThemePresets.getPresetById(e.themeId)
                                ?.let { e.differsFrom(it) } == true
                        }
                        .map { it.themeId }
                        .toSet()
                }
                // 只替换非活跃部分，保留活跃主题的实时值（由 collector 维护）
                _modifiedThemeIds.update { cur0 ->
                    cur0.filter { it == activeId }.toSet() + nonActive
                }
            } catch (e: Exception) {
                Logger.e("MainReadViewModel::refreshModifiedThemeIds failed: ${e.message}", e)
            }
        }
    }

    /**
     * ★ v12 per-book：开启/关闭"仅本书生效"开关（全量快照模式）。
     *
     * - 开启：兜底全局无主题时 bootstrap 到默认主题；selectedThemeId 同步当前全局 readerThemeId。
     *   **P-CONCUR-1**：先 saveSnapshot（冻结当前全局配置为 per-book 快照），再翻开关。
     *   顺序关键——若先翻开关，effective 流会切到 per-book 读 snapshot，但 snapshot 行还没建，
     *   走 preset 兜底 → 用户看到一瞬间 preset 默认值闪烁。先建行再翻开关，effective 流切换时直接读到快照。
     *   **P-CONCUR-3**：try-catch 回滚乐观更新（saveSnapshot 或 upsert 失败时恢复 [_perBookMeta]）。
     *   仅当首次 OFF→ON 且未展示过提示时触发 [_showPerBookTip]。
     * - 关闭：只翻开关，不删快照行（保留数据，下次开启可直接恢复）；乐观更新 [_perBookMeta]。
     *
     * @param bookId 当前书 id
     * @param enable true=开启 / false=关闭
     */
    fun togglePerBookOverride(bookId: Long, enable: Boolean) {
        viewModelScope.launch {
            val existing: PerBookMetaEntity? = perBookMetaDao.getByBookId(bookId)
            val now = System.currentTimeMillis()
            if (enable) {
                try {


                    // P-CRASH-1：firstOrNull 兜底（DataStore 冷启未 seed 时不抛 NoSuchElementException）
                    var currentTheme = readerPrefsUtil.rawReaderPrefsFlow.firstOrNull()?.readerThemeId
                    // 兜底：全局无主题时 bootstrap 到默认（复用 init 的默认选中逻辑）
                    if (currentTheme == null) {
                        currentTheme = com.wxn.reader.ui.theme.ReaderThemePresets.ID_DEFAULT
                        val g = readerPrefsUtil.rawReaderPrefsFlow.firstOrNull()
                            ?: ReaderPreferencesUtil.defaultPreferences
                        readerPrefsUtil.updatePreferences(g.copy(readerThemeId = currentTheme))
                    }
                    // P-CONCUR-1：先 saveSnapshot（此时 effective 流还没切 per-book，无闪烁）
                    // 首次开启时冻结当前全局配置为 per-book 快照；已有快照则保留（关再开数据保留语义）
                    val existingSnapshot = perBookThemeOverrideDao.getByBookIdAndTheme(bookId, currentTheme)
                    if (existingSnapshot == null) {
                        val global = readerPrefsUtil.rawReaderPrefsFlow.firstOrNull()
                            ?: ReaderPreferencesUtil.defaultPreferences
                        perBookConfigRepo.saveSnapshot(bookId, currentTheme, global)
                    }

                    val globalMode = readerPrefsUtil.rawReaderPrefsFlow.firstOrNull()?.readerThemeMode
                        ?: ReaderPreferencesUtil.defaultPreferences.readerThemeMode

                    // selectedThemeId 同步当前全局，避免开启瞬间主题跳变
                    val newMeta = existing?.copy(
                        overrideEnabled = true,
                        selectedThemeId = currentTheme,
                        readerThemeMode = existing.readerThemeMode ?: globalMode.name,   // 已存在则保留
                        updatedAt = now
                    ) ?: PerBookMetaEntity(
                        bookId = bookId,
                        overrideEnabled = true,
                        selectedThemeId = currentTheme,
                        readerThemeMode = globalMode.name,
                        createdAt = now,
                        updatedAt = now
                    )
                    // ★ 再翻开关（snapshot 行已就绪，effective 流切换时直接读到快照，无闪烁）
                    _perBookMeta.value = newMeta  // 乐观更新
                    perBookMetaDao.upsert(newMeta)
                    // 首次 OFF→ON 提示
                    if (!guidePrefUtil.isPerBookOverrideTipShown()) {
                        _showPerBookTip.value = true
                        guidePrefUtil.setPerBookOverrideTipShown()
                    }
                } catch (e: Exception) {
                    // P-CONCUR-3：回滚乐观更新
                    _perBookMeta.value = existing
                    Logger.e("MainReadViewModel::togglePerBookOverride enable failed: ${e.message}", e)
                    ToastUtil.show(R.string.theme_update_failed)
                }
            } else {
                // 关闭：只翻开关，不删快照（保留数据，下次开启可恢复）
                existing?.let {
                    val newMeta = it.copy(overrideEnabled = false, updatedAt = now)
                    try {
                        _perBookMeta.value = newMeta  // 乐观更新
                        perBookMetaDao.upsert(newMeta)
                        // 关闭后 effective 流切回全局，* 标记需按全局口径重算（移进 try：upsert 成功后才重算）
                        refreshModifiedThemeIds()
                    } catch (e: Exception) {
                        // P-UX-1：回滚乐观更新，避免 UI/DB 状态分裂（UI 显示 OFF，DB 仍 ON）
                        _perBookMeta.value = existing
                        Logger.e("MainReadViewModel::togglePerBookOverride disable failed: ${e.message}", e)
                        ToastUtil.show(R.string.theme_update_failed)
                    }
                }
            }
        }
    }

    /** ★ v11 per-book：用户看过首次提示后调用，关闭 Overlay。 */
    fun markPerBookTipShown() {
        _showPerBookTip.value = null
    }

    fun updateReaderBgImage(bgImagePath: String) = launchPerBookWrite {
        val bookId = currentBookId.value ?: return@launchPerBookWrite
        val themeId = perBookThemeId
        if (isPerBookMode && themeId != null) {
            val base = currentEffectivePrefs(bookId, themeId)
            perBookConfigRepo.saveSnapshot(bookId, themeId, base.copy(backgroundImage = bgImagePath))
        } else {
            readerPrefsUtil.updateReaderBgImage(bgImagePath)
        }
    }

    fun resetReaderPreferences() {
        viewModelScope.launch {
            readerPrefsUtil.resetReaderPreferences()
        }
        BookApplication.app.topActivity?.let { act ->
            BrightnessHelper.restoreSystemBrightness(act)
            _brightness.value = BrightnessHelper.getSystemBrightnessSliderValue(
                act.contentResolver, fallback = 0.5f
            )
        }
    }

    fun updateLetterSpacing(letterSpacing: Double) = launchPerBookWrite {
        val bookId = currentBookId.value ?: return@launchPerBookWrite
        val themeId = perBookThemeId
        if (isPerBookMode && themeId != null) {
            val base = currentEffectivePrefs(bookId, themeId)
            perBookConfigRepo.saveSnapshot(bookId, themeId, base.copy(letterSpacing = letterSpacing))
        } else {
            readerPrefsUtil.updateLetterSpacing(letterSpacing)
        }
    }

    fun updateTextColor(color: Int) = launchPerBookWrite {
        val bookId = currentBookId.value ?: return@launchPerBookWrite
        val themeId = perBookThemeId
        if (isPerBookMode && themeId != null) {
            val base = currentEffectivePrefs(bookId, themeId)
            perBookConfigRepo.saveSnapshot(bookId, themeId, base.copy(textColor = color))
        } else {
            readerPrefsUtil.updateTextColor(color)
        }
    }

    /**
     * 「书籍字体颜色」三态开关（AS-1 P2，完全主题化 §3.7）。
     * per-book 模式：写该书 × 当前主题的快照（不影响全局/其他书）；
     * 全局模式：写 DataStore。isLayoutChange 感知后自动触发 updatePageViews 全量刷新
     * （upStyle → applyStyleInternal 同步模式至 RenderResources 单例 → loadChapter/loadContent 重绘）。
     */
    fun updateBookColorMode(mode: BookColorMode) = launchPerBookWrite {
        val bookId = currentBookId.value ?: return@launchPerBookWrite
        val themeId = perBookThemeId
        if (isPerBookMode && themeId != null) {
            val base = currentEffectivePrefs(bookId, themeId)
            perBookConfigRepo.saveSnapshot(bookId, themeId, base.copy(bookColorMode = mode))
        } else {
            readerPrefsUtil.updateBookColorMode(mode)
        }
    }

    fun updateLineHeight(lineHeight: Double) = launchPerBookWrite {
        val bookId = currentBookId.value ?: return@launchPerBookWrite
        val themeId = perBookThemeId
        if (isPerBookMode && themeId != null) {
            val base = currentEffectivePrefs(bookId, themeId)
            perBookConfigRepo.saveSnapshot(bookId, themeId, base.copy(lineHeight = lineHeight))
        } else {
            readerPrefsUtil.updateLineHeight(lineHeight)
        }
    }

    fun updateFontSize(fontSize: Double) = launchPerBookWrite {
        val bookId = currentBookId.value ?: return@launchPerBookWrite
        val themeId = perBookThemeId
        if (isPerBookMode && themeId != null) {
            val base = currentEffectivePrefs(bookId, themeId)
            perBookConfigRepo.saveSnapshot(bookId, themeId, base.copy(fontSize = fontSize))
        } else {
            readerPrefsUtil.updateFontSize(fontSize)
        }
    }

    fun updateHeadingSize(titleSize: Double) = launchPerBookWrite {
        val clamped = titleSize.coerceIn(1.0, 2.0)
        val bookId = currentBookId.value ?: return@launchPerBookWrite
        val themeId = perBookThemeId
        if (isPerBookMode && themeId != null) {
            val base = currentEffectivePrefs(bookId, themeId)
            perBookConfigRepo.saveSnapshot(bookId, themeId, base.copy(titleSize = clamped))
        } else {
            val cur = readerPrefsUtil.rawReaderPrefsFlow.firstOrNull() ?: return@launchPerBookWrite
            readerPrefsUtil.updatePreferences(cur.copy(titleSize = clamped))
        }
    }

    fun updateLeftHandMode(leftHandMode: Boolean) {
        viewModelScope.launch {
            readerPrefsUtil.updateLeftHandMode(leftHandMode)
        }
    }

    fun updateInvertPageTurn(invertPageTurn: Boolean) {
        viewModelScope.launch {
            readerPrefsUtil.updateInvertPageTurn(invertPageTurn)
        }
    }

    fun updateClickAreaMode(clickAreaMode: Int) {
        viewModelScope.launch {
            readerPrefsUtil.updateClickAreaMode(clickAreaMode)
        }
    }

    fun updateAnimSpeed(animSpeed: Int) {
        viewModelScope.launch {
            readerPrefsUtil.updateAnimSpeed(animSpeed)
        }
    }

    fun updateScrollType(scrollType: Int) {
        viewModelScope.launch {
            // 捕获会话代际（F2 §4.4 R2-1）：下方 DataStore 写入挂起期间会话可能更替（退出/重进），
            // 恢复后 epoch 不一致说明本协程已陈旧，不得再同步会话态（否则污染新会话权威值）
            val epochAtLaunch = sessionTracker.epoch
            readerPrefsUtil.updateScrollType(scrollType)
            // 自动阅读运行中切换翻页方式：同步揭页绘制开关（审查 S6），
            // 并反向同步会话呈现态与会话权威值（F2：覆盖 ReaderSettings:274 手动切路径；
            // 六轮 N13）——控制器按底层视图（scroll==6）分发 tick，会话态若不同步，
            // 弹窗二选一选中态将与实际运行的呈现方式持续脱节
            if (autoReadController.isActive && epochAtLaunch == sessionTracker.epoch) {
                pageController.isAutoPage = scrollType != 6
                _autoReadMode.value = if (scrollType == 6) 0 else 1
                sessionTracker.trackViewChange(scrollType)
            }
        }
    }

    /**
     * 双列显示开关（全局阅读设置，不进 per-book override，S2 决策）。
     *
     * 走简单全局模式（参照 [updateScrollType]），直接写 DataStore，不经过 perBookConfigRepo.saveSnapshot。
     * per-book 模式下双列也写全局——切换书籍时 per-book restore 只覆盖那 17 个枚举字段，
     * 双列状态不被 per-book 覆盖，保持全局一致（这正是「全局阅读设置」的语义）。
     *
     * [isDualColumnSwitching] 防重入：避免快速连点导致多次 upStyle 重排竞态
     * （命名对齐既有 [isBrightnessCommitting] / [isThemeSwitching]）。
     */
    @Volatile
    private var isDualColumnSwitching: Boolean = false

    fun updateDualColumn(enabled: Boolean) {
        if (isDualColumnSwitching) return
        isDualColumnSwitching = true
        viewModelScope.launch {
            try {
                readerPrefsUtil.updateDualColumn(enabled)
            } finally {
                isDualColumnSwitching = false
            }
        }
    }

    fun updateKeepHeadingsDistinct(enabled: Boolean) {
        viewModelScope.launch {
            readerPrefsUtil.updateKeepHeadingsDistinct(enabled)
        }
    }

    fun updateVolumeKeyPageTurning(isEnable: Boolean) {
        viewModelScope.launch {
            readerPrefsUtil.updateVolumeKeyPageTurning(isEnable)
        }
    }

    fun updateKeepScreenOn(isKeepScreenOn:Boolean) {
        viewModelScope.launch {
            readerPrefsUtil.updateKeepScreenOn(isKeepScreenOn)
        }
    }

    // ==================== 自动阅读交互入口（方案 §7） ====================

    /** 阅读器设置入口开关：开=进入自动阅读并关闭设置面板；关=退出 */
    fun toggleAutoReadFromSettings() {
        if (autoReadController.isActive) {
            stopAutoReadInternal()
        } else {
            // TTS 互斥（后启生效）：启动自动阅读前停 TTS（方案 §9）
            if (_ttsPlayStatus.value == TtsPlaybackStatus.PLAYING) {
                pageController.stopTts()
                setTtsPanelStatus(TtsPlayerPanelStatus.PanelClose)
            }
            _showReaderSettings.value = false
            // 同步关闭通用菜单（真机验收第二轮 P1）：否则菜单作为弹层立即把自动阅读暂停，
            // 用户须再点一次屏幕退出菜单才能开始；同一同步块内完成 → 单次重组直达纯阅读 RUNNING
            _showMenu.value = false
            startAutoReadInternal()
        }
    }

    private fun startAutoReadInternal() {
        _autoReadPageChars.value = pageController.currentPage()?.text?.length ?: 0
        // v2 派生（仲裁方案 §3.2.2）：模式由（手动翻页模式+双列）现算，入口零视图切换、零落盘。
        // 手动 6 → 本就在滚动视图跑自动滚动；手动非 6 → 揭页叠加在当前翻页视图（触摸冻结，delegate 不参与）
        val prefs = readerPreferences.value
        //F2：会话权威值状态机统一由 tracker 承载（enter=建立恢复基准；epoch++ 使在途陈旧协程失效）
        sessionTracker.enter(prefs.scroll)
        _autoReadMode.value = AutoReadViewPolicy.deriveAutoReadMode(prefs.scroll, prefs.columns == 2)
        // isAutoPage 仅翻页模式有意义（揭页绘制开关）；滚动模式由 scrollAdapter 驱动
        pageController.isAutoPage = _autoReadMode.value != 0
        autoReadController.start()
    }

    /**
     * 会话退出统一清理（R-D）：复位揭页状态 + 恢复进入前的手动翻页模式。
     * 前置条件：autoReadController 已停止，本函数不负责停止。
     */
    private fun finishAutoReadSession() {
        pageController.isAutoPage = false                   //必须在恢复视图前复位（首轮审查 N1）
        pageController.autoPageProgressFraction = 0f
        (pageController.callBack as? PageView)?.invalidate()
        //会话退出统一恢复（R-D/F2）：视图未被会话改动或无会话时 exit() 返回 null 不触发恢复；
        //exit() 自带幂等复位（六轮 N15 语义）
        sessionTracker.exit()?.let { updateScrollType(it) }
    }

    private fun stopAutoReadInternal() {
        autoReadController.stop()
        finishAutoReadSession()
    }

    /** Back 键退出（裸 Running 态）：停止 + Toast，不退出阅读页（方案 §7.2） */
    fun stopAutoReadByBack() {
        if (!autoReadController.isActive) return
        stopAutoReadInternal()
        ToastUtil.show(R.string.auto_read_stopped)
    }

    /** FAB 点按：暂停 + 弹出设置弹窗，FAB 隐藏（方案 §7.3） */
    fun onAutoReadFabTap() {
        if (!autoReadController.isActive) return
        _showAutoReadSheet.value = true
        autoReadController.pauseByOverlay()
    }

    /** 关闭设置弹窗：恢复运行（方案 §7.4） */
    fun dismissAutoReadSheet() {
        _showAutoReadSheet.value = false
        if (autoReadController.isActive) autoReadController.resumeByOverlay()
    }

    /** 弹窗内"关闭自动翻页"：退出自动阅读并关弹窗 */
    fun stopAutoReadFromSheet() {
        _showAutoReadSheet.value = false
        stopAutoReadInternal()
    }

    /** 翻页模式触摸冻结（PageView.onTouchEvent → ReaderView 工厂注入） */
    fun onAutoReadTouch(down: Boolean) {
        if (down) autoReadController.pauseByTouch() else autoReadController.resumeByTouch()
    }

    /** 接管型暂停开关：常规菜单/文本选择/滚动模式选择手势（方案 §7.5） */
    fun onAutoReadOverlay(pause: Boolean) {
        if (pause) autoReadController.pauseByOverlay() else autoReadController.resumeByOverlay()
    }

    /** 切后台自动暂停；回前台保持暂停待用户恢复（方案 §7.5，已采纳） */
    fun onAutoReadBackground() {
        if (autoReadController.isActive) autoReadController.pauseByOverlay()
    }

    /** 速度滑杆实时调速（弹窗调用）。全局阅读行为设置，不触发重排（同 [updateScrollType] 模式） */
    fun updateAutoReadSpeed(speed: Int) {
        viewModelScope.launch {
            readerPrefsUtil.updateAutoReadSpeed(speed)
        }
    }

    /**
     * 自动阅读呈现方式（弹窗二选一调用）：0=自动滚动, 1=覆盖翻页。v2 起为会话内存态，不落盘——
     * 切换仅改内存并经 [updateScrollType] 仲裁会话内底层视图（其 S6 钩子自动同步 isAutoPage）；
     * 写入的 scroll 在退出时被 [finishAutoReadSession] 还原，对手动设置的影响被会话边界吞掉。
     */
    fun updateAutoReadMode(mode: Int) {
        if (!autoReadController.isActive) return                        //会话守卫（四轮 N7）：非会话调用会产生无恢复基准的视图切换
        if (mode == 0 && readerPreferences.value.columns == 2) return   //双列与自动滚动互斥（R-B 运行时防线）
        _autoReadMode.value = mode
        viewModelScope.launch {
            //会话守卫（六轮 N14）：当前调用方全在主线程（viewModelScope=Main.immediate，launch 体
            //内联执行到首个挂起点）不可触发；防御未来离主线程调用——退出后滞后的切换协程
            //不得再动视图，否则同族于 N11/N12 的陈旧执行会污染刚恢复的手动模式
            if (!autoReadController.isActive) return@launch
            //目标以会话权威值计算（N12）：DataStore 发射滞后下按 readerPreferences.value 判等会漏切；
            //先写权威值再切换（快速连点时第二次点按读到的是推进后的值，不依赖 DataStore 回达），
            //updateScrollType 钩子内的 trackViewChange 与此处同值幂等
            val target = AutoReadViewPolicy.targetScrollForAutoMode(mode, sessionTracker.sessionScroll)
            if (target != sessionTracker.sessionScroll) {
                sessionTracker.trackViewChange(target)
                updateScrollType(target)
            }
        }
    }

    // ==== 阅读信息条（ReadTip）====

    /**
     * 计算信息条排版预留并写入 ChapterProvider；仅当值变化且书已加载完成时
     * 显式触发一次重排（与 isLayoutChange 同路径，resetPageOffset=false 保留阅读位置）。
     *
     * [skipRelayout]：applyReaderPreferences 已有/将有 updatePageViews 的调用方传 true——
     * 该次重排的 upStyle→upVisibleSize 会读到刚写入的新预留值，避免双重重排。
     *
     * 信息条为全局配置，不走 per-book override。
     */
    private fun applyInfoBarReserve(tip: ReadTipPreferences, skipRelayout: Boolean = false) {
        val isScrollMode = _readerPreferences.value.scroll == 6
        val headerEnabled = InfoBarSpec.isEnabled(
            tip.hideHeader,
            InfoBarSlots(tip.tipHeaderLeft, tip.tipHeaderMiddle, tip.tipHeaderRight)
        )
        val footerEnabled = InfoBarSpec.isEnabled(
            tip.hideFooter,
            InfoBarSlots(tip.tipFooterLeft, tip.tipFooterMiddle, tip.tipFooterRight)
        )
        val reserve = InfoBarSpec.computeReservePx(
            density = context.resources.displayMetrics.density,
            statusBarHeightPx = context.statusBarHeight,
            headerEnabled = headerEnabled,
            footerEnabled = footerEnabled,
            isScrollMode = isScrollMode,
        )
        val changed = reserve != lastAppliedInfoBarReserve
        lastAppliedInfoBarReserve = reserve
        ChapterProvider.infoBarReservePx = reserve
        if (changed && !skipRelayout && pageController.isInitFinish) {
            viewModelScope.launch {
                pageController.updatePageViews(resetPageOffset = false)
            }
        }
    }

    /** 刷新信息条页码状态：翻页模式取自 pageController；滚动模式重放最近一次滚动页码 */
    fun refreshInfoBarPage() {
        if (_readerPreferences.value.scroll == 6) {
            // 滚动模式页码由 ScrollSnapshot 采集器经 updateInfoBarPageFromScroll 喂数；
            // 此处重放缓存而非清空：非排版偏好变更不会触发采集器重发，清空会永久空缺
            _infoBarPage.value = lastScrollInfoBarPage
            return
        }
        val chapter = pageController.curTextChapter ?: run {
            _infoBarPage.value = null
            return
        }
        // pageSize<=0（章节分页未就绪）时置 null，页码槽隐藏而非显示 "x/0"
        _infoBarPage.value = chapter.pageSize.takeIf { it > 0 }?.let {
            InfoBarPage(index0Based = pageController.durPageIndex, pageSize = it)
        }
    }

    /** 滚动模式页码写入（ScrollSnapshot 采集器调用；原始类型参数，VM 不依赖 ContinuousPageProvider） */
    fun updateInfoBarPageFromScroll(pageIndex0Based: Int, chapterPageSize: Int) {
        if (_readerPreferences.value.scroll != 6) return
        val value = if (pageIndex0Based >= 0 && chapterPageSize > 0) {
            InfoBarPage(index0Based = pageIndex0Based, pageSize = chapterPageSize)
        } else {
            null
        }
        lastScrollInfoBarPage = value
        _infoBarPage.value = value
    }

    /** 信息条槽位镜像判断：RTL 阅读方向（readingProgression）时左右互换 */
    fun isRtlReadingProgression(): Boolean =
        _readerPreferences.value.readingProgression == ConfigReadingProgression.RTL

    /** 信息条书名槽的数据源 */
    fun currentBookTitle(): String? = _book.value?.title

    // ==== 信息条设置写入（设置面板调用）====
    fun updateInfoBarConfig(
        hideHeader: Boolean, hideFooter: Boolean,
        headerSlots: InfoBarSlots, footerSlots: InfoBarSlots,
    ) {
        viewModelScope.launch {
            readerTipPrefsUtil.updateInfoBarConfig(
                hideHeader = hideHeader,
                hideFooter = hideFooter,
                tipHeaderLeft = headerSlots.left,
                tipHeaderMiddle = headerSlots.middle,
                tipHeaderRight = headerSlots.right,
                tipFooterLeft = footerSlots.left,
                tipFooterMiddle = footerSlots.middle,
                tipFooterRight = footerSlots.right,
            )
        }
    }

    fun updatePageHorizontalMargins(margin:Double) = launchPerBookWrite {
        val bookId = currentBookId.value ?: return@launchPerBookWrite
        val themeId = perBookThemeId
        if (isPerBookMode && themeId != null) {
            val base = currentEffectivePrefs(bookId, themeId)
            perBookConfigRepo.saveSnapshot(bookId, themeId, base.copy(pageHorizontalMargins = margin))
        } else {
            readerPrefsUtil.updatePageHorizontalMargins(margin)
        }
    }

    fun updatePageVerticalMargins(margin:Double) = launchPerBookWrite {
        val bookId = currentBookId.value ?: return@launchPerBookWrite
        val themeId = perBookThemeId
        if (isPerBookMode && themeId != null) {
            val base = currentEffectivePrefs(bookId, themeId)
            perBookConfigRepo.saveSnapshot(bookId, themeId, base.copy(pageVerticalMargins = margin))
        } else {
            readerPrefsUtil.updatePageVerticalMargins(margin)
        }
    }

    fun updateBgColorWithNonImage(color:Int) = launchPerBookWrite {
        val bookId = currentBookId.value ?: return@launchPerBookWrite
        val themeId = perBookThemeId
        if (isPerBookMode && themeId != null) {
            // 非图片背景：backgroundColor 设色 + 清空 backgroundImage（两字段同 copy，单次 saveSnapshot 原子写）
            val base = currentEffectivePrefs(bookId, themeId)
            perBookConfigRepo.saveSnapshot(bookId, themeId, base.copy(backgroundColor = color, backgroundImage = ""))
        } else {
            readerPrefsUtil.updateBgColorWithNonImage(color)
        }
    }

    fun updateParagraphSpacing(spacing: Double) = launchPerBookWrite {
        val bookId = currentBookId.value ?: return@launchPerBookWrite
        val themeId = perBookThemeId
        if (isPerBookMode && themeId != null) {
            val base = currentEffectivePrefs(bookId, themeId)
            perBookConfigRepo.saveSnapshot(bookId, themeId, base.copy(paragraphSpacing = spacing))
        } else {
            readerPrefsUtil.updateParagraphSpacing(spacing)
        }
    }

    fun updateParagraphIndent(indent:Double) = launchPerBookWrite {
        val bookId = currentBookId.value ?: return@launchPerBookWrite
        val themeId = perBookThemeId
        if (isPerBookMode && themeId != null) {
            val base = currentEffectivePrefs(bookId, themeId)
            perBookConfigRepo.saveSnapshot(bookId, themeId, base.copy(paragraphIndent = indent))
        } else {
            readerPrefsUtil.updateParagraphIndent(indent)
        }
    }

    /**
     * 原子更新文本对齐设置（单次批量写 → 单次 Flow emit → 单次重排版）。
     * v12 per-book：两字段同 copy + 单次 saveSnapshot（整行替换天然原子，无需 @Transaction）。
     * @param forceOverride 是否强制覆盖书籍 CSS 对齐样式
     * @param align 用户对齐偏好: 1=Left, 2=Right, 3=Center, 4=Justify
     */
    fun updateTextAlign(forceOverride: Boolean, align: Int) = launchPerBookWrite {
        val bookId = currentBookId.value ?: return@launchPerBookWrite
        val themeId = perBookThemeId
        if (isPerBookMode && themeId != null) {
            val base = currentEffectivePrefs(bookId, themeId)
            perBookConfigRepo.saveSnapshot(bookId, themeId, base.copy(forceAlignOverride = forceOverride, userTextAlign = align))
        } else {
            val cur = readerPrefsUtil.rawReaderPrefsFlow.firstOrNull() ?: return@launchPerBookWrite
            readerPrefsUtil.updatePreferences(cur.copy(forceAlignOverride = forceOverride, userTextAlign = align))
        }
    }

    /**
     * ★ P-BUG-1：updateBgColor 也感知 per-book（原仅 updateBgColorWithNonImage 感知）。
     * 取色器 else 兜底分支调此函数，per-book 模式下必须写 snapshot 否则被遮蔽。
     * 区别于 [updateBgColorWithNonImage]：本函数只改色，不清 backgroundImage（语义：纯改色）。
     */
    fun updateBgColor(color: Int) = launchPerBookWrite {
        val bookId = currentBookId.value ?: return@launchPerBookWrite
        val themeId = perBookThemeId
        if (isPerBookMode && themeId != null) {
            val base = currentEffectivePrefs(bookId, themeId)
            perBookConfigRepo.saveSnapshot(bookId, themeId, base.copy(backgroundColor = color))
        } else {
            readerPrefsUtil.updateBgColor(color)
        }
    }

    fun updateColorHistory(colorHistory: List<Color>) {
        viewModelScope.launch {
            readerPrefsUtil.updateColorHistory(colorHistory)
        }
    }

    fun selectSystemFont(name: String) = launchPerBookWrite {
        val bookId = currentBookId.value ?: return@launchPerBookWrite
        val themeId = perBookThemeId
        if (isPerBookMode && themeId != null) {
            val base = currentEffectivePrefs(bookId, themeId)
            perBookConfigRepo.saveSnapshot(bookId, themeId, base.copy(font = name, fontVariant = "regular"))
        } else {
            readerPrefsUtil.updateFontPrefs(name, "regular")
        }
    }

    fun selectDownloadedFont(localDir: String, variant: String) = launchPerBookWrite {
        Logger.i("MainReadViewModel::selectDownloadedFont:localDir=$localDir, variant=$variant")
        val bookId = currentBookId.value ?: return@launchPerBookWrite
        val themeId = perBookThemeId
        if (isPerBookMode && themeId != null) {
            val base = currentEffectivePrefs(bookId, themeId)
            perBookConfigRepo.saveSnapshot(bookId, themeId, base.copy(font = localDir, fontVariant = variant))
        } else {
            readerPrefsUtil.updateFontPrefs(localDir, variant)
        }
    }

    fun selectHeadingMatchBodyFont() = updateHeadingFontSelection("", "regular")

    fun selectHeadingSystemFont(name: String) = updateHeadingFontSelection(name, "regular")

    fun selectHeadingDownloadedFont(localDir: String, variant: String) {
        Logger.i("MainReadViewModel::selectHeadingDownloadedFont:localDir=$localDir, variant=$variant")
        updateHeadingFontSelection(localDir, variant)
    }

    private fun updateHeadingFontSelection(font: String, variant: String) = launchPerBookWrite {
        val bookId = currentBookId.value ?: return@launchPerBookWrite
        val themeId = perBookThemeId
        if (isPerBookMode && themeId != null) {
            val base = currentEffectivePrefs(bookId, themeId)
            perBookConfigRepo.saveSnapshot(
                bookId,
                themeId,
                base.copy(headingFont = font, headingFontVariant = variant)
            )
        } else {
            readerPrefsUtil.updateHeadingFontPrefs(font, variant)
        }
    }

    private fun formatFontDisplayName(font: String, fontVariant: String): String {
        val fontName = when {
            font.isEmpty() -> "sans_serif"
            font in arrayOf("serif", "sans_serif", "monospace") -> font
            else -> {
                val dirName = font.substringAfterLast("/")
                if (dirName.startsWith("imported_")) {
                    dirName.removePrefix("imported_").substringBeforeLast("_")
                } else {
                    dirName
                }
            }
        }
        return if (fontVariant.isEmpty()) fontName else "$fontName/$fontVariant"
    }

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()
    fun importFontFile(uri: Uri) {
        viewModelScope.launch {
            _isImporting.value = true
            val result = importFontUseCase.importFontFile(uri)
            _isImporting.value = false
            val msg = if (result.success) {
                context.getString(R.string.font_import_success, result.importedFamilies.joinToString())
            } else {
                context.getString(R.string.font_import_failed, result.errorMessage ?: "")
            }
            ToastUtil.show(msg)
        }
    }

    fun importFontDirectory(uri: Uri) {
        viewModelScope.launch {
            _isImporting.value = true
            val result = importFontUseCase.importFontDirectory(uri)
            _isImporting.value = false
            val msg = if (result.success) {
                context.getString(R.string.font_import_success, result.importedFamilies.joinToString())
            } else {
                context.getString(R.string.font_import_failed, result.errorMessage ?: "")
            }
            ToastUtil.show(msg)
        }
    }

    fun clearClickedLinkContent() {
        _clickedLinkContent.value = null
    }

    fun cancelTextSelected() {
        Logger.i("MainReaderViewModel::cancelTextSelected")
        pageController.cancelTextSelected()
    }

    fun showTranslatePanel() {
        val text = selectedLocator?.text ?: return

        textToolbarOpen(false)

        _translateSelectedText.value = text
        _translatedText.value = null
        _translateStatus.value = TranslateStatus.IDEL

        val lastTragetLang = _translatorPrefs.value.lastTargetTransilateLang
        Logger.d("MainReadViewModel::showTranslatePanel::targetLang=$lastTragetLang")
        _targetLang.value = lastTragetLang.ifBlank { "en" }

        _showTranslatePanel.value = true
        _showDictionaryPanel.value = false

        if (_supportedLanguages.value.isEmpty() && !_isLoadingLanguages) {
            loadSupportedLanguages()
        }
    }

    fun hideTranslatePanel() {
        // 不在此主动取消；_showTranslatePanel=false 会触发 ReaderView 的 DisposableEffect.onDispose → cancelTranslateRequest()
        _translateStatus.value = TranslateStatus.IDEL
        _translatedText.value = null
        _showTranslatePanel.value = false
    }

    fun hideTranslatePanelAndShowToolbar() {
        // 请求进行中收起：只关面板+显示工具栏，不重置 status(由 onDispose 兜底取消)
        _showTranslatePanel.value = false
        textToolbarOpen(true)
    }

    fun updateTargetLang(lang: String) {
        Logger.i("MainReadViewModel::updateTragetLang:$lang")
        _targetLang.value = lang
        viewModelScope.launch {
            translatorPrefsUtil.updateTargetLang(lang)
        }
    }

    private fun loadSupportedLanguages() {
        _isLoadingLanguages = true
        viewModelScope.launch {
            try {
                val languages = translateRepository.getSupportedLanguages()
                _supportedLanguages.value = languages
            } catch (e: Exception) {
                Logger.e("TranslatePanel: Failed to load languages - ${e.message}")
            } finally {
                _isLoadingLanguages = false
            }
        }
    }

    fun translate() {
        val text = _translateSelectedText.value
        if (text.isBlank() || _translateStatus.value == TranslateStatus.TRANSLATING) return

        val targeLang = _targetLang.value
        var sourceLang = LanguageDetector.detectLanguage(text)
        if (sourceLang.isNullOrEmpty()) {
            sourceLang = _book.value?.language
        }
        if (sourceLang.isNullOrEmpty()) {
            sourceLang = "en"
        }
        if (targeLang.isEmpty()) {
            ToastUtil.show(context.getString(R.string.select_target_lang))
        }

        _translateStatus.value = TranslateStatus.TRANSLATING
        _translatedText.value = null

        translateJob?.cancel()
        val myRequestId = translateRequestId.incrementAndGet()
        translateJob = viewModelScope.launch {
            translateRepository.translate(text, targeLang, sourceLang)
                .onSuccess { response ->
                    if (myRequestId != translateRequestId.get()) return@onSuccess
                    _translateStatus.value = TranslateStatus.TRANSLATED
                    response.data?.translatedText?.let {
                        _translatedText.value = it
                    }
                }.onFailure {
                    if (myRequestId != translateRequestId.get()) return@onFailure
                    _translateStatus.value = TranslateStatus.ERROR
                    ToastUtil.show(TranslateErrorMessage.getMessage(context, it))
                }
        }
    }

    /**
     * 取消翻译网络请求。幂等：自增 requestId 使所有在途回调立即过期，并取消当前 Job。
     * 由 [ReaderView] 的 DisposableEffect.onDispose 在面板离开组合时调用。
     */
    internal fun cancelTranslateRequest() {
        translateRequestId.incrementAndGet()
        translateJob?.cancel()
        translateJob = null
    }

    fun onTranslateClicked() {
        if (_showTranslatePicker.value) return
        val text = selectedLocator?.text ?: return
        val lastTranslator = _translatorPrefs.value.lastSelectedTranslator

        if (lastTranslator.isNotBlank()) {
            if (TranslatorHelper.isAppAvailable(context, lastTranslator)) {
                executeTranslation(lastTranslator, text)
                return
            } else {
                viewModelScope.launch {
                    translatorPrefsUtil.updateLastTranslator("")
                }
            }
        }

        loadTranslatorItems()
        _showTranslatePicker.value = true
        textToolbarOpen(false)
    }

    fun onTranslatorConfirmed(translatorId: String, setAsDefault: Boolean) {
        _showTranslatePicker.value = false
        val text = selectedLocator?.text
        if (text == null) {
            textToolbarOpen(true)
            return
        }
        viewModelScope.launch {
            if (setAsDefault) {
                translatorPrefsUtil.updateLastTranslator(translatorId)
            } else {
                translatorPrefsUtil.updateLastTranslator("")
            }
        }
        executeTranslation(translatorId, text)
    }

    fun hideTranslatePicker() {
        _showTranslatePicker.value = false
        textToolbarOpen(true)
    }

    private fun resolveDictionaryLang(text: String): String {
        preferredDictLang?.let { return it }
        var lang = LanguageDetector.detectLanguage(text)
        if (lang.isNullOrEmpty()) lang = _book.value?.language
        if (lang.isNullOrEmpty()) lang = "en"
        return lang
    }

    fun onDictionaryClicked() {
        if (_showDictionaryPicker.value) return
        val text = selectedLocator?.text ?: return

        val defaultApp = _dictionaryPrefs.value.defaultLookupApp
        if (defaultApp.isNotBlank()) {
            if (DictionaryHelper.isAppAvailable(context, defaultApp)) {
                executeDictionaryLookup(defaultApp, text)
                return
            } else {
                viewModelScope.launch {
                    dictionaryPrefsUtil.updateDefaultLookupApp("")
                }
            }
        }

        loadDictionaryItems()
        _showDictionaryPicker.value = true
        textToolbarOpen(false)
    }

    private fun executeDictionaryLookup(dictId: String, text: String) {
        if (dictId == Constants.BUILT_IN_DICTIONARY) {
            showBuiltInDictionaryPanel(text)
        } else {
            textToolbarOpen(false)
            DictionaryHelper.sendTextToDictAppById(context, dictId, text)
        }
    }

    private fun showBuiltInDictionaryPanel(text: String) {
        clearDictionaryHistory()

        _dictionaryWord.value = text.trim().take(200)
        _dictionaryResult.value = null
        _dictionaryStatus.value = DictionaryStatus.IDLE

        val lang = resolveDictionaryLang(text)
        _dictionaryLang.value = lang

        historyList.add(DictionaryHistoryEntry(_dictionaryWord.value, lang))
        historyIndex = 0
        updateNavigationState()

        textToolbarOpen(false)
        _showTranslatePanel.value = false
        _showDictionaryPanel.value = true
    }

    private fun loadDictionaryItems() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val builtInItem = TranslatorItem(
                    id = Constants.BUILT_IN_DICTIONARY,
                    name = context.getString(R.string.built_in_dictionary_name),
                    subtitle = context.getString(R.string.built_in_dictionary_subtitle),
                    isBuiltIn = true
                )
                val thirdPartyItems = DictionaryHelper.getInstalledDictionaryItems(context)
                withContext(Dispatchers.Main) {
                    _dictionaryItems.value = listOf(builtInItem) + thirdPartyItems
                }
            } catch (e: Exception) {
                Logger.e("MainReadViewModel::loadDictionaryItems error: ${e.message}")
            }
        }
    }

    fun onDictionaryPickerConfirmed(dictId: String, setAsDefault: Boolean) {
        _showDictionaryPicker.value = false
        val text = selectedLocator?.text
        if (text == null) {
            textToolbarOpen(true)
            return
        }
        viewModelScope.launch {
            if (setAsDefault) {
                dictionaryPrefsUtil.updateDefaultLookupApp(dictId)
            } else {
                dictionaryPrefsUtil.updateDefaultLookupApp("")
            }
        }
        executeDictionaryLookup(dictId, text)
    }

    fun hideDictionaryPicker() {
        _showDictionaryPicker.value = false
        textToolbarOpen(true)
    }

    fun showDictionaryPickerForSettings() {
        loadDictionaryItems()
    }

    fun updateDefaultDictionary(dictId: String) {
        viewModelScope.launch {
            dictionaryPrefsUtil.updateDefaultLookupApp(dictId)
        }
    }

    fun clearDefaultDictionary() {
        viewModelScope.launch {
            dictionaryPrefsUtil.updateDefaultLookupApp("")
        }
    }

    fun lookupWord(saveToLookupHistory: Boolean = true) {
        val word = _dictionaryWord.value
        if (word.isBlank()) return

        _dictionaryStatus.value = DictionaryStatus.LOADING
        _dictionaryResult.value = null

        val lang = _dictionaryLang.value
        val queryWord = if (lang == "zh") {
            ZHConverter.getInstance(ZHConverter.SIMPLIFIED).convert(word)
        } else {
            word
        }

        lookupJob?.cancel()
        lookupJob = viewModelScope.launch {
            val myRequestId = lookupRequestId.incrementAndGet()
            val converterType = appPrefsUtil.chineseConverterType()
            dictionaryRepository.lookup(queryWord, lang)
                .onSuccess { result ->
                    if (myRequestId != lookupRequestId.get()) return@onSuccess
                    var finalResult = result
                    if (converterType == 0) {
                        finalResult = finalResult.filterChineseDefinitions()
                    }
                    if (lang == "zh" && converterType == 2) {
                        val toTraditional = ZHConverter.getInstance(ZHConverter.TRADITIONAL)
                        finalResult = finalResult.convertChinese { toTraditional.convert(it) }
                    }
                    _dictionaryResult.value = finalResult
                    _dictionaryStatus.value = if (finalResult.hasResult) DictionaryStatus.SUCCESS else DictionaryStatus.NOT_FOUND

                    if (saveToLookupHistory && finalResult.hasResult) {
                        val bookId = _currentBookId.value
                        val locator = selectedLocator
                        val sentence = pendingSentenceText
                        if (bookId != null && locator != null && sentence != null) {
                            viewModelScope.launch(Dispatchers.IO) {
                                try {
                                    vocabularyRepository.saveEntry(bookId, queryWord, lang, locator, sentence)
                                } catch (_: Exception) {
                                }
                            }
                        }
                    }
                }
                .onFailure {
                    if (myRequestId != lookupRequestId.get()) return@onFailure
                    _dictionaryStatus.value = DictionaryStatus.ERROR
                    ToastUtil.show(DictionaryErrorMessage.getMessage(context, it))
                }
        }
    }

    fun onDictionaryLangChange(lang: String) {
        if (historyIndex >= 0 && historyIndex < historyList.size) {
            historyList[historyIndex] = historyList[historyIndex].copy(lang = lang)
        }
        _dictionaryLang.value = lang
        viewModelScope.launch {
            dictionaryPrefsUtil.updateLastDictLang(lang)
        }
        lookupWord(saveToLookupHistory = false)
    }

    fun lookupAnotherWord(word: String) {
        val trimmedWord = word.trim().take(200)
        if (trimmedWord == _dictionaryWord.value) return

        if (historyIndex < historyList.size - 1) {
            historyList = ArrayList(historyList.subList(0, historyIndex + 1))
        }

        _dictionaryWord.value = trimmedWord
        _dictionaryResult.value = null
        _dictionaryStatus.value = DictionaryStatus.IDLE

        val lang = resolveDictionaryLang(word)
        _dictionaryLang.value = lang

        historyList.add(DictionaryHistoryEntry(trimmedWord, lang))
        historyIndex = historyList.size - 1
        updateNavigationState()

        lookupWord(saveToLookupHistory = false)
    }

    fun retryDictionaryLookup() {
        lookupWord(saveToLookupHistory = false)
    }

    private fun updateNavigationState() {
        _canGoBack.value = historyIndex > 0
        _canGoForward.value = historyIndex < historyList.size - 1
    }

    private fun clearDictionaryHistory() {
        historyList.clear()
        historyIndex = -1
        updateNavigationState()
    }

    fun goBack() {
        if (historyIndex <= 0) return
        cancelDictionaryRequest()
        historyIndex--
        restoreFromHistory(historyList[historyIndex])
    }

    fun goForward() {
        if (historyIndex >= historyList.size - 1) return
        cancelDictionaryRequest()
        historyIndex++
        restoreFromHistory(historyList[historyIndex])
    }

    private fun restoreFromHistory(entry: DictionaryHistoryEntry) {
        _dictionaryWord.value = entry.word
        _dictionaryLang.value = entry.lang
        _dictionaryResult.value = null
        _dictionaryStatus.value = DictionaryStatus.IDLE
        updateNavigationState()
        lookupWord(saveToLookupHistory = false)
    }

    /**
     * 取消词典网络请求。幂等：自增 requestId 使所有在途回调立即过期，并取消当前 lookupJob。
     * 由 [ReaderView] 的 DisposableEffect.onDispose 在面板离开组合时调用。
     */
    internal fun cancelDictionaryRequest() {
        lookupRequestId.incrementAndGet()
        lookupJob?.cancel()
        lookupJob = null
    }

    fun hideDictionaryPanel() {
        // 不在此主动取消；_showDictionaryPanel=false 会触发 ReaderView 的 DisposableEffect.onDispose → cancelDictionaryRequest()
        _dictionaryStatus.value = DictionaryStatus.IDLE
        _dictionaryResult.value = null
        _showDictionaryPanel.value = false
        clearDictionaryHistory()
        cancelTextSelected()
        pendingSentenceText = null
    }

    fun hideDictionaryPanelAndShowToolbar() {
        // 请求进行中收起：只关面板+显示工具栏，不重置 status/result(由 onDispose 兜底取消)
        _showDictionaryPanel.value = false
        textToolbarOpen(true)
    }

    private fun extractSentenceText(locator: Locator): String {
        val textChapter = pageController.textChapter(0) ?: return locator.text
        val readerTexts = textChapter.readerTexts
        val paragraphIndex = locator.startParagraphIndex
        if (paragraphIndex !in readerTexts.indices) return locator.text

        val paragraphText = when (val rt = readerTexts[paragraphIndex]) {
            is ReaderText.Text -> rt.line
            is ReaderText.Chapter -> rt.title
            else -> return locator.text
        }
        if (paragraphText.isEmpty()) return locator.text

        val startOffset = locator.startTextOffset.coerceIn(0, paragraphText.length)
        val endOffset = locator.endTextOffset.coerceIn(0, paragraphText.length)

        val sentenceStart = findSentenceStart(paragraphText, startOffset)
        val sentenceEnd = findSentenceEnd(paragraphText, endOffset)

        if (sentenceStart >= sentenceEnd || sentenceEnd > paragraphText.length) return locator.text
        return paragraphText.substring(sentenceStart, sentenceEnd).trim()
    }

    private fun findSentenceStart(text: String, fromOffset: Int): Int {
        val delimiters = charArrayOf('.', '!', '?', '\u3002', '\uff01', '\uff1f', ';', '\uff1b', '\n')
        for (i in (fromOffset - 1) downTo 0) {
            if (text[i] in delimiters) return i + 1
        }
        return 0
    }

    private fun findSentenceEnd(text: String, fromOffset: Int): Int {
        val delimiters = charArrayOf('.', '!', '?', '\u3002', '\uff01', '\uff1f', ';', '\uff1b', '\n')
        for (i in fromOffset until text.length) {
            if (text[i] in delimiters) return minOf(i + 1, text.length)
        }
        return text.length
    }

    fun showTranslatePickerForSettings() {
        loadTranslatorItems()
    }

    fun updateDefaultTranslator(translatorId: String) {
        viewModelScope.launch {
            translatorPrefsUtil.updateLastTranslator(translatorId)
        }
    }

    fun clearDefaultTranslator() {
        viewModelScope.launch {
            translatorPrefsUtil.updateLastTranslator("")
        }
    }

    private fun executeTranslation(translatorId: String, text: String) {
        if (translatorId == Constants.AI_TRANSILATOR) {
            showTranslatePanel()
        } else {
            textToolbarOpen(false)
            TranslatorHelper.sendTextToAppById(context, translatorId, text)
        }
    }

    private fun loadTranslatorItems() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val builtInItem = TranslatorItem(
                    id = Constants.AI_TRANSILATOR,
                    name = context.getString(R.string.ai_translator_name),
                    subtitle = context.getString(R.string.ai_translator_subtitle),
                    isBuiltIn = true
                )
                val thirdPartyItems = TranslatorHelper.getInstalledTranslatorItems(context)
                withContext(Dispatchers.Main) {
                    _translatorItems.value = listOf(builtInItem) + thirdPartyItems
                }
            } catch (e: Exception) {
                Logger.e("MainReadViewModel::loadTranslatorItems error: ${e.message}")
            }
        }
    }

    fun navigateTo(locatorInfo: Locator?) {
        Logger.i("MainReadViewModel:navigateTo:$locatorInfo")
        locatorInfo ?: return
        val chapterIndex = locatorInfo.chapterIndex
        pageController.changeChapterAndPage(chapterIndex, locatorInfo)
    }

    val selectedTextForSearch: String?
        get() = selectedLocator?.text

    fun getChapterName(chapterIndex: Int): String {
        return chapterByIndexCache[chapterIndex]?.chapterName ?: ""
    }

    fun startSearch(query: String) {
        Logger.i("MainReadViewModel:startSearch")
        pageController.clearSearchHighlights()
        if (query.trim().length < 2) {
            ToastUtil.show(R.string.search_select_longer_text)
            return
        }
        val currentBook = book.value ?: return
        val chapters = cachedChaptersSnapshot
        if (chapters.isEmpty()) return

        _returnLocator.value = null
        _returnChapterName.value = ""
        _searchQuery.value = query
        _searchProgress.value = SearchProgress(
            searchedChapters = 0,
            totalChapters = chapters.size,
        )
        _searchSheetState.value = SearchSheetState.EXPANDED

        searchJob?.cancel()
        searchJob = viewModelScope.launch(Dispatchers.IO) {
            searchInBookUseCase.search(
                context = context,
                book = currentBook,
                chapters = chapters,
                query = query,
                textParser = textParser,
                appPrefsUtil = appPrefsUtil,
                onProgress = { progress ->
                    _searchProgress.value = progress
                },
                isActive = { _searchSheetState.value != SearchSheetState.HIDDEN },
            )
        }
    }

    fun minimizeSearchSheet() {
        Logger.i("MainReadViewModel:minimizeSearchSheet")
        _searchSheetState.value = SearchSheetState.MINIMIZED
    }

    fun expandSearchSheet() {
        Logger.i("MainReadViewModel:expandSearchSheet")
        _searchSheetState.value = SearchSheetState.EXPANDED
    }

    /***
     * 关闭搜索弹窗面板
     */
    fun closeSearchSheet() {
        Logger.i("MainReadViewModel:closeSearchSheet")
        pageController.clearSearchHighlights()
        searchJob?.cancel()
        searchJob = null
        _searchSheetState.value = SearchSheetState.HIDDEN
        _searchProgress.value = SearchProgress()
        _searchQuery.value = ""
        _returnLocator.value = null
        _returnChapterName.value = ""
    }

    fun markSearchFabGuideShown() {
        _showSearchFabGuide.value = false
        viewModelScope.launch {
            guidePrefUtil.setSearchFabGuideShown()
        }
    }

    /**
     * 自动阅读 FAB 引导落盘：Tip 首次满足显示条件时由 MainReadScreen 首帧调用（只写盘，不动 UI 状态）。
     * 第三轮 P7 修复：原实现第一步置 `_showAutoReadFabGuide=false`，恰好是 Tip 的显隐门控，
     * 致 Popup ≤1 帧闪没且偏好已写 true、永不可见；落盘先行仍保证跨会话严格只显示一次（R3 意图）。
     */
    fun markAutoReadFabGuideShown() {
        viewModelScope.launch {
            guidePrefUtil.setAutoReadFabGuideShown()
        }
    }

    /** 用户处置 Tip（点击外部/返回）时调用：隐藏 UI + 幂等落盘（session 内此后不再显示） */
    fun dismissAutoReadFabGuide() {
        _showAutoReadFabGuide.value = false
        viewModelScope.launch {
            guidePrefUtil.setAutoReadFabGuideShown()
        }
    }

    /****
     * 书籍内搜索功能，
     * 点击某一条搜索条目，导航到该条目
     */
    fun navigateToSearchResult(result: SearchResultItem) {
        if (isNavigatingToResult) return
        isNavigatingToResult = true

        if (_returnLocator.value == null) {
            val currentLocator = pageController.getSelectionLocator()
                ?: pageController.getCurrentLocator()
            if (currentLocator != null) {
                _returnLocator.value = currentLocator
                _returnChapterName.value = getChapterName(currentLocator.chapterIndex)
            }
        }

        val highlightLocators = result.highlightLocators
            .takeIf { it.isNotEmpty() }
            ?: listOf(result.locator)
        pageController.addSearchHighlight(highlightLocators)

        _searchSheetState.value = SearchSheetState.MINIMIZED
        navigateTo(result.locator)

        viewModelScope.launch {
            delay(300)
            isNavigatingToResult = false
        }
    }


    /****
     * 书籍内搜索，点击返回源搜索位置
     */
    fun navigateBackToReturnLocator() {
        if (isNavigatingToResult) return
        val target = _returnLocator.value ?: return
//        _returnLocator.value = null
//        _returnChapterName.value = ""

        // 统一显示逻辑：用搜索高亮（黄色标记），与 navigateToSearchResult 行为一致
        // 跨段落选区降级处理（drawSearchResultsBg 只匹配 startParagraphIndex，不支持段落范围）
        if (target.startParagraphIndex == target.endParagraphIndex) {
            pageController.addSearchHighlight(listOf(target))
        }

        // 清除 selection 状态（连续模式 cancelTextSelected 不级联 onCancelSelect，需显式调用）
        textToolbarOpen(false)
        pageController.onCancelSelect()
        cancelTextSelected()

        // 清除选中状态数据，保持与视觉一致（onCancelSelect 不清除这两个字段）
        selectedLocator = null
        pendingSentenceText = null

        _searchSheetState.value = SearchSheetState.MINIMIZED
        navigateTo(target)
    }

    fun resumeTtsPlaying() {
        Logger.i("MainReadViewModel:resumeTtsPlaying")
        _ttsErrorBanner.value = null
        if (pageController.resumeTtsPlaying()) {
            /* do nothing */
        } else {
            Logger.d("MainReadViewModel:resumeTtsPlaying failed, try reset ttsConfig and play again.")
            ttsPlay()
        }
    }

    fun pauseTtsPlaying() {
        pageController.pauseTtsPlaying()
    }

    fun dismissBatteryOptimizationDialog() {
        _showBatteryOptimizationDialog.value = false
    }

    fun recheckBatteryOptimizationOnResume() {
        if (_showBatteryOptimizationDialog.value &&
            BatteryOptimizationHelper.isIgnoringBatteryOptimizations(context)
        ) {
            _showBatteryOptimizationDialog.value = false
        }
    }

    fun onBatteryOptimizationConfirm() {
        BatteryOptimizationHelper.requestIgnoreBatteryOptimizations(context)
    }

    fun onBatteryOptimizationSkip() {
        _showBatteryOptimizationDialog.value = false
    }

    fun onBatteryOptimizationNeverShowAgain() {
        viewModelScope.launchIO {
            batteryOptimazePrefsUtil.disableBatteryOptimaze()
        }
    }

    private var voiceSwitchDebounceJob: Job? = null
    private var savedVoicePillJob: Job? = null
    private var perBookVoiceRestored = false

    private fun restorePerBookVoiceMemory(bookId: Long) {
        if (perBookVoiceRestored || bookId <= 0L) return
        perBookVoiceRestored = true
        val savedDisplayMode = com.wxn.reader.util.translation.BookTranslationManager.getSavedBookDisplayMode(context, bookId)
        val savedTargetLang = com.wxn.reader.util.translation.BookTranslationManager.getSavedTargetLang(context)
        val hasKeys = geminiTtsCredentialStore.getApiKeys().isNotEmpty()
        val savedEngine = com.wxn.reader.util.translation.BookTranslationManager.getSavedEngine(context, hasKeys)
        val chIdx = pageController.durChapterIndex.coerceAtLeast(0)
        val cachedTr = if (savedDisplayMode != com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL) {
            com.wxn.reader.util.translation.BookTranslationManager.loadCachedTranslation(
                context = context,
                bookId = bookId,
                chapterOrPageIndex = chIdx,
                targetLang = savedTargetLang,
            )
        } else {
            null
        }
        _chapterTranslationState.update {
            it.copy(
                displayMode = savedDisplayMode,
                targetLang = savedTargetLang,
                engine = savedEngine,
                cachedTranslation = cachedTr,
                activeChapterIndex = chIdx,
            )
        }
        if (savedDisplayMode != com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL && cachedTr != null) {
            loadTranslatedChapterWindow(anchorChapterIndex = chIdx, resetScroll = false)
        }
        val currentState = pageController.ttsStateHolder.state.value
        if (currentState.ttsPlayerStatus.isPlaying && currentState.bookId > 0L && currentState.bookId != bookId) {
            return
        }
        val memory = perBookVoiceStore.get(bookId) ?: return
        viewModelScope.launchIO {
            val prefs = ttsPreferencesUtil.ttsPreferencesFlow.firstOrNull() ?: return@launchIO
            val updated = prefs.copy(
                ttsEngineType = memory.engineType,
                geminiModel = memory.geminiModel.ifBlank { prefs.geminiModel },
                geminiVoice = memory.geminiVoice.ifBlank { prefs.geminiVoice },
                edgeVoice = memory.edgeVoice.ifBlank { prefs.edgeVoice },
                selectedTTSModel = memory.offlineModelName.ifBlank { prefs.selectedTTSModel },
                selectedSpeaker = if (memory.offlineModelName.isNotBlank()) memory.offlineSpeakerId else prefs.selectedSpeaker,
            )
            if (updated != prefs) {
                ttsPreferencesUtil.updatePreferences(updated)
            }
        }
    }

    private fun persistPerBookVoiceMemory(prefs: TtsPreferences) {
        val bookId = _book.value?.id ?: _currentBookId.value ?: return
        if (bookId <= 0L) return
        perBookVoiceStore.save(
            BookVoiceMemory(
                bookId = bookId,
                engineType = prefs.ttsEngineType,
                geminiModel = prefs.geminiModel,
                geminiVoice = prefs.geminiVoice,
                edgeVoice = prefs.edgeVoice,
                offlineModelName = prefs.selectedTTSModel.orEmpty(),
                offlineSpeakerId = prefs.selectedSpeaker,
            )
        )
    }

    private fun identityFor(prefs: TtsPreferences, engine: TTSEngineType = prefs.ttsEngineType): VoicePoolIdentity {
        return when (engine) {
            TTSEngineType.GEMINI -> VoicePoolIdentity(
                engine = TTSEngineType.GEMINI.name,
                model = prefs.geminiModel.ifBlank { TtsPreferences.DEFAULT_GEMINI_MODEL },
                voice = prefs.geminiVoice.ifBlank { TtsPreferences.DEFAULT_GEMINI_VOICE },
                displayLabel = prefs.geminiVoice.ifBlank { TtsPreferences.DEFAULT_GEMINI_VOICE },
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
            TTSEngineType.EDGE_TTS,
            TTSEngineType.SYSTEM -> {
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

    private fun ttsPlay(forceActiveVoice: Boolean = false) {
        if (_ttsPlayStatus.value == TtsPlaybackStatus.IDLE) {
            syncMinimizeDefaultForCurrentBook()
        }
        setTtsPanelStatus(TtsPlayerPanelStatus.PanelShowPlayer) //显示TtsPlayer面板
        _showMenu.value = false  //隐藏其他菜单
        _ttsErrorBanner.value = null
        savedVoicePillJob?.cancel()
        pageController.ttsStateHolder.showSavedVoicePill(null, null)

        val currentPrefs = _ttsPrefs.value
        val currentEngine = currentPrefs?.ttsEngineType ?: TTSEngineType.EDGE_TTS
        val activeBookId = _book.value?.id ?: _currentBookId.value ?: 0L
        val activeChapterIdx = pageController.durChapterIndex

        if (forceActiveVoice) {
            lockedOfflineVoiceForChapter = null
        }
        val lockedVoice = lockedOfflineVoiceForChapter
            ?.takeIf { it.first == activeChapterIdx }
            ?.second

        // "Play Downloaded First": when opened from Offline Downloaded Audio OR when active voice
        // has 0% on disk and another voice is downloaded for this chapter, play the saved voice
        // from disk immediately (0 API tickets, airplane-mode safe).
        val savedFallbackVoice: SavedChapterVoiceInfo? = if (!forceActiveVoice && lockedVoice != null) {
            lockedVoice
        } else if (!forceActiveVoice && activeBookId > 0L && currentPrefs != null) {
            val activeIdentity = identityFor(currentPrefs)
            val activeStatus = offlineTtsDownloadManager.getChapterStatus(activeBookId, activeChapterIdx, activeIdentity)
            val hasActiveCache = activeStatus is OfflineChapterDownloadState.Downloaded ||
                activeStatus is OfflineChapterDownloadState.Partial
            if (!hasActiveCache) {
                offlineTtsDownloadManager.findPlayableSavedVoiceForChapter(
                    bookId = activeBookId,
                    chapterIndex = activeChapterIdx,
                    exclude = activeIdentity,
                )
            } else {
                null
            }
        } else {
            null
        }

        if (savedFallbackVoice == null && currentEngine == TTSEngineType.GEMINI &&
            geminiTtsCredentialStore.getApiKey().isBlank()
        ) {
            val altGeminiModel = GeminiTtsClient.alternateModelFor(currentPrefs?.geminiModel.orEmpty())
            val isOfflineDownloaded = activeBookId > 0L && currentPrefs != null && (
                offlineTtsDownloadManager.isChapterDownloaded(
                    bookId = activeBookId,
                    chapterIndex = activeChapterIdx,
                    engine = TTSEngineType.GEMINI.name,
                    voice = currentPrefs.geminiVoice,
                    model = currentPrefs.geminiModel,
                ) || (altGeminiModel != null && offlineTtsDownloadManager.isChapterDownloaded(
                    bookId = activeBookId,
                    chapterIndex = activeChapterIdx,
                    engine = TTSEngineType.GEMINI.name,
                    voice = currentPrefs.geminiVoice,
                    model = altGeminiModel,
                ))
            )
            if (!isOfflineDownloaded) {
                _ttsPlayStatus.value = TtsPlaybackStatus.PAUSED
                _ttsErrorBanner.value = TtsErrorBanner(
                    message = context.getString(R.string.tts_error_gemini_api_key_missing),
                    isApiKeyMissing = true,
                )
                return
            }
        }

        val isCloudEngine = currentEngine == TTSEngineType.EDGE_TTS || currentEngine == TTSEngineType.GEMINI
        if (savedFallbackVoice == null && isCloudEngine && !isDeviceOnline()) {
            val hasLocalAudio = currentPrefs != null &&
                isCurrentChapterCachedForEngine(activeBookId, activeChapterIdx, currentPrefs)
            if (!hasLocalAudio) {
                _ttsPlayStatus.value = TtsPlaybackStatus.PAUSED
                _ttsErrorBanner.value = TtsErrorBanner(
                    message = context.getString(R.string.tts_offline_rescue_msg),
                    isApiKeyMissing = false,
                    isOffline = true,
                )
                return
            }
        }

        Logger.i("MainReadViewModel::ttsPlay (savedFallback=${savedFallbackVoice?.displayName})")
        _ttsPlayStatus.value = TtsPlaybackStatus.PENDING_PLAYING
        pageController.startTtsService()
        viewModelScope.launchIO {
            _book.value?.let { book ->
                pageController.setTtsBookInfo(book)
            }
            val ttsConfig = getTtsConfig(overrideSaved = savedFallbackVoice)
            if (savedFallbackVoice != null && currentPrefs != null) {
                val activeLabel = identityFor(currentPrefs).displayLabel
                pageController.ttsStateHolder.showSavedVoicePill(
                    savedLabel = savedFallbackVoice.displayName,
                    targetLabel = activeLabel,
                )
                savedVoicePillJob = viewModelScope.launch {
                    delay(4000L)
                    pageController.ttsStateHolder.showSavedVoicePill(null, null)
                }
            }

            //防止定时器,暂停/或者修改其他配置时被重置了
            val currentPlayTime = _ttsPlayTimes.value
            if (currentPlayTime > 0) {
                pageController.setTtsTimer(currentPlayTime)
            }

            pageController.readPageNew(ttsConfig) { status ->
                if (status == StartTtsFinishedStatus.EngineInitSuccess) {
                    /* do nothing*/
                } else if (status == StartTtsFinishedStatus.EngineFailByNeedModel) {
                    _ttsPlayStatus.value = TtsPlaybackStatus.PAUSED
                    setTtsPanelStatus(TtsPlayerPanelStatus.PanelShowModelSelect)  //但是没有配置model,需要显示设置模型项
                } else if (status == StartTtsFinishedStatus.PlayStopFail) {
                    //当其开始新的播放,中间会停止掉就的播放,所以这里不需要重置状态
                    if (_ttsPlayStatus.value != TtsPlaybackStatus.PENDING_PLAYING) {
                        _ttsPlayStatus.value = TtsPlaybackStatus.PAUSED
                    }
                } else {        //失败的情况
                    _ttsPlayStatus.value = TtsPlaybackStatus.PAUSED
                    if (_ttsErrorBanner.value == null) {
                        _ttsErrorBanner.value = TtsErrorBanner(
                            message = context.getString(R.string.tts_init_failed),
                            isApiKeyMissing = false,
                        )
                    }
                }
            }
        }
    }

    override fun onTtsErrorMessage(message: String?, isApiKeyMissing: Boolean) {
        _ttsErrorBanner.value = message?.let { TtsErrorBanner(it, isApiKeyMissing) }
    }

    fun dismissTtsErrorBanner() {
        _ttsErrorBanner.value = null
    }

    fun clearStaleApiKeyBannerIfKeyPresent() {
        if (_ttsErrorBanner.value?.isApiKeyMissing == true &&
            geminiTtsCredentialStore.getApiKey().isNotBlank()
        ) {
            _ttsErrorBanner.value = null
        }
    }

    private fun isDeviceOnline(): Boolean = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
            ?: return@runCatching true
        val network = cm.activeNetwork ?: return@runCatching false
        val caps = cm.getNetworkCapabilities(network) ?: return@runCatching false
        caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }.getOrDefault(true)

    private fun isCurrentChapterCachedForEngine(
        bookId: Long,
        chapterIndex: Int,
        prefs: TtsPreferences,
    ): Boolean {
        if (bookId <= 0L) return false
        return runCatching {
            val status = offlineTtsDownloadManager.getChapterStatus(bookId, chapterIndex, identityFor(prefs))
            status is OfflineChapterDownloadState.Downloaded || status is OfflineChapterDownloadState.Partial
        }.getOrDefault(false)
    }

    fun retryTtsPlay() {
        _ttsErrorBanner.value = null
        ttsPlay()
    }

    fun playOfflineRescue() {
        _ttsErrorBanner.value = null
        pageController.ttsStateHolder.setDailyGeminiLimitReached(false)
        pageController.ttsStateHolder.clearNotice()
        viewModelScope.launch {
            val ttsPrefs = _ttsPrefs.value ?: return@launch
            val hdModels = _localTTSModels.value.ifEmpty {
                withContext(Dispatchers.IO) {
                    runCatching {
                        ttsModelsRepository.getDownloadedModels().firstOrNull().orEmpty()
                    }.getOrDefault(emptyList())
                }.also { loaded ->
                    if (loaded.isNotEmpty()) _localTTSModels.value = loaded
                }
            }
            val targetEngine = if (hdModels.isNotEmpty()) {
                TTSEngineType.OFFLINE_NEURAL_AI
            } else {
                TTSEngineType.SYSTEM
            }
            val selectedModel = if (targetEngine == TTSEngineType.OFFLINE_NEURAL_AI) {
                hdModels.firstOrNull { it.name == ttsPrefs.selectedTTSModel }?.name
                    ?: hdModels.first().name
            } else {
                ttsPrefs.selectedTTSModel
            }
            val updated = ttsPrefs.copy(
                ttsEngineType = targetEngine,
                selectedTTSModel = selectedModel,
                isFirstAiTtsSelection = false,
            )
            _ttsPrefs.value = updated
            ttsPreferencesUtil.updatePreferences(updated)
            persistPerBookVoiceMemory(updated)
            pageController.ttsStateHolder.updateActiveEngine(targetEngine)
            pageController.pauseTtsPlaying()
            ttsPlay(forceActiveVoice = true)
        }
    }

    fun dismissTtsNotice() {
        pageController.ttsStateHolder.clearNotice()
    }

    override fun onTtsPlayStatus(ttsPlayStatus: TtsPlaybackStatus) {
        // TTS 互斥（后启生效）：覆盖媒体键/蓝牙等非 toggleTts 启动路径（方案 §9，审查 G2）
        if (ttsPlayStatus == TtsPlaybackStatus.PLAYING && autoReadController.isActive) stopAutoReadInternal()
        _ttsPlayStatus.value = ttsPlayStatus
        Logger.d("MainReadViewModel::onTtsPlayStatus:$ttsPlayStatus")

        if (ttsPlayStatus == TtsPlaybackStatus.PLAYING) {
            //开始播放时, 尝试弹窗提示后台运行优化
            viewModelScope.launchIO {
                if (batteryOptimazePrefsUtil.enableShowToday() &&
                    !BatteryOptimizationHelper.isIgnoringBatteryOptimizations(context)) {
                    _showBatteryOptimizationDialog.value = true
                    //一天只显示一次, 显示了就需要更新显示的时间
                    batteryOptimazePrefsUtil.updateShowDay()
                }
            }
        }
    }

    override fun showTimerExpired() {
        _ttsPlayTimes.value = 0.0f  //重置定时器
        _showTimerExpired.value = true
    }

    private suspend fun getTtsConfig(overrideSaved: SavedChapterVoiceInfo? = null): TtsConfig {
        val ttsPref = ttsPreferencesUtil.ttsPreferencesFlow.firstOrNull()

        val ttsEngineType = if (overrideSaved != null) {
            TTSEngineType.fromString(overrideSaved.engine)
        } else {
            ttsPref?.ttsEngineType ?: TTSEngineType.EDGE_TTS
        }
        val engineType = ttsEngineType.engineCode

        var speed = ttsPref?.speed ?: 1.0f
        var pitch = ttsPref?.pitch ?: 1.0f

        speed = speed.coerceIn(TtsNavigator.TTS_MIN_SPEED, TtsNavigator.TTS_MAX_SPEED)
        pitch = pitch.coerceIn(TtsNavigator.TTS_MIN_PITCH, TtsNavigator.TTS_MAX_PITCH)

        val lang = ttsPref?.localeCode ?: _appPreferences.value?.language ?: "en"
        if (speed != _ttsSpeed.value) {
            _ttsSpeed.value = speed
        }
        if (pitch != _ttsPitch.value) {
            _ttsPitch.value = pitch
        }

        if (engineType == 0) {
            if (lang != _ttsLanguage.value?.code) {
                _ttsLanguage.value = LanguageInfo.fromCode(lang)
            }
        }

        val engineModel = if (overrideSaved != null && ttsEngineType == TTSEngineType.OFFLINE_NEURAL_AI) {
            overrideSaved.model
        } else {
            ttsPref?.selectedTTSModel.orEmpty()
        }
        val speaker = if (overrideSaved != null && ttsEngineType == TTSEngineType.OFFLINE_NEURAL_AI) {
            overrideSaved.voice.removePrefix("spk").toIntOrNull() ?: 0
        } else {
            ttsPref?.selectedSpeaker
        }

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
                modelData.name

                val baseDatas = modelData.base.orEmpty()
                if (baseDatas.isNotEmpty()) {
                    for (baseData in baseDatas) {
                        val fileId = baseData.name
                        val url = baseData.url
                        var localPath = ""
                        val file = File(
                            PathUtil.getDownloadDir(context, DownloadFileType.TTS_DEPENDENCY),
                            fileId
                        )
                        if (file.exists() && file.canRead() && file.isDirectory) {
                            localPath = file.absolutePath
                        }

                        if (localPath.isEmpty()) {
                            var fileName = fileId
                            if (!fileName.endsWith(".onnx")) {
                                fileName = "$fileName.onnx"
                            }
                            val file = File(
                                PathUtil.getDownloadDir(context, DownloadFileType.TTS_DEPENDENCY),
                                fileName
                            )
                            if (file.exists() && file.canRead() && file.isFile) {
                                localPath = file.absolutePath
                            }
                        }

                        if (localPath.isNotEmpty() && url.isNotEmpty() && fileId.isNotEmpty()) {
                            baseDataTriples.add(Triple(fileId, url, localPath))
                        } else {
                            Logger.e("MainReadViewModel:getTtsConfig:error:baseData:fileId=$file,url=$url,localPath=$localPath")
                        }
                    }
                }
            }

            val modelDirName = "$modelType-$modelLocale-$engineModel"
            val engineModelDir = File(PathUtil.getDownloadDir(context, DownloadFileType.TTS_MODEL), modelDirName)
            if (!engineModelDir.exists()) {
                val parent = PathUtil.getDownloadDir(context, DownloadFileType.TTS_MODEL)
                val fileList = parent.listFiles()
                if (!fileList.isNullOrEmpty()) {
                    for (file in fileList) {
                        if (file.name.contains(engineModel)
                            && file.isDirectory
                            && file.name.startsWith(modelType)
                        ) {
                            modelDir = file.absolutePath
                            break
                        }
                    }
                }
            } else {
                modelDir = engineModelDir.absolutePath
            }
        }

        return TtsConfig(
            engineType = engineType,
            engineModel = engineModel,
            modelType = modelType,
            modelDir = modelDir,
            baseDatas = baseDataTriples,
            speakerNum = speakerNum,

            speaker = speaker ?: 0,
            speed = speed,
            pitch = pitch,
            language = if (engineType == 1 && engineModel.isNotEmpty()) modelLocale else lang,
            geminiApiKey = geminiTtsCredentialStore.getApiKey(),
            geminiModel = if (overrideSaved != null && ttsEngineType == TTSEngineType.GEMINI) {
                overrideSaved.model.ifBlank { TtsPreferences.DEFAULT_GEMINI_MODEL }
            } else {
                ttsPref?.geminiModel ?: TtsPreferences.DEFAULT_GEMINI_MODEL
            },
            geminiVoice = if (overrideSaved != null && ttsEngineType == TTSEngineType.GEMINI) {
                GeminiTtsClient.sanitizeCoreVoiceName(overrideSaved.voice)
            } else {
                GeminiTtsClient.sanitizeCoreVoiceName(ttsPref?.geminiVoice)
            },
            geminiStylePrompt = ttsPref?.geminiStylePrompt.orEmpty(),
            edgeVoice = if (overrideSaved != null && ttsEngineType == TTSEngineType.EDGE_TTS) {
                overrideSaved.voice.ifBlank { TtsPreferences.DEFAULT_EDGE_VOICE }
            } else {
                ttsPref?.edgeVoice ?: TtsPreferences.DEFAULT_EDGE_VOICE
            },
            bookId = _book.value?.id ?: 0L,
            fallbackPolicy = ttsPref?.fallbackPolicy ?: TtsFallbackPolicy.AUTO_SWITCH_EDGE,
            dualVoiceHindiDialogue = if (ttsEngineType == TTSEngineType.GEMINI) {
                if (overrideSaved != null && overrideSaved.voice.contains("_dv1_")) {
                    true
                } else {
                    ttsPref?.dualVoiceHindiDialogue ?: false
                }
            } else {
                false
            },
            hindiDialogueVoice = ttsPref?.hindiDialogueVoice ?: TtsPreferences.DEFAULT_HINDI_VOICE,
            geminiApiKeys = geminiTtsCredentialStore.getApiKeys(),
            devanagariHinglishAudio = ttsPref?.devanagariHinglishAudio ?: true,
            customPronunciationsJson = ttsPref?.customPronunciationsJson.orEmpty(),
            audioPoolMaxMb = ttsPref?.audioPoolMaxMb ?: TtsPreferences.DEFAULT_AUDIO_POOL_MAX_MB,
            highlightSyncOffsetMs = kotlin.math.round((ttsPref?.highlightSyncOffsetSec ?: 0.0f) * 1000f).toLong(),
            overrideVoiceKey = overrideSaved?.voice.orEmpty(),
            studioVoicePolish = ttsPref?.studioVoicePolish ?: true,
        )
    }

    /****
     * 标题栏的TTS开关按钮, 触发权限申请或者不需要权限审查,都会走此方法
     */
    fun toggleTts() {
        val trState = _chapterTranslationState.value
        if (trState.isPlayingTranslatedAudio) {
            stopTranslatedAudioListen()
            return
        }
        if (trState.displayMode != com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL) {
            if (autoReadController.isActive) stopAutoReadInternal()
            toggleTranslatedAudioListen()
            return
        }
        val isPlayging = (_ttsPlayStatus.value == TtsPlaybackStatus.PLAYING)
        Logger.i("MainReadViewModel:toggleTts:isPlayging=$isPlayging,_ttsPlayStatus.value=${_ttsPlayStatus.value}")
        if (!isPlayging) {
            if (pageController.currentPage()?.text.isNullOrEmpty()) {
                ToastUtil.show(R.string.no_text_to_speech_on_current_page)
            } else {
                // TTS 互斥（后启生效）：TTS 启动前停自动阅读（方案 §9）
                if (autoReadController.isActive) stopAutoReadInternal()
                closeAllReaderMenusForListen()
                ttsPlay()
            }
        } else {
            pageController.stopTts()
            setTtsPanelStatus(TtsPlayerPanelStatus.PanelClose)
        }
    }

    fun hasGeminiKeysForTranslation(): Boolean = geminiTtsCredentialStore.getApiKeys().isNotEmpty()

    fun openChapterTranslateSheet() {
        if (_chapterTranslationState.value.isSheetVisible) {
            dismissChapterTranslateSheet()
            return
        }
        yieldTtsPlayerForReaderMenu()
        _isDrawerOpen.value = false
        _showReaderSettings.value = false
        _showReaderUISettings.value = false
        val bookId = _book.value?.id ?: 0L
        val currentState = _chapterTranslationState.value
        val chapterIdx = if (currentState.displayMode != com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL &&
            currentState.chapterWindow.isNotEmpty()
        ) {
            currentState.activeChapterIndex.coerceAtLeast(0)
        } else {
            pageController.durChapterIndex.coerceAtLeast(0)
        }
        val savedLang = com.wxn.reader.util.translation.BookTranslationManager.getSavedTargetLang(context)
        val hasKeys = geminiTtsCredentialStore.getApiKeys().isNotEmpty()
        val savedEngine = com.wxn.reader.util.translation.BookTranslationManager.getSavedEngine(context, hasKeys)
        val skipFootnotes = com.wxn.reader.util.translation.BookTranslationManager.isSkipFootnotesInAudio(context)
        val cached = if (bookId > 0L) {
            com.wxn.reader.util.translation.BookTranslationManager.loadCachedTranslation(
                context = context,
                bookId = bookId,
                chapterOrPageIndex = chapterIdx,
                targetLang = savedLang,
            )
        } else null
        _chapterTranslationState.update {
            it.copy(
                isSheetVisible = true,
                targetLang = savedLang,
                engine = savedEngine,
                skipFootnotesInAudio = skipFootnotes,
                cachedTranslation = cached,
                activeChapterIndex = chapterIdx,
                errorMessage = null,
            )
        }
    }

    fun dismissChapterTranslateSheet() {
        _chapterTranslationState.update { it.copy(isSheetVisible = false) }
    }

    fun setChapterTranslateTargetLang(langCode: String) {
        com.wxn.reader.util.translation.BookTranslationManager.saveTargetLang(context, langCode)
        cancelChapterPrefetch(clearPendingReady = true)
        val bookId = _book.value?.id ?: 0L
        val currentState = _chapterTranslationState.value
        val chapterIdx = if (currentState.displayMode != com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL &&
            currentState.chapterWindow.isNotEmpty()
        ) {
            currentState.activeChapterIndex.coerceAtLeast(0)
        } else {
            pageController.durChapterIndex.coerceAtLeast(0)
        }
        val cached = if (bookId > 0L) {
            com.wxn.reader.util.translation.BookTranslationManager.loadCachedTranslation(
                context = context,
                bookId = bookId,
                chapterOrPageIndex = chapterIdx,
                targetLang = langCode,
            )
        } else null
        _chapterTranslationState.update {
            it.copy(
                targetLang = langCode,
                cachedTranslation = cached,
                activeChapterIndex = chapterIdx,
                errorMessage = null,
            )
        }
        if (currentState.displayMode != com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL) {
            loadTranslatedChapterWindow(anchorChapterIndex = chapterIdx, forceRebuild = true)
        }
    }

    fun setChapterTranslateEngine(engine: com.wxn.reader.util.translation.TranslationEngine) {
        com.wxn.reader.util.translation.BookTranslationManager.saveEngine(context, engine)
        _chapterTranslationState.update { it.copy(engine = engine, errorMessage = null) }
    }

    fun setChapterTranslateDisplayMode(mode: com.wxn.reader.util.translation.TranslationDisplayMode) {
        if (mode == com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL) {
            cancelChapterPrefetch(clearPendingReady = true)
            stopTranslatedAudioListen()
        }
        val bookId = _book.value?.id ?: _currentBookId.value ?: 0L
        com.wxn.reader.util.translation.BookTranslationManager.saveBookDisplayMode(context, bookId, mode)
        _chapterTranslationState.update { it.copy(displayMode = mode, errorMessage = null) }
        if (mode != com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL) {
            val anchor = pageController.durChapterIndex.coerceAtLeast(0)
            loadTranslatedChapterWindow(anchorChapterIndex = anchor, resetScroll = false)
        }
    }

    fun setSkipFootnotesInAudio(skip: Boolean) {
        com.wxn.reader.util.translation.BookTranslationManager.setSkipFootnotesInAudio(context, skip)
        _chapterTranslationState.update { it.copy(skipFootnotesInAudio = skip) }
    }

    fun setBilingualAudioMode(mode: com.wxn.reader.util.translation.BilingualAudioMode) {
        com.wxn.reader.util.translation.BookTranslationManager.saveBilingualAudioMode(context, mode)
        _chapterTranslationState.update { it.copy(bilingualAudioMode = mode) }
    }

    fun setHindiTranslationStyle(style: com.wxn.reader.util.translation.HindiTranslationStyle) {
        com.wxn.reader.util.translation.BookTranslationManager.saveHindiTranslationStyle(context, style)
        cancelChapterPrefetch(clearPendingReady = true)
        val bookId = _book.value?.id ?: 0L
        val currentState = _chapterTranslationState.value
        val chapterIdx = if (currentState.displayMode != com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL &&
            currentState.chapterWindow.isNotEmpty()
        ) {
            currentState.activeChapterIndex.coerceAtLeast(0)
        } else {
            pageController.durChapterIndex.coerceAtLeast(0)
        }
        val cached = if (bookId > 0L) {
            com.wxn.reader.util.translation.BookTranslationManager.loadCachedTranslation(
                context = context,
                bookId = bookId,
                chapterOrPageIndex = chapterIdx,
                targetLang = currentState.targetLang,
                hindiStyle = style,
            )
        } else null
        _chapterTranslationState.update {
            it.copy(
                hindiStyle = style,
                cachedTranslation = cached,
                activeChapterIndex = chapterIdx,
                errorMessage = null,
            )
        }
        if (currentState.displayMode != com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL) {
            loadTranslatedChapterWindow(anchorChapterIndex = chapterIdx, forceRebuild = true)
        }
    }

    fun translateCurrentChapter(forceRefresh: Boolean = false, chapterIndexOverride: Int? = null) {
        val currentState = _chapterTranslationState.value
        if (currentState.isTranslating) return
        val bookId = _book.value?.id ?: 0L
        val chapterIdx = (chapterIndexOverride ?: if (currentState.displayMode != com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL &&
            currentState.chapterWindow.isNotEmpty()
        ) {
            currentState.activeChapterIndex
        } else {
            pageController.durChapterIndex
        }).coerceAtLeast(0)

        if (!forceRefresh && currentState.cachedTranslation != null &&
            currentState.cachedTranslation.targetLang.equals(currentState.targetLang, ignoreCase = true) &&
            currentState.cachedTranslation.chapterOrPageIndex == chapterIdx &&
            (!currentState.targetLang.equals("hi", ignoreCase = true) ||
                currentState.cachedTranslation.hindiStyle == currentState.hindiStyle.name)
        ) {
            val nextMode = if (currentState.displayMode == com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL) {
                com.wxn.reader.util.translation.TranslationDisplayMode.TRANSLATED
            } else {
                currentState.displayMode
            }
            com.wxn.reader.util.translation.BookTranslationManager.saveBookDisplayMode(context, bookId, nextMode)
            _chapterTranslationState.update {
                it.copy(
                    displayMode = nextMode,
                    isSheetVisible = false,
                    activeChapterIndex = chapterIdx,
                    errorMessage = null,
                )
            }
            loadTranslatedChapterWindow(anchorChapterIndex = chapterIdx, resetScroll = false)
            return
        }

        chapterTranslateJob?.cancel()
        chapterTranslateJob = viewModelScope.launchIO {
            val paragraphs = extractChapterParagraphsForTranslation(chapterIdx)
            if (paragraphs.isEmpty()) {
                _chapterTranslationState.update {
                    it.copy(errorMessage = "No readable text found in this chapter.")
                }
                return@launchIO
            }
            _chapterTranslationState.update {
                it.copy(
                    isTranslating = true,
                    statusMessage = "Starting translation...",
                    errorMessage = null,
                )
            }
            val detectedFormat = _book.value?.filePath?.substringAfterLast('.', "")
                ?.uppercase(java.util.Locale.US)
                ?.ifBlank { "EPUB" }
                ?: "EPUB"
            val result = com.wxn.reader.util.translation.BookTranslationManager.translateParagraphs(
                context = context,
                bookId = bookId,
                chapterOrPageIndex = chapterIdx,
                originalParagraphs = paragraphs,
                targetLang = currentState.targetLang,
                engine = currentState.engine,
                geminiApiKeys = geminiTtsCredentialStore.getApiKeys(),
                sourceLang = _book.value?.language ?: "en",
                bookFormat = detectedFormat,
                forceRefresh = forceRefresh,
                hindiStyle = currentState.hindiStyle,
                onStatus = { status ->
                    _chapterTranslationState.update { it.copy(statusMessage = status) }
                },
            )
            result.fold(
                onSuccess = { cached ->
                    pendingReadyByChapter.remove(chapterIdx)
                    _chapterTranslationState.update { st ->
                        val nextMode = if (st.displayMode == com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL) {
                            com.wxn.reader.util.translation.TranslationDisplayMode.TRANSLATED
                        } else {
                            st.displayMode
                        }
                        com.wxn.reader.util.translation.BookTranslationManager.saveBookDisplayMode(context, bookId, nextMode)
                        val updatedWindow = st.chapterWindow.map { block ->
                            if (block.chapterIndex == chapterIdx) {
                                block.copy(
                                    targetLang = cached.targetLang,
                                    originalParagraphs = cached.originalParagraphs,
                                    translatedParagraphs = cached.translatedParagraphs,
                                    isTranslated = true,
                                    isPrefetching = false,
                                    cachedTranslation = cached,
                                )
                            } else {
                                block
                            }
                        }
                        st.copy(
                            isTranslating = false,
                            statusMessage = cached.fallbackNotice,
                            errorMessage = null,
                            cachedTranslation = cached,
                            displayMode = nextMode,
                            isSheetVisible = false,
                            activeChapterIndex = chapterIdx,
                            chapterWindow = updatedWindow,
                            pendingReadyChapterIndex = if (st.pendingReadyChapterIndex == chapterIdx) null else st.pendingReadyChapterIndex,
                            pendingReadyLangName = if (st.pendingReadyChapterIndex == chapterIdx) null else st.pendingReadyLangName,
                        )
                    }
                    loadTranslatedChapterWindow(anchorChapterIndex = chapterIdx, forceRebuild = false)
                    if (!cached.fallbackNotice.isNullOrBlank()) {
                        viewModelScope.launchMain {
                            android.widget.Toast.makeText(
                                context,
                                cached.fallbackNotice,
                                android.widget.Toast.LENGTH_LONG,
                            ).show()
                        }
                    }
                },
                onFailure = { error ->
                    val mapped = com.wxn.reader.util.ErrorReportManager.recordAndMap(
                        context = context,
                        throwable = error,
                        bookFormat = detectedFormat,
                        modelCalled = if (currentState.engine == com.wxn.reader.util.translation.TranslationEngine.SMART_AI) {
                            com.wxn.reader.util.translation.BookTranslationManager.GEMINI_TEXT_MODEL
                        } else {
                            "mlkit-offline"
                        },
                    )
                    _chapterTranslationState.update {
                        it.copy(
                            isTranslating = false,
                            statusMessage = null,
                            errorMessage = mapped.userMessage,
                        )
                    }
                },
            )
        }
    }

    fun translateOfflineInstead() {
        setChapterTranslateEngine(com.wxn.reader.util.translation.TranslationEngine.OFFLINE)
        _chapterTranslationState.update {
            it.copy(statusMessage = "Smart AI busy — translating offline...")
        }
        translateCurrentChapter(forceRefresh = true)
    }

    fun translateChapterFromOverlay(chapterIndex: Int) {
        val st = _chapterTranslationState.value
        if (st.displayMode == com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL) return
        if (prefetchChapterJob?.isActive == true && prefetchTargetChapterIndex == chapterIndex) return
        val bookId = _book.value?.id ?: 0L
        if (bookId <= 0L) return

        cancelChapterPrefetch(clearPendingReady = false)
        prefetchTargetChapterIndex = chapterIndex
        _chapterTranslationState.update { cur ->
            cur.copy(
                chapterWindow = cur.chapterWindow.map { block ->
                    if (block.chapterIndex == chapterIndex) block.copy(isPrefetching = true) else block
                }
            )
        }
        val reqLang = st.targetLang
        val reqStyle = st.hindiStyle
        val reqEngine = st.engine
        prefetchChapterJob = viewModelScope.launchIO {
            try {
                val paragraphs = extractChapterParagraphsForTranslation(chapterIndex)
                if (paragraphs.isEmpty()) {
                    clearPrefetchingFlag(chapterIndex)
                    return@launchIO
                }
                val detectedFormat = _book.value?.filePath?.substringAfterLast('.', "")
                    ?.uppercase(java.util.Locale.US)
                    ?.ifBlank { "EPUB" }
                    ?: "EPUB"
                val result = com.wxn.reader.util.translation.BookTranslationManager.translateParagraphs(
                    context = context,
                    bookId = bookId,
                    chapterOrPageIndex = chapterIndex,
                    originalParagraphs = paragraphs,
                    targetLang = reqLang,
                    engine = reqEngine,
                    geminiApiKeys = geminiTtsCredentialStore.getApiKeys(),
                    sourceLang = _book.value?.language ?: "en",
                    bookFormat = detectedFormat,
                    forceRefresh = false,
                    hindiStyle = reqStyle,
                )
                result.fold(
                    onSuccess = { cached ->
                        applyCompletedChapterTranslation(chapterIndex, cached, reqLang, reqStyle)
                    },
                    onFailure = {
                        clearPrefetchingFlag(chapterIndex)
                    },
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                clearPrefetchingFlag(chapterIndex)
                throw e
            } finally {
                if (prefetchTargetChapterIndex == chapterIndex) {
                    prefetchTargetChapterIndex = null
                }
            }
        }
    }

    fun onTranslatedActiveChapterChanged(newChapterIndex: Int, inChapterProgress: Float = 0f) {
        val st = _chapterTranslationState.value
        if (st.displayMode == com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL) return
        val chaptersSnapshot = cachedChaptersSnapshot
        val pos = chapterPosByIndexCache[newChapterIndex] ?: -1
        if (pos >= 0 && chaptersSnapshot.isNotEmpty()) {
            val ch = chaptersSnapshot[pos]
            val startP = ch.chapterProgress.toDouble()
            val endP = if (pos < chaptersSnapshot.lastIndex) {
                chaptersSnapshot[pos + 1].chapterProgress.toDouble()
            } else {
                1.0
            }
            val hasValidRange = startP.isFinite() && endP.isFinite() &&
                startP in 0.0..1.0 && endP in startP..1.0 && endP > startP
            val computed = if (hasValidRange) {
                (startP + (endP - startP) * inChapterProgress.coerceIn(0f, 1f)).coerceIn(0.0, 1.0)
            } else {
                ((pos + inChapterProgress.coerceIn(0f, 1f).toDouble()) / chaptersSnapshot.size.coerceAtLeast(1)).coerceIn(0.0, 1.0)
            }
            _readProgression.value = computed
        }

        if (newChapterIndex == st.activeChapterIndex) return

        if (!st.isPlayingTranslatedAudio) {
            pageController.durChapterIndex = newChapterIndex
        }
        _curChapterIndex.value = newChapterIndex
        _curChapterName.value = getChapterName(newChapterIndex)

        val pendingForNew = pendingReadyByChapter[newChapterIndex]
        val newCachedInWindow = st.chapterWindow
            .firstOrNull { it.chapterIndex == newChapterIndex }
            ?.cachedTranslation
        val isPaginated = _readerPreferences.value.scroll != 6
        _chapterTranslationState.update { cur ->
            cur.copy(
                activeChapterIndex = newChapterIndex,
                pendingReadyChapterIndex = pendingForNew?.let { newChapterIndex },
                pendingReadyLangName = pendingForNew?.let {
                    com.wxn.reader.util.translation.BookTranslationManager.findLanguage(it.targetLang).displayName
                },
                cachedTranslation = newCachedInWindow ?: if (isPaginated && !cur.isSheetVisible) cur.cachedTranslation else null,
            )
        }
        loadTranslatedChapterWindow(anchorChapterIndex = newChapterIndex, forceRebuild = false)
    }

    fun triggerTranslatedLookaheadPrefetch(fromChapterIndex: Int) {
        val st = _chapterTranslationState.value
        if (st.displayMode == com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL) return
        val bookId = _book.value?.id ?: 0L
        if (bookId <= 0L) return

        val (_, _, nextIdx) = getChapterNeighbors(fromChapterIndex)
        if (nextIdx == null) return

        // Already translated in window or awaiting Option B switch
        val existingBlock = st.chapterWindow.firstOrNull { it.chapterIndex == nextIdx }
        if (existingBlock?.isTranslated == true || pendingReadyByChapter.containsKey(nextIdx)) return
        // Strictly capped at 1 chapter ahead; don't duplicate if already in flight for nextIdx
        if (prefetchChapterJob?.isActive == true && prefetchTargetChapterIndex == nextIdx) return

        val reqLang = st.targetLang
        val reqStyle = st.hindiStyle
        val reqEngine = st.engine

        cancelChapterPrefetch(clearPendingReady = false)
        prefetchTargetChapterIndex = nextIdx
        prefetchChapterJob = viewModelScope.launchIO {
            try {
                // Step 1: Check disk cache first (0 API cost)
                val diskCached = com.wxn.reader.util.translation.BookTranslationManager.loadCachedTranslation(
                    context = context,
                    bookId = bookId,
                    chapterOrPageIndex = nextIdx,
                    targetLang = reqLang,
                    hindiStyle = reqStyle,
                )
                if (diskCached != null && diskCached.translatedParagraphs.isNotEmpty()) {
                    applyCompletedChapterTranslation(nextIdx, diskCached, reqLang, reqStyle)
                    return@launchIO
                }

                // Step 2: Cache miss -> mark inline status pill & launch 1 background translation
                _chapterTranslationState.update { cur ->
                    cur.copy(
                        chapterWindow = cur.chapterWindow.map { block ->
                            if (block.chapterIndex == nextIdx) block.copy(isPrefetching = true) else block
                        }
                    )
                }
                val paragraphs = extractChapterParagraphsForTranslation(nextIdx)
                if (paragraphs.isEmpty()) {
                    clearPrefetchingFlag(nextIdx)
                    return@launchIO
                }
                val detectedFormat = _book.value?.filePath?.substringAfterLast('.', "")
                    ?.uppercase(java.util.Locale.US)
                    ?.ifBlank { "EPUB" }
                    ?: "EPUB"
                val result = com.wxn.reader.util.translation.BookTranslationManager.translateParagraphs(
                    context = context,
                    bookId = bookId,
                    chapterOrPageIndex = nextIdx,
                    originalParagraphs = paragraphs,
                    targetLang = reqLang,
                    engine = reqEngine,
                    geminiApiKeys = geminiTtsCredentialStore.getApiKeys(),
                    sourceLang = _book.value?.language ?: "en",
                    bookFormat = detectedFormat,
                    forceRefresh = false,
                    hindiStyle = reqStyle,
                )
                result.fold(
                    onSuccess = { cached ->
                        applyCompletedChapterTranslation(nextIdx, cached, reqLang, reqStyle)
                    },
                    onFailure = {
                        clearPrefetchingFlag(nextIdx)
                    },
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                clearPrefetchingFlag(nextIdx)
                throw e
            } finally {
                if (prefetchTargetChapterIndex == nextIdx) {
                    prefetchTargetChapterIndex = null
                }
            }
        }
    }

    fun applyPendingTranslatedChapter(chapterIndex: Int) {
        val cached = pendingReadyByChapter.remove(chapterIndex) ?: return
        _chapterTranslationState.update { cur ->
            val updatedWindow = cur.chapterWindow.map { block ->
                if (block.chapterIndex == chapterIndex) {
                    block.copy(
                        targetLang = cached.targetLang,
                        originalParagraphs = cached.originalParagraphs,
                        translatedParagraphs = cached.translatedParagraphs,
                        isTranslated = true,
                        isPrefetching = false,
                        cachedTranslation = cached,
                    )
                } else {
                    block
                }
            }
            cur.copy(
                chapterWindow = updatedWindow,
                cachedTranslation = if (cur.activeChapterIndex == chapterIndex) cached else cur.cachedTranslation,
                pendingReadyChapterIndex = if (cur.pendingReadyChapterIndex == chapterIndex) null else cur.pendingReadyChapterIndex,
                pendingReadyLangName = if (cur.pendingReadyChapterIndex == chapterIndex) null else cur.pendingReadyLangName,
            )
        }
    }

    private fun applyCompletedChapterTranslation(
        chapterIndex: Int,
        cached: com.wxn.reader.util.translation.CachedTranslation,
        reqLang: String,
        reqStyle: com.wxn.reader.util.translation.HindiTranslationStyle,
    ) {
        _chapterTranslationState.update { cur ->
            if (cur.displayMode == com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL) return@update cur
            if (!cur.targetLang.equals(reqLang, ignoreCase = true)) return@update cur
            if (reqLang.equals("hi", ignoreCase = true) && cur.hindiStyle != reqStyle) return@update cur

            val existingBlock = cur.chapterWindow.firstOrNull { it.chapterIndex == chapterIndex }
            val userReadingThisInEnglish = cur.activeChapterIndex == chapterIndex &&
                existingBlock != null &&
                !existingBlock.isTranslated &&
                existingBlock.originalParagraphs.isNotEmpty()

            if (userReadingThisInEnglish) {
                // LOCKED Option B: Keep English steady, show quiet 1-tap tonal pill ("Hindi ready · Switch")
                pendingReadyByChapter[chapterIndex] = cached
                val langName = com.wxn.reader.util.translation.BookTranslationManager
                    .findLanguage(cached.targetLang).displayName
                cur.copy(
                    chapterWindow = cur.chapterWindow.map { block ->
                        if (block.chapterIndex == chapterIndex) block.copy(isPrefetching = false) else block
                    },
                    pendingReadyChapterIndex = chapterIndex,
                    pendingReadyLangName = langName,
                )
            } else {
                // Case 1: User is still reading another chapter (e.g. N) -> swap silently in-place
                pendingReadyByChapter.remove(chapterIndex)
                val updatedWindow = cur.chapterWindow.map { block ->
                    if (block.chapterIndex == chapterIndex) {
                        block.copy(
                            targetLang = cached.targetLang,
                            originalParagraphs = cached.originalParagraphs,
                            translatedParagraphs = cached.translatedParagraphs,
                            isTranslated = true,
                            isPrefetching = false,
                            cachedTranslation = cached,
                        )
                    } else {
                        block
                    }
                }
                cur.copy(
                    chapterWindow = updatedWindow,
                    cachedTranslation = if (cur.activeChapterIndex == chapterIndex) cached else cur.cachedTranslation,
                )
            }
        }
    }

    private fun clearPrefetchingFlag(chapterIndex: Int) {
        _chapterTranslationState.update { cur ->
            if (cur.chapterWindow.none { it.chapterIndex == chapterIndex && it.isPrefetching }) cur
            else cur.copy(
                chapterWindow = cur.chapterWindow.map { block ->
                    if (block.chapterIndex == chapterIndex) block.copy(isPrefetching = false) else block
                }
            )
        }
    }

    private fun cancelChapterPrefetch(clearPendingReady: Boolean = true) {
        val target = prefetchTargetChapterIndex
        prefetchChapterJob?.cancel()
        prefetchChapterJob = null
        prefetchTargetChapterIndex = null
        if (target != null) {
            clearPrefetchingFlag(target)
        }
        if (clearPendingReady) {
            pendingReadyByChapter.clear()
            _chapterTranslationState.update { cur ->
                if (cur.pendingReadyChapterIndex == null) cur
                else cur.copy(pendingReadyChapterIndex = null, pendingReadyLangName = null)
            }
        }
    }

    private fun getChapterNeighbors(chapterIndex: Int): Triple<Int?, Int, Int?> {
        val chapters = cachedChaptersSnapshot
        if (chapters.isNotEmpty()) {
            val pos = chapterPosByIndexCache[chapterIndex] ?: -1
            if (pos >= 0) {
                val prev = if (pos > 0) chapters[pos - 1].chapterIndex else null
                val next = if (pos < chapters.lastIndex) chapters[pos + 1].chapterIndex else null
                return Triple(prev, chapterIndex, next)
            }
        }
        val total = pageController.chapterSize.coerceAtLeast(1)
        val clamped = chapterIndex.coerceIn(0, total - 1)
        val prev = if (clamped > 0) clamped - 1 else null
        val next = if (clamped < total - 1) clamped + 1 else null
        return Triple(prev, clamped, next)
    }

    private fun loadTranslatedChapterWindow(
        anchorChapterIndex: Int,
        resetScroll: Boolean = false,
        forceRebuild: Boolean = false,
    ) {
        val st = _chapterTranslationState.value
        val bookId = _book.value?.id ?: 0L
        if (bookId <= 0L) return

        val reqLang = st.targetLang
        val reqStyle = st.hindiStyle
        val (prevIdx, curIdx, nextIdx) = getChapterNeighbors(anchorChapterIndex)
        val targetIndices = listOfNotNull(prevIdx, curIdx, nextIdx).distinct().sorted()
        val preserved = if (forceRebuild) {
            emptyMap()
        } else {
            st.chapterWindow
                .filter { it.chapterIndex in targetIndices && it.targetLang.equals(reqLang, ignoreCase = true) }
                .associateBy { it.chapterIndex }
        }

        windowLoadJob?.cancel()
        windowLoadJob = viewModelScope.launchIO {
            val blocks = mutableListOf<TranslatedChapterBlock>()
            for (idx in targetIndices) {
                val existing = preserved[idx]
                if (existing != null && existing.isTranslated) {
                    blocks.add(existing)
                    continue
                }
                val title = getChapterName(idx).ifBlank { "Chapter ${idx + 1}" }
                val cached = com.wxn.reader.util.translation.BookTranslationManager.loadCachedTranslation(
                    context = context,
                    bookId = bookId,
                    chapterOrPageIndex = idx,
                    targetLang = reqLang,
                    hindiStyle = reqStyle,
                )
                if (cached != null && cached.translatedParagraphs.isNotEmpty()) {
                    pendingReadyByChapter.remove(idx)
                    blocks.add(
                        TranslatedChapterBlock(
                            chapterIndex = idx,
                            chapterTitle = title,
                            targetLang = reqLang,
                            originalParagraphs = cached.originalParagraphs,
                            translatedParagraphs = cached.translatedParagraphs,
                            isTranslated = true,
                            isPrefetching = false,
                            cachedTranslation = cached,
                        )
                    )
                } else if (existing != null && existing.originalParagraphs.isNotEmpty()) {
                    blocks.add(
                        existing.copy(
                            isPrefetching = (prefetchTargetChapterIndex == idx),
                        )
                    )
                } else {
                    val originalParas = extractChapterParagraphsForTranslation(idx)
                    blocks.add(
                        TranslatedChapterBlock(
                            chapterIndex = idx,
                            chapterTitle = title,
                            targetLang = reqLang,
                            originalParagraphs = originalParas,
                            translatedParagraphs = emptyList(),
                            isTranslated = false,
                            isPrefetching = (prefetchTargetChapterIndex == idx),
                            cachedTranslation = null,
                        )
                    )
                }
            }

            // Prune pendingReady entries outside the sliding window
            pendingReadyByChapter.keys.retainAll(targetIndices.toSet())

            val jumpSeq = if (resetScroll) ++translatedJumpSeqCounter else null
            _chapterTranslationState.update { cur ->
                if (cur.displayMode == com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL) return@update cur
                if (!cur.targetLang.equals(reqLang, ignoreCase = true)) return@update cur
                if (reqLang.equals("hi", ignoreCase = true) && cur.hindiStyle != reqStyle) return@update cur
                val anchorBlock = blocks.firstOrNull { it.chapterIndex == curIdx }
                val isPaginated = _readerPreferences.value.scroll != 6
                val pendingForAnchor = pendingReadyByChapter[curIdx]
                cur.copy(
                    activeChapterIndex = curIdx,
                    chapterWindow = blocks,
                    cachedTranslation = anchorBlock?.cachedTranslation
                        ?: if (isPaginated && !cur.isSheetVisible) cur.cachedTranslation else null,
                    pendingReadyChapterIndex = pendingForAnchor?.let { curIdx },
                    pendingReadyLangName = pendingForAnchor?.let {
                        com.wxn.reader.util.translation.BookTranslationManager.findLanguage(it.targetLang).displayName
                    },
                    jumpToChapterSeq = jumpSeq ?: cur.jumpToChapterSeq,
                    jumpToChapterIndex = if (resetScroll) curIdx else cur.jumpToChapterIndex,
                )
            }
        }
    }

    private suspend fun extractChapterParagraphsForTranslation(chapterIndex: Int): List<String> = withContext(Dispatchers.IO) {
        val result = mutableListOf<String>()
        val seen = HashSet<Int>()
        val factory = pageController.pageFactory
        val cached = pageController.getCachedChapter(chapterIndex)
        if (cached != null && cached.position == chapterIndex) {
            for (page in cached.pages) {
                for (line in page.textLines) {
                    val pIdx = line.paragraphIndex
                    if (seen.add(pIdx)) {
                        val rt = factory?.getReaderText(chapterIndex, pIdx)
                        val txt = when (rt) {
                            is ReaderText.Chapter -> rt.title
                            is ReaderText.Text -> rt.line
                            else -> ""
                        }.trim()
                        if (txt.isNotEmpty()) result.add(txt)
                    }
                }
            }
            if (result.isEmpty()) {
                for (page in cached.pages) {
                    page.text.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.forEach {
                        result.add(it)
                    }
                }
            }
        }
        if (result.isEmpty()) {
            val book = _book.value
            val chapter = chapterByIndexCache[chapterIndex]
            if (book != null && chapter != null) {
                try {
                    val rawItems = BookHelper.loadChapterContent(context, book, chapter, textParser)
                    for (item in rawItems) {
                        val txt = when (item) {
                            is ReaderText.Chapter -> item.title
                            is ReaderText.Text -> if (item.tryParseToImage() != null) "" else item.line
                            else -> ""
                        }.trim()
                        if (txt.isNotEmpty()) result.add(txt)
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.w("MainReadViewModel: extractChapterParagraphs($chapterIndex) failed: ${e.message}")
                }
            }
        }
        if (_book.value?.fileType.equals("pdf", ignoreCase = true)) {
            com.wxn.bookparser.parser.pdf.PdfTextCleaner.cleanPageText(result.joinToString("\n")).paragraphs
        } else {
            result
        }
    }

    fun toggleTranslatedAudioListen() {
        val st = _chapterTranslationState.value
        if (st.isPlayingTranslatedAudio ||
            (_ttsPlayStatus.value == TtsPlaybackStatus.PLAYING && st.displayMode != com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL)
        ) {
            stopTranslatedAudioListen()
            return
        }
        launchTranslatedAudioListen(startParagraphIndex = 0, prefsOverride = null)
    }

    private fun launchTranslatedAudioListen(
        startParagraphIndex: Int = 0,
        prefsOverride: TtsPreferences? = null,
    ) {
        val st = _chapterTranslationState.value
        val bookId = _book.value?.id ?: _currentBookId.value ?: 0L
        val chIdx = pageController.durChapterIndex.coerceAtLeast(0)
        val nextMode = if (st.displayMode == com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL) {
            com.wxn.reader.util.translation.TranslationDisplayMode.TRANSLATED
        } else {
            st.displayMode
        }
        com.wxn.reader.util.translation.BookTranslationManager.saveBookDisplayMode(context, bookId, nextMode)

        // Route translated / bilingual narration through real TtsPlayer + progressive auto-follow
        pageController.stopTts()
        translatedAudioJob?.cancel()
        if (_ttsPlayStatus.value == TtsPlaybackStatus.IDLE) {
            syncMinimizeDefaultForCurrentBook()
        }
        closeAllReaderMenusForListen()
        setTtsPanelStatus(TtsPlayerPanelStatus.PanelShowPlayer)
        _ttsErrorBanner.value = null
        _ttsPlayStatus.value = TtsPlaybackStatus.PENDING_PLAYING
        _chapterTranslationState.update {
            it.copy(
                displayMode = nextMode,
                isPlayingTranslatedAudio = true,
                isSheetVisible = false,
                errorMessage = null,
            )
        }

        translatedAudioJob = viewModelScope.launch {
            var cached = st.cachedTranslation?.takeIf {
                it.chapterOrPageIndex == chIdx &&
                    it.targetLang.equals(st.targetLang, ignoreCase = true) &&
                    it.translatedParagraphs.isNotEmpty()
            }
            if (cached == null && bookId > 0L) {
                cached = withContext(Dispatchers.IO) {
                    com.wxn.reader.util.translation.BookTranslationManager.loadCachedTranslation(
                        context = context,
                        bookId = bookId,
                        chapterOrPageIndex = chIdx,
                        targetLang = st.targetLang,
                    )
                }
            }
            if (cached == null || cached.translatedParagraphs.isEmpty()) {
                val paragraphs = extractChapterParagraphsForTranslation(chIdx)
                if (paragraphs.isEmpty()) {
                    _ttsPlayStatus.value = TtsPlaybackStatus.IDLE
                    setTtsPanelStatus(TtsPlayerPanelStatus.PanelClose)
                    _chapterTranslationState.update { it.copy(isPlayingTranslatedAudio = false) }
                    ToastUtil.show("No readable text found in this chapter.")
                    return@launch
                }
                val detectedFormat = _book.value?.filePath?.substringAfterLast('.', "")
                    ?.uppercase(java.util.Locale.US)
                    ?.ifBlank { "EPUB" }
                    ?: "EPUB"
                _chapterTranslationState.update {
                    it.copy(isTranslating = true, statusMessage = "Translating for Listen...")
                }
                val trResult = com.wxn.reader.util.translation.BookTranslationManager.translateParagraphs(
                    context = context,
                    bookId = bookId,
                    chapterOrPageIndex = chIdx,
                    originalParagraphs = paragraphs,
                    targetLang = st.targetLang,
                    engine = st.engine,
                    geminiApiKeys = geminiTtsCredentialStore.getApiKeys(),
                    sourceLang = _book.value?.language ?: "en",
                    bookFormat = detectedFormat,
                    forceRefresh = false,
                    hindiStyle = st.hindiStyle,
                    onStatus = { status ->
                        _chapterTranslationState.update { it.copy(statusMessage = status) }
                    },
                )
                val resolved = trResult.getOrElse { error ->
                    val mapped = com.wxn.reader.util.ErrorReportManager.recordAndMap(
                        context = context,
                        throwable = error,
                        bookFormat = detectedFormat,
                        modelCalled = if (st.engine == com.wxn.reader.util.translation.TranslationEngine.SMART_AI) {
                            com.wxn.reader.util.translation.BookTranslationManager.GEMINI_TEXT_MODEL
                        } else {
                            "mlkit-offline"
                        },
                    )
                    _ttsPlayStatus.value = TtsPlaybackStatus.IDLE
                    setTtsPanelStatus(TtsPlayerPanelStatus.PanelClose)
                    _chapterTranslationState.update {
                        it.copy(
                            isTranslating = false,
                            isPlayingTranslatedAudio = false,
                            statusMessage = null,
                            errorMessage = mapped.userMessage,
                        )
                    }
                    ToastUtil.show(mapped.userMessage)
                    return@launch
                }
                cached = resolved
                _chapterTranslationState.update {
                    it.copy(
                        isTranslating = false,
                        statusMessage = resolved.fallbackNotice,
                        cachedTranslation = resolved,
                    )
                }
                if (!resolved.fallbackNotice.isNullOrBlank()) {
                    ToastUtil.show(resolved.fallbackNotice)
                }
            } else {
                _chapterTranslationState.update { it.copy(cachedTranslation = cached) }
            }

            val effectiveAudioMode = if (nextMode == com.wxn.reader.util.translation.TranslationDisplayMode.BILINGUAL) {
                st.bilingualAudioMode
            } else {
                com.wxn.reader.util.translation.BilingualAudioMode.TRANSLATED_ONLY
            }
            val rawParagraphs: List<String> = when (effectiveAudioMode) {
                com.wxn.reader.util.translation.BilingualAudioMode.ORIGINAL_ONLY -> cached.originalParagraphs
                com.wxn.reader.util.translation.BilingualAudioMode.TRANSLATED_ONLY -> cached.translatedParagraphs
                com.wxn.reader.util.translation.BilingualAudioMode.BOTH -> {
                    val maxLen = maxOf(cached.originalParagraphs.size, cached.translatedParagraphs.size)
                    buildList {
                        for (i in 0 until maxLen) {
                            cached.originalParagraphs.getOrNull(i)?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
                            cached.translatedParagraphs.getOrNull(i)?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
                        }
                    }
                }
            }
            if (rawParagraphs.isEmpty()) {
                _ttsPlayStatus.value = TtsPlaybackStatus.IDLE
                setTtsPanelStatus(TtsPlayerPanelStatus.PanelClose)
                _chapterTranslationState.update { it.copy(isPlayingTranslatedAudio = false) }
                return@launch
            }

            val lines = ArrayList<TextLine>(rawParagraphs.size)
            val readerTexts = ArrayList<ReaderText>(rawParagraphs.size)
            rawParagraphs.forEachIndexed { idx, p ->
                val trimmed = p.trim()
                readerTexts.add(ReaderText.Text(line = trimmed))
                if (trimmed.isNotEmpty()) {
                    lines.add(
                        TextLine(
                            text = trimmed,
                            paragraphIndex = idx,
                            charStartOffset = 0,
                            charEndOffset = trimmed.length,
                        )
                    )
                }
            }
            if (lines.isEmpty()) {
                _ttsPlayStatus.value = TtsPlaybackStatus.IDLE
                _chapterTranslationState.update { it.copy(isPlayingTranslatedAudio = false) }
                return@launch
            }
            val chTitle = chapterByIndexCache[chIdx]?.chapterName?.ifBlank { null }
                ?: "Chapter ${chIdx + 1}"
            val joined = lines.joinToString("\n") { it.text }
            val textPage = TextPage(
                index = 0,
                text = joined,
                title = chTitle,
                textLines = lines,
                pageSize = 1,
                chapterSize = allChapters.size.coerceAtLeast(1),
                chapterIndex = chIdx,
            )
            val textChapter = TextChapter(
                position = chIdx,
                title = chTitle,
                chapterId = chIdx.toLong(),
                pages = listOf(textPage),
                pageLines = listOf(lines.size),
                pageLengths = listOf(joined.length),
                chaptersSize = allChapters.size.coerceAtLeast(1),
                readerTexts = readerTexts,
            )

            val langCode = if (effectiveAudioMode == com.wxn.reader.util.translation.BilingualAudioMode.ORIGINAL_ONLY) {
                cached.sourceLang
            } else {
                cached.targetLang
            }
            val langOpt = com.wxn.reader.util.translation.BookTranslationManager.findLanguage(langCode)
            val rawBaseConfig = getTtsConfig()
            val baseConfig = if (prefsOverride != null) {
                val overrideEngineCode = prefsOverride.ttsEngineType.engineCode
                rawBaseConfig.copy(
                    engineType = overrideEngineCode,
                    geminiModel = prefsOverride.geminiModel,
                    geminiVoice = prefsOverride.geminiVoice,
                    geminiStylePrompt = prefsOverride.geminiStylePrompt,
                    edgeVoice = prefsOverride.edgeVoice,
                    dualVoiceHindiDialogue = if (overrideEngineCode == TTSEngineType.GEMINI.engineCode) {
                        prefsOverride.dualVoiceHindiDialogue
                    } else {
                        false
                    },
                    hindiDialogueVoice = prefsOverride.hindiDialogueVoice,
                )
            } else {
                rawBaseConfig.copy(
                    dualVoiceHindiDialogue = if (rawBaseConfig.engineType == TTSEngineType.GEMINI.engineCode) {
                        rawBaseConfig.dualVoiceHindiDialogue
                    } else {
                        false
                    },
                )
            }
            val resolvedConfig = if (effectiveAudioMode != com.wxn.reader.util.translation.BilingualAudioMode.ORIGINAL_ONLY) {
                val candidateEdgeVoice = (prefsOverride?.edgeVoice?.takeIf { it.isNotBlank() } ?: baseConfig.edgeVoice).trim()
                val preserveChosenEdgeVoice = candidateEdgeVoice.isNotBlank() && (
                    candidateEdgeVoice.startsWith(langOpt.code, ignoreCase = true) ||
                        TtsVoiceCatalog.isMultilingualEdgeVoice(candidateEdgeVoice)
                    )
                val resolvedEdgeVoice = if (preserveChosenEdgeVoice) {
                    candidateEdgeVoice
                } else {
                    langOpt.preferredEdgeVoice
                }
                baseConfig.copy(
                    language = langOpt.ttsLocaleTag,
                    edgeVoice = resolvedEdgeVoice,
                    dualVoiceHindiDialogue = if (baseConfig.engineType == TTSEngineType.GEMINI.engineCode) {
                        baseConfig.dualVoiceHindiDialogue
                    } else {
                        false
                    },
                    overrideVoiceKey = if (baseConfig.engineType == TTSEngineType.GEMINI.engineCode) {
                        "${GeminiTtsClient.sanitizeCoreVoiceName(baseConfig.geminiVoice)}_lang_${langOpt.code}"
                    } else {
                        resolvedEdgeVoice
                    },
                )
            } else {
                baseConfig
            }

            pageController.reattachActiveTtsSession()
            pageController.startTtsService()
            val currentBook = _book.value
            if (currentBook != null) {
                pageController.setTtsBookInfo(currentBook)
            }
            val ok = pageController.ttsServiceController.setSpeakConfigsAndPlay(
                context = context,
                chapter = textChapter,
                page = textPage,
                bookTitle = currentBook?.title.orEmpty(),
                chapterTitle = chTitle,
                bookCover = currentBook?.coverImage,
                bookUri = currentBook?.filePath.orEmpty(),
                chapterSize = allChapters.size.coerceAtLeast(1),
                ttsConfig = resolvedConfig,
                bookId = currentBook?.id ?: 0L,
                bookFileType = currentBook?.fileType ?: "epub",
            )
            if (ok && startParagraphIndex > 0) {
                val clampedPara = startParagraphIndex.coerceIn(0, lines.lastIndex)
                pageController.ttsServiceController.seekToParagraph(context, clampedPara)
            }
            if (!ok) {
                _ttsPlayStatus.value = TtsPlaybackStatus.PAUSED
                _chapterTranslationState.update { it.copy(isPlayingTranslatedAudio = false) }
                ToastUtil.show("Unable to start translated audio playback.")
            }
        }
    }

    fun stopTranslatedAudioListen() {
        translatedAudioJob?.cancel()
        translatedAudioJob = null
        com.wxn.reader.util.translation.TranslatedAudioPlayer.stop()
        pageController.stopTts()
        _chapterTranslationState.update { it.copy(isPlayingTranslatedAudio = false, statusMessage = null) }
        _ttsPlayStatus.value = TtsPlaybackStatus.IDLE
    }

    fun stopTts() {
        _ttsErrorBanner.value = null
        com.wxn.reader.util.translation.TranslatedAudioPlayer.stop()
        _chapterTranslationState.update { it.copy(isPlayingTranslatedAudio = false) }
        pageController.stopTts()
        setTtsPanelStatus(TtsPlayerPanelStatus.PanelClose)
        _showMenu.value = true
    }

    fun hideOutHrefDialog() {
        _outHref.value = ""
        _showOutHrefDialog.value = false
    }

    /***
     * 检查是否需要显示阅读引导页
     * 如果用户从未看过引导页，则显示
     */
    fun checkAndShowReaderGuide() {
        viewModelScope.launch {
            val prefs = appPrefsUtil.appPrefsFlow.firstOrNull()
            if (prefs != null && !prefs.isReaderGuideShown) {
                _showReaderGuide.value = true
            }

            val readerPrefs = readerPrefsUtil.rawReaderPrefsFlow.firstOrNull()
            if (readerPrefs != null) {
                _leftHandMode.value = readerPrefs.leftHandedMode
            }
        }
    }

    /***
     * 标记阅读引导页已显示
     * 点击引导页后调用此方法
     */
    fun markReaderGuideShown() {
        _showReaderGuide.value = false
        viewModelScope.launch {
            val prefs = appPrefsUtil.appPrefsFlow.firstOrNull()
            if (prefs != null) {
                appPrefsUtil.updateAppPreferences(prefs.copy(isReaderGuideShown = true))
            }
        }
    }

    fun markTimerLayerDismiss() {
        _showTimerExpired.value = false
    }

    fun showClickAreaMode(mode: Int) {
        _showClickAreaMode.value = mode
    }

    fun showClickAreaMode(mode: Int, isLeftHandMode: Boolean) {
        _showClickAreaMode.value = mode
        _leftHandMode.value = isLeftHandMode
    }

    fun setTtsSpeed(speed: Float) {
        val validSpeed = (kotlin.math.round(speed * 100) / 100f)
            .coerceIn(com.wxn.reader.util.tts.TtsNavigator.TTS_MIN_SPEED, com.wxn.reader.util.tts.TtsNavigator.TTS_MAX_SPEED)
        _ttsSpeed.value = validSpeed
        pageController.setTtsSpeed(validSpeed)
    }

    fun setTtsPitch(pitch: Float) {
        pageController.setTtsPitch(pitch)
    }

    fun setTtsLanguage(language: LanguageInfo) {
        pageController.setTtsLanguage(language)
    }

    fun setTtsSpeakerIndex(index: Int) {
        pageController.setSpeakerIndex(index)
    }

    fun setTtsPlayTime(duration: Float) {
        pageController.setTtsTimer(duration)
        _ttsPlayTimes.value = duration
    }

    fun skipToNextUtterance() {
        pageController.skipToNextUtterance()
    }

    fun skipToPreviousUtterance() {
        pageController.skipToPreviousUtterance()
    }

    private var seekDebounceJob: Job? = null

    fun seekTtsToProgress(progress: Float) {
        val sentences = pageController.ttsStateHolder.state.value.speakingSentences
        if (sentences.isEmpty()) return
        val clamped = progress.coerceIn(0f, 1f)
        seekDebounceJob?.cancel()
        seekDebounceJob = viewModelScope.launch {
            delay(500L)
            pageController.seekToProgress(clamped)
        }
    }

    fun onReaderParagraphTappedForTts(chapterIndex: Int, paragraphIndex: Int, charOffset: Int = -1): Boolean {
        return pageController.onTapParagraphForTts(chapterIndex, paragraphIndex, charOffset)
    }

    fun updateTtsFallbackPolicy(policy: TtsFallbackPolicy) {
        viewModelScope.launchIO {
            val prefs = _ttsPrefs.value ?: return@launchIO
            ttsPreferencesUtil.updatePreferences(prefs.copy(fallbackPolicy = policy))
            pageController.ttsStateHolder.updateEngineInitState(TtsEngineStatus.IDLE)
        }
    }

    fun updatePlayerButtonStyle(style: PlayerButtonStyle) {
        com.wxn.reader.data.source.local.UiLabPreferences.setPlayerStyle(
            if (style == PlayerButtonStyle.EXPRESSIVE_ASYMMETRIC) {
                com.wxn.reader.data.source.local.PlayerStylePref.ASYMMETRIC
            } else {
                com.wxn.reader.data.source.local.PlayerStylePref.CLASSIC
            }
        )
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

    fun updateLiveWordHighlightEnabled(enabled: Boolean) {
        viewModelScope.launchIO {
            ttsPreferencesUtil.updateLiveWordHighlightEnabled(enabled)
        }
    }

    fun observeOfflineChapterStatuses(): Flow<Map<Int, OfflineChapterDownloadState>> {
        val bookId = _book.value?.id ?: _currentBookId.value ?: return kotlinx.coroutines.flow.flowOf(emptyMap())
        return offlineTtsDownloadManager.observeBookStatus(bookId)
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observeScopedOfflineChapterStatuses(): Flow<Map<Int, ScopedChapterDownloadStatus>> {
        return combine(
            combine(_book, _currentBookId) { b, id -> b?.id ?: id },
            ttsPrefs.filterNotNull(),
        ) { bookId, prefs ->
            bookId to prefs
        }.flatMapLatest { (bookId, prefs) ->
            if (bookId == null || bookId <= 0L) {
                kotlinx.coroutines.flow.flowOf(emptyMap())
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
        return combine(_book, _currentBookId) { b, id -> b?.id ?: id }
            .flatMapLatest { bookId ->
                offlineTtsDownloadManager.observeDownloadedVoiceTags(bookId ?: -1L)
            }
    }

    fun switchToActiveVoiceFromSaved() {
        savedVoicePillJob?.cancel()
        pageController.ttsStateHolder.showSavedVoicePill(null, null)
        pageController.pauseTtsPlaying()
        ttsPlay(forceActiveVoice = true)
    }

    fun switchToEdgeFromGeminiLimit() {
        pageController.ttsStateHolder.setDailyGeminiLimitReached(false)
        pageController.ttsStateHolder.clearNotice()
        updateTTSEngineType(TTSEngineType.EDGE_TTS)
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observeSavedLanguageEngineBadges(): Flow<Map<Int, List<String>>> {
        return combine(_book, _currentBookId) { b, id -> b?.id ?: id }
            .flatMapLatest { bookId ->
                if (bookId == null || bookId <= 0L) {
                    kotlinx.coroutines.flow.flowOf(emptyMap())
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
        val normalizedLang = audioLang.trim().lowercase().ifBlank { "orig" }
        if (normalizedLang == "orig") {
            downloadOfflineChapter(chapterIndex, mode)
            return
        }
        val bookId = _book.value?.id ?: _currentBookId.value ?: return
        offlineTtsDownloadManager.downloadChapter(
            bookId = bookId,
            chapterIndex = chapterIndex,
            mode = mode,
            priority = TtsDownloadPriorityCoordinator.PRIORITY_1_NEXT_CHAPTER_UP,
            targetFolderName = "default",
            audioLang = normalizedLang,
        )
    }

    fun downloadOfflineChapter(chapterIndex: Int, mode: OfflineTtsMode) {
        val bookId = _book.value?.id ?: _currentBookId.value ?: return
        offlineTtsDownloadManager.downloadChapter(
            bookId = bookId,
            chapterIndex = chapterIndex,
            mode = mode,
            priority = TtsDownloadPriorityCoordinator.PRIORITY_1_NEXT_CHAPTER_UP,
        )
    }

    fun cancelOfflineChapterDownload(chapterIndex: Int) {
        val bookId = _book.value?.id ?: _currentBookId.value ?: return
        offlineTtsDownloadManager.cancelChapterDownload(bookId, chapterIndex)
    }

    fun downloadAllOfflineChapters(mode: OfflineTtsMode) {
        val bookId = _book.value?.id ?: _currentBookId.value ?: return
        val chapters = _showOutChapters.value.ifEmpty { cachedChaptersSnapshot }
        if (chapters.isEmpty()) return
        val prefs = _ttsPrefs.value
        val engine = when (mode) {
            OfflineTtsMode.HIGH_QUALITY_GEMINI -> TTSEngineType.GEMINI
            OfflineTtsMode.FAST_EDGE -> TTSEngineType.EDGE_TTS
            OfflineTtsMode.OFFLINE_NEURAL_AI -> TTSEngineType.OFFLINE_NEURAL_AI
        }
        val identity = prefs?.let { identityFor(it, engine) }

        val pendingIndices = chapters
            .map { it.chapterIndex }
            .distinct()
            .filter { chIdx ->
                val state = offlineTtsDownloadManager.getChapterStatus(bookId, chIdx, identity)
                state !is OfflineChapterDownloadState.Downloaded
            }

        if (pendingIndices.isEmpty()) {
            ToastUtil.show("All chapters are already downloaded")
            return
        }

        batchDownloadJob?.cancel()
        batchDownloadJob = Coroutines.scope().launchIO {
            val total = pendingIndices.size
            _batchDownloadState.value = BatchChapterDownloadState(
                isDownloading = true,
                completedCount = 0,
                totalCount = total,
            )
            try {
                // Strictly sequential (maxParallel = 1) using the existing chapter download coordinator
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
                    )
                    // Await completion of this chapter before starting the next (maxParallel = 1)
                    var sawActive = false
                    offlineTtsDownloadManager.observeBookStatus(bookId).first { statusMap ->
                        val st = statusMap[chIdx]
                        when (st) {
                            is OfflineChapterDownloadState.Queued,
                            is OfflineChapterDownloadState.Downloading -> {
                                sawActive = true
                                false
                            }
                            is OfflineChapterDownloadState.Downloaded,
                            is OfflineChapterDownloadState.Failed -> {
                                sawActive || st is OfflineChapterDownloadState.Downloaded
                            }
                            is OfflineChapterDownloadState.NotDownloaded -> sawActive
                            else -> false
                        }
                    }
                    _batchDownloadState.value = BatchChapterDownloadState(
                        isDownloading = true,
                        completedCount = idx + 1,
                        totalCount = total,
                    )
                }
            } finally {
                if (offlineTtsDownloadManager.isDownloadsPaused.value) {
                    val cur = _batchDownloadState.value
                    _batchDownloadState.value = cur.copy(isDownloading = false, isPaused = true)
                } else {
                    _batchDownloadState.value = BatchChapterDownloadState()
                }
            }
        }
    }

    fun pauseAllOfflineChapterDownloads() {
        val cur = _batchDownloadState.value
        offlineTtsDownloadManager.pauseAllDownloads()
        _batchDownloadState.value = cur.copy(isDownloading = false, isPaused = true)
        batchDownloadJob?.cancel()
        batchDownloadJob = null
    }

    fun resumeAllOfflineChapterDownloads() {
        _batchDownloadState.value = _batchDownloadState.value.copy(isDownloading = true, isPaused = false)
        offlineTtsDownloadManager.resumeAllDownloads()
    }

    fun cancelAllOfflineChapterDownloads() {
        val bookId = _book.value?.id ?: _currentBookId.value
        _batchDownloadState.value = BatchChapterDownloadState()
        batchDownloadJob?.cancel()
        batchDownloadJob = null
        if (bookId != null && bookId > 0L) {
            offlineTtsDownloadManager.cancelBookDownloads(bookId)
        }
        offlineTtsDownloadManager.cancelAllDownloads()
    }

    fun deleteOfflineChapter(chapterIndex: Int) {
        val bookId = _book.value?.id ?: _currentBookId.value ?: return
        val prefs = _ttsPrefs.value
        if (prefs != null) {
            val id = identityFor(prefs)
            offlineTtsDownloadManager.deleteChapter(
                bookId = bookId,
                chapterIndex = chapterIndex,
                engine = id.engine,
                voice = id.voice,
                model = id.model,
            )
        } else {
            offlineTtsDownloadManager.deleteChapter(bookId, chapterIndex)
        }
    }

    fun rebuildOfflineChapter(chapterIndex: Int) {
        val bookId = _book.value?.id ?: _currentBookId.value ?: return
        val engineType = _ttsPrefs.value?.ttsEngineType ?: TTSEngineType.EDGE_TTS
        offlineTtsDownloadManager.rebuildChapter(bookId, chapterIndex, engineType)
        android.widget.Toast.makeText(
            getApplication(),
            getApplication<Application>().getString(com.wxn.reader.R.string.tts_rebuild_chapter_started),
            android.widget.Toast.LENGTH_SHORT,
        ).show()
        viewModelScope.launchIO {
            var sawActive = false
            offlineTtsDownloadManager.observeBookStatus(bookId).collect { statusMap ->
                when (val state = statusMap[chapterIndex]) {
                    is OfflineChapterDownloadState.Queued,
                    is OfflineChapterDownloadState.Downloading -> {
                        sawActive = true
                    }
                    is OfflineChapterDownloadState.Downloaded -> {
                        if (sawActive) {
                            withContext(Dispatchers.Main) {
                                android.widget.Toast.makeText(
                                    getApplication(),
                                    getApplication<Application>().getString(com.wxn.reader.R.string.tts_rebuild_chapter_done),
                                    android.widget.Toast.LENGTH_SHORT,
                                ).show()
                            }
                            throw kotlinx.coroutines.CancellationException("Rebuild completed")
                        }
                    }
                    is OfflineChapterDownloadState.Failed -> {
                        withContext(Dispatchers.Main) {
                            android.widget.Toast.makeText(
                                getApplication(),
                                getApplication<Application>().getString(
                                    com.wxn.reader.R.string.tts_rebuild_chapter_failed,
                                    state.errorMessage,
                                ),
                                android.widget.Toast.LENGTH_LONG,
                            ).show()
                        }
                        throw kotlinx.coroutines.CancellationException("Rebuild failed")
                    }
                    else -> Unit
                }
            }
        }
    }

    fun exportOfflineChapterAudiobook(chapterIndex: Int, chapterTitle: String) {
        val bookId = _book.value?.id ?: _currentBookId.value ?: return
        val bookTitle = _book.value?.title.orEmpty()
        val bookAuthor = _book.value?.author.orEmpty()
        viewModelScope.launchIO {
            withContext(Dispatchers.Main) {
                android.widget.Toast.makeText(
                    getApplication(),
                    getApplication<Application>().getString(com.wxn.reader.R.string.tts_exporting_audiobook),
                    android.widget.Toast.LENGTH_SHORT,
                ).show()
            }
            val paragraphTexts = runCatching {
                val map = HashMap<Int, String>()
                val factory = pageController.pageFactory
                val cached = pageController.getCachedChapter(chapterIndex)
                if (cached != null) {
                    for (page in cached.pages) {
                        for (line in page.textLines) {
                            val pIdx = line.paragraphIndex
                            if (!map.containsKey(pIdx)) {
                                val rt = factory?.getReaderText(chapterIndex, pIdx)
                                val txt = when (rt) {
                                    is com.wxn.base.bean.ReaderText.Chapter -> rt.title
                                    is com.wxn.base.bean.ReaderText.Text -> rt.line
                                    else -> ""
                                }
                                if (txt.isNotBlank()) map[pIdx] = txt
                            }
                        }
                    }
                }
                map
            }.getOrDefault(emptyMap())
            val result = AudiobookExporter.exportChapter(
                context = getApplication(),
                offlineRepo = offlineTtsRepository,
                bookId = bookId,
                chapterIndex = chapterIndex,
                bookTitle = bookTitle,
                bookAuthor = bookAuthor,
                chapterTitle = chapterTitle,
                paragraphTexts = paragraphTexts,
            )
            withContext(Dispatchers.Main) {
                val app = getApplication<Application>()
                val msg = result.fold(
                    onSuccess = { exported ->
                        app.getString(com.wxn.reader.R.string.tts_export_audiobook_success, exported.audioFileName)
                    },
                    onFailure = { err ->
                        app.getString(com.wxn.reader.R.string.tts_export_audiobook_failed, err.message ?: "Unknown error")
                    },
                )
                android.widget.Toast.makeText(app, msg, android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    fun getOfflineChapterSizeBytes(chapterIndex: Int): Long {
        val bookId = _book.value?.id ?: _currentBookId.value ?: return 0L
        return offlineTtsDownloadManager.getChapterSizeBytes(bookId, chapterIndex)
    }

    fun getBookOfflineSizeBytes(): Long {
        val bookId = _book.value?.id ?: _currentBookId.value ?: return 0L
        return offlineTtsDownloadManager.getBookSizeBytes(bookId)
    }

    fun updateGeminiApiKey(apiKey: String) {
        val cleaned = apiKey.trim().replace(Regex("\\s+"), "")
        geminiTtsCredentialStore.saveApiKey(cleaned)
        if (cleaned.isNotEmpty()) {
            _ttsErrorBanner.value = null
        } else if (_ttsErrorBanner.value?.isApiKeyMissing == false) {
            _ttsErrorBanner.value = null
        }
        pageController.ttsStateHolder.updateEngineInitState(TtsEngineStatus.IDLE)
        if (cleaned.isNotEmpty()) {
            refreshGeminiVoices(force = true)
        }
    }

    fun refreshGeminiVoices(force: Boolean = false) {
        val key = geminiTtsCredentialStore.getApiKey()
        viewModelScope.launchIO {
            TtsVoiceCatalog.refreshAvailableGeminiVoices(key, force = force)
        }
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

    fun clearVoicePreviewError() {
        ttsVoicePreviewPlayer.clearError()
    }

    private fun restartPlaybackInNewVoiceIfPlaying(
        wasPlaying: Boolean,
        debounced: Boolean = false,
        prefsOverride: TtsPreferences? = null,
    ) {
        pageController.ttsStateHolder.updateEngineInitState(TtsEngineStatus.IDLE)
        if (!wasPlaying) return
        val trState = _chapterTranslationState.value
        val inTranslatedMode = trState.isPlayingTranslatedAudio ||
            trState.displayMode != com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL
        val performRestart: () -> Unit = {
            if (inTranslatedMode) {
                val resumeParaIdx = pageController.ttsStateHolder.state.value.currentParagraphIndex.coerceAtLeast(0)
                launchTranslatedAudioListen(
                    startParagraphIndex = resumeParaIdx,
                    prefsOverride = prefsOverride ?: _ttsPrefs.value,
                )
            } else {
                pageController.pauseTtsPlaying()
                ttsPlay(forceActiveVoice = true)
            }
        }
        if (!debounced) {
            voiceSwitchDebounceJob?.cancel()
            performRestart()
            return
        }
        voiceSwitchDebounceJob?.cancel()
        voiceSwitchDebounceJob = viewModelScope.launch {
            delay(1200L)
            performRestart()
        }
    }

    fun updateGeminiModel(model: String) {
        viewModelScope.launchIO {
            val prefs = _ttsPrefs.value ?: return@launchIO
            val wasPlaying = _ttsPlayStatus.value.isPlaying ||
                _ttsPlayStatus.value == TtsPlaybackStatus.PENDING_PLAYING ||
                voiceSwitchDebounceJob?.isActive == true
            val updated = prefs.copy(geminiModel = model)
            _ttsPrefs.value = updated
            ttsPreferencesUtil.updatePreferences(updated)
            persistPerBookVoiceMemory(updated)
            restartPlaybackInNewVoiceIfPlaying(wasPlaying, debounced = true, prefsOverride = updated)
        }
    }

    fun updateGeminiVoice(voice: String) {
        viewModelScope.launchIO {
            val prefs = _ttsPrefs.value ?: return@launchIO
            val wasPlaying = _ttsPlayStatus.value.isPlaying ||
                _ttsPlayStatus.value == TtsPlaybackStatus.PENDING_PLAYING ||
                voiceSwitchDebounceJob?.isActive == true
            val updated = prefs.copy(geminiVoice = voice)
            _ttsPrefs.value = updated
            ttsPreferencesUtil.updatePreferences(updated)
            persistPerBookVoiceMemory(updated)
            restartPlaybackInNewVoiceIfPlaying(wasPlaying, debounced = true, prefsOverride = updated)
        }
    }

    fun updateGeminiStylePrompt(prompt: String) {
        viewModelScope.launchIO {
            val prefs = _ttsPrefs.value ?: return@launchIO
            val wasPlaying = _ttsPlayStatus.value.isPlaying ||
                _ttsPlayStatus.value == TtsPlaybackStatus.PENDING_PLAYING ||
                voiceSwitchDebounceJob?.isActive == true
            val updated = prefs.copy(geminiStylePrompt = prompt)
            _ttsPrefs.value = updated
            ttsPreferencesUtil.updatePreferences(updated)
            restartPlaybackInNewVoiceIfPlaying(wasPlaying, debounced = true, prefsOverride = updated)
        }
    }

    fun updateEdgeVoice(voiceShortName: String) {
        viewModelScope.launchIO {
            val prefs = _ttsPrefs.value ?: return@launchIO
            val wasPlaying = _ttsPlayStatus.value.isPlaying ||
                _ttsPlayStatus.value == TtsPlaybackStatus.PENDING_PLAYING ||
                voiceSwitchDebounceJob?.isActive == true
            val updated = prefs.copy(edgeVoice = voiceShortName)
            _ttsPrefs.value = updated
            ttsPreferencesUtil.updatePreferences(updated)
            persistPerBookVoiceMemory(updated)
            restartPlaybackInNewVoiceIfPlaying(wasPlaying, debounced = true, prefsOverride = updated)
        }
    }

    fun toggleDualVoice() {
        viewModelScope.launchIO {
            val prefs = _ttsPrefs.value ?: return@launchIO
            val next = !prefs.dualVoiceHindiDialogue
            val updated = prefs.copy(dualVoiceHindiDialogue = next)
            val wasPlaying = _ttsPlayStatus.value.isPlaying || _ttsPlayStatus.value == TtsPlaybackStatus.PENDING_PLAYING
            _ttsPrefs.value = updated
            ttsPreferencesUtil.updatePreferences(updated)
            restartPlaybackInNewVoiceIfPlaying(wasPlaying, prefsOverride = updated)
        }
    }

    fun getSupportedLanguages(): List<LanguageInfo> {
        val ttsLocales = pageController.ttsStateHolder.state.value.supportedLanguages
        val languages = ttsLocales.map { locale ->
            val code = locale.language
            val lang = locale.displayLanguage
            val country = locale.displayCountry
            LanguageInfo(
                id = Random.nextLong() + System.currentTimeMillis(),
                lang = lang,
                country = country,
                code = code,
                locale = locale,
                displayName = locale.displayName
            )
        }
        return languages
    }

    fun updateReadingBgImage(context: Context, uri: Uri): String? {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri)
            val bitmap = BitmapFactory.decodeStream(inputStream)
            inputStream?.close()
            bitmap?.let { ImageUtils.saveReadingBgImage(bitmap, uri.toString(), context) }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun updateTTSEngineType(engineType: TTSEngineType) {
        viewModelScope.launch {
            val ttsPrefs = _ttsPrefs.value ?: return@launch
            _ttsErrorBanner.value = null
            // Keep selectedTTSModel and selectedSpeaker persisted so Offline Neural voices remain
            // remembered across engine switches.
            val updated = ttsPrefs.copy(
                ttsEngineType = engineType,
                isFirstAiTtsSelection = if (engineType == TTSEngineType.OFFLINE_NEURAL_AI) false else ttsPrefs.isFirstAiTtsSelection
            )
            _ttsPrefs.value = updated
            ttsPreferencesUtil.updatePreferences(updated)
            persistPerBookVoiceMemory(updated)
            pageController.ttsStateHolder.setDailyGeminiLimitReached(false)
            pageController.ttsStateHolder.updateActiveEngine(engineType)

            if (engineType == TTSEngineType.OFFLINE_NEURAL_AI) {
                loadLocalTtsModels()
                loadLocalTtsSpeakers()
            }

            val trState = _chapterTranslationState.value
            val wasPlaying = _ttsPlayStatus.value.isPlaying ||
                _ttsPlayStatus.value == TtsPlaybackStatus.PENDING_PLAYING ||
                trState.isPlayingTranslatedAudio ||
                voiceSwitchDebounceJob?.isActive == true
            if (wasPlaying) {
                pauseTtsPlaying()
            } else {
                _ttsPlayStatus.value = TtsPlaybackStatus.PAUSED
            }

            // Switch immediately so tapping Edge Neural (or any engine) in Translated or Original mode
            // stops the previous stream and restarts from the current paragraph with the chosen engine.
            restartPlaybackInNewVoiceIfPlaying(wasPlaying, debounced = false, prefsOverride = updated)
        }
    }

    /***
    //tts  面板控制, 0-关闭,
    // 1-打开显示主播放控制;
    // 2-显示TTS设置;
    // 3-显示语言选择界面;
    // 4-显示引擎切换选择界面;
    // 5-显示模型切换选择界面;
    // 6-显示语音切换选择界面
     */
    fun setTtsPanelStatus(status: TtsPlayerPanelStatus) {
        if (status == TtsPlayerPanelStatus.PanelShowPlayer) {
            closeAllReaderMenusForListen()
        }
        _ttsPanelStatus.value = status
    }

    fun loadLocalTtsModels() {
        Logger.i("MainReadViewModel:loadLocalTtsModels")
        viewModelScope.launchIO {
            ttsModelsRepository.getDownloadedModels().stateIn(viewModelScope).firstOrNull()
                ?.let { list ->
                    _localTTSModels.value = list
                }
        }
    }

    fun loadLocalTtsSpeakers() {
        viewModelScope.launchIO {
            ttsPrefs.value?.let { prefs ->
                if (prefs.ttsEngineType == TTSEngineType.OFFLINE_NEURAL_AI) {
                    val modelName = prefs.selectedTTSModel.orEmpty()
                    if (modelName.isEmpty()) {
                        return@launchIO
                    }
                    val model =
                        ttsModelsRepository.getLocalModelByName(modelName) ?: return@launchIO
                    _currentSpeakers.value = model.speakers
                }
            }
        }
    }

    fun selectTtsModel(model: TTSModelData, onCompleteed: () -> Unit = {}) {
        Logger.i("MainReadViewModel:selectTtsModel:${model.name}")
        viewModelScope.launchIO {
            val ttsPrefs = _ttsPrefs.value ?: return@launchIO
            val wasPlaying = _ttsPlayStatus.value.isPlaying ||
                _ttsPlayStatus.value == TtsPlaybackStatus.PENDING_PLAYING ||
                voiceSwitchDebounceJob?.isActive == true
            val updated = ttsPrefs.copy(
                selectedTTSModel = model.name,
                selectedSpeaker = 0
            )
            ttsPreferencesUtil.updatePreferences(updated)
            persistPerBookVoiceMemory(updated)
            _currentSpeakers.value = model.speakers
            restartPlaybackInNewVoiceIfPlaying(wasPlaying, debounced = true)

            withContext(Dispatchers.Main) {
                onCompleteed.invoke()
            }
        }
    }

    fun setAutoScrollWithNarration(enabled: Boolean) {
        viewModelScope.launchIO {
            val prefs = _ttsPrefs.value ?: return@launchIO
            ttsPreferencesUtil.updatePreferences(prefs.copy(autoScrollWithNarration = enabled))
        }
    }

    fun setHighlightSyncOffsetSec(offsetSec: Float) {
        val clamped = (kotlin.math.round(offsetSec * 10f) / 10f).coerceIn(-2.0f, 2.0f)
        viewModelScope.launchIO {
            val prefs = _ttsPrefs.value ?: return@launchIO
            ttsPreferencesUtil.updatePreferences(prefs.copy(highlightSyncOffsetSec = clamped))
        }
    }

    fun selectSpeaker(speakerId: Int) {
        viewModelScope.launchIO {
            val ttsPrefs = _ttsPrefs.value ?: return@launchIO
            val wasPlaying = _ttsPlayStatus.value.isPlaying ||
                _ttsPlayStatus.value == TtsPlaybackStatus.PENDING_PLAYING ||
                voiceSwitchDebounceJob?.isActive == true
            val updated = ttsPrefs.copy(
                selectedSpeaker = speakerId
            )
            ttsPreferencesUtil.updatePreferences(updated)
            persistPerBookVoiceMemory(updated)
            restartPlaybackInNewVoiceIfPlaying(wasPlaying, debounced = true)
        }
    }

    fun showReaderDrawer(flag: Boolean) {
        if (flag) {
            yieldTtsPlayerForReaderMenu()
            _showReaderSettings.value = false
            _showReaderUISettings.value = false
            _chapterTranslationState.update { it.copy(isSheetVisible = false) }
        }
        _isDrawerOpen.value = flag
    }

    fun setReadUiEditType(type: ReadUiEditType) {
        _editingColorType.value = type
    }

    fun updateBrightness(value: Float) {
        val newValue = value.coerceIn(0.0f, 1.0f)
        _brightness.value = newValue
        BookApplication.app.topActivity?.let { act ->
            BrightnessHelper.setWindowBrightness(act, newValue)
        }
    }

    fun commitBrightness() {
        isBrightnessCommitting = true
        val currentBrightness = _brightness.value
        viewModelScope.launch {
            readerPrefsUtil.updateBrightness(currentBrightness, true)
        }
    }

    fun updateBrightnessFromSystem(value: Float) {
        _brightness.value = value.coerceIn(0.0f, 1.0f)
    }

    // ==================== In-App Markdown / TXT Quick Edit (Pass 3.3) ====================

    fun openQuickEdit() {
        val currentBook = _book.value ?: return
        val fileType = FileType.stringToFileType(currentBook.fileType)
        val ext = when (fileType) {
            FileType.MD -> "md"
            FileType.TXT -> "txt"
            else -> currentBook.filePath.substringAfterLast('.', "").substringBefore('?').lowercase()
        }
        if (ext != "md" && ext != "txt") return

        hideMenu()
        stopAutoReadInternal()
        if (_ttsPlayStatus.value.isPlaying) {
            pauseTtsPlaying()
        }

        val currentProgression = _readProgression.value.coerceIn(0.0, 1.0)
        val currentPageSnippet = pageController.currentPage()?.text
            ?.lineSequence()
            ?.map { it.trim() }
            ?.firstOrNull { it.length >= 8 }
            ?.take(36)

        _quickEditState.value = QuickEditUiState(
            isVisible = true,
            isLoading = true,
            bookTitle = currentBook.title,
            fileExtension = ext,
        )

        viewModelScope.launchIO {
            try {
                val uri = resolveBookUri(currentBook.filePath)
                val bytes = readBytesFromUri(uri)
                val resolvedCharsetName = resolveQuickEditCharset(currentBook.id, ext, bytes)
                val charset = runCatching { java.nio.charset.Charset.forName(resolvedCharsetName) }
                    .getOrDefault(Charsets.UTF_8)
                val rawText = String(bytes, charset)
                val initialOffset = findQuickEditInitialOffset(
                    rawText = rawText,
                    progression = currentProgression,
                    snippet = currentPageSnippet,
                )
                _quickEditState.value = QuickEditUiState(
                    isVisible = true,
                    isLoading = false,
                    isSaving = false,
                    bookTitle = currentBook.title,
                    fileExtension = ext,
                    initialText = rawText,
                    initialCursorOffset = initialOffset,
                    charsetName = charset.name(),
                )
            } catch (e: Exception) {
                Logger.e("MainReadViewModel::openQuickEdit failed: ${e.message}", e)
                _quickEditState.value = QuickEditUiState()
                withContext(Dispatchers.Main) {
                    ToastUtil.show(R.string.quick_edit_load_failed)
                }
            }
        }
    }

    fun closeQuickEdit() {
        if (_quickEditState.value.isSaving) return
        _quickEditState.value = QuickEditUiState()
    }

    fun openCurrentBookInExternalEditor(activityContext: Context) {
        val currentBook = _book.value ?: return
        val fileType = FileType.stringToFileType(currentBook.fileType)
        val ext = when (fileType) {
            FileType.MD -> "md"
            FileType.TXT -> "txt"
            else -> currentBook.filePath.substringAfterLast('.', "").substringBefore('?').lowercase()
        }
        val mimeType = when (ext) {
            "md", "markdown" -> "text/markdown"
            else -> "text/plain"
        }

        try {
            val rawUri = resolveBookUri(currentBook.filePath)
            val shareUri: Uri = if (rawUri.scheme == "file") {
                val sourceFile = java.io.File(rawUri.path ?: "")
                if (!sourceFile.exists()) {
                    ToastUtil.show(R.string.book_file_not_found)
                    return
                }
                val authority = "${activityContext.packageName}.fileprovider"
                try {
                    androidx.core.content.FileProvider.getUriForFile(activityContext, authority, sourceFile)
                } catch (_: IllegalArgumentException) {
                    // share_file_paths.xml only exposes cacheDir/shared_cards/ in this build.
                    val shareDir = java.io.File(activityContext.cacheDir, "shared_cards").apply { mkdirs() }
                    val safeName = sourceFile.name.ifBlank { "note.$ext" }
                    val copyFile = java.io.File(shareDir, safeName)
                    sourceFile.copyTo(copyFile, overwrite = true)
                    ToastUtil.show("Opening a copy — save inside HandyReader to update your library")
                    androidx.core.content.FileProvider.getUriForFile(activityContext, authority, copyFile)
                }
            } else {
                rawUri
            }

            val editIntent = android.content.Intent(android.content.Intent.ACTION_EDIT).apply {
                setDataAndType(shareUri, mimeType)
                addFlags(
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
                if (activityContext !is android.app.Activity) {
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            val chooser = android.content.Intent.createChooser(editIntent, "Open in external editor").apply {
                if (activityContext !is android.app.Activity) {
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            activityContext.startActivity(chooser)
        } catch (_: android.content.ActivityNotFoundException) {
            ToastUtil.show("No external editor app installed")
        } catch (e: Exception) {
            Logger.e("MainReadViewModel::openCurrentBookInExternalEditor failed: ${e.message}", e)
            ToastUtil.show("Could not open in external editor")
        }
    }

    fun saveQuickEditAndReload(updatedText: String) {
        val state = _quickEditState.value
        if (!state.isVisible || state.isSaving) return
        val currentBook = _book.value ?: return

        _quickEditState.value = state.copy(isSaving = true)

        viewModelScope.launchIO {
            try {
                val uri = resolveBookUri(currentBook.filePath)
                val preferredCharset = runCatching { java.nio.charset.Charset.forName(state.charsetName) }
                    .getOrDefault(Charsets.UTF_8)
                val oldContent = runCatching {
                    String(readBytesFromUri(uri), preferredCharset)
                }.getOrElse { state.initialText }

                val canEncodePreferred = runCatching {
                    preferredCharset.newEncoder().canEncode(updatedText)
                }.getOrDefault(false)
                val targetCharset = if (canEncodePreferred) preferredCharset else Charsets.UTF_8
                val encodedBytes = updatedText.toByteArray(targetCharset)

                writeBytesToUri(uri, encodedBytes)
                runCatching {
                    val privateRoot = context.filesDir.absolutePath
                    if (currentBook.filePath.contains(privateRoot)) {
                        val rawPath = uri.path.orEmpty()
                        val mirrorName = java.io.File(rawPath).name.ifBlank {
                            val base = currentBook.title
                                .replace(Regex("[^a-zA-Z0-9._ -]"), "_")
                                .trim()
                                .replace(Regex("\\s+"), "_")
                                .take(64)
                                .ifEmpty { "untitled_note" }
                            "$base.${state.fileExtension}"
                        }
                        com.wxn.reader.util.PublicDocumentsMirror.mirrorBytes(
                            context = context,
                            fileName = mirrorName,
                            bytes = encodedBytes,
                            extension = state.fileExtension,
                        )
                    }
                }

                // Preserve current reading progress & DB book identity across in-place reload.
                val savedScrollIndex = pageController.durChapterIndex.coerceAtLeast(0)
                val savedScrollOffset = pageController.durPageIndex.coerceAtLeast(0)
                val savedProgress = (_readProgression.value * 100.0).toFloat().coerceIn(0f, 100f)

                if (state.fileExtension == "txt" && targetCharset.name() != state.charsetName) {
                    runCatching { txtBookMetaStore.updateCharset(currentBook.id, targetCharset.name()) }
                }

                // Clear old parser & cached file entries so reload reads fresh content even if byte length matches.
                runCatching { BookHelper.closeBook(context, currentBook, textParser) }
                BookCacheManager.getInstance()?.invalidateByUri(currentBook.filePath)
                BookMemoryCache.invalidate(currentBook.id)
                BookOpenMemoryCache.invalidate(currentBook.id)

                val reparsed = runCatching {
                    BookHelper.getChapters(context, currentBook.id, currentBook.filePath, textParser)
                }.getOrNull().orEmpty()

                val resolvedChapters = guardParagraphAudioCacheAndRefreshMarkdownToc(
                    currentBook = currentBook,
                    fileExtension = state.fileExtension,
                    oldContent = oldContent,
                    newContent = updatedText,
                    reparsed = reparsed,
                )

                if (resolvedChapters.isNotEmpty()) {
                    runCatching { replaceChaptersByBookIdUseCase(currentBook.id, resolvedChapters) }
                    if (currentBook.filePath.isNotBlank()) {
                        BookMemoryCache.putChapters(currentBook.id, currentBook.filePath, resolvedChapters)
                    }
                    if (state.fileExtension == "txt") {
                        textParser.lastScanCharsetName(currentBook.id)?.let { detectedCharset ->
                            runCatching { txtBookMetaStore.updateCharset(currentBook.id, detectedCharset) }
                        }
                    }
                    withContext(Dispatchers.Main) {
                        replaceAllChapters(resolvedChapters)
                        _showOutChapters.value = cachedChaptersSnapshot
                    }
                }

                val maxChapterIdx = (resolvedChapters.size.takeIf { it > 0 } ?: allChapters.size)
                    .minus(1)
                    .coerceAtLeast(0)
                val restoredChapterIndex = savedScrollIndex.coerceIn(0, maxChapterIdx)
                val restoredPageIndex = if (restoredChapterIndex == savedScrollIndex) savedScrollOffset else 0

                val freshBook = getBookByIdUseCase(currentBook.id) ?: currentBook
                val updatedBook = freshBook.copy(
                    scrollIndex = restoredChapterIndex,
                    scrollOffset = restoredPageIndex,
                    progress = savedProgress,
                )
                pageController.updateProgressFieldsUseCase(
                    bookId = updatedBook.id,
                    lastOpened = System.currentTimeMillis(),
                    scrollIndex = restoredChapterIndex,
                    scrollOffset = restoredPageIndex,
                    progress = savedProgress,
                )

                pageProvider.clear()
                if (_readerPreferences.value.scroll == 6) {
                    pageProvider.setPendingJump(restoredChapterIndex, restoredPageIndex)
                }

                withContext(Dispatchers.Main) {
                    _book.value = updatedBook
                }

                pageControllerOwnerToken = pageController.resetBook(updatedBook) { success ->
                    if (success) {
                        _uiState.value = BookReaderUiState.LOAD_SUCCESS
                        _readProgression.value = (savedProgress / 100.0).coerceIn(0.0, 1.0)
                        _enableTts.value = !pageController.currentPage()?.text.isNullOrEmpty()
                        if (isMarkdownOrTextBook(updatedBook)) {
                            _showProgressBar.value = true
                        } else {
                            loadChapterWords()
                        }
                    } else {
                        Logger.e("MainReadViewModel::saveQuickEditAndReload: reload failed")
                    }
                }

                withContext(Dispatchers.Main) {
                    _quickEditState.value = QuickEditUiState()
                    ToastUtil.show(R.string.quick_edit_saved)
                }
            } catch (se: SecurityException) {
                Logger.e("MainReadViewModel::saveQuickEditAndReload permission denied: ${se.message}", se)
                withContext(Dispatchers.Main) {
                    _quickEditState.value = _quickEditState.value.copy(isSaving = false)
                    ToastUtil.show(R.string.quick_edit_save_permission_denied)
                }
            } catch (e: Exception) {
                Logger.e("MainReadViewModel::saveQuickEditAndReload failed: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    _quickEditState.value = _quickEditState.value.copy(isSaving = false)
                    ToastUtil.show(R.string.quick_edit_save_failed)
                }
            }
        }
    }

    /**
     * Appends another `.md` / `.txt` chapter or new `# Chapter` section cleanly to the end of
     * the currently open Markdown/TXT file via [MarkdownStudioConverter.appendChapterMarkdown],
     * keeps untouched TTS audio chunks valid via [ParagraphHashCacheGuard], and immediately
     * re-indexes the Chapters drawer and Download list without losing reading position.
     */
    fun appendOrMergeMarkdownChapter(
        appendedContent: String,
        chapterTitle: String? = null,
        onComplete: ((Boolean) -> Unit)? = null,
    ) {
        val currentBook = _book.value ?: run {
            onComplete?.invoke(false)
            return
        }
        val fileType = FileType.stringToFileType(currentBook.fileType)
        val ext = when (fileType) {
            FileType.MD -> "md"
            FileType.TXT -> "txt"
            else -> currentBook.filePath.substringAfterLast('.', "").substringBefore('?').lowercase()
        }
        if ((ext != "md" && ext != "txt") || (appendedContent.isBlank() && chapterTitle.isNullOrBlank())) {
            onComplete?.invoke(false)
            return
        }

        viewModelScope.launchIO {
            try {
                val uri = resolveBookUri(currentBook.filePath)
                val existingBytes = readBytesFromUri(uri)
                val resolvedCharsetName = resolveQuickEditCharset(currentBook.id, ext, existingBytes)
                val preferredCharset = runCatching { java.nio.charset.Charset.forName(resolvedCharsetName) }
                    .getOrDefault(Charsets.UTF_8)
                val existingText = String(existingBytes, preferredCharset)

                val trimmedBody = appendedContent.trim()
                val chapterBlock = if (!chapterTitle.isNullOrBlank() && !trimmedBody.startsWith("#")) {
                    "# ${chapterTitle.trim()}\n\n$trimmedBody".trimEnd()
                } else {
                    trimmedBody
                }
                val mergedText = MarkdownStudioConverter.appendChapterMarkdown(existingText, chapterBlock)

                val canEncodePreferred = runCatching {
                    preferredCharset.newEncoder().canEncode(mergedText)
                }.getOrDefault(false)
                val targetCharset = if (canEncodePreferred) preferredCharset else Charsets.UTF_8
                writeBytesToUri(uri, mergedText.toByteArray(targetCharset))

                val savedScrollIndex = pageController.durChapterIndex.coerceAtLeast(0)
                val savedScrollOffset = pageController.durPageIndex.coerceAtLeast(0)
                val savedProgress = (_readProgression.value * 100.0).toFloat().coerceIn(0f, 100f)

                if (ext == "txt" && targetCharset.name() != resolvedCharsetName) {
                    runCatching { txtBookMetaStore.updateCharset(currentBook.id, targetCharset.name()) }
                }

                runCatching { BookHelper.closeBook(context, currentBook, textParser) }
                BookCacheManager.getInstance()?.invalidateByUri(currentBook.filePath)
                BookMemoryCache.invalidate(currentBook.id)
                BookOpenMemoryCache.invalidate(currentBook.id)

                val reparsed = runCatching {
                    BookHelper.getChapters(context, currentBook.id, currentBook.filePath, textParser)
                }.getOrNull().orEmpty()

                val resolvedChapters = guardParagraphAudioCacheAndRefreshMarkdownToc(
                    currentBook = currentBook,
                    fileExtension = ext,
                    oldContent = existingText,
                    newContent = mergedText,
                    reparsed = reparsed,
                )

                if (resolvedChapters.isNotEmpty()) {
                    runCatching { replaceChaptersByBookIdUseCase(currentBook.id, resolvedChapters) }
                    if (currentBook.filePath.isNotBlank()) {
                        BookMemoryCache.putChapters(currentBook.id, currentBook.filePath, resolvedChapters)
                    }
                    withContext(Dispatchers.Main) {
                        replaceAllChapters(resolvedChapters)
                        _showOutChapters.value = cachedChaptersSnapshot
                    }
                }
                offlineTtsRepository.notifyPoolChanged()

                val maxChapterIdx = (resolvedChapters.size.takeIf { it > 0 } ?: allChapters.size)
                    .minus(1)
                    .coerceAtLeast(0)
                val restoredChapterIndex = savedScrollIndex.coerceIn(0, maxChapterIdx)
                val restoredPageIndex = if (restoredChapterIndex == savedScrollIndex) savedScrollOffset else 0

                val freshBook = getBookByIdUseCase(currentBook.id) ?: currentBook
                val updatedBook = freshBook.copy(
                    scrollIndex = restoredChapterIndex,
                    scrollOffset = restoredPageIndex,
                    progress = savedProgress,
                )
                pageController.updateProgressFieldsUseCase(
                    bookId = updatedBook.id,
                    lastOpened = System.currentTimeMillis(),
                    scrollIndex = restoredChapterIndex,
                    scrollOffset = restoredPageIndex,
                    progress = savedProgress,
                )

                pageProvider.clear()
                if (_readerPreferences.value.scroll == 6) {
                    pageProvider.setPendingJump(restoredChapterIndex, restoredPageIndex)
                }

                withContext(Dispatchers.Main) {
                    _book.value = updatedBook
                }

                pageControllerOwnerToken = pageController.resetBook(updatedBook) { success ->
                    if (success) {
                        _uiState.value = BookReaderUiState.LOAD_SUCCESS
                        _readProgression.value = (savedProgress / 100.0).coerceIn(0.0, 1.0)
                        _enableTts.value = !pageController.currentPage()?.text.isNullOrEmpty()
                        if (isMarkdownOrTextBook(updatedBook)) {
                            _showProgressBar.value = true
                        } else {
                            loadChapterWords()
                        }
                    } else {
                        Logger.e("MainReadViewModel::appendOrMergeMarkdownChapter: reload failed")
                    }
                }

                withContext(Dispatchers.Main) {
                    ToastUtil.show(R.string.quick_edit_saved)
                    onComplete?.invoke(true)
                }
            } catch (se: SecurityException) {
                Logger.e("MainReadViewModel::appendOrMergeMarkdownChapter permission denied: ${se.message}", se)
                withContext(Dispatchers.Main) {
                    ToastUtil.show(R.string.quick_edit_save_permission_denied)
                    onComplete?.invoke(false)
                }
            } catch (e: Exception) {
                Logger.e("MainReadViewModel::appendOrMergeMarkdownChapter failed: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    ToastUtil.show(R.string.quick_edit_save_failed)
                    onComplete?.invoke(false)
                }
            }
        }
    }

    private fun guardParagraphAudioCacheAndRefreshMarkdownToc(
        currentBook: Book,
        fileExtension: String,
        oldContent: String,
        newContent: String,
        reparsed: List<BookChapter>,
    ): List<BookChapter> {
        val chunkCache = TtsChunkCache(context)
        var totalInvalidated = 0

        if (fileExtension == "md") {
            val oldSections = splitMarkdownSectionsForCache(oldContent)
            val newSections = splitMarkdownSectionsForCache(newContent)
            val sectionCount = maxOf(oldSections.size, newSections.size)
            for (chIdx in 0 until sectionCount) {
                val oldSec = oldSections.getOrNull(chIdx).orEmpty()
                val newSec = newSections.getOrNull(chIdx).orEmpty()
                val diff = ParagraphHashCacheGuard.diffParagraphs(
                    oldParagraphs = ParagraphHashCacheGuard.splitMarkdownParagraphs(oldSec),
                    newParagraphs = ParagraphHashCacheGuard.splitMarkdownParagraphs(newSec),
                )
                ParagraphHashCacheGuard.persistChapterHashes(
                    cacheDir = context.cacheDir,
                    bookId = currentBook.id,
                    chapterIndex = chIdx,
                    hashes = diff.newHashes,
                )
                if (oldSec.isNotEmpty() && oldSec != newSec) {
                    val dirtyHashes = ParagraphHashCacheGuard.findDirtyParagraphHashes(oldSec, newSec)
                    val dirtyOldIndices = ParagraphHashCacheGuard.findDirtyOldParagraphIndices(oldSec, newSec)
                    if (dirtyHashes.isNotEmpty() || dirtyOldIndices.isNotEmpty()) {
                        totalInvalidated += chunkCache.invalidateModifiedParagraphs(
                            bookId = currentBook.id,
                            chapterIndex = chIdx,
                            dirtyParagraphHashes = dirtyHashes,
                            dirtyParagraphIndices = dirtyOldIndices,
                        )
                    }
                }
            }
        } else {
            val diff = ParagraphHashCacheGuard.diffParagraphs(
                oldParagraphs = ParagraphHashCacheGuard.splitMarkdownParagraphs(oldContent),
                newParagraphs = ParagraphHashCacheGuard.splitMarkdownParagraphs(newContent),
            )
            ParagraphHashCacheGuard.persistChapterHashes(
                cacheDir = context.cacheDir,
                bookId = currentBook.id,
                chapterIndex = 0,
                hashes = diff.newHashes,
            )
            if (oldContent.isNotEmpty() && oldContent != newContent) {
                val dirtyHashes = ParagraphHashCacheGuard.findDirtyParagraphHashes(oldContent, newContent)
                val dirtyOldIndices = if (reparsed.size <= 1) {
                    ParagraphHashCacheGuard.findDirtyOldParagraphIndices(oldContent, newContent)
                } else {
                    emptySet()
                }
                if (dirtyHashes.isNotEmpty() || dirtyOldIndices.isNotEmpty()) {
                    val targetChapterIndices = if (reparsed.isEmpty()) listOf(0) else reparsed.map { it.chapterIndex }
                    for (chIdx in targetChapterIndices) {
                        totalInvalidated += chunkCache.invalidateModifiedParagraphs(
                            bookId = currentBook.id,
                            chapterIndex = chIdx,
                            dirtyParagraphHashes = dirtyHashes,
                            dirtyParagraphIndices = dirtyOldIndices,
                        )
                    }
                }
            }
        }

        if (totalInvalidated > 0) {
            Logger.d("MainReadViewModel: ParagraphHashCacheGuard invalidated $totalInvalidated modified chunk(s) for book=${currentBook.id}")
            offlineTtsRepository.notifyPoolChanged()
        }

        if (fileExtension != "md") return reparsed

        val headings = runCatching { MarkdownStudioConverter.extractHeadings(newContent) }
            .getOrDefault(emptyList())
        if (reparsed.isNotEmpty()) {
            val tocHeadings = headings.filter { it.level in 1..3 }
            if (tocHeadings.size == reparsed.size) {
                return reparsed.mapIndexed { idx, chapter ->
                    val headingTitle = tocHeadings[idx].title.trim()
                    if (headingTitle.isNotEmpty() && chapter.chapterName != headingTitle) {
                        chapter.copy(chapterName = headingTitle)
                    } else {
                        chapter
                    }
                }
            }
            return reparsed
        }

        val fallbackHeadings = headings.filter { it.level in 1..3 }.ifEmpty { headings }
        if (fallbackHeadings.isEmpty()) return reparsed
        return fallbackHeadings.mapIndexed { index, heading ->
            BookChapter(
                id = 0,
                chapterId = "md_$index",
                bookId = currentBook.id,
                chapterIndex = index,
                chapterName = heading.title,
                chaptersSize = fallbackHeadings.size,
            )
        }
    }

    /**
     * Splits Markdown content into chapter sections aligned with `HtmlTextParser.splitMarkdownChapters`
     * (`#`..`###` outside fenced code blocks) so paragraph-hash cache invalidation stays scoped to
     * each chapter index.
     */
    private fun splitMarkdownSectionsForCache(content: String): List<String> {
        if (content.isBlank()) return emptyList()
        val headingRegex = Regex("""^\s{0,3}#{1,3}\s+(.+?)\s*#*$""")
        val fenceRegex = Regex("""^\s{0,3}(`{3,}|~{3,})(.*)$""")
        val sections = mutableListOf<String>()
        val currentLines = mutableListOf<String>()
        var hasHeading = false
        var fenceChar: Char? = null
        var fenceLength = 0

        for (line in content.replace("\r\n", "\n").replace('\r', '\n').split('\n')) {
            val fenceMatch = fenceRegex.matchEntire(line)
            if (fenceChar == null) {
                if (fenceMatch != null) {
                    val marker = fenceMatch.groupValues[1]
                    val info = fenceMatch.groupValues[2]
                    if (marker[0] != '`' || !info.contains('`')) {
                        fenceChar = marker[0]
                        fenceLength = marker.length
                    }
                }
            } else {
                if (fenceMatch != null) {
                    val marker = fenceMatch.groupValues[1]
                    val trailing = fenceMatch.groupValues[2]
                    if (marker[0] == fenceChar && marker.length >= fenceLength && trailing.isBlank()) {
                        fenceChar = null
                        fenceLength = 0
                    }
                }
                currentLines.add(line)
                continue
            }

            if (headingRegex.matches(line)) {
                if (hasHeading || currentLines.any { it.isNotBlank() }) {
                    sections.add(currentLines.joinToString("\n"))
                }
                currentLines.clear()
                hasHeading = true
            }
            currentLines.add(line)
        }

        if (hasHeading || currentLines.any { it.isNotBlank() } || sections.isEmpty()) {
            sections.add(currentLines.joinToString("\n"))
        }
        return sections
    }

    private fun resolveBookUri(filePath: String): Uri {
        val parsed = Uri.parse(filePath)
        return if (parsed.scheme.isNullOrEmpty() && filePath.startsWith("/")) {
            Uri.fromFile(java.io.File(filePath))
        } else {
            parsed
        }
    }

    private fun readBytesFromUri(uri: Uri): ByteArray {
        return if (uri.scheme == "file") {
            val path = uri.path ?: throw java.io.IOException("Missing file path")
            java.io.File(path).readBytes()
        } else {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw java.io.IOException("Unable to open InputStream for $uri")
        }
    }

    private suspend fun resolveQuickEditCharset(bookId: Long, ext: String, bytes: ByteArray): String {
        if (ext == "txt") {
            val stored = runCatching { txtBookMetaStore.getCharset(bookId) }.getOrNull()
            if (!stored.isNullOrEmpty()) return stored
        }
        val sample = if (bytes.size > 65536) bytes.copyOf(65536) else bytes
        return runCatching { txtCharsetDetector.detect(sample).charsetName }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: "UTF-8"
    }

    private fun findQuickEditInitialOffset(
        rawText: String,
        progression: Double,
        snippet: String?,
    ): Int {
        if (rawText.isEmpty()) return 0
        val estimated = (rawText.length * progression).toInt().coerceIn(0, rawText.length)
        var target = estimated

        if (!snippet.isNullOrBlank()) {
            val windowStart = (estimated - 8000).coerceAtLeast(0)
            val windowEnd = (estimated + 8000).coerceAtMost(rawText.length)
            val windowMatch = rawText.indexOf(snippet, startIndex = windowStart)
            if (windowMatch in windowStart..windowEnd) {
                target = windowMatch
            } else {
                val globalMatch = rawText.indexOf(snippet)
                if (globalMatch >= 0) {
                    target = globalMatch
                }
            }
        }

        if (target > 0) {
            val lineStart = rawText.lastIndexOf('\n', startIndex = (target - 1).coerceAtLeast(0)) + 1
            if (target - lineStart in 0..120) {
                target = lineStart
            }
        }
        return target.coerceIn(0, rawText.length)
    }

    private fun writeBytesToUri(uri: Uri, bytes: ByteArray) {
        if (uri.scheme == "file") {
            val path = uri.path ?: throw java.io.IOException("Missing file path")
            val file = java.io.File(path)
            if (file.exists() && !file.canWrite()) {
                throw SecurityException("File is not writable: $path")
            }
            java.io.FileOutputStream(file, false).use { out ->
                out.write(bytes)
                out.flush()
                runCatching { out.fd.sync() }
            }
            return
        }

        // SAF / content:// URI: try "wt" (write+truncate) first; only fall back on provider mode mismatch,
        // never swallowing SecurityException.
        try {
            val pfd = context.contentResolver.openFileDescriptor(uri, "wt")
            if (pfd != null) {
                pfd.use { descriptor ->
                    java.io.FileOutputStream(descriptor.fileDescriptor).use { out ->
                        out.write(bytes)
                        out.flush()
                        runCatching { out.fd.sync() }
                    }
                }
                return
            }
        } catch (se: SecurityException) {
            throw se
        } catch (e: IllegalArgumentException) {
            Logger.w("writeBytesToUri: 'wt' openFileDescriptor unsupported, trying fallback: ${e.message}")
        } catch (e: UnsupportedOperationException) {
            Logger.w("writeBytesToUri: 'wt' openFileDescriptor unsupported, trying fallback: ${e.message}")
        }

        try {
            val pfdRw = context.contentResolver.openFileDescriptor(uri, "rw")
            if (pfdRw != null) {
                pfdRw.use { descriptor ->
                    java.io.FileOutputStream(descriptor.fileDescriptor).use { out ->
                        out.channel.truncate(0L)
                        out.write(bytes)
                        out.flush()
                        runCatching { out.fd.sync() }
                    }
                }
                return
            }
        } catch (se: SecurityException) {
            throw se
        } catch (e: IllegalArgumentException) {
            Logger.w("writeBytesToUri: 'rw' openFileDescriptor unsupported, trying openOutputStream: ${e.message}")
        } catch (e: UnsupportedOperationException) {
            Logger.w("writeBytesToUri: 'rw' openFileDescriptor unsupported, trying openOutputStream: ${e.message}")
        }

        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
            out.write(bytes)
            out.flush()
            return
        } ?: context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(bytes)
            out.flush()
            return
        } ?: throw java.io.IOException("Unable to open OutputStream for $uri")
    }

}