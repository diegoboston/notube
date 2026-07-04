package com.ytdlp.downloader.util

import com.ytdlp.downloader.util.DescriptionSegment.Text
import com.ytdlp.downloader.util.DescriptionSegment.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DescriptionTimestampsTest {

    @Test
    fun parseTimestampLabel_mmSs() {
        assertEquals(83_000L, parseTimestampLabel("1:23"))
    }

    @Test
    fun parseTimestampLabel_hhMmSs() {
        assertEquals((1 * 3600 + 2 * 60 + 3) * 1000L, parseTimestampLabel("1:02:03"))
    }

    @Test
    fun parseTimestampLabel_rejectsInvalidSeconds() {
        assertEquals(null, parseTimestampLabel("1:60"))
    }

    @Test
    fun parseDescriptionWithTimestamps_splitsTextAndLinks() {
        val segments = parseDescriptionWithTimestamps(
            "Intro at 0:00 then jump to 1:23 for the chorus",
            maxDurationMs = 300_000L,
        )
        assertEquals(5, segments.size)
        assertTrue(segments[0] is Text)
        assertEquals("Intro at ", (segments[0] as Text).value)
        assertEquals(Timestamp("0:00", 0L), segments[1])
        assertEquals(" then jump to ", (segments[2] as Text).value)
        assertEquals(Timestamp("1:23", 83_000L), segments[3])
    }

    @Test
    fun parseDescriptionWithTimestamps_skipsBeyondDuration() {
        val segments = parseDescriptionWithTimestamps(
            "Skip 10:00",
            maxDurationMs = 300_000L,
        )
        assertEquals(2, segments.size)
        assertEquals("Skip ", (segments[0] as Text).value)
        assertEquals("10:00", (segments[1] as Text).value)
    }
}
