package com.bisel.nucleo

import kotlinx.serialization.json.JsonElement

/** Lo que se busca: el título y el nombre exacto del archivo, que algunos sitios reconocen mejor. */
data class Consulta(val titulo: String, val consola: Consola, val archivo: String = "", val tamano: Long = 0)

/** Un sitio del que sacar carátulas y datos. Las llamadas son de red: nunca desde el hilo principal. */
interface Fuente {
    val id: String

    /** Lo mejor que tenga para ese juego, o nulo si no lo reconoce. */
    fun datos(consulta: Consulta): Datos?

    /** Opciones para elegir a mano. */
    fun opciones(consulta: Consulta): List<Datos> = listOfNotNull(datos(consulta))
}

/** Números con los que cada sitio llama a cada consola. */
internal object Claves {
    val screenscraper = mapOf(
        "switch" to 225, "ps3" to 59, "ps2" to 58, "psx" to 57, "psp" to 61, "vita" to 62, "3ds" to 17, "nds" to 15, "gba" to 12, "gbc" to 10, "gb" to 9,
        "wiiu" to 18, "wii" to 16, "gc" to 13, "n64" to 14, "snes" to 4, "nes" to 3, "dreamcast" to 23, "saturn" to 22, "megadrive" to 1, "mastersystem" to 2,
        "gamegear" to 21, "arcade" to 75, "pc" to 138
    )
    val igdb = mapOf(
        "switch" to 130, "ps3" to 9, "ps2" to 8, "psx" to 7, "psp" to 38, "vita" to 46, "3ds" to 37, "nds" to 20, "gba" to 24, "gbc" to 22, "gb" to 33,
        "wiiu" to 41, "wii" to 5, "gc" to 21, "n64" to 4, "snes" to 19, "nes" to 18, "dreamcast" to 23, "saturn" to 32, "megadrive" to 29, "mastersystem" to 64,
        "gamegear" to 35, "arcade" to 52, "pc" to 6
    )
    val logros = mapOf(
        "ps2" to 21, "psx" to 12, "psp" to 41, "nds" to 18, "gba" to 5, "gbc" to 6, "gb" to 4, "wii" to 19, "gc" to 16, "n64" to 2, "snes" to 3, "nes" to 7,
        "dreamcast" to 40, "saturn" to 39, "megadrive" to 1, "mastersystem" to 11, "gamegear" to 15, "arcade" to 27
    )
}

/** SteamGridDB: carátulas verticales y fondos anchos. Pide una clave gratuita. */
class SteamGridDb(private val clave: String, private val base: String = "https://www.steamgriddb.com/api/v2") : Fuente {
    override val id = "steamgriddb"

    private fun pedir(ruta: String): JsonElement? = Red.exigir("$base/$ruta", cabeceras = mapOf("Authorization" to "Bearer $clave")).json.en("data")

    private fun buscar(titulo: String): List<Pair<Int, String>> =
        pedir("search/autocomplete/" + Red.codificar(titulo)).lista.mapNotNull { g -> (g.entero("id") ?: return@mapNotNull null) to (g.texto("name") ?: "") }

    private fun portadas(juego: Int) = pedir("grids/game/$juego?dimensions=600x900,660x930,342x482&types=static&nsfw=false&humor=false").lista.mapNotNull { it.texto("url") }

    private fun fondos(juego: Int) = pedir("heroes/game/$juego?types=static&nsfw=false&humor=false").lista.mapNotNull { it.texto("url") }

    override fun datos(consulta: Consulta): Datos? {
        val (juego, nombre) = Buscar.mejor(consulta.titulo, buscar(consulta.titulo)) { it.second } ?: return null
        return Datos(titulo = nombre, portada = portadas(juego).firstOrNull(), fondo = fondos(juego).firstOrNull(), fuente = id).takeUnless { it.vacio }
    }

    override fun opciones(consulta: Consulta): List<Datos> = buscar(consulta.titulo).take(2).flatMap { (juego, nombre) ->
        val fondo = fondos(juego).firstOrNull()
        portadas(juego).take(6).map { Datos(titulo = nombre, portada = it, fondo = fondo, fuente = id) }
    }
}

/** IGDB: fichas completas. Se entra con una aplicación gratuita de Twitch. */
class Igdb(private val cliente: String, private val secreto: String) : Fuente {
    override val id = "igdb"
    private var llave: String? = null

    private fun entrar(): String = Red.exigir(
        "https://id.twitch.tv/oauth2/token", "POST",
        cuerpo = Red.consulta("client_id" to cliente, "client_secret" to secreto, "grant_type" to "client_credentials").toByteArray(), tipo = "application/x-www-form-urlencoded"
    ).json.texto("access_token") ?: throw FalloRed("Twitch no ha dado acceso a IGDB")

    private fun buscar(consulta: Consulta): List<JsonElement> {
        val filtro = Claves.igdb[consulta.consola.id]?.let { " where platforms = ($it);" } ?: ""
        val texto = consulta.titulo.replace("\\", " ").replace("\"", " ")
        val cuerpo = "search \"$texto\"; fields name,summary,first_release_date,total_rating,cover.image_id,screenshots.image_id,artworks.image_id,genres.name," +
            "involved_companies.developer,involved_companies.company.name;$filtro limit 12;"
        repeat(2) { vuelta ->
            val l = llave ?: entrar().also { llave = it }
            val r = Red.pedir("https://api.igdb.com/v4/games", "POST", mapOf("Client-ID" to cliente, "Authorization" to "Bearer $l"), cuerpo.toByteArray(), "text/plain")
            if (r.codigo == 401 && vuelta == 0) llave = null else if (!r.correcta) throw FalloRed(Red.explicar(r.codigo), r.codigo) else return r.json.lista
        }
        return emptyList()
    }

    private fun leer(g: JsonElement): Datos {
        fun imagen(clave: String, tamano: String) = (g.en(clave).lista.firstOrNull() ?: g.en(clave)).texto("image_id")?.let { "https://images.igdb.com/igdb/image/upload/$tamano/$it.jpg" }
        return Datos(
            titulo = g.texto("name"), portada = imagen("cover", "t_cover_big_2x"), fondo = imagen("artworks", "t_1080p") ?: imagen("screenshots", "t_1080p"),
            resumen = g.texto("summary"), ano = g.largo("first_release_date")?.let { Romm.ano(it) }, generos = g.en("genres").lista.mapNotNull { it.texto("name") }.take(3),
            empresa = g.en("involved_companies").lista.firstOrNull { it.si("developer") }.en("company").texto("name"), nota = g.decimal("total_rating")?.toInt(), fuente = id
        )
    }

    override fun datos(consulta: Consulta): Datos? = Buscar.mejor(consulta.titulo, buscar(consulta).map(::leer)) { it.titulo ?: "" }

    override fun opciones(consulta: Consulta): List<Datos> = buscar(consulta).map(::leer).filter { it.portada != null }
}

/**
 * ScreenScraper: la ficha más completa y en español. Además de la cuenta de cada usuario exige una
 * clave de desarrollador, que se pide en su foro.
 */
class ScreenScraper(private val desarrollador: String, private val claveDesarrollador: String, private val usuario: String, private val clave: String) : Fuente {
    override val id = "screenscraper"
    private val regiones = listOf("sp", "eu", "wor", "ss", "us", "jp")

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

    internal fun leer(j: JsonElement?): Datos? {
        if (j.objeto == null) return null
        fun porRegion(lista: List<JsonElement>, clave: String) = lista.minByOrNull { x -> regiones.indexOf(x.texto("region")).let { if (it < 0) 99 else it } }.texto(clave)
        fun medio(vararg tipos: String) = tipos.firstNotNullOfOrNull { t -> j.en("medias").lista.filter { it.texto("type") == t }.takeIf { it.isNotEmpty() }?.let { porRegion(it, "url") } }
        val sinopsis = j.en("synopsis").lista
        return Datos(
            titulo = porRegion(j.en("noms").lista, "text"), portada = medio("box-2D"), fondo = medio("fanart", "ss"),
            resumen = (sinopsis.firstOrNull { it.texto("langue") == "es" } ?: sinopsis.firstOrNull { it.texto("langue") == "en" }).texto("text"),
            ano = porRegion(j.en("dates").lista, "text")?.take(4)?.toIntOrNull(), empresa = j.en("developpeur").texto("text"),
            generos = j.en("genres").lista.mapNotNull { g -> g.en("noms").lista.let { n -> (n.firstOrNull { it.texto("langue") == "es" } ?: n.firstOrNull()).texto("text") } }.take(3),
            nota = j.en("note").texto("text")?.toDoubleOrNull()?.let { (it * 5).toInt() }, fuente = id
        )
    }

    override fun datos(consulta: Consulta): Datos? {
        val sistema = Claves.screenscraper[consulta.consola.id] ?: return null
        val porArchivo = consulta.archivo.takeIf { it.isNotEmpty() }?.let { leer(pedir("jeuInfos.php", "systemeid" to sistema, "romnom" to it, "romtaille" to consulta.tamano.takeIf { t -> t > 0 }).en("jeu")) }
        return porArchivo ?: Buscar.mejor(consulta.titulo, opciones(consulta)) { it.titulo ?: "" }
    }

    override fun opciones(consulta: Consulta): List<Datos> = pedir("jeuRecherche.php", "systemeid" to Claves.screenscraper[consulta.consola.id], "recherche" to consulta.titulo)
        .en("jeux").lista.mapNotNull(::leer).filter { !it.vacio }
}

/** Miniaturas de Libretro: sin cuenta. Los nombres siguen los catálogos de No-Intro y Redump. */
class Libretro(private val lista: (String, () -> List<String>) -> List<String> = { _, leer -> leer() }) : Fuente {
    override val id = "libretro"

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

    /** Primero el archivo exacto; si no, el título, con preferencia por la edición española o europea. */
    internal fun elegir(consulta: Consulta, nombres: List<String>): List<String> {
        val exacto = consulta.archivo.replace(Regex("""[&*/:`<>?\\|"]"""), "_")
        nombres.firstOrNull { it.substringBeforeLast('.') == exacto }?.let { return listOf(it) }
        val titulos = nombres.groupBy { Escaner.titulo(it.substringBeforeLast('.')) }
        val mejor = Buscar.mejor(consulta.titulo, titulos.keys.toList(), .8) { it } ?: return emptyList()
        // A igual región, el nombre más corto es la edición normal; los largos son promociones y variantes.
        return titulos.getValue(mejor).sortedWith(compareBy({ n ->
            val region = listOf("spain", "europe", "world", "usa", "japan").indexOfFirst { it in n.lowercase() }
            (if (region < 0) 9 else region) + (if (Regex("beta|demo|proto|sample", RegexOption.IGNORE_CASE).containsMatchIn(n)) 20 else 0)
        }, { it.length }))
    }

    override fun datos(consulta: Consulta): Datos? = opciones(consulta).firstOrNull()

    override fun opciones(consulta: Consulta): List<Datos> {
        val sistema = consulta.consola.libretro ?: return emptyList()
        val portadas = elegir(consulta, nombres(sistema, "Named_Boxarts"))
        val fondos = elegir(consulta, nombres(sistema, "Named_Snaps"))
        val fondo = fondos.firstOrNull()?.let { url(sistema, "Named_Snaps", it) }
        return portadas.take(6).map { Datos(titulo = Escaner.titulo(it.substringBeforeLast('.')), portada = url(sistema, "Named_Boxarts", it), fondo = fondo, fuente = id) }
            .ifEmpty { listOfNotNull(fondo?.let { Datos(titulo = consulta.titulo, fondo = it, fuente = id) }) }
    }

    companion object {
        private fun repositorio(sistema: String) = sistema.replace(' ', '_')

        fun direccion(sistema: String, tipo: String, nombre: String) = "https://raw.githubusercontent.com/libretro-thumbnails/${repositorio(sistema)}/HEAD/$tipo/${Red.codificar(nombre)}"
    }
}

/** Tienda de Steam: sin cuenta. Solo para juegos de PC. */
object Steam : Fuente {
    override val id = "steam"
    private const val IMAGENES = "https://shared.steamstatic.com/store_item_assets/steam/apps"

    data class Encontrado(val app: Int, val titulo: String)

    fun buscar(titulo: String): List<Encontrado> = Red.exigir("https://store.steampowered.com/api/storesearch/?" + Red.consulta("term" to titulo, "l" to "spanish", "cc" to "ES"))
        .json.en("items").lista.mapNotNull { Encontrado(it.entero("id") ?: return@mapNotNull null, it.texto("name") ?: return@mapNotNull null) }

    fun portada(app: Int) = "$IMAGENES/$app/library_600x900.jpg"
    fun fondo(app: Int) = "$IMAGENES/$app/library_hero.jpg"

    fun ficha(app: Int): Datos {
        val base = Datos(portada = portada(app), fondo = fondo(app), fuente = id)
        val d = runCatching { Red.exigir("https://store.steampowered.com/api/appdetails?appids=$app&l=spanish").json.en(app.toString()).en("data") }.getOrNull() ?: return base
        return base.copy(
            titulo = d.texto("name"), resumen = d.texto("short_description")?.let(::sinHtml), generos = d.en("genres").lista.mapNotNull { it.texto("description") }.take(3),
            empresa = d.textos("developers").firstOrNull(), nota = d.en("metacritic").entero("score"), ano = d.en("release_date").texto("date")?.let { Regex("""\d{4}""").find(it)?.value?.toInt() }
        )
    }

    private fun sinHtml(t: String) = t.replace(Regex("<[^>]+>"), "").replace("&quot;", "\"").replace("&amp;", "&").replace("&#39;", "'").replace("&nbsp;", " ").trim()

    override fun datos(consulta: Consulta): Datos? = if (consulta.consola.id != "pc") null else Buscar.mejor(consulta.titulo, buscar(consulta.titulo)) { it.titulo }?.let { ficha(it.app) }

    override fun opciones(consulta: Consulta): List<Datos> = if (consulta.consola.id != "pc") emptyList() else buscar(consulta.titulo).take(8).map { Datos(titulo = it.titulo, portada = portada(it.app), fondo = fondo(it.app), fuente = id) }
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

    companion object {
        fun admite(consola: String) = consola in Claves.logros

        /** Consolas cuya huella es el MD5 del archivo entero: ahí la coincidencia es exacta. */
        val porArchivo = setOf("gb", "gbc", "gba", "megadrive", "mastersystem", "gamegear")

        fun emparejar(titulo: String, huella: String?, lista: List<Entrada>): Int? =
            huella?.let { h -> lista.firstOrNull { e -> e.huellas.any { it.equals(h, true) } }?.id }
                ?: Buscar.mejor(titulo, lista.filterNot { it.titulo.startsWith("~") }.flatMap { e -> e.titulo.split(" | ").map { it to e.id } }, .85) { it.first }?.second
    }
}
