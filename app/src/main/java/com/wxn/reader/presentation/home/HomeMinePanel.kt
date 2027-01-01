package com.wxn.reader.presentation.home

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.FileDownloadDone
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.FontDownload
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.ImageSearch
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wxn.base.bean.MiniBarThumbnailShape
import com.wxn.base.bean.PlayerButtonStyle
import com.wxn.base.bean.TTSEngineType
import com.wxn.base.bean.TtsHighlightStyle
import com.wxn.base.util.ToastUtil
import com.wxn.reader.BuildConfig
import com.wxn.reader.R
import com.wxn.reader.navigation.LocalNavController
import com.wxn.reader.navigation.Screens
import com.wxn.reader.presentation.home.components.TopHeaderScrollFade
import com.wxn.reader.presentation.settings.SettingsViewModel
import com.wxn.reader.presentation.settings.components.ConnectedChoiceButtonGroup
import com.wxn.reader.presentation.settings.components.DeleteDirectoryDialogHost
import com.wxn.reader.presentation.settings.components.SegmentedThemeControl
import com.wxn.reader.presentation.settings.components.formatBytesLabel
import com.wxn.reader.presentation.settings.viewmodels.AudioPlayerSettingsViewModel
import com.wxn.reader.presentation.settings.viewmodels.ThemeViewModel
import com.wxn.reader.presentation.sharedComponents.HomeBackgroundImageDialogHost
import com.wxn.reader.ui.theme.LocalAmoledBlack
import com.wxn.reader.ui.theme.LocalIsDarkTheme
import com.wxn.reader.util.LanguageInfo
import com.wxn.reader.util.LanguageUtil
import com.wxn.reader.util.tts.TtsVoiceCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class PastelBadgeColors(val container: Color, val content: Color)

@Composable
private fun minePastel(
    lightBg: Long,
    lightFg: Long,
    darkBg: Long,
    darkFg: Long,
): PastelBadgeColors {
    val isDark = LocalIsDarkTheme.current
    return if (isDark) {
        PastelBadgeColors(container = Color(darkBg), content = Color(darkFg))
    } else {
        PastelBadgeColors(container = Color(lightBg), content = Color(lightFg))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeMinePanel(
    innerPadding: PaddingValues,
    viewModel: HomeViewModel,
    extraBottomPadding: Dp = 0.dp,
    listState: LazyListState = rememberLazyListState(),
    settingsViewModel: SettingsViewModel = hiltViewModel(),
    themeViewModel: ThemeViewModel = hiltViewModel(),
    audioViewModel: AudioPlayerSettingsViewModel = hiltViewModel(),
) {
    val navController = LocalNavController.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val isAmoled = LocalAmoledBlack.current
    val navBarBottom = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
    val statusBarTop = WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout)
        .asPaddingValues().calculateTopPadding()
    val headerTop = innerPadding.calculateTopPadding().coerceAtLeast(statusBarTop + 64.dp)
    val bottomContentPadding = (innerPadding.calculateBottomPadding() + 48.dp)
        .coerceAtLeast(164.dp + navBarBottom) + extraBottomPadding
    val stackColor = if (isAmoled) Color(0xFF101014) else MaterialTheme.colorScheme.surfaceContainerLow

    val collapseRangePx = with(density) { 52.dp.toPx() }
    val collapseProgress by remember(listState, collapseRangePx) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) {
                1f
            } else {
                (listState.firstVisibleItemScrollOffset / collapseRangePx).coerceIn(0f, 1f)
            }
        }
    }
    val scrollFadeAlpha by remember {
        derivedStateOf { ((collapseProgress - 0.08f) / 0.52f).coerceIn(0f, 1f) }
    }

    val homeAppPrefs by viewModel.appPreferences.collectAsStateWithLifecycle()
    val homeThemePrefs by viewModel.themePreferences.collectAsStateWithLifecycle()
    val homeTtsPrefs by viewModel.ttsPreferences.collectAsStateWithLifecycle()
    val rawAppPrefs by settingsViewModel.appPreferences.collectAsStateWithLifecycle()
    val opdsPrefs by settingsViewModel.opdsDownloadPrefs.collectAsStateWithLifecycle()
    val deleteState by settingsViewModel.deleteDirectoryState.collectAsStateWithLifecycle()
    val rawThemePrefs by themeViewModel.themePreferences.collectAsStateWithLifecycle()
    val rawTtsPrefs by audioViewModel.ttsPreferences.collectAsStateWithLifecycle()
    val appPrefs = rawAppPrefs ?: homeAppPrefs
    val themePrefs = rawThemePrefs ?: homeThemePrefs
    val ttsPrefs = rawTtsPrefs ?: homeTtsPrefs
    val downloadedAudio by audioViewModel.downloadedAudioBooks.collectAsStateWithLifecycle()

    var showBgPickerDialog by remember { mutableStateOf(false) }
    var isDirectoryExpanded by remember { mutableStateOf(false) }
    var isOpdsExpanded by remember { mutableStateOf(false) }
    var isLanguageMenuExpanded by remember { mutableStateOf(false) }

    val addScanDirLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
            uri?.let { settingsViewModel.addScanDirectory(it) }
        }
    val opdsDirPickerLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
            uri?.let {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
                settingsViewModel.updateOpdsSafTreeUri(it.toString())
            }
        }

    // Pastel category badge palettes (ONLY used on Mine Hub per M3 Expressive rules)
    val badgeNotes = minePastel(0xFFFFF0C8, 0xFF6B4E00, 0xFF3E3114, 0xFFFAD88A)
    val badgeStats = minePastel(0xFFD4F4EA, 0xFF005240, 0xFF153831, 0xFF8CE2C9)

    val badgeCoral = minePastel(0xFFFFE2DA, 0xFF7D2E1D, 0xFF3F221C, 0xFFFFB5A3)
    val badgeRose = minePastel(0xFFFFE0EC, 0xFF7A2245, 0xFF3D1F2C, 0xFFFFB1CD)
    val badgeViolet = minePastel(0xFFEDE2FF, 0xFF4A2C82, 0xFF2D2145, 0xFFD4BDFF)
    val badgeIndigo = minePastel(0xFFE1E8FF, 0xFF263E8A, 0xFF1E2947, 0xFFB8C9FF)
    val badgeAmber = minePastel(0xFFFFEBCC, 0xFF6E4300, 0xFF3E2B12, 0xFFFFCF86)

    val badgeOrchid = minePastel(0xFFF6E0FF, 0xFF63217A, 0xFF361F3E, 0xFFE6B5FA)
    val badgeSky = minePastel(0xFFDDF0FF, 0xFF0D4E73, 0xFF163242, 0xFF9AD4FA)
    val badgePink = minePastel(0xFFFFE3F1, 0xFF7B2150, 0xFF3C1F2F, 0xFFFFB4DA)

    val badgeEmerald = minePastel(0xFFDCF5E0, 0xFF1A5A2A, 0xFF193720, 0xFF9EE0AC)
    val badgeSage = minePastel(0xFFE6F2DF, 0xFF2F5320, 0xFF23331C, 0xFFB6DA9F)
    val badgeOcean = minePastel(0xFFD7F2F7, 0xFF005161, 0xFF14353C, 0xFF90DDE9)
    val badgeSand = minePastel(0xFFFCECD9, 0xFF6A4016, 0xFF3B2817, 0xFFF2C697)

    val badgeCyan = minePastel(0xFFD9F3F8, 0xFF005261, 0xFF15343A, 0xFF92DEE9)
    val badgeSlate = minePastel(0xFFE3E8F0, 0xFF2F3E52, 0xFF232A34, 0xFFB8C7DC)
    val badgePeach = minePastel(0xFFFFE7D9, 0xFF7A3A18, 0xFF3D2518, 0xFFFFC09D)

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            flingBehavior = com.wxn.reader.navigation.rememberConfiguredFlingBehavior(),
            contentPadding = PaddingValues(
                start = innerPadding.calculateStartPadding(layoutDirection) + 16.dp,
                top = statusBarTop + 8.dp,
                end = innerPadding.calculateEndPadding(layoutDirection) + 16.dp,
                bottom = bottomContentPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Bold collapsing "Mine" heading matching Home / Library
            item(key = "mine_large_header") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .padding(start = 4.dp, end = 56.dp, top = 4.dp, bottom = 2.dp)
                        .graphicsLayer {
                            alpha = (1f - collapseProgress * 1.45f).coerceIn(0f, 1f)
                            translationY = -collapseProgress * 8.dp.toPx()
                        },
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = stringResource(R.string.mine),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 32.sp,
                            lineHeight = 38.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp,
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                    )
                }
            }

            // Upgraded 28.dp tonal app banner
            item(key = "mine_brand_banner") {
                MineBrandHeaderCard(containerColor = stackColor, isAmoled = isAmoled)
            }

            // 2-column Bento Notes | Statistics cards
            item(key = "mine_bento_actions") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    MineQuickActionCard(
                        title = stringResource(R.string.notes),
                        subtitle = "Highlights & memos",
                        icon = Icons.AutoMirrored.Outlined.StickyNote2,
                        badge = badgeNotes,
                        containerColor = stackColor,
                        onClick = { navController.navigate(Screens.NotesScreen.route) },
                        modifier = Modifier.weight(1f),
                    )
                    MineQuickActionCard(
                        title = stringResource(R.string.statistics),
                        subtitle = "Streaks & habits",
                        icon = Icons.Outlined.QueryStats,
                        badge = badgeStats,
                        containerColor = stackColor,
                        onClick = { navController.navigate(Screens.StatisticsScreen.route) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Section (a): Audio & Player
            item(key = "mine_audio_player") {
                val activeEngineSummary = when (ttsPrefs?.ttsEngineType) {
                    TTSEngineType.GEMINI -> {
                        val voice = TtsVoiceCatalog.findGeminiVoice(ttsPrefs?.geminiVoice)
                        "${stringResource(R.string.tts_engine_gemini)} · ${voice.displayName}"
                    }
                    TTSEngineType.EDGE_TTS -> {
                        val voice = TtsVoiceCatalog.findEdgeVoice(ttsPrefs?.edgeVoice)
                        "${stringResource(R.string.tts_engine_edge)} · ${voice.displayName}"
                    }
                    TTSEngineType.OFFLINE_NEURAL_AI -> {
                        ttsPrefs?.selectedTTSModel?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.tts_engine_offline_ai)
                    }
                    else -> stringResource(R.string.tts_engine_system)
                }

                val playerLayoutLabel = if (ttsPrefs?.playerButtonStyle == PlayerButtonStyle.EXPRESSIVE_ASYMMETRIC) {
                    stringResource(R.string.tts_player_layout_asymmetric)
                } else {
                    stringResource(R.string.tts_player_layout_classic)
                }
                val highlightLabel = when (ttsPrefs?.highlightStyle) {
                    TtsHighlightStyle.FOCUS_DIMMING -> stringResource(R.string.tts_highlight_focus_dimming)
                    TtsHighlightStyle.SOFT_TONAL_PILL -> stringResource(R.string.tts_highlight_soft_pill)
                    TtsHighlightStyle.LEFT_ACCENT_BAR -> stringResource(R.string.tts_highlight_left_bar)
                    else -> stringResource(R.string.tts_highlight_expressive_type)
                }

                val miniBarShapeLabel = when (ttsPrefs?.miniBarThumbnailShape) {
                    MiniBarThumbnailShape.COOKIE -> stringResource(R.string.minibar_shape_cookie)
                    MiniBarThumbnailShape.SOFT_BURST -> stringResource(R.string.minibar_shape_soft_burst)
                    MiniBarThumbnailShape.SUNNY -> stringResource(R.string.minibar_shape_sunny)
                    MiniBarThumbnailShape.CIRCLE -> stringResource(R.string.minibar_shape_circle)
                    else -> stringResource(R.string.minibar_shape_clover)
                }

                val totalOfflineChapters = remember(downloadedAudio) {
                    downloadedAudio.sumOf { it.summary.chapters.size }
                }
                val totalOfflineBytes = remember(downloadedAudio) {
                    downloadedAudio.sumOf { it.summary.totalBytes }
                }
                val offlinePill = if (totalOfflineChapters > 0) {
                    stringResource(
                        R.string.audio_offline_summary,
                        totalOfflineChapters,
                        formatBytesLabel(totalOfflineBytes),
                    )
                } else {
                    stringResource(R.string.audio_offline_none)
                }

                MineSectionGroup(title = stringResource(R.string.mine_section_audio_player)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        MineStackItem(index = 0, count = 5, containerColor = stackColor) {
                            MineCardRow(
                                title = stringResource(R.string.audio_engines_voices_title),
                                valuePill = activeEngineSummary,
                                icon = Icons.Outlined.RecordVoiceOver,
                                badge = badgeCoral,
                                isAmoled = isAmoled,
                                onClick = { navController.navigate(Screens.AudioEnginesVoicesScreen.route) },
                            )
                        }
                        MineStackItem(index = 1, count = 5, containerColor = stackColor) {
                            MineCardRow(
                                title = stringResource(R.string.audio_player_highlights_title),
                                valuePill = "$playerLayoutLabel · $highlightLabel",
                                icon = Icons.Outlined.GraphicEq,
                                badge = badgeViolet,
                                isAmoled = isAmoled,
                                onClick = { navController.navigate(Screens.AudioPlayerHighlightsScreen.route) },
                            )
                        }
                        MineStackItem(index = 2, count = 5, containerColor = stackColor) {
                            MineCardRow(
                                title = "Now Playing",
                                subtitle = "Mini-bar shape & cover art",
                                valuePill = miniBarShapeLabel,
                                icon = Icons.Outlined.PlayCircle,
                                badge = badgeRose,
                                isAmoled = isAmoled,
                                onClick = { navController.navigate(Screens.AudioMiniBarCoversScreen.route) },
                            )
                        }
                        MineStackItem(index = 3, count = 5, containerColor = stackColor) {
                            MineCardSwitchRow(
                                title = "Auto-Generated Covers",
                                subtitle = stringResource(R.string.editorial_covers_toggle_desc),
                                icon = Icons.Outlined.AutoStories,
                                badge = badgeAmber,
                                checked = ttsPrefs?.autoGenerateEditorialCovers ?: true,
                                onCheckedChange = { audioViewModel.updateAutoGenerateEditorialCovers(it) },
                            )
                        }
                        MineStackItem(index = 4, count = 5, containerColor = stackColor) {
                            MineCardRow(
                                title = stringResource(R.string.audio_offline_manager_title),
                                valuePill = offlinePill,
                                icon = Icons.Outlined.CloudDownload,
                                badge = badgeIndigo,
                                isAmoled = isAmoled,
                                onClick = { navController.navigate(Screens.AudioOfflineManagerScreen.route) },
                            )
                        }
                    }
                }
            }

            // Section (b): Appearance & Theme
            item(key = "mine_appearance_theme") {
                val theme = themePrefs
                MineSectionGroup(title = stringResource(R.string.mine_section_appearance_theme)) {
                    if (theme != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            MineStackItem(index = 0, count = 4, containerColor = stackColor) {
                                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                                    SegmentedThemeControl(
                                        selectedTheme = theme.appTheme,
                                        onThemeSelected = { selected ->
                                            themeViewModel.updateAppThemePreferences(selected)
                                        },
                                    )
                                }
                            }
                            MineStackItem(index = 1, count = 4, containerColor = stackColor) {
                                MineCardRow(
                                    title = stringResource(R.string.mine_section_appearance_theme),
                                    subtitle = "Live preview, palette, NavBar & Home",
                                    valuePill = stringResource(theme.colorScheme.displayNameRes),
                                    icon = Icons.Outlined.Palette,
                                    badge = badgeOrchid,
                                    isAmoled = isAmoled,
                                    onClick = { navController.navigate(Screens.ThemeScreen.route) },
                                )
                            }
                            MineStackItem(index = 2, count = 4, containerColor = stackColor) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 60.dp)
                                        .clickable { showBgPickerDialog = true }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    MinePastelIconBadge(Icons.Outlined.ImageSearch, badgeSky)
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
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        MineValuePill(
                                            text = if (theme.homeBackgroundImage.isNotBlank()) {
                                                stringResource(R.string.home_background_custom)
                                            } else {
                                                stringResource(R.string.home_background_default)
                                            },
                                            isAmoled = isAmoled,
                                        )
                                    }
                                    if (theme.homeBackgroundImage.isNotBlank()) {
                                        TextButton(
                                            onClick = { themeViewModel.updateHomeBgImage("") },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        ) {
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
                            MineStackItem(index = 3, count = 4, containerColor = stackColor) {
                                MineCardSwitchRow(
                                    title = stringResource(R.string.google_sans_flex_label),
                                    subtitle = stringResource(R.string.google_sans_flex_desc),
                                    icon = Icons.Outlined.FontDownload,
                                    badge = badgePink,
                                    checked = theme.useGoogleSansFlex,
                                    onCheckedChange = { themeViewModel.updateUseGoogleSansFlex(it) },
                                )
                            }
                        }
                    }
                }
            }

            // Section (c): Library & Files
            item(key = "mine_library_files") {
                val prefs = appPrefs
                val opdsSubtitle = when (opdsPrefs.opdsDownloadLocation) {
                    "saf_tree" -> {
                        val dirName = Uri.parse(opdsPrefs.opdsSafTreeUri).lastPathSegment?.substringAfter(":")
                            ?: stringResource(R.string.opds_location_external)
                        stringResource(R.string.opds_location_external_with_path, dirName)
                    }
                    else -> stringResource(R.string.opds_location_app_internal)
                }

                MineSectionGroup(title = stringResource(R.string.mine_section_library_files)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        // Scan Directories (expandable inline + Add/Delete)
                        MineStackItem(index = 0, count = 5, containerColor = stackColor) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 60.dp)
                                        .clickable { isDirectoryExpanded = !isDirectoryExpanded }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    MinePastelIconBadge(Icons.Outlined.FolderCopy, badgeEmerald)
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.scan_directories),
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val count = prefs?.scanDirectories?.size ?: 0
                                        if (count > 0) {
                                            MineValuePill(
                                                text = if (count == 1) "1 folder" else "$count folders",
                                                isAmoled = isAmoled,
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            try {
                                                addScanDirLauncher.launch(null)
                                            } catch (_: ActivityNotFoundException) {
                                                ToastUtil.show(R.string.no_file_manager_found)
                                            }
                                        },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = stringResource(R.string.add_scan_directory),
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    Icon(
                                        imageVector = if (isDirectoryExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = isDirectoryExpanded && prefs != null,
                                    enter = fadeIn() + expandVertically(clip = false),
                                    exit = fadeOut() + shrinkVertically(clip = false),
                                ) {
                                    Column(modifier = Modifier.padding(start = 20.dp, end = 12.dp, bottom = 10.dp)) {
                                        prefs?.scanDirectories?.forEach { directory ->
                                            val uri = Uri.parse(directory)
                                            val directoryName = uri.lastPathSegment?.substringAfter(":") ?: directory
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Folder,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Text(
                                                    text = directoryName,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                IconButton(
                                                    onClick = { settingsViewModel.prepareDeleteDirectory(directory) },
                                                    modifier = Modifier.size(32.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Delete,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        MineStackItem(index = 1, count = 5, containerColor = stackColor) {
                            MineCardRow(
                                title = stringResource(R.string.shelves),
                                icon = Icons.Outlined.LibraryBooks,
                                badge = badgeSage,
                                isAmoled = isAmoled,
                                onClick = { navController.navigate(Screens.ShelvesScreen.route) },
                            )
                        }

                        // OPDS Download Location
                        MineStackItem(index = 2, count = 5, containerColor = stackColor) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 60.dp)
                                        .clickable {
                                            if (opdsPrefs.opdsDownloadLocation == "saf_tree") {
                                                isOpdsExpanded = !isOpdsExpanded
                                            } else {
                                                try {
                                                    opdsDirPickerLauncher.launch(null)
                                                } catch (_: ActivityNotFoundException) {
                                                    ToastUtil.show(R.string.no_file_manager_found)
                                                }
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    MinePastelIconBadge(Icons.Outlined.DownloadForOffline, badgeOcean)
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.opds_download_location),
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        MineValuePill(text = opdsSubtitle, isAmoled = isAmoled)
                                    }
                                    Icon(
                                        imageVector = if (opdsPrefs.opdsDownloadLocation == "saf_tree" && isOpdsExpanded) {
                                            Icons.Default.ExpandLess
                                        } else {
                                            Icons.AutoMirrored.Filled.KeyboardArrowRight
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = isOpdsExpanded && opdsPrefs.opdsDownloadLocation == "saf_tree",
                                    enter = fadeIn() + expandVertically(clip = false),
                                    exit = fadeOut() + shrinkVertically(clip = false),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 66.dp, end = 16.dp, bottom = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        TextButton(
                                            onClick = {
                                                isOpdsExpanded = false
                                                settingsViewModel.updateOpdsDownloadPrefs("app_internal")
                                            },
                                        ) {
                                            Text(stringResource(R.string.opds_location_app_internal))
                                        }
                                        TextButton(
                                            onClick = {
                                                isOpdsExpanded = false
                                                try {
                                                    opdsDirPickerLauncher.launch(null)
                                                } catch (_: ActivityNotFoundException) {
                                                    ToastUtil.show(R.string.no_file_manager_found)
                                                }
                                            },
                                        ) {
                                            Text(stringResource(R.string.opds_location_pick_other))
                                        }
                                    }
                                }
                            }
                        }

                        MineStackItem(index = 3, count = 5, containerColor = stackColor) {
                            MineCardRow(
                                title = stringResource(R.string.backup_restore_title),
                                icon = Icons.Outlined.CloudSync,
                                badge = badgeIndigo,
                                isAmoled = isAmoled,
                                onClick = { navController.navigate(Screens.BackupSettingsScreen.route) },
                            )
                        }

                        MineStackItem(index = 4, count = 5, containerColor = stackColor) {
                            MineCardRow(
                                title = stringResource(R.string.download_records_title),
                                icon = Icons.Outlined.FileDownloadDone,
                                badge = badgeSand,
                                isAmoled = isAmoled,
                                onClick = { navController.navigate(Screens.DownloadHistoryScreen.route) },
                            )
                        }
                    }
                }
            }

            // Section (d): General
            item(key = "mine_general") {
                val prefs = appPrefs
                MineSectionGroup(title = stringResource(R.string.mine_section_general)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        MineStackItem(index = 0, count = 5, containerColor = stackColor) {
                            Box {
                                val currentLangLabel = LanguageInfo.fromCode(prefs?.language.orEmpty())?.displayName.orEmpty()
                                MineCardRow(
                                    title = stringResource(R.string.language),
                                    valuePill = currentLangLabel.ifBlank { null },
                                    icon = Icons.Outlined.Translate,
                                    badge = badgeCyan,
                                    isAmoled = isAmoled,
                                    onClick = { isLanguageMenuExpanded = true },
                                )
                                DropdownMenu(
                                    expanded = isLanguageMenuExpanded,
                                    onDismissRequest = { isLanguageMenuExpanded = false },
                                ) {
                                    LanguageUtil.languageMaps.entries.forEach { entry ->
                                        DropdownMenuItem(
                                            text = { Text(entry.value.displayName) },
                                            onClick = {
                                                isLanguageMenuExpanded = false
                                                settingsViewModel.updateLanguage(entry.value)
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        MineStackItem(index = 1, count = 5, containerColor = stackColor) {
                            MineCardSwitchRow(
                                title = "Auto-Open Last Book",
                                subtitle = "Resume reading immediately on launch",
                                icon = Icons.Outlined.Tune,
                                badge = badgeSlate,
                                checked = prefs?.autoOpenLastRead ?: false,
                                onCheckedChange = { settingsViewModel.updateAutoOpenLastRead(it) },
                            )
                        }

                        MineStackItem(index = 2, count = 5, containerColor = stackColor) {
                            MineCardRow(
                                title = stringResource(R.string.download_fonts),
                                icon = Icons.Outlined.FontDownload,
                                badge = badgeViolet,
                                isAmoled = isAmoled,
                                onClick = { navController.navigate(Screens.FontManagementScreen.route) },
                            )
                        }

                        MineStackItem(index = 3, count = 5, containerColor = stackColor) {
                            MineCardRow(
                                title = stringResource(R.string.lookup_history),
                                icon = Icons.Outlined.History,
                                badge = badgeSky,
                                isAmoled = isAmoled,
                                onClick = { navController.navigate(Screens.LookupHistoryScreen.route) },
                            )
                        }

                        MineStackItem(index = 4, count = 5, containerColor = stackColor) {
                            MineCardRow(
                                title = "Share Last Log",
                                subtitle = "Copy & send diagnostic report via WhatsApp",
                                icon = Icons.Outlined.BugReport,
                                badge = badgePeach,
                                isAmoled = isAmoled,
                                onClick = {
                                    com.wxn.reader.util.ErrorReportManager.copyAndShareWhatsAppReport(
                                        context = context,
                                        contextHint = "Shared from Mine settings",
                                    )
                                },
                            )
                        }
                    }
                }
            }

            if (com.wxn.reader.BuildConfig.ENABLE_UI_LAB) {
                item(key = "mine_ui_lab") {
                    val uiLabState by com.wxn.reader.data.source.local.UiLabPreferences.state.collectAsStateWithLifecycle()
                    var tapCount by remember { mutableStateOf(0) }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (uiLabState.unlocked) {
                            MineSectionGroup(title = "Developer UI Lab") {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    MineStackItem(index = 0, count = 10, containerColor = stackColor) {
                                        UiLabChoiceRow(
                                            title = "Player Style",
                                            options = com.wxn.reader.data.source.local.PlayerStylePref.entries,
                                            selected = uiLabState.playerStyle,
                                            labelOf = { it.label },
                                            onSelect = { stylePref ->
                                                com.wxn.reader.data.source.local.UiLabPreferences.setPlayerStyle(stylePref)
                                                audioViewModel.updatePlayerButtonStyle(
                                                    if (stylePref == com.wxn.reader.data.source.local.PlayerStylePref.ASYMMETRIC) {
                                                        PlayerButtonStyle.EXPRESSIVE_ASYMMETRIC
                                                    } else {
                                                        PlayerButtonStyle.CLASSIC_CENTERED
                                                    }
                                                )
                                            },
                                        )
                                    }
                                    MineStackItem(index = 1, count = 10, containerColor = stackColor) {
                                        UiLabChoiceRow(
                                            title = "Engine Switcher Placement",
                                            options = com.wxn.reader.data.source.local.EnginePlacementPref.entries,
                                            selected = uiLabState.enginePlacement,
                                            labelOf = { it.label },
                                            onSelect = { com.wxn.reader.data.source.local.UiLabPreferences.setEnginePlacement(it) },
                                        )
                                    }
                                    MineStackItem(index = 2, count = 10, containerColor = stackColor) {
                                        UiLabChoiceRow(
                                            title = "Player Height",
                                            options = com.wxn.reader.data.source.local.PlayerHeightPref.entries,
                                            selected = uiLabState.playerHeight,
                                            labelOf = { it.label },
                                            onSelect = { com.wxn.reader.data.source.local.UiLabPreferences.setPlayerHeight(it) },
                                        )
                                    }
                                    MineStackItem(index = 3, count = 10, containerColor = stackColor) {
                                        UiLabChoiceRow(
                                            title = "Scroll Physics",
                                            options = com.wxn.reader.data.source.local.ScrollPhysicsPref.entries,
                                            selected = uiLabState.scrollPhysics,
                                            labelOf = { it.label },
                                            onSelect = { com.wxn.reader.data.source.local.UiLabPreferences.setScrollPhysics(it) },
                                        )
                                    }
                                    MineStackItem(index = 4, count = 10, containerColor = stackColor) {
                                        UiLabChoiceRow(
                                            title = "Cover Seed",
                                            options = com.wxn.reader.data.source.local.CoverSeedModePref.entries,
                                            selected = uiLabState.coverSeedMode,
                                            labelOf = { it.label },
                                            onSelect = { com.wxn.reader.data.source.local.UiLabPreferences.setCoverSeedMode(it) },
                                        )
                                    }
                                    MineStackItem(index = 5, count = 10, containerColor = stackColor) {
                                        MineCardSwitchRow(
                                            title = "Debug Timing HUD",
                                            subtitle = "Show cold-start & book-open ms readout",
                                            icon = Icons.Outlined.QueryStats,
                                            badge = badgeStats,
                                            checked = uiLabState.debugTimingHud,
                                            onCheckedChange = { com.wxn.reader.data.source.local.UiLabPreferences.setDebugTimingHud(it) },
                                        )
                                    }
                                    MineStackItem(index = 6, count = 10, containerColor = stackColor) {
                                        MineCardSwitchRow(
                                            title = "Natural Indian English Accent",
                                            subtitle = "Locks urban Indian English cadence on Gemini Hinglish books (A/B test)",
                                            icon = Icons.Outlined.RecordVoiceOver,
                                            badge = badgeIndigo,
                                            checked = uiLabState.forceIndianEnglishAccent,
                                            onCheckedChange = {
                                                com.wxn.reader.data.source.local.UiLabPreferences.setForceIndianEnglishAccent(context, it)
                                            },
                                        )
                                    }
                                    MineStackItem(index = 7, count = 10, containerColor = stackColor) {
                                        MineCardRow(
                                            title = "Share Speed & Color Log",
                                            subtitle = "Export multi-session .txt log (perf, book opens & color palette)",
                                            icon = Icons.Outlined.QueryStats,
                                            badge = badgeIndigo,
                                            isAmoled = isAmoled,
                                            onClick = {
                                                coroutineScope.launch {
                                                    val exportedUri = runCatching {
                                                        val file = withContext(Dispatchers.IO) {
                                                            com.wxn.reader.data.source.local.PerfColorTelemetry.exportSpeedLogFile(context)
                                                        }
                                                        FileProvider.getUriForFile(
                                                            context,
                                                            "${context.packageName}.fileprovider",
                                                            file,
                                                        )
                                                    }.getOrNull()

                                                    if (exportedUri != null) {
                                                        runCatching {
                                                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                                type = "text/plain"
                                                                putExtra(Intent.EXTRA_STREAM, exportedUri)
                                                                putExtra(
                                                                    Intent.EXTRA_SUBJECT,
                                                                    "HandyReader Speed & Color Log (${BuildConfig.PASS_LABEL})",
                                                                )
                                                                clipData = ClipData.newRawUri("HandyReader Speed Log", exportedUri)
                                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                            }
                                                            val chooser = Intent.createChooser(
                                                                sendIntent,
                                                                "Share Speed & Color Log (.txt)",
                                                            ).apply {
                                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                            }
                                                            context.startActivity(chooser)
                                                        }.onFailure {
                                                            com.wxn.reader.data.source.local.PerfColorTelemetry.copyAndShareReport(context)
                                                        }
                                                    } else {
                                                        com.wxn.reader.data.source.local.PerfColorTelemetry.copyAndShareReport(context)
                                                    }
                                                }
                                            },
                                        )
                                    }
                                    MineStackItem(index = 8, count = 10, containerColor = stackColor) {
                                        MineCardRow(
                                            title = "Save Speed Log to Downloads",
                                            subtitle = "Write timestamped .txt directly to public Downloads/",
                                            icon = Icons.Outlined.FileDownloadDone,
                                            badge = badgeIndigo,
                                            isAmoled = isAmoled,
                                            onClick = {
                                                coroutineScope.launch {
                                                    val savedFileName = withContext(Dispatchers.IO) {
                                                        com.wxn.reader.data.source.local.PerfColorTelemetry.saveSpeedLogToDownloads(context)
                                                    }
                                                    val message = if (savedFileName != null) {
                                                        "Saved to Downloads: $savedFileName"
                                                    } else {
                                                        "Could not save Speed Log to Downloads"
                                                    }
                                                    android.widget.Toast.makeText(
                                                        context.applicationContext,
                                                        message,
                                                        android.widget.Toast.LENGTH_LONG,
                                                    ).show()
                                                }
                                            },
                                        )
                                    }
                                    MineStackItem(index = 9, count = 10, containerColor = stackColor) {
                                        MineCardRow(
                                            title = "Reset Speed Log Session",
                                            subtitle = "Clear events & frame counters for a fresh test",
                                            icon = Icons.Outlined.History,
                                            badge = badgeCoral,
                                            isAmoled = isAmoled,
                                            onClick = {
                                                com.wxn.reader.data.source.local.PerfColorTelemetry.resetSession(context)
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "HandyReader · ${com.wxn.reader.BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .clickable {
                                    if (!uiLabState.unlocked) {
                                        tapCount++
                                        if (tapCount >= 7) {
                                            com.wxn.reader.data.source.local.UiLabPreferences.unlock()
                                        }
                                    }
                                }
                                .padding(vertical = 8.dp, horizontal = 16.dp),
                        )
                    }
                }
            }
        }

        TopHeaderScrollFade(
            fadeHeight = headerTop + 10.dp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .graphicsLayer { alpha = scrollFadeAlpha },
        )
    }

    HomeBackgroundImageDialogHost(
        showDialog = showBgPickerDialog,
        onDismiss = { showBgPickerDialog = false },
        onImageSelected = { path ->
            themeViewModel.updateHomeBgImage(path)
        },
    )

    DeleteDirectoryDialogHost(
        deleteState = deleteState,
        viewModel = settingsViewModel,
    )
}

@Composable
private fun MineBrandHeaderCard(
    containerColor: Color,
    isAmoled: Boolean,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = if (isAmoled) Color(0xFF1A1A20) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                border = null,
                modifier = Modifier.size(64.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(id = R.mipmap.ic_launcher_foreground),
                        contentDescription = stringResource(R.string.app_logo_content_desc),
                        modifier = Modifier.size(56.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                MineValuePill(
                    text = "v${com.wxn.reader.BuildConfig.VERSION_NAME}",
                    isAmoled = isAmoled,
                )
            }
        }
    }
}

@Composable
private fun MineQuickActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    badge: PastelBadgeColors,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = null,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MinePastelIconBadge(icon = icon, badge = badge)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MineSectionGroup(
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
private fun MineStackItem(
    index: Int,
    count: Int,
    containerColor: Color,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = mineSegmentedShape(index, count),
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        content()
    }
}

@Composable
private fun MinePastelIconBadge(
    icon: ImageVector,
    badge: PastelBadgeColors,
) {
    Surface(
        shape = CircleShape,
        color = badge.container,
        contentColor = badge.content,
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
private fun MineValuePill(
    text: String,
    isAmoled: Boolean,
) {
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
private fun MineCardRow(
    title: String,
    icon: ImageVector,
    badge: PastelBadgeColors,
    isAmoled: Boolean,
    onClick: () -> Unit,
    subtitle: String? = null,
    valuePill: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MinePastelIconBadge(icon = icon, badge = badge)
        Spacer(modifier = Modifier.width(14.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!valuePill.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(1.dp))
                MineValuePill(text = valuePill, isAmoled = isAmoled)
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MineCardSwitchRow(
    title: String,
    icon: ImageVector,
    badge: PastelBadgeColors,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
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
        MinePastelIconBadge(icon = icon, badge = badge)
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
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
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
private fun <T> UiLabChoiceRow(
    title: String,
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        ConnectedChoiceButtonGroup(
            options = options,
            selectedOption = selected,
            labelProvider = { labelOf(it) },
            showSelectedCheck = false,
            onSelect = onSelect,
        )
    }
}

private fun mineSegmentedShape(index: Int, count: Int): RoundedCornerShape {
    if (count <= 1) return RoundedCornerShape(24.dp)
    val outer = 24.dp
    val inner = 4.dp
    return when (index) {
        0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}
