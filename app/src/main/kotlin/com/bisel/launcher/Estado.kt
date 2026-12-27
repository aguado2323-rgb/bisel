package com.bisel.launcher

import android.os.SystemClock
import android.util.Log
import android.view.Display
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bisel.launcher.preferencias.Almacen
import com.bisel.launcher.preferencias.Cambio
import com.bisel.launcher.preferencias.Parte
import com.bisel.launcher.preferencias.RepositorioAjustes
import com.bisel.launcher.preferencias.Secretos
import com.bisel.nucleo.Arte
import com.bisel.nucleo.Buscar
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Copias
import com.bisel.nucleo.Cursor
import com.bisel.nucleo.Datos
import com.bisel.nucleo.DesdeMovil
import com.bisel.nucleo.Desplazamiento
import com.bisel.nucleo.Destino
import com.bisel.nucleo.Diario
import com.bisel.nucleo.Direccion
import com.bisel.nucleo.Candidato
import com.bisel.nucleo.Elegir
import com.bisel.nucleo.FalloRed
import com.bisel.nucleo.Ganas
import com.bisel.nucleo.Gustos
import com.bisel.nucleo.Propuesta
import com.bisel.nucleo.Rato
import com.bisel.nucleo.Romm
import com.bisel.nucleo.Emulador
import com.bisel.nucleo.Emuladores
import com.bisel.nucleo.Escaner
import com.bisel.nucleo.CAPTURA
import com.bisel.nucleo.EstadoEquipo
import com.bisel.nucleo.Equipos
import com.bisel.nucleo.JuegosPc
import com.bisel.nucleo.Hallazgo
import com.bisel.nucleo.Instalado
import com.bisel.nucleo.Idioma
import com.bisel.nucleo.Juego
import com.bisel.nucleo.Origen
import com.bisel.nucleo.Rgb
import com.bisel.nucleo.Tecleo
import com.bisel.nucleo.Turnos
import com.bisel.nucleo.Zona
import com.bisel.nucleo.menores
import com.bisel.nucleo.porTitulo
import com.bisel.samba.Samba
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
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

enum class Pestana(val nombre: String) { JUGANDO("Jugando"), JUEGOS("Juegos"), PC("PC"), STREAMING("Streaming"), PS5("PS5"), APPS("Apps"), BUSCAR("Buscar"), AJUSTES("Ajustes") }

/** Elegir un archivo o una carpeta con el explorador de Bisel. */
class Exploracion(val titulo: String, val explicacion: String, /** Vacío: se elige una carpeta. */ val extensiones: Set<String>, val alElegir: (File) -> Unit)

sealed interface Vista {
    data object Inicio : Vista
    data class Carpeta(val categoria: String) : Vista
    data class Ficha(val juego: String) : Vista
    data class Logros(val juego: String) : Vista

    /** Elegir las imágenes de un juego o de una consola. */
    data class Imagenes(val id: String, val deConsola: Boolean, val arte: Arte) : Vista
    /** El lector de manuales y guías. Lo que se lee está en [Estado.leyendo]. */
    data class Leer(val juego: String) : Vista
    /** Todo lo que se sabe de un juego, con su descripción entera. */
    data class Info(val juego: String) : Vista
    data object Pc : Vista
    /** Juegos que corren en otro PC. */
    data object Streaming : Vista
    data object Ps5 : Vista
    data object Apps : Vista
    data object Buscar : Vista
    data object Escribir : Vista

    /** Una lista de opciones. Todas las páginas de ajustes y los menús son de este tipo. */
    data class Lista(val id: String, val dato: String = "") : Vista
    data class Asistente(val paso: Int) : Vista
}

/** PC, Streaming y PS5 se ven igual: sus juegos, sus aparatos y sus apps. */
val Vista.deAparatos: Boolean get() = this == Vista.Pc || this == Vista.Streaming || this == Vista.Ps5

/** Una consola con juegos, o una agrupación como Favoritos. */
data class Categoria(val id: String, val nombre: String, val corto: String, val juegos: List<Juego>)

/** Un renglón de una lista. Izquierda y derecha cambian el valor; aceptar pasa al siguiente o abre. */
class Renglon(
    val titulo: String, val valor: String = "", val explicacion: String = "", val imagen: Any? = null, val principal: Boolean = false, /** Se dibuja con su carátula. */ val juego: Juego? = null,
    val cambiar: ((Int) -> Unit)? = null, val abrir: (() -> Unit)? = null,
    /** Al mantener pulsado sigue cambiando. Solo para cantidades: lo demás cambia una vez por pulsación. */
    val repite: Boolean = false,
    /** Izquierda y derecha mueven el renglón de sitio, en vez de cambiar su valor. */
    val mueve: Boolean = false,
    /** Lo que dice la ayuda del botón A. */
    val verbo: String? = null,
    /** La página que abre, para enseñarla antes de entrar. */
    val pagina: String? = null,
    /** Lo identifica aunque cambie de sitio. */
    val id: String = titulo,
    /** De 0 a 1: cuánto lleva lo que está en marcha. Se dibuja como una barra. */
    val parte: Float? = null
) {
    enum class Tipo { INFORMA, INTERRUPTOR, ELIGE, ENTRA, HACE }

    /** Con él empieza un grupo que se llama así. */
    var grupo: String? = null
    var icono: Icono? = null
    /** Lo que hace se pinta en el color de acento. En listas de cosas para elegir, no. */
    var tinta = false
    /** Que diga "No" no significa que solo haya dos posibilidades. */
    var varias = false
    /** Quita o borra algo. */
    var grave = false
    /** Lleva a otra pantalla, aunque no sea una página de opciones. */
    var entra = false

    val tipo: Tipo get() = when {
        abrir == null && cambiar == null -> Tipo.INFORMA
        cambiar != null && !varias && valor in DOS -> Tipo.INTERRUPTOR
        cambiar != null && !mueve -> Tipo.ELIGE
        entra || pagina != null || abrir is Paginas.Entrar -> Tipo.ENTRA
        else -> Tipo.HACE
    }

    private companion object { val DOS = setOf("Sí", "No", "Visible", "Oculta") }
}

/** Algo que Bisel está haciendo por detrás. [parte] nula: no se sabe cuánto falta. */
class Actividad(val cosa: Cosa, val titulo: String, val detalle: String, val parte: Float?)

/** Pregunta que hay que responder antes de seguir. Empieza elegida la opción que no estropea nada. */
/** Pasos que hay que dar en otra app. Se quedan en la pantalla libre mientras se dan. */
class Guia(val titulo: String, val pasos: List<String>)

class Dialogo(val titulo: String, val texto: String, val opciones: List<Pair<String, () -> Unit>>, /** La que sale elegida. Lo que borra o sustituye algo empieza siempre en la primera, que no hace nada. */ val empieza: Int = 0)

class Aviso(val texto: String, val error: Boolean, val cuando: Long = System.currentTimeMillis())

/** Lo que suena o vibra. */
enum class Toque { MOVER, SECCION, TOPE, ACEPTAR, VOLVER, ERROR }

/** Un empujón contra el final de la lista: el contenido cede un poco y vuelve. */
class Golpe(val hacia: Direccion)

/** Hacia dónde se ha movido lo elegido y si el botón sigue pulsado. Solo se mira al empezar un movimiento: no redibuja nada. */
class Rumbo {
    /** 1 adelante, -1 atrás. */
    var lado = 1
    var corre = false
}

/**
 * Un campo que se está rellenando. Lo escrito vive solo aquí: no pasa por la búsqueda, y al salir se tira junto con lo
 * que se iba a hacer con ello.
 */
class Escritura(val titulo: String, val explicacion: String, val secreto: Boolean, /** Quita los espacios de los lados. En una contraseña también cuentan. */ private val recorta: Boolean, valor: String, alTerminar: (String) -> Unit) {
    var texto by mutableStateOf(valor)
        private set
    private var alTerminar: ((String) -> Unit)? = alTerminar

    /** Falso si no cabe: medio valor sería otro valor. */
    fun anadir(t: String): Boolean { texto = Tecleo.anadir(texto, t, Tecleo.CAMPO) ?: return false; return true }
    fun borrar() { texto = Tecleo.borrar(texto) }

    /** Lo que llega entero desde el móvil. */
    fun poner(t: String): Boolean { texto = Tecleo.anadir("", t, Tecleo.CAMPO) ?: return false; return true }

    /** Lo que hay que hacer con lo escrito. Se entrega una sola vez, y después aquí ya no queda nada. */
    fun entregar(): (() -> Unit)? {
        val f = alTerminar ?: return null
        val valor = if (recorta) texto.trim() else texto
        cerrar()
        return { f(valor) }
    }

    fun cerrar() { alTerminar = null; texto = "" }
}

/** El juego que está abierto ahora. */
data class Sesion(val juego: Juego, val pantalla: Int, val inicio: Long, val paquete: String)

/** Lo que enseña la página Partida de un juego. Se averigua aparte porque lee el disco y pregunta al servidor. */
data class InfoPartida(val juego: String, val cargando: Boolean = true, val impedimento: String? = null, val remota: String = "", val copias: List<Copias.Copia> = emptyList())

/**
 * Estado único del launcher. Las dos pantallas leen de aquí y las dos mandan aquí sus teclas, así que
 * da igual cuál tenga el foco.
 */
class Estado(
    val sistema: Sistema, private val almacen: Almacen, val secretos: Secretos, val catalogo: List<Emulador>, private val otrasApps: Map<String, Origen>,
    val biblioteca: Biblioteca, val sincronia: Sincronia, val actualizador: Actualizador, private val ambito: CoroutineScope
) {
    private var avisoPendiente: Job? = null

    private val repositorio = RepositorioAjustes(almacen)
    /** Se cambian con [cambiar] y de ninguna otra forma. */
    val ajustes: Ajustes get() = repositorio.valor
    var vista by mutableStateOf<Vista>(if (ajustes.asistenteHecho) Vista.Inicio else Vista.Asistente(0))
        private set
    var cursor by mutableStateOf(Cursor())
        private set
    var ficha by mutableStateOf(0)
        private set
    private var locales by mutableStateOf<List<Juego>>(emptyList())
    private var cargando by mutableStateOf(true)
    /** Lo de la vez anterior se lee aparte, para no retrasar la primera imagen. Si algo depende de los juegos, lo espera. */
    private val carga = ambito.launch { try { locales = biblioteca.cargar() } finally { cargando = false }; recolocar() }
    var apps by mutableStateOf<List<AppInstalada>>(emptyList())
        private set
    private val escaneo = Escaneo(
        ambito,
        raices = {
            carga.join()
            withContext(Dispatchers.IO) { descargas.limpiar() }
            ajustes.raices.let { r -> sinCarpetas = r.isNotEmpty() && withContext(Dispatchers.IO) { r.none { File(it).isDirectory } } }
            ajustes.raices.ifEmpty { withContext(Dispatchers.IO) { sistema.raicesProbables().map { it.absolutePath } } }
        },
        antes = { locales }, guardar = biblioteca::guardarJuegos,
        publicar = { raices, juegos ->
            val remotos = porId.values.filter { it.remoto != null }
            locales = juegos
            seguirSiendo(remotos)
            if (ajustes.raices.isEmpty() && raices.isNotEmpty()) cambiar { copy(raices = raices) }
            seguirBajados()
            recolocar()
        },
        despues = {
            biblioteca.separarCapturas(locales + deAndroid)
            if (ajustes.caratulasSolas && ajustes.asistenteHecho) completarImagenes()
        }
    )
    /** Hay carpetas elegidas y no se ve ninguna: la tarjeta está fuera. */
    private var sinCarpetas by mutableStateOf(false)

    /** Todavía no se sabe qué juegos hay. */
    val buscando: Boolean get() = cargando || escaneo.buscando
    var acceso by mutableStateOf(false)
        private set
    var segunda by mutableStateOf<Int?>(null)
        private set
    var sesion by mutableStateOf<Sesion?>(null)
        private set
    /** Se juega en una pantalla y Bisel se ve en la otra. */
    val acompana: Boolean get() = sesion != null && doble
    var aviso by mutableStateOf<Aviso?>(null)
        private set
    /** Los últimos, para el menú rápido. */
    var avisos by mutableStateOf<List<Aviso>>(emptyList())
        private set
    /** Bisel es la pantalla de inicio de la consola. */
    var esInicio by mutableStateOf(sistema.esInicio())
        private set
    /** Se está viendo el vídeo de bienvenida. */
    var video by mutableStateOf(false)

    /** Android ha arrancado con Bisel como inicio: el vídeo se ve una vez por encendido. */
    init { gustos() }

    fun alEncender() {
        val n = sistema.encendidos()
        if (almacen.marcas.arranque == n || SystemClock.elapsedRealtime() > 5 * 60_000L) return
        almacen.marcas.arranque = n
        if (ajustes.bienvenida != Bienvenida.NO) video = true
    }

    /** Sonido y vibración de cada cosa. Los pone la aplicación. */
    var alTocar: ((Toque) -> Unit)? = null

    private fun sonar(t: Toque) { alTocar?.invoke(t) }

    /** Cuántas veces se ha pulsado A sobre algo que responde. Lo elegido se hunde un poco con cada una. */
    var pulsacion by mutableStateOf(0)
        private set

    /** El último empujón contra un tope. */
    var golpe by mutableStateOf<Golpe?>(null)
        private set

    lateinit var descargas: Descargas
    lateinit var medidor: Medidor

    init { almacen.alFallar = { ambito.launch { avisar("No se han podido guardar los ajustes. Mira si queda sitio en la consola.", true) } } }
    init { if (almacen.perdidos) sincronia.olvidarAcuerdo() }

    private val pila = ArrayDeque<Vista>()

    /** Por dónde se llegó a cada vista. Se guarda aparte porque la pila cambia antes de que la vista anterior deje de verse. */
    private val caminos = HashMap<Vista, List<Vista>>()

    fun detras(v: Vista): List<Vista> = caminos[v] ?: emptyList()

    /** Lo que se abre con Y sobre un juego, una consola o una app: un panel a un lado, sin quitar de la vista de qué trata. */
    fun enHoja(v: Vista): Boolean = v is Vista.Lista && v.id in HOJAS && !enAsistente

    /** Lo que se ve detrás de una hoja. */
    fun baseDe(v: Vista): Vista = if (!enHoja(v)) v else detras(v).lastOrNull { !enHoja(it) } ?: Vista.Inicio

    /** La ruta hasta una página, con nombres. */
    fun camino(v: Vista): List<String> {
        val antes = detras(v).filter { if (enHoja(v)) enHoja(it) else Paginas.seccionDe(it) != null || it == AJUSTES }
        val raiz = if (enHoja(v)) "Opciones" else "Ajustes"
        // Se puede llegar de golpe, por ejemplo a instalar lo que le falta a un juego: la ruta dice igual dónde está.
        val seccion = if (enHoja(v) || antes.any { it != AJUSTES }) null else Paginas.seccionDe(v)?.let { Paginas.rotulo(this, Vista.Lista(it)).first }
        val nombres = antes.filter { it != AJUSTES }.map { if (enHoja(it) && it == antes.first()) raiz else Paginas.rotulo(this, it).first }
        val suyo = if (v == AJUSTES) emptyList() else if (enHoja(v) && antes.isEmpty()) emptyList() else listOf(Paginas.rotulo(this, v).let { (t, x) -> if (enHoja(v)) Paginas.nombreEnHoja(v) ?: t else t })
        return ((if (enHoja(v) && antes.isNotEmpty()) emptyList() else listOf(raiz)) + listOfNotNull(seccion) + nombres + suyo).distinct()
    }

    /** Dónde estaba el cursor en las últimas vistas: mientras una se va, tiene que seguir viéndose igual. */
    private val ultimos = LinkedHashMap<Vista, Cursor>()

    /** En qué zona se estaba en una vista y qué había elegido en cada zona. Se guarda qué era, no en qué puesto: las listas cambian. */
    private class Sitio { var zona = ""; val elegidos = HashMap<String, Pair<String, Int>>() }

    private val recuerdos = HashMap<Any, Sitio>()

    private fun clave(v: Vista): Any = if (v is Vista.Imagenes) "imagenes" + v.id else v

    private fun sitio(v: Vista) = recuerdos.getOrPut(clave(v)) { Sitio() }

    private fun idDe(zona: String, i: Int, v: Vista): String = when (zona) {
        Z_RECIENTES -> filaReciente.getOrNull(i)?.id
        Z_FAVORITOS -> filaFavoritos.getOrNull(i)?.id
        Z_EMPEZAR -> filaEmpezar.getOrNull(i)?.id
        Z_MAS_JUGADOS -> filaMas.getOrNull(i)?.id
        Z_JUEGOS -> listaJuegos(v).getOrNull(i)?.id
        Z_PC -> juegosDe(v).getOrNull(i)?.id
        Z_EQUIPOS -> fichasDe(v).getOrNull(i)?.id
        Z_ENCONTRADOS -> encontrados.getOrNull(i)?.id
        Z_CONSOLAS, Z_FICHAS -> carpetas.getOrNull(i)?.id
        Z_APPS -> appsDe(v).getOrNull(i)?.paquete
        Z_RENGLONES -> renglones(v).getOrNull(i)?.id
        Z_ACCIONES, Z_MAS -> juegoDe(v)?.let { j -> accionesFicha(j).getOrNull(if (zona == Z_MAS) i + 1 else i)?.clave }
        else -> null
    } ?: i.toString()

    /** Dónde está ahora lo que se había elegido en esa zona. Nulo si nunca se estuvo en ella. */
    private fun puesto(z: Zona, v: Vista): Int? {
        val (id, i) = sitio(v).elegidos[z.nombre] ?: return null
        if (i < z.total && idDe(z.nombre, i, v) == id) return i
        // La lista se filtra una sola vez: con mil juegos, hacerlo por cada uno se nota.
        if (z.nombre == Z_JUEGOS) return listaJuegos(v).indexOfFirst { it.id == id }.takeIf { it in 0 until z.total } ?: i.coerceIn(0, (z.total - 1).coerceAtLeast(0))
        return (0 until z.total).firstOrNull { idDe(z.nombre, it, v) == id } ?: if (v is Vista.Ficha) 0 else i.coerceIn(0, (z.total - 1).coerceAtLeast(0))
    }

    private fun recordar() {
        val (zona, i) = zonaActual() ?: return
        sitio(vista).let { s -> s.zona = zona; s.elegidos[zona] = idDe(zona, i, vista) to i }
    }

    val rumbo = Rumbo()

    private fun poner(c: Cursor) {
        val n = if (c.zona != cursor.zona) c.zona - cursor.zona else c.indice - cursor.indice
        if (n != 0) rumbo.lado = if (n > 0) 1 else -1
        cursor = c
        recordar()
    }

    /** El cursor que corresponde a una vista según lo que se recuerda de ella. */
    private fun recordado(v: Vista): Cursor {
        val s = recuerdos[clave(v)] ?: return Cursor()
        val z = zonas(v)
        val n = z.indexOfFirst { it.nombre == s.zona && it.total > 0 }
        return if (n < 0) Cursor().ajustar(z) else Cursor(n, puesto(z[n], v) ?: 0)
    }

    /** Las listas han cambiado: el cursor sigue sobre lo mismo, esté donde esté ahora. */
    fun recolocar() {
        if (clave(vista) !in recuerdos || vista == Vista.Escribir) return
        if (vista == Vista.Inicio && ajustes.tema == Tema.VITRINA) fichaRecordada()
        cursor = recordado(vista)
    }

    private fun fichaRecordada() { zonas(Vista.Inicio).firstOrNull { it.nombre == Z_FICHAS }?.let { z -> puesto(z, Vista.Inicio)?.let { ficha = it } } }

    /** Hacia dónde va el último cambio de vista: 1 adelante, -1 atrás. */
    var sentido = 1
        private set
    /** El cambio es entre vistas del mismo nivel, como dos pestañas. */
    var lateral = false
        private set

    private fun cambiarVista(v: Vista, c: Cursor?, direccion: Int, deLado: Boolean = false) {
        if (vista is Vista.Leer) guardarLectura()
        ultimos.remove(vista)
        ultimos[vista] = cursor
        while (ultimos.size > 12) ultimos.remove(ultimos.keys.first())
        sentido = direccion
        lateral = deLado
        rumbo.lado = direccion
        rumbo.corre = false
        caminos[v] = pila.toList()
        vista = v
        if (v == Vista.Inicio && ajustes.tema == Tema.VITRINA) fichaRecordada()
        cursor = c ?: recordado(v)
        recordar()
        if (v != Vista.Escribir) cerrarEscritura()
        if (v != APROBAR) { aprobacion?.cancel(); aprobacion = null; emparejando = null }
    }

    private fun cursorDe(v: Vista): Cursor = if (v == vista) cursor else ultimos[v] ?: recuerdos[clave(v)]?.let { recordado(v) } ?: Cursor()

    /** Vuelve a los juegos de una sección, para que en la muestra se vea lo que se está cambiando. */
    fun aSusJuegos(v: Vista) { val c = Cursor(zonas(v).indexOfFirst { it.nombre == Z_PC }.coerceAtLeast(0)); recuerdos.remove(clave(v)); ultimos[v] = c }

    /** Se está configurando Bisel por primera vez, aunque se haya entrado en otra página desde ahí. */
    val enAsistente: Boolean get() = vista is Vista.Asistente || pila.firstOrNull() is Vista.Asistente

    /** Ajustes con una pantalla: las secciones a la izquierda y la que se está viendo, a la derecha. */
    fun enDosPaneles(v: Vista): Boolean = (!doble || sesion == null) && !enAsistente && (v == AJUSTES || Paginas.seccionDe(v) != null)

    /** Con dos pantallas, los ajustes van en la grande y la pequeña enseña cómo queda. */
    val ajustesArriba: Boolean get() = doble && enDosPaneles(vista)

    val doble: Boolean get() = segunda != null && ajustes.dosPantallas

    // Biblioteca

    /** De los ajustes, lo que decide qué juegos hay en cada lista y en qué orden. */
    private data class Criba(
        val favoritos: Set<String>, val ocultos: Set<String>, val historial: Map<String, Registro>, val titulos: Map<String, String>, val ordenJuegos: OrdenJuegos, val ordenCategorias: List<String>,
        val rommSinDescargar: Boolean, val juegosAndroid: Map<String, Boolean>, val juegosPs5: List<JuegoPs5>, val ocultas: Set<String>, val filasInicio: Set<FilaInicio>
    )

    /** Aparte, para que subir el volumen o cambiar un color no vuelva a ordenar la biblioteca entera: con miles de juegos se nota en cada pulsación. Quien recorre una lista la lee una vez, fuera del bucle. */
    private val criba by repositorio.mirar { Criba(favoritos, ocultos, historial, titulos, ordenJuegos, ordenCategorias, rommSinDescargar, juegosAndroid, juegosPs5, ocultas, filasInicio) }
    private val formato by repositorio.mirar { tema }
    private val appsOcultas by repositorio.mirar { appsOcultas }
    private val pestanasOcultas by repositorio.mirar { pestanasOcultas }
    private val conPanel by repositorio.mirar { panelJuego }
    private val mosca by repositorio.mirar { if (mosca) moscaCosas else emptySet() }

    /** Todo: lo que hay en la consola y, si se quiere, lo de RomM que no está. */
    val juegos by derivado {
        val base = (if (criba.rommSinDescargar) locales + biblioteca.remotos(locales) else locales) + deAndroid + dePs5
        val titulos = criba.titulos
        base.map { j -> titulos[j.id]?.let { j.copy(titulo = it) } ?: j }.also { l -> com.bisel.nucleo.Textos.nombres = l.mapTo(HashSet()) { it.titulo } }
    }

    val cuantosLocales: Int get() = locales.size

    /** Los emuladores y las apps de PC también se declaran como juegos: aquí no cuentan. */
    private val noSonJuegos by derivado {
        apps.filter { a -> catalogo.any { e -> e.paquetes.any { Emuladores.coincide(it, a.paquete) } } || Sistema.paquetesPc.any { Emuladores.coincide(it, a.paquete) } || a.paquete in otrasApps }.mapTo(HashSet()) { it.paquete }
    }

    fun esJuego(a: AppInstalada): Boolean = criba.juegosAndroid[a.paquete] ?: (a.juego && a.paquete !in noSonJuegos)

    private val dePs5 by derivado { criba.juegosPs5.map { Juego("ps5:${it.widget}", it.nombre, "ps5", "widget-${it.widget}") } }

    /** Los juegos instalados en Android, como los de una consola más. */
    private val deAndroid by derivado { apps.filter(::esJuego).map { Juego("${Consolas.ANDROID}:${it.paquete}", it.nombre, Consolas.ANDROID, it.paquete) } }

    /** Lo demás: la sección Apps. */
    val soloApps by derivado { apps.filter { !esJuego(it) && it.paquete !in appsOcultas } }

    fun app(paquete: String): AppInstalada? = apps.firstOrNull { it.paquete == paquete }

    val porId by derivado { juegos.associateBy { it.id } }

    val visibles by derivado { criba.ocultos.let { o -> juegos.filter { it.id !in o } } }

    val recientes by derivado {
        val c = criba
        val todos = porId
        c.historial.entries.filter { e -> todos[e.key]?.let { it.remoto == null && it.id !in c.ocultos } == true }.menores(24) { -it.value.ultima }.mapNotNull { todos[it.key] }
    }

    /** Todas las categorías con contenido, incluidas las ocultas, en el orden elegido. */
    val todas by derivado {
        val porConsola = visibles.groupBy { it.consola }
        val base = buildList {
            if (recientes.isNotEmpty()) add(Categoria(RECIENTES, "Seguir jugando", "Recientes", recientes))
            val fav = criba.favoritos.let { f -> visibles.filter { it.id in f } }
            if (fav.isNotEmpty()) add(Categoria(FAVORITOS, "Favoritos", "Favoritos", ordenar(fav)))
            Consolas.todas.forEach { c -> porConsola[c.id]?.let { add(Categoria(c.id, c.nombre, c.corto, ordenar(it))) } }
        }
        val orden = criba.ordenCategorias
        if (orden.isEmpty()) base else base.withIndex().sortedBy { (i, c) -> orden.indexOf(c.id).let { if (it < 0) 1000 + i else it } }.map { it.value }
    }

    /** En cada consola, primero lo que ya está descargado. */
    private fun ordenar(js: List<Juego>): List<Juego> {
        val titulo = porTitulo()
        val historial = criba.historial
        val c = when (criba.ordenJuegos) {
            OrdenJuegos.TITULO -> titulo
            OrdenJuegos.RECIENTE -> compareByDescending<Juego> { historial[it.id]?.ultima ?: 0L }.then(titulo)
            OrdenJuegos.TIEMPO -> compareByDescending<Juego> { historial[it.id]?.total ?: 0 }.then(titulo)
            OrdenJuegos.ANO -> compareBy<Juego> { biblioteca.datos(it)?.ano ?: 9999 }.then(titulo)
        }
        return js.sortedWith(compareBy<Juego> { it.remoto != null }.then(c))
    }

    val categoriasVisibles by derivado { criba.ocultas.let { o -> todas.filter { it.id !in o } } }

    /** En Escaparate, lo reciente tiene su propia fila y no se repite entre las consolas. */
    val carpetas by derivado { if (formato == Tema.ESCAPARATE) categoriasVisibles.filter { it.id != RECIENTES && !(it.id == FAVORITOS && (enCintas && FilaInicio.FAVORITOS in criba.filasInicio || favoritosArriba)) } else categoriasVisibles }

    val filaReciente by derivado { if (formato == Tema.ESCAPARATE && RECIENTES !in criba.ocultas) recientes else emptyList() }

    /** Con las consolas en cuadrícula solo cabe una fila encima. Si no es la de Seguir jugando, es la de favoritos. */
    val favoritosArriba: Boolean get() = formato == Tema.ESCAPARATE && !enCintas && filaReciente.isEmpty() && filaFavoritos.isNotEmpty()

    val filaFavoritos by derivado { val c = criba; if (FilaInicio.FAVORITOS !in c.filasInicio || FAVORITOS in c.ocultas) emptyList() else ordenar(visibles.filter { it.id in c.favoritos }).take(TOPE_FILA) }

    /** Se guarda porque lo que se calcula con él no se entera solo de que ha pasado la medianoche. */
    var hoy: LocalDate by mutableStateOf(LocalDate.now())
        private set

    /** Las pruebas ponen el suyo. */
    internal var reloj: () -> LocalDate = LocalDate::now

    /** Al volver a Bisel y cuando Android avisa de que cambian la hora o el día. */
    fun mirarDia() { reloj().let { if (it != hoy) { hoy = it; recolocar() } } }

    /** El mismo día salen los mismos; al siguiente, otros. */
    val filaEmpezar by derivado {
        val c = criba
        if (FilaInicio.EMPEZAR !in c.filasInicio) emptyList() else {
            val dia = hoy.toEpochDay()
            visibles.filter { it.remoto == null && it.id !in c.historial && it.consola != Consolas.ANDROID }.menores(TOPE_FILA) { ((it.id.hashCode() * 31L + dia * 7_919L).hashCode() * -1_640_531_527).toLong() }
        }
    }

    val filaMas by derivado { val c = criba; if (FilaInicio.MAS !in c.filasInicio) emptyList() else visibles.filter { (c.historial[it.id]?.total ?: 0) > 0 }.menores(TOPE_FILA) { -(c.historial[it.id]?.total ?: 0).toLong() } }

    /** Qué parte de los juegos de una consola se está viendo. Al entrar en otra, todos. */
    var filtro by mutableStateOf(Filtro.TODOS)
        private set
    private var filtroDe by mutableStateOf("")

    /** La lista que se está filtrando. En la ficha se pregunta por ella varias veces en cada pulsación de L1 o R1. */
    private val filtrada by derivado { val c = criba; filtro.let { f -> todas.firstOrNull { it.id == filtroDe }?.juegos.orEmpty().let { l -> l.filter { pasa(it, f, c) }.ifEmpty { l } } } }

    private fun pasa(j: Juego, f: Filtro, c: Criba) = when (f) {
        Filtro.TODOS -> true
        Filtro.AQUI -> j.remoto == null
        Filtro.RECIENTES -> j.id in c.historial
        Filtro.FAVORITOS -> j.id in c.favoritos
        Filtro.EMPEZAR -> j.id !in c.historial && j.remoto == null
    }

    /** Los filtros que dejarían algo a la vista y no lo dejarían todo, con cuántos juegos. */
    fun filtros(v: Vista): List<Pair<Filtro, Int>> {
        if (v !is Vista.Carpeta || !ajustes.filtros || v.categoria == RECIENTES) return emptyList()
        val todos = todas.firstOrNull { it.id == v.categoria }?.juegos ?: return emptyList()
        val c = criba
        val l = Filtro.entries.filter { it != Filtro.FAVORITOS || v.categoria != FAVORITOS }.map { f -> f to todos.count { pasa(it, f, c) } }.filter { (f, n) -> f == Filtro.TODOS || f == filtroEn(v) || n in 1 until todos.size }
        return if (l.size > 1) l else emptyList()
    }

    private fun filtroEn(v: Vista) = if (v is Vista.Carpeta && v.categoria == filtroDe) filtro else Filtro.TODOS

    /** L2 y R2 dentro de una consola. */
    fun otroFiltro(paso: Int) {
        val l = filtros(vista)
        val n = l.indexOfFirst { it.first == filtroEn(vista) } + paso
        if (n !in l.indices) return tope(if (paso > 0) Direccion.DERECHA else Direccion.IZQUIERDA, false)
        ponerFiltro(l[n].first)
    }

    fun ponerFiltro(f: Filtro) {
        sonar(Toque.SECCION)
        filtroDe = (vista as? Vista.Carpeta)?.categoria ?: return
        filtro = f
        poner(Cursor())
    }

    private fun appsDe(paquetes: List<String>) = apps.filter { a -> paquetes.any { Emuladores.coincide(it, a.paquete) } }.sortedBy { a -> paquetes.indexOfFirst { Emuladores.coincide(it, a.paquete) } }

    val appsPc by derivado { appsDe(Sistema.locales) }
    val appsStreaming by derivado { appsDe(Sistema.streaming) }
    val appsPs5 by derivado { appsDe(Sistema.ps5) }

    private fun porUso(js: List<Juego>) = criba.historial.let { h -> js.sortedWith(compareByDescending<Juego> { h[it.id]?.ultima ?: 0L }.then(porTitulo())) }

    val juegosPc by derivado { porUso(visibles.filter { it.consola == "pc" && !JuegosPc.esStreaming(it.ruta) }) }
    val juegosStreaming by derivado { porUso(visibles.filter { it.consola == "pc" && JuegosPc.esStreaming(it.ruta) }) }
    val juegosPs5 by derivado { porUso(visibles.filter { it.consola == "ps5" }) }

    fun juegosDe(v: Vista) = when (v) { Vista.Streaming -> juegosStreaming; Vista.Ps5 -> juegosPs5; else -> juegosPc }

    fun appsDe(v: Vista) = when (v) { Vista.Pc -> appsPc; Vista.Streaming -> appsStreaming; Vista.Ps5 -> appsPs5; else -> soloApps }

    val pestanas by derivado { Pestana.entries.filter { if (it == Pestana.JUGANDO) acompana && conPanel else it == Pestana.JUEGOS || it == Pestana.AJUSTES || it !in pestanasOcultas } }

    val pestana: Pestana
        get() = if (vista != VISTA_JUEGO && Paginas.seccionDe(vista) != null) Pestana.AJUSTES else when (vista) {
            Vista.Pc -> Pestana.PC
            Vista.Streaming -> Pestana.STREAMING
            Vista.Ps5 -> Pestana.PS5
            Vista.Apps -> Pestana.APPS
            Vista.Buscar -> Pestana.BUSCAR
            VISTA_JUEGO -> Pestana.JUGANDO
            is Vista.Lista, Vista.Escribir, is Vista.Imagenes, is Vista.Leer, is Vista.Info, is Vista.Logros -> when (pila.firstOrNull()) { VISTA_JUEGO -> Pestana.JUGANDO; null, is Vista.Lista -> Pestana.AJUSTES; Vista.Apps -> Pestana.APPS; Vista.Pc -> Pestana.PC; Vista.Streaming -> Pestana.STREAMING; Vista.Ps5 -> Pestana.PS5; else -> Pestana.JUEGOS }
            else -> Pestana.JUEGOS
        }

    fun datos(j: Juego): Datos? = biblioteca.datos(j)

    // Búsqueda y escritura

    /** Lo que se busca. Rellenar un campo no lo toca. */
    var busqueda by mutableStateOf("")
        private set
    var escritura by mutableStateOf<Escritura?>(null)
        private set
    /** Cómo se llama el último campo y para qué es: mientras su vista se va, se sigue leyendo. */
    var campo by mutableStateOf("" to "")
        private set
    var teclado by mutableStateOf(0)
        private set

    val encontrados by derivado { Buscar.filtrar(busqueda, visibles) }

    /** [recorta]: falso en las contraseñas, donde un espacio al final es parte de la clave. */
    fun escribir(titulo: String, explicacion: String, valor: String = "", secreto: Boolean = false, recorta: Boolean = !secreto, alTerminar: (String) -> Unit) {
        cerrarEscritura()
        apilar()
        val e = Escritura(titulo, explicacion, secreto, recorta, valor, alTerminar)
        escritura = e
        campo = titulo to explicacion
        teclado = 0
        cambiarVista(Vista.Escribir, Cursor(0, Teclado.INICIO), 1)
        abrirMovil(e)
    }

    /** Un campo a medias no es un sitio al que se vuelva. */
    private fun apilar() { if (vista != Vista.Escribir) pila.addLast(vista) }

    /** Se sale del campo por donde sea: se tira lo escrito, lo que se iba a hacer con ello y la página del móvil. */
    private fun cerrarEscritura() { cerrarMovil(); escritura?.cerrar(); escritura = null }

    /** Página para escribir desde el móvil. Existe solo mientras se ve el teclado. */
    var movil by mutableStateOf<DesdeMovil?>(null)
        private set

    private fun abrirMovil(e: Escritura) {
        if (!ajustes.escribirMovil) return
        ambito.launch {
            val nuevo = withContext(Dispatchers.IO) {
                // Dos campos seguidos pueden llamarse igual: lo que llega tarde es de ese campo o no es de ninguno.
                runCatching { DesdeMovil(e.titulo, e.explicacion, e.secreto) { t -> ambito.launch(Dispatchers.Main) { if (escritura === e && e.poner(t)) terminarEscritura() } } }.getOrNull()
            }
            if (escritura === e && nuevo?.direccion != null) { cerrarMovil(); movil = nuevo } else nuevo?.cerrar()
        }
    }

    private fun cerrarMovil() { movil?.let { m -> movil = null; ambito.launch(Dispatchers.IO) { m.cerrar() } } }

    // RomM

    /** Código que espera a que lo aprueben en el móvil. */
    var emparejando by mutableStateOf<Romm.Companion.Emparejamiento?>(null)
        private set
    private var aprobacion: Job? = null

    fun aprobarRomm(s: Romm.Companion.Servidor) {
        ir(APROBAR)
        aprobacion = ambito.launch {
            runCatching {
                val m = withContext(Dispatchers.IO) { Romm.aprobarEnMovil(s.url, secretos["aparato"].ifEmpty { "bisel-" + java.util.UUID.randomUUID().also { secretos["aparato"] = "bisel-$it" } }, sistema.modelo, sistema.version) }
                emparejando = m
                Log.i("Bisel", "Código ${m.codigo}")
                while (System.currentTimeMillis() < m.caduca) {
                    delay(m.cada)
                    // Que se caiga la red un momento no es motivo para empezar de nuevo.
                    val c = withContext(Dispatchers.IO) { runCatching { m.respuesta() }.getOrElse { if (it is java.io.IOException && it !is FalloRed) null else throw it } } ?: continue
                    val saludo = withContext(Dispatchers.IO) { guardarRomm(c) }
                    aprobacion = null
                    if (vista == APROBAR) volver()
                    avisar(saludo)
                    rommListo()
                    return@launch
                }
                throw FalloRed("El código ha caducado. Pide otro.")
            }.onFailure { f ->
                if (f is kotlinx.coroutines.CancellationException) throw f
                aprobacion = null
                if (vista == APROBAR) volver()
                sonar(Toque.ERROR)
                preguntar(Dialogo("No se ha podido emparejar", explicar(f), listOf("Cerrar" to {}, "Otro código" to { aprobarRomm(s) }), 1))
            }
        }
    }

    /** Se guarda la clave después de haber leído la biblioteca con ella. El nombre es opcional: hay claves sin ese permiso. */
    fun guardarRomm(c: com.bisel.nucleo.CuentaRomm, usuario: String? = null): String {
        val nombre = usuario ?: runCatching { Romm(c).usuario() }.getOrDefault("")
        secretos["romm.url"] = c.url
        secretos["romm.usuario"] = nombre
        secretos["romm.acceso"] = c.acceso
        return if (nombre.isEmpty()) "RomM conectado" else "Hola, $nombre"
    }

    fun rommListo() { traerRomm() }

    fun teclear(t: String) {
        val e = escritura
        if (e != null) { if (!e.anadir(t)) noCabe("No cabe entero, así que no se ha escrito nada"); return }
        val todo = busqueda + Tecleo.limpio(t)
        busqueda = Tecleo.principio(todo, Tecleo.BUSQUEDA)
        if (busqueda.length < todo.length) noCabe("La búsqueda no admite más letras")
    }
    private fun noCabe(aviso: String) { sonar(Toque.TOPE); avisar(aviso) }
    fun borrar() { escritura?.borrar() ?: run { busqueda = Tecleo.borrar(busqueda) } }

    private fun pulsar(i: Int) {
        when (val t = Teclado.tecla(teclado, i)) {
            Teclado.MAYUSCULAS -> teclado = if (teclado == 1) 0 else 1
            Teclado.SIGNOS -> teclado = if (teclado == 2) 0 else 2
            Teclado.ESPACIO -> teclear(" ")
            Teclado.BORRAR -> borrar()
            Teclado.PEGAR -> sistema.portapapeles()?.let { teclear(if (escritura != null) it else it.trim()) } ?: avisar("No hay nada copiado")
            Teclado.HECHO -> terminarEscritura()
            else -> { teclear(t); if (teclado == 1) teclado = 0 }
        }
    }

    /** El juego sigue abierto en su emulador, o lo estaba la última vez que Bisel lo vio. */
    fun seguir(j: Juego): Boolean = j.remoto == null && emulador(j)?.let { abiertos[it.paquete] == j.id } == true

    fun terminarEscritura() {
        if (vista == Vista.Buscar) { if (encontrados.isNotEmpty()) poner(Cursor(0, 0)) else sonar(Toque.TOPE); return }
        // Se recoge antes de volver, que lo cierra. Lo que se haga con ello puede abrir otro campo, y ese ya no se toca.
        val hacer = escritura?.takeIf { vista == Vista.Escribir }?.entregar() ?: return
        volver()
        hacer()
    }

    // Lo que se ve

    fun listaJuegos(v: Vista = vista): List<Juego> = when (v) {
        is Vista.Carpeta -> if (filtroEn(v) != Filtro.TODOS) filtrada else todas.firstOrNull { it.id == v.categoria }?.juegos ?: emptyList()
        Vista.Inicio -> if (ajustes.tema == Tema.VITRINA) carpetas.getOrNull(ficha.coerceAtMost(carpetas.lastIndex))?.juegos ?: emptyList() else emptyList()
        else -> emptyList()
    }

    fun juegoDe(v: Vista): Juego? = when (v) {
        is Vista.Ficha -> porId[v.juego]
        is Vista.Logros -> porId[v.juego]
        is Vista.Imagenes -> if (v.deConsola) null else porId[v.id] ?: app(v.id.substringAfter(':'))?.let(::comoJuego) ?: ajustes.equipos.firstOrNull { it.clave.isNotEmpty() && v.id.endsWith(":" + it.clave) }?.let(::comoJuego)
        is Vista.Leer -> porId[v.juego]
        is Vista.Info -> porId[v.juego]
        is Vista.Lista -> if (v == PONME) propuesta?.let { porId[it.id] } else porId[v.dato]
        else -> null
    }

    val juegoFicha: Juego? get() = juegoDe(vista)

    /** Imágenes que han ofrecido los sitios para la vista Imágenes, y si alguno falta por responder. */
    private var todosHallazgos by mutableStateOf<List<Hallazgo>>(emptyList())
    val hallazgos by derivado { if (sitio.isEmpty()) todosHallazgos else todosHallazgos.filter { it.fuente.startsWith(sitio) } }
    var buscandoImagenes by mutableStateOf(false)
        private set

    private val propios by derivado { Paginas.renglones(this, vista) }

    fun renglones(v: Vista = vista): List<Renglon> = if (v == vista) propios else Paginas.renglones(this, v)

    fun zonas(v: Vista = vista): List<Zona> = when (v) {
        Vista.Inicio -> when {
            carpetas.isEmpty() && filaReciente.isEmpty() && !favoritosArriba -> emptyList()
            ajustes.tema == Tema.ESCAPARATE -> listOf(fila(Z_RECIENTES, filaReciente.size)) + (if (favoritosArriba) listOf(fila(Z_FAVORITOS, filaFavoritos.size)) else emptyList()) + rejillaConsolas() + if (enCintas) listOf(fila(Z_FAVORITOS, filaFavoritos.size), fila(Z_EMPEZAR, filaEmpezar.size), fila(Z_MAS_JUGADOS, filaMas.size)) else emptyList()
            ajustes.tema == Tema.VITRINA -> listOf(fila(Z_FICHAS, carpetas.size), rejillaJuegos(listaJuegos(v).size, carpetas.getOrNull(ficha)?.id))
            else -> listOf(rejillaConsolas())
        }
        is Vista.Carpeta -> listOf(rejillaJuegos(listaJuegos(v).size, v.categoria))
        is Vista.Ficha -> juegoDe(v)?.let { j ->
            val n = accionesFicha(j).size
            // Con una pantalla, los botones van en fila y el emulador se cambia en Opciones. Con dos hay sitio para todo.
            if (!doble) listOf(Zona(Z_ACCIONES, n, n))
            else listOf(Zona(Z_ACCIONES, 1, 1), Zona(Z_MAS, n - 1, if (n > 5) 3 else (n - 1).coerceAtLeast(1), if (n > 5) 2 else 1), Zona(Z_VALORES, valoresFicha(j).size, 1, valoresFicha(j).size.coerceAtLeast(1)))
        } ?: emptyList()
        is Vista.Logros -> listOf(Zona(Z_LOGROS, biblioteca.progreso[v.juego]?.logros?.size ?: 0, 1, 6))
        is Vista.Imagenes -> {
            val (c, f) = when (v.arte) { Arte.PORTADA -> (if (doble) 4 else 5) to 2; Arte.FONDO -> 3 to (if (doble) 4 else 3); Arte.LOGO -> 4 to 4; Arte.ICONO -> 6 to 4 }
            listOf(Zona(Z_ARTES, Arte.entries.size, Arte.entries.size), Zona(Z_OPCIONES, hallazgos.size, c, f), Zona(Z_PIE, 4, 4))
        }
        Vista.Pc, Vista.Streaming, Vista.Ps5 -> {
            val s = seccionDe(v)
            val n = juegosDe(v).size
            val juegos = if (s.cuadros && n > 0) rejillaSeccion(v, n, s) else fila(Z_PC, n)
            // Sin juegos, lo que sirve para añadirlos se ve siempre.
            val equipos = fila(Z_EQUIPOS, if (s.aparatos || n == 0) fichasDe(v).size else 0)
            (if (s.aparatosAntes) listOf(equipos, juegos) else listOf(juegos, equipos)) + fila(Z_APPS, if (s.apps) appsDe(v).size else 0)
        }
        Vista.Apps -> listOf(rejillaApps(soloApps.size, if (doble) 4 else 3))
        Vista.Buscar -> listOf(fila(Z_ENCONTRADOS, encontrados.size), Zona(Z_TECLAS, Teclado.TOTAL, Teclado.COLUMNAS, Teclado.TOTAL / Teclado.COLUMNAS))
        Vista.Escribir -> listOf(Zona(Z_TECLAS, Teclado.TOTAL, Teclado.COLUMNAS, Teclado.TOTAL / Teclado.COLUMNAS))
        is Vista.Lista -> listOf(Zona(Z_RENGLONES, renglones(v).size, if (v == TEMAS && enDosPaneles(v)) 3 else 1, when {
            v == VISTA_JUEGO -> 5
            v == PONME -> if (doble) 7 else 6
            // En Ajustes, con una pantalla, encima va la muestra y debajo la explicación.
            enDosPaneles(v) -> 6
            else -> 6
        }))
        is Vista.Asistente -> listOf(Zona(Z_RENGLONES, renglones(v).size, 1, 7))
        is Vista.Leer, is Vista.Info -> emptyList()
    }

    private fun fila(nombre: String, total: Int) = Zona(nombre, total, total.coerceAtLeast(1), 1, Desplazamiento.HORIZONTAL)

    /** Las listas están en la pantalla pequeña. Con las pantallas cambiadas hay casi el doble de ancho. */
    val chica: Boolean get() = doble && (sesion?.let { it.pantalla == Display.DEFAULT_DISPLAY } ?: !ajustes.intercambiar)

    private fun rejillaApps(total: Int, filas: Int) = Zona(Z_APPS, total, if (chica) 5 else 8, filas, ajustes.desplazamiento)

    /** El inicio de Escaparate son dos filas que se deslizan, salvo que se hayan fijado filas o columnas. */
    val enCintas by derivadoIgual {
        ajustes.tema == Tema.ESCAPARATE && when (ajustes.consolasEn) {
            Colocacion.FILA -> true
            Colocacion.CUADROS -> false
            // Con dos pantallas, la de abajo es casi cuadrada y las consolas se ven mejor de varias en varias.
            Colocacion.AUTOMATICA -> !doble && ajustes.columnasConsolas == 0 && ajustes.filasConsolas == 0
        }
    }

    /** Las consolas van en cuadrados, y las filas que quepan. */
    val enCuadros: Boolean get() = ajustes.tema == Tema.ESCAPARATE && !enCintas && ajustes.filasConsolas == 0 && (ajustes.columnasConsolas == 0 || ladoCuadro(ajustes.columnasConsolas) <= altoCuadros)

    private fun ladoCuadro(columnas: Int) = (if (chica) 532f else 880f) / columnas

    /** Lo que queda para las consolas debajo de la fila de arriba, si la hay. Con tan pocas columnas que un cuadrado no cabe, se usan casillas altas. */
    private val altoCuadros: Float get() = if (filaReciente.isNotEmpty() || favoritosArriba) (if (chica) 280f else if (doble) 300f else 178f) else (if (chica) 370f else if (doble) 390f else 262f)

    /** Cuánto más cabe con la interfaz encogida, o menos si se ha agrandado. */
    private val holgura: Float get() = 1f / ajustes.medida(!chica)

    /** Lo mismo para los renglones, que además dependen de la letra. */
    private fun renglonesEn(normales: Float) = (normales * holgura * 100 / ajustes.letra.coerceAtLeast(70)).roundToInt().coerceAtLeast(3)

    /** Las columnas y filas automáticas, contando con lo que mide la interfaz. Las listas siguen teniendo una columna. */
    private fun Pair<Int, Int>.alTamano(): Pair<Int, Int> = (if (first == 1) 1 else (first * holgura).roundToInt().coerceIn(2, 14)) to (second * holgura).roundToInt().coerceAtLeast(1)

    /** Las filas que dejan cada casilla con su forma cuando solo se han elegido las columnas. */
    private fun filasPara(columnas: Int, forma: Float): Int {
        // En las listas, hasta dos columnas siguen siendo renglones. A partir de ahí el nombre no cabe y se pasa a casillas.
        if (ajustes.tema == Tema.TIPOGRAFICO || ajustes.tema == Tema.CARTEL && columnas <= 2) return renglonesEn(7f)
        val (ancho, alto) = if (chica) 532 to 400 else if (doble) 880 to 420 else when (ajustes.tema) { Tema.CARTEL -> 372 to 400; Tema.VITRINA -> 572 to 350; Tema.PANORAMICO -> 880 to 262; else -> 880 to 270 }
        val casilla = (ancho * holgura / columnas - 12) / forma + if (ajustes.titulosVisibles || ajustes.tema == Tema.PANORAMICO) 30 else 8
        return (alto * holgura / casilla).roundToInt().coerceIn(1, 10)
    }

    /** Cómo se reparte PC, Streaming o PS5. */
    fun seccionDe(v: Vista): Seccion = ajustes.secciones[pestanaDe(v)?.name] ?: Seccion()

    fun pestanaDe(v: Vista): Pestana? = when (v) { Vista.Pc -> Pestana.PC; Vista.Streaming -> Pestana.STREAMING; Vista.Ps5 -> Pestana.PS5; else -> null }

    fun vistaDe(p: Pestana): Vista = when (p) { Pestana.STREAMING -> Vista.Streaming; Pestana.PS5 -> Vista.Ps5; else -> Vista.Pc }

    private fun rejillaSeccion(v: Vista, total: Int, s: Seccion): Zona {
        val forma = Caratulas.proporcion(ajustes.para(s), if (v == Vista.Ps5) "ps5" else "pc")
        // Debajo asoma siempre la fila siguiente.
        val (ancho, alto) = if (chica) 532f to 250f else if (doble) 880f to 290f else 880f to 138f
        val columnas = s.columnas.siNo((ancho / (alto / (if (doble) 2 else 1) * forma)).roundToInt().coerceIn(2, 10))
        return Zona(Z_PC, total, columnas, s.filas.siNo((alto / (ancho / columnas / forma)).roundToInt().coerceIn(1, 6)), ajustes.desplazamiento)
    }

    private fun rejillaConsolas(): Zona {
        if (enCintas) return fila(Z_CONSOLAS, carpetas.size)
        val (c, f) = when (ajustes.tema) {
            Tema.ESCAPARATE -> if (chica) 4 to 2 else 8 to 1
            Tema.VITRINA -> 1 to 1
            Tema.CARTEL -> 1 to 8
            Tema.PANORAMICO -> if (chica) 3 to 3 else 4 to 2
            Tema.TIPOGRAFICO -> if (chica) 2 to 4 else 1 to 8
        }.alTamano()
        val columnas = ajustes.columnasConsolas.siNo(c)
        if (enCuadros) return Zona(Z_CONSOLAS, carpetas.size, columnas, (altoCuadros / ladoCuadro(columnas)).toInt().coerceAtLeast(1), ajustes.desplazamiento)
        return Zona(Z_CONSOLAS, carpetas.size, columnas, ajustes.filasConsolas.siNo(if (columnas == c) f else filasPara(columnas, if (ajustes.tema == Tema.PANORAMICO) 1.6f else .9f)), ajustes.desplazamiento)
    }

    private fun rejillaJuegos(total: Int, categoria: String?): Zona {
        // Las columnas automáticas dependen de la forma de la carátula: las que llenan bien el alto disponible.
        val forma = Caratulas.proporcion(ajustes, categoria)
        val ancha = forma > 1.2f
        fun caben(ancho: Int, alto: Int) = (ancho / (alto * forma)).roundToInt().coerceIn(2, 10)
        val (c, f) = when (ajustes.tema) {
            Tema.ESCAPARATE -> if (chica) (if (ancha) 3 to 3 else if (forma > .9f) caben(532, 138) to 3 else caben(532, 196) to 2) else if (doble) (if (ancha) 5 to 3 else if (forma > .9f) caben(880, 134) to 3 else caben(880, 190) to 2) else (if (ancha) 5 else caben(880, 124)) to 2
            Tema.VITRINA -> if (ancha) 3 to 3 else caben(if (chica) 532 else 572, 180) to 2
            Tema.CARTEL, Tema.TIPOGRAFICO -> 1 to 8
            Tema.PANORAMICO -> if (chica) 3 to 3 else 4 to 2
        }.alTamano()
        if (ajustes.enLista(categoria) && ajustes.tema != Tema.CARTEL && ajustes.tema != Tema.TIPOGRAFICO) return Zona(Z_JUEGOS, total, 1, renglonesEn(if (doble) 8f else if (ajustes.tema == Tema.PANORAMICO || ajustes.tema == Tema.ESCAPARATE) 5f else 7f), ajustes.desplazamiento)
        val propia = ajustes.rejillaConsola[categoria]
        val columnas = (propia?.getOrNull(0) ?: ajustes.columnasJuegos).siNo(c)
        // Dos o tres juegos en la pantalla pequeña: una sola fila, con las carátulas grandes.
        if (chica && ajustes.tema == Tema.ESCAPARATE && forma <= 1f && total in 1..3 && columnas == c && (propia?.getOrNull(1) ?: ajustes.filasJuegos) <= 0) return Zona(Z_JUEGOS, total, 3, 1, ajustes.desplazamiento)
        return Zona(Z_JUEGOS, total, columnas, (propia?.getOrNull(1) ?: ajustes.filasJuegos).siNo(if (columnas == c) f else filasPara(columnas, if (ajustes.tema == Tema.PANORAMICO) 1.9f else forma)), ajustes.desplazamiento)
    }

    private fun Int.siNo(automatico: Int) = if (this > 0) this else automatico

    fun seleccion(zona: String, v: Vista = vista): Int {
        val z = zonas(v)
        val c = cursorDe(v).ajustar(z)
        return if (z.getOrNull(c.zona)?.nombre == zona) c.indice else -1
    }

    fun zonaDe(v: Vista): Pair<String, Int>? = zonaActual(v)

    /** Por dónde va una zona aunque ahora no se esté en ella. */
    fun lugarEn(zona: String, v: Vista): Int = seleccion(zona, v).let { if (it >= 0) it else zonas(v).firstOrNull { z -> z.nombre == zona }?.let { z -> puesto(z, v) } ?: 0 }

    private fun zonaActual(v: Vista = vista): Pair<String, Int>? {
        val z = zonas(v)
        val c = cursorDe(v).ajustar(z)
        return z.getOrNull(c.zona)?.takeIf { it.total > 0 }?.let { it.nombre to c.indice }
    }

    /** Lo que debe enseñar la pantalla de arriba. */
    fun categoriaDestacada(v: Vista = vista): Categoria? = zonaActual(v)?.takeIf { it.first == Z_CONSOLAS || it.first == Z_FICHAS }?.let { carpetas.getOrNull(it.second) }

    fun juegoDestacado(v: Vista = vista): Juego? {
        if (v !is Vista.Lista || v == PONME) juegoDe(v)?.let { return it }
        val (zona, i) = zonaActual(v) ?: return null
        return when (zona) {
            Z_RECIENTES -> filaReciente.getOrNull(i)
            Z_FAVORITOS -> filaFavoritos.getOrNull(i)
            Z_EMPEZAR -> filaEmpezar.getOrNull(i)
            Z_MAS_JUGADOS -> filaMas.getOrNull(i)
            Z_JUEGOS -> listaJuegos(v).getOrNull(i)
            Z_FICHAS -> listaJuegos(v).firstOrNull()
            Z_PC -> juegosDe(v).getOrNull(i)
            Z_ENCONTRADOS -> encontrados.getOrNull(i)
            Z_CONSOLAS -> carpetas.getOrNull(i)?.juegos?.let { js -> js.maxByOrNull { ajustes.historial[it.id]?.ultima ?: 0 } }
            else -> null
        }
    }

    /** A los que se puede pasar desde aquí con una pulsación. Su arte se deja listo antes de llegar. */
    fun alLado(v: Vista): List<Juego> {
        val yo = juegoDestacado(v)?.id
        fun cerca(l: List<Juego>, i: Int, salto: Int = 1) = listOf(1, -1, salto, -salto).mapNotNull { l.getOrNull(i + it) }.distinctBy { it.id }.filter { it.id != yo }
        if (v is Vista.Ficha) return vecinos().let { l -> cerca(l, l.indexOfFirst { it.id == yo }) }
        val (zona, i) = zonaActual(v) ?: return emptyList()
        return when (zona) {
            Z_RECIENTES -> cerca(filaReciente, i)
            Z_FAVORITOS -> cerca(filaFavoritos, i)
            Z_EMPEZAR -> cerca(filaEmpezar, i)
            Z_MAS_JUGADOS -> cerca(filaMas, i)
            Z_JUEGOS -> cerca(listaJuegos(v), i, zonas(v).firstOrNull { it.nombre == zona }?.columnas ?: 1)
            Z_PC -> cerca(juegosDe(v), i)
            // Desde una consola se entra en ella: el juego que se verá primero.
            Z_CONSOLAS -> listOfNotNull(carpetas.getOrNull(i)?.let { juegoDestacado(Vista.Carpeta(it.id)) })
            else -> emptyList()
        }
    }

    // Emuladores

    fun emuladores(juego: Juego): List<Instalado> = Emuladores.disponibles(catalogo, juego, apps.map { it.paquete })

    fun emuladores(consola: String): List<Instalado> = Emuladores.disponibles(catalogo, consola, apps.map { it.paquete })

    /** Los juegos a distancia tienen su propio emulador habitual, aparte del de los de PC. */
    private fun claveEmulador(j: Juego) = if (JuegosPc.esStreaming(j.ruta)) STREAMING else j.consola

    /** Lo que exporta DroidDeck lleva sus propios números: se abre con quien lo escribió, salvo que se diga otra cosa. */
    private fun dueno(j: Juego): Instalado? = if (j.consola != "pc") null else j.ruta.lowercase().split('/').let { r -> emuladores(j).firstOrNull { it.emulador.id in r } }

    fun emulador(juego: Juego): Instalado? {
        val lista = emuladores(juego)
        return lista.firstOrNull { it.paquete == ajustes.emuladorJuego[juego.id] } ?: dueno(juego) ?: lista.firstOrNull { it.paquete == ajustes.emuladorConsola[claveEmulador(juego)] } ?: lista.firstOrNull()
    }

    fun nombre(i: Instalado): String = apps.firstOrNull { it.paquete == i.paquete }?.nombre ?: i.emulador.nombre

    fun destino(juego: Juego): Destino = ajustes.destinoJuego[juego.id] ?: Destino.AUTOMATICO

    // Órdenes del mando y de los toques

    /** [repetida]: el botón sigue pulsado desde el paso anterior. */
    fun mover(d: Direccion, repetida: Boolean = false) {
        rumbo.corre = repetida
        dialogo?.let { x ->
            val n = (eleccion + if (d == Direccion.DERECHA || d == Direccion.ABAJO) 1 else -1).coerceIn(x.opciones.indices)
            if (n != eleccion) { eleccion = n; sonar(Toque.MOVER) } else if (!repetida) sonar(Toque.TOPE)
            return
        }
        if (rapido) return moverRapido(d, repetida)
        if (vista is Vista.Leer) { if (leyendo?.mover(d) == true) sonar(Toque.MOVER) else tope(d, repetida); return }
        if (vista is Vista.Info) { if (texto(d, .3f)) sonar(Toque.MOVER) else tope(d, repetida); return }
        val z = zonas()
        val antes = cursor.ajustar(z)
        if (z.getOrNull(antes.zona)?.nombre == Z_RENGLONES && z[antes.zona].columnas == 1 && (d == Direccion.IZQUIERDA || d == Direccion.DERECHA)) {
            val r = renglones().getOrNull(antes.indice)
            val c = r?.cambiar
            if (c != null) { if (!repetida || r.repite) { c(if (d == Direccion.DERECHA) 1 else -1); sonar(Toque.MOVER) }; return }
            // En Ajustes, con las secciones a la vista, la derecha entra en la que está elegida.
            if (d == Direccion.DERECHA && enDosPaneles(vista) && r?.tipo == Renglon.Tipo.ENTRA && r.abrir != null) { if (!repetida) { sonar(Toque.ACEPTAR); r.abrir.invoke() }; return }
            // Y la izquierda vuelve a la columna de la que se viene.
            if (d == Direccion.IZQUIERDA && enDosPaneles(vista) && vista != AJUSTES && pila.isNotEmpty()) { if (!repetida) volver(); return }
            return tope(d, repetida)
        }
        if (z.getOrNull(antes.zona)?.nombre == Z_VALORES && (d == Direccion.IZQUIERDA || d == Direccion.DERECHA)) {
            if (!repetida) { juegoFicha?.let { valoresFicha(it).getOrNull(antes.indice) }?.cambiar?.invoke(if (d == Direccion.DERECHA) 1 else -1); sonar(Toque.MOVER) }
            return
        }
        var ahora = antes.mover(d, z)
        if (ahora == antes && vista == TEMAS && d == Direccion.IZQUIERDA && pila.isNotEmpty()) { if (!repetida) volver(); return }
        if (ahora == antes) return tope(d, repetida)
        if (ahora.zona != antes.zona) {
            // Al volver a una zona se sigue donde se dejó. En Vitrina, siempre en la consola que se está viendo.
            val nueva = z[ahora.zona]
            ahora = if (nueva.nombre == Z_FICHAS) ahora.copy(indice = ficha.coerceIn(0, nueva.total - 1)) else puesto(nueva, vista)?.let { ahora.copy(indice = it) } ?: ahora
        }
        poner(ahora)
        sonar(Toque.MOVER)
        alSeleccionar()
    }

    /** Por dónde va el texto de la página de datos. Lo que mide lo dice quien lo dibuja. */
    var altoInfo by mutableStateOf(0)
        private set
    var topeInfo = 0
    var hojaInfo = 0

    private fun texto(d: Direccion, cuanto: Float): Boolean {
        if (d == Direccion.IZQUIERDA || d == Direccion.DERECHA) return false
        val n = (altoInfo + (hojaInfo * cuanto).toInt() * if (d == Direccion.ABAJO) 1 else -1).coerceIn(0, topeInfo)
        return (n != altoInfo).also { altoInfo = n }
    }

    fun verInfo(j: Juego) {
        altoInfo = 0
        ir(Vista.Info(j.id))
        // Si no se sabía nada de él, se busca en este momento.
        if (biblioteca.datos(j)?.resumen == null && ajustes.buscarTexto) biblioteca.completarUno(j, ajustes, false) {} else ambito.launch { biblioteca.refrescar(j) }
    }

    /** Se llama al quedarse sobre un juego. */
    fun pedirHero(j: Juego) { if (acceso && ajustes.caratulasSolas) biblioteca.pedirHero(j, ajustes) }

    /** Busca otra vez todo lo de un juego. */
    fun buscarDatos(j: Juego) { avisar("Buscando ${j.titulo}"); biblioteca.completarUno(j, ajustes, true) { algo -> avisar(if (algo) "${j.titulo}: datos al día" else "Ningún sitio conoce ${j.titulo}. Prueba a cambiarle el título") } }

    private fun tope(d: Direccion, repetida: Boolean) { if (!repetida) { golpe = Golpe(d); sonar(Toque.TOPE) } }

    private fun alSeleccionar() {
        zonaActual()?.let { (zona, i) ->
            if (zona == Z_FICHAS && ficha != i) { ficha = i; recuerdos[Vista.Inicio]?.elegidos?.remove(Z_JUEGOS) }
            // Las clases de imagen cambian solas al pasar por encima, como las consolas de Vitrina.
            (vista as? Vista.Imagenes)?.let { v -> if (zona == Z_ARTES && Arte.entries[i] != v.arte) verImagenes(v.copy(arte = Arte.entries[i])) }
        }
    }

    /** Con el dedo, de una sección de Ajustes a otra. */
    fun irASeccion(i: Int) { raiz(AJUSTES); poner(Cursor(0, i)); aceptar() }

    /** L1 y R1 en el selector de imágenes. */
    fun otraClase(paso: Int) {
        val v = vista as? Vista.Imagenes ?: return
        val n = v.arte.ordinal + paso
        if (n !in Arte.entries.indices) return tope(if (paso > 0) Direccion.DERECHA else Direccion.IZQUIERDA, false)
        sonar(Toque.SECCION)
        poner(Cursor(0, n))
        alSeleccionar()
    }

    /** Stick derecho arriba y abajo: una pantalla entera cada vez. */
    fun saltar(paso: Int, repetida: Boolean = false) {
        if (dialogo != null || rapido) return
        rumbo.corre = repetida
        val hacia = if (paso > 0) Direccion.ABAJO else Direccion.ARRIBA
        if (vista is Vista.Leer) { if (leyendo?.pasar(paso) == true) sonar(Toque.MOVER) else tope(hacia, repetida); return }
        if (vista is Vista.Info) { if (texto(hacia, .85f)) sonar(Toque.MOVER) else tope(hacia, repetida); return }
        val z = zonas()
        val antes = cursor.ajustar(z)
        val aqui = z.getOrNull(antes.zona)?.takeIf { it.total > 0 } ?: return
        val n = (antes.indice + paso * aqui.porPagina).coerceIn(0, aqui.total - 1)
        if (n == antes.indice) return tope(hacia, repetida)
        poner(antes.copy(indice = n))
        sonar(Toque.MOVER)
        alSeleccionar()
    }

    /** Letra a la que se acaba de saltar: se ve en grande un momento. */
    var letra by mutableStateOf<String?>(null)
        private set
    private var quitarLetra: Job? = null

    /** Gatillos y stick derecho a los lados: al primer juego de la letra siguiente o de la anterior. */
    fun saltarLetra(paso: Int, repetida: Boolean = false) {
        if (dialogo != null || rapido) return
        val (zona, i) = zonaActual() ?: return
        if (zona != Z_JUEGOS || ajustes.ordenJuegos != OrdenJuegos.TITULO) return saltar(paso, repetida)
        rumbo.corre = repetida
        val hacia = if (paso > 0) Direccion.DERECHA else Direccion.IZQUIERDA
        val lista = listaJuegos()
        fun inicial(j: Juego) = Escaner.claveOrden(j.titulo).firstOrNull()?.uppercaseChar()?.let { if (it.isLetter()) it.toString() else "#" } ?: "#"
        val actual = inicial(lista[i])
        val n = if (paso > 0) (i + 1..lista.lastIndex).firstOrNull { inicial(lista[it]) != actual } ?: return tope(hacia, repetida) else {
            val fin = (i - 1 downTo 0).firstOrNull { inicial(lista[it]) != inicial(lista[i]) || it == 0 } ?: return tope(hacia, repetida)
            val suya = inicial(lista[fin])
            (fin downTo 0).takeWhile { inicial(lista[it]) == suya }.last()
        }
        poner(cursor.ajustar(zonas()).copy(indice = n))
        sonar(Toque.MOVER)
        letra = inicial(lista[n])
        quitarLetra?.cancel()
        quitarLetra = ambito.launch { delay(700); letra = null }
    }

    fun tocar(zona: String, indice: Int) {
        val z = zonas()
        val n = z.indexOfFirst { it.nombre == zona }
        if (n < 0) return
        val nuevo = Cursor(n, indice)
        val directo = zona !in setOf(Z_RECIENTES, Z_FAVORITOS, Z_EMPEZAR, Z_MAS_JUGADOS, Z_CONSOLAS, Z_JUEGOS, Z_FICHAS, Z_ENCONTRADOS, Z_PC)
        val repetido = cursor.ajustar(z) == nuevo
        rumbo.corre = false
        poner(nuevo)
        alSeleccionar()
        if (directo || repetido) aceptar()
    }

    /** Start puede ser dos cosas aquí: pulsado, el menú; mantenido, jugar. */
    fun conJugar(): Boolean = queMantiene() != null

    /** Lo que se haría al mantener Start, sobre qué juego y desde dónde. Si algo de esto cambia, es otra cosa. */
    data class Sujeto(val vista: Vista, val zona: String, val accion: String, val de: String)

    fun queMantiene(): Sujeto? = if (abriendo != null || dialogo != null || rapido) null else Botones.de(this)[Boton.JUGAR]?.let { Sujeto(vista, zonaActual()?.first.orEmpty(), it.texto, it.de) }

    /** Un botón del mando. Primero lo que esté encima de todo: una pregunta o el menú rápido. */
    fun pulsar(b: Boton) {
        if (abriendo != null) return
        dialogo?.let { x ->
            when (b) { Boton.A -> responder(eleccion); Boton.B -> { sonar(Toque.VOLVER); dialogo = null }; else -> sonar(Toque.TOPE) }
            return
        }
        if (rapido) return when (b) {
            Boton.A -> tocarRapido(enRapido)
            Boton.B, Boton.START -> { sonar(Toque.VOLVER); rapido = false }
            Boton.SELECT -> if (doble) cambiarConStick() else { sonar(Toque.VOLVER); rapido = false }
            else -> sonar(Toque.TOPE)
        }
        (Botones.de(this)[b] ?: return sonar(Toque.TOPE)).orden()
    }

    var dialogo by mutableStateOf<Dialogo?>(null)
        private set
    /** La opción señalada en la pregunta. */
    var eleccion by mutableStateOf(0)
        private set

    fun responder(i: Int) {
        val x = dialogo ?: return
        dialogo = null
        pulsacion++
        sonar(if (i == 0) Toque.VOLVER else Toque.ACEPTAR)
        x.opciones.getOrNull(i)?.second?.invoke()
    }

    /** Pregunta antes de algo que no tiene vuelta atrás. */
    fun preguntar(titulo: String, texto: String, si: String, no: String = "Cancelar", accion: () -> Unit) = preguntar(Dialogo(titulo, texto, listOf(no to {}, si to accion)))

    fun preguntar(d: Dialogo) { dialogo = d; eleccion = d.empieza }

    // PC, streaming y PS5

    /** Cómo está cada aparato, por su dirección. */
    var vivos by mutableStateOf<Map<String, Vivo>>(emptyMap())
        private set
    /** Lo que se está buscando en la red. */
    var buscandoRed by mutableStateOf(false)
        private set

    /** Las casillas de cada sección que no son juegos ni apps. */
    fun fichasDe(v: Vista): List<FichaAparato> = when (v) {
        Vista.Pc -> listOf(
            FichaAparato("exportados", if (buscandoRed) "Buscando" else "Buscar mis juegos", "Los que exportan GameNative y DroidDeck", Icono.LUPA, verbo = "Buscar", pagina = Vista.Lista("pcLocal")) { buscarExportados() },
            FichaAparato("nombre", "Añadir por nombre", "Un juego de Steam que ya tengas instalado", Icono.LAPIZ, verbo = "Añadir", pagina = Vista.Lista("pcLocal")) { Paginas.anadirDePc(this) }
        )
        Vista.Streaming -> ajustes.equipos.withIndex().filter { !it.value.ps5 }.map { (i, q) ->
            val e = vivos[q.direccion]?.estado ?: EstadoEquipo.SIN_COMPROBAR
            FichaAparato("pc$i", com.bisel.nucleo.Textos.tal(q.nombre), e.nombre, iconoDe(q), e, if (e == EstadoEquipo.APAGADO && q.mac.isNotEmpty()) "Encender" else "Abrir", Vista.Lista("equipo", i.toString()), q.clave) { abrirEquipo(i) }
        } + listOfNotNull(cliente?.let { x -> FichaAparato("cliente", "Traer los de ${nombre(x)}", "Los juegos que tienes en esa app", Icono.DESCARGA, verbo = "Traer", pagina = Vista.Lista("cliente")) { traerDeCliente() } }) +
            FichaAparato("buscar", if (buscandoRed) "Buscando" else if (ajustes.equipos.none { !it.ps5 }) "Buscar mi PC" else "Buscar otro PC", "En tu red, con Sunshine o Apollo", Icono.LUPA, verbo = "Buscar", pagina = Vista.Lista("pcRemoto")) { buscarPc() }
        Vista.Ps5 -> ajustes.equipos.withIndex().filter { it.value.ps5 }.map { (i, q) ->
            val x = vivos[q.direccion]
            FichaAparato("ps$i", com.bisel.nucleo.Textos.tal(q.nombre), x?.juego?.let { "Jugando a $it" } ?: x?.estado?.nombre?.replace("Encendido", "Encendida")?.replace("Apagado", "Apagada") ?: EstadoEquipo.SIN_COMPROBAR.nombre, iconoDe(q), x?.estado ?: EstadoEquipo.SIN_COMPROBAR, "Jugar", Vista.Lista("equipo", i.toString()), q.clave) { abrirEquipo(i) }
        } + listOfNotNull(
            FichaAparato("juego", "Añadir un juego", "Con los widgets de PXPlay", Icono.JUGAR, verbo = "Añadir", pagina = Vista.Lista("ps5")) { ir(Vista.Lista("widgetsPs5")) }.takeIf { appsPs5.any { it.paquete == PXPLAY } },
            FichaAparato("buscar", if (buscandoRed) "Buscando" else if (ajustes.equipos.none { it.ps5 }) "Buscar mi PS5" else "Buscar otra", "En tu red, encendida o en reposo", Icono.LUPA, verbo = "Buscar", pagina = Vista.Lista("ps5")) { buscarPs5() }
        )
        else -> emptyList()
    }

    /** Pregunta a los aparatos de la sección que se está viendo. */
    suspend fun mirarEquipos(v: Vista) {
        ajustes.equipos.filter { it.ps5 == (v == Vista.Ps5) }.forEach { q ->
            val x = withContext(Dispatchers.IO) { if (q.ps5) Equipos.verPs5(q.direccion).let { Vivo(it?.estado ?: EstadoEquipo.APAGADO, it?.juego) } else Vivo(Equipos.estado(q.equipo)) }
            if (vivos[q.direccion] != x) vivos = vivos + (q.direccion to x)
            // Con el PC encendido, su lista se pone al día sola.
            if (!q.ps5 && x.estado == EstadoEquipo.ENCENDIDO && q.usuario.isNotEmpty() && System.currentTimeMillis() - maxOf(q.traidos, intentados[q.direccion] ?: 0) > (if (q.direccion in intentados) 1 else 6) * 3_600_000L) { intentados[q.direccion] = System.currentTimeMillis(); traerDePc(ajustes.equipos.indexOf(q), true) }
        }
    }

    private fun enRed(que: String, tarea: suspend () -> Unit) {
        if (buscandoRed) return
        buscandoRed = true
        avisar(que)
        ambito.launch { try { tarea() } catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; avisar(explicar(e), true) } finally { buscandoRed = false } }
    }

    fun buscarPc(): Unit = enRed("Buscando PC en tu red") {
        val hay = Busca.pcs(sistema.contexto)
        val nuevos = hay.filter { (_, i) -> ajustes.equipos.none { it.uuid.equals(i.uuid, true) } }
        cambiar {
            // Uno que ya estaba puede haber cambiado de dirección, o haberse añadido a mano sin saber quién era.
            val conocidos = equipos.map { q -> hay.firstOrNull { (d, i) -> !q.ps5 && (q.uuid.equals(i.uuid, true) || q.uuid.isEmpty() && q.direccion == d) }?.let { (d, i) -> q.copy(direccion = d, uuid = i.uuid, mac = q.mac.ifEmpty { i.mac }) } ?: q }
            copy(equipos = conocidos + nuevos.filter { (_, i) -> conocidos.none { it.uuid.equals(i.uuid, true) } }.map { (d, i) -> EquipoGuardado(i.nombre, false, d, i.mac, i.uuid) })
        }
        when {
            hay.isEmpty() -> preguntar(Dialogo("No ha contestado ningún PC", "Tiene que estar encendido, en la misma red y con Sunshine, Apollo o Vibepollo en marcha.", listOf("Cerrar" to {}, "Escribir su dirección" to { Paginas.equipoAMano(this, false) }), 1))
            nuevos.isEmpty() -> avisar("Ya tenías ${hay.joinToString(", ") { it.second.nombre }}")
            else -> { val i = ajustes.equipos.indexOfFirst { it.uuid == nuevos.first().second.uuid }; preguntar(Dialogo("${ajustes.equipos[i].nombre} añadido", "Si quieres, Bisel trae ahora su lista de juegos y los enseña uno a uno. Hacen falta el usuario y la contraseña de la página de Sunshine o Apollo de ese PC.", listOf("Ahora no" to {}, "Traer sus juegos" to { traerDePc(i) }), 1)) }
        }
        mirarEquipos(Vista.Streaming)
    }

    fun buscarPs5(): Unit = enRed("Buscando PS5 en tu red") {
        val hay = withContext(Dispatchers.IO) { Equipos.buscarPs5(difusion = Busca.difusion()) }
        val nuevas = hay.filter { x -> ajustes.equipos.none { it.ps5 && it.direccion == x.direccion } }
        if (nuevas.isNotEmpty()) cambiar { copy(equipos = equipos + nuevas.map { EquipoGuardado(it.nombre, true, it.direccion) }) }
        vivos = vivos + hay.associate { it.direccion to Vivo(it.estado, it.juego) }
        if (hay.isEmpty()) preguntar(Dialogo("No ha contestado ninguna PS5", "Tiene que estar encendida o en reposo y en la misma red. En la PS5, Ajustes, Sistema, Uso a distancia tiene que estar activado.", listOf("Cerrar" to {}, "Escribir su dirección" to { Paginas.equipoAMano(this, true) }), 1))
        else avisar(if (nuevas.isEmpty()) "Ya tenías ${hay.joinToString(", ") { it.nombre }}" else "${nuevas.joinToString(", ") { it.nombre }}: añadida")
    }

    /** Las imágenes de un PC o una PS5 se eligen y se guardan como las de una app. */
    fun comoJuego(q: EquipoGuardado) = Juego("${Consolas.ANDROID}:${q.clave}", q.nombre, Consolas.ANDROID, q.clave)

    fun iconoDe(q: EquipoGuardado): Icono? = if (q.icono == "ninguno") null else Icono.entries.firstOrNull { it.name == q.icono } ?: if (q.ps5) Icono.TORRE else Icono.MONITOR

    fun abrirImagenes(i: Int) {
        val q = ajustes.equipos.getOrNull(i) ?: return
        val con = if (q.clave.isNotEmpty()) q else q.copy(clave = "equipo${System.currentTimeMillis()}").also { n -> cambiar { copy(equipos = equipos.mapIndexed { k, x -> if (k == i) n else x }) } }
        consulta = ""
        verImagenes(Vista.Imagenes(comoJuego(con).id, false, Arte.PORTADA), true)
    }

    // Los juegos que ya están en Nightjar, Artemis o Moonlight

    private var fueAlCliente = false

    /** Lo que haya exportado y lo que ofrezca como accesos directos. Si no hay nada nuevo, explica cómo hacerlo. */
    fun traerDeCliente(callado: Boolean = false) {
        if (buscandoRed) return
        buscandoRed = true
        val app = cliente?.let(::nombre) ?: "Nightjar"
        if (!callado) avisar("Buscando los juegos de $app")
        ambito.launch {
            try {
                val antes = juegosStreaming.size
                val (nuevos, carpetas) = withContext(Dispatchers.IO) {
                    val paquetes = appsStreaming.map { it.paquete }
                    val l = Exportados.accesos(sistema.contexto, paquetes).map { e -> e.copy(nombreEquipo = e.nombreEquipo.ifEmpty { ajustes.equipos.firstOrNull { it.uuid.isNotEmpty() && e.equipo.startsWith(it.uuid, true) }?.nombre ?: "" }) }
                    val n = if (l.isEmpty()) 0 else Exportados.anadir(Exportados.raiz(ajustes), l, locales.filter { JuegosPc.esStreaming(it.ruta) }.map { File(it.ruta) })
                    l.forEach { runCatching { Exportados.caratula(sistema.contexto, it, paquetes) } }
                    n to Exportados.buscar(sistema.volumenes()).filter { c -> c.listFiles().orEmpty().any { JuegosPc.esStreaming(it.path) } }.map { it.absolutePath }
                }
                val base = Exportados.raiz(ajustes).absolutePath
                val faltan = (carpetas + listOfNotNull(base.takeIf { nuevos > 0 })).filter { c -> ajustes.raices.none { c == it || c.startsWith("$it/") } }.distinct()
                if (faltan.isNotEmpty()) cambiar { copy(raices = raices + faltan) }
                if (nuevos > 0 || carpetas.isNotEmpty()) {
                    escanear()
                    // Buscar en las carpetas lleva un momento.
                    for (t in 1..40) { delay(150); if (!buscando) break }
                }
                val mas = juegosStreaming.size - antes
                if (mas > 0) { avisar(if (mas == 1) "1 juego nuevo en Streaming" else "$mas juegos nuevos en Streaming"); if (vista == CLIENTE) raiz(Vista.Streaming) }
                else if (!callado) { avisar(if (juegosStreaming.isEmpty()) "$app aún no enseña sus juegos" else "No hay juegos nuevos en $app"); if (vista != CLIENTE) ir(CLIENTE) }
            } catch (f: Exception) {
                if (f is kotlinx.coroutines.CancellationException) throw f
                if (!callado) avisar(explicar(f), true)
            } finally { buscandoRed = false }
        }
    }

    /** Abre el cliente para que se exporten los juegos. Al volver, se buscan solos. */
    fun irAlCliente() {
        val x = cliente?.let { app(it.paquete) } ?: return avisar("Instala antes Nightjar")
        fueAlCliente = true
        abrirApp(x)
    }

    fun alVolverDelCliente() { guia = null; if (fueAlCliente) { fueAlCliente = false; traerDeCliente(true) } }

    /** Los pasos que se están dando en otra app. */
    var guia by mutableStateOf<Guia?>(null)
        private set

    /** Enseña los pasos, abre el cliente y los deja a la vista en la otra pantalla. */
    fun guiar(g: Guia) {
        val app = cliente?.let(::nombre) ?: return avisar("Instala antes Nightjar")
        val pasos = g.pasos.mapIndexed { i, p -> "${i + 1}.  ${com.bisel.nucleo.Textos.de(p)}" }.joinToString("\n")
        preguntar(Dialogo(g.titulo, pasos, listOf("Cerrar" to {}, "Abrir $app" to { irAlCliente(); guia = g }), 1))
    }

    fun buscarExportados(): Unit = enRed("Buscando juegos exportados") {
        val hay = withContext(Dispatchers.IO) { Exportados.buscar(sistema.volumenes()) }
        val nuevas = hay.map { it.absolutePath }.filter { c -> ajustes.raices.none { c == it || c.startsWith("$it/") } }
        if (nuevas.isNotEmpty()) cambiar { copy(raices = raices + nuevas) }
        if (hay.isEmpty()) Paginas.comoExportar(this) else { escanear(); avisar(if (nuevas.isEmpty()) "Leyendo tus juegos" else "Encontrados en ${nuevas.joinToString(", ") { it.substringAfterLast('/') }}") }
    }

    /** El cliente con el que se abren los juegos de otro PC. */
    val cliente: Instalado? get() = Emuladores.disponibles(catalogo, "pc", apps.map { it.paquete }).filter { it.emulador.entrega == com.bisel.nucleo.Entrega.ENTRADA }.let { l -> l.firstOrNull { it.paquete == ajustes.emuladorConsola[STREAMING] } ?: l.firstOrNull() }

    fun abrirEquipo(i: Int) {
        val q = ajustes.equipos.getOrNull(i) ?: return
        val pantalla = pantallaDe(Destino.AUTOMATICO)
        if (q.ps5) {
            val a = appsPs5.firstOrNull() ?: return ir(Vista.Lista("ps5"))
            sistema.abrir(a, pantalla).onFailure { avisar("No se ha podido abrir ${a.nombre}", true) }
            return
        }
        if (vivos[q.direccion]?.estado == EstadoEquipo.APAGADO && q.mac.isNotEmpty()) {
            return enRed("Encendiendo ${q.nombre}") {
                withContext(Dispatchers.IO) { Equipos.despertar(q.equipo) }
                repeat(30) { if (vivos[q.direccion]?.estado != EstadoEquipo.ENCENDIDO) { delay(2_000); mirarEquipos(Vista.Streaming) } }
                avisar(if (vivos[q.direccion]?.estado == EstadoEquipo.ENCENDIDO) "${q.nombre} está encendido" else "${q.nombre} no ha contestado. Mira que tenga activado el encendido por red")
            }
        }
        val c = cliente ?: return ir(Vista.Lista("pcRemoto"))
        (if (q.uuid.isEmpty()) app(c.paquete)?.let { sistema.abrir(it, pantalla) } ?: return else sistema.abrirCliente(c.paquete, com.bisel.nucleo.EntradaStreaming(q.uuid, q.nombre, ""), pantalla)).onFailure { avisar("${nombre(c)} no ha querido abrirse", true) }
    }

    /** Trae la lista de juegos de un PC. La primera vez pide el usuario y la contraseña de su página. */
    private fun claveDe(q: EquipoGuardado) = (if (q.uuid.isEmpty()) "" else secretos["anfitrion." + q.uuid]).ifEmpty { secretos["anfitrion." + q.direccion] }

    /** El mismo PC, aunque mientras tanto se haya añadido o quitado otro. */
    private fun conPc(q: EquipoGuardado, f: EquipoGuardado.() -> EquipoGuardado) = cambiar { copy(equipos = equipos.map { x -> if (!x.ps5 && x.direccion == q.direccion) x.f() else x }) }

    /** Cuándo se intentó poner al día cada PC sin que nadie lo pidiera: si falla, no se insiste a cada momento. */
    private val intentados = HashMap<String, Long>()

    fun traerDePc(i: Int, solo: Boolean = false) {
        val q = ajustes.equipos.getOrNull(i) ?: return
        val clave = claveDe(q)
        if (q.usuario.isEmpty() || clave.isEmpty()) {
            if (solo) return
            return escribir("Usuario de ${q.nombre}", "El de la página de Sunshine o Apollo de ese PC, la que se abre en https://${q.direccion}:47990.", q.usuario) { u ->
                if (u.isNotEmpty()) escribir("Contraseña", "Se guarda cifrada en esta consola y solo se envía a tu PC.", secreto = true) { c ->
                    if (c.isNotEmpty()) { secretos["anfitrion." + q.uuid.ifEmpty { q.direccion }] = c; conPc(q) { copy(usuario = u) }; traerDePc(ajustes.equipos.indexOfFirst { !it.ps5 && it.direccion == q.direccion }) }
                }
            }
        }
        if (!solo) avisar("Trayendo los juegos de ${q.nombre}")
        ambito.launch {
            try {
                val (n, huella, uuid) = withContext(Dispatchers.IO) {
                    val quien = q.uuid.ifEmpty { com.bisel.nucleo.Anfitrion.info(q.direccion)?.uuid ?: throw FalloRed("${q.nombre} no contesta") }
                    val a = com.bisel.nucleo.Anfitrion(q.direccion, q.usuario, clave, q.huella.ifEmpty { null })
                    val lista = a.apps()
                    val suyo = q.copy(uuid = quien)
                    runCatching { Exportados.caratulas(sistema.contexto, suyo, lista, appsStreaming.map { it.paquete }) }
                    Triple(Exportados.escribir(Exportados.raiz(ajustes), suyo, lista, locales.filter { JuegosPc.esStreaming(it.ruta) }.map { File(it.ruta) }), a.huella ?: "", quien)
                }
                val raiz = Exportados.raiz(ajustes).absolutePath
                secretos["anfitrion.$uuid"] = clave
                cambiar { copy(raices = if (raices.isEmpty()) listOf(raiz) else raices) }
                conPc(q) { copy(uuid = uuid, huella = huella, traidos = System.currentTimeMillis()) }
                escanear()
                if (!solo) avisar("${q.nombre}: ${if (n == 1) "1 juego" else "$n juegos"}")
            } catch (e: com.bisel.nucleo.CertificadoCambiado) {
                if (!solo) preguntar("¿Volver a confiar en ${q.nombre}?", "Su certificado no es el de la última vez. Es normal si has reinstalado Sunshine o Apollo. Si no lo has hecho, puede que no sea tu PC.", "Confiar") { conPc(q) { copy(huella = "") }; traerDePc(ajustes.equipos.indexOfFirst { !it.ps5 && it.direccion == q.direccion }) }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                if ((e as? FalloRed)?.codigo == 401) { secretos["anfitrion." + q.direccion] = ""; if (q.uuid.isNotEmpty()) secretos["anfitrion." + q.uuid] = "" }
                if (!solo) avisar(explicar(e), true)
            }
        }
    }

    // Juegos de PS5, con los widgets de PXPlay

    lateinit var widgets: Widgets
    /** Android tiene que preguntar antes de usar un widget, y eso lo hace la actividad. */
    var pedirWidget: (android.appwidget.AppWidgetProviderInfo) -> Unit = {}

    /** Vuelve a abrir la pantalla de PXPlay para elegir otro juego en el mismo widget. */
    var repetirWidget: (Int) -> Unit = {}

    fun widgetListo(id: Int) {
        val w = widgets
        w.nuevo = 0
        if (w.repite) { w.repite = false; w.recargar(id); avisar("Cambio hecho"); return }
        w.mantener(listOf(id))
        // Mientras se lee el nombre, el widget va cargando.
        ambito.launch { nombrarPs5(id, w.titulo(id)) }
    }

    private fun nombrarPs5(id: Int, propuesto: String) {
        escribir("¿Qué juego es?", "El nombre con el que lo verás en Bisel. También sirve para buscar su carátula. Si es el de la consola, por ejemplo, Mi PS5.", propuesto) { t ->
            if (t.isEmpty()) return@escribir widgets.quitar(id)
            cambiar { copy(juegosPs5 = juegosPs5 + JuegoPs5(id, t)) }
            raiz(Vista.Ps5)
            avisar("$t añadido")
            if (ajustes.caratulasSolas) completarImagenes()
        }
    }

    fun quitarPs5(j: Juego) {
        val id = j.ruta.substringAfter("widget-").toIntOrNull() ?: return
        volver()
        cambiar { copy(juegosPs5 = juegosPs5.filter { it.widget != id }) }
        widgets.quitar(id)
        avisar("${j.titulo} quitado")
    }

    /** Un juego de PS5 añadido con un widget. Los demás, como los de RomM, abren la app con la que se ve la consola. */
    fun deWidget(j: Juego) = j.id.startsWith("ps5:")

    private fun abrirPs5(j: Juego) {
        val a = appsPs5.firstOrNull() ?: return ir(Vista.Lista("ps5"))
        sistema.abrir(a, pantallaDe(destino(j))).onFailure { avisar("No se ha podido abrir ${a.nombre}", true) }
            .onSuccess { cambiar { copy(historial = historial + (j.id to (historial[j.id] ?: Registro(0, 0)).copy(ultima = System.currentTimeMillis()))) } }
    }

    private fun jugarPs5(j: Juego) {
        if (!deWidget(j)) return abrirPs5(j)
        val id = j.ruta.substringAfter("widget-").toIntOrNull() ?: return
        if (lanzando) return
        lanzando = true
        cruce = null
        abriendo = j
        ambito.launch {
            if (!quieto) delay(450)
            val toque = ajustes.juegosPs5.firstOrNull { it.widget == id }?.toque ?: -1
            val desde = System.currentTimeMillis()
            val como = runCatching { widgets.pulsar(id, toque) }.onFailure { android.util.Log.w("Bisel", "widget", it) }.getOrDefault(Widgets.Pulsado.VACIO)
            // Se ha pulsado, pero solo vale si se ha abierto algo.
            val hecho = como == Widgets.Pulsado.SI && run { for (t in 1..30) { if (salida >= desde) break; delay(150) }; salida >= desde }
            lanzando = false
            if (hecho) {
                cambiar { copy(historial = historial + (j.id to (historial[j.id] ?: Registro(0, 0)).copy(ultima = System.currentTimeMillis()))) }
                delay(2_500)
                if (abriendo?.id == j.id) abriendo = null
            } else {
                abriendo = null
                sonar(Toque.ERROR)
                val ver = "Ver el widget" to { ir(Vista.Lista("widgetPs5", j.id)) }
                preguntar(when (como) {
                    Widgets.Pulsado.NO_EXISTE -> Dialogo("No se ha podido abrir", "El widget de ${j.titulo} ya no existe. Suele pasar al reinstalar PXPlay. Quítalo y vuelve a añadirlo.", listOf("Cerrar" to {}, "Quitar" to { quitarPs5(j) }, "Abrir PXPlay" to { abrirPs5(j) }), 2)
                    Widgets.Pulsado.VACIO -> Dialogo("El widget no ha cargado", "PXPlay no ha dibujado nada que se pueda pulsar. Ábrela una vez, mira que tu PS5 esté registrada y vuelve a probar.", listOf("Cerrar" to {}, ver, "Abrir PXPlay" to { abrirPs5(j) }), 2)
                    else -> Dialogo("PXPlay no se ha abierto", "Bisel ha pulsado en el widget, pero no ha pasado nada. Puede que lo que abre el juego sea otra parte.", listOf("Cerrar" to {}, ver, "Abrir PXPlay" to { abrirPs5(j) }), 1)
                })
            }
        }
    }

    /** Un acceso directo de Moonlight, Artemis o Nightjar, que Android entrega a la pantalla de inicio. */
    fun guardarAcceso(paquete: String, id: String, nombre: String): Boolean {
        if (Sistema.streaming.none { Emuladores.coincide(it, paquete) }) { avisar("Bisel solo guarda accesos de Nightjar, Artemis y Moonlight"); return false }
        val e = com.bisel.nucleo.AccesoStreaming.leer(id, nombre) ?: run { android.util.Log.w("Bisel", "acceso sin juego: $id"); avisar("Ese acceso no es de un juego"); return false }
        ambito.launch {
            val raiz = Exportados.raiz(ajustes)
            val n = withContext(Dispatchers.IO) {
                runCatching { Exportados.caratula(sistema.contexto, e, listOf(paquete)) }
                Exportados.anadir(raiz, listOf(e), locales.filter { JuegosPc.esStreaming(it.ruta) }.map { File(it.ruta) })
            }
            if (ajustes.raices.none { raiz.absolutePath == it || raiz.absolutePath.startsWith("$it/") }) cambiar { copy(raices = raices + raiz.absolutePath) }
            escanear()
            avisar(if (n == 0) "${e.app} ya estaba en Streaming" else "${e.app} está ahora en Streaming")
        }
        return true
    }

    // Pantallas y brillo

    var brillo by mutableStateOf(0)
        private set

    fun ponerBrillo(v: Int) { sistema.brillo.poner(v); brillo = sistema.brillo.leer() }

    /**
     * El stick derecho apretado, que sirve en cualquier sitio, con las mismas condiciones que Select: detrás de una
     * pregunta, abriendo un juego o a medio escribir no se mueve nada. El menú rápido se cierra primero.
     */
    fun cambiarConStick() {
        if (abriendo != null) return
        if (dialogo != null || vista == Vista.Escribir) return sonar(Toque.TOPE)
        rapido = false
        cambiarPantallas()
    }

    /** Lo de arriba pasa abajo y lo de abajo, arriba. Con un juego en marcha, cambia de sitio el juego. */
    fun cambiarPantallas() {
        when {
            segunda == null -> { sonar(Toque.TOPE); avisar("Esta consola tiene una sola pantalla") }
            sesion != null && Consola.disponible -> { sonar(Toque.SECCION); pasarDePantalla() }
            sesion != null -> { sonar(Toque.TOPE); avisar("Aquí no se puede mover un juego en marcha") }
            !ajustes.dosPantallas -> { sonar(Toque.TOPE); avisar("Activa antes las dos pantallas en Ajustes, Pantallas y controles") }
            else -> { sonar(Toque.SECCION); intercambiar() }
        }
    }

    // Menú rápido

    var rapido by mutableStateOf(false)
        private set
    var enRapido by mutableStateOf(0)
        private set
    val renglonesRapido by derivado { if (rapido) Paginas.rapido(this) else emptyList() }

    fun abrirRapido() { enRapido = 0; rapido = true; sonar(Toque.ACEPTAR); leerControles() }

    fun cerrarRapido() { rapido = false }

    private fun moverRapido(d: Direccion, repetida: Boolean) {
        val lista = renglonesRapido
        when (d) {
            Direccion.ARRIBA, Direccion.ABAJO -> {
                val n = (enRapido + if (d == Direccion.ABAJO) 1 else -1).coerceIn(0, (lista.size - 1).coerceAtLeast(0))
                if (n != enRapido) { enRapido = n; sonar(Toque.MOVER) } else if (!repetida) sonar(Toque.TOPE)
            }
            else -> lista.getOrNull(enRapido)?.let { r -> if (r.cambiar == null) { if (!repetida) sonar(Toque.TOPE) } else if (!repetida || r.repite) { r.cambiar.invoke(if (d == Direccion.DERECHA) 1 else -1); sonar(Toque.MOVER) } }
        }
    }

    fun tocarRapido(i: Int) {
        val r = renglonesRapido.getOrNull(i) ?: return
        enRapido = i
        if (r.abrir != null || r.cambiar != null) pulsacion++
        if (r.abrir != null) { sonar(Toque.ACEPTAR); rapido = false; r.abrir.invoke() } else if (r.cambiar != null) { sonar(Toque.MOVER); r.cambiar.invoke(1) } else sonar(Toque.TOPE)
    }

    /** Por qué no hay ningún juego a la vista y qué lo arregla. Sin [orden], no hay nada que pulsar. */
    class SinNada(val titulo: String, val texto: String, val verbo: String = "", val orden: (() -> Unit)? = null)

    /** Lo dicen igual el mensaje, su botón, la línea de ayuda y el mando. */
    fun vacio(v: Vista = vista): SinNada = when {
        !acceso -> SinNada("Falta un permiso", "Para encontrar tus ROMs y sus carátulas, Bisel necesita acceso a los archivos.", "Dar permiso") { darAcceso() }
        buscando -> SinNada("Buscando juegos", "La primera vez puede tardar un poco.")
        v is Vista.Carpeta -> SinNada("Aquí no hay nada", "Vuelve para ver tus consolas.")
        todas.isNotEmpty() -> SinNada("Todo está oculto", "Elige qué consolas quieres volver a ver. No se ha borrado ningún juego.", "Mostrar categorías") { ir(Vista.Lista("categorias")) }
        juegos.isNotEmpty() -> SinNada("Todos tus juegos están ocultos", "Elige cuáles quieres volver a ver.", "Ver ocultos") { ir(Vista.Lista("ocultos")) }
        ajustes.raices.isEmpty() -> SinNada("No hay juegos todavía", "Elige la carpeta que contiene tus consolas. Cada subcarpeta (ps2, switch, 3ds) será una categoría.", "Elegir carpeta") { elegirCarpetaDeRoms() }
        sinCarpetas -> SinNada("No encuentro tus carpetas", "Puede que falte la tarjeta. Ponla y reinténtalo; tus ajustes siguen como estaban.", "Reintentar") { actualizarSistema(); escanear() }
        else -> SinNada("No hay juegos en tus carpetas", "Cada consola va en una subcarpeta con su nombre: ps2, switch, 3ds.", "Revisar carpetas") { ir(Vista.Lista("biblioteca")) }
    }

    fun aceptar() {
        if (vista is Vista.Leer || vista is Vista.Info) return mover(Direccion.ABAJO)
        val actual = zonaActual()
        if (actual == null) {
            if (vista == Vista.Inicio || vista is Vista.Carpeta) vacio().let { x -> if (x.orden == null) sonar(Toque.TOPE) else { sonar(Toque.ACEPTAR); x.orden.invoke() } }
            return
        }
        val (zona, i) = actual
        if (zona == Z_RENGLONES && renglones().getOrNull(i).let { it?.abrir == null && it?.cambiar == null } || zona == Z_LOGROS) return sonar(Toque.TOPE)
        sonar(if (zona == Z_TECLAS) Toque.MOVER else Toque.ACEPTAR)
        // Escribiendo no: ahí se pulsa sin parar.
        if (zona != Z_TECLAS) pulsacion++
        when (zona) {
            Z_RECIENTES, Z_FAVORITOS, Z_EMPEZAR, Z_MAS_JUGADOS, Z_JUEGOS, Z_PC, Z_ENCONTRADOS -> juegoDestacado()?.let { if (juegaAlAceptar(zona, it)) jugar(it) else verFicha(it) }
            Z_CONSOLAS -> carpetas.getOrNull(i)?.let { filtro = Filtro.TODOS; ir(Vista.Carpeta(it.id)) }
            Z_FICHAS -> mover(Direccion.ABAJO)
            Z_TECLAS -> pulsar(i)
            Z_APPS -> appsDe(vista).getOrNull(i)?.let(::abrirApp)
            Z_EQUIPOS -> fichasDe(vista).getOrNull(i)?.orden?.invoke()
            Z_ACCIONES, Z_MAS -> juegoFicha?.let { j -> accionesFicha(j).getOrNull(if (zona == Z_MAS) i + 1 else i)?.orden?.invoke() }
            Z_VALORES -> juegoFicha?.let { j -> valoresFicha(j).getOrNull(i)?.cambiar?.invoke(1) }
            Z_ARTES -> if (hallazgos.isNotEmpty()) mover(Direccion.ABAJO)
            Z_OPCIONES -> hallazgos.getOrNull(i)?.let(::ponerImagen)
            Z_PIE -> (vista as? Vista.Imagenes)?.let { v -> pieImagenes(v, i) }
            Z_RENGLONES -> renglones().getOrNull(i)?.let { r -> r.abrir?.invoke() ?: r.cambiar?.let { pasar(i, it) } }
        }
    }

    /** Aceptar o tocar un renglón pasa al valor siguiente y, del último, vuelve al primero. */
    private fun pasar(i: Int, cambio: (Int) -> Unit) {
        val antes = ajustes
        val valor = renglones().getOrNull(i)?.valor
        cambio(1)
        if (ajustes != antes || renglones().getOrNull(i)?.valor != valor) return
        // Estaba en el tope. Solo se da la vuelta en lo que son ajustes de Bisel: el volumen o el brillo no deben saltar.
        cambio(-1)
        if (ajustes == antes) return cambio(1)
        repeat(100) { val x = ajustes; (renglones().getOrNull(i)?.cambiar ?: return)(-1); if (ajustes == x) return }
    }

    /** Las flechas de un renglón, con el dedo. */
    fun tocarValor(i: Int, paso: Int) {
        val z = zonas()
        val n = z.indexOfFirst { it.nombre == Z_RENGLONES }
        val c = renglones().getOrNull(i)?.cambiar ?: return
        if (n < 0) return
        poner(Cursor(n, i))
        c(paso)
        sonar(Toque.MOVER)
    }

    fun tocarValorRapido(i: Int, paso: Int) { renglonesRapido.getOrNull(i)?.cambiar?.let { enRapido = i; it(paso); sonar(Toque.MOVER) } }

    fun verCierre() {
        val t = Cierres.ultimo(sistema.contexto) ?: return avisar("Bisel no se ha cerrado solo")
        preguntar(Dialogo("Último cierre", Cierres.resumen(t), listOf("Cerrar" to {})))
    }

    fun abrirFicha(j: Juego) = verFicha(j)

    /** En Seguir jugando se juega con una pulsación. En lo demás, si así se ha elegido. */
    fun juegaAlAceptar(zona: String, j: Juego): Boolean = j.remoto == null && (zona == Z_RECIENTES || ajustes.jugarDirecto)

    /** Lo siguiente que se puede hacer con un juego: cómo se llama y lo que pasa al pulsarlo, que es siempre lo mismo que se ha dicho. */
    class Paso(val verbo: String, val detalle: String = "", /** Se juega ya, sin nada en medio. */ val juega: Boolean = false, val orden: () -> Unit)

    /** [dentro]: desde su ficha o sus datos. Desde una lista, lo que no está en la consola se enseña antes de descargarlo. */
    fun paso(j: Juego, dentro: Boolean = vista is Vista.Ficha || vista is Vista.Info): Paso {
        fun bajar(verbo: String, detalle: String) = if (ajustes.raices.isEmpty()) Paso("Elegir carpeta", "Para guardar lo que descargues") { jugar(j) } else Paso(verbo, detalle) { jugar(j) }
        val d = j.remoto?.let { descargas.de(it) }
        val falta = instalable(j)
        return when {
            j.consola == "ps5" || j.consola == Consolas.ANDROID -> Paso(if (seguir(j)) "Seguir" else "Jugar", juega = true) { jugar(j) }
            d != null && d.fallo == null -> Paso("Ver descarga") { verDescarga(d.id) }
            j.remoto != null && !dentro -> Paso("Ver ficha") { verFicha(j) }
            d != null -> bajar("Reintentar", d.estado)
            j.remoto != null -> bajar("Descargar", j.remoto!!.tamano.takeIf { it > 0 }?.let { Descargas.tamano(it) } ?: "")
            emulador(j) != null -> Paso(if (seguir(j)) "Seguir" else "Jugar", juega = true) { jugar(j) }
            falta != null -> Paso("Ver emulador", falta.nombre) { ir(Vista.Lista("app", falta.paquete)) }
            else -> Paso("Ver emuladores") { sinEmulador(j) }
        }
    }

    /** Ninguno de los que Bisel instala sirve: se enseña lo que hay y dónde añadir otro. */
    private fun sinEmulador(j: Juego) {
        ir(Vista.Lista("apps"))
        avisar("Aquí no hay ningún emulador de ${Consolas.porId(j.consola)?.nombre ?: j.consola}. Instálalo por tu cuenta y Bisel lo usará.", true)
    }

    fun verDescarga(id: String) { sonar(Toque.ACEPTAR); ir(Vista.Lista("descarga", id)) }

    fun reintentar(d: Descarga) {
        if (ajustes.raices.isEmpty()) return elegirCarpetaDeRoms()
        porId.values.firstOrNull { j -> j.remoto?.let { descargas.de(it)?.id } == d.id }?.let { return descargar(it) }
        descargas.reintentar(d, ajustes.raices, ::avisar)
    }

    /**
     * Lo que estaba en RomM y ahora está en la consola es el mismo juego, aunque al bajar varios discos el archivo se
     * llame de otra forma: su ficha sigue abierta y conserva lo que se le hubiera puesto.
     */
    private fun seguirSiendo(remotos: List<Juego>) {
        val ahora = porId
        val perdidos = remotos.filter { it.id !in ahora }.ifEmpty { return }
        val por = locales.mapNotNull { l -> biblioteca.deRomm(l)?.let { it.id to l.id } }.toMap()
        val cambios = perdidos.mapNotNull { j -> por[j.remoto!!.id]?.let { j.id to it } }.toMap().ifEmpty { return }
        fun de(v: Vista): Vista = when (v) {
            is Vista.Ficha -> cambios[v.juego]?.let { Vista.Ficha(it) }
            is Vista.Info -> cambios[v.juego]?.let { Vista.Info(it) }
            is Vista.Logros -> cambios[v.juego]?.let { Vista.Logros(it) }
            is Vista.Lista -> cambios[v.dato]?.let { Vista.Lista(v.id, it) }
            else -> null
        } ?: v
        pila.indices.forEach { pila[it] = de(pila[it]) }
        vista = de(vista).also { nueva -> if (nueva != vista) { caminos[nueva] = pila.toList(); recuerdos[clave(vista)]?.let { recuerdos[clave(nueva)] = it } } }
        recuerdos.values.forEach { s -> s.elegidos.entries.forEach { x -> cambios[x.value.first]?.let { x.setValue(it to x.value.second) } } }
        val a = ajustes
        if (cambios.keys.any { it in a.favoritos || it in a.notas || it in a.titulos }) cambiar {
            copy(favoritos = favoritos.mapTo(LinkedHashSet()) { cambios[it] ?: it }, notas = notas.mapKeys { cambios[it.key] ?: it.key }, titulos = titulos.mapKeys { cambios[it.key] ?: it.key })
        }
    }

    /** El emulador que Bisel puede instalar para ese juego. */
    fun instalable(j: Juego): Gestionada? = actualizador.apps.firstOrNull { j.consola in it.consolas && it.version == null }

    /** Los juegos entre los que estaba el de la ficha, en el mismo orden. */
    fun vecinos(): List<Juego> {
        if (vista !is Vista.Ficha) return emptyList()
        val v = pila.lastOrNull() ?: return emptyList()
        return when (recuerdos[clave(v)]?.zona) { Z_RECIENTES -> filaReciente; Z_FAVORITOS -> filaFavoritos; Z_EMPEZAR -> filaEmpezar; Z_MAS_JUGADOS -> filaMas; Z_JUEGOS -> listaJuegos(v); Z_PC -> juegosDe(v); Z_ENCONTRADOS -> encontrados; else -> emptyList() }
    }

    /** L1 y R1 en una ficha: el juego de al lado, sin volver a la lista. */
    fun vecino(paso: Int) {
        val lista = vecinos()
        val i = lista.indexOfFirst { it.id == juegoFicha?.id }
        val j = lista.getOrNull(i + paso)?.takeIf { i >= 0 } ?: return tope(if (paso > 0) Direccion.DERECHA else Direccion.IZQUIERDA, false)
        pila.lastOrNull()?.let { v -> sitio(v).let { s -> s.elegidos[s.zona] = j.id to i + paso } }
        sonar(Toque.SECCION)
        cambiarVista(Vista.Ficha(j.id), Cursor(), paso, true)
        alVerFicha(j)
    }

    /** Lo mismo entre consolas, desde dentro de una. Al volver, queda elegida la última que se ha visto. */
    fun otraConsola(paso: Int) {
        val i = carpetas.indexOfFirst { it.id == (vista as? Vista.Carpeta)?.categoria }
        val k = carpetas.getOrNull(i + paso)?.takeIf { i >= 0 } ?: return tope(if (paso > 0) Direccion.DERECHA else Direccion.IZQUIERDA, false)
        sitio(Vista.Inicio).elegidos[Z_CONSOLAS] = k.id to i + paso
        sonar(Toque.SECCION)
        cambiarVista(Vista.Carpeta(k.id), null, paso, true)
    }

    private fun verFicha(j: Juego) {
        ir(Vista.Ficha(j.id))
        alVerFicha(j)
    }

    private fun alVerFicha(j: Juego) {
        mirarGuias(j)
        if (j.consola == Consolas.ANDROID) return
        biblioteca.pedirLogros(j)
        mirarSiHayOtra(j)
    }

    fun abrirApp(a: AppInstalada) { sistema.abrir(a, pantallaDe(Destino.AUTOMATICO)).onFailure { avisar("No se ha podido abrir ${a.nombre}") } }

    /** Un botón de la ficha. */
    class AccionFicha(val texto: String, val detalle: String = "", val avance: Float? = null, val activa: Boolean = false, /** La distingue de las demás aunque cambie lo que dice. */ val clave: String = texto, val orden: () -> Unit)

    /** Lo que se cambia en la propia ficha con dos pantallas, a izquierda y derecha. */
    class ValorFicha(val nombre: String, val valor: String, val nota: String = "", val cambiar: (Int) -> Unit)

    fun valoresFicha(j: Juego): List<ValorFicha> = if (j.remoto != null) emptyList() else buildList {
        val lista = emuladores(j)
        val puesto = emulador(j)
        if (lista.size > 1 && puesto != null) add(ValorFicha("Jugar con", nombre(puesto), when (puesto.paquete) { ajustes.emuladorJuego[j.id] -> "Solo este juego"; ajustes.emuladorConsola[claveEmulador(j)] -> "El habitual"; else -> "" }) { p -> elegirEmulador(j, lista[(lista.indexOf(puesto) + p).mod(lista.size)]) })
        val d = destino(j)
        add(ValorFicha("Pantalla", when (d) { Destino.AUTOMATICO -> "Automática"; Destino.ARRIBA -> "Arriba"; Destino.ABAJO -> "Abajo" }) { p -> cambiar { copy(destinoJuego = destinoJuego + (j.id to Destino.entries[(d.ordinal + p).mod(Destino.entries.size)])) } })
    }

    /** El primero es el grande: jugar, descargar o instalar lo que falta. */
    fun accionesFicha(j: Juego): List<AccionFicha> = buildList {
        val bajando = j.remoto?.let { descargas.de(it) }
        val p = paso(j, true)
        add(if (bajando != null && bajando.fallo == null) AccionFicha(bajando.estado, if (bajando.total > 0) Descargas.tamano(bajando.total) else "", bajando.parte, clave = "paso", orden = p.orden)
        else AccionFicha(p.verbo, when {
            j.consola == Consolas.ANDROID -> "App instalada"
            // Nunca hace falta un emulador: lo enseña la propia PS5.
            j.consola == "ps5" -> if (deWidget(j)) "PXPlay" else appsPs5.firstOrNull()?.nombre ?: "Falta PXPlay"
            p.juega -> emulador(j)?.let(::nombre) ?: ""
            else -> p.detalle.ifEmpty { if (j.remoto == null) "No hay ninguno instalado" else "" }
        }, clave = "paso", orden = p.orden))
        if (bajando != null) add(AccionFicha(if (bajando.fallo == null) "Cancelar" else "Quitar", clave = "quitar") { cancelarDescarga(bajando) })
        val favorito = j.id in ajustes.favoritos
        add(AccionFicha("Favorito", activa = favorito) { marcarFavorito(j) })
        if (j.consola != Consolas.ANDROID) add(AccionFicha("Datos") { verInfo(j) })
        if (biblioteca.admiteLogros(j)) add(AccionFicha("Logros", biblioteca.progreso[j.id]?.let { "${it.conseguidos} de ${it.logros.size}" } ?: "") { ir(Vista.Logros(j.id)); biblioteca.pedirLogros(j, true, ::avisar) })
        if (j.remoto == null && j.consola != Consolas.ANDROID && biblioteca.cuentas.romm != null) add(AccionFicha("Partida", if (hayOtraPartida(j)) "Hay que elegir" else "", activa = hayOtraPartida(j)) { ir(Vista.Lista("partida", j.id)); mirarPartida(j) })
        if (guiasDe(j).isNotEmpty() && size < 6) add(AccionFicha("Manual") { abrirGuias(j) })
        add(AccionFicha("Opciones") { ir(Vista.Lista("juego", j.id)) })
    }

    fun abrirGuias(j: Juego) { guiasDe(j).singleOrNull()?.let { leer(j, it) } ?: ir(Vista.Lista("guias", j.id)) }

    /** Lo descargado puede ser mucho: se pregunta antes de tirarlo. */
    fun cancelarDescarga(d: Descarga) {
        fun fuera() { if (vista == Vista.Lista("descarga", d.id)) volver(); descargas.de(d.id)?.let { if (it.fallo != null) descargas.quitar(it) else descargas.cancelar(it.id) } }
        if (d.seBorraria == 0L) return fuera()
        val pierde = "Se borrarán los ${Descargas.tamano(d.seBorraria)} de ${d.titulo} que ya están en la consola."
        if (d.fallo != null) preguntar("¿Quitar la descarga?", pierde, "Quitar", "Conservar") { fuera() } else preguntar("¿Cancelar la descarga?", pierde, "Cancelar descarga", "Seguir descargando") { fuera() }
    }

    /** Primera vez: vale para toda la consola. Si se elige otro después, solo cambia ese juego. */
    private fun elegirEmulador(juego: Juego, i: Instalado) = cambiar {
        val clave = claveEmulador(juego)
        if (dueno(juego) == null && (emuladorConsola[clave] == null || emuladorConsola[clave] == i.paquete)) {
            copy(emuladorConsola = emuladorConsola + (clave to i.paquete), emuladorJuego = emuladorJuego - juego.id)
        } else {
            copy(emuladorJuego = emuladorJuego + (juego.id to i.paquete))
        }
    }

    /** Algo de lo que trataba esa vista puede haber desaparecido mientras tanto. */
    private fun existe(v: Vista): Boolean = when (v) {
        is Vista.Ficha -> v.juego in porId
        is Vista.Info -> v.juego in porId
        is Vista.Logros -> v.juego in porId
        is Vista.Carpeta -> todas.any { it.id == v.categoria }
        is Vista.Lista -> when (v.id) { "juego", "partida", "guias", "copias", "perfil" -> v.dato in porId; "laapp" -> apps.isEmpty() || app(v.dato) != null; else -> true }
        else -> true
    }

    fun volver() {
        (vista as? Vista.Asistente)?.let { v -> if (v.paso > 0 && pila.isEmpty()) { sonar(Toque.VOLVER); raiz(Vista.Asistente(v.paso - 1), -1); return } else if (pila.isEmpty()) return sonar(Toque.TOPE) }
        // En la búsqueda, primero se vuelve al teclado.
        if (vista == Vista.Buscar && seleccion(Z_ENCONTRADOS) >= 0) { sonar(Toque.VOLVER); return poner(Cursor(1, puesto(zonas()[1], vista) ?: Teclado.INICIO)) }
        while (pila.isNotEmpty() && !existe(pila.last())) pila.removeLast()
        val anterior = pila.removeLastOrNull()
        if (anterior != null) { sonar(Toque.VOLVER); cambiarVista(anterior, null, -1) }
        else if (vista != Vista.Inicio) { sonar(Toque.VOLVER); raiz(Vista.Inicio, -1) }
        else {
            // Ya se está en el inicio: arriba del todo.
            val z = zonas()
            val aqui = cursor.ajustar(z)
            val primera = z.indexOfFirst { it.total > 0 }
            // Sin nada que elegir ya se está donde B llevaría.
            if (primera < 0) return tope(Direccion.ARRIBA, false)
            val destino = if (aqui.zona > primera) Cursor(primera, if (z[primera].nombre == Z_FICHAS) ficha else puesto(z[primera], vista) ?: 0) else Cursor(primera, 0)
            if (destino == aqui) return tope(Direccion.ARRIBA, false)
            sonar(Toque.VOLVER)
            poner(destino)
            alSeleccionar()
        }
        (vista as? Vista.Lista)?.let { v -> if (v.id == "red" && red.de(v.dato) == null) red.leer(v.dato) else if (v.id == "explorar" && v.dato != carpetaVista.first) leerCarpeta(v.dato) }
    }

    /** El botón de inicio de la consola: todo como al encender. */
    fun irAInicio() {
        dialogo = null
        rapido = false
        if (enAsistente) return
        recuerdos.remove(Vista.Inicio)
        raiz(Vista.Inicio, -1)
    }

    fun abrir(p: Pestana) {
        if (enAsistente || vista == Vista.Escribir) return
        val direccion = if (pestanas.indexOf(p) >= pestanas.indexOf(pestana)) 1 else -1
        sonar(Toque.SECCION)
        val v = when (p) { Pestana.JUGANDO -> VISTA_JUEGO; Pestana.JUEGOS -> Vista.Inicio; Pestana.PC -> Vista.Pc; Pestana.STREAMING -> Vista.Streaming; Pestana.PS5 -> Vista.Ps5; Pestana.APPS -> Vista.Apps; Pestana.BUSCAR -> Vista.Buscar; Pestana.AJUSTES -> AJUSTES }
        if (p == Pestana.BUSCAR && recuerdos[Vista.Buscar] == null) return raiz(v, direccion, Cursor(1, Teclado.INICIO))
        raiz(v, direccion)
    }

    fun pestana(paso: Int) = pestanas.let { p -> abrir(p[(p.indexOf(pestana).coerceAtLeast(0) + paso).mod(p.size)]) }

    /** Cada sección se encuentra como se dejó. */
    fun raiz(v: Vista, direccion: Int = 1, donde: Cursor? = null) { pila.clear(); if (v is Vista.Asistente) recuerdos.remove(v); cambiarVista(v, donde, direccion, true) }

    fun ir(v: Vista) {
        apilar()
        // Las listas de juegos recuerdan el último que se miró; las páginas empiezan por arriba.
        cambiarVista(v, if (v is Vista.Carpeta) null else Cursor(), 1)
    }

    fun marcarFavorito(j: Juego) {
        val quitar = j.id in ajustes.favoritos
        sonar(Toque.ACEPTAR)
        cambiar { copy(favoritos = if (quitar) favoritos - j.id else favoritos + j.id) }
        avisar(if (quitar) "Quitado de favoritos" else "Añadido a favoritos")
        // Al quitar el último desde la propia lista de favoritos, la lista desaparece.
        if ((vista as? Vista.Carpeta)?.let { !existe(it) } == true) raiz(Vista.Inicio, -1)
        compartirPronto()
    }

    /** Botón Y: lo que se puede hacer con lo que está elegido. */
    fun opciones() {
        (vista as? Vista.Info)?.let { sonar(Toque.ACEPTAR); return ir(Vista.Lista("juego", it.juego)) }
        val (zona, i) = zonaActual() ?: return
        val v = when (zona) {
            Z_CONSOLAS, Z_FICHAS -> carpetas.getOrNull(i)?.let { Vista.Lista("consola", it.id) }
            Z_APPS -> appsDe(vista).getOrNull(i)?.let { Vista.Lista("laapp", it.paquete) }
            Z_EQUIPOS -> fichasDe(vista).getOrNull(i)?.pagina
            else -> (juegoDestacado() ?: juegoFicha)?.let { mirarGuias(it); Vista.Lista("juego", it.id) }
        } ?: return sonar(Toque.TOPE)
        sonar(Toque.ACEPTAR)
        ir(v)
    }

    /** La vista de la que se viene es la ficha del mismo juego. */
    val vieneDeFicha: Boolean get() = pila.lastOrNull() is Vista.Ficha

    fun intercambiar() = cambiar { copy(intercambiar = !intercambiar) }

    /** De carátulas a lista y al revés, solo en esta consola. */
    fun cambiarVista(consola: String) = cambiar {
        val nueva = if (enLista(consola)) VistaJuegos.CUADRICULA else VistaJuegos.LISTA
        copy(vistaConsola = if (nueva == vistaJuegos) vistaConsola - consola else vistaConsola + (consola to nueva))
    }

    fun ponerRejilla(consola: String, columnas: Int? = null, filas: Int? = null) = cambiar {
        val a = rejillaConsola[consola] ?: listOf(columnasJuegos, filasJuegos)
        val nueva = listOf(columnas ?: a[0], filas ?: a[1])
        copy(rejillaConsola = rejillaConsola + (consola to nueva))
    }

    // Jugar

    private var lanzando = false

    /** El servicio de AYN lo sabe seguro. Sin él, pasadas unas horas lo normal es que Android ya lo haya cerrado. */
    private fun sigueAbierto(paquete: String, j: Juego): Boolean = Consola.vivo(paquete) ?: (System.currentTimeMillis() - (ajustes.historial[j.id]?.ultima ?: 0) < 6 * 3_600_000L)

    /** El último juego abierto con cada emulador, por paquete. Volver a él no lo reinicia. */
    private var abiertos by mutableStateOf<Map<String, String>>(emptyMap())

    /** El juego que se está abriendo: tapa la interfaz con su arte hasta que aparece. */
    var abriendo by mutableStateOf<Juego?>(null)
        private set

    /** El juego del que se acaba de volver y la pantalla en la que estaba: su arte se recoge antes de dejar ver la interfaz. */
    var vuelta by mutableStateOf<Pair<Juego, Int>?>(null)
        private set

    /** El arte que pasa de una pantalla a la otra al abrir ese juego o al volver de él. Nulo si no cambia de pantalla. */
    internal var cruce by mutableStateOf<com.bisel.launcher.ui.Cruce?>(null)
        private set

    fun vueltaHecha() { vuelta = null; cruce = null }

    /** Hasta cuándo se deja leer lo que se ha jugado antes de avisar de otra cosa. */
    private var jugadoHasta = 0L

    /** Nada se mueve, lo diga Bisel o lo diga Android: no hay movimiento al que esperar. */
    private val quieto: Boolean get() = ajustes.ritmo == Ritmo.NINGUNO || sistema.sinAnimaciones

    /** [seguro]: ya se ha preguntado si se puede cerrar lo que hubiera abierto. */
    fun jugar(juego: Juego, deNuevo: Boolean = false, seguro: Boolean = false) {
        if (juego.consola == "ps5") return jugarPs5(juego)
        // Desde una lista, lo que no está en la consola se enseña antes de descargarlo.
        if (juego.remoto != null && vista !is Vista.Ficha && vista !is Vista.Info) return verFicha(juego)
        if (juego.remoto != null) { descargas.de(juego.remoto!!)?.takeIf { it.fallo == null }?.let { verDescarga(it.id) } ?: descargar(juego); return }
        val suApp = if (juego.consola == Consolas.ANDROID) app(juego.ruta) ?: return avisar("${juego.titulo} ya no está instalado") else null
        val i = emulador(juego)
        if (i == null && suApp == null) {
            return paso(juego).orden()
        }
        val paquete = i?.paquete ?: juego.ruta
        if (lanzando) return
        // Abrir otro juego en el mismo emulador cierra el que hubiera, con lo que no se haya guardado dentro.
        val abierto = (if (i != null) abiertos[paquete]?.let { porId[it] } else null)?.takeIf { sigueAbierto(paquete, it) }
        if (!seguro && abierto != null && (deNuevo || abierto.id != juego.id)) {
            return if (deNuevo) preguntar("¿Empezar ${juego.titulo} de nuevo?", "Lo que no hayas guardado dentro del juego se perderá.", "Empezar de nuevo") { jugar(juego, true, true) }
            else preguntar("¿Cerrar ${abierto.titulo}?", "Lo que no hayas guardado dentro del juego se perderá.", "Cerrar y abrir ${juego.titulo}") { jugar(juego, deNuevo, true) }
        }
        lanzando = true
        repositorio.urgir()
        val quieto = quieto
        cruce = if (doble && !quieto) com.bisel.launcher.ui.Cruce.abrir(juego, pantallaDeJuego(juego)) else null
        com.bisel.launcher.ui.Recuerdo.cruzado = cruce != null
        abriendo = juego
        val empezado = SystemClock.uptimeMillis()
        val pantalla = pantallaDe(destino(juego))
        val perfil = ajustes.perfiles[juego.id] ?: ajustes.perfiles["consola:" + juego.consola]
        val seguir = !deNuevo && seguir(juego)
        ambito.launch {
            try {
                // Si había otro juego abierto, su tiempo y su partida se guardan antes.
                sincronia.recordada()?.let { cerrar(it) }
                // Un juego congelado no se movería al volver a él.
                if (Consola.disponible && seguir) withContext(Dispatchers.IO) { Consola.congelar(paquete, false) }
                val a = ajustes
                // La foto de las partidas se hace antes de abrir el juego. Si falla, se juega igual.
                val guardada = withContext(Dispatchers.IO) {
                    val regla = i?.emulador?.partidas
                    val sitios = if (i == null || regla == null || i.emulador.tarjetaComun) null else runCatching { sincronia.sitios(i, juego, a) }.getOrNull()
                    val fotos = sitios?.let { s -> runCatching { sincronia.fotos(s.raices) }.getOrNull() }
                    val anterior = perfil?.takeIf { Consola.disponible }?.let { Consola.leer().also { _ -> Consola.aplicar(it) } }
                    SesionGuardada(
                        juego.id, pantalla, System.currentTimeMillis(), paquete, sistema.encendidos(), SystemClock.uptimeMillis(),
                        fotos, sitios?.ausentes ?: emptyList(), anterior, seguir
                    ).also(sincronia::recordar)
                }
                val preparado = SystemClock.uptimeMillis() - empezado
                val falta = (if (quieto) Ritmo.NINGUNO else a.ritmo).faltaParaLanzar(preparado, cruce != null)
                if (falta > 0) delay(falta)
                android.util.Log.i("Bisel", "Abrir: preparado en $preparado ms, a la vista $falta ms más")
                (if (i != null) sistema.lanzar(i, juego, pantalla, seguir, quieto) else sistema.abrir(suApp!!, pantalla, quieto)).onSuccess {
                    sesion = Sesion(juego, pantalla, guardada.inicio, paquete)
                    pausado = false
                    mirarGuias(juego)
                    if (doble && ajustes.panelJuego) { raiz(VISTA_JUEGO); leerControles() }
                    if (ajustes.encima != Encima.NO) sistema.encima(true)
                    if (i != null) abiertos = abiertos + (paquete to juego.id)
                    cambiar { copy(historial = historial + (juego.id to (historial[juego.id] ?: Registro(0, 0)).copy(ultima = guardada.inicio))) }
                }.onFailure {
                    sincronia.olvidar(guardada)
                    guardada.anterior?.let { p -> ambito.launch(Dispatchers.IO) { Consola.aplicar(p) } }
                    abriendo = null
                    sonar(Toque.ERROR)
                    preguntar(Dialogo("No se ha podido abrir", if (i != null) "${nombre(i)} no ha aceptado ${juego.titulo}: ${it.message ?: "no dice por qué"}." else "Android no ha dejado abrir ${juego.titulo}.", listOfNotNull("Cerrar" to {}, "Reintentar" to { jugar(juego, deNuevo, true) }, if (emuladores(juego).size > 1) "Otro emulador" to { ir(Vista.Lista("juego", juego.id)) } else null), 1))
                }
            } finally {
                lanzando = false
                // Mientras el emulador aparece, el arte sigue tapando la interfaz.
                if (abriendo != null) ambito.launch { delay(2_500); if (abriendo?.id == juego.id) abriendo = null }
            }
        }
    }

    private fun descargar(j: Juego) {
        val r = j.remoto ?: return
        if (ajustes.raices.isEmpty()) { avisar("Elige antes la carpeta donde guardas las ROMs"); elegirCarpetaDeRoms(); return }
        descargas.choca(r)?.let { otra -> return preguntar(Dialogo("Ya se está trayendo otro ${otra.archivo}", "Viene de ${otra.procede}. En una carpeta no caben dos con el mismo nombre. Espera a que termine o quítalo, y vuelve a pedir este.", listOf("Cerrar" to {}, "Ver descarga" to { verDescarga(otra.id) }))) }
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
            for (n in pila.indices) if (pila[n] == Vista.Ficha(viejo)) pila[n] = Vista.Ficha(nuevo)
            recuerdos.values.forEach { s -> s.elegidos.entries.forEach { e -> if (e.value.first == viejo) e.setValue(nuevo to e.value.second) } }
        }
    }

    // Carpeta de red

    fun samba(): Samba? = Samba.partes(secretos["red.direccion"])?.let { Samba(it.first, it.second, secretos["red.usuario"], secretos["red.clave"]) }

    val red = CarpetaDeRed(ambito, ::samba) { avisar(explicar(it), true) }

    fun abrirRed(ruta: String) {
        ir(Vista.Lista("red", ruta))
        red.leer(ruta)
    }

    /** Las carpetas del servidor de antes no están en el nuevo: B no vuelve a ellas. */
    fun conectarRed(direccion: String, usuario: String, clave: String) {
        secretos["red.direccion"] = direccion
        secretos["red.usuario"] = usuario
        secretos["red.clave"] = clave
        while (pila.lastOrNull().let { it is Vista.Lista && it.id == "red" }) pila.removeLast()
        abrirRed(Samba.partes(direccion)!!.third)
    }

    /** La consola se deduce de la carpeta en la que está el archivo o de su extensión. */
    fun copiarDeRed(v: CarpetaDeRed.Visto, archivos: List<Samba.Entrada>) {
        if (ajustes.raices.isEmpty()) return avisar("Elige antes la carpeta donde guardas las ROMs")
        val deCarpeta = v.ruta.split('/').reversed().firstNotNullOfOrNull { Consolas.porCarpeta(it) }
        var n = 0
        val iguales = ArrayList<Pair<Descarga, Descarga>>()
        archivos.forEach { a ->
            val consola = (deCarpeta ?: Consolas.porExtensionExclusiva(a.nombre.substringAfterLast('.')))?.id ?: return@forEach
            val d = red.descarga(v, a, consola)
            // Una que ya está en la cola puede llevar otro nombre: se queda como esté.
            if (descargas.de(d.id) == null) descargas.choca(d)?.let { iguales += d to it; return@forEach }
            n++
            descargas.pedir(descargas.de(d.id) ?: d, ajustes.raices, ::avisar)
        }
        if (n > 0 || iguales.isEmpty()) avisar(if (n == 0) "No sé de qué consola es. Ponlo en una carpeta con su nombre." else if (n == 1) "Copiando ${archivos.first { a -> iguales.none { it.first.archivo == a.nombre } }.nombre}" else "Copiando $n archivos")
        if (iguales.isEmpty()) return
        val (una, otra) = iguales.first()
        fun todas() = iguales.forEach { (d, _) -> descargas.pedir(descargas.conOtroNombre(d), ajustes.raices, ::avisar) }
        if (iguales.size == 1) preguntar("¿Guardar también este ${una.archivo}?", "Ya hay otro con ese nombre en la cola. Viene de ${otra.procede}. Este se guardaría como ${descargas.conOtroNombre(una).archivo}.", "Guardar los dos", "Dejar solo el otro", ::todas)
        else preguntar("¿Guardar también los ${iguales.size} que se llaman igual?", "Ya hay otros con esos nombres en la cola. Estos se guardarían con un número detrás.", "Guardar todos", "Dejar solo los otros", ::todas)
    }

    fun pantallaDeJuego(j: Juego): Int = pantallaDe(destino(j))

    private fun pantallaDe(d: Destino): Int = if (d == Destino.ABAJO) segunda ?: Display.DEFAULT_DISPLAY else Display.DEFAULT_DISPLAY

    /** Pantallas en las que se está viendo Bisel. */
    private val delante = HashSet<Int>()
    private val cerrando = HashSet<Long>()

    /** Última vez que otra app se puso delante. */
    private var salida = 0L

    fun alSalir(pantalla: Int) {
        salida = System.currentTimeMillis()
        repositorio.urgir()
        delante -= pantalla
        // Bisel aún se ve mientras el emulador termina de entrar: si el arte se quitara ya, la lista asomaría un instante.
        if (pantalla == sesion?.pantalla) abriendo?.let { j -> ambito.launch { delay(600); if (abriendo?.id == j.id) abriendo = null } }
    }

    /** La actividad de esa pantalla ha vuelto a primer plano: el juego ha terminado. */
    fun alVolver(pantalla: Int) {
        delante += pantalla
        mirarDia()
        actualizarSistema()
        if (!lanzando) abriendo = null
        val s = sincronia.recordada() ?: return run { if (sesion?.pantalla == pantalla) dejarDeJugar() }
        // La pantalla en la que se abrió puede haber dejado de existir.
        // Al despertar, la otra puede existir y seguir apagada un momento: la partida continúa.
        if (s.pantalla != pantalla && sistema.existePantalla(s.pantalla)) return
        // Antes de dibujar nada: si no, la interfaz se vería un momento antes que el arte.
        if (System.currentTimeMillis() - s.inicio >= 3_000 && !quieto) {
            val j = porId[s.juego]
            cruce = j?.takeIf { doble }?.let { com.bisel.launcher.ui.Cruce.volver(it, pantalla) }
            vuelta = j?.let { it to pantalla }
        }
        ambito.launch {
            // Algunos emuladores pasan un instante por aquí al abrirse. Si a los 3 segundos sigue Bisel, no ha llegado a abrirse.
            val falta = 3_000 - (System.currentTimeMillis() - s.inicio)
            if (falta in 1..3_000) {
                delay(falta)
                if (pantalla !in delante || sincronia.recordada()?.inicio != s.inicio) return@launch
                if (sesion?.inicio == s.inicio) dejarDeJugar()
                if (!s.seguida) abiertos = abiertos - s.paquete
                sincronia.olvidar(s)
                s.anterior?.let { withContext(Dispatchers.IO) { Consola.aplicar(it) } }
            } else cerrar(s, true)
        }
    }

    private suspend fun esperar(listo: () -> Boolean) { withTimeoutOrNull(20_000) { while (!listo()) delay(150) } }

    /** Apunta el tiempo jugado y mira si ha cambiado la partida. La subida a RomM sigue después por su cuenta. */
    private suspend fun cerrar(s: SesionGuardada, /** Se acaba de volver del juego. */ avisa: Boolean = false) {
        if (!cerrando.add(s.inicio)) return
        try {
            if (sesion?.inicio == s.inicio) dejarDeJugar()
            // Si la consola se ha apagado con el juego abierto, no se sabe cuánto se jugó.
            val minutos = if (s.encendido == sistema.encendidos()) ((SystemClock.uptimeMillis() - s.despierta) / 60_000).toInt().coerceAtLeast(0) else 0
            if (!s.contada) {
                cambiar { copy(historial = historial + (s.juego to (historial[s.juego] ?: Registro(0, 0)).let { r -> r.copy(ultima = System.currentTimeMillis(), minutos = r.minutos + minutos) })) }
                if (minutos > 0) { diario = diario.sesion(LocalDate.now(), LocalTime.now().toSecondOfDay() / 60, s.juego, minutos); almacen.guardarDiario(diario) }
                if (avisa && minutos > 0) { avisar("Has jugado ${com.bisel.launcher.ui.duracion(minutos)}"); jugadoHasta = SystemClock.uptimeMillis() + 2_500 }
                // Si Android cierra Bisel antes de terminar, el tiempo no se cuenta dos veces. Y no se da por contado sin estar en el disco.
                repositorio.confirmar()
                withContext(Dispatchers.IO) { if (sincronia.recordada()?.inicio == s.inicio) sincronia.recordar(s.copy(contada = true)) }
            }
            s.anterior?.let { withContext(Dispatchers.IO) { Consola.aplicar(it) } }
            // Android puede haber cerrado Bisel mientras se jugaba: hay que esperar a que vuelva a tener sus listas.
            esperar { apps.isNotEmpty() }
            if (!s.juego.startsWith(Consolas.ANDROID + ":")) esperar { locales.any { it.id == s.juego } || !buscando }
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

    /** Quita lo que solo tiene sentido con el juego abierto y vuelve a la ficha desde la que se abrió. */
    private fun dejarDeJugar() {
        val j = sesion?.juego
        if (pausado) sesion?.paquete?.let { p -> ambito.launch(Dispatchers.IO) { Consola.congelar(p, false) } }
        pausado = false
        sesion = null
        sistema.encima(false)
        if (pestana == Pestana.JUGANDO || vista == VISTA_JUEGO) { raiz(Vista.Inicio, -1); if (j != null) verFicha(j) } else (vista as? Vista.Ficha)?.let { if (it.juego == j?.id) poner(Cursor()) }
    }

    // Elegir por ti

    var propuesta by mutableStateOf<Propuesta?>(null)
        private set
    var rato by mutableStateOf(Rato.HORA)
        private set
    var ganas by mutableStateOf(Ganas.LO_QUE_SEA)
        private set
    /** Categoría de la que se elige. Nulo: de todas. */
    var deCual by mutableStateOf<String?>(null)
        private set
    private val propuestos = LinkedHashSet<String>()

    fun ponme(categoria: String?) {
        deCual = categoria
        propuestos.clear()
        ganas = Ganas.LO_QUE_SEA
        ir(PONME)
        otra()
    }

    fun otra(r: Rato = rato, g: Ganas = ganas, de: String? = deCual) {
        if (r != rato || g != ganas || de != deCual) propuestos.clear()
        rato = r; ganas = g; deCual = de
        val lista = (if (de == null) visibles else todas.firstOrNull { it.id == de }?.juegos ?: visibles).filter { it.remoto == null }
        val todos = lista.map { j -> val h = ajustes.historial[j.id]; val d = datos(j); Candidato(j.id, h?.total ?: 0, h?.ultima ?: 0, d?.dura, j.id in ajustes.favoritos, d?.generos ?: emptyList()) }
        propuesta = Elegir.proponer(todos, r, g, System.currentTimeMillis(), propuestos)?.also { propuestos += it.id; if (propuestos.size >= todos.size) propuestos.clear() }
    }

    // Diario

    var diario by mutableStateOf(almacen.leerDiario())
        private set
    /** Días que se están viendo en Tu tiempo. Cero: siempre. */
    var periodo by mutableStateOf(7)

    // Manuales y guías

    /** Los del último juego que se ha mirado. */
    private var guias by mutableStateOf<Pair<String, List<File>>>("" to emptyList())
    var leyendo by mutableStateOf<Leyendo?>(null)
        private set

    fun guiasDe(j: Juego): List<File> = if (guias.first == j.id) guias.second else emptyList()

    fun mirarGuias(j: Juego) { ambito.launch { val l = withContext(Dispatchers.IO) { if (acceso) Guias.de(j) else emptyList() }; guias = j.id to l } }

    fun leer(j: Juego, f: File) {
        ambito.launch {
            val d = withContext(Dispatchers.IO) { runCatching { Documento(f) }.getOrNull() }
            if (d == null || d.paginas == 0) { d?.close(); return@launch avisar("No se puede abrir ese archivo") }
            leyendo?.documento?.let { viejo -> launch(Dispatchers.IO) { viejo.close() } }
            leyendo = Leyendo(j, d, ajustes.lecturas[f.path] ?: Lectura())
            ir(Vista.Leer(j.id))
        }
    }

    fun ampliarLectura(paso: Int) { sonar(if (leyendo?.ampliar(paso) == true) Toque.MOVER else Toque.TOPE) }

    /** La página entera de un vistazo y, al repetir, a todo el ancho. */
    fun lecturaEntera() = ampliarLectura(if ((leyendo?.tamano ?: 100) == Leyendo.TAMANOS.first()) 3 else -9)

    private fun guardarLectura() { leyendo?.let { l -> cambiar { copy(lecturas = lecturas + (l.documento.archivo.path to l.lectura)) } } }

    fun traerManual(j: Juego) {
        avisar("Buscando el manual")
        ambito.launch {
            runCatching { biblioteca.traerManual(j, ajustes) }.onSuccess { f -> if (f == null) avisar("Ninguna de tus fuentes tiene su manual") else { mirarGuias(j); leer(j, f) } }
                .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; avisar(explicar(it), true) }
        }
    }

    fun anadirGuia(j: Juego) = explorar(Exploracion("Añadir una guía", "Un PDF o un archivo de texto. Bisel guarda una copia con el juego.", Guias.EXTENSIONES) { f ->
        ambito.launch { runCatching { biblioteca.anadirGuia(j, f) }.onSuccess { avisar("Guía añadida") }.onFailure { avisar(explicar(it), true) }; mirarGuias(j) }
    })

    fun quitarGuia(j: Juego, f: File) { ambito.launch { withContext(Dispatchers.IO) { f.delete() }; cambiar { copy(lecturas = lecturas - f.path) }; mirarGuias(j) } }

    // Controles de la consola

    /** El juego está congelado: no gasta procesador ni gráfica hasta que se reanude. */
    var pausado by mutableStateOf(false)
        private set

    fun pausar() {
        val p = sesion?.paquete ?: return
        val quiero = !pausado
        ambito.launch { if (withContext(Dispatchers.IO) { Consola.congelar(p, quiero) }) pausado = quiero else avisar("La consola no ha querido pausar el juego") }
    }

    /** Valores que tiene ahora la consola, por clave. Vacío si no es de AYN. */
    var controles by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    fun leerControles() { volumen = sistema.volumen; brillo = sistema.brillo.leer(); if (Consola.disponible) ambito.launch { controles = withContext(Dispatchers.IO) { Consola.estado() } } }

    /** Cambia algo de la consola y vuelve a leerlo, por si no lo ha aceptado. */
    fun controlar(tarea: () -> Unit) { ambito.launch { withContext(Dispatchers.IO) { runCatching(tarea) }; controles = withContext(Dispatchers.IO) { Consola.estado() } } }

    /** Botón de AYN durante un juego: los mandos pasan al panel de Bisel y, al repetirlo, vuelven al juego. */
    fun botonAyn() {
        val s = sesion ?: return
        if (!ajustes.botonAyn || !doble) return
        val c = Consola.controles.first { it.id == "foco" }
        val enPanel = Consola.valor(c, controles) == (if (s.pantalla == Display.DEFAULT_DISPLAY) "2" else "1")
        controlar { Consola.poner(c, if (enPanel) (if (s.pantalla == Display.DEFAULT_DISPLAY) "1" else "2") else (if (s.pantalla == Display.DEFAULT_DISPLAY) "2" else "1"), controles) }
    }

    /** Con el juego en la otra pantalla: los mandos vuelven a él. */
    fun volverAlJuego() {
        val s = sesion ?: return
        sonar(Toque.VOLVER)
        controlar { Consola.poner(Consola.controles.first { it.id == "foco" }, if (s.pantalla == Display.DEFAULT_DISPLAY) "1" else "2", controles) }
    }

    fun cerrarJuego() {
        val s = sesion ?: return
        preguntar("¿Cerrar ${s.juego.titulo}?", "Lo que no hayas guardado dentro del juego se perderá.", "Cerrar el juego") {
            ambito.launch {
                if (!withContext(Dispatchers.IO) { sistema.cerrar(s.paquete) }) return@launch avisar("Android no deja cerrarlo desde aquí", true)
                abiertos = abiertos - s.paquete
                sincronia.recordada()?.let { cerrar(it) } ?: dejarDeJugar()
            }
        }
    }

    /** El de los juegos. Aquí, para que la lista se entere al cambiarlo. */
    var volumen by mutableStateOf(0)
        private set

    fun ponerVolumen(v: Int) { sistema.volumen = v; volumen = sistema.volumen }

    fun capturar() {
        avisar("Haciendo la captura")
        ambito.launch {
            val f = withContext(Dispatchers.IO) { runCatching { sistema.capturaDoble() }.getOrNull() }
            avisar(if (f == null) "No se ha podido hacer la captura" else "Guardada en Capturas: ${f.name}")
        }
    }

    fun pasarDePantalla() {
        val s = sesion ?: return
        val otra = if (s.pantalla == Display.DEFAULT_DISPLAY) segunda ?: return else Display.DEFAULT_DISPLAY
        ambito.launch {
            val hecho = withContext(Dispatchers.IO) { Consola.mover(s.paquete, otra) }
            if (!hecho) return@launch avisar("La consola no ha querido mover el juego")
            sesion = s.copy(pantalla = otra)
            withContext(Dispatchers.IO) { sincronia.recordada()?.let { sincronia.recordar(it.copy(pantalla = otra)) } }
            if (ajustes.encima != Encima.NO) { sistema.encima(false); delay(400); sistema.encima(true) }
        }
    }

    /** Sin este permiso, Android no enseña el aviso con el que se ajustan los datos ni el de las descargas. */
    var pedirAvisos: () -> Unit = {}
    var pedirBluetooth: () -> Unit = {}
    /** Android deja a Bisel saber qué hay conectado por Bluetooth. */
    var veBluetooth by mutableStateOf(false)

    /** Activa los datos sobre el juego. Dibujar encima de otras apps pide un permiso aparte. */
    fun ponerEncima(e: Encima) {
        cambiar { copy(encima = e) }
        if (e == Encima.NO) return
        pedirAvisos()
        if (sistema.puedeEncima()) return
        ambito.launch {
            if (withContext(Dispatchers.IO) { sistema.permitirEncima() }) { if (sesion != null) sistema.encima(true); return@launch }
            avisar("Permite a Bisel mostrarse sobre otras apps y vuelve")
            sistema.pedirEncima()
        }
    }

    // Partidas

    /** Juegos con una partida en RomM más nueva que la que vio esta consola. */
    private var otras by mutableStateOf<Set<String>>(emptySet())

    fun hayOtraPartida(j: Juego) = ajustes.partidas[j.id]?.conflicto == true || j.id in otras

    /** Un juego, una operación: si dos subidas se cruzaran, la vieja podría quedar como la más reciente. */
    private val turnos = Turnos { Mutex() }

    private suspend fun subirSola(i: Instalado, j: Juego) = turnos.con(j.id) { it.withLock {
        if (!ajustes.partidasSolas || ajustes.partidas[j.id]?.emulador != i.emulador.id) return@withLock
        withContext(Dispatchers.IO) { runCatching { if (sincronia.impedimento(i, j, ajustes) == null) sincronia.sincronizar(i, j, ajustes, Sincronia.Orden.AUTOMATICO) else null } }
            .onSuccess { r -> r?.let { terminado(j, it) } }.onFailure { avisar("Partida sin subir: ${explicar(it)}") }
    } }

    /** Emuladores que se ha pedido cerrar a mano. */
    private val cerradosAMano = HashSet<String>()

    /**
     * Un emulador abierto conserva la partida vieja en memoria y la escribiría encima de la nueva. Bisel lo
     * cierra; si Android no le deja, pide que se cierre y espera a que se vuelva a pulsar.
     */
    private suspend fun cerrarEmulador(i: Instalado): Boolean {
        // Aunque Bisel no lo haya abierto, puede estarlo: si no se puede cerrar desde aquí, se avisa siempre una vez.
        val hecho = withContext(Dispatchers.IO) { sistema.cerrar(i.paquete) }
        if (!hecho && cerradosAMano.add(i.paquete)) {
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
        val espera = jugadoHasta - SystemClock.uptimeMillis()
        if (espera > 0) ambito.launch { delay(espera); avisar(r.texto) } else avisar(r.texto)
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
            turnos.con(j.id) { it.withLock { withContext(Dispatchers.IO) { runCatching { sincronia.sincronizar(i, j, ajustes, orden) } }.onSuccess { terminado(j, it) }.onFailure { avisar(explicar(it), true) } } }
            mirarPartida(j)
        }
    }

    fun recuperarCopia(j: Juego, f: File) {
        val i = emulador(j) ?: return avisar("Falta el emulador")
        ambito.launch {
            if (!cerrarEmulador(i)) return@launch
            turnos.con(j.id) { it.withLock { withContext(Dispatchers.IO) { runCatching { sincronia.recuperar(i, j, ajustes, f) } }.onSuccess { avisar("Copia recuperada") }.onFailure { avisar(explicar(it), true) } } }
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
            // Un acuerdo apuntado sin que lo de aquí esté en el disco haría pasar por borrado lo que falte tras un cierre, y se borraría en todas.
            if (repositorio.confirmar()) withContext(Dispatchers.IO) { sincronia.acordado(nuevo) }
            if (decirlo) avisar("Favoritos y tiempos al día")
        }.onFailure { if (decirlo) avisar(explicar(it), true) }
    }

    // Imágenes

    var consulta by mutableStateOf("")
        private set

    fun abrirImagenes(j: Juego) { consulta = j.titulo; verImagenes(Vista.Imagenes(j.id, false, Arte.PORTADA), true) }

    fun abrirImagenes(consola: String) { consulta = ""; verImagenes(Vista.Imagenes(consola, true, Arte.PORTADA), true) }

    /** Una app, contada como un juego de Android: así se le ponen imágenes con las mismas herramientas. */
    fun comoJuego(a: AppInstalada) = Juego("${Consolas.ANDROID}:${a.paquete}", a.nombre, Consolas.ANDROID, a.paquete)

    /** Sitio del que se quieren ver las imágenes. Vacío: todos. */
    var sitio by mutableStateOf("")
        private set
    val sitios by derivado { todosHallazgos.map { it.fuente.substringBefore(',') }.distinct() }

    fun otroSitio(paso: Int) {
        val l = listOf("") + sitios
        sitio = l[(l.indexOf(sitio) + paso).mod(l.size)]
        sonar(Toque.SECCION)
        recolocar()
    }

    /** Modelos 3D que se han encontrado para una consola. */
    var modelos by mutableStateOf<List<com.bisel.nucleo.Modelo3d>>(emptyList())
        private set

    fun buscarModelos(consola: String, texto: String) {
        if (secretos["sketchfab.clave"].isEmpty()) return escribir("Clave de Sketchfab", "Cuenta gratuita. En sketchfab.com: Settings, Password & API, API token. Desde el móvil se pega con el código.", secreto = true, recorta = true) { c -> if (c.isNotEmpty()) { secretos["sketchfab.clave"] = c; buscarModelos(consola, texto) } }
        probar("Buscando modelos", { val l = com.bisel.nucleo.Sketchfab(secretos["sketchfab.clave"]).buscar(texto); ambito.launch(Dispatchers.Main) { modelos = l }; if (l.isEmpty()) throw FalloRed("No hay modelos que se puedan bajar con ese nombre"); "${l.size} modelos" }, "Sketchfab") { ir(Vista.Lista("modelos", consola)) }
    }

    fun ponerModelo(consola: String, m: com.bisel.nucleo.Modelo3d) {
        avisar("Bajando ${m.nombre}")
        ambito.launch {
            runCatching { biblioteca.ponerModelo(consola, m.credito) { f -> com.bisel.nucleo.Sketchfab(secretos["sketchfab.clave"]).bajar(m, f) { h, t -> ambito.launch { bajandoModelo = if (t > 0) h.toFloat() / t else 0f } } } }
                .onSuccess { avisar("Modelo puesto"); if (vista == Vista.Lista("modelos", consola)) volver() }
                .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; if ((it as? FalloRed)?.codigo == 401) secretos["sketchfab.clave"] = ""; avisar(explicar(it), true) }
            bajandoModelo = null
        }
    }

    var bajandoModelo by mutableStateOf<Float?>(null)
        private set

    fun modeloPropio(consola: String) = explorar(Exploracion("Un modelo 3D", "Un archivo .glb. Bisel guarda una copia.", setOf("glb")) { f ->
        ambito.launch { runCatching { biblioteca.ponerModelo(consola, f.name) { f.copyTo(it, true) } }.onSuccess { avisar("Modelo puesto") }.onFailure { avisar(explicar(it), true) } }
    })

    fun cargarPaquete(arte: Arte?) = explorar(Exploracion("Cargar un paquete", "Un .zip, o cualquier archivo de la carpeta del paquete: se usa todo lo que haya con él.", setOf("zip", "json") + IMAGENES + "gif") { f ->
        leerPaquete(if (f.extension.equals("zip", true)) f else f.parentFile ?: f, arte)
    })

    /** Temas de Cocoon y colecciones de iiSU que ya están en esta consola. */
    var paquetesCerca by mutableStateOf<List<Pair<String, File>>>(emptyList())
        private set

    fun buscarPaquetes() {
        ambito.launch {
            paquetesCerca = withContext(Dispatchers.IO) {
                val sd = android.os.Environment.getExternalStorageDirectory()
                val medios = File(sd, "Android/media")
                val iisu = File(medios, "com.iisulauncher/iiSULauncher/assets").takeIf { it.isDirectory }
                val sitios = sd.listFiles { d -> d.isDirectory && d.name != "Android" && d.name != "Bisel" }.orEmpty().toList() + medios.listFiles { d -> "cocoon" in d.name }.orEmpty().flatMap { d -> listOf(d) + d.listFiles { x -> x.isDirectory }.orEmpty() }
                listOfNotNull(iisu?.let { "Lo que tienes en iiSU" to it }) + sitios.flatMap { File(it, "themes").listFiles { t -> File(t, "theme.json").isFile }.orEmpty().toList() }.take(20).map { it.name to it }
            }
        }
    }

    private var leyendoPaquete: Job? = null

    fun leerPaquete(f: File, arte: Arte?) {
        if (leyendoPaquete?.isActive == true) return avisar("Todavía se está cargando otro paquete")
        ambito.launch {
            val t = if (arte != null) null else runCatching { withContext(Dispatchers.IO) { com.bisel.nucleo.PaqueteImagenes.conTema(f) { x -> x?.let { listOf(it.nombre, it.autor, it.modo ?: "", it.acento, it.principal != null || it.externo != null, it.sonidos.keys.count { n -> n in Sonidos.nombres }) } } } }.getOrNull()
            if (t == null) return@launch ponerPaquete(f, arte, null)
            val trae = listOfNotNull("imágenes de consolas", "fondos de pantalla".takeIf { t[4] == true }, "sonidos".takeIf { t[5] != 0 }, "color de acento".takeIf { t[3] != null })
            preguntar(Dialogo("${t[0]}", (if (t[1] != "") "Tema de Cocoon, de ${t[1]}. " else "Tema de Cocoon. ") + "Puede traer ${trae.joinToString(", ")}. Lo que solo entiende Cocoon, como sus marcos, no se usa.",
                listOf("Solo imágenes" to { ponerPaquete(f, null, null) }, "Todo" to { ponerPaquete(f, null, t) })))
        }
    }

    private fun ponerPaquete(f: File, arte: Arte?, tema: List<Any?>?) {
        leyendoPaquete = ambito.launch {
            avisar("Leyendo el paquete")
            bajandoModelo = 0f
            try {
                val p = biblioteca.ponerPaquete(f, arte, ajustes.oscuro, soloApps.map(::comoJuego), juegos) { i, n -> ambito.launch { if (bajandoModelo != null) bajandoModelo = i.toFloat() / n.coerceAtLeast(1) } }
                if ((p.consolas[Arte.ICONO] ?: 0) > 0) cambiar { copy(imagenConsolas = ImagenConsola.ICONO) }
                if (tema != null) {
                    val (abajo, arriba) = biblioteca.ponerTema(f)
                    cambiar {
                        var a = this
                        (tema[3] as? Int)?.let { a = a.copy(acento = Acento.PROPIO, acentoPropio = it) }
                        when (tema[2]) { "LIGHT" -> a = a.copy(oscuro = false); "OLED" -> a = a.copy(oscuro = true, tono = Tono.PURO); "DARK" -> a = a.copy(oscuro = true) }
                        val principal = abajo ?: arriba
                        if (principal != null) a = a.copy(fondo = Fondo.IMAGEN, fondoArriba = (if (doble) arriba ?: principal else principal).absolutePath, fondoAbajo = principal.absolutePath, fondoPequena = null)
                        a
                    }
                    if (tema[5] != 0) alCambiarSonidos()
                }
                val c = p.consolas.values.sum()
                val partes = listOfNotNull(if (c > 0) "$c de consolas" else null, if (p.juegos > 0) "${p.juegos} juegos" else null, if (p.apps > 0) "${p.apps} apps" else null)
                if (partes.isNotEmpty()) avisar("Imágenes puestas: ${partes.joinToString(", ")}") else if (tema != null) avisar("Tema puesto") else avisar("Ningún archivo se llama como una consola, un juego o una app de aquí", true)
            } catch (x: kotlinx.coroutines.CancellationException) { throw x } catch (x: Exception) { avisar(explicar(x), true) } finally { bajandoModelo = null }
        }
    }

    /** Lo pone la aplicación, que es quien carga los sonidos. */
    var alCambiarSonidos: () -> Unit = {}

    val sonidosPropios: Boolean get() = File(Biblioteca.publica, "sonidos").list()?.isNotEmpty() == true

    fun quitarSonidos() { File(Biblioteca.publica, "sonidos").deleteRecursively(); alCambiarSonidos(); avisar("Vuelven los sonidos de Bisel") }

    fun quitarModelo(consola: String) { ambito.launch { biblioteca.quitarModelo(consola); avisar("Modelo quitado") } }

    private var pidiendoImagenes: Job? = null

    /** Pregunta a todos los sitios. Cada uno añade lo suyo cuando responde, sin mover lo que ya se ve. */
    private fun verImagenes(v: Vista.Imagenes, nueva: Boolean = false) {
        if (nueva) ir(v) else vista = v
        todosHallazgos = emptyList()
        if (nueva) sitio = ""
        buscandoImagenes = true
        pidiendoImagenes?.cancel()
        pidiendoImagenes = ambito.launch {
            // Al pasar deprisa por las clases no hace falta preguntar por todas.
            delay(if (nueva) 0 else 250)
            val sumar: (List<Hallazgo>) -> Unit = { l -> todosHallazgos = (todosHallazgos + l).distinctBy { it.url }.sortedBy { it.fuente.endsWith(CAPTURA) } }
            try {
                // Un PC o una PS5 tuyos: sin buscar nada, las imágenes de esa consola.
                val equipo = ajustes.equipos.firstOrNull { it.clave.isNotEmpty() && v.id.endsWith(":" + it.clave) }?.let { if (it.ps5) "ps5" else "pc" }
                val fallos = if (equipo != null) (if (consulta.isBlank()) biblioteca.imagenesConsola(equipo, v.arte, ajustes, visibles, sumar) else biblioteca.imagenesPorTexto(equipo, v.arte, consulta, ajustes, sumar)) else if (v.deConsola) (if (consulta.isBlank()) biblioteca.imagenesConsola(v.id, v.arte, ajustes, visibles, sumar) else biblioteca.imagenesPorTexto(v.id, v.arte, consulta, ajustes, sumar)) else juegoDe(v)?.let { biblioteca.imagenes(it, v.arte, consulta, ajustes, sumar) } ?: emptyList()
                fallos.firstOrNull()?.let(::avisar)
            } finally {
                if (vista == v) buscandoImagenes = false
            }
        }
    }

    private fun ponerImagen(h: Hallazgo) {
        val v = vista as? Vista.Imagenes ?: return
        cambiarImagen(v, "${v.arte.nombre}: cambio hecho") { j -> if (j == null) biblioteca.elegirConsola(v.id, v.arte, h) else biblioteca.elegir(j, v.arte, h) }
    }

    private fun cambiarImagen(v: Vista.Imagenes, hecho: String, tarea: suspend (Juego?) -> Unit) {
        val j = juegoDe(v)
        if (!v.deConsola && j == null) return
        ambito.launch {
            avisar("Guardando")
            runCatching { tarea(j) }.onSuccess { avisar(hecho) }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; avisar(explicar(it), true) }
        }
    }

    /** Los tres botones de abajo del selector de imágenes. */
    private fun pieImagenes(v: Vista.Imagenes, i: Int) = when (i) {
        0 -> if (v.deConsola || v.id.startsWith("${Consolas.ANDROID}:equipo")) escribir("Buscar imágenes", "Lo que quieras: el nombre de la consola en inglés, un juego, un personaje. Vacío, vuelve a las de la consola.", consulta) { t -> consulta = t; verImagenes(v) } else escribir("Buscar imágenes", "Escribe el título como aparece en la caja.", consulta) { t -> consulta = t.ifEmpty { juegoDe(v)?.titulo ?: "" }; verImagenes(v) }
        1 -> explorar(Exploracion("Una imagen tuya", "Bisel guarda una copia en su carpeta.", IMAGENES) { f -> cambiarImagen(v, "Puesta") { j -> if (j == null) biblioteca.propiaConsola(v.id, v.arte, f) else biblioteca.propia(j, v.arte, f) } })
        2 -> cambiarImagen(v, "Vacía") { j ->
            val nada = withContext(Dispatchers.IO) { File(sistema.contexto.cacheDir, "vacia.png").also { f -> f.outputStream().use { android.graphics.Bitmap.createBitmap(48, 48, android.graphics.Bitmap.Config.ARGB_8888).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } } }
            if (j == null) biblioteca.propiaConsola(v.id, v.arte, nada) else biblioteca.propia(j, v.arte, nada)
        }
        else -> cambiarImagen(v, "Vuelve la automática") { j -> if (j == null) biblioteca.quitarConsola(v.id, v.arte) else biblioteca.quitar(j, v.arte) }
    }

    fun completarImagenes(modo: Busqueda = Busqueda.NUEVOS) {
        if (!acceso) return
        biblioteca.completar(locales + deAndroid + dePs5 + (if (ajustes.rommSinDescargar) biblioteca.remotos(locales) else emptyList()), { ajustes }, modo, ::avisar) { if (modo != Busqueda.NUEVOS) avisar("Búsqueda de imágenes y datos terminada") }
    }

    private val pesos = androidx.compose.runtime.mutableStateMapOf<String, Long>()

    /** Lo que ocupa un juego en la consola. Se mira aparte, porque lee el disco. */
    fun tamano(j: Juego): Long {
        pesos[j.id]?.let { return it }
        ambito.launch { val n = withContext(Dispatchers.IO) { (listOf(j.ruta) + j.discos).distinct().map(::File).sumOf { f -> if (f.isDirectory) f.walkTopDown().filter { it.isFile }.sumOf { it.length() } else f.length() } }; pesos[j.id] = n }
        return 0
    }

    // Lo que está haciendo Bisel

    /** Lo que hay en marcha, primero lo que más se espera. */
    val actividades by derivado {
        buildList {
            val bajando = descargas.cola.filter { it.fallo == null }
            bajando.firstOrNull()?.let { d -> add(Actividad(Cosa.DESCARGAS, d.titulo + if (bajando.size > 1) " y ${bajando.size - 1} más" else "", listOf(d.porcentaje?.let { "$it %" } ?: d.estado, descargas.ritmo(d)).filter { it.isNotEmpty() }.joinToString(", "), d.parte)) }
            actualizador.progreso?.let { (p, n) -> add(Actividad(Cosa.APPS, actualizador.apps.firstOrNull { it.paquete == p }?.nombre ?: p, if (n >= 100) "Instalando" else "$n %", n / 100f)) }
            if (actualizador.buscando) add(Actividad(Cosa.APPS, "Buscando versiones", "", null))
            bajandoModelo?.let { add(Actividad(Cosa.DATOS, "Imágenes de consolas", "${(it * 100).toInt()} %", it)) }
            val a = biblioteca.avance
            if (a != null) add(Actividad(if (a.que == "RomM") Cosa.CATALOGO else Cosa.DATOS, a.que, listOf("${a.hecho} de ${a.total}", a.quedan).filter { it.isNotEmpty() }.joinToString(", "), a.parte))
            else biblioteca.actividad?.let { add(Actividad(if ("RomM" in it) Cosa.CATALOGO else Cosa.DATOS, it, "", null)) }
        }
    }

    /** Lo que enseña la mosca, según lo elegido. */
    val enMosca by derivado { mosca.let { m -> actividades.filter { it.cosa in m } } }
    val porActualizar: Int get() = if (Cosa.APPS in mosca) actualizador.novedades else 0

    /** Lee una lista de apps en JSON y la suma a lo que ya sigue Bisel. */
    private fun importarApps(texto: String): Triple<Int, Int, Int> {
        val l = com.bisel.nucleo.Actualizar.leerLista(texto)
        if (l.isEmpty()) throw FalloRed("Ese archivo no tiene ninguna app. Tiene que ser una lista en JSON con la dirección de cada una.")
        val nuevas = l.associate { it.paquete to OrigenGuardado(it.nombre, it.origen.url, it.origen.tipo, it.origen.filtroApk, it.origen.filtroTitulo, it.origen.preliminares, it.origen.version) }
        cambiar { copy(importadas = importadas + nuevas) }
        actualizarSistema()
        return Triple(l.size, l.count { app(it.paquete) != null }, l.count { it.origen.tipo == Origen.Tipo.OBTAINIUM })
    }

    private fun contarImportadas(n: Triple<Int, Int, Int>) {
        val (todas, puestas, raras) = n
        preguntar(Dialogo(
            if (todas == 1) "1 app en la lista" else "$todas apps en la lista",
            listOfNotNull(
                "$puestas ya las tienes instaladas: Bisel mira ahora si hay versiones nuevas y te avisará cuando salgan.",
                (todas - puestas - raras).takeIf { it > 0 }?.let { "$it sin instalar, listas para instalarlas desde aquí." }, raras.takeIf { it > 0 }?.let { "$it vienen de tiendas que no dejan bajar desde fuera, como APKMirror: esas no se pueden seguir." }
            ).joinToString(" "), listOf("Entendido" to {})
        ))
        actualizador.buscar(ajustes)
    }

    fun importarDeUrl() = escribir("Dirección de la lista", "Donde tengas el JSON: GitHub, un gist o tu servidor. Bisel la vuelve a leer cada vez que busque novedades.", ajustes.listaUrl) { u ->
        if (u.isEmpty()) return@escribir cambiar { copy(listaUrl = "") }
        val url = if (u.startsWith("http")) u else "https://$u"
        var texto = ""
        probar("Leyendo la lista", { texto = com.bisel.nucleo.Red.exigir(enCrudo(url)).texto; com.bisel.nucleo.Actualizar.leerLista(texto).let { if (it.isEmpty()) throw FalloRed("Ahí no hay ninguna lista de apps en JSON.") }; "Lista leída" }, "No se ha podido leer la lista") { cambiar { copy(listaUrl = url) }; contarImportadas(importarApps(texto)) }
    }

    /** De la página de un archivo en GitHub, el archivo. */
    private fun enCrudo(url: String) = Regex("^https://github\\.com/([^/]+/[^/]+)/blob/(.+)$").matchEntire(url)?.let { "https://raw.githubusercontent.com/${it.groupValues[1]}/${it.groupValues[2]}" } ?: url

    /** Todas las apps que sigue Bisel, en un archivo que también entiende Obtainium. */
    fun exportarApps() = probar("Guardando la lista", {
        val f = File(Biblioteca.publica, "apps.json")
        f.parentFile?.mkdirs()
        val l = actualizador.apps.map { com.bisel.nucleo.Actualizar.DeLista(it.paquete, it.nombre, it.origen) } + ajustes.importadas.filter { (p, _) -> actualizador.apps.none { it.paquete == p } }.map { (p, o) -> com.bisel.nucleo.Actualizar.DeLista(p, o.nombre, o.origen) }
        f.writeText(com.bisel.nucleo.Actualizar.escribirLista(l))
        "${l.size} apps guardadas en Bisel/apps.json"
    })

    /** En las AYN el permiso se da solo; en las demás, se abre su página. */
    fun conInstalar(falta: String, seguir: () -> Unit) {
        if (actualizador.puedeInstalar()) return seguir()
        ambito.launch { if (withContext(Dispatchers.IO) { sistema.permitirInstalar() }) seguir() else { avisar(falta); actualizador.pedirPermiso() } }
    }

    fun actualizarTodas() = conInstalar("Permite a Bisel instalar apps y vuelve a pulsar") {
        // Bisel, la última: al actualizarse se cierra.
        actualizador.apps.filter { it.nueva }.sortedBy { it.paquete == sistema.yo }.forEach(::instalar)
    }

    fun instalar(g: Gestionada) = actualizador.instalar(g, ajustes.espera, ::avisar) { p, etiqueta -> cambiar { copy(instaladas = instaladas + (p to etiqueta)) }; actualizarSistema() }

    /** Pone de fondo de pantalla la imagen ancha de un juego. */
    fun usarDeFondo(j: Juego) {
        ambito.launch {
            val f = withContext(Dispatchers.IO) { Caratulas.candidatas(j, Arte.FONDO, datos(j)).firstOrNull() } ?: return@launch avisar("Este juego no tiene imagen de fondo")
            cambiar { copy(fondo = Fondo.IMAGEN, fondoArriba = f.toString(), fondoAbajo = if (fondoPequena?.fondo == Fondo.IMAGEN) fondoAbajo else "") }
            avisar("Fondo de pantalla cambiado")
        }
    }

    // Explorador

    var exploracion by mutableStateOf<Exploracion?>(null)
        private set

    /** Lo que hay en la carpeta que se está viendo. Nulo mientras se lee. */
    var carpetaVista by mutableStateOf<Pair<String, List<File>?>>("" to null)
        private set

    /** El explorador de Bisel sustituye al de Android, que no se maneja bien con el mando. */
    fun explorar(x: Exploracion, desde: String = "") {
        if (!acceso) return darAcceso()
        exploracion = x
        entrar(desde)
    }

    fun entrar(ruta: String) {
        ir(Vista.Lista("explorar", ruta))
        leerCarpeta(ruta)
    }

    private fun leerCarpeta(ruta: String) {
        if (ruta.isEmpty()) return
        carpetaVista = ruta to null
        val x = exploracion?.extensiones ?: emptySet()
        ambito.launch {
            val l = withContext(Dispatchers.IO) {
                File(ruta).listFiles().orEmpty().filter { !it.name.startsWith(".") && (it.isDirectory || it.extension.lowercase() in x) }.sortedWith(compareBy({ !it.isDirectory }, { Escaner.claveOrden(it.name) }))
            }
            if (carpetaVista.first == ruta) carpetaVista = ruta to l
        }
    }

    /** Cierra el explorador, esté en la carpeta que esté, y entrega lo elegido. */
    fun elegido(f: File) {
        val x = exploracion ?: return
        while (pila.lastOrNull().let { it is Vista.Lista && it.id == "explorar" }) pila.removeLast()
        volver()
        x.alElegir(f)
    }

    fun elegirCarpetaDeRoms() = explorar(Exploracion("Carpeta de juegos", "Entra en la que contiene tus consolas y pulsa Usar esta carpeta.", emptySet()) { anadirCarpeta(it.absolutePath) })

    fun elegirCarpetaDePartidas(paquete: String) = explorar(Exploracion("Carpeta de partidas", "La que usa ${app(paquete)?.nombre ?: "el emulador"} para guardar.", emptySet()) { ponerCarpetaPartidas(paquete, it.absolutePath) })

    /** Un fondo para cada pantalla, o el mismo en las dos. Se parte de lo que se está viendo. */
    fun fondosDistintos() = cambiar {
        if (fondoPequena != null) copy(fondoPequena = null, fondoAbajo = "")
        else copy(fondo = if (fondoLugar == Lugar.ABAJO) Fondo.LISO else fondo, fondoLugar = Lugar.TODAS, fondoPequena = FondoPropio(if (fondoLugar == Lugar.ARRIBA) Fondo.LISO else fondo, fondoAnimado, fondoVelo, fondoDesenfoque, lamina))
    }

    fun elegirFondo(arriba: Boolean) = explorar(Exploracion("Fondo de pantalla", "Imagen, vídeo, GIF o WebP animado.", IMAGENES + ANIMADAS) { f ->
        cambiar { if (arriba) copy(fondo = Fondo.IMAGEN, fondoArriba = f.absolutePath) else if (fondoPequena != null) copy(fondoPequena = fondoPequena.copy(fondo = Fondo.IMAGEN), fondoAbajo = f.absolutePath) else copy(fondo = Fondo.IMAGEN, fondoAbajo = f.absolutePath) }
    })

    /** Abre un archivo de estilo, de ajustes o de Obtainium. */
    fun elegirArchivo(tipo: String) = explorar(
        when (tipo) {
            "estilo" -> Exploracion("Cargar un estilo", "Los que guardas están en Bisel, estilos.", setOf("json")) { abrirArchivo(tipo, it) }
            "ajustes" -> Exploracion("Recuperar los ajustes", "Elige el archivo ajustes.json.", setOf("json")) { abrirArchivo(tipo, it) }
            else -> Exploracion("Lista de apps", "Un archivo JSON con tus apps. Vale el que exporta Bisel y también el de Obtainium.", setOf("json", "txt")) { abrirArchivo(tipo, it) }
        },
        File(Biblioteca.publica, if (tipo == "estilo") "estilos" else "").takeIf { tipo != "apps" && it.isDirectory }?.absolutePath?.trimEnd('/') ?: ""
    )

    private fun abrirArchivo(tipo: String, f: File) {
        ambito.launch {
            runCatching {
                val texto = withContext(Dispatchers.IO) { if (f.length() > 8_000_000) error("grande") else f.readText() }
                when (tipo) {
                    "estilo" -> (ArchivoBisel.leer(texto, ArchivoBisel.ESTILO) ?: ArchivoBisel.leer(texto, ArchivoBisel.AJUSTES)).let { x -> if (x != null) cambiar { conAspecto(x.ajustes) }; avisar(if (x != null) "Estilo cargado" else "Ese archivo no es un estilo de Bisel") }
                    "ajustes" -> avisar(recuperarAjustes(texto))
                    else -> contarImportadas(importarApps(texto))
                }
            }.onFailure { avisar((it as? FalloRed)?.message ?: "No se entiende ese archivo", true) }
        }
    }

    // Colores propios

    /** Tono, saturación y brillo del color que se está ajustando. Aparte del color: en gris o en negro se perdería el tono. */
    private var mezcla by mutableStateOf(Triple(0, 0, 0))

    fun color(cual: String): Int = if (cual == "acento") ajustes.acentoPropio else ajustes.seleccionPropia

    fun mezclaDe(cual: String): Triple<Int, Int, Int> = color(cual).let { c -> if (Rgb.deHsv(mezcla.first, mezcla.second, mezcla.third) == c) mezcla else Rgb.aHsv(c) }

    fun ponerColor(cual: String, m: Triple<Int, Int, Int>) { mezcla = m; ponerColor(cual, Rgb.deHsv(m.first, m.second, m.third)) }

    fun ponerColor(cual: String, rgb: Int) = cambiar { if (cual == "acento") copy(acento = Acento.PROPIO, acentoPropio = rgb) else copy(seleccion = Tinte.PROPIO, seleccionPropia = rgb) }

    // RomM

    fun traerRomm(callado: Boolean = false) {
        if (biblioteca.cuentas.romm == null) return
        ambito.launch {
            runCatching { biblioteca.traerRomm() }
                .onSuccess { catalogoLeido = System.currentTimeMillis(); if (!callado) avisar("RomM: ${if (it == 1) "1 juego" else "$it juegos"}"); if (ajustes.caratulasSolas) completarImagenes() }
                .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; if (!callado) avisar(explicar(it), true) }
        }
    }

    var conRed by mutableStateOf(true)
        private set

    fun alPerderRed() { ambito.launch { conRed = false } }

    private var catalogoLeido = 0L
    private var ultimoIntento = 0L

    /** Hay conexión: se piden las imágenes que fallaron y lo que no se pudo leer sin red. */
    fun alHaberRed() {
        ambito.launch {
            conRed = true
            Caratulas.reintentar()
            ultimoIntento = 0
            ponerAlDia()
            if (ajustes.asistenteHecho) compartirPronto()
        }
    }

    /** Catálogo de RomM dos veces al día y novedades de las apps una. Si no responden, se vuelve a probar a los diez minutos. */
    private fun ponerAlDia() {
        contarNovedades()
        val ahora = System.currentTimeMillis()
        if (!ajustes.asistenteHecho || sesion != null || ahora - ultimoIntento < 600_000L) return
        ultimoIntento = ahora
        if (ahora - catalogoLeido > 3_600_000L && biblioteca.actividad == null) traerRomm(callado = true)
        if (ajustes.avisarNovedades && actualizador.apps.isNotEmpty() && ahora - almacen.marcas.revisado > 10 * 3_600_000L) buscarNovedades { respondidas, _ ->
            if (respondidas > 0) almacen.marcas.revisado = System.currentTimeMillis()
            ofrecerBisel()
            val n = actualizador.apps.filter { it.nueva && it.paquete != sistema.yo }.map { it.nombre }
            if (n.isNotEmpty()) avisar("Hay versión nueva de " + if (n.size <= 2) n.joinToString(" y ") else "${n.take(2).joinToString(", ")} y ${n.size - 2} más")
        }
        else if (ajustes.avisarNovedades && actualizador.apps.isNotEmpty() && ahora - almacen.marcas.biselRevisado > 3 * 3_600_000L) buscarBisel(false)
    }

    // Bisel, al día

    val bisel: Gestionada? get() = actualizador.apps.firstOrNull { it.paquete == sistema.yo }

    /** Bisel mira sus propias versiones más a menudo que las demás apps: es una sola consulta. */
    fun buscarBisel(aMano: Boolean) {
        if (aMano) avisar("Buscando una versión nueva de Bisel")
        actualizador.buscar(ajustes, sistema.yo) { respondidas, _ ->
            if (respondidas > 0) almacen.marcas.biselRevisado = System.currentTimeMillis()
            val b = bisel
            if (!aMano) ofrecerBisel()
            else if (b?.nueva == true) { almacen.marcas.ofrecida = ""; ofrecerBisel() }
            else avisar(if (respondidas == 0) "GitHub no responde. Prueba más tarde" else "Tienes la última versión de Bisel", respondidas == 0)
        }
    }

    /** Una vez por versión, y nunca en medio de otra cosa. Después sigue estando en la mosca y en Ajustes. */
    private fun ofrecerBisel() {
        val b = bisel?.takeIf { it.nueva } ?: return
        val p = b.ultima ?: return
        if (p.etiqueta == almacen.marcas.ofrecida || sesion != null || dialogo != null || enAsistente || video || vista == Vista.Escribir) return
        almacen.marcas.ofrecida = p.etiqueta
        Log.i("Bisel", "Ofrecida ${p.etiqueta}")
        preguntar(Dialogo("Bisel ${p.version.removePrefix("v")} ya se puede instalar", resumir(p.notas).ifEmpty { "Tienes la ${b.version}." }, listOf("Ahora no" to {}, "Actualizar" to { actualizarBisel() })))
    }

    fun actualizarBisel() {
        val b = bisel ?: return
        conInstalar("Permite a Bisel instalar apps y vuelve a pulsar Actualizar") { if (vista != BISEL) ir(BISEL); instalar(b) }
    }

    fun dormir() { ambito.launch(Dispatchers.IO) { sistema.dormir() } }

    /** Las notas de una versión, sin marcas y en lo que cabe en un cuadro. */
    fun resumir(notas: String): String = notas.lines().map { it.trim().trimStart('#', '*', '-', ' ').replace("**", "").replace("`", "") }.filter { it.isNotEmpty() }.let { l ->
        val salida = ArrayList<String>()
        for (x in l) { if (salida.sumOf { it.length } + x.length > 620) break; salida += x }
        salida.joinToString("\n")
    }

    /** La primera vez que se abre una versión, qué trae. */
    private fun contarNovedades() {
        val antes = almacen.marcas.version
        // Recién instalado no hay nada que contar: para eso está el asistente.
        if (!ajustes.asistenteHecho) { almacen.marcas.version = sistema.version; return }
        if (antes == sistema.version || dialogo != null || video || sesion != null) return
        almacen.marcas.version = sistema.version
        preguntar(Dialogo("Bisel ${sistema.version}", resumir(sistema.novedades()), listOf("Entendido" to {})))
    }

    fun contarCierres() = preguntar(Dialogo("Bisel se ha cerrado varias veces", "Esta vez arranca sin fondo de pantalla ni modelos 3D. Si acabas de poner uno, quítalo o cámbialo y vuelve a abrir Bisel.", listOf("Entendido" to {}, "Quitar el fondo" to { cambiar { copy(fondo = Fondo.LISO) } })))

    fun verNovedades() = preguntar(Dialogo("Bisel ${sistema.version}", resumir(sistema.novedades()), listOf("Entendido" to {})))

    /** Pregunta por versiones nuevas. Si la lista de apps viene de una dirección, antes la vuelve a leer por si ha cambiado. */
    fun buscarNovedades(alTerminar: (Int, Int) -> Unit) {
        val url = ajustes.listaUrl
        if (url.isEmpty()) return actualizador.buscar(ajustes, alTerminar = alTerminar)
        ambito.launch {
            withContext(Dispatchers.IO) { runCatching { com.bisel.nucleo.Red.exigir(enCrudo(url)).texto } }.onSuccess { t -> runCatching { importarApps(t) } }
            actualizador.buscar(ajustes, alTerminar = alTerminar)
        }
    }

    /** Lanza algo que tarda y avisa del resultado. */
    /** [siFalla]: título del cuadro que explica el fallo. Sin él, basta con un aviso que se va solo. */
    fun probar(texto: String, tarea: () -> String, siFalla: String? = null, alAcertar: () -> Unit = {}) {
        avisar(texto)
        ambito.launch {
            withContext(Dispatchers.IO) { runCatching(tarea) }.onSuccess { avisar(it); alAcertar() }.onFailure { f ->
                if (siFalla == null) avisar(explicar(f), true) else { sonar(Toque.ERROR); quitarAviso(); preguntar(Dialogo(siFalla, explicar(f), listOf("Cerrar" to {}, "Reintentar" to { probar(texto, tarea, siFalla, alAcertar) }), 1)) }
            }
        }
    }

    private fun explicar(e: Throwable): String = when (e) {
        is java.net.UnknownHostException -> "No encuentro ese servidor. Revisa la dirección y la red."
        is java.net.ConnectException, is java.net.SocketTimeoutException, is java.net.NoRouteToHostException -> "El servidor no responde. Revisa la dirección, el puerto y que la consola esté en la misma red."
        is javax.net.ssl.SSLException -> if (generateSequence(e as Throwable) { it.cause }.any { it is java.security.cert.CertificateException || it is java.security.cert.CertPathValidatorException }) "Android no se fía del certificado de ese servidor, lo normal si es uno propio. Usa la dirección de casa con http:// o instala tu certificado en Android." else "La conexión segura ha fallado. Si el servidor está en casa, prueba con http://"
        else -> e.message ?: "No ha funcionado"
    }

    // Sistema

    /** Al arrancar espera a que Android diga que hay red. */
    private var primeraVez = true

    fun actualizarSistema() {
        segunda = sistema.segundaPantalla()?.displayId
        val antes = acceso
        acceso = sistema.accesoArchivos()
        veBluetooth = Senales.puedeVerBluetooth(sistema.contexto)
        esInicio = sistema.esInicio()
        ambito.launch {
            apps = withContext(Dispatchers.IO) { sistema.apps() }
            recolocar()
            actualizador.preparar(catalogo, otrasApps, apps, ajustes)
            if (primeraVez) primeraVez = false else ponerAlDia()
        }
        if (acceso && !antes) ambito.launch { biblioteca.leerConsolas() }
        if (acceso && (!antes || locales.isEmpty()) && !escaneo.buscando) escanear()
    }

    fun escanear() { if (acceso) escaneo.pedir() }

    fun anadirCarpeta(ruta: String) {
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

    var pedirAcceso: (() -> Unit)? = null

    /** El permiso de archivos. En las consolas AYN lo da su servicio y no hay que salir de Bisel. */
    fun darAcceso() {
        ambito.launch {
            if (withContext(Dispatchers.IO) { sistema.permitirArchivos() }) return@launch actualizarSistema()
            pedirAcceso?.invoke()
        }
    }

    var verVideo: (() -> Unit)? = null
    var revisarPantallas: (() -> Unit)? = null

    /** Las fuentes de datos preguntan por estas dos cosas desde cualquier hilo. */
    private fun gustos() { Gustos.regiones = ajustes.regiones; Gustos.idioma = ajustes.idioma; biblioteca.rommManda = ajustes.rommPrimero }

    /** Cambia con el idioma: quien dibuja textos lo lee para volver a dibujarlos. */
    var enIngles by mutableStateOf(false)
        private set

    /** Español si lo está el sistema; en cualquier otro idioma, inglés. Las descripciones van con él mientras no se elijan aparte. */
    fun ponerLengua(elegida: Boolean = false) {
        val ingles = when (ajustes.lengua) { Lengua.SISTEMA -> android.content.res.Resources.getSystem().configuration.locales[0].language != "es"; Lengua.ESPANOL -> false; Lengua.INGLES -> true }
        if (elegida || ingles && !ajustes.asistenteHecho) cambiar { copy(idioma = if (ingles) Idioma.INGLES else Idioma.ESPANOL) }
        com.bisel.nucleo.Textos.poner(ingles)
        enIngles = ingles
    }

    /** Cambia los ajustes y despierta solo a quien depende de lo que ha cambiado. */
    fun cambiar(f: Ajustes.() -> Ajustes) {
        val c = repositorio.cambiar(f) ?: return
        if (c.toca(Parte.FUENTES)) gustos()
        // Los renglones de una página de ajustes dependen de cualquiera de ellos; una lista de juegos, no de su color.
        if (c.mueveListas || vista is Vista.Lista || vista is Vista.Asistente) recolocar()
        if (c.toca(Parte.LENGUA)) ponerLengua()
        if (c.toca(Parte.IMAGENES, Parte.DISTRIBUCION)) buscarLoQueSeEnsena(c)
        if (c.antes.dosPantallas != c.ahora.dosPantallas) revisarPantallas?.invoke()
    }

    /** Se enseña una clase de imagen que antes no hacía falta. */
    private fun buscarLoQueSeEnsena(c: Cambio) {
        val (antes, ahora) = c.antes to c.ahora
        if (ahora.caratulasSolas && (Arte.entries.any { !antes.ensena(it) && ahora.ensena(it) && it in biblioteca.artes(ahora) } || !antes.conIconos && ahora.conIconos)) completarImagenes(Busqueda.FALTAN)
        if (antes.imagenConsolas != ahora.imagenConsolas || (!antes.logos && ahora.logos)) biblioteca.completarConsolas(juegos, ahora)
    }

    private fun quitarAviso() { avisoPendiente?.cancel(); aviso = null }

    fun avisar(texto: String, error: Boolean = false) {
        Log.i("Bisel", texto)
        val a = Aviso(texto, error)
        aviso = a
        avisos = (listOf(a) + avisos).take(20)
        if (error) sonar(Toque.ERROR)
        avisoPendiente?.cancel()
        // Tiempo para leerlo entero.
        avisoPendiente = ambito.launch { delay((texto.length * 70L).coerceIn(if (error) 8_000L else 4_000L, 10_000)); aviso = null }
    }

    companion object {
        /** Panel que acompaña al juego en la pantalla que queda libre. */
        val VISTA_JUEGO: Vista = Vista.Lista("jugando")
        val AJUSTES: Vista = Vista.Lista("ajustes")
        /** Bisel propone a qué jugar. */
        val PONME: Vista = Vista.Lista("ponme")
        /** Se espera a que alguien apruebe Bisel en RomM desde el móvil. */
        val APROBAR: Vista = Vista.Lista("aprobar")
        val BISEL: Vista = Vista.Lista("bisel")
        /** Menús de un juego, de una consola o de una app. */
        private val HOJAS = setOf("juego", "consola", "laapp", "partida", "guias", "quitarguia", "copias", "perfil", "modelo", "descarga")
        const val RECIENTES = "recientes"
        const val FAVORITOS = "favoritos"
        const val Z_RECIENTES = "recientes"
        const val Z_CONSOLAS = "consolas"
        const val Z_FAVORITOS = "favoritos"
        const val Z_EMPEZAR = "empezar"
        const val Z_MAS_JUGADOS = "masjugados"
        const val Z_FICHAS = "fichas"
        const val Z_EQUIPOS = "equipos"
        const val PXPLAY = "psplay.grill.com"
        val CLIENTE = Vista.Lista("cliente")
        val TEMAS = Vista.Lista("temas")
        /** Con qué se abren los juegos que corren en otro PC. */
        const val STREAMING = "streaming"
        const val Z_JUEGOS = "juegos"
        const val Z_APPS = "apps"
        const val Z_PC = "pc"
        const val Z_ACCIONES = "acciones"
        const val Z_VALORES = "valores"
        const val Z_MAS = "mas"
        const val Z_LOGROS = "logros"
        const val Z_ARTES = "artes"
        const val Z_OPCIONES = "opciones"
        const val Z_PIE = "pie"
        const val Z_ENCONTRADOS = "encontrados"
        const val Z_TECLAS = "teclas"
        const val Z_RENGLONES = "renglones"
        val IMAGENES = setOf("png", "jpg", "jpeg", "webp")
        val VIDEOS = setOf("mp4", "webm", "mkv", "3gp", "mov")
        val ANIMADAS = VIDEOS + "gif"
        private const val TOPE_FILA = 16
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
