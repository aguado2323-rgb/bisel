package com.bisel.launcher.respuesta

import java.io.File

/**
 * Los sonidos que trae un tema, en [carpeta]. Mientras estén ahí sustituyen a los de Bisel, cada uno al suyo. Quitarlos no
 * los borra: se apartan al lado y se pueden volver a poner. No hay ningún ajuste que guardar, así que tampoco nada que migrar.
 */
class SonidosDelTema(val carpeta: File) {
    private val apartados: List<File>
        get() = carpeta.parentFile?.listFiles { f -> f.isDirectory && f.name.startsWith(PREFIJO) && f.list()?.isNotEmpty() == true }.orEmpty().sortedBy { numero(it.name) }

    val puestos: Boolean get() = carpeta.list()?.isNotEmpty() == true
    val guardados: Boolean get() = apartados.isNotEmpty()

    /** Vuelven los de Bisel. Si no se han podido apartar, siguen puestos. */
    fun quitar(): Boolean = !puestos || carpeta.renameTo(libre())

    /** Vuelven los últimos que se quitaron. Si hay otros puestos, esos se apartan. */
    fun volverAPoner(): Boolean {
        val ultimos = apartados.lastOrNull() ?: return false
        if (!quitar()) return false
        carpeta.delete()
        return ultimos.renameTo(carpeta)
    }

    /** Un número por encima de todos los que hay: así el último siempre es el más reciente. */
    private fun libre(): File {
        val n = carpeta.parentFile?.list().orEmpty().filter { it.startsWith(PREFIJO) }.maxOfOrNull { numero(it) } ?: 0
        return File(carpeta.parentFile, "$PREFIJO ${n + 1}")
    }

    private fun numero(nombre: String) = nombre.removePrefix(PREFIJO).trim().toIntOrNull() ?: 0

    private companion object { const val PREFIJO = "sonidos guardados" }
}
