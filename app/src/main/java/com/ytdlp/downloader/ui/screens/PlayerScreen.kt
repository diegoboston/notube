package com.ytdlp.downloader.ui.screens

import android.content.Intent
import android.net.Uri
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Start
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.automirrored.filled.KeyboardTab
import androidx.compose.material.icons.filled.Loop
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.ytdlp.downloader.ui.theme.NoTubeTheme
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.session.MediaController
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.ytdlp.downloader.service.DownloadService
import com.ytdlp.downloader.App
import com.ytdlp.downloader.R
import com.ytdlp.downloader.data.MoviesDir
import com.ytdlp.downloader.data.DownloadSaveTarget
import com.ytdlp.downloader.data.LibraryFolder
import com.ytdlp.downloader.data.StorageStats
import com.ytdlp.downloader.data.Video
import com.ytdlp.downloader.data.Bookmark
import com.ytdlp.downloader.data.StoredChapter
import com.ytdlp.downloader.data.VideoChapters
import com.ytdlp.downloader.data.parsedChapters
import com.ytdlp.downloader.data.StreamQuality
import com.ytdlp.downloader.data.VideoQuality
import com.ytdlp.downloader.ui.TopAppBarBackNavigation
import com.ytdlp.downloader.ui.PianoKeyboard
import com.ytdlp.downloader.ui.PianoVolume
import com.ytdlp.downloader.ui.rememberPianoSoundEngine
import com.ytdlp.downloader.service.PlaybackPitch
import com.ytdlp.downloader.service.PlaybackHub
import com.ytdlp.downloader.service.PlaybackViewMode
import com.ytdlp.downloader.service.volumeForMode
import com.ytdlp.downloader.data.SettingsRepository
import com.ytdlp.downloader.util.DescriptionSegment
import com.ytdlp.downloader.util.MediaProbe
import com.ytdlp.downloader.util.parseDescriptionWithTimestamps
import com.ytdlp.downloader.util.ThumbnailCapture
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    video: Video,
    hasPrevious: Boolean,
    hasNext: Boolean,
    isFullscreen: Boolean,
    onFullscreenChange: (Boolean) -> Unit,
    onVideoAspectRatioChange: (Float) -> Unit = {},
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
    onEdit: (Video, String, String, DownloadSaveTarget) -> Unit = { _, _, _, _ -> },
    libraryFolders: List<LibraryFolder> = emptyList(),
    unlistedEnabled: Boolean = false,
    onPositionChanged: (Long, Long) -> Unit = { _, _ -> },
    onMarkOpened: (Long) -> Unit = {},
    /** Persist duration measured by the player when the DB row has none. */
    onDurationDiscovered: (Long, Long) -> Unit = { _, _ -> },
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
    bookmarks: List<Bookmark> = emptyList(),
    onAddBookmark: (Long) -> Unit = {},
    onSetStartBookmark: (Long) -> Unit = {},
    /** Marks the END bookmark at the given position: playback stops there and jumps to the next video. */
    onSetEndBookmark: (Long) -> Unit = {},
    /** Whether the START→END loop is armed for the loaded track (session state on the PlaybackHub). */
    loopEnabled: Boolean = false,
    onLoopEnabledChange: (Boolean) -> Unit = {},
    onUpdateBookmarkLabel: (Bookmark, String) -> Unit = { _, _ -> },
    onDeleteBookmark: (Bookmark) -> Unit = {},
    skipDurationSecAt1x: Int = SettingsRepository.DEFAULT_SKIP_DURATION_SEC_AT_1X,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playbackHub = remember { (context.applicationContext as App).playback }
    val isPrivateVideo = remember(video.filePath) {
        MoviesDir.isPrivatePath(MoviesDir.root(context).absolutePath, video.filePath)
    }
    var controller by remember { mutableStateOf<MediaController?>(null) }
    val showArtworkInsteadOfVideo = video.isAudioOnly || video.streamQuality == "AUDIO" ||
        playbackMode == PlaybackViewMode.AudioOnly
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, video.id, video.playOnly, showArtworkInsteadOfVideo) {
        val lifecycle = lifecycleOwner.lifecycle
        val observer = androidx.lifecycle.LifecycleEventObserver { _, _ ->
            playbackHub.visibleStreamId.value = video.id.takeIf {
                video.playOnly && !showArtworkInsteadOfVideo &&
                    lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            playbackHub.visibleStreamId.compareAndSet(video.id, null)
        }
    }
    var streamFailed by remember(video.id) { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var shouldPauseInFullscreen by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isBuffering by remember { mutableStateOf(true) }
    // Natural aspect ratio of the loaded video (width / height, accounting
    // for non-square pixels). 16:9 is a sensible bootstrap so the player
    // box doesn't pop-resize on the first frame; the listener below
    // overwrites it as soon as media3 reports the real dimensions.
    var videoAspectRatio by remember { mutableFloatStateOf(16f / 9f) }
    var showFullscreenControls by remember { mutableStateOf(false) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var zoomOffsetX by remember { mutableFloatStateOf(0f) }
    var zoomOffsetY by remember { mutableFloatStateOf(0f) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var confirmDelete by remember { mutableStateOf(false) }
    var editOpen by remember { mutableStateOf(false) }
    var lastLoadedPath by remember(video.id) { mutableStateOf<String?>(null) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    var isCapturingThumbnail by remember { mutableStateOf(false) }
    var confirmThumbnailUpdate by remember { mutableStateOf(false) }
    var pendingThumbnailFrame by remember { mutableStateOf<Bitmap?>(null) }

    fun toggleFullscreenPlayback() {
        val c = controller ?: return
        if (c.shouldPauseFromFullscreen) c.pause() else c.play()
    }

    fun effectiveDurationMs(playerDuration: Long = durationMs): Long {
        if (playerDuration > 0L) return playerDuration
        if (video.durationSec > 0L) return video.durationSec * 1000L
        return 0L
    }

    val loopRangeMs = if (loopEnabled) {
        val endMs = bookmarks.filter { it.isEndMarker() }
            .minOfOrNull { it.positionMs.coerceAtLeast(0L) }
            ?.takeIf { it > 0L } ?: effectiveDurationMs()
        val startMs = bookmarks.filter { it.isStartMarker() }
            .minOfOrNull { it.positionMs.coerceAtLeast(0L) } ?: 0L
        PlaybackHub.loopStartPositionMs(startMs, endMs)..endMs
    } else null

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

    LaunchedEffect(video.id) {
        playbackSpeed = 1f
        durationMs = effectiveDurationMs()
    }

    LaunchedEffect(transposeSemitones, playbackSpeed) {
        controller?.let { PlaybackPitch.applyWithSpeed(it, transposeSemitones, playbackSpeed) }
    }

    LaunchedEffect(playbackMode) {
        controller?.volume = volumeForMode(playbackMode)
    }

    // Hide fullscreen chrome after a few seconds while playing; keep it
    // up when paused so the user can read the scrubber position.
    LaunchedEffect(showFullscreenControls, isPlaying, isFullscreen) {
        if (!isFullscreen || !showFullscreenControls || !isPlaying) return@LaunchedEffect
        delay(4_000)
        showFullscreenControls = false
    }

    val latestVideo by rememberUpdatedState(video)
    val latestPlaybackMode by rememberUpdatedState(playbackMode)
    val latestTranspose by rememberUpdatedState(transposeSemitones)
    val latestSpeed by rememberUpdatedState(playbackSpeed)
    val baseSkipDurationSecAt1x = skipDurationSecAt1x.toFloat()
    var durationBackfillRequested by remember(video.id) {
        mutableStateOf(video.durationSec > 0L)
    }

    fun maybePersistDuration(durationMs: Long) {
        if (durationBackfillRequested || durationMs <= 0L || latestVideo.durationSec > 0L) return
        durationBackfillRequested = true
        onDurationDiscovered(latestVideo.id, durationMs)
    }

    fun refreshPlayerSurface(p: Player?) {
        val view = playerViewRef ?: return
        view.player = null
        view.player = p
    }

    LaunchedEffect(playbackHub) {
        playbackHub.bind()
        playbackHub.mediaController.filterNotNull().collect { c ->
            controller = c
        }
    }

    // Remember position when swapping tracks inside one player visit.
    DisposableEffect(video.id) {
        onMarkOpened(video.id)
        onDispose {
            // Leaving the player route always disarms the START→END loop —
            // background playback continues unlooped, matching how prev/
            // next/autoplay transitions clear it in the hub.
            playbackHub.setLoopEnabled(false)
            controller?.let { c ->
                val rowId = video.id
                if (c.currentMediaItem?.mediaId == rowId.toString()) {
                    val pos = c.currentPosition.coerceAtLeast(0L)
                    if (pos > 0L) {
                        onPositionChanged(rowId, pos)
                        onRememberPosition(rowId, pos)
                    }
                }
                if (latestPlaybackMode == PlaybackViewMode.MutedVideo &&
                    c.currentMediaItem?.mediaId == rowId.toString()
                ) {
                    c.pause()
                    c.playWhenReady = false
                }
            }
        }
    }

    DisposableEffect(controller) {
        val c = controller ?: return@DisposableEffect onDispose {}
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                streamFailed = player.playerError != null
                if (events.containsAny(Player.EVENT_PLAY_WHEN_READY_CHANGED, Player.EVENT_PLAYBACK_STATE_CHANGED)) {
                    shouldPauseInFullscreen = player.shouldPauseFromFullscreen
                }
            }
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) isBuffering = false
                if (c.currentMediaItem?.mediaId == latestVideo.id.toString()) {
                    positionMs = c.currentPosition
                }
            }
            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY && c.currentMediaItem?.mediaId == latestVideo.id.toString()) {
                    durationMs = effectiveDurationMs(c.duration)
                    maybePersistDuration(c.duration)
                    positionMs = c.currentPosition
                }
            }
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    videoAspectRatio = videoSize.naturalAspectRatio()
                }
            }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (mediaItem?.mediaId != latestVideo.id.toString()) return
                refreshPlayerSurface(c)
                durationMs = effectiveDurationMs(c.duration)
                maybePersistDuration(c.duration)
                positionMs = c.currentPosition
                isBuffering = c.playbackState == Player.STATE_BUFFERING
            }
            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                if (c.currentMediaItem?.mediaId == latestVideo.id.toString()) {
                    positionMs = c.currentPosition
                }
            }
        }
        c.addListener(listener)
        shouldPauseInFullscreen = c.shouldPauseFromFullscreen
        isPlaying = c.isPlaying
        isBuffering = c.playbackState == Player.STATE_BUFFERING
        durationMs = effectiveDurationMs(c.duration)
        positionMs = c.currentPosition
        c.videoSize.takeIf { it.width > 0 && it.height > 0 }?.let {
            videoAspectRatio = it.naturalAspectRatio()
        }
        refreshPlayerSurface(c)
        onDispose {
            c.removeListener(listener)
            refreshPlayerSurface(null)
        }
    }

    LaunchedEffect(controller, video.id, video.filePath, latestTranspose, latestSpeed, latestPlaybackMode) {
        val c = controller ?: return@LaunchedEffect
        val targetId = video.id

        fun syncFromController() {
            PlaybackPitch.applyWithSpeed(c, latestTranspose, latestSpeed)
            c.volume = volumeForMode(latestPlaybackMode)
            isPlaying = c.isPlaying
            isBuffering = c.playbackState == Player.STATE_BUFFERING
            durationMs = effectiveDurationMs(c.duration)
            positionMs = c.currentPosition
        }

        val pathChanged = lastLoadedPath != null && lastLoadedPath != latestVideo.filePath
        if (pathChanged) {
            c.stop()
            c.clearMediaItems()
        } else if (c.currentMediaItem?.mediaId == targetId.toString()) {
            syncFromController()
            refreshPlayerSurface(c)
            lastLoadedPath = latestVideo.filePath
            return@LaunchedEffect
        }

        playbackHub.loadVideo(latestVideo)
        syncFromController()
        refreshPlayerSurface(c)
        lastLoadedPath = latestVideo.filePath
    }

    LaunchedEffect(controller, transposeSemitones) {
        controller?.let { PlaybackPitch.applyTo(it, transposeSemitones) }
    }

    LaunchedEffect(controller, playbackMode) {
        controller?.volume = volumeForMode(playbackMode)
    }

    LaunchedEffect(controller, video.id) {
        var lastSavedMs = -1L
        while (controller != null) {
            controller?.let { c ->
                if (c.currentMediaItem?.mediaId == latestVideo.id.toString()) {
                    positionMs = c.currentPosition
                    val measured = effectiveDurationMs(c.duration)
                    if (measured > 0L) durationMs = measured
                    isPlaying = c.isPlaying
                    val pos = c.currentPosition.coerceAtLeast(0L)
                    onRememberPosition(latestVideo.id, pos)
                    if (kotlin.math.abs(pos - lastSavedMs) > 3_000L) {
                        onPositionChanged(latestVideo.id, pos)
                        lastSavedMs = pos
                    }
                }
            }
            delay(250)
        }
    }

    LaunchedEffect(videoAspectRatio) {
        onVideoAspectRatioChange(videoAspectRatio)
    }

    // Back press in fullscreen exits fullscreen instead of leaving the
    // player — matches the behaviour every other video app on Android has.
    BackHandler(enabled = isFullscreen) { onFullscreenChange(false) }

    Scaffold(
        contentWindowInsets = if (isFullscreen) {
            WindowInsets(0.dp)
        } else {
            ScaffoldDefaults.contentWindowInsets
        },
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
                        if (!video.isAudioOnly && !video.playOnly) {
                            IconButton(onClick = {
                                onPlaybackModeChange(
                                    if (isPrivateVideo) {
                                        when (playbackMode) {
                                            PlaybackViewMode.MutedVideo -> PlaybackViewMode.FullAv
                                            else -> PlaybackViewMode.MutedVideo
                                        }
                                    } else {
                                        when (playbackMode) {
                                            PlaybackViewMode.FullAv -> PlaybackViewMode.AudioOnly
                                            PlaybackViewMode.AudioOnly -> PlaybackViewMode.MutedVideo
                                            PlaybackViewMode.MutedVideo -> PlaybackViewMode.FullAv
                                        }
                                    },
                                )
                            }) {
                                Icon(
                                    imageVector = when {
                                        isPrivateVideo && playbackMode == PlaybackViewMode.MutedVideo ->
                                            Icons.Filled.VolumeOff
                                        isPrivateVideo -> Icons.Filled.Videocam
                                        playbackMode == PlaybackViewMode.FullAv -> Icons.Filled.Videocam
                                        playbackMode == PlaybackViewMode.AudioOnly -> Icons.Filled.Headphones
                                        else -> Icons.Filled.VolumeOff
                                    },
                                    contentDescription = when {
                                        isPrivateVideo && playbackMode == PlaybackViewMode.MutedVideo ->
                                            stringResource(R.string.playback_mode_muted)
                                        isPrivateVideo ->
                                            stringResource(R.string.playback_mode_full_av)
                                        playbackMode == PlaybackViewMode.FullAv ->
                                            stringResource(R.string.playback_mode_full_av)
                                        playbackMode == PlaybackViewMode.AudioOnly ->
                                            stringResource(R.string.playback_mode_audio_only)
                                        else ->
                                            stringResource(R.string.playback_mode_muted)
                                    },
                                )
                            }
                        }
                        IconButton(onClick = { editOpen = true }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit")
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
            .padding(if (isFullscreen) PaddingValues(0.dp) else padding)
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
                modifier = playerBoxModifier,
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

                // Keep the gesture layer above PlayerView and behind the controls.
                PlayerGestureOverlay(
                    onSeekBack = {
                        controller?.seekBySpeedScaled(
                            forward = false,
                            speed = playbackSpeed,
                            baseSecAt1x = baseSkipDurationSecAt1x,
                        )
                    },
                    onSeekForward = {
                        controller?.seekBySpeedScaled(
                            forward = true,
                            speed = playbackSpeed,
                            baseSecAt1x = baseSkipDurationSecAt1x,
                        )
                    },
                    onCenterTap = if (isFullscreen) ::toggleFullscreenPlayback else null,
                    onSideTap = if (isFullscreen) {
                        { showFullscreenControls = !showFullscreenControls }
                    } else {
                        null
                    },
                    enablePinchZoom = isFullscreen && !showFullscreenControls && !showArtworkInsteadOfVideo,
                    onPinchZoom = { pan, zoom ->
                        val newScale = (zoomScale * zoom).coerceIn(1f, 5f)
                        zoomScale = newScale
                        if (newScale > 1f) {
                            zoomOffsetX += pan.x
                            zoomOffsetY += pan.y
                        } else {
                            zoomOffsetX = 0f
                            zoomOffsetY = 0f
                        }
                    },
                )

                if (isFullscreen && showFullscreenControls) {
                    FullscreenPlayerOverlay(
                        positionMs = positionMs,
                        durationMs = effectiveDurationMs(),
                        loopRangeMs = loopRangeMs,
                        shouldPause = shouldPauseInFullscreen,
                        onSeek = { controller?.seekPreservingPause(it) },
                        speed = playbackSpeed,
                        onSpeedChange = { playbackSpeed = clampPlaybackSpeed(it) },
                        onPlayPause = ::toggleFullscreenPlayback,
                        onSkipPrevious = onSkipPrevious,
                        onSkipNext = onSkipNext,
                        hasPrevious = hasPrevious,
                        hasNext = hasNext,
                        onExitFullscreen = { onFullscreenChange(false) },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                // Fullscreen toggle — windowed mode only; in fullscreen the
                // overlay's exit button (or Back) dismisses immersive view.
                if (!isFullscreen) {
                    IconButton(
                        onClick = { onFullscreenChange(true) },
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

            // In fullscreen, a side tap reveals the controls over the video.
            if (!isFullscreen) {
                Spacer(Modifier.height(16.dp))

                PlayerSeekBar(
                    positionMs = positionMs,
                    durationMs = effectiveDurationMs(),
                    loopRangeMs = loopRangeMs,
                    onSeek = { controller?.seekPreservingPause(it) },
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

                    SpeedScaledSeekButton(
                        forward = false,
                        speed = playbackSpeed,
                        baseSecAt1x = baseSkipDurationSecAt1x,
                        onClick = {
                            controller?.seekBySpeedScaled(
                                forward = false,
                                speed = playbackSpeed,
                                baseSecAt1x = baseSkipDurationSecAt1x,
                            )
                        },
                    )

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

                    SpeedScaledSeekButton(
                        forward = true,
                        speed = playbackSpeed,
                        baseSecAt1x = baseSkipDurationSecAt1x,
                        onClick = {
                            controller?.seekBySpeedScaled(
                                forward = true,
                                speed = playbackSpeed,
                                baseSecAt1x = baseSkipDurationSecAt1x,
                            )
                        },
                    )

                    FilledTonalIconButton(
                        onClick = onSkipNext,
                        enabled = hasNext,
                        modifier = Modifier.size(56.dp)
                    ) {
                        Icon(Icons.Filled.SkipNext, contentDescription = "Next video")
                    }
                }

                Spacer(Modifier.height(8.dp))

                val chapters = remember(video.chaptersJson) { video.parsedChapters() }
                if (chapters.isNotEmpty()) {
                    PlayerChaptersSection(
                        chapters = chapters,
                        positionMs = positionMs,
                        onChapterSeek = { controller?.seekPreservingPause(it) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                }
                val online = video.sourceUrl.startsWith("https://") || video.sourceUrl.startsWith("http://")
                if (online || !video.description.isNullOrBlank()) {
                    PlayerDescriptionSection(
                        description = video.description.orEmpty(),
                        onRefresh = if (online) {
                            { DownloadService.updateExisting(context, video, upgrade = false) }
                        } else null,
                        durationMs = durationMs,
                        onTimestampSeek = { controller?.seekPreservingPause(it) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                }

                PlayerBookmarksSection(
                    bookmarks = bookmarks,
                    showUpdateThumbnail = !video.isAudioOnly && !video.playOnly,
                    isCapturingThumbnail = isCapturingThumbnail,
                    controllerReady = controller != null,
                    onAddBookmark = { onAddBookmark(positionMs) },
                    onSetStartBookmark = { onSetStartBookmark(positionMs) },
                    onSetEndBookmark = { onSetEndBookmark(positionMs) },
                    loopEnabled = loopEnabled,
                    onLoopToggle = { onLoopEnabledChange(!loopEnabled) },
                    onBookmarkSeek = { controller?.seekPreservingPause(it) },
                    onUpdateBookmarkLabel = onUpdateBookmarkLabel,
                    onDeleteBookmark = onDeleteBookmark,
                    onUpdateThumbnail = { captureThumbnailFrame() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                )

                PlayerToolsSection(
                    semitones = transposeSemitones,
                    onSemitonesChange = onTransposeChange,
                    speed = playbackSpeed,
                    onSpeedChange = { playbackSpeed = clampPlaybackSpeed(it) },
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(16.dp))

                if (!video.playOnly && online && playerQualityIndicator(video) in listOf(
                        PlayerQualityIndicator.AudioNote, PlayerQualityIndicator.Sd
                    )
                ) {
                    androidx.compose.material3.TextButton(
                        onClick = { DownloadService.updateExisting(context, video, upgrade = true) },
                    ) {
                        Icon(Icons.Filled.Hd, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.download_hd))
                    }
                }
                if (video.playOnly && streamFailed) {
                    TextButton(onClick = {
                        controller?.prepare()
                        controller?.play()
                    }) { Text("Stream unavailable · Retry") }
                }
                if (video.playOnly) StreamControls(video, libraryFolders, unlistedEnabled)
                else PlayerStorageFooter(
                    video = video,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }

    if (editOpen) {
        VideoEditDialog(
            video = video,
            libraryFolders = libraryFolders,
            unlistedEnabled = unlistedEnabled,
            privateScope = isPrivateVideo,
            onDismiss = { editOpen = false },
            onSave = { v, title, filename, target ->
                editOpen = false
                onEdit(v, title, filename, target)
            },
        )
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
private fun PlayerBookmarksSection(
    bookmarks: List<Bookmark>,
    showUpdateThumbnail: Boolean,
    isCapturingThumbnail: Boolean,
    controllerReady: Boolean,
    onAddBookmark: () -> Unit,
    onSetStartBookmark: () -> Unit,
    onSetEndBookmark: () -> Unit = {},
    loopEnabled: Boolean = false,
    onLoopToggle: () -> Unit = {},
    onBookmarkSeek: (Long) -> Unit,
    onUpdateBookmarkLabel: (Bookmark, String) -> Unit,
    onDeleteBookmark: (Bookmark) -> Unit,
    onUpdateThumbnail: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingBookmark by remember { mutableStateOf<Bookmark?>(null) }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalIconButton(
                onClick = onAddBookmark,
                enabled = controllerReady,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    Icons.Filled.Bookmark,
                    contentDescription = stringResource(R.string.bookmark_add),
                )
            }
            FilledTonalIconButton(
                onClick = onSetStartBookmark,
                enabled = controllerReady,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    Icons.Filled.Start,
                    contentDescription = stringResource(R.string.bookmark_set_start),
                )
            }
            FilledTonalIconButton(
                onClick = onSetEndBookmark,
                enabled = controllerReady,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardTab,
                    contentDescription = stringResource(R.string.bookmark_set_end),
                )
            }
            FilledTonalIconToggleButton(
                checked = loopEnabled,
                onCheckedChange = { onLoopToggle() },
                enabled = controllerReady,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    Icons.Filled.Loop,
                    contentDescription = stringResource(R.string.player_loop_start_end),
                )
            }
            if (showUpdateThumbnail) {
                OutlinedButton(
                    onClick = onUpdateThumbnail,
                    enabled = !isCapturingThumbnail && controllerReady,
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
            }
        }

        if (bookmarks.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            bookmarks.forEach { bookmark ->
                BookmarkRow(
                    bookmark = bookmark,
                    onSeek = { onBookmarkSeek(bookmark.positionMs) },
                    onEdit = { editingBookmark = bookmark },
                    onDelete = { onDeleteBookmark(bookmark) },
                )
            }
        }
    }

    editingBookmark?.let { bookmark ->
        BookmarkEditDialog(
            initialLabel = bookmark.label,
            onConfirm = { newLabel ->
                onUpdateBookmarkLabel(bookmark, newLabel)
                editingBookmark = null
            },
            onDismiss = { editingBookmark = null },
        )
    }
}

@Composable
private fun BookmarkRow(
    bookmark: Bookmark,
    onSeek: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onSeek),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = formatMs(bookmark.positionMs),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.width(48.dp),
            )
            Text(
                text = bookmark.label,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(
            onClick = onEdit,
            modifier = Modifier.size(32.dp),
        ) {
            Icon(
                Icons.Filled.Edit,
                contentDescription = stringResource(R.string.bookmark_edit),
                modifier = Modifier.size(20.dp),
            )
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier.size(32.dp),
        ) {
            Icon(
                Icons.Filled.Delete,
                contentDescription = stringResource(R.string.bookmark_delete),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun BookmarkEditDialog(
    initialLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var labelDraft by remember(initialLabel) { mutableStateOf(initialLabel) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.bookmark_edit_title)) },
        text = {
            OutlinedTextField(
                value = labelDraft,
                onValueChange = { labelDraft = it },
                singleLine = true,
                label = { Text(stringResource(R.string.bookmark_label)) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(labelDraft.trim()) },
                enabled = labelDraft.trim().isNotEmpty(),
            ) {
                Text(stringResource(R.string.rename_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

private const val DESCRIPTION_TIMESTAMP_ANNOTATION = "description_timestamp"

@Composable
private fun PlayerChaptersSection(
    chapters: List<StoredChapter>,
    positionMs: Long,
    onChapterSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeIndex = remember(chapters, positionMs) {
        chapters.indexOfLast { it.startMs <= positionMs }.takeIf { it >= 0 }
    }

    CollapsiblePlayerSection(
        title = stringResource(R.string.chapters_section_title),
        modifier = modifier,
        wrapInCard = true,
    ) {
        Column(
            Modifier
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .fillMaxWidth(),
        ) {
            chapters.forEachIndexed { index, chapter ->
                ChapterRow(
                    startMs = chapter.startMs,
                    title = chapter.title,
                    highlighted = index == activeIndex,
                    onSeek = { onChapterSeek(chapter.startMs) },
                )
            }
        }
    }
}

@Composable
private fun ChapterRow(
    startMs: Long,
    title: String,
    highlighted: Boolean,
    onSeek: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rowColor = if (highlighted) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(rowColor, RoundedCornerShape(6.dp))
            .clickable(onClick = onSeek)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = formatMs(startMs),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(48.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PlayerDescriptionSection(
    onRefresh: (() -> Unit)?,
    description: String,
    durationMs: Long,
    onTimestampSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    CollapsiblePlayerSection(
        title = stringResource(R.string.description_section_title),
        titleAction = {
            if (onRefresh != null) {
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Filled.Refresh, stringResource(R.string.refresh_description), Modifier.size(18.dp))
                }
            }
        },
        modifier = modifier,
        wrapInCard = true,
    ) {
        ClickableDescriptionText(
            description = description,
            maxDurationMs = durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE,
            onTimestampSeek = onTimestampSeek,
            modifier = Modifier
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .fillMaxWidth(),
        )
    }
}

@Composable
private fun ClickableDescriptionText(
    description: String,
    maxDurationMs: Long,
    onTimestampSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val segments = remember(description, maxDurationMs) {
        parseDescriptionWithTimestamps(description, maxDurationMs)
    }
    val linkColor = MaterialTheme.colorScheme.primary
    val annotated = remember(segments, linkColor) {
        buildAnnotatedString {
            segments.forEach { segment ->
                when (segment) {
                    is DescriptionSegment.Text -> append(segment.value)
                    is DescriptionSegment.Timestamp -> {
                        pushStringAnnotation(
                            tag = DESCRIPTION_TIMESTAMP_ANNOTATION,
                            annotation = segment.positionMs.toString(),
                        )
                        withStyle(
                            SpanStyle(
                                color = linkColor,
                                textDecoration = TextDecoration.Underline,
                            ),
                        ) {
                            append(segment.label)
                        }
                        pop()
                    }
                }
            }
        }
    }
    ClickableText(
        text = annotated,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium.copy(
            color = MaterialTheme.colorScheme.onSurface,
        ),
        onClick = { offset ->
            annotated.getStringAnnotations(DESCRIPTION_TIMESTAMP_ANNOTATION, offset, offset)
                .firstOrNull()
                ?.item
                ?.toLongOrNull()
                ?.let(onTimestampSeek)
        },
    )
}

@Composable
private fun PlayerToolsSection(
    semitones: Int,
    onSemitonesChange: (Int) -> Unit,
    speed: Float,
    onSpeedChange: (Float) -> Unit,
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
            SpeedPlayerSection(
                speed = speed,
                onSpeedChange = onSpeedChange,
                embedded = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
            TransposePlayerSection(
                semitones = semitones,
                onSemitonesChange = onSemitonesChange,
                embedded = true,
                modifier = Modifier.fillMaxWidth(),
            )
            val pianoEngine = rememberPianoSoundEngine()
            var pianoGain by remember { mutableFloatStateOf(PianoVolume.DEFAULT_GAIN) }
            LaunchedEffect(pianoGain, pianoEngine) {
                pianoEngine.setGain(pianoGain)
            }
            CollapsiblePlayerSection(
                title = stringResource(R.string.piano_keyboard_label),
                wrapInCard = false,
                modifier = Modifier.fillMaxWidth(),
                stepperValue = formatPianoVolumePercent(pianoGain),
                onStepperIncrement = { pianoGain = PianoVolume.stepUp(pianoGain) },
                onStepperDecrement = { pianoGain = PianoVolume.stepDown(pianoGain) },
                incrementEnabled = pianoGain < PianoVolume.MAX_GAIN,
                decrementEnabled = pianoGain > PianoVolume.MIN_GAIN,
                valueLeadingIcon = Icons.AutoMirrored.Filled.VolumeUp,
                valueLeadingIconContentDescription = stringResource(R.string.piano_volume_label),
            ) {
                PianoKeyboard(
                    modifier = Modifier.fillMaxWidth(),
                    embedded = true,
                    engine = pianoEngine,
                )
            }
        }
    }
}

private val PlayerControlLabelWidth = 72.dp
private val PlayerControlValueWidth = 60.dp
private val PlayerStepperPillWidth = 36.dp
private val PlayerStepperPillHeight = 28.dp
private val PlayerStepperIconSize = 18.dp
private val FullscreenOverlayPillColor = Color.Black.copy(alpha = 0.88f)
private val PlayerControlValueIconSize = 14.dp
private val PlayerDragTrackHeight = 4.dp
private val PlayerDragBarHeight = 28.dp

@Composable
private fun PlayerStepperPillButton(
    onClick: () -> Unit,
    enabled: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    embedded: Boolean = true,
    overlayDark: Boolean = false,
) {
    val pillColor = when {
        overlayDark -> FullscreenOverlayPillColor
        embedded -> MaterialTheme.colorScheme.secondaryContainer
        else -> contentColor.copy(alpha = 0.22f)
    }
    val pillContentColor = when {
        overlayDark -> Color.White
        embedded -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> contentColor
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(percent = 50),
        color = pillColor.copy(alpha = if (enabled) 1f else 0.45f),
        contentColor = pillContentColor.copy(alpha = if (enabled) 1f else 0.38f),
        modifier = modifier.size(PlayerStepperPillWidth, PlayerStepperPillHeight),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(PlayerStepperIconSize),
            )
        }
    }
}

@Composable
private fun PlayerStepperRow(
    label: String,
    valueText: String,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    incrementEnabled: Boolean,
    decrementEnabled: Boolean,
    modifier: Modifier = Modifier,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    embedded: Boolean = true,
    incrementContentDescription: String,
    decrementContentDescription: String,
    onReset: (() -> Unit)? = null,
    resetEnabled: Boolean = false,
    resetContentDescription: String? = null,
    valueLeadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    valueLeadingIconContentDescription: String? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            label,
            modifier = Modifier.width(PlayerControlLabelWidth),
            style = MaterialTheme.typography.titleSmall,
            color = contentColor,
            maxLines = 1,
        )
        FixedWidthValueLabel(
            text = valueText,
            width = PlayerControlValueWidth,
            leadingIcon = valueLeadingIcon,
            leadingIconContentDescription = valueLeadingIconContentDescription,
        )
        PlayerStepperPillButton(
            onClick = onDecrement,
            enabled = decrementEnabled,
            icon = Icons.Filled.Remove,
            contentDescription = decrementContentDescription,
            contentColor = contentColor,
            embedded = embedded,
        )
        PlayerStepperPillButton(
            onClick = onIncrement,
            enabled = incrementEnabled,
            icon = Icons.Filled.Add,
            contentDescription = incrementContentDescription,
            contentColor = contentColor,
            embedded = embedded,
        )
        Spacer(Modifier.weight(1f))
        if (onReset != null && resetContentDescription != null) {
            IconButton(
                onClick = onReset,
                enabled = resetEnabled,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = resetContentDescription,
                    modifier = Modifier.size(PlayerStepperIconSize),
                    tint = contentColor,
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
private fun CollapsiblePlayerSection(
    titleAction: @Composable () -> Unit = {},
    title: String,
    modifier: Modifier = Modifier,
    wrapInCard: Boolean = true,
    stepperValue: String? = null,
    onStepperIncrement: (() -> Unit)? = null,
    onStepperDecrement: (() -> Unit)? = null,
    incrementEnabled: Boolean = true,
    decrementEnabled: Boolean = true,
    valueLeadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    valueLeadingIconContentDescription: String? = null,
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
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (
                    stepperValue != null &&
                    onStepperIncrement != null &&
                    onStepperDecrement != null
                ) {
                    PlayerStepperRow(
                        label = title,
                        valueText = stepperValue,
                        onIncrement = onStepperIncrement,
                        onDecrement = onStepperDecrement,
                        incrementEnabled = incrementEnabled,
                        decrementEnabled = decrementEnabled,
                        valueLeadingIcon = valueLeadingIcon,
                        valueLeadingIconContentDescription = valueLeadingIconContentDescription,
                        incrementContentDescription = stringResource(R.string.piano_volume_up),
                        decrementContentDescription = stringResource(R.string.piano_volume_down),
                        trailing = {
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
                        },
                    )
                } else {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    titleAction()
                    Spacer(Modifier.weight(1f))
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

@Composable
private fun FixedWidthValueLabel(
    text: String,
    width: Dp,
    modifier: Modifier = Modifier,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    leadingIconContentDescription: String? = null,
) {
    val valueColor = MaterialTheme.colorScheme.primary
    if (leadingIcon == null) {
        Text(
            text = text,
            modifier = modifier.width(width),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            textAlign = TextAlign.Start,
            maxLines = 1,
        )
    } else {
        Row(
            modifier = modifier.width(width),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = leadingIconContentDescription,
                modifier = Modifier.size(PlayerControlValueIconSize),
                tint = valueColor,
            )
            Text(
                text = text,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = valueColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SpeedPlayerSection(
    speed: Float,
    onSpeedChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    embedded: Boolean = false,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    val row = @Composable {
        PlayerStepperRow(
            label = stringResource(R.string.speed_label),
            valueText = formatSpeedPercent(speed),
            onIncrement = {
                onSpeedChange(clampPlaybackSpeed(speed + PLAYBACK_SPEED_STEP))
            },
            onDecrement = {
                onSpeedChange(clampPlaybackSpeed(speed - PLAYBACK_SPEED_STEP))
            },
            incrementEnabled = speed < MAX_PLAYBACK_SPEED,
            decrementEnabled = speed > MIN_PLAYBACK_SPEED,
            contentColor = contentColor,
            embedded = embedded,
            incrementContentDescription = stringResource(R.string.speed_up),
            decrementContentDescription = stringResource(R.string.speed_down),
            onReset = { onSpeedChange(1f) },
            resetEnabled = speed != 1f,
            resetContentDescription = stringResource(R.string.speed_reset),
            modifier = Modifier.then(
                if (embedded) Modifier else Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            ),
        )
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

@Composable
private fun TransposePlayerSection(
    semitones: Int,
    onSemitonesChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    embedded: Boolean = false,
) {
    fun clamp(value: Int) = value.coerceIn(PlaybackPitch.MIN_SEMITONES, PlaybackPitch.MAX_SEMITONES)

    val row = @Composable {
        PlayerStepperRow(
            label = stringResource(R.string.transpose_label),
            valueText = formatTransposeValue(semitones),
            onIncrement = { onSemitonesChange(clamp(semitones + 1)) },
            onDecrement = { onSemitonesChange(clamp(semitones - 1)) },
            incrementEnabled = semitones < PlaybackPitch.MAX_SEMITONES,
            decrementEnabled = semitones > PlaybackPitch.MIN_SEMITONES,
            incrementContentDescription = stringResource(R.string.transpose_up),
            decrementContentDescription = stringResource(R.string.transpose_down),
            onReset = { onSemitonesChange(0) },
            resetEnabled = semitones != 0,
            resetContentDescription = stringResource(R.string.transpose_reset),
            modifier = Modifier.then(
                if (embedded) Modifier else Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            ),
        )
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

internal const val MIN_PLAYBACK_SPEED = 0.25f
internal const val MAX_PLAYBACK_SPEED = 4f
internal const val PLAYBACK_SPEED_STEP = 0.25f

/** Timeline skip at 1× playback — scaled linearly by [clampPlaybackSpeed]. */
internal fun speedScaledSeekIncrementSec(speed: Float, baseSecAt1x: Float): Float =
    baseSecAt1x * clampPlaybackSpeed(speed)

internal fun speedScaledSeekIncrementMs(speed: Float, baseSecAt1x: Float): Long =
    (speedScaledSeekIncrementSec(speed, baseSecAt1x) * 1000f).roundToLong()

internal fun formatSeekSkipLabel(speed: Float, forward: Boolean, baseSecAt1x: Float): String {
    val sec = speedScaledSeekIncrementSec(speed, baseSecAt1x)
    val body = formatSeekIncrementSeconds(sec)
    return if (forward) "+${body}s" else "-${body}s"
}

internal fun clampPlaybackSpeed(speed: Float): Float =
    speed.coerceIn(MIN_PLAYBACK_SPEED, MAX_PLAYBACK_SPEED)

private fun formatSeekIncrementSeconds(sec: Float): String {
    val rounded = sec.roundToInt()
    return if (abs(sec - rounded) < 0.05f) {
        rounded.toString()
    } else {
        "%.1f".format(sec)
    }
}

internal fun formatSpeedPercent(speed: Float): String =
    "${(clampPlaybackSpeed(speed) * 100).roundToInt()}%"

internal fun formatPianoVolumePercent(gain: Float): String =
    "${(PianoVolume.clamp(gain) * 100).roundToInt()}%"

/**
 * Seek without changing whether the user wanted playback running.
 * Uses [Player.getPlayWhenReady] rather than [Player.isPlaying]: scrubbing
 * and ±seek briefly report not-playing while the decoder rebuffers, and
 * keying off that would pause mid-gesture and leave the track stopped.
 */
private fun Player.seekPreservingPause(positionMs: Long) {
    val shouldPlay = playWhenReady
    seekTo(positionMs)
    playWhenReady = shouldPlay
}

private fun Player.seekBySpeedScaled(forward: Boolean, speed: Float, baseSecAt1x: Float) {
    val delta = speedScaledSeekIncrementMs(speed, baseSecAt1x) * if (forward) 1 else -1
    val end = duration.coerceAtLeast(0L)
    seekPreservingPause((currentPosition + delta).coerceIn(0L, end))
}

/** Horizontal drag bar for position scrubbing (0 = start, 1 = end). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlayerDragBar(
    fraction: Float,
    onFractionChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    barHeight: Dp = PlayerDragBarHeight,
    highlightRange: ClosedFloatingPointRange<Float>? = null,
) {
    val density = LocalDensity.current
    val highlightColor = MaterialTheme.colorScheme.primary
    var isDragging by remember { mutableStateOf(false) }
    val clamped = fraction.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .pointerInput(Unit) {
                fun updateFromX(x: Float) {
                    onFractionChange((x / size.width.toFloat()).coerceIn(0f, 1f))
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    isDragging = true
                    updateFromX(down.position.x)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.consume()
                        updateFromX(change.position.x)
                    }
                    isDragging = false
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(PlayerDragTrackHeight)
                .background(
                    contentColor.copy(alpha = 0.25f),
                    RoundedCornerShape(2.dp),
                )
                .drawBehind {
                    highlightRange?.let { range ->
                        drawRect(
                            color = highlightColor,
                            topLeft = Offset(range.start * size.width, 0f),
                            size = Size((range.endInclusive - range.start) * size.width, size.height),
                        )
                    }
                },
        )
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val maxPx = with(density) { maxWidth.toPx() }
            val thumbRadiusPx = with(density) { 7.dp.toPx() }
            val thumbOffsetPx = (clamped * maxPx - thumbRadiusPx)
                .roundToInt()
                .coerceAtLeast(0)
            Box(
                Modifier
                    .offset { IntOffset(thumbOffsetPx, 0) }
                    .size(14.dp)
                    .align(Alignment.CenterStart)
                    .background(
                        if (isDragging) MaterialTheme.colorScheme.primary
                        else contentColor.copy(alpha = 0.7f),
                        CircleShape,
                    ),
            )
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
    loopRangeMs: LongRange? = null,
) {
    val knownDuration = durationMs > 0L
    val duration = durationMs.coerceAtLeast(1L)
    val fraction = if (knownDuration) {
        (positionMs.coerceAtLeast(0L).toFloat() / duration).coerceIn(0f, 1f)
    } else {
        0f
    }

    Column(modifier = modifier) {
        PlayerDragBar(
            fraction = fraction,
            onFractionChange = { f ->
                if (knownDuration) onSeek((f * duration).toLong())
            },
            contentColor = contentColor,
            highlightRange = loopRangeMs?.takeIf { knownDuration }?.let { range ->
                val start = range.first.coerceIn(0L, duration).toFloat() / duration
                val end = range.last.coerceIn(0L, duration).toFloat() / duration
                (start..end).takeIf { end > start }
            },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(formatMs(positionMs), style = MaterialTheme.typography.labelSmall, color = contentColor)
            Text(
                if (knownDuration) formatMs(durationMs) else "--:--",
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
            )
        }
    }
}

private val Player.shouldPauseFromFullscreen: Boolean
    get() = playWhenReady && (playbackState == Player.STATE_READY || playbackState == Player.STATE_BUFFERING)

/** Transparent gesture layer over the player surface. */
@Composable
private fun PlayerGestureOverlay(
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onCenterTap: (() -> Unit)?,
    onSideTap: (() -> Unit)?,
    enablePinchZoom: Boolean,
    onPinchZoom: (pan: Offset, zoom: Float) -> Unit,
) {
    val onSeekBackState by rememberUpdatedState(onSeekBack)
    val onSeekForwardState by rememberUpdatedState(onSeekForward)
    val onCenterTapState by rememberUpdatedState(onCenterTap)
    val onSideTapState by rememberUpdatedState(onSideTap)
    val onPinchZoomState by rememberUpdatedState(onPinchZoom)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { offset ->
                        val third = size.width / 3f
                        if (offset.x >= third && offset.x < 2 * third) {
                            onCenterTapState?.invoke()
                        } else {
                            onSideTapState?.invoke()
                        }
                    },
                    onDoubleTap = { offset ->
                        if (offset.x < size.width / 2f) {
                            onSeekBackState()
                        } else {
                            onSeekForwardState()
                        }
                    },
                )
            }
            .pointerInput(enablePinchZoom) {
                if (enablePinchZoom) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        onPinchZoomState(pan, zoom)
                    }
                }
            },
    )
}

@Composable
private fun SpeedScaledSeekButton(
    forward: Boolean,
    speed: Float,
    baseSecAt1x: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalIconButton(
        onClick = onClick,
        modifier = modifier.size(56.dp),
    ) {
        Text(formatSeekSkipLabel(speed, forward = forward, baseSecAt1x = baseSecAt1x))
    }
}

@Composable
private fun FullscreenOverlayTextPill(
    text: String,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight = FontWeight.Normal,
) {
    Surface(
        shape = RoundedCornerShape(percent = 50),
        color = FullscreenOverlayPillColor,
        modifier = modifier.height(PlayerStepperPillHeight),
    ) {
        Box(
            Modifier.padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = fontWeight,
                color = Color.White,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun FullscreenOverlayControlsRow(
    shouldPause: Boolean,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    hasNext: Boolean,
    hasPrevious: Boolean,
    speed: Float,
    onSpeedChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerStepperPillButton(
            onClick = onSkipPrevious,
            enabled = hasPrevious,
            icon = Icons.Filled.SkipPrevious,
            contentDescription = "Previous video",
            overlayDark = true,
        )
        PlayerStepperPillButton(
            onClick = onPlayPause,
            enabled = true,
            icon = if (shouldPause) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            contentDescription = if (shouldPause) "Pause" else "Play",
            overlayDark = true,
        )
        PlayerStepperPillButton(
            onClick = onSkipNext,
            enabled = hasNext,
            icon = Icons.Filled.SkipNext,
            contentDescription = "Next video",
            overlayDark = true,
        )
        Spacer(Modifier.width(8.dp))
        FullscreenOverlayTextPill(text = stringResource(R.string.speed_label))
        FullscreenOverlayTextPill(
            text = formatSpeedPercent(speed),
            fontWeight = FontWeight.SemiBold,
        )
        PlayerStepperPillButton(
            onClick = { onSpeedChange(clampPlaybackSpeed(speed - PLAYBACK_SPEED_STEP)) },
            enabled = speed > MIN_PLAYBACK_SPEED,
            icon = Icons.Filled.Remove,
            contentDescription = stringResource(R.string.speed_down),
            overlayDark = true,
        )
        PlayerStepperPillButton(
            onClick = { onSpeedChange(clampPlaybackSpeed(speed + PLAYBACK_SPEED_STEP)) },
            enabled = speed < MAX_PLAYBACK_SPEED,
            icon = Icons.Filled.Add,
            contentDescription = stringResource(R.string.speed_up),
            overlayDark = true,
        )
        PlayerStepperPillButton(
            onClick = { onSpeedChange(1f) },
            enabled = speed != 1f,
            icon = Icons.Filled.Refresh,
            contentDescription = stringResource(R.string.speed_reset),
            overlayDark = true,
        )
    }
}

@Composable
private fun FullscreenPlayerOverlay(
    positionMs: Long,
    durationMs: Long,
    shouldPause: Boolean,
    onSeek: (Long) -> Unit,
    speed: Float,
    onSpeedChange: (Float) -> Unit,
    onPlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onExitFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
    loopRangeMs: LongRange? = null,
) {
    Box(modifier = modifier) {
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
            PlayerSeekBar(
                positionMs = positionMs,
                durationMs = durationMs,
                onSeek = onSeek,
                contentColor = Color.White,
                loopRangeMs = loopRangeMs,
            )
            FullscreenOverlayControlsRow(
                shouldPause = shouldPause,
                onPlayPause = onPlayPause,
                onSkipNext = onSkipNext,
                onSkipPrevious = onSkipPrevious,
                hasNext = hasNext,
                hasPrevious = hasPrevious,
                speed = speed,
                onSpeedChange = onSpeedChange,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun StreamControls(video: Video, folders: List<LibraryFolder>, unlisted: Boolean) {
    val context = LocalContext.current
    val app = context.applicationContext as App
    var expanded by remember(video.id) { mutableStateOf(false) }
    var download by remember(video.id) { mutableStateOf(false) }
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text("Streaming · No local video", style = MaterialTheme.typography.labelMedium)
        Box {
            TextButton(onClick = { expanded = true }) {
                Text("Quality · " + StreamQuality.from(video.streamQuality).label + " ▾")
            }
            androidx.compose.material3.DropdownMenu(expanded, { expanded = false }) {
                StreamQuality.entries.forEach { choice ->
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text(choice.label) },
                        onClick = {
                            expanded = false
                            app.applicationScope.launch {
                                app.database.videoDao().setStreamQuality(video.id, choice.name)
                            }
                        },
                    )
                }
            }
        }
        TextButton(onClick = { download = true }) { Text("Download for offline playback") }
    }
    if (download) com.ytdlp.downloader.ui.DownloadQualityDialog(
        url = video.sourceUrl, folders = folders, showUnlisted = unlisted,
        onDismiss = { download = false },
        onConfirm = { quality, target ->
            download = false
            DownloadService.updateExisting(context, video, true, quality, target)
        },
    )
}

@Composable
private fun PlayerStorageFooter(video: Video, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val qualityIndicator = playerQualityIndicator(video)
    val sourceUrl = video.sourceUrl.trim()
    val sourceLabel = remember(sourceUrl) {
        sourceUrl.removePrefix("https://").removePrefix("http://").removePrefix("www.")
    }
    val fileSizeBytes = remember(video.filePath, video.sizeBytes) {
        val fromFile = File(video.filePath).takeIf { it.exists() }?.length() ?: 0L
        if (fromFile > 0L) fromFile else video.sizeBytes
    }
    val storedResolution = remember(video.id, video.videoWidthPx, video.videoHeightPx) {
        if (video.videoWidthPx > 0 && video.videoHeightPx > 0) {
            video.videoWidthPx to video.videoHeightPx
        } else {
            null
        }
    }
    var videoResolution by remember(video.id, storedResolution) {
        mutableStateOf(storedResolution)
    }
    LaunchedEffect(video.filePath, video.isAudioOnly, storedResolution) {
        if (storedResolution != null) {
            videoResolution = storedResolution
            return@LaunchedEffect
        }
        videoResolution = if (video.isAudioOnly) {
            null
        } else {
            withContext(Dispatchers.IO) {
                MediaProbe.videoResolution(video.filePath)
            }
        }
    }
    val fileMetaLabel = remember(fileSizeBytes, videoResolution) {
        formatPlayerFileMeta(fileSizeBytes, videoResolution)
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
            Spacer(Modifier.height(4.dp))
            Text(
                fileMetaLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (fileMetaLabel.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                fileMetaLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun formatPlayerFileMeta(sizeBytes: Long, resolution: Pair<Int, Int>?): String {
    val sizeLabel = StorageStats.formatBytes(sizeBytes)
    return if (resolution != null) {
        "$sizeLabel · ${resolution.first}×${resolution.second}"
    } else {
        sizeLabel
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
            description = "Full description with a link at 3:21 to the chorus.",
            chaptersJson = VideoChapters.encode(
                listOf(
                    StoredChapter(startMs = 0L, title = "Intro"),
                    StoredChapter(startMs = 201_000L, title = "Chorus"),
                ),
            ),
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
                        Text(
                            formatSeekSkipLabel(
                                1f,
                                forward = false,
                                baseSecAt1x = SettingsRepository.DEFAULT_SKIP_DURATION_SEC_AT_1X.toFloat(),
                            ),
                        )
                    }
                    FilledTonalIconButton(onClick = {}, modifier = Modifier.size(72.dp)) {
                        Icon(
                            Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                    FilledTonalIconButton(onClick = {}, modifier = Modifier.size(56.dp)) {
                        Text(
                            formatSeekSkipLabel(
                                1f,
                                forward = true,
                                baseSecAt1x = SettingsRepository.DEFAULT_SKIP_DURATION_SEC_AT_1X.toFloat(),
                            ),
                        )
                    }
                    FilledTonalIconButton(onClick = {}, modifier = Modifier.size(56.dp)) {
                        Icon(Icons.Filled.SkipNext, contentDescription = null)
                    }
                }

                Spacer(Modifier.height(8.dp))

                PlayerChaptersSection(
                    chapters = sampleVideo.parsedChapters(),
                    positionMs = positionMs,
                    onChapterSeek = {},
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(8.dp))

                PlayerDescriptionSection(
                    onRefresh = {},
                    description = sampleVideo.description.orEmpty(),
                    durationMs = durationMs,
                    onTimestampSeek = {},
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(8.dp))

                PlayerBookmarksSection(
                    bookmarks = listOf(
                        Bookmark(
                            id = 1,
                            videoId = sampleVideo.id,
                            positionMs = 45_000L,
                            label = "Bookmark 1",
                        ),
                    ),
                    showUpdateThumbnail = true,
                    isCapturingThumbnail = false,
                    controllerReady = true,
                    onAddBookmark = {},
                    onSetStartBookmark = {},
                    onBookmarkSeek = {},
                    onUpdateBookmarkLabel = { _, _ -> },
                    onDeleteBookmark = {},
                    onUpdateThumbnail = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                )

                PlayerToolsSection(
                    semitones = transposeSemitones,
                    onSemitonesChange = { transposeSemitones = it },
                    speed = 1f,
                    onSpeedChange = {},
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(16.dp))

                PlayerStorageFooter(
                    video = sampleVideo,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }
}
