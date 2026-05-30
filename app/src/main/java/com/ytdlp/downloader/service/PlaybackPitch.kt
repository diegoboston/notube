package com.ytdlp.downloader.service

import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import kotlin.math.pow

/**
 * Maps per-song transpose (half-steps / semitones) onto ExoPlayer's pitch
 * factor while keeping playback speed at 1×.
 */
object PlaybackPitch {

    const val MIN_SEMITONES = -12
    const val MAX_SEMITONES = 12

    fun pitchFactor(semitones: Int): Float =
        2.0.pow(semitones.coerceIn(MIN_SEMITONES, MAX_SEMITONES) / 12.0).toFloat()

    fun applyTo(player: Player, semitones: Int) {
        applyWithSpeed(player, semitones, /* speed = */ 1f)
    }

    fun applyWithSpeed(player: Player, semitones: Int, speed: Float) {
        player.playbackParameters = PlaybackParameters(
            speed.coerceIn(0.25f, 4f),
            pitchFactor(semitones),
        )
    }
}
