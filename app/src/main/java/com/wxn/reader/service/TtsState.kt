package com.wxn.reader.service

import com.wxn.base.bean.Locator
import com.wxn.base.bean.MiniBarThumbnailShape
import com.wxn.base.bean.NowPlayingSheetDefaultMode
import com.wxn.base.bean.SpeakSentence
import com.wxn.base.bean.TtsFallbackPolicy
import com.wxn.base.bean.TtsHighlightStyle
import com.wxn.base.bean.TtsPlaybackStatus
import java.util.Locale

/**
 * TTS全局状态，使用不可变数据类
 * 所有属性都有默认值，避免null检查
 */
data class TtsState(
    // 播放控制状态
    val ttsEngineStatus: TtsEngineStatus = TtsEngineStatus.IDLE,

    val ttsPlayerStatus: TtsPlaybackStatus = TtsPlaybackStatus.IDLE,

    // 播放配置
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val language: Locale = Locale.getDefault(),

    val engineType: Int = 0,
    val activeEngineType: Int = 0,
    val engineModel: String = "",
    val modelType: String = "",
    val baseModelDatas: List<Triple<String, String, String>> = emptyList(),

    val speakerNum: Int = 0,
    val modelSpeaker: Int = 0,

    // Cloud TTS config (Gemini 3.8 & Edge TTS)
    val geminiModel: String = "gemini-3.8-flash-lite-tts",
    val activeGeminiModel: String = "gemini-3.8-flash-lite-tts",
    val geminiVoice: String = "Kore",
    val geminiStylePrompt: String = "Warm, natural neutral urban Indian English narrator; smooth Hindi, steady register.",
    val edgeVoice: String = "en-US-AvaMultilingualNeural",
    val fallbackPolicy: TtsFallbackPolicy = TtsFallbackPolicy.AUTO_SWITCH_EDGE,
    val dualVoiceHindiDialogue: Boolean = false,
    val hindiDialogueVoice: String = "hi-IN-SwaraNeural",
    val highlightStyle: TtsHighlightStyle = TtsHighlightStyle.EXPRESSIVE_TYPE,
    val liveWordHighlightEnabled: Boolean = true,
    val miniBarThumbnailShape: MiniBarThumbnailShape = MiniBarThumbnailShape.CLOVER_4_LEAF,
    val miniBarSpinEnabled: Boolean = true,
    val nowPlayingSheetDefaultMode: NowPlayingSheetDefaultMode = NowPlayingSheetDefaultMode.COVER,
    val nowPlayingLastSheetMode: String = "COVER",
    val autoGenerateEditorialCovers: Boolean = true,

    // 播放进度
    val currentLocator: Locator? = null,
    val currentSentenceIndex: Int = 0,
    val currentChapterIndex: Int = 0,
    val currentChunkIndex: Int = 0,
    val currentParagraphIndex: Int = 0,
    val currentPositionMs: Long = 0L,
    val currentChunkDurationMs: Long = 0L,
    val chapterPositionMs: Long = 0L,
    val chapterDurationMs: Long = 0L,
    val activeSentenceIndex: Int = -1,
    val activeSentencePositionMs: Long = 0L,
    val activeSentenceDurationMs: Long = 0L,
    val activeSentencePlaybackRate: Float = 1.0f,
    val activeSentenceSyncedAtElapsedMs: Long = 0L,

    val speakingSentences: List<SpeakSentence> = emptyList(),

    // 通知显示信息
    val bookId: Long = 0L,
    val bookTitle: String = "",
    val chapterTitle: String = "",
    val bookCover: String? = null,
    val bookFileType: String = "",
    val bookLocale: Locale? = null,
    val bookUri: String? = null,

    val chapterSize: Int = 0,

    // 错误信息与非阻塞提示
    val error: TtsError? = null,
    val nonBlockingNotice: String? = null,
    val isDailyGeminiLimitReached: Boolean = false,
    val playingSavedVoiceLabel: String? = null,
    val activeTargetVoiceLabel: String? = null,

    // 服务状态
    val serviceStatus: TtsServiceStatus = TtsServiceStatus.IDLE,
    val hasReaderAttached: Boolean = false,
    val isBuffering: Boolean = false,

    //TTS 播放时长限制
    val playSessionStartMs: Long = 0, //当前播放会话的起始时间戳(epoch ms), 0 标识未开始
    val timeDuration : Long = 0, //用户设置的播放时长上限,
    val timePlayedMs: Long = 0, //累计已经播放时间(ms),暂停时累计,恢复时继续
    val timerExpired: Boolean = false, //计时器倒计时结束时,设置未true,通知界面显示通知

    //系统默认支持的语言
    val supportedLanguages: Set<Locale> = emptySet()
) {
    // 计算属性：综合播放状态
    val canSkipNext: Boolean get() = speakingSentences.isNotEmpty() && currentSentenceIndex < speakingSentences.size - 1
    val canSkipPrev: Boolean get() = speakingSentences.isNotEmpty() && currentSentenceIndex > 0
    val isServiceAvailable: Boolean
        get() = serviceStatus.isAvailable

    val isEngineAvailable: Boolean
        get() = ttsEngineStatus.isReady

    val isPlaying: Boolean
        get() = ttsPlayerStatus.isPlaying
}
