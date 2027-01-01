package com.wxn.bookread.data.model.preference

import com.wxn.base.bean.MiniBarThumbnailShape
import com.wxn.base.bean.NowPlayingSheetDefaultMode
import com.wxn.base.bean.PlayerButtonStyle
import com.wxn.base.bean.TTSEngineType
import com.wxn.base.bean.TtsFallbackPolicy
import com.wxn.base.bean.TtsHighlightStyle

data class TtsPreferences constructor(
    val localeCode: String,
    val speed: Float,
    val pitch: Float,

    val ttsEngineType: TTSEngineType = TTSEngineType.EDGE_TTS,
    val selectedTTSModel: String? = null,      // 模型名称，仅 AI TTS 使用
    val selectedSpeaker: Int = 0,          // 说话人 ID，仅 AI TTS 使用
    val isFirstAiTtsSelection: Boolean = true,

    val geminiModel: String = DEFAULT_GEMINI_MODEL,
    val geminiVoice: String = DEFAULT_GEMINI_VOICE,
    val geminiStylePrompt: String = DEFAULT_GEMINI_STYLE_PROMPT,
    val edgeVoice: String = DEFAULT_EDGE_VOICE,
    val fallbackPolicy: TtsFallbackPolicy = TtsFallbackPolicy.AUTO_SWITCH_EDGE,
    val dualVoiceHindiDialogue: Boolean = false,
    val hindiDialogueVoice: String = DEFAULT_HINDI_VOICE,
    val playerButtonStyle: PlayerButtonStyle = PlayerButtonStyle.CLASSIC_CENTERED,
    val highlightStyle: TtsHighlightStyle = TtsHighlightStyle.EXPRESSIVE_TYPE,
    val miniBarThumbnailShape: MiniBarThumbnailShape = MiniBarThumbnailShape.CLOVER_4_LEAF,
    val miniBarSpinEnabled: Boolean = true,
    val miniBarControlStyle: String = DEFAULT_MINI_BAR_CONTROL_STYLE,
    val nowPlayingSheetDefaultMode: NowPlayingSheetDefaultMode = NowPlayingSheetDefaultMode.COVER,
    val nowPlayingLastSheetMode: String = "COVER",
    val autoGenerateEditorialCovers: Boolean = true,
    val audioPoolMaxMb: Int = DEFAULT_AUDIO_POOL_MAX_MB,
    val devanagariHinglishAudio: Boolean = true,
    val customPronunciationsJson: String = "",
    val autoScrollWithNarration: Boolean = true,
    val highlightSyncOffsetSec: Float = 0.0f,
    val studioVoicePolish: Boolean = true,
    val liveWordHighlightEnabled: Boolean = false,
) {
    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-3.8-flash-lite-tts"
        const val DEFAULT_GEMINI_VOICE = "Kore"
        const val DEFAULT_GEMINI_STYLE_PROMPT =
            "Warm, natural urban Indian narrator; smooth Hindi, steady register."
        const val DEFAULT_EDGE_VOICE = "en-US-AvaMultilingualNeural"
        const val DEFAULT_HINDI_VOICE = "hi-IN-SwaraNeural"
        const val DEFAULT_AUDIO_POOL_MAX_MB = 500
        const val DEFAULT_MINI_BAR_CONTROL_STYLE = "PLAY_NEXT"
    }
}