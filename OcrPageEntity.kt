package com.pribadi.pdfreader.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/** Hasil OCR per halaman, disimpan supaya halaman scan tidak diproses ulang. */
@Entity(
    tableName = "ocr_pages",
    primaryKeys = ["bookId", "page"],
    foreignKeys = [ForeignKey(
        entity = BookEntity::class,
        parentColumns = ["id"], childColumns = ["bookId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("bookId")]
)
data class OcrPageEntity(
    val bookId: Long,
    val page: Int,   // 1-based
    val text: String
)
