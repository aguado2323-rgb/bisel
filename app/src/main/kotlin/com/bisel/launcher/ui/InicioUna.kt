package com.bisel.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
                e.ajustes.historial[j.id]?.let { Texto("Tiempo jugado   ${it.minutos} min", 15f, color = c.mu) }
            }
        }
    }
}
