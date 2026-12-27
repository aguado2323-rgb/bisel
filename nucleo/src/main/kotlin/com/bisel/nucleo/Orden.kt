package com.bisel.nucleo

/** Los [n] primeros que daría `sortedBy(clave)`, con los mismos empates, sin ordenar los demás: de miles de juegos se enseñan dieciséis. */
inline fun <T> Iterable<T>.menores(n: Int, clave: (T) -> Long): List<T> {
    if (n <= 0) return emptyList()
    val l = ArrayList<T>(n + 1)
    val claves = LongArray(n + 1)
    for (x in this) {
        val c = clave(x)
        if (l.size == n && c >= claves[n - 1]) continue
        // Detrás de los que valen lo mismo: a igual clave, manda el orden en que llegan.
        var i = l.size
        while (i > 0 && claves[i - 1] > c) { claves[i] = claves[i - 1]; i-- }
        claves[i] = c
        l.add(i, x)
        if (l.size > n) l.removeAt(n)
    }
    return l
}

/** Por título, sin tener en cuenta el artículo. Vale para ordenar una vez: apunta la clave de cada título, que al comparar se pide muchas veces. */
fun porTitulo(): Comparator<Juego> {
    val claves = HashMap<String, String>()
    return compareBy { j -> claves.getOrPut(j.titulo) { Escaner.claveOrden(j.titulo) } }
}
