package com.lucas.cartv

import android.content.Context
import android.webkit.WebView

/** WebView do celular. Vive no processo (não na Activity) para o vídeo continuar tocando em segundo plano. */
object PhoneWeb {
    private var web: WebView? = null
    val current: WebView? get() = web

    fun get(context: Context): WebView = web ?: WebView(context.applicationContext).also {
        PlayerHost.configure(it)
        it.loadUrl("https://accounts.google.com/ServiceLogin?service=youtube&continue=${PlayerHost.HOME}")
        web = it
    }
}
