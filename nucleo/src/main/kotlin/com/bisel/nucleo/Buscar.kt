package com.bisel.nucleo

import java.text.Normalizer

/** Comparación de títulos escritos de formas distintas: acentos, artículos, números romanos y signos. */
object Buscar {
    private val marcas = Regex("\\p{Mn}+")
    private val signos = Regex("[^a-z0-9]+")
    private val articulos = setOf("the", "a", "an", "el", "la", "los", "las", "le", "les", "of", "de", "del", "and", "y")
    private val romanos = mapOf("ii" to "2", "iii" to "3", "iv" to "4", "v" to "5", "vi" to "6", "vii" to "7", "viii" to "8", "ix" to "9", "x" to "10", "xi" to "11", "xii" to "12", "xiii" to "13")

    fun llano(texto: String): String = Normalizer.normalize(texto.lowercase(), Normalizer.Form.NFD).replace(marcas, "").replace("&", " and ").replace("'", "").replace("’", "")

    fun palabras(texto: String): List<String> = llano(texto).split(signos).filter { it.isNotEmpty() }.map { romanos[it] ?: it }

    /** Clave para comparar: sin artículos ni signos. */
    fun clave(titulo: String): String = palabras(titulo).filter { it !in articulos }.joinToString("").ifEmpty { palabras(titulo).joinToString("") }

    /** De 0 a 1. Los números pesan: "Juego 2" y "Juego 3" no son el mismo juego. */
    fun parecido(a: String, b: String): Double {
        if (clave(a) == clave(b)) return 1.0
        val x = palabras(a).filter { it !in articulos }
        val y = palabras(b).filter { it !in articulos }
        if (x.isEmpty() || y.isEmpty()) return 0.0
        val numerosX = x.filter { it.all(Char::isDigit) }.toSet()
        val numerosY = y.filter { it.all(Char::isDigit) }.toSet()
        val comunes = x.toSet().intersect(y.toSet()).size
        val base = 2.0 * comunes / (x.toSet().size + y.toSet().size)
        return if (numerosX != numerosY) base * .6 else base
    }

    /** El candidato que mejor encaja, si alguno encaja de verdad. */
    fun <T> mejor(titulo: String, candidatos: List<T>, minimo: Double = .72, nombre: (T) -> String): T? =
        candidatos.map { it to parecido(titulo, nombre(it)) }.filter { it.second >= minimo }.maxByOrNull { it.second }?.first

    /**
     * Búsqueda en la biblioteca mientras se escribe. Primero lo que empieza igual, luego lo que tiene
     * alguna palabra que empieza así, luego las iniciales y al final lo que lo contiene.
     */
    fun filtrar(consulta: String, juegos: List<Juego>, limite: Int = 60): List<Juego> {
        val q = llano(consulta).split(signos).filter { it.isNotEmpty() }
        if (q.isEmpty()) return emptyList()
        val junto = q.joinToString("")
        return juegos.mapNotNull { j ->
            val p = llano(j.titulo).split(signos).filter { it.isNotEmpty() }
            val seguido = p.joinToString("")
            val puntos = when {
                seguido.startsWith(junto) -> 0
                q.all { t -> p.any { it.startsWith(t) } } -> 1
                junto.length >= 2 && p.joinToString("") { it.take(1) }.startsWith(junto) -> 2
                q.all { it in seguido } -> 3
                else -> return@mapNotNull null
            }
            j to puntos
        }.sortedWith(compareBy({ it.second }, { Escaner.claveOrden(it.first.titulo) })).take(limite).map { it.first }
    }
}
