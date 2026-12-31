package com.bisel.nucleo

import java.io.File
import java.io.RandomAccessFile

/** Los juegos de Xbox 360 que no son un disco: carpetas ya extraídas y lo descargado de su tienda, que no lleva extensión. */
object JuegoXbox360 {
    private val firmas = setOf("CON ", "LIVE", "PIRS")

    /** Juego instalado, disco de la tienda, demo, Arcade y de la comunidad. Lo demás son partidas, perfiles, extras y actualizaciones. */
    private val juegos = setOf(0x4000, 0x7000, 0x80000, 0xD0000, 0x2000000)

    private const val CLASE = 0x344
    private const val NOMBRE = 0x411
    private const val TITULO = 0x1691
    private const val LARGO = 0x80

    /** Lo que arranca un juego extraído en una carpeta. */
    fun ejecutable(carpeta: File): File? = if (!carpeta.isDirectory) null else carpeta.listFiles()?.firstOrNull { it.name.equals("default.xex", true) && it.isFile }

    fun esJuego(f: File): Boolean = leer(f) { r ->
        val firma = ByteArray(4).also(r::readFully).toString(Charsets.US_ASCII)
        if (firma !in firmas) false else { r.seek(CLASE.toLong()); r.readInt() in juegos }
    } ?: false

    /** El título que lleva dentro: el archivo se llama con un número. */
    fun titulo(f: File): String? = leer(f) { r -> texto(r, TITULO) ?: texto(r, NOMBRE) }

    private fun texto(r: RandomAccessFile, donde: Int): String? {
        r.seek(donde.toLong())
        return ByteArray(LARGO).also(r::readFully).toString(Charsets.UTF_16BE).substringBefore('\u0000').trim().ifEmpty { null }
    }

    private fun <T> leer(f: File, que: (RandomAccessFile) -> T): T? = runCatching { RandomAccessFile(f, "r").use(que) }.getOrNull()
}
