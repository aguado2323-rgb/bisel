package com.bisel.launcher.descargas

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** A qué velocidad va lo que se está bajando y cuánto le queda. */
class Ritmo(private val reloj: () -> Long = System::currentTimeMillis) {
    /** Bytes por segundo de lo que se está bajando, suavizado. */
    private var velocidad by mutableStateOf(0L)
    private var marca = Triple("", 0L, 0L)

    fun medir(id: String, hecho: Long) {
        val ahora = reloj()
        val (otro, antes, cuando) = marca
        if (otro != id || hecho < antes) { marca = Triple(id, hecho, ahora); velocidad = 0; return }
        if (ahora - cuando < 1_000) return
        val v = (hecho - antes) * 1000 / (ahora - cuando)
        velocidad = if (velocidad == 0L) v else (velocidad * 2 + v) / 3
        marca = Triple(id, hecho, ahora)
    }

    /** A qué velocidad va y cuánto le queda. */
    fun de(d: Descarga): String {
        if (marca.first != d.id || velocidad <= 0 || d.fase != Descarga.Fase.BAJANDO) return ""
        if (d.total <= 0) return "${Descargas.tamano(velocidad)} por segundo"
        val s = (d.total - d.hecho) / velocidad
        return "${Descargas.tamano(velocidad)} por segundo, " + if (s < 60) "menos de un minuto" else if (s < 3600) "${s / 60} min" else "${s / 3600} h ${s % 3600 / 60} min"
    }
}
