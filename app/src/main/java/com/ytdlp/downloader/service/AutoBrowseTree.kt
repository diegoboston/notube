package com.ytdlp.downloader.service

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.ytdlp.downloader.data.DownloadStatus
import com.ytdlp.downloader.data.LibraryFolder
import com.ytdlp.downloader.data.MoviesDir
import com.ytdlp.downloader.data.Video

/**
 * Android Auto browse hierarchy: app root → library folders → tracks.
 * Playable tracks must not hang directly off the library root (see
 * androidx/media#1112). [Main] is the unfiled NoTube root; user folders
 * mirror the phone history. Unlisted/private media is omitted.
 */
internal object AutoBrowseTree {

    const val ROOT_ID = "library_root"
    const val FOLDER_PREFIX = "folder:"

    fun isRoot(parentId: String): Boolean = parentId == ROOT_ID

    fun isFolder(parentId: String): Boolean = parentId.startsWith(FOLDER_PREFIX)

    fun folderMediaId(folderPath: String): String = FOLDER_PREFIX + folderPath

    fun parseFolderMediaId(mediaId: String): String? =
        mediaId.takeIf { it.startsWith(FOLDER_PREFIX) }?.removePrefix(FOLDER_PREFIX)

    data class BrowseFolder(
        val path: String,
        val title: String,
        val videoCount: Int,
    )

    data class BrowseTreeSnapshot(
        val folders: List<BrowseFolder>,
        val fingerprint: String,
    ) {
        val folderCount: Int get() = folders.size
    }

    private val videoSort = compareByDescending<Video> { it.manualOrder }.thenByDescending { it.id }

    fun browseTreeSnapshot(
        moviesRoot: String,
        folders: List<LibraryFolder>,
        videos: List<Video>,
        mainLabel: String,
    ): BrowseTreeSnapshot {
        val browsableFolders = orderedBrowsableFolders(moviesRoot, folders, videos, mainLabel)
        val fingerprint = browsableFolders.joinToString("\u0000") { folder ->
            val folderVideos = videosInFolder(moviesRoot, folder.path, videos)
            buildString {
                append(folder.path)
                append('|')
                append(folder.title)
                append('|')
                folderVideos.forEach { video ->
                    append(video.id)
                    append('|')
                    append(video.displayTitle)
                    append('|')
                    append(video.filePath)
                    append('|')
                    append(video.thumbnailPath)
                    append('|')
                    append(video.transposeSemitones)
                    append('|')
                    append(video.isAudioOnly)
                    append(';')
                }
            }
        }
        return BrowseTreeSnapshot(browsableFolders, fingerprint)
    }

    /** Non-empty public folders: Main first, then user folders in manual order. */
    fun orderedBrowsableFolders(
        moviesRoot: String,
        folders: List<LibraryFolder>,
        videos: List<Video>,
        mainLabel: String,
    ): List<BrowseFolder> {
        val publicComplete = publicCompleteVideos(moviesRoot, videos)
        val result = mutableListOf<BrowseFolder>()

        val mainVideos = publicComplete.filter { MoviesDir.isInRoot(moviesRoot, it.filePath) }
        if (mainVideos.isNotEmpty()) {
            result.add(BrowseFolder(moviesRoot, mainLabel, mainVideos.size))
        }

        folders.asSequence()
            .filter { folder ->
                folder.path != moviesRoot &&
                    !isPrivateFolder(moviesRoot, folder.path)
            }
            .sortedWith(compareByDescending<LibraryFolder> { it.manualOrder }.thenBy { it.path })
            .forEach { folder ->
                val count = publicComplete.count { video ->
                    MoviesDir.folderScopePath(moviesRoot, video.filePath) == folder.path
                }
                if (count > 0) {
                    result.add(BrowseFolder(folder.path, folder.displayName, count))
                }
            }

        val streams = publicComplete.count { it.playOnly }
        if (streams > 0) result.add(BrowseFolder(MoviesDir.STREAM_FOLDER, "play-only", streams))
        return result
    }

    fun folderBrowseItems(context: Context, folders: List<BrowseFolder>): List<MediaItem> =
        folders.map { folder ->
            MediaItem.Builder()
                .setMediaId(folderMediaId(folder.path))
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(folder.title)
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS)
                        .build(),
                )
                .build()
        }

    fun folderBrowseItem(context: Context, folder: BrowseFolder): MediaItem =
        folderBrowseItems(context, listOf(folder)).single()

    fun videosInFolder(
        moviesRoot: String,
        folderPath: String,
        videos: List<Video>,
    ): List<Video> =
        publicCompleteVideos(moviesRoot, videos)
            .filter { video ->
                MoviesDir.folderScopePath(moviesRoot, video.filePath) == folderPath
            }
            .sortedWith(videoSort)

    fun playableChildren(context: Context, videos: List<Video>): List<MediaItem> =
        videos.map { PlaybackMediaMetadata.toPlayableMediaItem(context, it) }

    /** Folder-scoped public queue in manual order for skip / browse play expansion. */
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

    private fun publicCompleteVideos(moviesRoot: String, videos: List<Video>): List<Video> =
        videos.filter { video ->
            video.downloadStatus == DownloadStatus.COMPLETE &&
                !MoviesDir.isPrivatePath(moviesRoot, video.filePath)
        }

    private fun isPrivateFolder(moviesRoot: String, folderPath: String): Boolean {
        val privatePath = MoviesDir.privateDirPath(moviesRoot)
        return folderPath == privatePath ||
            folderPath.startsWith("$privatePath${java.io.File.separator}")
    }
}

internal data class MediaSessionPlaylist(
    val items: List<MediaItem>,
    val startIndex: Int,
    val startPositionMs: Long,
)
