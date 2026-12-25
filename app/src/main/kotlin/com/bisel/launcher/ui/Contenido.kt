package com.bisel.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.bisel.launcher.Caratulas
import com.bisel.launcher.Categoria
import com.bisel.launcher.Descargas
import com.bisel.launcher.Estado
import com.bisel.launcher.Imagen
import com.bisel.launcher.Paginas
import com.bisel.launcher.Renglon
import com.bisel.launcher.Sistema
import com.bisel.launcher.Teclado
import com.bisel.launcher.Tema
import com.bisel.launcher.Vista
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Destino
import com.bisel.nucleo.Juego
import com.bisel.nucleo.Zona

fun corto(juego: Juego): String = Consolas.porId(juego.consola)?.corto ?: juego.consola

fun cuantos(n: Int, uno: String = "juego"): String = if (n == 1) "1 $uno" else "$n ${uno}s"

/** Barra de secciones, con los botones que las cambian. */
@Composable
fun Secciones(estado: Estado, modifier: Modifier = Modifier, v: Vista = estado.vista) {
    val c = LocalColores.current
    val actual = if (v == Vista.Inicio) com.bisel.launcher.Pestana.JUEGOS else estado.pestana
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (v is Vista.Asistente || (estado.vista == Vista.Escribir && estado.escritura?.vuelta is Vista.Asistente)) {
            Texto("Configuración inicial", 16f, color = c.mu, peso = 600, lineas = 1)
            return@Row
        }
        Boton("L1") { estado.pestana(-1) }
        Spacer(Modifier.width(4.dp))
        estado.pestanas.forEach { p ->
            val esta = actual == p
            Box(Modifier.height(44.dp).toque(p.nombre, esta) { estado.abrir(p) }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                Texto(p.nombre, 16f, color = if (esta) c.fg else c.mu, peso = 600, lineas = 1)
            }
        }
        Spacer(Modifier.width(4.dp))
        Boton("R1") { estado.pestana(1) }
    }
}

@Composable
private fun Boton(nombre: String, alTocar: () -> Unit) {
    val c = LocalColores.current
    Box(Modifier.height(44.dp).toque(nombre, alTocar = alTocar), Alignment.Center) {
        Box(Modifier.border(1.dp, c.ln, RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) { Texto(nombre, 12f, color = c.mu, peso = 700) }
    }
}

@Composable
fun Pistas(estado: Estado, modifier: Modifier = Modifier, v: Vista = estado.vista) {
    if (!LocalAjustes.current.pistas) return Spacer(Modifier.height(16.dp))
    val c = LocalColores.current
    val cambiados = LocalAjustes.current.botonesCambiados
    val renglon = if (v is Vista.Lista || v is Vista.Asistente) estado.renglones.getOrNull(estado.seleccion(Estado.Z_RENGLONES)) else null
    val pistas = when (v) {
        Vista.Inicio -> listOf("A" to "Abrir", "X" to "Jugar con", "Y" to "Favorito", if (estado.doble) "Select" to "Cambiar pantallas" else "Start" to "Jugar")
        is Vista.Carpeta -> listOf("A" to "Abrir", "B" to "Volver", "Start" to "Jugar", "L2 R2" to "Tamaño")
        is Vista.Ficha -> listOf("A" to "Elegir", "B" to "Volver", "Start" to (if (estado.juegoFicha?.remoto != null) "Descargar" else "Jugar"), "Y" to "Favorito")
        Vista.Pc, Vista.Apps -> listOf("A" to "Abrir", "B" to "Volver")
        Vista.Buscar, Vista.Escribir -> listOf("A" to "Escribir", "X" to "Borrar", "Y" to "Espacio", "B" to "Volver") + if (v == Vista.Escribir) listOf("Start" to "Hecho") else emptyList()
        is Vista.Logros -> listOf("B" to "Volver")
        is Vista.Corregir -> listOf("A" to "Poner esta", "B" to "Volver")
        is Vista.Asistente -> listOf("A" to "Elegir", "B" to "Atrás", "Start" to "Siguiente")
        is Vista.Lista -> listOfNotNull(("A" to "Elegir").takeIf { renglon?.abrir != null || renglon?.cambiar != null }, ("‹ ›" to "Cambiar").takeIf { renglon?.cambiar != null }, "B" to "Volver")
    }
    Row(modifier, Arrangement.spacedBy(18.dp), Alignment.CenterVertically) {
        pistas.forEach { (tecla, texto) ->
            val impresa = if (cambiados) when (tecla) { "A" -> "B"; "B" -> "A"; else -> tecla } else tecla
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.height(20.dp).background(c.s2, RoundedCornerShape(10.dp)).padding(horizontal = 7.dp), Alignment.Center) { Texto(impresa, 12f, peso = 700, lineas = 1) }
                Texto(texto, 13f, Modifier.padding(start = 7.dp), c.mu, lineas = 1)
            }
        }
    }
}

/** Todo lo que se maneja con el mando: listas, rejillas y botones de la vista actual. */
@Composable
fun Contenido(estado: Estado, sistema: Sistema, modifier: Modifier = Modifier, v: Vista = estado.vista) {
    Column(modifier) {
        when (v) {
            Vista.Inicio, is Vista.Carpeta -> if (estado.zonas(v).none { it.total > 0 }) Vacio(estado) else Juegos(estado, v)
            is Vista.Ficha -> Ficha(estado)
            Vista.Pc -> Pc(estado, sistema)
            Vista.Apps -> Apps(estado, sistema, estado.apps, Modifier.weight(1f))
            Vista.Buscar -> Buscar(estado)
            Vista.Escribir -> Escribir(estado)
            is Vista.Logros -> Logros(estado, v)
            is Vista.Corregir -> Corregir(estado, v)
            is Vista.Lista, is Vista.Asistente -> Renglones(estado)
        }
    }
}

@Composable
private fun ColumnScope.Mensaje(titulo: String, texto: String, boton: String = "", alPulsar: () -> Unit = {}) {
    val c = LocalColores.current
    Column(Modifier.weight(1f).fillMaxWidth(), Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
        Titular(titulo, 34f)
        Texto(texto, 17f, Modifier.width(440.dp), c.mu, alto = 1.45f)
        if (boton.isNotEmpty()) {
            Box(Modifier.padding(top = 6.dp).height(52.dp).background(c.fg, esquina(12)).toque(boton, alTocar = alPulsar).padding(horizontal = 22.dp), Alignment.Center) {
                Texto(boton, 17f, color = c.on, peso = 700)
            }
        }
    }
}

@Composable
private fun ColumnScope.Vacio(estado: Estado) = when {
    !estado.acceso -> Mensaje("Falta un permiso", "Para encontrar tus ROMs y sus carátulas, Bisel necesita acceso a los archivos.", "Dar permiso") { estado.aceptar() }
    estado.buscando -> Mensaje("Buscando juegos", "La primera vez puede tardar un poco.")
    estado.todas.isNotEmpty() -> Mensaje("Todo está oculto", "En Ajustes, Distribución, Categorías, puedes volver a mostrar tus consolas.")
    else -> Mensaje("No hay juegos todavía", "Elige la carpeta que contiene tus consolas. Cada subcarpeta (ps2, switch, 3ds) será una categoría.", "Elegir carpeta") { estado.aceptar() }
}

private fun List<Zona>.de(nombre: String) = firstOrNull { it.nombre == nombre && it.total > 0 }

@Composable
private fun ColumnScope.Juegos(estado: Estado, v: Vista) {
    val c = LocalColores.current
    val zonas = estado.zonas(v)
    val tema = estado.ajustes.tema

    zonas.de(Estado.Z_RECIENTES)?.let { z ->
        if (estado.doble) Texto("Seguir jugando", 14f, Modifier.padding(bottom = 4.dp), c.mu, peso = 600)
        val sel = estado.seleccion(Estado.Z_RECIENTES, v)
        Fila(z, sel, if (estado.doble) 126.dp else 122.dp) { i, m -> estado.filaReciente.getOrNull(i)?.let { Portada(it, i == sel, m, conTitulo = false) { estado.tocar(Estado.Z_RECIENTES, i) } } }
        Spacer(Modifier.height(10.dp))
    }
    zonas.de(Estado.Z_FICHAS)?.let { z ->
        val sel = estado.seleccion(Estado.Z_FICHAS, v)
        Fila(z, sel, 46.dp) { i, m ->
            estado.carpetas.getOrNull(i)?.let { k ->
                val activa = i == estado.ficha
                Box(m.border(2.dp, if (i == sel) c.ac else Color.Transparent, esquina(11)).padding(3.dp).background(if (activa) c.fg else Color.Transparent, esquina(9)).toque(k.nombre, activa) { estado.tocar(Estado.Z_FICHAS, i) }.padding(horizontal = 11.dp), Alignment.Center) {
                    Texto(k.corto, 15f, color = if (activa) c.on else c.fg, peso = 600, lineas = 1)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
    zonas.de(Estado.Z_CONSOLAS)?.let { z ->
        if (tema == Tema.ESCAPARATE && estado.doble) Texto("Consolas", 14f, Modifier.padding(bottom = 4.dp), c.mu, peso = 600)
        val sel = estado.seleccion(Estado.Z_CONSOLAS, v)
        Rejilla(z, sel, if (tema == Tema.CARTEL) 3.dp else 5.dp, Modifier.weight(1f).fillMaxWidth()) { i, m ->
            estado.carpetas.getOrNull(i)?.let { k ->
                val toque = { estado.tocar(Estado.Z_CONSOLAS, i) }
                when (tema) {
                    Tema.CARTEL -> Linea(k.nombre, cuantos(k.juegos.size), k.juegos, i == sel, z.columnas <= 2, m, 19f, false, toque)
                    Tema.PANORAMICO -> Ancha(k.nombre, cuantos(k.juegos.size), k.juegos, i == sel, m, toque)
                    Tema.TIPOGRAFICO -> Letra(k, i == sel, z.columnas == 1, m, toque)
                    else -> Consola(k, i == sel, m, toque)
                }
            }
        }
    }
    zonas.de(Estado.Z_JUEGOS)?.let { z ->
        val sel = estado.seleccion(Estado.Z_JUEGOS, v)
        val lista = estado.listaJuegos(v)
        val enLista = tema == Tema.CARTEL || tema == Tema.TIPOGRAFICO
        Rejilla(z, sel, if (enLista) 3.dp else 6.dp, Modifier.weight(1f).fillMaxWidth()) { i, m ->
            lista.getOrNull(i)?.let { j ->
                val toque = { estado.tocar(Estado.Z_JUEGOS, i) }
                val detalle = if (j.remoto != null) "En RomM" else tiempo(estado, j)
                when (tema) {
                    Tema.CARTEL -> Linea(j.titulo, detalle, listOf(j), i == sel, z.columnas <= 2, m, 18f, j.remoto != null, toque)
                    Tema.TIPOGRAFICO -> Linea(j.titulo, detalle, null, i == sel, z.columnas == 1, m, if (z.columnas == 1) 25f else 18f, j.remoto != null, toque)
                    Tema.PANORAMICO -> Ancha(j.titulo, detalle, listOf(j), i == sel, m, toque)
                    else -> Portada(j, i == sel, m, alTocar = toque)
                }
            }
        }
    }
}

/** Fila que se desplaza en horizontal, con celdas del ancho de su contenido. */
@Composable
fun Fila(zona: Zona, elegido: Int, alto: Dp, celda: @Composable (Int, Modifier) -> Unit) {
    val s = rememberLazyListState()
    LaunchedEffect(elegido, zona.total) {
        if (elegido >= 0) {
            val info = s.layoutInfo
            val v = info.visibleItemsInfo.firstOrNull { it.index == elegido }
            when {
                v == null -> s.scrollToItem((elegido - 1).coerceAtLeast(0))
                v.offset < info.viewportStartOffset -> s.scrollBy((v.offset - info.viewportStartOffset).toFloat())
                v.offset + v.size > info.viewportEndOffset -> s.scrollBy((v.offset + v.size - info.viewportEndOffset).toFloat())
            }
        }
    }
    LazyRow(Modifier.fillMaxWidth().height(alto), s, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        items(zona.total) { i -> celda(i, Modifier.fillMaxHeight()) }
    }
}

@Composable
fun Portada(juego: Juego, elegida: Boolean, modifier: Modifier, conTitulo: Boolean = LocalAjustes.current.titulosVisibles, alTocar: () -> Unit) {
    val a = LocalAjustes.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f, false), Alignment.Center) {
            Box(Modifier.aspectRatio(Caratulas.proporcion(a, juego.consola), matchHeightConstraintsFirst = true).marco(elegida).toque(juego.titulo, elegida, alTocar)) {
                ImagenJuego(juego, Imagen.PORTADA, Modifier.fillMaxSize().redondo(7).alpha(if (juego.remoto != null) .5f else 1f)) { PortadaEscrita(juego, corto(juego)) }
                if (juego.remoto != null) Bajar(Modifier.align(Alignment.BottomEnd).padding(6.dp))
            }
        }
        if (conTitulo) Texto(juego.titulo, 13f, Modifier.padding(horizontal = 6.dp), if (elegida) LocalColores.current.fg else LocalColores.current.mu, peso = 600, alto = 1.25f, lineas = 1, alinear = TextAlign.Center)
    }
}

/** Marca de lo que está en RomM y aún no se ha descargado. */
@Composable
private fun Bajar(modifier: Modifier) {
    val c = LocalColores.current
    Canvas(modifier.size(20.dp).background(c.fg, CircleShape)) {
        val g = 2.dp.toPx()
        val m = size.width / 2
        drawLine(c.on, Offset(m, size.height * .25f), Offset(m, size.height * .72f), g, StrokeCap.Round)
        drawLine(c.on, Offset(m - size.width * .19f, size.height * .53f), Offset(m, size.height * .74f), g, StrokeCap.Round)
        drawLine(c.on, Offset(m + size.width * .19f, size.height * .53f), Offset(m, size.height * .74f), g, StrokeCap.Round)
    }
}

@Composable
private fun Consola(k: Categoria, elegida: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val c = LocalColores.current
    BoxWithConstraints(modifier.marco(elegida, 14).redondo(10).background(c.s1).toque(k.nombre, elegida, alTocar)) {
        val estrecha = maxWidth < 100.dp
        if (maxHeight > maxWidth * .9f) Column(Modifier.fillMaxSize()) {
            // Más alta que ancha: el arte arriba y el nombre debajo, para que quepa entero.
            ImagenJuego(k.juegos.first(), Imagen.PORTADA, Modifier.weight(1f).fillMaxWidth(), k.juegos) { Titulos(k, if (estrecha) 11f else 13f) }
            Column(Modifier.padding(horizontal = if (estrecha) 7.dp else 11.dp, vertical = if (estrecha) 6.dp else 8.dp)) {
                Texto(k.corto, if (!estrecha) 18f else if (k.corto.length > 7) 12.5f else 15f, peso = 750, alto = 1.1f, juntar = -.02f, lineas = 1)
                Texto(if (estrecha) k.juegos.size.toString() else cuantos(k.juegos.size), if (estrecha) 12f else 13f, color = c.mu, alto = 1.2f, lineas = 1)
            }
        } else {
            ImagenJuego(k.juegos.first(), Imagen.FONDO, Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(maxWidth * .72f).fundido(0f to Color.Transparent, .8f to Color.Black), k.juegos)
            Column(Modifier.fillMaxHeight().padding(start = 12.dp, top = 10.dp, bottom = 9.dp), Arrangement.SpaceBetween) {
                Texto(k.corto, if (k.corto.length > 8) 16f else 19f, peso = 750, alto = 1f, juntar = -.02f, lineas = 1)
                Texto(cuantos(k.juegos.size), 13f, color = c.mu, lineas = 1)
            }
        }
    }
}

/** Una consola sin ninguna carátula enseña los títulos de sus juegos. */
@Composable
private fun Titulos(k: Categoria, tam: Float) {
    Column(Modifier.fillMaxSize().background(LocalColores.current.s2).padding((tam * .6f).dp), Arrangement.spacedBy(6.dp)) {
        k.juegos.take(5).forEach { Texto(it.titulo, tam, color = LocalColores.current.mu, peso = 600, alto = 1.15f, lineas = 2) }
    }
}

@Composable
private fun Ancha(titulo: String, detalle: String, juegos: List<Juego>, elegida: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val c = LocalColores.current
    val j = juegos.first()
    Column(modifier.toque(titulo, elegida, alTocar)) {
        Box(Modifier.weight(1f).fillMaxWidth().marco(elegida)) {
            ImagenJuego(j, Imagen.FONDO, Modifier.fillMaxSize().redondo(7).alpha(if (j.remoto != null) .5f else 1f), juegos) { Box(Modifier.fillMaxSize().background(c.s2)) }
        }
        Column(Modifier.padding(start = 6.dp, end = 4.dp, top = 1.dp)) {
            Texto(titulo, 14f, peso = 600, alto = 1.2f, lineas = 1)
            Texto(detalle, 13f, color = c.mu, alto = 1.2f, lineas = 1)
        }
    }
}

@Composable
private fun Linea(titulo: String, detalle: String, juegos: List<Juego>?, elegido: Boolean, conDetalle: Boolean, modifier: Modifier, tam: Float, apagado: Boolean, alTocar: () -> Unit) {
    val c = LocalColores.current
    val color = if (elegido) c.on else if (apagado) c.mu else c.fg
    Row(
        modifier.background(if (elegido) c.fg else Color.Transparent, esquina(9)).toque(titulo, elegido, alTocar).padding(start = if (juegos != null) 6.dp else 14.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically
    ) {
        if (juegos != null) ImagenJuego(juegos.first(), Imagen.PORTADA, Modifier.fillMaxHeight().aspectRatio(.75f, matchHeightConstraintsFirst = true).redondo(5), juegos) { Box(Modifier.fillMaxSize().background(c.s2)) }
        Texto(titulo, tam, Modifier.weight(1f), color, peso = 650, alto = 1.1f, juntar = -.01f, lineas = 1)
        if (conDetalle) Texto(detalle, 14f, color = color.copy(alpha = .75f), lineas = 1)
    }
}

@Composable
private fun Letra(k: Categoria, elegida: Boolean, enLista: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    if (enLista) return Linea(k.nombre, cuantos(k.juegos.size), null, elegida, true, modifier, 21f, false, alTocar)
    val c = LocalColores.current
    val color = if (elegida) c.on else c.fg
    Row(
        modifier.background(if (elegida) c.fg else Color.Transparent, esquina(10)).toque(k.nombre, elegida, alTocar).padding(horizontal = 14.dp, vertical = 8.dp),
        Arrangement.spacedBy(8.dp), Alignment.Bottom
    ) {
        Texto(k.corto, if (k.corto.length > 8) 34f else 46f, Modifier.weight(1f), color, peso = 750, alto = 1f, juntar = -.04f, lineas = 1)
        Texto(k.juegos.size.toString(), 15f, Modifier.padding(bottom = 7.dp), color, alto = 1f)
    }
}

// PC, PS5 y apps

@Composable
private fun ColumnScope.Pc(estado: Estado, sistema: Sistema) {
    val c = LocalColores.current
    if (estado.juegosPc.isEmpty() && estado.appsPc.isEmpty()) {
        return Mensaje("Nada que abrir aquí", "Al instalar DroidDeck, GameNative, GameHub, Nightjar, Moonlight o PXPlay aparecerán en esta sección. Los juegos se añaden desde Ajustes, PC y PS5.")
    }
    estado.zonas().de(Estado.Z_PC)?.let { z ->
        Texto("Juegos de PC", 14f, Modifier.padding(bottom = 4.dp), c.mu, peso = 600)
        val sel = estado.seleccion(Estado.Z_PC)
        Fila(z, sel, 172.dp) { i, m -> estado.juegosPc.getOrNull(i)?.let { Portada(it, i == sel, m, conTitulo = false) { estado.tocar(Estado.Z_PC, i) } } }
        Spacer(Modifier.height(12.dp))
    }
    if (estado.appsPc.isNotEmpty()) {
        Texto("Apps", 14f, Modifier.padding(bottom = 4.dp), c.mu, peso = 600)
        Apps(estado, sistema, estado.appsPc, Modifier.weight(1f).heightIn(max = 220.dp))
    }
}

@Composable
private fun Apps(estado: Estado, sistema: Sistema, lista: List<com.bisel.launcher.AppInstalada>, modifier: Modifier) {
    val zona = estado.zonas().de(Estado.Z_APPS) ?: return
    val sel = estado.seleccion(Estado.Z_APPS)
    Rejilla(zona, sel, 4.dp, modifier.fillMaxWidth()) { i, m ->
        lista.getOrNull(i)?.let { app ->
            Column(m.marco(i == sel).toque(app.nombre, i == sel) { estado.tocar(Estado.Z_APPS, i) }, Arrangement.spacedBy(6.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                IconoApp(sistema, app, Modifier.size(50.dp))
                Texto(app.nombre, 13f, lineas = 1, alinear = TextAlign.Center)
            }
        }
    }
}

// Listas de opciones

@Composable
private fun ColumnScope.Renglones(estado: Estado) {
    val sel = estado.seleccion(Estado.Z_RENGLONES)
    val lista = estado.renglones
    val zona = estado.zonas().de(Estado.Z_RENGLONES) ?: return
    Rejilla(zona, sel, 2.dp, Modifier.weight(1f).fillMaxWidth()) { i, m -> lista.getOrNull(i)?.let { r -> Opcion(r, i == sel, m) { estado.tocar(Estado.Z_RENGLONES, i) } } }
}

@Composable
private fun Opcion(r: Renglon, elegido: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val c = LocalColores.current
    val color = if (elegido) c.on else c.fg
    Row(
        modifier.background(if (elegido) c.fg else if (r.principal) c.s2 else Color.Transparent, esquina(9)).toque(r.titulo + " " + r.valor, elegido, alTocar).padding(horizontal = 14.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically
    ) {
        if (r.imagen != null) AsyncImage(r.imagen, null, Modifier.fillMaxHeight().padding(vertical = 3.dp).aspectRatio(.667f, true).redondo(4), contentScale = ContentScale.Crop)
        Texto(r.titulo, 17f, Modifier.weight(1f), color, peso = if (r.principal) 750 else 600, lineas = 1)
        if (r.valor.isNotEmpty()) Texto(if (r.cambiar != null && elegido) "‹  ${r.valor}  ›" else r.valor, 15f, Modifier.weight(1f, false), color.copy(alpha = .8f), lineas = 1)
    }
}

// Escribir y buscar

@Composable
private fun Campo(estado: Estado, secreto: Boolean, vacio: String) {
    val c = LocalColores.current
    val t = estado.texto
    Row(Modifier.fillMaxWidth().height(52.dp).background(c.s1, esquina(10)).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        // De una clave solo se enseña el final, para comprobar lo último que se ha escrito.
        val visto = if (secreto && t.length > 1) "•".repeat((t.length - 1).coerceAtMost(26)) + t.last() else t.takeLast(46)
        Texto(visto.ifEmpty { vacio }, 20f, color = if (t.isEmpty()) c.mu else c.fg, peso = 600, lineas = 1)
        if (t.isNotEmpty()) Box(Modifier.padding(start = 2.dp).width(2.dp).height(24.dp).background(c.ac))
    }
}

@Composable
private fun Teclas(estado: Estado) {
    val c = LocalColores.current
    val zona = estado.zonas().de(Estado.Z_TECLAS) ?: return
    val sel = estado.seleccion(Estado.Z_TECLAS)
    Rejilla(zona, sel, 4.dp, Modifier.fillMaxWidth().height(232.dp)) { i, m ->
        val t = Teclado.tecla(estado.teclado, i)
        val larga = t.length > 1
        val puesta = (t == Teclado.MAYUSCULAS && estado.teclado == 1) || (t == Teclado.SIGNOS && estado.teclado == 2)
        Box(
            m.background(if (i == sel) c.fg else if (t == Teclado.HECHO || puesta) c.ac else if (larga) c.s2 else c.s1, esquina(7)).toque(t, i == sel) { estado.tocar(Estado.Z_TECLAS, i) },
            Alignment.Center
        ) { Texto(t, if (larga) 12f else 19f, color = if (i == sel || t == Teclado.HECHO || puesta) c.on else c.fg, peso = 600, lineas = 1) }
    }
}

@Composable
private fun ColumnScope.Escribir(estado: Estado) {
    Spacer(Modifier.weight(1f))
    Campo(estado, estado.escritura?.secreto == true, "")
    Spacer(Modifier.height(12.dp))
    Teclas(estado)
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun ColumnScope.Buscar(estado: Estado) {
    val c = LocalColores.current
    Campo(estado, false, "Título o iniciales")
    Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp), Alignment.CenterStart) {
        val z = estado.zonas().de(Estado.Z_ENCONTRADOS)
        if (z != null) {
            val sel = estado.seleccion(Estado.Z_ENCONTRADOS)
            BoxWithConstraints { Fila(z, sel, maxHeight) { i, m -> estado.encontrados.getOrNull(i)?.let { Portada(it, i == sel, m, conTitulo = false) { estado.tocar(Estado.Z_ENCONTRADOS, i) } } } }
        } else {
            Texto(if (estado.texto.isBlank()) "Empieza a escribir. Con las iniciales también vale: gta, mgs, ff10." else "No hay ningún juego que se llame así.", 16f, color = c.mu)
        }
    }
    Teclas(estado)
    Spacer(Modifier.height(8.dp))
}

// Logros

@Composable
private fun ColumnScope.Logros(estado: Estado, v: Vista.Logros) {
    val c = LocalColores.current
    val p = estado.biblioteca.progreso[v.juego] ?: return Mensaje("Consultando logros", "RetroAchievements a veces tarda unos segundos.")
    if (p.logros.isEmpty()) return Mensaje("Sin logros", "RetroAchievements todavía no tiene logros para este juego.")
    val sel = estado.seleccion(Estado.Z_LOGROS)
    Rejilla(estado.zonas().first(), sel, 3.dp, Modifier.weight(1f).fillMaxWidth()) { i, m ->
        p.logros.getOrNull(i)?.let { l ->
            val hecho = l.conseguido > 0
            val color = if (i == sel) c.on else c.fg
            Row(m.background(if (i == sel) c.fg else Color.Transparent, esquina(9)).toque(l.titulo, i == sel) { estado.tocar(Estado.Z_LOGROS, i) }.padding(horizontal = 10.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                AsyncImage(l.insignia, null, Modifier.size(46.dp).redondo(6).alpha(if (hecho) 1f else .35f))
                Column(Modifier.weight(1f)) {
                    Texto(l.titulo, 16f, color = color, peso = 650, alto = 1.2f, lineas = 1)
                    Texto(l.descripcion, 14f, color = color.copy(alpha = .75f), alto = 1.2f, lineas = 1)
                }
                Texto(if (hecho) "Hecho" else "${l.puntos}", 14f, color = if (hecho && i != sel) c.ac else color, peso = 600, lineas = 1)
            }
        }
    }
}

// Cambiar carátula

@Composable
private fun ColumnScope.Corregir(estado: Estado, v: Vista.Corregir) {
    val c = LocalColores.current
    val j = estado.porId[v.juego] ?: return
    val lista = estado.opciones
    if (lista.isNullOrEmpty()) {
        Column(Modifier.weight(1f)) { if (lista == null) Mensaje("Buscando", "Pregunto a cada fuente por \"${estado.consultaCorregir}\".") else Mensaje("No hay carátulas", "Prueba con otro título o conecta más fuentes en Ajustes, Cuentas.") }
    } else {
        val sel = estado.seleccion(Estado.Z_OPCIONES)
        Rejilla(estado.zonas().first(), sel, 6.dp, Modifier.weight(1f).fillMaxWidth()) { i, m ->
            lista.getOrNull(i)?.let { d ->
                Column(m.marco(i == sel).toque(d.titulo ?: "Carátula", i == sel) { estado.tocar(Estado.Z_OPCIONES, i) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    AsyncImage(d.portada, null, Modifier.weight(1f).fillMaxWidth().redondo(6).background(c.s1), contentScale = ContentScale.Fit)
                    Texto(estado.biblioteca.nombre(d.fuente ?: ""), 12f, color = c.mu, lineas = 1)
                }
            }
        }
    }
    val pie = estado.seleccion(Estado.Z_PIE)
    Row(Modifier.fillMaxWidth().height(54.dp).padding(top = 4.dp), Arrangement.spacedBy(4.dp)) {
        listOf("Buscar otro título", "Cancelar").forEachIndexed { i, t -> Pulsador(t, i == pie, false, Modifier.weight(1f)) { estado.tocar(Estado.Z_PIE, i) } }
    }
}

// Ficha

@Composable
private fun Pulsador(texto: String, elegido: Boolean, puesto: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val c = LocalColores.current
    Box(modifier.fillMaxHeight().marco(elegido, 14).background(if (puesto) c.fg else c.s1, esquina(10)).toque(texto, puesto, alTocar), Alignment.Center) {
        Texto(texto, 14f, color = if (puesto) c.on else c.fg, peso = 600, lineas = 1)
    }
}

@Composable
private fun ColumnScope.Ficha(estado: Estado) {
    val c = LocalColores.current
    val juego = estado.juegoFicha ?: return
    val actual = estado.emulador(juego)
    val acciones = estado.seleccion(Estado.Z_ACCIONES)
    val r = juego.remoto
    val bajando = r?.let { estado.descargas.de(it) }

    Row(Modifier.fillMaxWidth().height(66.dp), Arrangement.spacedBy(4.dp)) {
        val (titulo, detalle) = when {
            r == null -> (if (estado.seguir(juego)) "Seguir" else "Jugar") to (actual?.let(estado::nombre) ?: "Sin emulador")
            bajando == null -> "Descargar" to Descargas.tamano(r.tamano)
            bajando.fallo != null -> "Reintentar" to "Se cortó"
            bajando.hecho == 0L -> "En cola" to "Pulsa para cancelar"
            else -> "Bajando ${bajando.porcentaje} %" to "Pulsa para cancelar"
        }
        Row(
            Modifier.weight(1f).fillMaxHeight().marco(acciones == 0, 16).background(c.fg, esquina(12)).toque(titulo) { estado.tocar(Estado.Z_ACCIONES, 0) }.padding(horizontal = 18.dp),
            Arrangement.spacedBy(12.dp), Alignment.CenterVertically
        ) {
            Texto(titulo, 19f, color = c.on, peso = 700, lineas = 1)
            Texto(detalle, 14f, Modifier.weight(1f), c.on, peso = 500, lineas = 1, alinear = TextAlign.End)
        }
        val favorito = juego.id in estado.ajustes.favoritos
        Box(
            Modifier.width(126.dp).fillMaxHeight().marco(acciones == 1, 16).background(if (favorito) c.ac else c.s1, esquina(12)).toque("Favorito", favorito) { estado.tocar(Estado.Z_ACCIONES, 1) },
            Alignment.Center
        ) { Texto("Favorito", 15f, color = if (favorito) c.on else c.fg, peso = 600) }
    }

    if (r != null) {
        Texto(bajando?.fallo ?: "Está en tu RomM. Se guardará en la carpeta de ${Consolas.porId(juego.consola)?.nombre}.", 15f, Modifier.padding(horizontal = 5.dp, vertical = 12.dp), if (bajando?.fallo != null) c.ac else c.mu, lineas = 4)
    } else {
        Texto("Jugar con", 14f, Modifier.padding(start = 5.dp, top = 10.dp, bottom = 2.dp), c.mu, peso = 600)
        val lista = estado.emuladores(juego)
        val zona = estado.zonas().de(Estado.Z_EMULADORES)
        if (zona == null) Texto("No hay ningún emulador compatible instalado. Puedes instalarlo desde Ajustes, Emuladores y apps.", 15f, Modifier.padding(5.dp), c.ac, lineas = 3)
        else {
            val sel = estado.seleccion(Estado.Z_EMULADORES)
            Rejilla(zona, sel, 0.dp, Modifier.fillMaxWidth().height(54.dp * zona.filas)) { i, m -> lista.getOrNull(i)?.let { e ->
                val puesto = e.paquete == actual?.paquete
                Row(
                    m.marco(i == sel, 14).background(if (puesto) c.s2 else c.s1, esquina(10)).toque(estado.nombre(e), puesto) { estado.tocar(Estado.Z_EMULADORES, i) }.padding(horizontal = 14.dp),
                    Arrangement.spacedBy(12.dp), Alignment.CenterVertically
                ) {
                    Box(Modifier.size(18.dp).border(if (puesto) 6.dp else 1.5.dp, if (puesto) c.ac else c.mu, CircleShape))
                    Texto(estado.nombre(e), 16f, Modifier.weight(1f), peso = 600, lineas = 1)
                    val nota = when (e.paquete) {
                        estado.ajustes.emuladorJuego[juego.id] -> "Solo este juego"
                        estado.ajustes.emuladorConsola[juego.consola] -> "El habitual"
                        else -> ""
                    }
                    Texto(nota, 14f, color = c.mu, lineas = 1)
                }
            } }
        }
        if (estado.doble) {
            Texto("Pantalla", 14f, Modifier.padding(start = 5.dp, top = 8.dp, bottom = 2.dp), c.mu, peso = 600)
            val pan = estado.seleccion(Estado.Z_PANTALLA)
            Row(Modifier.fillMaxWidth().height(52.dp)) {
                Destino.entries.forEachIndexed { i, d -> Pulsador(nombre(d), i == pan, estado.destino(juego) == d, Modifier.weight(1f)) { estado.tocar(Estado.Z_PANTALLA, i) } }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    val mas = estado.seleccion(Estado.Z_MAS)
    Row(Modifier.fillMaxWidth().height(54.dp)) {
        estado.masAcciones(juego).forEachIndexed { i, (texto, _) -> Pulsador(texto, i == mas, texto.startsWith("Partida:"), Modifier.weight(if (texto.length > 14) 1.35f else 1f)) { estado.tocar(Estado.Z_MAS, i) } }
    }
}

private fun nombre(d: Destino) = when (d) {
    Destino.AUTOMATICO -> "Automática"
    Destino.ARRIBA -> "Arriba"
    Destino.ABAJO -> "Abajo"
}
