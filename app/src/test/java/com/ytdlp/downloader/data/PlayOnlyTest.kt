package com.ytdlp.downloader.data

import com.ytdlp.downloader.service.AutoBrowseTree
import com.ytdlp.downloader.service.PlaybackViewMode
import com.ytdlp.downloader.service.resolvePlaybackViewMode
import com.ytdlp.downloader.ui.buildHistoryRowKeys
import com.ytdlp.downloader.ui.folderRowKey
import com.ytdlp.downloader.ui.videoRowKey
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class PlayOnlyTest {
    private val root = "/Movies/NoTube"
    private val key = MoviesDir.STREAM_PREFIX + "abc"
    private val video = Video(
        id = 7, title = "Concert", sourceUrl = "https://example.com/watch",
        filePath = key, thumbnailPath = null, uploader = null, durationSec = 120,
        createdAt = 1, sizeBytes = 0, streamQuality = "P720",
    )
    private val audio = StreamFormat("https://example.com/audio", "https", "mp4a", "none")
    private val low = StreamFormat("https://example.com/360", "https", "none", "avc1", 640, 360, 400.0)
    private val high = low.copy(width = 720, height = 1280, tbr = 1800.0)
    private val catalog = StreamCatalog(listOf(audio, high, low))

    @Test fun backgroundAndScreenOffAlwaysSuppressVideo() {
        for (quality in StreamQuality.entries) {
            assertFalse(quality.needsVideo(false, true))
            assertFalse(quality.needsVideo(true, false))
            assertFalse(quality.needsVideo(false, false))
            assertEquals(quality != StreamQuality.AUDIO, quality.needsVideo(true, true))
        }
    }

    @Test fun autoAdaptsWithinCapAndFixedChoicesStayIndependent() {
        assertEquals(high, catalog.video(StreamQuality.AUTO, 0, 5_000_000))
        assertEquals(low, catalog.video(StreamQuality.AUTO, 1080, 900_000))
        assertEquals(low, catalog.video(StreamQuality.P720, 360, 5_000_000))
        assertEquals(high, catalog.video(StreamQuality.P720, 1080, 900_000))
        assertNull(catalog.video(StreamQuality.AUDIO, 0, 5_000_000))
        assertEquals(audio, catalog.audio())
    }

    @Test fun muxedTracksCannotLeakVideoDuringAudioPlayback() {
        val combined = low.copy(acodec = "mp4a")
        val unavailable = StreamCatalog(listOf(combined, audio.copy(drm = true)))
        assertNull(unavailable.audio())
        assertNull(unavailable.video(StreamQuality.AUTO, 0, 5_000_000))
    }

    @Test fun streamSettingsAreIndependentOfSessionModes() {
        assertEquals(PlaybackViewMode.FullAv, resolvePlaybackViewMode(PlaybackViewMode.MutedVideo, video, root))
        assertEquals(PlaybackViewMode.AudioOnly,
            resolvePlaybackViewMode(PlaybackViewMode.FullAv, video.copy(streamQuality = "AUDIO"), root))
    }

    @Test fun virtualFolderIsBrowsableAndCollapsible() {
        val folder = LibraryFolder(MoviesDir.STREAM_FOLDER, 0)
        val keys = listOf(folderRowKey(root), folderRowKey(folder.path))
        assertEquals(keys + videoRowKey(7), buildHistoryRowKeys(listOf(video), listOf(folder), root))
        assertEquals(keys, buildHistoryRowKeys(listOf(video), listOf(folder.copy(isCollapsed = true)), root))
        assertEquals(folder.path, AutoBrowseTree.orderedBrowsableFolders(root, listOf(folder), listOf(video), "Main").single().path)
    }

    @Test fun reorderedStreamFolderSurvivesRebuildAndBackup() {
        val songs = LibraryFolder("$root/Songs", 10)
        val stream = LibraryFolder(MoviesDir.STREAM_FOLDER, 20, isCollapsed = true, accentColorArgb = 123)
        val local = video.copy(id = 8, filePath = "${songs.path}/song.mp4", streamQuality = null)
        val entries = listOf(local, video)
        val folders = listOf(songs, stream)
        val keys = buildHistoryRowKeys(entries, folders, root)
        assertEquals(listOf(folderRowKey(root), folderRowKey(stream.path), folderRowKey(songs.path), videoRowKey(8)), keys)
        assertEquals(listOf(stream.path, songs.path), com.ytdlp.downloader.ui.folderOrderFromKeys(keys, root))
        assertEquals(listOf(stream.path, songs.path),
            AutoBrowseTree.orderedBrowsableFolders(root, folders, entries, "Main").map { it.path })
        assertTrue(LibraryFolder.available(stream.path))
        assertFalse(LibraryFolder.available("$root/nonexistent"))
        val saved = ManifestFolder(stream.path, stream.manualOrder, stream.isCollapsed, stream.accentColorArgb)
        val encoded = Json.encodeToString(ManifestFolder.serializer(), saved)
        assertEquals(saved, Json.decodeFromString(ManifestFolder.serializer(), encoded))
    }

    @Test fun manifestRetainsStreamBookmarkAndPositionWithoutMediaFile() {
        val manifest = StateManifest(savedAt = 1, videos = listOf(
            ManifestVideo(sourceUrl = video.sourceUrl, title = video.title, durationSec = 120,
                filePath = key, sizeBytes = 0, createdAt = 1, status = video.status,
                streamQuality = video.streamQuality, lastPositionMs = 12345),
        ), bookmarks = listOf(ManifestBookmark(key, 1000, "Opening")))
        val saved = Json.encodeToString(StateManifest.serializer(), manifest)
        assertEquals(manifest, Json.decodeFromString(StateManifest.serializer(), saved))
    }
}
