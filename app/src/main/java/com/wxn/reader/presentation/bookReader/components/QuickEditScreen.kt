package com.wxn.reader.presentation.bookReader.components

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.wxn.base.ext.toComposeColor
import com.wxn.bookread.data.model.preference.ReaderPreferences
import com.wxn.reader.R
import com.wxn.reader.presentation.mainReader.QuickEditUiState
import com.wxn.reader.ui.theme.ExpressiveLoadingIndicator
import com.wxn.reader.ui.theme.M3Motion
import com.wxn.reader.util.ShareQuoteCardUtil
import com.wxn.reader.util.consumeClick
import kotlinx.coroutines.delay

@Composable
fun QuickEditScreen(
    state: QuickEditUiState,
    readerPreferences: ReaderPreferences,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var cachedState by remember { mutableStateOf(state) }
    if (state.isVisible) {
        cachedState = state
    }
    LaunchedEffect(state.isVisible) {
        if (!state.isVisible && cachedState.isVisible) {
            delay(320)
            cachedState = QuickEditUiState()
        }
    }
    val renderState = if (state.isVisible) state else cachedState

    AnimatedVisibility(
        visible = state.isVisible,
        enter = fadeIn(
            animationSpec = tween(
                durationMillis = M3Motion.Duration.MEDIUM,
                easing = M3Motion.EmphasizedDecelerate,
            ),
        ),
        exit = fadeOut(
            animationSpec = tween(
                durationMillis = 200,
                easing = M3Motion.EmphasizedAccelerate,
            ),
        ),
    ) {
        QuickEditContent(
            isVisible = state.isVisible,
            state = renderState,
            readerPreferences = readerPreferences,
            onSave = onSave,
            onDismiss = onDismiss,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnimatedVisibilityScope.QuickEditContent(
    isVisible: Boolean,
    state: QuickEditUiState,
    readerPreferences: ReaderPreferences,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val configuration = LocalConfiguration.current

    val rawPageBgColor = remember(readerPreferences.backgroundColor) {
        readerPreferences.backgroundColor.toComposeColor()
    }
    val pageBgColor = if (rawPageBgColor == Color.Unspecified || rawPageBgColor.alpha == 0f) {
        MaterialTheme.colorScheme.surface
    } else {
        rawPageBgColor.copy(alpha = 1f)
    }

    val rawTextColor = remember(readerPreferences.textColor) {
        readerPreferences.textColor.toComposeColor()
    }
    val pageTextColor = if (rawTextColor == Color.Unspecified || rawTextColor.alpha == 0f) {
        MaterialTheme.colorScheme.onBackground
    } else {
        rawTextColor.copy(alpha = 1f)
    }

    val bodyFontFamily = remember(readerPreferences.font, readerPreferences.fontVariant) {
        when (readerPreferences.font) {
            "serif" -> FontFamily.Serif
            "sans_serif", "" -> FontFamily.SansSerif
            "monospace" -> FontFamily.Monospace
            else -> FontFamily(
                ShareQuoteCardUtil.resolveTypeface(
                    context = context,
                    fontPath = readerPreferences.font,
                    fontVariant = readerPreferences.fontVariant,
                )
            )
        }
    }

    val editorFontSize = remember(readerPreferences.fontSize) {
        (16f * readerPreferences.fontSize.toFloat()).coerceIn(10f, 36f).sp
    }
    val editorLineHeight = remember(editorFontSize, readerPreferences.lineHeight) {
        (editorFontSize.value * readerPreferences.lineHeight.toFloat().coerceIn(1.0f, 3.0f)).sp
    }
    val horizontalMarginDp = remember(configuration.screenWidthDp, readerPreferences.pageHorizontalMargins) {
        val marginRatio = (readerPreferences.pageHorizontalMargins.toFloat().coerceIn(0f, 5f) * 0.1f) / 2f
        (configuration.screenWidthDp * marginRatio).dp.coerceIn(20.dp, 64.dp)
    }

    val isPageLight = pageBgColor.luminance() > 0.5f
    DisposableEffect(isVisible, isPageLight) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevLightStatus = controller?.isAppearanceLightStatusBars
        val prevLightNav = controller?.isAppearanceLightNavigationBars
        if (isVisible && controller != null) {
            controller.isAppearanceLightStatusBars = isPageLight
            controller.isAppearanceLightNavigationBars = isPageLight
        }
        onDispose {
            if (controller != null) {
                if (prevLightStatus != null) controller.isAppearanceLightStatusBars = prevLightStatus
                if (prevLightNav != null) controller.isAppearanceLightNavigationBars = prevLightNav
            }
        }
    }

    var textFieldValue by remember(state.initialText, state.initialCursorOffset, state.isLoading) {
        val safeCursor = state.initialCursorOffset.coerceIn(0, state.initialText.length)
        mutableStateOf(
            TextFieldValue(
                text = state.initialText,
                selection = TextRange(safeCursor),
            )
        )
    }
    val hasUnsavedChanges by remember(state.initialText) {
        derivedStateOf { !state.isLoading && textFieldValue.text != state.initialText }
    }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val requestClose = {
        if (isVisible && !state.isSaving) {
            if (hasUnsavedChanges) {
                showDiscardDialog = true
            } else {
                onDismiss()
            }
        }
    }

    BackHandler(enabled = isVisible) {
        requestClose()
    }

    val isLightTheme = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(
        alpha = if (isLightTheme) 0.55f else 0.35f
    )
    val saveBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(
        alpha = if (isLightTheme) 0.45f else 0.28f
    )
    val editorActionsEnabled = !state.isLoading && !state.isSaving

    Surface(
        color = pageBgColor,
        contentColor = pageTextColor,
        modifier = Modifier
            .fillMaxSize()
            .consumeClick(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Clean split top row matching the Reader (detached circular Back + centered document title)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateEnterExit(
                        enter = slideInVertically(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                            initialOffsetY = { -it },
                        ) + fadeIn(
                            animationSpec = tween(
                                durationMillis = 200,
                                easing = M3Motion.EmphasizedDecelerate,
                            ),
                        ),
                        exit = slideOutVertically(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                            targetOffsetY = { -it },
                        ) + fadeOut(
                            animationSpec = tween(
                                durationMillis = 160,
                                easing = M3Motion.EmphasizedAccelerate,
                            ),
                        ),
                    )
                    .windowInsetsPadding(
                        WindowInsets.statusBarsIgnoringVisibility
                            .union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Surface(
                    onClick = requestClose,
                    enabled = isVisible && !state.isSaving,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 0.dp,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, borderColor),
                    modifier = Modifier
                        .size(44.dp)
                        .align(Alignment.CenterStart),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Text(
                    text = state.bookTitle.ifBlank { stringResource(R.string.quick_edit) },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = pageTextColor.copy(alpha = 0.92f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 56.dp)
                        .align(Alignment.Center),
                )
            }

            // Same-theme reader prose editor body
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .animateEnterExit(
                        enter = fadeIn(
                            animationSpec = tween(
                                durationMillis = 240,
                                easing = M3Motion.EmphasizedDecelerate,
                            ),
                        ) + scaleIn(
                            initialScale = 0.96f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        ),
                        exit = fadeOut(
                            animationSpec = tween(
                                durationMillis = 180,
                                easing = M3Motion.EmphasizedAccelerate,
                            ),
                        ) + scaleOut(
                            targetScale = 0.96f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                        ),
                    ),
            ) {
                if (state.isLoading) {
                    ExpressiveLoadingIndicator(
                        modifier = Modifier.align(Alignment.Center),
                    )
                } else {
                    val scrollState = rememberScrollState()
                    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
                    var didInitialScroll by remember(state.initialText, state.initialCursorOffset) {
                        mutableStateOf(false)
                    }
                    val viewportMarginPx = with(LocalDensity.current) { 72.dp.toPx() }

                    LaunchedEffect(textLayoutResult, didInitialScroll) {
                        val layout = textLayoutResult ?: return@LaunchedEffect
                        if (!didInitialScroll && state.initialCursorOffset > 0) {
                            val safeOffset = state.initialCursorOffset.coerceIn(0, textFieldValue.text.length)
                            val line = layout.getLineForOffset(safeOffset)
                            val lineTop = layout.getLineTop(line)
                            scrollState.scrollTo((lineTop - viewportMarginPx).toInt().coerceAtLeast(0))
                            didInitialScroll = true
                        }
                    }

                    BasicTextField(
                        value = textFieldValue,
                        onValueChange = { textFieldValue = it },
                        enabled = !state.isSaving,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = bodyFontFamily,
                            fontSize = editorFontSize,
                            lineHeight = editorLineHeight,
                            color = pageTextColor,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        onTextLayout = { textLayoutResult = it },
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(horizontal = horizontalMarginDp, vertical = 14.dp),
                    )
                }
            }

            // M3 Expressive floating capsule toolbar + detached circular Save button above keyboard
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateEnterExit(
                        enter = slideInVertically(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                            initialOffsetY = { it },
                        ) + fadeIn(
                            animationSpec = tween(
                                durationMillis = 200,
                                easing = M3Motion.EmphasizedDecelerate,
                            ),
                        ),
                        exit = slideOutVertically(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                            targetOffsetY = { it },
                        ) + fadeOut(
                            animationSpec = tween(
                                durationMillis = 160,
                                easing = M3Motion.EmphasizedAccelerate,
                            ),
                        ),
                    )
                    .imePadding()
                    .windowInsetsPadding(
                        WindowInsets.navigationBarsIgnoringVisibility
                            .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 0.dp,
                    shadowElevation = 10.dp,
                    border = BorderStroke(1.dp, borderColor),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        QuickEditFormatIconButton(
                            icon = Icons.Rounded.Title,
                            contentDescription = stringResource(R.string.quick_edit_chapter),
                            enabled = editorActionsEnabled,
                            onClick = { textFieldValue = insertHeading(textFieldValue) },
                        )
                        QuickEditFormatIconButton(
                            icon = Icons.Rounded.FormatBold,
                            contentDescription = stringResource(R.string.quick_edit_bold),
                            enabled = editorActionsEnabled,
                            onClick = { textFieldValue = wrapOrInsertMarkdown(textFieldValue, "**", "**") },
                        )
                        QuickEditFormatIconButton(
                            icon = Icons.Rounded.FormatItalic,
                            contentDescription = stringResource(R.string.quick_edit_italic),
                            enabled = editorActionsEnabled,
                            onClick = { textFieldValue = wrapOrInsertMarkdown(textFieldValue, "*", "*") },
                        )
                        QuickEditFormatIconButton(
                            icon = Icons.Rounded.HorizontalRule,
                            contentDescription = stringResource(R.string.quick_edit_scene_break),
                            enabled = editorActionsEnabled,
                            onClick = { textFieldValue = insertSceneBreak(textFieldValue) },
                        )
                    }
                }

                val saveEnabled = isVisible && hasUnsavedChanges && !state.isSaving
                val saveActive = saveEnabled || state.isSaving
                val saveContainerColor by animateColorAsState(
                    targetValue = if (saveActive) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    animationSpec = tween(durationMillis = 180),
                    label = "quickEditSaveContainerColor",
                )
                val saveContentColor by animateColorAsState(
                    targetValue = if (saveActive) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = tween(durationMillis = 180),
                    label = "quickEditSaveContentColor",
                )
                Surface(
                    onClick = { onSave(textFieldValue.text) },
                    enabled = saveEnabled,
                    shape = CircleShape,
                    color = saveContainerColor,
                    contentColor = saveContentColor,
                    tonalElevation = 0.dp,
                    shadowElevation = if (saveActive) 10.dp else 4.dp,
                    border = if (saveActive) null else BorderStroke(1.dp, saveBorderColor),
                    modifier = Modifier.size(62.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (state.isSaving) {
                            ExpressiveLoadingIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.5.dp,
                                color = saveContentColor,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = stringResource(R.string.quick_edit_save),
                                tint = saveContentColor,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(stringResource(R.string.quick_edit_discard_title)) },
            text = { Text(stringResource(R.string.quick_edit_discard_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onDismiss()
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text(stringResource(R.string.quick_edit_discard))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(stringResource(R.string.quick_edit_keep_editing))
                }
            },
        )
    }
}

@Composable
private fun QuickEditFormatIconButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = if (enabled) {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        },
        modifier = Modifier.size(48.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

private fun insertHeading(tfv: TextFieldValue): TextFieldValue {
    val text = tfv.text
    val start = tfv.selection.min.coerceIn(0, text.length)
    val end = tfv.selection.max.coerceIn(start, text.length)
    return if (start == end) {
        val atLineStart = start == 0 || text[start - 1] == '\n'
        val insert = if (atLineStart) "# " else "\n# "
        val updated = text.substring(0, start) + insert + text.substring(end)
        TextFieldValue(
            text = updated,
            selection = TextRange(start + insert.length),
        )
    } else {
        val lineStart = if (start == 0) 0 else text.lastIndexOf('\n', start - 1) + 1
        val alreadyHeading = text.startsWith("# ", startIndex = lineStart)
        if (alreadyHeading) {
            tfv
        } else {
            val updated = text.substring(0, lineStart) + "# " + text.substring(lineStart)
            TextFieldValue(
                text = updated,
                selection = TextRange(start + 2, end + 2),
            )
        }
    }
}

private fun wrapOrInsertMarkdown(
    tfv: TextFieldValue,
    prefix: String,
    suffix: String,
): TextFieldValue {
    val text = tfv.text
    val start = tfv.selection.min.coerceIn(0, text.length)
    val end = tfv.selection.max.coerceIn(start, text.length)
    return if (start == end) {
        val insert = prefix + suffix
        val updated = text.substring(0, start) + insert + text.substring(end)
        TextFieldValue(
            text = updated,
            selection = TextRange(start + prefix.length),
        )
    } else {
        val selected = text.substring(start, end)
        val wrapped = prefix + selected + suffix
        val updated = text.substring(0, start) + wrapped + text.substring(end)
        TextFieldValue(
            text = updated,
            selection = TextRange(start + prefix.length, end + prefix.length),
        )
    }
}

private fun insertSceneBreak(tfv: TextFieldValue): TextFieldValue {
    val text = tfv.text
    val start = tfv.selection.min.coerceIn(0, text.length)
    val end = tfv.selection.max.coerceIn(start, text.length)
    val leading = when {
        start == 0 -> ""
        text[start - 1] == '\n' -> if (start >= 2 && text[start - 2] == '\n') "" else "\n"
        else -> "\n\n"
    }
    val trailing = when {
        end == text.length -> "\n"
        text[end] == '\n' -> "\n"
        else -> "\n\n"
    }
    val insert = "$leading---$trailing"
    val updated = text.substring(0, start) + insert + text.substring(end)
    return TextFieldValue(
        text = updated,
        selection = TextRange(start + insert.length),
    )
}
