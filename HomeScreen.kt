package com.pribadi.pdfreader.ui.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.pribadi.pdfreader.data.local.BookEntity
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    onOpenBook: (Long) -> Unit,
    vm: HomeViewModel = viewModel(factory = HomeViewModel.factory(LocalContext.current))
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var menuBook by remember { mutableStateOf<BookEntity?>(null) }
    var deleteBook by remember { mutableStateOf<BookEntity?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        it?.let(vm::importPdf)
    }
    LaunchedEffect(state.message) {
        state.message?.let { snackbar.showSnackbar(it); vm.messageShown() }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = { // di luar grid, jadi tidak ikut scroll
            ExtendedFloatingActionButton(
                onClick = { picker.launch(arrayOf("application/pdf")) },
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text("Impor PDF") }
            )
        }
    ) { pad ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = pad.calculateTopPadding() + 16.dp,
                bottom = pad.calculateBottomPadding() + 96.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Text("Rak Buku", style = MaterialTheme.typography.headlineMedium)
                    if (state.importing) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                }
            }
            state.hero?.let { hero ->
                item(span = { GridItemSpan(maxLineSpan) }) {
                    HeroCard(hero) { onOpenBook(hero.id) }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                OutlinedTextField(
                    value = state.query, onValueChange = vm::setQuery,
                    placeholder = { Text("Cari buku") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    singleLine = true, shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShelfFilter.entries.forEach { f ->
                        FilterChip(
                            selected = state.filter == f,
                            onClick = { vm.setFilter(f) },
                            label = { Text(f.label) }
                        )
                    }
                    AssistChip(
                        onClick = vm::cycleSort,
                        label = { Text("Urutkan: ${state.sort.label}") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.Sort, null) }
                    )
                }
            }
            if (state.books.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        "Belum ada buku. Ketuk Impor PDF untuk menambahkan.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(state.books, key = { it.id }) { book ->
                Box {
                    Column(
                        Modifier.combinedClickable(
                            onClick = { onOpenBook(book.id) },
                            onLongClick = { menuBook = book }
                        )
                    ) {
                        Cover(book, badge = true)
                        Text(
                            book.title, style = MaterialTheme.typography.bodySmall,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuBook?.id == book.id,
                        onDismissRequest = { menuBook = null }
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (book.isFinished) "Baca ulang dari awal" else "Tandai selesai") },
                            onClick = { vm.toggleFinished(book); menuBook = null }
                        )
                        DropdownMenuItem(
                            text = { Text("Hapus") },
                            onClick = { deleteBook = book; menuBook = null }
                        )
                    }
                }
            }
        }
    }

    deleteBook?.let { b ->
        AlertDialog(
            onDismissRequest = { deleteBook = null },
            title = { Text("Hapus buku?") },
            text = { Text("${b.title} beserta bookmark dan catatannya akan dihapus.") },
            confirmButton = { TextButton({ vm.delete(b); deleteBook = null }) { Text("Hapus") } },
            dismissButton = { TextButton({ deleteBook = null }) { Text("Batal") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HeroCard(book: BookEntity, onClick: () -> Unit) {
    Card(
        onClick = onClick, shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Cover(book, Modifier.width(84.dp))
            Column(Modifier.weight(1f).align(Alignment.CenterVertically)) {
                Text("Lanjutkan Membaca", style = MaterialTheme.typography.labelMedium)
                Text(
                    book.title, style = MaterialTheme.typography.titleMedium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { book.progress },
                    color = MaterialTheme.colorScheme.onPrimary,
                    trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = .3f),
                    modifier = Modifier.fillMaxWidth().clip(CircleShape)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Hal ${book.lastPage} dari ${book.totalPages}",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@Composable
private fun Cover(book: BookEntity, modifier: Modifier = Modifier, badge: Boolean = false) {
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f)
            .clip(RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 14.dp, bottomEnd = 14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        AsyncImage(
            model = book.coverPath?.let { File(it) }, contentDescription = book.title,
            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
        )
        if (badge && book.lastOpenedAt > 0) {
            Surface(
                color = Color.Black.copy(alpha = .55f), shape = RoundedCornerShape(10.dp),
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
            ) {
                Text(
                    if (book.isFinished) "✓ Selesai" else "${(book.progress * 100).roundToInt()}%",
                    color = Color.White, style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}
