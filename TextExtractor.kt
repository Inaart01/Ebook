package com.pribadi.pdfreader.data.pdf

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class TocItem(val title: String, val page: Int, val level: Int)

class TextExtractor(context: Context, uri: Uri) : AutoCloseable {
    private val doc: PDDocument = context.contentResolver.openInputStream(uri)!!
        .use { PDDocument.load(it) }
    private val stripper = PDFTextStripper()
    private val cache = object : LinkedHashMap<Int, String>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, String>) = size > 12
    }

    /** index berbasis 0 */
    suspend fun pageText(index: Int): String = withContext(Dispatchers.IO) {
        cache.getOrPut(index) {
            stripper.startPage = index + 1
            stripper.endPage = index + 1
            reflow(stripper.getText(doc))
        }
    }

    /** Gabungkan baris hasil kolom PDF menjadi paragraf utuh. */
    private fun reflow(raw: String): String =
        raw.replace("\r", "")
            .replace(Regex("-\n(?=\\p{Ll})"), "")       // sambung kata terpotong
            .split(Regex("\n\\s*\n"))                     // paragraf = baris kosong
            .joinToString("\n\n") { it.replace(Regex("\\s*\n\\s*"), " ").trim() }
            .trim()

    suspend fun outline(): List<TocItem> = withContext(Dispatchers.IO) {
        val out = mutableListOf<TocItem>()
        fun walk(first: PDOutlineItem?, level: Int) {
            var node = first
            while (node != null) {
                val item: PDOutlineItem = node
                val page = runCatching { doc.pages.indexOf(item.findDestinationPage(doc)) }
                    .getOrDefault(-1)
                if (page >= 0) out += TocItem(item.title ?: "-", page, level)
                walk(item.firstChild, level + 1)
                node = item.nextSibling
            }
        }
        walk(doc.documentCatalog.documentOutline?.firstChild, 0)
        out
    }

    override fun close() = doc.close()
}
