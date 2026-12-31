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
        assertEquals(listOf("http://192.168.1.10", "http://192.168.1.10:8080", "https://192.168.1.10"), Romm.candidatas("192.168.1.10"))
        assertEquals(listOf("https://romm.midominio.es"), Romm.candidatas("https://romm.midominio.es/"))
        // Sin decir nada no se prueba http: solo si se ha escrito.
        assertEquals(listOf("https://romm.midominio.es"), Romm.candidatas("romm.midominio.es"))
        assertEquals(listOf("http://romm.midominio.es", "https://romm.midominio.es"), Romm.candidatas("http://romm.midominio.es"))
        assertTrue(Romm.alMenos("4.8.0-beta.1", 4, 8) && Romm.alMenos("5.0.0", 4, 8) && !Romm.alMenos("4.7.2", 4, 8) && Romm.alMenos("development", 4, 8))
    }

    @Test
    fun direccionesDeRommMalEscritas() {
        listOf("Http://192.168.1.10:8080", "HTTP://192.168.1.10:8080/", "http:/192.168.1.10:8080", "http//192.168.1.10:8080", "http:// 192.168.1.10 :8080").forEach { assertEquals("http://192.168.1.10:8080", Romm.direccion(it), it) }
        assertEquals("https://romm.midominio.es", Romm.direccion("Https://romm.midominio.es"))
        assertEquals(listOf("http://192.168.1.10:8080/login", "http://192.168.1.10:8080", "https://192.168.1.10:8080/login", "https://192.168.1.10:8080"), Romm.candidatas("http://192.168.1.10:8080/login?next=/"))
        assertEquals("Falta la dirección del servidor", runCatching { Romm.direccion("http://") }.exceptionOrNull()?.message)
    }

    /** Un RomM que solo contesta en [vivas]; lo demás falla con [fallo]. */
    private fun buscando(texto: String, vararg vivas: String, fallo: Throwable = java.net.ConnectException()): Pair<Result<Romm.Companion.Servidor>, List<String>> {
        val probadas = mutableListOf<String>()
        return runCatching { Romm.buscar(texto) { u -> probadas += u; if (u in vivas) Romm.Companion.Servidor(u, "4.8.0") else throw fallo } } to probadas
    }

    @Test
    fun rommSoloSinCifrarSePregunta() {
        val (r, _) = buscando("romm.midominio.es:8080", "http://romm.midominio.es:8080")
        assertEquals("http://romm.midominio.es:8080", (r.exceptionOrNull() as Romm.Companion.SinCifrar).servidor.url)
        // También si el certificado no vale.
        assertTrue(buscando("romm.midominio.es", "http://romm.midominio.es", fallo = javax.net.ssl.SSLHandshakeException("x").apply { initCause(java.security.cert.CertificateException()) }).first.exceptionOrNull() is Romm.Companion.SinCifrar)
        // Con https escrito no se mira siquiera, y con http escrito ya se ha elegido.
        buscando("https://romm.midominio.es", "http://romm.midominio.es").let { (x, probadas) -> assertTrue(x.exceptionOrNull() is java.net.ConnectException); assertEquals(listOf("https://romm.midominio.es"), probadas) }
        assertEquals("http://romm.midominio.es", buscando("Http://romm.midominio.es", "http://romm.midominio.es").first.getOrThrow().url)
        assertEquals("https://romm.midominio.es", buscando("romm.midominio.es", "https://romm.midominio.es", "http://romm.midominio.es").first.getOrThrow().url)
    }

    @Test
    fun rommQueNoAparece() {
        assertTrue(buscando("romm.midominio.es").first.exceptionOrNull()!!.message!!.startsWith("romm.midominio.es no responde, ni con https ni con http."))
        val (r, probadas) = buscando("romm.midominio.es:8080", fallo = java.net.UnknownHostException())
        assertTrue(r.exceptionOrNull()!!.message!!.startsWith("No encuentro romm.midominio.es:8080."))
        assertEquals(1, probadas.size)
        assertEquals("http://192.168.1.10:8080", buscando("http://192.168.1.10:8080/login", "http://192.168.1.10:8080").first.getOrThrow().url)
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
        assertEquals("xbox360", de("xbox360"))
        assertEquals("xbox360", de("otra", "Xbox 360"))
        assertNull(de("xbox"))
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
        assertTrue(nueva("12.18.19-rc.5", "v12.18.19-rc.6"))
        assertFalse(nueva("12.18.19-rc.6", "v12.18.19-rc.6"))
        assertFalse(nueva("0.2.2.1", "v0.2.2.1-1"))
        assertTrue(nueva("0.2.2.1", "v0.2.2.1-2", anterior = "v0.2.2.1-1@1000", fecha = 2000))
        assertFalse(nueva("0.2.2.1", "v0.2.2.1-1", anterior = "v0.2.2.1-2@2000", fecha = 1000))
        // De una web, sin fecha.
        assertTrue(nueva("2.0.2", "2.0.3", anterior = "2.0.2@0"))
        assertFalse(nueva("2.0.3", "2.0.3", anterior = "2.0.2@0"))
        // La actualizó otra app después de publicarse.
        assertFalse(nueva("1.10", "v1.10", anterior = "v1.9@500", fecha = 900))
        // El número de dentro no se parece al de fuera.
        assertTrue(nueva("0.3", "v2.1", anterior = "v2.0@1000", fecha = 2000))
        assertFalse(nueva("0.3", "v2.0", anterior = "v2.0@1000", fecha = 1000))
        assertTrue(nueva("abc", "nightly-20261225", anterior = "nightly-20261224@1000", fecha = 2000))
        assertTrue(nueva("abc", "333d9c782", anterior = "111d9c782@1000", fecha = 2000))
    }

    @Test
    fun webDePpsspp() {
        val o = Origen("https://www.ppsspp.org/download/", Origen.Tipo.WEB, "/[0-9]+(?:_[0-9]+){1,2}/ppsspp\\.apk$")
        val p = Actualizar.enWeb(o, """<a href="/files/1_19_3/PPSSPPSetup.exe">w</a> <a href="https://www.ppsspp.org/files/1_19_3/ppsspp.apk">a</a>""")
        assertEquals("1.19.3", p?.etiqueta)
        assertEquals("https://www.ppsspp.org/files/1_19_3/ppsspp.apk", p?.paquete?.url)
    }

    @Test
    fun listaDeApps() {
        val t = """{"apps":[{"id":"com.armsx2","url":"https://github.com/ARMSX2/ARMSX2","name":"ARMSX2","additionalSettings":"{\"includePrereleases\":true,\"apkFilterRegEx\":\"arm64\"}"},
            {"id":"org.x","url":"https://f-droid.org/packages/org.x","name":"X","additionalSettings":"{}"},{"name":"rota"}]}"""
        val l = Actualizar.leerLista(t)
        assertEquals(2, l.size)
        assertEquals(Origen("https://github.com/ARMSX2/ARMSX2", Origen.Tipo.GITHUB, "arm64", null, true), l[0].origen)
        assertEquals(Origen.Tipo.FDROID, l[1].origen.tipo)
        assertEquals("https://f-droid.org/api/v1/packages/org.x" to "https://f-droid.org/repo/", Actualizar.enFdroid(l[1].origen.url))
        // Lo que se exporta se puede volver a leer igual.
        assertEquals(l, Actualizar.leerLista(Actualizar.escribirLista(l)))
        val f = Actualizar.leerFdroid(Json.parseToJsonElement("""{"packageName":"org.x","suggestedVersionCode":12,"packages":[{"versionName":"1.3-beta","versionCode":13},{"versionName":"1.2","versionCode":12}]}"""), "https://f-droid.org/repo/")!!
        assertEquals("1.2 https://f-droid.org/repo/org.x_12.apk", f.version + " " + f.paquete.url)
        assertEquals("https://gitlab.com/api/v4/projects/a%2Fb/releases", Actualizar.gitlab("https://gitlab.com/a/b/-/releases"))
        assertEquals("2.10.1", Actualizar.enWeb(Origen("https://sitio.dev/x/", Origen.Tipo.WEB), "<a href='app-2.9.0.apk'>v</a><a href=\"app-2.10.1.apk\">n</a><a href=\"otra.zip\">z</a>")!!.version)
        assertTrue(runCatching { Actualizar.leerLista("<html>") }.exceptionOrNull() is FalloRed)
    }

    /** RetroArch reparte cada versión en su carpeta: hay que entrar en la más alta, y la versión solo está en la dirección. */
    @Test fun `una web con carpetas por version`() {
        val o = Emuladores.leer(catalogo).first { it.id == "retroarch" }.origenes.getValue("com.retroarch.aarch64")
        val raiz = "<a href=\"/stable/1.9.14/\">1.9.14</a><a href=\"/stable/1.22.2/\">1.22.2</a><a href=\"/stable/1.21.0/\">1.21.0</a><a href=\"/nightly/\">n</a>"
        val version = Actualizar.seguir(o.url, raiz, o.pasos[0])!!
        assertEquals("https://buildbot.libretro.com/stable/1.22.2/", version)
        val android = Actualizar.seguir(version, "<a href=\"/stable/1.22.2/windows/\">w</a><a href=\"/stable/1.22.2/android/\">a</a>", o.pasos[1])!!
        for (enlace in listOf("RetroArch_aarch64.apk", "/stable/1.22.2/android/RetroArch_aarch64.apk")) {
            val p = Actualizar.enWeb(o.copy(url = android), "<a href=\"RetroArch.apk\">x</a><a href=\"$enlace\">y</a>")!!
            assertEquals("1.22.2", p.version); assertEquals("https://buildbot.libretro.com/stable/1.22.2/android/RetroArch_aarch64.apk", p.paquete.url)
        }
        assertNull(Actualizar.seguir(o.url, "<a href=\"/nightly/\">n</a>", o.pasos[0]))
        val l = listOf(Actualizar.DeLista("com.retroarch.aarch64", "RetroArch", o))
        assertEquals(l, Actualizar.leerLista(Actualizar.escribirLista(l)))
    }

    @Test fun `todo lo que se puede instalar esta bien escrito`() {
        val apps = Emuladores.leerApps(catalogo)
        val todas = Emuladores.leer(catalogo).flatMap { it.origenes.entries.map { o -> o.key to o.value } } + apps.toList()
        assertEquals(todas.size, todas.distinctBy { it.first }.size)
        todas.forEach { (p, o) ->
            assertTrue(Regex("[A-Za-z][\\w]*(\\.[A-Za-z][\\w]*)+").matches(p), p); assertTrue(o.url.startsWith("https://"), p)
            (listOfNotNull(o.filtroApk, o.filtroTitulo, o.version) + o.pasos).forEach { Regex(it) }
            assertTrue(o.grupo in setOf(null, "emulador", "pc", "streaming", "utilidad"), p)
        }
        apps.filter { it.value.grupo != null }.forEach { (p, o) -> assertTrue(!o.nombre.isNullOrBlank(), p) }
    }

    private val reglas = Emuladores.leer(catalogo).associate { it.id to it.partidas }
    private fun escribir(r: File, ruta: String, texto: String, hace: Long = 0) = File(r, ruta).apply { parentFile.mkdirs(); writeText(texto); setLastModified(1_790_000_000_000L - hace * 1000) }

    /** Las dos formas de llegar a una carpeta tienen que comportarse igual. */
    private fun accesos() = listOf(
        "directo" to AccesoDirecto,
        "órdenes" to AccesoPorOrdenes(carpeta()) { g -> ProcessBuilder("sh", "-c", g).redirectErrorStream(true).start().let { p -> p.inputStream.bufferedReader().readText().also { p.waitFor() } } }
    )

    /** Lo que hace la app: leer, elegir y empaquetar la partida de un juego. */
    private fun subir(a: Acceso, r: File, regla: ReglaPartidas, codigo: String): PaquetePartida {
        val m = a.listar(r.path)
        val us = Partidas.elegir(Partidas.unidades(m.keys, regla, codigo), m, regla)
        val copia = carpeta()
        a.traer(r.path, us.map { it.entera }, copia)
        return PaquetePartida.leer(Partidas.empaquetar(copia, us, regla, "x", codigo).zip())
    }

    private fun bajar(a: Acceso, r: File, regla: ReglaPartidas, p: PaquetePartida) {
        val m = a.listar(r.path)
        val us = Partidas.elegir(Partidas.unidades(m.keys, regla, p.codigo), m, regla)
        val nuevo = carpeta()
        Partidas.colocar(p, regla, m, us).forEach { (ruta, b) -> File(nuevo, ruta).apply { parentFile.mkdirs(); writeBytes(b) } }
        a.sustituir(r.path, us.map { it.entera }, nuevo)
    }

    private fun contenido(r: File) = r.walkTopDown().filter { it.isFile }.associate { it.path.removePrefix(r.path + "/") to it.readText() }.toSortedMap().toMap()

    @Test
    fun codigosDeJuego() {
        assertEquals("0100ABCD12340000", Partidas.codigo(Codigo.SWITCH, "Juego [0100abcd12340000][v0]"))
        assertEquals("0100ABCD12340000", Partidas.codigo(Codigo.SWITCH, "0100ABCD12340800"))
        assertEquals("0100ABCD12340000", Partidas.codigo(Codigo.SWITCH, "0100ABCD12341001"))
        assertNull(Partidas.codigo(Codigo.SWITCH, "Juego (2017)"))
        assertEquals("00033500", Partidas.codigo(Codigo.N3DS, "0004000000033500"))
        assertEquals("0011C400", Partidas.codigo(Codigo.N3DS, "00040000/0011c400"))
        assertEquals("ULES00151", Partidas.codigo(Codigo.SONY, "ULES-00151"))
        assertEquals("BLES01234", Partidas.codigo(Codigo.SONY, "BLES01234-[Juego]"))
        assertNull(Partidas.codigo(Codigo.SONY, "FIFA 14"))
    }

    @Test
    fun todasLasRanurasDePspYSoloLasSuyas() = accesos().forEach { (n, a) ->
        val regla = reglas["ppsspp"]!!
        val r = carpeta(); val otra = carpeta()
        escribir(r, "ULES00001SLOT0/D.BIN", "cero"); escribir(r, "ULES00002X/D.BIN", "ajena")
        val antes = a.listar(r.path)
        escribir(r, "ULES00001SLOT1/D.BIN", "uno"); escribir(r, "ULES00001SLOT1/ICON0.PNG", "i")
        assertEquals("ULES00001", Partidas.aprender(Partidas.cambiados(antes, a.listar(r.path)), regla), n)
        val p = subir(a, r, regla, "ULES00001")
        assertEquals(setOf("perfil/ULES00001SLOT0/D.BIN", "perfil/ULES00001SLOT1/D.BIN", "perfil/ULES00001SLOT1/ICON0.PNG"), p.archivos.keys, n)
        // En la otra consola ya había una partida de este juego y otra de otro.
        escribir(otra, "ULES00001SLOT0/D.BIN", "vieja"); escribir(otra, "ULES00001SLOT0/SOBRA.BIN", "s"); escribir(otra, "ULES00002X/D.BIN", "suya")
        bajar(a, otra, regla, p)
        assertEquals(mapOf("ULES00001SLOT0/D.BIN" to "cero", "ULES00001SLOT1/D.BIN" to "uno", "ULES00001SLOT1/ICON0.PNG" to "i", "ULES00002X/D.BIN" to "suya"), contenido(otra), n)
        assertEquals(p.huella, subir(a, otra, regla, "ULES00001").huella, n)
        assertTrue(otra.list()!!.none { it.startsWith(".bisel") }, n)
    }

    @Test
    fun siCambianVariosJuegosNoSeAdivina() {
        val regla = reglas["ppsspp"]!!
        assertNull(Partidas.aprender(listOf("ULES00001A/x", "ULES00002B/x"), regla))
        assertNull(Partidas.aprender(listOf("SYSTEM/ppsspp.ini"), regla))
        assertEquals("ULES00002", Partidas.aprender(listOf("ULES00002A/x", "ULES00002B/x", "raro/x"), regla))
    }

    @Test
    fun switchEntreUsuariosDistintos() = accesos().forEach { (n, a) ->
        val regla = reglas["eden"]!!
        val z = "0".repeat(16); val odin = "A".repeat(32); val thor = "B".repeat(32); val j = "0100ABCD12340000"; val otro = "0100FFFF00000000"
        val r = carpeta(); val t = carpeta()
        escribir(r, "$z/$odin/$j/save.dat", "odin"); escribir(r, "$z/${"0".repeat(32)}/$j/comun.dat", "c"); escribir(r, "$z/$odin/$otro/save.dat", "no")
        val p = subir(a, r, regla, j)
        assertEquals(setOf("perfil/$j/save.dat", "comun/$j/comun.dat"), p.archivos.keys, n)
        // Sin perfil en la otra consola no se inventa uno.
        assertTrue(runCatching { bajar(a, t, regla, p) }.exceptionOrNull()?.message?.startsWith("Abre el juego una vez") == true, n)
        escribir(t, "$z/$thor/$otro/save.dat", "otro de la thor"); escribir(t, "$z/$thor/$j/save.dat", "vieja")
        bajar(a, t, regla, p)
        assertEquals(mapOf("$z/$thor/$otro/save.dat" to "otro de la thor", "$z/$thor/$j/save.dat" to "odin", "$z/${"0".repeat(32)}/$j/comun.dat" to "c"), contenido(t).toMap(), n)
    }

    @Test
    fun peanutsYTresDs() = accesos().forEach { (n, a) ->
        val pea = reglas["peanuts"]!!
        val r = carpeta()
        escribir(r, "0100ABCD12340000/a", "1"); escribir(r, "0100ABCD12340000_device/b", "2"); escribir(r, "0100ABCD12340000.work/a", "x"); escribir(r, "0100FFFF00000000/a", "y")
        assertEquals(setOf("perfil/0100ABCD12340000/a", "perfil/0100ABCD12340000_device/b"), subir(a, r, pea, "0100ABCD12340000").archivos.keys, n)
        val tres = reglas["azahar"]!!
        val u = "${"0".repeat(32)}/${"0".repeat(32)}"; val v = "${"1".repeat(32)}/${"2".repeat(32)}"
        val d = carpeta(); val o = carpeta()
        escribir(d, "$u/title/00040000/00033500/data/00000001/main", "zelda"); escribir(d, "$u/extdata/00000000/00000335/user/x", "ext"); escribir(d, "$u/title/00040000/0011c400/data/00000001/main", "otro")
        val p = subir(a, d, tres, "00033500")
        assertEquals(setOf("perfil/title/00040000/00033500/data/00000001/main", "perfil/extdata/00000000/00000335/user/x"), p.archivos.keys, n)
        escribir(o, "$v/title/00040000/0011c400/data/00000001/main", "suyo")
        bajar(a, o, tres, p)
        assertEquals("zelda", File(o, "$v/title/00040000/00033500/data/00000001/main").readText(), n)
        assertEquals("suyo", File(o, "$v/title/00040000/0011c400/data/00000001/main").readText(), n)
        assertEquals("00033500", Partidas.aprender(listOf("$u/title/00040000/00033500/data/00000001/main", "$u/extdata/00000000/00000335/user/x"), tres))
    }

    @Test
    fun partidasPorNombre() = accesos().forEach { (n, a) ->
        val regla = reglas["retroarch"]!!
        val r = carpeta(); val o = carpeta()
        escribir(r, "Snes9x/Kong (USA).srm", "snes", 100); escribir(r, "Gambatte/Kong (USA).srm", "gbc", 5); escribir(r, "Snes9x/Otro.srm", "o")
        val us = Partidas.unidades(a.listar(r.path).keys, regla, "Kong (USA)")
        assertEquals(setOf("Snes9x", "Gambatte"), us.map { it.perfil }.toSet(), n)
        assertEquals(mapOf("perfil/Kong (USA).srm" to "gbc"), subir(a, r, regla, "Kong (USA)").archivos.mapValues { it.value.toString(Charsets.UTF_8) }, n)
        bajar(a, o, regla, subir(a, r, regla, "Kong (USA)"))
        assertEquals(mapOf("Gambatte/Kong (USA).srm" to "gbc"), contenido(o), n)
    }

    @Test
    fun unPaqueteTramposoNoEscribeNada() {
        fun zip(vararg nombres: String) = ByteArrayOutputStream().also { s -> ZipOutputStream(s).use { z -> nombres.forEach { z.putNextEntry(ZipEntry(it)); z.write("{\"codigo\":\"ULES00001\"}".toByteArray()); z.closeEntry() } } }.toByteArray()
        listOf(zip(".bisel.json", "perfil/ULES00001/x", "../fuera.bin"), zip(".bisel.json", "/etc/x"), zip("sin/ficha"), zip(".bisel.json"), "no soy un zip".toByteArray()).forEach { malo -> assertTrue(runCatching { PaquetePartida.leer(malo) }.isFailure) }
        // Bien formado, pero quiere escribir en la partida de otro juego o fuera de las partidas.
        val regla = reglas["ppsspp"]!!
        listOf("perfil/ULES00002/x", "perfil/SYSTEM/x", "comun/ULES00001/x", "ULES00001/x").forEach { ruta ->
            assertTrue(runCatching { Partidas.colocar(PaquetePartida.leer(zip(".bisel.json", ruta)), regla, emptyMap(), emptySet()) }.isFailure, ruta)
        }
        assertEquals(setOf("ULES00001A/x"), Partidas.colocar(PaquetePartida.leer(zip(".bisel.json", "perfil/ULES00001A/x")), regla, emptyMap(), emptySet()).keys)
    }

    @Test
    fun siAlgoFallaQuedaComoEstaba() = accesos().forEach { (n, a) ->
        val r = carpeta(); val nuevo = carpeta()
        escribir(r, "ULES00001A/D", "mia"); escribir(r, "ULES00001A/E", "tambien"); escribir(r, "tapon", "un archivo donde haría falta una carpeta")
        escribir(nuevo, "ULES00001A/D", "nueva"); escribir(nuevo, "tapon/x", "imposible")
        val antes = contenido(r)
        assertTrue(runCatching { a.sustituir(r.path, listOf("ULES00001A"), nuevo) }.isFailure, n)
        assertEquals(antes, contenido(r), n)
        // Un corte en cada punto posible: al volver a mirar está entera la vieja o entera la nueva, nunca las dos a medias.
        val lista = Acceso.lista(listOf("ULES00001A"), listOf("ULES00001A/D", "ULES00001A/F", "ULES00001B/G"))
        val nueva = mapOf("ULES00001A/D" to "nueva", "ULES00001A/F" to "f", "ULES00001B/G" to "g")
        for (punto in 0..7) {
            val c = carpeta()
            escribir(c, "ULES00001A/D", "mia"); escribir(c, "ULES00001A/E", "tambien"); escribir(c, "ULES00002X/D", "ajena")
            nueva.forEach { (f, t) -> escribir(c, Acceso.NUEVA + "/" + f, t) }
            fun mueve(de: String, donde: String) = File(c, donde).run { parentFile.mkdirs(); assertTrue(File(c, de).renameTo(this)) }
            File(c, Acceso.VIEJA).mkdirs()
            if (punto >= 1) escribir(c, Acceso.VIEJA + "/" + Acceso.LISTA, lista)
            if (punto >= 2) mueve("ULES00001A", Acceso.VIEJA + "/ULES00001A")
            if (punto >= 3) mueve(Acceso.NUEVA + "/ULES00001A/D", "ULES00001A/D")
            if (punto >= 4) mueve(Acceso.NUEVA + "/ULES00001B/G", "ULES00001B/G")
            if (punto == 5) { mueve(Acceso.NUEVA + "/ULES00001A/F", "ULES00001A/F"); escribir(c, Acceso.VIEJA + "/" + Acceso.LISTO, "") }
            // Y un corte durante la propia recuperación, con lo viejo ya devuelto.
            if (punto == 6) escribir(c, Acceso.VIEJA + "/" + Acceso.LIMPIO, "")
            if (punto == 7) { escribir(c, Acceso.VIEJA + "/" + Acceso.LIMPIO, ""); File(c, "ULES00001A").deleteRecursively(); File(c, "ULES00001B/G").delete(); mueve(Acceso.VIEJA + "/ULES00001A", "ULES00001A") }
            a.listar(c.path)
            val espera = if (punto == 5) nueva else mapOf("ULES00001A/D" to "mia", "ULES00001A/E" to "tambien") + if (punto == 6) mapOf("ULES00001B/G" to "g") else emptyMap()
            assertEquals((espera + ("ULES00002X/D" to "ajena")).toSortedMap().toMap(), contenido(c), "$n $punto")
        }
    }

    @Test
    fun soloCuentanLosPerfilesDeVerdad() {
        val eden = reglas["eden"]!!
        val z = "0".repeat(16); val yo = "A".repeat(32); val j = "0100ABCD12340000"
        val marcas = mapOf("$z/$yo/$j/a" to Marca(1, 1), "cache/$j/$j/a" to Marca(9, 1), "$z/registro/$j/a" to Marca(9, 1))
        assertEquals(setOf(Unidad("$z/$yo", j)), Partidas.unidades(marcas.keys, eden, j))
        assertEquals(setOf("$z/$yo/$j/a"), Partidas.colocar(PaquetePartida("eden", j, "", mapOf("perfil/$j/a" to byteArrayOf(1))), eden, marcas, emptySet()).keys)
        assertTrue(runCatching { Partidas.colocar(PaquetePartida("eden", j, "", mapOf("perfil/$j/a" to byteArrayOf(1))), eden, marcas.filterKeys { "cache" in it }, emptySet()) }.isFailure)
        assertTrue(Partidas.esInstalacion("PSF CATEGORY MG TITLE".toByteArray()))
        assertFalse(Partidas.esInstalacion("PSF CATEGORY MS SAVEDATA_PARAMS".toByteArray()))
        assertTrue(Partidas.esDelNucleo("Mupen64Plus-Next", "mupen64plus_next_gles3") && Partidas.esDelNucleo("saves/Snes9x", "snes9x") && Partidas.esDelNucleo("Genesis Plus GX", "genesis_plus_gx"))
        assertFalse(Partidas.esDelNucleo("Gambatte", "snes9x") || Partidas.esDelNucleo("", "snes9x") || Partidas.esDelNucleo("Snes9x", null))
    }

    @Test
    fun siLaConsolaNoRespondeNoSeSupone() {
        val mudo = AccesoPorOrdenes(carpeta()) { null }
        assertTrue(runCatching { mudo.existe("/x") }.isFailure)
        accesos().forEach { (n, a) -> assertTrue(a.existe(carpeta().path), n); assertFalse(a.existe("/no/existe"), n) }
    }

    @Test
    fun carpetaElegidaAMano() {
        val r = carpeta(); File(r, "MiPsp/PSP/SAVEDATA").mkdirs()
        val regla = reglas["ppsspp"]!!
        val buena = File(r, "MiPsp/PSP/SAVEDATA")
        listOf(r, File(r, "MiPsp"), File(r, "MiPsp/PSP"), buena).forEach { assertEquals(buena.path, Partidas.buscarRaiz(it, regla)?.path, it.path) }
        assertNull(Partidas.buscarRaiz(carpeta(), regla))
    }

    @Test
    fun copiasQueSeRenuevan() {
        val p = PaquetePartida("e", "c", "", mapOf("perfil/a" to byteArrayOf(1)))
        val c = File(carpeta(), "copias")
        val temporales = Temporales(File(carpeta(), "temporales"))
        repeat(8) { Copias.guardar(p, c, temporales, 5, 1_000_000L + it) }
        assertEquals(listOf("1000003.zip", "1000004.zip", "1000005.zip", "1000006.zip", "1000007.zip"), c.list()!!.sorted())
        assertEquals(p.huella, PaquetePartida.leer(File(c, "1000007.zip").readBytes()).huella)
    }

    @Test
    fun paquetesDeVariosDiscos() {
        val c = carpeta()
        val z = File(c, "Juego.bisel.zip")
        fun zip(vararg n: String) = ZipOutputStream(z.outputStream()).use { s -> n.forEach { s.putNextEntry(ZipEntry(it)); s.write(it.toByteArray()); s.closeEntry() } }
        zip("Juego (Disc 1).chd", "Juego (Disc 2).chd")
        Zip.extraer(z, File(c, "psx/Juego"))
        assertEquals(2, File(c, "psx/Juego").list()!!.size)
        zip("bien", "../mal")
        assertTrue(runCatching { Zip.extraer(z, File(c, "psx/Otro")) }.isFailure)
        assertFalse(File(c, "psx/Otro").exists() || File(c, "psx/mal").exists() || File(c, "psx/Otro" + Zip.TEMPORAL).exists())
        // Lo que está a medias no aparece como juego.
        File(c, "psx/Tercero.bisel-tmp").mkdirs(); File(c, "psx/Tercero.bisel-tmp/x.chd").writeText(""); z.copyTo(File(c, "psx/Juego.bisel.zip"))
        assertEquals(1, Escaner.escanear(listOf(c)).size)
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
        assertEquals(2, emus.first { it.id == "azahar" }.partidas?.perfil)
        assertEquals(Origen.Tipo.RELEASE_JSON, emus.first { it.id == "eden" }.origenes["dev.eden.eden_emulator.nightly"]?.tipo)
        assertTrue(Emuladores.leerApps(catalogo).containsKey("com.limelight"))
    }

    @Test
    fun miniaturasDeLibretro() {
        val l = Libretro()
        val nombres = l.extraer(Json.parseToJsonElement("""{"tree":[{"mode":"100644","path":"Final Fantasy X (USA).png"},{"mode":"100644","path":"Final Fantasy X (Europe, Australia).png"},{"mode":"120000","path":"Final Fantasy X (Spain).png"},{"mode":"100644","path":"Final Fantasy X-2 (Europe).png"},{"mode":"100644","path":"R+R (Spain).png"}]}"""))
        assertEquals(4, nombres.size)
        val ps2 = Consolas.porId("ps2")!!
        assertEquals("Final Fantasy X (Europe, Australia).png", l.elegir(Consulta("Final Fantasy X", ps2, "ffx"), nombres).first())
        // Manda la región elegida, aunque el archivo sea de otra.
        assertEquals("Final Fantasy X (Europe, Australia).png", l.elegir(Consulta("Final Fantasy X", ps2, "Final Fantasy X (USA)"), nombres).first())
        Gustos.regiones = listOf(Region.USA, Region.EUROPA)
        assertEquals("Final Fantasy X (USA).png", l.elegir(Consulta("Final Fantasy X", ps2, "ffx"), nombres).first())
        Gustos.regiones = Region.entries
        assertTrue(l.elegir(Consulta("Otra cosa", ps2, "otra"), nombres).isEmpty())
    }

    @Test
    fun juegosEnOtroPc() {
        val info = Anfitrion.leerInfo("<?xml version=\"1.0\"?><root status_code=\"200\"><hostname>PC &amp; tele</hostname><uniqueid>AB-1</uniqueid><mac>00:00:00:00:00:00</mac><state>SUNSHINE_SERVER_BUSY</state></root>")!!
        assertEquals(InfoAnfitrion("PC & tele", "AB-1", "", true), info)
        assertNull(Anfitrion.leerInfo("<html></html>"))
        val apps = Anfitrion.leerApps(Json.parseToJsonElement("""{"apps":[{"name":"Desktop"},{"name":"Hades","id":"123","uuid":"u-1"},{"name":"Apagar","cmd":"shutdown /s /t 0"},{"name":"Sleep PC"},{"name":"Raro","id":"x"}]}"""))
        assertEquals(listOf("Desktop", "Hades", "Raro"), apps.filter { !it.auxiliar }.map { it.nombre })
        assertEquals(listOf(null, "123", null), apps.filter { !it.auxiliar }.map { it.id })
        // Lo que se escribe se vuelve a leer igual, y también se entiende lo que exporta Nightjar.
        val e = EntradaStreaming("AB-1", "PC", "Hades", "123", "u-1", true)
        assertEquals(e, EntradaStreaming.leer(e.texto()))
        val deNightjar = EntradaStreaming.leer("\uFEFF# Nightjar game entry\n[host_uuid] ab-1\n[host_name] PC\n[app_name] Hades\n[app_id] 9\n[nightjar_export] 1\n")!!
        assertTrue(deNightjar.mismaApp(e) && !deNightjar.deBisel)
        assertNull(EntradaStreaming.leer("620"))
        val f = java.io.File.createTempFile("hades", ".art").apply { writeText(e.texto()) }
        val juego = Juego("pc:h", "Hades", "pc", f.path)
        val cliente = Emulador("nightjar", "Nightjar", listOf("pc"), listOf("com.butterpollo.client"), "com.limelight.ShortcutTrampoline", entrega = Entrega.ENTRADA, extensiones = setOf("art"))
        assertTrue(cliente.abre(juego))
        assertEquals(mapOf<String, Any>("UUID" to "AB-1", "Name" to "PC", "AppUuid" to "u-1", "AppId" to "123", "AppName" to "Hades"), Emuladores.orden(Instalado(cliente, "com.butterpollo.client"), juego).extras)
        f.delete()
    }

    @Test
    fun juegosDePcExportados() {
        assertEquals("620", JuegosPc.numero("620\n"))
        assertEquals("400", JuegosPc.numero("# Daijishou Player Template 2\n[steamappid] 400"))
        assertEquals(620, JuegosPc.deSteam("/x/Portal 2.steam", "620"))
        assertNull(JuegosPc.deSteam("/x/Mio.steam", "18446744073709551615"))
        assertNull(JuegosPc.deSteam("/x/Otro.gog", "12"))
        assertEquals("XBOX", JuegosPc.tienda("/x/Halo.xbox"))
        val c = Compatibilidad.leer(Json.parseToJsonElement("""{"games":[{"store":"STEAM","app_id":"STEAM_620","verdict":"WORKS"},{"store":"GOG","app_id":"GOG_7","verdict":"BROKEN"},{"store":"STEAM","app_id":"STEAM_1","verdict":"??"}]}"""))
        assertEquals(mapOf("STEAM:620" to "WORKS", "GOG:7" to "BROKEN"), c)
        assertEquals("Funciona", Compatibilidad.texto("WORKS"))
    }

    @Test
    fun laPs5DiceQueEstaJugando() {
        val on = "HTTP/1.1 200 Ok\nhost-id:AABB\nhost-type:PS5\nhost-name:Salon\nhost-request-port:997\nrunning-app-name:ASTRO BOT\nrunning-app-titleid:PPSA21564\n"
        assertEquals(Ps5("Salon", "10.0.0.5", EstadoEquipo.ENCENDIDO, "ASTRO BOT"), Equipos.leerFichaPs5(on, "10.0.0.5"))
        assertEquals(EstadoEquipo.REPOSO, Equipos.leerFichaPs5("HTTP/1.1 620 Server Standby\nhost-type:PS5\nhost-name:Salon\n", "x")!!.estado)
        assertNull(Equipos.leerFichaPs5("HTTP/1.1 404 No\n", "x"))
    }

    @Test
    fun elEncuadreSigueALoImportante() {
        // Todo negro y algo brillante a un lado, como un hero con el personaje a la derecha.
        fun negroCon(desde: Int, hasta: Int) = IntArray(96 * 30) { val x = it % 96; val y = it / 96; if (x in desde until hasta && y in 5..25) (if ((x + y) % 3 == 0) 0xFFFFFF else 0x90D070) else 0x050505 }
        fun visto(desde: Int, hasta: Int, destino: Float = .5f): Float {
            val s = Foco.sesgo(Foco.columnas(negroCon(desde, hasta), 96, 30), .57f, destino)
            val v = (96 * .57f).toInt(); val o = (s + 1) / 2 * (96 - v)
            return ((desde + hasta) / 2f - o) / v
        }
        assertTrue(visto(66, 80) in .3f..0.8f, "derecha: ${visto(66, 80)}")
        assertTrue(visto(12, 26) in .2f..0.7f, "izquierda: ${visto(12, 26)}")
        assertTrue(visto(41, 55) in .4f..0.6f, "centro: ${visto(41, 55)}")
        assertTrue(visto(41, 55, .7f) > .6f, "en su sitio: ${visto(41, 55, .7f)}")
        assertEquals(0f, Foco.sesgo(FloatArray(96) { 5f }, .57f).let { if (kotlin.math.abs(it) < .03f) 0f else it })
        assertEquals(0f, Foco.sesgo(FloatArray(96) { it.toFloat() }, 1f))
    }

    @Test
    fun loCorregidoEnRommSeVeAqui() {
        val propia = Datos(titulo = "Mal", portada = "/media/a.png", fondo = "/media/hero.png", resumen = "viejo", ano = 1999, empresa = "Casa", fuente = "libretro")
        val servidor = Datos(titulo = "Bien", portada = "http://romm/b.png", resumen = "nuevo", ano = 2001, fuente = "romm")
        val d = servidor.sobre(propia, false)
        assertEquals(listOf("Bien", "http://romm/b.png", "/media/hero.png", 2001, "Casa"), listOf(d.titulo, d.portada, d.fondo, d.ano, d.empresa))
        assertEquals("/media/a.png", servidor.sobre(propia, true).portada)
    }

    @Test
    fun unaCapturaNoEsUnHero() {
        val solo = Datos(titulo = "Ico", captura = "http://romm/pantalla.png", fuente = "romm")
        assertNull(solo.de(Arte.FONDO))
        val junto = solo.con(Datos(fondo = "http://sgdb/hero.png", captura = "http://otra", fuente = "steamgriddb"))
        assertEquals("http://sgdb/hero.png", junto.de(Arte.FONDO))
        assertEquals("http://romm/pantalla.png", junto.captura)
        assertTrue(Steam.heros && SteamGridDb("").heros && !Libretro().heros)
    }

    @Test
    fun fichaDeScreenScraper() {
        val j = Json.parseToJsonElement(
            """{"noms":[{"region":"us","text":"Game US"},{"region":"eu","text":"Game EU"}],"synopsis":[{"langue":"en","text":"Hi"},{"langue":"es","text":"Hola"}],
            "medias":[{"type":"ss","region":"us","url":"s"},{"type":"box-2D","region":"us","url":"u"},{"type":"box-2D","region":"eu","url":"e"}],"dates":[{"region":"eu","text":"2004-05-06"}],"note":{"text":"17"},"developpeur":{"text":"Casa"}}"""
        )
        val d = ScreenScraper("", "", "", "").leer(j)!!
        assertEquals(Datos("Game EU", "e", null, "Hola", 2004, emptyList(), "Casa", 85, null, "screenscraper", salida = "2004-05-06", captura = "s"), d)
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

    @Test
    fun imagenesDeCadaSitio() {
        fun j(t: String) = Json.parseToJsonElement(t)
        // SteamGridDB
        val sg = SteamGridDb("").leer(listOf(j("""{"url":"g.png","thumb":"t.png","author":{"name":"Ana"}}"""), j("""{"thumb":"x"}""")), "Hades")
        assertEquals(listOf(Hallazgo("g.png", "SteamGridDB", "Hades", "t.png", "Ana")), sg)
        // ScreenScraper: primero el tipo y luego la región
        val ss = ScreenScraper("", "", "", "")
        val juego = j("""{"noms":[{"region":"eu","text":"Juego"}],"medias":[{"type":"wheel","region":"us","url":"w-us"},{"type":"wheel","region":"eu","url":"w-eu"},{"type":"wheel-hd","region":"jp","url":"hd"},{"type":"fanart","url":"f"}]}""")
        assertEquals(listOf("hd", "w-eu", "w-us"), ss.medios(juego, Arte.LOGO).map { it.url })
        assertEquals("hd", ss.leer(juego)!!.logo)
        val sistema = j("""{"medias":[{"type":"wheel","url":"logo"},{"type":"photo","url":"foto"},{"type":"video","url":"v"},{"type":"icon","url":"i"},{"type":"background","url":"b"},{"type":"logo-monochrome","format":"svg","url":"no"}]}""")
        assertEquals(listOf("foto", "b", "logo", "i"), Arte.entries.map { a -> ss.deSistema(sistema, a).joinToString { it.url } })
        // IGDB: el de la consola y los de sus modelos, sin repetir
        val logos = Igdb("", "").logos(listOf(j("""{"name":"PS3","platform_logo":{"image_id":"a"},"versions":[{"name":"Slim","platform_logo":{"image_id":"b"}},{"name":"Fat","platform_logo":{"image_id":"a"}},{"name":"X"}]}""")))
        assertEquals(listOf("PS3", "Slim"), logos.map { it.titulo })
        assertTrue(logos[0].url.endsWith("/t_720p/a.png"))
        // RetroAchievements: las imágenes de relleno no cuentan
        val ra = RetroLogros("", "").leerImagenes(j("""{"Title":"Sonic","ImageIcon":"/Images/067895.png","ImageTitle":"/Images/000002.png","ImageIngame":"/Images/5.png"}"""), Arte.FONDO)
        assertEquals(listOf("https://media.retroachievements.org/Images/5.png"), ra.map { it.url })
        // RomM
        val r = Romm(CuentaRomm("http://casa", ""))
        val rom = j("""{"name":"Ico","path_cover_large":"roms/1/2/cover/big.png?ts=1","merged_screenshots":["a b.png"],"ss_metadata":{"logo_path":"roms/1/2/logo/logo.png","fanart_url":"https://ss/f"},"launchbox_metadata":{"box3d_path":"roms/1/2/box3d.png"}}""")
        assertEquals(listOf("http://casa/assets/romm/resources/roms/1/2/cover/big.png?ts=1", "http://casa/assets/romm/resources/roms/1/2/box3d.png"), r.leerImagenes(rom, Arte.PORTADA).map { it.url })
        // El arte, delante; las capturas, detrás y dicho.
        assertEquals(listOf("https://ss/f" to "RomM, ScreenScraper", "http://casa/assets/romm/resources/a%20b.png" to "RomM, captura"), r.leerImagenes(rom, Arte.FONDO).map { it.url to it.fuente })
        assertEquals("RomM, ScreenScraper", r.leerImagenes(rom, Arte.LOGO).single().fuente)
        val c = r.leerCaratulas(j("""[{"provider":"sgdb","name":"Ico","resources":[{"url":"u","thumb":"t","type":"static"},{"url":"v","type":"animated"}]}]"""))
        assertEquals(listOf(Hallazgo("u", "RomM, SteamGridDB", "Ico", "t")), c)
        // Wikimedia
        val w = Commons.leer(j("""{"query":{"pages":[{"index":2,"title":"File:B.jpg","imageinfo":[{"mime":"image/jpeg","thumburl":"b"}]},{"index":1,"title":"File:PS2_Set.png","imageinfo":[{"mime":"image/png","url":"o","thumburl":"a","extmetadata":{"Artist":{"value":"<a href='x'>Evan-Amos</a>"},"LicenseShortName":{"value":"Public domain"}}}]},{"index":3,"title":"File:C.ogg","imageinfo":[{"mime":"audio/ogg","url":"c"}]}]}}"""))
        assertEquals(Hallazgo("a", "Wikimedia", "PS2 Set", credito = "Evan-Amos, Public domain"), w.first())
        assertEquals(2, w.size)
    }

    @Test
    fun dibujosDeTodasLasConsolas() {
        Consolas.todas.forEach { c -> Dibujo.entries.forEach { d -> assertTrue(DibujosLibretro.url(c, d) != null, c.id) } }
        assertTrue("/flatux/" in DibujosLibretro.url(Consolas.porId("ps3")!!, Dibujo.DETALLE)!!)
        assertNull(Consolas.porCarpeta("Android"))
    }

    @Test
    fun coloresLegibles() {
        assertEquals(0xFF7033, Rgb.aHsv(0xFF7033).let { (h, s, v) -> Rgb.deHsv(h, s, v) })
        assertEquals(0xFF0000, Rgb.deHsv(360, 100, 100))
        assertEquals(Triple(0, 0, 100), Rgb.aHsv(0xFFFFFF))
        assertEquals(0, Rgb.encima(0xFFC83D))
        assertEquals(0xFFFFFF, Rgb.encima(0x1B3A8F))
        assertTrue(Rgb.contraste(Rgb.visible(0x000010, 0), 0) >= 2.2)
        assertTrue(Rgb.contraste(Rgb.visible(0xFFFFFF, 0xF7F7F5), 0xF7F7F5) >= 2.2)
        assertEquals(0xFF7033, Rgb.visible(0xFF7033, 0))
    }

    @Test
    fun codigoQr() {
        // Comprobado con un lector de verdad.
        val q = Qr.crear("http://192.168.1.123:8765/abcde")
        assertEquals(29, q.size)
        assertEquals("235f94ab", q.joinToString("") { f -> f.joinToString("") { if (it) "1" else "0" } }.hashCode().toString(16))
    }

    @Test
    fun escribirDesdeElMovil() {
        var recibido = ""
        val m = DesdeMovil("Clave <de> prueba", "Pégala aquí") { recibido = it }
        try {
            fun pedir(ruta: String, cuerpo: String? = null): Pair<Int, String> {
                val c = java.net.URL("http://127.0.0.1:${m.puerto}$ruta").openConnection(java.net.Proxy.NO_PROXY) as java.net.HttpURLConnection
                if (cuerpo != null) { c.doOutput = true; c.outputStream.use { it.write(cuerpo.toByteArray()) } }
                return c.responseCode to ((if (c.responseCode < 400) c.inputStream else c.errorStream)?.readBytes()?.toString(Charsets.UTF_8) ?: "")
            }
            assertEquals(404, pedir("/").first)
            assertEquals(404, pedir("/otra", "t=mal").first)
            assertTrue("Clave &lt;de> prueba" in pedir(m.ruta).second)
            assertTrue("Enviado" in pedir(m.ruta, "t=a%2Bb+%C3%B1").second)
            assertEquals("a+b ñ", recibido)
            assertTrue("type=\"password\"" !in pedir(m.ruta).second)
            // Ni recortado ni a medias: si no cabe, se dice y a la consola no llega nada.
            assertTrue("demasiado largo" in pedir(m.ruta, "t=" + "x".repeat(Tecleo.CAMPO + 1)).second)
            assertTrue("demasiado largo" in pedir(m.ruta, "t=" + "x".repeat(Tecleo.CAMPO * 13)).second)
            assertEquals("a+b ñ", recibido)
            pedir(m.ruta, "t=" + "%C3%B1".repeat(Tecleo.CAMPO))
            assertEquals(Tecleo.CAMPO, recibido.length)
        } finally { m.cerrar() }
        val clave = DesdeMovil("Clave", "", secreto = true) { recibido = it }
        try {
            val url = java.net.URL("http://127.0.0.1:${clave.puerto}${clave.ruta}")
            fun mandar(t: String) = (url.openConnection(java.net.Proxy.NO_PROXY) as java.net.HttpURLConnection).run { doOutput = true; outputStream.use { it.write("t=$t".toByteArray()) }; inputStream.readBytes().toString(Charsets.UTF_8) }
            assertTrue("type=\"password\"" in url.openConnection(java.net.Proxy.NO_PROXY).getInputStream().readBytes().toString(Charsets.UTF_8))
            assertTrue("dos" !in mandar("+dos++espacios+"))
            assertEquals(" dos  espacios ", recibido)
        } finally { clave.cerrar() }
    }

    @Test
    fun teclear() {
        assertEquals("ab", Tecleo.anadir("a", "\nb\t", 2))
        assertNull(Tecleo.anadir("a", "bc", 2))
        val mando = "\uD83C\uDFAE"
        assertEquals("a", Tecleo.borrar("a$mando"))
        assertEquals("a", Tecleo.borrar("ae\u0301"))
        assertEquals("", Tecleo.borrar(""))
        assertEquals("a", Tecleo.principio("a$mando", 2))
        assertEquals("a$mando", Tecleo.principio("a$mando", 3))
        assertEquals("b", Tecleo.fin("a${mando}b", 2))
        assertEquals("${mando}b", Tecleo.fin("a${mando}b", 3))
        assertEquals("ab", Tecleo.fin("ab", 9))
    }

    @Test
    fun mantener() {
        var ahora = 0L
        val citas = ArrayList<Pair<Long, () -> Unit>>()
        fun pasa(ms: Long) { ahora += ms; citas.filter { it.first <= ahora }.forEach { c -> if (citas.remove(c)) c.second() } }
        var hay: String? = "A"
        val hecho = ArrayList<String>()
        val m = Mantenida({ ms, f -> (ahora + ms to f).let { c -> citas += c; { citas -= c } } }, { hay }, { hecho += "jugar $hay" }, { hecho += "menú" })
        fun sale(vararg que: String) { pasa(5_000); assertEquals(que.toList(), hecho); assertTrue(citas.isEmpty()); hecho.clear(); hay = "A" }
        // Antes, justo en el tiempo y después.
        m.aprieta(); pasa(549); m.suelta(); sale("menú")
        m.aprieta(); pasa(550); m.suelta(); sale("jugar A")
        m.aprieta(); pasa(3_000); m.suelta(); sale("jugar A")
        // Cambia lo que se está señalando: ni se abre lo nuevo ni sale el menú al soltar.
        m.aprieta(); pasa(300); hay = "B"; pasa(300); m.suelta(); sale()
        m.aprieta(); pasa(300); hay = "B"; m.suelta(); sale()
        m.aprieta(); pasa(300); hay = null; pasa(300); m.suelta(); sale()
        // El aviso de Android y el reloj propio son la misma pulsación.
        m.aprieta(); pasa(400); m.cumple(); m.cumple(); pasa(400); m.suelta(); sale("jugar A")
        m.aprieta(); pasa(100); m.olvida(); pasa(900); m.suelta(); sale()
        m.aprieta(); pasa(100); m.suelta(cancelada = true); sale()
        hay = null; m.aprieta(); pasa(900); m.suelta(); sale()
    }

    @Test
    fun telemetria() {
        val salida = "zona cpu-1-7 61000\nzona cpu-0-0 48000\nzona gpuss-0 99000\nzona cpu-roto -274000\ncpumax 3187200\ncpu 2016000\ngpu 680000000\ngpumax 680000000\ngpuuso 47 %\ncorriente -1850000\ntension 3900000\nfotogramas\n16666666\n" +
            (0..80).joinToString("\n") { i -> "${i * 16_666_666L + 5}\t${i * 16_666_666L + 1_000_000}\t${i * 16_666_666L + 9}" } + "\n0\t9223372036854775807\t0\n"
        val m = Telemetria.leer(salida)
        assertEquals(Medidas(fps = 60, grados = 61, cpuMhz = 2016, cpuMaximo = 3187, gpuMhz = 680, gpuMaximo = 680, gpuUso = 47, vatios = 7.215, gradosGpu = 99, miliamperios = 1850), m.copy(vatios = m.vatios?.let { Math.round(it * 1000) / 1000.0 }))
        assertEquals(30, Telemetria.fps((1..40).map { "0 ${it * 33_333_333L} 0" }))
        assertNull(Telemetria.leer("").fps)
        assertEquals(Medidas(), Telemetria.leer("ruido\n\nzona x"))
        assertEquals(60 to 0x1a2bL, Telemetria.leer("cuadros 00001a2b\nfotogramas\n" + (0..60).joinToString("\n") { (5_000_000_000L + it * 16_666_667L).toString() }).let { it.fps to it.cuadros })
        assertTrue("SurfaceFlinger --latency \"$" + "c\"" in Telemetria.guion)
    }

    @Test
    fun ponmeAlgo() {
        val dia = 86_400_000L
        val ahora = 1_000 * dia
        val todos = listOf(
            Candidato("nuevo-corto", dura = 120), Candidato("nuevo-largo", dura = 3_600, generos = listOf("Role-playing (RPG)")),
            Candidato("a-medias", jugado = 300, ultima = ahora - 5 * dia, dura = 900), Candidato("olvidado", jugado = 60, ultima = ahora - 200 * dia),
            Candidato("acabado", jugado = 1_000, ultima = ahora - 100 * dia, dura = 600)
        )
        fun salen(r: Rato, g: Ganas) = (1..400).mapNotNull { Elegir.proponer(todos, r, g, ahora, azar = kotlin.random.Random(it))?.id }.groupingBy { it }.eachCount()
        assertEquals(setOf("nuevo-corto", "nuevo-largo"), salen(Rato.HORA, Ganas.EMPEZAR).keys)
        assertEquals(setOf("a-medias"), salen(Rato.HORA, Ganas.SEGUIR).keys)
        assertEquals(setOf("olvidado"), salen(Rato.HORA, Ganas.RETOMAR).keys)
        val poco = salen(Rato.POCO, Ganas.EMPEZAR)
        assertTrue(poco.getValue("nuevo-corto") > poco["nuevo-largo"].let { it ?: 0 } * 5)
        val tarde = salen(Rato.TARDE, Ganas.EMPEZAR)
        assertTrue(tarde.getValue("nuevo-largo") > poco["nuevo-largo"].let { it ?: 0 })
        // No repite hasta agotar.
        val vistos = LinkedHashSet<String>()
        repeat(5) { vistos += Elegir.proponer(todos, Rato.HORA, Ganas.LO_QUE_SEA, ahora, vistos)!!.id }
        assertEquals(5, vistos.size)
        assertNull(Elegir.proponer(emptyList(), Rato.HORA, Ganas.LO_QUE_SEA, ahora))
        assertEquals("Lo dejaste hace 5 días, y llevas 5 horas. Te queda alrededor de 10 horas.", Elegir.proponer(todos, Rato.HORA, Ganas.SEGUIR, ahora)!!.motivo)
        assertEquals("hace 6 meses", Elegir.ultimaVez(ahora - 200 * dia, ahora))
        assertEquals("ayer", Elegir.ultimaVez(ahora - dia, ahora))
    }

    /** El lunes 28 a las 13:55, lo del domingo por la noche es de ayer, aunque no hayan pasado 24 horas. */
    @Test
    fun laUltimaVezVaPorDiasDelCalendario() {
        val zona = java.time.ZoneId.of("Europe/Madrid")
        fun a(dia: Int, hora: Int, mes: Int = 12, ano: Int = 2026) = java.time.LocalDateTime.of(ano, mes, dia, hora, 55).atZone(zona).toInstant().toEpochMilli()
        val ahora = a(28, 13)
        for ((ultima, cuando, hace) in listOf(
            Triple(a(28, 0), "hoy", "hoy"), Triple(a(27, 23), "ayer", "ayer"), Triple(a(27, 1), "ayer", "ayer"), Triple(a(26, 20), "el sábado", "hace 2 días"),
            Triple(a(21, 20), "hace 1 semana", "hace 7 días"), Triple(a(3, 9, 3), "en marzo", "hace 10 meses"), Triple(a(3, 9, 3, 2025), "en marzo de 2025", "hace un año"),
            // Con el reloj de la consola atrasado.
            Triple(a(29, 9), "hoy", "hoy")
        )) {
            assertEquals(cuando, Elegir.cuando(ultima, ahora, zona))
            assertEquals(hace, Elegir.ultimaVez(ultima, ahora, zona))
        }
    }

    @Test
    fun diarioPorDias() {
        val hoy = java.time.LocalDate.of(2026, 12, 25)
        // Media hora de hoy y una de ayer: la partida pasó de medianoche.
        val d = Diario().sesion(hoy, 30, "a", 90).con(hoy, "b", 10).con(hoy.minusDays(8), "a", 500)
        assertEquals(40, d.total(hoy))
        assertEquals(60, d.total(hoy.minusDays(1)))
        assertEquals(listOf("a" to 90, "b" to 10), d.porJuego(7, hoy))
        assertEquals(listOf("a" to 590, "b" to 10), d.porJuego(30, hoy))
        assertEquals(7, d.ultimos(7, hoy).size)
        assertEquals(hoy to 40, d.ultimos(7, hoy).last())
        assertEquals(d, d.con(hoy, "c", 0))
    }

    @Test
    fun cuentasDeMiTiempo() {
        val hoy = java.time.LocalDate.of(2026, 12, 25)
        fun hace(n: Int) = hoy.minusDays(n.toLong())
        val d = Diario().con(hace(1), "a", 60).con(hace(2), "a", 30).con(hace(4), "b", 50).con(hace(8), "a", 20)
        // Hoy aún no se ha jugado: la racha sigue viva desde ayer.
        assertEquals(2, d.racha(hoy)); assertEquals(3, d.con(hoy, "b", 5).racha(hoy)); assertEquals(0, d.racha(hoy.plusDays(1)))
        assertEquals(140, d.suma(7, hoy)); assertEquals(20, d.media(7, hoy))
        // Se apunta desde hace nueve días: la media de un mes no se reparte entre treinta.
        assertEquals(160 / 9, d.media(30, hoy))
        assertNull(d.antes(7, hoy)); assertEquals(20, d.con(hace(13), "c", 0).con(hace(14), "c", 40).antes(7, hoy))
        assertEquals(0, Diario().racha(hoy)); assertEquals(0, Diario().media(7, hoy)); assertNull(Diario().antes(7, hoy))
    }

    @Test
    fun loQueDuraCadaJuego() {
        fun j(t: String) = kotlinx.serialization.json.Json.parseToJsonElement(t)
        val igdb = Igdb("", "").conDuracion(Datos(titulo = "Ico"), j("""{"hastily":21600,"normally":28800}"""))
        assertEquals(listOf(360, 480, null, "IGDB"), listOf(igdb.dura, igdb.duraExtras, igdb.duraTodo, igdb.duraDe))
        assertNull(Igdb("", "").conDuracion(Datos(), j("{}")).duraDe)
        // Los de HowLongToBeat van delante y los tres juntos, sin mezclar sitios.
        val hltb = Datos(dura = 400, duraTodo = 900, duraDe = Romm.HLTB)
        listOf(igdb.con(hltb), hltb.con(igdb), Datos(dura = 1).con(hltb)).forEach { assertEquals(listOf(400, null, 900, Romm.HLTB), listOf(it.dura, it.duraExtras, it.duraTodo, it.duraDe)) }
        assertEquals(7, Datos(dura = 7).con(Datos()).dura)
        assertNull(Romm.minutos(0)); assertNull(Romm.minutos(null)); assertEquals(60, Romm.minutos(3600))
    }

    @Test
    fun regionesEIdiomas() {
        assertEquals(listOf(Region.EUROPA, Region.USA), Region.de("Juego (USA, Europe) (En,Fr).iso"))
        assertEquals(listOf(Region.ESPANA), Region.de("Juego (Spain) (Disc 1)"))
        assertTrue(Region.de("Juego [v0]").isEmpty())
        assertEquals(Idioma.ESPANOL, Idioma.de("Es un videojuego de carreras para la consola que salió en el año 2004 con muchos coches."))
        assertEquals(Idioma.INGLES, Idioma.de("It is a racing game for the console that was released in 2004 with a lot of cars."))
        assertNull(Idioma.de("Gran Turismo"))
        val ingles = Datos(resumen = "It is a racing game for the console that was released in 2004 with a lot of cars.", empresa = "A")
        val espanol = Datos(resumen = "Es un videojuego de carreras para la consola que salió en el año 2004 con muchos coches.", empresa = "B", credito = "W")
        assertEquals("A W", ingles.con(espanol).let { it.empresa + " " + it.credito })
        assertEquals(espanol.resumen, espanol.con(ingles).resumen)
        assertTrue(!ingles.bienDescrito && espanol.bienDescrito)
    }

    @Test
    fun wikipediaYWikidata() {
        val respuestas = mapOf(
            "https://es.wikipedia.org" to """{"query":{"pages":[
                {"index":1,"title":"Gran Turismo (serie)","description":"serie de videojuegos","extract":"Gran Turismo es una serie de videojuegos de carreras desarrollada por Polyphony Digital y publicada por Sony.","pageprops":{"wikibase_item":"Q1"}},
                {"index":3,"title":"Gran Turismo 3: A-Spec","description":"videojuego de 2001","extract":"Gran Turismo 3 es un videojuego de carreras para PlayStation 2 que se vendió mucho.","pageprops":{"wikibase_item":"Q3"}},
                {"index":2,"title":"Gran Turismo 4","description":"videojuego de 2004","extract":"Gran Turismo 4 (グランツーリスモ4 Guran Tsūrisumo Fō?) es un videojuego de carreras para la consola PlayStation 2.\nTiene más de setecientos coches.","pageprops":{"wikibase_item":"Q4"}}]}}""",
            "ids=Q4&props=claims" to """{"entities":{"Q4":{"claims":{"P178":[{"mainsnak":{"datavalue":{"value":{"id":"Q10"}}}}],"P136":[{"mainsnak":{"datavalue":{"value":{"id":"Q11"}}}}],"P1873":[{"mainsnak":{"datavalue":{"value":{"amount":"+6"}}}}],
                "P577":[{"mainsnak":{"datavalue":{"value":{"time":"+2004-12-28T00:00:00Z","precision":11}}},"qualifiers":{"P291":[{"datavalue":{"value":{"id":"Q17"}}}]}},{"mainsnak":{"datavalue":{"value":{"time":"+2005-03-09T00:00:00Z","precision":11}}},"qualifiers":{"P291":[{"datavalue":{"value":{"id":"Q46"}}}]}}]}}}}""",
            "props=labels" to """{"entities":{"Q10":{"labels":{"en":{"value":"Polyphony Digital"}}},"Q11":{"labels":{"es":{"value":"videojuego de carreras"},"en":{"value":"racing video game"}}}}}"""
        )
        val w = Wikipedia { url -> Json.parseToJsonElement(respuestas.entries.firstOrNull { it.key in url }?.value ?: "{}") }
        val d = w.datos(Consulta("Gran Turismo 4", Consolas.porId("ps2")!!))!!
        assertEquals("Gran Turismo 4 es un videojuego de carreras para la consola PlayStation 2.\n\nTiene más de setecientos coches.", d.resumen!!)
        // La fecha es la europea, que va antes que la japonesa.
        assertEquals("Polyphony Digital|Carreras|1-6|2005-03-09|2005", listOf(d.empresa, d.generos.single(), d.jugadores, d.salida, d.ano).joinToString("|"))
        assertNull(w.datos(Consulta("Otra cosa sin artículo", Consolas.porId("ps2")!!)))
    }

    @Test
    fun fichasDeLibretro() {
        val f = FichasLibretro { clave, _ ->
            val l = FichasLibretro()
            when (clave.substringAfterLast('/')) {
                "genre" -> l.extraer("game (\n\tcomment \"007 - NightFire (USA, Europe) (En,Fr,De)\"\n\tgenre \"Shooter\"\n\trom ( crc 56C83C16 )\n)")
                "developer" -> l.extraer("game (\n\tcomment \"007: NightFire (USA, Europe) (En,Fr,De)\"\n\tdeveloper \"JV Games\"\n)")
                "maxusers" -> l.extraer("game (\n\tcomment \"007 - NightFire (USA)\"\n\tusers 2\n)")
                else -> emptyList()
            }
        }
        val d = f.datos(Consulta("007 - NightFire", Consolas.porId("gba")!!))!!
        assertEquals("Shooter|JV Games|1-2", listOf(d.generos.single(), d.empresa, d.jugadores).joinToString("|"))
        assertEquals("Disparos", Generos.mostrar(d.generos.single()))
        assertNull(f.datos(Consulta("007 - NightFire", Consolas.porId("ps2")!!)))
    }

    @Test
    fun caidasDeFotogramas() {
        val f = Fotogramas()
        val paso = 16_666_667L
        var t = 1_000_000_000L
        // Diez segundos a 60, medidos cada segundo con solape, y un tirón de 100 ms por segundo.
        val todos = buildList { repeat(600) { i -> t += if (i % 60 == 59) 100_000_000L else paso; add(t) } }
        for (i in 60..600 step 60) f.sumar(todos.subList((i - 127).coerceAtLeast(0), i))
        assertEquals(10, f.bajo!!)
        assertTrue(f.trazo(60).max() > 99f)
        // Una pantalla de carga de tres segundos no es un tirón, y un hueco entre medidas tampoco.
        val g = Fotogramas()
        val liso = (1..200).map { it * paso }
        g.sumar(liso); g.sumar((1..200).map { liso.last() + 3_000_000_000L + it * paso })
        assertEquals(60, g.bajo!!)
        assertEquals(50, Telemetria.uso(100L to 1_000L, 200L to 1_200L))
        val m = Telemetria.leer("zona cpu-0 61000\nzona gpuss-0 55000\nprocesador  100 0 50 800 50 0 0 0 0 0\nocupa VmRSS:   2500000 kB")
        assertEquals("61 55 2.5 (150, 1000)", "${m.grados} ${m.gradosGpu} ${m.memoriaJuego} ${m.cuentas}")
    }

    @Test
    fun modelosDeSketchfab() {
        val s = Sketchfab("x") { _, _ -> Json.parseToJsonElement("""{"results":[{"uid":"a1","name":"Consola","user":{"displayName":"Ana"},"license":{"label":"CC Attribution"},"faceCount":9000,"thumbnails":{"images":[{"url":"g","width":1024},{"url":"p","width":256},{"url":"m","width":64}]},"archives":{"glb":{"size":5000000}}},{"uid":"b","name":"Enorme","archives":{"glb":{"size":900000000}}}]}""") }
        val m = s.buscar("consola").single()
        assertEquals("p|\"Consola\", Ana, CC Attribution, sketchfab.com/3d-models/a1", m.miniatura + "|" + m.credito)
        val f = File.createTempFile("modelo", ".glb")
        f.writeText("glTF" + "x".repeat(40)); assertTrue(Sketchfab.vale(f)); f.writeText("<html>".repeat(9)); assertTrue(!Sketchfab.vale(f))
    }

    @Test
    fun paquetesDeImagenes() {
        val casos = mapOf("snes pal" to "snes", "ps3" to "ps3", "wiiware" to "wii", "mame" to "arcade", "Nintendo_3DS-hero" to "3ds", "PlayStation 2 (white)" to "ps2", "Game Boy Advance" to "gba", "favorites" to null, "ps4" to null, "ps5" to "ps5", "PS1" to "psx")
        casos.forEach { (n, c) -> assertEquals(c, PaqueteImagenes.consola(n)?.id, n) }
        val nombres = "switch 2,wiiware,n64 alt,nes alt,gb alt,snes alt,snes,n3ds,nes alt 2,wiiu,gba,gc,nes,wii alt 2,nds,n64,gbc,wii alt,wii,switch,gb,ps4,ps5,psvita,psp,ps1,ps3,ps2,genesis alt,megadrive,dreamcast,gamegear,segacd,sega32x,genesis,saturn".split(",")
        fun img(r: String) = PaqueteImagenes.Imagen(r, 1) { "".byteInputStream() }
        val puestas = PaqueteImagenes.repartir(nombres.map { img("Black iisu Icons/platforms/$it.png") }).filter { it.consola != null }.associate { it.consola!!.id to it.imagen.nombre }
        listOf("snes", "wii", "switch", "megadrive", "nes", "ps3", "ps2", "gba", "n64").forEach { assertEquals(it, puestas[it]) }
        assertEquals("switch2", PaqueteImagenes.consola("switch 2")?.id)
        val d = carpeta(); escribir(d, "sony/ps2.png", "x"); escribir(d, "leeme.txt", "x")
        assertEquals("sony/ps2.png", PaqueteImagenes.leer(d, setOf("png")) { it.single().ruta.substringAfter("/") })
    }

    @Test
    fun paquetesDeIisuYCocoon() {
        fun img(r: String) = PaqueteImagenes.Imagen(r, 1) { "".byteInputStream() }
        fun ver(vararg r: String, oscuro: Boolean = true) = PaqueteImagenes.repartir(r.map(::img), oscuro = oscuro).map { "${it.consola?.id}|${it.juego}|${it.app}|${it.arte}|${it.imagen.nombre}" }.sorted()
        assertEquals(listOf("snes|null|null|FONDO|background", "snes|null|null|ICONO|dark_icon", "snes|null|null|LOGO|title"), ver("monkeyicons/snes/icon.png", "monkeyicons/snes/dark_icon.png", "monkeyicons/snes/title.png", "monkeyicons/snes/background.jpg", "monkeyicons/snes/slide_1.png"))
        assertEquals(listOf("snes|null|null|ICONO|icon"), ver("m/snes/icon.png", "m/snes/dark_icon.png", oscuro = false))
        assertEquals(listOf("nds|null|null|LOGO|nds_title"), ver("nds_title.png"))
        assertEquals(listOf("gba|Golden Sun|null|FONDO|hero_1", "gba|Golden Sun|null|ICONO|icon"), ver("assets/media/roms/consoles/gba/Golden Sun/icon.png", "assets/media/roms/consoles/gba/Golden Sun/hero_1.png", "assets/media/roms/consoles/gba/Golden Sun/hero_2.png"))
        assertEquals(listOf("null|null|com.netflix.mediaclient|ICONO|icon"), ver("assets/media/android/apps/com.netflix.mediaclient/icon.png"))
        assertEquals(listOf("gba|null|null|FONDO|hero", "gba|null|null|ICONO|icon"), ver("t/smart_folders/by_platform/gba/hero.png", "t/smart_folders/by_platform/gba/icon.png", "t/smart_folders/favorites/icon.png", "t/icon_overlays/gba/mask.png", "t/wallpapers/main.png", "t/preview.png"))
        assertEquals(listOf("snes|null|null|FONDO|snes pal"), ver("heroes/snes pal.gif"))
        val d = carpeta()
        escribir(d, "theme.json", """{"name":"Noche","author":"Ana","theme_mode":"oled","color_scheme":{"accent":"#FF336699","text":"#ffffff"}}""")
        escribir(d, "wallpapers/main.webp", "x"); escribir(d, "wallpapers/top.mp4", "x"); escribir(d, "sounds/navigate.ogg", "x")
        PaqueteImagenes.conTema(d) { t ->
            assertEquals("Noche|Ana|OLED|${0x336699}|main|top|[navigate]", "${t!!.nombre}|${t.autor}|${t.modo}|${t.acento}|${t.principal?.nombre}|${t.externo?.nombre}|${t.sonidos.keys}")
        }
    }

    @Test
    fun accesosDeStreaming() {
        val pc = "0A1B2C3D-1111-2222-3333-444455556666"
        val app = "99999999-aaaa-bbbb-cccc-dddddddddddd"
        assertEquals(EntradaStreaming(pc, "Torre", "Hades", "123456"), AccesoStreaming.leer(pc + "123456", "Hades (Torre)"))
        assertEquals(EntradaStreaming(pc, "Torre", "Hades", null, app), AccesoStreaming.leer("$pc:app:$app", "Hades (Torre)"))
        assertEquals(EntradaStreaming("$pc#48989", "Torre", "Hades", "-77"), AccesoStreaming.leer("$pc#48989:id:-77", "Hades (Torre)"))
        assertEquals(EntradaStreaming(pc, "", "Prey (2017)", null, app), AccesoStreaming.leer("recent:$pc:app:$app", "Prey (2017)"))
        listOf(pc, "$pc#48989", "$pc:continue", "otra cosa").forEach { assertEquals(null, AccesoStreaming.leer(it, "Torre")) }
    }

    @Test
    fun recortarBlanco() {
        // Un cuadro azul con una ventana blanca dentro, sobre papel blanco.
        val n = 40
        fun foto() = IntArray(n * n) { i -> val x = i % n; val y = i / n; if (x in 10..29 && y in 10..29 && !(x in 16..23 && y in 16..23)) 0xFF2060C0.toInt() else 0xFFFFFFFF.toInt() }
        val px = foto()
        assertTrue(Recorte.quitarBlanco(px, n, n))
        assertEquals(0, px[0]); assertEquals(0xFF2060C0.toInt(), px[12 * n + 12]); assertEquals(0xFFFFFFFF.toInt(), px[20 * n + 20])
        // Ya recortada, o sin papel blanco, no se toca.
        assertTrue(!Recorte.quitarBlanco(px, n, n))
        val oscura = IntArray(n * n) { 0xFF101010.toInt() }
        assertTrue(!Recorte.quitarBlanco(oscura, n, n) && oscura.all { it == 0xFF101010.toInt() })
        // Una consola blanca se perdería entera.
        assertTrue(!Recorte.quitarBlanco(IntArray(n * n) { 0xFFFFFFFF.toInt() }, n, n))
    }

    @Test
    fun switchPreparado() {
        val emus = Emuladores.leer(File("../app/src/main/assets/emuladores.json").let { if (it.isFile) it else File("app/src/main/assets/emuladores.json") }.readText())
        fun pedir(id: String, paquete: String, consola: String, ruta: String) = Emuladores.orden(Instalado(emus.first { it.id == id }, paquete), Juego(ruta, "x", consola, ruta)).let { it.actividad + " " + it.extras }
        val pea = "dev.nxnative.android.peanuts"
        assertEquals("$pea.Launch {title_id=0100F43008C44000}", pedir("peanuts", pea, "switch", "/r/Leyendas [0100F43008C44000].nsz"))
        assertEquals("$pea.Launch {game=/r/Leyendas [0100F43008C44000].nutshell}", pedir("peanuts", pea, "switch", "/r/Leyendas [0100F43008C44000].nutshell"))
        assertEquals("$pea.Launch {game=/r/Leyendas.xci}", pedir("peanuts", pea, "switch", "/r/Leyendas.xci"))
        assertEquals("dev.asterwake.android.Launch {title_id=040074A01BF12000}", pedir("asterwake", "dev.asterwake.android", "switch2", "/r/x [040074a01bf12000][v0].nsp"))
        assertTrue(runCatching { pedir("peanuts", pea, "switch", "/r/Leyendas.nsz") }.isFailure)
        // Sin número en el nombre: lo dice la licencia que lleva dentro.
        val d = carpeta(); val f = File(d, "Sin numero.nsp")
        val nombres = ("a.nca\u0000" + "0100f43008c440000000000000000005.tik\u0000").toByteArray()
        fun n(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte())
        f.writeBytes("PFS0".toByteArray() + n(2) + n(nombres.size) + n(0) + ByteArray(48) + nombres)
        assertEquals("0100F43008C44000", JuegoSwitch.numero(f.path))
    }

    @Test
    fun textosEnIngles() {
        val f = File("../app/src/main/assets/en.txt").let { if (it.isFile) it else File("app/src/main/assets/en.txt") }
        val hueco = Regex("""\{\d+#?}""")
        f.readLines().filter { it.isNotEmpty() }.forEach { l -> val p = l.split('\t'); assertEquals(2, p.size, l); assertEquals(hueco.findAll(p[0]).map { it.value }.sorted().toList(), hueco.findAll(p[1]).map { it.value }.sorted().toList(), l) }
        try {
            f.useLines { Textos.cargar(it) }
            Textos.nombres = setOf("Solo en casa", "Abrir la puerta de Mario", "Celeste")
            Textos.poner(true)
            fun va(es: String, en: String) = assertEquals(en, Textos.de(es), es)
            va("7 h 5 min más que los 7 días anteriores", "7 h 5 min more than the previous 7 days"); va("45 min menos que el año anterior", "45 min less than the previous year"); va("Lo mismo que los 30 días anteriores", "The same as the previous 30 days")
            va("6 h 20 min, el 46 % de tu tiempo", "6 h 20 min, 46% of your time"); va("Con 3 h de tus otras consolas", "Including 3 h from your other consoles"); va("En 13 juegos", "Across 13 games"); va("En 1 juego", "In 1 game")
            va("Abre un juego desde Bisel. Al volver, aquí verás cuánto has jugado y a qué.", "Open a game from Bisel. When you come back, you will see here how much you have played, and what.")
            va("Ajustes", "Settings"); va("12 juegos", "12 games"); va("1 juego", "1 game")
            va("Seguir con Ico", "Continue with Ico"); va("Jugado ayer, 2 h 5 min", "Played yesterday, 2 h 5 min"); va("Jugado el Monday, menos de 1 min", "Played on Monday, less than 1 min")
            va("Hay versión nueva de GameNative, Moonlight y 3 más", "New version of GameNative, Moonlight and 3 more")
            va("Está en http://romm.casa.es:8080, sin https. Tu clave viajará a la vista, así que úsalo solo en tu red de casa.", "It is at http://romm.casa.es:8080, without https. Your key will travel in plain sight, so only use it on your home network.")
            va("romm.casa.es no responde, ni con https ni con http. Revisa la dirección, el puerto y que la consola esté en la misma red.", "romm.casa.es is not responding, over https or http. Check the address, the port and that the console is on the same network.")
            va("No encuentro romm.casa.es:8080. Revisa que esté bien escrito y que la consola tenga red. Si es un nombre de tu casa, prueba con la IP, por ejemplo 192.168.1.20:8080.", "I can't find romm.casa.es:8080. Check that it is spelled correctly and that the console has a network. If it is a name from your home network, try the IP, for example 192.168.1.20:8080.")
            va("Publicada: 1.2. No se puede seguir", "Published: 1.2. Cannot be followed")
            va("Fps, temperatura del procesador, memoria en uso", "Fps, processor temperature, memory in use")
            va("hace 5 días", "5 days ago"); va("hace 3 semanas", "3 weeks ago"); va("2004, Team Ico, Aventura", "2004, Team Ico, Adventure")
            va("12 juegos  ·  3 en RomM  ·  2 consolas  ·  1 sin emulador\nA abre lo elegido y Start, el menú rápido. Si mantienes Start, juegas sin pasar por la ficha. L1 y R1 cambian de sección.",
                "12 games  ·  3 in RomM  ·  2 consoles  ·  1 without emulator\nA opens the selected item and Start opens the quick menu. Hold Start to play without going through the game's page. L1 and R1 change section.")
            // Con dos pantallas, o con otra partida en RomM, a estos textos se les pega una frase más.
            va("12 juegos  ·  2 consolas\nA abre lo elegido y Start, el menú rápido. Si mantienes Start, juegas sin pasar por la ficha. L1 y R1 cambian de sección. Select intercambia las dos pantallas.",
                "12 games  ·  2 consoles\nA opens the selected item and Start opens the quick menu. Hold Start to play without going through the game's page. L1 and R1 change section. Select swaps the two screens.")
            va("En RomM hay otra partida más nueva que la que conoce esta consola. Sustituye la partida de esta consola. Antes guarda una copia. Cierra el emulador para que no la pise al salir.",
                "RomM has another save, newer than the one this console knows. Replaces this console's save. A copy is made first. Close the emulator so it does not overwrite it on exit.")
            va("Viene de 192.168.1.20/juegos. Sigue aunque salgas de aquí.", "It comes from 192.168.1.20/juegos. It keeps going if you leave this page.")
            va("Ya hay otro con ese nombre en la cola. Viene de casa/juegos. Este se guardaría como Ico (2).iso.", "There is already another one with that name in the queue. It comes from casa/juegos. This one would be saved as Ico (2).iso.")
            va("Viene de RomM. En una carpeta no caben dos con el mismo nombre. Espera a que termine o quítalo, y vuelve a pedir este.", "It comes from RomM. A folder cannot hold two with the same name. Wait for it to finish or remove it, then ask for this one again.")
            va("¿Guardar también los 3 que se llaman igual?", "Save the 3 with the same name too?"); va("¿Guardar también este Ico.iso?", "Save this Ico.iso too?")
            va("No hay sitio para la copia de seguridad. La partida no se ha tocado.", "There is no space for the backup. The save has not been touched.")
            va("No se puede leer, así que no se puede recuperar. Bisel no la borra.", "It cannot be read, so it cannot be restored. Bisel does not delete it.")
            va("Último juego · Celeste", "Last game · Celeste"); va("Descargar · 48 MB", "Download · 48 MB")
            // Lo que no es de Bisel no se toca.
            listOf("Solo en casa", "Abrir la puerta de Mario", "Ico", "/storage/emulated/0/ROMs", "Un caballero recorre un castillo enorme de la mano de una niña que no habla su idioma, y juntos buscan la salida.").forEach { va(it, it) }
            va(Textos.tal("Español"), "Español")
            va("Celeste", "Celeste")
        } finally { Textos.poner(false); Textos.nombres = emptySet() }
        assertEquals("Ajustes", Textos.de("Ajustes"))
    }

    @Test
    fun elegirEnSteam() {
        fun elige(t: String, vararg l: String) = Steam.elegir(t, l.mapIndexed { i, x -> Steam.Encontrado(i, x) })?.titulo
        assertEquals(null, elige("Half-Life 2 Episode One", "Half-Life 2: Episode One Soundtrack", "Half-Life 2: VR Mod - Episode One"))
        assertEquals("CONTROL Resonant", elige("CONTROL Resonant", "CONTROL Resonant Demo", "CONTROL Resonant Digital Deluxe Upgrade", "CONTROL Resonant"))
        assertEquals("DEATH STRANDING 2: ON THE BEACH", elige("Death Stranding 2", "DEATH STRANDING 2: ON THE BEACH", "DEATH STRANDING 2: ON THE BEACH - Upgrade to Digital Deluxe Edition"))
        assertEquals("Juego: Un subtítulo largo de verdad", elige("Juego", "Juego: Un subtítulo largo de verdad"))
    }
}
