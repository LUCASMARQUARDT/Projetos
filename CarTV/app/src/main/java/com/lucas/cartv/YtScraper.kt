package com.lucas.cartv

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import org.json.JSONTokener

/** Lê listas de vídeos das páginas do YouTube (com o login do usuário) para o navegador/busca do carro. */
object YtScraper {
    data class Item(val id: String, val title: String)

    private val JS = """
        (function(){
          var seen={}, out=[];
          function isTime(t){ return /^\d+(:\d{2})+$/.test(t); }
          function titleOf(a){
            var n=a;
            for (var i=0; i<7 && n; i++){
              n=n.parentElement; if(!n) break;
              var h=n.querySelector('h3,[class*="headline"],[class*="title"]');
              if (h){ var t=(h.innerText||'').trim().split('\n')[0]; if(t && !isTime(t)) return t; }
            }
            return '';
          }
          document.querySelectorAll('a[href*="/watch?v="]').forEach(function(a){
            var m=(a.getAttribute('href')||'').match(/[?&]v=([\w-]{11})/);
            if(!m||seen[m[1]])return;
            var t=titleOf(a);
            if(!t){ t=(a.getAttribute('aria-label')||a.innerText||'').trim().split('\n')[0]; }
            if(!t||isTime(t))return;
            seen[m[1]]=1; out.push({id:m[1],title:t});
          });
          return JSON.stringify(out.slice(0,30));
        })()
    """.trimIndent()

    fun fetch(context: Context, url: String, callback: (List<Item>) -> Unit) {
        val main = Handler(Looper.getMainLooper())
        main.post {
            val w = KeepAliveWebView(context.applicationContext).also { PlayerHost.configure(it) }
            var done = false
            fun finish(list: List<Item>) {
                if (done) return
                done = true
                w.stopLoading(); w.destroy(); callback(list)
            }
            w.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, u: String) {
                    main.postDelayed({
                        if (done) return@postDelayed
                        view.evaluateJavascript(JS) { raw ->
                            try {
                                val arr = JSONArray(JSONTokener(raw).nextValue() as String)
                                finish((0 until arr.length()).map { arr.getJSONObject(it).let { o -> Item(o.getString("id"), o.getString("title")) } })
                            } catch (_: Exception) { finish(emptyList()) }
                        }
                    }, 2500)
                }
            }
            w.loadUrl(url)
            main.postDelayed({ finish(emptyList()) }, 15000)
        }
    }
}
