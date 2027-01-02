package com.wxn.reader.presentation.settings.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wxn.base.bean.MiniBarThumbnailShape
import com.wxn.base.bean.NowPlayingSheetDefaultMode
import com.wxn.base.bean.PlayerButtonStyle
import com.wxn.base.bean.TTSEngineType
import com.wxn.base.bean.TtsFallbackPolicy
import com.wxn.base.bean.TtsHighlightStyle
import com.wxn.bookread.data.model.preference.TtsPreferences
import com.wxn.reader.R
import com.wxn.reader.navigation.LocalNavController
import com.wxn.reader.navigation.Screens
import com.wxn.reader.navigation.buildReaderRoute
import com.wxn.reader.presentation.bookReader.components.modals.ConnectedOptionButtonGroup
import com.wxn.reader.presentation.home.components.miniBarShapeFor
import com.wxn.reader.presentation.settings.viewmodels.AudioPlayerSettingsViewModel
import com.wxn.reader.presentation.settings.viewmodels.DownloadedAudioBookItem
import com.wxn.reader.presentation.sharedComponents.BookCover
import com.wxn.reader.presentation.sharedComponents.ExpressiveSubPageScaffold
import com.wxn.reader.ui.theme.Slider
import com.wxn.reader.util.tts.GeminiKeyHealth
import com.wxn.reader.util.tts.GeminiTtsClient
import com.wxn.reader.util.tts.GeminiTtsCredentialStore
import com.wxn.reader.util.tts.TtsTextPreprocessor
import com.wxn.reader.util.tts.TtsVoiceCatalog
import com.wxn.reader.util.tts.TtsVoicePreviewPlayer
import com.wxn.reader.util.tts.offline.OfflineTtsMode
import java.util.Locale
import kotlin.math.sin

/**
 * Shared sub-page container providing an M3 Expressive borderless header,
 * detached circular Back (`←`) button, and scroll-triggered top fade.
 */
@Composable
private fun AudioSubPageContainer(
    title: String,
    ttsPrefs: TtsPreferences?,
    content: LazyListScope.(prefs: TtsPreferences) -> Unit,
) {
    val navController = LocalNavController.current
    val listState = rememberLazyListState()
    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8
        }
    }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    ExpressiveSubPageScaffold(
        title = title,
        onBack = { navController.navigateUp() },
        isScrolled = isScrolled,
    ) { topContentPadding ->
        val prefs = ttsPrefs ?: return@ExpressiveSubPageScaffold
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = 16.dp,
                top = topContentPadding + 6.dp,
                end = 16.dp,
                bottom = navBottom + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            content(prefs)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioEnginesVoicesScreen(
    viewModel: AudioPlayerSettingsViewModel = hiltViewModel(),
) {
    val navController = LocalNavController.current
    val ttsPrefs by viewModel.ttsPreferences.collectAsStateWithLifecycle()
    val savedApiKey by viewModel.geminiApiKey.collectAsStateWithLifecycle()
    val savedApiKeys by viewModel.geminiApiKeys.collectAsStateWithLifecycle()
    val geminiBucketHealth by viewModel.geminiBucketHealth.collectAsStateWithLifecycle()
    val geminiModelCapacity by viewModel.geminiModelCapacity.collectAsStateWithLifecycle()
    val regionalGeminiVoices by viewModel.regionalGeminiVoices.collectAsStateWithLifecycle()
    val playingPreviewId by viewModel.playingPreviewVoiceId.collectAsStateWithLifecycle()
    val loadingPreviewId by viewModel.loadingPreviewVoiceId.collectAsStateWithLifecycle()
    val availablePreviewKeys by viewModel.availablePreviewKeys.collectAsStateWithLifecycle()
    val previewError by viewModel.previewError.collectAsStateWithLifecycle()
    val downloadedVoiceTags by viewModel.downloadedVoiceTags.collectAsStateWithLifecycle()
    val downloadedOfflineModels by viewModel.downloadedOfflineModels.collectAsStateWithLifecycle()

    LaunchedEffect(savedApiKey) {
        viewModel.refreshGeminiKeyHealth()
        if (savedApiKey.isNotBlank()) {
            viewModel.refreshGeminiVoices()
        }
    }

    var apiKeyDraft by remember { mutableStateOf("") }
    var showApiKey by remember { mutableStateOf(false) }

    var stylePromptDraft by remember { mutableStateOf(ttsPrefs?.geminiStylePrompt.orEmpty()) }
    LaunchedEffect(ttsPrefs?.geminiStylePrompt) {
        ttsPrefs?.geminiStylePrompt?.let { persisted ->
            stylePromptDraft = persisted
        }
    }

    val allGeminiVoices = remember(regionalGeminiVoices) {
        TtsVoiceCatalog.geminiVoices + regionalGeminiVoices
    }

    var voiceSearchQuery by remember { mutableStateOf("") }
    var showAllGeminiVoices by remember { mutableStateOf(false) }

    AudioSubPageContainer(
        title = stringResource(R.string.audio_engines_voices_title),
        ttsPrefs = ttsPrefs,
    ) { prefs ->
        // Symmetrical 2x2 Bento engine selector
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AudioSectionHeader(title = stringResource(R.string.tts_set_engine))
                val engineRows = remember {
                    TTSEngineType.selectableEngines.chunked(2)
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    engineRows.forEach { rowEngines ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowEngines.forEach { engine ->
                                val selected = prefs.ttsEngineType == engine
                                val label = when (engine) {
                                    TTSEngineType.GEMINI -> stringResource(R.string.tts_engine_gemini)
                                    TTSEngineType.EDGE_TTS -> stringResource(R.string.tts_engine_edge)
                                    TTSEngineType.SYSTEM -> "Phone Voice"
                                    TTSEngineType.OFFLINE_NEURAL_AI -> "HD Offline"
                                }
                                val subtitle = when (engine) {
                                    TTSEngineType.GEMINI -> "Natural · API key"
                                    TTSEngineType.EDGE_TTS -> "Free · Online"
                                    TTSEngineType.SYSTEM -> "Ready now · Basic"
                                    TTSEngineType.OFFLINE_NEURAL_AI -> "One-time download"
                                }
                                val icon = when (engine) {
                                    TTSEngineType.GEMINI -> Icons.Rounded.AutoAwesome
                                    TTSEngineType.EDGE_TTS -> Icons.Rounded.GraphicEq
                                    TTSEngineType.SYSTEM -> Icons.Rounded.PhoneAndroid
                                    TTSEngineType.OFFLINE_NEURAL_AI -> Icons.Rounded.Memory
                                }
                                val tileBg = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    audioCardSurfaceColor()
                                }
                                val tileFg = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                                Surface(
                                    onClick = { viewModel.updateEngineType(engine) },
                                    shape = RoundedCornerShape(20.dp),
                                    color = tileBg,
                                    contentColor = tileFg,
                                    shadowElevation = 0.dp,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            AudioMonochromeIconBadge(
                                                icon = icon,
                                                size = 38.dp,
                                                iconSize = 19.dp,
                                                selected = selected,
                                            )
                                            if (selected) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.primary),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onPrimary,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                }
                                            }
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tileFg.copy(alpha = 0.72f),
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                            if (rowEngines.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Active Engine Configuration Card (switches smoothly when engine changes)
        item {
            AnimatedContent(
                targetState = prefs.ttsEngineType,
                transitionSpec = {
                    fadeIn(tween(180)) togetherWith fadeOut(tween(150))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(),
                label = "activeEngineConfigCard",
            ) { activeEngine ->
                when (activeEngine) {
                    TTSEngineType.GEMINI -> {
                        AudioSettingsCard(title = stringResource(R.string.tts_engine_gemini)) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        AudioMonochromeIconBadge(
                                            icon = Icons.Outlined.AutoAwesome,
                                            size = 34.dp,
                                            iconSize = 18.dp,
                                        )
                                        Text(
                                            text = stringResource(R.string.tts_engine_gemini),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        if (savedApiKey.isNotBlank()) {
                                            Surface(
                                                onClick = { viewModel.refreshGeminiVoices(force = true) },
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                shadowElevation = 0.dp,
                                                modifier = Modifier.size(32.dp),
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        Icons.Outlined.Refresh,
                                                        contentDescription = stringResource(R.string.tts_refresh_voices),
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                            }
                                        }
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                            shadowElevation = 0.dp,
                                        ) {
                                            Text(
                                                text = stringResource(R.string.gemini_voices_count, allGeminiVoices.size),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            )
                                        }
                                    }
                                }

                                // M3 Expressive "Gemini Capacity" Bento Card (outer 24dp tonal card, zero outlines)
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = audioNestedSurfaceColor(),
                                    shadowElevation = 0.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        val anyCapHit = geminiModelCapacity.values.any { it.isCapHit }
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = stringResource(R.string.tts_gemini_capacity_title),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Surface(
                                                shape = CircleShape,
                                                color = if (anyCapHit) {
                                                    MaterialTheme.colorScheme.errorContainer
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                                },
                                                contentColor = if (anyCapHit) {
                                                    MaterialTheme.colorScheme.onErrorContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                shadowElevation = 0.dp,
                                            ) {
                                                Text(
                                                    text = if (anyCapHit) {
                                                        "Daily limit reached · Resets\u00A01:30\u00A0PM"
                                                    } else {
                                                        "Resets daily · 1:30\u00A0PM"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                )
                                            }
                                        }

                                        // Two tappable 16dp side-by-side Daily (Fast) and Studio (Expressive) tiles
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            listOf(
                                                Triple(GeminiTtsClient.MODEL_FLASH_LITE, "Daily", "Fast"),
                                                Triple(GeminiTtsClient.MODEL_FLASH, "Studio", "Expressive"),
                                            ).forEach { (modelId, shortTitle, subtitle) ->
                                                val cap = geminiModelCapacity[modelId]
                                                val isSelected = prefs.geminiModel == modelId
                                                val fuelFraction = (cap?.remainingFuelFraction ?: if (savedApiKeys.isEmpty()) 0f else 1f)
                                                    .coerceIn(0f, 1f)
                                                val usedPercent = ((1f - fuelFraction) * 100f).toInt().coerceIn(0, 100)
                                                val totalCount = cap?.totalKeyCount ?: savedApiKeys.size
                                                val badgeText = when {
                                                    savedApiKeys.isEmpty() -> "No Key"
                                                    cap?.isCapHit == true -> "Limit hit"
                                                    cap?.isCooling == true -> "Cooling"
                                                    isSelected -> "Active"
                                                    else -> "Ready"
                                                }
                                                val tileBg = if (isSelected) {
                                                    MaterialTheme.colorScheme.primaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                                }
                                                val tileFg = if (isSelected) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                                val barFillColor = when {
                                                    savedApiKeys.isEmpty() -> MaterialTheme.colorScheme.error
                                                    usedPercent >= 95 -> MaterialTheme.colorScheme.error
                                                    usedPercent >= 75 -> MaterialTheme.colorScheme.tertiary
                                                    isSelected -> MaterialTheme.colorScheme.primary
                                                    else -> MaterialTheme.colorScheme.secondary
                                                }
                                                Surface(
                                                    onClick = { viewModel.updateGeminiModel(modelId) },
                                                    shape = RoundedCornerShape(16.dp),
                                                    color = tileBg,
                                                    contentColor = tileFg,
                                                    shadowElevation = 0.dp,
                                                    modifier = Modifier.weight(1f),
                                                ) {
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(12.dp),
                                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.Top,
                                                        ) {
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text(
                                                                    text = shortTitle,
                                                                    style = MaterialTheme.typography.titleSmall,
                                                                    fontWeight = FontWeight.Bold,
                                                                    maxLines = 1,
                                                                    softWrap = false,
                                                                    overflow = TextOverflow.Ellipsis,
                                                                )
                                                                Text(
                                                                    text = subtitle,
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = tileFg.copy(alpha = 0.72f),
                                                                    maxLines = 1,
                                                                    softWrap = false,
                                                                    overflow = TextOverflow.Ellipsis,
                                                                )
                                                            }
                                                            Spacer(modifier = Modifier.width(6.dp))
                                                            Surface(
                                                                shape = CircleShape,
                                                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                                                                shadowElevation = 0.dp,
                                                            ) {
                                                                Text(
                                                                    text = badgeText,
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    maxLines = 1,
                                                                    softWrap = false,
                                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                                )
                                                            }
                                                        }
                                                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                                            Text(
                                                                text = if (totalCount > 0) "$usedPercent%\u00A0used" else "0%\u00A0used",
                                                                style = MaterialTheme.typography.titleLarge,
                                                                fontWeight = FontWeight.Bold,
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                            Text(
                                                                text = when (totalCount) {
                                                                    0 -> "No keys added"
                                                                    1 -> "1 key"
                                                                    else -> "$totalCount keys"
                                                                },
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = tileFg.copy(alpha = 0.72f),
                                                                maxLines = 1,
                                                                softWrap = false,
                                                            )
                                                        }
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(10.dp)
                                                                .clip(CircleShape)
                                                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)),
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .fillMaxWidth((usedPercent / 100f).coerceIn(0f, 1f))
                                                                    .fillMaxHeight()
                                                                    .clip(CircleShape)
                                                                    .background(barFillColor),
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        // Compact expandable Key 1 / Key 2 pills (masked key tucked behind tap)
                                        if (savedApiKeys.isNotEmpty()) {
                                            var expandedKeyIndex by remember { mutableIntStateOf(-1) }
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                savedApiKeys.forEachIndexed { idx, storedKey ->
                                                    val liteHealth = geminiBucketHealth[storedKey to GeminiTtsClient.MODEL_FLASH_LITE]
                                                        ?: GeminiKeyHealth()
                                                    val flashHealth = geminiBucketHealth[storedKey to GeminiTtsClient.MODEL_FLASH]
                                                        ?: GeminiKeyHealth()
                                                    val keyFuel = ((liteHealth.remainingFuelFraction + flashHealth.remainingFuelFraction) / 2f)
                                                        .coerceIn(0f, 1f)
                                                    val keyUsedPercent = ((1f - keyFuel) * 100f).toInt().coerceIn(0, 100)
                                                    val isExpanded = expandedKeyIndex == idx
                                                    Surface(
                                                        onClick = {
                                                            expandedKeyIndex = if (isExpanded) -1 else idx
                                                        },
                                                        shape = RoundedCornerShape(14.dp),
                                                        color = audioCardSurfaceColor(),
                                                        shadowElevation = 0.dp,
                                                    ) {
                                                        Column(
                                                            modifier = Modifier
                                                                .animateContentSize()
                                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                                        ) {
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                            ) {
                                                                Text(
                                                                    text = "Key\u00A0${idx + 1} · $keyUsedPercent%\u00A0used",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    fontWeight = FontWeight.Medium,
                                                                    maxLines = 1,
                                                                    softWrap = false,
                                                                )
                                                                Icon(
                                                                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                                    contentDescription = null,
                                                                    modifier = Modifier.size(14.dp),
                                                                )
                                                            }
                                                            Box(
                                                                modifier = Modifier
                                                                    .width(108.dp)
                                                                    .height(4.dp)
                                                                    .clip(CircleShape)
                                                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                                            ) {
                                                                Box(
                                                                    modifier = Modifier
                                                                        .fillMaxWidth((keyUsedPercent / 100f).coerceIn(0f, 1f))
                                                                        .fillMaxHeight()
                                                                        .clip(CircleShape)
                                                                        .background(
                                                                            when {
                                                                                keyUsedPercent >= 95 -> MaterialTheme.colorScheme.error
                                                                                keyUsedPercent >= 75 -> MaterialTheme.colorScheme.tertiary
                                                                                else -> MaterialTheme.colorScheme.primary
                                                                            },
                                                                        ),
                                                                )
                                                            }
                                                            androidx.compose.animation.AnimatedVisibility(visible = isExpanded) {
                                                                Row(
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                                    modifier = Modifier.padding(top = 2.dp),
                                                                ) {
                                                                    Text(
                                                                        text = GeminiTtsCredentialStore.maskKey(storedKey),
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                        maxLines = 1,
                                                                    )
                                                                    IconButton(
                                                                        onClick = {
                                                                            viewModel.removeGeminiApiKey(storedKey)
                                                                            expandedKeyIndex = -1
                                                                        },
                                                                        modifier = Modifier.size(20.dp),
                                                                    ) {
                                                                        Icon(
                                                                            imageVector = Icons.Outlined.DeleteOutline,
                                                                            contentDescription = "Remove key",
                                                                            tint = MaterialTheme.colorScheme.error,
                                                                            modifier = Modifier.size(15.dp),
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
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    TextField(
                                        value = apiKeyDraft,
                                        onValueChange = { apiKeyDraft = it },
                                        label = {
                                            Text(
                                                if (savedApiKeys.isEmpty()) {
                                                    stringResource(R.string.tts_gemini_api_key_label)
                                                } else {
                                                    "Add backup Gemini API key"
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        placeholder = { Text(stringResource(R.string.tts_gemini_api_key_placeholder)) },
                                        singleLine = true,
                                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                                        trailingIcon = {
                                            IconButton(onClick = { showApiKey = !showApiKey }) {
                                                Icon(
                                                    imageVector = if (showApiKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                                    contentDescription = null,
                                                )
                                            }
                                        },
                                        colors = TextFieldDefaults.colors(
                                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            focusedIndicatorColor = Color.Transparent,
                                            unfocusedIndicatorColor = Color.Transparent,
                                            disabledIndicatorColor = Color.Transparent,
                                        ),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.weight(1f),
                                    )
                                    FilledTonalButton(
                                        onClick = {
                                            val trimmed = apiKeyDraft.trim().replace(Regex("\\s+"), "")
                                            if (trimmed.isNotEmpty() && viewModel.addGeminiApiKey(trimmed)) {
                                                apiKeyDraft = ""
                                            }
                                        },
                                        enabled = run {
                                            val cleaned = apiKeyDraft.trim().replace(Regex("\\s+"), "")
                                            cleaned.isNotEmpty() &&
                                                savedApiKeys.size < GeminiTtsCredentialStore.MAX_KEYS &&
                                                !savedApiKeys.contains(cleaned)
                                        },
                                        shape = CircleShape,
                                    ) {
                                        Text("Add")
                                    }
                                }

                                val activeVoiceOption = TtsVoiceCatalog.findGeminiVoice(prefs.geminiVoice)
                                Surface(
                                    onClick = { showAllGeminiVoices = !showAllGeminiVoices },
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shadowElevation = 0.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 56.dp)
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        AudioMonochromeIconBadge(
                                            icon = Icons.Outlined.RecordVoiceOver,
                                            size = 36.dp,
                                            iconSize = 18.dp,
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${stringResource(R.string.tts_gemini_voice_label)}: ${activeVoiceOption.displayName}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${activeVoiceOption.styleHint} · ${stringResource(R.string.gemini_voices_picker_hint)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Icon(
                                            imageVector = if (showAllGeminiVoices) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                androidx.compose.animation.AnimatedVisibility(visible = showAllGeminiVoices) {
                                    var geminiGenderFilter by remember { mutableStateOf("All") }
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        TextField(
                                            value = voiceSearchQuery,
                                            onValueChange = { voiceSearchQuery = it },
                                            placeholder = { Text(stringResource(R.string.gemini_search_voices_placeholder)) },
                                            singleLine = true,
                                            trailingIcon = if (voiceSearchQuery.isNotEmpty()) {
                                                {
                                                    IconButton(onClick = { voiceSearchQuery = "" }) {
                                                        Icon(Icons.Default.Close, contentDescription = null)
                                                    }
                                                }
                                            } else null,
                                            colors = TextFieldDefaults.colors(
                                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                focusedIndicatorColor = Color.Transparent,
                                                unfocusedIndicatorColor = Color.Transparent,
                                                disabledIndicatorColor = Color.Transparent,
                                            ),
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        ConnectedOptionButtonGroup(
                                            options = listOf("All", "Female", "Male"),
                                            selectedOption = geminiGenderFilter,
                                            labelProvider = { key ->
                                                when (key) {
                                                    "Female" -> stringResource(R.string.tts_voice_filter_female)
                                                    "Male" -> stringResource(R.string.tts_voice_filter_male)
                                                    else -> stringResource(R.string.tts_voice_filter_all)
                                                }
                                            },
                                            onSelect = { geminiGenderFilter = it },
                                            showSelectedCheck = false,
                                        )
                                        val filteredVoices = remember(voiceSearchQuery, geminiGenderFilter, allGeminiVoices) {
                                            val q = voiceSearchQuery.trim()
                                            allGeminiVoices.filter { voice ->
                                                val matchesGender = geminiGenderFilter == "All" ||
                                                    voice.gender.equals(geminiGenderFilter, ignoreCase = true)
                                                val matchesQuery = q.isEmpty() ||
                                                    voice.displayName.contains(q, ignoreCase = true) ||
                                                    voice.styleHint.contains(q, ignoreCase = true) ||
                                                    voice.languageCode.contains(q, ignoreCase = true)
                                                matchesGender && matchesQuery
                                            }
                                        }
                                        Text(
                                            text = "Tap a voice to select · Play icon appears once a sample is cached from your book",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 4.dp),
                                        )
                                        if (regionalGeminiVoices.isNotEmpty()) {
                                            Text(
                                                text = stringResource(R.string.tts_indian_voices_badge),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 4.dp),
                                            )
                                        }
                                        if (!previewError.isNullOrBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = MaterialTheme.colorScheme.errorContainer,
                                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                                shadowElevation = 0.dp,
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Text(
                                                        text = previewError.orEmpty(),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    IconButton(
                                                        onClick = { viewModel.clearPreviewError() },
                                                        modifier = Modifier.size(24.dp),
                                                    ) {
                                                        Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    }
                                                }
                                            }
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            filteredVoices.forEachIndexed { index, voice ->
                                                val isSelected = prefs.geminiVoice == voice.id
                                                val previewKey = "gemini:${voice.id}"
                                                val hasSample = availablePreviewKeys.contains(
                                                    TtsVoicePreviewPlayer.clipKey(TTSEngineType.GEMINI, voice.id),
                                                )
                                                val isDownloaded = downloadedVoiceTags.contains("GEMINI:${voice.id}")
                                                val badges = buildList {
                                                    if (isDownloaded) add("Downloaded")
                                                    if (voice.languageCode != "en-US") add(voice.languageCode)
                                                }
                                                AudioVoiceSegmentedRow(
                                                    title = voice.displayName,
                                                    subtitle = "${voice.styleHint} · ${voice.gender}",
                                                    selected = isSelected,
                                                    onSelect = { viewModel.updateGeminiVoice(voice.id) },
                                                    shape = audioSegmentedShape(index, filteredVoices.size),
                                                    badges = badges,
                                                    showPreviewButton = hasSample,
                                                    isPlayingPreview = playingPreviewId == previewKey,
                                                    isLoadingPreview = loadingPreviewId == previewKey,
                                                    onTogglePreview = {
                                                        viewModel.toggleGeminiVoicePreview(
                                                            voice = voice,
                                                            model = prefs.geminiModel,
                                                            stylePrompt = prefs.geminiStylePrompt,
                                                        )
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }

                                val trimmedDraft = stylePromptDraft.trim()
                                val appliedPrompt = prefs.geminiStylePrompt.trim()
                                val hasPendingStyleEdit = trimmedDraft != appliedPrompt

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextField(
                                        value = stylePromptDraft,
                                        onValueChange = { stylePromptDraft = it },
                                        label = { Text(stringResource(R.string.tts_gemini_style_prompt_label)) },
                                        placeholder = { Text(stringResource(R.string.tts_gemini_style_prompt_placeholder)) },
                                        colors = TextFieldDefaults.colors(
                                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            focusedIndicatorColor = Color.Transparent,
                                            unfocusedIndicatorColor = Color.Transparent,
                                            disabledIndicatorColor = Color.Transparent,
                                        ),
                                        maxLines = 3,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Text(
                                        text = if (hasPendingStyleEdit) {
                                            stringResource(R.string.tts_style_unsaved_hint)
                                        } else {
                                            "Guides tone & pacing — never read aloud"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp),
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        if (appliedPrompt.isNotBlank()) {
                                            InputChip(
                                                selected = true,
                                                onClick = {},
                                                label = {
                                                    Text(
                                                        text = stringResource(R.string.tts_style_applied_chip, appliedPrompt),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                },
                                                trailingIcon = {
                                                    Icon(
                                                        Icons.Default.Close,
                                                        contentDescription = stringResource(R.string.close),
                                                        modifier = Modifier
                                                            .size(16.dp)
                                                            .clickable {
                                                                stylePromptDraft = ""
                                                                viewModel.updateGeminiStylePrompt("")
                                                            },
                                                    )
                                                },
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    FilledTonalButton(
                                        onClick = { viewModel.updateGeminiStylePrompt(trimmedDraft) },
                                        enabled = hasPendingStyleEdit || (trimmedDraft.isNotBlank() && appliedPrompt.isBlank()),
                                        shape = CircleShape,
                                    ) {
                                        Text(stringResource(R.string.tts_style_apply))
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = stringResource(R.string.tts_fallback_policy_label),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    ConnectedOptionButtonGroup(
                                        options = listOf(
                                            TtsFallbackPolicy.STRICT_LOCK,
                                            TtsFallbackPolicy.AUTO_SWITCH_EDGE,
                                            TtsFallbackPolicy.OFFLINE_SYSTEM_ONLY,
                                        ),
                                        selectedOption = prefs.fallbackPolicy,
                                        labelProvider = { policy ->
                                            when (policy) {
                                                TtsFallbackPolicy.STRICT_LOCK -> stringResource(R.string.tts_fallback_strict_lock)
                                                TtsFallbackPolicy.AUTO_SWITCH_EDGE -> stringResource(R.string.tts_fallback_auto_edge)
                                                TtsFallbackPolicy.OFFLINE_SYSTEM_ONLY -> stringResource(R.string.tts_fallback_offline_only)
                                            }
                                        },
                                        onSelect = { viewModel.updateFallbackPolicy(it) },
                                    )
                                }
                            }
                        }
                    }

                    TTSEngineType.EDGE_TTS -> {
                        AudioSettingsCard(title = stringResource(R.string.tts_engine_edge)) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        AudioMonochromeIconBadge(
                                            icon = Icons.Rounded.GraphicEq,
                                            size = 34.dp,
                                            iconSize = 18.dp,
                                        )
                                        Text(
                                            text = stringResource(R.string.tts_engine_edge),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        shadowElevation = 0.dp,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.tts_edge_free_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = "Tap a voice to select · Play button appears once a local sample is cached from your book",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    TtsVoiceCatalog.edgeVoices.forEachIndexed { index, edgeVoice ->
                                        val isSelected = prefs.edgeVoice == edgeVoice.shortName
                                        val previewKey = "edge:${edgeVoice.shortName}"
                                        val hasSample = availablePreviewKeys.contains(
                                            TtsVoicePreviewPlayer.clipKey(TTSEngineType.EDGE_TTS, edgeVoice.shortName),
                                        )
                                        val isDownloaded = downloadedVoiceTags.contains("EDGE_TTS:${edgeVoice.shortName}")
                                        val isMultilingual = TtsVoiceCatalog.isMultilingualEdgeVoice(edgeVoice.shortName)
                                        val badges = buildList {
                                            if (isMultilingual) add("Multilingual")
                                            if (isDownloaded) add("Downloaded")
                                        }
                                        AudioVoiceSegmentedRow(
                                            title = edgeVoice.displayName,
                                            subtitle = "${edgeVoice.regionLabel} · ${edgeVoice.gender}",
                                            selected = isSelected,
                                            onSelect = { viewModel.updateEdgeVoice(edgeVoice.shortName) },
                                            shape = audioSegmentedShape(index, TtsVoiceCatalog.edgeVoices.size),
                                            badges = badges,
                                            showPreviewButton = hasSample,
                                            isPlayingPreview = playingPreviewId == previewKey,
                                            isLoadingPreview = loadingPreviewId == previewKey,
                                            onTogglePreview = { viewModel.toggleEdgeVoicePreview(edgeVoice) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    TTSEngineType.OFFLINE_NEURAL_AI -> {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            AudioSectionHeader(
                                title = "HD Offline Voices",
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                            Surface(
                                shape = audioSegmentedShape(0, 2),
                                color = audioCardSurfaceColor(),
                                shadowElevation = 0.dp,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    if (downloadedOfflineModels.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.tts_no_offline_model_downloaded),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        Text(
                                            text = "Tap a voice to select · Play button appears once a local sample is cached",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            downloadedOfflineModels.forEachIndexed { idx, model ->
                                                val isModelSelected = prefs.selectedTTSModel == model.name
                                                val spkId = if (isModelSelected) prefs.selectedSpeaker else 0
                                                val voiceKey = "${model.name}_spk$spkId"
                                                val hasSample = availablePreviewKeys.contains(
                                                    TtsVoicePreviewPlayer.clipKey(TTSEngineType.OFFLINE_NEURAL_AI, voiceKey),
                                                )
                                                val isDownloaded = downloadedVoiceTags.contains("OFFLINE_NEURAL_AI:$voiceKey")
                                                AudioVoiceSegmentedRow(
                                                    title = model.name,
                                                    subtitle = model.locale,
                                                    selected = isModelSelected,
                                                    onSelect = { viewModel.selectOfflineNeuralModel(model.name) },
                                                    shape = audioSegmentedShape(idx, downloadedOfflineModels.size),
                                                    badges = if (isDownloaded) listOf("Downloaded") else emptyList(),
                                                    showPreviewButton = hasSample,
                                                    isPlayingPreview = playingPreviewId == "offline:$voiceKey",
                                                    isLoadingPreview = loadingPreviewId == "offline:$voiceKey",
                                                    onTogglePreview = { viewModel.toggleOfflineNeuralPreview(model.name, spkId) },
                                                )
                                            }
                                        }
                                        val activeModel = downloadedOfflineModels.firstOrNull { it.name == prefs.selectedTTSModel }
                                        if (activeModel != null && activeModel.speakers.size > 1) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = stringResource(R.string.tts_offline_speakers_label),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                activeModel.speakers.forEachIndexed { sIdx, spk ->
                                                    val voiceKey = "${activeModel.name}_spk${spk.index}"
                                                    val hasSample = availablePreviewKeys.contains(
                                                        TtsVoicePreviewPlayer.clipKey(TTSEngineType.OFFLINE_NEURAL_AI, voiceKey),
                                                    )
                                                    AudioVoiceSegmentedRow(
                                                        title = spk.name.ifBlank { "Speaker ${spk.index + 1}" },
                                                        subtitle = activeModel.locale,
                                                        selected = prefs.selectedSpeaker == spk.index,
                                                        onSelect = { viewModel.selectOfflineNeuralSpeaker(spk.index) },
                                                        shape = audioSegmentedShape(sIdx, activeModel.speakers.size),
                                                        showPreviewButton = hasSample,
                                                        isPlayingPreview = playingPreviewId == "offline:$voiceKey",
                                                        isLoadingPreview = loadingPreviewId == "offline:$voiceKey",
                                                        onTogglePreview = { viewModel.toggleOfflineNeuralPreview(activeModel.name, spk.index) },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            Surface(
                                onClick = { navController.navigate(Screens.TTSModelsListPageScreen.route) },
                                shape = audioSegmentedShape(1, 2),
                                color = audioCardSurfaceColor(),
                                shadowElevation = 0.dp,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 60.dp)
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    AudioMonochromeIconBadge(icon = Icons.Outlined.RecordVoiceOver)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Offline Voices",
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        Text(
                                            text = "Download voices to listen without internet",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Icon(
                                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    TTSEngineType.SYSTEM -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AudioSectionHeader(title = stringResource(R.string.tts_engine_system))
                            Surface(
                                onClick = { navController.navigate(Screens.TtsSetScreen.route) },
                                shape = RoundedCornerShape(24.dp),
                                color = audioCardSurfaceColor(),
                                shadowElevation = 0.dp,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 60.dp)
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    AudioMonochromeIconBadge(icon = Icons.Outlined.GraphicEq)
                                    Text(
                                        text = stringResource(R.string.system_tts_speakers_manage),
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Pronunciation Segmented Stack (zero dividers, full-row ✓/✕ switches, borderless fields)
        item {
            var bookSpellingInput by remember { mutableStateOf("") }
            var spokenSpellingInput by remember { mutableStateOf("") }
            val pronunciationRules = remember(prefs.customPronunciationsJson) {
                TtsTextPreprocessor.parsePronunciations(prefs.customPronunciationsJson)
            }
            val context = LocalContext.current
            var showPrepassLogDialog by remember { mutableStateOf(false) }
            var prepassLogText by remember { mutableStateOf("") }
            var titleTapCount by remember { mutableIntStateOf(0) }
            var lastTitleTapMs by remember { mutableLongStateOf(0L) }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AudioSectionHeader(
                    title = "Pronunciation",
                    modifier = Modifier.clickable(
                        interactionSource = null,
                        indication = null,
                    ) {
                        val now = System.currentTimeMillis()
                        if (now - lastTitleTapMs > 1200L) {
                            titleTapCount = 1
                        } else {
                            titleTapCount += 1
                        }
                        lastTitleTapMs = now
                        if (titleTapCount >= 5) {
                            titleTapCount = 0
                            prepassLogText = TtsTextPreprocessor.readLastPrepassLog(context)
                            showPrepassLogDialog = true
                        }
                    },
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    AudioSegmentedSwitchRow(
                        title = "Better Hindi & Indian Names",
                        subtitle = "Improves pronunciation for Hindi lines and Indian names",
                        checked = prefs.devanagariHinglishAudio,
                        onCheckedChange = { viewModel.updateDevanagariHinglishAudio(it) },
                        shape = audioSegmentedShape(0, 3),
                        icon = Icons.Rounded.Translate,
                    )
                    AudioSegmentedSwitchRow(
                        title = "Studio Voice Polish",
                        subtitle = "Gentle de-harshing, loudness leveling & edge fades (toggle live A/B)",
                        checked = prefs.studioVoicePolish,
                        onCheckedChange = { viewModel.updateStudioVoicePolish(it) },
                        shape = audioSegmentedShape(1, 3),
                        icon = Icons.Outlined.AutoAwesome,
                    )
                    Surface(
                        shape = audioSegmentedShape(2, 3),
                        color = audioCardSurfaceColor(),
                        shadowElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.tts_custom_pronunciation_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val fieldColors = TextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                disabledIndicatorColor = Color.Transparent,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextField(
                                    value = bookSpellingInput,
                                    onValueChange = { bookSpellingInput = it },
                                    placeholder = {
                                        Text(
                                            text = stringResource(R.string.tts_pronunciation_book_hint),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = fieldColors,
                                    modifier = Modifier.weight(1f),
                                )
                                TextField(
                                    value = spokenSpellingInput,
                                    onValueChange = { spokenSpellingInput = it },
                                    placeholder = {
                                        Text(
                                            text = stringResource(R.string.tts_pronunciation_spoken_hint),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = fieldColors,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            FilledTonalButton(
                                onClick = {
                                    viewModel.addPronunciationRule(bookSpellingInput, spokenSpellingInput)
                                    bookSpellingInput = ""
                                    spokenSpellingInput = ""
                                },
                                enabled = bookSpellingInput.isNotBlank() && spokenSpellingInput.isNotBlank(),
                                shape = CircleShape,
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.tts_pronunciation_add))
                            }
                            if (pronunciationRules.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    pronunciationRules.forEachIndexed { idx, rule ->
                                        Surface(
                                            shape = audioSegmentedShape(idx, pronunciationRules.size),
                                            color = audioNestedSurfaceColor(),
                                            shadowElevation = 0.dp,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = "${rule.bookSpelling}  →  ${rule.spokenSpelling}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Surface(
                                                    onClick = { viewModel.removePronunciationRule(rule) },
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                    shadowElevation = 0.dp,
                                                    modifier = Modifier.size(34.dp),
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            Icons.Outlined.DeleteOutline,
                                                            contentDescription = stringResource(R.string.delete),
                                                            modifier = Modifier.size(18.dp),
                                                            tint = MaterialTheme.colorScheme.error,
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
                }
            }
            if (showPrepassLogDialog) {
                AlertDialog(
                    onDismissRequest = { showPrepassLogDialog = false },
                    title = { Text("Last Hinglish Pre-pass Log") },
                    text = {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                        ) {
                            Text(
                                text = prepassLogText,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Hinglish Pre-pass Log", prepassLogText))
                                Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                            },
                        ) {
                            Text("Copy")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showPrepassLogDialog = false }) {
                            Text("Close")
                        }
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioPlayerHighlightsScreen(
    viewModel: AudioPlayerSettingsViewModel = hiltViewModel(),
) {
    val navController = LocalNavController.current
    val ttsPrefs by viewModel.ttsPreferences.collectAsStateWithLifecycle()
    val regionalGeminiVoices by viewModel.regionalGeminiVoices.collectAsStateWithLifecycle()
    val playingPreviewId by viewModel.playingPreviewVoiceId.collectAsStateWithLifecycle()
    val loadingPreviewId by viewModel.loadingPreviewVoiceId.collectAsStateWithLifecycle()
    val availablePreviewKeys by viewModel.availablePreviewKeys.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val collapseThresholdPx = with(density) { 48.dp.roundToPx() }
    val expandThresholdPx = with(density) { 12.dp.roundToPx() }
    var isPreviewCollapsed by remember { mutableStateOf(false) }

    val scrollDepthPx by remember(collapseThresholdPx) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) collapseThresholdPx + 1
            else listState.firstVisibleItemScrollOffset
        }
    }
    LaunchedEffect(scrollDepthPx, collapseThresholdPx, expandThresholdPx) {
        when {
            !isPreviewCollapsed && scrollDepthPx > collapseThresholdPx -> isPreviewCollapsed = true
            isPreviewCollapsed && scrollDepthPx < expandThresholdPx -> isPreviewCollapsed = false
        }
    }
    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8
        }
    }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    ExpressiveSubPageScaffold(
        title = stringResource(R.string.audio_player_highlights_title),
        onBack = { navController.navigateUp() },
        isScrolled = isScrolled,
    ) { topContentPadding ->
        val prefs = ttsPrefs ?: return@ExpressiveSubPageScaffold
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topContentPadding + 4.dp),
        ) {
            // Pinned Collapsing Sticky Live Preview Header (hysteresis-guarded, zero bounce oscillation)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                CollapsingStickyHighlightsPreviewHeader(
                    playerButtonStyle = prefs.playerButtonStyle,
                    highlightStyle = prefs.highlightStyle,
                    liveWordHighlightEnabled = prefs.liveWordHighlightEnabled,
                    isCollapsed = isPreviewCollapsed,
                )
            }

            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    start = 16.dp,
                    top = 8.dp,
                    end = 16.dp,
                    bottom = navBottom + 32.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                // Live Word-Fill & Dance M3 Expressive toggle
                item {
                    AudioSegmentedSwitchRow(
                        title = "Live Word-Fill & Dance",
                        subtitle = "Word-by-word ink sweep & gentle outer-player lift across all 4 highlight styles",
                        checked = prefs.liveWordHighlightEnabled,
                        onCheckedChange = { viewModel.updateLiveWordHighlightEnabled(it) },
                        shape = RoundedCornerShape(24.dp),
                        icon = Icons.Rounded.AutoAwesome,
                    )
                }

                // Player Layout (M3 1.5.0 Connected ButtonGroup)
                item {
                    AudioSettingsCard(title = stringResource(R.string.tts_player_layout_label)) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ConnectedOptionButtonGroup(
                                options = listOf(
                                    PlayerButtonStyle.CLASSIC_CENTERED,
                                    PlayerButtonStyle.EXPRESSIVE_ASYMMETRIC,
                                ),
                                selectedOption = prefs.playerButtonStyle,
                                labelProvider = { style ->
                                    if (style == PlayerButtonStyle.CLASSIC_CENTERED) {
                                        stringResource(R.string.tts_player_layout_classic)
                                    } else {
                                        stringResource(R.string.tts_player_layout_asymmetric)
                                    }
                                },
                                onSelect = { viewModel.updatePlayerButtonStyle(it) },
                            )
                            Text(
                                text = if (prefs.playerButtonStyle == PlayerButtonStyle.CLASSIC_CENTERED) {
                                    stringResource(R.string.player_layout_classic_desc)
                                } else {
                                    stringResource(R.string.player_layout_asymmetric_desc)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // In-Reader Collapse Behavior (3-Stage vs Direct Circle)
                item {
                    val context = LocalContext.current
                    val uiPrefs = remember(context) {
                        context.applicationContext.getSharedPreferences("tts_player_ui_prefs", Context.MODE_PRIVATE)
                    }
                    var directCollapseToCircle by remember {
                        mutableStateOf(uiPrefs.getBoolean("direct_collapse_to_circle", false))
                    }
                    AudioSettingsCard(title = "Collapse Behavior") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ConnectedOptionButtonGroup(
                                options = listOf(false, true),
                                selectedOption = directCollapseToCircle,
                                labelProvider = { direct ->
                                    if (direct) "Direct Circle" else "3-Stage"
                                },
                                onSelect = { direct ->
                                    directCollapseToCircle = direct
                                    uiPrefs.edit().putBoolean("direct_collapse_to_circle", direct).apply()
                                },
                            )
                            Text(
                                text = if (directCollapseToCircle) {
                                    "Skips the mini-pill and collapses directly between the Full player and the floating Corner Circle."
                                } else {
                                    "Collapses Full player -> Shortcut Mini-Pill -> floating Corner Circle."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Highlight Style — clean 2x2 Bento grid (zero orphan rows)
                item {
                    val highlightOptions = listOf(
                        TtsHighlightStyle.EXPRESSIVE_TYPE to R.string.tts_highlight_expressive_type,
                        TtsHighlightStyle.FOCUS_DIMMING to R.string.tts_highlight_focus_dimming,
                        TtsHighlightStyle.SOFT_TONAL_PILL to R.string.tts_highlight_soft_pill,
                        TtsHighlightStyle.LEFT_ACCENT_BAR to R.string.tts_highlight_left_bar,
                    )
                    val rows = remember { highlightOptions.chunked(2) }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AudioSectionHeader(title = stringResource(R.string.tts_highlight_style_label))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            rows.forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    rowItems.forEach { (style, labelRes) ->
                                        val selected = prefs.highlightStyle == style
                                        val bg = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            audioCardSurfaceColor()
                                        }
                                        val fg = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                        Surface(
                                            onClick = { viewModel.updateHighlightStyle(style) },
                                            shape = RoundedCornerShape(18.dp),
                                            color = bg,
                                            contentColor = fg,
                                            shadowElevation = 0.dp,
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 52.dp)
                                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (selected) MaterialTheme.colorScheme.primary
                                                            else MaterialTheme.colorScheme.surfaceContainerHighest,
                                                        ),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    if (selected) {
                                                        Icon(
                                                            imageVector = Icons.Default.Check,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onPrimary,
                                                            modifier = Modifier.size(14.dp),
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = stringResource(labelRes),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

        // Dual-Voice Hindi Dialogue — unclipped 2-line segmented cards with 40dp circular preview button
        if (prefs.ttsEngineType != TTSEngineType.GEMINI) {
            item {
                val hindiOptions = remember(regionalGeminiVoices) {
                    TtsVoiceCatalog.hindiDialogueVoices(regionalGeminiVoices)
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AudioSectionHeader(title = stringResource(R.string.tts_dual_voice_hindi_title))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        AudioSegmentedSwitchRow(
                            title = stringResource(R.string.tts_dual_voice_hindi_title),
                            subtitle = stringResource(R.string.tts_dual_voice_hindi_desc),
                            checked = prefs.dualVoiceHindiDialogue,
                            onCheckedChange = { viewModel.updateDualVoiceHindiDialogue(it) },
                            shape = if (prefs.dualVoiceHindiDialogue) {
                                audioSegmentedShape(0, 2)
                            } else {
                                RoundedCornerShape(24.dp)
                            },
                            icon = Icons.Rounded.Translate,
                        )
                        androidx.compose.animation.AnimatedVisibility(visible = prefs.dualVoiceHindiDialogue) {
                            Surface(
                                shape = audioSegmentedShape(1, 2),
                                color = audioCardSurfaceColor(),
                                shadowElevation = 0.dp,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "${stringResource(R.string.tts_hindi_dialogue_voice_label)} · Preview plays when a sample is cached",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        hindiOptions.forEachIndexed { idx, option ->
                                            val isSelected = prefs.hindiDialogueVoice == option.id
                                            val previewKey = if (option.isEdgeVoice) {
                                                "edge:${option.id}"
                                            } else {
                                                "gemini:${option.id}"
                                            }
                                            val hasSample = availablePreviewKeys.contains(
                                                TtsVoicePreviewPlayer.clipKey(
                                                    if (option.isEdgeVoice) TTSEngineType.EDGE_TTS else TTSEngineType.GEMINI,
                                                    option.id,
                                                ),
                                            )
                                            AudioVoiceSegmentedRow(
                                                title = option.label,
                                                subtitle = option.subtitle,
                                                selected = isSelected,
                                                onSelect = { viewModel.updateHindiDialogueVoice(option.id) },
                                                shape = audioSegmentedShape(idx, hindiOptions.size),
                                                showPreviewButton = true,
                                                previewEnabled = hasSample,
                                                isPlayingPreview = playingPreviewId == previewKey,
                                                isLoadingPreview = loadingPreviewId == previewKey,
                                                onTogglePreview = {
                                                    if (option.isEdgeVoice) {
                                                        viewModel.toggleEdgeVoicePreview(
                                                            TtsVoiceCatalog.findEdgeVoice(option.id),
                                                        )
                                                    } else {
                                                        viewModel.toggleGeminiVoicePreview(
                                                            voice = TtsVoiceCatalog.findGeminiVoice(option.id),
                                                            model = prefs.geminiModel,
                                                            stylePrompt = prefs.geminiStylePrompt,
                                                        )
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

        // Chunky Stepped Cache Limit Slider
        item {
            AudioExpressiveCacheLimitSlider(
                currentLimitMb = prefs.audioPoolMaxMb,
                onLimitSelected = { viewModel.updateAudioPoolMaxMb(it) },
            )
        }

        // Auto-Scroll & Highlight Sync Offset Segmented Stack
        item {
            var syncOffsetPreview by remember(prefs.highlightSyncOffsetSec) {
                mutableFloatStateOf(prefs.highlightSyncOffsetSec)
            }
            val offsetLabel = formatCacheOffsetSec(syncOffsetPreview)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AudioSectionHeader(title = "Narration Sync")
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    AudioSegmentedSwitchRow(
                        title = stringResource(R.string.tts_auto_scroll_title),
                        subtitle = stringResource(R.string.tts_auto_scroll_desc),
                        checked = prefs.autoScrollWithNarration,
                        onCheckedChange = { viewModel.updateAutoScrollWithNarration(it) },
                        shape = audioSegmentedShape(0, 2),
                    )
                    Surface(
                        shape = audioSegmentedShape(1, 2),
                        color = audioCardSurfaceColor(),
                        shadowElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.tts_sync_offset_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shadowElevation = 0.dp,
                                ) {
                                    Text(
                                        text = offsetLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.tts_sync_offset_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Slider(
                                value = syncOffsetPreview,
                                onValueChange = { syncOffsetPreview = it },
                                onValueChangeFinished = { viewModel.updateHighlightSyncOffsetSec(syncOffsetPreview) },
                                valueRange = -2.0f..2.0f,
                                steps = 39,
                                thumbSize = 24.dp,
                                trackHeight = 12.dp,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                ),
                                modifier = Modifier.fillMaxWidth(),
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CollapsingStickyHighlightsPreviewHeader(
    playerButtonStyle: PlayerButtonStyle,
    highlightStyle: TtsHighlightStyle,
    liveWordHighlightEnabled: Boolean,
    isCollapsed: Boolean,
) {
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val topColor = if (isLight) {
        lerp(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.surfaceContainerLow, 0.38f)
    } else {
        lerp(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.surfaceContainer, 0.50f)
    }
    val bottomColor = if (isLight) {
        lerp(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.surfaceContainer, 0.54f)
    } else {
        lerp(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.colorScheme.secondaryContainer, 0.16f)
    }
    val proseBg = MaterialTheme.colorScheme.surface.copy(alpha = if (isLight) 0.78f else 0.65f)
    val layoutLabel = if (playerButtonStyle == PlayerButtonStyle.CLASSIC_CENTERED) {
        stringResource(R.string.tts_player_layout_classic)
    } else {
        stringResource(R.string.tts_player_layout_asymmetric)
    }
    val highlightLabel = when (highlightStyle) {
        TtsHighlightStyle.EXPRESSIVE_TYPE -> stringResource(R.string.tts_highlight_expressive_type)
        TtsHighlightStyle.FOCUS_DIMMING -> stringResource(R.string.tts_highlight_focus_dimming)
        TtsHighlightStyle.SOFT_TONAL_PILL -> stringResource(R.string.tts_highlight_soft_pill)
        TtsHighlightStyle.LEFT_ACCENT_BAR -> stringResource(R.string.tts_highlight_left_bar)
    }

    val sampleWords = remember {
        listOf("Morning", "light", "drifted", "softly", "across", "the", "quiet", "courtyard.")
    }
    var loopProgress by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(liveWordHighlightEnabled) {
        if (!liveWordHighlightEnabled) {
            loopProgress = 0.58f
            return@LaunchedEffect
        }
        val cycleMs = 3400L
        val startMs = SystemClock.elapsedRealtime()
        while (true) {
            withFrameNanos {
                val elapsed = (SystemClock.elapsedRealtime() - startMs) % cycleMs
                loopProgress = (elapsed.toFloat() / (cycleMs * 0.84f)).coerceIn(0f, 1f)
            }
        }
    }

    val containerHeight by animateDpAsState(
        targetValue = if (isCollapsed) 78.dp else 156.dp,
        animationSpec = tween(durationMillis = 220),
        label = "stickyPreviewHeight",
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (isCollapsed) 20.dp else 26.dp,
        animationSpec = tween(durationMillis = 220),
        label = "stickyPreviewCorner",
    )
    val contentPadH by animateDpAsState(
        targetValue = if (isCollapsed) 12.dp else 14.dp,
        animationSpec = tween(durationMillis = 220),
        label = "stickyPreviewPadH",
    )
    val contentPadV by animateDpAsState(
        targetValue = if (isCollapsed) 8.dp else 12.dp,
        animationSpec = tween(durationMillis = 220),
        label = "stickyPreviewPadV",
    )
    val density = LocalDensity.current
    val danceLiftPx = with(density) { 2.0.dp.toPx() }

    val baseInk = MaterialTheme.colorScheme.onSurface
    val activeInkColor = when (highlightStyle) {
        TtsHighlightStyle.EXPRESSIVE_TYPE -> MaterialTheme.colorScheme.primary
        TtsHighlightStyle.SOFT_TONAL_PILL -> MaterialTheme.colorScheme.onPrimaryContainer
        TtsHighlightStyle.FOCUS_DIMMING,
        TtsHighlightStyle.LEFT_ACCENT_BAR -> baseInk
    }
    val unreadAlpha = when (highlightStyle) {
        TtsHighlightStyle.FOCUS_DIMMING -> 0.34f
        TtsHighlightStyle.EXPRESSIVE_TYPE -> 0.42f
        TtsHighlightStyle.SOFT_TONAL_PILL -> 0.46f
        TtsHighlightStyle.LEFT_ACCENT_BAR -> 0.46f
    }
    val proseInnerBg = when (highlightStyle) {
        TtsHighlightStyle.SOFT_TONAL_PILL -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        TtsHighlightStyle.LEFT_ACCENT_BAR -> MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
        else -> Color.Transparent
    }

    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = Color.Transparent,
        shadowElevation = if (isCollapsed) 2.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(containerHeight),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
                .padding(horizontal = contentPadH, vertical = contentPadV),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            if (!isCollapsed) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                            shadowElevation = 0.dp,
                        ) {
                            Text(
                                text = "LIVE PREVIEW",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (liveWordHighlightEnabled) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.75f)
                            },
                            shadowElevation = 0.dp,
                        ) {
                            Text(
                                text = if (liveWordHighlightEnabled) "Word-Fill" else "Classic",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (liveWordHighlightEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Text(
                        text = highlightLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Live 1-2 line animated prose strip (both expanded and collapsed)
            Surface(
                shape = RoundedCornerShape(if (isCollapsed) 14.dp else 16.dp),
                color = proseBg,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (isCollapsed) 10.dp else 12.dp,
                            vertical = if (isCollapsed) 8.dp else 10.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (highlightStyle == TtsHighlightStyle.LEFT_ACCENT_BAR) {
                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .height(if (isCollapsed) 28.dp else 36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(proseInnerBg)
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                    ) {
                        if (!liveWordHighlightEnabled) {
                            Text(
                                text = sampleWords.joinToString(" "),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = if (isCollapsed) 13.sp else 14.5.sp,
                                    lineHeight = if (isCollapsed) 17.sp else 20.sp,
                                    fontWeight = if (highlightStyle == TtsHighlightStyle.EXPRESSIVE_TYPE) {
                                        FontWeight.Bold
                                    } else {
                                        FontWeight.SemiBold
                                    },
                                ),
                                color = activeInkColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                val wordCount = sampleWords.size.coerceAtLeast(1)
                                sampleWords.forEachIndexed { idx, word ->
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
                                        label = "stickyPreviewWordLift",
                                    )
                                    val wStyle = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = if (isCollapsed) 13.sp else 14.5.sp,
                                        lineHeight = if (isCollapsed) 17.sp else 20.sp,
                                        fontWeight = if (highlightStyle == TtsHighlightStyle.EXPRESSIVE_TYPE) {
                                            FontWeight.Bold
                                        } else {
                                            FontWeight.SemiBold
                                        },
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
                                            style = wStyle,
                                            color = baseInk.copy(alpha = unreadAlpha),
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                        if (wordFill > 0.005f) {
                                            Text(
                                                text = word,
                                                style = wStyle,
                                                color = activeInkColor,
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

            if (!isCollapsed) {
                // Compact layout badge row reflecting Classic vs Asymmetric player controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = layoutLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(
                            if (playerButtonStyle == PlayerButtonStyle.CLASSIC_CENTERED) 10.dp else 6.dp,
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .height(26.dp)
                                .width(if (playerButtonStyle == PlayerButtonStyle.EXPRESSIVE_ASYMMETRIC) 42.dp else 26.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioMiniBarCoversScreen(
    viewModel: AudioPlayerSettingsViewModel = hiltViewModel(),
) {
    val ttsPrefs by viewModel.ttsPreferences.collectAsStateWithLifecycle()

    AudioSubPageContainer(
        title = stringResource(R.string.audio_minibar_covers_title),
        ttsPrefs = ttsPrefs,
    ) { prefs ->
        val shapeOptions = listOf(
            MiniBarThumbnailShape.CLOVER_4_LEAF to R.string.minibar_shape_clover,
            MiniBarThumbnailShape.COOKIE to R.string.minibar_shape_cookie,
            MiniBarThumbnailShape.SOFT_BURST to R.string.minibar_shape_soft_burst,
            MiniBarThumbnailShape.SUNNY to R.string.minibar_shape_sunny,
            MiniBarThumbnailShape.CIRCLE to R.string.minibar_shape_circle,
        )
        val activeShapeLabelRes = shapeOptions
            .firstOrNull { it.first == prefs.miniBarThumbnailShape }?.second
            ?: R.string.minibar_shape_clover

        // Top Live Mini-Bar Preview Stage
        item {
            AudioMiniBarLivePreviewStage(
                thumbnailShape = prefs.miniBarThumbnailShape,
                spinEnabled = prefs.miniBarSpinEnabled,
                controlStyle = prefs.miniBarControlStyle,
                shapeLabel = stringResource(activeShapeLabelRes),
            )
        }

        // Thumbnail Shape + Spin Segmented Stack
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AudioSectionHeader(title = stringResource(R.string.minibar_thumbnail_shape_label))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Surface(
                        shape = audioSegmentedShape(0, 2),
                        color = audioCardSurfaceColor(),
                        shadowElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                        ) {
                            shapeOptions.forEach { (shapeOpt, labelRes) ->
                                val isSelected = prefs.miniBarThumbnailShape == shapeOpt
                                Surface(
                                    onClick = { viewModel.updateMiniBarThumbnailShape(shapeOpt) },
                                    shape = CircleShape,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    contentColor = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    shadowElevation = 0.dp,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(miniBarShapeFor(shapeOpt))
                                                .background(
                                                    if (isSelected) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                                ),
                                        )
                                        Text(
                                            text = stringResource(labelRes),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    AudioSegmentedSwitchRow(
                        title = stringResource(R.string.minibar_spin_label),
                        subtitle = stringResource(R.string.minibar_spin_desc),
                        checked = prefs.miniBarSpinEnabled,
                        onCheckedChange = { viewModel.updateMiniBarSpinEnabled(it) },
                        shape = audioSegmentedShape(1, 2),
                        icon = Icons.Rounded.Refresh,
                    )
                }
            }
        }

        // Mini-Bar Controls — 2x2 Bento grid wired to miniBarControlStyle
        item {
            val controlOptions = listOf(
                "PLAY_ONLY" to "Play Only",
                "PLAY_NEXT" to "Play + Next",
                "PLAY_PREV" to "Prev + Play",
                "THREE_BUTTONS" to "3 Buttons",
            )
            val rows = remember { controlOptions.chunked(2) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AudioSectionHeader(title = "Mini-Bar Controls")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowItems.forEach { (styleCode, label) ->
                                val isSelected = prefs.miniBarControlStyle == styleCode
                                val showPrev = styleCode == "PLAY_PREV" || styleCode == "THREE_BUTTONS"
                                val showNext = styleCode == "PLAY_NEXT" || styleCode == "THREE_BUTTONS"
                                Surface(
                                    onClick = { viewModel.updateMiniBarControlStyle(styleCode) },
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        audioCardSurfaceColor()
                                    },
                                    contentColor = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    shadowElevation = 0.dp,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            if (showPrev) {
                                                Icon(
                                                    imageVector = Icons.Rounded.SkipPrevious,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isSelected) MaterialTheme.colorScheme.primary
                                                        else MaterialTheme.colorScheme.surfaceContainerHighest,
                                                    ),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.PlayArrow,
                                                    contentDescription = null,
                                                    tint = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                            if (showNext) {
                                                Icon(
                                                    imageVector = Icons.Rounded.SkipNext,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Expanded Sheet Default — borderless M3 1.5.0 Connected ButtonGroup (Cover | Text | Last Used)
        item {
            AudioSettingsCard(title = stringResource(R.string.now_playing_default_sheet_label)) {
                ConnectedOptionButtonGroup(
                    options = listOf(
                        NowPlayingSheetDefaultMode.COVER,
                        NowPlayingSheetDefaultMode.FADED_TEXT,
                        NowPlayingSheetDefaultMode.REMEMBER_LAST,
                    ),
                    selectedOption = prefs.nowPlayingSheetDefaultMode,
                    labelProvider = { mode ->
                        when (mode) {
                            NowPlayingSheetDefaultMode.COVER -> "Cover"
                            NowPlayingSheetDefaultMode.FADED_TEXT -> "Text"
                            NowPlayingSheetDefaultMode.REMEMBER_LAST -> "Last Used"
                        }
                    },
                    onSelect = { viewModel.updateNowPlayingSheetDefaultMode(it) },
                )
            }
        }

        // Editorial Covers Toggle — full-row ✓/✕ Switch
        item {
            AudioSegmentedSwitchRow(
                title = stringResource(R.string.editorial_covers_toggle_label),
                subtitle = stringResource(R.string.editorial_covers_toggle_desc),
                checked = prefs.autoGenerateEditorialCovers,
                onCheckedChange = { viewModel.updateAutoGenerateEditorialCovers(it) },
                shape = RoundedCornerShape(24.dp),
                icon = Icons.Outlined.AutoAwesome,
            )
        }
    }
}

@Composable
fun AudioOfflineManagerScreen(
    viewModel: AudioPlayerSettingsViewModel = hiltViewModel(),
) {
    val navController = LocalNavController.current
    val ttsPrefs by viewModel.ttsPreferences.collectAsStateWithLifecycle()
    val downloadedBooks by viewModel.downloadedAudioBooks.collectAsStateWithLifecycle()
    val unpinnedCacheBytes by viewModel.unpinnedCacheSizeBytes.collectAsStateWithLifecycle()
    val rebuildingChapters by viewModel.rebuildingChapters.collectAsStateWithLifecycle()

    var bookToDeleteOffline by remember { mutableStateOf<DownloadedAudioBookItem?>(null) }
    var showClearAllOfflineDialog by remember { mutableStateOf(false) }
    var showClearCacheDialog by remember { mutableStateOf(false) }
    val totalOfflineBytes = remember(downloadedBooks) {
        downloadedBooks.sumOf { it.summary.totalBytes }
    }
    val totalChapters = remember(downloadedBooks) {
        downloadedBooks.sumOf { it.summary.chapters.size }
    }

    AudioSubPageContainer(
        title = stringResource(R.string.audio_offline_manager_title),
        ttsPrefs = ttsPrefs,
    ) { prefs ->
        // Pixel Music Storage Sense Bento Card
        item {
            AudioStorageSenseCard(
                unpinnedCacheBytes = unpinnedCacheBytes,
                pinnedOfflineBytes = totalOfflineBytes,
                poolLimitMb = prefs.audioPoolMaxMb,
                onClearCache = { showClearCacheDialog = true },
            )
        }

        // Downloaded Chapters Section
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AudioSectionHeader(
                    title = if (totalChapters > 0) {
                        "${stringResource(R.string.audio_offline_downloaded_label)} · ${pluralStringResource(R.plurals.audio_offline_chapters, totalChapters, totalChapters)}"
                    } else {
                        stringResource(R.string.audio_offline_downloaded_label)
                    },
                    trailing = if (downloadedBooks.isNotEmpty()) {
                        {
                            FilledTonalButton(
                                onClick = { showClearAllOfflineDialog = true },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                ),
                                modifier = Modifier.height(32.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.audio_offline_clear_all),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    } else null,
                )

                if (downloadedBooks.isEmpty()) {
                    AudioEmptyStateCard(
                        icon = Icons.Outlined.CloudDownload,
                        title = stringResource(R.string.audio_offline_empty),
                        subtitle = stringResource(R.string.audio_offline_empty_desc),
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        downloadedBooks.forEachIndexed { idx, item ->
                            OfflineAudioBookSection(
                                item = item,
                                shape = audioSegmentedShape(idx, downloadedBooks.size),
                                rebuildingChapters = rebuildingChapters,
                                onOpenBook = { book ->
                                    val firstCh = item.summary.chapters.firstOrNull()
                                    if (firstCh != null && !book.fileType.equals("pdf", ignoreCase = true)) {
                                        val displayLabel = when (firstCh.engine) {
                                            TTSEngineType.GEMINI.name -> "Gemini ${firstCh.voice.substringBefore("_")}"
                                            TTSEngineType.EDGE_TTS.name -> "Microsoft ${TtsVoiceCatalog.findEdgeVoice(firstCh.voice).displayName}"
                                            TTSEngineType.OFFLINE_NEURAL_AI.name -> "HD Offline"
                                            else -> firstCh.voice
                                        }
                                        com.wxn.reader.presentation.mainReader.MainReadViewModel.requestOfflineOpen(
                                            bookId = book.id,
                                            chapterIndex = firstCh.chapterIndex,
                                            savedVoice = com.wxn.reader.util.tts.offline.SavedChapterVoiceInfo(
                                                engine = firstCh.engine,
                                                model = firstCh.model.ifBlank { "default" },
                                                voice = firstCh.voice,
                                                displayName = displayLabel,
                                                isPinned = firstCh.pinned,
                                                cachedPercent = 100,
                                                sizeBytes = firstCh.totalBytes,
                                                totalDurationMs = firstCh.totalDurationMs,
                                            ),
                                            autoPlay = false,
                                        )
                                    }
                                    navController.navigate(
                                        buildReaderRoute(
                                            bookId = book.id,
                                            fileType = book.fileType,
                                            filePath = book.filePath,
                                            coverImage = book.coverImage,
                                            title = book.title,
                                            author = book.author,
                                        ),
                                    )
                                },
                                onPlayChapter = { book, ch ->
                                    if (!book.fileType.equals("pdf", ignoreCase = true)) {
                                        val displayLabel = when (ch.engine) {
                                            TTSEngineType.GEMINI.name -> "Gemini ${ch.voice.substringBefore("_")}"
                                            TTSEngineType.EDGE_TTS.name -> "Microsoft ${TtsVoiceCatalog.findEdgeVoice(ch.voice).displayName}"
                                            TTSEngineType.OFFLINE_NEURAL_AI.name -> "HD Offline"
                                            else -> ch.voice
                                        }
                                        com.wxn.reader.presentation.mainReader.MainReadViewModel.requestOfflineOpen(
                                            bookId = book.id,
                                            chapterIndex = ch.chapterIndex,
                                            savedVoice = com.wxn.reader.util.tts.offline.SavedChapterVoiceInfo(
                                                engine = ch.engine,
                                                model = ch.model.ifBlank { "default" },
                                                voice = ch.voice,
                                                displayName = displayLabel,
                                                isPinned = ch.pinned,
                                                cachedPercent = 100,
                                                sizeBytes = ch.totalBytes,
                                                totalDurationMs = ch.totalDurationMs,
                                            ),
                                            autoPlay = true,
                                        )
                                    }
                                    navController.navigate(
                                        buildReaderRoute(
                                            bookId = book.id,
                                            fileType = book.fileType,
                                            filePath = book.filePath,
                                            coverImage = book.coverImage,
                                            title = book.title,
                                            author = book.author,
                                        ),
                                    )
                                },
                                onDeleteChapter = { chIdx, engine, voice ->
                                    viewModel.deleteOfflineChapter(item.bookId, chIdx, engine, voice)
                                },
                                onExportChapter = { chIdx, chTitle, engine, voice ->
                                    viewModel.exportOfflineChapterAudiobook(
                                        bookId = item.bookId,
                                        chapterIndex = chIdx,
                                        bookTitle = item.book?.title.orEmpty(),
                                        bookAuthor = item.book?.author.orEmpty(),
                                        chapterTitle = chTitle,
                                        engine = engine,
                                        voice = voice,
                                    )
                                },
                                onRebuildChapter = { chIdx, engine, voice ->
                                    viewModel.rebuildOfflineChapter(item.bookId, chIdx, engine, voice)
                                },
                                onDeleteBook = {
                                    bookToDeleteOffline = item
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    bookToDeleteOffline?.let { target ->
        val bookTitle = target.book?.title ?: "Book #${target.bookId}"
        AlertDialog(
            onDismissRequest = { bookToDeleteOffline = null },
            title = { Text(stringResource(R.string.delete_book_offline_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.delete_book_offline_desc,
                        target.summary.chapters.size,
                        bookTitle,
                    ),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteOfflineBook(target.bookId)
                        bookToDeleteOffline = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { bookToDeleteOffline = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showClearCacheDialog) {
        AlertDialog(
            onDismissRequest = { showClearCacheDialog = false },
            title = { Text(stringResource(R.string.audio_offline_clear_cache)) },
            text = { Text(stringResource(R.string.audio_offline_clear_cache_desc, formatBytesLabel(unpinnedCacheBytes))) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearUnpinnedAutoCache()
                        showClearCacheDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showClearAllOfflineDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllOfflineDialog = false },
            title = { Text(stringResource(R.string.audio_offline_clear_all)) },
            text = { Text(stringResource(R.string.audio_offline_clear_all_desc, formatBytesLabel(totalOfflineBytes))) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAllOfflineAudio()
                        showClearAllOfflineDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllOfflineDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun OfflineAudioBookSection(
    item: DownloadedAudioBookItem,
    shape: RoundedCornerShape,
    rebuildingChapters: Map<Pair<Long, Int>, Float?>,
    onOpenBook: (com.wxn.base.bean.Book) -> Unit,
    onPlayChapter: (com.wxn.base.bean.Book, com.wxn.reader.util.tts.offline.OfflineChapterManifest) -> Unit,
    onDeleteChapter: (Int, String, String) -> Unit,
    onExportChapter: (Int, String, String, String) -> Unit,
    onRebuildChapter: (Int, String, String) -> Unit,
    onDeleteBook: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val book = item.book
    val title = book?.title ?: "Book #${item.bookId}"

    Surface(
        shape = shape,
        color = audioCardSurfaceColor(),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 40.dp, height = 54.dp)
                        .clip(RoundedCornerShape(8.dp)),
                ) {
                    BookCover(
                        coverImage = book?.coverImage,
                        title = title,
                        author = book?.author.orEmpty(),
                        isAudiobook = false,
                        showText = false,
                        shape = RoundedCornerShape(8.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${pluralStringResource(R.plurals.audio_offline_chapters, item.summary.chapters.size, item.summary.chapters.size)} · ${formatBytesLabel(item.summary.totalBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (book != null) {
                    FilledTonalButton(
                        onClick = { onOpenBook(book) },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.audio_offline_open_book),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                Surface(
                    onClick = onDeleteBook,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shadowElevation = 0.dp,
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.delete),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            androidx.compose.animation.AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    item.summary.chapters.forEachIndexed { chListIdx, ch ->
                        val modeLabel = when (ch.mode) {
                            OfflineTtsMode.HIGH_QUALITY_GEMINI -> stringResource(R.string.tts_engine_gemini)
                            OfflineTtsMode.OFFLINE_NEURAL_AI -> stringResource(R.string.tts_download_offline_neural)
                            OfflineTtsMode.FAST_EDGE -> stringResource(R.string.tts_engine_edge)
                        }
                        Surface(
                            shape = audioSegmentedShape(chListIdx, item.summary.chapters.size),
                            color = audioNestedSurfaceColor(),
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ch.chapterTitle.ifBlank {
                                            stringResource(R.string.audio_offline_chapter_fallback, ch.chapterIndex + 1)
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "$modeLabel (${ch.voice}) · ${formatBytesLabel(ch.totalBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (book != null) {
                                    Surface(
                                        onClick = { onPlayChapter(book, ch) },
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shadowElevation = 0.dp,
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Rounded.PlayArrow,
                                                contentDescription = stringResource(R.string.tts_action_play),
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    onClick = {
                                        val chTitle = ch.chapterTitle.ifBlank {
                                            "Chapter ${ch.chapterIndex + 1}"
                                        }
                                        onExportChapter(ch.chapterIndex, chTitle, ch.engine, ch.voice)
                                    },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    shadowElevation = 0.dp,
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.Download,
                                            contentDescription = stringResource(R.string.tts_export_audiobook),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                val isRebuilding = rebuildingChapters.containsKey(item.bookId to ch.chapterIndex)
                                val rebuildProgress = rebuildingChapters[item.bookId to ch.chapterIndex]
                                Surface(
                                    onClick = { onRebuildChapter(ch.chapterIndex, ch.engine, ch.voice) },
                                    enabled = !isRebuilding,
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    shadowElevation = 0.dp,
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (isRebuilding) {
                                            if (rebuildProgress != null) {
                                                CircularProgressIndicator(
                                                    progress = { rebuildProgress.coerceIn(0f, 1f) },
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                )
                                            } else {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                )
                                            }
                                        } else {
                                            Icon(
                                                Icons.Rounded.Refresh,
                                                contentDescription = stringResource(R.string.tts_rebuild_chapter),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    onClick = { onDeleteChapter(ch.chapterIndex, ch.engine, ch.voice) },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    shadowElevation = 0.dp,
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = stringResource(R.string.delete),
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp),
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
}

@Composable
private fun AudioSettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AudioSectionHeader(title = title)
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = audioCardSurfaceColor(),
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                content()
            }
        }
    }
}

internal fun formatBytesLabel(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return if (mb >= 1.0) {
        String.format(Locale.US, "%.1f MB", mb)
    } else {
        String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
    }
}
