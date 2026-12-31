package com.bisel.launcher.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.Animatable
import com.bisel.nucleo.respuesta.Movimientos
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.Stroke
import coil.compose.AsyncImage
import com.bisel.launcher.Arranque
import com.bisel.launcher.aspecto.Estilo
import com.bisel.launcher.aspecto.Superficie
import com.bisel.launcher.Caratulas
import com.bisel.launcher.DatoFicha
import com.bisel.launcher.Estado
import com.bisel.launcher.Fondo
import com.bisel.launcher.Paginas
import androidx.compose.animation.togetherWith
import com.bisel.launcher.Senales
import com.bisel.launcher.Sistema
import com.bisel.launcher.Sitio
import com.bisel.launcher.Tema
import com.bisel.launcher.Vista
import com.bisel.launcher.VistaJuegos
import com.bisel.launcher.deAparatos
import com.bisel.launcher.navegacion.Papel
import com.bisel.nucleo.Arte
import com.bisel.nucleo.Categoria
import com.bisel.nucleo.Consola
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Datos
import com.bisel.nucleo.Juego
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

internal val espanol: Locale get() = com.bisel.nucleo.Textos.local

fun duracion(minutos: Int): String = when {
    minutos < 1 -> "menos de 1 min"
    minutos < 60 -> "$minutos min"
    minutos % 60 == 0 -> "${minutos / 60} h"
    else -> "${minutos / 60} h ${minutos % 60} min"
}

fun tiempo(estado: Estado, juego: Juego): String = estado.ajustes.historial[juego.id]?.let { duracion(it.total) } ?: ""

internal fun jugado(estado: Estado, juego: Juego): String {
    if (juego.remoto != null) return "En RomM, sin descargar"
    val r = estado.ajustes.historial[juego.id] ?: return "Sin empezar"
    return "Jugado ${com.bisel.nucleo.Elegir.cuando(r.ultima, System.currentTimeMillis())}, ${duracion(r.total)}"
}

/** "2004, Rockstar North, Acción" con lo que se sepa. */
private fun credito(d: Datos?, /** Lo que ya se lee en otro sitio. */ menos: Set<DatoFicha> = emptySet()): String = listOfNotNull(
    d?.ano?.toString()?.takeIf { DatoFicha.ANO !in menos }, d?.empresa?.takeIf { DatoFicha.ESTUDIO !in menos }, d?.generos?.firstOrNull()?.takeIf { DatoFicha.GENERO !in menos }?.let { com.bisel.nucleo.Generos.mostrar(it) }
).joinToString(", ")

/** Lo que enseña la parte de arriba: un juego, una consola o el nombre de la sección. */
private class Destacado(
    val titulo: String, val sobre: String = "", val corto: String = "", val detalle: String = "", val pie: String = "", val juego: Juego? = null, val esCategoria: Boolean = false,
    val otros: List<Juego> = emptyList(), val resumen: String = "", val consola: Consola? = null, /** En grande se ve la consola y no uno de sus juegos. */ val propia: Boolean = false
) {
    val cuadro get() = Cuadro(juego, otros, consola?.takeIf { esCategoria && (propia || Caratulas.elegidaConsola(it.id, Arte.FONDO) != null) })
    /** De quién sería el logo que sustituye al título. */
    val delLogo: Cuadro? get() = if (esCategoria) consola?.let { Cuadro(null, consola = it) } else juego?.let { Cuadro(it) }
}

/** Si la casilla de una consola ya dice cuántos juegos tiene. Tiene que ir a la par con Casilla, ConsolaDibujada y Linea. */
private fun cuentaEnSuCasilla(e: Estado, v: Vista, k: Categoria): Boolean {
    val z = e.zonas(v).firstOrNull { it.nombre == Estado.Z_CONSOLAS } ?: return false
    if (e.ajustes.tema == Tema.PANORAMICO || e.ajustes.tema == Tema.TIPOGRAFICO || e.ajustes.tema == Tema.CARTEL && z.columnas <= 2) return true
    val como = Caratulas.modo(k.id, e.ajustes)
    if (Consolas.porId(k.id) == null || como == com.bisel.launcher.ImagenConsola.JUEGOS) return true
    // Con foto, dibujo o logo solo se cuentan en la pantalla grande.
    return como != com.bisel.launcher.ImagenConsola.FOTO_LOGO && (!e.repartida || e.ajustes.intercambiar)
}

private fun destacado(e: Estado, v: Vista): Destacado {
    fun de(j: Juego): Destacado {
        val consola = Consolas.porId(j.consola)
        val d = e.datos(j)
        val pie = e.ajustes.notas[j.id]?.let { "Nota: $it" } ?: listOf(credito(d), if (j.discos.size > 1) "${j.discos.size} discos" else "").filter { it.isNotEmpty() }.joinToString(", ")
        return Destacado(j.titulo, consola?.nombre ?: "", consola?.corto ?: "", if (v == Estado.PONME) e.propuesta?.motivo ?: "" else jugado(e, j), pie, j, resumen = d?.resumen ?: "")
    }
    if (v == Estado.PONME) e.juegoDe(v)?.let { return de(it) }
    if (v == Estado.VISTA_JUEGO) e.quedado?.let { return de(it) }
    e.categoriaDestacada(v)?.let { k ->
        val j = e.juegoDestacado(v)
        val ultimo = j?.takeIf { e.ajustes.historial.containsKey(it.id) }
        val repetido = cuentaEnSuCasilla(e, v, k)
        // El dato de arriba cuenta algo que no esté ya en las casillas ni en la fila de Seguir jugando.
        val detalle = if (!repetido) cuantos(k.juegos.size) else if (ultimo != null && !(v == Vista.Inicio && e.filaReciente.any { it.id == ultimo.id })) "Último juego · ${ultimo.titulo}" else ""
        return Destacado(k.nombre, "Consola", k.corto, detalle, if (repetido || ultimo == null) "" else "Último: ${ultimo.titulo}", j, true, k.juegos, consola = Consolas.porId(k.id), propia = e.ajustes.fondoConsolas == com.bisel.launcher.FondoConsola.CONSOLA)
    }
    if (v is Vista.Imagenes) {
        val h = e.hallazgos.getOrNull(e.seleccion(Estado.Z_OPCIONES, v))
        val j = e.juegoDe(v)
        val pie = listOfNotNull(h?.fuente, h?.credito?.ifEmpty { null }).joinToString(", ")
        return Destacado(h?.titulo?.ifEmpty { null } ?: j?.titulo ?: Consolas.porId(v.id)?.nombre ?: "", if (v.deConsola && v.arte == Arte.PORTADA) "Imagen" else v.arte.nombre, "", if (h == null) ayuda(v) else "", pie)
    }
    if (v is Vista.Logros) e.biblioteca.progreso[v.juego]?.let { p ->
        val l = p.logros.getOrNull(e.seleccion(Estado.Z_LOGROS, v))
        val base = "${p.conseguidos} de ${p.logros.size}, ${p.puntos} de ${p.puntosTotales} puntos"
        return Destacado(l?.titulo ?: p.titulo, e.porId[v.juego]?.titulo ?: "", "", l?.descripcion ?: base, if (l != null) base else "", e.porId[v.juego])
    }
    if (v is Vista.Lista || v is Vista.Asistente) {
        val (titulo, texto) = Paginas.rotulo(e, v)
        val r = e.renglones(v).getOrNull(e.seleccion(Estado.Z_RENGLONES, v))
        val sobre = (v as? Vista.Asistente)?.let { "Paso ${it.paso + 1} de ${Paginas.pasos(e).size}" } ?: ""
        val propio = r?.explicacion.orEmpty()
        return Destacado(titulo, sobre, "", if (v is Vista.Asistente) texto else propio.ifEmpty { texto }, if (v is Vista.Asistente) propio else "")
    }
    if (v == Vista.MiTiempo) return e.juegoDeMiTiempo?.let { de(it.first) } ?: Destacado("Mi tiempo")
    e.juegoDestacado(v)?.let { return de(it) }
    return when (v) {
        // Una app con imágenes propias se ve como un juego.
        Vista.Pc, Vista.Streaming, Vista.Ps5, Vista.Apps -> e.appsDe(v).getOrNull(e.seleccion(Estado.Z_APPS, v)).let { x ->
            val f = e.fichasDe(v).getOrNull(e.seleccion(Estado.Z_EQUIPOS, v))
            // Un PC o una PS5 con imágenes propias se ve con ellas; sin icono, solo con su nombre.
            val q = f?.clave?.takeIf { it.isNotEmpty() }?.let { k -> e.ajustes.equipos.firstOrNull { it.clave == k } }
            val suyo = q?.let(e::comoJuego)?.takeIf { e.biblioteca.fichas[it.id]?.let { d -> d.fondo != null || d.logo != null } == true }
            if (f != null && suyo != null) return Destacado(f.titulo, "", "", f.detalle, juego = suyo)
            if (f != null && (!e.ajustes.fotoAparatos || f.estado != null && (f.icono == null || q != null && e.biblioteca.fichas[e.comoJuego(q).id]?.let { d -> d.portada != null || d.icono != null } == true))) return Destacado(f.titulo, detalle = f.detalle)
            if (f != null) return Destacado(f.titulo, "", "", f.detalle, esCategoria = true, consola = Consolas.porId(if (v == Vista.Ps5) "ps5" else "pc"), propia = true)
            val j = x?.let(e::comoJuego)?.takeIf { e.biblioteca.fichas[it.id]?.let { d -> d.fondo != null || d.logo != null } == true }
            Destacado(x?.nombre ?: e.pestana.nombre, if (j != null) "App" else "", juego = j)
        }
        // Arriba nunca se queda vacío: mientras se escribe, el arte del primer resultado.
        Vista.Buscar -> e.hallados.getOrNull(e.seleccion(Estado.Z_HALLADOS, v))?.let { h ->
            val k = h.consola?.let { Consolas.porId(it.id) }
            if (k == null) Destacado(h.titulo, h.clase, detalle = h.detalle.takeIf { h.app == null && it != h.clase }.orEmpty()) else Destacado(h.titulo, detalle = h.detalle, esCategoria = true, consola = k, propia = true)
        } ?: e.encontrados.firstOrNull()?.takeIf { e.repartida && e.busqueda.isNotBlank() }?.let(::de) ?: Destacado("Buscar", detalle = if (e.busqueda.isBlank()) "Juegos, consolas, apps y ajustes" else cuantos(e.encontrados.size + e.hallados.size, "resultado"))
        Vista.Escribir -> Destacado(e.campo.first, detalle = e.campo.second)
        else -> Destacado("Bisel", detalle = if (e.buscando) "Buscando juegos" else "")
    }
}

private fun ayuda(v: Vista.Imagenes) = if (v.id.startsWith("android:equipo")) when (v.arte) {
    Arte.PORTADA -> "Llena su casilla."
    Arte.FONDO -> "Lo que se ve en grande al ponerte encima."
    Arte.LOGO -> "Sustituye a su nombre en grande."
    Arte.ICONO -> "Solo el dibujo de su casilla."
} else when (v.arte) {
    Arte.PORTADA -> if (v.deConsola) "La foto o el dibujo de su casilla en el inicio." else "La que se ve en las rejillas."
    Arte.FONDO -> "La imagen ancha que se ve detrás o arriba."
    Arte.LOGO -> "Sustituye al título en grande."
    Arte.ICONO -> if (v.deConsola) "La versión pequeña, en las listas y pestañas." else "Cuadrado. Para las rejillas de iconos."
}

/** Páginas en las que tiene sentido enseñar una muestra de cómo queda. */
private fun muestra(e: Estado, v: Vista): Vista? = when (v) {
    is Vista.Lista -> when (v.id) { "aspecto", "formatos", "temas", "colores", "color", "letra", "movimiento", "fondos", "imagenes", "enpantalla", "rejillas", "cuadricula", "porConsola", "formato", "titulo", "categorias", "pestanas" -> Paginas.muestrario(e, v).vista; "consola" -> Vista.Carpeta(v.dato); else -> null }
    else -> null
}?.takeIf { e.todas.isNotEmpty() }

/**
 * Una pantalla entera. El diseño se dibuja siempre sobre un lienzo de ancho fijo (960 puntos la grande,
 * 560 la pequeña, para que la letra mida lo mismo en las dos), así que se ve igual sea cual sea la densidad que declare la consola.
 */
@Composable
fun Pantalla(estado: Estado, sistema: Sistema, principal: Boolean, pantalla: Int) {
    val ajustes = estado.ajustes
    val doble = estado.doble
    // Lo que hay detrás y sus colores no dependen de la forma de la pantalla: con eso se pinta antes de medirla.
    val detras = remember(ajustes, principal, doble) { Estilo.de(ajustes, Superficie(principal, doble, segura = Arranque.seguro)) }
    // Con el fondo de Android, la ventana deja ver lo que hay detrás.
    val transparente = detras.fondo.clase == Fondo.ANDROID && !estado.video
    // Se borra a conciencia antes de dibujar: sin un fondo opaco propio, nadie más lo haría.
    BoxWithConstraints(Modifier.fillMaxSize().then(if (transparente) Modifier.drawBehind { drawRect(Color.Black, blendMode = BlendMode.Clear) } else Modifier.background(detras.colores.bg))) {
        val ancha = constraints.maxWidth.toFloat() / constraints.maxHeight.coerceAtLeast(1) > 1.45f
        val estilo = if (ancha == principal) detras else remember(ajustes, principal, doble, ancha) { Estilo.de(ajustes, Superficie(principal, doble, ancha, Arranque.seguro)) }
        val lugares = remember { Lugares() }
        val medida = androidx.compose.ui.geometry.Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        DisposableEffect(pantalla, medida) {
            val aqui = Mesa.Sitio(lugares, medida)
            Mesa.sitios[pantalla] = aqui
            onDispose { if (Mesa.sitios[pantalla] === aqui) Mesa.sitios -= pantalla }
        }
        CompositionLocalProvider(
            LocalDensity provides Density(constraints.maxWidth / (if (ancha) 960f else 560f) * estilo.escala, estilo.letra / 100f),
            LocalEstilo provides estilo, LocalColores provides estilo.colores, LocalAjustes provides ajustes, LocalDatos provides estado::datos, LocalPedirHero provides estado::pedirHero,
            LocalIcono provides { p -> estado.app(p)?.let(sistema::icono) }, LocalSentido provides remember(estado) { { estado.sentido to estado.lateral } }, LocalGrande provides ancha, LocalAbierto provides (estado.sesion?.juego ?: estado.quedado)?.let { it.id to estado.pausado }, LocalLengua provides estado.enIngles,
            LocalPulso provides recordarPulso(estilo.ritmo) { estado.pulsacion }, LocalLugares provides lugares, LocalRumbo provides estado.rumbo
        ) {
            // En negro no se dibuja ni se mide nada: solo se espera a que la toquen.
            if (estado.apagada && estado.dialogo == null && pantalla == estado.reparto.libre) {
                Box(Modifier.fillMaxSize().background(Color.Black).semantics { contentDescription = com.bisel.nucleo.Textos.de("Encender la pantalla") }.pointerInput(Unit) { detectTapGestures(onPress = { estado.ponerLuz(Estado.Luz.NORMAL) }) })
                return@CompositionLocalProvider
            }
            if (!estado.video) FondoPantalla(estado.sesion != null, estado.sesion == null && !estado.sistema.ahorro())
            val reparto = estado.reparto
            if (estado.video) androidx.compose.runtime.key(estado.paseBienvenida) {
                Video(
                    principal, doble, estado.paseBienvenida,
                    estado.ajustes.bienvenida == com.bisel.launcher.Bienvenida.SILENCIO,
                    estado.ajustes.volumenInterfaz == 0,
                    if (estado.sinBienvenida()) null else estado::sonarBienvenida
                ) { estado.video = false }
            } else when (reparto.papel(pantalla, principal)) {
                Papel.LISTAS -> Abajo(estado, sistema, ancha, estado.vista)
                Papel.PASOS -> Pasos(estado.guia!!)
                Papel.TODO -> if (estado.repartida) Una(estado, sistema, estado.vista) else { Una(estado, sistema, estado.baseDe(estado.vista)); Hoja(estado, sistema, estado.vista) }
                // Lo que se cambia en «Pantalla de abajo» se ve en ella misma.
                Papel.MUESTRA -> if (estado.repartida || (estado.vista as? Vista.Lista)?.id != "abajo") MientrasSeAjusta(estado, sistema, estado.vista) else Compania(estado, sistema, estado.vista)
                Papel.COMPANIA -> estado.ajusteDebajo.let { if (it != null) MientrasSeAjusta(estado, sistema, it) else Compania(estado, sistema, estado.vista) }
                Papel.ARTE -> { Arriba(estado, sistema, estado.baseDe(estado.vista)); GruposArriba(estado, estado.vista) }
                Papel.NINGUNO -> Unit
            }
            val aqui = reparto.avisa(pantalla, principal)
            if (!estado.video && reparto.conMenu(pantalla, principal)) MenuRapido(estado.rapido, estado.renglonesRapido, estado.enRapido, estado.conRed, estado::cerrarRapido, estado::tocarValorRapido, estado::tocarRapido)
            if (!estado.video && aqui) { estado.letra?.let { Letrero(it) }; Avisar(estado.aviso); Pregunta(estado.dialogo, estado.eleccion, estado::responder) }
            // El arte llena la pantalla en la que se va a jugar. Si está en la otra, pasa de una a la otra.
            val cruce = estado.cruce
            val j = estado.abriendo
            val w = estado.vuelta
            if (estado.video) Unit
            else if (j != null) when {
                cruce == null || !cruce.ida || cruce.juego.id != j.id -> if (if (estado.doble) pantalla == estado.pantallaDeJuego(j) else principal) Abriendo(j)
                pantalla == cruce.a -> Llegando(cruce, pantalla)
                pantalla == cruce.de -> Dejando(cruce, pantalla, estado.sesion != null)
            }
            else if (w != null) androidx.compose.runtime.key(w) {
                when {
                    cruce == null || cruce.ida -> if (w.second == pantalla) Volviendo(w.first, estado::vueltaHecha)
                    pantalla == cruce.de -> Volviendo(cruce, pantalla, estado::vueltaHecha)
                    pantalla == cruce.a -> Recogiendo(cruce, pantalla)
                }
            }
            // Sin recibir toques: lo de debajo se sigue usando.
            if (estado.luz == Estado.Luz.ATENUADA && estado.dialogo == null && pantalla == reparto.libre) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .6f)))
        }
    }
}

/** Los pasos que se están dando en la app de la otra pantalla. */
@Composable
private fun Pasos(g: com.bisel.launcher.Guia) {
    val c = LocalColores.current
    Column(Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 24.dp), Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
        Texto(g.titulo, 27f, Modifier.padding(bottom = 6.dp), peso = 720, alto = 1.15f, lineas = 2)
        g.pasos.forEachIndexed { i, p ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                Box(Modifier.size(38.dp).background(c.ac, RoundedCornerShape(19.dp)), Alignment.Center) { Texto("${i + 1}", 18f, color = c.ao, peso = 750, lineas = 1) }
                Texto(p, 19f, Modifier.weight(1f), peso = 600, alto = 1.3f)
            }
        }
    }
}

/** Letra a la que se ha saltado con el stick derecho. */
@Composable
private fun BoxScope.Letrero(letra: String) {
    val c = LocalColores.current
    Box(Modifier.align(Alignment.Center).size(132.dp).background(c.se, esquina(22)), Alignment.Center) { Texto(letra, 84f, color = c.so, peso = 750, alto = 1f) }
}

/** Hora, wifi, Bluetooth y batería. Sin red se avisa siempre. */
@Composable
fun Hora(conRed: Boolean, modifier: Modifier = Modifier) {
    val a = LocalAjustes.current
    val c = LocalColores.current
    val contexto = LocalContext.current
    val vida = androidx.compose.ui.platform.LocalLifecycleOwner.current.lifecycle
    // Al perder o recuperar la red se vuelve a mirar en el momento.
    val s by produceState(Senales.ultimas, conRed) {
        while (true) { if (vida.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) value = Senales.leer(contexto); delay(5_000) }
    }
    val red = !conRed || a.wifi && s.wifi != null
    val azul = a.bluetooth && s.bluetooth != null
    if (!a.reloj && !a.bateria && !red && !azul) return
    // En la pantalla estrecha, con todas las secciones, no cabe la esquina entera: antes se montaban los dibujos. Se queda lo que cabe, y la hora es lo último en irse.
    if (LocalGrande.current) Esquina(s, conRed, modifier, a.reloj, red, azul, a.bateria, a.bateria)
    else BoxWithConstraints(modifier) {
        val k = minOf(1f, 100f / LocalEstilo.current.letra)
        val sitio = maxWidth.value
        val hora = if (a.reloj) anchoDe(listOf("23:59"), 16f * k, 600) else 0f
        val cifra = anchoDe(listOf("100 %"), 15f * k, 500) + 6
        fun ocupa(red: Boolean, azul: Boolean, bateria: Boolean, porciento: Boolean) = hora +
            listOf(hora > 0f, red || azul, bateria).count { it }.let { (it - 1).coerceAtLeast(0) * 12 } + (if (red) 18 else 0) + (if (azul) 20 else 0) + (if (bateria) 25 else 0) + if (porciento) cifra else 0f
        when {
            ocupa(red, azul, a.bateria, a.bateria) <= sitio -> Esquina(s, conRed, Modifier, a.reloj, red, azul, a.bateria, a.bateria, k)
            ocupa(red, azul, a.bateria, false) <= sitio -> Esquina(s, conRed, Modifier, a.reloj, red, azul, a.bateria, false, k)
            ocupa(red, false, a.bateria, false) <= sitio -> Esquina(s, conRed, Modifier, a.reloj, red, false, a.bateria, false, k)
            // Quedarse sin red es un aviso: pasa delante de la batería.
            !conRed && ocupa(true, false, false, false) <= sitio -> Esquina(s, conRed, Modifier, a.reloj, true, false, false, false, k)
            ocupa(false, false, a.bateria, false) <= sitio -> Esquina(s, conRed, Modifier, a.reloj, false, false, a.bateria, false, k)
            a.reloj && sitio >= hora * .6f -> Esquina(s, conRed, Modifier, true, false, false, false, false, k * (sitio / hora).coerceIn(.6f, 1f))
        }
    }
}

@Composable
private fun Esquina(s: Senales, conRed: Boolean, modifier: Modifier, reloj: Boolean, red: Boolean, azul: Boolean, bateria: Boolean, porciento: Boolean, k: Float = 1f) {
    val c = LocalColores.current
    Row(modifier, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        if (reloj) Texto(s.hora, 16f * k, peso = 600, lineas = 1)
        if (red || azul) Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            if (red) Cobertura(if (conRed) s.wifi else null)
            // El dibujo es estrecho y sobra lienzo a los lados. Mide lo mismo con algo conectado que sin nada.
            if (azul) Box(Modifier.width(13.dp), Alignment.Center) {
                Signo(if (s.bluetooth == true) com.bisel.launcher.Icono.BLUETOOTH_UNIDO else com.bisel.launcher.Icono.BLUETOOTH, 17.dp, if (s.bluetooth == true) c.fg else c.mu, Modifier.requiredSize(17.dp))
            }
        }
        if (bateria) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (porciento) Texto("${s.carga} %", 15f * k, color = c.mu, peso = 500, lineas = 1)
            Bateria(s.carga, s.enchufada)
        }
    }
}

/** El arte del juego elegido, muy difuminado, detrás de todo. */
@Composable
private fun Velo(d: Destacado) {
    val e = LocalEstilo.current
    if (!e.fondo.velado || d.juego == null) return
    ArteVivo(d.cuadro, Modifier.fillMaxSize().enPequeno(4).alpha((if (e.oscuro) .65f else .34f) * (1f - e.fondo.velo)).blur(17.5.dp), velo = true)
}

@Composable
private fun Abajo(estado: Estado, sistema: Sistema, ancha: Boolean, v: Vista) {
    if (v.deAparatos && v == estado.vista) { val vida = androidx.compose.ui.platform.LocalLifecycleOwner.current.lifecycle; LaunchedEffect(v) { while (true) { if (estado.sesion == null && vida.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) estado.mirarEquipos(v); delay(12_000) } } }
    Box(Modifier.fillMaxSize()) {
        Velo(destacado(estado, v))
        Orillas()
        Column(Modifier.fillMaxSize().padding(horizontal = if (ancha) 40.dp else 14.dp)) {
            // Con un juego arriba, la mosca baja aquí, en pequeño.
            if (v is Vista.Leer || v is Vista.Navegar) CabeceraLectura(estado, v, Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp))
            else if (Paginas.enGrupos(v)) CabeceraGrupo(estado, v)
            else if (!ancha && (v is Vista.Carpeta || v is Vista.Ficha)) CabeceraVuelta(estado, v)
            else Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) { Secciones(estado, Modifier.weight(1f), v); if (estado.sesion != null) estado.enMosca.firstOrNull()?.let { AnilloDescargas(it.parte ?: 0f, estado.enMosca.size) } }
            Cambio(v, Modifier.weight(1f).fillMaxWidth(), clave = ::claveVista) { Contenido(estado, sistema, Modifier.fillMaxSize(), it) }
            if (conPistas(estado, v, ancha)) Pistas(estado, Modifier.height(46.dp).padding(start = 4.dp), v) else Spacer(Modifier.height(14.dp))
        }
        if (!ancha && v == estado.vista && v !is Vista.Ficha && !conPistas(estado, v, ancha)) Atajos(estado, v)
    }
}

/** En la pantalla pequeña, donde se eligen juegos, el sitio es para las carátulas. */
private fun conPistas(e: Estado, v: Vista, ancha: Boolean) = ancha || e.ajustes.pistasSiempre || !(v == Vista.Inicio || v is Vista.Carpeta || v is Vista.Ficha || v.deAparatos)

/** El grupo de opciones que se está viendo, entre L1 y R1, y de qué juego son. */
@Composable
private fun CabeceraGrupo(estado: Estado, v: Vista) {
    val g = Paginas.gruposDe(estado.renglones(v))
    val sel = estado.seleccion(Estado.Z_RENGLONES, v)
    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        BotonVolver(estado)
        Lateral("L1") { estado.otroGrupo(-1) }
        Texto(g.firstOrNull { sel in it.de until it.hasta }?.nombre.orEmpty(), 20f, peso = 720, lineas = 1)
        Lateral("R1") { estado.otroGrupo(1) }
        Texto(com.bisel.nucleo.Textos.tal(Paginas.rotulo(estado, v).first), 15f, Modifier.weight(1f), LocalColores.current.mu, peso = 600, lineas = 1, alinear = TextAlign.End)
    }
}

/** Con las opciones abajo, arriba van sus grupos, sobre el arte del juego. */
@Composable
private fun GruposArriba(estado: Estado, v: Vista) {
    var visto by remember { mutableStateOf<Vista?>(null) }
    val esta = Paginas.enGrupos(v)
    if (esta) visto = v
    val m = Movimientos(LocalEstilo.current.ritmo.milis)
    androidx.compose.animation.AnimatedVisibility(esta, Modifier.fillMaxSize(), enter = androidx.compose.animation.fadeIn(tween(m.panelEntra)), exit = androidx.compose.animation.fadeOut(tween(m.panelSale))) {
        val x = visto ?: return@AnimatedVisibility
        val c = LocalColores.current
        val grande = LocalGrande.current
        val margen = if (grande) 40.dp else 20.dp
        val d = destacado(estado, estado.juegoDe(x)?.let { Vista.Ficha(it.id) } ?: x)
        Box(Modifier.fillMaxSize().background(c.bg)) {
            ArteGrande(d)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to c.bg.copy(alpha = .5f), .45f to c.bg.copy(alpha = .55f), 1f to c.bg.copy(alpha = .94f))))
            Hora(estado.conRed, Modifier.padding(start = margen, top = 30.dp))
            Column(Modifier.padding(start = margen, end = margen, top = 72.dp), Arrangement.spacedBy(8.dp)) {
                Texto("Opciones de", 17f, color = c.fg.copy(alpha = .85f), peso = 600, lineas = 1)
                Titulo(d, if (d.titulo.length > 26) 34f else 46f, 2, 420.dp, 110.dp)
            }
            val grupos = Paginas.gruposDe(estado.renglones(x))
            val sel = estado.seleccion(Estado.Z_RENGLONES, x)
            Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(margen).height(if (grande) 132.dp else 96.dp), Arrangement.spacedBy(if (grande) 14.dp else 8.dp)) {
                grupos.forEach { g ->
                    val aqui = sel in g.de until g.hasta
                    val t = tintaFila(aqui)
                    Column(Modifier.weight(1f).fillMaxHeight().fila(aqui, 14, c.s1.copy(alpha = .92f), false).toque(g.nombre, aqui) { estado.irAlGrupo(g.de) }.padding(horizontal = if (grande) 18.dp else 12.dp, vertical = if (grande) 16.dp else 12.dp), Arrangement.spacedBy(6.dp)) {
                        Signo(Paginas.iconoDeGrupo(g.nombre), 24.dp, t)
                        Texto(g.nombre, if (grande) 19f else 16f, color = t, peso = 700, lineas = 1)
                        if (grande) Texto(g.resumen, 14f, color = t.copy(alpha = .72f), alto = 1.3f, lineas = 2)
                    }
                }
            }
        }
    }
}

@Composable
internal fun BotonVolver(estado: Estado) {
    val c = LocalColores.current
    Row(Modifier.height(56.dp).toque("Volver") { estado.volver() }.padding(vertical = 10.dp).background(c.s2, esquina(18)).padding(start = 8.dp, end = 13.dp), Arrangement.spacedBy(5.dp), Alignment.CenterVertically) {
        Box(Modifier.size(20.dp).background(c.fg.copy(alpha = .16f), RoundedCornerShape(10.dp)), Alignment.Center) { Texto(if (estado.ajustes.botonesCambiados) "A" else "B", 12f, peso = 750, alto = 1f) }
        Signo(com.bisel.launcher.Icono.ATRAS, 17.dp)
    }
}

/** De dónde se viene y dónde se está. Dentro de una consola o de un juego, las secciones no hacen falta. */
@Composable
private fun CabeceraVuelta(estado: Estado, v: Vista) {
    val c = LocalColores.current
    val titulo = if (v is Vista.Carpeta) Consolas.porId(v.categoria)?.nombre ?: estado.todas.firstOrNull { it.id == v.categoria }?.nombre ?: "" else estado.juegoDe(v)?.titulo ?: ""
    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        BotonVolver(estado)
        val vecinos = if (v is Vista.Carpeta) estado.carpetas.size > 1 else estado.vecinos().size > 1
        fun lado(paso: Int) = if (v is Vista.Carpeta) estado.otraConsola(paso) else estado.vecino(paso)
        Row(Modifier.weight(1f), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            if (vecinos) Lateral("L1") { lado(-1) }
            // Cortado, «PlayStation 2» se lee igual que «PlayStation»: si no cabe entero, va el nombre corto.
            val corto = (v as? Vista.Carpeta)?.let { Consolas.porId(it.categoria)?.corto }
            if (corto == null) Texto(titulo, 19f, Modifier.weight(1f, fill = false), peso = 700, lineas = 1)
            else BoxWithConstraints(Modifier.weight(1f, fill = false)) { Texto(if (anchoDe(listOf(com.bisel.nucleo.Textos.de(titulo)), 19f, 700) <= maxWidth.value) titulo else corto, 19f, peso = 700, lineas = 1) }
            if (vecinos) Lateral("R1") { lado(1) }
        }
        if (v is Vista.Carpeta) {
            if (LocalEstilo.current.tema != Tema.CARTEL && LocalEstilo.current.tema != Tema.TIPOGRAFICO) Box(Modifier.size(width = 40.dp, height = 56.dp).desborda(8.dp).toque(when (estado.ajustes.vistaDe(v.categoria)) { VistaJuegos.CUADRICULA -> "Ver en horizontal"; VistaJuegos.HORIZONTAL -> "Ver en lista"; else -> "Ver carátulas" }) { estado.cambiarVista(v.categoria) }, Alignment.Center) {
                Box(Modifier.size(36.dp).background(c.s2, RoundedCornerShape(18.dp)), Alignment.Center) { Signo(when (estado.ajustes.vistaDe(v.categoria)) { VistaJuegos.CUADRICULA -> com.bisel.launcher.Icono.COLUMNAS; VistaJuegos.HORIZONTAL -> com.bisel.launcher.Icono.LISTA; else -> com.bisel.launcher.Icono.REJILLA }, 18.dp) }
            }
            val filtros = estado.filtros(v)
            if (filtros.isEmpty()) Texto(estado.listaJuegos(v).size.toString(), 16f, color = c.mu, peso = 600, lineas = 1)
            else filtros.firstOrNull { it.first == estado.filtro }?.let { (f, n) ->
                Row(Modifier.height(34.dp).background(c.s2, esquina(17)).padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Lateral("L2") { estado.otroFiltro(-1) }
                    Texto(f.nombre + "  " + n, 14f, Modifier.padding(horizontal = 9.dp), peso = 650, lineas = 1)
                    Lateral("R2") { estado.otroFiltro(1) }
                }
            }
        } else Puesto(estado)
    }
}

/**
 * Lo que enseña la pantalla pequeña mientras se tocan los ajustes en la grande. Al pasar por algo que lleva a otra página, qué es
 * y qué se puede cambiar dentro; sobre un ajuste, para qué sirve y cómo queda.
 */
@Composable
private fun MientrasSeAjusta(estado: Estado, sistema: Sistema, v: Vista) {
    val c = LocalColores.current
    val dentro = v != Estado.AJUSTES
    val secciones = estado.renglones(Estado.AJUSTES)
    val suya = if (dentro) secciones.firstOrNull { it.pagina == Paginas.seccionDe(v) } else secciones.getOrNull(estado.seleccion(Estado.Z_RENGLONES, v))
    val r = if (dentro) estado.renglones(v).getOrNull(estado.seleccion(Estado.Z_RENGLONES, v)) else suya
    val abre = (r?.abrir as? Paginas.Entrar)?.a?.takeIf { Paginas.seccionDe(it) != null }
    val muestra = if (Paginas.conMuestra(v) && estado.todas.isNotEmpty()) Paginas.muestrario(estado, v) else null
    val titulo = r?.titulo ?: Paginas.rotulo(estado, v).first
    val texto = r?.explicacion.orEmpty().ifEmpty { Paginas.rotulo(estado, abre ?: v).second }
    Column(Modifier.fillMaxSize().padding(horizontal = if (muestra != null) 16.dp else 24.dp, vertical = if (muestra != null) 16.dp else 22.dp), Arrangement.spacedBy(if (muestra != null) 12.dp else 16.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            if (muestra == null) Box(Modifier.size(56.dp).background(c.ac.copy(alpha = .18f), esquina(18)), Alignment.Center) { Signo(r?.icono ?: suya?.icono ?: com.bisel.launcher.Icono.AJUSTES, 29.dp, c.ac) }
            Texto(titulo, if (titulo.length > 24 || muestra != null) 23f else 27f, Modifier.weight(1f), peso = 720, alto = 1.15f, lineas = 2)
            if (dentro && r != null && r.valor.isNotEmpty()) Texto(r.valor, 19f, Modifier.widthIn(max = 190.dp), c.ac, peso = 700, lineas = 1)
        }
        if (texto.isNotEmpty()) Texto(texto, if (muestra != null) 16f else 17f, Modifier.fillMaxWidth(), c.mu, alto = 1.35f, lineas = if (muestra != null) 2 else 4)
        if (muestra != null) Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            EnVivo(estado, sistema, muestra, (v as? Vista.Lista)?.id == "movimiento")
        } else LoQueHay(estado.renglones(abre ?: v), if (abre == null) r else null, Modifier.weight(1f).fillMaxWidth())
    }
}

/** La vista previa de la pantalla pequeña: las dos pantallas, o en grande la única que cambia. */
@Composable
private fun EnVivo(estado: Estado, sistema: Sistema, m: Paginas.Muestrario, viva: Boolean) = BoxWithConstraints {
    val arriba = !estado.repartida
    if (m.solo) Muestra(estado, sistema, m.vista, Modifier.width(minOf(maxWidth, maxHeight * (if (arriba) 960f / 540f else 560f / 488f))), viva, solo = arriba)
    else Muestra(estado, sistema, m.vista, Modifier.fillMaxWidth(), viva, true)
}

/** Los nombres de lo que se puede cambiar en una página, por grupos. [puesto] es en el que se está. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun LoQueHay(lista: List<com.bisel.launcher.Renglon>, puesto: com.bisel.launcher.Renglon?, modifier: Modifier) {
    val c = LocalColores.current
    val tope = 16
    val grupos = remember(lista) {
        val g = mutableListOf<Pair<String, MutableList<com.bisel.launcher.Renglon>>>()
        lista.take(tope).forEach { r -> if (r.grupo != null || g.isEmpty()) g += (r.grupo ?: "") to mutableListOf(r) else g.last().second += r }
        g
    }
    Column(modifier.clipToBounds(), Arrangement.spacedBy(12.dp)) {
        grupos.forEach { (nombre, suyos) ->
            Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
                if (nombre.isNotEmpty()) Texto(nombre, 14f, color = c.mu, peso = 650, lineas = 1)
                androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp), Arrangement.spacedBy(6.dp)) {
                    suyos.forEach { r ->
                        val este = puesto != null && r.id == puesto.id
                        Box(Modifier.background(if (este) c.ac else c.s2, esquina(12)).padding(horizontal = 11.dp, vertical = 6.dp)) { Texto(r.titulo, 15f, color = if (este) c.ao else c.fg, peso = 600, lineas = 1) }
                    }
                }
            }
        }
        if (lista.size > tope) Texto("y ${lista.size - tope} más", 14f, color = c.mu, peso = 600, lineas = 1)
    }
}

/** Dentro del selector de imágenes no se cambia de pantalla al pasar de una clase a otra. */
private fun claveVista(v: Vista): Any = if (v is Vista.Imagenes) "imagenes" + v.id else v

/** Oscurece arriba y abajo, donde van las secciones y la ayuda, para que se lean sobre cualquier fondo. */
@Composable
private fun Orillas() {
    val c = LocalColores.current
    if (!LocalEstilo.current.fondo.imagen) return
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(100.dp).background(Brush.verticalGradient(listOf(c.bg.copy(alpha = .8f), Color.Transparent))))
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(150.dp).background(Brush.verticalGradient(listOf(Color.Transparent, c.bg.copy(alpha = .88f)))))
    }
}

@Composable
private fun ArteGrande(d: Destacado, modifier: Modifier = Modifier.fillMaxSize(), lado: Float = 1f, foco: Float = .5f, /** Al entrar en una consola llega y se posa. En la ficha ya es el que se estaba viendo. */ posa: Boolean = LocalLlegada.current?.let { it.entra && it.empieza } == true) {
    val lugares = LocalLugares.current
    if (d.juego != null || d.cuadro.consola != null) ArteVivo(d.cuadro.let { Cuadro(it.juego, it.otros, it.consola, lado, foco) }, modifier.onGloballyPositioned { lugares.marco = it }, posa = posa) else Box(modifier)
}

/** El título en letra o, si lo hay y se quiere, el logo del juego o de la consola. */
@Composable
private fun Titulo(d: Destacado, tam: Float, lineas: Int = 3, ancho: Dp = 430.dp, alto: Dp = 128.dp, modifier: Modifier = Modifier, h: Float = -1f, /** Hasta dónde puede crecer el logo sin salirse de su hueco. */ tope: Float = 2f, /** Cuánto fondo lleva detrás el título escrito. */ respaldo: Float = 0f) {
    val quien = d.delLogo?.takeIf { LocalAjustes.current.logos }
    val logo = quien?.let { logoDe(it) }
    val desde = remember(quien?.clave) { android.os.SystemClock.uptimeMillis() }
    // Un parpadeo de margen por si el logo ya estaba cargado; después se lee el título y el logo espera a que uno se pare.
    var escrito by remember(quien?.clave) { mutableStateOf(quien == null) }
    var dibujado by remember(quien?.clave) { mutableStateOf(false) }
    LaunchedEffect(quien?.clave) { delay(50); if (!dibujado) escrito = true }
    val quieto = LocalEstilo.current.ritmo.milis == 0
    val reducido = LocalEstilo.current.reducido
    LaunchedEffect(quien?.clave, logo != null) { if (logo != null) { if (escrito && !quieto) delay((250 - (android.os.SystemClock.uptimeMillis() - desde)).coerceAtLeast(0)); dibujado = true } }
    val paso by animateFloatAsState(if (dibujado && logo != null) 1f else 0f, tween(if (escrito) LocalEstilo.current.ritmo.hasta(120) else 0), label = "logo")
    // El logo de otra consola llega casi a su tamaño y se posa. Corriendo por la lista se queda quieto.
    val rumbo = LocalRumbo.current
    val llega = remember(quien?.clave) { Animatable(if (d.esCategoria && !quieto && !reducido && !rumbo.corre) .97f else 1f) }
    val seccion = Movimientos(LocalEstilo.current.ritmo.milis).seccion
    LaunchedEffect(llega, dibujado) { if (dibujado && llega.value < 1f) llega.animateTo(1f, tween(seccion, easing = POSARSE)) }
    Box(modifier, BiasAlignment(h, 1f)) {
        val visto = if (!escrito) 0f else 1f - paso
        if (paso < 1f) Titular(d.titulo, tam, Modifier.respaldo(LocalColores.current.bg, respaldo * visto, 44.dp).alpha(visto), lineas = lineas, alinear = alineado(h), cerco = if (respaldo > 0f) 14.dp else 0.dp)
        if (logo != null && dibujado) {
            val s = logo.intrinsicSize
            val forma = if (s.width > 0 && s.height > 0) s.width / s.height else 2f
            val escala = ((if (d.esCategoria) LocalAjustes.current.consolaLogo else LocalAjustes.current.logoTamano) / 100f).coerceAtMost(tope)
            val w = minOf(ancho.value, alto.value * escala * forma).coerceAtMost(ancho.value * escala.coerceAtMost(1f))
            Image(logo, d.titulo, Modifier.width(w.dp).height((w / forma).dp).graphicsLayer { alpha = paso; scaleX = llega.value; scaleY = llega.value }, Alignment.BottomStart, ContentScale.Fit)
        }
    }
}

private fun alineado(h: Float) = if (h < 0) TextAlign.Start else if (h > 0) TextAlign.End else TextAlign.Center

/** Dónde va el título cuando se pone sobre el arte, o nulo si el tema lo coloca aparte. */
private fun sitioDe(a: com.bisel.launcher.Ajustes, d: Destacado, conDos: Boolean = false): Sitio? {
    // Escaparate deja el arte limpio: el título va abajo, donde ya van los de las consolas, y no tapa la cara de nadie.
    val s = if (a.logoSitio != Sitio.TEMA) a.logoSitio else if (a.tema == Tema.CARTEL) Sitio.CENTRO else if (conDos && a.tema == Tema.ESCAPARATE) Sitio.ABAJO else return null
    // En el centro taparía la propia consola.
    val foto = d.cuadro.consola?.let { a.fondoConsolas != com.bisel.launcher.FondoConsola.LOGO && Caratulas.elegidaConsola(it.id, Arte.FONDO) == null } == true
    return if (foto && s.h == 0f && s.v == 0f) Sitio.ABAJO else s
}

/** El arte entero con el logo encima, donde se haya elegido. Sin placa, el arte se oscurece lo justo para que se lea. */
@Composable
private fun ArteConTitulo(d: Destacado, s: Sitio, tam: Float, ancho: Dp, alto: Dp, margen: Dp, arriba: Dp = margen) {
    val a = LocalAjustes.current
    val c = LocalColores.current
    Box(Modifier.fillMaxSize()) {
        ArteGrande(d, lado = if (d.cuadro.consola == null) 1f else -s.h, foco = .5f - s.h * .14f)
        if (!a.logoPlaca) Box(Modifier.fillMaxSize().background(when {
            s.v > 0 -> Brush.verticalGradient(.34f to Color.Transparent, 1f to c.bg.copy(alpha = .92f))
            s.v < 0 -> Brush.verticalGradient(0f to c.bg.copy(alpha = .9f), .58f to Color.Transparent)
            s.h < 0 -> Brush.horizontalGradient(0f to c.bg.copy(alpha = .82f), .62f to Color.Transparent)
            s.h > 0 -> Brush.horizontalGradient(.38f to Color.Transparent, 1f to c.bg.copy(alpha = .82f))
            else -> Brush.radialGradient(listOf(c.bg.copy(alpha = .42f), c.bg.copy(alpha = .06f)))
        }))
        Column(
            Modifier.align(BiasAlignment(s.h, s.v)).llega(1, 4, 26.dp).asoma(d.titulo).padding(start = margen, end = margen, bottom = margen, top = if (s.v < 0) arriba else margen)
                .then(if (a.logoPlaca) Modifier.background(c.bg.copy(alpha = .94f), esquina(18)).padding(horizontal = 28.dp, vertical = 20.dp) else Modifier),
            Arrangement.spacedBy(10.dp), BiasAlignment.Horizontal(s.h)
        ) {
            // A media altura el arte apenas se oscurece: cada texto lleva detrás lo que le falta.
            val respaldo = if (a.logoPlaca || s.v != 0f) 0f else .34f
            Titulo(d, if (d.titulo.length > 26) tam * .72f else tam, 2, ancho, alto, h = s.h, respaldo = respaldo)
            val datos = listOf(d.detalle, d.pie).filter { it.isNotEmpty() }.joinToString("  ·  ")
            if (a.logoDatos && datos.isNotEmpty()) Texto(datos, 16f, Modifier.widthIn(max = ancho).respaldo(c.bg, respaldo, 30.dp), if (respaldo > 0f) c.fg else c.fg.copy(alpha = .92f), peso = if (respaldo > 0f) 650 else 550, lineas = 2, alinear = alineado(s.h), cerco = if (respaldo > 0f) 7.dp else 0.dp)
        }
    }
}

/** La imagen señalada en el selector, en grande. */
@Composable
private fun Prevista(estado: Estado, v: Vista.Imagenes, modifier: Modifier) {
    val c = LocalColores.current
    val h = estado.hallazgos.getOrNull(estado.seleccion(Estado.Z_OPCIONES, v))
    val liso = v.arte == Arte.LOGO || v.arte == Arte.ICONO || v.deConsola
    Box(modifier) {
        if (h != null) AsyncImage(h.url, null, Modifier.fillMaxSize().then(if (liso) Modifier.background(c.s1, esquina(14)).padding(26.dp) else Modifier.redondo(14)), contentScale = if (v.arte == Arte.FONDO && !v.deConsola) ContentScale.Crop else ContentScale.Fit, alignment = if (liso) Alignment.Center else Alignment.CenterStart)
        else {
            val m = Modifier.fillMaxSize().then(if (liso) Modifier.background(c.s1, esquina(14)).padding(26.dp) else Modifier.redondo(14))
            val escala = if (v.arte == Arte.FONDO && !v.deConsola) ContentScale.Crop else ContentScale.Fit
            estado.juegoDe(v)?.let { ImagenJuego(it, v.arte, m, contentScale = escala) } ?: Consolas.porId(v.id)?.let { DibujoConsola(it, v.arte, m) }
        }
    }
}

/** Código para seguir escribiendo desde el móvil. */
@Composable
private fun DesdeElMovil(m: com.bisel.nucleo.DesdeMovil?, lado: Dp) {
    if (m == null) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CodigoQr(m.direccion!!, Modifier.size(lado))
        Texto("O escríbelo en tu móvil: abre la cámara y apunta aquí. Tiene que estar en la misma red.", 14f, Modifier.width(maxOf(lado, 230.dp)), LocalColores.current.mu, alto = 1.35f, lineas = 4)
        Texto(m.direccion!!.removePrefix("http://"), 14f, peso = 600, lineas = 1)
    }
}

/** Código para aprobar Bisel en RomM, que también se puede escribir a mano. */
@Composable
private fun ParaAprobar(m: com.bisel.nucleo.Romm.Companion.Emparejamiento?, lado: Dp) {
    if (m == null) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CodigoQr(m.enlace, Modifier.size(lado))
        Texto(m.codigo.chunked(4).joinToString(" "), 30f, peso = 750, lineas = 1)
    }
}

/** La página del paso elegido, para abrirla en el móvil. Los pasos que se hacen en Bisel no llevan ninguna. */
@Composable
private fun QrDelPaso(estado: Estado, v: Vista, lado: Dp) {
    val web = Paginas.webIgdb(estado.seleccion(Estado.Z_RENGLONES, v)) ?: return Spacer(Modifier.size(lado))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CodigoQr(web, Modifier.size(lado))
        Texto(com.bisel.nucleo.Textos.tal(web.removePrefix("https://")), 14f, Modifier.width(maxOf(lado, 230.dp)), peso = 600, lineas = 2)
    }
}

@Composable
private fun Arriba(estado: Estado, sistema: Sistema, v: Vista) {
    val tema = LocalEstilo.current.tema
    val chica = !LocalGrande.current
    Box(Modifier.fillMaxSize()) {
        Vecinos(estado, v)
        // Con el arte a toda pantalla, lo nuevo puede ponerse encima de lo anterior. Las consolas en foto dejan ver lo de debajo.
        fun llena(x: Vista) = x is Vista.Ficha || (x == Vista.Inicio || x is Vista.Carpeta) && (chica || estado.ajustes.franja == 0) && (tema == Tema.ESCAPARATE || tema == Tema.CARTEL) && destacado(estado, x).let { it.juego != null && it.cuadro.consola == null }
        Cambio(v, Modifier.fillMaxSize(), tapa = ::llena, clave = { x -> if (x is Vista.Imagenes) claveVista(x) else if (destacado(estado, x).juego == null) x else if (x is Vista.Ficha || x is Vista.Logros || x is Vista.Lista || x is Vista.Leer || x is Vista.Navegar || x is Vista.Info) "ficha" else tema }) { ArribaDe(estado, sistema, it) }
        LaMosca(estado, Modifier.align(Alignment.TopEnd).padding(end = 40.dp, top = 24.dp))
    }
}

@Composable
private fun ArribaDe(estado: Estado, sistema: Sistema, v: Vista) {
    val c = LocalColores.current
    val d = destacado(estado, v)
    val muestra = muestra(estado, v)
    if (v == Vista.MiTiempo) return Box(Modifier.fillMaxSize()) {
        ArteGrande(d)
        // Las cifras son muchas: el arte se queda a la derecha y, en la pequeña, muy atrás.
        Box(Modifier.fillMaxSize().background(if (LocalGrande.current) Brush.horizontalGradient(.3f to c.bg.copy(alpha = .94f), 1f to c.bg.copy(alpha = .3f)) else Brush.verticalGradient(0f to c.bg.copy(alpha = .8f), .4f to c.bg.copy(alpha = .9f))))
        if (estado.hayTiempo) TableroTiempo(estado, v) else Titular("Mi tiempo", if (LocalGrande.current) 64f else 42f, Modifier.align(Alignment.BottomStart).padding(if (LocalGrande.current) 40.dp else 28.dp))
        Hora(estado.conRed, Modifier.padding(start = if (LocalGrande.current) 40.dp else 26.dp, top = 30.dp))
    }
    Box(Modifier.fillMaxSize()) {
        val app = if (v == Vista.Apps || v.deAparatos) estado.appsDe(v).getOrNull(estado.seleccion(Estado.Z_APPS, v)) else null
        if (app != null) {
            Column(Modifier.align(Alignment.Center), Arrangement.spacedBy(24.dp), Alignment.CenterHorizontally) {
                IconoApp(sistema, app, Modifier.size(if (LocalGrande.current) 144.dp else 112.dp))
                Titular(com.bisel.nucleo.Textos.tal(app.nombre), if (LocalGrande.current) 44f else 32f, lineas = 1)
            }
            Hora(estado.conRed, Modifier.padding(start = 40.dp, top = 30.dp))
            return@Box
        }
        if (d.juego == null && d.cuadro.consola == null) {
            if (!LocalGrande.current) Column(Modifier.fillMaxSize().padding(start = 28.dp, end = 28.dp, top = 76.dp, bottom = 28.dp), Arrangement.spacedBy(12.dp, Alignment.Bottom)) {
                if (v is Vista.Imagenes) Prevista(estado, v, Modifier.weight(1f).fillMaxWidth())
                else if (v == Vista.Escribir) DesdeElMovil(estado.movil, 150.dp)
                else if (v == Estado.APROBAR) ParaAprobar(estado.servidorRomm.emparejando, 200.dp)
                else if (v == Estado.GUIA_IGDB) QrDelPaso(estado, v, 200.dp)
                else if (muestra != null) Muestra(estado, sistema, muestra, Modifier.fillMaxWidth(), (v as? Vista.Lista)?.id == "movimiento", true)
                if (d.sobre.isNotEmpty()) Texto(d.sobre, 16f, color = c.mu, peso = 600)
                Titular(d.titulo, if (d.titulo.length > 14) 30f else 42f, lineas = 2)
                if (d.detalle.isNotEmpty()) Texto(d.detalle, 17f, alto = 1.4f, lineas = 4)
                if (d.pie.isNotEmpty()) Texto(d.pie, 15f, color = c.mu, alto = 1.4f, lineas = 3)
            } else Row(Modifier.fillMaxSize().padding(40.dp), Arrangement.spacedBy(44.dp), Alignment.Bottom) {
                Column(Modifier.weight(1f), Arrangement.spacedBy(12.dp)) {
                    if (d.sobre.isNotEmpty()) Texto(d.sobre, 16f, color = c.mu, peso = 600)
                    Titular(d.titulo, if (v is Vista.Imagenes) (if (d.titulo.length > 22) 30f else 42f) else if (d.titulo.length > 22) 46f else 64f)
                    Texto(d.detalle, 18f, Modifier.widthIn(max = 520.dp), alto = 1.4f, lineas = 5)
                    if (d.pie.isNotEmpty()) Texto(d.pie, 16f, Modifier.widthIn(max = 520.dp), c.mu, alto = 1.4f, lineas = 4)
                }
                if (muestra != null) Muestra(estado, sistema, muestra, Modifier.width(300.dp), (v as? Vista.Lista)?.id == "movimiento")
                else if (v is Vista.Asistente) Simbolo(Modifier.size(280.dp))
                else if (v is Vista.Imagenes) Prevista(estado, v, Modifier.width(520.dp).height(400.dp))
                else if (v == Vista.Escribir) DesdeElMovil(estado.movil, 230.dp)
                else if (v == Estado.APROBAR) ParaAprobar(estado.servidorRomm.emparejando, 300.dp)
                else if (v == Estado.GUIA_IGDB) QrDelPaso(estado, v, 300.dp)
            }
            Hora(estado.conRed, Modifier.padding(start = 40.dp, top = 30.dp))
            return@Box
        }
        val tema = if (v is Vista.Ficha || v is Vista.Logros || v is Vista.Lista || v is Vista.Leer || v is Vista.Navegar || v is Vista.Info || v.deAparatos) Tema.ESCAPARATE else LocalEstilo.current.tema
        val propio = v !is Vista.Ficha && v !is Vista.Logros && v !is Vista.Lista && v !is Vista.Leer && v !is Vista.Navegar && v !is Vista.Info
        val sitio = if (propio && tema != Tema.VITRINA && tema != Tema.TIPOGRAFICO) sitioDe(estado.ajustes, d, true) else null
        if (sitio != null) {
            if (LocalGrande.current) ArteConTitulo(d, sitio, 58f, 560.dp, 150.dp, 40.dp, 84.dp) else ArteConTitulo(d, sitio, 40f, 400.dp, 116.dp, 24.dp, 70.dp)
            Box(Modifier.fillMaxWidth().height(90.dp).background(Brush.verticalGradient(listOf(c.bg.copy(alpha = .7f), Color.Transparent))))
            Hora(estado.conRed, Modifier.padding(start = 40.dp, top = 30.dp))
            return@Box
        }
        if (v is Vista.Ficha) {
            ArteGrande(d, posa = false)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(.3f to Color.Transparent, 1f to c.bg.copy(alpha = .94f))))
            // En claro, las letras son oscuras: el arte se aparta también por la izquierda.
            if (!LocalEstilo.current.oscuro) Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to c.bg.copy(alpha = .86f), .4f to c.bg.copy(alpha = .7f), .72f to Color.Transparent)))
            PrimeraParte(estado, v, d, Modifier.align(Alignment.BottomStart).asoma(d.titulo).padding(if (LocalGrande.current) 40.dp else 24.dp).fillMaxWidth())
            Hora(estado.conRed, Modifier.padding(start = 40.dp, top = 30.dp))
            return@Box
        }
        if (tema == Tema.VITRINA || tema == Tema.TIPOGRAFICO) Velo(d)
        when (tema) {
            Tema.ESCAPARATE, Tema.CARTEL -> {
                val franja = estado.ajustes.franja / 100f
                ArteGrande(d, if (franja == 0f) Modifier.fillMaxSize() else Modifier.fillMaxSize().fundido(franja to Color.Transparent, franja + .3f to Color.Black), foco = .72f)
                // El título se lee aunque el arte llegue debajo de él. Dos tramos: con tres, el Android virtual se colgaba.
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(.34f to Color.Transparent, 1f to c.bg.copy(alpha = .92f))))
                Column(Modifier.align(Alignment.BottomStart).llega(1, 4, 26.dp).asoma(d.titulo).padding(40.dp).width(470.dp), Arrangement.spacedBy(12.dp)) {
                    // Con la franja estrecha el texto ya va sobre el arte: lleva detrás lo que le falta, y sin gris.
                    if (d.sobre.isNotEmpty()) Texto(d.sobre, 16f, Modifier.respaldo(c.bg, .34f, 30.dp), peso = 650, lineas = 1, cerco = 7.dp)
                    Titulo(d, if (d.titulo.length > 26) 46f else 60f, respaldo = .34f)
                    if (d.detalle.isNotEmpty()) Texto(d.detalle, 17f, peso = 600, lineas = 3, cerco = 7.dp)
                    if (d.pie.isNotEmpty()) Texto(d.pie, 16f, peso = 600, lineas = 2, cerco = 7.dp)
                }
                Hora(estado.conRed, Modifier.padding(start = 40.dp, top = 30.dp))
            }
            Tema.VITRINA -> {
                // La carátula entera, con la forma de su caja, se elija la que se elija para las listas.
                val p = Caratulas.proporcion(estado.ajustes.copy(imagenJuegos = Arte.PORTADA, forma = com.bisel.launcher.Forma.CONSOLA), d.juego?.consola)
                val j = d.juego?.takeIf { d.cuadro.consola == null && !d.esCategoria }
                if (j != null) { val pedir = LocalPedirHero.current; LaunchedEffect(j.id) { delay(600); pedir(j) } }
                if (!LocalGrande.current) {
                    if (j != null) Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 68.dp, bottom = 24.dp), Arrangement.spacedBy(12.dp)) {
                        // El logo y los datos van a la derecha de la carátula; debajo de las dos cosas, solo la descripción.
                        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), Alignment.BottomStart) {
                            val ancho = minOf(maxHeight * (estado.ajustes.caratulaTamano / 100f) * p, maxWidth * .46f)
                            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp), Alignment.Bottom) {
                                ImagenJuego(j, Arte.PORTADA, Modifier.width(ancho).aspectRatio(p).redondo(12), d.otros) { PortadaEscrita(j, corto(j)) }
                                Column(Modifier.weight(1f), Arrangement.spacedBy(12.dp)) {
                                    Titulo(d, if (d.titulo.length > 22) 28f else 34f, 3, 260.dp, 96.dp)
                                    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                                    androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp), Arrangement.spacedBy(8.dp), maxLines = 4) { datosDe(estado, j, estado.ajustes.datosFicha).take(6).forEach { UnDato(it) } }
                                }
                            }
                        }
                        // Reserva su sitio aunque falte, para que la carátula no cambie de tamaño de un juego a otro.
                        Texto(d.resumen.replace("\n\n", " "), 16f, Modifier.heightIn(min = 68.dp), alto = 1.4f, lineas = 3)
                    } else Column(Modifier.align(Alignment.BottomStart).padding(24.dp), Arrangement.spacedBy(10.dp)) {
                        if (d.cuadro.consola != null) Box(Modifier.size(230.dp)) { ConsolaGrande(d.cuadro.consola!!, Modifier.fillMaxSize()) }
                        else if (d.juego != null) ImagenJuego(d.juego, Arte.PORTADA, Modifier.height(230.dp).aspectRatio(p, matchHeightConstraintsFirst = true).redondo(12), d.otros) { PortadaEscrita(d.juego, corto(d.juego)) }
                        Titulo(d, if (d.titulo.length > 22) 30f else 40f, 2, 380.dp, 84.dp)
                        if (d.detalle.isNotEmpty()) Texto(d.detalle, 16f, lineas = 2)
                    }
                    Hora(estado.conRed, Modifier.padding(start = 40.dp, top = 30.dp))
                } else BoxWithConstraints(Modifier.fillMaxSize()) {
                    // La carátula ocupa todo el alto que dejan los márgenes, o la parte que se elija, y nunca más de media pantalla de ancho.
                    val conCaratula = d.cuadro.consola == null && d.juego != null
                    val cabe = maxHeight - 80.dp
                    val ancho = minOf(cabe * (estado.ajustes.caratulaTamano / 100f) * p, (maxWidth - 80.dp) * .5f)
                    // Si llega hasta la hora, la hora se pone a su lado.
                    val tapa = conCaratula && cabe - ancho / p < 28.dp
                    Row(Modifier.align(Alignment.BottomStart).padding(40.dp).heightIn(max = cabe), Arrangement.spacedBy(44.dp), Alignment.Bottom) {
                        if (d.cuadro.consola != null) Box(Modifier.size(400.dp)) { ConsolaGrande(d.cuadro.consola!!, Modifier.fillMaxSize()) }
                        else if (d.juego != null) ImagenJuego(d.juego, Arte.PORTADA, Modifier.width(ancho).aspectRatio(p).lugar(true).redondo(14), d.otros) { PortadaEscrita(d.juego, corto(d.juego)) }
                        Column(Modifier.weight(1f).padding(top = if (tapa) 40.dp else 0.dp), Arrangement.spacedBy(12.dp)) {
                            if (d.sobre.isNotEmpty()) Texto(d.sobre, 16f, color = c.mu, peso = 600, lineas = 1)
                            if (j == null) {
                                Titulo(d, if (d.titulo.length > 26) 42f else 56f, 4)
                                if (d.detalle.isNotEmpty()) Texto(d.detalle, 17f, lineas = 2)
                                if (d.pie.isNotEmpty()) Texto(d.pie, 16f, color = c.mu, lineas = 2)
                            } else {
                                Titulo(d, if (d.titulo.length > 26) 40f else 48f, 2, 400.dp, 104.dp)
                                DatosFicha(estado, j, Modifier.padding(top = 4.dp))
                                if (d.resumen.isNotEmpty()) Texto(d.resumen.replace("\n\n", " "), 16f, Modifier.weight(1f, false).padding(top = 4.dp).widthIn(max = 620.dp), alto = 1.4f, lineas = 6)
                            }
                        }
                    }
                    Hora(estado.conRed, Modifier.padding(start = if (tapa) 40.dp + ancho + 44.dp else 40.dp, top = if (tapa) 40.dp else 30.dp))
                }
            }
            Tema.PANORAMICO -> Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) { ArteGrande(d) }
                Row(Modifier.fillMaxWidth().height(142.dp).padding(horizontal = 40.dp), Arrangement.spacedBy(40.dp), Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
                        if (!d.esCategoria) Texto(d.sobre, 15f, color = c.mu, peso = 600, lineas = 1)
                        Titulo(d, if (d.titulo.length > 24) 34f else 48f, 2, alto = 84.dp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Hora(estado.conRed)
                        Texto(d.detalle, 15f, lineas = 2, alinear = TextAlign.End)
                        if (d.pie.isNotEmpty()) Texto(d.pie, 15f, Modifier.widthIn(max = 320.dp), c.mu, lineas = 1)
                    }
                }
            }
            Tema.TIPOGRAFICO -> {
                Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(40.dp), Arrangement.spacedBy(26.dp)) {
                    val enorme = if (d.esCategoria) d.corto else d.titulo
                    val tam = when { enorme.length <= 3 -> 380f; enorme.length <= 5 -> 260f; enorme.length <= 7 -> 210f; enorme.length <= 10 -> 160f; enorme.length <= 24 -> 116f; else -> 76f }
                    Texto(enorme, tam, Modifier.offset(x = (-tam * .03f).dp), c.ac, peso = 750, alto = .86f, juntar = -.05f, lineas = 3)
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Texto(if (d.esCategoria) d.titulo else d.sobre, 21f, peso = 700, lineas = 1)
                        Texto(d.detalle, 21f, lineas = 1)
                        Texto(d.pie, 21f, Modifier.widthIn(max = 380.dp), c.mu, lineas = 1)
                    }
                }
                Hora(estado.conRed, Modifier.padding(start = 40.dp, top = 30.dp))
            }
        }
    }
}

/** Lo que se ve de lo elegido en la otra pantalla cuando la grande lleva el menú entero. Se elige en «Pantalla de abajo». */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun Compania(estado: Estado, sistema: Sistema, v: Vista) {
    // Una app o un aparato no tienen ni descripción ni datos: se ven como con el reparto de siempre. Sus juegos, como los de Juegos.
    if (v == Vista.Apps || v.deAparatos && estado.juegoDestacado(v) == null) {
        // La hora y lo demás ya están arriba, con el menú.
        val ajustes = LocalAjustes.current
        return CompositionLocalProvider(LocalAjustes provides remember(ajustes) { ajustes.copy(reloj = false, bateria = false, wifi = false, bluetooth = false) }) { ArribaDe(estado, sistema, v) }
    }
    val c = LocalColores.current
    val o = estado.ajustes.abajo
    val grande = LocalGrande.current
    // En una página que no es de ningún juego se queda lo último que se señaló en el inicio.
    val d = (if (v == Vista.MiTiempo) listOf(v) else listOf(v, estado.baseDe(v), Vista.Inicio)).distinct().map { destacado(estado, it) }.firstOrNull { it.juego != null || it.cuadro.consola != null }
    if (d == null) return Box(Modifier.fillMaxSize(), Alignment.Center) { Simbolo(Modifier.size(if (grande) 220.dp else 170.dp)) }
    val j = d.juego?.takeIf { !d.esCategoria }
    if (j != null) { val pedir = LocalPedirHero.current; LaunchedEffect(j.id) { delay(600); pedir(j) } }
    val datos = if (j != null) datosDe(estado, j, o.datos) else if (o.datos.any { it != DatoFicha.DESCRIPCION }) resumen(estado, d) else emptyList()
    val texto = if (j != null && DatoFicha.DESCRIPCION in o.datos) d.resumen.replace("\n\n", " ") else ""
    val margen = if (grande) 40.dp else 26.dp
    val conCaratula = o.imagen == com.bisel.launcher.ImagenAbajo.CARATULA && j != null
    val ajustes = LocalAjustes.current
    val titulo: @Composable (Dp) -> Unit = { ancho ->
        // El logo de aquí tiene su propio tamaño, y no depende de si las demás vistas llevan logos.
        if (o.titulo != com.bisel.launcher.TituloAbajo.NADA) CompositionLocalProvider(LocalAjustes provides remember(ajustes, o) { ajustes.copy(logos = o.titulo == com.bisel.launcher.TituloAbajo.LOGO, logoTamano = o.logoTamano, consolaLogo = o.logoTamano) }) {
            Titulo(d, (if (d.titulo.length > 22) 32f else 44f) * (if (grande) 1.2f else if (conCaratula) .8f else 1f), if (conCaratula) 3 else 2, ancho, if (grande) 130.dp else 96.dp, respaldo = if (conCaratula) 0f else .34f)
        }
    }
    val fichas: @Composable () -> Unit = {
        if (datos.isNotEmpty()) androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(24.dp), Arrangement.spacedBy(9.dp), maxLines = if (conCaratula) 5 else 3) { datos.forEach { UnDato(it) } }
    }
    val descripcion: @Composable () -> Unit = { if (texto.isNotEmpty()) Texto(texto, 16f, Modifier.widthIn(max = 720.dp), c.fg.copy(alpha = .92f), alto = 1.4f, lineas = o.renglones) }
    if (conCaratula) {
        Velo(d)
        val p = Caratulas.proporcion(estado.ajustes.copy(imagenJuegos = Arte.PORTADA, forma = com.bisel.launcher.Forma.CONSOLA), j!!.consola)
        Column(Modifier.fillMaxSize().padding(margen), Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
            BoxWithConstraints(Modifier.weight(1f, false).fillMaxWidth()) {
                val ancho = minOf(maxHeight * p, maxWidth * .48f)
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(if (grande) 36.dp else 20.dp), Alignment.Bottom) {
                    ImagenJuego(j, Arte.PORTADA, Modifier.width(ancho).aspectRatio(p).lugar(true).redondo(12), d.otros) { PortadaEscrita(j, corto(j)) }
                    Column(Modifier.weight(1f).asoma(d.titulo), Arrangement.spacedBy(14.dp)) { titulo(if (grande) 420.dp else 240.dp); fichas() }
                }
            }
            descripcion()
        }
        return
    }
    Box(Modifier.fillMaxSize()) {
        ArteGrande(d)
        if (o.imagen == com.bisel.launcher.ImagenAbajo.CAPTURA && j != null) Captura(j, estado.datos(j))
        val hayTexto = o.titulo != com.bisel.launcher.TituloAbajo.NADA || datos.isNotEmpty() || texto.isNotEmpty()
        // El fondo sube con el texto: sin nada escrito, la imagen se ve entera.
        if (hayTexto) Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Brush.verticalGradient(0f to Color.Transparent, .34f to c.bg.copy(alpha = .78f), 1f to c.bg.copy(alpha = .95f)))
                .padding(start = margen, end = margen, top = if (grande) 110.dp else 84.dp, bottom = margen).asoma(d.titulo),
            Arrangement.spacedBy(14.dp)
        ) { titulo(if (grande) 520.dp else 380.dp); fichas(); descripcion() }
    }
}

/** Una pantalla del juego, encima de su arte. Mientras llega, o si no hay ninguna, se ve lo de debajo. */
@Composable
private fun Captura(j: Juego, datos: Datos?) {
    val lista by androidx.compose.runtime.produceState(emptyList<Any>(), j.id, datos, Caratulas.vuelta) { value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Caratulas.capturas(j, datos) } }
    androidx.compose.runtime.key(j.id, lista) {
        var intento by remember { androidx.compose.runtime.mutableIntStateOf(0) }
        lista.getOrNull(intento)?.let { x -> AsyncImage(x, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, onError = { Caratulas.fallo(x); intento++ }) }
    }
}

/** El símbolo de Bisel: una B hecha con dos pantallas de esquinas biseladas, la de abajo encendida. */
@Composable
fun Simbolo(modifier: Modifier) {
    val c = LocalColores.current
    Canvas(modifier) {
        // Sobre 100 unidades, con las mismas medidas que el icono.
        val u = size.minDimension / 100
        fun Path.trazo(vararg p: Float) { moveTo(p[0] * u, p[1] * u); for (i in 2 until p.size step 2) lineTo(p[i] * u, p[i + 1] * u); close() }
        val luz = Path().apply { trazo(25f, 54.5f, 71f, 54.5f, 77f, 60.5f, 77f, 75.5f, 71f, 81.5f, 25f, 81.5f) }
        val cuerpo = Path().apply {
            fillType = PathFillType.EvenOdd
            trazo(13f, 6.5f, 73f, 6.5f, 85f, 18.5f, 85f, 36.5f, 73f, 48.5f, 77f, 48.5f, 89f, 60.5f, 89f, 81.5f, 77f, 93.5f, 13f, 93.5f)
            trazo(25f, 18.5f, 67f, 18.5f, 73f, 24.5f, 73f, 36.5f, 67f, 42.5f, 25f, 42.5f)
            trazo(25f, 54.5f, 71f, 54.5f, 77f, 60.5f, 77f, 75.5f, 71f, 81.5f, 25f, 81.5f)
        }
        drawPath(luz, c.ac)
        drawPath(cuerpo, c.fg)
    }
}

/** El inicio en miniatura, con tus juegos y los ajustes que se están tocando. [viva]: repite la transición elegida, si las hay. */
@Composable
private fun Muestra(estado: Estado, sistema: Sistema, v: Vista, modifier: Modifier, viva: Boolean = false, /** Las dos pantallas, una al lado de otra. */ enFila: Boolean = false, /** Solo la de arriba o, si es falso, solo la de abajo. */ solo: Boolean? = null) {
    val a = LocalEstilo.current
    val dentro by produceState(false, viva, a.transicion, a.ritmo) { value = false; while (viva && a.ritmo.milis > 0) { delay(1_100L + a.ritmo.milis * 2); value = !value } }
    val esta = if (dentro) estado.carpetas.firstOrNull()?.let { Vista.Carpeta(it.id) } ?: v else v
    CompositionLocalProvider(LocalSentido provides { (if (dentro) 1 else -1) to false }) {
        Box(modifier.clearAndSetSemantics { }) {
            if (solo == true) Miniatura(estado, true, 960f) { Una(estado, sistema, esta) }
            else if (solo == false) Miniatura(estado, false, 560f) { Abajo(estado, sistema, false, esta) }
            else if (enFila) Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1.45f)) { Miniatura(estado, true, 960f) { if (estado.repartida) Arriba(estado, sistema, esta) else Una(estado, sistema, esta) } }
                Box(Modifier.weight(1f)) { Miniatura(estado, false, 560f) { if (estado.repartida) Abajo(estado, sistema, false, esta) else Compania(estado, sistema, esta) } }
            } else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!estado.repartida) Miniatura(estado, true, 960f) { Una(estado, sistema, esta) } else {
                    Miniatura(estado, true, 960f) { Arriba(estado, sistema, esta) }
                    Miniatura(estado, false, 560f) { Abajo(estado, sistema, false, esta) }
                }
            }
            // Un cristal: es solo para verla. Recoge el dedo antes que los botones de dentro y no lo gasta, así que la lista en la que está se sigue pudiendo arrastrar.
            Box(Modifier.matchParentSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } })
        }
    }
}

@Composable
private fun Miniatura(estado: Estado, arriba: Boolean, lienzo: Float, contenido: @Composable () -> Unit) {
    val grande = lienzo > 700f
    val ajustes = estado.ajustes
    val doble = estado.doble
    val e = remember(ajustes, arriba, doble, grande) { Estilo.de(ajustes, Superficie(arriba, doble, grande, Arranque.seguro)) }
    val c = e.colores
    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(lienzo / (if (arriba) 540f else 488f)).redondo(8).background(c.bg).border(1.dp, c.ln, esquina(8))) {
        CompositionLocalProvider(LocalDensity provides Density(constraints.maxWidth / lienzo * e.escala, LocalDensity.current.fontScale), LocalGrande provides grande, LocalEstilo provides e, LocalColores provides c, LocalPulso provides null, LocalLugares provides remember { Lugares() }) { FondoPantalla(true, estado.sesion == null && !estado.sistema.ahorro()); contenido() }
    }
}

/** El logo o el nombre del juego del que se habla en esa vista. */
@Composable
internal fun TituloDe(estado: Estado, v: Vista, tam: Float, ancho: Dp, alto: Dp) = Titulo(destacado(estado, v), tam, 2, ancho, alto, respaldo = .34f)

/** Todo en una sola pantalla: Odin, o Thor en modo simple. */
@Composable
private fun Una(estado: Estado, sistema: Sistema, v: Vista) {
    val c = LocalColores.current
    val tema = if (v.deAparatos) Tema.ESCAPARATE else LocalEstilo.current.tema
    if (v.deAparatos) { val vida = androidx.compose.ui.platform.LocalLifecycleOwner.current.lifecycle; LaunchedEffect(v) { while (true) { if (estado.sesion == null && vida.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) estado.mirarEquipos(v); delay(12_000) } } }
    fun enJuegos(x: Vista) = x == Vista.Inicio || x is Vista.Carpeta || x.deAparatos
    fun conArte(x: Vista) = x is Vista.Ficha || x == Estado.PONME
    // El arte a sangre y, encima, las secciones y las listas.
    fun sobreArte(x: Vista) = enJuegos(x) && tema == Tema.ESCAPARATE || x == Vista.MiTiempo || x == Estado.VISTA_JUEGO && estado.quedado != null
    fun ficha(x: Vista) = conArte(x) || x is Vista.Info || x is Vista.Leer || x is Vista.Navegar || x is Vista.Logros || x is Vista.Imagenes
    val conFondo = LocalEstilo.current.fondo.hay
    Box(Modifier.fillMaxSize()) {
        Vecinos(estado, v)
        // El arte va aparte del contenido: cambia con un fundido aunque las listas entren de otra forma.
        Cambio(v, Modifier.fillMaxSize(), true, { x -> if (sobreArte(x) || conArte(x)) "arte" else if (enJuegos(x)) tema else if (ficha(x)) "velo" else "" }) { x ->
            Box(Modifier.fillMaxSize()) {
                val d = destacado(estado, x)
                if (x == Vista.Inicio && estado.inicioEspecial == "Inmersivo") FondoInmersivo(estado)
                else if (enJuegos(x) && tema != Tema.ESCAPARATE || ficha(x) && !conArte(x)) Velo(d)
                if (sobreArte(x) || conArte(x)) {
                    // A sangre. El arte se retira por la izquierda, donde está el título, y por abajo, donde están los botones.
                    // En claro, un arte oscuro a medio borrar ensucia el blanco: empieza más a la derecha y de golpe.
                    val lado = if (LocalEstilo.current.oscuro) arrayOf(0f to Color.Transparent, .16f to Color.Black.copy(alpha = .16f), .66f to Color.Black) else arrayOf(.44f to Color.Transparent, .76f to Color.Black)
                    // En las listas, el dibujo de una consola cabe entero encima de ellas, sin secciones ni casillas por delante.
                    val hueco = if (conArte(x) || estado.doble) null else if (x == Vista.Inicio && estado.inicioEspecial == "Signature") DpSize(360.dp, 215.dp) else DpSize(300.dp, 128.dp)
                    CompositionLocalProvider(LocalHueco provides hueco) { ArteGrande(d, Modifier.fillMaxSize().fundido(*lado).fundido(0f to Color.Black, (if (conArte(x)) .5f else .4f) to Color.Black, (if (conArte(x)) .9f else .76f) to Color.Transparent, vertical = true), foco = .68f) }
                    // Las carátulas en grande se ponen encima del arte: detrás, solo un rastro.
                    if (x is Vista.Carpeta && estado.enGrande(x.categoria)) Box(Modifier.fillMaxSize().background(c.bg.copy(alpha = .72f)))
                    // En la ficha hay texto seguido: necesita un fondo tranquilo aunque el arte sea muy claro.
                    // En la pantalla estrecha la descripción llega de lado a lado: si la hay, el velo también, y el arte queda libre arriba.
                    if (conArte(x) && !LocalGrande.current && d.resumen.isNotEmpty()) Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Transparent, .14f to c.bg.copy(alpha = .3f), .26f to c.bg.copy(alpha = .78f), 1f to c.bg.copy(alpha = .84f))))
                    else if (conArte(x) && LocalEstilo.current.oscuro) Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to c.bg.copy(alpha = .9f), .5f to c.bg.copy(alpha = .78f), .72f to c.bg.copy(alpha = .55f), .92f to Color.Transparent)))
                    // En la segunda parte de la ficha manda el texto: el arte se queda muy atrás.
                    if (x is Vista.Ficha && !estado.doble) {
                        val tapa by animateFloatAsState(if (estado.enJugar(x)) 0f else .66f, tween(LocalEstilo.current.ritmo.hasta(320)), label = "arte")
                        Box(Modifier.fillMaxSize().drawBehind { drawRect(c.bg, alpha = tapa) })
                    }
                    // Las secciones y la hora se leen sobre cualquier imagen.
                    if (LocalEstilo.current.oscuro) Box(Modifier.fillMaxWidth().height(104.dp).background(Brush.verticalGradient(0f to c.bg.copy(alpha = .92f), .5f to c.bg.copy(alpha = .72f), 1f to Color.Transparent)))
                }
            }
        }
        Orillas()
        Column(Modifier.fillMaxSize().padding(horizontal = 40.dp)) {
            Row(Modifier.fillMaxWidth().height(60.dp), verticalAlignment = Alignment.CenterVertically) {
                if (v is Vista.Leer || v is Vista.Navegar) CabeceraLectura(estado, v, Modifier.weight(1f))
                else if (v is Vista.Ficha) Puesto(estado)
                else if (ficha(v)) Texto(if (v == Estado.PONME) "Sugerir juego" else estado.juegoDe(v)?.titulo ?: Consolas.porId((v as? Vista.Imagenes)?.id ?: "")?.nombre ?: "", 16f, color = c.mu, peso = 600, lineas = 1)
                else Secciones(estado, if (!LocalEstilo.current.oscuro && sobreArte(v)) Modifier.placa(c.bg).padding(horizontal = if (LocalGrande.current) 8.dp else 0.dp) else Modifier, v, enPlaca = !LocalEstilo.current.oscuro)
                if (v !is Vista.Leer && v !is Vista.Navegar) Spacer(Modifier.weight(1f))
                val tapada = !LocalEstilo.current.oscuro && (sobreArte(v) || conArte(v))
                Hora(estado.conRed, if (tapada) Modifier.height(56.dp).placa(c.bg).padding(horizontal = if (LocalGrande.current || conArte(v)) 13.dp else 5.dp) else Modifier.padding(start = if (LocalGrande.current) 16.dp else 8.dp))
            }
            Cambio(v, Modifier.weight(1f).fillMaxWidth(), clave = { x -> if (estado.enDosPaneles(x)) "ajustes" + estado.detras(x).count { estado.enDosPaneles(it) }.let { if (it > 1) it else 0 } else claveVista(x) }) { Centro(estado, sistema, it, conFondo) }
            Row(Modifier.fillMaxWidth().height(46.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) { Pistas(estado, Modifier.weight(1f).fillMaxHeight(), v); LaMosca(estado) }
        }
    }
}

/** En claro, sobre el arte: el mismo fondo, igual de alto y separado del borde, para las secciones y para la hora. Lo que se toca sigue siendo toda la barra. */
@Composable
private fun Modifier.placa(fondo: Color): Modifier {
    val forma = esquina(20)
    return drawBehind {
        val alto = minOf(40.dp.toPx(), size.height)
        val placa = forma.createOutline(Size(size.width, alto), layoutDirection, this)
        translate(top = (size.height - alto) / 2) { drawOutline(placa, fondo.copy(alpha = .88f)) }
    }
}

/** La mosca con lo que hay en marcha. Durante el asistente no sale. */
@Composable
private fun LaMosca(estado: Estado, modifier: Modifier = Modifier) =
    if (estado.enAsistente) Mosca(emptyList(), 0, modifier) { } else Mosca(estado.enMosca, estado.porActualizar, modifier) { estado.ir(Vista.Lista("actividad")) }

/** Qué lugar ocupa el juego de la ficha en la lista de la que viene. */
@Composable
private fun Puesto(estado: Estado) {
    val lista = estado.vecinos()
    val i = lista.indexOfFirst { it.id == estado.juegoFicha?.id }
    if (lista.size > 1 && i >= 0) Texto("${i + 1} de ${lista.size}", 16f, color = LocalColores.current.mu, peso = 600, lineas = 1)
}

/** Un dato con su nombre y, si se puede medir, cuánto lleva. */
internal class DatoSuelto(val nombre: String, val valor: String, val parte: Float? = null, /** Hasta dónde puede llegar. */ val ancho: Dp = 230.dp)

private fun fecha(d: Datos?): String? = d?.salida?.let { runCatching { LocalDate.parse(it).format(DateTimeFormatter.ofPattern("d MMM yyyy", espanol)) }.getOrNull() } ?: d?.ano?.toString()

/** Todo lo que se sabe del juego y de cómo lo llevas, en el orden en que se lee. */
private fun datosDe(estado: Estado, j: Juego, cuales: Set<DatoFicha>): List<DatoSuelto> {
    val r = estado.ajustes.historial[j.id]
    val d = estado.datos(j)
    val logros = estado.biblioteca.progreso[j.id]?.takeIf { it.logros.isNotEmpty() }
    return buildList {
        fun pon(q: DatoFicha, valor: String?, parte: Float? = null) { if (q in cuales && !valor.isNullOrBlank()) add(DatoSuelto(q.corto, valor, parte)) }
        if (j.remoto != null) { if (DatoFicha.JUGADO in cuales) add(DatoSuelto("Está", "En RomM")) } else if (r == null) pon(DatoFicha.JUGADO, "Sin empezar") else {
            pon(DatoFicha.JUGADO, duracion(r.total), d?.dura?.takeIf { it > 0 }?.let { (r.total.toFloat() / it).coerceAtMost(1f) })
            pon(DatoFicha.ULTIMA, com.bisel.nucleo.Elegir.cuando(r.ultima, System.currentTimeMillis()))
        }
        estado.biblioteca.compatible(j)?.let { add(DatoSuelto("En GameNative", it)) }
        // Con un solo dato basta el número; con varios, cada uno dice qué es y arriba va de dónde salen.
        if (DatoFicha.DURA in cuales) duraciones(d).let { l ->
            if (l.size == 1) add(DatoSuelto("Dura", horas(l[0].second)))
            else if (l.isNotEmpty()) add(DatoSuelto(d?.duraDe ?: "Dura", com.bisel.nucleo.Textos.run { tal(l.joinToString(" · ") { (que, n) -> de(que) + " " + horas(n) }) }, ancho = 460.dp))
        }
        logros?.let { pon(DatoFicha.LOGROS, "${it.conseguidos} de ${it.logros.size}", it.conseguidos.toFloat() / it.logros.size) }
        if (estado.biblioteca.cuentas.romm != null && estado.ajustes.partidas[j.id] != null) pon(DatoFicha.PARTIDA, if (estado.hayOtraPartida(j)) "Hay otra" else "Al día")
        pon(DatoFicha.ANO, fecha(d))
        pon(DatoFicha.ESTUDIO, d?.empresa)
        pon(DatoFicha.EDITORA, d?.editora?.takeIf { it != d.empresa || DatoFicha.ESTUDIO !in cuales })
        pon(DatoFicha.GENERO, d?.generos?.map { com.bisel.nucleo.Generos.mostrar(it) }?.distinct()?.take(2)?.joinToString(", "))
        pon(DatoFicha.JUGADORES, d?.jugadores)
        pon(DatoFicha.NOTA, d?.nota?.let { "$it de 100" }, d?.nota?.let { it / 100f })
        pon(DatoFicha.EDAD, d?.edad)
        pon(DatoFicha.SAGA, d?.saga)
        pon(DatoFicha.REGION, com.bisel.nucleo.Region.de(j.ruta.substringAfterLast('/')).joinToString(", ") { it.nombre })
        pon(DatoFicha.EMULADOR, estado.emulador(j)?.takeIf { j.remoto == null }?.let(estado::nombre))
        pon(DatoFicha.TAMANO, (j.remoto?.tamano ?: estado.tamano(j)).takeIf { it > 0 }?.let { com.bisel.launcher.descargas.Descargas.tamano(it) })
    }
}

/** Lo que se dice de un juego o de una consola sin entrar en ellos. */
private fun resumen(estado: Estado, d: Destacado): List<DatoSuelto> {
    // Un PC o una PS5: lo que se sabe de él ya está escrito.
    if (d.esCategoria && d.otros.isEmpty()) return emptyList()
    if (!d.esCategoria) return d.juego?.let { datosDe(estado, it, setOf(DatoFicha.JUGADO, DatoFicha.ULTIMA, DatoFicha.LOGROS, DatoFicha.ANO, DatoFicha.GENERO)) }.orEmpty()
    val h = estado.ajustes.historial
    val minutos = d.otros.sumOf { h[it.id]?.total ?: 0 }
    val ultimo = d.otros.filter { it.id in h }.maxByOrNull { h[it.id]?.ultima ?: 0 }
    return listOfNotNull(
        DatoSuelto("Juegos", d.otros.count { it.remoto == null }.toString()), d.otros.count { it.remoto != null }.takeIf { it > 0 }?.let { DatoSuelto("En RomM", "$it más") },
        if (minutos > 0) DatoSuelto("Has jugado", duracion(minutos)) else null, d.otros.count { it.id !in h && it.remoto == null }.takeIf { it > 0 }?.let { DatoSuelto("Sin empezar", it.toString()) },
        ultimo?.let { DatoSuelto("Lo último", it.titulo) }
    )
}

/** Lo elegido en Ajustes, en una o dos filas. Lo que no cabe se lee en Datos. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun DatosFicha(estado: Estado, j: Juego, modifier: Modifier = Modifier, /** Lo que ya se lee en otra parte de la ficha. */ menos: Set<DatoFicha> = emptySet()) {
    val lista = datosDe(estado, j, estado.ajustes.datosFicha - menos)
    androidx.compose.foundation.layout.FlowRow(modifier, Arrangement.spacedBy(30.dp), Arrangement.spacedBy(9.dp), maxLines = 2) { lista.forEach { UnDato(it) } }
}

@Composable
internal fun UnDato(d: DatoSuelto, modifier: Modifier = Modifier) {
    val c = LocalColores.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Texto(d.nombre, 14f, color = c.mu, peso = 600, alto = 1.2f, lineas = 1)
        Texto(d.valor, 17f, Modifier.widthIn(max = d.ancho), peso = 650, alto = 1.25f, lineas = 1)
        if (d.parte != null) Box(Modifier.padding(top = 3.dp).width(74.dp).height(3.dp).background(c.ln, esquina(2))) { Box(Modifier.fillMaxWidth(d.parte).fillMaxHeight().background(c.ac, esquina(2))) }
    }
}

/** Todos los datos de un juego y su descripción entera. Se recorre con la cruceta. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun Info(estado: Estado, v: Vista.Info, modifier: Modifier = Modifier) {
    val c = LocalColores.current
    val j = estado.juegoDe(v) ?: return
    val d = estado.datos(j)
    val rollo = rememberScrollState()
    val ritmo = LocalEstilo.current.recorre
    LaunchedEffect(estado.altoInfo) { rollo.animateScrollTo(estado.altoInfo, tween(ritmo)) }
    BoxWithConstraints(modifier) {
        val alto = constraints.maxHeight
        LaunchedEffect(rollo.maxValue, alto) { estado.topeInfo = rollo.maxValue.takeIf { it != Int.MAX_VALUE } ?: 0; estado.hojaInfo = alto }
        Row(Modifier.fillMaxSize(), Arrangement.spacedBy(38.dp)) {
            if (!estado.repartida) ImagenJuego(j, Arte.PORTADA, Modifier.padding(top = 6.dp).width(236.dp).aspectRatio(Caratulas.proporcion(estado.ajustes.copy(imagenJuegos = Arte.PORTADA), j.consola)).redondo(12)) { PortadaEscrita(j, corto(j)) }
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rollo, enabled = true).padding(end = 12.dp, top = 6.dp, bottom = 24.dp), Arrangement.spacedBy(20.dp)) {
                if (!estado.repartida) Titular(j.titulo, if (j.titulo.length > 30) 30f else 38f, lineas = 2)
                androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(32.dp), Arrangement.spacedBy(16.dp)) { datosDe(estado, j, DatoFicha.entries.toSet()).forEach { UnDato(it) } }
                estado.ajustes.notas[j.id]?.let { Texto("Tu nota: $it", 17f, peso = 600, alto = 1.45f) }
                val texto = d?.resumen
                if (texto != null) Texto(texto, 18f, alto = 1.5f)
                else Texto(if (estado.biblioteca.avance != null) "Todavía no hay descripción. Bisel está buscando." else "Ningún sitio tiene su descripción. Con X se vuelve a buscar; si el nombre del archivo es raro, cambia antes el título en Opciones.", 17f, color = c.mu, alto = 1.45f)
                val de = d?.credito ?: d?.fuente?.takeIf { texto != null }?.let { estado.biblioteca.nombre(it) }
                if (de != null) Texto("Fuente: $de", 14f, color = c.mu)
            }
        }
        if (rollo.maxValue in 1 until Int.MAX_VALUE) {
            val parte = alto.toFloat() / (alto + rollo.maxValue)
            Box(Modifier.align(Alignment.TopEnd).width(3.dp).fillMaxHeight().background(c.ln.copy(alpha = .5f), esquina(2))) {
                Box(Modifier.fillMaxWidth().fillMaxHeight(parte).graphicsLayer { translationY = rollo.value.toFloat() / rollo.maxValue * (alto - size.height) }.background(c.mu, esquina(2)))
            }
        }
    }
}

/** La consola, y de cuándo es si no se lee en otro sitio. */
private fun procedencia(estado: Estado, j: Juego, d: Destacado): String {
    // Lo que ocupa una descarga se sabe antes de pedirla, quepa o no en el botón.
    val datos = if (estado.doble && !estado.repartida) emptySet() else estado.ajustes.datosFicha
    return listOf(d.sobre, credito(estado.datos(j), datos), if (j.discos.size > 1) "${j.discos.size} discos" else "").filter { it.isNotEmpty() }.joinToString("  ·  ")
}

/** Un favorito lleva su estrella al lado del título. */
@Composable
private fun TituloFicha(estado: Estado, d: Destacado, tam: Float, lineas: Int, ancho: Dp, alto: Dp, modifier: Modifier = Modifier) = Row(modifier, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
    Titulo(d, tam, lineas, ancho, alto, Modifier.weight(1f, false))
    if (d.juego?.id in estado.ajustes.favoritos) SignoLleno(com.bisel.launcher.Icono.ESTRELLA, (tam * .45f).dp, LocalColores.current.ac)
}

/** Cuánto se lleva jugado de lo que dura, si se sabe. */
@Composable
private fun Llevas(estado: Estado, j: Juego, modifier: Modifier) {
    val c = LocalColores.current
    val r = estado.ajustes.historial[j.id]
    val dura = estado.datos(j)?.dura?.takeIf { it > 0 && DatoFicha.DURA in estado.ajustes.datosFicha }
    if (DatoFicha.JUGADO !in estado.ajustes.datosFicha) return
    if (r == null || dura == null || j.remoto != null) return Texto(jugado(estado, j), 16f, modifier, c.fg.copy(alpha = .85f), 600, lineas = 1)
    Row(modifier, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Box(Modifier.width(230.dp).height(5.dp).background(c.fg.copy(alpha = .24f), esquina(3))) { Box(Modifier.fillMaxWidth((r.total.toFloat() / dura).coerceIn(.01f, 1f)).fillMaxHeight().background(c.ac, esquina(3))) }
        Texto("Llevas ${duracion(r.total)} de unas ${horas(dura)}", 16f, color = c.fg.copy(alpha = .9f), peso = 600, lineas = 1)
    }
}

/** Lo primero de una ficha: qué juego es, de qué va en una frase, cuánto llevas y jugar. */
@Composable
private fun PrimeraParte(estado: Estado, v: Vista.Ficha, d: Destacado, modifier: Modifier, /** Lo demás está más abajo, en la misma pantalla. */ sigue: Boolean = false) {
    val c = LocalColores.current
    val j = d.juego ?: return
    val grande = LocalGrande.current
    val accion = estado.botonesDe(Estado.Z_ACCIONES, j).first()
    val suelto = if (cabeDetalle(accion) && grande) "" else accion.detalle
    Column(modifier) {
        Texto(listOf(procedencia(estado, j, d), suelto).filter { it.isNotEmpty() }.joinToString("  ·  "), 16f, Modifier.llega(0, 6, 18.dp), color = c.fg.copy(alpha = .8f), peso = 600, lineas = 1)
        TituloFicha(estado, d, if (d.titulo.length > 26) 40f else 54f, 2, if (grande) 460.dp else 360.dp, if (grande) 124.dp else 96.dp, Modifier.llega(1, 6, 18.dp).padding(top = 6.dp))
        val fallo = j.remoto?.let { estado.descargas.de(it)?.fallo }
        val frase = if (DatoFicha.DESCRIPCION in estado.ajustes.datosFicha) primeraFrase(d.resumen) else ""
        if (fallo != null || frase.isNotEmpty()) Texto(fallo ?: frase, 17f, Modifier.llega(2, 6, 18.dp).widthIn(max = 620.dp).padding(top = 10.dp), if (fallo != null) c.gr else c.fg.copy(alpha = .92f), if (fallo != null) 600 else 500, alto = 1.4f, lineas = 2)
        Llevas(estado, j, Modifier.llega(3, 6, 18.dp).padding(top = 12.dp))
        // Con un juego en marcha arriba esto no se ve: jugar va con las listas.
        Row(Modifier.llega(5, 6, 18.dp).padding(top = 18.dp, bottom = if (sigue) 10.dp else 0.dp).fillMaxWidth().height(62.dp), verticalAlignment = Alignment.CenterVertically) {
            BotonFicha(accion, estado.enJugar(v), true, Modifier.width(250.dp)) { estado.tocar(Estado.Z_ACCIONES, 0) }
            Spacer(Modifier.weight(1f))
            if (sigue) Row(Modifier.fillMaxHeight().toque("Más de este juego") { estado.otraParte() }.padding(start = 16.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                Texto("Más de este juego", 15f, color = c.fg.copy(alpha = .8f), peso = 600, lineas = 1)
                Signo(com.bisel.launcher.Icono.CHEVRON, 16.dp, c.fg.copy(alpha = .8f), Modifier.graphicsLayer { rotationZ = 90f })
            }
        }
    }
}

/** De qué va, en una frase. Lo demás se lee debajo. */
internal fun primeraFrase(texto: String): String = texto.trim().substringBefore("\n").let { t -> Regex("""(?<=[.!?…])\s+(?=[\p{Lu}¿¡"«])""").split(t, 2).first() }

/** Cuánto se ha jugado está en la primera parte, y los logros, en su botón. */
internal fun yaDichos(estado: Estado, j: Juego): Set<DatoFicha> = setOfNotNull(DatoFicha.JUGADO, DatoFicha.LOGROS.takeIf { estado.premio(j) != null })

/** Lo demás de la ficha con una pantalla: descripción, datos, logros y los otros botones. */
@Composable
private fun SegundaParte(estado: Estado, v: Vista.Ficha, d: Destacado) {
    val c = LocalColores.current
    val j = d.juego ?: return
    Column(Modifier.fillMaxSize().padding(bottom = 10.dp)) {
        TituloFicha(estado, d, 28f, 1, 260.dp, 52.dp)
        Column(Modifier.weight(1f).padding(top = 12.dp), Arrangement.spacedBy(16.dp)) {
            if (d.resumen.isNotEmpty() && DatoFicha.DESCRIPCION in estado.ajustes.datosFicha) Texto(d.resumen.replace("\n\n", " "), 17f, Modifier.weight(1f, false).widthIn(max = 720.dp), c.fg.copy(alpha = .92f), alto = 1.42f, lineas = estado.ajustes.lineasResumen + 1)
            estado.ajustes.notas[j.id]?.let { Texto("Nota: $it", 16f, Modifier.widthIn(max = 720.dp), c.fg.copy(alpha = .9f), 600, alto = 1.4f, lineas = 2) }
            DatosFicha(estado, j, menos = yaDichos(estado, j))
        }
        if (estado.premio(j) != null) BotonLogros(estado, v, Modifier.padding(bottom = 8.dp))
        val sel = estado.seleccion(Estado.Z_MAS, v)
        Row(Modifier.fillMaxWidth().height(58.dp), Arrangement.spacedBy(2.dp)) {
            estado.botonesDe(Estado.Z_MAS, j).forEachIndexed { i, a -> BotonFicha(a, i == sel, false, Modifier.width(150.dp).weight(1f, false)) { estado.tocar(Estado.Z_MAS, i) } }
        }
    }
}

/** La ficha en una pantalla, en dos partes: primero lo justo para jugar y, al bajar, lo demás. */
@Composable
private fun FichaUna(estado: Estado, v: Vista.Ficha, d: Destacado) {
    if (estado.doble) return FichaConCompania(estado, v, d)
    val m = LocalEstilo.current.ritmo.hasta(320)
    val reducido = LocalEstilo.current.reducido
    androidx.compose.animation.AnimatedContent(estado.enJugar(v), Modifier.fillMaxSize(), transitionSpec = {
        val aparece = androidx.compose.animation.fadeIn(tween(m))
        val seVa = androidx.compose.animation.fadeOut(tween(m / 2))
        if (reducido || m == 0) aparece togetherWith seVa
        else {
            val lado = if (targetState) -1 else 1
            (aparece + androidx.compose.animation.slideInVertically(tween(m, easing = POSARSE)) { it / 3 * lado }) togetherWith (seVa + androidx.compose.animation.slideOutVertically(tween(m, easing = POSARSE)) { -it / 3 * lado })
        }
    }, label = "ficha") { primera ->
        if (primera) Box(Modifier.fillMaxSize(), Alignment.BottomStart) { PrimeraParte(estado, v, d, Modifier.fillMaxWidth(), true) }
        else SegundaParte(estado, v, d)
    }
}

/** Con el menú entero arriba, la descripción y los datos ya están abajo: aquí, el juego y sus botones. */
@Composable
private fun FichaConCompania(estado: Estado, v: Vista.Ficha, d: Destacado) {
    val c = LocalColores.current
    val j = d.juego ?: return
    val lista = estado.accionesFicha(j)
    val sel = estado.seleccion(Estado.Z_ACCIONES, v)
    val abajo = estado.ajustes.abajo.datos
    Column(Modifier.fillMaxSize(), Arrangement.Bottom) {
        val suelto = lista.first().let { if (cabeDetalle(it)) "" else it.detalle }
        Texto(listOf(procedencia(estado, j, d), suelto).filter { it.isNotEmpty() }.joinToString("  ·  "), 16f, Modifier.llega(0, 6, 18.dp), color = c.fg.copy(alpha = .8f), peso = 600, lineas = 1)
        TituloFicha(estado, d, if (d.titulo.length > 26) 38f else 50f, 2, 460.dp, 110.dp, Modifier.llega(1, 6, 18.dp).padding(top = 6.dp))
        val nota = estado.ajustes.notas[j.id]
        val fallo = j.remoto?.let { estado.descargas.de(it)?.fallo }
        if (fallo != null || nota != null) Texto(fallo ?: "Nota: $nota", 16f, Modifier.llega(2, 6, 18.dp).width(600.dp).padding(top = 10.dp), if (fallo != null) c.gr else c.fg.copy(alpha = .9f), 600, alto = 1.4f, lineas = 2)
        if (DatoFicha.DESCRIPCION !in abajo && d.resumen.isNotEmpty() && DatoFicha.DESCRIPCION in estado.ajustes.datosFicha) Texto(d.resumen.replace("\n\n", " "), 16f, Modifier.llega(3, 6, 18.dp).width(620.dp).padding(top = 10.dp), c.fg.copy(alpha = .9f), alto = 1.4f, lineas = estado.ajustes.lineasResumen)
        if (abajo.all { it == DatoFicha.DESCRIPCION }) DatosFicha(estado, j, Modifier.llega(4, 6, 18.dp).padding(top = 16.dp)) else Llevas(estado, j, Modifier.llega(4, 6, 18.dp).padding(top = 12.dp))
        Row(Modifier.llega(5, 6, 18.dp).padding(top = 18.dp, bottom = 10.dp).fillMaxWidth().height(62.dp), Arrangement.spacedBy(2.dp)) {
            lista.forEachIndexed { i, a -> BotonFicha(a, i == sel, i == 0, Modifier.width(if (i == 0) 250.dp else 140.dp).weight(if (i == 0) 250f else 140f, false)) { estado.tocar(Estado.Z_ACCIONES, i) } }
        }
    }
}

/**
 * Ajustes con una pantalla, en columnas encadenadas: a la izquierda, la lista de la que se viene con lo que se abrió
 * marcado; a la derecha, donde se está, con la ruta y el título encima. Entrar corre las columnas y B las devuelve.
 */
@Composable
private fun DosPaneles(estado: Estado, sistema: Sistema, v: Vista) {
    val c = LocalColores.current
    val dentro = v != Estado.AJUSTES
    val padre = if (dentro) estado.detras(v).lastOrNull { estado.enDosPaneles(it) } ?: Estado.AJUSTES else v
    val hermanos = estado.renglones(padre)
    val enRaiz = padre == Estado.AJUSTES
    val abierto = when {
        !dentro -> estado.seleccion(Estado.Z_RENGLONES, v)
        enRaiz -> hermanos.indexOfFirst { it.pagina == Paginas.seccionDe(v) }
        else -> estado.lugarEn(Estado.Z_RENGLONES, padre)
    }
    // Antes de entrar se ve lo que hay dentro de la sección señalada.
    val pagina = if (dentro) v else hermanos.getOrNull(abierto)?.pagina?.let { Vista.Lista(it) } ?: v
    val lista = estado.renglones(pagina)
    val sel = if (dentro) estado.seleccion(Estado.Z_RENGLONES, v) else -1
    val muestra = Paginas.conMuestra(pagina) && estado.todas.isNotEmpty()
    // En la pantalla estrecha no caben los dos, y se perdía el nombre de los ajustes: primero las secciones y, al entrar, lo de dentro.
    val uno = !LocalGrande.current
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.weight(1f).fillMaxWidth(), Arrangement.spacedBy(30.dp)) {
            if (!uno || !dentro) Column((if (uno) Modifier.weight(1f) else Modifier.width(272.dp)).fillMaxHeight(), Arrangement.spacedBy(12.dp)) {
                if (!enRaiz) Row(Modifier.height(34.dp).toque("Volver") { estado.volver() }, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                    Signo(com.bisel.launcher.Icono.ATRAS, 18.dp, c.mu)
                    Texto(Paginas.rotulo(estado, padre).first, 18f, color = c.mu, peso = 650, lineas = 1)
                }
                Lista(hermanos, if (dentro) -1 else abierto, Modifier.weight(1f).fillMaxWidth().alpha(if (dentro) .72f else 1f), if (dentro) abierto else -1, estrecha = true, compacta = true) { i ->
                    if (!dentro) estado.tocar(Estado.Z_RENGLONES, i) else if (enRaiz) estado.irASeccion(i) else { estado.volver(); estado.tocar(Estado.Z_RENGLONES, i) }
                }
                if (dentro && muestra && !estado.doble) lista.getOrNull(sel).let { r ->
                    // Los formatos que no están puestos, en dibujo: son capturas con una biblioteca inventada.
                    if (pagina == Vista.Lista("formatos") && r != null && r.id != Paginas.MAS && r.valor != "Puesto") AsyncImage("file:///android_asset/formatos/${com.bisel.nucleo.Buscar.llano(r.id)}.webp", null, Modifier.fillMaxWidth(.82f).aspectRatio(960f / 540f).redondo(8).border(1.dp, c.ln, esquina(8)), contentScale = ContentScale.Crop)
                    else Muestra(estado, sistema, Paginas.muestrario(estado, pagina).vista, Modifier.fillMaxWidth(.82f), (pagina as? Vista.Lista)?.id == "movimiento")
                }
            }
            if (!uno || dentro) Column(Modifier.weight(1f).fillMaxHeight().alpha(if (dentro) 1f else .5f)) {
                Row(Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 12.dp), Arrangement.spacedBy(20.dp), Alignment.Bottom) {
                    Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
                        Migas(if (dentro) estado.camino(v) else listOf("Ajustes", Paginas.rotulo(estado, pagina).first))
                        Titular(Paginas.rotulo(estado, pagina).first, 27f, lineas = 1)
                    }
                }
                (pagina as? Vista.Lista)?.takeIf { it.id == "color" }?.let { Paleta(estado, it.dato) }
                (pagina as? Vista.Lista)?.takeIf { it.id == "widgetPs5" }?.let { RetratoWidget(estado, it.dato, Modifier.padding(bottom = 12.dp).height(170.dp)) }
                if (pagina == Estado.TEMAS) RejillaTemas(lista, sel, Modifier.weight(1f).fillMaxWidth()) { i -> if (dentro) estado.tocar(Estado.Z_RENGLONES, i) else estado.tocar(Estado.Z_RENGLONES, abierto) }
                else if (lista.isNotEmpty()) Lista(lista, sel, Modifier.weight(1f).fillMaxWidth().let { if (dentro && v == estado.vista) it.cede(estado.golpe) else it }, alCambiar = if (dentro) estado::tocarValor else null) { i -> if (dentro) estado.tocar(Estado.Z_RENGLONES, i) else estado.aceptar() }
            }
        }
        val r = if (dentro) lista.getOrNull(sel) else hermanos.getOrNull(abierto)
        Explica(r?.explicacion.orEmpty().ifEmpty { if (dentro) Paginas.rotulo(estado, pagina).second else "" }, Modifier.fillMaxWidth().height(50.dp).padding(start = if (uno) 4.dp else 306.dp))
    }
}

/** Los temas, cada uno con su fondo, su nombre en su letra y su color. */
@Composable
private fun RejillaTemas(lista: List<com.bisel.launcher.Renglon>, elegido: Int, modifier: Modifier, alTocar: (Int) -> Unit) {
    val c = LocalColores.current
    val a = LocalEstilo.current
    val filas = lista.indices.chunked(3)
    val s = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(elegido) { if (elegido >= 0) s.animateScrollToItem((elegido / 3 - 1).coerceAtLeast(0)) }
    androidx.compose.foundation.lazy.LazyColumn(modifier, s, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items(filas.size) { f ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
                filas[f].forEach { i ->
                    val r = lista[i]
                    val l = com.bisel.launcher.Lamina.entries.getOrNull(i - 1)
                    val tinta = if (l?.oscuro ?: a.oscuro) Color.White else Color(0xFF16181C)
                    Box(Modifier.weight(1f).aspectRatio(1.62f).marco(i == elegido, 14).redondo(10).background(c.s1).toque(r.titulo, i == elegido) { alTocar(i) }) {
                        if (l != null) AsyncImage(l.archivo(true), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(.42f to Color.Transparent, 1f to (if (l?.oscuro ?: a.oscuro) Color.Black else Color.White).copy(alpha = if (l == null) 0f else .86f))))
                        if (r.valor.isNotEmpty()) Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(24.dp).background(c.ac, androidx.compose.foundation.shape.CircleShape), Alignment.Center) { Signo(com.bisel.launcher.Icono.CHECK, 15.dp, c.bg) }
                        Row(Modifier.align(Alignment.BottomStart).padding(horizontal = 11.dp, vertical = 9.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                            if (l != null) Box(Modifier.size(11.dp).background(Color(0xFF000000 or l.color.toLong()), androidx.compose.foundation.shape.CircleShape))
                            CompositionLocalProvider(LocalEstilo provides if (l != null) a.copy(tipografia = l.letra) else a) { Texto(r.titulo, 15f, color = tinta, peso = 700, lineas = 1) }
                        }
                    }
                }
                repeat(3 - filas[f].size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** El widget de un juego de PS5, con la parte que se va a pulsar señalada. */
@Composable
private fun RetratoWidget(estado: Estado, id: String, modifier: Modifier) {
    val c = LocalColores.current
    val g = estado.ajustes.juegosPs5.firstOrNull { "ps5:${it.widget}" == id } ?: return
    val foto = com.bisel.launcher.Widgets.fotos[g.widget]
    val l = estado.widgets.toques[g.widget].orEmpty()
    val t = l.getOrNull(if (g.toque in l.indices) g.toque else estado.widgets.laDeJugar(l))
    if (foto == null) return Box(modifier.fillMaxWidth().background(c.s1, esquina(12)), Alignment.Center) { Texto("PXPlay aún no lo ha dibujado", 16f, color = c.mu) }
    val medida = remember(foto) { android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { android.graphics.BitmapFactory.decodeFile(foto.path, it) } }
    val w = medida.outWidth.coerceAtLeast(1).toFloat()
    val h = medida.outHeight.coerceAtLeast(1).toFloat()
    Box(modifier.aspectRatio(w / h, true).background(c.s1, esquina(12)).drawWithContent {
        drawContent()
        if (t != null) {
            val p = 1.5.dp.toPx()
            drawRoundRect(c.ac, Offset(t.marco.left / w * size.width + p, t.marco.top / h * size.height + p), Size(t.marco.width() / w * size.width - p * 2, t.marco.height() / h * size.height - p * 2), CornerRadius(8.dp.toPx()), Stroke(3.dp.toPx()))
        }
    }) { coil.compose.AsyncImage(foto, null, Modifier.fillMaxSize().redondo(12), contentScale = ContentScale.FillBounds) }
}

/** Lo que queda entre la barra de secciones y la ayuda de botones. */
@Composable
private fun Centro(estado: Estado, sistema: Sistema, v: Vista, conFondo: Boolean) {
    val c = LocalColores.current
    val d = destacado(estado, v)
    val tema = if (v.deAparatos) Tema.ESCAPARATE else LocalEstilo.current.tema
    when {
        v is Vista.Leer || v is Vista.Navegar || v is Vista.Info -> Contenido(estado, sistema, Modifier.fillMaxSize(), v)
        v is Vista.Ficha -> Box(if (v == estado.vista) Modifier.fillMaxSize().cede(estado.golpe) else Modifier.fillMaxSize()) { FichaUna(estado, v, d) }
        v == Estado.VISTA_JUEGO && estado.quedado != null -> PaginaDelAbierto(estado, v, Modifier.fillMaxSize())
        estado.enDosPaneles(v) -> DosPaneles(estado, sistema, v)
        // Sobre el arte del juego propuesto, la lista lleva su propia placa.
        v == Estado.PONME -> Row(Modifier.fillMaxSize().padding(bottom = 8.dp), Arrangement.spacedBy(44.dp)) {
            Rotulo(d, Modifier.weight(1f).fillMaxHeight(), 46f, d.resumen)
            Contenido(estado, sistema, Modifier.width(400.dp).height(330.dp).align(Alignment.Bottom).background(c.bg.copy(alpha = .82f), esquina(16)).padding(10.dp), v)
        }
        v == Vista.Apps -> Contenido(estado, sistema, Modifier.fillMaxSize().padding(top = 4.dp), v)
        v == Vista.MiTiempo -> Contenido(estado, sistema, Modifier.fillMaxSize(), v)
        v is Vista.Imagenes -> Row(Modifier.fillMaxSize(), Arrangement.spacedBy(40.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight(), Arrangement.spacedBy(14.dp)) {
                Prevista(estado, v, Modifier.weight(1f).fillMaxWidth())
                Rotulo(d, Modifier.fillMaxWidth().padding(bottom = 4.dp), if (d.titulo.length > 22) 27f else 30f)
            }
            Contenido(estado, sistema, Modifier.width(560.dp).fillMaxHeight(), v)
        }
        v is Vista.Logros -> Row(Modifier.fillMaxSize(), Arrangement.spacedBy(50.dp)) {
            Rotulo(d, Modifier.weight(1f).fillMaxHeight(), 38f)
            Contenido(estado, sistema, Modifier.width(540.dp).fillMaxHeight(), v)
        }
        v == Vista.Buscar -> Contenido(estado, sistema, Modifier.fillMaxSize(), v)
        v != Vista.Inicio && v !is Vista.Carpeta && !v.deAparatos -> {
            val muestra = muestra(estado, v)
            val lado = if (muestra != null) 380.dp else if (v == Vista.Escribir) 270.dp else 300.dp
            Row(Modifier.fillMaxSize(), Arrangement.spacedBy(44.dp)) {
                Column(Modifier.width(lado).fillMaxHeight()) {
                    if (muestra != null) Muestra(estado, sistema, muestra, Modifier.fillMaxWidth().padding(top = 4.dp), (v as? Vista.Lista)?.id == "movimiento")
                    else if (v is Vista.Asistente) Simbolo(Modifier.padding(top = 8.dp).size(120.dp))
                    else if (v == Vista.Escribir) DesdeElMovil(estado.movil, 164.dp)
                    else if (v == Estado.APROBAR) ParaAprobar(estado.servidorRomm.emparejando, 196.dp)
                    else if (v == Estado.GUIA_IGDB) QrDelPaso(estado, v, 196.dp)
                    else if (v is Vista.Lista && v != Estado.PONME) DeQuien(estado, sistema, v, Modifier.padding(top = 4.dp).height(214.dp).fillMaxWidth())
                    Rotulo(d, Modifier.weight(1f).fillMaxWidth(), if (muestra != null) 34f else if (v is Vista.Asistente) 46f else if (v == Vista.Escribir) 32f else 40f)
                }
                Contenido(estado, sistema, Modifier.weight(1f).fillMaxHeight(), v)
            }
        }
        estado.zonas(v).none { it.total > 0 } -> Contenido(estado, sistema, Modifier.fillMaxSize(), v)
        v == Vista.Inicio && (estado.inicioEspecial == "Carrusel" || estado.inicioEspecial == "Inmersivo") -> GaleriaUna(estado)
        v == Vista.Inicio && estado.inicioEspecial == "Estantería" -> Estanteria(estado, d.titulo, d.sobre)
        v == Vista.Inicio && estado.inicioEspecial == "Índice" -> Indice(estado)
        v == Vista.Inicio && estado.inicioEspecial == "Signature" -> Column(Modifier.fillMaxSize()) {
            val accion = com.bisel.launcher.Botones.de(estado, v)[com.bisel.launcher.Boton.A]
            val logos = estado.ajustes.opcionesUna.logosSignature
            BoxWithConstraints(Modifier.weight(1.35f).fillMaxWidth()) {
                val limiteLogo = maxHeight * .52f
                val compacta = maxHeight < 218.dp || LocalEstilo.current.letra > 125
                val margen = if (compacta) 5.dp else 11.dp
                val largo = d.titulo.length
                val tam = when {
                    compacta -> if (largo > 25) 29f else 36f
                    largo <= 15 -> 56f
                    largo <= 34 -> 43f
                    else -> 34f
                }
                // Con una consola elegida, su logo ya es lo que está en grande.
                if (!d.esCategoria) {
                    val plataforma = d.consola ?: d.juego?.let { Consolas.porId(it.consola) }
                    val nombre = plataforma?.nombre ?: d.sobre
                    if (nombre.isNotBlank()) MarcaDeConsola(
                        plataforma, nombre, estado.ajustes.opcionesUna.consola("Signature")!!, logos.consolaTamano, minOf(maxWidth * .19f, 210.dp), minOf(maxHeight * .3f, 58.dp), if (compacta) 16f else 19f,
                        // En claro, el logo de la consola suele ser negro, y el arte que tiene detrás puede ser de cualquier color.
                        Modifier.align(Alignment.TopEnd).padding(top = margen, end = if (LocalEstilo.current.oscuro) 5.dp else 0.dp)
                            .then(if (LocalEstilo.current.oscuro) Modifier else Modifier.background(c.bg.copy(alpha = .88f), esquina(14)).padding(horizontal = 13.dp, vertical = 8.dp))
                    )
                }
                Column(Modifier.fillMaxHeight().fillMaxWidth(.59f).padding(start = 5.dp), verticalArrangement = Arrangement.Center) {
                    if (d.esCategoria) {
                        val consola = d.consola.takeIf { estado.ajustes.logos }
                        if (consola != null) {
                            val escala = estado.ajustes.consolaLogo.coerceIn(50, 200) / 100f
                            val altoLogo = minOf(limiteLogo, (if (compacta) 72.dp else 108.dp) * escala)
                            DibujoConsola(
                                consola, Arte.LOGO,
                                Modifier.weight(1f, false).width(340.dp * escala).height(altoLogo),
                                contentScale = androidx.compose.ui.layout.ContentScale.Inside
                            ) {
                                // El nombre ocupa el sitio del logo, que es más estrecho que el del título.
                                Titular(d.titulo, (if (largo > 9) minOf(tam, 42f * minOf(1f, 100f / LocalEstilo.current.titulares)) else tam) * minOf(1f, escala), Modifier.align(Alignment.BottomStart), lineas = 2)
                            }
                        } else Titular(d.titulo, tam, Modifier.weight(1f, false), lineas = 2)
                    } else {
                        LogoOTitulo(d.juego, logos, 380.dp, minOf(limiteLogo, if (compacta) 72.dp else 118.dp), (this@BoxWithConstraints.maxHeight - (if (compacta) 84f else 112f * LocalEstilo.current.letra / 100f).dp).coerceAtLeast(40.dp), Modifier.weight(1f, false)) { m -> Titular(d.titulo, tam, m, lineas = if (compacta) 1 else 2) }
                    }
                    val datos = d.detalle.ifBlank { d.pie }
                    if (estado.ajustes.logoDatos && datos.isNotBlank()) Texto(datos, if (compacta) 15f else 17f, Modifier.padding(top = margen), peso = 500, lineas = 1)
                    if (estado.ajustes.opcionesUna.boton && accion != null && accion.texto.isNotBlank()) {
                        Spacer(Modifier.height(margen * 1.65f))
                        Row(Modifier.redondo(28).background(c.ac).toque(accion.texto) {
                            if (estado.vista == v) estado.pulsar(com.bisel.launcher.Boton.A)
                        }.padding(horizontal = if (compacta) 16.dp else 22.dp, vertical = if (compacta) 6.dp else 10.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.size(if (compacta) 20.dp else 24.dp).redondo(16).background(c.on), Alignment.Center) {
                                Texto("A", 14f, color = c.ac, peso = 750, alto = 1f, lineas = 1)
                            }
                            Texto(accion.texto, if (compacta) 17f else 20f, color = c.on, peso = 700, alto = 1.15f, lineas = 1)
                        }
                    }
                }
            }
            Contenido(estado, sistema, Modifier.weight(estado.ajustes.opcionesUna.fila / 100f).fillMaxWidth(), v)
        }
        v is Vista.Carpeta && estado.enGrande(v.categoria) -> Column(Modifier.fillMaxSize()) {
            // Las carátulas se llevan el sitio: el título, en una línea.
            Row(Modifier.fillMaxWidth().height(46.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                Row(Modifier.weight(1f), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                    Titular(d.titulo, 28f, Modifier.weight(1f, false), lineas = 1)
                    if (LocalGrande.current) Texto(d.detalle, 16f, Modifier.padding(top = 5.dp), c.mu, peso = 550, lineas = 1)
                }
                Texto(Consolas.porId(v.categoria)?.nombre ?: estado.todas.firstOrNull { it.id == v.categoria }?.nombre ?: "", 16f, Modifier.padding(top = 5.dp), c.mu, peso = 600, lineas = 1)
            }
            Contenido(estado, sistema, Modifier.weight(1f).fillMaxWidth(), v)
        }
        tema == Tema.ESCAPARATE -> Column(Modifier.fillMaxSize()) {
            // El rótulo tiene un sitio fijo: al pasar de un juego a otro no sube ni baja nada.
            val abajo = datosAbajo(estado, v)
            Rotulo(d, Modifier.llega(0, 6, 18.dp).asoma(d.titulo).fillMaxHeight(if (estado.enCintas && v !is Vista.Carpeta) .34f else .32f).fillMaxWidth(.65f), if (abajo) 48f else 40f, altoLogo = if (abajo) 104.dp else 62.dp, fijo = true, datos = if (abajo) emptyList() else resumen(estado, d), conDatos = !abajo)
            Contenido(estado, sistema, Modifier.weight(1f).fillMaxWidth(), v)
        }
        tema == Tema.PANORAMICO -> Column(Modifier.fillMaxSize(), Arrangement.spacedBy(12.dp)) {
            val sitio = estado.ajustes.logoSitio.takeIf { it != Sitio.TEMA }?.let { sitioDe(estado.ajustes, d) }
            if (sitio != null) Box(Modifier.fillMaxWidth().fillMaxHeight(.35f).redondo(14).background(c.s1)) { ArteConTitulo(d, sitio, 34f, 420.dp, 74.dp, 16.dp) }
            else Row(Modifier.fillMaxWidth().fillMaxHeight(.35f), Arrangement.spacedBy(18.dp)) {
                Rotulo(d, Modifier.fillMaxWidth(.39f).fillMaxHeight(), 34f, altoLogo = 74.dp)
                Box(Modifier.weight(1f).fillMaxHeight().redondo(14).background(c.s1)) { ArteGrande(d) }
            }
            Contenido(estado, sistema, Modifier.weight(1f).fillMaxWidth(), v)
        }
        else -> Row(Modifier.fillMaxSize(), Arrangement.spacedBy(20.dp)) {
            when (tema) {
                Tema.CARTEL -> Box(Modifier.weight(.46f).fillMaxHeight().redondo(16).background(c.s1)) { ArteConTitulo(d, sitioDe(estado.ajustes, d) ?: Sitio.CENTRO, 40f, 360.dp, 104.dp, 22.dp) }
                Tema.TIPOGRAFICO -> Column(Modifier.weight(1f).fillMaxHeight().padding(bottom = 6.dp), Arrangement.spacedBy(14.dp, Alignment.Bottom)) {
                    val enorme = if (d.esCategoria) d.corto else d.titulo
                    val tam = when { enorme.length <= 3 -> 210f; enorme.length <= 6 -> 128f; enorme.length <= 10 -> 88f; enorme.length <= 24 -> 68f; else -> 48f } * LocalEstilo.current.titulares.coerceAtMost(110) / 100f
                    Texto(enorme, tam, Modifier.offset(x = (-tam * .03f).dp), c.ac, peso = 750, alto = .9f, juntar = -.05f, lineas = 4)
                    Texto(if (d.esCategoria) d.titulo else d.sobre, 19f, peso = 700, lineas = 1)
                    Texto(d.detalle, 17f, lineas = 1)
                }
                else -> Column(Modifier.weight(.30f).fillMaxHeight()) {
                    val j = d.juego?.takeIf { d.cuadro.consola == null && !d.esCategoria }
                    d.cuadro.consola?.let { ConsolaGrande(it, Modifier.fillMaxWidth().fillMaxHeight(.56f)) }
                    // La carátula se queda con lo que deja el rótulo, que siempre mide lo mismo: al pasar de un juego a otro no cambia de tamaño.
                    if (j != null) BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(top = 4.dp, bottom = 14.dp), Alignment.BottomStart) {
                        ImagenJuego(j, Arte.PORTADA, Modifier.heightIn(max = maxHeight * (estado.ajustes.caratulaTamano / 100f)).aspectRatio(Caratulas.proporcion(estado.ajustes.copy(imagenJuegos = Arte.PORTADA, forma = com.bisel.launcher.Forma.CONSOLA), j.consola), true).redondo(12), d.otros) { PortadaEscrita(j, corto(j)) }
                    }
                    Rotulo(d, (if (j != null) Modifier.height(158.dp) else Modifier.weight(1f)).fillMaxWidth(), if (j != null) 30f else 38f, altoLogo = if (j != null) 72.dp else 110.dp)
                }
            }
            Contenido(estado, sistema, Modifier.weight(if (tema == Tema.VITRINA) .70f else .54f).fillMaxHeight(), v)
        }
    }
}

/** De quién son las opciones: la carátula del juego, la foto de la consola o el icono de la app. */
@Composable
private fun DeQuien(estado: Estado, sistema: Sistema, v: Vista.Lista, modifier: Modifier) {
    val j = estado.juegoDe(v)
    val app = if (v.id == "laapp") estado.app(v.dato) else null
    Box(modifier, Alignment.TopStart) {
        if (j != null) ImagenJuego(j, Arte.PORTADA, Modifier.fillMaxHeight().aspectRatio(Caratulas.proporcion(estado.ajustes.copy(imagenJuegos = Arte.PORTADA), j.consola).coerceAtMost(1.35f), true).redondo(10)) { PortadaEscrita(j, corto(j)) }
        else if (v.id == "consola") Consolas.porId(v.dato)?.let { DibujoConsola(it, Arte.PORTADA, Modifier.fillMaxHeight().width(280.dp), foto = true) }
        else if (app != null) IconoApp(sistema, app, Modifier.size(112.dp))
    }
}

/** Lo que crece la letra por encima de lo normal: con ella tienen que crecer los huecos de alto fijo. */
@Composable
private fun aireDeLetra(): Float = (LocalEstilo.current.letra - 100).coerceAtLeast(0) / 100f

/** En PC, Streaming y PS5, con el menú arriba, los datos del juego se leen en la otra pantalla: arriba no se repiten. */
private fun datosAbajo(e: Estado, v: Vista): Boolean = v.deAparatos && e.doble && !e.repartida && e.juegoDestacado(v) != null && e.ajustes.abajo.datos.any { it != DatoFicha.DESCRIPCION }

/** [fijo]: cada línea tiene su hueco aunque falte, para que el título no cambie de altura al moverse. */
@Composable
private fun Rotulo(d: Destacado, modifier: Modifier, tam: Float, resumen: String = "", altoLogo: Dp = 110.dp, fijo: Boolean = false, datos: List<DatoSuelto> = emptyList(), conDatos: Boolean = true) {
    val c = LocalColores.current
    if (fijo) return Column(modifier) {
        val aire = aireDeLetra()
        Texto(if (d.esCategoria) " " else d.sobre, 16f, Modifier.height(24.dp + 14.dp * aire), c.mu, peso = 600, lineas = 1)
        Box(Modifier.height(altoLogo).fillMaxWidth(), Alignment.CenterStart) { Titulo(d, if (d.titulo.length > 24) tam * .72f else tam, 2, 320.dp, altoLogo - 6.dp, tope = 1.1f) }
        if (datos.isNotEmpty()) Row(Modifier.padding(top = 8.dp).height(46.dp + 22.dp * aire), Arrangement.spacedBy(26.dp)) { datos.take(4).forEach { UnDato(it) } }
        else if (conDatos) Texto(listOf(d.detalle, d.pie).filter { it.isNotEmpty() }.joinToString("  ·  "), 16f, Modifier.padding(top = 9.dp).height(24.dp + 14.dp * aire), c.fg.copy(alpha = .86f), lineas = 1)
    }
    BoxWithConstraints(modifier) {
        val ancho = if (constraints.hasBoundedWidth) minOf(maxWidth, 430.dp) else 430.dp
        Column(if (constraints.hasFixedHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.Bottom)) {
            if (d.sobre.isNotEmpty() && !d.esCategoria) Texto(d.sobre, 15f, color = c.mu, peso = 600, lineas = 1)
            // La palabra más larga tiene que caber entera en su línea.
            val larga = com.bisel.nucleo.Textos.de(d.titulo).split(' ').maxOfOrNull { it.length } ?: 1
            Titulo(d, minOf(if (d.titulo.length > 24) tam * .75f else tam, ancho.value / (larga.coerceAtLeast(1) * .64f)), ancho = ancho, alto = altoLogo)
            if (d.detalle.isNotEmpty()) Texto(d.detalle, 16f, Modifier.heightIn(min = 0.dp), alto = 1.4f, lineas = 7)
            if (d.pie.isNotEmpty()) Texto(d.pie, 15f, color = c.mu, alto = 1.4f, lineas = 4)
            if (resumen.isNotEmpty()) Texto(resumen, 15f, Modifier.padding(top = 4.dp), alto = 1.45f, lineas = 5)
        }
    }
}
