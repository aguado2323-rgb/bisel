package com.bisel.nucleo

enum class Direccion { ARRIBA, ABAJO, IZQUIERDA, DERECHA }

/** Cómo se recorre una rejilla que no cabe entera en pantalla. */
enum class Desplazamiento { VERTICAL, HORIZONTAL, PAGINAS }

/**
 * Un bloque de elementos en pantalla: una fila, una lista o una rejilla. [columnas] y [filas] son las
 * que se ven a la vez; el resto se alcanza desplazando.
 */
data class Zona(
    val nombre: String,
    val total: Int,
    val columnas: Int,
    val filas: Int = 1,
    val flujo: Desplazamiento = Desplazamiento.VERTICAL
) {
    private val c get() = columnas.coerceAtLeast(1)
    private val f get() = filas.coerceAtLeast(1)
    val porPagina get() = c * f

    fun x(i: Int) = when (flujo) {
        Desplazamiento.VERTICAL -> i % c
        Desplazamiento.HORIZONTAL -> i / f
        Desplazamiento.PAGINAS -> i / porPagina * c + i % porPagina % c
    }

    fun y(i: Int) = when (flujo) {
        Desplazamiento.VERTICAL -> i / c
        Desplazamiento.HORIZONTAL -> i % f
        Desplazamiento.PAGINAS -> i % porPagina / c
    }

    /** Índice de la casilla, exista o no el elemento. Nulo si queda fuera de la rejilla. */
    fun indice(x: Int, y: Int): Int? = when {
        x < 0 || y < 0 -> null
        flujo == Desplazamiento.VERTICAL -> if (x < c) y * c + x else null
        y >= f -> null
        flujo == Desplazamiento.HORIZONTAL -> x * f + y
        else -> x / c * porPagina + y * c + x % c
    }

    val ultimaX get() = if (total == 0) 0 else if (flujo == Desplazamiento.VERTICAL) minOf(c, total) - 1 else (0 until total).maxOf(::x)
    val ultimaY get() = if (total == 0) 0 else if (flujo == Desplazamiento.VERTICAL) y(total - 1) else minOf(f, total) - 1
}

/**
 * Elemento seleccionado. Vive en el estado de la app y no en el foco de Android: así el mando sigue
 * funcionando aunque el foco del sistema salte de una pantalla a la otra.
 */
data class Cursor(val zona: Int = 0, val indice: Int = 0) {

    fun ajustar(zonas: List<Zona>): Cursor {
        val z = if (zonas.getOrNull(zona)?.let { it.total > 0 } == true) zona else zonas.indexOfFirst { it.total > 0 }
        if (z < 0) return Cursor()
        return Cursor(z, (if (z == zona) indice else 0).coerceIn(0, zonas[z].total - 1))
    }

    fun mover(direccion: Direccion, zonas: List<Zona>): Cursor {
        val aqui = ajustar(zonas)
        val z = zonas.getOrNull(aqui.zona) ?: return aqui
        if (z.total == 0) return aqui
        val x = z.x(aqui.indice)
        val y = z.y(aqui.indice)
        fun en(nx: Int, ny: Int) = z.indice(nx, ny)?.takeIf { it < z.total }?.let { aqui.copy(indice = it) }
        return when (direccion) {
            Direccion.IZQUIERDA -> en(x - 1, y) ?: aqui
            Direccion.DERECHA -> en(x + 1, y) ?: if (z.flujo != Desplazamiento.VERTICAL && x < z.ultimaX) aqui.copy(indice = z.total - 1) else aqui
            Direccion.ARRIBA -> en(x, y - 1) ?: saltar(aqui, z, x, zonas, -1)
            Direccion.ABAJO -> en(x, y + 1)
                ?: if (z.flujo == Desplazamiento.VERTICAL && y < z.ultimaY) aqui.copy(indice = z.total - 1) else saltar(aqui, z, x, zonas, 1)
        }
    }

    /** Pasa a la zona vecina con elementos, conservando la posición horizontal aproximada. */
    private fun saltar(aqui: Cursor, z: Zona, x: Int, zonas: List<Zona>, paso: Int): Cursor {
        var n = aqui.zona + paso
        while (n in zonas.indices && zonas[n].total == 0) n += paso
        val d = zonas.getOrNull(n) ?: return aqui
        val ancho = minOf(z.ultimaX, z.columnas.coerceAtLeast(1) - 1)
        val lugar = if (ancho <= 0) 0.0 else (x % z.columnas.coerceAtLeast(1)).toDouble() / ancho
        val dx = Math.round(lugar.coerceAtMost(1.0) * minOf(d.ultimaX, d.columnas.coerceAtLeast(1) - 1)).toInt()
        val dy = if (paso > 0) 0 else d.ultimaY
        return Cursor(n, (d.indice(dx, dy) ?: 0).coerceAtMost(d.total - 1))
    }
}
