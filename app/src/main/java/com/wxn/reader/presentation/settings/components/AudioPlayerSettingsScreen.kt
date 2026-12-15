package com.wxn.reader.presentation.settings.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.wxn.reader.R
import com.wxn.reader.navigation.LocalNavController
import com.wxn.reader.navigation.Screens
import com.wxn.reader.navigation.buildReaderRoute
import com.wxn.reader.presentation.home.components.miniBarShapeFor
import com.wxn.reader.presentation.settings.viewmodels.AudioPlayerSettingsViewModel
import com.wxn.reader.presentation.settings.viewmodels.DownloadedAudioBookItem
import com.wxn.reader.presentation.sharedComponents.BookCover
import com.wxn.reader.presentation.sharedComponents.ExpressiveSubPageScaffold
import com.wxn.reader.util.tts.TtsVoiceCatalog
import com.wxn.reader.util.tts.offline.OfflineTtsMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioPlayerSettingsScreen(
    viewModel: AudioPlayerSettingsViewModel = hiltViewModel(),
) {
    val navController = LocalNavController.current
    val ttsPrefs by viewModel.ttsPreferences.collectAsStateWithLifecycle()
    val savedApiKey by viewModel.geminiApiKey.collectAsStateWithLifecycle()
    val downloadedBooks by viewModel.downloadedAudioBooks.collectAsStateWithLifecycle()

    val listState = rememberLazyListState()
    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8
        }
    }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var apiKeyDraft by remember { mutableStateOf(savedApiKey) }
    var showApiKey by remember { mutableStateOf(false) }
    LaunchedEffect(savedApiKey) {
        if (savedApiKey != apiKeyDraft && apiKeyDraft.isBlank()) {
            apiKeyDraft = savedApiKey
        }
    }

    var stylePromptDraft by remember { mutableStateOf(ttsPrefs?.geminiStylePrompt.orEmpty()) }
    LaunchedEffect(ttsPrefs?.geminiStylePrompt) {
        ttsPrefs?.geminiStylePrompt?.let { persisted ->
            if (stylePromptDraft != persisted && stylePromptDraft.isBlank()) {
                stylePromptDraft = persisted
            }
        }
    }

    var voiceSearchQuery by remember { mutableStateOf("") }
    var showAllGeminiVoices by remember { mutableStateOf(false) }
    var bookToDeleteOffline by remember { mutableStateOf<DownloadedAudioBookItem?>(null) }
    var showClearAllOfflineDialog by remember { mutableStateOf(false) }

    ExpressiveSubPageScaffold(
        title = stringResource(R.string.audio_player_title),
        onBack = { navController.navigateUp() },
        isScrolled = isScrolled,
    ) { topContentPadding ->
        val prefs = ttsPrefs ?: return@ExpressiveSubPageScaffold
        val totalOfflineBytes = remember(downloadedBooks) {
            downloadedBooks.sumOf { it.summary.totalBytes }
        }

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
            // 1. Engines & Voices
            item {
                AudioSettingsCard(title = stringResource(R.string.audio_engines_voices_title)) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(
                            text = stringResource(R.string.tts_set_engine),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TTSEngineType.selectableEngines.forEach { engine ->
                                val label = when (engine) {
                                    TTSEngineType.GEMINI -> stringResource(R.string.tts_engine_gemini)
                                    TTSEngineType.EDGE_TTS -> stringResource(R.string.tts_engine_edge)
                                    TTSEngineType.SYSTEM -> stringResource(R.string.tts_engine_system_short)
                                    TTSEngineType.OFFLINE_NEURAL_AI -> stringResource(R.string.tts_engine_offline_ai)
                                }
                                FilterChip(
                                    selected = prefs.ttsEngineType == engine,
                                    onClick = { viewModel.updateEngineType(engine) },
                                    label = { Text(label) },
                                    leadingIcon = if (prefs.ttsEngineType == engine) {
                                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                        // Gemini 3.8 Section (always accessible so users can pre-configure all 30 voices)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                ) {
                                    Text(
                                        text = stringResource(R.string.gemini_voices_count, TtsVoiceCatalog.geminiVoices.size),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = apiKeyDraft,
                                onValueChange = {
                                    apiKeyDraft = it
                                    viewModel.saveGeminiApiKey(it)
                                },
                                label = { Text(stringResource(R.string.tts_gemini_api_key_label)) },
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
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Text(
                                text = stringResource(R.string.tts_gemini_model_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                TtsVoiceCatalog.geminiModels.forEach { modelOption ->
                                    FilterChip(
                                        selected = prefs.geminiModel == modelOption.id,
                                        onClick = { viewModel.updateGeminiModel(modelOption.id) },
                                        label = { Text(modelOption.label) },
                                    )
                                }
                            }

                            // Active Gemini voice summary + expandable all 30 voices selector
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
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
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
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    val filteredVoices = remember(voiceSearchQuery) {
                                        val q = voiceSearchQuery.trim()
                                        if (q.isEmpty()) {
                                            TtsVoiceCatalog.geminiVoices
                                        } else {
                                            TtsVoiceCatalog.geminiVoices.filter {
                                                it.displayName.contains(q, ignoreCase = true) ||
                                                    it.styleHint.contains(q, ignoreCase = true)
                                            }
                                        }
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        filteredVoices.forEach { voice ->
                                            val isSelected = prefs.geminiVoice == voice.id
                                            FilterChip(
                                                selected = isSelected,
                                                onClick = { viewModel.updateGeminiVoice(voice.id) },
                                                label = {
                                                    Text("${voice.displayName} · ${voice.styleHint}")
                                                },
                                                leadingIcon = if (isSelected) {
                                                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                                } else null,
                                            )
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = stylePromptDraft,
                                onValueChange = {
                                    stylePromptDraft = it
                                    viewModel.updateGeminiStylePrompt(it)
                                },
                                label = { Text(stringResource(R.string.tts_gemini_style_prompt_label)) },
                                placeholder = { Text(stringResource(R.string.tts_gemini_style_prompt_placeholder)) },
                                supportingText = { Text(stringResource(R.string.tts_gemini_style_prompt_helper)) },
                                maxLines = 3,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Text(
                                text = stringResource(R.string.tts_fallback_policy_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                listOf(
                                    TtsFallbackPolicy.STRICT_LOCK to R.string.tts_fallback_strict_lock,
                                    TtsFallbackPolicy.AUTO_SWITCH_EDGE to R.string.tts_fallback_auto_edge,
                                    TtsFallbackPolicy.OFFLINE_SYSTEM_ONLY to R.string.tts_fallback_offline_only,
                                ).forEachIndexed { index, (policy, labelRes) ->
                                    SegmentedButton(
                                        selected = prefs.fallbackPolicy == policy,
                                        onClick = { viewModel.updateFallbackPolicy(policy) },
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

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                        // Edge TTS Voices
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { viewModel.updateEdgeVoice(edgeVoice.shortName) },
                                        label = {
                                            Text("${edgeVoice.displayName} (${edgeVoice.locale})")
                                        },
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                        // System & Offline Neural AI actions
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
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.tts_model_management),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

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

            // 2. Player Button Layout & Spoken Highlight Style
            item {
                AudioSettingsCard(title = stringResource(R.string.audio_player_highlights_title)) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(
                            text = stringResource(R.string.tts_player_layout_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                        Text(
                            text = stringResource(R.string.tts_highlight_style_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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
            }

            // 3. Mini-Bar Shape, Spin Toggle, Expanded Sheet Default & Editorial Covers
            item {
                AudioSettingsCard(title = stringResource(R.string.audio_minibar_covers_title)) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(
                            text = stringResource(R.string.minibar_thumbnail_shape_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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

                        Text(
                            text = stringResource(R.string.now_playing_default_sheet_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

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

            // 4. Offline Downloaded Audio Manager
            item {
                AudioSettingsCard(title = stringResource(R.string.audio_offline_manager_title)) {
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
                                        stringResource(R.string.audio_offline_summary, totalChapters, formatBytesLabel(totalOfflineBytes))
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
                                    onDeleteChapter = { chIdx ->
                                        viewModel.deleteOfflineChapter(item.bookId, chIdx)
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

    if (showClearAllOfflineDialog) {
        val totalSize = downloadedBooks.sumOf { it.summary.totalBytes }
        AlertDialog(
            onDismissRequest = { showClearAllOfflineDialog = false },
            title = { Text(stringResource(R.string.audio_offline_clear_all)) },
            text = { Text(stringResource(R.string.audio_offline_clear_all_desc, formatBytesLabel(totalSize))) },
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
    onOpenBook: (com.wxn.base.bean.Book) -> Unit,
    onDeleteChapter: (Int) -> Unit,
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
                    text = stringResource(
                        R.string.audio_offline_summary,
                        item.summary.chapters.size,
                        formatBytesLabel(item.summary.totalBytes),
                    ),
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
                    val modeLabel = if (ch.mode == OfflineTtsMode.HIGH_QUALITY_GEMINI) {
                        stringResource(R.string.tts_engine_gemini)
                    } else {
                        stringResource(R.string.tts_engine_edge)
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
                                onClick = { onDeleteChapter(ch.chapterIndex) },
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
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
            ),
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
