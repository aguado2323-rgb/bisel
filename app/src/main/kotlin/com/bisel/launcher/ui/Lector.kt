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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.mutableStateOf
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
import com.bisel.launcher.Leyendo
import com.bisel.nucleo.Direccion
import com.bisel.nucleo.TextoGuia
import com.bisel.nucleo.Textos
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Página de un manual o de una guía, a todo el ancho. Se recorre con la cruceta, el stick o el dedo. */
@Composable
fun Lector(l: Leyendo, modifier: Modifier = Modifier) {
    val c = LocalColores.current
    val densidad = LocalDensity.current
    BoxWithConstraints(modifier.clipToBounds().background(if (l.documento.esTexto) c.bg else c.s1)) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val ritmo = tween<Float>(LocalEstilo.current.ritmo.milis)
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
            TextoLector(l, w, h, alto)
        } else {
            val hojas = remember(l) { mutableStateMapOf<Pair<Int, Int>, Bitmap>() }
            val forma = hojas.entries.firstOrNull { it.key.first == l.pagina }?.value?.let { it.width.toFloat() / it.height } ?: .7f
            val an = (if (l.tamano == 0) minOf(w, h * forma) else w * l.tamano / 100f).toInt()
            LaunchedEffect(l.pagina, an) {
                hojas.pedir(l, l.pagina, an)
                // La siguiente se deja lista para que pasar sea inmediato.
                hojas.pedir(l, l.pagina + 1, an)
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

private suspend fun SnapshotStateMap<Pair<Int, Int>, Bitmap>.pedir(l: Leyendo, pagina: Int, ancho: Int) {
    if (pagina to ancho in this) return
    withContext(Dispatchers.Default) { l.documento.dibujar(pagina, ancho) }?.let { put(pagina to ancho, it) }
}

/** Una guía de texto, sin nada más: párrafos con la letra de Bisel, y los mapas y tablas tal como se dibujaron. */
@Composable
private fun TextoLector(l: Leyendo, w: Float, h: Float, suave: Float) {
    val c = LocalColores.current
    val densidad = LocalDensity.current
    val grande = LocalGrande.current
    // Un renglón demasiado largo cuesta de seguir.
    val hoja = with(densidad) { minOf(w, 760.dp.toPx()) }
    val util = with(densidad) { hoja - 28.dp.toPx() }
    val letra = (17f * maxOf(l.tamano, 75) / 100f).coerceAtLeast(14f)
    val bloques = remember(l, l.pagina) { TextoGuia.bloques(l.documento.texto(l.pagina)) }
    var altoTexto by remember(l, l.pagina, l.tamano) { mutableFloatStateOf(0f) }
    // Con el dedo la página va pegada a él; con el mando, llega con suavidad.
    var conDedo by remember(l) { mutableStateOf(false) }
    val tacto = Modifier.fillMaxSize()
        .pointerInput(l) { detectTapGestures { p -> conDedo = false; l.pantalla(if (p.x < size.width / 3f) -1 else 1) } }
        .pointerInput(l) {
            var y = 0f; var x = 0f; var deMas = 0f; var hecho = false
            detectDragGestures(onDragStart = { y = 0f; x = 0f; deMas = 0f; hecho = false; conDedo = true }, onDragEnd = { conDedo = false }, onDragCancel = { conDedo = false }) { _, d ->
                y += d.y; x += d.x
                if (hecho) return@detectDragGestures
                if (l.arrastrar(-d.y / size.height)) deMas = 0f else deMas += d.y
                // Al llegar al final hay que seguir tirando para pasar de página: una vez por gesto.
                if (abs(deMas) > size.height * .16f) { hecho = l.pasar(if (deMas < 0) 1 else -1); if (hecho && deMas > 0) l.alFinal(); deMas = 0f }
                else if (abs(x) > size.width * .3f && abs(x) > abs(y) * 2) hecho = l.pasar(if (x < 0) 1 else -1)
            }
        }
    Box(tacto, Alignment.TopCenter) {
        Column(
            Modifier.suelta().graphicsLayer { translationX = (w - hoja) / 2; translationY = if (altoTexto > h) -(altoTexto - h) * (if (conDedo) l.alto else suave) else 0f }
                .width(with(densidad) { hoja.toDp() }).onSizeChanged { l.vecesAncho = 1f; l.vecesAlto = it.height / h; altoTexto = it.height.toFloat() }.padding(horizontal = 14.dp, vertical = if (grande) 16.dp else 12.dp),
            Arrangement.spacedBy(16.dp)
        ) {
            bloques.forEach { b ->
                if (!b.fijo) Texto(Textos.tal(b.texto), letra, Modifier.fillMaxWidth(), alto = 1.45f)
                else {
                    val columnas = b.texto.lineSequence().maxOf { it.length }.coerceIn(1, 100)
                    // La letra fija mide seis décimas de su alto. Los mapas nunca van más grandes que el texto.
                    val cabe = with(densidad) { (util / columnas / .605f).toSp() }
                    val tam = if (cabe.value > letra) letra.sp else cabe
                    BasicText(b.texto, style = TextStyle(color = c.fg, fontSize = tam, lineHeight = tam * 1.25f, fontFamily = FontFamily.Monospace))
                }
            }
        }
    }
}
