package com.lucas.cartv

import android.app.Presentation
import android.content.Context
import android.graphics.Color
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.Surface
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.TextView

/** Leva um WebView (YouTube) para a Surface da tela do carro. Cookies/login são compartilhados com o celular. */
object PlayerHost {
    const val HOME = "https://m.youtube.com"
    var currentUrl = HOME; private set
    val carWeb: WebView? get() = presentation?.web

    /** Impede o site de pausar o vídeo quando a página fica oculta (tela bloqueada / app em segundo plano). */
    private const val KEEP_ALIVE_JS = "(function(){try{Object.defineProperty(document,'hidden',{get:function(){return false}});Object.defineProperty(document,'visibilityState',{get:function(){return 'visible'}});document.addEventListener('visibilitychange',function(e){e.stopImmediatePropagation()},true);}catch(e){}})()"

    private var display: VirtualDisplay? = null
    private var presentation: CarPresentation? = null
    private var appContext: Context? = null
    private val listener: () -> Unit = { applyGate() }

    /** User-Agent sem o marcador "; wv", senão o Google bloqueia o login. */
    fun browserUserAgent(default: String) =
        default.replace("; wv", "").replace(Regex("Version/\\d+\\.\\d+ "), "")

    fun configure(web: WebView) {
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            userAgentString = browserUserAgent(userAgentString)
        }
        CookieManager.getInstance().apply {
            setAcceptCookie(true); setAcceptThirdPartyCookies(web, true)
        }
        web.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                view.evaluateJavascript(KEEP_ALIVE_JS, null); super.onPageStarted(view, url, favicon)
            }
            override fun onPageFinished(view: WebView, url: String) { if (view.tag == "car") { currentUrl = url; DiagLog.add("Página carregada no carro: ${url.take(60)}") }; view.evaluateJavascript(KEEP_ALIVE_JS, null); super.onPageFinished(view, url) }
        }
        web.webChromeClient = WebChromeClient()
        // Se o próprio site oferecer um arquivo para baixar, baixa como um navegador.
        web.setDownloadListener { url, ua, disposition, mime, _ ->
            val ctx = web.context.applicationContext
            val req = android.app.DownloadManager.Request(android.net.Uri.parse(url))
                .setMimeType(mime).addRequestHeader("User-Agent", ua)
                .addRequestHeader("Cookie", CookieManager.getInstance().getCookie(url) ?: "")
                .setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, android.webkit.URLUtil.guessFileName(url, disposition, mime))
            (ctx.getSystemService(Context.DOWNLOAD_SERVICE) as android.app.DownloadManager).enqueue(req)
            android.widget.Toast.makeText(ctx, "Baixando…", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    fun attach(context: Context, surface: Surface, width: Int, height: Int, dpi: Int) {
        DiagLog.init(context)
        detach()
        appContext = context.applicationContext
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val flags = DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY or DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION
        try {
            display = dm.createVirtualDisplay("CarTV", width, height, dpi, surface, flags)
            presentation = CarPresentation(context.applicationContext, display!!.display).also { it.show() }
            DiagLog.add("Tela virtual criada ($width x $height) e player no carro iniciado")
        } catch (e: Throwable) {
            DiagLog.add("ERRO ao criar a tela virtual: ${e.javaClass.simpleName}: ${e.message}")
            detach(); return
        }
        ParkingMonitor.addListener(listener)
        handoffFromPhone()
    }

    /** Se um vídeo está tocando no celular, continua no carro do mesmo ponto e pausa o do celular. */
    private fun handoffFromPhone() {
        val phone = PhoneWeb.current ?: return
        phone.evaluateJavascript("(function(){var v=document.querySelector('video');return JSON.stringify({u:location.href,t:v?Math.floor(v.currentTime):0,p:v?!v.paused:false});})()") { raw ->
            try {
                val o = org.json.JSONObject(org.json.JSONTokener(raw).nextValue() as String)
                val u = o.getString("u")
                if (u.contains("/watch") && o.getBoolean("p")) {
                    val clean = u.replace(Regex("[&?]t=\\d+s?"), "")
                    load(clean + (if (clean.contains("?")) "&" else "?") + "t=" + o.getInt("t") + "s")
                    phone.evaluateJavascript("document.querySelectorAll('video').forEach(function(v){v.pause()})", null)
                }
            } catch (_: Exception) { }
        }
    }

    fun detach() {
        ParkingMonitor.removeListener(listener)
        presentation?.dismiss(); presentation = null
        display?.release(); display = null
    }

    fun load(url: String) { currentUrl = url; presentation?.web?.loadUrl(url) }
    fun goBack() { presentation?.web?.takeIf { it.canGoBack() }?.goBack() }
    fun home() = load(HOME)

    fun click(x: Float, y: Float) {
        val w = presentation?.web ?: return
        if (!ParkingMonitor.allowed) return
        val t = SystemClock.uptimeMillis()
        listOf(MotionEvent.ACTION_DOWN to t, MotionEvent.ACTION_UP to t + 60).forEach { (a, time) ->
            val ev = MotionEvent.obtain(t, time, a, x, y, 0)
            w.dispatchTouchEvent(ev); ev.recycle()
        }
    }

    fun scroll(dx: Float, dy: Float) {
        if (ParkingMonitor.allowed) presentation?.web?.scrollBy(dx.toInt(), dy.toInt())
    }

    private fun applyGate() {
        val p = presentation ?: return
        val ok = ParkingMonitor.allowed
        p.overlay?.apply {
            visibility = if (ok) android.view.View.GONE else android.view.View.VISIBLE
            text = ParkingMonitor.reason
        }
        if (!ok) p.web?.apply { evaluateJavascript("document.querySelectorAll('video').forEach(v=>v.pause())", null) }
    }

    private class CarPresentation(ctx: Context, d: android.view.Display) : Presentation(ctx, d) {
        var web: WebView? = null
        var overlay: TextView? = null
        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            val root = FrameLayout(context)
            val w = KeepAliveWebView(context).apply { tag = "car"; configure(this); loadUrl(currentUrl) }
            val o = TextView(context).apply {
                setBackgroundColor(Color.BLACK); setTextColor(Color.WHITE); textSize = 28f
                gravity = Gravity.CENTER; setPadding(48, 48, 48, 48)
            }
            root.addView(w, ViewGroup.LayoutParams(-1, -1))
            root.addView(o, ViewGroup.LayoutParams(-1, -1))
            w.webChromeClient = object : WebChromeClient() {
                private var custom: android.view.View? = null
                override fun onShowCustomView(view: android.view.View, cb: CustomViewCallback) {
                    custom = view; root.addView(view, ViewGroup.LayoutParams(-1, -1)); o.bringToFront()
                }
                override fun onHideCustomView() { custom?.let { root.removeView(it) }; custom = null }
            }
            setContentView(root)
            web = w; overlay = o
            applyGate()
        }
    }
}
