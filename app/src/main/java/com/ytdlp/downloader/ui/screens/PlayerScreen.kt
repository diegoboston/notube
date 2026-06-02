package com.ytdlp.downloader.ui.screens

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Sd
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.ytdlp.downloader.ui.theme.NoTubeTheme
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.google.common.util.concurrent.MoreExecutors
import com.ytdlp.downloader.R
import com.ytdlp.downloader.data.Video
import com.ytdlp.downloader.data.VideoQuality
import com.ytdlp.downloader.ui.TopAppBarBackNavigation
import com.ytdlp.downloader.ui.PianoKeyboard
import com.ytdlp.downloader.service.PlaybackMediaMetadata
import com.ytdlp.downloader.service.PlaybackPitch
import com.ytdlp.downloader.service.PlaybackService
import com.ytdlp.downloader.service.PlaybackViewMode
import com.ytdlp.downloader.service.volumeForMode
import com.ytdlp.downloader.util.ThumbnailCapture
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    video: Video,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onBack: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    /**
     * Permanently remove [video] (DB row + on-disk media file). The
     * caller is also responsible for popping back to the history screen
     * — this composable doesn't know its host's navigation graph. We
     * stop the controller before invoking so playback isn't left
     * hanging on a file that's about to vanish.
     */
    onDelete: (Video) -> Unit = {},
    onPositionChanged: (Long, Long) -> Unit = { _, _ -> },
    onMarkOpened: (Long) -> Unit = {},
    /**
     * Returns the resume position the player should seek to before
     * starting [video], in milliseconds, or 0 to start from the
     * beginning. The default reads [Video.lastPositionMs] from the row
     * the screen was given, but the activity wires this up to the
     * PlaybackHub's in-memory cache so a freshly closed PlayerScreen
     * can hand its current position to the next instance synchronously,
     * without waiting for the throttled Room write to commit.
     */
    resolveResumePositionMs: (Video) -> Long = { it.lastPositionMs },
    /**
     * Mirror every poll into the hub's in-memory position cache so a
     * subsequent open of the same video — including via autoplay or a
     * notification skip — resumes from the right spot regardless of
     * Room write latency. Default no-ops keep this composable usable
     * outside the activity for previews.
     */
    onRememberPosition: (Long, Long) -> Unit = { _, _ -> },
    /** Persisted half-step transpose for this song; default 0. */
    transposeSemitones: Int = video.transposeSemitones,
    onTransposeChange: (Int) -> Unit = {},
    /** Session playback mode from PlaybackHub (private defaults to muted). */
    playbackMode: PlaybackViewMode,
    onPlaybackModeChange: (PlaybackViewMode) -> Unit = {},
    /** Persists a captured frame as this video's thumbnail. */
    onUpdateThumbnail: (Video, Bitmap) -> Unit = { _, bmp -> bmp.recycle() },
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var controller by remember { mutableStateOf<MediaController?>(null) }
    val showArtworkInsteadOfVideo = video.isAudioOnly ||
        playbackMode == PlaybackViewMode.AudioOnly
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isBuffering by remember { mutableStateOf(true) }
    // Natural aspect ratio of the loaded video (width / height, accounting
    // for non-square pixels). 16:9 is a sensible bootstrap so the player
    // box doesn't pop-resize on the first frame; the listener below
    // overwrites it as soon as media3 reports the real dimensions.
    var videoAspectRatio by remember { mutableFloatStateOf(16f / 9f) }
    var isFullscreen by remember { mutableStateOf(false) }
    var showFullscreenControls by remember { mutableStateOf(false) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var zoomOffsetX by remember { mutableFloatStateOf(0f) }
    var zoomOffsetY by remember { mutableFloatStateOf(0f) }
    var confirmDelete by remember { mutableStateOf(false) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    var isCapturingThumbnail by remember { mutableStateOf(false) }
    var confirmThumbnailUpdate by remember { mutableStateOf(false) }
    var pendingThumbnailFrame by remember { mutableStateOf<Bitmap?>(null) }

    fun dismissThumbnailPreview() {
        pendingThumbnailFrame?.recycle()
        pendingThumbnailFrame = null
        confirmThumbnailUpdate = false
    }

    fun commitThumbnail(frame: Bitmap) {
        onUpdateThumbnail(video, frame)
        pendingThumbnailFrame = null
        confirmThumbnailUpdate = false
    }

    fun captureThumbnailFrame() {
        if (video.isAudioOnly) {
            Toast.makeText(context, R.string.update_thumbnail_audio_only, Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            isCapturingThumbnail = true
            val frame = withContext(Dispatchers.Main) {
                if (!showArtworkInsteadOfVideo) {
                    playerViewRef?.let { ThumbnailCapture.fromPlayerView(it) }
                } else null
            } ?: withContext(Dispatchers.IO) {
                ThumbnailCapture.fromMediaFile(video.filePath, positionMs)
            }
            isCapturingThumbnail = false
            if (frame == null) {
                Toast.makeText(
                    context,
                    R.string.update_thumbnail_capture_failed,
                    Toast.LENGTH_SHORT,
                ).show()
                return@launch
            }
            val hasExisting = !video.thumbnailPath.isNullOrBlank() &&
                File(video.thumbnailPath).exists()
            if (hasExisting) {
                pendingThumbnailFrame?.recycle()
                pendingThumbnailFrame = frame
                confirmThumbnailUpdate = true
            } else {
                commitThumbnail(frame)
            }
        }
    }

    LaunchedEffect(isFullscreen) {
        if (!isFullscreen) {
            showFullscreenControls = false
            zoomScale = 1f
            zoomOffsetX = 0f
            zoomOffsetY = 0f
        }
    }

    // Hide fullscreen chrome after a few seconds while playing; keep it
    // up when paused so the user can read the scrubber position.
    LaunchedEffect(showFullscreenControls, isPlaying, isFullscreen) {
        if (!isFullscreen || !showFullscreenControls || !isPlaying) return@LaunchedEffect
        delay(4_000)
        showFullscreenControls = false
    }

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
                val item = PlaybackMediaMetadata.toPlayableMediaItem(context, video)
                c.setMediaItem(item)
                c.prepare()
                // Resume from the most-up-to-date position the activity can
                // give us. The default lambda just returns
                // `video.lastPositionMs` (the value Room knew about when the
                // navigation happened), but the activity overrides it to
                // consult PlaybackHub's in-memory cache first — that's
                // what makes "tap a half-watched video right after backing
                // out of it" reliable, since the throttled Room write may
                // not have committed yet. Positions very close to the end
                // are treated as "finished" and start from the beginning
                // so the user isn't dropped onto the credits.
                val candidate = resolveResumePositionMs(video).coerceAtLeast(0L)
                val durationGuess = video.durationSec * 1000L
                val nearEnd = durationGuess > 0 &&
                    candidate > durationGuess - 5_000
                if (candidate > 0L && !nearEnd) {
                    c.seekTo(candidate)
                }
                c.playWhenReady = true
            }

            PlaybackPitch.applyTo(c, transposeSemitones)
            c.volume = volumeForMode(playbackMode)

            // Sync initial state. `playbackState` is a one-shot snapshot —
            // listener callbacks below only fire on *changes*, so without
            // this read the spinner could remain visible forever when we
            // attach to an already-playing controller (state was already
            // STATE_READY by the time we registered, so we never received
            // the buffering→ready transition).
            isPlaying = c.isPlaying
            isBuffering = c.playbackState == Player.STATE_BUFFERING
            durationMs = if (c.duration > 0) c.duration else 0L
            positionMs = c.currentPosition
            // The controller may already know the dimensions if playback was
            // already running when we attached (e.g. screen reopened mid-
            // video) — pick those up immediately instead of waiting for the
            // next frame's onVideoSizeChanged.
            c.videoSize.takeIf { it.width > 0 && it.height > 0 }?.let {
                videoAspectRatio = it.naturalAspectRatio()
            }

            c.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                    // If the player is actually pushing samples, we are
                    // definitively not buffering anymore — clear the
                    // spinner even if we never received the explicit
                    // STATE_READY transition (some media3 paths skip it
                    // when reusing a prepared item).
                    if (playing) isBuffering = false
                }
                override fun onPlaybackStateChanged(state: Int) {
                    isBuffering = state == Player.STATE_BUFFERING
                    if (state == Player.STATE_READY) durationMs = c.duration
                }
                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    if (videoSize.width > 0 && videoSize.height > 0) {
                        videoAspectRatio = videoSize.naturalAspectRatio()
                    }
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
                    if (pos > 0L) {
                        onPositionChanged(video.id, pos)
                        // Update the in-memory cache too — this is the bit
                        // that makes "back out, immediately tap the same
                        // video" reliably resume even before the Room
                        // write commits.
                        onRememberPosition(video.id, pos)
                    }
                }
                if (playbackMode == PlaybackViewMode.MutedVideo &&
                    it.currentMediaItem?.mediaId == video.id.toString()
                ) {
                    it.pause()
                    it.playWhenReady = false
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

    LaunchedEffect(controller, transposeSemitones) {
        controller?.let { PlaybackPitch.applyTo(it, transposeSemitones) }
    }

    LaunchedEffect(controller, playbackMode) {
        controller?.volume = volumeForMode(playbackMode)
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
                    val pos = it.currentPosition.coerceAtLeast(0L)
                    // Always update the in-memory cache (cheap; just a
                    // map write on the hub). This is what subsequent
                    // PlayerScreen instances + autoplay/skip read from,
                    // so it has to be fresh on every tick.
                    onRememberPosition(video.id, pos)
                    // Throttle disk writes to once every ~3s of new playback
                    // to keep the history list's progress bar responsive
                    // without hammering Room on every poll.
                    if (kotlin.math.abs(pos - lastSavedMs) > 3_000L) {
                        onPositionChanged(video.id, pos)
                        lastSavedMs = pos
                    }
                }
            }
            delay(500)
        }
    }

    // Drive system-bar visibility from `isFullscreen` and unconditionally
    // restore it when the player screen leaves composition — otherwise
    // backing out while still fullscreen would leave the rest of the app
    // running edge-to-edge with no status bar.
    val view = LocalView.current
    LaunchedEffect(isFullscreen) {
        val window = view.context.findActivity()?.window ?: return@LaunchedEffect
        val insets = WindowCompat.getInsetsController(window, view)
        if (isFullscreen) {
            insets.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insets.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            insets.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    DisposableEffect(view) {
        onDispose {
            view.context.findActivity()?.window?.let { w ->
                WindowCompat.getInsetsController(w, view)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Back press in fullscreen exits fullscreen instead of leaving the
    // player — matches the behaviour every other video app on Android has.
    BackHandler(enabled = isFullscreen) { isFullscreen = false }

    Scaffold(
        topBar = {
            if (!isFullscreen) {
                TopAppBar(
                    title = {
                        Text(
                            video.displayTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    navigationIcon = {
                        // Plain back: keeps audio playing from the notification.
                        TopAppBarBackNavigation(onBack = onBack)
                    },
                    actions = {
                        // Audio-only rows have no video to reveal in the
                        // first place; hide the toggle so the only state is
                        // "thumbnail visible" rather than offering a button
                        // that flips to a perpetually-blank video pane.
                        if (!video.isAudioOnly) {
                            IconButton(onClick = {
                                onPlaybackModeChange(when (playbackMode) {
                                    PlaybackViewMode.FullAv -> PlaybackViewMode.AudioOnly
                                    PlaybackViewMode.AudioOnly -> PlaybackViewMode.MutedVideo
                                    PlaybackViewMode.MutedVideo -> PlaybackViewMode.FullAv
                                })
                            }) {
                                Icon(
                                    imageVector = when (playbackMode) {
                                        PlaybackViewMode.FullAv -> Icons.Filled.Videocam
                                        PlaybackViewMode.AudioOnly -> Icons.Filled.Headphones
                                        PlaybackViewMode.MutedVideo -> Icons.Filled.VolumeOff
                                    },
                                    contentDescription = when (playbackMode) {
                                        PlaybackViewMode.FullAv ->
                                            stringResource(R.string.playback_mode_full_av)
                                        PlaybackViewMode.AudioOnly ->
                                            stringResource(R.string.playback_mode_audio_only)
                                        PlaybackViewMode.MutedVideo ->
                                            stringResource(R.string.playback_mode_muted)
                                    },
                                )
                            }
                        }
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Delete video",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                )
            }
        }
    ) { padding ->
        // A vertical 9:16 source rendered at its natural aspect ratio is
        // taller than most phone screens, which used to push the seek bar
        // and transport row right off the bottom. We make the body
        // scrollable so the user can swipe down to reach the controls
        // (and back up to peek at the top of the frame). In fullscreen
        // the controls are hidden anyway and the video Box uses
        // `fillMaxSize()` — which is incompatible with a scroll container
        // that hands its child infinite height — so the scroll modifier
        // is only applied in the windowed mode.
        val scrollState = rememberScrollState()
        val columnModifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .let { if (isFullscreen) it else it.verticalScroll(scrollState) }
        Column(
            modifier = columnModifier,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // In fullscreen the video pane consumes all remaining vertical
            // space (weight=1f) so it grows past the rigid 16:9 tile.
            // Outside fullscreen we constrain it to the *natural* aspect
            // ratio of the source so 9:16 vertical clips and 21:9
            // ultrawides aren't squashed into a 16:9 letterbox.
            val playerBoxModifier = Modifier
                .fillMaxWidth()
                .background(Color.Black)
                .let {
                    if (isFullscreen) it.then(Modifier.fillMaxSize())
                    else it.aspectRatio(videoAspectRatio.coerceAtLeast(0.1f))
                }
            val zoomModifier = if (isFullscreen && !showArtworkInsteadOfVideo) {
                Modifier.graphicsLayer {
                    scaleX = zoomScale
                    scaleY = zoomScale
                    translationX = zoomOffsetX
                    translationY = zoomOffsetY
                }
            } else {
                Modifier
            }
            Box(
                modifier = playerBoxModifier.then(
                    if (isFullscreen) {
                        Modifier
                            .pointerInput(showFullscreenControls) {
                                detectTapGestures {
                                    if (!showFullscreenControls) showFullscreenControls = true
                                }
                            }
                            .then(
                                if (!showArtworkInsteadOfVideo) {
                                    Modifier.pointerInput(Unit) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            val newScale = (zoomScale * zoom).coerceIn(1f, 5f)
                                            zoomScale = newScale
                                            if (newScale > 1f) {
                                                zoomOffsetX += pan.x
                                                zoomOffsetY += pan.y
                                            } else {
                                                zoomOffsetX = 0f
                                                zoomOffsetY = 0f
                                            }
                                        }
                                    }
                                } else {
                                    Modifier
                                },
                            )
                    } else {
                        Modifier
                    },
                ),
                contentAlignment = Alignment.Center,
            ) {
                if (showArtworkInsteadOfVideo) {
                    // For audio-only downloads (and the manual artwork
                    // mode on regular videos) we want the same visual the
                    // user sees in the history list: the poster art,
                    // full-bleed inside the player frame. ExoPlayer keeps
                    // decoding audio in the background regardless of what's
                    // drawn here. Falls back to a headphones glyph when no
                    // thumbnail is on disk (older orphan-imported audio rows).
                    if (!video.thumbnailPath.isNullOrBlank()) {
                        AsyncImage(
                            model = video.thumbnailPath,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Filled.Headphones,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(64.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Audio-only — playback continues with the screen off.",
                                color = Color.White,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                } else {
                    AndroidView(
                        modifier = Modifier.fillMaxSize().then(zoomModifier),
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                useController = false
                                // FIT preserves the source aspect ratio; in
                                // tandem with the natural-ratio Box above
                                // there should be no visible black bars at
                                // all in non-fullscreen mode. In fullscreen
                                // FIT keeps the safe behaviour of showing
                                // the full frame with whatever bars are
                                // necessary instead of cropping content.
                                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                player = controller
                                playerViewRef = this
                            }
                        },
                        update = { v ->
                            v.player = controller
                            playerViewRef = v
                        },
                    )
                    if (isBuffering) {
                        CircularProgressIndicator(color = Color.White)
                    }
                }

                if (isFullscreen && showFullscreenControls) {
                    FullscreenPlayerOverlay(
                        positionMs = positionMs,
                        durationMs = durationMs,
                        isPlaying = isPlaying,
                        onSeek = { controller?.seekTo(it) },
                        onScrubFraction = { fraction ->
                            controller?.let { applyPreciseScrub(it, transposeSemitones, fraction) }
                        },
                        onScrubEnd = {
                            controller?.let { PlaybackPitch.applyTo(it, transposeSemitones) }
                        },
                        onPlayPause = {
                            val c = controller ?: return@FullscreenPlayerOverlay
                            if (c.isPlaying) c.pause() else c.play()
                        },
                        onExitFullscreen = { isFullscreen = false },
                        onDismiss = { showFullscreenControls = false },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                // Fullscreen toggle — windowed mode only; in fullscreen the
                // overlay's exit button (or Back) dismisses immersive view.
                if (!isFullscreen) {
                    IconButton(
                        onClick = { isFullscreen = true },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fullscreen,
                            contentDescription = "Enter full screen",
                            tint = Color.White,
                        )
                    }
                }
            }

            // Below-the-video chrome is hidden in fullscreen; tap the video
            // to surface a seek bar + play/pause overlay (auto-hides while
            // playing). Notification + Bluetooth controls still work.
            if (!isFullscreen) {
                Spacer(Modifier.height(16.dp))

                PlayerSeekBar(
                    positionMs = positionMs,
                    durationMs = durationMs,
                    onSeek = { controller?.seekTo(it) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Prev / next route through the same MediaSession path
                    // the notification + Bluetooth use, so all surfaces stay
                    // in sync. Buttons disable themselves at the boundaries
                    // of the library, mirroring the top-bar's behaviour.
                    FilledTonalIconButton(
                        onClick = onSkipPrevious,
                        enabled = hasPrevious,
                        modifier = Modifier.size(56.dp)
                    ) {
                        Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous video")
                    }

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

                    FilledTonalIconButton(
                        onClick = onSkipNext,
                        enabled = hasNext,
                        modifier = Modifier.size(56.dp)
                    ) {
                        Icon(Icons.Filled.SkipNext, contentDescription = "Next video")
                    }
                }

                Spacer(Modifier.height(8.dp))

                PlayerToolsSection(
                    semitones = transposeSemitones,
                    onSemitonesChange = onTransposeChange,
                    onScrubFraction = { fraction ->
                        controller?.let { applyPreciseScrub(it, transposeSemitones, fraction) }
                    },
                    onScrubEnd = {
                        controller?.let { PlaybackPitch.applyTo(it, transposeSemitones) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(16.dp))

                if (!video.isAudioOnly) {
                    OutlinedButton(
                        onClick = { captureThumbnailFrame() },
                        enabled = !isCapturingThumbnail && controller != null,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) {
                        if (isCapturingThumbnail) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.update_thumbnail_capturing))
                        } else {
                            Text(stringResource(R.string.update_thumbnail))
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                PlayerStorageFooter(
                    video = video,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Filled.Delete, contentDescription = null) },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = {
                Text(stringResource(R.string.delete_confirm_body, video.title))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        // Tear playback down before the row + file vanish so
                        // the controller isn't left holding a media item it
                        // can no longer read. This also flips the hub into
                        // STATE_IDLE, which clears `currentVideoId` and lets
                        // the dispose's "save position" guard short-circuit
                        // — we don't want a final position write hitting a
                        // row that's about to be deleted.
                        controller?.let { c ->
                            c.stop()
                            c.clearMediaItems()
                        }
                        onDelete(video)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text(stringResource(R.string.delete_confirm_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (confirmThumbnailUpdate) {
        val newFrame = pendingThumbnailFrame
        if (newFrame != null) {
            ThumbnailReplaceDialog(
                currentPath = video.thumbnailPath,
                newFrame = newFrame,
                onConfirm = { commitThumbnail(newFrame) },
                onDismiss = { dismissThumbnailPreview() },
            )
        } else {
            confirmThumbnailUpdate = false
        }
    }
}

@Composable
private fun ThumbnailReplaceDialog(
    currentPath: String?,
    newFrame: Bitmap,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.update_thumbnail_confirm_title)) },
        text = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ThumbnailPreviewColumn(
                    label = stringResource(R.string.update_thumbnail_current),
                    model = currentPath,
                    modifier = Modifier.weight(1f),
                )
                ThumbnailPreviewColumn(
                    label = stringResource(R.string.update_thumbnail_new),
                    model = newFrame,
                    modifier = Modifier.weight(1f),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.update_thumbnail_confirm_yes))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun ThumbnailPreviewColumn(
    label: String,
    model: Any?,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (model != null) {
                AsyncImage(
                    model = model,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
        }
    }
}

@Composable
private fun PlayerToolsSection(
    semitones: Int,
    onSemitonesChange: (Int) -> Unit,
    onScrubFraction: (Float) -> Unit,
    onScrubEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.padding(horizontal = 12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(
            Modifier
                .padding(horizontal = 6.dp, vertical = 4.dp),
        ) {
            PreciseSeekControl(
                onScrubFraction = onScrubFraction,
                onScrubEnd = onScrubEnd,
                wrapInCard = false,
                showTitle = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
            TransposePlayerSection(
                semitones = semitones,
                onSemitonesChange = onSemitonesChange,
                embedded = true,
                modifier = Modifier.fillMaxWidth(),
            )
            CollapsiblePlayerSection(
                title = stringResource(R.string.piano_keyboard_label),
                wrapInCard = false,
                modifier = Modifier.fillMaxWidth(),
            ) {
                PianoKeyboard(
                    modifier = Modifier.fillMaxWidth(),
                    embedded = true,
                )
            }
        }
    }
}

@Composable
private fun CollapsiblePlayerSection(
    title: String,
    modifier: Modifier = Modifier,
    wrapInCard: Boolean = true,
    titleSuffix: @Composable (RowScope.() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    val inner = @Composable {
        Column(
            Modifier
                .animateContentSize()
                .then(
                    if (wrapInCard) {
                        Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    } else {
                        Modifier.padding(top = 4.dp)
                    },
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    titleSuffix?.invoke(this)
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess
                    else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) {
                        stringResource(R.string.collapse_section)
                    } else {
                        stringResource(R.string.expand_section)
                    },
                    modifier = Modifier.size(22.dp),
                )
            }
            if (expanded) {
                Spacer(Modifier.height(2.dp))
                content()
            }
        }
    }

    if (wrapInCard) {
        Card(
            modifier = modifier.padding(horizontal = 12.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        ) {
            inner()
        }
    } else {
        Box(modifier.fillMaxWidth()) {
            inner()
        }
    }
}

private val PlayerSeekFeedbackLabelWidth = 52.dp
private val TransposeValueLabelWidth = 36.dp
private val PlayerDragTrackHeight = 4.dp
private val PlayerDragCenterMarkHeight = 6.dp
private val PlayerDragCenterMarkWidth = 3.dp

@Composable
private fun FixedWidthValueLabel(
    text: String,
    width: Dp,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    highlight: Boolean = false,
) {
    Text(
        text = text,
        modifier = modifier.width(width),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = if (highlight) MaterialTheme.colorScheme.primary else color,
        textAlign = TextAlign.Start,
        maxLines = 1,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerCompactSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    steps: Int = 0,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        steps = steps,
        modifier = modifier,
        thumb = {
            SliderDefaults.Thumb(
                interactionSource = interactionSource,
                modifier = Modifier.size(width = 4.dp, height = 8.dp),
            )
        },
    )
}

@Composable
private fun TransposePlayerSection(
    semitones: Int,
    onSemitonesChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    embedded: Boolean = false,
) {
    fun clamp(value: Int) = value.coerceIn(PlaybackPitch.MIN_SEMITONES, PlaybackPitch.MAX_SEMITONES)

    val row = @Composable {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (embedded) Modifier else Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                stringResource(R.string.transpose_label),
                style = MaterialTheme.typography.titleSmall,
            )
            FixedWidthValueLabel(
                text = formatTransposeValue(semitones),
                width = TransposeValueLabelWidth,
            )
            IconButton(
                onClick = { onSemitonesChange(clamp(semitones - 1)) },
                enabled = semitones > PlaybackPitch.MIN_SEMITONES,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    Icons.Filled.Remove,
                    contentDescription = stringResource(R.string.transpose_down),
                    modifier = Modifier.size(18.dp),
                )
            }
            PlayerCompactSlider(
                value = semitones.toFloat(),
                onValueChange = { v -> onSemitonesChange(clamp(v.roundToInt())) },
                valueRange =
                    PlaybackPitch.MIN_SEMITONES.toFloat()..PlaybackPitch.MAX_SEMITONES.toFloat(),
                steps = PlaybackPitch.MAX_SEMITONES - PlaybackPitch.MIN_SEMITONES - 1,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = { onSemitonesChange(clamp(semitones + 1)) },
                enabled = semitones < PlaybackPitch.MAX_SEMITONES,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = stringResource(R.string.transpose_up),
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(
                onClick = { onSemitonesChange(0) },
                enabled = semitones != 0,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.transpose_reset),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }

    if (embedded) {
        Box(modifier.fillMaxWidth()) { row() }
    } else {
        Card(
            modifier = modifier.padding(horizontal = 12.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        ) {
            row()
        }
    }
}

private fun formatTransposeValue(semitones: Int): String = when {
    semitones > 0 -> "+$semitones"
    else -> semitones.toString()
}

/** Playback speed for positive fine-seek fraction. */
internal fun preciseSeekForwardSpeed(fraction: Float): Float? {
    if (fraction <= 0.05f) return null
    val t = ((fraction - 0.05f) / 0.95f).coerceIn(0f, 1f)
    return when {
        t < 1f / 6f -> 0.125f
        t < 2f / 6f -> 0.25f
        t < 3f / 6f -> 0.5f
        t < 4f / 6f -> 1f
        t < 5f / 6f -> 2f
        else -> 3f
    }
}

/** Rewind rate (seconds of timeline per second held) for negative fine-seek fraction. */
internal fun preciseSeekRewindSecPerSec(fraction: Float): Float? {
    if (fraction >= -0.05f) return null
    val t = ((-fraction - 0.05f) / 0.95f).coerceIn(0f, 1f)
    return when {
        t < 0.25f -> 0.25f
        t < 0.5f -> 0.5f
        t < 0.75f -> 2f
        else -> 5f
    }
}

/** Live label for [PreciseSeekControl] while dragging (null = centred / idle). */
internal fun formatPreciseSeekFeedback(fraction: Float): String? {
    preciseSeekForwardSpeed(fraction)?.let { speed ->
        return when (speed) {
            0.125f -> "⅛×"
            0.25f -> "¼×"
            0.5f -> "½×"
            1f -> "1×"
            2f -> "2×"
            3f -> "3×"
            else -> "${speed}×"
        }
    }
    preciseSeekRewindSecPerSec(fraction)?.let { sec ->
        return when (sec) {
            0.25f -> "−¼ s"
            0.5f -> "−½ s"
            2f -> "−2 sec"
            5f -> "−5 sec"
            else -> "−$sec sec"
        }
    }
    return null
}

/**
 * Fine seek: drag right for stepped playback speed, drag left to step
 * backward by seeking (ExoPlayer cannot play in reverse).
 */
private fun applyPreciseScrub(controller: Player, semitones: Int, fraction: Float) {
    when {
        fraction > 0f -> {
            if (!controller.isPlaying) controller.play()
            val speed = preciseSeekForwardSpeed(fraction) ?: return
            PlaybackPitch.applyWithSpeed(controller, semitones, speed)
        }
        fraction < 0f -> {
            PlaybackPitch.applyTo(controller, semitones)
            val secPerSec = preciseSeekRewindSecPerSec(fraction) ?: return
            val speedMsPerSec = (-secPerSec * 1_000L).toLong()
            val target = (controller.currentPosition + (speedMsPerSec * 0.05).toLong())
                .coerceIn(0L, controller.duration.coerceAtLeast(1L))
            if (target != controller.currentPosition) controller.seekTo(target)
        }
        else -> PlaybackPitch.applyTo(controller, semitones)
    }
}

/** Horizontal drag bar: offset from centre sets scrub speed or rewind-by-seek. */
@Composable
private fun PreciseSeekControl(
    onScrubFraction: (Float) -> Unit,
    onScrubEnd: () -> Unit,
    modifier: Modifier = Modifier,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    cardHorizontalPadding: Dp = 12.dp,
    wrapInCard: Boolean = true,
    showTitle: Boolean = true,
) {
    val density = LocalDensity.current
    val maxOffsetPx = with(density) { 100.dp.toPx() }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    val currentFraction = (dragOffsetPx / maxOffsetPx).coerceIn(-1f, 1f)
    val currentFeedback = if (isDragging) {
        formatPreciseSeekFeedback(currentFraction).orEmpty()
    } else {
        ""
    }

    LaunchedEffect(isDragging) {
        if (!isDragging) return@LaunchedEffect
        while (isDragging) {
            val fraction = (dragOffsetPx / maxOffsetPx).coerceIn(-1f, 1f)
            onScrubFraction(fraction)
            delay(50)
        }
    }

    val dragBar = @Composable {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .pointerInput(maxOffsetPx) {
                    detectDragGestures(
                        onDragStart = { isDragging = true },
                        onDragEnd = {
                            isDragging = false
                            dragOffsetPx = 0f
                            onScrubEnd()
                        },
                        onDragCancel = {
                            isDragging = false
                            dragOffsetPx = 0f
                            onScrubEnd()
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            dragOffsetPx = (dragOffsetPx + dragAmount.x)
                                .coerceIn(-maxOffsetPx, maxOffsetPx)
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(PlayerDragTrackHeight)
                    .background(
                        contentColor.copy(alpha = 0.25f),
                        RoundedCornerShape(2.dp),
                    ),
            )
            Box(
                Modifier
                    .width(PlayerDragCenterMarkWidth)
                    .height(PlayerDragCenterMarkHeight)
                    .background(contentColor.copy(alpha = 0.5f)),
            )
            val thumbOffsetPx = dragOffsetPx.roundToInt()
            Box(
                Modifier
                    .offset { IntOffset(thumbOffsetPx, 0) }
                    .size(14.dp)
                    .background(
                        if (isDragging) MaterialTheme.colorScheme.primary
                        else contentColor.copy(alpha = 0.7f),
                        CircleShape,
                    ),
            )
        }
    }

    val body = @Composable {
        if (showTitle) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    stringResource(R.string.precise_seek_label),
                    style = MaterialTheme.typography.titleSmall,
                )
                FixedWidthValueLabel(
                    text = currentFeedback,
                    width = PlayerSeekFeedbackLabelWidth,
                    color = contentColor,
                    highlight = isDragging && currentFraction > 0f,
                )
                Box(Modifier.weight(1f)) {
                    dragBar()
                }
            }
        } else {
            dragBar()
        }
    }

    if (wrapInCard) {
        Card(
            modifier = modifier.padding(horizontal = cardHorizontalPadding),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        ) {
            Column(Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
                body()
            }
        }
    } else {
        Column(modifier = modifier) {
            body()
        }
    }
}

@Composable
private fun PlayerSeekBar(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Column(modifier = modifier) {
        PlayerCompactSlider(
            value = positionMs.coerceAtLeast(0L).toFloat(),
            valueRange = 0f..(durationMs.coerceAtLeast(1L)).toFloat(),
            onValueChange = { v -> onSeek(v.toLong()) },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(formatMs(positionMs), style = MaterialTheme.typography.labelSmall, color = contentColor)
            Text(formatMs(durationMs), style = MaterialTheme.typography.labelSmall, color = contentColor)
        }
    }
}

@Composable
private fun FullscreenPlayerOverlay(
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    onSeek: (Long) -> Unit,
    onScrubFraction: (Float) -> Unit,
    onScrubEnd: () -> Unit,
    onPlayPause: () -> Unit,
    onExitFullscreen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        // Tap the video area (not the controls) to hide the overlay.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { onDismiss() }
                },
        )
        IconButton(
            onClick = onExitFullscreen,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp),
        ) {
            Icon(
                Icons.Filled.FullscreenExit,
                contentDescription = "Exit full screen",
                tint = Color.White,
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f)),
                    )
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            PreciseSeekControl(
                onScrubFraction = onScrubFraction,
                onScrubEnd = onScrubEnd,
                contentColor = Color.White,
                cardHorizontalPadding = 0.dp,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            )
            PlayerSeekBar(
                positionMs = positionMs,
                durationMs = durationMs,
                onSeek = onSeek,
                contentColor = Color.White,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                FilledTonalIconButton(
                    onClick = onPlayPause,
                    modifier = Modifier.size(72.dp),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        modifier = Modifier.size(36.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerStorageFooter(video: Video, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val qualityIndicator = playerQualityIndicator(video)
    val sourceUrl = video.sourceUrl.trim()
    val sourceLabel = remember(sourceUrl) {
        sourceUrl.removePrefix("https://").removePrefix("http://").removePrefix("www.")
    }

    Column(modifier = modifier) {
        Text(
            stringResource(R.string.player_stored_at, video.filePath),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (sourceUrl.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    stringResource(R.string.player_source_url),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    sourceLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clickable {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(sourceUrl)),
                                )
                            }.onFailure {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.toast_unrecognized_share),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                )
                qualityIndicator?.let { indicator ->
                    Spacer(Modifier.width(6.dp))
                    PlayerQualityIndicatorView(indicator)
                }
            }
        }
    }
}

private enum class PlayerQualityIndicator {
    Hd,
    Sd,
    AudioNote,
}

private fun playerQualityIndicator(video: Video): PlayerQualityIndicator? = when {
    video.isAudioOnly || video.qualityProfile == VideoQuality.AUDIO_ONLY ->
        PlayerQualityIndicator.AudioNote
    video.qualityProfile == VideoQuality.LOWEST ->
        PlayerQualityIndicator.Sd
    video.qualityProfile == VideoQuality.BEST ->
        PlayerQualityIndicator.Hd
    else -> null
}

@Composable
private fun PlayerQualityIndicatorView(indicator: PlayerQualityIndicator) {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    when (indicator) {
        PlayerQualityIndicator.Hd -> Icon(
            imageVector = Icons.Filled.Hd,
            contentDescription = stringResource(R.string.player_hd_content_description),
            modifier = Modifier.size(18.dp),
            tint = tint,
        )
        PlayerQualityIndicator.Sd -> Icon(
            imageVector = Icons.Filled.Sd,
            contentDescription = stringResource(R.string.player_sd_content_description),
            modifier = Modifier.size(18.dp),
            tint = tint,
        )
        PlayerQualityIndicator.AudioNote -> Text(
            text = Video.AUDIO_ONLY_TITLE_PREFIX.trim(),
            style = MaterialTheme.typography.labelSmall,
            fontSize = 14.sp,
            color = tint,
        )
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/**
 * Compose-friendly view of the source's display aspect ratio. Multiplies
 * the raw pixel width by media3's `pixelWidthHeightRatio` so anamorphic
 * sources (where each pixel isn't square) render at their intended
 * geometry instead of the encoded one.
 */
private fun VideoSize.naturalAspectRatio(): Float {
    val w = width * (if (pixelWidthHeightRatio > 0f) pixelWidthHeightRatio else 1f)
    val h = height.toFloat()
    val ratio = if (h > 0f) w / h else 16f / 9f
    return if (ratio.isFinite() && ratio > 0f) ratio else 16f / 9f
}

/** Walks `ContextWrapper` chains looking for the host Activity. */
private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

/**
 * Android Studio preview: windowed player chrome using the same composables as
 * [PlayerScreen] (no ExoPlayer). Matches [.preview/player-screen-windowed.svg].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Preview(widthDp = 360, heightDp = 720, showBackground = true, name = "Windowed player chrome")
@Composable
private fun PlayerWindowedChromePreview() {
    NoTubeTheme(darkTheme = false, dynamicColor = false) {
        val sampleVideo = Video(
            id = 1L,
            sourceUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            title = "Long video title that truncates in the top bar",
            uploader = null,
            durationSec = 754L,
            filePath = "/storage/emulated/0/Movies/NoTube/example.mp4",
            thumbnailPath = null,
            sizeBytes = 0L,
            createdAt = 0L,
            transposeSemitones = 2,
            downloadQuality = VideoQuality.BEST.name,
        )
        var transposeSemitones by remember { mutableStateOf(2) }
        val positionMs = 201_000L
        val durationMs = 754_000L

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            sampleVideo.displayTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold,
                        )
                    },
                    navigationIcon = { TopAppBarBackNavigation(onBack = {}) },
                    actions = {
                        IconButton(onClick = {}) {
                            Icon(Icons.Filled.Videocam, contentDescription = null)
                        }
                        IconButton(onClick = {}) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    },
                )
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(Color.Black),
                ) {
                    IconButton(
                        onClick = {},
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp),
                    ) {
                        Icon(
                            Icons.Filled.Fullscreen,
                            contentDescription = null,
                            tint = Color.White,
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                PlayerSeekBar(
                    positionMs = positionMs,
                    durationMs = durationMs,
                    onSeek = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalIconButton(onClick = {}, modifier = Modifier.size(56.dp)) {
                        Icon(Icons.Filled.SkipPrevious, contentDescription = null)
                    }
                    FilledTonalIconButton(onClick = {}, modifier = Modifier.size(56.dp)) {
                        Text("-10s")
                    }
                    FilledTonalIconButton(onClick = {}, modifier = Modifier.size(72.dp)) {
                        Icon(
                            Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                    FilledTonalIconButton(onClick = {}, modifier = Modifier.size(56.dp)) {
                        Text("+10s")
                    }
                    FilledTonalIconButton(onClick = {}, modifier = Modifier.size(56.dp)) {
                        Icon(Icons.Filled.SkipNext, contentDescription = null)
                    }
                }

                Spacer(Modifier.height(8.dp))

                PlayerToolsSection(
                    semitones = transposeSemitones,
                    onSemitonesChange = { transposeSemitones = it },
                    onScrubFraction = {},
                    onScrubEnd = {},
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(16.dp))

                OutlinedButton(
                    onClick = {},
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    Text("Update thumbnail")
                }

                Spacer(Modifier.height(12.dp))

                PlayerStorageFooter(
                    video = sampleVideo,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }
}
