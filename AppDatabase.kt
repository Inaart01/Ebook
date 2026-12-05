package com.pribadi.pdfreader.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [BookEntity::class, HighlightEntity::class, BookmarkEntity::class, OcrPageEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao

    companion object {
        /** v1 -> v2: tabel cache hasil OCR. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `ocr_pages` (`bookId` INTEGER NOT NULL, " +
                        "`page` INTEGER NOT NULL, `text` TEXT NOT NULL, PRIMARY KEY(`bookId`, `page`), " +
                        "FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ocr_pages_bookId` ON `ocr_pages` (`bookId`)")
            }
        }

        @Volatile private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                Room.databaseBuilder(
                    context.applicationContext, AppDatabase::class.java, "pdf_reader.db"
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}
