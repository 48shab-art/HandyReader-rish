package com.wxn.reader.presentation.bookReader.components

import androidx.compose.foundation.layout.ime
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import android.annotation.SuppressLint
import android.app.Activity
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.Keep
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatAlignLeft
import androidx.compose.material.icons.rounded.FormatAlignRight
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PostAdd
import androidx.compose.material.icons.rounded.Redo
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import com.wxn.base.ext.toComposeColor
import com.wxn.bookread.data.model.preference.ReaderPreferences
import com.wxn.reader.R
import com.wxn.reader.presentation.mainReader.QuickEditUiState
import com.wxn.reader.ui.theme.ExpressiveLoadingIndicator
import com.wxn.reader.ui.theme.LocalAmoledBlack
import com.wxn.reader.ui.theme.LocalIsDarkTheme
import com.wxn.reader.ui.theme.M3Motion
import com.wxn.reader.util.HtmlTableCleaner
import com.wxn.reader.util.MarkdownStudioConverter
import com.wxn.reader.util.consumeClick
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayInputStream
import java.util.Locale
import kotlin.math.roundToInt

private const val STUDIO_ASSET_PREFIX = "file:///android_asset/"
private const val STUDIO_ASSET_URL = "file:///android_asset/markdown_studio.html"
private const val STUDIO_BRIDGE_NAME = "StudioJsBridge"
private const val DEFAULT_GFM_TABLE =
    "| Column 1 | Column 2 | Column 3 |\n| :--- | :---: | ---: |\n| Item | Detail | 0.00 |\n| **Total** | | **0.00** |"

private enum class StudioEditorMode {
    VISUAL,
    SOURCE,
}

private data class StudioCursorContext(
    val inTable: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isBulletList: Boolean = false,
    val heading: Int = 0,
    val align: String = "left",
) {
    companion object {
        fun fromJson(rawJson: String): StudioCursorContext {
            return runCatching {
                val obj = JSONObject(rawJson)
                StudioCursorContext(
                    inTable = obj.optBoolean("inTable", false),
                    canUndo = obj.optBoolean("canUndo", false),
                    canRedo = obj.optBoolean("canRedo", false),
                    isBold = obj.optBoolean("isBold", false),
                    isItalic = obj.optBoolean("isItalic", false),
                    isBulletList = obj.optBoolean("isBulletList", false),
                    heading = obj.optInt("heading", 0).coerceIn(0, 6),
                    align = when (obj.optString("align", "left").lowercase(Locale.US)) {
                        "center" -> "center"
                        "right" -> "right"
                        else -> "left"
                    },
                )
            }.getOrDefault(StudioCursorContext())
        }
    }
}

/**
 * Offline WebView JavaScript bridge exposed as `window.StudioJsBridge`.
 * Kept explicitly via `@Keep` and `proguard-rules.pro` so R8 preserves every entry point.
 */
@Keep
class StudioJsBridge(
    private val onReadyCallback: () -> Unit,
    private val onContentChangedCallback: (String) -> Unit,
    private val onCursorContextChangedCallback: (String) -> Unit,
    private val onScrollFractionChangedCallback: (Double) -> Unit = {},
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @Keep
    @JavascriptInterface
    fun onReady() {
        mainHandler.post { onReadyCallback() }
    }

    @Keep
    @JavascriptInterface
    fun onContentChanged(html: String) {
        mainHandler.post { onContentChangedCallback(html) }
    }

    @Keep
    @JavascriptInterface
    fun onCursorContextChanged(contextJson: String) {
        mainHandler.post { onCursorContextChangedCallback(contextJson) }
    }

    @Keep
    @JavascriptInterface
    fun onScrollFractionChanged(fraction: Double) {
        mainHandler.post { onScrollFractionChangedCallback(fraction) }
    }
}

@Composable
fun QuickEditScreen(
    state: QuickEditUiState,
    readerPreferences: ReaderPreferences,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
    isMarkdown: Boolean = !state.fileExtension.equals("txt", ignoreCase = true),
    onAppendChapter: ((String) -> Unit)? = null,
    onOpenExternal: (() -> Unit)? = null,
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
            isMarkdown = isMarkdown,
            onSave = onSave,
            onDismiss = onDismiss,
            onAppendChapter = onAppendChapter,
            onOpenExternal = onOpenExternal,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun AnimatedVisibilityScope.QuickEditContent(
    isVisible: Boolean,
    state: QuickEditUiState,
    readerPreferences: ReaderPreferences,
    isMarkdown: Boolean,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
    onAppendChapter: ((String) -> Unit)?,
    onOpenExternal: (() -> Unit)?,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    val coroutineScope = rememberCoroutineScope()

    val cs = MaterialTheme.colorScheme
    val isAmoled = LocalAmoledBlack.current ||
        cs.background == Color.Black ||
        cs.background.luminance() < 0.01f
    val isDarkTheme = LocalIsDarkTheme.current || cs.surface.luminance() <= 0.5f

    val rawPageBgColor = remember(readerPreferences.backgroundColor) {
        readerPreferences.backgroundColor.toComposeColor()
    }
    val pageBgColor = when {
        isAmoled -> Color.Black
        rawPageBgColor == Color.Unspecified || rawPageBgColor.alpha == 0f -> cs.background
        else -> rawPageBgColor.copy(alpha = 1f)
    }

    val rawTextColor = remember(readerPreferences.textColor) {
        readerPreferences.textColor.toComposeColor()
    }
    val pageTextColor = when {
        isAmoled -> cs.onBackground
        rawTextColor == Color.Unspecified || rawTextColor.alpha == 0f -> cs.onBackground
        else -> rawTextColor.copy(alpha = 1f)
    }

    val chromeContainerColor = if (isAmoled) {
        Color(0xFF141414)
    } else {
        cs.surfaceContainerHigh
    }
    val chromeBorderColor = cs.outlineVariant.copy(
        alpha = when {
            isAmoled -> 0.34f
            isDarkTheme -> 0.36f
            else -> 0.55f
        },
    )

    val editorFontSizeSp = remember(readerPreferences.fontSize) {
        (16f * readerPreferences.fontSize.toFloat().coerceIn(0.5f, 2.2f)).coerceIn(11f, 32f)
    }
    val editorFontSize = editorFontSizeSp.sp
    val lineHeightFactor = remember(readerPreferences.lineHeight) {
        readerPreferences.lineHeight.toFloat().coerceIn(1.1f, 2.8f)
    }
    val editorLineHeight = remember(editorFontSizeSp, lineHeightFactor) {
        (editorFontSizeSp * lineHeightFactor).sp
    }
    val letterSpacingEm = remember(readerPreferences.letterSpacing) {
        readerPreferences.letterSpacing.toFloat().coerceIn(-0.1f, 0.5f)
    }
    val paragraphSpacingEm = remember(readerPreferences.paragraphSpacing, lineHeightFactor) {
        val factor = readerPreferences.paragraphSpacing.toFloat().coerceIn(0f, 3f)
        if (factor > 0f) lineHeightFactor * factor else 0.55f
    }
    val paragraphIndentEm = remember(readerPreferences.paragraphIndent) {
        readerPreferences.paragraphIndent.toFloat().coerceIn(0f, 6f)
    }
    val readerTextAlign = remember(readerPreferences.userTextAlign) {
        when (readerPreferences.userTextAlign) {
            2 -> "right"
            3 -> "center"
            4 -> "justify"
            else -> "left"
        }
    }
    val cssFontFamily = remember(readerPreferences.font) {
        when (readerPreferences.font.trim().lowercase(Locale.US)) {
            "serif" -> "serif"
            "monospace" -> "monospace"
            "sans_serif", "sans-serif", "" -> "sans-serif"
            else -> {
                val base = readerPreferences.font.substringAfterLast('/').substringBeforeLast('.').trim()
                if (base.isNotEmpty()) base else "sans-serif"
            }
        }
    }
    val horizontalMarginDp = remember(configuration.screenWidthDp, readerPreferences.pageHorizontalMargins) {
        (configuration.screenWidthDp * readerPreferences.pageHorizontalMargins.coerceIn(0.2, 5.0) * 0.05)
            .dp
            .coerceIn(12.dp, 64.dp)
    }

    val themeJson = remember(
        pageBgColor,
        pageTextColor,
        cs.surface,
        chromeContainerColor,
        cs.primary,
        cs.onPrimary,
        cs.outlineVariant,
        cs.error,
        isAmoled,
        isDarkTheme,
        editorFontSizeSp,
        lineHeightFactor,
        letterSpacingEm,
        paragraphSpacingEm,
        paragraphIndentEm,
        horizontalMarginDp,
        readerTextAlign,
        cssFontFamily,
    ) {
        JSONObject().apply {
            put("background", pageBgColor.toCssHex())
            put("onBackground", pageTextColor.toCssHex())
            put("surface", (if (isAmoled) Color.Black else cs.surface).toCssHex())
            put("surfaceContainerHigh", chromeContainerColor.toCssHex())
            put("primary", cs.primary.toCssHex())
            put("onPrimary", cs.onPrimary.toCssHex())
            put("outlineVariant", cs.outlineVariant.toCssHex())
            put("error", cs.error.toCssHex())
            put("isAmoled", isAmoled)
            put("isDark", isDarkTheme || pageBgColor.luminance() <= 0.5f)
            put("fontSizeSp", editorFontSizeSp.toDouble())
            put("lineHeight", lineHeightFactor.toDouble())
            put("letterSpacingEm", letterSpacingEm.toDouble())
            put("paragraphSpacingEm", paragraphSpacingEm.toDouble())
            put("paragraphIndentEm", paragraphIndentEm.toDouble())
            put("horizontalPaddingPx", horizontalMarginDp.value.toDouble())
            put("textAlign", readerTextAlign)
            put("fontFamily", cssFontFamily)
        }.toString()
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

    // Core studio state keyed to loaded document
    var editorMode by remember(state.initialText, state.isLoading, isMarkdown) {
        mutableStateOf(if (isMarkdown) StudioEditorMode.VISUAL else StudioEditorMode.SOURCE)
    }
    var sourceFieldValue by remember(state.initialText, state.initialCursorOffset, state.isLoading) {
        val safeCursor = state.initialCursorOffset.coerceIn(0, state.initialText.length)
        mutableStateOf(
            TextFieldValue(
                text = state.initialText,
                selection = TextRange(safeCursor),
            ),
        )
    }
    var pendingHtmlToLoad by remember(state.initialText, state.isLoading) { mutableStateOf("") }
    var isConvertingHtml by remember(state.initialText, state.isLoading) { mutableStateOf(false) }
    var liveHtml by remember(state.initialText, state.isLoading) { mutableStateOf("") }
    var baselineHtml by remember(state.initialText, state.isLoading) { mutableStateOf("") }
    var hasUnsavedChanges by remember(state.initialText, state.isLoading) { mutableStateOf(false) }
    var isExportingSave by remember { mutableStateOf(false) }
    var isSwitchingMode by remember { mutableStateOf(false) }
    var cursorContext by remember { mutableStateOf(StudioCursorContext()) }

    var showDiscardDialog by remember { mutableStateOf(false) }
    var showTemplatesSheet by remember { mutableStateOf(false) }
    var showAppendDialog by remember { mutableStateOf(false) }
    var showOutlineDialog by remember { mutableStateOf(false) }
    var outlineHeadings by remember { mutableStateOf<List<MarkdownStudioConverter.MarkdownHeading>>(emptyList()) }

    // Find & Replace state
    var showFindBar by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var visualFindCount by remember { mutableIntStateOf(0) }
    var visualFindIndex by remember { mutableIntStateOf(-1) }
    var sourceFindIndex by remember { mutableIntStateOf(0) }

    // Fast scrollbar & Source scrolling state
    val sourceScrollState = rememberScrollState()
    var sourceTextLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    var pendingSourceJumpOffset by remember { mutableStateOf<Int?>(null) }
    var visualScrollFraction by remember { mutableFloatStateOf(0f) }
    var isDraggingScrollbar by remember { mutableStateOf(false) }
    var didInitialVisualScroll by remember(state.initialText, state.isLoading) { mutableStateOf(false) }

    // WebView reference & readiness
    var studioWebView by remember { mutableStateOf<WebView?>(null) }
    var isWebViewReady by remember { mutableStateOf(false) }
    var loadRevision by remember(state.initialText, state.isLoading) { mutableIntStateOf(0) }
    var lastLoadedKey by remember(studioWebView) { mutableStateOf("") }

    val latestState by rememberUpdatedState(state)
    val latestIsVisible by rememberUpdatedState(isVisible)
    val latestIsSwitchingMode by rememberUpdatedState(isSwitchingMode)
    val latestIsExportingSave by rememberUpdatedState(isExportingSave)
    val latestBaselineHtml by rememberUpdatedState(baselineHtml)
    val latestHasUnsaved by rememberUpdatedState(hasUnsavedChanges)
    val latestSourceFieldValue by rememberUpdatedState(sourceFieldValue)
    val latestEditorMode by rememberUpdatedState(editorMode)
    val latestLiveHtml by rememberUpdatedState(liveHtml)
    val latestWebView by rememberUpdatedState(studioWebView)
    val latestOnSave by rememberUpdatedState(onSave)
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val latestOnAppendChapter by rememberUpdatedState(onAppendChapter)
    val latestOnOpenExternal by rememberUpdatedState(onOpenExternal)
    val latestIsDraggingScrollbar by rememberUpdatedState(isDraggingScrollbar)

    val sourceMatchRanges = remember(sourceFieldValue.text, findQuery, showFindBar, editorMode) {
        if (!showFindBar || editorMode != StudioEditorMode.SOURCE || findQuery.isEmpty()) {
            emptyList()
        } else {
            findRangesInSource(sourceFieldValue.text, findQuery)
        }
    }

    LaunchedEffect(sourceMatchRanges) {
        sourceFindIndex = if (sourceMatchRanges.isEmpty()) {
            0
        } else {
            sourceFindIndex.coerceIn(0, sourceMatchRanges.lastIndex)
        }
    }

    // Convert initial markdown -> safe HTML once loaded for Visual mode
    LaunchedEffect(state.initialText, state.isLoading, isMarkdown) {
        if (!state.isLoading && isMarkdown) {
            isConvertingHtml = true
            val safeHtml = withContext(Dispatchers.Default) {
                HtmlTableCleaner.sanitizeStudioHtml(
                    MarkdownStudioConverter.markdownToHtml(state.initialText),
                )
            }
            pendingHtmlToLoad = safeHtml
            liveHtml = safeHtml
            baselineHtml = safeHtml.trim()
            loadRevision += 1
            isConvertingHtml = false
        }
    }

    // Push theme updates live whenever active MaterialTheme / AMOLED / ReaderPreferences change
    LaunchedEffect(studioWebView, isWebViewReady, themeJson) {
        val wv = studioWebView ?: return@LaunchedEffect
        wv.setBackgroundColor(pageBgColor.toArgb())
        if (isWebViewReady) {
            wv.evalStudioCall("setTheme", themeJson)
        }
    }

    // Push HTML updates whenever loadRevision bumps and WebView is ready (once per revision)
    LaunchedEffect(studioWebView, isWebViewReady, loadRevision, pendingHtmlToLoad, editorMode, isConvertingHtml) {
        if (editorMode != StudioEditorMode.VISUAL) return@LaunchedEffect
        val wv = studioWebView ?: return@LaunchedEffect
        if (!isWebViewReady || isConvertingHtml) return@LaunchedEffect
        val key = "$loadRevision:${pendingHtmlToLoad.hashCode()}"
        if (key == lastLoadedKey) return@LaunchedEffect
        lastLoadedKey = key
        wv.evalStudioCall("setTheme", themeJson)
        wv.evalStudioCall("loadHtml", pendingHtmlToLoad)
        if (!didInitialVisualScroll) {
            didInitialVisualScroll = true
            val initLen = latestState.initialText.length
            val initOffset = latestState.initialCursorOffset
            if (initLen > 0 && initOffset > 0) {
                val frac = (initOffset.toDouble() / initLen.toDouble()).coerceIn(0.0, 1.0)
                visualScrollFraction = frac.toFloat()
                delay(80)
                wv.evalStudioRaw("window.StudioEditor && window.StudioEditor.scrollToFraction($frac);")
            }
        }
    }

    // Keep Visual find highlights synced when query or mode changes
    LaunchedEffect(showFindBar, findQuery, editorMode, studioWebView, isWebViewReady) {
        if (editorMode != StudioEditorMode.VISUAL) return@LaunchedEffect
        val wv = studioWebView ?: return@LaunchedEffect
        if (!isWebViewReady) return@LaunchedEffect
        if (!showFindBar || findQuery.isEmpty()) {
            visualFindCount = 0
            visualFindIndex = -1
            wv.evalStudioCall("clearFind")
        } else {
            val quoted = JSONObject.quote(findQuery)
            wv.evaluateJavascript(
                "(function(){ return window.StudioEditor ? window.StudioEditor.findMatches($quoted) : '{\"count\":0,\"index\":-1}'; })();",
            ) { raw ->
                val (count, index) = parseFindResultJson(decodeJsEvaluatedString(raw))
                visualFindCount = count
                visualFindIndex = index
            }
        }
    }

    val fetchCurrentHtml: ((String) -> Unit) -> Unit = remember {
        { callback ->
            val wv = latestWebView
            if (wv == null) {
                callback(latestLiveHtml)
            } else {
                val dispatched = runCatching {
                    wv.evaluateJavascript(
                        "(function(){ return window.StudioEditor ? window.StudioEditor.getHtml() : ''; })();",
                    ) { raw ->
                        val decoded = decodeJsEvaluatedString(raw)
                        val resolved = if (decoded != null && (decoded.isNotEmpty() || latestLiveHtml.isEmpty())) {
                            decoded
                        } else {
                            latestLiveHtml
                        }
                        callback(resolved)
                    }
                }.isSuccess
                if (!dispatched) {
                    callback(latestLiveHtml)
                }
            }
        }
    }

    val fetchCurrentMarkdown: ((String) -> Unit) -> Unit = remember(coroutineScope) {
        { callback ->
            if (latestEditorMode == StudioEditorMode.SOURCE) {
                callback(latestSourceFieldValue.text)
            } else {
                fetchCurrentHtml { freshHtml ->
                    coroutineScope.launch {
                        val markdown = withContext(Dispatchers.Default) {
                            MarkdownStudioConverter.htmlToMarkdown(
                                HtmlTableCleaner.sanitizeStudioHtml(freshHtml),
                            )
                        }
                        callback(markdown)
                    }
                }
            }
        }
    }

    val switchMode: (StudioEditorMode) -> Unit = remember(coroutineScope) {
        { targetMode ->
            if (
                targetMode != latestEditorMode &&
                !latestIsSwitchingMode &&
                !latestState.isLoading &&
                !latestState.isSaving &&
                !latestIsExportingSave
            ) {
                if (targetMode == StudioEditorMode.SOURCE) {
                    // Fetch HTML BEFORE flipping isSwitchingMode so WebView isn't disposed mid-eval.
                    latestWebView?.evalStudioCall("clearFind")
                    visualFindCount = 0
                    visualFindIndex = -1
                    isSwitchingMode = true
                    fetchCurrentHtml { freshHtml ->
                        coroutineScope.launch {
                            val convertedMd = withContext(Dispatchers.Default) {
                                MarkdownStudioConverter.htmlToMarkdown(
                                    HtmlTableCleaner.sanitizeStudioHtml(freshHtml),
                                )
                            }
                            liveHtml = freshHtml
                            sourceFieldValue = TextFieldValue(
                                text = convertedMd,
                                selection = TextRange(0),
                            )
                            editorMode = StudioEditorMode.SOURCE
                            isSwitchingMode = false
                        }
                    }
                } else {
                    isSwitchingMode = true
                    val rawMd = latestSourceFieldValue.text
                    coroutineScope.launch {
                        val safeHtml = withContext(Dispatchers.Default) {
                            HtmlTableCleaner.sanitizeStudioHtml(
                                MarkdownStudioConverter.markdownToHtml(rawMd),
                            )
                        }
                        pendingHtmlToLoad = safeHtml
                        liveHtml = safeHtml
                        if (!latestHasUnsaved) {
                            baselineHtml = safeHtml.trim()
                        }
                        loadRevision += 1
                        editorMode = StudioEditorMode.VISUAL
                        isSwitchingMode = false
                    }
                }
            }
        }
    }

    val handleSaveClick: () -> Unit = remember(coroutineScope) {
        {
            if (
                latestIsVisible &&
                !latestState.isLoading &&
                !latestState.isSaving &&
                !latestIsExportingSave &&
                !latestIsSwitchingMode
            ) {
                isExportingSave = true
                fetchCurrentMarkdown { markdown ->
                    isExportingSave = false
                    latestOnSave(markdown)
                }
            }
        }
    }

    val handleInsertTemplate: (StudioTemplate) -> Unit = remember(coroutineScope) {
        { template ->
            if (
                latestIsVisible &&
                !latestState.isLoading &&
                !latestState.isSaving &&
                !latestIsExportingSave &&
                !latestIsSwitchingMode
            ) {
                showTemplatesSheet = false
                hasUnsavedChanges = true
                if (latestEditorMode == StudioEditorMode.VISUAL) {
                    val safeTemplateHtml = HtmlTableCleaner.sanitizeStudioHtml(template.html)
                    latestWebView?.evalStudioCall("insertHtml", safeTemplateHtml)
                } else {
                    sourceFieldValue = insertTextAtCursor(
                        tfv = latestSourceFieldValue,
                        snippet = template.markdownFallback,
                        ensureBlankLines = true,
                    )
                }
            }
        }
    }

    val handleAppendChapterContent: (String) -> Unit = remember(coroutineScope, context) {
        { rawChapterContent ->
            val cleanedChapter = rawChapterContent.trim()
            if (cleanedChapter.isEmpty()) {
                Toast.makeText(context, "Nothing to append", Toast.LENGTH_SHORT).show()
            } else if (
                latestIsVisible &&
                !latestState.isLoading &&
                !latestState.isSaving &&
                !latestIsExportingSave &&
                !latestIsSwitchingMode
            ) {
                val externalAppender = latestOnAppendChapter
                if (externalAppender != null && !latestHasUnsaved) {
                    showAppendDialog = false
                    externalAppender(cleanedChapter)
                } else {
                    showAppendDialog = false
                    fetchCurrentMarkdown { currentMd ->
                        coroutineScope.launch {
                            val mergedMd = withContext(Dispatchers.Default) {
                                MarkdownStudioConverter.appendChapterMarkdown(currentMd, cleanedChapter)
                            }
                            sourceFieldValue = TextFieldValue(
                                text = mergedMd,
                                selection = TextRange(mergedMd.length),
                            )
                            hasUnsavedChanges = true
                            if (latestEditorMode == StudioEditorMode.VISUAL) {
                                val mergedHtml = withContext(Dispatchers.Default) {
                                    HtmlTableCleaner.sanitizeStudioHtml(
                                        MarkdownStudioConverter.markdownToHtml(mergedMd),
                                    )
                                }
                                pendingHtmlToLoad = mergedHtml
                                liveHtml = mergedHtml
                                loadRevision += 1
                            }
                            Toast.makeText(
                                context,
                                "Chapter appended — tap Save to update TOC",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                }
            }
        }
    }

    val handleOpenOutline: () -> Unit = remember(coroutineScope) {
        {
            if (latestIsVisible && !latestState.isLoading && !latestIsSwitchingMode) {
                fetchCurrentMarkdown { currentMd ->
                    coroutineScope.launch {
                        val extracted = withContext(Dispatchers.Default) {
                            runCatching { MarkdownStudioConverter.extractHeadings(currentMd) }
                                .getOrDefault(emptyList())
                        }
                        outlineHeadings = extracted
                        showOutlineDialog = true
                    }
                }
            }
        }
    }

    val jumpSourceToOffset: (Int) -> Unit = { offset ->
        val safeOffset = offset.coerceIn(0, sourceFieldValue.text.length)
        sourceFieldValue = sourceFieldValue.copy(selection = TextRange(safeOffset))
        pendingSourceJumpOffset = safeOffset
    }

    val jumpSourceToRange: (IntRange) -> Unit = { range ->
        val maxLen = sourceFieldValue.text.length
        val start = range.first.coerceIn(0, maxLen)
        val end = (range.last + 1).coerceIn(start, maxLen)
        sourceFieldValue = sourceFieldValue.copy(selection = TextRange(start, end))
        pendingSourceJumpOffset = start
    }

    val isBusy = state.isLoading || state.isSaving || isExportingSave || isSwitchingMode || isConvertingHtml
    val editorActionsEnabled = isVisible && !isBusy

    val qeDensity = LocalDensity.current
    val qeIsImeVisible = WindowInsets.ime.getBottom(qeDensity) > 0
    val qeFocusManager = LocalFocusManager.current
    val qeKeyboardController = LocalSoftwareKeyboardController.current
    val qeHostView = LocalView.current

    val dismissEditorIme: () -> Unit = {
        studioWebView?.clearFocus()
        qeFocusManager.clearFocus(force = true)
        qeKeyboardController?.hide()
        com.wxn.reader.util.ImeUtil.hideKeyboard(qeHostView)
    }

    val requestClose = {
        dismissEditorIme()
        if (latestIsVisible && !latestState.isSaving && !latestIsExportingSave) {
            if (latestHasUnsaved) {
                showDiscardDialog = true
            } else {
                latestOnDismiss()
            }
        }
    }

    BackHandler(enabled = isVisible) {
        if (qeIsImeVisible || com.wxn.reader.util.ImeUtil.isImeCurrentlyVisible(qeHostView)) {
            dismissEditorIme()
            return@BackHandler
        }
        when {
            showOutlineDialog -> showOutlineDialog = false
            showTemplatesSheet -> showTemplatesSheet = false
            showAppendDialog -> showAppendDialog = false
            showFindBar -> {
                showFindBar = false
                studioWebView?.evalStudioCall("clearFind")
            }
            else -> requestClose()
        }
    }

    Surface(
        color = pageBgColor,
        contentColor = pageTextColor,
        modifier = Modifier
            .fillMaxSize()
            .consumeClick(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Native Material 3 Expressive Top Chrome (2 crisp rows so titles & controls never cramp)
            Surface(
                color = if (isAmoled) Color.Black else cs.surface,
                contentColor = cs.onSurface,
                tonalElevation = 0.dp,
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
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.statusBarsIgnoringVisibility
                                .union(WindowInsets.displayCutout)
                                .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                        ),
                ) {
                    // Row 1: Close + Chapter/Book Title + Save Pill
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            onClick = requestClose,
                            enabled = isVisible && !state.isSaving && !isExportingSave,
                            shape = CircleShape,
                            color = chromeContainerColor,
                            contentColor = cs.onSurface,
                            tonalElevation = 0.dp,
                            border = BorderStroke(1.dp, chromeBorderColor),
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (hasUnsavedChanges) {
                                        Icons.Rounded.Close
                                    } else {
                                        Icons.AutoMirrored.Rounded.ArrowBack
                                    },
                                    contentDescription = stringResource(R.string.back),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = state.bookTitle.ifBlank { stringResource(R.string.quick_edit) },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (hasUnsavedChanges) "Unsaved changes" else "Offline Markdown Studio",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasUnsavedChanges) cs.primary else cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        val saveActive = hasUnsavedChanges || state.isSaving || isExportingSave
                        val saveContainerColor by animateColorAsState(
                            targetValue = if (saveActive) cs.primary else cs.primaryContainer,
                            animationSpec = tween(durationMillis = 180),
                            label = "studioSaveContainer",
                        )
                        val saveContentColor by animateColorAsState(
                            targetValue = if (saveActive) cs.onPrimary else cs.onPrimaryContainer,
                            animationSpec = tween(durationMillis = 180),
                            label = "studioSaveContent",
                        )
                        Surface(
                            onClick = handleSaveClick,
                            enabled = isVisible && !state.isLoading && !state.isSaving && !isExportingSave && !isSwitchingMode,
                            shape = CircleShape,
                            color = saveContainerColor,
                            contentColor = saveContentColor,
                            tonalElevation = 0.dp,
                            shadowElevation = if (saveActive) 4.dp else 0.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (state.isSaving || isExportingSave) {
                                    ExpressiveLoadingIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = saveContentColor,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.quick_edit_save),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    // Row 2: Visual | Source pill toggle + Template + Search + Outline + Append + External
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StudioModeTogglePill(
                            selectedMode = editorMode,
                            enabled = editorActionsEnabled,
                            containerColor = chromeContainerColor,
                            borderColor = chromeBorderColor,
                            onSelectMode = switchMode,
                        )

                        Spacer(modifier = Modifier.width(4.dp))

                        // Templates (+) button
                        Surface(
                            onClick = { showTemplatesSheet = true },
                            enabled = editorActionsEnabled,
                            shape = CircleShape,
                            color = cs.secondaryContainer,
                            contentColor = cs.onSecondaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Insert template",
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Template",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                            }
                        }

                        // Find & Replace button
                        Surface(
                            onClick = {
                                val next = !showFindBar
                                showFindBar = next
                                if (!next) {
                                    studioWebView?.evalStudioCall("clearFind")
                                    visualFindCount = 0
                                    visualFindIndex = -1
                                }
                            },
                            enabled = editorActionsEnabled,
                            shape = CircleShape,
                            color = if (showFindBar) cs.primaryContainer else chromeContainerColor,
                            contentColor = if (showFindBar) cs.onPrimaryContainer else cs.onSurface,
                            border = BorderStroke(1.dp, chromeBorderColor),
                            modifier = Modifier.size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Find and replace",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        // Chapter Outline Jump button
                        Surface(
                            onClick = handleOpenOutline,
                            enabled = editorActionsEnabled,
                            shape = CircleShape,
                            color = chromeContainerColor,
                            contentColor = cs.onSurface,
                            border = BorderStroke(1.dp, chromeBorderColor),
                            modifier = Modifier.size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.List,
                                    contentDescription = "Chapter outline",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        // Append / Merge Chapter button
                        Surface(
                            onClick = { showAppendDialog = true },
                            enabled = editorActionsEnabled,
                            shape = CircleShape,
                            color = chromeContainerColor,
                            contentColor = cs.onSurface,
                            border = BorderStroke(1.dp, chromeBorderColor),
                            modifier = Modifier.size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.PostAdd,
                                    contentDescription = "Append or merge chapter",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        // Quiet Open in External App safety hatch
                        if (onOpenExternal != null) {
                            Surface(
                                onClick = { latestOnOpenExternal?.invoke() },
                                enabled = isVisible && !state.isLoading && !state.isSaving && !isExportingSave,
                                shape = CircleShape,
                                color = chromeContainerColor,
                                contentColor = cs.onSurfaceVariant,
                                border = BorderStroke(1.dp, chromeBorderColor),
                                modifier = Modifier.size(34.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = "Open in external editor",
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Collapsible Find & Replace Bar
                    AnimatedVisibility(
                        visible = showFindBar,
                        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(tween(150)),
                        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(tween(120)),
                    ) {
                        val isVisualFind = editorMode == StudioEditorMode.VISUAL
                        val matchCount = if (isVisualFind) visualFindCount else sourceMatchRanges.size
                        val activeDisplayIndex = when {
                            matchCount == 0 -> 0
                            isVisualFind -> (visualFindIndex + 1).coerceIn(1, matchCount)
                            else -> (sourceFindIndex + 1).coerceIn(1, matchCount)
                        }
                        val jumpFind: (Int) -> Unit = { delta ->
                            if (matchCount > 0) {
                                if (isVisualFind) {
                                    val nextIdx = (visualFindIndex + delta).let { ((it % matchCount) + matchCount) % matchCount }
                                    studioWebView?.evaluateJavascript(
                                        "(function(){ return window.StudioEditor ? window.StudioEditor.jumpToMatch($nextIdx) : '{\"count\":0,\"index\":-1}'; })();",
                                    ) { raw ->
                                        val (count, index) = parseFindResultJson(decodeJsEvaluatedString(raw))
                                        visualFindCount = count
                                        visualFindIndex = index
                                    }
                                } else {
                                    val nextIdx = (sourceFindIndex + delta).let { ((it % matchCount) + matchCount) % matchCount }
                                    sourceFindIndex = nextIdx
                                    jumpSourceToRange(sourceMatchRanges[nextIdx])
                                }
                            }
                        }
                        val doReplaceOne: () -> Unit = {
                            if (matchCount > 0) {
                                hasUnsavedChanges = true
                                if (isVisualFind) {
                                    val quotedRep = JSONObject.quote(replaceQuery)
                                    studioWebView?.evaluateJavascript(
                                        "(function(){ return window.StudioEditor ? window.StudioEditor.replaceCurrent($quotedRep) : '{\"count\":0,\"index\":-1}'; })();",
                                    ) { raw ->
                                        val (count, index) = parseFindResultJson(decodeJsEvaluatedString(raw))
                                        visualFindCount = count
                                        visualFindIndex = index
                                    }
                                } else {
                                    val range = sourceMatchRanges[sourceFindIndex.coerceIn(0, sourceMatchRanges.lastIndex)]
                                    val text = sourceFieldValue.text
                                    val start = range.first.coerceIn(0, text.length)
                                    val end = (range.last + 1).coerceIn(start, text.length)
                                    val updated = text.substring(0, start) + replaceQuery + text.substring(end)
                                    sourceFieldValue = TextFieldValue(
                                        text = updated,
                                        selection = TextRange(start + replaceQuery.length),
                                    )
                                }
                            }
                        }
                        val doReplaceAll: () -> Unit = {
                            if (findQuery.isNotEmpty()) {
                                if (isVisualFind) {
                                    val quotedQ = JSONObject.quote(findQuery)
                                    val quotedRep = JSONObject.quote(replaceQuery)
                                    studioWebView?.evaluateJavascript(
                                        "(function(){ return window.StudioEditor ? window.StudioEditor.replaceAll($quotedQ, $quotedRep) : '{\"count\":0,\"index\":-1,\"replaced\":0}'; })();",
                                    ) { raw ->
                                        val decoded = decodeJsEvaluatedString(raw)
                                        val replaced = runCatching { JSONObject(decoded ?: "{}").optInt("replaced", 0) }.getOrDefault(0)
                                        visualFindCount = 0
                                        visualFindIndex = -1
                                        if (replaced > 0) {
                                            hasUnsavedChanges = true
                                            Toast.makeText(context, "Replaced $replaced match${if (replaced == 1) "" else "es"}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                } else {
                                    val ranges = sourceMatchRanges
                                    if (ranges.isNotEmpty()) {
                                        val sb = StringBuilder()
                                        val text = sourceFieldValue.text
                                        var cursor = 0
                                        for (r in ranges) {
                                            if (r.first >= cursor && r.last < text.length) {
                                                sb.append(text, cursor, r.first)
                                                sb.append(replaceQuery)
                                                cursor = r.last + 1
                                            }
                                        }
                                        if (cursor < text.length) sb.append(text, cursor, text.length)
                                        sourceFieldValue = TextFieldValue(
                                            text = sb.toString(),
                                            selection = TextRange(0),
                                        )
                                        sourceFindIndex = 0
                                        hasUnsavedChanges = true
                                        Toast.makeText(context, "Replaced ${ranges.size} match${if (ranges.size == 1) "" else "es"}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        }

                        StudioFindReplaceBar(
                            findQuery = findQuery,
                            replaceQuery = replaceQuery,
                            matchLabel = if (findQuery.isEmpty()) "" else "$activeDisplayIndex / $matchCount",
                            hasMatches = matchCount > 0,
                            containerColor = chromeContainerColor,
                            borderColor = chromeBorderColor,
                            onFindQueryChange = { findQuery = it },
                            onReplaceQueryChange = { replaceQuery = it },
                            onPrev = { jumpFind(-1) },
                            onNext = { jumpFind(1) },
                            onReplaceOne = doReplaceOne,
                            onReplaceAll = doReplaceAll,
                            onClose = {
                                showFindBar = false
                                studioWebView?.evalStudioCall("clearFind")
                                visualFindCount = 0
                                visualFindIndex = -1
                            },
                        )
                    }

                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = chromeBorderColor.copy(alpha = if (isAmoled) 0.45f else 0.65f),
                    )
                }
            }

            // Editor Body: Visual Offline WebView Studio OR Raw Source Markdown Editor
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
                            initialScale = 0.98f,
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
                            targetScale = 0.98f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                        ),
                    ),
            ) {
                when {
                    state.isLoading || isConvertingHtml -> {
                        ExpressiveLoadingIndicator(
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }

                    editorMode == StudioEditorMode.VISUAL -> {
                        StudioWebViewEditor(
                            pageBgArgb = pageBgColor.toArgb(),
                            onWebViewCreated = { wv ->
                                studioWebView = wv
                                isWebViewReady = false
                            },
                            onWebViewDisposed = {
                                studioWebView = null
                                isWebViewReady = false
                            },
                            onPageReady = {
                                isWebViewReady = true
                            },
                            onContentChanged = { html ->
                                liveHtml = html
                                if (latestBaselineHtml.isNotEmpty() && html.trim() != latestBaselineHtml) {
                                    hasUnsavedChanges = true
                                } else if (latestBaselineHtml.isEmpty() && html.isNotBlank()) {
                                    hasUnsavedChanges = true
                                }
                            },
                            onCursorContextChanged = { contextJson ->
                                cursorContext = StudioCursorContext.fromJson(contextJson)
                            },
                            onScrollFractionChanged = { frac ->
                                if (!latestIsDraggingScrollbar) {
                                    visualScrollFraction = frac.toFloat().coerceIn(0f, 1f)
                                }
                            },
                        )

                        if (!isSwitchingMode) {
                            StudioFastScrollbar(
                                fraction = visualScrollFraction,
                                onFractionChange = { next ->
                                    visualScrollFraction = next
                                    studioWebView?.evalStudioRaw("window.StudioEditor && window.StudioEditor.scrollToFraction($next);")
                                },
                                onDragStateChanged = { dragging -> isDraggingScrollbar = dragging },
                                modifier = Modifier.align(Alignment.CenterEnd),
                            )
                        }
                    }

                    else -> {
                        var didInitialSourceScroll by remember(state.initialText, state.initialCursorOffset) {
                            mutableStateOf(false)
                        }
                        val viewportMarginPx = with(LocalDensity.current) { 72.dp.toPx() }

                        LaunchedEffect(sourceTextLayoutResult, didInitialSourceScroll) {
                            val layout = sourceTextLayoutResult ?: return@LaunchedEffect
                            if (!didInitialSourceScroll && state.initialCursorOffset > 0 && !isMarkdown) {
                                val safeOffset = state.initialCursorOffset.coerceIn(0, sourceFieldValue.text.length)
                                val line = layout.getLineForOffset(safeOffset)
                                val lineTop = layout.getLineTop(line)
                                sourceScrollState.scrollTo((lineTop - viewportMarginPx).toInt().coerceAtLeast(0))
                                didInitialSourceScroll = true
                            }
                        }

                        LaunchedEffect(pendingSourceJumpOffset, sourceTextLayoutResult) {
                            val targetOffset = pendingSourceJumpOffset ?: return@LaunchedEffect
                            val layout = sourceTextLayoutResult ?: return@LaunchedEffect
                            val safeOffset = targetOffset.coerceIn(0, sourceFieldValue.text.length)
                            val line = layout.getLineForOffset(safeOffset)
                            val lineTop = layout.getLineTop(line)
                            sourceScrollState.animateScrollTo(
                                (lineTop - viewportMarginPx).toInt().coerceAtLeast(0),
                            )
                            pendingSourceJumpOffset = null
                        }

                        BasicTextField(
                            value = sourceFieldValue,
                            onValueChange = { updated ->
                                if (updated.text != latestSourceFieldValue.text) {
                                    hasUnsavedChanges = true
                                }
                                sourceFieldValue = updated
                            },
                            enabled = !state.isSaving && !isExportingSave,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = (editorFontSizeSp - 1f).coerceIn(11f, 24f).sp,
                                lineHeight = editorLineHeight,
                                color = pageTextColor,
                            ),
                            cursorBrush = SolidColor(cs.primary),
                            onTextLayout = { sourceTextLayoutResult = it },
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(sourceScrollState)
                                .padding(start = horizontalMarginDp, end = horizontalMarginDp + 12.dp, top = 14.dp, bottom = 14.dp),
                        )

                        if (sourceScrollState.maxValue > 0) {
                            val sourceFraction = (sourceScrollState.value.toFloat() / sourceScrollState.maxValue.toFloat())
                                .coerceIn(0f, 1f)
                            StudioFastScrollbar(
                                fraction = sourceFraction,
                                onFractionChange = { next ->
                                    val targetPx = (next * sourceScrollState.maxValue).roundToInt()
                                    coroutineScope.launch {
                                        sourceScrollState.scrollTo(targetPx)
                                    }
                                },
                                onDragStateChanged = { dragging -> isDraggingScrollbar = dragging },
                                modifier = Modifier.align(Alignment.CenterEnd),
                            )
                        }
                    }
                }

                if (isSwitchingMode && !state.isLoading && !isConvertingHtml) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(pageBgColor.copy(alpha = 0.72f))
                            .consumeClick(),
                        contentAlignment = Alignment.Center,
                    ) {
                        ExpressiveLoadingIndicator()
                    }
                }
            }

            // Bottom M3 Expressive Formatting Dock pinned smoothly above keyboard
            Column(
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
                            .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
                    )
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Contextual Table Tools Pill (smoothly animated when cursor is inside a table)
                AnimatedVisibility(
                    visible = editorMode == StudioEditorMode.VISUAL && cursorContext.inTable,
                    enter = fadeIn(tween(160)) + expandVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                        expandFrom = Alignment.Bottom,
                    ),
                    exit = fadeOut(tween(120)) + shrinkVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                        shrinkTowards = Alignment.Bottom,
                    ),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = cs.primaryContainer,
                        contentColor = cs.onPrimaryContainer,
                        tonalElevation = 0.dp,
                        shadowElevation = 6.dp,
                        border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.25f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TableChart,
                                contentDescription = null,
                                tint = cs.onPrimaryContainer,
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .size(16.dp),
                            )
                            StudioTableChip(
                                label = "+ Row",
                                enabled = editorActionsEnabled,
                                onClick = {
                                    hasUnsavedChanges = true
                                    studioWebView?.evalStudioCall("tableAction", "addRow")
                                },
                            )
                            StudioTableChip(
                                label = "- Row",
                                enabled = editorActionsEnabled,
                                onClick = {
                                    hasUnsavedChanges = true
                                    studioWebView?.evalStudioCall("tableAction", "deleteRow")
                                },
                            )
                            StudioTableChip(
                                label = "+ Col",
                                enabled = editorActionsEnabled,
                                onClick = {
                                    hasUnsavedChanges = true
                                    studioWebView?.evalStudioCall("tableAction", "addCol")
                                },
                            )
                            StudioTableChip(
                                label = "- Col",
                                enabled = editorActionsEnabled,
                                onClick = {
                                    hasUnsavedChanges = true
                                    studioWebView?.evalStudioCall("tableAction", "deleteCol")
                                },
                            )
                        }
                    }
                }

                // Scrollable main formatting dock
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = chromeContainerColor,
                    tonalElevation = 0.dp,
                    shadowElevation = 8.dp,
                    border = BorderStroke(1.dp, chromeBorderColor),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val isVisual = editorMode == StudioEditorMode.VISUAL
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (isVisual) {
                            StudioFormatIconButton(
                                icon = Icons.Rounded.Undo,
                                contentDescription = "Undo",
                                enabled = editorActionsEnabled && cursorContext.canUndo,
                                isActive = false,
                                onClick = { studioWebView?.evalStudioCall("undo") },
                            )
                            StudioFormatIconButton(
                                icon = Icons.Rounded.Redo,
                                contentDescription = "Redo",
                                enabled = editorActionsEnabled && cursorContext.canRedo,
                                isActive = false,
                                onClick = { studioWebView?.evalStudioCall("redo") },
                            )
                            StudioDockDivider(color = chromeBorderColor)
                        }

                        StudioFormatTextButton(
                            label = "H1",
                            contentDescription = "Heading 1",
                            enabled = editorActionsEnabled,
                            isActive = isVisual && cursorContext.heading == 1,
                            onClick = {
                                hasUnsavedChanges = true
                                if (isVisual) {
                                    val nextLevel = if (cursorContext.heading == 1) 0 else 1
                                    studioWebView?.evalStudioRaw("window.StudioEditor && window.StudioEditor.setHeading($nextLevel);")
                                } else {
                                    sourceFieldValue = insertHeading(sourceFieldValue, level = 1)
                                }
                            },
                        )
                        StudioFormatTextButton(
                            label = "H2",
                            contentDescription = "Heading 2",
                            enabled = editorActionsEnabled,
                            isActive = isVisual && cursorContext.heading == 2,
                            onClick = {
                                hasUnsavedChanges = true
                                if (isVisual) {
                                    val nextLevel = if (cursorContext.heading == 2) 0 else 2
                                    studioWebView?.evalStudioRaw("window.StudioEditor && window.StudioEditor.setHeading($nextLevel);")
                                } else {
                                    sourceFieldValue = insertHeading(sourceFieldValue, level = 2)
                                }
                            },
                        )
                        StudioFormatIconButton(
                            icon = Icons.Rounded.FormatBold,
                            contentDescription = stringResource(R.string.quick_edit_bold),
                            enabled = editorActionsEnabled,
                            isActive = isVisual && cursorContext.isBold,
                            onClick = {
                                hasUnsavedChanges = true
                                if (isVisual) {
                                    studioWebView?.evalStudioRaw("window.StudioEditor && window.StudioEditor.execCommand('bold', null);")
                                } else {
                                    sourceFieldValue = wrapOrInsertMarkdown(sourceFieldValue, "**", "**")
                                }
                            },
                        )
                        StudioFormatIconButton(
                            icon = Icons.Rounded.FormatItalic,
                            contentDescription = stringResource(R.string.quick_edit_italic),
                            enabled = editorActionsEnabled,
                            isActive = isVisual && cursorContext.isItalic,
                            onClick = {
                                hasUnsavedChanges = true
                                if (isVisual) {
                                    studioWebView?.evalStudioRaw("window.StudioEditor && window.StudioEditor.execCommand('italic', null);")
                                } else {
                                    sourceFieldValue = wrapOrInsertMarkdown(sourceFieldValue, "*", "*")
                                }
                            },
                        )
                        StudioFormatIconButton(
                            icon = Icons.Rounded.FormatListBulleted,
                            contentDescription = "Bullet list",
                            enabled = editorActionsEnabled,
                            isActive = isVisual && cursorContext.isBulletList,
                            onClick = {
                                hasUnsavedChanges = true
                                if (isVisual) {
                                    studioWebView?.evalStudioRaw("window.StudioEditor && window.StudioEditor.execCommand('insertUnorderedList', null);")
                                } else {
                                    sourceFieldValue = insertLinePrefix(sourceFieldValue, "- ")
                                }
                            },
                        )

                        StudioDockDivider(color = chromeBorderColor)

                        StudioFormatIconButton(
                            icon = Icons.Rounded.FormatAlignLeft,
                            contentDescription = "Align left",
                            enabled = editorActionsEnabled && isVisual,
                            isActive = isVisual && cursorContext.align == "left",
                            onClick = {
                                hasUnsavedChanges = true
                                studioWebView?.evalStudioCall("align", "left")
                            },
                        )
                        StudioFormatIconButton(
                            icon = Icons.Rounded.FormatAlignCenter,
                            contentDescription = "Align center",
                            enabled = editorActionsEnabled && isVisual,
                            isActive = isVisual && cursorContext.align == "center",
                            onClick = {
                                hasUnsavedChanges = true
                                studioWebView?.evalStudioCall("align", "center")
                            },
                        )
                        StudioFormatIconButton(
                            icon = Icons.Rounded.FormatAlignRight,
                            contentDescription = "Align right",
                            enabled = editorActionsEnabled && isVisual,
                            isActive = isVisual && cursorContext.align == "right",
                            onClick = {
                                hasUnsavedChanges = true
                                studioWebView?.evalStudioCall("align", "right")
                            },
                        )

                        StudioDockDivider(color = chromeBorderColor)

                        if (!isVisual || !cursorContext.inTable) {
                            StudioFormatIconButton(
                                icon = Icons.Rounded.TableChart,
                                contentDescription = "Insert table",
                                enabled = editorActionsEnabled,
                                isActive = false,
                                onClick = {
                                    hasUnsavedChanges = true
                                    if (isVisual) {
                                        studioWebView?.evalStudioCall("tableAction", "insertTable")
                                    } else {
                                        sourceFieldValue = insertTextAtCursor(
                                            tfv = sourceFieldValue,
                                            snippet = DEFAULT_GFM_TABLE,
                                            ensureBlankLines = true,
                                        )
                                    }
                                },
                            )
                        }

                        if (!isVisual) {
                            StudioFormatIconButton(
                                icon = Icons.Rounded.HorizontalRule,
                                contentDescription = stringResource(R.string.quick_edit_scene_break),
                                enabled = editorActionsEnabled,
                                isActive = false,
                                onClick = {
                                    hasUnsavedChanges = true
                                    sourceFieldValue = insertSceneBreak(sourceFieldValue)
                                },
                            )
                        }

                        StudioFormatIconButton(
                            icon = Icons.Rounded.Add,
                            contentDescription = "Insert template",
                            enabled = editorActionsEnabled,
                            isActive = false,
                            onClick = { showTemplatesSheet = true },
                        )
                    }
                }
            }
        }
    }

    if (showTemplatesSheet) {
        TemplatesBottomSheet(
            onDismiss = { showTemplatesSheet = false },
            onSelectTemplate = handleInsertTemplate,
        )
    }

    if (showAppendDialog) {
        AppendChapterDialog(
            onDismiss = { showAppendDialog = false },
            onAppendContent = handleAppendChapterContent,
        )
    }

    if (showOutlineDialog) {
        StudioOutlineDialog(
            headings = outlineHeadings,
            onDismiss = { showOutlineDialog = false },
            onSelectHeading = { index, heading ->
                showOutlineDialog = false
                if (editorMode == StudioEditorMode.VISUAL) {
                    studioWebView?.evalStudioRaw("window.StudioEditor && window.StudioEditor.scrollToHeading($index);")
                } else {
                    jumpSourceToOffset(heading.charOffset)
                }
            },
        )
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
                        contentColor = cs.error,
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

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun StudioWebViewEditor(
    pageBgArgb: Int,
    onWebViewCreated: (WebView) -> Unit,
    onWebViewDisposed: () -> Unit,
    onPageReady: (WebView) -> Unit,
    onContentChanged: (String) -> Unit,
    onCursorContextChanged: (String) -> Unit,
    onScrollFractionChanged: (Double) -> Unit,
) {
    val context = LocalContext.current
    val latestOnPageReady by rememberUpdatedState(onPageReady)
    val latestOnContentChanged by rememberUpdatedState(onContentChanged)
    val latestOnCursorContextChanged by rememberUpdatedState(onCursorContextChanged)
    val latestOnScrollFractionChanged by rememberUpdatedState(onScrollFractionChanged)

    val webView = remember(context) {
        var didSignalReady = false
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setBackgroundColor(pageBgArgb)
            overScrollMode = View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            isFocusable = true
            isFocusableInTouchMode = true

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = false
                databaseEnabled = false
                allowFileAccess = true
                allowContentAccess = false
                @Suppress("DEPRECATION")
                allowFileAccessFromFileURLs = false
                @Suppress("DEPRECATION")
                allowUniversalAccessFromFileURLs = false
                blockNetworkLoads = true
                blockNetworkImage = true
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                cacheMode = WebSettings.LOAD_NO_CACHE
                defaultTextEncodingName = "UTF-8"
                useWideViewPort = true
                loadWithOverviewMode = true
                setSupportZoom(false)
                builtInZoomControls = false
                displayZoomControls = false
            }

            val bridge = StudioJsBridge(
                onReadyCallback = {
                    if (!didSignalReady) {
                        didSignalReady = true
                        latestOnPageReady(this)
                    }
                },
                onContentChangedCallback = { html -> latestOnContentChanged(html) },
                onCursorContextChangedCallback = { json -> latestOnCursorContextChanged(json) },
                onScrollFractionChangedCallback = { frac -> latestOnScrollFractionChanged(frac) },
            )
            addJavascriptInterface(bridge, STUDIO_BRIDGE_NAME)

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): Boolean {
                    val url = request?.url?.toString().orEmpty()
                    return !isAllowedStudioAssetUrl(url)
                }

                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): WebResourceResponse? {
                    val url = request?.url?.toString().orEmpty()
                    return if (isAllowedStudioAssetUrl(url)) {
                        super.shouldInterceptRequest(view, request)
                    } else {
                        WebResourceResponse(
                            "text/plain",
                            "UTF-8",
                            403,
                            "Blocked",
                            emptyMap(),
                            ByteArrayInputStream(ByteArray(0)),
                        )
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (view != null && !didSignalReady) {
                        didSignalReady = true
                        latestOnPageReady(view)
                    }
                }
            }

            loadUrl(STUDIO_ASSET_URL)
        }
    }

    DisposableEffect(webView) {
        onWebViewCreated(webView)
        onDispose {
            onWebViewDisposed()
            runCatching {
                webView.stopLoading()
                webView.removeJavascriptInterface(STUDIO_BRIDGE_NAME)
                webView.webViewClient = WebViewClient()
                webView.destroy()
            }
        }
    }

    AndroidView(
        factory = { webView },
        modifier = Modifier.fillMaxSize(),
        update = { wv ->
            wv.setBackgroundColor(pageBgArgb)
        },
    )
}

@Composable
private fun StudioModeTogglePill(
    selectedMode: StudioEditorMode,
    enabled: Boolean,
    containerColor: Color,
    borderColor: Color,
    onSelectMode: (StudioEditorMode) -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            StudioModeSegment(
                label = "Visual",
                icon = Icons.Rounded.Edit,
                selected = selectedMode == StudioEditorMode.VISUAL,
                enabled = enabled,
                onClick = { onSelectMode(StudioEditorMode.VISUAL) },
            )
            StudioModeSegment(
                label = "Source",
                icon = Icons.Rounded.Code,
                selected = selectedMode == StudioEditorMode.SOURCE,
                enabled = enabled,
                onClick = { onSelectMode(StudioEditorMode.SOURCE) },
            )
        }
    }
}

@Composable
private fun StudioModeSegment(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val bg by animateColorAsState(
        targetValue = if (selected) cs.primaryContainer else Color.Transparent,
        animationSpec = tween(durationMillis = 160),
        label = "studioSegmentBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
        animationSpec = tween(durationMillis = 160),
        label = "studioSegmentFg",
    )
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = bg,
        contentColor = fg,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun StudioFormatIconButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    isActive: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val bg by animateColorAsState(
        targetValue = if (isActive) cs.primaryContainer else Color.Transparent,
        animationSpec = tween(durationMillis = 140),
        label = "studioBtnBg",
    )
    val fg = when {
        !enabled -> cs.onSurface.copy(alpha = 0.34f)
        isActive -> cs.onPrimaryContainer
        else -> cs.onSurfaceVariant
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = bg,
        contentColor = fg,
        modifier = Modifier.size(40.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun StudioFormatTextButton(
    label: String,
    contentDescription: String,
    enabled: Boolean,
    isActive: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val bg by animateColorAsState(
        targetValue = if (isActive) cs.primaryContainer else Color.Transparent,
        animationSpec = tween(durationMillis = 140),
        label = "studioTextBtnBg",
    )
    val fg = when {
        !enabled -> cs.onSurface.copy(alpha = 0.34f)
        isActive -> cs.onPrimaryContainer
        else -> cs.onSurfaceVariant
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = bg,
        contentColor = fg,
        modifier = Modifier.size(40.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun StudioTableChip(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = cs.surface.copy(alpha = 0.72f),
        contentColor = cs.onSurface,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun StudioDockDivider(color: Color) {
    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .width(1.dp)
            .height(20.dp),
    ) {
        Surface(
            color = color,
            modifier = Modifier.fillMaxSize(),
        ) {}
    }
}

@Composable
private fun AppendChapterDialog(
    onDismiss: () -> Unit,
    onAppendContent: (String) -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var chapterTitle by remember { mutableStateOf("") }
    var chapterBody by remember { mutableStateOf("") }
    var isReadingFile by remember { mutableStateOf(false) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        isReadingFile = true
        coroutineScope.launch {
            val fileText = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).readText()
                    }
                }.getOrNull()
            }
            isReadingFile = false
            if (fileText.isNullOrBlank()) {
                Toast.makeText(
                    context,
                    "Could not read selected file",
                    Toast.LENGTH_SHORT,
                ).show()
            } else {
                onAppendContent(fileText)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Append or merge chapter") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        filePickerLauncher.launch(
                            arrayOf("text/markdown", "text/plain", "text/*"),
                        )
                    },
                    enabled = !isReadingFile,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    if (isReadingFile) {
                        ExpressiveLoadingIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.FileOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pick .md / .txt file")
                }

                HorizontalDivider()

                Text(
                    text = "Or add a new # Chapter section",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = chapterTitle,
                    onValueChange = { chapterTitle = it },
                    label = { Text("Chapter title") },
                    placeholder = { Text("Chapter 2: Balance Sheet") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = chapterBody,
                    onValueChange = { chapterBody = it },
                    label = { Text("Quick content (optional)") },
                    placeholder = { Text("Start writing here…") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedTitle = chapterTitle.trim()
                    val trimmedBody = chapterBody.trim()
                    val headingLine = if (trimmedTitle.startsWith("#")) {
                        trimmedTitle
                    } else {
                        "# $trimmedTitle"
                    }
                    val composed = if (trimmedBody.isEmpty()) {
                        headingLine
                    } else {
                        "$headingLine\n\n$trimmedBody"
                    }
                    onAppendContent(composed)
                },
                enabled = !isReadingFile && chapterTitle.isNotBlank(),
            ) {
                Text("Append")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun StudioFastScrollbar(
    fraction: Float,
    onFractionChange: (Float) -> Unit,
    onDragStateChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val density = LocalDensity.current
    var isDragging by remember { mutableStateOf(false) }
    val latestOnFractionChange by rememberUpdatedState(onFractionChange)
    val latestOnDragStateChanged by rememberUpdatedState(onDragStateChanged)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .width(24.dp)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        val thumbHeightDp = 44.dp
        val trackHeightPx = with(density) { (maxHeight - thumbHeightDp).coerceAtLeast(1.dp).toPx() }
        val latestTrackHeightPx by rememberUpdatedState(trackHeightPx)
        val clampedFraction = fraction.coerceIn(0f, 1f)
        val thumbOffsetY = (clampedFraction * trackHeightPx).roundToInt()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val next = (offset.y / latestTrackHeightPx).coerceIn(0f, 1f)
                        latestOnFractionChange(next)
                    }
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { startOffset ->
                            isDragging = true
                            latestOnDragStateChanged(true)
                            val next = (startOffset.y / latestTrackHeightPx).coerceIn(0f, 1f)
                            latestOnFractionChange(next)
                        },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            val next = (change.position.y / latestTrackHeightPx).coerceIn(0f, 1f)
                            latestOnFractionChange(next)
                        },
                        onDragEnd = {
                            isDragging = false
                            latestOnDragStateChanged(false)
                        },
                        onDragCancel = {
                            isDragging = false
                            latestOnDragStateChanged(false)
                        },
                    )
                },
            contentAlignment = Alignment.TopCenter,
        ) {
            // Subtle track
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(3.dp)
                    .background(
                        color = cs.outlineVariant.copy(alpha = if (isDragging) 0.55f else 0.25f),
                        shape = CircleShape,
                    ),
            )
            // Draggable pill thumb
            Box(
                modifier = Modifier
                    .offset { IntOffset(0, thumbOffsetY) }
                    .width(if (isDragging) 8.dp else 5.dp)
                    .height(thumbHeightDp)
                    .background(
                        color = if (isDragging) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.48f),
                        shape = CircleShape,
                    ),
            )
        }
    }
}

@Composable
private fun StudioFindReplaceBar(
    findQuery: String,
    replaceQuery: String,
    matchLabel: String,
    hasMatches: Boolean,
    containerColor: Color,
    borderColor: Color,
    onFindQueryChange: (String) -> Unit,
    onReplaceQueryChange: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onReplaceOne: () -> Unit,
    onReplaceAll: () -> Unit,
    onClose: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Row A: Find input + counter + Prev/Next + Close
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp),
                shape = RoundedCornerShape(12.dp),
                color = containerColor,
                border = BorderStroke(1.dp, borderColor),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (findQuery.isEmpty()) {
                            Text(
                                text = "Find…",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        BasicTextField(
                            value = findQuery,
                            onValueChange = onFindQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodySmall.copy(color = cs.onSurface),
                            cursorBrush = SolidColor(cs.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { onNext() }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (matchLabel.isNotEmpty()) {
                        Text(
                            text = matchLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasMatches) cs.primary else cs.error,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
            StudioMiniCircleIconButton(
                icon = Icons.Rounded.KeyboardArrowUp,
                contentDescription = "Previous match",
                enabled = hasMatches,
                onClick = onPrev,
            )
            StudioMiniCircleIconButton(
                icon = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Next match",
                enabled = hasMatches,
                onClick = onNext,
            )
            StudioMiniCircleIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Close find",
                enabled = true,
                onClick = onClose,
            )
        }

        // Row B: Replace input + Replace + All
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp),
                shape = RoundedCornerShape(12.dp),
                color = containerColor,
                border = BorderStroke(1.dp, borderColor),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (replaceQuery.isEmpty()) {
                        Text(
                            text = "Replace with…",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    BasicTextField(
                        value = replaceQuery,
                        onValueChange = onReplaceQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = cs.onSurface),
                        cursorBrush = SolidColor(cs.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onReplaceOne() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Surface(
                onClick = onReplaceOne,
                enabled = hasMatches,
                shape = CircleShape,
                color = if (hasMatches) cs.secondaryContainer else containerColor,
                contentColor = if (hasMatches) cs.onSecondaryContainer else cs.onSurface.copy(alpha = 0.36f),
            ) {
                Text(
                    text = "Replace",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
            Surface(
                onClick = onReplaceAll,
                enabled = hasMatches,
                shape = CircleShape,
                color = if (hasMatches) cs.primaryContainer else containerColor,
                contentColor = if (hasMatches) cs.onPrimaryContainer else cs.onSurface.copy(alpha = 0.36f),
            ) {
                Text(
                    text = "All",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun StudioMiniCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = if (enabled) cs.onSurface else cs.onSurface.copy(alpha = 0.32f),
        modifier = Modifier.size(32.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun StudioOutlineDialog(
    headings: List<MarkdownStudioConverter.MarkdownHeading>,
    onDismiss: () -> Unit,
    onSelectHeading: (Int, MarkdownStudioConverter.MarkdownHeading) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Chapter Outline",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            if (headings.isEmpty()) {
                Text(
                    text = "No headings found yet. Add H1 or H2 headings to jump between sections.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    itemsIndexed(headings) { index, heading ->
                        val indentDp = ((heading.level - 1).coerceIn(0, 4) * 14).dp
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectHeading(index, heading) }
                                .padding(start = indentDp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (heading.level == 1) cs.primaryContainer else cs.surfaceContainerHigh,
                                contentColor = if (heading.level == 1) cs.onPrimaryContainer else cs.onSurfaceVariant,
                            ) {
                                Text(
                                    text = "H${heading.level}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                            Text(
                                text = heading.title,
                                style = if (heading.level == 1) {
                                    MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                } else {
                                    MaterialTheme.typography.bodyMedium
                                },
                                color = cs.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

private fun findRangesInSource(text: String, query: String): List<IntRange> {
    if (text.isEmpty() || query.isEmpty()) return emptyList()
    val results = mutableListOf<IntRange>()
    var searchFrom = 0
    val step = query.length.coerceAtLeast(1)
    while (searchFrom <= text.length - step) {
        val idx = text.indexOf(query, startIndex = searchFrom, ignoreCase = true)
        if (idx < 0) break
        results.add(idx until (idx + step))
        searchFrom = idx + step
    }
    return results
}

private fun parseFindResultJson(raw: String?): Pair<Int, Int> {
    if (raw.isNullOrBlank()) return 0 to -1
    return runCatching {
        val obj = JSONObject(raw)
        val count = obj.optInt("count", 0).coerceAtLeast(0)
        val index = obj.optInt("index", -1)
        count to index
    }.getOrDefault(0 to -1)
}

private fun isAllowedStudioAssetUrl(url: String): Boolean {
    if (!url.startsWith(STUDIO_ASSET_PREFIX)) return false
    val decodedPath = runCatching { Uri.decode(url) }.getOrDefault(url)
    return !decodedPath.contains("..")
}

private fun Color.toCssHex(): String {
    val argb = toArgb()
    return String.format(Locale.US, "#%06X", 0xFFFFFF and argb)
}

private fun WebView.evalStudioRaw(js: String) {
    evaluateJavascript(js, null)
}

private fun WebView.evalStudioCall(method: String, arg: String? = null) {
    val script = if (arg == null) {
        "window.StudioEditor && window.StudioEditor.$method();"
    } else {
        val quoted = JSONObject.quote(arg)
        "window.StudioEditor && window.StudioEditor.$method($quoted);"
    }
    evaluateJavascript(script, null)
}

private fun decodeJsEvaluatedString(raw: String?): String? {
    if (raw == null || raw == "null") return null
    return runCatching {
        val value = JSONTokener(raw).nextValue()
        value as? String
    }.getOrNull()
}

private fun insertHeading(tfv: TextFieldValue, level: Int): TextFieldValue {
    val prefix = "#".repeat(level.coerceIn(1, 6)) + " "
    val text = tfv.text
    val start = tfv.selection.min.coerceIn(0, text.length)
    val end = tfv.selection.max.coerceIn(start, text.length)
    return if (start == end) {
        val atLineStart = start == 0 || text[start - 1] == '\n'
        val insert = if (atLineStart) prefix else "\n$prefix"
        val updated = text.substring(0, start) + insert + text.substring(end)
        TextFieldValue(
            text = updated,
            selection = TextRange(start + insert.length),
        )
    } else {
        val lineStart = if (start == 0) 0 else text.lastIndexOf('\n', start - 1) + 1
        if (text.startsWith(prefix, startIndex = lineStart)) {
            tfv
        } else {
            val updated = text.substring(0, lineStart) + prefix + text.substring(lineStart)
            TextFieldValue(
                text = updated,
                selection = TextRange(start + prefix.length, end + prefix.length),
            )
        }
    }
}

private fun insertLinePrefix(tfv: TextFieldValue, prefix: String): TextFieldValue {
    val text = tfv.text
    val start = tfv.selection.min.coerceIn(0, text.length)
    val lineStart = if (start == 0) 0 else text.lastIndexOf('\n', start - 1) + 1
    if (text.startsWith(prefix, startIndex = lineStart)) return tfv
    val updated = text.substring(0, lineStart) + prefix + text.substring(lineStart)
    return TextFieldValue(
        text = updated,
        selection = TextRange(start + prefix.length, tfv.selection.max.coerceIn(start, text.length) + prefix.length),
    )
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

private fun insertTextAtCursor(
    tfv: TextFieldValue,
    snippet: String,
    ensureBlankLines: Boolean,
): TextFieldValue {
    val text = tfv.text
    val start = tfv.selection.min.coerceIn(0, text.length)
    val end = tfv.selection.max.coerceIn(start, text.length)
    val leading = if (!ensureBlankLines) {
        ""
    } else {
        when {
            start == 0 -> ""
            text[start - 1] == '\n' -> if (start >= 2 && text[start - 2] == '\n') "" else "\n"
            else -> "\n\n"
        }
    }
    val trailing = if (!ensureBlankLines) {
        ""
    } else {
        when {
            end == text.length -> "\n"
            text[end] == '\n' -> "\n"
            else -> "\n\n"
        }
    }
    val insert = "$leading$snippet$trailing"
    val updated = text.substring(0, start) + insert + text.substring(end)
    return TextFieldValue(
        text = updated,
        selection = TextRange(start + insert.length),
    )
}

private fun insertSceneBreak(tfv: TextFieldValue): TextFieldValue {
    return insertTextAtCursor(tfv = tfv, snippet = "---", ensureBlankLines = true)
}
