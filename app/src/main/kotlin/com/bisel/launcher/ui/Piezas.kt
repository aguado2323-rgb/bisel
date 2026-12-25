package com.bisel.launcher.ui

import android.graphics.drawable.Drawable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.animateScrollBy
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import coil.compose.AsyncImage
import com.bisel.launcher.Ajustes
import com.bisel.launcher.AppInstalada
import com.bisel.launcher.Caratulas
import com.bisel.launcher.Esquinas
import com.bisel.launcher.Imagen
import com.bisel.launcher.R
import com.bisel.launcher.Sistema
import com.bisel.nucleo.Datos
import com.bisel.nucleo.Desplazamiento
import com.bisel.nucleo.Juego
import com.bisel.nucleo.Zona
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class Colores(val bg: Color, val s1: Color, val s2: Color, val fg: Color, val mu: Color, val ln: Color, val ac: Color, val on: Color)

val Oled = Colores(Color.Black, Color(0xFF121214), Color(0xFF1E1E21), Color(0xFFF5F5F2), Color(0xFFA5A5A1), Color(0xFF2B2B2E), Color(0xFFFF7033), Color.Black)
val Claro = Colores(Color(0xFFF7F7F5), Color.White, Color(0xFFE8E8E4), Color(0xFF131314), Color(0xFF5C5C58), Color(0xFFD8D8D3), Color(0xFFB53C06), Color.White)

fun colores(a: Ajustes): Colores = (if (a.oscuro) Oled else Claro).let { it.copy(ac = Color(if (a.oscuro) a.acento.oscuro else a.acento.claro)) }

val LocalColores = staticCompositionLocalOf { Oled }
val LocalAjustes = staticCompositionLocalOf { Ajustes() }

/** Redondeo según lo que haya elegido el usuario. */
@Composable
fun esquina(base: Int): RoundedCornerShape = when (LocalAjustes.current.esquinas) {
    Esquinas.RECTAS -> RoundedCornerShape(0.dp)
    Esquinas.SUAVES -> RoundedCornerShape(base.dp)
    Esquinas.REDONDAS -> RoundedCornerShape((base * 1.9f).dp)
}

private val familias = HashMap<Int, FontFamily>()

/** Archivo es una fuente variable: cada peso se pide una vez y se reutiliza. */
private fun archivo(peso: Int, ancho: Int): FontFamily = familias.getOrPut(peso * 1000 + ancho) {
    FontFamily(Font(R.font.archivo, FontWeight(peso), variationSettings = FontVariation.Settings(FontVariation.weight(peso), FontVariation.width(ancho.toFloat()))))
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
    alinear: TextAlign = TextAlign.Start
) {
    BasicText(
        text = texto,
        modifier = modifier,
        style = TextStyle(
            color = color, fontSize = tam.sp, fontFamily = archivo(peso, ancho), fontWeight = FontWeight(peso), lineHeight = (tam * alto).sp,
            letterSpacing = juntar.em, fontFeatureSettings = "tnum", textAlign = alinear
        ),
        maxLines = lineas,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun Titular(texto: String, tam: Float, modifier: Modifier = Modifier, color: Color = LocalColores.current.fg, lineas: Int = 3) =
    Texto(texto, tam, modifier, color, peso = 700, ancho = 108, alto = 1.02f, juntar = -.02f, lineas = lineas)

/** Un toque que no roba el foco del mando. */
fun Modifier.toque(etiqueta: String, elegido: Boolean = false, alTocar: () -> Unit): Modifier = this
    .semantics {
        role = Role.Button
        contentDescription = etiqueta
        selected = elegido
        onClick { alTocar(); true }
    }
    .pointerInput(etiqueta, alTocar) { detectTapGestures { alTocar() } }

/** Marco de selección: separado del contenido, para que se vea sobre cualquier imagen. */
@Composable
fun Modifier.marco(elegido: Boolean, radio: Int = 12): Modifier =
    this.border(2.dp, if (elegido) LocalColores.current.fg else Color.Transparent, esquina(radio)).padding(5.dp)

fun Modifier.fundido(vararg paradas: Pair<Float, Color>, vertical: Boolean = false): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(if (vertical) Brush.verticalGradient(*paradas) else Brush.horizontalGradient(*paradas), blendMode = BlendMode.DstIn)
    }

/**
 * Prueba cada imagen posible hasta que una carga. Mientras tanto, o si no hay ninguna, muestra
 * [sustituta]. Con [otros] sigue buscando en más juegos: así una consola enseña arte aunque al
 * primero le falte.
 */
@Composable
fun ImagenJuego(
    juego: Juego,
    tipo: Imagen,
    modifier: Modifier = Modifier,
    otros: List<Juego> = emptyList(),
    contentScale: ContentScale = ContentScale.Crop,
    sustituta: @Composable BoxScope.() -> Unit = {}
) {
    val datos = LocalDatos.current
    val propios = datos(juego)
    key(juego.id, tipo, propios, Caratulas.vuelta) {
        val candidatas by produceState<List<Any>>(emptyList()) {
            value = withContext(Dispatchers.IO) {
                (listOf(juego) + otros.filter { it.id != juego.id }.take(5)).flatMap { j ->
                    val d = if (j.id == juego.id) propios else datos(j)
                    Caratulas.candidatas(j, tipo, d) + if (tipo == Imagen.FONDO) Caratulas.candidatas(j, Imagen.PORTADA, d) else emptyList()
                }
            }
        }
        var intento by remember { mutableIntStateOf(0) }
        var lista by remember { mutableStateOf(false) }
        val modelo = candidatas.getOrNull(intento)
        Box(modifier) {
            if (!lista) sustituta()
            if (modelo != null) {
                AsyncImage(
                    model = modelo, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = contentScale,
                    onSuccess = { lista = true }, onError = { Caratulas.fallo(modelo); intento++ }
                )
            }
        }
    }
}

/** Ficha de un juego. La pone la pantalla, para que ninguna pieza dependa del estado entero. */
val LocalDatos = staticCompositionLocalOf<(Juego) -> Datos?> { { null } }

/** Carátula escrita, para los juegos sin imagen. */
@Composable
fun BoxScope.PortadaEscrita(juego: Juego, corto: String) {
    val c = LocalColores.current
    BoxWithConstraints(Modifier.fillMaxSize().background(c.s2)) {
        val tam = (maxWidth.value / 7.2f).coerceIn(9f, 24f)
        Column(Modifier.fillMaxSize().padding((tam * .7f).dp), verticalArrangement = Arrangement.SpaceBetween) {
            Texto(juego.titulo, tam, peso = 700, alto = 1.1f, juntar = -.01f, lineas = 6)
            Texto(corto, tam * .75f, color = c.mu, peso = 600, lineas = 1)
        }
    }
}

@Composable
fun IconoApp(sistema: Sistema, app: AppInstalada, modifier: Modifier) {
    val dibujo by produceState<Drawable?>(null, app.paquete) { value = withContext(Dispatchers.IO) { sistema.icono(app) } }
    val mapa = remember(dibujo) { dibujo?.toBitmap(144, 144)?.asImageBitmap() }
    if (mapa != null) Image(mapa, null, modifier) else Box(modifier)
}

/**
 * Rejilla con las filas y columnas que pida el usuario. Las celdas se reparten el espacio disponible y
 * el resto de elementos se alcanza en vertical, en horizontal o por páginas.
 */
@Composable
fun Rejilla(zona: Zona, elegido: Int, espacio: Dp, modifier: Modifier = Modifier, celda: @Composable (Int, Modifier) -> Unit) {
    if (zona.total == 0) return
    val columnas = zona.columnas.coerceAtLeast(1)
    val filas = zona.filas.coerceAtLeast(1)
    val milis = LocalAjustes.current.ritmo.milis
    BoxWithConstraints(modifier) {
        val puntos = zona.flujo == Desplazamiento.PAGINAS && zona.total > zona.porPagina
        val altoUtil = maxHeight - if (puntos) 16.dp else 0.dp
        val alto = ((altoUtil - espacio * (filas - 1)) / filas).coerceAtLeast(20.dp)
        val ancho = ((maxWidth - espacio * (columnas - 1)) / columnas).coerceAtLeast(20.dp)
        val separar = Arrangement.spacedBy(espacio)
        when (zona.flujo) {
            Desplazamiento.VERTICAL -> {
                val s = rememberLazyGridState()
                LaunchedEffect(elegido, zona) { s.mostrar(elegido, milis) }
                LazyVerticalGrid(GridCells.Fixed(columnas), Modifier.fillMaxSize(), s, horizontalArrangement = separar, verticalArrangement = separar) {
                    items(zona.total) { i -> celda(i, Modifier.fillMaxWidth().height(alto)) }
                }
            }
            Desplazamiento.HORIZONTAL -> {
                val s = rememberLazyGridState()
                LaunchedEffect(elegido, zona) { s.mostrar(elegido, milis) }
                LazyHorizontalGrid(GridCells.Fixed(filas), Modifier.fillMaxSize(), s, horizontalArrangement = separar, verticalArrangement = separar) {
                    items(zona.total) { i -> celda(i, Modifier.width(ancho).fillMaxHeight()) }
                }
            }
            Desplazamiento.PAGINAS -> {
                val paginas = (zona.total + zona.porPagina - 1) / zona.porPagina
                val p = rememberPagerState { paginas }
                LaunchedEffect(elegido, zona) { if (elegido >= 0) (elegido / zona.porPagina).coerceAtMost(paginas - 1).let { if (milis == 0) p.scrollToPage(it) else p.animateScrollToPage(it, animationSpec = tween(milis)) } }
                HorizontalPager(p, Modifier.fillMaxWidth().height(altoUtil), pageSpacing = espacio) { pagina ->
                    Column(Modifier.fillMaxSize(), verticalArrangement = separar) {
                        repeat(filas) { f ->
                            Row(horizontalArrangement = separar) {
                                repeat(columnas) { c ->
                                    val i = pagina * zona.porPagina + f * columnas + c
                                    if (i < zona.total) celda(i, Modifier.width(ancho).height(alto))
                                }
                            }
                        }
                    }
                }
                if (puntos) {
                    Row(Modifier.align(Alignment.BottomCenter).height(8.dp), Arrangement.spacedBy(7.dp), Alignment.CenterVertically) {
                        val c = LocalColores.current
                        repeat(paginas.coerceAtMost(24)) { n -> Box(Modifier.size(6.dp).background(if (n == p.currentPage) c.fg else c.ln, CircleShape)) }
                    }
                }
            }
        }
    }
}

/** Desplaza lo justo para que el elemento elegido se vea entero. */
private suspend fun LazyGridState.mostrar(i: Int, milis: Int) {
    if (i < 0) return
    val info = layoutInfo
    val visible = info.visibleItemsInfo.firstOrNull { it.index == i }
    if (visible == null) {
        if (info.visibleItemsInfo.isEmpty() || milis == 0) scrollToItem(i) else animateScrollToItem(i)
        return
    }
    val vertical = info.orientation == Orientation.Vertical
    val inicio = if (vertical) visible.offset.y else visible.offset.x
    val fin = inicio + if (vertical) visible.size.height else visible.size.width
    val falta = when {
        inicio < info.viewportStartOffset -> inicio - info.viewportStartOffset
        fin > info.viewportEndOffset -> fin - info.viewportEndOffset
        else -> return
    }
    if (milis == 0) scrollBy(falta.toFloat()) else animateScrollBy(falta.toFloat(), tween(milis))
}

@Composable
fun Modifier.redondo(r: Int) = clip(esquina(r))
