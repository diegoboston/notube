package com.ytdlp.downloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MaxVideoHeightTest {

    @Test
    fun shortestSidePx_usesMinDimension() {
        assertEquals(1080, MaxVideoHeight.shortestSidePx(1920, 1080))
        assertEquals(1080, MaxVideoHeight.shortestSidePx(1080, 1920))
    }

    @Test
    fun exceedsLimit_portraitAndLandscape_useShortestSide() {
        assertFalse(MaxVideoHeight.exceedsLimit(1920, 1080, 1080))
        assertFalse(MaxVideoHeight.exceedsLimit(1080, 1920, 1080))
        assertTrue(MaxVideoHeight.exceedsLimit(2560, 1440, 1080))
        assertTrue(MaxVideoHeight.exceedsLimit(1440, 2560, 1080))
    }

    @Test
    fun exceedsLimit_unknownOrUnlimited() {
        assertFalse(MaxVideoHeight.exceedsLimit(0, 1080, 1080))
        assertFalse(MaxVideoHeight.exceedsLimit(1920, 1080, MaxVideoHeight.UNLIMITED))
    }
}
