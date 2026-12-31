package com.wxn.reader.data.source.local

import android.content.Context
import android.content.SharedPreferences
import com.wxn.reader.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class PlayerStylePref(val label: String) {
    CLASSIC("Classic"),
    ASYMMETRIC("Asymmetric"),
}

enum class EnginePlacementPref(val label: String) {
    BETWEEN_TIMESTAMPS("Between Timestamps"),
    BOTTOM_DOCK("Inside Bottom Dock"),
}

enum class PlayerHeightPref(val label: String, val dpValue: Int) {
    SLEEK_52DP("Sleek 52dp", 52),
    STANDARD_60DP("Standard 60dp", 60),
}

enum class ScrollPhysicsPref(val label: String) {
    ANDROID_DEFAULT("Android Default"),
    WEIGHTED_GLIDE("Weighted Glide"),
}

enum class CoverSeedModePref(val label: String) {
    OFF("Off"),
    NOW_PLAYING_ONLY("Now Playing Only"),
    WHOLE_APP("Whole App"),
}

data class UiLabState(
    val unlocked: Boolean = false,
    val playerStyle: PlayerStylePref = PlayerStylePref.ASYMMETRIC,
    val enginePlacement: EnginePlacementPref = EnginePlacementPref.BOTTOM_DOCK,
    val playerHeight: PlayerHeightPref = PlayerHeightPref.SLEEK_52DP,
    val scrollPhysics: ScrollPhysicsPref = ScrollPhysicsPref.ANDROID_DEFAULT,
    val coverSeedMode: CoverSeedModePref = CoverSeedModePref.OFF,
    val debugTimingHud: Boolean = false,
    val forceIndianEnglishAccent: Boolean = false,
)

object UiLabPreferences {
    private const val PREFS_NAME = "ui_lab_prefs"
    private const val KEY_UNLOCKED = "unlocked"
    private const val KEY_PLAYER_STYLE = "player_style"
    private const val KEY_ENGINE_PLACEMENT = "engine_placement"
    private const val KEY_PLAYER_HEIGHT = "player_height"
    private const val KEY_SCROLL_PHYSICS = "scroll_physics"
    private const val KEY_COVER_SEED_MODE = "cover_seed_mode"
    private const val KEY_DEBUG_TIMING_HUD = "debug_timing_hud"
    private const val KEY_FORCE_INDIAN_ENGLISH_ACCENT = "force_indian_english_accent"

    private val _state = MutableStateFlow(UiLabState())
    val state: StateFlow<UiLabState> = _state.asStateFlow()

    private val _coldStartMs = MutableStateFlow(0L)
    val coldStartMs: StateFlow<Long> = _coldStartMs.asStateFlow()

    private val _bookOpenMs = MutableStateFlow(0L)
    val bookOpenMs: StateFlow<Long> = _bookOpenMs.asStateFlow()

    @Volatile
    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs != null) return
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = sp
        if (!BuildConfig.ENABLE_UI_LAB) {
            _state.value = UiLabState()
            return
        }
        _state.value = UiLabState(
            unlocked = sp.getBoolean(KEY_UNLOCKED, false),
            playerStyle = runCatching {
                PlayerStylePref.valueOf(sp.getString(KEY_PLAYER_STYLE, PlayerStylePref.ASYMMETRIC.name)!!)
            }.getOrDefault(PlayerStylePref.ASYMMETRIC),
            enginePlacement = runCatching {
                EnginePlacementPref.valueOf(sp.getString(KEY_ENGINE_PLACEMENT, EnginePlacementPref.BOTTOM_DOCK.name)!!)
            }.getOrDefault(EnginePlacementPref.BOTTOM_DOCK),
            playerHeight = runCatching {
                PlayerHeightPref.valueOf(sp.getString(KEY_PLAYER_HEIGHT, PlayerHeightPref.SLEEK_52DP.name)!!)
            }.getOrDefault(PlayerHeightPref.SLEEK_52DP),
            scrollPhysics = runCatching {
                ScrollPhysicsPref.valueOf(sp.getString(KEY_SCROLL_PHYSICS, ScrollPhysicsPref.ANDROID_DEFAULT.name)!!)
            }.getOrDefault(ScrollPhysicsPref.ANDROID_DEFAULT),
            coverSeedMode = runCatching {
                CoverSeedModePref.valueOf(sp.getString(KEY_COVER_SEED_MODE, CoverSeedModePref.OFF.name)!!)
            }.getOrDefault(CoverSeedModePref.OFF),
            debugTimingHud = sp.getBoolean(KEY_DEBUG_TIMING_HUD, false),
            forceIndianEnglishAccent = sp.getBoolean(KEY_FORCE_INDIAN_ENGLISH_ACCENT, false),
        )
    }

    fun recordColdStartMs(ms: Long) {
        if (BuildConfig.ENABLE_UI_LAB && ms in 1L..30_000L && _coldStartMs.value == 0L) {
            _coldStartMs.value = ms
            PerfColorTelemetry.recordColdStart(ms)
        }
    }

    fun resetBookOpenMs() {
        if (BuildConfig.ENABLE_UI_LAB) {
            _bookOpenMs.value = 0L
        }
    }

    fun recordBookOpenMs(ms: Long) {
        if (BuildConfig.ENABLE_UI_LAB && ms >= 0L) {
            _bookOpenMs.value = ms
        }
    }

    fun unlock() {
        if (!BuildConfig.ENABLE_UI_LAB) return
        update { it.copy(unlocked = true) }
        prefs?.edit()?.putBoolean(KEY_UNLOCKED, true)?.apply()
    }

    fun setPlayerStyle(value: PlayerStylePref) {
        if (!BuildConfig.ENABLE_UI_LAB) return
        update { it.copy(playerStyle = value) }
        prefs?.edit()?.putString(KEY_PLAYER_STYLE, value.name)?.apply()
    }

    fun setEnginePlacement(value: EnginePlacementPref) {
        if (!BuildConfig.ENABLE_UI_LAB) return
        update { it.copy(enginePlacement = value) }
        prefs?.edit()?.putString(KEY_ENGINE_PLACEMENT, value.name)?.apply()
    }

    fun setPlayerHeight(value: PlayerHeightPref) {
        if (!BuildConfig.ENABLE_UI_LAB) return
        update { it.copy(playerHeight = value) }
        prefs?.edit()?.putString(KEY_PLAYER_HEIGHT, value.name)?.apply()
    }

    fun setScrollPhysics(value: ScrollPhysicsPref) {
        if (!BuildConfig.ENABLE_UI_LAB) return
        update { it.copy(scrollPhysics = value) }
        prefs?.edit()?.putString(KEY_SCROLL_PHYSICS, value.name)?.apply()
    }

    fun setCoverSeedMode(value: CoverSeedModePref) {
        if (!BuildConfig.ENABLE_UI_LAB) return
        update { it.copy(coverSeedMode = value) }
        prefs?.edit()?.putString(KEY_COVER_SEED_MODE, value.name)?.apply()
    }

    fun setDebugTimingHud(enabled: Boolean) {
        if (!BuildConfig.ENABLE_UI_LAB) return
        update { it.copy(debugTimingHud = enabled) }
        prefs?.edit()?.putBoolean(KEY_DEBUG_TIMING_HUD, enabled)?.apply()
    }

    fun setForceIndianEnglishAccent(context: Context, enabled: Boolean) {
        if (!BuildConfig.ENABLE_UI_LAB) return
        val sp = prefs ?: context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .also { prefs = it }
        update { it.copy(forceIndianEnglishAccent = enabled) }
        sp.edit().putBoolean(KEY_FORCE_INDIAN_ENGLISH_ACCENT, enabled).apply()
    }

    private inline fun update(block: (UiLabState) -> UiLabState) {
        _state.value = block(_state.value)
    }
}
