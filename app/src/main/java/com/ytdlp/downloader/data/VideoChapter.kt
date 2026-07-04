package com.ytdlp.downloader.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One chapter marker saved from yt-dlp metadata at download time. */
@Serializable
data class StoredChapter(
    val startMs: Long,
    val title: String,
)

object VideoChapters {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(chapters: List<StoredChapter>): String =
        json.encodeToString(
            kotlinx.serialization.builtins.ListSerializer(StoredChapter.serializer()),
            chapters,
        )

    fun decode(raw: String?): List<StoredChapter> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString(
                kotlinx.serialization.builtins.ListSerializer(StoredChapter.serializer()),
                raw,
            )
        }.getOrDefault(emptyList())
    }
}

fun Video.parsedChapters(): List<StoredChapter> = VideoChapters.decode(chaptersJson)
