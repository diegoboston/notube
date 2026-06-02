package com.ytdlp.downloader.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackSpeedControlTest {

    @Test
    fun clampPlaybackSpeed_clampsToQuarterToQuadruple() {
        assertEquals(0.25f, clampPlaybackSpeed(0.1f))
        assertEquals(4f, clampPlaybackSpeed(5f))
        assertEquals(1.5f, clampPlaybackSpeed(1.5f))
    }

    @Test
    fun formatSpeedPercent_showsRoundedPercent() {
        assertEquals("25%", formatSpeedPercent(0.25f))
        assertEquals("100%", formatSpeedPercent(1f))
        assertEquals("400%", formatSpeedPercent(4f))
        assertEquals("125%", formatSpeedPercent(1.25f))
    }
}
