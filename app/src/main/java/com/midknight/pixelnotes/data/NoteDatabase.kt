package com.midknight.pixelnotes.data

import android.content.Context
import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File

@Database(entities = [Note::class, PageEntity::class, FolderEntity::class, CustomFont::class], version = 16, exportSchema = false)
@TypeConverters(Converters::class)
abstract class NoteDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao

    companion object {
        @Volatile
        private var INSTANCE: NoteDatabase? = null

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `folders` (`path` TEXT NOT NULL, `name` TEXT NOT NULL, `parentPath` TEXT, PRIMARY KEY(`path`))")
                db.execSQL("INSERT OR IGNORE INTO `folders` (`path`, `name`, `parentPath`) VALUES ('General', 'General', NULL)")
                db.execSQL("INSERT OR IGNORE INTO `folders` (`path`, `name`, `parentPath`) VALUES ('Trabajo', 'Trabajo', NULL)")
                db.execSQL("INSERT OR IGNORE INTO `folders` (`path`, `name`, `parentPath`) VALUES ('Escuela', 'Escuela', NULL)")
                db.execSQL("INSERT OR IGNORE INTO `folders` (`path`, `name`, `parentPath`) VALUES ('Personal', 'Personal', NULL)")
            }
        }
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `notes` ADD COLUMN `paperStyle` INTEGER NOT NULL DEFAULT 0")
            }
        }
        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `notes` ADD COLUMN `canvasColor` INTEGER NOT NULL DEFAULT -1")
            }
        }
        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `pages` (`pageId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `noteId` INTEGER NOT NULL, `pageNumber` INTEGER NOT NULL, `drawingData` TEXT NOT NULL, `backgroundUri` TEXT, `paperStyle` INTEGER NOT NULL, `canvasColor` INTEGER NOT NULL)")
                db.execSQL("INSERT INTO `pages` (`noteId`, `pageNumber`, `drawingData`, `backgroundUri`, `paperStyle`, `canvasColor`) SELECT `id`, 0, `drawingData`, `backgroundUri`, `paperStyle`, `canvasColor` FROM `notes`")
                db.execSQL("CREATE TABLE IF NOT EXISTS `notes_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `content` TEXT NOT NULL, `date` TEXT NOT NULL, `folder` TEXT NOT NULL)")
                db.execSQL("INSERT INTO `notes_new` (`id`, `title`, `content`, `date`, `folder`) SELECT `id`, `title`, `content`, `date`, `folder` FROM `notes`")
                db.execSQL("DROP TABLE `notes`")
                db.execSQL("ALTER TABLE `notes_new` RENAME TO `notes`")
            }
        }
        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `pages` ADD COLUMN `textData` TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("CREATE TABLE IF NOT EXISTS `custom_fonts` (`name` TEXT NOT NULL, `fileName` TEXT NOT NULL, PRIMARY KEY(`name`))")
            }
        }
        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `pages` ADD COLUMN `imageData` TEXT NOT NULL DEFAULT '[]'")
            }
        }
        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `notes` ADD COLUMN `inTrash` INTEGER NOT NULL DEFAULT 0")
            }
        }
        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `notes` ADD COLUMN `isInfinite` INTEGER NOT NULL DEFAULT 0")
            }
        }
        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `pages` ADD COLUMN `audioData` TEXT NOT NULL DEFAULT '[]'")
            }
        }
        private val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `notes` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
            }
        }
        private val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `notes` ADD COLUMN `pdfPath` TEXT")
                db.execSQL("ALTER TABLE `notes` ADD COLUMN `pdfPageCount` INTEGER NOT NULL DEFAULT 0")
            }
        }
        private val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `notes` ADD COLUMN `syncId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE `notes` SET `syncId` = 'local_' || `id` || '_' || `updatedAt` WHERE `syncId` = ''")
            }
        }

        fun getDatabase(context: Context): NoteDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(context.applicationContext, NoteDatabase::class.java, "pixel_notes_database")
                    .addMigrations(
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11,
                        MIGRATION_11_12,
                        MIGRATION_12_13,
                        MIGRATION_13_14,
                        MIGRATION_14_15,
                        MIGRATION_15_16
                    )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                INSTANCE = instance
                instance
            }
        }

        fun closeDatabase() {
            INSTANCE?.close()
            INSTANCE = null
        }

        fun checkpoint(context: Context) {
            try {
                val db = getDatabase(context)
                db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").close()
            } catch (e: Exception) {
                Log.e("NoteDatabase", "Checkpoint failed", e)
            }
        }

        fun createBackupSnapshot(context: Context, targetFile: File) {
            val canonicalCache = context.cacheDir.canonicalFile
            val canonicalTarget = targetFile.canonicalFile
            val cachePrefix = if (canonicalCache.path.endsWith(File.separator)) {
                canonicalCache.path
            } else {
                canonicalCache.path + File.separator
            }
            if (!canonicalTarget.path.startsWith(cachePrefix)) {
                throw SecurityException("Snapshot target must stay inside cache directory")
            }
            if (canonicalTarget.path.contains('\u0000') || canonicalTarget.path.contains(';')) {
                throw SecurityException("Snapshot target path contains disallowed characters")
            }
            if (canonicalTarget.exists()) canonicalTarget.delete()
            val db = getDatabase(context)
            val escapedPath = canonicalTarget.absolutePath.replace("'", "''")
            try {
                db.openHelper.writableDatabase.execSQL("VACUUM INTO '$escapedPath'")
            } catch (e: SQLiteException) {
                Log.w("NoteDatabase", "VACUUM INTO unavailable, falling back to checkpoint copy", e)
                checkpoint(context)
                val sourceDb = context.getDatabasePath("pixel_notes_database")
                if (!sourceDb.exists()) throw e
                sourceDb.copyTo(canonicalTarget, overwrite = true)
            }
        }
    }
}
