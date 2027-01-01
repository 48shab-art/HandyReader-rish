package com.wxn.reader.presentation.bookReader.components.toolbars

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ChromeReaderMode
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.TextFormat
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wxn.base.bean.TtsPlaybackStatus
import com.wxn.base.util.Logger
import com.wxn.bookread.ui.TextPageFactory
import com.wxn.reader.R
import com.wxn.reader.presentation.mainReader.MainReadViewModel
import com.wxn.reader.presentation.sharedComponents.ReaderTranslateBottomSheet
import com.wxn.reader.ui.theme.ExpressiveLoadingIndicator
import com.wxn.reader.ui.theme.LocalAmoledBlack
import com.wxn.reader.ui.theme.M3Motion
import com.wxn.reader.ui.theme.Slider
import com.wxn.reader.util.consumeClick
import com.wxn.reader.util.format
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BottomToolbar(
    textPageFactory: TextPageFactory?,
    showToolbar: Boolean,
    viewModel: MainReadViewModel,
    isDrawerOpen: Boolean,
    showReaderSettings: Boolean,
    showReaderUISettings: Boolean,
    canEdit: Boolean,
    onEditClick: () -> Unit,
    onToggleDrawer: () -> Unit,
    onToggleAppearanceSettings: () -> Unit,
    onToggleReaderSettings: () -> Unit,
    textToSpeech: () -> Unit,
    onHeightChanged: (Int) -> Unit = {},
) {
    val ttsPlayStatus by viewModel.ttsPlayStatus.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val rawListenLoading = ttsPlayStatus == TtsPlaybackStatus.PENDING_PLAYING || ttsState.isBuffering
    var debouncedListenLoading by remember { mutableStateOf(false) }
    LaunchedEffect(rawListenLoading) {
        if (rawListenLoading) {
            delay(280L)
            debouncedListenLoading = true
        } else {
            debouncedListenLoading = false
        }
    }
    val showProgressBar by viewModel.showProgressBar.collectAsStateWithLifecycle()
    val readerPreferences by viewModel.readerPreferences.collectAsStateWithLifecycle()
    val progression by viewModel.readProgression.collectAsStateWithLifecycle()
    val safeProgression = if (progression.isFinite()) progression.coerceIn(0.0, 1.0) else 0.0
    val translateState by viewModel.chapterTranslationState.collectAsStateWithLifecycle()
    var sliderPosition by remember { mutableStateOf(safeProgression) }
    var isScrubbing by remember { mutableStateOf(false) }

    LaunchedEffect(safeProgression, isScrubbing) {
        if (!isScrubbing) {
            sliderPosition = safeProgression
        }
    }

    val anyMenuOpen = isDrawerOpen || showReaderSettings || showReaderUISettings || translateState.isSheetVisible
    val isAmoled = LocalAmoledBlack.current || MaterialTheme.colorScheme.background == Color.Black
    val barContainerColor = if (isAmoled) Color(0xFF0E0E11) else MaterialTheme.colorScheme.surfaceContainerHigh
    val barTonalElevation = if (isAmoled) 0.dp else 4.dp

    AnimatedVisibility(
        visible = showToolbar,
        enter = slideInVertically(
            animationSpec = tween(
                durationMillis = 260,
                easing = M3Motion.EmphasizedDecelerate,
            ),
            initialOffsetY = { it },
        ) + fadeIn(
            animationSpec = tween(durationMillis = M3Motion.Duration.SHORT),
        ),
        exit = slideOutVertically(
            animationSpec = tween(
                durationMillis = 180,
                easing = M3Motion.EmphasizedAccelerate,
            ),
            targetOffsetY = { it },
        ) + fadeOut(
            animationSpec = tween(durationMillis = M3Motion.Duration.SHORT),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { onHeightChanged(it.height) }
                .windowInsetsPadding(
                    WindowInsets.navigationBarsIgnoringVisibility
                        .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
                )
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .consumeClick(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedVisibility(
                visible = !anyMenuOpen,
                enter = fadeIn(tween(180)) + expandVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    expandFrom = Alignment.Bottom,
                    clip = false,
                ),
                exit = fadeOut(tween(140)) + shrinkVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    shrinkTowards = Alignment.Bottom,
                    clip = false,
                ),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            onClick = {
                                if (readerPreferences.scroll == 6) {
                                    viewModel.jumpRelativeChapterFromToolbar(-1)
                                } else {
                                    if (textPageFactory?.moveToPrev(true) == true) {
                                        viewModel.onPageChange()
                                    }
                                }
                            },
                            shape = CircleShape,
                            color = barContainerColor,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            tonalElevation = barTonalElevation,
                            shadowElevation = 4.dp,
                            modifier = Modifier.size(42.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = stringResource(R.string.cd_previous_page),
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = barContainerColor,
                            tonalElevation = barTonalElevation,
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                if (showProgressBar) {
                                    val safeSliderPos = if (sliderPosition.isFinite()) sliderPosition.coerceIn(0.0, 1.0) else 0.0
                                    Text(
                                        text = "${(safeSliderPos * 100.0).format(1, false)}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Slider(
                                        value = safeSliderPos.toFloat(),
                                        onValueChange = { newValue ->
                                            Logger.d("BottomToolbar::onValueChange:newValue=$newValue")
                                            isScrubbing = true
                                            sliderPosition = if (newValue.isFinite()) newValue.toDouble().coerceIn(0.0, 1.0) else 0.0
                                        },
                                        onValueChangeFinished = {
                                            isScrubbing = false
                                            val clampedTarget = if (sliderPosition.isFinite()) sliderPosition.coerceIn(0.0, 1.0) else 0.0
                                            if (!viewModel.changePageByProgress(clampedTarget)) {
                                                sliderPosition = if (progression.isFinite()) progression.coerceIn(0.0, 1.0) else 0.0
                                            }
                                        },
                                        valueRange = 0f..1f,
                                        thumbSize = 22.dp,
                                        trackHeight = 8.dp,
                                        wavyActiveTrack = true,
                                        animateWave = isScrubbing,
                                        alwaysShowWave = true,
                                        colors = SliderDefaults.colors(
                                            thumbColor = MaterialTheme.colorScheme.primary,
                                            activeTrackColor = MaterialTheme.colorScheme.primary,
                                            inactiveTrackColor = if (isAmoled) {
                                                Color(0xFF1F1F24)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHighest
                                            },
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = 10.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.zoom_percentage, 100),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        ExpressiveLoadingIndicator(
                                            color = MaterialTheme.colorScheme.primary,
                                            trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                                            strokeWidth = 2.4.dp,
                                            modifier = Modifier
                                                .size(22.dp)
                                                .align(Alignment.Center),
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            onClick = {
                                if (readerPreferences.scroll == 6) {
                                    viewModel.jumpRelativeChapterFromToolbar(1)
                                } else {
                                    if (textPageFactory?.moveToNext(true) == true) {
                                        viewModel.onPageChange()
                                    }
                                }
                            },
                            shape = CircleShape,
                            color = barContainerColor,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            tonalElevation = barTonalElevation,
                            shadowElevation = 4.dp,
                            modifier = Modifier.size(42.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = stringResource(R.string.cd_next_page),
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            // Unified inner floating pill + optional detached Edit circle (matching Library + FAB layout)
            // Option B for .md/.txt (canEdit == true): 4 labeled buttons beside detached Edit; Translate lives in TopToolbar.
            // Non-editable formats (EPUB): 5 labeled buttons with weight(1f) and compact icon-only fallback on narrow/large scale.
            Row(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = barContainerColor,
                    tonalElevation = barTonalElevation,
                    shadowElevation = 6.dp,
                    modifier = Modifier.weight(1f),
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                    ) {
                        val buttonCount = if (canEdit) 4 else 5
                        val slotWidth = maxWidth / buttonCount
                        val fontScale = LocalDensity.current.fontScale
                        val compactIconOnly = slotWidth < 54.dp || fontScale >= 1.35f

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    )
                                ),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ReaderPillActionButton(
                                icon = Icons.Rounded.Menu,
                                label = stringResource(R.string.chapters),
                                isActive = isDrawerOpen,
                                compactIconOnly = compactIconOnly,
                                onClick = onToggleDrawer,
                                modifier = Modifier.weight(1f),
                            )
                            ReaderPillActionButton(
                                icon = if (ttsPlayStatus.isPlaying || translateState.isPlayingTranslatedAudio) {
                                    Icons.Rounded.StopCircle
                                } else {
                                    Icons.Rounded.Headphones
                                },
                                label = stringResource(R.string.reader_action_listen),
                                isActive = ttsPlayStatus.isPlaying || translateState.isPlayingTranslatedAudio,
                                isPending = debouncedListenLoading,
                                compactIconOnly = compactIconOnly,
                                onClick = textToSpeech,
                                modifier = Modifier.weight(1f),
                            )
                            if (!canEdit) {
                                ReaderPillActionButton(
                                    icon = Icons.Rounded.Translate,
                                    label = "Translate",
                                    isActive = translateState.isSheetVisible,
                                    compactIconOnly = compactIconOnly,
                                    onClick = { viewModel.openChapterTranslateSheet() },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            ReaderPillActionButton(
                                icon = Icons.AutoMirrored.Outlined.ChromeReaderMode,
                                label = stringResource(R.string.reader_action_layout),
                                isActive = showReaderSettings,
                                compactIconOnly = compactIconOnly,
                                onClick = onToggleReaderSettings,
                                modifier = Modifier.weight(1f),
                            )
                            ReaderPillActionButton(
                                icon = Icons.Rounded.TextFormat,
                                label = stringResource(R.string.reader_action_style),
                                isActive = showReaderUISettings,
                                compactIconOnly = compactIconOnly,
                                onClick = onToggleAppearanceSettings,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                if (canEdit) {
                    Surface(
                        onClick = onEditClick,
                        shape = CircleShape,
                        color = barContainerColor,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        tonalElevation = barTonalElevation,
                        shadowElevation = 6.dp,
                        modifier = Modifier.size(60.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = stringResource(R.string.quick_edit),
                                modifier = Modifier.size(23.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderPillActionButton(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPending: Boolean = false,
    compactIconOnly: Boolean = false,
) {
    val containerColor by animateColorAsState(
        targetValue = if (isActive) {
            MaterialTheme.colorScheme.primary
        } else {
            Color.Transparent
        },
        animationSpec = tween(durationMillis = 180),
        label = "readerPillContainerColor",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isActive) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(durationMillis = 180),
        label = "readerPillContentColor",
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = M3Motion.spatialFast(),
        label = "readerPillPressScale",
    )

    CompositionLocalProvider(LocalContentColor provides contentColor) {
        Box(
            modifier = modifier
                .scale(pressScale)
                .height(50.dp)
                .clip(CircleShape)
                .background(containerColor)
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(),
                    role = Role.Button,
                    onClick = onClick,
                )
                .semantics { this.contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = if (compactIconOnly) 2.dp else 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                AnimatedContent(
                    targetState = if (isPending) null else icon,
                    transitionSpec = {
                        (scaleIn(
                            initialScale = 0.80f,
                            animationSpec = M3Motion.spatialFast(),
                        ) + fadeIn(
                            animationSpec = tween(durationMillis = M3Motion.Duration.SHORT),
                        )) togetherWith (scaleOut(
                            targetScale = 0.80f,
                            animationSpec = tween(durationMillis = 110),
                        ) + fadeOut(
                            animationSpec = tween(durationMillis = 100),
                        ))
                    },
                    label = "readerPillIconMorph",
                ) { targetIcon ->
                    if (targetIcon == null) {
                        ExpressiveLoadingIndicator(
                            color = contentColor,
                            trackColor = contentColor.copy(alpha = 0.30f),
                            strokeWidth = 2.4.dp,
                            modifier = Modifier.size(22.dp),
                        )
                    } else {
                        Icon(
                            imageVector = targetIcon,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = !isActive && !compactIconOnly,
                    enter = fadeIn(tween(150)) + expandVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                        expandFrom = Alignment.Top,
                        clip = false,
                    ),
                    exit = fadeOut(tween(90)) + shrinkVertically(
                        animationSpec = tween(
                            durationMillis = 150,
                            easing = M3Motion.EmphasizedDecelerate,
                        ),
                        shrinkTowards = Alignment.Top,
                        clip = false,
                    ),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = contentColor,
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
