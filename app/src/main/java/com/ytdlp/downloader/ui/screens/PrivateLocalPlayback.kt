package com.ytdlp.downloader.ui.screens

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.ytdlp.downloader.data.Video
import com.ytdlp.downloader.service.PlaybackHub
import com.ytdlp.downloader.service.PlaybackMediaMetadata
import com.ytdlp.downloader.service.PlaybackPitch
import com.ytdlp.downloader.service.PlaybackViewMode
import com.ytdlp.downloader.service.volumeForMode

/**
 * In-app-only ExoPlayer for unlisted/private media. Never binds to
 * [com.ytdlp.downloader.service.PlaybackService], so no notification,
 * lock-screen controls, Bluetooth, or Android Auto session.
 */
internal object PrivateLocalPlayback {

    fun buildPlayer(context: Context): ExoPlayer =
        ExoPlayer.Builder(context)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                playWhenReady = false
                repeatMode = Player.REPEAT_MODE_OFF
            }

    fun load(
        context: Context,
        player: ExoPlayer,
        video: Video,
        hub: PlaybackHub,
        playbackMode: PlaybackViewMode,
        transposeSemitones: Int,
    ) {
        if (player.currentMediaItem?.mediaId == video.id.toString()) return
        val item = PlaybackMediaMetadata.toPlayableMediaItem(context, video)
        player.setMediaItem(item)
        player.prepare()
        val resume = hub.resumePositionFor(video)
        if (resume > 0L) player.seekTo(resume)
        PlaybackPitch.applyTo(player, transposeSemitones)
        player.volume = volumeForMode(playbackMode)
        player.playWhenReady = true
        hub.markPrivatePlaying(video.id)
    }

    fun tearDown(player: ExoPlayer, hub: PlaybackHub) {
        player.pause()
        player.playWhenReady = false
        player.stop()
        player.clearMediaItems()
        hub.markPrivatePaused()
    }
}
