package com.bisel.nucleo

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Partidas grandes sin tenerlas repetidas en la memoria, cerrojos que no se acumulan y listas que no se ordenan enteras. */
class MemoriaTest {
    private val c = Files.createTempDirectory("bisel").toFile().canonicalFile
    private var servidor: HttpServer? = null

    @AfterTest
    fun recoger() { servidor?.stop(0); Archivos.borrar(c) }

    private fun servir(f: (HttpExchange) -> Unit): Romm {
        val s = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        s.createContext("/") { x -> try { f(x) } catch (_: IOException) { } finally { x.close() } }
        s.start(); servidor = s
        return Romm(CuentaRomm("http://127.0.0.1:${s.address.port}", "x"))
    }

    private fun HttpExchange.responder(codigo: Int, datos: ByteArray) { sendResponseHeaders(codigo, datos.size.toLong()); responseBody.use { it.write(datos) } }

    private fun paquete(vararg tamanos: Int, semilla: Int = 1, perfil: String = "") =
        PaquetePartida("ppsspp", "ULES00001", perfil, tamanos.withIndex().associate { (i, n) -> "perfil/ULES00001/D$i" to Random(semilla + i).nextBytes(n) })

    private fun enArchivo(p: PaquetePartida, nombre: String = "p.zip") = File(c, nombre).also { p.zip(it) }

    // Enviar y traer

    /** El formulario es, byte a byte, el que RomM recibía hasta ahora, y con la longitud exacta. */
    @Test
    fun elFormularioNoCambia() {
        val f = enArchivo(paquete(200_000, 3))
        var cuerpo = ByteArray(0); var largo = ""; var tipo = ""; var pregunta = ""
        val r = servir { x -> cuerpo = x.requestBody.readBytes(); largo = x.requestHeaders.getFirst("Content-Length"); tipo = x.requestHeaders.getFirst("Content-Type"); pregunta = x.requestURI.rawQuery; x.responder(200, "{\"id\":7}".toByteArray()) }
        assertEquals(7, r.subirPartida(5, "Órbita \"2\".zip", f, "ppsspp", "bisel-ppsspp").id)
        val borde = tipo.substringAfter("boundary=")
        val esperado = "--$borde\r\nContent-Disposition: form-data; name=\"saveFile\"; filename=\"Órbita %222%22.zip\"\r\nContent-Type: application/octet-stream\r\n\r\n".toByteArray() + f.readBytes() + "\r\n--$borde--\r\n".toByteArray()
        assertContentEquals(esperado, cuerpo)
        assertEquals(cuerpo.size.toString(), largo)
        assertEquals("rom_id=5&emulator=ppsspp&slot=bisel-ppsspp", pregunta)
    }

    /** Un proxy que pasa de http a https obliga a enviarlo otra vez: el archivo se puede volver a leer. */
    @Test
    fun elArchivoSePuedeEnviarDosVeces() {
        val p = Parte("a", "b.zip", File(c, "x").apply { writeText("hola") })
        repeat(2) { assertEquals("hola", java.io.ByteArrayOutputStream().also(p.escribir).toString()) }
        assertEquals(4, p.largo)
    }

    @Test
    fun siElServidorFallaSeSabe() {
        val f = enArchivo(paquete(50_000))
        for (codigo in listOf(500, 413, 401)) {
            val r = servir { x -> x.requestBody.readBytes(); x.responder(codigo, "no".toByteArray()) }
            assertEquals(codigo, (runCatching { r.subirPartida(1, "a.zip", f, "e", "r") }.exceptionOrNull() as FalloRed).codigo)
            servidor!!.stop(0)
        }
        // Se corta a mitad del envío: es un fallo, no una partida subida.
        val r = servir { x -> x.requestBody.read(ByteArray(1000)); x.close() }
        assertTrue(runCatching { r.subirPartida(1, "a.zip", enArchivo(paquete(8_000_000), "g.zip"), "e", "r") }.exceptionOrNull() is IOException)
    }

    @Test
    fun loQueSeTraeCortadoOEnormeNoVale() {
        val f = enArchivo(paquete(300_000)); val z = f.readBytes(); val d = File(c, "traida.zip")
        servir { x -> x.responder(200, z) }.bajarPartida(1, d)
        assertContentEquals(z, d.readBytes()); servidor!!.stop(0)
        val cortado = servir { x -> x.sendResponseHeaders(200, z.size.toLong()); x.responseBody.write(z, 0, 100_000); x.responseBody.flush() }
        assertTrue(runCatching { cortado.bajarPartida(1, d) }.exceptionOrNull() is IOException); servidor!!.stop(0)
        // Sin decir cuánto mide, un corte se nota al leerlo.
        servir { x -> x.sendResponseHeaders(200, 0); x.responseBody.use { it.write(z, 0, 100_000) } }.let { r -> assertTrue(runCatching { r.bajarPartida(1, d); PaquetePartida.leer(d) }.isFailure) }; servidor!!.stop(0)
        val enorme = servir { x -> x.sendResponseHeaders(200, PaquetePartida.TRANSPORTE + 1); x.responseBody.write(0) }
        assertEquals("La respuesta es demasiado grande", runCatching { enorme.bajarPartida(1, d) }.exceptionOrNull()?.message); servidor!!.stop(0)
        assertEquals(404, (runCatching { servir { x -> x.responder(404, "no".toByteArray()) }.bajarPartida(1, d) }.exceptionOrNull() as FalloRed).codigo)
    }

    /** Comparar con la del servidor sin cargarla da lo mismo que comparar las huellas. */
    @Test
    fun igualSinCargarla() {
        val p = paquete(100_000, 0, 5)
        listOf(paquete(100_000, 0, 5), paquete(100_000, 0, 5, perfil = "otro"), paquete(100_000, 0, 6), paquete(100_000, 0), paquete(100_000, 0, 5, 1), paquete(100_000, 0, 5, semilla = 2)).forEachIndexed { i, q ->
            assertEquals(p.huella == q.huella, p.igualQue(enArchivo(q, "$i.zip")), "$i")
        }
        assertFalse(p.igualQue(File(c, "roto.zip").apply { writeText("no") }))
    }

    /** Pasarse del límite se nota antes de escribir nada. */
    @Test
    fun unPaqueteEnormeNoSeEnvia() {
        assertTrue(runCatching { PaquetePartida("e", "c", "", mapOf("perfil/a" to ByteArray(PaquetePartida.MAXIMO.toInt() + 1))).zip(File(c, "x.zip")) }.exceptionOrNull() is IOException)
        assertFalse(File(c, "x.zip").exists())
    }

    // Cerrojos

    @Test
    fun losCerrojosNoSeAcumulan() {
        val t = Turnos { Any() }
        repeat(10_000) { i -> t.con("recurso $i") { assertEquals(1, t.activos) } }
        assertEquals(0, t.activos)
        runCatching { t.con("a") { error("fallo") } }
        assertEquals(0, t.activos)
        // Volver a entrar desde dentro no lo suelta antes de tiempo.
        Archivos.porTurno("a") { assertEquals(2, Archivos.porTurno("a") { 2 }) }
    }

    /** Muchos hilos entrando y saliendo de pocos recursos: nunca dos dentro del mismo, y al acabar no queda ninguno. */
    @Test
    fun nuncaDosALaVez() {
        val t = Turnos { Any() }
        val dentro = Array(3) { AtomicInteger() }; val cuentas = IntArray(3); val mal = AtomicInteger()
        val ex = Executors.newFixedThreadPool(8)
        repeat(8) { h -> ex.execute { repeat(20_000) { i -> val k = (h + i) % 3; t.con("r$k") { c -> synchronized(c) { if (dentro[k].incrementAndGet() != 1) mal.incrementAndGet(); cuentas[k]++; dentro[k].decrementAndGet() } } } } }
        ex.shutdown(); assertTrue(ex.awaitTermination(60, TimeUnit.SECONDS))
        assertEquals(0, mal.get()); assertEquals(160_000, cuentas.sum()); assertEquals(0, t.activos)
    }

    /** El que termina no puede llevarse el cerrojo de los que esperan. */
    @Test
    fun elQueEsperaConservaElSuyo() {
        val orden = Collections.synchronizedList(ArrayList<String>())
        val a = CountDownLatch(1); val b = CountDownLatch(1)
        val uno = thread { Archivos.porTurno("x") { a.countDown(); b.await(); orden += "uno" } }
        a.await()
        val dos = thread { Archivos.porTurno("x") { Thread.sleep(50); orden += "dos" } }
        while (dos.state != Thread.State.BLOCKED) Thread.sleep(1)
        // Otro recurso no espera a este.
        Archivos.porTurno("y") { orden += "otro" }
        b.countDown(); uno.join()
        Archivos.porTurno("x") { orden += "tres" }
        dos.join()
        assertEquals(listOf("otro", "uno", "dos", "tres").toSet(), orden.toSet()); assertEquals(listOf("otro", "uno"), orden.take(2))
    }

    // Listas

    @Test
    fun losPrimerosSonLosMismos() {
        val r = Random(4)
        repeat(300) { v ->
            val l = List(r.nextInt(0, 400)) { it to r.nextLong(-1, if (v % 2 == 0) 6 else Long.MAX_VALUE) }
            for (n in listOf(0, 1, 16, 24)) assertEquals(l.sortedBy { it.second }.take(n), l.menores(n) { it.second })
        }
        val titulos = listOf("The Zeta", "zeta", "El Alfa", "alfa", "La Beta", "Beta", "", "Ñandú", "LA beta").mapIndexed { i, t -> Juego("psp:$i", t, "psp", "/$i") }.let { l -> List(5) { l.shuffled(Random(it)) }.flatten() }
        assertEquals(titulos.sortedWith(compareBy { Escaner.claveOrden(it.titulo) }), titulos.sortedWith(porTitulo()))
    }
}
