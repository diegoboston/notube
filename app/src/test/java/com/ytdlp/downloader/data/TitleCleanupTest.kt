package com.ytdlp.downloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TitleCleanupTest {

    @Test
    fun stripFolderPrefix_removesCaseInsensitivePrefixAndSeparators() {
        assertEquals(
            "Song name",
            TitleCleanup.stripFolderPrefix("Sophia the first - Song name", "sophia the first"),
        )
        assertEquals(
            "Song name",
            TitleCleanup.stripFolderPrefix("Sophia the first: Song name", "Sophia the first"),
        )
        assertEquals(
            "Song name",
            TitleCleanup.stripFolderPrefix("Sophia the first   -   Song name", "Sophia the first"),
        )
    }

    @Test
    fun stripFolderPrefix_returnsNullWhenNoMatch() {
        assertNull(TitleCleanup.stripFolderPrefix("Other show - Song name", "Sophia the first"))
        assertNull(TitleCleanup.stripFolderPrefix("Sophia the first", "Sophia the first"))
        assertNull(TitleCleanup.stripFolderPrefix("", "Sophia the first"))
    }

    @Test
    fun planChanges_skipsRootPrivateAndUnchanged() {
        val root = "/movies/NoTube"
        val folder = "$root/Sophia the first"
        val videos = listOf(
            completeVideo(
                id = 1L,
                title = "Sophia the first - A",
                filePath = "$folder/a.mp4",
            ),
            completeVideo(
                id = 2L,
                title = "Unrelated title",
                filePath = "$folder/b.mp4",
            ),
            completeVideo(
                id = 3L,
                title = "Root video",
                filePath = "$root/root.mp4",
            ),
            completeVideo(
                id = 4L,
                title = "Private - Song",
                filePath = "$root/private/hidden.mp4",
            ),
        )

        val changes = TitleCleanup.planChanges(videos, root)

        assertEquals(1, changes.size)
        assertEquals(1L, changes[0].videoId)
        assertEquals("A", changes[0].newTitle)
    }

    @Test
    fun planChanges_marksDuplicateTargetsAsConflicts() {
        val root = "/movies/NoTube"
        val folder = "$root/Show"
        val videos = listOf(
            completeVideo(
                id = 1L,
                title = "Show - Same",
                filePath = "$folder/one.mp4",
            ),
            completeVideo(
                id = 2L,
                title = "Show - Same",
                filePath = "$folder/two.mp4",
            ),
        )

        val changes = TitleCleanup.planChanges(videos, root)

        assertEquals(2, changes.size)
        assertTrue(changes.all { it.hasConflict })
    }

    private fun completeVideo(id: Long, title: String, filePath: String): Video =
        Video(
            id = id,
            sourceUrl = "https://example.com/$id",
            title = title,
            uploader = null,
            durationSec = 60L,
            filePath = filePath,
            thumbnailPath = null,
            sizeBytes = 1L,
            createdAt = 0L,
            status = DownloadStatus.COMPLETE.name,
        )
}
