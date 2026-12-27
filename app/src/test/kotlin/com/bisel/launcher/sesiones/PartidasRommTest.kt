package com.bisel.launcher.sesiones

import com.bisel.launcher.Ajustes
import com.bisel.launcher.Partida
import com.bisel.launcher.enCarpeta
import com.bisel.nucleo.Copias
import com.bisel.nucleo.CuentaRomm
import com.bisel.nucleo.Datos
import com.bisel.nucleo.Emuladores
import com.bisel.nucleo.Instalado
import com.bisel.nucleo.Juego
import com.bisel.nucleo.JuegoRomm
import com.bisel.nucleo.PaquetePartida
import com.bisel.nucleo.Romm
import com.bisel.nucleo.Temporales
import java.io.File
import java.io.RandomAccessFile
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Las partidas de un emulador inventado, con un RomM de mentira. Ninguna es de nadie. */
class PartidasRommTest {
    private val emulador = Emuladores.leer("""{"emuladores":[{"id":"falso","nombre":"Falso","consolas":["gba"],"paquetes":["com.falso"],"actividad":".A","partidas":{"rutas":["saves"],"modo":"archivo","extensiones":["srm"]}}]}""").single()
    private val i = Instalado(emulador, "com.falso")
    private val j = Juego("gba:cometa", "Cometa", "gba", "/roms/gba/Cometa.gba")

    private inner class Banco(val dir: File) : Sincronia.Sitio {
        override val privada = File(dir, "privada").apply { mkdirs() }
        override val trabajo = File(privada, "trabajo")
        override val publica = File(dir, "Bisel")
        val memoria = File(dir, "memoria").apply { File(this, "saves").mkdirs() }
        override fun volumenes() = listOf(memoria)
        override val conPermisos = false
        override fun ejecutar(guion: String): String? = null

        val srm = File(memoria, "saves/Cometa.srm")
        val copias = File(publica, "partidas/gba/Cometa/falso")
        /** Lo que tiene el servidor: el paquete y su fecha. */
        val remotas = ArrayList<Pair<ByteArray, Long>>()
        var subidas = 0
        var corta = false
        var caido = false
        private var reloj = 1_800_000_000_000L
        private val puerta = ServerSocket(0, 50, InetAddress.getLoopbackAddress())
        init { kotlin.concurrent.thread(isDaemon = true) { while (true) { val c = runCatching { puerta.accept() }.getOrNull() ?: break; runCatching { c.use(::atender) } } } }
        fun cerrar() = puerta.close()

        private fun ficha(n: Int) = """{"id":$n,"file_name":"Cometa.zip","file_size_bytes":${remotas[n].first.size},"updated_at":"${Instant.ofEpochMilli(remotas[n].second)}","emulator":"falso","slot":"bisel-falso"}"""
        /** En las pruebas de Android no hay servidor HTTP: basta con uno que lea una petición y conteste. */
        private fun atender(c: Socket) {
            val e = c.getInputStream().buffered()
            fun linea() = buildString { while (true) { val b = e.read(); if (b < 0 || b == 10) break; if (b != 13) append(b.toChar()) } }
            val (metodo, ruta) = linea().split(' ')
            val largo = generateSequence { linea().takeIf { it.isNotEmpty() } }.map { it.lowercase() }.toList().firstOrNull { it.startsWith("content-length:") }?.substringAfter(':')?.trim()?.toInt() ?: 0
            if (metodo == "POST") subidas++
            // Se corta a mitad: el servidor no contesta nada.
            if (corta) { e.read(); return }
            val todo = e.readNBytes(largo)
            val r = if (caido) null else when {
                metodo == "POST" -> {
                    val t = String(todo, Charsets.ISO_8859_1); val a = t.indexOf("\r\n\r\n") + 4
                    remotas += todo.copyOfRange(a, t.lastIndexOf("\r\n" + t.substringBefore("\r\n"))) to ++reloj
                    ficha(remotas.size - 1).toByteArray()
                }
                ruta.endsWith("/content") -> remotas[ruta.split('/').dropLast(1).last().toInt()].first
                else -> remotas.indices.joinToString(",", "[", "]", transform = ::ficha).toByteArray()
            }
            c.getOutputStream().run { write("HTTP/1.1 ${if (r == null) "503 No" else "200 OK"}\r\nContent-Length: ${r?.size ?: 0}\r\nConnection: close\r\n\r\n".toByteArray()); if (r != null) write(r); flush() }
        }
        fun otraConsola(texto: String) { val f = File(dir, "otra.zip"); PaquetePartida("falso", "Cometa", "", mapOf("perfil/Cometa.srm" to texto.toByteArray())).zip(f); remotas += f.readBytes() to ++reloj }

        val temporales = Temporales(File(privada, "temporales"))
        val sincronia = Sincronia(this, { Romm(CuentaRomm("http://127.0.0.1:${puerta.localPort}", "Bearer x")) }, { JuegoRomm(7, "gba", "Cometa.gba", "Cometa", 1, false, Datos()) }, temporales)
        var ajustes = Ajustes(partidasSolas = true)
        val dicho = ArrayList<String>()
        val hilo = HiloConReloj()
        private val ambito = CoroutineScope(SupervisorJob() + hilo)
        val partidas = PartidasRomm(ambito, sincronia, { ajustes }, { f -> ajustes = ajustes.f() }, { "yo" }, { true }, { t, _ -> dicho += t }, { it.message ?: "?" }, { true }, hilo)
        val partida: Partida? get() = ajustes.partidas[j.id]

        fun foto() = SesionGuardada(j.id, 0, 1, "com.falso", fotos = sincronia.fotos(sincronia.sitios(i, j, ajustes).raices))
        fun termina(s: SesionGuardada) { ambito.launch { partidas.alTerminar(s, i, j) }; hilo.pasar(10) }
        fun jugar(texto: String) { val s = foto(); srm.writeText(texto); srm.setLastModified(srm.lastModified() + 5_000L * texto.length); termina(s) }
        fun subir() { partidas.subirSola(i, j); hilo.pasar(100) }
        fun mover(o: Sincronia.Orden) { partidas.mover(i, j, o) { true }; hilo.pasar(100) }
    }

    private fun probar(f: Banco.() -> Unit) = enCarpeta { d -> Banco(d).run { try { f() } finally { cerrar() } } }

    @Test fun seSubeLoJugadoYSoloUnaVez() = probar {
        jugar("uno"); assertEquals("Cometa", partida?.codigo); assertNull(partida!!.subida)
        // Dos avisos de vuelta, o la actividad que se crea de nuevo: una sola subida.
        partidas.subirSola(i, j); partidas.subirSola(i, j); hilo.pasar(100); subir()
        assertEquals(1, subidas); assertEquals("Partida guardada en RomM", dicho.first()); assertTrue(partida!!.subida != null)
        jugar("dos!!"); subir(); assertEquals(2, subidas)
    }

    /** Sin tocar la partida no se apunta nada. */
    @Test fun sinCambiosNoHayNadaQueSubir() = probar { srm.writeText("x"); termina(foto()); assertNull(partida); subir(); assertEquals(0, subidas) }

    @Test fun unCorteNoLaDaPorSubida() = probar {
        jugar("uno"); val antes = partida
        corta = true; subir(); assertEquals(antes, partida); assertTrue(dicho.last().startsWith("Partida sin subir")); assertEquals(0, remotas.size)
        corta = false; caido = true; subir(); assertEquals(antes, partida)
        caido = false; subir(); assertEquals(1, remotas.size); assertTrue(partida!!.subida != null)
    }

    @Test fun siEnRommHayOtraSePregunta() = probar {
        jugar("uno"); subir(); otraConsola("de la otra")
        partidas.mirarSiHayOtra(i, j); hilo.pasar(10); assertTrue(partidas.hayOtra(j))
        jugar("dos!!"); subir(); assertTrue(partida!!.conflicto); assertEquals("dos!!", srm.readText()); assertEquals(1, subidas)
        mover(Sincronia.Orden.BAJAR); assertEquals("de la otra", srm.readText()); assertFalse(partida!!.conflicto); assertFalse(partidas.hayOtra(j))
        // La de aquí quedó guardada antes, y se puede recuperar.
        val c = Copias.listar(copias).single(); assertEquals("dos!!", PaquetePartida.leer(c.archivo).archivos.values.single().decodeToString())
        partidas.recuperar(i, j, c.archivo) { true }; hilo.pasar(100); assertEquals("dos!!", srm.readText()); assertEquals("Copia recuperada", dicho.last()); assertEquals(2, Copias.listar(copias).size)
    }

    /** Una copia antigua del servidor no se mezcla con la de aquí: solo sustituye si se pide. */
    @Test fun unaRemotaVistaNoAvisa() = probar { jugar("uno"); subir(); partidas.mirarSiHayOtra(i, j); hilo.pasar(10); assertFalse(partidas.hayOtra(j)); subir(); assertEquals("La partida ya está al día", dicho.last()) }

    @Test fun siElEmuladorSigueAbiertoNoSeTrae() = probar { srm.writeText("aquí"); otraConsola("otra"); partidas.mover(i, j, Sincronia.Orden.BAJAR) { false }; hilo.pasar(100); assertEquals("aquí", srm.readText()); assertFalse(copias.exists()) }

    /** Sin poder guardar la copia no se escribe encima. */
    @Test fun sinCopiaNoSeSustituye() = probar {
        srm.writeText("aquí"); otraConsola("otra"); publica.writeText("no es una carpeta"); mover(Sincronia.Orden.BAJAR)
        assertEquals("aquí", srm.readText()); assertTrue("La partida no se ha tocado" in dicho.last())
    }

    @Test fun masDe64MegasNoSeSube() = probar {
        val s = foto(); RandomAccessFile(srm, "rw").use { it.setLength(PaquetePartida.MAXIMO + 1) }; termina(s); subir()
        assertEquals(0, subidas); assertTrue("ocupa demasiado" in dicho.last()); assertNull(partida!!.subida)
    }

    @Test fun sinCarpetaSeDicePorQue() = probar { File(memoria, "saves").delete(); partidas.mirar(i, j); hilo.pasar(10); assertTrue(partidas.info!!.impedimento!!.startsWith("No encuentro la carpeta")); subir(); assertEquals(0, subidas) }

    /** Lo del RomM apagado no estorba: se ve lo que hay aquí. */
    @Test fun sinRedSeVeLoDeAqui() = probar { srm.writeText("x"); caido = true; partidas.mirar(i, j); hilo.pasar(10); assertNull(partidas.info!!.impedimento); assertTrue(partidas.info!!.remota.isNotEmpty()) }
}
