package com.bisel.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bisel.launcher.Categoria
import com.bisel.launcher.Estado
import com.bisel.launcher.Imagen
import com.bisel.launcher.Pestana
import com.bisel.launcher.Sistema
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
fun Secciones(estado: Estado, modifier: Modifier = Modifier) {
    val c = LocalColores.current
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Boton("L1") { estado.pestana(-1) }
        Spacer(Modifier.width(4.dp))
        Pestana.entries.forEach { p ->
            val esta = estado.pestana == p
            Box(Modifier.height(44.dp).toque(p.nombre, esta) { estado.abrir(p) }.padding(horizontal = 13.dp), contentAlignment = Alignment.Center) {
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
    Box(Modifier.border(1.dp, c.ln, RoundedCornerShape(5.dp)).toque(nombre, alTocar = alTocar).padding(horizontal = 6.dp, vertical = 2.dp)) {
        Texto(nombre, 12f, color = c.mu, peso = 700)
    }
}

@Composable
fun Pistas(estado: Estado, modifier: Modifier = Modifier) {
    val c = LocalColores.current
    val pistas = when (estado.vista) {
        Vista.Inicio -> listOf("A" to "Abrir", "X" to "Jugar con", "Y" to "Favorito", if (estado.doble) "Select" to "Cambiar pantallas" else "Start" to "Jugar")
        is Vista.Carpeta -> listOf("A" to "Abrir", "B" to "Volver", "Start" to "Jugar", "L2 R2" to "Tamaño")
        is Vista.Ficha -> listOf("A" to "Elegir", "B" to "Volver", "Start" to "Jugar", "Y" to "Favorito")
        Vista.Pc, Vista.Apps -> listOf("A" to "Abrir", "B" to "Volver")
        else -> listOf("A" to "Cambiar", "B" to "Volver")
    }
    Row(modifier, Arrangement.spacedBy(18.dp), Alignment.CenterVertically) {
        pistas.forEach { (tecla, texto) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.height(20.dp).background(c.s2, RoundedCornerShape(10.dp)).padding(horizontal = 7.dp), Alignment.Center) { Texto(tecla, 12f, peso = 700, lineas = 1) }
                Texto(texto, 13f, Modifier.padding(start = 7.dp), c.mu, lineas = 1)
            }
        }
    }
}

/** Todo lo que se maneja con el mando: listas, rejillas y botones de la vista actual. */
@Composable
fun Contenido(estado: Estado, sistema: Sistema, modifier: Modifier = Modifier) {
    Column(modifier) {
        when (estado.vista) {
            Vista.Inicio, is Vista.Carpeta -> if (estado.zonas.none { it.total > 0 }) Vacio(estado) else Juegos(estado)
            is Vista.Ficha -> Ficha(estado)
            Vista.Pc, Vista.Apps -> Apps(estado, sistema)
            else -> Renglones(estado)
        }
    }
}

@Composable
private fun ColumnScope.Vacio(estado: Estado) {
    val c = LocalColores.current
    val (titulo, texto, boton) = when {
        !estado.acceso -> Triple("Falta un permiso", "Para encontrar tus ROMs y sus carátulas, Bisel necesita acceso a los archivos.", "Dar permiso")
        estado.buscando -> Triple("Buscando juegos", "La primera vez puede tardar un poco.", "")
        estado.todas.isNotEmpty() -> Triple("Todo está oculto", "En Ajustes, Categorías, puedes volver a mostrar tus consolas.", "")
        else -> Triple("No hay juegos todavía", "Elige la carpeta que contiene tus consolas. Cada subcarpeta (ps2, switch, 3ds) será una categoría.", "Elegir carpeta")
    }
    Column(Modifier.weight(1f).fillMaxWidth(), Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
        Titular(titulo, 34f)
        Texto(texto, 17f, Modifier.width(440.dp), c.mu, alto = 1.45f)
        if (boton.isNotEmpty()) {
            Box(Modifier.padding(top = 6.dp).height(52.dp).background(c.fg, RoundedCornerShape(12.dp)).toque(boton) { estado.aceptar() }.padding(horizontal = 22.dp), Alignment.Center) {
                Texto(boton, 17f, color = c.on, peso = 700)
            }
        }
    }
}

private fun List<Zona>.de(nombre: String) = firstOrNull { it.nombre == nombre && it.total > 0 }

@Composable
private fun ColumnScope.Juegos(estado: Estado) {
    val c = LocalColores.current
    val zonas = estado.zonas
    val tema = estado.ajustes.tema

    zonas.de(Estado.Z_RECIENTES)?.let { z ->
        if (estado.doble) Texto("Seguir jugando", 14f, Modifier.padding(bottom = 4.dp), c.mu, peso = 600)
        val alto = if (estado.doble) 126.dp else 122.dp
        val sel = estado.seleccion(Estado.Z_RECIENTES)
        Fila(z, sel, alto, (alto - 10.dp) * .75f + 10.dp) { i, m -> estado.filaReciente.getOrNull(i)?.let { Portada(it, i == sel, m) { estado.tocar(Estado.Z_RECIENTES, i) } } }
        Spacer(Modifier.height(10.dp))
    }
    zonas.de(Estado.Z_FICHAS)?.let { z ->
        val sel = estado.seleccion(Estado.Z_FICHAS)
        Fila(z, sel, 46.dp, null) { i, m ->
            val k = estado.carpetas[i]
            val activa = i == estado.ficha
            Box(m.border(2.dp, if (i == sel) c.ac else Color.Transparent, RoundedCornerShape(11.dp)).padding(3.dp).background(if (activa) c.fg else Color.Transparent, RoundedCornerShape(9.dp)).toque(k.nombre, activa) { estado.tocar(Estado.Z_FICHAS, i) }.padding(horizontal = 11.dp), Alignment.Center) {
                Texto(k.corto, 15f, color = if (activa) c.on else c.fg, peso = 600, lineas = 1)
            }
        }
        Spacer(Modifier.height(10.dp))
    }
    zonas.de(Estado.Z_CONSOLAS)?.let { z ->
        if (tema == Tema.ESCAPARATE && estado.doble) Texto("Consolas", 14f, Modifier.padding(bottom = 4.dp), c.mu, peso = 600)
        val sel = estado.seleccion(Estado.Z_CONSOLAS)
        Rejilla(z, sel, if (tema == Tema.CARTEL) 3.dp else 5.dp, Modifier.weight(1f).fillMaxWidth()) { i, m ->
            estado.carpetas.getOrNull(i)?.let { k ->
                val toque = { estado.tocar(Estado.Z_CONSOLAS, i) }
                when (tema) {
                    Tema.CARTEL -> Renglon(k.nombre, cuantos(k.juegos.size), k.juegos.firstOrNull(), i == sel, z.columnas == 1, m, 19f, toque)
                    Tema.PANORAMICO -> Ancha(k.nombre, cuantos(k.juegos.size), k.juegos.first(), i == sel, m, toque)
                    Tema.TIPOGRAFICO -> Letra(k, i == sel, z.columnas == 1, m, toque)
                    else -> Consola(k, i == sel, m, toque)
                }
            }
        }
    }
    zonas.de(Estado.Z_JUEGOS)?.let { z ->
        val sel = estado.seleccion(Estado.Z_JUEGOS)
        val lista = estado.listaJuegos
        val enLista = tema == Tema.CARTEL || tema == Tema.TIPOGRAFICO
        Rejilla(z, sel, if (enLista) 3.dp else 6.dp, Modifier.weight(1f).fillMaxWidth()) { i, m ->
            lista.getOrNull(i)?.let { j ->
                val toque = { estado.tocar(Estado.Z_JUEGOS, i) }
                when (tema) {
                    Tema.CARTEL -> Renglon(j.titulo, tiempo(estado, j), j, i == sel, z.columnas == 1, m, 18f, toque)
                    Tema.TIPOGRAFICO -> Renglon(j.titulo, tiempo(estado, j), null, i == sel, z.columnas == 1, m, 25f, toque)
                    Tema.PANORAMICO -> Ancha(j.titulo, tiempo(estado, j), j, i == sel, m, toque)
                    else -> Portada(j, i == sel, m, toque)
                }
            }
        }
    }
}

/** Fila que se desplaza en horizontal, con celdas de ancho fijo o ajustado al texto. */
@Composable
private fun Fila(zona: Zona, elegido: Int, alto: Dp, ancho: Dp?, celda: @Composable (Int, Modifier) -> Unit) {
    val s = androidx.compose.foundation.lazy.rememberLazyListState()
    androidx.compose.runtime.LaunchedEffect(elegido, zona.total) {
        if (elegido >= 0) {
            val info = s.layoutInfo
            val v = info.visibleItemsInfo.firstOrNull { it.index == elegido }
            if (v == null || v.offset < info.viewportStartOffset || v.offset + v.size > info.viewportEndOffset) s.animateScrollToItem((elegido - 1).coerceAtLeast(0))
        }
    }
    androidx.compose.foundation.lazy.LazyRow(Modifier.fillMaxWidth().height(alto), s, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        items(zona.total) { i -> celda(i, (if (ancho != null) Modifier.width(ancho) else Modifier).fillMaxHeight()) }
    }
}

@Composable
private fun Portada(juego: Juego, elegida: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    Box(modifier, Alignment.Center) {
        Box(Modifier.aspectRatio(.75f).marco(elegida).toque(juego.titulo, elegida, alTocar)) {
            ImagenJuego(juego, Imagen.PORTADA, Modifier.fillMaxSize().redondo(7.dp)) { PortadaEscrita(juego, corto(juego)) }
        }
    }
}

@Composable
private fun Consola(k: Categoria, elegida: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val c = LocalColores.current
    Row(modifier.marco(elegida, 14.dp).redondo(10.dp).background(c.s1).toque(k.nombre, elegida, alTocar)) {
        Column(Modifier.weight(1f).fillMaxHeight().padding(start = 12.dp, top = 10.dp, bottom = 9.dp), Arrangement.SpaceBetween) {
            Texto(k.corto, 19f, peso = 750, alto = 1f, juntar = -.02f, lineas = 1)
            Texto(cuantos(k.juegos.size), 13f, color = c.mu, lineas = 1)
        }
        k.juegos.firstOrNull()?.let { j ->
            Box(Modifier.fillMaxHeight().width(40.dp)) { ImagenJuego(j, Imagen.PORTADA, Modifier.fillMaxSize()) }
        }
    }
}

@Composable
private fun Ancha(titulo: String, detalle: String, juego: Juego, elegida: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val c = LocalColores.current
    Column(modifier.toque(titulo, elegida, alTocar)) {
        Box(Modifier.weight(1f).fillMaxWidth().marco(elegida)) {
            ImagenJuego(juego, Imagen.FONDO, Modifier.fillMaxSize().redondo(7.dp)) { Box(Modifier.fillMaxSize().background(c.s2)) }
        }
        Column(Modifier.padding(start = 6.dp, end = 4.dp, top = 1.dp)) {
            Texto(titulo, 14f, peso = 600, alto = 1.2f, lineas = 1)
            Texto(detalle, 13f, color = c.mu, alto = 1.2f, lineas = 1)
        }
    }
}

@Composable
private fun Renglon(titulo: String, detalle: String, juego: Juego?, elegido: Boolean, conDetalle: Boolean, modifier: Modifier, tam: Float, alTocar: () -> Unit) {
    val c = LocalColores.current
    val color = if (elegido) c.on else c.fg
    Row(
        modifier.background(if (elegido) c.fg else Color.Transparent, RoundedCornerShape(9.dp)).toque(titulo, elegido, alTocar).padding(start = if (juego != null) 6.dp else 14.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically
    ) {
        if (juego != null) ImagenJuego(juego, Imagen.PORTADA, Modifier.fillMaxHeight().aspectRatio(.75f, matchHeightConstraintsFirst = true).redondo(5.dp)) { Box(Modifier.fillMaxSize().background(c.s2)) }
        Texto(titulo, tam, Modifier.weight(1f), color, peso = 650, alto = 1.1f, juntar = -.01f, lineas = 1)
        if (conDetalle) Texto(detalle, 14f, color = color.copy(alpha = .75f), lineas = 1)
    }
}

@Composable
private fun Letra(k: Categoria, elegida: Boolean, enLista: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    if (enLista) return Renglon(k.nombre, cuantos(k.juegos.size), null, elegida, true, modifier, 21f, alTocar)
    val c = LocalColores.current
    val color = if (elegida) c.on else c.fg
    Row(
        modifier.background(if (elegida) c.fg else Color.Transparent, RoundedCornerShape(10.dp)).toque(k.nombre, elegida, alTocar).padding(horizontal = 14.dp, vertical = 8.dp),
        Arrangement.spacedBy(8.dp), Alignment.Bottom
    ) {
        Texto(k.corto, if (k.corto.length > 8) 34f else 46f, Modifier.weight(1f), color, peso = 750, alto = 1f, juntar = -.04f, lineas = 1)
        Texto(k.juegos.size.toString(), 15f, Modifier.padding(bottom = 7.dp), color, alto = 1f)
    }
}

@Composable
private fun ColumnScope.Apps(estado: Estado, sistema: Sistema) {
    val lista = if (estado.vista == Vista.Pc) estado.appsPc else estado.apps
    val c = LocalColores.current
    if (lista.isEmpty()) {
        Column(Modifier.weight(1f).fillMaxWidth(), Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
            Titular("Nada que abrir aquí", 34f)
            Texto("Al instalar DroidDeck, GameNative, GameHub, Nightjar, Moonlight o PXPlay aparecerán en esta pestaña.", 17f, Modifier.width(440.dp), c.mu, alto = 1.45f)
        }
        return
    }
    val sel = estado.seleccion(Estado.Z_APPS)
    Rejilla(estado.zonas.first(), sel, 4.dp, Modifier.weight(1f).fillMaxWidth()) { i, m ->
        lista.getOrNull(i)?.let { app ->
            Column(m.marco(i == sel).toque(app.nombre, i == sel) { estado.tocar(Estado.Z_APPS, i) }, Arrangement.spacedBy(6.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                IconoApp(sistema, app, Modifier.size(50.dp))
                Texto(app.nombre, 13f, lineas = 1, alinear = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun ColumnScope.Renglones(estado: Estado) {
    val c = LocalColores.current
    val sel = estado.seleccion(Estado.Z_RENGLONES)
    val lista = estado.renglones
    Rejilla(estado.zonas.first(), sel, 2.dp, Modifier.weight(1f).fillMaxWidth()) { i, m ->
        lista.getOrNull(i)?.let { r ->
            val color = if (i == sel) c.on else c.fg
            Row(
                m.background(if (i == sel) c.fg else Color.Transparent, RoundedCornerShape(9.dp)).toque(r.titulo + " " + r.valor, i == sel) { estado.tocar(Estado.Z_RENGLONES, i) }.padding(horizontal = 14.dp),
                Arrangement.spacedBy(14.dp), Alignment.CenterVertically
            ) {
                Texto(r.titulo, 17f, Modifier.weight(1f), color, peso = 600, lineas = 1)
                Texto(if (r.cambiar != null && i == sel) "‹  ${r.valor}  ›" else r.valor, 15f, color = color.copy(alpha = .8f), lineas = 1)
            }
        }
    }
}

@Composable
private fun ColumnScope.Ficha(estado: Estado) {
    val c = LocalColores.current
    val juego = estado.juegoFicha ?: return
    val actual = estado.emulador(juego)
    val acciones = estado.seleccion(Estado.Z_ACCIONES)

    Row(Modifier.fillMaxWidth().height(66.dp), Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier.weight(1f).fillMaxHeight().marco(acciones == 0, 16.dp).background(c.fg, RoundedCornerShape(12.dp)).toque("Jugar") { estado.tocar(Estado.Z_ACCIONES, 0) }.padding(horizontal = 18.dp),
            Arrangement.spacedBy(12.dp), Alignment.CenterVertically
        ) {
            Texto("Jugar", 19f, color = c.on, peso = 700)
            Texto(actual?.let(estado::nombre) ?: "Sin emulador", 14f, Modifier.weight(1f), c.on, peso = 500, lineas = 1, alinear = TextAlign.End)
        }
        val favorito = juego.id in estado.ajustes.favoritos
        Box(
            Modifier.width(126.dp).fillMaxHeight().marco(acciones == 1, 16.dp).background(if (favorito) c.ac else c.s1, RoundedCornerShape(12.dp)).toque("Favorito", favorito) { estado.tocar(Estado.Z_ACCIONES, 1) },
            Alignment.Center
        ) { Texto("Favorito", 15f, color = if (favorito) c.on else c.fg, peso = 600) }
    }

    Texto("Jugar con", 14f, Modifier.padding(start = 5.dp, top = 12.dp, bottom = 2.dp), c.mu, peso = 600)
    val lista = estado.emuladores(juego)
    if (lista.isEmpty()) {
        Texto("No hay ningún emulador compatible instalado.", 16f, Modifier.padding(5.dp), c.ac)
    }
    val sel = estado.seleccion(Estado.Z_EMULADORES)
    lista.take(5).forEachIndexed { i, e ->
        val puesto = e.paquete == actual?.paquete
        Row(
            Modifier.fillMaxWidth().height(54.dp).marco(i == sel, 14.dp).background(if (puesto) c.s2 else c.s1, RoundedCornerShape(10.dp)).toque(estado.nombre(e), puesto) { estado.tocar(Estado.Z_EMULADORES, i) }.padding(horizontal = 14.dp),
            Arrangement.spacedBy(12.dp), Alignment.CenterVertically
        ) {
            Box(Modifier.size(18.dp).border(if (puesto) 6.dp else 1.5.dp, if (puesto) c.fg else c.mu, RoundedCornerShape(9.dp)))
            Texto(estado.nombre(e), 16f, Modifier.weight(1f), peso = 600, lineas = 1)
            val nota = when (e.paquete) {
                estado.ajustes.emuladorJuego[juego.id] -> "Solo este juego"
                estado.ajustes.emuladorConsola[juego.consola] -> "El habitual"
                else -> ""
            }
            Texto(nota, 14f, color = c.mu, lineas = 1)
        }
    }

    if (estado.doble) {
        Texto("Pantalla", 14f, Modifier.padding(start = 5.dp, top = 12.dp, bottom = 2.dp), c.mu, peso = 600)
        val pan = estado.seleccion(Estado.Z_PANTALLA)
        Row(Modifier.fillMaxWidth().height(54.dp)) {
            Destino.entries.forEachIndexed { i, d ->
                val puesto = estado.destino(juego) == d
                Box(
                    Modifier.weight(1f).fillMaxHeight().marco(i == pan, 14.dp).background(if (puesto) c.fg else c.s1, RoundedCornerShape(10.dp)).toque(nombre(d), puesto) { estado.tocar(Estado.Z_PANTALLA, i) },
                    Alignment.Center
                ) { Texto(nombre(d), 14f, color = if (puesto) c.on else c.fg, peso = 600) }
            }
        }
        if (actual?.emulador?.dosPantallas == true) Texto("${estado.nombre(actual)} reparte el juego entre las dos pantallas.", 14f, Modifier.padding(start = 5.dp, top = 8.dp), c.mu)
    }
}

private fun nombre(d: Destino) = when (d) {
    Destino.AUTOMATICO -> "Automática"
    Destino.ARRIBA -> "Arriba"
    Destino.ABAJO -> "Abajo"
}
