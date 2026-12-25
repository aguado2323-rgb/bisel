package com.bisel.launcher

import android.provider.Settings
import android.view.Display
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Cursor
import com.bisel.nucleo.Desplazamiento
import com.bisel.nucleo.Destino
import com.bisel.nucleo.Direccion
import com.bisel.nucleo.Emulador
import com.bisel.nucleo.Emuladores
import com.bisel.nucleo.Escaner
import com.bisel.nucleo.Instalado
import com.bisel.nucleo.Juego
import com.bisel.nucleo.Zona
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Pestana(val nombre: String) { JUEGOS("Juegos"), PC("PC y PS5"), APPS("Apps"), AJUSTES("Ajustes") }

sealed interface Vista {
    data object Inicio : Vista
    data class Carpeta(val categoria: String) : Vista
    data class Ficha(val juego: String) : Vista
    data object Pc : Vista
    data object Apps : Vista
    data object Opciones : Vista
    data object Categorias : Vista
    data object Carpetas : Vista
}

/** Una consola con juegos, o una agrupación como Favoritos. */
data class Categoria(val id: String, val nombre: String, val corto: String, val juegos: List<Juego>)

/** Un renglón de los ajustes. Izquierda y derecha cambian el valor; aceptar pasa al siguiente o abre. */
class Renglon(val titulo: String, val valor: String, val cambiar: ((Int) -> Unit)? = null, val abrir: (() -> Unit)? = null)

data class Sesion(val juego: Juego, val pantalla: Int, val inicio: Long)

/**
 * Estado único del launcher. Las dos pantallas leen de aquí y las dos mandan aquí sus teclas, así que
 * da igual cuál tenga el foco.
 */
class Estado(private val sistema: Sistema, private val almacen: Almacen, private val catalogo: List<Emulador>) {
    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var escaneo: Job? = null
    private var avisoPendiente: Job? = null

    var ajustes by mutableStateOf(almacen.leer())
        private set
    var vista by mutableStateOf<Vista>(Vista.Inicio)
        private set
    var cursor by mutableStateOf(Cursor())
        private set
    var ficha by mutableStateOf(0)
        private set
    var juegos by mutableStateOf<List<Juego>>(emptyList())
        private set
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

    private val pila = ArrayDeque<Pair<Vista, Cursor>>()

    val doble: Boolean get() = segunda != null && ajustes.dosPantallas

    val porId by derivedStateOf { juegos.associateBy { it.id } }

    val recientes by derivedStateOf {
        ajustes.historial.entries.sortedByDescending { it.value.ultima }.mapNotNull { porId[it.key] }.take(24)
    }

    /** Todas las categorías con contenido, incluidas las que el usuario ha ocultado. */
    val todas by derivedStateOf {
        val porConsola = juegos.groupBy { it.consola }
        buildList {
            if (recientes.isNotEmpty()) add(Categoria(RECIENTES, "Seguir jugando", "Recientes", recientes))
            val fav = juegos.filter { it.id in ajustes.favoritos }
            if (fav.isNotEmpty()) add(Categoria(FAVORITOS, "Favoritos", "Favoritos", fav))
            Consolas.todas.forEach { c -> porConsola[c.id]?.let { add(Categoria(c.id, c.nombre, c.corto, it)) } }
        }
    }

    val visibles by derivedStateOf { todas.filter { it.id !in ajustes.ocultas } }

    /** En Escaparate, lo reciente tiene su propia fila y no se repite entre las consolas. */
    val carpetas by derivedStateOf { if (ajustes.tema == Tema.ESCAPARATE) visibles.filter { it.id != RECIENTES } else visibles }

    val filaReciente by derivedStateOf {
        if (ajustes.tema == Tema.ESCAPARATE && RECIENTES !in ajustes.ocultas) recientes else emptyList()
    }

    val appsPc by derivedStateOf { apps.filter { a -> Sistema.paquetesPc.any { Emuladores.coincide(it, a.paquete) } } }

    val pestana: Pestana
        get() = when (vista) {
            Vista.Pc -> Pestana.PC
            Vista.Apps -> Pestana.APPS
            Vista.Opciones, Vista.Categorias, Vista.Carpetas -> Pestana.AJUSTES
            else -> Pestana.JUEGOS
        }

    val listaJuegos: List<Juego>
        get() = when (val v = vista) {
            is Vista.Carpeta -> todas.firstOrNull { it.id == v.categoria }?.juegos ?: emptyList()
            Vista.Inicio -> if (ajustes.tema == Tema.VITRINA) carpetas.getOrNull(ficha.coerceAtMost(carpetas.lastIndex))?.juegos ?: emptyList() else emptyList()
            else -> emptyList()
        }

    val juegoFicha: Juego? get() = (vista as? Vista.Ficha)?.let { porId[it.juego] }

    val zonas: List<Zona>
        get() = when (vista) {
            Vista.Inicio -> when {
                carpetas.isEmpty() && filaReciente.isEmpty() -> emptyList()
                ajustes.tema == Tema.ESCAPARATE -> listOf(fila(Z_RECIENTES, filaReciente.size), rejillaConsolas())
                ajustes.tema == Tema.VITRINA -> listOf(fila(Z_FICHAS, carpetas.size), rejillaJuegos(listaJuegos.size))
                else -> listOf(rejillaConsolas())
            }
            is Vista.Carpeta -> listOf(rejillaJuegos(listaJuegos.size))
            is Vista.Ficha -> juegoFicha?.let { j ->
                listOf(Zona(Z_ACCIONES, 2, 2), Zona(Z_EMULADORES, emuladores(j).size, 1), Zona(Z_PANTALLA, if (doble) Destino.entries.size else 0, Destino.entries.size))
            } ?: emptyList()
            Vista.Pc -> listOf(rejillaApps(appsPc.size))
            Vista.Apps -> listOf(rejillaApps(apps.size))
            Vista.Opciones, Vista.Categorias, Vista.Carpetas -> listOf(Zona(Z_RENGLONES, renglones.size, 1, 8))
        }

    private fun fila(nombre: String, total: Int) = Zona(nombre, total, total.coerceAtLeast(1), 1, Desplazamiento.HORIZONTAL)

    private fun rejillaApps(total: Int) = Zona(Z_APPS, total, if (doble) 5 else 8, if (doble) 4 else 4, flujo())

    private fun flujo() = ajustes.desplazamiento

    private fun rejillaConsolas(): Zona {
        val (c, f) = when (ajustes.tema) {
            Tema.ESCAPARATE -> if (doble) 4 to 2 else 8 to 1
            Tema.VITRINA -> 1 to 1
            Tema.CARTEL -> 1 to 8
            Tema.PANORAMICO -> if (doble) 3 to 3 else 4 to 2
            Tema.TIPOGRAFICO -> if (doble) 2 to 4 else 1 to 8
        }
        return Zona(Z_CONSOLAS, carpetas.size, ajustes.columnasConsolas.siNo(c), ajustes.filasConsolas.siNo(f), flujo())
    }

    private fun rejillaJuegos(total: Int): Zona {
        val (c, f) = when (ajustes.tema) {
            Tema.ESCAPARATE -> if (doble) 4 to 2 else 8 to 1
            Tema.VITRINA -> 4 to 2
            Tema.CARTEL, Tema.TIPOGRAFICO -> 1 to 8
            Tema.PANORAMICO -> if (doble) 3 to 3 else 4 to 2
        }
        return Zona(Z_JUEGOS, total, ajustes.columnasJuegos.siNo(c), ajustes.filasJuegos.siNo(f), flujo())
    }

    private fun Int.siNo(automatico: Int) = if (this > 0) this else automatico

    fun seleccion(zona: String): Int {
        val z = zonas
        val c = cursor.ajustar(z)
        return if (z.getOrNull(c.zona)?.nombre == zona) c.indice else -1
    }

    private fun zonaActual(): Pair<String, Int>? {
        val z = zonas
        val c = cursor.ajustar(z)
        return z.getOrNull(c.zona)?.takeIf { it.total > 0 }?.let { it.nombre to c.indice }
    }

    /** Lo que debe enseñar la pantalla de arriba. */
    val categoriaDestacada: Categoria? get() = zonaActual()?.takeIf { it.first == Z_CONSOLAS }?.let { carpetas.getOrNull(it.second) }

    val juegoDestacado: Juego?
        get() {
            juegoFicha?.let { return it }
            val (zona, i) = zonaActual() ?: return null
            return when (zona) {
                Z_RECIENTES -> filaReciente.getOrNull(i)
                Z_JUEGOS -> listaJuegos.getOrNull(i)
                Z_FICHAS -> listaJuegos.firstOrNull()
                Z_CONSOLAS -> carpetas.getOrNull(i)?.juegos?.let { js -> js.maxByOrNull { ajustes.historial[it.id]?.ultima ?: 0 } }
                else -> null
            }
        }

    // Emuladores

    fun emuladores(juego: Juego): List<Instalado> = Emuladores.disponibles(catalogo, juego.consola, apps.map { it.paquete })

    fun emulador(juego: Juego): Instalado? {
        val lista = emuladores(juego)
        val elegido = ajustes.emuladorJuego[juego.id] ?: ajustes.emuladorConsola[juego.consola]
        return lista.firstOrNull { it.paquete == elegido } ?: lista.firstOrNull()
    }

    fun nombre(i: Instalado): String = apps.firstOrNull { it.paquete == i.paquete }?.nombre ?: i.emulador.nombre

    fun destino(juego: Juego): Destino = ajustes.destinoJuego[juego.id] ?: Destino.AUTOMATICO

    // Órdenes del mando y de los toques

    fun mover(d: Direccion) {
        if (sesion != null) sesion = null
        val z = zonas
        val antes = cursor.ajustar(z)
        if (z.getOrNull(antes.zona)?.nombre == Z_RENGLONES && (d == Direccion.IZQUIERDA || d == Direccion.DERECHA)) {
            renglones.getOrNull(antes.indice)?.cambiar?.invoke(if (d == Direccion.DERECHA) 1 else -1)
            return
        }
        cursor = antes.mover(d, z)
        alSeleccionar()
    }

    private fun alSeleccionar() {
        zonaActual()?.let { (zona, i) -> if (zona == Z_FICHAS) ficha = i }
    }

    fun tocar(zona: String, indice: Int) {
        val n = zonas.indexOfFirst { it.nombre == zona }
        if (n < 0) return
        val nuevo = Cursor(n, indice)
        val directo = zona == Z_ACCIONES || zona == Z_EMULADORES || zona == Z_PANTALLA || zona == Z_RENGLONES || zona == Z_APPS
        val repetido = cursor.ajustar(zonas) == nuevo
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
        when (zona) {
            Z_RECIENTES -> filaReciente.getOrNull(i)?.let { ir(Vista.Ficha(it.id)) }
            Z_JUEGOS -> listaJuegos.getOrNull(i)?.let { ir(Vista.Ficha(it.id)) }
            Z_CONSOLAS -> carpetas.getOrNull(i)?.let { ir(Vista.Carpeta(it.id)) }
            Z_FICHAS -> mover(Direccion.ABAJO)
            Z_APPS -> (if (vista == Vista.Pc) appsPc else apps).getOrNull(i)?.let { a -> sistema.abrir(a, pantallaDe(Destino.AUTOMATICO)).onFailure { avisar("No se ha podido abrir ${a.nombre}") } }
            Z_ACCIONES -> if (i == 0) jugar() else favorito()
            Z_EMULADORES -> juegoFicha?.let { j -> emuladores(j).getOrNull(i)?.let { elegirEmulador(j, it) } }
            Z_PANTALLA -> juegoFicha?.let { j -> cambiar { copy(destinoJuego = destinoJuego + (j.id to Destino.entries[i])) } }
            Z_RENGLONES -> renglones.getOrNull(i)?.let { r -> r.abrir?.invoke() ?: r.cambiar?.invoke(1) }
        }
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
        val anterior = pila.removeLastOrNull()
        if (anterior != null) { vista = anterior.first; cursor = anterior.second } else if (vista != Vista.Inicio) raiz(Vista.Inicio)
    }

    fun irAInicio() { sesion = null; raiz(Vista.Inicio) }

    fun abrir(p: Pestana) = raiz(when (p) { Pestana.JUEGOS -> Vista.Inicio; Pestana.PC -> Vista.Pc; Pestana.APPS -> Vista.Apps; Pestana.AJUSTES -> Vista.Opciones })

    fun pestana(paso: Int) = abrir(Pestana.entries[(pestana.ordinal + paso).mod(Pestana.entries.size)])

    private fun raiz(v: Vista) { pila.clear(); vista = v; cursor = Cursor(); ficha = 0 }

    private fun ir(v: Vista) { pila.addLast(vista to cursor); vista = v; cursor = Cursor() }

    /** Botón X: va directo a elegir con qué jugar. */
    fun jugarCon() {
        if (vista !is Vista.Ficha) juegoDestacado?.let { ir(Vista.Ficha(it.id)) }
        if (vista is Vista.Ficha) cursor = Cursor(1, juegoFicha?.let { j -> emuladores(j).indexOf(emulador(j)) }?.coerceAtLeast(0) ?: 0)
    }

    fun favorito() {
        val j = juegoDestacado ?: return
        val quitar = j.id in ajustes.favoritos
        cambiar { copy(favoritos = if (quitar) favoritos - j.id else favoritos + j.id) }
        avisar(if (quitar) "Quitado de favoritos" else "Añadido a favoritos")
    }

    fun intercambiar() {
        if (doble) cambiar { copy(intercambiar = !intercambiar) }
    }

    /** L2 y R2: menos o más columnas en la rejilla que se está viendo. */
    fun densidad(paso: Int) {
        val z = zonas.getOrNull(cursor.ajustar(zonas).zona) ?: return
        val n = (z.columnas + paso).coerceIn(1, MAX_COLUMNAS)
        when (z.nombre) {
            Z_JUEGOS -> cambiar { copy(columnasJuegos = n) }
            Z_CONSOLAS -> cambiar { copy(columnasConsolas = n) }
        }
    }

    fun jugar() {
        val juego = juegoDestacado ?: return
        val i = emulador(juego)
        if (i == null) {
            val consola = Consolas.porId(juego.consola)?.nombre ?: juego.consola
            avisar("No hay ningún emulador de $consola instalado")
            return
        }
        val pantalla = pantallaDe(destino(juego))
        sistema.lanzar(i, juego, pantalla).onSuccess {
            val ahora = System.currentTimeMillis()
            sesion = Sesion(juego, pantalla, ahora)
            cambiar { copy(historial = historial + (juego.id to Registro(ahora, historial[juego.id]?.minutos ?: 0))) }
        }.onFailure { avisar("${nombre(i)} no ha aceptado el juego: ${it.message ?: "error desconocido"}") }
    }

    private fun pantallaDe(d: Destino): Int = if (d == Destino.ABAJO) segunda ?: Display.DEFAULT_DISPLAY else Display.DEFAULT_DISPLAY

    /** La actividad de esa pantalla ha vuelto a primer plano: el juego ha terminado. */
    fun alVolver(pantalla: Int) {
        actualizarSistema()
        val s = sesion ?: return
        if (s.pantalla != pantalla || System.currentTimeMillis() - s.inicio < 3_000) return
        sesion = null
        val minutos = ((System.currentTimeMillis() - s.inicio) / 60_000).toInt()
        cambiar { copy(historial = historial + (s.juego.id to Registro(System.currentTimeMillis(), (historial[s.juego.id]?.minutos ?: 0) + minutos))) }
    }

    // Biblioteca

    fun actualizarSistema() {
        segunda = sistema.segundaPantalla()?.displayId
        val antes = acceso
        acceso = sistema.accesoArchivos()
        ambito.launch { apps = withContext(Dispatchers.IO) { sistema.apps() } }
        if (acceso && (!antes || juegos.isEmpty()) && escaneo?.isActive != true) escanear()
    }

    fun escanear() {
        escaneo?.cancel()
        escaneo = ambito.launch {
            buscando = true
            try {
                val raices = ajustes.raices.ifEmpty { withContext(Dispatchers.IO) { sistema.raicesProbables().map { it.absolutePath } } }
                juegos = withContext(Dispatchers.IO) { Escaner.escanear(raices.map(::File)) }
                if (ajustes.raices.isEmpty() && raices.isNotEmpty()) cambiar { copy(raices = raices) }
            } finally {
                buscando = false
            }
        }
    }

    fun anadirCarpeta(ruta: String) {
        cambiar { copy(raices = (raices + ruta).distinct()) }
        escanear()
    }

    var pedirCarpeta: (() -> Unit)? = null
    var pedirAcceso: (() -> Unit)? = null

    // Ajustes

    fun cambiar(f: Ajustes.() -> Ajustes) {
        ajustes = ajustes.f()
        almacen.guardar(ajustes)
    }

    fun avisar(texto: String) {
        aviso = texto
        avisoPendiente?.cancel()
        avisoPendiente = ambito.launch { delay(3_500); aviso = null }
    }

    private fun auto(n: Int) = if (n == 0) "Automático" else n.toString()

    private fun vuelta(actual: Int, paso: Int, maximo: Int) = (actual + paso).mod(maximo + 1)

    val renglones: List<Renglon>
        get() = when (vista) {
            Vista.Categorias -> todas.map { c ->
                val oculta = c.id in ajustes.ocultas
                val alternar: (Int) -> Unit = { cambiar { copy(ocultas = if (oculta) ocultas - c.id else ocultas + c.id) } }
                Renglon(c.nombre, if (oculta) "Oculta" else "Visible", cambiar = alternar)
            }
            Vista.Carpetas -> ajustes.raices.map { r ->
                Renglon(r, "Quitar", abrir = { cambiar { copy(raices = raices - r) }; escanear() })
            } + Renglon("Añadir carpeta", "", abrir = { pedirCarpeta?.invoke() }) +
                Renglon("Volver a buscar juegos", if (buscando) "Buscando" else "${juegos.size} juegos", abrir = ::escanear)
            Vista.Opciones -> buildList {
                add(Renglon("Tema", ajustes.tema.nombre, { p -> cambiar { copy(tema = Tema.entries[(tema.ordinal + p).mod(Tema.entries.size)]) } }))
                add(Renglon("Color", if (ajustes.oscuro) "Negro OLED" else "Claro", { cambiar { copy(oscuro = !oscuro) } }))
                add(Renglon("Columnas de juegos", auto(ajustes.columnasJuegos), { p -> cambiar { copy(columnasJuegos = vuelta(columnasJuegos, p, MAX_COLUMNAS)) } }))
                add(Renglon("Filas de juegos", auto(ajustes.filasJuegos), { p -> cambiar { copy(filasJuegos = vuelta(filasJuegos, p, MAX_FILAS)) } }))
                add(Renglon("Columnas de consolas", auto(ajustes.columnasConsolas), { p -> cambiar { copy(columnasConsolas = vuelta(columnasConsolas, p, MAX_COLUMNAS)) } }))
                add(Renglon("Filas de consolas", auto(ajustes.filasConsolas), { p -> cambiar { copy(filasConsolas = vuelta(filasConsolas, p, MAX_FILAS)) } }))
                add(Renglon("Desplazamiento", nombre(ajustes.desplazamiento), { p -> cambiar { copy(desplazamiento = Desplazamiento.entries[(desplazamiento.ordinal + p).mod(Desplazamiento.entries.size)]) } }))
                add(Renglon("Categorías", "${visibles.size} de ${todas.size} visibles", abrir = { ir(Vista.Categorias) }))
                add(Renglon("Carpetas de ROMs", "${juegos.size} juegos", abrir = { ir(Vista.Carpetas) }))
                if (segunda != null) {
                    add(Renglon("Pantallas", if (ajustes.dosPantallas) "Las dos" else "Solo una", { cambiar { copy(dosPantallas = !dosPantallas) } }))
                    if (ajustes.dosPantallas) add(Renglon("Controles", if (ajustes.intercambiar) "Arriba" else "Abajo", { cambiar { copy(intercambiar = !intercambiar) } }))
                }
                add(Renglon("Usar Bisel como inicio", "", abrir = { sistema.abrir(Settings.ACTION_HOME_SETTINGS) }))
                add(Renglon("Ajustes de Android", "", abrir = { sistema.abrir(Settings.ACTION_SETTINGS) }))
                add(Renglon("Versión", BuildConfig.VERSION_NAME))
            }
            else -> emptyList()
        }

    private fun nombre(d: Desplazamiento) = when (d) {
        Desplazamiento.VERTICAL -> "Vertical"
        Desplazamiento.HORIZONTAL -> "Horizontal"
        Desplazamiento.PAGINAS -> "Por páginas"
    }

    companion object {
        const val RECIENTES = "recientes"
        const val FAVORITOS = "favoritos"
        const val Z_RECIENTES = "recientes"
        const val Z_CONSOLAS = "consolas"
        const val Z_FICHAS = "fichas"
        const val Z_JUEGOS = "juegos"
        const val Z_APPS = "apps"
        const val Z_ACCIONES = "acciones"
        const val Z_EMULADORES = "emuladores"
        const val Z_PANTALLA = "pantalla"
        const val Z_RENGLONES = "renglones"
        const val MAX_COLUMNAS = 10
        const val MAX_FILAS = 10
    }
}
