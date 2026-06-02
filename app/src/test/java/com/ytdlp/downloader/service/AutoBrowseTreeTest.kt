package com.ytdlp.downloader.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoBrowseTreeTest {

    @Test
    fun recognizesBrowseHierarchyIds() {
        assertTrue(AutoBrowseTree.isRoot(AutoBrowseTree.ROOT_ID))
        assertTrue(AutoBrowseTree.isPlayableFolder(AutoBrowseTree.PLAYABLE_FOLDER_ID))
        assertFalse(AutoBrowseTree.isRoot(AutoBrowseTree.PLAYABLE_FOLDER_ID))
        assertFalse(AutoBrowseTree.isPlayableFolder(AutoBrowseTree.ROOT_ID))
        assertFalse(AutoBrowseTree.isRoot("unknown"))
    }

    @Test
    fun expandToPlaylist_emptyLibrary_returnsNull() {
        assertNull(
            AutoBrowseTree.expandToPlaylist(
                context = android.app.Application(),
                videos = emptyList(),
                startVideoId = 1L,
                startPositionMs = 0L,
            ),
        )
    }
}
