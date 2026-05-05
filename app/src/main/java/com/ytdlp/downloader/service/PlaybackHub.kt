package com.ytdlp.downloader.service

import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import com.ytdlp.downloader.App
import com.ytdlp.downloader.data.Video
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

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
 * the next video in manual order via [nextVideoAfter], and loads it on
 * the same controller so background audio keeps flowing without any UI.
 * The [autoplayEvents] flow notifies any visible PlayerScreen so it can
 * follow the new track instead of showing a stale title.
 */
class PlaybackHub(
    private val appContext: Context,
    private val scope: CoroutineScope,
    private val nextVideoAfter: suspend (currentId: Long) -> Video?,
) {

    private val _currentVideoId = MutableStateFlow<Long?>(null)
    /**
     * id of the loaded MediaItem (parsed from its `mediaId`), or null if
     * nothing is loaded. Stays set while the item is paused — the UI
     * highlight is meant to read "active video", not "actively playing".
     */
    val currentVideoId: StateFlow<Long?> = _currentVideoId.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _lastOpenedVideoId = MutableStateFlow<Long?>(null)
    /**
     * Most recent video the user opened via the player this session. The
     * top-bar play button uses this when the controller has no current
     * media item but the user still wants to "resume the last thing".
     */
    val lastOpenedVideoId: StateFlow<Long?> = _lastOpenedVideoId.asStateFlow()

    /**
     * One-shot stream of "autoplay just advanced to videoId" events. Buffer
     * is sized for one pending event with drop-oldest so an emission is
     * never lost mid-navigation, and so the buffer never grows when nobody
     * is collecting (e.g. user is on the history screen during autoplay).
     */
    private val _autoplayEvents = MutableSharedFlow<Long>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val autoplayEvents: SharedFlow<Long> = _autoplayEvents.asSharedFlow()

    private var controller: MediaController? = null
    private var bindAttempted: Boolean = false
    private var autoplayJob: Job? = null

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
                _currentVideoId.value = c.currentMediaItem?.mediaId?.toLongOrNull()
                _isPlaying.value = c.isPlaying
                c.addListener(object : Player.Listener {
                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        _currentVideoId.value = mediaItem?.mediaId?.toLongOrNull()
                    }
                    override fun onIsPlayingChanged(playing: Boolean) {
                        _isPlaying.value = playing
                    }
                    override fun onPlaybackStateChanged(state: Int) {
                        when (state) {
                            Player.STATE_ENDED -> scheduleAutoplay()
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
                    }
                })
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

    /** Toggle play/pause on the loaded item. No-op if nothing is loaded. */
    fun togglePlayPause() {
        val c = controller ?: return
        if (c.mediaItemCount == 0) return
        if (c.isPlaying) c.pause() else c.play()
    }

    fun release() {
        cancelPendingAutoplay()
        runCatching { controller?.release() }
        controller = null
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
            val next = nextVideoAfter(currentId) ?: return@launch
            // Past this point we're done suspending — setMediaItem/prepare/
            // play and the autoplayEvents emission all run synchronously on
            // the main thread, so no other listener callback can interleave
            // and cancel us mid-load.
            val item = MediaItem.Builder()
                .setUri(next.filePath)
                .setMediaId(next.id.toString())
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(next.title)
                        .setArtist(next.uploader ?: "")
                        .build()
                )
                .build()
            c.setMediaItem(item)
            c.prepare()
            c.playWhenReady = true
            _autoplayEvents.tryEmit(next.id)
        }
    }

    companion object {
        /** Breather between videos so autoplay doesn't feel like a jump-cut. */
        private const val AUTOPLAY_DELAY_MS = 2_000L
    }
}
