package com.bisel.launcher

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Guarda por qué se cerró Bisel la última vez, para poder contarlo. No sale de la consola. */
object Cierres {
    private fun archivo(c: Context) = File(c.filesDir, "cierre.txt")
    private fun visto(c: Context) = File(c.filesDir, "cierre-visto")

    fun vigilar(c: Context) {
        val app = c.applicationContext
        val antes = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { hilo, e ->
            runCatching { archivo(app).writeText(texto(System.currentTimeMillis(), Log.getStackTraceString(e))) }
            antes?.uncaughtException(hilo, e)
        }
        // Lo que no pasa por ahí (falta de memoria, bloqueos, la gráfica) lo sabe Android.
        runCatching {
            val u = app.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(app.packageName, 0, 5).firstOrNull() ?: return@runCatching
            if (u.timestamp <= (visto(app).takeIf { it.exists() }?.readText()?.toLongOrNull() ?: 0L)) return@runCatching
            visto(app).writeText(u.timestamp.toString())
            val porque = when (u.reason) {
                ApplicationExitInfo.REASON_CRASH -> null
                ApplicationExitInfo.REASON_CRASH_NATIVE -> "Fallo en una parte nativa"
                ApplicationExitInfo.REASON_ANR -> "Bisel dejó de responder"
                ApplicationExitInfo.REASON_LOW_MEMORY -> "Android se quedó sin memoria"
                else -> null
            } ?: return@runCatching
            val rastro = runCatching { u.traceInputStream?.bufferedReader()?.useLines { l -> l.dropWhile { "\"main\"" !in it }.take(40).joinToString("\n") } }.getOrNull().orEmpty()
            archivo(app).writeText(texto(u.timestamp, "$porque, ${u.pss / 1024} MB\n${u.description.orEmpty()}\n$rastro"))
        }
    }

    private fun texto(cuando: Long, que: String) = "${SimpleDateFormat("d/M H:mm", Locale.ROOT).format(Date(cuando))}  Bisel ${BuildConfig.VERSION_NAME}, Android ${Build.VERSION.RELEASE}, ${Build.MODEL}\n$que"

    fun ultimo(c: Context): String? = archivo(c).takeIf { it.exists() }?.readText()

    /** Lo que cabe en una foto: el error y por dónde pasó. */
    fun resumen(t: String): String {
        val l = t.lines().filter { it.isNotBlank() }
        val causa = l.lastOrNull { it.startsWith("Caused by") }
        return (l.take(2) + listOfNotNull(causa) + l.filter { it.trim().startsWith("at ") }.take(7).map { it.trim().removePrefix("at ").substringBefore('(').takeLast(70) + "(" + it.substringAfter('(').takeLast(40) }).joinToString("\n") { it.take(150) }
    }
}
