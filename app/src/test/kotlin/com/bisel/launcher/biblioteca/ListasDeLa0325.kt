package com.bisel.launcher.biblioteca

import com.bisel.launcher.Ajustes
import com.bisel.nucleo.Buscar
import com.bisel.nucleo.Categoria
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Escaner
import com.bisel.nucleo.FilaInicio
import com.bisel.nucleo.Filtro
import com.bisel.nucleo.Juego
import com.bisel.nucleo.JuegosPc
import com.bisel.nucleo.OrdenJuegos

/**
 * Las listas tal y como las hacía Estado en la 0.3.25, copiadas para compararlas con las de ahora. No se arreglan ni se
 * mejoran: son la referencia. Las que usaban `menores` y `porTitulo` van aquí con la ordenación completa que resumen.
 */
class ListasDeLa0325(locales: List<Juego>, remotos: List<Juego>, private val a: Ajustes, private val dia: Long, private val ano: (Juego) -> Int?) {
    private val titulo = compareBy<Juego> { Escaner.claveOrden(it.titulo) }

    val juegos = ((if (a.rommSinDescargar) locales + remotos else locales)).map { j -> a.titulos[j.id]?.let { j.copy(titulo = it) } ?: j }
    val porId = juegos.associateBy { it.id }
    val visibles = juegos.filter { it.id !in a.ocultos }
    val recientes = a.historial.entries.filter { e -> porId[e.key]?.let { it.remoto == null && it.id !in a.ocultos } == true }.sortedBy { -it.value.ultima }.take(24).mapNotNull { porId[it.key] }

    private fun ordenar(js: List<Juego>): List<Juego> {
        val c = when (a.ordenJuegos) {
            OrdenJuegos.TITULO -> titulo
            OrdenJuegos.RECIENTE -> compareByDescending<Juego> { a.historial[it.id]?.ultima ?: 0L }.then(titulo)
            OrdenJuegos.TIEMPO -> compareByDescending<Juego> { a.historial[it.id]?.total ?: 0 }.then(titulo)
            OrdenJuegos.ANO -> compareBy<Juego> { ano(it) ?: 9999 }.then(titulo)
        }
        return js.sortedWith(compareBy<Juego> { it.remoto != null }.then(c))
    }

    val todas: List<Categoria> = run {
        val porConsola = visibles.groupBy { it.consola }
        val base = buildList {
            if (recientes.isNotEmpty()) add(Categoria("recientes", "Seguir jugando", "Recientes", recientes))
            val fav = visibles.filter { it.id in a.favoritos }
            if (fav.isNotEmpty()) add(Categoria("favoritos", "Favoritos", "Favoritos", ordenar(fav)))
            Consolas.todas.forEach { c -> porConsola[c.id]?.let { add(Categoria(c.id, c.nombre, c.corto, ordenar(it))) } }
        }
        val orden = a.ordenCategorias
        if (orden.isEmpty()) base else base.withIndex().sortedBy { (i, c) -> orden.indexOf(c.id).let { if (it < 0) 1000 + i else it } }.map { it.value }
    }
    val categoriasVisibles = todas.filter { it.id !in a.ocultas }
    val filaFavoritos = if (FilaInicio.FAVORITOS !in a.filasInicio || "favoritos" in a.ocultas) emptyList() else ordenar(visibles.filter { it.id in a.favoritos }).take(16)
    val filaEmpezar = if (FilaInicio.EMPEZAR !in a.filasInicio) emptyList() else
        visibles.filter { it.remoto == null && it.id !in a.historial && it.consola != Consolas.ANDROID }.sortedBy { ((it.id.hashCode() * 31L + dia * 7_919L).hashCode() * -1_640_531_527).toLong() }.take(16)
    val filaMas = if (FilaInicio.MAS !in a.filasInicio) emptyList() else visibles.filter { (a.historial[it.id]?.total ?: 0) > 0 }.sortedBy { -(a.historial[it.id]?.total ?: 0).toLong() }.take(16)

    private fun pasa(j: Juego, f: Filtro) = when (f) {
        Filtro.TODOS -> true
        Filtro.AQUI -> j.remoto == null
        Filtro.RECIENTES -> j.id in a.historial
        Filtro.FAVORITOS -> j.id in a.favoritos
        Filtro.EMPEZAR -> j.id !in a.historial && j.remoto == null
    }

    fun filtrada(categoria: String, f: Filtro) = todas.firstOrNull { it.id == categoria }?.juegos.orEmpty().let { l -> l.filter { pasa(it, f) }.ifEmpty { l } }

    fun filtros(categoria: String, puesto: Filtro): List<Pair<Filtro, Int>> {
        val todos = todas.firstOrNull { it.id == categoria }?.juegos ?: return emptyList()
        val l = Filtro.entries.filter { it != Filtro.FAVORITOS || categoria != "favoritos" }.map { f -> f to todos.count { pasa(it, f) } }.filter { (f, n) -> f == Filtro.TODOS || f == puesto || n in 1 until todos.size }
        return if (l.size > 1) l else emptyList()
    }

    private fun porUso(js: List<Juego>) = js.sortedWith(compareByDescending<Juego> { a.historial[it.id]?.ultima ?: 0L }.then(titulo))
    val juegosPc = porUso(visibles.filter { it.consola == "pc" && !JuegosPc.esStreaming(it.ruta) })
    val juegosStreaming = porUso(visibles.filter { it.consola == "pc" && JuegosPc.esStreaming(it.ruta) })

    private val signos = Regex("[^a-z0-9]+")

    fun buscar(consulta: String): List<Juego> {
        val q = Buscar.llano(consulta).split(signos).filter { it.isNotEmpty() }
        if (q.isEmpty()) return emptyList()
        val junto = q.joinToString("")
        return visibles.mapNotNull { j ->
            val p = Buscar.llano(j.titulo).split(signos).filter { it.isNotEmpty() }
            val seguido = p.joinToString("")
            val puntos = when {
                seguido.startsWith(junto) -> 0
                q.all { t -> p.any { it.startsWith(t) } } -> 1
                junto.length >= 2 && p.joinToString("") { it.take(1) }.startsWith(junto) -> 2
                q.all { it in seguido } -> 3
                else -> return@mapNotNull null
            }
            j to puntos
        }.sortedWith(compareBy({ it.second }, { Escaner.claveOrden(it.first.titulo) })).take(60).map { it.first }
    }
}
