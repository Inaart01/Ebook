package com.pribadi.pdfreader.data.repository

import android.net.Uri
import com.pribadi.pdfreader.data.local.BookDao
import com.pribadi.pdfreader.data.local.BookEntity
import com.pribadi.pdfreader.data.pdf.PdfHelper
import java.io.File

class BookRepository(private val dao: BookDao, private val pdf: PdfHelper) {
    val books = dao.observeBooks()
    val lastOpened = dao.observeLastOpened()

    suspend fun import(uri: Uri) {
        if (dao.findIdByUri(uri.toString()) == null) dao.insertBook(pdf.importBook(uri))
    }

    suspend fun delete(book: BookEntity) {
        dao.deleteBook(book) // bookmark dan highlight ikut terhapus (CASCADE)
        book.coverPath?.let { File(it).delete() }
    }

    suspend fun setFinished(book: BookEntity, finished: Boolean) =
        dao.updateProgress(book.id, if (finished) book.totalPages else 1)
}
