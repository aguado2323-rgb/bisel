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

        val orbita = juegos.first { it.archivo == "Orbita.iso" }
        assertTrue(r.partidas(orbita.id).none { it.ranura == "prueba" })
        val uno = r.subirPartida(orbita.id, "Orbita.zip", "uno".toByteArray(), "ppsspp", "prueba")
        Thread.sleep(1100)
        val dos = r.subirPartida(orbita.id, "Orbita.zip", "dos".toByteArray(), "ppsspp", "prueba")
        assertTrue(dos.fecha > uno.fecha)
        val ultima = r.partidas(orbita.id).first { it.ranura == "prueba" }
        assertEquals(dos.id, ultima.id)
        assertEquals("dos", r.bajarPartida(ultima.id).toString(Charsets.UTF_8))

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
        val catalogo = File("../app/src/main/assets/emuladores.json").readText()
        (Emuladores.leer(catalogo).flatMap { it.origenes.entries.map { o -> o.key to o.value } } + Emuladores.leerApps(catalogo).toList()).filter { "bisel" !in it.first }
            .forEach { (p, o) -> probar(p) { Actualizar.ultima(o)?.let { "${it.etiqueta} ${it.paquete.nombre} ${it.paquete.tamano}" } ?: error("sin APK") } }
        assertNull(fallos.joinToString().ifEmpty { null })
    }
}
