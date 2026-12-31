package com.bisel.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.bisel.launcher.Estado
import com.bisel.launcher.Icono
import com.bisel.launcher.Navegando
import com.bisel.launcher.Vista
import com.bisel.nucleo.Textos
import kotlinx.coroutines.delay

/** Encima de lo que se lee: volver, de qué juego es, la página y la letra. Todo se puede tocar, porque con un juego en la otra pantalla el mando es suyo. */
@Composable
fun CabeceraLectura(estado: Estado, v: Vista, modifier: Modifier = Modifier) {
    val c = LocalColores.current
    Row(modifier, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        BotonVolver(estado)
        if (v is Vista.Leer) estado.leyendo?.let { l ->
            Texto(l.juego.titulo, 16f, Modifier.weight(1f), peso = 600, lineas = 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Lateral("L1") { estado.otraPagina(-1) }
                Texto("${l.pagina + 1} de ${l.documento.paginas}", 15f, Modifier.padding(horizontal = 6.dp), c.mu, peso = 600, lineas = 1)
                Lateral("R1") { estado.otraPagina(1) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Lateral("L2") { estado.ampliarLectura(-1) }
                Signo(Icono.LETRA, 19.dp, c.mu)
                Lateral("R2") { estado.ampliarLectura(1) }
            }
        } else estado.navegando?.let { n ->
            Texto(if (n.titulo.isEmpty()) "Cargando la página" else Textos.tal(n.titulo), 16f, Modifier.weight(1f), peso = 600, lineas = 1)
            Box(Modifier.size(56.dp).toque("Abrir en el navegador") { estado.abrirFuera() }, Alignment.Center) { Signo(Icono.ABRIR, 19.dp, c.fg) }
        }
    }
}

/** La página web donde se busca la guía y, si trae una, el botón para quedarse solo con el texto. */
@Composable
fun Pagina(estado: Estado, n: Navegando, activa: Boolean, modifier: Modifier = Modifier) {
    val c = LocalColores.current
    val contexto = LocalContext.current
    // Las guías largas tardan en llegar enteras: se mira varias veces.
    LaunchedEffect(n, n.titulo, n.cargando, activa) { if (activa) repeat(30) { if (n.conTexto) return@LaunchedEffect; n.mirar(); delay(1_000) } }
    // Con un juego abierto la consola va cargada, y entre el título y lo demás pueden pasar varios segundos.
    LaunchedEffect(n, n.vueltas, activa) {
        if (!activa) return@LaunchedEffect
        var veces = 0
        while (!n.seVe && !n.fallo) {
            // Si aún no ha contestado, la espera la corta la red, no Bisel.
            if (!n.cargando && ++veces > ESPERA_PAGINA) return@LaunchedEffect n.rendirse()
            n.mirarSiSeVe()
            delay(500)
        }
    }
    Column(modifier) {
        Box(Modifier.weight(1f).fillMaxWidth().redondo(12).background(c.s1), Alignment.Center) {
            val web = remember(n, contexto) { n.vista(contexto) }
            if (web != null && !n.fallo) AndroidView({ web }, Modifier.fillMaxSize(), onRelease = { n.quitada() })
            if (web == null || n.fallo) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Texto("No se ha podido abrir la página", 17f, color = c.mu)
                BotonLectura(if (web == null) "Abrir en el navegador" else "Reintentar", if (web == null) Icono.ABRIR else Icono.REFRESCAR) { if (web == null) estado.abrirFuera() else n.reintentar() }
            } else if (!n.seVe) Box(Modifier.fillMaxSize().background(c.s1), Alignment.Center) { Texto("Cargando la página", 17f, color = c.mu) }
        }
        if (n.conTexto) Box(Modifier.fillMaxWidth().padding(top = 8.dp)) { BotonLectura("Leer solo el texto", Icono.LIBRO, Modifier.fillMaxWidth()) { estado.soloTexto() } }
    }
}

/** Medios segundos que se le dan a una página, ya llegada, para que enseñe algo. */
private const val ESPERA_PAGINA = 60

@Composable
private fun BotonLectura(texto: String, icono: Icono, modifier: Modifier = Modifier, alTocar: () -> Unit) {
    val c = LocalColores.current
    Row(modifier.height(56.dp).background(c.fg, esquina(12)).toque(texto, alTocar = alTocar).padding(horizontal = 24.dp), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
        Signo(icono, 19.dp, c.on)
        Texto(texto, 17f, color = c.on, peso = 700, lineas = 1)
    }
}
