package com.lucas.cartv

import android.Manifest
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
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

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
    }

    private fun showMenu() {
        val items = arrayOf("Enviar ao carro", "Início do YouTube", "Buscar ou colar link", "Configurações")
        AlertDialog.Builder(this).setItems(items) { _, i ->
            when (i) {
                0 -> { PlayerHost.load(web.url ?: PlayerHost.HOME) }
                1 -> web.loadUrl(PlayerHost.HOME)
                2 -> search()
                3 -> settings()
            }
        }.show()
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
        PhoneWeb.onShowFullscreen = null; PhoneWeb.onHideFullscreen = null
        (web.parent as? ViewGroup)?.removeView(web)
        super.onDestroy()
    }
}
