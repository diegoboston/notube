package com.ytdlp.downloader.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
    fun isReservedSubdir_onlyPrivate() {
        assertTrue(MoviesDir.isReservedSubdir("private"))
        assertFalse(MoviesDir.isReservedSubdir("Trip"))
    }
}
