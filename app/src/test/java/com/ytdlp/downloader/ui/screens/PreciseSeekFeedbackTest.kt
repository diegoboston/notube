package com.ytdlp.downloader.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PreciseSeekFeedbackTest {

    @Test
    fun formatPreciseSeekFeedback_centre_isNull() {
        assertNull(formatPreciseSeekFeedback(0f))
        assertNull(formatPreciseSeekFeedback(0.02f))
        assertNull(formatPreciseSeekFeedback(-0.02f))
    }

    @Test
    fun preciseSeekForwardSpeed_stepsThroughEighthToTriple() {
        assertNull(preciseSeekForwardSpeed(0.02f))
        assertEquals(0.125f, preciseSeekForwardSpeed(0.1f))
        assertEquals(0.25f, preciseSeekForwardSpeed(0.25f))
        assertEquals(0.5f, preciseSeekForwardSpeed(0.4f))
        assertEquals(1f, preciseSeekForwardSpeed(0.55f))
        assertEquals(2f, preciseSeekForwardSpeed(0.75f))
        assertEquals(3f, preciseSeekForwardSpeed(1f))
    }

    @Test
    fun formatPreciseSeekFeedback_forward_showsSpeedMultiplier() {
        assertEquals("⅛×", formatPreciseSeekFeedback(0.1f))
        assertEquals("½×", formatPreciseSeekFeedback(0.4f))
        assertEquals("3×", formatPreciseSeekFeedback(1f))
    }

    @Test
    fun preciseSeekRewindSecPerSec_stepsThroughQuarterToFiveSec() {
        assertNull(preciseSeekRewindSecPerSec(-0.02f))
        assertEquals(0.25f, preciseSeekRewindSecPerSec(-0.1f))
        assertEquals(0.5f, preciseSeekRewindSecPerSec(-0.3f))
        assertEquals(2f, preciseSeekRewindSecPerSec(-0.6f))
        assertEquals(5f, preciseSeekRewindSecPerSec(-1f))
    }

    @Test
    fun formatPreciseSeekFeedback_backward_showsRewindRate() {
        assertEquals("−¼ s", formatPreciseSeekFeedback(-0.1f))
        assertEquals("−½ s", formatPreciseSeekFeedback(-0.3f))
        assertEquals("−2 sec", formatPreciseSeekFeedback(-0.6f))
        assertEquals("−5 sec", formatPreciseSeekFeedback(-1f))
    }
}
