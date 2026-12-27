package com.bisel.launcher

import com.bisel.nucleo.Archivos
import com.bisel.nucleo.Escaner
import com.bisel.nucleo.Juego
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Test

class EscaneoTest {
    /** Con hilos de verdad, uno que hace de principal y varios de disco, y barreras para fijar el orden. */
    private class Banco(dir: File) : AutoCloseable {
        private val uno = Executors.newSingleThreadExecutor()
        private val varios = Executors.newFixedThreadPool(3)
        val principal = uno.asCoroutineDispatcher()
        val indice = File(dir, "juegos.json").apply { writeText("viejo") }
        @Volatile var raices = listOf("a")
        val vistos = ArrayList<String>()
        val vueltas = AtomicInteger()
        val despues = AtomicInteger()
        val fallos = ArrayList<String>()
        @Volatile var antesDeGuardar: (String) -> Unit = {}
        @Volatile var alLlenar: (File) -> Unit = {}
        val escaneo = Escaneo(
            CoroutineScope(SupervisorJob() + principal), varios.asCoroutineDispatcher(), { raices }, { emptyList() },
            { r, _, _ -> vueltas.incrementAndGet(); Escaner.Vuelta(r.map { Juego(it.path, it.path, "psp", it.path) }) },
            { l, vigente ->
                val t = l.joinToString { it.id }
                antesDeGuardar(t)
                Archivos.escribir(indice, vigente) { f -> f.writeText(t); alLlenar(f); if (!vigente()) throw Escaner.Interrumpido() }
            },
            { _, v -> vistos += v.juegos.joinToString { it.id } }, { despues.incrementAndGet() }, { t, _ -> fallos += t }
        )
        fun <T> alli(f: () -> T): T = runBlocking { withContext(principal) { f() } }
        fun pedir(vararg r: String) = alli { raices = r.toList(); escaneo.pedir() }
        fun esperar() { val fin = System.nanoTime() + 10_000_000_000; while (alli { escaneo.buscando }) { assertTrue(System.nanoTime() < fin, "No termina"); Thread.sleep(2) }; alli {} }
        override fun close() { uno.shutdownNow(); varios.shutdownNow() }
    }

    private fun banco(f: Banco.() -> Unit) = enCarpeta { d -> Banco(d).use { it.f() } }

    /** El caso del punto 05: A se detiene justo antes de guardar, llegan B y C, y A sigue. */
    @Test fun elViejoNoSustituyeAlNuevo() = banco {
        val dentro = CountDownLatch(1); val soltar = CountDownLatch(1)
        antesDeGuardar = { if (it == "a") { dentro.countDown(); soltar.await(10, TimeUnit.SECONDS) } }
        pedir("a"); assertTrue(dentro.await(10, TimeUnit.SECONDS))
        pedir("b"); pedir("b", "c")
        assertTrue(alli { escaneo.buscando }); assertEquals("viejo", indice.readText())
        soltar.countDown(); esperar()
        assertEquals("b, c", indice.readText()); assertEquals(listOf("b, c"), alli { vistos.toList() })
        assertEquals(2, vueltas.get(), "Lo que se pide mientras busca se junta en una sola vuelta")
        assertEquals(1, despues.get())
    }

    @Test fun siSePideAMitadDeEscribirNoSePublica() = banco {
        val dentro = CountDownLatch(1); val soltar = CountDownLatch(1)
        alLlenar = { if (it.readText() == "a") { dentro.countDown(); soltar.await(10, TimeUnit.SECONDS) } }
        pedir("a"); assertTrue(dentro.await(10, TimeUnit.SECONDS)); pedir("b")
        soltar.countDown(); esperar()
        assertEquals("b", indice.readText()); assertEquals(listOf("b"), alli { vistos.toList() }); assertTrue(fallos.isEmpty())
        assertEquals(listOf("juegos.json"), indice.parentFile!!.list()!!.toList())
    }

    @Test fun sinSitioSigueElIndiceDeAntes() = banco {
        alLlenar = { throw IOException("ENOSPC") }
        pedir("a"); esperar()
        assertEquals("viejo", indice.readText()); assertEquals(listOf("a"), alli { vistos.toList() }, "Los juegos se ven igual"); assertEquals(1, fallos.size)
        assertEquals(listOf("juegos.json"), indice.parentFile!!.list()!!.toList()); assertFalse(alli { escaneo.buscando })
    }
}
