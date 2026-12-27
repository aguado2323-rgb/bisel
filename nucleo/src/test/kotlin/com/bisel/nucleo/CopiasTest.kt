package com.bisel.nucleo

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.concurrent.thread
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Las copias de seguridad: pase lo que pase al hacer una, las que había siguen ahí y se pueden recuperar. */
class CopiasTest {
    private val base = Files.createTempDirectory("copias").toFile().canonicalFile
    private val c = File(base, "sd/partidas").apply { mkdirs() }
    private val registro = File(base, "privada/temporales")
    private val temporales = Temporales(registro)
    private val hoy = 1_700_000_000_000L
    private val mib = 1024 * 1024

    @AfterTest fun recoger() = Archivos.borrar(base)

    private fun p(n: Int, emulador: String = "ppsspp") = PaquetePartida(emulador, "ULES00001", "", mapOf("perfil/ULES00001A/datos" to Random(n).nextBytes(5000), "perfil/ULES00001A/n" to byteArrayOf(n.toByte()), "perfil/ULES00001A/vacio" to ByteArray(0)))
    private fun guardar(p: PaquetePartida, ahora: Long = hoy, cuantas: Int = 10, recuperada: File? = null) = Copias.guardar(p, c, temporales, cuantas, ahora, recuperada)
    private fun fallando(p: PaquetePartida, ahora: Long = hoy + 100, antes: () -> Unit = {}, escribir: (PaquetePartida, File) -> Unit = { q, f -> f.outputStream().use(q::escribir) }) =
        runCatching { Copias.guardar(p, c, temporales, 10, ahora, null, escribir, antes) }.exceptionOrNull()

    /** Diez buenas y tres que no lo son. */
    private inner class Historial {
        val buenas = (0 until 10).map { p(it) }.onEachIndexed { i, x -> guardar(x, hoy + i) }
        val ajeno = File(c, "Mis fotos.zip").apply { ZipOutputStream(outputStream()).use { z -> z.putNextEntry(ZipEntry("foto.txt")); z.write(1); z.closeEntry() } }
        val rota = File(c, "${hoy - 5}.zip").apply { writeBytes(p(77).zip().copyOf(4000)) }
        val antes = foto()
        fun foto() = c.walk().filter { it.isFile }.associate { it.name to Archivos.md5(it) }.toSortedMap()
        fun intacto() { assertEquals(antes, foto()); assertEquals(buenas.map { it.huella }.reversed(), huellas()); assertFalse(c.list()!!.any { it.startsWith(".") }) }
    }

    private fun huellas() = Copias.listar(c).filter { !it.danada }.map { PaquetePartida.leer(it.archivo).huella }

    @Test fun unCorteAlEscribirNoTocaNada() {
        val h = Historial()
        val x = fallando(p(20)) { q, f -> f.writeBytes(q.zip().copyOf(2000)); throw IOException("write failed: ENOSPC (No space left on device)") }
        assertEquals("No hay sitio para la copia de seguridad. La partida no se ha tocado.", x?.message)
        h.intacto()
    }

    @Test fun loQueSeEscribeMalNoSePublica() {
        val h = Historial()
        // El disco dice que ha ido bien, pero falta el final, hay un byte cambiado o es la de otro momento.
        fallando(p(20)) { q, f -> f.writeBytes(q.zip().let { it.copyOf(it.size - 1) }) }.let { assertEquals("No se ha podido guardar la copia de seguridad. La partida no se ha tocado.", it?.message) }
        assertTrue(fallando(p(20)) { q, f -> f.writeBytes(q.zip().also { it[it.size / 2] = (it[it.size / 2] + 1).toByte() }) } is IOException)
        assertTrue(fallando(p(20)) { _, f -> f.writeBytes(p(21).zip()) } is IOException)
        assertTrue(fallando(p(20)) { _, f -> f.writeBytes(p(20, "otro").zip()) } is IOException)
        h.intacto()
    }

    @Test fun unFalloJustoAntesDePublicar() { val h = Historial(); assertTrue(fallando(p(20), antes = { throw IOException("fuera") }) is IOException); h.intacto() }

    /** Si Android mata Bisel no se ejecuta ningún finally: queda la carpeta de trabajo, y se quita al volver a abrirlo. */
    @Test fun unCierreAMediasSeLimpiaAlVolver() {
        val h = Historial()
        File(temporales.abrir(c), "nueva").writeBytes(p(20).zip().copyOf(3000))
        assertEquals(h.buenas.size, Copias.listar(c).count { !it.danada }, "Lo que está a medias no se ofrece")
        Temporales(registro).limpiar()
        h.intacto()
        guardar(p(20), hoy + 50)
        assertEquals(p(20).huella, huellas().first())
    }

    @Test fun rotarNoCuentaNiBorraLoAjenoNiLoRoto() {
        val h = Historial()
        val antigua = File(c, "${hoy - 9}.zip").apply { writeBytes(CopiasTest::class.java.getResource("/partida-antigua.zip")!!.readBytes()) }
        assertFalse(Copias.listar(c).first { it.archivo == antigua }.danada, "Una de la 0.3.14 se puede recuperar")
        guardar(p(20), hoy + 50)
        // Salen la de antes y la más vieja de las diez: quedan diez que se leen, más lo ajeno y lo roto.
        assertEquals(listOf(p(20).huella) + h.buenas.drop(1).map { it.huella }.reversed(), huellas())
        assertFalse(antigua.exists())
        listOf(h.ajeno, h.rota).forEach { assertEquals(h.antes[it.name], Archivos.md5(it)) }
    }

    @Test fun lasRotasSeVenPeroNoSeOfrecen() {
        val h = Historial()
        val l = Copias.listar(c)
        assertEquals(listOf(h.rota), l.filter { it.danada }.map { it.archivo })
        assertFalse(l.any { it.archivo == h.ajeno })
        // Se estropea después de haberla visto bien.
        val f = l.first().archivo
        f.writeBytes(f.readBytes().copyOf(100))
        assertTrue(Copias.listar(c).first().danada)
    }

    @Test fun lasQueSobranDeOtroEmuladorNoCuentan() {
        repeat(3) { guardar(p(it, "otro"), hoy + it, 3) }
        repeat(4) { guardar(p(it), hoy + 10 + it, 3) }
        assertEquals(6, huellas().size)
    }

    @Test fun dosEnElMismoInstante() {
        val listos = CountDownLatch(1)
        val hilos = (0 until 8).map { n -> thread { listos.await(); guardar(p(n)) } }
        listos.countDown(); hilos.forEach { it.join() }
        assertEquals((0 until 8).map { p(it).huella }.toSet(), huellas().toSet())
        assertEquals((0L until 8).map { "${hoy + it}.zip" }, c.list()!!.sorted())
    }

    /** Con la batería agotada muchas consolas arrancan en 1970. La copia recién hecha no puede ser la primera en borrarse. */
    @Test fun conElRelojAtrasadoSigueSiendoLaUltima() {
        Historial()
        val f = guardar(p(20), 1_000)
        assertTrue(f.exists()); assertEquals(p(20).huella, huellas().first())
    }

    @Test fun laQueSeRecuperaNoSeBorra() {
        val h = Historial()
        val vieja = File(c, "$hoy.zip")
        guardar(p(20), hoy + 50, recuperada = vieja)
        assertEquals(h.buenas.first().huella, PaquetePartida.leer(vieja).huella)
        assertEquals(11, huellas().size)
        guardar(p(21), hoy + 60)
        assertEquals(10, huellas().size)
    }

    @Test fun siNoSePuedeBorrarUnaViejaLaNuevaVale() {
        Historial()
        // Una carpeta con nombre de copia, y otra cuyo borrado falla porque ya no está.
        File(c, "${hoy - 1}.zip").mkdirs()
        assertTrue(guardar(p(20), hoy + 50).isFile)
        assertTrue(File(c, "${hoy - 1}.zip").isDirectory)
    }

    @Test fun laMasGrandeQueCabeYUnByteMas() {
        val datos = Random(1).nextBytes(64 * mib)
        val f = guardar(PaquetePartida("e", "c", "", mapOf("perfil/a" to datos)))
        assertContentEquals(datos, PaquetePartida.leer(f).archivos.getValue("perfil/a"))
        assertTrue(runCatching { guardar(PaquetePartida("e", "c", "", mapOf("perfil/a" to datos, "perfil/b" to ByteArray(1))), hoy + 1) }.isFailure)
        assertEquals(listOf(f.name), c.list()!!.toList())
    }

    /** Java lee un .zip cortado entre dos archivos como si tuviera menos: antes, una partida a medias pasaba por buena. */
    @Test fun ningunCortePasaPorBueno() {
        val z = p(3).zip()
        for (n in z.indices) assertTrue(runCatching { PaquetePartida.leer(z.copyOf(n)) }.isFailure, "cortada en $n de ${z.size}")
        val f = File(c, "x.zip")
        for (n in z.size - 400 until z.size) { f.writeBytes(z.copyOf(n)); assertTrue(runCatching { PaquetePartida.leer(f) }.isFailure && runCatching { PaquetePartida.mirar(f) }.isFailure, "cortada en $n") }
    }
}
