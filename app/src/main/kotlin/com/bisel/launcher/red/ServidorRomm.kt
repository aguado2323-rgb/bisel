package com.bisel.launcher.red

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bisel.launcher.descargas.Pausa
import com.bisel.launcher.descargas.Procedencia
import com.bisel.nucleo.CuentaRomm
import com.bisel.nucleo.FalloRed
import com.bisel.nucleo.JuegoRomm
import com.bisel.nucleo.Romm
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** La cuenta de RomM de este momento. [quien] la distingue de las demás y no es ninguna clave. */
class CuentaDeRomm(val quien: String, val romm: Romm)

/** Un juego de RomM, con la cuenta con la que se pidió. */
class DeRomm(private val j: JuegoRomm, private val suya: CuentaDeRomm?, private val ahora: () -> CuentaDeRomm?) : Procedencia {
    override val nombre: String get() = "RomM"
    override fun aMedias(destino: File): Long = suya?.romm?.aMedias(j, destino) ?: 0
    override fun descartar(destino: File) { suya?.romm?.descartar(j, destino) }
    override fun traer(destino: File, seguir: () -> Boolean, avance: (Long, Long) -> Unit) {
        val cuenta = ahora()
        if (suya == null) throw FalloRed("RomM no está conectado")
        // El mismo número en otro servidor es otro juego.
        if (cuenta == null || cuenta.quien != suya.quien) throw Pausa("Se pidió con otra cuenta de RomM. Vuelve a conectarla y reinténtalo, o quita la descarga.")
        cuenta.romm.descargar(j, destino, seguir, avance)
    }
}

/** Conectarse a RomM y olvidarlo. Las claves solo se escriben desde aquí. */
class ServidorRomm(
    private val ambito: CoroutineScope, private val leer: (String) -> String, private val poner: (String, String) -> Unit,
    /** Pide un código al servidor de esa dirección para el aparato que se le dice. */
    private val pedirCodigo: (url: String, aparato: String) -> Romm.Companion.Emparejamiento,
    private val usuario: (CuentaRomm) -> String = { Romm(it).usuario() },
    private val disco: CoroutineDispatcher = Dispatchers.IO, private val reloj: () -> Long = System::currentTimeMillis
) {
    var emparejando by mutableStateOf<Romm.Companion.Emparejamiento?>(null)
        private set
    private var aprobacion: Job? = null

    /** Espera a que lo aprueben. [alAcabar] recibe el saludo o el fallo, y nada si se deja antes. */
    fun aprobar(url: String, alAcabar: (Result<String>) -> Unit) {
        dejar()
        aprobacion = ambito.launch {
            val r = runCatching {
                val m = withContext(disco) { pedirCodigo(url, aparato()) }
                emparejando = m
                esperar(m)
            }
            r.exceptionOrNull()?.let { if (it is CancellationException) throw it }
            aprobacion = null
            alAcabar(r)
        }
    }

    private suspend fun esperar(m: Romm.Companion.Emparejamiento): String {
        while (reloj() < m.caduca) {
            delay(m.cada)
            // Que se caiga la red un momento no es motivo para empezar de nuevo.
            val c = withContext(disco) { runCatching { m.respuesta() }.getOrElse { if (it is IOException && it !is FalloRed) null else throw it } } ?: continue
            return withContext(disco) { guardar(c) }
        }
        throw FalloRed("El código ha caducado. Pide otro.")
    }

    /** Se ha salido de la página del código. */
    fun dejar() { aprobacion?.cancel(); aprobacion = null; emparejando = null }

    private fun aparato(): String = leer("aparato").ifEmpty { "bisel-${UUID.randomUUID()}".also { poner("aparato", it) } }

    /** Se guarda la clave después de haber leído la biblioteca con ella. El nombre es opcional: hay claves sin ese permiso. */
    fun guardar(c: CuentaRomm, nombre: String? = null): String {
        val n = nombre ?: runCatching { usuario(c) }.getOrDefault("")
        poner("romm.url", c.url); poner("romm.usuario", n); poner("romm.acceso", c.acceso)
        return if (n.isEmpty()) "RomM conectado" else "Hola, $n"
    }

    fun olvidar() { poner("romm.url", ""); poner("romm.acceso", ""); poner("romm.usuario", "") }
}
