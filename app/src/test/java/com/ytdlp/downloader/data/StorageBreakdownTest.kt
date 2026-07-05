package com.ytdlp.downloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StorageBreakdownTest {

    private val rootPath = "/storage/Movies/NoTube"
    private val privatePath = "$rootPath/private"

    @Test
    fun slicesFromScope_mainPublicFoldersWithoutUnlisted() {
        val tripPath = "$rootPath/Trip"
        val secretsPath = "$privatePath/Secrets"
        val scopeBytes = mapOf(
            rootPath to 100L,
            tripPath to 50L,
            privatePath to 25L,
            secretsPath to 15L,
        )
        val folders = listOf(
            LibraryFolder(rootPath, manualOrder = 0L, accentColorArgb = 0xFF64B5F6.toInt()),
            LibraryFolder(tripPath, manualOrder = 1L, accentColorArgb = 0xFFE57373.toInt()),
            LibraryFolder(privatePath, manualOrder = 2L),
            LibraryFolder(secretsPath, manualOrder = 3L, accentColorArgb = 0xFF81C784.toInt()),
        )

        val slices = StorageBreakdown.slicesFromScope(
            scopeBytes = scopeBytes,
            folders = folders,
            rootPath = rootPath,
            mainLabel = "Main",
            unlistedLabel = "Unlisted",
            includeUnlistedCombined = false,
        )

        assertEquals(2, slices.size)
        assertEquals("Main", slices[0].label)
        assertEquals(100L, slices[0].bytes)
        assertEquals("Trip", slices[1].label)
        assertEquals(50L, slices[1].bytes)
    }

    @Test
    fun slicesFromScope_combinedUnlistedWhenEnabled() {
        val tripPath = "$rootPath/Trip"
        val secretsPath = "$privatePath/Secrets"
        val scopeBytes = mapOf(
            rootPath to 100L,
            tripPath to 50L,
            privatePath to 25L,
            secretsPath to 15L,
        )
        val folders = listOf(
            LibraryFolder(rootPath, manualOrder = 0L, accentColorArgb = 0xFF64B5F6.toInt()),
            LibraryFolder(tripPath, manualOrder = 1L, accentColorArgb = 0xFFE57373.toInt()),
            LibraryFolder(privatePath, manualOrder = 2L),
            LibraryFolder(secretsPath, manualOrder = 3L, accentColorArgb = 0xFF81C784.toInt()),
        )

        val slices = StorageBreakdown.slicesFromScope(
            scopeBytes = scopeBytes,
            folders = folders,
            rootPath = rootPath,
            mainLabel = "Main",
            unlistedLabel = "Unlisted",
            includeUnlistedCombined = true,
        )

        assertEquals(3, slices.size)
        assertEquals("Unlisted", slices[2].label)
        assertEquals(40L, slices[2].bytes)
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
    fun bytesByScope_groupsRootPublicPrivateRootAndPrivateSubfolders() {
        val root = createTempDir("notube-root")
        val trip = File(root, "Trip").apply { mkdirs() }
        val private = File(root, MoviesDir.PRIVATE_DIR_NAME).apply { mkdirs() }
        val privateSub = File(private, "Secrets").apply { mkdirs() }
        File(root, "main.mp4").writeBytes(ByteArray(100))
        File(trip, "trip.mp4").writeBytes(ByteArray(40))
        File(private, "hidden.mp4").writeBytes(ByteArray(10))
        File(privateSub, "nested.mp4").writeBytes(ByteArray(5))

        val scope = MoviesDir.bytesByScope(root.absolutePath)

        assertEquals(100L, scope[root.absolutePath])
        assertEquals(40L, scope[trip.absolutePath])
        assertEquals(10L, scope[private.absolutePath])
        assertEquals(5L, scope[privateSub.absolutePath])
    }

    @Test
    fun bytesByScope_excludesPrivateWhenDisabled() {
        val root = createTempDir("notube-root")
        val private = File(root, MoviesDir.PRIVATE_DIR_NAME).apply { mkdirs() }
        File(root, "main.mp4").writeBytes(ByteArray(100))
        File(private, "hidden.mp4").writeBytes(ByteArray(10))

        val scope = MoviesDir.bytesByScope(root.absolutePath, includePrivate = false)

        assertEquals(100L, scope[root.absolutePath])
        assertFalse(scope.containsKey(private.absolutePath))
    }

    private fun createTempDir(prefix: String): File =
        File.createTempFile(prefix, null).apply {
            delete()
            mkdirs()
        }
}
