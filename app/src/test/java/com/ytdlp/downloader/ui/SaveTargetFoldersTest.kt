package com.ytdlp.downloader.ui

import com.ytdlp.downloader.data.LibraryFolder
import org.junit.Assert.assertEquals
import org.junit.Test

class SaveTargetFoldersTest {

    private val rootPath = "/storage/Movies/NoTube"
    private val privatePath = "$rootPath/private"

    @Test
    fun publicSaveTargetFolders_excludesPrivateRoot() {
        val folders = listOf(
            folder("$rootPath/Trip"),
            folder(privatePath),
        )
        assertEquals(
            listOf("Trip"),
            publicSaveTargetFolders(folders, rootPath).map { it.displayName },
        )
    }

    @Test
    fun privateSaveTargetFolders_listsSubfoldersOnly() {
        val folders = listOf(
            folder(privatePath),
            folder("$privatePath/Secrets"),
            folder("$rootPath/Trip"),
        )
        assertEquals(
            listOf("Secrets"),
            privateSaveTargetFolders(folders, rootPath).map { it.displayName },
        )
    }

    private fun folder(path: String) = LibraryFolder(path = path, manualOrder = 0)
}
