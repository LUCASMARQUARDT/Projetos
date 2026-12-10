package com.lucas.leitorvoz

import android.content.Context
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object TextChunker {
    /** Divide o texto em trechos de até [max] caracteres, quebrando em fim de frase. */
    fun chunk(text: String, max: Int): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        val parts = text.split(Regex("(?<=[.!?…])\\s+|\\n+"))
        for (raw in parts) {
            var p = raw.trim()
            if (p.isEmpty()) continue
            while (p.length > max) {
                var cut = p.lastIndexOf(' ', max)
                if (cut <= 0) cut = max
                if (sb.isNotEmpty()) { out += sb.toString(); sb.clear() }
                out += p.substring(0, cut).trim()
                p = p.substring(cut).trim()
            }
            if (sb.length + p.length + 1 > max) {
                if (sb.isNotEmpty()) out += sb.toString()
                sb.clear()
            }
            if (sb.isNotEmpty()) sb.append(' ')
            sb.append(p)
        }
        if (sb.isNotEmpty()) out += sb.toString()
        return out
    }
}

/** Usa o idioma do celular (ex.: pt-BR). Se a voz não existir, mantém a padrão do mecanismo. */
fun configureTts(t: TextToSpeech) {
    t.setLanguage(Locale.getDefault())
}

suspend fun createTts(ctx: Context): TextToSpeech = suspendCancellableCoroutine { cont ->
    var engine: TextToSpeech? = null
    engine = TextToSpeech(ctx.applicationContext) { status ->
        val e = engine
        if (status == TextToSpeech.SUCCESS && e != null) {
            configureTts(e)
            if (cont.isActive) cont.resume(e) else e.shutdown()
        } else {
            e?.shutdown()
            if (cont.isActive) cont.resumeWithException(IllegalStateException("Mecanismo de voz indisponível"))
        }
    }
    cont.invokeOnCancellation { engine?.shutdown() }
}
