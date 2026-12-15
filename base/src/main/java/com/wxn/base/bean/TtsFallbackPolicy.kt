package com.wxn.base.bean

enum class TtsFallbackPolicy {
    STRICT_LOCK,
    AUTO_SWITCH_EDGE,
    OFFLINE_SYSTEM_ONLY;

    companion object {
        fun fromString(value: String?): TtsFallbackPolicy {
            return entries.find { it.name == value } ?: AUTO_SWITCH_EDGE
        }
    }
}
