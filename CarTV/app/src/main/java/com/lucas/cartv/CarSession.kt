package com.lucas.cartv

import android.content.Context
import android.os.Bundle
import android.support.v4.media.session.MediaSessionCompat
import android.webkit.WebView

/** Sessão de mídia única do app: usada pela notificação (PlaybackService) e pelo navegador do carro (CarBrowserService). */
object CarSession {
    @Volatile var userPaused = false
    private var session: MediaSessionCompat? = null
    private var appContext: Context? = null

    fun get(context: Context): MediaSessionCompat {
        appContext = context.applicationContext
        return session ?: MediaSessionCompat(context.applicationContext, "CarTV").apply {
            setCallback(callback); isActive = true
        }.also { session = it }
    }

    fun target(): WebView? = PlayerHost.carWeb ?: PhoneWeb.current
    fun js(code: String) { target()?.evaluateJavascript(code, null) }

    fun searchUrl(q: String) = "https://m.youtube.com/results?search_query=" + android.net.Uri.encode(q)

    /** Toca o vídeo: no player do carro se ele está aberto, senão no do celular (o CarTV Vídeo continua dali). */
    fun playVideo(id: String) {
        val ctx = appContext ?: return
        val url = "https://m.youtube.com/watch?v=$id"
        if (PlayerHost.carWeb != null) PlayerHost.load(url) else PhoneWeb.get(ctx).loadUrl(url)
        userPaused = false
        // O YouTube começa vídeos abertos sem toque no mudo; tira o mudo e toca assim que o player existir.
        val h = android.os.Handler(android.os.Looper.getMainLooper())
        listOf(1500L, 3000L, 5000L, 8000L, 12000L).forEach { d -> h.postDelayed({ unmute() }, d) }
    }

    private fun unmute() = js("(function(){var v=document.querySelector('video');if(v){v.muted=false;v.volume=1;if(v.paused)v.play();}})()")

    private val callback = object : MediaSessionCompat.Callback() {
        override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) { if (mediaId != null) playVideo(mediaId) }
        override fun onPlayFromSearch(query: String?, extras: Bundle?) {
            val ctx = appContext ?: return
            if (query.isNullOrBlank()) return
            YtScraper.fetch(ctx, searchUrl(query)) { items -> items.firstOrNull()?.let { playVideo(it.id) } }
        }
        override fun onPlay() { userPaused = false; js("var v=document.querySelector('video');v&&v.play()") }
        override fun onPause() { userPaused = true; js("var v=document.querySelector('video');v&&v.pause()") }
        override fun onSkipToNext() = js(PlaybackService.NEXT_JS)
        override fun onSkipToPrevious() = js(PlaybackService.PREV_JS)
        override fun onSeekTo(pos: Long) = js("var v=document.querySelector('video');v&&(v.currentTime=${pos / 1000.0})")
        override fun onFastForward() = js("var v=document.querySelector('video');v&&(v.currentTime+=10)")
        override fun onRewind() = js("var v=document.querySelector('video');v&&(v.currentTime-=10)")
    }
}
