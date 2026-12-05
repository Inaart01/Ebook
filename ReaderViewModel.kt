package com.pribadi.pdfreader.ui.reader

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pribadi.pdfreader.data.export.MarkdownExporter
import com.pribadi.pdfreader.data.local.AppDatabase
import com.pribadi.pdfreader.data.local.BookEntity
import com.pribadi.pdfreader.data.local.BookmarkEntity
import com.pribadi.pdfreader.data.local.HighlightEntity
import com.pribadi.pdfreader.data.local.OcrPageEntity
import com.pribadi.pdfreader.data.pdf.PdfSession
import com.pribadi.pdfreader.data.pdf.TextExtractor
import com.pribadi.pdfreader.data.pdf.TocItem
import com.pribadi.pdfreader.ui.theme.ReaderTheme
import com.pribadi.pdfreader.util.CropUtil
import com.pribadi.pdfreader.util.OcrHelper
import com.pribadi.pdfreader.util.TtsController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ReadMode { ORIGINAL, REFLOW }

data class ReaderUiState(
    val book: BookEntity? = null,
    val page: Int = 0,            // 0-based; di database disimpan 1-based
    val total: Int = 1,
    val mode: ReadMode = ReadMode.ORIGINAL,
    val theme: ReaderTheme = ReaderTheme.LIGHT,
    val fontSize: Float = 18f,
    val lineHeight: Float = 1.7f,
    val serif: Boolean = true,
    val autoCrop: Boolean = false,
    val zoom: Float = 1f,
    val bitmap: Bitmap? = null,
    val text: String = "",
    val loading: Boolean = true,
    val ocrBusy: Boolean = false,
    val fromOcr: Boolean = false,
    val hud: Boolean = false,
    val toc: List<TocItem> = emptyList(),
    val speaking: Boolean = false,
    val speechRate: Float = 1f,
    val message: String? = null
)

class ReaderViewModel(app: Application, private val bookId: Long) : AndroidViewModel(app) {
    private val dao = AppDatabase.get(app).bookDao()
    private val prefs = app.getSharedPreferences("reader_prefs", Context.MODE_PRIVATE)
    private val tts = TtsController(app)
    private var session: PdfSession? = null
    private var extractor: TextExtractor? = null
    private var loadJob: Job? = null

    private val _ui = MutableStateFlow(
        ReaderUiState(
            theme = ReaderTheme.entries[prefs.getInt("theme", 0).coerceIn(0, ReaderTheme.entries.size - 1)],
            fontSize = prefs.getFloat("font", 18f),
            lineHeight = prefs.getFloat("lh", 1.7f),
            serif = prefs.getBoolean("serif", true)
        )
    )
    val ui = _ui.asStateFlow()
    val bookmarks = dao.observeBookmarks(bookId)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val highlights = dao.observeHighlights(bookId)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init { viewModelScope.launch { open() } }

    private suspend fun open() {
        val book = dao.getBook(bookId) ?: return
        withContext(Dispatchers.IO) {
            val uri = Uri.parse(book.uri)
            session = runCatching { PdfSession(getApplication(), uri) }.getOrNull()
            extractor = runCatching { TextExtractor(getApplication(), uri) }.getOrNull()
        }
        val s = session
        if (s == null) {
            _ui.update { it.copy(book = book, loading = false, message = "File PDF tidak bisa dibuka") }
            return
        }
        val total = s.pageCount
        _ui.update { it.copy(book = book, total = total, page = (book.lastPage - 1).coerceIn(0, total - 1)) }
        loadPage()
        val toc = extractor?.let { runCatching { it.outline() }.getOrDefault(emptyList()) }.orEmpty()
        _ui.update { it.copy(toc = toc) }
    }

    private fun loadPage() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val s = _ui.value
            val sess = session ?: return@launch
            _ui.update { it.copy(loading = true) }
            if (s.mode == ReadMode.ORIGINAL) {
                val bmp = withContext(Dispatchers.Default) {
                    val raw = sess.renderAsync(s.page, 1440)
                    if (s.autoCrop) CropUtil.autoCrop(raw) else raw
                }
                _ui.update { it.copy(bitmap = bmp, loading = false) }
            } else {
                val (t, viaOcr) = textFor(s.page)
                _ui.update { it.copy(text = t, fromOcr = viaOcr, loading = false) }
            }
            dao.updateProgress(bookId, s.page + 1)
        }
    }

    /**
     * Teks halaman (index 0-based). Urutan: lapisan teks PDF, lalu cache OCR,
     * lalu OCR baru untuk halaman scan. Pair kedua true bila hasilnya dari OCR.
     */
    private suspend fun textFor(index: Int): Pair<String, Boolean> {
        val t = extractor?.pageText(index).orEmpty()
        if (t.isNotBlank()) return t to false
        dao.getOcr(bookId, index + 1)?.let { return it to true }
        val sess = session ?: return "" to false
        _ui.update { it.copy(ocrBusy = true) }
        return try {
            val bmp = sess.renderAsync(index, 2000)
            val text = OcrHelper.recognize(bmp)
            if (text.isNotBlank()) dao.putOcr(OcrPageEntity(bookId, index + 1, text))
            text to true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            toast("Pengenalan teks gagal")
            "" to false
        } finally {
            _ui.update { it.copy(ocrBusy = false) }
        }
    }

    // ---- navigasi ----
    fun goTo(index: Int) {
        val s = _ui.value
        val p = index.coerceIn(0, s.total - 1)
        if (p == s.page) return
        stopSpeaking()
        _ui.update { it.copy(page = p) }
        loadPage()
    }
    fun next() = if (_ui.value.page + 1 >= _ui.value.total) toast("Halaman terakhir") else goTo(_ui.value.page + 1)
    fun prev() = if (_ui.value.page == 0) toast("Ini halaman pertama") else goTo(_ui.value.page - 1)
    fun toggleHud() = _ui.update { it.copy(hud = !it.hud) }
    fun hideHud() = _ui.update { it.copy(hud = false) }
    fun toast(m: String) = _ui.update { it.copy(message = m) }
    fun messageShown() = _ui.update { it.copy(message = null) }

    // ---- tampilan ----
    fun setMode(m: ReadMode) { _ui.update { it.copy(mode = m) }; loadPage() }
    fun toggleCrop() { _ui.update { it.copy(autoCrop = !it.autoCrop) }; loadPage() }
    fun cycleZoom() = _ui.update { it.copy(zoom = when (it.zoom) { 1f -> 1.5f; 1.5f -> 2f; else -> 1f }) }
    fun setTheme(t: ReaderTheme) { prefs.edit().putInt("theme", t.ordinal).apply(); _ui.update { it.copy(theme = t) } }
    fun setFontSize(v: Float) { prefs.edit().putFloat("font", v).apply(); _ui.update { it.copy(fontSize = v) } }
    fun setLineHeight(v: Float) { prefs.edit().putFloat("lh", v).apply(); _ui.update { it.copy(lineHeight = v) } }
    fun toggleSerif() {
        val v = !_ui.value.serif
        prefs.edit().putBoolean("serif", v).apply()
        _ui.update { it.copy(serif = v) }
    }

    // ---- TTS (membaca halaman berikutnya otomatis) ----
    fun toggleSpeak() {
        if (_ui.value.speaking) stopSpeaking()
        else { _ui.update { it.copy(speaking = true) }; speakPage() }
    }
    fun cycleRate() {
        _ui.update { it.copy(speechRate = when (it.speechRate) { 1f -> 1.5f; 1.5f -> 2f; else -> 1f }) }
        if (_ui.value.speaking) speakPage()
    }
    private fun speakPage() {
        viewModelScope.launch {
            val s = _ui.value
            val text = textFor(s.page).first
            if (text.isBlank()) {
                stopSpeaking(); toast("Halaman ini tidak punya teks untuk dibacakan"); return@launch
            }
            val ok = tts.speak(text, s.speechRate) { viewModelScope.launch { onPageSpoken() } }
            if (!ok) { stopSpeaking(); toast("Mesin TTS belum siap") }
        }
    }
    private fun onPageSpoken() {
        val s = _ui.value
        if (!s.speaking) return
        if (s.page + 1 < s.total) {
            _ui.update { it.copy(page = s.page + 1) }
            loadPage(); speakPage()
        } else stopSpeaking()
    }
    private fun stopSpeaking() { tts.stop(); _ui.update { it.copy(speaking = false) } }

    // ---- bookmark, highlight, ekspor ----
    fun toggleBookmark() {
        viewModelScope.launch {
            val p = _ui.value.page + 1
            if (bookmarks.value.any { it.page == p }) dao.removeBookmark(bookId, p)
            else dao.addBookmark(BookmarkEntity(bookId = bookId, page = p))
        }
    }
    fun deleteBookmark(b: BookmarkEntity) { viewModelScope.launch { dao.removeBookmark(bookId, b.page) } }
    fun addHighlight(text: String, color: Int) {
        viewModelScope.launch {
            if (text.isNotBlank())
                dao.addHighlight(HighlightEntity(bookId = bookId, page = _ui.value.page + 1, text = text.trim(), color = color))
        }
    }
    fun saveNote(h: HighlightEntity, note: String) {
        viewModelScope.launch { dao.updateHighlight(h.copy(note = note.trim().ifEmpty { null })) }
    }
    fun deleteHighlight(h: HighlightEntity) { viewModelScope.launch { dao.deleteHighlight(h) } }

    fun exportMarkdown(uri: Uri) {
        viewModelScope.launch {
            val book = _ui.value.book ?: return@launch
            val md = MarkdownExporter.build(book, bookmarks.value, highlights.value)
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openOutputStream(uri)!!
                        .use { it.write(md.toByteArray()) }
                }.isSuccess
            }
            toast(if (ok) "Catatan diekspor" else "Gagal mengekspor")
        }
    }

    override fun onCleared() {
        tts.shutdown(); session?.close(); extractor?.close()
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                ReaderViewModel(
                    this[APPLICATION_KEY] as Application,
                    createSavedStateHandle().get<Long>("id")!!
                )
            }
        }
    }
}
