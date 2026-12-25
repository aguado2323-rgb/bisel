package com.bisel.launcher.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bisel.launcher.Estado
import com.bisel.nucleo.Direccion
import java.time.LocalDate
import java.time.format.TextStyle as Nombre
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Página de un manual o de una guía, a todo el ancho. Se recorre con la cruceta, el stick o el dedo. */
@Composable
fun Lector(estado: Estado, modifier: Modifier = Modifier) {
    val l = estado.leyendo ?: return
    val c = LocalColores.current
    val densidad = LocalDensity.current
    BoxWithConstraints(modifier.clipToBounds().background(if (l.documento.esTexto) c.bg else c.s1)) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val ritmo = tween<Float>(LocalAjustes.current.ritmo.milis)
        val alto by animateFloatAsState(l.alto, ritmo, label = "alto")
        val lado by animateFloatAsState(l.lado, ritmo, label = "lado")
        fun medir(an: Float, al: Float) { l.vecesAncho = an / w; l.vecesAlto = al / h }
        fun Modifier.puesta(an: Float, al: Float) = graphicsLayer {
            translationX = if (an > w) -(an - w) * lado else (w - an) / 2
            translationY = if (al > h) -(al - h) * alto else (h - al) / 2
        }
        val tacto = Modifier.fillMaxSize().pointerInput(l) { detectTapGestures { p -> l.pasar(if (p.x < size.width / 3f) -1 else 1) } }
            .pointerInput(l) {
                var x = 0f; var y = 0f
                detectDragGestures(onDragStart = { x = 0f; y = 0f }) { _, d ->
                    x += d.x; y += d.y
                    if (abs(y) > size.height * .16f) { l.mover(if (y < 0) Direccion.ABAJO else Direccion.ARRIBA); y = 0f }
                    if (abs(x) > size.width * .3f) { l.mover(if (x < 0) Direccion.DERECHA else Direccion.IZQUIERDA); x = 0f }
                }
            }
        if (l.documento.esTexto) {
            // Las guías clásicas están escritas a 80 columnas: la letra se ajusta para que quepan.
            val an = w * maxOf(l.tamano, 75) / 100f
            val margen = with(densidad) { 14.dp.toPx() }
            val letra = with(densidad) { ((an - margen * 2) / 80f / .6f).toSp() }
            var altoTexto by remember(l.pagina, l.tamano) { mutableFloatStateOf(0f) }
            fun Modifier.puestaTexto() = graphicsLayer { translationX = if (an > w) -(an - w) * lado else (w - an) / 2; translationY = if (altoTexto > h) -(altoTexto - h) * alto else 0f }
            Box(tacto) {
                BasicText(
                    l.documento.texto(l.pagina), Modifier.suelta().puestaTexto().width(with(densidad) { an.toDp() }).onSizeChanged { medir(an, it.height.toFloat()); altoTexto = it.height.toFloat() }.padding(14.dp),
                    style = TextStyle(color = c.fg, fontSize = letra, lineHeight = letra * 1.3f, fontFamily = FontFamily.Monospace), softWrap = true
                )
            }
        } else {
            val hojas = remember(l) { mutableStateMapOf<Pair<Int, Int>, Bitmap>() }
            val forma = hojas.entries.firstOrNull { it.key.first == l.pagina }?.value?.let { it.width.toFloat() / it.height } ?: .7f
            val an = (if (l.tamano == 0) minOf(w, h * forma) else w * l.tamano / 100f).toInt()
            LaunchedEffect(l.pagina, an) {
                hojas.pedir(estado, l.pagina, an)
                // La siguiente se deja lista para que pasar sea inmediato.
                hojas.pedir(estado, l.pagina + 1, an)
                hojas.keys.filter { it.second != an || it.first !in l.pagina - 1..l.pagina + 1 }.forEach(hojas::remove)
            }
            // Al cambiar de tamaño se ve la anterior estirada mientras se dibuja la nueva.
            val hoja = hojas[l.pagina to an] ?: hojas.entries.firstOrNull { it.key.first == l.pagina }?.value
            Box(tacto) {
                if (hoja == null) Texto("Abriendo la página", 16f, Modifier.align(Alignment.Center), c.mu)
                else {
                    val al = an.toFloat() * hoja.height / hoja.width
                    medir(an.toFloat(), al)
                    with(densidad) { Image(hoja.asImageBitmap(), "Página ${l.pagina + 1}", Modifier.suelta().puesta(an.toFloat(), al).requiredSize(an.toDp(), al.toDp()), contentScale = ContentScale.FillBounds) }
                }
            }
        }
    }
}

/** Deja que la página sea más grande que la pantalla sin centrarla: se coloca desde la esquina. */
private fun Modifier.suelta() = layout { pieza, limites ->
    val p = pieza.measure(Constraints())
    layout(limites.maxWidth, limites.maxHeight) { p.place(0, 0) }
}

private suspend fun SnapshotStateMap<Pair<Int, Int>, Bitmap>.pedir(estado: Estado, pagina: Int, ancho: Int) {
    val l = estado.leyendo ?: return
    if (pagina to ancho in this) return
    withContext(Dispatchers.Default) { l.documento.dibujar(pagina, ancho) }?.let { put(pagina to ancho, it) }
}

/** Línea de encima del lector: qué se lee y por qué página se va. */
@Composable
fun CabeceraLector(estado: Estado, modifier: Modifier = Modifier) {
    val l = estado.leyendo ?: return
    val c = LocalColores.current
    Row(modifier, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Texto(l.juego.titulo, 16f, Modifier.weight(1f), peso = 600, lineas = 1)
        Texto("${l.pagina + 1} de ${l.documento.paginas}", 15f, color = c.mu, peso = 600, lineas = 1)
    }
}

/** Minutos jugados cada día. El de hoy, con el color de acento. */
@Composable
fun Barras(estado: Estado, modifier: Modifier = Modifier) {
    val c = LocalColores.current
    val hoy = LocalDate.now()
    val dias = estado.diario.ultimos(if (estado.periodo == 30) 30 else 7, hoy)
    val tope = dias.maxOf { it.second }.coerceAtLeast(30)
    val semana = dias.size == 7
    Row(modifier, Arrangement.spacedBy(if (semana) 10.dp else 3.dp), Alignment.Bottom) {
        dias.forEach { (d, m) ->
            Column(Modifier.weight(1f).fillMaxHeight(), Arrangement.spacedBy(6.dp, Alignment.Bottom), Alignment.CenterHorizontally) {
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), Alignment.BottomCenter) {
                    val alto = (maxHeight - 24.dp) * (m.toFloat() / tope)
                    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
                        if (semana && m > 0) Texto(if (m < 60) "$m" else "${m / 60}:${(m % 60).toString().padStart(2, '0')}", 13f, color = c.mu, peso = 600, lineas = 1)
                        Box(Modifier.fillMaxWidth().height(alto).background(if (d == hoy) c.ac else c.fg.copy(alpha = .55f), esquina(if (semana) 5 else 2)))
                    }
                }
                Box(Modifier.fillMaxWidth().height(2.dp).background(c.ln))
                if (semana) Texto(d.dayOfWeek.getDisplayName(Nombre.NARROW, espanol), 13f, color = if (d == hoy) c.fg else c.mu, peso = 600, lineas = 1)
            }
        }
    }
}
