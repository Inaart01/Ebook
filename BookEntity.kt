package com.pribadi.pdfreader.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val uri: String,            // content:// URI dari SAF
    val coverPath: String?,     // file PNG di filesDir/covers
    val totalPages: Int,
    val lastPage: Int = 1,
    val lastOpenedAt: Long = 0L,
    val addedAt: Long = System.currentTimeMillis()
) {
    val progress: Float
        get() = if (totalPages == 0) 0f else lastPage.toFloat() / totalPages
    val isFinished: Boolean get() = totalPages > 0 && lastPage >= totalPages
}
