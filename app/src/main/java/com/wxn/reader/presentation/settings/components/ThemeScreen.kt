package com.wxn.reader.presentation.settings.components

import android.content.Context
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.FontDownload
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.wxn.reader.R
import com.wxn.reader.data.model.AppTheme
import com.wxn.reader.data.model.DynamicPaletteStyle
import com.wxn.reader.data.model.NavBarStylePref
import com.wxn.reader.data.source.local.AppPreferencesUtil
import com.wxn.reader.navigation.BookOpenAnimationSpeed
import com.wxn.reader.navigation.BookOpenAnimationStyle
import com.wxn.reader.navigation.BookTransitionState
import com.wxn.reader.navigation.LocalNavController
import com.wxn.reader.presentation.settings.viewmodels.ThemeUpdateEvent
import com.wxn.reader.presentation.settings.viewmodels.ThemeViewModel
import com.wxn.reader.presentation.sharedComponents.ExpressiveSubPageScaffold
import com.wxn.reader.presentation.sharedComponents.HomeBackgroundImageDialogHost
import com.wxn.reader.ui.theme.ColorSchemeOption
import com.wxn.reader.ui.theme.LocalAmoledBlack
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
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
    var showPresetSheet by remember { mutableStateOf(false) }
    var showCustomizeHomeSheet by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val appPrefsUtil = remember(context) { AppPreferencesUtil(context.applicationContext) }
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
        val uniqueOptions = remember {
            ColorSchemeOption.entries
                .distinctBy { it.persistedKey }
                .distinctBy { it.displayNameRes }
        }
        val activeScheme = remember(
            prefs.colorScheme,
            isDarkTheme,
            prefs.paletteStyle,
            isAmoledActive,
            coverSeedColor,
            context,
        ) {
            prefs.colorScheme.resolve(
                isDark = isDarkTheme,
                context = context,
                paletteStyle = prefs.paletteStyle,
                isAmoled = isAmoledActive,
                customSeedColor = if (prefs.colorScheme == ColorSchemeOption.DYNAMIC) coverSeedColor else null,
            )
        }
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val stackColor = if (isAmoledActive) Color(0xFF101014) else MaterialTheme.colorScheme.surfaceContainerLow

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = 16.dp,
                top = topContentPadding + 6.dp,
                end = 16.dp,
                bottom = navBottom + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // 1. Pixel Music–style Live Preview Stage
            item(key = "appearance_live_stage") {
                LiveAppearancePreviewStage(
                    previewScheme = activeScheme,
                    isAmoled = isAmoledActive,
                    isCompactNav = expressiveExtras.navBarStyle == NavBarStylePref.COMPACT,
                    showRecentlyRead = expressiveExtras.showHomeRecentlyRead,
                    showReadingHabits = expressiveExtras.showHomeReadingHabits,
                    showGreeting = expressiveExtras.showHomeGreeting,
                )
            }

            // 2. Layout & Home segmented stack
            item(key = "appearance_home_nav") {
                val visibleCount = (if (expressiveExtras.showHomeRecentlyRead) 1 else 0) +
                    (if (expressiveExtras.showHomeReadingHabits) 1 else 0)
                val greetingState = if (expressiveExtras.showHomeGreeting) "Greeting on" else "Greeting off"
                val homeSummaryPill = "$visibleCount of 2 sections · $greetingState"

                AppearanceSection(title = "Layout & Home") {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Surface(
                            onClick = { showCustomizeHomeSheet = true },
                            shape = segmentedShape(0, 4),
                            color = stackColor,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            border = null,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 64.dp)
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MonochromeIconBadge(Icons.Outlined.DashboardCustomize)
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "Customize Home",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Toggle sections and optional greeting",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    AppearanceValuePill(text = homeSummaryPill)
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Surface(
                            shape = segmentedShape(1, 4),
                            color = stackColor,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            border = null,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "NavBar Style",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                ConnectedChoiceButtonGroup(
                                    options = NavBarStylePref.entries,
                                    selectedOption = expressiveExtras.navBarStyle,
                                    labelProvider = { it.label },
                                    showSelectedCheck = true,
                                    onSelect = { viewModel.updateNavBarStyle(it) },
                                )
                            }
                        }

                        val selectedBookAnim = BookTransitionState.animationStyle
                        Surface(
                            shape = segmentedShape(2, 4),
                            color = stackColor,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            border = null,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Book Open Animation",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = when (selectedBookAnim) {
                                            BookOpenAnimationStyle.ORIGIN_ZOOM -> "Solid rounded card zoom"
                                            BookOpenAnimationStyle.APPLE_BOOKS_HINGE -> "3D hardcover hinge"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                ConnectedChoiceButtonGroup(
                                    options = BookOpenAnimationStyle.entries,
                                    selectedOption = selectedBookAnim,
                                    labelProvider = { style ->
                                        when (style) {
                                            BookOpenAnimationStyle.ORIGIN_ZOOM -> "OriginOS Zoom"
                                            BookOpenAnimationStyle.APPLE_BOOKS_HINGE -> "Apple Books"
                                        }
                                    },
                                    showSelectedCheck = true,
                                    onSelect = { style ->
                                        BookTransitionState.animationStyle = style
                                        coroutineScope.launch {
                                            appPrefsUtil.updateBookOpenAnimationStyle(style.key)
                                        }
                                    },
                                )
                            }
                        }

                        val selectedBookSpeed = BookTransitionState.animationSpeed
                        Surface(
                            shape = segmentedShape(3, 4),
                            color = stackColor,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            border = null,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Book Animation Speed",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "${selectedBookSpeed.label} · ~${selectedBookSpeed.openMs}ms open / ~${selectedBookSpeed.closeMs}ms close",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                ConnectedChoiceButtonGroup(
                                    options = BookOpenAnimationSpeed.entries,
                                    selectedOption = selectedBookSpeed,
                                    labelProvider = { it.label },
                                    showSelectedCheck = false,
                                    onSelect = { speed ->
                                        BookTransitionState.animationSpeed = speed
                                        coroutineScope.launch {
                                            appPrefsUtil.updateBookOpenAnimationSpeed(speed.key)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // 3. Theme & Palette segmented stack
            item(key = "appearance_theme_palette") {
                val isDynamic = prefs.colorScheme == ColorSchemeOption.DYNAMIC
                AppearanceSection(title = "Theme & Palette") {
                    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        // Theme mode (System | Light | Dark)
                        Surface(
                            shape = segmentedShape(0, 4),
                            color = stackColor,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            border = null,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.theme),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                SegmentedThemeControl(
                                    selectedTheme = prefs.appTheme,
                                    onThemeSelected = { theme -> viewModel.updateAppThemePreferences(theme) },
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        // Inline Theme Preset Swatch Row
                        Surface(
                            onClick = { showPresetSheet = true },
                            shape = segmentedShape(1, 4),
                            color = stackColor,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            border = null,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 64.dp)
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MonochromeIconBadge(Icons.Outlined.Palette)
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Text(
                                        text = "Theme Preset",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        AppearanceValuePill(
                                            text = stringResource(prefs.colorScheme.displayNameRes),
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            SwatchDot(activeScheme.primary)
                                            SwatchDot(activeScheme.secondary)
                                            SwatchDot(activeScheme.tertiary)
                                        }
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        // Dynamic Palette Style + Cover Art Seed (only when Dynamic preset selected)
                        androidx.compose.animation.AnimatedVisibility(
                            visible = isDynamic,
                            enter = fadeIn() + expandVertically(clip = false),
                            exit = fadeOut() + shrinkVertically(clip = false),
                        ) {
                            Column {
                                Spacer(modifier = Modifier.height(2.dp))
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = stackColor,
                                    tonalElevation = 0.dp,
                                    shadowElevation = 0.dp,
                                    border = null,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.dynamic_palette_style_label),
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        ConnectedChoiceButtonGroup(
                                            options = DynamicPaletteStyle.entries,
                                            selectedOption = prefs.paletteStyle,
                                            labelProvider = { it.label },
                                            showSelectedCheck = false,
                                            onSelect = { viewModel.updatePaletteStyle(it) },
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(2.dp))
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = stackColor,
                                    tonalElevation = 0.dp,
                                    shadowElevation = 0.dp,
                                    border = null,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    AppearanceSwitchRow(
                                        title = stringResource(R.string.cover_art_seed_label),
                                        subtitle = stringResource(R.string.cover_art_seed_desc),
                                        icon = Icons.Outlined.AutoAwesome,
                                        checked = prefs.coverArtSeedEnabled,
                                        onCheckedChange = { viewModel.updateCoverArtSeedEnabled(it) },
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        // AMOLED Black toggle
                        Surface(
                            shape = segmentedShape(3, 4),
                            color = stackColor,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            border = null,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            AppearanceSwitchRow(
                                title = stringResource(R.string.amoled_black_label),
                                subtitle = stringResource(R.string.amoled_black_desc),
                                icon = Icons.Outlined.Contrast,
                                checked = prefs.amoledBlack,
                                onCheckedChange = { viewModel.updateAmoledBlack(it) },
                            )
                        }
                    }
                }
            }

            // 4. Typography & Background segmented stack
            item(key = "appearance_type_bg") {
                AppearanceSection(title = "Typography & Background") {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Surface(
                            shape = segmentedShape(0, 2),
                            color = stackColor,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            border = null,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            AppearanceSwitchRow(
                                title = stringResource(R.string.google_sans_flex_label),
                                subtitle = stringResource(R.string.google_sans_flex_desc),
                                icon = Icons.Outlined.FontDownload,
                                checked = prefs.useGoogleSansFlex,
                                onCheckedChange = { viewModel.updateUseGoogleSansFlex(it) },
                            )
                        }

                        Surface(
                            onClick = { showBgPickerDialog = true },
                            shape = segmentedShape(1, 2),
                            color = stackColor,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            border = null,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 64.dp)
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MonochromeIconBadge(Icons.Outlined.ImageSearch)
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.home_background_label),
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    AppearanceValuePill(
                                        text = if (prefs.homeBackgroundImage.isNotBlank()) {
                                            stringResource(R.string.home_background_custom)
                                        } else {
                                            stringResource(R.string.home_background_default)
                                        },
                                    )
                                }
                                if (prefs.homeBackgroundImage.isNotBlank()) {
                                    TextButton(onClick = { viewModel.updateHomeBgImage("") }) {
                                        Text(stringResource(R.string.home_background_clear))
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Theme Preset ModalBottomSheet
        if (showPresetSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showPresetSheet = false },
                sheetState = sheetState,
                containerColor = if (isAmoledActive) Color(0xFF0A0A0C) else MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                tonalElevation = 0.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp),
                ) {
                    Text(
                        text = "Theme Preset",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                    )
                    Text(
                        text = "Choose a curated tonal palette or follow your wallpaper",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 12.dp),
                    )
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 460.dp),
                    ) {
                        items(
                            items = uniqueOptions,
                            key = { it.persistedKey },
                        ) { option ->
                            val resolved = remember(
                                option,
                                isDarkTheme,
                                prefs.paletteStyle,
                                isAmoledActive,
                                coverSeedColor,
                                context,
                            ) {
                                option.resolve(
                                    isDark = isDarkTheme,
                                    context = context,
                                    paletteStyle = prefs.paletteStyle,
                                    isAmoled = isAmoledActive,
                                    customSeedColor = if (option == ColorSchemeOption.DYNAMIC) coverSeedColor else null,
                                )
                            }
                            ColorSchemeSheetCard(
                                name = stringResource(option.displayNameRes),
                                colorScheme = resolved,
                                isSelected = prefs.colorScheme == option,
                                isAmoled = isAmoledActive,
                                onSelect = {
                                    viewModel.updateColorSchemePreferences(option)
                                    showPresetSheet = false
                                },
                            )
                        }
                    }
                }
            }
        }

        // Customize Home ModalBottomSheet
        if (showCustomizeHomeSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            val sheetStackColor = if (isAmoledActive) Color(0xFF141418) else MaterialTheme.colorScheme.surfaceContainer
            ModalBottomSheet(
                onDismissRequest = { showCustomizeHomeSheet = false },
                sheetState = sheetState,
                containerColor = if (isAmoledActive) Color(0xFF0A0A0C) else MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                tonalElevation = 0.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Customize Home",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Choose which sections appear on your Home tab",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Surface(
                            shape = segmentedShape(0, 3),
                            color = sheetStackColor,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            border = null,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            AppearanceSwitchRow(
                                title = "Recently Read",
                                subtitle = "Horizontal shelf of books you opened recently",
                                icon = Icons.Outlined.MenuBook,
                                checked = expressiveExtras.showHomeRecentlyRead,
                                onCheckedChange = { viewModel.updateShowHomeRecentlyRead(it) },
                            )
                        }
                        Surface(
                            shape = segmentedShape(1, 3),
                            color = sheetStackColor,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            border = null,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            AppearanceSwitchRow(
                                title = "Reading Habits",
                                subtitle = "Yearly heatmap and streak activity card",
                                icon = Icons.Outlined.QueryStats,
                                checked = expressiveExtras.showHomeReadingHabits,
                                onCheckedChange = { viewModel.updateShowHomeReadingHabits(it) },
                            )
                        }
                        Surface(
                            shape = segmentedShape(2, 3),
                            color = sheetStackColor,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            border = null,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            AppearanceSwitchRow(
                                title = "Time-of-Day Greeting",
                                subtitle = "Show Good morning / evening above Home",
                                icon = Icons.Outlined.Schedule,
                                checked = expressiveExtras.showHomeGreeting,
                                onCheckedChange = { viewModel.updateShowHomeGreeting(it) },
                            )
                        }
                    }
                }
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

@Composable
private fun LiveAppearancePreviewStage(
    previewScheme: ColorScheme,
    isAmoled: Boolean,
    isCompactNav: Boolean,
    showRecentlyRead: Boolean,
    showReadingHabits: Boolean,
    showGreeting: Boolean,
) {
    val stageBg = if (isAmoled) {
        Color(0xFF101014)
    } else {
        previewScheme.surfaceContainerLow
    }
    val gradientTop = previewScheme.primaryContainer.copy(alpha = if (isAmoled) 0.24f else 0.45f)
    val isLight = previewScheme.surface.luminance() > 0.5f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(gradientTop, stageBg),
                ),
            )
            .padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        MaterialTheme(colorScheme = previewScheme) {
            // Miniature live HandyReader phone frame
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = previewScheme.background,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                border = null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Mini status bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(26.dp)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(previewScheme.onSurfaceVariant.copy(alpha = 0.35f)),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            repeat(3) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(previewScheme.onSurfaceVariant.copy(alpha = 0.35f)),
                                )
                            }
                        }
                    }

                    // Mini header
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        if (showGreeting) {
                            Text(
                                text = "Good evening",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = previewScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.home),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = previewScheme.onBackground,
                                maxLines = 1,
                            )
                            Surface(
                                shape = CircleShape,
                                color = previewScheme.surfaceContainerHigh,
                                modifier = Modifier.size(22.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.QueryStats,
                                        contentDescription = null,
                                        tint = previewScheme.onSurfaceVariant,
                                        modifier = Modifier.size(12.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Mini Hero Reading Card
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isAmoled) Color(0xFF101014) else previewScheme.surfaceContainerLow,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        border = null,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Mini book cover
                            Box(
                                modifier = Modifier
                                    .width(42.dp)
                                    .height(58.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        brush = Brush.linearGradient(
                                            colors = listOf(previewScheme.primary, previewScheme.tertiary),
                                        ),
                                    ),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.75f)
                                        .height(8.dp)
                                        .clip(CircleShape)
                                        .background(previewScheme.onSurface.copy(alpha = 0.85f)),
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.45f)
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(previewScheme.onSurfaceVariant.copy(alpha = 0.45f)),
                                )
                                // Progress bar
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(previewScheme.surfaceContainerHighest),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.62f)
                                            .fillMaxHeight()
                                            .clip(CircleShape)
                                            .background(previewScheme.primary),
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .width(42.dp)
                                            .height(14.dp)
                                            .clip(CircleShape)
                                            .background(previewScheme.primary),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(34.dp)
                                            .height(14.dp)
                                            .clip(CircleShape)
                                            .background(previewScheme.tertiaryContainer),
                                    )
                                }
                            }
                        }
                    }

                    // Optional mini Recently Read row
                    if (showRecentlyRead) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val accents = listOf(
                                previewScheme.secondaryContainer,
                                previewScheme.primaryContainer,
                                previewScheme.tertiaryContainer,
                                previewScheme.surfaceContainerHigh,
                            )
                            accents.forEach { tint ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(tint),
                                )
                            }
                        }
                    }

                    // Optional mini Reading Habits row
                    if (showReadingHabits) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isAmoled) Color(0xFF101014) else previewScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                repeat(10) { idx ->
                                    val cellColor = when {
                                        idx % 4 == 0 -> previewScheme.primary
                                        idx % 3 == 0 -> previewScheme.primary.copy(alpha = 0.55f)
                                        idx % 2 == 0 -> previewScheme.primaryContainer
                                        else -> previewScheme.surfaceContainerHighest
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(cellColor),
                                    )
                                }
                            }
                        }
                    }

                    // Live NavBar Preview (Expressive Pill vs Compact)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (isAmoled) Color(0xFF17171B) else previewScheme.surfaceContainerHigh,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            border = null,
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = if (isCompactNav) 6.dp else 6.dp,
                                    vertical = if (isCompactNav) 5.dp else 5.dp,
                                ),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isLight) previewScheme.primary else previewScheme.primaryContainer,
                                    contentColor = if (isLight) previewScheme.onPrimary else previewScheme.onPrimaryContainer,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(
                                            horizontal = if (isCompactNav) 10.dp else 9.dp,
                                            vertical = 5.dp,
                                        ),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Home,
                                            contentDescription = null,
                                            modifier = Modifier.size(13.dp),
                                        )
                                        if (!isCompactNav) {
                                            Text(
                                                text = stringResource(R.string.home),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                    contentDescription = null,
                                    tint = previewScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .padding(horizontal = if (isCompactNav) 10.dp else 7.dp)
                                        .size(13.dp),
                                )
                                Icon(
                                    imageVector = Icons.Outlined.Person,
                                    contentDescription = null,
                                    tint = previewScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .padding(horizontal = if (isCompactNav) 10.dp else 7.dp)
                                        .size(13.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppearanceSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        content()
    }
}

@Composable
private fun MonochromeIconBadge(icon: ImageVector) {
    val isAmoled = LocalAmoledBlack.current
    Surface(
        shape = CircleShape,
        color = if (isAmoled) Color(0xFF1F1F24) else MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = null,
        modifier = Modifier.size(40.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun AppearanceValuePill(text: String) {
    val isAmoled = LocalAmoledBlack.current
    Surface(
        shape = CircleShape,
        color = if (isAmoled) Color(0xFF1F1F24) else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = null,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun SwatchDot(color: Color) {
    Box(
        modifier = Modifier
            .size(14.dp)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
private fun AppearanceSwitchRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MonochromeIconBadge(icon)
        Spacer(modifier = Modifier.width(14.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            thumbContent = {
                Icon(
                    imageVector = if (checked) Icons.Rounded.Check else Icons.Rounded.Close,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                )
            },
        )
    }
}

@Composable
private fun ColorSchemeSheetCard(
    name: String,
    colorScheme: ColorScheme,
    isSelected: Boolean,
    isAmoled: Boolean,
    onSelect: () -> Unit,
) {
    val cardColor = when {
        isSelected -> colorScheme.primaryContainer.copy(alpha = if (isAmoled) 0.35f else 0.65f)
        isAmoled -> Color(0xFF141418)
        else -> colorScheme.surfaceContainer
    }
    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(22.dp),
        color = cardColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SwatchDot(colorScheme.primary)
                        SwatchDot(colorScheme.secondary)
                        SwatchDot(colorScheme.tertiary)
                    }
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (isSelected) {
                    Surface(
                        shape = CircleShape,
                        color = colorScheme.primary,
                        contentColor = colorScheme.onPrimary,
                        modifier = Modifier.size(24.dp),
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(CircleShape),
            ) {
                Box(modifier = Modifier.weight(1f).fillMaxHeight().background(colorScheme.primary))
                Box(modifier = Modifier.weight(1f).fillMaxHeight().background(colorScheme.secondary))
                Box(modifier = Modifier.weight(1f).fillMaxHeight().background(colorScheme.tertiary))
                Box(modifier = Modifier.weight(1f).fillMaxHeight().background(colorScheme.surfaceContainerHigh))
                Box(modifier = Modifier.weight(1f).fillMaxHeight().background(colorScheme.background))
            }
        }
    }
}

private fun segmentedShape(index: Int, count: Int): RoundedCornerShape {
    if (count <= 1) return RoundedCornerShape(24.dp)
    val outer = 24.dp
    val inner = 4.dp
    return when (index) {
        0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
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
