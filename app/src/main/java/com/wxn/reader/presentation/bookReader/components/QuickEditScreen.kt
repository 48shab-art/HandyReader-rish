package com.wxn.reader.presentation.bookReader.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import com.wxn.reader.ui.theme.ExpressiveLoadingIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wxn.reader.R
import com.wxn.reader.presentation.mainReader.QuickEditUiState
import com.wxn.reader.ui.theme.M3Motion
import com.wxn.reader.util.consumeClick
import java.util.Locale

@Composable
fun QuickEditScreen(
    state: QuickEditUiState,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AnimatedVisibility(
        visible = state.isVisible,
        enter = fadeIn(tween(M3Motion.Duration.SHORT)) +
            slideInVertically(
                animationSpec = tween(
                    durationMillis = M3Motion.Duration.MEDIUM,
                    easing = M3Motion.EmphasizedDecelerate,
                ),
                initialOffsetY = { it / 8 },
            ),
        exit = fadeOut(tween(M3Motion.Duration.SHORT)) +
            slideOutVertically(
                animationSpec = tween(M3Motion.Duration.SHORT),
                targetOffsetY = { it / 8 },
            ),
    ) {
        QuickEditContent(
            state = state,
            onSave = onSave,
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun QuickEditContent(
    state: QuickEditUiState,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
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
        if (!state.isSaving) {
            if (hasUnsavedChanges) {
                showDiscardDialog = true
            } else {
                onDismiss()
            }
        }
    }

    BackHandler(enabled = state.isVisible) {
        requestClose()
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .fillMaxSize()
            .consumeClick(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 2.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        onClick = requestClose,
                        enabled = !state.isSaving,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.bookTitle.ifBlank { stringResource(R.string.quick_edit) },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.quick_edit),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ) {
                        Text(
                            text = ".${state.fileExtension.uppercase(Locale.US)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
            )

            // Raw text editor body
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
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
                            fontFamily = FontFamily.Monospace,
                            fontSize = 15.sp,
                            lineHeight = 24.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        onTextLayout = { textLayoutResult = it },
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                    )
                }
            }

            // Compact 5-button formatting bar pinned above the keyboard
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                border = BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .navigationBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FormatChipButton(
                            label = stringResource(R.string.quick_edit_chapter),
                            enabled = !state.isLoading && !state.isSaving,
                            onClick = { textFieldValue = insertHeading(textFieldValue) },
                        )
                        FormatChipButton(
                            label = stringResource(R.string.quick_edit_bold),
                            fontWeight = FontWeight.Bold,
                            enabled = !state.isLoading && !state.isSaving,
                            onClick = { textFieldValue = wrapOrInsertMarkdown(textFieldValue, "**", "**") },
                        )
                        FormatChipButton(
                            label = stringResource(R.string.quick_edit_italic),
                            fontStyle = FontStyle.Italic,
                            enabled = !state.isLoading && !state.isSaving,
                            onClick = { textFieldValue = wrapOrInsertMarkdown(textFieldValue, "*", "*") },
                        )
                        FormatChipButton(
                            label = stringResource(R.string.quick_edit_scene_break),
                            enabled = !state.isLoading && !state.isSaving,
                            onClick = { textFieldValue = insertSceneBreak(textFieldValue) },
                        )
                    }

                    Button(
                        onClick = { onSave(textFieldValue.text) },
                        enabled = hasUnsavedChanges && !state.isSaving,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        if (state.isSaving) {
                            ExpressiveLoadingIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.quick_edit_save),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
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
private fun FormatChipButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    fontWeight: FontWeight = FontWeight.Medium,
    fontStyle: FontStyle = FontStyle.Normal,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = if (enabled) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        ),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = fontWeight,
            fontStyle = fontStyle,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
        )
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
