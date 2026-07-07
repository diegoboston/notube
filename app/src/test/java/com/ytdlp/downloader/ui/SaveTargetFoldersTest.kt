package com.ytdlp.downloader.ui

import com.ytdlp.downloader.data.DownloadSaveTarget
import com.ytdlp.downloader.data.LibraryFolder
import com.ytdlp.downloader.data.MoviesDir
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

    @Test
    fun showUnlistedSaveTarget_hiddenWhenGrandparentOrDisabled() {
        assertFalse(showUnlistedSaveTarget(unlistedLibraryEnabled = false, grandparentMode = false))
        assertFalse(showUnlistedSaveTarget(unlistedLibraryEnabled = true, grandparentMode = true))
        assertTrue(showUnlistedSaveTarget(unlistedLibraryEnabled = true, grandparentMode = false))
    }

    @Test
    fun coercePublicSaveTarget_resetsPrivateTargetsWhenHidden() {
        assertEquals(
            DownloadSaveTarget.Main,
            coercePublicSaveTarget(DownloadSaveTarget.Unlisted, rootPath, showUnlisted = false),
        )
        assertEquals(
            DownloadSaveTarget.Main,
            coercePublicSaveTarget(
                DownloadSaveTarget.Folder(privatePath),
                rootPath,
                showUnlisted = false,
            ),
        )
        assertEquals(
            DownloadSaveTarget.Folder("$rootPath/Trip"),
            coercePublicSaveTarget(
                DownloadSaveTarget.Folder("$rootPath/Trip"),
                rootPath,
                showUnlisted = false,
            ),
        )
    }

    private fun folder(path: String) = LibraryFolder(path = path, manualOrder = 0)
}
