package com.wxn.reader.presentation.bookReader.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wxn.base.bean.PlayerButtonStyle
import com.wxn.base.bean.TTSEngineType
import com.wxn.base.bean.TtsHighlightStyle
import com.wxn.base.bean.TtsPlaybackStatus
import com.wxn.bookread.data.model.preference.TtsPreferences
import com.wxn.reader.ui.theme.DarkGreenScheme
import com.wxn.reader.ui.theme.LightGreenScheme
import com.wxn.reader.ui.theme.Typography
import com.wxn.reader.util.tts.offline.OfflineChapterDownloadState

@Composable
private fun PreviewTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkGreenScheme else LightGreenScheme,
        typography = Typography,
        content = content,
    )
}

@Composable
private fun SampleReaderPageBackdrop(darkTheme: Boolean) {
    val pageBg = if (darkTheme) Color(0xFF141715) else Color(0xFFFAF9F5)
    val ink = if (darkTheme) Color(0xFFE6EAE6) else Color(0xFF1E1E1A)
    val mutedInk = ink.copy(alpha = 0.42f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBg)
            .padding(horizontal = 24.dp, vertical = 48.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                text = "Chapter IV · The Glass Courtyard",
                style = MaterialTheme.typography.titleMedium,
                color = ink.copy(alpha = 0.65f),
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Before the rain reached the terrace, Meera closed the ledger and stepped beside the arched window. Below the courtyard, damp stone held the last pale silver of dusk.",
                fontSize = 18.sp,
                lineHeight = 29.sp,
                color = mutedInk,
            )
            Text(
                text = "\"We leave before dawn,\" Vikram said quietly, his voice barely disturbing the stillness between the columns. \"The ferry will not wait if the river rises again.\"",
                fontSize = 18.sp,
                lineHeight = 29.sp,
                color = ink,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = "She folded the letter once, slipped it between two thick pages of the atlas, and extinguished the brass lamp.",
                fontSize = 18.sp,
                lineHeight = 29.sp,
                color = mutedInk,
            )
        }
    }
}

@Composable
private fun PlayerPreviewHost(
    darkTheme: Boolean,
    style: PlayerButtonStyle,
    ttsPlayStatus: TtsPlaybackStatus = TtsPlaybackStatus.PLAYING,
    progress: Float = 0.38f,
    canSkipPrev: Boolean = true,
    canSkipNext: Boolean = true,
    engineBadgeLabel: String = "Edge · Ava",
    activeEngine: TTSEngineType = TTSEngineType.EDGE_TTS,
) {
    val pageBg = if (darkTheme) Color(0xFF141715) else Color(0xFFFAF9F5)
    val onPageInk = if (darkTheme) Color(0xFFECECEE) else Color(0xFF1C1B1F)
    val onPageMutedInk = onPageInk.copy(alpha = 0.68f)

    PreviewTheme(darkTheme = darkTheme) {
        Box(modifier = Modifier.fillMaxSize()) {
            SampleReaderPageBackdrop(darkTheme = darkTheme)

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.5f to pageBg.copy(alpha = 0.60f),
                                1.0f to pageBg,
                            ),
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(pageBg)
                        .padding(bottom = 28.dp),
                ) {
                    ExpressiveListenCardContent(
                        ttsPlayStatus = ttsPlayStatus,
                        isBuffering = false,
                        buttonStyle = style,
                        chapterProgress = progress,
                        bufferedRanges = listOf(progress..0.62f),
                        elapsedChapterMs = (progress * 420_000L).toLong(),
                        totalChapterMs = 420_000L,
                        hasChapterSentences = true,
                        canSkipPrev = canSkipPrev,
                        canSkipNext = canSkipNext,
                        speed = 1.0f,
                        engineBadgeLabel = engineBadgeLabel,
                        activeEngine = activeEngine,
                        geminiApiKey = "",
                        ttsPrefs = TtsPreferences(
                            localeCode = "en",
                            speed = 1.0f,
                            pitch = 1.0f,
                            ttsEngineType = activeEngine,
                            playerButtonStyle = style,
                        ),
                        isCloudEngine = true,
                        showDualVoiceToggle = activeEngine == TTSEngineType.GEMINI,
                        dualVoiceEnabled = false,
                        onPageInk = onPageInk,
                        onPageMutedInk = onPageMutedInk,
                        errorBanner = null,
                        allowLabOverrides = false,
                        onScrubFinished = {},
                        onPlay = {},
                        onPause = {},
                        onEnd = {},
                        onSkipPrev = {},
                        onSkipNext = {},
                        onSpeedChange = {},
                        onToggleDualVoice = {},
                        onOpenSettings = {},
                        onDismissError = {},
                    )
                }
            }
        }
    }
}

@Composable
private fun EnginePopoverPreviewHost(
    activeEngine: TTSEngineType,
    engineBadgeLabel: String,
    geminiApiKey: String,
    downloadedVoiceTags: Set<String> = emptySet(),
) {
    val pageBg = Color(0xFFFAF9F5)
    val onPageInk = Color(0xFF1C1B1F)
    val onPageMutedInk = onPageInk.copy(alpha = 0.68f)

    PreviewTheme(darkTheme = false) {
        Box(modifier = Modifier.fillMaxSize()) {
            SampleReaderPageBackdrop(darkTheme = false)

            // Muted bottom player stub so tight popover anchor above the Engine pill is verifiable
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .graphicsLayer { alpha = 0.72f },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                1.0f to pageBg,
                            ),
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(pageBg)
                        .padding(bottom = 28.dp),
                ) {
                    ExpressiveListenCardContent(
                        ttsPlayStatus = TtsPlaybackStatus.PLAYING,
                        isBuffering = false,
                        buttonStyle = PlayerButtonStyle.EXPRESSIVE_ASYMMETRIC,
                        chapterProgress = 0.38f,
                        bufferedRanges = listOf(0.38f..0.62f),
                        elapsedChapterMs = 159_000L,
                        totalChapterMs = 420_000L,
                        hasChapterSentences = true,
                        canSkipPrev = false,
                        canSkipNext = true,
                        speed = 1.0f,
                        engineBadgeLabel = engineBadgeLabel,
                        activeEngine = activeEngine,
                        geminiApiKey = geminiApiKey,
                        ttsPrefs = TtsPreferences(
                            localeCode = "en",
                            speed = 1.0f,
                            pitch = 1.0f,
                            ttsEngineType = activeEngine,
                            edgeVoice = "en-US-AvaMultilingualNeural",
                            playerButtonStyle = PlayerButtonStyle.EXPRESSIVE_ASYMMETRIC,
                        ),
                        downloadedVoiceTags = downloadedVoiceTags,
                        isCloudEngine = true,
                        showDualVoiceToggle = activeEngine == TTSEngineType.GEMINI,
                        dualVoiceEnabled = false,
                        onPageInk = onPageInk,
                        onPageMutedInk = onPageMutedInk,
                        errorBanner = null,
                        allowLabOverrides = false,
                        onScrubFinished = {},
                        onPlay = {},
                        onPause = {},
                        onEnd = {},
                        onSkipPrev = {},
                        onSkipNext = {},
                        onSpeedChange = {},
                        onToggleDualVoice = {},
                        onOpenSettings = {},
                        onDismissError = {},
                    )
                }
            }

            // Light scrim + popover anchored tightly right above the Engine pill row
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.18f)),
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 128.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                EngineQuickSwitcherPanel(
                    activeEngine = activeEngine,
                    liveGeminiModel = "gemini-3.8-flash-lite-tts",
                    geminiApiKey = geminiApiKey,
                    ttsPrefs = TtsPreferences(
                        localeCode = "en",
                        speed = 1.0f,
                        pitch = 1.0f,
                        ttsEngineType = activeEngine,
                        edgeVoice = "en-US-AvaMultilingualNeural",
                    ),
                    downloadedVoiceTags = downloadedVoiceTags,
                    showDualVoiceToggle = activeEngine == TTSEngineType.GEMINI,
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun PlayerAsymmetricLightUiPreview() {
    PlayerPreviewHost(
        darkTheme = false,
        style = PlayerButtonStyle.EXPRESSIVE_ASYMMETRIC,
        ttsPlayStatus = TtsPlaybackStatus.PLAYING,
        progress = 0.38f,
        canSkipPrev = false,
        canSkipNext = true,
    )
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun PlayerAsymmetricDarkUiPreview() {
    PlayerPreviewHost(
        darkTheme = true,
        style = PlayerButtonStyle.EXPRESSIVE_ASYMMETRIC,
        ttsPlayStatus = TtsPlaybackStatus.PAUSED,
        progress = 0.44f,
        canSkipPrev = true,
        canSkipNext = true,
    )
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun PlayerClassicLightUiPreview() {
    PlayerPreviewHost(
        darkTheme = false,
        style = PlayerButtonStyle.CLASSIC_CENTERED,
        ttsPlayStatus = TtsPlaybackStatus.PLAYING,
        progress = 0.34f,
        canSkipPrev = false,
        canSkipNext = true,
    )
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun PlayerClassicDarkUiPreview() {
    PlayerPreviewHost(
        darkTheme = true,
        style = PlayerButtonStyle.CLASSIC_CENTERED,
        ttsPlayStatus = TtsPlaybackStatus.PAUSED,
        progress = 0.0f,
        canSkipPrev = false,
        canSkipNext = true,
    )
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun EnginePopoverGeminiFtueUiPreview() {
    EnginePopoverPreviewHost(
        activeEngine = TTSEngineType.GEMINI,
        engineBadgeLabel = "Lite · Kore",
        geminiApiKey = "",
    )
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun EnginePopoverEdgeSmartUiPreview() {
    EnginePopoverPreviewHost(
        activeEngine = TTSEngineType.EDGE_TTS,
        engineBadgeLabel = "Edge · Ava",
        geminiApiKey = "configured",
        downloadedVoiceTags = setOf("EDGE_TTS:en-US-AvaMultilingualNeural"),
    )
}

@Composable
private fun AudioControlsSheetPreviewHost(
    darkTheme: Boolean = false,
    offlineState: OfflineChapterDownloadState,
    isDownloadsPaused: Boolean,
    playTimes: Float,
    highlightStyle: TtsHighlightStyle,
    playerButtonStyle: PlayerButtonStyle,
) {
    PreviewTheme(darkTheme = darkTheme) {
        val tintedSurfaces = rememberTintedSurfaceTokens()
        Box(modifier = Modifier.fillMaxSize()) {
            SampleReaderPageBackdrop(darkTheme = darkTheme)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f)),
            )
            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = tintedSurfaces.sheetOuter,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 0.dp,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 28.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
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
                    TtsSettingsCardContent(
                        ttsPrefs = TtsPreferences(
                            localeCode = "en",
                            speed = 1.0f,
                            pitch = 1.0f,
                            ttsEngineType = TTSEngineType.EDGE_TTS,
                            highlightStyle = highlightStyle,
                            playerButtonStyle = playerButtonStyle,
                            highlightSyncOffsetSec = 0.2f,
                            autoScrollWithNarration = true,
                        ),
                        speed = 1.0f,
                        playTimes = playTimes,
                        activeChapterOfflineState = offlineState,
                        isDownloadsPaused = isDownloadsPaused,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun AudioControlsSheetLightUiPreview() {
    AudioControlsSheetPreviewHost(
        darkTheme = false,
        offlineState = OfflineChapterDownloadState.NotDownloaded,
        isDownloadsPaused = false,
        playTimes = 0f,
        highlightStyle = TtsHighlightStyle.EXPRESSIVE_TYPE,
        playerButtonStyle = PlayerButtonStyle.EXPRESSIVE_ASYMMETRIC,
    )
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun AudioControlsSheetDarkUiPreview() {
    AudioControlsSheetPreviewHost(
        darkTheme = true,
        offlineState = OfflineChapterDownloadState.NotDownloaded,
        isDownloadsPaused = false,
        playTimes = 0f,
        highlightStyle = TtsHighlightStyle.EXPRESSIVE_TYPE,
        playerButtonStyle = PlayerButtonStyle.EXPRESSIVE_ASYMMETRIC,
    )
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun AudioControlsSheetPausedDownloadUiPreview() {
    AudioControlsSheetPreviewHost(
        darkTheme = false,
        offlineState = OfflineChapterDownloadState.Downloading(
            completedChunks = 5,
            totalChunks = 12,
            progress = 0.42f,
            etaSeconds = 35L,
        ),
        isDownloadsPaused = true,
        playTimes = 0.5f, // 0.5h = 30m
        highlightStyle = TtsHighlightStyle.SOFT_TONAL_PILL,
        playerButtonStyle = PlayerButtonStyle.CLASSIC_CENTERED,
    )
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun AudioControlsSheetDownloadingWavyUiPreview() {
    AudioControlsSheetPreviewHost(
        darkTheme = false,
        offlineState = OfflineChapterDownloadState.Downloading(
            completedChunks = 5,
            totalChunks = 12,
            progress = 0.42f,
            etaSeconds = 35L,
        ),
        isDownloadsPaused = false,
        playTimes = 0.5f,
        highlightStyle = TtsHighlightStyle.LEFT_ACCENT_BAR,
        playerButtonStyle = PlayerButtonStyle.CLASSIC_CENTERED,
    )
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun AudioControlsSheetDarkDownloadingWavyUiPreview() {
    AudioControlsSheetPreviewHost(
        darkTheme = true,
        offlineState = OfflineChapterDownloadState.Downloading(
            completedChunks = 5,
            totalChunks = 12,
            progress = 0.42f,
            etaSeconds = 35L,
        ),
        isDownloadsPaused = false,
        playTimes = 0.5f,
        highlightStyle = TtsHighlightStyle.LEFT_ACCENT_BAR,
        playerButtonStyle = PlayerButtonStyle.CLASSIC_CENTERED,
    )
}
