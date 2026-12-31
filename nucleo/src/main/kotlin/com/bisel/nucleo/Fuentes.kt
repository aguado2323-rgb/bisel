package com.bisel.nucleo

import kotlinx.serialization.json.JsonElement

/** Lo que se busca: el título y el nombre exacto del archivo, que algunos sitios reconocen mejor. */
data class Consulta(
    val titulo: String, val consola: Consola, val archivo: String = "", val tamano: Long = 0,
    /** Imágenes que interesan. Las demás no se piden si cuestan otra consulta. */
    val artes: Set<Arte> = setOf(Arte.PORTADA, Arte.FONDO),
    /** Su número en Steam, cuando se sabe: entonces no hay que adivinar nada por el título. */
    val steam: Int? = null
)

/** Un sitio del que sacar carátulas y datos. Las llamadas son de red: nunca desde el hilo principal. */
interface Fuente {
    val id: String

    /** Lo mejor que tenga para ese juego, o nulo si no lo reconoce. */
    fun datos(consulta: Consulta): Datos?

    /** Juegos que se parecen a lo que se busca, con su carátula. */
    fun opciones(consulta: Consulta): List<Datos> = listOfNotNull(datos(consulta))

    /** Imágenes de una clase para elegir a mano. */
    fun imagenes(consulta: Consulta, arte: Arte): List<Hallazgo> =
        opciones(consulta.copy(artes = setOf(arte))).mapNotNull { d -> d.de(arte)?.let { Hallazgo(it, nombre, d.titulo ?: "", datos = d.takeIf { arte == Arte.PORTADA }) } }.distinctBy { it.url }

    /** Lo mismo para una consola. */
    fun imagenesConsola(consola: Consola, arte: Arte): List<Hallazgo> = emptyList()

    /** Solo tiene texto: no se le piden imágenes. */
    val soloDatos: Boolean get() = false

    /** Tiene heros de verdad: arte ancho hecho para ir de fondo. Para eso se le pregunta antes que a nadie. */
    val heros: Boolean get() = false

    /** Dirección del manual en PDF, si lo tiene. */
    fun manual(consulta: Consulta): String? = null

    val nombre: String
}

/** Números con los que cada sitio llama a cada consola. */
internal object Claves {
    val screenscraper = mapOf(
        "switch" to 225, "ps3" to 59, "xbox360" to 33, "ps2" to 58, "psx" to 57, "psp" to 61, "vita" to 62, "3ds" to 17, "nds" to 15, "gba" to 12, "gbc" to 10, "gb" to 9,
        "wiiu" to 18, "wii" to 16, "gc" to 13, "n64" to 14, "snes" to 4, "nes" to 3, "dreamcast" to 23, "saturn" to 22, "megadrive" to 1, "mastersystem" to 2,
        "gamegear" to 21, "arcade" to 75, "pc" to 138, "android" to 63
    )
    val igdb = mapOf(
        "switch" to 130, "switch2" to 508, "ps3" to 9, "xbox360" to 12, "ps2" to 8, "psx" to 7, "psp" to 38, "vita" to 46, "3ds" to 37, "nds" to 20, "gba" to 24, "gbc" to 22, "gb" to 33,
        "wiiu" to 41, "wii" to 5, "gc" to 21, "n64" to 4, "snes" to 19, "nes" to 18, "dreamcast" to 23, "saturn" to 32, "megadrive" to 29, "mastersystem" to 64,
        "gamegear" to 35, "arcade" to 52, "pc" to 6, "android" to 34
    )
    val logros = mapOf(
        "ps2" to 21, "psx" to 12, "psp" to 41, "nds" to 18, "gba" to 5, "gbc" to 6, "gb" to 4, "wii" to 19, "gc" to 16, "n64" to 2, "snes" to 3, "nes" to 7,
        "dreamcast" to 40, "saturn" to 39, "megadrive" to 1, "mastersystem" to 11, "gamegear" to 15, "arcade" to 27
    )
}

/** SteamGridDB: carátulas, fondos, logos e iconos. Pide una clave gratuita. */
class SteamGridDb(private val clave: String, private val base: String = "https://www.steamgriddb.com/api/v2") : Fuente {
    override val id = "steamgriddb"
    override val nombre = "SteamGridDB"
    override val heros = true

    private fun pedir(ruta: String): JsonElement? = Red.exigir("$base/$ruta", cabeceras = mapOf("Authorization" to "Bearer $clave")).json.en("data")

    private fun buscar(titulo: String): List<Pair<Int, String>> =
        pedir("search/autocomplete/" + Red.codificar(titulo)).lista.mapNotNull { g -> (g.entero("id") ?: return@mapNotNull null) to (g.texto("name") ?: "") }

    /** Los animados se descartan: pesan mucho y no se verían moverse. */
    private fun ruta(arte: Arte, juego: Int) = when (arte) {
        Arte.PORTADA -> "grids/game/$juego?dimensions=600x900,660x930,342x482&"
        Arte.FONDO -> "heroes/game/$juego?"
        Arte.LOGO -> "logos/game/$juego?mimes=image/png,image/webp&"
        Arte.ICONO -> "icons/game/$juego?mimes=image/png&"
    } + "types=static&nsfw=false&humor=false"

    internal fun leer(arte: List<JsonElement>, titulo: String): List<Hallazgo> = arte.mapNotNull { g ->
        Hallazgo(g.texto("url") ?: return@mapNotNull null, nombre, titulo, g.texto("thumb"), g.en("author").texto("name") ?: "")
    }

    private fun lista(arte: Arte, juego: Int, titulo: String) = leer(pedir(ruta(arte, juego)).lista, titulo)

    override fun datos(consulta: Consulta): Datos? {
        val (juego, titulo) = Buscar.mejor(consulta.titulo, buscar(consulta.titulo)) { it.second } ?: return null
        return consulta.artes.fold(Datos(titulo = titulo, fuente = id)) { d, arte -> d.poner(arte, lista(arte, juego, titulo).firstOrNull()?.url) }.takeIf { d -> Arte.entries.any { d.de(it) != null } }
    }

    override fun opciones(consulta: Consulta): List<Datos> = imagenes(consulta, Arte.PORTADA).map { Datos(titulo = it.titulo, portada = it.url, fuente = id) }

    override fun imagenes(consulta: Consulta, arte: Arte): List<Hallazgo> = buscar(consulta.titulo).take(3).flatMapIndexed { i, (juego, titulo) -> lista(arte, juego, titulo).take(if (i == 0) 48 else 12) }

    /** Las consolas también tienen ficha en SteamGridDB, como si fueran un programa. */
    override fun imagenesConsola(consola: Consola, arte: Arte): List<Hallazgo> =
        listOf(consola.nombre, consola.nombre + " console", consola.corto).distinct().flatMap { t -> buscar(t).filter { (_, n) -> Buscar.parecido(n, consola.nombre) >= .55 || Buscar.clave(n) == Buscar.clave(consola.corto) } }
            .distinctBy { it.first }.sortedByDescending { Buscar.parecido(it.second, consola.nombre) }.take(5).flatMap { (juego, titulo) -> lista(arte, juego, titulo).take(18) }
}

/** IGDB: fichas completas. Se entra con una aplicación gratuita de Twitch. */
class Igdb(private val cliente: String, private val secreto: String) : Fuente {
    override val id = "igdb"
    override val nombre = "IGDB"
    private var llave: String? = null

    private fun entrar(): String = Red.exigir(
        "https://id.twitch.tv/oauth2/token", "POST",
        cuerpo = Red.consulta("client_id" to cliente, "client_secret" to secreto, "grant_type" to "client_credentials").toByteArray(), tipo = "application/x-www-form-urlencoded"
    ).json.texto("access_token") ?: throw FalloRed("Twitch no ha dado acceso a IGDB")

    private fun buscar(consulta: Consulta): List<JsonElement> {
        val filtro = Claves.igdb[consulta.consola.id]?.let { " where platforms = ($it);" } ?: ""
        val texto = consulta.titulo.replace("\\", " ").replace("\"", " ")
        return pedir(
            "games", "search \"$texto\"; fields id,name,summary,first_release_date,total_rating,cover.image_id,screenshots.image_id,artworks.image_id,genres.name," +
                "involved_companies.developer,involved_companies.publisher,involved_companies.company.name,franchises.name,collections.name,game_modes.slug;$filtro limit 12;"
        )
    }

    private fun pedir(ruta: String, cuerpo: String): List<JsonElement> {
        repeat(2) { vuelta ->
            val l = llave ?: entrar().also { llave = it }
            val r = Red.pedir("https://api.igdb.com/v4/$ruta", "POST", mapOf("Client-ID" to cliente, "Authorization" to "Bearer $l"), cuerpo.toByteArray(), "text/plain")
            if (r.codigo == 401 && vuelta == 0) llave = null else if (!r.correcta) throw FalloRed(Red.explicar(r.codigo), r.codigo) else return r.json.lista
        }
        return emptyList()
    }

    private fun leer(g: JsonElement): Datos {
        fun imagen(clave: String, tamano: String) = (g.en(clave).lista.firstOrNull() ?: g.en(clave)).texto("image_id")?.let { "https://images.igdb.com/igdb/image/upload/$tamano/$it.jpg" }
        return Datos(
            titulo = g.texto("name"), portada = imagen("cover", "t_cover_big_2x"), fondo = imagen("artworks", "t_1080p"), captura = imagen("screenshots", "t_1080p"),
            resumen = g.texto("summary"), ano = g.largo("first_release_date")?.let { Romm.ano(it) }, generos = g.en("genres").lista.mapNotNull { it.texto("name") }.take(3),
            empresa = g.en("involved_companies").lista.firstOrNull { it.si("developer") }.en("company").texto("name"), nota = g.decimal("total_rating")?.toInt(), fuente = id,
            editora = g.en("involved_companies").lista.firstOrNull { it.si("publisher") }.en("company").texto("name"),
            saga = (g.en("franchises").lista + g.en("collections").lista).firstNotNullOfOrNull { it.texto("name") },
            jugadores = g.en("game_modes").lista.mapNotNull { it.texto("slug") }.let { m -> if (m.isEmpty()) null else if (m.any { it != "single-player" }) "1 o más" else "1" },
            salida = g.largo("first_release_date")?.let { Romm.dia(it) }
        )
    }

    override fun datos(consulta: Consulta): Datos? = Buscar.mejor(consulta.titulo, buscar(consulta).map { it to leer(it) }) { it.second.titulo ?: "" }?.let { (g, d) ->
        // Lo que dura va aparte. Si no contesta, la ficha vale igual.
        val t = g.largo("id")?.let { n -> runCatching { pedir("game_time_to_beats", "fields hastily,normally,completely; where game_id = $n;").firstOrNull() }.getOrNull() }
        if (t == null) d else conDuracion(d, t)
    }

    internal fun conDuracion(d: Datos, t: JsonElement): Datos =
        d.copy(dura = Romm.minutos(t.largo("hastily")), duraExtras = Romm.minutos(t.largo("normally")), duraTodo = Romm.minutos(t.largo("completely"))).let { if (it.conDuracion) it.copy(duraDe = nombre) else it }

    override fun opciones(consulta: Consulta): List<Datos> = buscar(consulta).map(::leer).filter { it.portada != null }

    override fun imagenes(consulta: Consulta, arte: Arte): List<Hallazgo> = when (arte) {
        Arte.PORTADA -> super.imagenes(consulta, arte)
        // De un juego hay varias ilustraciones y capturas: se enseñan todas.
        Arte.FONDO -> buscar(consulta).take(3).flatMap { g -> listOf("artworks" to nombre, "screenshots" to nombre + CAPTURA).flatMap { (k, n) -> g.en(k).lista.mapNotNull { it.texto("image_id") }.map { it to n } }.take(12).map { (it, n) -> Hallazgo(imagen(it, "t_1080p"), n, g.texto("name") ?: "", imagen(it, "t_screenshot_med")) } }
        else -> emptyList()
    }

    private fun imagen(id: String, tamano: String, ext: String = "jpg") = "https://images.igdb.com/igdb/image/upload/$tamano/$id.$ext"

    override fun imagenesConsola(consola: Consola, arte: Arte): List<Hallazgo> {
        val n = Claves.igdb[consola.id]?.takeIf { arte == Arte.LOGO } ?: return emptyList()
        return logos(pedir("platforms", "fields name,platform_logo.image_id,versions.name,versions.platform_logo.image_id; where id = $n;"))
    }

    /** El de la consola y los de cada modelo que ha tenido. */
    internal fun logos(r: List<JsonElement>): List<Hallazgo> = r.flatMap { p -> listOf(p) + p.en("versions").lista }
        .mapNotNull { v -> v.en("platform_logo").texto("image_id")?.let { Hallazgo(imagen(it, "t_720p", "png"), nombre, v.texto("name") ?: "", imagen(it, "t_logo_med", "png")) } }.distinctBy { it.url }
}

/**
 * ScreenScraper: la ficha más completa y en español. Además de la cuenta de cada usuario exige una
 * clave de desarrollador, que se pide en su foro.
 */
class ScreenScraper(private val desarrollador: String, private val claveDesarrollador: String, private val usuario: String, private val clave: String) : Fuente {
    override val id = "screenscraper"
    override val nombre = "ScreenScraper"
    private val regiones get() = Gustos.screenscraper

    private fun pedir(ruta: String, vararg datos: Pair<String, Any?>): JsonElement? {
        val r = Red.pedir(
            "https://api.screenscraper.fr/api2/$ruta?" + Red.consulta(
                "devid" to desarrollador, "devpassword" to claveDesarrollador, "softname" to "bisel", "output" to "json", "ssid" to usuario, "sspassword" to clave, *datos
            ), espera = 40_000
        )
        // Contesta 200 también cuando la cuenta está mal, y lo dice en el texto.
        if (r.texto.contains("Erreur de login", true)) throw FalloRed("ScreenScraper no acepta la cuenta", 401)
        if (r.codigo == 404) return null
        if (r.codigo in setOf(429, 430, 431)) throw FalloRed("Has gastado las consultas de hoy en ScreenScraper", 429)
        if (!r.correcta) throw FalloRed(Red.explicar(r.codigo), r.codigo)
        return r.json.en("response")
    }

    private fun porRegion(lista: List<JsonElement>, clave: String) = lista.minByOrNull { x -> regiones.indexOf(x.texto("region")).let { if (it < 0) 99 else it } }.texto(clave)

    internal fun leer(j: JsonElement?): Datos? {
        if (j.objeto == null) return null
        fun medio(vararg tipos: String) = tipos.firstNotNullOfOrNull { t -> j.en("medias").lista.filter { it.texto("type") == t }.takeIf { it.isNotEmpty() }?.let { porRegion(it, "url") } }
        val sinopsis = j.en("synopsis").lista
        return Datos(
            titulo = porRegion(j.en("noms").lista, "text"), portada = medio("box-2D"), fondo = medio("fanart"), captura = medio("ss", "sstitle"),
            resumen = enIdioma(sinopsis),
            ano = porRegion(j.en("dates").lista, "text")?.take(4)?.toIntOrNull(), empresa = j.en("developpeur").texto("text"),
            generos = j.en("genres").lista.mapNotNull { g -> enIdioma(g.en("noms").lista) }.take(3),
            nota = j.en("note").texto("text")?.toDoubleOrNull()?.let { (it * 5).toInt() }, fuente = id, logo = medio("wheel-hd", "wheel"),
            editora = j.en("editeur").texto("text"), jugadores = j.en("joueurs").texto("text")?.takeIf { it.any(Char::isDigit) },
            saga = j.en("familles").lista.firstNotNullOfOrNull { enIdioma(it.en("noms").lista) },
            edad = Romm.edad(j.en("classifications").lista.mapNotNull { c -> c.texto("text")?.let { "${c.texto("type") ?: ""} $it".trim() } }),
            salida = porRegion(j.en("dates").lista, "text")?.takeIf { it.length == 10 }
        )
    }

    private fun enIdioma(l: List<JsonElement>): String? = (l.firstOrNull { it.texto("langue") == Gustos.idioma.codigo } ?: l.firstOrNull { it.texto("langue") == "en" } ?: l.firstOrNull()).texto("text")

    private val tipos = mapOf(
        Arte.PORTADA to listOf("box-2D", "box-3D", "support-2D", "mixrbv2", "mixrbv1"), Arte.FONDO to listOf("fanart", "ss", "sstitle"),
        Arte.LOGO to listOf("wheel-hd", "wheel", "wheel-carbon", "wheel-steel", "screenmarquee"), Arte.ICONO to listOf("support-2D", "support-texture")
    )

    internal fun medios(j: JsonElement?, arte: Arte): List<Hallazgo> {
        val titulo = porRegion(j.en("noms").lista, "text") ?: ""
        return tipos.getValue(arte).flatMap { t -> j.en("medias").lista.filter { it.texto("type") == t }.sortedBy { x -> regiones.indexOf(x.texto("region")).let { if (it < 0) 99 else it } }.take(3) }
            .mapNotNull { m -> m.texto("url")?.let { Hallazgo(it, if (m.texto("type") in listOf("ss", "sstitle")) nombre + CAPTURA else nombre, titulo, credito = m.texto("region")?.uppercase() ?: "", datos = if (arte == Arte.PORTADA) leer(j)?.copy(portada = it) else null) } }.distinctBy { it.url }
    }

    override fun imagenes(consulta: Consulta, arte: Arte): List<Hallazgo> =
        pedir("jeuRecherche.php", "systemeid" to Claves.screenscraper[consulta.consola.id], "recherche" to consulta.titulo).en("jeux").lista.take(6).flatMap { medios(it, arte) }

    override fun imagenesConsola(consola: Consola, arte: Arte): List<Hallazgo> {
        val n = Claves.screenscraper[consola.id] ?: return emptyList()
        return deSistema(pedir("systemesListe.php").en("systemes").lista.firstOrNull { it.entero("id") == n }, arte)
    }

    /** Las imágenes de sistemas se reconocen por el nombre de su tipo: hay fotos, dibujos, logos y fondos. */
    internal fun deSistema(s: JsonElement?, arte: Arte): List<Hallazgo> = s.en("medias").lista.mapNotNull { m ->
        val t = m.texto("type")?.lowercase() ?: return@mapNotNull null
        val suyo = when {
            "video" in t || "bezel" in t || m.texto("format")?.lowercase() in listOf("mp4", "svg", "pdf") -> null
            "wheel" in t || "logo" in t -> Arte.LOGO
            "icon" in t -> Arte.ICONO
            "background" in t || "fanart" in t || "fond" in t -> Arte.FONDO
            "photo" in t || "illustration" in t || "controller" in t || "boitier" in t -> Arte.PORTADA
            else -> null
        }
        if (suyo != arte) null else m.texto("url")?.let { Hallazgo(it, nombre, m.texto("type") ?: "") }
    }

    override fun datos(consulta: Consulta): Datos? {
        val sistema = Claves.screenscraper[consulta.consola.id] ?: return null
        val porArchivo = consulta.archivo.takeIf { it.isNotEmpty() }?.let { leer(pedir("jeuInfos.php", "systemeid" to sistema, "romnom" to it, "romtaille" to consulta.tamano.takeIf { t -> t > 0 }).en("jeu")) }
        return porArchivo ?: Buscar.mejor(consulta.titulo, opciones(consulta)) { it.titulo ?: "" }
    }

    /** Aparte de la ficha: su dirección lleva las claves de la cuenta y no debe guardarse. */
    override fun manual(consulta: Consulta): String? {
        val sistema = Claves.screenscraper[consulta.consola.id] ?: return null
        val j = consulta.archivo.takeIf { it.isNotEmpty() }?.let { pedir("jeuInfos.php", "systemeid" to sistema, "romnom" to it, "romtaille" to consulta.tamano.takeIf { t -> t > 0 }).en("jeu") }?.takeIf { it.objeto != null }
            ?: Buscar.mejor(consulta.titulo, pedir("jeuRecherche.php", "systemeid" to sistema, "recherche" to consulta.titulo).en("jeux").lista) { porRegion(it.en("noms").lista, "text") ?: "" }
        return manual(j)
    }

    internal fun manual(j: JsonElement?): String? = porRegion(j.en("medias").lista.filter { it.texto("type") == "manuel" }, "url")

    override fun opciones(consulta: Consulta): List<Datos> = pedir("jeuRecherche.php", "systemeid" to Claves.screenscraper[consulta.consola.id], "recherche" to consulta.titulo)
        .en("jeux").lista.mapNotNull(::leer).filter { !it.vacio }
}

/** Miniaturas de Libretro: sin cuenta. Los nombres siguen los catálogos de No-Intro y Redump. */
class Libretro(private val lista: (String, () -> List<String>) -> List<String> = { _, leer -> leer() }) : Fuente {
    override val id = "libretro"
    override val nombre = "Libretro"

    private fun nombres(sistema: String, tipo: String): List<String> = lista("$sistema/$tipo") {
        val r = Red.pedir("https://api.github.com/repos/libretro-thumbnails/${repositorio(sistema)}/git/trees/HEAD:$tipo", cabeceras = Actualizar.cabeceras("https://api.github.com/"), espera = 60_000)
        when {
            r.codigo == 404 -> emptyList()
            r.cabecera("x-ratelimit-remaining") == "0" && !r.correcta -> throw FalloRed("GitHub no admite más consultas durante una hora", 429)
            !r.correcta -> throw FalloRed(Red.explicar(r.codigo), r.codigo)
            else -> extraer(r.json)
        }
    }

    /** Los enlaces simbólicos (modo 120000) no son imágenes. */
    internal fun extraer(j: JsonElement): List<String> = j.en("tree").lista.filter { it.texto("mode")?.startsWith("100") == true }.mapNotNull { it.texto("path") }.filter { it.endsWith(".png", true) || it.endsWith(".jpg", true) }

    private fun url(sistema: String, tipo: String, nombre: String) = direccion(sistema, tipo, nombre)

    /** Todas las ediciones del título, primero la de la región preferida y, a igualdad, la que se llama como el archivo. */
    internal fun elegir(consulta: Consulta, nombres: List<String>): List<String> {
        val exacto = consulta.archivo.replace(Regex("""[&*/:`<>?\\|"]"""), "_")
        val titulos = nombres.groupBy { Escaner.titulo(it.substringBeforeLast('.')) }
        val suyo = nombres.firstOrNull { it.substringBeforeLast('.') == exacto }
        val mejor = suyo?.let { Escaner.titulo(it.substringBeforeLast('.')) } ?: Buscar.mejor(consulta.titulo, titulos.keys.toList(), .8) { it } ?: return emptyList()
        // A igual región, el nombre más corto es la edición normal; los largos son promociones y variantes.
        return titulos.getValue(mejor).sortedWith(compareBy({ n ->
            Gustos.puesto(n) + (if (Regex("beta|demo|proto|sample", RegexOption.IGNORE_CASE).containsMatchIn(n)) 50 else 0)
        }, { if (it == suyo) 0 else 1 }, { it.length }))
    }

    override fun datos(consulta: Consulta): Datos? = opciones(consulta).firstOrNull()

    override fun opciones(consulta: Consulta): List<Datos> {
        val sistema = consulta.consola.libretro ?: return emptyList()
        val portadas = elegir(consulta, nombres(sistema, "Named_Boxarts"))
        // Libretro no tiene arte ancho, solo capturas.
        val captura = if (Arte.FONDO in consulta.artes) elegir(consulta, nombres(sistema, "Named_Snaps")).firstOrNull()?.let { url(sistema, "Named_Snaps", it) } else null
        val logo = if (Arte.LOGO in consulta.artes) elegir(consulta, nombres(sistema, "Named_Logos")).firstOrNull()?.let { url(sistema, "Named_Logos", it) } else null
        return portadas.take(6).map { Datos(titulo = Escaner.titulo(it.substringBeforeLast('.')), portada = url(sistema, "Named_Boxarts", it), captura = captura, fuente = id, logo = logo) }
            .ifEmpty { if (captura == null && logo == null) emptyList() else listOf(Datos(titulo = consulta.titulo, captura = captura, fuente = id, logo = logo)) }
    }

    override fun imagenes(consulta: Consulta, arte: Arte): List<Hallazgo> {
        val sistema = consulta.consola.libretro ?: return emptyList()
        val tipos = when (arte) { Arte.PORTADA -> listOf("Named_Boxarts"); Arte.FONDO -> listOf("Named_Snaps", "Named_Titles"); Arte.LOGO -> listOf("Named_Logos"); Arte.ICONO -> return emptyList() }
        return tipos.flatMap { t -> elegir(consulta, nombres(sistema, t)).take(8).map { n -> Hallazgo(url(sistema, t, n), if (arte == Arte.FONDO) nombre + CAPTURA else nombre, n.substringBeforeLast('.'), datos = if (arte == Arte.PORTADA) Datos(titulo = Escaner.titulo(n.substringBeforeLast('.')), portada = url(sistema, t, n), fuente = id) else null) } }
    }

    override fun imagenesConsola(consola: Consola, arte: Arte): List<Hallazgo> = if (arte == Arte.PORTADA || arte == Arte.ICONO) DibujosLibretro.todos(consola) else emptyList()

    companion object {
        private fun repositorio(sistema: String) = sistema.replace(' ', '_')

        fun direccion(sistema: String, tipo: String, nombre: String) = "https://raw.githubusercontent.com/libretro-thumbnails/${repositorio(sistema)}/HEAD/$tipo/${Red.codificar(nombre)}"
    }
}

/** Tienda de Steam: sin cuenta. Solo para juegos de PC. */
object Steam : Fuente {
    override val id = "steam"
    override val nombre = "Steam"
    override val heros = true
    private const val IMAGENES = "https://shared.steamstatic.com/store_item_assets/steam/apps"

    private val steam = mapOf(Idioma.ESPANOL to "spanish", Idioma.INGLES to "english", Idioma.FRANCES to "french", Idioma.ALEMAN to "german", Idioma.ITALIANO to "italian", Idioma.PORTUGUES to "portuguese")

    data class Encontrado(val app: Int, val titulo: String)

    /** Lo que sale en la tienda junto a un juego y no es el juego. */
    private val noEsJuego = Regex("""\b(soundtrack|ost|artbook|art book|demo|playtest|upgrade|dlc|season pass|expansion pass|membership|bundle|wallpapers?|mod|(welcome|weapons?|skins?|costumes?|customization|cosmetics?|content|starter) pack|pack)\b""", RegexOption.IGNORE_CASE)
    private val edicion = Regex("""[\s:,-]+(the )?(complete|definitive|deluxe|ultimate|gold|enhanced|special|legendary|anniversary|game of the year|goty|premium|standard|digital deluxe)( edition)?$|\s*[(\[].*[)\]]\s*$""", RegexOption.IGNORE_CASE)

    /** Ya no se venden sueltos y la tienda no los encuentra, pero sus imágenes siguen ahí. */
    private val retirados = mapOf("half life 2 episode one" to 380, "half life 2 episode two" to 420, "half life 2 lost coast" to 340)

    /** El juego de Steam que se llama así, sin confundirlo con su banda sonora o su demo. */
    internal fun elegir(titulo: String, l: List<Encontrado>): Encontrado? {
        val juegos = l.filter { noEsJuego.find(it.titulo)?.let { m -> m.value.lowercase() in titulo.lowercase() } != false }
        return Buscar.mejor(titulo, juegos) { it.titulo }
            // "Juego" por "Juego: el subtítulo", si solo hay uno.
            ?: juegos.filter { ':' in it.titulo && Buscar.clave(it.titulo.substringBefore(':')) == Buscar.clave(titulo) }.singleOrNull()
    }

    fun encontrar(titulo: String): Encontrado? {
        retirados[Buscar.palabras(titulo).joinToString(" ")]?.let { return Encontrado(it, titulo) }
        elegir(titulo, buscar(titulo))?.let { return it }
        val corto = titulo.replace(edicion, "").trim()
        return if (corto.length < 3 || corto == titulo.trim()) null else elegir(corto, buscar(corto))
    }

    fun buscar(titulo: String): List<Encontrado> = Red.exigir("https://store.steampowered.com/api/storesearch/?" + Red.consulta("term" to titulo, "l" to "spanish", "cc" to "ES"))
        .json.en("items").lista.mapNotNull { Encontrado(it.entero("id") ?: return@mapNotNull null, it.texto("name") ?: return@mapNotNull null) }

    /** Dónde están las imágenes de un juego. Las de los juegos nuevos llevan una clave en la dirección y no se pueden adivinar. */
    data class Imagenes(val portada: String?, val fondo: String?, val logo: String?)

    fun imagenes(apps: List<Int>): Map<Int, Imagenes> = apps.distinct().chunked(40).fold(emptyMap()) { todas, unas -> todas + leerImagenes(
        Red.exigir("https://api.steampowered.com/IStoreBrowseService/GetItems/v1/?" + Red.consulta("input_json" to
            """{"ids":[${unas.joinToString(",") { "{\"appid\":$it}" }}],"context":{"language":"${steam[Gustos.idioma] ?: "english"}","country_code":"ES"},"data_request":{"include_assets":true}}""")).json) }

    internal fun leerImagenes(j: JsonElement): Map<Int, Imagenes> = j.en("response").en("store_items").lista.mapNotNull { x ->
        val app = x.entero("appid") ?: x.entero("id") ?: return@mapNotNull null
        val a = x.en("assets")
        val base = a.texto("asset_url_format") ?: return@mapNotNull null
        fun de(vararg que: String) = que.firstNotNullOfOrNull { a.texto(it)?.takeIf(String::isNotBlank) }?.let { "https://shared.steamstatic.com/store_item_assets/" + base.replace("\${FILENAME}", it) }
        app to Imagenes(de("library_capsule_2x", "library_capsule"), de("library_hero_2x", "library_hero"), de("library_logo_2x", "library_logo", "logo_2x", "logo"))
    }.toMap()

    private fun imagenesDe(app: Int): Imagenes {
        val i = runCatching { imagenes(listOf(app))[app] }.getOrNull() ?: return Imagenes(portada(app), fondo(app), logo(app))
        // Lo que no dice, en el sitio de siempre, si está: una dirección muerta impediría buscarlo en otra parte.
        fun si(u: String) = u.takeIf { runCatching { Red.pedir(it, "HEAD").correcta }.getOrDefault(false) }
        return Imagenes(i.portada ?: si(portada(app)), i.fondo ?: si(fondo(app)), i.logo ?: si(logo(app)))
    }

    fun portada(app: Int) = "$IMAGENES/$app/library_600x900.jpg"
    fun fondo(app: Int) = "$IMAGENES/$app/library_hero.jpg"
    fun logo(app: Int) = "$IMAGENES/$app/logo.png"

    /** El hero de un juego de consola que también está en Steam. El título tiene que ser el mismo: a Steam no se le puede decir la consola. */
    fun hero(titulo: String): String? = Buscar.mejor(titulo, buscar(titulo), .95) { it.titulo }?.let { imagenesDe(it.app).fondo }

    fun ficha(app: Int): Datos {
        val base = imagenesDe(app).let { Datos(portada = it.portada, fondo = it.fondo, fuente = id, logo = it.logo) }
        val d = runCatching { Red.exigir("https://store.steampowered.com/api/appdetails?appids=$app&l=${steam[Gustos.idioma]}").json.en(app.toString()).en("data") }.getOrNull() ?: return base
        return base.copy(
            titulo = d.texto("name"), resumen = d.texto("short_description")?.let(::sinHtml), generos = d.en("genres").lista.mapNotNull { it.texto("description") }.take(3),
            empresa = d.textos("developers").firstOrNull(), editora = d.textos("publishers").firstOrNull(), nota = d.en("metacritic").entero("score"),
            edad = d.entero("required_age")?.takeIf { it > 0 }?.let { "$it años" }, jugadores = d.en("categories").lista.mapNotNull { it.entero("id") }.let { c -> if (c.isEmpty()) null else if (c.any { it in listOf(1, 9, 24, 27, 36, 38, 39) }) "1 o más" else "1" }, ano = d.en("release_date").texto("date")?.let { Regex("""\d{4}""").find(it)?.value?.toInt() }
        )
    }

    internal fun sinHtml(t: String) = t.replace(Regex("<[^>]+>"), "").replace("&quot;", "\"").replace("&amp;", "&").replace("&#39;", "'").replace("&nbsp;", " ").trim()

    override fun datos(consulta: Consulta): Datos? = if (consulta.steam != null) ficha(consulta.steam) else if (consulta.consola.id != "pc") null else encontrar(consulta.titulo)?.let { ficha(it.app) }

    override fun opciones(consulta: Consulta): List<Datos> = if (consulta.consola.id != "pc") emptyList() else buscar(consulta.titulo).take(8).let { l ->
        val suyas = runCatching { imagenes(l.map { it.app }) }.getOrDefault(emptyMap())
        l.map { x -> (suyas[x.app] ?: Imagenes(portada(x.app), fondo(x.app), logo(x.app))).let { Datos(titulo = x.titulo, portada = it.portada, fondo = it.fondo ?: fondo(x.app), fuente = id, logo = it.logo ?: logo(x.app)) } }
    }
}

data class Logro(val id: Int, val titulo: String, val descripcion: String, val puntos: Int, val insignia: String, /** Marca de tiempo, o cero si está pendiente. */ val conseguido: Long, val dificil: Boolean)

data class Progreso(val juego: Int, val titulo: String, val logros: List<Logro>) {
    val conseguidos get() = logros.count { it.conseguido > 0 }
    val puntos get() = logros.filter { it.conseguido > 0 }.sumOf { it.puntos }
    val puntosTotales get() = logros.sumOf { it.puntos }
}

/** RetroAchievements con la clave web de cada usuario. */
class RetroLogros(private val usuario: String, private val clave: String, private val base: String = "https://retroachievements.org/API") {
    private fun pedir(ruta: String, vararg datos: Pair<String, Any?>): JsonElement = Red.exigir("$base/$ruta?" + Red.consulta("y" to clave, *datos), espera = 40_000).json

    /** Comprueba usuario y clave. Devuelve los puntos. */
    fun comprobar(): Int = pedir("API_GetUserProfile.php", "u" to usuario).let { it.entero("TotalPoints") ?: throw FalloRed("RetroAchievements no reconoce ese usuario", 404) }

    data class Entrada(val id: Int, val titulo: String, val huellas: List<String>)

    /** Todos los juegos con logros de una consola. Es una lista larga: conviene guardarla. */
    fun lista(consola: Consola): List<Entrada> {
        val n = Claves.logros[consola.id] ?: return emptyList()
        return pedir("API_GetGameList.php", "i" to n, "h" to 1, "f" to 1).lista.mapNotNull { Entrada(it.entero("ID") ?: return@mapNotNull null, it.texto("Title") ?: "", it.textos("Hashes")) }
    }

    fun progreso(juego: Int): Progreso {
        val r = pedir("API_GetGameInfoAndUserProgress.php", "g" to juego, "u" to usuario)
        val logros = r.en("Achievements").objeto?.values.orEmpty().map { a ->
            Logro(
                a.entero("ID") ?: 0, a.texto("Title") ?: "", a.texto("Description") ?: "", a.entero("Points") ?: 0,
                "https://media.retroachievements.org/Badge/${a.texto("BadgeName") ?: "00000"}.png",
                marca(a.texto("DateEarnedHardcore") ?: a.texto("DateEarned")), a.texto("DateEarnedHardcore") != null
            )
        }
        return Progreso(juego, r.texto("Title") ?: "", logros.sortedWith(compareBy({ if (it.conseguido > 0) 1 else 0 }, { -it.conseguido })))
    }

    private fun marca(t: String?): Long = Romm.fecha(t)

    /** El icono con el que el sitio representa el juego, y sus capturas. */
    fun imagenes(juego: Int, arte: Arte): List<Hallazgo> = leerImagenes(pedir("API_GetGame.php", "i" to juego), arte)

    internal fun leerImagenes(g: JsonElement, arte: Arte): List<Hallazgo> = when (arte) {
        Arte.PORTADA -> listOf("ImageBoxArt"); Arte.FONDO -> listOf("ImageIngame", "ImageTitle"); Arte.ICONO -> listOf("ImageIcon", "GameIcon"); Arte.LOGO -> emptyList()
    }.mapNotNull { g.texto(it) }.filterNot { "/000001." in it || "/000002." in it }.distinct().map { Hallazgo("https://media.retroachievements.org$it", if (arte == Arte.FONDO) "RetroAchievements$CAPTURA" else "RetroAchievements", g.texto("Title") ?: g.texto("GameTitle") ?: "") }

    companion object {
        fun admite(consola: String) = consola in Claves.logros

        /** Consolas cuya huella es el MD5 del archivo entero: ahí la coincidencia es exacta. */
        val porArchivo = setOf("gb", "gbc", "gba", "megadrive", "mastersystem", "gamegear")

        fun emparejar(titulo: String, huella: String?, lista: List<Entrada>): Int? =
            huella?.let { h -> lista.firstOrNull { e -> e.huellas.any { it.equals(h, true) } }?.id }
                ?: Buscar.mejor(titulo, lista.filterNot { it.titulo.startsWith("~") }.flatMap { e -> e.titulo.split(" | ").map { it to e.id } }, .85) { it.first }?.second
    }
}
