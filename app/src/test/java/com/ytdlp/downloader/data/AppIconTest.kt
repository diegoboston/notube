package com.ytdlp.downloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppIconTest {

    @Test
    fun notube_isFullMode() {
        assertFalse(AppIcon.NOTUBE.isGrandparentMode)
    }

    @Test
    fun nipotineAndBeach_areGrandparentMode() {
        assertTrue(AppIcon.NIPOTINE.isGrandparentMode)
        assertTrue(AppIcon.BEACH.isGrandparentMode)
    }

    @Test
    fun fromStored_roundTrips() {
        AppIcon.entries.forEach { icon ->
            assertEquals(icon, AppIcon.fromStored(icon.storedValue))
        }
    }

    @Test
    fun fromGrandparentMode_mapsLegacyToggle() {
        assertEquals(AppIcon.NOTUBE, AppIcon.fromGrandparentMode(false))
        assertEquals(AppIcon.NIPOTINE, AppIcon.fromGrandparentMode(true))
    }
}
