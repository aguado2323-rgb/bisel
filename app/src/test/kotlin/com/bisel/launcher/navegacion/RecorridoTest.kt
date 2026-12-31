package com.bisel.launcher.navegacion

import com.bisel.launcher.Vista
import com.bisel.nucleo.Cursor
import com.bisel.nucleo.Direccion
import com.bisel.nucleo.Zona
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Una casa de mentira: cada vista tiene zonas y cada zona, una lista de identidades. */
private class Casa : Contenido {
    val hay = HashMap<Vista, LinkedHashMap<String, List<String>>>()
    val entradas = mutableListOf<Vista>()

    fun pon(v: Vista, vararg zonas: Pair<String, List<String>>) { hay[v] = linkedMapOf(*zonas) }
    override fun zonas(v: Vista) = hay[v].orEmpty().map { (n, l) -> Zona(n, l.size, 1, 4) }
    override fun idDe(zona: String, i: Int, v: Vista) = hay[v]?.get(zona)?.getOrNull(i)
    override fun buscar(z: Zona, id: String, v: Vista) = hay[v]?.get(z.nombre)?.indexOf(id)?.takeIf { it >= 0 }
    override fun alEntrar(v: Vista) { entradas += v }
    var empieza = Cursor()
    var muestra: Pair<Vista, Cursor>? = null
    override fun enMuestra(v: Vista) = muestra?.takeIf { it.first == v }?.second
    override fun entrada(v: Vista) = if (v == Vista.Inicio) empieza else Cursor()
}

class RecorridoTest {
    private val snes = Vista.Carpeta("snes")
    private val casa = Casa().apply {
        pon(Vista.Inicio, "recientes" to listOf("a", "b"), "consolas" to listOf("nes", "snes", "gba"))
        pon(snes, "juegos" to listOf("a", "b", "c", "d"))
        pon(Vista.Buscar, "encontrados" to listOf("c", "d"), "teclas" to List(40) { "t$it" })
        "abcd".forEach { pon(Vista.Ficha("$it"), "acciones" to listOf("jugar", "favorito", "borrar")) }
    }
    private val r = Recorrido(Vista.Inicio, casa)
    private val siempre = { _: Vista -> true }

    private fun elegido() = r.zonaActual()?.let { (z, i) -> casa.idDe(z, i, r.vista) }

    private fun hastaLaFichaDeC() {
        r.poner(Cursor(1, 1))
        r.entrar(snes, null)
        r.poner(Cursor(0, 2))
        r.entrar(Vista.Ficha("c"), Cursor())
    }

    @Test
    fun volverDejaElMismoJuegoYLaMismaConsola() {
        hastaLaFichaDeC()
        assertTrue(r.atras(siempre)); assertEquals(snes, r.vista); assertEquals("c", elegido())
        assertTrue(r.atras(siempre)); assertEquals(Vista.Inicio, r.vista); assertEquals("snes", elegido())
        assertFalse(r.atras(siempre)); assertEquals(Vista.Inicio, r.vista)
    }

    /** En Ajustes, la muestra enseña el inicio con otra cosa elegida. Al volver, el inicio está como se dejó. */
    @Test
    fun loQueEnsenaLaMuestraNoMueveLoElegido() {
        r.poner(Cursor(1, 2))
        r.entrar(Vista.Lista("imagenes"), null)
        casa.muestra = Vista.Inicio to Cursor(0, 1)
        assertEquals("recientes" to 1, r.zonaActual(Vista.Inicio))
        assertEquals(-1, r.seleccion("consolas", Vista.Inicio))
        assertTrue(r.atras(siempre))
        assertEquals("gba", elegido())
    }

    /** Se filtra o llega algo nuevo mientras se está en la ficha: se vuelve al mismo juego, no al mismo puesto. */
    @Test
    fun aunqueCambieLaListaSeVuelveAlMismoJuego() {
        hastaLaFichaDeC()
        casa.pon(snes, "juegos" to listOf("nuevo", "otro", "a", "b", "c", "d"))
        r.atras(siempre)
        assertEquals("c", elegido())
        casa.pon(snes, "juegos" to listOf("c"))
        r.recolocar()
        assertEquals("c", elegido())
    }

    @Test
    fun siElJuegoYaNoEstaSeSigueEnSuPuesto() {
        hastaLaFichaDeC()
        casa.pon(snes, "juegos" to listOf("a", "b", "d"))
        r.atras(siempre)
        assertEquals("d", elegido())
        casa.pon(snes, "juegos" to listOf("a"))
        r.recolocar()
        assertEquals("a", elegido())
        casa.pon(snes, "juegos" to emptyList())
        r.recolocar()
        assertNull(r.zonaActual())
    }

    @Test
    fun loQueYaNoExisteSeSaltaAlVolver() { hastaLaFichaDeC(); r.atras { it != snes }; assertEquals(Vista.Inicio, r.vista) }

    /** Buscar, ficha y volver: sigue en los resultados y sobre el mismo. */
    @Test
    fun volverALaBusqueda() {
        r.empezar(Vista.Buscar, Cursor(1, 7), 1)
        assertNull(r.anterior)
        r.poner(Cursor(0, 1))
        r.entrar(Vista.Ficha("d"), Cursor())
        r.atras(siempre)
        assertEquals("encontrados" to 1, r.zonaActual())
        assertEquals(7, r.lugarEn("teclas", Vista.Buscar))
    }

    @Test
    fun unCampoAMediasNoEsUnSitioAlQueVolver() {
        r.entrar(Vista.Escribir, Cursor(0, 3))
        r.entrar(Vista.Lista("red"), Cursor())
        r.atras(siempre)
        assertEquals(Vista.Inicio, r.vista)
    }

    /** Mientras se va, la vista de antes se sigue viendo como estaba. */
    @Test
    fun laQueSeVaConservaSuCursor() { r.poner(Cursor(1, 2)); r.entrar(snes, null); assertEquals(Cursor(1, 2), r.cursorDe(Vista.Inicio)); assertEquals(listOf<Vista>(Vista.Inicio), r.detras(snes)) }

    @Test
    fun pasarDeFichaNoAlargaElCamino() {
        hastaLaFichaDeC()
        r.dejar(snes, "d", 3)
        r.alLado(Vista.Ficha("d"), Cursor(), 1)
        assertTrue(r.lateral)
        r.atras(siempre)
        assertEquals("d", elegido())
    }

    @Test
    fun alCambiarDeZonaSeSigueDondeSeDejo() {
        r.poner(Cursor(1, 2)); r.poner(Cursor(0, 1))
        assertEquals(Cursor(1, 2), r.paso(Direccion.ABAJO))
        assertNull(r.paso(Direccion.IZQUIERDA))
    }

    @Test
    fun unaPaginaParaEnLosBordes() {
        r.poner(Cursor(1, 0))
        assertEquals(Cursor(1, 2), r.pagina(1))
        assertNull(r.pagina(-1))
    }

    /** Un archivo cambia de nombre con su ficha abierta: vista, camino y lo elegido van detrás. */
    @Test
    fun renombrarSigueAlJuego() {
        hastaLaFichaDeC()
        r.poner(Cursor(0, 1))
        casa.pon(Vista.Ficha("c2"), "acciones" to listOf("jugar", "favorito", "borrar"))
        casa.pon(snes, "juegos" to listOf("a", "b", "c2", "d"))
        r.renombrar(mapOf("c" to "c2")) { v -> if (v == Vista.Ficha("c")) Vista.Ficha("c2") else v }
        r.recolocar()
        assertEquals(Vista.Ficha("c2"), r.vista)
        assertEquals("favorito", elegido())
        r.atras(siempre)
        assertEquals("c2", elegido())
    }

    @Test
    fun cambiarLoQuePideUnaVistaNoMueveLoElegido() {
        val portada = Vista.Lista("x"); val otra = Vista.Lista("y")
        casa.pon(portada, "z" to listOf("1", "2")); casa.pon(otra, "z" to listOf("1", "2"))
        r.entrar(portada, Cursor(0, 1)); r.sustituir(otra)
        assertEquals(Cursor(0, 1), r.cursor)
        r.atras(siempre)
        assertEquals(Vista.Inicio, r.vista)
    }

    /** Horas entrando y saliendo de fichas no dejan recuerdos sin fin, y lo último se recuerda. */
    @Test
    fun loRecordadoTieneTope() {
        r.poner(Cursor(1, 1)); r.entrar(snes, null); r.poner(Cursor(0, 2))
        repeat(5_000) { n -> r.entrar(Vista.Ficha("f$n"), Cursor()); r.atras(siempre) }
        assertEquals("c", elegido())
        r.atras(siempre)
        assertEquals("snes", elegido())
        assertFalse(r.conoce(Vista.Ficha("f0")))
    }

    @Test
    fun seAvisaDeCadaEntradaAntesDeMirarQueTiene() { hastaLaFichaDeC(); assertEquals(listOf(snes, Vista.Ficha("c")), casa.entradas) }

    /** Al abrir no hay juegos todavía. En cuanto llegan se empieza donde toca, y después no se mueve lo elegido. */
    @Test
    fun seEmpiezaDondeDiceLaCasaHastaQueSeEligeAlgo() {
        casa.empieza = Cursor(1, 0)
        r.recolocar(); assertEquals("nes", elegido())
        r.poner(Cursor(0, 1)); r.recolocar(); assertEquals("b", elegido())
        r.olvidar(Vista.Inicio); r.empezar(Vista.Inicio, null, -1); assertEquals("nes", elegido())
    }
}
