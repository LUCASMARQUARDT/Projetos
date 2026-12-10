package com.lucas.leitorvoz

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PlayerUi(
    val has: Boolean = false,
    val playing: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val speed: Float = 1f,
    val pos: Long = 0,
    val dur: Long = 0,
)

class AppViewModel(private val app: Application) : AndroidViewModel(app) {

    val library = Library(app)
    val books = MutableStateFlow<List<BookMeta>>(emptyList())
    val importing = MutableStateFlow(false)
    val message = MutableStateFlow<String?>(null)
    val player = MutableStateFlow(PlayerUi())

    private var controller: MediaController? = null
    private var future: ListenableFuture<MediaController>? = null

    init {
        refresh()
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val f = MediaController.Builder(app, token).buildAsync()
        future = f
        f.addListener({
            try {
                val c = f.get()
                controller = c
                c.addListener(object : Player.Listener {
                    override fun onEvents(player: Player, events: Player.Events) = sync()
                })
                sync()
            } catch (e: Exception) {
                message.value = "Player indisponível: ${e.message}"
            }
        }, ContextCompat.getMainExecutor(app))

        viewModelScope.launch {
            while (true) {
                delay(500)
                if (controller?.isPlaying == true) sync()
            }
        }
    }

    fun refresh() {
        viewModelScope.launch { books.value = withContext(Dispatchers.IO) { library.list() } }
    }

    fun import(uri: Uri) {
        viewModelScope.launch {
            importing.value = true
            try {
                val b = withContext(Dispatchers.IO) { library.import(uri) }
                refresh()
                message.value = "Livro adicionado: ${b.title} (${b.chapters.size} capítulos)"
            } catch (e: Throwable) {
                message.value = e.message ?: "Não consegui importar o arquivo."
            } finally {
                importing.value = false
            }
        }
    }

    fun deleteBook(b: BookMeta) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { library.delete(b.id) }
            refresh()
        }
    }

    fun deleteAudio(b: BookMeta, ch: ChapterMeta) {
        library.audioFile(b.id, ch).delete()
    }

    fun saveAllToMusic(b: BookMeta) {
        viewModelScope.launch {
            try {
                val n = withContext(Dispatchers.IO) {
                    var count = 0
                    for (ch in b.chapters) {
                        val f = library.audioFile(b.id, ch)
                        if (f.exists()) {
                            library.saveToMusic(b.title, f)
                            count++
                        }
                    }
                    count
                }
                message.value = "$n áudios salvos em Música/LeitorVoz"
            } catch (e: Throwable) {
                message.value = "Erro ao salvar: ${e.message}"
            }
        }
    }

    // ------------------------------------------------------------- Player

    fun playBook(b: BookMeta, startChapter: Int) {
        val c = controller ?: run { message.value = "Player ainda iniciando, tente de novo."; return }
        val chapters = b.chapters.filter { library.audioFile(b.id, it).exists() }
        if (chapters.isEmpty()) return
        val items = chapters.map {
            MediaItem.Builder()
                .setUri(Uri.fromFile(library.audioFile(b.id, it)))
                .setMediaId("${b.id}:${it.index}")
                .setMediaMetadata(MediaMetadata.Builder().setTitle(it.title).setArtist(b.title).build())
                .build()
        }
        val start = chapters.indexOfFirst { it.index >= startChapter }.coerceAtLeast(0)
        c.setMediaItems(items, start, 0L)
        c.setPlaybackSpeed(Prefs.audioSpeed(app))
        c.prepare()
        c.play()
    }

    fun togglePlay() {
        controller?.let { if (it.isPlaying) it.pause() else it.play() }
    }

    fun next() { controller?.seekToNextMediaItem() }
    fun prev() { controller?.seekToPreviousMediaItem() }
    fun seekTo(ms: Long) { controller?.seekTo(ms) }

    fun setSpeed(s: Float) {
        Prefs.setAudioSpeed(app, s)
        controller?.setPlaybackSpeed(s)
        sync()
    }

    fun closePlayer() {
        controller?.run {
            stop()
            clearMediaItems()
        }
        sync()
    }

    private fun sync() {
        val c = controller ?: return
        player.value = PlayerUi(
            has = c.mediaItemCount > 0,
            playing = c.isPlaying,
            title = c.mediaMetadata.title?.toString().orEmpty(),
            artist = c.mediaMetadata.artist?.toString().orEmpty(),
            speed = c.playbackParameters.speed,
            pos = c.currentPosition.coerceAtLeast(0),
            dur = c.duration.coerceAtLeast(0),
        )
    }

    override fun onCleared() {
        future?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}
