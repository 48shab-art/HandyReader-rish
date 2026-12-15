package com.wxn.reader.util.tts

data class GeminiModelOption(
    val id: String,
    val label: String,
    val description: String,
)

data class GeminiVoiceOption(
    val id: String,
    val displayName: String,
    val styleHint: String,
)

data class EdgeVoiceOption(
    val shortName: String,
    val displayName: String,
    val locale: String,
    val regionLabel: String,
    val gender: String,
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
        GeminiVoiceOption("Zephyr", "Zephyr", "Bright & clear"),
        GeminiVoiceOption("Puck", "Puck", "Upbeat & expressive"),
        GeminiVoiceOption("Charon", "Charon", "Calm & informative"),
        GeminiVoiceOption("Kore", "Kore", "Warm & steady"),
        GeminiVoiceOption("Fenrir", "Fenrir", "Deep & excitable"),
        GeminiVoiceOption("Leda", "Leda", "Soft & youthful"),
        GeminiVoiceOption("Orus", "Orus", "Firm & composed"),
        GeminiVoiceOption("Aoede", "Aoede", "Breezy & natural"),
        GeminiVoiceOption("Callirrhoe", "Callirrhoe", "Smooth & easy-going"),
        GeminiVoiceOption("Autonoe", "Autonoe", "Bright & articulate"),
        GeminiVoiceOption("Enceladus", "Enceladus", "Breathy & gentle"),
        GeminiVoiceOption("Iapetus", "Iapetus", "Clear & grounded"),
        GeminiVoiceOption("Umbriel", "Umbriel", "Relaxed & easy-going"),
        GeminiVoiceOption("Algieba", "Algieba", "Smooth & resonant"),
        GeminiVoiceOption("Despina", "Despina", "Smooth & warm"),
        GeminiVoiceOption("Erinome", "Erinome", "Clear & crisp"),
        GeminiVoiceOption("Algenib", "Algenib", "Gravelly & rich"),
        GeminiVoiceOption("Rasalgethi", "Rasalgethi", "Informative & poised"),
        GeminiVoiceOption("Laomedeia", "Laomedeia", "Upbeat & lively"),
        GeminiVoiceOption("Achernar", "Achernar", "Soft & gentle"),
        GeminiVoiceOption("Alnilam", "Alnilam", "Firm & steady"),
        GeminiVoiceOption("Schedar", "Schedar", "Even & balanced"),
        GeminiVoiceOption("Gacrux", "Gacrux", "Mature & authoritative"),
        GeminiVoiceOption("Pulcherrima", "Pulcherrima", "Forward & engaging"),
        GeminiVoiceOption("Achird", "Achird", "Friendly & approachable"),
        GeminiVoiceOption("Zubenelgenubi", "Zubenelgenubi", "Casual & conversational"),
        GeminiVoiceOption("Vindemiatrix", "Vindemiatrix", "Gentle & thoughtful"),
        GeminiVoiceOption("Sadachbia", "Sadachbia", "Lively & bright"),
        GeminiVoiceOption("Sadaltager", "Sadaltager", "Knowledgeable & calm"),
        GeminiVoiceOption("Sulafat", "Sulafat", "Warm & narrative"),
    )

    val edgeVoices: List<EdgeVoiceOption> = listOf(
        EdgeVoiceOption("en-US-AriaNeural", "Aria", "en-US", "English (US)", "Female"),
        EdgeVoiceOption("en-US-GuyNeural", "Guy", "en-US", "English (US)", "Male"),
        EdgeVoiceOption("en-US-JennyNeural", "Jenny", "en-US", "English (US)", "Female"),
        EdgeVoiceOption("en-US-AndrewMultilingualNeural", "Andrew", "en-US", "English (US)", "Male"),
        EdgeVoiceOption("en-US-AvaMultilingualNeural", "Ava", "en-US", "English (US)", "Female"),
        EdgeVoiceOption("en-GB-SoniaNeural", "Sonia", "en-GB", "English (UK)", "Female"),
        EdgeVoiceOption("en-GB-RyanNeural", "Ryan", "en-GB", "English (UK)", "Male"),
        EdgeVoiceOption("en-IN-NeerjaNeural", "Neerja", "en-IN", "English (India)", "Female"),
        EdgeVoiceOption("en-IN-PrabhatNeural", "Prabhat", "en-IN", "English (India)", "Male"),
        EdgeVoiceOption("hi-IN-SwaraNeural", "Swara", "hi-IN", "Hindi (India)", "Female"),
        EdgeVoiceOption("hi-IN-MadhurNeural", "Madhur", "hi-IN", "Hindi (India)", "Male"),
        EdgeVoiceOption("en-AU-NatashaNeural", "Natasha", "en-AU", "English (AU)", "Female"),
        EdgeVoiceOption("en-AU-WilliamNeural", "William", "en-AU", "English (AU)", "Male"),
    )

    fun edgeVoicesByLanguage(): Map<String, List<EdgeVoiceOption>> {
        return edgeVoices.groupBy { it.regionLabel }
    }

    fun findEdgeVoice(shortName: String?): EdgeVoiceOption {
        return edgeVoices.find { it.shortName == shortName } ?: edgeVoices.first()
    }

    fun findGeminiVoice(voiceId: String?): GeminiVoiceOption {
        return geminiVoices.find { it.id == voiceId } ?: geminiVoices.first()
    }
}
