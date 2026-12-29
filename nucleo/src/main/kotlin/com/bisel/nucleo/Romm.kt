package com.bisel.nucleo

import java.io.File
import java.time.OffsetDateTime
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Dónde está el servidor y cómo identificarse. [acceso] es el valor completo de la cabecera Authorization. */
data class CuentaRomm(val url: String, val acceso: String)

data class PlataformaRomm(val id: Int, val slug: String, val carpeta: String, val nombre: String, val juegos: Int) {
    val consola: Consola? get() = Consolas.porCarpeta(carpeta) ?: Consolas.porCarpeta(slug) ?: Consolas.porCarpeta(nombre)
}

/** Lo que se sabe de un juego, venga de donde venga. Sirve igual para RomM que para los buscadores. */
data class Datos(
    val titulo: String? = null,
    val portada: String? = null,
    val fondo: String? = null,
    val resumen: String? = null,
    val ano: Int? = null,
    val generos: List<String> = emptyList(),
    val empresa: String? = null,
    /** De 0 a 100. */
    val nota: Int? = null,
    /** Identificador en RetroAchievements. */
    val logros: Int? = null,
    val fuente: String? = null,
    /** El título dibujado, sobre transparente. */
    val logo: String? = null,
    val icono: String? = null,
    /** Minutos que se tarda en acabar la historia. */
    val dura: Int? = null,
    /** Dirección del manual en PDF. */
    val manual: String? = null,
    val editora: String? = null,
    /** Como se diga: "1", "1-4". */
    val jugadores: String? = null,
    val saga: String? = null,
    /** Clasificación por edades: "PEGI 12". */
    val edad: String? = null,
    /** Fecha de salida, aaaa-mm-dd. */
    val salida: String? = null,
    /** De quién es el texto de la descripción, cuando hay que decirlo. */
    val credito: String? = null,
    /** Una captura de pantalla. No es un hero: solo se enseña si se pide. */
    val captura: String? = null,
    /** Minutos con las misiones secundarias y sin dejarse nada. Van siempre con [dura], del mismo sitio. */
    val duraExtras: Int? = null,
    val duraTodo: Int? = null,
    /** De dónde sale lo que dura. */
    val duraDe: String? = null
) {
    val conDuracion: Boolean get() = dura != null || duraExtras != null || duraTodo != null

    /** Completa lo que falta aquí con lo que traiga [otros]. */
    fun con(otros: Datos?): Datos = if (otros == null) this else {
        // La descripción, mejor en el idioma elegido aunque venga de un sitio que va detrás.
        // Lo que dura no se mezcla: cada sitio lo mide a su manera. HowLongToBeat manda y lo que no dice de dónde sale, al final.
        fun fiable(d: Datos) = if (!d.conDuracion) 0 else if (d.duraDe == null) 1 else if (d.duraDe == Romm.HLTB) 3 else 2
        val horas = if (fiable(this) >= fiable(otros)) this else otros
        val texto = if (resumen == null || (otros.resumen != null && Idioma.de(resumen) != Gustos.idioma && Idioma.de(otros.resumen) == Gustos.idioma)) otros else this
        Datos(
            titulo ?: otros.titulo, portada ?: otros.portada, fondo ?: otros.fondo, texto.resumen, ano ?: otros.ano,
            generos.ifEmpty { otros.generos }, empresa ?: otros.empresa, nota ?: otros.nota, logros ?: otros.logros, fuente ?: otros.fuente,
            logo ?: otros.logo, icono ?: otros.icono, horas.dura, manual ?: otros.manual,
            editora ?: otros.editora, jugadores ?: otros.jugadores, saga ?: otros.saga, edad ?: otros.edad, salida ?: otros.salida, texto.credito,
            captura ?: otros.captura, horas.duraExtras, horas.duraTodo, horas.duraDe
        )
    }

    /**
     * Esta ficha es la del servidor y manda sobre la [propia] de la consola, para que lo que se corrija en él se vea aquí.
     * Las imágenes que el servidor no suele tener bien, y la carátula si se [eligio] a mano, siguen siendo las propias.
     */
    fun sobre(propia: Datos, eligio: Boolean): Datos = copy(
        portada = if (eligio) propia.portada else portada ?: propia.portada, fondo = propia.fondo ?: fondo, logo = propia.logo ?: logo, icono = propia.icono ?: icono, logros = propia.logros ?: logros
    ).con(propia)

    /** Solo lo escrito, sin imágenes. */
    val soloTexto: Datos get() = copy(portada = null, fondo = null, logo = null, icono = null, captura = null)

    /** Hay descripción y está en el idioma elegido, o no se sabe en cuál está. */
    val bienDescrito: Boolean get() = resumen != null && Idioma.de(resumen).let { it == null || it == Gustos.idioma }

    fun de(arte: Arte): String? = when (arte) { Arte.PORTADA -> portada; Arte.FONDO -> fondo; Arte.LOGO -> logo; Arte.ICONO -> icono }

    fun poner(arte: Arte, valor: String?): Datos = when (arte) { Arte.PORTADA -> copy(portada = valor); Arte.FONDO -> copy(fondo = valor); Arte.LOGO -> copy(logo = valor); Arte.ICONO -> copy(icono = valor) }

    val vacio: Boolean get() = portada == null && fondo == null && captura == null && resumen == null && ano == null
}

data class JuegoRomm(
    val id: Int,
    val consola: String,
    val archivo: String,
    val titulo: String,
    val tamano: Long,
    /** Se compone de varios archivos y el servidor lo entrega en un .zip. */
    val varios: Boolean,
    val datos: Datos,
    /** Nombre de la carpeta que lo contiene en el servidor, si la tiene. */
    val carpeta: String? = null,
    /** Identificador que RomM lee de la propia ROM, para localizar la partida. */
    val codigo: String? = null
) {
    /** Nombres con los que puede estar en la consola, sin extensión. */
    val nombres: Set<String> get() = setOfNotNull(if (varios) archivo else archivo.substringBeforeLast('.'), carpeta).map { it.lowercase() }.toSet()
}

data class PartidaRomm(val id: Int, val archivo: String, val tamano: Long, val fecha: Long, val emulador: String?, val ranura: String?)

/** Cliente de RomM. Vale desde la versión 4, con usuario y contraseña o con código de emparejamiento. */
class Romm(val cuenta: CuentaRomm) {
    private val base = cuenta.url
    private val cabeceras = mapOf("Authorization" to cuenta.acceso)

    private fun pedir(ruta: String): JsonElement = Red.exigir("$base/api/$ruta", cabeceras = cabeceras, espera = 60_000).json

    /** Comprueba que la identificación vale. Devuelve el nombre del usuario. */
    fun usuario(): String = pedir("users/me").texto("username") ?: "usuario"

    fun plataformas(): List<PlataformaRomm> = pedir("platforms").lista.mapNotNull { p ->
        PlataformaRomm(
            p.entero("id") ?: return@mapNotNull null, p.texto("slug") ?: "", p.texto("fs_slug") ?: p.texto("slug") ?: "",
            p.texto("display_name") ?: p.texto("name") ?: "", p.entero("rom_count") ?: 0
        )
    }

    fun juegos(plataforma: PlataformaRomm): List<JuegoRomm> {
        val consola = plataforma.consola ?: return emptyList()
        val salida = mutableListOf<JuegoRomm>()
        val pagina = 250
        // Lo leído y lo aprovechado no son lo mismo: se descartan los que no están en el disco del servidor.
        var leidos = 0
        while (true) {
            // Las versiones antiguas usan platform_id y las nuevas platform_ids; cada una ignora la otra.
            val r = pedir("roms?" + Red.consulta("platform_ids" to plataforma.id, "platform_id" to plataforma.id, "limit" to pagina, "offset" to leidos, "order_by" to "name", "order_dir" to "asc", "with_files" to true))
            val lote = if (r is JsonArray) r else r.en("items").lista
            salida += lote.mapNotNull { juego(it, consola) }
            leidos += lote.size
            if (r is JsonArray || lote.isEmpty() || leidos >= (r.entero("total") ?: 0) || lote.size < pagina) return salida.distinctBy { it.id }
        }
    }

    /** Un solo juego, tal y como está ahora en el servidor. */
    fun uno(id: Int, consola: Consola): JuegoRomm? = juego(pedir("roms/$id"), consola)

    private fun juego(o: JsonElement, consola: Consola): JuegoRomm? {
        val nombre = o.texto("fs_name") ?: o.texto("file_name") ?: return null
        if (o.si("missing_from_fs") || o.si("is_physical") || o.si("is_metadata_only")) return null
        val m = o.en("metadatum")
        val fecha = m.largo("first_release_date") ?: o.largo("first_release_date")
        // Una carpeta con un solo archivo se entrega como ese archivo; con más, como .zip.
        val archivos = o.en("files").lista.mapNotNull { it.texto("file_name") }
        val anidado = o.si("has_nested_single_file")
        val varios = o.si("has_multiple_files") || o.si("multi") || (anidado && archivos.size != 1)
        return JuegoRomm(
            id = o.entero("id") ?: return null,
            consola = consola.id,
            archivo = nombreSeguro(if (anidado && !varios) archivos.single() else nombre),
            titulo = o.texto("name") ?: Escaner.titulo(if (varios || anidado) nombre else nombre.substringBeforeLast('.')),
            tamano = o.largo("fs_size_bytes") ?: o.largo("file_size_bytes") ?: 0,
            varios = varios,
            carpeta = nombreSeguro(nombre).takeIf { varios || anidado },
            codigo = o.texto("save_target") ?: o.texto("title_id"),
            datos = Datos(
                titulo = o.texto("name"),
                portada = recurso(o.texto("path_cover_large") ?: o.texto("path_cover_l")) ?: o.texto("url_cover")?.let(::completa),
                // Las "merged_screenshots" son capturas: el arte ancho, si lo hay, está en lo que trajo cada sitio.
                fondo = listOf("ss_metadata", "launchbox_metadata", "gamelist_metadata").firstNotNullOfOrNull { arte(o, it, "fanart") },
                captura = o.textos("merged_screenshots").firstOrNull()?.let(::recurso),
                resumen = o.texto("summary"),
                ano = fecha?.let { ano(it) },
                generos = m.textos("genres").ifEmpty { o.textos("genres") }.take(3),
                empresa = (m.textos("developers") + m.textos("companies")).firstOrNull(),
                editora = m.textos("publishers").firstOrNull(),
                jugadores = m.texto("player_count")?.takeIf { it.isNotBlank() && it != "0" },
                saga = (m.textos("franchises") + m.textos("collections")).firstOrNull(),
                edad = edad(m.textos("age_ratings")),
                salida = fecha?.let { dia(it) },
                nota = m.decimal("average_rating")?.toInt()?.takeIf { it in 1..100 },
                logros = o.entero("ra_id"),
                fuente = "romm",
                // HowLongToBeat lo da en segundos.
                dura = minutos(o.en("hltb_metadata").largo("main_story")),
                duraExtras = minutos(o.en("hltb_metadata").largo("main_plus_extra")),
                duraTodo = minutos(o.en("hltb_metadata").largo("completionist")),
                duraDe = HLTB.takeIf { _ -> listOf("main_story", "main_plus_extra", "completionist").any { minutos(o.en("hltb_metadata").largo(it)) != null } },
                manual = o.texto("path_manual")?.takeIf { it.isNotBlank() }?.let(::recurso)
            )
        )
    }

    private fun recurso(ruta: String?): String? = when {
        ruta == null -> null
        ruta.startsWith("http") -> ruta
        ruta.startsWith("/assets") -> base + ruta.replace(" ", "%20")
        else -> "$base/assets/romm/resources/" + ruta.trimStart('/').replace(" ", "%20")
    }

    private fun arte(o: JsonElement, sitio: String, clave: String): String? =
        recurso(o.en(sitio).texto("${clave}_path")?.takeIf { it.isNotBlank() }) ?: o.en(sitio).texto("${clave}_url")?.takeIf { it.startsWith("http") && "password" !in it }

    private fun completa(url: String) = if (url.startsWith("//")) "https:$url" else url

    // Imágenes

    /** Lo que el servidor ha guardado de cada sitio al reconocer el juego, para elegir a mano. */
    fun imagenes(rom: Int, arte: Arte): List<Hallazgo> = leerImagenes(pedir("roms/$rom"), arte)

    internal fun leerImagenes(o: JsonElement, arte: Arte): List<Hallazgo> {
        val titulo = o.texto("name") ?: ""
        val sitios = listOf("ss_metadata" to "ScreenScraper", "launchbox_metadata" to "LaunchBox", "gamelist_metadata" to "gamelist.xml")
        fun medios(vararg claves: String) = sitios.flatMap { (campo, sitio) ->
            claves.mapNotNull { k -> (recurso(o.en(campo).texto("${k}_path")) ?: o.en(campo).texto("${k}_url")?.takeIf { it.startsWith("http") })?.let { Hallazgo(it, "RomM, $sitio", titulo) } }
        }
        val propias = when (arte) {
            Arte.PORTADA -> listOfNotNull(recurso(o.texto("path_cover_large") ?: o.texto("path_cover_l"))) + listOfNotNull(o.texto("url_cover")?.let(::completa))
            else -> emptyList()
        }.map { Hallazgo(it, "RomM", titulo) }
        return (propias + when (arte) {
            Arte.PORTADA -> medios("box2d", "box3d", "miximage", "physical")
            Arte.FONDO -> medios("fanart") + o.textos("merged_screenshots").mapNotNull(::recurso).map { Hallazgo(it, "RomM$CAPTURA", titulo) } + medios("title_screen").map { it.copy(fuente = it.fuente + CAPTURA) }
            Arte.LOGO -> medios("logo", "marquee")
            Arte.ICONO -> medios("physical")
        }).distinctBy { it.url }
    }

    /** Carátulas de SteamGridDB, Steam y GOG con las claves del servidor: aquí no hace falta ninguna cuenta. */
    fun buscarCaratulas(titulo: String): List<Hallazgo> = leerCaratulas(pedir("search/cover?" + Red.consulta("search_term" to titulo)))

    internal fun leerCaratulas(r: JsonElement): List<Hallazgo> = r.lista.flatMap { g ->
        val sitio = when (val p = g.texto("provider")) { null, "sgdb" -> "SteamGridDB"; "gog" -> "GOG"; else -> p.replaceFirstChar { it.uppercase() } }
        g.en("resources").lista.filter { it.texto("type") != "animated" }.mapNotNull { x ->
            Hallazgo(x.texto("url") ?: return@mapNotNull null, "RomM, $sitio", g.texto("name") ?: "", x.texto("thumb"))
        }
    }

    /** El icono y el logo con los que el servidor pinta cada plataforma. */
    fun imagenesConsola(consola: Consola, arte: Arte): List<Hallazgo> {
        if (arte != Arte.LOGO && arte != Arte.ICONO) return emptyList()
        return pedir("platforms").lista.filter { p -> PlataformaRomm(0, p.texto("slug") ?: "", p.texto("fs_slug") ?: "", p.texto("name") ?: "", 0).consola?.id == consola.id }.mapNotNull { p ->
            if (arte == Arte.LOGO) p.texto("url_logo")?.let { Hallazgo(completa(it), "RomM", p.texto("name") ?: consola.nombre) }
            else p.texto("slug")?.let { Hallazgo("$base/assets/platforms/$it.ico", "RomM", p.texto("name") ?: consola.nombre) }
        }.distinctBy { it.url }
    }

    private fun contenido(juego: JuegoRomm) = "$base/api/roms/${juego.id}/content/${Red.codificar(juego.archivo)}"

    /** Un juego de varios archivos viaja en un .zip hecho al vuelo, que no mide lo que dice el catálogo. */
    fun descargar(juego: JuegoRomm, destino: File, seguir: () -> Boolean, avance: (Long, Long) -> Unit) =
        Red.descargar(contenido(juego), destino, cabeceras, seguir, juego.tamano.takeIf { !juego.varios && it > 0 }, avance)

    fun aMedias(juego: JuegoRomm, destino: File): Long = Red.aMedias(contenido(juego), destino)

    fun descartar(juego: JuegoRomm, destino: File) = Red.descartar(contenido(juego), destino)

    // Partidas

    fun partidas(rom: Int): List<PartidaRomm> = pedir("saves?" + Red.consulta("rom_id" to rom)).lista.mapNotNull { s ->
        if (s.si("missing_from_fs")) return@mapNotNull null
        PartidaRomm(s.entero("id") ?: return@mapNotNull null, s.texto("file_name") ?: "", s.largo("file_size_bytes") ?: 0, fecha(s.texto("updated_at")), s.texto("emulator"), s.texto("slot"))
    }.sortedByDescending { it.fecha }

    fun subirPartida(rom: Int, archivo: String, datos: File, emulador: String, ranura: String): PartidaRomm {
        val r = Red.formulario("$base/api/saves?" + Red.consulta("rom_id" to rom, "emulator" to emulador, "slot" to ranura), "POST", cabeceras, listOf(Parte("saveFile", archivo, datos)))
        if (!r.correcta) throw FalloRed(Red.explicar(r.codigo), r.codigo)
        val s = r.json
        return PartidaRomm(s.entero("id") ?: 0, s.texto("file_name") ?: archivo, s.largo("file_size_bytes") ?: datos.length(), fecha(s.texto("updated_at")), s.texto("emulator"), s.texto("slot"))
    }

    fun bajarPartida(id: Int, destino: File) = Red.guardar("$base/api/saves/$id/content", destino, cabeceras, 120_000, PaquetePartida.TRANSPORTE)

    // Ajustes compartidos entre consolas (RomM reciente)

    /** Nulo si todavía no hay nada guardado. Falla con 404 de ruta en servidores que no lo admiten. */
    fun leerDatos(clave: String): Pair<String, String?>? {
        val r = Red.pedir("$base/api/users/me/appdata/$ESPACIO/$clave", cabeceras = cabeceras)
        if (r.codigo == 404) return null
        if (!r.correcta) throw FalloRed(Red.explicar(r.codigo), r.codigo)
        return r.texto to r.cabecera("etag")
    }

    /** Escribe solo si nadie lo ha cambiado desde que se leyó. */
    fun guardarDatos(clave: String, texto: String, etiqueta: String?): Boolean {
        val condicion = if (etiqueta != null) mapOf("If-Match" to etiqueta) else mapOf("If-None-Match" to "*")
        val r = Red.pedir("$base/api/users/me/appdata/$ESPACIO/$clave", "PUT", cabeceras + condicion, texto.toByteArray(), "application/octet-stream")
        if (r.codigo == 412) return false
        if (r.codigo == 404 || r.codigo == 405) throw FalloRed("Tu versión de RomM no guarda ajustes de aplicaciones", r.codigo)
        if (!r.correcta) throw FalloRed(Red.explicar(r.codigo), r.codigo)
        return true
    }

    companion object {
        const val ESPACIO = "bisel"

        /** Permisos que pide Bisel: leer la biblioteca y leer y escribir tus partidas. */
        private val permisos = listOf("me.read", "me.write", "roms.read", "platforms.read", "assets.read", "assets.write", "roms.user.read", "roms.user.write")

        /** Sin espacios ni lo que sobra detrás, y con el principio bien puesto: se escribe con el mando y salen "Http://" y "http:/". */
        private fun limpia(texto: String): String = texto.filterNot { it.isWhitespace() }.substringBefore('?').substringBefore('#')
            .replace(Regex("""^(https?)(:/+|//+)""", RegexOption.IGNORE_CASE)) { it.groupValues[1].lowercase() + "://" }
            .trimEnd('/').removeSuffix("/api").trimEnd('/')

        /** Acepta "192.168.1.10:8080", con o sin http y con o sin barra final. */
        fun direccion(texto: String): String {
            val t = limpia(texto)
            if (t.isEmpty() || t == "http:" || t == "https:") throw FalloRed("Falta la dirección del servidor")
            return if (t.startsWith("http://") || t.startsWith("https://")) t else {
                val local = Regex("""^(localhost|\d+\.\d+\.\d+\.\d+|[^./]+|[^/]+\.(local|lan|home))(:\d+)?(/.*)?$""").matches(t)
                (if (local) "http://" else "https://") + t
            }
        }

        /** Direcciones que probar para lo que se ha escrito, de más a menos probable. */
        fun candidatas(texto: String): List<String> {
            val primera = direccion(texto)
            // Copiada del navegador puede traer detrás la página en la que se estaba, como /login.
            val raiz = Regex("""^https?://[^/]+""").find(primera)?.value ?: primera
            // Con una dirección de casa sin puerto, RomM suele estar en el 8080.
            val sinPuerto = Regex("""^http://(localhost|\d+\.\d+\.\d+\.\d+)$""").matches(raiz)
            return buildList {
                add(primera)
                add(raiz)
                if (sinPuerto) add("$raiz:8080")
                // De https a http no se baja nunca por cuenta propia: la clave viajaría a la vista. Quien quiera http lo escribe o lo acepta.
                if (primera.startsWith("http://")) listOf(primera, raiz).forEach { add("https://" + it.removePrefix("http://")) }
            }.distinct()
        }

        class Servidor(val url: String, val version: String)

        /** Se ha escrito sin decir si era http o https, y RomM solo está sin cifrar. Lo decide quien lo ha escrito. */
        class SinCifrar(val servidor: Servidor) : FalloRed("RomM está en ${servidor.url}, pero sin cifrar.")

        /** Busca RomM en lo que se ha escrito y se queda con la dirección que de verdad responde. */
        fun buscar(texto: String): Servidor = buscar(texto, ::responde)

        internal fun buscar(texto: String, mirar: (String) -> Servidor): Servidor {
            var primero: Throwable? = null
            val lista = candidatas(texto)
            lista.forEach { u ->
                runCatching { mirar(u) }.onSuccess { return it }.onFailure { f -> if (primero == null || (primero !is FalloRed && f is FalloRed)) primero = f }
            }
            val f = primero!!
            val nombre = lista.first().substringAfter("://").substringBefore('/')
            if (f is java.net.UnknownHostException) throw FalloRed("No encuentro $nombre. Revisa que esté bien escrito y que la consola tenga red. Si es un nombre de tu casa, prueba con la IP, por ejemplo 192.168.1.20:8080.")
            // Se ha probado solo por https sin que nadie lo pidiera. Se mira si está en http, sin mandar ninguna clave, para poder preguntarlo.
            if ("://" !in limpia(texto) && lista.first().startsWith("https://")) {
                lista.forEach { u -> runCatching { mirar("http://" + u.removePrefix("https://")) }.onSuccess { s -> if (s.url.startsWith("https://")) return s else throw SinCifrar(s) } }
                val deCertificado = generateSequence(f) { it.cause }.any { it is java.security.cert.CertificateException || it is java.security.cert.CertPathValidatorException }
                if (f !is FalloRed && !deCertificado) throw FalloRed("$nombre no responde, ni con https ni con http. Revisa la dirección, el puerto y que la consola esté en la misma red.")
            }
            throw f
        }

        private fun responde(url: String): Servidor {
            val r = Red.pedir("$url/api/heartbeat", espera = 8_000)
            if (r.esPagina) throw FalloRed("En $url contesta una página web, no RomM. Si tienes una pantalla de acceso delante (Cloudflare, Authelia), usa la dirección de casa, con su puerto.", r.codigo)
            if (!r.correcta) throw FalloRed("${Red.explicar(r.codigo)} al buscar RomM en $url", r.codigo)
            val version = r.json.en("SYSTEM").texto("VERSION") ?: r.json.texto("VERSION") ?: throw FalloRed("En $url responde algo, pero no es RomM")
            val final = r.url.removeSuffix("/api/heartbeat").ifEmpty { url }
            // Tampoco si es el servidor quien manda de https a http.
            if (url.startsWith("https://") && !final.startsWith("https://")) throw FalloRed("$url lleva a una dirección sin cifrar y tu clave viajaría a la vista. Si es lo que quieres, escríbela empezando por http://", r.codigo)
            return Servidor(final, version)
        }

        /** Versión del servidor. */
        fun version(url: String): String = responde(url).version

        /** "4.8.0-beta.1" es al menos 4.8. Las versiones de desarrollo no llevan número y valen siempre. */
        fun alMenos(version: String, mayor: Int, menor: Int): Boolean {
            val n = Regex("""^v?(\d+)\.(\d+)""").find(version)?.destructured?.let { (a, b) -> a.toInt() to b.toInt() } ?: return true
            return n.first > mayor || (n.first == mayor && n.second >= menor)
        }

        private fun fallo(r: Respuesta, siHayPermiso: String? = null): FalloRed = FalloRed(
            when {
                r.esPagina -> "Ha contestado una página web en vez de RomM. Puede haber una pantalla de acceso delante del servidor."
                r.codigo == 403 && siHayPermiso != null -> siHayPermiso
                r.motivo != null -> "${Red.explicar(r.codigo)}. RomM dice: ${r.motivo}"
                else -> Red.explicar(r.codigo)
            }, r.codigo
        )

        /** Vale lo que se copie de RomM: la clave entera, que empieza por rmm_, o el código de ocho letras. */
        fun conClave(url: String, texto: String, version: String = ""): CuentaRomm {
            val t = texto.trim().trim('"', '\'').removePrefix("Bearer ").trim()
            return if (t.startsWith("rmm_", true)) comprobada(CuentaRomm(url, "Bearer $t")) else emparejar(url, t, version)
        }

        fun emparejar(url: String, codigo: String, version: String = ""): CuentaRomm {
            val limpio = codigo.uppercase().filter { it.isLetterOrDigit() }
            if (version.isNotEmpty() && !alMenos(version, 4, 8)) throw FalloRed("Tu RomM es la versión $version y las claves llegaron con la 4.8. Actualízalo o entra con usuario y contraseña.")
            if (limpio.length != 8) throw FalloRed("Eso no parece un código de RomM: son ocho letras y números. La clave entera empieza por rmm_.")
            val r = Red.pedir("$url/api/client-tokens/exchange", "POST", cuerpo = buildJsonObject { put("code", limpio) }.toString().toByteArray(), tipo = "application/json")
            if (r.codigo == 404 || r.codigo == 405) throw FalloRed("RomM no reconoce ese código. Solo dura un minuto y se usa una vez: genera otro, o pega la clave entera, que no caduca.", r.codigo)
            if (r.codigo == 429) throw FalloRed("RomM ha bloqueado los intentos un minuto. Espera y prueba otra vez.", 429)
            if (!r.correcta) throw fallo(r)
            return comprobada(CuentaRomm(url, "Bearer " + (r.json.texto("raw_token") ?: throw FalloRed("RomM no ha devuelto la clave"))))
        }

        /** Mira que la clave deje leer la biblioteca, que es lo mínimo, y si no dice qué permiso le falta. */
        private fun comprobada(c: CuentaRomm): CuentaRomm {
            listOf("platforms" to "platforms.read", "roms?limit=1" to "roms.read").forEach { (que, permiso) ->
                val r = Red.pedir("${c.url}/api/$que", cabeceras = mapOf("Authorization" to c.acceso))
                if (r.codigo == 401) throw FalloRed("RomM no acepta esa clave. Puede estar mal copiada, revocada o caducada.", 401)
                if (!r.correcta) throw fallo(r, "La clave funciona, pero le falta el permiso $permiso. En RomM, crea otra con todos los permisos de lectura y los de tus partidas (assets y roms.user).")
            }
            return c
        }

        /** Lo que se enseña mientras se espera a que alguien lo apruebe en el móvil. */
        class Emparejamiento(val url: String, val codigo: String, val enlace: String, val cada: Long, val caduca: Long, /** Nulo mientras no se conteste. */ val respuesta: () -> CuentaRomm?)

        private fun preguntar(url: String, secreto: String): CuentaRomm? {
            val r = Red.pedir("$url/api/auth/device/token", "POST", cuerpo = buildJsonObject { put("device_code", secreto) }.toString().toByteArray(), tipo = "application/json")
            if (r.correcta) return comprobada(CuentaRomm(url, "Bearer " + (r.json.texto("access_token") ?: throw FalloRed("RomM no ha devuelto la clave"))))
            return when (r.motivo) {
                "authorization_pending", "slow_down" -> null
                "access_denied" -> throw FalloRed("Lo has rechazado en RomM.", r.codigo)
                "expired_token" -> throw FalloRed("El código ha caducado. Pide otro.", r.codigo)
                else -> if (r.codigo == 429) null else throw fallo(r)
            }
        }

        /** Empieza a emparejar: RomM da un código, se aprueba desde un móvil con la sesión abierta y nadie escribe nada en la consola. */
        fun aprobarEnMovil(url: String, aparato: String, nombre: String, version: String): Emparejamiento {
            val cuerpo = buildJsonObject {
                put("client_device_identifier", aparato); put("name", nombre.take(200)); put("client", "bisel"); put("platform", "android"); put("client_version", version)
                put("requested_scopes", JsonArray(permisos.map(::JsonPrimitive)))
            }
            val r = Red.pedir("$url/api/auth/device/init", "POST", cuerpo = cuerpo.toString().toByteArray(), tipo = "application/json")
            if (r.codigo == 404 || r.codigo == 405) throw FalloRed("Tu versión de RomM todavía no deja aprobar desde el móvil. Usa una clave, o usuario y contraseña.", r.codigo)
            if (!r.correcta) throw fallo(r)
            val j = r.json
            val codigo = j.texto("user_code") ?: throw FalloRed("RomM no ha dado ningún código")
            val secreto = j.texto("device_code") ?: throw FalloRed("RomM no ha dado ningún código")
            return Emparejamiento(
                url, codigo, url + (j.texto("verification_path_complete") ?: "/pair/device?user_code=$codigo"),
                (j.entero("interval") ?: 5).coerceIn(2, 30) * 1000L, System.currentTimeMillis() + (j.entero("expires_in") ?: 600) * 1000L
            ) { preguntar(url, secreto) }
        }

        /** Entra con usuario y contraseña y, si el servidor lo admite, los cambia por una clave propia que se puede revocar. */
        fun entrar(url: String, usuario: String, clave: String): CuentaRomm {
            val basica = "Basic " + java.util.Base64.getEncoder().encodeToString("$usuario:$clave".toByteArray())
            val prueba = Red.pedir("$url/api/users/me", cabeceras = mapOf("Authorization" to basica))
            // La entrada básica no entiende eñes ni acentos en la contraseña; la de aplicaciones, sí.
            val acceso = if (prueba.correcta) basica else "Bearer " + (runCatching { ficha(url, usuario, clave) }.getOrNull() ?: throw if (prueba.codigo == 401) FalloRed("RomM no acepta ese usuario y contraseña. Si entras con Google, Authentik u otra cuenta externa, usa una clave o apruébalo desde el móvil.", 401) else fallo(prueba))
            val cuerpo = buildJsonObject { put("name", "Bisel"); put("scopes", JsonArray(permisos.map(::JsonPrimitive))) }.toString().toByteArray()
            val r = runCatching { Red.pedir("$url/api/client-tokens", "POST", mapOf("Authorization" to acceso), cuerpo, "application/json") }.getOrNull()
            val propia = r?.takeIf { it.correcta }?.let { runCatching { it.json.texto("raw_token") }.getOrNull() }
            if (propia == null && !prueba.correcta) throw FalloRed("Has entrado, pero RomM no ha dado una clave para Bisel${r?.motivo?.let { ": $it" } ?: "."}", r?.codigo ?: 0)
            return comprobada(CuentaRomm(url, if (propia != null) "Bearer $propia" else basica))
        }

        private fun ficha(url: String, usuario: String, clave: String): String? {
            val cuerpo = Red.consulta("grant_type" to "password", "username" to usuario, "password" to clave, "scope" to permisos.joinToString(" "))
            return Red.pedir("$url/api/token", "POST", cuerpo = cuerpo.toByteArray(), tipo = "application/x-www-form-urlencoded").takeIf { it.correcta }?.json?.texto("access_token")
        }

        fun fecha(texto: String?): Long = texto?.let { t ->
            runCatching { OffsetDateTime.parse(t).toInstant().toEpochMilli() }.getOrNull()
                ?: runCatching { java.time.LocalDateTime.parse(t.replace(' ', 'T')).toInstant(java.time.ZoneOffset.UTC).toEpochMilli() }.getOrNull()
        } ?: 0

        /** Entre varias clasificaciones, la europea; un número suelto es la suya. */
        internal fun edad(l: List<String>): String? = (l.firstOrNull { it.contains("PEGI", true) } ?: l.firstOrNull())?.trim()?.takeIf { it.isNotEmpty() }?.let { if (it.all(Char::isDigit)) "PEGI $it" else it.replace(':', ' ') }

        internal fun dia(marca: Long): String? = ano(marca)?.let { java.time.Instant.ofEpochMilli(if (kotlin.math.abs(marca) < 100_000_000_000L) marca * 1000 else marca).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString() }

        const val HLTB = "HowLongToBeat"

        /** De segundos a minutos. Lo que no puede ser verdad se deja sin saber. */
        internal fun minutos(segundos: Long?): Int? = segundos?.let { (it / 60).toInt() }?.takeIf { it in 10..60_000 }

        /** RomM usa milisegundos; IGDB, segundos. */
        internal fun ano(marca: Long): Int? = java.time.Instant.ofEpochMilli(if (kotlin.math.abs(marca) < 100_000_000_000L) marca * 1000 else marca)
            .atZone(java.time.ZoneOffset.UTC).year.takeIf { it in 1960..2100 }

        /** El nombre llega del servidor: nunca puede salirse de la carpeta. */
        fun nombreSeguro(nombre: String): String = nombre.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[\\u0000-\\u001f:*?\"<>|]"), "_").trim().trimStart('.').ifEmpty { "juego" }
    }
}
