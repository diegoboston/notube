package com.ytdlp.downloader.ui.screens

import android.content.ComponentName
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.ui.PlayerView
import com.google.common.util.concurrent.MoreExecutors
import com.ytdlp.downloader.data.Video
import com.ytdlp.downloader.service.PlaybackService
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    video: Video,
    onBack: () -> Unit,
    onPositionChanged: (Long, Long) -> Unit = { _, _ -> },
    onMarkOpened: (Long) -> Unit = {},
) {
    val context = LocalContext.current
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var audioOnly by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isBuffering by remember { mutableStateOf(true) }

    DisposableEffect(video.id) {
        // Tell the playback hub which video the user just opened so the
        // top-bar play button can resume it later, and so the history
        // border tracks the right row even before the underlying media
        // session has actually transitioned to the new MediaItem.
        onMarkOpened(video.id)

        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()

        future.addListener({
            val c = future.get()
            controller = c

            // Reuse the existing playback if the user is reopening the same
            // video they were already listening to (e.g. from background).
            val sameItem = c.currentMediaItem?.mediaId == video.id.toString()
            if (!sameItem) {
                val item = MediaItem.Builder()
                    .setUri(video.filePath)
                    .setMediaId(video.id.toString())
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(video.title)
                            .setArtist(video.uploader ?: "")
                            .build()
                    )
                    .build()
                c.setMediaItem(item)
                c.prepare()
                // Resume from where we left off last time. We treat positions
                // very close to the end as "finished" and start from the
                // beginning so the user isn't dropped onto the credits.
                val durationGuess = video.durationSec * 1000L
                val nearEnd = durationGuess > 0 &&
                    video.lastPositionMs > durationGuess - 5_000
                if (video.lastPositionMs > 0 && !nearEnd) {
                    c.seekTo(video.lastPositionMs)
                }
                c.playWhenReady = true
            }

            // Sync initial state.
            isPlaying = c.isPlaying
            durationMs = if (c.duration > 0) c.duration else 0L
            positionMs = c.currentPosition

            c.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }
                override fun onPlaybackStateChanged(state: Int) {
                    isBuffering = state == Player.STATE_BUFFERING
                    if (state == Player.STATE_READY) durationMs = c.duration
                }
            })
        }, MoreExecutors.directExecutor())

        onDispose {
            // Persist the final position before tearing the controller down
            // so reopening the video resumes precisely from where the user
            // left off — even if they backed out without pausing first.
            // Guard on mediaId because autoplay may have already advanced
            // the controller to the next video by the time this dispose
            // runs (the player screen is being recomposed *because of*
            // the autoplay-driven navigation), and the controller's
            // currentPosition would then belong to a different video.
            // Writing it to this row would clobber the watched-progress
            // strip and resume position for a video we just finished.
            controller?.let {
                if (it.currentMediaItem?.mediaId == video.id.toString()) {
                    val pos = it.currentPosition.coerceAtLeast(0L)
                    if (pos > 0L) onPositionChanged(video.id, pos)
                }
            }
            // Releasing the *controller* only severs the binding to the
            // MediaSessionService — the underlying player keeps running, so
            // audio continues with the screen off until the user explicitly
            // pauses or closes the notification. The App's long-lived
            // PlaybackHub keeps observing playback state across this dispose,
            // which is what keeps the history "now-playing" border lit.
            controller?.release()
            controller = null
        }
    }

    LaunchedEffect(controller) {
        var lastSavedMs = -1L
        while (controller != null) {
            controller?.let {
                // Once autoplay has advanced the underlying controller to a
                // different video, currentPosition/duration/isPlaying all
                // belong to the new track — mirroring them into this
                // screen's UI would jump the seek bar to 0:00 under the
                // wrong title, and persisting them under `video.id` would
                // overwrite the just-finished video's resume position
                // with a fresh 0. Skip until the route catches up to the
                // new video and a fresh PlayerScreen instance takes over.
                if (it.currentMediaItem?.mediaId == video.id.toString()) {
                    positionMs = it.currentPosition
                    if (it.duration > 0L) durationMs = it.duration
                    isPlaying = it.isPlaying
                    // Throttle disk writes to once every ~3s of new playback
                    // to keep the history list's progress bar responsive
                    // without hammering Room on every poll.
                    val pos = it.currentPosition.coerceAtLeast(0L)
                    if (kotlin.math.abs(pos - lastSavedMs) > 3_000L) {
                        onPositionChanged(video.id, pos)
                        lastSavedMs = pos
                    }
                }
            }
            delay(500)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        video.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    // Plain back: keeps audio playing from the notification.
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { audioOnly = !audioOnly }) {
                        Icon(
                            imageVector = if (audioOnly) Icons.Filled.Videocam else Icons.Filled.Headphones,
                            contentDescription = if (audioOnly) "Show video" else "Audio only"
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                if (audioOnly) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Filled.Headphones,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Audio-only mode — playback continues with the screen off.",
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                useController = false
                                player = controller
                            }
                        },
                        update = { view -> view.player = controller }
                    )
                    if (isBuffering) {
                        CircularProgressIndicator(color = Color.White)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Slider(
                    value = positionMs.coerceAtLeast(0L).toFloat(),
                    valueRange = 0f..(durationMs.coerceAtLeast(1L)).toFloat(),
                    onValueChange = { v -> controller?.seekTo(v.toLong()) }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(formatMs(positionMs), style = MaterialTheme.typography.labelSmall)
                    Text(formatMs(durationMs), style = MaterialTheme.typography.labelSmall)
                }
            }

            Spacer(Modifier.height(24.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalIconButton(
                    onClick = { controller?.seekBack() },
                    modifier = Modifier.size(56.dp)
                ) { Text("-10s") }

                FilledTonalIconButton(
                    onClick = {
                        val c = controller ?: return@FilledTonalIconButton
                        if (c.isPlaying) c.pause() else c.play()
                    },
                    modifier = Modifier.size(72.dp)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        modifier = Modifier.size(36.dp)
                    )
                }

                FilledTonalIconButton(
                    onClick = { controller?.seekForward() },
                    modifier = Modifier.size(56.dp)
                ) { Text("+10s") }
            }

            Spacer(Modifier.height(16.dp))

            if (!video.uploader.isNullOrBlank()) {
                Text(
                    video.uploader,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                "Stored at ${video.filePath}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
