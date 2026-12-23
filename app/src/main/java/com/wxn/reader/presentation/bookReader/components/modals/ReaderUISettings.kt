package com.wxn.reader.presentation.bookReader.components.modals

import android.Manifest
import android.content.ActivityNotFoundException
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.PhotoSizeSelectActual
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.PublicOff
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elixer.palette.constraints.HorizontalAlignment
import com.elixer.palette.constraints.VerticalAlignment
import com.wxn.base.ext.toComposeColor
import com.wxn.base.util.ToastUtil
import com.wxn.bookread.data.model.InfoBarSlots
import com.wxn.bookread.data.model.InfoBarSpec
import com.wxn.bookread.data.model.preference.BookColorMode
import com.wxn.bookread.data.model.preference.ReadTipPreferences
import com.wxn.bookread.data.model.preference.ReaderPreferences
import com.wxn.reader.R
import com.wxn.reader.data.model.AppPreferences
import com.wxn.reader.domain.use_case.font.FontListItem
import com.wxn.reader.navigation.LocalNavController
import com.wxn.reader.navigation.Screens
import com.wxn.reader.presentation.mainReader.MainReadViewModel
import com.wxn.reader.presentation.sharedComponents.FloatingMenuCard
import com.wxn.reader.presentation.sharedComponents.LocalFloatingMenuExpanded
import com.wxn.reader.util.ColorPicker
import com.wxn.reader.util.PermissionHandler
import com.wxn.reader.util.LoadingPanel
import com.wxn.reader.util.Presets
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import androidx.compose.ui.graphics.Color as ComposeColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderUISettings(
    visible: Boolean,
    appPreferences: AppPreferences,
    viewModel: MainReadViewModel,
    readerPreferences: ReaderPreferences,
    bottomClearance: Dp = 112.dp,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val showFontName by viewModel.showFontName.collectAsStateWithLifecycle()
    val showHeadingFontName by viewModel.showHeadingFontName.collectAsStateWithLifecycle()
    val tipPreferences by viewModel.readTipPreferences.collectAsStateWithLifecycle()

    // 预设色板：从 ReaderThemePresets.ALL 派生（单一数据源，根治 Q-01 手抄不同步）。
    // 详见 PredefinedColors.ALL，ColorSection 按 effectiveIsDark + asBackground 过滤显示。

    var showDialog by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        uri?.let {
            val readingBgPath = viewModel.updateReadingBgImage(context, uri)
            if (readingBgPath != null) {
                viewModel.updateReaderBgImage(readingBgPath)
            }
        }
    }
    val pickMedia = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let {
            val readingBgPath = viewModel.updateReadingBgImage(context, uri)
            if (readingBgPath != null) {
                viewModel.updateReaderBgImage(readingBgPath)
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        when {
            permissions.getOrDefault(Manifest.permission.READ_MEDIA_IMAGES, false) ||
                    permissions.getOrDefault(Manifest.permission.READ_EXTERNAL_STORAGE, false) -> {
                imagePicker.launch("image/*")
            }
        }
    }
    val uiScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(0) { 2 }
    val readUiEditType by viewModel.editingType.collectAsStateWithLifecycle()
    // * 号标识：被微调过的主题集合
    val modifiedThemeIds by viewModel.modifiedThemeIds.collectAsStateWithLifecycle()
    // ★ v11 per-book："仅本书生效"开关状态 + 首次提示
    val isPerBookEnabled by viewModel.isPerBookEnabled.collectAsStateWithLifecycle()
    val showPerBookTip by viewModel.showPerBookTip.collectAsStateWithLifecycle()
    val currentBookId by viewModel.currentBookId.collectAsStateWithLifecycle()
    // 当前阅读模式
    val readerThemeMode = readerPreferences.readerThemeMode
    // 系统暗色信号（AUTO 模式实际生效值；Compose 自动响应系统变化 recompose）
    val systemInDarkTheme = isSystemInDarkTheme()
    // 有效暗色：LIGHT→false，DARK→true，AUTO→系统当前
    val effectiveIsDark = when (readerThemeMode) {
        com.wxn.bookread.data.model.preference.ReaderThemeMode.LIGHT -> false
        com.wxn.bookread.data.model.preference.ReaderThemeMode.DARK -> true
        com.wxn.bookread.data.model.preference.ReaderThemeMode.AUTO -> systemInDarkTheme
    }
    // AUTO 模式：系统明暗变化时切配对主题（debounce 500ms 防抖）
    LaunchedEffect(systemInDarkTheme) {
        if (readerThemeMode == com.wxn.bookread.data.model.preference.ReaderThemeMode.AUTO) {
            delay(500)
            viewModel.applyAutoModeSwitch(systemInDarkTheme)
        }
    }
    // 面板打开时刷新 * 号标识
    LaunchedEffect(visible) {
        if (visible) {
            viewModel.refreshModifiedThemeIds()
        }
    }

    FloatingMenuCard(
        visible = visible,
        onDismiss = onDismiss,
        bottomClearance = bottomClearance,
        topClearance = 76.dp,
        compactHeightFraction = 0.40f,
        maxHeightFraction = 0.75f,
        header = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                // ★ v11 per-book："全局 / 本书"切换（仅 page 0 显示，标题栏在 pager 外用 page 判定）
                // 药丸 Chip：icon + 文字整体可点击（M3 组合交互元素原则），紧凑省标题栏空间。
                if (pagerState.currentPage == 0 && currentBookId != null) {
                    val perBookLabel = stringResource(
                        if (isPerBookEnabled) R.string.per_book_label else R.string.global_label
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .clip(MaterialTheme.shapes.extraLarge)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable {
                                currentBookId?.let {
                                    viewModel.togglePerBookOverride(it, !isPerBookEnabled)
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (!isPerBookEnabled) {
                                Icons.Default.Public
                            } else {
                                Icons.Default.PublicOff
                            },
                            contentDescription = perBookLabel,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = perBookLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                val headerTitle = if (pagerState.currentPage == 1) {
                    when (readUiEditType) {
                        ReadUiEditType.FontType -> stringResource(R.string.body_font)
                        ReadUiEditType.HeadingFontType -> stringResource(R.string.heading_font)
                        else -> stringResource(R.string.reader_ui_settings)
                    }
                } else {
                    stringResource(R.string.reader_ui_settings)
                }

                Text(
                    text = headerTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )

                TextButton(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    onClick = {
                        when (pagerState.currentPage) {
                            0 -> viewModel.resetCurrentTheme()
                            else -> {
                                uiScope.launch {
                                    pagerState.animateScrollToPage(0)
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = when (pagerState.currentPage) {
                            0 -> stringResource(R.string.reset)
                            else -> stringResource(R.string.back)
                        },
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        },
    ) {
        val isSheetExpanded = LocalFloatingMenuExpanded.current
        val pagerMaxHeight = (LocalConfiguration.current.screenHeightDp * (if (isSheetExpanded) 0.62f else 0.30f))
            .dp.coerceIn(210.dp, 540.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // ★ v11 per-book：首次开启提示 Overlay（淡入淡出，首次 OFF→ON 弹一次）
            if (visible && showPerBookTip == true) {
                PerBookOverrideTipOverlay(
                    onDismiss = { viewModel.markPerBookTipShown() }
                )
            }

            HorizontalPager(
                userScrollEnabled = false,
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(min = 180.dp, max = pagerMaxHeight),
            ) { index ->
                when (index) {
                    0 -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {




                            // 阅读主题模式切换器（borderless tonal pill morph）
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    val modes = listOf(
                                        com.wxn.bookread.data.model.preference.ReaderThemeMode.LIGHT to R.string.reader_theme_mode_light,
                                        com.wxn.bookread.data.model.preference.ReaderThemeMode.DARK to R.string.reader_theme_mode_dark,
                                        com.wxn.bookread.data.model.preference.ReaderThemeMode.AUTO to R.string.reader_theme_mode_auto,
                                    )
                                    modes.forEach { (mode, labelRes) ->
                                        val selected = readerThemeMode == mode
                                        Surface(
                                            onClick = { viewModel.updateReaderThemeMode(mode) },
                                            shape = if (selected) CircleShape else RoundedCornerShape(12.dp),
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                Color.Transparent
                                            },
                                            contentColor = if (selected) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = stringResource(labelRes),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // 阅读主题选择器（置顶，先选主题再细调排版）
                            ReaderThemeSelector(
                                selectedThemeId = readerPreferences.readerThemeId,
                                onSelectTheme = { viewModel.switchTheme(it) },
                                isDarkMode = effectiveIsDark,
                                modifiedThemeIds = modifiedThemeIds
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(8.dp))

                            SectionHeader(title = stringResource(R.string.font_settings))

                            SettingsSlider(
                                title = stringResource(R.string.font_size),
                                value = (readerPreferences.fontSize * 100).toFloat(),
                                onValueChange = {
                                    viewModel.updateFontSize((it / 100).toDouble())
                                },
                                valueRange = 50f..200f,
                                valueDisplay = { "${it.toInt()}%" },
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
                            )

                            SettingsSlider(
                                title = stringResource(R.string.line_height),
                                value = readerPreferences.lineHeight.toFloat(),
                                onValueChange = {
                                    viewModel.updateLineHeight(it.toDouble())
                                },
                                valueRange = 1.0f..3.0f,
                                valueDisplay = { String.format(Locale.getDefault(), "%.1f", it) },
                                enabled = !readerPreferences.publisherStyles,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
                            )

                            SettingsSlider(
                                title = stringResource(R.string.letter_spacing),
                                value = readerPreferences.letterSpacing.toFloat(),
                                onValueChange = {
                                    viewModel.updateLetterSpacing(it.toDouble())
                                },
                                valueRange = 0.0f..1.0f,
                                valueDisplay = { String.format(Locale.getDefault(), "%.1f", it) },
                                enabled = !readerPreferences.publisherStyles,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
                            )

                            ColorSection(
                                title = stringResource(R.string.text_color),
                                currentColor = readerPreferences.textColor.toComposeColor(),
                                predefinedColors = com.wxn.reader.ui.theme.PredefinedColors.ALL,
                                effectiveIsDark = effectiveIsDark,
                                asBackground = false,
                                onColorSelected = { color ->
                                    viewModel.updateTextColor(color.toArgb())
                                },
                                onCustomColorClicked = {
                                    viewModel.setReadUiEditType(ReadUiEditType.ColorType_TEXT)
                                    uiScope.launch {
                                        pagerState.animateScrollToPage(1)
                                    }
                                },
                            )

                            // 「书籍字体颜色」三态开关（AS-1 P2：智能对比 / 跟随主题 / 跟随书籍）。
                            // 紧随文字颜色色板（色板=用户色本体，开关=作者色策略，从属关系由紧邻排版表达）
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp),
                                horizontalArrangement = Arrangement.Start,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.book_color_mode),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    val colorModes = listOf(
                                        BookColorMode.SMART to R.string.book_color_mode_smart,
                                        BookColorMode.THEME to R.string.book_color_mode_theme,
                                        BookColorMode.BOOK to R.string.book_color_mode_book,
                                    )
                                    colorModes.forEach { (mode, labelRes) ->
                                        val selected = readerPreferences.bookColorMode == mode
                                        Surface(
                                            onClick = { viewModel.updateBookColorMode(mode) },
                                            shape = if (selected) CircleShape else RoundedCornerShape(12.dp),
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                Color.Transparent
                                            },
                                            contentColor = if (selected) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = stringResource(labelRes),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(8.dp))

                            FontSelectorRow(
                                label = stringResource(R.string.body_font),
                                valueText = formatFontDisplayName(showFontName),
                                onClick = {
                                    viewModel.setReadUiEditType(ReadUiEditType.FontType)
                                    uiScope.launch {
                                        pagerState.animateScrollToPage(1)
                                    }
                                }
                            )

                            FontSelectorRow(
                                label = stringResource(R.string.heading_font),
                                valueText = formatFontDisplayName(showHeadingFontName),
                                onClick = {
                                    viewModel.setReadUiEditType(ReadUiEditType.HeadingFontType)
                                    uiScope.launch {
                                        pagerState.animateScrollToPage(1)
                                    }
                                }
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.updateKeepHeadingsDistinct(!readerPreferences.keepHeadingsDistinct)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 12.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.keep_headings_distinct),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    Text(
                                        text = stringResource(R.string.keep_headings_distinct_desc),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = readerPreferences.keepHeadingsDistinct,
                                    onCheckedChange = { viewModel.updateKeepHeadingsDistinct(it) },
                                    thumbContent = {
                                        Icon(
                                            imageVector = if (readerPreferences.keepHeadingsDistinct) Icons.Rounded.Check else Icons.Rounded.Close,
                                            contentDescription = null,
                                            modifier = Modifier.size(SwitchDefaults.IconSize),
                                        )
                                    },
                                )
                            }

                            SettingsSlider(
                                title = stringResource(R.string.heading_size),
                                value = (readerPreferences.titleSize.coerceIn(1.0, 2.0) * 100.0).toFloat(),
                                onValueChange = {
                                    viewModel.updateHeadingSize((it / 100.0).coerceIn(1.0, 2.0))
                                },
                                valueRange = 100f..200f,
                                valueDisplay = { "${it.toInt()}%" },
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                            )

                            Spacer(modifier = Modifier.height(8.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(8.dp))

                            SectionHeader(title = stringResource(R.string.page_settings))

                            // --- Text Alignment Override ---
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.text_align_override),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Switch(
                                    checked = readerPreferences.forceAlignOverride,
                                    onCheckedChange = { viewModel.updateTextAlign(it, readerPreferences.userTextAlign) },
                                    thumbContent = {
                                        Icon(
                                            imageVector = if (readerPreferences.forceAlignOverride) Icons.Rounded.Check else Icons.Rounded.Close,
                                            contentDescription = null,
                                            modifier = Modifier.size(SwitchDefaults.IconSize),
                                        )
                                    },
                                )
                            }

                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    val alignOptions = listOf(
                                        1 to R.string.text_align_left,
                                        2 to R.string.text_align_right,
                                        3 to R.string.text_align_center,
                                        4 to R.string.text_align_justify,
                                    )
                                    alignOptions.forEach { (value, labelRes) ->
                                        val selected = readerPreferences.userTextAlign == value
                                        Surface(
                                            onClick = { viewModel.updateTextAlign(readerPreferences.forceAlignOverride, value) },
                                            shape = if (selected) CircleShape else RoundedCornerShape(12.dp),
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                Color.Transparent
                                            },
                                            contentColor = if (selected) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 8.dp, horizontal = 2.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = stringResource(labelRes),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            SettingsSlider(
                                title = stringResource(R.string.page_horizontal_margins),
                                value = readerPreferences.pageHorizontalMargins.toFloat(),
                                onValueChange = {
                                    viewModel.updatePageHorizontalMargins(it.toDouble())
                                },
                                valueRange = 0.0f..5.0f,
                                valueDisplay = { String.format(Locale.getDefault(), "%.1f", it) },
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
                            )

                            SettingsSlider(
                                title = stringResource(R.string.page_vertial_margins),
                                value = readerPreferences.pageVerticalMargins.toFloat(),
                                onValueChange = {
                                    viewModel.updatePageVerticalMargins(it.toDouble())
                                },
                                valueRange = 0.0f..5.0f,
                                valueDisplay = { String.format(Locale.getDefault(), "%.1f", it) },
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
                            )

                            SettingsSlider(
                                title = stringResource(R.string.paragraph_indent),
                                value = readerPreferences.paragraphIndent.toFloat(),
                                onValueChange = {
                                    viewModel.updateParagraphIndent(it.toDouble())
                                },
                                valueRange = 0.0f..3.0f,
                                valueDisplay = { String.format(Locale.getDefault(), "%.1f", it) },
                                enabled = !readerPreferences.publisherStyles,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
                            )

                            SettingsSlider(
                                title = stringResource(R.string.paragraph_spacing),
                                value = readerPreferences.paragraphSpacing.toFloat(),
                                onValueChange = {
                                    viewModel.updateParagraphSpacing(it.toDouble())
                                },
                                valueRange = 0.0f..3.0f,
                                valueDisplay = { String.format(Locale.getDefault(), "%.1f", it) },
                                enabled = !readerPreferences.publisherStyles,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
                            )

                            ColorSection(
                                title = stringResource(R.string.background_color),
                                currentColor = readerPreferences.backgroundColor.toComposeColor(),
                                predefinedColors = com.wxn.reader.ui.theme.PredefinedColors.ALL,
                                effectiveIsDark = effectiveIsDark,
                                asBackground = true,
                                onColorSelected = { color ->
                                     viewModel.updateBgColorWithNonImage(color.toArgb())
                                },
                                onCustomColorClicked = {
                                    viewModel.setReadUiEditType(ReadUiEditType.ColorType_BACKGROUND)
                                    uiScope.launch {
                                        pagerState.animateScrollToPage(1)
                                    }
                                },
                            )
                            // 背景图片独立设置项（需求 5：从 ColorSection 剥离，提升可发现性）
                            ListItem(
                                headlineContent = { Text(stringResource(R.string.background_image)) },
                                leadingContent = {
                                    Icon(
                                        imageVector = Icons.Default.PhotoSizeSelectActual,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                trailingContent = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = if (readerPreferences.backgroundImage.isEmpty()) {
                                                stringResource(R.string.none)
                                            } else {
                                                ""
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Icon(
                                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = null
                                        )
                                    }
                                },
                                colors = ListItemDefaults.colors(
                                    containerColor = ComposeColor.Transparent
                                ),
                                modifier = Modifier.clickable { showDialog = true }
                            )

                            Spacer(modifier = Modifier.height(8.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(8.dp))

                            SectionHeader(title = stringResource(R.string.reader_info_bar))
                            InfoBarSettingsGroup(
                                tip = tipPreferences,
                                onUpdate = { hideHeader, hideFooter, headerSlots, footerSlots ->
                                    viewModel.updateInfoBarConfig(hideHeader, hideFooter, headerSlots, footerSlots)
                                }
                            )
                        }
                    }

                    1 -> {
                        if (readUiEditType != ReadUiEditType.FontType &&
                            readUiEditType != ReadUiEditType.HeadingFontType
                        ) { //颜色卡片
                            ColorPicker(
                                defaultColor = when (readUiEditType) {
                                    ReadUiEditType.ColorType_BACKGROUND -> readerPreferences.backgroundColor.toComposeColor()
                                    ReadUiEditType.ColorType_TEXT -> readerPreferences.textColor.toComposeColor()
                                    else -> readerPreferences.backgroundColor.toComposeColor()
                                },
                                buttonSize = 70.dp,
                                swatches = Presets.material(),
                                innerRadius = 200f,
                                strokeWidth = 80f,
                                spacerRotation = 0f,
                                spacerOutward = 3f,
                                verticalAlignment = VerticalAlignment.Bottom,
                                horizontalAlignment = HorizontalAlignment.End,
                                onColorSelected = { color ->
                                    when (readUiEditType) {
                                        ReadUiEditType.ColorType_BACKGROUND ->
                                            viewModel.updateBgColorWithNonImage(color.toArgb())

                                        ReadUiEditType.ColorType_TEXT ->
                                            viewModel.updateTextColor(color.toArgb())

                                        else ->
                                            viewModel.updateBgColor(color.toArgb())
                                    }
                                    uiScope.launch {
                                        pagerState.animateScrollToPage(1)
                                    }
                                }
                            )
                        } else {  //选择字体卡片（正文 / 标题）
                            FontSelectionPanel(
                                viewModel = viewModel,
                                isHeadingFont = readUiEditType == ReadUiEditType.HeadingFontType,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        ReadBgSelectionDialog(context, {
            showDialog = false
        }) { type ->
            when (type) {
                1 -> {
                    viewModel.showReadBgList(true)
                }

                2 -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    } else {
                        if (PermissionHandler.hasPermissions(context)) {
                            imagePicker.launch("image/*")
                        } else {
                            PermissionHandler.requestPermissions(permissionLauncher)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FontSelectorRow(
    label: String,
    valueText: String,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                Text(
                    text = valueText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        colors = ListItemDefaults.colors(
            containerColor = ComposeColor.Transparent
        ),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

private fun formatFontDisplayName(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return trimmed
    if (!trimmed.contains('/') && !trimmed.contains('_')) return trimmed
    val parts = trimmed.split('/').filter { it.isNotBlank() }
    val familyPart = parts.firstOrNull().orEmpty()
        .split('_', '-')
        .filter { it.isNotBlank() }
        .joinToString(" ") { word ->
            if (word.length <= 2 && word.all { it.isLetter() }) word.uppercase()
            else word.replaceFirstChar { it.uppercaseChar() }
        }
    val variantPart = parts.drop(1).firstOrNull().orEmpty()
        .split('_', '-')
        .filter { it.isNotBlank() }
        .joinToString(" ") { it.replaceFirstChar { ch -> ch.uppercaseChar() } }
    return if (variantPart.isNotBlank() && !variantPart.equals("Regular", ignoreCase = true)) {
        "$familyPart · $variantPart"
    } else {
        familyPart.ifBlank { trimmed }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

private data class SystemFontItem(
    val name: String,
    val displayNameRes: Int,
)

@Composable
private fun FontSelectionPanel(
    viewModel: MainReadViewModel,
    isHeadingFont: Boolean = false,
) {
    val navController = LocalNavController.current
    val readerPreferences by viewModel.readerPreferences.collectAsStateWithLifecycle()
    val downloadedFonts by viewModel.downloadedFonts.collectAsStateWithLifecycle()
    val isImporting by viewModel.isImporting.collectAsStateWithLifecycle()
    var expandedFontIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var previousDownloadedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showImportDialog by remember { mutableStateOf(false) }

    LaunchedEffect(downloadedFonts) {
        val currentIds = downloadedFonts.map { it.catalogItem.id }.toSet()
        if (previousDownloadedIds != currentIds) {
            val newIds = currentIds - previousDownloadedIds
            if (newIds.isNotEmpty()) {
                expandedFontIds = expandedFontIds + newIds
            }
            expandedFontIds = expandedFontIds.intersect(currentIds)
            previousDownloadedIds = currentIds
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: android.net.Uri? ->
        uri?.let { viewModel.importFontFile(it) }
    }

    val importDirLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: android.net.Uri? ->
        uri?.let { viewModel.importFontDirectory(it) }
    }

    val systemFonts = remember {
        listOf(
            SystemFontItem("serif", R.string.font_serif),
            SystemFontItem("sans_serif", R.string.font_sans_serif),
            SystemFontItem("monospace", R.string.font_monospace),
        )
    }

    val activeFont = if (isHeadingFont) readerPreferences.headingFont else readerPreferences.font
    val activeVariant = if (isHeadingFont) readerPreferences.headingFontVariant else readerPreferences.fontVariant

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isHeadingFont) {
                item(key = "match_body_font") {
                    SystemFontCard(
                        displayName = stringResource(R.string.heading_font_match_body),
                        badgeText = stringResource(R.string.body_font),
                        isSelected = readerPreferences.headingFont.isBlank(),
                        onSelect = { viewModel.selectHeadingMatchBodyFont() }
                    )
                }
            }

            item {
                SectionHeader(title = stringResource(R.string.system_fonts))
            }

            items(
                items = systemFonts,
                key = { it.name }
            ) { font ->
                SystemFontCard(
                    displayName = stringResource(font.displayNameRes),
                    isSelected = activeFont == font.name,
                    onSelect = {
                        if (isHeadingFont) {
                            viewModel.selectHeadingSystemFont(font.name)
                        } else {
                            viewModel.selectSystemFont(font.name)
                        }
                    }
                )
            }

            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Spacer(modifier = Modifier.height(4.dp))
                    SectionHeader(title = stringResource(R.string.loaded_font))
                    Spacer(modifier = Modifier.weight(1f))

                    TextButton(
                        onClick = {
                            if (!isImporting) showImportDialog = true
                        },
                        colors = ButtonDefaults.textButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.load),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            if (downloadedFonts.isNotEmpty()) {
                items(
                    items = downloadedFonts,
                    key = { it.catalogItem.id }
                ) { fontItem ->
                    DownloadedFontCard(
                        fontItem = fontItem,
                        isExpanded = fontItem.catalogItem.id in expandedFontIds,
                        isSelected = activeFont == fontItem.localDir,
                        currentVariant = if (activeFont == fontItem.localDir) activeVariant else null,
                        onSelect = { variant ->
                            fontItem.localDir?.let { dir ->
                                if (isHeadingFont) {
                                    viewModel.selectHeadingDownloadedFont(dir, variant)
                                } else {
                                    viewModel.selectDownloadedFont(dir, variant)
                                }
                            }
                        },
                        onToggleExpand = {
                            expandedFontIds = if (fontItem.catalogItem.id in expandedFontIds) {
                                expandedFontIds - fontItem.catalogItem.id
                            } else {
                                expandedFontIds + fontItem.catalogItem.id
                            }
                        }
                    )
                }
            }
//            item {
//                Spacer(modifier = Modifier.height(4.dp))
//                ListItem(
//                    headlineContent = {
//                        Text(stringResource(R.string.import_font))
//                    },
//                    trailingContent = {
//                        Icon(
//                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
//                            contentDescription = null
//                        )
//                    },
//                    colors = ListItemDefaults.colors(
//                        containerColor = ComposeColor.Transparent
//                    ),
//                    modifier = Modifier.clickable {
//                        if (!isImporting) showImportDialog = true
//                    }
//                )
//            }
//
//            item {
//                Spacer(modifier = Modifier.height(4.dp))
//                ListItem(
//                    headlineContent = {
//                        Text(stringResource(R.string.load_more_fonts))
//                    },
//                    trailingContent = {
//                        Icon(
//                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
//                            contentDescription = null
//                        )
//                    },
//                    colors = ListItemDefaults.colors(
//                        containerColor = ComposeColor.Transparent
//                    ),
//                    modifier = Modifier.clickable {
//                        navController.navigate(Screens.FontManagementScreen.route)
//                    }
//                )
//            }
        }

        if (showImportDialog) {
            FontImportModeDialog(
                onDismiss = { showImportDialog = false },
                onSelectFile = {
                    importFileLauncher.launch(arrayOf("*/*"))
                },
                onSelectDirectory = {
                    try {
                        importDirLauncher.launch(null)
                    } catch (_: ActivityNotFoundException) {
                        ToastUtil.show(R.string.no_file_manager_found)
                    }
                }
            )
        }

        if (isImporting) {
            LoadingPanel(text = stringResource(R.string.font_importing))
        }
    }
}

@Composable
private fun SystemFontCard(
    displayName: String,
    isSelected: Boolean,
    onSelect: () -> Unit,
    badgeText: String = stringResource(R.string.system_default),
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect() },
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected)
                MaterialTheme.colorScheme.primaryContainer
            else
                MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = badgeText,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            if (isSelected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
        }
    }
}

@Composable
private fun DownloadedFontCard(
    fontItem: FontListItem,
    isExpanded: Boolean,
    isSelected: Boolean,
    currentVariant: String?,
    onSelect: (String) -> Unit,
    onToggleExpand: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected)
                MaterialTheme.colorScheme.primaryContainer
            else
                MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (fontItem.totalVariants > 1) {
                            onToggleExpand()
                        } else {
                            onSelect(fontItem.catalogItem.variants.firstOrNull()?.variant ?: "regular")
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = fontItem.catalogItem.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier.padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (fontItem.source == "import") {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = stringResource(R.string.import_source),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = fontItem.catalogItem.category,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = fontItem.catalogItem.language,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }

                if (isSelected) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }

                if (fontItem.totalVariants > 1) {
                    Icon(
                        if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (isExpanded) "Collapse" else "Expand"
                    )
                }
            }

            if (fontItem.totalVariants > 1) {
                AnimatedVisibility(visible = isExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        HorizontalDivider(modifier = Modifier.padding(bottom = 8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            fontItem.catalogItem.variants.forEach { variantItem ->
                                val variantSelected = currentVariant == variantItem.variant
                                FilterChip(
                                    selected = variantSelected,
                                    onClick = { onSelect(variantItem.variant) },
                                    label = { Text(variantItem.name) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                        labelColor = MaterialTheme.colorScheme.onSurface,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * ★ v11 per-book：首次开启"仅本书生效"时的淡入淡出提示 Overlay（仿 HomeScreen 的 FabGuideTooltip）。
 *
 * 用 Popup 浮层，居中显示在 BottomSheet 内容上方，点击或 3 秒后自动消失（markPerBookTipShown 关闭）。
 */
@Composable
private fun PerBookOverrideTipOverlay(onDismiss: () -> Unit) {
    var fading by remember { mutableStateOf(false) }
    val alpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (fading) 0f else 1f,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 300),
        label = "perBookTipFade"
    )
    LaunchedEffect(Unit) {
        delay(3000)
        fading = true
        delay(300)
        onDismiss()
    }
    Popup(
        alignment = Alignment.Center,
        properties = PopupProperties(
            focusable = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        )
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.inverseSurface,
            shadowElevation = 8.dp,
            modifier = Modifier
                .padding(horizontal = 32.dp)
                .graphicsLayer { this.alpha = alpha }
                .clickable {
                    fading = true
                }
        ) {
            Text(
                text = stringResource(R.string.per_book_first_tip),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.inverseOnSurface,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
    }
}

// ==== 阅读信息条设置（门禁决议：双开关 + 左中右槽位可配；滚动模式页码槽降级提示）====

private data class InfoBarSlotOption(val code: Int, val labelRes: Int)

@Composable
private fun infoBarSlotOptions(): List<InfoBarSlotOption> = listOf(
    InfoBarSlotOption(InfoBarSpec.SLOT_NONE, R.string.reader_info_bar_none),
    InfoBarSlotOption(InfoBarSpec.SLOT_CHAPTER_TITLE, R.string.reader_info_bar_chapter_title),
    InfoBarSlotOption(InfoBarSpec.SLOT_TIME, R.string.reader_info_bar_time),
    InfoBarSlotOption(InfoBarSpec.SLOT_BATTERY, R.string.reader_info_bar_battery),
    InfoBarSlotOption(InfoBarSpec.SLOT_PAGE, R.string.reader_info_bar_page),
    InfoBarSlotOption(InfoBarSpec.SLOT_TOTAL_PROGRESS, R.string.reader_info_bar_total_progress),
    InfoBarSlotOption(InfoBarSpec.SLOT_PAGE_AND_TOTAL, R.string.reader_info_bar_page_and_total),
    InfoBarSlotOption(InfoBarSpec.SLOT_BOOK_NAME, R.string.reader_info_bar_book_name),
)

@Composable
private fun InfoBarSettingsGroup(
    tip: ReadTipPreferences?,
    onUpdate: (Boolean, Boolean, InfoBarSlots, InfoBarSlots) -> Unit,
) {
    if (tip == null) return
    val options = infoBarSlotOptions()

    Column(modifier = Modifier.fillMaxWidth()) {
        // 顶部信息条
        SettingsSwitch(
            title = stringResource(R.string.reader_info_bar_header),
            checked = !tip.hideHeader,
            onCheckedChange = { on ->
                onUpdate(
                    !on, tip.hideFooter,
                    InfoBarSlots(tip.tipHeaderLeft, tip.tipHeaderMiddle, tip.tipHeaderRight),
                    InfoBarSlots(tip.tipFooterLeft, tip.tipFooterMiddle, tip.tipFooterRight)
                )
            }
        )
        if (!tip.hideHeader) {
            InfoBarSlotRow(
                label = stringResource(R.string.reader_info_bar_slot_left),
                selected = tip.tipHeaderLeft,
                options = options,
                onSelect = {
                    onUpdate(
                        tip.hideHeader, tip.hideFooter,
                        InfoBarSlots(it, tip.tipHeaderMiddle, tip.tipHeaderRight),
                        InfoBarSlots(tip.tipFooterLeft, tip.tipFooterMiddle, tip.tipFooterRight)
                    )
                }
            )
            InfoBarSlotRow(
                label = stringResource(R.string.reader_info_bar_slot_middle),
                selected = tip.tipHeaderMiddle,
                options = options,
                onSelect = {
                    onUpdate(
                        tip.hideHeader, tip.hideFooter,
                        InfoBarSlots(tip.tipHeaderLeft, it, tip.tipHeaderRight),
                        InfoBarSlots(tip.tipFooterLeft, tip.tipFooterMiddle, tip.tipFooterRight)
                    )
                }
            )
            InfoBarSlotRow(
                label = stringResource(R.string.reader_info_bar_slot_right),
                selected = tip.tipHeaderRight,
                options = options,
                onSelect = {
                    onUpdate(
                        tip.hideHeader, tip.hideFooter,
                        InfoBarSlots(tip.tipHeaderLeft, tip.tipHeaderMiddle, it),
                        InfoBarSlots(tip.tipFooterLeft, tip.tipFooterMiddle, tip.tipFooterRight)
                    )
                }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 底部信息条
        SettingsSwitch(
            title = stringResource(R.string.reader_info_bar_footer),
            checked = !tip.hideFooter,
            onCheckedChange = { on ->
                onUpdate(
                    tip.hideHeader, !on,
                    InfoBarSlots(tip.tipHeaderLeft, tip.tipHeaderMiddle, tip.tipHeaderRight),
                    InfoBarSlots(tip.tipFooterLeft, tip.tipFooterMiddle, tip.tipFooterRight)
                )
            }
        )
        if (!tip.hideFooter) {
            InfoBarSlotRow(
                label = stringResource(R.string.reader_info_bar_slot_left),
                selected = tip.tipFooterLeft,
                options = options,
                onSelect = {
                    onUpdate(
                        tip.hideHeader, tip.hideFooter,
                        InfoBarSlots(tip.tipHeaderLeft, tip.tipHeaderMiddle, tip.tipHeaderRight),
                        InfoBarSlots(it, tip.tipFooterMiddle, tip.tipFooterRight)
                    )
                }
            )
            InfoBarSlotRow(
                label = stringResource(R.string.reader_info_bar_slot_middle),
                selected = tip.tipFooterMiddle,
                options = options,
                onSelect = {
                    onUpdate(
                        tip.hideHeader, tip.hideFooter,
                        InfoBarSlots(tip.tipHeaderLeft, tip.tipHeaderMiddle, tip.tipHeaderRight),
                        InfoBarSlots(tip.tipFooterLeft, it, tip.tipFooterRight)
                    )
                }
            )
            InfoBarSlotRow(
                label = stringResource(R.string.reader_info_bar_slot_right),
                selected = tip.tipFooterRight,
                options = options,
                onSelect = {
                    onUpdate(
                        tip.hideHeader, tip.hideFooter,
                        InfoBarSlots(tip.tipHeaderLeft, tip.tipHeaderMiddle, tip.tipHeaderRight),
                        InfoBarSlots(tip.tipFooterLeft, tip.tipFooterMiddle, it)
                    )
                }
            )
        }
    }
}

@Composable
private fun InfoBarSlotRow(
    label: String,
    selected: Int,
    options: List<InfoBarSlotOption>,
    onSelect: (Int) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedOption = options.firstOrNull { it.code == selected } ?: options.first()
    val selectedLabel = stringResource(selectedOption.labelRes)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(0.4f)
        )
        Box(modifier = Modifier.weight(0.6f), contentAlignment = Alignment.CenterEnd) {
            TextButton(onClick = { expanded = true }) {
                Text(selectedLabel, style = MaterialTheme.typography.bodyMedium)
                Icon(Icons.Filled.ExpandMore, contentDescription = null)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(option.labelRes),
                                color = if (option.code == selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        },
                        onClick = {
                            expanded = false
                            if (option.code != selected) onSelect(option.code)
                        }
                    )
                }
            }
        }
    }
}