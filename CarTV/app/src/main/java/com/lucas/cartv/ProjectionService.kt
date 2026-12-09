package com.lucas.cartv

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import com.google.android.apps.auto.sdk.CarActivity
import com.google.android.apps.auto.sdk.CarActivityService

/** Caminho do CarStream: serviço de projeção do Android Auto (SDK antigo). O Android Auto abre a ProjectionActivity na central. */
class ProjectionService : CarActivityService() {
    override fun getCarActivity(): Class<out CarActivity> {
        DiagLog.init(this)
        DiagLog.add("Projeção: o Android Auto pediu a tela (ProjectionService)")
        return ProjectionActivity::class.java
    }
}

class ProjectionActivity : CarActivity() {
    override fun onCreate(bundle: Bundle?) {
        super.onCreate(bundle)
        DiagLog.add("Projeção: ProjectionActivity criada na central")
        val web = KeepAliveWebView(this).also { PlayerHost.configure(it); it.loadUrl(PlayerHost.currentUrl) }
        setContentView(FrameLayout(this).apply { addView(web, ViewGroup.LayoutParams(-1, -1)) })
    }

    override fun onDestroy() {
        DiagLog.add("Projeção: ProjectionActivity fechada")
        super.onDestroy()
    }
}
