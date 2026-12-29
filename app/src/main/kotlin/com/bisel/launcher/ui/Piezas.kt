package com.bisel.launcher.ui

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import com.bisel.nucleo.respuesta.Movimientos
import kotlin.math.roundToInt
import coil.imageLoader
import com.bisel.launcher.aspecto.Oled
import com.bisel.launcher.aspecto.Estilo
import com.bisel.launcher.aspecto.Superficie
import com.bisel.nucleo.Foco
import com.bisel.launcher.Encuadre
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import coil.transform.Transformation
import com.bisel.launcher.Ajustes
import com.bisel.launcher.AppInstalada
import com.bisel.launcher.Caratulas
import com.bisel.launcher.CambioArte
import com.bisel.launcher.Marca
import com.bisel.launcher.R
import com.bisel.launcher.SinHero
import com.bisel.launcher.Sistema
import com.bisel.launcher.Tipografia
import com.bisel.launcher.Transicion
import com.bisel.nucleo.Arte
import com.bisel.nucleo.Consola
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Datos
import com.bisel.nucleo.Desplazamiento
import com.bisel.nucleo.Juego
import com.bisel.nucleo.Zona
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sign
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

val LocalColores = staticCompositionLocalOf { Oled }
val LocalAjustes = staticCompositionLocalOf { Ajustes() }
/** Cómo se ve la pantalla en la que se dibuja. [LocalAjustes] es solo para lo que se enseña. */
val LocalEstilo = staticCompositionLocalOf { Estilo.de(Ajustes(), Superficie(arriba = true, doble = false)) }
/** Al cambiar, se vuelven a dibujar todos los textos. */
val LocalLengua = staticCompositionLocalOf { false }
/** Se está dibujando en la pantalla grande, de 960 puntos, y no en la pequeña. */
val LocalGrande = staticCompositionLocalOf { true }

/** Lo que mide el sitio libre para el dibujo de una consola, arriba a la derecha. Nulo: va detrás de todo. */
val LocalHueco = staticCompositionLocalOf<DpSize?> { null }

private fun BoxScope.enHueco(h: DpSize) = Modifier.align(Alignment.TopEnd).padding(top = 68.dp, end = 40.dp).size(h)

/** Lo que llevan las letras alrededor cuando detrás hay una imagen, para leerse también donde es más clara. */
private val CERCO = 6.dp

/** Redondeo según lo que haya elegido el usuario. */
@Composable
fun esquina(base: Int): RoundedCornerShape = RoundedCornerShape(LocalEstilo.current.radio(base).dp)

private val familias = HashMap<Int, FontFamily>()

/** Archivo es una fuente variable: cada peso se pide una vez y se reutiliza. */
private fun archivo(peso: Int, ancho: Int): FontFamily = familias.getOrPut(peso * 1000 + ancho) {
    FontFamily(Font(R.font.archivo, FontWeight(peso), variationSettings = FontVariation.Settings(FontVariation.weight(peso), FontVariation.width(ancho.toFloat()))))
}

private fun familia(t: Tipografia, peso: Int, ancho: Int): FontFamily = when (t) {
    Tipografia.ARCHIVO -> archivo(peso, ancho)
    Tipografia.ESTRECHA -> archivo(peso, (ancho - 26).coerceAtLeast(62))
    Tipografia.ANCHA -> archivo(peso, (ancho + 15).coerceAtMost(125))
    Tipografia.SISTEMA -> FontFamily.SansSerif
    Tipografia.FIJA -> FontFamily.Monospace
}

/** Lo que ocupan de ancho varios textos de un renglón, en puntos, con la letra que se haya elegido. */
@Composable
fun anchoDe(textos: List<String>, tam: Float, peso: Int): Float {
    val a = LocalEstilo.current
    val d = LocalDensity.current
    val medidor = rememberTextMeasurer()
    val trazo = a.peso(peso)
    return remember(textos, tam, trazo, a.tipografia, d) {
        val estilo = TextStyle(fontSize = tam.sp, fontFamily = familia(a.tipografia, trazo, 100), fontWeight = FontWeight(trazo), fontFeatureSettings = "tnum")
        textos.sumOf { medidor.measure(it, estilo, maxLines = 1, density = d).size.width } / d.density
    }
}

/** Una caja que dice cuánto mide de ancho solo con la letra grande o en la pantalla estrecha, que es cuando algo puede no caber. Medir en cada renglón de una lista sale caro. */
@Composable
fun CajaMedida(modifier: Modifier, alinear: Alignment = Alignment.TopStart, dentro: @Composable androidx.compose.foundation.layout.BoxScope.(ancho: Float) -> Unit) {
    if (LocalEstilo.current.letra <= 100 && LocalGrande.current) Box(modifier, alinear) { dentro(Float.MAX_VALUE) }
    else androidx.compose.foundation.layout.BoxWithConstraints(modifier, alinear) { dentro(if (constraints.hasBoundedWidth) maxWidth.value else Float.MAX_VALUE) }
}

/** Cuánto hay que encoger [textos] para que quepan enteros en [ancho]. Con la letra grande, algo más pequeño se lee mejor que cortado. */
@Composable
fun encoge(textos: List<String>, tam: Float, peso: Int, ancho: Float): Float {
    if (ancho == Float.MAX_VALUE) return 1f
    val dichos = textos.map { com.bisel.nucleo.Textos.de(it) }
    // Una letra menor no ocupa en la misma proporción: se vuelve a medir con el tamaño que ha salido.
    var k = 1f
    repeat(3) { val mide = anchoDe(dichos, tam * k, peso); if (mide > ancho) k = (k * ancho / mide * .99f).coerceIn(.5f, 1f) }
    return k
}

@Composable
fun Texto(
    texto: String,
    tam: Float,
    modifier: Modifier = Modifier,
    color: Color = LocalColores.current.fg,
    peso: Int = 400,
    ancho: Int = 100,
    alto: Float = 1.3f,
    juntar: Float = 0f,
    lineas: Int = Int.MAX_VALUE,
    alinear: TextAlign = TextAlign.Start,
    /** Un cerco difuso del color del fondo, para lo que va sobre una imagen. */
    cerco: Dp = 0.dp
) {
    val a = LocalEstilo.current
    val c = LocalColores.current
    val trazo = a.peso(peso)
    // Lo que va sobre una placa del color del foco lleva el color contrario, y ahí un cerco mancharía.
    val aro = if (cerco > 0.dp || !a.fondo.imagen || color.copy(alpha = 1f).let { it != c.fg && it != c.ac && it != c.mu }) cerco else CERCO
    BasicText(
        text = com.bisel.nucleo.Textos.de(texto),
        modifier = modifier,
        style = TextStyle(
            color = color, fontSize = tam.sp, fontFamily = familia(a.tipografia, trazo, ancho), fontWeight = FontWeight(trazo), lineHeight = (tam * alto).sp,
            letterSpacing = (if (a.tipografia == Tipografia.FIJA) 0f else juntar).em, fontFeatureSettings = "tnum", textAlign = alinear,
            shadow = if (aro > 0.dp) Shadow(c.bg, Offset.Zero, with(LocalDensity.current) { aro.toPx() }) else null
        ),
        maxLines = lineas,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun Titular(texto: String, tam: Float, modifier: Modifier = Modifier, color: Color = LocalColores.current.fg, lineas: Int = 3, alinear: TextAlign = TextAlign.Start, cerco: Dp = 0.dp) =
    Texto(texto, tam * LocalEstilo.current.titulares / 100f, modifier, color, peso = 700, ancho = 108, alto = 1.02f, juntar = -.02f, lineas = lineas, alinear = alinear, cerco = cerco)

/** Lo que hace A sobre lo elegido, con las mismas palabras que el pie. Se lo dice también a quien usa un lector de pantalla. */
val LocalVerbo = compositionLocalOf<String?> { null }

/** Varias cosas que se leen seguidas, cada una en su idioma. */
fun leido(vararg trozos: String): String = com.bisel.nucleo.Textos.run { tal(trozos.filter { it.isNotEmpty() }.joinToString(", ") { de(it) }) }

/** La placa de lo que está puesto o abierto. El color del foco nunca se usa para esto: dice dónde está el mando. */
@Composable
fun acentuada(): Color = LocalColores.current.ac.copy(alpha = if (LocalEstilo.current.oscuro) .2f else .16f)

/** Un toque que no roba el foco del mando. Se lee de una vez, sin repetir los textos de dentro. */
@Composable
fun Modifier.toque(etiqueta: String, elegido: Boolean = false, /** Lo que pasa al tocarlo, si no lo dice ya su nombre. */ verbo: String? = if (elegido) LocalVerbo.current else null, alTocar: () -> Unit): Modifier = this
    .semantics(mergeDescendants = true) {
        role = Role.Button
        contentDescription = com.bisel.nucleo.Textos.de(etiqueta)
        selected = elegido
        onClick(verbo?.let(com.bisel.nucleo.Textos::de)) { alTocar(); true }
    }
    .pointerInput(etiqueta, alTocar) { detectTapGestures { alTocar() } }

/**
 * Señala lo seleccionado en carátulas, consolas y botones, con el color, la forma y el grosor que haya
 * elegido el usuario. Siempre ocupa lo mismo, para que nada se mueva al pasar.
 */
@Composable
fun Modifier.marco(elegido: Boolean, radio: Int = 12, /** Los botones no encogen ni se apagan. */ fijo: Boolean = false): Modifier {
    val a = LocalEstilo.current
    val c = LocalColores.current
    val forma = esquina(radio)
    val g = a.grosor.dp
    val dentro = when {
        !elegido -> Modifier
        a.marca == Marca.RELLENO -> Modifier.background(c.se, forma)
        a.marca == Marca.RESPLANDOR -> Modifier.halo(c.se, forma, (6 + a.grosor * 3).dp)
        a.marca == Marca.LINEA -> Modifier.drawBehind {
            val alto = (a.grosor + 1).dp.toPx()
            drawRoundRect(c.se, Offset(size.width * .12f, size.height - alto), Size(size.width * .76f, alto), CornerRadius(alto / 2))
        }
        else -> Modifier.border(g, c.se, forma)
    }.let { if (elegido && !fijo && a.sombra) Modifier.sombra(forma, a.profundidad).then(it) else it }
    return this.then(if (elegido) Modifier.hunde(.025f) else Modifier).then(if (fijo) Modifier else Modifier.presencia(elegido)).then(dentro).padding(3.dp + g).then(if (elegido) Modifier.lugar() else Modifier)
}

/** Lo que no está elegido, más pequeño y más apagado si así se ha pedido. */
@Composable
fun Modifier.presencia(elegido: Boolean, /** En una lista, encoger dejaría cada renglón con un margen distinto. */ encoge: Boolean = true): Modifier {
    val a = LocalEstilo.current
    if ((a.aumento == 0 || !encoge) && a.atenuar == 0) return this
    val rumbo = LocalRumbo.current
    // Solo lo elegido está pendiente de la velocidad: si no, cada cambio volvería a componer toda la lista.
    val paso = if (elegido) rumbo.paso else Snapshot.withoutReadObservation { rumbo.paso }
    val m = remember(a.ritmo) { Movimientos(a.ritmo.milis) }
    val muelle = remember(m, elegido, paso) { (if (elegido) m.foco(paso) else m.focoSale(paso)).let { if (it.salta) snap() else spring(it.amortiguacion, it.rigidez, .001f) } }
    val v by animateFloatAsState(if (elegido) 1f else 0f, muelle, label = "presencia")
    // Lo que crece aparte de lo que se ilumina: corriendo se distingue igual de bien, pero no late a cada paso.
    val crece = if (encoge) a.aumento / 100f else 0f
    val alto by animateFloatAsState(if (elegido) Movimientos.escala(1f + crece, paso) - 1f else 0f, muelle, label = "aumento")
    return this.graphicsLayer {
        val escala = 1f - crece + alto
        scaleX = escala
        scaleY = escala
        alpha = (1f - (1f - v) * a.atenuar / 100f).coerceIn(0f, 1f)
    }
}

/** Lo que el resplandor o la sombra salen de su casilla. Las listas recortan lo que se sale de ellas, así que hay que dejarle ese sitio. */
@Composable
fun sangre(): Dp = LocalEstilo.current.let { if (it.marca == Marca.RESPLANDOR) (8 + it.grosor * 4).dp else if (it.sombra) 12.dp else 0.dp }

/** Dibuja [sangre] más allá de su sitio por los cuatro lados, sin ocupar más. El contenido tiene que llevar ese mismo margen. */
fun Modifier.rebosa(sangre: Dp): Modifier = if (sangre == 0.dp) this else layout { pieza, limites ->
    val m = sangre.roundToPx()
    val p = pieza.measure(Constraints.fixed(limites.maxWidth + m * 2, limites.maxHeight + m * 2))
    layout(limites.maxWidth, limites.maxHeight) { p.place(-m, -m) }
}

/** Lo que asoma en ese margen de lo que hay antes y después se desvanece. Donde la lista empieza o acaba no hace falta. */
fun Modifier.orla(sangre: Dp, largo: Dp, vertical: Boolean, antes: Boolean, despues: Boolean): Modifier {
    if (sangre == 0.dp || !antes && !despues) return this
    val parte = sangre / (largo + sangre * 2)
    return fundido(0f to if (antes) Color.Transparent else Color.Black, parte to Color.Black, 1f - parte to Color.Black, 1f to if (despues) Color.Transparent else Color.Black, vertical = vertical)
}

/** Sombra difusa alrededor de la pieza, como si estuviera 4 dp por encima. Solo por fuera: por dentro ensuciaría lo que es transparente. */
private fun Modifier.sombra(forma: Shape, profundidad: Float): Modifier = drawWithCache {
    val trazo = Path().apply { addOutline(forma.createOutline(size, layoutDirection, this@drawWithCache)) }
    val caida = Path().apply { addPath(trazo, Offset(0f, 2.dp.toPx())) }
    val tinta = Paint().apply { color = Color.Black.copy(alpha = .16f + .36f * profundidad) }.also { it.asFrameworkPaint().maskFilter = BlurMaskFilter((6 + 4 * profundidad).dp.toPx(), BlurMaskFilter.Blur.NORMAL) }
    onDrawBehind { clipPath(trazo, ClipOp.Difference) { drawIntoCanvas { it.drawPath(caida, tinta) } } }
}

/** Luz del color elegido alrededor de la pieza. */
private fun Modifier.halo(color: Color, forma: Shape, radio: Dp): Modifier = drawWithCache {
    val margen = 3.dp.toPx()
    val dentro = Size(size.width - margen * 2, size.height - margen * 2)
    val trazo = Path().apply { addOutline(forma.createOutline(dentro, layoutDirection, this@drawWithCache)); translate(Offset(margen, margen)) }
    val luz = Paint().apply { this.color = color }.also { it.asFrameworkPaint().maskFilter = BlurMaskFilter(radio.toPx(), BlurMaskFilter.Blur.NORMAL) }
    onDrawBehind { drawIntoCanvas { it.drawPath(trazo, luz); it.drawPath(trazo, luz) } }
}

/**
 * Oscurece un poco, o aclara en el tema claro, lo que hay detrás de un texto que va sobre una imagen. Es muy ancho y muy
 * suave para que no se note dónde empieza: lo que remata las letras es su cerco.
 */
fun Modifier.respaldo(fondo: Color, fuerza: Float, aire: Dp): Modifier = if (fuerza <= 0f) this else drawWithCache {
    val a = aire.toPx()
    val forma = Path().apply { addRoundRect(RoundRect(-a, -a * .6f, size.width + a, size.height + a * .6f, CornerRadius(a))) }
    val tinta = Paint().apply { color = fondo.copy(alpha = fuerza) }.also { it.asFrameworkPaint().maskFilter = BlurMaskFilter(a, BlurMaskFilter.Blur.NORMAL) }
    onDrawBehind { drawIntoCanvas { it.drawPath(forma, tinta) } }
}

/** Fondo de un renglón de una lista. [base] es el que tiene cuando no está elegido. */
@Composable
fun Modifier.fila(elegido: Boolean, radio: Int = 9, base: Color = Color.Transparent, /** En los menús no se atenúa nada: hay que poder leerlos. */ atenua: Boolean = true): Modifier {
    val a = LocalEstilo.current
    val c = LocalColores.current
    val forma = esquina(radio)
    // Un renglón va casi de lado a lado: con la mitad ya se nota.
    val m = (if (elegido) this.hunde(.015f) else this).let { if (atenua) it.presencia(elegido, false) else it }
    if (!elegido) return m.background(base, forma)
    return when (a.marca) {
        Marca.AUTOMATICA, Marca.RELLENO -> m.background(c.se, forma)
        Marca.MARCO -> m.background(base, forma).border(a.grosor.dp, c.se, forma)
        Marca.RESPLANDOR -> m.background(Brush.horizontalGradient(listOf(c.se.copy(alpha = .34f), Color.Transparent)), forma)
        Marca.LINEA -> m.background(c.s1, forma).drawBehind { val w = (a.grosor + 2).dp.toPx(); drawRoundRect(c.se, Offset(0f, size.height * .18f), Size(w, size.height * .64f), CornerRadius(w / 2)) }
    }
}

/** Color del texto de un renglón. */
@Composable
fun tintaFila(elegido: Boolean, normal: Color = LocalColores.current.fg): Color {
    val c = LocalColores.current
    return if (!elegido) normal else if (LocalEstilo.current.rellena) c.so else c.fg
}

fun Modifier.fundido(vararg paradas: Pair<Float, Color>, vertical: Boolean = false): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(if (vertical) Brush.verticalGradient(*paradas) else Brush.horizontalGradient(*paradas), blendMode = BlendMode.DstIn)
    }

/** Lo que hay que saber para pedir una imagen de un juego. */
@Composable
private fun candidatas(juego: Juego, arte: Arte, otros: List<Juego>, grande: Boolean = false): State<List<Any>?> {
    val datos = LocalDatos.current
    val sinHero = LocalAjustes.current.sinHero
    val propios = datos(juego)
    return key(juego.id, arte, propios, Caratulas.vuelta, sinHero) {
        produceState<List<Any>?>(null) {
            value = withContext(Dispatchers.IO) {
                val todos = (listOf(juego) + otros.filter { it.id != juego.id }.take(5)).map { j -> j to if (j.id == juego.id) propios else datos(j) }
                // Antes el hero de otro juego de la misma consola que un apaño con el primero.
                todos.flatMap { (j, d) -> Caratulas.candidatas(j, arte, d) } + todos.flatMap { (j, d) ->
                    val portadas = Caratulas.candidatas(j, Arte.PORTADA, d)
                    when {
                        arte == Arte.ICONO || arte == Arte.FONDO && !grande -> portadas
                        arte != Arte.FONDO || sinHero == SinHero.CONSOLA -> emptyList()
                        else -> (if (sinHero == SinHero.CAPTURA) Caratulas.capturas(j, d) else emptyList()) + portadas.map(::Difuminada)
                    }
                }
            }
        }
    }
}

/**
 * Prueba cada imagen posible hasta que una carga. Mientras tanto, o si no hay ninguna, muestra
 * [sustituta]. Con [otros] sigue buscando en más juegos: así una consola enseña arte aunque al
 * primero le falte. [alEstar] avisa cuando ya se ve algo o se sabe que no hay nada.
 */
@Composable
fun ImagenJuego(
    juego: Juego,
    arte: Arte,
    modifier: Modifier = Modifier,
    otros: List<Juego> = emptyList(),
    contentScale: ContentScale = ContentScale.Crop,
    alEstar: (Boolean) -> Unit = {},
    /** Va detrás de todo, a toda pantalla. */
    grande: Boolean = false,
    foco: Float = .5f,
    /** Se queda con la imagen ya cargada. */
    alTener: ((ArteListo) -> Unit)? = null,
    sustituta: @Composable BoxScope.() -> Unit = {}
) {
    val lista by candidatas(juego, arte, otros, grande)
    val a = LocalAjustes.current
    key(juego.id, arte) { Imagenes(lista, modifier, contentScale, arte == Arte.LOGO, .6f, alEstar, if (grande) a.encuadres[juego.id] ?: a.encuadre else null, foco, alTener, sustituta) }
}

/** Imagen de una consola: la elegida, la descargada o el dibujo. */
@Composable
fun DibujoConsola(consola: Consola, arte: Arte, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Fit, foto: Boolean? = null, sustituta: @Composable BoxScope.() -> Unit = {}) {
    val a = LocalAjustes.current
    val lista = Caratulas.candidatas(consola, arte, a, foto ?: (a.imagenConsolas.conFoto))
    key(consola.id, arte, lista, Caratulas.vuelta) { Imagenes(lista, modifier, contentScale, arte == Arte.LOGO, .12f, {}, sustituta = sustituta) }
}

/** Una imagen ya cargada y cómo se había colocado, para volver a dibujarla en el acto. */
class ArteListo(val imagen: Bitmap, val sesgo: Float, val entera: Boolean, /** Cómo se colocaría en un hueco de otra forma y con lo importante en otro punto. */ private val colocar: ((Float, Float?) -> Float)? = null) {
    fun sesgoEn(forma: Float, foco: Float? = null): Float = colocar?.invoke(forma, foco) ?: sesgo
}

/** Recorre [modelos] hasta que uno carga. Nulo: aún no se sabe cuáles hay. */
@Composable
private fun Imagenes(modelos: List<Any>?, modifier: Modifier, contentScale: ContentScale, logo: Boolean, oscuros: Float, alEstar: (Boolean) -> Unit, encuadre: Encuadre? = null, foco: Float = .5f, alTener: ((ArteListo) -> Unit)? = null, sustituta: @Composable BoxScope.() -> Unit) {
    var intento by remember(modelos, Caratulas.vuelta) { mutableIntStateOf(0) }
    var lista by remember(modelos) { mutableStateOf(false) }
    // El título escrito solo sale si no hay imagen o si tarda: si no, al encender se vería todo en letra un momento.
    var tarda by remember(modelos) { mutableStateOf(false) }
    LaunchedEffect(modelos) { delay(300); tarda = true }
    val modelo = modelos?.getOrNull(intento)
    // Una imagen que no cabe a lo ancho: primero se mira dónde está lo importante, y hasta entonces no se enseña.
    var medida by remember { mutableStateOf(IntSize.Zero) }
    val contextoDe = LocalContext.current
    val busca = encuadre == Encuadre.AUTOMATICO && modelo != null && modelo !is Difuminada
    val mirada by produceState(if (busca) miradas[modelo.toString()] else null, modelo, busca) { if (busca && value == null) value = mirar(contextoDe, modelo!!) }
    val colocada = !busca || mirada != null
    val sesgo = mirada?.takeIf { busca && medida.height > 0 }?.let { Foco.sesgo(it.columnas, medida.width.toFloat() / medida.height / it.forma, foco) } ?: encuadre?.sesgo ?: 0f
    val cargada = remember(modelos) { arrayOfNulls<Bitmap>(1) }
    LaunchedEffect(lista, colocada) { if (lista && colocada) { cargada[0]?.let { alTener?.invoke(ArteListo(it, sesgo, encuadre == Encuadre.ENTERO, mirada?.takeIf { busca }?.let { m -> { forma: Float, otro: Float? -> Foco.sesgo(m.columnas, forma / m.forma, otro ?: foco) } })) }; alEstar(true) } }
    val visto by animateFloatAsState(if (lista && colocada) 1f else 0f, tween(if (tarda) LocalEstilo.current.ritmo.hasta(120) else 0), label = "llega")
    Falta(lista && colocada || modelos != null && modelo == null)
    // Una carátula que tarda se pone encima de su título escrito. Un logo no lo taparía.
    val descubierta by remember { androidx.compose.runtime.derivedStateOf { visto < 1f } }
    Box(if (encuadre != null) modifier.onSizeChanged { medida = it } else modifier) {
        if ((!lista || !logo && descubierta) && (tarda || modelos != null && modelo == null)) sustituta()
        if (modelo != null) {
            val contexto = LocalContext.current
            val oscuro = LocalEstilo.current.oscuro
            val pedido = remember(modelo, logo, oscuro) { if (logo) ImageRequest.Builder(contexto).data(modelo).transformations(LogoLegible(oscuro, oscuros)).build() else if (modelo is Difuminada) ImageRequest.Builder(contexto).data(modelo.imagen).size(128).transformations(Difuminar).build() else modelo }
            val entero = encuadre == Encuadre.ENTERO && modelo !is Difuminada
            if (entero) AsyncImage(remember(modelo) { ImageRequest.Builder(contexto).data(modelo).size(128).transformations(Difuminar).build() }, null, Modifier.fillMaxSize().graphicsLayer { alpha = visto }, contentScale = ContentScale.Crop)
            AsyncImage(
                model = pedido, contentDescription = null, modifier = Modifier.fillMaxSize().graphicsLayer { alpha = visto }, contentScale = if (entero) ContentScale.Fit else contentScale,
                alignment = if (logo && contentScale == ContentScale.Inside) Alignment.BottomStart else if (sesgo != 0f) BiasAlignment(sesgo, 0f) else Alignment.Center,
                onSuccess = { cargada[0] = (it.result.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap; lista = true }, onError = { Caratulas.fallo((modelo as? Difuminada)?.imagen ?: modelo); intento++ }
            )
        } else if (modelos != null) LaunchedEffect(modelos) { alEstar(false) }
    }
}

/** Lo que se sabe de una imagen ancha: cuánto hay que ver en cada columna y su proporción. */
private class Mirada(val columnas: FloatArray, val forma: Float)

private val miradas = java.util.concurrent.ConcurrentHashMap<String, Mirada>()

private suspend fun mirar(contexto: android.content.Context, modelo: Any): Mirada = withContext(Dispatchers.Default) {
    runCatching {
        val r = contexto.imageLoader.execute(ImageRequest.Builder(contexto).data(modelo).size(192).allowHardware(false).build())
        val b = (r.drawable as android.graphics.drawable.BitmapDrawable).bitmap
        val alto = (96f * b.height / b.width).roundToInt().coerceIn(1, 200)
        val chica = Bitmap.createScaledBitmap(b, 96, alto, true).let { if (it.config == Bitmap.Config.ARGB_8888) it else it.copy(Bitmap.Config.ARGB_8888, false) }
        val px = IntArray(96 * alto)
        chica.getPixels(px, 0, 96, 0, 0, 96, alto)
        Mirada(Foco.columnas(px, 96, alto), b.width.toFloat() / b.height)
    }.getOrElse { if (it is kotlinx.coroutines.CancellationException) throw it; Mirada(FloatArray(0), 1f) }.also { if (miradas.size > 800) miradas.clear(); miradas[modelo.toString()] = it }
}

/** Una carátula que se enseña muy borrosa, porque estirada a lo ancho no se entendería. */
private data class Difuminada(val imagen: Any)

/** Se reduce a unos pocos puntos y se amplía poco a poco: cuesta mucho menos que un desenfoque. */
private object Difuminar : Transformation {
    override val cacheKey = "difuminada"

    override suspend fun transform(input: Bitmap, size: coil.size.Size): Bitmap {
        var b = Bitmap.createScaledBitmap(input, 5, 6, true)
        for (n in listOf(10, 20, 40, 80, 160)) b = Bitmap.createScaledBitmap(b, n, n * 6 / 5, true)
        return b
    }
}

/**
 * Muchos logos son negros y desaparecerían sobre el tema oscuro, o blancos y lo harían sobre el claro. Si
 * al menos [parte] de sus píxeles no se vería, se les da la vuelta a los grises; los colores no se tocan.
 */
private class LogoLegible(private val oscuro: Boolean, private val parte: Float) : Transformation {
    override val cacheKey = "legible-$oscuro-$parte"

    override suspend fun transform(input: Bitmap, size: coil.size.Size): Bitmap {
        val px = IntArray(input.width * input.height)
        input.getPixels(px, 0, input.width, 0, 0, input.width, input.height)
        fun gris(p: Int): Int { val r = p shr 16 and 255; val g = p shr 8 and 255; val b = p and 255; return if (maxOf(r, g, b) - minOf(r, g, b) < 60) (r + g + b) / 3 else -1 }
        var opacos = 0; var perdidos = 0; var claros = 0
        for (p in px) if (p ushr 24 > 128) {
            opacos++
            val v = gris(p)
            if (v >= 0) if (if (oscuro) v < 110 else v > 170) perdidos++ else if (if (oscuro) v > 170 else v < 110) claros++
        }
        // Sin transparencia es una foto o una placa; con mucho del color contrario, letras con borde: así ya se lee.
        if (opacos > px.size * .93f || perdidos < opacos * parte || claros > opacos * .08f) return input
        for (i in px.indices) { val p = px[i]; if (p ushr 24 > 0 && gris(p).let { it >= 0 && (if (oscuro) it < 170 else it > 90) }) px[i] = p and 0xFF000000.toInt() or (p.inv() and 0xFFFFFF) }
        return Bitmap.createBitmap(px, input.width, input.height, Bitmap.Config.ARGB_8888)
    }
}

/** De quién es la imagen grande: de un juego, buscando si hace falta en [otros], o de una consola con fondo propio. */
class Cuadro(
    val juego: Juego?, val otros: List<Juego> = emptyList(), val consola: Consola? = null,
    /** Hacia dónde se aparta la consola para dejar sitio al título: -1, 0 o 1. */ val lado: Float = 1f,
    /** En qué punto del ancho conviene que caiga lo importante del arte. */ val foco: Float = .5f
) {
    val clave get() = consola?.let { "${it.id}|$lado" } ?: juego?.id
}

@Composable
internal fun ArteDe(q: Cuadro, modifier: Modifier, contentScale: ContentScale = ContentScale.Crop, velo: Boolean = false, alEstar: (Boolean) -> Unit = {}) {
    if (q.consola != null) {
        val elegida = Caratulas.elegidaConsola(q.consola.id, Arte.FONDO)
        if (elegida != null && elegida.extension.lowercase() in listOf("gif", "webp")) { LaunchedEffect(elegida) { alEstar(true) }; ImagenAnimada(elegida, modifier, 1920) }
        else if (elegida != null) Imagenes(listOf(elegida), modifier, contentScale, false, 1f, alEstar, LocalAjustes.current.encuadre, q.foco) { }
        else {
            LaunchedEffect(Unit) { alEstar(true) }
            if (LocalAjustes.current.fondoConsolas != com.bisel.launcher.FondoConsola.LOGO) BoxWithConstraints(modifier) {
                val t = LocalAjustes.current.consolaTamano / 100f
                val ancha = maxWidth > 700.dp
                val baja = maxHeight < 200.dp
                LocalHueco.current?.let { h -> ConsolaGrande(q.consola, enHueco(h), quieta = baja) } ?: ConsolaGrande(q.consola, Modifier.align(BiasAlignment(if (ancha) q.lado * .92f else 0f, 0f)).padding(bottom = maxHeight * if (t > 1.1f) .1f else .22f).width(maxWidth * ((if (ancha) .46f else .7f) * t).coerceAtMost(1f)).height(maxHeight * (.72f * t).coerceAtMost(if (t > 1.1f) .9f else .78f)), quieta = baja)
            }
        }
    } else if (q.juego != null) {
        val pedir = LocalPedirHero.current
        LaunchedEffect(q.juego.id) { delay(600); pedir(q.juego) }
        val apunta = !velo && LocalPulso.current != null
        val lugares = LocalLugares.current
        // Si es el que se estaba viendo, el de al lado o el del juego del que se vuelve, ya está en la memoria: se dibuja mientras se busca, sin pasar por negro.
        val ya = remember(q.juego.id) { if (apunta) lugares.visto.de(q.juego) ?: lugares.listos[q.juego.id]?.takeIf { !it.imagen.isRecycled } ?: Recuerdo.abierto.de(q.juego) else null }
        var llega by remember(q.juego.id) { mutableStateOf<Boolean?>(null) }
        var sobra by remember(q.juego.id) { mutableStateOf(ya == null) }
        LaunchedEffect(q.juego.id) { if (ya != null) alEstar(true) }
        LaunchedEffect(llega) { if (llega == true) delay(300); if (llega != null) sobra = true }
        Box(modifier) {
            if (ya != null && !sobra) EnElActo(ya, Modifier.fillMaxSize(), q.foco)
            ImagenJuego(
                q.juego, Arte.FONDO, Modifier.fillMaxSize(), q.otros, contentScale, { llega = it; alEstar(it) }, true, q.foco,
                { if (apunta) lugares.visto = q.juego.id to it }
            ) { if (sobra) SinArte(q.juego) }
        }
    }
}

/** Un juego sin ninguna imagen enseña la foto de su consola o, si es de Android, su icono. Mejor que un hueco negro. */
@Composable
fun BoxScope.SinArte(juego: Juego) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val lado = minOf(maxHeight * .52f, 300.dp)
    val donde = LocalHueco.current?.let { enHueco(it) } ?: Modifier.align(if (maxWidth > 700.dp) Alignment.CenterEnd else Alignment.Center).padding(end = if (maxWidth > 700.dp) 96.dp else 0.dp, bottom = maxHeight * .14f).size(lado)
    if (juego.consola == Consolas.ANDROID) {
        IconoPaquete(juego.ruta, donde)
    } else Consolas.porId(juego.consola)?.let { DibujoConsola(it, Arte.PORTADA, donde, foto = true) }
}

/** El logo de un juego o de una consola, ya cargado. Nulo si no hay o aún no se sabe. */
@Composable
fun logoDe(cuadro: Cuadro): Painter? {
    val a = LocalAjustes.current
    val oscuro = LocalEstilo.current.oscuro
    val lista = if (cuadro.consola != null) Caratulas.candidatas(cuadro.consola, Arte.LOGO, a) else if (cuadro.juego != null) candidatas(cuadro.juego, Arte.LOGO, emptyList()).value else null
    var intento by remember(cuadro.clave, lista) { mutableIntStateOf(0) }
    val modelo = lista?.getOrNull(intento) ?: return null
    val contexto = LocalContext.current
    return key(modelo) {
        val pintor = rememberAsyncImagePainter(
            remember(modelo, oscuro) { ImageRequest.Builder(contexto).data(modelo).size(960, 420).transformations(LogoLegible(oscuro, if (cuadro.consola != null) .12f else .6f)).build() },
            onState = { if (it is AsyncImagePainter.State.Error) { Caratulas.fallo(modelo); intento++ } }
        )
        pintor.takeIf { it.state is AsyncImagePainter.State.Success }
    }
}

private class Capa(val cuadro: Cuadro, /** Por qué lado llega. */ val lado: Int = 1, puesta: Boolean = false) {
    /** Nulo mientras carga; luego, si hay imagen. */
    var hay by mutableStateOf<Boolean?>(null)
    val paso = Animatable(if (puesta) 1f else 0f)
    /** La foto de una consola no tapa lo que tiene debajo, así que no puede empujarlo fuera: se cruzan. */
    val tapa: Boolean get() = hay == true && cuadro.consola == null
}

/** El arte grande. Al pasar a otro juego, la imagen anterior espera a que la nueva esté lista y el cambio se hace como se haya elegido. */
@Composable
fun ArteVivo(cuadro: Cuadro, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop, /** Va muy borroso detrás de todo: solo se funde. */ velo: Boolean = false, /** Al entrar llega de más cerca y se posa. */ posa: Boolean = false) {
    val a = LocalEstilo.current
    val milis = a.ritmo.milis
    if (a.cambioArte == CambioArte.CORTE || milis == 0) return ArteDe(cuadro, modifier, contentScale, velo)
    val empuja = a.cambioArte == CambioArte.EMPUJAR && !velo
    val rumbo = LocalRumbo.current
    val lugares = LocalLugares.current
    var capas by remember { mutableStateOf(listOf(Capa(cuadro, puesta = true))) }
    val cerca = remember { Animatable(if (posa) 1f else 0f) }
    val hayAlgo = capas.first().hay != null
    LaunchedEffect(hayAlgo) { if (hayAlgo && cerca.value > 0f) cerca.animateTo(0f, tween(milis * 21 / 10, easing = POSARSE)) }
    LaunchedEffect(cuadro.clave) {
        if (capas.last().cuadro.clave == cuadro.clave) return@LaunchedEffect
        val lado = rumbo.lado
        // Al correr por una lista no se carga el arte de todo lo que pasa. Con una sola pulsación se mueve al momento.
        if (!empuja || rumbo.corre) delay(80)
        // Empujando, la que aún está llegando sigue su camino mientras entra la siguiente.
        val antes = capas.filter { it.hay != null }.takeLast(if (empuja) 2 else 1)
        // El de al lado ya está cargado: no hay que esperar a que se dibuje para saberlo.
        capas = antes + Capa(cuadro, lado, antes.isEmpty()).also { if (empuja && cuadro.consola == null && cuadro.juego?.id in lugares.listos) it.hay = true }
    }
    Box(modifier.clipToBounds().then(if (posa) Modifier.graphicsLayer { val s = 1f + .18f * cerca.value; scaleX = s; scaleY = s } else Modifier)) {
        val ultima = capas.last()
        // Si la nueva tarda en llegar, la anterior se va: el arte de otra consola junto a este nombre confunde.
        val queda = remember(ultima) { Animatable(1f) }
        LaunchedEffect(ultima) { delay(500); if (ultima.hay == null) queda.animateTo(0f, tween(220)) }
        capas.forEachIndexed { i, capa ->
            key(capa) {
                val paso = capa.paso
                val sigue = capas.getOrNull(i + 1)
                val zoom = remember { Animatable(1f) }
                LaunchedEffect(capa.hay) {
                    if (capa.hay == null) return@LaunchedEffect
                    if (paso.value < 1f) paso.animateTo(1f, if (empuja) tween(a.ritmo.empujar, easing = POSARSE) else tween(Movimientos(milis).arte, easing = FastOutSlowInEasing))
                    if (capas.last() === capa && capas.size > 1) capas = listOf(capa)
                    if (a.cambioArte == CambioArte.ACERCAR) zoom.animateTo(1.08f, tween(9_000, easing = LinearEasing))
                }
                ArteDe(
                    capa.cuadro,
                    Modifier.fillMaxSize().graphicsLayer {
                        if (empuja) {
                            // La nueva entra entera y la anterior se aparta un tercio, como si estuviera más lejos.
                            val q = sigue?.paso?.value ?: 0f
                            translationX = size.width * (capa.lado * (1f - paso.value) * (if (capa.tapa) 1f else .22f) - (sigue?.lado ?: 0) * q * (if (sigue?.tapa == true) .34f else .22f))
                            alpha = (if (capa.tapa) 1f else paso.value) * (if (sigue == null) 1f else if (sigue.tapa) queda.value else (1f - q) * queda.value)
                        }
                        // Si el juego nuevo no tiene imagen, la anterior tiene que irse igualmente.
                        else alpha = if (capa === ultima) paso.value else if (ultima.hay == false) 0f else queda.value
                        if (a.cambioArte == CambioArte.DESLIZAR) translationX = (1f - paso.value) * size.width * .09f
                        // Llega un poco más grande y desplazada, y se posa. Lo que se mueve es menos de lo que sobra, así que no asoma el borde.
                        val falta = if (a.cambioArte == CambioArte.POSAR && !velo) 1f - paso.value else 0f
                        translationX += minOf(9.dp.toPx(), size.width * .01f) * capa.lado * falta
                        scaleX = zoom.value + .02f * falta
                        scaleY = zoom.value + .02f * falta
                    },
                    contentScale, velo
                ) { capa.hay = it }
            }
        }
    }
}

/** Hacia dónde va el último cambio (1 adelante, -1 atrás) y si es entre vistas del mismo nivel. */
val LocalSentido = staticCompositionLocalOf<() -> Pair<Int, Boolean>> { { 1 to false } }

/** Pasa de un contenido a otro con la transición elegida. */
@Composable
fun <T> Cambio(
    objetivo: T, modifier: Modifier = Modifier, soloFundir: Boolean = false, clave: (T) -> Any? = { it },
    /** Lo nuevo llena la pantalla con su arte: aparece encima de lo anterior, que no se quita hasta el final. Si no, entre los dos se vería negro. */ tapa: (T) -> Boolean = { false },
    contenido: @Composable (T) -> Unit
) {
    val a = LocalEstilo.current
    val milis = a.ritmo.milis
    if (a.transicion == Transicion.NINGUNA || milis == 0) return Box(modifier) { key(clave(objetivo)) { contenido(objetivo) } }
    val tipo = if (soloFundir) Transicion.FUNDIDO else a.transicion
    // Se pregunta al cambiar: guardado de antes, se entraría por el lado del cambio anterior.
    val (sentido, lateral) = LocalSentido.current()
    AnimatedContent(
        objetivo, modifier, label = "cambio", contentKey = clave,
        transitionSpec = {
            // Primero se va lo anterior y después entra lo nuevo: dos textos nunca se leen uno encima del otro.
            val hueco = if (soloFundir) 0 else (milis * .28f).toInt()
            val entra = tween<Float>((milis * if (soloFundir) 1.15f else .9f).toInt(), hueco, FastOutSlowInEasing)
            val sale = tween<Float>(if (soloFundir) (milis * .7f).toInt() else hueco)
            val mueve = tween<IntOffset>((milis * 1.3f).toInt(), easing = FastOutSlowInEasing)
            when (tipo) {
                Transicion.DESLIZAR -> (slideInHorizontally(mueve) { it / 5 * sentido } + fadeIn(entra)) togetherWith (slideOutHorizontally(mueve) { -it / 5 * sentido } + fadeOut(sale))
                Transicion.SUBIR -> (slideInVertically(mueve) { it / 7 * sentido } + fadeIn(entra)) togetherWith (slideOutVertically(mueve) { -it / 14 * sentido } + fadeOut(sale))
                Transicion.ACERCAR -> (scaleIn(entra, if (lateral || sentido > 0) .92f else 1.08f) + fadeIn(entra)) togetherWith (scaleOut(sale, if (lateral || sentido > 0) 1.06f else .94f) + fadeOut(sale))
                // Las piezas llegan por su cuenta: aquí solo aparece lo que no lo hace.
                Transicion.CASCADA ->
                    if (tapa(targetState)) (milis * .9f).toInt().let { fadeIn(tween(it, easing = FastOutSlowInEasing)) togetherWith fadeOut(tween(1, it)) }
                    else fadeIn(tween((milis * .55f).toInt(), hueco, FastOutSlowInEasing)) togetherWith fadeOut(sale)
                // La cortina se dibuja abajo, recortando: aquí no se mueve nada.
                Transicion.CORTINA -> EnterTransition.None togetherWith ExitTransition.None
                else -> fadeIn(entra) togetherWith fadeOut(sale)
            } using null
        }
    ) {
        val corte = if (tipo != Transicion.CORTINA) Modifier else {
            val sale = transition.targetState == EnterExitState.PostExit
            val visto by transition.animateFloat({ tween((milis * 1.5f).toInt(), easing = FastOutSlowInEasing) }, label = "cortina") { e -> if (e == EnterExitState.Visible) 1f else 0f }
            Modifier.drawWithContent {
                val w = size.width * visto
                val desdeDerecha = (sentido > 0) != sale
                clipRect(if (desdeDerecha) size.width - w else 0f, 0f, if (desdeDerecha) size.width else w, size.height) { this@drawWithContent.drawContent() }
            }
        }
        val lugares = LocalLugares.current
        val llegada = if (tipo != Transicion.CASCADA) null else remember { Llegada(a.ritmo, if (lateral) sentido else 0, sentido > 0 && !lateral, transition.currentState == EnterExitState.PreEnter) }
        if (llegada != null) {
            DisposableEffect(llegada) { lugares.llegada = llegada; onDispose { if (lugares.llegada === llegada) lugares.llegada = null } }
            LaunchedEffect(llegada, llegada.vez) { if (llegada.empieza || llegada.vez > 0) llegada.corre() }
        }
        Box(Modifier.fillMaxSize().then(corte)) { CompositionLocalProvider(LocalLlegada provides llegada) { contenido(it) } }
    }
}

/** Ficha de un juego. La pone la pantalla, para que ninguna pieza dependa del estado entero. */
/** Pide el hero de un juego que aún no lo tiene. */
val LocalPedirHero = staticCompositionLocalOf<(Juego) -> Unit> { { } }

val LocalDatos = staticCompositionLocalOf<(Juego) -> Datos?> { { null } }

/** Icono de una app instalada, por su paquete. Lo pone la pantalla. */
val LocalIcono = staticCompositionLocalOf<(String) -> Drawable?> { { null } }

/** Carátula escrita, para los juegos sin imagen. Los de Android enseñan su icono. */
@Composable
fun BoxScope.PortadaEscrita(juego: Juego, corto: String) {
    val c = LocalColores.current
    if (juego.consola == Consolas.ANDROID) return BoxWithConstraints(Modifier.fillMaxSize().background(c.s2)) {
        val pedir = LocalIcono.current
        val dibujo by produceState<Drawable?>(null, juego.ruta) { value = withContext(Dispatchers.IO) { pedir(juego.ruta) } }
        val mapa = remember(dibujo) { dibujo?.toBitmap(192, 192)?.asImageBitmap() }
        val lado = minOf(maxWidth, maxHeight) * .58f
        val tam = (maxWidth.value / 9f).coerceIn(11f, 20f)
        val conTitulo = maxHeight > maxWidth
        Column(Modifier.fillMaxSize().padding((tam * .7f).dp), Arrangement.spacedBy(8.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
            if (mapa != null) Image(mapa, null, Modifier.size(lado))
            if (conTitulo) Texto(juego.titulo, tam, peso = 650, alto = 1.1f, lineas = 2, alinear = TextAlign.Center)
        }
    }
    // Sin carátula, un juego de PS5 enseña su widget.
    val widget = if (juego.consola == "ps5") com.bisel.launcher.Widgets.fotos[juego.ruta.substringAfter("widget-").toIntOrNull() ?: -1] else null
    if (widget != null) return BoxWithConstraints(Modifier.fillMaxSize().background(c.s2)) {
        val tam = (maxWidth.value / 9f).coerceIn(11f, 20f)
        if (maxWidth < 90.dp || maxHeight < 90.dp) AsyncImage(widget, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Column(Modifier.fillMaxSize().padding((tam * .6f).dp), Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
            AsyncImage(widget, null, Modifier.fillMaxWidth().weight(1f, false).redondo(8), contentScale = ContentScale.Fit)
            Texto(juego.titulo, tam, peso = 700, alto = 1.1f, lineas = 2)
        }
    }
    // Sin carátula pero con hero: un trozo del hero con el nombre encima dice más que una tarjeta gris.
    val hero = LocalDatos.current(juego)?.fondo
    if (hero != null) return BoxWithConstraints(Modifier.fillMaxSize().background(c.s2)) {
        ImagenJuego(juego, Arte.FONDO, Modifier.fillMaxSize())
        if (maxWidth >= 56.dp) {
            val tam = (maxWidth.value / 8f).coerceIn(11f, 21f)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(.35f to Color.Transparent, 1f to Color.Black.copy(alpha = .85f))))
            Texto(juego.titulo, tam, Modifier.align(Alignment.BottomStart).padding((tam * .7f).dp), Color.White, peso = 700, alto = 1.1f, juntar = -.01f, lineas = 3)
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(c.s2)) {
        // En una miniatura el título se partiría por la mitad de las palabras: basta con sus iniciales.
        if (maxWidth < 56.dp) return@BoxWithConstraints Box(Modifier.fillMaxSize(), Alignment.Center) {
            Texto(juego.titulo.split(' ', '-', ':').filter { it.firstOrNull()?.isLetterOrDigit() == true }.take(2).joinToString("") { it.take(1).uppercase() }, this@BoxWithConstraints.maxWidth.value * .42f, peso = 750, alto = 1f, lineas = 1)
        }
        val tam = (maxWidth.value / 7.2f).coerceIn(11f, 24f)
        // El título manda: si no queda sitio para la consola, no se escribe, en vez de cortarse por la mitad.
        Layout({
            Texto(juego.titulo, tam, peso = 700, alto = 1.1f, juntar = -.01f, lineas = 6)
            Texto(corto, (tam * .75f).coerceAtLeast(11f), color = c.mu, peso = 600, lineas = 1)
        }, Modifier.fillMaxSize().padding((tam * .7f).dp)) { piezas, hueco ->
            val sueltas = hueco.copy(minWidth = 0, minHeight = 0)
            val (titulo, consola) = piezas.map { it.measure(sueltas) }
            layout(hueco.maxWidth, hueco.maxHeight) {
                titulo.place(0, 0)
                if (titulo.height + consola.height <= hueco.maxHeight) consola.place(0, hueco.maxHeight - consola.height)
            }
        }
    }
}

/** Icono de una app por su paquete. */
@Composable
fun IconoPaquete(paquete: String, modifier: Modifier) {
    iconoElegido(paquete)?.let { return AsyncImage(it, null, modifier.redondo(12), contentScale = ContentScale.Fit) }
    val pedir = LocalIcono.current
    val dibujo by produceState<Drawable?>(null, paquete) { value = withContext(Dispatchers.IO) { pedir(paquete) } }
    Falta(dibujo != null)
    val mapa = remember(dibujo) { dibujo?.toBitmap(256, 256)?.asImageBitmap() }
    if (mapa != null) Image(mapa, null, modifier) else Box(modifier)
}

@Composable
fun IconoApp(sistema: Sistema, app: AppInstalada, modifier: Modifier) {
    iconoElegido(app.paquete)?.let { return AsyncImage(it, null, modifier.redondo(12), contentScale = ContentScale.Fit) }
    val dibujo by produceState<Drawable?>(null, app.paquete) { value = withContext(Dispatchers.IO) { sistema.icono(app) } }
    Falta(dibujo != null)
    val mapa = remember(dibujo) { dibujo?.toBitmap(288, 288)?.asImageBitmap() }
    if (mapa != null) Image(mapa, null, modifier) else Box(modifier)
}

/**
 * Rejilla con las filas y columnas que pida el usuario. Las celdas se reparten el espacio disponible y
 * el resto de elementos se alcanza en vertical, en horizontal o por páginas.
 */
@Composable
fun Rejilla(zona: Zona, elegido: Int, espacio: Dp, modifier: Modifier = Modifier, /** Cuánto se ve de la fila siguiente, para que se note que hay más. */ asoma: Dp = 0.dp, /** Casillas tan altas como anchas, aunque la última fila se vea a medias. */ cuadrada: Boolean = false, /** Sale de una vez, sin que las casillas lleguen una a una. */ junta: Boolean = false, celda: @Composable (Int, Modifier) -> Unit) {
    if (zona.total == 0) return
    // Las que se ven al entrar llegan una detrás de otra; un renglón no encoge.
    val ultima = minOf(zona.total, zona.porPagina + zona.columnas.coerceAtLeast(1)) - 1
    @Composable
    fun Celda(i: Int, orden: Int, m: Modifier) = if (junta) celda(i, m) else EnSuTurno(orden.coerceIn(0, ultima), if (zona.columnas <= 1) 0f else .14f) { celda(i, it.then(m)) }
    val columnas = zona.columnas.coerceAtLeast(1)
    val filas = zona.filas.coerceAtLeast(1)
    val milis = LocalEstilo.current.recorre
    BoxWithConstraints(modifier) {
        val puntos = zona.flujo == Desplazamiento.PAGINAS && zona.total > zona.porPagina
        val sobran = zona.flujo == Desplazamiento.VERTICAL && zona.total > zona.porPagina
        val altoUtil = maxHeight - if (puntos) 16.dp else 0.dp
        val ladoMaximo = (maxWidth - espacio * (columnas - 1)) / columnas
        // Si de la fila siguiente solo asomara una raya, las que caben se reparten ese resto.
        val enteras = ((altoUtil + espacio) / (ladoMaximo + espacio)).toInt().coerceAtLeast(1)
        val resto = altoUtil - (ladoMaximo + espacio) * enteras
        val alto = if (cuadrada && zona.flujo == Desplazamiento.VERTICAL) (if (sobran && resto > 0.dp && resto < 22.dp) (altoUtil - espacio * (enteras - 1)) / enteras else minOf(ladoMaximo, altoUtil)) else ((altoUtil - (if (sobran && asoma > 0.dp) asoma + espacio else 0.dp) - espacio * (filas - 1)) / filas).coerceAtLeast(20.dp)
        val ancho = ((maxWidth - espacio * (columnas - 1)) / columnas).coerceAtLeast(20.dp)
        val separar = Arrangement.spacedBy(espacio)
        val sangre = sangre()
        val margen = PaddingValues(sangre)
        val densidad = LocalDensity.current
        // Con otras filas o columnas se empieza de cero: la lista guarda medidas de las de antes y al recolocarse puede fallar.
        key(columnas, filas, zona.flujo) { when (zona.flujo) {
            Desplazamiento.VERTICAL -> {
                val s = rememberLazyGridState(primeraLinea(0, elegido, columnas, filas, zona.total) * columnas)
                val desde = remember { s.firstVisibleItemIndex }
                Seguir(s, elegido, columnas, filas, zona.total, with(densidad) { (alto + espacio).toPx() }, milis)
                LazyVerticalGrid(GridCells.Fixed(columnas), Modifier.fillMaxSize().rebosa(sangre).orla(sangre, maxHeight, true, s.canScrollBackward, s.canScrollForward), s, margen, horizontalArrangement = separar, verticalArrangement = separar) {
                    items(zona.total) { i -> Celda(i, i - desde, Modifier.fillMaxWidth().height(alto)) }
                }
                if (sobran) Barra(s, columnas, filas, zona.total, with(densidad) { (alto + espacio).toPx() })
            }
            Desplazamiento.HORIZONTAL -> {
                val s = rememberLazyGridState(primeraLinea(0, elegido, filas, columnas, zona.total) * filas)
                val desde = remember { s.firstVisibleItemIndex }
                Seguir(s, elegido, filas, columnas, zona.total, with(densidad) { (ancho + espacio).toPx() }, milis)
                LazyHorizontalGrid(GridCells.Fixed(filas), Modifier.fillMaxSize().rebosa(sangre).orla(sangre, maxWidth, false, s.canScrollBackward, s.canScrollForward), s, margen, horizontalArrangement = separar, verticalArrangement = separar) {
                    items(zona.total) { i -> Celda(i, i - desde, Modifier.width(ancho).fillMaxHeight()) }
                }
            }
            Desplazamiento.PAGINAS -> {
                val paginas = (zona.total + zona.porPagina - 1) / zona.porPagina
                val p = rememberPagerState((elegido.coerceAtLeast(0) / zona.porPagina).coerceIn(0, paginas - 1)) { paginas }
                LaunchedEffect(elegido, zona) { if (elegido >= 0) (elegido / zona.porPagina).coerceAtMost(paginas - 1).let { if (milis == 0) p.scrollToPage(it) else p.animateScrollToPage(it, animationSpec = tween(milis)) } }
                HorizontalPager(p, Modifier.fillMaxWidth().height(altoUtil).rebosa(sangre), margen, pageSpacing = maxOf(espacio, sangre)) { pagina ->
                    Column(Modifier.fillMaxSize(), verticalArrangement = separar) {
                        repeat(filas) { f ->
                            Row(horizontalArrangement = separar) {
                                repeat(columnas) { c ->
                                    val i = pagina * zona.porPagina + f * columnas + c
                                    if (i < zona.total) Celda(i, f * columnas + c, Modifier.width(ancho).height(alto))
                                }
                            }
                        }
                    }
                }
                if (puntos) {
                    Row(Modifier.align(Alignment.BottomCenter).height(8.dp), Arrangement.spacedBy(7.dp), Alignment.CenterVertically) {
                        val c = LocalColores.current
                        repeat(paginas.coerceAtMost(24)) { n -> Box(Modifier.size(6.dp).background(if (n == p.currentPage) c.se else c.ln, CircleShape)) }
                    }
                }
            }
        } }
    }
}

/** Primera línea a la vista para que la elegida se vea moviendo lo mínimo. Con cuatro o más, se deja otra de margen. */
private fun primeraLinea(ahora: Int, elegido: Int, porLinea: Int, visibles: Int, total: Int): Int {
    val lineas = (total + porLinea - 1) / porLinea
    val linea = elegido.coerceAtLeast(0) / porLinea
    val margen = if (visibles >= 4) 1 else 0
    return ahora.coerceAtMost(linea - margen).coerceAtLeast(linea + margen - visibles + 1).coerceIn(0, (lineas - visibles).coerceAtLeast(0))
}

/** Lleva la rejilla hasta lo elegido. Se acerca un poco en cada fotograma, así que cambiar de destino a mitad no la frena ni la hace saltar. */
@Composable
private fun Seguir(s: LazyGridState, elegido: Int, porLinea: Int, visibles: Int, total: Int, paso: Float, milis: Int) {
    val primera = remember { intArrayOf(s.firstVisibleItemIndex / porLinea) }
    LaunchedEffect(elegido, porLinea, visibles, total, paso) {
        if (elegido < 0 || paso <= 0f) return@LaunchedEffect
        primera[0] = primeraLinea(primera[0], elegido, porLinea, visibles, total)
        fun falta() = primera[0] * paso - (s.firstVisibleItemIndex / porLinea * paso + s.firstVisibleItemScrollOffset)
        // Muy lejos: se llega hasta una pantalla de distancia y desde ahí se desliza.
        if (abs(falta()) > paso * visibles * 3) s.scrollToItem(((primera[0] - visibles * sign(falta()).toInt()) * porLinea).coerceIn(0, total - 1))
        deslizar(milis, ::falta) { s.scrollBy(it) }
    }
}

/** Recorre lo que falta, deprisa al principio y suave al llegar. */
suspend fun deslizar(milis: Int, falta: () -> Float, mover: suspend (Float) -> Float) {
    if (milis == 0) { mover(falta()); return }
    val viveza = (3_400f / milis).coerceIn(8f, 40f)
    var antes = withFrameNanos { it }
    while (true) {
        val f = falta()
        if (abs(f) < .6f) { if (f != 0f) mover(f); return }
        val ahora = withFrameNanos { it }
        val t = ((ahora - antes) / 1e9f).coerceIn(.004f, .05f)
        antes = ahora
        val tramo = f * (1f - exp(-viveza * t))
        // No se mueve más: es el final de la lista.
        if (abs(mover(if (abs(tramo) < .6f) .6f * sign(tramo) else tramo)) < .05f) return
    }
}

/** Dónde se está dentro de una lista que no cabe entera. */
@Composable
private fun BoxScope.Barra(s: LazyGridState, porLinea: Int, visibles: Int, total: Int, paso: Float) {
    val c = LocalColores.current
    val lineas = (total + porLinea - 1) / porLinea
    Box(Modifier.align(Alignment.CenterEnd).offset(x = 11.dp).fillMaxHeight().width(3.dp).drawBehind {
        val largo = (size.height * visibles / lineas).coerceAtLeast(24.dp.toPx())
        val donde = (s.firstVisibleItemIndex / porLinea + s.firstVisibleItemScrollOffset / paso) / (lineas - visibles).coerceAtLeast(1)
        drawRoundRect(c.mu.copy(alpha = .55f), Offset(0f, (size.height - largo) * donde.coerceIn(0f, 1f)), Size(size.width, largo), CornerRadius(size.width / 2))
    })
}

@Composable
fun Modifier.redondo(r: Int) = clip(esquina(r))

/** El icono que se le ha puesto a mano a una app. */
@Composable
internal fun iconoElegido(paquete: String): java.io.File? = LocalDatos.current(Juego("${Consolas.ANDROID}:$paquete", "", Consolas.ANDROID, paquete))?.icono?.takeIf { it.startsWith("/") }?.let { java.io.File(it) }
