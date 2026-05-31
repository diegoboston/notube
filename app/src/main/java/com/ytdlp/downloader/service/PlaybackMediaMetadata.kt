package com.ytdlp.downloader.service

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.ytdlp.downloader.R
import com.ytdlp.downloader.data.MoviesDir
import com.ytdlp.downloader.data.Video
import java.io.File

/** Shared [MediaMetadata] for notifications, lock screen, BT, and Android Auto. */
object PlaybackMediaMetadata {

    fun build(context: Context, video: Video): MediaMetadata =
        buildMetadata(context, video, browsable = false)

    /** Playable [MediaItem] for the session player and Android Auto browse tree. */
    fun toPlayableMediaItem(context: Context, video: Video): MediaItem =
        MediaItem.Builder()
            .setUri(playbackUri(video))
            .setMediaId(video.id.toString())
            .setMediaMetadata(buildMetadata(context, video, browsable = false))
            .build()

    private fun playbackUri(video: Video): Uri {
        val path = video.filePath
        return if (path.startsWith("content://") || path.startsWith("file://")) {
            path.toUri()
        } else {
            Uri.fromFile(File(path))
        }
    }

    private fun buildMetadata(context: Context, video: Video, browsable: Boolean): MediaMetadata {
        val moviesRoot = MoviesDir.root(context).absolutePath
        val isPrivate = MoviesDir.isPrivatePath(moviesRoot, video.filePath)
        val builder = MediaMetadata.Builder()
            .setTitle(
                video.sessionTitle(
                    moviesRoot,
                    context.getString(R.string.session_untitled_title),
                ),
            )
            .setIsBrowsable(browsable)
            .setIsPlayable(!browsable)
            .setMediaType(
                if (video.isAudioOnly) {
                    MediaMetadata.MEDIA_TYPE_MUSIC
                } else {
                    MediaMetadata.MEDIA_TYPE_VIDEO
                },
            )
        if (!isPrivate) {
            video.uploader?.takeIf { it.isNotBlank() }?.let { builder.setArtist(it) }
            thumbnailUri(context, video)?.let { builder.setArtworkUri(it) }
            // Android Auto uses a legacy platform controller that cannot read
            // our FileProvider content:// URIs; embed JPEG bytes instead.
            thumbnailBytes(video)?.let { bytes ->
                builder.setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
            }
        }
        if (video.durationSec > 0L) {
            builder.setDurationMs(video.durationSec * 1_000L)
        }
        return builder.build()
    }

    private fun thumbnailBytes(video: Video): ByteArray? {
        val path = video.thumbnailPath?.takeIf { it.isNotBlank() } ?: return null
        val file = File(path)
        if (!file.isFile) return null
        return runCatching { file.readBytes() }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    private fun thumbnailUri(context: Context, video: Video): Uri? {
        val path = video.thumbnailPath?.takeIf { it.isNotBlank() } ?: return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
        }.getOrNull()
    }
}
