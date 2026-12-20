package com.nuvio.tv.ui.screens.player.dublaj

/** Mono float PCM'i hedef örnekleme hızına (varsayılan 16 kHz) indirir; s16le üretir. */
internal class MonoResampler(private val outRate: Int = 16_000) {
    private var frac = 0.0
    private var last = 0f
    private var hasLast = false

    fun process(input: FloatArray, frames: Int, inRate: Int): ShortArray {
        if (frames <= 0 || inRate <= 0) return ShortArray(0)
        if (inRate == outRate) {
            return ShortArray(frames) { (input[it].coerceIn(-1f, 1f) * 32767f).toInt().toShort() }
        }
        val step = inRate.toDouble() / outRate
        val out = ArrayList<Short>((frames / step).toInt() + 2)
        fun sample(i: Int): Float = when {
            i < 0 -> if (hasLast) last else input[0]
            i >= frames -> input[frames - 1]
            else -> input[i]
        }
        var p = frac
        while (p < frames) {
            val i = p.toInt()
            val f = (p - i).toFloat()
            val s = sample(i) + (sample(i + 1) - sample(i)) * f
            out.add((s.coerceIn(-1f, 1f) * 32767f).toInt().toShort())
            p += step
        }
        frac = p - frames
        last = input[frames - 1]
        hasLast = true
        return out.toShortArray()
    }
}
