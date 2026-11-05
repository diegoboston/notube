package com.ytdlp.downloader.service

import com.ytdlp.downloader.data.Bookmark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackEndTest {

    @Test
    fun loopStart_usesStartForValidRange() {
        assertEquals(10_000L, PlaybackHub.loopStartPositionMs(10_000L, 60_000L))
        assertEquals(10_000L, PlaybackHub.loopStartPositionMs(10_000L, 0L))
    }

    @Test
    fun loopStart_reversedOrEmptyRangeFallsBackToZero() {
        assertEquals(0L, PlaybackHub.loopStartPositionMs(60_000L, 60_000L))
        assertEquals(0L, PlaybackHub.loopStartPositionMs(90_000L, 60_000L))
    }

    // ---- EndBoundaryTracker ------------------------------------------------

    @Test
    fun tracker_firesWhenPlayheadReachesEnd() {
        val tracker = EndBoundaryTracker(endPositionMs = 60_000, initialPositionMs = 0L)
        assertFalse(tracker.onPosition(30_000))
        assertFalse(tracker.onPosition(59_999))
        assertTrue("boundary fires on arrival", tracker.onPosition(60_000))
    }

    @Test
    fun tracker_overshootStillFires() {
        val tracker = EndBoundaryTracker(endPositionMs = 60_000, initialPositionMs = 0L)
        assertFalse(tracker.onPosition(10_000))
        assertTrue(tracker.onPosition(65_000))
    }

    @Test
    fun tracker_startingAtOrPastEndDoesNotFire() {
        // Marking END at the live playhead must not cut the current pass
        // short — the boundary applies from the next pass through.
        val atEnd = EndBoundaryTracker(endPositionMs = 60_000, initialPositionMs = 60_000)
        assertFalse(atEnd.onPosition(60_200))
        assertFalse(atEnd.onPosition(90_000))

        val pastEnd = EndBoundaryTracker(endPositionMs = 60_000, initialPositionMs = 70_000)
        assertFalse(pastEnd.onPosition(70_100))
    }

    @Test
    fun tracker_firesOncePerCrossing() {
        val tracker = EndBoundaryTracker(endPositionMs = 60_000, initialPositionMs = 0L)
        assertTrue(tracker.onPosition(60_000))
        assertFalse("still past END, no second fire", tracker.onPosition(61_000))
    }

    @Test
    fun tracker_reArmsAfterDippingBelowEnd() {
        val tracker = EndBoundaryTracker(endPositionMs = 60_000, initialPositionMs = 0L)
        assertTrue(tracker.onPosition(60_000))
        // Loop restart lands the playhead back at START — below END again.
        assertFalse(tracker.onPosition(5_000))
        assertFalse(tracker.onPosition(59_999))
        assertTrue("fires again on the next pass", tracker.onPosition(60_000))
    }

    @Test
    fun tracker_reArmsAfterSeekBackThenSeekForwardPastEnd() {
        val tracker = EndBoundaryTracker(endPositionMs = 60_000, initialPositionMs = 0L)
        assertTrue(tracker.onPosition(60_000))
        assertFalse(tracker.onPosition(20_000))
        // Seek forward clean past the boundary — counts as reaching END.
        assertTrue(tracker.onPosition(120_000))
    }

    @Test
    fun tracker_zeroEndNeverFires() {
        val tracker = EndBoundaryTracker(endPositionMs = 0L, initialPositionMs = 0L)
        assertFalse(tracker.onPosition(1_000))
        assertFalse(tracker.onPosition(100_000))
    }

    // ---- END bookmark position map -----------------------------------------

    private fun endBookmark(videoId: Long, positionMs: Long) =
        Bookmark(videoId = videoId, positionMs = positionMs, label = Bookmark.END_LABEL)

    @Test
    fun endMap_keepsEarliestEndPerVideo() {
        val map = PlaybackHub.endPositionsByVideoId(
            listOf(
                endBookmark(1L, 90_000),
                endBookmark(1L, 60_000),
                endBookmark(2L, 30_000),
            )
        )
        assertEquals(60_000L, map[1L])
        assertEquals(30_000L, map[2L])
    }

    @Test
    fun endMap_ignoresNonEndBookmarks() {
        val map = PlaybackHub.endPositionsByVideoId(
            listOf(
                Bookmark(videoId = 1L, positionMs = 10_000, label = "START"),
                Bookmark(videoId = 1L, positionMs = 20_000, label = "Bookmark 2"),
                endBookmark(1L, 45_000),
            )
        )
        assertEquals(setOf(1L), map.keys)
        assertEquals(45_000L, map[1L])
    }

    @Test
    fun endMap_emptyIsJustEmpty() {
        assertTrue(PlaybackHub.endPositionsByVideoId(emptyList()).isEmpty())
    }
}
