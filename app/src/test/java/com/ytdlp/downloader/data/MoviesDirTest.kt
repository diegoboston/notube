package com.ytdlp.downloader.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MoviesDirTest {

    private val rootPath = "/storage/Movies/NoTube"

    @Test
    fun isInRoot_blankPathIsRootUnfiled() {
        assertTrue(MoviesDir.isInRoot(rootPath, ""))
    }

    @Test
    fun isPrivatePath_detectsFilesUnderPrivateDir() {
        val privateFile = "$rootPath/private/video.mp4"
        assertTrue(MoviesDir.isPrivatePath(rootPath, privateFile))
        assertFalse(MoviesDir.isPrivatePath(rootPath, "$rootPath/video.mp4"))
        assertFalse(MoviesDir.isPrivatePath(rootPath, ""))
    }

    @Test
    fun ensureNoMediaMarker_createsFileWhenMissing() {
        val dir = createTempDir()
        MoviesDir.ensureNoMediaMarker(dir)
        assertTrue(File(dir, MoviesDir.NO_MEDIA_FILE_NAME).isFile)
        MoviesDir.ensureNoMediaMarker(dir)
        assertTrue(File(dir, MoviesDir.NO_MEDIA_FILE_NAME).isFile)
    }

    @Test
    fun isReservedSubdir_onlyPrivate() {
        assertTrue(MoviesDir.isReservedSubdir("private"))
        assertFalse(MoviesDir.isReservedSubdir("Trip"))
    }
}
