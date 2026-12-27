package com.bisel.launcher.red

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bisel.launcher.descargas.Descarga
import com.bisel.launcher.descargas.Procedencia
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Escaner
import com.bisel.samba.Compartida
import com.bisel.samba.Samba
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** La carpeta de red que se está mirando. Todo pasa en el hilo de [ambito], menos leer. [conexion] es la de este momento. */
class CarpetaDeRed(private val ambito: CoroutineScope, private val conexion: () -> Compartida?, private val disco: CoroutineDispatcher = Dispatchers.IO, private val alFallar: (Throwable) -> Unit) {
    /** Lo que hay en una carpeta, y de dónde es: la misma ruta en otro servidor es otra carpeta. [entradas] es nulo mientras se lee. */
    class Visto(val fuente: Compartida, val ruta: String, val entradas: List<Samba.Entrada>?)

    private var visto by mutableStateOf<Visto?>(null)
    /** Lo que contesta a una petición que ya no es la última no se enseña, ni aunque se haya vuelto al mismo sitio. */
    private var pedida = 0

    fun leer(ruta: String) {
        val yo = ++pedida
        val f = conexion() ?: return run { visto = null }
        visto = Visto(f, ruta, null)
        ambito.launch {
            val r = withContext(disco) { runCatching { f.listar(ruta) } }
            if (yo != pedida) return@launch
            visto = Visto(f, ruta, r.getOrDefault(emptyList()))
            r.onFailure(alFallar)
        }
    }

    /** Lo que se ve de [ruta], si es de la conexión de ahora. */
    fun de(ruta: String): Visto? = visto?.takeIf { it.ruta == ruta && it.fuente.quien == conexion()?.quien }

    /**
     * Copiar un archivo de [v]. Se queda con el servidor del que se eligió, aunque luego se cambie. Si es el mismo con la
     * contraseña corregida, usa la nueva.
     */
    fun descarga(v: Visto, a: Samba.Entrada, consola: String): Descarga {
        val f = v.fuente
        val origen = if (v.ruta.isEmpty()) a.nombre else "${v.ruta}/${a.nombre}"
        return Descarga(f.id(origen), Escaner.titulo(a.nombre.substringBeforeLast('.')), consola, a.nombre, a.tamano, origen = DeCarpeta(f, origen, conexion))
    }

    /** Las de varios archivos. La consola se deduce de la carpeta en la que están o de su extensión: si no hay manera, ese no va. */
    fun descargas(v: Visto, archivos: List<Samba.Entrada>): List<Descarga> {
        val deCarpeta = v.ruta.split('/').reversed().firstNotNullOfOrNull { Consolas.porCarpeta(it) }
        return archivos.mapNotNull { a -> (deCarpeta ?: Consolas.porExtensionExclusiva(a.nombre.substringAfterLast('.')))?.let { descarga(v, a, it.id) } }
    }
}

/** Un archivo de una carpeta compartida. Si al bajarlo la conexión es la misma con otra contraseña, usa la de ahora. */
private class DeCarpeta(private val f: Compartida, private val ruta: String, private val conexion: () -> Compartida?) : Procedencia {
    override val nombre: String get() = f.nombre
    override fun aMedias(destino: File) = f.aMedias(ruta, destino)
    override fun descartar(destino: File) = f.descartar(ruta, destino)
    override fun traer(destino: File, seguir: () -> Boolean, avance: (Long, Long) -> Unit) = (conexion()?.takeIf { it.quien == f.quien } ?: f).copiar(ruta, destino, seguir, avance)
}
