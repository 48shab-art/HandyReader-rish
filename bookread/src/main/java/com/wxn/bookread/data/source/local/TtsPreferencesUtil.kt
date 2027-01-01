package com.wxn.bookread.data.source.local

import android.content.Context
import androidx.core.app.LocaleManagerCompat
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.wxn.base.bean.MiniBarThumbnailShape
import com.wxn.base.bean.NowPlayingSheetDefaultMode
import com.wxn.base.bean.PlayerButtonStyle
import com.wxn.base.bean.TTSEngineType
import com.wxn.base.bean.TtsFallbackPolicy
import com.wxn.base.bean.TtsHighlightStyle
import com.wxn.bookread.data.model.preference.TtsPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

private val Context.ttsPreferencesDataStore by preferencesDataStore(name = "tts_preferences")

class TtsPreferencesUtil @Inject constructor(
    val context: Context
) {
    private val dataStore = context.ttsPreferencesDataStore

    companion object {
        val SPEED = floatPreferencesKey("speed")
        val PITCH = floatPreferencesKey("spitch")
        val LANGUAGE = stringPreferencesKey("language")

        val ENGINE_TYPE = stringPreferencesKey("engine_type")

        val AI_ENGINE_MODEL = stringPreferencesKey("engine_model")

        val AI_ENGINE_SPEAKER = intPreferencesKey("engine_speaker")

        val FIRST_AI_TTS = booleanPreferencesKey("is_first_ai_tts")

        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val GEMINI_VOICE = stringPreferencesKey("gemini_voice")
        val GEMINI_STYLE_PROMPT = stringPreferencesKey("gemini_style_prompt")
        val EDGE_VOICE = stringPreferencesKey("edge_voice")
        val FALLBACK_POLICY = stringPreferencesKey("tts_fallback_policy")
        val DUAL_VOICE_HINDI_DIALOGUE = booleanPreferencesKey("dual_voice_hindi_dialogue")
        val HINDI_DIALOGUE_VOICE = stringPreferencesKey("hindi_dialogue_voice")
        val PLAYER_BUTTON_STYLE = stringPreferencesKey("player_button_style")
        val HIGHLIGHT_STYLE = stringPreferencesKey("tts_highlight_style")
        val MINI_BAR_THUMBNAIL_SHAPE = stringPreferencesKey("mini_bar_thumbnail_shape")
        val MINI_BAR_SPIN_ENABLED = booleanPreferencesKey("mini_bar_spin_enabled")
        val MINI_BAR_CONTROL_STYLE = stringPreferencesKey("mini_bar_control_style")
        val NOW_PLAYING_SHEET_DEFAULT = stringPreferencesKey("now_playing_sheet_default")
        val NOW_PLAYING_LAST_MODE = stringPreferencesKey("now_playing_last_mode")
        val AUTO_GENERATE_EDITORIAL_COVERS = booleanPreferencesKey("auto_generate_editorial_covers")
        val AUDIO_POOL_MAX_MB = intPreferencesKey("audio_pool_max_mb")
        val DEVANAGARI_HINGLISH_AUDIO = booleanPreferencesKey("devanagari_hinglish_audio")
        val CUSTOM_PRONUNCIATIONS_JSON = stringPreferencesKey("custom_pronunciations_json")
        val AUTO_SCROLL_WITH_NARRATION = booleanPreferencesKey("auto_scroll_with_narration")
        val HIGHLIGHT_SYNC_OFFSET_SEC = floatPreferencesKey("highlight_sync_offset_sec")
        val STUDIO_VOICE_POLISH = booleanPreferencesKey("studio_voice_polish")
        val LIVE_WORD_HIGHLIGHT_ENABLED = booleanPreferencesKey("live_word_highlight_enabled")

        val defaultPreferences = TtsPreferences(
            localeCode = "" , //"en",
            speed = 1.0f,
            pitch = 1.0f,

            ttsEngineType = TTSEngineType.EDGE_TTS,
            selectedTTSModel = null,
            selectedSpeaker = 0,
            isFirstAiTtsSelection = true,
            geminiModel = TtsPreferences.DEFAULT_GEMINI_MODEL,
            geminiVoice = TtsPreferences.DEFAULT_GEMINI_VOICE,
            geminiStylePrompt = TtsPreferences.DEFAULT_GEMINI_STYLE_PROMPT,
            edgeVoice = TtsPreferences.DEFAULT_EDGE_VOICE,
            fallbackPolicy = TtsFallbackPolicy.AUTO_SWITCH_EDGE,
            dualVoiceHindiDialogue = false,
            hindiDialogueVoice = TtsPreferences.DEFAULT_HINDI_VOICE,
            playerButtonStyle = PlayerButtonStyle.CLASSIC_CENTERED,
            highlightStyle = TtsHighlightStyle.EXPRESSIVE_TYPE,
            miniBarThumbnailShape = MiniBarThumbnailShape.CLOVER_4_LEAF,
            miniBarSpinEnabled = true,
            miniBarControlStyle = TtsPreferences.DEFAULT_MINI_BAR_CONTROL_STYLE,
            nowPlayingSheetDefaultMode = NowPlayingSheetDefaultMode.COVER,
            nowPlayingLastSheetMode = "COVER",
            autoGenerateEditorialCovers = true,
            audioPoolMaxMb = TtsPreferences.DEFAULT_AUDIO_POOL_MAX_MB,
            devanagariHinglishAudio = true,
            customPronunciationsJson = "",
            autoScrollWithNarration = true,
            highlightSyncOffsetSec = 0.0f,
            studioVoicePolish = true,
            liveWordHighlightEnabled = true,
        )
    }

    val ttsPreferencesFlow: Flow<TtsPreferences> = dataStore.data.map { preferences ->

        var locale = preferences[LANGUAGE] ?:  defaultPreferences.localeCode

        if (locale.isEmpty()) {
            val systemLocales = LocaleManagerCompat.getSystemLocales(context)
            val systemLocale = if (!systemLocales.isEmpty) {
                systemLocales.get(0)
            }else {
                null
            }
            if (systemLocale != null) {
                locale = systemLocale.toLanguageTag()
            }
        }

        val strType: String? = preferences[ENGINE_TYPE]
        val engineType = if (strType.isNullOrBlank()) {
            defaultPreferences.ttsEngineType
        } else {
            TTSEngineType.fromString(strType)
        }

        TtsPreferences(
            localeCode = locale,
            speed = preferences[SPEED] ?: defaultPreferences.speed,
            pitch = preferences[PITCH] ?: defaultPreferences.pitch,
            ttsEngineType = engineType,
            selectedTTSModel = preferences[AI_ENGINE_MODEL] ?: defaultPreferences.selectedTTSModel,
            selectedSpeaker = preferences[AI_ENGINE_SPEAKER] ?: defaultPreferences.selectedSpeaker,
            isFirstAiTtsSelection = preferences[FIRST_AI_TTS] ?: defaultPreferences.isFirstAiTtsSelection,
            geminiModel = preferences[GEMINI_MODEL]?.takeIf { it.isNotBlank() } ?: defaultPreferences.geminiModel,
            geminiVoice = preferences[GEMINI_VOICE]?.takeIf { it.isNotBlank() } ?: defaultPreferences.geminiVoice,
            geminiStylePrompt = preferences[GEMINI_STYLE_PROMPT] ?: defaultPreferences.geminiStylePrompt,
            edgeVoice = preferences[EDGE_VOICE]?.takeIf { it.isNotBlank() } ?: defaultPreferences.edgeVoice,
            fallbackPolicy = TtsFallbackPolicy.fromString(preferences[FALLBACK_POLICY]),
            dualVoiceHindiDialogue = preferences[DUAL_VOICE_HINDI_DIALOGUE]
                ?: defaultPreferences.dualVoiceHindiDialogue,
            hindiDialogueVoice = preferences[HINDI_DIALOGUE_VOICE]?.takeIf { it.isNotBlank() }
                ?: defaultPreferences.hindiDialogueVoice,
            playerButtonStyle = PlayerButtonStyle.fromString(preferences[PLAYER_BUTTON_STYLE]),
            highlightStyle = TtsHighlightStyle.fromString(preferences[HIGHLIGHT_STYLE]),
            miniBarThumbnailShape = MiniBarThumbnailShape.fromString(preferences[MINI_BAR_THUMBNAIL_SHAPE]),
            miniBarSpinEnabled = preferences[MINI_BAR_SPIN_ENABLED] ?: defaultPreferences.miniBarSpinEnabled,
            miniBarControlStyle = preferences[MINI_BAR_CONTROL_STYLE]?.takeIf { it.isNotBlank() }
                ?: defaultPreferences.miniBarControlStyle,
            nowPlayingSheetDefaultMode = NowPlayingSheetDefaultMode.fromString(preferences[NOW_PLAYING_SHEET_DEFAULT]),
            nowPlayingLastSheetMode = preferences[NOW_PLAYING_LAST_MODE]?.takeIf { it.isNotBlank() }
                ?: defaultPreferences.nowPlayingLastSheetMode,
            autoGenerateEditorialCovers = preferences[AUTO_GENERATE_EDITORIAL_COVERS]
                ?: defaultPreferences.autoGenerateEditorialCovers,
            audioPoolMaxMb = (preferences[AUDIO_POOL_MAX_MB] ?: defaultPreferences.audioPoolMaxMb).coerceAtLeast(0),
            devanagariHinglishAudio = preferences[DEVANAGARI_HINGLISH_AUDIO]
                ?: defaultPreferences.devanagariHinglishAudio,
            customPronunciationsJson = preferences[CUSTOM_PRONUNCIATIONS_JSON]
                ?: defaultPreferences.customPronunciationsJson,
            autoScrollWithNarration = preferences[AUTO_SCROLL_WITH_NARRATION]
                ?: defaultPreferences.autoScrollWithNarration,
            highlightSyncOffsetSec = (preferences[HIGHLIGHT_SYNC_OFFSET_SEC]
                ?: defaultPreferences.highlightSyncOffsetSec).coerceIn(-2.0f, 2.0f),
            studioVoicePolish = preferences[STUDIO_VOICE_POLISH]
                ?: defaultPreferences.studioVoicePolish,
            liveWordHighlightEnabled = preferences[LIVE_WORD_HIGHLIGHT_ENABLED]
                ?: defaultPreferences.liveWordHighlightEnabled,
        )
    }

    suspend fun updatePreferences(newPreferences: TtsPreferences) {
        dataStore.edit { preferences ->
            preferences[LANGUAGE] = newPreferences.localeCode
            preferences[SPEED] = newPreferences.speed
            preferences[PITCH] = newPreferences.pitch

            preferences[ENGINE_TYPE] = newPreferences.ttsEngineType.name
            preferences[AI_ENGINE_MODEL] = newPreferences.selectedTTSModel.orEmpty()
            preferences[AI_ENGINE_SPEAKER] = newPreferences.selectedSpeaker
            preferences[FIRST_AI_TTS] = newPreferences.isFirstAiTtsSelection
            preferences[GEMINI_MODEL] = newPreferences.geminiModel
            preferences[GEMINI_VOICE] = newPreferences.geminiVoice
            preferences[GEMINI_STYLE_PROMPT] = newPreferences.geminiStylePrompt
            preferences[EDGE_VOICE] = newPreferences.edgeVoice
            preferences[FALLBACK_POLICY] = newPreferences.fallbackPolicy.name
            preferences[DUAL_VOICE_HINDI_DIALOGUE] = newPreferences.dualVoiceHindiDialogue
            preferences[HINDI_DIALOGUE_VOICE] = newPreferences.hindiDialogueVoice
            preferences[PLAYER_BUTTON_STYLE] = newPreferences.playerButtonStyle.name
            preferences[HIGHLIGHT_STYLE] = newPreferences.highlightStyle.name
            preferences[MINI_BAR_THUMBNAIL_SHAPE] = newPreferences.miniBarThumbnailShape.name
            preferences[MINI_BAR_SPIN_ENABLED] = newPreferences.miniBarSpinEnabled
            preferences[MINI_BAR_CONTROL_STYLE] = newPreferences.miniBarControlStyle
            preferences[NOW_PLAYING_SHEET_DEFAULT] = newPreferences.nowPlayingSheetDefaultMode.name
            preferences[NOW_PLAYING_LAST_MODE] = newPreferences.nowPlayingLastSheetMode
            preferences[AUTO_GENERATE_EDITORIAL_COVERS] = newPreferences.autoGenerateEditorialCovers
            preferences[AUDIO_POOL_MAX_MB] = newPreferences.audioPoolMaxMb
            preferences[DEVANAGARI_HINGLISH_AUDIO] = newPreferences.devanagariHinglishAudio
            preferences[CUSTOM_PRONUNCIATIONS_JSON] = newPreferences.customPronunciationsJson
            preferences[AUTO_SCROLL_WITH_NARRATION] = newPreferences.autoScrollWithNarration
            preferences[HIGHLIGHT_SYNC_OFFSET_SEC] = newPreferences.highlightSyncOffsetSec.coerceIn(-2.0f, 2.0f)
            preferences[STUDIO_VOICE_POLISH] = newPreferences.studioVoicePolish
            preferences[LIVE_WORD_HIGHLIGHT_ENABLED] = newPreferences.liveWordHighlightEnabled
        }
    }

    suspend fun updateLiveWordHighlightEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[LIVE_WORD_HIGHLIGHT_ENABLED] = enabled
        }
    }

    suspend fun resetSelectedModel() {
        dataStore.edit { prefs ->
            prefs[AI_ENGINE_MODEL] = ""
            prefs[AI_ENGINE_SPEAKER] = 0
        }
    }
}