package com.wxn.base.bean

enum class TTSEngineType(val engineCode: Int) {

    GEMINI(2),            // Primary: Gemini 3.8 TTS (v1beta REST)
    EDGE_TTS(3),          // Free Online Backup: Microsoft Edge Neural TTS
    SYSTEM(0),            // Offline Fallback: Android System TTS
    OFFLINE_NEURAL_AI(1); // Legacy Offline Neural AI TTS (sherpa-onnx)

    companion object {
        val selectableEngines: List<TTSEngineType> = listOf(GEMINI, EDGE_TTS, OFFLINE_NEURAL_AI, SYSTEM)

        fun fromString(value: String?): TTSEngineType {
            return entries.find { it.name == value } ?: EDGE_TTS
        }

        fun fromCode(code: Int): TTSEngineType {
            return entries.find { it.engineCode == code } ?: SYSTEM
        }
    }
}