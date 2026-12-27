package com.bisel.launcher.preferencias

import com.bisel.launcher.Acento
import com.bisel.launcher.Ajustes
import com.bisel.launcher.Partida
import com.bisel.launcher.Registro
import com.bisel.launcher.Ritmo
import com.bisel.launcher.Tema
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking

class EscritorTest {
    private val hilo = Dispatchers.IO.limitedParallelism(1)

    private fun <T : Any> con(alFallar: () -> Unit = {}, escribir: (T) -> Boolean, f: (Escritor<T>) -> Unit) {
        val ambito = CoroutineScope(SupervisorJob())
        try { f(Escritor(ambito, hilo, alFallar, escribir)) } finally { ambito.cancel() }
    }

    private fun historial(n: Int) = (0 until n).associate { "psp:Juego número $it.iso" to Registro(it.toLong(), it) }

    /** Lo mismo que hace [Estado.cambiar]. */
    private class Ajustador(var ajustes: Ajustes, val e: Escritor<Ajustes>) {
        fun cambiar(f: Ajustes.() -> Ajustes) { val antes = ajustes; val a = antes.f(); if (a == antes) return; ajustes = a; e.poner(a, antes.soloCambiaElAspecto(a)) }
    }

    /** Cien pulsaciones seguidas con favoritos e historial por medio, y un disco lento. */
    @Test
    fun cienCambiosSeguidos() {
        val escritos = Collections.synchronizedList(ArrayList<String>())
        con<Ajustes>(escribir = { a -> val t = a.texto(); Thread.sleep(20); escritos += t; true }) { e ->
            val x = Ajustador(Ajustes(historial = historial(10_000)), e)
            repeat(100) { i ->
                x.cambiar { copy(letra = 60 + i % 80) }
                if (i % 10 == 3) x.cambiar { copy(favoritos = favoritos + "fav$i") }
                if (i % 10 == 7) x.cambiar { copy(historial = historial + ("jugado$i" to Registro(i.toLong(), 1))) }
            }
            assertTrue(runBlocking { e.confirmar(20_000) })
            val leido = Ajustes.leer(escritos.last())
            assertEquals(x.ajustes, leido)
            assertEquals(10, leido.favoritos.size)
            assertEquals(10_010, leido.historial.size)
            assertTrue(escritos.size < 60, "Se ha escrito ${escritos.size} veces")
            // En orden: ninguna tiene menos favoritos que la anterior.
            escritos.map { Ajustes.leer(it).favoritos.size }.let { assertEquals(it.sorted(), it) }
        }
    }

    /** Un favorito no espera a que se deje de tocar el tamaño de la letra. */
    @Test
    fun loImportanteNoEspera() {
        val escrito = CountDownLatch(1)
        con<Ajustes>(escribir = { if (it.favoritos.isNotEmpty()) escrito.countDown(); true }) { e ->
            val x = Ajustador(Ajustes(), e)
            x.cambiar { copy(letra = 90) }
            val t = System.nanoTime()
            x.cambiar { copy(favoritos = setOf("a")) }
            assertTrue(escrito.await(5, TimeUnit.SECONDS))
            assertTrue((System.nanoTime() - t) / 1_000_000 < 200)
        }
    }

    /** Solo aspecto es esperar. Lo que no se puede volver a poner con la cruceta, no espera nunca. */
    @Test
    fun queEsSoloAspecto() {
        val a = Ajustes(historial = historial(3))
        listOf<Ajustes.() -> Ajustes>({ copy(letra = 70) }, { copy(acento = Acento.entries.last()) }, { copy(tema = Tema.CARTEL) }).forEach { assertTrue(a.soloCambiaElAspecto(a.it())) }
        listOf<Ajustes.() -> Ajustes>(
            { copy(favoritos = setOf("a")) }, { copy(historial = historial(2)) }, { copy(raices = listOf("/x")) }, { copy(asistenteHecho = !asistenteHecho) },
            { copy(partidas = mapOf("j" to Partida("e", "/r"))) }, { copy(carpetaPartidas = mapOf("p" to "/r")) }, { copy(letra = 70, favoritos = setOf("a")) }
        ).forEach { assertFalse(a.soloCambiaElAspecto(a.it())) }
    }

    /** Salir al momento de cambiar algo: lo que esperaba a reunirse se escribe ya, sin detener a quien lo pide. */
    @Test
    fun salirAlMomento() {
        val escrito = CountDownLatch(1)
        con<String>(escribir = { Thread.sleep(50); escrito.countDown(); true }) { e ->
            e.poner("último", conCalma = true)
            val t = System.nanoTime()
            e.urgir()
            assertTrue((System.nanoTime() - t) / 1_000_000 < 40, "urgir no espera al disco")
            assertTrue(escrito.await(230, TimeUnit.MILLISECONDS), "no ha esperado a reunir")
        }
    }

    /** Un fallo del disco no pierde lo pendiente ni detiene lo que venga después, y se avisa una vez. */
    @Test
    fun siFallaSeRepite() {
        var intentos = 0
        var avisos = 0
        val escritos = Collections.synchronizedList(ArrayList<String>())
        con<String>({ avisos++ }, { if (++intentos == 1) error("sin sitio") else { escritos += it; true } }) { e ->
            e.poner("uno")
            assertFalse(runBlocking { e.confirmar(300) }, "no se da por guardado")
            e.poner("dos")
            assertTrue(runBlocking { e.confirmar(10_000) })
            assertEquals(listOf("dos"), escritos)
            assertEquals(1, avisos)
            e.poner("tres")
            assertTrue(runBlocking { e.confirmar(5_000) })
            assertEquals(listOf("dos", "tres"), escritos)
        }
    }

    @Test
    fun sinNadaPendienteNoEspera() = con<String>(escribir = { true }) { e -> assertTrue(runBlocking { e.confirmar(100) }) }

    /** Cuánto falta para llamar al emulador, según lo que se haya tardado en prepararlo. */
    @Test
    fun esperaAlAbrir() {
        fun falta(r: Ritmo, cruza: Boolean) = listOf(0L, 100L, 600L).map { r.faltaParaLanzar(it, cruza) }
        assertEquals(listOf(0L, 0L, 0L), falta(Ritmo.NINGUNO, false))
        assertEquals(listOf(0L, 0L, 0L), falta(Ritmo.NINGUNO, true))
        assertEquals(listOf(450L, 350L, 0L), falta(Ritmo.NORMAL, false))
        assertEquals(listOf(502L, 402L, 0L), falta(Ritmo.NORMAL, true))
        // El arte acaba de llegar antes de que se lance el emulador.
        Ritmo.entries.forEach { r -> assertTrue(r.abrir <= r.hastaLanzar(false) || r == Ritmo.NINGUNO); assertTrue(r.cruzar <= r.hastaLanzar(true)) }
    }
}
