package com.bisel.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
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
                        juegos.getOrNull(i)?.let { j -> Portada(j, elegido == i, m.width(h * Caratulas.proporcion(e.ajustes, j.consola)), false) { e.tocar(z.nombre, i) } }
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
    val titulo = juegos.getOrNull(e.lugarEn(Estado.Z_JUEGOS, v)) ?: juegos.firstOrNull()
    Row(Modifier.fillMaxSize(), Arrangement.spacedBy(14.dp)) {
        zonas.take(2).forEachIndexed { n, z ->
            val sel = e.seleccion(z.nombre, v)
            Column(Modifier.weight(if (n == 0) .26f else .43f).fillMaxHeight().redondo(14).background(c.s1).padding(10.dp)) {
                Texto(if (n == 0) "Consolas" else "Juegos   ·   ${juegos.size}", 19f, Modifier.padding(bottom = 8.dp), peso = 700)
                Rejilla(z, sel, 3.dp, Modifier.weight(1f).fillMaxWidth()) { i, m ->
                    val texto = if (n == 0) e.carpetas.getOrNull(i)?.nombre else juegos.getOrNull(i)?.titulo
                    if (texto != null) Box(m.marco(i == sel).redondo(8).background(if (n == 0 && i == e.ficha) c.s2 else c.s1).toque(texto, i == sel) { e.tocar(z.nombre, i) }.padding(horizontal = 10.dp), Alignment.CenterStart) {
                        Texto(texto, 16f, peso = if (i == sel) 700 else 500, lineas = 1)
                    }
                }
            }
        }
        Column(Modifier.weight(.31f).fillMaxHeight().redondo(14).background(c.s1).padding(14.dp)) {
            titulo?.let { j ->
                ImagenJuego(j, Arte.PORTADA, Modifier.weight(1f).fillMaxWidth(), contentScale = androidx.compose.ui.layout.ContentScale.Fit) { PortadaEscrita(j, j.titulo) }
                Texto(j.titulo, 21f, Modifier.padding(top = 12.dp), peso = 700, lineas = 2)
                e.ajustes.historial[j.id]?.let { Texto("Tiempo jugado   ${it.total} min", 15f, color = c.mu) }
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
    if (j != null && e.inicioEspecial == "Inmersivo" && android.os.Build.VERSION.SDK_INT >= 31) {
        ImagenJuego(j, Arte.PORTADA, Modifier.fillMaxSize().alpha(.24f).blur(42.dp))
    }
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
            Texto(j.titulo, 27f, peso = 700, lineas = 1)
            Texto(datos, 15f, color = c.mu)
        } else {
            Row(Modifier.weight(1.7f).fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Texto(j.titulo, if (j.titulo.length < 14) 46f else 30f, peso = 750, lineas = 2)
                    Texto(datos, 16f, color = c.mu)
                }
                ImagenJuego(j, Arte.PORTADA, Modifier.fillMaxWidth(.39f).fillMaxHeight(), contentScale = androidx.compose.ui.layout.ContentScale.Fit) { PortadaEscrita(j, j.titulo) }
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val h = maxHeight
                val zona = e.zonas(v).firstOrNull { it.nombre == Estado.Z_JUEGOS } ?: return@BoxWithConstraints
                key(k) {
                    Fila(zona, seleccion, h) { i, m ->
                        juegos.getOrNull(i)?.let { juego -> Portada(juego, i == seleccion, m.width(h * Caratulas.proporcion(e.ajustes, juego.consola)), false) { e.tocar(Estado.Z_JUEGOS, i) } }
                    }
                }
            }
        }
    }
}
