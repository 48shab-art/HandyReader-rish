package com.wxn.reader.presentation.home.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.wxn.base.bean.MiniBarThumbnailShape
import com.wxn.base.bean.NowPlayingSheetDefaultMode
import com.wxn.base.bean.TTSEngineType
import com.wxn.base.bean.TtsPlaybackStatus
import com.wxn.reader.R
import com.wxn.reader.presentation.bookReader.components.GboardSpeedPill
import com.wxn.reader.presentation.sharedComponents.BookCover
import com.wxn.reader.service.TtsState
import com.wxn.reader.ui.theme.M3Motion
import com.wxn.reader.ui.theme.Slider
import com.wxn.reader.ui.theme.SystemBarContrastEffect
import kotlin.math.cos
import kotlin.math.sin

/**
 * Parametric scalloped radial M3 Expressive shapes for the Mini-Bar thumbnail.
 */
private fun radialScallopedShape(
    lobes: Int,
    baseRadiusFraction: Float,
    amplitudeFraction: Float,
    steps: Int = 120,
): Shape = object : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val minDim = minOf(w, h)
        val baseR = minDim * baseRadiusFraction
        val lobeAmp = minDim * amplitudeFraction
        val path = Path()
        for (i in 0..steps) {
            val theta = (2.0 * Math.PI * i) / steps
            val r = baseR + lobeAmp * cos(lobes * theta).toFloat()
            val x = cx + r * cos(theta).toFloat()
            val y = cy + r * sin(theta).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

val Clover4LeafShape: Shape = radialScallopedShape(lobes = 4, baseRadiusFraction = 0.44f, amplitudeFraction = 0.085f)
val CookieShape: Shape = radialScallopedShape(lobes = 8, baseRadiusFraction = 0.45f, amplitudeFraction = 0.045f)
val SoftBurstShape: Shape = radialScallopedShape(lobes = 10, baseRadiusFraction = 0.43f, amplitudeFraction = 0.065f)
val SunnyShape: Shape = radialScallopedShape(lobes = 12, baseRadiusFraction = 0.42f, amplitudeFraction = 0.070f)

fun miniBarShapeFor(shape: MiniBarThumbnailShape): Shape = when (shape) {
    MiniBarThumbnailShape.CLOVER_4_LEAF -> Clover4LeafShape
    MiniBarThumbnailShape.COOKIE -> CookieShape
    MiniBarThumbnailShape.SOFT_BURST -> SoftBurstShape
    MiniBarThumbnailShape.SUNNY -> SunnyShape
    MiniBarThumbnailShape.CIRCLE -> CircleShape
}

private enum class NowPlayingSheetMode {
    COVER,
    TEXT,
}

private const val SHARED_NOW_PLAYING_CONTAINER_KEY = "nowPlayingPillToSheetContainer"

/**
 * Rotates only the outer expressive polygon mask ([thumbnailShape]) by [spinDeg] while
 * counter-rotating the inner cover artwork by `-spinDeg` so the book cover stays upright at 0°.
 */
@Composable
private fun ExpressiveSpinningCoverFrame(
    coverImage: String?,
    title: String,
    thumbnailShape: Shape,
    spinDeg: Float,
    showText: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .graphicsLayer { rotationZ = spinDeg }
            .clip(thumbnailShape),
    ) {
        BookCover(
            coverImage = coverImage,
            title = title,
            author = "",
            isAudiobook = true,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationZ = -spinDeg
                    // Slight 6% bleed ensures artwork fills outer polygon tips (max 0.525r) at any rotation.
                    scaleX = 1.06f
                    scaleY = 1.06f
                },
            shape = RectangleShape,
            showText = showText,
            contentScale = ContentScale.Crop,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun MiniNowPlayingBar(
    ttsState: TtsState,
    bottomClearance: Dp,
    onPillHeightChanged: (Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onClose: () -> Unit,
    onSkipPrev: () -> Unit,
    onSkipNext: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    onSeekToSentence: (Int) -> Unit,
    onReadAlong: () -> Unit,
    onRememberSheetMode: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var isExpanded by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(ttsState.ttsPlayerStatus) {
        if (ttsState.ttsPlayerStatus == TtsPlaybackStatus.IDLE) {
            isExpanded = false
        }
    }

    BackHandler(enabled = isExpanded) {
        isExpanded = false
    }

    val isPlaying = ttsState.ttsPlayerStatus.isPlaying
    val isPending = ttsState.ttsPlayerStatus == TtsPlaybackStatus.PENDING_PLAYING ||
        ttsState.ttsPlayerStatus == TtsPlaybackStatus.PENDING_PAUSE
    val thumbnailShape = remember(ttsState.miniBarThumbnailShape) {
        miniBarShapeFor(ttsState.miniBarThumbnailShape)
    }
    val spinActive = isPlaying && ttsState.miniBarSpinEnabled

    val liveEngineCode = if (ttsState.ttsPlayerStatus != TtsPlaybackStatus.IDLE) {
        ttsState.activeEngineType
    } else {
        ttsState.engineType
    }
    val engineLabel = when (TTSEngineType.fromCode(liveEngineCode)) {
        TTSEngineType.GEMINI -> {
            val liveModel = if (ttsState.ttsPlayerStatus != TtsPlaybackStatus.IDLE && ttsState.activeGeminiModel.isNotBlank()) {
                ttsState.activeGeminiModel
            } else {
                ttsState.geminiModel
            }
            com.wxn.reader.util.tts.GeminiTtsClient.shortModelLabel(liveModel)
        }
        TTSEngineType.EDGE_TTS -> stringResource(R.string.tts_engine_edge)
        TTSEngineType.SYSTEM -> stringResource(R.string.tts_engine_system_short)
        TTSEngineType.OFFLINE_NEURAL_AI -> stringResource(R.string.tts_engine_offline_ai)
    }

    val totalSentences = ttsState.speakingSentences.size
    val chapterProgress = if (ttsState.chapterDurationMs > 0L) {
        (ttsState.chapterPositionMs.toFloat() / ttsState.chapterDurationMs.toFloat()).coerceIn(0f, 1f)
    } else if (totalSentences > 1) {
        (ttsState.currentSentenceIndex.toFloat() / (totalSentences - 1).toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    var cloverSpinDeg by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(spinActive) {
        if (!spinActive) {
            if (!ttsState.miniBarSpinEnabled) cloverSpinDeg = 0f
            return@LaunchedEffect
        }
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dtSec = (frameNanos - lastNanos) / 1_000_000_000f
                    cloverSpinDeg = (cloverSpinDeg + dtSec * 16f) % 360f
                }
                lastNanos = frameNanos
            }
        }
    }

    val isLightTheme = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(
        alpha = if (isLightTheme) 0.50f else 0.32f,
    )
    val dragThresholdPx = with(LocalDensity.current) { 24.dp.toPx() }

    val pillToSheetClip = remember {
        object : SharedTransitionScope.OverlayClip {
            override fun getClipPath(
                sharedContentState: SharedTransitionScope.SharedContentState,
                bounds: Rect,
                layoutDirection: LayoutDirection,
                density: Density,
            ): Path {
                val pillHeightPx = with(density) { 64.dp.toPx() }
                val rampPx = with(density) { 180.dp.toPx() }
                val targetCornerPx = with(density) { 28.dp.toPx() }
                val startCornerPx = minOf(bounds.width, bounds.height) * 0.5f
                val progress = ((bounds.height - pillHeightPx) / rampPx).coerceIn(0f, 1f)
                val cornerPx = startCornerPx + (targetCornerPx - startCornerPx) * progress
                return Path().apply {
                    addRoundRect(RoundRect(bounds, CornerRadius(cornerPx, cornerPx)))
                }
            }
        }
    }

    val containerBoundsTransform = remember {
        androidx.compose.animation.BoundsTransform { _, _ ->
            spring(
                dampingRatio = 0.86f,
                stiffness = Spring.StiffnessMediumLow,
            )
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Scrim behind expanded 28dp floating sheet
        AnimatedVisibility(
            visible = isExpanded,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f))
                    .pointerInput(Unit) {
                        detectTapGestures { isExpanded = false }
                    },
            )
        }

        SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = isExpanded,
                transitionSpec = {
                    fadeIn(tween(M3Motion.Duration.SHORT)) togetherWith
                        fadeOut(tween(150))
                },
                label = "pillToSheetMorph",
                modifier = Modifier.fillMaxSize(),
            ) { expanded ->
                if (!expanded) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 16.dp, end = 16.dp, bottom = bottomClearance),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            tonalElevation = 6.dp,
                            shadowElevation = 10.dp,
                            border = BorderStroke(1.dp, borderColor),
                            modifier = Modifier
                                .widthIn(max = 520.dp)
                                .fillMaxWidth()
                                .onSizeChanged { onPillHeightChanged(it.height) }
                                .sharedBounds(
                                    sharedContentState = rememberSharedContentState(key = SHARED_NOW_PLAYING_CONTAINER_KEY),
                                    animatedVisibilityScope = this@AnimatedContent,
                                    boundsTransform = containerBoundsTransform,
                                    resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
                                    clipInOverlayDuringTransition = pillToSheetClip,
                                )
                                .pointerInput(Unit) {
                                    var draggedUp = 0f
                                    detectVerticalDragGestures(
                                        onDragStart = { draggedUp = 0f },
                                        onVerticalDrag = { _, dragAmount ->
                                            if (dragAmount < 0f) {
                                                draggedUp += -dragAmount
                                                if (draggedUp >= dragThresholdPx) {
                                                    isExpanded = true
                                                    draggedUp = 0f
                                                }
                                            }
                                        },
                                    )
                                }
                                .clickable { isExpanded = true },
                        ) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    ExpressiveSpinningCoverFrame(
                                        coverImage = ttsState.bookCover,
                                        title = ttsState.bookTitle,
                                        thumbnailShape = thumbnailShape,
                                        spinDeg = cloverSpinDeg,
                                        showText = false,
                                        modifier = Modifier.size(42.dp),
                                    )

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(1.dp),
                                    ) {
                                        Text(
                                            text = ttsState.chapterTitle.ifBlank { ttsState.bookTitle },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = if (ttsState.bookTitle.isNotBlank()) {
                                                "${ttsState.bookTitle} · $engineLabel"
                                            } else {
                                                engineLabel
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }

                                    Surface(
                                        onClick = onTogglePlayPause,
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (isPending) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    strokeWidth = 2.dp,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                    contentDescription = stringResource(
                                                        if (isPlaying) R.string.tts_action_pause else R.string.tts_action_play
                                                    ),
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }
                                    }

                                    IconButton(
                                        onClick = onClose,
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.close),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }

                                // Hairline progress bar along the bottom edge of the pill
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .height(2.5.dp)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(chapterProgress)
                                            .background(MaterialTheme.colorScheme.primary),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    SystemBarContrastEffect()
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        ExpandedNowPlayingFloatingSheet(
                            ttsState = ttsState,
                            engineLabel = engineLabel,
                            chapterProgress = chapterProgress,
                            cloverSpinDeg = cloverSpinDeg,
                            thumbnailShape = thumbnailShape,
                            borderColor = borderColor,
                            onRememberSheetMode = onRememberSheetMode,
                            onDismiss = { isExpanded = false },
                            onTogglePlayPause = onTogglePlayPause,
                            onSkipPrev = onSkipPrev,
                            onSkipNext = onSkipNext,
                            onSpeedChange = onSpeedChange,
                            onScrubFinished = onScrubFinished,
                            onSeekToSentence = onSeekToSentence,
                            onReadAlong = {
                                isExpanded = false
                                onReadAlong()
                            },
                            modifier = Modifier
                                .widthIn(max = 520.dp)
                                .fillMaxWidth(),
                            sharedBoundsModifier = Modifier.sharedBounds(
                                sharedContentState = rememberSharedContentState(key = SHARED_NOW_PLAYING_CONTAINER_KEY),
                                animatedVisibilityScope = this@AnimatedContent,
                                boundsTransform = containerBoundsTransform,
                                resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
                                clipInOverlayDuringTransition = pillToSheetClip,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpandedNowPlayingFloatingSheet(
    ttsState: TtsState,
    engineLabel: String,
    chapterProgress: Float,
    cloverSpinDeg: Float,
    thumbnailShape: Shape,
    borderColor: Color,
    onRememberSheetMode: (String) -> Unit,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrev: () -> Unit,
    onSkipNext: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    onSeekToSentence: (Int) -> Unit,
    onReadAlong: () -> Unit,
    modifier: Modifier = Modifier,
    sharedBoundsModifier: Modifier = Modifier,
) {
    val initialMode = remember(ttsState.nowPlayingSheetDefaultMode, ttsState.nowPlayingLastSheetMode) {
        when (ttsState.nowPlayingSheetDefaultMode) {
            NowPlayingSheetDefaultMode.COVER -> NowPlayingSheetMode.COVER
            NowPlayingSheetDefaultMode.FADED_TEXT -> NowPlayingSheetMode.TEXT
            NowPlayingSheetDefaultMode.REMEMBER_LAST ->
                if (ttsState.nowPlayingLastSheetMode == NowPlayingSheetMode.TEXT.name) {
                    NowPlayingSheetMode.TEXT
                } else {
                    NowPlayingSheetMode.COVER
                }
        }
    }
    var mode by rememberSaveable(initialMode) { mutableStateOf(initialMode) }

    val isPlaying = ttsState.ttsPlayerStatus.isPlaying
    val isPending = ttsState.ttsPlayerStatus == TtsPlaybackStatus.PENDING_PLAYING ||
        ttsState.ttsPlayerStatus == TtsPlaybackStatus.PENDING_PAUSE
    val totalSentences = ttsState.speakingSentences.size

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubProgress by remember { mutableFloatStateOf(chapterProgress) }
    val displayedProgress = if (isScrubbing) scrubProgress else chapterProgress

    val dragThresholdPx = with(LocalDensity.current) { 36.dp.toPx() }
    val swipeDownModifier = Modifier.pointerInput(Unit) {
        var draggedDown = 0f
        detectVerticalDragGestures(
            onDragStart = { draggedDown = 0f },
            onVerticalDrag = { _, dragAmount ->
                if (dragAmount > 0f) {
                    draggedDown += dragAmount
                    if (draggedDown >= dragThresholdPx) {
                        onDismiss()
                        draggedDown = 0f
                    }
                }
            },
        )
    }

    val isTextMode = mode == NowPlayingSheetMode.TEXT

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 8.dp,
        shadowElevation = 16.dp,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .then(if (isTextMode) Modifier.fillMaxHeight(0.92f) else Modifier.wrapContentHeight())
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = 0.86f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
            .then(sharedBoundsModifier)
            .pointerInput(Unit) {
                detectTapGestures { /* keep taps inside sheet from hitting scrim */ }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isTextMode) Modifier.fillMaxHeight() else Modifier.wrapContentHeight())
                .padding(horizontal = 22.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top drag handle + 1-tap Cover | Text toggle + Engine pill (supports swipe-down to collapse)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(swipeDownModifier),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                BottomSheetDefaults.DragHandle(
                    modifier = Modifier.padding(top = 0.dp, bottom = 2.dp),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SingleChoiceSegmentedButtonRow {
                        listOf(
                            NowPlayingSheetMode.COVER to stringResource(R.string.tts_now_playing_cover),
                            NowPlayingSheetMode.TEXT to stringResource(R.string.tts_now_playing_text),
                        ).forEachIndexed { index, (tabMode, label) ->
                            SegmentedButton(
                                selected = mode == tabMode,
                                onClick = {
                                    mode = tabMode
                                    onRememberSheetMode(tabMode.name)
                                },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = 2),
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

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ) {
                        Text(
                            text = engineLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            // Dual-Mode Content: Cover View OR Full-Height Faded Scrolling Text View
            AnimatedContent(
                targetState = mode,
                transitionSpec = {
                    fadeIn(tween(M3Motion.Duration.SHORT)) togetherWith
                        fadeOut(tween(M3Motion.Duration.SHORT))
                },
                modifier = if (isTextMode) {
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                } else {
                    Modifier.fillMaxWidth()
                },
                label = "nowPlayingSheetMode",
            ) { currentMode ->
                if (currentMode == NowPlayingSheetMode.COVER) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(swipeDownModifier)
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        ExpressiveSpinningCoverFrame(
                            coverImage = ttsState.bookCover,
                            title = ttsState.bookTitle,
                            thumbnailShape = thumbnailShape,
                            spinDeg = cloverSpinDeg,
                            showText = true,
                            modifier = Modifier.size(210.dp),
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = ttsState.chapterTitle.ifBlank { ttsState.bookTitle },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${ttsState.bookTitle} · $engineLabel",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                } else {
                    FadedSyncedTextView(
                        ttsState = ttsState,
                        onSeekToSentence = onSeekToSentence,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            // Wavy scrubber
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
                enabled = totalSentences > 1,
                wavyActiveTrack = true,
                animateWave = isPlaying,
                thumbSize = 16.dp,
                trackHeight = 3.5.dp,
                modifier = Modifier.fillMaxWidth(),
            )

            // Transport controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = onSkipPrev,
                    enabled = ttsState.canSkipPrev,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(
                        alpha = if (ttsState.canSkipPrev) 1f else 0.45f,
                    ),
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = stringResource(R.string.tts_action_prev),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }

                val playCorner by animateDpAsState(
                    targetValue = if (isPlaying) 16.dp else 28.dp,
                    animationSpec = spring(
                        dampingRatio = 0.72f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    label = "sheetPlayCorner",
                )
                Surface(
                    onClick = onTogglePlayPause,
                    shape = RoundedCornerShape(playCorner),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(width = 74.dp, height = 56.dp),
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
                                contentDescription = stringResource(
                                    if (isPlaying) R.string.tts_action_pause else R.string.tts_action_play
                                ),
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }
                }

                Surface(
                    onClick = onSkipNext,
                    enabled = ttsState.canSkipNext,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(
                        alpha = if (ttsState.canSkipNext) 1f else 0.45f,
                    ),
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = stringResource(R.string.tts_action_next),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            // Bottom utility row: Gboard Speed Pill + Read Along CTA
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                GboardSpeedPill(
                    speed = ttsState.speed,
                    onSpeedChange = onSpeedChange,
                )

                Button(
                    onClick = onReadAlong,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.tts_read_along),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun FadedSyncedTextView(
    ttsState: TtsState,
    onSeekToSentence: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sentences = ttsState.speakingSentences
    val activeIdx = ttsState.currentSentenceIndex.coerceIn(0, (sentences.size - 1).coerceAtLeast(0))
    val listState = rememberLazyListState()
    val sheetBg = MaterialTheme.colorScheme.surfaceContainerLow

    LaunchedEffect(activeIdx, sentences.size) {
        if (sentences.isNotEmpty() && activeIdx in sentences.indices) {
            val viewportHeight = listState.layoutInfo.viewportSize.height
            val scrollOffset = if (viewportHeight > 0) -(viewportHeight / 3) else 0
            listState.animateScrollToItem(index = activeIdx, scrollOffset = scrollOffset)
        }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        if (sentences.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.tts_no_synced_text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(top = 42.dp, bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                itemsIndexed(sentences) { index, speakSentence ->
                    val isActive = index == activeIdx
                    Text(
                        text = speakSentence.sentence,
                        style = if (isActive) {
                            MaterialTheme.typography.titleMedium
                        } else {
                            MaterialTheme.typography.bodyLarge
                        },
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                        color = if (isActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.42f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSeekToSentence(index) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }

        // Smooth top edge fade
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(48.dp)
                .background(
                    Brush.verticalGradient(
                        0.0f to sheetBg,
                        0.38f to sheetBg.copy(alpha = 0.72f),
                        1.0f to Color.Transparent,
                    )
                ),
        )

        // Smooth bottom edge fade
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(52.dp)
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.62f to sheetBg.copy(alpha = 0.72f),
                        1.0f to sheetBg,
                    )
                ),
        )
    }
}
