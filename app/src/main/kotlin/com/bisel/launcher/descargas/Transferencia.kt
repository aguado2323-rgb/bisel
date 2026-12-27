package com.bisel.launcher.descargas

import com.bisel.nucleo.Archivos
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Espacio
import com.bisel.nucleo.Temporales
import com.bisel.nucleo.Zip
import java.io.File
import java.io.IOException

/** La raíz es la carpeta elegida en Bisel: si falta, se ha quitado la tarjeta. */
class Lugar(val raiz: File, val carpeta: File)

/** Bajar una cosa a su carpeta: el sitio, el espacio, el paquete y los restos. No sabe de colas, de pantallas ni de avisos, y ocupa el hilo que la llama. */
class Transferencia(private val temporales: Temporales, private val libre: (File) -> Long) {
    sealed interface Paso {
        /** [total] es cero si el servidor no lo dice. */
        class Baja(val hecho: Long, val total: Long) : Paso
        object Extrae : Paso
    }

    /** La carpeta de esa consola que ya exista o, si no hay, una nueva en la primera raíz. */
    fun lugar(consola: String, raices: List<String>): Lugar {
        raices.map(::File).firstOrNull { Consolas.porCarpeta(it.name)?.id == consola }?.let { return Lugar(it, it) }
        raices.forEach { r -> File(r).listFiles()?.firstOrNull { it.isDirectory && Consolas.porCarpeta(it.name)?.id == consola }?.let { return Lugar(File(r), it) } }
        val r = File(raices.firstOrNull() ?: throw IOException("Elige antes una carpeta de ROMs"))
        return Lugar(r, File(r, consola))
    }

    /** Lo deja en su sitio o lanza por qué no. Cancelar después de que esté en su sitio llega tarde: el juego se queda. */
    fun bajar(d: Descarga, l: Lugar, seguir: () -> Boolean, avance: (Paso) -> Unit) {
        fun puesta() { if (!l.raiz.isDirectory) throw Pausa("Falta la tarjeta o la carpeta donde se iba a guardar. Ponla y reinténtalo.", Descarga.Causa.CARPETA) }
        puesta()
        l.carpeta.mkdirs()
        val final = File(l.carpeta, d.enDisco)
        if (Archivos.hay(final)) throw IOException("Ya hay un ${final.name} en la carpeta de esa consola")
        try {
            // Los .zip que RomM hace al vuelo no se pueden continuar: van en una carpeta de trabajo que se tira siempre.
            if (d.varios) {
                val obra = temporales.abrir(l.carpeta)
                try {
                    val paquete = File(obra, "paquete.zip")
                    traer(d, l, paquete, 0, seguir, avance)
                    // Con un juego de varios discos puede tardar más que la propia descarga.
                    avance(Paso.Extrae)
                    Zip.extraer(paquete, final, File(obra, "dentro"), seguir = seguir)
                } finally { temporales.soltar(obra) }
            } else traer(d, l, final, d.origen.aMedias(final), seguir, avance)
        } catch (e: Exception) {
            // Si se ha cortado, se podrá continuar; si se ha cancelado, no queda nada ocupando sitio.
            if (!seguir()) d.origen.descartar(final) else if (e !is Pausa) puesta()
            throw e
        }
    }

    private fun traer(d: Descarga, l: Lugar, destino: File, aMedias: Long, seguir: () -> Boolean, avance: (Paso) -> Unit) {
        val hay = libre(l.carpeta)
        Espacio.falta(d.total, d.varios, aMedias, hay)?.let { hace ->
            throw SinSitio(if (d.total > 0) "No hay sitio: hacen falta ${Descargas.tamano(Descargas.redondo(hace, true))} y quedan ${Descargas.tamano(Descargas.redondo(hay, false))}" else "No hay sitio: el servidor no dice cuánto ocupa y solo quedan ${Descargas.tamano(Descargas.redondo(hay, false))}")
        }
        var ultimo = 0L
        d.origen.traer(destino, seguir) { hecho, total ->
            val ahora = System.currentTimeMillis()
            if (ahora - ultimo > 250) { ultimo = ahora; avance(Paso.Baja(hecho, total)) }
        }
    }
}
