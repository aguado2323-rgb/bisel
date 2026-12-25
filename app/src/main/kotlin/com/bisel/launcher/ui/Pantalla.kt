package com.bisel.launcher.ui

import android.content.Context
import android.os.BatteryManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.bisel.launcher.Estado
import com.bisel.launcher.Imagen
import com.bisel.launcher.Sistema
import com.bisel.launcher.Tema
import com.bisel.launcher.Vista
import com.bisel.nucleo.Consolas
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

/** Lo que enseña la parte de arriba: un juego, una consola o el nombre de la sección. */
private class Destacado(val titulo: String, val sobre: String, val corto: String, val detalle: String, val pie: String, val juego: Juego?, val esCategoria: Boolean)

private fun destacado(e: Estado): Destacado {
    fun de(j: Juego): Destacado {
        val consola = Consolas.porId(j.consola)
        val discos = if (j.discos.size > 1) "${j.discos.size} discos" else ""
        return Destacado(j.titulo, consola?.nombre ?: "", consola?.corto ?: "", jugado(e, j), discos, j, false)
    }
    e.categoriaDestacada?.let { k ->
        val j = e.juegoDestacado
        val ultimo = j?.takeIf { e.ajustes.historial.containsKey(it.id) }?.let { "Último: ${it.titulo}" } ?: ""
        return Destacado(k.nombre, "Consola", k.corto, cuantos(k.juegos.size), ultimo, j, true)
    }
    e.juegoDestacado?.let { return de(it) }
    return when (e.vista) {
        Vista.Pc -> Destacado(e.appsPc.getOrNull(e.seleccion(Estado.Z_APPS))?.nombre ?: "PC y PS5", "PC y PS5", "PC", "", "", null, false)
        Vista.Apps -> Destacado(e.apps.getOrNull(e.seleccion(Estado.Z_APPS))?.nombre ?: "Apps", "Apps", "Apps", "", "", null, false)
        Vista.Opciones -> (e.recientes.firstOrNull() ?: e.juegos.firstOrNull())?.let(::de)
            ?: Destacado(e.ajustes.tema.nombre, "Tema", "Aa", e.ajustes.tema.lema, "", null, false)
        Vista.Categorias -> Destacado("Categorías", "Ajustes", "Aa", "Elige qué consolas se ven en el inicio.", "", null, false)
        Vista.Carpetas -> Destacado("Carpetas de ROMs", "Ajustes", "ROM", "Cada subcarpeta con nombre de consola se convierte en una categoría.", "", null, false)
        else -> Destacado("Bisel", "", "Bisel", if (e.buscando) "Buscando juegos" else "", "", null, false)
    }
}

/**
 * Una pantalla entera. El diseño se dibuja siempre sobre un lienzo de ancho fijo (960 puntos la grande,
 * 620 la pequeña), así que se ve igual sea cual sea la densidad que declare la consola.
 */
@Composable
fun Pantalla(estado: Estado, sistema: Sistema, principal: Boolean, pantalla: Int) {
    val colores = if (estado.ajustes.oscuro) Oled else Claro
    BoxWithConstraints(Modifier.fillMaxSize().background(colores.bg)) {
        val ancha = constraints.maxWidth.toFloat() / constraints.maxHeight.coerceAtLeast(1) > 1.45f
        val lienzo = if (ancha) 960f else 620f
        CompositionLocalProvider(LocalDensity provides Density(constraints.maxWidth / lienzo, 1f), LocalColores provides colores) {
            val sesion = estado.sesion
            when {
                sesion != null && estado.doble && sesion.pantalla != pantalla -> Jugando(estado)
                !estado.doble -> if (principal) Una(estado, sistema)
                principal != estado.ajustes.intercambiar -> Arriba(estado)
                else -> Abajo(estado, sistema, ancha)
            }
            if (principal || !estado.doble) Aviso(estado)
        }
    }
}

@Composable
private fun BoxScope.Aviso(estado: Estado) {
    val c = LocalColores.current
    estado.aviso?.let {
        Box(Modifier.align(Alignment.TopCenter).padding(top = 20.dp).widthIn(max = 600.dp).background(c.fg, RoundedCornerShape(12.dp)).padding(horizontal = 18.dp, vertical = 11.dp)) {
            Texto(it, 16f, color = c.on, peso = 600, lineas = 2)
        }
    }
}

@Composable
private fun Hora(modifier: Modifier = Modifier) {
    val contexto = LocalContext.current
    val datos by produceState("" to "") {
        val bateria = contexto.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        while (true) {
            value = LocalTime.now().format(DateTimeFormatter.ofPattern("H:mm")) to "${bateria.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)} %"
            delay(10_000)
        }
    }
    Row(modifier, Arrangement.spacedBy(12.dp)) {
        Texto(datos.first, 15f, peso = 600)
        Texto(datos.second, 15f, color = LocalColores.current.mu, peso = 500)
    }
}

/** Mientras se juega, en la pantalla que queda libre. */
@Composable
private fun Jugando(estado: Estado) {
    val c = LocalColores.current
    val s = estado.sesion ?: return
    Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.spacedBy(10.dp, Alignment.Bottom)) {
        Texto("Jugando desde las " + Instant.ofEpochMilli(s.inicio).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("H:mm")), 16f, color = c.mu, peso = 600)
        Titular(s.juego.titulo, 44f)
        Box(Modifier.padding(top = 10.dp).height(50.dp).background(c.s1, RoundedCornerShape(12.dp)).toque("Volver al launcher") { estado.volver() }.padding(horizontal = 20.dp), Alignment.Center) {
            Texto("Volver al launcher", 16f, peso = 600)
        }
    }
}

@Composable
private fun Abajo(estado: Estado, sistema: Sistema, ancha: Boolean) {
    Column(Modifier.fillMaxSize().padding(horizontal = if (ancha) 40.dp else 14.dp)) {
        Secciones(estado, Modifier.fillMaxWidth().height(56.dp))
        Contenido(estado, sistema, Modifier.weight(1f).fillMaxWidth())
        Pistas(estado, Modifier.height(46.dp).padding(start = 4.dp))
    }
}

@Composable
private fun BoxScope.Arte(j: Juego?, modifier: Modifier = Modifier.fillMaxSize()) {
    if (j != null) ImagenJuego(j, Imagen.FONDO, modifier) else Box(modifier)
}

@Composable
private fun Arriba(estado: Estado) {
    val c = LocalColores.current
    val d = destacado(estado)
    Box(Modifier.fillMaxSize()) {
        when (if (estado.vista is Vista.Ficha) Tema.ESCAPARATE else estado.ajustes.tema) {
            Tema.ESCAPARATE -> {
                Arte(d.juego, Modifier.fillMaxSize().fundido(.32f to Color.Transparent, .72f to Color.Black))
                Column(Modifier.align(Alignment.BottomStart).padding(40.dp).width(470.dp), Arrangement.spacedBy(12.dp)) {
                    if (d.sobre.isNotEmpty()) Texto(d.sobre, 16f, color = c.mu, peso = 600)
                    Titular(d.titulo, if (d.titulo.length > 26) 46f else 60f)
                    if (d.detalle.isNotEmpty()) Texto(d.detalle, 17f, lineas = 3)
                    if (d.pie.isNotEmpty()) Texto(d.pie, 16f, color = c.mu, lineas = 1)
                }
                Hora(Modifier.padding(start = 40.dp, top = 30.dp))
            }
            Tema.VITRINA -> {
                Row(Modifier.align(Alignment.BottomStart).padding(40.dp), Arrangement.spacedBy(44.dp), Alignment.Bottom) {
                    d.juego?.let { j -> ImagenJuego(j, Imagen.PORTADA, Modifier.size(300.dp, 400.dp).redondo(14.dp)) { PortadaEscrita(j, corto(j)) } }
                    Column(Modifier.weight(1f), Arrangement.spacedBy(12.dp)) {
                        if (d.sobre.isNotEmpty()) Texto(d.sobre, 16f, color = c.mu, peso = 600)
                        Titular(d.titulo, if (d.titulo.length > 26) 42f else 56f, lineas = 4)
                        if (d.detalle.isNotEmpty()) Texto(d.detalle, 17f)
                        if (d.pie.isNotEmpty()) Texto(d.pie, 16f, color = c.mu, lineas = 1)
                    }
                }
                Hora(Modifier.padding(start = 40.dp, top = 30.dp))
            }
            Tema.CARTEL -> {
                Arte(d.juego)
                Column(Modifier.align(Alignment.BottomStart).widthIn(max = 620.dp).background(c.bg, RoundedCornerShape(topEnd = 16.dp)).padding(start = 40.dp, end = 40.dp, top = 24.dp, bottom = 30.dp), Arrangement.spacedBy(8.dp)) {
                    Titular(d.titulo, if (d.titulo.length > 26) 38f else 52f)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!d.esCategoria) Texto(d.sobre, 16f, peso = 600)
                        Texto(d.detalle, 16f, color = c.mu, lineas = 2)
                    }
                }
                Hora(Modifier.background(c.bg, RoundedCornerShape(bottomEnd = 16.dp)).padding(start = 40.dp, end = 20.dp, top = 12.dp, bottom = 12.dp))
            }
            Tema.PANORAMICO -> Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) { Arte(d.juego) }
                Row(Modifier.fillMaxWidth().height(142.dp).padding(horizontal = 40.dp), Arrangement.spacedBy(40.dp), Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
                        if (!d.esCategoria) Texto(d.sobre, 15f, color = c.mu, peso = 600)
                        Titular(d.titulo, if (d.titulo.length > 24) 34f else 48f, lineas = 2)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Hora()
                        Texto(d.detalle, 15f, lineas = 2, alinear = TextAlign.End)
                        if (d.pie.isNotEmpty()) Texto(d.pie, 15f, color = c.mu, lineas = 1)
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
                        Texto(d.pie, 21f, color = c.mu, lineas = 1)
                    }
                }
                Hora(Modifier.padding(start = 40.dp, top = 30.dp))
            }
        }
    }
}

/** Todo en una sola pantalla: Odin, o Thor en modo simple. */
@Composable
private fun Una(estado: Estado, sistema: Sistema) {
    val c = LocalColores.current
    val d = destacado(estado)
    val enJuegos = estado.vista == Vista.Inicio || estado.vista is Vista.Carpeta
    val tema = estado.ajustes.tema
    val ficha = estado.vista is Vista.Ficha
    Box(Modifier.fillMaxSize()) {
        if (enJuegos && tema == Tema.ESCAPARATE) {
            Arte(d.juego, Modifier.align(Alignment.TopEnd).width(700.dp).height(330.dp).fundido(.55f to Color.Black, 1f to Color.Transparent, vertical = true).fundido(.05f to Color.Transparent, .6f to Color.Black))
        }
        if (ficha) {
            Arte(d.juego, Modifier.width(560.dp).height(430.dp).fundido(.4f to Color.Black, .95f to Color.Transparent, vertical = true).fundido(.62f to Color.Black, 1f to Color.Transparent))
        }
        Column(Modifier.fillMaxSize().padding(horizontal = 40.dp)) {
            Row(Modifier.fillMaxWidth().height(60.dp), verticalAlignment = Alignment.CenterVertically) {
                if (ficha) {
                    Box(Modifier.height(44.dp).background(c.bg, RoundedCornerShape(22.dp)).toque("Volver") { estado.volver() }.padding(horizontal = 18.dp), Alignment.Center) { Texto("‹  Volver", 15f, peso = 600) }
                } else {
                    Secciones(estado)
                }
                Spacer(Modifier.weight(1f))
                Hora(Modifier.background(c.bg, RoundedCornerShape(16.dp)).padding(horizontal = 13.dp, vertical = 6.dp))
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    ficha -> Row(Modifier.fillMaxSize(), Arrangement.spacedBy(50.dp)) {
                        Rotulo(d, Modifier.weight(1f).fillMaxHeight(), 46f)
                        Contenido(estado, sistema, Modifier.width(410.dp).fillMaxHeight())
                    }
                    !enJuegos || estado.zonas.none { it.total > 0 } -> Row(Modifier.fillMaxSize(), Arrangement.spacedBy(48.dp)) {
                        if (enJuegos) Contenido(estado, sistema, Modifier.fillMaxSize()) else {
                            Rotulo(d, Modifier.width(290.dp).fillMaxHeight(), 40f)
                            Contenido(estado, sistema, Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                    tema == Tema.ESCAPARATE -> Column(Modifier.fillMaxSize()) {
                        Rotulo(d, Modifier.weight(.8f).width(520.dp).padding(bottom = 14.dp), 44f)
                        Contenido(estado, sistema, Modifier.weight(1f).fillMaxWidth())
                    }
                    tema == Tema.PANORAMICO -> Column(Modifier.fillMaxSize(), Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth().height(160.dp), Arrangement.spacedBy(28.dp)) {
                            Rotulo(d, Modifier.width(310.dp).fillMaxHeight(), 34f)
                            Box(Modifier.weight(1f).fillMaxHeight().redondo(14.dp).background(c.s1)) { Arte(d.juego) }
                        }
                        Contenido(estado, sistema, Modifier.weight(1f).fillMaxWidth())
                    }
                    else -> Row(Modifier.fillMaxSize(), Arrangement.spacedBy(38.dp)) {
                        when (tema) {
                            Tema.CARTEL -> Box(Modifier.width(470.dp).fillMaxHeight().redondo(16.dp).background(c.s1)) {
                                Arte(d.juego)
                                Column(Modifier.align(Alignment.BottomStart).widthIn(max = 430.dp).background(c.bg, RoundedCornerShape(topEnd = 16.dp)).padding(end = 28.dp, top = 18.dp, bottom = 6.dp), Arrangement.spacedBy(6.dp)) {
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
                        Contenido(estado, sistema, Modifier.width(if (tema == Tema.VITRINA) 572.dp else 372.dp).fillMaxHeight())
                    }
                }
            }
            Pistas(estado, Modifier.height(46.dp))
        }
    }
}

@Composable
private fun Rotulo(d: Destacado, modifier: Modifier, tam: Float) {
    val c = LocalColores.current
    Column(modifier, Arrangement.spacedBy(8.dp, Alignment.Bottom)) {
        if (d.sobre.isNotEmpty() && !d.esCategoria) Texto(d.sobre, 15f, color = c.mu, peso = 600, lineas = 1)
        Titular(d.titulo, if (d.titulo.length > 24) tam * .75f else tam)
        if (d.detalle.isNotEmpty()) Texto(d.detalle, 16f, alto = 1.4f, lineas = 4)
        if (d.pie.isNotEmpty()) Texto(d.pie, 15f, color = c.mu, lineas = 1)
    }
}
