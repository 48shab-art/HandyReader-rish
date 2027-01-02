package com.wxn.reader.presentation.bookReader.components

import androidx.compose.foundation.layout.ime
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import android.content.Context
import android.content.res.Configuration
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ripple
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wxn.reader.BuildConfig
import com.wxn.reader.data.source.local.PlayerStylePref
import com.wxn.reader.data.source.local.UiLabPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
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
import com.wxn.reader.presentation.mainReader.TtsPlayerDockStage
import com.wxn.reader.ui.theme.ExpressiveLoadingIndicator
import com.wxn.reader.ui.theme.LocalAmoledBlack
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
import kotlin.math.sin
import kotlin.math.round

internal data class TintedPlayerSurfaces(
    val dockOuter: Color,
    val dockTile: Color,
    val popoverOuter: Color,
    val popoverCard: Color,
    val sheetOuter: Color,
    val bentoCard: Color,
    val idlePill: Color,
)

@Composable
internal fun rememberTintedSurfaceTokens(): TintedPlayerSurfaces {
    val cs = MaterialTheme.colorScheme
    val isLight = cs.surface.luminance() > 0.5f
    return remember(cs, isLight) {
        if (isLight) {
            TintedPlayerSurfaces(
                dockOuter = lerp(cs.surfaceContainerHighest, cs.primaryContainer, 0.28f),
                dockTile = lerp(cs.surfaceContainerLow, cs.primaryContainer, 0.14f),
                popoverOuter = lerp(cs.surfaceContainerHighest, cs.primaryContainer, 0.20f),
                popoverCard = lerp(cs.surfaceContainerLow, cs.primaryContainer, 0.14f),
                sheetOuter = lerp(cs.surfaceContainerHighest, cs.primaryContainer, 0.18f),
                bentoCard = lerp(cs.surfaceContainerLow, cs.primaryContainer, 0.14f),
                idlePill = lerp(cs.secondaryContainer, cs.primaryContainer, 0.28f),
            )
        } else {
            TintedPlayerSurfaces(
                dockOuter = lerp(cs.surfaceContainerLow, cs.background, 0.35f),
                dockTile = lerp(cs.surfaceContainerHighest, cs.primaryContainer, 0.16f),
                popoverOuter = lerp(cs.surfaceContainerLow, cs.background, 0.28f),
                popoverCard = lerp(cs.surfaceContainerHigh, cs.primaryContainer, 0.14f),
                sheetOuter = lerp(cs.surfaceContainerLow, cs.background, 0.24f),
                bentoCard = lerp(cs.surfaceContainerHigh, cs.primaryContainer, 0.12f),
                idlePill = lerp(cs.secondaryContainer, cs.primaryContainer, 0.24f),
            )
        }
    }
}

private fun hueAndSaturationOf(color: Color): Pair<Float, Float> {
    val r = color.red
    val g = color.green
    val b = color.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    if (delta < 0.0001f || max < 0.0001f) return 0f to 0f
    val sat = delta / max
    val rawHue = when (max) {
        r -> 60f * (((g - b) / delta) % 6f)
        g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }
    val hue = if (rawHue < 0f) rawHue + 360f else rawHue
    return hue to sat
}

private fun hasDistinctAccentHue(a: Color, b: Color): Boolean {
    val (hA, sA) = hueAndSaturationOf(a)
    val (hB, sB) = hueAndSaturationOf(b)
    if (sA < 0.12f || sB < 0.12f) return false
    val diff = abs(hA - hB)
    val circularDiff = minOf(diff, 360f - diff)
    return circularDiff >= 20f
}

@Composable
private fun rememberDebouncedLoading(
    rawLoading: Boolean,
    delayMs: Long = 280L,
): Boolean {
    var debounced by remember { mutableStateOf(false) }
    LaunchedEffect(rawLoading) {
        if (rawLoading) {
            delay(delayMs)
            debounced = true
        } else {
            debounced = false
        }
    }
    return debounced
}

private data class StagedLoadingStatus(
    val message: String,
    val showPlayOfflineChip: Boolean,
)

@Composable
private fun rememberStagedLoadingStatus(
    rawLoading: Boolean,
    activeEngine: TTSEngineType,
): StagedLoadingStatus? {
    var stage by remember { mutableIntStateOf(0) }
    LaunchedEffect(rawLoading, activeEngine) {
        if (!rawLoading) {
            stage = 0
            return@LaunchedEffect
        }
        stage = 1
        delay(3500L)
        stage = 2
        delay(5500L)
        stage = 3
    }
    if (!rawLoading || stage == 0) return null
    val isCloud = activeEngine == TTSEngineType.EDGE_TTS || activeEngine == TTSEngineType.GEMINI
    return when (stage) {
        1 -> StagedLoadingStatus(
            message = when (activeEngine) {
                TTSEngineType.EDGE_TTS -> "Connecting to Microsoft Voice…"
                TTSEngineType.GEMINI -> "Generating Gemini voice…"
                else -> "Preparing offline voice…"
            },
            showPlayOfflineChip = false,
        )
        2 -> StagedLoadingStatus(
            message = "Preparing audio (takes a few seconds)…",
            showPlayOfflineChip = false,
        )
        else -> StagedLoadingStatus(
            message = if (isCloud) "Slow connection — still loading…" else "Still preparing audio…",
            showPlayOfflineChip = isCloud,
        )
    }
}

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
    dockStage: TtsPlayerDockStage = if (isMinimized) TtsPlayerDockStage.MINI_PILL else TtsPlayerDockStage.FULL,
    onDockStageChange: ((TtsPlayerDockStage) -> Unit)? = null,
    autoMinimizeFixedPages: Boolean = true,
    onAutoMinimizeFixedPagesChanged: ((Boolean) -> Unit)? = null,
    epubOverlapCaption: String? = null,
) {
    val ttsPrefs by viewModel.ttsPrefs.collectAsStateWithLifecycle()
    val ttsPanelStatus by viewModel.ttsPanelStatus.collectAsStateWithLifecycle()
    val ttsStateState = viewModel.ttsState.collectAsStateWithLifecycle()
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
            viewModel.clearStaleApiKeyBannerIfKeyPresent()
            viewModel.refreshGeminiVoices()
        }
    }
    val lifecycleOwnerForBanner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwnerForBanner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                viewModel.clearStaleApiKeyBannerIfKeyPresent()
            }
        }
        lifecycleOwnerForBanner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwnerForBanner.lifecycle.removeObserver(observer) }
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
    val isDownloadsPaused by viewModel.isDownloadsPaused.collectAsStateWithLifecycle()
    val scopedStatuses by remember(currentBook?.id) {
        viewModel.observeScopedOfflineChapterStatuses()
    }.collectAsStateWithLifecycle(initialValue = emptyMap())
    val downloadedVoiceTags by remember(currentBook?.id) {
        viewModel.observeDownloadedVoiceTags()
    }.collectAsStateWithLifecycle(initialValue = emptySet())
    val activeChapterIdx by remember(curChapterIndex) {
        derivedStateOf {
            val s = ttsStateState.value
            if (s.speakingSentences.isNotEmpty()) s.currentChapterIndex else curChapterIndex
        }
    }
    val activeScopedStatus = scopedStatuses[activeChapterIdx] ?: ScopedChapterDownloadStatus()
    val activeChapterTitle by remember(activeChapterIdx) {
        derivedStateOf {
            ttsStateState.value.chapterTitle.ifBlank { viewModel.getChapterName(activeChapterIdx) }
        }
    }
    val needSystemLanguages = ttsPanelStatus == TtsPlayerPanelStatus.PanelShowLanguageSelect
    val supportedLangCount by remember {
        derivedStateOf { ttsStateState.value.supportedLanguages.size }
    }
    val supportedSystemLanguages = remember(needSystemLanguages, language, supportedLangCount) {
        if (needSystemLanguages) viewModel.getSupportedLanguages() else emptyList()
    }
    val ttsStateProvider: () -> com.wxn.reader.service.TtsState = remember(ttsStateState) {
        { ttsStateState.value }
    }

    TtsPlayerContent(
        bottomClearance = bottomClearance,
        pageBackgroundColor = pageBackgroundColor,
        ttsPlayStatus = ttsPlayStatus,
        speed = speed,
        playTimes = playTimes,
        language = language,
        ttsPrefs = ttsPrefs,
        ttsPanelStatus = ttsPanelStatus,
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
        isDownloadsPaused = isDownloadsPaused,
        downloadedVoiceTags = downloadedVoiceTags,
        supportedSystemLanguages = supportedSystemLanguages,
        isMinimized = isMinimized,
        onToggleMinimize = onToggleMinimize,
        dockStage = dockStage,
        onDockStageChange = onDockStageChange,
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
        onPlayOffline = { viewModel.playOfflineRescue() },
        onRetryPlay = { viewModel.retryTtsPlay() },
        onLoadOfflineModels = { viewModel.loadLocalTtsModels() },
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
        onSaveGeminiApiKey = { viewModel.updateGeminiApiKey(it) },
        onPlayerButtonStyleChange = { viewModel.updatePlayerButtonStyle(it) },
        onHighlightStyleChange = { viewModel.updateTtsHighlightStyle(it) },
        onLiveWordHighlightChange = { viewModel.updateLiveWordHighlightEnabled(it) },
        onAutoScrollChange = { viewModel.setAutoScrollWithNarration(it) },
        onHighlightSyncOffsetChange = { viewModel.setHighlightSyncOffsetSec(it) },
        onDownloadChapter = { mode -> viewModel.downloadOfflineChapter(activeChapterIdx, mode) },
        onPauseChapterDownload = { viewModel.pauseAllOfflineChapterDownloads() },
        onResumeChapterDownload = { viewModel.resumeAllOfflineChapterDownloads() },
        onCancelChapterDownload = { viewModel.cancelOfflineChapterDownload(activeChapterIdx) },
        onDeleteChapter = { viewModel.deleteOfflineChapter(activeChapterIdx) },
        ttsStateProvider = ttsStateProvider,
    )
}

private data class TtsPlayerUiSnapshot(
    val bookId: Long,
    val currentChapterIndex: Int,
    val currentChunkIndex: Int,
    val chapterTitle: String,
    val ttsPlayerStatus: TtsPlaybackStatus,
    val activeEngineType: Int,
    val activeGeminiModel: String,
    val geminiVoice: String,
    val edgeVoice: String,
    val engineModel: String,
    val modelSpeaker: Int,
    val languageTag: String,
    val totalSentences: Int,
    val hasChapterDuration: Boolean,
    val isBuffering: Boolean,
    val canSkipPrev: Boolean,
    val canSkipNext: Boolean,
    val nonBlockingNotice: String?,
    val isDailyGeminiLimitReached: Boolean,
    val playingSavedVoiceLabel: String?,
    val activeTargetVoiceLabel: String?,
)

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
    ttsState: com.wxn.reader.service.TtsState = com.wxn.reader.service.TtsState(),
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
    isDownloadsPaused: Boolean = false,
    downloadedVoiceTags: Set<String>,
    supportedSystemLanguages: List<LanguageInfo>,
    isMinimized: Boolean = false,
    onToggleMinimize: ((Boolean) -> Unit)? = null,
    dockStage: TtsPlayerDockStage = if (isMinimized) TtsPlayerDockStage.MINI_PILL else TtsPlayerDockStage.FULL,
    onDockStageChange: ((TtsPlayerDockStage) -> Unit)? = null,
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
    onPlayOffline: () -> Unit = {},
    onRetryPlay: () -> Unit = {},
    onLoadOfflineModels: () -> Unit = {},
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
    onSaveGeminiApiKey: (String) -> Unit = {},
    onPlayerButtonStyleChange: (PlayerButtonStyle) -> Unit,
    onHighlightStyleChange: (TtsHighlightStyle) -> Unit,
    onLiveWordHighlightChange: (Boolean) -> Unit = {},
    onAutoScrollChange: (Boolean) -> Unit,
    onHighlightSyncOffsetChange: (Float) -> Unit,
    onDownloadChapter: (OfflineTtsMode) -> Unit,
    onPauseChapterDownload: () -> Unit = {},
    onResumeChapterDownload: () -> Unit = {},
    onCancelChapterDownload: () -> Unit,
    onDeleteChapter: () -> Unit,
    ttsStateProvider: (() -> com.wxn.reader.service.TtsState)? = null,
) {
    val activeChapterOfflineState = activeScopedStatus.activeState

    var showDownloadQualityDialog by remember { mutableStateOf(false) }
    var showDeleteOfflineDialog by remember { mutableStateOf(false) }

    val isVisible = ttsPanelStatus != TtsPlayerPanelStatus.PanelClose
    var isMounted by remember { mutableStateOf(isVisible) }
    val progress = remember { Animatable(0f) }

    val ttsImeDensity = LocalDensity.current
    val ttsIsImeVisible = WindowInsets.ime.getBottom(ttsImeDensity) > 0
    val ttsFocusManager = LocalFocusManager.current
    val ttsKeyboardController = LocalSoftwareKeyboardController.current
    val ttsHostView = LocalView.current

    BackHandler(enabled = ttsPanelStatus.value > TtsPlayerPanelStatus.PanelShowPlayer.value) {
        if (ttsIsImeVisible || com.wxn.reader.util.ImeUtil.isImeCurrentlyVisible(ttsHostView)) {
            ttsFocusManager.clearFocus(force = true)
            ttsKeyboardController?.hide()
            com.wxn.reader.util.ImeUtil.hideKeyboard(ttsHostView)
            return@BackHandler
        }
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
                animationSpec = M3Motion.spatialDefault(),
            )
        } else if (isMounted) {
            progress.animateTo(
                targetValue = 0f,
                animationSpec = M3Motion.spatialFast(),
            )
            isMounted = false
        }
    }

    if (!isMounted) return

    val density = LocalDensity.current
    val liftDistancePx = with(density) { 48.dp.toPx() }
    val animatedBottomPadding by animateDpAsState(
        targetValue = bottomClearance,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "ttsCardBottomClearance",
    )

    val latestTtsState = rememberUpdatedState(ttsState)
    val readTtsState: () -> com.wxn.reader.service.TtsState = remember(ttsStateProvider) {
        ttsStateProvider ?: { latestTtsState.value }
    }
    val uiSnapshot by remember(readTtsState) {
        derivedStateOf {
            val s = readTtsState()
            TtsPlayerUiSnapshot(
                bookId = s.bookId,
                currentChapterIndex = s.currentChapterIndex,
                currentChunkIndex = s.currentChunkIndex,
                chapterTitle = s.chapterTitle,
                ttsPlayerStatus = s.ttsPlayerStatus,
                activeEngineType = s.activeEngineType,
                activeGeminiModel = s.activeGeminiModel,
                geminiVoice = s.geminiVoice,
                edgeVoice = s.edgeVoice,
                engineModel = s.engineModel,
                modelSpeaker = s.modelSpeaker,
                languageTag = s.language.toLanguageTag(),
                totalSentences = s.speakingSentences.size,
                hasChapterDuration = s.chapterDurationMs > 0L,
                isBuffering = s.isBuffering,
                canSkipPrev = s.canSkipPrev,
                canSkipNext = s.canSkipNext,
                nonBlockingNotice = s.nonBlockingNotice,
                isDailyGeminiLimitReached = s.isDailyGeminiLimitReached,
                playingSavedVoiceLabel = s.playingSavedVoiceLabel,
                activeTargetVoiceLabel = s.activeTargetVoiceLabel,
            )
        }
    }

    val preferredEngine = ttsPrefs?.ttsEngineType ?: TTSEngineType.EDGE_TTS
    val activeEngine = if (uiSnapshot.ttsPlayerStatus != TtsPlaybackStatus.IDLE) {
        TTSEngineType.fromCode(uiSnapshot.activeEngineType)
    } else {
        preferredEngine
    }
    val liveGeminiModel = if (uiSnapshot.ttsPlayerStatus != TtsPlaybackStatus.IDLE && uiSnapshot.activeGeminiModel.isNotBlank()) {
        uiSnapshot.activeGeminiModel
    } else {
        ttsPrefs?.geminiModel ?: TtsPreferences.DEFAULT_GEMINI_MODEL
    }
    val engineBadgeLabel = when (activeEngine) {
        TTSEngineType.GEMINI -> {
            val shortVoice = GeminiTtsClient.sanitizeCoreVoiceName(ttsPrefs?.geminiVoice ?: uiSnapshot.geminiVoice)
            if (shortVoice.isNotBlank()) "✦ $shortVoice · Gemini" else "✦ Gemini AI"
        }
        TTSEngineType.EDGE_TTS -> {
            val voiceOpt = TtsVoiceCatalog.findEdgeVoice(ttsPrefs?.edgeVoice ?: uiSnapshot.edgeVoice)
            val shortVoice = voiceOpt.displayName.substringBefore('(').substringBefore(' ').trim()
            if (shortVoice.isNotBlank()) "Microsoft · $shortVoice" else stringResource(R.string.tts_engine_edge)
        }
        TTSEngineType.SYSTEM -> "Offline · Phone"
        TTSEngineType.OFFLINE_NEURAL_AI -> "Offline · HD"
    }

    val totalSentences = uiSnapshot.totalSentences
    val estimatedTotalMs = remember(
        readTtsState,
        uiSnapshot.hasChapterDuration,
        totalSentences,
        uiSnapshot.currentChapterIndex,
        speed,
    ) {
        val sentences = readTtsState().speakingSentences
        if (uiSnapshot.hasChapterDuration || sentences.isEmpty()) {
            0L
        } else {
            val totalChars = sentences.sumOf { it.sentence.length.toLong() }
            ((totalChars * 62L) / speed.coerceAtLeast(0.5f)).toLong().coerceAtLeast(1000L)
        }
    }
    val chapterProgressState = remember(readTtsState) {
        derivedStateOf {
            val s = readTtsState()
            val count = s.speakingSentences.size
            when {
                s.chapterDurationMs > 0L -> (s.chapterPositionMs.toFloat() / s.chapterDurationMs.toFloat()).coerceIn(0f, 1f)
                count > 1 -> (s.currentSentenceIndex.toFloat() / (count - 1).toFloat()).coerceIn(0f, 1f)
                else -> 0f
            }
        }
    }
    val totalChapterMsState = remember(readTtsState, estimatedTotalMs) {
        derivedStateOf {
            val s = readTtsState()
            if (s.chapterDurationMs > 0L) s.chapterDurationMs else estimatedTotalMs
        }
    }
    val elapsedChapterMsState = remember(readTtsState, totalChapterMsState, chapterProgressState) {
        derivedStateOf {
            val s = readTtsState()
            val total = totalChapterMsState.value
            if (s.chapterDurationMs > 0L) {
                s.chapterPositionMs.coerceIn(0L, total.coerceAtLeast(1L))
            } else {
                (chapterProgressState.value * total).toLong()
            }
        }
    }

    LaunchedEffect(uiSnapshot.nonBlockingNotice) {
        if (uiSnapshot.nonBlockingNotice != null) {
            delay(4000L)
            onDismissNotice()
        }
    }

    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscapeCompact = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE &&
        configuration.screenHeightDp < 520

    val buttonStyle = ttsPrefs?.playerButtonStyle ?: PlayerButtonStyle.EXPRESSIVE_ASYMMETRIC
    val isExpandedPanel = ttsPanelStatus != TtsPlayerPanelStatus.PanelShowPlayer &&
        ttsPanelStatus != TtsPlayerPanelStatus.PanelClose

    // 4-5 word Live Captions & collapse-mode preferences persisted cleanly in SharedPreferences
    val captionPrefs = remember(context) {
        context.applicationContext.getSharedPreferences("tts_player_ui_prefs", Context.MODE_PRIVATE)
    }
    var showLiveCaptions by remember {
        mutableStateOf(captionPrefs.getBoolean("live_captions_enabled", false))
    }
    var directCollapseToCircle by remember {
        mutableStateOf(captionPrefs.getBoolean("direct_collapse_to_circle", false))
    }
    DisposableEffect(captionPrefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
            if (key == "direct_collapse_to_circle") {
                directCollapseToCircle = sp.getBoolean("direct_collapse_to_circle", false)
            }
        }
        captionPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { captionPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    // Internal fallback 3-stage dock state if caller doesn't supply external ViewModel state
    var localDockStage by remember { mutableStateOf(TtsPlayerDockStage.FULL) }
    val effectiveDockStage = when {
        onDockStageChange != null -> dockStage
        onToggleMinimize != null -> if (isMinimized) {
            if (directCollapseToCircle) TtsPlayerDockStage.CORNER_CIRCLE else TtsPlayerDockStage.MINI_PILL
        } else {
            TtsPlayerDockStage.FULL
        }
        else -> localDockStage
    }
    val setDockStage: (TtsPlayerDockStage) -> Unit = { next ->
        val resolvedNext = if (directCollapseToCircle && next == TtsPlayerDockStage.MINI_PILL) {
            TtsPlayerDockStage.CORNER_CIRCLE
        } else {
            next
        }
        when {
            onDockStageChange != null -> onDockStageChange(resolvedNext)
            onToggleMinimize != null -> onToggleMinimize(resolvedNext != TtsPlayerDockStage.FULL)
            else -> localDockStage = resolvedNext
        }
    }
    LaunchedEffect(directCollapseToCircle, effectiveDockStage) {
        if (directCollapseToCircle && effectiveDockStage == TtsPlayerDockStage.MINI_PILL) {
            setDockStage(TtsPlayerDockStage.CORNER_CIRCLE)
        }
    }

    // YouTube-style disk-cached chunk spans for the scrubber (offloaded to Dispatchers.IO)
    var bufferedRanges by remember { mutableStateOf<List<ClosedFloatingPointRange<Float>>>(emptyList()) }
    LaunchedEffect(
        uiSnapshot.bookId,
        uiSnapshot.currentChapterIndex,
        activeEngine,
        liveGeminiModel,
        uiSnapshot.geminiVoice,
        uiSnapshot.edgeVoice,
        uiSnapshot.engineModel,
        uiSnapshot.modelSpeaker,
        uiSnapshot.languageTag,
        uiSnapshot.currentChunkIndex,
        activeScopedStatus.activeState,
    ) {
        if (uiSnapshot.bookId <= 0L) {
            bufferedRanges = emptyList()
            return@LaunchedEffect
        }
        val model = when (activeEngine) {
            TTSEngineType.GEMINI -> liveGeminiModel
            TTSEngineType.OFFLINE_NEURAL_AI -> uiSnapshot.engineModel.ifBlank { "default" }
            else -> "default"
        }
        val voice = when (activeEngine) {
            TTSEngineType.GEMINI -> uiSnapshot.geminiVoice
            TTSEngineType.EDGE_TTS -> uiSnapshot.edgeVoice
            TTSEngineType.OFFLINE_NEURAL_AI -> "spk${uiSnapshot.modelSpeaker}"
            TTSEngineType.SYSTEM -> uiSnapshot.languageTag
        }
        val spans = withContext(Dispatchers.IO) {
            TtsChunkCache(context.applicationContext).getCachedChunkSpans(
                bookId = uiSnapshot.bookId,
                chapterIndex = uiSnapshot.currentChapterIndex,
                engine = activeEngine.name,
                model = model,
                voice = voice,
            )
        }
        bufferedRanges = spans
    }

    // Lock (2): ensure the remaining cached portion of the currently playing chunk ahead of the thumb
    // is continuously shown in grey so there is no empty dark gap before the next cached chunk.
    val effectiveBufferedRangesState = remember(
        readTtsState,
        bufferedRanges,
        ttsPlayStatus,
        chapterProgressState,
        totalChapterMsState,
    ) {
        derivedStateOf {
            val s = readTtsState()
            val chapterProgress = chapterProgressState.value
            val totalChapterMs = totalChapterMsState.value
            val activeRemainingSpan = if (
                ttsPlayStatus != TtsPlaybackStatus.IDLE &&
                totalChapterMs > 0L &&
                s.currentChunkDurationMs > 0L
            ) {
                val remainingMs = (s.currentChunkDurationMs - s.currentPositionMs)
                    .coerceAtLeast(0L)
                val endFrac = (chapterProgress + remainingMs.toFloat() / totalChapterMs.toFloat())
                    .coerceIn(chapterProgress, 1f)
                if (endFrac - chapterProgress > 0.002f) chapterProgress..endFrac else null
            } else {
                null
            }
            val combined = if (activeRemainingSpan != null) {
                bufferedRanges + activeRemainingSpan
            } else {
                bufferedRanges
            }
            val merged = if (combined.size <= 1) {
                combined
            } else {
                val sorted = combined.sortedBy { it.start }
                val out = mutableListOf(sorted.first())
                for (i in 1 until sorted.size) {
                    val cur = sorted[i]
                    val last = out.last()
                    if (cur.start <= last.endInclusive + 0.004f) {
                        out[out.lastIndex] = last.start..maxOf(last.endInclusive, cur.endInclusive)
                    } else {
                        out.add(cur)
                    }
                }
                out
            }
            // Contiguous YouTube-style frontier: keep ONLY the span connected to the current
            // playback position and stop at the first uncached gap (no stray islands ahead).
            val frontier = merged.firstOrNull { span ->
                span.start <= chapterProgress + 0.012f && span.endInclusive >= chapterProgress - 0.004f
            }
            if (frontier != null && frontier.endInclusive > chapterProgress + 0.002f) {
                listOf(chapterProgress.coerceIn(0f, 1f)..frontier.endInclusive.coerceIn(chapterProgress, 1f))
            } else {
                emptyList()
            }
        }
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

    val chapterProgressProvider: () -> Float = remember(chapterProgressState) { { chapterProgressState.value } }
    val elapsedMsProvider: () -> Long = remember(elapsedChapterMsState) { { elapsedChapterMsState.value } }
    val totalMsProvider: () -> Long = remember(totalChapterMsState) { { totalChapterMsState.value } }
    val bufferedRangesProvider: () -> List<ClosedFloatingPointRange<Float>> = remember(effectiveBufferedRangesState) { { effectiveBufferedRangesState.value } }

    val playerRippleConfig = remember {
        RippleConfiguration(
            rippleAlpha = RippleAlpha(
                draggedAlpha = 0.18f,
                focusedAlpha = 0.20f,
                hoveredAlpha = 0.14f,
                pressedAlpha = 0.24f,
            ),
        )
    }
    val playerIndication = remember { ripple() }

    CompositionLocalProvider(
        LocalRippleConfiguration provides playerRippleConfig,
        LocalIndication provides playerIndication,
    ) {
    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = effectiveDockStage,
            transitionSpec = {
                (scaleIn(
                    initialScale = 0.92f,
                    animationSpec = M3Motion.spatialDefault(),
                ) + slideInVertically(
                    animationSpec = M3Motion.spatialDefault(),
                    initialOffsetY = { (it * 0.25f).toInt() },
                ) + fadeIn(
                    animationSpec = M3Motion.effectsDefault(),
                )) togetherWith (scaleOut(
                    targetScale = 0.92f,
                    animationSpec = M3Motion.spatialFast(),
                ) + fadeOut(
                    animationSpec = M3Motion.effectsFast(),
                ))
            },
            label = "ttsPlayerDockStageTransition",
            modifier = Modifier.fillMaxSize(),
        ) { stage ->
            Box(modifier = Modifier.fillMaxSize()) {
                when (stage) {
                    TtsPlayerDockStage.CORNER_CIRCLE -> {
                        // Stage 3: Compact 52dp bottom-right floating Play/Pause circle with outer wavy progress ring
                        CornerCirclePlayButton(
                            isPlaying = ttsPlayStatus.isPlaying,
                            isBuffering = ttsPlayStatus == TtsPlaybackStatus.PENDING_PLAYING || uiSnapshot.isBuffering,
                            progressProvider = chapterProgressProvider,
                            bottomClearance = effectiveControlsBottom + 8.dp,
                            onTogglePlayPause = {
                                if (ttsPlayStatus.isPlaying) onPause() else onPlay()
                            },
                            onSwipeUpRestore = {
                                setDockStage(
                                    if (directCollapseToCircle) {
                                        TtsPlayerDockStage.FULL
                                    } else {
                                        TtsPlayerDockStage.MINI_PILL
                                    },
                                )
                            },
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .displayCutoutPadding(),
                        )
                    }
                    TtsPlayerDockStage.MINI_PILL -> {
                        // Stage 2: Compact Shortcut Mini-Pill [ ⏮ | ▶/❚❚ (wavy ring) | ⏭ | 1.0x | ⌃ ]
                        HorizontalMiniPill(
                            isPlaying = ttsPlayStatus.isPlaying,
                            isBuffering = ttsPlayStatus == TtsPlaybackStatus.PENDING_PLAYING || uiSnapshot.isBuffering,
                            canSkipPrev = uiSnapshot.canSkipPrev,
                            canSkipNext = uiSnapshot.canSkipNext,
                            speed = speed,
                            progressProvider = chapterProgressProvider,
                            bottomClearance = effectiveControlsBottom + 8.dp,
                            onSkipPrev = onSkipPrev,
                            onTogglePlayPause = {
                                if (ttsPlayStatus.isPlaying) onPause() else onPlay()
                            },
                            onSkipNext = onSkipNext,
                            onSpeedChange = onSpeedChange,
                            onExpand = { setDockStage(TtsPlayerDockStage.FULL) },
                            onCollapseToCircle = { setDockStage(TtsPlayerDockStage.CORNER_CIRCLE) },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .displayCutoutPadding(),
                        )
                    }
                    TtsPlayerDockStage.FULL -> {
                        if (isLandscapeCompact) {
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
                                    isBuffering = uiSnapshot.isBuffering,
                                    chapterProgressProvider = chapterProgressProvider,
                                    bufferedRangesProvider = bufferedRangesProvider,
                                    hasChapterSentences = totalSentences > 1,
                                    canSkipPrev = uiSnapshot.canSkipPrev,
                                    canSkipNext = uiSnapshot.canSkipNext,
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
                                    onMinimize = {
                                        setDockStage(
                                            if (directCollapseToCircle) {
                                                TtsPlayerDockStage.CORNER_CIRCLE
                                            } else {
                                                TtsPlayerDockStage.MINI_PILL
                                            },
                                        )
                                    },
                                    onEnd = onEnd,
                                )
                            }
                        } else {
                            // Solid page-color guard slab extending cleanly through the bottom navigation inset
                            // so zero faint book text ever peeks along the bottom edge of the screen.
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(navBarBottom + 24.dp)
                                    .graphicsLayer {
                                        val clampedP = progress.value.coerceIn(0f, 1f)
                                        alpha = (clampedP / 0.35f).coerceIn(0f, 1f)
                                    }
                                    .background(purePageBg),
                            )
                            // Portrait Full Player with pure edge-to-edge page-theme bottom fade
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        val p = progress.value
                                        val clampedP = p.coerceIn(0f, 1f)
                                        transformOrigin = TransformOrigin(0.5f, 1f)
                                        val s = 0.96f + 0.04f * clampedP
                                        scaleX = s
                                        scaleY = s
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
                                            isBuffering = uiSnapshot.isBuffering,
                                            buttonStyle = buttonStyle,
                                            chapterProgress = 0f,
                                            bufferedRanges = emptyList(),
                                            elapsedChapterMs = 0L,
                                            totalChapterMs = 0L,
                                            chapterProgressProvider = chapterProgressProvider,
                                            elapsedChapterMsProvider = elapsedMsProvider,
                                            totalChapterMsProvider = totalMsProvider,
                                            bufferedRangesProvider = bufferedRangesProvider,
                                            hasChapterSentences = totalSentences > 1,
                                            canSkipPrev = uiSnapshot.canSkipPrev,
                                            canSkipNext = uiSnapshot.canSkipNext,
                                            speed = speed,
                                            engineBadgeLabel = engineBadgeLabel,
                                            activeEngine = activeEngine,
                                            liveGeminiModel = liveGeminiModel,
                                            geminiApiKey = geminiApiKey,
                                            ttsPrefs = ttsPrefs,
                                            downloadedVoiceTags = downloadedVoiceTags,
                                            playingPreviewVoiceId = playingPreviewVoiceId,
                                            loadingPreviewVoiceId = loadingPreviewVoiceId,
                                            isCloudEngine = activeEngine == TTSEngineType.GEMINI || activeEngine == TTSEngineType.EDGE_TTS,
                                            showDualVoiceToggle = activeEngine == TTSEngineType.GEMINI,
                                            dualVoiceEnabled = ttsPrefs?.dualVoiceHindiDialogue ?: false,
                                            showLiveCaptions = showLiveCaptions,
                                            liveCaptionText = if (showLiveCaptions) buildRollingLiveCaption(readTtsState()) else null,
                                            epubOverlapCaption = epubOverlapCaption,
                                            onPageInk = onPageInk,
                                            onPageMutedInk = onPageMutedInk,
                                            errorBanner = ttsErrorBanner,
                                            nonBlockingNotice = uiSnapshot.nonBlockingNotice,
                                            isDailyGeminiLimitReached = uiSnapshot.isDailyGeminiLimitReached,
                                            playingSavedVoiceLabel = uiSnapshot.playingSavedVoiceLabel,
                                            activeTargetVoiceLabel = uiSnapshot.activeTargetVoiceLabel,
                                            onScrubFinished = onScrubFinished,
                                            onPlay = onPlay,
                                            onPause = onPause,
                                            onMinimize = {
                                        setDockStage(
                                            if (directCollapseToCircle) {
                                                TtsPlayerDockStage.CORNER_CIRCLE
                                            } else {
                                                TtsPlayerDockStage.MINI_PILL
                                            },
                                        )
                                    },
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
                                            onSaveGeminiApiKey = onSaveGeminiApiKey,
                                            onSelectGeminiVoice = onSelectGeminiVoice,
                                            onSelectEdgeVoice = onSelectEdgeVoice,
                                            onToggleGeminiPreview = onToggleGeminiPreview,
                                            onToggleEdgePreview = onToggleEdgePreview,
                                            onSwitchToEdge = onSwitchToEdge,
                                            onSwitchToActiveVoice = onSwitchToActiveVoice,
                                            localTtsModels = localTtsModels,
                                            onSelectOfflineModel = onSelectOfflineModel,
                                            onPlayOffline = onPlayOffline,
                                            onRetryPlay = onRetryPlay,
                                            onLoadOfflineModels = onLoadOfflineModels,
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
                }
            }
        }
    }

    // True opaque bottom-docked M3 sheet extending behind navigation bars (zero peeking book text / Tune icon)
    val sheetMaxHeight = (configuration.screenHeightDp * 0.85f).dp.coerceIn(320.dp, 760.dp)
    val sheetDismissAnim = remember { Animatable(0f) }
    val sheetScope = rememberCoroutineScope()
    val sheetDismissThresholdPx = with(density) { 64.dp.toPx() }
    val navController = LocalNavController.current
    val tintedSurfaces = rememberTintedSurfaceTokens()

    var lastExpandedPanel by remember { mutableStateOf(TtsPlayerPanelStatus.PanelShowSettings) }
    if (isExpandedPanel) {
        lastExpandedPanel = ttsPanelStatus
    }
    LaunchedEffect(isExpandedPanel) {
        if (!isExpandedPanel) {
            sheetDismissAnim.snapTo(0f)
        }
    }
    val scrimAlpha by animateFloatAsState(
        targetValue = if (!isExpandedPanel) 0f else 0.32f,
        animationSpec = M3Motion.effectsDefault(),
        label = "audioControlsScrimAlpha",
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // Standard scrim covering the reader behind the solid sheet
        if (isExpandedPanel || scrimAlpha > 0.004f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = scrimAlpha))
                    .pointerInput(isExpandedPanel) {
                        detectTapGestures {
                            if (isExpandedPanel) {
                                onSetTtsPanelStatus(TtsPlayerPanelStatus.PanelShowPlayer)
                            }
                        }
                    },
            )
        }

        AnimatedVisibility(
            visible = isExpandedPanel,
            enter = slideInVertically(
                animationSpec = M3Motion.spatialDefault(),
                initialOffsetY = { it },
            ),
            exit = slideOutVertically(
                animationSpec = M3Motion.spatialFast(),
                targetOffsetY = { it },
            ),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = tintedSurfaces.sheetOuter,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 0.dp,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationY = sheetDismissAnim.value.coerceAtLeast(0f)
                    }
                    .pointerInput(Unit) {
                        detectTapGestures { /* block taps from passing through to reader/player */ }
                    },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = sheetMaxHeight)
                        .navigationBarsPadding()
                        .displayCutoutPadding()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 16.dp),
                ) {
                    // Sheet drag handle & swipe-down dismiss strip
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectVerticalDragGestures(
                                    onDragEnd = {
                                        if (sheetDismissAnim.value >= sheetDismissThresholdPx) {
                                            onSetTtsPanelStatus(TtsPlayerPanelStatus.PanelShowPlayer)
                                        }
                                        sheetScope.launch {
                                            sheetDismissAnim.animateTo(0f, animationSpec = M3Motion.spatialDefault())
                                        }
                                    },
                                    onDragCancel = {
                                        sheetScope.launch {
                                            sheetDismissAnim.animateTo(0f, animationSpec = M3Motion.spatialDefault())
                                        }
                                    },
                                    onVerticalDrag = { change, dragAmount ->
                                        val next = (sheetDismissAnim.value + dragAmount).coerceAtLeast(0f)
                                        if (next > 0f || dragAmount > 0f) {
                                            change.consume()
                                            sheetScope.launch { sheetDismissAnim.snapTo(next) }
                                        }
                                    },
                                )
                            }
                            .padding(top = 10.dp, bottom = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 36.dp, height = 4.dp)
                                .background(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.40f),
                                    shape = CircleShape,
                                ),
                        )
                    }

                    if (isExpandedPanel && ttsPanelStatus != TtsPlayerPanelStatus.PanelShowSettings) {
                        val ttsSubDensity = LocalDensity.current
                        val ttsSubImeVisible = WindowInsets.ime.getBottom(ttsSubDensity) > 0
                        val ttsSubFocus = LocalFocusManager.current
                        val ttsSubKb = LocalSoftwareKeyboardController.current
                        val ttsSubView = LocalView.current
                        BackHandler {
                            if (ttsSubImeVisible || com.wxn.reader.util.ImeUtil.isImeCurrentlyVisible(ttsSubView)) {
                                ttsSubFocus.clearFocus(force = true)
                                ttsSubKb?.hide()
                                com.wxn.reader.util.ImeUtil.hideKeyboard(ttsSubView)
                                return@BackHandler
                            }
                            onSetTtsPanelStatus(TtsPlayerPanelStatus.PanelShowSettings)
                        }
                    }

                    AnimatedContent(
                        targetState = lastExpandedPanel,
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
                        label = "ttsAudioControlsSheetContent",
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
                                    ttsState = readTtsState(),
                                    geminiModelCapacity = geminiModelCapacity,
                                    speed = speed,
                                    playTimes = playTimes,
                                    language = language,
                                    pageBackgroundColor = purePageBg,
                                    activeChapterOfflineState = activeChapterOfflineState,
                                    isDownloadsPaused = isDownloadsPaused,
                                    onDownloadChapterClick = {
                                        when (activeChapterOfflineState) {
                                            is OfflineChapterDownloadState.Downloading,
                                            OfflineChapterDownloadState.Queued -> {
                                                if (isDownloadsPaused) {
                                                    onResumeChapterDownload()
                                                } else {
                                                    onPauseChapterDownload()
                                                }
                                            }
                                            is OfflineChapterDownloadState.Partial -> {
                                                if (isDownloadsPaused) {
                                                    onResumeChapterDownload()
                                                } else {
                                                    showDownloadQualityDialog = true
                                                }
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
                                    onLiveWordHighlightChange = onLiveWordHighlightChange,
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
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ExpressiveListenCardContent(
    ttsPlayStatus: TtsPlaybackStatus,
    isBuffering: Boolean,
    buttonStyle: PlayerButtonStyle,
    chapterProgress: Float,
    bufferedRanges: List<ClosedFloatingPointRange<Float>> = emptyList(),
    elapsedChapterMs: Long,
    totalChapterMs: Long,
    chapterProgressProvider: (() -> Float)? = null,
    elapsedChapterMsProvider: (() -> Long)? = null,
    totalChapterMsProvider: (() -> Long)? = null,
    bufferedRangesProvider: (() -> List<ClosedFloatingPointRange<Float>>)? = null,
    hasChapterSentences: Boolean,
    canSkipPrev: Boolean,
    canSkipNext: Boolean,
    speed: Float,
    engineBadgeLabel: String,
    activeEngine: TTSEngineType = TTSEngineType.EDGE_TTS,
    liveGeminiModel: String = TtsPreferences.DEFAULT_GEMINI_MODEL,
    geminiApiKey: String = "",
    ttsPrefs: TtsPreferences? = null,
    downloadedVoiceTags: Set<String> = emptySet(),
    playingPreviewVoiceId: String? = null,
    loadingPreviewVoiceId: String? = null,
    isCloudEngine: Boolean,
    showDualVoiceToggle: Boolean = activeEngine == TTSEngineType.GEMINI,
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
    allowLabOverrides: Boolean = true,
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
    onSaveGeminiApiKey: (String) -> Unit = {},
    onSelectGeminiVoice: (String) -> Unit = {},
    onSelectEdgeVoice: (String) -> Unit = {},
    onToggleGeminiPreview: (com.wxn.reader.util.tts.GeminiVoiceOption) -> Unit = {},
    onToggleEdgePreview: (com.wxn.reader.util.tts.EdgeVoiceOption) -> Unit = {},
    onSwitchToEdge: () -> Unit = {},
    onSwitchToActiveVoice: () -> Unit = {},
    localTtsModels: List<TTSModelData> = emptyList(),
    onSelectOfflineModel: (TTSModelData) -> Unit = {},
    onPlayOffline: () -> Unit = {},
    onRetryPlay: () -> Unit = {},
    onLoadOfflineModels: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onDismissError: () -> Unit,
) {
    val effectiveStyle: PlayerButtonStyle = buttonStyle

    val isPlaying = ttsPlayStatus.isPlaying
    val isPendingPlay = ttsPlayStatus == TtsPlaybackStatus.PENDING_PLAYING
    val rawLoading = isPendingPlay || isBuffering
    val showLoadingRing = rememberDebouncedLoading(rawLoading)
    val stagedLoading = rememberStagedLoadingStatus(rawLoading = rawLoading, activeEngine = activeEngine)
    val tintedSurfaces = rememberTintedSurfaceTokens()
    var showEnginePopover by remember { mutableStateOf(false) }
    var showGeminiKeyDialog by remember { mutableStateOf(false) }
    val localNavController = LocalNavController.current

    val resolvedProgressProvider = chapterProgressProvider ?: { chapterProgress }
    val resolvedElapsedProvider = elapsedChapterMsProvider ?: { elapsedChapterMs }
    val resolvedTotalProvider = totalChapterMsProvider ?: { totalChapterMs }
    val resolvedBufferedProvider = bufferedRangesProvider ?: { bufferedRanges }

    val swipeDownAnim = remember { Animatable(0f) }
    val swipeScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissSwipeThresholdPx = with(density) { 42.dp.toPx() }
    val isLightSurface = MaterialTheme.colorScheme.surface.luminance() > 0.5f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = swipeDownAnim.value
                val fadeRatio = (swipeDownAnim.value / (dismissSwipeThresholdPx * 2.2f)).coerceIn(0f, 0.45f)
                alpha = 1f - fadeRatio
            }
            .pointerInput(onMinimize) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (swipeDownAnim.value >= dismissSwipeThresholdPx) {
                            onMinimize()
                        }
                        swipeScope.launch {
                            swipeDownAnim.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium,
                                ),
                            )
                        }
                    },
                    onDragCancel = {
                        swipeScope.launch {
                            swipeDownAnim.animateTo(0f, animationSpec = M3Motion.spatialDefault())
                        }
                    },
                    onVerticalDrag = { change, dragAmount ->
                        val next = (swipeDownAnim.value + dragAmount).coerceIn(0f, dismissSwipeThresholdPx * 2.4f)
                        if (next > 0f || dragAmount > 0f) {
                            change.consume()
                            swipeScope.launch { swipeDownAnim.snapTo(next) }
                        }
                    },
                )
            },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Invisible ~26dp gesture-intercept dead zone across top lip (NO visible drag pill).
        // Blocks book scrolling underneath and captures downward swipes to minimize cleanly.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .pointerInput(onMinimize) {
                    detectTapGestures { /* swallow taps on top lip */ }
                },
        )

        // Active line protection strip (paginated EPUB bottom-third) or 4-5 word Live Captions pill
        val activeStripText = epubOverlapCaption?.takeIf { it.isNotBlank() }
            ?: liveCaptionText?.takeIf { showLiveCaptions && it.isNotBlank() }
        AnimatedVisibility(visible = activeStripText != null) {
            if (activeStripText != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.90f),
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

        // Inline calm Offline Rescue strip OR non-crashing error banner (missing API key / network issue)
        AnimatedVisibility(visible = errorBanner != null) {
            if (errorBanner != null) {
                if (errorBanner.isOffline) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WifiOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = errorBanner.message,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Button(
                                    onClick = onPlayOffline,
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.tts_play_offline),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                OutlinedButton(
                                    onClick = onRetryPlay,
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.retry),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                } else {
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
                                    onClick = { showGeminiKeyDialog = true },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.tts_add_api_key),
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
        }

        // Calm, honest staged loading status strip while cloud audio synthesizes
        AnimatedVisibility(visible = stagedLoading != null && errorBanner == null) {
            if (stagedLoading != null) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.94f),
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ExpressiveLoadingIndicator(
                            modifier = Modifier.size(16.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                            strokeWidth = 2.dp,
                        )
                        Text(
                            text = stagedLoading.message,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (stagedLoading.showPlayOfflineChip) {
                            Surface(
                                onClick = onPlayOffline,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ) {
                                Text(
                                    text = stringResource(R.string.tts_play_offline),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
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
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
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

        val engineBadgeWithPopover: @Composable () -> Unit = {
            Box {
                EngineBadgePill(
                    engine = activeEngine,
                    label = engineBadgeLabel,
                    onClick = {
                        onLoadOfflineModels()
                        showEnginePopover = true
                    },
                )
                EngineQuickSwitcherPopover(
                    expanded = showEnginePopover,
                    activeEngine = activeEngine,
                    liveGeminiModel = liveGeminiModel,
                    geminiApiKey = geminiApiKey,
                    ttsPrefs = ttsPrefs,
                    downloadedVoiceTags = downloadedVoiceTags,
                    localTtsModels = localTtsModels,
                    dualVoiceEnabled = dualVoiceEnabled,
                    showDualVoiceToggle = true,
                    playingPreviewVoiceId = playingPreviewVoiceId,
                    loadingPreviewVoiceId = loadingPreviewVoiceId,
                    onSelectEngine = onEngineSelect,
                    onSelectGeminiModel = onGeminiModelSelect,
                    onRequestAddGeminiKey = {
                        showEnginePopover = false
                        showGeminiKeyDialog = true
                    },
                    onSaveGeminiApiKey = onSaveGeminiApiKey,
                    onSelectGeminiVoice = onSelectGeminiVoice,
                    onSelectEdgeVoice = onSelectEdgeVoice,
                    onSelectOfflineModel = onSelectOfflineModel,
                    onOpenOfflineModels = {
                        showEnginePopover = false
                        localNavController.navigate(Screens.TTSModelsListPageScreen.route)
                    },
                    onToggleGeminiPreview = onToggleGeminiPreview,
                    onToggleEdgePreview = onToggleEdgePreview,
                    onToggleDualVoice = onToggleDualVoice,
                    onOpenAllSettings = {
                        showEnginePopover = false
                        onOpenSettings()
                    },
                    onDismiss = { showEnginePopover = false },
                )
            }
        }

        if (showGeminiKeyDialog) {
            GeminiApiKeyDialog(
                onDismiss = { showGeminiKeyDialog = false },
                onSaveKey = { cleanedKey ->
                    onSaveGeminiApiKey(cleanedKey)
                    showGeminiKeyDialog = false
                },
            )
        }

        // Faithful Asymmetric (Image 1 Serafina 1:1 DP) vs. Classic (Image 2 Pixel Music 1:1 DP)
        AnimatedContent(
            targetState = effectiveStyle,
            transitionSpec = {
                fadeIn(tween(M3Motion.Duration.SHORT)) togetherWith
                    fadeOut(tween(M3Motion.Duration.SHORT))
            },
            label = "playerButtonStyle",
        ) { style ->
            val prevInteraction = remember { MutableInteractionSource() }
            val playInteraction = remember { MutableInteractionSource() }
            val nextInteraction = remember { MutableInteractionSource() }
            val isClassic = style == PlayerButtonStyle.CLASSIC_CENTERED
            val playPressed by playInteraction.collectIsPressedAsState()
            val playScale by animateFloatAsState(
                targetValue = if (playPressed) 0.95f else 1f,
                animationSpec = M3Motion.spatialFast(),
                label = "listenPlayPressBounce",
            )

            if (isClassic) {
                // Classic (Pixel Music sculpted circle/squircle width lock):
                // Horizontal padding: 24dp | Gaps: 8dp
                // Center: fixed 82x82dp circle paused ↔ 96x82dp rounded squircle (24dp corner) playing
                // Flanking pills: weight(1f) each, height = 62dp (vertically centered in 82dp row), 30dp icons
                val classicHeroHeight = 82.dp
                val classicSkipHeight = 62.dp
                val classicPlayWidth by animateDpAsState(
                    targetValue = if (isPlaying) 96.dp else 82.dp,
                    animationSpec = M3Motion.spatialDefault(),
                    label = "classicPlayWidthMorph",
                )
                val classicPlayCorner by animateDpAsState(
                    targetValue = if (isPlaying) 24.dp else 41.dp,
                    animationSpec = M3Motion.spatialDefault(),
                    label = "classicPlaySquircleMorph",
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TtsScrubberWithTimestamps(
                        chapterProgressProvider = resolvedProgressProvider,
                        elapsedChapterMsProvider = resolvedElapsedProvider,
                        totalChapterMsProvider = resolvedTotalProvider,
                        bufferedRangesProvider = resolvedBufferedProvider,
                        hasChapterSentences = hasChapterSentences,
                        isPlaying = isPlaying,
                        showLoadingRing = showLoadingRing,
                        onPageMutedInk = onPageMutedInk,
                        onScrubFinished = onScrubFinished,
                        engineBadge = engineBadgeWithPopover,
                        isAsymmetric = false,
                    )

                    ButtonGroup(
                        overflowIndicator = {},
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                    ) {
                        customItem(
                            buttonGroupContent = {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(classicHeroHeight)
                                        .animateWidth(prevInteraction),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularTransportButton(
                                        icon = Icons.Rounded.SkipPrevious,
                                        contentDescription = stringResource(R.string.tts_action_prev),
                                        enabled = canSkipPrev,
                                        size = classicSkipHeight,
                                        iconSize = 30.dp,
                                        interactionSource = prevInteraction,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(classicSkipHeight),
                                        onClick = onSkipPrev,
                                    )
                                }
                            },
                            menuContent = {},
                        )

                        customItem(
                            buttonGroupContent = {
                                Surface(
                                    onClick = {
                                        if (isPlaying) onPause() else if (!rawLoading) onPlay()
                                    },
                                    interactionSource = playInteraction,
                                    shape = RoundedCornerShape(classicPlayCorner),
                                    color = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    tonalElevation = 2.dp,
                                    modifier = Modifier
                                        .width(classicPlayWidth)
                                        .height(classicHeroHeight)
                                        .animateWidth(playInteraction)
                                        .scale(playScale),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (showLoadingRing) {
                                            ExpressiveLoadingIndicator(
                                                modifier = Modifier.size(32.dp),
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.34f),
                                                strokeWidth = 3.dp,
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = if (isPlaying) {
                                                    stringResource(R.string.tts_action_pause)
                                                } else {
                                                    stringResource(R.string.tts_action_play)
                                                },
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(36.dp),
                                            )
                                        }
                                    }
                                }
                            },
                            menuContent = {},
                        )

                        customItem(
                            buttonGroupContent = {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(classicHeroHeight)
                                        .animateWidth(nextInteraction),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularTransportButton(
                                        icon = Icons.Rounded.SkipNext,
                                        contentDescription = stringResource(R.string.tts_action_next),
                                        enabled = canSkipNext,
                                        size = classicSkipHeight,
                                        iconSize = 30.dp,
                                        interactionSource = nextInteraction,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(classicSkipHeight),
                                        onClick = onSkipNext,
                                    )
                                }
                            },
                            menuContent = {},
                        )
                    }
                }
            } else {
                // Asymmetric (Image 1 Serafina 1:1 DP exact scale):
                // Horizontal padding: 20dp | Row gap: 12dp
                // Row 1: Wide Play/Pause pill (weight(1f), 68dp, CircleShape morphing to 22dp on press) + 10dp + 68x68 circle ⏮
                // Row 2: 68x68 circle ⏭ + 14dp gap (nudges on press) + wavy scrubber (weight(1f))
                // Full-width metadata row below: "$elapsedText / $totalText" flush left | EngineBadgePill flush right
                val asymHeight = 68.dp
                val asymCorner by animateDpAsState(
                    targetValue = if (playPressed) 22.dp else 34.dp,
                    animationSpec = M3Motion.spatialFast(),
                    label = "asymPlayPressCornerMorph",
                )
                val nextPressed by nextInteraction.collectIsPressedAsState()
                val nextNudgeGap by animateDpAsState(
                    targetValue = if (nextPressed && canSkipNext) 18.dp else 14.dp,
                    animationSpec = M3Motion.spatialFast(),
                    label = "asymmetricNextScrubberNudge",
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Row 1: Wide PLAY/PAUSE hero pill (68dp) + 10dp + 68dp circular Skip Previous
                    ButtonGroup(
                        overflowIndicator = {},
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        customItem(
                            buttonGroupContent = {
                                Surface(
                                    onClick = {
                                        if (isPlaying) onPause() else if (!rawLoading) onPlay()
                                    },
                                    interactionSource = playInteraction,
                                    shape = RoundedCornerShape(asymCorner),
                                    color = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    tonalElevation = 2.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(asymHeight)
                                        .animateWidth(playInteraction)
                                        .scale(playScale),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 22.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                    ) {
                                        if (showLoadingRing) {
                                            ExpressiveLoadingIndicator(
                                                modifier = Modifier.size(26.dp),
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.34f),
                                                strokeWidth = 2.8.dp,
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = if (isPlaying) {
                                                    stringResource(R.string.tts_action_pause)
                                                } else {
                                                    stringResource(R.string.tts_action_play)
                                                },
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(28.dp),
                                            )
                                        }
                                        Text(
                                            text = when {
                                                showLoadingRing -> stringResource(R.string.tts_loading)
                                                isPlaying -> stringResource(R.string.tts_action_pause).uppercase()
                                                else -> stringResource(R.string.tts_action_play).uppercase()
                                            },
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontSize = 17.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.7.sp,
                                            ),
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            },
                            menuContent = {},
                        )

                        customItem(
                            buttonGroupContent = {
                                CircularTransportButton(
                                    icon = Icons.Rounded.SkipPrevious,
                                    contentDescription = stringResource(R.string.tts_action_prev),
                                    enabled = canSkipPrev,
                                    size = asymHeight,
                                    iconSize = 30.dp,
                                    interactionSource = prevInteraction,
                                    modifier = Modifier.animateWidth(prevInteraction),
                                    onClick = onSkipPrev,
                                )
                            },
                            menuContent = {},
                        )
                    }

                    // Row 2: 68dp circular Skip Next + 14dp gap + wavy scrubber + full-width aligned metadata row
                    TtsScrubberWithTimestamps(
                        chapterProgressProvider = resolvedProgressProvider,
                        elapsedChapterMsProvider = resolvedElapsedProvider,
                        totalChapterMsProvider = resolvedTotalProvider,
                        bufferedRangesProvider = resolvedBufferedProvider,
                        hasChapterSentences = hasChapterSentences,
                        isPlaying = isPlaying,
                        showLoadingRing = showLoadingRing,
                        onPageMutedInk = onPageMutedInk,
                        onScrubFinished = onScrubFinished,
                        leadingGap = nextNudgeGap,
                        leadingContent = {
                            CircularTransportButton(
                                icon = Icons.Rounded.SkipNext,
                                contentDescription = stringResource(R.string.tts_action_next),
                                enabled = canSkipNext,
                                size = asymHeight,
                                iconSize = 30.dp,
                                interactionSource = nextInteraction,
                                onClick = onSkipNext,
                            )
                        },
                        engineBadge = engineBadgeWithPopover,
                        isAsymmetric = true,
                    )
                }
            }
        }

        // Pixel Music 3-Tile Bottom Dock (1:1 exact narrow sculpted geometry with accent-tinted surfaces):
        // Centered at fillMaxWidth(0.76f) (max 312dp), 62dp tall outer capsule with 5dp padding
        // and 3 distinct 52dp inner tiles separated by 4dp gaps, powered by M3 1.5.0 ButtonGroup push-bounce.
        val dockOuterBg = tintedSurfaces.dockOuter
        val dockTileBg = tintedSurfaces.dockTile
        val dockSpeedTypography = MaterialTheme.typography.copy(
            labelLarge = MaterialTheme.typography.labelLarge.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
        val leftTileShape = RoundedCornerShape(
            topStart = 26.dp,
            bottomStart = 26.dp,
            topEnd = 8.dp,
            bottomEnd = 8.dp,
        )
        val centerTileShape = RoundedCornerShape(8.dp)
        val rightTileShape = RoundedCornerShape(
            topStart = 8.dp,
            bottomStart = 8.dp,
            topEnd = 26.dp,
            bottomEnd = 26.dp,
        )
        val speedInteraction = remember { MutableInteractionSource() }
        val tuneInteraction = remember { MutableInteractionSource() }
        val closeInteraction = remember { MutableInteractionSource() }
        val tunePressed by tuneInteraction.collectIsPressedAsState()
        val closePressed by closeInteraction.collectIsPressedAsState()
        val tuneScale by animateFloatAsState(
            targetValue = if (tunePressed) 0.96f else 1f,
            animationSpec = M3Motion.spatialFast(),
            label = "innerDockTuneScale",
        )
        val closeScale by animateFloatAsState(
            targetValue = if (closePressed) 0.96f else 1f,
            animationSpec = M3Motion.spatialFast(),
            label = "innerDockCloseScale",
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = CircleShape,
                color = dockOuterBg,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .widthIn(max = 312.dp)
                    .height(62.dp),
            ) {
                ButtonGroup(
                    overflowIndicator = {},
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(5.dp),
                ) {
                    customItem(
                        buttonGroupContent = {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .animateWidth(speedInteraction)
                                    .clip(leftTileShape),
                            ) {
                                MaterialTheme(
                                    colorScheme = MaterialTheme.colorScheme,
                                    shapes = MaterialTheme.shapes,
                                    typography = dockSpeedTypography,
                                ) {
                                    GboardSpeedPill(
                                        speed = speed,
                                        onSpeedChange = onSpeedChange,
                                        containerColor = dockTileBg,
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                        showIcon = false,
                                        shape = leftTileShape,
                                        fillTile = true,
                                        interactionSource = speedInteraction,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        },
                        menuContent = {},
                    )

                    customItem(
                        buttonGroupContent = {
                            Surface(
                                onClick = onOpenSettings,
                                interactionSource = tuneInteraction,
                                shape = centerTileShape,
                                color = dockTileBg,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .animateWidth(tuneInteraction)
                                    .scale(tuneScale)
                                    .clip(centerTileShape),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = stringResource(R.string.tts_open_settings),
                                        modifier = Modifier.size(23.dp),
                                    )
                                }
                            }
                        },
                        menuContent = {},
                    )

                    customItem(
                        buttonGroupContent = {
                            Surface(
                                onClick = onEnd,
                                interactionSource = closeInteraction,
                                shape = rightTileShape,
                                color = dockTileBg,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .animateWidth(closeInteraction)
                                    .scale(closeScale)
                                    .clip(rightTileShape),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.close),
                                        modifier = Modifier.size(23.dp),
                                    )
                                }
                            }
                        },
                        menuContent = {},
                    )
                }
            }
        }
    }
}

@Composable
private fun TtsScrubberWithTimestamps(
    chapterProgressProvider: () -> Float,
    elapsedChapterMsProvider: () -> Long,
    totalChapterMsProvider: () -> Long,
    bufferedRangesProvider: () -> List<ClosedFloatingPointRange<Float>>,
    hasChapterSentences: Boolean,
    isPlaying: Boolean,
    showLoadingRing: Boolean,
    onPageMutedInk: Color,
    onScrubFinished: (Float) -> Unit,
    engineBadge: @Composable () -> Unit,
    isAsymmetric: Boolean,
    leadingGap: Dp = 0.dp,
    leadingContent: (@Composable () -> Unit)? = null,
) {
    val chapterProgress = chapterProgressProvider()
    val elapsedChapterMs = elapsedChapterMsProvider()
    val totalChapterMs = totalChapterMsProvider()
    val bufferedRanges = bufferedRangesProvider()
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubProgress by remember { mutableFloatStateOf(chapterProgress) }
    val displayedProgress = if (isScrubbing) scrubProgress else chapterProgress
    val displayedElapsedMs = if (isScrubbing) (scrubProgress * totalChapterMs).toLong() else elapsedChapterMs
    val elapsedText = formatChapterTimestamp(displayedElapsedMs)
    val totalText = formatChapterTimestamp(totalChapterMs)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (isAsymmetric && leadingContent != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(leadingGap),
            ) {
                leadingContent()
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
                    thumbSize = 20.dp,
                    trackHeight = 6.dp,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "$elapsedText / $totalText",
                    style = MaterialTheme.typography.labelSmall,
                    color = onPageMutedInk,
                    maxLines = 1,
                    softWrap = false,
                )
                engineBadge()
            }
        } else {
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
                thumbSize = 20.dp,
                trackHeight = 6.dp,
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
                engineBadge()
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

@Composable
private fun HorizontalMiniPill(
    isPlaying: Boolean,
    isBuffering: Boolean,
    canSkipPrev: Boolean,
    canSkipNext: Boolean,
    speed: Float,
    progressProvider: () -> Float,
    bottomClearance: Dp,
    onSkipPrev: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onExpand: () -> Unit,
    onCollapseToCircle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val showLoadingRing = rememberDebouncedLoading(isBuffering)
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 26.dp.toPx() }
    var dragAccum by remember { mutableFloatStateOf(0f) }
    val isAmoled = LocalAmoledBlack.current || MaterialTheme.colorScheme.background == Color.Black
    val tintedSurfaces = rememberTintedSurfaceTokens()
    val containerColor = if (isAmoled) Color(0xFF0E0E11) else tintedSurfaces.dockOuter
    val tileBg = if (isAmoled) Color(0xFF1A1A20) else tintedSurfaces.dockTile
    val tonalElev = if (isAmoled) 0.dp else 4.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = 6.dp,
                bottom = bottomClearance + 4.dp,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            shape = CircleShape,
            color = containerColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = tonalElev,
            shadowElevation = 6.dp,
            modifier = Modifier
                .height(56.dp)
                .pointerInput(onExpand, onCollapseToCircle) {
                    detectVerticalDragGestures(
                        onDragStart = { dragAccum = 0f },
                        onDragEnd = {
                            when {
                                dragAccum <= -swipeThresholdPx -> onExpand()
                                dragAccum >= swipeThresholdPx -> onCollapseToCircle()
                            }
                            dragAccum = 0f
                        },
                        onDragCancel = { dragAccum = 0f },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            dragAccum += dragAmount
                        },
                    )
                },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val prevInteraction = remember { MutableInteractionSource() }
                val playInteraction = remember { MutableInteractionSource() }
                val nextInteraction = remember { MutableInteractionSource() }
                val expandInteraction = remember { MutableInteractionSource() }
                val prevPressed by prevInteraction.collectIsPressedAsState()
                val playPressed by playInteraction.collectIsPressedAsState()
                val nextPressed by nextInteraction.collectIsPressedAsState()
                val expandPressed by expandInteraction.collectIsPressedAsState()
                val prevScale by animateFloatAsState(
                    targetValue = if (prevPressed) 0.96f else 1f,
                    animationSpec = M3Motion.spatialFast(),
                    label = "miniPillPrevScale",
                )
                val playScale by animateFloatAsState(
                    targetValue = if (playPressed) 0.96f else 1f,
                    animationSpec = M3Motion.spatialFast(),
                    label = "miniPillPlayScale",
                )
                val nextScale by animateFloatAsState(
                    targetValue = if (nextPressed) 0.96f else 1f,
                    animationSpec = M3Motion.spatialFast(),
                    label = "miniPillNextScale",
                )
                val expandScale by animateFloatAsState(
                    targetValue = if (expandPressed) 0.96f else 1f,
                    animationSpec = M3Motion.spatialFast(),
                    label = "miniPillExpandScale",
                )

                // Skip Previous
                Surface(
                    onClick = onSkipPrev,
                    enabled = canSkipPrev,
                    interactionSource = prevInteraction,
                    shape = CircleShape,
                    color = tileBg.copy(alpha = if (canSkipPrev) 1f else 0.42f),
                    contentColor = MaterialTheme.colorScheme.onSurface.copy(
                        alpha = if (canSkipPrev) 1f else 0.38f,
                    ),
                    modifier = Modifier
                        .size(38.dp)
                        .scale(prevScale)
                        .clip(CircleShape),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = stringResource(R.string.tts_action_prev),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // Play / Pause with outer wavy circular progress ring
                Surface(
                    onClick = onTogglePlayPause,
                    interactionSource = playInteraction,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(44.dp)
                        .scale(playScale)
                        .clip(CircleShape),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (showLoadingRing) {
                            ExpressiveLoadingIndicator(
                                modifier = Modifier.size(42.dp),
                                strokeWidth = 2.6.dp,
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                            )
                        } else {
                            ExpressiveLoadingIndicator(
                                progress = { progressProvider().coerceIn(0f, 1f) },
                                modifier = Modifier.size(42.dp),
                                strokeWidth = 2.6.dp,
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                            )
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) {
                                    stringResource(R.string.tts_action_pause)
                                } else {
                                    stringResource(R.string.tts_action_play)
                                },
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                // Skip Next
                Surface(
                    onClick = onSkipNext,
                    enabled = canSkipNext,
                    interactionSource = nextInteraction,
                    shape = CircleShape,
                    color = tileBg.copy(alpha = if (canSkipNext) 1f else 0.42f),
                    contentColor = MaterialTheme.colorScheme.onSurface.copy(
                        alpha = if (canSkipNext) 1f else 0.38f,
                    ),
                    modifier = Modifier
                        .size(38.dp)
                        .scale(nextScale)
                        .clip(CircleShape),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = stringResource(R.string.tts_action_next),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // Hold-to-slide or tap speed shortcut pill
                GboardSpeedPill(
                    speed = speed,
                    onSpeedChange = onSpeedChange,
                    containerColor = tileBg,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    showIcon = false,
                    shape = CircleShape,
                    fillTile = false,
                    modifier = Modifier.height(38.dp),
                )

                // Expand chevron-up button
                Surface(
                    onClick = onExpand,
                    interactionSource = expandInteraction,
                    shape = CircleShape,
                    color = tileBg,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(38.dp)
                        .scale(expandScale)
                        .clip(CircleShape),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Expand player",
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CornerCirclePlayButton(
    isPlaying: Boolean,
    isBuffering: Boolean,
    progressProvider: () -> Float,
    bottomClearance: Dp,
    onTogglePlayPause: () -> Unit,
    onSwipeUpRestore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val showLoadingRing = rememberDebouncedLoading(isBuffering)
    val density = LocalDensity.current
    val restoreThresholdPx = with(density) { 24.dp.toPx() }
    var dragAccum by remember { mutableFloatStateOf(0f) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = M3Motion.spatialFast(),
        label = "cornerCirclePressScale",
    )
    val isAmoled = LocalAmoledBlack.current || MaterialTheme.colorScheme.background == Color.Black

    Box(
        modifier = modifier.padding(
            end = 16.dp,
            bottom = bottomClearance,
            start = 6.dp,
            top = 6.dp,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            onClick = onTogglePlayPause,
            interactionSource = interactionSource,
            shape = CircleShape,
            color = if (isAmoled) Color(0xFF0E0E11) else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f),
            contentColor = MaterialTheme.colorScheme.primary,
            tonalElevation = if (isAmoled) 0.dp else 4.dp,
            shadowElevation = 6.dp,
            modifier = Modifier
                .size(52.dp)
                .scale(pressScale)
                .pointerInput(onSwipeUpRestore) {
                    detectVerticalDragGestures(
                        onDragStart = { dragAccum = 0f },
                        onDragEnd = {
                            if (dragAccum <= -restoreThresholdPx) {
                                onSwipeUpRestore()
                            }
                            dragAccum = 0f
                        },
                        onDragCancel = { dragAccum = 0f },
                        onVerticalDrag = { change, dragAmount ->
                            if (dragAmount < 0f || dragAccum < 0f) {
                                change.consume()
                                dragAccum += dragAmount
                            }
                        },
                    )
                },
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (showLoadingRing) {
                    ExpressiveLoadingIndicator(
                        modifier = Modifier.size(46.dp),
                        strokeWidth = 2.8.dp,
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                    )
                } else {
                    ExpressiveLoadingIndicator(
                        progress = { progressProvider().coerceIn(0f, 1f) },
                        modifier = Modifier.size(46.dp),
                        strokeWidth = 2.6.dp,
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                    )
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) {
                            stringResource(R.string.tts_action_pause)
                        } else {
                            stringResource(R.string.tts_action_play)
                        },
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LandscapeFloatingTtsCapsule(
    ttsPlayStatus: TtsPlaybackStatus,
    isBuffering: Boolean,
    chapterProgressProvider: () -> Float,
    bufferedRangesProvider: () -> List<ClosedFloatingPointRange<Float>>,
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
    val chapterProgress = chapterProgressProvider()
    val bufferedRanges = bufferedRangesProvider()
    val isPlaying = ttsPlayStatus.isPlaying
    val isPendingPlay = ttsPlayStatus == TtsPlaybackStatus.PENDING_PLAYING
    val rawLoading = isPendingPlay || isBuffering
    val showLoadingRing = rememberDebouncedLoading(rawLoading)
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
                onClick = { if (isPlaying) onPause() else if (!rawLoading) onPlay() },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (showLoadingRing) {
                        ExpressiveLoadingIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.34f),
                            strokeWidth = 2.4.dp,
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
                    engine = activeEngine,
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

private fun engineFamilyIcon(engine: TTSEngineType): androidx.compose.ui.graphics.vector.ImageVector {
    return when (engine) {
        TTSEngineType.GEMINI -> Icons.Rounded.AutoAwesome
        TTSEngineType.EDGE_TTS -> Icons.Rounded.GraphicEq
        TTSEngineType.OFFLINE_NEURAL_AI -> Icons.Rounded.Memory
        TTSEngineType.SYSTEM -> Icons.Rounded.Smartphone
    }
}

private fun loadRecentVoiceIds(context: Context, key: String): List<String> {
    return runCatching {
        context.applicationContext
            .getSharedPreferences("tts_player_ui_prefs", Context.MODE_PRIVATE)
            .getString(key, "")
            .orEmpty()
            .split("|")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }.getOrDefault(emptyList())
}

private fun recordRecentVoiceId(context: Context, key: String, voiceId: String) {
    if (voiceId.isBlank()) return
    runCatching {
        val prefs = context.applicationContext
            .getSharedPreferences("tts_player_ui_prefs", Context.MODE_PRIVATE)
        val existing = prefs.getString(key, "").orEmpty()
            .split("|")
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != voiceId }
        val updated = (listOf(voiceId) + existing).take(6)
        prefs.edit().putString(key, updated.joinToString("|")).apply()
    }
}

private fun <T> rankVoicesSmart(
    allVoices: List<T>,
    activeId: String?,
    recentIds: List<String>,
    idOf: (T) -> String,
): List<T> {
    if (allVoices.isEmpty()) return emptyList()
    val ordered = ArrayList<T>(allVoices.size)
    val seen = HashSet<String>()
    if (!activeId.isNullOrBlank()) {
        allVoices.firstOrNull { idOf(it) == activeId }?.let {
            ordered.add(it)
            seen.add(idOf(it))
        }
    }
    for (rid in recentIds) {
        if (rid in seen) continue
        allVoices.firstOrNull { idOf(it) == rid }?.let {
            ordered.add(it)
            seen.add(rid)
        }
    }
    for (v in allVoices) {
        val id = idOf(v)
        if (id !in seen) {
            ordered.add(v)
            seen.add(id)
        }
    }
    return ordered
}

private enum class QuickSwitcherTab(
    val title: String,
    val subtitle: String,
) {
    MICROSOFT("Microsoft", "Free · Online"),
    GEMINI("Gemini AI", "Natural · API Key"),
    OFFLINE("Offline", "No Internet"),
}

private fun tabForEngine(engine: TTSEngineType): QuickSwitcherTab = when (engine) {
    TTSEngineType.EDGE_TTS -> QuickSwitcherTab.MICROSOFT
    TTSEngineType.GEMINI -> QuickSwitcherTab.GEMINI
    TTSEngineType.OFFLINE_NEURAL_AI, TTSEngineType.SYSTEM -> QuickSwitcherTab.OFFLINE
}

@Composable
private fun GeminiApiKeyDialog(
    onDismiss: () -> Unit,
    onSaveKey: (String) -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var apiKeyDraft by remember { mutableStateOf("") }

    fun saveSanitizedKey() {
        val cleaned = apiKeyDraft.trim().replace(Regex("\\s+"), "")
        if (cleaned.isNotEmpty()) {
            keyboardController?.hide()
            focusManager.clearFocus()
            onSaveKey(cleaned)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 6.dp,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Key,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Text(
                                text = "Add Gemini API Key",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Surface(
                            onClick = {
                                runCatching { uriHandler.openUri("https://aistudio.google.com/apikey") }
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "Get free key",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                    }

                    // Plain-English 3-step guide
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "1. Sign in to Google AI Studio & accept terms",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "2. Tap \"Create API key\" and copy it",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "3. Paste below and tap Save",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    TextField(
                        value = apiKeyDraft,
                        onValueChange = { apiKeyDraft = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.tts_gemini_api_key_placeholder),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { saveSanitizedKey() }),
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                    val pasted = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)
                                        ?.toString()
                                        ?.trim()
                                        ?.replace(Regex("\\s+"), "")
                                        .orEmpty()
                                    if (pasted.isNotEmpty()) apiKeyDraft = pasted
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentPaste,
                                    contentDescription = "Paste API key",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent,
                            errorIndicatorColor = Color.Transparent,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(text = stringResource(R.string.cancel))
                        }
                        Button(
                            onClick = { saveSanitizedKey() },
                            enabled = apiKeyDraft.trim().replace(Regex("\\s+"), "").isNotEmpty(),
                            shape = CircleShape,
                        ) {
                            Text(
                                text = "Save Key",
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EngineQuickSwitcherPopover(
    expanded: Boolean,
    activeEngine: TTSEngineType,
    liveGeminiModel: String,
    geminiApiKey: String = "",
    ttsPrefs: TtsPreferences? = null,
    downloadedVoiceTags: Set<String> = emptySet(),
    localTtsModels: List<TTSModelData> = emptyList(),
    dualVoiceEnabled: Boolean = false,
    showDualVoiceToggle: Boolean = activeEngine == TTSEngineType.GEMINI,
    playingPreviewVoiceId: String? = null,
    loadingPreviewVoiceId: String? = null,
    onSelectEngine: (TTSEngineType) -> Unit,
    onSelectGeminiModel: (String) -> Unit,
    onRequestAddGeminiKey: () -> Unit = {},
    onSaveGeminiApiKey: (String) -> Unit = {},
    onSelectGeminiVoice: (String) -> Unit = {},
    onSelectEdgeVoice: (String) -> Unit = {},
    onSelectOfflineModel: (TTSModelData) -> Unit = {},
    onOpenOfflineModels: () -> Unit = {},
    onToggleGeminiPreview: (com.wxn.reader.util.tts.GeminiVoiceOption) -> Unit = {},
    onToggleEdgePreview: (com.wxn.reader.util.tts.EdgeVoiceOption) -> Unit = {},
    onToggleDualVoice: () -> Unit = {},
    onOpenAllSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (!expanded) return
    val density = LocalDensity.current
    val provider = remember(density) {
        val gapPx = with(density) { 12.dp.roundToPx() }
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
        val bloomProgress = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            bloomProgress.animateTo(1f, animationSpec = M3Motion.spatialFast())
        }
        Box(
            modifier = Modifier.graphicsLayer {
                val p = bloomProgress.value
                transformOrigin = TransformOrigin(0.5f, 1f)
                val s = 0.90f + 0.10f * p
                scaleX = s
                scaleY = s
                alpha = p.coerceIn(0f, 1f)
            },
        ) {
            EngineQuickSwitcherPanel(
                activeEngine = activeEngine,
                liveGeminiModel = liveGeminiModel,
                geminiApiKey = geminiApiKey,
                ttsPrefs = ttsPrefs,
                downloadedVoiceTags = downloadedVoiceTags,
                localTtsModels = localTtsModels,
                dualVoiceEnabled = dualVoiceEnabled,
                showDualVoiceToggle = showDualVoiceToggle,
                playingPreviewVoiceId = playingPreviewVoiceId,
                loadingPreviewVoiceId = loadingPreviewVoiceId,
                onSelectEngine = onSelectEngine,
                onSelectGeminiModel = onSelectGeminiModel,
                onRequestAddGeminiKey = onRequestAddGeminiKey,
                onSaveGeminiApiKey = onSaveGeminiApiKey,
                onSelectGeminiVoice = onSelectGeminiVoice,
                onSelectEdgeVoice = onSelectEdgeVoice,
                onSelectOfflineModel = onSelectOfflineModel,
                onOpenOfflineModels = onOpenOfflineModels,
                onToggleGeminiPreview = onToggleGeminiPreview,
                onToggleEdgePreview = onToggleEdgePreview,
                onToggleDualVoice = onToggleDualVoice,
                onOpenAllSettings = onOpenAllSettings,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun EngineQuickSwitcherPanel(
    activeEngine: TTSEngineType,
    liveGeminiModel: String,
    geminiApiKey: String = "",
    ttsPrefs: TtsPreferences? = null,
    downloadedVoiceTags: Set<String> = emptySet(),
    localTtsModels: List<TTSModelData> = emptyList(),
    dualVoiceEnabled: Boolean = false,
    showDualVoiceToggle: Boolean = activeEngine == TTSEngineType.GEMINI,
    playingPreviewVoiceId: String? = null,
    loadingPreviewVoiceId: String? = null,
    initialAllVoicesExpanded: Boolean = false,
    onSelectEngine: (TTSEngineType) -> Unit = {},
    onSelectGeminiModel: (String) -> Unit = {},
    onRequestAddGeminiKey: () -> Unit = {},
    onSaveGeminiApiKey: (String) -> Unit = {},
    onSelectGeminiVoice: (String) -> Unit = {},
    onSelectEdgeVoice: (String) -> Unit = {},
    onSelectOfflineModel: (TTSModelData) -> Unit = {},
    onOpenOfflineModels: () -> Unit = {},
    onToggleGeminiPreview: (com.wxn.reader.util.tts.GeminiVoiceOption) -> Unit = {},
    onToggleEdgePreview: (com.wxn.reader.util.tts.EdgeVoiceOption) -> Unit = {},
    onToggleDualVoice: () -> Unit = {},
    onOpenAllSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var selectedTab by remember(activeEngine) { mutableStateOf(tabForEngine(activeEngine)) }
    var showAllVoices by remember(selectedTab) { mutableStateOf(initialAllVoicesExpanded) }

    var recentGeminiIds by remember {
        mutableStateOf(loadRecentVoiceIds(context, "recent_gemini_voices"))
    }
    var recentEdgeIds by remember {
        mutableStateOf(loadRecentVoiceIds(context, "recent_edge_voices"))
    }

    val isGeminiMissingKey = selectedTab == QuickSwitcherTab.GEMINI && geminiApiKey.isBlank()
    val tintedSurfaces = rememberTintedSurfaceTokens()
    val outerShape = RoundedCornerShape(24.dp)
    val innerCardShape = RoundedCornerShape(16.dp) // concentric: 24dp outer - 8dp padding = 16dp inner
    val innerCardColor = tintedSurfaces.popoverCard

    // Hoist ALL M3 1.5.0 ButtonGroup shapes, colors, and typography above ButtonGroupScope
    val colorScheme = MaterialTheme.colorScheme
    val isLightSurface = colorScheme.surface.luminance() > 0.5f
    val connectedSpace = ButtonGroupDefaults.ConnectedSpaceBetween
    val tabLeadingShapes = ButtonGroupDefaults.connectedLeadingButtonShapes()
    val tabMiddleShapes = ButtonGroupDefaults.connectedMiddleButtonShapes()
    val tabTrailingShapes = ButtonGroupDefaults.connectedTrailingButtonShapes()
    val tabToggleColors = ToggleButtonDefaults.colors(
        containerColor = if (isLightSurface) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerHighest,
        contentColor = colorScheme.onSurfaceVariant,
        checkedContainerColor = colorScheme.primaryContainer,
        checkedContentColor = colorScheme.onPrimaryContainer,
    )
    val tabTitleStyle = MaterialTheme.typography.labelMedium
    val tabSubStyle = MaterialTheme.typography.labelSmall
    val tabInteractions = remember { List(QuickSwitcherTab.entries.size) { MutableInteractionSource() } }

    val modelLeadingShapes = ButtonGroupDefaults.connectedLeadingButtonShapes()
    val modelTrailingShapes = ButtonGroupDefaults.connectedTrailingButtonShapes()
    val modelToggleColors = ToggleButtonDefaults.colors(
        containerColor = if (isLightSurface) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerHighest,
        contentColor = colorScheme.onSurfaceVariant,
        checkedContainerColor = colorScheme.primary,
        checkedContentColor = colorScheme.onPrimary,
    )
    val modelLabelStyle = MaterialTheme.typography.labelMedium

    Surface(
        shape = outerShape,
        color = tintedSurfaces.popoverOuter,
        contentColor = colorScheme.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = 10.dp,
        modifier = modifier
            .widthIn(min = 296.dp, max = 348.dp)
            .animateContentSize(animationSpec = M3Motion.spatialDefault()),
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Card 1: Clean 3-tab selector — Microsoft | Gemini AI | Offline
            Surface(
                shape = innerCardShape,
                color = innerCardColor,
            ) {
                ButtonGroup(
                    overflowIndicator = {},
                    horizontalArrangement = Arrangement.spacedBy(connectedSpace),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(6.dp),
                ) {
                    QuickSwitcherTab.entries.forEachIndexed { index, tab ->
                        val isSelected = selectedTab == tab
                        val interaction = tabInteractions[index]
                        val shapes = when (index) {
                            0 -> tabLeadingShapes
                            QuickSwitcherTab.entries.lastIndex -> tabTrailingShapes
                            else -> tabMiddleShapes
                        }
                        customItem(
                            buttonGroupContent = {
                                ToggleButton(
                                    checked = isSelected,
                                    onCheckedChange = {
                                        selectedTab = tab
                                        when (tab) {
                                            QuickSwitcherTab.MICROSOFT -> if (activeEngine != TTSEngineType.EDGE_TTS) {
                                                onSelectEngine(TTSEngineType.EDGE_TTS)
                                            }
                                            QuickSwitcherTab.GEMINI -> if (activeEngine != TTSEngineType.GEMINI) {
                                                onSelectEngine(TTSEngineType.GEMINI)
                                            }
                                            QuickSwitcherTab.OFFLINE -> if (activeEngine != TTSEngineType.OFFLINE_NEURAL_AI && activeEngine != TTSEngineType.SYSTEM) {
                                                onSelectEngine(
                                                    if (localTtsModels.isNotEmpty()) TTSEngineType.OFFLINE_NEURAL_AI else TTSEngineType.SYSTEM
                                                )
                                            }
                                        }
                                    },
                                    interactionSource = interaction,
                                    shapes = shapes,
                                    colors = tabToggleColors,
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .animateWidth(interaction),
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(1.dp),
                                    ) {
                                        Text(
                                            text = tab.title,
                                            style = tabTitleStyle,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                        Text(
                                            text = tab.subtitle,
                                            style = tabSubStyle.copy(fontSize = 9.sp),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            },
                            menuContent = {},
                        )
                    }
                }
            }

            // First-Time Gemini Setup Card (opens IME-safe Dialog instead of typing inside Popup)
            if (isGeminiMissingKey) {
                Surface(
                    shape = innerCardShape,
                    color = innerCardColor,
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = colorScheme.primaryContainer,
                                    contentColor = colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(28.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Key,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = "Gemini AI Setup",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            Surface(
                                onClick = {
                                    runCatching { uriHandler.openUri("https://aistudio.google.com/apikey") }
                                },
                                shape = CircleShape,
                                color = colorScheme.secondaryContainer,
                                contentColor = colorScheme.onSecondaryContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = "Get free key",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            text = "Add a free Google AI Studio key to unlock expressive Gemini AI voices.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = onRequestAddGeminiKey,
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Add API Key",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            // Unified Offline Tab: Instant Phone Voices + HD Offline Voices
            if (selectedTab == QuickSwitcherTab.OFFLINE) {
                Surface(
                    shape = innerCardShape,
                    color = innerCardColor,
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // Section 1: Instant Phone Voices (Android System TTS)
                        Text(
                            text = "Instant Phone Voices",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface,
                        )
                        val isSystemSelected = activeEngine == TTSEngineType.SYSTEM
                        Surface(
                            onClick = { onSelectEngine(TTSEngineType.SYSTEM) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSystemSelected) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh,
                            contentColor = if (isSystemSelected) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Smartphone,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Column {
                                        Text(
                                            text = "Phone Voice",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = "Ready Now · Basic",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSystemSelected) {
                                                colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                            } else {
                                                colorScheme.onSurfaceVariant
                                            },
                                        )
                                    }
                                }
                                if (isSystemSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        // Section 2: HD Offline Voices (sherpa-onnx)
                        Text(
                            text = "HD Offline Voices",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        Text(
                            text = "Natural · One-Time Download",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                        if (localTtsModels.isEmpty()) {
                            Text(
                                text = stringResource(R.string.tts_no_offline_model_downloaded),
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                            )
                        } else {
                            localTtsModels.take(3).forEach { model ->
                                val isModelSelected = activeEngine == TTSEngineType.OFFLINE_NEURAL_AI &&
                                    ttsPrefs?.selectedTTSModel == model.name
                                Surface(
                                    onClick = {
                                        onSelectOfflineModel(model)
                                        if (activeEngine != TTSEngineType.OFFLINE_NEURAL_AI) {
                                            onSelectEngine(TTSEngineType.OFFLINE_NEURAL_AI)
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isModelSelected) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh,
                                    contentColor = if (isModelSelected) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Memory,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Column {
                                                Text(
                                                    text = model.name,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = model.locale,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isModelSelected) {
                                                        colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                                    } else {
                                                        colorScheme.onSurfaceVariant
                                                    },
                                                )
                                            }
                                        }
                                        if (isModelSelected) {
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

                        OutlinedButton(
                            onClick = onOpenOfflineModels,
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.tts_manage_offline_models),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            // Card 2: Model selector (Gemini only) — native M3 1.5.0 Connected ToggleButton group
            if (selectedTab == QuickSwitcherTab.GEMINI && !isGeminiMissingKey) {
                Surface(
                    shape = innerCardShape,
                    color = innerCardColor,
                ) {
                    val modelOptions = listOf(
                        Triple(GeminiTtsClient.MODEL_FLASH_LITE, "Lite", Icons.Rounded.Bolt),
                        Triple(GeminiTtsClient.MODEL_FLASH, "Flash", Icons.Rounded.AutoAwesome),
                    )
                    val modelInteractions = remember { List(modelOptions.size) { MutableInteractionSource() } }
                    ButtonGroup(
                        overflowIndicator = {},
                        horizontalArrangement = Arrangement.spacedBy(connectedSpace),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(6.dp),
                    ) {
                        modelOptions.forEachIndexed { index, (modelId, shortLabel, icon) ->
                            val isLive = liveGeminiModel == modelId
                            val interaction = modelInteractions[index]
                            val shapes = if (index == 0) modelLeadingShapes else modelTrailingShapes
                            customItem(
                                buttonGroupContent = {
                                    ToggleButton(
                                        checked = isLive,
                                        onCheckedChange = { onSelectGeminiModel(modelId) },
                                        interactionSource = interaction,
                                        shapes = shapes,
                                        colors = modelToggleColors,
                                        modifier = Modifier
                                            .weight(1f)
                                            .animateWidth(interaction),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                        ) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp),
                                            )
                                            Text(
                                                text = shortLabel,
                                                style = modelLabelStyle,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                },
                                menuContent = {},
                            )
                        }
                    }
                }
            }

            // Card 3: Smart-ranked Voices + inline All Voices toggle + soft tonal preview buttons
            if ((selectedTab == QuickSwitcherTab.GEMINI && !isGeminiMissingKey) || selectedTab == QuickSwitcherTab.MICROSOFT) {
                Surface(
                    shape = innerCardShape,
                    color = innerCardColor,
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (selectedTab == QuickSwitcherTab.GEMINI) {
                            val currentGeminiId = ttsPrefs?.geminiVoice ?: TtsPreferences.DEFAULT_GEMINI_VOICE
                            val initialGeminiId = remember(activeEngine) { currentGeminiId }
                            val initialGeminiRecents = remember(activeEngine) { recentGeminiIds }
                            val rankedGemini = remember(activeEngine) {
                                rankVoicesSmart(
                                    allVoices = TtsVoiceCatalog.geminiVoices,
                                    activeId = initialGeminiId,
                                    recentIds = initialGeminiRecents,
                                    idOf = { it.id },
                                )
                            }
                            val visibleGemini = if (showAllVoices) rankedGemini else rankedGemini.take(3)
                            val voiceContent: @Composable (com.wxn.reader.util.tts.GeminiVoiceOption) -> Unit = { voice ->
                                val selected = voice.id == currentGeminiId
                                val isPreviewing = playingPreviewVoiceId == voice.id
                                val isLoadingPrev = loadingPreviewVoiceId == voice.id
                                val isSaved = downloadedVoiceTags.any {
                                    it.equals("GEMINI:${voice.id}", ignoreCase = true)
                                }
                                Surface(
                                    onClick = {
                                        recordRecentVoiceId(context, "recent_gemini_voices", voice.id)
                                        recentGeminiIds = loadRecentVoiceIds(context, "recent_gemini_voices")
                                        onSelectGeminiVoice(voice.id)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        Color.Transparent
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 6.dp),
                                            verticalArrangement = Arrangement.spacedBy(1.dp),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                Text(
                                                    text = voice.displayName,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (isSaved) {
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    ) {
                                                        Text(
                                                            text = "Saved",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = voice.styleHint,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        SoftTonalPreviewButton(
                                            isPreviewing = isPreviewing,
                                            isLoading = isLoadingPrev,
                                            onClick = { onToggleGeminiPreview(voice) },
                                        )
                                    }
                                }
                            }

                            if (showAllVoices) {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 196.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    items(visibleGemini, key = { it.id }) { voice ->
                                        voiceContent(voice)
                                    }
                                }
                            } else {
                                visibleGemini.forEach { voice -> voiceContent(voice) }
                            }
                        } else {
                            val currentEdgeId = ttsPrefs?.edgeVoice ?: TtsPreferences.DEFAULT_EDGE_VOICE
                            val initialEdgeId = remember(activeEngine) { currentEdgeId }
                            val initialEdgeRecents = remember(activeEngine) { recentEdgeIds }
                            val rankedEdge = remember(activeEngine) {
                                rankVoicesSmart(
                                    allVoices = TtsVoiceCatalog.edgeVoices,
                                    activeId = initialEdgeId,
                                    recentIds = initialEdgeRecents,
                                    idOf = { it.shortName },
                                )
                            }
                            val visibleEdge = if (showAllVoices) rankedEdge else rankedEdge.take(3)
                            val edgeContent: @Composable (com.wxn.reader.util.tts.EdgeVoiceOption) -> Unit = { voice ->
                                val selected = voice.shortName == currentEdgeId
                                val isPreviewing = playingPreviewVoiceId == voice.shortName
                                val isLoadingPrev = loadingPreviewVoiceId == voice.shortName
                                val isMultilingual = TtsVoiceCatalog.isMultilingualEdgeVoice(voice.shortName)
                                val isSaved = downloadedVoiceTags.any {
                                    it.equals("EDGE_TTS:${voice.shortName}", ignoreCase = true)
                                }
                                Surface(
                                    onClick = {
                                        recordRecentVoiceId(context, "recent_edge_voices", voice.shortName)
                                        recentEdgeIds = loadRecentVoiceIds(context, "recent_edge_voices")
                                        onSelectEdgeVoice(voice.shortName)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        Color.Transparent
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 6.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                Text(
                                                    text = voice.displayName,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (isSaved) {
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    ) {
                                                        Text(
                                                            text = "Saved",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                                        )
                                                    }
                                                }
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                Text(
                                                    text = voice.regionLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (selected) {
                                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (isMultilingual) {
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    ) {
                                                        Text(
                                                            text = "Multilingual",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 0.5.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        SoftTonalPreviewButton(
                                            isPreviewing = isPreviewing,
                                            isLoading = isLoadingPrev,
                                            onClick = { onToggleEdgePreview(voice) },
                                        )
                                    }
                                }
                            }

                            if (showAllVoices) {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 196.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    items(visibleEdge, key = { it.shortName }) { voice ->
                                        edgeContent(voice)
                                    }
                                }
                            } else {
                                visibleEdge.forEach { voice -> edgeContent(voice) }
                            }
                        }

                        // Inline All Voices ▾ toggle inside the popover
                        Surface(
                            onClick = { showAllVoices = !showAllVoices },
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Transparent,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = if (showAllVoices) "Show Less" else "All Voices",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Icon(
                                    imageVector = if (showAllVoices) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }

                        // Dialogue Cast strictly Gemini-only
                        if (selectedTab == QuickSwitcherTab.GEMINI && showDualVoiceToggle) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp, start = 4.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Forum,
                                        contentDescription = null,
                                        tint = if (dualVoiceEnabled) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.tts_dialogue_cast),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                                Switch(
                                    checked = dualVoiceEnabled,
                                    onCheckedChange = { onToggleDualVoice() },
                                    thumbContent = {
                                        Icon(
                                            imageVector = if (dualVoiceEnabled) Icons.Rounded.Check else Icons.Rounded.Close,
                                            contentDescription = null,
                                            modifier = Modifier.size(SwitchDefaults.IconSize),
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Card 4: Full Audio Settings shortcut
            Surface(
                onClick = onOpenAllSettings,
                shape = innerCardShape,
                color = innerCardColor,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.tts_all_voices_setup),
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

@Composable
private fun SoftTonalPreviewButton(
    isPreviewing: Boolean,
    isLoading: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (isPreviewing) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
        contentColor = if (isPreviewing) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSecondaryContainer
        },
        modifier = Modifier.size(30.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            when {
                isLoading -> ExpressiveLoadingIndicator(
                    modifier = Modifier.size(18.dp),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    trackColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.32f),
                    strokeWidth = 2.dp,
                )
                isPreviewing -> Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = "Stop preview",
                    modifier = Modifier.size(16.dp),
                )
                else -> Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Preview",
                    modifier = Modifier.size(18.dp),
                )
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
                imageVector = Icons.Rounded.Forum,
                contentDescription = stringResource(R.string.tts_dialogue_cast),
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = stringResource(R.string.tts_dialogue_cast),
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
    engine: TTSEngineType,
    label: String,
    onClick: () -> Unit,
) {
    val tintedSurfaces = rememberTintedSurfaceTokens()
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = tintedSurfaces.dockTile,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = engineFamilyIcon(engine),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun CircularTransportButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    enabled: Boolean,
    size: Dp,
    iconSize: Dp = if (size >= 44.dp) 24.dp else 20.dp,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val useTertiaryAccent = remember(cs.primary, cs.tertiary) {
        hasDistinctAccentHue(cs.primary, cs.tertiary)
    }
    val enabledContainer = if (useTertiaryAccent) {
        cs.tertiaryContainer
    } else {
        lerp(cs.secondaryContainer, cs.primaryContainer, 0.28f)
    }
    val enabledContent = if (useTertiaryAccent) {
        cs.onTertiaryContainer
    } else {
        cs.onSecondaryContainer
    }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.90f else 1f,
        animationSpec = M3Motion.spatialFast(),
        label = "transportPressBounce",
    )
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = CircleShape,
        color = if (enabled) {
            enabledContainer
        } else {
            cs.surfaceContainerHigh
        },
        contentColor = if (enabled) {
            enabledContent
        } else {
            cs.onSurface.copy(alpha = 0.38f)
        },
        modifier = modifier
            .scale(scale)
            .size(size),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(iconSize),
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

private fun formatSleepTimerLabel(playTimes: Float, unsetLabel: String): String {
    if (playTimes <= 0.01f) return unsetLabel
    // playTimes is stored in hours (0.0f..2.0f); defensively format values > 2.5f as raw minutes
    val totalMinutes = if (playTimes > TtsNavigator.TTS_PLAY_MAX_TIMES + 0.5f) {
        round(playTimes).toInt()
    } else {
        round(playTimes * 60f).toInt()
    }
    if (totalMinutes <= 0) return unsetLabel
    val hours = totalMinutes / 60
    val mins = totalMinutes % 60
    return when {
        hours > 0 && mins > 0 -> "${hours}h ${mins}m"
        hours > 0 -> "${hours}h"
        else -> "${mins}m"
    }
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)
@Composable
internal fun TtsSettingsCardContent(
    ttsPrefs: TtsPreferences?,
    ttsState: com.wxn.reader.service.TtsState? = null,
    geminiModelCapacity: Map<String, GeminiModelCapacity> = emptyMap(),
    speed: Float,
    playTimes: Float,
    language: LanguageInfo? = null,
    pageBackgroundColor: Color = Color.Unspecified,
    activeChapterOfflineState: OfflineChapterDownloadState = OfflineChapterDownloadState.NotDownloaded,
    isDownloadsPaused: Boolean = false,
    onDownloadChapterClick: () -> Unit = {},
    onEngineSelect: (TTSEngineType) -> Unit = {},
    onGeminiModelSelect: (String) -> Unit = {},
    onPlayerButtonStyleChange: (PlayerButtonStyle) -> Unit = {},
    onHighlightStyleChange: (TtsHighlightStyle) -> Unit = {},
    onLiveWordHighlightChange: (Boolean) -> Unit = {},
    onAutoScrollChange: (Boolean) -> Unit = {},
    onHighlightSyncOffsetChange: (Float) -> Unit = {},
    onSpeedChange: (Float) -> Unit = {},
    onPlayTimeChange: (Float) -> Unit = {},
    onOpenVoicePicker: () -> Unit = {},
    onOpenLanguagePicker: () -> Unit = {},
    onOpenOfflineModels: () -> Unit = {},
    onOpenAllAudioSettings: () -> Unit = {},
    onBack: () -> Unit = {},
) {
    val tintedSurfaces = rememberTintedSurfaceTokens()
    val bentoCardColor = tintedSurfaces.bentoCard
    val bentoCardShape = RoundedCornerShape(20.dp)
    val unsetLabel = stringResource(R.string.tts_time_unlimit)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Header row: expressive tight-tracked Audio Controls title + stateful Download Chapter pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.tts_settings_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
                color = MaterialTheme.colorScheme.onSurface,
            )

            OfflineChapterQuickPill(
                state = activeChapterOfflineState,
                isPaused = isDownloadsPaused,
                onClick = onDownloadChapterClick,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Bento Card 1: Playback Timing (Sync Offset + Sleep Timer + Auto-Scroll)
            Surface(
                shape = bentoCardShape,
                color = bentoCardColor,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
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
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.25).sp,
                            )
                            Text(
                                text = offsetLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Slider(
                            value = syncOffsetPreview,
                            onValueChange = { syncOffsetPreview = it },
                            onValueChangeFinished = { onHighlightSyncOffsetChange(syncOffsetPreview) },
                            valueRange = -2.0f..2.0f,
                            steps = 39,
                            thumbSize = 20.dp,
                            trackHeight = 8.dp,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    // Sleep Timer slider (chunky M3 1.5.0 track, rounded minute formatting e.g. 30m)
                    val timerLabel = formatSleepTimerLabel(playTimes, unsetLabel)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Sleep Timer",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.25).sp,
                            )
                            Text(
                                text = timerLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (playTimes > 0.01f) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Slider(
                            value = playTimes.coerceIn(TtsNavigator.TTS_PLAY_MIN_TIMES, TtsNavigator.TTS_PLAY_MAX_TIMES),
                            onValueChange = onPlayTimeChange,
                            valueRange = TtsNavigator.TTS_PLAY_MIN_TIMES..TtsNavigator.TTS_PLAY_MAX_TIMES,
                            steps = 7,
                            thumbSize = 20.dp,
                            trackHeight = 8.dp,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    // Auto-Scroll with Narration toggle (full-row hit target, concise 1-line subtitle)
                    val autoScrollOn = ttsPrefs?.autoScrollWithNarration ?: true
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .toggleable(
                                value = autoScrollOn,
                                role = Role.Switch,
                                onValueChange = onAutoScrollChange,
                            )
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.tts_auto_scroll_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.25).sp,
                            )
                            Text(
                                text = stringResource(R.string.tts_auto_scroll_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Switch(
                            checked = autoScrollOn,
                            onCheckedChange = null,
                            thumbContent = {
                                Icon(
                                    imageVector = if (autoScrollOn) Icons.Rounded.Check else Icons.Rounded.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(SwitchDefaults.IconSize),
                                )
                            },
                        )
                    }
                }
            }

            // Bento Card 2: Option B inline Mini Live Preview Card + 2x2 Highlight Style Selector Chips
            Surface(
                shape = bentoCardShape,
                color = bentoCardColor,
                modifier = Modifier.fillMaxWidth(),
            ) {
                val activeHighlight = ttsPrefs?.highlightStyle ?: TtsHighlightStyle.EXPRESSIVE_TYPE
                val liveWordHighlightOn = ttsPrefs?.liveWordHighlightEnabled ?: true
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.tts_highlight_style_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.25).sp,
                    )

                    HighlightStyleMiniPreviewCard(
                        activeStyle = activeHighlight,
                        pageBackgroundColor = pageBackgroundColor,
                        liveWordHighlightEnabled = liveWordHighlightOn,
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            HighlightStyleChip(
                                label = stringResource(R.string.tts_highlight_expressive_type),
                                selected = activeHighlight == TtsHighlightStyle.EXPRESSIVE_TYPE,
                                onClick = { onHighlightStyleChange(TtsHighlightStyle.EXPRESSIVE_TYPE) },
                                modifier = Modifier.weight(1f),
                            )
                            HighlightStyleChip(
                                label = stringResource(R.string.tts_highlight_focus_dimming),
                                selected = activeHighlight == TtsHighlightStyle.FOCUS_DIMMING,
                                onClick = { onHighlightStyleChange(TtsHighlightStyle.FOCUS_DIMMING) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            HighlightStyleChip(
                                label = stringResource(R.string.tts_highlight_soft_pill),
                                selected = activeHighlight == TtsHighlightStyle.SOFT_TONAL_PILL,
                                onClick = { onHighlightStyleChange(TtsHighlightStyle.SOFT_TONAL_PILL) },
                                modifier = Modifier.weight(1f),
                            )
                            HighlightStyleChip(
                                label = stringResource(R.string.tts_highlight_left_bar),
                                selected = activeHighlight == TtsHighlightStyle.LEFT_ACCENT_BAR,
                                onClick = { onHighlightStyleChange(TtsHighlightStyle.LEFT_ACCENT_BAR) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    // Compact full-row Live Word-Fill & Dance toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .toggleable(
                                value = liveWordHighlightOn,
                                role = Role.Switch,
                                onValueChange = onLiveWordHighlightChange,
                            )
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Live Word-Fill & Dance",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.25).sp,
                            )
                            Text(
                                text = "Word-by-word ink sweep & gentle lift",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Switch(
                            checked = liveWordHighlightOn,
                            onCheckedChange = null,
                            thumbContent = {
                                Icon(
                                    imageVector = if (liveWordHighlightOn) Icons.Rounded.Check else Icons.Rounded.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(SwitchDefaults.IconSize),
                                )
                            },
                        )
                    }
                }
            }

            // Bento Card 3: Clean Text-Only M3 1.5.0 Connected ToggleButton Player Layout
            Surface(
                shape = bentoCardShape,
                color = bentoCardColor,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.tts_player_layout_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.25).sp,
                    )
                    val activeLayout = ttsPrefs?.playerButtonStyle ?: PlayerButtonStyle.EXPRESSIVE_ASYMMETRIC
                    val layoutEntries = listOf(
                        PlayerButtonStyle.CLASSIC_CENTERED to stringResource(R.string.tts_player_layout_classic),
                        PlayerButtonStyle.EXPRESSIVE_ASYMMETRIC to stringResource(R.string.tts_player_layout_asymmetric),
                    )
                    val layoutInteractions = remember { List(layoutEntries.size) { MutableInteractionSource() } }
                    val leadingLayoutShapes = ButtonGroupDefaults.connectedLeadingButtonShapes()
                    val trailingLayoutShapes = ButtonGroupDefaults.connectedTrailingButtonShapes()
                    ButtonGroup(
                        overflowIndicator = {},
                        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        layoutEntries.forEachIndexed { index, (layoutStyle, label) ->
                            val selected = activeLayout == layoutStyle
                            val interaction = layoutInteractions[index]
                            val shapes = if (index == 0) {
                                leadingLayoutShapes
                            } else {
                                trailingLayoutShapes
                            }
                            customItem(
                                buttonGroupContent = {
                                    ToggleButton(
                                        checked = selected,
                                        onCheckedChange = { onPlayerButtonStyleChange(layoutStyle) },
                                        interactionSource = interaction,
                                        shapes = shapes,
                                        colors = ToggleButtonDefaults.colors(
                                            containerColor = if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHighest
                                            },
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            checkedContainerColor = MaterialTheme.colorScheme.primary,
                                            checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .animateWidth(interaction),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                        ) {
                                            if (selected) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                                letterSpacing = (-0.15).sp,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                },
                                menuContent = {},
                            )
                        }
                    }
                }
            }

            // Bento Card 4: All Audio Settings shortcut
            Surface(
                onClick = onOpenAllAudioSettings,
                shape = bentoCardShape,
                color = bentoCardColor,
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
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.2).sp,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HighlightStyleMiniPreviewCard(
    activeStyle: TtsHighlightStyle,
    pageBackgroundColor: Color,
    liveWordHighlightEnabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val resolvedPageBg = if (pageBackgroundColor == Color.Unspecified || pageBackgroundColor.alpha == 0f) {
        MaterialTheme.colorScheme.surfaceContainerLowest
    } else {
        pageBackgroundColor.copy(alpha = 1f)
    }
    val isLightPage = resolvedPageBg.luminance() > 0.5f
    val baseInk = if (isLightPage) Color(0xFF1C1B1F) else Color(0xFFECECEE)

    val contextAlpha by animateFloatAsState(
        targetValue = when (activeStyle) {
            TtsHighlightStyle.FOCUS_DIMMING -> 0.30f
            TtsHighlightStyle.EXPRESSIVE_TYPE -> 0.58f
            TtsHighlightStyle.SOFT_TONAL_PILL -> 0.62f
            TtsHighlightStyle.LEFT_ACCENT_BAR -> 0.60f
        },
        animationSpec = M3Motion.effectsDefault(),
        label = "previewContextAlpha",
    )
    val activeBg by animateColorAsState(
        targetValue = when (activeStyle) {
            TtsHighlightStyle.SOFT_TONAL_PILL -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
            TtsHighlightStyle.LEFT_ACCENT_BAR -> MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
            TtsHighlightStyle.EXPRESSIVE_TYPE -> MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
            TtsHighlightStyle.FOCUS_DIMMING -> Color.Transparent
        },
        animationSpec = M3Motion.effectsDefault(),
        label = "previewActiveBg",
    )
    val activeInk by animateColorAsState(
        targetValue = when (activeStyle) {
            TtsHighlightStyle.EXPRESSIVE_TYPE -> lerp(baseInk, MaterialTheme.colorScheme.primary, 0.55f)
            TtsHighlightStyle.SOFT_TONAL_PILL -> MaterialTheme.colorScheme.onPrimaryContainer
            TtsHighlightStyle.FOCUS_DIMMING -> baseInk
            TtsHighlightStyle.LEFT_ACCENT_BAR -> baseInk
        },
        animationSpec = M3Motion.effectsDefault(),
        label = "previewActiveInk",
    )
    val barWidth by animateDpAsState(
        targetValue = if (activeStyle == TtsHighlightStyle.LEFT_ACCENT_BAR) 3.dp else 0.dp,
        animationSpec = M3Motion.spatialFast(),
        label = "previewLeftBarWidth",
    )
    val pillCorner by animateDpAsState(
        targetValue = if (activeStyle == TtsHighlightStyle.SOFT_TONAL_PILL) 10.dp else 6.dp,
        animationSpec = M3Motion.spatialFast(),
        label = "previewPillCorner",
    )
    val activeStartPad by animateDpAsState(
        targetValue = if (activeStyle == TtsHighlightStyle.LEFT_ACCENT_BAR) 10.dp else 6.dp,
        animationSpec = M3Motion.spatialFast(),
        label = "previewActiveStartPad",
    )

    val previewWords = remember {
        listOf("Every", "spoken", "word", "glides", "cleanly", "with", "the", "page.")
    }
    var loopProgress by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(liveWordHighlightEnabled) {
        if (!liveWordHighlightEnabled) {
            loopProgress = 1f
            return@LaunchedEffect
        }
        val cycleMs = 3200L
        val startMs = SystemClock.elapsedRealtime()
        while (true) {
            withFrameNanos {
                val elapsed = (SystemClock.elapsedRealtime() - startMs) % cycleMs
                loopProgress = (elapsed.toFloat() / (cycleMs * 0.85f)).coerceIn(0f, 1f)
            }
        }
    }
    val density = LocalDensity.current
    val danceLiftPx = with(density) { 1.8.dp.toPx() }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = resolvedPageBg,
        border = BorderStroke(
            width = 1.dp,
            color = baseInk.copy(alpha = 0.10f),
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "Morning light drifted softly across the quiet desk.",
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp),
                color = baseInk.copy(alpha = contextAlpha),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(pillCorner))
                    .background(activeBg),
            ) {
                if (barWidth > 0.1.dp) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .width(barWidth)
                            .height(22.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
                val textStyle = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = if (activeStyle == TtsHighlightStyle.EXPRESSIVE_TYPE) {
                        FontWeight.Bold
                    } else {
                        FontWeight.SemiBold
                    },
                    lineHeight = 17.sp,
                )
                if (!liveWordHighlightEnabled) {
                    Text(
                        text = "Every spoken word glides cleanly with the page.",
                        style = textStyle,
                        color = activeInk,
                        maxLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = activeStartPad,
                                end = 6.dp,
                                top = 3.dp,
                                bottom = 3.dp,
                            ),
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = activeStartPad,
                                end = 6.dp,
                                top = 3.dp,
                                bottom = 3.dp,
                            ),
                    ) {
                        val wordCount = previewWords.size.coerceAtLeast(1)
                        previewWords.forEachIndexed { idx, word ->
                            val wStart = idx.toFloat() / wordCount
                            val wEnd = (idx + 1).toFloat() / wordCount
                            val wordFill = ((loopProgress - wStart) / (wEnd - wStart)).coerceIn(0f, 1f)
                            val isCurrent = loopProgress >= wStart && loopProgress < wEnd
                            val liftTarget = if (isCurrent) {
                                sin(wordFill * Math.PI).toFloat().coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            val animatedLift by animateFloatAsState(
                                targetValue = liftTarget,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = 460f,
                                ),
                                label = "miniPreviewWordLift",
                            )
                            Box(
                                modifier = Modifier.graphicsLayer {
                                    translationY = -danceLiftPx * animatedLift
                                    val s = 1f + 0.04f * animatedLift
                                    scaleX = s
                                    scaleY = s
                                },
                            ) {
                                Text(
                                    text = word,
                                    style = textStyle,
                                    color = baseInk.copy(alpha = 0.38f),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                if (wordFill > 0.005f) {
                                    Text(
                                        text = word,
                                        style = textStyle,
                                        color = activeInk,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.drawWithContent {
                                            clipRect(right = size.width * wordFill) {
                                                this@drawWithContent.drawContent()
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HighlightStyleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = M3Motion.spatialFast(),
        label = "highlightChipPressScale",
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (selected) 14.dp else 20.dp,
        animationSpec = M3Motion.spatialFast(),
        label = "highlightChipCorner",
    )
    val targetBg = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        val baseSurface = if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        }
        lerp(baseSurface, MaterialTheme.colorScheme.primary, 0.05f)
    }
    val targetFg = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val containerColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = M3Motion.effectsFast(),
        label = "highlightChipBg",
    )
    val contentColor by animateColorAsState(
        targetValue = targetFg,
        animationSpec = M3Motion.effectsFast(),
        label = "highlightChipFg",
    )
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier
            .scale(pressScale)
            .height(42.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                letterSpacing = (-0.15).sp,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OfflineChapterQuickPill(
    state: OfflineChapterDownloadState,
    isPaused: Boolean = false,
    onClick: () -> Unit,
) {
    val isDownloadingPaused = isPaused && (
        state is OfflineChapterDownloadState.Downloading ||
            state is OfflineChapterDownloadState.Queued ||
            state is OfflineChapterDownloadState.Partial
        )
    val tintedSurfaces = rememberTintedSurfaceTokens()
    val pillColor = when {
        state is OfflineChapterDownloadState.Downloaded -> MaterialTheme.colorScheme.primaryContainer
        state is OfflineChapterDownloadState.Failed -> MaterialTheme.colorScheme.errorContainer
        isDownloadingPaused -> MaterialTheme.colorScheme.secondaryContainer
        state is OfflineChapterDownloadState.Downloading || state is OfflineChapterDownloadState.Queued ->
            MaterialTheme.colorScheme.primaryContainer
        else -> tintedSurfaces.idlePill
    }
    val pillContentColor = when {
        state is OfflineChapterDownloadState.Downloaded -> MaterialTheme.colorScheme.onPrimaryContainer
        state is OfflineChapterDownloadState.Failed -> MaterialTheme.colorScheme.onErrorContainer
        isDownloadingPaused -> MaterialTheme.colorScheme.onSecondaryContainer
        state is OfflineChapterDownloadState.Downloading || state is OfflineChapterDownloadState.Queued ->
            MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = pillColor,
        contentColor = pillContentColor,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 220.dp)
                .padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            when {
                isDownloadingPaused -> {
                    val pct = when (state) {
                        is OfflineChapterDownloadState.Downloading -> (state.progress * 100f).toInt().coerceIn(0, 99)
                        is OfflineChapterDownloadState.Partial -> (state.progress * 100f).toInt().coerceIn(0, 99)
                        else -> 0
                    }
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Resume download",
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = stringResource(R.string.tts_downloading_paused_pct, pct),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
                state is OfflineChapterDownloadState.Queued -> {
                    ExpressiveLoadingIndicator(
                        modifier = Modifier.size(16.dp),
                        color = pillContentColor,
                        trackColor = pillContentColor.copy(alpha = 0.34f),
                        strokeWidth = 2.dp,
                    )
                    Text(
                        text = stringResource(R.string.tts_downloading_chapter_pct, 0),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    Icon(
                        imageVector = Icons.Rounded.Pause,
                        contentDescription = "Pause download",
                        modifier = Modifier.size(14.dp),
                    )
                }
                state is OfflineChapterDownloadState.Downloading -> {
                    val dlProgress = state.progress.coerceIn(0f, 1f)
                    ExpressiveLoadingIndicator(
                        modifier = Modifier.size(18.dp),
                        color = pillContentColor,
                        trackColor = pillContentColor.copy(alpha = 0.34f),
                        strokeWidth = 2.dp,
                        progress = if (dlProgress > 0.01f) { { dlProgress } } else null,
                    )
                    Text(
                        text = stringResource(
                            R.string.tts_downloading_chapter_pct,
                            (state.progress * 100f).toInt().coerceIn(0, 100),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    Icon(
                        imageVector = Icons.Rounded.Pause,
                        contentDescription = "Pause download",
                        modifier = Modifier.size(14.dp),
                    )
                }
                state is OfflineChapterDownloadState.Partial -> {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "${(state.progress * 100f).toInt().coerceIn(1, 99)}% cached",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
                state is OfflineChapterDownloadState.Downloaded -> {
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
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
                state is OfflineChapterDownloadState.Failed -> {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(
                            R.string.tts_download_failed_retry,
                            state.errorMessage.take(22),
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
                        fontWeight = FontWeight.SemiBold,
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
                                isLoadingPreview -> ExpressiveLoadingIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.32f),
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp),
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
