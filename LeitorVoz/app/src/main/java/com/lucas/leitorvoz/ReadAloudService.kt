package com.lucas.leitorvoz

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow

/** Lê o livro em voz alta (voz do celular) em segundo plano, inclusive com a tela bloqueada. */
class ReadAloudService : Service() {

    data class State(
        val bookId: String? = null,
        val bookTitle: String = "",
        val chapter: Int = 0,
        val chapterTitle: String = "",
        val playing: Boolean = false,
    )

    companion object {
        val state = MutableStateFlow(State())
        private const val CH = "leitura"
        private const val NID = 1
        const val A_PLAY = "com.lucas.leitorvoz.PLAY"
        const val A_TOGGLE = "com.lucas.leitorvoz.TOGGLE"
        const val A_NEXT = "com.lucas.leitorvoz.NEXT"
        const val A_PREV = "com.lucas.leitorvoz.PREV"
        const val A_STOP = "com.lucas.leitorvoz.STOP"

        fun play(ctx: Context, bookId: String, chapter: Int, chunk: Int = 0) {
            val i = Intent(ctx, ReadAloudService::class.java).setAction(A_PLAY)
                .putExtra("book", bookId).putExtra("chapter", chapter).putExtra("chunk", chunk)
            ContextCompat.startForegroundService(ctx, i)
        }

        fun command(ctx: Context, action: String) {
            ContextCompat.startForegroundService(ctx, Intent(ctx, ReadAloudService::class.java).setAction(action))
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var library: Library
    private lateinit var session: MediaSessionCompat
    private lateinit var nm: NotificationManager
    private lateinit var audioManager: AudioManager
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var book: BookMeta? = null
    private var chapter = 0
    private var chunks: List<String> = emptyList()
    private var chunkIdx = 0
    private var playing = false
    private var fg = false
    private var counter = 0
    private var currentUtt = ""
    private var focus: AudioFocusRequest? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private val noisy = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            if (playing) pause()
        }
    }

    private val listener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {}
        override fun onDone(utteranceId: String?) {
            handler.post { if (utteranceId == currentUtt) advance() }
        }

        override fun onError(utteranceId: String?) {
            handler.post { if (utteranceId == currentUtt) advance() }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        library = Library(this)
        nm = getSystemService(NotificationManager::class.java)
        audioManager = getSystemService(AudioManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, "Leitura em voz alta", NotificationManager.IMPORTANCE_LOW))

        session = MediaSessionCompat(this, "LeitorVoz").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() { resume() }
                override fun onPause() { pause() }
                override fun onSkipToNext() { goChapter(chapter + 1) }
                override fun onSkipToPrevious() { goChapter(chapter - 1) }
                override fun onStop() { stopAll() }
            })
            isActive = true
        }
        ContextCompat.registerReceiver(
            this, noisy, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED
        )

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.let { t ->
                    configureTts(t)
                    t.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    t.setOnUtteranceProgressListener(listener)
                }
                ttsReady = true
                if (playing) speakCurrent()
            } else {
                stopAll()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureForeground()
        when (intent?.action) {
            A_PLAY -> startBook(
                intent.getStringExtra("book"),
                intent.getIntExtra("chapter", 0),
                intent.getIntExtra("chunk", 0)
            )
            A_TOGGLE -> if (book == null) stopAll() else if (playing) pause() else resume()
            A_NEXT -> goChapter(chapter + 1)
            A_PREV -> goChapter(chapter - 1)
            A_STOP -> stopAll()
            else -> if (book == null) stopAll()
        }
        return START_NOT_STICKY
    }

    private fun startBook(id: String?, ch: Int, chunk: Int) {
        val b = id?.let { library.load(it) }
        if (b == null || b.chapters.isEmpty()) {
            stopAll()
            return
        }
        book = b
        loadChapter(ch.coerceIn(0, b.chapters.lastIndex), chunk)
        resume()
    }

    private fun loadChapter(ci: Int, startChunk: Int) {
        val b = book ?: return
        chapter = ci
        chunks = TextChunker.chunk(library.chapterText(b.id, ci), 500)
        chunkIdx = startChunk.coerceIn(0, chunks.size)
        Prefs.setReadPos(this, b.id, ci, chunkIdx)
    }

    private fun goChapter(target: Int) {
        val b = book ?: return
        if (target !in 0..b.chapters.lastIndex) return
        loadChapter(target, 0)
        if (playing) speakCurrent() else updateUi()
    }

    private fun resume() {
        if (book == null) return
        playing = true
        requestFocus()
        if (wakeLock == null) {
            wakeLock = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "LeitorVoz:leitura")
        }
        wakeLock?.let { if (!it.isHeld) it.acquire(6 * 60 * 60 * 1000L) }
        if (ttsReady) speakCurrent() else updateUi()
    }

    private fun pause() {
        playing = false
        tts?.stop()
        book?.let { Prefs.setReadPos(this, it.id, chapter, chunkIdx) }
        releaseWake()
        updateUi()
    }

    private fun advance() {
        val b = book ?: return
        chunkIdx++
        Prefs.setReadPos(this, b.id, chapter, chunkIdx)
        speakCurrent()
    }

    private fun speakCurrent() {
        val b = book ?: return
        val t = tts ?: return
        if (!playing) return
        if (chunkIdx >= chunks.size) {
            if (chapter + 1 < b.chapters.size) {
                loadChapter(chapter + 1, 0)
                speakCurrent()
            } else {
                Prefs.setReadPos(this, b.id, 0, 0)
                stopAll()
            }
            return
        }
        currentUtt = "u${++counter}"
        t.setSpeechRate(Prefs.readRate(this))
        t.speak(chunks[chunkIdx], TextToSpeech.QUEUE_FLUSH, null, currentUtt)
        updateUi()
    }

    private fun stopAll() {
        playing = false
        tts?.stop()
        releaseWake()
        state.value = State()
        if (fg) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            fg = false
        }
        stopSelf()
    }

    private fun releaseWake() {
        wakeLock?.let { if (it.isHeld) it.release() }
    }

    private fun requestFocus() {
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setOnAudioFocusChangeListener { c ->
                if (c == AudioManager.AUDIOFOCUS_LOSS || c == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                    handler.post { if (playing) pause() }
                }
            }
            .build()
        focus = req
        audioManager.requestAudioFocus(req)
    }

    // ------------------------------------------------------- UI e notificação

    private fun updateUi() {
        val b = book
        state.value = State(
            bookId = b?.id,
            bookTitle = b?.title.orEmpty(),
            chapter = chapter,
            chapterTitle = b?.chapters?.getOrNull(chapter)?.title.orEmpty(),
            playing = playing,
        )
        session.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, state.value.chapterTitle)
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, state.value.bookTitle)
                .build()
        )
        session.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or
                        PlaybackStateCompat.ACTION_PLAY_PAUSE or PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                        PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or PlaybackStateCompat.ACTION_STOP
                )
                .setState(
                    if (playing) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED,
                    PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN, 1f
                )
                .build()
        )
        nm.notify(NID, buildNotification())
    }

    private fun ensureForeground() {
        val n = buildNotification()
        if (!fg) {
            ServiceCompat.startForeground(this, NID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            fg = true
        } else {
            nm.notify(NID, n)
        }
    }

    private fun pi(action: String): PendingIntent = PendingIntent.getService(
        this, action.hashCode(), Intent(this, ReadAloudService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun buildNotification(): Notification {
        val s = state.value
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CH)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(s.chapterTitle.ifEmpty { "Leitor de Voz" })
            .setContentText(s.bookTitle)
            .setContentIntent(open)
            .addAction(android.R.drawable.ic_media_previous, "Anterior", pi(A_PREV))
            .addAction(
                if (s.playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (s.playing) "Pausar" else "Ler", pi(A_TOGGLE)
            )
            .addAction(android.R.drawable.ic_media_next, "Próximo", pi(A_NEXT))
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Parar", pi(A_STOP))
            .setStyle(
                androidx.media.app.NotificationCompat.MediaStyle()
                    .setMediaSession(session.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .setOngoing(s.playing)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(noisy) }
        focus?.let { audioManager.abandonAudioFocusRequest(it) }
        releaseWake()
        tts?.shutdown()
        session.release()
        state.value = State()
        super.onDestroy()
    }
}
