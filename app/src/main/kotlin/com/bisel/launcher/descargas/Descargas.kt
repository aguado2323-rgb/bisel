package com.bisel.launcher.descargas

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bisel.nucleo.Archivos
import com.bisel.launcher.red.CuentaDeRomm
import com.bisel.launcher.red.DeRomm
import com.bisel.nucleo.JuegoRomm
import com.bisel.nucleo.Romm
import com.bisel.nucleo.Temporales
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Cola de descargas, de una en una. Todo lo que no es leer o escribir pasa en el hilo de [ambito]. */
class Descargas(
    private val ambito: CoroutineScope, private val cuenta: () -> CuentaDeRomm?, private val temporales: Temporales, private val vigia: Vigia,
    private val disco: CoroutineDispatcher = Dispatchers.IO, libre: (File) -> Long = { it.usableSpace },
    /** Una ya está en la consola. */
    private val alTerminar: (Descarga) -> Unit,
    /** No queda nada por bajar y algo ha llegado: una vez por tanda, haya fallado lo que haya fallado. */
    private val alAcabar: () -> Unit
) {
    /** Lo que se decidió al pedirla. Si luego cambian las carpetas o falta una tarjeta, no se va a otro sitio. */
    private class Encargo(val lugar: Deferred<Result<Lugar>>, val avisar: (String) -> Unit)

    private class Activa(val id: String) { @Volatile var cancelada = false }

    var cola by mutableStateOf<List<Descarga>>(emptyList())
        private set
    /** Una ha entrado, ha salido o ha fallado. No avisa de cada bloque que llega. */
    var alMoverse: () -> Unit = {}
    private val transferencia = Transferencia(temporales, libre)
    private val ritmo = Ritmo()
    private val encargos = HashMap<String, Encargo>()
    private var enMarcha = false
    private var activa: Activa? = null

    /** El número de un juego solo dice cuál es dentro de su servidor. */
    val prefijo: String get() = "romm:${cuenta()?.quien.orEmpty()}:"
    private fun idDe(j: JuegoRomm) = prefijo + j.id

    fun de(j: JuegoRomm): Descarga? = if (cola.isEmpty()) null else de(idDe(j))
    fun de(id: String): Descarga? = cola.firstOrNull { it.id == id }

    /** Otra de la cola que se guardaría con el mismo nombre en el mismo sitio. Las tarjetas no distinguen mayúsculas. */
    fun choca(id: String, consola: String, archivo: String): Descarga? = cola.firstOrNull { it.id != id && it.consola == consola && it.enDisco.equals(Romm.nombreSeguro(archivo), true) }
    fun choca(d: Descarga): Descarga? = choca(d.id, d.consola, d.archivo)
    fun choca(j: JuegoRomm): Descarga? = choca(idDe(j), j.consola, j.archivo)

    /** La misma, con un nombre que no tenga ninguna otra de la cola. */
    fun conOtroNombre(d: Descarga): Descarga {
        val base = d.archivo.substringBeforeLast('.')
        val fin = d.archivo.removePrefix(base)
        return generateSequence(2) { it + 1 }.map { d.copy(archivo = Archivos.conCola(base, " ($it)$fin")) }.first { choca(it) == null }
    }

    fun pedir(j: JuegoRomm, raices: List<String>, avisar: (String) -> Unit) {
        pedir(Descarga(idDe(j), j.titulo, j.consola, j.archivo, j.tamano, j.varios, origen = DeRomm(j, cuenta(), cuenta)), raices, avisar)
    }

    fun pedir(d: Descarga, raices: List<String>, avisar: (String) -> Unit) {
        val vieja = de(d.id)
        if (vieja != null && vieja.fallo == null) return
        val antes = encargos[d.id]?.lugar
        encargos[d.id] = Encargo(ambito.async(disco) {
            runCatching {
                val suyo = antes?.await()?.getOrNull()
                // Al reintentar sigue donde estaba, salvo que se haya quitado esa carpeta de Bisel.
                if (suyo != null && suyo.raiz.path in raices) suyo else { suyo?.let { d.origen.descartar(File(it.carpeta, d.enDisco)) }; transferencia.lugar(d.consola, raices) }
            }
        }, avisar)
        cola = cola.filterNot { it.id == d.id } + d
        alMoverse()
        if (enMarcha) return
        enMarcha = true
        ambito.launch { trabajar() }
    }

    /** Pide las que caben y devuelve las que chocan, cada una con la que ocupa su sitio. Una que ya está en la cola se queda como esté, quizá con otro nombre. */
    fun pedirVarias(ds: List<Descarga>, raices: List<String>, avisar: (String) -> Unit): List<Pair<Descarga, Descarga>> = ds.mapNotNull { d ->
        val suya = de(d.id)
        when {
            suya == null -> choca(d)?.let { return@mapNotNull d to it } ?: pedir(d, raices, avisar)
            suya.fallo != null -> reintentar(suya, raices, avisar)
        }
        null
    }

    fun reintentar(d: Descarga, raices: List<String>, avisar: (String) -> Unit) = pedir(d.copy(fallo = null, pausada = false, causa = Descarga.Causa.OTRA, fase = Descarga.Fase.ESPERA), raices, avisar)

    private suspend fun trabajar() {
        vigia.empieza()
        try {
            while (true) {
                var llegadas = 0
                try {
                    while (true) if (una(cola.firstOrNull { it.fallo == null } ?: break)) llegadas++
                } finally {
                    if (llegadas > 0) alAcabar()
                }
                // Al avisar puede haberse pedido otra: es una tanda nueva.
                if (!trabajando) break
            }
        } finally {
            enMarcha = false
            activa = null
            vigia.acaba()
        }
    }

    /** Verdadero si ha quedado en la consola. */
    private suspend fun una(a: Descarga): Boolean {
        val yo = Activa(a.id).also { activa = it }
        val e = encargos.getValue(a.id)
        cambiar(a.id) { copy(fase = Descarga.Fase.PREPARANDO) }
        val lugar = e.lugar.await()
        val r = lugar.fold({ l -> withContext(disco) { runCatching { transferencia.bajar(a, l, { !yo.cancelada }) { p -> ambito.launch { va(a, p) } } } } }, { Result.failure(it) })
        activa = null
        val x = r.exceptionOrNull()
        when {
            // Cancelar después de que esté en su sitio llega tarde: ha terminado bien.
            x == null -> { olvidar(a.id); alTerminar(a) }
            yo.cancelada -> olvidar(a.id)
            else -> {
                val causa = Fallos.causaDe(x)
                val dicho = Fallos.explicar(x, causa)
                cambiar(a.id) { copy(fallo = dicho, pausada = x is Pausa, causa = causa) }
                alMoverse()
                e.avisar("${a.titulo}: $dicho")
            }
        }
        return x == null
    }

    private fun va(d: Descarga, p: Transferencia.Paso) = when (p) {
        // Con un juego de varios discos puede tardar más que la propia descarga.
        Transferencia.Paso.Extrae -> cambiar(d.id) { copy(fase = Descarga.Fase.EXTRAYENDO) }
        is Transferencia.Paso.Baja -> {
            ritmo.medir(d.id, p.hecho)
            cambiar(d.id) { if (fallo == null && fase != Descarga.Fase.EXTRAYENDO) copy(fase = Descarga.Fase.BAJANDO, hecho = p.hecho, total = if (p.total > 0) p.total else total) else this }
            vigia.va(d.titulo, de(d.id)?.porcentaje, cola.count { it.fallo == null })
        }
    }

    private fun olvidar(id: String) { cola = cola.filterNot { it.id == id }; encargos -= id; alMoverse() }

    fun cancelar(id: String) { activa?.takeIf { it.id == id }?.let { it.cancelada = true } ?: de(id)?.let(::quitar) }

    /** A qué velocidad va y cuánto le queda. */
    fun ritmo(d: Descarga): String = ritmo.de(d)

    /** Hay algo descargándose o en espera. */
    val trabajando: Boolean get() = cola.any { it.fallo == null }

    private fun cambiar(id: String, f: Descarga.() -> Descarga) { cola = cola.map { if (it.id == id) it.f() else it } }

    /** Olvida una descarga que no está en marcha y borra lo que se hubiera bajado de ella, y solo de ella. */
    fun quitar(d: Descarga) {
        val e = encargos[d.id]
        olvidar(d.id)
        if (e != null) ambito.launch { e.lugar.await().getOrNull()?.let { l -> withContext(disco) { runCatching { d.origen.descartar(File(l.carpeta, d.enDisco)) } } } }
    }

    /** Quita las carpetas de trabajo que dejó un cierre. Las descargas normales a medias se conservan para continuarlas. */
    fun limpiar() = temporales.limpiar()

    companion object {
        fun tamano(b: Long): String = when {
            b >= 1_000_000_000 -> "%.1f GB".format(java.util.Locale("es", "ES"), b / 1e9)
            b >= 1_000_000 -> "${b / 1_000_000} MB"
            else -> "${(b / 1000).coerceAtLeast(1)} KB"
        }

        /** A lo que se va a escribir: lo que hace falta hacia arriba y lo que queda hacia abajo, para que nunca salgan iguales. */
        internal fun redondo(b: Long, arriba: Boolean): Long { val u = if (b >= 1_000_000_000) 100_000_000L else 1_000_000L; return (if (arriba) b + u - 1 else b) / u * u }
    }
}
