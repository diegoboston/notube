package com.ytdlp.downloader.ui

import com.ytdlp.downloader.data.DownloadStatus
import com.ytdlp.downloader.data.LibraryFolder
import com.ytdlp.downloader.data.Video
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class HistoryLayoutTest {

    private val rootPath = "/movies/NoTube"

    @Test
    fun parseHistoryLayout_onlyVideosUnderFolderHeaderBelongToFolder() {
        val folderA = "$rootPath/FolderA"
        val keys = listOf(
            folderRowKey(rootPath),
            videoRowKey(1L),
            videoRowKey(2L),
            folderRowKey(folderA),
            videoRowKey(3L),
            videoRowKey(4L),
        )
        val layout = parseHistoryLayout(keys, rootPath)

        assertNull(layout.videoFolderPath[1L])
        assertNull(layout.videoFolderPath[2L])
        assertEquals(folderA, layout.videoFolderPath[3L])
        assertEquals(folderA, layout.videoFolderPath[4L])
    }

    @Test
    fun parseHistoryLayout_rootHeaderResetsFolderAfterUserFolder() {
        val folderA = "$rootPath/FolderA"
        val keys = listOf(
            folderRowKey(rootPath),
            videoRowKey(10L),
            folderRowKey(folderA),
            videoRowKey(20L),
            folderRowKey(rootPath),
            videoRowKey(30L),
        )
        val layout = parseHistoryLayout(keys, rootPath)

        assertNull(layout.videoFolderPath[10L])
        assertEquals(folderA, layout.videoFolderPath[20L])
        assertNull(layout.videoFolderPath[30L])
    }

    @Test
    fun buildHistoryRowKeys_putsRootVideosUnderRootHeader() {
        val folderA = "$rootPath/A"
        val videos = listOf(
            video(rootPath, 1L),
            video(folderA, 2L),
            video(rootPath, 3L),
        )
        val folders = listOf(
            LibraryFolder(path = folderA, manualOrder = 100L, isCollapsed = false),
        )

        val keys = buildHistoryRowKeys(videos, folders, rootPath)

        assertEquals(
            listOf(
                folderRowKey(rootPath),
                videoRowKey(3L),
                videoRowKey(1L),
                folderRowKey(folderA),
                videoRowKey(2L),
            ),
            keys,
        )
    }

    @Test
    fun buildHistoryRowKeys_rootCollapsedHidesRootVideos() {
        val folderA = "$rootPath/A"
        val videos = listOf(
            video(rootPath, 1L),
            video(folderA, 2L),
        )
        val folders = listOf(
            LibraryFolder(path = rootPath, manualOrder = Long.MIN_VALUE, isCollapsed = true),
            LibraryFolder(path = folderA, manualOrder = 100L, isCollapsed = false),
        )

        val keys = buildHistoryRowKeys(videos, folders, rootPath)

        assertEquals(
            listOf(
                folderRowKey(rootPath),
                folderRowKey(folderA),
                videoRowKey(2L),
            ),
            keys,
        )
    }

    @Test
    fun buildHistoryRowKeys_rootMetadataRowDoesNotDuplicateHeader() {
        val folderA = "$rootPath/A"
        val videos = listOf(
            video(rootPath, 1L),
            video(folderA, 2L),
        )
        val folders = listOf(
            LibraryFolder(
                path = rootPath,
                manualOrder = Long.MIN_VALUE,
                accentColorArgb = 0xFF64B5F6.toInt(),
            ),
            LibraryFolder(path = folderA, manualOrder = 100L, isCollapsed = false),
        )

        val keys = buildHistoryRowKeys(videos, folders, rootPath)

        assertEquals(
            listOf(
                folderRowKey(rootPath),
                videoRowKey(1L),
                folderRowKey(folderA),
                videoRowKey(2L),
            ),
            keys,
        )
    }

    @Test
    fun buildHistoryRowKeys_inFlightDownloadWithEmptyPathShowsUnderRoot() {
        val downloading = Video(
            id = 99L,
            sourceUrl = "https://example.com",
            title = "Downloading",
            uploader = null,
            durationSec = 0L,
            filePath = "",
            thumbnailPath = null,
            sizeBytes = 0L,
            createdAt = 99L,
            status = DownloadStatus.DOWNLOADING.name,
            manualOrder = 99L,
        )
        val folders = listOf(
            LibraryFolder(path = rootPath, manualOrder = Long.MIN_VALUE, isCollapsed = false),
        )

        val keys = buildHistoryRowKeys(listOf(downloading), folders, rootPath)

        assertEquals(listOf(folderRowKey(rootPath), videoRowKey(99L)), keys)
    }

    @Test
    fun buildHistoryRowKeys_inFlightDownloadInUserFolderShowsUnderFolderHeader() {
        val folderPath = "$rootPath/Trip"
        val downloading = Video(
            id = 99L,
            sourceUrl = "https://example.com",
            title = "Downloading",
            uploader = null,
            durationSec = 0L,
            filePath = "$folderPath/.downloading-99",
            thumbnailPath = null,
            sizeBytes = 0L,
            createdAt = 99L,
            status = DownloadStatus.DOWNLOADING.name,
            manualOrder = 99L,
        )
        val folders = listOf(
            LibraryFolder(path = rootPath, manualOrder = Long.MIN_VALUE, isCollapsed = false),
            LibraryFolder(path = folderPath, manualOrder = 100L, isCollapsed = false),
        )

        val keys = buildHistoryRowKeys(listOf(downloading), folders, rootPath)

        assertEquals(
            listOf(folderRowKey(rootPath), folderRowKey(folderPath), videoRowKey(99L)),
            keys,
        )
    }

    @Test
    fun buildHistoryRowKeys_privateScopeUsesMainHeaderAndSubfolders() {
        val privatePath = "$rootPath/private"
        val privateFolder = "$privatePath/Secrets"
        val videos = listOf(
            video(privatePath, 1L),
            video(privateFolder, 2L),
        )
        val folders = listOf(
            LibraryFolder(path = privatePath, manualOrder = Long.MIN_VALUE, isCollapsed = false),
            LibraryFolder(path = privateFolder, manualOrder = 100L, isCollapsed = false),
        )

        val keys = buildHistoryRowKeys(videos, folders, rootPath, listRootPath = privatePath)

        assertEquals(
            listOf(
                folderRowKey(privatePath),
                videoRowKey(1L),
                folderRowKey(privateFolder),
                videoRowKey(2L),
            ),
            keys,
        )
    }

    @Test
    fun moveFolderBlock_movesHeaderAndVideosTogether() {
        val folderA = "$rootPath/A"
        val folderB = "$rootPath/B"
        val keys = listOf(
            folderRowKey(rootPath),
            videoRowKey(1L),
            folderRowKey(folderA),
            videoRowKey(2L),
            folderRowKey(folderB),
            videoRowKey(3L),
        )

        val moved = moveFolderBlock(keys, fromFolderIdx = 4, toFolderIdx = 2)

        assertEquals(
            listOf(
                folderRowKey(rootPath),
                videoRowKey(1L),
                folderRowKey(folderB),
                videoRowKey(3L),
                folderRowKey(folderA),
                videoRowKey(2L),
            ),
            moved,
        )
    }

    @Test
    fun moveFolderBlock_movesFolderDownAfterTargetBlock() {
        val folderA = "$rootPath/A"
        val folderB = "$rootPath/B"
        val keys = listOf(
            folderRowKey(rootPath),
            videoRowKey(1L),
            folderRowKey(folderA),
            videoRowKey(2L),
            folderRowKey(folderB),
            videoRowKey(3L),
        )

        val moved = moveFolderBlock(keys, fromFolderIdx = 2, toFolderIdx = 4)

        assertEquals(
            listOf(
                folderRowKey(rootPath),
                videoRowKey(1L),
                folderRowKey(folderB),
                videoRowKey(3L),
                folderRowKey(folderA),
                videoRowKey(2L),
            ),
            moved,
        )
    }

    @Test
    fun moveFolderBlock_doesNotReassignVideosToWrongFolder() {
        val folderA = "$rootPath/A"
        val folderB = "$rootPath/B"
        val keys = listOf(
            folderRowKey(rootPath),
            folderRowKey(folderA),
            videoRowKey(2L),
            folderRowKey(folderB),
            videoRowKey(3L),
        )
        val moved = moveFolderBlock(keys, fromFolderIdx = 3, toFolderIdx = 1) ?: error("expected move")

        val layout = parseHistoryLayout(moved, rootPath)
        assertEquals(folderA, layout.videoFolderPath[2L])
        assertEquals(folderB, layout.videoFolderPath[3L])
    }

    @Test
    fun projectHistoryKeysHidingCollapsed_omitsVideosUnderCollapsedHeaders() {
        val folderA = "$rootPath/A"
        val folderB = "$rootPath/B"
        val keys = listOf(
            folderRowKey(rootPath),
            videoRowKey(1L),
            folderRowKey(folderA),
            videoRowKey(2L),
            folderRowKey(folderB),
            videoRowKey(3L),
        )
        val projected = projectHistoryKeysHidingCollapsed(
            keys,
            collapsedFolderPaths = setOf(folderA),
        )
        assertEquals(
            listOf(
                folderRowKey(rootPath),
                videoRowKey(1L),
                folderRowKey(folderA),
                folderRowKey(folderB),
                videoRowKey(3L),
            ),
            projected,
        )
    }

    @Test
    fun historyLayoutPersistCaughtUp_matchesUpstreamWithoutCollapsedChildren() {
        val folderA = "$rootPath/A"
        val pending = listOf(
            folderRowKey(rootPath),
            videoRowKey(1L),
            folderRowKey(folderA),
            videoRowKey(2L),
        )
        val upstream = listOf(
            folderRowKey(rootPath),
            videoRowKey(1L),
            folderRowKey(folderA),
        )
        assertTrue(
            historyLayoutPersistCaughtUp(
                pending,
                upstream,
                collapsedFolderPaths = setOf(folderA),
            ),
        )
        assertFalse(
            historyLayoutPersistCaughtUp(
                pending,
                upstream,
                collapsedFolderPaths = emptySet(),
            ),
        )
    }

    @Test
    fun syncHistoryDisplayKeys_initializesAndReordersWithoutClearing() {
        val displayed = mutableListOf<String>()
        val upstream = listOf(folderRowKey(rootPath), videoRowKey(1L), videoRowKey(2L))
        syncHistoryDisplayKeys(displayed, upstream)
        assertEquals(upstream, displayed)

        val reordered = listOf(folderRowKey(rootPath), videoRowKey(2L), videoRowKey(1L))
        syncHistoryDisplayKeys(displayed, reordered)
        assertEquals(reordered, displayed)
    }

    @Test
    fun applyListReorder_matchesMoveFolderBlockWithoutClearing() {
        val folderA = "$rootPath/A"
        val folderB = "$rootPath/B"
        val keys = listOf(
            folderRowKey(rootPath),
            folderRowKey(folderA),
            videoRowKey(2L),
            folderRowKey(folderB),
            videoRowKey(3L),
        )
        val moved = moveFolderBlock(keys, fromFolderIdx = 3, toFolderIdx = 1) ?: error("expected move")
        val live = keys.toMutableList()
        applyListReorder(live, moved)
        assertEquals(moved, live)
    }

    @Test
    fun shuffleFolderBlock_reordersVideosWithinFolder() {
        val folderA = "$rootPath/A"
        val keys = listOf(
            folderRowKey(rootPath),
            videoRowKey(1L),
            folderRowKey(folderA),
            videoRowKey(2L),
            videoRowKey(3L),
            videoRowKey(4L),
        )
        val shuffled = shuffleFolderBlock(keys, folderIndex = 2, random = Random(0))
            ?: error("expected shuffle")

        assertEquals(folderRowKey(folderA), shuffled[2])
        assertEquals(
            setOf(videoRowKey(2L), videoRowKey(3L), videoRowKey(4L)),
            shuffled.slice(3..5).toSet(),
        )
        assertEquals(listOf(folderRowKey(rootPath), videoRowKey(1L)), shuffled.take(2))
        val layout = parseHistoryLayout(shuffled, rootPath)
        assertEquals(listOf(2L, 3L, 4L).toSet(), layout.folderVideoIds[folderA]!!.toSet())
    }

    @Test
    fun shuffleFolderBlock_returnsNullForSingleVideoOrEmptyFolder() {
        val folderA = "$rootPath/A"
        val single = listOf(folderRowKey(folderA), videoRowKey(1L))
        assertNull(shuffleFolderBlock(single, folderIndex = 0))
        val empty = listOf(folderRowKey(folderA))
        assertNull(shuffleFolderBlock(empty, folderIndex = 0))
    }

    @Test
    fun historyRowContinuesFolderBlock_connectsHeaderToVideosAndBetweenVideos() {
        val folderA = "$rootPath/A"
        val scope = { id: Long ->
            when (id) {
                1L, 2L -> rootPath
                3L -> folderA
                else -> null
            }
        }
        assertTrue(
            historyRowContinuesFolderBlock(
                folderRowKey(rootPath),
                videoRowKey(1L),
                rootPath,
                scope,
            ),
        )
        assertTrue(
            historyRowContinuesFolderBlock(
                videoRowKey(1L),
                videoRowKey(2L),
                rootPath,
                scope,
            ),
        )
        assertFalse(
            historyRowContinuesFolderBlock(
                videoRowKey(2L),
                folderRowKey(folderA),
                rootPath,
                scope,
            ),
        )
    }

    @Test
    fun shouldRelocateVideoForLayout_blocksCrossScopeMoves() {
        val privatePath = "$rootPath/private"
        val folderA = "$rootPath/A"
        assertFalse(
            shouldRelocateVideoForLayout(
                rootPath,
                "$privatePath/secret.mp4",
                null,
                listRootPath = privatePath,
            ),
        )
        assertTrue(
            shouldRelocateVideoForLayout(
                rootPath,
                "$privatePath/secret.mp4",
                "$privatePath/Work",
                listRootPath = privatePath,
            ),
        )
        assertFalse(
            shouldRelocateVideoForLayout(
                rootPath,
                "$privatePath/secret.mp4",
                folderA,
                listRootPath = privatePath,
            ),
        )
    }

    @Test
    fun shouldRelocateVideoForLayout_movesPublicVideoBetweenFolders() {
        val folderA = "$rootPath/A"
        assertTrue(
            shouldRelocateVideoForLayout(
                rootPath,
                "$rootPath/video.mp4",
                folderA,
                listRootPath = rootPath,
            ),
        )
        assertFalse(
            shouldRelocateVideoForLayout(
                rootPath,
                "$folderA/video.mp4",
                folderA,
                listRootPath = rootPath,
            ),
        )
    }

    private fun video(parent: String, id: Long): Video = Video(
        id = id,
        sourceUrl = "",
        title = "v$id",
        uploader = null,
        durationSec = 0L,
        filePath = "$parent/v$id.mp4",
        thumbnailPath = null,
        sizeBytes = 1L,
        createdAt = id,
        status = DownloadStatus.COMPLETE.name,
        errorMessage = null,
        logs = null,
        manualOrder = id,
    )
}
