package com.bisel.launcher

import android.os.Environment
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Datos
import com.bisel.nucleo.Juego
import com.bisel.nucleo.Libretro
import java.io.File
import java.util.concurrent.ConcurrentHashMap

enum class Imagen { PORTADA, FONDO }

/**
 * Dónde buscar la imagen de un juego, por orden: la que se eligió o descargó, junto a las ROMs, en la
 * carpeta de ES-DE, la de RomM y, si no hay ninguna, las miniaturas públicas de Libretro por nombre exacto.
 */
object Caratulas {
    private val extensiones = listOf("png", "jpg", "webp", "jpeg")
    private val fallidas = ConcurrentHashMap.newKeySet<String>()

    /** Cambia cuando merece la pena volver a pedir las imágenes que fallaron. */
    var vuelta by mutableIntStateOf(0)
        private set

    fun reintentar() { if (fallidas.isNotEmpty()) { fallidas.clear(); vuelta++ } }

    private val carpetas = mapOf(
        Imagen.PORTADA to listOf("covers", "cover", "boxart", "box2d", "box2dfront", "images", "miximages"),
        Imagen.FONDO to listOf("fanart", "heroes", "hero", "screenshots", "screenshot", "titlescreens")
    )

    /** Nombres de sistema de ES-DE cuando no coinciden con los nuestros. */
    private val esde = mapOf("3ds" to "n3ds", "vita" to "psvita")

    /** Proporción de la caja original de cada consola, ancho entre alto. */
    private val cajas = mapOf("psx" to 1f, "gba" to 1f, "gb" to 1f, "gbc" to 1f, "nds" to 1.1f, "3ds" to 1.1f, "dreamcast" to 1f, "snes" to 1.4f, "n64" to 1.4f, "switch" to .62f, "psp" to .58f, "ps3" to .87f)

    fun proporcion(a: Ajustes, consola: String?): Float = a.forma.proporcion ?: cajas[consola] ?: .72f

    fun fallo(modelo: Any) { (modelo as? String)?.let(fallidas::add) }

    fun propias(j: Juego, tipo: Imagen) = File(Biblioteca.publica, "media/${esde[j.consola] ?: j.consola}/" + if (tipo == Imagen.PORTADA) "covers" else "fanart")

    fun local(j: Juego, tipo: Imagen): File? {
        val nombre = j.nombreArchivo
        val sistemas = listOfNotNull(esde[j.consola], j.consola).distinct()
        val medios = (listOf("Bisel/media", "ES-DE/downloaded_media", "ES-DE/ES-DE/downloaded_media")).map { File(Environment.getExternalStorageDirectory(), it) }
        val junto = if (j.remoto != null) emptyList() else generateSequence(File(j.ruta).parentFile) { it.parentFile }.take(2).toList()
        return carpetas.getValue(tipo).asSequence().flatMap { c -> medios.asSequence().flatMap { m -> sistemas.map { File(m, "$it/$c") } } + junto.asSequence().flatMap { listOf(File(it, "media/$c"), File(it, c)) } }
            .filter { it.isDirectory }.flatMap { d -> extensiones.asSequence().map { File(d, "$nombre.$it") } }.firstOrNull { it.isFile }
    }

    fun candidatas(j: Juego, tipo: Imagen, datos: Datos?): List<Any> {
        val elegida = if (tipo == Imagen.PORTADA) datos?.portada else datos?.fondo
        val (guardada, remota) = if (elegida?.startsWith("/") == true) File(elegida).takeIf { it.isFile } to null else null to elegida
        val sistema = Consolas.porId(j.consola)?.libretro
        val limpio = j.nombreArchivo.replace(Regex("""[&*/:`<>?\\|"]"""), "_")
        val tipos = if (tipo == Imagen.PORTADA) listOf("Named_Boxarts") else listOf("Named_Snaps", "Named_Titles")
        val publicas = if (sistema == null) emptyList() else tipos.map { Libretro.direccion(sistema, it, "$limpio.png") }
        return listOfNotNull(guardada, local(j, tipo)).distinct() + (listOfNotNull(remota) + publicas).filterNot { it in fallidas }
    }
}
