package com.ytdlp.downloader.service

import androidx.room.withTransaction
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.ytdlp.downloader.App
import com.ytdlp.downloader.data.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json

internal class StreamResolver(private val app: App) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    private val cache = StreamCache(app.applicationScope, extract = ::extract)

    suspend fun prefetch(url: String) { cache.get(url) }

    fun invalidate(url: String) = cache.invalidate(url)

    private suspend fun extract(url: String): ResolvedStream {
        withTimeout(30_000) { while (!app.ytDlpReady) delay(200) }
        val request = YoutubeDLRequest(url).apply {
            addOption("--extractor-args", "youtube:player_client=default,web_safari,android,ios")
            addOption("--no-playlist")
            addOption("--dump-single-json")
            addOption("--no-warnings")
        }
        val output = YoutubeDL.getInstance().execute(request, null, null).out
        val catalog = json.decodeFromString(StreamCatalog.serializer(), output)
        checkNotNull(catalog.audio()) { "No separate audio stream available" }
        return ResolvedStream(catalog, json.decodeFromString(VideoMetadataProbe.serializer(), output))
    }

    suspend fun resolve(video: Video): StreamCatalog {
        val (catalog, info) = cache.get(video.sourceUrl)
        if (video.title == video.sourceUrl) {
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
        return catalog
    }
}
