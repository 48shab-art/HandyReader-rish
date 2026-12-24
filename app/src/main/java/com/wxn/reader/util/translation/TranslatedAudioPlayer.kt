package com.wxn.reader.util.translation

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Base64
import com.wxn.base.util.Logger
import com.wxn.bookparser.parser.pdf.PdfTextCleaner
import com.wxn.reader.util.tts.GeminiPcmPolish
import com.wxn.reader.util.tts.GeminiTtsClient
import com.wxn.reader.util.tts.PcmAudioDecoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Self-contained audio player for reading translated paragraphs directly via:
 * 1. Gemini TTS (when Gemini engine is selected and API keys exist)
 * 2. Edge Neural TTS (Swara/Madhur for Hindi, Dhwani/Niranjan for Gujarati, etc.)
 * 3. Android system TextToSpeech fallback with target locale.
 */
object TranslatedAudioPlayer {

    private const val TRANSLATED_AUDIO_CACHE_DIR = "translated_tts_cache"
    private const val MAX_AUDIO_CACHE_BYTES = 32L * 1024L * 1024L
    private const val SPEECH_CHUNK_MAX_CHARS = 380
    private const val EDGE_TRUSTED_TOKEN = "6A5AA1D4EAFF4E9FB37E23D68491D6F4"
    private const val EDGE_WSS_URL =
        "wss://speech.platform.bing.com/consumer/speech/synthesize/readaloud/edge/v1?TrustedClientToken=$EDGE_TRUSTED_TOKEN"

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    @Volatile
    private var mediaPlayer: MediaPlayer? = null

    @Volatile
    private var systemTts: TextToSpeech? = null

    @Volatile
    private var isPlayingFlag: Boolean = false

    @Volatile
    private var audioManagerRef: AudioManager? = null

    @Volatile
    private var audioFocusRequest: AudioFocusRequest? = null

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                if (isPlayingFlag) {
                    stop()
                }
            }
        }
    }

    private fun requestAudioFocus(context: Context) {
        val am = (context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager) ?: return
        audioManagerRef = am
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = audioFocusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setWillPauseWhenDucked(true)
                .setOnAudioFocusChangeListener(audioFocusListener)
                .build()
                .also { audioFocusRequest = it }
            am.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(
                audioFocusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
            )
        }
    }

    private fun abandonAudioFocus() {
        val am = audioManagerRef ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { runCatching { am.abandonAudioFocusRequest(it) } }
        } else {
            @Suppress("DEPRECATION")
            runCatching { am.abandonAudioFocus(audioFocusListener) }
        }
    }

    private fun fadeOutAndReleaseMediaPlayer(mp: MediaPlayer) {
        try {
            if (mp.isPlaying) {
                val steps = 5
                for (i in (steps - 1) downTo 0) {
                    val v = i.toFloat() / steps.toFloat()
                    runCatching { mp.setVolume(v, v) }
                    runCatching { Thread.sleep(5L) }
                }
                mp.stop()
            }
            mp.reset()
            mp.release()
        } catch (_: Exception) {
        }
    }

    fun isPlaying(): Boolean = isPlayingFlag

    fun stop() {
        isPlayingFlag = false
        val mp = mediaPlayer
        mediaPlayer = null
        if (mp != null) {
            fadeOutAndReleaseMediaPlayer(mp)
        }
        try {
            systemTts?.stop()
        } catch (_: Exception) {
        }
        abandonAudioFocus()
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
        requestAudioFocus(context)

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
            for ((index, chunk) in chunks.withIndex()) {
                if (!isPlayingFlag) break
                var audioFile: File? = null

                // 1. Try Gemini TTS when requested and API keys are available
                if (useGemini && geminiApiKeys.isNotEmpty()) {
                    audioFile = synthesizeWithGemini(
                        context = context,
                        text = chunk,
                        apiKeys = geminiApiKeys,
                        model = geminiModel,
                        voiceName = geminiVoice,
                    )
                }

                // 2. Try Edge Neural TTS (Swara/Madhur, Dhwani/Niranjan, etc.)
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
                    playAudioFileBlocking(audioFile, speed)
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
            withContext(Dispatchers.Main) {
                onStateChanged(false, "Playback failed: ${e.message ?: "unknown error"}")
            }
        } finally {
            isPlayingFlag = false
            abandonAudioFocus()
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
        requestAudioFocus(context)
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
                for (chunk in chunkForSpeech(text, maxChars = SPEECH_CHUNK_MAX_CHARS)) {
                    if (!isPlayingFlag) break
                    var audioFile: File? = null
                    if (useGemini && geminiApiKeys.isNotEmpty()) {
                        audioFile = synthesizeWithGemini(
                            context = context,
                            text = chunk,
                            apiKeys = geminiApiKeys,
                            model = geminiModel,
                            voiceName = geminiVoice,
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
                        playAudioFileBlocking(audioFile, speed)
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
            withContext(Dispatchers.Main) {
                onStateChanged(false, "Playback failed: ${e.message ?: "unknown error"}")
            }
        } finally {
            isPlayingFlag = false
            abandonAudioFocus()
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
    ): File? {
        val safeModel = model.trim().ifEmpty { GeminiTtsClient.MODEL_FLASH_LITE }
        val safeVoice = GeminiTtsClient.sanitizeCoreVoiceName(voiceName)
        val cached = cachedClipFile(context, "gemini|$safeModel|$safeVoice|$text", "wav")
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
            val polished = GeminiPcmPolish.polish(result.audio)
            val tmpFile = File(cached.parentFile, "${cached.name}.tmp")
            writePcmAsWav(
                tmpFile,
                polished.pcmBytes,
                sampleRate = polished.sampleRate,
                channels = polished.channelCount,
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

    private fun synthesizeWithEdgeTts(
        context: Context,
        text: String,
        voiceName: String,
        localeTag: String,
        ratePercent: Int,
    ): File? {
        val safeLocale = localeTag.ifBlank { "en-US" }
        val cached = cachedClipFile(context, "edge|$voiceName|$safeLocale|$ratePercent|$text", "mp3")
        if (cached.exists() && cached.length() > 0L) {
            runCatching { cached.setLastModified(System.currentTimeMillis()) }
            return cached
        }
        val audioBytes = ByteArrayOutputStream()
        val latch = CountDownLatch(1)
        val requestId = UUID.randomUUID().toString().replace("-", "")
        val rateStr = if (ratePercent >= 0) "+${ratePercent}%" else "${ratePercent}%"
        val escaped = text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")

        val ssml = """<speak version='1.0' xmlns='http://www.w3.org/2001/10/synthesis' xml:lang='$safeLocale'><voice name='$voiceName'><prosody rate='$rateStr'>$escaped</prosody></voice></speak>"""

        val configMessage = "Content-Type:application/json; charset=utf-8\r\nPath:speech.config\r\n\r\n" +
            """{"context":{"synthesis":{"audio":{"metadataoptions":{"sentenceBoundaryEnabled":"false","wordBoundaryEnabled":"false"},"outputFormat":"audio-24khz-48kbitrate-mono-mp3"}}}}"""
        val ssmlMessage = "X-RequestId:$requestId\r\nContent-Type:application/ssml+xml\r\nPath:ssml\r\n\r\n$ssml"

        val request = Request.Builder()
            .url(EDGE_WSS_URL)
            .addHeader("Pragma", "no-cache")
            .addHeader("Cache-Control", "no-cache")
            .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/124.0.0.0 Safari/537.36 Edg/124.0.0.0")
            .build()

        var failed = false
        val ws = httpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                webSocket.send(configMessage)
                webSocket.send(ssmlMessage)
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                val raw = bytes.toByteArray()
                if (raw.size > 2) {
                    val headerLen = ((raw[0].toInt() and 0xFF) shl 8) or (raw[1].toInt() and 0xFF)
                    val audioOffset = 2 + headerLen
                    if (audioOffset < raw.size) {
                        val headerStr = String(raw, 2, headerLen, Charsets.UTF_8)
                        if (headerStr.contains("Path:audio")) {
                            synchronized(audioBytes) {
                                audioBytes.write(raw, audioOffset, raw.size - audioOffset)
                            }
                        }
                    }
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (text.contains("Path:turn.end")) {
                    webSocket.close(1000, "done")
                    latch.countDown()
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                failed = true
                Logger.w("TranslatedAudioPlayer: Edge TTS failed: ${t.message}")
                latch.countDown()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                latch.countDown()
            }
        })

        latch.await(25, TimeUnit.SECONDS)
        runCatching { ws.cancel() }

        val data = synchronized(audioBytes) { audioBytes.toByteArray() }
        if (failed || data.isEmpty()) return null

        val tmpFile = File(cached.parentFile, "${cached.name}.tmp")
        FileOutputStream(tmpFile).use { it.write(data) }
        if (!tmpFile.renameTo(cached)) {
            tmpFile.copyTo(cached, overwrite = true)
            runCatching { tmpFile.delete() }
        }
        pruneAudioCacheIfNeeded(cacheDir(context))
        return cached
    }

    private fun playAudioFileBlocking(file: File, speed: Float) {
        val latch = CountDownLatch(1)
        val mp = MediaPlayer()
        mediaPlayer = mp
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            mp.setDataSource(file.absolutePath)
            mp.setOnCompletionListener { latch.countDown() }
            mp.setOnErrorListener { _, _, _ ->
                latch.countDown()
                true
            }
            mp.prepare()
            if (kotlin.math.abs(speed.coerceIn(0.6f, 2.0f) - 1.0f) >= 0.01f) {
                try {
                    mp.playbackParams = mp.playbackParams.setSpeed(speed.coerceIn(0.6f, 2.0f))
                } catch (_: Exception) {
                }
            }
            if (isPlayingFlag) {
                mp.start()
                while (isPlayingFlag && latch.count > 0) {
                    latch.await(200, TimeUnit.MILLISECONDS)
                }
            }
        } finally {
            if (mediaPlayer === mp) mediaPlayer = null
            fadeOutAndReleaseMediaPlayer(mp)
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
