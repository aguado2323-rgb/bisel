package com.bisel.nucleo

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Cómo guarda sus partidas un emulador. Las rutas son relativas al almacenamiento. */
data class ReglaPartidas(
    val rutas: List<String>,
    /** ARCHIVO: un archivo con el nombre de la ROM. CARPETA: carpetas propias de cada juego a cierta profundidad. */
    val modo: Modo = Modo.CARPETA,
    val nivel: Int = 1,
    val extensiones: Set<String> = emptySet()
) {
    enum class Modo { ARCHIVO, CARPETA }
}

/**
 * Partidas de un juego. Bisel no interpreta los formatos de cada emulador: mira qué ha cambiado en su
 * carpeta de partidas mientras se jugaba y eso es lo que copia.
 */
object Partidas {
    private const val MAXIMO = 96L * 1024 * 1024

    /** Marca los archivos que hay antes de jugar, para saber después cuáles son nuevos o distintos. */
    fun foto(raiz: File): Map<String, Long> = archivos(raiz).associate { relativa(raiz, it) to it.lastModified() * 31 + it.length() }

    /** Unidades (archivo o carpeta, relativas a la raíz) que han cambiado desde la foto. */
    fun cambiadas(raiz: File, antes: Map<String, Long>, regla: ReglaPartidas, archivoJuego: String): Set<String> {
        val ahora = foto(raiz)
        return ahora.filter { (ruta, marca) -> antes[ruta] != marca }.keys.mapNotNull { unidad(it, regla, archivoJuego) }.toSet()
    }

    /** Unidad que corresponde al juego sin haber jugado antes. Solo se puede saber si va por nombre de archivo. */
    fun propias(raiz: File, regla: ReglaPartidas, archivoJuego: String): Set<String> =
        if (regla.modo != ReglaPartidas.Modo.ARCHIVO) emptySet() else archivos(raiz).map { relativa(raiz, it) }.filter { unidad(it, regla, archivoJuego) != null }.toSet()

    internal fun unidad(ruta: String, regla: ReglaPartidas, archivoJuego: String): String? {
        if (regla.modo == ReglaPartidas.Modo.ARCHIVO) {
            val nombre = ruta.substringAfterLast('/')
            val vale = nombre.substringBeforeLast('.') == archivoJuego && (regla.extensiones.isEmpty() || nombre.substringAfterLast('.').lowercase() in regla.extensiones)
            return ruta.takeIf { vale }
        }
        val trozos = ruta.split('/')
        return if (trozos.size > regla.nivel) trozos.take(regla.nivel).joinToString("/") else null
    }

    fun existe(raiz: File, unidades: Collection<String>): Boolean = unidades.any { File(raiz, it).exists() }

    /** Empaqueta las unidades en un .zip con rutas relativas a la raíz. */
    fun empaquetar(raiz: File, unidades: Collection<String>): ByteArray {
        val salida = ByteArrayOutputStream()
        var total = 0L
        ZipOutputStream(salida).use { zip ->
            contenido(raiz, unidades).forEach { f ->
                total += f.length()
                if (total > MAXIMO) throw IOException("La partida ocupa demasiado para sincronizarla")
                // Fecha fija: la misma partida da siempre el mismo paquete.
                zip.putNextEntry(ZipEntry(relativa(raiz, f)).apply { time = 315_532_800_000L })
                f.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return salida.toByteArray()
    }

    /** Escribe el paquete en la raíz. Primero se comprueba entero: un .zip dañado o tramposo no toca nada. */
    fun desempaquetar(datos: ByteArray, raiz: File): Set<String> {
        val nuevos = LinkedHashMap<String, ByteArray>()
        var total = 0L
        ZipInputStream(ByteArrayInputStream(datos)).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                if (e.isDirectory) continue
                val nombre = e.name.replace('\\', '/')
                if (nombre.startsWith("/") || nombre.split('/').any { it == ".." || it.isEmpty() } || nombre.contains('\u0000')) throw IOException("El paquete contiene rutas no válidas")
                val bytes = zip.readBytes()
                total += bytes.size
                if (total > MAXIMO) throw IOException("El paquete es demasiado grande")
                nuevos[nombre] = bytes
            }
        }
        if (nuevos.isEmpty()) throw IOException("La partida del servidor no la creó Bisel")
        nuevos.forEach { (nombre, bytes) ->
            val destino = File(raiz, nombre)
            destino.parentFile?.mkdirs()
            val parte = File(destino.path + ".bisel")
            parte.writeBytes(bytes)
            if (destino.exists() && !destino.delete()) { parte.delete(); throw IOException("No se puede escribir ${destino.name}") }
            if (!parte.renameTo(destino)) throw IOException("No se puede escribir ${destino.name}")
        }
        return nuevos.keys
    }

    /** Huella del contenido. Igual huella, misma partida: no hay nada que subir. */
    fun huella(raiz: File, unidades: Collection<String>): String {
        val d = MessageDigest.getInstance("SHA-1")
        contenido(raiz, unidades).forEach { f ->
            d.update(relativa(raiz, f).toByteArray())
            d.update(0)
            f.inputStream().use { e -> val b = ByteArray(64 * 1024); while (true) { val n = e.read(b); if (n < 0) break; d.update(b, 0, n) } }
        }
        return d.digest().joinToString("") { "%02x".format(it) }
    }

    /** Guarda una copia local y conserva las [cuantas] últimas. */
    fun copiar(raiz: File, unidades: Collection<String>, carpeta: File, cuantas: Int = 5, ahora: Long = System.currentTimeMillis()): File? {
        if (!existe(raiz, unidades)) return null
        carpeta.mkdirs()
        val f = File(carpeta, "$ahora.zip")
        f.writeBytes(empaquetar(raiz, unidades))
        carpeta.listFiles()?.filter { it.extension == "zip" }?.sortedByDescending { it.name }?.drop(cuantas)?.forEach { it.delete() }
        return f
    }

    enum class Accion { NADA, SUBIR, BAJAR, PREGUNTAR }

    /**
     * Qué hacer con lo local y lo del servidor. [subida] y [remotaVista] son la huella y la fecha de la
     * última vez que coincidieron en esta consola.
     */
    fun decidir(local: String?, subida: String?, remota: Long?, remotaVista: Long): Accion {
        val haCambiadoAqui = local != null && local != subida
        val haCambiadoAlli = remota != null && remota > remotaVista
        return when {
            haCambiadoAqui && haCambiadoAlli -> Accion.PREGUNTAR
            haCambiadoAqui -> Accion.SUBIR
            haCambiadoAlli -> Accion.BAJAR
            else -> Accion.NADA
        }
    }

    private fun contenido(raiz: File, unidades: Collection<String>): List<File> =
        unidades.flatMap { u -> File(raiz, u).let { if (it.isDirectory) archivos(it) else if (it.isFile) listOf(it) else emptyList() } }.distinctBy { it.path }.sortedBy { relativa(raiz, it) }

    private fun archivos(f: File, fondo: Int = 10): List<File> = f.listFiles()?.flatMap { if (it.isDirectory) (if (fondo > 0) archivos(it, fondo - 1) else emptyList()) else if (it.name.endsWith(".bisel")) emptyList() else listOf(it) } ?: emptyList()

    private fun relativa(raiz: File, f: File) = f.path.removePrefix(raiz.path).trimStart('/').replace('\\', '/')
}
