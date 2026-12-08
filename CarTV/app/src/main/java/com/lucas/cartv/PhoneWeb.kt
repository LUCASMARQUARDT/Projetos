package com.lucas.cartv

import android.content.Context
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebView

/** WebView que não avisa a página de que a janela ficou invisível: o Chromium pausaria o vídeo em segundo plano. */
class KeepAliveWebView(context: Context) : WebView(context) {
    override fun onWindowVisibilityChanged(visibility: Int) = super.onWindowVisibilityChanged(View.VISIBLE)
}

/** WebView do celular. Vive no processo (não na Activity) para o vídeo continuar tocando em segundo plano. */
object PhoneWeb {
    private var web: WebView? = null
    val current: WebView? get() = web

    /** Hora em que o app foi para segundo plano (para religar o vídeo se o site pausar sozinho). */
    @Volatile var backgroundedAt = 0L

    /** A Activity registra aqui como mostrar/ocultar o vídeo em tela cheia. */
    var onShowFullscreen: ((View, WebChromeClient.CustomViewCallback) -> Unit)? = null
    var onHideFullscreen: (() -> Unit)? = null

    fun get(context: Context): WebView = web ?: KeepAliveWebView(context.applicationContext).also {
        PlayerHost.configure(it)
        it.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(view: View, cb: CustomViewCallback) { onShowFullscreen?.invoke(view, cb) ?: cb.onCustomViewHidden() }
            override fun onHideCustomView() { onHideFullscreen?.invoke() }
        }
        it.loadUrl("https://accounts.google.com/ServiceLogin?service=youtube&continue=${PlayerHost.HOME}")
        web = it
    }
}
