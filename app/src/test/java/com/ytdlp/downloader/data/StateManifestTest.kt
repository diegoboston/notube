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
            savedAt = 1_700_000_000_000L,
            cacheSizeBytes = 5_000_000_000L,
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
                ),
            ),
            videoQuality = VideoQuality.LOWEST.name,
        )
        val parsed = json.decodeFromString(
            StateManifest.serializer(),
            json.encodeToString(StateManifest.serializer(), original),
        )
        assertEquals(original, parsed)
    }

    @Test
    fun decode_legacyManifestWithoutVideoQuality_defaultsToBest() {
        val legacy = """
            {
              "version": 1,
              "savedAt": 1,
              "cacheSizeBytes": 0,
              "videos": []
            }
        """.trimIndent()
        val parsed = json.decodeFromString(StateManifest.serializer(), legacy)
        assertEquals(VideoQuality.BEST.name, parsed.videoQuality)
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
        assertEquals(StateManifest.CURRENT_VERSION, parsed.version)
    }
}
