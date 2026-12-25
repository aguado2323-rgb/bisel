package com.bisel.launcher

import android.os.Environment
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.setValue
import com.bisel.nucleo.Arte
import com.bisel.nucleo.Consola as ConsolaJuegos
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Datos
import com.bisel.nucleo.DibujosLibretro
import com.bisel.nucleo.Juego
import com.bisel.nucleo.Libretro
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Dónde buscar cada imagen, por orden: la que se eligió o descargó, junto a las ROMs, en la carpeta de
 * ES-DE, la de RomM y, si no hay ninguna, las miniaturas públicas de Libretro por nombre exacto.
 */
object Caratulas {
    val extensiones = listOf("png", "jpg", "webp", "jpeg")
    private val fallidas = ConcurrentHashMap.newKeySet<String>()

    /** Cambia cuando merece la pena volver a pedir las imágenes que fallaron. */
    var vuelta by mutableIntStateOf(0)
        private set

    fun reintentar() { if (fallidas.isNotEmpty()) { fallidas.clear(); vuelta++ } }

    private val carpetas = mapOf(
        Arte.PORTADA to listOf("covers", "cover", "boxart", "box2d", "box2dfront", "images", "miximages"),
        Arte.FONDO to listOf("fanart", "heroes", "hero"),
        Arte.LOGO to listOf("marquees", "marquee", "logos", "logo", "wheel", "wheels"),
        Arte.ICONO to listOf("icons", "icon")
    )

    /** Nombres de sistema de ES-DE cuando no coinciden con los nuestros. */
    private val esde = mapOf("3ds" to "n3ds", "vita" to "psvita")

    /** Proporción de la caja original de cada consola, ancho entre alto. */
    private val cajas = mapOf("psx" to 1f, "gba" to 1f, "gb" to 1f, "gbc" to 1f, "nds" to 1.1f, "3ds" to 1.1f, "dreamcast" to 1f, "snes" to 1.4f, "n64" to 1.4f, "switch" to .62f, "psp" to .58f, "ps3" to .87f)

    /** Los iconos son cuadrados y los fondos y logos, anchos, se elija la forma que se elija para las carátulas. */
    fun proporcion(a: Ajustes, consola: String?): Float = when (a.imagenJuegos) {
        Arte.ICONO -> a.forma.proporcion?.takeIf { it <= 1f } ?: 1f
        Arte.FONDO -> 1.9f
        Arte.LOGO -> 1.7f
        Arte.PORTADA -> a.forma.proporcion ?: cajas[consola] ?: .72f
    }

    fun fallo(modelo: Any) { (modelo as? String)?.let(fallidas::add) }

    /** Carpeta de Bisel con todo lo de los juegos de esa consola. */
    fun raiz(j: Juego) = File(Biblioteca.publica, "media/${esde[j.consola] ?: j.consola}")

    fun propias(j: Juego, arte: Arte) = File(raiz(j), arte.carpeta)

    /** Dónde puede haber archivos de esas clases para un juego: en Bisel, en ES-DE y junto a las ROMs. */
    fun donde(j: Juego, clases: List<String>): Sequence<File> {
        val sistemas = listOfNotNull(esde[j.consola], j.consola).distinct()
        val medios = (listOf("Bisel/media", "ES-DE/downloaded_media", "ES-DE/ES-DE/downloaded_media")).map { File(Environment.getExternalStorageDirectory(), it) }
        val junto = if (j.remoto != null || j.consola == Consolas.ANDROID) emptyList() else generateSequence(File(j.ruta).parentFile) { it.parentFile }.take(2).toList()
        return clases.asSequence().flatMap { c -> medios.asSequence().flatMap { m -> sistemas.map { File(m, "$it/$c") } } + junto.asSequence().flatMap { listOf(File(it, "media/$c"), File(it, c)) } }
            .filter { it.isDirectory }
    }

    fun local(j: Juego, arte: Arte): File? = enCarpetas(j, carpetas.getValue(arte))

    private fun enCarpetas(j: Juego, clases: List<String>): File? = donde(j, clases).flatMap { d -> extensiones.asSequence().map { File(d, "${j.nombreArchivo}.$it") } }.firstOrNull { it.isFile }

    /** Capturas de pantalla: las guardadas, la que diga la ficha y las públicas de Libretro. */
    fun capturas(j: Juego, datos: Datos?): List<Any> {
        val propia = datos?.captura
        val limpio = j.nombreArchivo.replace(Regex("""[&*/:`<>?\\|"]"""), "_")
        val publicas = Consolas.porId(j.consola)?.libretro?.let { s -> listOf("Named_Snaps", "Named_Titles").map { Libretro.direccion(s, it, "$limpio.png") } }.orEmpty()
        return listOfNotNull(propia?.takeIf { it.startsWith("/") }?.let(::File)?.takeIf { it.isFile }, enCarpetas(j, listOf("screenshots", "screenshot", "titlescreens"))).distinct() +
            (listOfNotNull(propia?.takeIf { it.startsWith("http") }) + publicas).filterNot { it in fallidas }
    }

    fun candidatas(j: Juego, arte: Arte, datos: Datos?): List<Any> {
        val elegida = datos?.de(arte)
        val (guardada, remota) = if (elegida?.startsWith("/") == true) File(elegida).takeIf { it.isFile } to null else null to elegida
        val sistema = Consolas.porId(j.consola)?.libretro
        val limpio = j.nombreArchivo.replace(Regex("""[&*/:`<>?\\|"]"""), "_")
        val tipos = when (arte) { Arte.PORTADA -> listOf("Named_Boxarts"); Arte.LOGO -> listOf("Named_Logos"); Arte.FONDO, Arte.ICONO -> emptyList() }
        val publicas = if (sistema == null) emptyList() else tipos.map { Libretro.direccion(sistema, it, "$limpio.png") }
        return listOfNotNull(guardada, local(j, arte)).distinct() + (listOfNotNull(remota) + publicas).filterNot { it in fallidas }
    }

    // Consolas

    /** Imágenes de consolas guardadas, por "consola/clase". Se leen del disco al arrancar y tras cada cambio. */
    private val deConsolas = mutableStateMapOf<String, File>()

    const val FOTO = "foto"

    fun carpetaConsola(id: String) = File(Biblioteca.publica, "media/consolas/$id")

    /**
     * Cada consola tiene su carpeta en Bisel/media/consolas. Lo que haya en covers, fanart, marquees o icons
     * lo ha puesto el usuario; lo que empieza por "auto" lo ha descargado Bisel.
     */
    fun leerConsolas(): Map<String, File> = buildMap {
        Consolas.todas.forEach { c ->
            File(carpetaConsola(c.id), "3d").listFiles { f -> f.extension.lowercase() == "glb" }.orEmpty().maxByOrNull { it.lastModified() }?.let { put("${c.id}/3d", it) }
            Arte.entries.forEach { arte ->
                val todos = File(carpetaConsola(c.id), arte.carpeta).listFiles { f -> f.isFile && (f.extension.lowercase() in extensiones || f.extension.lowercase() == "gif") }.orEmpty()
                todos.filter { !it.name.startsWith("auto") }.maxByOrNull { it.lastModified() }?.let { put("${c.id}/${arte.name}", it) }
                todos.firstOrNull { it.name.startsWith("auto") }?.let { put("${c.id}/auto/${arte.name}", it) }
            }
        }
    }

    fun ponerConsolas(m: Map<String, File>) { (deConsolas.keys - m.keys).forEach(deConsolas::remove); deConsolas.putAll(m) }

    fun elegidaConsola(id: String, arte: Arte): File? = deConsolas["$id/${arte.name}"]

    /** Si se ha elegido una imagen para una consola, se usa aunque las demás enseñen carátulas de juegos. */
    fun modo(id: String, a: Ajustes): ImagenConsola = if (a.imagenConsolas == ImagenConsola.JUEGOS && elegidaConsola(id, Arte.PORTADA) != null) ImagenConsola.DIBUJO else a.imagenConsolas

    /** De qué imagen sale cada forma de enseñar una consola. */
    fun arte(como: ImagenConsola): Arte = when (como) { ImagenConsola.LOGO -> Arte.LOGO; ImagenConsola.ICONO -> Arte.ICONO; else -> Arte.PORTADA }

    fun conIcono(id: String, a: Ajustes): Boolean = Consolas.porId(id) != null && (elegidaConsola(id, Arte.ICONO) != null || a.imagenConsolas == ImagenConsola.DIBUJO || a.imagenConsolas == ImagenConsola.FOTO)

    /** Modelo 3D de una consola, si se le ha puesto uno. */
    fun modelo(id: String): File? = deConsolas["$id/3d"]

    fun autoConsola(id: String, arte: Arte): File? = deConsolas["$id/auto/${arte.name}"]

    /** Lo que se puede enseñar de una consola, de más a menos preferible. */
    fun candidatas(consola: ConsolaJuegos, arte: Arte, a: Ajustes, foto: Boolean = a.imagenConsolas == ImagenConsola.FOTO): List<Any> {
        val dibujo = DibujosLibretro.url(consola, a.dibujo)
        val auto = autoConsola(consola.id, arte)
        return (listOfNotNull(elegidaConsola(consola.id, arte)) + when (arte) {
            Arte.PORTADA -> if (foto) listOfNotNull(auto, dibujo) else listOfNotNull(dibujo)
            Arte.ICONO -> listOfNotNull(dibujo)
            Arte.LOGO, Arte.FONDO -> listOfNotNull(auto)
        }).filterNot { it in fallidas }
    }
}
