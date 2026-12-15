package com.wxn.base.bean

enum class TtsHighlightStyle {
    EXPRESSIVE_TYPE,
    FOCUS_DIMMING,
    SOFT_TONAL_PILL,
    LEFT_ACCENT_BAR;

    companion object {
        fun fromString(value: String?): TtsHighlightStyle {
            return entries.find { it.name == value } ?: EXPRESSIVE_TYPE
        }
    }
}
