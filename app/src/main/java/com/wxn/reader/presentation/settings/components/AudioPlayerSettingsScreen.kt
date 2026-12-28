package com.wxn.reader.presentation.settings.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.InputChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.wxn.reader.presentation.home.components.miniBarShapeFor
import com.wxn.reader.presentation.settings.viewmodels.AudioPlayerSettingsViewModel
import com.wxn.reader.presentation.settings.viewmodels.DownloadedAudioBookItem
import com.wxn.reader.presentation.sharedComponents.BookCover
import com.wxn.reader.presentation.sharedComponents.ExpressiveSubPageScaffold
import com.wxn.reader.util.tts.EdgeVoiceOption
import com.wxn.reader.util.tts.GeminiKeyHealth
import com.wxn.reader.util.tts.GeminiKeyStatus
import com.wxn.reader.util.tts.GeminiModelCapacity
import com.wxn.reader.util.tts.GeminiTtsClient
import com.wxn.reader.util.tts.GeminiTtsCredentialStore
import com.wxn.reader.util.tts.GeminiVoiceOption
import com.wxn.reader.util.tts.TtsTextPreprocessor
import com.wxn.reader.util.tts.TtsVoiceCatalog
import com.wxn.reader.util.tts.TtsVoicePreviewPlayer
import com.wxn.reader.util.tts.offline.OfflineTtsMode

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
                bottom = navBottom + 28.dp,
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
        item {
            AudioSettingsCard(title = stringResource(R.string.tts_set_engine)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TTSEngineType.selectableEngines.forEach { engine ->
                        val selected = prefs.ttsEngineType == engine
                        val label = when (engine) {
                            TTSEngineType.GEMINI -> stringResource(R.string.tts_engine_gemini)
                            TTSEngineType.EDGE_TTS -> stringResource(R.string.tts_engine_edge)
                            TTSEngineType.SYSTEM -> stringResource(R.string.tts_engine_system_short)
                            TTSEngineType.OFFLINE_NEURAL_AI -> stringResource(R.string.tts_engine_offline_ai)
                        }
                        Surface(
                            onClick = { viewModel.updateEngineType(engine) },
                            shape = CircleShape,
                            color = if (selected) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            contentColor = if (selected) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (selected) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                )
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.tts_engine_gemini),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (savedApiKey.isNotBlank()) {
                                IconButton(
                                    onClick = { viewModel.refreshGeminiVoices(force = true) },
                                    modifier = Modifier.size(30.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.Refresh,
                                        contentDescription = stringResource(R.string.tts_refresh_voices),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Text(
                                    text = stringResource(R.string.gemini_voices_count, allGeminiVoices.size),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }

                    // M3 Expressive "Gemini Capacity" Bento Card (outer 28dp tonal card, zero 1dp outlines)
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            val anyCapHit = geminiModelCapacity.values.any { it.isCapHit }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.tts_gemini_capacity_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = if (anyCapHit) {
                                        MaterialTheme.colorScheme.errorContainer
                                    } else {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    },
                                    contentColor = if (anyCapHit) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    },
                                ) {
                                    Text(
                                        text = if (anyCapHit) {
                                            "Daily limit reached · Resets 1:30 PM"
                                        } else {
                                            "Resets daily · 1:30 PM"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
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
                                        usedPercent >= 75 -> Color(0xFFE68A00)
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.tertiary
                                    }
                                    Surface(
                                        onClick = { viewModel.updateGeminiModel(modelId) },
                                        shape = RoundedCornerShape(16.dp),
                                        color = tileBg,
                                        contentColor = tileFg,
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
                                                        fontWeight = FontWeight.SemiBold,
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
                                                    text = if (totalCount > 0) "$usedPercent% used" else "0% used",
                                                    style = MaterialTheme.typography.headlineSmall,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(
                                                    text = when (totalCount) {
                                                        0 -> "No keys added"
                                                        1 -> "1 key"
                                                        else -> "$totalCount keys"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = tileFg.copy(alpha = 0.72f),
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

                            // Compact expandable Key 1 / Key 2 pills (raw/masked key tucked behind tap)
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
                                        val bothCapHit = liteHealth.status == GeminiKeyStatus.CAP_HIT &&
                                            flashHealth.status == GeminiKeyStatus.CAP_HIT
                                        val isExpanded = expandedKeyIndex == idx
                                        Surface(
                                            onClick = {
                                                expandedKeyIndex = if (isExpanded) -1 else idx
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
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
                                                        text = "Key ${idx + 1} · $keyUsedPercent% used",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Medium,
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
                                                                    keyUsedPercent >= 75 -> Color(0xFFE68A00)
                                                                    else -> MaterialTheme.colorScheme.primary
                                                                }
                                                            ),
                                                    )
                                                }
                                                AnimatedVisibility(visible = isExpanded) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        modifier = Modifier.padding(top = 2.dp),
                                                    ) {
                                                        Text(
                                                            text = GeminiTtsCredentialStore.maskKey(storedKey),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        )
                                                        IconButton(
                                                            onClick = {
                                                                viewModel.removeGeminiApiKey(storedKey)
                                                                expandedKeyIndex = -1
                                                            },
                                                            modifier = Modifier.size(18.dp),
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Outlined.DeleteOutline,
                                                                contentDescription = "Remove key",
                                                                tint = MaterialTheme.colorScheme.error,
                                                                modifier = Modifier.size(14.dp),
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
                                    }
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
                                val trimmed = apiKeyDraft.trim()
                                if (trimmed.isNotEmpty() && viewModel.addGeminiApiKey(trimmed)) {
                                    apiKeyDraft = ""
                                }
                            },
                            enabled = apiKeyDraft.trim().isNotEmpty() &&
                                savedApiKeys.size < com.wxn.reader.util.tts.GeminiTtsCredentialStore.MAX_KEYS &&
                                !savedApiKeys.contains(apiKeyDraft.trim()),
                        ) {
                            Text("Add")
                        }
                    }

                    val activeVoiceOption = TtsVoiceCatalog.findGeminiVoice(prefs.geminiVoice)
                    Surface(
                        onClick = { showAllGeminiVoices = !showAllGeminiVoices },
                        shape = RoundedCornerShape(16.dp),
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${stringResource(R.string.tts_gemini_voice_label)}: ${activeVoiceOption.displayName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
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
                            )
                        }
                    }

                    AnimatedVisibility(visible = showAllGeminiVoices) {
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
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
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
                                        label = { Text(label) },
                                    )
                                }
                            }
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
                            if (regionalGeminiVoices.isNotEmpty()) {
                                Text(
                                    text = stringResource(R.string.tts_indian_voices_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            if (!previewError.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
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
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                filteredVoices.forEach { voice ->
                                    val isSelected = prefs.geminiVoice == voice.id
                                    val previewKey = "gemini:${voice.id}"
                                    val hasSample = availablePreviewKeys.contains(
                                        TtsVoicePreviewPlayer.clipKey(TTSEngineType.GEMINI, voice.id)
                                    )
                                    val isDownloaded = downloadedVoiceTags.contains("GEMINI:${voice.id}")
                                    val labelSuffix = if (voice.languageCode != "en-US") {
                                        "${voice.languageCode} · ${voice.styleHint}"
                                    } else {
                                        voice.styleHint
                                    }
                                    val badgeText = when {
                                        isDownloaded && hasSample -> "✓ Downloaded · From your book"
                                        isDownloaded -> "✓ Downloaded"
                                        hasSample -> stringResource(R.string.tts_preview_from_your_book)
                                        else -> stringResource(R.string.tts_preview_no_sample_yet)
                                    }
                                    VoiceChipWithPreview(
                                        label = "${voice.displayName} · $labelSuffix",
                                        badge = badgeText,
                                        selected = isSelected,
                                        isPlayingPreview = playingPreviewId == previewKey,
                                        isLoadingPreview = loadingPreviewId == previewKey,
                                        hasSampleClip = hasSample,
                                        onSelect = { viewModel.updateGeminiVoice(voice.id) },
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
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(stringResource(R.string.tts_style_apply))
                        }
                    }

                    Text(
                        text = stringResource(R.string.tts_fallback_policy_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf(
                                TtsFallbackPolicy.STRICT_LOCK to R.string.tts_fallback_strict_lock,
                                TtsFallbackPolicy.AUTO_SWITCH_EDGE to R.string.tts_fallback_auto_edge,
                                TtsFallbackPolicy.OFFLINE_SYSTEM_ONLY to R.string.tts_fallback_offline_only,
                            ).forEach { (policy, labelRes) ->
                                val selected = prefs.fallbackPolicy == policy
                                Surface(
                                    onClick = { viewModel.updateFallbackPolicy(policy) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        Color.Transparent
                                    },
                                    contentColor = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = stringResource(labelRes),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            maxLines = 1,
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

                    TTSEngineType.EDGE_TTS -> {
                        AudioSettingsCard(title = stringResource(R.string.tts_engine_edge)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.tts_engine_edge),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(R.string.tts_edge_free_badge),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TtsVoiceCatalog.edgeVoices.forEach { edgeVoice ->
                            val isSelected = prefs.edgeVoice == edgeVoice.shortName
                            val previewKey = "edge:${edgeVoice.shortName}"
                            val hasSample = availablePreviewKeys.contains(
                                TtsVoicePreviewPlayer.clipKey(TTSEngineType.EDGE_TTS, edgeVoice.shortName)
                            )
                            val isDownloaded = downloadedVoiceTags.contains("EDGE_TTS:${edgeVoice.shortName}")
                            val isMultilingual = TtsVoiceCatalog.isMultilingualEdgeVoice(edgeVoice.shortName)
                            val badge = buildString {
                                if (isDownloaded) append("✓ Downloaded")
                                if (isMultilingual) {
                                    if (isNotEmpty()) append(" · ")
                                    append("Multilingual")
                                }
                                if (isNotEmpty()) append(" · ")
                                append(
                                    if (hasSample) stringResource(R.string.tts_preview_from_your_book)
                                    else stringResource(R.string.tts_preview_no_sample_yet)
                                )
                            }
                            VoiceChipWithPreview(
                                label = "${edgeVoice.displayName} (${edgeVoice.locale})",
                                badge = badge,
                                selected = isSelected,
                                isPlayingPreview = playingPreviewId == previewKey,
                                isLoadingPreview = loadingPreviewId == previewKey,
                                hasSampleClip = hasSample,
                                onSelect = { viewModel.updateEdgeVoice(edgeVoice.shortName) },
                                onTogglePreview = { viewModel.toggleEdgeVoicePreview(edgeVoice) },
                            )
                        }
                    }
                }
            }
        }

                    TTSEngineType.OFFLINE_NEURAL_AI -> {
                        AudioSettingsCard(title = stringResource(R.string.tts_engine_offline_ai)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (downloadedOfflineModels.isEmpty()) {
                        Text(
                            text = stringResource(R.string.tts_no_offline_model_downloaded),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            downloadedOfflineModels.forEach { model ->
                                val isModelSelected = prefs.selectedTTSModel == model.name
                                val spkId = if (isModelSelected) prefs.selectedSpeaker else 0
                                val voiceKey = "${model.name}_spk$spkId"
                                val hasSample = availablePreviewKeys.contains(
                                    TtsVoicePreviewPlayer.clipKey(TTSEngineType.OFFLINE_NEURAL_AI, voiceKey)
                                )
                                val isDownloaded = downloadedVoiceTags.contains("OFFLINE_NEURAL_AI:$voiceKey")
                                VoiceChipWithPreview(
                                    label = "${model.name} (${model.locale})",
                                    badge = when {
                                        isDownloaded && hasSample -> "✓ Downloaded · From your book"
                                        isDownloaded -> "✓ Downloaded"
                                        hasSample -> stringResource(R.string.tts_preview_from_your_book)
                                        else -> stringResource(R.string.tts_preview_no_sample_yet)
                                    },
                                    selected = isModelSelected,
                                    isPlayingPreview = playingPreviewId == "offline:$voiceKey",
                                    isLoadingPreview = loadingPreviewId == "offline:$voiceKey",
                                    hasSampleClip = hasSample,
                                    onSelect = { viewModel.selectOfflineNeuralModel(model.name) },
                                    onTogglePreview = { viewModel.toggleOfflineNeuralPreview(model.name, spkId) },
                                )
                            }
                        }
                        val activeModel = downloadedOfflineModels.firstOrNull { it.name == prefs.selectedTTSModel }
                        if (activeModel != null && activeModel.speakers.size > 1) {
                            Text(
                                text = stringResource(R.string.tts_offline_speakers_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                activeModel.speakers.forEach { spk ->
                                    val voiceKey = "${activeModel.name}_spk${spk.index}"
                                    val hasSample = availablePreviewKeys.contains(
                                        TtsVoicePreviewPlayer.clipKey(TTSEngineType.OFFLINE_NEURAL_AI, voiceKey)
                                    )
                                    VoiceChipWithPreview(
                                        label = spk.name.ifBlank { "Speaker ${spk.index + 1}" },
                                        badge = if (hasSample) {
                                            stringResource(R.string.tts_preview_from_your_book)
                                        } else {
                                            stringResource(R.string.tts_preview_no_sample_yet)
                                        },
                                        selected = prefs.selectedSpeaker == spk.index,
                                        isPlayingPreview = playingPreviewId == "offline:$voiceKey",
                                        isLoadingPreview = loadingPreviewId == "offline:$voiceKey",
                                        hasSampleClip = hasSample,
                                        onSelect = { viewModel.selectOfflineNeuralSpeaker(spk.index) },
                                        onTogglePreview = { viewModel.toggleOfflineNeuralPreview(activeModel.name, spk.index) },
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { navController.navigate(Screens.TTSModelsListPageScreen.route) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Outlined.RecordVoiceOver,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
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
                        AudioSettingsCard(title = stringResource(R.string.tts_engine_system)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { navController.navigate(Screens.TtsSetScreen.route) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Outlined.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.system_tts_speakers_manage),
                            style = MaterialTheme.typography.bodyLarge,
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

        // Devanagari Hinglish Audio pre-pass & Custom Pronunciation List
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
            AudioSettingsCard(title = "Pronunciation") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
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
                        ) {
                            Text(
                                text = "Better Hindi & Indian Names",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "Improves pronunciation for Hindi lines and Indian names",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = prefs.devanagariHinglishAudio,
                            onCheckedChange = { viewModel.updateDevanagariHinglishAudio(it) },
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                        ) {
                            Text(
                                text = "Studio Voice Polish",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "Gentle de-harshing, loudness leveling & edge fades (toggle live A/B)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = prefs.studioVoicePolish,
                            onCheckedChange = { viewModel.updateStudioVoicePolish(it) },
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                    Text(
                        text = stringResource(R.string.tts_custom_pronunciation_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = bookSpellingInput,
                            onValueChange = { bookSpellingInput = it },
                            placeholder = { Text(stringResource(R.string.tts_pronunciation_book_hint)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = spokenSpellingInput,
                            onValueChange = { spokenSpellingInput = it },
                            placeholder = { Text(stringResource(R.string.tts_pronunciation_spoken_hint)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Button(
                        onClick = {
                            viewModel.addPronunciationRule(bookSpellingInput, spokenSpellingInput)
                            bookSpellingInput = ""
                            spokenSpellingInput = ""
                        },
                        enabled = bookSpellingInput.isNotBlank() && spokenSpellingInput.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.tts_pronunciation_add))
                    }
                    if (pronunciationRules.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            pronunciationRules.forEach { rule ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${rule.bookSpelling}  →  ${rule.spokenSpelling}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(
                                            onClick = { viewModel.removePronunciationRule(rule) },
                                            modifier = Modifier.size(28.dp),
                                        ) {
                                            Icon(
                                                Icons.Outlined.DeleteOutline,
                                                contentDescription = null,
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
    val ttsPrefs by viewModel.ttsPreferences.collectAsStateWithLifecycle()
    val regionalGeminiVoices by viewModel.regionalGeminiVoices.collectAsStateWithLifecycle()
    val playingPreviewId by viewModel.playingPreviewVoiceId.collectAsStateWithLifecycle()
    val loadingPreviewId by viewModel.loadingPreviewVoiceId.collectAsStateWithLifecycle()
    val availablePreviewKeys by viewModel.availablePreviewKeys.collectAsStateWithLifecycle()

    AudioSubPageContainer(
        title = stringResource(R.string.audio_player_highlights_title),
        ttsPrefs = ttsPrefs,
    ) { prefs ->
        item {
            AudioSettingsCard(title = stringResource(R.string.tts_player_layout_label)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        listOf(
                            PlayerButtonStyle.CLASSIC_CENTERED to R.string.tts_player_layout_classic,
                            PlayerButtonStyle.EXPRESSIVE_ASYMMETRIC to R.string.tts_player_layout_asymmetric,
                        ).forEachIndexed { index, (style, labelRes) ->
                            SegmentedButton(
                                selected = prefs.playerButtonStyle == style,
                                onClick = { viewModel.updatePlayerButtonStyle(style) },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = 2),
                            ) {
                                Text(stringResource(labelRes))
                            }
                        }
                    }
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

        item {
            AudioSettingsCard(title = stringResource(R.string.tts_highlight_style_label)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        TtsHighlightStyle.EXPRESSIVE_TYPE to R.string.tts_highlight_expressive_type,
                        TtsHighlightStyle.FOCUS_DIMMING to R.string.tts_highlight_focus_dimming,
                        TtsHighlightStyle.SOFT_TONAL_PILL to R.string.tts_highlight_soft_pill,
                        TtsHighlightStyle.LEFT_ACCENT_BAR to R.string.tts_highlight_left_bar,
                    ).forEach { (style, labelRes) ->
                        FilterChip(
                            selected = prefs.highlightStyle == style,
                            onClick = { viewModel.updateHighlightStyle(style) },
                            label = { Text(stringResource(labelRes)) },
                            leadingIcon = if (prefs.highlightStyle == style) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                        )
                    }
                }
            }
        }

        if (prefs.ttsEngineType != TTSEngineType.GEMINI) {
            item {
                val hindiOptions = remember(regionalGeminiVoices) {
                    TtsVoiceCatalog.hindiDialogueVoices(regionalGeminiVoices)
                }
                AudioSettingsCard(title = stringResource(R.string.tts_dual_voice_hindi_title)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.tts_dual_voice_hindi_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.tts_dual_voice_hindi_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = prefs.dualVoiceHindiDialogue,
                            onCheckedChange = { viewModel.updateDualVoiceHindiDialogue(it) },
                        )
                    }

                    AnimatedVisibility(visible = prefs.dualVoiceHindiDialogue) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.tts_hindi_dialogue_voice_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                hindiOptions.forEach { option ->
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
                                        )
                                    )
                                    VoiceChipWithPreview(
                                        label = "${option.label} · ${option.subtitle}",
                                        badge = if (hasSample) {
                                            stringResource(R.string.tts_preview_from_your_book)
                                        } else {
                                            stringResource(R.string.tts_preview_no_sample_yet)
                                        },
                                        selected = isSelected,
                                        isPlayingPreview = playingPreviewId == previewKey,
                                        isLoadingPreview = loadingPreviewId == previewKey,
                                        hasSampleClip = hasSample,
                                        onSelect = { viewModel.updateHindiDialogueVoice(option.id) },
                                        onTogglePreview = {
                                            if (option.isEdgeVoice) {
                                                viewModel.toggleEdgeVoicePreview(
                                                    TtsVoiceCatalog.findEdgeVoice(option.id)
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

        item {
            val poolLimitOptions = remember {
                listOf(
                    250 to "250 MB",
                    500 to "500 MB",
                    1024 to "1 GB",
                    2048 to "2 GB",
                    0 to "Unlimited",
                )
            }
            AudioSettingsCard(title = stringResource(R.string.audio_pool_limit_label)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.audio_pool_limit_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        poolLimitOptions.forEach { (limitMb, label) ->
                            FilterChip(
                                selected = prefs.audioPoolMaxMb == limitMb,
                                onClick = { viewModel.updateAudioPoolMaxMb(limitMb) },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }
        }

        item {
            var syncOffsetPreview by remember(prefs.highlightSyncOffsetSec) {
                mutableFloatStateOf(prefs.highlightSyncOffsetSec)
            }
            val displayOffset = kotlin.math.round(syncOffsetPreview * 10f) / 10f
            val offsetLabel = when {
                displayOffset > 0.05f -> "+${String.format(java.util.Locale.US, "%.1fs", displayOffset)}"
                displayOffset < -0.05f -> String.format(java.util.Locale.US, "%.1fs", displayOffset)
                else -> "0.0s"
            }
            AudioSettingsCard(title = stringResource(R.string.tts_auto_scroll_title)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.tts_auto_scroll_title),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = stringResource(R.string.tts_auto_scroll_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = prefs.autoScrollWithNarration,
                            onCheckedChange = { viewModel.updateAutoScrollWithNarration(it) },
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.tts_sync_offset_title),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = offsetLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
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
                        )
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
        item {
            AudioSettingsCard(title = stringResource(R.string.minibar_thumbnail_shape_label)) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            MiniBarThumbnailShape.CLOVER_4_LEAF to R.string.minibar_shape_clover,
                            MiniBarThumbnailShape.COOKIE to R.string.minibar_shape_cookie,
                            MiniBarThumbnailShape.SOFT_BURST to R.string.minibar_shape_soft_burst,
                            MiniBarThumbnailShape.SUNNY to R.string.minibar_shape_sunny,
                            MiniBarThumbnailShape.CIRCLE to R.string.minibar_shape_circle,
                        ).forEach { (shapeOpt, labelRes) ->
                            val isSelected = prefs.miniBarThumbnailShape == shapeOpt
                            FilterChip(
                                selected = isSelected,
                                onClick = { viewModel.updateMiniBarThumbnailShape(shapeOpt) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(miniBarShapeFor(shapeOpt))
                                            .background(
                                                if (isSelected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                            ),
                                    )
                                },
                                label = { Text(stringResource(labelRes)) },
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = stringResource(R.string.minibar_spin_label),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = stringResource(R.string.minibar_spin_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = prefs.miniBarSpinEnabled,
                            onCheckedChange = { viewModel.updateMiniBarSpinEnabled(it) },
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Mini-Bar Controls",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                "PLAY_ONLY" to "Play only",
                                "PLAY_NEXT" to "Play + Next",
                                "PLAY_PREV" to "Prev + Play",
                                "THREE_BUTTONS" to "3 Buttons",
                            ).forEach { (styleCode, label) ->
                                val isSelected = prefs.miniBarControlStyle == styleCode
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { viewModel.updateMiniBarControlStyle(styleCode) },
                                    leadingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    label = {
                                        Text(
                                            text = label,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            AudioSettingsCard(title = stringResource(R.string.now_playing_default_sheet_label)) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        NowPlayingSheetDefaultMode.COVER to R.string.now_playing_default_cover,
                        NowPlayingSheetDefaultMode.FADED_TEXT to R.string.now_playing_default_text,
                        NowPlayingSheetDefaultMode.REMEMBER_LAST to R.string.now_playing_default_remember,
                    ).forEachIndexed { index, (defaultMode, labelRes) ->
                        SegmentedButton(
                            selected = prefs.nowPlayingSheetDefaultMode == defaultMode,
                            onClick = { viewModel.updateNowPlayingSheetDefaultMode(defaultMode) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = 3),
                        ) {
                            Text(
                                text = stringResource(labelRes),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        item {
            AudioSettingsCard(title = stringResource(R.string.editorial_covers_toggle_label)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(R.string.editorial_covers_toggle_label),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = stringResource(R.string.editorial_covers_toggle_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = prefs.autoGenerateEditorialCovers,
                        onCheckedChange = { viewModel.updateAutoGenerateEditorialCovers(it) },
                    )
                }
            }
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

    AudioSubPageContainer(
        title = stringResource(R.string.audio_offline_manager_title),
        ttsPrefs = ttsPrefs,
    ) { _ ->
        item {
            AudioSettingsCard(title = stringResource(R.string.audio_offline_autocache_label)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = formatBytesLabel(unpinnedCacheBytes),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(R.string.audio_pool_limit_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (unpinnedCacheBytes > 0L) {
                        TextButton(
                            onClick = { showClearCacheDialog = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        ) {
                            Text(stringResource(R.string.audio_offline_clear_cache))
                        }
                    }
                }
            }
        }

        item {
            AudioSettingsCard(title = stringResource(R.string.audio_offline_downloaded_label)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val totalChapters = remember(downloadedBooks) {
                            downloadedBooks.sumOf { it.summary.chapters.size }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Outlined.CloudDownload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = if (totalChapters > 0) {
                                    "${pluralStringResource(R.plurals.audio_offline_chapters, totalChapters, totalChapters)} · ${formatBytesLabel(totalOfflineBytes)}"
                                } else {
                                    stringResource(R.string.audio_offline_empty)
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        if (downloadedBooks.isNotEmpty()) {
                            TextButton(
                                onClick = { showClearAllOfflineDialog = true },
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            ) {
                                Text(stringResource(R.string.audio_offline_clear_all))
                            }
                        }
                    }

                    if (downloadedBooks.isEmpty()) {
                        Text(
                            text = stringResource(R.string.audio_offline_empty_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        downloadedBooks.forEachIndexed { idx, item ->
                            OfflineAudioBookSection(
                                item = item,
                                rebuildingChapters = rebuildingChapters,
                                onOpenBook = { book ->
                                    navController.navigate(
                                        buildReaderRoute(
                                            bookId = book.id,
                                            fileType = book.fileType,
                                            filePath = book.filePath,
                                            coverImage = book.coverImage,
                                            title = book.title,
                                            author = book.author,
                                        )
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
                            if (idx < downloadedBooks.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                            }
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
                    )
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
    rebuildingChapters: Map<Pair<Long, Int>, Float?>,
    onOpenBook: (com.wxn.base.bean.Book) -> Unit,
    onDeleteChapter: (Int, String, String) -> Unit,
    onExportChapter: (Int, String, String, String) -> Unit,
    onRebuildChapter: (Int, String, String) -> Unit,
    onDeleteBook: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val book = item.book
    val title = book?.title ?: "Book #${item.bookId}"

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { expanded = !expanded }
                .padding(vertical = 6.dp),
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
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${pluralStringResource(R.plurals.audio_offline_chapters, item.summary.chapters.size, item.summary.chapters.size)} · ${formatBytesLabel(item.summary.totalBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (book != null) {
                TextButton(
                    onClick = { onOpenBook(book) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.audio_offline_open_book))
                }
            }
            IconButton(onClick = onDeleteBook) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.delete),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.padding(start = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item.summary.chapters.forEach { ch ->
                    val modeLabel = when (ch.mode) {
                        OfflineTtsMode.HIGH_QUALITY_GEMINI -> stringResource(R.string.tts_engine_gemini)
                        OfflineTtsMode.OFFLINE_NEURAL_AI -> stringResource(R.string.tts_download_offline_neural)
                        OfflineTtsMode.FAST_EDGE -> stringResource(R.string.tts_engine_edge)
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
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
                            IconButton(
                                onClick = {
                                    val chTitle = ch.chapterTitle.ifBlank {
                                        "Chapter ${ch.chapterIndex + 1}"
                                    }
                                    onExportChapter(ch.chapterIndex, chTitle, ch.engine, ch.voice)
                                },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Download,
                                    contentDescription = stringResource(R.string.tts_export_audiobook),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            val isRebuilding = rebuildingChapters.containsKey(item.bookId to ch.chapterIndex)
                            val rebuildProgress = rebuildingChapters[item.bookId to ch.chapterIndex]
                            IconButton(
                                onClick = { onRebuildChapter(ch.chapterIndex, ch.engine, ch.voice) },
                                enabled = !isRebuilding,
                                modifier = Modifier.size(32.dp),
                            ) {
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
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onDeleteChapter(ch.chapterIndex, ch.engine, ch.voice) },
                                modifier = Modifier.size(32.dp),
                            ) {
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

@Composable
private fun VoiceChipWithPreview(
    label: String,
    badge: String? = null,
    selected: Boolean,
    isPlayingPreview: Boolean,
    isLoadingPreview: Boolean,
    hasSampleClip: Boolean = false,
    onSelect: () -> Unit,
    onTogglePreview: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onSelect)
                    .padding(horizontal = 2.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp),
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
            }
            if (hasSampleClip) {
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
                    modifier = Modifier.size(28.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        when {
                            isLoadingPreview -> CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(14.dp),
                            )
                            isPlayingPreview -> Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = stringResource(R.string.tts_voice_stop_preview_cd),
                                modifier = Modifier.size(15.dp),
                            )
                            else -> Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.tts_voice_preview_cd),
                                modifier = Modifier.size(16.dp),
                            )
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
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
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
        String.format(java.util.Locale.US, "%.1f MB", mb)
    } else {
        String.format(java.util.Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
    }
}
