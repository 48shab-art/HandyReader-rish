package com.wxn.reader.ui.theme

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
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
                @Suppress("DEPRECATION")
                window.statusBarColor = Color.Transparent.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = Color.Transparent.toArgb()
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

@Composable
fun ReadTheme(
    viewModel: AppThemeViewModel = hiltViewModel(),
    content: @Composable () -> Unit,
) {
    val themePreferences by viewModel.themePreferences.collectAsStateWithLifecycle()
    val view = LocalView.current
    val activity = LocalActivity.current

    if (themePreferences != null) {
        val prefs = themePreferences!!
        val option = prefs.colorScheme

        val darkTheme = when (prefs.appTheme) {
            AppTheme.SYSTEM -> isSystemInDarkTheme()
            AppTheme.LIGHT -> false
            AppTheme.DARK -> true
        }

        val context = LocalContext.current
        val targetScheme = remember(option, darkTheme, context) {
            option.resolve(isDark = darkTheme, context = context)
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
                    animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                )
                animFrom = targetScheme
            }
        }
        val animatedScheme = lerpColorScheme(animFrom, targetScheme, progress.value)

        val isLightBars = !darkTheme
        if (!view.isInEditMode) {
            SideEffect {
                activity?.window?.let { window ->
                    @Suppress("DEPRECATION")
                    window.statusBarColor = Color.Transparent.toArgb()
                    @Suppress("DEPRECATION")
                    window.navigationBarColor = Color.Transparent.toArgb()
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = isLightBars
                        isAppearanceLightNavigationBars = isLightBars
                    }
                }
            }
            LaunchedEffect(darkTheme, view, activity) {
                activity?.window?.let { window ->
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = isLightBars
                        isAppearanceLightNavigationBars = isLightBars
                    }
                }
            }
        }

        val uiTypography = rememberUiTypography(useGoogleSansFlex = prefs.useGoogleSansFlex)

        CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
            MaterialTheme(
                colorScheme = animatedScheme,
                typography = uiTypography,
                content = content,
            )
        }
    }
}
