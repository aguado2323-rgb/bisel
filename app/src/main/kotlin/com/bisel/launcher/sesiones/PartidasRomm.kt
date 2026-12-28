package com.bisel.launcher.sesiones

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bisel.launcher.Ajustes
import com.bisel.launcher.Compartidos
import com.bisel.nucleo.Copias
import com.bisel.nucleo.Instalado
import com.bisel.nucleo.Juego
import com.bisel.nucleo.Turnos
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Lo que enseña la página Partida de un juego. Se averigua aparte porque lee el disco y pregunta al servidor. */
data class InfoPartida(val juego: String, val cargando: Boolean = true, val impedimento: String? = null, val remota: String = "", val copias: List<Copias.Copia> = emptyList())

/** Cuándo se suben y se traen las partidas y los favoritos, y qué se le dice al usuario. Cómo se hace lo sabe [Sincronia]. */
class PartidasRomm(
    private val ambito: CoroutineScope, private val sincronia: Sincronia, private val ajustes: () -> Ajustes, private val cambiar: (Ajustes.() -> Ajustes) -> Unit,
    private val consola: () -> String, private val conectado: () -> Boolean, private val avisar: (String, Boolean) -> Unit, private val explicar: (Throwable) -> String,
    /** Espera a que los ajustes estén en el disco. */
    private val confirmar: suspend () -> Boolean,
    private val disco: CoroutineDispatcher = Dispatchers.IO
) {
    /** Juegos con una partida en RomM más nueva que la que vio esta consola. */
    private var otras by mutableStateOf<Set<String>>(emptySet())

    var info by mutableStateOf<InfoPartida?>(null)
        private set

    /** Un juego, una operación: si dos subidas se cruzaran, la vieja podría quedar como la más reciente. */
    private val turnos = Turnos { Mutex() }

    fun hayOtra(j: Juego) = ajustes().partidas[j.id]?.conflicto == true || j.id in otras

    private suspend fun <T> aparte(f: () -> T): Result<T> = withContext(disco) { runCatching(f) }

    /** Al volver del juego: apunta cuál es su partida, si ha cambiado. */
    suspend fun alTerminar(s: SesionGuardada, i: Instalado, j: Juego) {
        aparte { sincronia.alTerminar(s, i, j, ajustes()) }
            .onSuccess { p -> if (p != null) cambiar { copy(partidas = partidas + (j.id to p)) } }
            .onFailure { avisar("No se ha podido mirar la partida: ${it.message}", false) }
    }

    /** Sube la partida si aquí hay algo nuevo. [antes] se llama justo antes de decir cómo ha ido. */
    fun subirSola(i: Instalado, j: Juego, antes: suspend () -> Unit = {}) {
        ambito.launch {
            turnos.con(j.id) { it.withLock {
                if (!ajustes().partidasSolas || ajustes().partidas[j.id]?.emulador != i.emulador.id) return@withLock
                aparte { if (sincronia.impedimento(i, j, ajustes()) == null) sincronia.sincronizar(i, j, ajustes(), Sincronia.Orden.AUTOMATICO) else null }
                    .onSuccess { r -> r?.let { terminado(j, it, antes) } }.onFailure { avisar("Partida sin subir: ${explicar(it)}", false) }
            } }
        }
    }

    private fun terminado(j: Juego, r: Sincronia.Resultado, antes: suspend () -> Unit = {}) {
        cambiar { copy(partidas = partidas + (j.id to r.partida)) }
        if (!r.partida.conflicto) otras = otras - j.id
        ambito.launch { antes(); avisar(r.texto, false) }
    }

    /** Al abrir la ficha: si se ha seguido en otra consola, conviene saberlo antes de jugar. */
    fun mirarSiHayOtra(i: Instalado, j: Juego) {
        if (!ajustes().partidasSolas || !sincronia.enRomm(i, j)) return
        ambito.launch {
            val f = aparte { sincronia.hayMasNueva(i, j, ajustes()) }.getOrNull()
            if (f == null) otras = otras - j.id else if (!hayOtra(j)) { otras = otras + j.id; avisar("En RomM hay una partida más nueva de este juego. Está en Partida.", false) }
        }
    }

    /** Para la página Partida. */
    fun mirar(i: Instalado?, j: Juego) {
        if (info?.juego != j.id) info = InfoPartida(j.id)
        ambito.launch {
            val a = ajustes()
            val local = withContext(disco) {
                InfoPartida(j.id, false, runCatching { sincronia.impedimento(i, j, a) }.getOrElse { it.message ?: "No se puede leer la carpeta" }, "Consultando", i?.let { sincronia.listarCopias(j, it.emulador.id) } ?: emptyList())
            }
            if (info?.juego != j.id) return@launch
            info = local
            if (local.impedimento != null || i == null) return@launch
            val r = aparte { sincronia.hayMasNueva(i, j, a) }
            if (info?.juego == j.id) info = local.copy(remota = r.fold({ f -> if (f == null) "Nada más nuevo" else "Del " + sincronia.fecha(f) }, explicar))
        }
    }

    /** [cerrar]: que el emulador no esté abierto. Falso si no se ha podido, y entonces no se trae nada. */
    fun mover(i: Instalado, j: Juego, orden: Sincronia.Orden, cerrar: suspend () -> Boolean) {
        ambito.launch {
            if (orden == Sincronia.Orden.BAJAR && !cerrar()) return@launch
            avisar("Sincronizando la partida", false)
            turnos.con(j.id) { it.withLock { aparte { sincronia.sincronizar(i, j, ajustes(), orden) }.onSuccess { r -> terminado(j, r) }.onFailure { x -> avisar(explicar(x), true) } } }
            mirar(i, j)
        }
    }

    fun recuperar(i: Instalado, j: Juego, copia: File, cerrar: suspend () -> Boolean) {
        ambito.launch {
            if (!cerrar()) return@launch
            turnos.con(j.id) { it.withLock { aparte { sincronia.recuperar(i, j, ajustes(), copia) }.onSuccess { avisar("Copia recuperada", false) }.onFailure { x -> avisar(explicar(x), true) } } }
            mirar(i, j)
        }
    }

    // Favoritos y tiempos con las otras consolas

    private var esperando: Job? = null
    private val turnoCompartir = Mutex()
    /** El usuario lo ha pedido y aún no ha empezado: aunque otro cambio ocupe su lugar, espera una respuesta. */
    private var pedido = false

    private fun puedeCompartir() = ajustes().compartir && conectado()

    /** [ya]: lo ha pedido el usuario, y se le dice cómo ha ido. */
    fun compartir(ya: Boolean) {
        if (!puedeCompartir()) return
        esperando?.cancel()
        if (ya) pedido = true
        esperando = ambito.launch {
            if (!pedido) delay(4_000)
            turnoCompartir.withLock {
                val decirlo = pedido
                pedido = false
                // Mientras esperaba se ha podido quitar el ajuste o desconectar RomM.
                if (!puedeCompartir()) return@withLock
                // Lo que ya ha empezado se termina: cortarlo a medias dejaría sin aplicar lo de la otra consola.
                withContext(NonCancellable) { mezclar(decirlo) }
            }
        }
    }

    private suspend fun mezclar(decirlo: Boolean) {
        val yo = consola()
        val enviado = ajustes().compartidos(yo)
        withContext(disco) { runCatching { sincronia.compartir(enviado) } }.onSuccess { nuevo ->
            // Mientras respondía el servidor puede haber cambiado algo aquí.
            val ahora = ajustes().compartidos(yo)
            val junto = if (ahora == enviado) nuevo else Compartidos.mezclar(enviado, ahora, nuevo)
            if (junto != ahora) cambiar { conCompartidos(junto, yo) }
            // Un acuerdo apuntado sin que lo de aquí esté en el disco haría pasar por borrado lo que falte tras un cierre, y se borraría en todas.
            val guardado = confirmar() && withContext(disco) { sincronia.acordado(nuevo) }
            if (decirlo) if (guardado) avisar("Favoritos y tiempos al día", false) else avisar("Favoritos y tiempos sin terminar de sincronizar: no se han podido guardar en esta consola. Se intentará en la próxima sincronización.", true)
        }.onFailure { if (decirlo) avisar(explicar(it), true) }
    }
}
