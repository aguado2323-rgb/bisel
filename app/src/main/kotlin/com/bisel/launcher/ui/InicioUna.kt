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
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Juego
import com.bisel.launcher.Boton
import com.bisel.launcher.Botones
import androidx.compose.ui.unit.dp
import com.bisel.launcher.Estado
import com.bisel.launcher.Vista
import com.bisel.launcher.Caratulas
import com.bisel.nucleo.Arte

@Composable
internal fun Estanteria(e: Estado, titulo: String, sobre: String) {
    val v = Vista.Inicio
    val zonas = e.zonas(v)
    val seleccion = e.zonaDe(v)?.first
    val n = zonas.indexOfFirst { it.nombre == seleccion }.coerceAtLeast(0)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cantidad = if (maxHeight < 395.dp) 2 else 3
        val primera = (n - 1).coerceIn(0, (zonas.size - cantidad).coerceAtLeast(0))
        val h = ((maxHeight - 42.dp) / cantidad - 26.dp).coerceAtLeast(48.dp)
        Column {
            Row(Modifier.height(42.dp), verticalAlignment = Alignment.CenterVertically) {
                Texto(titulo, 23f, Modifier.weight(1f, false), peso = 700, lineas = 1)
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
    Row(Modifier.fillMaxSize(), Arrangement.spacedBy(14.dp)) {
        zonas.take(2).forEachIndexed { n, z ->
            val sel = e.seleccion(z.nombre, v)
            Column(Modifier.weight(if (n == 0) .26f else .43f).fillMaxHeight().redondo(14).background(c.s1).padding(10.dp)) {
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
                            else Texto(if (k.nombre == "Favoritos") "★" else "↻", 20f, Modifier.width(26.dp), c.ac)
                        }
                        if (juego != null) ImagenJuego(juego, Arte.PORTADA, Modifier.fillMaxHeight(.82f).aspectRatio(.76f).redondo(4)) {
                            PortadaEscrita(juego, juego.titulo.take(2))
                        }
                        Texto(texto, if (n == 0) 16f else 17f, Modifier.weight(1f), peso = if (actual) 700 else 500, lineas = 1)
                        if (k != null) Texto(k.juegos.size.toString(), 15f, color = c.mu, peso = 600)
                        else if (actual) Texto("›", 22f, color = c.ac, peso = 700)
                    }
                }
            }
        }
        Column(Modifier.weight(.31f).fillMaxHeight().redondo(14).background(c.s1).padding(14.dp)) {
            titulo?.let { j ->
                val consola = Consolas.porId(j.consola)
                Box(Modifier.weight(1f).fillMaxWidth().redondo(12), Alignment.Center) {
                    if (consola != null && esAcceso(j)) DibujoConsola(consola, Arte.PORTADA, Modifier.fillMaxSize(), foto = true)
                    else ImagenJuego(j, Arte.PORTADA, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Fit) { PortadaEscrita(j, j.titulo) }
                }
                Texto(consola?.nombre ?: j.consola, 15f, Modifier.padding(top = 12.dp), c.mu, peso = 600, lineas = 1)
                if (!esAcceso(j)) Texto(nombreVisible(j), 23f, Modifier.padding(vertical = 5.dp), peso = 750, alto = 1.08f, lineas = 2)
                Texto(jugado(e, j), 15f, color = c.mu, lineas = 2)
            }
        }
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
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.height(46.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (k > 0) Texto("‹", 24f, Modifier.toque("Anterior") { e.tocar(Estado.Z_FICHAS, k - 1) }.padding(horizontal = 14.dp))
            Box(Modifier.marco(foco).toque(plataforma.nombre, foco) { e.tocar(Estado.Z_FICHAS, k) }.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Texto(plataforma.nombre, 17f, peso = 700, lineas = 1)
            }
            if (k < e.carpetas.lastIndex) Texto("›", 24f, Modifier.toque("Siguiente") { e.tocar(Estado.Z_FICHAS, k + 1) }.padding(horizontal = 14.dp))
        }
        if (j == null) {
            Texto("Sin juegos", 20f)
            return@Column
        }
        val datos = listOfNotNull("${indice + 1} de ${juegos.size}", e.ajustes.historial[j.id]?.let { "${it.total} min" }).joinToString("   ·   ")
        if (e.inicioEspecial == "Carrusel") {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val paso = maxWidth / 6.4f
                for (i in maxOf(0, indice - 3)..minOf(juegos.lastIndex, indice + 3)) {
                    val distancia = kotlin.math.abs(i - indice)
                    val alto = maxHeight * (1f - .16f * distancia)
                    val ancho = paso * (if (distancia == 0) 1.18f else .82f)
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
            Column(Modifier.weight(2.35f).fillMaxWidth(), verticalArrangement = Arrangement.Center) {
                val consola = Consolas.porId(j.consola)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    if (j.consola == "pc") Signo(com.bisel.launcher.Icono.MONITOR, 26.dp)
                    else if (consola != null) DibujoConsola(consola, Arte.ICONO, Modifier.size(26.dp)) {
                        Signo(com.bisel.launcher.Icono.MANDO, 26.dp)
                    }
                    Texto(consola?.nombre ?: j.consola, 18f, peso = 650, lineas = 1)
                }
                Titular(nombreVisible(j), if (j.titulo.length <= 15) 57f else if (j.titulo.length <= 40) 40f else 30f,
                    Modifier.fillMaxWidth(.56f).weight(1f, false).padding(vertical = 5.dp), lineas = 2)
                if (e.ajustes.logoDatos) Texto(jugado(e, j), 16f, Modifier.padding(bottom = 12.dp), peso = 550, lineas = 1)
                if (accion != null && accion.texto.isNotBlank()) {
                    Texto("A    " + accion.texto, 17f, Modifier.redondo(26).background(c.ac).toque(accion.texto) {
                        if (e.vista == v) e.pulsar(Boton.A)
                    }.padding(horizontal = 22.dp, vertical = 9.dp), c.on, peso = 700, lineas = 1)
                }
            }
            Texto("${plataforma.nombre}    ${indice + 1} de ${juegos.size}", 15f,
                Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 5.dp), peso = 650, lineas = 1)
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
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
    Cambio(j, Modifier.fillMaxSize(), true, clave = { it.id }) { actual ->
        Box(Modifier.fillMaxSize().background(c.bg)) {
            val consola = Consolas.porId(actual.consola)
            if (esAcceso(actual) && consola != null) {
                DibujoConsola(consola, Arte.PORTADA, Modifier.align(Alignment.CenterEnd).fillMaxWidth(.62f).fillMaxHeight(.76f), foto = true)
            } else EscenaJuego(actual, Modifier.align(Alignment.CenterEnd).fillMaxWidth(.89f).fillMaxHeight())
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
                0f to c.bg, .12f to c.bg, .36f to c.bg.copy(alpha = .86f),
                .62f to c.bg.copy(alpha = .24f), .85f to Color.Transparent)))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                0f to c.bg.copy(alpha = .89f), .24f to Color.Transparent,
                .54f to Color.Transparent, .79f to c.bg.copy(alpha = .84f), 1f to c.bg)))
        }
    }
}
