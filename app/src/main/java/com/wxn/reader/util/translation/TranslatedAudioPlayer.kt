package com.wxn.reader.util.translation

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.media3.common.AudioAttributes as Media3AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.wxn.base.util.Logger
import com.wxn.bookparser.parser.pdf.PdfTextCleaner
import com.wxn.reader.data.source.local.PerfColorTelemetry
import com.wxn.reader.util.ErrorReportManager
import com.wxn.reader.util.tts.EdgeTtsClient
import com.wxn.reader.util.tts.GeminiPcmPolish
import com.wxn.reader.util.tts.GeminiTtsClient
import com.wxn.reader.util.tts.TtsTextPreprocessor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Self-contained audio player for reading translated paragraphs directly via:
 * 1. Gemini TTS (when Gemini engine is selected and API keys exist)
 * 2. Edge Neural TTS via EdgeTtsClient (with proper SSML escaping & <lang> tags)
 * 3. Android system TextToSpeech fallback with target locale.
 *
 * Uses Media3 ExoPlayer strictly on the Android Main Looper with native AudioFocus
 * (handleAudioFocus = true) and setHandleAudioBecomingNoisy(true).
 */
object TranslatedAudioPlayer {

    private const val TRANSLATED_AUDIO_CACHE_DIR = "translated_tts_cache"
    private const val MAX_AUDIO_CACHE_BYTES = 32L * 1024L * 1024L
    private const val SPEECH_CHUNK_MAX_CHARS = 380

    @Volatile
    private var exoPlayer: ExoPlayer? = null

    @Volatile
    private var activeChunkDone: CompletableDeferred<Boolean>? = null

    @Volatile
    private var activeChunkError: PlaybackException? = null

    @Volatile
    private var systemTts: TextToSpeech? = null

    @Volatile
    private var isPlayingFlag: Boolean = false

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    /**
     * Must only be called on the Android Main Looper.
     * Standalone ExoPlayer owns AudioFocus (handleAudioFocus = true) and noisy-disconnect handling.
     */
    private fun ensureExoPlayerOnMain(context: Context): ExoPlayer {
        exoPlayer?.let { return it }
        val appCtx = context.applicationContext
        val attrs = Media3AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
            .build()
        val player = ExoPlayer.Builder(appCtx)
            .setAudioAttributes(attrs, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    activeChunkDone?.complete(true)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val detail = "TranslatedExo error ${error.errorCodeName}: ${error.message ?: "unknown"}"
                Logger.e("TranslatedAudioPlayer: $detail", error)
                PerfColorTelemetry.recordAudioEvent(detail, isError = true)
                ErrorReportManager.recordRaw(
                    context = appCtx,
                    bookFormat = "TRANSLATED_TTS",
                    modelCalled = "EXOPLAYER",
                    httpCode = null,
                    rawError = detail,
                )
                activeChunkError = error
                activeChunkDone?.complete(false)
            }
        })
        exoPlayer = player
        return player
    }

    private fun releaseExoPlayer() {
        runOnMain {
            val player = exoPlayer
            exoPlayer = null
            activeChunkDone?.complete(false)
            activeChunkDone = null
            activeChunkError = null
            if (player != null) {
                runCatching {
                    player.playWhenReady = false
                    player.stop()
                    player.clearMediaItems()
                }
                runCatching { player.release() }
            }
        }
    }

    fun isPlaying(): Boolean = isPlayingFlag

    fun stop() {
        isPlayingFlag = false
        releaseExoPlayer()
        try {
            systemTts?.stop()
        } catch (_: Exception) {
        }
    }

    /**
     * Picks the best Edge Neural voice for a target language code.
     * Supports Swara (Hindi), Dhwani (Gujarati), Aarohi (Marathi), etc.
     */
    fun preferredEdgeVoiceFor(targetLang: String, currentEdgeVoice: String? = null): String {
        val base = targetLang.lowercase().substringBefore('-').substringBefore('_')
        if (!currentEdgeVoice.isNullOrBlank()) {
            val voiceLang = currentEdgeVoice.substringBefore('-').lowercase()
            if (voiceLang == base) return currentEdgeVoice
        }
        return when (base) {
            "hi" -> "hi-IN-SwaraNeural"
            "gu" -> "gu-IN-DhwaniNeural"
            "mr" -> "mr-IN-AarohiNeural"
            "bn" -> "bn-IN-TanishaaNeural"
            "ta" -> "ta-IN-PallaviNeural"
            "te" -> "te-IN-ShrutiNeural"
            "es" -> "es-ES-ElviraNeural"
            "fr" -> "fr-FR-DeniseNeural"
            "de" -> "de-DE-KatjaNeural"
            else -> "en-IN-NeerjaNeural"
        }
    }

    /**
     * Speaks translated paragraphs aloud, automatically stripping skipped placeholders
     * and optionally skipping bottom footnote/citation blocks.
     */
    suspend fun speakParagraphs(
        context: Context,
        paragraphs: List<String>,
        targetLang: String,
        useGemini: Boolean,
        geminiApiKeys: List<String>,
        geminiModel: String = GeminiTtsClient.MODEL_FLASH_LITE,
        geminiVoice: String = "Kore",
        edgeVoice: String? = null,
        skipFootnotes: Boolean = true,
        speed: Float = 1.0f,
        studioVoicePolish: Boolean = true,
        customPronunciationsJson: String = "",
        onStateChanged: (playing: Boolean, status: String?) -> Unit = { _, _ -> },
    ) = withContext(Dispatchers.IO) {
        stop()
        val prepared = PdfTextCleaner.prepareForAudio(paragraphs, skipFootnotes)
        val combinedText = prepared.joinToString("\n\n").trim()
        if (combinedText.isEmpty()) {
            withContext(Dispatchers.Main) {
                onStateChanged(false, "Nothing to read aloud on this page.")
            }
            return@withContext
        }

        val langOption = BookTranslationManager.findLanguage(targetLang)
        val resolvedEdgeVoice = preferredEdgeVoiceFor(targetLang, edgeVoice)
        val chunks = chunkForSpeech(combinedText, maxChars = SPEECH_CHUNK_MAX_CHARS)
        isPlayingFlag = true

        try {
            withContext(Dispatchers.Main) {
                val engineLabel = if (useGemini && geminiApiKeys.isNotEmpty()) {
                    GeminiTtsClient.shortModelLabel(geminiModel)
                } else {
                    resolvedEdgeVoice
                }
                onStateChanged(true, "Playing ${langOption.displayName} ($engineLabel)...")
            }

            var playedAny = false
            for ((index, rawChunk) in chunks.withIndex()) {
                if (!isPlayingFlag) break
                val chunk = TtsTextPreprocessor.applyCustomPronunciations(rawChunk, customPronunciationsJson)
                var audioFile: File? = null

                // 1. Try Gemini TTS when requested and API keys are available
                if (useGemini && geminiApiKeys.isNotEmpty()) {
                    audioFile = synthesizeWithGemini(
                        context = context,
                        text = chunk,
                        apiKeys = geminiApiKeys,
                        model = geminiModel,
                        voiceName = geminiVoice,
                        studioVoicePolish = studioVoicePolish,
                    )
                }

                // 2. Try Edge Neural TTS via EdgeTtsClient (Swara/Madhur, Dhwani/Niranjan, etc.)
                if (audioFile == null && isPlayingFlag) {
                    audioFile = synthesizeWithEdgeTts(
                        context = context,
                        text = chunk,
                        voiceName = resolvedEdgeVoice,
                        localeTag = langOption.ttsLocaleTag,
                        ratePercent = ((speed - 1.0f) * 100f).toInt().coerceIn(-40, 60),
                    )
                }

                if (audioFile != null && audioFile.exists() && audioFile.length() > 0L && isPlayingFlag) {
                    playedAny = true
                    val ok = playAudioFileBlocking(context, audioFile, speed)
                    if (!ok && activeChunkError != null) {
                        val errMsg = "ExoPlayer ${activeChunkError?.errorCodeName}: ${activeChunkError?.message ?: "playback failed"}"
                        activeChunkError = null
                        isPlayingFlag = false
                        withContext(Dispatchers.Main) {
                            onStateChanged(false, "Playback failed: $errMsg")
                        }
                        return@withContext
                    }
                } else if (isPlayingFlag) {
                    // 3. Fallback to Android system TTS for this chunk
                    playedAny = true
                    speakWithSystemTtsBlocking(
                        context = context,
                        text = chunk,
                        localeTag = langOption.ttsLocaleTag,
                        speed = speed,
                    )
                }
                if (index < chunks.lastIndex && !isPlayingFlag) break
            }

            withContext(Dispatchers.Main) {
                onStateChanged(false, if (playedAny) null else "Audio unavailable.")
            }
        } catch (ce: CancellationException) {
            stop()
            throw ce
        } catch (e: Exception) {
            Logger.e("TranslatedAudioPlayer error: ${e.message}")
            PerfColorTelemetry.recordAudioEvent("TranslatedAudioPlayer err: ${e.message}", isError = true)
            withContext(Dispatchers.Main) {
                onStateChanged(false, "Playback failed: ${e.message ?: "unknown error"}")
            }
        } finally {
            isPlayingFlag = false
            releaseExoPlayer()
        }
    }

    /**
     * Speaks interleaved original + translated paragraphs when BilingualAudioMode.BOTH is chosen.
     */
    suspend fun speakBilingualBothParagraphs(
        context: Context,
        originalParagraphs: List<String>,
        translatedParagraphs: List<String>,
        sourceLang: String,
        targetLang: String,
        useGemini: Boolean,
        geminiApiKeys: List<String>,
        geminiModel: String = GeminiTtsClient.MODEL_FLASH_LITE,
        geminiVoice: String = "Kore",
        edgeVoice: String? = null,
        skipFootnotes: Boolean = true,
        speed: Float = 1.0f,
        studioVoicePolish: Boolean = true,
        customPronunciationsJson: String = "",
        onStateChanged: (playing: Boolean, status: String?) -> Unit = { _, _ -> },
    ) = withContext(Dispatchers.IO) {
        stop()
        val maxCount = maxOf(originalParagraphs.size, translatedParagraphs.size)
        val pairs = ArrayList<Pair<String, String>>(maxCount * 2)
        for (i in 0 until maxCount) {
            val orig = originalParagraphs.getOrNull(i)?.trim().orEmpty()
            val trans = translatedParagraphs.getOrNull(i)?.trim().orEmpty()
            if (orig.isNotEmpty() && !(skipFootnotes && PdfTextCleaner.prepareForAudio(listOf(orig), true).isEmpty())) {
                pairs.add(sourceLang to orig)
            }
            if (trans.isNotEmpty() && !(skipFootnotes && PdfTextCleaner.prepareForAudio(listOf(trans), true).isEmpty())) {
                pairs.add(targetLang to trans)
            }
        }
        if (pairs.isEmpty()) {
            withContext(Dispatchers.Main) {
                onStateChanged(false, "Nothing to read aloud on this page.")
            }
            return@withContext
        }

        val targetLangOption = BookTranslationManager.findLanguage(targetLang)
        isPlayingFlag = true
        try {
            withContext(Dispatchers.Main) {
                val engineLabel = if (useGemini && geminiApiKeys.isNotEmpty()) {
                    GeminiTtsClient.shortModelLabel(geminiModel)
                } else {
                    preferredEdgeVoiceFor(targetLang, edgeVoice)
                }
                onStateChanged(true, "Playing Bilingual (${targetLangOption.displayName} + Original · $engineLabel)...")
            }

            var playedAny = false
            for ((langCode, text) in pairs) {
                if (!isPlayingFlag) break
                val itemLangOption = BookTranslationManager.findLanguage(langCode)
                val resolvedEdge = preferredEdgeVoiceFor(langCode, edgeVoice)
                for (rawChunk in chunkForSpeech(text, maxChars = SPEECH_CHUNK_MAX_CHARS)) {
                    if (!isPlayingFlag) break
                    val chunk = TtsTextPreprocessor.applyCustomPronunciations(rawChunk, customPronunciationsJson)
                    var audioFile: File? = null
                    if (useGemini && geminiApiKeys.isNotEmpty()) {
                        audioFile = synthesizeWithGemini(
                            context = context,
                            text = chunk,
                            apiKeys = geminiApiKeys,
                            model = geminiModel,
                            voiceName = geminiVoice,
                            studioVoicePolish = studioVoicePolish,
                        )
                    }
                    if (audioFile == null && isPlayingFlag) {
                        audioFile = synthesizeWithEdgeTts(
                            context = context,
                            text = chunk,
                            voiceName = resolvedEdge,
                            localeTag = itemLangOption.ttsLocaleTag,
                            ratePercent = ((speed - 1.0f) * 100f).toInt().coerceIn(-40, 60),
                        )
                    }
                    if (audioFile != null && audioFile.exists() && audioFile.length() > 0L && isPlayingFlag) {
                        playedAny = true
                        val ok = playAudioFileBlocking(context, audioFile, speed)
                        if (!ok && activeChunkError != null) {
                            val errMsg = "ExoPlayer ${activeChunkError?.errorCodeName}: ${activeChunkError?.message ?: "playback failed"}"
                            activeChunkError = null
                            isPlayingFlag = false
                            withContext(Dispatchers.Main) {
                                onStateChanged(false, "Playback failed: $errMsg")
                            }
                            return@withContext
                        }
                    } else if (isPlayingFlag) {
                        playedAny = true
                        speakWithSystemTtsBlocking(
                            context = context,
                            text = chunk,
                            localeTag = itemLangOption.ttsLocaleTag,
                            speed = speed,
                        )
                    }
                }
            }

            withContext(Dispatchers.Main) {
                onStateChanged(false, if (playedAny) null else "Audio unavailable.")
            }
        } catch (ce: CancellationException) {
            stop()
            throw ce
        } catch (e: Exception) {
            Logger.e("TranslatedAudioPlayer bilingual error: ${e.message}")
            PerfColorTelemetry.recordAudioEvent("TranslatedAudioPlayer bilingual err: ${e.message}", isError = true)
            withContext(Dispatchers.Main) {
                onStateChanged(false, "Playback failed: ${e.message ?: "unknown error"}")
            }
        } finally {
            isPlayingFlag = false
            releaseExoPlayer()
        }
    }

    private fun cacheDir(context: Context): File {
        return File(context.cacheDir, TRANSLATED_AUDIO_CACHE_DIR).apply {
            if (!exists()) mkdirs()
        }
    }

    private fun cachedClipFile(context: Context, cacheKey: String, ext: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(cacheKey.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(32)
        return File(cacheDir(context), "$digest.$ext")
    }

    private fun pruneAudioCacheIfNeeded(dir: File) {
        val files = dir.listFiles()?.filter { it.isFile } ?: return
        var total = files.sumOf { it.length() }
        if (total <= MAX_AUDIO_CACHE_BYTES) return
        val sortedOldest = files.sortedBy { it.lastModified() }
        for (file in sortedOldest) {
            if (total <= MAX_AUDIO_CACHE_BYTES) break
            val len = file.length()
            if (runCatching { file.delete() }.getOrDefault(false)) {
                total -= len
            }
        }
    }

    private suspend fun synthesizeWithGemini(
        context: Context,
        text: String,
        apiKeys: List<String>,
        model: String,
        voiceName: String,
        studioVoicePolish: Boolean,
    ): File? {
        val safeModel = model.trim().ifEmpty { GeminiTtsClient.MODEL_FLASH_LITE }
        val safeVoice = GeminiTtsClient.sanitizeCoreVoiceName(voiceName)
        val polishTag = if (studioVoicePolish) "pv${GeminiPcmPolish.POLISH_VERSION}" else "raw"
        val cached = cachedClipFile(context, "gemini|$polishTag|$safeModel|$safeVoice|$text", "wav")
        if (cached.exists() && cached.length() > 44L) {
            runCatching { cached.setLastModified(System.currentTimeMillis()) }
            return cached
        }
        return try {
            val result = GeminiTtsClient.synthesizeWithRotationDetailed(
                text = text,
                apiKeys = apiKeys,
                model = safeModel,
                voice = safeVoice,
                stylePrompt = "",
                alternateModel = true,
            )
            val finalAudio = if (studioVoicePolish) {
                GeminiPcmPolish.polish(result.audio)
            } else {
                GeminiPcmPolish.applyEdgeFades(result.audio)
            }
            val tmpFile = File(cached.parentFile, "${cached.name}.tmp")
            writePcmAsWav(
                tmpFile,
                finalAudio.pcmBytes,
                sampleRate = finalAudio.sampleRate,
                channels = finalAudio.channelCount,
                bitsPerSample = 16,
            )
            if (!tmpFile.renameTo(cached)) {
                tmpFile.copyTo(cached, overwrite = true)
                runCatching { tmpFile.delete() }
            }
            pruneAudioCacheIfNeeded(cacheDir(context))
            cached
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Logger.w("TranslatedAudioPlayer: Gemini TTS rotation failed: ${e.message}")
            null
        }
    }

    private suspend fun synthesizeWithEdgeTts(
        context: Context,
        text: String,
        voiceName: String,
        localeTag: String,
        ratePercent: Int,
    ): File? {
        val safeLocale = localeTag.ifBlank { "en-US" }
        val cached = cachedClipFile(context, "edge|v2|$voiceName|$safeLocale|$ratePercent|$text", "mp3")
        if (cached.exists() && cached.length() > 0L) {
            runCatching { cached.setLastModified(System.currentTimeMillis()) }
            return cached
        }
        return try {
            val (data, _) = EdgeTtsClient.synthesizeMp3WithBoundaries(
                text = text,
                voiceShortName = voiceName,
                locale = safeLocale,
                ratePercent = ratePercent,
            )
            if (data.isEmpty()) return null
            val tmpFile = File(cached.parentFile, "${cached.name}.tmp")
            FileOutputStream(tmpFile).use { it.write(data) }
            if (!tmpFile.renameTo(cached)) {
                tmpFile.copyTo(cached, overwrite = true)
                runCatching { tmpFile.delete() }
            }
            pruneAudioCacheIfNeeded(cacheDir(context))
            cached
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Logger.w("TranslatedAudioPlayer: Edge TTS failed: ${e.message}")
            null
        }
    }

    private suspend fun playAudioFileBlocking(context: Context, file: File, speed: Float): Boolean {
        val doneDeferred = CompletableDeferred<Boolean>()
        activeChunkError = null
        activeChunkDone = doneDeferred
        val startOk = try {
            withContext(Dispatchers.Main.immediate) {
                if (!isPlayingFlag) return@withContext false
                val player = ensureExoPlayerOnMain(context)
                player.stop()
                player.clearMediaItems()
                player.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
                val clampedSpeed = speed.coerceIn(0.6f, 2.0f)
                val params = if (abs(clampedSpeed - 1.0f) < 0.01f) {
                    PlaybackParameters.DEFAULT
                } else {
                    PlaybackParameters(clampedSpeed)
                }
                if (player.playbackParameters.speed != params.speed || player.playbackParameters.pitch != params.pitch) {
                    player.playbackParameters = params
                }
                player.prepare()
                player.playWhenReady = true
                player.play()
                true
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            PerfColorTelemetry.recordAudioEvent("TranslatedExo start threw: ${t.message}", isError = true)
            Logger.e("TranslatedAudioPlayer: ExoPlayer start failed: ${t.message}", t)
            false
        }
        if (!startOk) {
            if (activeChunkDone === doneDeferred) activeChunkDone = null
            return false
        }
        return try {
            while (isPlayingFlag && !doneDeferred.isCompleted) {
                kotlinx.coroutines.delay(50L)
            }
            if (doneDeferred.isCompleted) doneDeferred.await() else false
        } finally {
            if (activeChunkDone === doneDeferred) activeChunkDone = null
        }
    }

    private fun speakWithSystemTtsBlocking(
        context: Context,
        text: String,
        localeTag: String,
        speed: Float,
    ) {
        val initLatch = CountDownLatch(1)
        var ready = false
        val tts = systemTts ?: TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            initLatch.countDown()
        }.also { systemTts = it }

        if (systemTts != null) {
            ready = true
            initLatch.countDown()
        }
        initLatch.await(5, TimeUnit.SECONDS)
        if (!ready || !isPlayingFlag) return

        val locale = Locale.forLanguageTag(localeTag)
        tts.language = locale
        tts.setSpeechRate(speed.coerceIn(0.6f, 2.0f))

        val doneLatch = CountDownLatch(1)
        val uttId = "tr_${System.nanoTime()}"
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                if (utteranceId == uttId) doneLatch.countDown()
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                if (utteranceId == uttId) doneLatch.countDown()
            }
        })
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, uttId)
        while (isPlayingFlag && doneLatch.count > 0) {
            doneLatch.await(200, TimeUnit.MILLISECONDS)
        }
    }

    private fun writePcmAsWav(
        outFile: File,
        pcmData: ByteArray,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int,
    ) {
        val totalDataLen = pcmData.size + 36
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val header = ByteArray(44)
        header[0] = 'R'.code.toByte(); header[1] = 'I'.code.toByte()
        header[2] = 'F'.code.toByte(); header[3] = 'F'.code.toByte()
        writeIntLE(header, 4, totalDataLen)
        header[8] = 'W'.code.toByte(); header[9] = 'A'.code.toByte()
        header[10] = 'V'.code.toByte(); header[11] = 'E'.code.toByte()
        header[12] = 'f'.code.toByte(); header[13] = 'm'.code.toByte()
        header[14] = 't'.code.toByte(); header[15] = ' '.code.toByte()
        writeIntLE(header, 16, 16)
        writeShortLE(header, 20, 1) // PCM
        writeShortLE(header, 22, channels.toShort())
        writeIntLE(header, 24, sampleRate)
        writeIntLE(header, 28, byteRate)
        writeShortLE(header, 32, (channels * bitsPerSample / 8).toShort())
        writeShortLE(header, 34, bitsPerSample.toShort())
        header[36] = 'd'.code.toByte(); header[37] = 'a'.code.toByte()
        header[38] = 't'.code.toByte(); header[39] = 'a'.code.toByte()
        writeIntLE(header, 40, pcmData.size)
        FileOutputStream(outFile).use {
            it.write(header)
            it.write(pcmData)
        }
    }

    private fun writeIntLE(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value shr 8) and 0xFF).toByte()
        buf[offset + 2] = ((value shr 16) and 0xFF).toByte()
        buf[offset + 3] = ((value shr 24) and 0xFF).toByte()
    }

    private fun writeShortLE(buf: ByteArray, offset: Int, value: Short) {
        buf[offset] = (value.toInt() and 0xFF).toByte()
        buf[offset + 1] = ((value.toInt() shr 8) and 0xFF).toByte()
    }

    private fun chunkForSpeech(text: String, maxChars: Int): List<String> {
        if (text.length <= maxChars) return listOf(text)
        val result = mutableListOf<String>()
        val paragraphs = text.split("\n\n")
        val sb = StringBuilder()
        for (p in paragraphs) {
            if (sb.isNotEmpty() && sb.length + p.length + 2 > maxChars) {
                result.add(sb.toString().trim())
                sb.clear()
            }
            if (p.length > maxChars) {
                val sentences = p.split(Regex("""(?<=[.!?।॥])\s+"""))
                for (s in sentences) {
                    if (sb.isNotEmpty() && sb.length + s.length + 1 > maxChars) {
                        result.add(sb.toString().trim())
                        sb.clear()
                    }
                    if (sb.isNotEmpty()) sb.append(' ')
                    sb.append(s)
                }
            } else {
                if (sb.isNotEmpty()) sb.append("\n\n")
                sb.append(p)
            }
        }
        if (sb.isNotEmpty()) result.add(sb.toString().trim())
        return result
    }
}
