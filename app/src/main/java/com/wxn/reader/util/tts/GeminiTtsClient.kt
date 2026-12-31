package com.wxn.reader.util.tts

import android.util.Base64
import com.wxn.base.util.Logger
import com.wxn.bookread.data.model.preference.TtsPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class TtsSynthesisException(
    val userMessage: String,
    val isApiKeyIssue: Boolean = false,
    val isNetworkIssue: Boolean = false,
    val httpStatusCode: Int? = null,
    val wsCloseCode: Int? = null,
    val retryAfterMs: Long? = null,
    val isDailyQuotaExhausted: Boolean = false,
    cause: Throwable? = null,
) : Exception(userMessage, cause)

data class GeminiSynthesisResult(
    val audio: PcmAudio,
    val modelUsed: String,
    val apiKeyUsed: String,
)

/**
 * Gemini 3.8 TTS REST client targeting the v1beta generateContent & voices endpoints.
 * - Uses independent `(apiKey, model)` quota buckets (2 buckets per key: Flash-Lite + Flash;
 *   6 buckets for 3 keys) with automatic rollover between models and keys.
 * - Passes Narrator Style strictly via `annotations: [{"type": "speech_metadata", "style": ...}]`
 *   so stage directions are never spoken aloud.
 * - Emits calm plain-English notices instead of raw 429 HTTP codes.
 */
object GeminiTtsClient {

    interface QuotaListener {
        fun onKeyCalled(apiKey: String, model: String)
        fun onKeySuccess(apiKey: String, model: String)
        fun onKeyRateLimited(apiKey: String, model: String, cooldownUntilMs: Long, isDailyCap: Boolean)
    }

    @Volatile
    var quotaListener: QuotaListener? = null

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val keyCursor = java.util.concurrent.atomic.AtomicInteger(0)
    private val lastBucketRequestAtMs = ConcurrentHashMap<Pair<String, String>, Long>()
    private val bucketCooldownUntilMs = ConcurrentHashMap<Pair<String, String>, Long>()
    private val bucketDailyCapWindow = ConcurrentHashMap<Pair<String, String>, String>()
    private val multiSpeakerRejectedModels = ConcurrentHashMap.newKeySet<String>()

    const val MODEL_FLASH = "gemini-3.8-flash-tts"
    const val MODEL_FLASH_LITE = "gemini-3.8-flash-lite-tts"
    const val MIN_KEY_SPACING_MS = 22_000L
    const val MAX_RETRIES_PER_CHUNK = 4
    private const val DEFAULT_429_COOLDOWN_MS = 25_000L

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    internal fun resetBucketStateForTests() {
        lastBucketRequestAtMs.clear()
        bucketCooldownUntilMs.clear()
        bucketDailyCapWindow.clear()
        multiSpeakerRejectedModels.clear()
    }

    data class StructuredSpeechTurn(
        val speaker: String,
        val text: String,
        val style: String? = null,
    )

    sealed class ResolvedVoice {
        data class Prebuilt(val voiceName: String) : ResolvedVoice()
        data class ExtendedVoiceId(val voiceId: String) : ResolvedVoice()
    }

    private val corePrebuiltVoicesByLower: Map<String, String> = listOf(
        "Zephyr", "Puck", "Charon", "Kore", "Fenrir", "Leda", "Orus", "Aoede",
        "Callirrhoe", "Autonoe", "Enceladus", "Iapetus", "Umbriel", "Algieba",
        "Despina", "Erinome", "Algenib", "Rasalgethi", "Laomedeia", "Achernar",
        "Alnilam", "Schedar", "Gacrux", "Pulcherrima", "Achird", "Zubenelgenubi",
        "Vindemiatrix", "Sadachbia", "Sadaltager", "Sulafat",
    ).associateBy { it.lowercase() }

    private val extendedVoiceIdRegex = Regex("^voice_[A-Za-z0-9_-]+$")

    /**
     * Sanitizes any incoming voice identifier so formatted UI labels, Edge/System IDs,
     * cache hash tags, or extended `voice_...` IDs never leak into `prebuiltVoiceConfig.voiceName`.
     */
    fun resolveVoice(rawVoice: String?, fallbackCoreVoice: String = "Kore"): ResolvedVoice {
        val safeFallback = sanitizeCoreVoiceNameOrDefault(fallbackCoreVoice, "Kore")
        var cleaned = rawVoice?.trim().orEmpty()
        if (cleaned.isEmpty()) return ResolvedVoice.Prebuilt(safeFallback)

        if (cleaned.startsWith("GEMINI:", ignoreCase = true)) {
            cleaned = cleaned.substringAfter(":").trim()
        }
        if (cleaned.contains('/')) {
            cleaned = cleaned.substringAfterLast('/').trim()
        }

        if (extendedVoiceIdRegex.matches(cleaned)) {
            return ResolvedVoice.ExtendedVoiceId(cleaned)
        }

        // Ignore Edge / System / Sherpa identifiers explicitly
        if (cleaned.endsWith("Neural", ignoreCase = true) ||
            cleaned.equals("System", ignoreCase = true) ||
            cleaned.equals("default", ignoreCase = true) ||
            cleaned.startsWith("spk", ignoreCase = true)
        ) {
            return ResolvedVoice.Prebuilt(safeFallback)
        }

        // Strip UI display suffixes like "Kore (Warm & steady)" or "Kore · Warm"
        val baseToken = cleaned
            .substringBefore(" (")
            .substringBefore(" ·")
            .substringBefore(" —")
            .substringBefore(" - ")
            .trim()

        corePrebuiltVoicesByLower[baseToken.lowercase()]?.let { canonical ->
            return ResolvedVoice.Prebuilt(canonical)
        }

        // Strip cache style/dual-voice suffix like "Kore_a1b2c3"
        val beforeUnderscore = baseToken.substringBefore('_').trim()
        corePrebuiltVoicesByLower[beforeUnderscore.lowercase()]?.let { canonical ->
            return ResolvedVoice.Prebuilt(canonical)
        }

        // Handle compound voice names ending in a core voice (e.g. "en-US-Chirp3-HD-Kore")
        val afterLastDash = baseToken.substringAfterLast('-').trim()
        corePrebuiltVoicesByLower[afterLastDash.lowercase()]?.let { canonical ->
            return ResolvedVoice.Prebuilt(canonical)
        }

        return ResolvedVoice.Prebuilt(safeFallback)
    }

    fun sanitizeCoreVoiceName(rawVoice: String?, fallback: String = "Kore"): String {
        val safeFallback = sanitizeCoreVoiceNameOrDefault(fallback, "Kore")
        return when (val resolved = resolveVoice(rawVoice, safeFallback)) {
            is ResolvedVoice.Prebuilt -> resolved.voiceName
            is ResolvedVoice.ExtendedVoiceId -> safeFallback
        }
    }

    private fun sanitizeCoreVoiceNameOrDefault(raw: String?, defaultVoice: String): String {
        val token = raw?.trim()?.substringBefore(" (")?.substringBefore(" ·")?.substringBefore('_').orEmpty()
        return corePrebuiltVoicesByLower[token.lowercase()] ?: defaultVoice
    }

    fun buildVoiceConfigJson(rawVoice: String?, fallbackCoreVoice: String = "Kore"): JSONObject {
        return JSONObject().apply {
            when (val resolved = resolveVoice(rawVoice, fallbackCoreVoice)) {
                is ResolvedVoice.Prebuilt -> {
                    put(
                        "prebuiltVoiceConfig",
                        JSONObject().apply {
                            put("voiceName", resolved.voiceName)
                        },
                    )
                }
                is ResolvedVoice.ExtendedVoiceId -> {
                    put("voice", resolved.voiceId)
                }
            }
        }
    }

    private fun lockSingleGenderStyle(baseStyle: String, rawVoice: String): String {
        val coreName = sanitizeCoreVoiceName(rawVoice)
        val gender = TtsVoiceCatalog.findGeminiVoice(coreName).gender
        val genderWord = when {
            gender.equals("Female", ignoreCase = true) -> "female"
            gender.equals("Male", ignoreCase = true) -> "male"
            else -> "single"
        }
        val trimmed = baseStyle.trim()
        val isDefaultOrBlank = trimmed.isEmpty() ||
            trimmed.equals(TtsPreferences.DEFAULT_GEMINI_STYLE_PROMPT, ignoreCase = true) ||
            trimmed.equals("Warm, natural neutral urban Indian English narrator; smooth Hindi, steady register.", ignoreCase = true)
        if (isDefaultOrBlank) {
            return "Steady warm $genderWord narrator voice, consistent natural register."
        }
        val compact = trimmed.split(Regex("\\s+")).take(9).joinToString(" ")
        return if (compact.contains(genderWord, ignoreCase = true)) {
            compact
        } else {
            "Steady $genderWord narrator; $compact"
        }
    }

    private const val INDIAN_ENGLISH_ACCENT_ANCHOR =
        "Natural urban Indian English accent, no American/British drawl, smooth Hinglish flow"

    private fun fuseIndianAccentIfEnabled(rawStyle: String, forceIndianAccent: Boolean): String {
        if (!forceIndianAccent) return rawStyle
        val trimmed = rawStyle.trim()
        if (trimmed.isEmpty()) return INDIAN_ENGLISH_ACCENT_ANCHOR
        if (trimmed.contains("Indian English", ignoreCase = true)) return trimmed
        // Keep combined style concise (~14-18 words max) so Gemini Flash-Lite stays warm.
        val shortMood = trimmed.split(Regex("\\s+")).take(6).joinToString(" ")
        return "$INDIAN_ENGLISH_ACCENT_ANCHOR; $shortMood"
    }

    fun shortModelLabel(model: String): String {
        val trimmed = model.trim()
        return when {
            trimmed == MODEL_FLASH_LITE || trimmed.contains("lite", ignoreCase = true) -> "Gemini Flash-Lite"
            trimmed == MODEL_FLASH || trimmed.contains("flash", ignoreCase = true) -> "Gemini Flash"
            else -> trimmed.ifBlank { "Gemini Flash-Lite" }
        }
    }

    internal fun alternateModelFor(model: String): String? {
        return when (model.trim()) {
            MODEL_FLASH_LITE -> MODEL_FLASH
            MODEL_FLASH -> MODEL_FLASH_LITE
            else -> null
        }
    }

    internal fun buildOrderedBuckets(
        apiKeys: List<String>,
        preferredModel: String,
        alternateModel: Boolean = true,
    ): List<Pair<String, String>> {
        val cleanedKeys = apiKeys.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanedKeys.isEmpty()) return emptyList()
        val safeModel = preferredModel.trim().ifEmpty { TtsPreferences.DEFAULT_GEMINI_MODEL }
        val models = if (alternateModel) {
            listOfNotNull(safeModel, alternateModelFor(safeModel))
        } else {
            listOf(safeModel)
        }
        val startIdx = (keyCursor.getAndIncrement() and 0x7FFFFFFF) % cleanedKeys.size
        val orderedKeys = List(cleanedKeys.size) { i -> cleanedKeys[(startIdx + i) % cleanedKeys.size] }
        val buckets = ArrayList<Pair<String, String>>(models.size * orderedKeys.size)
        for (m in models) {
            for (k in orderedKeys) {
                buckets.add(k to m)
            }
        }
        return buckets
    }

    suspend fun synthesizeWithRotation(
        text: String,
        apiKeys: List<String>,
        model: String,
        voice: String,
        stylePrompt: String,
        alternateModel: Boolean = true,
        speakerVoices: Map<String, String>? = null,
        turns: List<StructuredSpeechTurn>? = null,
        onStatus: ((String) -> Unit)? = null,
    ): PcmAudio {
        return synthesizeWithRotationDetailed(
            text = text,
            apiKeys = apiKeys,
            model = model,
            voice = voice,
            stylePrompt = stylePrompt,
            alternateModel = alternateModel,
            speakerVoices = speakerVoices,
            turns = turns,
            onStatus = onStatus,
        ).audio
    }

    suspend fun synthesizeWithRotationDetailed(
        text: String,
        apiKeys: List<String>,
        model: String,
        voice: String,
        stylePrompt: String,
        alternateModel: Boolean = true,
        speakerVoices: Map<String, String>? = null,
        turns: List<StructuredSpeechTurn>? = null,
        onStatus: ((String) -> Unit)? = null,
    ): GeminiSynthesisResult {
        val cleanedKeys = apiKeys.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanedKeys.isEmpty()) {
            throw TtsSynthesisException(
                userMessage = "Add a Gemini API key in Engines & Voices, or continue with Edge.",
                isApiKeyIssue = true,
            )
        }

        val allBuckets = buildOrderedBuckets(cleanedKeys, model, alternateModel)
        val now = System.currentTimeMillis()
        val curWindow = GeminiTtsCredentialStore.currentQuotaWindowId(now)

        val nonDailyExhausted = allBuckets.filter { bucketDailyCapWindow[it] != curWindow }
        if (nonDailyExhausted.isEmpty()) {
            throw TtsSynthesisException(
                userMessage = DAILY_LIMIT_NOTICE,
                httpStatusCode = 429,
                isDailyQuotaExhausted = true,
            )
        }

        val availableBuckets = nonDailyExhausted.filter { (bucketCooldownUntilMs[it] ?: 0L) <= now }
        if (availableBuckets.isEmpty()) {
            val minWaitMs = nonDailyExhausted.minOf {
                ((bucketCooldownUntilMs[it] ?: now) - now).coerceAtLeast(1_000L)
            }
            val waitSec = ((minWaitMs + 999L) / 1000L).coerceAtLeast(1L)
            throw TtsSynthesisException(
                userMessage = "Gemini is catching its breath (${waitSec}s)…",
                httpStatusCode = 429,
                retryAfterMs = minWaitMs,
            )
        }

        // Prefer buckets that have already cleared the 22s spacing window
        val readyNow = availableBuckets.filter {
            (now - (lastBucketRequestAtMs[it] ?: 0L)) >= MIN_KEY_SPACING_MS
        }
        val coolingSpacing = availableBuckets.filterNot { it in readyNow }
        val prioritizedBuckets = readyNow + coolingSpacing

        var lastError: TtsSynthesisException? = null
        var saw429 = false
        var all429Daily = true
        var retriesUsed = 0

        for (bucket in prioritizedBuckets) {
            val (candidateKey, candidateModel) = bucket
            val curNow = System.currentTimeMillis()
            val curCooldown = bucketCooldownUntilMs[bucket] ?: 0L
            if (curCooldown > curNow || bucketDailyCapWindow[bucket] == curWindow) continue

            val lastReq = lastBucketRequestAtMs[bucket] ?: 0L
            val elapsed = curNow - lastReq
            if (lastReq > 0L && elapsed < MIN_KEY_SPACING_MS) {
                val waitMs = MIN_KEY_SPACING_MS - elapsed
                val waitSec = ((waitMs + 999L) / 1000L).coerceAtLeast(1L)
                onStatus?.invoke("Preparing ${shortModelLabel(candidateModel)} (${waitSec}s)…")
                delay(waitMs)
            }

            val keySlot = (cleanedKeys.indexOf(candidateKey) + 1).coerceAtLeast(1)
            val useMultiForModel = !speakerVoices.isNullOrEmpty() &&
                !turns.isNullOrEmpty() &&
                !multiSpeakerRejectedModels.contains(candidateModel)
            val twoVoiceTag = if (useMultiForModel) "multi" else if (!speakerVoices.isNullOrEmpty()) "multi_locked_1v" else "single"

            lastBucketRequestAtMs[bucket] = System.currentTimeMillis()
            quotaListener?.onKeyCalled(candidateKey, candidateModel)
            try {
                val audio = synthesize(
                    text = text,
                    apiKey = candidateKey,
                    model = candidateModel,
                    voice = voice,
                    stylePrompt = stylePrompt,
                    speakerVoices = if (useMultiForModel) speakerVoices else null,
                    turns = if (useMultiForModel) turns else null,
                )
                bucketCooldownUntilMs.remove(bucket)
                quotaListener?.onKeySuccess(candidateKey, candidateModel)
                com.wxn.reader.data.source.local.PerfColorTelemetry.recordGeminiCall(
                    model = candidateModel,
                    keySlot = keySlot,
                    httpCode = 200,
                    twoVoiceState = if (useMultiForModel) "multi_ok" else twoVoiceTag,
                )
                return GeminiSynthesisResult(
                    audio = audio,
                    modelUsed = candidateModel,
                    apiKeyUsed = candidateKey,
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: TtsSynthesisException) {
                if (useMultiForModel && e.httpStatusCode == 400) {
                    multiSpeakerRejectedModels.add(candidateModel)
                    com.wxn.reader.data.source.local.PerfColorTelemetry.recordGeminiCall(
                        model = candidateModel,
                        keySlot = keySlot,
                        httpCode = 400,
                        twoVoiceState = "multi_400_locked",
                    )
                    Logger.w("GeminiTtsClient: $candidateModel rejected multi-speaker (HTTP 400); locked to single-speaker for session")
                    onStatus?.invoke("Switching to steady single voice…")
                    val fallbackAudio = synthesize(
                        text = text,
                        apiKey = candidateKey,
                        model = candidateModel,
                        voice = voice,
                        stylePrompt = stylePrompt,
                        speakerVoices = null,
                        turns = null,
                    )
                    bucketCooldownUntilMs.remove(bucket)
                    quotaListener?.onKeySuccess(candidateKey, candidateModel)
                    com.wxn.reader.data.source.local.PerfColorTelemetry.recordGeminiCall(
                        model = candidateModel,
                        keySlot = keySlot,
                        httpCode = 200,
                        twoVoiceState = "fallback_1v_ok",
                    )
                    return GeminiSynthesisResult(
                        audio = fallbackAudio,
                        modelUsed = candidateModel,
                        apiKeyUsed = candidateKey,
                    )
                }
                com.wxn.reader.data.source.local.PerfColorTelemetry.recordGeminiCall(
                    model = candidateModel,
                    keySlot = keySlot,
                    httpCode = e.httpStatusCode ?: 0,
                    twoVoiceState = twoVoiceTag,
                )
                lastError = e
                val is429 = e.httpStatusCode == 429
                val canRotate = is429 || (e.isApiKeyIssue && cleanedKeys.size > 1)
                if (!canRotate) {
                    throw e
                }
                if (is429) {
                    saw429 = true
                    if (e.isDailyQuotaExhausted) {
                        bucketDailyCapWindow[bucket] = curWindow
                    } else {
                        all429Daily = false
                    }
                    val cooldownMs = (e.retryAfterMs ?: DEFAULT_429_COOLDOWN_MS)
                        .coerceAtLeast(MIN_KEY_SPACING_MS)
                    val cooldownUntil = System.currentTimeMillis() + cooldownMs
                    bucketCooldownUntilMs[bucket] = cooldownUntil
                    quotaListener?.onKeyRateLimited(
                        apiKey = candidateKey,
                        model = candidateModel,
                        cooldownUntilMs = cooldownUntil,
                        isDailyCap = e.isDailyQuotaExhausted,
                    )
                }
                retriesUsed++
                if (retriesUsed > minOf(MAX_RETRIES_PER_CHUNK, prioritizedBuckets.size)) {
                    Logger.w("GeminiTtsClient reached max retries ($retriesUsed) on chunk; stopping cleanly.")
                    throw lastError
                }
                val masked = GeminiTtsCredentialStore.maskKey(candidateKey)
                Logger.w("GeminiTtsClient rotating from $candidateModel/$masked (retry $retriesUsed)")
                onStatus?.invoke("Switching Gemini model slot…")
            }
        }

        if (saw429 && all429Daily) {
            throw TtsSynthesisException(
                userMessage = DAILY_LIMIT_NOTICE,
                httpStatusCode = 429,
                isDailyQuotaExhausted = true,
                retryAfterMs = lastError?.retryAfterMs,
            )
        }
        throw lastError ?: TtsSynthesisException("Gemini is temporarily busy. Tap Play to retry or continue on Edge.")
    }

    suspend fun synthesize(
        text: String,
        apiKey: String,
        model: String,
        voice: String,
        stylePrompt: String,
        speakerVoices: Map<String, String>? = null,
        turns: List<StructuredSpeechTurn>? = null,
    ): PcmAudio {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            throw TtsSynthesisException(
                userMessage = "Add a Gemini API key in Engines & Voices, or continue with Edge.",
                isApiKeyIssue = true,
            )
        }

        val cleanText = text.trim()
        if (cleanText.isEmpty() && turns.isNullOrEmpty()) {
            throw TtsSynthesisException("Nothing to speak in this paragraph.")
        }

        val safeModel = model.trim().ifEmpty { TtsPreferences.DEFAULT_GEMINI_MODEL }
        val safeVoice = voice.trim().ifEmpty { TtsPreferences.DEFAULT_GEMINI_VOICE }
        val effectiveStyle = stylePrompt.trim().ifEmpty { TtsPreferences.DEFAULT_GEMINI_STYLE_PROMPT }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$safeModel:generateContent"

        val payload = buildRequestPayload(
            text = cleanText,
            voice = safeVoice,
            stylePrompt = effectiveStyle,
            speakerVoices = speakerVoices,
            turns = turns,
        )

        val request = Request.Builder()
            .url(url)
            .header("x-goog-api-key", trimmedKey)
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        val response = try {
            executeCall(request)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: TtsSynthesisException) {
            throw e
        } catch (t: Throwable) {
            Logger.w("GeminiTtsClient synthesize error: ${t.message}")
            throw TtsSynthesisException(
                userMessage = "Couldn't reach Gemini right now. Check internet or continue on Edge.",
                isNetworkIssue = true,
                cause = t,
            )
        }
        if (response.httpCode !in 200..299) {
            throw mapHttpError(response.httpCode, response.body, safeModel, response.retryAfterMs)
        }

        return try {
            parseAudioResponse(response.body)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: TtsSynthesisException) {
            throw e
        } catch (t: Throwable) {
            Logger.w("GeminiTtsClient audio decode error: ${t.message}")
            throw TtsSynthesisException(
                userMessage = "Failed to decode Gemini audio: ${t.message ?: "Unknown error"}",
                cause = t,
            )
        }
    }

    suspend fun fetchAvailableVoices(apiKey: String): List<GeminiVoiceOption> {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) return emptyList()

        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/voices")
            .header("x-goog-api-key", trimmedKey)
            .get()
            .build()

        val response = try {
            executeCall(request)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Logger.w("GeminiTtsClient fetchAvailableVoices failed: ${t.message}")
            return emptyList()
        }
        if (response.httpCode !in 200..299 || response.body.isBlank()) {
            Logger.w("GeminiTtsClient fetchAvailableVoices HTTP ${response.httpCode}")
            return emptyList()
        }

        return parseVoicesResponse(response.body)
    }

    internal fun parseVoicesResponse(body: String): List<GeminiVoiceOption> {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
        val array = root.optJSONArray("voices") ?: return emptyList()
        val parsed = ArrayList<GeminiVoiceOption>(array.length())

        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val rawName = obj.optString("name")
                .ifBlank { obj.optString("voiceId") }
                .ifBlank { obj.optString("id") }
                .trim()
            if (rawName.isEmpty()) continue
            val cleanId = rawName.substringAfterLast('/')

            val langs = buildList {
                val arr = obj.optJSONArray("languageCodes")
                if (arr != null) {
                    for (j in 0 until arr.length()) {
                        arr.optString(j).takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
                obj.optString("languageCode").takeIf { it.isNotBlank() }?.let(::add)
            }
            val primaryLang = langs.firstOrNull {
                it.equals("en-IN", ignoreCase = true) || it.equals("hi-IN", ignoreCase = true)
            } ?: langs.firstOrNull()
                ?: when {
                    cleanId.contains("en-IN", ignoreCase = true) -> "en-IN"
                    cleanId.contains("hi-IN", ignoreCase = true) -> "hi-IN"
                    else -> "en-US"
                }

            val displayName = obj.optString("displayName")
                .ifBlank { cleanId.substringAfterLast('-') }
                .trim()
            val genderRaw = obj.optString("ssmlGender")
                .ifBlank { obj.optString("gender") }
                .lowercase()
                .replaceFirstChar { it.uppercase() }
            val resolvedGender = genderRaw.takeIf { it.isNotBlank() && it != "Unspecified" } ?: "Neutral"
            val styleHint = obj.optString("description")
                .ifBlank {
                    listOfNotNull(
                        primaryLang.takeIf { it.equals("en-IN", true) || it.equals("hi-IN", true) }
                            ?.let { if (it.equals("hi-IN", true)) "Hindi (India)" else "English (India)" },
                        resolvedGender.takeIf { it != "Neutral" },
                    ).joinToString(" · ").ifBlank { "Gemini Voice" }
                }

            parsed.add(
                GeminiVoiceOption(
                    id = cleanId,
                    displayName = displayName,
                    styleHint = styleHint,
                    languageCode = primaryLang,
                    gender = resolvedGender,
                )
            )
        }
        return parsed
    }

    internal fun buildRequestPayload(
        text: String,
        voice: String,
        stylePrompt: String,
        speakerVoices: Map<String, String>? = null,
        turns: List<StructuredSpeechTurn>? = null,
    ): JSONObject {
        val forceIndianAccent = com.wxn.reader.BuildConfig.ENABLE_UI_LAB &&
            com.wxn.reader.data.source.local.UiLabPreferences.state.value.forceIndianEnglishAccent
        val validTurns = turns.orEmpty()
            .map { turn -> turn.copy(text = TtsTextPreprocessor.stripGeminiStageDirections(turn.text)) }
            .filter {
                it.text.isNotBlank() &&
                    !TtsTextPreprocessor.isPunctuationOnlyLine(it.text) &&
                    it.speaker.isNotBlank()
            }
        val distinctTurnSpeakers = validTurns.map { it.speaker }.distinct()
        val useMultiSpeaker = !speakerVoices.isNullOrEmpty() &&
            speakerVoices.size >= 2 &&
            distinctTurnSpeakers.size >= 2

        val partsArray = JSONArray()
        if (useMultiSpeaker) {
            for (turn in validTurns) {
                val baseTurnStyle = turn.style?.trim().orEmpty().ifEmpty { stylePrompt.trim() }
                val fusedTurnStyle = fuseIndianAccentIfEnabled(baseTurnStyle, forceIndianAccent)
                partsArray.put(
                    JSONObject().apply {
                        put("text", turn.text.trim())
                        put(
                            "speech_metadata",
                            JSONObject().apply {
                                put("speaker", turn.speaker)
                                if (fusedTurnStyle.isNotEmpty()) {
                                    put("style", fusedTurnStyle)
                                }
                            },
                        )
                    },
                )
            }
        } else {
            val cleanedText = TtsTextPreprocessor.stripGeminiStageDirections(text).ifEmpty { text.trim() }
            val singleStyle = fuseIndianAccentIfEnabled(
                rawStyle = lockSingleGenderStyle(stylePrompt, voice),
                forceIndianAccent = forceIndianAccent,
            )
            partsArray.put(
                JSONObject().apply {
                    put("text", cleanedText)
                    if (singleStyle.isNotBlank()) {
                        put(
                            "speech_metadata",
                            JSONObject().apply {
                                put("style", singleStyle)
                            },
                        )
                    }
                },
            )
        }

        val content = JSONObject().apply {
            put("role", "user")
            put("parts", partsArray)
        }

        val generationConfig = JSONObject().apply {
            put("responseModalities", JSONArray().put("AUDIO"))
            put(
                "speechConfig",
                JSONObject().apply {
                    if (useMultiSpeaker && speakerVoices != null) {
                        val speakerConfigs = JSONArray()
                        for ((speakerName, speakerVoiceName) in speakerVoices) {
                            val coreVoice = sanitizeCoreVoiceName(speakerVoiceName)
                            speakerConfigs.put(
                                JSONObject().apply {
                                    put("speaker", speakerName)
                                    put(
                                        "voiceConfig",
                                        JSONObject().apply {
                                            put(
                                                "prebuiltVoiceConfig",
                                                JSONObject().apply {
                                                    put("voiceName", coreVoice)
                                                },
                                            )
                                        },
                                    )
                                },
                            )
                        }
                        put(
                            "multiSpeakerVoiceConfig",
                            JSONObject().apply {
                                put("speakerVoiceConfigs", speakerConfigs)
                            },
                        )
                    } else {
                        put("voiceConfig", buildVoiceConfigJson(voice))
                    }
                },
            )
        }

        return JSONObject().apply {
            put("contents", JSONArray().put(content))
            put("generationConfig", generationConfig)
        }
    }

    private data class HttpCallResult(
        val httpCode: Int,
        val body: String,
        val retryAfterMs: Long?,
    )

    private suspend fun executeCall(request: Request): HttpCallResult =
        suspendCancellableCoroutine { continuation ->
            val settled = AtomicBoolean(false)
            val call: Call = client.newCall(request)
            continuation.invokeOnCancellation {
                settled.set(true)
                try {
                    call.cancel()
                } catch (_: Throwable) {
                }
            }

            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (!settled.compareAndSet(false, true) || !continuation.isActive) return
                    Logger.w("GeminiTtsClient network failure: ${e.message}")
                    continuation.resumeWithException(
                        TtsSynthesisException(
                            userMessage = "Couldn't reach Gemini right now. Check internet or continue on Edge.",
                            isNetworkIssue = true,
                            cause = e,
                        ),
                    )
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        val bodyStr = try {
                            res.body?.string().orEmpty()
                        } catch (_: IOException) {
                            ""
                        }
                        val retryAfterMs = parseRetryAfterMs(res.header("Retry-After"))
                        if (settled.compareAndSet(false, true) && continuation.isActive) {
                            continuation.resume(HttpCallResult(res.code, bodyStr, retryAfterMs))
                        }
                    }
                }
            })
        }

    private fun parseRetryAfterMs(header: String?): Long? {
        val raw = header?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        raw.toLongOrNull()?.let { seconds ->
            return (seconds * 1000L).coerceAtLeast(500L)
        }
        return runCatching {
            val zdt = ZonedDateTime.parse(raw, DateTimeFormatter.RFC_1123_DATE_TIME)
            (zdt.toInstant().toEpochMilli() - System.currentTimeMillis()).coerceAtLeast(500L)
        }.getOrNull()
    }

    private fun mapHttpError(
        code: Int,
        body: String,
        model: String,
        retryAfterMs: Long?,
    ): TtsSynthesisException {
        val apiMsg = runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")

        val lower = apiMsg.lowercase()
        return when {
            code == 401 || code == 403 || (code == 400 && (lower.contains("api key") || lower.contains("api_key"))) -> {
                TtsSynthesisException(
                    userMessage = "Gemini API key was rejected. Check Engines & Voices.",
                    isApiKeyIssue = true,
                    httpStatusCode = code,
                )
            }
            code == 404 -> {
                TtsSynthesisException(
                    userMessage = "${shortModelLabel(model)} is currently unavailable.",
                    httpStatusCode = code,
                )
            }
            code == 429 -> {
                val isDaily = lower.contains("perday") ||
                    lower.contains("per day") ||
                    lower.contains("daily") ||
                    lower.contains("quota exceeded for quota metric") ||
                    lower.contains("free_tier_requests")
                val msg = if (isDaily) {
                    DAILY_LIMIT_NOTICE
                } else {
                    val waitSec = (((retryAfterMs ?: DEFAULT_429_COOLDOWN_MS) + 999L) / 1000L).coerceAtLeast(1L)
                    "Gemini is catching its breath (${waitSec}s)…"
                }
                TtsSynthesisException(
                    userMessage = msg,
                    httpStatusCode = code,
                    retryAfterMs = retryAfterMs,
                    isDailyQuotaExhausted = isDaily,
                )
            }
            else -> {
                val detail = apiMsg.ifBlank { "service error ($code)" }
                TtsSynthesisException(
                    userMessage = "Gemini couldn't complete that clip: $detail",
                    httpStatusCode = code,
                    isNetworkIssue = code >= 500,
                )
            }
        }
    }

    private fun parseAudioResponse(responseBody: String): PcmAudio {
        if (responseBody.isBlank()) {
            throw TtsSynthesisException("Empty response from Gemini.")
        }
        val root = try {
            JSONObject(responseBody)
        } catch (e: Exception) {
            throw TtsSynthesisException("Invalid response from Gemini.", cause = e)
        }

        val candidates = root.optJSONArray("candidates")
            ?: throw TtsSynthesisException("Gemini returned no audio candidates.")
        if (candidates.length() == 0) {
            throw TtsSynthesisException("Gemini returned no audio candidates.")
        }

        val parts = candidates.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?: throw TtsSynthesisException("Gemini response missing audio parts.")

        val decodedParts = ArrayList<PcmAudio>()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            val inlineData = part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data")
            if (inlineData != null) {
                val b64 = inlineData.optString("data")
                if (b64.isNotEmpty()) {
                    val mimeType = inlineData.optString("mimeType")
                        .ifEmpty { inlineData.optString("mime_type") }
                    val rawBytes = Base64.decode(b64, Base64.DEFAULT)
                    decodedParts.add(PcmAudioDecoder.decodeWavOrPcm(rawBytes, mimeType))
                }
            }
        }

        if (decodedParts.isEmpty()) {
            throw TtsSynthesisException("Gemini response did not include playable audio.")
        }
        if (decodedParts.size == 1) {
            return decodedParts.first()
        }
        return HinglishDialogueRouter.concatenatePcm(decodedParts)
    }

    const val DAILY_LIMIT_NOTICE =
        "Daily Gemini limit reached (resets 1:30 PM IST) - continue on Edge?"
}
