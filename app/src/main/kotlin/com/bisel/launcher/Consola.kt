package com.bisel.launcher

import android.annotation.SuppressLint
import android.content.Context
import android.os.IBinder
import android.os.Parcel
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

    private fun ejecutar(orden: String): String? {
        val s = servicio ?: return null
        val datos = Parcel.obtain()
        val respuesta = Parcel.obtain()
        return try {
            datos.writeStringArray(arrayOf(orden, "1"))
            if (!s.transact(0, datos, respuesta, 0)) null else respuesta.createByteArray()?.toString(Charsets.UTF_8)?.trim()?.takeIf { it != "null" }
        } catch (_: Exception) {
            null
        } finally {
            datos.recycle()
            respuesta.recycle()
        }
    }

    /** Cierra una app del todo. Falso si aquí no se puede. */
    fun cerrar(paquete: String): Boolean = disponible && Regex("[A-Za-z0-9_.]+").matches(paquete) && ejecutar("am force-stop $paquete && echo si") == "si"

    fun leer(): Perfil = Perfil(ejecutar("settings get system performance_mode")?.toIntOrNull(), ejecutar("settings get system fan_mode")?.toIntOrNull())

    fun aplicar(p: Perfil) {
        p.rendimiento?.let { ejecutar("settings put system performance_mode $it") }
        p.ventilador?.let { ejecutar("settings put system fan_mode $it") }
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
