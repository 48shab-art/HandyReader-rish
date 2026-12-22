package com.wxn.reader.presentation.bookReader.components

import android.content.Context
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Switch
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wxn.base.bean.PlayerButtonStyle
import com.wxn.base.bean.TTSEngineType
import com.wxn.base.bean.TtsFallbackPolicy
import com.wxn.base.bean.TtsHighlightStyle
import com.wxn.base.bean.TtsPlaybackStatus
import com.wxn.bookread.data.model.preference.TtsPreferences
import com.wxn.bookread.ext.fmtToTime
import com.wxn.reader.R
import com.wxn.reader.domain.model.TTSModelData
import com.wxn.reader.navigation.LocalNavController
import com.wxn.reader.navigation.Screens
import com.wxn.reader.presentation.bookReader.util.TtsPlayerPanelStatus
import com.wxn.reader.presentation.mainReader.MainReadViewModel
import com.wxn.reader.presentation.sharedComponents.FloatingMenuCard
import com.wxn.reader.presentation.sharedComponents.LocalFloatingMenuExpanded
import com.wxn.reader.ui.theme.ExpressiveLoadingIndicator
import com.wxn.reader.ui.theme.M3Motion
import com.wxn.reader.ui.theme.Slider
import com.wxn.reader.util.LanguageInfo
import com.wxn.reader.util.format
import com.wxn.reader.util.tts.GeminiModelCapacity
import com.wxn.reader.util.tts.GeminiTtsClient
import com.wxn.reader.util.tts.TtsChunkCache
import com.wxn.reader.util.tts.TtsNavigator
import com.wxn.reader.util.tts.TtsVoiceCatalog
import com.wxn.reader.util.tts.TtsVoicePreviewPlayer
import com.wxn.reader.util.tts.offline.OfflineChapterDownloadState
import com.wxn.reader.util.tts.offline.OfflineTtsMode
import com.wxn.reader.util.tts.offline.ScopedChapterDownloadStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.round

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TtsPlayer(
    viewModel: MainReadViewModel,
    areToolbarsVisible: Boolean,
    bottomClearance: Dp = 24.dp,
    pageBackgroundColor: Color = MaterialTheme.colorScheme.surface,
    ttsPlayStatus: TtsPlaybackStatus,
    speed: Float,
    pitch: Float,
    playTimes: Float,
    language: LanguageInfo?,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onEnd: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    onPlayTimeChange: (Float) -> Unit,
    onLanguageChange: (LanguageInfo) -> Unit,
    onSpeakerChange: (Int) -> Unit,
    onSkipToNextUtterance: () -> Unit,
    onSkipToPreviousUtterance: () -> Unit,
    isMinimized: Boolean = false,
    onToggleMinimize: ((Boolean) -> Unit)? = null,
    autoMinimizeFixedPages: Boolean = true,
    onAutoMinimizeFixedPagesChanged: ((Boolean) -> Unit)? = null,
    epubOverlapCaption: String? = null,
) {
    val ttsPrefs by viewModel.ttsPrefs.collectAsStateWithLifecycle()
    val ttsPanelStatus by viewModel.ttsPanelStatus.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val geminiApiKey by viewModel.geminiApiKey.collectAsStateWithLifecycle()
    val regionalGeminiVoices by viewModel.regionalGeminiVoices.collectAsStateWithLifecycle()
    val playingPreviewVoiceId by viewModel.playingPreviewVoiceId.collectAsStateWithLifecycle()
    val loadingPreviewVoiceId by viewModel.loadingPreviewVoiceId.collectAsStateWithLifecycle()
    val previewError by viewModel.previewError.collectAsStateWithLifecycle()
    val availablePreviewKeys by viewModel.availablePreviewKeys.collectAsStateWithLifecycle()
    val geminiModelCapacity by viewModel.geminiModelCapacity.collectAsStateWithLifecycle()
    val localTtsModels by viewModel.localTTSModels.collectAsStateWithLifecycle()
    val ttsErrorBanner by viewModel.ttsErrorBanner.collectAsStateWithLifecycle()

    LaunchedEffect(geminiApiKey) {
        if (geminiApiKey.isNotBlank()) {
            viewModel.refreshGeminiVoices()
        }
    }
    LaunchedEffect(ttsPanelStatus) {
        if (ttsPanelStatus == TtsPlayerPanelStatus.PanelShowSettings ||
            ttsPanelStatus == TtsPlayerPanelStatus.PanelShowVoiceSelect
        ) {
            viewModel.loadLocalTtsModels()
            viewModel.loadLocalTtsSpeakers()
        }
    }
    val currentBook by viewModel.book.collectAsStateWithLifecycle()
    val curChapterIndex by viewModel.curChapterIndex.collectAsStateWithLifecycle()
    val scopedStatuses by remember(currentBook?.id) {
        viewModel.observeScopedOfflineChapterStatuses()
    }.collectAsStateWithLifecycle(initialValue = emptyMap())
    val downloadedVoiceTags by remember(currentBook?.id) {
        viewModel.observeDownloadedVoiceTags()
    }.collectAsStateWithLifecycle(initialValue = emptySet())
    val activeChapterIdx = if (ttsState.speakingSentences.isNotEmpty()) ttsState.currentChapterIndex else curChapterIndex
    val activeScopedStatus = scopedStatuses[activeChapterIdx] ?: ScopedChapterDownloadStatus()
    val activeChapterTitle = ttsState.chapterTitle.ifBlank { viewModel.getChapterName(activeChapterIdx) }

    TtsPlayerContent(
        bottomClearance = bottomClearance,
        pageBackgroundColor = pageBackgroundColor,
        ttsPlayStatus = ttsPlayStatus,
        speed = speed,
        playTimes = playTimes,
        language = language,
        ttsPrefs = ttsPrefs,
        ttsPanelStatus = ttsPanelStatus,
        ttsState = ttsState,
        geminiApiKey = geminiApiKey,
        regionalGeminiVoices = regionalGeminiVoices,
        playingPreviewVoiceId = playingPreviewVoiceId,
        loadingPreviewVoiceId = loadingPreviewVoiceId,
        previewError = previewError,
        availablePreviewKeys = availablePreviewKeys,
        geminiModelCapacity = geminiModelCapacity,
        localTtsModels = localTtsModels,
        ttsErrorBanner = ttsErrorBanner,
        activeChapterTitle = activeChapterTitle,
        activeScopedStatus = activeScopedStatus,
        downloadedVoiceTags = downloadedVoiceTags,
        supportedSystemLanguages = remember(language, ttsState.supportedLanguages) { viewModel.getSupportedLanguages() },
        isMinimized = isMinimized,
        onToggleMinimize = onToggleMinimize,
        autoMinimizeFixedPages = autoMinimizeFixedPages,
        onAutoMinimizeFixedPagesChanged = { onAutoMinimizeFixedPagesChanged?.invoke(it) },
        epubOverlapCaption = epubOverlapCaption,
        onSetTtsPanelStatus = { viewModel.setTtsPanelStatus(it) },
        onDismissNotice = { viewModel.dismissTtsNotice() },
        onScrubFinished = { viewModel.seekTtsToProgress(it) },
        onPlay = onPlay,
        onPause = onPause,
        onEnd = onEnd,
        onSkipPrev = onSkipToPreviousUtterance,
        onSkipNext = onSkipToNextUtterance,
        onSpeedChange = onSpeedChange,
        onPlayTimeChange = onPlayTimeChange,
        onLanguageChange = onLanguageChange,
        onToggleDualVoice = { viewModel.toggleDualVoice() },
        onSwitchToEdge = { viewModel.switchToEdgeFromGeminiLimit() },
        onSwitchToActiveVoice = { viewModel.switchToActiveVoiceFromSaved() },
        onDismissError = { viewModel.dismissTtsErrorBanner() },
        onDismissPreviewError = { viewModel.clearVoicePreviewError() },
        onToggleGeminiPreview = { voice ->
            viewModel.toggleGeminiVoicePreview(
                voice = voice,
                model = ttsPrefs?.geminiModel ?: TtsPreferences.DEFAULT_GEMINI_MODEL,
                stylePrompt = ttsPrefs?.geminiStylePrompt.orEmpty(),
            )
        },
        onToggleEdgePreview = { voice -> viewModel.toggleEdgeVoicePreview(voice) },
        onToggleOfflinePreview = { modelName, speakerId -> viewModel.toggleOfflineNeuralPreview(modelName, speakerId) },
        onSelectGeminiVoice = { viewModel.updateGeminiVoice(it) },
        onSelectEdgeVoice = { viewModel.updateEdgeVoice(it) },
        onSelectOfflineModel = { model ->
            viewModel.selectTtsModel(model) {
                viewModel.setTtsPanelStatus(TtsPlayerPanelStatus.PanelShowSettings)
            }
        },
        onSelectOfflineSpeaker = { viewModel.selectSpeaker(it) },
        onEngineSelect = { viewModel.updateTTSEngineType(it) },
        onGeminiModelSelect = { viewModel.updateGeminiModel(it) },
        onPlayerButtonStyleChange = { viewModel.updatePlayerButtonStyle(it) },
        onHighlightStyleChange = { viewModel.updateTtsHighlightStyle(it) },
        onAutoScrollChange = { viewModel.setAutoScrollWithNarration(it) },
        onHighlightSyncOffsetChange = { viewModel.setHighlightSyncOffsetSec(it) },
        onDownloadChapter = { mode -> viewModel.downloadOfflineChapter(activeChapterIdx, mode) },
        onCancelChapterDownload = { viewModel.cancelOfflineChapterDownload(activeChapterIdx) },
        onDeleteChapter = { viewModel.deleteOfflineChapter(activeChapterIdx) },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TtsPlayerContent(
    bottomClearance: Dp = 24.dp,
    pageBackgroundColor: Color = MaterialTheme.colorScheme.background,
    ttsPlayStatus: TtsPlaybackStatus,
    speed: Float,
    playTimes: Float,
    language: LanguageInfo?,
    ttsPrefs: TtsPreferences?,
    ttsPanelStatus: TtsPlayerPanelStatus,
    ttsState: com.wxn.reader.service.TtsState,
    geminiApiKey: String,
    regionalGeminiVoices: List<com.wxn.reader.util.tts.GeminiVoiceOption>,
    playingPreviewVoiceId: String?,
    loadingPreviewVoiceId: String?,
    previewError: String?,
    availablePreviewKeys: Set<String>,
    geminiModelCapacity: Map<String, GeminiModelCapacity>,
    localTtsModels: List<TTSModelData>,
    ttsErrorBanner: MainReadViewModel.TtsErrorBanner?,
    activeChapterTitle: String,
    activeScopedStatus: ScopedChapterDownloadStatus,
    downloadedVoiceTags: Set<String>,
    supportedSystemLanguages: List<LanguageInfo>,
    isMinimized: Boolean = false,
    onToggleMinimize: ((Boolean) -> Unit)? = null,
    autoMinimizeFixedPages: Boolean = true,
    onAutoMinimizeFixedPagesChanged: ((Boolean) -> Unit)? = null,
    epubOverlapCaption: String? = null,
    onSetTtsPanelStatus: (TtsPlayerPanelStatus) -> Unit,
    onDismissNotice: () -> Unit,
    onScrubFinished: (Float) -> Unit,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onEnd: () -> Unit,
    onSkipPrev: () -> Unit,
    onSkipNext: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onPlayTimeChange: (Float) -> Unit,
    onLanguageChange: (LanguageInfo) -> Unit,
    onToggleDualVoice: () -> Unit,
    onSwitchToEdge: () -> Unit,
    onSwitchToActiveVoice: () -> Unit,
    onDismissError: () -> Unit,
    onDismissPreviewError: () -> Unit,
    onToggleGeminiPreview: (com.wxn.reader.util.tts.GeminiVoiceOption) -> Unit,
    onToggleEdgePreview: (com.wxn.reader.util.tts.EdgeVoiceOption) -> Unit,
    onToggleOfflinePreview: (String, Int) -> Unit,
    onSelectGeminiVoice: (String) -> Unit,
    onSelectEdgeVoice: (String) -> Unit,
    onSelectOfflineModel: (TTSModelData) -> Unit,
    onSelectOfflineSpeaker: (Int) -> Unit,
    onEngineSelect: (TTSEngineType) -> Unit,
    onGeminiModelSelect: (String) -> Unit,
    onPlayerButtonStyleChange: (PlayerButtonStyle) -> Unit,
    onHighlightStyleChange: (TtsHighlightStyle) -> Unit,
    onAutoScrollChange: (Boolean) -> Unit,
    onHighlightSyncOffsetChange: (Float) -> Unit,
    onDownloadChapter: (OfflineTtsMode) -> Unit,
    onCancelChapterDownload: () -> Unit,
    onDeleteChapter: () -> Unit,
) {
    val activeChapterOfflineState = activeScopedStatus.activeState

    var showDownloadQualityDialog by remember { mutableStateOf(false) }
    var showDeleteOfflineDialog by remember { mutableStateOf(false) }

    val isVisible = ttsPanelStatus != TtsPlayerPanelStatus.PanelClose
    var isMounted by remember { mutableStateOf(isVisible) }
    val progress = remember { Animatable(if (isVisible) 1f else 0f) }

    BackHandler(enabled = ttsPanelStatus.value > TtsPlayerPanelStatus.PanelShowPlayer.value) {
        when (ttsPanelStatus) {
            TtsPlayerPanelStatus.PanelShowVoiceSelect,
            TtsPlayerPanelStatus.PanelShowLanguageSelect,
            TtsPlayerPanelStatus.PanelShowEngineSelect,
            TtsPlayerPanelStatus.PanelShowModelSelect -> {
                onSetTtsPanelStatus(TtsPlayerPanelStatus.PanelShowSettings)
            }
            else -> {
                onSetTtsPanelStatus(TtsPlayerPanelStatus.PanelShowPlayer)
            }
        }
    }

    LaunchedEffect(isVisible) {
        if (isVisible) {
            isMounted = true
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.84f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        } else if (isMounted) {
            progress.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.94f,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
            isMounted = false
        }
    }

    if (!isMounted) return

    val density = LocalDensity.current
    val liftDistancePx = with(density) { 14.dp.toPx() }
    val animatedBottomPadding by animateDpAsState(
        targetValue = bottomClearance,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "ttsCardBottomClearance",
    )

    val preferredEngine = ttsPrefs?.ttsEngineType ?: TTSEngineType.EDGE_TTS
    val activeEngine = if (ttsState.ttsPlayerStatus != TtsPlaybackStatus.IDLE) {
        TTSEngineType.fromCode(ttsState.activeEngineType)
    } else {
        preferredEngine
    }
    val liveGeminiModel = if (ttsState.ttsPlayerStatus != TtsPlaybackStatus.IDLE && ttsState.activeGeminiModel.isNotBlank()) {
        ttsState.activeGeminiModel
    } else {
        ttsPrefs?.geminiModel ?: TtsPreferences.DEFAULT_GEMINI_MODEL
    }
    val engineBadgeLabel = when (activeEngine) {
        TTSEngineType.GEMINI -> GeminiTtsClient.shortModelLabel(liveGeminiModel)
        TTSEngineType.EDGE_TTS -> stringResource(R.string.tts_engine_edge)
        TTSEngineType.SYSTEM -> stringResource(R.string.tts_engine_system_short)
        TTSEngineType.OFFLINE_NEURAL_AI -> stringResource(R.string.tts_engine_offline_ai)
    }

    val totalSentences = ttsState.speakingSentences.size
    val currentSentenceIdx = ttsState.currentSentenceIndex
    val chapterProgress = if (ttsState.chapterDurationMs > 0L) {
        (ttsState.chapterPositionMs.toFloat() / ttsState.chapterDurationMs.toFloat()).coerceIn(0f, 1f)
    } else if (totalSentences > 1) {
        (currentSentenceIdx.toFloat() / (totalSentences - 1).toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val totalChapterMs = remember(ttsState.chapterDurationMs, ttsState.speakingSentences, speed) {
        if (ttsState.chapterDurationMs > 0L) {
            ttsState.chapterDurationMs
        } else if (ttsState.speakingSentences.isNotEmpty()) {
            val totalChars = ttsState.speakingSentences.sumOf { it.sentence.length.toLong() }
            ((totalChars * 62L) / speed.coerceAtLeast(0.5f)).toLong().coerceAtLeast(1000L)
        } else {
            0L
        }
    }
    val elapsedChapterMs = if (ttsState.chapterDurationMs > 0L) {
        ttsState.chapterPositionMs.coerceIn(0L, totalChapterMs.coerceAtLeast(1L))
    } else {
        (chapterProgress * totalChapterMs).toLong()
    }

    LaunchedEffect(ttsState.nonBlockingNotice) {
        if (ttsState.nonBlockingNotice != null) {
            delay(4000L)
            onDismissNotice()
        }
    }

    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscapeCompact = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE &&
        configuration.screenHeightDp < 520

    val buttonStyle = ttsPrefs?.playerButtonStyle ?: PlayerButtonStyle.CLASSIC_CENTERED
    val isExpandedPanel = ttsPanelStatus != TtsPlayerPanelStatus.PanelShowPlayer &&
        ttsPanelStatus != TtsPlayerPanelStatus.PanelClose

    // 4-5 word Live Captions preference persisted cleanly in SharedPreferences
    val captionPrefs = remember(context) {
        context.applicationContext.getSharedPreferences("tts_player_ui_prefs", Context.MODE_PRIVATE)
    }
    var showLiveCaptions by remember {
        mutableStateOf(captionPrefs.getBoolean("live_captions_enabled", false))
    }

    // Internal fallback minimization state if caller doesn't supply external per-book state
    var localMinimized by remember { mutableStateOf(false) }
    val effectiveMinimized = if (onToggleMinimize != null) isMinimized else localMinimized
    val setMinimized: (Boolean) -> Unit = { next ->
        if (onToggleMinimize != null) onToggleMinimize(next) else localMinimized = next
    }

    // YouTube-style disk-cached chunk spans for the scrubber (offloaded to Dispatchers.IO)
    var bufferedRanges by remember { mutableStateOf<List<ClosedFloatingPointRange<Float>>>(emptyList()) }
    LaunchedEffect(
        ttsState.bookId,
        ttsState.currentChapterIndex,
        activeEngine,
        liveGeminiModel,
        ttsState.geminiVoice,
        ttsState.edgeVoice,
        ttsState.engineModel,
        ttsState.currentChunkIndex,
        activeScopedStatus.activeState,
    ) {
        if (ttsState.bookId <= 0L) {
            bufferedRanges = emptyList()
            return@LaunchedEffect
        }
        val model = when (activeEngine) {
            TTSEngineType.GEMINI -> liveGeminiModel
            TTSEngineType.OFFLINE_NEURAL_AI -> ttsState.engineModel.ifBlank { "default" }
            else -> "default"
        }
        val voice = when (activeEngine) {
            TTSEngineType.GEMINI -> ttsState.geminiVoice
            TTSEngineType.EDGE_TTS -> ttsState.edgeVoice
            TTSEngineType.OFFLINE_NEURAL_AI -> "spk${ttsState.modelSpeaker}"
            TTSEngineType.SYSTEM -> ttsState.language.toLanguageTag()
        }
        val spans = withContext(Dispatchers.IO) {
            TtsChunkCache(context.applicationContext).getCachedChunkSpans(
                bookId = ttsState.bookId,
                chapterIndex = ttsState.currentChapterIndex,
                engine = activeEngine.name,
                model = model,
                voice = voice,
            )
        }
        bufferedRanges = spans
    }

    // Pure page-theme bottom fade (0% -> solid 100% active Reader page color, ZERO accent tint)
    val purePageBg = if (pageBackgroundColor == Color.Unspecified || pageBackgroundColor.alpha == 0f) {
        MaterialTheme.colorScheme.background
    } else {
        pageBackgroundColor.copy(alpha = 1f)
    }
    val isLightPage = purePageBg.luminance() > 0.5f
    val onPageInk = if (isLightPage) Color(0xFF1C1B1F) else Color(0xFFECECEE)
    val onPageMutedInk = onPageInk.copy(alpha = 0.68f)

    val topVeilBrush = remember(purePageBg) {
        Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.40f to purePageBg.copy(alpha = 0.42f),
            0.78f to purePageBg.copy(alpha = 0.88f),
            1.0f to purePageBg,
        )
    }
    val controlsFadeBrush = remember(purePageBg) {
        Brush.verticalGradient(
            0.0f to purePageBg,
            1.0f to purePageBg,
        )
    }
    val navBarBottom = WindowInsets.navigationBarsIgnoringVisibility
        .asPaddingValues()
        .calculateBottomPadding()
    val effectiveControlsBottom = maxOf(animatedBottomPadding, navBarBottom)

    Box(modifier = Modifier.fillMaxSize()) {
        if (effectiveMinimized) {
            // Compact translucent 2-Zone Corner Mini-Pill: [❚❚/▶ + thin progress ring | ⌃]
            StudyCornerMiniPill(
                isPlaying = ttsPlayStatus.isPlaying,
                isBuffering = ttsPlayStatus == TtsPlaybackStatus.PENDING_PLAYING || ttsState.isBuffering,
                progress = chapterProgress,
                bottomClearance = effectiveControlsBottom + 8.dp,
                onTogglePlayPause = {
                    if (ttsPlayStatus.isPlaying) onPause() else onPlay()
                },
                onExpand = { setMinimized(false) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .displayCutoutPadding(),
            )
        } else if (isLandscapeCompact) {
            // Landscape Reader single-row centered floating capsule (cutout-safe, ~64dp fade)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(64.dp + navBarBottom)
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.55f to purePageBg.copy(alpha = 0.82f),
                            1.0f to purePageBg,
                        )
                    ),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .displayCutoutPadding()
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                LandscapeFloatingTtsCapsule(
                    ttsPlayStatus = ttsPlayStatus,
                    isBuffering = ttsState.isBuffering,
                    chapterProgress = chapterProgress,
                    bufferedRanges = bufferedRanges,
                    hasChapterSentences = totalSentences > 1,
                    canSkipPrev = ttsState.canSkipPrev,
                    canSkipNext = ttsState.canSkipNext,
                    speed = speed,
                    engineBadgeLabel = engineBadgeLabel,
                    activeEngine = activeEngine,
                    liveGeminiModel = liveGeminiModel,
                    onScrubFinished = onScrubFinished,
                    onPlay = onPlay,
                    onPause = onPause,
                    onSkipPrev = onSkipPrev,
                    onSkipNext = onSkipNext,
                    onSpeedChange = onSpeedChange,
                    onEngineSelect = onEngineSelect,
                    onGeminiModelSelect = onGeminiModelSelect,
                    onOpenSettings = { onSetTtsPanelStatus(TtsPlayerPanelStatus.PanelShowSettings) },
                    onMinimize = { setMinimized(true) },
                    onEnd = onEnd,
                )
            }
        } else {
            // Portrait Full Player with pure edge-to-edge page-theme bottom fade
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .graphicsLayer {
                        val p = progress.value
                        val clampedP = p.coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        alpha = (clampedP / 0.35f).coerceIn(0f, 1f)
                        translationY = (1f - clampedP) * liftDistancePx
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .background(brush = topVeilBrush),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(brush = controlsFadeBrush)
                        .pointerInput(Unit) {
                            detectTapGestures { /* keep touches inside bottom controls from toggling reader menu */ }
                        }
                        .displayCutoutPadding()
                        .padding(
                            start = 18.dp,
                            end = 18.dp,
                            top = 4.dp,
                            bottom = effectiveControlsBottom + 8.dp,
                        ),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 540.dp)
                            .fillMaxWidth(),
                    ) {
                        ExpressiveListenCardContent(
                            ttsPlayStatus = ttsPlayStatus,
                            isBuffering = ttsState.isBuffering,
                            buttonStyle = buttonStyle,
                            chapterProgress = chapterProgress,
                            bufferedRanges = bufferedRanges,
                            elapsedChapterMs = elapsedChapterMs,
                            totalChapterMs = totalChapterMs,
                            hasChapterSentences = totalSentences > 1,
                            canSkipPrev = ttsState.canSkipPrev,
                            canSkipNext = ttsState.canSkipNext,
                            speed = speed,
                            engineBadgeLabel = engineBadgeLabel,
                            activeEngine = activeEngine,
                            liveGeminiModel = liveGeminiModel,
                            isCloudEngine = activeEngine == TTSEngineType.GEMINI || activeEngine == TTSEngineType.EDGE_TTS,
                            showDualVoiceToggle = activeEngine == TTSEngineType.GEMINI || activeEngine == TTSEngineType.EDGE_TTS,
                            dualVoiceEnabled = ttsPrefs?.dualVoiceHindiDialogue ?: false,
                            showLiveCaptions = showLiveCaptions,
                            liveCaptionText = if (showLiveCaptions) buildRollingLiveCaption(ttsState) else null,
                            epubOverlapCaption = epubOverlapCaption,
                            onPageInk = onPageInk,
                            onPageMutedInk = onPageMutedInk,
                            errorBanner = ttsErrorBanner,
                            nonBlockingNotice = ttsState.nonBlockingNotice,
                            isDailyGeminiLimitReached = ttsState.isDailyGeminiLimitReached,
                            playingSavedVoiceLabel = ttsState.playingSavedVoiceLabel,
                            activeTargetVoiceLabel = ttsState.activeTargetVoiceLabel,
                            onScrubFinished = onScrubFinished,
                            onPlay = onPlay,
                            onPause = onPause,
                            onMinimize = { setMinimized(true) },
                            onEnd = onEnd,
                            onSkipPrev = onSkipPrev,
                            onSkipNext = onSkipNext,
                            onSpeedChange = onSpeedChange,
                            onToggleDualVoice = onToggleDualVoice,
                            onToggleLiveCaptions = {
                                val next = !showLiveCaptions
                                showLiveCaptions = next
                                captionPrefs.edit().putBoolean("live_captions_enabled", next).apply()
                            },
                            onEngineSelect = onEngineSelect,
                            onGeminiModelSelect = onGeminiModelSelect,
                            onSwitchToEdge = onSwitchToEdge,
                            onSwitchToActiveVoice = onSwitchToActiveVoice,
                            onOpenSettings = {
                                onSetTtsPanelStatus(TtsPlayerPanelStatus.PanelShowSettings)
                            },
                            onDismissError = onDismissError,
                        )
                    }
                }
            }
        }
    }

    // Smart 40% -> 75% FloatingMenuCard for In-Player Quick Settings / Voice / Language picker
    val sheetMaxCardHeight = (configuration.screenHeightDp * 0.64f).dp.coerceIn(240.dp, 540.dp)
    FloatingMenuCard(
        visible = isExpandedPanel,
        onDismiss = {
            onSetTtsPanelStatus(TtsPlayerPanelStatus.PanelShowPlayer)
        },
        bottomClearance = effectiveControlsBottom + 8.dp,
        topClearance = 64.dp,
        compactHeightFraction = 0.40f,
        maxHeightFraction = 0.75f,
    ) {
        if (ttsPanelStatus != TtsPlayerPanelStatus.PanelShowSettings) {
            BackHandler {
                onSetTtsPanelStatus(TtsPlayerPanelStatus.PanelShowSettings)
            }
        }
        val isSheetExpanded = LocalFloatingMenuExpanded.current
        val innerMaxHeight = (configuration.screenHeightDp * (if (isSheetExpanded) 0.62f else 0.31f))
            .dp.coerceIn(210.dp, sheetMaxCardHeight)
        val navController = LocalNavController.current
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = innerMaxHeight)
                .padding(horizontal = 18.dp),
        ) {
            AnimatedContent(
                targetState = ttsPanelStatus,
                transitionSpec = {
                    fadeIn(tween(M3Motion.Duration.SHORT)) togetherWith
                        fadeOut(tween(M3Motion.Duration.SHORT))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    ),
                label = "ttsQuickSettingsSheetContent",
            ) { panel ->
                when (panel) {
                    TtsPlayerPanelStatus.PanelShowVoiceSelect -> {
                        val geminiVoicesList = remember(regionalGeminiVoices) {
                            TtsVoiceCatalog.geminiVoices + regionalGeminiVoices
                        }
                        VoicePickerCardContent(
                            activeEngine = preferredEngine,
                            geminiVoices = geminiVoicesList,
                            selectedGeminiVoice = ttsPrefs?.geminiVoice ?: TtsPreferences.DEFAULT_GEMINI_VOICE,
                            selectedEdgeVoice = ttsPrefs?.edgeVoice ?: TtsPreferences.DEFAULT_EDGE_VOICE,
                            localTtsModels = localTtsModels,
                            selectedOfflineModel = ttsPrefs?.selectedTTSModel.orEmpty(),
                            selectedOfflineSpeaker = ttsPrefs?.selectedSpeaker ?: 0,
                            playingPreviewVoiceId = playingPreviewVoiceId,
                            loadingPreviewVoiceId = loadingPreviewVoiceId,
                            previewError = previewError,
                            availablePreviewKeys = availablePreviewKeys,
                            downloadedVoiceTags = downloadedVoiceTags,
                            onDismissPreviewError = onDismissPreviewError,
                            onToggleGeminiPreview = onToggleGeminiPreview,
                            onToggleEdgePreview = onToggleEdgePreview,
                            onToggleOfflinePreview = onToggleOfflinePreview,
                            onSelectGeminiVoice = { voiceId ->
                                onSelectGeminiVoice(voiceId)
                                onSetTtsPanelStatus(TtsPlayerPanelStatus.PanelShowSettings)
                            },
                            onSelectEdgeVoice = { shortName ->
                                onSelectEdgeVoice(shortName)
                                onSetTtsPanelStatus(TtsPlayerPanelStatus.PanelShowSettings)
                            },
                            onSelectOfflineModel = { model ->
                                onSelectOfflineModel(model)
                            },
                            onSelectOfflineSpeaker = { speakerId ->
                                onSelectOfflineSpeaker(speakerId)
                                onSetTtsPanelStatus(TtsPlayerPanelStatus.PanelShowSettings)
                            },
                            onOpenOfflineModels = {
                                onSetTtsPanelStatus(TtsPlayerPanelStatus.PanelShowPlayer)
                                navController.navigate(Screens.TTSModelsListPageScreen.route)
                            },
                            onBack = {
                                onSetTtsPanelStatus(TtsPlayerPanelStatus.PanelShowSettings)
                            },
                        )
                    }

                    TtsPlayerPanelStatus.PanelShowLanguageSelect -> {
                        SystemLanguagePickerCardContent(
                            languages = supportedSystemLanguages,
                            currentLanguage = language,
                            onLanguageChange = onLanguageChange,
                            onBack = {
                                onSetTtsPanelStatus(TtsPlayerPanelStatus.PanelShowSettings)
                            },
                        )
                    }

                    else -> {
                        TtsSettingsCardContent(
                            ttsPrefs = ttsPrefs,
                            ttsState = ttsState,
                            geminiModelCapacity = geminiModelCapacity,
                            speed = speed,
                            playTimes = playTimes,
                            language = language,
                            autoMinimizeFixedPages = autoMinimizeFixedPages,
                            onAutoMinimizeFixedPagesChanged = { onAutoMinimizeFixedPagesChanged?.invoke(it) },
                            activeChapterOfflineState = activeChapterOfflineState,
                            onDownloadChapterClick = {
                                when (activeChapterOfflineState) {
                                    is OfflineChapterDownloadState.Downloading,
                                    OfflineChapterDownloadState.Queued -> {
                                        onCancelChapterDownload()
                                    }
                                    is OfflineChapterDownloadState.Downloaded -> {
                                        showDeleteOfflineDialog = true
                                    }
                                    else -> {
                                        showDownloadQualityDialog = true
                                    }
                                }
                            },
                            onEngineSelect = onEngineSelect,
                            onGeminiModelSelect = onGeminiModelSelect,
                            onPlayerButtonStyleChange = onPlayerButtonStyleChange,
                            onHighlightStyleChange = onHighlightStyleChange,
                            onAutoScrollChange = onAutoScrollChange,
                            onHighlightSyncOffsetChange = onHighlightSyncOffsetChange,
                            onSpeedChange = onSpeedChange,
                            onPlayTimeChange = onPlayTimeChange,
                            onOpenVoicePicker = {
                                onSetTtsPanelStatus(TtsPlayerPanelStatus.PanelShowVoiceSelect)
                            },
                            onOpenLanguagePicker = {
                                onSetTtsPanelStatus(TtsPlayerPanelStatus.PanelShowLanguageSelect)
                            },
                            onOpenOfflineModels = {
                                onSetTtsPanelStatus(TtsPlayerPanelStatus.PanelShowPlayer)
                                navController.navigate(Screens.TTSModelsListPageScreen.route)
                            },
                            onOpenAllAudioSettings = {
                                onSetTtsPanelStatus(TtsPlayerPanelStatus.PanelShowPlayer)
                                navController.navigate(Screens.AudioEnginesVoicesScreen.route)
                            },
                            onBack = {
                                onSetTtsPanelStatus(TtsPlayerPanelStatus.PanelShowPlayer)
                            },
                        )
                    }
                }
            }
        }
    }

    if (showDownloadQualityDialog) {
        OfflineChapterQualityDialog(
            chapterTitle = activeChapterTitle,
            hasGeminiKey = geminiApiKey.isNotBlank(),
            enginePercentages = activeScopedStatus.enginePercentages,
            onSelectMode = onDownloadChapter,
            onDismiss = { showDownloadQualityDialog = false },
        )
    }

    if (showDeleteOfflineDialog) {
        val downloaded = activeChapterOfflineState as? OfflineChapterDownloadState.Downloaded
        AlertDialog(
            onDismissRequest = { showDeleteOfflineDialog = false },
            title = { Text(stringResource(R.string.tts_delete_offline_audio)) },
            text = {
                Text(
                    stringResource(
                        R.string.tts_delete_offline_audio_desc,
                        formatOfflineBytesCompact(downloaded?.sizeBytes ?: 0L),
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteChapter()
                        showDeleteOfflineDialog = false
                    },
                ) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            showDeleteOfflineDialog = false
                            showDownloadQualityDialog = true
                        },
                    ) {
                        Text(stringResource(R.string.tts_download_chapter))
                    }
                    TextButton(onClick = { showDeleteOfflineDialog = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            },
        )
    }
}

@Composable
private fun ExpressiveListenCardContent(
    ttsPlayStatus: TtsPlaybackStatus,
    isBuffering: Boolean,
    buttonStyle: PlayerButtonStyle,
    chapterProgress: Float,
    bufferedRanges: List<ClosedFloatingPointRange<Float>> = emptyList(),
    elapsedChapterMs: Long,
    totalChapterMs: Long,
    hasChapterSentences: Boolean,
    canSkipPrev: Boolean,
    canSkipNext: Boolean,
    speed: Float,
    engineBadgeLabel: String,
    activeEngine: TTSEngineType = TTSEngineType.EDGE_TTS,
    liveGeminiModel: String = TtsPreferences.DEFAULT_GEMINI_MODEL,
    isCloudEngine: Boolean,
    showDualVoiceToggle: Boolean = isCloudEngine,
    dualVoiceEnabled: Boolean,
    showLiveCaptions: Boolean = false,
    liveCaptionText: String? = null,
    epubOverlapCaption: String? = null,
    onPageInk: Color = MaterialTheme.colorScheme.onSurface,
    onPageMutedInk: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    errorBanner: MainReadViewModel.TtsErrorBanner?,
    nonBlockingNotice: String? = null,
    isDailyGeminiLimitReached: Boolean = false,
    playingSavedVoiceLabel: String? = null,
    activeTargetVoiceLabel: String? = null,
    onScrubFinished: (Float) -> Unit,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onMinimize: () -> Unit = {},
    onEnd: () -> Unit,
    onSkipPrev: () -> Unit,
    onSkipNext: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onToggleDualVoice: () -> Unit,
    onToggleLiveCaptions: () -> Unit = {},
    onEngineSelect: (TTSEngineType) -> Unit = {},
    onGeminiModelSelect: (String) -> Unit = {},
    onSwitchToEdge: () -> Unit = {},
    onSwitchToActiveVoice: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onDismissError: () -> Unit,
) {
    val isPlaying = ttsPlayStatus.isPlaying
    val isPending = ttsPlayStatus == TtsPlaybackStatus.PENDING_PLAYING ||
        ttsPlayStatus == TtsPlaybackStatus.PENDING_PAUSE
    val showLoadingRing = isPending || isBuffering
    var showEnginePopover by remember { mutableStateOf(false) }

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubProgress by remember { mutableFloatStateOf(chapterProgress) }
    val displayedProgress = if (isScrubbing) scrubProgress else chapterProgress
    val displayedElapsedMs = if (isScrubbing) (scrubProgress * totalChapterMs).toLong() else elapsedChapterMs
    val elapsedText = formatChapterTimestamp(displayedElapsedMs)
    val totalText = formatChapterTimestamp(totalChapterMs)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Active line protection strip (paginated EPUB bottom-third) or 4-5 word Live Captions pill
        val activeStripText = epubOverlapCaption?.takeIf { it.isNotBlank() }
            ?: liveCaptionText?.takeIf { showLiveCaptions && it.isNotBlank() }
        AnimatedVisibility(visible = activeStripText != null) {
            if (activeStripText != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.88f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 3.dp, height = 16.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape),
                        )
                        Text(
                            text = activeStripText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                            maxLines = if (epubOverlapCaption != null) 2 else 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        // Inline non-crashing error banner (missing API key / network issue)
        AnimatedVisibility(visible = errorBanner != null) {
            if (errorBanner != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = errorBanner.message,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (errorBanner.isApiKeyMissing) {
                            TextButton(
                                onClick = onOpenSettings,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.tts_open_settings),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        } else {
                            IconButton(
                                onClick = onDismissError,
                                modifier = Modifier.size(24.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.close),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4-second interactive "Playing saved (Voice) · Switch to [Active]" pill
        AnimatedVisibility(visible = !playingSavedVoiceLabel.isNullOrBlank() && !activeTargetVoiceLabel.isNullOrBlank()) {
            if (!playingSavedVoiceLabel.isNullOrBlank() && !activeTargetVoiceLabel.isNullOrBlank()) {
                Surface(
                    onClick = onSwitchToActiveVoice,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(
                                R.string.tts_playing_saved_switch_pill,
                                playingSavedVoiceLabel,
                                activeTargetVoiceLabel,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        // Brief non-blocking notice (plain-English daily limit handoff or cooldown notice)
        AnimatedVisibility(visible = nonBlockingNotice != null && errorBanner == null) {
            if (nonBlockingNotice != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.92f),
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = nonBlockingNotice,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (isDailyGeminiLimitReached) {
                            TextButton(
                                onClick = onSwitchToEdge,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.tts_continue_on_edge),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedContent(
            targetState = buttonStyle,
            transitionSpec = {
                fadeIn(tween(M3Motion.Duration.SHORT)) togetherWith
                    fadeOut(tween(M3Motion.Duration.SHORT))
            },
            label = "playerButtonStyle",
        ) { style ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                    if (style == PlayerButtonStyle.CLASSIC_CENTERED) {
                        // Style A: Full-width wavy M3 scrubber with 3-layer buffered track & timestamps cleanly underneath
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Slider(
                                value = displayedProgress,
                                onValueChange = { next ->
                                    isScrubbing = true
                                    scrubProgress = next
                                },
                                onValueChangeFinished = {
                                    val committed = scrubProgress
                                    isScrubbing = false
                                    onScrubFinished(committed)
                                },
                                enabled = hasChapterSentences,
                                wavyActiveTrack = true,
                                animateWave = isPlaying && !showLoadingRing,
                                bufferedRanges = bufferedRanges,
                                thumbSize = 18.dp,
                                trackHeight = 4.dp,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = elapsedText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = onPageMutedInk,
                                    maxLines = 1,
                                    softWrap = false,
                                )

                                Box {
                                    EngineBadgePill(
                                        label = engineBadgeLabel,
                                        onClick = { showEnginePopover = true },
                                    )
                                    EngineQuickSwitcherPopover(
                                        expanded = showEnginePopover,
                                        activeEngine = activeEngine,
                                        liveGeminiModel = liveGeminiModel,
                                        onSelectEngine = {
                                            showEnginePopover = false
                                            onEngineSelect(it)
                                        },
                                        onSelectGeminiModel = {
                                            showEnginePopover = false
                                            onGeminiModelSelect(it)
                                        },
                                        onOpenAllSettings = {
                                            showEnginePopover = false
                                            onOpenSettings()
                                        },
                                        onDismiss = { showEnginePopover = false },
                                    )
                                }

                                Text(
                                    text = totalText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = onPageMutedInk,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularTransportButton(
                            icon = Icons.Rounded.SkipPrevious,
                            contentDescription = stringResource(R.string.tts_action_prev),
                            enabled = canSkipPrev,
                            size = 46.dp,
                            onClick = onSkipPrev,
                        )

                        val playCornerRadius by animateDpAsState(
                            targetValue = if (isPlaying) 16.dp else 28.dp,
                            animationSpec = M3Motion.spatialDefault(),
                            label = "listenPlayCornerMorph",
                        )
                        val playButtonWidth by animateDpAsState(
                            targetValue = if (isPlaying) 64.dp else 72.dp,
                            animationSpec = M3Motion.spatialDefault(),
                            label = "listenPlayWidthMorph",
                        )
                        val playInteractionSource = remember { MutableInteractionSource() }
                        val playPressed by playInteractionSource.collectIsPressedAsState()
                        val playScale by animateFloatAsState(
                            targetValue = if (playPressed) 0.90f else 1f,
                            animationSpec = M3Motion.spatialFast(),
                            label = "listenPlayPressBounce",
                        )

                        Surface(
                            onClick = {
                                if (isPlaying) onPause() else if (!isPending) onPlay()
                            },
                            interactionSource = playInteractionSource,
                            shape = RoundedCornerShape(playCornerRadius),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            tonalElevation = 2.dp,
                            modifier = Modifier
                                .scale(playScale)
                                .size(width = playButtonWidth, height = 56.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (showLoadingRing) {
                                    ExpressiveLoadingIndicator(
                                        modifier = Modifier.size(26.dp),
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isPlaying) {
                                            stringResource(R.string.tts_action_pause)
                                        } else {
                                            stringResource(R.string.tts_action_play)
                                        },
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                            }
                        }

                        CircularTransportButton(
                            icon = Icons.Rounded.SkipNext,
                            contentDescription = stringResource(R.string.tts_action_next),
                            enabled = canSkipNext,
                            size = 46.dp,
                            onClick = onSkipNext,
                        )
                    }
                } else {
                    // Style B (SERAFINA / EXPRESSIVE_ASYMMETRIC):
                    // Row 1: Wide pill PLAY/PAUSE + circular Prev (⏮)
                    // Row 2: Circular Next (⏭) + YouTube-style buffered wavy scrubber + engine badge
                    val asymPlayInteraction = remember { MutableInteractionSource() }
                    val asymPlayPressed by asymPlayInteraction.collectIsPressedAsState()
                    val asymPlayScale by animateFloatAsState(
                        targetValue = if (asymPlayPressed) 0.94f else 1f,
                        animationSpec = M3Motion.spatialFast(),
                        label = "serafinaPlayBounce",
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            onClick = {
                                if (isPlaying) onPause() else if (!showLoadingRing) onPlay()
                            },
                            interactionSource = asymPlayInteraction,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            tonalElevation = 2.dp,
                            modifier = Modifier
                                .weight(1f)
                                .scale(asymPlayScale)
                                .height(60.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 22.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                            ) {
                                if (showLoadingRing) {
                                    ExpressiveLoadingIndicator(
                                        modifier = Modifier.size(26.dp),
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                                Text(
                                    text = when {
                                        showLoadingRing -> stringResource(R.string.tts_loading)
                                        isPlaying -> stringResource(R.string.tts_action_pause).uppercase()
                                        else -> stringResource(R.string.tts_action_play).uppercase()
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }

                        CircularTransportButton(
                            icon = Icons.Rounded.SkipPrevious,
                            contentDescription = stringResource(R.string.tts_action_prev),
                            enabled = canSkipPrev,
                            size = 52.dp,
                            onClick = onSkipPrev,
                        )
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularTransportButton(
                                icon = Icons.Rounded.SkipNext,
                                contentDescription = stringResource(R.string.tts_action_next),
                                enabled = canSkipNext,
                                size = 48.dp,
                                onClick = onSkipNext,
                            )

                            Slider(
                                value = displayedProgress,
                                onValueChange = { next ->
                                    isScrubbing = true
                                    scrubProgress = next
                                },
                                onValueChangeFinished = {
                                    val committed = scrubProgress
                                    isScrubbing = false
                                    onScrubFinished(committed)
                                },
                                enabled = hasChapterSentences,
                                wavyActiveTrack = true,
                                animateWave = isPlaying && !showLoadingRing,
                                bufferedRanges = bufferedRanges,
                                thumbSize = 18.dp,
                                trackHeight = 4.dp,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = elapsedText,
                                style = MaterialTheme.typography.labelSmall,
                                color = onPageMutedInk,
                                maxLines = 1,
                                softWrap = false,
                            )

                            Box {
                                EngineBadgePill(
                                    label = engineBadgeLabel,
                                    onClick = { showEnginePopover = true },
                                )
                                EngineQuickSwitcherPopover(
                                    expanded = showEnginePopover,
                                    activeEngine = activeEngine,
                                    liveGeminiModel = liveGeminiModel,
                                    onSelectEngine = {
                                        showEnginePopover = false
                                        onEngineSelect(it)
                                    },
                                    onSelectGeminiModel = {
                                        showEnginePopover = false
                                        onGeminiModelSelect(it)
                                    },
                                    onOpenAllSettings = {
                                        showEnginePopover = false
                                        onOpenSettings()
                                    },
                                    onDismiss = { showEnginePopover = false },
                                )
                            }

                            Text(
                                text = totalText,
                                style = MaterialTheme.typography.labelSmall,
                                color = onPageMutedInk,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }

        // Bottom row: Left group (Speed + optional 2-Voice + Live Captions) & Right grouped utility dock [Settings | Minimize | Stop]
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                GboardSpeedPill(
                    speed = speed,
                    onSpeedChange = onSpeedChange,
                )

                if (showDualVoiceToggle) {
                    DualVoiceTogglePill(
                        enabled = dualVoiceEnabled,
                        onClick = onToggleDualVoice,
                    )
                }

                Surface(
                    onClick = onToggleLiveCaptions,
                    shape = CircleShape,
                    color = if (showLiveCaptions) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    contentColor = if (showLiveCaptions) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ClosedCaption,
                            contentDescription = stringResource(R.string.tts_live_captions_label),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            // Grouped tonal utility dock separating Minimize (⌄) from Stop (✕)
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clickable(onClick = onOpenSettings)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.tts_open_settings),
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clickable(onClick = onMinimize)
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Minimize player",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clickable(onClick = onEnd)
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.close),
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudyCornerMiniPill(
    isPlaying: Boolean,
    isBuffering: Boolean,
    progress: Float,
    bottomClearance: Dp,
    onTogglePlayPause: () -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clampedProgress = progress.coerceIn(0f, 1f)
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 4.dp,
        shadowElevation = 4.dp,
        modifier = modifier.padding(end = 16.dp, bottom = bottomClearance),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            // Zone 1: Play/Pause inside thin circular progress ring
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clickable(onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    progress = { clampedProgress },
                    modifier = Modifier.size(36.dp),
                    strokeWidth = 2.5.dp,
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                if (isBuffering) {
                    ExpressiveLoadingIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) {
                            stringResource(R.string.tts_action_pause)
                        } else {
                            stringResource(R.string.tts_action_play)
                        },
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // Zone 2: Expand arrow
            Box(
                modifier = Modifier
                    .size(width = 32.dp, height = 36.dp)
                    .clickable(onClick = onExpand),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = "Expand player",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun LandscapeFloatingTtsCapsule(
    ttsPlayStatus: TtsPlaybackStatus,
    isBuffering: Boolean,
    chapterProgress: Float,
    bufferedRanges: List<ClosedFloatingPointRange<Float>>,
    hasChapterSentences: Boolean,
    canSkipPrev: Boolean,
    canSkipNext: Boolean,
    speed: Float,
    engineBadgeLabel: String,
    activeEngine: TTSEngineType,
    liveGeminiModel: String,
    onScrubFinished: (Float) -> Unit,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onSkipPrev: () -> Unit,
    onSkipNext: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onEngineSelect: (TTSEngineType) -> Unit,
    onGeminiModelSelect: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onMinimize: () -> Unit,
    onEnd: () -> Unit,
) {
    val isPlaying = ttsPlayStatus.isPlaying
    val isPending = ttsPlayStatus == TtsPlaybackStatus.PENDING_PLAYING ||
        ttsPlayStatus == TtsPlaybackStatus.PENDING_PAUSE
    val showLoadingRing = isPending || isBuffering
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubProgress by remember { mutableFloatStateOf(chapterProgress) }
    val displayedProgress = if (isScrubbing) scrubProgress else chapterProgress
    var showEnginePopover by remember { mutableStateOf(false) }

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 4.dp,
        shadowElevation = 4.dp,
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CircularTransportButton(
                icon = Icons.Rounded.SkipPrevious,
                contentDescription = stringResource(R.string.tts_action_prev),
                enabled = canSkipPrev,
                size = 36.dp,
                onClick = onSkipPrev,
            )

            Surface(
                onClick = { if (isPlaying) onPause() else if (!isPending) onPlay() },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (showLoadingRing) {
                        ExpressiveLoadingIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) {
                                stringResource(R.string.tts_action_pause)
                            } else {
                                stringResource(R.string.tts_action_play)
                            },
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            CircularTransportButton(
                icon = Icons.Rounded.SkipNext,
                contentDescription = stringResource(R.string.tts_action_next),
                enabled = canSkipNext,
                size = 36.dp,
                onClick = onSkipNext,
            )

            Slider(
                value = displayedProgress,
                onValueChange = { next ->
                    isScrubbing = true
                    scrubProgress = next
                },
                onValueChangeFinished = {
                    val committed = scrubProgress
                    isScrubbing = false
                    onScrubFinished(committed)
                },
                enabled = hasChapterSentences,
                wavyActiveTrack = true,
                animateWave = isPlaying && !showLoadingRing,
                bufferedRanges = bufferedRanges,
                thumbSize = 16.dp,
                trackHeight = 3.5.dp,
                modifier = Modifier.weight(1f),
            )

            Box {
                EngineBadgePill(
                    label = engineBadgeLabel,
                    onClick = { showEnginePopover = true },
                )
                EngineQuickSwitcherPopover(
                    expanded = showEnginePopover,
                    activeEngine = activeEngine,
                    liveGeminiModel = liveGeminiModel,
                    onSelectEngine = {
                        showEnginePopover = false
                        onEngineSelect(it)
                    },
                    onSelectGeminiModel = {
                        showEnginePopover = false
                        onGeminiModelSelect(it)
                    },
                    onOpenAllSettings = {
                        showEnginePopover = false
                        onOpenSettings()
                    },
                    onDismiss = { showEnginePopover = false },
                )
            }

            GboardSpeedPill(
                speed = speed,
                onSpeedChange = onSpeedChange,
            )

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.tts_open_settings),
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(
                onClick = onMinimize,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Minimize player",
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(
                onClick = onEnd,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.close),
                    modifier = Modifier.size(17.dp),
                )
            }
        }
    }
}

@Composable
private fun EngineQuickSwitcherPopover(
    expanded: Boolean,
    activeEngine: TTSEngineType,
    liveGeminiModel: String,
    onSelectEngine: (TTSEngineType) -> Unit,
    onSelectGeminiModel: (String) -> Unit,
    onOpenAllSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (!expanded) return
    val density = LocalDensity.current
    val provider = remember(density) {
        val gapPx = with(density) { 8.dp.roundToPx() }
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val x = (anchorBounds.left + anchorBounds.width / 2 - popupContentSize.width / 2)
                    .coerceIn(12, (windowSize.width - popupContentSize.width - 12).coerceAtLeast(12))
                val y = (anchorBounds.top - popupContentSize.height - gapPx).coerceAtLeast(12)
                return IntOffset(x, y)
            }
        }
    }

    Popup(
        popupPositionProvider = provider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 6.dp,
            shadowElevation = 6.dp,
            modifier = Modifier.widthIn(min = 210.dp, max = 270.dp),
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val engines = listOf(
                    TTSEngineType.GEMINI to "Gemini (${GeminiTtsClient.shortModelLabel(liveGeminiModel)})",
                    TTSEngineType.EDGE_TTS to "Edge Neural",
                    TTSEngineType.OFFLINE_NEURAL_AI to "Offline AI",
                    TTSEngineType.SYSTEM to "System TTS",
                )
                engines.forEach { (engine, label) ->
                    val selected = activeEngine == engine
                    Surface(
                        onClick = { onSelectEngine(engine) },
                        shape = RoundedCornerShape(if (selected) 12.dp else 18.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            Color.Transparent
                        },
                        contentColor = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
                if (activeEngine == TTSEngineType.GEMINI) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                            GeminiTtsClient.MODEL_FLASH_LITE to "Lite",
                            GeminiTtsClient.MODEL_FLASH to "Flash",
                        ).forEach { (modelId, shortLabel) ->
                            val isLive = liveGeminiModel == modelId
                            Surface(
                                onClick = { onSelectGeminiModel(modelId) },
                                shape = RoundedCornerShape(if (isLive) 12.dp else 20.dp),
                                color = if (isLive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                                contentColor = if (isLive) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = shortLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                }
                Surface(
                    onClick = onOpenAllSettings,
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.tts_open_settings),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun buildRollingLiveCaption(ttsState: com.wxn.reader.service.TtsState): String? {
    val sentence = ttsState.speakingSentences
        .getOrNull(ttsState.currentSentenceIndex)
        ?.sentence
        ?.trim()
        ?: return null
    if (sentence.isEmpty()) return null
    val words = sentence.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return null
    if (words.size <= 5) return words.joinToString(" ")
    val chunkDur = ttsState.currentChunkDurationMs
    val frac = if (chunkDur > 0L) {
        (ttsState.currentPositionMs.toFloat() / chunkDur.toFloat()).coerceIn(0f, 0.99f)
    } else {
        0f
    }
    val centerWord = (frac * words.size).toInt().coerceIn(0, words.lastIndex)
    val startIdx = (centerWord - 2).coerceIn(0, (words.size - 5).coerceAtLeast(0))
    val endIdx = (startIdx + 5).coerceAtMost(words.size)
    return words.subList(startIdx, endIdx).joinToString(" ")
}

@Composable
private fun DualVoiceTogglePill(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (enabled) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        contentColor = if (enabled) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.RecordVoiceOver,
                contentDescription = "2-Voice",
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = "2-Voice",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (enabled) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun EngineBadgePill(
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun CircularTransportButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    enabled: Boolean,
    size: Dp,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.88f else 1f,
        animationSpec = M3Motion.spatialFast(),
        label = "transportPressBounce",
    )
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(
            alpha = if (enabled) 1f else 0.45f,
        ),
        contentColor = MaterialTheme.colorScheme.onSurface.copy(
            alpha = if (enabled) 1f else 0.4f,
        ),
        modifier = Modifier
            .scale(scale)
            .size(size),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(if (size >= 44.dp) 24.dp else 20.dp),
            )
        }
    }
}

@Composable
private fun ListenUtilityPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String?,
    onClick: () -> Unit,
    contentDescription: String? = label,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (label != null) 12.dp else 11.dp,
                vertical = 7.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(16.dp),
            )
            if (label != null) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TtsSettingsCardContent(
    ttsPrefs: TtsPreferences?,
    ttsState: com.wxn.reader.service.TtsState,
    geminiModelCapacity: Map<String, GeminiModelCapacity>,
    speed: Float,
    playTimes: Float,
    language: LanguageInfo?,
    autoMinimizeFixedPages: Boolean = true,
    onAutoMinimizeFixedPagesChanged: (Boolean) -> Unit = {},
    activeChapterOfflineState: OfflineChapterDownloadState,
    onDownloadChapterClick: () -> Unit,
    onEngineSelect: (TTSEngineType) -> Unit,
    onGeminiModelSelect: (String) -> Unit,
    onPlayerButtonStyleChange: (PlayerButtonStyle) -> Unit,
    onHighlightStyleChange: (TtsHighlightStyle) -> Unit,
    onAutoScrollChange: (Boolean) -> Unit,
    onHighlightSyncOffsetChange: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onPlayTimeChange: (Float) -> Unit,
    onOpenVoicePicker: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onOpenOfflineModels: () -> Unit,
    onOpenAllAudioSettings: () -> Unit,
    onBack: () -> Unit,
) {
    val activeEngine = ttsPrefs?.ttsEngineType ?: TTSEngineType.EDGE_TTS

    var speedPreview by remember(speed) { mutableFloatStateOf(speed) }
    val displaySpeed = (round(speedPreview * 100) / 100f)
        .coerceIn(TtsNavigator.TTS_MIN_SPEED, TtsNavigator.TTS_MAX_SPEED)

    Column(
        modifier = Modifier.fillMaxWidth(),
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.close),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Text(
                text = stringResource(R.string.tts_settings_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // Download Chapter pill in Listen Quick Settings
            OfflineChapterQuickPill(
                state = activeChapterOfflineState,
                onClick = onDownloadChapterClick,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Compact borderless shape-morphing Engine / Voice quick-switch strip
        val engineEntries = listOf(
            TTSEngineType.GEMINI to "Gemini",
            TTSEngineType.EDGE_TTS to "Edge",
            TTSEngineType.OFFLINE_NEURAL_AI to "Offline AI",
            TTSEngineType.SYSTEM to "System",
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            engineEntries.forEach { (engine, label) ->
                val selected = activeEngine == engine
                val cornerRadius by animateDpAsState(
                    targetValue = if (selected) 12.dp else 20.dp,
                    animationSpec = M3Motion.spatialFast(),
                    label = "engineMorph",
                )
                Surface(
                    onClick = { onEngineSelect(engine) },
                    shape = RoundedCornerShape(cornerRadius),
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    contentColor = if (selected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        if (activeEngine == TTSEngineType.GEMINI) {
            Spacer(modifier = Modifier.height(8.dp))
            val selectedModel = ttsPrefs?.geminiModel ?: TtsPreferences.DEFAULT_GEMINI_MODEL
            val liveModel = if (ttsState.ttsPlayerStatus != TtsPlaybackStatus.IDLE && ttsState.activeGeminiModel.isNotBlank()) {
                ttsState.activeGeminiModel
            } else {
                selectedModel
            }
            val modelEntries = listOf(
                GeminiTtsClient.MODEL_FLASH_LITE to "Flash-Lite",
                GeminiTtsClient.MODEL_FLASH to "Flash",
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.tts_gemini_model_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Live: ${GeminiTtsClient.shortModelLabel(liveModel)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    modelEntries.forEach { (modelId, label) ->
                        val cap = geminiModelCapacity[modelId]
                        val dotColor = when {
                            cap == null -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            cap.readyKeyCount > 0 -> Color(0xFF2E7D32)
                            cap.isCooling -> Color(0xFFF57C00)
                            else -> MaterialTheme.colorScheme.error
                        }
                        val isSelectedModel = selectedModel == modelId || liveModel == modelId
                        val modelCorner by animateDpAsState(
                            targetValue = if (isSelectedModel) 12.dp else 20.dp,
                            animationSpec = M3Motion.spatialFast(),
                            label = "geminiModelMorph",
                        )
                        Surface(
                            onClick = { onGeminiModelSelect(modelId) },
                            shape = RoundedCornerShape(modelCorner),
                            color = if (isSelectedModel) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            contentColor = if (isSelectedModel) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .background(dotColor, CircleShape),
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelectedModel) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        } else if (activeEngine == TTSEngineType.OFFLINE_NEURAL_AI) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                onClick = onOpenOfflineModels,
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.tts_manage_offline_models),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        fontWeight = FontWeight.Medium,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Compact active Voice / Language quick-switch pill
        val voiceTitle = when (activeEngine) {
            TTSEngineType.GEMINI -> TtsVoiceCatalog.findGeminiVoice(ttsPrefs?.geminiVoice).displayName
            TTSEngineType.EDGE_TTS -> TtsVoiceCatalog.findEdgeVoice(ttsPrefs?.edgeVoice).displayName
            TTSEngineType.OFFLINE_NEURAL_AI -> ttsPrefs?.selectedTTSModel?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.tts_no_offline_model_selected)
            else -> language?.displayName ?: stringResource(R.string.tts_engine_system)
        }
        val voiceSubtitle = when (activeEngine) {
            TTSEngineType.GEMINI -> TtsVoiceCatalog.findGeminiVoice(ttsPrefs?.geminiVoice).styleHint
            TTSEngineType.EDGE_TTS -> TtsVoiceCatalog.findEdgeVoice(ttsPrefs?.edgeVoice).regionLabel
            TTSEngineType.OFFLINE_NEURAL_AI -> "Speaker ${(ttsPrefs?.selectedSpeaker ?: 0) + 1} · On-Device"
            else -> stringResource(R.string.language)
        }
        Surface(
            onClick = {
                if (activeEngine != TTSEngineType.SYSTEM) {
                    onOpenVoicePicker()
                } else {
                    onOpenLanguagePicker()
                }
            },
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = if (activeEngine == TTSEngineType.SYSTEM || activeEngine == TTSEngineType.OFFLINE_NEURAL_AI) {
                        Icons.Rounded.Language
                    } else {
                        Icons.Rounded.RecordVoiceOver
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "$voiceTitle · $voiceSubtitle",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Speed control (shared across all 3 engines)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.speed_x, displaySpeed.format(2)),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Slider(
                    value = speedPreview,
                    onValueChange = { speedPreview = it },
                    onValueChangeFinished = {
                        val committed = (round(speedPreview * 100) / 100f)
                            .coerceIn(TtsNavigator.TTS_MIN_SPEED, TtsNavigator.TTS_MAX_SPEED)
                        speedPreview = committed
                        onSpeedChange(committed)
                    },
                    valueRange = TtsNavigator.TTS_MIN_SPEED..TtsNavigator.TTS_MAX_SPEED,
                    thumbSize = 18.dp,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    listOf(0.8f, 1.0f, 1.25f, 1.5f).forEach { preset ->
                        val selected = abs(displaySpeed - preset) < 0.03f
                        val presetCorner by animateDpAsState(
                            targetValue = if (selected) 12.dp else 18.dp,
                            animationSpec = M3Motion.spatialFast(),
                            label = "speedPresetMorph",
                        )
                        Surface(
                            onClick = {
                                speedPreview = preset
                                onSpeedChange(preset)
                            },
                            shape = RoundedCornerShape(presetCorner),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            contentColor = if (selected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${formatSpeedCompact(preset)}x",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            // Highlight Sync Offset slider (-2.0s to +2.0s)
            val savedOffset = ttsPrefs?.highlightSyncOffsetSec ?: 0.0f
            var syncOffsetPreview by remember(savedOffset) { mutableFloatStateOf(savedOffset) }
            val displayOffset = round(syncOffsetPreview * 10f) / 10f
            val offsetLabel = when {
                displayOffset > 0.05f -> "+${String.format(java.util.Locale.US, "%.1fs", displayOffset)}"
                displayOffset < -0.05f -> String.format(java.util.Locale.US, "%.1fs", displayOffset)
                else -> "0.0s"
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.tts_sync_offset_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = offsetLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Slider(
                    value = syncOffsetPreview,
                    onValueChange = { syncOffsetPreview = it },
                    onValueChangeFinished = { onHighlightSyncOffsetChange(syncOffsetPreview) },
                    valueRange = -2.0f..2.0f,
                    steps = 39,
                )
            }

            // Auto-Scroll with Narration toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.tts_auto_scroll_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.tts_auto_scroll_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = ttsPrefs?.autoScrollWithNarration ?: true,
                    onCheckedChange = onAutoScrollChange,
                )
            }

            // Auto-Minimize on Fixed Pages toggle (paginated EPUB & Original PDF)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.tts_auto_minimize_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.tts_auto_minimize_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = autoMinimizeFixedPages,
                    onCheckedChange = onAutoMinimizeFixedPagesChanged,
                )
            }

            // Sleep Timer control
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(
                        R.string.tts_set_times,
                        if (playTimes > 0) playTimes.fmtToTime() else stringResource(R.string.tts_time_unlimit),
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(
                    value = playTimes,
                    onValueChange = onPlayTimeChange,
                    valueRange = TtsNavigator.TTS_PLAY_MIN_TIMES..TtsNavigator.TTS_PLAY_MAX_TIMES,
                    steps = 7,
                    thumbSize = 18.dp,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // 4 Spoken-Text Highlight Styles quick toggle (revealed on expand)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.tts_highlight_style_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val activeHighlight = ttsPrefs?.highlightStyle ?: TtsHighlightStyle.EXPRESSIVE_TYPE
                val highlightEntries = listOf(
                    TtsHighlightStyle.EXPRESSIVE_TYPE to stringResource(R.string.tts_highlight_expressive_type),
                    TtsHighlightStyle.FOCUS_DIMMING to stringResource(R.string.tts_highlight_focus_dimming),
                    TtsHighlightStyle.SOFT_TONAL_PILL to stringResource(R.string.tts_highlight_soft_pill),
                    TtsHighlightStyle.LEFT_ACCENT_BAR to stringResource(R.string.tts_highlight_left_bar),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    highlightEntries.forEach { (style, label) ->
                        val selected = activeHighlight == style
                        val chipCorner by animateDpAsState(
                            targetValue = if (selected) 12.dp else 20.dp,
                            animationSpec = M3Motion.spatialFast(),
                            label = "highlightStyleMorph",
                        )
                        Surface(
                            onClick = { onHighlightStyleChange(style) },
                            shape = RoundedCornerShape(chipCorner),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            contentColor = if (selected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            // Player Layout toggle (Classic Centered vs Expressive Asymmetric / Serafina)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.tts_player_layout_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val activeLayout = ttsPrefs?.playerButtonStyle ?: PlayerButtonStyle.CLASSIC_CENTERED
                val layoutEntries = listOf(
                    PlayerButtonStyle.CLASSIC_CENTERED to stringResource(R.string.tts_player_layout_classic),
                    PlayerButtonStyle.EXPRESSIVE_ASYMMETRIC to stringResource(R.string.tts_player_layout_asymmetric),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    layoutEntries.forEach { (style, label) ->
                        val selected = activeLayout == style
                        val layoutCorner by animateDpAsState(
                            targetValue = if (selected) 12.dp else 20.dp,
                            animationSpec = M3Motion.spatialFast(),
                            label = "layoutMorph",
                        )
                        Surface(
                            onClick = { onPlayerButtonStyleChange(style) },
                            shape = RoundedCornerShape(layoutCorner),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            contentColor = if (selected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }

            // All Audio Settings shortcut
            Surface(
                onClick = onOpenAllAudioSettings,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.tts_all_audio_settings),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun OfflineChapterQuickPill(
    state: OfflineChapterDownloadState,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = when (state) {
            is OfflineChapterDownloadState.Downloaded -> MaterialTheme.colorScheme.primaryContainer
            is OfflineChapterDownloadState.Failed -> MaterialTheme.colorScheme.errorContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHighest
        },
        contentColor = when (state) {
            is OfflineChapterDownloadState.Downloaded -> MaterialTheme.colorScheme.onPrimaryContainer
            is OfflineChapterDownloadState.Failed -> MaterialTheme.colorScheme.onErrorContainer
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 220.dp)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            when (state) {
                is OfflineChapterDownloadState.Queued -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                    )
                    Text(
                        text = stringResource(R.string.tts_downloading_chapter_pct, 0),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                }
                is OfflineChapterDownloadState.Downloading -> {
                    CircularProgressIndicator(
                        progress = { state.progress.coerceIn(0f, 1f) },
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                    )
                    val etaSuffix = state.etaSeconds?.takeIf { it > 0L }?.let { eta ->
                        val mins = eta / 60L
                        val secs = eta % 60L
                        if (mins > 0L) " · ~${mins}m ${secs}s" else " · ~${secs}s"
                    }.orEmpty()
                    Text(
                        text = stringResource(R.string.tts_downloading_chapter_pct, (state.progress * 100f).toInt().coerceIn(0, 100)) + etaSuffix,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                }
                is OfflineChapterDownloadState.Partial -> {
                    CircularProgressIndicator(
                        progress = { state.progress.coerceIn(0.05f, 0.99f) },
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 1.8.dp,
                    )
                    Text(
                        text = "${(state.progress * 100f).toInt().coerceIn(1, 99)}% cached",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                }
                is OfflineChapterDownloadState.Downloaded -> {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(
                            R.string.tts_chapter_offline_ready_size,
                            formatOfflineBytesCompact(state.sizeBytes),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                }
                is OfflineChapterDownloadState.Failed -> {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(
                            R.string.tts_download_failed_retry,
                            state.errorMessage.take(28),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                else -> {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(R.string.tts_download_chapter),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun TtsPickerRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun VoicePickerCardContent(
    activeEngine: TTSEngineType,
    geminiVoices: List<com.wxn.reader.util.tts.GeminiVoiceOption>,
    selectedGeminiVoice: String,
    selectedEdgeVoice: String,
    localTtsModels: List<TTSModelData> = emptyList(),
    selectedOfflineModel: String = "",
    selectedOfflineSpeaker: Int = 0,
    playingPreviewVoiceId: String?,
    loadingPreviewVoiceId: String?,
    previewError: String?,
    availablePreviewKeys: Set<String> = emptySet(),
    downloadedVoiceTags: Set<String> = emptySet(),
    onDismissPreviewError: () -> Unit,
    onToggleGeminiPreview: (com.wxn.reader.util.tts.GeminiVoiceOption) -> Unit,
    onToggleEdgePreview: (com.wxn.reader.util.tts.EdgeVoiceOption) -> Unit,
    onToggleOfflinePreview: (String, Int) -> Unit = { _, _ -> },
    onSelectGeminiVoice: (String) -> Unit,
    onSelectEdgeVoice: (String) -> Unit,
    onSelectOfflineModel: (TTSModelData) -> Unit = {},
    onSelectOfflineSpeaker: (Int) -> Unit = {},
    onOpenOfflineModels: () -> Unit = {},
    onBack: () -> Unit,
) {
    val maxPickerHeight = (LocalConfiguration.current.screenHeightDp * 0.62f).dp.coerceIn(280.dp, 480.dp)
    var edgeFilter by remember { mutableStateOf("All") }
    var geminiGenderFilter by remember { mutableStateOf("All") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxPickerHeight)
            .padding(vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.close),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Text(
                text = when (activeEngine) {
                    TTSEngineType.GEMINI -> stringResource(R.string.tts_gemini_voice_label)
                    TTSEngineType.OFFLINE_NEURAL_AI -> stringResource(R.string.tts_engine_offline_ai)
                    else -> stringResource(R.string.tts_edge_voice_label)
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )

            Spacer(modifier = Modifier.size(36.dp))
        }

        if (activeEngine == TTSEngineType.GEMINI) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                listOf(
                    "All" to stringResource(R.string.tts_voice_filter_all),
                    "Female" to stringResource(R.string.tts_voice_filter_female),
                    "Male" to stringResource(R.string.tts_voice_filter_male),
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = geminiGenderFilter == key,
                        onClick = { geminiGenderFilter = key },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                            )
                        },
                    )
                }
            }
        } else if (activeEngine == TTSEngineType.EDGE_TTS) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                listOf("All", "English", "India / Hindi").forEach { filter ->
                    FilterChip(
                        selected = edgeFilter == filter,
                        onClick = { edgeFilter = filter },
                        label = {
                            Text(
                                text = filter,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                            )
                        },
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (!previewError.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = previewError,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onDismissPreviewError,
                        modifier = Modifier.size(22.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.close),
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (activeEngine == TTSEngineType.GEMINI) {
                val filteredGemini = if (geminiGenderFilter == "All") {
                    geminiVoices
                } else {
                    geminiVoices.filter { it.gender.equals(geminiGenderFilter, ignoreCase = true) }
                }
                items(filteredGemini, key = { it.id }) { voice ->
                    val isSelected = selectedGeminiVoice == voice.id
                    val previewKey = "gemini:${voice.id}"
                    val hasSample = availablePreviewKeys.contains(
                        TtsVoicePreviewPlayer.clipKey(TTSEngineType.GEMINI, voice.id)
                    )
                    val isDownloaded = downloadedVoiceTags.contains("GEMINI:${voice.id}")
                    val subtitle = buildString {
                        if (voice.gender != "Neutral") {
                            append(voice.gender).append(" · ")
                        }
                        if (voice.languageCode != "en-US") {
                            append(voice.languageCode).append(" · ")
                        }
                        append(voice.styleHint)
                        append(" · ")
                        append(
                            if (hasSample) {
                                stringResource(R.string.tts_preview_from_your_book)
                            } else {
                                stringResource(R.string.tts_preview_no_sample_yet)
                            }
                        )
                    }
                    VoiceOptionRow(
                        title = voice.displayName,
                        subtitle = subtitle,
                        badge = if (isDownloaded) "✓ Downloaded" else null,
                        selected = isSelected,
                        isPlayingPreview = playingPreviewVoiceId == previewKey,
                        isLoadingPreview = loadingPreviewVoiceId == previewKey,
                        hasSampleClip = hasSample,
                        onTogglePreview = if (hasSample) ({ onToggleGeminiPreview(voice) }) else null,
                        onClick = { onSelectGeminiVoice(voice.id) },
                    )
                }
            } else if (activeEngine == TTSEngineType.OFFLINE_NEURAL_AI) {
                if (localTtsModels.isEmpty()) {
                    item {
                        Surface(
                            onClick = onOpenOfflineModels,
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.tts_no_offline_model_downloaded),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = stringResource(R.string.tts_manage_offline_models),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                } else {
                    items(localTtsModels, key = { it.name }) { model ->
                        val isModelSelected = selectedOfflineModel == model.name
                        val spkId = if (isModelSelected) selectedOfflineSpeaker else 0
                        val voiceKey = "${model.name}_spk$spkId"
                        val hasSample = availablePreviewKeys.contains(
                            TtsVoicePreviewPlayer.clipKey(TTSEngineType.OFFLINE_NEURAL_AI, voiceKey)
                        )
                        val isDownloaded = downloadedVoiceTags.contains("OFFLINE_NEURAL_AI:$voiceKey")
                        VoiceOptionRow(
                            title = model.name,
                            subtitle = "${model.locale} · ${model.speakers_num} voice(s) · " + if (hasSample) {
                                stringResource(R.string.tts_preview_from_your_book)
                            } else {
                                stringResource(R.string.tts_preview_no_sample_yet)
                            },
                            badge = if (isDownloaded) "✓ Downloaded" else "On-Device",
                            selected = isModelSelected,
                            isPlayingPreview = playingPreviewVoiceId == "offline:$voiceKey",
                            isLoadingPreview = loadingPreviewVoiceId == "offline:$voiceKey",
                            hasSampleClip = hasSample,
                            onTogglePreview = if (hasSample) ({ onToggleOfflinePreview(model.name, spkId) }) else null,
                            onClick = { onSelectOfflineModel(model) },
                        )
                    }
                    val activeModelData = localTtsModels.firstOrNull { it.name == selectedOfflineModel }
                    if (activeModelData != null && activeModelData.speakers.size > 1) {
                        items(activeModelData.speakers, key = { "spk_${activeModelData.name}_${it.index}" }) { spk ->
                            val voiceKey = "${activeModelData.name}_spk${spk.index}"
                            val hasSample = availablePreviewKeys.contains(
                                TtsVoicePreviewPlayer.clipKey(TTSEngineType.OFFLINE_NEURAL_AI, voiceKey)
                            )
                            val isDownloaded = downloadedVoiceTags.contains("OFFLINE_NEURAL_AI:$voiceKey")
                            VoiceOptionRow(
                                title = spk.name.ifBlank { "Speaker ${spk.index + 1}" },
                                subtitle = "${activeModelData.name} · " + if (hasSample) {
                                    stringResource(R.string.tts_preview_from_your_book)
                                } else {
                                    stringResource(R.string.tts_preview_no_sample_yet)
                                },
                                badge = if (isDownloaded) "✓ Downloaded" else null,
                                selected = selectedOfflineSpeaker == spk.index,
                                isPlayingPreview = playingPreviewVoiceId == "offline:$voiceKey",
                                isLoadingPreview = loadingPreviewVoiceId == "offline:$voiceKey",
                                hasSampleClip = hasSample,
                                onTogglePreview = if (hasSample) ({ onToggleOfflinePreview(activeModelData.name, spk.index) }) else null,
                                onClick = { onSelectOfflineSpeaker(spk.index) },
                            )
                        }
                    }
                    item {
                        TextButton(
                            onClick = onOpenOfflineModels,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.tts_manage_offline_models))
                        }
                    }
                }
            } else {
                val filtered = when (edgeFilter) {
                    "English" -> TtsVoiceCatalog.edgeVoices.filter { it.locale.startsWith("en-") }
                    "India / Hindi" -> TtsVoiceCatalog.edgeVoices.filter {
                        it.locale.endsWith("-IN") || it.locale.startsWith("hi-")
                    }
                    else -> TtsVoiceCatalog.edgeVoices
                }
                items(filtered, key = { it.shortName }) { voice ->
                    val isSelected = selectedEdgeVoice == voice.shortName
                    val previewKey = "edge:${voice.shortName}"
                    val hasSample = availablePreviewKeys.contains(
                        TtsVoicePreviewPlayer.clipKey(TTSEngineType.EDGE_TTS, voice.shortName)
                    )
                    val isDownloaded = downloadedVoiceTags.contains("EDGE_TTS:${voice.shortName}")
                    val isMultilingual = TtsVoiceCatalog.isMultilingualEdgeVoice(voice.shortName)
                    val badge = when {
                        isDownloaded -> "✓ Downloaded"
                        isMultilingual -> "Multilingual · EN/HI"
                        else -> null
                    }
                    VoiceOptionRow(
                        title = voice.displayName,
                        subtitle = "${voice.regionLabel} · ${voice.gender} · " + if (hasSample) {
                            stringResource(R.string.tts_preview_from_your_book)
                        } else {
                            stringResource(R.string.tts_preview_no_sample_yet)
                        },
                        badge = badge,
                        selected = isSelected,
                        isPlayingPreview = playingPreviewVoiceId == previewKey,
                        isLoadingPreview = loadingPreviewVoiceId == previewKey,
                        hasSampleClip = hasSample,
                        onTogglePreview = if (hasSample) ({ onToggleEdgePreview(voice) }) else null,
                        onClick = { onSelectEdgeVoice(voice.shortName) },
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceOptionRow(
    title: String,
    subtitle: String,
    badge: String? = null,
    selected: Boolean,
    isPlayingPreview: Boolean = false,
    isLoadingPreview: Boolean = false,
    hasSampleClip: Boolean = false,
    onTogglePreview: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (!badge.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onTogglePreview != null && hasSampleClip) {
                    Surface(
                        onClick = onTogglePreview,
                        shape = CircleShape,
                        color = if (isPlayingPreview) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        contentColor = if (isPlayingPreview) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            when {
                                isLoadingPreview -> CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp),
                                )
                                isPlayingPreview -> Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = stringResource(R.string.tts_voice_stop_preview_cd),
                                    modifier = Modifier.size(16.dp),
                                )
                                else -> Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(R.string.tts_voice_preview_cd),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SystemLanguagePickerCardContent(
    languages: List<LanguageInfo>,
    currentLanguage: LanguageInfo?,
    onLanguageChange: (LanguageInfo) -> Unit,
    onBack: () -> Unit,
) {
    val maxPickerHeight = (LocalConfiguration.current.screenHeightDp * 0.58f).dp.coerceIn(260.dp, 460.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxPickerHeight)
            .padding(vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.close),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Text(
                text = stringResource(R.string.language),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )

            Spacer(modifier = Modifier.size(36.dp))
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (languages.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.tts_system_offline_badge),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(languages, key = { it.code + it.displayName }) { lang ->
                    val isSelected = lang.code == currentLanguage?.code
                    VoiceOptionRow(
                        title = lang.displayName,
                        subtitle = lang.code.uppercase(),
                        selected = isSelected,
                        onClick = {
                            onLanguageChange(lang)
                            onBack()
                        },
                    )
                }
            }
        }
    }
}

private fun formatChapterTimestamp(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
    }
}
