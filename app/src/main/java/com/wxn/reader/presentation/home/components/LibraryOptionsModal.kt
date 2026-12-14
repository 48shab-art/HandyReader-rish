package com.wxn.reader.presentation.home.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.wxn.reader.R
import com.wxn.reader.data.dto.FileType
import com.wxn.reader.data.dto.ReadingStatus
import com.wxn.reader.data.model.AppPreferences
import com.wxn.reader.data.model.Layout
import com.wxn.reader.data.model.SortOption
import com.wxn.reader.data.model.SortOrder
import com.wxn.reader.presentation.bookReader.components.modals.SettingsSwitch
import com.wxn.reader.presentation.home.HomeViewModel
import com.wxn.reader.ui.theme.M3Motion
import com.wxn.reader.ui.theme.Slider
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

enum class LibraryOptionsTab {
    SORT,
    FILTER,
    LAYOUT,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryOptionsModal(
    visible: Boolean,
    openRequestId: Int,
    appPreferences: AppPreferences,
    viewModel: HomeViewModel,
    sourceBoundsInRoot: Rect = Rect.Zero,
    initialTab: LibraryOptionsTab = LibraryOptionsTab.SORT,
    onMorphProgress: (Float) -> Unit = {},
    onDismiss: () -> Unit,
) {
    var isMounted by remember { mutableStateOf(visible) }
    var selectedTab by remember { mutableStateOf(initialTab) }
    val progress = remember { Animatable(if (visible) 1f else 0f) }
    val dragOffsetAnim = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()

    var overlayTopLeftInRoot by remember { mutableStateOf(Offset.Zero) }
    var overlaySize by remember { mutableStateOf(IntSize.Zero) }
    var targetBoundsInRoot by remember { mutableStateOf(Rect.Zero) }

    LaunchedEffect(Unit) {
        snapshotFlow { progress.value }.collect { value ->
            onMorphProgress(value.coerceIn(0f, 1f))
        }
    }

    LaunchedEffect(visible, openRequestId) {
        if (visible) {
            selectedTab = initialTab
            dragOffsetAnim.snapTo(0f)
            isMounted = true
            // Ensure target bounds are measured on first layout pass before driving the morph spring.
            var waitFrames = 0
            while (targetBoundsInRoot == Rect.Zero && waitFrames < 4) {
                withFrameNanos { }
                waitFrames++
            }
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.86f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        } else if (isMounted) {
            coroutineScope {
                launch {
                    progress.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = 0.94f,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    )
                }
                launch {
                    dragOffsetAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    )
                }
            }
            isMounted = false
            targetBoundsInRoot = Rect.Zero
            onMorphProgress(0f)
        }
    }

    if (!isMounted) return

    val density = LocalDensity.current
    val maxSheetHeight = (LocalConfiguration.current.screenHeightDp * 0.82f).dp
    val dstTopRadiusPx = with(density) { 28.dp.toPx() }
    val borderStrokePx = with(density) { 1.dp.toPx() }
    val dismissThresholdPx = with(density) { 72.dp.toPx() }
    val contentLiftMaxPx = with(density) { 28.dp.toPx() }

    val pillSurfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val sheetSurfaceColor = MaterialTheme.colorScheme.surfaceContainerLow
    val outlineColor = MaterialTheme.colorScheme.outlineVariant

    val shellPath = remember { Path() }

    fun resolveLocalSourceRect(): Rect {
        if (sourceBoundsInRoot != Rect.Zero) {
            return sourceBoundsInRoot.translate(-overlayTopLeftInRoot.x, -overlayTopLeftInRoot.y)
        }
        val w = overlaySize.width.toFloat().coerceAtLeast(1f)
        val h = overlaySize.height.toFloat().coerceAtLeast(1f)
        val fallbackW = with(density) { 270.dp.toPx() }.coerceAtMost(w * 0.82f)
        val fallbackH = with(density) { 70.dp.toPx() }
        val bottomMargin = with(density) { 28.dp.toPx() }
        return Rect(
            left = (w - fallbackW) / 2f,
            top = h - bottomMargin - fallbackH,
            right = (w + fallbackW) / 2f,
            bottom = h - bottomMargin,
        )
    }

    fun resolveLocalTargetRect(): Rect {
        if (targetBoundsInRoot != Rect.Zero) {
            return targetBoundsInRoot.translate(-overlayTopLeftInRoot.x, -overlayTopLeftInRoot.y)
        }
        val w = overlaySize.width.toFloat().coerceAtLeast(1f)
        val h = overlaySize.height.toFloat().coerceAtLeast(1f)
        val targetW = with(density) { 560.dp.toPx() }.coerceAtMost(w)
        val targetH = with(density) { 420.dp.toPx() }.coerceAtMost(h * 0.8f)
        return Rect(
            left = (w - targetW) / 2f,
            top = h - targetH,
            right = (w + targetW) / 2f,
            bottom = h,
        )
    }

    val morphClipShape = remember(dstTopRadiusPx) {
        MorphRoundRectShape(
            rectProvider = { size ->
                val p = progress.value
                val localSrc = resolveLocalSourceRect()
                val localDst = resolveLocalTargetRect()
                val l = (lerpFloat(localSrc.left, localDst.left, p) - localDst.left).coerceIn(0f, size.width)
                val t = (lerpFloat(localSrc.top, localDst.top, p) - localDst.top).coerceIn(0f, size.height)
                val r = (lerpFloat(localSrc.right, localDst.right, p) - localDst.left).coerceIn(l, size.width)
                val b = (lerpFloat(localSrc.bottom, localDst.bottom, p) - localDst.top).coerceIn(t, size.height)
                Rect(l, t, r, b)
            },
            topRadiusPx = {
                val clampedP = progress.value.coerceIn(0f, 1f)
                val srcRadius = resolveLocalSourceRect().height / 2f
                lerpFloat(srcRadius, dstTopRadiusPx, clampedP).coerceAtLeast(0f)
            },
            bottomRadiusPx = {
                val clampedP = progress.value.coerceIn(0f, 1f)
                val srcRadius = resolveLocalSourceRect().height / 2f
                lerpFloat(srcRadius, 0f, clampedP).coerceAtLeast(0f)
            },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                overlayTopLeftInRoot = coords.positionInRoot()
            }
            .onSizeChanged { size ->
                overlaySize = size
            },
    ) {
        // Lightweight GPU-only scrim (no live blur)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val clampedP = progress.value.coerceIn(0f, 1f)
                    val dstH = resolveLocalTargetRect().height.coerceAtLeast(1f)
                    val dragFade = (1f - (dragOffsetAnim.value / (dstH * 0.85f))).coerceIn(0f, 1f)
                    alpha = 0.45f * clampedP * dragFade
                }
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTapGestures { onDismiss() }
                },
        )

        // GPU-friendly container transform shell morphing from floating pill bounds to sheet bounds
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = (progress.value / 0.12f).coerceIn(0f, 1f)
                },
        ) {
            if (targetBoundsInRoot == Rect.Zero) return@Canvas
            val p = progress.value
            val clampedP = p.coerceIn(0f, 1f)
            val localSrc = resolveLocalSourceRect()
            val localDst = resolveLocalTargetRect()
            val dragY = dragOffsetAnim.value * clampedP

            val left = lerpFloat(localSrc.left, localDst.left, p)
            val top = lerpFloat(localSrc.top, localDst.top, p) + dragY
            val right = lerpFloat(localSrc.right, localDst.right, p)
            val bottom = lerpFloat(localSrc.bottom, localDst.bottom, p) + dragY

            val srcRadius = localSrc.height / 2f
            val topRadius = lerpFloat(srcRadius, dstTopRadiusPx, clampedP).coerceAtLeast(0f)
            val bottomRadius = lerpFloat(srcRadius, 0f, clampedP).coerceAtLeast(0f)

            shellPath.reset()
            shellPath.addRoundRect(
                RoundRect(
                    left = left,
                    top = top,
                    right = right,
                    bottom = bottom,
                    topLeftCornerRadius = CornerRadius(topRadius),
                    topRightCornerRadius = CornerRadius(topRadius),
                    bottomRightCornerRadius = CornerRadius(bottomRadius),
                    bottomLeftCornerRadius = CornerRadius(bottomRadius),
                )
            )
            val fillColor = lerp(pillSurfaceColor, sheetSurfaceColor, clampedP)
            val strokeColor = outlineColor.copy(alpha = lerpFloat(0.45f, 0.28f, clampedP))
            drawPath(path = shellPath, color = fillColor)
            drawPath(
                path = shellPath,
                color = strokeColor,
                style = Stroke(width = borderStrokePx),
            )
        }

        // Sheet content laid out once at target width/height and revealed via GPU transforms + clip
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .onGloballyPositioned { coords ->
                    targetBoundsInRoot = coords.boundsInRoot()
                }
                .graphicsLayer {
                    val clampedP = progress.value.coerceIn(0f, 1f)
                    translationY = dragOffsetAnim.value * clampedP
                    if (clampedP < 0.99f && targetBoundsInRoot != Rect.Zero) {
                        clip = true
                        shape = morphClipShape
                    }
                }
                .pointerInput(Unit) {
                    // Consume taps inside the sheet so they don't dismiss via the scrim behind it.
                    detectTapGestures { }
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val p = progress.value
                        val clampedP = p.coerceIn(0f, 1f)
                        alpha = ((p - 0.14f) / 0.48f).coerceIn(0f, 1f)
                        val scale = lerpFloat(0.90f, 1f, clampedP)
                        scaleX = scale
                        scaleY = scale
                        translationY = (1f - clampedP) * contentLiftMaxPx
                    }
                    .animateContentSize(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium,
                        )
                    )
                    .navigationBarsPadding()
                    .padding(bottom = 20.dp),
            ) {
                // Draggable header (drag handle + Sort | Filter | Layout segmented tabs)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    if (dragOffsetAnim.value >= dismissThresholdPx) {
                                        onDismiss()
                                    } else {
                                        coroutineScope.launch {
                                            dragOffsetAnim.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                                    stiffness = Spring.StiffnessMedium,
                                                ),
                                            )
                                        }
                                    }
                                },
                                onDragCancel = {
                                    coroutineScope.launch {
                                        dragOffsetAnim.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMedium,
                                            ),
                                        )
                                    }
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    val next = (dragOffsetAnim.value + dragAmount).coerceAtLeast(0f)
                                    if (next > 0f || dragOffsetAnim.value > 0f) {
                                        change.consume()
                                        coroutineScope.launch {
                                            dragOffsetAnim.snapTo(next)
                                        }
                                    }
                                },
                            )
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 12.dp, bottom = 12.dp)
                            .width(36.dp)
                            .height(4.dp)
                            .background(
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                                shape = CircleShape,
                            ),
                    )

                    val tabEntries = listOf(
                        LibraryOptionsTab.SORT to stringResource(R.string.sort),
                        LibraryOptionsTab.FILTER to stringResource(R.string.filter),
                        LibraryOptionsTab.LAYOUT to stringResource(R.string.layout_tab),
                    )
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                    ) {
                        tabEntries.forEachIndexed { index, (tab, label) ->
                            SegmentedButton(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = tabEntries.size,
                                ),
                            ) {
                                Text(
                                    text = label,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        fadeIn(tween(M3Motion.Duration.SHORT)) togetherWith
                            fadeOut(tween(M3Motion.Duration.SHORT))
                    },
                    label = "libraryOptionsTabContent",
                ) { tab ->
                    when (tab) {
                        LibraryOptionsTab.SORT -> UnifiedSortContent(appPreferences, viewModel)
                        LibraryOptionsTab.FILTER -> UnifiedFilterContent(appPreferences, viewModel)
                        LibraryOptionsTab.LAYOUT -> UnifiedLayoutContent(appPreferences, viewModel)
                    }
                }
            }
        }
    }
}

private class MorphRoundRectShape(
    private val rectProvider: (Size) -> Rect,
    private val topRadiusPx: () -> Float,
    private val bottomRadiusPx: () -> Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val rect = rectProvider(size)
        val topR = CornerRadius(topRadiusPx())
        val bottomR = CornerRadius(bottomRadiusPx())
        return Outline.Rounded(
            RoundRect(
                left = rect.left,
                top = rect.top,
                right = rect.right,
                bottom = rect.bottom,
                topLeftCornerRadius = topR,
                topRightCornerRadius = topR,
                bottomRightCornerRadius = bottomR,
                bottomLeftCornerRadius = bottomR,
            )
        )
    }
}

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

@Composable
private fun UnifiedSortContent(
    appPreferences: AppPreferences,
    viewModel: HomeViewModel,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val sortOrders = listOf(
            SortOrder.ASCENDING to Icons.Rounded.ArrowUpward,
            SortOrder.DESCENDING to Icons.Rounded.ArrowDownward,
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            sortOrders.forEachIndexed { index, (sortOrder, icon) ->
                val label = sortOrder.name
                    .lowercase(Locale.getDefault())
                    .replaceFirstChar { it.uppercase(Locale.getDefault()) }
                SegmentedButton(
                    selected = appPreferences.sortOrder == sortOrder,
                    onClick = {
                        val newPrefs = appPreferences.copy(sortOrder = sortOrder)
                        viewModel.updateAppPreferences(newPrefs)
                        viewModel.sortBooks(appPreferences.sortBy, sortOrder, newPrefs)
                    },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = sortOrders.size,
                    ),
                    icon = {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                ) {
                    Text(text = label, maxLines = 1, softWrap = false)
                }
            }
        }

        val sortOptions = listOf(
            SortOption.LAST_ADDED to stringResource(R.string.last_added),
            SortOption.LAST_OPENED to stringResource(R.string.last_opened),
            SortOption.TITLE to stringResource(R.string.title),
            SortOption.AUTHOR to stringResource(R.string.author),
            SortOption.RATING to stringResource(R.string.rating),
            SortOption.PROGRESSION to stringResource(R.string.progression),
        )

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                sortOptions.forEachIndexed { index, (option, label) ->
                    val isSelected = appPreferences.sortBy == option
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val newPrefs = appPreferences.copy(sortBy = option)
                                viewModel.updateAppPreferences(newPrefs)
                                viewModel.sortBooks(option, appPreferences.sortOrder, newPrefs)
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.weight(1f),
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    if (index < sortOptions.lastIndex) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnifiedFilterContent(
    appPreferences: AppPreferences,
    viewModel: HomeViewModel,
) {
    val hasActiveFilters = appPreferences.readingStatus.isNotEmpty() || appPreferences.fileTypes.isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (hasActiveFilters) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                TextButton(
                    onClick = {
                        viewModel.updateAppPreferences(
                            appPreferences.copy(
                                readingStatus = emptySet(),
                                fileTypes = emptySet(),
                            )
                        )
                    },
                    colors = ButtonDefaults.textButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.reset),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.reading_status),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    ReadingStatus.NOT_STARTED to stringResource(R.string.not_started),
                    ReadingStatus.IN_PROGRESS to stringResource(R.string.in_progress),
                    ReadingStatus.FINISHED to stringResource(R.string.finished),
                ).forEach { (readingStatus, label) ->
                    val isSelected = readingStatus in appPreferences.readingStatus
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.filterBooks(readingStatus) },
                        label = { Text(text = label) },
                        leadingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else {
                            null
                        },
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.file_type),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    FileType.EPUB to "EPUB",
                    FileType.PDF to "PDF",
                    FileType.AUDIOBOOK to stringResource(R.string.audio_books),
                ).forEach { (fileType, label) ->
                    val isSelected = fileType in appPreferences.fileTypes
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.filterBooks(fileType) },
                        label = { Text(text = label) },
                        leadingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun UnifiedLayoutContent(
    appPreferences: AppPreferences,
    viewModel: HomeViewModel,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.layout, appPreferences.homeLayout),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(
                onClick = { viewModel.resetLayoutPreferences() },
                colors = ButtonDefaults.textButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.reset),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }

        val layouts = listOf(
            Layout.Grid to stringResource(R.string.grid_layout),
            Layout.List to stringResource(R.string.list_layout),
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            layouts.forEachIndexed { index, (layout, label) ->
                val isSelected = appPreferences.homeLayout == layout ||
                    (appPreferences.homeLayout == Layout.CoverOnly && layout == Layout.Grid)
                SegmentedButton(
                    selected = isSelected,
                    onClick = {
                        viewModel.updateAppPreferences(appPreferences.copy(homeLayout = layout))
                    },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = layouts.size,
                    ),
                    icon = {
                        Icon(
                            imageVector = if (layout == Layout.Grid) {
                                Icons.Rounded.GridView
                            } else {
                                Icons.Outlined.ViewAgenda
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                ) {
                    Text(text = label, maxLines = 1, softWrap = false)
                }
            }
        }

        AnimatedVisibility(
            visible = appPreferences.homeLayout == Layout.Grid || appPreferences.homeLayout == Layout.CoverOnly,
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.grid_count, appPreferences.gridCount),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                    )
                    Slider(
                        value = appPreferences.gridCount.toFloat(),
                        onValueChange = { newValue ->
                            val updatedValue = newValue.roundToInt().coerceIn(2, 5)
                            viewModel.updateAppPreferences(
                                appPreferences.copy(gridCount = updatedValue)
                            )
                        },
                        valueRange = 2f..5f,
                        steps = 2,
                    )
                    SettingsSwitch(
                        title = stringResource(R.string.cover_only),
                        checked = appPreferences.homeLayout == Layout.CoverOnly,
                        onCheckedChange = { newValue ->
                            viewModel.updateAppPreferences(
                                appPreferences.copy(
                                    homeLayout = if (newValue) Layout.CoverOnly else Layout.Grid
                                )
                            )
                        },
                    )
                }
            }
        }

        AnimatedVisibility(visible = appPreferences.homeLayout == Layout.List) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    SettingsSwitch(
                        title = stringResource(R.string.show_reading_status),
                        checked = appPreferences.showReadingStatus,
                        onCheckedChange = {
                            viewModel.updateAppPreferences(
                                appPreferences.copy(showReadingStatus = it)
                            )
                        },
                    )
                    SettingsSwitch(
                        title = stringResource(R.string.show_reading_dates),
                        checked = appPreferences.showReadingDates,
                        onCheckedChange = {
                            viewModel.updateAppPreferences(
                                appPreferences.copy(showReadingDates = it)
                            )
                        },
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                SettingsSwitch(
                    title = stringResource(R.string.show_ratings),
                    checked = appPreferences.showRating,
                    onCheckedChange = {
                        viewModel.updateAppPreferences(appPreferences.copy(showRating = it))
                    },
                )
                SettingsSwitch(
                    title = stringResource(R.string.show_file_label),
                    checked = appPreferences.showFileTypeLabel,
                    onCheckedChange = {
                        viewModel.updateAppPreferences(appPreferences.copy(showFileTypeLabel = it))
                    },
                )
                SettingsSwitch(
                    title = stringResource(R.string.show_entries),
                    checked = appPreferences.showEntries,
                    onCheckedChange = {
                        viewModel.updateAppPreferences(appPreferences.copy(showEntries = it))
                    },
                )
            }
        }
    }
}
