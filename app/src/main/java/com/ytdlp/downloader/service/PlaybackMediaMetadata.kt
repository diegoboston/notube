package com.ytdlp.downloader.service

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.media3.common.MediaMetadata
import com.ytdlp.downloader.R
import com.ytdlp.downloader.data.MoviesDir
import com.ytdlp.downloader.data.Video
import java.io.File

/** Shared [MediaMetadata] for notifications, lock screen, BT, and Android Auto. */
object PlaybackMediaMetadata {

    fun build(context: Context, video: Video): MediaMetadata {
        val moviesRoot = MoviesDir.root(context).absolutePath
        val builder = MediaMetadata.Builder()
            .setTitle(
                video.sessionTitle(
                    moviesRoot,
                    context.getString(R.string.session_untitled_title),
                ),
            )
        if (!MoviesDir.isPrivatePath(moviesRoot, video.filePath)) {
            thumbnailUri(context, video)?.let { builder.setArtworkUri(it) }
        }
        return builder.build()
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
