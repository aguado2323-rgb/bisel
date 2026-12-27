package com.bisel.nucleo

import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Las copias de seguridad de la partida de un juego. Están en una carpeta a la vista, donde puede haber cosas de otros:
 * solo cuentan, y solo se borran, las que se llaman como las de Bisel y se pueden leer enteras.
 */
object Copias {
    class Copia(val archivo: File, /** Tiene nombre de copia de Bisel, pero no se puede recuperar. */ val danada: Boolean) {
        /** La de su nombre, salvo que diga un día que todavía no ha llegado: se hizo con el reloj mal puesto. */
        val fecha: Long get() = numero(archivo)?.takeIf { it <= System.currentTimeMillis() } ?: archivo.lastModified()
    }

    private val propio = Regex("""(\d{1,18})\.zip""")
    private val conFecha = Regex("""\d{13}\.zip""")

    private fun numero(f: File): Long? = propio.matchEntire(f.name)?.groupValues?.get(1)?.toLong()

    /** Leer una copia entera cuesta: de las buenas se recuerda que lo son mientras no cambien. */
    private class Vista(val tamano: Long, val fecha: Long, val ficha: PaquetePartida.Ficha)
    private val vistas = object : LinkedHashMap<String, Vista>(16, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Vista>) = size > 256
    }

    /** Falla si no vale. */
    private fun mirar(f: File): PaquetePartida.Ficha {
        val tamano = f.length()
        val fecha = f.lastModified()
        synchronized(vistas) { vistas[f.path] }?.takeIf { it.tamano == tamano && it.fecha == fecha }?.let { return it.ficha }
        return PaquetePartida.mirar(f).also { synchronized(vistas) { vistas[f.path] = Vista(tamano, fecha, it) } }
    }

    private fun zips(carpeta: File): List<File> = carpeta.listFiles()?.filter { it.extension == "zip" && it.isFile }.orEmpty().sortedWith(compareByDescending<File> { numero(it) ?: -1L }.thenByDescending { it.name })

    /** De la más nueva a la más vieja. Las lee enteras la primera vez: fuera del hilo principal. */
    fun listar(carpeta: File): List<Copia> = zips(carpeta).mapNotNull { f ->
        try { mirar(f); Copia(f, false) } catch (_: NoEsDeBisel) { null } catch (_: IOException) { if (conFecha.matches(f.name)) Copia(f, true) else null }
    }

    /**
     * Guarda [p] y conserva las [cuantas] últimas que se pueden leer. La nueva se prepara aparte y no aparece hasta que se ha
     * comprobado, así que un corte no deja nunca una a medias. [recuperada] es la que se está recuperando: no se borra
     * aunque sea la más vieja. Si falla, las que hubiera siguen como estaban.
     */
    fun guardar(p: PaquetePartida, carpeta: File, temporales: Temporales, cuantas: Int = 10, ahora: Long = System.currentTimeMillis(), recuperada: File? = null): File =
        guardar(p, carpeta, temporales, cuantas, ahora, recuperada, ::escribir) {}

    private fun escribir(p: PaquetePartida, f: File) = FileOutputStream(f).use { s ->
        s.buffered(64 * 1024).let { b -> p.escribir(b); b.flush() }
        // Que esté en el disco antes de darle su nombre: si se va la luz, no queda un archivo vacío que parece una copia.
        s.fd.sync()
    }

    /** Las pruebas ponen otro [escribir] y se meten justo antes de publicar. */
    internal fun guardar(p: PaquetePartida, carpeta: File, temporales: Temporales, cuantas: Int, ahora: Long, recuperada: File?, escribir: (PaquetePartida, File) -> Unit, antes: () -> Unit): File = Archivos.porTurno(carpeta.absolutePath) {
        val f = try {
            carpeta.mkdirs()
            val obra = temporales.abrir(carpeta)
            try {
                val nueva = File(obra, "nueva")
                escribir(p, nueva)
                if (nueva.length() > PaquetePartida.TRANSPORTE || !p.estaEn(nueva)) throw IOException("Lo escrito no es lo que había que escribir")
                antes()
                // Siempre la última, aunque hayan atrasado el reloj o ya haya una de este mismo instante.
                var n = maxOf(ahora, (zips(carpeta).firstOrNull { numero(it) != null && runCatching { mirar(it) }.isSuccess }?.let(::numero) ?: 0L) + 1)
                while (Archivos.hay(File(carpeta, "$n.zip"))) n++
                File(carpeta, "$n.zip").also { Archivos.publicar(nueva, it) }
            } finally { temporales.soltar(obra) }
        } catch (e: IOException) {
            throw IOException(if (Espacio.lleno(e)) "No hay sitio para la copia de seguridad. La partida no se ha tocado." else "No se ha podido guardar la copia de seguridad. La partida no se ha tocado.", e)
        }
        // La copia ya está: que no se pueda borrar una vieja no es motivo para decir que ha fallado.
        runCatching { rotar(p.emulador, carpeta, cuantas, setOfNotNull(f.name, recuperada?.takeIf { it.absoluteFile.parentFile == carpeta.absoluteFile }?.name)) }
        f
    }

    private fun rotar(emulador: String, carpeta: File, cuantas: Int, menos: Set<String>) {
        val suyas = zips(carpeta).filter { numero(it) != null }
        if (suyas.size <= cuantas) return
        suyas.filter { f -> runCatching { mirar(f) }.getOrNull()?.emulador == emulador }.drop(cuantas).filter { it.name !in menos }.forEach { f -> if (f.delete()) synchronized(vistas) { vistas -= f.path } }
    }
}
