package com.lucas.leitorvoz

import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

object WavUtil {
    class Info(val channels: Int, val rate: Int, val bits: Int, val dataOffset: Long, val dataLen: Long)

    fun parse(f: File): Info {
        RandomAccessFile(f, "r").use { r ->
            if (r.length() < 12) throw IllegalStateException("WAV vazio")
            r.seek(12)
            var ch = 0
            var rate = 0
            var bits = 16
            while (r.filePointer + 8 <= r.length()) {
                val idb = ByteArray(4)
                r.readFully(idb)
                val id = String(idb, Charsets.US_ASCII)
                val szb = ByteArray(4)
                r.readFully(szb)
                val sz = ByteBuffer.wrap(szb).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL
                if (id == "fmt ") {
                    val b = ByteArray(sz.toInt())
                    r.readFully(b)
                    val bb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
                    bb.short // formato
                    ch = bb.short.toInt()
                    rate = bb.int
                    bb.int // byte rate
                    bb.short // block align
                    bits = bb.short.toInt()
                    if (sz % 2 == 1L) r.skipBytes(1)
                } else if (id == "data") {
                    val remaining = r.length() - r.filePointer
                    val len = if (sz == 0L || sz > remaining) remaining else sz
                    if (ch == 0 || rate == 0 || len <= 0) throw IllegalStateException("WAV sem áudio")
                    return Info(ch, rate, bits, r.filePointer, len)
                } else {
                    r.seek(r.filePointer + sz + (sz and 1L))
                }
            }
        }
        throw IllegalStateException("WAV inválido")
    }

    /** Junta vários WAV (mesmo formato) em um só. Trechos sem áudio são ignorados. */
    fun concat(parts: List<File>, out: File): Info {
        val infos = parts.mapNotNull { f -> runCatching { f to parse(f) }.getOrNull() }
        if (infos.isEmpty()) throw IllegalStateException("Nenhum áudio foi gerado pela voz do celular.")
        val fmt = infos.first().second
        val use = infos.filter {
            it.second.channels == fmt.channels && it.second.rate == fmt.rate && it.second.bits == fmt.bits
        }
        val total = use.sumOf { it.second.dataLen }
        FileOutputStream(out).use { os ->
            os.write(header(fmt, total))
            val buf = ByteArray(64 * 1024)
            for ((f, inf) in use) {
                RandomAccessFile(f, "r").use { r ->
                    r.seek(inf.dataOffset)
                    var left = inf.dataLen
                    while (left > 0) {
                        val n = r.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
                        if (n < 0) break
                        os.write(buf, 0, n)
                        left -= n
                    }
                }
            }
        }
        return Info(fmt.channels, fmt.rate, fmt.bits, 44, total)
    }

    private fun header(f: Info, dataLen: Long): ByteArray {
        val bb = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        val byteRate = f.rate * f.channels * f.bits / 8
        bb.put("RIFF".toByteArray()).putInt((36 + dataLen).toInt())
        bb.put("WAVE".toByteArray()).put("fmt ".toByteArray()).putInt(16)
        bb.putShort(1).putShort(f.channels.toShort()).putInt(f.rate).putInt(byteRate)
        bb.putShort((f.channels * f.bits / 8).toShort()).putShort(f.bits.toShort())
        bb.put("data".toByteArray()).putInt(dataLen.toInt())
        return bb.array()
    }
}
