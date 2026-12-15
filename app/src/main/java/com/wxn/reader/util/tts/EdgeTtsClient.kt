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
import java.io.ByteArrayOutputStream
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Microsoft Edge Neural TTS WebSocket client (free online backup, no API key required).
 * Properly strips the 2-byte big-endian binary header length and decodes MP3 frames to PCM.
 */
object EdgeTtsClient {

    private const val TRUSTED_CLIENT_TOKEN = "6A5AA1D4EAFF4E9FB37E23D68491D6F4"
    private const val USER_AGENT =
        "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 Edg/131.0.0.0"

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
                val mp3Bytes = fetchMp3OverWebSocket(
                    text = cleanText,
                    voiceName = effectiveVoice,
                    locale = effectiveLocale,
                )
                return PcmAudioDecoder.decodeCompressedAudio(mp3Bytes)
            } catch (e: ClockSkewRetryException) {
                lastError = e
                if (attempt == 0) {
                    delay(250L)
                    continue
                }
            }
        }
        throw TtsSynthesisException(
            userMessage = "Edge TTS connection failed. Check internet or switch to System TTS.",
            isNetworkIssue = true,
            cause = lastError,
        )
    }

    private class ClockSkewRetryException : Exception("HTTP 403 clock skew retry")

    private suspend fun fetchMp3OverWebSocket(
        text: String,
        voiceName: String,
        locale: String,
    ): ByteArray = suspendCancellableCoroutine { continuation ->
        val connectionId = newUuid()
        val url = "wss://speech.platform.bing.com/consumer/speech/synthesize/readaloud/edge/v1" +
            "?TrustedClientToken=$TRUSTED_CLIENT_TOKEN" +
            "&Sec-MS-GEC=${DRM.genSecMsGec()}" +
            "&Sec-MS-GEC-Version=1-131.0.2903.51" +
            "&ConnectionId=$connectionId"

        val request = Request.Builder()
            .url(url)
            .header("Pragma", "no-cache")
            .header("Cache-Control", "no-cache")
            .header("User-Agent", USER_AGENT)
            .header("Origin", "chrome-extension://jdiccldimpdaibmpdkjnbmckianbfold")
            .header("Accept-Language", "en-US,en;q=0.9")
            .build()

        val audioStream = ByteArrayOutputStream(16_384)
        var settled = false

        val ws = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val configFrame = buildSpeechConfigFrame()
                val ssmlFrame = buildSsmlFrame(text = text, voiceName = voiceName, locale = locale)
                webSocket.send(configFrame)
                webSocket.send(ssmlFrame)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (settled) return
                if (text.contains("Path:turn.end")) {
                    settled = true
                    webSocket.close(1000, "done")
                    val bytes = audioStream.toByteArray()
                    if (bytes.isEmpty()) {
                        continuation.resumeWithException(
                            TtsSynthesisException("Edge TTS returned empty audio.")
                        )
                    } else {
                        continuation.resume(bytes)
                    }
                }
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                if (settled) return
                val arr = bytes.toByteArray()
                if (arr.size < 2) return
                val headerLen = ((arr[0].toInt() and 0xFF) shl 8) or (arr[1].toInt() and 0xFF)
                val audioOffset = 2 + headerLen
                if (audioOffset in 2 until arr.size) {
                    audioStream.write(arr, audioOffset, arr.size - audioOffset)
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (settled || continuation.isCancelled) return
                settled = true
                if (response?.code == 403) {
                    val serverDate = response.header("Date")
                    if (!serverDate.isNullOrBlank()) {
                        DRM.adjustClockSkew(serverDate)
                    }
                    continuation.resumeWithException(ClockSkewRetryException())
                    return
                }
                Logger.w("EdgeTtsClient WebSocket failure: ${t.message}")
                continuation.resumeWithException(
                    TtsSynthesisException(
                        userMessage = "Network error connecting to Edge TTS. Check connection or switch to System TTS.",
                        isNetworkIssue = true,
                        cause = t,
                    ),
                )
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (settled || continuation.isCancelled) return
                settled = true
                val bytes = audioStream.toByteArray()
                if (bytes.isNotEmpty()) {
                    continuation.resume(bytes)
                } else {
                    continuation.resumeWithException(
                        TtsSynthesisException(
                            userMessage = "Edge TTS connection closed before audio finished.",
                            isNetworkIssue = true,
                        ),
                    )
                }
            }
        })

        continuation.invokeOnCancellation {
            settled = true
            ws.cancel()
        }
    }

    private fun buildSpeechConfigFrame(): String {
        val ts = currentTimestamp()
        return buildString {
            append("X-Timestamp:").append(ts).append("\r\n")
            append("Content-Type:application/json; charset=utf-8\r\n")
            append("Path:speech.config\r\n\r\n")
            append("""{"context":{"synthesis":{"audio":{"metadataoptions":{"sentenceBoundaryEnabled":"false","wordBoundaryEnabled":"false"},"outputFormat":"audio-24khz-48kbitrate-mono-mp3"}}}}""")
        }
    }

    private fun buildSsmlFrame(text: String, voiceName: String, locale: String): String {
        val ts = currentTimestamp()
        val reqId = newUuid()
        return buildString {
            append("X-RequestId:").append(reqId).append("\r\n")
            append("Content-Type:application/ssml+xml\r\n")
            append("X-Timestamp:").append(ts).append("\r\n")
            append("Path:ssml\r\n\r\n")
            append("<speak version='1.0' xmlns='http://www.w3.org/2001/10/synthesis' xml:lang='")
            append(locale)
            append("'><voice name='")
            append(voiceName)
            append("'><prosody pitch='+0Hz' rate='+0%' volume='+0%'>")
            append(text)
            append("</prosody></voice></speak>")
        }
    }

    private fun sanitizeText(raw: String): String {
        return raw
            .replace(Regex("[\\uD83C-\\uDBFF\\uDC00-\\uDFFF]+"), "")
            .replace(Regex("[\\u2600-\\u27BF]+"), "")
            .trim()
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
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
