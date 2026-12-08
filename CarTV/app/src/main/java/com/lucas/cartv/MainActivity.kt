package com.lucas.cartv

import android.Manifest
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import android.webkit.WebView
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat

/**
 * Tela do celular: faça login na sua conta Google/YouTube Premium aqui (os cookies são
 * compartilhados com o player do carro), escolha o vídeo e toque em "Enviar ao carro".
 */
class MainActivity : AppCompatActivity() {
    private lateinit var web: WebView
    private lateinit var status: TextView
    private val gate: () -> Unit = { status.text = if (ParkingMonitor.allowed) (if (ParkingMonitor.rearSeatMode) "Liberado: modo banco de trás." else "Liberado: carro parado.") else ParkingMonitor.reason }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.POST_NOTIFICATIONS), 1)
        androidx.core.content.ContextCompat.startForegroundService(this, android.content.Intent(this, PlaybackService::class.java))

        web = PhoneWeb.get(this).also { (it.parent as? android.view.ViewGroup)?.removeView(it) }
        status = TextView(this).apply { setPadding(24, 12, 24, 12) }
        val parked = CheckBox(this).apply {
            text = "Confirmo: carro estacionado (freio de mão puxado)"
            setOnCheckedChangeListener { _, v -> ParkingMonitor.setUserConfirmed(v) }
        }
        val settings = Button(this).apply {
            text = "Configurações"
            setOnClickListener {
                val box = CheckBox(this@MainActivity).apply {
                    text = "Modo banco de trás (ignora a trava de estacionado)"
                    isChecked = ParkingMonitor.rearSeatMode; setPadding(32, 32, 32, 32)
                }
                androidx.appcompat.app.AlertDialog.Builder(this@MainActivity)
                    .setTitle("Configurações").setView(box)
                    .setPositiveButton("Salvar") { _, _ -> ParkingMonitor.setRearSeatMode(box.isChecked) }
                    .setNegativeButton("Cancelar", null).show()
            }
        }
        val url = EditText(this).apply {
            hint = "Buscar ou colar link"; setSingleLine(); imeOptions = EditorInfo.IME_ACTION_GO
            setOnEditorActionListener { _, _, _ ->
                val t = text.toString().trim()
                web.loadUrl(if (t.startsWith("http")) t else "https://m.youtube.com/results?search_query=" + android.net.Uri.encode(t)); true
            }
        }
        val home = Button(this).apply { text = "Início do YouTube"; setOnClickListener { web.loadUrl(PlayerHost.HOME) } }
        val send = Button(this).apply { text = "Enviar ao carro"; setOnClickListener { PlayerHost.load(web.url ?: PlayerHost.HOME) } }

        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(url); addView(home); addView(send); addView(parked); addView(settings); addView(status)
            addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        })
        ParkingMonitor.loadSettings(this)
        ParkingMonitor.start(this)
        ParkingMonitor.addListener(gate); gate()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { if (web.canGoBack()) web.goBack() else @Suppress("DEPRECATION") super.onBackPressed() }

    override fun onDestroy() {
        (web.parent as? android.view.ViewGroup)?.removeView(web); ParkingMonitor.removeListener(gate); super.onDestroy() }
}
