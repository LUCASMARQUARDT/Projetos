package com.lucas.leitorvoz

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.io.RandomAccessFile

/** Converte WAV (PCM 16 bits) em M4A/AAC, bem menor que o WAV. */
object AudioEncoder {

    fun wavToM4a(wav: File, out: File, onProgress: (Float) -> Unit = {}) {
        val info = WavUtil.parse(wav)
        if (info.bits != 16) throw IllegalStateException("Formato de áudio não suportado (${info.bits} bits)")

        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, info.rate, info.channels).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 64_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 64 * 1024)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        val muxer = MediaMuxer(out.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var started = false
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            val bi = MediaCodec.BufferInfo()
            val frameBytes = info.channels * 2
            val tmp = ByteArray(32 * 1024)
            var track = -1
            var consumed = 0L
            var inputDone = false
            var outputDone = false

            RandomAccessFile(wav, "r").use { raf ->
                raf.seek(info.dataOffset)
                while (!outputDone) {
                    if (!inputDone) {
                        val ix = codec.dequeueInputBuffer(10_000)
                        if (ix >= 0) {
                            val buf = codec.getInputBuffer(ix)!!
                            buf.clear()
                            var want = minOf(buf.capacity().toLong(), info.dataLen - consumed, tmp.size.toLong()).toInt()
                            want -= want % frameBytes
                            val n = if (want > 0) raf.read(tmp, 0, want) else -1
                            val pts = consumed / frameBytes * 1_000_000L / info.rate
                            if (n <= 0) {
                                codec.queueInputBuffer(ix, 0, 0, pts, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                buf.put(tmp, 0, n)
                                codec.queueInputBuffer(ix, 0, n, pts, 0)
                                consumed += n
                                onProgress(consumed.toFloat() / info.dataLen)
                            }
                        }
                    }
                    val ox = codec.dequeueOutputBuffer(bi, 10_000)
                    when {
                        ox == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            track = muxer.addTrack(codec.outputFormat)
                            muxer.start()
                            started = true
                        }
                        ox >= 0 -> {
                            val ob = codec.getOutputBuffer(ox)!!
                            if (bi.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) bi.size = 0
                            if (bi.size > 0 && started) {
                                ob.position(bi.offset)
                                ob.limit(bi.offset + bi.size)
                                muxer.writeSampleData(track, ob, bi)
                            }
                            codec.releaseOutputBuffer(ox, false)
                            if (bi.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                        }
                    }
                }
            }
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            if (started) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }
}
