package com.lucas.leitorvoz

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PDFBoxResourceLoader.init(applicationContext)
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface(Modifier.fillMaxSize()) { App() }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(vm: AppViewModel = viewModel()) {
    val ctx = LocalContext.current
    val books by vm.books.collectAsState()
    val importing by vm.importing.collectAsState()
    val reader by ReadAloudService.state.collectAsState()
    val export by ExportService.progress.collectAsState()
    val player by vm.player.collectAsState()
    val msg by vm.message.collectAsState()
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val snack = remember { SnackbarHostState() }
    val book = books.firstOrNull { it.id == openId }

    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    LaunchedEffect(msg) { msg?.let { snack.showSnackbar(it); vm.message.value = null } }
    LaunchedEffect(export.error) { export.error?.let { snack.showSnackbar("Gravação: $it") } }
    BackHandler(openId != null) { openId = null }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.import(uri)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snack) },
        topBar = {
            TopAppBar(
                title = { Text(book?.title ?: "Leitor de Voz", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { if (book != null) TextButton({ openId = null }) { Text("←") } },
            )
        },
        bottomBar = {
            Column {
                if (reader.bookId != null) ReaderBar(reader)
                if (player.has) PlayerBar(vm, player)
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad)) {
            if (book == null) {
                LibraryScreen(
                    books, importing,
                    onOpen = { openId = it.id },
                    onAdd = { picker.launch(arrayOf("application/pdf", "application/epub+zip", "application/octet-stream")) },
                    onDelete = { vm.deleteBook(it) },
                )
            } else {
                BookScreen(book, vm, export)
            }
        }
    }
}

@Composable
private fun LibraryScreen(
    books: List<BookMeta>,
    importing: Boolean,
    onOpen: (BookMeta) -> Unit,
    onAdd: () -> Unit,
    onDelete: (BookMeta) -> Unit,
) {
    var toDelete by remember { mutableStateOf<BookMeta?>(null) }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Button(onClick = onAdd, enabled = !importing, modifier = Modifier.fillMaxWidth()) {
                Text(if (importing) "Importando…" else "+ Adicionar livro (PDF ou EPUB sem DRM)")
            }
            if (importing) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
        }
        if (books.isEmpty()) {
            item {
                Text(
                    "Nenhum livro ainda. Livros do Kindle e do Adobe têm DRM e não podem ser abertos aqui.",
                    modifier = Modifier.padding(top = 16.dp)
                )
            }
        }
        items(books, key = { it.id }) { b ->
            Card(Modifier.fillMaxWidth().clickable { onOpen(b) }) {
                Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(b.title, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                        Text("${b.chapters.size} capítulos", style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton({ toDelete = b }) { Text("Excluir") }
                }
            }
        }
    }
    toDelete?.let { b ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Excluir livro?") },
            text = { Text("${b.title} e os áudios gravados serão apagados do celular.") },
            confirmButton = { TextButton({ onDelete(b); toDelete = null }) { Text("Excluir") } },
            dismissButton = { TextButton({ toDelete = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun BookScreen(book: BookMeta, vm: AppViewModel, export: ExportService.Progress) {
    val ctx = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    val audio = remember(book.id, export.tick, refresh) {
        book.chapters.filter { vm.library.audioFile(book.id, it).exists() }.map { it.index }.toSet()
    }
    val exporting = export.running && export.bookId == book.id

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val (c, k) = Prefs.readPos(ctx, book.id)
                            ReadAloudService.play(ctx, book.id, c, k)
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("▶ Ler em voz alta") }
                    if (exporting) {
                        OutlinedButton({ ExportService.cancel(ctx) }, Modifier.weight(1f)) { Text("Parar gravação") }
                    } else {
                        Button(
                            onClick = { ExportService.start(ctx, book.id, book.chapters.map { it.index }) },
                            modifier = Modifier.weight(1f),
                        ) { Text("⏺ Gravar tudo") }
                    }
                }
                if (audio.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton({ vm.playBook(book, audio.min()) }, Modifier.weight(1f)) { Text("▶ Ouvir áudios") }
                        OutlinedButton({ vm.saveAllToMusic(book) }, Modifier.weight(1f)) { Text("Salvar em Música") }
                    }
                }
                Text(
                    "${audio.size} de ${book.chapters.size} capítulos gravados",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        items(book.chapters, key = { it.index }) { ch ->
            val has = ch.index in audio
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("${ch.index + 1}. ${ch.title}", style = MaterialTheme.typography.titleSmall, maxLines = 2)
                    Text(
                        "~${maxOf(1, ch.chars / 1000)} min de leitura",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (exporting && export.chapter == ch.index) {
                        LinearProgressIndicator(
                            progress = { export.fraction },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        )
                    }
                    Row {
                        TextButton({ ReadAloudService.play(ctx, book.id, ch.index, 0) }) { Text("Ler") }
                        if (has) {
                            TextButton({ vm.playBook(book, ch.index) }) { Text("▶ Áudio") }
                            TextButton({ vm.deleteAudio(book, ch); refresh++ }) { Text("Apagar áudio") }
                        } else if (!exporting) {
                            TextButton({ ExportService.start(ctx, book.id, listOf(ch.index)) }) { Text("Gravar") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeedChips(current: Float, onPick: (Float) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SPEEDS.forEach { s ->
            FilterChip(selected = current == s, onClick = { onPick(s) }, label = { Text(speedLabel(s)) })
        }
    }
}

@Composable
private fun ReaderBar(s: ReadAloudService.State) {
    val ctx = LocalContext.current
    var rate by remember { mutableFloatStateOf(Prefs.readRate(ctx)) }
    Surface(tonalElevation = 3.dp) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Text("Lendo em voz alta", style = MaterialTheme.typography.labelSmall)
            Text(s.chapterTitle, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(s.bookTitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton({ ReadAloudService.command(ctx, ReadAloudService.A_PREV) }) { Text("⏮") }
                TextButton({ ReadAloudService.command(ctx, ReadAloudService.A_TOGGLE) }) { Text(if (s.playing) "⏸ Pausar" else "▶ Continuar") }
                TextButton({ ReadAloudService.command(ctx, ReadAloudService.A_NEXT) }) { Text("⏭") }
                TextButton({ ReadAloudService.command(ctx, ReadAloudService.A_STOP) }) { Text("■ Parar") }
            }
            SpeedChips(rate) { rate = it; Prefs.setReadRate(ctx, it) }
        }
    }
}

@Composable
private fun PlayerBar(vm: AppViewModel, p: PlayerUi) {
    val max = maxOf(p.dur, 1L).toFloat()
    Surface(tonalElevation = 6.dp) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Text(p.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(p.artist, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Slider(
                value = p.pos.toFloat().coerceIn(0f, max),
                onValueChange = { vm.seekTo(it.toLong()) },
                valueRange = 0f..max,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(fmt(p.pos), style = MaterialTheme.typography.labelSmall)
                Text(fmt(p.dur), style = MaterialTheme.typography.labelSmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton({ vm.prev() }) { Text("⏮") }
                TextButton({ vm.togglePlay() }) { Text(if (p.playing) "⏸ Pausar" else "▶ Tocar") }
                TextButton({ vm.next() }) { Text("⏭") }
                TextButton({ vm.closePlayer() }) { Text("✕ Fechar") }
            }
            SpeedChips(p.speed) { vm.setSpeed(it) }
        }
    }
}

private fun fmt(ms: Long): String {
    val s = ms / 1000
    return String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60)
}
