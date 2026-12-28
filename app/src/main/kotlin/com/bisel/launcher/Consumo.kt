package com.bisel.launcher

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.view.Window
import com.bisel.nucleo.Medidas
import com.bisel.nucleo.Reposo
import com.bisel.nucleo.Telemetria
import java.util.Collections
import java.util.WeakHashMap
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Qué trabaja en la consola mientras nadie la toca. Con el servicio de AYN se sabe de todos los procesos y de la gráfica;
 * en otros aparatos, solo lo que gasta Bisel.
 */
object Consumo {
    private const val ASENTARSE = 8_000L
    private const val TRAMO = 5_000L
    private const val TRAMOS = 8

    /** Las ventanas de Bisel, para contar cuántas veces se dibujan mientras se mide. */
    val ventanas: MutableSet<Window> = Collections.newSetFromMap(WeakHashMap())

    private class Lectura(val medidas: Medidas, val procesos: Map<Int, Reposo.Proceso>, val propio: Long, val cuando: Long)

    private suspend fun leer(c: Context): Lectura = withContext(Dispatchers.IO) {
        val m = Consola.medir(c, null)?.let(Telemetria::leer) ?: Medidas()
        Lectura(m, if (Consola.disponible) (0 until Reposo.TROZOS).flatMap { t -> Consola.procesos(c, "$t")?.let(Reposo::procesos).orEmpty().toList() }.toMap() else emptyMap(), Process.getElapsedCpuTime(), SystemClock.elapsedRealtime())
    }

    /** Tarda unos cincuenta segundos. [a] son los ajustes con los que se mide y [en3D], si hay alguna consola con modelo. */
    suspend fun medir(c: Context, a: Ajustes, formato: String, doble: Boolean, en3D: Boolean): Reposo {
        delay(ASENTARSE)
        var dibujados = 0
        val cuenta = Window.OnFrameMetricsAvailableListener { _, _, perdidos -> dibujados += 1 + perdidos }
        val mias = ventanas.toList()
        val hilo = Handler(Looper.getMainLooper())
        mias.forEach { it.addOnFrameMetricsAvailableListener(cuenta, hilo) }
        val muestras = ArrayList<Medidas>()
        val antes: Lectura
        val ahora: Lectura
        try {
            antes = leer(c)
            repeat(TRAMOS) { i ->
                delay(TRAMO)
                if (i < TRAMOS - 1 && Consola.disponible) withContext(Dispatchers.IO) { Consola.medir(c, null) }?.let { muestras += Telemetria.leer(it) }
            }
            ahora = leer(c)
        } finally {
            mias.forEach { v -> runCatching { v.removeOnFrameMetricsAvailableListener(cuenta) } }
        }
        muestras += ahora.medidas
        val segundos = (ahora.cuando - antes.cuando) / 1000.0
        val total = ahora.medidas.cuentas?.second?.minus(antes.medidas.cuentas?.second ?: 0) ?: 0
        val otros = Reposo.trabajo(antes.procesos, ahora.procesos).let { t ->
            val mas = t.entries.sortedByDescending { it.value }.take(24).map { it.key }
            val como = if (mas.isEmpty()) emptyMap() else withContext(Dispatchers.IO) { Consola.procesos(c, "nombres ${mas.joinToString(",")}") }?.let(Reposo::nombres).orEmpty()
            Reposo.gastos(t, ahora.procesos.mapValues { it.value.nombre } + como, total, c.packageName) { comoSeLlama(c, it) }
        }
        // En algunas consolas el servicio no puede ver los procesos de los demás. Android sí lleva su cuenta.
        val visto = otros.sumOf { it.tanto }
        val nucleos = Runtime.getRuntime().availableProcessors()
        val todo = Telemetria.uso(antes.medidas.cuentas, ahora.medidas.cuentas)
        val deAndroid = if (todo == null || visto >= todo / 3.0) emptyList() else withContext(Dispatchers.IO) { Consola.procesos(c, "android") }?.let { s -> Reposo.deAndroid(s, nucleos, c.packageName) { comoSeLlama(c, it) } }.orEmpty()
        val modo = withContext(Dispatchers.IO) { if (Consola.disponible) Consola.leer().rendimiento else null }
        val fondos = listOfNotNull(a.para(true), a.para(false).takeIf { doble })
        val bateria = c.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
        val enchufada = (bateria?.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        return Reposo(
            bisel = (ahora.propio - antes.propio) / 10.0 / segundos / nucleos,
            dibuja = dibujados / segundos,
            seMueve = en3D || fondos.any { it.fondo == Fondo.ANIMADO || it.fondo == Fondo.IMAGEN },
            procesador = todo,
            grafica = muestras.mapNotNull { it.gpuUso }.takeIf { it.isNotEmpty() }?.average()?.toInt(),
            compone = antes.medidas.cuadros?.let { x -> ahora.medidas.cuadros?.let { (it - x) / segundos } }?.takeIf { it >= 0 },
            otros = deAndroid.ifEmpty { otros }, segunAndroid = deAndroid.isNotEmpty(),
            gradosAntes = antes.medidas.grados, grados = ahora.medidas.grados,
            // Enchufada, lo que se mide es lo que entra.
            vatios = if (enchufada) null else muestras.mapNotNull { it.vatios }.takeIf { it.isNotEmpty() }?.average()?.let(::abs),
            rendimiento = modo, nombreRendimiento = modo?.let { Consola.rendimientos.getOrNull(it) ?: "Otro" }.orEmpty(),
            hercios = c.getSystemService(DisplayManager::class.java).displays.map { Math.round(it.refreshRate) },
            fondo = fondos.map { it.fondo.nombre }.distinct().joinToString(", "), formato = formato
        )
    }

    /** El nombre de una app que se puede cerrar. Lo que es de Android se queda con el suyo. */
    private fun comoSeLlama(c: Context, paquete: String): String? = runCatching {
        val i = c.packageManager.getApplicationInfo(paquete, 0)
        if (i.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM != 0) null else c.packageManager.getApplicationLabel(i).toString()
    }.getOrNull()
}
