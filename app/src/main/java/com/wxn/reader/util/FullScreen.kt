package com.wxn.reader.util

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.wxn.reader.MainActivity

object FullScreenManager {
    private var activeCount = 0
    private var activeReadPageCount = 0
    // 最近一次 SetFullScreen 请求的 showSystemBars 值。
    // cleanup 时仅在最后一次是 show 时恢复系统栏，避免 config change（旋转）等场景无条件 show 导致闪烁。
    private var lastShowSystemBars = false

    @Synchronized
    fun registerFullScreen() {
        activeCount++
    }

    @Synchronized
    fun updateShowSystemBars(show: Boolean) {
        lastShowSystemBars = show
    }

    @Synchronized
    fun unregisterFullScreen(windowInsetsController: WindowInsetsControllerCompat) {
        activeCount--
        if (activeCount <= 0) {
            activeCount = 0
            if (activeReadPageCount <= 0) {
                windowInsetsController.show(WindowInsetsCompat.Type.statusBars())
                windowInsetsController.show(WindowInsetsCompat.Type.navigationBars())
            } else if (lastShowSystemBars) {
                windowInsetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    @Synchronized
    fun registerReadPage() {
        activeReadPageCount++
        MainActivity.inReadPage = true
    }

    @Synchronized
    fun unregisterReadPage() {
        activeReadPageCount--
        if (activeReadPageCount <= 0) {
            activeReadPageCount = 0
            MainActivity.inReadPage = false
        }
    }
}

@Composable
fun SetFullScreen(
    context: Context,
    showSystemBars: Boolean,
    isLightBars: Boolean = !com.wxn.reader.ui.theme.LocalIsDarkTheme.current,
) {
    val window = (context as? Activity)?.window ?: return
    val windowInsetsController = remember(window) {
        WindowCompat.getInsetsController(window, window.decorView)
    }

    DisposableEffect(Unit) {
        FullScreenManager.registerFullScreen()
        onDispose {
            FullScreenManager.unregisterFullScreen(windowInsetsController)
        }
    }

    LaunchedEffect(showSystemBars, windowInsetsController, isLightBars) {
        // 记录最新请求值，供 unregisterFullScreen 判断是否需要恢复系统栏。
        FullScreenManager.updateShowSystemBars(showSystemBars)
        @Suppress("DEPRECATION")
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        windowInsetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        windowInsetsController.isAppearanceLightStatusBars = isLightBars
        windowInsetsController.isAppearanceLightNavigationBars = isLightBars

        if (showSystemBars) {
            windowInsetsController.show(WindowInsetsCompat.Type.statusBars())
            windowInsetsController.show(WindowInsetsCompat.Type.navigationBars())
        } else {
            windowInsetsController.hide(WindowInsetsCompat.Type.statusBars())
            windowInsetsController.hide(WindowInsetsCompat.Type.navigationBars())
        }
    }
}
