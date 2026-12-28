package com.bisel.nucleo

/** Lo que mide la consola en un momento. Lo que no se puede leer queda nulo y no se enseña. */
data class Medidas(
    val fps: Int? = null,
    /** Grados del procesador. */
    val grados: Int? = null,
    /** Ventilador, en tanto por ciento. */
    val ventilador: Int? = null,
    val cpuMhz: Int? = null, val cpuMaximo: Int? = null,
    val gpuMhz: Int? = null, val gpuMaximo: Int? = null, /** Ocupación de la gráfica, en tanto por ciento. */ val gpuUso: Int? = null,
    /** Lo que gasta la consola; negativo si está cargando. */
    val vatios: Double? = null,
    val memoria: Double? = null, val memoriaTotal: Double? = null,
    val bateria: Int? = null,
    /** Media del 1 % de fotogramas más lentos del último minuto, en imágenes por segundo: lo que se nota como tirones. */
    val fpsBajo: Int? = null,
    /** Milisegundos entre fotogramas. */
    val milis: Double? = null,
    val gradosGpu: Int? = null, val gradosBateria: Int? = null,
    /** Ocupación del procesador, en tanto por ciento. */
    val cpuUso: Int? = null,
    /** Memoria que ocupa el juego, en gigas. */
    val memoriaJuego: Double? = null,
    /** Miliamperios que salen de la batería. */
    val miliamperios: Int? = null,
    /** Lo que se recibe por la red, en bytes por segundo. */
    val red: Long? = null,
    /** Cuentas del procesador desde que se encendió: ocupado y total. Para saber el uso hacen falta dos medidas. */
    val cuentas: Pair<Long, Long>? = null,
    /** Fotogramas que ha compuesto la consola desde que se encendió, en todas sus pantallas. */
    val cuadros: Long? = null
)

/**
 * Fotogramas del último minuto. La consola solo guarda los 127 últimos, así que se van sumando los nuevos
 * de cada medida; si entre dos medidas se ha perdido alguno, ese hueco no cuenta como un tirón.
 */
class Fotogramas(private val ventana: Long = 60_000_000_000L) {
    private val duran = ArrayDeque<Pair<Long, Long>>()
    private var ultimo = 0L

    fun olvidar() { duran.clear(); ultimo = 0 }

    fun sumar(tiempos: List<Long>) {
        if (tiempos.isEmpty()) return
        val seguido = ultimo > 0 && tiempos.first() <= ultimo
        // Otro reloj o el juego ha vuelto a empezar.
        if (tiempos.last() < ultimo) olvidar()
        var antes = if (seguido) ultimo else tiempos.first()
        tiempos.filter { it > antes }.forEach { t ->
            // Más de un segundo sin dibujar es una carga o una pausa, no un tirón.
            if (t - antes < 1_000_000_000L) duran.addLast(t to t - antes)
            antes = t
        }
        ultimo = tiempos.last()
        while (duran.isNotEmpty() && duran.first().first < ultimo - ventana) duran.removeFirst()
    }

    val bajo: Int? get() {
        if (duran.size < 100) return null
        val lentos = duran.map { it.second }.sortedDescending().take((duran.size / 100).coerceAtLeast(1))
        return Math.round(1e9 / lentos.average()).toInt()
    }

    val milis: Double? get() = recientes.takeIf { it.isNotEmpty() }?.average()?.div(1e6)

    private val recientes get() = duran.filter { it.first > ultimo - 1_000_000_000L }.map { it.second }

    /** Los últimos, en milisegundos, para dibujarlos. */
    fun trazo(n: Int): List<Float> = duran.takeLast(n).map { it.second / 1e6f }
}

/**
 * Lectura de sensores. El guion se ejecuta con el servicio de la consola, que puede leer lo que Android
 * no deja a las apps, y escribe una línea "clave valor" por dato.
 */
object Telemetria {
    /**
     * $1 es el paquete del juego. Los fotogramas salen de su propia capa, no de la pantalla: así no cuentan
     * los de Bisel ni los de la otra pantalla.
     *
     * Se repite cada segundo mientras se juega, así que casi todo lo hace el propio intérprete: cada cat, grep o
     * cut es un programa más que arrancar, y con las noventa zonas de temperatura de un Snapdragon eran más de cien.
     */
    val guion = """
        l() { v=; read -r v < "${'$'}2"; [ -n "${'$'}v" ] && echo "${'$'}1 ${'$'}v"; }
        exec 2>/dev/null
        for z in /sys/class/thermal/thermal_zone*; do
          t=; read -r t < ${'$'}z/type
          case "${'$'}t" in cpu*|soc*|gpuss*|mtktscpu*) l "zona ${'$'}t" ${'$'}z/temp;; esac
        done
        m=0; for c in /sys/devices/system/cpu/cpu[0-9]*; do n=; read -r n < ${'$'}c/cpufreq/cpuinfo_max_freq; [ "${'$'}{n:-0}" -ge "${'$'}m" ] && { m=${'$'}{n:-0}; g=${'$'}c; }; done
        echo "cpumax ${'$'}m"; l cpu ${'$'}g/cpufreq/scaling_cur_freq
        k=/sys/class/kgsl/kgsl-3d0; l gpu ${'$'}k/devfreq/cur_freq; l gpumax ${'$'}k/devfreq/max_freq; l gpuuso ${'$'}k/gpu_busy_percentage
        read -r t v < /proc/stat; echo "procesador ${'$'}v"
        b=/sys/class/power_supply/battery; l corriente ${'$'}b/current_now; l tension ${'$'}b/voltage_now
        l ventilador /sys/class/gpio5_pwm2/speed
        v=${'$'}(service call SurfaceFlinger 1013); v=${'$'}{v#*Parcel\(}; echo "cuadros ${'$'}{v%%[!0-9a-f]*}"
        if [ -n "${'$'}1" ]; then
          p=${'$'}(pidof "${'$'}1"); p=${'$'}{p%% *}
          [ -n "${'$'}p" ] && while read -r t v; do [ "${'$'}t" = VmRSS: ] && { echo "ocupa ${'$'}v"; break; }; done < /proc/${'$'}p/status
          set -f; s1=; s2=; s3=; s4=; o1=; o2=
          IFS=${'$'}(printf '\nx'); IFS=${'$'}{IFS%x}
          for c in ${'$'}(dumpsys SurfaceFlinger --list); do
            case "${'$'}c" in *"${'$'}1"*) ;; *) continue;; esac
            while [ "${'$'}c" != "${'$'}{c# }" ]; do c=${'$'}{c# }; done
            c=${'$'}{c#RequestedLayerState?}; c=${'$'}{c%% parentId=*}; c=${'$'}{c%\}}
            case "${'$'}c" in
              *Background*|*ActivityRecord*|*Bounds*|*Splash*) ;;
              *SurfaceView*) s1=${'$'}s2; s2=${'$'}s3; s3=${'$'}s4; s4=${'$'}c;;
              */*) o1=${'$'}o2; o2=${'$'}c;;
            esac
          done
          IFS=${'$'}(printf ' \t\nx'); IFS=${'$'}{IFS%x}
          for c in "${'$'}s1" "${'$'}s2" "${'$'}s3" "${'$'}s4" "${'$'}o1" "${'$'}o2"; do
            [ -n "${'$'}c" ] || continue
            # Un renglón con lo que dura un fotograma y después tres tiempos por cada uno: vale el segundo.
            set -- ${'$'}(dumpsys SurfaceFlinger --latency "${'$'}c"); [ ${'$'}# -gt 3 ] || continue
            shift; while [ ${'$'}# -gt 300 ]; do shift 3; done
            n=
            while [ ${'$'}# -ge 3 ]; do
              case "${'$'}2" in *[!0-9]*|???????????????????*) ;; ??????????*) [ -n "${'$'}n" ] || echo fotogramas; n=1; echo "${'$'}2";; esac
              shift 3
            done
            [ -z "${'$'}n" ] || break
          done
        fi
    """.trimIndent()

    fun leer(salida: String): Medidas {
        val (datos, cuadros) = salida.lines().let { l -> l.indexOf("fotogramas").let { i -> if (i < 0) l to emptyList() else l.take(i) to l.drop(i + 1) } }
        val m = datos.mapNotNull { x -> x.trim().split(' ', limit = 2).takeIf { it.size == 2 && it[0] != "zona" }?.let { it[0] to it[1].trim() } }.toMap()
        fun n(clave: String) = m[clave]?.filter { it.isDigit() || it == '-' }?.toLongOrNull()
        val corriente = n("corriente")?.let { if (kotlin.math.abs(it) < 20_000) it * 1000 else it }
        return Medidas(
            fps = fps(cuadros), grados = grados(datos), ventilador = n("ventilador")?.toInt()?.takeIf { it in 0..100 },
            cpuMhz = n("cpu")?.let { (it / 1000).toInt() }, cpuMaximo = n("cpumax")?.let { (it / 1000).toInt() }?.takeIf { it > 0 },
            gpuMhz = n("gpu")?.let { (it / 1_000_000).toInt() }, gpuMaximo = n("gpumax")?.let { (it / 1_000_000).toInt() }, gpuUso = n("gpuuso")?.toInt()?.takeIf { it in 0..100 },
            // En la mayoría de los Qualcomm la corriente es negativa al cargar; en otros, al revés. El signo lo pone quien sabe si está enchufada.
            vatios = n("tension")?.let { t -> corriente?.let { kotlin.math.abs(it / 1e6 * t / 1e6) } },
            miliamperios = corriente?.let { kotlin.math.abs(it / 1000).toInt() },
            gradosGpu = zonas(datos).filter { it.first.startsWith("gpu") }.maxOfOrNull { it.second },
            cuadros = m["cuadros"]?.toLongOrNull(16),
            memoriaJuego = n("ocupa")?.takeIf { it > 0 }?.let { it / 1e6 },
            cuentas = m["procesador"]?.trim()?.split(Regex("\\s+"))?.mapNotNull { it.toLongOrNull() }?.takeIf { it.size >= 7 }?.take(8)?.let { l -> l.sum() - l[3] - l[4] to l.sum() }
        )
    }

    /** Cuánto ha trabajado el procesador entre dos medidas. */
    fun uso(antes: Pair<Long, Long>?, ahora: Pair<Long, Long>?): Int? =
        if (antes == null || ahora == null || ahora.second <= antes.second) null else ((ahora.first - antes.first) * 100 / (ahora.second - antes.second)).toInt().coerceIn(0, 100)

    /** Cuándo se enseñó cada fotograma de los que guarda la consola, en nanosegundos. */
    fun tiempos(salida: String): List<Long> = salida.lines().let { l -> l.indexOf("fotogramas").let { i -> if (i < 0) emptyList() else l.drop(i + 1) } }.let(::tiempos)

    private fun tiempos(renglones: List<String>): List<Long> =
        renglones.mapNotNull { it.trim().split(Regex("\\s+")).let { p -> if (p.size == 3) p[1] else p.singleOrNull() }?.toLongOrNull() }.filter { it in 1 until Long.MAX_VALUE }.sorted()

    /** La más caliente de las del procesador. Las que no tienen sensor devuelven valores absurdos. */
    private fun grados(l: List<String>): Int? {
        val zonas = zonas(l)
        return (zonas.filter { it.first.startsWith("cpu") }.ifEmpty { zonas }).maxOfOrNull { it.second }
    }

    private fun zonas(l: List<String>) = l.filter { it.startsWith("zona ") }.mapNotNull { x -> x.split(' ').let { p -> p.getOrNull(2)?.toLongOrNull()?.let { p[1] to if (it > 1000) (it / 1000).toInt() else it.toInt() } } }.filter { it.second in 10..125 }

    /**
     * Cada renglón son tres tiempos en nanosegundos: cuándo se quiso enseñar, cuándo se enseñó y cuándo
     * estuvo listo. Se cuentan los del último segundo que hay registrado.
     */
    internal fun fps(renglones: List<String>): Int? {
        val t = tiempos(renglones)
        if (t.size < 3) return if (renglones.isEmpty()) null else 0
        val ultimos = t.filter { it > t.last() - 1_000_000_000L }
        if (ultimos.size < 2) return ultimos.size
        return ((ultimos.size - 1) * 1e9 / (ultimos.last() - ultimos.first())).let { Math.round(it).toInt() }
    }
}
