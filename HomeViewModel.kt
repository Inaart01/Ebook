package com.pribadi.pdfreader.ui.home

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pribadi.pdfreader.data.local.AppDatabase
import com.pribadi.pdfreader.data.local.BookEntity
import com.pribadi.pdfreader.data.pdf.PdfHelper
import com.pribadi.pdfreader.data.repository.BookRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class ShelfFilter(val label: String) { ALL("Semua"), READING("Sedang Dibaca"), DONE("Selesai") }
enum class ShelfSort(val label: String) { RECENT("Terakhir"), TITLE("Judul"), PROGRESS("Progres") }

data class HomeUiState(
    val hero: BookEntity? = null,
    val books: List<BookEntity> = emptyList(),
    val filter: ShelfFilter = ShelfFilter.ALL,
    val query: String = "",
    val sort: ShelfSort = ShelfSort.RECENT,
    val importing: Boolean = false,
    val message: String? = null
)

private data class Controls(
    val filter: ShelfFilter, val query: String, val sort: ShelfSort,
    val busy: Boolean, val message: String?
)

class HomeViewModel(private val repo: BookRepository) : ViewModel() {
    private val filter = MutableStateFlow(ShelfFilter.ALL)
    private val query = MutableStateFlow("")
    private val sort = MutableStateFlow(ShelfSort.RECENT)
    private val busy = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)

    private val controls = combine(filter, query, sort, busy, message) { f, q, s, b, m ->
        Controls(f, q, s, b, m)
    }

    val state: StateFlow<HomeUiState> =
        combine(repo.books, repo.lastOpened, controls) { all, last, c ->
            val shown = all
                .filter {
                    when (c.filter) {
                        ShelfFilter.ALL -> true
                        ShelfFilter.READING -> it.lastOpenedAt > 0 && !it.isFinished
                        ShelfFilter.DONE -> it.isFinished
                    }
                }
                .filter { it.title.contains(c.query, ignoreCase = true) }
                .let { list ->
                    when (c.sort) {
                        ShelfSort.RECENT -> list // sudah urut dari query DAO
                        ShelfSort.TITLE -> list.sortedBy { it.title.lowercase() }
                        ShelfSort.PROGRESS -> list.sortedByDescending { it.progress }
                    }
                }
            HomeUiState(last, shown, c.filter, c.query, c.sort, c.busy, c.message)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun setFilter(f: ShelfFilter) { filter.value = f }
    fun setQuery(q: String) { query.value = q }
    fun cycleSort() {
        sort.value = ShelfSort.entries[(sort.value.ordinal + 1) % ShelfSort.entries.size]
    }
    fun messageShown() { message.value = null }

    fun importPdf(uri: Uri) = viewModelScope.launch {
        busy.value = true
        message.value = runCatching { repo.import(uri) }
            .fold({ "Buku ditambahkan ke rak" }, { "Gagal mengimpor PDF" })
        busy.value = false
    }

    fun delete(book: BookEntity) = viewModelScope.launch {
        repo.delete(book)
        message.value = "Buku dihapus beserta catatannya"
    }

    fun toggleFinished(book: BookEntity) = viewModelScope.launch {
        repo.setFinished(book, !book.isFinished)
    }

    companion object {
        fun factory(context: Context) = viewModelFactory {
            initializer {
                val app = context.applicationContext
                HomeViewModel(BookRepository(AppDatabase.get(app).bookDao(), PdfHelper(app)))
            }
        }
    }
}
