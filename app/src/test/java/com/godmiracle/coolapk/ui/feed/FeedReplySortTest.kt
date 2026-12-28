package com.godmiracle.coolapk.ui.feed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FeedReplySortTest {
    @Test fun missingOrUnknownPreferenceUsesLatest() {
        for (value in listOf(null, "", "bad")) {
            assertEquals(FeedReplySort.LATEST, FeedReplySort.fromPreference(value))
        }
    }

    @Test fun persistedValuesAndExistingMenuRoundTrip() {
        for (sort in FeedReplySort.entries) {
            assertEquals(sort, FeedReplySort.fromPreference(sort.name))
            assertEquals(sort, FeedReplySort.fromListType(sort.listType))
            assertEquals(if (sort == FeedReplySort.AUTHOR) 1 else 0, sort.authorOnly)
        }
        assertNull(FeedReplySort.fromListType("unknown"))
    }
}
