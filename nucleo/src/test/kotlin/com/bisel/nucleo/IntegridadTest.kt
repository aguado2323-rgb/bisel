package com.bisel.nucleo

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.concurrent.thread
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Que un corte, un servidor raro o dos cosas a la vez no estropeen ni borren nada. Todo en carpetas temporales y con servidores de mentira. */
class IntegridadTest {
    private val creadas = mutableListOf<File>()
    private var servidor: HttpServer? = null

    private fun carpeta(): File = Files.createTempDirectory("bisel").toFile().canonicalFile.also { creadas += it }

    @AfterTest
    fun recoger() { servidor?.stop(0); creadas.forEach { runCatching { Archivos.borrar(it) } } }

    private fun mensaje(f: () -> Unit) = runCatching(f).exceptionOrNull()?.message

    // Partidas

    private val mib = 1024 * 1024
    private val psp = ReglaPartidas(listOf("PSP/SAVEDATA"), "PSP/SAVEDATA", carpetas = listOf("{codigo}*"), codigo = Codigo.SONY)

    /** Datos que no se comprimen, que es cuando el .zip más ocupa. */
    private fun partida(vararg tamanos: Int): PaquetePartida {
        val c = carpeta()
        tamanos.forEachIndexed { i, n -> File(c, "ULES00001A/D$i").apply { parentFile.mkdirs(); writeBytes(Random(i).nextBytes(n)) } }
        return Partidas.empaquetar(c, listOf(Unidad("", "ULES00001A")), psp, "ppsspp", "ULES00001")
    }

    private fun ida(p: PaquetePartida) {
        val v = PaquetePartida.leer(p.zip())
        assertEquals(listOf(p.emulador, p.codigo, p.perfil, p.huella), listOf(v.emulador, v.codigo, v.perfil, v.huella))
        assertEquals(p.archivos.keys, v.archivos.keys)
        p.archivos.forEach { (n, b) -> assertContentEquals(b, v.archivos[n]) }
    }

    @Test
    fun loQueSeCreaSeLeeUnSoloArchivo() { ida(partida(64 * mib)) }

    @Test
    fun loQueSeCreaSeLeeVariosArchivos() { ida(partida(40 * mib, 24 * mib - 7, 7)); ida(partida(64 * mib - 1)) }

    @Test
    fun unByteDeMasNoSeEmpaqueta() {
        assertTrue(mensaje { partida(64 * mib + 1) }!!.startsWith("La partida ocupa demasiado"))
        assertTrue(mensaje { partida(40 * mib, 24 * mib, 1) }!!.startsWith("La partida ocupa demasiado"))
    }

    private fun zip(vararg entradas: Pair<String, ByteArray>): ByteArray = ByteArrayOutputStream().also { s -> ZipOutputStream(s).use { z -> entradas.forEach { (n, b) -> z.putNextEntry(ZipEntry(n)); if (!n.endsWith("/")) z.write(b); z.closeEntry() } } }.toByteArray()

    private val ficha = ".bisel.json" to """{"version":2,"emulador":"e","codigo":"ULES00001","perfil":"p/q"}""".toByteArray()

    /** Java no deja repetir nombres al escribir: se escribe otro igual de largo y se cambia dentro del .zip. */
    private fun conRepetido(datos: ByteArray, falso: String, bueno: String): ByteArray = String(datos, Charsets.ISO_8859_1).replace(falso, bueno).toByteArray(Charsets.ISO_8859_1)

    @Test
    fun paquetesQueNoValen() {
        val uno = "perfil/a" to byteArrayOf(1)
        assertEquals("p/q", PaquetePartida.leer(zip(ficha, uno)).perfil)
        val rotos = listOf(
            conRepetido(zip(ficha, uno, "perfil/b" to byteArrayOf(2)), "perfil/b", "perfil/a"),
            conRepetido(zip(ficha, uno, ".bisel.jsoX" to ficha.second), ".bisel.jsoX", ".bisel.json"),
            zip(ficha), zip(uno), zip(".bisel.json" to "[]".toByteArray(), uno), zip(".bisel.json" to """{"perfil":"../x"}""".toByteArray(), uno), zip(".bisel.json" to ByteArray(64 * 1024 + 1) { 32 }, uno)
        )
        rotos.forEachIndexed { i, z -> assertTrue(runCatching { PaquetePartida.leer(z) }.exceptionOrNull() is IOException, "$i") }
        assertTrue(runCatching { PaquetePartida.leer(ByteArrayInputStream(zip(ficha, uno, "b/" to ByteArray(0), "c" to ByteArray(0))), PaquetePartida.Limites(archivos = 2)) }.isFailure)
        // Y tampoco se crean: lo que no se va a poder leer no se sube.
        assertTrue(runCatching { PaquetePartida("e", "c", "", mapOf("perfil/a\\b" to byteArrayOf(1))).zip() }.exceptionOrNull() is IOException)
        assertTrue(runCatching { PaquetePartida("e", "c", "", mapOf("perfil/a" to ByteArray(64 * mib + 1))).zip() }.exceptionOrNull() is IOException)
    }

    @Test
    fun dejaDeLeerEnCuantoSePasa() {
        val datos = zip(ficha, "perfil/a" to Random(1).nextBytes(8 * mib), "perfil/b" to byteArrayOf(1))
        var leidos = 0L
        val entrada = object : FilterInputStream(ByteArrayInputStream(datos)) {
            override fun read(b: ByteArray, o: Int, n: Int) = super.read(b, o, n).also { if (it > 0) leidos += it }
        }
        assertEquals("El paquete es demasiado grande", mensaje { PaquetePartida.leer(entrada, PaquetePartida.Limites(datos = 100_000)) })
        assertTrue(leidos < 300_000, "se han leído $leidos de ${datos.size}")
    }

    /** Creada con el código de la versión 0.3.14. */
    @Test
    fun unaCopiaDeAntesSigueValiendo() {
        val antigua = javaClass.getResource("/partida-antigua.zip")!!.readBytes()
        val p = PaquetePartida.leer(antigua)
        assertEquals(listOf("ppsspp", "ULES00001", "", HUELLA_ANTIGUA), listOf(p.emulador, p.codigo, p.perfil, p.huella))
        assertContentEquals(antigua, p.zip())
    }

    /** La vuelta entera por RomM, con lo máximo que cabe. */
    @Test
    fun laPartidaMasGrandeVuelveDeRomm() {
        val p = partida(64 * mib)
        val z = p.zip()
        val url = servir { it.responder(200, z) }
        assertEquals(p.huella, File(carpeta(), "p.zip").let { f -> Romm(CuentaRomm(url, "x")).bajarPartida(1, f); PaquetePartida.leer(f) }.huella)
    }

    // Temporales

    private fun File.con(texto: String = "mío") = apply { parentFile.mkdirs(); writeText(texto) }

    @Test
    fun soloSeLimpiaLoPropioYAbandonado() {
        val c = File(carpeta(), "psx").apply { mkdirs() }
        val registro = File(carpeta(), "temporales")
        val muerta = Temporales(registro).abrir(c)
        File(muerta, "paquete.zip").con(); File(muerta, "dentro/a/b.bin").con()
        val fuera = carpeta(); File(fuera, "foto.png").con()
        Files.createSymbolicLink(File(muerta, "enlace").toPath(), fuera.toPath())
        val ajenos = listOf("Coleccion.bisel.zip/mia.iso", "Otra.bisel-tmp/mia.iso", "x.bisel.zip.parte", "x.bisel.zip.sello", "y.bisel.zip", "z.bisel-tmp", ".oculta.bisel-tmp/mia.iso").map { File(c, it).con() }
        // Como al volver a abrir Bisel: nada de lo de antes está en marcha.
        val t = Temporales(registro)
        val viva = t.abrir(c); File(viva, "paquete.zip").con()
        t.limpiar()
        assertFalse(muerta.exists())
        assertTrue(ajenos.all { it.readText() == "mío" } && File(viva, "paquete.zip").exists() && File(fuera, "foto.png").exists())
        t.soltar(viva)
        assertFalse(viva.exists())
        assertEquals("", registro.readText())
        assertEquals(0, Escaner.escanear(listOf(c.parentFile)).size)
    }

    @Test
    fun siHaCambiadoDeManosNoSeBorra() {
        val c = carpeta(); val registro = File(carpeta(), "t")
        val a = Temporales(registro).abrir(c); val b = Temporales(registro).abrir(c)
        // Donde estaba una hay ahora otra cosa, y la otra es un enlace.
        Archivos.borrar(a); File(a, "mio.iso").con()
        val lejos = carpeta(); File(lejos, Temporales.MARCA).con(File(b, Temporales.MARCA).readText()); File(lejos, "mio.iso").con()
        Archivos.borrar(b); Files.createSymbolicLink(b.toPath(), lejos.toPath())
        Temporales(registro).limpiar()
        assertTrue(File(a, "mio.iso").exists() && File(lejos, "mio.iso").exists())
    }

    @Test
    fun sinLaTarjetaSeAcuerdaParaDespues() {
        val base = carpeta(); val c = File(base, "sd/psx").apply { mkdirs() }; val registro = File(carpeta(), "t")
        val a = Temporales(registro).abrir(c)
        File(base, "sd").renameTo(File(base, "guardada"))
        Temporales(registro).limpiar()
        File(base, "guardada").renameTo(File(base, "sd"))
        assertTrue(a.exists())
        Temporales(registro).limpiar()
        assertFalse(a.exists())
    }

    @Test
    fun unTrabajoQueEmpiezaDuranteLaLimpiezaNoSePierde() {
        val c = carpeta(); val registro = File(carpeta(), "t")
        val vieja = Temporales(registro).abrir(c)
        val limpiando = CountDownLatch(1); val sigue = CountDownLatch(1)
        val t = Temporales(registro) { limpiando.countDown(); sigue.await(10, TimeUnit.SECONDS) }
        val h = thread { t.limpiar() }
        assertTrue(limpiando.await(10, TimeUnit.SECONDS))
        val nueva = t.abrir(c); File(nueva, "paquete.zip").con()
        sigue.countDown(); h.join(10_000)
        assertFalse(vieja.exists())
        assertTrue(File(nueva, "paquete.zip").exists())
        assertTrue(nueva.path in registro.readText())
    }

    // Extraer

    private fun paquete(c: File, vararg entradas: Pair<String, ByteArray>) = File(c, "p.zip").apply { writeBytes(zip(*entradas)) }

    @Test
    fun extraerNoBorraLoQueYaHabia() {
        val c = carpeta()
        val z = paquete(c, "a" to byteArrayOf(1))
        val mio = File(c, "Juego.bisel-tmp/mio.iso").con()
        Zip.extraer(z, File(c, "Juego"))
        assertEquals("mío", mio.readText())
        // Ni aunque se le diga justo ese sitio.
        assertTrue(runCatching { Zip.extraer(z, File(c, "Dos"), mio.parentFile) }.isFailure)
        assertEquals("mío", mio.readText())
        assertTrue(runCatching { Zip.extraer(z, File(c, "Juego")) }.exceptionOrNull()!!.message == "Ya existe Juego")
    }

    @Test
    fun cancelarEnElUltimoArchivo() {
        val c = carpeta()
        val z = paquete(c, "grande.bin" to Random(3).nextBytes(4 * mib))
        var trozos = 0; var cancelado = false
        val e = mensaje {
            Zip.extraer(z, File(c, "Juego"), abrir = { zf, x -> object : FilterInputStream(zf.getInputStream(x)) { override fun read(b: ByteArray, o: Int, n: Int): Int { if (++trozos == 3) cancelado = true; return super.read(b, o, minOf(n, 64 * 1024)) } } }) { !cancelado }
        }
        assertEquals("Descarga cancelada", e)
        assertEquals(3, trozos)
        assertEquals(listOf("p.zip"), c.list()!!.toList())
        // Con el último trozo ya leído, todavía está a tiempo.
        cancelado = false
        assertEquals("Descarga cancelada", mensaje { Zip.extraer(z, File(c, "Juego"), abrir = { zf, x -> object : FilterInputStream(zf.getInputStream(x)) { override fun read(b: ByteArray, o: Int, n: Int): Int = super.read(b, o, n).also { if (it < 0) cancelado = true } } }) { !cancelado } })
        assertEquals(listOf("p.zip"), c.list()!!.toList())
    }

    // Descargas

    private fun servir(f: (HttpExchange) -> Unit): String {
        servidor?.stop(0)
        val s = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        s.createContext("/") { x -> try { f(x) } catch (_: IOException) { } finally { x.close() } }
        s.start()
        servidor = s
        return "http://127.0.0.1:${s.address.port}"
    }

    private fun HttpExchange.responder(codigo: Int, datos: ByteArray, vararg cabeceras: Pair<String, String>) {
        cabeceras.forEach { (k, v) -> responseHeaders.add(k, v) }
        sendResponseHeaders(codigo, if (datos.isEmpty()) -1 else datos.size.toLong())
        if (datos.isNotEmpty()) responseBody.use { it.write(datos) }
    }

    private fun HttpExchange.desde(): Int? = requestHeaders.getFirst("Range")?.removePrefix("bytes=")?.substringBefore('-')?.toInt()

    private val todo = Random(9).nextBytes(200)

    /** Deja a medias los primeros [n] bytes de [url], como si se hubiera cortado la red. */
    private fun cortar(ruta: String, d: File, n: Int = 100, version: String = "\"v1\"", total: Int = 200): String {
        var veces = 0
        val url = servir { x -> veces++; x.responseHeaders.add("ETag", version); x.sendResponseHeaders(200, total.toLong()); x.responseBody.write(todo, 0, n); x.responseBody.flush(); x.close() } + ruta
        assertTrue(runCatching { Red.descargar(url, d) }.isFailure)
        assertFalse(d.exists())
        assertEquals(n.toLong(), Red.aMedias(url, d))
        return url
    }

    /** El mismo puerto, con otra forma de contestar. */
    private fun ahora(f: (HttpExchange) -> Unit) {
        val puerto = servidor!!.address.port
        servidor!!.stop(0)
        servidor = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), puerto), 0).apply { createContext("/") { x -> try { f(x) } catch (_: IOException) { } finally { x.close() } }; start() }
    }

    private fun limpio(d: File) = assertEquals(listOf(d.name), d.parentFile.list()!!.toList())

    @Test
    fun unTrozoCortoNoEsElArchivoEntero() {
        val d = File(carpeta(), "j.iso")
        val url = cortar("/j", d)
        // El caso de la auditoría: 100 bytes de antes y un "100-149/200". Se piden también los 50 que faltan.
        val pedidos = mutableListOf<Int?>()
        ahora { x -> val a = x.desde(); pedidos += a; val b = minOf(a!! + 50, 200); x.responder(206, todo.copyOfRange(a, b), "Content-Range" to "bytes $a-${b - 1}/200", "ETag" to "\"v1\"") }
        Red.descargar(url, d)
        assertContentEquals(todo, d.readBytes())
        assertEquals(listOf<Int?>(100, 150), pedidos)
        limpio(d)
    }

    @Test
    fun siFaltaContenidoQuedaPendiente() {
        val d = File(carpeta(), "j.iso")
        val url = cortar("/j", d)
        ahora { x -> if (x.desde() == 100) x.responder(206, todo.copyOfRange(100, 150), "Content-Range" to "bytes 100-149/200") else x.responder(503, ByteArray(0)) }
        assertTrue(runCatching { Red.descargar(url, d) }.isFailure)
        assertFalse(d.exists())
        assertEquals(150, Red.aMedias(url, d))
        ahora { x -> val a = x.desde()!!; x.responder(206, todo.copyOfRange(a, 200), "Content-Range" to "bytes $a-199/200") }
        Red.descargar(url, d)
        assertContentEquals(todo, d.readBytes())
    }

    @Test
    fun trozosQueNoSonLosPedidos() {
        listOf("bytes 90-199/200", "bytes 100-198/200", "bytes 100-199/300", "bytes 100-199/150", "bytes 199-100/200", "nada", null).forEach { r ->
            val d = File(carpeta(), "j.iso")
            val url = cortar("/j", d)
            var veces = 0
            ahora { x -> veces++; if (x.desde() != null) x.responder(206, todo.copyOfRange(100, 200), *listOfNotNull(r?.let { "Content-Range" to it }).toTypedArray()) else x.responder(200, todo) }
            Red.descargar(url, d)
            assertContentEquals(todo, d.readBytes(), "$r")
            assertEquals(2, veces, "$r")
        }
        // Otra versión en la respuesta, aunque el tramo cuadre.
        val d = File(carpeta(), "j.iso")
        val url = cortar("/j", d)
        val nueva = Random(5).nextBytes(200)
        ahora { x -> x.desde()?.let { x.responder(206, nueva.copyOfRange(it, 200), "Content-Range" to "bytes $it-199/200", "ETag" to "\"v2\"") } ?: x.responder(200, nueva, "ETag" to "\"v2\"") }
        Red.descargar(url, d)
        assertContentEquals(nueva, d.readBytes())
    }

    @Test
    fun unServidorQueSiempreMienteNoDaVueltas() {
        val d = File(carpeta(), "j.iso")
        val url = cortar("/j", d)
        var veces = 0
        ahora { x -> veces++; x.responder(206, todo.copyOfRange(0, 50), "Content-Range" to if (x.desde() == null) "bytes 0-49/200" else "bytes 7-56/200", "ETag" to "\"v1\"") }
        assertTrue(runCatching { Red.descargar(url, d) }.isFailure)
        assertFalse(d.exists())
        assertTrue(veces <= 4, "$veces")
        veces = 0
        ahora { x -> veces++; x.responder(416, ByteArray(0), "Content-Range" to "bytes */200") }
        assertTrue(runCatching { Red.descargar(url, d) }.isFailure)
        assertTrue(veces <= 2, "$veces")
    }

    @Test
    fun haCambiadoEnElServidor() {
        val d = File(carpeta(), "j.iso")
        val url = cortar("/j", d)
        val nueva = Random(5).nextBytes(60)
        var condicion: String? = null
        ahora { x -> condicion = x.requestHeaders.getFirst("If-Range"); x.responder(200, nueva, "ETag" to "\"v2\"") }
        Red.descargar(url, d)
        assertEquals("\"v1\"", condicion)
        assertContentEquals(nueva, d.readBytes())
        limpio(d)
    }

    @Test
    fun respuestasSinArchivo() {
        listOf(201, 202, 203, 204, 205).forEach { codigo ->
            val d = File(carpeta(), "j.iso")
            val url = servir { x -> x.responder(codigo, ByteArray(0)) }
            assertTrue(runCatching { Red.descargar(url, d) }.exceptionOrNull().let { it is FalloRed && it.codigo == codigo }, "$codigo")
            assertEquals(0, d.parentFile.list()!!.size, "$codigo")
        }
    }

    @Test
    fun yaEstabaEnteroAlPedirlo() {
        // Se cerró Bisel entre el último byte y el cambio de nombre.
        val d = File(carpeta(), "j.iso")
        val url = cortar("/j", d, 100)
        val parte = d.parentFile.listFiles()!!.single { it.name.endsWith(".parte") }
        parte.appendBytes(todo.copyOfRange(100, 200))
        ahora { x -> if (x.desde() == 200) x.responder(416, ByteArray(0), "Content-Range" to "bytes */200", "ETag" to "\"v1\"") else x.responder(500, ByteArray(0)) }
        Red.descargar(url, d)
        assertContentEquals(todo, d.readBytes())
        // Mide lo mismo, pero ya es otro: de cero.
        val e = File(carpeta(), "j.iso")
        val otra = cortar("/j", e, 100)
        e.parentFile.listFiles()!!.single { it.name.endsWith(".parte") }.appendBytes(ByteArray(100))
        ahora { x -> if (x.desde() == 200) x.responder(416, ByteArray(0), "Content-Range" to "bytes */200", "ETag" to "\"v2\"") else x.responder(200, todo, "ETag" to "\"v2\"") }
        Red.descargar(otra, e)
        assertContentEquals(todo, e.readBytes())
    }

    @Test
    fun sinSaberElTamano() {
        val d = File(carpeta(), "j.iso")
        fun sin(n: Int) = servir { x -> x.sendResponseHeaders(200, 0); x.responseBody.use { it.write(todo, 0, n) } }
        Red.descargar(sin(200), d)
        assertContentEquals(todo, d.readBytes())
        // El catálogo dice que falta algo. Si dice que mide menos, es el catálogo el que está atrasado.
        val e = File(carpeta(), "j.iso")
        assertTrue(runCatching { Red.descargar(sin(150), e, esperado = 200) }.isFailure)
        assertFalse(e.exists())
        Red.descargar(sin(200), e, esperado = 120)
        assertEquals(200, e.length())
        // Si el servidor lo dice, manda él.
        val f = File(carpeta(), "j.iso")
        Red.descargar(servir { x -> x.responder(200, todo) }, f, esperado = 5_000)
        assertEquals(200, f.length())
    }

    @Test
    fun noPisaLoDeNadie() {
        val c = carpeta()
        val d = File(c, "j.iso")
        val ajenos = listOf("j.iso.parte", "j.iso.sello").map { File(c, it).con() }
        // Alguien pone un archivo con ese nombre mientras se descarga.
        val url = servir { x -> d.writeText("ajeno"); x.responder(200, todo, "ETag" to "\"v1\"") }
        assertEquals("Ya existe j.iso", mensaje { Red.descargar(url, d) })
        assertEquals("ajeno", d.readText())
        assertTrue(ajenos.all { it.readText() == "mío" })
        // Un archivo de otro justo con el nombre de la parte: se usa otro nombre.
        d.delete(); Red.descartar(url, d)
        val nombre = Parcial(d, "$url?").datos
        nombre.con()
        ahora { x -> x.responder(200, todo) }
        Red.descargar(url, d)
        assertEquals("mío", nombre.readText())
        assertContentEquals(todo, d.readBytes())
    }

    @Test
    fun loQueHayAMediasEsDeSuOrigen() {
        val d = File(carpeta(), "j.iso")
        val url = cortar("/servidor1/j?id=7&password=muysecreta", d)
        assertEquals(0, Red.aMedias(url.replace("servidor1", "servidor2"), d))
        assertEquals(0, Red.aMedias(url.replace("id=7", "id=8"), d))
        // La clave no se guarda, y cambiarla no obliga a empezar de cero.
        assertEquals(100, Red.aMedias(url.replace("muysecreta", "otra"), d))
        assertTrue(d.parentFile.listFiles()!!.filter { it.name.endsWith(".sello") }.none { "muysecreta" in it.readText() || "servidor1" in it.readText() })
        Red.descartar(url.replace("id=7", "id=8"), d)
        assertEquals(100, Red.aMedias(url, d))
        Red.descartar(url, d)
        assertEquals(0, d.parentFile.list()!!.size)
    }

    @Test
    fun cancelarAntesDePublicar() {
        val d = File(carpeta(), "j.iso")
        var fin = false
        val url = servir { x -> x.responder(200, todo) }
        assertEquals("Descarga cancelada", mensaje { Red.descargar(url, d, seguir = { !fin }) { h, _ -> if (h == 200L) fin = true } })
        assertFalse(d.exists())
    }

    @Test
    fun dosALaVezNoSePisan() {
        val d = File(carpeta(), "j.iso")
        val dentro = CountDownLatch(1); val sigue = CountDownLatch(1)
        val url = servir { x -> dentro.countDown(); sigue.await(10, TimeUnit.SECONDS); x.responder(200, todo, "ETag" to "\"v1\"") }
        val h = thread { Red.descargar(url, d) }
        assertTrue(dentro.await(10, TimeUnit.SECONDS))
        assertEquals("j.iso ya se está descargando", mensaje { Red.descargar(url, d) })
        Red.descartar(url, d)
        sigue.countDown(); h.join(10_000)
        assertContentEquals(todo, d.readBytes())
    }

    @Test
    fun nombresLargos() {
        val d = File(carpeta(), "ñ".repeat(125) + ".iso")
        Red.descargar(servir { x -> x.responder(200, todo) }, d)
        limpio(d)
    }

    // Escáner

    private fun raices(n: Int): List<File> = carpeta().let { b -> (1..n).map { File(b, "sd$it").apply { File(this, "PSP/Juego.iso").con("$it") } } }
    private fun ids(l: List<Juego>) = l.associate { it.ruta.substringAfterLast("/sd").take(1) to it.id }

    @Test
    fun tresCopiasDelMismoJuego() {
        val (a, b, c) = raices(3)
        val primera = Escaner.mirar(listOf(a, b, c)).juegos
        val i = ids(primera)
        assertEquals("psp:Juego.iso", i["1"]); assertEquals("psp:Juego.iso@PSP", i["2"])
        assertTrue(i["3"]!!.startsWith("psp:Juego.iso@PSP@"))
        assertEquals(3, i.values.toSet().size)
        // Repetir una carpeta no añade nada, y con dos todo sigue como siempre.
        assertEquals(primera, Escaner.mirar(listOf(a, b, c, a, File(a, "PSP"))).juegos)
        assertEquals(listOf("psp:Juego.iso", "psp:Juego.iso@PSP"), Escaner.escanear(listOf(a, b)).map { it.id })
        // Otro orden no cambia de dueño los favoritos ni las partidas.
        listOf(listOf(c, b, a), listOf(b, c, a)).forEach { assertEquals(i, ids(Escaner.mirar(it, primera).juegos)) }
    }

    @Test
    fun quitarYPonerTarjetasEnOtroOrden() {
        val r = raices(3); val (a, b, c) = r
        val i = ids(Escaner.mirar(r).juegos)
        var antes = Escaner.mirar(r).juegos
        fun sin(vararg f: File, orden: List<File> = r) {
            f.forEach { assertTrue(it.renameTo(File(it.path + "-fuera"))) }
            antes = Escaner.mirar(orden, antes).juegos
            assertEquals(i, ids(antes))
            f.forEach { File(it.path + "-fuera").renameTo(it) }
        }
        sin(a); sin(a, b); sin(c); sin(a, b, c); sin(b, orden = listOf(c, a, b))
        antes = Escaner.mirar(listOf(c, a, b), antes).juegos
        assertEquals(i, ids(antes))
        // Borrado de verdad, con su carpeta puesta: como siempre, el nombre corto pasa al siguiente.
        File(a, "PSP/Juego.iso").delete()
        assertEquals("psp:Juego.iso", ids(Escaner.mirar(r, antes).juegos)["2"])
    }

    @Test
    fun laMismaBibliotecaEnUnaTarjetaNueva() {
        val (a, b) = raices(2)
        val antes = Escaner.mirar(listOf(a)).juegos
        a.renameTo(File(a.path + "-fuera"))
        val ahora = Escaner.mirar(listOf(a, b), antes).juegos
        assertEquals(listOf("psp:Juego.iso" to File(b, "PSP/Juego.iso").path), ahora.map { it.id to it.ruta })
    }

    @Test
    fun noPoderLeerNoEsEstarVacia() {
        val (a, b) = raices(2)
        val antes = Escaner.mirar(listOf(a, b)).juegos
        fun ciega(ciego: File) = Escaner.mirar(listOf(a, b), antes, listar = { if (it == ciego) null else it.listFiles() })
        listOf(a, File(a, "PSP")).forEach { v -> val r = ciega(v); assertEquals(antes, r.juegos); assertEquals(listOf(v.path), r.sinLeer) }
        assertEquals(mapOf(a.path to Escaner.Raiz.ILEGIBLE, b.path to Escaner.Raiz.LEIDA), ciega(a).raices)
        assertEquals(setOf(Escaner.Raiz.LEIDA), ciega(File(a, "PSP")).raices.values.toSet())
        File(a, "PSP/Juego.iso").delete()
        val sin = Escaner.mirar(listOf(a, b, File(a, "otra")), antes)
        assertEquals(1, sin.juegos.size)
        assertEquals(listOf(Escaner.Raiz.LEIDA, Escaner.Raiz.LEIDA, Escaner.Raiz.AUSENTE), sin.raices.values.toList())
    }

    @Test
    fun laBusquedaSeInterrumpe() {
        val r = raices(3)
        val miradas = AtomicInteger()
        assertTrue(runCatching { Escaner.mirar(r, seguir = { miradas.get() < 2 }, listar = { miradas.incrementAndGet(); it.listFiles() }) }.exceptionOrNull() is Escaner.Interrumpido)
        assertEquals(2, miradas.get())
    }

    // Archivos

    @Test
    fun siNoSePuedeEscribirQuedaLoDeAntes() {
        val f = File(carpeta(), "juegos.json").con("[1]")
        assertTrue(runCatching { Archivos.escribir(f) { it.writeText("[1,2"); throw IOException("sin sitio") } }.isFailure)
        assertEquals("[1]", f.readText())
        limpio(f)
        assertFalse(Archivos.escribir(f, { false }) { it.writeText("viejo") })
        assertEquals("[1]", f.readText())
        // Una carpeta con cosas en su lugar: el cambio de nombre falla y se dice.
        val d = File(carpeta(), "x").apply { File(this, "algo").con() }
        assertEquals("No se puede guardar x", mensaje { Archivos.escribir(d) { it.writeText("a") } })
        limpio(d)
    }

    @Test
    fun huellaDeUnaRomGrande() {
        fun antes(f: File) = java.security.MessageDigest.getInstance("MD5").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
        listOf(0, 1, 128 * 1024, 128 * 1024 + 1, 64 * mib - 1).forEach { n ->
            val f = File(carpeta(), "r.gba").apply { writeBytes(Random(n).nextBytes(n)) }
            assertEquals(antes(f), Archivos.md5(f), "$n")
        }
        assertNotEquals(Archivos.huella("a"), Archivos.huella("b"))
    }

    // 06: imágenes y modelos elegidos

    private fun glb(que: String) = "glTF".toByteArray() + ByteArray(20) + que.toByteArray()

    private fun conModelos(f: (File, Temporales) -> Unit) = carpeta().let { d -> val privada = File(d, "privada").apply { mkdirs() }; f(File(d, "3d").apply { mkdirs() }, Temporales(File(privada, "registro"))) }

    @Test fun modeloNuevoConSuCredito() = conModelos { d, t ->
        File(d, "modelo-1700000000.glb").apply { writeBytes(glb("viejo")); setLastModified(1_000) }; File(d, "credito.txt").writeText("Ana")
        assertEquals("Ana", Modelos.credito(Modelos.elegido(d)!!))
        Modelos.poner(d, t, "Luis") { it.writeBytes(glb("nuevo")) }
        assertEquals(2, d.list()!!.size); assertEquals("Luis", Modelos.credito(Modelos.elegido(d)!!)); assertContentEquals(glb("nuevo"), Modelos.elegido(d)!!.readBytes())
    }

    @Test fun siElModeloFallaSigueElDeAntes() = conModelos { d, t ->
        Modelos.poner(d, t, "Ana") { it.writeBytes(glb("viejo")) }
        val habia = d.list()!!.toSet()
        assertFailsWith<IOException> { Modelos.poner(d, t, "Luis") { it.writeBytes(ByteArray(50)); throw IOException("ENOSPC") } }
        assertFailsWith<Ilegible> { Modelos.poner(d, t, "Luis") { it.writeText("<html>") } }
        assertFailsWith<Ilegible> { Modelos.poner(d, t, "Luis") { } }
        assertEquals(habia, d.list()!!.toSet()); assertEquals("Ana", Modelos.credito(Modelos.elegido(d)!!)); assertContentEquals(glb("viejo"), Modelos.elegido(d)!!.readBytes())
    }

    @Test fun siNoSePuedePublicarSigueElDeAntes() = conModelos { d, t ->
        Modelos.poner(d, t, "Ana", { 1_000 }) { it.writeBytes(glb("viejo")) }
        val habia = d.list()!!.toSet()
        // Alguien ocupa el nombre: el cambio de nombre falla.
        assertFailsWith<IOException> { Modelos.poner(d, t, "Luis", { 5_000 }) { it.writeBytes(glb("nuevo")); File(d, "modelo-5000.glb").mkdirs() } }
        assertEquals(habia + "modelo-5000.glb", d.list()!!.toSet()); assertEquals("Ana", Modelos.credito(File(d, "modelo-1000.glb")))
    }

    @Test fun dosEleccionesEnElMismoInstante() = conModelos { d, t ->
        Modelos.poner(d, t, "Ana", { 1_000 }) { it.writeBytes(glb("uno")) }
        Modelos.poner(d, t, "Luis", { 1_000 }) { it.writeBytes(glb("dos")) }
        // Y con el reloj atrasado.
        val f = Modelos.poner(d, t, "Eva", { 10 }) { it.writeBytes(glb("tres")) }
        assertEquals("modelo-1002.glb", f.name); assertEquals(setOf("modelo-1002.glb", "modelo-1002.txt"), d.list()!!.toSet()); assertEquals("Eva", Modelos.credito(Modelos.elegido(d)!!))
    }

    /** Un cierre entre publicar el nuevo y quitar el viejo: al arrancar, modelo y crédito son del mismo. */
    @Test fun trasUnCierreModeloYCreditoCoinciden() = conModelos { d, t ->
        Modelos.poner(d, t, "Ana", { 1_000 }) { it.writeBytes(glb("viejo")) }.setLastModified(1_000)
        val r = Recambio(d, t, { 2_000 }) { it.endsWith(".glb") }
        r.preparar({ "modelo-$it.glb" }, antes = { File(d, "modelo-$it.txt").writeText("Luis") }) { it.writeBytes(glb("nuevo")) }
        assertEquals("Luis", Modelos.credito(Modelos.elegido(d)!!)); assertContentEquals(glb("nuevo"), Modelos.elegido(d)!!.readBytes())
        Modelos.elegido(d)!!.delete()
        assertEquals("Ana", Modelos.credito(Modelos.elegido(d)!!))
    }

    @Test fun retirarRespetaLoQueUsaOtroYLoAjeno() = conModelos { d, t ->
        val otro = File(d, "Juego.900.png").apply { writeText("x") }; val ajeno = File(d, "Juego 2.png").apply { writeText("x") }; File(d, "Juego.800.png").writeText("x")
        val r = Recambio(d, t, { 1_000 }) { it.startsWith("Juego.") }
        r.retirar(r.preparar({ "Juego.$it.png" }) { it.writeText("nueva") }) { it == otro }
        assertEquals(setOf(otro.name, ajeno.name, "Juego.1000.png"), d.list()!!.toSet())
    }

    // 14: espacio

    @Test fun espacio() {
        val gib = 1L shl 30; val m = Espacio.MARGEN
        assertEquals(2 * gib + m, Espacio.falta(gib, true, 0, 3 * gib / 2))
        assertNull(Espacio.falta(gib, false, 0, 3 * gib / 2))
        assertNull(Espacio.falta(gib, false, 0, gib + m)); assertEquals(gib + m, Espacio.falta(gib, false, 0, gib + m - 1))
        assertNull(Espacio.falta(gib, false, gib - 10, m + 10)); assertEquals(m + 10, Espacio.falta(gib, false, gib - 10, m + 9))
        // El .zip de un paquete no se continúa: lo que hubiera a medias no descuenta.
        assertEquals(2 * gib + m, Espacio.falta(gib, true, gib / 2, gib))
        assertEquals(m, Espacio.falta(0, false, 0, m - 1)); assertNull(Espacio.falta(0, true, 0, m))
    }

    private companion object { const val HUELLA_ANTIGUA = "dcd4d0ed08496f87e65eb5e11f01a9f9c9a50835" }
}
