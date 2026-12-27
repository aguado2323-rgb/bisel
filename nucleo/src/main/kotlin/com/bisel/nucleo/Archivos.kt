package com.bisel.nucleo

import java.io.File
import java.io.IOException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.BasicFileAttributes
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Lo que Bisel necesita de los archivos para no perder ni pisar nada de nadie. */
object Archivos {
    private val cerrojos = ConcurrentHashMap<String, Any>()

    /** El cambio de un mismo recurso, de uno en uno. */
    fun <T> porTurno(recurso: String, f: () -> T): T = synchronized(cerrojos.getOrPut(recurso) { Any() }, f)

    /** Hay algo con ese nombre, aunque sea un enlace roto. */
    fun hay(f: File): Boolean = Files.exists(f.toPath(), LinkOption.NOFOLLOW_LINKS)

    /** Pone [de] en [destino] solo si allí no hay nada. Falla si no se puede: `renameTo` pisaría y no lo diría. */
    fun publicar(de: File, destino: File) {
        try { Files.move(de.toPath(), destino.toPath()) }
        catch (_: FileAlreadyExistsException) { throw IOException("Ya existe ${destino.name}") }
        catch (e: IOException) { throw IOException("No se puede guardar ${destino.name}", e) }
    }

    /** Pone [de] en lugar de [destino], que es de Bisel. Si falla, sigue estando el de antes. */
    fun sustituir(de: File, destino: File) {
        try { Files.move(de.toPath(), destino.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE) }
        catch (e: IOException) { throw IOException("No se puede guardar ${destino.name}", e) }
    }

    /**
     * Escribe un archivo propio entero o no lo toca. Con [vigente] en falso cuando le llega el turno, no escribe:
     * lo que traía ya es viejo. Devuelve si se ha escrito.
     */
    fun escribir(destino: File, vigente: () -> Boolean = { true }, llenar: (File) -> Unit): Boolean = porTurno(destino.absolutePath) {
        if (!vigente()) return@porTurno false
        destino.parentFile?.mkdirs()
        val parte = File(destino.absoluteFile.parentFile, ".${UUID.randomUUID()}.parte")
        try {
            llenar(parte)
            sustituir(parte, destino)
        } finally { parte.delete() }
        true
    }

    /** Borra una carpeta con lo que tenga. De un enlace quita el enlace, nunca lo que hay al otro lado. */
    fun borrar(f: File) {
        if (!hay(f)) return
        Files.walkFileTree(f.toPath(), object : SimpleFileVisitor<Path>() {
            override fun visitFile(a: Path, x: BasicFileAttributes): FileVisitResult { Files.delete(a); return FileVisitResult.CONTINUE }
            override fun postVisitDirectory(d: Path, e: IOException?): FileVisitResult { if (e != null) throw e; Files.delete(d); return FileVisitResult.CONTINUE }
        })
    }

    /** [nombre] recortado para que con [cola] quepa en lo que admite el disco, sin partir una letra. */
    fun conCola(nombre: String, cola: String): String {
        var n = nombre
        while (n.isNotEmpty() && (n + cola).toByteArray().size > 255) n = n.dropLast(if (n.length > 1 && n.last().isLowSurrogate()) 2 else 1)
        return n + cola
    }

    fun huella(texto: String): String = hex(MessageDigest.getInstance("SHA-256").digest(texto.toByteArray()))

    /** MD5 de un archivo, por trozos: una ROM de 60 MB no tiene que caber en la memoria. */
    fun md5(f: File): String {
        val d = MessageDigest.getInstance("MD5")
        val trozo = ByteArray(128 * 1024)
        f.inputStream().use { e -> while (true) { val n = e.read(trozo); if (n < 0) break; d.update(trozo, 0, n) } }
        return hex(d.digest())
    }

    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
}
