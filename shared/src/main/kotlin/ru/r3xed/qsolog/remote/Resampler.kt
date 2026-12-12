package ru.r3xed.qsolog.remote

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** Mono sound from [from] Hz to [to] Hz (48000 or 44100 to 12000): a windowed-sinc filter, piece by piece without seams. */
class Resampler(private val from: Int, private val to: Int) {
    private val step = from.toDouble() / to
    private val cut = minOf(1.0, to.toDouble() / from) * 0.92
    private val half = Math.ceil(16 / cut).toInt()
    private var buf = FloatArray(half)
    private var pos = half.toDouble()

    fun push(x: FloatArray, n: Int = x.size): FloatArray {
        if (from == to) return x.copyOf(n)
        val b = FloatArray(buf.size + n)
        buf.copyInto(b); x.copyInto(b, buf.size, 0, n)
        val out = FloatArray(((b.size - pos) / step).toInt().coerceAtLeast(0) + 1)
        var k = 0
        while (pos + half < b.size) {
            val c = floor(pos).toInt()
            var sum = 0.0
            for (i in c - half + 1..c + half) {
                if (i < 0) continue
                val d = i - pos
                val w = 0.5 + 0.5 * cos(PI * d / half)
                val s = if (d == 0.0) cut else sin(PI * d * cut) / (PI * d)
                sum += b[i] * s * w
            }
            out[k++] = sum.toFloat()
            pos += step
        }
        val drop = (floor(pos).toInt() - half).coerceIn(0, b.size)
        buf = b.copyOfRange(drop, b.size)
        pos -= drop
        return out.copyOf(k)
    }
}

object Pcm {
    /** 16-bit little-endian frames of [channels] channels to mono −1…1. */
    fun toMono(b: ByteArray, n: Int, channels: Int): FloatArray {
        val frames = n / 2 / channels
        return FloatArray(frames) { f ->
            var s = 0
            for (c in 0 until channels) { val i = (f * channels + c) * 2; s += (b[i + 1].toInt() shl 8) or (b[i].toInt() and 0xff) }
            s / channels / 32768f
        }
    }

    fun toBytes(x: FloatArray): ByteArray {
        val b = ByteArray(x.size * 2)
        for (i in x.indices) { val v = (x[i] * 32767f).toInt().coerceIn(-32768, 32767); b[2 * i] = v.toByte(); b[2 * i + 1] = (v shr 8).toByte() }
        return b
    }

    /** The loudest sample, 0…1. */
    fun peak(x: FloatArray): Float { var m = 0f; for (v in x) m = maxOf(m, Math.abs(v)); return m }
}
