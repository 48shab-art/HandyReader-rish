package com.wxn.reader.util.tts

import com.wxn.bookread.data.model.preference.TtsPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class GeminiModelOption(
    val id: String,
    val label: String,
    val description: String,
)

data class GeminiVoiceOption(
    val id: String,
    val displayName: String,
    val styleHint: String,
    val languageCode: String = "en-US",
    val gender: String = "Neutral",
)

data class EdgeVoiceOption(
    val shortName: String,
    val displayName: String,
    val locale: String,
    val regionLabel: String,
    val gender: String,
)

data class HindiDialogueVoiceOption(
    val id: String,
    val label: String,
    val subtitle: String,
    val isEdgeVoice: Boolean,
)

object TtsVoiceCatalog {

    val geminiModels: List<GeminiModelOption> = listOf(
        GeminiModelOption(
            id = "gemini-3.8-flash-tts",
            label = "Gemini 3.8 Flash",
            description = "Rich studio-grade expressive narration",
        ),
        GeminiModelOption(
            id = "gemini-3.8-flash-lite-tts",
            label = "Gemini 3.8 Flash Lite",
            description = "Faster & more economical synthesis",
        ),
    )

    val geminiVoices: List<GeminiVoiceOption> = listOf(
        GeminiVoiceOption("Zephyr", "Zephyr", "Bright & clear", gender = "Female"),
        GeminiVoiceOption("Puck", "Puck", "Upbeat & expressive", gender = "Male"),
        GeminiVoiceOption("Charon", "Charon", "Calm & informative", gender = "Male"),
        GeminiVoiceOption("Kore", "Kore", "Warm & steady", gender = "Female"),
        GeminiVoiceOption("Fenrir", "Fenrir", "Deep & excitable", gender = "Male"),
        GeminiVoiceOption("Leda", "Leda", "Soft & youthful", gender = "Female"),
        GeminiVoiceOption("Orus", "Orus", "Firm & composed", gender = "Male"),
        GeminiVoiceOption("Aoede", "Aoede", "Breezy & natural", gender = "Female"),
        GeminiVoiceOption("Callirrhoe", "Callirrhoe", "Smooth & easy-going", gender = "Female"),
        GeminiVoiceOption("Autonoe", "Autonoe", "Bright & articulate", gender = "Female"),
        GeminiVoiceOption("Enceladus", "Enceladus", "Breathy & gentle", gender = "Male"),
        GeminiVoiceOption("Iapetus", "Iapetus", "Clear & grounded", gender = "Male"),
        GeminiVoiceOption("Umbriel", "Umbriel", "Relaxed & easy-going", gender = "Male"),
        GeminiVoiceOption("Algieba", "Algieba", "Smooth & resonant", gender = "Male"),
        GeminiVoiceOption("Despina", "Despina", "Smooth & warm", gender = "Female"),
        GeminiVoiceOption("Erinome", "Erinome", "Clear & crisp", gender = "Female"),
        GeminiVoiceOption("Algenib", "Algenib", "Gravelly & rich", gender = "Male"),
        GeminiVoiceOption("Rasalgethi", "Rasalgethi", "Informative & poised", gender = "Male"),
        GeminiVoiceOption("Laomedeia", "Laomedeia", "Upbeat & lively", gender = "Female"),
        GeminiVoiceOption("Achernar", "Achernar", "Soft & gentle", gender = "Female"),
        GeminiVoiceOption("Alnilam", "Alnilam", "Firm & steady", gender = "Male"),
        GeminiVoiceOption("Schedar", "Schedar", "Even & balanced", gender = "Male"),
        GeminiVoiceOption("Gacrux", "Gacrux", "Mature & authoritative", gender = "Female"),
        GeminiVoiceOption("Pulcherrima", "Pulcherrima", "Forward & engaging", gender = "Female"),
        GeminiVoiceOption("Achird", "Achird", "Friendly & approachable", gender = "Male"),
        GeminiVoiceOption("Zubenelgenubi", "Zubenelgenubi", "Casual & conversational", gender = "Male"),
        GeminiVoiceOption("Vindemiatrix", "Vindemiatrix", "Gentle & thoughtful", gender = "Female"),
        GeminiVoiceOption("Sadachbia", "Sadachbia", "Lively & bright", gender = "Male"),
        GeminiVoiceOption("Sadaltager", "Sadaltager", "Knowledgeable & calm", gender = "Male"),
        GeminiVoiceOption("Sulafat", "Sulafat", "Warm & narrative", gender = "Female"),
    )

    private val _regionalGeminiVoices = MutableStateFlow<List<GeminiVoiceOption>>(emptyList())
    val regionalGeminiVoicesFlow: StateFlow<List<GeminiVoiceOption>> = _regionalGeminiVoices.asStateFlow()

    @Volatile
    private var lastFetchedApiKeyHash: Int = 0

    suspend fun refreshAvailableGeminiVoices(apiKey: String, force: Boolean = false): List<GeminiVoiceOption> {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) {
            _regionalGeminiVoices.value = emptyList()
            lastFetchedApiKeyHash = 0
            return geminiVoices
        }
        val hash = trimmed.hashCode()
        if (!force && lastFetchedApiKeyHash == hash && _regionalGeminiVoices.value.isNotEmpty()) {
            return allGeminiVoices()
        }
        val fetched = GeminiTtsClient.fetchAvailableVoices(trimmed)
        val prebuiltIds = geminiVoices.mapTo(HashSet()) { it.id.lowercase() }
        val indianAndExtra = fetched
            .filter { voice ->
                val lang = voice.languageCode.lowercase()
                val isIndian = lang == "en-in" || lang == "hi-in" ||
                    voice.id.contains("-IN-", ignoreCase = true)
                isIndian && voice.id.lowercase() !in prebuiltIds
            }
            .distinctBy { it.id }
        _regionalGeminiVoices.value = indianAndExtra
        lastFetchedApiKeyHash = hash
        return allGeminiVoices()
    }

    fun allGeminiVoices(): List<GeminiVoiceOption> {
        val regional = _regionalGeminiVoices.value
        return if (regional.isEmpty()) geminiVoices else geminiVoices + regional
    }

    val edgeVoices: List<EdgeVoiceOption> = listOf(
        EdgeVoiceOption("en-US-AriaNeural", "Aria", "en-US", "English (US)", "Female"),
        EdgeVoiceOption("en-US-GuyNeural", "Guy", "en-US", "English (US)", "Male"),
        EdgeVoiceOption("en-US-JennyNeural", "Jenny", "en-US", "English (US)", "Female"),
        EdgeVoiceOption("en-US-AndrewMultilingualNeural", "Andrew", "en-US", "English (US)", "Male"),
        EdgeVoiceOption("en-US-AvaMultilingualNeural", "Ava", "en-US", "English (US)", "Female"),
        EdgeVoiceOption("en-US-BrianMultilingualNeural", "Brian", "en-US", "English (US)", "Male"),
        EdgeVoiceOption("en-US-EmmaMultilingualNeural", "Emma", "en-US", "English (US)", "Female"),
        EdgeVoiceOption("en-GB-SoniaNeural", "Sonia", "en-GB", "English (UK)", "Female"),
        EdgeVoiceOption("en-GB-RyanNeural", "Ryan", "en-GB", "English (UK)", "Male"),
        EdgeVoiceOption("en-IN-NeerjaNeural", "Neerja", "en-IN", "English (India)", "Female"),
        EdgeVoiceOption("en-IN-PrabhatNeural", "Prabhat", "en-IN", "English (India)", "Male"),
        EdgeVoiceOption("hi-IN-SwaraNeural", "Swara", "hi-IN", "Hindi (India)", "Female"),
        EdgeVoiceOption("hi-IN-MadhurNeural", "Madhur", "hi-IN", "Hindi (India)", "Male"),
        EdgeVoiceOption("en-AU-NatashaNeural", "Natasha", "en-AU", "English (AU)", "Female"),
        EdgeVoiceOption("en-AU-WilliamNeural", "William", "en-AU", "English (AU)", "Male"),
    )

    fun hindiDialogueVoices(dynamicGeminiVoices: List<GeminiVoiceOption> = _regionalGeminiVoices.value): List<HindiDialogueVoiceOption> {
        val builtInIndianEdge = listOf(
            HindiDialogueVoiceOption(
                id = "hi-IN-SwaraNeural",
                label = "Swara (Edge Hindi)",
                subtitle = "Natural Hindi & Hinglish · Female",
                isEdgeVoice = true,
            ),
            HindiDialogueVoiceOption(
                id = "hi-IN-MadhurNeural",
                label = "Madhur (Edge Hindi)",
                subtitle = "Warm Hindi & Hinglish · Male",
                isEdgeVoice = true,
            ),
            HindiDialogueVoiceOption(
                id = "en-IN-NeerjaNeural",
                label = "Neerja (Edge India)",
                subtitle = "Indian English & Hinglish · Female",
                isEdgeVoice = true,
            ),
            HindiDialogueVoiceOption(
                id = "en-IN-PrabhatNeural",
                label = "Prabhat (Edge India)",
                subtitle = "Indian English & Hinglish · Male",
                isEdgeVoice = true,
            ),
        )
        val indianGemini = dynamicGeminiVoices.map { voice ->
            HindiDialogueVoiceOption(
                id = voice.id,
                label = "${voice.displayName} (Gemini ${voice.languageCode})",
                subtitle = voice.styleHint,
                isEdgeVoice = false,
            )
        }
        return builtInIndianEdge + indianGemini
    }

    fun isEdgeVoiceId(voiceId: String): Boolean {
        return edgeVoices.any { it.shortName == voiceId } || voiceId.endsWith("Neural")
    }

    fun edgeVoicesByLanguage(): Map<String, List<EdgeVoiceOption>> {
        return edgeVoices.groupBy { it.regionLabel }
    }

    fun findEdgeVoice(shortName: String?): EdgeVoiceOption {
        return edgeVoices.find { it.shortName == shortName } ?: edgeVoices.first()
    }

    fun findGeminiVoice(voiceId: String?): GeminiVoiceOption {
        return geminiVoices.find { it.id == voiceId }
            ?: _regionalGeminiVoices.value.find { it.id == voiceId }
            ?: geminiVoices.first()
    }

    fun contrastingGeminiVoice(primaryVoiceId: String): String {
        val primaryGender = findGeminiVoice(primaryVoiceId).gender
        val candidate = if (primaryGender.equals("Female", ignoreCase = true)) {
            "Charon"
        } else {
            "Sulafat"
        }
        return if (!candidate.equals(primaryVoiceId, ignoreCase = true)) {
            candidate
        } else if (candidate == "Charon") {
            "Puck"
        } else {
            "Kore"
        }
    }

    fun resolveSecondaryGeminiVoice(
        primaryVoiceId: String,
        configuredSecondary: String?,
    ): String {
        val trimmed = configuredSecondary?.trim().orEmpty()
        if (trimmed.isNotEmpty() &&
            !isEdgeVoiceId(trimmed) &&
            !trimmed.equals(primaryVoiceId, ignoreCase = true)
        ) {
            return trimmed
        }
        return contrastingGeminiVoice(primaryVoiceId)
    }

    fun contrastingEdgeVoice(primaryShortName: String): EdgeVoiceOption {
        val pairedShortName = when (primaryShortName) {
            "en-US-AvaMultilingualNeural" -> "en-US-AndrewMultilingualNeural"
            "en-US-AndrewMultilingualNeural" -> "en-US-AvaMultilingualNeural"
            "en-US-EmmaMultilingualNeural" -> "en-US-BrianMultilingualNeural"
            "en-US-BrianMultilingualNeural" -> "en-US-EmmaMultilingualNeural"
            "en-US-AriaNeural", "en-US-JennyNeural" -> "en-US-GuyNeural"
            "en-US-GuyNeural" -> "en-US-AriaNeural"
            "en-GB-SoniaNeural" -> "en-GB-RyanNeural"
            "en-GB-RyanNeural" -> "en-GB-SoniaNeural"
            "en-IN-NeerjaNeural" -> "en-IN-PrabhatNeural"
            "en-IN-PrabhatNeural" -> "en-IN-NeerjaNeural"
            "hi-IN-SwaraNeural" -> "hi-IN-MadhurNeural"
            "hi-IN-MadhurNeural" -> "hi-IN-SwaraNeural"
            "en-AU-NatashaNeural" -> "en-AU-WilliamNeural"
            "en-AU-WilliamNeural" -> "en-AU-NatashaNeural"
            else -> null
        }
        if (pairedShortName != null) {
            return findEdgeVoice(pairedShortName)
        }
        val primary = findEdgeVoice(primaryShortName)
        val sameLocaleOpposite = edgeVoices.firstOrNull {
            it.locale.equals(primary.locale, ignoreCase = true) &&
                !it.gender.equals(primary.gender, ignoreCase = true) &&
                it.shortName != primary.shortName
        }
        if (sameLocaleOpposite != null) return sameLocaleOpposite
        return edgeVoices.firstOrNull {
            !it.gender.equals(primary.gender, ignoreCase = true) &&
                it.shortName != primary.shortName
        } ?: findEdgeVoice("en-US-AndrewMultilingualNeural")
    }

    fun resolveSecondaryEdgeVoice(
        primaryShortName: String,
        configuredSecondary: String?,
    ): EdgeVoiceOption {
        val trimmed = configuredSecondary?.trim().orEmpty()
        val isUnconfiguredDefault = trimmed.isEmpty() ||
            (trimmed == TtsPreferences.DEFAULT_HINDI_VOICE &&
                !primaryShortName.equals("hi-IN-MadhurNeural", ignoreCase = true))
        if (!isUnconfiguredDefault &&
            isEdgeVoiceId(trimmed) &&
            !trimmed.equals(primaryShortName, ignoreCase = true)
        ) {
            return findEdgeVoice(trimmed)
        }
        return contrastingEdgeVoice(primaryShortName)
    }

    fun sampleLineForGeminiVoice(voice: GeminiVoiceOption): String {
        if (voice.languageCode.equals("hi-IN", ignoreCase = true)) {
            return "नमस्ते, मैं ${voice.displayName} हूँ। आइए, आपकी किताब की अगली पंक्ति से पढ़ना शुरू करते हैं।"
        }
        if (voice.languageCode.equals("en-IN", ignoreCase = true)) {
            return "Hello, I'm ${voice.displayName}. Rain tapped softly on the veranda as the train pulled into the station."
        }
        return when (voice.id) {
            "Zephyr" -> "Hi, I'm Zephyr! Crisp morning sunlight spilled across the deck as the harbor bell rang."
            "Puck" -> "Hey there, I'm Puck! You won't believe what popped out from behind the velvet curtain!"
            "Charon" -> "I'm Charon. Take a slow breath; every detail in these pages fits together with quiet precision."
            "Kore" -> "Hello, I'm Kore. Settle in beside the lamp, and let this chapter unfold at an unhurried pace."
            "Fenrir" -> "I am Fenrir! Thunder cracked across the ridge as the gates slammed open in the storm!"
            "Leda" -> "Hi, I'm Leda. Firefly lanterns drifted gently over the clover field at dusk."
            "Orus" -> "This is Orus speaking. The council's decision stood firm against every objection in the hall."
            "Aoede" -> "I'm Aoede. Wind brushed the tall grass while laughter echoed down the coastal trail."
            "Callirrhoe" -> "Hey, I'm Callirrhoe. Nothing beats reading slowly by the window while tea cools nearby."
            "Autonoe" -> "I'm Autonoe. Notice how cleanly every clue falls into place before the final turn."
            "Enceladus" -> "I'm Enceladus. Keep your voice low; shadows are listening along the stone corridor."
            "Iapetus" -> "I'm Iapetus. Clear mountains rose ahead, steady and unchanged since ancient times."
            "Umbriel" -> "I'm Umbriel. Lean back and take it easy—we still have half the night and a good book."
            "Algieba" -> "I'm Algieba. Silk strings hummed through the concert hall long after the applause faded."
            "Despina" -> "Hello, I'm Despina. Warm amber light wrapped the study as the clock chimed seven."
            "Erinome" -> "I'm Erinome. Every word rings clean and sharp, just like winter air over glass."
            "Algenib" -> "I'm Algenib. Gravel crunched beneath his boots as the old detective lit a match."
            "Rasalgethi" -> "I'm Rasalgethi. Historians trace the turning point to one overlooked letter in the archive."
            "Laomedeia" -> "Hi, I'm Laomedeia! Pack your bags—adventure rarely announces itself twice!"
            "Achernar" -> "I'm Achernar. Soft snowfall quieted every street until only our footsteps remained."
            "Alnilam" -> "I'm Alnilam. Hold the line steady; we navigate straight through the narrow channel."
            "Schedar" -> "I'm Schedar. Balanced judgment comes from hearing both sides of the chronicle."
            "Gacrux" -> "I am Gacrux. Decades of memory weigh heavy inside that locked oak cabinet."
            "Pulcherrima" -> "Hello, I'm Pulcherrima! Lean closer—the next chapter changes everything you assumed."
            "Achird" -> "Hey friend, I'm Achird. Grab a chair and let's dive right back into where we paused."
            "Zubenelgenubi" -> "I'm Zubenelgenubi. Just chatting along through the story, relaxed as a Sunday walk."
            "Vindemiatrix" -> "I'm Vindemiatrix. Consider what lingered unspoken between them across the table."
            "Sadachbia" -> "Hello, I'm Sadachbia! Dawn broke in bright gold above the rooftops of the old city!"
            "Sadaltager" -> "I'm Sadaltager. Calm curiosity reveals patterns hidden beneath the surface."
            "Sulafat" -> "I'm Sulafat. Page after page glows warmly when a story is told with heart."
            else -> "Hello, I'm ${voice.displayName}, ready to narrate your next chapter."
        }
    }

    fun isMultilingualEdgeVoice(voiceShortName: String): Boolean {
        return voiceShortName.contains("MultilingualNeural", ignoreCase = true)
    }

    fun isNonMultilingualEnglishEdgeVoice(voiceShortName: String): Boolean {
        val opt = findEdgeVoice(voiceShortName)
        val isEnglish = opt.locale.startsWith("en-", ignoreCase = true) ||
            voiceShortName.startsWith("en-", ignoreCase = true)
        return isEnglish && !isMultilingualEdgeVoice(voiceShortName)
    }

    fun sampleLineForEdgeVoice(voice: EdgeVoiceOption): String {
        return when (voice.shortName) {
            "hi-IN-SwaraNeural" -> "नमस्ते, मैं स्वरा हूँ। रात की खामोशी में पुरानी किताब के पन्ने बोलने लगे।"
            "hi-IN-MadhurNeural" -> "नमस्ते, मैं मधुर हूँ। बारिश की बूंदों के बीच हमारी कहानी आगे बढ़ती है।"
            "en-IN-NeerjaNeural" -> "Hi, I'm Neerja. Monsoon clouds gathered over the balcony while tea brewed inside."
            "en-IN-PrabhatNeural" -> "Hello, I'm Prabhat. The express train glided past misty hills at first light."
            "en-GB-SoniaNeural" -> "Good evening, I'm Sonia. Fog curled beside the Thames as the cab pulled away."
            "en-GB-RyanNeural" -> "Hello, I'm Ryan. Footsteps echoed across the cobbled courtyard outside the college."
            "en-AU-NatashaNeural" -> "G'day, I'm Natasha. Warm coastal breezes swept across the sandstone cliffs."
            "en-AU-WilliamNeural" -> "Hello, I'm William. The outback horizon glowed amber under an endless sky."
            else -> "Hello, I'm ${voice.displayName}. Turn the page whenever you are ready to listen."
        }
    }
}