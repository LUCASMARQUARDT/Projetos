package com.lucas.leitorvoz

import android.content.Context

val SPEEDS = listOf(1f, 1.25f, 1.5f, 1.75f, 2f)

fun speedLabel(s: Float): String = when (s) {
    1f -> "1x"
    1.25f -> "1,25x"
    1.5f -> "1,5x"
    1.75f -> "1,75x"
    else -> "2x"
}

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("leitor", Context.MODE_PRIVATE)

    fun readRate(c: Context): Float = sp(c).getFloat("read_rate", 1f)
    fun setReadRate(c: Context, v: Float) = sp(c).edit().putFloat("read_rate", v).apply()

    fun audioSpeed(c: Context): Float = sp(c).getFloat("audio_speed", 1f)
    fun setAudioSpeed(c: Context, v: Float) = sp(c).edit().putFloat("audio_speed", v).apply()

    /** Última posição da leitura em voz alta: (capítulo, trecho). */
    fun readPos(c: Context, bookId: String): Pair<Int, Int> {
        val p = sp(c).getString("pos_$bookId", "0:0")!!.split(":")
        return (p.getOrNull(0)?.toIntOrNull() ?: 0) to (p.getOrNull(1)?.toIntOrNull() ?: 0)
    }

    fun setReadPos(c: Context, bookId: String, chapter: Int, chunk: Int) =
        sp(c).edit().putString("pos_$bookId", "$chapter:$chunk").apply()
}
