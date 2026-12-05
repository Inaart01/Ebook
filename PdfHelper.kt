package com.pribadi.pdfreader.data.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.pribadi.pdfreader.data.local.BookEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

class PdfHelper(private val context: Context) {

    /** Dipanggil setelah user memilih file lewat SAF (OpenDocument). */
    suspend fun importBook(uri: Uri): BookEntity = withContext(Dispatchers.IO) {
        context.contentResolver.takePersistableUriPermission(
            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
        val title = queryName(uri).removeSuffix(".pdf").removeSuffix(".PDF")
        PdfSession(context, uri).use { s ->
            val cover = s.render(0, 480)
            val dir = File(context.filesDir, "covers").apply { mkdirs() }
            val file = File(dir, "${System.currentTimeMillis()}.png")
            file.outputStream().use { cover.compress(Bitmap.CompressFormat.PNG, 90, it) }
            BookEntity(
                title = title, uri = uri.toString(),
                coverPath = file.absolutePath, totalPages = s.pageCount
            )
        }
    }

    private fun queryName(uri: Uri): String =
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (c.moveToFirst() && i >= 0) c.getString(i) else null
        } ?: "Dokumen"
}

/** Satu sesi per buku yang dibuka. PdfRenderer hanya boleh membuka 1 halaman sekali. */
class PdfSession(context: Context, uri: Uri) : AutoCloseable {
    private val fd: ParcelFileDescriptor =
        context.contentResolver.openFileDescriptor(uri, "r")!!
    private val renderer = PdfRenderer(fd)
    private val lock = Mutex()
    val pageCount: Int get() = renderer.pageCount

    suspend fun renderAsync(index: Int, widthPx: Int): Bitmap =
        lock.withLock { withContext(Dispatchers.IO) { render(index, widthPx) } }

    fun render(index: Int, widthPx: Int): Bitmap {
        renderer.openPage(index).use { page ->
            val h = (widthPx.toFloat() / page.width * page.height).toInt()
            val bmp = Bitmap.createBitmap(widthPx, h, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(Color.WHITE) // PdfRenderer wajib dilatari putih
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            return bmp
        }
    }

    override fun close() { renderer.close(); fd.close() }
}
