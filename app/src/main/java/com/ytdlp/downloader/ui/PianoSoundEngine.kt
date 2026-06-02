package com.ytdlp.downloader.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Lightweight monophonic-per-note piano synthesis via [AudioTrack].
 * Independent of ExoPlayer — plays alongside video/audio playback.
 */
class PianoSoundEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val activeNotes = ConcurrentHashMap<Int, Job>()

    fun noteOn(midi: Int) {
        if (midi !in PianoLayout.MIN_MIDI..PianoLayout.MAX_MIDI) return
        activeNotes[midi]?.cancel()
        activeNotes[midi] = scope.launch {
            try {
                playNote(midi)
            } finally {
                activeNotes.remove(midi)
            }
        }
    }

    fun noteOff(midi: Int) {
        activeNotes.remove(midi)?.cancel()
    }

    fun release() {
        scope.cancel()
        activeNotes.clear()
    }

    private suspend fun playNote(midi: Int) {
        withContext(Dispatchers.IO) {
            val sampleRate = 44_100
            val frequency = PianoLayout.midiToHz(midi)
            val durationSec = 2.5f
            val samples = synthesizePiano(frequency, durationSec, sampleRate)
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        // Sonification mixes with ExoPlayer; USAGE_MEDIA would
                        // steal audio focus and pause background playback.
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(samples.size * Short.SIZE_BYTES)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            try {
                track.write(samples, 0, samples.size)
                track.play()
                val durationMs = samples.size * 1_000L / sampleRate
                delay(durationMs)
            } finally {
                if (track.state == AudioTrack.STATE_INITIALIZED) {
                    track.stop()
                }
                track.release()
            }
        }
    }

    private fun synthesizePiano(frequency: Float, durationSec: Float, sampleRate: Int): ShortArray {
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val envelope = exp(-3.2f * t / durationSec)
            var sample = 0.0
            sample += sin(2.0 * PI * frequency * t) * 0.55
            sample += sin(2.0 * PI * frequency * 2.0 * t) * 0.25
            sample += sin(2.0 * PI * frequency * 3.0 * t) * 0.12
            sample += sin(2.0 * PI * frequency * 4.0 * t) * 0.06
            out[i] = (sample * envelope * Short.MAX_VALUE * 0.35).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return out
    }
}

@Composable
fun rememberPianoSoundEngine(): PianoSoundEngine {
    val engine = remember { PianoSoundEngine() }
    DisposableEffect(engine) {
        onDispose { engine.release() }
    }
    return engine
}
