package com.ytdlp.downloader.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StartupCleanupTest {

    @Test
    fun shouldDeletePartial_deletesPartAndYtdlExtensions() {
        assertTrue(StartupCleanup.shouldDeletePartial(File("/tmp/video.part")))
        assertTrue(StartupCleanup.shouldDeletePartial(File("/tmp/video.ytdl")))
    }

    @Test
    fun shouldDeletePartial_deletesOrphanFragmentWhenFinalMissing() {
        assertTrue(StartupCleanup.shouldDeletePartial(File("/tmp/abc123.f247.webm")))
    }

    @Test
    fun shouldDeletePartial_keepsFragmentWhenFinalExists() {
        val dir = createTempDir()
        try {
            File(dir, "abc123.mp4").writeText("final")
            assertFalse(StartupCleanup.shouldDeletePartial(File(dir, "abc123.f247.webm")))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun shouldDeletePartial_skipsDotfiles() {
        assertFalse(StartupCleanup.shouldDeletePartial(File("/tmp/.downloading-1")))
    }
}
