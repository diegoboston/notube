package com.ytdlp.downloader.data

import android.content.Context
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
            repo.observeAllBookmarks(),
            settings.cacheSizeBytes,
        ) { videos, folders, bookmarks, cacheSize ->
            Snapshot(videos, folders, bookmarks, cacheSize)
        }
            .debounce(2_000)
            .distinctUntilChanged()
            .onEach { writeSnapshot(it.videos, it.folders, it.bookmarks, it.cacheSizeBytes) }
            .launchIn(scope)
    }

    private data class Snapshot(
        val videos: List<Video>,
        val folders: List<LibraryFolder>,
        val bookmarks: List<Bookmark>,
        val cacheSizeBytes: Long,
    )

    private suspend fun writeSnapshot(
        videos: List<Video>,
        folders: List<LibraryFolder>,
        bookmarks: List<Bookmark>,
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
                    description = v.description,
                    chaptersJson = v.chaptersJson,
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

        val pathByVideoId = videos.associate { it.id to it.filePath }
        val manifestBookmarks = bookmarks.mapNotNull { bookmark ->
            val path = pathByVideoId[bookmark.videoId]?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            ManifestBookmark(
                filePath = path,
                positionMs = bookmark.positionMs,
                label = bookmark.label,
                createdAt = bookmark.createdAt,
            )
        }

        val manifest = StateManifest(
            version = StateManifest.CURRENT_VERSION,
            savedAt = System.currentTimeMillis(),
            cacheSizeBytes = cacheSizeBytes,
            videos = manifestVideos,
            folders = manifestFolders,
            bookmarks = manifestBookmarks,
            maxVideoHeightPx = settings.maxVideoHeightPx.first(),
            grandparentMode = settings.grandparentMode.first(),
            appIcon = settings.appIcon.first().storedValue,
            unlistedEnabled = settings.unlistedEnabled.first(),
            showBulkSongCollapse = settings.showBulkSongCollapse.first(),
            showShuffle = settings.showShuffle.first(),
            skipDurationSecAt1x = settings.skipDurationSecAt1x.first(),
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
        parsed.maxVideoHeightPx?.let { value ->
            runCatching { settings.setMaxVideoHeightPx(value) }
                .onFailure { Log.w(TAG, "Failed to restore max video height", it) }
        }
        parsed.appIcon?.let { stored ->
            AppIcon.fromStored(stored)?.let { icon ->
                runCatching { settings.setAppIcon(icon) }
                    .onFailure { Log.w(TAG, "Failed to restore app icon", it) }
            }
        } ?: parsed.grandparentMode?.let { value ->
            runCatching { settings.setGrandparentMode(value) }
                .onFailure { Log.w(TAG, "Failed to restore grandparent mode", it) }
        }
        parsed.unlistedEnabled?.let { value ->
            runCatching { settings.setUnlistedEnabled(value) }
                .onFailure { Log.w(TAG, "Failed to restore unlisted enabled", it) }
        }
        parsed.showBulkSongCollapse?.let { value ->
            runCatching { settings.setShowBulkSongCollapse(value) }
                .onFailure { Log.w(TAG, "Failed to restore bulk song collapse", it) }
        }
        parsed.showShuffle?.let { value ->
            runCatching { settings.setShowShuffle(value) }
                .onFailure { Log.w(TAG, "Failed to restore shuffle toggle", it) }
        }
        parsed.skipDurationSecAt1x?.let { value ->
            runCatching { settings.setSkipDurationSecAt1x(value) }
                .onFailure { Log.w(TAG, "Failed to restore skip duration", it) }
        }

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
                description = mv.description,
                chaptersJson = mv.chaptersJson,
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

        if (parsed.bookmarks.isNotEmpty()) {
            val idByPath = repo.observeAll().first()
                .filter { it.filePath.isNotBlank() }
                .associateBy { it.filePath }
            for (mb in parsed.bookmarks) {
                if (!File(mb.filePath).exists()) continue
                val videoId = idByPath[mb.filePath]?.id ?: continue
                runCatching {
                    repo.addBookmark(
                        Bookmark(
                            videoId = videoId,
                            positionMs = mb.positionMs,
                            label = mb.label,
                            createdAt = mb.createdAt,
                        ),
                    )
                }.onFailure { Log.w(TAG, "Failed to restore bookmark at ${mb.filePath}", it) }
            }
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
        root.walkTopDown().maxDepth(3).forEach { file ->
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

            val durationSec = MediaProbe.durationSeconds(file.absolutePath)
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

    companion object {
        private const val TAG = "NoTubePersister"
    }
}
