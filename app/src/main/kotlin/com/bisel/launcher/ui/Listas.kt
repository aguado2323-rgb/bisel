package com.bisel.launcher.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.bisel.launcher.Esquinas
import com.bisel.launcher.Icono
import com.bisel.launcher.Paginas
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import kotlinx.coroutines.delay
import com.bisel.launcher.Renglon
import com.bisel.nucleo.Arte

private val dibujos = HashMap<Icono, ImageVector>()

private fun dibujo(i: Icono) = dibujos.getOrPut(i) {
    ImageVector.Builder(i.name, 24.dp, 24.dp, 24f, 24f).addPath(addPathNodes(i.trazos), stroke = SolidColor(Color.White), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round).build()
}

private val rellenos = HashMap<Icono, ImageVector>()

/** El mismo dibujo, macizo: lo que está puesto se distingue de lo que se puede poner. */
@Composable
fun SignoLleno(i: Icono, lado: Dp, color: Color, modifier: Modifier = Modifier) {
    val v = rellenos.getOrPut(i) { ImageVector.Builder(i.name, 24.dp, 24.dp, 24f, 24f).addPath(addPathNodes(i.trazos), fill = SolidColor(Color.White), stroke = SolidColor(Color.White), strokeLineWidth = 2f, strokeLineJoin = StrokeJoin.Round).build() }
    androidx.compose.foundation.Image(rememberVectorPainter(v), "Favorito", modifier.size(lado), colorFilter = ColorFilter.tint(color))
}

@Composable
fun Signo(i: Icono, lado: Dp, color: Color = LocalColores.current.fg, modifier: Modifier = Modifier) =
    androidx.compose.foundation.Image(rememberVectorPainter(dibujo(i)), null, modifier.size(lado), colorFilter = ColorFilter.tint(color))

/** De dónde se viene: Ajustes › Aspecto. Lo último es donde se está. */
@Composable
fun Migas(camino: List<String>, modifier: Modifier = Modifier) {
    val c = LocalColores.current
    Row(modifier, Arrangement.spacedBy(5.dp), Alignment.CenterVertically) {
        camino.forEachIndexed { i, t ->
            if (i > 0) Signo(Icono.CHEVRON, 13.dp, c.mu.copy(alpha = .7f))
            Texto(t, 14f, Modifier.weight(1f, false), if (i == camino.lastIndex) c.fg.copy(alpha = .9f) else c.mu, peso = if (i == camino.lastIndex) 650 else 550, alto = 1.2f, lineas = 1)
        }
    }
}

/** Interruptor de verdad: encendido y apagado se distinguen sin leer. */
@Composable
private fun Interruptor(si: Boolean, elegido: Boolean, color: Color) {
    val c = LocalColores.current
    val v by animateFloatAsState(if (si) 1f else 0f, tween(LocalEstilo.current.ritmo.milis.coerceAtMost(180)), label = "interruptor")
    val via = if (si) (if (elegido) color else c.ac) else color.copy(alpha = .22f)
    Box(Modifier.size(44.dp, 25.dp).background(via, CircleShape).padding(3.dp)) {
        Box(Modifier.offset(x = 19.dp * v).size(19.dp).background(if (si) (if (elegido) (if (color == c.so) c.se else c.bg) else c.ao) else color.copy(alpha = if (elegido) .75f else .6f), CircleShape))
    }
}

/** Fondo de lo que va en un mismo grupo: una sola placa, con las esquinas solo en los extremos. */
@Composable
private fun placa(primero: Boolean, ultimo: Boolean): RoundedCornerShape {
    val r = when (LocalEstilo.current.esquinas) { Esquinas.RECTAS -> 0.dp; Esquinas.SUAVES -> 12.dp; Esquinas.REDONDAS -> 20.dp }
    return RoundedCornerShape(if (primero) r else 0.dp, if (primero) r else 0.dp, if (ultimo) r else 0.dp, if (ultimo) r else 0.dp)
}

/**
 * Una lista de opciones, repartida en grupos con su nombre. [elegido] es donde está el mando y [abierto] lo que se
 * abrió para llegar a donde se está: uno va relleno y el otro solo marcado, para que no se confundan.
 */
@Composable
fun Lista(renglones: List<Renglon>, elegido: Int, modifier: Modifier = Modifier, abierto: Int = -1, estrecha: Boolean = false, compacta: Boolean = false, sinNombres: Boolean = false, /** Con el dedo, las flechas de cada valor. */ alCambiar: ((Int, Int) -> Unit)? = null, /** Solo se ve entero el grupo en el que se está: de los demás, su nombre y qué hay. Se llama al tocar uno. */ alDesplegar: ((Int) -> Unit)? = null, alTocar: (Int) -> Unit) {
    val c = LocalColores.current
    val a = LocalEstilo.current
    val grupos = remember(renglones) { if (alDesplegar == null) emptyList() else Paginas.gruposDe(renglones) }
    val pliega = minOf(a.ritmo.milis, 180)
    val s = rememberLazyListState((maxOf(elegido, abierto) - 2).coerceAtLeast(0))
    val conIcono = remember(renglones) { renglones.any { it.icono != null } }
    val cual = if (elegido >= 0) elegido else abierto
    LaunchedEffect(cual, renglones.size) {
        if (cual < 0) return@LaunchedEffect
        // Recién abierta aún no se sabe qué cabe: si se baja deprisa, sin esperar se quedaba arriba y lo elegido no se veía.
        snapshotFlow { s.layoutInfo.visibleItemsInfo.isNotEmpty() && s.layoutInfo.totalItemsCount == renglones.size }.first { it }
        suspend fun llevar() = deslizar(a.recorre, {
            val info = s.layoutInfo
            val v = info.visibleItemsInfo.firstOrNull { it.index == cual }
            val alto = info.viewportEndOffset - info.viewportStartOffset
            // Se deja a la vista el renglón de antes y el de después, y el nombre del grupo si es el primero.
            val margen = (alto * .17f).toInt()
            when {
                info.visibleItemsInfo.isEmpty() -> 0f
                v == null -> alto * if (cual < info.visibleItemsInfo.first().index) -.9f else .9f
                cual == 0 -> (v.offset - info.viewportStartOffset).toFloat()
                v.offset - margen < info.viewportStartOffset -> (v.offset - margen - info.viewportStartOffset).toFloat()
                v.offset + v.size + (if (cual == renglones.lastIndex) 0 else margen) > info.viewportEndOffset -> (v.offset + v.size + (if (cual == renglones.lastIndex) 0 else margen) - info.viewportEndOffset).toFloat()
                else -> 0f
            }
        }) { d -> s.scrollBy(d) }
        llevar()
        // Mientras un grupo se abre y otro se cierra, lo elegido aún se mueve.
        if (grupos.isNotEmpty() && pliega > 0) { delay(pliega + 30L); llevar() }
    }
    Box(modifier.fundido(0f to if (s.canScrollBackward) Color.Transparent else Color.Black, .06f to Color.Black, .92f to Color.Black, 1f to if (s.canScrollForward) Color.Transparent else Color.Black, vertical = true)) {
        LazyColumn(Modifier.fillMaxSize(), s) {
            items(renglones.size) { i ->
                val r = renglones.getOrNull(i) ?: return@items
                val primero = i == 0 || r.grupo != null
                val ultimo = i == renglones.lastIndex || renglones.getOrNull(i + 1)?.grupo != null
                val grupo = grupos.firstOrNull { i in it.de until it.hasta }
                val abierta = grupo == null || cual in grupo.de until grupo.hasta
                val alto by animateFloatAsState(if (abierta) 1f else 0f, tween(pliega), label = "grupo")
                if (grupo != null && !abierta && i == grupo.de) return@items GrupoPlegado(grupo) { alDesplegar?.invoke(i) }
                if (alto == 0f) return@items Spacer(Modifier.height(0.dp))
                Column(if (alto < 1f) Modifier.layout { m, k -> val p = m.measure(k); layout(p.width, (p.height * alto).toInt()) { p.place(0, 0) } }.clipToBounds().alpha(alto) else Modifier) {
                    if (r.grupo != null && !sinNombres) Texto(r.grupo!!, 14f, Modifier.padding(start = 4.dp, top = if (i == 0) 2.dp else 16.dp, bottom = 7.dp), c.mu, peso = 650, lineas = 1)
                    else if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.s1).padding(start = if (conIcono) 50.dp else 14.dp).background(if (i == elegido || i - 1 == elegido) Color.Transparent else c.ln.copy(alpha = .6f)))
                    Opcion(r, i == elegido, Modifier.fillMaxWidth().height(if (compacta) 45.dp else if (r.juego != null || r.imagen != null) 62.dp else 51.dp).background(c.s1, placa(primero, ultimo)), !estrecha, i == abierto, conIcono, alCambiar?.let { f -> { p: Int -> f(i, p) } }) { alTocar(i) }
                }
            }
        }
    }
}

/** Un grupo cerrado: cómo se llama y qué hay dentro. */
@Composable
private fun GrupoPlegado(g: Paginas.Grupo, alTocar: () -> Unit) {
    val c = LocalColores.current
    Row(Modifier.fillMaxWidth().padding(top = 8.dp).height(58.dp).background(c.s1, placa(true, true)).toque(g.nombre, alTocar = alTocar).padding(horizontal = 14.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Signo(Paginas.iconoDeGrupo(g.nombre), 21.dp, c.mu)
        Column(Modifier.weight(1f)) {
            Texto(g.nombre, 16f, peso = 650, alto = 1.2f, lineas = 1)
            Texto(g.resumen, 14f, color = c.mu, alto = 1.25f, lineas = 1)
        }
    }
}

/**
 * Un renglón. Cada cosa se ve como lo que es: un interruptor se enciende, una elección lleva flechas a los lados,
 * lo que abre otra página acaba en una punta y lo que hace algo va en el color de acento.
 */
@Composable
fun Opcion(r: Renglon, elegido: Boolean, modifier: Modifier, conValor: Boolean = true, abierto: Boolean = false, conIcono: Boolean = r.icono != null, alCambiar: ((Int) -> Unit)? = null, alTocar: () -> Unit) {
    val c = LocalColores.current
    val tipo = r.tipo
    val color = tintaFila(elegido, if (tipo == Renglon.Tipo.INFORMA) c.mu else c.fg)
    val tinta = if (elegido) color else if (!conValor) color else if (r.grave) c.gr else if (tipo == Renglon.Tipo.HACE && r.tinta) c.ac else color
    CajaMedida(modifier.then(if (abierto) Modifier.background(c.ac.copy(alpha = .16f), esquina(10)).drawBehind { val w = 3.5.dp.toPx(); drawLine(c.ac, Offset(w / 2, size.height * .22f), Offset(w / 2, size.height * .78f), w, StrokeCap.Round) } else Modifier)
        .fila(elegido, 10, if (r.principal) c.s2 else Color.Transparent, false).toque(leido(r.titulo, r.valor), elegido, alTocar = alTocar)) { ancho ->
        // Con la letra grande, el nombre y el valor se encogen a la par: sin el nombre, el valor no dice nada.
        val k = if (!conValor || tipo == Renglon.Tipo.INTERRUPTOR || ancho == Float.MAX_VALUE) 1f else {
            val fijo = 27f + (if (conIcono) 33f else 0f) + (if (tipo == Renglon.Tipo.ELIGE) 84f else if (tipo == Renglon.Tipo.ENTRA) 42f else 12f)
            (ancho - fijo).let { libre -> if (r.valor.isEmpty()) encoge(listOf(r.titulo), 17f, 600, libre) else encoge(listOf(r.titulo, r.valor), 17f, 600, libre) }
        }
        Row(Modifier.fillMaxSize().padding(start = 14.dp, end = 13.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            if (r.mueve) Texto("↕", 17f, color = color.copy(alpha = if (elegido) .9f else .45f), peso = 600)
            if (r.icono != null) Signo(r.icono!!, 21.dp, if (elegido) color else if (abierto) c.ac else if (r.grave) tinta else c.mu) else if (conIcono) Spacer(Modifier.width(21.dp))
            if (r.imagen != null) AsyncImage(r.imagen, null, Modifier.fillMaxHeight().padding(vertical = 5.dp).aspectRatio(if (r.imagen is java.io.File) 1.4f else .667f, true).redondo(4).background(c.s2), contentScale = ContentScale.Crop)
            if (r.juego != null) ImagenJuego(r.juego, Arte.PORTADA, Modifier.fillMaxHeight().padding(vertical = 5.dp).aspectRatio(.78f, true).redondo(4)) { PortadaEscrita(r.juego, "") }
            Texto(r.titulo, 17f * k, Modifier.weight(1f), tinta, peso = if (r.principal || abierto) 700 else 600, lineas = 1)
            if (conValor) when (tipo) {
                Renglon.Tipo.INTERRUPTOR -> Interruptor(r.valor == "Sí" || r.valor == "Visible", elegido, color)
                Renglon.Tipo.ELIGE -> Row(Modifier.widthIn(max = minOf(320f, ancho * .62f).dp).fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
                    Flecha(Icono.ATRAS, "Menos", color.copy(alpha = if (elegido) 1f else .45f), alCambiar?.let { { it(-1) } })
                    Texto(r.valor, 16f * k, Modifier.weight(1f, false), color.copy(alpha = if (elegido) 1f else .85f), peso = 600, lineas = 1)
                    Flecha(Icono.CHEVRON, "Más", color.copy(alpha = if (elegido) 1f else .45f), alCambiar?.let { { it(1) } })
                }
                else -> {
                    if (r.valor.isNotEmpty() && !(tipo == Renglon.Tipo.ENTRA && r.valor == "Abrir")) Texto(r.valor, 16f * k, Modifier.widthIn(max = 260.dp), color.copy(alpha = .75f), lineas = 1)
                    if (tipo == Renglon.Tipo.ENTRA) Signo(Icono.CHEVRON, 18.dp, color.copy(alpha = if (elegido) 1f else .5f))
                }
            }
        }
        if (r.parte != null) Box(Modifier.align(Alignment.BottomStart).padding(horizontal = 14.dp).padding(bottom = 5.dp).fillMaxWidth().height(3.dp).background(color.copy(alpha = .18f), CircleShape)) {
            Box(Modifier.fillMaxWidth(r.parte.coerceIn(.01f, 1f)).fillMaxHeight().background(c.ac, CircleShape))
        }
    }
}

/** Una flecha que también se puede tocar: bastante más ancha de lo que se ve. */
@Composable
private fun Flecha(icono: Icono, nombre: String, color: Color, alTocar: (() -> Unit)?) =
    Box(Modifier.width(36.dp).fillMaxHeight().let { if (alTocar != null) it.toque(nombre, alTocar = alTocar) else it }, Alignment.Center) { Signo(icono, 17.dp, color) }

/** Explicación de lo elegido, siempre en el mismo sitio y con su señal. */
@Composable
fun Explica(texto: String, modifier: Modifier = Modifier) {
    val c = LocalColores.current
    Row(modifier, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        if (texto.isNotEmpty()) { Signo(Icono.INFO, 17.dp, c.mu); Texto(texto, 15f, color = c.fg.copy(alpha = .8f), alto = 1.35f, lineas = 2) }
    }
}
