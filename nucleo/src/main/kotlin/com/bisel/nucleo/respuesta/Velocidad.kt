package com.bisel.nucleo.respuesta

import com.bisel.nucleo.Direccion

/**
 * Distingue un toque, una ráfaga y el botón mantenido. No decide qué se elige: cada paso cuenta siempre, y esto solo dice
 * con cuánto efecto. Las horas son de un reloj que nunca retrocede.
 *
 * Una ráfaga acaba más tarde ([CALMA]) de lo que separa a dos toques para empezarla ([SEGUIDOS]). Con los 140 y 120 ms del
 * encargo, pulsar cada 130 ms entraría y saldría de la ráfaga en cada toque.
 */
class Velocidad {
    var paso = Paso.TOQUE
        private set
    private var hacia: Direccion? = null
    private var ultimo: Long? = null
    private var seguidos = 0
    private var apretado = false

    /** Hay un recorrido en marcha y en algún momento habrá que decir que ha parado. */
    val corre: Boolean get() = paso != Paso.TOQUE

    /** Un paso hacia [d]. [repetida]: el botón sigue pulsado desde el anterior. */
    fun avanza(d: Direccion, ahora: Long, repetida: Boolean): Paso {
        val antes = ultimo
        val sigue = d == hacia && antes != null
        apretado = true
        seguidos = if (sigue && ahora - antes!! < SEGUIDOS) seguidos + 1 else 0
        paso = when {
            repetida && sigue -> Paso.MANTENIDA
            seguidos >= PARA_RAFAGA -> Paso.RAFAGA
            paso == Paso.RAFAGA && sigue && ahora - antes!! < CALMA -> Paso.RAFAGA
            else -> Paso.TOQUE
        }
        hacia = d
        ultimo = ahora
        return paso
    }

    /** Se ha soltado. Verdadero si con eso acaba un recorrido: una ráfaga no, porque entre toque y toque también se suelta. */
    fun suelta(): Boolean {
        apretado = false
        if (paso != Paso.MANTENIDA) return false
        olvida()
        return true
    }

    /** Cuánto falta para que una ráfaga se dé por acabada si no llega otro toque. Nulo si no hay nada que esperar. */
    fun falta(ahora: Long): Long? = ultimo?.takeIf { paso == Paso.RAFAGA }?.let { (it + CALMA - ahora).coerceAtLeast(0) }

    /** Se mira al cumplirse [falta]. Verdadero, una sola vez, si la ráfaga ha acabado. Con el botón apretado se espera a que se suelte o se repita. */
    fun calma(ahora: Long): Boolean {
        if (apretado || falta(ahora) != 0L) return false
        olvida()
        return true
    }

    /** Se cambia de vista, se pierde el foco o se pulsa otra cosa: lo de antes ya no cuenta. */
    fun olvida() { paso = Paso.TOQUE; hacia = null; ultimo = null; seguidos = 0; apretado = false }

    companion object {
        /** Dos toques están seguidos si los separa menos. */
        const val SEGUIDOS = 140L
        /** Cuántas separaciones cortas hacen una ráfaga. */
        const val PARA_RAFAGA = 2
        const val CALMA = 180L
    }
}
