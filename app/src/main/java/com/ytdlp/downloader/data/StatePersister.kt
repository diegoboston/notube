package com.ytdlp.downloader.data

import android.content.Context
import android.media.MediaMetadataRetriever
import com.ytdlp.downloader.util.MediaProbe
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
    private val folderRepo: FolderRepository,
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
        val dir = MoviesDir.root(context)
        return File(dir, StateManifest.FILE_NAME)
    }

    @OptIn(FlowPreview::class)
    fun startObserving(scope: CoroutineScope) {
        // Combine videos + cache-size pref, debounce so a flurry of progress
        // updates doesn't spam the disk, and rewrite the manifest on each
        // distinct snapshot.
        combine(
            repo.observeAll(),
            folderRepo.observeAll(),
            settings.cacheSizeBytes,
        ) { videos, folders, cacheSize -> Snapshot(videos, folders, cacheSize) }
            .debounce(2_000)
            .distinctUntilChanged()
            .onEach { writeSnapshot(it.videos, it.folders, it.cacheSizeBytes) }
            .launchIn(scope)
    }

    private data class Snapshot(
        val videos: List<Video>,
        val folders: List<LibraryFolder>,
        val cacheSizeBytes: Long,
    )

    private suspend fun writeSnapshot(
        videos: List<Video>,
        folders: List<LibraryFolder>,
        cacheSizeBytes: Long,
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
                    isCollapsed = v.isCollapsed,
                    transposeSemitones = v.transposeSemitones,
                    downloadQuality = v.downloadQuality,
                    videoWidthPx = v.videoWidthPx,
                    videoHeightPx = v.videoHeightPx,
                )
            }

        val manifestFolders = folders.map { f ->
            ManifestFolder(
                path = f.path,
                manualOrder = f.manualOrder,
                isCollapsed = f.isCollapsed,
                accentColorArgb = f.accentColorArgb,
            )
        }

        val manifest = StateManifest(
            version = StateManifest.CURRENT_VERSION,
            savedAt = System.currentTimeMillis(),
            cacheSizeBytes = cacheSizeBytes,
            videos = manifestVideos,
            folders = manifestFolders,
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

        // Restore the user-configured cache limit first so it's in place by
        // the time the UI renders the warning banner.
        runCatching { settings.setCacheSizeBytes(parsed.cacheSizeBytes) }
            .onFailure { Log.w(TAG, "Failed to restore cache size", it) }

        for (mf in parsed.folders) {
            if (!File(mf.path).isDirectory) continue
            runCatching { folderRepo.upsertFromManifest(mf) }
                .onFailure { Log.w(TAG, "Failed to restore folder ${mf.path}", it) }
        }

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
                    File(mv.filePath).extension.lowercase() in MoviesDir.AUDIO_EXTS,
                isCollapsed = mv.isCollapsed,
                transposeSemitones = mv.transposeSemitones,
                downloadQuality = mv.downloadQuality,
                videoWidthPx = mv.videoWidthPx,
                videoHeightPx = mv.videoHeightPx,
            )
            runCatching { repo.insert(v) }
                .onSuccess { id ->
                    imported++
                    if (mv.isPrivate && !MoviesDir.isPrivatePath(MoviesDir.root(context).absolutePath, mv.filePath)) {
                        runCatching { repo.setPrivate(id, makePrivate = true) }
                            .onFailure { Log.w(TAG, "Failed to move restored private video ${mv.title}", it) }
                    }
                }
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
        val root = MoviesDir.root(context)
        if (!root.exists() || !root.canRead()) return@withLock 0

        folderRepo.syncFromDisk()

        val knownPaths = repo.observeAll().first()
            .mapNotNullTo(HashSet()) { it.filePath.takeIf(String::isNotBlank) }

        var imported = 0
        root.walkTopDown().maxDepth(2).forEach { file ->
            if (!file.isFile) return@forEach
            val ext = file.extension.lowercase()
            if (ext !in MoviesDir.VIDEO_EXTS && ext !in MoviesDir.AUDIO_EXTS) return@forEach
            if (file.absolutePath in knownPaths) return@forEach
            if (file.length() <= 0L) return@forEach

            val parentDir = file.parentFile ?: return@forEach
            val baseName = file.nameWithoutExtension
            val isAudio = ext in MoviesDir.AUDIO_EXTS
            val thumb = MoviesDir.THUMB_EXTS
                .map { File(parentDir, "$baseName.$it") }
                .firstOrNull { it.exists() }

            val durationSec = probeDurationSeconds(file)
            val resolution = if (isAudio) null else MediaProbe.videoResolution(file.absolutePath)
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
                videoWidthPx = resolution?.first ?: 0,
                videoHeightPx = resolution?.second ?: 0,
            )
            runCatching { repo.insert(v) }
                .onSuccess { imported++ }
                .onFailure { Log.w(TAG, "Failed to import orphan ${file.name}", it) }
        }
        if (imported > 0) Log.i(TAG, "Imported $imported orphan video(s) under $root")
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
    }
}
