package com.lucas.cartv

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/**
 * Trava de segurança: o vídeo só roda se o usuário confirmou que o carro está
 * estacionado E a velocidade medida (GPS do celular e, se disponível, a do carro) é ~0.
 * Qualquer movimento acima de 3 km/h revoga a confirmação.
 */
object ParkingMonitor {
    private const val STOPPED_MS = 0.8f      // ~3 km/h
    private const val GPS_STALE_MS = 10_000L

    private val main = Handler(Looper.getMainLooper())
    private val listeners = mutableSetOf<() -> Unit>()
    private var started = false

    @Volatile var userConfirmedParked = false; private set
    private var gpsSpeed: Float? = null
    private var gpsTime = 0L
    private var carSpeed: Float? = null

    /** Ignora a trava (tela usada só por passageiros). Ligado por padrão; desligue em Configurações. */
    @Volatile var rearSeatMode = true; private set
    private var prefs: android.content.SharedPreferences? = null

    fun loadSettings(context: Context) {
        prefs = context.applicationContext.getSharedPreferences("cartv", Context.MODE_PRIVATE)
        rearSeatMode = prefs!!.getBoolean("rearSeatMode", true)
    }

    fun setRearSeatMode(v: Boolean) {
        rearSeatMode = v; prefs?.edit()?.putBoolean("rearSeatMode", v)?.apply(); notifyChanged()
    }

    val allowed: Boolean
        get() {
            if (rearSeatMode) return true
            val gpsFresh = SystemClock.elapsedRealtime() - gpsTime < GPS_STALE_MS
            val gpsOk = gpsFresh && (gpsSpeed ?: Float.MAX_VALUE) < STOPPED_MS
            val carOk = carSpeed?.let { it < 0.3f } ?: true
            return userConfirmedParked && gpsOk && carOk
        }

    val reason: String
        get() = when {
            !userConfirmedParked -> "Confirme no celular que o carro está estacionado."
            SystemClock.elapsedRealtime() - gpsTime >= GPS_STALE_MS -> "Sem sinal de GPS. Vídeo bloqueado."
            (gpsSpeed ?: 0f) >= STOPPED_MS || (carSpeed ?: 0f) >= 0.3f -> "Carro em movimento. Vídeo bloqueado."
            else -> ""
        }

    fun addListener(l: () -> Unit) { listeners += l }
    fun removeListener(l: () -> Unit) { listeners -= l }
    private fun notifyChanged() = main.post { listeners.toList().forEach { it() } }

    fun setUserConfirmed(v: Boolean) { userConfirmedParked = v; notifyChanged() }

    fun onCarSpeed(metersPerSecond: Float?) {
        carSpeed = metersPerSecond
        if ((metersPerSecond ?: 0f) >= STOPPED_MS) userConfirmedParked = false
        notifyChanged()
    }

    private val locListener = LocationListener { loc: Location ->
        gpsSpeed = if (loc.hasSpeed()) loc.speed else null
        gpsTime = SystemClock.elapsedRealtime()
        if ((gpsSpeed ?: 0f) >= STOPPED_MS) userConfirmedParked = false
        notifyChanged()
    }

    @SuppressLint("MissingPermission")
    fun start(context: Context) {
        if (prefs == null) loadSettings(context)
        if (started) return
        val lm = context.applicationContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, locListener, Looper.getMainLooper())
            started = true
        } catch (_: SecurityException) { /* sem permissão: continua bloqueado */ }
        main.post(object : Runnable {   // reavalia o "GPS velho" periodicamente
            override fun run() { notifyChanged(); main.postDelayed(this, 2000) }
        })
    }
}
