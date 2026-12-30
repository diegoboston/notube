package com.ytdlp.downloader.service

import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import com.ytdlp.downloader.App
import com.ytdlp.downloader.data.Bookmark
import com.ytdlp.downloader.data.LibraryFolder
import com.ytdlp.downloader.data.MoviesDir
import com.ytdlp.downloader.data.Video
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Process-lived bridge to the [PlaybackService]'s [MediaController].
 *
 * Each [com.ytdlp.downloader.ui.screens.PlayerScreen] used to build its
 * own controller and tear it down on dispose, which meant nothing in the
 * app could observe playback state once the player UI was off-screen —
 * that's why the history "now-playing" border never lit up after the user
 * navigated back. This hub binds **once**, lives for the life of the
 * process, and exposes the underlying session state as plain flows so any
 * screen can read it without managing a controller of its own.
 *
 * The actual bind is async (the service may not be running yet); failures
 * are non-fatal — we just stay unbound and the flows keep their default
 * values until [bind] eventually succeeds.
 *
 * The hub also drives **autoplay**: when the loaded item naturally reaches
 * the end ([Player.STATE_ENDED]), it waits [AUTOPLAY_DELAY_MS], looks up
 * the next video in manual order via [playableLibrary], and loads it on
 * the same controller so background audio keeps flowing without any UI.
 * The [autoplayEvents] flow notifies any visible PlayerScreen so it can
 * follow the new track instead of showing a stale title.
 *
 * The library snapshot also powers the **manual prev/next** controls
 * surfaced in the top-bar, the notification, and over Bluetooth: see
 * [skipToNext]/[skipToPrevious]. The ForwardingPlayer in
 * [PlaybackService] funnels every external skip request (notification
 * tap, MEDIA_NEXT/PREVIOUS keypress, MediaController call from this hub)
 * through the same lookup so all surfaces stay in sync.
 */
class PlaybackHub(
    private val appContext: Context,
    private val scope: CoroutineScope,
    playableLibrarySource: Flow<List<Video>>,
    libraryFoldersSource: Flow<List<LibraryFolder>>,
    bookmarksSource: Flow<List<Bookmark>>,
) {

    /**
     * Snapshot of the user's playable library in display order. Stays
     * synchronously readable from [nextOf]/[previousOf] (and from the
     * ForwardingPlayer running on the main thread inside the playback
     * service) so we never have to round-trip to Room while handling a
     * media-button event. Eagerly started so the first skip-next press
     * after process start has data to work with even if no UI is yet
     * collecting library state.
     */
    val playableLibrary: StateFlow<List<Video>> = playableLibrarySource
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val visibleStreamId = MutableStateFlow<Long?>(null)

    val libraryFolders: StateFlow<List<LibraryFolder>> = libraryFoldersSource
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    /**
     * START bookmark position per video id. Eager so skip / autoplay / session
     * loads can replace 0:00 without a Room round-trip on the main thread.
     * If a video has more than one START-labelled row, the earliest position
     * wins.
     */
    private val startPositionsMs: StateFlow<Map<Long, Long>> = bookmarksSource
        .map { bookmarks ->
            buildMap<Long, Long> {
                for (bookmark in bookmarks) {
                    if (!bookmark.isStartMarker()) continue
                    val pos = bookmark.positionMs.coerceAtLeast(0L)
                    val existing = this[bookmark.videoId]
                    if (existing == null || pos < existing) {
                        this[bookmark.videoId] = pos
                    }
                }
            }
        }
        .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    /** START origin for [videoId], or 0 if the video has no START bookmark. */
    fun startPositionFor(videoId: Long): Long = startPositionsMs.value[videoId] ?: 0L

    /**
     * END-bookmark position per video id, earliest row winning (mirrors
     * [startPositionsMs]). The playback watcher parks the playhead there
     * instead of letting the video run to its real credits: playback
     * "ends" at END and rolls over to the next video, or loops back to
     * START when [loopEnabled] is armed.
     */
    private val endPositionsMs: StateFlow<Map<Long, Long>> = bookmarksSource
        .map { endPositionsByVideoId(it) }
        .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    /** END boundary for [videoId], or 0 if the video has no END bookmark. */
    fun endPositionFor(videoId: Long): Long = endPositionsMs.value[videoId] ?: 0L

    /**
     * When true, reaching the END bookmark (or the natural end of the
     * video when it has no END bookmark) seeks back to START and keeps
     * playing instead of advancing to the next video. Session-scoped:
     * cleared by any media-item transition (prev/next/autoplay/exit),
     * mirroring how the player screen treats the loop as a property of
     * the video it was armed on.
     */
    private val _loopEnabled = MutableStateFlow(false)
    val loopEnabled: StateFlow<Boolean> = _loopEnabled.asStateFlow()

    /** Watcher job parking playback at the current video's END bookmark. */
    private var endWatchJob: Job? = null
    private var endTracker: EndBoundaryTracker? = null
    private var endTrackerVideoId: Long? = null
    private var endTrackerPositionMs = 0L

    /**
     * Where a fresh load should begin: saved resume if mid-track, otherwise
     * the START bookmark (or 0:00).
     */
    fun effectiveStartMs(video: Video): Long = resolveLoadStartMs(
        suppressResume = false,
        explicitStartMs = null,
        resumeMs = resumePositionFor(video),
        originMs = startPositionFor(video.id),
    )

    /** Android Auto browse + skip while a head-unit controller is connected. */
    private val androidAutoControllerCount = AtomicInteger(0)

    fun isAndroidAutoConnected(): Boolean = androidAutoControllerCount.get() > 0

    fun onAndroidAutoConnected() {
        androidAutoControllerCount.incrementAndGet()
    }

    fun onAndroidAutoDisconnected() {
        androidAutoControllerCount.updateAndGet { count -> (count - 1).coerceAtLeast(0) }
    }

    /** Completed public videos (unlisted excluded). */
    fun publicPlayableLibrary(): List<Video> {
        val root = moviesRootPath
        return playableLibrary.value.filter { video ->
            !MoviesDir.isPrivatePath(root, video.filePath)
        }
    }

    /** Folder-scoped public queue in manual order — matches in-app autoplay/skip. */
    fun autoBrowseQueueFor(currentId: Long?): List<Video> =
        PlaybackQueue.queueFor(currentId, publicPlayableLibrary(), moviesRootPath)

    private val _currentVideoId = MutableStateFlow<Long?>(null)
    /**
     * id of the loaded MediaItem (parsed from its `mediaId`), or null if
     * nothing is loaded. Stays set while the item is paused — the UI
     * highlight is meant to read "active video", not "actively playing".
     */
    val currentVideoId: StateFlow<Long?> = _currentVideoId.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    /**
     * User's explicit playback-mode choice for this session. When null,
     * [effectivePlaybackMode] falls back to [defaultPlaybackViewMode]
     * (private videos default to muted video).
     */
    private val _playbackViewMode = MutableStateFlow<PlaybackViewMode?>(null)
    val playbackViewMode: StateFlow<PlaybackViewMode?> = _playbackViewMode.asStateFlow()

    private val _lastOpenedVideoId = MutableStateFlow<Long?>(null)
    /**
     * Most recent video the user opened via the player this session. The
     * top-bar play button uses this when the controller has no current
     * media item but the user still wants to "resume the last thing".
     */
    val lastOpenedVideoId: StateFlow<Long?> = _lastOpenedVideoId.asStateFlow()

    /**
     * Whether a "next track" exists relative to whatever is currently
     * loaded (or, if nothing is loaded, the most recently opened video).
     * The top-bar button uses this to enable/disable itself; the
     * notification + Bluetooth surfaces always show their button and
     * silently no-op when this is false, so the user never feels their
     * tap was lost.
     */
    val hasNext: StateFlow<Boolean> = combine(_currentVideoId, _lastOpenedVideoId, playableLibrary) {
        cur, last, lib -> nextOfInternal(cur ?: last, lib) != null
    }.stateIn(scope, SharingStarted.Eagerly, false)

    val hasPrevious: StateFlow<Boolean> = combine(_currentVideoId, _lastOpenedVideoId, playableLibrary) {
        cur, last, lib -> previousOfInternal(cur ?: last, lib) != null
    }.stateIn(scope, SharingStarted.Eagerly, false)

    private val moviesRootPath: String
        get() = MoviesDir.root(appContext).absolutePath

    private fun nextOfInternal(currentId: Long?, library: List<Video>): Video? =
        PlaybackQueue.nextOf(currentId, library, moviesRootPath)

    private fun previousOfInternal(currentId: Long?, library: List<Video>): Video? =
        PlaybackQueue.previousOf(currentId, library, moviesRootPath)

    /**
     * One-shot stream of "playback transitioned to videoId" events,
     * emitted on autoplay and on any external skip-next/skip-previous
     * (notification button, Bluetooth headset button, MediaController).
     * Buffer is sized for one pending event with drop-oldest so an
     * emission is never lost mid-navigation, and so the buffer never
     * grows when nobody is collecting (e.g. user is on the history
     * screen during autoplay).
     */
    private val _autoplayEvents = MutableSharedFlow<Long>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val autoplayEvents: SharedFlow<Long> = _autoplayEvents.asSharedFlow()

    /**
     * When true, [autoplayEvents] are not emitted. Used while the player
     * route is leaving so a late [stopAndClearPlayback] / media teardown
     * cannot re-navigate into a blank player composable.
     */
    private val autoplayNavigationSuppressed = AtomicBoolean(false)

    fun suppressAutoplayNavigation() {
        autoplayNavigationSuppressed.set(true)
    }

    fun enableAutoplayNavigation() {
        autoplayNavigationSuppressed.set(false)
    }

    private fun emitAutoplayNavigation(videoId: Long) {
        if (autoplayNavigationSuppressed.get()) return
        _autoplayEvents.tryEmit(videoId)
    }

    private var controller: MediaController? = null
    private var bindAttempted: Boolean = false
    private var autoplayJob: Job? = null

    private val _mediaController = MutableStateFlow<MediaController?>(null)
    /** Shared session controller — PlayerScreen binds [PlayerView] to this. */
    val mediaController: StateFlow<MediaController?> = _mediaController.asStateFlow()

    /**
     * In-memory cache of the most recently observed playback position per
     * video id, in ms. PlayerScreen mirrors every poll into this map so a
     * subsequent open of the same video — including via autoplay or a
     * skip-next — can resume from the correct spot synchronously, without
     * having to wait for the throttled Room write from the previous
     * PlayerScreen instance to commit and the videos flow to re-emit.
     *
     * The DB row remains the long-term source of truth (so the position
     * survives an app restart). This cache just covers the gap between
     * "user finished watching" and "row reaches the next reader" inside
     * the same process lifetime.
     */
    private val resumePositionsMs: MutableMap<Long, Long> = ConcurrentHashMap()

    /**
     * When set, the next [ForwardingPlayer.setMediaItem] load skips resume
     * seeking so autoplay always starts the next track at 0:00.
     */
    private val suppressResumeForLoad = AtomicBoolean(false)

    fun shouldSuppressResume(): Boolean = suppressResumeForLoad.get()

    /** Run [block] while resume-on-load is disabled (autoplay). */
    fun withoutResume(block: () -> Unit) {
        suppressResumeForLoad.set(true)
        try {
            block()
        } finally {
            suppressResumeForLoad.set(false)
        }
    }

    /** Build the controller asynchronously. Idempotent. */
    fun bind() {
        if (bindAttempted) return
        bindAttempted = true
        runCatching {
            val token = SessionToken(
                appContext,
                ComponentName(appContext, PlaybackService::class.java)
            )
            val future = MediaController.Builder(appContext, token).buildAsync()
            future.addListener({
                val c = runCatching { future.get() }
                    .onFailure { Log.w(App.TAG, "PlaybackHub bind failed", it) }
                    .getOrNull() ?: return@addListener
                controller = c
                _mediaController.value = c
                _currentVideoId.value = c.currentMediaItem?.mediaId?.toLongOrNull()
                _isPlaying.value = c.isPlaying
                c.addListener(object : Player.Listener {
                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        val newId = mediaItem?.mediaId?.toLongOrNull()
                        endTracker = null
                        cancelPendingAutoplay()
                        // Any track swap — prev/next, autoplay, notification /
                        // Bluetooth / Android Auto control — ends the loop the
                        // user armed for the outgoing video. Seeks inside one
                        // item (the loop restart itself) don't fire this, so
                        // looping is unaffected.
                        setLoopEnabled(false)
                        _currentVideoId.value = newId
                        if (newId != null) {
                            emitAutoplayNavigation(newId)
                        }
                        refreshEndWatcher()
                    }
                    override fun onIsPlayingChanged(playing: Boolean) {
                        _isPlaying.value = playing
                        // Persist on pause so a force-stop / swipe-away after
                        // pausing still has a Room resume position (the
                        // throttled poll and "only while playing" background
                        // saver can miss that path).
                        if (!playing) {
                            flushCurrentPlaybackPosition()
                        }
                        refreshEndWatcher()
                    }
                    override fun onPlaybackStateChanged(state: Int) {
                        when (state) {
                            Player.STATE_ENDED -> handleNaturalEnd()
                            Player.STATE_IDLE -> {
                                // clearMediaItems() / stop() — nothing is loaded.
                                _currentVideoId.value = null
                                cancelPendingAutoplay()
                            }
                            else -> {
                                // Any non-ended state means we left STATE_ENDED
                                // (e.g. the user seeked back from the credits or
                                // hit play on a different item) — kill any
                                // pending autoplay timer so we don't clobber
                                // their selection 2s later.
                                cancelPendingAutoplay()
                            }
                        }
                        refreshEndWatcher()
                    }
                })
                // Bookmark edits do not emit player events. Update the active
                // range and keep a looping playhead inside its new bounds.
                scope.launch {
                    combine(startPositionsMs, endPositionsMs) { _, _ -> Unit }.collect {
                        withContext(Dispatchers.Main) {
                            if (_loopEnabled.value) snapPlayheadIntoLoop()
                            refreshEndWatcher()
                        }
                    }
                }
            }, MoreExecutors.directExecutor())
        }.onFailure { Log.w(App.TAG, "PlaybackHub bind setup failed", it) }
    }

    /**
     * Remember [videoId] as the most recently opened video. Called from
     * the player screen so the history's stop/play button can resume it
     * even after playback has been fully torn down.
     */
    fun markOpened(videoId: Long) {
        _lastOpenedVideoId.value = videoId
    }

    fun setPlaybackViewMode(mode: PlaybackViewMode) {
        _playbackViewMode.value = mode
        currentVideo()?.let { applyVolumeFor(it) }
    }

    /** Drop the session override so [defaultPlaybackViewMode] applies again. */
    fun clearPlaybackViewMode() {
        _playbackViewMode.value = null
    }

    /**
     * Fully tear down background playback: silence, pause, stop, and unload
     * the current media item. Used when switching main ↔ private library.
     */
    fun stopAndClearPlayback() {
        setLoopEnabled(false)
        cancelPendingAutoplay()
        flushCurrentPlaybackPosition()
        controller?.let { c ->
            c.volume = 0f
            c.pause()
            c.playWhenReady = false
            c.stop()
            c.clearMediaItems()
        }
    }

    /**
     * Mirror the controller's (or [player]'s) current position into the
     * in-memory resume cache and Room. Safe when nothing is loaded.
     * Call on pause, app background, and service teardown so cold reopen
     * can resume even when the periodic "playing only" saver never ran.
     *
     * Skips a raw position of 0 so prepare / pre-seek callbacks do not
     * overwrite a real resume value in Room.
     */
    fun flushCurrentPlaybackPosition(player: Player? = controller) {
        val snapshot = currentPositionSnapshot(player) ?: return
        rememberPosition(snapshot.videoId, snapshot.positionMs)
        persistLastPosition(snapshot.videoId, snapshot.positionMs)
    }

    /**
     * Same as [flushCurrentPlaybackPosition] but blocks until Room write
     * completes. Use from [PlaybackService.onTaskRemoved] / [onDestroy]
     * where the process may die before a fire-and-forget coroutine runs.
     */
    fun flushCurrentPlaybackPositionBlocking(player: Player? = controller) {
        val snapshot = currentPositionSnapshot(player) ?: return
        rememberPosition(snapshot.videoId, snapshot.positionMs)
        runCatching {
            kotlinx.coroutines.runBlocking(Dispatchers.IO) {
                (appContext.applicationContext as App).repository.setLastPosition(
                    snapshot.videoId,
                    snapshot.positionMs.coerceAtLeast(0L),
                )
            }
        }.onFailure { Log.w(App.TAG, "flushCurrentPlaybackPositionBlocking failed", it) }
    }

    private data class PositionSnapshot(val videoId: Long, val positionMs: Long)

    private fun currentPositionSnapshot(player: Player?): PositionSnapshot? {
        val p = player ?: return null
        if (p.mediaItemCount == 0) return null
        val videoId = p.currentMediaItem?.mediaId?.toLongOrNull() ?: return null
        val video = playableLibrary.value.find { it.id == videoId } ?: return null
        val raw = p.currentPosition.coerceAtLeast(0L)
        // Transient 0 during load must not clobber a saved mid-track resume.
        if (raw <= 0L) return null
        val pos = normalizedSavePositionMs(video, raw)
        return PositionSnapshot(videoId, pos)
    }

    fun effectivePlaybackMode(video: Video): PlaybackViewMode =
        resolvePlaybackViewMode(_playbackViewMode.value, video, moviesRootPath)

    /** True when the loaded (or last-opened) video is in muted-video mode. */
    fun isMuted(): Boolean {
        val video = currentVideo() ?: return false
        return effectivePlaybackMode(video) == PlaybackViewMode.MutedVideo
    }

    /** Pause when muted — used when leaving the player or the app. */
    fun stopPlaybackIfMuted() {
        if (!isMuted()) return
        controller?.let { c ->
            c.pause()
            c.playWhenReady = false
        }
    }

    fun applyVolumeFor(video: Video) {
        controller?.volume = volumeForMode(effectivePlaybackMode(video))
    }

    internal fun currentVideo(): Video? {
        val id = _currentVideoId.value ?: _lastOpenedVideoId.value ?: return null
        return playableLibrary.value.find { it.id == id }
    }

    /**
     * Record the current playback position for [videoId] so the next time
     * the same video is loaded — through the player UI, autoplay, a
     * skip-next press, or a Bluetooth headset — it resumes from there
     * even if the throttled Room write from the previous session hasn't
     * yet propagated through the videos flow.
     *
     * Cheap; this is invoked from the PlayerScreen's polling loop on
     * every position update.
     */
    fun rememberPosition(videoId: Long, positionMs: Long) {
        val video = playableLibrary.value.find { it.id == videoId }
        val normalized = if (video != null) normalizedSavePositionMs(video, positionMs) else positionMs
        if (normalized <= 0L) {
            resumePositionsMs.remove(videoId)
        } else {
            resumePositionsMs[videoId] = normalized
        }
    }

    /**
     * Position to persist or cache. Near-end positions are stored as 0 so a
     * finished video resumes from the beginning and history progress resets.
     */
    fun normalizedSavePositionMs(video: Video, positionMs: Long): Long {
        if (positionMs <= 0L) return 0L
        val durationMs = video.durationSec * 1000L
        if (durationMs > 0L && positionMs > durationMs - RESUME_END_MARGIN_MS) return 0L
        return positionMs
    }

    /**
     * Best-effort resume position for [video]: the in-memory cache wins
     * if it has a value (most-recent playback in this process), otherwise
     * we fall back to the persisted [Video.lastPositionMs] from the DB.
     * Returns 0 when the video is at/near the end so we don't drop the
     * user onto the credits.
     */
    fun resumePositionFor(video: Video): Long {
        val cached = resumePositionsMs[video.id]
        val raw = cached ?: video.lastPositionMs
        if (raw <= 0L) return 0L
        val durationMs = video.durationSec * 1000L
        // A position within RESUME_END_MARGIN_MS of the end is treated as
        // "already finished" — autoplay should start the next video from
        // the beginning (or the same video from 0 if the user replays it).
        if (durationMs > 0L && raw > durationMs - RESUME_END_MARGIN_MS) return 0L
        return raw
    }

    /** Toggle play/pause on the loaded item. No-op if nothing is loaded. */
    fun togglePlayPause() {
        val c = controller ?: return
        if (c.mediaItemCount == 0) return
        if (c.isPlaying) c.pause() else c.play()
    }

    /** Apply [semitones] immediately when [videoId] is the loaded track. */
    fun applyTransposeIfCurrent(videoId: Long, semitones: Int) {
        if (_currentVideoId.value != videoId) return
        controller?.let { PlaybackPitch.applyTo(it, semitones) }
    }

    /**
     * Skip to the next playable video, looking it up in [playableLibrary]
     * relative to whatever is currently loaded (or, if nothing is
     * loaded, the most recently opened video — same anchor [hasNext]
     * uses, so an enabled button is never a lie).
     *
     * We deliberately *don't* call `controller.seekToNextMediaItem()`
     * here. The ForwardingPlayer in [PlaybackService] augments
     * `getAvailableCommands()` with the skip commands so the
     * notification + Bluetooth surfaces work, but media3 1.4.1's
     * `ForwardingPlayer.ForwardingListener` forwards the *underlying*
     * ExoPlayer's `onAvailableCommandsChanged(availableCommands)`
     * callback unchanged. The session relays that parameter directly
     * to MediaControllers (see `MediaSessionImpl.PlayerListener`), so
     * the moment ExoPlayer fires that event — which happens on first
     * `prepare()` / playback-state transition — the controller's local
     * view of the command set drops `COMMAND_SEEK_TO_NEXT_MEDIA_ITEM`,
     * and `MediaController.seekToNextMediaItem()` silently no-ops at
     * its `isPlayerCommandAvailable` guard. The result was a top-bar
     * Next/Prev that worked on cold start and turned into a dead
     * button after any video had played, while notifications + BT
     * stayed fine (they reach the player through a session path that
     * reads `player.getAvailableCommands()` directly).
     *
     * Resolving the target ourselves and loading it via
     * `setMediaItem` mirrors [scheduleAutoplay] and bypasses the
     * controller's command check entirely, so the in-app skip works
     * regardless of which command set the controller currently
     * believes is in force.
     */
    /**
     * Skip to the next playable video. Returns the loaded track id, or null
     * when nothing is available. [routeAnchorId] is the player route's video
     * id when the UI is authoritative (in-app prev/next); when null the
     * controller's loaded item is used (notification / history bar).
     */
    fun skipToNext(routeAnchorId: Long? = null): Long? {
        setLoopEnabled(false)
        val c = controller ?: return null
        val anchor = routeAnchorId
            ?: c.currentMediaItem?.mediaId?.toLongOrNull()
            ?: _currentVideoId.value
            ?: _lastOpenedVideoId.value
        val next = nextOf(anchor) ?: return null
        loadOnController(c, next)
        return next.id
    }

    /**
     * Skip to the previous playable video. See [skipToNext] for why we
     * don't go through `controller.seekToPreviousMediaItem()`.
     * Returns the loaded track id, or the current anchor when rewinding to 0.
     */
    fun skipToPrevious(routeAnchorId: Long? = null): Long? {
        setLoopEnabled(false)
        val c = controller ?: return null
        val anchor = routeAnchorId
            ?: c.currentMediaItem?.mediaId?.toLongOrNull()
            ?: _currentVideoId.value
            ?: _lastOpenedVideoId.value
        val prev = previousOf(anchor) ?: run {
            // No predecessor: snap the current track back to START (or 0:00).
            val originId = anchor ?: c.currentMediaItem?.mediaId?.toLongOrNull()
            if (originId != null && c.currentMediaItem != null) {
                c.seekTo(startPositionFor(originId))
            }
            return anchor
        }
        loadOnController(c, prev)
        return prev.id
    }

    /** Load [video] on the shared session controller (player UI + skip). */
    fun loadVideo(video: Video) {
        val c = controller ?: return
        loadOnController(c, video)
    }

    private fun loadOnController(c: MediaController, video: Video) {
        // Skip / autoplay may have already loaded this item on the session
        // player (notification path) — avoid a second prepare/seek cycle.
        // Still seek when we're parked at 0 but have a resume position
        // (e.g. a prior load started at 0 and skipped Room resume).
        if (c.currentMediaItem?.mediaId == video.id.toString()) {
            val start = effectiveStartMs(video)
            if (start > 0L && c.currentPosition <= 0L) {
                c.seekTo(start)
            }
            emitAutoplayNavigation(video.id)
            return
        }
        val item = PlaybackMediaMetadata.toPlayableMediaItem(appContext, video)
        val start = effectiveStartMs(video)
        // Pass start into setMediaItem so the session start position is
        // authoritative (avoids racing a follow-up seek against start-at-0).
        if (start > 0L) {
            c.setMediaItem(item, start)
        } else {
            c.setMediaItem(item)
        }
        c.prepare()
        PlaybackPitch.applyTo(c, video.transposeSemitones)
        applyVolumeFor(video)
        c.playWhenReady = true
        emitAutoplayNavigation(video.id)
    }

    /**
     * Synchronously look up the next playable video relative to the given
     * id. Used by the ForwardingPlayer (which runs on the main thread and
     * cannot suspend) and internally by autoplay.
     */
    fun nextOf(currentId: Long?): Video? = nextOfInternal(currentId, playableLibrary.value)

    fun previousOf(currentId: Long?): Video? = previousOfInternal(currentId, playableLibrary.value)

    /**
     * Skip target for notification / Bluetooth / Android Auto. When Auto is
     * connected, never lands on a private video; folder-scoped public queues
     * are preserved when the current item is public.
     */
    fun nextForExternalSkip(currentId: Long?): Video? {
        if (!isAndroidAutoConnected()) return nextOf(currentId)
        val cur = currentId?.let { id -> playableLibrary.value.find { it.id == id } }
        val curIsPrivate = cur?.let { MoviesDir.isPrivatePath(moviesRootPath, it.filePath) } == true
        return if (curIsPrivate) {
            nextPublicInManualOrder(currentId)
        } else {
            nextOfInternal(currentId, publicPlayableLibrary())
        }
    }

    fun previousForExternalSkip(currentId: Long?): Video? {
        if (!isAndroidAutoConnected()) return previousOf(currentId)
        val cur = currentId?.let { id -> playableLibrary.value.find { it.id == id } }
        val curIsPrivate = cur?.let { MoviesDir.isPrivatePath(moviesRootPath, it.filePath) } == true
        return if (curIsPrivate) {
            previousPublicInManualOrder(currentId)
        } else {
            previousOfInternal(currentId, publicPlayableLibrary())
        }
    }

    /** Next public video after [currentId] in manual library order. */
    internal fun nextPublicInManualOrder(currentId: Long?): Video? =
        AutoSkipNavigation.nextPublicInManualOrder(currentId, playableLibrary.value, moviesRootPath)

    /** Previous public video before [currentId] in manual library order. */
    internal fun previousPublicInManualOrder(currentId: Long?): Video? =
        AutoSkipNavigation.previousPublicInManualOrder(currentId, playableLibrary.value, moviesRootPath)

    /**
     * Notify subscribers that playback has transitioned to [videoId].
     * Called by the ForwardingPlayer when a manual skip lands on a new
     * item, so the UI can follow the swap the same way it follows
     * autoplay.
     */
    fun emitTransition(videoId: Long) {
        emitAutoplayNavigation(videoId)
    }

    fun release() {
        _loopEnabled.value = false
        endWatchJob?.cancel()
        endWatchJob = null
        endTracker = null
        cancelPendingAutoplay()
        runCatching { controller?.release() }
        controller = null
        _mediaController.value = null
    }

    private fun cancelPendingAutoplay() {
        autoplayJob?.cancel()
        autoplayJob = null
    }

    /**
     * Wait [AUTOPLAY_DELAY_MS] and then advance to the next video in the
     * user's manually-ordered library, if any. Runs on the main dispatcher
     * because [MediaController] requires it.
     *
     * The job re-reads `currentMediaItem` after the delay rather than
     * capturing it up front, so a user-driven media change during the
     * pause naturally short-circuits — but the
     * "cancel-on-non-ENDED-state" listener above already handles that
     * case explicitly, so this is mostly defence in depth.
     */
    private fun scheduleAutoplay() {
        cancelPendingAutoplay()
        autoplayJob = scope.launch(Dispatchers.Main) {
            delay(AUTOPLAY_DELAY_MS)
            val c = controller ?: return@launch
            val currentId = c.currentMediaItem?.mediaId?.toLongOrNull() ?: return@launch
            // The just-finished video shouldn't keep its near-end position
            // hanging around — drop it from the cache so opening the same
            // video again starts from the top.
            resumePositionsMs.remove(currentId)
            persistLastPosition(currentId, 0L)
            advanceAutoplayFrom(currentId, c)
        }
    }

    /**
     * Load the video after [currentId] (if any) onto [c]. Shared by the
     * natural-end autoplay and the END-bookmark watcher so both roll over
     * with identical "start the next one from its top" semantics.
     */
    private fun advanceAutoplayFrom(currentId: Long, c: MediaController) {
        val next = nextOf(currentId) ?: return
        // Drop any cached resume position for the next video too —
        // autoplay is *deliberately* a "play from the top" transition,
        // matching how other media apps behave when they roll over
        // from one finished track to the next. The user can still
        // resume mid-video by opening it from the history list (which
        // reads its own saved position) — only this involuntary
        // forward step is normalised to START (or 0:00) so it
        // behaves the same way regardless of whether the next video
        // has been seen before. We clear the cache (not just skip
        // the seek) so any mid-autoplay PlayerScreen attach also
        // reads 0 from the hub and doesn't snap the seek bar back
        // to a stale value.
        resumePositionsMs.remove(next.id)
        // Past this point we're done suspending — setMediaItem/prepare/
        // play and the autoplayEvents emission all run synchronously on
        // the main thread, so no other listener callback can interleave
        // and cancel us mid-load.
        val item = PlaybackMediaMetadata.toPlayableMediaItem(appContext, next)
        val origin = startPositionFor(next.id)
        withoutResume {
            if (origin > 0L) {
                c.setMediaItem(item, origin)
            } else {
                c.setMediaItem(item)
            }
            c.prepare()
            PlaybackPitch.applyTo(c, next.transposeSemitones)
            applyVolumeFor(next)
            c.playWhenReady = true
        }
        emitAutoplayNavigation(next.id)
    }

    /**
     * The loaded track ran out on its own (no END bookmark cut it
     * short, or the END sits at/past the real credits). With the loop
     * armed the "end" is just a seam: seek back to START and keep
     * going. Otherwise hand over to the usual autoplay breather.
     */
    private fun handleNaturalEnd() {
        val c = controller
        val id = c?.currentMediaItem?.mediaId?.toLongOrNull()
        if (_loopEnabled.value && c != null && id != null) {
            c.seekTo(loopStartPositionMs(startPositionFor(id), endPositionFor(id)))
            c.play()
            return
        }
        scheduleAutoplay()
    }

    /** Arm/disarm the START→END loop for the loaded track. */
    fun setLoopEnabled(enabled: Boolean) {
        _loopEnabled.value = enabled
        if (enabled) {
            cancelPendingAutoplay()
            snapPlayheadIntoLoop()
        }
        refreshEndWatcher()
    }

    /**
     * Activating the loop while the playhead already sits at/past the
     * END bookmark jumps straight into the loop range (START) — "loop
     * on" should mean "start looping now", not "keep rolling to the
     * credits and loop next time around".
     */
    private fun snapPlayheadIntoLoop() {
        val c = controller ?: return
        val id = c.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        val endMs = endPositionFor(id)
        val startMs = loopStartPositionMs(startPositionFor(id), endMs)
        if (c.currentPosition < startMs || (endMs > 0L && c.currentPosition >= endMs) ||
            c.playbackState == Player.STATE_ENDED
        ) {
            endTracker?.onPosition(startMs)
            c.seekTo(startMs)
        }
    }

    /**
     * Keep the END-boundary watcher alive only while the loaded track is
     * actively playing AND has an END bookmark. Pause, teardown and
     * track swaps all funnel here (plus the END-map collector for
     * bookmarks edited without a player event).
     */
    private fun refreshEndWatcher() {
        val c = controller
        val id = c?.currentMediaItem?.mediaId?.toLongOrNull()
        val endMs = id?.let { endPositionFor(it) } ?: 0L
        if (c != null && id != null && endMs > 0L) {
            if (endTracker == null || endTrackerVideoId != id || endTrackerPositionMs != endMs) {
                endTrackerVideoId = id
                endTrackerPositionMs = endMs
                endTracker = EndBoundaryTracker(endMs, c.currentPosition.coerceAtLeast(0L))
            }
        } else {
            endTracker = null
        }
        val shouldWatch = c != null && c.isPlaying && id != null && endPositionFor(id) > 0L
        if (shouldWatch) {
            if (endWatchJob?.isActive != true) {
                endWatchJob = scope.launch(Dispatchers.Main) { watchEndBoundary() }
            }
        } else {
            endWatchJob?.cancel()
            endWatchJob = null
        }
    }

    /**
     * Poll the playhead while it rolls toward the current video's END
     * bookmark. ExoPlayer has no "position reached" callback, and a
     * MediaController can't install a playback-thread message, so this
     * small poll is the portable option; it only runs while playing.
     *
     * The [EndBoundaryTracker] hysteresis means marking an END bookmark
     * at (or behind) the live playhead never cuts the current pass
     * short — the boundary only fires once the playhead has been seen
     * below it and then reaches it, i.e. on the next pass through the
     * section, which mirrors how the START button only affects the
     * next load.
     */
    private suspend fun watchEndBoundary() {
        while (true) {
            delay(END_WATCH_POLL_MS)
            val c = controller ?: break
            val id = c.currentMediaItem?.mediaId?.toLongOrNull() ?: break
            val endMs = endPositionFor(id)
            if (endMs <= 0L) break
            val pos = c.currentPosition.coerceAtLeast(0L)
            val t = endTracker ?: continue
            if (!t.onPosition(pos)) continue
            if (_loopEnabled.value) {
                // Loop: snap back to START and keep rolling. The tracker
                // re-arms itself as soon as the playhead lands below END.
                val startMs = loopStartPositionMs(startPositionFor(id), endMs)
                // Re-arm synchronously: a seek can buffer and restart the watcher.
                t.onPosition(startMs)
                c.seekTo(startMs)
            } else {
                stopAtEndAndAdvance(c, id, endMs)
                return
            }
        }
    }

    /**
     * The playhead reached the END bookmark with the loop off: park
     * exactly on END, pause, and load the next video. With no successor,
     * playback stays paused at END.
     */
    private fun stopAtEndAndAdvance(c: MediaController, videoId: Long, endMs: Long) {
        cancelPendingAutoplay()
        c.pause()
        c.seekTo(endMs)
        // Same "finished" bookkeeping the natural-end path does: the
        // parked-at-END position must not survive as a resume point.
        resumePositionsMs.remove(videoId)
        persistLastPosition(videoId, 0L)
        advanceAutoplayFrom(videoId, c)
    }

    /** Persist resume position to Room (background / AA playback). */
    fun persistLastPosition(videoId: Long, positionMs: Long) {
        scope.launch(Dispatchers.IO) {
            runCatching {
                (appContext.applicationContext as App).repository.setLastPosition(
                    videoId,
                    positionMs.coerceAtLeast(0L),
                )
            }.onFailure { Log.w(App.TAG, "persistLastPosition failed", it) }
        }
    }

    companion object {
        /** Breather between videos so autoplay doesn't feel like a jump-cut. */
        private const val AUTOPLAY_DELAY_MS = 2_000L

        /** Poll cadence for the END-boundary watcher (only runs while playing). */
        internal const val END_WATCH_POLL_MS = 200L

        /** A reversed/empty range falls back to the beginning rather than seeking forever. */
        internal fun loopStartPositionMs(startMs: Long, endMs: Long): Long =
            if (endMs > 0L && startMs >= endMs) 0L else startMs.coerceAtLeast(0L)

        /**
         * Earliest END-bookmark position per video id. Pure so it can be
         * unit-tested without the flow plumbing around it.
         */
        internal fun endPositionsByVideoId(bookmarks: List<Bookmark>): Map<Long, Long> =
            buildMap<Long, Long> {
                for (bookmark in bookmarks) {
                    if (!bookmark.isEndMarker()) continue
                    val pos = bookmark.positionMs.coerceAtLeast(0L)
                    val existing = this[bookmark.videoId]
                    if (existing == null || pos < existing) {
                        this[bookmark.videoId] = pos
                    }
                }
            }

        /**
         * If the saved position is within this many milliseconds of the
         * end, treat the video as "finished" and start the next play
         * from the beginning instead of dropping the user onto the
         * credits. Mirrors the rule the PlayerScreen uses for fresh
         * opens.
         */
        const val RESUME_END_MARGIN_MS = 5_000L

        /**
         * Start position for a fresh load. [explicitStartMs] of null or
         * <= 0 means "use [resumeMs]"; when resume is also 0 (or
         * [suppressResume] is set), fall back to [originMs] — the START
         * bookmark, or 0:00 if the video has none.
         */
        fun resolveLoadStartMs(
            suppressResume: Boolean,
            explicitStartMs: Long?,
            resumeMs: Long,
            originMs: Long = 0L,
        ): Long = when {
            suppressResume -> originMs.coerceAtLeast(0L)
            explicitStartMs != null && explicitStartMs > 0L -> explicitStartMs
            resumeMs > 0L -> resumeMs
            else -> originMs.coerceAtLeast(0L)
        }

    }
}
