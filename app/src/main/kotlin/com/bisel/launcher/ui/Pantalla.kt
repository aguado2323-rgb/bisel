package com.bisel.launcher.ui

import android.content.Context
import android.os.BatteryManager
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.bisel.launcher.Caratulas
import com.bisel.launcher.Estado
import com.bisel.launcher.Fondo
import com.bisel.launcher.Paginas
import com.bisel.launcher.Sistema
import com.bisel.launcher.Tema
import com.bisel.launcher.Vista
import com.bisel.nucleo.Arte
import com.bisel.nucleo.Consola
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Datos
import com.bisel.nucleo.Juego
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.delay

private val espanol = Locale("es", "ES")

fun duracion(minutos: Int): String = when {
    minutos < 1 -> "menos de 1 min"
    minutos < 60 -> "$minutos min"
    minutos % 60 == 0 -> "${minutos / 60} h"
    else -> "${minutos / 60} h ${minutos % 60} min"
}

fun tiempo(estado: Estado, juego: Juego): String = estado.ajustes.historial[juego.id]?.let { duracion(it.total) } ?: ""

private fun jugado(estado: Estado, juego: Juego): String {
    if (juego.remoto != null) return "En RomM, sin descargar"
    val r = estado.ajustes.historial[juego.id] ?: return "Sin empezar"
    val dia = Instant.ofEpochMilli(r.ultima).atZone(ZoneId.systemDefault()).toLocalDate()
    val cuando = when (val dias = ChronoUnit.DAYS.between(dia, LocalDate.now())) {
        0L -> "hoy"
        1L -> "ayer"
        in 2..6 -> "el " + dia.dayOfWeek.getDisplayName(TextStyle.FULL, espanol)
        in 7..59 -> "hace " + (dias / 7).let { if (it == 1L) "1 semana" else "$it semanas" }
        else -> "en " + dia.month.getDisplayName(TextStyle.FULL, espanol) + if (dia.year == LocalDate.now().year) "" else " de ${dia.year}"
    }
    return "Jugado $cuando, ${duracion(r.total)}"
}

/** "2004, Rockstar North, Acción" con lo que se sepa. */
private fun credito(d: Datos?): String = listOfNotNull(d?.ano?.toString(), d?.empresa, d?.generos?.firstOrNull()).joinToString(", ")

/** Lo que enseña la parte de arriba: un juego, una consola o el nombre de la sección. */
private class Destacado(
    val titulo: String, val sobre: String = "", val corto: String = "", val detalle: String = "", val pie: String = "", val juego: Juego? = null, val esCategoria: Boolean = false,
    val otros: List<Juego> = emptyList(), val resumen: String = "", val consola: Consola? = null
) {
    val cuadro get() = Cuadro(juego, otros, consola?.takeIf { esCategoria && (Caratulas.elegidaConsola(it.id, Arte.FONDO) != null) })
    /** De quién sería el logo que sustituye al título. */
    val delLogo: Cuadro? get() = if (esCategoria) consola?.let { Cuadro(null, consola = it) } else juego?.let { Cuadro(it) }
}

private fun destacado(e: Estado, v: Vista): Destacado {
    fun de(j: Juego): Destacado {
        val consola = Consolas.porId(j.consola)
        val d = e.datos(j)
        val pie = listOf(credito(d), if (j.discos.size > 1) "${j.discos.size} discos" else "").filter { it.isNotEmpty() }.joinToString(", ")
        return Destacado(j.titulo, consola?.nombre ?: "", consola?.corto ?: "", jugado(e, j), pie, j, resumen = d?.resumen ?: "")
    }
    e.categoriaDestacada(v)?.let { k ->
        val j = e.juegoDestacado(v)
        val ultimo = j?.takeIf { e.ajustes.historial.containsKey(it.id) }?.let { "Último: ${it.titulo}" } ?: ""
        return Destacado(k.nombre, "Consola", k.corto, cuantos(k.juegos.size), ultimo, j, true, k.juegos, consola = Consolas.porId(k.id))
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
    e.juegoDestacado(v)?.let { return de(it) }
    return when (v) {
        Vista.Pc -> Destacado(e.appsPc.getOrNull(e.seleccion(Estado.Z_APPS, v))?.nombre ?: "PC y PS5")
        Vista.Apps -> Destacado(e.soloApps.getOrNull(e.seleccion(Estado.Z_APPS, v))?.nombre ?: "Apps")
        Vista.Buscar -> Destacado("Buscar", detalle = if (e.texto.isBlank()) "En todos tus juegos, también los de RomM." else cuantos(e.encontrados.size, "resultado"))
        Vista.Escribir -> Destacado(e.escritura?.titulo ?: "", detalle = e.escritura?.explicacion ?: "")
        else -> Destacado("Bisel", detalle = if (e.buscando) "Buscando juegos" else "")
    }
}

private fun ayuda(v: Vista.Imagenes) = when (v.arte) {
    Arte.PORTADA -> if (v.deConsola) "La foto o el dibujo de su casilla en el inicio." else "La que se ve en las rejillas."
    Arte.FONDO -> "La imagen ancha que se ve detrás o arriba."
    Arte.LOGO -> "Sustituye al título en grande."
    Arte.ICONO -> if (v.deConsola) "La versión pequeña, en las listas y pestañas." else "Cuadrado. Para las rejillas de iconos."
}

/** Páginas en las que tiene sentido enseñar una muestra de cómo queda. */
private fun muestra(e: Estado, v: Vista): Vista? = when (v) {
    is Vista.Lista -> when (v.id) { "aspecto", "colores", "color", "letra", "movimiento", "fondos", "imagenes", "enpantalla", "rejillas", "categorias", "pestanas" -> Vista.Inicio; "consola" -> Vista.Carpeta(v.dato); else -> null }
    is Vista.Asistente -> if (Paginas.pasos(e).getOrNull(v.paso)?.id == "aspecto") Vista.Inicio else null
    else -> null
}?.takeIf { e.todas.isNotEmpty() }

/**
 * Una pantalla entera. El diseño se dibuja siempre sobre un lienzo de ancho fijo (960 puntos la grande,
 * 620 la pequeña), así que se ve igual sea cual sea la densidad que declare la consola.
 */
@Composable
fun Pantalla(estado: Estado, sistema: Sistema, principal: Boolean, pantalla: Int) {
    val ajustes = estado.ajustes
    val c = colores(ajustes)
    // Con el fondo de Android, la ventana deja ver lo que hay detrás.
    val transparente = ajustes.fondo == Fondo.ANDROID && hayFondo(estado, principal) && !estado.video
    BoxWithConstraints(Modifier.fillMaxSize().background(if (transparente) Color.Transparent else c.bg)) {
        val ancha = constraints.maxWidth.toFloat() / constraints.maxHeight.coerceAtLeast(1) > 1.45f
        CompositionLocalProvider(
            LocalDensity provides Density(constraints.maxWidth / if (ancha) 960f else 620f, ajustes.letra / 100f),
            LocalColores provides c, LocalAjustes provides ajustes, LocalDatos provides estado::datos,
            LocalIcono provides { p -> estado.app(p)?.let(sistema::icono) }, LocalSentido provides (estado.sentido to estado.lateral)
        ) {
            val sesion = estado.sesion
            if (!estado.video) FondoPantalla(estado, principal)
            when {
                estado.video -> Video(estado, principal)
                sesion != null && estado.doble && sesion.pantalla != pantalla -> Jugando(estado)
                !estado.doble -> if (principal) Una(estado, sistema, estado.vista)
                principal != ajustes.intercambiar -> Arriba(estado, sistema, estado.vista)
                else -> Abajo(estado, sistema, ancha, estado.vista)
            }
            // Con dos pantallas, el aviso sale donde están las listas; si se está jugando, en la que queda libre.
            val aqui = if (!estado.doble) principal else if (sesion != null) sesion.pantalla != pantalla else principal == ajustes.intercambiar
            if (!estado.video && aqui) { estado.letra?.let { Letrero(it) }; Aviso(estado) }
        }
    }
}

/** Letra a la que se ha saltado con el stick derecho. */
@Composable
private fun BoxScope.Letrero(letra: String) {
    val c = LocalColores.current
    Box(Modifier.align(Alignment.Center).size(132.dp).background(c.se, esquina(22)), Alignment.Center) { Texto(letra, 84f, color = c.so, peso = 750, alto = 1f) }
}

@Composable
private fun BoxScope.Aviso(estado: Estado) {
    val c = LocalColores.current
    estado.aviso?.let {
        Box(Modifier.align(if (estado.doble) Alignment.BottomCenter else Alignment.TopCenter).padding(vertical = if (estado.doble) 50.dp else 14.dp).widthIn(max = 600.dp).background(c.fg, esquina(12)).padding(horizontal = 18.dp, vertical = 11.dp)) {
            Texto(it, 16f, color = c.on, peso = 600, lineas = 3)
        }
    }
}

@Composable
private fun Hora(modifier: Modifier = Modifier) {
    val a = LocalAjustes.current
    if (!a.reloj && !a.bateria) return
    val contexto = LocalContext.current
    val datos by produceState("" to "") {
        val bateria = contexto.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        while (true) {
            value = LocalTime.now().format(DateTimeFormatter.ofPattern("H:mm")) to "${bateria.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)} %"
            delay(10_000)
        }
    }
    Row(modifier, Arrangement.spacedBy(12.dp)) {
        if (a.reloj) Texto(datos.first, 15f, peso = 600)
        if (a.bateria) Texto(datos.second, 15f, color = LocalColores.current.mu, peso = 500)
    }
}

/** Mientras se juega, en la pantalla que queda libre. */
@Composable
private fun Jugando(estado: Estado) {
    val c = LocalColores.current
    val s = estado.sesion ?: return
    val p = estado.biblioteca.progreso[s.juego.id]
    Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.spacedBy(10.dp, Alignment.Bottom)) {
        val pendiente = p?.logros?.filter { it.conseguido == 0L }?.take(3).orEmpty()
        if (pendiente.isNotEmpty()) {
            Texto("Logros pendientes", 14f, color = c.mu, peso = 600)
            pendiente.forEach { l ->
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    AsyncImage(l.insignia, null, Modifier.size(40.dp).redondo(6).alpha(.6f))
                    Column { Texto(l.titulo, 15f, peso = 650, alto = 1.2f, lineas = 1); Texto(l.descripcion, 13f, color = c.mu, alto = 1.2f, lineas = 2) }
                }
            }
            Spacer(Modifier.weight(1f))
        }
        Texto("Jugando desde las " + Instant.ofEpochMilli(s.inicio).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("H:mm")), 16f, color = c.mu, peso = 600)
        Titular(s.juego.titulo, 44f)
        Box(Modifier.padding(top = 10.dp).height(50.dp).background(c.s1, esquina(12)).toque("Volver al launcher") { estado.volver() }.padding(horizontal = 20.dp), Alignment.Center) {
            Texto("Volver al launcher", 16f, peso = 600)
        }
    }
}

/** El arte del juego elegido, muy difuminado, detrás de todo. */
@Composable
private fun Velo(d: Destacado) {
    val a = LocalAjustes.current
    if (a.fondo != Fondo.VELADO || d.juego == null) return
    ArteVivo(d.cuadro, Modifier.fillMaxSize().alpha((if (a.oscuro) .65f else .34f) * (1f - a.fondoVelo / 100f)).blur(70.dp))
}

@Composable
private fun Abajo(estado: Estado, sistema: Sistema, ancha: Boolean, v: Vista) {
    Box(Modifier.fillMaxSize()) {
        Velo(destacado(estado, v))
        Column(Modifier.fillMaxSize().padding(horizontal = if (ancha) 40.dp else 14.dp)) {
            Secciones(estado, Modifier.fillMaxWidth().height(56.dp), v)
            Cambio(v, Modifier.weight(1f).fillMaxWidth(), clave = ::claveVista) { Contenido(estado, sistema, Modifier.fillMaxSize(), it) }
            Pistas(estado, Modifier.height(46.dp).padding(start = 4.dp), v)
        }
    }
}

/** Dentro del selector de imágenes no se cambia de pantalla al pasar de una clase a otra. */
private fun claveVista(v: Vista): Any = if (v is Vista.Imagenes) "imagenes" + v.id else v

@Composable
private fun ArteGrande(d: Destacado, modifier: Modifier = Modifier.fillMaxSize()) {
    if (d.juego != null || d.cuadro.consola != null) ArteVivo(d.cuadro, modifier) else Box(modifier)
}

/** El título en letra o, si lo hay y se quiere, el logo del juego o de la consola. */
@Composable
private fun Titulo(d: Destacado, tam: Float, lineas: Int = 3, ancho: Dp = 430.dp, alto: Dp = 128.dp, modifier: Modifier = Modifier) {
    val quien = d.delLogo?.takeIf { LocalAjustes.current.logos }
    val logo = quien?.let { logoDe(it) }
    if (logo == null) {
        // Un instante de margen: si hay logo, no se llega a ver el título escrito.
        var espera by remember(quien?.clave) { mutableStateOf(quien != null) }
        LaunchedEffect(quien?.clave) { delay(220); espera = false }
        return Titular(d.titulo, tam, modifier.alpha(if (espera) 0f else 1f), lineas = lineas)
    }
    val s = logo.intrinsicSize
    val forma = if (s.width > 0 && s.height > 0) s.width / s.height else 2f
    val escala = LocalAjustes.current.titulares / 100f
    val w = minOf(ancho.value, alto.value * escala * forma).coerceAtMost(ancho.value * escala.coerceAtMost(1f))
    Image(logo, d.titulo, modifier.width(w.dp).height((w / forma).dp), Alignment.BottomStart, ContentScale.Fit)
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
private fun DesdeElMovil(estado: Estado, lado: Dp) {
    val m = estado.movil ?: return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CodigoQr(m.direccion!!, Modifier.size(lado))
        Texto("O escríbelo en tu móvil: abre la cámara y apunta aquí. Tiene que estar en la misma red.", 14f, Modifier.width(maxOf(lado, 230.dp)), LocalColores.current.mu, alto = 1.35f, lineas = 4)
        Texto(m.direccion!!.removePrefix("http://"), 14f, peso = 600, lineas = 1)
    }
}

@Composable
private fun Arriba(estado: Estado, sistema: Sistema, v: Vista) {
    val tema = estado.ajustes.tema
    Cambio(v, Modifier.fillMaxSize(), clave = { x -> if (x is Vista.Imagenes) claveVista(x) else if (destacado(estado, x).juego == null) x else if (x is Vista.Ficha || x is Vista.Logros || x is Vista.Lista) "ficha" else tema }) { ArribaDe(estado, sistema, it) }
}

@Composable
private fun ArribaDe(estado: Estado, sistema: Sistema, v: Vista) {
    val c = LocalColores.current
    val d = destacado(estado, v)
    val muestra = muestra(estado, v)
    Box(Modifier.fillMaxSize()) {
        if (d.juego == null) {
            Row(Modifier.fillMaxSize().padding(40.dp), Arrangement.spacedBy(44.dp), Alignment.Bottom) {
                Column(Modifier.weight(1f), Arrangement.spacedBy(12.dp)) {
                    if (d.sobre.isNotEmpty()) Texto(d.sobre, 16f, color = c.mu, peso = 600)
                    Titular(d.titulo, if (v is Vista.Imagenes) (if (d.titulo.length > 22) 30f else 42f) else if (d.titulo.length > 22) 46f else 64f)
                    Texto(d.detalle, 18f, Modifier.widthIn(max = 520.dp), alto = 1.4f, lineas = 5)
                    if (d.pie.isNotEmpty()) Texto(d.pie, 16f, Modifier.widthIn(max = 520.dp), c.mu, alto = 1.4f, lineas = 4)
                }
                if (muestra != null) Muestra(estado, sistema, muestra, Modifier.width(300.dp), (v as? Vista.Lista)?.id == "movimiento")
                else if (v is Vista.Asistente) Simbolo(Modifier.size(280.dp))
                else if (v is Vista.Imagenes) Prevista(estado, v, Modifier.width(520.dp).height(400.dp))
                else if (v == Vista.Escribir) DesdeElMovil(estado, 230.dp)
            }
            Hora(Modifier.padding(start = 40.dp, top = 30.dp))
            return@Box
        }
        val tema = if (v is Vista.Ficha || v is Vista.Logros || v is Vista.Lista) Tema.ESCAPARATE else estado.ajustes.tema
        if (tema == Tema.VITRINA || tema == Tema.TIPOGRAFICO) Velo(d)
        when (tema) {
            Tema.ESCAPARATE -> {
                ArteGrande(d, Modifier.fillMaxSize().fundido(.32f to Color.Transparent, .72f to Color.Black))
                Column(Modifier.align(Alignment.BottomStart).padding(40.dp).width(470.dp), Arrangement.spacedBy(12.dp)) {
                    if (d.sobre.isNotEmpty()) Texto(d.sobre, 16f, color = c.mu, peso = 600, lineas = 1)
                    Titulo(d, if (d.titulo.length > 26) 46f else 60f)
                    if (d.detalle.isNotEmpty()) Texto(d.detalle, 17f, lineas = 3)
                    if (d.pie.isNotEmpty()) Texto(d.pie, 16f, color = c.mu, lineas = 2)
                    if (v is Vista.Ficha && d.resumen.isNotEmpty()) Texto(d.resumen, 16f, Modifier.padding(top = 6.dp), alto = 1.45f, lineas = 5)
                }
                Hora(Modifier.padding(start = 40.dp, top = 30.dp))
            }
            Tema.VITRINA -> {
                Row(Modifier.align(Alignment.BottomStart).padding(40.dp), Arrangement.spacedBy(44.dp), Alignment.Bottom) {
                    val p = Caratulas.proporcion(estado.ajustes.copy(imagenJuegos = Arte.PORTADA), d.juego.consola)
                    ImagenJuego(d.juego, Arte.PORTADA, (if (p > .9f) Modifier.width(380.dp) else Modifier.height(400.dp)).aspectRatio(p, matchHeightConstraintsFirst = p <= .9f).redondo(14), d.otros) { PortadaEscrita(d.juego, corto(d.juego)) }
                    Column(Modifier.weight(1f), Arrangement.spacedBy(12.dp)) {
                        if (d.sobre.isNotEmpty()) Texto(d.sobre, 16f, color = c.mu, peso = 600, lineas = 1)
                        Titulo(d, if (d.titulo.length > 26) 42f else 56f, 4)
                        if (d.detalle.isNotEmpty()) Texto(d.detalle, 17f, lineas = 2)
                        if (d.pie.isNotEmpty()) Texto(d.pie, 16f, color = c.mu, lineas = 2)
                    }
                }
                Hora(Modifier.padding(start = 40.dp, top = 30.dp))
            }
            Tema.CARTEL -> {
                ArteGrande(d)
                Column(Modifier.align(Alignment.BottomStart).widthIn(max = 620.dp).background(c.bg, RoundedCornerShape(topEnd = 16.dp)).padding(start = 40.dp, end = 40.dp, top = 24.dp, bottom = 30.dp), Arrangement.spacedBy(8.dp)) {
                    Titulo(d, if (d.titulo.length > 26) 38f else 52f, alto = 96.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        Texto(d.detalle, 17f, lineas = 1)
                        if (d.pie.isNotEmpty()) Texto(d.pie, 17f, color = c.mu, lineas = 1)
                    }
                }
                Hora(Modifier.background(c.bg, RoundedCornerShape(bottomEnd = 16.dp)).padding(start = 40.dp, end = 24.dp, top = 18.dp, bottom = 12.dp))
            }
            Tema.PANORAMICO -> Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) { ArteGrande(d) }
                Row(Modifier.fillMaxWidth().height(142.dp).padding(horizontal = 40.dp), Arrangement.spacedBy(40.dp), Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
                        if (!d.esCategoria) Texto(d.sobre, 15f, color = c.mu, peso = 600, lineas = 1)
                        Titulo(d, if (d.titulo.length > 24) 34f else 48f, 2, alto = 84.dp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Hora()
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
                Hora(Modifier.padding(start = 40.dp, top = 30.dp))
            }
        }
    }
}

/** El símbolo de Bisel: la pantalla grande en contorno y la pequeña llena. */
@Composable
private fun Simbolo(modifier: Modifier) {
    val c = LocalColores.current
    Canvas(modifier) {
        // Mismas medidas que el icono, sobre 52 unidades.
        val u = size.width / 52
        drawRoundRect(c.fg, Offset(3 * u, 3 * u), Size(46 * u, 22 * u), CornerRadius(3.5f * u), Stroke(6 * u))
        drawRoundRect(c.ac, Offset(11 * u, 33 * u), Size(30 * u, 19 * u), CornerRadius(4 * u))
    }
}

/** El inicio en miniatura, con tus juegos y los ajustes que se están tocando. [viva]: repite la transición elegida. */
@Composable
private fun Muestra(estado: Estado, sistema: Sistema, v: Vista, modifier: Modifier, viva: Boolean = false) {
    val a = LocalAjustes.current
    val dentro by produceState(false, viva, a.transicion, a.ritmo) { value = false; while (viva) { delay(1_100L + a.ritmo.milis * 2); value = !value } }
    val esta = if (dentro) estado.carpetas.firstOrNull()?.let { Vista.Carpeta(it.id) } ?: v else v
    CompositionLocalProvider(LocalSentido provides ((if (dentro) 1 else -1) to false)) {
        Column(modifier.clearAndSetSemantics { }.pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } } }, Arrangement.spacedBy(8.dp)) {
            if (!estado.doble) Miniatura(estado, true, 960f) { Una(estado, sistema, esta) } else {
                Miniatura(estado, true, 960f) { Arriba(estado, sistema, esta) }
                Miniatura(estado, false, 620f) { Abajo(estado, sistema, false, esta) }
            }
        }
    }
}

@Composable
private fun Miniatura(estado: Estado, arriba: Boolean, lienzo: Float, contenido: @Composable () -> Unit) {
    val c = LocalColores.current
    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(lienzo / 540f).redondo(8).background(c.bg).border(1.dp, c.ln, esquina(8))) {
        CompositionLocalProvider(LocalDensity provides Density(constraints.maxWidth / lienzo, LocalDensity.current.fontScale)) { FondoPantalla(estado, arriba, true); contenido() }
    }
}

/** Todo en una sola pantalla: Odin, o Thor en modo simple. */
@Composable
private fun Una(estado: Estado, sistema: Sistema, v: Vista) {
    val c = LocalColores.current
    val tema = estado.ajustes.tema
    fun enJuegos(x: Vista) = x == Vista.Inicio || x is Vista.Carpeta
    fun ficha(x: Vista) = x is Vista.Ficha || x is Vista.Logros || x is Vista.Imagenes
    val conFondo = hayFondo(estado, true)
    Box(Modifier.fillMaxSize()) {
        // El arte va aparte del contenido: cambia con un fundido aunque las listas entren de otra forma.
        Cambio(v, Modifier.fillMaxSize(), true, { x -> if (enJuegos(x)) tema else if (x is Vista.Ficha) "ficha" else if (ficha(x)) "velo" else "" }) { x ->
            Box(Modifier.fillMaxSize()) {
                val d = destacado(estado, x)
                if (enJuegos(x) && tema != Tema.ESCAPARATE || ficha(x)) Velo(d)
                if (enJuegos(x) && tema == Tema.ESCAPARATE) {
                    ArteGrande(d, Modifier.align(Alignment.TopEnd).width(700.dp).height(330.dp).fundido(.55f to Color.Black, 1f to Color.Transparent, vertical = true).fundido((if (estado.ajustes.oscuro) .05f else .3f) to Color.Transparent, (if (estado.ajustes.oscuro) .6f else .72f) to Color.Black))
                }
                if (x is Vista.Ficha) {
                    ArteGrande(d, Modifier.width(560.dp).height(430.dp).fundido(.35f to Color.Black, .85f to Color.Transparent, vertical = true).fundido(.5f to Color.Black, .9f to Color.Transparent))
                }
            }
        }
        Column(Modifier.fillMaxSize().padding(horizontal = 40.dp)) {
            // Sobre el arte, la hora y el botón de volver necesitan su propio fondo.
            val fondoBarra = if (conFondo && !(enJuegos(v) && tema == Tema.ESCAPARATE) && v !is Vista.Ficha) Color.Transparent else c.bg
            Row(Modifier.fillMaxWidth().height(60.dp), verticalAlignment = Alignment.CenterVertically) {
                if (ficha(v)) {
                    Box(Modifier.height(44.dp).background(fondoBarra, RoundedCornerShape(22.dp)).toque("Volver") { estado.volver() }.padding(horizontal = 18.dp), Alignment.Center) { Texto("‹  Volver", 15f, peso = 600) }
                } else {
                    Secciones(estado, v = v)
                }
                Spacer(Modifier.weight(1f))
                Hora(Modifier.background(fondoBarra, RoundedCornerShape(16.dp)).padding(horizontal = 13.dp, vertical = 6.dp))
            }
            Cambio(v, Modifier.weight(1f).fillMaxWidth(), clave = ::claveVista) { Centro(estado, sistema, it, conFondo) }
            Pistas(estado, Modifier.height(46.dp), v)
        }
    }
}

/** Lo que queda entre la barra de secciones y la ayuda de botones. */
@Composable
private fun Centro(estado: Estado, sistema: Sistema, v: Vista, conFondo: Boolean) {
    val c = LocalColores.current
    val d = destacado(estado, v)
    val tema = estado.ajustes.tema
    when {
        v is Vista.Imagenes -> Row(Modifier.fillMaxSize(), Arrangement.spacedBy(40.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight(), Arrangement.spacedBy(14.dp)) {
                Prevista(estado, v, Modifier.weight(1f).fillMaxWidth())
                Rotulo(d, Modifier.fillMaxWidth().padding(bottom = 4.dp), if (d.titulo.length > 22) 27f else 30f)
            }
            Contenido(estado, sistema, Modifier.width(560.dp).fillMaxHeight(), v)
        }
        v is Vista.Ficha || v is Vista.Logros -> Row(Modifier.fillMaxSize(), Arrangement.spacedBy(50.dp)) {
            Rotulo(d, Modifier.weight(1f).fillMaxHeight(), if (v is Vista.Ficha) 46f else 38f, if (v is Vista.Ficha) d.resumen else "")
            Contenido(estado, sistema, Modifier.width(if (v is Vista.Ficha) 410.dp else 540.dp).fillMaxHeight(), v)
        }
        v != Vista.Inicio && v !is Vista.Carpeta -> {
            val muestra = muestra(estado, v)
            val lado = if (muestra != null) 380.dp else if (v == Vista.Buscar || v == Vista.Escribir) 270.dp else 300.dp
            Row(Modifier.fillMaxSize(), Arrangement.spacedBy(44.dp)) {
                Column(Modifier.width(lado).fillMaxHeight()) {
                    if (muestra != null) Muestra(estado, sistema, muestra, Modifier.fillMaxWidth().padding(top = 4.dp), (v as? Vista.Lista)?.id == "movimiento")
                    else if (v is Vista.Asistente) Simbolo(Modifier.padding(top = 8.dp).size(120.dp))
                    else if (v == Vista.Escribir) DesdeElMovil(estado, 164.dp)
                    Rotulo(d, Modifier.weight(1f).fillMaxWidth(), if (muestra != null) 34f else if (v is Vista.Asistente) 46f else if (v == Vista.Escribir) 32f else 40f)
                }
                Contenido(estado, sistema, Modifier.weight(1f).fillMaxHeight(), v)
            }
        }
        estado.zonas(v).none { it.total > 0 } -> Contenido(estado, sistema, Modifier.fillMaxSize(), v)
        tema == Tema.ESCAPARATE -> Column(Modifier.fillMaxSize()) {
            // Con más de una fila, las listas necesitan más sitio que el rótulo.
            val filas = estado.zonas(v).filter { it.total > 0 }.sumOf { it.filas }
            Rotulo(d, Modifier.weight(if (filas > 1) .5f else .8f).width(520.dp).padding(bottom = 14.dp), if (filas > 1) 34f else 44f, altoLogo = if (filas > 1) 54.dp else 92.dp)
            Contenido(estado, sistema, Modifier.weight(1f).fillMaxWidth(), v)
        }
        tema == Tema.PANORAMICO -> Column(Modifier.fillMaxSize(), Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth().height(160.dp), Arrangement.spacedBy(28.dp)) {
                Rotulo(d, Modifier.width(310.dp).fillMaxHeight(), 34f, altoLogo = 74.dp)
                Box(Modifier.weight(1f).fillMaxHeight().redondo(14).background(c.s1)) { ArteGrande(d) }
            }
            Contenido(estado, sistema, Modifier.weight(1f).fillMaxWidth(), v)
        }
        else -> Row(Modifier.fillMaxSize(), Arrangement.spacedBy(38.dp)) {
            when (tema) {
                Tema.CARTEL -> Box(Modifier.width(470.dp).fillMaxHeight().redondo(16).background(c.s1)) {
                    ArteGrande(d)
                    Column(Modifier.align(Alignment.BottomStart).widthIn(max = 430.dp).background(c.bg, RoundedCornerShape(topEnd = 16.dp)).padding(end = 28.dp, top = 18.dp, bottom = if (conFondo) 16.dp else 6.dp, start = if (conFondo) 20.dp else 0.dp), Arrangement.spacedBy(6.dp)) {
                        Titulo(d, if (d.titulo.length > 22) 28f else 38f, ancho = 340.dp, alto = 80.dp)
                        Texto(d.detalle, 15f, color = c.mu, lineas = 1)
                    }
                }
                Tema.TIPOGRAFICO -> Column(Modifier.weight(1f).fillMaxHeight().padding(bottom = 6.dp), Arrangement.spacedBy(14.dp, Alignment.Bottom)) {
                    val enorme = if (d.esCategoria) d.corto else d.titulo
                    val tam = when { enorme.length <= 3 -> 210f; enorme.length <= 6 -> 128f; enorme.length <= 10 -> 88f; enorme.length <= 24 -> 68f; else -> 48f } * estado.ajustes.titulares.coerceAtMost(110) / 100f
                    Texto(enorme, tam, Modifier.offset(x = (-tam * .03f).dp), c.ac, peso = 750, alto = .9f, juntar = -.05f, lineas = 4)
                    Texto(if (d.esCategoria) d.titulo else d.sobre, 19f, peso = 700, lineas = 1)
                    Texto(d.detalle, 17f, lineas = 1)
                }
                else -> Rotulo(d, Modifier.width(270.dp).fillMaxHeight(), 38f)
            }
            Contenido(estado, sistema, Modifier.width(if (tema == Tema.VITRINA) 572.dp else 372.dp).fillMaxHeight(), v)
        }
    }
}

@Composable
private fun Rotulo(d: Destacado, modifier: Modifier, tam: Float, resumen: String = "", altoLogo: Dp = 110.dp) {
    val c = LocalColores.current
    BoxWithConstraints(modifier) {
        val ancho = if (constraints.hasBoundedWidth) minOf(maxWidth, 430.dp) else 430.dp
        Column(if (constraints.hasFixedHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.Bottom)) {
            if (d.sobre.isNotEmpty() && !d.esCategoria) Texto(d.sobre, 15f, color = c.mu, peso = 600, lineas = 1)
            Titulo(d, if (d.titulo.length > 24) tam * .75f else tam, ancho = ancho, alto = altoLogo)
            if (d.detalle.isNotEmpty()) Texto(d.detalle, 16f, Modifier.heightIn(min = 0.dp), alto = 1.4f, lineas = 7)
            if (d.pie.isNotEmpty()) Texto(d.pie, 15f, color = c.mu, alto = 1.4f, lineas = 4)
            if (resumen.isNotEmpty()) Texto(resumen, 14.5f, Modifier.padding(top = 4.dp), alto = 1.45f, lineas = 5)
        }
    }
}
