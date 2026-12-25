package com.bisel.launcher.ui

import android.content.Context
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.bisel.launcher.Caratulas
import com.bisel.launcher.Estado
import com.bisel.launcher.Fondo
import com.bisel.launcher.Imagen
import com.bisel.launcher.Paginas
import com.bisel.launcher.Sistema
import com.bisel.launcher.Tema
import com.bisel.launcher.Vista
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

fun tiempo(estado: Estado, juego: Juego): String = estado.ajustes.historial[juego.id]?.let { duracion(it.minutos) } ?: ""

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
    return "Jugado $cuando, ${duracion(r.minutos)}"
}

/** "2004, Rockstar North, Acción" con lo que se sepa. */
private fun credito(d: Datos?): String = listOfNotNull(d?.ano?.toString(), d?.empresa, d?.generos?.firstOrNull()).joinToString(", ")

/** Lo que enseña la parte de arriba: un juego, una consola o el nombre de la sección. */
private class Destacado(
    val titulo: String, val sobre: String = "", val corto: String = "", val detalle: String = "", val pie: String = "", val juego: Juego? = null, val esCategoria: Boolean = false,
    val otros: List<Juego> = emptyList(), val resumen: String = ""
)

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
        return Destacado(k.nombre, "Consola", k.corto, cuantos(k.juegos.size), ultimo, j, true, k.juegos)
    }
    if (v is Vista.Logros) e.biblioteca.progreso[v.juego]?.let { p ->
        val l = p.logros.getOrNull(e.seleccion(Estado.Z_LOGROS))
        val base = "${p.conseguidos} de ${p.logros.size}, ${p.puntos} de ${p.puntosTotales} puntos"
        return Destacado(l?.titulo ?: p.titulo, e.porId[v.juego]?.titulo ?: "", "", l?.descripcion ?: base, if (l != null) base else "", e.porId[v.juego])
    }
    if (v is Vista.Lista || v is Vista.Asistente) {
        val (titulo, texto) = Paginas.rotulo(e, v)
        val r = e.renglones.getOrNull(e.seleccion(Estado.Z_RENGLONES))
        val sobre = (v as? Vista.Asistente)?.let { "Paso ${it.paso + 1} de ${Paginas.pasos(e).size}" } ?: ""
        val propio = r?.explicacion.orEmpty()
        return Destacado(titulo, sobre, "", if (v is Vista.Asistente) texto else propio.ifEmpty { texto }, if (v is Vista.Asistente) propio else "")
    }
    e.juegoDestacado(v)?.let { return de(it) }
    return when (v) {
        Vista.Pc -> Destacado(e.appsPc.getOrNull(e.seleccion(Estado.Z_APPS))?.nombre ?: "PC y PS5")
        Vista.Apps -> Destacado(e.apps.getOrNull(e.seleccion(Estado.Z_APPS))?.nombre ?: "Apps")
        Vista.Buscar -> Destacado("Buscar", detalle = if (e.texto.isBlank()) "En todos tus juegos, también los de RomM." else cuantos(e.encontrados.size, "resultado"))
        Vista.Escribir -> Destacado(e.escritura?.titulo ?: "", detalle = e.escritura?.explicacion ?: "")
        else -> Destacado("Bisel", detalle = if (e.buscando) "Buscando juegos" else "")
    }
}

/** Páginas en las que tiene sentido enseñar una muestra de cómo queda. */
private fun muestra(e: Estado): Vista? = when (val v = e.vista) {
    is Vista.Lista -> when (v.id) { "aspecto", "rejillas", "categorias", "pestanas" -> Vista.Inicio; "consola" -> Vista.Carpeta(v.dato); else -> null }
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
    BoxWithConstraints(Modifier.fillMaxSize().background(c.bg)) {
        val ancha = constraints.maxWidth.toFloat() / constraints.maxHeight.coerceAtLeast(1) > 1.45f
        CompositionLocalProvider(
            LocalDensity provides Density(constraints.maxWidth / if (ancha) 960f else 620f, ajustes.letra / 100f),
            LocalColores provides c, LocalAjustes provides ajustes, LocalDatos provides estado::datos
        ) {
            val sesion = estado.sesion
            when {
                estado.video -> Video(estado, principal)
                sesion != null && estado.doble && sesion.pantalla != pantalla -> Jugando(estado)
                !estado.doble -> if (principal) Una(estado, sistema, estado.vista)
                principal != ajustes.intercambiar -> Arriba(estado, sistema, estado.vista)
                else -> Abajo(estado, sistema, ancha, estado.vista)
            }
            // Con dos pantallas, el aviso sale donde están las listas; si se está jugando, en la que queda libre.
            val aqui = if (!estado.doble) principal else if (sesion != null) sesion.pantalla != pantalla else principal == ajustes.intercambiar
            if (!estado.video && aqui) Aviso(estado)
        }
    }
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
    if (LocalAjustes.current.fondo != Fondo.VELADO || d.juego == null) return
    ImagenJuego(d.juego, Imagen.FONDO, Modifier.fillMaxSize().alpha(if (LocalAjustes.current.oscuro) .42f else .22f).blur(70.dp), d.otros)
}

@Composable
private fun Abajo(estado: Estado, sistema: Sistema, ancha: Boolean, v: Vista) {
    Box(Modifier.fillMaxSize()) {
        Velo(destacado(estado, v))
        Column(Modifier.fillMaxSize().padding(horizontal = if (ancha) 40.dp else 14.dp)) {
            Secciones(estado, Modifier.fillMaxWidth().height(56.dp), v)
            Contenido(estado, sistema, Modifier.weight(1f).fillMaxWidth(), v)
            Pistas(estado, Modifier.height(46.dp).padding(start = 4.dp), v)
        }
    }
}

@Composable
private fun Arte(d: Destacado, modifier: Modifier = Modifier.fillMaxSize()) {
    if (d.juego != null) ImagenJuego(d.juego, Imagen.FONDO, modifier, d.otros) else Box(modifier)
}

@Composable
private fun Arriba(estado: Estado, sistema: Sistema, v: Vista) {
    val c = LocalColores.current
    val d = destacado(estado, v)
    val muestra = if (v == estado.vista) muestra(estado) else null
    Box(Modifier.fillMaxSize()) {
        if (d.juego == null || v is Vista.Corregir) {
            val opcion = (v as? Vista.Corregir)?.let { estado.opciones?.getOrNull(estado.seleccion(Estado.Z_OPCIONES)) }
            Row(Modifier.fillMaxSize().padding(40.dp), Arrangement.spacedBy(44.dp), Alignment.Bottom) {
                Column(Modifier.weight(1f), Arrangement.spacedBy(12.dp)) {
                    if (d.sobre.isNotEmpty()) Texto(d.sobre, 16f, color = c.mu, peso = 600)
                    Titular(if (v is Vista.Corregir) opcion?.titulo ?: d.titulo else d.titulo, if (d.titulo.length > 22) 46f else 64f)
                    Texto(if (v is Vista.Corregir) "Elige la carátula" else d.detalle, 18f, Modifier.widthIn(max = 520.dp), alto = 1.4f, lineas = 5)
                    if (d.pie.isNotEmpty() && v !is Vista.Corregir) Texto(d.pie, 16f, Modifier.widthIn(max = 520.dp), c.mu, alto = 1.4f, lineas = 4)
                }
                if (muestra != null) Muestra(estado, sistema, muestra, Modifier.width(300.dp)) else if (v is Vista.Asistente) Simbolo(Modifier.size(300.dp))
                if (opcion != null) AsyncImage(opcion.portada, null, Modifier.height(420.dp).widthIn(max = 420.dp).redondo(14))
            }
            Hora(Modifier.padding(start = 40.dp, top = 30.dp))
            return@Box
        }
        val tema = if (v is Vista.Ficha || v is Vista.Logros || v is Vista.Lista) Tema.ESCAPARATE else estado.ajustes.tema
        if (tema == Tema.VITRINA || tema == Tema.TIPOGRAFICO) Velo(d)
        when (tema) {
            Tema.ESCAPARATE -> {
                Arte(d, Modifier.fillMaxSize().fundido(.32f to Color.Transparent, .72f to Color.Black))
                Column(Modifier.align(Alignment.BottomStart).padding(40.dp).width(470.dp), Arrangement.spacedBy(12.dp)) {
                    if (d.sobre.isNotEmpty()) Texto(d.sobre, 16f, color = c.mu, peso = 600, lineas = 1)
                    Titular(d.titulo, if (d.titulo.length > 26) 46f else 60f)
                    if (d.detalle.isNotEmpty()) Texto(d.detalle, 17f, lineas = 3)
                    if (d.pie.isNotEmpty()) Texto(d.pie, 16f, color = c.mu, lineas = 2)
                    if (v is Vista.Ficha && d.resumen.isNotEmpty()) Texto(d.resumen, 16f, Modifier.padding(top = 6.dp), alto = 1.45f, lineas = 5)
                }
                Hora(Modifier.padding(start = 40.dp, top = 30.dp))
            }
            Tema.VITRINA -> {
                Row(Modifier.align(Alignment.BottomStart).padding(40.dp), Arrangement.spacedBy(44.dp), Alignment.Bottom) {
                    val p = Caratulas.proporcion(estado.ajustes, d.juego.consola)
                    ImagenJuego(d.juego, Imagen.PORTADA, (if (p > .9f) Modifier.width(380.dp) else Modifier.height(400.dp)).aspectRatio(p, matchHeightConstraintsFirst = p <= .9f).redondo(14), d.otros) { PortadaEscrita(d.juego, corto(d.juego)) }
                    Column(Modifier.weight(1f), Arrangement.spacedBy(12.dp)) {
                        if (d.sobre.isNotEmpty()) Texto(d.sobre, 16f, color = c.mu, peso = 600, lineas = 1)
                        Titular(d.titulo, if (d.titulo.length > 26) 42f else 56f, lineas = 4)
                        if (d.detalle.isNotEmpty()) Texto(d.detalle, 17f, lineas = 2)
                        if (d.pie.isNotEmpty()) Texto(d.pie, 16f, color = c.mu, lineas = 2)
                    }
                }
                Hora(Modifier.padding(start = 40.dp, top = 30.dp))
            }
            Tema.CARTEL -> {
                Arte(d)
                Column(Modifier.align(Alignment.BottomStart).widthIn(max = 620.dp).background(c.bg, RoundedCornerShape(topEnd = 16.dp)).padding(start = 40.dp, end = 40.dp, top = 24.dp, bottom = 30.dp), Arrangement.spacedBy(8.dp)) {
                    Titular(d.titulo, if (d.titulo.length > 26) 38f else 52f)
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        Texto(d.detalle, 17f, lineas = 1)
                        if (d.pie.isNotEmpty()) Texto(d.pie, 17f, color = c.mu, lineas = 1)
                    }
                }
                Hora(Modifier.background(c.bg, RoundedCornerShape(bottomEnd = 16.dp)).padding(start = 40.dp, end = 24.dp, top = 18.dp, bottom = 12.dp))
            }
            Tema.PANORAMICO -> Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) { Arte(d) }
                Row(Modifier.fillMaxWidth().height(142.dp).padding(horizontal = 40.dp), Arrangement.spacedBy(40.dp), Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
                        if (!d.esCategoria) Texto(d.sobre, 15f, color = c.mu, peso = 600, lineas = 1)
                        Titular(d.titulo, if (d.titulo.length > 24) 34f else 48f, lineas = 2)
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

/** El inicio en miniatura, con tus juegos y los ajustes que se están tocando. */
@Composable
private fun Muestra(estado: Estado, sistema: Sistema, v: Vista, modifier: Modifier) {
    Column(modifier.clearAndSetSemantics { }.pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } } }, Arrangement.spacedBy(8.dp)) {
        if (!estado.doble) Miniatura(960f) { Una(estado, sistema, v) } else {
            Miniatura(960f) { Arriba(estado, sistema, v) }
            Miniatura(620f) { Abajo(estado, sistema, false, v) }
        }
    }
}

@Composable
private fun Miniatura(lienzo: Float, contenido: @Composable () -> Unit) {
    val c = LocalColores.current
    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(lienzo / 540f).redondo(8).background(c.bg).border(1.dp, c.ln, esquina(8))) {
        CompositionLocalProvider(LocalDensity provides Density(constraints.maxWidth / lienzo, LocalDensity.current.fontScale), content = contenido)
    }
}

/** Todo en una sola pantalla: Odin, o Thor en modo simple. */
@Composable
private fun Una(estado: Estado, sistema: Sistema, v: Vista) {
    val c = LocalColores.current
    val d = destacado(estado, v)
    val enJuegos = v == Vista.Inicio || v is Vista.Carpeta
    val tema = estado.ajustes.tema
    val ficha = v is Vista.Ficha || v is Vista.Logros || v is Vista.Corregir
    val velado = estado.ajustes.fondo == Fondo.VELADO
    Box(Modifier.fillMaxSize()) {
        if (enJuegos && tema != Tema.ESCAPARATE || ficha) Velo(d)
        if (enJuegos && tema == Tema.ESCAPARATE) {
            Arte(d, Modifier.align(Alignment.TopEnd).width(700.dp).height(330.dp).fundido(.55f to Color.Black, 1f to Color.Transparent, vertical = true).fundido((if (estado.ajustes.oscuro) .05f else .3f) to Color.Transparent, (if (estado.ajustes.oscuro) .6f else .72f) to Color.Black))
        }
        if (v is Vista.Ficha) {
            Arte(d, Modifier.width(560.dp).height(430.dp).fundido(.35f to Color.Black, .85f to Color.Transparent, vertical = true).fundido(.5f to Color.Black, .9f to Color.Transparent))
        }
        Column(Modifier.fillMaxSize().padding(horizontal = 40.dp)) {
            // Sobre el arte, la hora y el botón de volver necesitan su propio fondo.
            val fondoBarra = if (velado && !(enJuegos && tema == Tema.ESCAPARATE) && v !is Vista.Ficha) Color.Transparent else c.bg
            Row(Modifier.fillMaxWidth().height(60.dp), verticalAlignment = Alignment.CenterVertically) {
                if (ficha) {
                    Box(Modifier.height(44.dp).background(fondoBarra, RoundedCornerShape(22.dp)).toque("Volver") { estado.volver() }.padding(horizontal = 18.dp), Alignment.Center) { Texto("‹  Volver", 15f, peso = 600) }
                } else {
                    Secciones(estado, v = v)
                }
                Spacer(Modifier.weight(1f))
                Hora(Modifier.background(fondoBarra, RoundedCornerShape(16.dp)).padding(horizontal = 13.dp, vertical = 6.dp))
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    ficha -> Row(Modifier.fillMaxSize(), Arrangement.spacedBy(50.dp)) {
                        Rotulo(d, Modifier.weight(1f).fillMaxHeight(), if (v is Vista.Ficha) 46f else 38f, if (v is Vista.Ficha) d.resumen else "")
                        Contenido(estado, sistema, Modifier.width(if (v is Vista.Ficha) 410.dp else 540.dp).fillMaxHeight(), v)
                    }
                    enJuegos && estado.zonas(v).none { it.total > 0 } -> Contenido(estado, sistema, Modifier.fillMaxSize(), v)
                    !enJuegos -> {
                        val muestra = if (v == estado.vista) muestra(estado) else null
                        val lado = if (muestra != null) 380.dp else if (v == Vista.Buscar || v == Vista.Escribir) 270.dp else 300.dp
                        Row(Modifier.fillMaxSize(), Arrangement.spacedBy(44.dp)) {
                            Column(Modifier.width(lado).fillMaxHeight()) {
                                if (muestra != null) Muestra(estado, sistema, muestra, Modifier.fillMaxWidth().padding(top = 4.dp))
                                else if (v is Vista.Asistente) Simbolo(Modifier.padding(top = 8.dp).size(130.dp))
                                Rotulo(d, Modifier.weight(1f).fillMaxWidth(), if (muestra != null) 34f else if (v is Vista.Asistente) 46f else 40f)
                            }
                            Contenido(estado, sistema, Modifier.weight(1f).fillMaxHeight(), v)
                        }
                    }
                    tema == Tema.ESCAPARATE -> Column(Modifier.fillMaxSize()) {
                        // Con más de una fila, las listas necesitan más sitio que el rótulo.
                        val filas = estado.zonas(v).filter { it.total > 0 }.sumOf { it.filas }
                        Rotulo(d, Modifier.weight(if (filas > 1) .5f else .8f).width(520.dp).padding(bottom = 14.dp), if (filas > 1) 34f else 44f)
                        Contenido(estado, sistema, Modifier.weight(1f).fillMaxWidth(), v)
                    }
                    tema == Tema.PANORAMICO -> Column(Modifier.fillMaxSize(), Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth().height(160.dp), Arrangement.spacedBy(28.dp)) {
                            Rotulo(d, Modifier.width(310.dp).fillMaxHeight(), 34f)
                            Box(Modifier.weight(1f).fillMaxHeight().redondo(14).background(c.s1)) { Arte(d) }
                        }
                        Contenido(estado, sistema, Modifier.weight(1f).fillMaxWidth(), v)
                    }
                    else -> Row(Modifier.fillMaxSize(), Arrangement.spacedBy(38.dp)) {
                        when (tema) {
                            Tema.CARTEL -> Box(Modifier.width(470.dp).fillMaxHeight().redondo(16).background(c.s1)) {
                                Arte(d)
                                Column(Modifier.align(Alignment.BottomStart).widthIn(max = 430.dp).background(c.bg, RoundedCornerShape(topEnd = 16.dp)).padding(end = 28.dp, top = 18.dp, bottom = 6.dp, start = if (velado) 20.dp else 0.dp), Arrangement.spacedBy(6.dp)) {
                                    Titular(d.titulo, if (d.titulo.length > 22) 28f else 38f)
                                    Texto(d.detalle, 15f, color = c.mu, lineas = 1)
                                }
                            }
                            Tema.TIPOGRAFICO -> Column(Modifier.weight(1f).fillMaxHeight().padding(bottom = 6.dp), Arrangement.spacedBy(14.dp, Alignment.Bottom)) {
                                val enorme = if (d.esCategoria) d.corto else d.titulo
                                val tam = when { enorme.length <= 3 -> 210f; enorme.length <= 6 -> 128f; enorme.length <= 10 -> 88f; enorme.length <= 24 -> 68f; else -> 48f }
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
            Pistas(estado, Modifier.height(46.dp), v)
        }
    }
}

@Composable
private fun Rotulo(d: Destacado, modifier: Modifier, tam: Float, resumen: String = "") {
    val c = LocalColores.current
    Column(modifier, Arrangement.spacedBy(8.dp, Alignment.Bottom)) {
        if (d.sobre.isNotEmpty() && !d.esCategoria) Texto(d.sobre, 15f, color = c.mu, peso = 600, lineas = 1)
        Titular(d.titulo, if (d.titulo.length > 24) tam * .75f else tam)
        if (d.detalle.isNotEmpty()) Texto(d.detalle, 16f, Modifier.heightIn(min = 0.dp), alto = 1.4f, lineas = 7)
        if (d.pie.isNotEmpty()) Texto(d.pie, 15f, color = c.mu, alto = 1.4f, lineas = 4)
        if (resumen.isNotEmpty()) Texto(resumen, 14.5f, Modifier.padding(top = 4.dp), alto = 1.45f, lineas = 5)
    }
}
