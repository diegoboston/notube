package com.ytdlp.downloader.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.os.Environment
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Reads + writes the [StateManifest] JSON next to the downloaded videos.
 *
 * Strategy:
 * - On every change to the videos table OR the cache-size pref, we rebuild
 *   the manifest and atomically rewrite the file (temp file + rename).
 * - On cold start, [restoreIfNeeded] checks for an empty Room DB and a
 *   readable manifest, then re-inserts every entry whose backing video
 *   file is still on disk. Settings are restored before videos so the
 *   stored cache-size preference takes effect immediately.
 */
class StatePersister(
    private val context: Context,
    private val repo: VideoRepository,
    private val settings: SettingsRepository,
) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    // Serialises restore + scan so the App and the Activity can both kick
    // off an import without ever inserting duplicate rows for the same
    // file path.
    private val importMutex = Mutex()

    /** `/storage/emulated/0/Movies/NoTube/.notube_state.json` (or the app-scoped fallback). */
    private fun manifestFile(): File {
        val dir = ensureMoviesDir()
        return File(dir, StateManifest.FILE_NAME)
    }

    private fun ensureMoviesDir(): File {
        val pub = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        val publicDir = File(pub, "NoTube")
        if (publicDir.exists() || publicDir.mkdirs()) return publicDir
        val fallback = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "NoTube")
        fallback.mkdirs()
        return fallback
    }

    @OptIn(FlowPreview::class)
    fun startObserving(scope: CoroutineScope) {
        // Combine videos + cache-size + video-quality prefs, debounce so a
        // flurry of progress updates doesn't spam the disk, and rewrite the
        // manifest on each distinct snapshot.
        combine(
            repo.observeAll(),
            settings.cacheSizeBytes,
            settings.videoQuality,
        ) { videos, cacheSize, quality -> Snapshot(videos, cacheSize, quality) }
            .debounce(2_000)
            .distinctUntilChanged()
            .onEach { writeSnapshot(it.videos, it.cacheSizeBytes, it.videoQuality) }
            .launchIn(scope)
    }

    private data class Snapshot(
        val videos: List<Video>,
        val cacheSizeBytes: Long,
        val videoQuality: VideoQuality,
    )

    private suspend fun writeSnapshot(
        videos: List<Video>,
        cacheSizeBytes: Long,
        videoQuality: VideoQuality,
    ) {
        // Skip in-flight rows from the snapshot — they describe a download
        // that doesn't have a stable file on disk yet, so they can't be
        // restored anyway.
        val manifestVideos = videos
            .filter { it.downloadStatus == DownloadStatus.COMPLETE && it.filePath.isNotBlank() }
            .map { v ->
                ManifestVideo(
                    sourceUrl = v.sourceUrl,
                    title = v.title,
                    uploader = v.uploader,
                    durationSec = v.durationSec,
                    filePath = v.filePath,
                    thumbnailPath = v.thumbnailPath,
                    sizeBytes = v.sizeBytes,
                    createdAt = v.createdAt,
                    status = v.status,
                    errorMessage = v.errorMessage,
                    lastPositionMs = v.lastPositionMs,
                    manualOrder = v.manualOrder,
                    isAudioOnly = v.isAudioOnly,
                    isPrivate = v.isPrivate,
                    isCollapsed = v.isCollapsed,
                    transposeSemitones = v.transposeSemitones,
                )
            }

        val manifest = StateManifest(
            savedAt = System.currentTimeMillis(),
            cacheSizeBytes = cacheSizeBytes,
            videos = manifestVideos,
            videoQuality = videoQuality.name,
        )

        runCatching { atomicWrite(manifest) }
            .onFailure { Log.w(TAG, "Failed to write state manifest", it) }
    }

    private fun atomicWrite(manifest: StateManifest) {
        val target = manifestFile()
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeText(json.encodeToString(StateManifest.serializer(), manifest))
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            // Some filesystems (e.g. FUSE on emulated SD) don't support rename;
            // fall back to copy + delete.
            target.writeText(tmp.readText())
            tmp.delete()
        }
    }

    /** Returns the number of rows imported, or 0 if nothing happened. */
    suspend fun restoreIfNeeded(): Int = importMutex.withLock {
        // Already populated → don't second-guess the local DB.
        val existing = repo.observeAll().first()
        if (existing.isNotEmpty()) return@withLock 0

        val file = manifestFile()
        if (!file.exists() || !file.canRead()) return@withLock 0

        val parsed = runCatching {
            json.decodeFromString(StateManifest.serializer(), file.readText())
        }.getOrElse {
            Log.w(TAG, "Manifest unreadable, ignoring", it)
            return@withLock 0
        }

        if (parsed.version > StateManifest.CURRENT_VERSION) {
            Log.w(TAG, "Manifest version ${parsed.version} too new, ignoring")
            return@withLock 0
        }

        // Restore the user-configured prefs first so they're in place by the
        // time the UI renders the warning banner / format selector.
        runCatching { settings.setCacheSizeBytes(parsed.cacheSizeBytes) }
            .onFailure { Log.w(TAG, "Failed to restore cache size", it) }
        runCatching { settings.setVideoQuality(VideoQuality.fromName(parsed.videoQuality)) }
            .onFailure { Log.w(TAG, "Failed to restore video quality", it) }

        var imported = 0
        for (mv in parsed.videos) {
            // Only restore videos whose file is still on disk; if the user
            // deleted the .mp4 manually, drop the row too.
            val videoExists = mv.filePath.isNotBlank() && File(mv.filePath).exists()
            if (!videoExists) continue

            val thumb = mv.thumbnailPath?.takeIf { File(it).exists() }
            val v = Video(
                sourceUrl = mv.sourceUrl,
                title = mv.title,
                uploader = mv.uploader,
                durationSec = mv.durationSec,
                filePath = mv.filePath,
                thumbnailPath = thumb,
                sizeBytes = File(mv.filePath).length().takeIf { it > 0 } ?: mv.sizeBytes,
                createdAt = mv.createdAt,
                status = mv.status,
                errorMessage = mv.errorMessage,
                logs = null,
                lastPositionMs = mv.lastPositionMs,
                manualOrder = mv.manualOrder ?: mv.createdAt,
                // Manifests written by old builds default this to false; for
                // those, the file extension is the next-best signal.
                isAudioOnly = mv.isAudioOnly ||
                    File(mv.filePath).extension.lowercase() in AUDIO_EXTS,
                isPrivate = mv.isPrivate,
                isCollapsed = mv.isCollapsed,
                transposeSemitones = mv.transposeSemitones,
            )
            runCatching { repo.insert(v) }
                .onSuccess { imported++ }
                .onFailure { Log.w(TAG, "Failed to import ${mv.title}", it) }
        }
        Log.i(TAG, "Restored $imported videos from $file")
        return@withLock imported
    }

    /**
     * Walk the public Movies/NoTube directory and import every video file
     * that isn't already in the Room DB. Useful when the user manually
     * dropped files into the folder, or the manifest is missing/corrupted.
     *
     * Returns the number of newly imported rows.
     */
    suspend fun scanForOrphans(): Int = importMutex.withLock {
        val dir = ensureMoviesDir()
        if (!dir.exists() || !dir.canRead()) return@withLock 0

        val knownPaths = repo.observeAll().first()
            .mapNotNullTo(HashSet()) { it.filePath.takeIf(String::isNotBlank) }

        val candidates = dir.listFiles { f ->
            val ext = f.extension.lowercase()
            f.isFile && (ext in VIDEO_EXTS || ext in AUDIO_EXTS)
        } ?: return@withLock 0

        var imported = 0
        for (file in candidates) {
            if (file.absolutePath in knownPaths) continue
            if (file.length() <= 0L) continue

            val baseName = file.nameWithoutExtension
            val ext = file.extension.lowercase()
            val isAudio = ext in AUDIO_EXTS
            // Match a sibling thumbnail produced by yt-dlp (".jpg"/".webp"/".png").
            val thumb = THUMB_EXTS
                .map { File(dir, "$baseName.$it") }
                .firstOrNull { it.exists() }

            val durationSec = probeDurationSeconds(file)
            val v = Video(
                sourceUrl = "",
                title = baseName,
                uploader = null,
                durationSec = durationSec,
                filePath = file.absolutePath,
                thumbnailPath = thumb?.absolutePath,
                sizeBytes = file.length(),
                createdAt = file.lastModified().takeIf { it > 0 } ?: System.currentTimeMillis(),
                status = DownloadStatus.COMPLETE.name,
                errorMessage = null,
                logs = null,
                isAudioOnly = isAudio,
            )
            runCatching { repo.insert(v) }
                .onSuccess { imported++ }
                .onFailure { Log.w(TAG, "Failed to import orphan ${file.name}", it) }
        }
        if (imported > 0) Log.i(TAG, "Imported $imported orphan video(s) from $dir")
        return@withLock imported
    }

    private fun probeDurationSeconds(file: File): Long {
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(file.absolutePath)
            val ms = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            ms / 1000L
        } catch (t: Throwable) {
            0L
        } finally {
            runCatching { mmr.release() }
        }
    }

    companion object {
        private const val TAG = "NoTubePersister"
        private val VIDEO_EXTS = setOf("mp4", "mkv", "webm", "mov", "m4v", "3gp")
        // Extensions yt-dlp can produce when extracting audio. Kept in
        // sync with the AUDIO_EXTS set in DownloadService — both sides
        // need to agree on what "is an audio-only file" looks like on
        // disk so the orphan scanner doesn't classify a downloaded
        // audio track as an unknown video.
        private val AUDIO_EXTS = setOf("m4a", "mp3", "opus", "ogg", "aac")
        private val THUMB_EXTS = listOf("jpg", "jpeg", "png", "webp")
    }
}
