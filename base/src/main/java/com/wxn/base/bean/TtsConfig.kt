package com.wxn.base.bean

import android.os.Parcelable
import androidx.compose.runtime.Immutable
import kotlinx.parcelize.Parcelize

const val MODEL_TYPE_VITS_PIPER = "vits-piper"
const val MODEL_TYPE_MATCHA_ICEFALL = "matcha-icefall"
const val MODEL_TYPE_KOKORO = "kokoro"
const val MODEL_TYPE_KITTEN = "kitten"
data class EngineModelConfig(
    val engineModel: String,  //AI引擎使用到的模型名称
    val modelType: String,   //AI引擎使用的模型类型
//    val modelLocale: String,  //AI引擎使用的模型Locale

    val baseDatas: List<Triple<String, String, String>>,
    val speakerNum: Int,     //AI引擎使用的 speaker的数量

    val speaker: Int,    //AI引擎使用的 speaker 的名称
    val language: String,   //通用参数, 设置 语言/地区

    val modelDir: String = ""
)

/***
 * tts配置
 */
@Parcelize
@Immutable
data class TtsConfig(
    val engineType: Int,  // 0=System, 1=SherpaOnnx, 2=Gemini, 3=EdgeTTS

    val engineModel: String,  //AI引擎使用到的模型名称
    val modelType: String,   //AI引擎使用的模型类型
    val modelDir: String,
    val baseDatas: List<Triple<String, String, String>>, //fileId, url, localPath
    val speakerNum: Int,     //AI引擎使用的 speaker的数量

    val speaker: Int,    //AI引擎使用的 speaker 的名称

    val speed: Float,      //通用参数, 设置语速
    val pitch: Float,      //通用参数, 设置 语调
    val language: String,   //通用参数, 设置 语言/地区

    val geminiApiKey: String = "",
    val geminiModel: String = "gemini-3.8-flash-lite-tts",
    val geminiVoice: String = "Kore",
    val geminiStylePrompt: String = DEFAULT_GEMINI_STYLE_PROMPT,
    val edgeVoice: String = "en-US-AvaMultilingualNeural",
    val bookId: Long = 0L,
    val fallbackPolicy: TtsFallbackPolicy = TtsFallbackPolicy.AUTO_SWITCH_EDGE,
    val dualVoiceHindiDialogue: Boolean = false,
    val hindiDialogueVoice: String = "hi-IN-SwaraNeural",
    val geminiApiKeys: List<String> = emptyList(),
    val devanagariHinglishAudio: Boolean = true,
    val customPronunciationsJson: String = "",
    val audioPoolMaxMb: Int = 500,
    val highlightSyncOffsetMs: Long = 0L,
    val overrideVoiceKey: String = "",
    val studioVoicePolish: Boolean = true,
) : Parcelable {
    companion object {
        const val DEFAULT_GEMINI_STYLE_PROMPT =
            "Warm, natural urban Indian narrator; smooth Hindi, steady register."
    }
}

