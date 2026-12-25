package com.bisel.nucleo

import java.io.File
import java.io.RandomAccessFile

/** El número que identifica a un juego de Switch. Peanuts Native y Asterwake encuentran con él el juego que ya tienen preparado, esté donde esté. */
object JuegoSwitch {
    private val enNombre = Regex("""\[([0-9A-F]{16})]""", RegexOption.IGNORE_CASE)

    /** Archivos que esas apps escriben para los frontends: van por su ruta, tal cual. */
    fun preparado(ruta: String) = ruta.substringAfterLast('.').lowercase() in listOf("nup", "nutshell")

    fun numero(ruta: String): String? = enNombre.find(ruta.substringAfterLast('/'))?.groupValues?.get(1)?.uppercase() ?: runCatching { deNsp(File(ruta)) }.getOrNull()

    /** Un .nsp es una lista de archivos, y el nombre de su licencia empieza por el número del juego. */
    internal fun deNsp(f: File): String? {
        if (f.extension.lowercase() !in listOf("nsp", "nsz") || !f.isFile) return null
        RandomAccessFile(f, "r").use { r ->
            fun entero() = Integer.reverseBytes(r.readInt())
            if (r.readInt() != 0x50465330) return null
            val cuantos = entero()
            val nombres = entero()
            if (cuantos !in 1..512 || nombres !in 1..65_536) return null
            r.seek(16L + cuantos * 24L)
            val texto = ByteArray(nombres).also(r::readFully).toString(Charsets.US_ASCII)
            return Regex("""(0[14]00[0-9a-f]{8}[02468ace]000)[0-9a-f]{16}\.tik""", RegexOption.IGNORE_CASE).find(texto)?.groupValues?.get(1)?.uppercase()
        }
    }
}
