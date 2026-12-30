package com.ytdlp.downloader.service

import androidx.room.withTransaction
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.ytdlp.downloader.App
import com.ytdlp.downloader.data.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json

internal object StreamResolver {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    suspend fun resolve(app: App, video: Video): StreamCatalog {
        withTimeout(30_000) { while (!app.ytDlpReady) delay(200) }
        val request = YoutubeDLRequest(video.sourceUrl).apply {
            addOption("--extractor-args", "youtube:player_client=default,web_safari,android,ios")
            addOption("--no-playlist")
            addOption("--dump-single-json")
            addOption("--no-warnings")
        }
        val output = YoutubeDL.getInstance().execute(request, null, null).out
        val catalog = json.decodeFromString(StreamCatalog.serializer(), output)
        if (video.title == video.sourceUrl) {
            val info = json.decodeFromString(VideoMetadataProbe.serializer(), output)
            app.database.withTransaction {
                val changed = app.database.videoDao().setStreamMetadata(
                    video.id, info.resolvedTitle(), info.uploader, info.resolvedDurationSec(),
                    info.resolvedDescription(), info.resolvedChaptersJson(),
                    catalog.thumbnail?.takeIf { it.startsWith("https://") },
                )
                if (changed == 1) app.repository.addBookmarksFromDescription(
                    video.id, info.resolvedDescription(), info.resolvedDurationSec(),
                )
            }
        }
        checkNotNull(catalog.audio()) { "No separate audio stream available" }
        return catalog
    }
}
