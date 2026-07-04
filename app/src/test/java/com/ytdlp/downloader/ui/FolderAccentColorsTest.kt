package com.ytdlp.downloader.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FolderAccentColorsTest {

    @Test
    fun privatePalette_sameSizeAndIndexMappingAsMain() {
        assertEquals(FolderAccentColors.palette.size, FolderAccentColors.privatePalette.size)
        FolderAccentColors.palette.forEachIndexed { index, mainArgb ->
            assertEquals(index, FolderAccentColors.paletteIndex(mainArgb))
            assertEquals(index, FolderAccentColors.paletteIndex(FolderAccentColors.privatePalette[index]))
        }
    }

    @Test
    fun palette_returnsPrivateWhenRequested() {
        assertEquals(FolderAccentColors.privatePalette, FolderAccentColors.palette(true))
        assertEquals(FolderAccentColors.palette, FolderAccentColors.palette(false))
    }

    @Test
    fun paletteIndex_unknownColorReturnsNull() {
        assertNull(FolderAccentColors.paletteIndex(0xFF123456.toInt()))
    }
}
