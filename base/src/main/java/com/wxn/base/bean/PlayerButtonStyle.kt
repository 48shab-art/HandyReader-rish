package com.wxn.base.bean

enum class PlayerButtonStyle {
    CLASSIC_CENTERED,
    EXPRESSIVE_ASYMMETRIC;

    companion object {
        fun fromString(value: String?): PlayerButtonStyle {
            return entries.find { it.name == value } ?: CLASSIC_CENTERED
        }
    }
}
