package com.bisel.launcher.navegacion

import com.bisel.nucleo.Cursor
import com.bisel.nucleo.Direccion
import com.bisel.nucleo.Zona

/**
 * Por dónde se va en la búsqueda, que encuentra lo mismo con una y con dos pantallas. Las zonas van en el orden de siempre: juegos,
 * teclado, lo demás y últimas. Cambia el sitio que hay: [paso], con el teclado a un lado, y [apilado], con el teclado debajo.
 */
object CaminoBuscar {
    const val JUEGOS = 0
    const val TECLADO = 1
    const val DEMAS = 2
    const val ULTIMAS = 3

    /** A la izquierda el teclado y debajo las últimas; a la derecha los juegos y debajo lo demás. Nulo si no hay adónde. [puesto]: dónde se dejó el teclado. */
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

    /**
     * En la pantalla de las listas, cuando el arte va en la otra: encima del teclado, los juegos y a su derecha lo demás. Las últimas
     * ocupan ese sitio mientras no hay nada escrito.
     */
    fun apilado(d: Direccion, zonas: List<Zona>, aqui: Cursor, puesto: (Int) -> Int): Cursor? {
        val z = zonas[aqui.zona]
        Cursor(0, aqui.indice).mover(d, listOf(z)).takeIf { it.indice != aqui.indice }?.let { return Cursor(aqui.zona, it.indice) }
        fun a(zona: Int, i: Int = puesto(zona)) = if (zonas[zona].total > 0) Cursor(zona, i.coerceIn(0, zonas[zona].total - 1)) else null
        return when (aqui.zona) {
            TECLADO -> if (d != Direccion.ARRIBA) null else {
                val lado = z.x(aqui.indice) * 2 >= z.columnas
                a(ULTIMAS, z.x(aqui.indice) * zonas[ULTIMAS].columnas / z.columnas) ?: if (lado) a(DEMAS, 0) ?: a(JUEGOS) else a(JUEGOS) ?: a(DEMAS, 0)
            }
            JUEGOS -> when (d) { Direccion.ABAJO -> a(TECLADO); Direccion.DERECHA -> a(DEMAS, 0); else -> null }
            DEMAS -> when (d) { Direccion.ABAJO -> a(TECLADO); Direccion.IZQUIERDA -> a(JUEGOS) ?: a(TECLADO); else -> null }
            else -> if (d == Direccion.ABAJO) a(TECLADO) else null
        }
    }

    /** El primero de lo encontrado. Nulo si no hay nada. */
    fun resultados(zonas: List<Zona>): Cursor? = listOf(JUEGOS, DEMAS).firstOrNull { zonas.getOrNull(it)?.let { z -> z.total > 0 } == true }?.let { Cursor(it, 0) }
}
