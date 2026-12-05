package com.pribadi.pdfreader.ui.reader

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pribadi.pdfreader.data.local.BookmarkEntity
import com.pribadi.pdfreader.data.local.HighlightEntity
import com.pribadi.pdfreader.data.pdf.TocItem
import com.pribadi.pdfreader.ui.theme.HighlightColors
import com.pribadi.pdfreader.ui.theme.ReaderTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    onBack: () -> Unit,
    vm: ReaderViewModel = viewModel(factory = ReaderViewModel.Factory)
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val bookmarks by vm.bookmarks.collectAsStateWithLifecycle()
    val highlights by vm.highlights.collectAsStateWithLifecycle()
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val view = LocalView.current
    val clipboard = LocalClipboardManager.current
    var noteFor by remember { mutableStateOf<HighlightEntity?>(null) }
    var copyAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val toolbar = remember { SelectionToolbar { copyAction = it } }

    val exporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { it?.let(vm::exportMarkdown) }

    // layar penuh tanpa status bar; layar tetap menyala saat membaca
    DisposableEffect(Unit) {
        val window = (view.context as Activity).window
        val c = WindowCompat.getInsetsController(window, view)
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c.hide(WindowInsetsCompat.Type.systemBars())
        view.keepScreenOn = true
        onDispose { c.show(WindowInsetsCompat.Type.systemBars()); view.keepScreenOn = false }
    }
    LaunchedEffect(ui.message) { ui.message?.let { snackbar.showSnackbar(it); vm.messageShown() } }
    BackHandler(enabled = drawer.isOpen || ui.hud) {
        if (drawer.isOpen) scope.launch { drawer.close() } else vm.hideHud()
    }

    // trik RTL supaya drawer muncul dari kanan; isinya dikembalikan ke LTR
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        ModalNavigationDrawer(
            drawerState = drawer,
            gesturesEnabled = drawer.isOpen,
            drawerContent = {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    ModalDrawerSheet {
                        Inspector(
                            toc = ui.toc, bookmarks = bookmarks, highlights = highlights,
                            onGo = { vm.goTo(it); scope.launch { drawer.close() } },
                            onDeleteBookmark = vm::deleteBookmark,
                            onDeleteHighlight = vm::deleteHighlight,
                            onEditNote = { noteFor = it },
                            onExport = { exporter.launch("${ui.book?.title ?: "buku"}_catatan.md") }
                        )
                    }
                }
            }
        ) {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Ltr,
                LocalTextToolbar provides toolbar
            ) {
                Box(Modifier.fillMaxSize().background(ui.theme.bg)) {
                    PageArea(ui, highlights.filter { it.page == ui.page + 1 }, vm)
                    if (!ui.hud) Footer(ui, Modifier.align(Alignment.BottomCenter))

                    AnimatedVisibility(
                        ui.hud, Modifier.align(Alignment.TopCenter),
                        enter = slideInVertically { -it } + fadeIn(),
                        exit = slideOutVertically { -it } + fadeOut()
                    ) {
                        TopHud(
                            title = ui.book?.title.orEmpty(),
                            bookmarked = bookmarks.any { it.page == ui.page + 1 },
                            onBack = onBack, onBookmark = vm::toggleBookmark,
                            onMenu = { scope.launch { drawer.open() } }
                        )
                    }
                    AnimatedVisibility(
                        ui.hud, Modifier.align(Alignment.BottomCenter),
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut()
                    ) { BottomHud(ui, vm) }

                    // bar sorot muncul saat teks dipilih (Mode Teks)
                    copyAction?.let { copy ->
                        HighlightBar(
                            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 56.dp),
                            onColor = { idx ->
                                copy()
                                vm.addHighlight(clipboard.getText()?.text.orEmpty(), idx)
                            }
                        )
                    }
                    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
                }
            }
        }
    }

    noteFor?.let { h ->
        var text by remember(h.id) { mutableStateOf(h.note.orEmpty()) }
        AlertDialog(
            onDismissRequest = { noteFor = null },
            title = { Text("Catatan") },
            text = { OutlinedTextField(text, { text = it }, placeholder = { Text("Tulis catatan") }, minLines = 3) },
            confirmButton = { TextButton({ vm.saveNote(h, text); noteFor = null }) { Text("Simpan") } },
            dismissButton = { TextButton({ noteFor = null }) { Text("Batal") } }
        )
    }
}

/** Mencegat menu seleksi bawaan; yang disimpan hanya aksi "salin". */
private class SelectionToolbar(private val onChange: ((() -> Unit)?) -> Unit) : TextToolbar {
    override var status: TextToolbarStatus = TextToolbarStatus.Hidden
        private set

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?
    ) {
        status = TextToolbarStatus.Shown
        onChange(onCopyRequested)
    }

    override fun hide() {
        status = TextToolbarStatus.Hidden
        onChange(null)
    }
}

@Composable
private fun PageArea(ui: ReaderUiState, pageHighlights: List<HighlightEntity>, vm: ReaderViewModel) {
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            // zona sentuh: kiri 25% mundur, kanan 25% maju, tengah 50% HUD
            detectTapGestures { o ->
                val f = o.x / size.width
                when {
                    f < .25f -> vm.prev()
                    f > .75f -> vm.next()
                    else -> vm.toggleHud()
                }
            }
        }
    ) {
        key(ui.page, ui.mode, ui.autoCrop) { // posisi scroll kembali ke awal tiap halaman
            if (ui.mode == ReadMode.ORIGINAL) OriginalPage(ui)
            else ReflowPage(ui, pageHighlights) { vm.setMode(ReadMode.ORIGINAL) }
        }
        if (ui.loading) CircularProgressIndicator(Modifier.align(Alignment.Center))
    }
}

@Composable
private fun OriginalPage(ui: ReaderUiState) {
    val bmp = ui.bitmap ?: return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val image = remember(bmp) { bmp.asImageBitmap() }
        Box(
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .horizontalScroll(rememberScrollState())
        ) {
            Image(
                bitmap = image, contentDescription = "Halaman ${ui.page + 1}",
                colorFilter = ui.theme.pageFilter, // ColorMatrix sepia / AMOLED
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.width(maxWidth * ui.zoom)
            )
        }
    }
}

@Composable
private fun ReflowPage(ui: ReaderUiState, hl: List<HighlightEntity>, onOpenOriginal: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .statusBarsPadding().padding(horizontal = 24.dp, vertical = 32.dp)
    ) {
        if (ui.ocrBusy) {
            Text("Mengenali teks dari gambar…", color = ui.theme.fg, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text("Halaman scan diproses di perangkat, bisa butuh beberapa detik.", color = ui.theme.fg)
        } else if (ui.text.isBlank() && !ui.loading) {
            Text("Tidak ada teks yang bisa dikenali", color = ui.theme.fg, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text("Halaman ini kosong atau gambarnya terlalu buram.", color = ui.theme.fg)
            Spacer(Modifier.height(16.dp))
            Button(onOpenOriginal) { Text("Buka PDF Asli") }
        } else {
            if (ui.fromOcr) {
                Text(
                    "Hasil pengenalan teks (OCR). Bisa ada salah baca, cocokkan dengan PDF Asli.",
                    color = ui.theme.fg.copy(alpha = .6f), style = MaterialTheme.typography.labelSmall
                )
                Spacer(Modifier.height(12.dp))
            }
            val annotated = remember(ui.text, hl) {
                buildAnnotatedString {
                    append(ui.text)
                    hl.forEach { h ->
                        val i = ui.text.indexOf(h.text)
                        if (i >= 0) addStyle(
                            SpanStyle(background = HighlightColors[h.color.coerceIn(0, 2)], color = Color.Black),
                            i, i + h.text.length
                        )
                    }
                }
            }
            SelectionContainer {
                Text(
                    annotated, color = ui.theme.fg, fontSize = ui.fontSize.sp,
                    lineHeight = (ui.fontSize * ui.lineHeight).sp,
                    fontFamily = if (ui.serif) FontFamily.Serif else FontFamily.SansSerif
                )
            }
        }
    }
}

@Composable
private fun Footer(ui: ReaderUiState, modifier: Modifier) {
    val c = ui.theme.fg.copy(alpha = .6f)
    Column(modifier.fillMaxWidth().navigationBarsPadding()) {
        Row(Modifier.padding(horizontal = 14.dp)) {
            Text(
                ui.book?.title.orEmpty(), color = c, style = MaterialTheme.typography.labelSmall,
                maxLines = 1, modifier = Modifier.weight(1f)
            )
            Text("${ui.page + 1} / ${ui.total}", color = c, style = MaterialTheme.typography.labelSmall)
        }
        LinearProgressIndicator(
            progress = { (ui.page + 1f) / maxOf(1, ui.total) },
            trackColor = Color.Transparent, modifier = Modifier.fillMaxWidth().height(3.dp)
        )
    }
}

@Composable
private fun TopHud(
    title: String, bookmarked: Boolean,
    onBack: () -> Unit, onBookmark: () -> Unit, onMenu: () -> Unit
) {
    Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.statusBarsPadding().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") }
            Text(title, maxLines = 1, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            IconButton(onBookmark) {
                Icon(if (bookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, "Bookmark")
            }
            IconButton(onMenu) { Icon(Icons.Default.Menu, "Daftar isi dan catatan") }
        }
    }
}

@Composable
private fun BottomHud(ui: ReaderUiState, vm: ReaderViewModel) {
    Surface(
        tonalElevation = 3.dp, shadowElevation = 8.dp,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier.navigationBarsPadding().heightIn(max = 440.dp)
                .verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // slider halaman: pindah halaman saat jari dilepas
            var pos by remember(ui.page) { mutableFloatStateOf(ui.page + 1f) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Hal ${pos.roundToInt()} / ${ui.total}", Modifier.width(104.dp))
                Slider(
                    value = pos, onValueChange = { pos = it },
                    onValueChangeFinished = { vm.goTo(pos.roundToInt() - 1) },
                    valueRange = 1f..maxOf(2, ui.total).toFloat()
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("PDF Asli")
                Switch(ui.mode == ReadMode.REFLOW, { vm.setMode(if (it) ReadMode.REFLOW else ReadMode.ORIGINAL) })
                Text("Mode Teks")
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Tema")
                ReaderTheme.entries.forEach { t ->
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).background(t.bg)
                            .border(
                                2.dp,
                                if (t == ui.theme) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline,
                                CircleShape
                            )
                            .clickable { vm.setTheme(t) }
                    )
                }
            }
            if (ui.mode == ReadMode.REFLOW) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Huruf", Modifier.width(64.dp))
                    Slider(ui.fontSize, vm::setFontSize, Modifier.weight(1f), valueRange = 14f..28f)
                    FilterChip(ui.serif, vm::toggleSerif, { Text(if (ui.serif) "Serif" else "Sans") })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Jarak", Modifier.width(64.dp))
                    Slider(ui.lineHeight, vm::setLineHeight, valueRange = 1.2f..2.4f)
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Potong margin")
                    Switch(ui.autoCrop, { vm.toggleCrop() })
                    AssistChip(vm::cycleZoom, { Text("Zoom ${(ui.zoom * 100).roundToInt()}%") })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(vm::toggleSpeak) {
                    Icon(if (ui.speaking) Icons.Default.Pause else Icons.Default.PlayArrow, null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (ui.speaking) "Jeda" else "Bacakan")
                }
                AssistChip(vm::cycleRate, { Text("Kecepatan ${ui.speechRate}x") })
            }
        }
    }
}

@Composable
private fun HighlightBar(modifier: Modifier, onColor: (Int) -> Unit) {
    Surface(shape = CircleShape, tonalElevation = 6.dp, shadowElevation = 6.dp, modifier = modifier) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Sorot", style = MaterialTheme.typography.labelLarge)
            HighlightColors.forEachIndexed { i, c ->
                Box(Modifier.size(28.dp).clip(CircleShape).background(c).clickable { onColor(i) })
            }
        }
    }
}

@Composable
private fun Inspector(
    toc: List<TocItem>, bookmarks: List<BookmarkEntity>, highlights: List<HighlightEntity>,
    onGo: (Int) -> Unit, onDeleteBookmark: (BookmarkEntity) -> Unit,
    onDeleteHighlight: (HighlightEntity) -> Unit, onEditNote: (HighlightEntity) -> Unit,
    onExport: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxHeight()) {
        TabRow(selectedTabIndex = tab) {
            listOf("Daftar Isi", "Bookmark", "Catatan").forEachIndexed { i, t ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t, maxLines = 1) })
            }
        }
        LazyColumn(Modifier.weight(1f)) {
            when (tab) {
                0 -> {
                    if (toc.isEmpty()) item { Empty("PDF ini tidak punya daftar isi. Gunakan slider halaman.") }
                    items(toc) { t ->
                        ListItem(
                            headlineContent = { Text(t.title) },
                            supportingContent = { Text("Hal ${t.page + 1}") },
                            modifier = Modifier.clickable { onGo(t.page) }.padding(start = (t.level * 16).dp)
                        )
                    }
                }
                1 -> {
                    if (bookmarks.isEmpty()) item { Empty("Belum ada bookmark. Ketuk ikon bookmark di atas.") }
                    items(bookmarks, key = { it.id }) { b ->
                        ListItem(
                            headlineContent = { Text("Halaman ${b.page}") },
                            trailingContent = {
                                IconButton({ onDeleteBookmark(b) }) { Icon(Icons.Default.Delete, "Hapus") }
                            },
                            modifier = Modifier.clickable { onGo(b.page - 1) }
                        )
                    }
                }
                else -> {
                    if (highlights.isEmpty()) item { Empty("Belum ada sorotan. Pilih teks di Mode Teks.") }
                    items(highlights, key = { it.id }) { h ->
                        ListItem(
                            leadingContent = {
                                Box(
                                    Modifier.size(12.dp).clip(CircleShape)
                                        .background(HighlightColors[h.color.coerceIn(0, 2)])
                                )
                            },
                            headlineContent = { Text(h.text, maxLines = 3) },
                            supportingContent = { Text(listOfNotNull("Hal ${h.page}", h.note).joinToString("\n")) },
                            trailingContent = {
                                Row {
                                    IconButton({ onEditNote(h) }) { Icon(Icons.Default.Edit, "Catatan") }
                                    IconButton({ onDeleteHighlight(h) }) { Icon(Icons.Default.Delete, "Hapus") }
                                }
                            },
                            modifier = Modifier.clickable { onGo(h.page - 1) }
                        )
                    }
                }
            }
        }
        if (tab == 2) {
            FilledTonalButton(onExport, Modifier.fillMaxWidth().padding(16.dp)) { Text("Ekspor catatan ke .md") }
        }
    }
}

@Composable
private fun Empty(msg: String) =
    Text(msg, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
