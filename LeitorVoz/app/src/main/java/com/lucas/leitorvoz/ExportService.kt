package com.lucas.leitorvoz

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Bundle
import android.os.IBinder
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Grava os capítulos em arquivos de áudio (voz do celular -> WAV -> M4A), em segundo plano. */
class ExportService : Service() {

    data class Progress(
        val running: Boolean = false,
        val bookId: String? = null,
        val chapter: Int = -1,
        val fraction: Float = 0f,
        val tick: Int = 0,
        val error: String? = null,
    )

    companion object {
        val progress = MutableStateFlow(Progress())
        private const val CH = "gravacao"
        private const val NID = 2
        private const val A_CANCEL = "com.lucas.leitorvoz.CANCEL_EXPORT"

        fun start(ctx: Context, bookId: String, chapters: List<Int>) {
            progress.update { it.copy(error = null) }
            val i = Intent(ctx, ExportService::class.java)
                .putExtra("book", bookId)
                .putExtra("chapters", chapters.toIntArray())
            ContextCompat.startForegroundService(ctx, i)
        }

        fun cancel(ctx: Context) {
            ctx.startService(Intent(ctx, ExportService::class.java).setAction(A_CANCEL))
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    private lateinit var nm: NotificationManager

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, "Gravação de áudio", NotificationManager.IMPORTANCE_LOW))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ServiceCompat.startForeground(
            this, NID, notification("Preparando…", 0), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        )
        if (intent?.action == A_CANCEL) {
            job?.cancel()
            if (job == null) stopSelf()
            return START_NOT_STICKY
        }
        if (job?.isActive == true) return START_NOT_STICKY
        val id = intent?.getStringExtra("book")
        val chapters = intent?.getIntArrayExtra("chapters")
        if (id == null || chapters == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        job = scope.launch {
            try {
                runExport(id, chapters)
            } catch (e: CancellationException) {
                progress.update { it.copy(error = "Gravação cancelada") }
            } catch (e: Throwable) {
                progress.update { it.copy(error = e.message ?: "Erro ao gravar") }
            } finally {
                progress.update { it.copy(running = false, chapter = -1, fraction = 0f) }
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun runExport(bookId: String, chapters: IntArray) {
        val lib = Library(this)
        val book = lib.load(bookId) ?: throw IllegalStateException("Livro não encontrado")
        progress.update { it.copy(running = true, bookId = bookId, error = null) }
        val tts = createTts(this)
        try {
            val max = minOf(3500, TextToSpeech.getMaxSpeechInputLength() - 200)
            for (ci in chapters) {
                val ch = book.chapters.getOrNull(ci) ?: continue
                val out = lib.audioFile(book.id, ch)
                if (out.exists() && out.length() > 0) continue
                val parts = TextChunker.chunk(lib.chapterText(book.id, ci), max)
                if (parts.isEmpty()) continue
                synthChapter(tts, parts, out, ci, ch.title)
                progress.update { it.copy(tick = it.tick + 1) }
            }
        } finally {
            tts.shutdown()
        }
    }

    private suspend fun synthChapter(tts: TextToSpeech, parts: List<String>, out: File, ci: Int, title: String) {
        val tmpDir = File(cacheDir, "tts").apply { deleteRecursively(); mkdirs() }
        val wavs = mutableListOf<File>()
        val merged = File(tmpDir, "merged.wav")
        val partial = File(out.parentFile, out.name + ".part")
        try {
            report(ci, title, 0f)
            for ((i, p) in parts.withIndex()) {
                val f = File(tmpDir, "p$i.wav")
                synthToFile(tts, p, f)
                wavs += f
                report(ci, title, 0.85f * (i + 1) / parts.size)
            }
            WavUtil.concat(wavs, merged)
            wavs.forEach { it.delete() }
            AudioEncoder.wavToM4a(merged, partial) { report(ci, title, 0.85f + 0.15f * it) }
            if (!partial.renameTo(out)) throw IOException("Não consegui salvar o áudio")
        } finally {
            wavs.forEach { it.delete() }
            merged.delete()
            partial.delete()
        }
    }

    private fun report(ci: Int, title: String, fraction: Float) {
        progress.update { it.copy(chapter = ci, fraction = fraction) }
        nm.notify(NID, notification("Capítulo ${ci + 1}: $title", (fraction * 100).toInt()))
    }

    private suspend fun synthToFile(tts: TextToSpeech, text: String, file: File) =
        suspendCancellableCoroutine<Unit> { cont ->
            val id = UUID.randomUUID().toString()
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    if (utteranceId == id && cont.isActive) cont.resume(Unit)
                }

                override fun onError(utteranceId: String?) {
                    if (utteranceId == id && cont.isActive) {
                        cont.resumeWithException(IOException("A voz do celular falhou ao gerar o áudio"))
                    }
                }
            })
            cont.invokeOnCancellation { tts.stop() }
            val r = tts.synthesizeToFile(text, Bundle(), file, id)
            if (r != TextToSpeech.SUCCESS && cont.isActive) {
                cont.resumeWithException(IOException("A voz do celular recusou o texto"))
            }
        }

    private fun notification(text: String, pct: Int): Notification {
        val cancel = PendingIntent.getService(
            this, 0, Intent(this, ExportService::class.java).setAction(A_CANCEL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CH)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Gravando áudio")
            .setContentText(text)
            .setProgress(100, pct, pct == 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancelar", cancel)
            .build()
    }
}
