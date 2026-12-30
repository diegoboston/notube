package com.ytdlp.downloader.service

import com.ytdlp.downloader.data.MoviesDir
import com.ytdlp.downloader.data.Video

/** Per-session player display mode for normal (non–audio-only) downloads. */
enum class PlaybackViewMode {
    FullAv,
    AudioOnly,
    MutedVideo,
}

/** Default mode when the user has not explicitly chosen one this session. */
fun defaultPlaybackViewMode(video: Video, rootPath: String): PlaybackViewMode = when {
    video.isAudioOnly -> PlaybackViewMode.AudioOnly
    MoviesDir.isPrivatePath(rootPath, video.filePath) -> PlaybackViewMode.MutedVideo
    else -> PlaybackViewMode.FullAv
}

fun volumeForMode(mode: PlaybackViewMode): Float = when (mode) {
    PlaybackViewMode.MutedVideo -> 0f
    PlaybackViewMode.FullAv,
    PlaybackViewMode.AudioOnly -> 1f
}

/**
 * Session override plus per-video defaults. Muted-video mode never applies
 * to audio-only rows (they have no mode toggle and must stay audible).
 */
fun resolvePlaybackViewMode(
    userChoice: PlaybackViewMode?,
    video: Video,
    rootPath: String,
): PlaybackViewMode {
    if (video.playOnly) return if (video.streamQuality == "AUDIO") {
        PlaybackViewMode.AudioOnly
    } else PlaybackViewMode.FullAv
    val chosen = userChoice ?: defaultPlaybackViewMode(video, rootPath)
    return if (video.isAudioOnly && chosen == PlaybackViewMode.MutedVideo) {
        PlaybackViewMode.AudioOnly
    } else {
        chosen
    }
}
