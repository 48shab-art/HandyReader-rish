package com.wxn.reader.presentation.sharedComponents

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wxn.reader.presentation.bookReader.components.modals.ConnectedOptionButtonGroup
import com.wxn.reader.ui.theme.LocalAmoledBlack
import com.wxn.reader.ui.theme.M3Motion
import com.wxn.reader.util.ErrorReportManager
import com.wxn.reader.util.translation.BilingualAudioMode
import com.wxn.reader.util.translation.BookTranslationManager
import com.wxn.reader.util.translation.TranslationDisplayMode
import com.wxn.reader.util.translation.HindiTranslationStyle
import com.wxn.reader.util.translation.TranslationEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Detached 28dp M3 Expressive floating translate card shared by EPUB/MD/TXT and PDF readers.
 * Hovering above the bottom bar with borderless tonal surfaces, compact horizontal language strip,
 * plain-English copy, and crisp non-wrapping primary action.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReaderTranslateBottomSheet(
    targetLang: String,
    engine: TranslationEngine,
    displayMode: TranslationDisplayMode,
    hasGeminiKeys: Boolean,
    skipFootnotesInAudio: Boolean,
    isTranslating: Boolean,
    isCached: Boolean,
    statusMessage: String?,
    errorMessage: String?,
    showFootnoteToggle: Boolean = true,
    bottomClearance: Dp = 96.dp,
    bilingualAudioMode: BilingualAudioMode = BilingualAudioMode.TRANSLATED_ONLY,
    hindiStyle: HindiTranslationStyle = HindiTranslationStyle.NATURAL_MIXED,
    bookFormat: String = "Unknown",
    onTargetLangSelected: (String) -> Unit,
    onEngineSelected: (TranslationEngine) -> Unit,
    onDisplayModeSelected: (TranslationDisplayMode) -> Unit,
    onBilingualAudioModeSelected: ((BilingualAudioMode) -> Unit)? = null,
    onHindiStyleSelected: ((HindiTranslationStyle) -> Unit)? = null,
    onSkipFootnotesChanged: (Boolean) -> Unit,
    onTranslateClick: (forceRefresh: Boolean) -> Unit,
    onTranslateOfflineClick: (() -> Unit)? = null,
    onListenClick: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val sheetScope = rememberCoroutineScope()
    val backProgressAnim = remember { Animatable(0f) }
    val enterAnim = remember { Animatable(0f) }
    var isDismissing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        enterAnim.animateTo(
            targetValue = 1f,
            animationSpec = M3Motion.spatialDefault(),
        )
    }

    val animateAndDismiss: () -> Unit = {
        if (!isDismissing) {
            isDismissing = true
            sheetScope.launch {
                enterAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = M3Motion.spatialFast(),
                )
                onDismiss()
            }
        }
    }

    PredictiveBackHandler { progressFlow ->
        try {
            progressFlow.collect { backEvent ->
                backProgressAnim.snapTo(backEvent.progress.coerceIn(0f, 1f))
            }
            backProgressAnim.snapTo(0f)
            animateAndDismiss()
        } catch (_: CancellationException) {
            backProgressAnim.animateTo(0f)
        }
    }

    val screenHeightDp = LocalConfiguration.current.screenHeightDp.dp
    val topSafeInset = WindowInsets.statusBarsIgnoringVisibility
        .union(WindowInsets.displayCutout)
        .asPaddingValues()
        .calculateTopPadding()
    val maxCardHeight = (screenHeightDp - topSafeInset - bottomClearance - 24.dp)
        .coerceIn(260.dp, screenHeightDp * 0.72f)
    val slideDistancePx = with(density) { 120.dp.toPx() }
    val isAmoled = LocalAmoledBlack.current || MaterialTheme.colorScheme.background == Color.Black
    val cardBg = if (isAmoled) Color(0xFF0A0A0C) else MaterialTheme.colorScheme.surfaceContainerLow
    val innerBg = if (isAmoled) Color(0xFF141418) else MaterialTheme.colorScheme.surfaceContainerHigh

    val primaryCodes = remember { setOf("hi", "gu", "mr", "en") }
    val primaryLangs = remember {
        BookTranslationManager.supportedLanguages.filter { it.code in primaryCodes }
    }
    val extraLangs = remember {
        BookTranslationManager.supportedLanguages.filter { it.code !in primaryCodes }
    }
    val selectedIsExtra = remember(targetLang) {
        extraLangs.any { it.code.equals(targetLang, ignoreCase = true) }
    }
    val visibleStripLangs = remember(targetLang, selectedIsExtra) {
        if (selectedIsExtra) {
            val activeExtra = extraLangs.firstOrNull { it.code.equals(targetLang, ignoreCase = true) }
            if (activeExtra != null) primaryLangs + activeExtra else primaryLangs
        } else {
            primaryLangs
        }
    }
    var showMoreLanguages by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        // Animated scrim matching Audio Controls entrance/exit
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = enterAnim.value.coerceIn(0f, 1f)
                    val backFade = (1f - backProgressAnim.value * 0.6f).coerceIn(0f, 1f)
                    alpha = 0.24f * p * backFade
                }
                .background(MaterialTheme.colorScheme.scrim)
                .pointerInput(Unit) {
                    detectTapGestures { animateAndDismiss() }
                },
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(
                    start = 14.dp,
                    end = 14.dp,
                    top = topSafeInset + 16.dp,
                    bottom = bottomClearance,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = cardBg,
                tonalElevation = if (isAmoled) 0.dp else 4.dp,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .widthIn(max = 540.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxCardHeight)
                    .graphicsLayer {
                        val enterP = enterAnim.value
                        val clampedEnter = enterP.coerceIn(0f, 1f)
                        val backP = backProgressAnim.value
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        val s = (0.92f + 0.08f * clampedEnter) * (1f - backP * 0.08f)
                        scaleX = s
                        scaleY = s
                        translationY = (1f - clampedEnter) * slideDistancePx + backP * 72f
                        alpha = ((clampedEnter / 0.35f).coerceIn(0f, 1f)) * (1f - backP * 0.35f).coerceIn(0f, 1f)
                    }
                    .pointerInput(Unit) {
                        detectTapGestures { /* consume touches inside card */ }
                    },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                        )
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Header (dragHandle = null; clean icon + title + concise subtitle + Saved offline badge + close)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = null,
                                modifier = Modifier.padding(8.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Translate",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (isCached) {
                                    "Opens instantly"
                                } else {
                                    "Saves after first translate"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (isCached) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DownloadDone,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "Saved offline",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                        Surface(
                            onClick = animateAndDismiss,
                            shape = CircleShape,
                            color = innerBg,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close",
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    // M3 1.5.0 Connected ButtonGroup Reading Mode selector (Original | Translated | Bilingual)
                    ConnectedOptionButtonGroup(
                        options = TranslationDisplayMode.entries,
                        selectedOption = displayMode,
                        labelProvider = { it.label },
                        onSelect = onDisplayModeSelected,
                    )

                    AnimatedVisibility(
                        visible = displayMode == TranslationDisplayMode.BILINGUAL &&
                            onBilingualAudioModeSelected != null,
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Bilingual Audio",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium,
                            )
                            ConnectedOptionButtonGroup(
                                options = BilingualAudioMode.entries,
                                selectedOption = bilingualAudioMode,
                                labelProvider = { it.label },
                                onSelect = { onBilingualAudioModeSelected?.invoke(it) },
                            )
                        }
                    }

                    // Connected quick language pill strip + expandable More...
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!selectedIsExtra && primaryLangs.size <= 4) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ConnectedOptionButtonGroup(
                                    options = primaryLangs,
                                    selectedOption = primaryLangs.firstOrNull {
                                        it.code.equals(targetLang, ignoreCase = true)
                                    } ?: primaryLangs.first(),
                                    labelProvider = { it.displayName },
                                    onSelect = { onTargetLangSelected(it.code) },
                                    showSelectedCheck = false,
                                    modifier = Modifier.weight(1f),
                                )
                                Surface(
                                    onClick = { showMoreLanguages = !showMoreLanguages },
                                    shape = CircleShape,
                                    color = if (showMoreLanguages) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        innerBg
                                    },
                                    contentColor = if (showMoreLanguages) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                ) {
                                    Box(
                                        modifier = Modifier.size(40.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = if (showMoreLanguages) {
                                                Icons.Rounded.ExpandLess
                                            } else {
                                                Icons.Rounded.ExpandMore
                                            },
                                            contentDescription = "More languages",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        } else {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(horizontal = 2.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                items(visibleStripLangs, key = { it.code }) { lang ->
                                    val selected = targetLang.equals(lang.code, ignoreCase = true)
                                    LanguageTonalPill(
                                        label = lang.displayName,
                                        selected = selected,
                                        onClick = { onTargetLangSelected(lang.code) },
                                    )
                                }
                                item(key = "more_languages") {
                                    Surface(
                                        onClick = { showMoreLanguages = !showMoreLanguages },
                                        shape = CircleShape,
                                        color = if (showMoreLanguages) {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        } else {
                                            innerBg
                                        },
                                        contentColor = if (showMoreLanguages) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text(
                                                text = "More...",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                            Icon(
                                                imageVector = if (showMoreLanguages) {
                                                    Icons.Rounded.ExpandLess
                                                } else {
                                                    Icons.Rounded.ExpandMore
                                                },
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(visible = showMoreLanguages) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                extraLangs.forEach { lang ->
                                    val selected = targetLang.equals(lang.code, ignoreCase = true)
                                    LanguageTonalPill(
                                        label = lang.displayName,
                                        selected = selected,
                                        onClick = {
                                            onTargetLangSelected(lang.code)
                                            showMoreLanguages = false
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // M3 1.5.0 Connected Engine picker (Smart AI | Offline) + crisp subtitle hint
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ConnectedOptionButtonGroup(
                            options = TranslationEngine.entries,
                            selectedOption = engine,
                            labelProvider = { option ->
                                if (option == TranslationEngine.SMART_AI) "Smart AI" else "Offline"
                            },
                            leadingIconProvider = { option ->
                                if (option == TranslationEngine.SMART_AI) Icons.Rounded.AutoAwesome else Icons.Rounded.OfflineBolt
                            },
                            enabledProvider = { option ->
                                !(option == TranslationEngine.SMART_AI && !hasGeminiKeys)
                            },
                            onSelect = onEngineSelected,
                        )
                        val engineHint = when {
                            engine == TranslationEngine.SMART_AI && !hasGeminiKeys -> "Add a Gemini API key in Settings to use Smart AI"
                            engine == TranslationEngine.SMART_AI -> "Natural context-aware translation"
                            else -> "Works offline without internet"
                        }
                        Text(
                            text = engineHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }

                    // M3 1.5.0 Connected Hindi Smart AI register selector (Natural Mixed | Pure Hindi)
                    if (targetLang.equals("hi", ignoreCase = true) &&
                        engine == TranslationEngine.SMART_AI &&
                        onHindiStyleSelected != null
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ConnectedOptionButtonGroup(
                                options = HindiTranslationStyle.entries,
                                selectedOption = hindiStyle,
                                labelProvider = { it.label },
                                onSelect = onHindiStyleSelected,
                            )
                            val styleHint = if (hindiStyle == HindiTranslationStyle.NATURAL_MIXED) {
                                "Keeps technical terms, names & everyday loanwords"
                            } else {
                                "Traditional literary Hindi vocabulary"
                            }
                            Text(
                                text = styleHint,
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }

                    // Full-row Expressive Skip Footnotes in Audio toggle
                    if (showFootnoteToggle) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = innerBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .toggleable(
                                    value = skipFootnotesInAudio,
                                    role = Role.Switch,
                                    onValueChange = onSkipFootnotesChanged,
                                ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 12.dp),
                                ) {
                                    Text(
                                        text = "Skip Footnotes in Audio",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "Keep visible on page while reading aloud",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Switch(
                                    checked = skipFootnotesInAudio,
                                    onCheckedChange = null,
                                    thumbContent = {
                                        Icon(
                                            imageVector = if (skipFootnotesInAudio) Icons.Rounded.Check else Icons.Rounded.Close,
                                            contentDescription = null,
                                            modifier = Modifier.size(SwitchDefaults.IconSize),
                                        )
                                    },
                                )
                            }
                        }
                    }

                    if (!statusMessage.isNullOrBlank() && isTranslating) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                            )
                            Text(
                                text = statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (engine == TranslationEngine.SMART_AI) {
                                        Surface(
                                            onClick = {
                                                if (onTranslateOfflineClick != null) {
                                                    onTranslateOfflineClick()
                                                } else {
                                                    onEngineSelected(TranslationEngine.OFFLINE)
                                                    onTranslateClick(true)
                                                }
                                            },
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary,
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.OfflineBolt,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Text(
                                                    text = "Translate Offline Instead",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                        }
                                    }
                                    Surface(
                                        onClick = {
                                            ErrorReportManager.copyAndShareWhatsAppReport(
                                                context = context,
                                                contextHint = errorMessage,
                                                activeBookFormat = bookFormat,
                                                activeModel = if (engine == TranslationEngine.SMART_AI) {
                                                    BookTranslationManager.GEMINI_TEXT_MODEL
                                                } else {
                                                    "mlkit-offline"
                                                },
                                            )
                                        },
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.14f),
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.BugReport,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = "Copy / WhatsApp Report",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Single crisp non-wrapping primary action button (Translate / Show Original)
                    val showingTranslation = displayMode != TranslationDisplayMode.ORIGINAL && isCached
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = {
                                if (showingTranslation && !isTranslating) {
                                    onDisplayModeSelected(TranslationDisplayMode.ORIGINAL)
                                    animateAndDismiss()
                                } else {
                                    onTranslateClick(false)
                                }
                            },
                            enabled = !isTranslating,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                        ) {
                            if (isTranslating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Translating...",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Translate,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (showingTranslation) "Show Original" else "Translate",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        if (isCached && !isTranslating) {
                            FilledTonalIconButton(
                                onClick = { onTranslateClick(true) },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Re-translate",
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        if (onListenClick != null && isCached && !isTranslating) {
                            FilledTonalIconButton(
                                onClick = onListenClick,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Headphones,
                                    contentDescription = "Listen",
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguageTonalPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val corner by animateDpAsState(
        targetValue = if (selected) 12.dp else 50.dp,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "langPillCorner",
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(corner),
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
