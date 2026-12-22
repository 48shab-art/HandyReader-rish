package com.wxn.reader.presentation.bookReader.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
import com.wxn.reader.ui.theme.M3Motion
import com.wxn.reader.ui.theme.Slider
import com.wxn.reader.util.LanguageInfo
import com.wxn.reader.util.format
import com.wxn.reader.util.tts.GeminiModelCapacity
import com.wxn.reader.util.tts.GeminiTtsClient
import com.wxn.reader.util.tts.TtsNavigator
import com.wxn.reader.util.tts.TtsVoiceCatalog
import com.wxn.reader.util.tts.TtsVoicePreviewPlayer
import com.wxn.reader.util.tts.offline.OfflineChapterDownloadState
import com.wxn.reader.util.tts.offline.OfflineTtsMode
import com.wxn.reader.util.tts.offline.ScopedChapterDownloadStatus
import kotlinx.coroutines.delay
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TtsPlayerContent(
    bottomClearance: Dp = 24.dp,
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

    val buttonStyle = ttsPrefs?.playerButtonStyle ?: PlayerButtonStyle.CLASSIC_CENTERED
    val isExpandedPanel = ttsPanelStatus != TtsPlayerPanelStatus.PanelShowPlayer &&
        ttsPanelStatus != TtsPlayerPanelStatus.PanelClose
    val themeBgColor = MaterialTheme.colorScheme.background
    val topVeilBrush = remember(themeBgColor) {
        Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.35f to themeBgColor.copy(alpha = 0.45f),
            0.70f to themeBgColor.copy(alpha = 0.85f),
            1.0f to themeBgColor.copy(alpha = 0.96f),
        )
    }
    val controlsFadeBrush = remember(themeBgColor) {
        Brush.verticalGradient(
            0.0f to themeBgColor.copy(alpha = 0.96f),
            0.22f to themeBgColor,
            1.0f to themeBgColor,
        )
    }

    // Borderless tall (~240dp) gradual theme-matched vertical gradient veil at the bottom of
    // the Reader page so upcoming lines fade softly without clashing behind the controls.
    Box(modifier = Modifier.fillMaxSize()) {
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
                    .height(240.dp)
                    .background(brush = topVeilBrush),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(brush = controlsFadeBrush)
                    .pointerInput(Unit) {
                        detectTapGestures { /* keep touches inside bottom controls from toggling reader menu */ }
                    }
                    .padding(
                        start = 18.dp,
                        end = 18.dp,
                        top = 4.dp,
                        bottom = animatedBottomPadding + 8.dp,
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
                        elapsedChapterMs = elapsedChapterMs,
                        totalChapterMs = totalChapterMs,
                        hasChapterSentences = totalSentences > 1,
                        canSkipPrev = ttsState.canSkipPrev,
                        canSkipNext = ttsState.canSkipNext,
                        speed = speed,
                        engineBadgeLabel = engineBadgeLabel,
                        isCloudEngine = activeEngine == TTSEngineType.GEMINI || activeEngine == TTSEngineType.EDGE_TTS,
                        showDualVoiceToggle = activeEngine == TTSEngineType.GEMINI || activeEngine == TTSEngineType.EDGE_TTS,
                        dualVoiceEnabled = ttsPrefs?.dualVoiceHindiDialogue ?: false,
                        errorBanner = ttsErrorBanner,
                        nonBlockingNotice = ttsState.nonBlockingNotice,
                        isDailyGeminiLimitReached = ttsState.isDailyGeminiLimitReached,
                        playingSavedVoiceLabel = ttsState.playingSavedVoiceLabel,
                        activeTargetVoiceLabel = ttsState.activeTargetVoiceLabel,
                        onScrubFinished = onScrubFinished,
                        onPlay = onPlay,
                        onPause = onPause,
                        onEnd = onEnd,
                        onSkipPrev = onSkipPrev,
                        onSkipNext = onSkipNext,
                        onSpeedChange = onSpeedChange,
                        onToggleDualVoice = onToggleDualVoice,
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

    if (isExpandedPanel) {
        val navController = LocalNavController.current
        val quickSettingsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
        val sheetMaxHeight = (LocalConfiguration.current.screenHeightDp * 0.68f).dp.coerceIn(320.dp, 580.dp)
        ModalBottomSheet(
            onDismissRequest = {
                onSetTtsPanelStatus(TtsPlayerPanelStatus.PanelShowPlayer)
            },
            sheetState = quickSettingsSheetState,
            dragHandle = { BottomSheetDefaults.DragHandle() },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            if (ttsPanelStatus != TtsPlayerPanelStatus.PanelShowSettings) {
                BackHandler {
                    onSetTtsPanelStatus(TtsPlayerPanelStatus.PanelShowSettings)
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = sheetMaxHeight)
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 16.dp),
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
    elapsedChapterMs: Long,
    totalChapterMs: Long,
    hasChapterSentences: Boolean,
    canSkipPrev: Boolean,
    canSkipNext: Boolean,
    speed: Float,
    engineBadgeLabel: String,
    isCloudEngine: Boolean,
    showDualVoiceToggle: Boolean = isCloudEngine,
    dualVoiceEnabled: Boolean,
    errorBanner: MainReadViewModel.TtsErrorBanner?,
    nonBlockingNotice: String? = null,
    isDailyGeminiLimitReached: Boolean = false,
    playingSavedVoiceLabel: String? = null,
    activeTargetVoiceLabel: String? = null,
    onScrubFinished: (Float) -> Unit,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onEnd: () -> Unit,
    onSkipPrev: () -> Unit,
    onSkipNext: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onToggleDualVoice: () -> Unit,
    onSwitchToEdge: () -> Unit = {},
    onSwitchToActiveVoice: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onDismissError: () -> Unit,
) {
    val isPlaying = ttsPlayStatus.isPlaying
    val isPending = ttsPlayStatus == TtsPlaybackStatus.PENDING_PLAYING ||
        ttsPlayStatus == TtsPlaybackStatus.PENDING_PAUSE
    val showLoadingRing = isPending || isBuffering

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
                        // Style A: Full-width wavy M3 scrubber with timestamps & engine badge cleanly underneath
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
                                thumbSize = 18.dp,
                                trackHeight = 3.5.dp,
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
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )

                                EngineBadgePill(label = engineBadgeLabel, onClick = onOpenSettings)

                                Text(
                                    text = totalText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            animationSpec = spring(
                                dampingRatio = 0.72f,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                            label = "listenPlayCornerMorph",
                        )
                        val playButtonWidth by animateDpAsState(
                            targetValue = if (isPlaying) 64.dp else 72.dp,
                            animationSpec = spring(
                                dampingRatio = 0.78f,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                            label = "listenPlayWidthMorph",
                        )

                        Surface(
                            onClick = {
                                if (isPlaying) onPause() else if (!isPending) onPlay()
                            },
                            shape = RoundedCornerShape(playCornerRadius),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            tonalElevation = 2.dp,
                            modifier = Modifier.size(width = playButtonWidth, height = 56.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (showLoadingRing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.5.dp,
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
                    // Style B (EXPRESSIVE_ASYMMETRIC):
                    // Row 1: Wide pill PLAY/PAUSE + circular Prev (⏮)
                    // Row 2: Circular Next (⏭) + wavy scrubber + engine badge
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            onClick = {
                                if (isPlaying) onPause() else if (!showLoadingRing) onPlay()
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            tonalElevation = 2.dp,
                            modifier = Modifier
                                .weight(1f)
                                .height(60.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 22.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                            ) {
                                if (showLoadingRing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.5.dp,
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
                                thumbSize = 18.dp,
                                trackHeight = 3.5.dp,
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
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )

                            EngineBadgePill(label = engineBadgeLabel, onClick = onOpenSettings)

                            Text(
                                text = totalText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }

        // Bottom row: Left group (Speed + optional 2-Voice) and Right group (Settings + Close)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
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
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ListenUtilityPill(
                    icon = Icons.Rounded.Settings,
                    label = stringResource(R.string.tts_open_settings),
                    onClick = onOpenSettings,
                )

                ListenUtilityPill(
                    icon = Icons.Rounded.Close,
                    label = null,
                    contentDescription = stringResource(R.string.close),
                    onClick = onEnd,
                )
            }
        }
    }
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
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(
            alpha = if (enabled) 1f else 0.45f,
        ),
        contentColor = MaterialTheme.colorScheme.onSurface.copy(
            alpha = if (enabled) 1f else 0.4f,
        ),
        modifier = Modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(24.dp),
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

        // Compact horizontal Engine / Voice quick-switch strip
        val engineEntries = listOf(
            TTSEngineType.GEMINI to "Gemini",
            TTSEngineType.EDGE_TTS to "Edge",
            TTSEngineType.OFFLINE_NEURAL_AI to "Offline AI",
            TTSEngineType.SYSTEM to "System",
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            engineEntries.forEachIndexed { index, (engine, label) ->
                SegmentedButton(
                    selected = activeEngine == engine,
                    onClick = { onEngineSelect(engine) },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = engineEntries.size,
                    ),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        softWrap = false,
                    )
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
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    modelEntries.forEachIndexed { index, (modelId, label) ->
                        val cap = geminiModelCapacity[modelId]
                        val dotColor = when {
                            cap == null -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            cap.readyKeyCount > 0 -> Color(0xFF2E7D32)
                            cap.isCooling -> Color(0xFFF57C00)
                            else -> MaterialTheme.colorScheme.error
                        }
                        SegmentedButton(
                            selected = selectedModel == modelId || liveModel == modelId,
                            onClick = { onGeminiModelSelect(modelId) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = modelEntries.size,
                            ),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .background(dotColor, CircleShape),
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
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
                        OutlinedButton(
                            onClick = {
                                speedPreview = preset
                                onSpeedChange(preset)
                            },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(30.dp),
                            colors = if (selected) {
                                ButtonDefaults.outlinedButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                ButtonDefaults.outlinedButtonColors()
                            },
                            border = if (selected) {
                                BorderStroke(1.25.dp, MaterialTheme.colorScheme.primary)
                            } else {
                                ButtonDefaults.outlinedButtonBorder(enabled = true)
                            },
                        ) {
                            Text(
                                text = "${formatSpeedCompact(preset)}x",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                            )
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
                        FilterChip(
                            selected = activeHighlight == style,
                            onClick = { onHighlightStyleChange(style) },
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
            }

            // Player Layout toggle (Classic Centered vs Expressive Asymmetric)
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
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    layoutEntries.forEachIndexed { index, (style, label) ->
                        SegmentedButton(
                            selected = activeLayout == style,
                            onClick = { onPlayerButtonStyleChange(style) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = layoutEntries.size,
                            ),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                softWrap = false,
                            )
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
