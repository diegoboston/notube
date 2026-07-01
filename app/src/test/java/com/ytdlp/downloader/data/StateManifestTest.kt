package com.ytdlp.downloader.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class StateManifestTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun roundTrip_preservesFields() {
        val original = StateManifest(
            version = StateManifest.CURRENT_VERSION,
            savedAt = 1_700_000_000_000L,
            cacheSizeBytes = 5_000_000_000L,
            folders = listOf(
                ManifestFolder(
                    path = "/Movies/NoTube/Trip",
                    manualOrder = 100L,
                    isCollapsed = true,
                    accentColorArgb = 0xFF64B5F6.toInt(),
                ),
            ),
            videos = listOf(
                ManifestVideo(
                    sourceUrl = "https://example.com/watch?v=abc",
                    title = "Example",
                    durationSec = 120,
                    filePath = "/Movies/NoTube/example.mp4",
                    sizeBytes = 1_024L,
                    createdAt = 1_700_000_000_000L,
                    status = DownloadStatus.COMPLETE.name,
                    transposeSemitones = 2,
                    downloadQuality = VideoQuality.LOWEST.name,
                    videoWidthPx = 1920,
                    videoHeightPx = 1080,
                ),
            ),
            bookmarks = listOf(
                ManifestBookmark(
                    filePath = "/Movies/NoTube/example.mp4",
                    positionMs = 45_000L,
                    label = "Chorus",
                    createdAt = 1_700_000_000_100L,
                ),
            ),
            maxVideoHeightPx = 720,
            unlistedEnabled = true,
            showBulkSongCollapse = false,
            showShuffle = true,
            skipDurationSecAt1x = 3,
        )
        val parsed = json.decodeFromString(
            StateManifest.serializer(),
            json.encodeToString(StateManifest.serializer(), original),
        )
        assertEquals(original, parsed)
    }

    @Test
    fun decode_legacyManifestWithVideoQuality_ignoresRemovedField() {
        val legacy = """
            {
              "version": 1,
              "savedAt": 1,
              "cacheSizeBytes": 0,
              "videos": [],
              "videoQuality": "LOWEST"
            }
        """.trimIndent()
        val parsed = json.decodeFromString(StateManifest.serializer(), legacy)
        assertEquals(0, parsed.videos.size)
    }

    @Test
    fun decode_ignoresUnknownKeys() {
        val withExtra = """
            {
              "version": 1,
              "savedAt": 1,
              "cacheSizeBytes": 0,
              "videos": [],
              "futureField": true
            }
        """.trimIndent()
        val parsed = json.decodeFromString(StateManifest.serializer(), withExtra)
        assertEquals(1, parsed.version)
    }
}
