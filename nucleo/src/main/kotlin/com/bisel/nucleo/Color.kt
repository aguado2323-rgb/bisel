package com.bisel.nucleo

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

/** Cuentas con colores en la forma 0xRRGGBB. */
object Rgb {
    /** Tono de 0 a 359, saturación y brillo de 0 a 100. */
    fun deHsv(tono: Int, saturacion: Int, brillo: Int): Int {
        val v = brillo.coerceIn(0, 100) / 100.0
        val c = v * saturacion.coerceIn(0, 100) / 100
        val h = tono.mod(360) / 60.0
        val x = c * (1 - abs(h % 2 - 1))
        val (r, g, b) = when (h.toInt()) { 0 -> Triple(c, x, 0.0); 1 -> Triple(x, c, 0.0); 2 -> Triple(0.0, c, x); 3 -> Triple(0.0, x, c); 4 -> Triple(x, 0.0, c); else -> Triple(c, 0.0, x) }
        fun n(k: Double) = ((k + v - c) * 255).roundToInt().coerceIn(0, 255)
        return n(r) shl 16 or (n(g) shl 8) or n(b)
    }

    fun aHsv(rgb: Int): Triple<Int, Int, Int> {
        val r = (rgb shr 16 and 255) / 255.0
        val g = (rgb shr 8 and 255) / 255.0
        val b = (rgb and 255) / 255.0
        val max = maxOf(r, g, b)
        val d = max - minOf(r, g, b)
        val h = when { d == 0.0 -> 0.0; max == r -> ((g - b) / d).mod(6.0); max == g -> (b - r) / d + 2; else -> (r - g) / d + 4 }
        return Triple((h * 60).roundToInt().mod(360), if (max == 0.0) 0 else (d / max * 100).roundToInt(), (max * 100).roundToInt())
    }

    /** Luminancia relativa de la WCAG, de 0 a 1. */
    fun luz(rgb: Int): Double {
        fun canal(n: Int) = (n and 255) / 255.0
        fun lineal(c: Double) = if (c <= .04045) c / 12.92 else ((c + .055) / 1.055).pow(2.4)
        return .2126 * lineal(canal(rgb shr 16)) + .7152 * lineal(canal(rgb shr 8)) + .0722 * lineal(canal(rgb))
    }

    /** Diferencia entre dos colores: 1 es ninguna y 21 la de negro con blanco. */
    fun contraste(a: Int, b: Int): Double { val x = luz(a); val y = luz(b); return (maxOf(x, y) + .05) / (minOf(x, y) + .05) }

    /** Negro o blanco, lo que se lea mejor encima. En un azul o un rojo vivos el blanco se lee mejor aunque la cuenta salga parecida. */
    fun encima(rgb: Int): Int = if (contraste(rgb, 0xFFFFFF) >= 3.4) 0xFFFFFF else 0

    /** Aclara u oscurece lo justo para que se distinga del fondo. */
    fun visible(rgb: Int, fondo: Int, minimo: Double = 2.2): Int {
        var c = rgb
        val meta = if (luz(fondo) < .4) 255 else 0
        repeat(20) {
            if (contraste(c, fondo) >= minimo) return c
            fun n(d: Int) = (c shr d and 255).let { it + ((meta - it) * .12).roundToInt().let { k -> if (k == 0) (meta - it).coerceIn(-1, 1) else k } }
            c = n(16) shl 16 or (n(8) shl 8) or n(0)
        }
        return c
    }
}
