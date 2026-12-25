package com.bisel.nucleo

import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive

/**
 * Colecciones de imágenes hechas por la comunidad, en una carpeta o en un .zip. Se entienden las de iiSU
 * (snes/icon.png, title.png, hero.png), las de Cocoon (smart_folders/by_platform/gba/hero.png y theme.json)
 * y las que solo son archivos con el nombre de cada consola (snes pal.gif).
 */
object PaqueteImagenes {
    class Imagen(val ruta: String, val tamano: Long, val abrir: () -> InputStream) {
        val nombre: String get() = ruta.substringAfterLast('/').substringBeforeLast('.')
        val extension: String get() = ruta.substringAfterLast('.').lowercase()
    }

    /** Para quién es una imagen. Con [consola] y [juego], para un juego de esa consola. Sin [arte], hay que mirar su forma. */
    class Pieza(val imagen: Imagen, val consola: Consola?, val juego: String? = null, val app: String? = null, val arte: Arte? = null, internal val oscura: Boolean? = null, internal val orden: Int = 0)

    /** Lo que trae un tema de Cocoon además de imágenes. */
    class Tema(val nombre: String, val autor: String, val modo: String?, val acento: Int?, val principal: Imagen?, val externo: Imagen?, val sonidos: Map<String, Imagen>)

    val VIDEOS = setOf("mp4", "webm", "mkv")
    val AUDIOS = setOf("wav", "mp3", "ogg", "m4a", "flac")
    private val sobran = setOf("pal", "ntsc", "jp", "usa", "eu", "hero", "heroes", "icon", "icons", "logo", "logos", "title", "white", "black", "dark", "light", "console", "system", "alt", "new", "old", "final", "v1", "v2", "by")
    private val otros = mapOf("ps1" to "psx", "playstation1" to "psx", "n3ds" to "3ds", "gamecube" to "gc", "genesis" to "megadrive", "segagenesis" to "megadrive", "genesismsu" to "megadrive", "wiiware" to "wii", "steam" to "pc", "nsw" to "switch", "ndsi" to "nds", "fds" to "nes", "snesmsu1" to "snes", "satellaview" to "snes", "pspminis" to "psp", "naomi" to "arcade", "atomiswave" to "arcade")

    /** Qué consola dice ser un archivo: "snes pal.gif", "Nintendo_3DS-hero.png", "sony/PS3.png". */
    fun consola(nombre: String): Consola? {
        val palabras = nombre.replace(Regex("""\([^)]*\)|\[[^]]*]"""), " ").split(Regex("[\\s_.-]+")).filter { it.isNotEmpty() }
        return exacta(nombre) ?: exacta(palabras.filter { it.lowercase() !in sobran }.joinToString(""))
    }

    private fun exacta(t: String): Consola? = Consolas.normalizar(t).let { n -> if (n.isEmpty()) null else (if (n == Consolas.ANDROID) Consolas.porId(n) else null) ?: Consolas.porCarpeta(n) ?: otros[n]?.let { Consolas.porId(it) } }

    // iiSU deja que "custom" mande sobre "icon", y nombra igual las de consolas, juegos y apps.
    private val clases = listOf(
        Regex("(?:dark_)?custom", RegexOption.IGNORE_CASE) to (Arte.ICONO to 0), Regex("(?:dark_)?icon(?:_1)?", RegexOption.IGNORE_CASE) to (Arte.ICONO to 1),
        Regex("customtitle", RegexOption.IGNORE_CASE) to (Arte.LOGO to 0), Regex("title(?:_1)?|logo", RegexOption.IGNORE_CASE) to (Arte.LOGO to 1),
        Regex("custombackground", RegexOption.IGNORE_CASE) to (Arte.FONDO to 0), Regex("hero(?:_1)?|background", RegexOption.IGNORE_CASE) to (Arte.FONDO to 1),
        Regex("cover|boxart", RegexOption.IGNORE_CASE) to (Arte.PORTADA to 1)
    )
    private val conClase = Regex("(.+)_((?:dark_)?(?:icon|custom)(?:_1)?|customtitle|title(?:_1)?|logo|custombackground|background|hero(?:_1)?|cover)", RegexOption.IGNORE_CASE)
    private val sinUso = Regex("(?:^|.*_)(?:slide|hero|screenshot|title|icon)_\\d+|(?:.*_)?(?:mask|overlay|preview|slide)", RegexOption.IGNORE_CASE)
    private val carpetas = mapOf("heroes" to Arte.FONDO, "hero" to Arte.FONDO, "backgrounds" to Arte.FONDO, "fanart" to Arte.FONDO, "icons" to Arte.ICONO, "icon" to Arte.ICONO, "logos" to Arte.LOGO, "titles" to Arte.LOGO, "marquees" to Arte.LOGO, "wheels" to Arte.LOGO, "covers" to Arte.PORTADA)

    private fun clase(t: String) = clases.firstOrNull { it.first.matches(t) }?.second

    /** Reparte las imágenes de un paquete. Una sola por sitio y clase: la mejor para un tema [oscuro] o claro. */
    fun repartir(l: List<Imagen>, forzada: Arte? = null, oscuro: Boolean = true): List<Pieza> = l.mapNotNull { pieza(it, forzada) }
        .sortedWith(compareBy({ if (it.oscura == null) 1 else if (it.oscura == oscuro) 0 else 2 }, { it.orden }, { it.consola != null && Consolas.normalizar(it.imagen.nombre) != it.consola.id }, { it.imagen.nombre.length }, { it.imagen.ruta }))
        .distinctBy { listOf(it.consola?.id, it.juego?.let(Buscar::clave), it.app, it.arte) }

    private fun pieza(x: Imagen, forzada: Arte?): Pieza? {
        val partes = x.ruta.split('/').dropLast(1)
        val bajas = partes.map { it.lowercase() }
        // Marcos, carpetas de Cocoon que Bisel no tiene, y capturas.
        if ("icon_overlays" in bajas || "wallpapers" in bajas || "smart_folders" in bajas && "by_platform" !in bajas) return null
        val propia = clase(x.nombre)
        val pegada = if (propia == null) conClase.matchEntire(x.nombre) else null
        val c = propia ?: pegada?.let { clase(it.groupValues[2]) }
        if (c == null && sinUso.matches(x.nombre)) return null
        val oscura = when {
            x.nombre.contains("dark_", true) || bajas.any { d -> d.split(' ', '_', '-').any { it == "dark" || it == "black" } } -> true
            bajas.any { d -> d.split(' ', '_', '-').any { it == "light" || it == "white" } } -> false
            else -> null
        }
        val arte = forzada ?: c?.first ?: bajas.asReversed().firstNotNullOfOrNull { d -> carpetas[d] ?: d.split(' ', '_', '-').firstNotNullOfOrNull { carpetas[it] } }
        fun de(consola: Consola? = null, juego: String? = null, app: String? = null) = Pieza(x, consola, juego, app, arte, oscura, c?.second ?: 2)
        val padre = partes.lastOrNull()
        val abuelo = partes.getOrNull(partes.size - 2)
        if (c == null) return consola(x.nombre)?.let { de(it) } ?: de(juego = x.nombre).takeIf { arte == Arte.ICONO }
        if (padre != null && "apps" in bajas && '.' in padre) return de(app = padre)
        if (pegada != null) consola(pegada.groupValues[1])?.let { return de(it) }
        if (padre == null) return pegada?.let { de(juego = it.groupValues[1]) }
        val sistema = abuelo?.let(::exacta)
        // En iiSU los juegos van en la carpeta de su consola: consoles/gba/Golden Sun/icon.png
        if (sistema != null && (exacta(padre) == null || "consoles" in bajas.dropLast(2))) return de(sistema, padre)
        return consola(padre)?.let { de(it) } ?: de(juego = pegada?.groupValues?.get(1) ?: padre)
    }

    /** Las imágenes que hay dentro. El .zip se lee sin extraerlo entero. */
    fun <T> leer(f: File, extensiones: Set<String>, usar: (List<Imagen>) -> T): T {
        fun vale(n: String) = n.substringAfterLast('.').lowercase() in extensiones && "__MACOSX" !in n && !n.substringAfterLast('/').startsWith(".")
        if (f.isDirectory) return usar(f.walkTopDown().maxDepth(9).filter { it.isFile && vale(it.name) }.map { x -> Imagen("${f.name}/${x.relativeTo(f).path}", x.length()) { x.inputStream() } }.toList())
        return ZipFile(f).use { z -> usar(z.entries().asSequence().filter { !it.isDirectory && vale(it.name) }.map { e -> Imagen(e.name, e.size) { z.getInputStream(e) } }.toList()) }
    }

    /** El theme.json de Cocoon y sus archivos. Nulo si no es un tema. */
    fun <T> conTema(f: File, usar: (Tema?) -> T): T = leer(f, Estaticas + VIDEOS + AUDIOS + "json") { l ->
        val t = l.filter { it.ruta.substringAfterLast('/').equals("theme.json", true) && it.tamano < 1_000_000 }.minByOrNull { it.ruta.length }
        val j = t?.let { x -> runCatching { Json.parseToJsonElement(x.abrir().use { it.readBytes().decodeToString().removePrefix("\uFEFF") }) }.getOrNull() }
        if (t == null || j?.texto("name") == null) return@leer usar(null)
        val raiz = t.ruta.dropLast("theme.json".length)
        fun busca(carpeta: String, vararg nombres: String?): Imagen? = nombres.filterNotNull().firstNotNullOfOrNull { n ->
            val base = n.substringAfterLast('/')
            l.firstOrNull { it.ruta.startsWith("$raiz$carpeta/", true) && (it.nombre.equals(base, true) || it.nombre.equals(base.substringBeforeLast('.'), true)) }
        }
        val colores = j.en("color_scheme").objeto.orEmpty()
        val acento = colores.entries.filter { "accent" in it.key.lowercase() && "text" !in it.key.lowercase() }.sortedBy { it.key.length }.firstNotNullOfOrNull { (it.value as? JsonPrimitive)?.content?.let(::color) }
        usar(Tema(
            j.texto("name")!!.take(80), (j.texto("author") ?: "").take(80), j.texto("theme_mode")?.uppercase(), acento,
            busca("wallpapers", j.texto("wallpaper_main"), "main", "bottom"), busca("wallpapers", j.texto("wallpaper_external"), "external", "top"),
            l.filter { it.ruta.startsWith("${raiz}sounds/", true) && it.extension in AUDIOS && it.tamano < 3_000_000 }.associateBy { it.nombre.lowercase() }
        ))
    }

    private val Estaticas = setOf("png", "jpg", "jpeg", "webp", "gif")

    /** #RRGGBB o #AARRGGBB, sin la transparencia. */
    internal fun color(t: String): Int? = t.trim().removePrefix("#").takeIf { it.length == 6 || it.length == 8 }?.takeLast(6)?.toIntOrNull(16)
}
