package com.bisel.nucleo

enum class OrdenJuegos(val nombre: String) { TITULO("Por título"), RECIENTE("Último jugado"), TIEMPO("Más jugado"), ANO("Por año") }

/** Las filas del inicio, además de Seguir jugando y Consolas. */
enum class FilaInicio(val nombre: String, val lema: String) {
    FAVORITOS("Favoritos", "Los que has marcado con X."), EMPEZAR("Por empezar", "Unos cuantos que aún no has abierto. Cambian cada día."), MAS("Más jugados", "A los que has dedicado más tiempo.")
}

/** Qué juegos de una consola se ven. */
enum class Filtro(val nombre: String) { TODOS("Todos"), AQUI("En la consola"), RECIENTES("Jugados"), FAVORITOS("Favoritos"), EMPEZAR("Sin empezar") }

/** Una consola con juegos, o una agrupación como Favoritos. */
data class Categoria(val id: String, val nombre: String, val corto: String, val juegos: List<Juego>)

/** Cuándo se jugó por última vez y cuántos minutos en total. */
interface Jugado {
    val ultima: Long
    val total: Int
}

/** De lo que ha elegido el usuario, lo que decide qué juegos hay en cada lista y en qué orden. */
data class Criba(
    val favoritos: Set<String> = emptySet(), val ocultos: Set<String> = emptySet(), val historial: Map<String, Jugado> = emptyMap(), val orden: OrdenJuegos = OrdenJuegos.TITULO,
    val ordenCategorias: List<String> = emptyList(), /** Categorías que no se ven. */ val ocultas: Set<String> = emptySet(), val filas: Set<FilaInicio> = emptySet()
)

/**
 * Las listas de la biblioteca, calculadas a partir de los juegos y de la [Criba]. No guarda nada ni sabe quién las dibuja.
 * A igualdad manda el orden en que llegan los juegos, así que con lo mismo sale siempre lo mismo.
 */
object Listas {
    const val RECIENTES = "recientes"
    const val FAVORITOS = "favoritos"
    /** Cuántos caben en una fila del inicio, y cuántos en la categoría de lo reciente. */
    const val TOPE_FILA = 16
    const val TOPE_RECIENTES = 24

    fun conTitulos(juegos: List<Juego>, titulos: Map<String, String>): List<Juego> = juegos.map { j -> titulos[j.id]?.let { j.copy(titulo = it) } ?: j }

    fun visibles(juegos: List<Juego>, ocultos: Set<String>): List<Juego> = juegos.filter { it.id !in ocultos }

    fun recientes(porId: Map<String, Juego>, c: Criba): List<Juego> =
        c.historial.entries.filter { e -> porId[e.key]?.let { it.remoto == null && it.id !in c.ocultos } == true }.menores(TOPE_RECIENTES) { -it.value.ultima }.mapNotNull { porId[it.key] }

    /** Primero lo que ya está en la consola. [ano] solo se pregunta si se ordena por año. */
    fun ordenar(js: List<Juego>, c: Criba, ano: (Juego) -> Int?): List<Juego> {
        val titulo = porTitulo()
        val historial = c.historial
        val criterio = when (c.orden) {
            OrdenJuegos.TITULO -> titulo
            OrdenJuegos.RECIENTE -> compareByDescending<Juego> { historial[it.id]?.ultima ?: 0L }.then(titulo)
            OrdenJuegos.TIEMPO -> compareByDescending<Juego> { historial[it.id]?.total ?: 0 }.then(titulo)
            OrdenJuegos.ANO -> HashMap<String, Int>().let { anos -> compareBy<Juego> { j -> anos.getOrPut(j.id) { ano(j) ?: 9999 } }.then(titulo) }
        }
        return js.sortedWith(compareBy<Juego> { it.remoto != null }.then(criterio))
    }

    /** Todas las que tienen algo, también las que no se ven, en el orden elegido. */
    fun categorias(visibles: List<Juego>, recientes: List<Juego>, c: Criba, ano: (Juego) -> Int?): List<Categoria> {
        val porConsola = visibles.groupBy { it.consola }
        val base = buildList {
            if (recientes.isNotEmpty()) add(Categoria(RECIENTES, "Seguir jugando", "Recientes", recientes))
            val fav = visibles.filter { it.id in c.favoritos }
            if (fav.isNotEmpty()) add(Categoria(FAVORITOS, "Favoritos", "Favoritos", ordenar(fav, c, ano)))
            Consolas.todas.forEach { k -> porConsola[k.id]?.let { add(Categoria(k.id, k.nombre, k.corto, ordenar(it, c, ano))) } }
        }
        val orden = c.ordenCategorias
        return if (orden.isEmpty()) base else base.withIndex().sortedBy { (i, k) -> orden.indexOf(k.id).let { if (it < 0) 1000 + i else it } }.map { it.value }
    }

    fun favoritos(visibles: List<Juego>, c: Criba, ano: (Juego) -> Int?): List<Juego> =
        if (FilaInicio.FAVORITOS !in c.filas || FAVORITOS in c.ocultas) emptyList() else ordenar(visibles.filter { it.id in c.favoritos }, c, ano).take(TOPE_FILA)

    /** El mismo [dia] salen los mismos; al siguiente, otros. */
    fun porEmpezar(visibles: List<Juego>, c: Criba, dia: Long): List<Juego> =
        if (FilaInicio.EMPEZAR !in c.filas) emptyList()
        else visibles.filter { it.remoto == null && it.id !in c.historial && it.consola != Consolas.ANDROID }.menores(TOPE_FILA) { ((it.id.hashCode() * 31L + dia * 7_919L).hashCode() * -1_640_531_527).toLong() }

    fun masJugados(visibles: List<Juego>, c: Criba): List<Juego> =
        if (FilaInicio.MAS !in c.filas) emptyList() else visibles.filter { (c.historial[it.id]?.total ?: 0) > 0 }.menores(TOPE_FILA) { -(c.historial[it.id]?.total ?: 0).toLong() }

    /** Lo último que se ha usado, delante: PC, Streaming y PS5. */
    fun porUso(js: List<Juego>, c: Criba): List<Juego> = js.sortedWith(compareByDescending<Juego> { c.historial[it.id]?.ultima ?: 0L }.then(porTitulo()))

    fun pasa(j: Juego, f: Filtro, c: Criba): Boolean = when (f) {
        Filtro.TODOS -> true
        Filtro.AQUI -> j.remoto == null
        Filtro.RECIENTES -> j.id in c.historial
        Filtro.FAVORITOS -> j.id in c.favoritos
        Filtro.EMPEZAR -> j.id !in c.historial && j.remoto == null
    }

    /** Un filtro que no deja nada, por ejemplo tras quitar el último favorito, no vacía la lista. */
    fun filtrar(juegos: List<Juego>, f: Filtro, c: Criba): List<Juego> = juegos.filter { pasa(it, f, c) }.ifEmpty { juegos }

    /** Los filtros que dejarían algo a la vista y no lo dejarían todo, con cuántos juegos. El [puesto] se queda. */
    fun filtros(k: Categoria, puesto: Filtro, c: Criba): List<Pair<Filtro, Int>> {
        val l = Filtro.entries.filter { it != Filtro.FAVORITOS || k.id != FAVORITOS }.map { f -> f to k.juegos.count { pasa(it, f, c) } }
            .filter { (f, n) -> f == Filtro.TODOS || f == puesto || n in 1 until k.juegos.size }
        return if (l.size > 1) l else emptyList()
    }
}
