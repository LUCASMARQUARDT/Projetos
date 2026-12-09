package com.lucas.cartv

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/**
 * Experimento "app estacionado" do Android Auto 15+: declarada com CAR_LAUNCHER, o Android Auto pode rodar esta
 * Activity direto na central. A documentação diz que hoje só a categoria Jogos é suportada, então isto só informa
 * (no Diagnóstico) se a central chega a abrir a tela. Não é o caminho principal.
 */
class CarActivity : AppCompatActivity() {
    private lateinit var blocker: TextView
    private val gate: () -> Unit = {
        blocker.visibility = if (ParkingMonitor.allowed) android.view.View.GONE else android.view.View.VISIBLE
        blocker.text = ParkingMonitor.reason
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DiagLog.init(this)
        val displayId = if (Build.VERSION.SDK_INT >= 30) display?.displayId else null
        DiagLog.add("CarActivity aberta (display $displayId, ${resources.displayMetrics.widthPixels}x${resources.displayMetrics.heightPixels})")
        ParkingMonitor.start(this)
        val web = KeepAliveWebView(this).also { PlayerHost.configure(it); it.loadUrl(PlayerHost.currentUrl) }
        blocker = TextView(this).apply {
            setBackgroundColor(Color.BLACK); setTextColor(Color.WHITE); textSize = 24f; gravity = Gravity.CENTER
        }
        setContentView(FrameLayout(this).apply {
            addView(web, ViewGroup.LayoutParams(-1, -1))
            addView(blocker, ViewGroup.LayoutParams(-1, -1))
        })
        ParkingMonitor.addListener(gate); gate()
    }

    override fun onDestroy() {
        DiagLog.add("CarActivity fechada")
        ParkingMonitor.removeListener(gate)
        super.onDestroy()
    }
}
