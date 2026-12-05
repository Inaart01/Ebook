package com.pribadi.pdfreader.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    // Library
    @Query("SELECT * FROM books ORDER BY lastOpenedAt DESC, addedAt DESC")
    fun observeBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE lastOpenedAt > 0 ORDER BY lastOpenedAt DESC LIMIT 1")
    fun observeLastOpened(): Flow<BookEntity?>

    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun getBook(id: Long): BookEntity?

    @Query("SELECT id FROM books WHERE uri = :uri LIMIT 1")
    suspend fun findIdByUri(uri: String): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: BookEntity): Long

    @Query("UPDATE books SET lastPage = :page, lastOpenedAt = :time WHERE id = :id")
    suspend fun updateProgress(id: Long, page: Int, time: Long = System.currentTimeMillis())

    @Delete
    suspend fun deleteBook(book: BookEntity)

    // Bookmarks
    @Query("SELECT * FROM bookmarks WHERE bookId = :bookId ORDER BY page")
    fun observeBookmarks(bookId: Long): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addBookmark(b: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE bookId = :bookId AND page = :page")
    suspend fun removeBookmark(bookId: Long, page: Int)

    // OCR
    @Query("SELECT text FROM ocr_pages WHERE bookId = :bookId AND page = :page")
    suspend fun getOcr(bookId: Long, page: Int): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putOcr(o: OcrPageEntity)

    // Highlights
    @Query("SELECT * FROM highlights WHERE bookId = :bookId ORDER BY page, createdAt")
    fun observeHighlights(bookId: Long): Flow<List<HighlightEntity>>

    @Insert
    suspend fun addHighlight(h: HighlightEntity)

    @Update
    suspend fun updateHighlight(h: HighlightEntity)

    @Delete
    suspend fun deleteHighlight(h: HighlightEntity)
}
