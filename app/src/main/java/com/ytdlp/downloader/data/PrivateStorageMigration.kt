package com.ytdlp.downloader.data

import android.content.Context
import android.util.Log
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File

/**
 * One-time v9→v10 migration: moves legacy `isPrivate=1` rows into
 * `Movies/NoTube/private/` and rewrites their paths before the column
 * is dropped from Room.
 */
object PrivateStorageMigration {

    private const val TAG = "NoTube"

    fun migrateFilesAndPaths(context: Context, db: SupportSQLiteDatabase) {
        val root = MoviesDir.root(context)
        val privateDir = MoviesDir.privateDir(context)
        val rootPath = root.absolutePath
        val privatePath = privateDir.absolutePath

        db.execSQL("DELETE FROM library_folders WHERE path = ?", arrayOf(privatePath))

        val cursor = db.query(
            "SELECT id, filePath, thumbnailPath, isPrivate FROM videos",
        )
        cursor.use {
            val idCol = it.getColumnIndexOrThrow("id")
            val pathCol = it.getColumnIndexOrThrow("filePath")
            val thumbCol = it.getColumnIndexOrThrow("thumbnailPath")
            val privateCol = it.getColumnIndexOrThrow("isPrivate")
            while (it.moveToNext()) {
                val id = it.getLong(idCol)
                val filePath = it.getString(pathCol).orEmpty()
                val thumbPath = it.getString(thumbCol)
                val legacyPrivate = it.getInt(privateCol) == 1

                if (filePath.isBlank()) continue

                val alreadyPrivate = MoviesDir.isPrivatePath(rootPath, filePath)
                if (!legacyPrivate && !alreadyPrivate) continue

                if (alreadyPrivate) {
                    if (legacyPrivate) {
                        db.execSQL("UPDATE videos SET isPrivate = 0 WHERE id = ?", arrayOf(id))
                    }
                    continue
                }

                val file = File(filePath)
                if (!file.exists()) continue

                val targetFile = uniqueTarget(File(privateDir, file.name))
                if (!file.renameTo(targetFile)) {
                    Log.w(TAG, "Could not move private video ${file.name}")
                    continue
                }

                var newThumb: String? = thumbPath
                thumbPath?.let { tp ->
                    val thumb = File(tp)
                    if (thumb.exists()) {
                        val targetThumb = File(privateDir, thumb.name)
                        if (thumb.renameTo(targetThumb)) {
                            newThumb = targetThumb.absolutePath
                        }
                    }
                }

                db.execSQL(
                    "UPDATE videos SET filePath = ?, thumbnailPath = ?, isPrivate = 0 WHERE id = ?",
                    arrayOf(targetFile.absolutePath, newThumb, id),
                )
            }
        }
    }

    private fun uniqueTarget(preferred: File): File {
        if (!preferred.exists()) return preferred
        val dir = preferred.parentFile ?: return preferred
        val base = preferred.nameWithoutExtension
        val ext = preferred.extension
        var n = 1
        while (true) {
            val candidate = File(dir, "${base}_$n.$ext")
            if (!candidate.exists()) return candidate
            n++
        }
    }
}
