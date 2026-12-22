package com.wxn.reader.presentation.bookReader.components.toolbars

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wxn.base.util.Logger
import com.wxn.bookread.ui.TextPageFactory
import com.wxn.reader.R
import com.wxn.reader.presentation.mainReader.MainReadViewModel
import com.wxn.reader.presentation.sharedComponents.ReaderTranslateBottomSheet
import com.wxn.reader.ui.theme.ExpressiveLoadingIndicator
import com.wxn.reader.ui.theme.M3Motion
import com.wxn.reader.ui.theme.Slider
import com.wxn.reader.util.OnLaunchFlow
import com.wxn.reader.util.consumeClick
import com.wxn.reader.util.format
import com.wxn.reader.util.translation.TranslationDisplayMode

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
    val showProgressBar by viewModel.showProgressBar.collectAsStateWithLifecycle()
    val progression by viewModel.readProgression.collectAsStateWithLifecycle()
    val translateState by viewModel.chapterTranslationState.collectAsStateWithLifecycle()
    var sliderPosition by remember { mutableStateOf(progression) }

    OnLaunchFlow(emitter = { progression }) {
        sliderPosition = progression
    }

    val anyMenuOpen = isDrawerOpen || showReaderSettings || showReaderUISettings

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
        val isLightTheme = MaterialTheme.colorScheme.surface.luminance() > 0.5f
        val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(
            alpha = if (isLightTheme) 0.55f else 0.35f
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { onHeightChanged(it.height) }
                .windowInsetsPadding(
                    WindowInsets.navigationBarsIgnoringVisibility
                        .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
                )
                .padding(horizontal = 12.dp, vertical = 10.dp)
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
                ),
                exit = fadeOut(tween(140)) + shrinkVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    shrinkTowards = Alignment.Bottom,
                ),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            onClick = { textPageFactory?.moveToPrev(true) },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            tonalElevation = 0.dp,
                            shadowElevation = 6.dp,
                            border = BorderStroke(1.dp, borderColor),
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
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            tonalElevation = 0.dp,
                            shadowElevation = 6.dp,
                            border = BorderStroke(1.dp, borderColor),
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
                                    Text(
                                        text = "${(sliderPosition * 100).format(1, false)}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Slider(
                                        value = sliderPosition.toFloat(),
                                        onValueChange = { newValue ->
                                            Logger.d("BottomToolbar::onValueChange:newValue=$newValue")
                                            sliderPosition = newValue.toDouble()
                                        },
                                        onValueChangeFinished = {
                                            if (!viewModel.changePageByProgress(sliderPosition)) {
                                                sliderPosition = progression
                                            }
                                        },
                                        valueRange = 0f..1f,
                                        thumbSize = 22.dp,
                                        trackHeight = 8.dp,
                                        wavyActiveTrack = true,
                                        animateWave = showToolbar && !anyMenuOpen,
                                        colors = SliderDefaults.colors(
                                            thumbColor = MaterialTheme.colorScheme.primary,
                                            activeTrackColor = MaterialTheme.colorScheme.primary,
                                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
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
                                            modifier = Modifier
                                                .size(22.dp)
                                                .align(Alignment.Center),
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            onClick = { textPageFactory?.moveToNext(true) },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            tonalElevation = 0.dp,
                            shadowElevation = 6.dp,
                            border = BorderStroke(1.dp, borderColor),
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

                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            // Unified inner floating pill + optional detached Edit circle (matching Library + FAB layout)
            // Option B for .md/.txt (canEdit == true): 4 labeled buttons beside detached Edit; Translate lives in TopToolbar.
            // Non-editable formats (EPUB): 5 labeled buttons with weight(1f) and compact icon-only fallback on narrow/large scale.
            Row(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 0.dp,
                    shadowElevation = 10.dp,
                    border = BorderStroke(1.dp, borderColor),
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
                                isPending = ttsPlayStatus.isPending,
                                compactIconOnly = compactIconOnly,
                                onClick = textToSpeech,
                                modifier = Modifier.weight(1f),
                            )
                            if (!canEdit) {
                                ReaderPillActionButton(
                                    icon = Icons.Rounded.Translate,
                                    label = "Translate",
                                    isActive = translateState.displayMode != TranslationDisplayMode.ORIGINAL || translateState.isSheetVisible,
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
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        tonalElevation = 0.dp,
                        shadowElevation = 10.dp,
                        border = BorderStroke(1.dp, borderColor),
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

    if (translateState.isSheetVisible) {
        val navBarBottom = WindowInsets.navigationBarsIgnoringVisibility
            .asPaddingValues()
            .calculateBottomPadding()
        ReaderTranslateBottomSheet(
            targetLang = translateState.targetLang,
            engine = translateState.engine,
            displayMode = translateState.displayMode,
            hasGeminiKeys = viewModel.hasGeminiKeysForTranslation(),
            skipFootnotesInAudio = translateState.skipFootnotesInAudio,
            isTranslating = translateState.isTranslating,
            isCached = translateState.cachedTranslation != null,
            statusMessage = translateState.statusMessage,
            errorMessage = translateState.errorMessage,
            showFootnoteToggle = true,
            bottomClearance = if (showToolbar) navBarBottom + 86.dp else navBarBottom + 16.dp,
            bilingualAudioMode = translateState.bilingualAudioMode,
            onTargetLangSelected = { viewModel.setChapterTranslateTargetLang(it) },
            onEngineSelected = { viewModel.setChapterTranslateEngine(it) },
            onDisplayModeSelected = { viewModel.setChapterTranslateDisplayMode(it) },
            onBilingualAudioModeSelected = { viewModel.setBilingualAudioMode(it) },
            onSkipFootnotesChanged = { viewModel.setSkipFootnotesInAudio(it) },
            onTranslateClick = { forceRefresh -> viewModel.translateCurrentChapter(forceRefresh) },
            onListenClick = { viewModel.toggleTranslatedAudioListen() },
            onDismiss = { viewModel.dismissChapterTranslateSheet() },
        )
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

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier
            .height(50.dp)
            .semantics { this.contentDescription = label },
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = if (compactIconOnly) 2.dp else 4.dp)
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    )
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (isPending) {
                ExpressiveLoadingIndicator(
                    color = contentColor,
                    modifier = Modifier.size(22.dp),
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(21.dp),
                )
            }
            AnimatedVisibility(
                visible = !isActive && !compactIconOnly,
                enter = fadeIn(tween(150)) + expandVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    expandFrom = Alignment.Top,
                ),
                exit = fadeOut(tween(100)) + shrinkVertically(
                    animationSpec = tween(120),
                    shrinkTowards = Alignment.Top,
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
