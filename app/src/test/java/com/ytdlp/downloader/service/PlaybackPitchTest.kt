package com.ytdlp.downloader.service

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.pow

class PlaybackPitchTest {

    @Test
    fun pitchFactor_atZero_isUnity() {
        assertEquals(1f, PlaybackPitch.pitchFactor(0), 0.0001f)
    }

    @Test
    fun pitchFactor_clampsBelowMin() {
        assertEquals(
            PlaybackPitch.pitchFactor(PlaybackPitch.MIN_SEMITONES),
            PlaybackPitch.pitchFactor(-99),
            0.0001f,
        )
    }

    @Test
    fun pitchFactor_clampsAboveMax() {
        assertEquals(
            PlaybackPitch.pitchFactor(PlaybackPitch.MAX_SEMITONES),
            PlaybackPitch.pitchFactor(99),
            0.0001f,
        )
    }

    @Test
    fun pitchFactor_oneOctaveUp_doublesFrequency() {
        val expected = 2.0.pow(12 / 12.0).toFloat()
        assertEquals(expected, PlaybackPitch.pitchFactor(12), 0.0001f)
    }

    @Test
    fun pitchFactor_oneOctaveDown_halvesFrequency() {
        val expected = 2.0.pow(-12 / 12.0).toFloat()
        assertEquals(expected, PlaybackPitch.pitchFactor(-12), 0.0001f)
    }
}
