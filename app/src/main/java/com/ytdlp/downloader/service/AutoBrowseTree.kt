package com.ytdlp.downloader.service

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.ytdlp.downloader.R
import com.ytdlp.downloader.data.Video

/**
 * Android Auto browse hierarchy. Playable tracks must not hang directly off
 * the library root — AA expects root → folder → tracks (see androidx/media#1112).
 */
internal object AutoBrowseTree {

    const val ROOT_ID = "library_root"
    const val PLAYABLE_FOLDER_ID = "library_playable"

    fun isRoot(parentId: String): Boolean = parentId == ROOT_ID

    fun isPlayableFolder(parentId: String): Boolean = parentId == PLAYABLE_FOLDER_ID

    fun playableFolderItem(context: Context): MediaItem =
        MediaItem.Builder()
            .setMediaId(PLAYABLE_FOLDER_ID)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(context.getString(R.string.auto_browse_library))
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS)
                    .build(),
            )
            .build()

    fun playableChildren(context: Context, videos: List<Video>): List<MediaItem> =
        videos.map { PlaybackMediaMetadata.toPlayableMediaItem(context, it) }

    /** Full public queue in manual order for skip / browse play expansion. */
    fun expandToPlaylist(
        context: Context,
        videos: List<Video>,
        startVideoId: Long,
        startPositionMs: Long,
    ): MediaSessionPlaylist? {
        if (videos.isEmpty()) return null
        val index = videos.indexOfFirst { it.id == startVideoId }
        if (index < 0) return null
        val items = playableChildren(context, videos)
        return MediaSessionPlaylist(items, index, startPositionMs)
    }
}

internal data class MediaSessionPlaylist(
    val items: List<MediaItem>,
    val startIndex: Int,
    val startPositionMs: Long,
)
