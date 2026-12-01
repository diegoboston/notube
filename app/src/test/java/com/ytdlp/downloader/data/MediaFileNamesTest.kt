package com.ytdlp.downloader.data

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaFileNamesTest {
    @Test
    fun downloadNameUsesTitleWithFilenameSafeSeparators() {
        assertEquals(
            "Café_Director_s_Cut_2026",
            downloadFileBaseName("""Café / "Director's Cut" (2026)""", emptySet()),
        )
        assertEquals("video", downloadFileBaseName(" / ? ", emptySet()))
    }

    @Test
    fun duplicateDownloadNamesKeepSuffixWithinByteLimit() {
        val title = "é".repeat(110)
        val first = downloadFileBaseName(title, emptySet())
        val second = downloadFileBaseName(title, setOf(first))

        assertEquals("é".repeat(100), first)
        assertEquals("é".repeat(99) + "_2", second)
    }

    @Test
    fun editedFilenameAllowsRoomForTheLongestExtensionWithoutSplittingUnicode() {
        val base = "a".repeat(247) + "🎬🎬"
        assertEquals("a".repeat(247), fitMediaFileBaseName(base, "mp4", "webp"))
        assertEquals("a".repeat(247) + "🎬", fitMediaFileBaseName(base, "mp4", "jpg"))
    }
}
