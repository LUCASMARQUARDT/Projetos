package com.lucas.cartv

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import android.webkit.WebView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media.MediaBrowserServiceCompat
import androidx.media.app.NotificationCompat.MediaStyle
import android.support.v4.media.MediaBrowserCompat
import android.support.v4.media.MediaDescriptionCompat
import android.os.Bundle
import androidx.media.session.MediaButtonReceiver
import org.json.JSONObject
import org.json.JSONTokener

/** Mantém o vídeo tocando com a tela bloqueada e mostra os controles na notificação e na tela de bloqueio. */
class PlaybackService : MediaBrowserServiceCompat() {
    private lateinit var session: MediaSessionCompat
    private val main = Handler(Looper.getMainLooper())
    private var wake: PowerManager.WakeLock? = null
    private var title = "CarTV"
    private var playing = false
    private var userPaused = false
    private var posMs = 0L
    private var durMs = 0L

    private val poll = object : Runnable {
        override fun run() {
            target()?.evaluateJavascript(STATE_JS) { raw ->
                try {
                    val o = JSONObject(JSONTokener(raw).nextValue() as String)
                    title = o.getString("t").removeSuffix(" - YouTube").ifBlank { "CarTV" }
                    val was = playing
                    playing = o.getBoolean("p")
                    if (playing) userPaused = false
                    if (was && !playing && !userPaused && android.os.SystemClock.elapsedRealtime() - PhoneWeb.backgroundedAt < 4000)
                        js("var v=document.querySelector('video');v&&v.play()")
                    posMs = (o.getDouble("c") * 1000).toLong()
                    durMs = (o.getDouble("d") * 1000).toLong()
                    refresh()
                } catch (_: Exception) { }
            }
            main.postDelayed(this, 1500)
        }
    }

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Reprodução", NotificationManager.IMPORTANCE_LOW))
        session = MediaSessionCompat(this, "CarTV").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) { if (mediaId != null) playVideo(mediaId) }
                override fun onPlayFromSearch(query: String?, extras: Bundle?) {
                    if (query.isNullOrBlank()) return
                    YtScraper.fetch(this@PlaybackService, searchUrl(query)) { items -> items.firstOrNull()?.let { playVideo(it.id) } }
                }
                override fun onPlay() { userPaused = false; js("var v=document.querySelector('video');v&&v.play()") }
                override fun onPause() { userPaused = true; js("var v=document.querySelector('video');v&&v.pause()") }
                override fun onSkipToNext() = js(NEXT_JS)
                override fun onSkipToPrevious() = js(PREV_JS)
                override fun onSeekTo(pos: Long) = js("var v=document.querySelector('video');v&&(v.currentTime=${pos / 1000.0})")
                override fun onFastForward() = js("var v=document.querySelector('video');v&&(v.currentTime+=10)")
                override fun onRewind() = js("var v=document.querySelector('video');v&&(v.currentTime-=10)")
            })
            isActive = true
        }
        sessionToken = session.sessionToken
        wake = (getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "CarTV:playback").apply { setReferenceCounted(false) }
        goForeground()
        main.post(poll)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { stopSelf(); return START_NOT_STICKY }
        MediaButtonReceiver.handleIntent(session, intent)
        return START_STICKY
    }

    // Faz o CarTV aparecer como app de mídia no Android Auto (tocar no player abre no carro, não no celular).
    // ---- Navegação e busca no carro (estrutura de app de mídia, como o YouTube Music) ----
    override fun onGetRoot(clientPackageName: String, clientUid: Int, rootHints: Bundle?) =
        BrowserRoot("root", Bundle().apply { putBoolean("android.media.browse.SEARCH_SUPPORTED", true) })

    private fun folder(id: String, title: String) = MediaBrowserCompat.MediaItem(
        MediaDescriptionCompat.Builder().setMediaId(id).setTitle(title).build(), MediaBrowserCompat.MediaItem.FLAG_BROWSABLE)

    private fun video(i: YtScraper.Item) = MediaBrowserCompat.MediaItem(
        MediaDescriptionCompat.Builder().setMediaId(i.id).setTitle(i.title)
            .setIconUri(android.net.Uri.parse("https://i.ytimg.com/vi/${i.id}/hqdefault.jpg")).build(),
        MediaBrowserCompat.MediaItem.FLAG_PLAYABLE)

    override fun onLoadChildren(parentId: String, result: Result<MutableList<MediaBrowserCompat.MediaItem>>) {
        val url = when (parentId) {
            "root" -> {
                result.sendResult(mutableListOf(folder("home", "Início"), folder("subs", "Inscrições"), folder("history", "Histórico")))
                return
            }
            "home" -> "https://m.youtube.com/"
            "subs" -> "https://m.youtube.com/feed/subscriptions"
            "history" -> "https://m.youtube.com/feed/history"
            else -> { result.sendResult(mutableListOf()); return }
        }
        result.detach()
        YtScraper.fetch(this, url) { items -> result.sendResult(items.map { video(it) }.toMutableList()) }
    }

    override fun onSearch(query: String, extras: Bundle?, result: Result<MutableList<MediaBrowserCompat.MediaItem>>) {
        result.detach()
        YtScraper.fetch(this, searchUrl(query)) { items -> result.sendResult(items.map { video(it) }.toMutableList()) }
    }

    private fun searchUrl(q: String) = "https://m.youtube.com/results?search_query=" + android.net.Uri.encode(q)

    /** Toca o vídeo: no player do carro se ele está aberto, senão no do celular (o CarTV Vídeo continua dali). */
    private fun playVideo(id: String) {
        val url = "https://m.youtube.com/watch?v=$id"
        if (PlayerHost.carWeb != null) PlayerHost.load(url) else PhoneWeb.get(this).loadUrl(url)
        userPaused = false
    }

    override fun onDestroy() {
        main.removeCallbacks(poll)
        js("var v=document.querySelector('video');v&&v.pause()")
        wake?.takeIf { it.isHeld }?.release()
        session.release()
        super.onDestroy()
    }

    private fun target(): WebView? = PlayerHost.carWeb ?: PhoneWeb.current
    private fun js(code: String) { target()?.evaluateJavascript(code, null) }

    private fun refresh() {
        if (playing) { if (wake?.isHeld == false) wake?.acquire(6 * 60 * 60 * 1000L) } else wake?.takeIf { it.isHeld }?.release()
        session.setMetadata(MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, title)
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, durMs).build())
        session.setPlaybackState(PlaybackStateCompat.Builder()
            .setActions(PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or PlaybackStateCompat.ACTION_PLAY_PAUSE or
                PlaybackStateCompat.ACTION_SKIP_TO_NEXT or PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                PlaybackStateCompat.ACTION_SEEK_TO or PlaybackStateCompat.ACTION_FAST_FORWARD or PlaybackStateCompat.ACTION_REWIND)
            .setState(if (playing) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED, posMs, if (playing) 1f else 0f)
            .build())
        getSystemService(NotificationManager::class.java).notify(ID, notification())
    }

    private fun goForeground() {
        // Se o Android Auto iniciar o serviço por bind em segundo plano, o Android 12+ pode recusar o primeiro plano.
        try {
            ServiceCompat.startForeground(this, ID, notification(),
                if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0)
        } catch (_: Exception) { }
    }

    private fun notification(): Notification {
        fun act(icon: Int, label: String, key: Int) = NotificationCompat.Action(icon, label, keyPending(this, key))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, Intent(this, PlaybackService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title).setContentText("CarTV")
            .setContentIntent(open).setOngoing(playing).setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(act(android.R.drawable.ic_media_previous, "Anterior", android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS))
            .addAction(if (playing) act(android.R.drawable.ic_media_pause, "Pausar", android.view.KeyEvent.KEYCODE_MEDIA_PAUSE)
                       else act(android.R.drawable.ic_media_play, "Tocar", android.view.KeyEvent.KEYCODE_MEDIA_PLAY))
            .addAction(act(android.R.drawable.ic_media_next, "Próximo", android.view.KeyEvent.KEYCODE_MEDIA_NEXT))
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Fechar", stop)
            .setStyle(MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0, 1, 2))
            .build()
    }

    companion object {
        /** PendingIntent que manda uma tecla de mídia ao serviço (notificação e janela em miniatura). */
        fun keyPending(ctx: Context, key: Int): PendingIntent {
            val i = Intent(Intent.ACTION_MEDIA_BUTTON).setClass(ctx, PlaybackService::class.java)
                .putExtra(Intent.EXTRA_KEY_EVENT, android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, key))
            return PendingIntent.getForegroundService(ctx, key, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        private const val CHANNEL = "playback"
        private const val ID = 1
        private const val ACTION_STOP = "com.lucas.cartv.STOP"
        private const val STATE_JS = "(function(){var v=document.querySelector('video');return JSON.stringify({t:document.title,p:v?!v.paused:false,c:v?v.currentTime:0,d:(v&&isFinite(v.duration))?v.duration:0});})()"
        private const val NEXT_JS = "(function(){var b=document.querySelector('.ytp-next-button,.player-control-next,[aria-label=\\'Próximo\\'],[aria-label=\\'Next\\']');if(b){b.click();}else{var v=document.querySelector('video');if(v&&isFinite(v.duration))v.currentTime=v.duration;}})()"
        private const val PREV_JS = "(function(){var v=document.querySelector('video');if(v&&v.currentTime>5){v.currentTime=0;}else{history.back();}})()"
    }
}
