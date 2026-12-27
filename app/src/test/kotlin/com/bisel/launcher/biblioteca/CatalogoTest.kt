package com.bisel.launcher.biblioteca

import com.bisel.launcher.Acento
import com.bisel.launcher.Ajustes
import com.bisel.launcher.AppInstalada
import com.bisel.launcher.JuegoPs5
import com.bisel.launcher.Registro
import com.bisel.launcher.enCarpeta
import com.bisel.launcher.preferencias.DiscoAjustes
import com.bisel.launcher.preferencias.RepositorioAjustes
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Datos
import com.bisel.nucleo.Escaner
import com.bisel.nucleo.FilaInicio
import com.bisel.nucleo.Filtro
import com.bisel.nucleo.Juego
import com.bisel.nucleo.JuegoRomm
import com.bisel.nucleo.OrdenJuegos
import java.io.File
import java.time.LocalDate
import kotlin.random.Random
import kotlin.system.measureNanoTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield

class CatalogoTest {
    private class EnMemoria(var a: Ajustes) : DiscoAjustes {
        override fun leer() = a
        override fun guardar(a: Ajustes, conCalma: Boolean) { this.a = a }
        override fun urgir() {}
        override suspend fun confirmar(plazo: Long) = true
    }

    private val palabras = "The El La Super Final Metal Gran Áurea Ñandú Dragon Quest Ring Zero Fantasy Gear Turismo Edición Pokémon's 2 III & Wars".split(' ')
    private val consolas = listOf("psp", "ps2", "gba", "snes", "switch", "pc")

    /** Muchos títulos se repiten: ahí es donde se ve si los empates siguen en su sitio. */
    private fun locales(n: Int, r: Random) = List(n) { i ->
        val k = consolas[r.nextInt(consolas.size)]
        Juego("$k:$i.iso", List(1 + r.nextInt(4)) { palabras[r.nextInt(palabras.size)] }.joinToString(" "), k, "/r${i % 3}/$k/$i.${if (k == "pc" && i % 2 == 0) "art" else "iso"}")
    }

    private fun remotos(n: Int, r: Random) = List(n) { i ->
        val k = consolas[r.nextInt(consolas.size)]; val t = List(2) { palabras[r.nextInt(palabras.size)] }.joinToString(" ")
        Juego("$k:r$i.iso", t, k, "r$i.iso", remoto = JuegoRomm(i, k, "r$i.iso", t, 1, false, Datos()))
    }

    private fun ajustes(js: List<Juego>, orden: OrdenJuegos, r: Random): Ajustes {
        fun unos(parte: Int) = js.filter { r.nextInt(parte) == 0 }.map { it.id }
        return Ajustes(
            favoritos = unos(9).toSet(), ocultos = unos(15).toSet(), titulos = unos(12).associateWith { "Zz ${it.hashCode() % 5}" },
            // Pocos valores distintos, para que haya empates también aquí, y uno que ya no existe.
            historial = unos(4).associateWith { Registro(r.nextInt(40).toLong(), r.nextInt(6), if (r.nextBoolean()) mapOf("otra" to r.nextInt(5)) else emptyMap()) } + ("psp:no está" to Registro(99, 9)),
            ordenJuegos = orden, ordenCategorias = if (r.nextBoolean()) listOf("snes", "favoritos", "psp") else emptyList(), ocultas = if (r.nextInt(3) == 0) setOf("gba", "favoritos") else emptySet(),
            rommSinDescargar = r.nextInt(4) != 0, filasInicio = FilaInicio.entries.toSet()
        )
    }

    private class Banco(a: Ajustes, var remotos: List<Juego> = emptyList(), val ano: (Juego) -> Int? = { null }) {
        val repositorio = RepositorioAjustes(EnMemoria(a))
        var dia: LocalDate = LocalDate.of(2026, 12, 27)
        var uniones = 0
        val catalogo = Catalogo(repositorio, { uniones++; remotos }, ano, { it.paquete == "emulador" }, { dia })
    }

    private fun ids(js: List<Juego>) = js.map { it.id }

    /** La misma lista, en el mismo orden y con los mismos juegos que la 0.3.25. */
    @Test
    fun listasComoLasDeAntes() {
        for (n in listOf(0, 1, 1_000, 10_000)) for (orden in OrdenJuegos.entries) {
            val r = Random(n * 31 + orden.ordinal)
            val aqui = locales(n, r); val alli = remotos(n / 5, r)
            val a = ajustes(aqui + alli, orden, r)
            val ano = { j: Juego -> (j.id.hashCode() and 15).takeIf { it != 0 }?.plus(1990) }
            val b = Banco(a, alli, ano); val c = b.catalogo
            c.publicar(Escaner.Vuelta(aqui))
            for (dia in 0L..1L) {
                b.dia = LocalDate.of(2026, 12, 27).plusDays(dia); assertEquals(dia == 1L, c.mirarDia())
                val v = ListasDeLa0325(aqui, alli, a, b.dia.toEpochDay(), ano)
                val que = "$n juegos, $orden, día $dia"
                assertEquals(v.juegos, c.juegos, que); assertEquals(v.porId.keys.toList(), c.porId.keys.toList(), que); assertEquals(v.visibles, c.visibles, que)
                assertEquals(ids(v.recientes), ids(c.recientes), que)
                assertEquals(v.todas, c.todas, que); assertEquals(v.categoriasVisibles, c.categoriasVisibles, que)
                assertEquals(ids(v.filaFavoritos), ids(c.favoritos), que); assertEquals(ids(v.filaEmpezar), ids(c.porEmpezar), que); assertEquals(ids(v.filaMas), ids(c.masJugados), que)
                assertEquals(ids(v.juegosPc), ids(c.dePc), que); assertEquals(ids(v.juegosStreaming), ids(c.deStreaming), que)
                if (dia == 0L) {
                    for (k in v.todas.map { it.id } + "no está") for (f in Filtro.entries) {
                        assertEquals(ids(v.filtrada(k, f)), ids(c.filtrada(k, f)), "$que, $k, $f"); assertEquals(v.filtros(k, f), c.filtros(k, f), "$que, $k, $f")
                    }
                    for (q in listOf("", "  ", "f", "ff", "gt", "pokemons", "POKÉMON", "the", "gear metal", "aurea", "ñandu", "ran", "2", "&", "ultima no hay", "sf"))
                        assertEquals(ids(v.buscar(q)), ids(c.buscar(q)), "$que, busca «$q»")
                }
            }
        }
    }

    /** Lo que solo cambia el aspecto no rehace ninguna lista, y lo que sí las cambia solo rehace las suyas. */
    @Test
    fun soloSeRehaceLoQueCambia() {
        val r = Random(5); val js = locales(500, r)
        val b = Banco(ajustes(js, OrdenJuegos.TITULO, r).copy(rommSinDescargar = true)); val c = b.catalogo
        c.publicar(Escaner.Vuelta(js))
        val juegos = c.juegos; val todas = c.todas; val uniones = b.uniones
        b.repositorio.cambiar { copy(letra = letra + 5, grosor = grosor + 1, acento = Acento.entries.last()) }
        b.repositorio.cambiar { copy(notas = mapOf("a" to "b")) }
        assertSame(juegos, c.juegos); assertSame(todas, c.todas)
        b.repositorio.cambiar { copy(favoritos = favoritos + js.last().id) }
        assertSame(juegos, c.juegos); assertNotSame(todas, c.todas)
        assertTrue(js.last().id in ids(c.todas.first { it.id == "favoritos" }.juegos) || js.last().id in b.repositorio.valor.ocultos)
        assertEquals(uniones, b.uniones)
        b.repositorio.cambiar { copy(titulos = mapOf(js[0].id to "Otro")) }
        assertEquals("Otro", c.porId.getValue(js[0].id).titulo)
    }

    /** Lo guardado de la vez anterior llega tarde: ya hay una búsqueda, y no se vuelve atrás. */
    @Test
    fun loGuardadoNoTapaLoRecien() = runBlocking {
        val r = Random(1); val viejo = locales(3, r); val nuevo = locales(5, r)
        val c = Banco(Ajustes()).catalogo
        assertTrue(c.cargando)
        val llega = CompletableDeferred<List<Juego>>()
        val carga = async { c.cargar { llega.await() } }
        yield()
        c.publicar(Escaner.Vuelta(nuevo)); llega.complete(viejo); carga.await()
        assertEquals(nuevo, c.locales); assertEquals(1, c.instantanea.version); assertFalse(c.cargando)
        // Y si no se puede leer, no se queda esperando.
        val d = Banco(Ajustes()).catalogo
        assertTrue(runCatching { d.cargar { error("roto") } }.isFailure); assertFalse(d.cargando); assertTrue(d.locales.isEmpty())
    }

    /** Tres carpetas, una es la tarjeta. Se va, vuelve, y los juegos son los mismos. */
    @Test
    fun laTarjetaSeVaYVuelve() = enCarpeta { dir ->
        val raices = listOf("interna", "tarjeta", "otra").map { File(dir, it) }
        raices.forEachIndexed { i, d -> File(d, "PSP").mkdirs(); File(d, "PSP/Mismo.iso").writeText("$i"); File(d, "PSP/Solo $i.iso").writeText("$i") }
        val b = Banco(Ajustes()); val c = b.catalogo
        fun buscar(rs: List<File> = raices) = c.publicar(Escaner.mirar(rs, c.locales))
        buscar()
        val antes = c.locales; assertEquals(6, antes.map { it.id }.toSet().size)
        b.repositorio.cambiar { copy(favoritos = setOf(antes.first { "/tarjeta/" in it.ruta }.id)) }
        val lista = c.todas
        repeat(3) { buscar() }
        assertEquals(lista, c.todas); assertEquals(4, c.instantanea.version)
        val fuera = File(dir, "fuera"); assertTrue(raices[1].renameTo(fuera))
        buscar(); assertEquals(lista, c.todas); assertFalse(c.sinCarpetas); assertFalse(c.ilegibles)
        assertTrue(fuera.renameTo(raices[1])); buscar(raices.reversed())
        assertEquals(lista, c.todas)
    }

    @Test
    fun faltaNoSeLeeOEstaVacia() = enCarpeta { dir ->
        val vacia = File(dir, "vacia").apply { mkdirs() }; val ausente = File(dir, "ausente"); val ciega = File(dir, "ciega").apply { mkdirs() }
        val c = Banco(Ajustes()).catalogo
        fun con(vararg r: File) = c.publicar(Escaner.mirar(r.toList(), listar = { if (it == ciega) null else it.listFiles() })).let { c.sinCarpetas to c.ilegibles }
        assertEquals(false to false, con()); assertEquals(false to false, con(vacia)); assertEquals(true to false, con(ausente)); assertEquals(false to true, con(ciega))
        assertEquals(false to true, con(ciega, ausente)); assertEquals(false to false, con(ciega, vacia)); assertEquals(false to false, con(ausente, vacia))
    }

    /** RomM contesta cuando la biblioteca ya se está viendo. */
    @Test
    fun losRemotosLleganDespues() {
        val r = Random(3); val js = locales(50, r)
        val sinRed = Banco(Ajustes(rommSinDescargar = false), remotos(5, r)).also { it.catalogo.publicar(Escaner.Vuelta(js)) }
        assertEquals(js, sinRed.catalogo.juegos)
        sinRed.repositorio.cambiar { copy(rommSinDescargar = true) }
        assertEquals(55, sinRed.catalogo.juegos.size); assertEquals(js, sinRed.catalogo.juegos.take(50))
    }

    @Test
    fun appsYJuegosDePs5() {
        val b = Banco(Ajustes(juegosPs5 = listOf(JuegoPs5(4, "Astro")), juegosAndroid = mapOf("si" to true, "no" to false)))
        b.catalogo.apps = listOf(AppInstalada("si", "", "Sí", false), AppInstalada("no", "", "No", true), AppInstalada("emulador", "", "E", true), AppInstalada("juego", "", "J", true), AppInstalada("app", "", "A", false))
        assertEquals(listOf("${Consolas.ANDROID}:si", "${Consolas.ANDROID}:juego", "ps5:4"), ids(b.catalogo.juegos))
        assertEquals(listOf("ps5:4"), ids(b.catalogo.enPs5))
        assertNotEquals(b.catalogo.todas.size, 0)
    }

    /** Cuánto se tarda con diez mil. Solo se escribe: una máquina cargada no puede hacer fallar una versión. */
    @Test
    fun tiempos() {
        val r = Random(8); val js = locales(10_000, r); val a = ajustes(js, OrdenJuegos.TITULO, r)
        val teclas = listOf("f", "fi", "fin", "fina", "final")
        fun mejor(f: () -> Unit) = (1..7).minOf { measureNanoTime(f) } / 1_000_000.0
        val b = Banco(a, emptyList()); val c = b.catalogo; c.publicar(Escaner.Vuelta(js)); c.todas; c.buscar("x")
        val v = ListasDeLa0325(js, emptyList(), a, 0) { null }
        println("MEDIDA 10000 juegos: primera lista antes %.1f ms, ahora %.1f ms; escribir «final» antes %.1f ms, ahora %.1f ms; preparar la búsqueda %.1f ms".format(
            mejor { ListasDeLa0325(js, emptyList(), a, 0) { null } }, mejor { c.publicar(Escaner.Vuelta(js)); c.categoriasVisibles },
            mejor { teclas.forEach { v.buscar(it) } }, mejor { teclas.forEach { c.buscar(it) } }, mejor { com.bisel.nucleo.Buscar.Indice(js) }))
    }
}
