package com.bisel.launcher

import android.annotation.SuppressLint
import android.content.Context
import android.os.IBinder
import android.os.Parcel
import android.provider.Settings
import java.io.File

/**
 * Servicio propio de las consolas AYN que cambia el rendimiento y el ventilador. Lo usan también otros
 * launchers. En cualquier otro aparato no existe y estas opciones no aparecen.
 */
object Consola {
    private val servicio: IBinder? by lazy @SuppressLint("PrivateApi", "DiscouragedPrivateApi") {
        runCatching { Class.forName("android.os.ServiceManager").getDeclaredMethod("getService", String::class.java).invoke(null, "PServerBinder") as? IBinder }.getOrNull()
    }

    val disponible: Boolean get() = servicio != null

    val rendimientos = listOf("Normal", "Alto", "Máximo")
    val ventiladores = mapOf(1 to "Silencioso", 4 to "Automático", 5 to "Deportivo")

    /** Un control del aparato que se guarda en los ajustes del sistema. Los que no existen en una consola no se enseñan. */
    class Control(val id: String, val nombre: String, val explicacion: String, val claves: List<String>, val valores: List<Pair<String, String>>)

    private val siNo = listOf("0" to "No", "1" to "Sí")

    /** Nombres que usa el firmware de AYN. Entre varias claves vale la primera que exista; las demás se escriben igual. */
    val controles = listOf(
        Control("rendimiento", "Rendimiento", "Más potencia gasta más batería y calienta más.", listOf("performance_mode"), listOf("0" to "Normal", "1" to "Alto", "2" to "Máximo")),
        Control("ventilador", "Ventilador", "", listOf("fan_Service_mode", "fan_mode"), listOf("1" to "Silencioso", "4" to "Automático", "5" to "Deportivo")),
        Control("hercios", "Pantalla", "Imágenes por segundo de la pantalla. Con 60 dura más la batería.", listOf("peak_refresh_rate", "min_refresh_rate"), listOf("60.0" to "60 Hz", "120.0" to "120 Hz")),
        Control("foco", "Mando en", "Qué pantalla recibe los botones.", listOf("screen_focus_lock"), listOf("0" to "La que toques", "1" to "Siempre arriba", "2" to "Siempre abajo")),
        Control("gatillos", "Gatillos", "Los juegos antiguos suelen pedirlos digitales.", listOf("trigger_input_mode"), listOf("0" to "Analógicos", "1" to "Digitales", "2" to "Los dos")),
        Control("vibracion", "Vibración", "", listOf("vibrate_on"), siNo),
        Control("raton", "Mando como ratón", "", listOf("global_gamepad_to_mouse_mode"), siNo),
        Control("inicio", "Inicio con doble pulsación", "Evita salir del juego sin querer.", listOf("prevent_press_home_accidentally"), siNo),
        Control("directa", "Corriente directa", "Enchufada, juega sin cargar la batería. La cuida en sesiones largas.", listOf("is_charging_separation"), siNo),
        Control("carga80", "Cargar solo al 80 %", "Alarga la vida de la batería.", listOf("percent_80_charge_limit"), siNo)
    )

    private const val VOLUMEN_ABAJO = "secondary_screen_volume_level"
    private const val VOLUMEN_ABAJO_OIDO = "secondary_screen_volume_level_for_headphones"

    /** Valor de cada control que tiene esta consola, más el volumen de la segunda pantalla. */
    fun estado(): Map<String, String> {
        if (!disponible) return emptyMap()
        val claves = controles.flatMap { it.claves } + VOLUMEN_ABAJO
        val r = ejecutar("for k in ${claves.joinToString(" ")}; do echo \"${'$'}k ${'$'}(settings get system ${'$'}k)\"; done") ?: return emptyMap()
        return r.lines().mapNotNull { l -> l.trim().split(' ', limit = 2).takeIf { it.size == 2 && it[1] != "null" && it[1].isNotEmpty() }?.let { it[0] to it[1] } }.toMap()
    }

    fun valor(c: Control, estado: Map<String, String>): String? = c.claves.firstNotNullOfOrNull { estado[it] }?.let { v -> if (c.id == "hercios") (if ((v.toFloatOrNull() ?: 0f) > 90f) "120.0" else "60.0") else v }

    fun poner(c: Control, valor: String, estado: Map<String, String>) {
        c.claves.filter { it in estado || c.id == "hercios" }.forEach { ejecutar("settings put system $it $valor") }
    }

    fun volumenAbajo(estado: Map<String, String>): Int? = estado[VOLUMEN_ABAJO]?.toIntOrNull()?.let { (it * 100 + 7) / 15 }

    /**
     * El volumen de la pantalla de abajo, preguntado directamente. La Thor se lo aplica a todo lo que suena de una app que ocupe esa pantalla,
     * también a lo que suena arriba. Con auriculares usa otro, si lo tiene. Nulo en lo que no lo tiene.
     */
    fun volumenAbajo(contexto: Context, auriculares: Boolean): Int? = claveVolumen(contexto, auriculares)?.let { (it.second * 100 + 7) / 15 }

    fun ponerVolumenAbajo(contexto: Context, auriculares: Boolean, tanto: Int) {
        claveVolumen(contexto, auriculares)?.let { ejecutar("settings put system ${it.first} ${(tanto.coerceIn(0, 100) * 15 + 50) / 100}") }
    }

    private fun claveVolumen(contexto: Context, auriculares: Boolean): Pair<String, Int>? = (if (auriculares) listOf(VOLUMEN_ABAJO_OIDO, VOLUMEN_ABAJO) else listOf(VOLUMEN_ABAJO)).firstNotNullOfOrNull { k ->
        // Android puede negar a una app la lectura de una clave que no conoce: entonces lo pregunta el servicio.
        (runCatching { Settings.System.getString(contexto.contentResolver, k) }.getOrNull() ?: ejecutar("settings get system $k"))?.trim()?.toIntOrNull()?.let { k to it }
    }

    fun ponerVolumenAbajo(tanto: Int) { ejecutar("settings put system $VOLUMEN_ABAJO ${(tanto.coerceIn(0, 100) * 15 + 50) / 100}") }

    /** Deja que Bisel dibuje encima de los juegos sin pasar por los ajustes de Android. */
    fun permitirEncima(paquete: String): Boolean = permitir(paquete, "SYSTEM_ALERT_WINDOW")

    fun permitir(paquete: String, permiso: String): Boolean = disponible && Regex("[A-Za-z0-9_.]+").matches(paquete) && ejecutar("appops set --uid $paquete $permiso allow && echo si") == "si"

    /** Como pulsar el botón de encendido. */
    fun dormir(): Boolean = disponible && ejecutar("input keyevent 26 && echo si") == "si"

    /** Sensores y fotogramas. El guion se deja escrito una vez, porque se repite cada segundo. */
    fun medir(contexto: Context, paquete: String?): String? {
        if (!disponible) return null
        val g = File(contexto.getExternalFilesDir(null) ?: return null, "medir.sh")
        if (!g.isFile || g.length() != com.bisel.nucleo.Telemetria.guion.toByteArray().size.toLong()) runCatching { g.writeText(com.bisel.nucleo.Telemetria.guion) }.onFailure { return null }
        return ejecutar(real("sh '${g.absolutePath}' ${paquete?.takeIf { Regex("[A-Za-z0-9_.]+").matches(it) } ?: ""}"))
    }

    /** Qué procesos trabajan, con el guion y las órdenes de [com.bisel.nucleo.Reposo]. */
    fun procesos(contexto: Context, orden: String): String? {
        if (!disponible || !Regex("[a-z0-9 ,]+").matches(orden)) return null
        val g = File(contexto.getExternalFilesDir(null) ?: return null, "procesos.sh")
        if (runCatching { g.readText() }.getOrNull() != com.bisel.nucleo.Reposo.guion) runCatching { g.writeText(com.bisel.nucleo.Reposo.guion) }.onFailure { return null }
        return ejecutar(real("sh '${g.absolutePath}' $orden"))
    }

    /** Guarda una captura de cada pantalla. Devuelve los archivos creados, la principal primero. */
    fun capturar(carpeta: File, nombre: String): List<File> {
        if (!disponible) return emptyList()
        ejecutar(real("mkdir -p '${carpeta.absolutePath}'"))
        val ids = ejecutar("dumpsys SurfaceFlinger --display-id | grep -oE 'Display [0-9]+' | cut -d' ' -f2")?.lines().orEmpty().filter { it.isNotBlank() && it.all(Char::isDigit) }
        return ids.take(2).mapIndexedNotNull { i, id ->
            val f = File(carpeta, "$nombre-${i + 1}.png")
            ejecutar(real("screencap -p -d $id '${f.absolutePath}'; chmod 664 '${f.absolutePath}'"))
            f.takeIf { it.length() > 0 }
        }
    }

    /** Detiene los procesos del juego donde están, o los deja seguir. */
    fun congelar(paquete: String, si: Boolean): Boolean =
        disponible && Regex("[A-Za-z0-9_.]+").matches(paquete) && ejecutar("for p in ${'$'}(pidof $paquete); do kill -${if (si) "STOP" else "CONT"} ${'$'}p; done; echo si")?.endsWith("si") == true

    /** Esa app tiene algún proceso en marcha. Nulo si aquí no se puede saber. */
    fun vivo(paquete: String): Boolean? = if (!disponible || !Regex("[A-Za-z0-9_.]+").matches(paquete)) null else ejecutar("pidof $paquete > /dev/null && echo si || echo no")?.let { it == "si" }

    /**
     * Esa app tiene algo abierto a lo que volver. No basta con que tenga procesos: Android los guarda un tiempo después de que se haya cerrado
     * el juego. Nulo si no se puede saber.
     */
    fun sigue(paquete: String): Boolean? = if (!disponible || !Regex("[A-Za-z0-9_.]+").matches(paquete)) null else
        when (ejecutar("pidof $paquete > /dev/null || { echo no; exit; }; l=${'$'}(am stack list); [ -n \"${'$'}l\" ] || exit; echo \"${'$'}l\" | grep -qF ' $paquete/' && echo si || echo no")?.trim()) { "si" -> true; "no" -> false; else -> null }

    /** La app que se ve en esa pantalla. Nulo si aquí no se puede saber. */
    fun delante(pantalla: Int): String? = if (!disponible) null else ejecutar("am stack list | grep -E 'displayId=|visible=true'")?.let { com.bisel.nucleo.Pilas.delante(it, pantalla) }

    /** Hay algo encima de Bisel en esa pantalla. Nulo si aquí no se puede saber. */
    fun tapa(contexto: Context, paquete: String, pantalla: Int): Boolean? {
        if (!disponible || !Regex("[A-Za-z0-9_.]+").matches(paquete)) return null
        val g = File(contexto.getExternalFilesDir(null) ?: return null, "ventanas.sh")
        if (runCatching { g.readText() }.getOrNull() != com.bisel.nucleo.Ventanas.guion) runCatching { g.writeText(com.bisel.nucleo.Ventanas.guion) }.onFailure { return null }
        return com.bisel.nucleo.Ventanas.leer(ejecutar(real("sh '${g.absolutePath}' $paquete $pantalla ${contexto.packageName}")))
    }

    /** Pasa el juego a la otra pantalla sin cerrarlo. */
    fun mover(paquete: String, pantalla: Int): Boolean {
        if (!disponible || !Regex("[A-Za-z0-9_.]+").matches(paquete)) return false
        val tarea = ejecutar("am stack list | grep -B8 -F '$paquete/' | grep -oE 'RootTask id=[0-9]+' | tail -n1 | cut -d= -f2")?.trim()?.toIntOrNull() ?: return false
        return ejecutar("am display move-stack $tarea $pantalla && echo si")?.endsWith("si") == true
    }

    /**
     * Del texto que escribe la orden, el servicio solo entrega el primer renglón. Por eso se manda todo en uno,
     * con un carácter que no usa nadie en el sitio de cada salto.
     */
    private fun ejecutar(orden: String): String? {
        val s = servicio ?: return null
        val datos = Parcel.obtain()
        val respuesta = Parcel.obtain()
        return try {
            datos.writeStringArray(arrayOf("( $orden ) 2>/dev/null | tr '\\n' '\\001'; echo", "1"))
            if (!s.transact(0, datos, respuesta, 0)) null else respuesta.createByteArray()?.toString(Charsets.UTF_8)?.replace('\u0001', '\n')?.trim()?.takeIf { it != "null" }
        } catch (_: Exception) {
            null
        } finally {
            datos.recycle()
            respuesta.recycle()
        }
    }

    /** Cierra una app del todo. Falso si aquí no se puede. */
    fun cerrar(paquete: String): Boolean = disponible && Regex("[A-Za-z0-9_.]+").matches(paquete) && ejecutar("am force-stop $paquete && echo si") == "si"

    /** La Thor guarda el ventilador en fan_Service_mode; otras consolas de AYN, en fan_mode. */
    private val claveVentilador: String by lazy { if (ejecutar("settings get system fan_Service_mode")?.toIntOrNull() != null) "fan_Service_mode" else "fan_mode" }

    fun leer(): Perfil = Perfil(ejecutar("settings get system performance_mode")?.toIntOrNull(), ejecutar("settings get system $claveVentilador")?.toIntOrNull())

    fun aplicar(p: Perfil) {
        p.rendimiento?.let { ejecutar("settings put system performance_mode $it") }
        p.ventilador?.let { ejecutar("settings put system $claveVentilador $it") }
    }

    /** El servicio no siempre ve el almacenamiento como las apps: por debajo es siempre esta carpeta. */
    private val real: Boolean by lazy { ejecutar("[ -d /data/media/0/Android/data ] && echo si") == "si" }

    private fun real(texto: String) = if (real) texto.replace("/storage/emulated/0/", "/data/media/0/") else texto

    /**
     * Ejecuta un guion con los permisos del servicio y devuelve lo que escribe. El guion y su salida
     * pasan por archivos: la llamada directa no admite textos largos.
     */
    fun guion(contexto: Context, cuerpo: String): String? {
        if (!disponible) return null
        val dir = File(contexto.getExternalFilesDir(null) ?: return null, "guiones").apply { mkdirs() }
        val g = File.createTempFile("orden", ".sh", dir)
        val salida = File(g.path + ".txt")
        return try {
            g.writeText(real(cuerpo) + "\n")
            ejecutar(real("sh '${g.absolutePath}' > '${salida.absolutePath}' 2>/dev/null; chmod 666 '${salida.absolutePath}'")) ?: ""
            salida.takeIf { it.canRead() }?.readText()
        } catch (_: java.io.IOException) {
            null
        } finally {
            g.delete()
            salida.delete()
        }
    }

    /** Carpeta que ven tanto la app como el servicio. */
    fun carpetaTrabajo(c: Context) = File(c.getExternalFilesDir(null) ?: c.filesDir, "partidas")
}
