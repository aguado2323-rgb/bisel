package com.bisel.launcher

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bisel.nucleo.Medidas
import com.bisel.nucleo.Telemetria
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Datos que se pueden enseñar mientras se juega, en el orden en que salen. */
enum class Dato(val nombre: String, val corto: String, /** Solo lo sabe el servicio de la consola. */ val privado: Boolean = false) {
    FPS("Imágenes por segundo", "FPS", true), GRADOS("Temperatura", "TEMP"), CPU("Procesador", "CPU"), GPU("Gráfica", "GPU", true), VATIOS("Consumo", ""),
    BATERIA("Batería", "BAT"), RESTA("Batería que queda", "QUEDA"), MEMORIA("Memoria", "RAM"), VENTILADOR("Ventilador", "VENT", true), HORA("Hora", "")
}

private val espanol = java.util.Locale("es", "ES")

/**
 * Mide una vez por segundo mientras alguien mira. Con el servicio de AYN lo sabe todo; en otros aparatos,
 * lo que Android enseña a cualquier app.
 */
class Medidor(private val contexto: Context, private val ambito: CoroutineScope) {
    var medidas by mutableStateOf(Medidas())
        private set

    /** Minutos de batería que quedan al ritmo del último rato. */
    var resta by mutableStateOf<Int?>(null)
        private set

    private var trabajo: Job? = null
    private val miran = HashSet<String>()
    private var paquete: String? = null
    private var media = 0.0

    /** [quien] empieza a mirar los datos del juego [paquete]. */
    fun mirar(quien: String, paquete: String?) {
        this.paquete = paquete
        miran += quien
        if (trabajo?.isActive == true) return
        media = 0.0
        trabajo = ambito.launch {
            while (isActive) {
                val m = withContext(Dispatchers.IO) { runCatching { leer() }.getOrDefault(Medidas()) }
                medidas = m
                m.vatios?.takeIf { it > .3 }?.let { v -> media = if (media == 0.0) v else media * .97 + v * .03 }
                resta = cuantoQueda(m)
                delay(1_000)
            }
        }
    }

    fun dejar(quien: String) {
        miran -= quien
        if (miran.isEmpty()) { trabajo?.cancel(); trabajo = null }
    }

    private val bateria by lazy { contexto.getSystemService(BatteryManager::class.java) }

    private fun leer(): Medidas {
        val deServicio = Consola.medir(contexto, paquete)?.let(Telemetria::leer) ?: Medidas()
        val estado = contexto.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val enchufada = (estado?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        val memoria = ActivityManager.MemoryInfo().also { contexto.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
        val vatios = deServicio.vatios ?: run {
            val mv = estado?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
            val ua = bateria.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            if (mv <= 0 || ua == Long.MIN_VALUE || ua == 0L) null else abs(ua / (if (abs(ua) < 20_000) 1e3 else 1e6) * mv / 1e3)
        }
        return deServicio.copy(
            // Sin acceso al procesador queda la de la batería, que es la única que Android enseña.
            grados = deServicio.grados ?: estado?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)?.takeIf { it > 0 }?.let { it / 10 },
            cpuMhz = deServicio.cpuMhz ?: nucleos.mapNotNull { leer("$it/cpufreq/scaling_cur_freq") }.maxOrNull()?.let { (it / 1000).toInt() },
            cpuMaximo = deServicio.cpuMaximo ?: maximo,
            vatios = vatios?.let { if (enchufada) -it else it },
            memoria = (memoria.totalMem - memoria.availMem) / 1e9, memoriaTotal = memoria.totalMem / 1e9,
            bateria = bateria.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).takeIf { it in 0..100 }
        )
    }

    private val nucleos by lazy { File("/sys/devices/system/cpu").listFiles { f -> f.name.matches(Regex("cpu\\d+")) }.orEmpty().toList() }
    private val maximo by lazy { nucleos.mapNotNull { leer("$it/cpufreq/cpuinfo_max_freq") }.maxOrNull()?.let { (it / 1000).toInt() } }

    private fun leer(ruta: String): Long? = runCatching { File(ruta).readText().trim().toLong() }.getOrNull()

    private fun cuantoQueda(m: Medidas): Int? {
        val v = media.takeIf { it > .3 && (m.vatios ?: 0.0) > 0 } ?: return null
        // Carga que queda, en microamperios hora, por la tensión nominal de una batería de litio.
        val wh = bateria.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER).takeIf { it > 0 }?.let { it / 1e6 * 3.87 } ?: return null
        return (wh / v * 60).toInt().takeIf { it in 1..3_000 }
    }

    /** Texto de cada dato, o nulo si no se conoce. */
    fun texto(d: Dato): String? = medidas.let { m ->
        when (d) {
            Dato.FPS -> m.fps?.toString()
            Dato.GRADOS -> m.grados?.let { "$it°" }
            Dato.CPU -> m.cpuMhz?.takeIf { it >= 100 }?.let { "%.1f GHz".format(espanol, it / 1000.0) }
            Dato.GPU -> m.gpuUso?.let { "$it %" } ?: m.gpuMhz?.let { "$it MHz" }
            Dato.VATIOS -> m.vatios?.let { if (it < 0) "+%.1f W".format(espanol, -it) else "%.1f W".format(espanol, it) }
            Dato.BATERIA -> m.bateria?.let { "$it %" }
            Dato.RESTA -> resta?.let { if (it >= 60) "${it / 60} h ${it % 60} min" else "$it min" }
            Dato.MEMORIA -> m.memoria?.let { "%.1f GB".format(espanol, it) }
            Dato.VENTILADOR -> m.ventilador?.let { "$it %" }
            Dato.HORA -> java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("H:mm"))
        }
    }

    /** De 0 a 1, para las barras. */
    fun parte(d: Dato): Float? = medidas.let { m ->
        when (d) {
            Dato.GRADOS -> m.grados?.let { (it - 25) / 70f }
            Dato.CPU -> m.cpuMhz?.let { a -> m.cpuMaximo?.let { a.toFloat() / it } }
            Dato.GPU -> m.gpuUso?.let { it / 100f } ?: m.gpuMhz?.let { a -> m.gpuMaximo?.takeIf { it > 0 }?.let { a.toFloat() / it } }
            Dato.VATIOS -> m.vatios?.let { abs(it).toFloat() / 25f }
            Dato.BATERIA -> m.bateria?.let { it / 100f }
            Dato.MEMORIA -> m.memoria?.let { a -> m.memoriaTotal?.let { (a / it).toFloat() } }
            Dato.VENTILADOR -> m.ventilador?.let { it / 100f }
            else -> null
        }
    }?.coerceIn(0f, 1f)
}
