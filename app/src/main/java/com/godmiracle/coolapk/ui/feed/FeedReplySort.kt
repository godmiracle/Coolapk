package com.godmiracle.coolapk.ui.feed

enum class FeedReplySort(val listType: String) {
    DEFAULT("lastupdate_desc"),
    LATEST("dateline_desc"),
    HOT("popular"),
    AUTHOR("");

    val authorOnly: Int get() = if (this == AUTHOR) 1 else 0

    companion object {
        fun fromPreference(value: String?): FeedReplySort =
            entries.firstOrNull { it.name == value } ?: LATEST

        fun fromListType(value: String): FeedReplySort? =
            entries.firstOrNull { it.listType == value }
    }
}
