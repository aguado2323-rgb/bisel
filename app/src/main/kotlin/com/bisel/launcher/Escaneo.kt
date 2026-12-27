package com.bisel.launcher

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bisel.nucleo.Escaner
import com.bisel.nucleo.Juego
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * La búsqueda de juegos en las carpetas, siempre de una en una. Lo que se pida mientras busca interrumpe esa vuelta, que
 * ya no guarda ni enseña nada, y se junta en una sola nueva con las carpetas de ese momento.
 */
class Escaneo(
    private val ambito: CoroutineScope, private val disco: CoroutineDispatcher = Dispatchers.IO,
    private val raices: suspend () -> List<String>,
    private val antes: () -> List<Juego>,
    private val mirar: (List<File>, List<Juego>, () -> Boolean) -> Escaner.Vuelta = { r, a, seguir -> Escaner.mirar(r, a, seguir) },
    /** Escribe la biblioteca, si al llegarle el turno sigue haciendo falta. */
    private val guardar: (List<Juego>, () -> Boolean) -> Unit,
    private val publicar: (List<String>, Escaner.Vuelta) -> Unit,
    /** Lo que se hace con calma cuando ya se ven los juegos. */
    private val despues: suspend () -> Unit,
    private val anotar: (String, Throwable) -> Unit = { t, e -> Log.w("Bisel", t, e) }
) {
    @Volatile private var pedida = 0
    private var luego: Job? = null

    var buscando by mutableStateOf(false)
        private set

    fun pedir() {
        pedida++
        luego?.cancel()
        if (buscando) return
        buscando = true
        ambito.launch {
            try { while (!vuelta()) Unit } finally { buscando = false }
            luego = ambito.launch { despues() }
        }
    }

    /** Falso si mientras tanto se ha pedido otra. */
    private suspend fun vuelta(): Boolean {
        val esta = pedida
        val vigente = { pedida == esta }
        try {
            val rs = raices()
            val tenia = antes()
            val vuelta = withContext(disco) {
                try {
                    mirar(rs.map(::File), tenia, vigente).also { v ->
                        // Sin sitio en el disco los juegos se ven igual, y el índice de antes sigue entero.
                        runCatching { guardar(v.juegos, vigente) }.onFailure { if (it !is Escaner.Interrumpido) anotar("No se ha guardado la biblioteca", it) }
                    }
                } catch (_: Escaner.Interrumpido) { null }
            }
            if (vuelta != null && vigente()) publicar(rs, vuelta)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            anotar("Búsqueda fallida", e)
        }
        return vigente()
    }
}
