package com.ytdlp.downloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LocalMediaImportTest {

    @Test
    fun candidateFromFile_acceptsVideoAndAudio() {
        val dir = createTempDir()
        try {
            val video = File(dir, "clip.mp4").also { it.writeBytes(ByteArray(10) { 1 }) }
            val audio = File(dir, "song.m4a").also { it.writeBytes(ByteArray(10) { 2 }) }
            val doc = File(dir, "notes.txt").also { it.writeBytes("x".toByteArray()) }

            assertTrue(LocalMediaImport.candidateFromFile(video)?.isAudio == false)
            assertTrue(LocalMediaImport.candidateFromFile(audio)?.isAudio == true)
            assertNull(LocalMediaImport.candidateFromFile(doc))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun scanRecentDownloads_filtersByAgeAndExtension() {
        val dir = createTempDir()
        val emptyStatuses = createTempDir()
        val previousDownloads = LocalMediaImport.downloadsDirOverride
        val previousStatuses = LocalMediaImport.whatsappStatusesDirOverride
        try {
            setDownloadsDirForTest(dir)
            LocalMediaImport.whatsappStatusesDirOverride = emptyStatuses
            val now = 1_700_000_000_000L
            File(dir, "fresh.mp4").apply {
                writeBytes(ByteArray(8) { 3 })
                setLastModified(now - 1_800_000L)
            }
            File(dir, "stale.mp4").apply {
                writeBytes(ByteArray(8) { 4 })
                setLastModified(now - 7_200_000L)
            }
            File(dir, "fresh.txt").apply {
                writeText("nope")
                setLastModified(now - 1_800_000L)
            }

            val recent = LocalMediaImport.scanRecentDownloads(now)
            assertEquals(1, recent.size)
            assertEquals("fresh.mp4", recent.single().displayName)
        } finally {
            restoreDownloadsDir(previousDownloads)
            LocalMediaImport.whatsappStatusesDirOverride = previousStatuses
            dir.deleteRecursively()
        }
    }

    @Test
    fun scanRecentDownloads_includesWhatsappStatuses() {
        val downloads = createTempDir()
        val statuses = createTempDir()
        val previousDownloads = LocalMediaImport.downloadsDirOverride
        val previousStatuses = LocalMediaImport.whatsappStatusesDirOverride
        try {
            setDownloadsDirForTest(downloads)
            LocalMediaImport.whatsappStatusesDirOverride = statuses
            val now = 1_700_000_000_000L
            File(downloads, "dl.mp4").apply {
                writeBytes(ByteArray(8) { 1 })
                setLastModified(now - 600_000L)
            }
            File(statuses, "VID-20240101-WA0001.mp4").apply {
                writeBytes(ByteArray(8) { 2 })
                setLastModified(now - 300_000L)
            }
            File(statuses, "old-status.mp4").apply {
                writeBytes(ByteArray(8) { 3 })
                setLastModified(now - 7_200_000L)
            }

            val recent = LocalMediaImport.scanRecentDownloads(now)
            assertEquals(2, recent.size)
            assertEquals("VID-20240101-WA0001.mp4", recent[0].displayName)
            assertTrue(recent[0].copyOnly)
            assertEquals("dl.mp4", recent[1].displayName)
            assertTrue(!recent[1].copyOnly)
        } finally {
            restoreDownloadsDir(previousDownloads)
            LocalMediaImport.whatsappStatusesDirOverride = previousStatuses
            downloads.deleteRecursively()
            statuses.deleteRecursively()
        }
    }

    @Test
    fun copyFileToDirectory_leavesSourceInPlace() {
        val sourceDir = createTempDir()
        val targetDir = createTempDir()
        try {
            val source = File(sourceDir, "status.mp4").also { it.writeBytes(ByteArray(12) { 7 }) }
            val copied = LocalMediaImport.copyFileToDirectory(source, targetDir)
            assertTrue(source.exists())
            assertTrue(copied.exists())
            assertEquals(source.length(), copied.length())
            assertEquals("status.mp4", copied.name)
        } finally {
            sourceDir.deleteRecursively()
            targetDir.deleteRecursively()
        }
    }

    @Test
    fun extensionForName_usesMimeWhenMissing() {
        assertEquals("mp4", LocalMediaImport.extensionForName("shared", "video/mp4"))
        assertEquals("m4a", LocalMediaImport.extensionForName("voice", "audio/mp4"))
        assertEquals("mkv", LocalMediaImport.extensionForName("clip.mkv", null))
    }

    private fun setDownloadsDirForTest(dir: File) {
        LocalMediaImport.downloadsDirOverride = dir
    }

    private fun restoreDownloadsDir(previous: File?) {
        LocalMediaImport.downloadsDirOverride = previous
    }
}
