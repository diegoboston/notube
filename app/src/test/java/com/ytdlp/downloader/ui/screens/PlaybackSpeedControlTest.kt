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
    fun speedScaledSeekIncrement_scalesLinearlyWithPlaybackSpeed() {
        assertEquals(5f, speedScaledSeekIncrementSec(1f, 5f))
        assertEquals(10f, speedScaledSeekIncrementSec(2f, 5f))
        assertEquals(2.5f, speedScaledSeekIncrementSec(0.5f, 5f))
        assertEquals(1250L, speedScaledSeekIncrementMs(0.25f, 5f))
    }

    @Test
    fun formatSeekSkipLabel_showsScaledSeconds() {
        assertEquals("-5s", formatSeekSkipLabel(1f, forward = false, baseSecAt1x = 5f))
        assertEquals("+10s", formatSeekSkipLabel(2f, forward = true, baseSecAt1x = 5f))
        assertEquals("-2.5s", formatSeekSkipLabel(0.5f, forward = false, baseSecAt1x = 5f))
    }
}
