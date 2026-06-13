package com.ytdlp.downloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StorageBreakdownTest {

    private val rootPath = "/storage/Movies/NoTube"
    private val privatePath = "$rootPath/private"

    @Test
    fun slicesFromScope_mainFoldersThenUnlisted_usesAccentColors() {
        val tripPath = "$rootPath/Trip"
        val scopeBytes = mapOf(
            rootPath to 100L,
            tripPath to 50L,
            MoviesDir.SCOPE_UNLISTED to 25L,
        )
        val folders = listOf(
            LibraryFolder(rootPath, manualOrder = 0L, accentColorArgb = 0xFF64B5F6.toInt()),
            LibraryFolder(tripPath, manualOrder = 1L, accentColorArgb = 0xFFE57373.toInt()),
        )

        val slices = StorageBreakdown.slicesFromScope(
            scopeBytes = scopeBytes,
            folders = folders,
            rootPath = rootPath,
            mainLabel = "Main",
            unlistedLabel = "Unlisted",
        )

        assertEquals(3, slices.size)
        assertEquals("Main", slices[0].label)
        assertEquals(100L, slices[0].bytes)
        assertEquals(0xFF64B5F6.toInt(), slices[0].colorArgb)
        assertEquals("Trip", slices[1].label)
        assertEquals(0xFFE57373.toInt(), slices[1].colorArgb)
        assertEquals("Unlisted", slices[2].label)
        assertEquals(StorageBreakdown.UNLISTED_COLOR_ARGB, slices[2].colorArgb)
    }

    @Test
    fun slicesFromScope_emptyWhenNoBytes() {
        assertTrue(
            StorageBreakdown.slicesFromScope(
                scopeBytes = emptyMap(),
                folders = emptyList(),
                rootPath = rootPath,
                mainLabel = "Main",
                unlistedLabel = "Unlisted",
            ).isEmpty(),
        )
    }

    @Test
    fun bytesByScope_groupsRootSubfoldersAndUnlisted() {
        val root = createTempDir("notube-root")
        val trip = File(root, "Trip").apply { mkdirs() }
        val private = File(root, MoviesDir.PRIVATE_DIR_NAME).apply { mkdirs() }
        File(root, "main.mp4").writeBytes(ByteArray(100))
        File(trip, "trip.mp4").writeBytes(ByteArray(40))
        File(private, "hidden.mp4").writeBytes(ByteArray(10))

        val scope = MoviesDir.bytesByScope(root.absolutePath)

        assertEquals(100L, scope[root.absolutePath])
        assertEquals(40L, scope[trip.absolutePath])
        assertEquals(10L, scope[MoviesDir.SCOPE_UNLISTED])
    }

    private fun createTempDir(prefix: String): File =
        File.createTempFile(prefix, null).apply {
            delete()
            mkdirs()
        }
}
