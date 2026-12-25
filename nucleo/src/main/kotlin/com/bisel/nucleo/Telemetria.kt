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
    val bateria: Int? = null
)

/**
 * Lectura de sensores. El guion se ejecuta con el servicio de la consola, que puede leer lo que Android
 * no deja a las apps, y escribe una línea "clave valor" por dato.
 */
object Telemetria {
    /**
     * $1 es el paquete del juego. Los fotogramas salen de su propia capa, no de la pantalla: así no cuentan
     * los de Bisel ni los de la otra pantalla.
     */
    val guion = """
        l() { [ -r "${'$'}2" ] && echo "${'$'}1 ${'$'}(cat "${'$'}2" 2>/dev/null | head -n1)"; }
        for z in /sys/class/thermal/thermal_zone*; do
          t=${'$'}(cat ${'$'}z/type 2>/dev/null)
          case "${'$'}t" in cpu*|soc*|gpuss*|mtktscpu*) echo "zona ${'$'}t ${'$'}(cat ${'$'}z/temp 2>/dev/null)";; esac
        done
        m=0; for c in /sys/devices/system/cpu/cpu[0-9]*; do n=${'$'}(cat ${'$'}c/cpufreq/cpuinfo_max_freq 2>/dev/null || echo 0); [ "${'$'}n" -ge "${'$'}m" ] && { m=${'$'}n; g=${'$'}c; }; done
        echo "cpumax ${'$'}m"; l cpu ${'$'}g/cpufreq/scaling_cur_freq
        k=/sys/class/kgsl/kgsl-3d0; l gpu ${'$'}k/devfreq/cur_freq; l gpumax ${'$'}k/devfreq/max_freq; l gpuuso ${'$'}k/gpu_busy_percentage
        b=/sys/class/power_supply/battery; l corriente ${'$'}b/current_now; l tension ${'$'}b/voltage_now
        l ventilador /sys/class/gpio5_pwm2/speed
        if [ -n "${'$'}1" ]; then
          c=${'$'}(dumpsys SurfaceFlinger --list 2>/dev/null | grep -F "${'$'}1" | grep -E 'SurfaceView' | grep -vE 'Background|bbq|Bounds' | tail -n1)
          [ -z "${'$'}c" ] && c=${'$'}(dumpsys SurfaceFlinger --list 2>/dev/null | grep -F "${'$'}1" | grep -F '/' | grep -vE 'Background|ActivityRecord|Bounds|Splash' | tail -n1)
          [ -n "${'$'}c" ] && { echo fotogramas; dumpsys SurfaceFlinger --latency "${'$'}c" 2>/dev/null | tail -n 127; }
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
            vatios = n("tension")?.let { t -> corriente?.let { kotlin.math.abs(it / 1e6 * t / 1e6) } }
        )
    }

    /** La más caliente de las del procesador. Las que no tienen sensor devuelven valores absurdos. */
    private fun grados(l: List<String>): Int? {
        val zonas = l.filter { it.startsWith("zona ") }.mapNotNull { x -> x.split(' ').let { p -> p.getOrNull(2)?.toLongOrNull()?.let { p[1] to if (it > 1000) (it / 1000).toInt() else it.toInt() } } }.filter { it.second in 10..125 }
        return (zonas.filter { it.first.startsWith("cpu") }.ifEmpty { zonas }).maxOfOrNull { it.second }
    }

    /**
     * Cada renglón son tres tiempos en nanosegundos: cuándo se quiso enseñar, cuándo se enseñó y cuándo
     * estuvo listo. Se cuentan los del último segundo que hay registrado.
     */
    internal fun fps(renglones: List<String>): Int? {
        val t = renglones.mapNotNull { it.trim().split(Regex("\\s+")).takeIf { p -> p.size == 3 }?.get(1)?.toLongOrNull() }.filter { it in 1 until Long.MAX_VALUE }.sorted()
        if (t.size < 3) return if (renglones.isEmpty()) null else 0
        val ultimos = t.filter { it > t.last() - 1_000_000_000L }
        if (ultimos.size < 2) return ultimos.size
        return ((ultimos.size - 1) * 1e9 / (ultimos.last() - ultimos.first())).let { Math.round(it).toInt() }
    }
}
