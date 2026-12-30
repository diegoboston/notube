package com.ytdlp.downloader.service

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.ytdlp.downloader.App
import com.ytdlp.downloader.R
import com.ytdlp.downloader.data.MoviesDir
import com.ytdlp.downloader.data.Video
import java.io.File

/** Shared [MediaMetadata] for notifications, lock screen, BT, and Android Auto. */
object PlaybackMediaMetadata {

    fun build(context: Context, video: Video): MediaMetadata =
        buildMetadata(context, video, browsable = false, forAndroidAuto = false)

    /** Playable [MediaItem] for the session player and Android Auto browse tree. */
    fun toPlayableMediaItem(context: Context, video: Video): MediaItem =
        MediaItem.Builder()
            .setUri(playbackUri(context, video))
            .setMediaId(video.id.toString())
            .setMediaMetadata(
                buildMetadata(
                    context,
                    video,
                    browsable = false,
                    forAndroidAuto = isAndroidAutoConnected(context),
                ),
            )
            .build()

    private fun isAndroidAutoConnected(context: Context): Boolean {
        val app = context.applicationContext as? App ?: return false
        return app.playback.isAndroidAutoConnected()
    }

    private fun playbackUri(context: Context, video: Video): Uri {
        if (video.playOnly) return video.filePath.toUri()
        val path = video.filePath
        if (path.startsWith("content://") || path.startsWith("file://")) {
            return path.toUri()
        }
        val file = File(path)
        if (!file.isFile) return Uri.fromFile(file)
        // Legacy Android Auto controllers cannot open raw paths; grant a
        // content:// URI the head unit can read when starting from browse.
        return runCatching {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
        }.getOrElse { Uri.fromFile(file) }
    }

    private fun buildMetadata(
        context: Context,
        video: Video,
        browsable: Boolean,
        forAndroidAuto: Boolean,
    ): MediaMetadata {
        val moviesRoot = MoviesDir.root(context).absolutePath
        val isPrivate = MoviesDir.isPrivatePath(moviesRoot, video.filePath)
        val title = video.sessionTitle(
            moviesRoot,
            context.getString(R.string.session_untitled_title),
        )
        val builder = MediaMetadata.Builder()
            .setTitle(title)
            .setDisplayTitle(title)
            .setIsBrowsable(browsable)
            .setIsPlayable(!browsable)
            .setMediaType(
                if (forAndroidAuto || video.isAudioOnly) {
                    // Android Auto's legacy now-playing UI ignores VIDEO sessions.
                    MediaMetadata.MEDIA_TYPE_MUSIC
                } else {
                    MediaMetadata.MEDIA_TYPE_VIDEO
                },
            )
        if (!isPrivate) {
            val artist = video.uploader?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.auto_unknown_artist)
            builder.setArtist(artist)
            builder.setAlbumTitle(context.getString(R.string.app_name))
            // Phone notifications / lock screen can load our FileProvider URI.
            // Android Auto browse decodes embedded bytes; its legacy now-playing
            // UI prefers ALBUM_ART_URI and shows black when that URI fails, so
            // omit the URI for Auto and rely on embedded JPEG bytes only.
            if (!forAndroidAuto) {
                thumbnailUri(context, video)?.let { builder.setArtworkUri(it) }
            }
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
