package com.ytdlp.downloader.service

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.ytdlp.downloader.App
import com.ytdlp.downloader.MainActivity
import com.ytdlp.downloader.R
import com.ytdlp.downloader.data.MoviesDir
import com.ytdlp.downloader.data.Video
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Hosts a long-lived [ExoPlayer] inside a [MediaLibrarySession] so playback can
 * continue when the activity is destroyed and so the system shows media
 * controls in the notification shade / lock screen / Bluetooth / Android Auto.
 *
 * Audio keeps playing with the screen off automatically because the
 * service is foreground and `setHandleAudioBecomingNoisy(true)` is on.
 *
 * The raw [ExoPlayer] is wrapped in a [QueueAwareForwardingPlayer] so
 * **every** seek-to-next / seek-to-previous request — whether it comes
 * from the system notification, a Bluetooth headset's track-skip
 * keypress, or our own top-bar buttons — converges on the same lookup
 * against [PlaybackHub.playableLibrary]. Without that wrapper, the
 * underlying timeline only ever has a single [MediaItem], so
 * `hasNextMediaItem()` is false, the notification doesn't draw the
 * skip buttons, and headset taps no-op.
 *
 * [MediaLibraryService] (vs a plain [MediaSessionService]) exposes the
 * local library to Android Auto so the head unit can browse titles,
 * show now-playing metadata, and route skip keys to this session instead
 * of whichever app was last active (e.g. Spotify).
 */
class PlaybackService : MediaLibraryService() {

    private lateinit var streams: StreamPlayback
    private var mediaLibrarySession: MediaLibrarySession? = null

    private val libraryCallback = object : MediaLibrarySession.Callback {

        @OptIn(UnstableApi::class)
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val libSession = session as? MediaLibrarySession
            if (libSession != null && AndroidAuto.isCompanionOrAuto(libSession, controller)) {
                (application as App).playback.onAndroidAutoConnected()
            }
            // Android Auto binds as a legacy MediaBrowser; without library
            // commands it gets "No root for client … gearhead" and never
            // becomes the active session (metadata + skip keys stay on
            // whichever app was last, e.g. Spotify).
            return MediaSession.ConnectionResult.accept(
                MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS,
                MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS,
            )
        }

        override fun onDisconnected(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ) {
            val libSession = session as? MediaLibrarySession
            if (libSession != null && AndroidAuto.isCompanionOrAuto(libSession, controller)) {
                (application as App).playback.onAndroidAutoDisconnected()
            }
            super.onDisconnected(session, controller)
        }

        override fun onPostConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ) {
            val libSession = session as? MediaLibrarySession ?: return
            if (!AndroidAuto.isCompanionOrAuto(libSession, controller)) return
            publishLibraryChildrenIfNeeded()
            refreshNowPlayingMetadataForAuto()
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: MediaLibraryService.LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val root = MediaItem.Builder()
                .setMediaId(AutoBrowseTree.ROOT_ID)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(getString(R.string.app_name))
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                        .build(),
                )
                .build()
            return Futures.immediateFuture(LibraryResult.ofItem(root, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: MediaLibraryService.LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val hub = (application as App).playback
            val moviesRoot = MoviesDir.root(this@PlaybackService).absolutePath
            val items = when {
                AutoBrowseTree.isRoot(parentId) -> {
                    val snapshot = autoBrowseSnapshot(hub)
                    AutoBrowseTree.folderBrowseItems(this@PlaybackService, snapshot.folders)
                }
                AutoBrowseTree.isFolder(parentId) -> {
                    val folderPath = AutoBrowseTree.parseFolderMediaId(parentId)
                        ?: return Futures.immediateFuture(
                            LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE),
                        )
                    val videos = AutoBrowseTree.videosInFolder(
                        moviesRoot,
                        folderPath,
                        hub.playableLibrary.value,
                    )
                    AutoBrowseTree.playableChildren(this@PlaybackService, videos)
                }
                else -> return Futures.immediateFuture(
                    LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE),
                )
            }
            return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            when (mediaId) {
                AutoBrowseTree.ROOT_ID -> {
                    val root = MediaItem.Builder()
                        .setMediaId(AutoBrowseTree.ROOT_ID)
                        .setMediaMetadata(
                            MediaMetadata.Builder()
                                .setTitle(getString(R.string.app_name))
                                .setIsBrowsable(true)
                                .setIsPlayable(false)
                                .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                                .build(),
                        )
                        .build()
                    return Futures.immediateFuture(LibraryResult.ofItem(root, null))
                }
            }
            AutoBrowseTree.parseFolderMediaId(mediaId)?.let { folderPath ->
                val hub = (application as App).playback
                val snapshot = autoBrowseSnapshot(hub)
                val folder = snapshot.folders.find { it.path == folderPath }
                    ?: return Futures.immediateFuture(
                        LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE),
                    )
                return Futures.immediateFuture(
                    LibraryResult.ofItem(
                        AutoBrowseTree.folderBrowseItem(this@PlaybackService, folder),
                        null,
                    ),
                )
            }
            val videoId = mediaId.toLongOrNull()
                ?: return Futures.immediateFuture(
                    LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE),
                )
            val hub = (application as App).playback
            val video = hub.playableLibrary.value.find { it.id == videoId }
                ?: return Futures.immediateFuture(
                    LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE),
                )
            if (MoviesDir.isPrivatePath(MoviesDir.root(this@PlaybackService).absolutePath, video.filePath)) {
                return Futures.immediateFuture(
                    LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE),
                )
            }
            val item = PlaybackMediaMetadata.toPlayableMediaItem(this@PlaybackService, video)
            return Futures.immediateFuture(LibraryResult.ofItem(item, null))
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: MediaLibraryService.LibraryParams?,
        ): ListenableFuture<LibraryResult<Void>> {
            // Results are fetched via onGetSearchResult; this just acks the query.
            return Futures.immediateFuture(LibraryResult.ofVoid(params))
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: MediaLibraryService.LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val needle = query.trim().lowercase()
            val hub = (application as App).playback
            val items = if (needle.isEmpty()) {
                emptyList()
            } else {
                hub.publicPlayableLibrary().filter { video ->
                    video.displayTitle.lowercase().contains(needle) ||
                        video.uploader?.lowercase()?.contains(needle) == true
                }
            }.map { video ->
                PlaybackMediaMetadata.toPlayableMediaItem(this@PlaybackService, video)
            }
            return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
        }

        override fun onAddMediaItems(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
        ): ListenableFuture<List<MediaItem>> {
            val auto = isAutoController(session, controller)
            return Futures.immediateFuture(resolveMediaItems(mediaItems, publicOnly = auto))
        }

        override fun onSetMediaItems(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val auto = isAutoController(session, controller)
            // Playlist expansion is for Android Auto browse play only. In-app
            // MediaController loads must stay single-item so folder-scoped
            // prev/next and private/unlisted rows are not replaced by the
            // first public track in manual order.
            if (auto && mediaItems.size == 1) {
                maybeExpandSingleItemToPlaylist(mediaItems.first(), startIndex, startPositionMs)
                    ?.let { expanded ->
                        return Futures.immediateFuture(expanded)
                    }
            }
            val hub = (application as App).playback
            val resolved = resolveMediaItems(mediaItems, publicOnly = auto)
            val index = startIndex.coerceIn(0, (resolved.size - 1).coerceAtLeast(0))
            // In-app MediaController loads often pass startPositionMs = 0
            // ("reset to default"). Treat <= 0 as "use saved resume" so
            // cold reopen after pause doesn't wipe Room's lastPositionMs.
            val positionMs = if (auto || startPositionMs <= 0L) {
                resumePositionForMediaItem(hub, resolved.getOrNull(index)) ?: startPositionMs
            } else {
                startPositionMs
            }
            return Futures.immediateFuture(
                MediaSession.MediaItemsWithStartPosition(resolved, index, positionMs),
            )
        }

        private fun isAutoController(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): Boolean {
            val libSession = session as? MediaLibrarySession ?: return false
            return AndroidAuto.isCompanionOrAuto(libSession, controller)
        }

        @OptIn(UnstableApi::class)
        override fun onPlaybackResumption(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val hub = (application as App).playback
            val player = session.player
            val publicLibrary = hub.publicPlayableLibrary()
            val videoId = player.currentMediaItem?.mediaId?.toLongOrNull()
                ?: hub.currentVideoId.value
                ?: hub.lastOpenedVideoId.value
            val video = videoId?.let { id -> publicLibrary.find { it.id == id } }
                ?: return Futures.immediateFuture(
                    MediaSession.MediaItemsWithStartPosition(emptyList(), 0, 0L),
                )
            val positionMs = when {
                player.currentMediaItem?.mediaId == video.id.toString() && player.currentPosition > 0L ->
                    player.currentPosition
                else -> hub.effectiveStartMs(video)
            }
            val library = hub.autoBrowseQueueFor(video.id)
            val playlist = AutoBrowseTree.expandToPlaylist(
                this@PlaybackService,
                library,
                video.id,
                positionMs,
            ) ?: return Futures.immediateFuture(
                MediaSession.MediaItemsWithStartPosition(emptyList(), 0, 0L),
            )
            return Futures.immediateFuture(
                MediaSession.MediaItemsWithStartPosition(
                    playlist.items,
                    playlist.startIndex,
                    playlist.startPositionMs,
                ),
            )
        }

        private fun resolveMediaItems(
            mediaItems: List<MediaItem>,
            publicOnly: Boolean,
        ): List<MediaItem> {
            val hub = (application as App).playback
            val library = if (publicOnly) {
                hub.publicPlayableLibrary()
            } else {
                hub.playableLibrary.value
            }
            return mediaItems.mapNotNull { item ->
                val videoId = item.mediaId.toLongOrNull() ?: return@mapNotNull null
                val video = library.find { it.id == videoId } ?: return@mapNotNull null
                PlaybackMediaMetadata.toPlayableMediaItem(this@PlaybackService, video)
            }
        }

        /**
         * When Android Auto plays one browsed title, give it the full public
         * queue so skip-next/prev stay on this session instead of another app.
         */
        private fun maybeExpandSingleItemToPlaylist(
            mediaItem: MediaItem,
            startIndex: Int,
            startPositionMs: Long,
        ): MediaSession.MediaItemsWithStartPosition? {
            val videoId = mediaItem.mediaId.toLongOrNull() ?: return null
            val hub = (application as App).playback
            val library = hub.autoBrowseQueueFor(videoId)
            val video = library.find { it.id == videoId } ?: return null
            val startMs = hub.effectiveStartMs(video)
            val playlist = AutoBrowseTree.expandToPlaylist(
                this@PlaybackService,
                library,
                videoId,
                startMs,
            ) ?: return null
            return MediaSession.MediaItemsWithStartPosition(
                playlist.items,
                playlist.startIndex,
                playlist.startPositionMs,
            )
        }

        private fun resumePositionForMediaItem(hub: PlaybackHub, item: MediaItem?): Long? {
            val videoId = item?.mediaId?.toLongOrNull() ?: return null
            val video = hub.playableLibrary.value.find { it.id == videoId } ?: return null
            return hub.effectiveStartMs(video)
        }

    }

    private var lastAutoBrowseFingerprint: String? = null

    private fun autoBrowseSnapshot(hub: PlaybackHub): AutoBrowseTree.BrowseTreeSnapshot =
        AutoBrowseTree.browseTreeSnapshot(
            moviesRoot = MoviesDir.root(this).absolutePath,
            folders = hub.libraryFolders.value,
            videos = hub.playableLibrary.value,
            mainLabel = getString(R.string.folder_root_name),
        )

    private fun publishLibraryChildrenIfNeeded() {
        val session = mediaLibrarySession ?: return
        val hub = (application as App).playback
        val snapshot = autoBrowseSnapshot(hub)
        if (snapshot.fingerprint == lastAutoBrowseFingerprint) return
        lastAutoBrowseFingerprint = snapshot.fingerprint
        session.notifyChildrenChanged(AutoBrowseTree.ROOT_ID, snapshot.folderCount, null)
        for (folder in snapshot.folders) {
            session.notifyChildrenChanged(
                AutoBrowseTree.folderMediaId(folder.path),
                folder.videoCount,
                null,
            )
        }
    }

    /** Push MUSIC-type metadata + embedded art to the legacy Auto controller. */
    private fun refreshNowPlayingMetadataForAuto() {
        val session = mediaLibrarySession ?: return
        val player = session.player
        if (player.mediaItemCount == 0) return
        val index = player.currentMediaItemIndex
        val videoId = player.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        val hub = (application as App).playback
        val video = hub.playableLibrary.value.find { it.id == videoId } ?: return
        if (video.playOnly) return
        val refreshed = PlaybackMediaMetadata.toPlayableMediaItem(this, video)
        player.replaceMediaItem(index, refreshed)
    }

    override fun onCreate() {
        super.onCreate()

        val raw = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setSeekBackIncrementMs(5_000)
            .setSeekForwardIncrementMs(5_000)
            .build()
            .apply {
                playWhenReady = false
                repeatMode = Player.REPEAT_MODE_OFF
            }

        // Reads the hub eagerly so the library snapshot is being collected
        // before the first media-button event reaches the ForwardingPlayer.
        val hub = (application as App).playback
        streams = StreamPlayback(application as App, raw)
        val player = QueueAwareForwardingPlayer(raw, hub, this)

        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaLibrarySession = MediaLibrarySession.Builder(this, player, libraryCallback)
            .setSessionActivity(sessionActivity)
            .build()

        val app = application as App
        app.applicationScope.launch {
            combine(
                app.playback.playableLibrary,
                app.playback.libraryFolders,
            ) { _, _ -> Unit }.collectLatest {
                withContext(Dispatchers.Main) {
                    publishLibraryChildrenIfNeeded()
                }
            }
        }

        app.applicationScope.launch {
            while (true) {
                delay(BACKGROUND_POSITION_SAVE_MS)
                withContext(Dispatchers.Main) {
                    saveCurrentPlaybackPositionIfPlaying(app.playback)
                }
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? =
        mediaLibrarySession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val hub = (application as App).playback
        mediaLibrarySession?.player?.let { hub.flushCurrentPlaybackPositionBlocking(it) }
        if (hub.isMuted()) {
            stopSelf()
            return
        }
        // If the user swipes the app away while paused, stop the service so
        // we don't linger as a zombie foreground process.
        val player = mediaLibrarySession?.player ?: return super.onTaskRemoved(rootIntent)
        if (!player.playWhenReady ||
            player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED
        ) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        streams.release()
        val hub = (application as App).playback
        mediaLibrarySession?.player?.let { hub.flushCurrentPlaybackPositionBlocking(it) }
        mediaLibrarySession?.run {
            player.release()
            release()
            mediaLibrarySession = null
        }
        super.onDestroy()
    }

    /**
     * Pretends to the [MediaLibrarySession] that the wrapped player has a real
     * playlist, so the notification draws a "previous" / "next" button
     * and Bluetooth headsets' track-skip keys fire something useful.
     *
     * The single underlying timeline never actually grows — instead
     * every skip call is intercepted, the next/previous video is
     * resolved against the hub's library snapshot, and a fresh
     * [MediaItem] is loaded onto the same player. We notify the hub
     * after each skip so the in-app player route follows along, mirror
     * of the autoplay path.
     *
     * "Previous" always jumps to the previous playable video in the
     * library (same lookup as the in-app skip-previous button).
     */
    private class QueueAwareForwardingPlayer(
        player: Player,
        private val hub: PlaybackHub,
        private val service: PlaybackService,
    ) : ForwardingPlayer(player) {

        override fun getAvailableCommands(): Player.Commands {
            // The notification's skip buttons key off these commands; the
            // raw ExoPlayer with a one-item timeline doesn't advertise
            // them, so we add them back here.
            return super.getAvailableCommands().buildUpon()
                .add(Player.COMMAND_SEEK_TO_NEXT)
                .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                .build()
        }

        override fun isCommandAvailable(command: Int): Boolean {
            if (command == Player.COMMAND_SEEK_TO_NEXT ||
                command == Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM ||
                command == Player.COMMAND_SEEK_TO_PREVIOUS ||
                command == Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM
            ) return true
            return super.isCommandAvailable(command)
        }

        // The notification provider gates each skip button on
        // hasNextMediaItem / hasPreviousMediaItem in addition to the
        // commands above. We always claim true so the buttons show; the
        // skip handlers below silently no-op when the user is at the
        // boundary of their library.
        override fun hasNextMediaItem(): Boolean = true
        override fun hasPreviousMediaItem(): Boolean = true

        override fun seekToNext() = doSkipNext()
        override fun seekToNextMediaItem() = doSkipNext()
        override fun seekToPrevious() = doSkipPrevious()
        override fun seekToPreviousMediaItem() = doSkipPrevious()

        /**
         * Android Auto browse play uses [setMediaItems] with a full playlist;
         * collapse to a single hub-managed item so resume, skip, and phone UI
         * sync match the notification / headset path.
         */
        override fun setMediaItem(mediaItem: MediaItem) {
            loadFromMediaItem(mediaItem, startPositionMs = null)
        }

        override fun setMediaItem(mediaItem: MediaItem, resetPosition: Boolean) {
            loadFromMediaItem(mediaItem, if (resetPosition) null else currentPosition)
        }

        override fun setMediaItems(mediaItems: MutableList<MediaItem>, resetPosition: Boolean) {
            loadFromMediaItem(mediaItems.firstOrNull(), if (resetPosition) null else currentPosition)
        }

        override fun setMediaItem(mediaItem: MediaItem, startPositionMs: Long) {
            loadFromMediaItem(mediaItem, startPositionMs = startPositionMs)
        }

        override fun setMediaItems(mediaItems: MutableList<MediaItem>) {
            loadFromMediaItem(mediaItems.firstOrNull(), startPositionMs = null)
        }

        override fun setMediaItems(
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ) {
            val index = startIndex.coerceIn(0, (mediaItems.size - 1).coerceAtLeast(0))
            loadFromMediaItem(mediaItems.getOrNull(index), startPositionMs = startPositionMs)
        }

        private fun loadFromMediaItem(mediaItem: MediaItem?, startPositionMs: Long?) {
            if (mediaItem == null) return
            val videoId = mediaItem.mediaId.toLongOrNull()
            val video = videoId?.let { id -> hub.playableLibrary.value.find { it.id == id } }
            if (video != null) {
                loadVideo(video, startPositionMs)
            } else {
                super.setMediaItem(mediaItem)
                if (startPositionMs != null && startPositionMs > 0L) {
                    seekTo(startPositionMs)
                }
            }
        }

        private fun doSkipNext() {
            hub.setLoopEnabled(false)
            val cur = currentMediaItem?.mediaId?.toLongOrNull()
            val next = hub.nextForExternalSkip(cur) ?: return
            loadVideo(next)
        }

        private fun doSkipPrevious() {
            hub.setLoopEnabled(false)
            val cur = currentMediaItem?.mediaId?.toLongOrNull()
            val prev = hub.previousForExternalSkip(cur) ?: run {
                // No previous track: snap back to START (or 0:00).
                val originId = currentMediaItem?.mediaId?.toLongOrNull()
                if (originId != null) seekTo(hub.startPositionFor(originId))
                return
            }
            loadVideo(prev)
        }

        private fun loadVideo(video: Video, explicitStartMs: Long? = null) {
            val item = PlaybackMediaMetadata.toPlayableMediaItem(service, video)
            // setMediaItem / prepare / playWhenReady all forward to the
            // wrapped ExoPlayer. We then echo the transition through the
            // hub so the visible PlayerScreen swaps its route to the new
            // video without waiting for a separate listener round-trip.
            // Autoplay sets suppressResumeForLoad. A start of 0 (or null)
            // means "use saved resume", not "force beginning" — callers
            // that truly want 0:00 clear the cache / suppress resume.
            val start = PlaybackHub.resolveLoadStartMs(
                suppressResume = hub.shouldSuppressResume(),
                explicitStartMs = explicitStartMs,
                resumeMs = hub.resumePositionFor(video),
                originMs = hub.startPositionFor(video.id),
            )
            if (video.playOnly) {
                service.streams.load(video, start)
            } else {
                service.streams.clear()
                if (start > 0L) super.setMediaItem(item, start) else super.setMediaItem(item)
            }
            prepare()
            PlaybackPitch.applyTo(this, video.transposeSemitones)
            hub.applyVolumeFor(video)
            playWhenReady = true
            hub.markOpened(video.id)
            hub.emitTransition(video.id)
            if (hub.isAndroidAutoConnected()) {
                service.refreshNowPlayingMetadataForAuto()
            }
        }

    }

    private fun saveCurrentPlaybackPositionIfPlaying(hub: PlaybackHub) {
        val player = mediaLibrarySession?.player ?: return
        // Still require isPlaying for the periodic loop (cheap throttle while
        // idle). Pause / background / teardown use flush* instead.
        if (!player.isPlaying) return
        hub.flushCurrentPlaybackPosition(player)
    }

    companion object {
        /** Throttle Room writes during notification / Android Auto playback. */
        private const val BACKGROUND_POSITION_SAVE_MS = 3_000L
    }

}
