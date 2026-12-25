package com.bisel.launcher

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
import java.io.File
import java.io.IOException
import java.util.zip.ZipInputStream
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
                contexto.stopService(Intent(contexto, ServicioDescargas::class.java))
            }
        }
    }

    fun cancelar(id: String) {
        if (cola.firstOrNull { it.fallo == null }?.id == id) cancelada = id else cola = cola.filterNot { it.id == id }
    }

    private fun cambiar(id: String, f: Descarga.() -> Descarga) { cola = cola.map { if (it.id == id) it.f() else it } }

    /** La carpeta de esa consola que ya exista o, si no hay, una nueva en la primera raíz. */
    private fun carpeta(consola: String, raices: List<String>): File {
        raices.map(::File).firstOrNull { Consolas.porCarpeta(it.name)?.id == consola }?.let { return it }
        raices.forEach { r -> File(r).listFiles()?.firstOrNull { it.isDirectory && Consolas.porCarpeta(it.name)?.id == consola }?.let { return it } }
        return File(raices.firstOrNull() ?: throw IOException("Elige antes una carpeta de ROMs"), consola)
    }

    private fun bajar(d: Descarga, carpeta: File) {
        carpeta.mkdirs()
        val libre = carpeta.usableSpace
        // Los juegos de varios archivos llegan en un .zip y hay que tener sitio para las dos copias.
        if (libre < d.total * (if (d.varios) 2 else 1) + 64L * 1024 * 1024) throw IOException("No hay sitio: hacen falta ${tamano(d.total)} y quedan ${tamano(libre)}")
        var ultimo = 0L
        val destino = File(carpeta, if (d.varios) d.archivo + ".bisel.zip" else d.archivo)
        d.traer(destino, { cancelada != d.id }) { hecho, total ->
            val ahora = System.currentTimeMillis()
            if (ahora - ultimo > 250) {
                ultimo = ahora
                ambito.launch { cambiar(d.id) { copy(hecho = hecho, total = if (total > 0) total else this.total) } }
            }
        }
        if (d.varios) try { extraer(destino, File(carpeta, d.archivo)) } finally { destino.delete() }
    }

    private fun extraer(zip: File, destino: File) {
        val raiz = destino.canonicalPath + File.separator
        ZipInputStream(zip.inputStream().buffered()).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                val f = File(destino, e.name)
                if (!f.canonicalPath.startsWith(raiz)) throw IOException("El paquete contiene rutas no válidas")
                if (e.isDirectory) f.mkdirs() else { f.parentFile?.mkdirs(); f.outputStream().use { z.copyTo(it, 256 * 1024) } }
            }
        }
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
        gestor.createNotificationChannel(NotificationChannel("descargas", "Descargas", NotificationManager.IMPORTANCE_LOW))
        val aviso = Notification.Builder(this, "descargas").setSmallIcon(R.drawable.icono).setContentTitle("Descargando de RomM").setOngoing(true).build()
        runCatching { startForeground(1, aviso, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) }.onFailure { stopSelf() }
        return START_NOT_STICKY
    }

    /** Android limita el tiempo de este tipo de servicio. */
    override fun onTimeout(startId: Int) = stopSelf()
}
