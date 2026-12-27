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

/** Lo que se ha traído no es lo que tenía que ser: una página de error con nombre de imagen, un archivo a medias. */
class Ilegible(mensaje: String = "Ese archivo no se puede leer") : IOException(mensaje)

/**
 * Cambia una imagen o un modelo elegido sin perder el de antes si algo falla. Primero [preparar] deja el nuevo entero junto
 * al viejo; cuando ya se ha guardado que el bueno es ese, [retirar] quita los demás. [suyo] dice qué nombres son del
 * mismo recurso. Los cambios de un recurso van de uno en uno: lo cuida quien llama.
 */
class Recambio(private val carpeta: File, private val temporales: Temporales, private val ahora: () -> Long = System::currentTimeMillis, private val suyo: (String) -> Boolean) {
    /**
     * [nombre] recibe un número mayor que el de cualquiera que hubiera: dos en el mismo instante no se llaman igual.
     * [antes] deja puesto lo que tenga que estar cuando el nuevo aparezca.
     */
    fun preparar(nombre: (Long) -> String, vale: (File) -> Unit = {}, antes: (Long) -> Unit = {}, llenar: (File) -> Unit): File {
        carpeta.mkdirs()
        val obra = temporales.abrir(carpeta)
        try {
            val nuevo = File(obra, "nuevo")
            llenar(nuevo)
            if (!nuevo.isFile || nuevo.length() == 0L) throw Ilegible()
            vale(nuevo)
            return Archivos.porTurno(carpeta.absolutePath) {
                val n = maxOf(ahora(), (mios().maxOfOrNull { numero(it.name) } ?: 0) + 1)
                antes(n)
                File(carpeta, nombre(n)).also { Archivos.publicar(nuevo, it) }
            }
        } finally { temporales.soltar(obra) }
    }

    /** Quita los demás, salvo los que [usado] diga que alguien necesita todavía. */
    fun retirar(menos: File, usado: (File) -> Boolean = { false }) { mios().filter { it.name != menos.name && !usado(it) }.forEach { it.delete() } }

    private fun mios() = carpeta.listFiles()?.filter { it.isFile && suyo(it.name) }.orEmpty()

    companion object {
        fun numero(nombre: String): Long = Regex("""(\d{1,18})\.[^.]+$""").find(nombre)?.groupValues?.get(1)?.toLong() ?: 0

        /** El que vale si un cierre ha dejado dos: el último, y a igual fecha, el del número mayor. */
        fun ultimo(l: Iterable<File>): File? = l.maxWithOrNull(compareBy({ it.lastModified() }, { numero(it.name) }))
    }
}

/** Los modelos 3D de una consola: el `.glb` y, al lado y con el mismo nombre, de quién es. */
object Modelos {
    fun poner(carpeta: File, temporales: Temporales, credito: String, ahora: () -> Long = System::currentTimeMillis, traer: (File) -> Unit): File {
        val r = Recambio(carpeta, temporales, ahora) { it.endsWith(".glb") }
        var suyo: File? = null
        // El crédito va por delante: un modelo no se ve nunca con el autor de otro.
        val f = try {
            r.preparar({ "modelo-$it.glb" }, { if (!Sketchfab.vale(it)) throw Ilegible("Ese archivo no es un modelo GLB o pasa de 80 MB") }, { n -> suyo = File(carpeta, "modelo-$n.txt").also { t -> Archivos.escribir(t) { it.writeText(credito) } } }, traer)
        } catch (e: Exception) { suyo?.delete(); throw e }
        val sobran = carpeta.listFiles()?.filter { it.extension == "glb" && it != f }.orEmpty()
        r.retirar(f)
        sobran.filter { !it.exists() }.forEach { nota(it).delete() }
        File(carpeta, "credito.txt").delete()
        return f
    }

    fun elegido(carpeta: File): File? = Recambio.ultimo(carpeta.listFiles { f -> f.extension.lowercase() == "glb" }.orEmpty().asList())

    /** Los que se pusieron con una versión anterior comparten un solo archivo. */
    fun credito(modelo: File): String = runCatching { (nota(modelo).takeIf { it.isFile } ?: File(modelo.parentFile, "credito.txt")).readText() }.getOrDefault("")

    private fun nota(modelo: File) = File(modelo.parentFile, modelo.nameWithoutExtension + ".txt")
}

/** Si cabe lo que se va a descargar. */
object Espacio {
    /** Lo que se deja libre siempre, para que la consola siga funcionando. */
    const val MARGEN = 64L * 1024 * 1024

    /** Lo que ha fallado es que no cabía más. */
    fun lleno(x: Throwable): Boolean = generateSequence(x) { it.cause }.any { "ENOSPC" in it.message.orEmpty() || "No space left" in it.message.orEmpty() }

    /**
     * Lo que tiene que haber libre, o nulo si ya lo hay. De un paquete caben a la vez el .zip y lo que lleva dentro. De una
     * descarga a medias, [aMedias] ya está en el disco. Sin saber el tamaño ([total] a cero) solo se puede exigir el margen.
     */
    fun falta(total: Long, varios: Boolean, aMedias: Long, libre: Long): Long? {
        val resto = if (total <= 0) 0 else if (varios) total * 2 else (total - aMedias).coerceAtLeast(0)
        return (resto + MARGEN).takeIf { libre < it }
    }
}
