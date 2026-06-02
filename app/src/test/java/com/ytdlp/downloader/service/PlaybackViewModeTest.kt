package com.ytdlp.downloader.service

import com.ytdlp.downloader.data.Video
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackViewModeTest {

    private val rootPath = "/storage/Movies/NoTube"

    private fun video(id: Long, path: String, audioOnly: Boolean = false): Video = Video(
        id = id,
        sourceUrl = "https://example.com/$id",
        title = "t",
        uploader = null,
        durationSec = 60,
        filePath = path,
        thumbnailPath = null,
        sizeBytes = 1,
        createdAt = 1,
        manualOrder = 1,
        isAudioOnly = audioOnly,
    )

    @Test
    fun resolvePlaybackViewMode_privateDefaultsToMutedVideo() {
        val v = video(1, "$rootPath/private/a.m4a")
        assertEquals(
            PlaybackViewMode.MutedVideo,
            resolvePlaybackViewMode(null, v, rootPath),
        )
    }

    @Test
    fun resolvePlaybackViewMode_audioOnlyNeverStaysMutedFromSession() {
        val v = video(1, "$rootPath/music/a.m4a", audioOnly = true)
        assertEquals(
            PlaybackViewMode.AudioOnly,
            resolvePlaybackViewMode(PlaybackViewMode.MutedVideo, v, rootPath),
        )
    }

    @Test
    fun resolvePlaybackViewMode_honorsExplicitNonMutedChoice() {
        val v = video(1, "$rootPath/a.mp4")
        assertEquals(
            PlaybackViewMode.FullAv,
            resolvePlaybackViewMode(PlaybackViewMode.FullAv, v, rootPath),
        )
    }
}
