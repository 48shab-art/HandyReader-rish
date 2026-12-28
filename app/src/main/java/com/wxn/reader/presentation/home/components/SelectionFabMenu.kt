package com.wxn.reader.presentation.home.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wxn.reader.R
import com.wxn.reader.ui.theme.LocalAmoledBlack

@Composable
fun SelectionFabMenu(
    isExpanded: Boolean,
    onExpandChange: (Boolean) -> Unit,
    allFavorited: Boolean,
    canEdit: Boolean,
    onEditBook: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoveToShelf: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onClose: () -> Unit
) {
    val isAmoled = LocalAmoledBlack.current

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
    ) {
        androidx.compose.animation.AnimatedVisibility(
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
        ) {
            Column(
                modifier = Modifier.padding(bottom = 14.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (canEdit) {
                    SelectionMenuCapsulePill(
                        icon = Icons.Rounded.Edit,
                        label = stringResource(R.string.edit),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        isAmoled = isAmoled,
                        onClick = {
                            onExpandChange(false)
                            onEditBook()
                        },
                    )
                }
                SelectionMenuCapsulePill(
                    icon = if (allFavorited) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    label = stringResource(R.string.favorite),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    isAmoled = isAmoled,
                    onClick = {
                        onExpandChange(false)
                        onToggleFavorite()
                    },
                )
                SelectionMenuCapsulePill(
                    icon = Icons.Rounded.LibraryAdd,
                    label = stringResource(R.string.cd_add_book_to_shelf),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    isAmoled = isAmoled,
                    onClick = {
                        onExpandChange(false)
                        onMoveToShelf()
                    },
                )
                SelectionMenuCapsulePill(
                    icon = Icons.Rounded.DeleteOutline,
                    label = stringResource(R.string.cd_delete_book),
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    isAmoled = isAmoled,
                    onClick = {
                        onExpandChange(false)
                        onDelete()
                    },
                )
            }
        }

        val rotation by animateFloatAsState(
            targetValue = if (isExpanded) 0f else 90f,
            animationSpec = spring(
                dampingRatio = 0.68f,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "selectionCloseRotation",
        )
        Surface(
            onClick = {
                if (isExpanded) {
                    onClose()
                } else {
                    onExpandChange(true)
                }
            },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            tonalElevation = 0.dp,
            shadowElevation = if (isAmoled) 0.dp else 4.dp,
            modifier = Modifier.size(60.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_exit_selection_mode),
                    modifier = Modifier
                        .size(28.dp)
                        .graphicsLayer(rotationZ = rotation),
                )
            }
        }
    }
}

@Composable
private fun SelectionMenuCapsulePill(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    isAmoled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        tonalElevation = 0.dp,
        shadowElevation = if (isAmoled) 0.dp else 3.dp,
        modifier = Modifier.heightIn(min = 56.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}
