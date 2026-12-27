package com.bisel.launcher.biblioteca

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bisel.launcher.AppInstalada
import com.bisel.launcher.derivado
import com.bisel.launcher.preferencias.RepositorioAjustes
import com.bisel.nucleo.Buscar
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Criba
import com.bisel.nucleo.Escaner
import com.bisel.nucleo.Filtro
import com.bisel.nucleo.Juego
import com.bisel.nucleo.JuegosPc
import com.bisel.nucleo.Listas
import com.bisel.nucleo.Textos
import java.time.LocalDate

/**
 * Qué juegos hay y en qué listas salen. Es el único que cambia los de la consola; de RomM y de los ajustes solo lee.
 *
 * Cada lista depende nada más que de lo que la cambia: los juegos, lo que el usuario ha dicho de ellos o el día. Cómo se pintan
 * no llega hasta aquí. Quien recorre una lista la lee una vez, fuera del bucle.
 */
class Catalogo(
    ajustes: RepositorioAjustes,
    /** Los de RomM que no están entre esos. */
    private val remotos: (List<Juego>) -> List<Juego>,
    private val ano: (Juego) -> Int?,
    /** Emuladores y clientes de PC: se declaran como juegos y no lo son. */
    private val esHerramienta: (AppInstalada) -> Boolean,
    private val reloj: () -> LocalDate = LocalDate::now
) {
    /** Lo encontrado en las carpetas de la consola y cómo estaban. Se cambia todo a la vez: nadie ve los juegos de una búsqueda con las carpetas de otra. */
    class Instantanea(val version: Int, val juegos: List<Juego>, val raices: Collection<Escaner.Raiz>)

    var instantanea by mutableStateOf(Instantanea(0, emptyList(), emptyList()))
        private set
    val locales: List<Juego> get() = instantanea.juegos
    /** Aún no se ha leído lo de la vez anterior. */
    var cargando by mutableStateOf(true)
        private set
    var apps by mutableStateOf<List<AppInstalada>>(emptyList())

    /** Lo de la vez anterior. Si una búsqueda ha llegado antes, manda la búsqueda. */
    suspend fun cargar(leer: suspend () -> List<Juego>) {
        try { val l = leer(); if (instantanea.version == 0) publicar(Escaner.Vuelta(l)) } finally { cargando = false }
    }

    fun publicar(v: Escaner.Vuelta) { instantanea = Instantanea(instantanea.version + 1, v.juegos, v.raices.values) }

    /** Hay carpetas elegidas y no se ve ninguna: la tarjeta está fuera. */
    val sinCarpetas: Boolean get() = instantanea.raices.let { r -> r.isNotEmpty() && r.all { it == Escaner.Raiz.AUSENTE } }

    /** Alguna está, y ninguna se deja leer. */
    val ilegibles: Boolean get() = instantanea.raices.let { r -> Escaner.Raiz.ILEGIBLE in r && Escaner.Raiz.LEIDA !in r }

    private val criba by ajustes.mirar { Criba(favoritos, ocultos, historial, ordenJuegos, ordenCategorias, ocultas, filasInicio) }
    private val titulos by ajustes.mirar { titulos }
    private val conRemotos by ajustes.mirar { rommSinDescargar }
    private val dichos by ajustes.mirar { juegosAndroid }
    private val deWidgets by ajustes.mirar { juegosPs5 }

    private val herramientas by derivado { apps.filter(esHerramienta).mapTo(HashSet()) { it.paquete } }

    fun esJuego(a: AppInstalada): Boolean = dichos[a.paquete] ?: (a.juego && a.paquete !in herramientas)

    val dePs5 by derivado { deWidgets.map { Juego("ps5:${it.widget}", it.nombre, "ps5", "widget-${it.widget}") } }

    /** Los juegos instalados en Android, como los de una consola más. */
    val deAndroid by derivado { apps.filter(::esJuego).map { Juego("${Consolas.ANDROID}:${it.paquete}", it.nombre, Consolas.ANDROID, it.paquete) } }

    /** Todo: lo que hay en la consola y, si se quiere, lo de RomM que no está. */
    val juegos by derivado {
        val aqui = locales
        Listas.conTitulos((if (conRemotos) aqui + remotos(aqui) else aqui) + deAndroid + dePs5, titulos).also { l -> Textos.nombres = l.mapTo(HashSet()) { it.titulo } }
    }

    val porId by derivado { juegos.associateBy { it.id } }

    private val ocultos by ajustes.mirar { ocultos }

    val visibles by derivado { Listas.visibles(juegos, ocultos) }

    val recientes by derivado { Listas.recientes(porId, criba) }

    /** Todas las categorías con contenido, incluidas las ocultas, en el orden elegido. */
    val todas by derivado { Listas.categorias(visibles, recientes, criba, ano) }

    val categoriasVisibles by derivado { criba.ocultas.let { o -> todas.filter { it.id !in o } } }

    /** Los de una categoría que pasan el filtro. */
    fun filtrada(categoria: String, f: Filtro): List<Juego> = todas.firstOrNull { it.id == categoria }?.let { Listas.filtrar(it.juegos, f, criba) }.orEmpty()

    fun filtros(categoria: String, puesto: Filtro): List<Pair<Filtro, Int>> = todas.firstOrNull { it.id == categoria }?.let { Listas.filtros(it, puesto, criba) }.orEmpty()

    val favoritos by derivado { Listas.favoritos(visibles, criba, ano) }

    /** Se guarda porque lo que se calcula con él no se entera solo de que ha pasado la medianoche. */
    var hoy: LocalDate by mutableStateOf(reloj())
        private set

    /** Cierto si ha cambiado el día. */
    fun mirarDia(): Boolean = reloj().let { d -> (d != hoy).also { if (it) hoy = d } }

    val porEmpezar by derivado { Listas.porEmpezar(visibles, criba, hoy.toEpochDay()) }

    val masJugados by derivado { Listas.masJugados(visibles, criba) }

    val dePc by derivado { Listas.porUso(visibles.filter { it.consola == "pc" && !JuegosPc.esStreaming(it.ruta) }, criba) }
    val deStreaming by derivado { Listas.porUso(visibles.filter { it.consola == "pc" && JuegosPc.esStreaming(it.ruta) }, criba) }
    val enPs5 by derivado { Listas.porUso(visibles.filter { it.consola == "ps5" }, criba) }

    private val fichas by derivado { Buscar.Indice(visibles) }

    fun buscar(texto: String): List<Juego> = if (texto.isBlank()) emptyList() else fichas.filtrar(texto)
}
