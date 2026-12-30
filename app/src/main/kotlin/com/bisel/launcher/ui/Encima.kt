package com.bisel.launcher.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bisel.launcher.aspecto.Claro
import com.bisel.launcher.aspecto.Oled
import com.bisel.launcher.Actividad
import com.bisel.launcher.Aviso
import com.bisel.launcher.Golpe
import com.bisel.launcher.Dialogo
import com.bisel.launcher.Estado
import com.bisel.launcher.Icono
import com.bisel.launcher.Paginas
import com.bisel.launcher.Vista
import com.bisel.nucleo.Direccion
import com.bisel.nucleo.respuesta.Movimientos
import kotlinx.coroutines.delay

// Lo que se pone encima de todo: preguntas, menú rápido, avisos y el arte del juego que se abre.

/** Pregunta con las respuestas en fila. La que no estropea nada va primero y empieza elegida. */
@Composable
fun BoxScope.Pregunta(d: Dialogo?, eleccion: Int, alElegir: (Int) -> Unit) {
    // Mientras se va, sigue enseñando lo que decía.
    var visto by remember { mutableStateOf<Dialogo?>(null) }
    if (d != null) visto = d
    val c = LocalColores.current
    val r = LocalEstilo.current.ritmo
    val reducido = LocalEstilo.current.reducido
    AnimatedVisibility(d != null, Modifier.fillMaxSize(), enter = fadeIn(tween(r.hasta(140))), exit = fadeOut(tween(r.hasta(110)))) {
        val x = visto ?: return@AnimatedVisibility
        Box(Modifier.fillMaxSize().background(c.bg.copy(alpha = .74f)).pointerInput(Unit) { detectTapGestures { } }, Alignment.Center) {
            Column(
                Modifier.then(if (reducido) Modifier else Modifier.animateEnterExit(enter = scaleIn(tween(r.hasta(140), easing = FastOutSlowInEasing), .96f))).widthIn(max = 500.dp).fillMaxWidth(.92f).background(c.s2, esquina(18)).padding(24.dp),
                Arrangement.spacedBy(10.dp)
            ) {
                Texto(x.titulo, 23f, peso = 700, alto = 1.15f, lineas = 3)
                Texto(x.texto, 16f, color = c.fg.copy(alpha = .8f), alto = 1.4f)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                    x.opciones.forEachIndexed { i, (texto, _) ->
                        val esta = i == eleccion
                        Box(Modifier.weight(if (texto.length > 18) 1.4f else 1f).height(54.dp).fila(esta, 12, c.ln).toque(texto, esta) { alElegir(i) }.padding(horizontal = 12.dp), Alignment.Center) { Texto(texto, 16f, color = tintaFila(esta), peso = 650, lineas = 1) }
                    }
                }
            }
        }
    }
}

/** Panel lateral que sale con Select esté donde esté uno. */
@Composable
fun BoxScope.MenuRapido(abierto: Boolean, renglones: List<com.bisel.launcher.Renglon>, elegido: Int, conRed: Boolean, alCerrar: () -> Unit, alCambiar: (Int, Int) -> Unit, alTocar: (Int) -> Unit) {
    val c = LocalColores.current
    val m = Movimientos(LocalEstilo.current.ritmo.milis)
    val reducido = LocalEstilo.current.reducido
    AnimatedVisibility(abierto, Modifier.fillMaxSize(), enter = fadeIn(tween(m.panelEntra)), exit = fadeOut(tween(m.panelSale))) {
        // Mientras se va, sigue enseñando lo que tenía.
        var lista by remember { mutableStateOf(renglones) }
        if (abierto) lista = renglones
        Box(Modifier.fillMaxSize().background(c.bg.copy(alpha = .55f)).pointerInput(Unit) { detectTapGestures { alCerrar() } }) {
            Column(
                Modifier.align(Alignment.CenterEnd).then(if (reducido) Modifier else Modifier.animateEnterExit(slideInHorizontally(tween(m.panelEntra, easing = POSARSE)) { it }, slideOutHorizontally(tween(m.panelSale)) { it }))
                    .fillMaxHeight().width(380.dp).background(c.bg).drawBehind { drawRect(c.ln, size = Size(1.dp.toPx(), size.height)) }.pointerInput(Unit) { detectTapGestures { } }.padding(start = 18.dp, end = 26.dp, top = 22.dp, bottom = 16.dp),
                Arrangement.spacedBy(12.dp)
            ) {
                Row(Modifier.padding(horizontal = 14.dp).fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Texto("Menú rápido", 20f, peso = 700, lineas = 1); Hora(conRed) }
                if (lista.isNotEmpty()) Lista(lista, elegido, Modifier.weight(1f).fillMaxWidth(), alCambiar = alCambiar, alTocar = alTocar)
                Teclitas(listOf("A" to "Elegir", "B" to "Cerrar"), Modifier.padding(start = 14.dp))
            }
        }
    }
}

/**
 * Las opciones de lo que se tiene elegido, en un panel a un lado. Lo de detrás no se va: así se sabe de qué son y a
 * dónde se vuelve.
 */
@Composable
fun BoxScope.Hoja(estado: Estado, sistema: com.bisel.launcher.Sistema, v: Vista) {
    val c = LocalColores.current
    var vista by remember { mutableStateOf<Vista.Lista?>(null) }
    val esta = estado.enHoja(v)
    if (esta) vista = v as Vista.Lista
    val m = Movimientos(LocalEstilo.current.ritmo.milis)
    val reducido = LocalEstilo.current.reducido
    AnimatedVisibility(esta, Modifier.fillMaxSize(), enter = fadeIn(tween(m.panelEntra)), exit = fadeOut(tween(m.panelSale))) {
        val x = vista ?: return@AnimatedVisibility
        Box(Modifier.fillMaxSize().background(c.bg.copy(alpha = .62f)).pointerInput(Unit) { detectTapGestures { estado.volver() } }) {
            Column(
                Modifier.align(Alignment.CenterEnd).then(if (reducido) Modifier else Modifier.animateEnterExit(slideInHorizontally(tween(m.panelEntra, easing = POSARSE)) { it }, slideOutHorizontally(tween(m.panelSale)) { it }))
                    .fillMaxHeight().width(440.dp).background(c.bg).drawBehind { drawRect(c.ln, size = Size(1.dp.toPx(), size.height)) }.pointerInput(Unit) { detectTapGestures { } }.padding(start = 22.dp, end = 28.dp, top = 20.dp, bottom = 8.dp)
            ) {
                Row(Modifier.fillMaxWidth().height(64.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                    DeQuien(estado, sistema, x)
                    Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                        Migas(estado.camino(x))
                        Texto(Paginas.rotulo(estado, x).first, 21f, peso = 700, alto = 1.15f, lineas = 1)
                    }
                }
                Spacer(Modifier.height(10.dp))
                val sel = estado.seleccion(Estado.Z_RENGLONES, x)
                val lista = estado.renglones(x)
                Cambio(x, Modifier.weight(1f).fillMaxWidth()) { y ->
                    Lista(estado.renglones(y), estado.seleccion(Estado.Z_RENGLONES, y), Modifier.fillMaxSize().let { if (y == estado.vista) it.cede(estado.golpe) else it }, alCambiar = estado::tocarValor, alDesplegar = if (Paginas.enGrupos(y)) estado::irAlGrupo else null) { i -> estado.tocar(Estado.Z_RENGLONES, i) }
                }
                Explica(lista.getOrNull(sel)?.explicacion.orEmpty(), Modifier.fillMaxWidth().height(52.dp).padding(start = 4.dp))
                Pistas(estado, Modifier.height(38.dp).padding(start = 4.dp), x)
            }
        }
    }
}

/** De qué son las opciones: la carátula del juego, la foto de la consola o el icono de la app. */
@Composable
private fun DeQuien(estado: Estado, sistema: com.bisel.launcher.Sistema, v: Vista.Lista) {
    val j = estado.juegoDe(v)
    val app = if (v.id == "laapp") estado.app(v.dato) else null
    val consola = if (v.id == "consola" || v.id == "modelo") com.bisel.nucleo.Consolas.porId(v.dato) else null
    if (j != null) ImagenJuego(j, com.bisel.nucleo.Arte.PORTADA, Modifier.fillMaxHeight().aspectRatio(com.bisel.launcher.Caratulas.proporcion(estado.ajustes.copy(imagenJuegos = com.bisel.nucleo.Arte.PORTADA), j.consola).coerceAtMost(1.35f), true).redondo(6)) { PortadaEscrita(j, "") }
    else if (consola != null) DibujoConsola(consola, com.bisel.nucleo.Arte.PORTADA, Modifier.size(64.dp), foto = true)
    else if (app != null) IconoApp(sistema, app, Modifier.size(54.dp))
}

/** Mensaje de unos segundos, en un rincón donde no tapa ni el título ni lo que se está eligiendo. */
@Composable
fun BoxScope.Avisar(a: Aviso?) {
    val c = LocalColores.current
    var visto by remember { mutableStateOf<Aviso?>(null) }
    if (a != null) visto = a
    val r = LocalEstilo.current.ritmo.hasta(160)
    // Siempre en el mismo sitio: sobre la línea de ayuda, que es lo único que se puede tapar un momento.
    AnimatedVisibility(a != null, Modifier.align(Alignment.BottomEnd).padding(end = if (LocalGrande.current) 40.dp else 14.dp, bottom = 5.dp), enter = slideInVertically(tween(r)) { it / 2 } + fadeIn(tween(r)), exit = fadeOut(tween(r))) {
        val x = visto ?: return@AnimatedVisibility
        Row(Modifier.widthIn(max = 440.dp).background(c.fg, esquina(12)), verticalAlignment = Alignment.CenterVertically) {
            // El aviso va al revés que la pantalla, así que el color también es el del otro tema.
            if (x.error) Box(Modifier.padding(start = 9.dp).width(4.dp).height(24.dp).background(if (LocalEstilo.current.oscuro) Claro.gr else Oled.gr, esquina(2)))
            Texto(x.texto, 16f, Modifier.padding(horizontal = 16.dp, vertical = 12.dp), c.on, peso = 600, lineas = 4)
        }
    }
}

/** El contenido cede un poco contra el final de la lista y vuelve. */
@Composable
fun Modifier.cede(g: Golpe?): Modifier {
    val quieto = LocalEstilo.current.ritmo.milis == 0 || LocalEstilo.current.reducido
    val paso = remember { Animatable(0f) }
    LaunchedEffect(g) {
        if (g == null || quieto) return@LaunchedEffect
        paso.animateTo(1f, tween(60))
        paso.animateTo(0f, tween(130, easing = FastOutSlowInEasing))
    }
    return graphicsLayer {
        val v = paso.value * 5.dp.toPx()
        when (g?.hacia) { Direccion.ARRIBA -> translationY = v; Direccion.ABAJO -> translationY = -v; Direccion.IZQUIERDA -> translationX = v; Direccion.DERECHA -> translationX = -v; null -> Unit }
    }
}

/** Batería dibujada: llena según la carga, con un rayo si está enchufada y en rojo cuando queda poca. */
@Composable
fun Bateria(carga: Int, enchufada: Boolean, modifier: Modifier = Modifier) {
    val c = LocalColores.current
    Canvas(modifier.size(25.dp, 12.dp)) {
        val u = size.height / 12f
        val cuerpo = Size(size.width - 3 * u, size.height)
        drawRoundRect(c.mu, Offset(u * .75f, u * .75f), Size(cuerpo.width - 1.5f * u, cuerpo.height - 1.5f * u), CornerRadius(3 * u), Stroke(1.5f * u))
        drawRoundRect(c.mu, Offset(cuerpo.width + .8f * u, 3.8f * u), Size(1.8f * u, 4.4f * u), CornerRadius(u))
        val dentro = (cuerpo.width - 6 * u) * carga.coerceIn(4, 100) / 100f
        drawRoundRect(if (carga <= 15 && !enchufada) c.gr else c.fg, Offset(3 * u, 3 * u), Size(dentro, cuerpo.height - 6 * u), CornerRadius(1.4f * u))
        if (enchufada) {
            val x = cuerpo.width / 2; val y = size.height / 2
            val rayo = Path().apply { moveTo(x + 1.2f * u, y - 5.2f * u); lineTo(x - 3.4f * u, y + .9f * u); lineTo(x - .3f * u, y + .9f * u); lineTo(x - 1.2f * u, y + 5.2f * u); lineTo(x + 3.4f * u, y - .9f * u); lineTo(x + .3f * u, y - .9f * u); close() }
            drawPath(rayo, c.bg, style = Stroke(2.4f * u))
            drawPath(rayo, c.fg)
        }
    }
}

/** Anillo con lo que llevan las descargas. */
@Composable
fun AnilloDescargas(avance: Float, n: Int) {
    val c = LocalColores.current
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(15.dp)) {
            val g = 2.4.dp.toPx()
            val lado = Size(size.width - g, size.height - g)
            drawArc(c.ln, 0f, 360f, false, Offset(g / 2, g / 2), lado, style = Stroke(g))
            drawArc(c.ac, -90f, 360f * avance.coerceIn(.03f, 1f), false, Offset(g / 2, g / 2), lado, style = Stroke(g, cap = StrokeCap.Round))
        }
        if (n > 1) Texto(n.toString(), 14f, color = c.mu, peso = 600)
    }
}

/** La red: los arcos encendidos dicen con qué fuerza llega, de 0 a 3. Tachados, que no hay conexión. */
@Composable
fun Cobertura(nivel: Int?) {
    val c = LocalColores.current
    // El dibujo no llena su lienzo: se recorta lo que sobra a los lados.
    Box(Modifier.size(17.dp, 19.dp), Alignment.Center) {
        val m = Modifier.requiredSize(19.dp)
        if (nivel != 3) Signo(Icono.WIFI_3, 19.dp, if (nivel == null) c.mu else c.mu.copy(alpha = .4f), m)
        if (nivel == null) Signo(Icono.TACHADO, 19.dp, c.gr, m)
        else Signo(when (nivel) { 0 -> Icono.WIFI_0; 1 -> Icono.WIFI_1; 2 -> Icono.WIFI_2; else -> Icono.WIFI_3 }, 19.dp, c.fg, m)
    }
}

/** Botones con lo que hacen. Si no caben todos, los de [antes] tienen el sitio asegurado y los demás se quedan fuera empezando por el final. */
@Composable
fun Teclitas(pistas: List<Pair<String, String>>, modifier: Modifier = Modifier, hueco: Dp = 18.dp, antes: Set<String> = emptySet()) {
    val c = LocalColores.current
    androidx.compose.ui.layout.Layout({
        pistas.forEach { (tecla, texto) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.height(24.dp).widthIn(min = 24.dp).background(c.s2, androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).padding(horizontal = 7.dp), Alignment.Center) { Texto(tecla, 14f, peso = 700, lineas = 1) }
                Texto(texto, 15f, Modifier.padding(start = 7.dp), c.mu, lineas = 1)
            }
        }
    }, modifier) { medibles, limites ->
        val sueltas = limites.copy(minWidth = 0, minHeight = 0)
        val piezas = medibles.map { it.measure(sueltas.copy(maxWidth = androidx.compose.ui.unit.Constraints.Infinity)) }
        val h = hueco.roundToPx()
        var x = 0
        val (fijas, sueltos) = piezas.indices.partition { pistas.getOrNull(it)?.first in antes }
        val puestas = (fijas + sueltos).takeWhile { i -> (x + piezas[i].width <= limites.maxWidth).also { x += piezas[i].width + h } }
        val caben = puestas.sorted().map { piezas[it] }
        val alto = (caben.maxOfOrNull { it.height } ?: 0).coerceIn(limites.minHeight, limites.maxHeight)
        layout((caben.sumOf { it.width } + h * (caben.size - 1).coerceAtLeast(0)).coerceIn(limites.minWidth, limites.maxWidth), alto) {
            var donde = 0
            caben.forEach { it.place(donde, (alto - it.height) / 2); donde += it.width + h }
        }
    }
}

/**
 * La mosca: qué está haciendo Bisel y cuánto le falta. Una sola, en su sitio, aunque haya varias cosas en
 * marcha; las demás se cuentan. Cuando no hay nada, solo queda el número de apps con versión nueva.
 */
@Composable
fun Mosca(lista: List<Actividad>, /** Apps con versión nueva. */ nuevas: Int, modifier: Modifier = Modifier, alTocar: () -> Unit) {
    val c = LocalColores.current
    // Con varias a la vez se van turnando.
    var turno by remember { mutableStateOf(0) }
    LaunchedEffect(lista.size) { turno = 0; while (lista.size > 1) { delay(4_000); turno++ } }
    val a = lista.getOrNull(turno.mod(lista.size.coerceAtLeast(1)))
    val r = LocalEstilo.current.ritmo.hasta(200)
    AnimatedVisibility(a != null || nuevas > 0, modifier, enter = fadeIn(tween(r)), exit = fadeOut(tween(r))) {
        Row(Modifier.height(36.dp).background(c.s1.copy(alpha = .92f), esquina(10)).toque("Actividad") { alTocar() }.padding(horizontal = 12.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            if (a != null) Column(Modifier.width(androidx.compose.foundation.layout.IntrinsicSize.Max).widthIn(max = 300.dp), Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Texto(a.titulo, 14f, Modifier.widthIn(max = 170.dp), peso = 650, alto = 1.15f, lineas = 1)
                    if (a.detalle.isNotEmpty()) Texto(a.detalle.substringBefore(','), 14f, color = c.mu, peso = 600, alto = 1.15f, lineas = 1)
                }
                Barra(a.parte)
            }
            if (lista.size > 1) Texto("+${lista.size - 1}", 14f, color = c.mu, peso = 700, lineas = 1)
            if (nuevas > 0) Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(12.dp)) {
                    val g = 2.dp.toPx(); val x = size.width / 2
                    drawLine(c.ac, Offset(x, size.height), Offset(x, g / 2), g, StrokeCap.Round)
                    drawLine(c.ac, Offset(x, g / 2), Offset(size.width * .12f, size.height * .42f), g, StrokeCap.Round)
                    drawLine(c.ac, Offset(x, g / 2), Offset(size.width * .88f, size.height * .42f), g, StrokeCap.Round)
                }
                Texto(if (a != null) "$nuevas" else if (nuevas == 1) "1 app por actualizar" else "$nuevas apps por actualizar", 14f, peso = 650, lineas = 1)
            }
        }
    }
}

/** Barra fina. Sin saber cuánto falta, un tramo que va y viene o, sin animaciones, la barra entera a media luz. */
@Composable
private fun Barra(parte: Float?) {
    val c = LocalColores.current
    val vaiven = remember { Animatable(0f) }
    val quieta = LocalEstilo.current.ritmo.milis == 0
    LaunchedEffect(parte == null, quieta) { while (parte == null && !quieta) { vaiven.animateTo(1f, tween(1_100, easing = FastOutSlowInEasing)); vaiven.animateTo(0f, tween(1_100, easing = FastOutSlowInEasing)); delay(50) } }
    Canvas(Modifier.fillMaxWidth().height(3.dp)) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(c.ln, size = size, cornerRadius = r)
        if (parte == null && quieta) return@Canvas drawRoundRect(c.ac.copy(alpha = .5f), size = size, cornerRadius = r)
        val w = if (parte == null) size.width * .3f else size.width * parte.coerceIn(.02f, 1f)
        drawRoundRect(c.ac, Offset(if (parte == null) (size.width - w) * vaiven.value else 0f, 0f), Size(w, size.height), r)
    }
}
