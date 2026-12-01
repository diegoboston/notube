package com.ytdlp.downloader.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TitleCleanupTest {
    @get:Rule val temp = TemporaryFolder()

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
        assertNull(TitleCleanup.stripFolderPrefix("Showcase", "Show"))
        assertNull(TitleCleanup.stripFolderPrefix("Sophia the first", "Sophia the first"))
        assertNull(TitleCleanup.stripFolderPrefix("", "Sophia the first"))
    }

    @Test
    fun planChangesIncludesMainUnlistedAndNestedFolders() {
        val root = temp.newFolder("NoTube")
        val videos = listOf(
            completeVideo(1L, "Show - A / B", mediaFile(root, "Public/Show/a.mp4").path),
            completeVideo(2L, "Unrelated title", mediaFile(root, "Public/Show/Unrelated_title.mp4").path),
            completeVideo(3L, "Root video", mediaFile(root, "root.mp4").path),
            completeVideo(4L, "Hidden title", mediaFile(root, "private/hidden.mp4").path),
            completeVideo(5L, "Show - Hidden song", mediaFile(root, "private/Nested/Show/song.m4a").path),
            completeVideo(6L, "Other library", mediaFile(temp.root, "Other/other.mp4").path),
            completeVideo(7L, "Failed", mediaFile(root, "incomplete.mp4").path).copy(status = DownloadStatus.FAILED.name),
        )

        val changes = TitleCleanup.planChanges(videos, root.path).associateBy { it.videoId }

        assertEquals(setOf(1L, 3L, 4L, 5L), changes.keys)
        assertEquals("A / B", changes.getValue(1L).newTitle)
        assertEquals("A_B.mp4", changes.getValue(1L).newFilename)
        assertEquals("Root video", changes.getValue(3L).newTitle)
        assertEquals("Root_video.mp4", changes.getValue(3L).newFilename)
        assertEquals("private", changes.getValue(4L).folderPath)
        assertEquals("private/Nested/Show", changes.getValue(5L).folderPath)
        assertEquals("Hidden_song.m4a", changes.getValue(5L).newFilename)
    }

    @Test
    fun planChangesAvoidsExistingAndProposedFilenameCollisionsPerFolder() {
        val root = temp.newFolder("NoTube")
        val folder = File(root, "One/Show").apply { mkdirs() }
        File(folder, "Same.jpg").writeText("existing thumbnail")
        val otherFolder = File(root, "Two/Show")
        val videos = listOf(
            completeVideo(1L, "Show - Same", mediaFile(folder, "one.mp4").path),
            completeVideo(2L, "Show - Same!", mediaFile(folder, "two.m4a").path),
            completeVideo(3L, "Show - Same", mediaFile(otherFolder, "three.mp4").path),
        )

        val changes = TitleCleanup.planChanges(videos, root.path).associateBy { it.videoId }

        assertEquals("Same_2.mp4", changes.getValue(1L).newFilename)
        assertEquals("Same_3.m4a", changes.getValue(2L).newFilename)
        assertEquals("Same.mp4", changes.getValue(3L).newFilename)
    }

    @Test
    fun planChangesLeavesAlreadyNamedMediaAndItsThumbnailAlone() {
        val root = temp.newFolder("NoTube")
        val videoFile = File(root, "My_movie.mp4").apply { createNewFile() }
        val thumbnail = File(root, "My_movie.jpg").apply { createNewFile() }
        val video = completeVideo(1L, "My movie", videoFile.path).copy(thumbnailPath = thumbnail.path)

        assertEquals(emptyList<TitleCleanup.Change>(), TitleCleanup.planChanges(listOf(video), root.path))
    }

    @Test
    fun planChangesPreservesFilenameWhenOnlyTheTitleNeedsFixing() {
        val root = temp.newFolder("NoTube")
        val video = completeVideo(1L, "Show - Song name", mediaFile(root, "Show/Song_name.mp4").path)

        val change = TitleCleanup.planChanges(listOf(video), root.path).single()

        assertEquals("Song name", change.newTitle)
        assertEquals(change.oldFilename, change.newFilename)
    }

    @Test
    fun planChangesSkipsMissingFilesAndDirectoriesWithoutReservingTheirNames() {
        val root = temp.newFolder("NoTube")
        val folder = File(root, "Newtalians")
        val recording = mediaFile(folder, "Newtalians - Newton June 6 2026.m4a")
        val videos = listOf(
            completeVideo(1L, "Newtalians - Missing recording", File(folder, "Newton_June_6_2026.m4a").path),
            completeVideo(2L, "Newtalians - Directory entry", File(folder, "directory.m4a").apply { mkdir() }.path),
            completeVideo(3L, "Newtalians - Newton June 6 2026", recording.path),
        )

        val change = TitleCleanup.planChanges(videos, root.path).single()

        assertEquals(3L, change.videoId)
        assertEquals("Newton June 6 2026", change.newTitle)
        assertEquals(recording.name, change.oldFilename)
        assertEquals("Newton_June_6_2026.m4a", change.newFilename)
        assertTrue(recording.isFile)
    }

    private fun mediaFile(folder: File, filename: String): File = File(folder, filename).apply {
        parentFile?.mkdirs()
        createNewFile()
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
