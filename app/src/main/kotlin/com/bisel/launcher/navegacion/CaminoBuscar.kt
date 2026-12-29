package com.bisel.launcher.navegacion

import com.bisel.nucleo.Cursor
import com.bisel.nucleo.Direccion
import com.bisel.nucleo.Zona

/**
 * La búsqueda con una pantalla: a la izquierda el teclado y debajo las últimas búsquedas; a la derecha los juegos encontrados y,
 * debajo, lo demás. Las zonas van en ese orden de siempre: juegos, teclado, lo demás y últimas.
 */
object CaminoBuscar {
    const val JUEGOS = 0
    const val TECLADO = 1
    const val DEMAS = 2
    const val ULTIMAS = 3

    /** Un paso de cruceta. Nulo si no hay adónde. [puesto]: dónde se dejó el teclado. */
    fun paso(d: Direccion, zonas: List<Zona>, aqui: Cursor, puesto: Int): Cursor? {
        val z = zonas[aqui.zona]
        // Primero, sin salir de donde se está.
        Cursor(0, aqui.indice).mover(d, listOf(z)).takeIf { it.indice != aqui.indice }?.let { return Cursor(aqui.zona, it.indice) }
        fun a(zona: Int, i: Int = 0) = if (zonas[zona].total > 0) Cursor(zona, i.coerceIn(0, zonas[zona].total - 1)) else null
        return when (aqui.zona) {
            TECLADO -> when (d) { Direccion.DERECHA -> resultados(zonas); Direccion.ABAJO -> a(ULTIMAS, z.x(aqui.indice) * zonas[ULTIMAS].columnas / z.columnas); else -> null }
            ULTIMAS -> when (d) { Direccion.ARRIBA -> a(TECLADO, puesto); Direccion.DERECHA -> resultados(zonas); else -> null }
            JUEGOS -> when (d) { Direccion.IZQUIERDA -> a(TECLADO, puesto); Direccion.ABAJO -> a(DEMAS); else -> null }
            else -> when (d) { Direccion.IZQUIERDA -> a(TECLADO, puesto); Direccion.ARRIBA -> a(JUEGOS); else -> null }
        }
    }

    /** El primero de lo encontrado. Nulo si no hay nada. */
    fun resultados(zonas: List<Zona>): Cursor? = listOf(JUEGOS, DEMAS).firstOrNull { zonas.getOrNull(it)?.let { z -> z.total > 0 } == true }?.let { Cursor(it, 0) }
}
