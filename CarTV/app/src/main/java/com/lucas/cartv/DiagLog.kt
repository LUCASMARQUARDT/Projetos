package com.lucas.cartv

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Registro do que acontece entre o app e o Android Auto, para sabermos exatamente onde falha. */
object DiagLog {
    private const val AUTO_PKG = "com.google.android.projection.gearhead"
    private val lines = ArrayDeque<String>()
    private var prefs: SharedPreferences? = null
    private val fmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    @Synchronized fun init(context: Context) {
        if (prefs != null) return
        prefs = context.applicationContext.getSharedPreferences("cartv_diag", Context.MODE_PRIVATE)
        prefs!!.getString("log", "")?.split("\n")?.filter { it.isNotBlank() }?.forEach { lines.addLast(it) }
    }

    @Synchronized fun add(msg: String) {
        lines.addLast("${fmt.format(Date())}  $msg")
        while (lines.size > 80) lines.removeFirst()
        prefs?.edit()?.putString("log", lines.joinToString("\n"))?.apply()
    }

    @Synchronized fun clear() { lines.clear(); prefs?.edit()?.remove("log")?.apply() }

    @Suppress("DEPRECATION")
    fun report(context: Context): String {
        val pm = context.packageManager
        val installer = try {
            if (Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(context.packageName).let { it.installingPackageName ?: it.initiatingPackageName }
            else pm.getInstallerPackageName(context.packageName)
        } catch (_: Exception) { null }
        val auto = try { pm.getPackageInfo(AUTO_PKG, 0).versionName } catch (_: Exception) { "não encontrado" }
        val sb = StringBuilder()
        sb.append("Celular: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n")
        sb.append("Android Auto: $auto\n")
        sb.append("Instalado por: ${installer ?: "arquivo APK (fora da Play Store)"}\n")
        if (installer != "com.android.vending")
            sb.append("ATENÇÃO: o Android Auto pode esconder o CarTV Vídeo porque o app não foi instalado pela Play Store.\n")
        sb.append("Trava de estacionado: ${if (ParkingMonitor.allowed) "liberado" else ParkingMonitor.reason}\n\n")
        sb.append(if (lines.isEmpty()) "Nenhum evento do carro registrado ainda." else lines.joinToString("\n"))
        return sb.toString()
    }
}
