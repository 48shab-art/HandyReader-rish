package com.wxn.reader.data.model

import android.content.Context
import com.wxn.reader.ui.theme.ColorSchemeOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class DynamicPaletteStyle(val persistedKey: String, val label: String) {
    AUTO("auto", "Auto"),
    TONAL_SPOT("tonal_spot", "Tonal Spot"),
    EXPRESSIVE("expressive", "Expressive"),
    VIBRANT("vibrant", "Vibrant");

    companion object {
        fun fromKey(raw: String?): DynamicPaletteStyle =
            entries.firstOrNull { it.persistedKey == raw } ?: AUTO
    }
}

data class ThemePreferences(
    val appTheme: AppTheme,
    val colorScheme: ColorSchemeOption,
    val homeBackgroundImage: String,
    val useGoogleSansFlex: Boolean = true,
    val amoledBlack: Boolean = false,
    val paletteStyle: DynamicPaletteStyle = DynamicPaletteStyle.AUTO,
    val coverArtSeedEnabled: Boolean = false,
)

data class ExpressiveThemeExtras(
    val amoledBlack: Boolean = false,
    val paletteStyle: DynamicPaletteStyle = DynamicPaletteStyle.AUTO,
    val coverArtSeedEnabled: Boolean = false,
    val coverArtSeedArgb: Int? = null,
)

/**
 * Lightweight shared preference store for Pass 5.3 expressive color options
 * (AMOLED Black, Palette Style, and Cover Art seed) so ThemeViewModel and
 * AppThemeViewModel stay synchronized in real time without modifying ThemePreferencesUtil.
 */
object ExpressiveThemePrefsStore {
    private const val PREFS_NAME = "expressive_theme_prefs"
    private const val KEY_AMOLED_BLACK = "amoled_black"
    private const val KEY_PALETTE_STYLE = "palette_style"
    private const val KEY_COVER_ART_SEED = "cover_art_seed_enabled"

    private val _state = MutableStateFlow(ExpressiveThemeExtras())

    @Volatile
    private var initialized = false

    fun observe(context: Context): StateFlow<ExpressiveThemeExtras> {
        ensureLoaded(context)
        return _state.asStateFlow()
    }

    fun ensureLoaded(context: Context): ExpressiveThemeExtras {
        if (!initialized) {
            synchronized(this) {
                if (!initialized) {
                    val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    _state.value = ExpressiveThemeExtras(
                        amoledBlack = sp.getBoolean(KEY_AMOLED_BLACK, false),
                        paletteStyle = DynamicPaletteStyle.fromKey(sp.getString(KEY_PALETTE_STYLE, null)),
                        coverArtSeedEnabled = sp.getBoolean(KEY_COVER_ART_SEED, false),
                        coverArtSeedArgb = _state.value.coverArtSeedArgb,
                    )
                    initialized = true
                }
            }
        }
        return _state.value
    }

    fun setAmoledBlack(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AMOLED_BLACK, enabled).apply()
        _state.value = _state.value.copy(amoledBlack = enabled)
    }

    fun setPaletteStyle(context: Context, style: DynamicPaletteStyle) {
        ensureLoaded(context)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_PALETTE_STYLE, style.persistedKey).apply()
        _state.value = _state.value.copy(paletteStyle = style)
    }

    fun setCoverArtSeedEnabled(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_COVER_ART_SEED, enabled).apply()
        _state.value = _state.value.copy(coverArtSeedEnabled = enabled)
    }

    fun updateCoverArtSeedArgb(argb: Int?) {
        _state.value = _state.value.copy(coverArtSeedArgb = argb)
    }
}
