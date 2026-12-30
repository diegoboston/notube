package com.ytdlp.downloader.service

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.ytdlp.downloader.App
import com.ytdlp.downloader.DownloadProgress
import com.ytdlp.downloader.MainActivity
import com.ytdlp.downloader.R
import com.ytdlp.downloader.data.DownloadSaveTarget
import com.ytdlp.downloader.data.DownloadStatus
import com.ytdlp.downloader.data.MoviesDir
import com.ytdlp.downloader.data.Video
import com.ytdlp.downloader.data.VideoMetadataProbe
import com.ytdlp.downloader.data.VideoQuality
import com.ytdlp.downloader.data.downloadFileBaseName
import com.ytdlp.downloader.data.resolvedChaptersJson
import com.ytdlp.downloader.data.resolvedDescription
import com.ytdlp.downloader.data.resolvedDurationSec
import com.ytdlp.downloader.data.resolvedTitle
import com.ytdlp.downloader.util.MediaProbe
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class DownloadService : LifecycleService() {

    private val activeJobs = AtomicInteger(0)
    private val reservedDownloadBases = mutableSetOf<File>()

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val url = intent?.getStringExtra(EXTRA_URL)
        if (intent == null || url.isNullOrBlank()) {
            stopIfIdle()
            return START_NOT_STICKY
        }

        val retryId = intent.getLongExtra(EXTRA_RETRY_ID, -1L).takeIf { it >= 0 }
        val preparedRowId = intent.getLongExtra(EXTRA_PREPARED_ROW_ID, -1L).takeIf { it >= 0 }
        val quality = intent.getStringExtra(EXTRA_QUALITY)
            ?.let { VideoQuality.fromName(it) }
            ?: VideoQuality.BEST

        val saveTargetExtra = intent.getStringExtra(EXTRA_SAVE_TARGET)
        val legacyPrivate = intent.getBooleanExtra(EXTRA_SAVE_TO_PRIVATE, false)
        val rootPath = MoviesDir.root(this).absolutePath
        val saveTarget = when {
            saveTargetExtra != null -> DownloadSaveTarget.fromIntentExtra(saveTargetExtra, rootPath)
            legacyPrivate -> DownloadSaveTarget.Unlisted
            else -> DownloadSaveTarget.Main
        }

        // First-line dedupe: refuse to even *enter* runDownload if another
        // start command for the exact same URL is already executing in
        // this process. The DB-level check inside runDownload covers slower
        // races (separate process restart, etc.) but `inFlightUrls` covers
        // the common "user double-tapped Share" / "system redelivered the
        // intent on rotation" case before any disk I/O has happened.
        if (retryId == null && !inFlightUrls.add(url)) {
            Log.i(App.TAG, "Skipping duplicate start for $url — already in flight")
            // The UI may have inserted a placeholder row for this start; drop
            // it so a rejected duplicate doesn't leave a stuck "Preparing…"
            // card in the history list.
            if (preparedRowId != null) {
                val app = applicationContext as App
                lifecycleScope.launch(Dispatchers.IO) {
                    app.clearProgress(preparedRowId)
                    app.repository.getById(preparedRowId)?.let { app.repository.deleteWithFiles(it) }
                }
            }
            stopIfIdle()
            return START_NOT_STICKY
        }

        startForegroundCompat(buildProgressNotification(url, 0, getString(R.string.notif_preparing)))
        activeJobs.incrementAndGet()

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val updateId = intent.getLongExtra(EXTRA_UPDATE_ID, -1L)
                if (updateId >= 0) {
                    updateExisting(updateId, url, intent.action == ACTION_UPGRADE, quality, saveTarget)
                } else {
                    runDownload(url, retryId, preparedRowId, quality, saveTarget)
                }
            } catch (t: Throwable) {
                Log.e(App.TAG, "Top-level download failure for $url", t)
            } finally {
                if (retryId == null) inFlightUrls.remove(url)
                if (activeJobs.decrementAndGet() <= 0) stopIfIdle()
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun updateExisting(id: Long, url: String, upgrade: Boolean, quality: VideoQuality, saveTarget: DownloadSaveTarget) {
        val app = applicationContext as App
        val message = try {
            check(app.ytDlpReady)
            val video = checkNotNull(app.repository.getById(id))
            check(video.sourceUrl == url)
            if (upgrade) {
                upgradeVideo(app, video, quality, saveTarget)
                if (video.playOnly) "Saved for offline playback" else "Video quality updated"
            } else {
                val description = fetchVideoMetadata(url)?.resolvedDescription()
                if (description == null) {
                    "No description available"
                } else {
                    check(app.repository.refreshDescription(video, description))
                    "Description and bookmarks refreshed"
                }
            }
        } catch (e: Exception) {
            Log.w(App.TAG, "Update failed for video $id", e)
            if (upgrade) "Download failed. Original kept." else "Could not refresh description"
        }
        lifecycleScope.launch(Dispatchers.Main) {
            android.widget.Toast.makeText(app, message, android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private suspend fun upgradeVideo(app: App, video: Video, quality: VideoQuality, saveTarget: DownloadSaveTarget) {
        val original = File(video.filePath)
        val folder = if (video.playOnly) saveTarget.outputDir(app) else checkNotNull(original.parentFile)
        check(video.playOnly || original.isFile)
        val staging = File(folder, ".upgrade-${java.util.UUID.randomUUID()}")
        check(staging.mkdir())
        try {
            val request = buildBaseRequest(video.sourceUrl).apply {
                addOption("--no-playlist")
                addOption("-f", quality.ytDlpFormatSelector())
                quality.ytDlpFormatSort(app.settings.maxVideoHeightPx.first())?.let { addOption("-S", it) }
                if (quality.isAudioOnly) {
                    addOption("-x")
                    addOption("--audio-format", "m4a")
                } else addOption("--merge-output-format", "mp4")
                if (video.playOnly) {
                    addOption("--write-thumbnail")
                    addOption("--convert-thumbnails", "jpg")
                }
                addOption("-o", staging.absolutePath.replace("%", "%%") + "/video.%(ext)s")
            }
            var lastPercent = -1
            YoutubeDL.getInstance().execute(request, "upgrade-${video.id}") { progress, _, _ ->
                val percent = progress.toInt().coerceIn(0, 100)
                if (percent != lastPercent) {
                    lastPercent = percent
                    updateProgressNotif(video.sourceUrl, percent, "Downloading $percent%")
                }
            }
            val extensions = if (quality.isAudioOnly) AUDIO_EXTS else VIDEO_EXTS
            val file = checkNotNull(staging.listFiles()?.singleOrNull {
                it.nameWithoutExtension == "video" && it.extension.lowercase() in extensions
            })
            check(file.length() > 0)
            val resolution = if (quality.isAudioOnly) 0 to 0 else checkNotNull(MediaProbe.videoResolution(file.absolutePath))
            if (!video.playOnly) check(VideoQuality.isHdUpgrade(
                video.videoWidthPx, video.videoHeightPx, resolution.first, resolution.second,
            ))
            val base = reserveDownloadBase(folder, video.title)
            try {
                val target = File(folder, "${base.name}.${file.extension}")
                check(!target.exists() && file.renameTo(target))
                val thumb = File(folder, "${base.name}.jpg").takeIf {
                    video.playOnly && !it.exists() && File(staging, "video.jpg").renameTo(it)
                }
                var committed = false
                try {
                    committed = if (video.playOnly) {
                        app.database.videoDao().finishOffline(video.id, target.absolutePath, target.length(),
                            thumb?.absolutePath, quality.isAudioOnly, quality.name, resolution.first, resolution.second) == 1
                    } else app.repository.upgradeVideo(video, target, resolution)
                    check(committed)
                } finally {
                    if (!committed) {
                        target.delete()
                        thumb?.delete()
                    }
                }
                if (!video.playOnly && !original.delete()) Log.w(App.TAG, "Could not remove previous file for ${video.id}")
            } finally {
                synchronized(reservedDownloadBases) { reservedDownloadBases.remove(base) }
            }
        } finally {
            staging.deleteRecursively()
        }
    }

    private suspend fun runDownload(
        url: String,
        retryId: Long?,
        preparedRowId: Long?,
        qualityFromIntent: VideoQuality,
        saveTarget: DownloadSaveTarget,
    ) {
        val app = applicationContext as App
        val rootPath = MoviesDir.root(app).absolutePath

        // Dedupe re-entrant share/start calls. Without this, sharing the
        // same URL twice (or sharing while the first download is still
        // running, or rotating the device with the SEND intent still in
        // `getIntent()`) would queue a parallel yt-dlp run and ultimately
        // create a duplicate row + duplicate file on disk. The retry path
        // is exempt because it deliberately re-uses the existing row. The
        // prepared path is also exempt: the UI already created the row we're
        // about to fill in, so `findBySourceUrl` would match *our own* row.
        var effectiveRetryId = retryId
        if (retryId == null && preparedRowId == null) {
            val existing = app.repository.findBySourceUrl(url)
            when (existing?.downloadStatus) {
                DownloadStatus.DOWNLOADING -> {
                    Log.i(App.TAG, "Skipping duplicate download — $url already in flight (id=${existing.id})")
                    return
                }
                DownloadStatus.COMPLETE -> {
                    Log.i(App.TAG, "Skipping duplicate download — $url already downloaded (id=${existing.id})")
                    return
                }
                DownloadStatus.FAILED -> {
                    // Re-use the failed row instead of leaving a dead one
                    // around AND creating a fresh row for the same URL.
                    Log.i(App.TAG, "Re-trying previously failed $url (id=${existing.id})")
                    effectiveRetryId = existing.id
                }
                null -> Unit
            }
        }

        // Wait briefly if yt-dlp init from App is still in flight.
        var waited = 0
        while (!app.ytDlpReady && waited < 30_000) {
            delay(250)
            waited += 250
        }
        if (!app.ytDlpReady) {
            persistFailure(
                app, effectiveRetryId ?: preparedRowId, url,
                titleHint = url, errorMessage = "yt-dlp not initialised",
                logs = "App.ytDlpReady stayed false for 30s — initialisation never finished."
            )
            return
        }

        // Playlist fan-out: a shared link like `youtube.com/playlist?list=…`
        // resolves to multiple `entries`. Without this, yt-dlp happily
        // downloaded every entry into Movies/NoTube but only the first one
        // got a row with the right title — the rest waited for the orphan
        // scanner to pick them up later under their bare file names. We
        // probe with `--flat-playlist` (a cheap metadata-only call), and
        // if we see more than one entry we recursively enqueue a single-
        // video download per entry URL, which goes through the same
        // dedupe + DB-row creation path and produces correctly titled
        // rows for each. Retries skip this path: the user is
        // re-downloading a known single video, not a playlist.
        //
        // The probe itself is a full yt-dlp network round-trip, so we only
        // pay for it when the URL actually looks like a playlist/album/set
        // (see [urlMightBePlaylist]). The overwhelmingly common "share one
        // video" case skips it entirely, shaving a couple of seconds before
        // the real metadata fetch + download begin.
        if (retryId == null && urlMightBePlaylist(url)) {
            val entries = probePlaylistEntries(url)
            if (entries.size > 1) {
                Log.i(App.TAG, "Playlist detected for $url — fanning out ${entries.size} entries")
                // A placeholder row was created up-front for the *playlist*
                // URL itself; it has no download of its own once we fan out,
                // so drop it before enqueuing the per-entry rows.
                if (preparedRowId != null) {
                    app.clearProgress(preparedRowId)
                    app.repository.getById(preparedRowId)?.let { app.repository.deleteWithFiles(it) }
                }
                // Walk the playlist back-to-front so the *first* entry is
                // enqueued last. The history list sorts by createdAt
                // (and the row gets re-stamped on COMPLETE), so processing
                // in reverse leaves the user looking at playlist item #1
                // at the top of the list — i.e. the natural reading
                // order of the playlist itself, not the inverse "last
                // entry on top" order you'd otherwise get from a
                // chronological queue.
                for (entry in entries.reversed()) {
                    // Each entry runs through the full single-video flow:
                    // its own DB row and download. Wrap in runCatching so
                    // a single dead/private/region-locked entry doesn't
                    // abandon the rest of the playlist — the per-entry
                    // failure is already logged + persisted as a FAILED
                    // row by runDownload's own try/catch.
                    runCatching { runDownload(entry, null, null, qualityFromIntent, saveTarget) }
                        .onFailure { Log.w(App.TAG, "Playlist entry $entry failed", it) }
                }
                return
            }
        }

        val outDir = saveTarget.outputDir(app)
        Log.i(App.TAG, "Downloading $url -> ${outDir.absolutePath}")

        val logBuilder = StringBuilder()
        fun appendLog(line: String) {
            if (line.isBlank()) return
            logBuilder.appendLine(line)
            // Keep memory bounded; YouTube can spew megabytes if very verbose.
            if (logBuilder.length > 256 * 1024) {
                logBuilder.delete(0, logBuilder.length - 200 * 1024)
            }
        }

        // Quality comes from the share/retry dialog via the service intent.
        val quality = qualityFromIntent

        // 1. Reserve a DB row so the UI can show the in-flight item. Retries
        //    reuse their existing row; freshly shared URLs reuse the
        //    placeholder the UI already inserted (preparedRowId) so the card
        //    that has been on screen since "confirm" is filled in rather than
        //    duplicated. Only fall back to a brand-new row if neither exists.
        val reuseRowId = effectiveRetryId ?: preparedRowId
        var videoRow = if (reuseRowId != null) {
            app.repository.getById(reuseRowId)?.copy(
                status = DownloadStatus.DOWNLOADING.name,
                errorMessage = null,
                logs = null,
                createdAt = System.currentTimeMillis(),
                isAudioOnly = quality.isAudioOnly,
                downloadQuality = quality.name,
            ) ?: newPlaceholder(url, quality)
        } else {
            newPlaceholder(url, quality)
        }
        videoRow = if (videoRow.id == 0L) {
            val id = app.repository.insert(videoRow)
            videoRow.copy(id = id)
        } else {
            app.repository.update(videoRow); videoRow
        }
        videoRow = videoRow.copy(
            filePath = MoviesDir.inFlightDownloadPath(outDir, videoRow.id),
        )
        app.repository.update(videoRow)
        app.publishProgress(DownloadProgress(videoRow.id, url, 0, "Resolving link…"))

        // Collect metadata during the same extraction that downloads the media.
        val maxVideoHeightPx = app.settings.maxVideoHeightPx.first()
        val formatSelector = quality.ytDlpFormatSelector()
        val formatSort = quality.ytDlpFormatSort(maxVideoHeightPx)
        val request = buildBaseRequest(url).apply {
            // bestvideo+bestaudio downloads two streams in parallel and ffmpeg
            // merges them, so audio is always full quality even when the user
            // picks LOWEST. See VideoQuality.ytDlpFormatSelector for the exact
            // chain (with fallbacks for sites that only serve combined streams).
            addOption("-f", formatSelector)
            formatSort?.let { addOption("-S", it) }
            if (quality.isAudioOnly) {
                // -x extracts the audio stream into a standalone file; we ask
                // for m4a so playback compatibility (ExoPlayer, headphones,
                // car BT) matches what we'd produce from bestaudio[ext=m4a].
                addOption("-x")
                addOption("--audio-format", "m4a")
            } else {
                addOption("--merge-output-format", "mp4")
            }
            addOption("--no-mtime")
            // Even when the URL is `?v=…&list=…`, only download the single
            // video we resolved above. The playlist case was already
            // expanded to one runDownload call per entry up top.
            addOption("--no-playlist")
            addOption("--write-thumbnail")
            addOption("--convert-thumbnails", "jpg")
            // Verbose so we capture useful diagnostic context if anything
            // goes wrong (signature errors, JS challenges, format negotiation).
            addOption("--verbose")
        }
        appendLog(
            "Format selector: $formatSelector  (profile: ${quality.name}, " +
                "max res: ${formatSort ?: "none"})",
        )

        var lastNotifiedPercent = -1
        val processId = "dl-" + videoRow.id
        val rowId = videoRow.id
        val staging = File(outDir, ".download-${java.util.UUID.randomUUID()}")
        val metadataFile = File(app.cacheDir, "${staging.name}.json")
        var metadata: VideoMetadataProbe? = null
        var stagingCreated = false
        var outputBase: File? = null
        var movedMedia: File? = null
        var movedThumb: File? = null
        var saved = false
        try {
            check(staging.mkdir()) { "Cannot create download directory" }
            stagingCreated = true
            val directory = staging.absolutePath.replace("%", "%%")
            request.addOption("-o", "$directory/media.%(ext)s")
            request.addCommands(listOf(
                "--print-to-file",
                "before_dl:%(.{id,title,fulltitle,uploader,duration,description,chapters})j",
                metadataFile.absolutePath.replace("%", "%%"),
            ))
            val response = YoutubeDL.getInstance().execute(request, processId) { progress, _, line ->
                appendLog(line)
                // The progress reader may see the metadata file before its writer closes.
                if (metadata == null && metadataFile.isFile) {
                    metadata = runCatching { readDownloadMetadata(metadataFile) }.getOrNull()
                    metadata?.let { info ->
                        lifecycleScope.launch(Dispatchers.IO) {
                            app.database.videoDao().setDownloadingTitle(rowId, info.resolvedTitle())
                        }
                    }
                }
                val pct = progress.toInt()
                if (pct != lastNotifiedPercent && pct in 0..100) {
                    lastNotifiedPercent = pct
                    val statusLine = line.lineSequence().lastOrNull { it.isNotBlank() } ?: ""
                    app.publishProgress(DownloadProgress(videoRow.id, url, pct, statusLine.take(200)))
                    updateProgressNotif(url, pct, statusLine.ifBlank { "Downloading $pct%" })
                }
            }
            // Append the final stdout buffer (some lines arrive only on close).
            appendLog(response.out)
            appendLog(response.err)

            val info = metadata ?: readDownloadMetadata(metadataFile)
            val title = info.resolvedTitle()
            videoRow = videoRow.copy(
                title = title,
                uploader = info.uploader,
                durationSec = info.resolvedDurationSec(),
                description = info.resolvedDescription(),
                chaptersJson = info.resolvedChaptersJson(),
            )
            val extensions = if (quality.isAudioOnly) AUDIO_EXTS else VIDEO_EXTS
            val media = staging.listFiles()?.singleOrNull {
                it.nameWithoutExtension == "media" && it.extension.lowercase() in extensions
            } ?: error("Downloaded media file not found")
            val base = reserveDownloadBase(outDir, title)
            outputBase = base
            val finalFile = File(outDir, "${base.name}.${media.extension}")
            check(!finalFile.exists() && media.renameTo(finalFile)) { "Cannot save media" }
            movedMedia = finalFile
            val thumbFile = File(outDir, "${base.name}.jpg").takeIf {
                !it.exists() && File(staging, "media.jpg").renameTo(it)
            }
            movedThumb = thumbFile
            val resolution = if (quality.isAudioOnly) {
                null
            } else {
                MediaProbe.videoResolution(finalFile.absolutePath)
            }
            val durationSec = videoRow.durationSec.takeIf { it > 0L }
                ?: MediaProbe.durationSeconds(finalFile.absolutePath)

            videoRow = videoRow.copy(
                filePath = finalFile.absolutePath,
                thumbnailPath = thumbFile?.absolutePath,
                sizeBytes = finalFile.length(),
                status = DownloadStatus.COMPLETE.name,
                errorMessage = null,
                logs = logBuilder.toString().takeIf { it.isNotBlank() },
                createdAt = System.currentTimeMillis(),
                isAudioOnly = quality.isAudioOnly,
                downloadQuality = quality.name,
                durationSec = durationSec,
                videoWidthPx = resolution?.first ?: 0,
                videoHeightPx = resolution?.second ?: 0,
            )
            app.repository.update(videoRow)
            saved = true
            val importedBookmarks = runCatching {
                app.repository.addBookmarksFromDescription(
                    videoId = videoRow.id,
                    description = videoRow.description,
                    durationSec = videoRow.durationSec,
                )
            }.getOrElse { err ->
                Log.w(App.TAG, "Description bookmark import failed for $url", err)
                0
            }
            if (importedBookmarks > 0) {
                Log.i(App.TAG, "Imported $importedBookmarks description bookmark(s) for $url")
            }
            app.clearProgress(videoRow.id)

            showFinishedNotification(getString(R.string.notif_done_title), title)
        } catch (t: Throwable) {
            val title = metadata?.resolvedTitle() ?: videoRow.title
            if (!saved) {
                movedMedia?.delete()
                movedThumb?.delete()
            }
            // User-initiated cancel: nuke the row and any partial files on
            // disk, no error UI necessary.
            if (t is YoutubeDL.CanceledException) {
                Log.i(App.TAG, "Download cancelled by user for $url")
                runCatching { app.repository.deleteWithFiles(videoRow) }
                app.clearProgress(videoRow.id)
                showFinishedNotification(
                    getString(R.string.notif_cancelled_title),
                    title.ifBlank { url }
                )
                return
            }
            appendLog("EXCEPTION: ${t.message}")
            t.stackTrace.take(8).forEach { appendLog("  at $it") }
            val errMsg = (t.message ?: t::class.java.simpleName).lineSequence()
                .firstOrNull { it.isNotBlank() }?.take(400) ?: "Download failed"
            persistFailure(app, videoRow.id, url, title, errMsg, logBuilder.toString())
            showFinishedNotification(getString(R.string.notif_failed_title), errMsg.take(80))
        } finally {
            metadataFile.delete()
            outputBase?.let { base -> synchronized(reservedDownloadBases) { reservedDownloadBases.remove(base) } }
            if (stagingCreated) staging.deleteRecursively()
        }
    }

    /**
     * Returns the list of entry URLs in [url] when it resolves to a
     * playlist with more than one entry, or an empty list (caller treats
     * that as "single video, fall through"). A single-entry playlist is
     * also returned as empty so the regular single-video path does the
     * actual download — there's nothing to fan out.
     *
     * Implemented with `--flat-playlist --dump-single-json`, which makes
     * yt-dlp emit the playlist's index as a single JSON object containing
     * an `entries` array, with no per-entry network round trips. The
     * extractor populates each entry's `url` with the canonical
     * single-video URL we can hand back to a recursive [runDownload].
     *
     * `--no-playlist` is *also* passed so a URL that points at a single
     * video inside a playlist (the "share while watching one item from a
     * playlist" case — `…/watch?v=…&list=…` on YouTube) is reported as a
     * plain video rather than the entire playlist. Without that, sharing
     * a single video from a 200-track album would queue 200 downloads.
     * For genuinely playlist-only URLs (`…/playlist?list=…`, channel
     * `…/@user/videos`) `--no-playlist` has no effect because there is no
     * single video to fall back to, so we still get the entries we want.
     */
    /**
     * Cheap, offline heuristic: does [url] look like it could resolve to more
     * than one video (a playlist, album, set, channel tab, …)? Used to skip
     * the network playlist probe for ordinary single-video shares. False
     * negatives only mean we treat a multi-entry URL as a single video — the
     * same thing `--no-playlist` already does for the main download — so the
     * heuristic errs toward "probe when in doubt" for known playlist markers.
     */
    private fun urlMightBePlaylist(url: String): Boolean {
        // A shared YouTube video can also carry playlist context.
        val uri = android.net.Uri.parse(url)
        val host = uri.host.orEmpty().lowercase()
        if (host == "youtu.be" || host == "youtube.com" || host.endsWith(".youtube.com")) {
            if (host == "youtu.be" || !uri.getQueryParameter("v").isNullOrBlank() ||
                uri.pathSegments.firstOrNull() in setOf("shorts", "live") ||
                (uri.pathSegments.firstOrNull() == "embed" && uri.lastPathSegment != "videoseries")
            ) return false
        }
        val lower = url.lowercase()
        return PLAYLIST_URL_MARKERS.any { it in lower }
    }

    private fun probePlaylistEntries(url: String): List<String> {
        val request = buildBaseRequest(url).apply {
            addOption("--flat-playlist")
            addOption("--dump-single-json")
            addOption("--no-warnings")
            addOption("--no-playlist")
        }
        val response = try {
            YoutubeDL.getInstance().execute(request, null, null)
        } catch (t: Throwable) {
            Log.w(App.TAG, "Playlist probe failed for $url; treating as single video", t)
            return emptyList()
        }
        val out = response.out.takeIf { it.isNotBlank() } ?: return emptyList()
        val parsed = runCatching { PROBE_JSON.decodeFromString(PlaylistProbe.serializer(), out) }
            .getOrElse {
                Log.w(App.TAG, "Playlist probe JSON unparseable; treating as single video", it)
                return emptyList()
            }
        val type = parsed.type
        val entries = parsed.entries.orEmpty()
        if ((type != "playlist" && type != "multi_video") || entries.size <= 1) {
            return emptyList()
        }
        return entries.mapNotNull { it.bestUrl() }
    }

    /**
     * Metadata-only probe for a single video. Uses `--dump-single-json` so
     * we can read fields (chapters, description) that [VideoInfo] drops.
     */
    private fun fetchVideoMetadata(url: String): VideoMetadataProbe? {
        val request = buildBaseRequest(url).apply {
            addOption("--dump-single-json")
            addOption("--no-playlist")
            addOption("--no-warnings")
        }
        val response = YoutubeDL.getInstance().execute(request, null, null)
        val out = response.out.takeIf { it.isNotBlank() } ?: return null
        return runCatching {
            METADATA_JSON.decodeFromString(VideoMetadataProbe.serializer(), out)
        }.getOrElse {
            Log.w(App.TAG, "Video metadata JSON unparseable for $url", it)
            null
        }
    }

    private fun reserveDownloadBase(outDir: File, title: String): File = synchronized(reservedDownloadBases) {
        val occupiedBases = outDir.list().orEmpty()
            .mapTo(mutableSetOf()) { it.substringBefore('.').lowercase() }
        for (reserved in reservedDownloadBases) {
            if (reserved.parentFile == outDir) occupiedBases.add(reserved.name.lowercase())
        }
        File(outDir, downloadFileBaseName(title, occupiedBases::contains)).also { reservedDownloadBases.add(it) }
    }

    private fun readDownloadMetadata(file: File): VideoMetadataProbe =
        METADATA_JSON.decodeFromString(VideoMetadataProbe.serializer(), file.readText())

    private fun newPlaceholder(url: String, quality: VideoQuality): Video = Video(
        sourceUrl = url,
        title = url,
        uploader = null,
        durationSec = 0L,
        filePath = "",
        thumbnailPath = null,
        sizeBytes = 0L,
        createdAt = System.currentTimeMillis(),
        status = DownloadStatus.DOWNLOADING.name,
        isAudioOnly = quality.isAudioOnly,
        downloadQuality = quality.name,
    )

    /**
     * Base request shared by getInfo and the download itself. Adding the
     * extractor args here means YouTube's `web_safari` player client is
     * tried alongside the default — this is the workaround for the recent
     * "HTTP 403 Forbidden" errors documented in
     * https://github.com/yt-dlp/yt-dlp/issues/15569.
     */
    private fun buildBaseRequest(url: String): YoutubeDLRequest = YoutubeDLRequest(url).apply {
        addOption(
            "--extractor-args",
            "youtube:player_client=default,web_safari,android,ios"
        )
    }

    private suspend fun persistFailure(
        app: App,
        rowId: Long?,
        sourceUrl: String,
        titleHint: String,
        errorMessage: String,
        logs: String,
    ) {
        val now = System.currentTimeMillis()
        val existing = rowId?.let { app.repository.getById(it) }
        val updated = (existing ?: Video(
            sourceUrl = sourceUrl,
            title = titleHint,
            uploader = null,
            durationSec = 0L,
            filePath = "",
            thumbnailPath = null,
            sizeBytes = 0L,
            createdAt = now,
        )).copy(
            status = DownloadStatus.FAILED.name,
            errorMessage = errorMessage,
            logs = logs.takeIf { it.isNotBlank() },
            createdAt = now,
        )
        if (updated.id == 0L) {
            val id = app.repository.insert(updated)
            app.clearProgress(id)
        } else {
            app.repository.update(updated)
            app.clearProgress(updated.id)
        }
        Log.e(App.TAG, "Download failed for $sourceUrl: $errorMessage")
    }

    private fun ensureMoviesDir(): File {
        val movies = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        val dir = File(movies, "NoTube")
        if (!dir.exists() && !dir.mkdirs()) {
            val fallback = File(getExternalFilesDir(Environment.DIRECTORY_MOVIES), "NoTube")
            fallback.mkdirs()
            return fallback
        }
        return dir
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIF_ID_PROGRESS,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIF_ID_PROGRESS, notification)
        }
    }

    private fun updateProgressNotif(url: String, percent: Int, line: String) {
        val notif = buildProgressNotification(url, percent, line)
        NotificationManagerCompat.from(this)
            .takeIf { it.areNotificationsEnabled() }
            ?.notify(NOTIF_ID_PROGRESS, notif)
    }

    private fun buildProgressNotification(url: String, percent: Int, status: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, App.CHANNEL_DOWNLOADS)
            .setContentTitle(getString(R.string.notif_downloading_title))
            .setContentText(status.take(80).ifBlank { url })
            .setSmallIcon(R.drawable.ic_download)
            .setProgress(100, percent.coerceIn(0, 100), percent <= 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .build()
    }

    private fun showFinishedNotification(title: String, text: String) {
        val openIntent = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notif = NotificationCompat.Builder(this, App.CHANNEL_DOWNLOADS)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_download)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()
        NotificationManagerCompat.from(this)
            .takeIf { it.areNotificationsEnabled() }
            ?.notify(NOTIF_ID_DONE_BASE + System.currentTimeMillis().toInt(), notif)
    }

    private fun stopIfIdle() {
        if (activeJobs.get() <= 0) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    companion object {
        const val EXTRA_URL = "extra_url"
        const val EXTRA_RETRY_ID = "extra_retry_id"
        /** Id of a placeholder row the UI already inserted; the service fills
         *  it in instead of creating a fresh row. */
        const val EXTRA_PREPARED_ROW_ID = "extra_prepared_row_id"
        const val EXTRA_QUALITY = "extra_quality"
        /** [DownloadSaveTarget.toIntentExtra] — null/absent means Main. */
        const val EXTRA_SAVE_TARGET = "extra_save_target"
        /** @deprecated Use [EXTRA_SAVE_TARGET] with [DownloadSaveTarget.DEST_UNLISTED]. */
        const val EXTRA_SAVE_TO_PRIVATE = "extra_save_to_private"
        private const val NOTIF_ID_PROGRESS = 1001
        private const val NOTIF_ID_DONE_BASE = 2000
        private val VIDEO_EXTS = setOf("mp4", "mkv", "webm", "mov")

        // Output extensions yt-dlp can produce for audio-only downloads.
        // m4a is the requested format; the others come up if the source
        // didn't have a clean m4a track and yt-dlp fell back. Kept in
        // sync with StatePersister.AUDIO_EXTS.
        private val AUDIO_EXTS = setOf("m4a", "mp3", "opus", "ogg", "aac")

        // Lenient parser so unexpected/extra fields in yt-dlp's JSON
        // (which the project's bundled binary self-updates on each launch)
        // don't crash the playlist probe. Same instance reused across
        // calls — Json is thread-safe.
        private val PROBE_JSON = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        private val METADATA_JSON = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        // Process-lived set of URLs whose downloads are currently being
        // serviced. Backs the cheap "is this already running?" check in
        // `onStartCommand`. ConcurrentHashMap.newKeySet gives us atomic
        // putIfAbsent semantics via `add` returning false for duplicates.
        private val inFlightUrls: MutableSet<String> = ConcurrentHashMap.newKeySet()

        // Substrings that signal a URL may resolve to multiple entries and is
        // therefore worth a `--flat-playlist` probe. Matched case-insensitively
        // against the whole URL. Deliberately limited to unambiguous multi-item
        // markers (YouTube playlists/mixes via `list=`, SoundCloud sets, album
        // pages) so ordinary single-video shares — including TikTok
        // `/@user/video/…` links — skip the probe entirely.
        private val PLAYLIST_URL_MARKERS: List<String> = listOf(
            "list=",
            "/playlist",
            "/sets/",
            "/album",
        )

        private const val EXTRA_UPDATE_ID = "update_id"
        private const val ACTION_UPGRADE = "upgrade"

        fun updateExisting(context: Context, video: Video, upgrade: Boolean,
            quality: VideoQuality = VideoQuality.BEST, target: DownloadSaveTarget = DownloadSaveTarget.Main) {
            val intent = Intent(context, DownloadService::class.java).apply {
                if (upgrade) action = ACTION_UPGRADE
                putExtra(EXTRA_QUALITY, quality.name)
                target.toIntentExtra(MoviesDir.root(context).absolutePath)?.let { putExtra(EXTRA_SAVE_TARGET, it) }
                putExtra(EXTRA_UPDATE_ID, video.id)
                putExtra(EXTRA_URL, video.sourceUrl)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun start(
            context: Context,
            url: String,
            quality: VideoQuality = VideoQuality.BEST,
            retryRowId: Long? = null,
            preparedRowId: Long? = null,
            saveTarget: DownloadSaveTarget = DownloadSaveTarget.Main,
        ) {
            val rootPath = MoviesDir.root(context).absolutePath
            val intent = Intent(context, DownloadService::class.java).apply {
                putExtra(EXTRA_URL, url)
                putExtra(EXTRA_QUALITY, quality.name)
                saveTarget.toIntentExtra(rootPath)?.let { putExtra(EXTRA_SAVE_TARGET, it) }
                if (retryRowId != null) putExtra(EXTRA_RETRY_ID, retryRowId)
                if (preparedRowId != null) putExtra(EXTRA_PREPARED_ROW_ID, preparedRowId)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        /**
         * Send SIGTERM to the yt-dlp child process for [videoRowId]. The
         * worker coroutine will surface a [YoutubeDL.CanceledException]
         * which the service interprets as a user-initiated cancel.
         */
        fun cancel(videoRowId: Long) {
            runCatching { YoutubeDL.getInstance().destroyProcessById("dl-$videoRowId") }
        }
    }
}

/**
 * Minimal slice of yt-dlp's `--dump-single-json` output, just enough to
 * decide whether the URL the user shared is actually a multi-entry
 * playlist and to enumerate the per-entry URLs we'll re-enqueue.
 *
 * `_type` is `"playlist"` (or occasionally `"multi_video"`) for playlist
 * URLs and absent / `"video"` for single videos. The `entries` array is
 * the canonical list of children; with `--flat-playlist` each entry's
 * `url` is the canonical single-video URL we can hand back into
 * [DownloadService.runDownload]. We also keep `webpage_url` as a
 * fallback for extractors that only fill that field.
 */
@Serializable
private data class PlaylistProbe(
    @SerialName("_type") val type: String? = null,
    val entries: List<PlaylistEntry>? = null,
)

@Serializable
private data class PlaylistEntry(
    val id: String? = null,
    val title: String? = null,
    val url: String? = null,
    @SerialName("webpage_url") val webpageUrl: String? = null,
) {
    fun bestUrl(): String? =
        webpageUrl?.takeIf { it.isNotBlank() }
            ?: url?.takeIf { it.isNotBlank() }
}
