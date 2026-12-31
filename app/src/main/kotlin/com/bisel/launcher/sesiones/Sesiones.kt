package com.bisel.launcher.sesiones

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bisel.launcher.AppInstalada
import com.bisel.launcher.Perfil
import com.bisel.nucleo.Instalado
import com.bisel.nucleo.Juego
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** El juego que está abierto ahora. */
data class Sesion(
    val juego: Juego, val pantalla: Int, val inicio: Long, val paquete: String,
    /** Se ha abierto el emulador por su cuenta y no se sabe con qué juego: [juego] es la propia app. Ni se apunta ni se cuenta. */ val suelta: Boolean = false
)

/** Por dónde va la sesión de ahora. La tabla de cómo se pasa de una a otra está en docs/ARQUITECTURA.md. */
enum class Fase { NINGUNA, PREPARANDO, ABRIENDO, JUGANDO, CERRANDO }

/** Lo que hay que abrir, ya decidido. */
class Pedido(
    val juego: Juego, /** Nulo en los juegos de Android, que se abren con su propia app. */ val instalado: Instalado?, val app: AppInstalada?, val pantalla: Int,
    /** Ya estaba abierto: se trae delante sin reiniciarlo. */ val seguir: Boolean = false, val perfil: Perfil? = null, /** Sin animaciones. */ val quieto: Boolean = false,
    /** Cuánto falta para lanzar el juego, por la transición, cuando la preparación ya ha llevado esos milisegundos. */ val falta: (Long) -> Long = { 0 }
) {
    val paquete: String get() = instalado?.paquete ?: app!!.paquete
}

/** La consola, vista desde aquí. Las pruebas ponen una de mentira. Lo que no es un reloj puede tardar: fuera del hilo principal. */
interface Aparato {
    fun hora(): Long
    /** Milisegundos desde que se encendió, sin contar el reposo. */
    fun despierta(): Long
    fun encendido(): Int
    fun existePantalla(pantalla: Int): Boolean

    fun lanzar(p: Pedido): Result<Unit>
    /** Falso si Android no deja. */
    fun cerrar(paquete: String): Boolean
    fun congelar(paquete: String, si: Boolean): Boolean
    /** Queda algo abierto de esa app a lo que se pueda volver. Nulo si aquí no se puede saber. */
    fun sigue(paquete: String): Boolean?
    /** La app que se ve en esa pantalla. Nulo si aquí no se puede saber. */
    fun delante(pantalla: Int): String?
    /** La pantalla está encendida. */
    fun encendida(): Boolean
    fun mover(paquete: String, pantalla: Int): Boolean
    /** Pone ese perfil y devuelve el que había. Nulo si en esta consola no se puede. */
    fun poner(p: Perfil): Perfil?
}

/** Lo que Bisel hace con cada cosa que le pasa a la sesión. */
interface Casa {
    /** Cómo están las partidas antes de jugar. Lee el disco. Si falla, se juega igual. */
    fun mirarPartidas(p: Pedido): Pair<Map<String, Map<String, List<Long>>>?, List<String>>
    fun abierto(s: Sesion, p: Pedido)
    fun noAbre(p: Pedido, porque: Throwable)
    /** Se puede enseñar ahora el panel de un juego que no se acaba de abrir desde aquí. Mientras se escribe o se siguen unos pasos, no. */
    fun atiende(): Boolean
    /** Había un juego delante y Bisel no lo tenía por abierto. */
    fun hallado(s: Sesion)
    /** Lo que haría falta para abrir ese juego con esa app. Espera a tener las listas. Nulo si ya no está. */
    suspend fun pedido(juego: String, paquete: String, pantalla: Int): Pedido?
    /** Ese emulador, como si fuera un juego. Nulo si no es un emulador ni un juego. */
    fun deFuera(paquete: String): Juego?
    /** Ya no hay juego abierto. */
    fun dejado(s: Sesion)
    /** El emulador se ha cerrado nada más abrirse. */
    fun noArranca(s: SesionGuardada)
    /** El juego que se había dejado abierto ya no lo está. */
    fun yaNoSigue()
    /** Se vuelve de jugar a esa pantalla. Se llama antes de dibujar nada. */
    fun vuelve(juego: String, pantalla: Int)
    /** Suma el tiempo al historial y al diario. */
    fun contar(juego: String, fin: Long, minutos: Int, /** Se acaba de volver del juego. */ avisa: Boolean)
    /** La última vez que consta ese juego en el historial. */
    fun ultima(juego: String): Long
    /** Espera a que lo contado esté en el disco. */
    suspend fun confirmar(): Boolean
    /** Mira si ha cambiado la partida. */
    suspend fun terminada(s: SesionGuardada)
    fun cerrada()
}

/**
 * La sesión de juego, de principio a fin: prepararla, abrir el emulador, saber cuándo se ha vuelto y cerrarla una sola vez.
 * Todo pasa en el hilo principal, salvo lo que tarda.
 *
 * Que Bisel vuelva a verse no significa siempre que el juego haya terminado: puede estar abriéndose, o cambiando de pantalla.
 */
class Sesiones(
    private val ambito: CoroutineScope, private val registro: RegistroDeSesion, private val aparato: Aparato, private val casa: Casa,
    private val disco: CoroutineDispatcher = Dispatchers.IO
) {
    var abierta by mutableStateOf<Sesion?>(null)
        private set

    /** El juego que se está abriendo: tapa la interfaz con su arte hasta que aparece. */
    var abriendo by mutableStateOf<Juego?>(null)
        private set

    /** El juego está congelado: no gasta procesador ni gráfica hasta que se reanude. */
    var pausada by mutableStateOf(false)
        private set

    /** El juego que sigue abierto detrás de Bisel. Solo donde se puede saber de verdad: en las consolas de AYN. */
    var quedado by mutableStateOf<Quedado?>(null)
        private set
    /** La última comprobación que se ha pedido: las de antes ya no cuentan. */
    private var mirada = 0
    private var mirando = false

    /** El último juego abierto con cada emulador, por paquete. Volver a él no lo reinicia. */
    private var ultimos by mutableStateOf<Map<String, String>>(emptyMap())

    /** Se está abriendo algo: no se atiende otra orden de abrir. */
    var ocupada = false
        private set

    /** La sesión apuntada que todavía no se ha lanzado. */
    private var sinLanzar: Long? = null
    /** La sesión que está pasando a la otra pantalla. */
    private var moviendo: Long? = null
    /** La sesión de la que ya se sabe que se ha vuelto, o se está mirando. Android puede avisar varias veces. */
    private var volviendo: Long? = null
    /** Las que se están cerrando. Acaba cuando su tiempo está contado y la consola, como estaba. */
    private val cierres = HashMap<Long, CompletableDeferred<Unit>>()
    /** Las que ya se han contado o cerrado desde que arrancó Bisel, aunque el disco no haya dejado apuntarlo. */
    private val contadas = HashSet<Long>()
    private val cerradas = HashSet<Long>()

    /** Pantallas en las que se está viendo Bisel. */
    private val delante = HashSet<Int>()
    /** La búsqueda en marcha de lo que tapa a Bisel. */
    private var busqueda: Job? = null
    /** Última vez que otra app se puso delante. */
    private var salida = 0L

    val fase: Fase get() = when {
        sinLanzar != null || ocupada -> Fase.PREPARANDO
        abierta != null && abriendo != null -> Fase.ABRIENDO
        abierta != null -> Fase.JUGANDO
        cierres.isNotEmpty() -> Fase.CERRANDO
        else -> Fase.NINGUNA
    }

    private fun pendiente(): SesionGuardada? = registro.recordada()?.takeIf { it.inicio !in cerradas }

    /** El último juego que se abrió con ese emulador. */
    fun ultimo(paquete: String): String? = ultimos[paquete]
    fun olvidarUltimo(paquete: String) { ultimos = ultimos - paquete; if (quedado?.paquete == paquete) quedar(null) }

    private fun destapar(j: Juego, espera: Long) { ambito.launch { delay(espera); if (abriendo?.id == j.id) abriendo = null } }

    // Lo que sigue abierto

    private fun quedar(q: Quedado?) {
        mirada++
        mirando = false
        if (q == quedado) return
        val habia = quedado != null
        quedado = q
        // Aunque Bisel se haya cerrado mientras tanto, abrir otro juego con el mismo emulador avisa de que este se cierra.
        if (q != null) ultimos = ultimos + (q.paquete to q.juego)
        ambito.launch(disco) { registro.quedar { quedado } }
        if (q == null && habia && abierta == null) casa.yaNoSigue()
    }

    /** Mira si [q] sigue abierto. Solo al volver a Bisel: nada lo vigila mientras tanto. */
    private fun comprobar(espera: Long, q: suspend () -> Quedado?) {
        val esta = ++mirada
        mirando = true
        ambito.launch {
            delay(espera)
            val este = q()
            val sigue = este != null && withContext(disco) { este.encendido == aparato.encendido() && aparato.sigue(este.paquete) == true }
            if (esta == mirada) mirando = false
            if (esta == mirada && !ocupada && abierta == null) quedar(este.takeIf { sigue })
        }
    }

    /** Un juego congelado no se entera de nada: si se llega a él por fuera de Bisel, parecería colgado. Al dejar Bisel por otra cosa, sigue. */
    private fun soltarAlSalir() {
        if (quedado?.pausado != true) return
        ambito.launch {
            delay(600)
            val q = quedado?.takeIf { it.pausado && it.pantalla !in delante && !ocupada } ?: return@launch
            if (withContext(disco) { aparato.encendida() && aparato.congelar(q.paquete, false) } && quedado == q) quedar(q.copy(pausado = false))
        }
    }

    // Abrir

    /** Falso si ya se está abriendo algo. */
    fun abrir(p: Pedido): Boolean {
        if (ocupada) return false
        ocupada = true
        abriendo = p.juego
        val empezado = aparato.despierta()
        ambito.launch {
            val r = try {
                preparar(p, empezado)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                ocupada = false
                sinLanzar = null
            }
            // Mientras el emulador aparece, el arte sigue tapando la interfaz.
            r.onSuccess { destapar(p.juego, 2_500) }.onFailure { abriendo = null; casa.noAbre(p, it) }
        }
        return true
    }

    private suspend fun preparar(p: Pedido, empezado: Long): Result<Unit> {
        // Si había otro juego abierto, su tiempo y su partida se guardan antes.
        pendiente()?.let { cerrar(it) }
        // El que se había quedado en pausa no puede seguir congelado sin que nadie lo recuerde.
        quedado?.takeIf { it.pausado }?.let { q -> withContext(disco) { aparato.congelar(q.paquete, false) }; quedar(q.copy(pausado = false)) }
        val s = withContext(disco) {
            // Un juego congelado no se movería al volver a él.
            if (p.seguir) aparato.congelar(p.paquete, false)
            val (fotos, ausentes) = runCatching { casa.mirarPartidas(p) }.getOrDefault(null to emptyList())
            val anterior = p.perfil?.let(aparato::poner)
            SesionGuardada(p.juego.id, p.pantalla, aparato.hora(), p.paquete, aparato.encendido(), aparato.despierta(), fotos, ausentes, anterior, p.seguir)
        }
        // Antes de escribirla: si Bisel vuelve a verse mientras tanto, aún no se ha jugado.
        sinLanzar = s.inicio
        val r = try {
            withContext(disco) { registro.recordar(s) }
            p.falta(aparato.despierta() - empezado).let { if (it > 0) delay(it) }
            aparato.lanzar(p)
        } catch (e: Exception) {
            withContext(kotlinx.coroutines.NonCancellable) { deshacer(s) }
            throw e
        }
        if (r.isFailure) deshacer(s) else {
            val a = Sesion(p.juego, p.pantalla, s.inicio, p.paquete)
            abierta = a
            pausada = false
            quedar(null)
            if (p.instalado != null) ultimos = ultimos + (p.paquete to p.juego.id)
            casa.abierto(a, p)
        }
        return r
    }

    private suspend fun deshacer(s: SesionGuardada) = withContext(disco) {
        s.anterior?.let(aparato::poner)
        registro.olvidar(s.inicio)
    }

    /**
     * Algo que se abre sin emulador, como un juego de PS5, y del que no se cuenta el tiempo. [pulsar] dice si ha podido, y solo
     * vale si después se abre algo. Falso si ya se está abriendo otra cosa.
     */
    fun abrirSuelto(j: Juego, antes: Long, pulsar: suspend () -> Boolean, alAcabar: (Boolean) -> Unit): Boolean {
        if (ocupada) return false
        ocupada = true
        abriendo = j
        ambito.launch {
            val hecho = try {
                if (antes > 0) delay(antes)
                val desde = aparato.hora()
                pulsar() && run { for (t in 1..30) { if (salida >= desde) break; delay(150) }; salida >= desde }
            } finally { ocupada = false }
            if (hecho) destapar(j, 2_500) else abriendo = null
            alAcabar(hecho)
        }
        return true
    }

    // Volver

    /** Otra app, o la otra pantalla, tapa a Bisel en esa pantalla. No dice nada de cómo va el juego. */
    fun alSalir(pantalla: Int) {
        salida = aparato.hora()
        delante -= pantalla
        soltarAlSalir()
        // Bisel aún se ve mientras el emulador termina de entrar: si el arte se quitara ya, la lista asomaría un instante.
        if (pantalla == abierta?.pantalla) abriendo?.let { destapar(it, 600) }
    }

    /** Bisel vuelve a verse en esa pantalla. Si es donde se jugaba, el juego ha terminado. */
    fun alVolver(pantalla: Int) {
        delante += pantalla
        if (!ocupada) abriendo = null
        val s = pendiente() ?: return run { abierta?.takeIf { it.pantalla == pantalla && it.inicio != moviendo }?.let { dejar() } ?: run { if (!ocupada && abierta == null && !mirando) comprobar(300) { quedado ?: withContext(disco) { registro.quedado() } } } }
        // Aún no se ha lanzado, está cambiando de pantalla o ya se está cerrando.
        if (s.inicio == sinLanzar || s.inicio == moviendo || s.inicio == volviendo || s.inicio in cierres) return
        // La pantalla en la que se abrió puede haber dejado de existir.
        // Al despertar, la otra puede existir y seguir apagada un momento: la partida continúa.
        if (s.pantalla != pantalla && aparato.existePantalla(s.pantalla)) return
        val falta = MINIMO - (aparato.hora() - s.inicio)
        // Antes de dibujar nada: si no, la interfaz se vería un momento antes que el arte.
        if (falta <= 0) casa.vuelve(s.juego, pantalla)
        volviendo = s.inicio
        ambito.launch {
            try {
                // Algunos emuladores pasan un instante por aquí al abrirse. Si a los 3 segundos sigue Bisel, no ha llegado a abrirse.
                if (falta in 1..MINIMO) {
                    delay(falta)
                    if (pantalla in delante && pendiente()?.inicio == s.inicio && s.inicio != moviendo) cerrar(s, jugada = false)
                } else cerrar(s, avisa = true)
            } finally { if (volviendo == s.inicio) volviendo = null }
        }
    }

    // Lo que ya está delante

    /**
     * Otra app tapa a Bisel en [pantalla] y no consta ningún juego: Android ha cerrado Bisel mientras se jugaba, se ha vuelto al juego
     * sin pasar por aquí o se ha abierto el emulador por su cuenta. Se mira unas pocas veces y, si no es un juego, se deja.
     * [supuesta] es la app que se acaba de abrir desde Bisel, por si la consola no deja preguntarlo.
     */
    fun buscar(pantalla: Int, supuesta: String? = null) {
        busqueda?.cancel()
        busqueda = ambito.launch { for (t in ESPERAS) { delay(t); if (!tapada(pantalla) || casa.atiende() && reconocer(pantalla, supuesta)) break } }
    }

    /** Bisel se ve en la otra pantalla, en esta no, y no hay nada abierto ni abriéndose. */
    private fun tapada(pantalla: Int) = pantalla !in delante && delante.isNotEmpty() && abierta == null && !ocupada

    /** Falso si hay que volver a mirar. */
    private suspend fun reconocer(pantalla: Int, supuesta: String?): Boolean {
        val vista = withContext(disco) { aparato.delante(pantalla) } ?: supuesta
        val s = pendiente()
        if (s != null) {
            if (s.fin > 0 || s.inicio == volviendo || s.inicio in cierres) return false
            if (s.pantalla != pantalla || s.encendido != aparato.encendido()) return true
            if (vista != null && vista != s.paquete) return false
            val p = casa.pedido(s.juego, s.paquete, pantalla) ?: return false
            if (tapada(pantalla) && pendiente()?.inicio == s.inicio && s.inicio !in cierres) hallar(Sesion(p.juego, pantalla, s.inicio, s.paquete))
            return true
        }
        // Lo que haya en la pequeña puede ser la segunda pantalla de un emulador que las usa todas: es suya.
        if (pantalla != PRINCIPAL) return true
        val q = quedado
        if (vista == null) return false
        if (q?.paquete == vista) return casa.pedido(q.juego, q.paquete, pantalla)?.let { seguirFuera(it, q) } ?: false
        val app = casa.deFuera(vista) ?: return false
        if (tapada(pantalla)) hallar(Sesion(app, pantalla, aparato.hora(), vista, suelta = true))
        return true
    }

    /** Se ha vuelto al juego que se había dejado abierto sin pedírselo a Bisel: desde aquí cuenta como si se hubiera pedido. */
    private suspend fun seguirFuera(p: Pedido, q: Quedado): Boolean {
        val s = withContext(disco) {
            if (q.pausado) aparato.congelar(q.paquete, false)
            val (fotos, ausentes) = runCatching { casa.mirarPartidas(p) }.getOrDefault(null to emptyList())
            SesionGuardada(p.juego.id, p.pantalla, aparato.hora(), p.paquete, aparato.encendido(), aparato.despierta(), fotos, ausentes, p.perfil?.let(aparato::poner), true).also(registro::recordar)
        }
        // Mientras se apuntaba se ha vuelto a Bisel o se ha pedido otro juego.
        if (!tapada(p.pantalla)) { deshacer(s); return true }
        quedar(null)
        ultimos = ultimos + (p.paquete to p.juego.id)
        hallar(Sesion(p.juego, p.pantalla, s.inicio, p.paquete))
        return true
    }

    private fun hallar(s: Sesion) { abierta = s; pausada = false; casa.hallado(s) }

    // Cerrar

    /** Se puede llamar cuantas veces haga falta: la primera cierra y las demás esperan a que la consola quede como estaba. */
    private suspend fun cerrar(s: SesionGuardada, avisa: Boolean = false, /** Si no, el emulador no llegó a abrirse. */ jugada: Boolean = true) {
        cierres[s.inicio]?.let { return it.await() }
        if (s.inicio in cerradas) return
        val libre = CompletableDeferred<Unit>()
        cierres[s.inicio] = libre
        try {
            if (abierta?.inicio == s.inicio) dejar()
            if (avisa || !jugada && s.seguida) comprobar(700) { Quedado(s.juego, s.paquete, s.pantalla, s.encendido) }
            val apuntado = if (jugada) contar(s, avisa) else { if (!s.seguida) olvidarUltimo(s.paquete); true }
            s.anterior?.let { withContext(disco) { aparato.poner(it) } }
            libre.complete(Unit)
            if (jugada) casa.terminada(s)
            cerradas += s.inicio
            if (apuntado) withContext(disco) { registro.olvidar(s.inicio) } else insistir(s.inicio)
        } finally {
            cierres -= s.inicio
            libre.complete(Unit)
        }
        if (jugada) casa.cerrada() else if (!s.seguida) casa.noArranca(s)
    }

    /** Suma lo jugado una sola vez. Falso si no se sabe si ha llegado al disco. */
    private suspend fun contar(s: SesionGuardada, avisa: Boolean): Boolean {
        if (s.contada || s.fin > 0 && casa.ultima(s.juego) >= s.fin) return true
        if (contadas.add(s.inicio)) {
            // Si la consola se ha apagado con el juego abierto, no se sabe cuánto se jugó.
            val minutos = if (s.fin > 0) s.minutos else if (s.encendido == aparato.encendido()) ((aparato.despierta() - s.despierta) / 60_000).toInt().coerceAtLeast(0) else 0
            val fin = if (s.fin > 0) s.fin else aparato.hora()
            withContext(disco) { registro.cambiar(s.inicio) { it.copy(fin = fin, minutos = minutos) } }
            casa.contar(s.juego, fin, minutos, avisa)
        }
        val apuntado = casa.confirmar()
        if (apuntado) withContext(disco) { registro.cambiar(s.inicio) { it.copy(contada = true) } }
        return apuntado
    }

    /** El disco no deja guardar el tiempo. La sesión sigue apuntada hasta que se pueda: si Bisel se cerrase, se contaría al volver. */
    private fun insistir(inicio: Long) {
        ambito.launch { repeat(60) { delay(10_000); if (casa.confirmar()) return@launch withContext(disco) { registro.olvidar(inicio) } } }
    }

    private fun dejar() {
        val s = abierta ?: return
        if (pausada) ambito.launch(disco) { aparato.congelar(s.paquete, false) }
        pausada = false
        abierta = null
        casa.dejado(s)
    }

    // Mientras se juega

    /** [alAcabar] recibe si la consola ha querido. */
    fun pausar(alAcabar: (Boolean) -> Unit) {
        val s = abierta ?: return pausarQuedado(alAcabar)
        val quiero = !pausada
        ambito.launch {
            val hecho = withContext(disco) { aparato.congelar(s.paquete, quiero) }
            if (hecho && abierta?.inicio == s.inicio) pausada = quiero
            alAcabar(hecho)
        }
    }

    private fun pausarQuedado(alAcabar: (Boolean) -> Unit) {
        val q = quedado ?: return
        ambito.launch {
            val hecho = withContext(disco) { aparato.congelar(q.paquete, !q.pausado) }
            if (hecho && quedado == q) quedar(q.copy(pausado = !q.pausado))
            // Se ha empezado a abrir otra cosa o se ha dejado Bisel mientras se congelaba.
            else if (hecho && !q.pausado) withContext(disco) { aparato.congelar(q.paquete, false) }
            alAcabar(hecho)
        }
    }

    fun terminar(alAcabar: (Boolean) -> Unit) {
        val s = abierta ?: return terminarQuedado(alAcabar)
        ambito.launch {
            if (!withContext(disco) { aparato.cerrar(s.paquete) }) return@launch alAcabar(false)
            olvidarUltimo(s.paquete)
            pendiente()?.let { cerrar(it) } ?: dejar()
            alAcabar(true)
        }
    }

    private fun terminarQuedado(alAcabar: (Boolean) -> Unit) {
        val q = quedado ?: return
        ambito.launch {
            val hecho = withContext(disco) { aparato.cerrar(q.paquete) }
            if (hecho) olvidarUltimo(q.paquete)
            alAcabar(hecho)
        }
    }

    /** Pasa el juego a esa pantalla. Mientras cambia, que Bisel asome donde estaba no es haber vuelto de jugar. */
    fun mover(pantalla: Int, alAcabar: (Boolean) -> Unit) {
        val s = abierta ?: return
        if (moviendo != null) return
        moviendo = s.inicio
        val estaba = s.pantalla in delante
        ambito.launch {
            val hecho = try {
                withContext(disco) { aparato.mover(s.paquete, pantalla) }.also { if (it && abierta?.inicio == s.inicio) abierta = s.copy(pantalla = pantalla) }
                    .also { if (it) withContext(disco) { registro.cambiar(s.inicio) { g -> g.copy(pantalla = pantalla) } } }
            } finally { moviendo = null }
            alAcabar(hecho)
            // No se ha movido y ahora se ve Bisel donde se jugaba: ha terminado mientras se intentaba.
            if (!hecho && !estaba && s.pantalla in delante) alVolver(s.pantalla)
        }
    }

    private companion object {
        const val MINIMO = 3_000L
        /** La de Android de siempre. */
        const val PRINCIPAL = 0
        /** Lo que se espera antes de cada mirada. Entre recientes y el juego puede pasar un rato. */
        val ESPERAS = longArrayOf(1_000, 2_000, 5_000, 12_000)
    }
}
