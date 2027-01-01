package com.wxn.reader.ui.theme

import android.app.Activity
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wxn.reader.BookApplication
import com.wxn.reader.data.model.AppTheme

val LocalIsDarkTheme = staticCompositionLocalOf { false }
val LocalAmoledBlack = staticCompositionLocalOf { false }

fun stringResource(@StringRes res: Int, vararg args: Any): String {
    val str = BookApplication.app.applicationContext.getString(res, *args)
    return str
}

/**
 * Enforces crisp status bar and navigation bar icon contrast (`!isDarkTheme`)
 * across both the host Activity window and any Dialog / ModalBottomSheet window.
 */
@Composable
fun SystemBarContrastEffect(isDarkTheme: Boolean = LocalIsDarkTheme.current) {
    val view = LocalView.current
    val context = LocalContext.current
    val activity = LocalActivity.current ?: (context as? Activity)
    if (!view.isInEditMode) {
        SideEffect {
            val isLight = !isDarkTheme
            activity?.window?.let { window ->
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = isLight
                    isAppearanceLightNavigationBars = isLight
                }
            }
            (view.parent as? DialogWindowProvider)?.window?.let { dialogWindow ->
                WindowCompat.getInsetsController(dialogWindow, dialogWindow.decorView).apply {
                    isAppearanceLightStatusBars = isLight
                    isAppearanceLightNavigationBars = isLight
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ReadTheme(
    viewModel: AppThemeViewModel = hiltViewModel(),
    content: @Composable () -> Unit,
) {
    val themePreferences by viewModel.themePreferences.collectAsStateWithLifecycle()
    val expressiveExtras by viewModel.expressiveExtras.collectAsStateWithLifecycle()
    val view = LocalView.current
    val activity = LocalActivity.current

    val context = LocalContext.current
    SideEffect {
        com.wxn.reader.data.source.local.UiLabPreferences.init(context)
    }
    val uiLabState by com.wxn.reader.data.source.local.UiLabPreferences.state.collectAsStateWithLifecycle()
    val coldStartMs by com.wxn.reader.data.source.local.UiLabPreferences.coldStartMs.collectAsStateWithLifecycle()
    val bookOpenMs by com.wxn.reader.data.source.local.UiLabPreferences.bookOpenMs.collectAsStateWithLifecycle()

    if (themePreferences != null) {
        val prefs = themePreferences!!
        val option = prefs.colorScheme

        val darkTheme = when (prefs.appTheme) {
            AppTheme.SYSTEM -> isSystemInDarkTheme()
            AppTheme.LIGHT -> false
            AppTheme.DARK -> true
        }
        val isAmoledActive = darkTheme && prefs.amoledBlack
        val coverSeedEnabledEffective = if (com.wxn.reader.BuildConfig.ENABLE_UI_LAB && uiLabState.unlocked) {
            uiLabState.coverSeedMode == com.wxn.reader.data.source.local.CoverSeedModePref.WHOLE_APP
        } else {
            prefs.coverArtSeedEnabled
        }
        val coverSeedColor = if (coverSeedEnabledEffective) {
            expressiveExtras.coverArtSeedArgb?.let { Color(it) }
        } else {
            null
        }

        val targetScheme = remember(
            option,
            darkTheme,
            isAmoledActive,
            prefs.paletteStyle,
            coverSeedColor,
            context,
        ) {
            val resolved = option.resolve(
                isDark = darkTheme,
                context = context,
                paletteStyle = prefs.paletteStyle,
                isAmoled = isAmoledActive,
                customSeedColor = coverSeedColor,
            )
            // On Android 16+ (API 36+) in Auto mode, respect the native OS expressive dynamic palette
            // without forcing a +100deg HSV hue shift. Only apply dual-accent boost on Android 12–15.
            if (option == ColorSchemeOption.DYNAMIC &&
                Build.VERSION.SDK_INT < 36 &&
                prefs.paletteStyle == com.wxn.reader.data.model.DynamicPaletteStyle.AUTO &&
                coverSeedColor == null
            ) {
                val dual = applyExpressiveDualAccent(resolved, isDark = darkTheme)
                if (isAmoledActive) applyAmoledBlack(dual) else dual
            } else {
                resolved
            }
        }

        val progress = remember { Animatable(1f) }
        var animFrom by remember { mutableStateOf(targetScheme) }
        LaunchedEffect(targetScheme) {
            if (animFrom != targetScheme) {
                if (progress.value < 1f) {
                    animFrom = lerpColorScheme(animFrom, targetScheme, progress.value)
                }
                progress.snapTo(0f)
                progress.animateTo(
                    1f,
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                )
                animFrom = targetScheme
            }
        }
        val animatedScheme = lerpColorScheme(animFrom, targetScheme, progress.value)
        LaunchedEffect(targetScheme, darkTheme, isAmoledActive, option, prefs.paletteStyle, coverSeedColor, uiLabState.coverSeedMode) {
            com.wxn.reader.data.source.local.PerfColorTelemetry.updatePaletteSnapshot(
                appThemeMode = prefs.appTheme.name,
                isDark = darkTheme,
                isAmoled = isAmoledActive,
                schemeOption = option.name,
                paletteStyle = prefs.paletteStyle.name,
                coverSeedLabMode = uiLabState.coverSeedMode.name,
                coverSeedEffective = coverSeedEnabledEffective,
                coverSeedColor = coverSeedColor,
                scheme = targetScheme,
            )
        }
        androidx.compose.runtime.DisposableEffect(activity) {
            val detach = com.wxn.reader.data.source.local.PerfColorTelemetry.attachFrameMetrics(activity)
            onDispose { detach() }
        }

        val isLightBars = !darkTheme
        if (!view.isInEditMode) {
            LaunchedEffect(darkTheme, isAmoledActive, targetScheme.background, activity) {
                activity?.window?.let { window ->
                    window.setBackgroundDrawable(ColorDrawable(targetScheme.background.toArgb()))
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        window.isStatusBarContrastEnforced = false
                        window.isNavigationBarContrastEnforced = false
                    }
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = isLightBars
                        isAppearanceLightNavigationBars = isLightBars
                    }
                }
            }
        }

        val uiTypography = rememberUiTypography(useGoogleSansFlex = prefs.useGoogleSansFlex)

        CompositionLocalProvider(
            LocalIsDarkTheme provides darkTheme,
            LocalAmoledBlack provides isAmoledActive,
        ) {
            MaterialExpressiveTheme(
                colorScheme = animatedScheme,
                motionScheme = MotionScheme.expressive(),
                typography = uiTypography,
            ) {
                val appRippleConfig = remember {
                    RippleConfiguration(
                        rippleAlpha = RippleAlpha(
                            draggedAlpha = 0.18f,
                            focusedAlpha = 0.18f,
                            hoveredAlpha = 0.14f,
                            pressedAlpha = 0.24f,
                        ),
                    )
                }
                val appIndication = remember { ripple() }
                CompositionLocalProvider(
                    LocalRippleConfiguration provides appRippleConfig,
                    LocalIndication provides appIndication,
                ) {
                    androidx.compose.foundation.layout.Box(
                        modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                    ) {
                        content()
                        if (com.wxn.reader.BuildConfig.ENABLE_UI_LAB && uiLabState.debugTimingHud) {
                            androidx.compose.material3.Surface(
                                shape = androidx.compose.foundation.shape.CircleShape,
                                color = androidx.compose.material3.MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.78f),
                                contentColor = androidx.compose.material3.MaterialTheme.colorScheme.inverseOnSurface,
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                                modifier = androidx.compose.ui.Modifier
                                    .align(androidx.compose.ui.Alignment.TopEnd)
                                    .statusBarsPadding()
                                    .padding(top = 2.dp, end = 10.dp),
                            ) {
                                androidx.compose.material3.Text(
                                    text = "Start ${coldStartMs}ms · Open ${bookOpenMs}ms",
                                    style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        lineHeight = 12.sp,
                                    ),
                                    modifier = androidx.compose.ui.Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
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
 * Computes a lightweight 2-accent Expressive [ColorScheme] from the system dynamic `primary` seed
 * on Android 12–15 while preserving clean neutral surfaces and WCAG AA contrast.
 *
 * `tertiary` and `tertiaryContainer` are rotated +100 degrees away from `primary` in HSV hue space
 * so primary controls (nav pill, wavy scrubber) and contrasting accents (Library `+` FAB,
 * Listen Play/Pause pill) remain visually distinct.
 */
private fun applyExpressiveDualAccent(scheme: ColorScheme, isDark: Boolean): ColorScheme {
    val primaryHsv = FloatArray(3)
    AndroidColor.colorToHSV(scheme.primary.toArgb(), primaryHsv)
    // Preserve monochrome / grayscale wallpapers.
    if (primaryHsv[1] < 0.08f) return scheme

    val tertiaryHue = (primaryHsv[0] + 100f) % 360f

    val boostedPrimary = if (!isDark) {
        val candidate = hsvColor(
            hue = primaryHsv[0],
            sat = (primaryHsv[1] * 1.08f).coerceIn(0.45f, 0.90f),
            value = primaryHsv[2].coerceIn(0.35f, 0.72f),
        )
        ensureMinContrast(candidate, scheme.onPrimary, minRatio = 4.5f)
    } else {
        hsvColor(
            hue = primaryHsv[0],
            sat = (primaryHsv[1] * 1.08f).coerceIn(0.42f, 0.85f),
            value = primaryHsv[2].coerceIn(0.75f, 0.95f),
        )
    }
    val onPrimary = ensureMinContrast(scheme.onPrimary, boostedPrimary, minRatio = 4.5f)

    val tertiary: Color
    val onTertiary: Color
    val tertiaryContainer: Color
    val onTertiaryContainer: Color

    if (!isDark) {
        val rawTertiary = hsvColor(
            hue = tertiaryHue,
            sat = (primaryHsv[1] * 1.12f).coerceIn(0.55f, 0.88f),
            value = 0.56f,
        )
        tertiary = ensureMinContrast(rawTertiary, Color.White, minRatio = 4.5f)
        onTertiary = ensureMinContrast(Color.White, tertiary, minRatio = 4.5f)

        tertiaryContainer = hsvColor(
            hue = tertiaryHue,
            sat = (primaryHsv[1] * 0.42f).coerceIn(0.24f, 0.45f),
            value = 0.94f,
        )
        val rawOnTertiaryContainer = hsvColor(
            hue = tertiaryHue,
            sat = 0.68f,
            value = 0.22f,
        )
        onTertiaryContainer = ensureMinContrast(rawOnTertiaryContainer, tertiaryContainer, minRatio = 4.5f)
    } else {
        tertiary = hsvColor(
            hue = tertiaryHue,
            sat = (primaryHsv[1] * 0.95f).coerceIn(0.45f, 0.78f),
            value = 0.88f,
        )
        val rawOnTertiary = hsvColor(
            hue = tertiaryHue,
            sat = 0.65f,
            value = 0.16f,
        )
        onTertiary = ensureMinContrast(rawOnTertiary, tertiary, minRatio = 4.5f)

        tertiaryContainer = hsvColor(
            hue = tertiaryHue,
            sat = (primaryHsv[1] * 0.75f).coerceIn(0.42f, 0.72f),
            value = 0.34f,
        )
        val rawOnTertiaryContainer = hsvColor(
            hue = tertiaryHue,
            sat = 0.18f,
            value = 0.95f,
        )
        onTertiaryContainer = ensureMinContrast(rawOnTertiaryContainer, tertiaryContainer, minRatio = 4.5f)
    }

    return scheme.copy(
        primary = boostedPrimary,
        onPrimary = onPrimary,
        surfaceTint = boostedPrimary,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
    )
}

private fun hsvColor(hue: Float, sat: Float, value: Float): Color =
    Color(AndroidColor.HSVToColor(floatArrayOf(hue, sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f))))

private fun ensureMinContrast(fg: Color, bg: Color, minRatio: Float): Color {
    if (contrastRatio(fg, bg) >= minRatio) return fg
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(fg.toArgb(), hsv)
    val goLighter = contrastRatio(Color.White, bg) >= contrastRatio(Color.Black, bg)

    var low = if (goLighter) hsv[2] else 0f
    var high = if (goLighter) 1f else hsv[2]
    var best: Color? = null

    repeat(16) {
        val mid = (low + high) / 2f
        val candidate = hsvColor(hsv[0], hsv[1], mid)
        if (contrastRatio(candidate, bg) >= minRatio) {
            best = candidate
            if (goLighter) high = mid else low = mid
        } else {
            if (goLighter) low = mid else high = mid
        }
    }
    if (best != null) return best!!

    val fallback = if (goLighter) Color.White else Color.Black
    return if (contrastRatio(fallback, bg) >= contrastRatio(fg, bg)) fallback else fg
}

private fun contrastRatio(fg: Color, bg: Color): Float {
    val l1 = luminance(fg)
    val l2 = luminance(bg)
    val lighter = maxOf(l1, l2)
    val darker = minOf(l1, l2)
    return (lighter + 0.05f) / (darker + 0.05f)
}
