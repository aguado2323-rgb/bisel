package com.bisel.launcher

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.io.File

/**
 * Bisel es la pantalla de inicio: si algo lo cierra al abrirse, no hay a dónde volver. Tras tres arranques
 * seguidos que no llegan a los veinte segundos, el siguiente deja fuera lo que más carga la gráfica.
 */
object Arranque {
    var seguro = false
        private set
    private val reloj = Handler(Looper.getMainLooper())
    private var empezado = false

    private fun archivo(c: Context) = File(c.filesDir, "arranques")

    fun empieza(c: Context) {
        if (empezado) return
        empezado = true
        val n = runCatching { archivo(c).readText().trim().toInt() }.getOrDefault(0)
        seguro = n >= 3
        if (seguro) Log.w("Bisel", "Arranque a salvo tras $n cierres")
        runCatching { archivo(c).writeText("${n + 1}") }
        reloj.postDelayed({ bien(c) }, 20_000)
    }

    /** Ha aguantado, o se ha ido a segundo plano por su pie. */
    fun bien(c: Context) { if (empezado) archivo(c).delete() }
}
