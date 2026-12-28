package com.bisel.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import android.view.Display
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.rememberUpdatedState
import com.bisel.launcher.CambioArte
import com.bisel.launcher.Estado
import com.bisel.launcher.Ritmo
import com.bisel.launcher.navegacion.Rumbo
import com.bisel.launcher.Tema
import com.bisel.launcher.Vista
import com.bisel.nucleo.Arte
import com.bisel.nucleo.Juego
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

// Lo que se mueve: pulsar, entrar en una vista, pasar de un juego a otro, abrirlo y volver de él. Mover lo elegido por una
// lista se repite cien veces y casi no se anima: estorbaría. Con la cruceta mantenida, el arte y el título tampoco.

/** Llega deprisa y se posa despacio. Para lo que cruza la pantalla. */
internal val POSARSE = CubicBezierEasing(.16f, 1f, .3f, 1f)

/** Arranca con peso y se posa despacio. Para el arte que pasa de una pantalla a la otra. */
private val CRUZAR = CubicBezierEasing(.5f, .05f, .12f, 1f)

/** El botón A sobre lo elegido: se hunde un poco y vuelve. */
class Pulso(private val pulsadas: () -> Int) {
    val vez: Int get() = pulsadas()
    val paso = Animatable(0f)
}

/** Nulo en las muestras de Ajustes: ahí nadie pulsa. */
val LocalPulso = staticCompositionLocalOf<Pulso?> { null }

@Composable
fun recordarPulso(ritmo: Ritmo, pulsadas: () -> Int): Pulso {
    val p = remember { Pulso(pulsadas) }
    val r by rememberUpdatedState(ritmo)
    LaunchedEffect(p) {
        snapshotFlow { p.vez }.drop(1).collectLatest {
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
    if (LocalEstilo.current.reducido) return this
    val antes = remember(p) { Snapshot.withoutReadObservation { p.vez } }
    return graphicsLayer {
        if (p.vez != antes) {
            val s = 1f - cuanto * p.paso.value
            scaleX = s
            scaleY = s
        }
    }
}

/** Un impulso breve al activarse, no al aparecer ya activo ni al quitarlo. */
@Composable
fun Modifier.impulso(activa: Boolean): Modifier {
    val reducido = LocalEstilo.current.reducido
    val r = LocalEstilo.current.ritmo
    val paso = remember { Animatable(0f) }
    var antes by remember { mutableStateOf(activa) }
    LaunchedEffect(activa) {
        val salta = activa && !antes && r.milis > 0 && !reducido
        antes = activa
        if (!salta) return@LaunchedEffect paso.snapTo(0f)
        paso.animateTo(1f, tween(r.hasta(70), easing = LinearEasing))
        paso.animateTo(0f, tween(r.hasta(140), easing = FastOutSlowInEasing))
    }
    return graphicsLayer { val s = 1f + .04f * paso.value; scaleX = s; scaleY = s }
}

/** Dónde está cada cosa que puede abrir un juego en esta pantalla, y su arte. Se mide al preguntarlo: puede estar moviéndose. */
class Lugares {
    private val elegidos = LinkedHashMap<Any, LayoutCoordinates>()
    private val fijos = LinkedHashMap<Any, LayoutCoordinates>()

    fun pon(quien: Any, donde: LayoutCoordinates, fijo: Boolean) { (if (fijo) fijos else elegidos)[quien] = donde }
    fun quita(quien: Any) { elegidos -= quien; fijos -= quien }

    private fun LayoutCoordinates.sitio() = takeIf { it.isAttached }?.boundsInRoot()?.takeIf { it.width > 1f && it.height > 1f }

    /** El botón de jugar si está a la vista; si no, lo último que se ha elegido. */
    val salida: Rect? get() = (fijos.values.lastOrNull() ?: elegidos.values.lastOrNull())?.sitio()

    /** El último arte que se ha visto en grande en esta pantalla y de qué juego es. */
    internal var visto: Pair<String, ArteListo>? = null
    internal var marco: LayoutCoordinates? = null
    /** El de los juegos de al lado, cargado de antemano. */
    internal val listos = HashMap<String, ArteListo>()

    /** Dónde está el arte grande, si lo hay ahora. */
    val arte: Rect? get() = marco?.sitio()

    /** Cómo están llegando las piezas de lo que se ve. */
    internal var llegada: Llegada? = null
}

val LocalLugares = staticCompositionLocalOf { Lugares() }

/** Apunta dónde está mientras se vea. [fijo]: vale aunque no esté elegido, como el botón de jugar. */
@Composable
fun Modifier.lugar(fijo: Boolean = false): Modifier {
    val l = LocalLugares.current
    val yo = remember { Any() }
    DisposableEffect(l) { onDispose { l.quita(yo) } }
    return onGloballyPositioned { l.pon(yo, it, fijo) }
}

/** El reloj de una vista en la que se acaba de entrar: sus piezas llegan una detrás de otra. Solo con la transición en cascada. */
class Llegada(
    private val ritmo: Ritmo,
    /** Por qué lado llegan si se viene de una vista del mismo nivel; con cero, desde abajo. */ val lado: Int,
    /** Se entra más adentro, en vez de volver. */ val entra: Boolean,
    /** Lo que ya estaba puesto al encender no llega: está. */ val empieza: Boolean
) {
    /** Una carátula o cualquier otra cosa que llega en su turno. Si su imagen aún se está cargando, se la espera: si no, saldrían todas a la vez al acabar de cargar. */
    class Pieza { internal var faltan = 0 }

    private var ahora by mutableFloatStateOf(0f)
    private var llegado by mutableStateOf(!empieza)
    private val piezas = HashMap<Int, Pieza>()
    private val salidas = mutableStateMapOf<Int, Float>()

    fun pieza(orden: Int): Pieza = piezas.getOrPut(orden) { Pieza() }

    /** Cuántas veces se ha pedido que lleguen otra vez. */
    var vez by mutableIntStateOf(0)
        private set
    private var espera = 0

    /** Al volver de un juego, las piezas llegan otra vez mientras su arte se aparta. */
    fun otra(tras: Int) { espera = tras; vez++ }

    internal suspend fun corre() {
        val escala = (currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f) * ritmo.milis / Ritmo.NORMAL.milis
        if (escala <= 0f) { llegado = true; return }
        ahora = 0f
        salidas.clear()
        llegado = false
        if (espera > 0) delay(espera.toLong())
        var antes = withFrameNanos { it }
        var sigue = 0
        var turno = ESPERA
        while (true) {
            val t = withFrameNanos { it }
            // Un fotograma que tarda, como el primero de una lista llena, no se come el movimiento.
            val tramo = ((t - antes) / 1e6f).coerceAtMost(50f) / escala
            antes = t
            ahora += tramo
            val n = (piezas.keys.maxOrNull() ?: -1) + 1
            val salto = (REPARTO / (n - 1).coerceAtLeast(1)).coerceIn(SALTO_CORTO, SALTO)
            while (sigue < n && turno <= ahora) {
                if ((piezas[sigue]?.faltan ?: 0) > 0 && ahora < LIMITE && ahora - turno < PACIENCIA) break
                val sale = maxOf(turno, ahora - tramo)
                salidas[sigue++] = sale
                turno = sale + salto
            }
            if (sigue >= n && ahora >= FIN && ahora - turno >= LLEGA) break
        }
        llegado = true
    }

    private fun hecho(desde: Float) = POSARSE.transform(((ahora - desde) / LLEGA).coerceIn(0f, 1f))

    /** De 0 a 1, cuánto ha llegado la carátula número [orden]. */
    fun turno(orden: Int): Float = if (llegado) 1f else salidas[orden]?.let(::hecho) ?: 0f

    /** Lo mismo con las piezas de una ficha, que son pocas y no esperan a nada. */
    fun paso(orden: Int, de: Int): Float = if (llegado) 1f else hecho(ESPERA + orden.coerceIn(0, (de - 1).coerceAtLeast(0)) * SALTO_TEXTO)

    private companion object {
        // En milisegundos con la velocidad normal.
        const val ESPERA = 50f
        const val LLEGA = 340f
        /** Entre una carátula y la siguiente. Con muchas a la vista, menos, para que la última no se haga esperar. */
        const val SALTO = 45f
        const val SALTO_CORTO = 18f
        const val REPARTO = 520f
        const val SALTO_TEXTO = 45f
        const val FIN = ESPERA + SALTO_TEXTO * 6 + LLEGA
        /** Cuánto se espera a una imagen que tarda, y a todas juntas. */
        const val PACIENCIA = 300f
        const val LIMITE = 1_200f
    }
}

/** Nulo si lo que se ve no llega en cascada. */
val LocalLlegada = staticCompositionLocalOf<Llegada?> { null }

/** Una pieza de la ficha o un título: llega a su sitio desde [sube] más abajo, detrás de la anterior. */
@Composable
fun Modifier.llega(orden: Int, de: Int, sube: Dp): Modifier {
    val l = LocalLlegada.current ?: return this
    return graphicsLayer {
        val p = l.paso(orden, de)
        // Sin capa aparte: recortaría el resplandor de lo elegido mientras aparece.
        compositingStrategy = CompositingStrategy.ModulateAlpha
        alpha = p
        if (l.lado == 0) translationY = sube.toPx() * (1f - p) else translationX = l.lado * sube.toPx() * 2 * (1f - p)
    }
}

/**
 * Para lo que se mueve sin parar: llama a [paso] como mucho [porSegundo] veces por segundo, siempre con un fotograma. Entre una y otra
 * no pide ninguno: en una pantalla de 120 Hz, esperar al siguiente sin dibujar despertaría a la consola el doble o el cuádruple de veces.
 */
internal suspend fun cadencia(porSegundo: Int, paso: (Long) -> Unit) {
    val tramo = 1_000_000_000L / porSegundo
    var antes = 0L
    while (true) {
        // Un fotograma puede llegar un poco antes de lo justo.
        withFrameNanos { t -> if (t - antes >= tramo - 3_000_000L) { antes = t; paso(t) } }
        delay(tramo * 55 / 100 / 1_000_000)
    }
}

/**
 * Lo que va tan borroso que no se nota: se dibuja [veces] más pequeño y se agranda. Difuminar cuesta según lo que mida, así que a un
 * cuarto de tamaño es dieciséis veces menos.
 */
internal fun Modifier.enPequeno(veces: Int): Modifier = layout { m, c ->
    val w = c.maxWidth
    val h = c.maxHeight
    val p = m.measure(Constraints.fixed((w + veces - 1) / veces, (h + veces - 1) / veces))
    layout(w, h) { p.placeWithLayer(0, 0) { transformOrigin = TransformOrigin(0f, 0f); scaleX = veces.toFloat(); scaleY = veces.toFloat() } }
}

private val LocalPieza = staticCompositionLocalOf<Llegada.Pieza?> { null }

/** Una carátula: llega cuando la anterior ya ha salido y su imagen está cargada. El contenido tiene que ponerse el modificador que recibe. */
@Composable
fun EnSuTurno(orden: Int, encoge: Float = 0f, contenido: @Composable (Modifier) -> Unit) {
    val l = LocalLlegada.current ?: return contenido(Modifier)
    val pieza = remember(l, orden) { l.pieza(orden) }
    CompositionLocalProvider(LocalPieza provides pieza) {
        contenido(Modifier.graphicsLayer {
            val p = l.turno(orden)
            val falta = 1f - p
            compositingStrategy = CompositingStrategy.ModulateAlpha
            alpha = p
            if (l.lado == 0) translationY = size.height * .4f * falta else translationX = l.lado * size.width * .4f * falta
            scaleX = 1f - encoge * falta
            scaleY = scaleX
        })
    }
}

/** Lo que va dentro de una carátula y aún no está listo: no le toca hasta que lo esté. */
@Composable
fun Falta(lista: Boolean) {
    val p = LocalPieza.current ?: return
    if (!lista) DisposableEffect(p) { p.faltan++; onDispose { p.faltan-- } }
}

val LocalRumbo = staticCompositionLocalOf { Rumbo() }

/** Lo que se tarda en empujar el arte. Los títulos van con él. */
internal val Ritmo.empujar: Int get() = milis * 12 / 7

/** El título de lo elegido entra del lado hacia el que se va, a la vez que su arte. */
@Composable
fun Modifier.asoma(clave: Any?): Modifier {
    val a = LocalEstilo.current
    if (a.cambioArte != CambioArte.EMPUJAR || a.ritmo.milis == 0) return this
    val rumbo = LocalRumbo.current
    val primera = remember { booleanArrayOf(true) }
    val paso = remember(clave) { Animatable(if (primera[0] || rumbo.corre) 1f else 0f).also { primera[0] = false } }
    LaunchedEffect(paso) { paso.animateTo(1f, tween(a.ritmo.empujar, easing = POSARSE)) }
    return graphicsLayer {
        compositingStrategy = CompositingStrategy.ModulateAlpha
        alpha = paso.value
        translationX = rumbo.lado * 64.dp.toPx() * (1f - paso.value)
    }
}

/** Deja cargado el arte de los juegos de al lado, para que al pasar a ellos se mueva al momento. No se ve. */
@Composable
fun Vecinos(estado: Estado, v: Vista) {
    val a = LocalEstilo.current
    if (LocalPulso.current == null || a.ritmo.milis == 0 || estado.sesion != null || v !is Vista.Ficha && (a.tema == Tema.VITRINA || a.tema == Tema.TIPOGRAFICO)) return
    val lista by produceState(emptyList<Juego>(), v, estado.cursor) { delay(260); value = estado.alLado(v) }
    val lugares = LocalLugares.current
    lista.forEach { j ->
        key(j.id) {
            DisposableEffect(lugares) { onDispose { lugares.listos -= j.id } }
            ImagenJuego(j, Arte.FONDO, Modifier.fillMaxSize().drawWithContent { }, grande = true, alTener = { lugares.listos[j.id] = it })
        }
    }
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

/** Abrir un juego y volver de él no pueden esperar a que se cargue su arte: se vería un instante en negro. */
internal object Recuerdo {
    /** El arte del juego que se ha abierto y de cuál es, hasta que se vuelve. */
    var abierto: Pair<String, ArteListo>? = null
    /** Al abrirlo, el arte pasó de una pantalla a la otra: al volver, regresa. */
    var cruzado = false
}

internal fun Pair<String, ArteListo>?.de(j: Juego): ArteListo? = this?.takeIf { it.first == j.id && !it.second.imagen.isRecycled }?.second

/** Una imagen que ya está en la memoria, desde el primer fotograma. */
@Composable
internal fun EnElActo(arte: ArteListo, modifier: Modifier, foco: Float? = null) {
    val imagen = remember(arte) { arte.imagen.asImageBitmap() }
    Box(modifier.drawBehind { pinta(imagen, size.toRect(), arte.entera, arte.sesgoEn(size.width / size.height, foco)) })
}

/** La imagen llenando [r], o entera dentro de él. Lo que no cabe se recorta, más por un lado que por el otro según [sesgo]. */
private fun DrawScope.pinta(imagen: ImageBitmap, r: Rect, entera: Boolean, sesgo: Float) {
    if (r.width < 1f || r.height < 1f || imagen.width == 0 || imagen.height == 0) return
    val x = r.width / imagen.width
    val y = r.height / imagen.height
    val s = if (entera) minOf(x, y) else maxOf(x, y)
    clipRect(r.left, r.top, r.right, r.bottom) {
        withTransform({ translate(r.left + (r.width - imagen.width * s) / 2 * (1 + sesgo), r.top + (r.height - imagen.height * s) / 2); scale(s, s, Offset.Zero) }) { drawImage(imagen) }
    }
}

/**
 * Al jugar, el arte crece desde lo que se ha pulsado hasta llenar la pantalla. Si se ha pulsado en la otra pantalla, da un
 * paso adelante. Después sigue acercándose muy despacio hasta que el emulador aparece.
 */
@Composable
fun Abriendo(juego: Juego) {
    val c = LocalColores.current
    val a = LocalEstilo.current
    val t = a.abrir
    val lugares = LocalLugares.current
    val desde = remember { if (t == 0) null else lugares.salida }
    // Casi siempre es el que se está viendo detrás.
    val ya = remember { lugares.visto.de(juego) }
    var hay by remember { mutableStateOf(if (ya != null) true else null) }
    val ve = remember { Animatable(0f) }
    val paso = remember { Animatable(0f) }
    val zoom = remember { Animatable(1f) }
    val letras = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        Recuerdo.abierto = if (ya != null && t > 0) juego.id to ya else null
        // Lo que se ha pulsado se hunde antes de que el arte lo tape.
        // Sin animaciones se dice en el acto qué se está abriendo, y el arte sale en cuanto está.
        if (t == 0) { letras.snapTo(1f); ve.snapTo(1f); return@LaunchedEffect }
        delay(60)
        // Hasta que el arte no está cargado se queda la interfaz: si no, lo que crecería sería un recuadro negro.
        val listo = withTimeoutOrNull(900) { snapshotFlow { hay }.filterNotNull().first() } == true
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
    val a = LocalEstilo.current
    val t = a.abrir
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

// Con dos pantallas, el arte pasa de una a la otra

/** Las dos pantallas puestas como en la consola, una encima de otra. Lo que pasa de una a otra se calcula una vez, en puntos de la de arriba. */
internal object Mesa {
    class Sitio(val lugares: Lugares, val medida: Size)
    val sitios = HashMap<Int, Sitio>()

    private fun marco(pantalla: Int): Rect? {
        val arriba = sitios[Display.DEFAULT_DISPLAY]?.medida ?: return null
        if (pantalla == Display.DEFAULT_DISPLAY) return arriba.toRect()
        val m = sitios[pantalla]?.medida ?: return null
        // En la Thor, la de abajo mide de alto el 88 % de la de arriba. En medio está la bisagra.
        val alto = arriba.height * .88f
        val ancho = alto * m.width / m.height
        return Rect(Offset((arriba.width - ancho) / 2, arriba.height * 1.1f), Size(ancho, alto))
    }

    /** Dónde cae en la mesa ese trozo de esa pantalla. Sin él, la pantalla entera. */
    fun enLaMesa(pantalla: Int, r: Rect?): Rect? {
        val m = marco(pantalla) ?: return null
        if (r == null) return m
        val k = m.width / (sitios[pantalla] ?: return null).medida.width
        return Rect(m.left + r.left * k, m.top + r.top * k, m.left + r.right * k, m.top + r.bottom * k)
    }

    /** Lo mismo al revés: dónde hay que dibujarlo en esa pantalla. Casi siempre se sale de ella. */
    fun enPantalla(pantalla: Int, r: Rect): Rect? {
        val m = marco(pantalla) ?: return null
        val k = (sitios[pantalla] ?: return null).medida.width / m.width
        return Rect((r.left - m.left) * k, (r.top - m.top) * k, (r.right - m.left) * k, (r.bottom - m.top) * k)
    }
}

/** Una sola imagen que pasa de la pantalla [de] a la pantalla [a]. La dibujan las dos a la vez, cada una el trozo que le toca. */
internal class Cruce private constructor(val juego: Juego, private val arte: ArteListo, val de: Int, val a: Int, /** Se abre el juego; si no, se vuelve de él. */ val ida: Boolean) {
    /** De 0 a 1. Lo mueve la pantalla en la que se juega. */
    val paso = Animatable(0f)
    private val imagen = arte.imagen.asImageBitmap()
    private var desde = Rect.Zero
    private var hasta = Rect.Zero

    /** De dónde sale y adónde llega. Al volver se mide otra vez al empezar: la otra pantalla aún se estaba colocando. */
    fun mide(): Boolean {
        desde = Mesa.enLaMesa(de, if (ida) Mesa.sitios[de]?.lugares?.arte else null) ?: return false
        hasta = Mesa.enLaMesa(a, if (ida) null else Mesa.sitios[a]?.lugares?.arte) ?: return false
        return true
    }

    fun dibuja(d: DrawScope, pantalla: Int) {
        val p = paso.value
        val r = Mesa.enPantalla(pantalla, lerp(desde, hasta, p)) ?: return
        if (r.bottom <= 0f || r.top >= d.size.height) return
        val antes = arte.sesgoEn(desde.width / desde.height)
        d.pinta(imagen, r, arte.entera, antes + (arte.sesgoEn(hasta.width / hasta.height) - antes) * p)
    }

    companion object {
        private fun otra(pantalla: Int) = Mesa.sitios.keys.firstOrNull { it != pantalla }

        /** Nulo si la otra pantalla no está enseñando el arte de ese juego: entonces no hay nada que pase a esta. */
        fun abrir(juego: Juego, pantalla: Int): Cruce? {
            val otra = otra(pantalla) ?: return null
            val l = Mesa.sitios[otra]?.lugares ?: return null
            val arte = l.visto.de(juego)?.takeIf { l.arte != null } ?: return null
            return Cruce(juego, arte, otra, pantalla, true).takeIf { it.mide() }?.also { Recuerdo.abierto = juego.id to arte }
        }

        fun volver(juego: Juego, pantalla: Int): Cruce? {
            if (!Recuerdo.cruzado) return null
            val arte = Recuerdo.abierto.de(juego) ?: return null
            return Cruce(juego, arte, pantalla, otra(pantalla) ?: return null, false).takeIf { it.mide() }
        }
    }
}

/** Al jugar, en la pantalla del juego: el arte llega de la otra y la llena. */
@Composable
internal fun Llegando(cruce: Cruce, pantalla: Int) {
    val c = LocalColores.current
    val r = LocalEstilo.current.ritmo
    val zoom = remember { Animatable(1f) }
    val letras = remember { Animatable(0f) }
    LaunchedEffect(cruce) {
        // Lo que se ha pulsado empieza a hundirse antes de que el arte se mueva.
        delay(40)
        launch { delay(r.cruzar * 3L / 5); letras.animateTo(1f, tween(r.hasta(180))) }
        cruce.paso.animateTo(1f, tween(r.cruzar, easing = CRUZAR))
        zoom.animateTo(1.03f, tween(3_000, easing = LinearEasing))
    }
    Box(Modifier.fillMaxSize().drawBehind { drawRect(c.bg.copy(alpha = cruce.paso.value)) }) {
        Box(Modifier.fillMaxSize().graphicsLayer { scaleX = zoom.value; scaleY = zoom.value }.drawBehind { cruce.dibuja(this, pantalla) })
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = letras.value }.background(Brush.verticalGradient(.55f to Color.Transparent, 1f to c.bg.copy(alpha = .92f)))) {
            Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 40.dp, vertical = 34.dp), Arrangement.spacedBy(4.dp)) {
                Texto("Abriendo", 17f, color = c.fg.copy(alpha = .8f), peso = 600)
                Titular(cruce.juego.titulo, if (cruce.juego.titulo.length > 26) 30f else 40f, lineas = 2)
            }
        }
    }
}

/** Al jugar, en la otra pantalla: el arte se va y queda a oscuras hasta que sale lo que acompaña al juego. */
@Composable
internal fun Dejando(cruce: Cruce, pantalla: Int, jugando: Boolean) {
    val c = LocalColores.current
    val r = LocalEstilo.current.ritmo
    // El título y lo que oscurece el arte se van en un momento, sin salto.
    val ve = remember { Animatable(0f) }
    LaunchedEffect(jugando) { if (jugando) ve.animateTo(0f, tween(r.hasta(220))) else ve.animateTo(1f, tween(r.hasta(90), easing = LinearEasing)) }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = ve.value }.drawBehind { drawRect(c.bg); cruce.dibuja(this, pantalla) })
}

/** Al volver, en la pantalla del juego: el arte regresa a la otra y las piezas de la ficha llegan mientras se aparta. */
@Composable
internal fun Volviendo(cruce: Cruce, pantalla: Int, alAcabar: () -> Unit) {
    val c = LocalColores.current
    val r = LocalEstilo.current.ritmo
    val lugares = LocalLugares.current
    LaunchedEffect(cruce) {
        // Entero mientras el juego se va: se reconoce, y a lo de debajo le da tiempo a colocarse.
        delay(240)
        cruce.mide()
        lugares.llegada?.otra(r.cruzar / 5)
        cruce.paso.animateTo(1f, tween(r.cruzar, easing = CRUZAR))
        // La otra pantalla aún tiene que descubrir la suya.
        delay(r.hasta(200) + 60L)
        Recuerdo.abierto = null
        alAcabar()
    }
    Box(Modifier.fillMaxSize().drawBehind { drawRect(c.bg.copy(alpha = 1f - cruce.paso.value)); cruce.dibuja(this, pantalla) })
}

/** Al volver, en la otra pantalla: el arte llega y se queda donde está siempre. */
@Composable
internal fun Recogiendo(cruce: Cruce, pantalla: Int) {
    val c = LocalColores.current
    val r = LocalEstilo.current.ritmo
    // A oscuras desde el primer momento: debajo ya está el arte, y se vería dos veces.
    val ve = remember { Animatable(1f) }
    LaunchedEffect(cruce) {
        snapshotFlow { cruce.paso.value >= 1f }.first { it }
        ve.animateTo(0f, tween(r.hasta(200)))
    }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = ve.value }.drawBehind { drawRect(c.bg); if (cruce.paso.value > 0f) cruce.dibuja(this, pantalla) })
}
