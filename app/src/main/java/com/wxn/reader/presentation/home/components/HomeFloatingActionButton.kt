package com.wxn.reader.presentation.home.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.wxn.reader.R

/**
 * Prominent detached circular `+` FAB (74dp diameter, bold `+` icon) placed inline
 * directly to the right of the floating bottom navigation pill on the Library tab.
 */
@Composable
fun LibraryInlineAddFab(
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    showHighlight: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val isLightTheme = MaterialTheme.colorScheme.surface.luminance() > 0.5f

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val fadeAlpha by animateFloatAsState(
            targetValue = if (showHighlight) 1f else 0f,
            animationSpec = tween(600, easing = FastOutSlowInEasing),
            label = "highlightFade",
        )

        if (showHighlight || fadeAlpha > 0.01f) {
            val infiniteTransition = rememberInfiniteTransition(label = "fabHighlight")
            val pulseAlpha by infiniteTransition.animateFloat(
                initialValue = 0.2f,
                targetValue = 0.6f,
                animationSpec = infiniteRepeatable(
                    animation = tween(800),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "pulseAlpha",
            )
            val pulseScale by infiniteTransition.animateFloat(
                initialValue = 1.12f,
                targetValue = 1.38f,
                animationSpec = infiniteRepeatable(
                    animation = tween(800),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "pulseScale",
            )
            Box(
                modifier = Modifier
                    .size(74.dp)
                    .graphicsLayer {
                        alpha = fadeAlpha
                        val scale = if (showHighlight) pulseScale else 1.12f
                        scaleX = scale
                        scaleY = scale
                    }
                    .background(
                        MaterialTheme.colorScheme.primary.copy(
                            alpha = if (showHighlight) pulseAlpha else 0.4f
                        ),
                        CircleShape,
                    ),
            )
        }

        val rotation by animateFloatAsState(
            targetValue = if (isExpanded) 45f else 0f,
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
            label = "fabRotation",
        )

        Surface(
            onClick = onToggleExpand,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            tonalElevation = 4.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(
                    alpha = if (isLightTheme) 0.45f else 0.28f
                ),
            ),
            modifier = Modifier.size(74.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.content_desc_fab_expand),
                    modifier = Modifier
                        .size(34.dp)
                        .graphicsLayer(rotationZ = rotation),
                )
            }
        }
    }
}

/**
 * Speed-dial menu anchored above the inline Library `+` circular FAB.
 */
@Composable
fun LibraryFabSpeedDialMenu(
    isExpanded: Boolean,
    onDismiss: () -> Unit,
    onImportFileClick: () -> Unit,
    onAddScanDirClick: () -> Unit,
    onOpdsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = isExpanded,
        enter = fadeIn(tween(180)) + expandVertically(expandFrom = Alignment.Bottom),
        exit = fadeOut(tween(140)) + shrinkVertically(shrinkTowards = Alignment.Bottom),
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.End,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(16.dp),
                    onClick = {
                        onDismiss()
                        onImportFileClick()
                    },
                ) {
                    Text(stringResource(R.string.import_file))
                }
                Spacer(modifier = Modifier.width(12.dp))
                SmallFloatingActionButton(
                    shape = CircleShape,
                    onClick = {
                        onDismiss()
                        onImportFileClick()
                    },
                ) {
                    Icon(
                        Icons.Outlined.FileOpen,
                        contentDescription = stringResource(R.string.content_desc_import_file),
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(16.dp),
                    onClick = {
                        onDismiss()
                        onAddScanDirClick()
                    },
                ) {
                    Text(stringResource(R.string.add_scan_directory))
                }
                Spacer(modifier = Modifier.width(12.dp))
                SmallFloatingActionButton(
                    shape = CircleShape,
                    onClick = {
                        onDismiss()
                        onAddScanDirClick()
                    },
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.content_desc_add_scan_dir),
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(16.dp),
                    onClick = {
                        onDismiss()
                        onOpdsClick()
                    },
                ) {
                    Text(stringResource(R.string.online_opds_library))
                }
                Spacer(modifier = Modifier.width(12.dp))
                SmallFloatingActionButton(
                    shape = CircleShape,
                    onClick = {
                        onDismiss()
                        onOpdsClick()
                    },
                ) {
                    Icon(
                        Icons.Outlined.Public,
                        contentDescription = stringResource(R.string.content_desc_opds_library),
                    )
                }
            }
        }
    }
}
