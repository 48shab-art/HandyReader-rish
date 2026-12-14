package com.wxn.reader.presentation.bookReader.components.toolbars

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wxn.base.util.Logger
import com.wxn.bookread.ui.TextPageFactory
import com.wxn.reader.R
import com.wxn.reader.presentation.mainReader.MainReadViewModel
import com.wxn.reader.ui.theme.ExpressiveLoadingIndicator
import com.wxn.reader.ui.theme.Slider
import com.wxn.reader.util.OnLaunchFlow
import com.wxn.reader.util.consumeClick
import com.wxn.reader.util.format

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
    var sliderPosition by remember { mutableStateOf(progression) }

    OnLaunchFlow(emitter = { progression }) {
        sliderPosition = progression
    }

    AnimatedVisibility(
        visible = showToolbar,
        enter = fadeIn(animationSpec = tween(durationMillis = 220)),
        exit = fadeOut(animationSpec = tween(durationMillis = 180)),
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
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
                    tonalElevation = 4.dp,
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
                    tonalElevation = 4.dp,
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
                                animateWave = showToolbar,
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
                    tonalElevation = 4.dp,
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

            // Unified inner floating pill matching the outer navigation pill's M3 Expressive style
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 4.dp,
                shadowElevation = 10.dp,
                border = BorderStroke(1.dp, borderColor),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ReaderPillIconButton(
                        icon = Icons.Rounded.Menu,
                        contentDescription = stringResource(R.string.chapters),
                        isActive = isDrawerOpen,
                        onClick = onToggleDrawer,
                    )
                    ReaderPillIconButton(
                        icon = if (ttsPlayStatus.isPlaying) {
                            Icons.Rounded.StopCircle
                        } else {
                            Icons.Rounded.Headphones
                        },
                        contentDescription = stringResource(R.string.reader_action_listen),
                        isActive = ttsPlayStatus.isPlaying,
                        isPending = ttsPlayStatus.isPending,
                        onClick = textToSpeech,
                    )
                    ReaderPillIconButton(
                        icon = Icons.AutoMirrored.Outlined.ChromeReaderMode,
                        contentDescription = stringResource(R.string.reader_action_layout),
                        isActive = showReaderSettings,
                        onClick = onToggleReaderSettings,
                    )
                    ReaderPillIconButton(
                        icon = Icons.Rounded.TextFormat,
                        contentDescription = stringResource(R.string.reader_action_style),
                        isActive = showReaderUISettings,
                        onClick = onToggleAppearanceSettings,
                    )
                    if (canEdit) {
                        ReaderPillIconButton(
                            icon = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.quick_edit),
                            isActive = false,
                            onClick = onEditClick,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderPillIconButton(
    icon: ImageVector,
    contentDescription: String,
    isActive: Boolean,
    onClick: () -> Unit,
    isPending: Boolean = false,
) {
    val containerColor by animateColorAsState(
        targetValue = if (isActive) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            Color.Transparent
        },
        animationSpec = tween(durationMillis = 180),
        label = "readerPillContainerColor",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isActive) {
            MaterialTheme.colorScheme.onSecondaryContainer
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
        modifier = Modifier
            .width(52.dp)
            .height(44.dp)
            .semantics { this.contentDescription = contentDescription },
    ) {
        Box(contentAlignment = Alignment.Center) {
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
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
