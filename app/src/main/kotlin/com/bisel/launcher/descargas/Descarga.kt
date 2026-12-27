package com.bisel.launcher.descargas

import com.bisel.nucleo.Espacio
import com.bisel.nucleo.FalloRed
import com.bisel.nucleo.Romm
import java.io.File
import java.io.IOException

/** De dónde viene una descarga. Quien la pide elige el servidor y la cuenta, y se quedan con ella aunque luego se cambien. */
interface Procedencia {
    /** Para enseñarlo. */
    val nombre: String
    /** Lo que ya se tiene de una vez anterior. */
    fun aMedias(destino: File): Long
    /** Olvida lo que hubiera a medias, y solo lo de esta. */
    fun descartar(destino: File)
    fun traer(destino: File, seguir: () -> Boolean, avance: (Long, Long) -> Unit)
}

/**
 * Algo que se está trayendo a la consola, de RomM o de una carpeta de la red.
 *
 * [id] dice cuál es en toda la aplicación: lleva la clase de origen, qué servidor y qué cuenta, y el juego dentro de él. Dos
 * servidores con la misma ruta son dos descargas.
 */
data class Descarga(
    val id: String, val titulo: String, val consola: String, val archivo: String, val total: Long, val varios: Boolean = false, val hecho: Long = 0, val fallo: String? = null,
    /** No ha fallado: falta algo que tenía al pedirla, como la tarjeta o la cuenta. */
    val pausada: Boolean = false,
    val fase: Fase = Fase.ESPERA, val causa: Causa = Causa.OTRA,
    val origen: Procedencia
) {
    enum class Fase { ESPERA, PREPARANDO, BAJANDO, EXTRAYENDO }
    enum class Causa { ESPACIO, CONEXION, CARPETA, CORTE, OTRA }

    /** El servidor del que viene, para enseñarlo. */
    val procede: String get() = origen.nombre

    /** Con el que se guarda en la carpeta de su consola. */
    val enDisco: String get() = Romm.nombreSeguro(archivo)

    /** Nulo si no se sabe cuánto falta: el servidor no lo ha dicho o no se está bajando. */
    val porcentaje: Int? get() = if (fase == Fase.BAJANDO && total > 0) (hecho * 100 / total).toInt().coerceIn(0, 100) else null
    val parte: Float? get() = porcentaje?.let { it / 100f }

    /** Cómo va, en dos o tres palabras. Las mismas en la ficha, en la lista y en la mosca. */
    val estado: String get() = if (fallo != null) when (causa) {
        Causa.ESPACIO -> "Sin espacio"; Causa.CONEXION -> "Sin conexión"; Causa.CARPETA -> "Carpeta no disponible"; Causa.CORTE -> "Se cortó"; Causa.OTRA -> if (pausada) "En pausa" else "Ha fallado"
    } else when (fase) {
        Fase.ESPERA -> "En cola"; Fase.PREPARANDO -> "Preparando"; Fase.BAJANDO -> porcentaje?.let { "Bajando $it %" } ?: "Bajando"; Fase.EXTRAYENDO -> "Extrayendo"
    }

    /** Lo bajado que se perdería al quitarla. Lo que viene en un paquete no se puede continuar: ya se ha tirado al fallar. */
    val seBorraria: Long get() = if (fallo != null && varios) 0 else hecho
}

/** No se puede seguir ahora, pero nada se ha estropeado. */
class Pausa(mensaje: String, val causa: Descarga.Causa = Descarga.Causa.OTRA) : IOException(mensaje)

class SinSitio(mensaje: String) : IOException(mensaje)

/** Por qué ha fallado una descarga y cómo se cuenta. */
internal object Fallos {
    /** Lo que hay que resolver para poder seguir, si se sabe. */
    fun causaDe(x: Throwable): Descarga.Causa = when {
        x is Pausa -> x.causa
        x is SinSitio || Espacio.lleno(x) -> Descarga.Causa.ESPACIO
        x is java.net.UnknownHostException || x is java.net.ConnectException || x is java.net.NoRouteToHostException || x is java.net.SocketTimeoutException -> Descarga.Causa.CONEXION
        x is java.net.SocketException || x is java.net.ProtocolException || x is java.io.EOFException || x is FalloRed && x.codigo == 0 && "cortado" in x.message.orEmpty() -> Descarga.Causa.CORTE
        else -> Descarga.Causa.OTRA
    }

    /** Lo que dice Android de la red o del disco viene en inglés y con direcciones dentro. */
    fun explicar(x: Throwable, causa: Descarga.Causa): String = when {
        causa == Descarga.Causa.CONEXION -> "No se llega al servidor. Revisa la conexión y reinténtalo."
        causa == Descarga.Causa.CORTE && x !is FalloRed -> "La conexión se ha cortado a medias. Al reintentar sigue por donde iba."
        causa == Descarga.Causa.ESPACIO && x !is SinSitio -> "Se ha acabado el sitio mientras se guardaba. Libera espacio y reinténtalo."
        else -> x.message ?: "No se ha podido descargar"
    }
}
