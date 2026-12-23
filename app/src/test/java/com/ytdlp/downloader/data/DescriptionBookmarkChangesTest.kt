package com.ytdlp.downloader.data

import com.ytdlp.downloader.util.DescriptionBookmark
import org.junit.Assert.assertEquals
import org.junit.Test

class DescriptionBookmarkChangesTest {
    @Test fun refreshReplacesOldTimestampsAndKeepsEditsAndLoopMarkers() {
        val obsolete = Bookmark(1, 1, 0, "Intro")
        val changes = descriptionBookmarkChanges(
            "0:00 Intro\n0:10 Verse\n0:20 START",
            "0:00 Opening\n0:10 Verse\n0:25 Outro\n0:25 Outro\n2:00 Beyond",
            60,
            listOf(obsolete, Bookmark(2, 1, 10000, "My verse"), Bookmark(3, 1, 20000, "START")),
        )
        assertEquals(listOf(obsolete), changes.remove)
        assertEquals(listOf(DescriptionBookmark(0, "Opening"), DescriptionBookmark(25000, "Outro")), changes.add)
    }

    @Test fun unchangedDescriptionRestoresMissingBookmarksWithoutDuplicatingExistingOnes() {
        val text = "0:00 Intro\n0:10 Verse"
        val changes = descriptionBookmarkChanges(text, text, 0, listOf(Bookmark(1, 1, 0, "Intro")))
        assertEquals(emptyList<Bookmark>(), changes.remove)
        assertEquals(listOf(DescriptionBookmark(10000, "Verse")), changes.add)
    }
}
