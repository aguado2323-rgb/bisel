package com.bisel.nucleo

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Pruebas contra servicios de verdad. Solo se ejecutan en el flujo de pruebas, que monta un RomM y
 * define estas variables; en una compilación normal no hacen nada.
 */
class IntegracionTest {
    private val url = System.getenv("BISEL_ROMM")
    private val red = System.getenv("BISEL_RED") != null

    private fun archivo(texto: String) = java.io.File.createTempFile("bisel", ".zip").apply { deleteOnExit(); writeText(texto) }

    @Test
    fun rommDeVerdad() {
        if (url.isNullOrEmpty()) return
        println("RomM " + Romm.version(url))
        assertTrue(runCatching { Romm.entrar(url, "admin", "mala") }.exceptionOrNull().let { it is FalloRed && it.codigo == 401 })
        val cuenta = Romm.entrar(url, "admin", "Bisel-1234")
        assertTrue(cuenta.acceso.startsWith("Bearer rmm_"), "tiene que cambiar la contraseña por una clave propia")
        val r = Romm(cuenta)
        assertEquals("admin", r.usuario())
        val plataformas = r.plataformas()
        println(plataformas.joinToString { "${it.carpeta}=${it.consola?.id}:${it.juegos}" })
        val juegos = plataformas.flatMap { r.juegos(it) }
        println(juegos.joinToString { "${it.consola}/${it.archivo} ${it.tamano} varios=${it.varios}" })
        assertEquals(setOf("psp/Orbita.iso", "gba/Cometa.gba", "ps2/Dos discos", "switch/Dr. Carpeta.nsp"), juegos.map { it.consola + "/" + it.archivo }.toSet())
        assertTrue(juegos.first { it.consola == "ps2" }.varios)

        val c = Files.createTempDirectory("romm").toFile()
        val cometa = juegos.first { it.archivo == "Cometa.gba" }
        val destino = File(c, "Cometa.gba")
        // Descarga cortada a medias: la segunda vez continúa donde se quedó.
        var pasos = 0
        assertTrue(runCatching { r.descargar(cometa, destino, { pasos++ < 3 }) { _, _ -> } }.isFailure)
        assertTrue(!destino.exists() && File(destino.path + ".parte").length() in 1 until cometa.tamano)
        r.descargar(cometa, destino, { true }) { _, _ -> }
        assertEquals(cometa.tamano, destino.length())
        assertEquals(System.getenv("BISEL_COMETA"), java.security.MessageDigest.getInstance("SHA-1").digest(destino.readBytes()).joinToString("") { "%02x".format(it) })

        // Varios discos: RomM los entrega en un .zip hecho al vuelo.
        val discos = juegos.first { it.consola == "ps2" }
        val zip = File(c, "Dos discos.bisel.zip")
        r.descargar(discos, zip, { true }) { _, _ -> }
        Zip.extraer(zip, File(c, "Dos discos"))
        println("BIEN Dos discos: " + File(c, "Dos discos").walkTopDown().filter { it.isFile }.joinToString { "${it.name}=${it.length()}" })
        assertEquals("uno\n", File(c, "Dos discos/Dos discos (Disc 1).chd").readText())
        assertEquals("dos\n", File(c, "Dos discos/Dos discos (Disc 2).chd").readText())
        // Una carpeta con un solo archivo dentro.
        val dentro = juegos.first { it.consola == "switch" }
        assertEquals("Dr. Carpeta.nsp", dentro.archivo)
        assertTrue(!dentro.varios && "dr. carpeta" in dentro.nombres)
        File(c, "n.nsp").let { r.descargar(dentro, it, { true }) { _, _ -> }; assertEquals("nsp\n", it.readText()) }

        // Imágenes del servidor: los iconos de plataforma son archivos suyos y no necesitan claves.
        val icono = r.imagenesConsola(Consolas.porId("ps2")!!, Arte.ICONO).first()
        println("BIEN icono de RomM: ${icono.url} " + Red.pedir(icono.url).let { "${it.codigo} ${it.cabecera("content-type")} ${it.cuerpo.size}" })
        println("BIEN logo de RomM: " + r.imagenesConsola(Consolas.porId("ps2")!!, Arte.LOGO))
        println("BIEN imágenes de RomM: " + Arte.entries.map { r.imagenes(cometa.id, it).size })
        println("Carátulas por RomM: " + runCatching { r.buscarCaratulas("Hades").size }.exceptionOrNull()?.message)

        val orbita = juegos.first { it.archivo == "Orbita.iso" }
        assertTrue(r.partidas(orbita.id).none { it.ranura == "prueba" })
        val uno = r.subirPartida(orbita.id, "Orbita.zip", archivo("uno"), "ppsspp", "prueba")
        Thread.sleep(1100)
        val dos = r.subirPartida(orbita.id, "Orbita.zip", archivo("dos"), "ppsspp", "prueba")
        assertTrue(dos.fecha > uno.fecha)
        val ultima = r.partidas(orbita.id).first { it.ranura == "prueba" }
        assertEquals(dos.id, ultima.id)
        assertEquals("dos", archivo("").also { r.bajarPartida(ultima.id, it) }.readText())

        val datos = runCatching { r.leerDatos("prueba") }
        println("Datos de aplicaciones: $datos")
        if (runCatching { r.guardarDatos("prueba", "a", null) }.getOrDefault(false)) {
            val (texto, etiqueta) = r.leerDatos("prueba")!!
            assertEquals("a", texto)
            assertTrue(!r.guardarDatos("prueba", "b", "\"otra\""))
            assertTrue(r.guardarDatos("prueba", "b", etiqueta))
            assertEquals("b", r.leerDatos("prueba")!!.first)
        }
    }

    @Test
    fun sitiosSinCuenta() {
        if (!red) return
        Actualizar.clave = System.getenv("GITHUB_TOKEN")
        val fallos = mutableListOf<String>()
        fun probar(nombre: String, f: () -> String) = runCatching(f).onSuccess { println("BIEN $nombre: $it") }.onFailure { println("MAL $nombre: ${it.message}"); fallos += nombre }
        val ps2 = Consolas.porId("ps2")!!
        probar("Libretro") { Libretro().datos(Consulta("Gran Turismo 4", ps2, "Gran Turismo 4 (Europe)"))!!.also { assertTrue(Red.pedir(it.portada!!).correcta) }.portada!! }
        probar("Libretro por título") { Libretro().datos(Consulta("Final Fantasy VII", Consolas.porId("psx")!!, "ff7"))!!.portada!! }
        probar("Steam") { Steam.buscar("Hades").first().let { s -> assertTrue(Red.pedir(Steam.portada(s.app)).correcta); Steam.ficha(s.app).toString().take(200) } }
        probar("Steam, juegos nuevos") {
            listOf("CONTROL Resonant", "Cyberpunk 2077", "Forza Horizon 6", "Death Stranding 2", "Half-Life 2 Episode One", "Half-Life 2 Episode Two", "Crimson Desert", "Dispatch", "Gears of War E-Day", "Half-Life 2", "Grand Theft Auto IV The Complete Edition", "Half-Life 2 Lost Coast", "Pragmata", "Mouthwashing", "Onimusha Way of the Sword", "Resident Evil Requiem", "Red Dead Redemption 2", "Outer Wilds").joinToString("\nBIEN  ") { t ->
                val d = Steam.datos(Consulta(t, Consolas.porId("pc")!!, t))
                "$t: " + (d?.let { x -> listOf(x.portada, x.fondo, x.logo).joinToString(" ") { u -> if (u == null) "-" else "${Red.pedir(u).correcta} ${u.substringAfter("apps/")}" } } ?: "no está")
            }
        }
        listOf("CONTROL Resonant", "Forza Horizon 6", "Death Stranding 2", "Half-Life 2 Episode One", "Gears of War E-Day").forEach { t ->
            println("Datos de búsqueda $t: " + runCatching { Steam.buscar(t).take(5).joinToString { "${it.app}=${it.titulo}" } }.getOrElse { it.message } + " // " +
                runCatching { Red.pedir("https://steamcommunity.com/actions/SearchApps/" + java.net.URLEncoder.encode(t, "UTF-8").replace("+", "%20")).cuerpo.decodeToString().take(400) }.getOrElse { it.message })
        }
        println("Datos de Steam: " + Red.pedir("https://api.steampowered.com/IStoreBrowseService/GetItems/v1/?" + Red.consulta("input_json" to """{"ids":[{"appid":3669870}],"context":{"language":"spanish","country_code":"ES"},"data_request":{"include_assets":true}}""")).cuerpo.decodeToString().let { it.substring(it.indexOf("\"assets\"").coerceAtLeast(0)) }.take(3000))
        // Imágenes de consolas: qué archivos escogidos existen y qué dibujos responden.
        Consolas.todas.forEach { c ->
            listOf(Arte.PORTADA to Commons.fotos, Arte.LOGO to Commons.logos).forEach { (arte, lista) ->
                val nombres = lista[c.id] ?: return@forEach
                probar("Wikimedia ${c.id} ${arte.name}") {
                    val hay = Commons.archivos(nombres, 960)
                    System.getenv("BISEL_IMAGENES")?.let { d -> hay.forEachIndexed { i, h -> Red.pedir(h.url).takeIf { it.correcta }?.let { r -> File(d, "${c.id}-${arte.name}-$i").apply { parentFile.mkdirs() }.writeBytes(r.cuerpo) } } }
                    assertTrue(hay.isNotEmpty(), "ninguna existe")
                    hay.joinToString { "${it.titulo} (${it.credito})" }
                }
            }
        }
        probar("Dibujos de consolas") { Dibujo.entries.sumOf { d -> Consolas.todas.count { c -> Red.pedir(DibujosLibretro.url(c, d)!!, "HEAD").correcta } }.toString().also { assertEquals((Dibujo.entries.size * Consolas.todas.size).toString(), it) } }
        probar("Logo de Libretro") { Libretro().datos(Consulta("Gran Turismo 4", ps2, "x", artes = setOf(Arte.LOGO)))!!.logo!!.also { assertTrue(Red.pedir(it).correcta) } }
        val catalogo = File("../app/src/main/assets/emuladores.json").readText()
        (Emuladores.leer(catalogo).flatMap { it.origenes.entries.map { o -> o.key to o.value } } + Emuladores.leerApps(catalogo).toList()).filter { "bisel" !in it.first }
            .forEach { (p, o) -> probar(p) { Actualizar.ultima(o)?.let { assertEquals(p, paqueteDe(it.paquete.url), it.paquete.nombre); "${it.etiqueta} ${it.paquete.nombre} ${it.paquete.tamano}" } ?: error("sin APK") } }
        assertNull(fallos.joinToString().ifEmpty { null })
    }

    /** De qué app es el APK de esa dirección, sin bajarlo entero: el índice del zip y, con él, el manifiesto. */
    private fun paqueteDe(url: String): String? {
        fun trozo(desde: Long, hasta: Long) = (java.net.URI(url).toURL().openConnection() as java.net.HttpURLConnection).run {
            setRequestProperty("Range", "bytes=$desde-$hasta"); setRequestProperty("User-Agent", Red.agente); connectTimeout = 20_000; readTimeout = 30_000
            check(responseCode == 206) { "no deja leer por trozos ($responseCode)" }
            inputStream.use { it.readBytes() } to getHeaderField("Content-Range").substringAfter('/').toLong()
        }
        fun leer(b: ByteArray) = java.nio.ByteBuffer.wrap(b).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        val total = trozo(0, 0).second
        val cola = trozo(maxOf(0, total - 65_557), total - 1).first
        val fin = (cola.size - 22 downTo 0).first { leer(cola).getInt(it) == 0x06054b50 }
        val indice = leer(cola).let { val desde = it.getInt(fin + 16).toLong() and 0xffffffffL; trozo(desde, desde + it.getInt(fin + 12) - 1).first }
        val i = leer(indice)
        var en = 0
        while (en < indice.size) {
            val largo = i.getShort(en + 28).toInt() and 0xffff
            if (String(indice, en + 46, largo) == "AndroidManifest.xml") {
                val desde = i.getInt(en + 42).toLong() and 0xffffffffL
                val mide = i.getInt(en + 20)
                val b = trozo(desde, minOf(total - 1, desde + 30 + 65_535 + mide)).first
                val datos = 30 + (leer(b).getShort(26).toInt() and 0xffff) + (leer(b).getShort(28).toInt() and 0xffff)
                return paqueteDelManifiesto(if (i.getShort(en + 10).toInt() == 0) b.copyOfRange(datos, datos + mide) else java.util.zip.InflaterInputStream(b.inputStream(datos, mide), java.util.zip.Inflater(true)).readBytes())
            }
            en += 46 + largo + (i.getShort(en + 30).toInt() and 0xffff) + (i.getShort(en + 32).toInt() and 0xffff)
        }
        return null
    }

    /** El manifiesto va compilado: primero la tabla de textos y después las etiquetas, que los nombran por su número. */
    private fun paqueteDelManifiesto(xml: ByteArray): String? {
        val b = java.nio.ByteBuffer.wrap(xml).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        val tabla = 8
        val en8 = b.getInt(tabla + 16) and 0x100 != 0
        fun texto(n: Int): String {
            var p = tabla + b.getInt(tabla + 20) + b.getInt(tabla + 28 + 4 * n)
            if (!en8) return (b.getShort(p).toInt() and 0xffff).let { String(xml, p + 2, it * 2, Charsets.UTF_16LE) }
            repeat(2) { p += if (xml[p] < 0) 2 else 1 }
            return String(xml, p, (p until xml.size).first { xml[it].toInt() == 0 } - p)
        }
        var p = tabla + b.getInt(tabla + 4)
        while (p < xml.size) {
            // La primera etiqueta es <manifest>.
            if (b.getShort(p).toInt() == 0x0102) {
                val atributos = p + 16 + b.getShort(p + 24)
                return (0 until b.getShort(p + 28)).map { atributos + it * 20 }.firstOrNull { texto(b.getInt(it + 4)) == "package" }?.let { texto(b.getInt(it + 8)) }
            }
            p += b.getInt(p + 4)
        }
        return null
    }
}
