package com.bisel.nucleo

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json

class FasesTest {
    private fun carpeta() = Files.createTempDirectory("bisel").toFile()
    private fun juego(titulo: String, consola: String = "ps2", ruta: String = "/r/$titulo.iso") = Juego("$consola:$ruta", titulo, consola, ruta)
    private val catalogo = File("../app/src/main/assets/emuladores.json").let { if (it.isFile) it else File("app/src/main/assets/emuladores.json") }.readText()

    @Test
    fun titulosEscritosDeOtraForma() {
        assertEquals(1.0, Buscar.parecido("The Legend of Zelda: Ocarina of Time", "Legend of Zelda, The - Ocarina of Time"))
        assertEquals(1.0, Buscar.parecido("Final Fantasy VII", "Final Fantasy 7"))
        assertEquals(1.0, Buscar.parecido("Pokémon Edición Negra", "Pokemon Edicion Negra"))
        assertTrue(Buscar.parecido("Gran Turismo 3", "Gran Turismo 4") < .72)
        assertNull(Buscar.mejor("Gran Turismo 3", listOf("Gran Turismo 4", "Gran Turismo")) { it })
        assertEquals("God of War II", Buscar.mejor("God of War 2", listOf("God of War", "God of War II", "God of War III")) { it })
    }

    @Test
    fun buscarEnLaBiblioteca() {
        val js = listOf("Grand Theft Auto San Andreas", "Gran Turismo 4", "Ágata", "Metal Gear Solid", "Metroid").map { juego(it) }
        assertEquals(listOf("Grand Theft Auto San Andreas"), Buscar.filtrar("gta", js).map { it.titulo })
        assertEquals(listOf("Ágata"), Buscar.filtrar("aga", js).map { it.titulo })
        assertEquals(listOf("Metal Gear Solid"), Buscar.filtrar("solid", js).map { it.titulo })
        assertEquals(listOf("Metal Gear Solid", "Metroid"), Buscar.filtrar("met", js).map { it.titulo })
        assertTrue(Buscar.filtrar("  ", js).isEmpty())
    }

    @Test
    fun direccionesDeRomm() {
        assertEquals("http://192.168.1.10:8080", Romm.direccion(" 192.168.1.10:8080/ "))
        assertEquals("http://romm.local", Romm.direccion("romm.local"))
        assertEquals("http://servidor:3000", Romm.direccion("servidor:3000"))
        assertEquals("https://romm.midominio.es", Romm.direccion("romm.midominio.es"))
        assertEquals("http://romm.midominio.es", Romm.direccion("http://romm.midominio.es/api"))
    }

    @Test
    fun elNombreDelServidorNoSaleDeLaCarpeta() {
        assertEquals("passwd", Romm.nombreSeguro("../../etc/passwd"))
        assertEquals("juego.iso", Romm.nombreSeguro("a\\b\\juego.iso"))
        assertEquals("a_b.iso", Romm.nombreSeguro("a:b.iso"))
        assertEquals("juego", Romm.nombreSeguro(".."))
    }

    @Test
    fun plataformasDeRomm() {
        fun de(slug: String, carpeta: String = slug) = PlataformaRomm(1, slug, carpeta, "", 1).consola?.id
        assertEquals("psx", de("ps"))
        assertEquals("gc", de("ngc"))
        assertEquals("megadrive", de("genesis-slash-megadrive"))
        assertEquals("3ds", de("3ds", "n3ds"))
        assertEquals("snes", de("snes", "sfam"))
        assertEquals("pc", de("win"))
        assertEquals("vita", de("psvita"))
        assertNull(de("amiga"))
    }

    @Test
    fun eligeElApkDeEstaConsola() {
        fun p(vararg n: String) = n.map { Paquete(it, "https://x/$it", 1) }
        assertEquals("app-arm64-v8a.apk", Actualizar.apk(p("app-universal.apk", "app-x86_64.apk", "app-arm64-v8a.apk", "app-armeabi-v7a.apk"), null)?.nombre)
        assertEquals("app.apk", Actualizar.apk(p("app.apk", "app-x86.apk", "notas.txt"), null)?.nombre)
        assertEquals("azahar-vanilla.apk", Actualizar.apk(p("azahar-googleplay.apk", "azahar-vanilla.apk"), "vanilla")?.nombre)
        assertNull(Actualizar.apk(p("app-x86_64.apk"), null))
    }

    @Test
    fun eligeLaPublicacion() {
        val dia = 86_400_000L
        val ahora = Romm.fecha("2026-12-25T00:00:00Z")
        val lista = Json.parseToJsonElement(
            """[{"tag_name":"v3-beta","prerelease":true,"published_at":"2026-12-24T00:00:00Z","assets":[{"name":"a.apk","browser_download_url":"https://x/3"}]},
                {"tag_name":"v2","published_at":"2026-12-23T00:00:00Z","assets":[{"name":"a.apk","browser_download_url":"https://x/2"}]},
                {"tag_name":"v1.9","published_at":"2026-12-22T00:00:00Z","assets":[{"name":"a.zip","browser_download_url":"https://x/z"}]},
                {"tag_name":"v1","published_at":"2026-12-01T00:00:00Z","assets":[{"name":"a.apk","browser_download_url":"https://x/1"}]}]"""
        ).lista
        val o = Origen("https://github.com/a/b")
        assertEquals("v2", Actualizar.elegir(o, lista, 0, ahora)?.etiqueta)
        assertEquals("v3-beta", Actualizar.elegir(o.copy(preliminares = true), lista, 0, ahora)?.etiqueta)
        assertEquals("v1", Actualizar.elegir(o, lista, 7, ahora)?.etiqueta)
        assertTrue(ahora > dia)
        assertEquals("https://api.github.com/repos/a/b/releases?per_page=20", Actualizar.api("https://github.com/a/b"))
        assertEquals("https://git.sitio.dev/api/v1/repos/a/b/releases?limit=20", Actualizar.api("https://git.sitio.dev/a/b"))
    }

    @Test
    fun comparaVersiones() {
        fun nueva(instalada: String, etiqueta: String, anterior: String? = null, fecha: Long = 0) =
            Actualizar.hayNueva(instalada, Publicacion(etiqueta, etiqueta, fecha, false, Paquete("a", "a", 0)), anterior, 1000)
        assertTrue(nueva("1.9.0", "v1.10.0"))
        assertFalse(nueva("1.10", "v1.10.0"))
        assertFalse(nueva("2.0.1", "v2.0.0"))
        assertFalse(nueva("1.2.3-beta", "v1.2.3"))
        assertFalse(nueva("cualquiera", "nightly-7", anterior = "nightly-7@5000", fecha = 5000))
        assertFalse(nueva("1.0", "nightly", anterior = "nightly@5000", fecha = 5000))
        assertTrue(nueva("1.0", "nightly", anterior = "nightly@5000", fecha = 9000))
        assertTrue(nueva("abcdef1", "nightly", fecha = 5000))
        assertFalse(nueva("abcdef1", "nightly", fecha = 500))
        assertFalse(nueva("28035.9f1e2d3", "9f1e2d3", fecha = 5000))
    }

    @Test
    fun webDePpsspp() {
        val o = Origen("https://www.ppsspp.org/download/", Origen.Tipo.WEB, "/[0-9]+(?:_[0-9]+){1,2}/ppsspp\\.apk$")
        val p = Actualizar.enWeb(o, """<a href="/files/1_19_3/PPSSPPSetup.exe">w</a> <a href="https://www.ppsspp.org/files/1_19_3/ppsspp.apk">a</a>""")
        assertEquals("1.19.3", p?.etiqueta)
        assertEquals("https://www.ppsspp.org/files/1_19_3/ppsspp.apk", p?.paquete?.url)
    }

    @Test
    fun importaObtainium() {
        val t = """{"apps":[{"id":"com.armsx2","url":"https://github.com/ARMSX2/ARMSX2","name":"ARMSX2","additionalSettings":"{\"includePrereleases\":true,\"apkFilterRegEx\":\"arm64\"}"},
            {"id":"org.x","url":"https://f-droid.org/packages/org.x","name":"X","additionalSettings":"{}"},{"name":"rota"}]}"""
        val l = Actualizar.leerObtainium(t)
        assertEquals(2, l.size)
        assertEquals(Origen("https://github.com/ARMSX2/ARMSX2", Origen.Tipo.GITHUB, "arm64", null, true), l[0].origen)
        assertEquals(Origen.Tipo.OBTAINIUM, l[1].origen.tipo)
    }

    @Test
    fun partidasPorCarpeta() {
        val r = carpeta()
        File(r, "ULES1/datos.bin").apply { parentFile.mkdirs(); writeText("uno") }
        File(r, "ULES2/datos.bin").apply { parentFile.mkdirs(); writeText("dos") }
        val regla = ReglaPartidas(listOf("PSP/SAVEDATA"))
        val antes = Partidas.foto(r)
        assertTrue(Partidas.cambiadas(r, antes, regla, "x").isEmpty())
        File(r, "ULES2/datos.bin").writeText("cambiado")
        File(r, "ULES2/nuevo.bin").writeText("n")
        assertEquals(setOf("ULES2"), Partidas.cambiadas(r, antes, regla, "x"))
        val zip = Partidas.empaquetar(r, setOf("ULES2"))
        assertTrue(zip.contentEquals(Partidas.empaquetar(r, setOf("ULES2"))))
        val huella = Partidas.huella(r, setOf("ULES2"))
        File(r, "ULES2/datos.bin").writeText("estropeado")
        assertTrue(huella != Partidas.huella(r, setOf("ULES2")))
        Partidas.desempaquetar(zip, r)
        assertEquals(huella, Partidas.huella(r, setOf("ULES2")))
        assertEquals("uno", File(r, "ULES1/datos.bin").readText())
    }

    @Test
    fun partidasPorNombre() {
        val r = carpeta()
        val regla = ReglaPartidas(listOf("{rom}"), ReglaPartidas.Modo.ARCHIVO, extensiones = setOf("sav"))
        File(r, "Kites.sav").writeText("k"); File(r, "Kites.nds").writeText("rom"); File(r, "Otro.sav").writeText("o")
        assertEquals(setOf("Kites.sav"), Partidas.propias(r, regla, "Kites"))
        assertEquals(setOf("Kites.sav"), Partidas.cambiadas(r, emptyMap(), regla, "Kites"))
    }

    @Test
    fun unPaqueteTramposoNoEscribeNada() {
        fun zip(vararg nombres: String) = ByteArrayOutputStream().also { s -> ZipOutputStream(s).use { z -> nombres.forEach { z.putNextEntry(ZipEntry(it)); z.write(1); z.closeEntry() } } }.toByteArray()
        val r = carpeta()
        listOf(zip("bien.bin", "../fuera.bin"), zip("/etc/x"), "no soy un zip".toByteArray()).forEach { malo ->
            assertTrue(runCatching { Partidas.desempaquetar(malo, File(r, "d")) }.isFailure)
        }
        assertFalse(File(r, "d/bien.bin").exists())
        assertFalse(File(r, "fuera.bin").exists())
    }

    @Test
    fun copiasQueSeRenuevan() {
        val r = carpeta(); File(r, "A").writeText("1")
        val c = File(carpeta(), "copias")
        repeat(8) { Partidas.copiar(r, listOf("A"), c, 5, 1_000_000L + it) }
        assertEquals(listOf("1000003.zip", "1000004.zip", "1000005.zip", "1000006.zip", "1000007.zip"), c.list()!!.sorted())
        assertNull(Partidas.copiar(r, listOf("no existe"), c))
    }

    @Test
    fun nuncaPisaEnSilencio() {
        assertEquals(Partidas.Accion.SUBIR, Partidas.decidir("b", "a", 10, 10))
        assertEquals(Partidas.Accion.SUBIR, Partidas.decidir("a", null, null, 0))
        assertEquals(Partidas.Accion.BAJAR, Partidas.decidir("a", "a", 20, 10))
        assertEquals(Partidas.Accion.BAJAR, Partidas.decidir(null, null, 20, 0))
        assertEquals(Partidas.Accion.PREGUNTAR, Partidas.decidir("b", "a", 20, 10))
        assertEquals(Partidas.Accion.PREGUNTAR, Partidas.decidir("a", null, 20, 0))
        assertEquals(Partidas.Accion.NADA, Partidas.decidir("a", "a", 10, 10))
    }

    @Test
    fun elIdentificadorNoDependeDeLaTarjeta() {
        val a = carpeta(); val b = carpeta()
        listOf(a, b).forEach { File(it, "gba").mkdirs(); File(it, "gba/Kites.gba").writeText("") }
        assertEquals("gba:Kites.gba", Escaner.escanear(listOf(a)).single().id)
        assertEquals(Escaner.escanear(listOf(a)).single().id, Escaner.escanear(listOf(b)).single().id)
        File(a, "gba/hacks").mkdirs(); File(a, "gba/hacks/Kites.gba").writeText("")
        assertEquals(setOf("gba:Kites.gba", "gba:Kites.gba@hacks"), Escaner.escanear(listOf(a)).map { it.id }.toSet())
        assertEquals(1, Escaner.escanear(listOf(a, File(a, "gba"))).count { it.ruta.endsWith("gba/Kites.gba") })
    }

    @Test
    fun juegosDePc() {
        val r = carpeta()
        val f = JuegosPc.crear(File(r, "steam"), "Hades: II / ¿Qué?", 1145350)
        assertEquals("Hades_ II   ¿Qué_.steam", f.name)
        File(r, "steam/portal.exe").writeText("no")
        val js = Escaner.escanear(listOf(r))
        assertEquals(1, js.size)
        assertEquals("pc", js[0].consola)
        val emus = Emuladores.leer(catalogo)
        val instalados = Emuladores.disponibles(emus, js[0], listOf("com.droiddeck.launcher", "app.gamenative", "gamehub.lite", "com.butterpollo.client"))
        assertEquals(listOf("app.gamenative", "com.droiddeck.launcher", "gamehub.lite"), instalados.map { it.paquete })
        val gn = Emuladores.orden(instalados[0], js[0])
        assertEquals(1145350, gn.extras["app_id"])
        assertEquals("STEAM", gn.extras["game_source"])
        assertEquals("1145350", Emuladores.orden(instalados[1], js[0]).extras["app_id"])
        assertEquals(true, Emuladores.orden(instalados[2], js[0]).extras["autoStartGame"])
        val art = juego("Mi juego", "pc", "/r/butterpollo/Mi juego.art")
        assertEquals(listOf("com.butterpollo.client"), Emuladores.disponibles(emus, art, listOf("app.gamenative", "com.butterpollo.client")).map { it.paquete })
    }

    @Test
    fun catalogoCompleto() {
        val emus = Emuladores.leer(catalogo)
        val conocidas = Consolas.todas.map { it.id }.toSet()
        emus.forEach { e -> e.consolas.forEach { assertTrue(it in conocidas, "${e.id}: $it") } }
        assertEquals(emus.size, emus.map { it.id }.toSet().size)
        assertEquals(5, emus.first { it.id == "azahar" }.partidas?.nivel)
        assertEquals(Origen.Tipo.RELEASE_JSON, emus.first { it.id == "eden" }.origenes["dev.eden.eden_nightly"]?.tipo)
        assertTrue(Emuladores.leerApps(catalogo).containsKey("com.limelight"))
    }

    @Test
    fun miniaturasDeLibretro() {
        val l = Libretro()
        val nombres = l.extraer(Json.parseToJsonElement("""{"tree":[{"mode":"100644","path":"Final Fantasy X (USA).png"},{"mode":"100644","path":"Final Fantasy X (Europe, Australia).png"},{"mode":"120000","path":"Final Fantasy X (Spain).png"},{"mode":"100644","path":"Final Fantasy X-2 (Europe).png"},{"mode":"100644","path":"R+R (Spain).png"}]}"""))
        assertEquals(4, nombres.size)
        val ps2 = Consolas.porId("ps2")!!
        assertEquals("Final Fantasy X (Europe, Australia).png", l.elegir(Consulta("Final Fantasy X", ps2, "ffx"), nombres).first())
        assertEquals(listOf("Final Fantasy X (USA).png"), l.elegir(Consulta("Final Fantasy X", ps2, "Final Fantasy X (USA)"), nombres))
        assertTrue(l.elegir(Consulta("Otra cosa", ps2, "otra"), nombres).isEmpty())
    }

    @Test
    fun fichaDeScreenScraper() {
        val j = Json.parseToJsonElement(
            """{"noms":[{"region":"us","text":"Game US"},{"region":"eu","text":"Game EU"}],"synopsis":[{"langue":"en","text":"Hi"},{"langue":"es","text":"Hola"}],
            "medias":[{"type":"ss","region":"us","url":"s"},{"type":"box-2D","region":"us","url":"u"},{"type":"box-2D","region":"eu","url":"e"}],"dates":[{"region":"eu","text":"2004-05-06"}],"note":{"text":"17"},"developpeur":{"text":"Casa"}}"""
        )
        val d = ScreenScraper("", "", "", "").leer(j)!!
        assertEquals(Datos("Game EU", "e", "s", "Hola", 2004, emptyList(), "Casa", 85, null, "screenscraper"), d)
    }

    @Test
    fun logrosPorTituloOHuella() {
        val l = listOf(RetroLogros.Entrada(1, "Wipeout XL | Wipeout 2097", listOf("AB")), RetroLogros.Entrada(2, "~Hack~ Wipeout XL", emptyList()), RetroLogros.Entrada(3, "Wipeout 3", listOf("CD")))
        assertEquals(1, RetroLogros.emparejar("Wipeout 2097", null, l))
        assertEquals(3, RetroLogros.emparejar("Lo que sea", "cd", l))
        assertNull(RetroLogros.emparejar("Wipeout 64", null, l))
    }

    @Test
    fun despertarElPc() {
        val m = Equipos.mac("aa:bb-CC:dd:ee:0f")!!
        val p = Equipos.paquete(m)
        assertEquals(102, p.size)
        assertEquals(-1, p[5].toInt())
        assertEquals(0x0F, p[101].toInt())
        assertNull(Equipos.mac("aa:bb"))
        assertEquals(EstadoEquipo.REPOSO, Equipos.leerPs5("HTTP/1.1 620 Server Standby\nhost-id:1"))
        assertEquals(EstadoEquipo.ENCENDIDO, Equipos.leerPs5("HTTP/1.1 200 Ok"))
    }
}
