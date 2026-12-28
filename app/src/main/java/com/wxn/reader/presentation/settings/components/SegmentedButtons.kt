package com.wxn.reader.presentation.settings.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wxn.reader.R
import com.wxn.reader.data.model.AppTheme
import com.wxn.reader.ui.theme.LocalAmoledBlack

/**
 * Horizontal M3 Expressive 1.5.0 borderless connected `System | Light | Dark` selector
 * shared between the `Mine` -> `Appearance & Theme` stack and the `ThemeScreen` sub-page.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SegmentedThemeControl(
    selectedTheme: AppTheme,
    onThemeSelected: (AppTheme) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = remember {
        listOf(
            Triple(AppTheme.SYSTEM, Icons.Default.PhoneAndroid, R.string.model_system),
            Triple(AppTheme.LIGHT, Icons.Default.LightMode, R.string.model_light),
            Triple(AppTheme.DARK, Icons.Default.DarkMode, R.string.model_dark),
        )
    }
    ConnectedChoiceButtonGroup(
        options = options,
        selectedOption = options.firstOrNull { it.first == selectedTheme } ?: options.first(),
        labelProvider = { stringResource(it.third) },
        leadingIconProvider = { it.second },
        showSelectedCheck = false,
        onSelect = { onThemeSelected(it.first) },
        modifier = modifier,
    )
}

/**
 * Reusable M3 Expressive 1.5.0 borderless Connected `ButtonGroup` + `ToggleButton`.
 * Hoists all `@Composable` `connected*ButtonShapes()` calls above `ButtonGroup { ... }`
 * to satisfy the Compose compiler inside non-composable `ButtonGroupScope`.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> ConnectedChoiceButtonGroup(
    options: List<T>,
    selectedOption: T,
    labelProvider: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    leadingIconProvider: ((T) -> ImageVector?)? = null,
    showSelectedCheck: Boolean = true,
    unselectedContainerColor: Color? = null,
) {
    if (options.isEmpty()) return
    val isAmoled = LocalAmoledBlack.current
    val resolvedUnselected = unselectedContainerColor ?: if (isAmoled) {
        Color(0xFF17171B)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val interactions = remember(options.size) { List(options.size) { MutableInteractionSource() } }
    // CRITICAL M3 1.5.0 guard: hoist connected*ButtonShapes() outside ButtonGroup { ... }
    val leadingShapes = ButtonGroupDefaults.connectedLeadingButtonShapes()
    val middleShapes = ButtonGroupDefaults.connectedMiddleButtonShapes()
    val trailingShapes = ButtonGroupDefaults.connectedTrailingButtonShapes()
    val buttonColors = ToggleButtonDefaults.colors(
        containerColor = resolvedUnselected,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        checkedContainerColor = MaterialTheme.colorScheme.primary,
        checkedContentColor = MaterialTheme.colorScheme.onPrimary,
    )

    ButtonGroup(
        overflowIndicator = {},
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        modifier = modifier.fillMaxWidth(),
    ) {
        options.forEachIndexed { index, option ->
            val isSelected = option == selectedOption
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
                    val label = labelProvider(option)
                    ToggleButton(
                        checked = isSelected,
                        onCheckedChange = { onSelect(option) },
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
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            if (leadingIcon != null) {
                                Icon(
                                    imageVector = leadingIcon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            } else if (isSelected && showSelectedCheck) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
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
