package com.wxn.reader.presentation.fonts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FontDownload
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wxn.reader.R
import com.wxn.reader.domain.use_case.font.FontListItem
import com.wxn.reader.navigation.LocalNavController
import com.wxn.reader.presentation.fonts.viewmodels.FontManagementViewModel
import com.wxn.reader.presentation.sharedComponents.ExpressiveSubPageScaffold
import com.wxn.reader.ui.theme.ExpressiveLoadingIndicator
import com.wxn.reader.ui.theme.LocalAmoledBlack
import com.wxn.reader.util.download.DownloadState
import java.util.Locale

private fun fontSegmentedShape(index: Int, count: Int): RoundedCornerShape = when {
    count <= 1 -> RoundedCornerShape(24.dp)
    index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
    index == count - 1 -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    else -> RoundedCornerShape(4.dp)
}

private fun formatFontCategory(raw: String): String {
    val normalized = raw.trim().lowercase(Locale.ROOT)
    return when (normalized) {
        "sans_serif", "sans-serif", "sansserif", "sans" -> "Sans-Serif"
        "serif" -> "Serif"
        "monospace", "mono" -> "Monospace"
        "handwriting", "script" -> "Handwriting"
        "display" -> "Display"
        "imported" -> "Imported"
        "" -> ""
        else -> normalized.replace('_', ' ').replace('-', ' ')
            .split(' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
                }
            }
    }
}

private fun formatFontLanguage(raw: String): String {
    val normalized = raw.trim().lowercase(Locale.ROOT)
    return when (normalized) {
        "zh", "zh-cn", "zh_cn", "zh-hans", "zh-hant", "chinese", "cjk" -> "Chinese"
        "ja", "jp", "japanese" -> "Japanese"
        "ar", "arabic" -> "Arabic"
        "latin" -> "Latin"
        "en", "english" -> "English"
        "ko", "korean" -> "Korean"
        "fr", "french" -> "French"
        "de", "german" -> "German"
        "es", "spanish" -> "Spanish"
        "it", "italian" -> "Italian"
        "pt", "portuguese" -> "Portuguese"
        "ru", "russian" -> "Russian"
        "hi", "hindi" -> "Hindi"
        "th", "thai" -> "Thai"
        "vi", "vietnamese" -> "Vietnamese"
        "unknown", "" -> ""
        else -> normalized.replace('_', ' ')
            .replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
            }
    }
}

private fun formatFontTagLabel(category: String, language: String): String {
    val cat = formatFontCategory(category)
    val lang = formatFontLanguage(language)
    return listOf(cat, lang).filter { it.isNotBlank() }.joinToString(" · ")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FontManagementScreen(
    viewModel: FontManagementViewModel = hiltViewModel()
) {
    val navController = LocalNavController.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val downloadStates by viewModel.downloadStates.collectAsStateWithLifecycle()
    val isAmoled = LocalAmoledBlack.current

    var fontToDelete by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.userMessage) {
        uiState.userMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearUserMessage()
        }
    }

    if (fontToDelete != null) {
        val fontItem = uiState.fonts.find { it.catalogItem.id == fontToDelete }
        AlertDialog(
            onDismissRequest = { fontToDelete = null },
            title = { Text(stringResource(R.string.delete_font)) },
            text = { Text(stringResource(R.string.delete_font_confirm, fontItem?.catalogItem?.displayName.orEmpty())) },
            confirmButton = {
                TextButton(onClick = {
                    fontToDelete?.let { viewModel.deleteFont(it) }
                    fontToDelete = null
                }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { fontToDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    val listState = rememberLazyListState()
    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8
        }
    }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val cardColor = if (isAmoled) Color(0xFF101014) else MaterialTheme.colorScheme.surfaceContainerLow

    ExpressiveSubPageScaffold(
        title = stringResource(R.string.font_management),
        onBack = { navController.popBackStack() },
        isScrolled = isScrolled,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { topContentPadding ->
        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = topContentPadding),
                    contentAlignment = Alignment.Center
                ) {
                    ExpressiveLoadingIndicator()
                }
            }

            uiState.fonts.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = 24.dp,
                            top = topContentPadding + 16.dp,
                            end = 24.dp,
                            bottom = navBottom + 32.dp,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = cardColor,
                        shadowElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                shadowElevation = 0.dp,
                                modifier = Modifier.size(56.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.FontDownload,
                                        contentDescription = null,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.font_management),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = stringResource(R.string.download_fonts),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        top = topContentPadding + 8.dp,
                        end = 16.dp,
                        bottom = navBottom + 32.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    itemsIndexed(
                        items = uiState.fonts,
                        key = { _, item -> item.catalogItem.id }
                    ) { index, fontItem ->
                        val isSelected = viewModel.isFontSelected(fontItem.catalogItem.id)
                        FontCard(
                            fontItem = fontItem,
                            shape = fontSegmentedShape(index, uiState.fonts.size),
                            baseCardColor = cardColor,
                            isAmoled = isAmoled,
                            isExpanded = uiState.expandedFontId == fontItem.catalogItem.id,
                            isSelected = isSelected,
                            currentVariant = if (isSelected) uiState.currentVariant else null,
                            downloadState = downloadStates[fontItem.catalogItem.id],
                            onDownload = { viewModel.downloadFont(fontItem.catalogItem.id) },
                            onDelete = { fontToDelete = fontItem.catalogItem.id },
                            onToggleExpand = { viewModel.toggleExpand(fontItem.catalogItem.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FontCard(
    fontItem: FontListItem,
    shape: RoundedCornerShape,
    baseCardColor: Color,
    isAmoled: Boolean,
    isExpanded: Boolean,
    isSelected: Boolean,
    currentVariant: String?,
    downloadState: DownloadState?,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
    onToggleExpand: () -> Unit,
) {
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (isAmoled) 0.45f else 0.72f)
    } else {
        baseCardColor
    }
    val readableTag = remember(fontItem.catalogItem.category, fontItem.catalogItem.language) {
        formatFontTagLabel(fontItem.catalogItem.category, fontItem.catalogItem.language)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = containerColor,
        shadowElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    shadowElevation = 0.dp,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Outlined.FontDownload,
                            contentDescription = if (isSelected) stringResource(R.string.cd_selected) else null,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = fontItem.catalogItem.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (readableTag.isNotBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            shadowElevation = 0.dp,
                        ) {
                            Text(
                                text = readableTag,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    when {
                        downloadState?.isPendingDownload == true -> {
                            Box(
                                modifier = Modifier.size(40.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                ExpressiveLoadingIndicator(
                                    modifier = Modifier.size(26.dp),
                                    strokeWidth = 2.5.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = ProgressIndicatorDefaults.circularDeterminateTrackColor,
                                )
                            }
                        }

                        downloadState?.isDownloading == true -> {
                            Box(
                                modifier = Modifier.size(40.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                ExpressiveLoadingIndicator(
                                    progress = { downloadState.progress },
                                    modifier = Modifier.size(26.dp),
                                    strokeWidth = 2.5.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = ProgressIndicatorDefaults.circularDeterminateTrackColor,
                                )
                            }
                        }

                        downloadState?.error != null -> {
                            Text(
                                text = stringResource(R.string.download_failed_status),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1,
                            )
                            Surface(
                                onClick = onDownload,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                shadowElevation = 0.dp,
                                modifier = Modifier.size(40.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = stringResource(R.string.cd_retry),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }

                        fontItem.isDownloaded -> {
                            Surface(
                                onClick = onDelete,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                shadowElevation = 0.dp,
                                modifier = Modifier.size(40.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = stringResource(R.string.cd_delete),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }

                        else -> {
                            Surface(
                                onClick = onDownload,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                shadowElevation = 0.dp,
                                modifier = Modifier.size(40.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = stringResource(R.string.cd_download),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (fontItem.totalVariants > 1) {
                        Surface(
                            onClick = onToggleExpand,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            shadowElevation = 0.dp,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = if (isExpanded) {
                                        stringResource(R.string.cd_collapse)
                                    } else {
                                        stringResource(R.string.cd_expand)
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (fontItem.totalVariants > 1) {
                androidx.compose.animation.AnimatedVisibility(visible = isExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 68.dp, end = 16.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            fontItem.catalogItem.variants.forEach { variantItem ->
                                val variantSelected = currentVariant == variantItem.variant
                                Surface(
                                    shape = CircleShape,
                                    color = if (variantSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    },
                                    contentColor = if (variantSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    shadowElevation = 0.dp,
                                ) {
                                    Text(
                                        text = variantItem.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (variantSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}