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
        val previousDownloads = LocalMediaImport.downloadsDirOverride
        try {
            setDownloadsDirForTest(dir)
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
            dir.deleteRecursively()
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
