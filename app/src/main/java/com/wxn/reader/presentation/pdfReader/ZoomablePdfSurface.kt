package com.wxn.reader.presentation.pdfReader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.flow.distinctUntilChanged
import me.saket.telephoto.zoomable.DoubleClickToZoomListener
import me.saket.telephoto.zoomable.EnabledZoomGestures
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.ZoomableContentLocation
import me.saket.telephoto.zoomable.ZoomableState
import me.saket.telephoto.zoomable.rememberZoomableState
import me.saket.telephoto.zoomable.zoomable

/**
 * Reusable pinch-to-zoom, pan, and double-tap zoom container for PDF pages backed by
 * `me.saket.telephoto:zoomable` (0.19.0).
 *
 * Clamps transformations within the page bounds (`clipToBounds = true` by default) so a
 * zoomed page never overlaps adjacent pages inside a `HorizontalPager` or `LazyColumn`.
 *
 * Example integration inside [PdfReaderScreen]:
 * ```kotlin
 * // Inside HorizontalPager or LazyColumn item:
 * val pageZoomState = rememberZoomableState(zoomSpec = ZoomSpec(maxZoomFactor = 3.5f))
 * ZoomablePdfSurface(
 *     modifier = Modifier.fillMaxSize(),
 *     contentSize = bitmap?.let { Size(it.width.toFloat(), it.height.toFloat()) },
 *     zoomableState = pageZoomState,
 *     onTap = { areToolbarsVisible = !areToolbarsVisible },
 *     onZoomChanged = { zoomed, _ -> isCurrentPageZoomed = zoomed },
 * ) {
 *     AsyncImage(
 *         model = bitmap,
 *         contentDescription = "PDF page ${page + 1}",
 *         colorFilter = pdfImageColorFilter,
 *         modifier = Modifier.fillMaxSize(),
 *         contentScale = ContentScale.Fit,
 *     )
 * }
 * // Disable pager swipe while zoomed: HorizontalPager(userScrollEnabled = !isCurrentPageZoomed)
 * ```
 */
@Composable
fun ZoomablePdfSurface(
    modifier: Modifier = Modifier,
    contentSize: Size? = null,
    minZoomFactor: Float = 1f,
    maxZoomFactor: Float = 3.5f,
    doubleClickZoomFactor: Float = 2f,
    contentScale: ContentScale = ContentScale.Fit,
    contentAlignment: Alignment = Alignment.Center,
    clipToBounds: Boolean = true,
    enabled: Boolean = true,
    zoomableState: ZoomableState = rememberZoomableState(
        zoomSpec = ZoomSpec(
            maxZoomFactor = maxZoomFactor,
            minZoomFactor = minZoomFactor,
        ),
    ),
    onTap: ((Offset) -> Unit)? = null,
    onLongPress: ((Offset) -> Unit)? = null,
    onZoomChanged: ((isZoomed: Boolean, zoomFraction: Float) -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    LaunchedEffect(zoomableState, contentScale, contentAlignment, contentSize) {
        zoomableState.contentScale = contentScale
        zoomableState.contentAlignment = contentAlignment
        zoomableState.setContentLocation(
            if (contentSize != null && contentSize.width > 0f && contentSize.height > 0f) {
                ZoomableContentLocation.scaledInsideAndCenterAligned(contentSize)
            } else {
                ZoomableContentLocation.SameAsLayoutBounds
            },
        )
    }

    if (onZoomChanged != null) {
        LaunchedEffect(zoomableState) {
            snapshotFlow { (zoomableState.zoomFraction ?: 0f).coerceIn(0f, 1f) }
                .distinctUntilChanged()
                .collect { fraction ->
                    onZoomChanged(fraction > 0.02f, fraction)
                }
        }
    }

    Box(
        modifier = modifier
            .zoomable(
                state = zoomableState,
                gestures = if (enabled) EnabledZoomGestures.ZoomAndPan else EnabledZoomGestures.None,
                onClick = onTap,
                onLongClick = onLongPress,
                onDoubleClick = DoubleClickToZoomListener.cycle(
                    maxZoomFactor = doubleClickZoomFactor.coerceIn(minZoomFactor, maxZoomFactor),
                ),
                clipToBounds = clipToBounds,
            ),
        contentAlignment = contentAlignment,
        content = content,
    )
}
