package com.bisel.nucleo.respuesta

import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Un muelle que se posa en [asienta] milisegundos. Con [amortiguacion] 1 no se pasa de largo; con menos, un poco. A
 * diferencia de una curva, si a mitad de camino cambia el destino sigue desde donde está y a la velocidad que lleva.
 */
data class Muelle(val asienta: Int, val amortiguacion: Float = 1f) {
    init { require(amortiguacion in .1f..1f) }

    /** Sin duración no hay muelle: se salta al destino. */
    val salta: Boolean get() = asienta <= 0

    /** La rigidez que entiende Compose, con masa 1, para que en [asienta] falte menos de un uno por ciento. */
    val rigidez: Float get() {
        if (salta) return Float.POSITIVE_INFINITY
        val z = amortiguacion.toDouble()
        // Con amortiguación 1, (1 + x)·e^-x baja de 0,01 en x = 6,64. Por debajo manda la envolvente, que es algo prudente.
        val x = if (z > .995) CRITICO else minOf(CRITICO, -ln(RESTO * sqrt(1 - z * z)) / z)
        return (x * 1000 / asienta).let { (it * it).toFloat() }
    }

    private companion object { const val RESTO = .01; const val CRITICO = 6.64 }
}

/**
 * Las duraciones de lo que se mueve, en milisegundos, según el ritmo elegido (420, 220, 110 o 0). Las que se dan aquí son
 * las del ritmo normal. Ninguna acción espera a que acaben.
 */
class Movimientos(private val milis: Int) {
    val quieto: Boolean get() = milis <= 0

    private fun de(normal: Int, tope: Int = Int.MAX_VALUE) = if (quieto) 0 else (normal * milis / NORMAL).coerceIn(1, tope)

    /** Lo elegido se destaca. Corriendo, menos: tiene que haber acabado antes del paso siguiente. */
    fun foco(paso: Paso = Paso.TOQUE): Muelle = when (paso) {
        Paso.TOQUE -> Muelle(de(190, 210), .9f)
        Paso.RAFAGA -> Muelle(de(120, 120))
        Paso.MANTENIDA -> Muelle(de(65, 65))
    }

    /** Lo que deja de estar elegido vuelve a su sitio. */
    fun focoSale(paso: Paso = Paso.TOQUE): Muelle = Muelle(minOf(de(140, 160), foco(paso).asienta))

    val seccion: Int get() = de(310)
    val arte: Int get() = de(320)
    val panelEntra: Int get() = de(230, 260)
    val panelSale: Int get() = de(160, 180)
    val interruptor: Int get() = de(180, 200)
    val presion: Int get() = de(60, 60)

    companion object {
        const val NORMAL = 220

        /** Cuánto crece lo elegido, sobre [normal], según cómo se avance. Nunca más que parado. */
        fun escala(normal: Float, paso: Paso): Float = when (paso) {
            Paso.TOQUE -> normal
            Paso.RAFAGA -> minOf(normal, 1.02f)
            Paso.MANTENIDA -> 1f
        }
    }
}
