package com.wxn.reader.presentation.home

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wxn.base.bean.MiniBarThumbnailShape
import com.wxn.base.bean.PlayerButtonStyle
import com.wxn.base.bean.TTSEngineType
import com.wxn.base.bean.TtsHighlightStyle
import com.wxn.base.util.ToastUtil
import com.wxn.reader.R
import com.wxn.reader.navigation.LocalNavController
import com.wxn.reader.navigation.Screens
import com.wxn.reader.presentation.home.components.TopHeaderScrollFade
import com.wxn.reader.presentation.settings.SettingsViewModel
import com.wxn.reader.presentation.settings.components.DeleteDirectoryDialogHost
import com.wxn.reader.presentation.settings.components.SegmentedThemeControl
import com.wxn.reader.presentation.settings.components.formatBytesLabel
import com.wxn.reader.presentation.settings.viewmodels.AudioPlayerSettingsViewModel
import com.wxn.reader.presentation.settings.viewmodels.ThemeViewModel
import com.wxn.reader.presentation.sharedComponents.HomeBackgroundImageDialogHost
import com.wxn.reader.util.LanguageInfo
import com.wxn.reader.util.LanguageUtil
import com.wxn.reader.util.tts.TtsVoiceCatalog

@Composable
fun HomeMinePanel(
    innerPadding: PaddingValues,
    viewModel: HomeViewModel,
    extraBottomPadding: Dp = 0.dp,
    settingsViewModel: SettingsViewModel = hiltViewModel(),
    themeViewModel: ThemeViewModel = hiltViewModel(),
    audioViewModel: AudioPlayerSettingsViewModel = hiltViewModel(),
) {
    val navController = LocalNavController.current
    val context = LocalContext.current
    val layoutDirection = LocalLayoutDirection.current
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val statusBarTop = WindowInsets.statusBars.union(WindowInsets.displayCutout)
        .asPaddingValues().calculateTopPadding()
    val headerTop = innerPadding.calculateTopPadding().coerceAtLeast(statusBarTop + 64.dp)
    val bottomContentPadding = (innerPadding.calculateBottomPadding() + 48.dp)
        .coerceAtLeast(156.dp + navBarBottom) + extraBottomPadding

    val appPrefs by settingsViewModel.appPreferences.collectAsStateWithLifecycle()
    val opdsPrefs by settingsViewModel.opdsDownloadPrefs.collectAsStateWithLifecycle()
    val deleteState by settingsViewModel.deleteDirectoryState.collectAsStateWithLifecycle()
    val themePrefs by themeViewModel.themePreferences.collectAsStateWithLifecycle()
    val ttsPrefs by audioViewModel.ttsPreferences.collectAsStateWithLifecycle()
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

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = innerPadding.calculateStartPadding(layoutDirection) + 16.dp,
                top = headerTop + 16.dp,
                end = innerPadding.calculateEndPadding(layoutDirection) + 16.dp,
                bottom = bottomContentPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                MineBrandHeaderCard()
            }

            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    MineQuickActionCard(
                        title = stringResource(R.string.notes),
                        icon = Icons.AutoMirrored.Outlined.StickyNote2,
                        onClick = { navController.navigate(Screens.NotesScreen.route) },
                        modifier = Modifier.weight(1f),
                    )
                    MineQuickActionCard(
                        title = stringResource(R.string.statistics),
                        icon = Icons.Outlined.QueryStats,
                        onClick = { navController.navigate(Screens.StatisticsScreen.route) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Card (a): Audio & Player
            item {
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

                MineExpressiveCardGroup(title = stringResource(R.string.mine_section_audio_player)) {
                    MineCardRow(
                        title = stringResource(R.string.audio_engines_voices_title),
                        subtitle = activeEngineSummary,
                        icon = Icons.Outlined.RecordVoiceOver,
                        onClick = { navController.navigate(Screens.AudioEnginesVoicesScreen.route) },
                    )
                    MineCardDivider()
                    MineCardRow(
                        title = stringResource(R.string.audio_player_highlights_title),
                        subtitle = "$playerLayoutLabel · $highlightLabel",
                        icon = Icons.Outlined.GraphicEq,
                        onClick = { navController.navigate(Screens.AudioPlayerHighlightsScreen.route) },
                    )
                    MineCardDivider()
                    MineCardRow(
                        title = stringResource(R.string.audio_minibar_covers_title),
                        subtitle = miniBarShapeLabel,
                        icon = Icons.Outlined.PlayCircle,
                        onClick = { navController.navigate(Screens.AudioMiniBarCoversScreen.route) },
                    )
                    MineCardDivider()
                    MineCardSwitchRow(
                        title = stringResource(R.string.editorial_covers_toggle_label),
                        subtitle = stringResource(R.string.editorial_covers_toggle_desc),
                        icon = Icons.Outlined.AutoStories,
                        checked = ttsPrefs?.autoGenerateEditorialCovers ?: true,
                        onCheckedChange = { audioViewModel.updateAutoGenerateEditorialCovers(it) },
                    )
                    MineCardDivider()
                    MineCardRow(
                        title = stringResource(R.string.audio_offline_manager_title),
                        subtitle = if (totalOfflineChapters > 0) {
                            stringResource(
                                R.string.audio_offline_summary,
                                totalOfflineChapters,
                                formatBytesLabel(totalOfflineBytes),
                            )
                        } else {
                            stringResource(R.string.audio_offline_none)
                        },
                        icon = Icons.Outlined.CloudDownload,
                        onClick = { navController.navigate(Screens.AudioOfflineManagerScreen.route) },
                    )
                }
            }

            // Card (b): Appearance & Theme
            item {
                val theme = themePrefs
                MineExpressiveCardGroup(title = stringResource(R.string.mine_section_appearance_theme)) {
                    if (theme != null) {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                            SegmentedThemeControl(
                                selectedTheme = theme.appTheme,
                                onThemeSelected = { selected ->
                                    themeViewModel.updateAppThemePreferences(selected)
                                },
                            )
                        }
                        MineCardDivider()
                        MineCardRow(
                            title = stringResource(R.string.color_schemes_label),
                            subtitle = stringResource(theme.colorScheme.displayNameRes),
                            icon = Icons.Outlined.Palette,
                            onClick = { navController.navigate(Screens.ThemeScreen.route) },
                        )
                        MineCardDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showBgPickerDialog = true }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MineRowIconBox(Icons.Outlined.ImageSearch)
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.home_background_label),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (theme.homeBackgroundImage.isNotBlank()) {
                                        stringResource(R.string.home_background_custom)
                                    } else {
                                        stringResource(R.string.home_background_default)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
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
                        MineCardDivider()
                        MineCardSwitchRow(
                            title = stringResource(R.string.google_sans_flex_label),
                            subtitle = stringResource(R.string.google_sans_flex_desc),
                            icon = Icons.Outlined.FontDownload,
                            checked = theme.useGoogleSansFlex,
                            onCheckedChange = { themeViewModel.updateUseGoogleSansFlex(it) },
                        )
                    }
                }
            }

            // Card (c): Library & Files
            item {
                val prefs = appPrefs
                MineExpressiveCardGroup(title = stringResource(R.string.mine_section_library_files)) {
                    // Scan Directories (expandable inline + Add/Delete)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isDirectoryExpanded = !isDirectoryExpanded }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MineRowIconBox(Icons.Outlined.FolderCopy)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.scan_directories),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            val count = prefs?.scanDirectories?.size ?: 0
                            if (count > 0) {
                                Text(
                                    text = "$count",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                        Column(modifier = Modifier.padding(start = 20.dp, end = 12.dp, bottom = 8.dp)) {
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

                    MineCardDivider()
                    MineCardRow(
                        title = stringResource(R.string.shelves),
                        icon = Icons.Outlined.LibraryBooks,
                        onClick = { navController.navigate(Screens.ShelvesScreen.route) },
                    )
                    MineCardDivider()

                    // OPDS Download Location
                    val opdsSubtitle = when (opdsPrefs.opdsDownloadLocation) {
                        "saf_tree" -> {
                            val dirName = Uri.parse(opdsPrefs.opdsSafTreeUri).lastPathSegment?.substringAfter(":")
                                ?: stringResource(R.string.opds_location_external)
                            stringResource(R.string.opds_location_external_with_path, dirName)
                        }
                        else -> stringResource(R.string.opds_location_app_internal)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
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
                        MineRowIconBox(Icons.Outlined.DownloadForOffline)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.opds_download_location),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = opdsSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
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
                        Column(modifier = Modifier.padding(start = 24.dp, end = 16.dp, bottom = 8.dp)) {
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

                    MineCardDivider()
                    MineCardRow(
                        title = stringResource(R.string.backup_restore_title),
                        icon = Icons.Outlined.CloudSync,
                        onClick = { navController.navigate(Screens.BackupSettingsScreen.route) },
                    )
                    MineCardDivider()
                    MineCardRow(
                        title = stringResource(R.string.download_records_title),
                        icon = Icons.Outlined.FileDownloadDone,
                        onClick = { navController.navigate(Screens.DownloadHistoryScreen.route) },
                    )
                }
            }

            // Card (d): General
            item {
                val prefs = appPrefs
                MineExpressiveCardGroup(title = stringResource(R.string.mine_section_general)) {
                    Box {
                        val currentLangLabel = LanguageInfo.fromCode(prefs?.language.orEmpty())?.displayName.orEmpty()
                        MineCardRow(
                            title = stringResource(R.string.language),
                            subtitle = currentLangLabel.ifBlank { null },
                            icon = Icons.Outlined.Translate,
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
                    MineCardDivider()
                    MineCardSwitchRow(
                        title = stringResource(R.string.auto_open_last_read_file),
                        icon = Icons.Outlined.Tune,
                        checked = prefs?.autoOpenLastRead ?: false,
                        onCheckedChange = { settingsViewModel.updateAutoOpenLastRead(it) },
                    )
                    MineCardDivider()
                    MineCardRow(
                        title = stringResource(R.string.download_fonts),
                        icon = Icons.Outlined.FontDownload,
                        onClick = { navController.navigate(Screens.FontManagementScreen.route) },
                    )
                    MineCardDivider()
                    MineCardRow(
                        title = stringResource(R.string.lookup_history),
                        icon = Icons.Outlined.History,
                        onClick = { navController.navigate(Screens.LookupHistoryScreen.route) },
                    )
                    MineCardDivider()
                    MineCardRow(
                        title = "Share Last Log",
                        subtitle = "Copy & send diagnostic report via WhatsApp",
                        icon = Icons.Outlined.BugReport,
                        onClick = {
                            com.wxn.reader.util.ErrorReportManager.copyAndShareWhatsAppReport(
                                context = context,
                                contextHint = "Shared from Mine settings",
                            )
                        },
                    )
                }
            }

            if (com.wxn.reader.BuildConfig.ENABLE_UI_LAB) {
                item {
                    val uiLabState by com.wxn.reader.data.source.local.UiLabPreferences.state.collectAsStateWithLifecycle()
                    var tapCount by remember { mutableStateOf(0) }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (uiLabState.unlocked) {
                            MineExpressiveCardGroup(title = "Developer UI Lab") {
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
                                MineCardDivider()
                                UiLabChoiceRow(
                                    title = "Engine Switcher Placement",
                                    options = com.wxn.reader.data.source.local.EnginePlacementPref.entries,
                                    selected = uiLabState.enginePlacement,
                                    labelOf = { it.label },
                                    onSelect = { com.wxn.reader.data.source.local.UiLabPreferences.setEnginePlacement(it) },
                                )
                                MineCardDivider()
                                UiLabChoiceRow(
                                    title = "Player Height",
                                    options = com.wxn.reader.data.source.local.PlayerHeightPref.entries,
                                    selected = uiLabState.playerHeight,
                                    labelOf = { it.label },
                                    onSelect = { com.wxn.reader.data.source.local.UiLabPreferences.setPlayerHeight(it) },
                                )
                                MineCardDivider()
                                UiLabChoiceRow(
                                    title = "Scroll Physics",
                                    options = com.wxn.reader.data.source.local.ScrollPhysicsPref.entries,
                                    selected = uiLabState.scrollPhysics,
                                    labelOf = { it.label },
                                    onSelect = { com.wxn.reader.data.source.local.UiLabPreferences.setScrollPhysics(it) },
                                )
                                MineCardDivider()
                                UiLabChoiceRow(
                                    title = "Cover Seed",
                                    options = com.wxn.reader.data.source.local.CoverSeedModePref.entries,
                                    selected = uiLabState.coverSeedMode,
                                    labelOf = { it.label },
                                    onSelect = { com.wxn.reader.data.source.local.UiLabPreferences.setCoverSeedMode(it) },
                                )
                                MineCardDivider()
                                MineCardSwitchRow(
                                    title = "Debug Timing HUD",
                                    subtitle = "Show cold-start & book-open ms readout",
                                    icon = Icons.Outlined.QueryStats,
                                    checked = uiLabState.debugTimingHud,
                                    onCheckedChange = { com.wxn.reader.data.source.local.UiLabPreferences.setDebugTimingHud(it) },
                                )
                                MineCardDivider()
                                MineCardRow(
                                    title = "Share Speed & Color Log",
                                    subtitle = "Copy perf timings, book opens & live color palette",
                                    icon = Icons.Outlined.QueryStats,
                                    onClick = {
                                        com.wxn.reader.data.source.local.PerfColorTelemetry.copyAndShareReport(context)
                                    },
                                )
                                MineCardDivider()
                                MineCardRow(
                                    title = "Reset Speed Log Session",
                                    subtitle = "Clear events & frame counters for a fresh test",
                                    icon = Icons.Outlined.History,
                                    onClick = {
                                        com.wxn.reader.data.source.local.PerfColorTelemetry.resetSession(context)
                                    },
                                )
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
            modifier = Modifier.align(Alignment.TopCenter),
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
private fun MineBrandHeaderCard() {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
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
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MineQuickActionCard(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
        ),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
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
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MineExpressiveCardGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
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
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
    }
}

@Composable
private fun MineRowIconBox(icon: ImageVector) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.size(38.dp),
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
private fun MineCardRow(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    subtitle: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MineRowIconBox(icon)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MineRowIconBox(icon)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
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
                    modifier = Modifier.size(androidx.compose.material3.SwitchDefaults.IconSize),
                )
            },
        )
    }
}

@Composable
private fun MineCardDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        modifier = Modifier.padding(start = 68.dp, end = 16.dp),
    )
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                Surface(
                    onClick = { onSelect(option) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = labelOf(option),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
