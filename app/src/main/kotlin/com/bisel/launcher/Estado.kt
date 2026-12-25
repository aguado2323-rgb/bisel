package com.bisel.launcher

import android.os.SystemClock
import android.util.Log
import android.view.Display
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bisel.nucleo.Buscar
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Cursor
import com.bisel.nucleo.Datos
import com.bisel.nucleo.Desplazamiento
import com.bisel.nucleo.Destino
import com.bisel.nucleo.Direccion
import com.bisel.nucleo.Emulador
import com.bisel.nucleo.Emuladores
import com.bisel.nucleo.Escaner
import com.bisel.nucleo.Instalado
import com.bisel.nucleo.Juego
import com.bisel.nucleo.Origen
import com.bisel.nucleo.Zona
import com.bisel.samba.Samba
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

enum class Pestana(val nombre: String) { JUEGOS("Juegos"), PC("PC y PS5"), APPS("Apps"), BUSCAR("Buscar"), AJUSTES("Ajustes") }

sealed interface Vista {
    data object Inicio : Vista
    data class Carpeta(val categoria: String) : Vista
    data class Ficha(val juego: String) : Vista
    data class Logros(val juego: String) : Vista
    data class Corregir(val juego: String) : Vista
    data object Pc : Vista
    data object Apps : Vista
    data object Buscar : Vista
    data object Escribir : Vista

    /** Una lista de opciones. Todas las páginas de ajustes y los menús son de este tipo. */
    data class Lista(val id: String, val dato: String = "") : Vista
    data class Asistente(val paso: Int) : Vista
}

/** Una consola con juegos, o una agrupación como Favoritos. */
data class Categoria(val id: String, val nombre: String, val corto: String, val juegos: List<Juego>)

/** Un renglón de una lista. Izquierda y derecha cambian el valor; aceptar pasa al siguiente o abre. */
class Renglon(
    val titulo: String, val valor: String = "", val explicacion: String = "", val imagen: Any? = null, val principal: Boolean = false,
    val cambiar: ((Int) -> Unit)? = null, val abrir: (() -> Unit)? = null
)

class Escritura(val titulo: String, val explicacion: String, val secreto: Boolean, val vuelta: Vista, val alTerminar: (String) -> Unit)

data class Sesion(val juego: Juego, val pantalla: Int, val inicio: Long)

/** Lo que enseña la página Partida de un juego. Se averigua aparte porque lee el disco y pregunta al servidor. */
data class InfoPartida(val juego: String, val cargando: Boolean = true, val impedimento: String? = null, val remota: String = "", val copias: List<File> = emptyList())

/**
 * Estado único del launcher. Las dos pantallas leen de aquí y las dos mandan aquí sus teclas, así que
 * da igual cuál tenga el foco.
 */
class Estado(
    val sistema: Sistema, private val almacen: Almacen, val secretos: Secretos, val catalogo: List<Emulador>, private val otrasApps: Map<String, Origen>,
    val biblioteca: Biblioteca, val sincronia: Sincronia, val actualizador: Actualizador, private val ambito: CoroutineScope
) {
    private var escaneo: Job? = null
    private var avisoPendiente: Job? = null

    var ajustes by mutableStateOf(almacen.leer())
        private set
    var vista by mutableStateOf<Vista>(if (ajustes.asistenteHecho) Vista.Inicio else Vista.Asistente(0))
        private set
    var cursor by mutableStateOf(Cursor())
        private set
    var ficha by mutableStateOf(0)
        private set
    private var locales by mutableStateOf(biblioteca.juegosGuardados())
    var apps by mutableStateOf<List<AppInstalada>>(emptyList())
        private set
    var buscando by mutableStateOf(false)
        private set
    var acceso by mutableStateOf(false)
        private set
    var segunda by mutableStateOf<Int?>(null)
        private set
    var sesion by mutableStateOf<Sesion?>(null)
        private set
    var aviso by mutableStateOf<String?>(null)
        private set
    /** Bisel es la pantalla de inicio de la consola. */
    var esInicio by mutableStateOf(sistema.esInicio())
        private set
    /** Se está viendo el vídeo de bienvenida. */
    var video by mutableStateOf(false)

    /** Android ha arrancado con Bisel como inicio: el vídeo se ve una vez por encendido. */
    fun alEncender() {
        val n = sistema.encendidos()
        if (almacen.arranque == n || SystemClock.elapsedRealtime() > 5 * 60_000L) return
        almacen.arranque = n
        if (ajustes.bienvenida != Bienvenida.NO) video = true
    }

    /** Sonido o vibración que corresponde al último movimiento. Lo recoge la actividad. */
    var alMoverse: ((Boolean) -> Unit)? = null

    lateinit var descargas: Descargas

    init { if (almacen.perdidos) sincronia.olvidarAcuerdo() }

    private val pila = ArrayDeque<Triple<Vista, Cursor, Int>>()

    val doble: Boolean get() = segunda != null && ajustes.dosPantallas

    // Biblioteca

    /** Todo: lo que hay en la consola y, si se quiere, lo de RomM que no está. */
    val juegos by derivedStateOf {
        val base = if (ajustes.rommSinDescargar) locales + biblioteca.remotos(locales) else locales
        base.map { j -> ajustes.titulos[j.id]?.let { j.copy(titulo = it) } ?: j }
    }

    val cuantosLocales: Int get() = locales.size

    val porId by derivedStateOf { juegos.associateBy { it.id } }

    val visibles by derivedStateOf { juegos.filter { it.id !in ajustes.ocultos } }

    val recientes by derivedStateOf {
        ajustes.historial.entries.sortedByDescending { it.value.ultima }.mapNotNull { porId[it.key] }.filter { it.remoto == null && it.id !in ajustes.ocultos }.take(24)
    }

    /** Todas las categorías con contenido, incluidas las ocultas, en el orden elegido. */
    val todas by derivedStateOf {
        val porConsola = visibles.groupBy { it.consola }
        val base = buildList {
            if (recientes.isNotEmpty()) add(Categoria(RECIENTES, "Seguir jugando", "Recientes", recientes))
            val fav = visibles.filter { it.id in ajustes.favoritos }
            if (fav.isNotEmpty()) add(Categoria(FAVORITOS, "Favoritos", "Favoritos", ordenar(fav)))
            Consolas.todas.forEach { c -> porConsola[c.id]?.let { add(Categoria(c.id, c.nombre, c.corto, ordenar(it))) } }
        }
        val orden = ajustes.ordenCategorias
        if (orden.isEmpty()) base else base.withIndex().sortedBy { (i, c) -> orden.indexOf(c.id).let { if (it < 0) 1000 + i else it } }.map { it.value }
    }

    /** En cada consola, primero lo que ya está descargado. */
    private fun ordenar(js: List<Juego>): List<Juego> {
        val titulo = compareBy<Juego> { Escaner.claveOrden(it.titulo) }
        val c = when (ajustes.ordenJuegos) {
            OrdenJuegos.TITULO -> titulo
            OrdenJuegos.RECIENTE -> compareByDescending<Juego> { ajustes.historial[it.id]?.ultima ?: 0 }.then(titulo)
            OrdenJuegos.TIEMPO -> compareByDescending<Juego> { ajustes.historial[it.id]?.total ?: 0 }.then(titulo)
            OrdenJuegos.ANO -> compareBy<Juego> { biblioteca.datos(it)?.ano ?: 9999 }.then(titulo)
        }
        return js.sortedWith(compareBy<Juego> { it.remoto != null }.then(c))
    }

    val categoriasVisibles by derivedStateOf { todas.filter { it.id !in ajustes.ocultas } }

    /** En Escaparate, lo reciente tiene su propia fila y no se repite entre las consolas. */
    val carpetas by derivedStateOf { if (ajustes.tema == Tema.ESCAPARATE) categoriasVisibles.filter { it.id != RECIENTES } else categoriasVisibles }

    val filaReciente by derivedStateOf { if (ajustes.tema == Tema.ESCAPARATE && RECIENTES !in ajustes.ocultas) recientes else emptyList() }

    val appsPc by derivedStateOf { apps.filter { a -> Sistema.paquetesPc.any { Emuladores.coincide(it, a.paquete) } } }

    val juegosPc by derivedStateOf { visibles.filter { it.consola == "pc" }.let { js -> js.sortedByDescending { ajustes.historial[it.id]?.ultima ?: 0 } } }

    val pestanas by derivedStateOf { Pestana.entries.filter { it == Pestana.JUEGOS || it == Pestana.AJUSTES || it !in ajustes.pestanasOcultas } }

    val pestana: Pestana
        get() = when (vista) {
            Vista.Pc -> Pestana.PC
            Vista.Apps -> Pestana.APPS
            Vista.Buscar -> Pestana.BUSCAR
            is Vista.Lista, Vista.Escribir -> if (pila.firstOrNull()?.first.let { it == null || it is Vista.Lista }) Pestana.AJUSTES else Pestana.JUEGOS
            else -> Pestana.JUEGOS
        }

    fun datos(j: Juego): Datos? = biblioteca.datos(j)

    // Búsqueda y escritura

    var texto by mutableStateOf("")
        private set
    var escritura by mutableStateOf<Escritura?>(null)
        private set
    var teclado by mutableStateOf(0)
        private set

    val encontrados by derivedStateOf { Buscar.filtrar(texto, visibles) }

    fun escribir(titulo: String, explicacion: String, valor: String = "", secreto: Boolean = false, alTerminar: (String) -> Unit) {
        escritura = Escritura(titulo, explicacion, secreto, vista, alTerminar)
        texto = valor
        ir(Vista.Escribir)
        cursor = Cursor(0, Teclado.INICIO)
    }

    fun teclear(t: String) { if (texto.length < 400) texto += t.filter { !it.isISOControl() } }
    fun borrar() { texto = texto.dropLast(1) }

    private fun pulsar(i: Int) {
        when (val t = Teclado.tecla(teclado, i)) {
            Teclado.MAYUSCULAS -> teclado = if (teclado == 1) 0 else 1
            Teclado.SIGNOS -> teclado = if (teclado == 2) 0 else 2
            Teclado.ESPACIO -> teclear(" ")
            Teclado.BORRAR -> borrar()
            Teclado.PEGAR -> sistema.portapapeles()?.let { teclear(it.trim()) } ?: avisar("No hay nada copiado")
            Teclado.HECHO -> terminarEscritura()
            else -> { teclear(t); if (teclado == 1) teclado = 0 }
        }
    }

    /** El juego sigue abierto en su emulador, o lo estaba la última vez que Bisel lo vio. */
    fun seguir(j: Juego): Boolean = j.remoto == null && emulador(j)?.let { abiertos[it.paquete] == j.id } == true

    fun terminarEscritura() {
        if (vista == Vista.Buscar) { if (encontrados.isNotEmpty()) cursor = Cursor(0, 0); return }
        val e = escritura ?: return
        val valor = texto.trim()
        volver()
        escritura = null
        texto = ""
        e.alTerminar(valor)
    }

    // Lo que se ve

    fun listaJuegos(v: Vista = vista): List<Juego> = when (v) {
        is Vista.Carpeta -> todas.firstOrNull { it.id == v.categoria }?.juegos ?: emptyList()
        Vista.Inicio -> if (ajustes.tema == Tema.VITRINA) carpetas.getOrNull(ficha.coerceAtMost(carpetas.lastIndex))?.juegos ?: emptyList() else emptyList()
        else -> emptyList()
    }

    val juegoFicha: Juego?
        get() = when (val v = vista) {
            is Vista.Ficha -> porId[v.juego]
            is Vista.Logros -> porId[v.juego]
            is Vista.Corregir -> porId[v.juego]
            is Vista.Lista -> porId[v.dato]
            else -> null
        }

    /** Opciones de carátula de la vista Corregir. */
    var opciones by mutableStateOf<List<Datos>?>(null)
        private set

    val renglones by derivedStateOf { Paginas.renglones(this, vista) }

    fun zonas(v: Vista = vista): List<Zona> = when (v) {
        Vista.Inicio -> when {
            carpetas.isEmpty() && filaReciente.isEmpty() -> emptyList()
            ajustes.tema == Tema.ESCAPARATE -> listOf(fila(Z_RECIENTES, filaReciente.size), rejillaConsolas())
            ajustes.tema == Tema.VITRINA -> listOf(fila(Z_FICHAS, carpetas.size), rejillaJuegos(listaJuegos(v).size, carpetas.getOrNull(ficha)?.id))
            else -> listOf(rejillaConsolas())
        }
        is Vista.Carpeta -> listOf(rejillaJuegos(listaJuegos(v).size, v.categoria))
        is Vista.Ficha -> juegoFicha?.let { j ->
            val e = if (j.remoto != null) 0 else emuladores(j).size
            listOf(
                Zona(Z_ACCIONES, 2, 2), Zona(Z_EMULADORES, e, 1, e.coerceIn(1, if (doble) 3 else 4)),
                Zona(Z_PANTALLA, if (doble && j.remoto == null) Destino.entries.size else 0, Destino.entries.size), Zona(Z_MAS, masAcciones(j).size, masAcciones(j).size.coerceAtLeast(1))
            )
        } ?: emptyList()
        is Vista.Logros -> listOf(Zona(Z_LOGROS, biblioteca.progreso[v.juego]?.logros?.size ?: 0, 1, 6))
        is Vista.Corregir -> listOf(Zona(Z_OPCIONES, opciones?.size ?: 0, if (doble) 4 else 5, 2, Desplazamiento.VERTICAL), Zona(Z_PIE, 2, 2))
        Vista.Pc -> listOf(fila(Z_PC, juegosPc.size), rejillaApps(appsPc.size, 2))
        Vista.Apps -> listOf(rejillaApps(apps.size, 4))
        Vista.Buscar -> listOf(fila(Z_ENCONTRADOS, encontrados.size), Zona(Z_TECLAS, Teclado.TOTAL, Teclado.COLUMNAS, Teclado.TOTAL / Teclado.COLUMNAS))
        Vista.Escribir -> listOf(Zona(Z_TECLAS, Teclado.TOTAL, Teclado.COLUMNAS, Teclado.TOTAL / Teclado.COLUMNAS))
        is Vista.Lista -> listOf(Zona(Z_RENGLONES, renglones.size, 1, 8))
        is Vista.Asistente -> listOf(Zona(Z_RENGLONES, renglones.size, 1, 7))
    }

    private fun fila(nombre: String, total: Int) = Zona(nombre, total, total.coerceAtLeast(1), 1, Desplazamiento.HORIZONTAL)

    private fun rejillaApps(total: Int, filas: Int) = Zona(Z_APPS, total, if (doble) 5 else 6, filas, ajustes.desplazamiento)

    private fun rejillaConsolas(): Zona {
        val (c, f) = when (ajustes.tema) {
            Tema.ESCAPARATE -> if (doble) 4 to 2 else 8 to 1
            Tema.VITRINA -> 1 to 1
            Tema.CARTEL -> 1 to 8
            Tema.PANORAMICO -> if (doble) 3 to 3 else 4 to 2
            Tema.TIPOGRAFICO -> if (doble) 2 to 4 else 1 to 8
        }
        return Zona(Z_CONSOLAS, carpetas.size, ajustes.columnasConsolas.siNo(c), ajustes.filasConsolas.siNo(f), ajustes.desplazamiento)
    }

    private fun rejillaJuegos(total: Int, categoria: String?): Zona {
        // Las columnas automáticas dependen de la forma de la carátula: las que llenan bien el alto disponible.
        val forma = Caratulas.proporcion(ajustes, categoria)
        val ancha = forma > 1.2f
        fun caben(ancho: Int, alto: Int) = (ancho / (alto * forma)).roundToInt().coerceIn(2, 8)
        val (c, f) = when (ajustes.tema) {
            Tema.ESCAPARATE -> if (doble) (if (ancha) 3 to 3 else caben(592, 200) to 2) else caben(880, 190) to 1
            Tema.VITRINA -> if (ancha) 3 to 3 else caben(572, 186) to 2
            Tema.CARTEL, Tema.TIPOGRAFICO -> 1 to 8
            Tema.PANORAMICO -> if (doble) 3 to 3 else 4 to 2
        }
        val propia = ajustes.rejillaConsola[categoria]
        return Zona(Z_JUEGOS, total, (propia?.getOrNull(0) ?: ajustes.columnasJuegos).siNo(c), (propia?.getOrNull(1) ?: ajustes.filasJuegos).siNo(f), ajustes.desplazamiento)
    }

    private fun Int.siNo(automatico: Int) = if (this > 0) this else automatico

    fun seleccion(zona: String, v: Vista = vista): Int {
        val z = zonas(v)
        val c = (if (v == vista) cursor else Cursor()).ajustar(z)
        return if (z.getOrNull(c.zona)?.nombre == zona) c.indice else -1
    }

    private fun zonaActual(v: Vista = vista): Pair<String, Int>? {
        val z = zonas(v)
        val c = (if (v == vista) cursor else Cursor()).ajustar(z)
        return z.getOrNull(c.zona)?.takeIf { it.total > 0 }?.let { it.nombre to c.indice }
    }

    /** Lo que debe enseñar la pantalla de arriba. */
    fun categoriaDestacada(v: Vista = vista): Categoria? = zonaActual(v)?.takeIf { it.first == Z_CONSOLAS }?.let { carpetas.getOrNull(it.second) }

    fun juegoDestacado(v: Vista = vista): Juego? {
        if (v == vista && vista !is Vista.Lista) juegoFicha?.let { return it }
        val (zona, i) = zonaActual(v) ?: return null
        return when (zona) {
            Z_RECIENTES -> filaReciente.getOrNull(i)
            Z_JUEGOS -> listaJuegos(v).getOrNull(i)
            Z_FICHAS -> listaJuegos(v).firstOrNull()
            Z_PC -> juegosPc.getOrNull(i)
            Z_ENCONTRADOS -> encontrados.getOrNull(i)
            Z_CONSOLAS -> carpetas.getOrNull(i)?.juegos?.let { js -> js.maxByOrNull { ajustes.historial[it.id]?.ultima ?: 0 } }
            else -> null
        }
    }

    // Emuladores

    fun emuladores(juego: Juego): List<Instalado> = Emuladores.disponibles(catalogo, juego, apps.map { it.paquete })

    fun emuladores(consola: String): List<Instalado> = Emuladores.disponibles(catalogo, consola, apps.map { it.paquete })

    fun emulador(juego: Juego): Instalado? {
        val lista = emuladores(juego)
        return lista.firstOrNull { it.paquete == ajustes.emuladorJuego[juego.id] } ?: lista.firstOrNull { it.paquete == ajustes.emuladorConsola[juego.consola] } ?: lista.firstOrNull()
    }

    fun nombre(i: Instalado): String = apps.firstOrNull { it.paquete == i.paquete }?.nombre ?: i.emulador.nombre

    fun destino(juego: Juego): Destino = ajustes.destinoJuego[juego.id] ?: Destino.AUTOMATICO

    // Órdenes del mando y de los toques

    fun mover(d: Direccion) {
        if (sesion != null) sesion = null
        val z = zonas()
        val antes = cursor.ajustar(z)
        if (z.getOrNull(antes.zona)?.nombre == Z_RENGLONES && (d == Direccion.IZQUIERDA || d == Direccion.DERECHA)) {
            renglones.getOrNull(antes.indice)?.cambiar?.let { it(if (d == Direccion.DERECHA) 1 else -1); alMoverse?.invoke(false) }
            return
        }
        cursor = antes.mover(d, z)
        if (cursor != antes) alMoverse?.invoke(false)
        alSeleccionar()
    }

    private fun alSeleccionar() {
        zonaActual()?.let { (zona, i) -> if (zona == Z_FICHAS) ficha = i }
    }

    fun tocar(zona: String, indice: Int) {
        val z = zonas()
        val n = z.indexOfFirst { it.nombre == zona }
        if (n < 0) return
        val nuevo = Cursor(n, indice)
        val directo = zona !in setOf(Z_RECIENTES, Z_CONSOLAS, Z_JUEGOS, Z_FICHAS, Z_ENCONTRADOS, Z_PC)
        val repetido = cursor.ajustar(z) == nuevo
        cursor = nuevo
        alSeleccionar()
        if (directo || repetido) aceptar()
    }

    fun aceptar() {
        val actual = zonaActual()
        if (actual == null) {
            // Sin juegos todavía: el botón resuelve lo que falta.
            if (pestana == Pestana.JUEGOS) { if (!acceso) pedirAcceso?.invoke() else if (!buscando && todas.isEmpty()) pedirCarpeta?.invoke() }
            return
        }
        val (zona, i) = actual
        alMoverse?.invoke(true)
        when (zona) {
            Z_RECIENTES -> filaReciente.getOrNull(i)?.let { verFicha(it) }
            Z_JUEGOS -> listaJuegos().getOrNull(i)?.let { verFicha(it) }
            Z_PC -> juegosPc.getOrNull(i)?.let { verFicha(it) }
            Z_ENCONTRADOS -> encontrados.getOrNull(i)?.let { verFicha(it) }
            Z_CONSOLAS -> carpetas.getOrNull(i)?.let { ir(Vista.Carpeta(it.id)) }
            Z_FICHAS -> mover(Direccion.ABAJO)
            Z_TECLAS -> pulsar(i)
            Z_APPS -> (if (vista == Vista.Pc) appsPc else apps).getOrNull(i)?.let { a -> sistema.abrir(a, pantallaDe(Destino.AUTOMATICO)).onFailure { avisar("No se ha podido abrir ${a.nombre}") } }
            Z_ACCIONES -> if (i == 0) jugar() else favorito()
            Z_EMULADORES -> juegoFicha?.let { j -> emuladores(j).getOrNull(i)?.let { elegirEmulador(j, it) } }
            Z_PANTALLA -> juegoFicha?.let { j -> cambiar { copy(destinoJuego = destinoJuego + (j.id to Destino.entries[i])) } }
            Z_MAS -> juegoFicha?.let { j -> masAcciones(j).getOrNull(i)?.second?.invoke() }
            Z_OPCIONES -> juegoFicha?.let { j -> opciones?.getOrNull(i)?.let { d -> ponerCaratula(j, d) } }
            Z_PIE -> juegoFicha?.let { j -> if (i == 0) escribir("Buscar carátula", "Escribe el título como aparece en la caja.", consultaCorregir) { corregir(j, it) } else volver() }
            Z_RENGLONES -> renglones.getOrNull(i)?.let { r -> r.abrir?.invoke() ?: r.cambiar?.invoke(1) }
        }
    }

    private fun verFicha(j: Juego) {
        ir(Vista.Ficha(j.id))
        biblioteca.pedirLogros(j)
        mirarSiHayOtra(j)
    }

    /** Los botones de la última fila de la ficha. */
    fun masAcciones(j: Juego): List<Pair<String, () -> Unit>> = buildList {
        if (biblioteca.admiteLogros(j)) {
            val p = biblioteca.progreso[j.id]
            add((if (p == null) "Logros" else "Logros ${p.conseguidos} de ${p.logros.size}") to { ir(Vista.Logros(j.id)); biblioteca.pedirLogros(j, true, ::avisar) })
        }
        if (j.remoto == null && biblioteca.cuentas.romm != null) add((if (hayOtraPartida(j)) "Partida: elige" else "Partida") to { ir(Vista.Lista("partida", j.id)); mirarPartida(j) })
        if (seguir(j)) add("Empezar de nuevo" to { jugar(deNuevo = true) })
        j.remoto?.let { r -> descargas.de(r)?.takeIf { it.fallo != null }?.let { d -> add("Quitar descarga" to { descargas.quitar(d, ajustes.raices) }) } }
        add("Más opciones" to { ir(Vista.Lista("juego", j.id)) })
    }

    /** Primera vez: vale para toda la consola. Si se elige otro después, solo cambia ese juego. */
    private fun elegirEmulador(juego: Juego, i: Instalado) = cambiar {
        if (emuladorConsola[juego.consola] == null || emuladorConsola[juego.consola] == i.paquete) {
            copy(emuladorConsola = emuladorConsola + (juego.consola to i.paquete), emuladorJuego = emuladorJuego - juego.id)
        } else {
            copy(emuladorJuego = emuladorJuego + (juego.id to i.paquete))
        }
    }

    fun volver() {
        if (sesion != null) { sesion = null; return }
        (vista as? Vista.Asistente)?.let { v -> if (v.paso > 0 && pila.isEmpty()) { raiz(Vista.Asistente(v.paso - 1)); return } else if (pila.isEmpty()) return }
        val anterior = pila.removeLastOrNull()
        if (vista == Vista.Escribir) escritura = null
        if (anterior != null) { vista = anterior.first; cursor = anterior.second; ficha = anterior.third } else if (vista != Vista.Inicio) raiz(Vista.Inicio)
        (vista as? Vista.Lista)?.takeIf { it.id == "red" && it.dato != red.first }?.let { leerRed(it.dato) }
    }

    fun irAInicio() { sesion = null; if (vista !is Vista.Asistente && !(pila.firstOrNull()?.first is Vista.Asistente)) raiz(Vista.Inicio) }

    fun abrir(p: Pestana) {
        if (vista is Vista.Asistente || pila.firstOrNull()?.first is Vista.Asistente) return
        raiz(when (p) { Pestana.JUEGOS -> Vista.Inicio; Pestana.PC -> Vista.Pc; Pestana.APPS -> Vista.Apps; Pestana.BUSCAR -> Vista.Buscar; Pestana.AJUSTES -> Vista.Lista("ajustes") })
        if (p == Pestana.BUSCAR) { texto = ""; cursor = Cursor(1, Teclado.INICIO) }
    }

    fun pestana(paso: Int) = pestanas.let { p -> abrir(p[(p.indexOf(pestana).coerceAtLeast(0) + paso).mod(p.size)]) }

    fun raiz(v: Vista) { pila.clear(); vista = v; cursor = Cursor(); ficha = 0 }

    fun ir(v: Vista) { pila.addLast(Triple(vista, cursor, ficha)); vista = v; cursor = Cursor() }

    /** Botón X: va directo a elegir con qué jugar. */
    fun jugarCon() {
        if (vista == Vista.Escribir || vista == Vista.Buscar && seleccion(Z_TECLAS) >= 0) return borrar()
        if (vista !is Vista.Ficha) juegoDestacado()?.let { verFicha(it) }
        if (vista is Vista.Ficha) cursor = Cursor(1, juegoFicha?.let { j -> emuladores(j).indexOf(emulador(j)) }?.coerceAtLeast(0) ?: 0)
    }

    fun favorito() {
        if (vista == Vista.Escribir || vista == Vista.Buscar && seleccion(Z_TECLAS) >= 0) return teclear(" ")
        val j = juegoDestacado() ?: juegoFicha ?: return
        val quitar = j.id in ajustes.favoritos
        cambiar { copy(favoritos = if (quitar) favoritos - j.id else favoritos + j.id) }
        avisar(if (quitar) "Quitado de favoritos" else "Añadido a favoritos")
        compartirPronto()
    }

    fun intercambiar() {
        if (doble) cambiar { copy(intercambiar = !intercambiar) }
    }

    /** L2 y R2: menos o más columnas en la rejilla que se está viendo. Dentro de una consola, solo en ella. */
    fun densidad(paso: Int) {
        val z = zonas().let { it.getOrNull(cursor.ajustar(it).zona) } ?: return
        val n = (z.columnas + paso).coerceIn(1, MAX_COLUMNAS)
        when (z.nombre) {
            Z_JUEGOS -> (vista as? Vista.Carpeta)?.categoria.let { c -> if (c != null && c in ajustes.rejillaConsola) ponerRejilla(c, columnas = n) else cambiar { copy(columnasJuegos = n) } }
            Z_CONSOLAS -> cambiar { copy(columnasConsolas = n) }
        }
    }

    fun ponerRejilla(consola: String, columnas: Int? = null, filas: Int? = null) = cambiar {
        val a = rejillaConsola[consola] ?: listOf(columnasJuegos, filasJuegos)
        val nueva = listOf(columnas ?: a[0], filas ?: a[1])
        copy(rejillaConsola = rejillaConsola + (consola to nueva))
    }

    // Jugar

    private var lanzando = false

    /** El último juego abierto con cada emulador, por paquete. Volver a él no lo reinicia. */
    private var abiertos by mutableStateOf<Map<String, String>>(emptyMap())

    fun jugar(deNuevo: Boolean = false) {
        if (vista == Vista.Escribir) return terminarEscritura()
        (vista as? Vista.Asistente)?.let { return Paginas.siguiente(this, it.paso) }
        val juego = juegoDestacado() ?: juegoFicha ?: return
        // Desde una lista, lo que no está en la consola se enseña antes de descargarlo.
        if (juego.remoto != null && vista !is Vista.Ficha) return verFicha(juego)
        juego.remoto?.let { r ->
            val d = descargas.de(r)
            if (d != null && d.fallo == null) descargas.cancelar(d.id) else descargar(juego)
            return
        }
        val i = emulador(juego)
        if (i == null) {
            val consola = Consolas.porId(juego.consola)?.nombre ?: juego.consola
            avisar("No hay ningún emulador de $consola instalado")
            return
        }
        if (lanzando) return
        lanzando = true
        val pantalla = pantallaDe(destino(juego))
        val perfil = ajustes.perfiles[juego.id] ?: ajustes.perfiles["consola:" + juego.consola]
        val seguir = !deNuevo && seguir(juego)
        ambito.launch {
            val tarda = launch { delay(500); avisar("Preparando ${juego.titulo}") }
            try {
                // Si había otro juego abierto, su tiempo y su partida se guardan antes.
                sincronia.recordada()?.let { cerrar(it) }
                val a = ajustes
                // La foto de las partidas se hace antes de abrir el juego. Si falla, se juega igual.
                val guardada = withContext(Dispatchers.IO) {
                    val regla = i.emulador.partidas
                    val sitios = if (regla == null || i.emulador.tarjetaComun) null else runCatching { sincronia.sitios(i, juego, a) }.getOrNull()
                    val fotos = sitios?.let { s -> runCatching { sincronia.fotos(s.raices) }.getOrNull() }
                    val anterior = perfil?.takeIf { Consola.disponible }?.let { Consola.leer().also { _ -> Consola.aplicar(it) } }
                    SesionGuardada(
                        juego.id, pantalla, System.currentTimeMillis(), i.paquete, sistema.encendidos(), SystemClock.uptimeMillis(),
                        fotos, sitios?.ausentes ?: emptyList(), anterior, seguir
                    ).also(sincronia::recordar)
                }
                sistema.lanzar(i, juego, pantalla, seguir).onSuccess {
                    sesion = Sesion(juego, pantalla, guardada.inicio)
                    abiertos = abiertos + (i.paquete to juego.id)
                    cambiar { copy(historial = historial + (juego.id to (historial[juego.id] ?: Registro(0, 0)).copy(ultima = guardada.inicio))) }
                }.onFailure {
                    sincronia.olvidar(guardada)
                    guardada.anterior?.let(Consola::aplicar)
                    avisar("${nombre(i)} no ha aceptado el juego: ${it.message ?: "error desconocido"}")
                }
            } finally {
                tarda.cancel()
                lanzando = false
            }
        }
    }

    private fun descargar(j: Juego) {
        val r = j.remoto ?: return
        if (ajustes.raices.isEmpty()) { avisar("Elige antes la carpeta donde guardas las ROMs"); pedirCarpeta?.invoke(); return }
        descargas.pedir(r, ajustes.raices, ::avisar)
        bajados[j.id] = r.id
        avisar("Descargando ${j.titulo}")
    }

    /** Identificador de antes y número de RomM de lo que se ha pedido descargar. */
    private val bajados = HashMap<String, Int>()

    /** Un juego de varios archivos se reconoce por otro nombre cuando ya está aquí: la ficha abierta y el favorito le siguen. */
    private fun seguirBajados() {
        if (bajados.isEmpty()) return
        val hechos = locales.mapNotNull { j -> biblioteca.deRomm(j)?.let { it.id to j.id } }.toMap()
        bajados.entries.toList().forEach { (viejo, numero) ->
            val nuevo = hechos[numero] ?: return@forEach
            bajados.remove(viejo)
            if (nuevo == viejo) return@forEach
            fun Set<String>.con() = if (viejo in this) this - viejo + nuevo else this
            cambiar { copy(favoritos = favoritos.con(), ocultos = ocultos.con(), titulos = titulos[viejo]?.let { titulos - viejo + (nuevo to it) } ?: titulos) }
            if (vista == Vista.Ficha(viejo)) vista = Vista.Ficha(nuevo)
        }
    }

    // Carpeta de red

    /** Carpeta que se está viendo y lo que hay dentro. Nulo mientras se lee. */
    var red by mutableStateOf<Pair<String, List<Samba.Entrada>?>>("" to null)
        private set

    fun samba(): Samba? = Samba.partes(secretos["red.direccion"])?.let { Samba(it.first, it.second, secretos["red.usuario"], secretos["red.clave"]) }

    fun abrirRed(ruta: String) {
        ir(Vista.Lista("red", ruta))
        leerRed(ruta)
    }

    fun leerRed(ruta: String) {
        val s = samba() ?: return
        red = ruta to null
        ambito.launch {
            val r = withContext(Dispatchers.IO) { runCatching { s.listar(ruta) } }
            // Una respuesta lenta no sustituye a la carpeta en la que se ha entrado después.
            if (red.first != ruta) return@launch
            r.onSuccess { red = ruta to it }.onFailure { red = ruta to emptyList(); avisar(explicar(it)) }
        }
    }

    /** La consola se deduce de la carpeta en la que está el archivo o de su extensión. */
    fun copiarDeRed(ruta: String, archivos: List<Samba.Entrada>) {
        val s = samba() ?: return
        if (ajustes.raices.isEmpty()) return avisar("Elige antes la carpeta donde guardas las ROMs")
        val deCarpeta = ruta.split('/').reversed().firstNotNullOfOrNull { Consolas.porCarpeta(it) }
        var n = 0
        archivos.forEach { a ->
            val consola = (deCarpeta ?: Consolas.porExtensionExclusiva(a.nombre.substringAfterLast('.')))?.id ?: return@forEach
            val origen = if (ruta.isEmpty()) a.nombre else "$ruta/${a.nombre}"
            n++
            descargas.pedir(Descarga("red:$origen", Escaner.titulo(a.nombre.substringBeforeLast('.')), consola, a.nombre, a.tamano) { destino, seguir, avance -> s.copiar(origen, destino, seguir, avance) }, ajustes.raices, ::avisar)
        }
        avisar(if (n == 0) "No sé de qué consola es. Ponlo en una carpeta con su nombre." else if (n == 1) "Copiando ${archivos.first().nombre}" else "Copiando $n archivos")
    }

    private fun pantallaDe(d: Destino): Int = if (d == Destino.ABAJO) segunda ?: Display.DEFAULT_DISPLAY else Display.DEFAULT_DISPLAY

    /** Pantallas en las que se está viendo Bisel. */
    private val delante = HashSet<Int>()
    private val cerrando = HashSet<Long>()

    fun alSalir(pantalla: Int) { delante -= pantalla }

    /** La actividad de esa pantalla ha vuelto a primer plano: el juego ha terminado. */
    fun alVolver(pantalla: Int) {
        delante += pantalla
        actualizarSistema()
        val s = sincronia.recordada() ?: return
        // La pantalla en la que se abrió puede haber dejado de existir.
        if (s.pantalla != pantalla && (s.pantalla == Display.DEFAULT_DISPLAY || s.pantalla == segunda)) return
        ambito.launch {
            // Algunos emuladores pasan un instante por aquí al abrirse. Si a los 3 segundos sigue Bisel, no ha llegado a abrirse.
            val falta = 3_000 - (System.currentTimeMillis() - s.inicio)
            if (falta in 1..3_000) {
                delay(falta)
                if (pantalla !in delante || sincronia.recordada()?.inicio != s.inicio) return@launch
                if (sesion?.inicio == s.inicio) sesion = null
                if (!s.seguida) abiertos = abiertos - s.paquete
                sincronia.olvidar(s)
                s.anterior?.let { withContext(Dispatchers.IO) { Consola.aplicar(it) } }
            } else cerrar(s)
        }
    }

    private suspend fun esperar(listo: () -> Boolean) { withTimeoutOrNull(20_000) { while (!listo()) delay(150) } }

    /** Apunta el tiempo jugado y mira si ha cambiado la partida. La subida a RomM sigue después por su cuenta. */
    private suspend fun cerrar(s: SesionGuardada) {
        if (!cerrando.add(s.inicio)) return
        try {
            if (sesion?.inicio == s.inicio) sesion = null
            // Si la consola se ha apagado con el juego abierto, no se sabe cuánto se jugó.
            val minutos = if (s.encendido == sistema.encendidos()) ((SystemClock.uptimeMillis() - s.despierta) / 60_000).toInt().coerceAtLeast(0) else 0
            if (!s.contada) {
                cambiar { copy(historial = historial + (s.juego to (historial[s.juego] ?: Registro(0, 0)).let { r -> r.copy(ultima = System.currentTimeMillis(), minutos = r.minutos + minutos) })) }
                // Si Android cierra Bisel antes de terminar, el tiempo no se cuenta dos veces.
                withContext(Dispatchers.IO) { if (sincronia.recordada()?.inicio == s.inicio) sincronia.recordar(s.copy(contada = true)) }
            }
            s.anterior?.let { withContext(Dispatchers.IO) { Consola.aplicar(it) } }
            // Android puede haber cerrado Bisel mientras se jugaba: hay que esperar a que vuelva a tener sus listas.
            esperar { apps.isNotEmpty() }
            esperar { locales.any { it.id == s.juego } || !buscando }
            val j = locales.firstOrNull { it.id == s.juego }
            val i = j?.let { emuladores(it).firstOrNull { e -> e.paquete == s.paquete } }
            if (j != null && i != null) {
                withContext(Dispatchers.IO) { runCatching { sincronia.alTerminar(s, i, j, ajustes) } }
                    .onSuccess { p -> if (p != null) cambiar { copy(partidas = partidas + (j.id to p)) } }
                    .onFailure { avisar("No se ha podido mirar la partida: ${it.message}") }
                ambito.launch { subirSola(i, j) }
                biblioteca.pedirLogros(j, true)
            }
            sincronia.olvidar(s)
        } finally {
            cerrando -= s.inicio
        }
        compartirPronto()
    }

    // Partidas

    /** Juegos con una partida en RomM más nueva que la que vio esta consola. */
    private var otras by mutableStateOf<Set<String>>(emptySet())

    fun hayOtraPartida(j: Juego) = ajustes.partidas[j.id]?.conflicto == true || j.id in otras

    /** Un juego, una operación: si dos subidas se cruzaran, la vieja podría quedar como la más reciente. */
    private val turnos = HashMap<String, Mutex>()

    private fun turno(j: Juego) = turnos.getOrPut(j.id) { Mutex() }

    private suspend fun subirSola(i: Instalado, j: Juego) = turno(j).withLock {
        if (!ajustes.partidasSolas || ajustes.partidas[j.id]?.emulador != i.emulador.id) return@withLock
        withContext(Dispatchers.IO) { runCatching { if (sincronia.impedimento(i, j, ajustes) == null) sincronia.sincronizar(i, j, ajustes, Sincronia.Orden.AUTOMATICO) else null } }
            .onSuccess { r -> r?.let { terminado(j, it) } }.onFailure { avisar("Partida sin subir: ${explicar(it)}") }
    }

    /** Emuladores que se ha pedido cerrar a mano. */
    private val cerradosAMano = HashSet<String>()

    /**
     * Un emulador abierto conserva la partida vieja en memoria y la escribiría encima de la nueva. Bisel lo
     * cierra; si Android no le deja, pide que se cierre y espera a que se vuelva a pulsar.
     */
    private suspend fun cerrarEmulador(i: Instalado): Boolean {
        val abierto = i.paquete in abiertos
        val hecho = withContext(Dispatchers.IO) { sistema.cerrar(i.paquete) }
        if (!hecho && abierto && cerradosAMano.add(i.paquete)) {
            avisar("Cierra ${nombre(i)} desde las apps recientes y vuelve a pulsar. Si sigue abierto, pisaría la partida.")
            return false
        }
        cerradosAMano -= i.paquete
        abiertos = abiertos - i.paquete
        if (hecho) delay(700)
        return true
    }

    private fun terminado(j: Juego, r: Sincronia.Resultado) {
        cambiar { copy(partidas = partidas + (j.id to r.partida)) }
        if (!r.partida.conflicto) otras = otras - j.id
        avisar(r.texto)
    }

    /** Al abrir la ficha: si se ha seguido en otra consola, conviene saberlo antes de jugar. */
    private fun mirarSiHayOtra(j: Juego) {
        val i = emulador(j) ?: return
        if (!ajustes.partidasSolas || j.remoto != null || i.emulador.partidas == null || biblioteca.cuentas.romm == null || biblioteca.deRomm(j) == null) return
        ambito.launch {
            val f = withContext(Dispatchers.IO) { runCatching { sincronia.hayMasNueva(i, j, ajustes) }.getOrNull() }
            if (f == null) otras = otras - j.id else if (!hayOtraPartida(j)) { otras = otras + j.id; avisar("En RomM hay una partida más nueva de este juego. Está en Partida.") }
        }
    }

    var infoPartida by mutableStateOf<InfoPartida?>(null)
        private set

    private fun mirarPartida(j: Juego) {
        val i = emulador(j)
        if (infoPartida?.juego != j.id) infoPartida = InfoPartida(j.id)
        ambito.launch {
            val a = ajustes
            val local = withContext(Dispatchers.IO) {
                InfoPartida(j.id, false, runCatching { sincronia.impedimento(i, j, a) }.getOrElse { it.message ?: "No se puede leer la carpeta" }, "Consultando", i?.let { sincronia.listarCopias(j, it.emulador.id) } ?: emptyList())
            }
            if (infoPartida?.juego != j.id) return@launch
            infoPartida = local
            if (local.impedimento != null || i == null) return@launch
            val r = withContext(Dispatchers.IO) { runCatching { sincronia.hayMasNueva(i, j, a) } }
            if (infoPartida?.juego == j.id) infoPartida = local.copy(remota = r.fold({ f -> if (f == null) "Nada más nuevo" else "Del " + sincronia.fecha(f) }, { explicar(it) }))
        }
    }

    fun moverPartida(j: Juego, orden: Sincronia.Orden) {
        val i = emulador(j) ?: return avisar("Falta el emulador")
        ambito.launch {
            if (orden == Sincronia.Orden.BAJAR && !cerrarEmulador(i)) return@launch
            avisar("Sincronizando la partida")
            turno(j).withLock { withContext(Dispatchers.IO) { runCatching { sincronia.sincronizar(i, j, ajustes, orden) } }.onSuccess { terminado(j, it) }.onFailure { avisar(explicar(it)) } }
            mirarPartida(j)
        }
    }

    fun recuperarCopia(j: Juego, f: File) {
        val i = emulador(j) ?: return avisar("Falta el emulador")
        ambito.launch {
            if (!cerrarEmulador(i)) return@launch
            turno(j).withLock { withContext(Dispatchers.IO) { runCatching { sincronia.recuperar(i, j, ajustes, f) } }.onSuccess { avisar("Copia recuperada") }.onFailure { avisar(explicar(it)) } }
            mirarPartida(j)
        }
    }

    private var esperandoCompartir: Job? = null
    private val turnoCompartir = Mutex()

    fun compartirPronto(ya: Boolean = false) {
        if (!ajustes.compartir || biblioteca.cuentas.romm == null) return
        esperandoCompartir?.cancel()
        esperandoCompartir = ambito.launch {
            if (!ya) delay(4_000)
            // Lo que ya ha empezado se termina: cortarlo a medias dejaría sin aplicar lo de la otra consola.
            ambito.launch { turnoCompartir.withLock { compartir(ya) } }
        }
    }

    private suspend fun compartir(decirlo: Boolean) {
        val yo = almacen.consola
        val enviado = ajustes.compartidos(yo)
        withContext(Dispatchers.IO) { runCatching { sincronia.compartir(enviado) } }.onSuccess { nuevo ->
            // Mientras respondía el servidor puede haber cambiado algo aquí.
            val ahora = ajustes.compartidos(yo)
            val junto = if (ahora == enviado) nuevo else Compartidos.mezclar(enviado, ahora, nuevo)
            if (junto != ahora) cambiar { conCompartidos(junto, yo) }
            sincronia.acordado(nuevo)
            if (decirlo) avisar("Favoritos y tiempos al día")
        }.onFailure { if (decirlo) avisar(explicar(it)) }
    }

    // Carátulas

    var consultaCorregir by mutableStateOf("")
        private set

    fun abrirCorregir(j: Juego) {
        ir(Vista.Corregir(j.id))
        corregir(j, j.titulo)
    }

    private var pidiendoOpciones: Job? = null

    private fun corregir(j: Juego, texto: String) {
        consultaCorregir = texto
        opciones = null
        pidiendoOpciones?.cancel()
        pidiendoOpciones = ambito.launch {
            val (lista, fallos) = biblioteca.opciones(j, texto, ajustes)
            opciones = lista
            fallos.firstOrNull()?.let(::avisar)
        }
    }

    private fun ponerCaratula(j: Juego, d: Datos) {
        ambito.launch {
            avisar("Guardando la carátula")
            biblioteca.elegir(j, d)
            avisar("Carátula cambiada")
        }
        volver()
    }

    fun completarCaratulas(aMano: Boolean = false) {
        if (!acceso) return
        biblioteca.completar(locales, { ajustes }, ::avisar) { if (aMano) avisar("Búsqueda de carátulas terminada") }
    }

    // RomM

    fun traerRomm(callado: Boolean = false) {
        if (biblioteca.cuentas.romm == null) return
        ambito.launch {
            runCatching { biblioteca.traerRomm() }
                .onSuccess { catalogoLeido = System.currentTimeMillis(); if (!callado) avisar("RomM: ${if (it == 1) "1 juego" else "$it juegos"}"); if (ajustes.caratulasSolas) completarCaratulas() }
                .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; if (!callado) avisar(explicar(it)) }
        }
    }

    private var catalogoLeido = 0L
    private var ultimoIntento = 0L

    /** Hay conexión: se piden las imágenes que fallaron y lo que no se pudo leer sin red. */
    fun alHaberRed() {
        ambito.launch {
            Caratulas.reintentar()
            ultimoIntento = 0
            ponerAlDia()
            if (ajustes.asistenteHecho) compartirPronto()
        }
    }

    /** Catálogo de RomM dos veces al día y novedades de las apps una. Si no responden, se vuelve a probar a los diez minutos. */
    private fun ponerAlDia() {
        val ahora = System.currentTimeMillis()
        if (!ajustes.asistenteHecho || sesion != null || ahora - ultimoIntento < 600_000L) return
        ultimoIntento = ahora
        if (ahora - catalogoLeido > 12 * 3_600_000L && biblioteca.actividad == null) traerRomm(callado = true)
        if (ajustes.avisarNovedades && actualizador.apps.isNotEmpty() && ahora - almacen.revisado > 20 * 3_600_000L) actualizador.buscar(ajustes) { respondidas, _ ->
            if (respondidas > 0) almacen.revisado = System.currentTimeMillis()
            if (actualizador.novedades > 0) avisar(if (actualizador.novedades == 1) "Hay 1 app por actualizar" else "Hay ${actualizador.novedades} apps por actualizar")
        }
    }

    /** Lanza algo que tarda y avisa del resultado. */
    fun probar(texto: String, tarea: () -> String, alAcertar: () -> Unit = {}) {
        avisar(texto)
        ambito.launch {
            withContext(Dispatchers.IO) { runCatching(tarea) }.onSuccess { avisar(it); alAcertar() }.onFailure { avisar(explicar(it)) }
        }
    }

    private fun explicar(e: Throwable): String = when (e) {
        is java.net.UnknownHostException -> "No encuentro ese servidor. Revisa la dirección y la red."
        is java.net.ConnectException, is java.net.SocketTimeoutException -> "El servidor no responde. Revisa la dirección y que esté encendido."
        is javax.net.ssl.SSLException -> "La conexión segura ha fallado. Si el servidor está en casa, prueba con http://"
        else -> e.message ?: "No ha funcionado"
    }

    // Sistema

    /** Al arrancar espera a que Android diga que hay red. */
    private var primeraVez = true

    fun actualizarSistema() {
        segunda = sistema.segundaPantalla()?.displayId
        val antes = acceso
        acceso = sistema.accesoArchivos()
        esInicio = sistema.esInicio()
        ambito.launch {
            apps = withContext(Dispatchers.IO) { sistema.apps() }
            actualizador.preparar(catalogo, otrasApps, apps, ajustes)
            if (primeraVez) primeraVez = false else ponerAlDia()
        }
        if (acceso && (!antes || locales.isEmpty()) && escaneo?.isActive != true) escanear()
    }

    fun escanear() {
        if (!acceso) return
        escaneo?.cancel()
        escaneo = ambito.launch {
            buscando = true
            try {
                val raices = ajustes.raices.ifEmpty { withContext(Dispatchers.IO) { sistema.raicesProbables().map { it.absolutePath } } }
                val antes = locales
                locales = withContext(Dispatchers.IO) {
                    descargas.limpiar(raices)
                    // Al encender, la tarjeta tarda en aparecer: mientras no esté, se conserva lo que tenía.
                    val faltan = raices.filter { !File(it).isDirectory }
                    val nuevos = Escaner.escanear(raices.map(::File))
                    val puestos = nuevos.mapTo(HashSet()) { it.id }
                    (nuevos + antes.filter { j -> j.id !in puestos && faltan.any { j.ruta.startsWith("$it/") } }).also { biblioteca.guardarJuegos(it) }
                }
                if (ajustes.raices.isEmpty() && raices.isNotEmpty()) cambiar { copy(raices = raices) }
                seguirBajados()
            } finally {
                buscando = false
            }
            if (ajustes.caratulasSolas && ajustes.asistenteHecho) completarCaratulas()
        }
    }

    fun anadirCarpeta(ruta: String) {
        paquetePartidas?.let { p -> paquetePartidas = null; return ponerCarpetaPartidas(p, ruta) }
        cambiar { copy(raices = (raices + ruta).distinct()) }
        escanear()
    }

    /** Solo se acepta si dentro está la carpeta que usa ese emulador: con otra, la partida de un juego sería la de todos. */
    private fun ponerCarpetaPartidas(paquete: String, ruta: String) {
        val e = catalogo.firstOrNull { x -> x.paquetes.any { Emuladores.coincide(it, paquete) } } ?: return
        val regla = e.partidas ?: return
        ambito.launch {
            val buena = withContext(Dispatchers.IO) { sincronia.carpetaValida(regla, ruta) }
            if (buena == null) return@launch avisar("Ahí no están las partidas de ${e.nombre}. Elige la carpeta que contiene ${regla.cola}.")
            cambiar { copy(carpetaPartidas = carpetaPartidas + (paquete to buena)) }
            avisar("Carpeta de partidas de ${e.nombre} guardada")
        }
    }

    // Copia de los ajustes

    fun copiaAjustes(): String = ArchivoBisel(ArchivoBisel.AJUSTES, almacen.consola, ajustes).texto()

    /** Sustituye los ajustes por los del archivo, después de guardar los de ahora. Devuelve lo que ha pasado. */
    fun recuperarAjustes(texto: String): String {
        val f = ArchivoBisel.leer(texto, ArchivoBisel.AJUSTES) ?: return "Ese archivo no es una copia de los ajustes de Bisel"
        val copia = File(Biblioteca.publica, "ajustes-antes-${java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.ROOT).format(java.util.Date())}.json")
        runCatching { copia.parentFile?.mkdirs(); copia.writeText(copiaAjustes()) }.onFailure { return "No se ha podido guardar una copia de los ajustes de ahora. No se ha cambiado nada." }
        val a = ajustes
        // Lo que no estuviera en la copia no es que se haya borrado: que no desaparezca de las demás consolas.
        sincronia.olvidarAcuerdo()
        cambiar {
            // De otra consola no valen las rutas ni el punto en el que estaban sus partidas.
            if (f.consola == almacen.consola) f.ajustes else f.ajustes.deOtraConsola(f.consola.ifEmpty { "otra" }).copy(raices = a.raices, instaladas = a.instaladas, carpetaPartidas = a.carpetaPartidas, partidas = a.partidas)
        }
        escanear()
        return "Ajustes recuperados. Los de antes están en Bisel/${copia.name}"
    }

    /** Si no es nulo, la próxima carpeta que se elija es la de partidas de este emulador. */
    var paquetePartidas: String? = null

    var pedirCarpeta: (() -> Unit)? = null
    var pedirAcceso: (() -> Unit)? = null
    var pedirArchivo: ((String) -> Unit)? = null
    var verVideo: (() -> Unit)? = null
    var revisarPantallas: (() -> Unit)? = null

    fun cambiar(f: Ajustes.() -> Ajustes) {
        val antes = ajustes
        ajustes = ajustes.f()
        almacen.guardar(ajustes)
        if (antes.dosPantallas != ajustes.dosPantallas) revisarPantallas?.invoke()
    }

    fun avisar(texto: String) {
        Log.i("Bisel", texto)
        aviso = texto
        avisoPendiente?.cancel()
        // Tiempo para leerlo entero.
        avisoPendiente = ambito.launch { delay((texto.length * 70L).coerceIn(4_000, 10_000)); aviso = null }
    }

    companion object {
        const val RECIENTES = "recientes"
        const val FAVORITOS = "favoritos"
        const val Z_RECIENTES = "recientes"
        const val Z_CONSOLAS = "consolas"
        const val Z_FICHAS = "fichas"
        const val Z_JUEGOS = "juegos"
        const val Z_APPS = "apps"
        const val Z_PC = "pc"
        const val Z_ACCIONES = "acciones"
        const val Z_EMULADORES = "emuladores"
        const val Z_PANTALLA = "pantalla"
        const val Z_MAS = "mas"
        const val Z_LOGROS = "logros"
        const val Z_OPCIONES = "opciones"
        const val Z_PIE = "pie"
        const val Z_ENCONTRADOS = "encontrados"
        const val Z_TECLAS = "teclas"
        const val Z_RENGLONES = "renglones"
        const val MAX_COLUMNAS = 10
        const val MAX_FILAS = 10

        /** Si algo falla sin que nadie lo recoja, se anota y el launcher sigue: es la pantalla de inicio de la consola. */
        fun ambito() = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + CoroutineExceptionHandler { _, e -> Log.e("Bisel", "Tarea fallida", e) })
    }
}

/** Teclado propio, para escribir con el mando en cualquiera de las dos pantallas. */
object Teclado {
    const val COLUMNAS = 10
    const val MAYUSCULAS = "Mayús"
    const val SIGNOS = "#+="
    const val ESPACIO = "Espacio"
    const val BORRAR = "Borrar"
    const val PEGAR = "Pegar"
    const val HECHO = "Hecho"
    private val letras = "1234567890qwertyuiopasdfghjklñzxcvbnm.-_".map { it.toString() }
    private val signos = "1234567890!\"#$%&/()=?¿¡*+[]{}<|\\~^'`,;:€".map { it.toString() }
    private val pie = listOf(MAYUSCULAS, SIGNOS, "@", ":", "/", ESPACIO, BORRAR, PEGAR, ",", HECHO)
    const val TOTAL = 50

    /** Empieza en la letra del centro. */
    const val INICIO = 24

    fun tecla(modo: Int, i: Int): String = if (i >= 40) pie[i - 40] else when (modo) { 1 -> letras[i].uppercase(); 2 -> signos.getOrElse(i) { "." }; else -> letras[i] }
}
