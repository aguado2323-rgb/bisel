package com.bisel.launcher

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bisel.nucleo.Archivos
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Espacio
import com.bisel.nucleo.FalloRed
import com.bisel.nucleo.JuegoRomm
import com.bisel.nucleo.Romm
import com.bisel.nucleo.Temporales
import com.bisel.nucleo.Zip
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Algo que se está trayendo a la consola, de RomM o de una carpeta de la red. */
data class Descarga(
    val id: String, val titulo: String, val consola: String, val archivo: String, val total: Long, val varios: Boolean = false, val hecho: Long = 0, val fallo: String? = null,
    /** No ha fallado: falta algo que tenía al pedirla, como la tarjeta o la cuenta. */
    val pausada: Boolean = false,
    /** El servidor del que viene, para enseñarlo. */
    val procede: String = "",
    val fase: Fase = Fase.ESPERA, val causa: Causa = Causa.OTRA,
    /** Lo que ya se tiene de una vez anterior, y cómo olvidarlo. */
    val aMedias: (File) -> Long = { 0 }, val descartar: (File) -> Unit = {},
    val traer: (File, () -> Boolean, (Long, Long) -> Unit) -> Unit
) {
    enum class Fase { ESPERA, PREPARANDO, BAJANDO, EXTRAYENDO }
    enum class Causa { ESPACIO, CONEXION, CARPETA, CORTE, OTRA }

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

/** La cuenta de RomM de este momento. [quien] la distingue de las demás y no es ninguna clave. */
class CuentaDeRomm(val quien: String, val romm: Romm)

/** Lo que necesita la cola de Android: que no cierre Bisel mientras trabaja. */
interface Vigia {
    fun empieza()
    /** [tanto] es nulo si no se sabe cuánto falta. */
    fun va(titulo: String, tanto: Int?, cuantas: Int)
    fun acaba()
}

/** Cola de descargas, de una en una. Todo lo que no es leer o escribir pasa en el hilo de [ambito]. */
class Descargas(
    private val ambito: CoroutineScope, private val cuenta: () -> CuentaDeRomm?, private val temporales: Temporales, private val vigia: Vigia,
    private val disco: CoroutineDispatcher = Dispatchers.IO, private val libre: (File) -> Long = { it.usableSpace },
    /** Una ya está en la consola. */
    private val alTerminar: (Descarga) -> Unit,
    /** No queda nada por bajar y algo ha llegado: una vez por tanda, haya fallado lo que haya fallado. */
    private val alAcabar: () -> Unit
) {
    private class Lugar(val raiz: File, val carpeta: File)

    /** Lo que se decidió al pedirla. Si luego cambian las carpetas o falta una tarjeta, no se va a otro sitio. */
    private class Encargo(val lugar: Deferred<Result<Lugar>>, val avisar: (String) -> Unit)

    private class Activa(val id: String) { @Volatile var cancelada = false }

    var cola by mutableStateOf<List<Descarga>>(emptyList())
        private set
    /** Una ha entrado, ha salido o ha fallado. No avisa de cada bloque que llega. */
    var alMoverse: () -> Unit = {}
    private val encargos = HashMap<String, Encargo>()
    private var enMarcha = false
    private var activa: Activa? = null

    /** El número de un juego solo dice cuál es dentro de su servidor. */
    val prefijo: String get() = "romm:${cuenta()?.quien.orEmpty()}:"
    private fun idDe(j: JuegoRomm) = prefijo + j.id

    fun de(j: JuegoRomm): Descarga? = if (cola.isEmpty()) null else de(idDe(j))
    fun de(id: String): Descarga? = cola.firstOrNull { it.id == id }

    /** Otra de la cola que se guardaría con el mismo nombre en el mismo sitio. Las tarjetas no distinguen mayúsculas. */
    fun choca(id: String, consola: String, archivo: String): Descarga? = cola.firstOrNull { it.id != id && it.consola == consola && nombre(it).equals(Romm.nombreSeguro(archivo), true) }
    fun choca(d: Descarga): Descarga? = choca(d.id, d.consola, d.archivo)
    fun choca(j: JuegoRomm): Descarga? = choca(idDe(j), j.consola, j.archivo)

    /** La misma, con un nombre que no tenga ninguna otra de la cola. */
    fun conOtroNombre(d: Descarga): Descarga {
        val base = d.archivo.substringBeforeLast('.')
        val fin = d.archivo.removePrefix(base)
        return generateSequence(2) { it + 1 }.map { d.copy(archivo = Archivos.conCola(base, " ($it)$fin")) }.first { choca(it) == null }
    }

    fun pedir(j: JuegoRomm, raices: List<String>, avisar: (String) -> Unit) {
        val suya = cuenta()
        pedir(Descarga(idDe(j), j.titulo, j.consola, j.archivo, j.tamano, j.varios, procede = "RomM", aMedias = { suya?.romm?.aMedias(j, it) ?: 0 }, descartar = { suya?.romm?.descartar(j, it) }) { destino, seguir, avance ->
            val ahora = cuenta()
            if (suya == null) throw FalloRed("RomM no está conectado")
            // El mismo número en otro servidor es otro juego.
            if (ahora == null || ahora.quien != suya.quien) throw Pausa("Se pidió con otra cuenta de RomM. Vuelve a conectarla y reinténtalo, o quita la descarga.")
            ahora.romm.descargar(j, destino, seguir, avance)
        }, raices, avisar)
    }

    fun pedir(d: Descarga, raices: List<String>, avisar: (String) -> Unit) {
        val vieja = de(d.id)
        if (vieja != null && vieja.fallo == null) return
        val antes = encargos[d.id]?.lugar
        encargos[d.id] = Encargo(ambito.async(disco) {
            runCatching {
                val suyo = antes?.await()?.getOrNull()
                // Al reintentar sigue donde estaba, salvo que se haya quitado esa carpeta de Bisel.
                if (suyo != null && suyo.raiz.path in raices) suyo else { suyo?.let { d.descartar(File(it.carpeta, nombre(d))) }; lugar(d.consola, raices) }
            }
        }, avisar)
        cola = cola.filterNot { it.id == d.id } + d
        alMoverse()
        if (enMarcha) return
        enMarcha = true
        ambito.launch { trabajar() }
    }

    fun reintentar(d: Descarga, raices: List<String>, avisar: (String) -> Unit) = pedir(d.copy(fallo = null, pausada = false, causa = Descarga.Causa.OTRA, fase = Descarga.Fase.ESPERA), raices, avisar)

    private suspend fun trabajar() {
        vigia.empieza()
        try {
            while (true) {
                var llegadas = 0
                try {
                    while (true) if (una(cola.firstOrNull { it.fallo == null } ?: break)) llegadas++
                } finally {
                    if (llegadas > 0) alAcabar()
                }
                // Al avisar puede haberse pedido otra: es una tanda nueva.
                if (!trabajando) break
            }
        } finally {
            enMarcha = false
            activa = null
            vigia.acaba()
        }
    }

    /** Verdadero si ha quedado en la consola. */
    private suspend fun una(a: Descarga): Boolean {
        val yo = Activa(a.id).also { activa = it }
        val e = encargos.getValue(a.id)
        cambiar(a.id) { copy(fase = Descarga.Fase.PREPARANDO) }
        val lugar = e.lugar.await()
        val r = lugar.fold({ l -> withContext(disco) { runCatching { bajar(a, l, yo) } } }, { Result.failure(it) })
        activa = null
        val x = r.exceptionOrNull()
        when {
            // Cancelar después de que esté en su sitio llega tarde: ha terminado bien.
            x == null -> { olvidar(a.id); alTerminar(a) }
            yo.cancelada -> olvidar(a.id)
            else -> {
                val causa = causaDe(x)
                val dicho = explicar(x, causa)
                cambiar(a.id) { copy(fallo = dicho, pausada = x is Pausa, causa = causa) }
                alMoverse()
                e.avisar("${a.titulo}: $dicho")
            }
        }
        return x == null
    }

    private fun olvidar(id: String) { cola = cola.filterNot { it.id == id }; encargos -= id; alMoverse() }

    fun cancelar(id: String) { activa?.takeIf { it.id == id }?.let { it.cancelada = true } ?: de(id)?.let(::quitar) }

    /** Bytes por segundo de lo que se está bajando, suavizado. */
    private var velocidad by mutableStateOf(0L)
    private var marca = Triple("", 0L, 0L)

    private fun medir(id: String, hecho: Long) {
        val ahora = System.currentTimeMillis()
        val (otro, antes, cuando) = marca
        if (otro != id || hecho < antes) { marca = Triple(id, hecho, ahora); velocidad = 0; return }
        if (ahora - cuando < 1_000) return
        val v = (hecho - antes) * 1000 / (ahora - cuando)
        velocidad = if (velocidad == 0L) v else (velocidad * 2 + v) / 3
        marca = Triple(id, hecho, ahora)
    }

    /** A qué velocidad va y cuánto le queda. */
    fun ritmo(d: Descarga): String {
        if (marca.first != d.id || velocidad <= 0 || d.fase != Descarga.Fase.BAJANDO) return ""
        if (d.total <= 0) return "${tamano(velocidad)} por segundo"
        val s = (d.total - d.hecho) / velocidad
        return "${tamano(velocidad)} por segundo, " + if (s < 60) "menos de un minuto" else if (s < 3600) "${s / 60} min" else "${s / 3600} h ${s % 3600 / 60} min"
    }

    /** Hay algo descargándose o en espera. */
    val trabajando: Boolean get() = cola.any { it.fallo == null }

    private fun cambiar(id: String, f: Descarga.() -> Descarga) { cola = cola.map { if (it.id == id) it.f() else it } }

    /** Olvida una descarga que no está en marcha y borra lo que se hubiera bajado de ella, y solo de ella. */
    fun quitar(d: Descarga) {
        val e = encargos[d.id]
        olvidar(d.id)
        if (e != null) ambito.launch { e.lugar.await().getOrNull()?.let { l -> withContext(disco) { runCatching { d.descartar(File(l.carpeta, nombre(d))) } } } }
    }

    private fun nombre(d: Descarga) = Romm.nombreSeguro(d.archivo)

    /** Quita las carpetas de trabajo que dejó un cierre. Las descargas normales a medias se conservan para continuarlas. */
    fun limpiar() = temporales.limpiar()

    /** La carpeta de esa consola que ya exista o, si no hay, una nueva en la primera raíz. */
    private fun lugar(consola: String, raices: List<String>): Lugar {
        raices.map(::File).firstOrNull { Consolas.porCarpeta(it.name)?.id == consola }?.let { return Lugar(it, it) }
        raices.forEach { r -> File(r).listFiles()?.firstOrNull { it.isDirectory && Consolas.porCarpeta(it.name)?.id == consola }?.let { return Lugar(File(r), it) } }
        val r = File(raices.firstOrNull() ?: throw IOException("Elige antes una carpeta de ROMs"))
        return Lugar(r, File(r, consola))
    }

    private fun bajar(d: Descarga, l: Lugar, yo: Activa) {
        fun puesta() { if (!l.raiz.isDirectory) throw Pausa("Falta la tarjeta o la carpeta donde se iba a guardar. Ponla y reinténtalo.", Descarga.Causa.CARPETA) }
        puesta()
        l.carpeta.mkdirs()
        val final = File(l.carpeta, nombre(d))
        if (Archivos.hay(final)) throw IOException("Ya hay un ${final.name} en la carpeta de esa consola")
        val seguir = { !yo.cancelada }
        try {
            // Los .zip que RomM hace al vuelo no se pueden continuar: van en una carpeta de trabajo que se tira siempre.
            if (d.varios) {
                val obra = temporales.abrir(l.carpeta)
                try {
                    val paquete = File(obra, "paquete.zip")
                    traer(d, l, paquete, 0, seguir)
                    // Con un juego de varios discos puede tardar más que la propia descarga.
                    ambito.launch { cambiar(d.id) { copy(fase = Descarga.Fase.EXTRAYENDO) } }
                    Zip.extraer(paquete, final, File(obra, "dentro"), seguir = seguir)
                } finally { temporales.soltar(obra) }
            } else traer(d, l, final, d.aMedias(final), seguir)
        } catch (e: Exception) {
            // Si se ha cortado, se podrá continuar; si se ha cancelado, no queda nada ocupando sitio.
            if (yo.cancelada) d.descartar(final) else if (e !is Pausa) puesta()
            throw e
        }
    }

    private fun traer(d: Descarga, l: Lugar, destino: File, aMedias: Long, seguir: () -> Boolean) {
        val hay = libre(l.carpeta)
        Espacio.falta(d.total, d.varios, aMedias, hay)?.let { hace ->
            throw SinSitio(if (d.total > 0) "No hay sitio: hacen falta ${tamano(redondo(hace, true))} y quedan ${tamano(redondo(hay, false))}" else "No hay sitio: el servidor no dice cuánto ocupa y solo quedan ${tamano(redondo(hay, false))}")
        }
        var ultimo = 0L
        d.traer(destino, seguir) { hecho, total ->
            val ahora = System.currentTimeMillis()
            if (ahora - ultimo > 250) {
                ultimo = ahora
                ambito.launch { 
                    medir(d.id, hecho)
                    cambiar(d.id) { if (fallo == null && fase != Descarga.Fase.EXTRAYENDO) copy(fase = Descarga.Fase.BAJANDO, hecho = hecho, total = if (total > 0) total else this.total) else this }
                    vigia.va(d.titulo, de(d.id)?.porcentaje, cola.count { it.fallo == null })
                }
            }
        }
    }

    companion object {
        /** Lo que hay que resolver para poder seguir, si se sabe. */
        internal fun causaDe(x: Throwable): Descarga.Causa = when {
            x is Pausa -> x.causa
            x is SinSitio || Espacio.lleno(x) -> Descarga.Causa.ESPACIO
            x is java.net.UnknownHostException || x is java.net.ConnectException || x is java.net.NoRouteToHostException || x is java.net.SocketTimeoutException -> Descarga.Causa.CONEXION
            x is java.net.SocketException || x is java.net.ProtocolException || x is java.io.EOFException || x is FalloRed && x.codigo == 0 && "cortado" in x.message.orEmpty() -> Descarga.Causa.CORTE
            else -> Descarga.Causa.OTRA
        }

        /** Lo que dice Android de la red o del disco viene en inglés y con direcciones dentro. */
        private fun explicar(x: Throwable, causa: Descarga.Causa): String = when {
            causa == Descarga.Causa.CONEXION -> "No se llega al servidor. Revisa la conexión y reinténtalo."
            causa == Descarga.Causa.CORTE && x !is FalloRed -> "La conexión se ha cortado a medias. Al reintentar sigue por donde iba."
            causa == Descarga.Causa.ESPACIO && x !is SinSitio -> "Se ha acabado el sitio mientras se guardaba. Libera espacio y reinténtalo."
            else -> x.message ?: "No se ha podido descargar"
        }

        fun tamano(b: Long): String = when {
            b >= 1_000_000_000 -> "%.1f GB".format(java.util.Locale("es", "ES"), b / 1e9)
            b >= 1_000_000 -> "${b / 1_000_000} MB"
            else -> "${(b / 1000).coerceAtLeast(1)} KB"
        }

        /** A lo que se va a escribir: lo que hace falta hacia arriba y lo que queda hacia abajo, para que nunca salgan iguales. */
        internal fun redondo(b: Long, arriba: Boolean): Long { val u = if (b >= 1_000_000_000) 100_000_000L else 1_000_000L; return (if (arriba) b + u - 1 else b) / u * u }
    }
}

/** Mantiene viva la descarga mientras se juega. */
class ServicioDescargas : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val gestor = getSystemService(NotificationManager::class.java)
        gestor.createNotificationChannel(NotificationChannel("descargas", com.bisel.nucleo.Textos.de("Descargas"), NotificationManager.IMPORTANCE_LOW))
        runCatching { startForeground(1, aviso("Descargando", null), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) }.onFailure { stopSelf() }
        // La descarga puede haber terminado antes de que Android arranque el servicio.
        if (!(application as BiselApp).estado.descargas.trabajando) stopSelf()
        return START_NOT_STICKY
    }

    private fun aviso(texto: String, tanto: Int?): Notification = Notification.Builder(this, "descargas").setSmallIcon(R.drawable.icono_mono).setContentTitle(com.bisel.nucleo.Textos.de(texto)).setOngoing(true).setOnlyAlertOnce(true)
        .setProgress(100, tanto ?: 0, tanto == null).apply { if (tanto != null) setContentText("$tanto %") }.build()

    private var dicho = 0L

    /** La barra de la notificación de Android. Una vez por segundo basta. */
    fun decir(titulo: String, tanto: Int?, cuantas: Int) {
        val ahora = android.os.SystemClock.uptimeMillis()
        if (ahora - dicho < 1_000) return
        dicho = ahora
        runCatching { getSystemService(NotificationManager::class.java).notify(1, aviso(titulo + if (cuantas > 1) " y ${cuantas - 1} más" else "", tanto)) }
    }

    override fun onCreate() { super.onCreate(); actual = this }
    override fun onDestroy() { actual = null; super.onDestroy() }

    /** Android limita el tiempo de este tipo de servicio. */
    override fun onTimeout(startId: Int) = stopSelf()
    override fun onTimeout(startId: Int, tipo: Int) = stopSelf()

    companion object {
        @SuppressLint("StaticFieldLeak")
        var actual: ServicioDescargas? = null
            private set

        fun vigia(contexto: Context) = object : Vigia {
            override fun empieza() { runCatching { contexto.startForegroundService(Intent(contexto, ServicioDescargas::class.java)) } }
            override fun va(titulo: String, tanto: Int?, cuantas: Int) { actual?.decir(titulo, tanto, cuantas) }
            override fun acaba() { actual?.stopSelf() }
        }
    }
}
