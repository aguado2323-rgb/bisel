package com.bisel.nucleo

import java.io.File
import java.io.IOException
import java.util.zip.ZipFile

object Zip {
    /** Terminación de lo que está a medias. El escáner no lo mira. */
    const val TEMPORAL = ".bisel-tmp"

    /**
     * Extrae en [destino], que solo aparece cuando está completo. Lee el índice del final del archivo:
     * los .zip que RomM genera al vuelo no se pueden leer en orden.
     */
    fun extraer(zip: File, destino: File, seguir: () -> Boolean = { true }) {
        val temporal = File(destino.path + TEMPORAL)
        temporal.deleteRecursively()
        val raiz = temporal.canonicalPath + File.separator
        try {
            ZipFile(zip).use { z ->
                if (!z.entries().hasMoreElements()) throw IOException("El paquete está vacío")
                z.entries().asSequence().forEach { e ->
                    val f = File(temporal, e.name)
                    if (!f.canonicalPath.startsWith(raiz)) throw IOException("El paquete contiene rutas no válidas")
                    if (e.isDirectory) f.mkdirs() else {
                        f.parentFile?.mkdirs()
                        if (!seguir()) throw IOException("Descarga cancelada")
                        z.getInputStream(e).use { de -> f.outputStream().use { de.copyTo(it, 256 * 1024) } }
                        if (e.size >= 0 && f.length() != e.size) throw IOException("El paquete está dañado")
                    }
                }
            }
            if (destino.exists()) throw IOException("Ya existe ${destino.name}")
            if (!temporal.renameTo(destino)) throw IOException("No se puede guardar ${destino.name}")
        } finally {
            temporal.deleteRecursively()
        }
    }
}
