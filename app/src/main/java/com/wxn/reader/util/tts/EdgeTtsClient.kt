package com.wxn.reader.util.tts

import com.wxn.base.util.Logger
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class EdgeBoundary(
    val offsetMs: Long,
    val durationMs: Long,
    val text: String,
    val isWord: Boolean = false,
)

data class EdgeSynthesisResult(
    val audio: PcmAudio,
    val boundaries: List<EdgeBoundary>,
)

/**
 * Microsoft Edge Neural TTS WebSocket client (free online service, no API key required).
 * Connects to api.msedgeservices.com with the Sec-MS-GEC handshake, extracts sentence
 * boundary timings from audio.metadata frames, strips binary frame headers, and decodes MP3 to PCM.
 */
object EdgeTtsClient {

    private const val ENDPOINT_URL =
        "wss://api.msedgeservices.com/tts/cognitiveservices/websocket/v1"
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Safari/537.36 Edg/143.0.0.0"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .build()
    }

    suspend fun synthesize(
        text: String,
        voiceShortName: String,
        locale: String,
    ): PcmAudio {
        return synthesizeWithBoundaries(text, voiceShortName, locale).audio
    }

    suspend fun synthesizeWithBoundaries(
        text: String,
        voiceShortName: String,
        locale: String,
    ): EdgeSynthesisResult {
        val (mp3Bytes, boundaries) = synthesizeMp3WithBoundaries(
            text = text,
            voiceShortName = voiceShortName,
            locale = locale,
        )
        val pcm = PcmAudioDecoder.decodeCompressedAudio(mp3Bytes)
        return EdgeSynthesisResult(audio = pcm, boundaries = boundaries)
    }

    suspend fun synthesizeDualVoiceWithBoundaries(
        turns: List<HinglishDialogueRouter.DialogueTurn>,
        primaryVoice: EdgeVoiceOption,
        secondaryVoice: EdgeVoiceOption,
    ): EdgeSynthesisResult {
        if (turns.isEmpty()) {
            throw TtsSynthesisException("Nothing to speak in this paragraph.")
        }
        val mp3Segments = ArrayList<ByteArray>(turns.size)
        val mergedBoundaries = ArrayList<EdgeBoundary>()
        var elapsedMs = 0L

        for (turn in turns) {
            val targetVoice = if (turn.isCharacter) secondaryVoice else primaryVoice
            val (segMp3, segBoundaries) = synthesizeMp3WithBoundaries(
                text = turn.text,
                voiceShortName = targetVoice.shortName,
                locale = targetVoice.locale,
            )
            mp3Segments.add(segMp3)
            for (b in segBoundaries) {
                mergedBoundaries.add(b.copy(offsetMs = elapsedMs + b.offsetMs))
            }
            // Edge TTS outputs 48kbps MP3 (6 bytes/ms); prefer exact boundary end when present.
            val segDurationMs = segBoundaries.maxOfOrNull { it.offsetMs + it.durationMs }
                ?.takeIf { it > 0L }
                ?: (segMp3.size / 6L).coerceAtLeast(0L)
            elapsedMs += segDurationMs
        }

        val combinedMp3 = concatenateMp3Streams(mp3Segments)
        val pcm = PcmAudioDecoder.decodeCompressedAudio(combinedMp3)
        return EdgeSynthesisResult(audio = pcm, boundaries = mergedBoundaries)
    }

    internal fun concatenateMp3Streams(segments: List<ByteArray>): ByteArray {
        if (segments.isEmpty()) return ByteArray(0)
        if (segments.size == 1) return segments.first()

        val totalHint = segments.sumOf { it.size }
        val out = ByteArrayOutputStream(totalHint)
        segments.forEachIndexed { index, bytes ->
            if (bytes.isEmpty()) return@forEachIndexed
            val startOffset = if (index > 0) id3v2TagLength(bytes) else 0
            if (startOffset < bytes.size) {
                out.write(bytes, startOffset, bytes.size - startOffset)
            }
        }
        return out.toByteArray()
    }

    private fun id3v2TagLength(bytes: ByteArray): Int {
        if (bytes.size < 10) return 0
        if (bytes[0] != 'I'.code.toByte() ||
            bytes[1] != 'D'.code.toByte() ||
            bytes[2] != '3'.code.toByte()
        ) {
            return 0
        }
        val tagSize = ((bytes[6].toInt() and 0x7F) shl 21) or
            ((bytes[7].toInt() and 0x7F) shl 14) or
            ((bytes[8].toInt() and 0x7F) shl 7) or
            (bytes[9].toInt() and 0x7F)
        return (10 + tagSize).coerceAtMost(bytes.size)
    }

    suspend fun synthesizeMp3WithBoundaries(
        text: String,
        voiceShortName: String,
        locale: String,
        ratePercent: Int = 0,
    ): Pair<ByteArray, List<EdgeBoundary>> {
        val cleanText = sanitizeText(text)
        if (cleanText.isEmpty()) {
            throw TtsSynthesisException("Nothing to speak in this paragraph.")
        }

        val voiceOption = TtsVoiceCatalog.findEdgeVoice(voiceShortName)
        val effectiveVoice = voiceShortName.ifBlank { voiceOption.shortName }
        val effectiveLocale = locale.ifBlank { voiceOption.locale }

        var lastError: Throwable? = null
        for (attempt in 0..1) {
            try {
                return fetchMp3OverWebSocket(
                    text = cleanText,
                    voiceName = effectiveVoice,
                    locale = effectiveLocale,
                    ratePercent = ratePercent,
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: ClockSkewRetryException) {
                lastError = e
                if (attempt == 0) {
                    delay(250L)
                    continue
                }
            } catch (e: TtsSynthesisException) {
                throw e
            } catch (t: Throwable) {
                Logger.w("EdgeTtsClient unexpected synthesis error: ${t.message}")
                throw TtsSynthesisException(
                    userMessage = "Edge TTS error: ${t.message ?: "Unknown error"}. Check internet or switch to System TTS.",
                    isNetworkIssue = true,
                    cause = t,
                )
            }
        }
        val skewErr = lastError as? ClockSkewRetryException
        val codeSuffix = skewErr?.httpCode?.let { " (HTTP $it${skewErr.statusMessage.takeIf { m -> m.isNotBlank() }?.let { m -> " $m" } ?: ""})" } ?: ""
        throw TtsSynthesisException(
            userMessage = "Edge TTS connection rejected$codeSuffix. Check internet or switch to System TTS.",
            isNetworkIssue = true,
            httpStatusCode = skewErr?.httpCode,
            cause = lastError,
        )
    }

    private class ClockSkewRetryException(
        val httpCode: Int,
        val statusMessage: String,
    ) : Exception("HTTP $httpCode clock skew retry")

    private suspend fun fetchMp3OverWebSocket(
        text: String,
        voiceName: String,
        locale: String,
        ratePercent: Int = 0,
    ): Pair<ByteArray, List<EdgeBoundary>> = suspendCancellableCoroutine { continuation ->
        val connectionId = newUuid()
        val secMsGec = DRM.genSecMsGec()
        val url = "$ENDPOINT_URL" +
            "?Ocp-Apim-Subscription-Key=${DRM.TRUSTED_CLIENT_TOKEN}" +
            "&TrustedClientToken=${DRM.TRUSTED_CLIENT_TOKEN}" +
            "&ConnectionId=$connectionId" +
            "&Sec-MS-GEC=$secMsGec" +
            "&Sec-MS-GEC-Version=${DRM.SEC_MS_GEC_VERSION}"

        val request = Request.Builder()
            .url(url)
            .header("Pragma", "no-cache")
            .header("Cache-Control", "no-cache")
            .header("User-Agent", USER_AGENT)
            .header("Origin", "chrome-extension://jdiccldimpdaibmpdkjnbmckianbfold")
            .header("Accept-Encoding", "gzip, deflate, br")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Cookie", "muid=${DRM.genMuid()};")
            .header("Ocp-Apim-Subscription-Key", DRM.TRUSTED_CLIENT_TOKEN)
            .header("Sec-CH-UA", "\" Not;A Brand\";v=\"99\", \"Microsoft Edge\";v=\"143\", \"Chromium\";v=\"143\"")
            .header("Sec-CH-UA-Mobile", "?0")
            .header("Sec-CH-UA-Platform", "\"Windows\"")
            .build()

        val audioStream = ByteArrayOutputStream(32_768)
        val boundaries = ArrayList<EdgeBoundary>()
        val settled = AtomicBoolean(false)

        val ws = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                try {
                    val configFrame = buildSpeechConfigFrame()
                    val ssmlFrame = buildSsmlFrame(
                        text = text,
                        voiceName = voiceName,
                        locale = locale,
                        ratePercent = ratePercent,
                    )
                    webSocket.send(configFrame)
                    webSocket.send(ssmlFrame)
                } catch (t: Throwable) {
                    if (settled.compareAndSet(false, true) && continuation.isActive) {
                        continuation.resumeWithException(
                            TtsSynthesisException(
                                userMessage = "Edge TTS connection failed during handshake.",
                                isNetworkIssue = true,
                                cause = t,
                            ),
                        )
                    }
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (settled.get()) return
                if (text.contains("Path:audio.metadata")) {
                    parseMetadataBoundaries(text, boundaries)
                }
                if (text.contains("Path:turn.end")) {
                    if (!settled.compareAndSet(false, true)) return
                    try {
                        webSocket.close(1000, "done")
                    } catch (_: Throwable) {
                    }
                    if (!continuation.isActive) return
                    val bytes = audioStream.toByteArray()
                    if (bytes.isEmpty()) {
                        continuation.resumeWithException(
                            TtsSynthesisException("Edge TTS returned empty audio.")
                        )
                    } else {
                        continuation.resume(bytes to boundaries.toList())
                    }
                }
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                if (settled.get()) return
                val arr = bytes.toByteArray()
                if (arr.size < 2) return
                val headerLen = ((arr[0].toInt() and 0xFF) shl 8) or (arr[1].toInt() and 0xFF)
                val audioOffset = 2 + headerLen
                if (audioOffset in 2 until arr.size) {
                    audioStream.write(arr, audioOffset, arr.size - audioOffset)
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (!settled.compareAndSet(false, true) || !continuation.isActive) return
                val httpCode = response?.code
                val httpMessage = response?.message.orEmpty()
                if (httpCode == 403) {
                    val serverDate = response.header("Date")
                    if (!serverDate.isNullOrBlank()) {
                        DRM.adjustClockSkew(serverDate)
                    }
                    continuation.resumeWithException(ClockSkewRetryException(httpCode, httpMessage))
                    return
                }
                Logger.w("EdgeTtsClient WebSocket failure: http=$httpCode ($httpMessage) err=${t.message}")
                val statusLabel = if (httpCode != null) {
                    "HTTP $httpCode${if (httpMessage.isNotBlank()) " $httpMessage" else ""}"
                } else {
                    t.message ?: t.javaClass.simpleName
                }
                continuation.resumeWithException(
                    TtsSynthesisException(
                        userMessage = "Edge TTS error ($statusLabel). Check connection or switch to System TTS.",
                        isNetworkIssue = true,
                        httpStatusCode = httpCode,
                        cause = t,
                    ),
                )
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (!settled.compareAndSet(false, true) || !continuation.isActive) return
                val bytes = audioStream.toByteArray()
                if (bytes.isNotEmpty()) {
                    continuation.resume(bytes to boundaries.toList())
                } else {
                    val detail = "WS $code${if (reason.isNotBlank()) ": $reason" else ""}"
                    continuation.resumeWithException(
                        TtsSynthesisException(
                            userMessage = "Edge TTS closed before audio finished ($detail).",
                            isNetworkIssue = true,
                            wsCloseCode = code,
                        ),
                    )
                }
            }
        })

        continuation.invokeOnCancellation {
            settled.set(true)
            try {
                ws.cancel()
            } catch (_: Throwable) {
            }
        }
    }

    private fun parseMetadataBoundaries(frameText: String, out: MutableList<EdgeBoundary>) {
        val bodyIndex = frameText.indexOf("\r\n\r\n")
        if (bodyIndex < 0) return
        val jsonBody = frameText.substring(bodyIndex + 4).trim()
        if (jsonBody.isEmpty()) return
        runCatching {
            val root = JSONObject(jsonBody)
            val metadataArr = root.optJSONArray("Metadata") ?: return
            for (i in 0 until metadataArr.length()) {
                val item = metadataArr.optJSONObject(i) ?: continue
                val type = item.optString("Type")
                if (type != "SentenceBoundary" && type != "WordBoundary") continue
                val data = item.optJSONObject("Data") ?: continue
                val offsetTicks = data.optLong("Offset", -1L)
                val durationTicks = data.optLong("Duration", 0L)
                val textObj = data.optJSONObject("text")
                val boundaryText = textObj?.optString("Text").orEmpty()
                if (offsetTicks >= 0L) {
                    out.add(
                        EdgeBoundary(
                            offsetMs = offsetTicks / 10_000L,
                            durationMs = (durationTicks / 10_000L).coerceAtLeast(0L),
                            text = boundaryText,
                            isWord = (type == "WordBoundary"),
                        )
                    )
                }
            }
        }
    }

    private fun buildSpeechConfigFrame(): String {
        val ts = currentTimestamp()
        return buildString {
            append("X-Timestamp:").append(ts).append("\r\n")
            append("Content-Type:application/json; charset=utf-8\r\n")
            append("Path:speech.config\r\n\r\n")
            append("""{"context":{"synthesis":{"audio":{"metadataoptions":{"sentenceBoundaryEnabled":"true","wordBoundaryEnabled":"true"},"outputFormat":"audio-24khz-48kbitrate-mono-mp3"}}}}""")
        }
    }

    private fun buildSsmlFrame(
        text: String,
        voiceName: String,
        locale: String,
        ratePercent: Int = 0,
    ): String {
        val ts = currentTimestamp()
        val reqId = newUuid()
        val safeLocale = escapeXmlAttr(locale)
        val safeVoice = escapeXmlAttr(voiceName)
        val ssmlBody = if (TtsVoiceCatalog.isMultilingualEdgeVoice(voiceName)) {
            buildMultilingualSsmlBody(text)
        } else {
            escapeXmlText(text)
        }
        val clampedRate = ratePercent.coerceIn(-40, 60)
        return buildString {
            append("X-RequestId:").append(reqId).append("\r\n")
            append("Content-Type:application/ssml+xml\r\n")
            append("X-Timestamp:").append(ts).append("\r\n")
            append("Path:ssml\r\n\r\n")
            append("<speak version='1.0' xmlns='http://www.w3.org/2001/10/synthesis' xml:lang='")
            append(safeLocale)
            append("'><voice name='")
            append(safeVoice)
            append("'>")
            if (clampedRate != 0) {
                val rateStr = if (clampedRate > 0) "+${clampedRate}%" else "${clampedRate}%"
                append("<prosody rate='").append(rateStr).append("'>")
                append(ssmlBody)
                append("</prosody>")
            } else {
                append(ssmlBody)
            }
            append("</voice></speak>")
        }
    }

    /**
     * Wraps Devanagari runs in `<lang xml:lang="hi-IN">` BEFORE XML-escaping each segment,
     * so apostrophes/quotes/ampersands never fragment a Hindi phrase across tags and
     * `*MultilingualNeural` male voices (e.g. Andrew) keep the selected speaker identity.
     */
    internal fun buildMultilingualSsmlBody(rawText: String): String {
        if (!DEVANAGARI_CHAR_REGEX.containsMatchIn(rawText)) {
            return escapeXmlText(rawText)
        }
        val sb = StringBuilder(rawText.length + 64)
        var cursor = 0
        for (match in DEVANAGARI_RUN_REGEX.findAll(rawText)) {
            if (match.range.first > cursor) {
                sb.append(escapeXmlText(rawText.substring(cursor, match.range.first)))
            }
            val hiSpan = escapeXmlText(match.value)
            if (hiSpan.isNotEmpty()) {
                sb.append("<lang xml:lang=\"hi-IN\">").append(hiSpan).append("</lang>")
            }
            cursor = match.range.last + 1
        }
        if (cursor < rawText.length) {
            sb.append(escapeXmlText(rawText.substring(cursor)))
        }
        return sb.toString()
    }

    private val DEVANAGARI_CHAR_REGEX = Regex("[\\u0900-\\u097F]")
    private val DEVANAGARI_RUN_REGEX =
        Regex("[\\u0900-\\u097F]+(?:[\\s,.;:!?\\u0964\\u0965'\"’”‘“\\-–—]+[\\u0900-\\u097F]+)*[\\u0964\\u0965]?")

    private fun escapeXmlAttr(raw: String): String {
        return raw
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    private fun escapeXmlText(raw: String): String {
        return raw
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    private fun sanitizeText(raw: String): String {
        return raw
            .replace(Regex("[\\uD83C-\\uDBFF\\uDC00-\\uDFFF]+"), "")
            .replace(Regex("[\\u2600-\\u27BF]+"), "")
            .trim()
    }

    private fun currentTimestamp(): String {
        val now = ZonedDateTime.now(ZoneOffset.UTC)
        val format = DateTimeFormatter.ofPattern(
            "EEE MMM dd yyyy HH:mm:ss 'GMT+0000' '(Coordinated Universal Time)'",
            Locale.ENGLISH,
        )
        return now.format(format)
    }

    private fun newUuid(): String = UUID.randomUUID().toString().replace("-", "")
}
