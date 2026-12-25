package com.bisel.launcher.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bisel.launcher.Aviso
import com.bisel.launcher.Dialogo
import com.bisel.launcher.Estado
import com.bisel.launcher.Paginas
import com.bisel.launcher.Vista
import com.bisel.nucleo.Direccion
import com.bisel.nucleo.Juego
import com.bisel.nucleo.Zona
import kotlinx.coroutines.delay

// Lo que se pone encima de todo: preguntas, menú rápido, avisos y el arte del juego que se abre.

/** Pregunta con las respuestas en fila. La que no estropea nada va primero y empieza elegida. */
@Composable
fun BoxScope.Pregunta(estado: Estado) {
    val d = estado.dialogo
    // Mientras se va, sigue enseñando lo que decía.
    var visto by remember { mutableStateOf<Dialogo?>(null) }
    if (d != null) visto = d
    val c = LocalColores.current
    AnimatedVisibility(d != null, Modifier.fillMaxSize(), enter = fadeIn(tween(140)), exit = fadeOut(tween(110))) {
        val x = visto ?: return@AnimatedVisibility
        Box(Modifier.fillMaxSize().background(c.bg.copy(alpha = .74f)).pointerInput(Unit) { detectTapGestures { } }, Alignment.Center) {
            Column(
                Modifier.animateEnterExit(enter = scaleIn(tween(140, easing = FastOutSlowInEasing), .96f)).widthIn(max = 500.dp).fillMaxWidth(.92f).background(c.s2, esquina(18)).padding(24.dp),
                Arrangement.spacedBy(10.dp)
            ) {
                Texto(x.titulo, 23f, peso = 700, alto = 1.15f, lineas = 3)
                Texto(x.texto, 16f, color = c.fg.copy(alpha = .8f), alto = 1.4f)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                    x.opciones.forEachIndexed { i, (texto, _) ->
                        val esta = i == estado.eleccion
                        Box(Modifier.weight(if (texto.length > 18) 1.4f else 1f).height(54.dp).fila(esta, 12, c.ln).toque(texto, esta) { estado.responder(i) }.padding(horizontal = 12.dp), Alignment.Center) { Texto(texto, 16f, color = tintaFila(esta), peso = 650, lineas = 1) }
                    }
                }
            }
        }
    }
}

/** Panel lateral que sale con Select esté donde esté uno. */
@Composable
fun BoxScope.MenuRapido(estado: Estado) {
    val c = LocalColores.current
    AnimatedVisibility(estado.rapido, Modifier.fillMaxSize(), enter = fadeIn(tween(180)), exit = fadeOut(tween(140))) {
        val lista = estado.renglonesRapido
        Box(Modifier.fillMaxSize().background(c.bg.copy(alpha = .55f)).pointerInput(Unit) { detectTapGestures { estado.cerrarRapido() } }) {
            Column(
                Modifier.align(Alignment.CenterEnd).animateEnterExit(slideInHorizontally(tween(180, easing = FastOutSlowInEasing)) { it }, slideOutHorizontally(tween(140)) { it })
                    .fillMaxHeight().width(380.dp).background(c.bg).drawBehind { drawRect(c.ln, size = Size(1.dp.toPx(), size.height)) }.pointerInput(Unit) { detectTapGestures { } }.padding(start = 18.dp, end = 26.dp, top = 22.dp, bottom = 16.dp),
                Arrangement.spacedBy(12.dp)
            ) {
                Row(Modifier.padding(horizontal = 14.dp).fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Texto("Menú rápido", 20f, peso = 700, lineas = 1); Hora(estado) }
                if (lista.isNotEmpty()) Lista(lista, estado.enRapido, Modifier.weight(1f).fillMaxWidth(), alCambiar = estado::tocarValorRapido) { i -> estado.tocarRapido(i) }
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
    AnimatedVisibility(esta, Modifier.fillMaxSize(), enter = fadeIn(tween(180)), exit = fadeOut(tween(140))) {
        val x = vista ?: return@AnimatedVisibility
        Box(Modifier.fillMaxSize().background(c.bg.copy(alpha = .62f)).pointerInput(Unit) { detectTapGestures { estado.volver() } }) {
            Column(
                Modifier.align(Alignment.CenterEnd).animateEnterExit(slideInHorizontally(tween(200, easing = FastOutSlowInEasing)) { it }, slideOutHorizontally(tween(140)) { it })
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
                    Lista(estado.renglones(y), estado.seleccion(Estado.Z_RENGLONES, y), Modifier.fillMaxSize().let { if (y == estado.vista) it.cede(estado) else it }, alCambiar = estado::tocarValor) { i -> estado.tocar(Estado.Z_RENGLONES, i) }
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
fun BoxScope.Avisar(estado: Estado) {
    val c = LocalColores.current
    val a = estado.aviso
    var visto by remember { mutableStateOf<Aviso?>(null) }
    if (a != null) visto = a
    // En Ajustes, abajo está la explicación de lo elegido: el aviso sale arriba, como al escribir.
    val tecleando = estado.vista == Vista.Escribir || estado.vista == Vista.Buscar || estado.enDosPaneles(estado.vista)
    val donde = if (tecleando) Modifier.align(Alignment.TopEnd).padding(top = 64.dp) else if (estado.enHoja(estado.vista) && !estado.doble) Modifier.align(Alignment.BottomStart).padding(start = 40.dp, bottom = 54.dp)
        else Modifier.align(Alignment.BottomEnd).padding(bottom = 54.dp)
    AnimatedVisibility(a != null, donde.padding(end = if (estado.doble) 14.dp else 40.dp), enter = slideInVertically(tween(160)) { if (tecleando) -it / 2 else it / 2 } + fadeIn(tween(160)), exit = fadeOut(tween(160))) {
        val x = visto ?: return@AnimatedVisibility
        Row(Modifier.widthIn(max = 440.dp).background(c.fg, esquina(12)), verticalAlignment = Alignment.CenterVertically) {
            if (x.error) Box(Modifier.padding(start = 9.dp).width(4.dp).height(24.dp).background(c.ac, esquina(2)))
            Texto(x.texto, 16f, Modifier.padding(horizontal = 16.dp, vertical = 12.dp), c.on, peso = 600, lineas = 4)
        }
    }
}

/** Al jugar, la interfaz se retira y queda el arte del juego creciendo hasta que el emulador aparece. */
@Composable
fun Abriendo(juego: Juego) {
    val c = LocalColores.current
    val ve = remember { Animatable(0f) }
    val crece = remember { Animatable(1f) }
    // Un momento para que el arte esté cargado: si no, se vería un parpadeo negro.
    LaunchedEffect(Unit) { delay(90); ve.animateTo(1f, tween(180)) }
    LaunchedEffect(Unit) { crece.animateTo(1.05f, tween(3_000, easing = LinearEasing)) }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = ve.value }.background(c.bg)) {
        ArteVivo(Cuadro(juego), Modifier.fillMaxSize().graphicsLayer { scaleX = crece.value; scaleY = crece.value })
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(.55f to Color.Transparent, 1f to c.bg.copy(alpha = .92f))))
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 40.dp, vertical = 34.dp), Arrangement.spacedBy(4.dp)) {
            Texto("Abriendo", 17f, color = c.fg.copy(alpha = .8f), peso = 600)
            Titular(juego.titulo, if (juego.titulo.length > 26) 30f else 40f, lineas = 2)
        }
    }
}

/** El contenido cede un poco contra el final de la lista y vuelve. */
@Composable
fun Modifier.cede(estado: Estado): Modifier {
    val g = estado.golpe
    val quieto = LocalAjustes.current.ritmo.milis == 0
    val paso = remember { Animatable(0f) }
    LaunchedEffect(g) {
        if (g == null || quieto) return@LaunchedEffect
        paso.animateTo(1f, tween(60))
        paso.animateTo(0f, tween(130, easing = FastOutSlowInEasing))
    }
    return graphicsLayer {
        val v = paso.value * 9.dp.toPx()
        when (g?.hacia) { Direccion.ARRIBA -> translationY = v; Direccion.ABAJO -> translationY = -v; Direccion.IZQUIERDA -> translationX = v; Direccion.DERECHA -> translationX = -v; null -> Unit }
    }
}

/** Batería dibujada: llena según la carga, con un rayo si está enchufada y en el color de acento cuando queda poca. */
@Composable
fun Bateria(carga: Int, enchufada: Boolean, modifier: Modifier = Modifier) {
    val c = LocalColores.current
    Canvas(modifier.size(25.dp, 12.dp)) {
        val u = size.height / 12f
        val cuerpo = Size(size.width - 3 * u, size.height)
        drawRoundRect(c.mu, Offset(u * .75f, u * .75f), Size(cuerpo.width - 1.5f * u, cuerpo.height - 1.5f * u), CornerRadius(3 * u), Stroke(1.5f * u))
        drawRoundRect(c.mu, Offset(cuerpo.width + .8f * u, 3.8f * u), Size(1.8f * u, 4.4f * u), CornerRadius(u))
        val dentro = (cuerpo.width - 6 * u) * carga.coerceIn(4, 100) / 100f
        drawRoundRect(if (carga <= 15 && !enchufada) c.ac else c.fg, Offset(3 * u, 3 * u), Size(dentro, cuerpo.height - 6 * u), CornerRadius(1.4f * u))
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

/** Sin conexión: tres arcos tachados. */
@Composable
fun SinRed() {
    val c = LocalColores.current
    Canvas(Modifier.size(17.dp, 14.dp)) {
        val g = 1.7.dp.toPx()
        val x = size.width / 2; val y = size.height * .92f
        listOf(.3f, .62f, .94f).forEach { r -> val w = size.height * r; drawArc(c.mu, 225f, 90f, false, Offset(x - w, y - w), Size(w * 2, w * 2), style = Stroke(g, cap = StrokeCap.Round)) }
        drawLine(c.ac, Offset(size.width * .1f, 0f), Offset(size.width * .9f, size.height), g, StrokeCap.Round)
    }
}

/** Botones con lo que hacen. Los que no caben se quedan fuera, empezando por el final. */
@Composable
fun Teclitas(pistas: List<Pair<String, String>>, modifier: Modifier = Modifier, hueco: Dp = 18.dp) {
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
        val caben = piezas.takeWhile { p -> (x + p.width <= limites.maxWidth).also { x += p.width + h } }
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
fun Mosca(estado: Estado, modifier: Modifier = Modifier) {
    val c = LocalColores.current
    val lista = estado.enMosca
    val nuevas = estado.porActualizar
    // Con varias a la vez se van turnando.
    var turno by remember { mutableStateOf(0) }
    LaunchedEffect(lista.size) { turno = 0; while (lista.size > 1) { delay(4_000); turno++ } }
    val a = lista.getOrNull(turno.mod(lista.size.coerceAtLeast(1)))
    AnimatedVisibility((a != null || nuevas > 0) && !estado.enAsistente, modifier, enter = fadeIn(tween(200)), exit = fadeOut(tween(200))) {
        Row(Modifier.height(36.dp).background(c.s1.copy(alpha = .92f), esquina(10)).toque("Actividad") { estado.ir(Vista.Lista("actividad")) }.padding(horizontal = 12.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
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

/** Barra fina. Sin saber cuánto falta, un tramo que va y viene. */
@Composable
private fun Barra(parte: Float?) {
    val c = LocalColores.current
    val vaiven = remember { Animatable(0f) }
    LaunchedEffect(parte == null) { while (parte == null) { vaiven.animateTo(1f, tween(1_100, easing = FastOutSlowInEasing)); vaiven.animateTo(0f, tween(1_100, easing = FastOutSlowInEasing)); delay(50) } }
    Canvas(Modifier.fillMaxWidth().height(3.dp)) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(c.ln, size = size, cornerRadius = r)
        val w = if (parte == null) size.width * .3f else size.width * parte.coerceIn(.02f, 1f)
        drawRoundRect(c.ac, Offset(if (parte == null) (size.width - w) * vaiven.value else 0f, 0f), Size(w, size.height), r)
    }
}
