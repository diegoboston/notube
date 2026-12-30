package com.ytdlp.downloader.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import androidx.media3.common.*
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.*
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.exoplayer.upstream.Allocator
import com.ytdlp.downloader.App
import com.ytdlp.downloader.data.*
import java.io.IOException
import kotlinx.coroutines.*
import kotlinx.coroutines.android.asCoroutineDispatcher
import kotlinx.coroutines.flow.*

/** Resolve only when ExoPlayer prepares the item. Never expose signed URLs to the session. */
private class PendingStream(
    private val item: MediaItem,
    private val resolve: suspend () -> MediaSource,
) : CompositeMediaSource<Unit>() {
    private var job: Job? = null
    private var child: MediaSource? = null
    private var failure: IOException? = null
    override fun getMediaItem() = item

    override fun prepareSourceInternal(listener: TransferListener?) {
        super.prepareSourceInternal(listener)
        val dispatcher = Handler(checkNotNull(Looper.myLooper())).asCoroutineDispatcher()
        job = CoroutineScope(dispatcher).launch {
            try {
                val source = resolve()
                ensureActive()
                child = source
                prepareChildSource(Unit, source)
            } catch (e: Exception) {
                failure = IOException("Stream unavailable", e)
            }
        }
    }

    override fun onChildSourceInfoRefreshed(id: Unit, source: MediaSource, timeline: Timeline) {
        refreshSourceInfo(timeline)
    }

    override fun maybeThrowSourceInfoRefreshError() {
        failure?.let { throw it }
        super.maybeThrowSourceInfoRefreshError()
    }

    override fun createPeriod(id: MediaSource.MediaPeriodId, allocator: Allocator, startPositionUs: Long) =
        checkNotNull(child).createPeriod(id, allocator, startPositionUs)

    override fun releasePeriod(period: MediaPeriod) = checkNotNull(child).releasePeriod(period)

    override fun releaseSourceInternal() {
        job?.cancel()
        super.releaseSourceInternal()
        child = null
        failure = null
    }
}

internal class StreamPlayback(private val app: App, private val player: ExoPlayer) : Player.Listener {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val resolver = app.streamResolver
    private val meter = DefaultBandwidthMeter.getSingletonInstance(app)
    private val power = app.getSystemService(PowerManager::class.java)
    private var interactive = power.isInteractive
    private var visibleId: Long? = null
    private var current: Video? = null
    private var catalog: StreamCatalog? = null
    private var selected: StreamFormat? = null
    private var cap = MaxVideoHeight.DEFAULT
    private var retried = false
    private var audioFallback = false
    private var generation = 0

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            interactive = intent.action == Intent.ACTION_SCREEN_ON && power.isInteractive
            syncTracks()
        }
    }

    init {
        player.addListener(this)
        app.registerReceiver(screen, IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_SCREEN_ON) })
        scope.launch {
            combine(app.playback.visibleStreamId, app.playback.playableLibrary, app.settings.maxVideoHeightPx) {
                visible, library, limit -> Triple(visible, library, limit)
            }.collect { (visible, library, limit) ->
                visibleId = visible
                val latest = library.find { it.id == current?.id } ?: return@collect
                val changed = cap != limit || latest.streamQuality != current?.streamQuality
                if (changed) audioFallback = false
                cap = limit
                if (!latest.playOnly) {
                    clear()
                    player.setMediaItem(PlaybackMediaMetadata.toPlayableMediaItem(app, latest), player.currentPosition)
                    player.prepare()
                } else {
                    current = latest
                    syncTracks(changed)
                }
            }
        }
        scope.launch {
            val hub = app.playback
            val root = MoviesDir.root(app).absolutePath
            combine(hub.currentVideoId, hub.isPlaying, hub.loopEnabled, hub.playableLibrary) {
                id, playing, looping, library ->
                PlaybackQueue.prefetchUrl(id, library, root, playing, looping)
            }.distinctUntilChanged().collectLatest { url ->
                if (url == null) return@collectLatest
                delay(2_000) // Skip transient selections while the user is browsing.
                try {
                    resolver.prefetch(url)
                    // A long track may outlive the cached URLs. Check once more near its end.
                    if (player.duration - player.currentPosition > 60_000) {
                        while (player.duration - player.currentPosition > 60_000) delay(10_000)
                        resolver.prefetch(url)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Playback will resolve again on demand. Never interrupt the current song.
                }
            }
        }
        scope.launch {
            // Require two consecutive estimates to avoid changing tiers on brief spikes.
            var candidate: Int? = null
            while (true) {
                delay(10_000)
                val desired = if (player.isPlaying && wantsVideo() && current?.streamQuality == "AUTO") {
                    chooseVideo()?.side
                } else null
                if (desired != null && desired == candidate && desired != selected?.side) syncTracks(true)
                candidate = desired
            }
        }
    }

    private fun wantsVideo() = current?.let {
        !audioFallback && StreamQuality.from(it.streamQuality).needsVideo(interactive, visibleId == it.id)
    } == true

    private fun chooseVideo() = catalog?.video(StreamQuality.from(current?.streamQuality), cap, meter.bitrateEstimate)

    private fun disableVideo(disabled: Boolean) {
        val params = player.trackSelectionParameters
        if (params.disabledTrackTypes.contains(C.TRACK_TYPE_VIDEO) != disabled) {
            player.trackSelectionParameters = params.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, disabled).build()
        }
    }

    private fun syncTracks(reselect: Boolean = false) {
        val video = current ?: return
        val visible = wantsVideo()
        val wasDisabled = C.TRACK_TYPE_VIDEO in player.trackSelectionParameters.disabledTrackTypes
        disableVideo(!visible)
        val streams = catalog ?: return
        if (!visible || (!reselect && !wasDisabled && selected != null)) return
        val next = chooseVideo()
        if (next == selected) return
        val position = player.currentPosition
        if (player.playbackState == Player.STATE_ENDED || player.playerError != null) return
        player.setMediaSource(source(video, streams, next), position)
        player.prepare()
    }

    private fun source(video: Video, streams: StreamCatalog, picture: StreamFormat?): MediaSource {
        val item = PlaybackMediaMetadata.toPlayableMediaItem(app, video)
        fun track(format: StreamFormat): MediaSource {
            val http = DefaultHttpDataSource.Factory().setDefaultRequestProperties(format.headers)
            val data = ResolvingDataSource.Factory(http) { spec -> spec.withUri(Uri.parse(format.url)) }
            return ProgressiveMediaSource.Factory(data).createMediaSource(item)
        }
        selected = picture
        val audio = track(checkNotNull(streams.audio()))
        return if (picture == null) audio else MergingMediaSource(true, true, audio, track(picture))
    }

    fun load(video: Video, start: Long, retry: Boolean = false) {
        val token = ++generation
        current = video
        retried = retry
        audioFallback = false
        catalog = null
        selected = null
        disableVideo(!wantsVideo())
        val item = PlaybackMediaMetadata.toPlayableMediaItem(app, video)
        player.setMediaSource(PendingStream(item) {
            val streams = withContext(Dispatchers.IO) { resolver.resolve(video) }
            withContext(Dispatchers.Main) {
                check(token == generation)
                catalog = streams
                val latest = app.playback.playableLibrary.value.find { it.id == video.id } ?: video
                source(latest, streams, if (wantsVideo()) chooseVideo() else null)
            }
        }, start.coerceAtLeast(0))
    }

    override fun onPlayerError(error: PlaybackException) {
        val video = current ?: return
        resolver.invalidate(video.sourceUrl)
        if (!retried && catalog != null) {
            load(video, player.currentPosition, retry = true)
            player.prepare()
        } else if (selected != null && catalog != null) {
            // A video codec or URL failure should not strand an otherwise playable song.
            audioFallback = true
            disableVideo(true)
            player.setMediaSource(source(video, checkNotNull(catalog), null), player.currentPosition)
            player.prepare()
            android.widget.Toast.makeText(app, "Video unavailable. Playing audio only.",
                android.widget.Toast.LENGTH_SHORT).show()
        } else {
            android.widget.Toast.makeText(app, "Stream unavailable. Check your connection and retry.",
                android.widget.Toast.LENGTH_LONG).show()
        }
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        if (current != null && mediaItem?.mediaId != current?.id.toString()) clear()
    }

    fun clear() {
        generation++
        current = null
        selected = null
        catalog = null
        disableVideo(false)
    }

    fun release() {
        scope.cancel()
        app.unregisterReceiver(screen)
        player.removeListener(this)
    }
}
