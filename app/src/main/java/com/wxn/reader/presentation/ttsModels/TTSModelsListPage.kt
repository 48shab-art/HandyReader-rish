package com.wxn.reader.presentation.ttsModels

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownloadDone
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wxn.base.util.Logger
import com.wxn.base.util.toLocale
import com.wxn.reader.R
import com.wxn.reader.domain.model.TTSModelData
import com.wxn.reader.navigation.LocalNavController
import com.wxn.reader.presentation.sharedComponents.ExpressiveSubPageScaffold
import com.wxn.reader.presentation.ttsModels.viewmodels.ModelCardShowType
import com.wxn.reader.presentation.ttsModels.viewmodels.TTSModelsListViewModel
import com.wxn.reader.ui.theme.ExpressiveLoadingIndicator
import com.wxn.reader.ui.theme.LocalAmoledBlack
import com.wxn.reader.util.HeightSpace
import com.wxn.reader.util.download.DownloadState
import com.wxn.reader.util.tts.displayLocales
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.math.roundToInt

@Composable
private fun modelIsAmoled(): Boolean =
    LocalAmoledBlack.current || MaterialTheme.colorScheme.background == Color.Black

@Composable
private fun modelCardColor(): Color =
    if (modelIsAmoled()) Color(0xFF101014) else MaterialTheme.colorScheme.surfaceContainerLow

@Composable
private fun modelNestedColor(): Color =
    if (modelIsAmoled()) Color(0xFF16161B) else MaterialTheme.colorScheme.surfaceContainer

private fun modelSegmentedShape(index: Int, count: Int): RoundedCornerShape {
    val outer = 24.dp
    val inner = 4.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(outer, outer, inner, inner)
        index == count - 1 -> RoundedCornerShape(inner, inner, outer, outer)
        else -> RoundedCornerShape(inner)
    }
}

private val VERSION_PREFIX_REGEX = Regex("^v(\\d+)_(\\d+)[-_](.+)$", RegexOption.IGNORE_CASE)
private val VERSION_SUFFIX_REGEX = Regex("v(\\d+)_(\\d+)", RegexOption.IGNORE_CASE)
private val LOCALE_PREFIX_REGEX = Regex("^[a-z]{2}[-_][A-Z]{2}[-_]")

private fun formatReadableModelTitle(rawName: String): String {
    val trimmed = rawName.trim()
    if (trimmed.isEmpty()) return rawName

    // Handle names like "v0_19-kLegacy" -> "KLegacy v0.19"
    VERSION_PREFIX_REGEX.matchEntire(trimmed)?.let { match ->
        val major = match.groupValues[1]
        val minor = match.groupValues[2]
        val body = cleanModelWords(match.groupValues[3])
        return "$body v$major.$minor"
    }

    var working = trimmed
        .removePrefix("vits-piper-")
        .removePrefix("vits-coqui-")
        .removePrefix("vits-mimic3-")
        .removePrefix("vits-")
        .removePrefix("kokoro-")
        .let { cleaned ->
            if (trimmed.startsWith("kokoro-", ignoreCase = true)) "Kokoro $cleaned" else cleaned
        }

    // Remove raw locale prefix like "en_US-" when already shown in language subtitle
    working = LOCALE_PREFIX_REGEX.replace(working, "")

    // Convert "v1_0" -> "v1.0"
    working = VERSION_SUFFIX_REGEX.replace(working) { m -> "v${m.groupValues[1]}.${m.groupValues[2]}" }

    return cleanModelWords(working)
}

private fun cleanModelWords(raw: String): String {
    return raw
        .split('-', '_', ' ')
        .filter { it.isNotBlank() }
        .joinToString(" ") { token ->
            if (token.startsWith("v") && token.drop(1).all { it.isDigit() || it == '.' }) {
                token
            } else if (token.length <= 2 && token.all { it.isUpperCase() }) {
                token
            } else {
                token.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
                }
            }
        }
        .ifBlank { raw }
}

private fun formatModelLanguages(model: TTSModelData): String {
    val raw = model.displayLocales()
        .split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    return if (raw.isEmpty()) model.locale else raw.joinToString(" · ")
}

private fun formatSizeLicencePill(model: TTSModelData): String {
    val sizePart = model.size.trim()
    val licencePart = model.license?.trim().orEmpty()
    return when {
        sizePart.isNotEmpty() && licencePart.isNotEmpty() -> "$sizePart · $licencePart"
        sizePart.isNotEmpty() -> sizePart
        licencePart.isNotEmpty() -> licencePart
        else -> ""
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TTSModelsListPage(
    viewModel: TTSModelsListViewModel = hiltViewModel(),
) {
    val navNavigator = LocalNavController.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val downloadStates by viewModel.downloadStates.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val showBaseModelDownloadDailog by viewModel.showBaseModelDownloadDailog.collectAsStateWithLifecycle()
    val showBaseModelDownloadMission by viewModel.showBaseModelDownloadMission.collectAsStateWithLifecycle()
    val showModelCard by viewModel.showModelCard.collectAsStateWithLifecycle()

    var showDeleteDialog by remember { mutableStateOf(false) }
    var pendingDeleteModel by remember { mutableStateOf<TTSModelData?>(null) }

    val shouldLoadMore = remember {
        derivedStateOf {
            val lastVisibleItem = listState.layoutInfo.visibleItemsInfo.lastOrNull()
            lastVisibleItem != null && lastVisibleItem.index >= uiState.modelList.size - 4
        }
    }
    LaunchedEffect(shouldLoadMore.value) {
        if (shouldLoadMore.value && !uiState.isLoadingMore) {
            viewModel.loadMoreModels()
        }
    }

    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8
        }
    }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    ExpressiveSubPageScaffold(
        title = stringResource(R.string.tts_model_management),
        onBack = { navNavigator.navigateUp() },
        isScrolled = isScrolled,
    ) { topContentPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topContentPadding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
            ) {
                Spacer(Modifier.height(6.dp))

                androidx.compose.animation.AnimatedVisibility(visible = showBaseModelDownloadMission) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.base_model),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            uiState.downloadBaseModels.forEachIndexed { idx, (name, _, status) ->
                                Surface(
                                    shape = modelSegmentedShape(idx, uiState.downloadBaseModels.size),
                                    color = modelCardColor(),
                                    shadowElevation = 0.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 52.dp)
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Memory,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        Text(
                                            text = name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (status.isCompleted && status.isExtracting) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        } else {
                                            downloadStates[name]?.let { downloadState ->
                                                if (downloadState.isDownloading) {
                                                    if (downloadState.progress <= 0f) {
                                                        ExpressiveLoadingIndicator(
                                                            modifier = Modifier.size(22.dp),
                                                            strokeWidth = 2.dp,
                                                        )
                                                    } else {
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = MaterialTheme.colorScheme.primaryContainer,
                                                            shadowElevation = 0.dp,
                                                        ) {
                                                            Text(
                                                                text = "${(downloadState.progress * 100).toInt()}%",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.Bold,
                                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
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
                    }
                }

                when {
                    uiState.isLoading && uiState.modelList.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            ExpressiveLoadingIndicator()
                        }
                    }

                    uiState.modelList.isEmpty() && uiState.error == null -> {
                        ModelEmptyStateCard(
                            icon = Icons.Outlined.CloudDownload,
                            title = stringResource(R.string.no_data),
                            subtitle = "Pull or refresh to check available offline neural voices.",
                        )
                    }

                    !uiState.isLoading && uiState.modelList.isEmpty() -> {
                        ModelEmptyStateCard(
                            icon = Icons.Default.ErrorOutline,
                            title = stringResource(R.string.unknown_error),
                            subtitle = uiState.error.orEmpty().ifBlank { stringResource(R.string.unknown_error) },
                            actionLabel = stringResource(R.string.refresh),
                            onAction = { viewModel.loadModels() },
                        )
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(bottom = navBottom + 32.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            itemsIndexed(
                                items = uiState.modelList,
                                key = { _, model -> model.name },
                            ) { index, model ->
                                val itemShape = modelSegmentedShape(index, uiState.modelList.size)
                                val isDownloaded = uiState.downloadedModels.contains(model.name)
                                if (isDownloaded) {
                                    val needsHint = model.name in uiState.newlyDownloadedModels
                                    val isHintAnimating = remember { mutableStateOf(false) }
                                    val hintOffset = remember { Animatable(0f) }
                                    val density = LocalDensity.current

                                    val dismissState = rememberSwipeToDismissBoxState(
                                        confirmValueChange = { dismissValue ->
                                            if (!isHintAnimating.value &&
                                                dismissValue == SwipeToDismissBoxValue.EndToStart
                                            ) {
                                                pendingDeleteModel = model
                                                showDeleteDialog = true
                                                false
                                            } else {
                                                false
                                            }
                                        },
                                        positionalThreshold = { it * 0.4f },
                                    )

                                    LaunchedEffect(needsHint) {
                                        if (!needsHint) return@LaunchedEffect
                                        withTimeoutOrNull(30_000L) {
                                            snapshotFlow {
                                                listState.isScrollInProgress to
                                                    listState.layoutInfo.visibleItemsInfo.any { it.key == model.name }
                                            }.first { (scrolling, visible) ->
                                                !scrolling && visible
                                            }

                                            isHintAnimating.value = true
                                            val targetPx = with(density) { (-80.dp).toPx() }
                                            delay(500)
                                            hintOffset.animateTo(targetPx, tween(300))
                                            delay(1000)
                                            hintOffset.animateTo(0f, tween(300))
                                            isHintAnimating.value = false
                                            viewModel.clearHintAnimation(model.name, true)
                                        } ?: run {
                                            viewModel.clearHintAnimation(model.name, false)
                                            return@LaunchedEffect
                                        }
                                    }

                                    SwipeToDismissBox(
                                        state = dismissState,
                                        modifier = Modifier.clip(itemShape),
                                        enableDismissFromStartToEnd = false,
                                        enableDismissFromEndToStart = !isHintAnimating.value,
                                        backgroundContent = {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(itemShape)
                                                    .background(MaterialTheme.colorScheme.errorContainer)
                                                    .padding(horizontal = 20.dp),
                                                contentAlignment = Alignment.CenterEnd,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = stringResource(R.string.delete),
                                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                                )
                                            }
                                        },
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(itemShape)
                                                .offset {
                                                    IntOffset(hintOffset.value.roundToInt(), 0)
                                                },
                                        ) {
                                            TTSModelItem(
                                                model = model,
                                                shape = itemShape,
                                                isDownloaded = true,
                                                isExpanded = uiState.expandedModels.contains(model.name),
                                                downloadState = downloadStates[model.name],
                                                isPlayingSpeaker = uiState.currentlyPlayingSpeaker,
                                                onToggleExpansion = {
                                                    if (!isHintAnimating.value) {
                                                        viewModel.toggleModelExpansion(model.name)
                                                    }
                                                },
                                                onDownloadClick = {
                                                    if (!isHintAnimating.value) {
                                                        viewModel.downloadModel(model)
                                                    }
                                                },
                                                onPlayClick = { url ->
                                                    viewModel.playSampleVoice(url)
                                                },
                                                onPauseClick = {
                                                    viewModel.pauseSampleVoice()
                                                },
                                                onInfoClick = {
                                                    viewModel.showModelCard(model)
                                                },
                                            )
                                        }
                                    }
                                } else {
                                    TTSModelItem(
                                        model = model,
                                        shape = itemShape,
                                        isDownloaded = false,
                                        isExpanded = uiState.expandedModels.contains(model.name),
                                        downloadState = downloadStates[model.name],
                                        isPlayingSpeaker = uiState.currentlyPlayingSpeaker,
                                        onToggleExpansion = {
                                            viewModel.toggleModelExpansion(model.name)
                                        },
                                        onDownloadClick = {
                                            viewModel.downloadModel(model)
                                        },
                                        onPlayClick = { url ->
                                            viewModel.playSampleVoice(url)
                                        },
                                        onPauseClick = {
                                            viewModel.pauseSampleVoice()
                                        },
                                        onInfoClick = {
                                            viewModel.showModelCard(model)
                                        },
                                    )
                                }
                            }

                            if (uiState.isLoadingMore) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        ExpressiveLoadingIndicator(modifier = Modifier.size(32.dp))
                                    }
                                }
                            }

                            if (uiState.currentPage >= uiState.totalPages && uiState.modelList.isNotEmpty()) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 14.dp, bottom = 4.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.no_more_data),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.isLoading && uiState.modelList.isNotEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    ExpressiveLoadingIndicator()
                }
            }

            if (showModelCard != ModelCardShowType.ModelCardHidden) {
                ModelCardLayer(viewModel)
            }

            if (showBaseModelDownloadDailog) {
                AlertDialog(
                    onDismissRequest = {
                        viewModel.dismissBaseModelDownloadDialog()
                    },
                    text = {
                        Text(stringResource(R.string.download_base_model_hints))
                    },
                    confirmButton = {
                        Button(
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            onClick = {
                                viewModel.startBaseModelDownloadMission()
                                viewModel.dismissBaseModelDownloadDialog()
                            },
                        ) {
                            Text(stringResource(R.string.confirm))
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                viewModel.cancelBaseModelMission()
                                viewModel.dismissBaseModelDownloadDialog()
                            },
                        ) {
                            Text(stringResource(R.string.cancel))
                        }
                    },
                )
            }

            if (showDeleteDialog && pendingDeleteModel != null) {
                val readablePendingName = pendingDeleteModel?.let { formatReadableModelTitle(it.name) }.orEmpty()
                AlertDialog(
                    onDismissRequest = {
                        showDeleteDialog = false
                        pendingDeleteModel = null
                    },
                    title = {
                        Text(text = stringResource(R.string.delete_model))
                    },
                    text = {
                        Text(
                            text = stringResource(
                                R.string.confirm_delete_model,
                                readablePendingName,
                            ),
                        )
                    },
                    confirmButton = {
                        Button(
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                            onClick = {
                                pendingDeleteModel?.let { viewModel.deleteModel(it) }
                                showDeleteDialog = false
                                pendingDeleteModel = null
                            },
                        ) {
                            Text(text = stringResource(R.string.delete))
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                showDeleteDialog = false
                                pendingDeleteModel = null
                            },
                        ) {
                            Text(text = stringResource(R.string.cancel))
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun TTSModelItem(
    model: TTSModelData,
    shape: RoundedCornerShape,
    isDownloaded: Boolean,
    isExpanded: Boolean,
    downloadState: DownloadState?,
    isPlayingSpeaker: String?,
    onToggleExpansion: () -> Unit,
    onDownloadClick: () -> Unit,
    onPlayClick: (String) -> Unit,
    onPauseClick: () -> Unit,
    onInfoClick: () -> Unit,
) {
    val readableTitle = remember(model.name) { formatReadableModelTitle(model.name) }
    val languagesText = remember(model.locale) { formatModelLanguages(model) }
    val sizeLicenceText = remember(model.size, model.license) { formatSizeLicencePill(model) }

    Surface(
        shape = shape,
        color = modelCardColor(),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize()
                .clickable(onClick = onToggleExpansion)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            if (isDownloaded) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHighest,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RecordVoiceOver,
                        contentDescription = null,
                        tint = if (isDownloaded) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = readableTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = languagesText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (sizeLicenceText.isNotEmpty()) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                shadowElevation = 0.dp,
                            ) {
                                Text(
                                    text = sizeLicenceText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shadowElevation = 0.dp,
                        ) {
                            Text(
                                text = stringResource(R.string.num_speakers, model.speakers_num),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                // Clean tonal circular download / status button
                when {
                    downloadState?.isDownloading == true -> {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shadowElevation = 0.dp,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (downloadState.progress <= 0f) {
                                    ExpressiveLoadingIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Text(
                                        text = "${(downloadState.progress * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                    downloadState?.isExtracting == true -> {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shadowElevation = 0.dp,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                ExpressiveLoadingIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    trackColor = ProgressIndicatorDefaults.circularDeterminateTrackColor,
                                )
                            }
                        }
                    }
                    isDownloaded -> {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shadowElevation = 0.dp,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.FileDownloadDone,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(20.dp),
                                    contentDescription = "Downloaded",
                                )
                            }
                        }
                    }
                    downloadState != null -> {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shadowElevation = 0.dp,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                ExpressiveLoadingIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                )
                            }
                        }
                    }
                    else -> {
                        Surface(
                            onClick = onDownloadClick,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            shadowElevation = 0.dp,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.CloudDownload,
                                    modifier = Modifier.size(20.dp),
                                    contentDescription = stringResource(R.string.download),
                                )
                            }
                        }
                    }
                }
            }

            // Crisp unclipped Speed & Quality dot/bar meters + Info & Expand buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ModelMetricMeter(
                        label = stringResource(R.string.process_speed),
                        rating = model.processSpeed,
                    )
                    ModelMetricMeter(
                        label = stringResource(R.string.quality),
                        rating = model.quality,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        onClick = {
                            onInfoClick()
                            Logger.d("TTSModelsListPage::Item.info.click:${model.license},${model.licenseUrl}")
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        shadowElevation = 0.dp,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = "model info",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Surface(
                        onClick = onToggleExpansion,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        shadowElevation = 0.dp,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "expand or close",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            // Expanded speakers section
            androidx.compose.animation.AnimatedVisibility(visible = isExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    model.speakers.forEachIndexed { sIdx, speaker ->
                        SpeakerItem(
                            speaker = speaker,
                            shape = modelSegmentedShape(sIdx, model.speakers.size),
                            isPlaying = isPlayingSpeaker == speaker.sampleVoice,
                            onPlayClick = { onPlayClick(speaker.sampleVoice) },
                            onPauseClick = onPauseClick,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelMetricMeter(
    label: String,
    rating: Float,
    maxSegments: Int = 5,
) {
    val filledCount = rating.roundToInt().coerceIn(0, maxSegments)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(64.dp),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            repeat(maxSegments) { idx ->
                val active = idx < filledCount
                Box(
                    modifier = Modifier
                        .width(16.dp)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(
                            if (active) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainerHighest,
                        ),
                )
            }
        }
    }
}

@Composable
private fun SpeakerItem(
    speaker: com.wxn.reader.util.tts.data.Speaker,
    shape: RoundedCornerShape,
    isPlaying: Boolean,
    onPlayClick: () -> Unit,
    onPauseClick: () -> Unit,
) {
    val genderLabel = if (speaker.gender == "female") {
        stringResource(R.string.female)
    } else {
        stringResource(R.string.male)
    }
    val localeLabel = speaker.locale.toLocale()?.displayName.orEmpty()
    val meta = listOf(genderLabel, localeLabel).filter { it.isNotBlank() }.joinToString(" · ")

    Surface(
        shape = shape,
        color = modelNestedColor(),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .clickable {
                    if (isPlaying) onPauseClick() else onPlayClick()
                }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = speaker.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Surface(
                onClick = { if (isPlaying) onPauseClick() else onPlayClick() },
                shape = CircleShape,
                color = if (isPlaying) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
                contentColor = if (isPlaying) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                shadowElevation = 0.dp,
                modifier = Modifier.size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ModelEmptyStateCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = modelCardColor(),
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                FilledTonalButton(
                    onClick = onAction,
                    shape = CircleShape,
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun ModelCardLayer(viewModel: TTSModelsListViewModel) {
    val showModelCardShowType by viewModel.showModelCard.collectAsStateWithLifecycle()
    val cardInfo by viewModel.modelCardInfo.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f))
            .clickable { viewModel.hiddenModelCard() },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .heightIn(min = 200.dp, max = 420.dp)
                .clickable(interactionSource = null, indication = null) {},
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.Top,
                horizontalAlignment = Alignment.Start,
            ) {
                when (showModelCardShowType) {
                    ModelCardShowType.ModelCardError -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = "error",
                                tint = MaterialTheme.colorScheme.error,
                            )
                            Text(
                                text = cardInfo,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    ModelCardShowType.ModelCardLoadding -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            ExpressiveLoadingIndicator(
                                modifier = Modifier.size(28.dp),
                                strokeWidth = 2.dp,
                            )
                        }
                    }

                    ModelCardShowType.ModelCardShow -> {
                        Text(
                            text = stringResource(R.string.model_card),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        HeightSpace(12.dp)
                        Text(
                            text = cardInfo,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    else -> Unit
                }
            }
        }
    }
}