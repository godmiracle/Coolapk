package com.godmiracle.coolapk.ui.topic

enum class TopicSort(
    val label: String,
    val listType: String?
) {
    DEFAULT("默认", null),
    LATEST("最新", "dateline_desc"),
    HOT("热度", "rank_score");

    companion object {
        fun fromPreference(value: String?): TopicSort =
            entries.firstOrNull { it.name == value } ?: LATEST

        fun fromLabel(label: String): TopicSort? = when (label) {
            "默认", "最近回复" -> DEFAULT
            "最新", "最新发布" -> LATEST
            "热度", "热度排序", "热门动态" -> HOT
            else -> null
        }
    }
}

// 只选择页面真实提供的排序栏目；没有对应选项时保留原栏目，不制造空页。
internal object TopicReadingSelection {
    fun isDiscussion(title: String): Boolean = title.trim() == "讨论"

    fun selectedIndex(titles: List<String>, original: Int?, preferred: TopicSort): Int? {
        if (titles.isEmpty()) return null
        val fallback = original?.takeIf { it in titles.indices } ?: 0
        if (preferred == TopicSort.DEFAULT) return fallback
        val matching = titles.indexOfFirst {
            !isDiscussion(it) && TopicSort.fromLabel(it.trim()) == preferred
        }
        if (matching >= 0) return matching
        val discussion = titles.indexOfFirst(::isDiscussion)
        return if (discussion >= 0) discussion else fallback
    }
}
