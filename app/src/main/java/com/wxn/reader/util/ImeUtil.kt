package com.wxn.reader.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

object ImeUtil {
    fun isImeCurrentlyVisible(view: View): Boolean {
        return runCatching {
            ViewCompat.getRootWindowInsets(view)
                ?.isVisible(WindowInsetsCompat.Type.ime()) == true
        }.getOrDefault(false)
    }

    fun hideKeyboard(view: View) {
        runCatching {
            view.findFocus()?.clearFocus()
            findActivity(view.context)?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).hide(WindowInsetsCompat.Type.ime())
            }
            val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(view.windowToken, 0)
        }
    }

    private fun findActivity(context: Context): Activity? {
        var ctx: Context? = context
        while (ctx is ContextWrapper) {
            if (ctx is Activity) return ctx
            ctx = ctx.baseContext
        }
        return null
    }
}
