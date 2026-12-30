package com.ytdlp.downloader.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.runBlocking

@Database(entities = [Video::class, LibraryFolder::class, Bookmark::class], version = 18, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun videoDao(): VideoDao
    abstract fun libraryFolderDao(): LibraryFolderDao
    abstract fun bookmarkDao(): BookmarkDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        // Adds the isAudioOnly column added in v4. Defaulted to 0 so all
        // pre-existing rows stay classified as full videos — they have a
        // real video track on disk, so the playback UI keeps rendering
        // them as videos.
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE videos ADD COLUMN isAudioOnly INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE videos ADD COLUMN isPrivate INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE videos ADD COLUMN isCollapsed INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE videos ADD COLUMN transposeSemitones INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS library_folders (
                        path TEXT NOT NULL PRIMARY KEY,
                        manualOrder INTEGER NOT NULL,
                        isCollapsed INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent(),
                )
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE library_folders ADD COLUMN accentColorArgb INTEGER"
                )
            }
        }

        /**
         * Privacy is now path-based (`NoTube/private/`). Moves legacy
         * `isPrivate=1` files on disk, then drops the column.
         */
        private fun migration9to10(context: Context) = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                PrivateStorageMigration.migrateFilesAndPaths(context, db)
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS videos_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        sourceUrl TEXT NOT NULL,
                        title TEXT NOT NULL,
                        uploader TEXT,
                        durationSec INTEGER NOT NULL,
                        filePath TEXT NOT NULL,
                        thumbnailPath TEXT,
                        sizeBytes INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        errorMessage TEXT,
                        logs TEXT,
                        lastPositionMs INTEGER NOT NULL,
                        manualOrder INTEGER NOT NULL,
                        isAudioOnly INTEGER NOT NULL,
                        isCollapsed INTEGER NOT NULL,
                        transposeSemitones INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO videos_new (
                        id, sourceUrl, title, uploader, durationSec, filePath,
                        thumbnailPath, sizeBytes, createdAt, status, errorMessage,
                        logs, lastPositionMs, manualOrder, isAudioOnly, isCollapsed,
                        transposeSemitones
                    )
                    SELECT
                        id, sourceUrl, title, uploader, durationSec, filePath,
                        thumbnailPath, sizeBytes, createdAt, status, errorMessage,
                        logs, lastPositionMs, manualOrder, isAudioOnly, isCollapsed,
                        transposeSemitones
                    FROM videos
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE videos")
                db.execSQL("ALTER TABLE videos_new RENAME TO videos")
            }
        }

        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE videos ADD COLUMN downloadQuality TEXT NOT NULL DEFAULT 'BEST'",
                )
            }
        }

        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS bookmarks (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        videoId INTEGER NOT NULL,
                        positionMs INTEGER NOT NULL,
                        label TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        FOREIGN KEY(videoId) REFERENCES videos(id) ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_bookmarks_videoId ON bookmarks(videoId)",
                )
            }
        }

        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE videos ADD COLUMN videoWidthPx INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "ALTER TABLE videos ADD COLUMN videoHeightPx INTEGER NOT NULL DEFAULT 0",
                )
            }
        }

        /** Schedules async resolution probing (snackbar on next UI frame). */
        private fun migration13to14(context: Context) = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                runBlocking {
                    SettingsRepository(context).setResolutionBackfillPending()
                }
            }
        }

        private val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE library_folders ADD COLUMN isCompact INTEGER NOT NULL DEFAULT 0",
                )
            }
        }

        private val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS library_folders_new (
                        path TEXT NOT NULL PRIMARY KEY,
                        manualOrder INTEGER NOT NULL,
                        isCollapsed INTEGER NOT NULL DEFAULT 0,
                        accentColorArgb INTEGER
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO library_folders_new (path, manualOrder, isCollapsed, accentColorArgb)
                    SELECT path, manualOrder, isCollapsed, accentColorArgb FROM library_folders
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE library_folders")
                db.execSQL("ALTER TABLE library_folders_new RENAME TO library_folders")
            }
        }

        private val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE videos ADD COLUMN description TEXT")
                db.execSQL("ALTER TABLE videos ADD COLUMN chaptersJson TEXT")
            }
        }

        private val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE videos ADD COLUMN streamQuality TEXT")
            }
        }

        fun get(ctx: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                ctx.applicationContext,
                AppDatabase::class.java,
                "ytdlp.db"
            )
                .addMigrations(
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                    MIGRATION_8_9,
                    migration9to10(ctx.applicationContext),
                    MIGRATION_10_11,
                    MIGRATION_11_12,
                    MIGRATION_12_13,
                    migration13to14(ctx.applicationContext),
                    MIGRATION_14_15,
                    MIGRATION_15_16,
                    MIGRATION_16_17,
                    MIGRATION_17_18,
                )
                // Keep destructive fallback as a safety net: if a migration
                // is somehow missing or broken the user lands on an empty
                // history rather than a crash loop, and the manifest +
                // folder scan rebuild rows on next launch.
                .fallbackToDestructiveMigration()
                .build()
                .also { instance = it }
        }
    }
}
