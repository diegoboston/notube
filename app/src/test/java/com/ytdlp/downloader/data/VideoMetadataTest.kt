package com.ytdlp.downloader.data

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoMetadataTest {

    @Test
    fun resolvedChaptersJson_sortsAndEncodes() {
        val probe = VideoMetadataProbe(
            chapters = listOf(
                ChapterProbe(startTimeSec = 82.0, title = "Main"),
                ChapterProbe(startTimeSec = 0.0, title = "Intro"),
            ),
        )
        val decoded = VideoChapters.decode(probe.resolvedChaptersJson())
        assertEquals(
            listOf(
                StoredChapter(startMs = 0L, title = "Intro"),
                StoredChapter(startMs = 82_000L, title = "Main"),
            ),
            decoded,
        )
    }

    @Test
    fun resolvedChaptersJson_emptyWhenNoTitles() {
        val probe = VideoMetadataProbe(
            chapters = listOf(ChapterProbe(startTimeSec = 0.0, title = "   ")),
        )
        assertEquals(null, probe.resolvedChaptersJson())
    }
}
