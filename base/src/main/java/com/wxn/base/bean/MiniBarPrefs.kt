package com.wxn.base.bean

enum class MiniBarThumbnailShape {
    CLOVER_4_LEAF,
    COOKIE,
    SOFT_BURST,
    SUNNY,
    CIRCLE;

    companion object {
        fun fromString(value: String?): MiniBarThumbnailShape {
            return entries.find { it.name == value } ?: CLOVER_4_LEAF
        }
    }
}

enum class NowPlayingSheetDefaultMode {
    COVER,
    FADED_TEXT,
    REMEMBER_LAST;

    companion object {
        fun fromString(value: String?): NowPlayingSheetDefaultMode {
            return entries.find { it.name == value } ?: COVER
        }
    }
}
