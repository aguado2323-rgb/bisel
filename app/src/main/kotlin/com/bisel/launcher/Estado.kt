package com.bisel.launcher

import android.os.SystemClock
import android.util.Log
import android.view.Display
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bisel.launcher.biblioteca.Catalogo
import com.bisel.launcher.descargas.Descarga
import com.bisel.launcher.descargas.Descargas
import com.bisel.launcher.preferencias.Almacen
import com.bisel.launcher.preferencias.Cambio
import com.bisel.launcher.preferencias.Parte
import com.bisel.launcher.preferencias.RepositorioAjustes
import com.bisel.launcher.preferencias.Secretos
import com.bisel.launcher.red.CarpetaDeRed
import com.bisel.launcher.red.ServidorRomm
import com.bisel.launcher.navegacion.CaminoBuscar
import com.bisel.launcher.navegacion.Contenido
import com.bisel.launcher.navegacion.Escritura
import com.bisel.launcher.navegacion.Mandado
import com.bisel.launcher.navegacion.Recorrido
import com.bisel.launcher.navegacion.Reparto
import com.bisel.launcher.navegacion.Rumbo
import com.bisel.launcher.navegacion.Texto
import com.bisel.launcher.sesiones.AparatoAndroid
import com.bisel.launcher.sesiones.Casa
import com.bisel.launcher.sesiones.InfoPartida
import com.bisel.launcher.sesiones.PartidasRomm
import com.bisel.launcher.sesiones.Pedido
import com.bisel.launcher.respuesta.SonidosDelTema
import com.bisel.nucleo.respuesta.Paso as Avance
import com.bisel.nucleo.respuesta.Velocidad
import com.bisel.launcher.sesiones.RegistroDeSesion
import com.bisel.launcher.sesiones.Sesion
import com.bisel.launcher.sesiones.SesionGuardada
import com.bisel.launcher.sesiones.Sesiones
import com.bisel.launcher.sesiones.Sincronia
import com.bisel.nucleo.Arte
import com.bisel.nucleo.Buscar
import com.bisel.nucleo.Textos
import com.bisel.nucleo.Categoria
import com.bisel.nucleo.Consolas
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
import com.bisel.nucleo.FilaInicio
import com.bisel.nucleo.Filtro
import com.bisel.nucleo.Ganas
import com.bisel.nucleo.Gustos
import com.bisel.nucleo.Listas
import com.bisel.nucleo.OrdenJuegos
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
import com.bisel.nucleo.Zona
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
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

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

class Aviso(val texto: String, val error: Boolean, val cuando: Long = System.currentTimeMillis(), /** De lo que habla, para ir a verlo desde la lista de avisos. */ val ver: Vista? = null)

/** Lo que suena o vibra. */
enum class Toque { MOVER, SECCION, TOPE, ACEPTAR, VOLVER, ERROR, ABRIR_MENU, CERRAR_MENU, ACTIVAR, DESACTIVAR, FAVORITO, COMPLETADO, LANZAR, BIENVENIDA, /** Acaba un recorrido. No suena: solo se nota en la mano. */ PARAR }

/** Un empujón contra el final de la lista: el contenido cede un poco y vuelve. */
class Golpe(val hacia: Direccion)

/**
 * Estado único del launcher. Las dos pantallas leen de aquí y las dos mandan aquí sus teclas, así que
 * da igual cuál tenga el foco.
 */
class Estado(
    val sistema: Sistema, private val almacen: Almacen, val secretos: Secretos, val catalogo: List<Emulador>, private val otrasApps: Map<String, Origen>,
    val biblioteca: Biblioteca, val sincronia: Sincronia, val actualizador: Actualizador, private val ambito: CoroutineScope
) : Mandado {
    private var avisoPendiente: Job? = null

    private val repositorio = RepositorioAjustes(almacen)
    /** Se cambian con [cambiar] y de ninguna otra forma. */
    var segunda by mutableStateOf<Int?>(null)
        private set
    private val activos by derivadoIgual { repositorio.valor.visible(repartida) }
    val ajustes: Ajustes get() = activos
    private val recorrido = Recorrido(if (ajustes.asistenteHecho) Vista.Inicio else Vista.Asistente(0), Lugares())
    override val vista: Vista get() = recorrido.vista
    val cursor: Cursor get() = recorrido.cursor
    var ficha by mutableStateOf(0)
        private set
    private val listas = Catalogo(
        repositorio, biblioteca::remotos, { biblioteca.datos(it)?.ano },
        { a -> catalogo.any { e -> e.paquetes.any { Emuladores.coincide(it, a.paquete) } } || Sistema.paquetesPc.any { Emuladores.coincide(it, a.paquete) } || a.paquete in otrasApps }
    )
    private val locales: List<Juego> get() = listas.locales
    private val sesiones = Sesiones(ambito, RegistroDeSesion(File(sistema.contexto.filesDir, "sesion.json")), AparatoAndroid(sistema), EnCasa())
    private val partidas = PartidasRomm(
        ambito, sincronia, { ajustes }, { cambiar(it) }, { almacen.consola }, { biblioteca.cuentas.romm != null }, ::avisar, ::explicar, { repositorio.confirmar() }
    )
    /** Lo de la vez anterior se lee aparte, para no retrasar la primera imagen. Si algo depende de los juegos, lo espera. */
    private val carga = ambito.launch { listas.cargar(biblioteca::cargar); recolocar() }
    val apps: List<AppInstalada> get() = listas.apps
    private val escaneo = Escaneo(
        ambito,
        raices = {
            carga.join()
            withContext(Dispatchers.IO) { descargas.limpiar() }
            ajustes.raices.ifEmpty { withContext(Dispatchers.IO) { sistema.raicesProbables().map { it.absolutePath } } }
                .also { rs -> huellaCarpetas = withContext(Dispatchers.IO) { Escaner.huella(rs.map(::File)) } }
        },
        antes = { locales }, guardar = biblioteca::guardarJuegos,
        publicar = { raices, vuelta ->
            val remotos = porId.values.filter { it.remoto != null }
            val vacia = vista.takeIf { it.deAparatos && juegosDe(it).isEmpty() }
            val nuevos = if (locales.isEmpty()) emptyList() else Escaner.nuevos(locales, vuelta.juegos)
            listas.publicar(vuelta)
            seguirSiendo(remotos)
            if (ajustes.raices.isEmpty() && raices.isNotEmpty()) cambiar { copy(raices = raices) }
            seguirBajados()
            recolocar()
            if (vacia != null) verLosEncontrados(vacia)
            sinNada = nuevos.isEmpty() && motivo == Motivo.SOLA
            contarNuevos(nuevos)
        },
        despues = {
            // Nadie la ha pedido y no ha traído nada: no hay imágenes que buscar.
            if (!sinNada)
            {
                biblioteca.separarCapturas(locales + listas.deAndroid)
                if (ajustes.caratulasSolas && ajustes.asistenteHecho) completarImagenes()
            }
        }
    )

    /** Por qué se busca: decide qué se cuenta al acabar. */
    enum class Motivo { /** La pide quien usa Bisel: se contesta siempre. */ PEDIDA, /** Bisel, por su cuenta: solo se dice lo nuevo. */ SOLA, /** Quien la pide ya lo cuenta. */ CALLADA }

    private var motivo = Motivo.SOLA
    private var sinNada = false
    @Volatile private var huellaCarpetas: Map<String, Pair<Long, Int>>? = null

    private fun contarNuevos(nuevos: List<Juego>) {
        val por = motivo
        motivo = Motivo.SOLA
        if (por == Motivo.CALLADA || enAsistente) return
        val consolas = nuevos.map { it.consola }.distinct()
        val donde = consolas.singleOrNull()?.let { Consolas.porId(it)?.nombre }
        when {
            nuevos.isEmpty() -> if (por == Motivo.PEDIDA) avisar("No hay juegos nuevos")
            nuevos.size == 1 -> avisar("Juego nuevo: ${nuevos[0].titulo}", ver = Vista.Ficha(nuevos[0].id))
            donde != null -> avisar("${nuevos.size} juegos nuevos en $donde", ver = Vista.Carpeta(consolas[0]))
            else -> avisar("${nuevos.size} juegos nuevos en ${consolas.size} consolas")
        }
    }

    /** Al volver a Bisel: si alguien ha copiado o borrado algo en las carpetas, se buscan los juegos. */
    private fun mirarCarpetas() {
        val antes = huellaCarpetas ?: return
        if (!acceso || !ajustes.asistenteHecho || sesion != null || escaneo.buscando) return
        val rs = ajustes.raices
        ambito.launch { if (withContext(Dispatchers.IO) { Escaner.huella(rs.map(::File)) } != antes && !escaneo.buscando) escanear() }
    }
    /** Todavía no se sabe qué juegos hay. */
    val buscando: Boolean get() = listas.cargando || escaneo.buscando
    var acceso by mutableStateOf(false)
        private set
    val sesion: Sesion? get() = sesiones.abierta
    /** Se juega en una pantalla y Bisel se ve en la otra. */
    val acompana: Boolean get() = sesion != null && doble

    /** El juego que sigue abierto detrás de Bisel, ya sin sesión. Solo en las consolas de AYN, que son las que dejan saberlo. */
    val quedado: Juego? get() = if (sesion != null) null else sesiones.quedado?.let { porId[it.juego] }
    var aviso by mutableStateOf<Aviso?>(null)
        private set
    /** Los últimos, para el menú rápido. */
    var avisos by mutableStateOf<List<Aviso>>(emptyList())
        private set
    /** Bisel es la pantalla de inicio de la consola. */
    var esInicio by mutableStateOf(sistema.esInicio())
        private set
    /** Se está viendo el vídeo de bienvenida. */
    override var video by mutableStateOf(false)
    private var bienvenidaSonada = false

    var paseBienvenida by mutableStateOf(PaseBienvenida())
        private set

    fun verBienvenida() {
        bienvenidaSonada = false
        paseBienvenida = PaseBienvenida()
        video = true
    }

    /** Suena una vez por cada vez que se enseña, aunque la pantalla se vuelva a crear por medio. */
    fun sonarBienvenida() {
        if (!video || bienvenidaSonada || ajustes.bienvenida != Bienvenida.SONIDO) return
        bienvenidaSonada = true
        sonar(Toque.BIENVENIDA)
    }

    /** Android ha arrancado con Bisel como inicio: el vídeo se ve una vez por encendido. */
    init { gustos() }

    fun alEncender() {
        val n = sistema.encendidos()
        if (almacen.marcas.arranque == n || SystemClock.elapsedRealtime() > TRAS_ENCENDER) return
        almacen.marcas.arranque = n
        if (ajustes.bienvenida != Bienvenida.NO) verBienvenida()
    }

    /** Sonido y vibración de cada cosa. Los pone la aplicación. */
    var alTocar: ((Toque, repetida: Boolean) -> Unit)? = null

    /** De todo lo que pase dentro solo se oye lo más importante: abrir un juego no suena además a aceptar. La pone la aplicación. */
    var enUnaPulsacion: (() -> Unit) -> Unit = { it() }

    /** Si la muestra de la bienvenida no se ha podido cargar, el vídeo conserva su propio sonido. */
    var sinBienvenida: () -> Boolean = { true }

    /** Por dónde sale el sonido, o qué lo impide. La pone la aplicación. */
    var comoSuena: (Int?) -> String? = { null }

    /** Corta lo que esté sonando. */
    var alCallar: () -> Unit = {}

    private fun sonar(t: Toque, repetida: Boolean = false) { alTocar?.invoke(t, repetida) }

    private var muestra: Job? = null

    /** Lo que se oye y se nota con lo elegido en Ajustes. Pasa por las mismas reglas que lo demás: lo que está quitado no suena ni vibra. */
    fun probarRespuesta() {
        muestra?.cancel()
        muestra = ambito.launch {
            for ((t, espera) in listOf(Toque.MOVER to 260L, Toque.MOVER to 260L, Toque.MOVER to 420L, Toque.ACTIVAR to 520L, Toque.FAVORITO to 620L, Toque.TOPE to 0L)) {
                sonar(t)
                if (t == Toque.TOPE) golpe = Golpe(Direccion.ABAJO)
                delay(espera)
            }
            leerVolumenDeAbajo().join()
            if (ajustes.volumenInterfaz > 0) comoSuena(volumenDeAbajo)?.let(::avisar)
        }
    }

    /** Ha acabado algo que se estaba esperando. Con un juego en marcha no se interrumpe. */
    fun completado() { if (sesion == null) sonar(Toque.COMPLETADO) }

    /** Lo que se oye al cambiar un ajuste: encender y apagar no suenan igual que pasar por varios valores. */
    private fun sonarValor(valor: String?, repetida: Boolean = false) = sonar(when (valor) { "Sí" -> Toque.ACTIVAR; "No" -> Toque.DESACTIVAR; else -> Toque.MOVER }, repetida)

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

    fun detras(v: Vista): List<Vista> = recorrido.detras(v)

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

    /** Qué hay en cada vista, para saber por dónde se va. */
    private inner class Lugares : Contenido {
        override fun zonas(v: Vista): List<Zona> = this@Estado.zonas(v)

        override fun enMuestra(v: Vista): Cursor? {
            val m = muestrario ?: return null
            if (v != m.vista || m.zonas.isEmpty()) return null
            val z = zonas(v)
            val n = z.indexOfFirst { it.total > 0 && (it.nombre in m.zonas || Z_JUEGOS in m.zonas && it.nombre.startsWith("fila:")) }
            if (n < 0) return null
            val puesto = recorrido.puesto(z[n], v) ?: 0
            // Seguir jugando y Favoritos están entre las consolas, pero no tienen ni foto ni logo.
            val esConsola = { i: Int -> carpetas.getOrNull(i)?.let { Consolas.porId(it.id) } != null }
            return Cursor(n, if (z[n].nombre != Z_CONSOLAS || esConsola(puesto)) puesto else carpetas.indices.firstOrNull(esConsola) ?: puesto)
        }

        override fun idDe(zona: String, i: Int, v: Vista): String? = if (zona.startsWith("fila:")) juegosEstante(zona).getOrNull(i)?.id else when (zona) {
            Z_RECIENTES -> filaReciente.getOrNull(i)?.id
            Z_FAVORITOS -> filaFavoritos.getOrNull(i)?.id
            Z_EMPEZAR -> filaEmpezar.getOrNull(i)?.id
            Z_MAS_JUGADOS -> filaMas.getOrNull(i)?.id
            Z_JUEGOS -> listaJuegos(v).getOrNull(i)?.id
            Z_PC -> juegosDe(v).getOrNull(i)?.id
            Z_EQUIPOS -> fichasDe(v).getOrNull(i)?.id
            Z_ENCONTRADOS -> encontrados.getOrNull(i)?.id
            Z_HALLADOS -> hallados.getOrNull(i)?.let { it.clase + it.id }
            Z_ULTIMAS -> ultimasBusquedas.getOrNull(i)
            Z_CONSOLAS, Z_FICHAS -> carpetas.getOrNull(i)?.id
            Z_APPS -> appsDe(v).getOrNull(i)?.paquete
            Z_RENGLONES -> renglones(v).getOrNull(i)?.id
            Z_JUGADOS -> miTiempo.juegos.getOrNull(i)?.first?.id
            Z_ACCIONES, Z_PREMIO, Z_MAS -> juegoDe(v)?.let { j -> botonesDe(zona, j).getOrNull(i)?.clave }
            else -> null
        }

        // La lista se filtra una sola vez: con mil juegos, hacerlo por cada uno se nota.
        override fun buscar(z: Zona, id: String, v: Vista): Int? =
            if (z.nombre == Z_JUEGOS) listaJuegos(v).indexOfFirst { it.id == id }.takeIf { it >= 0 } else (0 until z.total).firstOrNull { (idDe(z.nombre, it, v) ?: it.toString()) == id }

        override fun entrada(v: Vista): Cursor {
            if (v == Vista.MiTiempo) return Cursor(0, periodo.ordinal)
            if (v != Vista.Inicio) return Cursor()
            // Se empieza en el primer juego, y no en la barra de consolas: así A juega nada más abrir.
            val z = zonas(v)
            return Cursor(z.indexOfFirst { it.nombre == Z_JUEGOS && it.total > 0 && z.first().nombre == Z_FICHAS }.coerceAtLeast(0))
        }

        /** En Vitrina, qué juegos hay depende de la consola que se esté viendo. */
        override fun alEntrar(v: Vista) { if (v == Vista.Inicio && ajustes.tema == Tema.VITRINA) zonas(v).firstOrNull { it.nombre == Z_FICHAS }?.let { z -> recorrido.puesto(z, v)?.let { ficha = it } } }
    }

    val rumbo: Rumbo get() = recorrido.rumbo
    val sentido: Int get() = recorrido.sentido
    val lateral: Boolean get() = recorrido.lateral

    private fun poner(c: Cursor) = recorrido.poner(c)
    fun recolocar() = recorrido.recolocar()

    /** La página larga que se ha desplegado, con una pantalla. Al salir de ella se pliega. */
    var desplegada by mutableStateOf<String?>(null)
        private set

    /** [aqui]: se está en ella. Lo elegido pasa a lo primero que estaba guardado, que ocupa el puesto de «Más». */
    fun desplegar(id: String, aqui: Boolean = true) { desplegada = id; if (aqui) poner(cursor) }

    /** Todo cambio de vista pasa por aquí: lo que solo tenía sentido en la de antes se cierra. */
    private fun <T> cambiandoDeVista(f: Recorrido.() -> T): T {
        if (vista is Vista.Leer) guardarLectura()
        return recorrido.f().also {
            if ((detras(vista) + vista).none { it is Vista.Navegar }) navegando?.cerrar()
            if (vista != Vista.Escribir) cerrarEscritura()
            if (vista != APROBAR) servidorRomm.dejar()
            desplegada?.let { d -> if ((detras(vista) + vista).none { it == Vista.Lista(d) }) desplegada = null }
        }
    }

    /** Vuelve a los juegos de una sección, para que en la muestra se vea lo que se está cambiando. */
    fun aSusJuegos(v: Vista) = recorrido.verEn(v, Cursor(zonas(v).indexOfFirst { it.nombre == Z_PC }.coerceAtLeast(0)))

    /** Los juegos van en la fila de encima de los botones que los buscan y desde ellos no se ve: si se está en [v], se va a ella. */
    private fun verLosEncontrados(v: Vista) {
        val z = zonas(v).indexOfFirst { it.nombre == Z_PC && it.total > 0 }
        if (vista == v && z >= 0) recorrido.poner(Cursor(z))
    }

    /** Se está configurando Bisel por primera vez, aunque se haya entrado en otra página desde ahí. */
    val enAsistente: Boolean get() = vista is Vista.Asistente || recorrido.primera is Vista.Asistente

    /** Ajustes con una pantalla: las secciones a la izquierda y la que se está viendo, a la derecha. */
    fun enDosPaneles(v: Vista): Boolean = (!doble || sesion == null) && !enAsistente && (v == AJUSTES || Paginas.seccionDe(v) != null)

    /** El ajuste desde el que se está escribiendo o eligiendo algo, o nulo si no se viene de Ajustes. */
    val ajusteDebajo: Vista? get() = vista.let { v -> if (enAsistente || recorrido.primera != AJUSTES || v !is Vista.Lista && v != Vista.Escribir) null else detras(v).lastOrNull { enDosPaneles(it) } }

    /** Qué va en cada pantalla. */
    val reparto: Reparto get() = Reparto(segunda, ajustes.dosPantallas, ajustes.intercambiar, sesion?.pantalla, enDosPaneles(vista), guia != null, ajustes.menuEntero)

    /** Bisel usa las dos pantallas. */
    val doble: Boolean get() = segunda != null && repositorio.valor.dosPantallas

    /** El menú está repartido entre las dos: las listas en una y el arte en otra. Con el menú entero arriba, la grande va como si fuera la única, salvo mientras se juega. */
    val repartida: Boolean get() = doble && (!repositorio.valor.menuEntero || sesion != null)

    // Biblioteca

    // Las listas son de [Catalogo]. Aquí queda por dónde se piden.

    private val formato by derivadoIgual { ajustes.tema }
    private val filasInicio by derivadoIgual { ajustes.filasInicio }
    private val ocultas by repositorio.mirar { ocultas }
    private val appsOcultas by repositorio.mirar { appsOcultas }
    private val pestanasOcultas by repositorio.mirar { pestanasOcultas }
    private val conPanel by repositorio.mirar { panelJuego }
    private val mosca by repositorio.mirar { if (mosca) moscaCosas else emptySet() }

    val juegos: List<Juego> get() = listas.juegos
    val porId: Map<String, Juego> get() = listas.porId
    val visibles: List<Juego> get() = listas.visibles
    val todas: List<Categoria> get() = listas.todas
    val categoriasVisibles: List<Categoria> get() = listas.categoriasVisibles
    val cuantosLocales: Int get() = locales.size

    fun esJuego(a: AppInstalada): Boolean = listas.esJuego(a)

    /** Lo demás: la sección Apps. */
    val soloApps by derivado { apps.filter { !esJuego(it) && it.paquete !in appsOcultas } }

    fun app(paquete: String): AppInstalada? = apps.firstOrNull { it.paquete == paquete }

    /** En Escaparate, lo reciente tiene su propia fila y no se repite entre las consolas. */
    val carpetas by derivado { if (formato == Tema.ESCAPARATE) categoriasVisibles.filter { it.id != RECIENTES && !(it.id == FAVORITOS && (enCintas && FilaInicio.FAVORITOS in filasInicio || favoritosArriba)) } else categoriasVisibles }

    val filaReciente by derivado { if (formato == Tema.ESCAPARATE && RECIENTES !in ocultas) listas.recientes else emptyList() }

    /** Con las consolas en cuadrícula solo cabe una fila encima. Si no es la de Seguir jugando, es la de favoritos. */
    val favoritosArriba: Boolean get() = formato == Tema.ESCAPARATE && !enCintas && filaReciente.isEmpty() && filaFavoritos.isNotEmpty()

    val filaFavoritos: List<Juego> get() = listas.favoritos
    val filaEmpezar: List<Juego> get() = listas.porEmpezar
    val filaMas: List<Juego> get() = listas.masJugados

    /** Al volver a Bisel y cuando Android avisa de que cambian la hora o el día. */
    fun mirarDia() { if (listas.mirarDia()) recolocar() }

    /** Qué parte de los juegos de una consola se está viendo. Al entrar en otra, todos. */
    var filtro by mutableStateOf(Filtro.TODOS)
        private set
    private var filtroDe by mutableStateOf("")

    /** La lista que se está filtrando. En la ficha se pregunta por ella varias veces en cada pulsación de L1 o R1. */
    private val filtrada by derivado { listas.filtrada(filtroDe, filtro) }

    /** Los filtros que dejarían algo a la vista y no lo dejarían todo, con cuántos juegos. */
    fun filtros(v: Vista): List<Pair<Filtro, Int>> =
        if (v !is Vista.Carpeta || !ajustes.filtros || v.categoria == RECIENTES || filtroEn(v) == Filtro.TODOS && pocos(v.categoria)) emptyList() else listas.filtros(v.categoria, filtroEn(v))

    /** Con tan pocos juegos se ven todos de un vistazo: no hace falta filtrarlos. */
    private fun pocos(categoria: String?): Boolean = todas.firstOrNull { it.id == categoria }?.let { it.juegos.size <= POCOS } == true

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

    val juegosPc: List<Juego> get() = listas.dePc
    val juegosStreaming: List<Juego> get() = listas.deStreaming
    val juegosPs5: List<Juego> get() = listas.enPs5

    fun juegosDe(v: Vista) = when (v) { Vista.Streaming -> juegosStreaming; Vista.Ps5 -> juegosPs5; else -> juegosPc }

    fun appsDe(v: Vista) = when (v) { Vista.Pc -> appsPc; Vista.Streaming -> appsStreaming; Vista.Ps5 -> appsPs5; else -> soloApps }

    val pestanas by derivado { Pestana.entries.filter { if (it == Pestana.JUGANDO) acompana && conPanel || quedado != null else it == Pestana.JUEGOS || it == Pestana.AJUSTES || it !in pestanasOcultas } }

    val pestana: Pestana
        get() = if (vista != VISTA_JUEGO && Paginas.seccionDe(vista) != null) Pestana.AJUSTES else when (vista) {
            Vista.Pc -> Pestana.PC
            Vista.Streaming -> Pestana.STREAMING
            Vista.Ps5 -> Pestana.PS5
            Vista.Apps -> Pestana.APPS
            Vista.Buscar -> Pestana.BUSCAR
            Vista.MiTiempo -> Pestana.TIEMPO
            VISTA_JUEGO -> Pestana.JUGANDO
            is Vista.Lista, Vista.Escribir, is Vista.Imagenes, is Vista.Leer, is Vista.Navegar, is Vista.Info, is Vista.Logros -> when (recorrido.primera) { VISTA_JUEGO -> Pestana.JUGANDO; null, is Vista.Lista -> Pestana.AJUSTES; Vista.Apps -> Pestana.APPS; Vista.Pc -> Pestana.PC; Vista.Streaming -> Pestana.STREAMING; Vista.Ps5 -> Pestana.PS5; Vista.MiTiempo -> Pestana.TIEMPO; Vista.Buscar -> if (Pestana.BUSCAR in pestanas) Pestana.BUSCAR else Pestana.JUEGOS; else -> Pestana.JUEGOS }
            else -> Pestana.JUEGOS
        }

    fun datos(j: Juego): Datos? = biblioteca.datos(j)

    // Búsqueda y escritura

    private val texto = Texto { sonar(Toque.TOPE); avisar(it) }
    val busqueda: String get() = texto.busqueda
    val escritura: Escritura? get() = texto.campo
    val campo: Pair<String, String> get() = texto.rotulo
    val teclado: Int get() = texto.teclado

    val encontrados by derivado { listas.buscar(busqueda) }

    /** Algo que no es un juego y coincide con lo que se busca. */
    class Hallado(val clase: String, val id: String, val titulo: String, val detalle: String, val verbo: String, val consola: Categoria? = null, val app: AppInstalada? = null, val icono: Icono? = null, val abrir: () -> Unit)

    val hallados by derivado {
        val q = busqueda
        if (q.isBlank()) return@derivado emptyList<Hallado>()
        // En inglés se busca lo que se lee, y el nombre en español también vale.
        fun casa(t: String) = Buscar.casa(t, q) || Textos.ingles && Buscar.casa(Textos.de(t), q)
        val consolas = categoriasVisibles.filter { it.id != RECIENTES && (casa(it.nombre) || casa(it.corto) || casa(it.id)) }.take(3)
            .map { k -> Hallado("Consolas", k.id, k.nombre, com.bisel.launcher.ui.cuantos(k.juegos.size), "Abrir", consola = k) { filtro = Filtro.TODOS; ir(Vista.Carpeta(k.id)) } }
        val suyas = soloApps.filter { Buscar.casa(it.nombre, q) }.take(4).map { a -> Hallado("Apps", a.paquete, a.nombre, "Abrir", "Abrir", app = a) { abrirApp(a) } }
        consolas + suyas + Paginas.buscar(this, ::casa).take(6)
    }

    val ultimasBusquedas: List<String> get() = ajustes.busquedas.take(BUSQUEDAS)

    /** Se guarda lo que sirvió para encontrar algo. Una letra suelta no dice nada. */
    private fun recordarBusqueda() {
        val t = busqueda.trim()
        if (t.length < 2 || ajustes.busquedas.firstOrNull() == t) return
        cambiar { copy(busquedas = (listOf(t) + busquedas.filter { !it.equals(t, true) }).take(BUSQUEDAS)) }
    }

    fun olvidarBusqueda(t: String) = cambiar { copy(busquedas = busquedas - t) }

    private fun repetirBusqueda(t: String) { texto.buscar(t); CaminoBuscar.resultados(zonas())?.let(::poner) }

    /** [recorta]: falso en las contraseñas, donde un espacio al final es parte de la clave. */
    fun escribir(titulo: String, explicacion: String, valor: String = "", secreto: Boolean = false, recorta: Boolean = !secreto, alTerminar: (String) -> Unit) {
        cerrarEscritura()
        val e = Escritura(titulo, explicacion, secreto, recorta, valor, alTerminar)
        texto.abrir(e)
        cambiandoDeVista { entrar(Vista.Escribir, Cursor(0, Teclado.INICIO)) }
        abrirMovil(e)
    }

    /** Se sale del campo por donde sea: se tira lo escrito, lo que se iba a hacer con ello y la página del móvil. */
    private fun cerrarEscritura() { cerrarMovil(); texto.cerrar() }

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

    val servidorRomm = ServidorRomm(ambito, secretos::get, secretos::set, { url, aparato -> Romm.aprobarEnMovil(url, aparato, sistema.modelo, sistema.version).also { Log.i("Bisel", "Código ${it.codigo}") } })

    fun aprobarRomm(s: Romm.Companion.Servidor) {
        ir(APROBAR)
        servidorRomm.aprobar(s.url) { r ->
            if (vista == APROBAR) volver()
            r.onSuccess { avisar(it); rommListo() }.onFailure { f ->
                sonar(Toque.ERROR)
                preguntar(Dialogo("No se ha podido emparejar", explicar(f), listOf("Cerrar" to {}, "Otro código" to { aprobarRomm(s) }), 1))
            }
        }
    }

    fun rommListo() { traerRomm() }

    override fun teclear(t: String) = texto.teclear(t)
    override fun borrar() = texto.borrar()

    private fun pulsar(i: Int) {
        when (val t = Teclado.tecla(teclado, i)) {
            Teclado.MAYUSCULAS -> texto.mayusculas()
            Teclado.SIGNOS -> texto.signos()
            Teclado.ESPACIO -> teclear(" ")
            Teclado.BORRAR -> borrar()
            Teclado.PEGAR -> sistema.portapapeles()?.let { teclear(if (escritura != null) it else it.trim()) } ?: avisar("No hay nada copiado")
            Teclado.HECHO -> terminarEscritura()
            else -> texto.letra(t)
        }
    }

    /** El juego sigue abierto en su emulador, o lo estaba la última vez que Bisel lo vio. */
    fun seguir(j: Juego): Boolean = j.remoto == null && j.consola == Consolas.ANDROID && quedado?.id == j.id || j.remoto == null && emulador(j)?.let { sesiones.ultimo(it.paquete) == j.id } == true

    override fun terminarEscritura() {
        if (vista == Vista.Buscar) { CaminoBuscar.resultados(zonas())?.let(::poner) ?: sonar(Toque.TOPE); return }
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
        is Vista.Navegar -> porId[v.juego]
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

    /** Lo que se ve en la muestra mientras se cambia un ajuste. Nulo si no se está en una página con muestra. */
    val muestrario by derivado { ajusteEnMuestra?.let { Paginas.muestrario(this, it) } }
    private val ajusteEnMuestra: Vista? get() = if (Paginas.conMuestra(vista)) vista else ajusteDebajo?.takeIf { Paginas.conMuestra(it) }

    fun renglones(v: Vista = vista): List<Renglon> = if (v == vista) propios else Paginas.renglones(this, v)

    fun zonas(v: Vista = vista): List<Zona> = when (v) {
        Vista.Inicio -> when {
            carpetas.isEmpty() && filaReciente.isEmpty() && !favoritosArriba -> emptyList()
            inicioEspecial == "Estantería" -> buildList {
                if (filaReciente.isNotEmpty() && ajustes.opcionesUna.estanteReciente) add(fila(Z_RECIENTES, filaReciente.size))
                if (filaFavoritos.isNotEmpty() && carpetas.none { it.id == FAVORITOS }) add(fila(Z_FAVORITOS, filaFavoritos.size))
                for (k in carpetas) if (k.juegos.isNotEmpty()) add(fila("fila:" + k.id, k.juegos.size))
            }
            inicioEspecial == "Carrusel" || inicioEspecial == "Inmersivo" -> listOf(fila(Z_FICHAS, carpetas.size), fila(Z_JUEGOS, listaJuegos(v).size))
            inicioEspecial == "Índice" -> minOf(ajustes.opcionesUna.renglones, renglonesEn(12f)).let { n -> listOf(Zona(Z_FICHAS, carpetas.size, 1, n), Zona(Z_JUEGOS, listaJuegos(v).size, 1, n)) }
            ajustes.tema == Tema.ESCAPARATE -> listOf(fila(Z_RECIENTES, filaReciente.size)) + (if (favoritosArriba) listOf(fila(Z_FAVORITOS, filaFavoritos.size)) else emptyList()) + rejillaConsolas() + if (enCintas) listOf(fila(Z_FAVORITOS, filaFavoritos.size), fila(Z_EMPEZAR, filaEmpezar.size), fila(Z_MAS_JUGADOS, filaMas.size)) else emptyList()
            ajustes.tema == Tema.VITRINA -> listOf(fila(Z_FICHAS, carpetas.size), rejillaJuegos(listaJuegos(v).size, carpetas.getOrNull(ficha)?.id))
            else -> listOf(rejillaConsolas())
        }
        is Vista.Carpeta -> listOf(rejillaJuegos(listaJuegos(v).size, v.categoria))
        is Vista.Ficha -> juegoDe(v)?.let { j ->
            // Con el menú arriba, lo demás se lee en la pantalla de abajo: aquí van todos los botones, en fila.
            if (doble && !repartida) accionesFicha(j).size.let { listOf(Zona(Z_ACCIONES, it, it)) }
            // Primero, jugar. Lo demás va debajo: en la otra pantalla o, si solo hay una, en la segunda parte de la ficha.
            else {
                val n = botonesDe(Z_MAS, j).size
                val filas = if (repartida && n > 4) 2 else 1
                val valores = if (repartida) valoresFicha(j).size else 0
                listOf(Zona(Z_ACCIONES, 1, 1), Zona(Z_PREMIO, if (premio(j) != null) 1 else 0, 1), Zona(Z_MAS, n, if (filas > 1) 3 else n.coerceAtLeast(1), filas), Zona(Z_VALORES, valores, 1, valores.coerceAtLeast(1)))
            }
        } ?: emptyList()
        is Vista.Logros -> listOf(Zona(Z_LOGROS, biblioteca.progreso[v.juego]?.logros?.size ?: 0, 1, 6))
        is Vista.Imagenes -> {
            val (c, f) = when (v.arte) { Arte.PORTADA -> (if (repartida) 4 else 5) to 2; Arte.FONDO -> 3 to (if (repartida) 4 else 3); Arte.LOGO -> 4 to 4; Arte.ICONO -> 6 to 4 }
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
        Vista.Apps -> listOf(rejillaApps(soloApps.size, if (repartida) 4 else 3))
        Vista.Buscar -> listOf(fila(Z_ENCONTRADOS, encontrados.size), Zona(Z_TECLAS, Teclado.TOTAL, Teclado.COLUMNAS, Teclado.TOTAL / Teclado.COLUMNAS),
            // Con las listas en una pantalla y el arte en la otra, las últimas dejan su sitio a lo que se encuentra.
            Zona(Z_HALLADOS, hallados.size, 1, hallados.size.coerceAtLeast(1)), Zona(Z_ULTIMAS, if (repartida && busqueda.isNotBlank()) 0 else ultimasBusquedas.size, BUSQUEDAS))
        // Con dos pantallas, las cifras van en la otra y aquí caben los juegos en lista.
        Vista.MiTiempo -> if (!hayTiempo) emptyList() else listOf(fila(Z_PERIODOS, Periodo.entries.size), miTiempo.juegos.size.let { n -> if (repartida) Zona(Z_JUGADOS, n, 1, renglonesEn(if (chica) 5f else 6f)) else fila(Z_JUGADOS, n) })
        Vista.Escribir -> listOf(Zona(Z_TECLAS, Teclado.TOTAL, Teclado.COLUMNAS, Teclado.TOTAL / Teclado.COLUMNAS))
        // Con una pantalla y el juego detrás de Bisel, lo que se puede hacer con él va en botones, en fila.
        VISTA_JUEGO.takeIf { quedado != null && !repartida } -> renglones(v).size.let { listOf(Zona(Z_RENGLONES, it, it.coerceAtLeast(1))) }
        // Lo de la pantalla va aparte, siempre a mano, entre las medidas y lo demás.
        VISTA_JUEGO.takeIf { acompana } -> listOf(fila(Z_PIE, botonesPantalla.size), Zona(Z_RENGLONES, renglones(v).size, 1, 4))
        is Vista.Lista -> listOf(Zona(Z_RENGLONES, renglones(v).size, if (v == TEMAS && enDosPaneles(v)) 3 else 1, when {
            v == PONME -> if (repartida) 7 else 6
            // En Ajustes, con una pantalla, encima va la muestra y debajo la explicación.
            enDosPaneles(v) -> 6
            else -> 6
        }))
        is Vista.Asistente -> listOf(Zona(Z_RENGLONES, renglones(v).size, 1, 7))
        is Vista.Leer, is Vista.Navegar, is Vista.Info -> emptyList()
    }

    private fun fila(nombre: String, total: Int) = Zona(nombre, total, total.coerceAtLeast(1), 1, Desplazamiento.HORIZONTAL)

    /** Las listas están en la pantalla pequeña. Con las pantallas cambiadas hay casi el doble de ancho. */
    val chica: Boolean get() = reparto.chica

    private fun rejillaApps(total: Int, filas: Int) = Zona(Z_APPS, total, if (chica) 5 else 8, filas, ajustes.desplazamiento)

    /** El inicio de Escaparate son dos filas que se deslizan, salvo que se hayan fijado filas o columnas. */
    val inicioEspecial: String get() = ajustes.formatoEspecial(repartida)

    fun juegosEstante(zona: String): List<Juego> = if (zona == Z_RECIENTES) filaReciente else if (zona == Z_FAVORITOS) filaFavoritos else
        carpetas.firstOrNull { "fila:" + it.id == zona }?.juegos.orEmpty()


    val enCintas by derivadoIgual {
        if (inicioEspecial == "Signature") return@derivadoIgual true
        ajustes.tema == Tema.ESCAPARATE && when (ajustes.consolasEn) {
            Colocacion.FILA -> true
            Colocacion.CUADROS -> false
            // Con dos pantallas, la de abajo es casi cuadrada y las consolas se ven mejor de varias en varias.
            Colocacion.AUTOMATICA -> !repartida && ajustes.columnasConsolas == 0 && ajustes.filasConsolas == 0
        }
    }

    /** Las consolas van en cuadrados, y las filas que quepan. */
    val enCuadros: Boolean get() = ajustes.tema == Tema.ESCAPARATE && !enCintas && ajustes.filasConsolas == 0 && (ajustes.columnasConsolas == 0 || ladoCuadro(ajustes.columnasConsolas) <= altoCuadros)

    private fun ladoCuadro(columnas: Int) = (if (chica) 532f else 880f) / columnas

    /** Lo que queda para las consolas debajo de la fila de arriba, si la hay. Con tan pocas columnas que un cuadrado no cabe, se usan casillas altas. */
    private val altoCuadros: Float get() = if (filaReciente.isNotEmpty() || favoritosArriba) (if (chica) 280f else if (repartida) 300f else 178f) else (if (chica) 370f else if (repartida) 390f else 262f)

    /** Cuánto más cabe con la interfaz encogida, o menos si se ha agrandado. */
    private val holgura: Float get() = 1f / ajustes.medida(!chica)

    /** Lo mismo para los renglones, que además dependen de la letra. */
    private fun renglonesEn(normales: Float) = (normales * holgura * 100 / ajustes.letra.coerceAtLeast(70)).roundToInt().coerceAtLeast(3)

    /** Las columnas y filas automáticas, contando con lo que mide la interfaz. Las listas siguen teniendo una columna. */
    private fun Pair<Int, Int>.alTamano(): Pair<Int, Int> = (if (first == 1) 1 else (first * holgura).roundToInt().coerceIn(2, 14)) to (second * holgura).roundToInt().coerceAtLeast(1)

    /** Lo que ocupan las listas, sin contar el tamaño de la interfaz. */
    private val medidasLista: Pair<Int, Int> get() = if (chica) 532 to 400 else if (repartida) 880 to 420 else when (ajustes.tema) { Tema.CARTEL -> 372 to 400; Tema.VITRINA -> 572 to 350; Tema.PANORAMICO -> 880 to 262; else -> 880 to 270 }

    /** Las filas que dejan cada casilla con su forma cuando solo se han elegido las columnas. */
    private fun filasPara(columnas: Int, forma: Float): Int {
        // En las listas, hasta dos columnas siguen siendo renglones. A partir de ahí el nombre no cabe y se pasa a casillas.
        if (ajustes.tema == Tema.TIPOGRAFICO || ajustes.tema == Tema.CARTEL && columnas <= 2) return renglonesEn(7f)
        val (ancho, alto) = medidasLista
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
        val (ancho, alto) = if (chica) 532f to 250f else if (repartida) 880f to 290f else 880f to 138f
        val columnas = s.columnas.siNo((ancho / (alto / (if (repartida) 2 else 1) * forma)).roundToInt().coerceIn(2, 10))
        return Zona(Z_PC, total, columnas, s.filas.siNo((alto / (ancho / columnas / forma)).roundToInt().coerceIn(1, 6)), ajustes.desplazamiento)
    }

    private fun zonaUna(id: String, total: Int, columnas: Int, filas: Int): Zona? {
        if (repartida) return null
        val flujo = ajustes.desplazamiento
        return when (ajustes.tema) {
            Tema.CARTEL -> Zona(id, total, 1, filas.siNo(renglonesEn(7f)).coerceIn(3, renglonesEn(8f)), flujo)
            Tema.PANORAMICO -> {
                val maximo = (4 * holgura).roundToInt().coerceIn(3, 5)
                val c = columnas.siNo(3).coerceIn(2, maximo)
                Zona(id, total, c, if (c == 2 || ajustes.letra > 125) 1 else 2, flujo)
            }
            else -> null
        }
    }

    private fun rejillaConsolas(): Zona {
        if (enCintas) return fila(Z_CONSOLAS, carpetas.size)
        zonaUna(Z_CONSOLAS, carpetas.size, ajustes.columnasConsolas, ajustes.filasConsolas)?.let { return it }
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

    /** En esa consola las carátulas van en grande. Las filas y columnas elegidas a mano mandan más. */
    fun enGrande(categoria: String?): Boolean = ajustes.caratulasGrandes && aSuAire(categoria)

    /** Se ve una sola fila de carátulas grandes, y debajo tiene que asomar la siguiente. */
    fun asoma(categoria: String?, z: Zona): Boolean = z.filas == 1 && z.total > z.columnas && (enGrande(categoria) || repartida && z.total <= POCOS && aSuAire(categoria))

    /** Las carátulas de esa consola se reparten solas: nadie ha elegido filas ni columnas. */
    fun aSuAire(categoria: String?): Boolean = ajustes.tema == Tema.ESCAPARATE &&
        ajustes.vistaDe(categoria) == VistaJuegos.CUADRICULA && ajustes.columnasJuegos <= 0 && ajustes.filasJuegos <= 0 && ajustes.rejillaConsola[categoria].let { it == null || it.all { n -> n <= 0 } }

    private fun rejillaJuegos(total: Int, categoria: String?): Zona {
        // Las columnas automáticas dependen de la forma de la carátula: las que llenan bien el alto disponible.
        val forma = Caratulas.proporcion(ajustes, categoria)
        val ancha = forma > 1.2f
        fun caben(ancho: Int, alto: Int) = (ancho / (alto * forma)).roundToInt().coerceIn(2, 10)
        val (c, f) = when (ajustes.tema) {
            Tema.ESCAPARATE -> if (chica) (if (ancha) 3 to 3 else if (forma > .9f) caben(532, 138) to 3 else caben(532, 196) to 2) else if (repartida) (if (ancha) 5 to 3 else if (forma > .9f) caben(880, 134) to 3 else caben(880, 190) to 2) else (if (ancha) 5 else caben(880, 124)) to 2
            Tema.VITRINA -> if (ancha) 3 to 3 else caben(if (chica) 532 else 572, 180) to 2
            Tema.CARTEL, Tema.TIPOGRAFICO -> 1 to 8
            Tema.PANORAMICO -> if (chica) 3 to 3 else 4 to 2
        }.alTamano()
        if (ajustes.enLista(categoria) && ajustes.tema != Tema.CARTEL && ajustes.tema != Tema.TIPOGRAFICO) return Zona(Z_JUEGOS, total, 1, renglonesEn(if (repartida) 8f else if (ajustes.tema == Tema.PANORAMICO || ajustes.tema == Tema.ESCAPARATE) 5f else 7f), ajustes.desplazamiento)
        val propia = ajustes.rejillaConsola[categoria]
        val pedidas = propia?.getOrNull(0) ?: ajustes.columnasJuegos
        val lineas = propia?.getOrNull(1) ?: ajustes.filasJuegos
        if (ajustes.vistaDe(categoria) == VistaJuegos.HORIZONTAL) {
            // Una fila que corre hacia los lados, con tantas columnas a la vista como carátulas llenan su alto.
            val (ancho, alto) = medidasLista
            val filas = lineas.siNo(1)
            val hueco = alto * holgura / filas - if (ajustes.titulosVisibles || ajustes.tema == Tema.PANORAMICO) 34 else 8
            return Zona(Z_JUEGOS, total, pedidas.siNo((ancho * holgura / (hueco.coerceAtLeast(40f) * if (ajustes.tema == Tema.PANORAMICO) 1.9f else forma)).roundToInt().coerceIn(2, 10)), filas, Desplazamiento.HORIZONTAL)
        }
        zonaUna(Z_JUEGOS, total, pedidas, lineas)?.let { return it }
        if (!repartida && ajustes.tema == Tema.VITRINA) {
            val maximo = ((if (ancha) 3 else 5) * holgura).roundToInt().coerceIn(2, 6)
            val visibles = pedidas.siNo(maximo).coerceAtMost(maximo)
            val alto = (600f / visibles - 10f) / forma + if (ajustes.titulosVisibles) 30f else 0f
            val automaticas = (360f / alto).roundToInt().coerceIn(1, 3)
            return Zona(Z_JUEGOS, total, visibles, lineas.siNo(automaticas).coerceAtMost(3), ajustes.desplazamiento)
        }
        val columnas = (propia?.getOrNull(0) ?: ajustes.columnasJuegos).siNo(c)
        // En la pantalla de las listas, con el arte en la otra, sobra alto: lo que manda es el ancho. Con una fila, asoma la siguiente.
        if (repartida && aSuAire(categoria) && total > 0) {
            val grande = enGrande(categoria)
            if (chica && (grande || total in 4..POCOS)) return (if (ancha) 2 to 2 else if (forma <= .9f) 3 to 1 else if (grande) 2 to 1 else 3 to 2).alTamano().let { (c, f) -> Zona(Z_JUEGOS, total, c, f, ajustes.desplazamiento) }
            if (!chica && (grande || total <= POCOS)) return (if (ancha) (if (grande) 3 else 4) to 2 else if (forma <= .9f) (if (grande || total <= 4) 4 else 5) to 1 else if (grande) 3 to 1 else 5 to 2).alTamano().let { (c, f) -> Zona(Z_JUEGOS, total, c, f, ajustes.desplazamiento) }
        }
        // Hasta doce, una fila y asoma la siguiente; con más, dos.
        if (enGrande(categoria)) return (if (total <= 12) (if (ancha || total <= 4) 4 else (4.2f / forma).roundToInt().coerceIn(3, 7)) to 1 else (if (ancha) 5 else (5f / forma).roundToInt().coerceIn(4, 8)) to 2).alTamano()
            .let { (c, f) -> Zona(Z_JUEGOS, total, c, f, ajustes.desplazamiento) }
        // Pocos juegos: una sola fila, y las carátulas se reparten el ancho.
        if (!repartida && ajustes.tema == Tema.ESCAPARATE && total in 1..minOf(c, POCOS) && columnas == c && (propia?.getOrNull(1) ?: ajustes.filasJuegos) <= 0) return Zona(Z_JUEGOS, total, total.coerceAtLeast(minOf(c, if (ancha) 4 else 7)), 1, ajustes.desplazamiento)
        // Dos o tres juegos en la pantalla pequeña: una sola fila, con las carátulas grandes.
        if (chica && ajustes.tema == Tema.ESCAPARATE && forma <= 1f && total in 1..3 && columnas == c && (propia?.getOrNull(1) ?: ajustes.filasJuegos) <= 0) return Zona(Z_JUEGOS, total, 3, 1, ajustes.desplazamiento)
        return Zona(Z_JUEGOS, total, columnas, (propia?.getOrNull(1) ?: ajustes.filasJuegos).siNo(if (columnas == c) f else filasPara(columnas, if (ajustes.tema == Tema.PANORAMICO) 1.9f else forma)), ajustes.desplazamiento)
    }

    private fun Int.siNo(automatico: Int) = if (this > 0) this else automatico

    fun seleccion(zona: String, v: Vista = vista): Int = recorrido.seleccion(zona, v)
    fun zonaDe(v: Vista): Pair<String, Int>? = zonaActual(v)
    /** Por dónde va una zona aunque ahora no se esté en ella. */
    fun lugarEn(zona: String, v: Vista): Int = recorrido.lugarEn(zona, v)
    private fun zonaActual(v: Vista = vista): Pair<String, Int>? = recorrido.zonaActual(v)

    /** Lo que debe enseñar la pantalla de arriba. */
    fun categoriaDestacada(v: Vista = vista): Categoria? = zonaActual(v)?.takeIf { it.first == Z_CONSOLAS || it.first == Z_FICHAS }?.let { carpetas.getOrNull(it.second) }

    fun juegoDestacado(v: Vista = vista): Juego? {
        if (v !is Vista.Lista || v == PONME) juegoDe(v)?.let { return it }
        val (zona, i) = zonaActual(v) ?: return null
        if (zona.startsWith("fila:")) return juegosEstante(zona).getOrNull(i)
        return when (zona) {
            Z_RECIENTES -> filaReciente.getOrNull(i)
            Z_FAVORITOS -> filaFavoritos.getOrNull(i)
            Z_EMPEZAR -> filaEmpezar.getOrNull(i)
            Z_MAS_JUGADOS -> filaMas.getOrNull(i)
            Z_JUEGOS -> listaJuegos(v).getOrNull(i)
            Z_FICHAS -> listaJuegos(v).firstOrNull()
            Z_PC -> juegosDe(v).getOrNull(i)
            Z_ENCONTRADOS -> encontrados.getOrNull(i)
            Z_JUGADOS -> miTiempo.juegos.getOrNull(i)?.first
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
            Z_JUGADOS -> cerca(miTiempo.juegos.map { it.first }, i)
            // Desde una consola se entra en ella: el juego que se verá primero.
            Z_CONSOLAS -> listOfNotNull(carpetas.getOrNull(i)?.let { juegoDestacado(Vista.Carpeta(it.id)) })
            else -> cerca(juegosEstante(zona), i)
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
    override fun mover(d: Direccion, repetida: Boolean) {
        rumbo.corre = repetida
        dialogo?.let { x ->
            val n = (eleccion + if (d == Direccion.DERECHA || d == Direccion.ABAJO) 1 else -1).coerceIn(x.opciones.indices)
            if (n != eleccion) { eleccion = n; sonar(Toque.MOVER, repetida) } else if (!repetida) sonar(Toque.TOPE)
            return
        }
        if (rapido) return moverRapido(d, repetida)
        if (vista is Vista.Leer) { if (leyendo?.mover(d) == true) sonar(Toque.MOVER, repetida) else tope(d, repetida); return }
        if (vista is Vista.Navegar) { navegando?.mover(d) { if (it) sonar(Toque.MOVER, repetida) else tope(d, repetida) }; return }
        if (vista is Vista.Info) { if (bajarTexto(d, .3f)) sonar(Toque.MOVER, repetida) else tope(d, repetida); return }
        val z = zonas()
        val antes = cursor.ajustar(z)
        if (z.getOrNull(antes.zona)?.nombre == Z_RENGLONES && z[antes.zona].columnas == 1 && (d == Direccion.IZQUIERDA || d == Direccion.DERECHA)) {
            val r = renglones().getOrNull(antes.indice)
            val c = r?.cambiar
            if (c != null) { if (!repetida || r.repite) { c(if (d == Direccion.DERECHA) 1 else -1); sonarValor(renglones().getOrNull(antes.indice)?.valor, repetida) }; return }
            // En Ajustes, con las secciones a la vista, la derecha entra en la que está elegida.
            if (d == Direccion.DERECHA && enDosPaneles(vista) && r?.tipo == Renglon.Tipo.ENTRA && r.abrir != null) { if (!repetida) { sonar(Toque.ACEPTAR); r.abrir.invoke() }; return }
            // Y la izquierda vuelve a la columna de la que se viene.
            if (d == Direccion.IZQUIERDA && enDosPaneles(vista) && vista != AJUSTES && recorrido.anterior != null) { if (!repetida) volver(); return }
            return tope(d, repetida)
        }
        if (z.getOrNull(antes.zona)?.nombre == Z_VALORES && (d == Direccion.IZQUIERDA || d == Direccion.DERECHA)) {
            if (!repetida) { juegoFicha?.let { valoresFicha(it).getOrNull(antes.indice) }?.cambiar?.invoke(if (d == Direccion.DERECHA) 1 else -1); sonar(Toque.MOVER, repetida) }
            return
        }
        var ahora = if (vista == Vista.Inicio && inicioEspecial == "Índice") {
            when {
                d == Direccion.DERECHA && antes.zona == 0 && z.getOrNull(1)?.total != 0 -> Cursor(1, lugarEn(Z_JUEGOS, vista))
                d == Direccion.IZQUIERDA && antes.zona == 1 -> Cursor(0, ficha)
                d == Direccion.DERECHA || d == Direccion.IZQUIERDA -> null
                else -> recorrido.paso(d)?.takeIf { it.zona == antes.zona }
            }
        } else if (vista == Vista.Buscar && repartida) CaminoBuscar.apilado(d, z, antes) { recorrido.puesto(z[it]) ?: if (it == CaminoBuscar.TECLADO) Teclado.INICIO else 0 }
        else if (vista == Vista.Buscar) CaminoBuscar.paso(d, z, antes, recorrido.puesto(z[CaminoBuscar.TECLADO]) ?: Teclado.INICIO)
        else recorrido.paso(d)
        if (ahora == null && vista == TEMAS && d == Direccion.IZQUIERDA && recorrido.anterior != null) { if (!repetida) volver(); return }
        if (ahora == null) return tope(d, repetida)
        // En Vitrina, siempre en la consola que se está viendo.
        if (ahora.zona != antes.zona && z[ahora.zona].nombre == Z_FICHAS) ahora = ahora.copy(indice = ficha.coerceIn(0, z[ahora.zona].total - 1))
        poner(ahora)
        avanzar(d, repetida)
        alSeleccionar()
    }

    /** Por dónde va el texto de la página de datos. Lo que mide lo dice quien lo dibuja. */
    var altoInfo by mutableStateOf(0)
        private set
    var topeInfo = 0
    var hojaInfo = 0

    private fun bajarTexto(d: Direccion, cuanto: Float): Boolean {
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

    private val velocidad = Velocidad()
    private var esperaCalma: Job? = null

    /** Lo elegido ha dado un paso. Cada uno cuenta siempre: lo que cambia con la velocidad es cuánto se destaca. */
    private fun avanzar(d: Direccion, repetida: Boolean) {
        rumbo.paso = velocidad.avanza(d, SystemClock.uptimeMillis(), repetida)
        esperarCalma()
        sonar(Toque.MOVER, repetida)
    }

    /** Una ráfaga no se suelta: acaba cuando deja de llegar otro toque. */
    private fun esperarCalma() {
        esperaCalma?.cancel()
        val falta = velocidad.falta(SystemClock.uptimeMillis()) ?: return
        esperaCalma = ambito.launch { delay(falta); if (velocidad.calma(SystemClock.uptimeMillis())) posarse() }
    }

    override fun soltado() { if (velocidad.suelta()) posarse() else esperarCalma() }

    /** Lo elegido recupera su tamaño, una sola vez. */
    private fun posarse() { rumbo.paso = Avance.TOQUE; sonar(Toque.PARAR) }

    /** Se ha llegado al final o se hace otra cosa: el recorrido se acaba aquí. */
    private fun pararse() { esperaCalma?.cancel(); velocidad.olvida(); rumbo.paso = Avance.TOQUE }

    private fun tope(d: Direccion, repetida: Boolean) {
        pararse()
        if (!repetida) { golpe = Golpe(d); sonar(Toque.TOPE) }
    }

    private fun alSeleccionar() {
        zonaActual()?.let { (zona, i) ->
            if (zona == Z_FICHAS && ficha != i) { ficha = i; recorrido.olvidar(Vista.Inicio, Z_JUEGOS) }
            if (zona == Z_PERIODOS) ponerPeriodo(Periodo.entries[i])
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
    override fun saltar(paso: Int, repetida: Boolean) {
        if (dialogo != null || rapido) return
        rumbo.corre = repetida
        val hacia = if (paso > 0) Direccion.ABAJO else Direccion.ARRIBA
        if (vista is Vista.Navegar) { navegando?.saltar(paso) { if (it) sonar(Toque.MOVER, repetida) else tope(hacia, repetida) }; return }
        if (vista is Vista.Leer) { if (leyendo?.let { if (it.documento.esTexto) it.pantalla(paso) else it.pasar(paso) } == true) sonar(Toque.MOVER, repetida) else tope(hacia, repetida); return }
        if (vista is Vista.Info) { if (bajarTexto(hacia, .85f)) sonar(Toque.MOVER, repetida) else tope(hacia, repetida); return }
        if (zonaActual() == null) return
        poner(recorrido.pagina(paso) ?: return tope(hacia, repetida))
        avanzar(hacia, repetida)
        alSeleccionar()
    }

    /** Letra a la que se acaba de saltar: se ve en grande un momento. */
    var letra by mutableStateOf<String?>(null)
        private set
    private var quitarLetra: Job? = null

    /** Gatillos y stick derecho a los lados: al primer juego de la letra siguiente o de la anterior. */
    override fun saltarLetra(paso: Int, repetida: Boolean) {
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
        avanzar(hacia, repetida)
        letra = inicial(lista[n])
        quitarLetra?.cancel()
        quitarLetra = ambito.launch { delay(700); letra = null }
    }

    fun irAFilaInicio(nombre: String) {
        if (vista != Vista.Inicio || repartida || inicioEspecial != "Signature") return
        val z = zonas()
        val n = z.indexOfFirst { it.nombre == nombre && it.total > 0 }
        if (n < 0 || zonaActual()?.first == nombre) return
        poner(Cursor(n, lugarEn(nombre, vista).coerceIn(0, z[n].total - 1)))
        alSeleccionar()
        sonar(Toque.MOVER)
    }

    fun tocar(zona: String, indice: Int) {
        val z = zonas()
        val n = z.indexOfFirst { it.nombre == zona }
        if (n < 0) return
        val nuevo = Cursor(n, indice)
        val directo = !zona.startsWith("fila:") && zona !in setOf(Z_RECIENTES, Z_FAVORITOS, Z_EMPEZAR, Z_MAS_JUGADOS, Z_CONSOLAS, Z_JUEGOS, Z_FICHAS, Z_ENCONTRADOS, Z_PC, Z_PERIODOS, Z_JUGADOS)
        val repetido = cursor.ajustar(z) == nuevo
        rumbo.corre = false
        poner(nuevo)
        alSeleccionar()
        if (directo || repetido) aceptar()
        else if (!repartida && vista == Vista.Inicio && inicioEspecial.isNotEmpty()) sonar(Toque.MOVER)
    }

    /** Lo que se haría al mantener Start, sobre qué juego y desde dónde. Si algo de esto cambia, es otra cosa. */
    data class Sujeto(val vista: Vista, val zona: String, val accion: String, val de: String)

    override fun queMantiene(): Sujeto? = if (ocupado || tapado) null else Botones.de(this)[Boton.JUGAR]?.let { Sujeto(vista, zonaActual()?.first.orEmpty(), it.texto, it.de) }

    // Lo que necesita saber el mando
    override val tapado: Boolean get() = dialogo != null || rapido
    override val ocupado: Boolean get() = abriendo != null
    override val puedeCambiar: Boolean get() = segunda != null && !enAsistente
    override val cambiados: Boolean get() = ajustes.botonesCambiados
    override val enTeclas: Boolean get() = seleccion(Z_TECLAS) >= 0

    /** Un botón del mando. */
    override fun pulsar(b: Boton) = enUnaPulsacion { alPulsar(b) }

    private fun alPulsar(b: Boton) {
        if (ocupado) return
        if (b != Boton.L2 && b != Boton.R2) pararse()
        (Botones.ahora(this)[b] ?: return sonar(Toque.TOPE)).orden()
    }

    fun cerrarDialogo() { sonar(Toque.VOLVER); dialogo = null }

    var dialogo by mutableStateOf<Dialogo?>(null)
        private set
    /** La opción señalada en la pregunta. */
    var eleccion by mutableStateOf(0)
        private set

    fun responder(i: Int) = enUnaPulsacion { alResponder(i) }

    private fun alResponder(i: Int) {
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

    /** Se ha abierto desde Bisel una app que exporta juegos, de PC o de streaming. */
    private var fueAlCliente = false

    /** Lo que haya exportado y lo que ofrezca como accesos directos. Si no hay nada nuevo, explica cómo hacerlo. [callado]: al volver de una de esas apps, también con los de PC. */
    fun traerDeCliente(callado: Boolean = false) {
        if (buscandoRed) return
        if (!acceso) { if (!callado) darAcceso(); return }
        buscandoRed = true
        val app = cliente?.let(::nombre) ?: "Nightjar"
        if (!callado) avisar("Buscando los juegos de $app")
        ambito.launch {
            try {
                val antes = juegosStreaming.size
                val antesPc = juegosPc.size
                val (nuevos, carpetas) = withContext(Dispatchers.IO) {
                    val paquetes = appsStreaming.map { it.paquete }
                    val l = Exportados.accesos(sistema.contexto, paquetes).map { e -> e.copy(nombreEquipo = e.nombreEquipo.ifEmpty { ajustes.equipos.firstOrNull { it.uuid.isNotEmpty() && e.equipo.startsWith(it.uuid, true) }?.nombre ?: "" }) }
                    val n = if (l.isEmpty()) 0 else Exportados.anadir(Exportados.raiz(ajustes), l, locales.filter { JuegosPc.esStreaming(it.ruta) }.map { File(it.ruta) })
                    l.forEach { runCatching { Exportados.caratula(sistema.contexto, it, paquetes) } }
                    n to Exportados.buscar(sistema.volumenes()).filter { c -> callado || c.listFiles().orEmpty().any { JuegosPc.esStreaming(it.path) } }.map { it.absolutePath }
                }
                leerTambien(carpetas)
                if (nuevos > 0) leerLosDeBisel(Exportados.raiz(ajustes))
                if (nuevos > 0 || carpetas.isNotEmpty()) releer()
                val mas = juegosStreaming.size - antes
                val masPc = juegosPc.size - antesPc
                if (callado && masPc > 0) avisar(if (masPc == 1) "1 juego nuevo en PC" else "$masPc juegos nuevos en PC")
                if (mas > 0) { avisar(if (mas == 1) "1 juego nuevo en Streaming" else "$mas juegos nuevos en Streaming"); if (vista == CLIENTE) raiz(Vista.Streaming); if (!callado) verLosEncontrados(Vista.Streaming) }
                else if (!callado && juegosStreaming.isEmpty() && carpetas.isNotEmpty()) avisar(sinLeer(carpetas), true)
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

    fun buscarExportados() { if (acceso) buscarLosDeAqui() else darAcceso() }

    private fun buscarLosDeAqui(): Unit = enRed("Buscando juegos exportados") {
        val antes = juegosPc.size
        val hay = withContext(Dispatchers.IO) { Exportados.buscar(sistema.volumenes()).filter { c -> c.listFiles().orEmpty().any { it.extension.lowercase() in JuegosPc.extensiones && !JuegosPc.esStreaming(it.path) } }.map { it.absolutePath } }
        if (hay.isEmpty()) return@enRed Paginas.comoExportar(this)
        leerTambien(hay)
        avisar("Leyendo tus juegos")
        releer()
        verLosEncontrados(Vista.Pc)
        val mas = juegosPc.size - antes
        when {
            mas > 0 -> avisar(if (mas == 1) "1 juego nuevo en PC" else "$mas juegos nuevos en PC")
            juegosPc.isEmpty() -> avisar(sinLeer(hay), true)
            else -> avisar("No hay juegos nuevos")
        }
    }

    /** Añade las carpetas con juegos exportados a las que no se llega desde las elegidas, aunque estén dentro de una. */
    private fun leerTambien(carpetas: List<String>) {
        val faltan = carpetas.distinct().filter { c -> ajustes.raices.none { Escaner.alcanzaPc(File(it), File(c)) } }
        if (faltan.isNotEmpty()) cambiar { copy(raices = (raices + faltan).distinct()) }
    }

    /** Los que escribe Bisel van en «streaming», dentro de [raiz]. */
    private fun leerLosDeBisel(raiz: File) {
        if (ajustes.raices.none { Escaner.alcanzaPc(File(it), File(raiz, "streaming")) }) cambiar { copy(raices = raices + raiz.absolutePath) }
    }

    /** Vuelve a leer las carpetas y espera a que se vean los juegos. */
    private suspend fun releer() {
        escanear(Motivo.CALLADA)
        for (t in 1..400) { delay(150); if (!buscando) break }
    }

    private fun sinLeer(carpetas: List<String>) = "Hay juegos exportados que Bisel no ha podido leer, en ${carpetas.joinToString(", ") { it.substringAfterLast('/') }}"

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
                val raiz = Exportados.raiz(ajustes)
                secretos["anfitrion.$uuid"] = clave
                leerLosDeBisel(raiz)
                conPc(q) { copy(uuid = uuid, huella = huella, traidos = System.currentTimeMillis()) }
                escanear(Motivo.CALLADA)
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
        var como = Widgets.Pulsado.VACIO
        if (sesiones.ocupada) return
        sonar(Toque.LANZAR)
        cruce = null
        sesiones.abrirSuelto(j, if (quieto) 0 else 450, {
            val toque = ajustes.juegosPs5.firstOrNull { it.widget == id }?.toque ?: -1
            como = runCatching { widgets.pulsar(id, toque) }.onFailure { android.util.Log.w("Bisel", "widget", it) }.getOrDefault(Widgets.Pulsado.VACIO)
            como == Widgets.Pulsado.SI
        }) { hecho ->
            // Se ha pulsado, pero solo vale si se ha abierto algo.
            if (hecho) cambiar { copy(historial = historial + (j.id to (historial[j.id] ?: Registro(0, 0)).copy(ultima = System.currentTimeMillis()))) }
            else {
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
            leerLosDeBisel(raiz)
            escanear(Motivo.CALLADA)
            avisar(if (n == 0) "${e.app} ya estaba en Streaming" else "${e.app} está ahora en Streaming")
        }
        return true
    }

    // Pantallas

    /**
     * El stick derecho apretado, que sirve en cualquier sitio, con las mismas condiciones que Select: detrás de una
     * pregunta, abriendo un juego o a medio escribir no se mueve nada. El menú rápido se cierra primero.
     */
    override fun cambiarConStick() {
        if (abriendo != null) return
        if (dialogo != null || vista == Vista.Escribir) return sonar(Toque.TOPE)
        rapido = false
        cambiarPantallas()
    }

    /** Lo de arriba pasa abajo y lo de abajo, arriba. Con un juego en marcha, cambia de sitio el juego. */
    fun cambiarPantallas() {
        when (reparto.alCambiar(Consola.disponible)) {
            Reparto.Cambio.UNA_SOLA -> { sonar(Toque.TOPE); avisar("Esta consola tiene una sola pantalla") }
            Reparto.Cambio.MUEVE_EL_JUEGO -> { sonar(Toque.SECCION); pasarDePantalla() }
            Reparto.Cambio.JUEGO_FIJO -> { sonar(Toque.TOPE); avisar("Aquí no se puede mover un juego en marcha") }
            Reparto.Cambio.APAGADA -> { sonar(Toque.TOPE); avisar("Activa antes las dos pantallas en Ajustes, Pantallas y controles") }
            Reparto.Cambio.MENU_ARRIBA -> { sonar(Toque.TOPE); avisar("Con el menú entero, va siempre en la pantalla de arriba") }
            Reparto.Cambio.CAMBIA -> { sonar(Toque.SECCION); intercambiar() }
        }
    }

    // Menú rápido

    override var rapido by mutableStateOf(false)
        private set
    var enRapido by mutableStateOf(0)
        private set
    val renglonesRapido by derivado { if (rapido) Paginas.rapido(this) else emptyList() }

    fun abrirRapido() { enRapido = 0; rapido = true; sonar(Toque.ABRIR_MENU); leerControles() }

    fun cerrarRapido() { if (rapido) sonar(Toque.CERRAR_MENU); rapido = false }

    private fun moverRapido(d: Direccion, repetida: Boolean) {
        val lista = renglonesRapido
        when (d) {
            Direccion.ARRIBA, Direccion.ABAJO -> {
                val n = (enRapido + if (d == Direccion.ABAJO) 1 else -1).coerceIn(0, (lista.size - 1).coerceAtLeast(0))
                if (n != enRapido) { enRapido = n; sonar(Toque.MOVER, repetida) } else if (!repetida) sonar(Toque.TOPE)
            }
            else -> lista.getOrNull(enRapido)?.let { r -> if (r.cambiar == null) { if (!repetida) sonar(Toque.TOPE) } else if (!repetida || r.repite) { r.cambiar.invoke(if (d == Direccion.DERECHA) 1 else -1); sonarValor(renglonesRapido.getOrNull(enRapido)?.valor, repetida) } }
        }
    }

    fun tocarRapido(i: Int) = enUnaPulsacion { alTocarRapido(i) }

    private fun alTocarRapido(i: Int) {
        val r = renglonesRapido.getOrNull(i) ?: return
        enRapido = i
        if (r.abrir != null || r.cambiar != null) pulsacion++
        if (r.abrir != null) { sonar(Toque.ACEPTAR); rapido = false; r.abrir.invoke() } else if (r.cambiar != null) { r.cambiar.invoke(1); sonarValor(renglonesRapido.getOrNull(i)?.valor) } else sonar(Toque.TOPE)
    }

    /** Por qué no hay ningún juego a la vista y qué lo arregla. Sin [orden], no hay nada que pulsar. */
    class SinNada(val titulo: String, val texto: String, val verbo: String = "", val orden: (() -> Unit)? = null)

    /** Lo dicen igual el mensaje, su botón, la línea de ayuda y el mando. */
    fun vacio(v: Vista = vista): SinNada = when {
        v == Vista.MiTiempo -> SinNada("Aún no hay nada que contar", "Abre un juego desde Bisel. Al volver, aquí verás cuánto has jugado y a qué.")
        !acceso -> SinNada("Falta un permiso", "Para encontrar tus ROMs y sus carátulas, Bisel necesita acceso a los archivos.", "Dar permiso") { darAcceso() }
        buscando -> SinNada("Buscando juegos", "La primera vez puede tardar un poco.")
        v is Vista.Carpeta -> SinNada("Aquí no hay nada", "Vuelve para ver tus consolas.")
        todas.isNotEmpty() -> SinNada("Todo está oculto", "Elige qué consolas quieres volver a ver. No se ha borrado ningún juego.", "Mostrar categorías") { ir(Vista.Lista("categorias")) }
        juegos.isNotEmpty() -> SinNada("Todos tus juegos están ocultos", "Elige cuáles quieres volver a ver.", "Ver ocultos") { ir(Vista.Lista("ocultos")) }
        ajustes.raices.isEmpty() -> SinNada("No hay juegos todavía", "Elige la carpeta que contiene tus consolas. Cada subcarpeta (ps2, switch, 3ds) será una categoría.", "Elegir carpeta") { elegirCarpetaDeRoms() }
        listas.sinCarpetas -> SinNada("No encuentro tus carpetas", "Puede que falte la tarjeta. Ponla y reinténtalo; tus ajustes siguen como estaban.", "Reintentar") { actualizarSistema(); escanear() }
        listas.ilegibles -> SinNada("No puedo leer tus carpetas", "Están ahí, pero no dejan ver lo que hay dentro. Comprueba la tarjeta y reinténtalo; tus ajustes siguen como estaban.", "Reintentar") { actualizarSistema(); escanear() }
        else -> SinNada("No hay juegos en tus carpetas", "Cada consola va en una subcarpeta con su nombre: ps2, switch, 3ds.", "Revisar carpetas") { ir(Vista.Lista("biblioteca")) }
    }

    fun aceptar() = enUnaPulsacion { alAceptar() }

    private fun alAceptar() {
        if (vista is Vista.Navegar) { navegando?.pulsar { sonar(if (it) Toque.ACEPTAR else Toque.TOPE) }; return }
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
        if (zona == Z_ENCONTRADOS || zona == Z_HALLADOS) recordarBusqueda()
        when (if (zona.startsWith("fila:")) Z_JUEGOS else zona) {
            Z_RECIENTES, Z_FAVORITOS, Z_EMPEZAR, Z_MAS_JUGADOS, Z_JUEGOS, Z_PC, Z_ENCONTRADOS, Z_JUGADOS -> juegoDestacado()?.let { if (juegaAlAceptar(zona, it)) jugar(it) else verFicha(it) }
            Z_CONSOLAS -> carpetas.getOrNull(i)?.let { filtro = Filtro.TODOS; ir(Vista.Carpeta(it.id)) }
            Z_FICHAS -> mover(if (inicioEspecial == "Índice") Direccion.DERECHA else Direccion.ABAJO)
            Z_TECLAS -> pulsar(i)
            Z_HALLADOS -> hallados.getOrNull(i)?.abrir?.invoke()
            Z_ULTIMAS -> ultimasBusquedas.getOrNull(i)?.let(::repetirBusqueda)
            Z_APPS -> appsDe(vista).getOrNull(i)?.let(::abrirApp)
            Z_EQUIPOS -> fichasDe(vista).getOrNull(i)?.orden?.invoke()
            Z_ACCIONES, Z_PREMIO, Z_MAS -> juegoFicha?.let { j -> botonesDe(zona, j).getOrNull(i)?.orden?.invoke() }
            Z_VALORES -> juegoFicha?.let { j -> valoresFicha(j).getOrNull(i)?.cambiar?.invoke(1) }
            Z_PERIODOS -> if (miTiempo.juegos.isNotEmpty()) mover(Direccion.ABAJO)
            Z_ARTES -> if (hallazgos.isNotEmpty()) mover(Direccion.ABAJO)
            Z_OPCIONES -> hallazgos.getOrNull(i)?.let(::ponerImagen)
            Z_PIE -> (vista as? Vista.Imagenes)?.let { v -> pieImagenes(v, i) } ?: if (vista == VISTA_JUEGO && i == 2) ponerPanelEncima(false) else if (vista == VISTA_JUEGO) ponerLuz(if (i == 1) Luz.APAGADA else if (luz == Luz.ATENUADA) Luz.NORMAL else Luz.ATENUADA) else Unit
            Z_RENGLONES -> renglones().getOrNull(i)?.let { r -> r.abrir?.invoke() ?: r.cambiar?.let { pasar(i, it); renglones().getOrNull(i)?.valor.let { v -> if (v == "Sí" || v == "No") sonarValor(v) } } }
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
        sonarValor(renglones().getOrNull(i)?.valor)
    }

    fun tocarValorRapido(i: Int, paso: Int) { renglonesRapido.getOrNull(i)?.cambiar?.let { enRapido = i; it(paso); sonarValor(renglonesRapido.getOrNull(i)?.valor) } }

    private var midiendo: Job? = null

    /** Mide un rato en el inicio, sin que nadie toque nada, y dice qué es lo que trabaja. */
    fun comprobarConsumo() = preguntar("¿Comprobar el consumo?", "Bisel vuelve al inicio y mide durante un minuto. Cierra antes los juegos y no toques nada hasta que salga el resultado.", "Empezar") {
        midiendo?.cancel()
        midiendo = ambito.launch {
            irAInicio()
            avisar("Midiendo durante un minuto. No toques nada")
            val donde = cursor
            val formato = inicioEspecial.ifEmpty { ajustes.tema.nombre }
            val r = Consumo.medir(sistema.contexto, ajustes, formato, doble, Consolas.todas.any { Caratulas.modelo(it.id) != null })
            // Moverse por Bisel también es trabajo: con eso el resultado diría lo que no es.
            if (sesion != null || dialogo != null || rapido) return@launch avisar("La medida no vale", true)
            if (vista != Vista.Inicio || cursor != donde) preguntar(Dialogo("La medida no vale", "Se ha tocado algo mientras se medía. Moverse por Bisel también gasta, y el resultado diría lo que no es.", listOf("Cerrar" to {})))
            else preguntar(Dialogo(r.titulo, r.texto, listOf("Cerrar" to {}) + listOfNotNull(r.detalle?.let { d -> "Ver más" to { preguntar(Dialogo("Qué trabaja en la consola", d, listOf("Cerrar" to {}))) } })))
        }
    }

    fun verCierre() {
        val t = Cierres.ultimo(sistema.contexto) ?: return avisar("Bisel no se ha cerrado solo")
        preguntar(Dialogo("Último cierre", Cierres.resumen(t), listOf("Cerrar" to {})))
    }

    fun abrirFicha(j: Juego) = verFicha(j)

    /** En Seguir jugando se juega con una pulsación. En lo demás, si así se ha elegido. */
    fun juegaAlAceptar(zona: String, j: Juego): Boolean = j.remoto == null && (zona == Z_RECIENTES || ajustes.jugarDirecto || vista == Vista.Inicio && zona == Z_JUEGOS && carpetas.getOrNull(ficha)?.id == RECIENTES)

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
        mudar(perdidos.mapNotNull { j -> por[j.remoto!!.id]?.let { j.id to it } }.toMap())
    }

    /** Un juego ha pasado a llamarse de otra forma: su ficha, el cursor y todo lo que se le hubiera puesto van con él. */
    private fun mudar(cambios: Map<String, String>) {
        if (cambios.isEmpty()) return
        fun de(v: Vista): Vista = when (v) {
            is Vista.Ficha -> cambios[v.juego]?.let { Vista.Ficha(it) }
            is Vista.Info -> cambios[v.juego]?.let { Vista.Info(it) }
            is Vista.Logros -> cambios[v.juego]?.let { Vista.Logros(it) }
            is Vista.Lista -> cambios[v.dato]?.let { Vista.Lista(v.id, it) }
            else -> null
        } ?: v
        recorrido.renombrar(cambios, ::de)
        val a = ajustes
        if (cambios.keys.any { it in a.favoritos || it in a.ocultos || it in a.notas || it in a.titulos }) cambiar {
            copy(favoritos = favoritos.mapTo(LinkedHashSet()) { cambios[it] ?: it }, ocultos = ocultos.mapTo(LinkedHashSet()) { cambios[it] ?: it }, notas = notas.mapKeys { cambios[it.key] ?: it.key }, titulos = titulos.mapKeys { cambios[it.key] ?: it.key })
        }
    }

    /** El emulador que Bisel puede instalar para ese juego. */
    fun instalable(j: Juego): Gestionada? = actualizador.apps.firstOrNull { j.consola in it.consolas && it.version == null }

    /** Los juegos entre los que estaba el de la ficha, en el mismo orden. */
    fun vecinos(): List<Juego> {
        if (vista !is Vista.Ficha) return emptyList()
        val v = recorrido.anterior ?: return emptyList()
        return when (val zona = recorrido.zonaRecordada(v)) { Z_RECIENTES -> filaReciente; Z_FAVORITOS -> filaFavoritos; Z_EMPEZAR -> filaEmpezar; Z_MAS_JUGADOS -> filaMas; Z_JUEGOS -> listaJuegos(v); Z_PC -> juegosDe(v); Z_ENCONTRADOS -> encontrados; Z_JUGADOS -> miTiempo.juegos.map { it.first }; null -> emptyList(); else -> juegosEstante(zona) }
    }

    /** L1 y R1 en una ficha: el juego de al lado, sin volver a la lista. */
    fun vecino(paso: Int) {
        val lista = vecinos()
        val i = lista.indexOfFirst { it.id == juegoFicha?.id }
        val j = lista.getOrNull(i + paso)?.takeIf { i >= 0 } ?: return tope(if (paso > 0) Direccion.DERECHA else Direccion.IZQUIERDA, false)
        recorrido.anterior?.let { recorrido.dejar(it, j.id, i + paso) }
        sonar(Toque.SECCION)
        cambiandoDeVista { alLado(Vista.Ficha(j.id), Cursor(), paso) }
        alVerFicha(j)
    }

    /** Lo mismo entre consolas, desde dentro de una. Al volver, queda elegida la última que se ha visto. */
    fun otraConsola(paso: Int) {
        val i = carpetas.indexOfFirst { it.id == (vista as? Vista.Carpeta)?.categoria }
        val k = carpetas.getOrNull(i + paso)?.takeIf { i >= 0 } ?: return tope(if (paso > 0) Direccion.DERECHA else Direccion.IZQUIERDA, false)
        recorrido.dejar(Vista.Inicio, k.id, i + paso, Z_CONSOLAS)
        sonar(Toque.SECCION)
        cambiandoDeVista { alLado(Vista.Carpeta(k.id), null, paso) }
    }

    private fun verFicha(j: Juego) {
        ir(Vista.Ficha(j.id))
        alVerFicha(j)
    }

    private fun alVerFicha(j: Juego) {
        mirarGuias(j)
        if (j.consola == Consolas.ANDROID) return
        biblioteca.pedirLogros(j)
        emulador(j)?.let { partidas.mirarSiHayOtra(it, j) }
    }

    fun abrirApp(a: AppInstalada) {
        if (a in appsPc || a in appsStreaming) fueAlCliente = true
        suelto = a.paquete
        sistema.abrir(a, pantallaDe(Destino.AUTOMATICO)).onFailure { avisar("No se ha podido abrir ${a.nombre}") }
    }

    /** Un botón de la ficha. */
    class AccionFicha(val texto: String, val detalle: String = "", val avance: Float? = null, val activa: Boolean = false, /** La distingue de las demás aunque cambie lo que dice. */ val clave: String = texto, val orden: () -> Unit)

    /** Lo que se cambia en la propia ficha con dos pantallas, a izquierda y derecha. */
    class ValorFicha(val nombre: String, val valor: String, val nota: String = "", val cambiar: (Int) -> Unit)

    fun valoresFicha(j: Juego): List<ValorFicha> = if (j.remoto != null) emptyList() else buildList {
        val lista = emuladores(j)
        val puesto = emulador(j)
        if (lista.size > 1 && puesto != null) add(ValorFicha("Jugar con", nombre(puesto), when (puesto.paquete) { ajustes.emuladorConsola[claveEmulador(j)] -> "El habitual"; ajustes.emuladorJuego[j.id] -> "Solo este juego"; else -> "" }) { p -> elegirEmulador(j, lista[(lista.indexOf(puesto) + p).mod(lista.size)]) })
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
        if (j.remoto == null && j.consola != Consolas.ANDROID && biblioteca.cuentas.romm != null) add(AccionFicha("Partida", if (hayOtraPartida(j)) "Hay que elegir" else "", activa = hayOtraPartida(j)) { ir(Vista.Lista("partida", j.id)); partidas.mirar(emulador(j), j) })
        if (guiasDe(j).isNotEmpty() && size < 6) add(AccionFicha("Manual") { abrirGuias(j) })
        add(AccionFicha("Opciones") { ir(Vista.Lista("juego", j.id)) })
    }

    /** Los logros que se llevan de los que hay. Nulo si no se sabe o si los botones van todos juntos. */
    fun premio(j: Juego): Pair<Int, Int>? = if (doble && !repartida || !biblioteca.admiteLogros(j)) null else biblioteca.progreso[j.id]?.takeIf { it.logros.isNotEmpty() }?.let { it.conseguidos to it.logros.size }

    /** Los botones de cada parte de la ficha. */
    fun botonesDe(zona: String, j: Juego): List<AccionFicha> = accionesFicha(j).let { l ->
        if (doble && !repartida) return l
        when (zona) {
            Z_ACCIONES -> l.take(1)
            Z_PREMIO -> l.filter { it.clave == "Logros" }
            else -> l.drop(1).let { x -> if (premio(j) != null) x.filter { it.clave != "Logros" } else x }
        }
    }

    /** Se ve la primera parte de la ficha: qué juego es y jugar. */
    fun enJugar(v: Vista): Boolean = seleccion(Z_ACCIONES, v) >= 0

    /** Con el dedo, de una parte de la ficha a la otra. */
    fun otraParte() { zonas().indexOfFirst { it.nombre == if (enJugar(vista)) Z_MAS else Z_ACCIONES }.let { if (it >= 0) { sonar(Toque.MOVER); poner(Cursor(it)) } } }

    /** Siempre a la página, aunque solo haya un manual: abrirlo de golpe dejaría sin sitio desde donde buscar más. */
    fun abrirGuias(j: Juego) { mirarGuias(j); ir(Vista.Lista("guias", j.id)) }

    /** Lo descargado puede ser mucho: se pregunta antes de tirarlo. */
    fun cancelarDescarga(d: Descarga) {
        fun fuera() { if (vista == Vista.Lista("descarga", d.id)) volver(); descargas.de(d.id)?.let { if (it.fallo != null) descargas.quitar(it) else descargas.cancelar(it.id) } }
        if (d.seBorraria == 0L) return fuera()
        val pierde = "Se borrarán los ${Descargas.tamano(d.seBorraria)} de ${d.titulo} que ya están en la consola."
        if (d.fallo != null) preguntar("¿Quitar la descarga?", pierde, "Quitar", "Conservar") { fuera() } else preguntar("¿Cancelar la descarga?", pierde, "Cancelar descarga", "Seguir descargando") { fuera() }
    }

    fun elegirEmulador(juego: Juego, i: Instalado) = cambiar { conEmulador(juego.id, i.paquete) }

    /** Algo de lo que trataba esa vista puede haber desaparecido mientras tanto. */
    /** Si lo que enseña esa vista sigue estando. */
    fun sigueAhi(v: Vista): Boolean = existe(v)

    private fun existe(v: Vista): Boolean = when (v) {
        is Vista.Ficha -> v.juego in porId
        is Vista.Info -> v.juego in porId
        is Vista.Navegar -> v.juego in porId
        is Vista.Logros -> v.juego in porId
        is Vista.Carpeta -> todas.any { it.id == v.categoria }
        is Vista.Lista -> when (v.id) { "juego", "partida", "guias", "copias", "perfil" -> v.dato in porId; "laapp" -> apps.isEmpty() || app(v.dato) != null; else -> true }
        else -> true
    }

    fun volver() {
        (vista as? Vista.Asistente)?.let { v -> if (v.paso > 0 && recorrido.anterior == null) { sonar(Toque.VOLVER); raiz(Vista.Asistente(v.paso - 1), -1); return } else if (recorrido.anterior == null) return sonar(Toque.TOPE) }
        // En una página web, primero a la de antes.
        if (vista is Vista.Navegar && navegando?.atras() == true) return sonar(Toque.VOLVER)
        // En la búsqueda, primero se vuelve al teclado.
        if (vista == Vista.Buscar && !enTeclas) { sonar(Toque.VOLVER); return poner(Cursor(1, recorrido.puesto(zonas()[1]) ?: Teclado.INICIO)) }
        if (cambiandoDeVista { atras(::existe) }) sonar(Toque.VOLVER)
        else if (vista != Vista.Inicio) { sonar(Toque.VOLVER); raiz(Vista.Inicio, -1) }
        else {
            // Ya se está en el inicio: arriba del todo.
            val z = zonas()
            val aqui = cursor.ajustar(z)
            val primera = z.indexOfFirst { it.total > 0 }
            // Sin nada que elegir ya se está donde B llevaría.
            if (primera < 0) return tope(Direccion.ARRIBA, false)
            val destino = if (aqui.zona > primera) Cursor(primera, if (z[primera].nombre == Z_FICHAS) ficha else recorrido.puesto(z[primera]) ?: 0) else Cursor(primera, 0)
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
        recorrido.olvidar(Vista.Inicio)
        ficha = 0
        raiz(Vista.Inicio, -1)
    }

    fun abrir(p: Pestana) {
        if (enAsistente || vista == Vista.Escribir) return
        val direccion = if (pestanas.indexOf(p) >= pestanas.indexOf(pestana)) 1 else -1
        sonar(Toque.SECCION)
        val v = when (p) { Pestana.JUGANDO -> VISTA_JUEGO; Pestana.JUEGOS -> Vista.Inicio; Pestana.PC -> Vista.Pc; Pestana.STREAMING -> Vista.Streaming; Pestana.PS5 -> Vista.Ps5; Pestana.APPS -> Vista.Apps; Pestana.BUSCAR -> Vista.Buscar; Pestana.TIEMPO -> Vista.MiTiempo; Pestana.AJUSTES -> AJUSTES }
        if (p == Pestana.BUSCAR && !recorrido.conoce(Vista.Buscar)) return raiz(v, direccion, Cursor(1, Teclado.INICIO))
        // Siempre en «Seguir jugando»: con el cursor donde se dejó, A podría cerrar el juego.
        raiz(v, direccion, if (p == Pestana.JUGANDO && quedado != null) Cursor() else null)
    }

    fun pestana(paso: Int) = pestanas.let { p -> abrir(p[(p.indexOf(pestana).coerceAtLeast(0) + paso).mod(p.size)]) }

    /** Cada sección se encuentra como se dejó. */
    fun raiz(v: Vista, direccion: Int = 1, donde: Cursor? = null) { if (v is Vista.Asistente) recorrido.olvidar(v); cambiandoDeVista { empezar(v, donde, direccion) } }

    /** [donde]: el renglón en el que se entra. */
    fun ir(v: Vista, donde: Int = 0) {
        if ((v as? Vista.Lista)?.id == "movimiento") leerVolumenDeAbajo()
        // Las listas de juegos recuerdan el último que se miró; las páginas empiezan por arriba.
        cambiandoDeVista { entrar(v, if (v is Vista.Carpeta) null else Cursor(0, donde)) }
    }

    fun marcarFavorito(j: Juego) {
        val quitar = j.id in ajustes.favoritos
        sonar(if (quitar) Toque.DESACTIVAR else Toque.FAVORITO)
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
    val vieneDeFicha: Boolean get() = recorrido.anterior is Vista.Ficha

    fun intercambiar() = cambiar { copy(intercambiar = !intercambiar) }

    /** De carátulas a carátulas en horizontal, a lista, y vuelta a empezar, solo en esta consola. */
    fun cambiarVista(consola: String, paso: Int = 1) = cambiar {
        val nueva = VistaJuegos.entries.let { it[(vistaDe(consola).ordinal + paso).mod(it.size)] }
        copy(vistaConsola = if (nueva == vistaJuegos) vistaConsola - consola else vistaConsola + (consola to nueva))
    }

    fun ponerRejilla(consola: String, columnas: Int? = null, filas: Int? = null) = cambiar {
        val a = rejillaConsola[consola] ?: listOf(columnasJuegos, filasJuegos)
        val nueva = listOf(columnas ?: a[0], filas ?: a[1])
        copy(rejillaConsola = rejillaConsola + (consola to nueva))
    }

    // Jugar

    /** El servicio de AYN lo sabe seguro. Sin él, pasadas unas horas lo normal es que Android ya lo haya cerrado. */
    private fun sigueAbierto(paquete: String, j: Juego): Boolean = Consola.vivo(paquete) ?: (System.currentTimeMillis() - (ajustes.historial[j.id]?.ultima ?: 0) < 6 * 3_600_000L)

    val abriendo: Juego? get() = sesiones.abriendo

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
    private val quieto: Boolean get() = ajustes.ritmo == Ritmo.NINGUNO || ajustes.reducido || sistema.sinAnimaciones

    /** [seguro]: ya se ha preguntado si se puede cerrar lo que hubiera abierto. */
    fun jugar(juego: Juego, deNuevo: Boolean = false, seguro: Boolean = false, /** El emulador en el que ya está abierto, aunque ahora se haya elegido otro. */ en: Instalado? = null) {
        if (juego.consola == "ps5") return jugarPs5(juego)
        // Desde una lista, lo que no está en la consola se enseña antes de descargarlo.
        if (juego.remoto != null && vista !is Vista.Ficha && vista !is Vista.Info) return verFicha(juego)
        if (juego.remoto != null) { descargas.de(juego.remoto!!)?.takeIf { it.fallo == null }?.let { verDescarga(it.id) } ?: descargar(juego); return }
        val suApp = if (juego.consola == Consolas.ANDROID) app(juego.ruta) ?: return avisar("${juego.titulo} ya no está instalado") else null
        val i = en ?: emulador(juego)
        if (i == null && suApp == null) {
            return paso(juego).orden()
        }
        val paquete = i?.paquete ?: juego.ruta
        if (sesiones.ocupada) return
        // Abrir otro juego en el mismo emulador cierra el que hubiera, con lo que no se haya guardado dentro.
        val abierto = (if (i != null) sesiones.ultimo(paquete)?.let { porId[it] } else null)?.takeIf { sigueAbierto(paquete, it) }
        if (!seguro && abierto != null && (deNuevo || abierto.id != juego.id)) {
            return if (deNuevo) preguntar("¿Empezar ${juego.titulo} de nuevo?", "Lo que no hayas guardado dentro del juego se perderá.", "Empezar de nuevo") { jugar(juego, true, true) }
            else preguntar("¿Cerrar ${abierto.titulo}?", "Lo que no hayas guardado dentro del juego se perderá.", "Cerrar y abrir ${juego.titulo}") { jugar(juego, deNuevo, true) }
        }
        sonar(Toque.LANZAR)
        repositorio.urgir()
        val quieto = quieto
        val pantalla = pantallaDe(destino(juego))
        cruce = if (doble && !quieto) com.bisel.launcher.ui.Cruce.abrir(juego, pantalla) else null
        com.bisel.launcher.ui.Recuerdo.cruzado = cruce != null
        val cruza = cruce != null
        sesiones.abrir(Pedido(juego, i, suApp, pantalla, !deNuevo && (en != null || seguir(juego)), ajustes.perfiles[juego.id] ?: ajustes.perfiles["consola:" + juego.consola], quieto) { preparado ->
            (if (quieto) Ritmo.NINGUNO else ajustes.ritmo).faltaParaLanzar(preparado, cruza).also { Log.i("Bisel", "Abrir: preparado en $preparado ms, a la vista $it ms más") }
        })
    }

    /** Vuelve al juego que se había dejado abierto. */
    fun volverAlAbierto() {
        val q = sesiones.quedado ?: return
        val j = quedado ?: return
        jugar(j, en = emuladores(j).firstOrNull { it.paquete == q.paquete })
    }

    /** Qué hacer con un juego que no arranca: probar otra vez, con otro emulador, o ver qué puede faltarle. */
    private fun ofrecerSalida(j: Juego) = preguntar(Dialogo(
        "¿No ha arrancado?", "${j.titulo} se ha cerrado nada más abrirse.",
        listOfNotNull("Reintentar" to { jugar(j, true, true) }, ("Otro emulador" to { ir(Vista.Lista("juego", j.id)) }).takeIf { emuladores(j).size > 1 }, ("Qué puede faltar" to { ir(Vista.Lista("falta", j.id)) }).takeIf { emulador(j) != null })
    ))

    private fun descargar(j: Juego) {
        val r = j.remoto ?: return
        if (ajustes.raices.isEmpty()) { avisar("Elige antes la carpeta donde guardas las ROMs"); elegirCarpetaDeRoms(); return }
        descargas.choca(r)?.let { otra -> return preguntar(Dialogo("Ya se está trayendo otro ${otra.archivo}", "Viene de ${otra.procede}. En una carpeta no caben dos con el mismo nombre. Espera a que termine o quítalo, y vuelve a pedir este.", listOf("Cerrar" to {}, "Ver descarga" to { verDescarga(otra.id) }))) }
        descargas.pedir(r, ajustes.raices, ::avisar)
        bajados[j.id] = descargas.prefijo + r.id
        avisar("Descargando ${j.titulo}")
    }

    /** Identificador de antes y descarga de lo que se ha pedido a RomM. */
    private val bajados = HashMap<String, String>()

    /** Un juego de varios archivos se reconoce por otro nombre cuando ya está aquí, también si no se estaban enseñando los de RomM. Con otra cuenta, el mismo número es otro juego. */
    private fun seguirBajados() {
        if (bajados.isEmpty()) return
        val cuenta = descargas.prefijo
        val hechos = locales.mapNotNull { j -> biblioteca.deRomm(j)?.let { cuenta + it.id to j.id } }.toMap()
        val llegados = bajados.mapNotNull { (viejo, d) -> hechos[d]?.let { viejo to it } }.toMap()
        bajados -= llegados.keys
        mudar(llegados.filter { (viejo, nuevo) -> viejo != nuevo })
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
        recorrido.saltarse { it is Vista.Lista && it.id == "red" }
        abrirRed(Samba.partes(direccion)!!.third)
    }

    fun copiarDeRed(v: CarpetaDeRed.Visto, archivos: List<Samba.Entrada>) {
        if (ajustes.raices.isEmpty()) return avisar("Elige antes la carpeta donde guardas las ROMs")
        val todas = red.descargas(v, archivos)
        val iguales = descargas.pedirVarias(todas, ajustes.raices, ::avisar)
        val n = todas.size - iguales.size
        if (n > 0 || iguales.isEmpty()) avisar(if (n == 0) "No sé de qué consola es. Ponlo en una carpeta con su nombre." else if (n == 1) "Copiando ${(todas - iguales.map { it.first }.toSet()).first().archivo}" else "Copiando $n archivos")
        if (iguales.isEmpty()) return
        val (una, otra) = iguales.first()
        fun guardarlas() = iguales.forEach { (d, _) -> descargas.pedir(descargas.conOtroNombre(d), ajustes.raices, ::avisar) }
        if (iguales.size == 1) preguntar("¿Guardar también este ${una.archivo}?", "Ya hay otro con ese nombre en la cola. Viene de ${otra.procede}. Este se guardaría como ${descargas.conOtroNombre(una).archivo}.", "Guardar los dos", "Dejar solo el otro", ::guardarlas)
        else preguntar("¿Guardar también los ${iguales.size} que se llaman igual?", "Ya hay otros con esos nombres en la cola. Estos se guardarían con un número detrás.", "Guardar todos", "Dejar solo los otros", ::guardarlas)
    }

    fun pantallaDeJuego(j: Juego): Int = pantallaDe(destino(j))

    private fun pantallaDe(d: Destino): Int = reparto.pantallaDe(d)

    /** El emulador que se acaba de abrir como una app más. */
    private var suelto: String? = null

    fun alSalir(pantalla: Int) { repositorio.urgir(); sesiones.alSalir(pantalla); if (doble) sesiones.buscar(pantalla, suelto) }

    /** La actividad de esa pantalla ha vuelto a primer plano. */
    fun alVolver(pantalla: Int) {
        mirarDia()
        actualizarSistema()
        sesiones.alVolver(pantalla)
        if (pantalla == Display.DEFAULT_DISPLAY) suelto = null
        // Si en la otra ya hay un juego, esta es la que lo acompaña.
        if (doble) (if (pantalla == Display.DEFAULT_DISPLAY) segunda else Display.DEFAULT_DISPLAY)?.let { sesiones.buscar(it, suelto) }
        mirarCarpetas()
    }

    private suspend fun esperar(listo: () -> Boolean) { withTimeoutOrNull(20_000) { while (!listo()) delay(150) } }

    /** Lo que Bisel hace con lo que le pasa a la sesión. */
    private inner class EnCasa : Casa {
        override fun mirarPartidas(p: Pedido): Pair<Map<String, Map<String, List<Long>>>?, List<String>> {
            val i = p.instalado?.takeIf { it.emulador.partidas != null && !it.emulador.tarjetaComun } ?: return null to emptyList()
            val s = sincronia.sitios(i, p.juego, ajustes)
            return runCatching { sincronia.fotos(s.raices) }.getOrNull() to s.ausentes
        }

        override fun abierto(s: Sesion, p: Pedido) {
            mirarGuias(s.juego)
            if (ajustes.menuEntero) recolocar()
            if (doble && ajustes.panelJuego) { raiz(VISTA_JUEGO); leerControles() } else if (pestana == Pestana.JUGANDO) raiz(Vista.Inicio, -1)
            vigilarTapada(s)
            if (ajustes.encima != Encima.NO) sistema.encima(true)
            cambiar { copy(historial = historial + (s.juego.id to (historial[s.juego.id] ?: Registro(0, 0)).copy(ultima = s.inicio))) }
        }

        override fun noAbre(p: Pedido, porque: Throwable) {
            val j = p.juego
            sonar(Toque.ERROR)
            preguntar(Dialogo("No se ha podido abrir", if (p.instalado != null) "${nombre(p.instalado)} no ha aceptado ${j.titulo}: ${porque.message ?: "no dice por qué"}." else "Android no ha dejado abrir ${j.titulo}.", listOfNotNull("Cerrar" to {}, "Reintentar" to { jugar(j, !p.seguir, true) }, if (emuladores(j).size > 1) "Otro emulador" to { ir(Vista.Lista("juego", j.id)) } else null), 1))
        }

        override fun atiende(): Boolean = doble && !enAsistente && guia == null && dialogo == null && !rapido && !video && vista != Vista.Escribir

        /** Dónde se estaba antes de enseñar el panel de una app. */
        private var estaba: Vista? = null

        override fun hallado(s: Sesion) {
            Log.i("Bisel", "Ya estaba delante: ${s.paquete}${if (s.suelta) ", sin saber el juego" else ""}")
            estaba = recorrido.primera
            if (!s.suelta) mirarGuias(s.juego)
            if (ajustes.menuEntero) recolocar()
            if (ajustes.panelJuego) { raiz(VISTA_JUEGO); leerControles() }
            vigilarTapada(s)
            if (ajustes.encima != Encima.NO) sistema.encima(true)
        }

        override suspend fun pedido(juego: String, paquete: String, pantalla: Int): Pedido? {
            esperar { apps.isNotEmpty() && (juego in porId || !buscando) }
            val j = porId[juego] ?: return null
            val i = emuladores(j).firstOrNull { it.paquete == paquete }
            val a = if (i == null) app(paquete) ?: return null else null
            return Pedido(j, i, a, pantalla, true, ajustes.perfiles[j.id] ?: ajustes.perfiles["consola:" + j.consola])
        }

        override fun deFuera(paquete: String): Juego? = porId[Consolas.ANDROID + ":" + paquete]
            ?: app(paquete)?.takeIf { catalogo.any { e -> e.paquetes.any { Emuladores.coincide(it, paquete) } } }?.let(::comoJuego)

        /** Quita lo que solo tiene sentido con el juego abierto y vuelve a la ficha desde la que se abrió. */
        override fun dejado(s: Sesion) {
            vigia?.cancel()
            tapada = false
            panelEncima = false
            ponerLuz(Luz.NORMAL)
            repartirMandos()
            sistema.encima(false)
            if (ajustes.menuEntero) recolocar()
            if (s.suelta) { if (pestana == Pestana.JUGANDO) raiz(estaba?.takeIf { it != VISTA_JUEGO } ?: Vista.Inicio, -1); return }
            if (pestana == Pestana.JUGANDO || vista == VISTA_JUEGO) { raiz(Vista.Inicio, -1); verFicha(s.juego) } else (vista as? Vista.Ficha)?.let { if (it.juego == s.juego.id) poner(Cursor()) }
        }

        override fun noArranca(s: SesionGuardada) {
            val j = porId[s.juego] ?: return
            if (dialogo != null || sesiones.ocupada || sesion != null) return
            sonar(Toque.ERROR)
            ofrecerSalida(j)
        }

        override fun yaNoSigue() { if (pestana == Pestana.JUGANDO) raiz(Vista.Inicio, -1) }

        override fun vuelve(juego: String, pantalla: Int) {
            if (quieto) return
            val j = porId[juego]
            cruce = j?.takeIf { doble }?.let { com.bisel.launcher.ui.Cruce.volver(it, pantalla) }
            vuelta = j?.let { it to pantalla }
        }

        override fun contar(juego: String, fin: Long, minutos: Int, avisa: Boolean) {
            if (minutos > 0) { diario = diario.sesion(LocalDate.now(), LocalTime.now().toSecondOfDay() / 60, juego, minutos); almacen.guardarDiario(diario) }
            cambiar { copy(historial = historial + (juego to (historial[juego] ?: Registro(0, 0)).let { r -> r.copy(ultima = fin, minutos = r.minutos + minutos) })) }
            if (avisa && minutos > 0) { avisar("Has jugado ${com.bisel.launcher.ui.duracion(minutos)}"); jugadoHasta = SystemClock.uptimeMillis() + 2_500 }
        }

        override fun ultima(juego: String): Long = ajustes.historial[juego]?.ultima ?: 0
        override suspend fun confirmar(): Boolean = repositorio.confirmar()

        override suspend fun terminada(s: SesionGuardada) {
            // Android puede haber cerrado Bisel mientras se jugaba: hay que esperar a que vuelva a tener sus listas.
            esperar { apps.isNotEmpty() }
            if (!s.juego.startsWith(Consolas.ANDROID + ":")) esperar { locales.any { it.id == s.juego } || !buscando }
            val j = locales.firstOrNull { it.id == s.juego } ?: return
            val i = emuladores(j).firstOrNull { e -> e.paquete == s.paquete } ?: return
            partidas.alTerminar(s, i, j)
            // Lo que se ha jugado se deja leer antes de avisar de otra cosa.
            partidas.subirSola(i, j) { delay(jugadoHasta - SystemClock.uptimeMillis()) }
            biblioteca.pedirLogros(j, true)
        }

        override fun cerrada() = compartirPronto()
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

    /** Lo que se ha jugado hoy a [j]. */
    fun minutosDeHoy(j: Juego): Int = diario.dias[LocalDate.now().toString()]?.get(j.id) ?: 0

    // Diario

    var diario by mutableStateOf(almacen.leerDiario())
        private set
    /** Lo que se está viendo en Mi tiempo. */
    var periodo by mutableStateOf(Periodo.SEMANA)
        private set
    private val historial by repositorio.mirar { historial }
    private val escondidos by repositorio.mirar { ocultos }
    val miTiempo by derivado { MiTiempo.de(periodo, diario, historial, porId, escondidos, listas.hoy) }
    /** Se ha jugado a algo alguna vez, aunque no sea en el periodo que se mira. */
    val hayTiempo by derivado { historial.values.any { it.total > 0 } }

    /** El juego del que hablan las dos pantallas en Mi tiempo: el elegido y, mientras se elige el periodo, al que más se ha jugado. */
    val juegoDeMiTiempo: Pair<Juego, Int>? get() = miTiempo.juegos.let { it.getOrNull(seleccion(Z_JUGADOS, Vista.MiTiempo)) ?: it.firstOrNull() }

    private fun ponerPeriodo(p: Periodo) {
        if (p == periodo) return
        val enJuegos = zonaActual()?.first == Z_JUGADOS
        periodo = p
        recorrido.olvidar(Vista.MiTiempo, Z_JUGADOS)
        poner(if (enJuegos && miTiempo.juegos.isNotEmpty()) Cursor(1) else Cursor(0, p.ordinal))
        recorrido.dejar(Vista.MiTiempo, p.ordinal.toString(), p.ordinal, Z_PERIODOS)
    }

    /** L2 y R2 en Mi tiempo. */
    fun otroPeriodo(paso: Int) {
        val p = Periodo.entries.getOrNull(periodo.ordinal + paso) ?: return tope(if (paso > 0) Direccion.DERECHA else Direccion.IZQUIERDA, false)
        sonar(Toque.SECCION)
        ponerPeriodo(p)
    }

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

    fun otraPagina(paso: Int) { if (leyendo?.pasar(paso) == true) sonar(Toque.MOVER) else tope(if (paso > 0) Direccion.ABAJO else Direccion.ARRIBA, false) }

    fun ampliarLectura(paso: Int) { sonar(if (leyendo?.ampliar(paso) == true) Toque.MOVER else Toque.TOPE) }

    /** La página entera de un vistazo y, al repetir, a todo el ancho. */
    fun lecturaEntera() = ampliarLectura(if ((leyendo?.tamano ?: 100) == Leyendo.TAMANOS.first()) 3 else -9)

    /** La última que se ha leído queda al final: así se sabe cuál se está usando. */
    private fun guardarLectura() { leyendo?.let { l -> cambiar { copy(lecturas = lecturas - l.documento.archivo.path + (l.documento.archivo.path to l.lectura)) } } }

    fun traerManual(j: Juego) {
        avisar("Buscando el manual")
        ambito.launch {
            runCatching { biblioteca.traerManual(j, ajustes) { ambito.launch { avisar("Bajando el manual") } } }.onSuccess { f -> if (f == null) avisar("No se ha encontrado su manual") else { mirarGuias(j); leer(j, f) } }
                .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; avisar(explicar(it), true) }
        }
    }

    /** La página donde se busca una guía. */
    var navegando by mutableStateOf<Navegando?>(null)
        private set

    /** GameFAQs se ve dentro de Bisel, como en cualquier navegador: qué guía se abre lo elige quien la lee. */
    fun buscarGuias(j: Juego) {
        navegando?.cerrar()
        navegando = Navegando(j, "https://gamefaqs.gamespot.com/search?game=" + com.bisel.nucleo.Red.codificar(biblioteca.titulo(j, ajustes)))
        ir(Vista.Navegar(j.id))
    }

    /** Deja la página en su texto, que se guarda con el juego: la próxima vez está en Manual y guías, también sin red. */
    fun soloTexto() {
        val n = navegando ?: return
        n.texto { t ->
            if (t == null) return@texto avisar("En esta página no hay ninguna guía")
            ambito.launch {
                val f = withContext(Dispatchers.IO) { runCatching { biblioteca.guardarGuia(n.juego, com.bisel.nucleo.TextoGuia.nombre(n.titulo, n.direccion, biblioteca.titulo(n.juego, ajustes)), t) } }
                    .getOrElse { return@launch avisar(explicar(it), true) }
                mirarGuias(n.juego)
                leer(n.juego, f)
            }
        }
    }

    fun abrirFuera() { navegando?.let { n -> sistema.abrirWeb(n.direccion).onFailure { avisar("No se ha podido abrir el navegador") } } }

    fun anadirGuia(j: Juego) = explorar(Exploracion("Añadir una guía", "Un PDF o un archivo de texto. Bisel guarda una copia con el juego.", Guias.EXTENSIONES) { f ->
        ambito.launch { runCatching { biblioteca.anadirGuia(j, f) }.onSuccess { avisar("Guía añadida") }.onFailure { avisar(explicar(it), true) }; mirarGuias(j) }
    })

    fun quitarGuia(j: Juego, f: File) { ambito.launch { withContext(Dispatchers.IO) { f.delete() }; cambiar { copy(lecturas = lecturas - f.path) }; mirarGuias(j) } }

    // Controles de la consola

    val pausado: Boolean get() = if (sesion != null) sesiones.pausada else sesiones.quedado?.pausado == true

    fun pausar() = sesiones.pausar { if (!it) avisar("La consola no ha querido pausar el juego") }

    /** Valores que tiene ahora la consola, por clave. Vacío si no es de AYN. */
    var controles by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    /** Volumen de la pantalla de abajo, que la Thor aplica a todo lo que suena de Bisel mientras ocupa esa pantalla. Nulo si no hay. */
    var volumenDeAbajo by mutableStateOf<Int?>(null)
        private set

    fun leerVolumenDeAbajo(): Job = ambito.launch { volumenDeAbajo = if (doble) withContext(Dispatchers.IO) { sistema.volumenDeAbajo() } else null }

    fun ponerVolumenDeAbajo(v: Int) { ambito.launch { withContext(Dispatchers.IO) { sistema.ponerVolumenDeAbajo(v) }; leerVolumenDeAbajo() } }

    fun leerControles() { volumen = sistema.volumen; if (Consola.disponible) ambito.launch { controles = withContext(Dispatchers.IO) { Consola.estado() } } }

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

    /** Cómo está la pantalla que acompaña al juego. */
    enum class Luz { NORMAL, /** Al 40 % y todo se puede usar. */ ATENUADA, /** En negro del todo, que en estas pantallas es apagada. Vuelve al tocarla. */ APAGADA }

    var luz by mutableStateOf(Luz.NORMAL)
        private set

    val apagada: Boolean get() = luz == Luz.APAGADA && acompana

    val botonesPantalla: List<Pair<Icono, String>> get() = listOf(if (luz == Luz.ATENUADA) Icono.BRILLO to "Aclarar" else Icono.LUNA to "Atenuar", Icono.ENCENDER to "Apagar") + if (panelEncima && tapada) listOf(Icono.CAMBIO to "Emulador") else emptyList()

    /** A quién mandaban los botones antes de atenuar o apagar. Nulo si no se ha tocado. */
    private var mandoAntes: String? = null

    fun ponerLuz(l: Luz) {
        val s = sesion
        if (l == luz || l != Luz.NORMAL && s == null) return
        val estabaApagada = luz == Luz.APAGADA
        luz = l
        // Los datos sobre el juego, si se ven en esta pantalla, tampoco se quedan encendidos.
        if (ajustes.encima != Encima.NO && ajustes.encimaOtra && s != null && (estabaApagada || l == Luz.APAGADA)) sistema.encima(l != Luz.APAGADA)
        repartirMandos()
    }

    /** Tocar esta pantalla se lleva los mandos. Atenuada, apagada o con el panel encima del emulador se le devuelven al juego; después queda como estaba. */
    private fun repartirMandos() {
        if (!Consola.disponible) return
        val s = sesion
        val foco = Consola.controles.first { it.id == "foco" }
        if ((luz != Luz.NORMAL || panelEncima) && s != null) {
            if (mandoAntes == null) mandoAntes = Consola.valor(foco, controles) ?: "0"
            controlar { Consola.poner(foco, if (s.pantalla == Display.DEFAULT_DISPLAY) "1" else "2", controles) }
        } else mandoAntes?.let { antes -> mandoAntes = null; controlar { Consola.poner(foco, antes, controles) } }
    }

    /** El emulador, u otra app, enseña algo en la pantalla en la que no se juega y tapa el panel. */
    var tapada by mutableStateOf(false)
        private set

    /** El panel va encima de lo que enseñe el emulador. */
    var panelEncima by mutableStateOf(false)
        private set

    val sobre: Sobre get() = when {
        !acompana || abriendo != null -> Sobre.NADA
        panelEncima -> Sobre.PANEL
        tapada && ajustes.botonEncima && sesion?.juego?.id !in ajustes.sinBotonEncima -> Sobre.BOTON
        else -> Sobre.NADA
    }

    /** Hay algo encima, pero Android no deja a Bisel ponerse delante. */
    var sinPermisoEncima by mutableStateOf(false)
        private set

    private var vigia: Job? = null

    /** En un mismo emulador, unos juegos usan la otra pantalla y otros no: se elige jugando y cada juego se acuerda de lo suyo. */
    private fun vigilarTapada(s: Sesion) {
        vigia?.cancel()
        tapada = false
        panelEncima = doble && s.juego.id in ajustes.panelesEncima && sistema.puedeEncima()
        vigia = ambito.launch {
            var i = 0
            while (true) {
                delay(MIRADAS[minOf(i++, MIRADAS.lastIndex)])
                val donde = reparto.libre
                if (!doble || donde == null || !ajustes.botonEncima && !panelEncima) { tapada = false; continue }
                if (!sistema.encendida) continue
                val algo = withContext(Dispatchers.IO) { sistema.tapa(s.paquete, donde) }
                val puede = !algo || withContext(Dispatchers.IO) { sistema.puedeEncima() || sistema.permitirEncima() }
                sinPermisoEncima = !puede
                tapada = algo && puede
            }
        }
    }

    /** Se ha llevado el botón a la X: en ese juego no vuelve a salir hasta que se pida en Ajustes. */
    fun esconderBoton() { sesion?.let { s -> cambiar { copy(sinBotonEncima = sinBotonEncima + s.juego.id) } } }

    fun ponerPanelEncima(si: Boolean) {
        val s = sesion ?: return
        if (si == panelEncima) return
        sonar(if (si) Toque.ACEPTAR else Toque.VOLVER)
        if (si && vista != VISTA_JUEGO) raiz(VISTA_JUEGO)
        panelEncima = si
        if (!s.suelta) cambiar { copy(panelesEncima = if (si) panelesEncima + s.juego.id else panelesEncima - s.juego.id) }
        if (!si) ponerLuz(Luz.NORMAL)
        ambito.launch {
            // Sin haberlos leído no se sabría qué devolver después.
            if (controles.isEmpty() && Consola.disponible) controles = withContext(Dispatchers.IO) { Consola.estado() }
            repartirMandos()
        }
    }

    /** Con el juego en la otra pantalla: los mandos vuelven a él. */
    fun volverAlJuego() {
        val s = sesion ?: return
        sonar(Toque.VOLVER)
        controlar { Consola.poner(Consola.controles.first { it.id == "foco" }, if (s.pantalla == Display.DEFAULT_DISPLAY) "1" else "2", controles) }
    }

    fun cerrarJuego() {
        val j = sesion?.juego ?: quedado ?: return
        preguntar("¿Cerrar ${j.titulo}?", "Lo que no hayas guardado dentro del juego se perderá.", "Cerrar el juego") {
            sesiones.terminar { if (!it) avisar("Android no deja cerrarlo desde aquí", true) }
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
        val otra = reparto.libre ?: return
        ponerLuz(Luz.NORMAL)
        sesiones.mover(otra) {
            if (!it) avisar("La consola no ha querido mover el juego")
            else if (ajustes.encima != Encima.NO) ambito.launch { sistema.encima(false); delay(400); sistema.encima(true) }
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

    /** Para que salga el botón sobre el emulador. Al volver al juego se mira otra vez. */
    fun permitirBoton() { avisar("Permite a Bisel mostrarse sobre otras apps y vuelve"); sistema.pedirEncima() }

    // Partidas

    fun hayOtraPartida(j: Juego) = partidas.hayOtra(j)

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
        sesiones.olvidarUltimo(i.paquete)
        if (hecho) delay(700)
        return true
    }

    val infoPartida: InfoPartida? get() = partidas.info

    fun moverPartida(j: Juego, orden: Sincronia.Orden) { val i = emulador(j) ?: return avisar("Falta el emulador"); partidas.mover(i, j, orden) { cerrarEmulador(i) } }

    fun recuperarCopia(j: Juego, f: File) { val i = emulador(j) ?: return avisar("Falta el emulador"); partidas.recuperar(i, j, f) { cerrarEmulador(i) } }

    fun compartirPronto(ya: Boolean = false) = partidas.compartir(ya)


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
                if (partes.isNotEmpty()) { avisar("Imágenes puestas: ${partes.joinToString(", ")}"); completado() } else if (tema != null) { avisar("Tema puesto"); completado() } else avisar("Ningún archivo se llama como una consola, un juego o una app de aquí", true)
            } catch (x: kotlinx.coroutines.CancellationException) { throw x } catch (x: Exception) { avisar(explicar(x), true) } finally { bajandoModelo = null }
        }
    }

    /** Lo pone la aplicación, que es quien carga los sonidos. */
    var alCambiarSonidos: () -> Unit = {}

    val sonidosDelTema = SonidosDelTema(File(Biblioteca.publica, "sonidos"))

    fun quitarSonidos() { val bien = sonidosDelTema.quitar(); alCambiarSonidos(); if (bien) avisar("Vuelven los sonidos de Bisel") else avisar("No se han podido quitar", true); recolocar() }

    fun volverASonidosDelTema() { val bien = sonidosDelTema.volverAPoner(); alCambiarSonidos(); if (bien) avisar("Vuelven los sonidos del tema") else avisar("No se han podido poner", true); recolocar() }

    fun quitarModelo(consola: String) { ambito.launch { biblioteca.quitarModelo(consola); avisar("Modelo quitado") } }

    private var pidiendoImagenes: Job? = null

    /** Pregunta a todos los sitios. Cada uno añade lo suyo cuando responde, sin mover lo que ya se ve. */
    private fun verImagenes(v: Vista.Imagenes, nueva: Boolean = false) {
        if (nueva) ir(v) else recorrido.sustituir(v)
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
        biblioteca.completar(locales + listas.deAndroid + listas.dePs5 + (if (ajustes.rommSinDescargar) biblioteca.remotos(locales) else emptyList()), { ajustes }, modo, ::avisar) { if (modo != Busqueda.NUEVOS) avisar("Búsqueda de imágenes y datos terminada") }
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
        val nuevas = l.associate { it.paquete to OrigenGuardado(it.nombre, it.origen.url, it.origen.tipo, it.origen.filtroApk, it.origen.filtroTitulo, it.origen.preliminares, it.origen.version, it.origen.pasos) }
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
        probar("Leyendo la lista", { texto = com.bisel.nucleo.Actualizar.pedirLista(url); com.bisel.nucleo.Actualizar.leerLista(texto).let { if (it.isEmpty()) throw FalloRed("Ahí no hay ninguna lista de apps en JSON.") }; "Lista leída" }, "No se ha podido leer la lista") { cambiar { copy(listaUrl = url) }; contarImportadas(importarApps(texto)) }
    }

    /** Todas las apps que sigue Bisel, en un archivo que también entiende Obtainium. */
    fun exportarApps() = probar("Guardando la lista", {
        val f = File(Biblioteca.publica, "apps.json")
        f.parentFile?.mkdirs()
        val l = actualizador.apps.filter { it.version != null || it.consolas.isNotEmpty() || it.paquete in ajustes.importadas }.map { com.bisel.nucleo.Actualizar.DeLista(it.paquete, it.nombre, it.origen) } + ajustes.importadas.filter { (p, _) -> actualizador.apps.none { it.paquete == p } }.map { (p, o) -> com.bisel.nucleo.Actualizar.DeLista(p, o.nombre, o.origen) }
        f.writeText(com.bisel.nucleo.Actualizar.escribirLista(l))
        "${l.size} apps guardadas en Bisel/apps.json"
    })

    /** En las AYN el permiso se da solo; en las demás, se abre su página. */
    fun conInstalar(falta: String, seguir: () -> Unit) {
        if (actualizador.puedeInstalar()) return seguir()
        ambito.launch { if (withContext(Dispatchers.IO) { sistema.permitirInstalar() }) seguir() else { avisar(falta); actualizador.pedirPermiso() } }
    }

    /** Las apps marcadas para instalar, en la primera configuración o en Ajustes. */
    var porInstalar by mutableStateOf(almacen.marcas.porInstalar)
        private set

    fun marcarParaInstalar(paquete: String) { porInstalar = if (paquete in porInstalar) porInstalar - paquete else porInstalar + paquete; almacen.marcas.porInstalar = porInstalar }

    /** Las marcadas que aún se pueden instalar. */
    val marcadas: List<Gestionada> get() = actualizador.apps.filter { it.paquete in porInstalar && it.version == null && !actualizador.enMarcha(it.paquete) }

    fun instalarMarcadas() = conInstalar("Permite a Bisel instalar apps y vuelve a pulsar") {
        val l = marcadas
        porInstalar = emptySet(); almacen.marcas.porInstalar = porInstalar
        l.forEach(::instalar)
    }

    /** El emulador que se propone para cada consola, con una pantalla y con dos. */
    var recomendados: Map<String, String> = emptyMap()
    var recomendadosDoble: Map<String, String> = emptyMap()
    val primeraVuelta = PrimeraVez(this, almacen.marcas)

    fun instalarEstas(l: List<Gestionada>) = conInstalar("Permite a Bisel instalar apps y vuelve a pulsar") { l.forEach(::instalar) }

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
        recorrido.saltarse { it is Vista.Lista && it.id == "explorar" }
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
                    "estilo" -> (ArchivoBisel.leer(texto, ArchivoBisel.ESTILO) ?: ArchivoBisel.leer(texto, ArchivoBisel.AJUSTES)).let { x -> if (x != null) repartida.let { dos -> cambiar { conAspecto(x.aspecto(dos)) } }; avisar(if (x != null) "Estilo cargado" else "Ese archivo no es un estilo de Bisel") }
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
            withContext(Dispatchers.IO) { runCatching { com.bisel.nucleo.Actualizar.pedirLista(url) } }.onSuccess { t -> runCatching { importarApps(t) } }
            actualizador.buscar(ajustes, alTerminar = alTerminar)
        }
    }

    /** Lanza algo que tarda y avisa del resultado. */
    /** [siFalla]: título del cuadro que explica el fallo. Sin él, basta con un aviso que se va solo. [cuadro]: el cuadro entero, para lo que tiene otra salida. */
    fun probar(texto: String, tarea: () -> String, siFalla: String? = null, cuadro: ((Throwable, () -> Unit) -> Dialogo)? = null, alAcertar: () -> Unit = {}) {
        avisar(texto)
        ambito.launch {
            withContext(Dispatchers.IO) { runCatching(tarea) }.onSuccess { avisar(it); alAcertar() }.onFailure { f ->
                val otra = { probar(texto, tarea, siFalla, cuadro, alAcertar) }
                val d = cuadro?.invoke(f, otra) ?: siFalla?.let { Dialogo(it, explicar(f), listOf("Cerrar" to {}, "Reintentar" to otra), 1) }
                if (d == null) avisar(explicar(f), true) else { sonar(Toque.ERROR); quitarAviso(); preguntar(d) }
            }
        }
    }

    fun explicar(e: Throwable): String = when (e) {
        is java.net.UnknownHostException -> "No encuentro ese servidor. Revisa la dirección y la red."
        is java.net.ConnectException, is java.net.SocketTimeoutException, is java.net.NoRouteToHostException -> "El servidor no responde. Revisa la dirección, el puerto y que la consola esté en la misma red."
        is javax.net.ssl.SSLException -> if (generateSequence(e as Throwable) { it.cause }.any { it is java.security.cert.CertificateException || it is java.security.cert.CertPathValidatorException }) "Android no se fía del certificado de ese servidor, lo normal si es uno propio. Usa la dirección de casa con http:// o un certificado reconocido." else "La conexión segura ha fallado. Si el servidor está en casa, prueba con http://"
        else -> e.message ?: "No ha funcionado"
    }

    // Sistema

    /** Al arrancar espera a que Android diga que hay red. */
    private var primeraVez = true

    fun actualizarSistema() {
        val modoAnterior = repartida
        segunda = sistema.segundaPantalla()?.displayId
        if (repartida != modoAnterior && vista == Vista.Inicio) recolocar()
        // Cada modo tiene su formato, y el nuevo puede enseñar logos o iconos que el otro no pedía.
        if (repartida != modoAnterior && !primeraVez) repositorio.valor.let { buscarLoQueSeEnsena(Cambio(it.visible(modoAnterior), it.visible(repartida))) }
        val antes = acceso
        acceso = sistema.accesoArchivos()
        veBluetooth = Senales.puedeVerBluetooth(sistema.contexto)
        esInicio = sistema.esInicio()
        ambito.launch {
            listas.apps = withContext(Dispatchers.IO) { sistema.apps() }
            recolocar()
            actualizador.preparar(catalogo, otrasApps, apps, ajustes)
            if (primeraVez) primeraVez = false else ponerAlDia()
        }
        if (acceso && !antes) ambito.launch { biblioteca.leerConsolas() }
        if (acceso && (!antes || locales.isEmpty()) && !escaneo.buscando) escanear()
    }

    fun escanear(por: Motivo = Motivo.SOLA) { if (!acceso) return; if (por != Motivo.SOLA || !escaneo.buscando) motivo = por; escaneo.pedir() }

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

    fun copiaAjustes(): String = ArchivoBisel(ArchivoBisel.AJUSTES, almacen.consola, repositorio.valor).texto()

    /** Sustituye los ajustes por los del archivo, después de guardar los de ahora. Devuelve lo que ha pasado. */
    fun recuperarAjustes(texto: String): String {
        val f = ArchivoBisel.leer(texto, ArchivoBisel.AJUSTES) ?: return "Ese archivo no es una copia de los ajustes de Bisel"
        val copia = File(Biblioteca.publica, "ajustes-antes-${java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.ROOT).format(java.util.Date())}.json")
        runCatching { copia.parentFile?.mkdirs(); copia.writeText(copiaAjustes()) }.onFailure { return "No se ha podido guardar una copia de los ajustes de ahora. No se ha cambiado nada." }
        val a = ajustes
        // Lo que no estuviera en la copia no es que se haya borrado: que no desaparezca de las demás consolas.
        sincronia.olvidarAcuerdo()
        guardarCambio {
            // De otra consola no valen las rutas ni el punto en el que estaban sus partidas.
            if (f.consola == almacen.consola) f.ajustes else f.ajustes.deOtraConsola(f.consola.ifEmpty { "otra" }).copy(raices = a.raices, instaladas = a.instaladas, carpetaPartidas = a.carpetaPartidas, partidas = a.partidas)
        }
        escanear(Motivo.CALLADA)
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
        val dos = repartida
        guardarCambio { editarVista(dos, f) }
    }

    /** El formato con dos pantallas. Toca un perfil u otro según cuál sea, y no el que se esté viendo. */
    internal fun ponerFormato(f: FormatoDoble) = guardarCambio { conFormatoDoble(f) }

    /** Desde Ajustes se vuelve a los primeros. Lo elegido sigue en el que se acaba de poner. */
    internal fun ponerFormatoUna(nombre: String) { desplegada = null; guardarCambio { conFormatoUna(nombre) } }

    /** L1 y R1 en una lista por grupos: al primero del siguiente. */
    fun otroGrupo(paso: Int) {
        val g = Paginas.gruposDe(renglones())
        val n = g.indexOfFirst { cursor.indice in it.de until it.hasta } + paso
        if (n !in g.indices) return tope(if (paso > 0) Direccion.ABAJO else Direccion.ARRIBA, false)
        irAlGrupo(g[n].de)
    }

    fun irAlGrupo(renglon: Int) { sonar(Toque.SECCION); poner(Cursor(0, renglon)) }

    fun ponerMenuEntero(si: Boolean) = guardarCambio { conMenuEntero(si) }

    // Las copias completas restauran los dos perfiles; un cambio normal solo edita el visible.
    private fun guardarCambio(f: Ajustes.() -> Ajustes) {
        val dos = repartida
        val c = repositorio.cambiar(f) ?: return
        if (c.toca(Parte.FUENTES)) gustos()
        // Los renglones de una página de ajustes dependen de cualquiera de ellos; una lista de juegos, no de su color.
        if (c.mueveListas || vista is Vista.Lista || vista is Vista.Asistente) recolocar()
        if (c.toca(Parte.LENGUA)) ponerLengua()
        if (c.ahora.volumenInterfaz == 0 && c.antes.volumenInterfaz != 0) alCallar()
        if (c.toca(Parte.IMAGENES, Parte.DISTRIBUCION, Parte.PANTALLAS)) buscarLoQueSeEnsena(Cambio(c.antes.visible(dos), c.ahora.visible(repartida)))
        if (c.antes.dosPantallas != c.ahora.dosPantallas) revisarPantallas?.invoke()
    }

    /** Se enseña una clase de imagen que antes no hacía falta. */
    private fun buscarLoQueSeEnsena(c: Cambio) {
        val (antes, ahora) = c.antes to c.ahora
        if (ahora.caratulasSolas && (Arte.entries.any { !antes.ensena(it) && ahora.ensena(it) && it in biblioteca.artes(ahora) } || !antes.conIconos && ahora.conIconos)) completarImagenes(Busqueda.FALTAN)
        if (antes.imagenConsolas != ahora.imagenConsolas || (!antes.conLogosDeConsola && ahora.conLogosDeConsola)) biblioteca.completarConsolas(juegos, ahora)
    }

    private fun quitarAviso() { avisoPendiente?.cancel(); aviso = null }

    fun avisar(texto: String, error: Boolean = false, ver: Vista? = null) {
        Log.i("Bisel", texto)
        val a = Aviso(texto, error, ver = ver)
        aviso = a
        avisos = (listOf(a) + avisos).take(20)
        if (error) sonar(Toque.ERROR)
        avisoPendiente?.cancel()
        // Tiempo para leerlo entero.
        avisoPendiente = ambito.launch { delay((texto.length * 70L).coerceIn(if (error) 8_000L else 4_000L, 10_000)); aviso = null }
    }

    companion object {
        /** Hasta cuándo se da por recién encendida la consola. */
        const val TRAS_ENCENDER = 5 * 60_000L
        /** Panel que acompaña al juego en la pantalla que queda libre. */
        val VISTA_JUEGO: Vista = Vista.Lista("jugando")
        val AJUSTES: Vista = Vista.Lista("ajustes")
        /** Bisel propone a qué jugar. */
        val PONME: Vista = Vista.Lista("ponme")
        /** Se espera a que alguien apruebe Bisel en RomM desde el móvil. */
        val APROBAR: Vista = Vista.Lista("aprobar")
        val GUIA_IGDB: Vista = Vista.Lista("guiaIgdb")
        val BISEL: Vista = Vista.Lista("bisel")
        /** Menús de un juego, de una consola o de una app. */
        /** Hasta estos juegos, una consola va sin filtros. */
        private const val POCOS = 12
        private val HOJAS = setOf("juego", "consola", "laapp", "partida", "guias", "quitarguia", "copias", "perfil", "modelo", "descarga", "falta")
        const val RECIENTES = Listas.RECIENTES
        const val FAVORITOS = Listas.FAVORITOS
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
        const val Z_PREMIO = "premio"
        const val Z_LOGROS = "logros"
        const val Z_ARTES = "artes"
        const val Z_OPCIONES = "opciones"
        const val Z_PIE = "pie"
        /** Lo que se espera antes de mirar si el emulador ocupa la otra pantalla: al principio, seguido; después, cada 10 segundos. */
        private val MIRADAS = longArrayOf(2_000, 2_000, 3_000, 5_000, 5_000, 10_000)
        const val Z_ENCONTRADOS = "encontrados"
        const val Z_TECLAS = "teclas"
        const val Z_HALLADOS = "hallados"
        const val Z_ULTIMAS = "ultimas"
        /** Cuántas búsquedas se guardan: las que caben debajo del teclado. */
        const val BUSQUEDAS = 3
        const val Z_PERIODOS = "periodos"
        const val Z_JUGADOS = "jugados"
        const val Z_RENGLONES = "renglones"
        val IMAGENES = setOf("png", "jpg", "jpeg", "webp")
        val VIDEOS = setOf("mp4", "webm", "mkv", "3gp", "mov")
        val ANIMADAS = VIDEOS + "gif"
        private const val TOPE_FILA = 16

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

/** Un pase compartido por ambas actividades: la de abajo dice que está lista y la de arriba arranca las dos. */
class PaseBienvenida {
    val inferiorLista = kotlinx.coroutines.CompletableDeferred<Unit>()
    /** Pone en marcha la de abajo. Se suelta al quitar el vídeo. */
    var inferior: (() -> Unit)? = null
}
