package com.bisel.launcher.descargas

import com.bisel.launcher.HiloManual
import com.bisel.launcher.enCarpeta
import com.bisel.launcher.nombres
import com.bisel.nucleo.CuentaRomm
import com.bisel.nucleo.Datos
import com.bisel.nucleo.JuegoRomm
import com.bisel.nucleo.Romm
import com.bisel.nucleo.Temporales
import com.bisel.nucleo.Textos
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.concurrent.thread
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.junit.Test

class DescargasTest {
    private class Banco(val dir: File, var cuenta: CuentaDeRomm? = null, var libre: Long = Long.MAX_VALUE) {
        val hilo = HiloManual()
        val llegadas = ArrayList<String>()
        val avisos = ArrayList<String>()
        var tandas = 0
        var alCerrar: () -> Unit = {}
        var vivas = 0
        val vigia = object : Vigia {
            override fun empieza() { vivas++ }
            override fun va(titulo: String, tanto: Int?, cuantas: Int) {}
            override fun acaba() { vivas-- }
        }
        val privada = File(dir, "privada").apply { mkdirs() }
        val sd = File(dir, "sd").apply { mkdirs() }
        val interna = File(dir, "interna").apply { mkdirs() }
        val temporales = Temporales(File(privada, "temporales"))
        val descargas = Descargas(CoroutineScope(SupervisorJob() + hilo), { cuenta }, temporales, vigia, hilo, { libre }, { llegadas += it.id }, { tandas++; alCerrar() })
        fun pedir(d: Descarga, raices: List<File> = listOf(sd)) = descargas.pedir(d, raices.map { it.path }) { avisos += it }
        fun pedir(j: JuegoRomm, raices: List<File> = listOf(sd)) = descargas.pedir(j, raices.map { it.path }) { avisos += it }
    }

    private fun banco(f: Banco.() -> Unit) = enCarpeta { Banco(it).f() }

    private fun bien(id: String, total: Long = 3) = baja(id, id, "psp", "$id.iso", total) { d, _, _ -> d.writeText(id) }
    private fun mal(id: String) = baja(id, id, "psp", "$id.iso", 3) { _, _, _ -> throw IOException("sin red") }

    @Test fun unaActualizacionPorTanda() = banco {
        pedir(bien("a")); pedir(bien("b")); hilo.correr()
        assertEquals(listOf("a", "b"), llegadas); assertEquals(1, tandas); assertEquals(0, vivas); assertTrue(descargas.cola.isEmpty())
    }

    /** El fallo del punto 04: "a" llegaba bien y, al fallar la última, no se enseñaba nunca. */
    @Test fun loQueLlegaSeEnsenaAunqueLaUltimaFalle() = banco {
        pedir(bien("a")); pedir(mal("b")); hilo.correr()
        assertEquals(listOf("a"), llegadas); assertEquals(1, tandas)
        // La que ha fallado se puede reintentar.
        assertEquals("sin red", descargas.de("b")?.fallo); assertFalse(descargas.trabajando)
    }

    @Test fun loQueLlegaSeEnsenaAunqueSeCanceleLaUltima() = banco {
        pedir(bien("a"))
        pedir(baja("b", "b", "psp", "b.iso", 3) { _, seguir, _ -> descargas.cancelar("b"); assertFalse(seguir()); throw IOException("Descarga cancelada") })
        hilo.correr()
        assertEquals(1, tandas); assertTrue(descargas.cola.isEmpty()); assertTrue(avisos.isEmpty(), "Cancelar no es un fallo")
    }

    @Test fun sinNingunaBuenaNoSeActualiza() = banco {
        pedir(mal("a")); pedir(mal("b")); hilo.correr()
        assertEquals(0, tandas); assertEquals(2, descargas.cola.size); assertEquals(0, vivas)
    }

    @Test fun laQueLlegaAlCerrarNoSePierde() = banco {
        var hecha = false
        alCerrar = { if (!hecha) { hecha = true; pedir(bien("c")) } }
        pedir(bien("a")); hilo.correr()
        assertEquals(listOf("a", "c"), llegadas); assertEquals(2, tandas, "Dos tandas con algo nuevo, dos actualizaciones"); assertEquals(0, vivas)
    }

    @Test fun reintentarCuentaComoOtraTanda() = banco {
        var red = false
        val d = baja("a", "a", "psp", "a.iso", 3) { f, _, _ -> if (red) f.writeText("a") else throw IOException("sin red") }
        pedir(d); hilo.correr(); assertEquals(0, tandas)
        red = true; pedir(d); hilo.correr()
        assertEquals(1, tandas); assertTrue(descargas.cola.isEmpty())
    }

    /** Punto 08: cada una va a donde se pidió, aunque las carpetas cambien con la cola en marcha. */
    @Test fun cadaUnaASuDestino() = banco {
        pedir(bien("a"), listOf(sd)); pedir(bien("b"), listOf(interna)); hilo.correr()
        assertEquals(setOf("psp", "psp/a.iso"), sd.nombres()); assertEquals(setOf("psp", "psp/b.iso"), interna.nombres())
    }

    @Test fun sinTarjetaEsperaYNoSeVaAOtroSitio() = banco {
        val fuera = File(dir, "fuera")
        pedir(baja("a", "a", "psp", "a.iso", 1) { d, _, _ -> d.writeText("a"); assertTrue(sd.renameTo(fuera)) }, listOf(sd, interna))
        pedir(bien("b"), listOf(sd, interna)); hilo.correr()
        val b = assertNotNull(descargas.de("b"))
        assertTrue(b.pausada); assertTrue(b.fallo!!.startsWith("Falta la tarjeta")); assertTrue(interna.nombres().isEmpty()); assertFalse(sd.exists(), "No se crea una carpeta donde estaba la tarjeta")
        assertEquals(1, tandas)
        assertTrue(fuera.renameTo(sd)); pedir(bien("b"), listOf(interna, sd)); hilo.correr()
        assertEquals("b", File(sd, "psp/b.iso").readText()); assertTrue(interna.nombres().isEmpty())
    }

    /** Contesta siempre lo mismo y cuenta las veces. Con un enchufe, porque el servidor del JDK no existe para el compilador de Android. */
    private fun servidor(cuerpo: ByteArray, f: (String, AtomicInteger) -> Unit) {
        val veces = AtomicInteger()
        ServerSocket(0, 50, InetAddress.getByName("127.0.0.1")).use { s ->
            thread(isDaemon = true) {
                while (true) (try { s.accept() } catch (_: IOException) { break }).use { c ->
                    val e = c.getInputStream().bufferedReader()
                    while (!e.readLine().isNullOrEmpty()) Unit
                    veces.incrementAndGet()
                    c.getOutputStream().run { write("HTTP/1.1 200 OK\r\nContent-Length: ${cuerpo.size}\r\nConnection: close\r\n\r\n".toByteArray() + cuerpo); flush() }
                }
            }
            f("http://127.0.0.1:${s.localPort}", veces)
        }
    }

    private fun cuenta(quien: String, url: String) = CuentaDeRomm(quien, Romm(CuentaRomm(url, "Bearer x")))
    private fun juego(id: Int, tamano: Long, varios: Boolean = false) = JuegoRomm(id, "psp", "Juego.iso", "Juego", tamano, varios, Datos())

    /** El 7 de un servidor y el 7 de otro son juegos distintos. */
    @Test fun otraCuentaNoContestaPorLaPrimera() = servidor("uno".toByteArray()) { uno, enUno -> servidor("dos".toByteArray()) { dos, enDos -> banco {
        cuenta = cuenta("casa", uno)
        pedir(juego(7, 3))
        val id = descargas.cola.single().id
        cuenta = cuenta("trabajo", dos)
        assertNull(descargas.de(juego(7, 3)), "En la otra cuenta ese juego no se está bajando")
        hilo.correr()
        assertEquals(0, enUno.get() + enDos.get()); assertTrue(descargas.de(id)!!.pausada); assertTrue(sd.nombres().none { it.endsWith(".iso") })
        cuenta = cuenta("casa", uno)
        pedir(juego(7, 3)); hilo.correr()
        assertEquals("uno", File(sd, "psp/Juego.iso").readText()); assertEquals(0, enDos.get()); assertTrue(descargas.cola.isEmpty())
    } } }

    @Test fun quitarSoloBorraLoSuyo() = banco {
        val ajeno = File(sd, "psp/a.iso.parte").apply { parentFile!!.mkdirs(); writeText("del usuario") }
        val borradas = ArrayList<File>()
        val d = baja("a", "a", "psp", "a.iso", 3, descartar = { borradas += it }) { _, _, _ -> throw IOException("sin red") }
        pedir(d, listOf(sd)); hilo.correr()
        // Las carpetas han cambiado: se borra donde se estaba bajando, no donde se bajaría ahora.
        descargas.quitar(descargas.de("a")!!); hilo.correr()
        assertEquals(listOf(File(sd, "psp/a.iso")), borradas); assertEquals("del usuario", ajeno.readText())
    }

    private fun paquete(): ByteArray = ByteArrayOutputStream().also { o -> ZipOutputStream(o).use { z -> z.putNextEntry(ZipEntry("disco.bin")); z.write(ByteArray(3_000_000) { (it % 251).toByte() }); z.closeEntry() } }.toByteArray()

    @Test fun unPaqueteQuedaEnteroYSinRestos() = banco {
        pedir(baja("p", "p", "psp", "Juego", 100, true) { d, _, _ -> d.writeBytes(paquete()) }); hilo.correr()
        assertEquals(setOf("psp", "psp/Juego", "psp/Juego/disco.bin"), sd.nombres()); assertEquals(3_000_000, File(sd, "psp/Juego/disco.bin").length())
    }

    /** Punto 07, visto desde la cola: cancelar mientras se saca el último archivo. */
    @Test fun cancelarAlDescomprimirNoDejaNada() = banco {
        val p = paquete()
        pedir(baja("p", "p", "psp", "Juego", 100, true) { d, _, _ -> d.writeBytes(p); descargas.cancelar("p") }); hilo.correr()
        assertEquals(setOf("psp"), sd.nombres()); assertTrue(llegadas.isEmpty()); assertEquals(0, tandas); assertTrue(descargas.cola.isEmpty())
    }

    /** Punto 02: lo que se llama como los temporales pero no es de Bisel. */
    @Test fun limpiarRespetaLoAjenoYLoVivo() = banco {
        val ajenos = listOf("Coleccion.bisel.zip/rom.iso", "x.bisel-tmp/rom.iso", "y.parte/rom.iso", "psp/z.iso.parte", "psp/z.iso.parte.sello").map { File(sd, it).apply { parentFile!!.mkdirs(); writeText("mio") } }
        val abandonada = Temporales(File(privada, "temporales")).abrir(File(sd, "psp")).also { File(it, "paquete.zip").writeText("a medias") }
        var viva: File? = null
        pedir(baja("p", "p", "psp", "Juego", 100, true) { d, _, _ -> descargas.limpiar(); assertTrue(d.parentFile!!.isDirectory); viva = d.parentFile; d.writeBytes(paquete()) }); hilo.correr()
        assertFalse(abandonada.exists()); assertFalse(viva!!.exists()); assertTrue(File(sd, "psp/Juego/disco.bin").isFile)
        ajenos.forEach { assertEquals("mio", it.readText()) }
    }

    @Test fun noPisaLoQueYaHay() = banco {
        val f = File(sd, "psp/a.iso").apply { parentFile!!.mkdirs(); writeText("mio") }
        pedir(bien("a")); hilo.correr()
        assertEquals("mio", f.readText()); assertEquals("Ya hay un a.iso en la carpeta de esa consola", descargas.de("a")?.fallo)
    }

    /** Punto 14: 1 GiB en varios archivos con 1,5 GiB libres. Antes decía que hacían falta 1,1 GB y quedaban 1,6. */
    @Test fun elMensajeDiceLoQueDeVerdadHaceFalta() = banco {
        libre = 3L shl 29
        pedir(bien("p", 1L shl 30).copy(varios = true)); hilo.correr()
        assertEquals("No hay sitio: hacen falta 2,3 GB y quedan 1,6 GB", descargas.de("p")?.fallo)
    }

    @Test fun sinTamanoSeDiceQueNoSeSabe() = banco {
        libre = 10_000_000
        pedir(bien("p", 0)); hilo.correr()
        assertEquals("No hay sitio: el servidor no dice cuánto ocupa y solo quedan 10 MB", descargas.de("p")?.fallo)
        libre = 100_000_000
        pedir(bien("p", 0)); hilo.correr(); assertTrue(descargas.cola.isEmpty())
    }

    @Test fun alContinuarSoloCuentaLoQueFalta() = banco {
        libre = 200L shl 20
        val d = bien("a", 1L shl 30)
        pedir(d); hilo.correr(); assertNotNull(descargas.de("a")?.fallo)
        pedir(baja("a", "a", "psp", "a.iso", 1L shl 30, aMedias = { (1L shl 30) - (100L shl 20) }) { f, _, _ -> f.writeText("a") }); hilo.correr()
        assertContentEquals("a".toByteArray(), File(sd, "psp/a.iso").readBytes())
    }

    /** Lo que se lee en la ficha y en la lista sale de la fase de verdad, no de los bytes que lleva. */
    @Test fun cadaFaseDiceLoSuyo() = banco {
        val visto = ArrayList<String>()
        fun mira(id: String) { hilo.correr(); visto += descargas.de(id)!!.estado }
        val p = paquete()
        pedir(baja("a", "a", "psp", "Juego", 200, true) { d, seguir, avanza ->
            mira("a"); mira("b"); avanza(50, 200); mira("a"); assertEquals(25, descargas.de("a")?.porcentaje); assertTrue(seguir()); d.writeBytes(p)
        })
        // El servidor no dice cuánto ocupa: se sabe que baja, no cuánto falta.
        pedir(baja("b", "b", "psp", "b.iso", 0) { d, _, avanza -> mira("b"); avanza(5_000, 0); mira("b"); assertNull(descargas.de("b")?.porcentaje); assertNull(descargas.de("b")?.parte); d.writeText("b") })
        assertEquals("En cola", descargas.de("a")?.estado)
        hilo.correr()
        assertEquals(listOf("Preparando", "En cola", "Bajando 25 %", "Preparando", "Bajando"), visto); assertEquals(listOf("a", "b"), llegadas)
    }

    /** Sacar lo del paquete puede tardar: ni se queda en el último tanto por ciento ni vuelve a decir que baja. */
    @Test fun extraerNoEsBajar() {
        val d = bien("a", 200).copy(fase = Descarga.Fase.EXTRAYENDO, hecho = 200)
        assertEquals("Extrayendo", d.estado); assertNull(d.porcentaje); assertNull(d.parte)
    }

    @Test fun cadaFalloDiceSuCausa() = banco {
        fun falla(id: String, x: Throwable): Descarga { pedir(baja(id, id, "psp", "$id.iso", 3) { _, _, _ -> throw x }); hilo.correr(); return descargas.de(id)!! }
        falla("a", java.net.UnknownHostException("servidor")).let { assertEquals("Sin conexión", it.estado); assertEquals("No se llega al servidor. Revisa la conexión y reinténtalo.", it.fallo) }
        falla("b", java.net.SocketException("Connection reset")).let { assertEquals("Se cortó", it.estado); assertFalse("reset" in it.fallo!!) }
        falla("c", IOException("write failed: ENOSPC (No space left on device)")).let { assertEquals("Sin espacio", it.estado); assertFalse("ENOSPC" in it.fallo!!) }
        falla("d", IOException("sin red")).let { assertEquals("Ha fallado", it.estado) }
        libre = 1; pedir(bien("e", 1L shl 30)); hilo.correr(); assertEquals("Sin espacio", descargas.de("e")?.estado)
        // La que falla no arrastra a las demás, y al reintentar vuelve a la cola.
        libre = Long.MAX_VALUE; pedir(bien("f")); descargas.reintentar(descargas.de("a")!!, listOf(sd.path)) { avisos += it }
        assertEquals("En cola", descargas.de("a")?.estado); hilo.correr(); assertEquals(listOf("f"), llegadas); assertEquals("Sin conexión", descargas.de("a")?.estado)
    }

    @Test fun elTamanoVaEnElIdiomaDeBisel() {
        assertEquals("2,2 GB", Descargas.tamano(2_200_000_000))
        try { Textos.poner(true); assertEquals("2.2 GB", Descargas.tamano(2_200_000_000)) } finally { Textos.poner(false) }
    }

    @Test fun loQueFaltaNuncaSaleIgualQueLoQueQueda() {
        for (b in listOf(999_999L, 1_000_000L, 1_549_999_999L, 1_550_000_000L)) assertTrue(Descargas.redondo(b + 1, true) > Descargas.redondo(b, false))
    }

    /** Entre varias, las que chocan se devuelven y no entran; una que había fallado se vuelve a intentar. */
    @Test fun variasALaVez() = banco {
        var red = false
        val a = baja("a", "a", "psp", "a.iso", 1) { d, _, _ -> if (red) d.writeText("a") else throw IOException("sin red") }
        pedir(a); hilo.correr(); assertEquals("sin red", descargas.de("a")?.fallo)
        red = true
        val otra = baja("x", "x", "psp", "B.iso", 1) { d, _, _ -> d.writeText("x") }
        assertEquals(listOf("x" to "b"), descargas.pedirVarias(listOf(a, bien("b"), otra), listOf(sd.path)) {}.map { it.first.id to it.second.id })
        hilo.correr()
        assertEquals(setOf("psp", "psp/a.iso", "psp/b.iso"), sd.nombres()); assertEquals(1, tandas); assertTrue(descargas.cola.isEmpty())
    }

    /** El progreso no avisa a quien coloca el cursor: solo lo que entra, sale o falla. */
    @Test fun elProgresoNoMueveElCursor() = banco {
        var veces = 0
        descargas.alMoverse = { veces++ }
        pedir(baja("a", "a", "psp", "a.iso", 100) { d, _, avance -> repeat(5) { avance(it * 20L, 100); Thread.sleep(260) }; d.writeText("a") })
        assertEquals(1, veces); hilo.correr(); assertEquals(2, veces)
    }

    @Test fun ritmo() {
        var ahora = 0L
        val r = Ritmo { ahora }
        val d = baja("a", "a", "psp", "a.iso", 100_000_000) { _, _, _ -> }.copy(fase = Descarga.Fase.BAJANDO)
        r.medir("a", 0); assertEquals("", r.de(d))
        ahora = 1_000; r.medir("a", 10_000_000)
        assertEquals("10 MB por segundo, menos de un minuto", r.de(d.copy(hecho = 10_000_000)))
        assertEquals("", r.de(d.copy(id = "b")))
        r.medir("b", 0); assertEquals("", r.de(d))
    }
}
