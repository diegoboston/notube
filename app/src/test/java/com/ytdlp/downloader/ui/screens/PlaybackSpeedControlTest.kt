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
        assertEquals(3f, speedScaledSeekIncrementSec(1f))
        assertEquals(6f, speedScaledSeekIncrementSec(2f))
        assertEquals(1.5f, speedScaledSeekIncrementSec(0.5f))
        assertEquals(750L, speedScaledSeekIncrementMs(0.25f))
    }

    @Test
    fun formatSeekSkipLabel_showsScaledSeconds() {
        assertEquals("-3s", formatSeekSkipLabel(1f, forward = false))
        assertEquals("+6s", formatSeekSkipLabel(2f, forward = true))
        assertEquals("-1.5s", formatSeekSkipLabel(0.5f, forward = false))
    }
}
