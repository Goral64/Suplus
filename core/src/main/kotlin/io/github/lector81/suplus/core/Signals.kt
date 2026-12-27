package io.github.lector81.suplus.core

import kotlin.math.PI
import kotlin.math.sin

/** Sygnaly ostrzezenia o otwarciu, te same co w signals.h z SupLans: 16 kHz, mono. */
object Signals {
    const val RATE = 16000
    val NAMES = listOf("Gong", "Piski", "Syrena")

    /** Dzwieki powiadomien: nazwa i numer sygnalu, -1 = bez dzwieku. */
    val NOTICE = listOf("Brak" to -1, "Dzwonek" to 3, "Kropla" to 4, "Gong" to 0, "Piski" to 1, "Syrena" to 2)

    private val GONG = listOf(880 to 450, 659 to 1100, 0 to 300, 880 to 450, 659 to 1100)
    private val BEEPS = List(4) { listOf(1400 to 120, 0 to 90, 1400 to 120, 0 to 90, 1400 to 120, 0 to 540) }.flatten()
    private val SIREN = listOf(550 to 5000)

    /** Czas trwania sygnalu. */
    fun millis(kind: Int): Long = segments(kind).sumOf { it.second }.toLong()

    private fun segments(kind: Int): List<Pair<Int, Int>> = when (kind) {
        0 -> GONG
        2 -> SIREN
        3 -> listOf(988 to 180, 1319 to 700)
        4 -> listOf(1568 to 90, 0 to 50, 2093 to 260)
        else -> BEEPS
    }

    fun render(kind: Int): ShortArray {
        val segments = segments(kind)
        val out = ShortArray(segments.sumOf { it.second } * RATE / 1000)
        var at = 0
        for ((hz, ms) in segments) {
            val n = ms * RATE / 1000
            if (hz > 0) segment(kind, hz, n, out, at)
            at += n
        }
        return out
    }

    private fun segment(kind: Int, hz: Int, n: Int, out: ShortArray, at: Int) {
        val attack = if (kind == 0 || kind > 2) 80 else if (kind == 2) 480 else 96
        val release = if (kind == 0 || kind > 2) 800 else if (kind == 2) 480 else 96
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / RATE
            var v: Double
            var f = hz.toDouble()
            if (kind == 0 || kind > 2) {
                v = 12800 * sin(phase) * kotlin.math.exp(-3 * t) + 5760 * sin(2 * phase) * kotlin.math.exp(-5 * t) + 3200 * sin(3 * phase) * kotlin.math.exp(-8 * t)
            } else {
                v = 18000 * sin(phase) + 5400 * sin(3 * phase)
                if (kind == 2) f = 900 - 350 * kotlin.math.cos(2 * PI * t)      // wysokosc plynie miedzy 550 a 1250 Hz
            }
            if (i < attack) v = v * i / attack                                  // bez trzaskow
            if (n - i < release) v = v * (n - i) / release
            out[at + i] = v.toInt().coerceIn(-32768, 32767).toShort()
            phase += 2 * PI * f / RATE
        }
    }
}
