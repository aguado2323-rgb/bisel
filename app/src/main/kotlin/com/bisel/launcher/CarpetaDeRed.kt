package com.bisel.launcher

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bisel.nucleo.Escaner
import com.bisel.samba.Compartida
import com.bisel.samba.Samba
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
        return Descarga(f.id(origen), Escaner.titulo(a.nombre.substringBeforeLast('.')), consola, a.nombre, a.tamano, procede = f.nombre, aMedias = { f.aMedias(origen, it) }, descartar = { f.descartar(origen, it) }) { destino, seguir, avance ->
            (conexion()?.takeIf { it.quien == f.quien } ?: f).copiar(origen, destino, seguir, avance)
        }
    }
}
