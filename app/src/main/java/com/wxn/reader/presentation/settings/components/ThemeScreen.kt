package com.wxn.reader.presentation.settings.components

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.FontDownload
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.wxn.reader.R
import com.wxn.reader.data.model.AppTheme
import com.wxn.reader.data.model.DynamicPaletteStyle
import com.wxn.reader.navigation.LocalNavController
import com.wxn.reader.presentation.settings.viewmodels.ThemeUpdateEvent
import com.wxn.reader.presentation.settings.viewmodels.ThemeViewModel
import com.wxn.reader.presentation.sharedComponents.ExpressiveSubPageScaffold
import com.wxn.reader.presentation.sharedComponents.HomeBackgroundImageDialogHost
import com.wxn.reader.ui.theme.ColorSchemeOption

@Composable
fun ThemeScreen(
    viewModel: ThemeViewModel = hiltViewModel(),
) {
    val navController: NavHostController = LocalNavController.current
    val themePreferences by viewModel.themePreferences.collectAsStateWithLifecycle()
    val expressiveExtras by viewModel.expressiveExtras.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8
        }
    }
    var showBgPickerDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current
    LaunchedEffect(Unit) {
        viewModel.updateEvent.collect { event ->
            val message = messageFor(event, context)
            if (message != null) {
                snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
            }
        }
    }

    ExpressiveSubPageScaffold(
        title = stringResource(R.string.mine_section_appearance_theme),
        onBack = { navController.navigateUp() },
        isScrolled = isScrolled,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { topContentPadding ->
        val prefs = themePreferences ?: return@ExpressiveSubPageScaffold
        val isDarkTheme = when (prefs.appTheme) {
            AppTheme.SYSTEM -> isSystemInDarkTheme()
            AppTheme.LIGHT -> false
            AppTheme.DARK -> true
        }
        val isAmoledActive = isDarkTheme && prefs.amoledBlack
        val coverSeedColor = if (prefs.coverArtSeedEnabled) {
            expressiveExtras.coverArtSeedArgb?.let { Color(it) }
        } else {
            null
        }
        val options = remember { ColorSchemeOption.entries }
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = 16.dp,
                top = topContentPadding + 6.dp,
                end = 16.dp,
                bottom = navBottom + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.theme),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        SegmentedThemeControl(
                            selectedTheme = prefs.appTheme,
                            onThemeSelected = { theme -> viewModel.updateAppThemePreferences(theme) },
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                        // Home Background (moved from Mine ⋮ menu)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ImageSearch,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = stringResource(R.string.home_background_label),
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = if (prefs.homeBackgroundImage.isNotBlank()) {
                                            stringResource(R.string.home_background_custom)
                                        } else {
                                            stringResource(R.string.home_background_default)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (prefs.homeBackgroundImage.isNotBlank()) {
                                    TextButton(onClick = { viewModel.updateHomeBgImage("") }) {
                                        Text(stringResource(R.string.home_background_clear))
                                    }
                                }
                                TextButton(onClick = { showBgPickerDialog = true }) {
                                    Text(stringResource(R.string.select))
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                        // Google Sans Flex UI typography toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FontDownload,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = stringResource(R.string.google_sans_flex_label),
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = stringResource(R.string.google_sans_flex_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Switch(
                                checked = prefs.useGoogleSansFlex,
                                onCheckedChange = { enabled ->
                                    viewModel.updateUseGoogleSansFlex(enabled)
                                },
                                thumbContent = {
                                    Icon(
                                        imageVector = if (prefs.useGoogleSansFlex) Icons.Rounded.Check else Icons.Rounded.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(SwitchDefaults.IconSize),
                                    )
                                },
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                        // App-wide AMOLED Black toggle (#000000 surfaces in dark mode)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Contrast,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = stringResource(R.string.amoled_black_label),
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = stringResource(R.string.amoled_black_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Switch(
                                checked = prefs.amoledBlack,
                                onCheckedChange = { enabled ->
                                    viewModel.updateAmoledBlack(enabled)
                                },
                                thumbContent = {
                                    Icon(
                                        imageVector = if (prefs.amoledBlack) Icons.Rounded.Check else Icons.Rounded.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(SwitchDefaults.IconSize),
                                    )
                                },
                            )
                        }

                        AnimatedVisibility(visible = prefs.colorScheme == ColorSchemeOption.DYNAMIC) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Palette,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.dynamic_palette_style_label),
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }

                                @OptIn(ExperimentalLayoutApi::class)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    DynamicPaletteStyle.entries.forEach { style ->
                                        val selected = prefs.paletteStyle == style
                                        val corner by animateDpAsState(
                                            targetValue = if (selected) 12.dp else 50.dp,
                                            animationSpec = spring(
                                                dampingRatio = 0.78f,
                                                stiffness = Spring.StiffnessMediumLow,
                                            ),
                                            label = "paletteStyleCorner",
                                        )
                                        Surface(
                                            onClick = { viewModel.updatePaletteStyle(style) },
                                            shape = RoundedCornerShape(corner),
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            },
                                            contentColor = if (selected) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                if (selected) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                }
                                                Text(
                                                    text = style.label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = stringResource(R.string.cover_art_seed_label),
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium,
                                            )
                                            Text(
                                                text = stringResource(R.string.cover_art_seed_desc),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = prefs.coverArtSeedEnabled,
                                        onCheckedChange = { enabled ->
                                            viewModel.updateCoverArtSeedEnabled(enabled)
                                        },
                                        thumbContent = {
                                            Icon(
                                                imageVector = if (prefs.coverArtSeedEnabled) Icons.Rounded.Check else Icons.Rounded.Close,
                                                contentDescription = null,
                                                modifier = Modifier.size(SwitchDefaults.IconSize),
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.color_scheme),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                )
            }

            items(options) { option ->
                ColorSchemePreviewCard(
                    name = stringResource(option.displayNameRes),
                    colorScheme = option.resolve(
                        isDark = isDarkTheme,
                        context = context,
                        paletteStyle = prefs.paletteStyle,
                        isAmoled = isAmoledActive,
                        customSeedColor = if (option == ColorSchemeOption.DYNAMIC) coverSeedColor else null,
                    ),
                    isSelected = prefs.colorScheme == option,
                    onSelect = {
                        viewModel.updateColorSchemePreferences(option)
                    },
                )
            }
        }
    }

    HomeBackgroundImageDialogHost(
        showDialog = showBgPickerDialog,
        onDismiss = { showBgPickerDialog = false },
        onImageSelected = { path ->
            viewModel.updateHomeBgImage(path)
        },
    )
}

private fun messageFor(event: ThemeUpdateEvent, context: Context): String? = when (event) {
    is ThemeUpdateEvent.ThemeUpdated -> context.getString(R.string.theme_updated)
    is ThemeUpdateEvent.ColorSchemeUpdated -> context.getString(
        R.string.color_scheme_updated,
        context.getString(event.colorScheme.displayNameRes),
    )
    is ThemeUpdateEvent.AppThemeUpdated -> context.getString(
        R.string.app_theme_updated,
        context.getString(event.appTheme.displayNameRes),
    )
    is ThemeUpdateEvent.ColorSchemeUpdateFailed -> context.getString(R.string.theme_update_failed)
}

@Composable
fun ColorSchemePreviewCard(
    name: String,
    colorScheme: ColorScheme?,
    isSelected: Boolean,
    onSelect: () -> Unit,
) {
    val cardCorner by animateDpAsState(
        targetValue = if (isSelected) 16.dp else 26.dp,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "schemeCardCorner",
    )
    val cardShape = RoundedCornerShape(cardCorner)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isSelected) 2.dp else 0.dp,
                color = if (isSelected) colorScheme?.primary
                    ?: MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = cardShape,
            ),
        shape = cardShape,
        colors = CardDefaults.cardColors(
            containerColor = colorScheme?.surfaceContainer ?: MaterialTheme.colorScheme.surfaceContainer,
        ),
        onClick = onSelect,
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (isSelected) 4.dp else 1.dp,
        ),
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    color = colorScheme?.onSurface ?: MaterialTheme.colorScheme.onSurface,
                )
                if (isSelected) {
                    Surface(
                        shape = CircleShape,
                        color = colorScheme?.primary ?: MaterialTheme.colorScheme.primary,
                        contentColor = colorScheme?.onPrimary ?: MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            ColorPreviewRow(colorScheme)
            Spacer(modifier = Modifier.height(16.dp))
            ColorPreviewPalette(colorScheme)
        }
    }
}

@Composable
fun ColorPreviewRow(colorScheme: ColorScheme?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        ColorPreviewBox(colorScheme?.primary ?: MaterialTheme.colorScheme.primary, "Primary")
        ColorPreviewBox(colorScheme?.secondary ?: MaterialTheme.colorScheme.secondary, "Secondary")
        ColorPreviewBox(colorScheme?.tertiary ?: MaterialTheme.colorScheme.tertiary, "Tertiary")
    }
}

@Composable
fun ColorPreviewPalette(colorScheme: ColorScheme?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp)
            .clip(RoundedCornerShape(12.dp)),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(colorScheme?.primary ?: MaterialTheme.colorScheme.primary),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(colorScheme?.secondary ?: MaterialTheme.colorScheme.secondary),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(colorScheme?.tertiary ?: MaterialTheme.colorScheme.tertiary),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(colorScheme?.background ?: MaterialTheme.colorScheme.background),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(colorScheme?.surface ?: MaterialTheme.colorScheme.surface),
        )
    }
}

@Composable
fun ColorPreviewBox(color: Color, label: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(color),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
        )
    }
}
