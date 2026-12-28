package com.bisel.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.bisel.nucleo.Consola
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Juego
import com.bisel.launcher.Boton
import com.bisel.launcher.Botones
import androidx.compose.ui.unit.dp
import com.bisel.launcher.Estado
import com.bisel.launcher.Vista
import com.bisel.launcher.Caratulas
import com.bisel.nucleo.Arte
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.bisel.launcher.Icono
import com.bisel.launcher.LogosUna
import com.bisel.launcher.Marca
import com.bisel.launcher.MarcaConsola
import kotlinx.coroutines.delay

@Composable
internal fun Estanteria(e: Estado, titulo: String, sobre: String) {
    val v = Vista.Inicio
    val zonas = e.zonas(v)
    val seleccion = e.zonaDe(v)?.first
    val n = zonas.indexOfFirst { it.nombre == seleccion }.coerceAtLeast(0)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cabecera = 42.dp * maxOf(1f, LocalEstilo.current.titulares / 100f)
        val cantidad = e.ajustes.opcionesUna.estantes.takeIf { it > 0 } ?: if (maxHeight < 395.dp) 2 else 3
        val primera = (if (cantidad == 1) n else n - 1).coerceIn(0, (zonas.size - cantidad).coerceAtLeast(0))
        val h = ((maxHeight - cabecera) / cantidad - 26.dp).coerceAtLeast(48.dp)
        Column {
            Row(Modifier.height(cabecera), verticalAlignment = Alignment.CenterVertically) {
                Texto(titulo, 23f * LocalEstilo.current.titulares / 100f, Modifier.weight(1f, false), peso = 700, lineas = 1)
                Texto(sobre, 15f, Modifier.padding(start = 16.dp), LocalColores.current.mu, lineas = 1)
            }
            zonas.drop(primera).take(cantidad).forEach { z ->
                key(z.nombre) {
                    val juegos = e.juegosEstante(z.nombre)
                    val nombre = e.carpetas.find { "fila:" + it.id == z.nombre }?.nombre ?: if (z.nombre == Estado.Z_FAVORITOS) "Favoritos" else "Seguir jugando"
                    val elegido = e.seleccion(z.nombre, v)
                    Texto("$nombre   ·   ${juegos.size}", 15f, Modifier.height(26.dp), peso = 650, lineas = 1)
                    Fila(z, elegido, h) { i, m ->
                        juegos.getOrNull(i)?.let { j -> Portada(j, elegido == i, m.width(h * Caratulas.proporcion(e.ajustes, j.consola)), e.ajustes.titulosVisibles) { e.tocar(z.nombre, i) } }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Indice(e: Estado) {
    val v = Vista.Inicio
    val c = LocalColores.current
    val juegos = e.listaJuegos(v)
    val zonas = e.zonas(v)
    val marcado = e.lugarEn(Estado.Z_JUEGOS, v).coerceIn(0, juegos.lastIndex.coerceAtLeast(0))
    val titulo = juegos.getOrNull(marcado)
    val o = e.ajustes.opcionesUna
    Row(Modifier.fillMaxSize(), Arrangement.spacedBy(14.dp)) {
        zonas.take(2).forEachIndexed { n, z ->
            val sel = e.seleccion(z.nombre, v)
            Column(Modifier.weight(if (n == 0) .3f else .39f).fillMaxHeight().redondo(14).background(c.s1).padding(10.dp)) {
                Texto(if (n == 0) "Consolas" else "Juegos   ·   ${juegos.size}", 19f, Modifier.padding(bottom = 8.dp), peso = 700)
                Rejilla(z, sel, 3.dp, Modifier.weight(1f).fillMaxWidth()) { i, m ->
                    val k = if (n == 0) e.carpetas.getOrNull(i) else null
                    val juego = if (n == 1) juegos.getOrNull(i) else null
                    val texto = k?.nombre ?: juego?.let { nombreVisible(it) }
                    val actual = if (n == 0) i == e.ficha else i == marcado
                    if (texto != null) Row(m.marco(i == sel).redondo(9)
                        .background(if (actual) c.ac.copy(alpha = .14f) else Color.Transparent)
                        .toque(texto, i == sel) { e.tocar(z.nombre, i) }.padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        if (k != null) {
                            val consola = Consolas.porId(k.id)
                            if (consola != null) DibujoConsola(consola, Arte.ICONO, Modifier.size(26.dp))
                            else Texto(if (k.nombre == "Favoritos") "★" else "↻", 17f, Modifier.width(26.dp), c.ac, alto = 1f, lineas = 1)
                        }
                        if (juego != null && o.miniaturas) ImagenJuego(juego, Arte.PORTADA, Modifier.fillMaxHeight(.82f).aspectRatio(.76f).redondo(4)) {
                            PortadaEscrita(juego, juego.titulo.take(2))
                        }
                        Texto(texto, if (n == 0) 16f else 17f, Modifier.weight(1f), peso = if (actual) 700 else 500, lineas = 1)
                        if (k != null) Texto(k.juegos.size.toString(), 15f, color = c.mu, peso = 600)
                        else if (actual) Texto("›", 22f, color = c.ac, peso = 700)
                    }
                }
            }
        }
        if (o.ficha) Column(Modifier.weight(.31f).fillMaxHeight().redondo(14).background(c.s1).padding(14.dp)) {
            titulo?.let { j ->
                val consola = Consolas.porId(j.consola)
                Box(Modifier.weight(1f).fillMaxWidth().redondo(12), Alignment.Center) {
                    if (consola != null && esAcceso(j)) DibujoConsola(consola, Arte.PORTADA, Modifier.fillMaxSize(), foto = true)
                    else ImagenJuego(j, Arte.PORTADA, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Fit) { PortadaEscrita(j, j.titulo) }
                }
                Texto(consola?.nombre ?: j.consola, 15f, Modifier.padding(top = 12.dp), c.mu, peso = 600, lineas = 1)
                if (!esAcceso(j)) Texto(nombreVisible(j), 23f * LocalEstilo.current.titulares / 100f, Modifier.padding(vertical = 5.dp), peso = 750, alto = 1.08f, lineas = 2)
                if (e.ajustes.logoDatos) Texto(jugado(e, j), 15f, color = c.mu, lineas = 2)
            }
        }
    }
}

/** De qué consola es un juego: su logo, su icono o su nombre. El nombre sale también si no hay lo otro. */
@Composable
internal fun MarcaDeConsola(consola: Consola?, nombre: String, como: MarcaConsola, tamano: Int, ancho: Dp, alto: Dp, letra: Float, modifier: Modifier = Modifier, color: Color = LocalColores.current.fg) {
    val escala = tamano / 100f
    val logo = consola?.takeIf { como == MarcaConsola.LOGO }?.let { logoDe(Cuadro(null, consola = it)) }
    // Mientras llega el logo no se escribe el nombre: al pasar de una consola a otra parpadearía.
    var tarda by remember(consola?.id, como) { mutableStateOf(false) }
    LaunchedEffect(consola?.id, como) { delay(300); tarda = true }
    val escrito: @Composable () -> Unit = { Texto(nombre, letra, modifier, color, peso = 700, lineas = 1) }
    when {
        como == MarcaConsola.ICONO && (consola != null || nombre.equals("PC", true)) -> {
            val lado = alto * escala
            if (consola == null || consola.id == "pc") Signo(Icono.MONITOR, lado, modifier = modifier.semantics { contentDescription = nombre })
            else DibujoConsola(consola, Arte.ICONO, modifier.semantics { contentDescription = nombre }.size(lado)) { Signo(Icono.MANDO, lado) }
        }
        logo != null -> {
            val s = logo.intrinsicSize
            val forma = if (s.width > 0 && s.height > 0) s.width / s.height else 2f
            val w = minOf(ancho.value * escala, alto.value * escala * forma)
            Image(logo, nombre, modifier.width(w.dp).height((w / forma).dp), contentScale = ContentScale.Fit)
        }
        como != MarcaConsola.LOGO || tarda || consola == null || Caratulas.candidatas(consola, Arte.LOGO, LocalAjustes.current).isEmpty() -> escrito()
    }
}

/** El logo de un juego en un hueco fijo, para que al pasar de uno a otro no se mueva lo de debajo. Sin logo, su título. */
@Composable
internal fun LogoOTitulo(juego: Juego?, logos: LogosUna, ancho: Dp, alto: Dp, /** Lo que puede crecer sin empujar fuera lo de debajo. */ tope: Dp, modifier: Modifier = Modifier, titulo: @Composable (Modifier) -> Unit) {
    if (!logos.juego || juego == null) return titulo(modifier)
    val escala = logos.juegoTamano / 100f
    val hueco = minOf(alto * escala, tope)
    val logo = logoDe(Cuadro(juego))
    var tarda by remember(juego.id) { mutableStateOf(false) }
    LaunchedEffect(juego.id) { delay(300); tarda = true }
    Box(modifier.heightIn(min = hueco), Alignment.BottomStart) {
        if (logo != null) {
            val s = logo.intrinsicSize
            val forma = if (s.width > 0 && s.height > 0) s.width / s.height else 2f
            val w = minOf(ancho.value * escala, hueco.value * forma)
            Image(logo, juego.titulo, Modifier.width(w.dp).height((w / forma).dp), Alignment.BottomStart, ContentScale.Fit)
        } else if (tarda) titulo(Modifier)
    }
}

@Composable
internal fun GaleriaUna(e: Estado) {
    val v = Vista.Inicio
    val c = LocalColores.current
    val juegos = e.listaJuegos(v)
    val seleccion = e.seleccion(Estado.Z_JUEGOS, v)
    val indice = e.lugarEn(Estado.Z_JUEGOS, v).coerceIn(0, juegos.lastIndex.coerceAtLeast(0))
    val j = juegos.getOrNull(indice)
    val k = e.ficha.coerceIn(0, e.carpetas.lastIndex.coerceAtLeast(0))
    val plataforma = e.carpetas.getOrNull(k) ?: return
    val foco = seleccion < 0
    val o = e.ajustes.opcionesUna
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        // En Inmersivo la consola va algo más abajo y con aire alrededor: puede ser un logo, y es lo único que la nombra.
        val inmersivo = e.inicioEspecial == "Inmersivo"
        val marca = if (inmersivo) o.consola("Inmersivo")!! else MarcaConsola.NOMBRE
        val tamano = o.logosInmersivo.consolaTamano
        val altoMarca = 48.dp
        Row(Modifier.padding(top = if (inmersivo) 12.dp else 0.dp).height(if (marca == MarcaConsola.NOMBRE) 46.dp else maxOf(46.dp, altoMarca * (tamano / 100f) + 20.dp)), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (k > 0) Texto("‹", 24f, Modifier.toque("Anterior") { e.tocar(Estado.Z_FICHAS, k - 1) }.padding(horizontal = 14.dp))
            // Un logo tiene sus propios colores: sobre un relleno del color elegido no se leería.
            val estilo = LocalEstilo.current
            val relleno = estilo.marca == Marca.RELLENO || estilo.marca == Marca.RESPLANDOR
            val conMarco = if (marca != MarcaConsola.NOMBRE && relleno) estilo.copy(marca = Marca.MARCO) else estilo
            CompositionLocalProvider(LocalEstilo provides conMarco) {
                Box(Modifier.marco(foco).toque(plataforma.nombre, foco) { e.tocar(Estado.Z_FICHAS, k) }.padding(horizontal = 16.dp, vertical = 4.dp), Alignment.Center) {
                    MarcaDeConsola(Consolas.porId(plataforma.id), plataforma.nombre, marca, tamano, 230.dp, altoMarca, 17f, color = if (foco && relleno && marca == MarcaConsola.NOMBRE) c.so else c.fg)
                }
            }
            if (k < e.carpetas.lastIndex) Texto("›", 24f, Modifier.toque("Siguiente") { e.tocar(Estado.Z_FICHAS, k + 1) }.padding(horizontal = 14.dp))
        }
        if (j == null) {
            Texto("Sin juegos", 20f)
            return@Column
        }
        val datos = listOf("${indice + 1} de ${juegos.size}", jugado(e, j)).joinToString("   ·   ")
        if (e.inicioEspecial == "Carrusel") {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                // Con pocas a la vista sobra ancho: se quedan juntas en el centro, no en los bordes.
                val paso = minOf(maxWidth / (o.lados * 2 + .4f), maxHeight * .72f)
                for (i in maxOf(0, indice - o.lados)..minOf(juegos.lastIndex, indice + o.lados)) {
                    val distancia = kotlin.math.abs(i - indice)
                    // El hueco mide lo que la carátula: así las de formas distintas quedan centradas a la misma altura.
                    val forma = Caratulas.proporcion(e.ajustes, juegos[i].consola)
                    val ancho = minOf(paso * (if (distancia == 0) 1.18f else o.ladosTamano / 100f), maxHeight * (1f - .16f * distancia) * forma)
                    val alto = ancho / forma
                    val x = paso * ((i - indice).toFloat() + if (i > indice) .08f else if (i < indice) -.08f else 0f)
                    key(juegos[i].id, i) {
                        val ms = LocalEstilo.current.recorre
                        val pos by animateDpAsState(x, tween(ms), label = "posición")
                        val w by animateDpAsState(ancho, tween(ms), label = "ancho")
                        val h by animateDpAsState(alto, tween(ms), label = "alto")
                        Portada(juegos[i], seleccion == i, Modifier.offset(x = pos).size(w, h), false) { e.tocar(Estado.Z_JUEGOS, i) }
                    }
                }
            }
            Titular(j.titulo, 27f, lineas = 1)
            if (e.ajustes.logoDatos) Texto(datos, 15f, color = c.mu)
        } else {
            val accion = Botones.de(e, v)[Boton.A]
            BoxWithConstraints(Modifier.weight(2.35f).fillMaxWidth(), Alignment.CenterStart) {
                // Con la letra grande no cabe todo: el título se queda en un renglón y nada se corta a la mitad.
                val estilo = LocalEstilo.current
                val largo = nombreVisible(j).length
                val normal = if (largo <= 15) 57f else if (largo <= 40) 40f else 30f
                val justo = maxHeight < (normal * (if (largo <= 15) 1.1f else 2.1f) * estilo.titulares / 100f + 48f + 68f * estilo.letra / 100f).dp
                val tam = if (justo) minOf(normal, 34f) * minOf(1f, 100f / estilo.titulares) else normal
                Column {
                    val hueco = this@BoxWithConstraints.maxWidth * .56f
                    LogoOTitulo(j.takeIf { !esAcceso(it) }, o.logosInmersivo, minOf(hueco, 380.dp), if (justo) 72.dp else 118.dp, (this@BoxWithConstraints.maxHeight - (if (justo) 8f + 58f * estilo.letra / 100f else 28f + 68f * estilo.letra / 100f).dp).coerceAtLeast(40.dp), Modifier.widthIn(max = hueco).weight(1f, false).padding(vertical = if (justo) 2.dp else if (o.logosInmersivo.juego) 9.dp else 5.dp)) { m ->
                        Titular(nombreVisible(j), tam, m, lineas = if (justo) 1 else 2)
                    }
                    if (e.ajustes.logoDatos) Texto(jugado(e, j), if (justo) 15f else 16f, Modifier.padding(bottom = if (justo) 5.dp else 12.dp), peso = 550, lineas = 1)
                    if (o.boton && accion != null && accion.texto.isNotBlank()) {
                        Row(Modifier.redondo(26).background(c.ac).toque(accion.texto) {
                            if (e.vista == v) e.pulsar(Boton.A)
                        }.padding(horizontal = 22.dp, vertical = if (justo) 4.dp else 9.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Texto("A", 17f, color = c.on, peso = 700)
                            Texto(accion.texto, 17f, color = c.on, peso = 700, lineas = 1)
                        }
                    }
                }
            }
            Texto("${plataforma.nombre}   ·   ${indice + 1} de ${juegos.size}", 15f,
                Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 5.dp), peso = 650, lineas = 1)
            BoxWithConstraints(Modifier.weight(o.tira / 100f).fillMaxWidth()) {
                val h = maxHeight
                val zona = e.zonas(v).firstOrNull { it.nombre == Estado.Z_JUEGOS } ?: return@BoxWithConstraints
                key(k) {
                    Fila(zona, seleccion, h) { i, m ->
                        juegos.getOrNull(i)?.let { juego -> Portada(juego, i == seleccion, m.width(h * Caratulas.proporcion(e.ajustes, juego.consola)), e.ajustes.titulosVisibles) { e.tocar(Estado.Z_JUEGOS, i) } }
                    }
                }
            }
        }
    }
}

private fun esAcceso(j: Juego) = j.titulo.equals(j.consola, ignoreCase = true) && Consolas.porId(j.consola) != null
private fun nombreVisible(j: Juego) = if (esAcceso(j)) Consolas.porId(j.consola)?.nombre ?: j.titulo else j.titulo

@Composable
internal fun FondoInmersivo(e: Estado) {
    val juegos = e.listaJuegos(Vista.Inicio)
    val j = juegos.getOrNull(e.lugarEn(Estado.Z_JUEGOS, Vista.Inicio)) ?: juegos.firstOrNull() ?: return
    val c = LocalColores.current
    val sombra = e.ajustes.opcionesUna.sombra / 100f
    Cambio(j, Modifier.fillMaxSize(), true, clave = { it.id }) { actual ->
        Box(Modifier.fillMaxSize().background(c.bg)) {
            val consola = Consolas.porId(actual.consola)
            if (esAcceso(actual) && consola != null) {
                DibujoConsola(consola, Arte.PORTADA, Modifier.align(Alignment.CenterEnd).fillMaxWidth(.62f).fillMaxHeight(.76f), foto = true)
            } else ArteDe(Cuadro(actual, foco = .68f), Modifier.align(Alignment.CenterEnd).fillMaxWidth(.89f).fillMaxHeight())
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
                0f to c.bg, .12f to c.bg, .36f to c.bg.copy(alpha = .86f * sombra),
                .62f to c.bg.copy(alpha = .24f * sombra), .85f to Color.Transparent)))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                0f to c.bg.copy(alpha = .89f), .24f to Color.Transparent,
                .54f to Color.Transparent, .79f to c.bg.copy(alpha = .84f * sombra), 1f to c.bg)))
        }
    }
}
