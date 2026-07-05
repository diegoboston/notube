package com.ytdlp.downloader.data

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoMetadataTest {

    @Test
    fun resolvedChaptersJson_sortsAndEncodes() {
        val probe = VideoMetadataProbe(
            chapters = listOf(
                ChapterProbe(startTimeSec = 82.0, title = "Main"),
                ChapterProbe(startTimeSec = 0.0, title = "Intro"),
            ),
        )
        val decoded = VideoChapters.decode(probe.resolvedChaptersJson())
        assertEquals(
            listOf(
                StoredChapter(startMs = 0L, title = "Intro"),
                StoredChapter(startMs = 82_000L, title = "Main"),
            ),
            decoded,
        )
    }

    @Test
    fun resolvedChaptersJson_emptyWhenNoTitles() {
        val probe = VideoMetadataProbe(
            chapters = listOf(ChapterProbe(startTimeSec = 0.0, title = "   ")),
        )
        assertEquals(null, probe.resolvedChaptersJson())
    }

    @Test
    fun sessionTitle_privatePathUsesPrivateLabel() {
        val root = "/storage/Movies/NoTube"
        val video = Video(
            id = 1L,
            sourceUrl = "",
            title = "Secret song",
            uploader = null,
            durationSec = 0L,
            filePath = "$root/private/secret.mp4",
            thumbnailPath = null,
            sizeBytes = 0L,
            createdAt = 0L,
        )
        assertEquals("<Untitled>", video.sessionTitle(root, "<Untitled>"))
    }

    @Test
    fun sessionTitle_publicPathUsesDisplayTitle() {
        val root = "/storage/Movies/NoTube"
        val video = Video(
            id = 1L,
            sourceUrl = "",
            title = "Public song",
            uploader = null,
            durationSec = 0L,
            filePath = "$root/public.mp4",
            thumbnailPath = null,
            sizeBytes = 0L,
            createdAt = 0L,
        )
        assertEquals("Public song", video.sessionTitle(root, "<Untitled>"))
    }
}
