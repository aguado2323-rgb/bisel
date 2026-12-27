package com.bisel.nucleo

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.UUID

/**
 * Las carpetas de trabajo que Bisel crea junto a las ROMs. Que un nombre acabe como los suyos no dice que sea suyo:
 * antes de crear una se apunta en [registro], que está en la carpeta privada, y dentro lleva la misma marca. Solo se
 * limpia lo que está apuntado, tiene su marca y no es de un trabajo en curso.
 */
class Temporales(private val registro: File, private val antesDeBorrar: (File) -> Unit = {}) {
    private val vivas = HashSet<String>()

    /** Crea una carpeta de trabajo en [junto], con un nombre que nunca se repite. Hay que devolverla con [soltar]. */
    @Synchronized
    fun abrir(junto: File): File {
        val marca = UUID.randomUUID().toString()
        val f = File(junto.canonicalFile, ".$marca${Zip.TEMPORAL}")
        // Primero se apunta: un corte entre las dos cosas deja un apunte de más, no una carpeta sin dueño.
        guardar(leer() + (f.path to marca))
        vivas += f.path
        try {
            Files.createDirectory(f.toPath())
            File(f, MARCA).writeText(marca)
        } catch (e: Exception) {
            soltar(f)
            throw IOException("No se puede escribir en ${junto.name}", e)
        }
        return f
    }

    /** El trabajo ha terminado, bien o mal. Si no se puede borrar, sigue apuntada y se intentará en otra limpieza. */
    fun soltar(f: File) {
        val marca = synchronized(this) { leer()[f.path] } ?: return
        val hecho = runCatching { quitar(f, marca) }.getOrDefault(false)
        synchronized(this) {
            vivas -= f.path
            if (hecho) runCatching { guardar(leer() - f.path) }
        }
    }

    /** Quita lo que un cierre dejó a medias. Lo que empiece mientras tanto tiene otro nombre y no entra. */
    fun limpiar() {
        val abandonadas = synchronized(this) { leer().filterKeys { it !in vivas } }
        val hechas = abandonadas.filter { (ruta, marca) -> runCatching { quitar(File(ruta), marca) }.getOrDefault(false) }
        if (hechas.isNotEmpty()) synchronized(this) { runCatching { guardar(leer() - hechas.keys) } }
    }

    /** Verdadero si ya no hay nada que hacer con ella. */
    private fun quitar(f: File, marca: String): Boolean {
        // Sin la tarjeta no se sabe si sigue ahí: se deja apuntada.
        if (f.parentFile?.isDirectory != true) return false
        if (!Archivos.hay(f)) return true
        // Un enlace, o una carpeta que no lleva la marca, no es la que se creó: ya no es asunto de Bisel.
        if (Files.isSymbolicLink(f.toPath()) || f.canonicalPath != f.path || !f.isDirectory) return true
        val suya = File(f, MARCA)
        if (f.list()?.isEmpty() != true && (Files.isSymbolicLink(suya.toPath()) || !suya.isFile || suya.readText() != marca)) return true
        antesDeBorrar(f)
        // La marca, la última: si se corta a mitad, se sigue sabiendo de quién es.
        f.listFiles()?.filter { it.name != MARCA }?.forEach(Archivos::borrar)
        Archivos.borrar(f)
        return true
    }

    private fun leer(): Map<String, String> = if (!registro.isFile) emptyMap() else registro.readLines().mapNotNull { l -> l.split('\t').takeIf { it.size == 2 }?.let { it[1] to it[0] } }.toMap()

    private fun guardar(m: Map<String, String>) { Archivos.escribir(registro) { p -> p.writeText(m.entries.joinToString("") { "${it.value}\t${it.key}\n" }) } }

    companion object { const val MARCA = ".bisel-marca" }
}
