package com.bisel.launcher

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.TrafficStats
import android.os.BatteryManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bisel.nucleo.Fotogramas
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
enum class Dato(val nombre: String, val corto: String, val lema: String = "", /** Solo lo sabe el servicio de la consola. */ val privado: Boolean = false) {
    FPS("Imágenes por segundo", "FPS", "Las que enseña el juego, no la pantalla.", true),
    BAJO("Mínimo del 1 %", "1 %", "La media del 1 % de fotogramas más lentos del último minuto. Si está muy por debajo de los FPS, hay tirones.", true),
    MILIS("Tiempo por fotograma", "MS", "A 60 FPS estables son 16,7 milisegundos.", true),
    CPU("Uso del procesador", "CPU", "", true), RELOJ("Velocidad del procesador", "GHZ", "La del núcleo más rápido."), GRADOS("Temperatura del procesador", "TEMP", "Sin el servicio de AYN, la de la batería."),
    GPU("Uso de la gráfica", "GPU", "", true), RELOJ_GPU("Velocidad de la gráfica", "MHZ", "", true), GRADOS_GPU("Temperatura de la gráfica", "T. GPU", "", true),
    MEMORIA("Memoria en uso", "RAM", "De toda la consola."), MEMORIA_JUEGO("Memoria del juego", "JUEGO", "La que ocupa el emulador.", true),
    BATERIA("Batería", "BAT"), VATIOS("Consumo", "W", "Con un + delante, está cargando."), GASTO("Batería por hora", "/H", "Lo que baja en una hora al ritmo del último rato."), RESTA("Batería que queda", "QUEDA"),
    GRADOS_BATERIA("Temperatura de la batería", "T. BAT"), VENTILADOR("Ventilador", "VENT", "", true), RED("Red", "RED", "Lo que se recibe. Útil al jugar por streaming."),
    DESCARGA("Descarga en marcha", "BAJA", "Lo que Bisel esté trayendo de RomM mientras juegas."), SESION("Tiempo jugando", "LLEVAS"), HORA("Hora", "")
}

/** Datos ya elegidos, para no ir uno por uno. */
enum class Conjunto(val nombre: String, val datos: Set<Dato>) {
    BASICO("Básico", setOf(Dato.FPS, Dato.BATERIA)),
    NORMAL("Normal", setOf(Dato.FPS, Dato.BAJO, Dato.GRADOS, Dato.MEMORIA, Dato.BATERIA, Dato.VATIOS)),
    COMPLETO("Completo", setOf(Dato.FPS, Dato.BAJO, Dato.MILIS, Dato.CPU, Dato.GRADOS, Dato.GPU, Dato.GRADOS_GPU, Dato.MEMORIA, Dato.BATERIA, Dato.VATIOS, Dato.RESTA, Dato.VENTILADOR)),
    TODO("Todo", Dato.entries.toSet())
}

private val espanol get() = com.bisel.nucleo.Textos.local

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

    /** Enchufada, lo que tarda en llenarse. Cero: aún no lo sabe Android. Nulo: no está enchufada. */
    var llena by mutableStateOf<Int?>(null)
        private set

    private var trabajo: Job? = null
    private val miran = HashSet<String>()
    private var paquete: String? = null
    private var media = 0.0
    private var muestras = 0
    private val fotogramas = Fotogramas()
    private var cuentas: Pair<Long, Long>? = null
    private var recibido = 0L to 0L
    private var compuestos = 0L to 0L

    /** Milisegundos de los últimos fotogramas, para dibujarlos. */
    var trazo by mutableStateOf<List<Float>>(emptyList())
        private set

    /** Lo que baja Bisel en este momento, en tanto por ciento. */
    var descarga: () -> Int? = { null }
    /** Cuándo empezó la partida. */
    var desde: () -> Long? = { null }

    /** [quien] empieza a mirar los datos del juego [paquete]. */
    fun mirar(quien: String, paquete: String?) {
        if (paquete != this.paquete) { fotogramas.olvidar(); trazo = emptyList() }
        this.paquete = paquete
        miran += quien
        if (trabajo?.isActive == true) return
        media = 0.0
        muestras = 0
        cuentas = null
        recibido = 0L to 0L
        trabajo = ambito.launch {
            while (isActive) {
                val m = withContext(Dispatchers.IO) { runCatching { leer() }.getOrDefault(Medidas()) }
                medidas = m
                trazo = fotogramas.trazo(90)
                // Primero, la media de todo lo medido; después, la de los dos últimos minutos: un pico no mueve la cuenta.
                m.vatios?.takeIf { it > .3 }?.let { v -> muestras++; media += (v - media) / muestras.coerceAtMost(120) }
                val r = cuantoQueda(m)
                // Los minutos no bailan a cada segundo.
                if (r == null || resta == null || muestras < 10 || muestras % 20 == 0) resta = r
                llena = if (enchufada) withContext(Dispatchers.IO) { runCatching { (bateria.computeChargeTimeRemaining() / 60_000).toInt() }.getOrDefault(0).coerceAtLeast(0) } else null
                delay(1_000)
            }
        }
    }

    fun dejar(quien: String) {
        miran -= quien
        if (miran.isEmpty()) { trabajo?.cancel(); trabajo = null }
    }

    private val bateria by lazy { contexto.getSystemService(BatteryManager::class.java) }

    @Volatile private var enchufada = false

    private fun leer(): Medidas {
        val salida = Consola.medir(contexto, paquete)
        val deServicio = salida?.let(Telemetria::leer) ?: Medidas()
        salida?.let { fotogramas.sumar(Telemetria.tiempos(it)) }
        val uso = Telemetria.uso(cuentas, deServicio.cuentas)
        cuentas = deServicio.cuentas
        val bajado = TrafficStats.getTotalRxBytes() to System.nanoTime()
        val red = recibido.takeIf { it.second > 0 && bajado.first >= it.first }?.let { ((bajado.first - it.first) * 1e9 / (bajado.second - it.second)).toLong() }
        recibido = bajado
        val estado = contexto.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        enchufada = (estado?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        val memoria = ActivityManager.MemoryInfo().also { contexto.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
        val vatios = deServicio.vatios ?: run {
            val mv = estado?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
            val ua = bateria.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            if (mv <= 0 || ua == Long.MIN_VALUE || ua == 0L) null else abs(ua / (if (abs(ua) < 20_000) 1e3 else 1e6) * mv / 1e3)
        }
        // Si la capa del juego no dice cuándo dibuja, vale lo que compone la consola entera.
        val total = (deServicio.cuadros ?: 0L) to System.nanoTime()
        val deTodo = compuestos.takeIf { it.first > 0 && total.first >= it.first && total.second > it.second }?.let { Math.round((total.first - it.first) * 1e9 / (total.second - it.second)).toInt() }?.takeIf { it <= 250 }
        compuestos = total
        return deServicio.copy(
            fps = deServicio.fps?.takeIf { it > 0 } ?: deTodo ?: deServicio.fps,
            // Sin acceso al procesador queda la de la batería, que es la única que Android enseña.
            grados = deServicio.grados ?: estado?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)?.takeIf { it > 0 }?.let { it / 10 },
            cpuMhz = deServicio.cpuMhz ?: nucleos.mapNotNull { leer("$it/cpufreq/scaling_cur_freq") }.maxOrNull()?.let { (it / 1000).toInt() },
            cpuMaximo = deServicio.cpuMaximo ?: maximo,
            vatios = vatios?.let { if (enchufada) -it else it },
            cpuUso = uso, fpsBajo = fotogramas.bajo, milis = fotogramas.milis, red = red,
            gradosBateria = estado?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)?.takeIf { it > 0 }?.let { it / 10 },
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

    /** Tanto por ciento de batería que se va en una hora. */
    private fun porHora(): Int? {
        val v = media.takeIf { it > .3 && (medidas.vatios ?: 0.0) > 0 } ?: return null
        val carga = bateria.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER).takeIf { it > 0 } ?: return null
        val lleva = medidas.bateria?.takeIf { it > 3 } ?: return null
        return (v / (carga / 1e6 * 3.87 * 100 / lleva) * 100).toInt().takeIf { it in 1..200 }
    }

    private fun horasYMinutos(t: Int) = if (t >= 60) "${t / 60} h ${t % 60} min" else "$t min"

    /** Nombre y valor de la batería que queda o, enchufada, de lo que falta para llenarse. */
    fun autonomia(): Pair<String, String> = llena?.let { if (it > 0) "Llena en" to horasYMinutos(it) else "Queda" to "Cargando" } ?: ("Queda" to (resta?.let(::horasYMinutos) ?: "Midiendo"))

    /** Con su unidad, para leerlo suelto y no en una fila de datos. */
    fun conUnidad(d: Dato): String? = texto(d)?.let { t -> when (d) { Dato.VATIOS -> "$t W"; Dato.RELOJ -> "$t GHz"; Dato.RELOJ_GPU -> "$t MHz"; Dato.MILIS -> "$t ms"; Dato.GASTO -> "$t por hora"; else -> t } }

    /** Texto de cada dato, o nulo si no se conoce. */
    fun texto(d: Dato): String? = medidas.let { m ->
        when (d) {
            Dato.FPS -> m.fps?.toString()
            Dato.GRADOS -> m.grados?.let { "$it°" }
            Dato.BAJO -> m.fpsBajo?.toString()
            Dato.MILIS -> m.milis?.let { "%.1f".format(espanol, it) }
            Dato.CPU -> m.cpuUso?.let { "$it %" }
            Dato.RELOJ -> m.cpuMhz?.takeIf { it >= 100 }?.let { "%.1f".format(espanol, it / 1000.0) }
            Dato.GPU -> m.gpuUso?.let { "$it %" }
            Dato.RELOJ_GPU -> m.gpuMhz?.toString()
            Dato.GRADOS_GPU -> m.gradosGpu?.let { "$it°" }
            Dato.GRADOS_BATERIA -> m.gradosBateria?.let { "$it°" }
            Dato.MEMORIA_JUEGO -> m.memoriaJuego?.let { "%.1f GB".format(espanol, it) }
            Dato.GASTO -> porHora()?.let { "$it %" }
            Dato.RED -> m.red?.let { if (it >= 100_000) "%.1f MB/s".format(espanol, it / 1e6) else "${it / 1000} KB/s" }
            Dato.DESCARGA -> descarga()?.let { "$it %" }
            Dato.SESION -> desde()?.let { t -> ((System.currentTimeMillis() - t) / 60_000).let { if (it >= 60) "${it / 60} h ${it % 60}" else "$it min" } }
            Dato.VATIOS -> m.vatios?.let { if (it < 0) "+%.1f".format(espanol, -it) else "%.1f".format(espanol, it) }
            Dato.BATERIA -> m.bateria?.let { "$it %" }
            Dato.RESTA -> resta?.let(::horasYMinutos)
            Dato.MEMORIA -> m.memoria?.let { "%.1f GB".format(espanol, it) }
            Dato.VENTILADOR -> m.ventilador?.let { "$it %" }
            Dato.HORA -> java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("H:mm"))
        }
    }

    /** De 0 a 1, para las barras. */
    fun parte(d: Dato): Float? = medidas.let { m ->
        when (d) {
            Dato.GRADOS -> m.grados?.let { (it - 25) / 70f }
            Dato.GRADOS_GPU -> m.gradosGpu?.let { (it - 25) / 70f }
            Dato.GRADOS_BATERIA -> m.gradosBateria?.let { (it - 15) / 40f }
            Dato.CPU -> m.cpuUso?.let { it / 100f }
            Dato.RELOJ -> m.cpuMhz?.let { a -> m.cpuMaximo?.let { a.toFloat() / it } }
            Dato.GPU -> m.gpuUso?.let { it / 100f }
            Dato.RELOJ_GPU -> m.gpuMhz?.let { a -> m.gpuMaximo?.takeIf { it > 0 }?.let { a.toFloat() / it } }
            Dato.BAJO -> m.fpsBajo?.let { b -> m.fps?.takeIf { it > 0 }?.let { b.toFloat() / it } }
            Dato.VATIOS -> m.vatios?.let { abs(it).toFloat() / 25f }
            Dato.BATERIA -> m.bateria?.let { it / 100f }
            Dato.MEMORIA -> m.memoria?.let { a -> m.memoriaTotal?.let { (a / it).toFloat() } }
            Dato.VENTILADOR -> m.ventilador?.let { it / 100f }
            else -> null
        }
    }?.coerceIn(0f, 1f)
}
