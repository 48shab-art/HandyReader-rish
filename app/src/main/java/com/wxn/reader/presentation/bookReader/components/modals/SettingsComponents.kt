package com.wxn.reader.presentation.bookReader.components.modals

import android.content.Context
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.PhotoSizeSelectActual
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.rememberAsyncImagePainter
import com.wxn.base.bean.DownloadFileType
import com.wxn.base.util.PathUtil
import com.wxn.reader.R
import com.wxn.reader.navigation.LocalNavController
import com.wxn.reader.navigation.Screens
import com.wxn.reader.ui.theme.LocalAmoledBlack
import com.wxn.reader.ui.theme.visibleIn

enum class ReadUiEditType {
    ColorType_TEXT,
    ColorType_BACKGROUND,
    FontType,
    HeadingFontType
}

@Composable
fun ReadBgSelectionDialog(
    context: Context,
    onDismiss: () -> Unit,
    onSelect: (type: Int) -> Unit = {},
) {
    AlertDialog(
        onDismissRequest = {
            onDismiss()
        },
        title = {
            Text(stringResource(R.string.change_reading_background))
        },
        text = {
            Column() {
                Button(
                    onClick = {
                        onSelect(1)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.select_from_online))
                }
                Button(
                    onClick = {
                        onSelect(2)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.select_from_gallery))
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            Button(
                onClick = {
                    onDismiss()
                }
            ) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
fun FontImportModeDialog(
    onDismiss: () -> Unit,
    onSelectFile: () -> Unit,
    onSelectDirectory: () -> Unit,
) {
   val navController = LocalNavController.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.import_font_dialog_title))
        },
        text = {
            Column {
                Button(
                    onClick = {
                        onSelectFile()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.import_font_file))
                }
                Button(
                    onClick = {
                        onSelectDirectory()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.import_font_directory))
                }
                Button(
                    onClick = {
                        navController.navigate(Screens.FontManagementScreen.route)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.import_font_network))
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            Button(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
fun ColorSection(
    title: String,
    currentColor: Color,
    predefinedColors: List<com.wxn.reader.ui.theme.PredefinedColor>,
    effectiveIsDark: Boolean,
    asBackground: Boolean,
    onColorSelected: (Color) -> Unit,
    onCustomColorClicked: () -> Unit,
) {
    // 按当前模式 + 用途过滤可见色（visibleIn 四象限：背景色明暗==模式，文本色明暗!=模式）
    val visibleColors = predefinedColors.filter {
        it.visibleIn(modeIsDark = effectiveIsDark, asBackground = asBackground)
    }
    // 色名反查：在可见色中按色值匹配，取 nameRes（响应式 stringResource，切语言刷新）
    val matchedNameRes = visibleColors.firstOrNull { it.value == currentColor }?.nameRes
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = matchedNameRes?.let { stringResource(it) } ?: "",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
    Spacer(modifier = Modifier.height(8.dp))
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        visibleColors.forEach { pc ->
            item {
                ColorBox(
                    color = pc.value,
                    isSelected = pc.value == currentColor,
                    onClick = { onColorSelected(pc.value) }
                )
            }
        }
        item {
            // 自定义色：当前色不在任何可见预设中时选中
            ColorBox(
                color = currentColor,
                isSelected = visibleColors.none { it.value == currentColor },
                onClick = onCustomColorClicked,
                isCustomColor = true
            )
        }
    }
}

/**
 * Reusable M3 1.5.0 Connected ButtonGroup with hoisted connected*ButtonShapes(),
 * push-bounce animateWidth(interaction), and AMOLED Black #000000 parity.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> ConnectedOptionButtonGroup(
    options: List<T>,
    selectedOption: T,
    labelProvider: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    leadingIconProvider: ((T) -> ImageVector?)? = null,
    showSelectedCheck: Boolean = true,
    enabledProvider: (T) -> Boolean = { true },
    horizontalPadding: Dp = 0.dp,
) {
    if (options.isEmpty()) return
    val isAmoled = LocalAmoledBlack.current || MaterialTheme.colorScheme.background == Color.Black
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val unselectedContainer = when {
        isAmoled -> Color(0xFF141418)
        isLight -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val interactions = remember(options.size) { List(options.size) { MutableInteractionSource() } }
    // CRITICAL M3 1.5.0 guard: hoist ALL @Composable connected*ButtonShapes() calls ABOVE ButtonGroup { ... }
    val leadingShapes = ButtonGroupDefaults.connectedLeadingButtonShapes()
    val middleShapes = ButtonGroupDefaults.connectedMiddleButtonShapes()
    val trailingShapes = ButtonGroupDefaults.connectedTrailingButtonShapes()
    val buttonColors = ToggleButtonDefaults.colors(
        containerColor = unselectedContainer,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        checkedContainerColor = MaterialTheme.colorScheme.primary,
        checkedContentColor = MaterialTheme.colorScheme.onPrimary,
    )

    ButtonGroup(
        overflowIndicator = {},
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding),
    ) {
        options.forEachIndexed { index, option ->
            val selected = option == selectedOption
            val enabled = enabledProvider(option)
            val interaction = interactions[index]
            val shapes = when {
                options.size == 1 -> leadingShapes
                index == 0 -> leadingShapes
                index == options.lastIndex -> trailingShapes
                else -> middleShapes
            }
            val leadingIcon = leadingIconProvider?.invoke(option)
            customItem(
                buttonGroupContent = {
                    val labelText = labelProvider(option)
                    ToggleButton(
                        checked = selected,
                        onCheckedChange = { if (enabled) onSelect(option) },
                        enabled = enabled,
                        interactionSource = interaction,
                        shapes = shapes,
                        colors = buttonColors,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .animateWidth(interaction),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                        ) {
                            if (selected && showSelectedCheck) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                            } else if (leadingIcon != null) {
                                Icon(
                                    imageVector = leadingIcon,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                            Text(
                                text = labelText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                menuContent = {},
            )
        }
    }
}

@Composable
private fun ColorBox(
    color: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    isCustomColor: Boolean = false
) {
    val borderColor = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    }
    val iconTint = if (color.luminance() < 0.5f) Color.White else Color.Black
    val shape = CircleShape
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(shape)
            .border(
                width = if (isSelected) 2.5.dp else 1.dp,
                color = borderColor,
                shape = shape
            )
            .padding(if (isSelected) 3.dp else 0.dp)
            .clip(shape)
            .background(color)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (isCustomColor) {
            Icon(
                imageVector = Icons.Default.ColorLens,
                contentDescription = "Custom Color Picker",
                tint = iconTint
            )
        } else if (isSelected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun ImageBox(
    image: String,
    isSelected: Boolean,
    isCustomImage: Boolean = false,
    onClick: (String) -> Unit,
) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .size(50.dp)
            .clip(shape = RoundedCornerShape(40.dp))
            .border(
                width = 2.dp,
                color = if (isSelected) {
                    Color(0xFFFFF8DC)
                } else {
                    Color.Transparent
                },
                shape = RoundedCornerShape(40.dp)
            )
            .background(Color(0xFF575757))
            .clickable(onClick = {
                onClick.invoke(image)
            }),
        contentAlignment = Alignment.Center
    ) {
        Image(
            if (isCustomImage) {
                if (image.startsWith("/")) {
                    rememberAsyncImagePainter(image)
                } else {
                    rememberAsyncImagePainter(PathUtil.getDownloadFilePath(context, DownloadFileType.BG_IMAGE, image, image))
                }
            } else {
                when (image) {
                    else -> painterResource(com.wxn.bookread.R.drawable.ic_bg_none)
                }
            },
            contentDescription = image,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(40.dp)),
            contentScale = ContentScale.FillBounds
        )

        if (isCustomImage) {
            Icon(
                imageVector = Icons.Default.PhotoSizeSelectActual,
                contentDescription = "Custom Image Picker",
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
