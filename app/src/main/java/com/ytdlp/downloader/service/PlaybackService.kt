package com.ytdlp.downloader.service

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.ytdlp.downloader.App
import com.ytdlp.downloader.MainActivity
import com.ytdlp.downloader.data.Video

/**
 * Hosts a long-lived [ExoPlayer] inside a [MediaSession] so playback can
 * continue when the activity is destroyed and so the system shows media
 * controls in the notification shade / lock screen / Bluetooth.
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
 */
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()

        val raw = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                /* handleAudioFocus = */ true
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000)
            .build()
            .apply {
                playWhenReady = false
                repeatMode = Player.REPEAT_MODE_OFF
            }

        // Reads the hub eagerly so the library snapshot is being collected
        // before the first media-button event reaches the ForwardingPlayer.
        val hub = (application as App).playback
        val player = QueueAwareForwardingPlayer(raw, hub)

        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val hub = (application as App).playback
        if (hub.isMuted()) {
            stopSelf()
            return
        }
        // If the user swipes the app away while paused, stop the service so
        // we don't linger as a zombie foreground process.
        val player = mediaSession?.player ?: return super.onTaskRemoved(rootIntent)
        if (!player.playWhenReady ||
            player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED
        ) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    /**
     * Pretends to the [MediaSession] that the wrapped player has a real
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
     * "Previous" applies the iOS-style 3-second rule: if the user is
     * far enough into the current track, the first press restarts it
     * and only the second press jumps to the previous track.
     */
    private class QueueAwareForwardingPlayer(
        player: Player,
        private val hub: PlaybackHub,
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

        private fun doSkipNext() {
            val cur = currentMediaItem?.mediaId?.toLongOrNull()
            val next = hub.nextOf(cur) ?: return
            loadVideo(next)
        }

        private fun doSkipPrevious() {
            // Match the platform convention: a "previous" press partway
            // through a track restarts that track; only when the user is
            // near the start (or has just opened the track) does it jump
            // to the actual previous item.
            if (currentMediaItem != null && currentPosition > REWIND_THRESHOLD_MS) {
                seekTo(0L)
                return
            }
            val cur = currentMediaItem?.mediaId?.toLongOrNull()
            val prev = hub.previousOf(cur) ?: run {
                // No previous track to jump to: just send the user back
                // to the start of the current item rather than no-oping
                // entirely, which would feel broken on a Bluetooth tap.
                if (currentMediaItem != null) seekTo(0L)
                return
            }
            loadVideo(prev)
        }

        private fun loadVideo(video: Video) {
            val item = MediaItem.Builder()
                .setUri(video.filePath)
                .setMediaId(video.id.toString())
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(video.displayTitle)
                        .setArtist(video.uploader ?: "")
                        .build()
                )
                .build()
            // setMediaItem / prepare / playWhenReady all forward to the
            // wrapped ExoPlayer. We then echo the transition through the
            // hub so the visible PlayerScreen swaps its route to the new
            // video without waiting for a separate listener round-trip.
            setMediaItem(item)
            prepare()
            // Resume from the last known position before flipping
            // playWhenReady, so a notification / Bluetooth skip lands the
            // user back at their previous spot in the next track instead
            // of always at 0:00 — mirrors PlaybackHub.loadOnController
            // and the autoplay path.
            val resume = hub.resumePositionFor(video)
            if (resume > 0L) seekTo(resume)
            PlaybackPitch.applyTo(this, video.transposeSemitones)
            hub.applyVolumeFor(video)
            playWhenReady = true
            hub.emitTransition(video.id)
        }

        companion object {
            private const val REWIND_THRESHOLD_MS = 3_000L
        }
    }
}
