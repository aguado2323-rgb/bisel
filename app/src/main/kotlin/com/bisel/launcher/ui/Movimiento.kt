package com.bisel.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bisel.launcher.Estado
import com.bisel.nucleo.Arte
import com.bisel.nucleo.Juego
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

// Lo que se mueve en momentos contados: pulsar, abrir un juego y volver de él. Lo que se repite cien veces, como pasar de
// una carátula a otra, casi no se anima: estorbaría.

/** Llega deprisa y se posa despacio. Para lo que cruza la pantalla. */
private val POSARSE = CubicBezierEasing(.16f, 1f, .3f, 1f)

/** El botón A sobre lo elegido: se hunde un poco y vuelve. */
class Pulso(private val estado: Estado) {
    val vez: Int get() = estado.pulsacion
    val paso = Animatable(0f)
}

/** Nulo en las muestras de Ajustes: ahí nadie pulsa. */
val LocalPulso = staticCompositionLocalOf<Pulso?> { null }

@Composable
fun recordarPulso(estado: Estado): Pulso {
    val p = remember(estado) { Pulso(estado) }
    LaunchedEffect(p) {
        snapshotFlow { estado.pulsacion }.drop(1).collectLatest {
            val r = estado.ajustes.ritmo
            if (r.milis == 0) return@collectLatest p.paso.snapTo(0f)
            p.paso.animateTo(1f, tween(r.hasta(60), easing = LinearEasing))
            p.paso.animateTo(0f, tween(r.hasta(120), easing = FastOutSlowInEasing))
        }
    }
    return p
}

/** Se hunde con la siguiente pulsación. Solo para lo que está elegido: lo que aparece después de pulsar se queda quieto. */
@Composable
fun Modifier.hunde(cuanto: Float): Modifier {
    val p = LocalPulso.current ?: return this
    val antes = remember(p) { Snapshot.withoutReadObservation { p.vez } }
    return graphicsLayer {
        if (p.vez != antes) {
            val s = 1f - cuanto * p.paso.value
            scaleX = s
            scaleY = s
        }
    }
}

/** Dónde está cada cosa que puede abrir un juego en esta pantalla: de ahí sale su arte y ahí vuelve. */
class Lugares {
    private val elegidos = LinkedHashMap<Any, Rect>()
    private val fijos = LinkedHashMap<Any, Rect>()

    fun pon(quien: Any, donde: Rect, fijo: Boolean) { (if (fijo) fijos else elegidos)[quien] = donde }
    fun quita(quien: Any) { elegidos -= quien; fijos -= quien }

    /** El botón de jugar si está a la vista; si no, lo último que se ha elegido. */
    val salida: Rect? get() = (fijos.values.lastOrNull() ?: elegidos.values.lastOrNull())?.takeIf { it.width > 1f && it.height > 1f }
}

val LocalLugares = staticCompositionLocalOf { Lugares() }

/** Apunta dónde está mientras se vea. [fijo]: vale aunque no esté elegido, como el botón de jugar. */
@Composable
fun Modifier.lugar(fijo: Boolean = false): Modifier {
    val l = LocalLugares.current
    val yo = remember { Any() }
    DisposableEffect(l) { onDispose { l.quita(yo) } }
    return onGloballyPositioned { l.pon(yo, it.boundsInRoot(), fijo) }
}

/** Todo el contenido, entre el tamaño de [desde] y el de la pantalla, sin deformarse: lo que no cabe se recorta. */
private fun Modifier.crece(desde: Rect, radio: Dp, paso: () -> Float): Modifier = drawWithContent {
    val p = paso()
    if (p >= 1f) return@drawWithContent drawContent()
    val r = lerp(desde, size.toRect(), p)
    val s = maxOf(r.width / size.width, r.height / size.height)
    val borde = Path().apply { addRoundRect(RoundRect(r, CornerRadius(radio.toPx() * (1f - p)))) }
    clipPath(borde) {
        withTransform({ translate(r.center.x - size.width * s / 2, r.center.y - size.height * s / 2); scale(s, s, Offset.Zero) }) { this@drawWithContent.drawContent() }
    }
}

/**
 * Arte que ya está en la memoria, de qué juego es y cómo está colocado. Abrir un juego y volver de él no pueden esperar a
 * que se cargue: se vería un instante en negro. En las muestras de Ajustes y en la pantalla pequeña no se apunta.
 */
internal object Recuerdo {
    /** El último que se ha visto en grande. */
    var ultimo: Pair<String, ArteListo>? = null
    /** El del juego que se ha abierto, hasta que se vuelve. */
    var abierto: Pair<String, ArteListo>? = null
}

internal fun Pair<String, ArteListo>?.de(j: Juego): ArteListo? = this?.takeIf { it.first == j.id && !it.second.imagen.isRecycled }?.second

/** Una imagen que ya está en la memoria, desde el primer fotograma. */
@Composable
internal fun EnElActo(arte: ArteListo, modifier: Modifier) =
    Image(remember(arte) { arte.imagen.asImageBitmap() }, null, modifier, BiasAlignment(arte.sesgo, 0f), if (arte.entera) ContentScale.Fit else ContentScale.Crop)

/**
 * Al jugar, el arte crece desde lo que se ha pulsado hasta llenar la pantalla. Si se ha pulsado en la otra pantalla, da un
 * paso adelante. Después sigue acercándose muy despacio hasta que el emulador aparece.
 */
@Composable
fun Abriendo(juego: Juego) {
    val c = LocalColores.current
    val a = LocalAjustes.current
    val t = a.ritmo.abrir
    val lugares = LocalLugares.current
    val desde = remember { if (t == 0) null else lugares.salida }
    // Casi siempre es el que se está viendo detrás.
    val ya = remember { Recuerdo.ultimo.de(juego) }
    var hay by remember { mutableStateOf(if (ya != null) true else null) }
    val ve = remember { Animatable(0f) }
    val paso = remember { Animatable(0f) }
    val zoom = remember { Animatable(1f) }
    val letras = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        Recuerdo.abierto = if (ya != null && t > 0) juego.id to ya else null
        // Lo que se ha pulsado se hunde antes de que el arte lo tape.
        delay(60)
        // Hasta que el arte no está cargado se queda la interfaz: si no, lo que crecería sería un recuadro negro.
        val listo = withTimeoutOrNull(900) { snapshotFlow { hay }.filterNotNull().first() } == true
        if (t == 0) { letras.snapTo(1f); ve.snapTo(1f); return@LaunchedEffect }
        if (!listo) paso.snapTo(1f)
        launch { ve.animateTo(1f, tween(if (desde != null && listo) t / 4 else t / 2, easing = LinearEasing)) }
        launch { delay(t / 3L); letras.animateTo(1f, tween(t / 2)) }
        if (desde != null) paso.animateTo(1f, tween(t, easing = POSARSE)) else zoom.animateTo(PASO, tween(t, easing = POSARSE))
        zoom.animateTo(zoom.value + .03f, tween(3_000, easing = LinearEasing))
    }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = ve.value }.then(if (desde != null) Modifier.crece(desde, a.esquinas.radio.dp) { paso.value } else Modifier).background(c.bg)) {
        val lleno = Modifier.fillMaxSize().graphicsLayer { scaleX = zoom.value; scaleY = zoom.value }
        if (ya != null) EnElActo(ya, lleno)
        else ImagenJuego(juego, Arte.FONDO, lleno, alEstar = { hay = it }, grande = true, alTener = { if (t > 0) Recuerdo.abierto = juego.id to it }) { SinArte(juego) }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(.55f to Color.Transparent, 1f to c.bg.copy(alpha = .92f))))
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 40.dp, vertical = 34.dp).graphicsLayer { alpha = letras.value }, Arrangement.spacedBy(4.dp)) {
            Texto("Abriendo", 17f, color = c.fg.copy(alpha = .8f), peso = 600)
            Titular(juego.titulo, if (juego.titulo.length > 26) 30f else 40f, lineas = 2)
        }
    }
}

/** Cuánto se acerca el arte al abrir un juego desde la otra pantalla. */
private const val PASO = 1.05f

/** Al volver de un juego, su arte se recoge hasta el sitio del que salió. No tapa los botones: se puede seguir pulsando. */
@Composable
fun Volviendo(juego: Juego, alAcabar: () -> Unit) {
    val arte = remember { Recuerdo.abierto.de(juego) } ?: return LaunchedEffect(Unit) { alAcabar() }
    val c = LocalColores.current
    val a = LocalAjustes.current
    val t = a.ritmo.abrir
    val lugares = LocalLugares.current
    var hasta by remember { mutableStateOf<Rect?>(null) }
    val ve = remember { Animatable(1f) }
    val paso = remember { Animatable(1f) }
    val zoom = remember { Animatable(if (lugares.salida == null) PASO else 1f) }
    LaunchedEffect(Unit) {
        // Entero mientras el juego se va: se reconoce, y a lo de debajo le da tiempo a cargar y a colocarse.
        delay(240)
        val h = lugares.salida
        hasta = h
        launch { zoom.animateTo(1f, tween(t, easing = POSARSE)) }
        if (h != null) { launch { delay(t * 3L / 5); ve.animateTo(0f, tween(t * 2 / 5)) }; paso.animateTo(0f, tween(t, easing = POSARSE)) }
        else ve.animateTo(0f, tween(t, easing = FastOutSlowInEasing))
        Recuerdo.abierto = null
        alAcabar()
    }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = ve.value }.then(hasta?.let { h -> Modifier.crece(h, a.esquinas.radio.dp) { paso.value } } ?: Modifier).background(c.bg)) {
        EnElActo(arte, Modifier.fillMaxSize().graphicsLayer { scaleX = zoom.value; scaleY = zoom.value })
    }
}
