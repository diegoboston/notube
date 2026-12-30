package com.ytdlp.downloader.data

import android.content.Context
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart

class FolderRepository(
    private val context: Context,
    private val folderDao: LibraryFolderDao,
    private val videoDao: VideoDao,
) {

    fun observeAll() = folderDao.observeAll().onStart {
        // Seed existing installs too. Never overwrite a restored or reordered folder.
        folderDao.insertIfMissing(LibraryFolder(MoviesDir.STREAM_FOLDER, Long.MIN_VALUE))
    }

    suspend fun getByPath(path: String): LibraryFolder? = folderDao.getByPath(path)

    suspend fun setCollapsed(path: String, isCollapsed: Boolean) {
        folderDao.setCollapsed(path, isCollapsed)
    }

    suspend fun setManualOrder(path: String, manualOrder: Long) =
        folderDao.setManualOrder(path, manualOrder)

    suspend fun upsertFromManifest(mf: ManifestFolder) {
        folderDao.upsert(
            LibraryFolder(
                path = mf.path,
                manualOrder = mf.manualOrder,
                isCollapsed = mf.isCollapsed,
                accentColorArgb = mf.accentColorArgb,
            ),
        )
    }

    suspend fun setAccentColor(path: String, accentColorArgb: Int?) {
        folderDao.setAccentColor(path, accentColorArgb)
    }

    /**
     * Returns the folder path on success.
     */
    suspend fun createFolder(name: String, underPrivate: Boolean = false): Result<LibraryFolder> =
        runCatching {
            val cleaned = MoviesDir.sanitizeFolderName(name)
            require(cleaned.isNotEmpty()) { "Folder name cannot be empty" }
            if (!underPrivate) {
                require(!MoviesDir.isReservedSubdir(cleaned)) { "That folder name is reserved" }
            }
            val parent = if (underPrivate) MoviesDir.privateDir(context) else MoviesDir.root(context)
            val dir = File(parent, cleaned)
            require(!dir.exists()) { "A folder named \"$cleaned\" already exists" }
            check(dir.mkdirs()) { "Could not create folder" }
            val folder = LibraryFolder(
                path = dir.absolutePath,
                manualOrder = System.currentTimeMillis(),
                isCollapsed = false,
            )
            folderDao.upsert(folder)
            folder
        }

    suspend fun renameFolder(folder: LibraryFolder, newName: String): Result<LibraryFolder> =
        runCatching {
            val rootPath = MoviesDir.root(context).absolutePath
            require(folder.path != MoviesDir.STREAM_FOLDER) { "Cannot rename Play-only" }
            require(folder.path != rootPath) { "Cannot rename Root" }
            require(folder.path != MoviesDir.privateDirPath(context)) { "Cannot rename private folder" }
            val cleaned = MoviesDir.sanitizeFolderName(newName)
            require(cleaned.isNotEmpty()) { "Folder name cannot be empty" }
            val oldDir = File(folder.path)
            require(oldDir.isDirectory) { "Folder no longer exists on disk" }
            val newDir = File(oldDir.parentFile, cleaned)
            require(!newDir.exists()) { "A folder named \"$cleaned\" already exists" }
            check(oldDir.renameTo(newDir)) { "Could not rename folder" }
            val newPath = newDir.absolutePath
            val videos = videoDao.observeAll().first()
            for (v in videos) {
                if (!v.filePath.startsWith(folder.path + File.separator)) continue
                val suffix = v.filePath.removePrefix(folder.path)
                val updatedPath = newPath + suffix
                var updated = v.copy(filePath = updatedPath)
                v.thumbnailPath?.let { thumb ->
                    if (thumb.startsWith(folder.path + File.separator)) {
                        updated = updated.copy(
                            thumbnailPath = newPath + thumb.removePrefix(folder.path),
                        )
                    }
                }
                videoDao.update(updated)
            }
            folderDao.deleteByPath(folder.path)
            val renamed = LibraryFolder(
                path = newPath,
                manualOrder = folder.manualOrder,
                isCollapsed = folder.isCollapsed,
                accentColorArgb = folder.accentColorArgb,
            )
            folderDao.upsert(renamed)
            renamed
        }

    /**
     * Deletes every video in [folder], then the folder directory and DB row.
     * Already-missing files or directories produce warnings only — the call
     * still succeeds when the library rows are cleared.
     */
    suspend fun deleteFolder(folder: LibraryFolder): Result<List<String>> = runCatching {
        require(folder.path != MoviesDir.STREAM_FOLDER) { "Cannot delete Play-only" }
        val warnings = mutableListOf<String>()
        val rootPath = MoviesDir.root(context).absolutePath
        require(folder.path != rootPath) { "Cannot delete Root" }
        require(folder.path != MoviesDir.privateDirPath(context)) { "Cannot delete private folder" }

        val videos = videoDao.observeAll().first().filter {
            MoviesDir.folderScopePath(rootPath, it.filePath) == folder.path
        }
        for (video in videos) {
            if (video.filePath.isNotBlank()) {
                val file = File(video.filePath)
                when {
                    !file.exists() -> warnings += "Media file already removed: ${file.name}"
                    !file.delete() -> warnings += "Could not delete media file: ${file.name}"
                }
            }
            video.thumbnailPath?.let { thumb ->
                val thumbFile = File(thumb)
                if (thumbFile.exists() && !thumbFile.delete()) {
                    warnings += "Could not delete thumbnail: ${thumbFile.name}"
                }
            }
            videoDao.deleteById(video.id)
        }

        val dir = File(folder.path)
        if (dir.exists()) {
            dir.listFiles()?.forEach { entry ->
                if (!entry.exists()) return@forEach
                when {
                    entry.isDirectory -> {
                        if (!entry.deleteRecursively()) {
                            warnings += "Could not fully remove: ${entry.name}"
                        }
                    }
                    !entry.delete() -> warnings += "Could not delete: ${entry.name}"
                }
            }
            when {
                !dir.exists() -> Unit
                dir.delete() -> Unit
                dir.listFiles().isNullOrEmpty() -> warnings += "Could not delete folder directory"
                else -> {
                    dir.deleteRecursively()
                    if (dir.exists()) {
                        warnings += "Folder still contains items that could not be removed"
                    }
                }
            }
        } else {
            warnings += "Folder was already removed from disk"
        }

        folderDao.deleteByPath(folder.path)
        warnings.distinct()
    }

    /**
     * Ensures the NoTube root, the private root, and every immediate
     * subdirectory under each (except dot-prefixed names) have a
     * [LibraryFolder] row.
     */
    suspend fun syncFromDisk() {
        val root = MoviesDir.root(context)
        val rootPath = root.absolutePath
        val privateDir = MoviesDir.privateDir(context)
        val privatePath = privateDir.absolutePath
        val existing = folderDao.observeAll().first().associateBy { it.path }
        if (rootPath !in existing) {
            folderDao.upsert(
                LibraryFolder(
                    path = rootPath,
                    manualOrder = Long.MIN_VALUE,
                    isCollapsed = false,
                ),
            )
        }
        if (privatePath !in existing) {
            folderDao.upsert(
                LibraryFolder(
                    path = privatePath,
                    manualOrder = Long.MIN_VALUE,
                    isCollapsed = false,
                ),
            )
        }
        var orderBase = (existing.values.filter { it.path != MoviesDir.STREAM_FOLDER }.maxOfOrNull { it.manualOrder } ?: System.currentTimeMillis())
        val publicSubdirs = root.listFiles { f ->
            f.isDirectory && !f.name.startsWith('.') && !MoviesDir.isReservedSubdir(f.name)
        }.orEmpty()
        for (dir in publicSubdirs) {
            val path = dir.absolutePath
            if (path in existing) continue
            orderBase -= 1_000L
            folderDao.upsert(
                LibraryFolder(path = path, manualOrder = orderBase, isCollapsed = false),
            )
        }
        val privateSubdirs = privateDir.listFiles { f ->
            f.isDirectory && !f.name.startsWith('.')
        }.orEmpty()
        var privateOrderBase = existing.values
            .filter { MoviesDir.isDirectChildOf(privatePath, it.path) }
            .maxOfOrNull { it.manualOrder }
            ?: System.currentTimeMillis()
        for (dir in privateSubdirs) {
            val path = dir.absolutePath
            if (path in existing) continue
            privateOrderBase -= 1_000L
            folderDao.upsert(
                LibraryFolder(path = path, manualOrder = privateOrderBase, isCollapsed = false),
            )
        }
        for (row in existing.values) {
            if (!LibraryFolder.available(row.path)) {
                folderDao.deleteByPath(row.path)
            }
        }
    }

}
