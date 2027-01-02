package com.wxn.reader.presentation.home.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wxn.reader.R

/**
 * Prominent detached circular `+` FAB (74dp diameter) placed inline directly to the right
 * of the floating bottom navigation pill on the Library tab. Morphs to a `primary`-filled
 * circular `✕` button when expanded.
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
            animationSpec = spring(
                dampingRatio = 0.68f,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "fabRotation",
        )
        val containerColor by animateColorAsState(
            targetValue = if (isExpanded) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.tertiaryContainer
            },
            animationSpec = tween(220),
            label = "fabContainerColor",
        )
        val contentColor by animateColorAsState(
            targetValue = if (isExpanded) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onTertiaryContainer
            },
            animationSpec = tween(220),
            label = "fabContentColor",
        )

        val isAmoled = com.wxn.reader.ui.theme.LocalAmoledBlack.current
        Surface(
            onClick = onToggleExpand,
            shape = CircleShape,
            color = containerColor,
            contentColor = contentColor,
            tonalElevation = 0.dp,
            shadowElevation = if (isAmoled) 0.dp else 3.dp,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.18f),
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
 * M3 Expressive FAB menu anchored above the inline Library circular button,
 * rendered as unified capsule pills containing both icon and label inside each pill.
 */
@Composable
fun LibraryFabSpeedDialMenu(
    isExpanded: Boolean,
    onDismiss: () -> Unit,
    onCreateNewFileClick: () -> Unit,
    onImportFileClick: () -> Unit,
    onAddScanDirClick: () -> Unit,
    onOpdsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = isExpanded,
        enter = fadeIn(tween(180)) +
            slideInVertically(
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                initialOffsetY = { it / 2 },
            ) +
            scaleIn(
                animationSpec = spring(
                    dampingRatio = 0.74f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                initialScale = 0.86f,
                transformOrigin = TransformOrigin(1f, 1f),
            ) +
            expandVertically(expandFrom = Alignment.Bottom, clip = false),
        exit = fadeOut(tween(130)) +
            slideOutVertically(tween(130), targetOffsetY = { it / 3 }) +
            scaleOut(tween(130), targetScale = 0.90f, transformOrigin = TransformOrigin(1f, 1f)) +
            shrinkVertically(shrinkTowards = Alignment.Bottom, clip = false),
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LibraryMenuCapsulePill(
                icon = Icons.Rounded.NoteAdd,
                label = stringResource(R.string.fab_new_note),
                subtitle = stringResource(R.string.fab_new_note_desc),
                onClick = {
                    onDismiss()
                    onCreateNewFileClick()
                },
            )
            LibraryMenuCapsulePill(
                icon = Icons.Rounded.UploadFile,
                label = stringResource(R.string.fab_add_books),
                subtitle = stringResource(R.string.fab_add_books_desc),
                onClick = {
                    onDismiss()
                    onImportFileClick()
                },
            )
            LibraryMenuCapsulePill(
                icon = Icons.Rounded.CreateNewFolder,
                label = stringResource(R.string.fab_add_folder),
                subtitle = stringResource(R.string.fab_add_folder_desc),
                onClick = {
                    onDismiss()
                    onAddScanDirClick()
                },
            )
            LibraryMenuCapsulePill(
                icon = Icons.Rounded.CloudDownload,
                label = stringResource(R.string.online_opds_library),
                onClick = {
                    onDismiss()
                    onOpdsClick()
                },
            )
        }
    }
}

@Composable
private fun LibraryMenuCapsulePill(
    icon: ImageVector,
    label: String,
    subtitle: String? = null,
    onClick: () -> Unit,
) {
    val isAmoled = com.wxn.reader.ui.theme.LocalAmoledBlack.current
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        tonalElevation = 0.dp,
        shadowElevation = if (isAmoled) 0.dp else 3.dp,
        modifier = Modifier.heightIn(min = 56.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = if (subtitle != null) 11.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
