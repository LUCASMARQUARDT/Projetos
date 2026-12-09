package com.lucas.cartv

import android.content.pm.ApplicationInfo
import androidx.car.app.CarAppService
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarColor
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.validation.HostValidator
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import android.content.Intent

class CarTvService : CarAppService() {
    override fun onCreate() { super.onCreate(); DiagLog.init(this); DiagLog.add("CarTV Vídeo: o Android Auto iniciou o serviço") }

    override fun createHostValidator(): HostValidator =
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        else HostValidator.Builder(applicationContext)
            .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample).build()

    override fun onCreateSession(): Session = object : Session() {
        override fun onCreateScreen(intent: Intent): Screen { DiagLog.add("CarTV Vídeo: tela criada no carro"); return PlayerScreen(carContext) }
    }
}

class PlayerScreen(ctx: CarContext) : Screen(ctx) {
    private val gateListener: () -> Unit = { invalidate() }

    private val surfaceCallback = object : SurfaceCallback {
        override fun onSurfaceAvailable(c: SurfaceContainer) {
            val s = c.surface ?: return
            DiagLog.add("Superfície do carro disponível: ${c.width}x${c.height} dpi ${c.dpi}")
            PlayerHost.attach(carContext, s, c.width, c.height, c.dpi)
        }
        override fun onSurfaceDestroyed(c: SurfaceContainer) { DiagLog.add("Superfície do carro destruída"); PlayerHost.detach() }
        override fun onClick(x: Float, y: Float) { DiagLog.add("Toque na tela do carro (${x.toInt()},${y.toInt()})"); PlayerHost.click(x, y) }
        override fun onScroll(dx: Float, dy: Float) = PlayerHost.scroll(dx, dy)
    }

    init {
        ParkingMonitor.start(carContext)
        ParkingMonitor.addListener(gateListener)
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(surfaceCallback)
        trySpeedFromCar()
        lifecycle.addObserver(object : androidx.lifecycle.DefaultLifecycleObserver {
            override fun onDestroy(owner: androidx.lifecycle.LifecycleOwner) {
                ParkingMonitor.removeListener(gateListener); PlayerHost.detach()
            }
        })
    }

    /** Velocidade do carro, quando o veículo/host expõe (opcional; o GPS do celular sempre vale). */
    private fun trySpeedFromCar() {
        try {
            val info = carContext.getCarService(androidx.car.app.hardware.CarHardwareManager::class.java).carInfo
            info.addSpeedListener(java.util.concurrent.Executors.newSingleThreadExecutor()) { speed ->
                ParkingMonitor.onCarSpeed(speed.rawSpeedMetersPerSecond.value)
            }
        } catch (_: Throwable) { }
    }

    override fun onGetTemplate() = NavigationTemplate.Builder()
        .setBackgroundColor(CarColor.createCustom(0xFF000000.toInt(), 0xFF000000.toInt()))
        .setActionStrip(
            ActionStrip.Builder()
                .addAction(Action.Builder().setTitle("Início").setOnClickListener { PlayerHost.home() }.build())
                .addAction(Action.Builder().setTitle("Voltar").setOnClickListener { PlayerHost.goBack() }.build())
                .build()
        )
        .setMapActionStrip(ActionStrip.Builder().addAction(Action.PAN).build())
        .build()
}
