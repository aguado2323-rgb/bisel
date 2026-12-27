package com.bisel.nucleo

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

object Zip {
    /** Terminación de lo que está a medias. El escáner no lo mira. */
    const val TEMPORAL = ".bisel-tmp"

    /**
     * Extrae en [destino], que solo aparece cuando está completo. Lee el índice del final del archivo:
     * los .zip que RomM genera al vuelo no se pueden leer en orden. [temporal] no puede existir: si hay algo, no es
     * de esta extracción y no se toca.
     *
     * [seguir] se consulta en cada trozo y una última vez justo antes de publicar. A partir de ahí ya no se cancela:
     * o falla el cambio de nombre o el juego está entero en su sitio.
     */
    fun extraer(
        zip: File, destino: File, temporal: File = File(destino.absoluteFile.parentFile, ".${UUID.randomUUID()}$TEMPORAL"),
        abrir: (ZipFile, ZipEntry) -> InputStream = { z, e -> z.getInputStream(e) }, seguir: () -> Boolean = { true }
    ) {
        fun mirar() { if (!seguir()) throw IOException("Descarga cancelada") }
        temporal.parentFile?.mkdirs()
        try { Files.createDirectory(temporal.toPath()) } catch (e: IOException) { throw IOException("No se puede escribir en ${temporal.parentFile?.name}", e) }
        try {
            val raiz = temporal.canonicalPath + File.separator
            ZipFile(zip).use { z ->
                if (!z.entries().hasMoreElements()) throw IOException("El paquete está vacío")
                val trozo = ByteArray(256 * 1024)
                z.entries().asSequence().forEach { e ->
                    val f = File(temporal, e.name)
                    if (!f.canonicalPath.startsWith(raiz)) throw IOException("El paquete contiene rutas no válidas")
                    if (e.isDirectory) f.mkdirs() else {
                        f.parentFile?.mkdirs()
                        abrir(z, e).use { de ->
                            f.outputStream().use { a ->
                                while (true) {
                                    mirar()
                                    val n = de.read(trozo)
                                    if (n < 0) break
                                    a.write(trozo, 0, n)
                                }
                            }
                        }
                        if (e.size >= 0 && f.length() != e.size) throw IOException("El paquete está dañado")
                    }
                }
            }
            mirar()
            Archivos.publicar(temporal, destino)
        } finally {
            runCatching { Archivos.borrar(temporal) }
        }
    }
}
