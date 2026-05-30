package com.ytdlp.downloader.service

import com.ytdlp.downloader.data.Video
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutoSkipNavigationTest {

    private val rootPath = "/storage/Movies/NoTube"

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
    fun nextPublic_skipsPrivateInManualOrder() {
        val public1 = video(1, "$rootPath/a.mp4", order = 3)
        val private = video(2, "$rootPath/private/secret.mp4", order = 2)
        val public2 = video(3, "$rootPath/b.mp4", order = 1)
        val lib = listOf(public2, private, public1)

        assertEquals(public1, AutoSkipNavigation.nextPublicInManualOrder(public2.id, lib, rootPath))
        assertEquals(public1, AutoSkipNavigation.nextPublicInManualOrder(private.id, lib, rootPath))
        assertNull(AutoSkipNavigation.nextPublicInManualOrder(public1.id, lib, rootPath))
    }

    @Test
    fun previousPublic_skipsPrivateInManualOrder() {
        val public1 = video(1, "$rootPath/a.mp4", order = 3)
        val private = video(2, "$rootPath/private/secret.mp4", order = 2)
        val public2 = video(3, "$rootPath/b.mp4", order = 1)
        val lib = listOf(public2, private, public1)

        assertEquals(public2, AutoSkipNavigation.previousPublicInManualOrder(public1.id, lib, rootPath))
        assertEquals(public2, AutoSkipNavigation.previousPublicInManualOrder(private.id, lib, rootPath))
        assertNull(AutoSkipNavigation.previousPublicInManualOrder(public2.id, lib, rootPath))
    }
}
