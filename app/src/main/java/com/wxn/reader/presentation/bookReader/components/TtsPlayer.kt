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
import com.wxn.reader.presentation.bookReader.util.TtsPlayerPanelStatus
import com.wxn.reader.presentation.mainReader.MainReadViewModel
import com.wxn.reader.ui.theme.M3Motion
import com.wxn.reader.ui.theme.Slider
import com.wxn.reader.util.LanguageInfo
import com.wxn.reader.util.format
import com.wxn.reader.util.tts.TtsNavigator
import com.wxn.reader.util.tts.TtsVoiceCatalog
import com.wxn.reader.util.tts.offline.OfflineChapterDownloadState
import com.wxn.reader.util.tts.offline.OfflineTtsMode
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
    val ttsErrorBanner by viewModel.ttsErrorBanner.collectAsStateWithLifecycle()

    LaunchedEffect(geminiApiKey) {
        if (geminiApiKey.isNotBlank()) {
            viewModel.refreshGeminiVoices()
        }
    }
    val currentBook by viewModel.book.collectAsStateWithLifecycle()
    val curChapterIndex by viewModel.curChapterIndex.collectAsStateWithLifecycle()
    val offlineStatuses by remember(currentBook?.id) {
        viewModel.observeOfflineChapterStatuses()
    }.collectAsStateWithLifecycle(initialValue = emptyMap())
    val activeChapterIdx = if (ttsState.speakingSentences.isNotEmpty()) ttsState.currentChapterIndex else curChapterIndex
    val activeChapterOfflineState = offlineStatuses[activeChapterIdx] ?: OfflineChapterDownloadState.NotDownloaded
    val activeChapterTitle = ttsState.chapterTitle.ifBlank { viewModel.getChapterName(activeChapterIdx) }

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
                viewModel.setTtsPanelStatus(TtsPlayerPanelStatus.PanelShowSettings)
            }
            else -> {
                viewModel.setTtsPanelStatus(TtsPlayerPanelStatus.PanelShowPlayer)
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

    val preferredEngine = ttsPrefs?.ttsEngineType ?: TTSEngineType.SYSTEM
    val activeEngine = if (ttsState.ttsPlayerStatus != TtsPlaybackStatus.IDLE) {
        TTSEngineType.fromCode(ttsState.activeEngineType)
    } else {
        preferredEngine
    }
    val engineBadgeLabel = when (activeEngine) {
        TTSEngineType.GEMINI -> stringResource(R.string.tts_engine_gemini)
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

    LaunchedEffect(ttsState.nonBlockingNotice) {
        if (ttsState.nonBlockingNotice != null) {
            delay(4000L)
            viewModel.dismissTtsNotice()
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
                        buttonStyle = buttonStyle,
                        chapterProgress = chapterProgress,
                        hasChapterSentences = totalSentences > 1,
                        canSkipPrev = ttsState.canSkipPrev,
                        canSkipNext = ttsState.canSkipNext,
                        speed = speed,
                        engineBadgeLabel = engineBadgeLabel,
                        errorBanner = ttsErrorBanner,
                        nonBlockingNotice = ttsState.nonBlockingNotice,
                        onScrubFinished = { target -> viewModel.seekTtsToProgress(target) },
                        onPlay = onPlay,
                        onPause = onPause,
                        onEnd = onEnd,
                        onSkipPrev = onSkipToPreviousUtterance,
                        onSkipNext = onSkipToNextUtterance,
                        onSpeedChange = onSpeedChange,
                        onOpenSettings = {
                            viewModel.setTtsPanelStatus(TtsPlayerPanelStatus.PanelShowSettings)
                        },
                        onDismissError = { viewModel.dismissTtsErrorBanner() },
                    )
                }
            }
        }
    }

    if (isExpandedPanel) {
        val quickSettingsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                viewModel.setTtsPanelStatus(TtsPlayerPanelStatus.PanelShowPlayer)
            },
            sheetState = quickSettingsSheetState,
            dragHandle = { BottomSheetDefaults.DragHandle() },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            if (ttsPanelStatus != TtsPlayerPanelStatus.PanelShowSettings) {
                BackHandler {
                    viewModel.setTtsPanelStatus(TtsPlayerPanelStatus.PanelShowSettings)
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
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
                                playingPreviewVoiceId = playingPreviewVoiceId,
                                loadingPreviewVoiceId = loadingPreviewVoiceId,
                                previewError = previewError,
                                onDismissPreviewError = { viewModel.clearVoicePreviewError() },
                                onToggleGeminiPreview = { voice ->
                                    viewModel.toggleGeminiVoicePreview(
                                        voice = voice,
                                        model = ttsPrefs?.geminiModel ?: TtsPreferences.DEFAULT_GEMINI_MODEL,
                                        stylePrompt = ttsPrefs?.geminiStylePrompt.orEmpty(),
                                    )
                                },
                                onToggleEdgePreview = { voice ->
                                    viewModel.toggleEdgeVoicePreview(voice)
                                },
                                onSelectGeminiVoice = { voiceId ->
                                    viewModel.updateGeminiVoice(voiceId)
                                    viewModel.setTtsPanelStatus(TtsPlayerPanelStatus.PanelShowSettings)
                                },
                                onSelectEdgeVoice = { shortName ->
                                    viewModel.updateEdgeVoice(shortName)
                                    viewModel.setTtsPanelStatus(TtsPlayerPanelStatus.PanelShowSettings)
                                },
                                onBack = {
                                    viewModel.setTtsPanelStatus(TtsPlayerPanelStatus.PanelShowSettings)
                                },
                            )
                        }

                        TtsPlayerPanelStatus.PanelShowLanguageSelect -> {
                            SystemLanguagePickerCardContent(
                                viewModel = viewModel,
                                currentLanguage = language,
                                onLanguageChange = onLanguageChange,
                                onBack = {
                                    viewModel.setTtsPanelStatus(TtsPlayerPanelStatus.PanelShowSettings)
                                },
                            )
                        }

                        else -> {
                            TtsSettingsCardContent(
                                ttsPrefs = ttsPrefs,
                                geminiApiKey = geminiApiKey,
                                speed = speed,
                                pitch = pitch,
                                playTimes = playTimes,
                                language = language,
                                activeChapterOfflineState = activeChapterOfflineState,
                                onDownloadChapterClick = {
                                    when (activeChapterOfflineState) {
                                        is OfflineChapterDownloadState.Downloading,
                                        OfflineChapterDownloadState.Queued -> {
                                            viewModel.cancelOfflineChapterDownload(activeChapterIdx)
                                        }
                                        is OfflineChapterDownloadState.Downloaded -> {
                                            showDeleteOfflineDialog = true
                                        }
                                        else -> {
                                            showDownloadQualityDialog = true
                                        }
                                    }
                                },
                                onEngineSelect = { engineType ->
                                    viewModel.updateTTSEngineType(engineType)
                                },
                                onGeminiApiKeyChange = { key -> viewModel.updateGeminiApiKey(key) },
                                onGeminiModelChange = { model -> viewModel.updateGeminiModel(model) },
                                onGeminiStylePromptChange = { prompt -> viewModel.updateGeminiStylePrompt(prompt) },
                                onFallbackPolicyChange = { policy -> viewModel.updateTtsFallbackPolicy(policy) },
                                onPlayerButtonStyleChange = { style -> viewModel.updatePlayerButtonStyle(style) },
                                onHighlightStyleChange = { style -> viewModel.updateTtsHighlightStyle(style) },
                                onAutoScrollChange = { enabled -> viewModel.setAutoScrollWithNarration(enabled) },
                                onHighlightSyncOffsetChange = { offset -> viewModel.setHighlightSyncOffsetSec(offset) },
                                onSpeedChange = onSpeedChange,
                                onPitchChange = onPitchChange,
                                onPlayTimeChange = onPlayTimeChange,
                                onOpenVoicePicker = {
                                    viewModel.setTtsPanelStatus(TtsPlayerPanelStatus.PanelShowVoiceSelect)
                                },
                                onOpenLanguagePicker = {
                                    viewModel.setTtsPanelStatus(TtsPlayerPanelStatus.PanelShowLanguageSelect)
                                },
                                onBack = {
                                    viewModel.setTtsPanelStatus(TtsPlayerPanelStatus.PanelShowPlayer)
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
            onSelectMode = { mode ->
                viewModel.downloadOfflineChapter(activeChapterIdx, mode)
            },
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
                        viewModel.deleteOfflineChapter(activeChapterIdx)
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
    buttonStyle: PlayerButtonStyle,
    chapterProgress: Float,
    hasChapterSentences: Boolean,
    canSkipPrev: Boolean,
    canSkipNext: Boolean,
    speed: Float,
    engineBadgeLabel: String,
    errorBanner: MainReadViewModel.TtsErrorBanner?,
    nonBlockingNotice: String? = null,
    onScrubFinished: (Float) -> Unit,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onEnd: () -> Unit,
    onSkipPrev: () -> Unit,
    onSkipNext: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onOpenSettings: () -> Unit,
    onDismissError: () -> Unit,
) {
    val isPlaying = ttsPlayStatus.isPlaying
    val isPending = ttsPlayStatus == TtsPlaybackStatus.PENDING_PLAYING ||
        ttsPlayStatus == TtsPlaybackStatus.PENDING_PAUSE

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubProgress by remember { mutableFloatStateOf(chapterProgress) }
    val displayedProgress = if (isScrubbing) scrubProgress else chapterProgress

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

        // Brief non-blocking notice (e.g. silent Edge fallback or STRICT_LOCK 429 fetcher pause)
        AnimatedVisibility(visible = nonBlockingNotice != null && errorBanner == null) {
            if (nonBlockingNotice != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.88f),
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = nonBlockingNotice,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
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
                    // Style A: Wavy M3 scrubber + engine badge, then centered Prev / morphing Play / Next
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                            animateWave = isPlaying,
                            thumbSize = 16.dp,
                            trackHeight = 3.5.dp,
                            modifier = Modifier.weight(1f),
                        )

                        EngineBadgePill(label = engineBadgeLabel, onClick = onOpenSettings)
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
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            tonalElevation = 2.dp,
                            modifier = Modifier.size(width = playButtonWidth, height = 56.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isPending) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.5.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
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
                                if (isPlaying) onPause() else if (!isPending) onPlay()
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            tonalElevation = 2.dp,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            ) {
                                if (isPending) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        strokeWidth = 2.5.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                                Text(
                                    text = if (isPlaying) {
                                        stringResource(R.string.tts_action_pause).uppercase()
                                    } else {
                                        stringResource(R.string.tts_action_play).uppercase()
                                    },
                                    style = MaterialTheme.typography.titleSmall,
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
                            animateWave = isPlaying,
                            thumbSize = 16.dp,
                            trackHeight = 3.5.dp,
                            modifier = Modifier.weight(1f),
                        )

                        EngineBadgePill(label = engineBadgeLabel, onClick = onOpenSettings)
                    }
                }
            }
        }

        // Bottom row: Gboard-style Speed pill, Settings pill, and Close (✕)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GboardSpeedPill(
                speed = speed,
                onSpeedChange = onSpeedChange,
            )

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
    geminiApiKey: String,
    speed: Float,
    pitch: Float,
    playTimes: Float,
    language: LanguageInfo?,
    activeChapterOfflineState: OfflineChapterDownloadState,
    onDownloadChapterClick: () -> Unit,
    onEngineSelect: (TTSEngineType) -> Unit,
    onGeminiApiKeyChange: (String) -> Unit,
    onGeminiModelChange: (String) -> Unit,
    onGeminiStylePromptChange: (String) -> Unit,
    onFallbackPolicyChange: (TtsFallbackPolicy) -> Unit,
    onPlayerButtonStyleChange: (PlayerButtonStyle) -> Unit,
    onHighlightStyleChange: (TtsHighlightStyle) -> Unit,
    onAutoScrollChange: (Boolean) -> Unit,
    onHighlightSyncOffsetChange: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    onPlayTimeChange: (Float) -> Unit,
    onOpenVoicePicker: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onBack: () -> Unit,
) {
    val maxSettingsHeight = (LocalConfiguration.current.screenHeightDp * 0.70f).dp.coerceIn(320.dp, 560.dp)
    val activeEngine = ttsPrefs?.ttsEngineType ?: TTSEngineType.SYSTEM

    var speedPreview by remember(speed) { mutableFloatStateOf(speed) }
    val displaySpeed = (round(speedPreview * 100) / 100f)
        .coerceIn(TtsNavigator.TTS_MIN_SPEED, TtsNavigator.TTS_MAX_SPEED)

    var apiKeyText by remember(geminiApiKey) { mutableStateOf(geminiApiKey) }
    var showApiKey by remember { mutableStateOf(false) }

    val storedStyle = ttsPrefs?.geminiStylePrompt.orEmpty()
    var stylePromptText by remember(storedStyle) { mutableStateOf(storedStyle) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxSettingsHeight),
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

        Spacer(modifier = Modifier.height(12.dp))

        // Clean 3-Engine Switcher: Gemini 3.8 | Edge TTS | System
        val engineEntries = listOf(
            TTSEngineType.GEMINI to stringResource(R.string.tts_engine_gemini),
            TTSEngineType.EDGE_TTS to stringResource(R.string.tts_engine_edge),
            TTSEngineType.SYSTEM to stringResource(R.string.tts_engine_system_short),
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
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (activeEngine) {
                TTSEngineType.GEMINI -> {
                    // API Key (encrypted locally)
                    OutlinedTextField(
                        value = apiKeyText,
                        onValueChange = { next ->
                            apiKeyText = next
                            onGeminiApiKeyChange(next)
                        },
                        label = { Text(stringResource(R.string.tts_gemini_api_key_label)) },
                        placeholder = { Text(stringResource(R.string.tts_gemini_api_key_placeholder)) },
                        singleLine = true,
                        visualTransformation = if (showApiKey) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(onClick = { showApiKey = !showApiKey }) {
                                Icon(
                                    imageVector = if (showApiKey) {
                                        Icons.Rounded.VisibilityOff
                                    } else {
                                        Icons.Rounded.Visibility
                                    },
                                    contentDescription = null,
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // Model selector (gemini-3.8-flash-tts / gemini-3.8-flash-lite-tts)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.tts_gemini_model_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val selectedModel = ttsPrefs?.geminiModel ?: TtsPreferences.DEFAULT_GEMINI_MODEL
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            TtsVoiceCatalog.geminiModels.forEachIndexed { index, modelOption ->
                                SegmentedButton(
                                    selected = selectedModel == modelOption.id,
                                    onClick = { onGeminiModelChange(modelOption.id) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = TtsVoiceCatalog.geminiModels.size,
                                    ),
                                ) {
                                    Text(
                                        text = modelOption.id.removePrefix("gemini-"),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }

                    // Voice selector row
                    val voiceOpt = TtsVoiceCatalog.findGeminiVoice(ttsPrefs?.geminiVoice)
                    TtsPickerRow(
                        icon = Icons.Rounded.RecordVoiceOver,
                        title = stringResource(R.string.tts_gemini_voice_label),
                        subtitle = "${voiceOpt.displayName} · ${voiceOpt.styleHint}",
                        onClick = onOpenVoicePicker,
                    )

                    // Narrator Style Prompt passed via annotations: [{"type": "speech_metadata", "style": ...}]
                    val trimmedStyleDraft = stylePromptText.trim()
                    val appliedStyle = storedStyle.trim()
                    val hasStyleEdits = trimmedStyleDraft != appliedStyle
                    OutlinedTextField(
                        value = stylePromptText,
                        onValueChange = { stylePromptText = it },
                        label = { Text(stringResource(R.string.tts_gemini_style_prompt_label)) },
                        placeholder = { Text(stringResource(R.string.tts_gemini_style_prompt_placeholder)) },
                        supportingText = {
                            Text(
                                text = if (hasStyleEdits) {
                                    stringResource(R.string.tts_style_unsaved_hint)
                                } else {
                                    stringResource(R.string.tts_gemini_style_prompt_helper)
                                },
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                        maxLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (appliedStyle.isNotBlank()) {
                                InputChip(
                                    selected = true,
                                    onClick = {},
                                    label = {
                                        Text(
                                            text = stringResource(R.string.tts_style_applied_chip, appliedStyle),
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.close),
                                            modifier = Modifier
                                                .size(15.dp)
                                                .clickable {
                                                    stylePromptText = ""
                                                    onGeminiStylePromptChange("")
                                                },
                                        )
                                    },
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = { onGeminiStylePromptChange(trimmedStyleDraft) },
                            enabled = hasStyleEdits || (trimmedStyleDraft.isNotBlank() && appliedStyle.isBlank()),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.tts_style_apply),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }

                TTSEngineType.EDGE_TTS -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.tts_edge_free_badge),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }

                    val edgeOpt = TtsVoiceCatalog.findEdgeVoice(ttsPrefs?.edgeVoice)
                    TtsPickerRow(
                        icon = Icons.Rounded.RecordVoiceOver,
                        title = stringResource(R.string.tts_edge_voice_label),
                        subtitle = "${edgeOpt.displayName} · ${edgeOpt.regionLabel} · ${edgeOpt.gender}",
                        onClick = onOpenVoicePicker,
                    )
                }

                else -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.tts_system_offline_badge),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }

                    TtsPickerRow(
                        icon = Icons.Rounded.Language,
                        title = stringResource(R.string.language),
                        subtitle = language?.displayName ?: stringResource(R.string.tts_engine_system),
                        onClick = onOpenLanguagePicker,
                    )

                    // Pitch control (System TTS)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.pitch_x, pitch.format(2)),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Slider(
                            value = pitch,
                            onValueChange = onPitchChange,
                            valueRange = TtsNavigator.TTS_MIN_PITCH..TtsNavigator.TTS_MAX_PITCH,
                            steps = 10,
                            thumbSize = 18.dp,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // 3-Way Fallback Policy
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.tts_fallback_policy_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val activePolicy = ttsPrefs?.fallbackPolicy ?: TtsFallbackPolicy.AUTO_SWITCH_EDGE
                val policyEntries = listOf(
                    TtsFallbackPolicy.STRICT_LOCK to stringResource(R.string.tts_fallback_strict_lock),
                    TtsFallbackPolicy.AUTO_SWITCH_EDGE to stringResource(R.string.tts_fallback_auto_edge),
                    TtsFallbackPolicy.OFFLINE_SYSTEM_ONLY to stringResource(R.string.tts_fallback_offline_only),
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    policyEntries.forEachIndexed { index, (policy, label) ->
                        SegmentedButton(
                            selected = activePolicy == policy,
                            onClick = { onFallbackPolicyChange(policy) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = policyEntries.size,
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
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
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

            // 4 Spoken-Text Highlight Styles quick toggle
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
    playingPreviewVoiceId: String?,
    loadingPreviewVoiceId: String?,
    previewError: String?,
    onDismissPreviewError: () -> Unit,
    onToggleGeminiPreview: (com.wxn.reader.util.tts.GeminiVoiceOption) -> Unit,
    onToggleEdgePreview: (com.wxn.reader.util.tts.EdgeVoiceOption) -> Unit,
    onSelectGeminiVoice: (String) -> Unit,
    onSelectEdgeVoice: (String) -> Unit,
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
                text = if (activeEngine == TTSEngineType.GEMINI) {
                    stringResource(R.string.tts_gemini_voice_label)
                } else {
                    stringResource(R.string.tts_edge_voice_label)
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
                    val subtitle = buildString {
                        if (voice.gender != "Neutral") {
                            append(voice.gender).append(" · ")
                        }
                        if (voice.languageCode != "en-US") {
                            append(voice.languageCode).append(" · ")
                        }
                        append(voice.styleHint)
                    }
                    VoiceOptionRow(
                        title = voice.displayName,
                        subtitle = subtitle,
                        selected = isSelected,
                        isPlayingPreview = playingPreviewVoiceId == previewKey,
                        isLoadingPreview = loadingPreviewVoiceId == previewKey,
                        onTogglePreview = { onToggleGeminiPreview(voice) },
                        onClick = { onSelectGeminiVoice(voice.id) },
                    )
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
                    val isMultilingual = com.wxn.reader.util.tts.TtsVoiceCatalog.isMultilingualEdgeVoice(voice.shortName)
                    VoiceOptionRow(
                        title = voice.displayName,
                        subtitle = "${voice.regionLabel} · ${voice.gender}",
                        badge = if (isMultilingual) "Multilingual · EN/HI" else null,
                        selected = isSelected,
                        isPlayingPreview = playingPreviewVoiceId == previewKey,
                        isLoadingPreview = loadingPreviewVoiceId == previewKey,
                        onTogglePreview = { onToggleEdgePreview(voice) },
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
                if (onTogglePreview != null) {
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
    viewModel: MainReadViewModel,
    currentLanguage: LanguageInfo?,
    onLanguageChange: (LanguageInfo) -> Unit,
    onBack: () -> Unit,
) {
    val maxPickerHeight = (LocalConfiguration.current.screenHeightDp * 0.58f).dp.coerceIn(260.dp, 460.dp)
    val languages = remember(currentLanguage) { viewModel.getSupportedLanguages() }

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
