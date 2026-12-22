package com.wxn.reader.presentation.bookReader.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wxn.reader.R
import com.wxn.reader.util.tts.offline.OfflineTtsMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfflineChapterQualityDialog(
    chapterTitle: String,
    hasGeminiKey: Boolean,
    enginePercentages: Map<OfflineTtsMode, Int> = emptyMap(),
    initialAudioLang: String = "orig",
    savedLangEngineBadges: List<String> = emptyList(),
    onSelectModeWithLang: ((OfflineTtsMode, String) -> Unit)? = null,
    onSelectMode: (OfflineTtsMode) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedAudioLang by remember(initialAudioLang) { mutableStateOf(initialAudioLang) }
    val audioLangOptions = remember {
        listOf(
            "orig" to "Original",
            "hi" to "Hindi",
            "gu" to "Gujarati",
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.tts_download_choose_quality),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (chapterTitle.isNotBlank()) {
                    Text(
                        text = chapterTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (savedLangEngineBadges.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        savedLangEngineBadges.forEach { badge ->
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            ) {
                                Text(
                                    text = badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }

                // Compact Audio Language selector: Original | Hindi | Gujarati
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = "Audio Language",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            audioLangOptions.forEach { (code, label) ->
                                val selected = selectedAudioLang == code
                                val corner by animateDpAsState(
                                    targetValue = if (selected) 50.dp else 12.dp,
                                    animationSpec = spring(
                                        dampingRatio = 0.78f,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                    label = "audioLangCorner",
                                )
                                Surface(
                                    onClick = { selectedAudioLang = code },
                                    shape = RoundedCornerShape(corner),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        Color.Transparent
                                    },
                                    contentColor = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(13.dp),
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
                    if (selectedAudioLang != "orig") {
                        Text(
                            text = "Auto-translates chapter before downloading",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                // Engine selector: Gemini | Edge | Offline
                Surface(
                    onClick = {
                        if (onSelectModeWithLang != null) {
                            onSelectModeWithLang(OfflineTtsMode.HIGH_QUALITY_GEMINI, selectedAudioLang)
                        } else {
                            onSelectMode(OfflineTtsMode.HIGH_QUALITY_GEMINI)
                        }
                        onDismiss()
                    },
                    enabled = hasGeminiKey,
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(
                        alpha = if (hasGeminiKey) 0.85f else 0.4f,
                    ),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(
                        alpha = if (hasGeminiKey) 1f else 0.5f,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.tts_download_hq_gemini),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.tts_download_hq_gemini_desc),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        val geminiPct = enginePercentages[OfflineTtsMode.HIGH_QUALITY_GEMINI] ?: 0
                        if (geminiPct > 0) {
                            OfflineEnginePctBadge(pct = geminiPct)
                        }
                    }
                }

                Surface(
                    onClick = {
                        if (onSelectModeWithLang != null) {
                            onSelectModeWithLang(OfflineTtsMode.FAST_EDGE, selectedAudioLang)
                        } else {
                            onSelectMode(OfflineTtsMode.FAST_EDGE)
                        }
                        onDismiss()
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.tts_download_fast_edge),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.tts_download_fast_edge_desc),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        val edgePct = enginePercentages[OfflineTtsMode.FAST_EDGE] ?: 0
                        if (edgePct > 0) {
                            OfflineEnginePctBadge(pct = edgePct)
                        }
                    }
                }

                Surface(
                    onClick = {
                        if (onSelectModeWithLang != null) {
                            onSelectModeWithLang(OfflineTtsMode.OFFLINE_NEURAL_AI, selectedAudioLang)
                        } else {
                            onSelectMode(OfflineTtsMode.OFFLINE_NEURAL_AI)
                        }
                        onDismiss()
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Memory,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.tts_download_offline_neural),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.tts_download_offline_neural_desc),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        val neuralPct = enginePercentages[OfflineTtsMode.OFFLINE_NEURAL_AI] ?: 0
                        if (neuralPct > 0) {
                            OfflineEnginePctBadge(pct = neuralPct)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun OfflineEnginePctBadge(pct: Int) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Text(
            text = "${pct.coerceIn(1, 100)}%",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

fun formatOfflineBytesCompact(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val kb = bytes / 1024.0
    return if (kb < 1024.0) {
        "${kb.toInt().coerceAtLeast(1)} KB"
    } else {
        String.format("%.1f MB", kb / 1024.0)
    }
}
