package com.bisel.launcher

import android.annotation.SuppressLint
import android.content.Context
import android.os.IBinder
import android.os.Parcel
import java.io.File
import java.io.IOException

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

    fun leer(): Perfil = Perfil(ejecutar("settings get system performance_mode")?.toIntOrNull(), ejecutar("settings get system fan_mode")?.toIntOrNull())

    fun aplicar(p: Perfil) {
        p.rendimiento?.let { ejecutar("settings put system performance_mode $it") }
        p.ventilador?.let { ejecutar("settings put system fan_mode $it") }
    }

    private fun comillas(t: String) = "'" + t.replace("'", "'\\''") + "'"

    /** Copia una carpeta de Android/data a [destino], que la app sí puede leer. */
    fun sacar(origen: String, destino: File) {
        destino.deleteRecursively()
        destino.mkdirs()
        guion(destino, "[ -d ${comillas(origen)} ] || exit 3\ncp -rp ${comillas("$origen/.")} ${comillas(destino.absolutePath)}\nchmod -R 777 ${comillas(destino.absolutePath)}")
    }

    /** Copia [origen] sobre una carpeta de Android/data, con el mismo dueño que tenía. */
    fun meter(origen: File, destino: String) {
        guion(origen, "[ -d ${comillas(destino)} ] || exit 3\nD=\$(stat -c %u:%g ${comillas(destino)})\ncp -r ${comillas(origen.absolutePath + "/.")} ${comillas(destino)}\nchown -R \$D ${comillas(destino)}")
    }

    private fun guion(cerca: File, cuerpo: String) {
        if (!disponible) throw IOException("Esta consola no permite leer esa carpeta")
        val g = File(cerca.parentFile, cerca.name + ".sh")
        try {
            g.writeText("$cuerpo\necho hecho\n")
            g.setReadable(true, false)
            if (ejecutar("sh ${comillas(g.absolutePath)}")?.contains("hecho") != true) throw IOException("La consola no ha podido copiar las partidas")
        } finally {
            g.delete()
        }
    }

    fun carpetaTrabajo(c: Context) = File(c.getExternalFilesDir(null) ?: c.filesDir, "partidas")
}
