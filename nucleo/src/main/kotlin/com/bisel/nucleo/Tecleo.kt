package com.bisel.nucleo

import java.text.BreakIterator

/** Añadir y quitar letras de lo que se escribe, sin partir ninguna por la mitad ni guardar en silencio menos de lo que se pidió. */
object Tecleo {
    /** Lo que cabe en la búsqueda y en un campo. Hay claves de más de mil letras. */
    const val BUSQUEDA = 400
    const val CAMPO = 4_000

    fun limpio(t: String): String = t.filter { !it.isISOControl() }

    /** [t] con [nuevo] detrás, o nulo si no cabe entero. */
    fun anadir(t: String, nuevo: String, tope: Int): String? = (t + limpio(nuevo)).takeIf { it.length <= tope }

    /** Sin la última letra entera: un emoji o una tilde suelta son varias unidades y una sola pulsación. */
    fun borrar(t: String): String {
        if (t.isEmpty()) return t
        val letras = BreakIterator.getCharacterInstance().apply { setText(t) }
        letras.last()
        return t.substring(0, letras.previous().coerceAtLeast(0))
    }

    /** El principio de [t] que cabe en [n], acabado en una letra entera. */
    fun principio(t: String, n: Int): String {
        if (t.length <= n) return t
        val letras = BreakIterator.getCharacterInstance().apply { setText(t) }
        return t.substring(0, if (letras.isBoundary(n)) n else letras.preceding(n).coerceAtLeast(0))
    }

    /** El final de [t], que es donde se está escribiendo. */
    fun fin(t: String, n: Int): String {
        if (t.length <= n) return t
        val letras = BreakIterator.getCharacterInstance().apply { setText(t) }
        val i = t.length - n
        return t.substring(if (letras.isBoundary(i)) i else letras.following(i))
    }
}
