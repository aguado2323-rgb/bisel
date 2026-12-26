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
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.FalloRed
import com.bisel.nucleo.JuegoRomm
import com.bisel.nucleo.Red
import com.bisel.nucleo.Romm
import com.bisel.nucleo.Zip
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Algo que se está trayendo a la consola, de RomM o de una carpeta de la red. */
data class Descarga(
    val id: String, val titulo: String, val consola: String, val archivo: String, val total: Long, val varios: Boolean = false, val hecho: Long = 0, val fallo: String? = null,
    val traer: (File, () -> Boolean, (Long, Long) -> Unit) -> Unit
) {
    val porcentaje: Int get() = if (total > 0) (hecho * 100 / total).toInt().coerceIn(0, 100) else 0
}

/** Cola de descargas, de una en una. */
class Descargas(private val contexto: Context, private val ambito: CoroutineScope, private val cuentas: Cuentas, private val alTerminar: (Descarga, Boolean) -> Unit) {
    var cola by mutableStateOf<List<Descarga>>(emptyList())
        private set
    private var trabajo: Job? = null
    @Volatile private var cancelada: String? = null

    fun de(j: JuegoRomm): Descarga? = de("romm:${j.id}")
    fun de(id: String): Descarga? = cola.firstOrNull { it.id == id }

    fun pedir(j: JuegoRomm, raices: List<String>, avisar: (String) -> Unit) = pedir(
        Descarga("romm:${j.id}", j.titulo, j.consola, j.archivo, j.tamano, j.varios) { destino, seguir, avance ->
            (cuentas.romm ?: throw FalloRed("RomM no está conectado")).descargar(j, destino, seguir, avance)
        }, raices, avisar
    )

    fun pedir(d: Descarga, raices: List<String>, avisar: (String) -> Unit) {
        if (de(d.id).let { it != null && it.fallo == null }) return
        cola = cola.filterNot { it.id == d.id } + d
        if (trabajo?.isActive == true) return
        trabajo = ambito.launch {
            runCatching { contexto.startForegroundService(Intent(contexto, ServicioDescargas::class.java)) }
            try {
                while (true) {
                    val a = cola.firstOrNull { it.fallo == null } ?: break
                    val r = withContext(Dispatchers.IO) { runCatching { bajar(a, carpeta(a.consola, raices)) } }
                    r.onSuccess {
                        cola = cola.filterNot { it.id == a.id }
                        alTerminar(a, cola.none { it.fallo == null })
                    }.onFailure { e ->
                        if (cancelada == a.id) cola = cola.filterNot { it.id == a.id } else {
                            cambiar(a.id) { copy(fallo = e.message ?: "No se ha podido descargar") }
                            avisar("${a.titulo}: ${e.message}")
                        }
                    }
                    cancelada = null
                }
            } finally {
                ServicioDescargas.actual?.stopSelf()
            }
        }
    }

    fun cancelar(id: String) {
        if (cola.firstOrNull { it.fallo == null }?.id == id) cancelada = id else cola = cola.filterNot { it.id == id }
    }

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
        if (marca.first != d.id || velocidad <= 0) return ""
        val s = (d.total - d.hecho) / velocidad
        return "${tamano(velocidad)} por segundo, " + if (s < 60) "menos de un minuto" else if (s < 3600) "${s / 60} min" else "${s / 3600} h ${s % 3600 / 60} min"
    }

    /** Hay algo descargándose o en espera. */
    val trabajando: Boolean get() = cola.any { it.fallo == null }

    private fun cambiar(id: String, f: Descarga.() -> Descarga) { cola = cola.map { if (it.id == id) it.f() else it } }

    /** Olvida una descarga que falló y borra lo que se hubiera bajado. */
    fun quitar(d: Descarga, raices: List<String>) {
        cola = cola.filterNot { it.id == d.id }
        ambito.launch { withContext(Dispatchers.IO) { runCatching { Red.descartar(destino(d, carpeta(d.consola, raices))) } } }
    }

    private fun destino(d: Descarga, carpeta: File) = File(carpeta, Romm.nombreSeguro(d.archivo) + if (d.varios) ".bisel.zip" else "")

    /** Quita los paquetes que un corte dejó a medio extraer. Las descargas normales a medias se conservan para continuarlas. */
    fun limpiar(raices: List<String>) {
        if (trabajando) return
        raices.map(::File).flatMap { r -> listOf(r) + (r.listFiles()?.filter { it.isDirectory } ?: emptyList()) }.forEach { d ->
            d.listFiles()?.filter { it.name.endsWith(Zip.TEMPORAL) || it.name.substringAfter(".bisel.zip", "-") in listOf("", ".parte", ".sello") }?.forEach { it.deleteRecursively() }
        }
    }

    /** La carpeta de esa consola que ya exista o, si no hay, una nueva en la primera raíz. */
    private fun carpeta(consola: String, raices: List<String>): File {
        raices.map(::File).firstOrNull { Consolas.porCarpeta(it.name)?.id == consola }?.let { return it }
        raices.forEach { r -> File(r).listFiles()?.firstOrNull { it.isDirectory && Consolas.porCarpeta(it.name)?.id == consola }?.let { return it } }
        return File(raices.firstOrNull() ?: throw IOException("Elige antes una carpeta de ROMs"), consola)
    }

    private fun bajar(d: Descarga, carpeta: File) {
        carpeta.mkdirs()
        val nombre = Romm.nombreSeguro(d.archivo)
        val final = File(carpeta, nombre)
        if (final.exists()) throw IOException("Ya hay un $nombre en la carpeta de esa consola")
        val destino = destino(d, carpeta)
        // Los .zip que RomM hace al vuelo no se pueden continuar: siempre desde el principio.
        if (d.varios) Red.descartar(destino)
        val libre = carpeta.usableSpace + File(destino.path + ".parte").length()
        // Y al extraerlos hay que tener sitio para las dos copias.
        if (libre < d.total * (if (d.varios) 2 else 1) + 64L * 1024 * 1024) throw IOException("No hay sitio: hacen falta ${tamano(d.total)} y quedan ${tamano(libre)}")
        var ultimo = 0L
        try {
            d.traer(destino, { cancelada != d.id }) { hecho, total ->
                val ahora = System.currentTimeMillis()
                if (ahora - ultimo > 250) {
                    ultimo = ahora
                    ambito.launch { ServicioDescargas.actual?.decir(d.titulo, if (total > 0) (hecho * 100 / total).toInt() else 0, cola.count { it.fallo == null }); medir(d.id, hecho); cambiar(d.id) { copy(hecho = hecho, total = if (total > 0) total else this.total) } }
                }
            }
        } catch (e: Exception) {
            // Si se ha cortado, se podrá continuar; si se ha cancelado, no queda nada ocupando sitio.
            if (cancelada == d.id) Red.descartar(destino)
            throw e
        }
        if (d.varios) try { Zip.extraer(destino, final) { cancelada != d.id } } finally { destino.delete() }
    }

    companion object {
        fun tamano(b: Long): String = when {
            b >= 1_000_000_000 -> "%.1f GB".format(java.util.Locale("es", "ES"), b / 1e9)
            b >= 1_000_000 -> "${b / 1_000_000} MB"
            else -> "${(b / 1000).coerceAtLeast(1)} KB"
        }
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
    fun decir(titulo: String, tanto: Int, cuantas: Int) {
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
    }
}
