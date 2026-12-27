package com.bisel.nucleo

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

/**
 * Lo que se lleva bajado de [origen] hacia [destino], para poder continuar. Va al lado, con un nombre que sale del
 * origen, y con un sello que dice de quién es, de qué versión y cuánto mide entero. Sin un sello suyo no se toca:
 * si el nombre está cogido por un archivo de otro, se usa el siguiente.
 *
 * [origen] no se guarda, solo su huella. Aun así, no debe llevar claves: cambiarían y no se podría continuar.
 */
class Parcial(val destino: File, origen: String) {
    /** Versión de lo que hay a medias, vacía si el origen no la dice, y tamaño entero, o -1. */
    class Sello(val version: String, val total: Long)

    private val huella = Archivos.huella(origen)
    private val cual = (0..9).map { n -> File(destino.absoluteFile.parentFile, Archivos.conCola(destino.name, ".bisel-${huella.take(12)}" + (if (n == 0) "" else "-$n") + ".parte")) }
        .firstOrNull { f -> if (Archivos.hay(selloDe(f))) leer(f) != null && !java.nio.file.Files.isSymbolicLink(f.toPath()) else !Archivos.hay(f) } ?: throw IOException("No se puede guardar ${destino.name}")

    val datos: File get() = cual
    private val sello get() = selloDe(cual)

    private fun selloDe(f: File) = File(f.path.removeSuffix(".parte") + ".sello")

    private fun leer(f: File): Sello? = selloDe(f).takeIf { it.isFile && it.length() < 4096 }?.readLines()?.takeIf { it.size == 4 && it[0] == CABECERA && it[1] == huella }?.let { l -> l[3].toLongOrNull()?.let { Sello(l[2], it) } }

    val previo: Sello? get() = leer(cual)

    /** Lo que se puede aprovechar si el origen confirma que es la misma versión. */
    val hecho: Long get() = previo?.let { s -> if (s.version.isEmpty()) 0 else datos.length().takeIf { s.total < 0 || it <= s.total } } ?: 0

    /** Vacía lo que hubiera y sella lo que va a llegar. En este orden: nunca quedan datos de antes con un sello nuevo. */
    fun empezar(version: String, total: Long) {
        if (previo != null) RandomAccessFile(datos, "rw").use { it.setLength(0) }
        val v = version.replace('\n', ' ').replace('\r', ' ')
        Archivos.escribir(sello) { it.writeText("$CABECERA\n$huella\n$v\n$total\n") }
    }

    /**
     * Sigue con lo que [otro] dejó a medias, si es de esta misma [version]. Primero el sello: un corte entre medias deja
     * dos sellos y un solo archivo, y la próxima vez se vuelve a intentar.
     */
    fun heredar(otro: Parcial, version: String) {
        val suyo = otro.previo ?: return
        if (version.isEmpty() || suyo.version != version || hecho > 0 || otro.cual == cual) return
        empezar(version, suyo.total)
        Archivos.sustituir(otro.datos, datos)
        otro.sello.delete()
    }

    /** Tira lo que haya, si es suyo. */
    fun tirar() { if (previo != null) { datos.delete(); sello.delete() } }

    /** Está entero: pasa a llamarse como tiene que llamarse, si nadie ha puesto otra cosa allí. */
    fun publicar(total: Long) {
        if (datos.length() != total) throw IOException("La descarga se ha cortado")
        Archivos.publicar(datos, destino)
        sello.delete()
    }

    companion object {
        private const val CABECERA = "bisel 2"
        private val ocupados = HashSet<String>()

        /** Dos a la vez sobre el mismo destino se pisarían. */
        fun <T> conTurno(destino: File, f: () -> T): T {
            val clave = destino.absolutePath
            synchronized(ocupados) { if (!ocupados.add(clave)) throw IOException("${destino.name} ya se está descargando") }
            try { return f() } finally { synchronized(ocupados) { ocupados -= clave } }
        }

        /** Olvida lo que hubiera a medias. Si se ha vuelto a pedir y ya se está bajando, no estorba. */
        fun descartar(destino: File, origen: String) = synchronized(ocupados) { if (destino.absolutePath !in ocupados) runCatching { Parcial(destino, origen).tirar() } }

        fun hecho(destino: File, origen: String): Long = runCatching { Parcial(destino, origen).hecho }.getOrDefault(0)
    }
}
