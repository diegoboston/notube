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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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
 */
class PlaybackHub(private val appContext: Context) {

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

    private var controller: MediaController? = null
    private var bindAttempted: Boolean = false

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
                        // STATE_IDLE means clearMediaItems() / stop() was called and
                        // the controller no longer has a loaded item.
                        if (state == Player.STATE_IDLE) {
                            _currentVideoId.value = null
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
        runCatching { controller?.release() }
        controller = null
    }
}
