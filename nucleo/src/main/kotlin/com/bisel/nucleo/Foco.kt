package com.bisel.nucleo

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Dónde está lo que importa de una imagen ancha. Un hero mide el triple de ancho que de alto y en una pantalla solo
 * cabe la mitad: si se enseña siempre el centro, un personaje que esté a un lado se queda fuera.
 */
object Foco {
    /** Cuánto hay que ver en cada columna: bordes marcados y colores que se apartan del general. */
    fun columnas(px: IntArray, ancho: Int, alto: Int): FloatArray {
        val e = FloatArray(ancho)
        if (px.isEmpty()) return e
        fun r(p: Int) = p shr 16 and 255
        fun g(p: Int) = p shr 8 and 255
        fun b(p: Int) = p and 255
        fun luz(p: Int) = (r(p) * 3 + g(p) * 6 + b(p)) / 10
        val mr = px.sumOf { r(it).toLong() }.toFloat() / px.size
        val mg = px.sumOf { g(it).toLong() }.toFloat() / px.size
        val mb = px.sumOf { b(it).toLong() }.toFloat() / px.size
        for (y in 0 until alto) for (x in 0 until ancho) {
            val p = px[y * ancho + x]
            val dx = if (x + 1 < ancho) abs(luz(p) - luz(px[y * ancho + x + 1])) else 0
            val dy = if (y + 1 < alto) abs(luz(p) - luz(px[(y + 1) * ancho + x])) else 0
            val lejos = sqrt((r(p) - mr) * (r(p) - mr) + (g(p) - mg) * (g(p) - mg) + (b(p) - mb) * (b(p) - mb))
            e[x] += dx + dy + lejos * .4f
        }
        return e
    }

    /**
     * Qué trozo enseñar: -1 es el extremo izquierdo de la imagen y 1 el derecho. [cabe] es la parte del ancho que se
     * ve y [destino], el punto de la pantalla (de 0 a 1) donde conviene que caiga lo importante.
     */
    fun sesgo(columnas: FloatArray, cabe: Float, destino: Float = .5f): Float {
        val n = columnas.size
        val v = (n * cabe).toInt()
        if (n == 0 || v >= n || v < 1) return 0f
        val base = columnas.min()
        val sobra = n - v
        var mejor = sobra / 2
        var nota = -1f
        // Del centro hacia fuera: a igualdad, gana lo más centrado.
        for (k in 0..sobra) {
            val o = sobra / 2 + if (k % 2 == 0) k / 2 else -(k + 1) / 2
            if (o !in 0..sobra) continue
            var s = 0f
            for (i in 0 until v) s += (columnas[o + i] - base) * (1f - abs(i / v.toFloat() - destino) * 1.15f).coerceAtLeast(.12f)
            s *= 1f - .1f * abs(o * 2f / sobra - 1f)
            if (s > nota * 1.001f) { nota = s; mejor = o }
        }
        return mejor * 2f / sobra - 1f
    }
}
