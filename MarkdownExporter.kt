package com.pribadi.pdfreader.data.export

import com.pribadi.pdfreader.data.local.BookEntity
import com.pribadi.pdfreader.data.local.BookmarkEntity
import com.pribadi.pdfreader.data.local.HighlightEntity

object MarkdownExporter {
    fun build(book: BookEntity, bms: List<BookmarkEntity>, hls: List<HighlightEntity>) = buildString {
        appendLine("# ${book.title}").appendLine()
        appendLine("## Bookmark")
        if (bms.isEmpty()) appendLine("_Belum ada_") else bms.forEach { appendLine("- Halaman ${it.page}") }
        appendLine().appendLine("## Sorotan")
        if (hls.isEmpty()) appendLine("_Belum ada_")
        hls.forEach {
            appendLine("- **Hal ${it.page}**: \"${it.text}\"")
            if (!it.note.isNullOrBlank()) appendLine("  - Catatan: ${it.note}")
        }
    }
}
