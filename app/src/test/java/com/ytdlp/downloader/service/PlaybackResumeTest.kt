package com.ytdlp.downloader.service

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackResumeTest {

    @Test
    fun resolveLoadStartMs_nullOrZeroUsesResume() {
        assertEquals(
            12_000L,
            PlaybackHub.resolveLoadStartMs(
                suppressResume = false,
                explicitStartMs = null,
                resumeMs = 12_000L,
            ),
        )
        assertEquals(
            12_000L,
            PlaybackHub.resolveLoadStartMs(
                suppressResume = false,
                explicitStartMs = 0L,
                resumeMs = 12_000L,
            ),
        )
    }

    @Test
    fun resolveLoadStartMs_positiveExplicitWins() {
        assertEquals(
            5_000L,
            PlaybackHub.resolveLoadStartMs(
                suppressResume = false,
                explicitStartMs = 5_000L,
                resumeMs = 12_000L,
            ),
        )
    }

    @Test
    fun resolveLoadStartMs_resumeWinsOverOrigin() {
        assertEquals(
            12_000L,
            PlaybackHub.resolveLoadStartMs(
                suppressResume = false,
                explicitStartMs = null,
                resumeMs = 12_000L,
                originMs = 8_000L,
            ),
        )
    }

    @Test
    fun resolveLoadStartMs_zeroResumeUsesOrigin() {
        assertEquals(
            8_000L,
            PlaybackHub.resolveLoadStartMs(
                suppressResume = false,
                explicitStartMs = null,
                resumeMs = 0L,
                originMs = 8_000L,
            ),
        )
        assertEquals(
            0L,
            PlaybackHub.resolveLoadStartMs(
                suppressResume = false,
                explicitStartMs = null,
                resumeMs = 0L,
                originMs = 0L,
            ),
        )
    }

    @Test
    fun resolveLoadStartMs_suppressUsesOrigin() {
        assertEquals(
            8_000L,
            PlaybackHub.resolveLoadStartMs(
                suppressResume = true,
                explicitStartMs = 5_000L,
                resumeMs = 12_000L,
                originMs = 8_000L,
            ),
        )
        assertEquals(
            0L,
            PlaybackHub.resolveLoadStartMs(
                suppressResume = true,
                explicitStartMs = 5_000L,
                resumeMs = 12_000L,
                originMs = 0L,
            ),
        )
    }
}
