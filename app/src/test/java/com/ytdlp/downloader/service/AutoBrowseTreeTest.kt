package com.ytdlp.downloader.service

import com.ytdlp.downloader.data.LibraryFolder
import com.ytdlp.downloader.data.Video
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoBrowseTreeTest {

    private val rootPath = "/storage/Movies/NoTube"
    private val tripPath = "$rootPath/Trip"
    private val mainLabel = "Main"

    private fun video(
        id: Long,
        title: String,
        path: String = "$rootPath/$title.mp4",
        order: Long = id,
        lastPositionMs: Long = 0L,
    ): Video = Video(
        id = id,
        sourceUrl = "https://example.com/$id",
        title = title,
        uploader = null,
        durationSec = 120,
        filePath = path,
        thumbnailPath = null,
        sizeBytes = 1,
        createdAt = id,
        manualOrder = order,
        lastPositionMs = lastPositionMs,
    )

    private fun folder(path: String, order: Long): LibraryFolder =
        LibraryFolder(path = path, manualOrder = order)

    @Test
    fun recognizesBrowseHierarchyIds() {
        assertTrue(AutoBrowseTree.isRoot(AutoBrowseTree.ROOT_ID))
        assertTrue(AutoBrowseTree.isFolder(AutoBrowseTree.folderMediaId(tripPath)))
        assertFalse(AutoBrowseTree.isRoot(AutoBrowseTree.folderMediaId(tripPath)))
        assertFalse(AutoBrowseTree.isFolder(AutoBrowseTree.ROOT_ID))
        assertFalse(AutoBrowseTree.isRoot("unknown"))
    }

    @Test
    fun parseFolderMediaId_roundTripsPath() {
        assertEquals(tripPath, AutoBrowseTree.parseFolderMediaId(AutoBrowseTree.folderMediaId(tripPath)))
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

    @Test
    fun orderedBrowsableFolders_mainFirstThenManualOrder_omitsEmptyAndPrivate() {
        val mainLow = video(1, "Root song", path = "$rootPath/a.mp4", order = 1)
        val mainHigh = video(2, "Root top", path = "$rootPath/b.mp4", order = 50)
        val tripSong = video(3, "Trip song", path = "$tripPath/c.mp4", order = 10)
        val private = video(4, "Hidden", path = "$rootPath/private/hidden.mp4")
        val folders = listOf(
            folder(rootPath, order = 100),
            folder(tripPath, order = 20),
            folder("$rootPath/Empty", order = 30),
        )
        val ordered = AutoBrowseTree.orderedBrowsableFolders(
            moviesRoot = rootPath,
            folders = folders,
            videos = listOf(mainLow, mainHigh, tripSong, private),
            mainLabel = mainLabel,
        )
        assertEquals(listOf(mainLabel, "Trip"), ordered.map { it.title })
        assertEquals(listOf(rootPath, tripPath), ordered.map { it.path })
    }

    @Test
    fun videosInFolder_usesManualOrderWithinFolder() {
        val low = video(1, "Later", path = "$tripPath/a.mp4", order = 1)
        val high = video(2, "First", path = "$tripPath/b.mp4", order = 99)
        val inMain = video(3, "Other", path = "$rootPath/x.mp4")
        val sorted = AutoBrowseTree.videosInFolder(
            moviesRoot = rootPath,
            folderPath = tripPath,
            videos = listOf(low, high, inMain),
        )
        assertEquals(listOf(high.id, low.id), sorted.map { it.id })
    }

    @Test
    fun browseTreeSnapshot_fingerprintIgnoresLastPositionMs() {
        val base = video(1, "Song")
        val folders = listOf(folder(rootPath, order = 1))
        val atStart = AutoBrowseTree.browseTreeSnapshot(rootPath, folders, listOf(base), mainLabel)
        val nearEnd = AutoBrowseTree.browseTreeSnapshot(
            rootPath,
            folders,
            listOf(base.copy(lastPositionMs = 115_000L)),
            mainLabel,
        )
        assertEquals(atStart.fingerprint, nearEnd.fingerprint)
    }
}
