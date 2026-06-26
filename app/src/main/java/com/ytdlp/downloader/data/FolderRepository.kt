package com.ytdlp.downloader.data

import android.content.Context
import java.io.File
import kotlinx.coroutines.flow.first

class FolderRepository(
    private val context: Context,
    private val folderDao: LibraryFolderDao,
    private val videoDao: VideoDao,
) {

    fun observeAll() = folderDao.observeAll()

    suspend fun getByPath(path: String): LibraryFolder? = folderDao.getByPath(path)

    suspend fun setCollapsed(path: String, isCollapsed: Boolean) {
        val f = folderDao.getByPath(path) ?: return
        val updated = if (isCollapsed) {
            f.copy(isCollapsed = true)
        } else {
            f.copy(isCollapsed = false, isCompact = false)
        }
        if (updated == f) return
        folderDao.update(updated)
    }

    suspend fun setCompact(path: String, isCompact: Boolean) {
        val f = folderDao.getByPath(path) ?: return
        if (f.isCollapsed || f.isCompact == isCompact) return
        folderDao.update(f.copy(isCompact = isCompact))
    }

    suspend fun setManualOrder(path: String, manualOrder: Long) =
        folderDao.setManualOrder(path, manualOrder)

    suspend fun upsertFromManifest(mf: ManifestFolder) {
        folderDao.upsert(
            LibraryFolder(
                path = mf.path,
                manualOrder = mf.manualOrder,
                isCollapsed = mf.isCollapsed,
                isCompact = mf.isCompact,
                accentColorArgb = mf.accentColorArgb,
            ),
        )
    }

    suspend fun setAccentColor(path: String, accentColorArgb: Int?) {
        val f = folderDao.getByPath(path) ?: return
        if (f.accentColorArgb == accentColorArgb) return
        folderDao.update(f.copy(accentColorArgb = accentColorArgb))
    }

    /**
     * Returns the folder path on success.
     */
    suspend fun createFolder(name: String): Result<LibraryFolder> = runCatching {
        val cleaned = MoviesDir.sanitizeFolderName(name)
        require(cleaned.isNotEmpty()) { "Folder name cannot be empty" }
        require(!MoviesDir.isReservedSubdir(cleaned)) { "That folder name is reserved" }
        val root = MoviesDir.root(context)
        val dir = File(root, cleaned)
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
                isCompact = folder.isCompact,
                accentColorArgb = folder.accentColorArgb,
            )
            folderDao.upsert(renamed)
            renamed
        }

    /** Deletes an empty folder from disk and the DB. */
    suspend fun deleteEmptyFolder(folder: LibraryFolder): Result<Unit> = runCatching {
        val rootPath = MoviesDir.root(context).absolutePath
        require(folder.path != rootPath) { "Cannot delete Root" }
        val dir = File(folder.path)
        val hasVideos = videoDao.observeAll().first().any {
            MoviesDir.folderScopePath(rootPath, it.filePath) == folder.path
        }
        require(!hasVideos) { "Folder is not empty" }
        val files = dir.listFiles()
        require(files == null || files.isEmpty()) { "Folder is not empty" }
        if (dir.exists()) check(dir.delete()) { "Could not delete folder" }
        folderDao.deleteByPath(folder.path)
    }

    /**
     * Ensures the NoTube root and every immediate subdirectory (except dot-
     * prefixed names) have a [LibraryFolder] row.
     */
    suspend fun syncFromDisk() {
        val root = MoviesDir.root(context)
        val rootPath = root.absolutePath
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
        val subdirs = root.listFiles { f ->
            f.isDirectory && !f.name.startsWith('.') && !MoviesDir.isReservedSubdir(f.name)
        } ?: return
        var orderBase = (existing.values.maxOfOrNull { it.manualOrder } ?: System.currentTimeMillis())
        for (dir in subdirs) {
            val path = dir.absolutePath
            if (path in existing) continue
            orderBase -= 1_000L
            folderDao.upsert(
                LibraryFolder(path = path, manualOrder = orderBase, isCollapsed = false),
            )
        }
        for (row in existing.values) {
            if (!File(row.path).isDirectory) {
                folderDao.deleteByPath(row.path)
            }
        }
        folderDao.deleteByPath(MoviesDir.privateDirPath(context))
    }

}
