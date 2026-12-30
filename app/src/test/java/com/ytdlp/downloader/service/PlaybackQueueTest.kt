package com.ytdlp.downloader.service

import com.ytdlp.downloader.data.Video
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackQueueTest {

    private val rootPath = "/storage/Movies/NoTube"
    private val musicPath = "$rootPath/music"
    private val privatePath = "$rootPath/private"

    private fun video(id: Long, path: String, order: Long = id): Video = Video(
        id = id,
        sourceUrl = "https://example.com/$id",
        title = "Title $id",
        uploader = null,
        durationSec = 60,
        filePath = path,
        thumbnailPath = null,
        sizeBytes = 1,
        createdAt = order,
        manualOrder = order,
    )

    @Test
    fun prefetchFollowsStreamOrderAndSkipsPausedLoopingAndLocalPlayback() {
        val a = video(1, "notube-stream:a").copy(streamQuality = "AUTO")
        val b = video(2, "notube-stream:b").copy(streamQuality = "AUDIO")
        val local = video(3, "$rootPath/local.mp4")
        val queue = listOf(a, local, b)
        assertEquals(b.sourceUrl, PlaybackQueue.prefetchUrl(a.id, queue, rootPath, true, false))
        assertNull(PlaybackQueue.prefetchUrl(a.id, queue, rootPath, false, false))
        assertNull(PlaybackQueue.prefetchUrl(a.id, queue, rootPath, true, true))
        assertNull(PlaybackQueue.prefetchUrl(local.id, queue, rootPath, true, false))
        assertNull(PlaybackQueue.prefetchUrl(b.id, queue, rootPath, true, false))
    }

    @Test
    fun nextOf_privateScope_doesNotAdvanceIntoMusicFolder() {
        val music1 = video(1, "$musicPath/a.mp4", order = 4)
        val music2 = video(2, "$musicPath/b.mp4", order = 3)
        val private1 = video(10, "$privatePath/x.mp4", order = 2)
        val private2 = video(11, "$privatePath/y.mp4", order = 1)
        val lib = listOf(music1, music2, private1, private2)

        assertEquals(private2, PlaybackQueue.nextOf(private1.id, lib, rootPath))
        assertNull(PlaybackQueue.nextOf(private2.id, lib, rootPath))
        assertEquals(music2, PlaybackQueue.nextOf(music1.id, lib, rootPath))
    }

    @Test
    fun nextOf_musicFolder_doesNotIncludePrivateOrOtherFolders() {
        val rootFile = video(1, "$rootPath/root.mp4", order = 5)
        val music1 = video(2, "$musicPath/a.mp4", order = 4)
        val music2 = video(3, "$musicPath/b.mp4", order = 3)
        val trip = video(4, "$rootPath/trip/v.mp4", order = 2)
        val lib = listOf(rootFile, music1, music2, trip)

        assertEquals(music2, PlaybackQueue.nextOf(music1.id, lib, rootPath))
        assertNull(PlaybackQueue.nextOf(music2.id, lib, rootPath))
        assertNull(PlaybackQueue.nextOf(rootFile.id, lib, rootPath))
        assertNull(PlaybackQueue.nextOf(trip.id, lib, rootPath))
    }

    @Test
    fun queueFor_unknownAnchor_defaultsToPublicRootScope() {
        val music1 = video(1, "$musicPath/a.mp4")
        val private1 = video(2, "$privatePath/x.mp4")
        val rootFile = video(3, "$rootPath/z.mp4")
        val lib = listOf(music1, private1, rootFile)

        val queue = PlaybackQueue.queueFor(999L, lib, rootPath)
        assertEquals(listOf(rootFile.id), queue.map { it.id })
    }
}
