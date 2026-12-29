package com.bisel.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bisel.launcher.Caratulas
import com.bisel.launcher.Estado
import com.bisel.launcher.MiTiempo
import com.bisel.launcher.Periodo
import com.bisel.launcher.Vista
import com.bisel.nucleo.Arte
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Datos
import com.bisel.nucleo.Juego
import com.bisel.nucleo.Textos
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

/** Como [duracion], para una cuenta que puede estar a cero. */
private fun cuenta(minutos: Int) = if (minutos == 0) "0 min" else duracion(minutos)

/** Lo que dura un juego, redondeado como lo dan los sitios. */
internal fun horas(minutos: Int) = if (minutos < 60) "$minutos min" else "${(minutos + 30) / 60} h"

/** Lo que se tarda en acabarlo, de menos a más. */
internal fun duraciones(d: Datos?): List<Pair<String, Int>> = listOfNotNull(d?.dura?.let { "Historia" to it }, d?.duraExtras?.let { "Con extras" to it }, d?.duraTodo?.let { "Al 100 %" to it })

/** Qué periodo se mira. Cambia al pasar por encima, como las consolas de Vitrina. */
@Composable
private fun Periodos(estado: Estado, v: Vista, modifier: Modifier = Modifier) {
    val c = LocalColores.current
    val sel = estado.seleccion(Estado.Z_PERIODOS, v)
    Row(modifier.height(if (LocalGrande.current) 48.dp else 52.dp), verticalAlignment = Alignment.CenterVertically) {
        Lateral("L2") { estado.otroPeriodo(-1) }
        Spacer(Modifier.width(4.dp))
        Periodo.entries.forEachIndexed { i, p ->
            val puesto = p == estado.periodo
            Box(
                Modifier.fillMaxHeight().toque(p.nombre, puesto, null) { estado.tocar(Estado.Z_PERIODOS, i) }.padding(horizontal = 2.dp, vertical = 7.dp)
                    .fila(i == sel, 18, if (puesto) acentuada() else Color.Transparent, atenua = false).padding(horizontal = if (LocalGrande.current) 14.dp else 11.dp),
                Alignment.Center
            ) { Texto(p.nombre, 15f, color = tintaFila(i == sel, if (puesto) c.fg else c.mu), peso = if (puesto) 700 else 600, lineas = 1) }
        }
        Spacer(Modifier.width(4.dp))
        Lateral("R2") { estado.otroPeriodo(1) }
    }
}

/** La pantalla en la que se elige, cuando hay otra para las cifras: el periodo y los juegos en lista. */
@Composable
internal fun ColumnScope.ListaTiempo(estado: Estado, v: Vista) {
    val m = estado.miTiempo
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Periodos(estado, v)
        // Con un juego en la otra pantalla no se ven las cifras: aquí queda al menos el total.
        if (estado.sesion != null) Texto(cuenta(m.total), 17f, Modifier.padding(end = 6.dp), peso = 700, lineas = 1)
    }
    val zona = estado.zonas(v).firstOrNull { it.nombre == Estado.Z_JUGADOS && it.total > 0 } ?: return Nada(Modifier.weight(1f).fillMaxWidth())
    val sel = estado.seleccion(Estado.Z_JUGADOS, v)
    Rejilla(zona, sel, 3.dp, Modifier.weight(1f).fillMaxWidth()) { i, mod -> m.juegos.getOrNull(i)?.let { (j, min) -> Renglon(j, min, m.juegos.first().second, i == sel, mod) { estado.tocar(Estado.Z_JUGADOS, i) } } }
}

@Composable
private fun Nada(modifier: Modifier) = Box(modifier, Alignment.CenterStart) { Texto("No has jugado a nada en este periodo.", 17f, Modifier.padding(horizontal = 5.dp), LocalColores.current.mu, alto = 1.4f) }

@Composable
private fun Renglon(j: Juego, minutos: Int, tope: Int, elegido: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val c = LocalColores.current
    val tinta = tintaFila(elegido)
    Row(modifier.fila(elegido).toque(leido(j.titulo, duracion(minutos)), elegido, alTocar = alTocar).padding(start = 6.dp, end = 14.dp, top = 5.dp, bottom = 5.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        ImagenJuego(j, Arte.PORTADA, Modifier.fillMaxHeight().aspectRatio(.75f, matchHeightConstraintsFirst = true).redondo(5)) { Box(Modifier.fillMaxSize().background(c.s2)) }
        Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Texto(j.titulo, 17f, Modifier.weight(1f), tinta, peso = 650, alto = 1.15f, lineas = 1)
                Texto(duracion(minutos), 16f, color = tinta, peso = 700, alto = 1.15f, lineas = 1)
            }
            Barra(minutos.toFloat() / tope, if (elegido) tinta else c.ac, tinta.copy(alpha = .16f), Modifier.fillMaxWidth().height(4.dp))
        }
    }
}

@Composable
private fun Barra(parte: Float, color: Color, via: Color, modifier: Modifier) = Canvas(modifier) {
    val r = CornerRadius(size.height / 2)
    drawRoundRect(via, cornerRadius = r)
    if (parte > 0f) drawRoundRect(color, size = Size((size.width * parte.coerceAtMost(1f)).coerceAtLeast(size.height), size.height), cornerRadius = r)
}

/** Todo en una pantalla: las cifras a la izquierda, el juego elegido a la derecha, sobre su arte, y la fila de juegos debajo. */
@Composable
internal fun TiempoUna(estado: Estado, v: Vista) {
    val m = estado.miTiempo
    Column(Modifier.fillMaxSize()) {
        Periodos(estado, v)
        Row(Modifier.weight(1f).fillMaxWidth().padding(start = 5.dp, top = 4.dp, bottom = 10.dp), Arrangement.spacedBy(40.dp)) {
            Cifras(m, Modifier.weight(1.25f).fillMaxHeight(), 50f, sola = true)
            ElJuego(estado, v, Modifier.weight(1f).fillMaxHeight())
        }
        val alto = 112.dp
        if (m.juegos.isEmpty()) Spacer(Modifier.height(alto + 25.dp)) else {
            val sel = estado.seleccion(Estado.Z_JUGADOS, v)
            val pie = 20.dp * (LocalEstilo.current.letra / 100f).coerceAtLeast(1f)
            Cinta(estado, "Lo más jugado", m.juegos.size, sel, estado.lugarEn(Estado.Z_JUGADOS, v), sel >= 0, alto, 25.dp, { i, a -> ((a - MARCO - pie) * (m.juegos.getOrNull(i)?.let { Caratulas.proporcion(estado.ajustes, it.first.consola) } ?: .7f) + MARCO).coerceAtLeast(pie * 2.9f) }) { i, s, mod ->
                m.juegos.getOrNull(i)?.let { (j, min) ->
                    Column(mod, horizontalAlignment = Alignment.CenterHorizontally) {
                        Portada(j, s, Modifier.weight(1f), conTitulo = false) { estado.tocar(Estado.Z_JUGADOS, i) }
                        Texto(corta(min), 14f, Modifier.height(pie).suelto(), if (s) LocalColores.current.fg else LocalColores.current.mu, peso = 650, alto = 1.2f, lineas = 1)
                    }
                }
            }
        }
    }
}

/** Debajo de una carátula no cabe «12 h 40 min». */
private fun corta(minutos: Int) = if (minutos < 60) "$minutos min" else "${minutos / 60}:${(minutos % 60).toString().padStart(2, '0')} h"

/** La pantalla que se mira, con dos: el arte del juego elegido y las cifras. */
@Composable
internal fun TableroTiempo(estado: Estado, v: Vista) {
    val m = estado.miTiempo
    val grande = LocalGrande.current
    if (grande) Row(Modifier.fillMaxSize().padding(start = 40.dp, end = 40.dp, top = 76.dp, bottom = 36.dp), Arrangement.spacedBy(44.dp)) {
        Cifras(m, Modifier.weight(1.35f).fillMaxHeight(), 72f)
        ElJuego(estado, v, Modifier.weight(1f).fillMaxHeight())
    } else Cifras(m, Modifier.fillMaxSize().padding(start = 26.dp, end = 26.dp, top = 70.dp, bottom = 24.dp), 50f)
}

/** El total, con qué se compara, cómo se reparte y cuatro datos. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Cifras(m: MiTiempo, modifier: Modifier, tam: Float, /** En una pantalla hay menos alto, y nadie más dice si no hay nada. */ sola: Boolean = false) {
    val c = LocalColores.current
    Column(modifier) {
        Titular(cuenta(m.total), tam, lineas = 1)
        Texto(if (sola && m.total == 0) "No has jugado a nada en este periodo." else comparado(m), 16f, Modifier.padding(top = 2.dp), c.mu, peso = 600, lineas = 1)
        if (m.total > 0) Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = if (sola) 9.dp else 16.dp)) {
            when (m.periodo) {
                Periodo.SEMANA, Periodo.MES -> Dias(m.dias)
                // El año es apaisado: con sitio debajo, se ve también en qué se fue.
                Periodo.ANO -> Column(Modifier.fillMaxSize(), Arrangement.spacedBy(20.dp)) { Calendario(m.dias); if (!sola) Box(Modifier.weight(1f)) { PorConsola(m.consolas) } }
                Periodo.SIEMPRE -> PorConsola(m.consolas)
            }
        }
        // Con letra grande no cabe todo: antes las barras que los datos.
        if (m.total > 0 && !(sola && LocalEstilo.current.letra > 120)) FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(26.dp), Arrangement.spacedBy(8.dp), maxLines = if (sola) 1 else 2) { datosDe(m, sola).forEach { UnDato(it) } }
    }
}

private fun comparado(m: MiTiempo): String {
    if (m.fuera > 0) return "Con ${duracion(m.fuera)} de tus otras consolas"
    if (m.periodo == Periodo.SIEMPRE) return "Desde que usas Bisel"
    val antes = m.antes ?: return if (m.juegos.isEmpty()) "" else "En ${cuantos(m.juegos.size)}"
    val n = m.total - antes
    return if (n == 0) "Lo mismo que ${m.periodo.anterior}" else "${duracion(kotlin.math.abs(n))} ${if (n > 0) "más" else "menos"} que ${m.periodo.anterior}"
}

private fun datosDe(m: MiTiempo, sola: Boolean): List<DatoSuelto> = listOfNotNull(
    m.racha.takeIf { it > 0 }?.let { DatoSuelto("Racha", if (it == 1) "1 día" else "$it días") },
    m.media.takeIf { it > 0 }?.let { DatoSuelto("Media al día", duracion(it)) },
    m.mejor?.let { (d, n) -> DatoSuelto("Mejor día", Textos.tal("${d.format(DateTimeFormatter.ofPattern(if (Textos.ingles) "MMM d" else "d MMM", espanol))}, ${duracion(n)}")) },
    m.juegos.size.takeIf { it > 0 }?.let { DatoSuelto("Juegos", "$it") },
    // Salvo donde el reparto ya está dibujado.
    m.consolas.firstOrNull()?.takeIf { m.periodo != Periodo.SIEMPRE && (sola || m.periodo != Periodo.ANO) }?.let { DatoSuelto("Consola", Consolas.porId(it.first)?.nombre ?: "") }
)

/** El juego elegido: qué parte del periodo se lleva y cuánto falta para acabarlo. */
@Composable
private fun ElJuego(estado: Estado, v: Vista, modifier: Modifier) {
    val c = LocalColores.current
    val (j, minutos) = estado.juegoDeMiTiempo ?: return Spacer(modifier)
    val d = estado.datos(j)
    val total = estado.miTiempo.total.coerceAtLeast(1)
    Column(modifier.asoma(j.titulo), Arrangement.spacedBy(8.dp, Alignment.Bottom)) {
        TituloDe(estado, v, if (j.titulo.length > 22) 28f else 36f, 300.dp, 84.dp)
        // Con muy poco, «el 0 %» parece un fallo.
        val parte = (minutos * 100f / total).toInt()
        Texto(if (parte > 0) "${duracion(minutos)}, el $parte % de tu tiempo" else duracion(minutos), 16f, peso = 650, lineas = 2, cerco = 7.dp)
        val horas = duraciones(d)
        if (horas.isNotEmpty()) {
            val jugado = estado.ajustes.historial[j.id]?.total ?: minutos
            Column(Modifier.padding(top = 4.dp).fillMaxWidth().background(c.bg.copy(alpha = .78f), esquina(10)).padding(horizontal = 14.dp, vertical = 10.dp), Arrangement.spacedBy(5.dp)) {
                Texto(d?.duraDe ?: "Dura", 14f, color = c.mu, peso = 600, alto = 1.2f, lineas = 1)
                horas.forEach { (que, n) ->
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                        Texto(que, 15f, Modifier.width(88.dp * (LocalEstilo.current.letra / 100f).coerceAtLeast(1f)), peso = 600, alto = 1.2f, lineas = 1)
                        Barra(jugado.toFloat() / n, c.ac, c.ln, Modifier.weight(1f).height(4.dp))
                        Texto(horas(n), 15f, Modifier.widthIn(min = 44.dp), peso = 700, alto = 1.2f, lineas = 1, alinear = TextAlign.End)
                    }
                }
            }
        }
    }
}

/** Minutos jugados cada día, el de hoy con el color de acento. En una semana cada barra lleva su cifra; en un mes, solo la más alta. */
@Composable
private fun Dias(dias: List<Pair<LocalDate, Int>>) {
    val c = LocalColores.current
    val hoy = dias.last().first
    val semana = dias.size <= 7
    val mejor = dias.maxOf { it.second }
    val tope = mejor.coerceAtLeast(30)
    fun cifra(m: Int) = if (m < 60) "$m" else "${m / 60}:${(m % 60).toString().padStart(2, '0')}"
    Row(Modifier.fillMaxSize(), Arrangement.spacedBy(if (semana) 10.dp else 3.dp), Alignment.Bottom) {
        dias.forEachIndexed { i, (d, m) ->
            Column(Modifier.weight(1f).fillMaxHeight(), Arrangement.spacedBy(4.dp, Alignment.Bottom), Alignment.CenterHorizontally) {
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), Alignment.BottomCenter) {
                    val alto = ((maxHeight - 22.dp) * (m.toFloat() / tope)).coerceAtLeast(if (m > 0) 3.dp else 0.dp)
                    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(3.dp), Alignment.CenterHorizontally) {
                        if (m > 0 && (semana || m == mejor && dias.indexOfFirst { it.second == mejor } == i)) Texto(cifra(m), 13f, Modifier.suelto(), if (d == hoy) c.fg else c.mu, peso = 650, alto = 1.2f, lineas = 1)
                        Box(Modifier.widthIn(max = 40.dp).fillMaxWidth().height(alto).background(if (d == hoy) c.ac else c.fg.copy(alpha = .55f), esquina(4)))
                    }
                }
                Box(Modifier.fillMaxWidth().height(2.dp).background(c.ln))
                // En un mes, un número cada cinco días contando desde hoy.
                val pie = if (semana) Textos.tal(d.dayOfWeek.getDisplayName(TextStyle.NARROW, espanol)) else if ((dias.lastIndex - i) % 5 == 0) d.dayOfMonth.toString() else ""
                Texto(pie, 13f, Modifier.suelto(), if (d == hoy) c.fg else c.mu, peso = 600, alto = 1.2f, lineas = 1)
            }
        }
    }
}

/** Un texto más ancho que su columna, centrado en ella. */
private fun Modifier.suelto() = wrapContentWidth(unbounded = true)

/** Un año entero: una columna por semana y un cuadro por día, más encendido cuanto más se jugó. */
@Composable
private fun Calendario(dias: List<Pair<LocalDate, Int>>) {
    val c = LocalColores.current
    val primero = dias.first().first
    val antes = primero.dayOfWeek.value - 1
    val semanas = (antes + dias.size + 6) / 7
    val tonos = listOf(c.ln.copy(alpha = .75f), c.ac.copy(alpha = .38f), c.ac.copy(alpha = .6f), c.ac.copy(alpha = .8f), c.ac)
    fun tono(m: Int) = tonos[if (m == 0) 0 else if (m < 30) 1 else if (m < 60) 2 else if (m < 120) 3 else 4]
    BoxWithConstraints(Modifier.fillMaxWidth(), Alignment.TopStart) {
        val letra = 18.dp * (LocalEstilo.current.letra / 100f).coerceAtLeast(1f)
        val ancho = maxWidth
        val leyenda = maxHeight > 120.dp
        val paso = minOf(maxWidth / semanas, (maxHeight - letra - if (leyenda) letra + 8.dp else 0.dp) / 7)
        Column {
            Box(Modifier.height(letra).fillMaxWidth()) {
                // El nombre del mes, donde empieza, y solo si cabe entero antes del borde.
                dias.forEachIndexed { i, (d, _) ->
                    val x = paso * ((antes + i) / 7)
                    if (d.dayOfMonth == 1 && x < ancho - 24.dp) Texto(Textos.tal(d.month.getDisplayName(if (paso > 9.dp) TextStyle.SHORT else TextStyle.NARROW, espanol).trimEnd('.')), 13f, Modifier.padding(start = x), c.mu, peso = 600, alto = 1.2f, lineas = 1)
                }
            }
            Canvas(Modifier.size(paso * semanas, paso * 7)) {
                val p = paso.toPx(); val lado = p * .82f; val r = CornerRadius(p * .18f)
                dias.forEachIndexed { i, (_, m) -> (antes + i).let { n -> drawRoundRect(tono(m), Offset(n / 7 * p, n % 7 * p), Size(lado, lado), r) } }
            }
            if (leyenda) Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
                Texto("Nada", 13f, Modifier.padding(end = 3.dp), c.mu, peso = 600, alto = 1.2f, lineas = 1)
                tonos.forEach { Box(Modifier.size(11.dp).background(it, esquina(2))) }
                Texto("2 h o más", 13f, Modifier.padding(start = 3.dp), c.mu, peso = 600, alto = 1.2f, lineas = 1)
            }
        }
    }
}

/** Las consolas a las que más se juega. */
@Composable
private fun PorConsola(consolas: List<Pair<String, Int>>) {
    val c = LocalColores.current
    val tope = consolas.firstOrNull()?.second ?: return
    BoxWithConstraints(Modifier.fillMaxSize(), Alignment.TopStart) {
        val alto = 27.dp * (LocalEstilo.current.letra / 100f).coerceAtLeast(1f)
        val ancho = maxWidth
        val caben = (maxHeight / alto).toInt().coerceIn(1, 7)
        Column(Modifier.fillMaxWidth()) {
            consolas.take(caben).forEach { (id, m) ->
                Row(Modifier.fillMaxWidth().height(alto), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Texto(Consolas.porId(id)?.nombre ?: id, 15f, Modifier.width(ancho * .34f), peso = 600, alto = 1.2f, lineas = 1)
                    Barra(m.toFloat() / tope, c.ac, Color.Transparent, Modifier.weight(1f).height(8.dp))
                    Texto(duracion(m), 15f, Modifier.width(ancho * .2f), c.mu, peso = 650, alto = 1.2f, lineas = 1, alinear = TextAlign.End)
                }
            }
        }
    }
}
