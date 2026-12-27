package com.bisel.launcher.descargas

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import com.bisel.launcher.BiselApp
import com.bisel.launcher.R

/** Lo que necesita la cola de Android: que no cierre Bisel mientras trabaja. */
interface Vigia {
    fun empieza()
    /** [tanto] es nulo si no se sabe cuánto falta. */
    fun va(titulo: String, tanto: Int?, cuantas: Int)
    fun acaba()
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
