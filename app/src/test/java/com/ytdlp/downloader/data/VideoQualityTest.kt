package com.ytdlp.downloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoQualityTest {

    @Test
    fun fromName_parsesKnownValues() {
        assertEquals(VideoQuality.BEST, VideoQuality.fromName("BEST"))
        assertEquals(VideoQuality.LOWEST, VideoQuality.fromName("LOWEST"))
        assertEquals(VideoQuality.AUDIO_ONLY, VideoQuality.fromName("AUDIO_ONLY"))
    }

    @Test
    fun fromName_nullOrUnknown_defaultsToBest() {
        assertEquals(VideoQuality.BEST, VideoQuality.fromName(null))
        assertEquals(VideoQuality.BEST, VideoQuality.fromName("4K_HDR"))
    }

    @Test
    fun isAudioOnly_onlyForAudioProfile() {
        assertFalse(VideoQuality.BEST.isAudioOnly)
        assertFalse(VideoQuality.LOWEST.isAudioOnly)
        assertTrue(VideoQuality.AUDIO_ONLY.isAudioOnly)
    }

    @Test
    fun ytDlpFormatSelector_includesBestAudioForVideoProfiles() {
        assertTrue(VideoQuality.BEST.ytDlpFormatSelector.contains("bestaudio"))
        assertTrue(VideoQuality.LOWEST.ytDlpFormatSelector.contains("bestaudio"))
        assertTrue(VideoQuality.AUDIO_ONLY.ytDlpFormatSelector.contains("bestaudio"))
    }
}
