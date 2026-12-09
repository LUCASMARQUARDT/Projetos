package com.lucas.cartv

import android.Manifest
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.graphics.Rect
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Rational
import android.view.KeyEvent
import org.json.JSONObject
import org.json.JSONTokener
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Celular: o próprio site do YouTube em tela cheia (login Premium, navegação, vídeo em tela cheia).
 * Um botão discreto abre o menu: enviar ao carro, início, buscar e configurações.
 */
class MainActivity : AppCompatActivity() {
    private lateinit var web: WebView
    private lateinit var root: FrameLayout
    private lateinit var menuButton: ImageButton
    private var fullscreenView: View? = null
    private var fullscreenCb: WebChromeClient.CustomViewCallback? = null

    // Miniatura (picture-in-picture)
    private val handler = Handler(Looper.getMainLooper())
    private var videoRect: Rect? = null
    private var phonePlaying = false
    private val ticker = object : Runnable {
        override fun run() {
            if (!isInPictureInPictureMode) web.evaluateJavascript(RECT_JS) { raw ->
                try {
                    val o = JSONObject(JSONTokener(raw).nextValue() as String)
                    val d = o.getDouble("d"); val loc = IntArray(2).also { web.getLocationInWindow(it) }
                    val r = Rect((o.getDouble("x") * d).toInt() + loc[0], (o.getDouble("y") * d).toInt() + loc[1],
                        ((o.getDouble("x") + o.getDouble("w")) * d).toInt() + loc[0], ((o.getDouble("y") + o.getDouble("h")) * d).toInt() + loc[1])
                    videoRect = r.takeIf { it.width() > 0 && it.height() > 0 && fullscreenView == null }
                    phonePlaying = o.getBoolean("p")
                } catch (_: Exception) { videoRect = null; phonePlaying = false }
                updatePip()
            }
            handler.postDelayed(this, 1000)
        }
    }

    /** Só entra em miniatura se o vídeo tocando é o do celular (o do carro continua independente). */
    private fun canPip() = phonePlaying && PlayerHost.carWeb == null

    private fun pipParams(): PictureInPictureParams {
        val b = PictureInPictureParams.Builder()
        val r = videoRect
        val ratio = if (r != null) (r.width().toDouble() / r.height()).coerceIn(0.5, 2.3) else 16.0 / 9
        b.setAspectRatio(Rational((ratio * 1000).toInt(), 1000))
        if (r != null) b.setSourceRectHint(r)
        fun act(icon: Int, title: String, key: Int) =
            RemoteAction(Icon.createWithResource(this, icon), title, title, PlaybackService.keyPending(this, key))
        b.setActions(listOf(
            act(android.R.drawable.ic_media_previous, "Anterior", KeyEvent.KEYCODE_MEDIA_PREVIOUS),
            if (phonePlaying) act(android.R.drawable.ic_media_pause, "Pausar", KeyEvent.KEYCODE_MEDIA_PAUSE)
            else act(android.R.drawable.ic_media_play, "Tocar", KeyEvent.KEYCODE_MEDIA_PLAY),
            act(android.R.drawable.ic_media_next, "Próximo", KeyEvent.KEYCODE_MEDIA_NEXT)))
        if (Build.VERSION.SDK_INT >= 31) b.setAutoEnterEnabled(canPip())
        return b.build()
    }

    private fun updatePip() { try { setPictureInPictureParams(pipParams()) } catch (_: Exception) { } }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT < 31 && canPip()) try { enterPictureInPictureMode(pipParams()) } catch (_: Exception) { }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        menuButton.visibility = if (isInPictureInPictureMode || fullscreenView != null) View.GONE else View.VISIBLE
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DiagLog.init(this)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.POST_NOTIFICATIONS), 1)
        ContextCompat.startForegroundService(this, android.content.Intent(this, PlaybackService::class.java))

        web = PhoneWeb.get(this).also { (it.parent as? ViewGroup)?.removeView(it) }
        root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        root.addView(web, FrameLayout.LayoutParams(-1, -1))

        menuButton = ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_menu_more)
            setColorFilter(Color.WHITE)
            background = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(0x99000000.toInt()) }
            alpha = 0.8f
            setOnClickListener { showMenu() }
        }
        root.addView(menuButton, FrameLayout.LayoutParams(dp(44), dp(44), Gravity.END or Gravity.BOTTOM).apply {
            rightMargin = dp(12); bottomMargin = dp(120)
        })
        setContentView(root)

        PhoneWeb.onShowFullscreen = { view, cb -> enterFullscreen(view, cb) }
        PhoneWeb.onHideFullscreen = { exitFullscreen() }
        ParkingMonitor.loadSettings(this)
        ParkingMonitor.start(this)
        handler.post(ticker)
    }

    private fun showMenu() {
        val items = arrayOf("Enviar ao carro", "Início do YouTube", "Buscar ou colar link", "Configurações", "Diagnóstico do carro")
        AlertDialog.Builder(this).setItems(items) { _, i ->
            when (i) {
                0 -> sendToCar()
                1 -> web.loadUrl(PlayerHost.HOME)
                2 -> search()
                3 -> settings()
                4 -> diagnostics()
            }
        }.show()
    }

    /** Manda o vídeo para o carro. Se o carro está conectado, pausa o do celular para não tocarem os dois. */
    private fun sendToCar() {
        PlayerHost.load(web.url ?: PlayerHost.HOME)
        if (PlayerHost.carWeb != null) web.evaluateJavascript("document.querySelectorAll('video').forEach(function(v){v.pause()})", null)
    }

    private fun diagnostics() {
        val text = android.widget.TextView(this).apply {
            textSize = 12f; setTextIsSelectable(true); setPadding(dp(20), dp(12), dp(20), dp(12)); text = DiagLog.report(this@MainActivity)
        }
        AlertDialog.Builder(this).setTitle("Diagnóstico do carro").setView(android.widget.ScrollView(this).apply { addView(text) })
            .setPositiveButton("Copiar") { _, _ ->
                val cm = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("CarTV", DiagLog.report(this)))
                android.widget.Toast.makeText(this, "Copiado. Cole na conversa.", android.widget.Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("Limpar") { _, _ -> DiagLog.clear() }
            .setNegativeButton("Fechar", null).show()
    }

    private fun search() {
        val input = EditText(this).apply { hint = "Buscar ou colar link"; setSingleLine(); setPadding(dp(24), dp(16), dp(24), dp(16)) }
        AlertDialog.Builder(this).setView(input).setPositiveButton("Ir") { _, _ ->
            val t = input.text.toString().trim()
            if (t.isNotEmpty()) web.loadUrl(if (t.startsWith("http")) t else "https://m.youtube.com/results?search_query=" + android.net.Uri.encode(t))
        }.setNegativeButton("Cancelar", null).show()
    }

    private fun settings() {
        val rear = CheckBox(this).apply { text = "Modo banco de trás (ignora a trava de estacionado)"; isChecked = ParkingMonitor.rearSeatMode }
        val parked = CheckBox(this).apply { text = "Carro estacionado (freio de mão puxado)"; isChecked = ParkingMonitor.userConfirmedParked }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(24), dp(16), dp(24), dp(8))
            addView(rear); addView(parked)
        }
        AlertDialog.Builder(this).setTitle("Configurações").setView(box)
            .setPositiveButton("Salvar") { _, _ -> ParkingMonitor.setRearSeatMode(rear.isChecked); ParkingMonitor.setUserConfirmed(parked.isChecked) }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun enterFullscreen(view: View, cb: WebChromeClient.CustomViewCallback) {
        if (fullscreenView != null) { cb.onCustomViewHidden(); return }
        fullscreenView = view; fullscreenCb = cb
        root.addView(view, FrameLayout.LayoutParams(-1, -1))
        menuButton.visibility = View.GONE
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun exitFullscreen() {
        fullscreenView?.let { root.removeView(it) }
        fullscreenView = null
        fullscreenCb?.onCustomViewHidden(); fullscreenCb = null
        menuButton.visibility = View.VISIBLE
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        WindowInsetsControllerCompat(window, window.decorView).show(WindowInsetsCompat.Type.systemBars())
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            fullscreenView != null -> web.evaluateJavascript("document.exitFullscreen&&document.exitFullscreen()", null).also { fullscreenCb?.onCustomViewHidden() }
            web.canGoBack() -> web.goBack()
            else -> @Suppress("DEPRECATION") super.onBackPressed()
        }
    }

    override fun onStop() { PhoneWeb.backgroundedAt = SystemClock.elapsedRealtime(); super.onStop() }

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        PhoneWeb.onShowFullscreen = null; PhoneWeb.onHideFullscreen = null
        (web.parent as? ViewGroup)?.removeView(web)
        super.onDestroy()
    }

    private companion object {
        const val RECT_JS = "(function(){var v=document.querySelector('video');if(!v)return '';var r=v.getBoundingClientRect();return JSON.stringify({x:r.left,y:r.top,w:r.width,h:r.height,p:!v.paused,d:window.devicePixelRatio});})()"
    }
}
