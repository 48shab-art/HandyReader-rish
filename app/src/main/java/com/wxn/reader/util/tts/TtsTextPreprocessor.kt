package com.wxn.reader.util.tts

import android.content.Context
import com.wxn.base.util.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class PronunciationRule(
    val bookSpelling: String,
    val spokenSpelling: String,
)

data class TaggedDialogueTurn(
    val text: String,
    val useOppositeVoice: Boolean,
    val style: String? = null,
)

/**
 * Applies user Custom Pronunciation rules (before all TTS engines) and optional
 * Devanagari Hinglish Audio conversion (cached on disk, TTS payload only).
 */
object TtsTextPreprocessor {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun parsePronunciations(json: String?): List<PronunciationRule> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            val out = ArrayList<PronunciationRule>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val book = obj.optString("book", "").trim()
                val spoken = obj.optString("spoken", "").trim()
                if (book.isNotEmpty() && spoken.isNotEmpty()) {
                    out.add(PronunciationRule(book, spoken))
                }
            }
            out
        }.getOrDefault(emptyList())
    }

    fun serializePronunciations(rules: List<PronunciationRule>): String {
        val arr = JSONArray()
        for (rule in rules) {
            val book = rule.bookSpelling.trim()
            val spoken = rule.spokenSpelling.trim()
            if (book.isNotEmpty() && spoken.isNotEmpty()) {
                arr.put(
                    JSONObject()
                        .put("book", book)
                        .put("spoken", spoken)
                )
            }
        }
        return arr.toString()
    }

    fun applyCustomPronunciations(text: String, rules: List<PronunciationRule>): String {
        if (text.isBlank() || rules.isEmpty()) return text
        var result = text
        for (rule in rules) {
            val escaped = Regex.escape(rule.bookSpelling)
            val regex = if (rule.bookSpelling.all { it.isLetterOrDigit() || it == '_' }) {
                Regex("\\b$escaped\\b", RegexOption.IGNORE_CASE)
            } else {
                Regex(escaped, RegexOption.IGNORE_CASE)
            }
            result = regex.replace(result, Regex.escapeReplacement(rule.spokenSpelling))
        }
        return result
    }

    fun applyCustomPronunciations(text: String, customPronunciationsJson: String?): String {
        val rules = parsePronunciations(customPronunciationsJson)
        return applyCustomPronunciations(text, rules)
    }

    fun isSingleLanguageEnglishSherpaModel(modelLocale: String?, modelName: String?): Boolean {
        val loc = modelLocale.orEmpty().trim().lowercase()
        val name = modelName.orEmpty().trim().lowercase()
        if (loc.startsWith("en")) return true
        return name.contains("en_us") || name.contains("en-us") ||
            name.contains("en_gb") || name.contains("en-gb") ||
            name.contains("nano-en")
    }

    /**
     * Converts Romanized Hindi words/names to Devanagari script for TTS pronunciation only.
     * Results are cached on disk under `filesDir/hinglish_cache/`.
     */
    suspend fun convertHinglishToDevanagariCached(
        context: Context,
        text: String,
        apiKeys: List<String>,
        writeLog: Boolean = true,
    ): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || apiKeys.isEmpty()) return text

        val cacheDir = File(context.filesDir, "hinglish_cache").apply { mkdirs() }
        val cacheKey = sha256Hex("v5:$trimmed")
        val cacheFile = File(cacheDir, "$cacheKey.txt")
        if (cacheFile.exists() && cacheFile.length() > 0L) {
            val cached = runCatching { cacheFile.readText(Charsets.UTF_8) }.getOrNull()
            if (!cached.isNullOrBlank()) {
                if (writeLog) saveLastPrepassLog(context, "CACHE HIT", trimmed, cached)
                return cached
            }
        }

        val apiKey = apiKeys.firstOrNull { it.isNotBlank() }?.trim() ?: return text
        var lastError: Throwable? = null
        for (attempt in 0..1) {
            if (attempt > 0) {
                delay(1000L)
            }
            try {
                val converted = withContext(Dispatchers.IO) {
                    callGeminiHinglishConversion(trimmed, apiKey)
                }
                if (converted.isNotBlank()) {
                    runCatching { cacheFile.writeText(converted, Charsets.UTF_8) }
                    val status = if (attempt == 0) "FRESH API" else "FRESH API (RETRY)"
                    if (writeLog) saveLastPrepassLog(context, status, trimmed, converted)
                    return converted
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                lastError = t
            }
        }

        val errorMsg = lastError?.message ?: "Empty response"
        Logger.w("TtsTextPreprocessor: Devanagari pre-pass skipped ($errorMsg)")
        if (writeLog) saveLastPrepassLog(context, "FALLBACK (ERROR: $errorMsg)", trimmed, text)
        return text
    }

    private fun saveLastPrepassLog(
        context: Context,
        status: String,
        original: String,
        converted: String,
    ) {
        runCatching {
            val dir = File(context.filesDir, "hinglish_cache").apply { mkdirs() }
            val logFile = File(dir, "last_prepass.txt")
            val content = buildString {
                append("Status: ").append(status).append("\n\n")
                append("=== ORIGINAL ===\n").append(original).append("\n\n")
                append("=== CONVERTED (SENT TO TTS) ===\n").append(converted)
            }
            logFile.writeText(content, Charsets.UTF_8)
        }
    }

    fun readLastPrepassLog(context: Context): String {
        return runCatching {
            val logFile = File(context.filesDir, "hinglish_cache/last_prepass.txt")
            if (logFile.exists()) {
                logFile.readText(Charsets.UTF_8)
            } else {
                "No Devanagari Hinglish pre-pass log recorded yet."
            }
        }.getOrElse { "Failed to read pre-pass log: ${it.message}" }
    }

    private const val STAGE_DIRECTION_WORDS =
        """gasps?|sighs?|panting|pants?|whispering|whispers?|murmurs?|murmuring|softly|angrily|urgently|tensely|sadly|warmly|quietly|loudly|laughs?|laughing|chuckles?|chuckle|crying|sobs?|sobbing|sniffs?|sniffles?|groans?|grunts?|scoffs?|clears?\s+throat|exhales?|inhales?|breathes?\s+(?:heavily|deeply|in|out|sharply)|breathless(?:ly)?|gently|pause|beat|silence|narrator|scared|nervous|calmly|happily|excitedly|seriously|bitterly|coldly|sarcastically|playfully|hesitantly|low\s+voice|hushed|trembling|shaky|strained|tense|urgent|tone:[^\]]*"""

    private val spokenArtifactTagRegex = Regex(
        """\[\s*(?:$STAGE_DIRECTION_WORDS)\s*\]|\(\s*(?:$STAGE_DIRECTION_WORDS)\s*\)|<\/?(?:gasps?|sighs?|panting|laughs?|chuckles?|sobs?|groans?|whispers?|break|prosody|emphasis|speak|say-as|audio|mark|voice|emotion|mood|tone)(?:\s[^>]*)?>""",
        option = RegexOption.IGNORE_CASE,
    )

    internal fun isPunctuationOnlyLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return true
        return trimmed.none { it.isLetterOrDigit() }
    }

    /**
     * Strips stray inline stage-direction brackets/tags (e.g., `[gasps]`, `<sigh>`, `(panting)`)
     * on Gemini TTS paths and drops punctuation-only standalone lines (`...`, `---`), while
     * preserving natural vocalizations (`Haaah... ruk...`, `Tch.`, `Uff...`) and leaving Edge
     * TTS `<lang xml:lang="...">` XML tags completely untouched.
     */
    fun stripGeminiStageDirections(text: String): String {
        if (text.isEmpty()) return text
        val stripped = spokenArtifactTagRegex.replace(text, "")
        return stripped.split('\n')
            .map { line -> line.replace(Regex("[ \\t]{2,}"), " ").trim() }
            .filter { line -> line.isEmpty() || !isPunctuationOnlyLine(line) }
            .joinToString("\n")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun stripSpokenArtifacts(text: String): String = stripGeminiStageDirections(text)

    fun extractEndingMoodSeed(turns: List<TaggedDialogueTurn>?): String? {
        return turns?.lastOrNull { !it.style.isNullOrBlank() }?.style?.trim()?.takeIf { it.isNotEmpty() }
    }

    private suspend fun callGeminiHinglishConversion(text: String, apiKey: String): String {
        val prompt = """
            You are a phonetic and eyes-closed cinema prosody preprocessor for a multilingual TTS engine (Gemini 3.8 TTS, Edge TTS, and on-device neural voices). Convert the following text so Indian names, places, and Hindi/Urdu words are pronounced naturally while English remains untouched, AND shape immersive, scene-sticky storytelling rhythm.

            Convert into natural phonetic Devanagari (with accurate vowels, aspirations, and nuktas such as क़, ख़, ग़, ज़, फ़, ड़, ढ़):
            1. ALL Romanized Hindi/Urdu dialogue, including short 1-2 word fillers and interjections (e.g., arre, haan, yaar, chalo, bas, theek hai, acha, kya, nahi), leaving ZERO leftover Romanized Hindi.
            2. ALL Indian place names, including small towns, villages, neighborhoods, landmarks, and fictional Indian names (e.g., Mafatnagar, Koday, Bhuj, Dahisara, Mumbai, Varanasi).
            3. ALL Indian personal names and honorifics/kinship terms (e.g., Rishab, Savita, didi, mausi, bhai, kakaji, ji).
            4. ALL intentional Romanized Hindi or cultural words embedded inside English narration prose (e.g., chauk, bori, galli, dupatta, aangan, chawl, parathe, maidan).

            Eyes-closed cinema atmosphere & pacing:
            - First read the entire passage to lock the scene's active atmosphere (e.g., intimate, hushed, tense, warm, melancholic, wry, urgent, awe-struck).
            - Maintain emotional continuity across consecutive lines, turns, and paragraphs — especially on short 1-5 word replies, back-and-forth dialogue exchanges, and lines following brief narration tags — instead of resetting to a flat, neutral delivery.
            - Shape natural cinematic pacing STRICTLY through subtle punctuation rhythm (natural breath pauses via commas, soft em-dashes —, and thoughtful ellipses … at dramatic beats or turns; tighter rhythm in urgent action; unhurried weight on quiet lines).
            - NEVER add, delete, invent, or rewrite any of the author's words or facts.
            - NEVER insert bracketed stage directions [...], parenthetical acting cues (...), XML/SSML tags <...>, labels, or emojis — the text must stay 100% clean for Gemini 3.8 TTS, Edge TTS, and on-device neural engines with zero spoken artifacts.

            Keep completely UNTOUCHED:
            - Genuine English words (judge lookalikes such as "to", "mat", "bus", "main", "bar" strictly by sentence grammar and context).
            - Numbers and exact paragraph breaks (\n\n).

            Return ONLY the converted text with no explanations, outer quotes, or markdown.

            Text:
            $text
        """.trimIndent()

        val payload = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", prompt))
                        )
                    }
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.1)
                }
            )
        }

        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent")
            .header("x-goog-api-key", apiKey)
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        val bodyStr = suspendCancellableCoroutine<String> { cont ->
            val call = httpClient.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        val body = res.body?.string().orEmpty()
                        if (!res.isSuccessful) {
                            if (cont.isActive) cont.resumeWithException(IOException("HTTP ${res.code}"))
                        } else if (cont.isActive) {
                            cont.resume(body)
                        }
                    }
                }
            })
        }

        val root = JSONObject(bodyStr)
        val candidates = root.optJSONArray("candidates") ?: return text
        val first = candidates.optJSONObject(0) ?: return text
        val content = first.optJSONObject("content") ?: return text
        val parts = content.optJSONArray("parts") ?: return text
        val out = StringBuilder()
        for (i in 0 until parts.length()) {
            val partText = parts.optJSONObject(i)?.optString("text").orEmpty()
            out.append(partText)
        }
        val cleaned = stripSpokenArtifacts(out.toString())
        return cleaned.ifEmpty { text }
    }

    /**
     * Lightweight disk-cached `gemini-3.5-flash-lite` text pre-pass that tags spans strictly
     * as `PRIMARY` vs `OPPOSITE` for character-aware 2-Voice synthesis:
     * - Primary Female speaks narration + all female dialogue; OPPOSITE (Male) speaks ONLY male dialogue.
     * - Primary Male speaks narration + all male dialogue; OPPOSITE (Female) speaks ONLY female dialogue.
     * Returns null when offline/failed/unparseable so callers fall back cleanly to single-voice.
     */
    suspend fun tagDialogueSpeakersCached(
        context: Context,
        text: String,
        primaryGender: String,
        apiKeys: List<String>,
        previousChunkMoodSeed: String? = null,
        forceIndianEnglishAccent: Boolean = false,
    ): List<TaggedDialogueTurn>? {
        val cleanedInput = stripGeminiStageDirections(text)
        if (cleanedInput.isEmpty() || isPunctuationOnlyLine(cleanedInput) || apiKeys.isEmpty()) return null
        val normGender = when {
            primaryGender.equals("Female", ignoreCase = true) -> "Female"
            primaryGender.equals("Male", ignoreCase = true) -> "Male"
            else -> return null
        }

        val normalizedSeed = previousChunkMoodSeed?.trim()?.takeIf { it.isNotEmpty() }
        val moodHash = normalizedSeed?.let { sha256Hex(it.lowercase()).take(8) } ?: "none"
        val inEnTag = if (forceIndianEnglishAccent) "inEn1" else "inEn0"
        val cacheDir = File(context.filesDir, "dialogue_gender_cache").apply { mkdirs() }
        val cacheKey = sha256Hex("v3:$normGender:$inEnTag:$moodHash:$cleanedInput")
        val cacheFile = File(cacheDir, "$cacheKey.json")
        if (cacheFile.exists() && cacheFile.length() > 0L) {
            val cachedJson = runCatching { cacheFile.readText(Charsets.UTF_8) }.getOrNull()
            if (!cachedJson.isNullOrBlank()) {
                parseTaggedTurnsJson(cachedJson, seedStyle = normalizedSeed)?.let { return it }
            }
        }

        val cleanedKeys = apiKeys.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanedKeys.isEmpty()) return null
        val models = listOf("gemini-3.5-flash-lite", "gemini-3.5-flash")
        for (model in models) {
            for ((idx, key) in cleanedKeys.withIndex()) {
                try {
                    val (httpCode, rawResponse) = withContext(Dispatchers.IO) {
                        callGeminiDialogueTagging(
                            text = cleanedInput,
                            primaryGender = normGender,
                            apiKey = key,
                            model = model,
                            previousChunkMoodSeed = normalizedSeed,
                            forceIndianEnglishAccent = forceIndianEnglishAccent,
                        )
                    }
                    if (httpCode !in 200..299) {
                        com.wxn.reader.data.source.local.PerfColorTelemetry.recordGeminiCall(
                            model = model,
                            keySlot = idx + 1,
                            httpCode = httpCode,
                            twoVoiceState = "prepass_err",
                        )
                        continue
                    }
                    val parsed = parseTaggedTurnsJson(rawResponse, seedStyle = normalizedSeed)
                    if (parsed != null) {
                        val hasBoth = parsed.any { it.useOppositeVoice } && parsed.any { !it.useOppositeVoice }
                        com.wxn.reader.data.source.local.PerfColorTelemetry.recordGeminiCall(
                            model = model,
                            keySlot = idx + 1,
                            httpCode = httpCode,
                            twoVoiceState = if (hasBoth) "prepass_2v" else "prepass_1v",
                        )
                        runCatching { cacheFile.writeText(rawResponse, Charsets.UTF_8) }
                        return parsed
                    }
                    com.wxn.reader.data.source.local.PerfColorTelemetry.recordGeminiCall(
                        model = model,
                        keySlot = idx + 1,
                        httpCode = httpCode,
                        twoVoiceState = "prepass_bad_json",
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    val code = Regex("HTTP\\s+(\\d{3})").find(t.message.orEmpty())
                        ?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                    com.wxn.reader.data.source.local.PerfColorTelemetry.recordGeminiCall(
                        model = model,
                        keySlot = idx + 1,
                        httpCode = code,
                        twoVoiceState = "prepass_miss",
                    )
                    Logger.w("TtsTextPreprocessor: dialogue pre-pass $model key#${idx + 1} failed (${t.message})")
                }
            }
        }
        return null
    }

    private suspend fun callGeminiDialogueTagging(
        text: String,
        primaryGender: String,
        apiKey: String,
        model: String,
        previousChunkMoodSeed: String? = null,
        forceIndianEnglishAccent: Boolean = false,
    ): Pair<Int, String> {
        val oppositeGender = if (primaryGender == "Female") "Male" else "Female"
        val moodSeedInstruction = if (!previousChunkMoodSeed.isNullOrBlank()) {
            """
            6. Previous chunk ending mood seed: "$previousChunkMoodSeed". If this chunk continues the same scene seamlessly, inherit and carry that exact atmosphere and vocal intensity on Turn 1 instead of resetting to neutral — shift ONLY when the prose clearly changes scene or mood.
            """.trimIndent()
        } else {
            "6. First read the whole passage to lock the scene's active atmosphere (intimate, hushed, tense, warm, melancholic, wry, urgent, awe-struck) on Turn 1 and carry it across consecutive turns until the scene clearly shifts."
        }
        val styleLengthGuidance = if (forceIndianEnglishAccent) {
            "4-6 words max (an urban Indian English accent anchor is applied downstream)"
        } else {
            "6-12 words max"
        }
        val prompt = """
            Split the following book text into sequential turns for immersive, eyes-closed cinema 2-voice narration with grounded acting direction.
            The PRIMARY voice is $primaryGender. The OPPOSITE voice is $oppositeGender.

            Strict rules:
            1. PRIMARY speaks ALL narration, thoughts, descriptions, AND ALL dialogue spoken by $primaryGender characters.
            2. OPPOSITE speaks ONLY quoted/spoken dialogue clearly attributed to a $oppositeGender character.
            3. If a line's speaker gender is unknown or ambiguous, tag it PRIMARY. Never guess-flip gender.
            4. Keep every spoken word, script, fact, and natural vocalization ("Haaah... ruk...", "Tch.", "Uff...") faithful — NEVER add, delete, invent, or rewrite the author's words or facts.
               - Shape natural cinematic pacing strictly through subtle punctuation rhythm (natural breath pauses via commas, soft em-dashes —, and ellipses … at dramatic beats or turns; tighter rhythm in urgent action; unhurried weight on quiet lines).
               - NEVER insert stage-direction brackets [...], parentheses (...), or SSML/XML tags <...> in "text", and skip any punctuation-only standalone lines (like "..." or "---").
            5. Include a non-empty, grounded cinematic "style" cue on EVERY turn:
               - Read the whole passage first to lock the scene's atmosphere (intimate, hushed, tense, warm, melancholic, wry, urgent, awe-struck).
               - Short 1-5 word character replies ("Ruk...", "Kya hua?", "Nahi.") MUST NEVER leave "style" blank or drop back to casual/neutral during rapid back-and-forth dialogue — carry the active sticky scene mood.
               - Step gradual mid-scene intensity shifts (e.g., quiet guarded -> tight urgent -> low breathless) smoothly turn-by-turn inside the chunk.
               - Keep every "style" grounded, restrained, and concise ($styleLengthGuidance) — e.g., "quiet, intimate, unhurried breath", "low, tense, guarded", "warm, wry, gentle cadence" — never over-theatrical or melodramatic, so voice timbre stays warm and natural.
               - Brief narrator pacing cues (e.g., "hushed, measured slight beat before speaking") may be used sparingly on tense beats for ~0.5s-1.2s breathing room.
            $moodSeedInstruction
            7. Return ONLY a valid JSON array with no markdown fences or commentary, e.g.:
            [{"speaker":"PRIMARY","text":"...","style":"quiet, intimate, unhurried breath"},{"speaker":"OPPOSITE","text":"...","style":"low, tense, guarded"}]

            Text:
            $text
        """.trimIndent()

        val payload = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                    }
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.0)
                    put("responseMimeType", "application/json")
                }
            )
        }

        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
            .header("x-goog-api-key", apiKey)
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        val (httpCode, bodyStr) = suspendCancellableCoroutine<Pair<Int, String>> { cont ->
            val call = httpClient.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        val body = res.body?.string().orEmpty()
                        if (cont.isActive) {
                            cont.resume(res.code to body)
                        }
                    }
                }
            })
        }

        if (httpCode !in 200..299) return httpCode to ""
        val root = JSONObject(bodyStr)
        val parts = root.optJSONArray("candidates")
            ?.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?: return httpCode to ""
        val out = StringBuilder()
        for (i in 0 until parts.length()) {
            out.append(parts.optJSONObject(i)?.optString("text").orEmpty())
        }
        return httpCode to out.toString()
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
    }

    internal fun parseTaggedTurnsJson(
        raw: String,
        seedStyle: String? = null,
    ): List<TaggedDialogueTurn>? {
        return runCatching {
            val arr = JSONArray(raw.trim())
            if (arr.length() == 0) return@runCatching null
            val merged = ArrayList<TaggedDialogueTurn>(arr.length())
            var activeMood = seedStyle?.trim()?.takeIf { it.isNotEmpty() }
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val text = stripGeminiStageDirections(obj.optString("text", ""))
                if (text.isEmpty() || isPunctuationOnlyLine(text)) continue
                val spk = obj.optString("speaker", "PRIMARY").trim().uppercase()
                val isOpposite = spk == "OPPOSITE"
                val rawStyle = obj.optString("style", "").trim().takeIf { it.isNotEmpty() }
                // Carry forward active sticky scene mood on blank/short replies.
                val resolvedStyle = rawStyle ?: activeMood
                if (resolvedStyle != null) {
                    activeMood = resolvedStyle
                }
                val prev = merged.lastOrNull()
                if (prev != null &&
                    prev.useOppositeVoice == isOpposite &&
                    prev.style.equals(resolvedStyle, ignoreCase = true)
                ) {
                    merged[merged.lastIndex] = prev.copy(text = "${prev.text} $text".trim())
                } else {
                    merged.add(
                        TaggedDialogueTurn(
                            text = text,
                            useOppositeVoice = isOpposite,
                            style = resolvedStyle,
                        )
                    )
                }
            }
            merged.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    private fun sha256Hex(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
