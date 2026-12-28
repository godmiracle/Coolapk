package com.godmiracle.coolapk.ui.topic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TopicReadingSelectionTest {
    @Test fun preferenceDefaultsToLatestAndStableValuesRoundTrip() {
        for (value in listOf(null, "", "bad")) {
            assertEquals(TopicSort.LATEST, TopicSort.fromPreference(value))
        }
        for (sort in TopicSort.entries) {
            assertEquals(sort, TopicSort.fromPreference(sort.name))
        }
    }

    @Test fun choosesActualLatestOrHotTabInsteadOfProductOverview() {
        val tabs = listOf("参数", "最近回复", "最新发布", "热门动态", "点评")
        assertEquals(2, TopicReadingSelection.selectedIndex(tabs, 1, TopicSort.LATEST))
        assertEquals(3, TopicReadingSelection.selectedIndex(tabs, 1, TopicSort.HOT))
        assertEquals(1, TopicReadingSelection.selectedIndex(tabs, 1, TopicSort.DEFAULT))
    }

    @Test fun compatibilityDiscussionTabAndUnknownMetadata() {
        val tabs = listOf("参数", "讨论", "样张")
        assertEquals(1, TopicReadingSelection.selectedIndex(tabs, 0, TopicSort.LATEST))
        assertEquals(1, TopicReadingSelection.selectedIndex(tabs, 2, TopicSort.HOT))
        // 未返回可用讨论栏目，保持真实默认，不造一个未知入口。
        assertEquals(1, TopicReadingSelection.selectedIndex(listOf("配置", "点评"), 1, TopicSort.LATEST))
        assertEquals(0, TopicReadingSelection.selectedIndex(listOf("动态"), -1, TopicSort.LATEST))
        assertNull(TopicReadingSelection.selectedIndex(emptyList(), null, TopicSort.LATEST))
    }
}
