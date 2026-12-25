package com.bisel.launcher

import android.net.Uri
import android.os.Environment
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Juego
import java.io.File
import java.util.concurrent.ConcurrentHashMap

enum class Imagen { PORTADA, FONDO }

/**
 * Dónde buscar la imagen de un juego, por orden: junto a las ROMs, en la carpeta de ES-DE y, si no
 * está, en las miniaturas públicas de Libretro, que no piden cuenta pero exigen el nombre exacto.
 */
object Caratulas {
    private val extensiones = listOf("png", "jpg", "webp", "jpeg")
    private val fallidas = ConcurrentHashMap.newKeySet<String>()

    private val carpetas = mapOf(
        Imagen.PORTADA to listOf("covers", "cover", "boxart", "box2d", "box2dfront", "images", "miximages"),
        Imagen.FONDO to listOf("fanart", "heroes", "hero", "screenshots", "screenshot", "titlescreens")
    )

    /** Nombres de sistema de ES-DE cuando no coinciden con los nuestros. */
    private val esde = mapOf("3ds" to "n3ds", "vita" to "psvita", "psx" to "psx")

    fun fallo(modelo: Any) { (modelo as? String)?.let(fallidas::add) }

    fun candidatas(juego: Juego, tipo: Imagen): List<Any> {
        val nombre = juego.nombreArchivo
        val sistemas = listOfNotNull(esde[juego.consola], juego.consola).distinct()
        val medios = listOf("ES-DE/downloaded_media", "ES-DE/ES-DE/downloaded_media").map { File(Environment.getExternalStorageDirectory(), it) }
        val junto = generateSequence(File(juego.ruta).parentFile) { it.parentFile }.take(2).toList()
        val locales = carpetas.getValue(tipo).flatMap { c ->
            medios.flatMap { m -> sistemas.map { File(m, "$it/$c") } } + junto.flatMap { listOf(File(it, "media/$c"), File(it, c)) }
        }.flatMap { d -> extensiones.map { File(d, "$nombre.$it") } }.filter { it.isFile }

        val sistema = Consolas.porId(juego.consola)?.libretro ?: return locales
        val limpio = nombre.replace(Regex("""[&*/:`<>?\\|"]"""), "_")
        val tipos = if (tipo == Imagen.PORTADA) listOf("Named_Boxarts") else listOf("Named_Snaps", "Named_Titles")
        val remotas = tipos.map { "https://thumbnails.libretro.com/${Uri.encode(sistema)}/$it/${Uri.encode(limpio)}.png" }.filterNot { it in fallidas }
        return locales + remotas
    }
}
