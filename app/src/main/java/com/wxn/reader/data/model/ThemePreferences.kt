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

enum class NavBarStylePref(val persistedKey: String, val label: String) {
    EXPRESSIVE_PILL("expressive_pill", "Expressive Pill"),
    COMPACT("compact", "Compact");

    companion object {
        fun fromKey(raw: String?): NavBarStylePref =
            entries.firstOrNull { it.persistedKey == raw } ?: EXPRESSIVE_PILL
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
    val navBarStyle: NavBarStylePref = NavBarStylePref.EXPRESSIVE_PILL,
    val showHomeRecentlyRead: Boolean = true,
    val showHomeReadingHabits: Boolean = true,
    val showHomeGreeting: Boolean = false,
)

/**
 * Lightweight shared preference store for Pass 5.3 expressive color options
 * (AMOLED Black, Palette Style, Cover Art seed, NavBar Style, and Customize Home)
 * so ThemeViewModel, AppThemeViewModel, and HomeScreen stay synchronized in real time
 * without modifying ThemePreferencesUtil.
 */
object ExpressiveThemePrefsStore {
    private const val PREFS_NAME = "expressive_theme_prefs"
    private const val KEY_AMOLED_BLACK = "amoled_black"
    private const val KEY_PALETTE_STYLE = "palette_style"
    private const val KEY_COVER_ART_SEED = "cover_art_seed_enabled"
    private const val KEY_NAV_BAR_STYLE = "nav_bar_style"
    private const val KEY_SHOW_HOME_RECENTLY_READ = "show_home_recently_read"
    private const val KEY_SHOW_HOME_READING_HABITS = "show_home_reading_habits"
    private const val KEY_SHOW_HOME_GREETING = "show_home_greeting"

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
                        navBarStyle = NavBarStylePref.fromKey(sp.getString(KEY_NAV_BAR_STYLE, null)),
                        showHomeRecentlyRead = sp.getBoolean(KEY_SHOW_HOME_RECENTLY_READ, true),
                        showHomeReadingHabits = sp.getBoolean(KEY_SHOW_HOME_READING_HABITS, true),
                        showHomeGreeting = sp.getBoolean(KEY_SHOW_HOME_GREETING, false),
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

    fun setNavBarStyle(context: Context, style: NavBarStylePref) {
        ensureLoaded(context)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_NAV_BAR_STYLE, style.persistedKey).apply()
        _state.value = _state.value.copy(navBarStyle = style)
    }

    fun setShowHomeRecentlyRead(context: Context, show: Boolean) {
        ensureLoaded(context)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SHOW_HOME_RECENTLY_READ, show).apply()
        _state.value = _state.value.copy(showHomeRecentlyRead = show)
    }

    fun setShowHomeReadingHabits(context: Context, show: Boolean) {
        ensureLoaded(context)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SHOW_HOME_READING_HABITS, show).apply()
        _state.value = _state.value.copy(showHomeReadingHabits = show)
    }

    fun setShowHomeGreeting(context: Context, show: Boolean) {
        ensureLoaded(context)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SHOW_HOME_GREETING, show).apply()
        _state.value = _state.value.copy(showHomeGreeting = show)
    }

    fun updateCoverArtSeedArgb(argb: Int?) {
        _state.value = _state.value.copy(coverArtSeedArgb = argb)
    }
}
