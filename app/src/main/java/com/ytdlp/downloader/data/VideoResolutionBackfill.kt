package com.ytdlp.downloader.data

import com.ytdlp.downloader.util.MediaProbe
import java.io.File

internal object VideoResolutionBackfill {

    fun scannableVideos(videos: List<Video>): List<Video> =
        videos.filter { video ->
            !video.isAudioOnly &&
                video.downloadStatus == DownloadStatus.COMPLETE &&
                video.filePath.isNotBlank() &&
                File(video.filePath).isFile
        }

    fun backfillVideo(video: Video): Video? {
        if (video.isAudioOnly) return null
        val path = video.filePath.trim()
        if (path.isEmpty() || !File(path).isFile) return null
        val resolution = MediaProbe.videoResolution(path) ?: return null
        return video.copy(
            videoWidthPx = resolution.first,
            videoHeightPx = resolution.second,
        )
    }
}
