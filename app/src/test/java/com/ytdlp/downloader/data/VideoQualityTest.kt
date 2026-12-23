package com.ytdlp.downloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoQualityTest {
    @Test
    fun hdUpgradeRequiresHigherResolutionAndAtLeast720OnBothAxes() {
        assertTrue(VideoQuality.isHdUpgrade(0, 0, 1280, 720))
        assertTrue(VideoQuality.isHdUpgrade(144, 256, 720, 1280))
        assertFalse(VideoQuality.isHdUpgrade(0, 0, 1920, 480))
        assertFalse(VideoQuality.isHdUpgrade(1280, 720, 1280, 720))
        assertFalse(VideoQuality.isHdUpgrade(1920, 1080, 1280, 720))
    }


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
        assertTrue(VideoQuality.BEST.ytDlpFormatSelector().contains("bestaudio"))
        assertTrue(VideoQuality.LOWEST.ytDlpFormatSelector().contains("bestaudio"))
        assertTrue(VideoQuality.AUDIO_ONLY.ytDlpFormatSelector().contains("bestaudio"))
    }

    @Test
    fun ytDlpFormatSelector_best_hasNoHeightCapInFormatString() {
        assertFalse(VideoQuality.BEST.ytDlpFormatSelector().contains("height<="))
        assertTrue(VideoQuality.BEST.ytDlpFormatSelector().contains("bestvideo[ext=mp4]+"))
    }

    @Test
    fun ytDlpFormatSort_best_capsShortestSideWhenConfigured() {
        assertEquals("res:1080", VideoQuality.BEST.ytDlpFormatSort(1080))
        assertNull(VideoQuality.BEST.ytDlpFormatSort(MaxVideoHeight.UNLIMITED))
        assertNull(VideoQuality.LOWEST.ytDlpFormatSort(1080))
        assertNull(VideoQuality.AUDIO_ONLY.ytDlpFormatSort(1080))
    }
}
