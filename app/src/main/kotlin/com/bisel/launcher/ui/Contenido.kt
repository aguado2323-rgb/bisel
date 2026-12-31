package com.bisel.launcher.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.password
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import coil.compose.AsyncImage
import com.bisel.launcher.Boton
import com.bisel.launcher.Botones
import com.bisel.launcher.Caratulas
import com.bisel.launcher.Dato
import com.bisel.launcher.Estado
import com.bisel.launcher.Icono
import com.bisel.launcher.ImagenConsola
import com.bisel.launcher.Paginas
import com.bisel.launcher.Sistema
import com.bisel.launcher.Teclado
import com.bisel.launcher.Tema
import com.bisel.launcher.Vista
import com.bisel.launcher.deAparatos
import com.bisel.nucleo.Arte
import com.bisel.nucleo.Categoria
import com.bisel.nucleo.Consola
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Juego
import com.bisel.nucleo.Rgb
import com.bisel.nucleo.Zona
import kotlinx.coroutines.delay

fun corto(juego: Juego): String = Consolas.porId(juego.consola)?.corto ?: juego.consola

fun cuantos(n: Int, uno: String = "juego"): String = if (n == 1) "1 $uno" else "$n ${uno}s"

/** Barra de secciones, con los botones que las cambian. */
@Composable
fun Secciones(estado: Estado, modifier: Modifier = Modifier, v: Vista = estado.vista, enPlaca: Boolean = false) {
    val c = LocalColores.current
    val actual = if (v == Vista.Inicio) com.bisel.launcher.Pestana.JUEGOS else if (v == estado.vista) estado.pestana else estado.pestanaDe(v) ?: if (v is Vista.Carpeta || v is Vista.Ficha) com.bisel.launcher.Pestana.JUEGOS else estado.pestana
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (v is Vista.Asistente || estado.enAsistente) {
            Texto("Configuración inicial", 16f, color = c.mu, peso = 600, lineas = 1)
            return@Row
        }
        // Con letra grande o con todas las secciones no caben los nombres: entonces solo se lee el de la que está abierta.
        val a = LocalAjustes.current
        val e = LocalEstilo.current
        val grande = LocalGrande.current
        // Se mide de verdad: lo que ocupa la esquina, en su caso más ancho, y los nombres en negrita.
        val rincon = (if (a.reloj) anchoDe(listOf("23:59"), 16f, 600) + 12 else 0f) + (if (a.wifi) 24 else 0) + (if (a.bluetooth) 25 else 0) + (if (a.bateria) anchoDe(listOf("100 %"), 15f, 500) + 31 else 0f)
        // El juego que sigue abierto va el primero, en verde y con su propio nombre.
        val abierto = (estado.sesion?.juego ?: estado.quedado)?.takeIf { com.bisel.launcher.Pestana.JUGANDO in estado.pestanas }
        // Solo se lee el nombre de la sección en la que se está, salvo que se quieran todos.
        val soloDibujos = grande && !a.nombresBarra
        val nombres = anchoDe(estado.pestanas.map { if (it == com.bisel.launcher.Pestana.JUGANDO && abierto != null) "" else com.bisel.nucleo.Textos.de(it.nombre) }, 16f, 700) + (if (abierto != null) minOf(anchoDe(listOf(abierto.titulo), 16f, 700), 190f) + 14f else 0f)
        // En claro, la barra y el reloj llevan placa, que también ocupa.
        val sitio = 960f / e.escala - 80 - 74 - rincon - (if (e.oscuro) 18 else 54) - nombres - estado.pestanas.size * 23
        // A los lados de cada una y entre el dibujo y el nombre.
        val huecos = if (!grande || soloDibujos) null else listOf(13 to 8, 10 to 8, 8 to 8, 5 to 8, 4 to 6, 3 to 6, 2 to 5).firstOrNull { (lado, medio) -> estado.pestanas.size * (lado * 2 + medio) <= sitio }
        // Con ocho secciones o más, antes de quedarse en dibujos sin nombre se quitan los dibujos: un nombre se entiende solo.
        val soloNombre = if (!grande || soloDibujos || huecos != null) null else listOf(10, 8, 6, 5).firstOrNull { estado.pestanas.size * it * 2 <= sitio + estado.pestanas.size * 19 }
        val conNombres = huecos != null || soloNombre != null
        // Con placa detrás, la de la sección cabe dentro sin tocar sus bordes.
        val margen = if (enPlaca) 12.dp else 9.dp
        val (hueco, medio) = huecos ?: ((soloNombre ?: if (soloDibujos) (if (estado.pestanas.size * 45 + (if (abierto != null) 200 else 0) <= 960f / e.escala - 80 - 74 - rincon - 110) 13 else 8) else if (grande) 8 else if (estado.pestanas.size > 8) 6 else if (estado.pestanas.size > 7) 8 else if (estado.pestanas.size > 6) 10 else 14) to 8)
        Lateral("L1") { estado.pestana(-1) }
        Spacer(Modifier.width(4.dp))
        estado.pestanas.forEach { p ->
            val esta = actual == p
            if (p == com.bisel.launcher.Pestana.JUGANDO && abierto != null) return@forEach JuegoEnBarra(abierto.titulo, estado.pausado, esta, margen) { estado.abrir(p) }
            // La sección en la que se está lleva su placa, su nombre y el color de acento. Las demás, solo el dibujo si no caben.
            Row(
                // Se puede tocar toda la altura de la barra, no solo la placa.
                Modifier.height(56.dp).toque(p.nombre, esta, null) { estado.abrir(p) }.padding(horizontal = 2.dp, vertical = margen)
                    .background(if (esta) acentuada() else Color.Transparent, CircleShape).padding(horizontal = hueco.dp),
                Arrangement.spacedBy(medio.dp), Alignment.CenterVertically
            ) {
                if (soloNombre == null) Signo(simbolo(p), 19.dp, if (esta) c.ac else c.mu)
                if (esta || conNombres) Texto(p.nombre, 16f * (if (grande) 1f else minOf(1f, 100f / e.letra)), color = if (esta) c.fg else c.mu, peso = if (esta) 700 else 600, lineas = 1)
            }
        }
        Spacer(Modifier.width(2.dp))
        Lateral("R1") { estado.pestana(1) }
    }
}

/** El juego que sigue abierto. En la pantalla pequeña no cabe siempre su nombre: sale al llegar a él. */
@Composable
private fun JuegoEnBarra(titulo: String, pausado: Boolean, esta: Boolean, margen: androidx.compose.ui.unit.Dp, alTocar: () -> Unit) {
    val c = LocalColores.current
    val grande = LocalGrande.current
    val tono = if (pausado) c.espera else c.vivo
    Row(
        Modifier.height(56.dp).toque(titulo, esta, alTocar = alTocar).padding(horizontal = 2.dp, vertical = margen).background(if (esta) tono else tono.copy(alpha = .2f), CircleShape).padding(horizontal = if (grande) 13.dp else 9.dp),
        Arrangement.spacedBy(7.dp), Alignment.CenterVertically
    ) {
        Signo(if (pausado) Icono.PAUSA else Icono.JUGAR, 17.dp, if (esta) c.bg else tono)
        if (grande || esta) Texto(com.bisel.nucleo.Textos.tal(titulo), 16f * (if (grande) 1f else minOf(1f, 100f / LocalEstilo.current.letra)), Modifier.widthIn(max = if (grande) 190.dp else 96.dp), color = if (esta) c.bg else c.fg, peso = 700, lineas = 1)
    }
}

/** La página del juego que sigue abierto, con una pantalla: encima de su arte, lo que se puede hacer con él. */
@Composable
internal fun PaginaDelAbierto(estado: Estado, v: Vista, modifier: Modifier) {
    val c = LocalColores.current
    val juego = estado.quedado ?: return
    val sel = estado.seleccion(Estado.Z_RENGLONES, v)
    val hoy = estado.minutosDeHoy(juego)
    Column(modifier.padding(start = 4.dp, bottom = 30.dp), Arrangement.spacedBy(10.dp, Alignment.Bottom)) {
        Texto(if (estado.pausado) "En pausa" else "Abierto ahora", 17f, color = if (estado.pausado) c.espera else c.vivo, peso = 700, lineas = 1)
        Titular(juego.titulo, if (juego.titulo.length > 24) 42f else 58f, lineas = 2)
        Texto(if (hoy > 0) "Hoy llevas ${duracion(hoy)}" else jugado(estado, juego), 18f, color = c.fg, peso = 550, lineas = 1)
        Spacer(Modifier.height(6.dp))
        Row(Modifier, Arrangement.spacedBy(10.dp)) {
            estado.renglones(v).forEachIndexed { i, r ->
                val t = if (r.principal) c.ao else c.fg
                Row(
                    Modifier.height(60.dp).marco(i == sel, 30, true).redondo(27).background(if (r.principal) c.ac else c.s2).toque(r.titulo, i == sel) { estado.tocar(Estado.Z_RENGLONES, i) }.padding(horizontal = 22.dp),
                    Arrangement.spacedBy(10.dp), Alignment.CenterVertically
                ) {
                    r.icono?.let { Signo(it, 18.dp, t) }
                    Texto(r.titulo, 18f, color = t, peso = 700, lineas = 1)
                }
            }
        }
    }
}

private fun simbolo(p: com.bisel.launcher.Pestana) = when (p) {
    com.bisel.launcher.Pestana.JUGANDO -> Icono.JUGAR; com.bisel.launcher.Pestana.JUEGOS -> Icono.MANDO; com.bisel.launcher.Pestana.PC -> Icono.MONITOR; com.bisel.launcher.Pestana.STREAMING -> Icono.ESTELA; com.bisel.launcher.Pestana.PS5 -> Icono.TORRE
    com.bisel.launcher.Pestana.APPS -> Icono.REJILLA; com.bisel.launcher.Pestana.BUSCAR -> Icono.LUPA; com.bisel.launcher.Pestana.TIEMPO -> Icono.RELOJ; com.bisel.launcher.Pestana.AJUSTES -> Icono.AJUSTES
}

@Composable
fun Lateral(nombre: String, alTocar: () -> Unit) {
    val c = LocalColores.current
    Box(Modifier.height(56.dp).widthIn(min = 34.dp).toque(nombre, alTocar = alTocar), Alignment.Center) {
        Box(Modifier.border(1.dp, c.ln, RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) { Texto(nombre, 13f * (if (LocalGrande.current) 1f else minOf(1f, 100f / LocalEstilo.current.letra)), color = c.mu, peso = 700) }
    }
}

/**
 * Donde la pantalla pequeña es solo para las carátulas, los atajos salen si se deja quieta un momento, y se van solos:
 * jugar sin entrar en la ficha y cambiar las pantallas de sitio no se adivinan.
 */
@Composable
fun BoxScope.Atajos(estado: Estado, v: Vista) {
    val c = LocalColores.current
    var ve by remember { mutableStateOf(false) }
    LaunchedEffect(estado.cursor, v, estado.rapido) { ve = false; kotlinx.coroutines.delay(3_500); ve = !estado.rapido; kotlinx.coroutines.delay(7_000); ve = false }
    androidx.compose.animation.AnimatedVisibility(ve && LocalAjustes.current.pistas, Modifier.align(Alignment.BottomCenter), enter = androidx.compose.animation.fadeIn(tween(LocalEstilo.current.ritmo.hasta(260))), exit = androidx.compose.animation.fadeOut(tween(LocalEstilo.current.ritmo.hasta(160)))) {
        val acciones = Botones.de(estado, v)
        val pistas = listOf(Boton.JUGAR, Boton.START, Boton.SELECT, Boton.Y).mapNotNull { b -> acciones[b]?.texto?.takeIf { it.isNotEmpty() }?.let { t -> b.rotulo to if (b == Boton.JUGAR && t.startsWith("Seguir con ")) "Seguir" else if (b == Boton.SELECT) "Pantallas" else t } }
        Box(Modifier.fillMaxWidth().height(84.dp).background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Transparent, .5f to c.bg.copy(alpha = .93f), 1f to c.bg)).padding(horizontal = 18.dp), Alignment.BottomStart) {
            Box(Modifier.height(46.dp), Alignment.CenterStart) { Teclitas(pistas, Modifier.fillMaxWidth(), 13.dp) }
        }
    }
}

/** Qué hace cada botón en este momento, leído de la misma tabla que obedece el mando. */
@Composable
fun Pistas(estado: Estado, modifier: Modifier = Modifier, v: Vista = estado.vista) {
    if (!LocalAjustes.current.pistas) return Spacer(Modifier.height(16.dp))
    val cambiados = LocalAjustes.current.botonesCambiados
    val acciones = Botones.de(estado, v)
    fun impresa(b: Boton) = if (cambiados && b == Boton.A) "B" else if (cambiados && b == Boton.B) "A" else b.rotulo
    val lados = Botones.lados(estado, v)
    val chica = !LocalGrande.current
    val pistas = buildList {
        fun de(b: Boton, junto: Boton? = null) { acciones[b]?.takeIf { it.texto.isNotEmpty() }?.let { add((if (junto != null && junto in acciones) impresa(junto) + " " else "") + impresa(b) to if (chica) it.texto.removeSuffix(" juego").substringBefore(" con ") else it.texto) } }
        // «A cambia» y «‹ › cambia» es decirlo dos veces.
        if (lados == null || acciones[Boton.A]?.texto != lados) de(Boton.A)
        if (lados != null) add((if (lados == "Mover") "‹ ›" else "‹ ›") to lados)
        de(Boton.B); if (chica || acciones[Boton.START]?.texto != "Menú") de(Boton.START); if (!chica) de(Boton.JUGAR); de(Boton.X); de(Boton.Y); de(Boton.R1, Boton.L1); de(Boton.R2, Boton.L2); if (!chica && v is Vista.Carpeta && estado.filtros(v).isNotEmpty()) add("RS ‹ ›" to "Letra"); if (!chica && acciones[Boton.START]?.texto == "Menú") de(Boton.START); if (!chica) de(Boton.SELECT); if (chica && v == Vista.Buscar) de(Boton.JUGAR)
    }
        // Con la letra grande no caben todas: antes que nada, lo que hace A, cómo se vuelve, lo propio de esta vista y los dos menús, que llevan a lo demás.
    val antes = setOf(impresa(Boton.A), "‹ ›", impresa(Boton.B), Boton.JUGAR.rotulo, if (acciones[Boton.Y]?.texto == "Opciones") Boton.Y.rotulo else Boton.X.rotulo, Boton.START.rotulo)
    Box(modifier, Alignment.CenterStart) { Teclitas(pistas, Modifier.fillMaxWidth(), if (chica) 13.dp else 18.dp, antes) }
}

/** Todo lo que se maneja con el mando: listas, rejillas y botones de la vista actual. */
@Composable
fun Contenido(estado: Estado, sistema: Sistema, modifier: Modifier = Modifier, v: Vista = estado.vista) {
    // El verbo de A es el mismo en el pie, al tocar y para un lector de pantalla.
    val verbo = if (v == estado.vista) Botones.de(estado, v)[Boton.A]?.texto?.ifEmpty { null } else null
    CompositionLocalProvider(LocalVerbo provides verbo) { Column(if (v == estado.vista) modifier.cede(estado.golpe) else modifier) {
        when (v) {
            Vista.Inicio, is Vista.Carpeta -> if (estado.zonas(v).none { it.total > 0 }) Vacio(estado, v) else Juegos(estado, v)
            is Vista.Ficha -> Ficha(estado, v)
            Vista.Pc, Vista.Streaming, Vista.Ps5 -> Cintas(estado, v)
            Vista.Apps -> Apps(estado, sistema, estado.soloApps, Modifier.weight(1f), v)
            Vista.Buscar -> if (estado.repartida) BuscarApilado(estado, sistema) else BuscarTodo(estado, sistema)
            Vista.MiTiempo -> if (estado.zonas(v).isEmpty()) Vacio(estado, v) else if (estado.repartida) ListaTiempo(estado, v) else TiempoUna(estado, v)
            Vista.Escribir -> Escribir(estado, estado.escritura)
            is Vista.Logros -> Logros(estado, v)
            is Vista.Imagenes -> Imagenes(estado, v)
            is Vista.Leer -> estado.leyendo?.let { Lector(it, Modifier.weight(1f).fillMaxWidth()) }
            is Vista.Navegar -> estado.navegando?.let { Pagina(estado, it, v == estado.vista, Modifier.weight(1f).fillMaxWidth()) }
            is Vista.Info -> Info(estado, v, Modifier.weight(1f).fillMaxWidth())
            is Vista.Lista, is Vista.Asistente -> Renglones(estado, v)
        }
    } }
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
private fun ColumnScope.Vacio(estado: Estado, v: Vista) = estado.vacio(v).let { x -> Mensaje(x.titulo, x.texto, x.verbo) { estado.aceptar() } }

private fun List<Zona>.de(nombre: String) = firstOrNull { it.nombre == nombre && it.total > 0 }

@Composable
private fun ColumnScope.Juegos(estado: Estado, v: Vista) {
    val c = LocalColores.current
    val zonas = estado.zonas(v)
    val tema = estado.ajustes.tema
    if (v == Vista.Inicio && estado.enCintas) return Cintas(estado, v)

    zonas.de(Estado.Z_RECIENTES)?.let { z ->
        if (estado.repartida) Texto("Seguir jugando", 16f, Modifier.padding(bottom = 4.dp), c.mu, peso = 600)
        val sel = estado.seleccion(Estado.Z_RECIENTES, v)
        Fila(z, sel, if (estado.enCuadros) 88.dp else if (!LocalGrande.current) 126.dp else 122.dp) { i, m -> estado.filaReciente.getOrNull(i)?.let { Portada(it, i == sel, m, conTitulo = false) { estado.tocar(Estado.Z_RECIENTES, i) } } }
        Spacer(Modifier.height(10.dp))
    }
    zonas.de(Estado.Z_FAVORITOS)?.let { z ->
        if (estado.repartida) Texto("Favoritos", 16f, Modifier.padding(bottom = 4.dp), c.mu, peso = 600)
        val sel = estado.seleccion(Estado.Z_FAVORITOS, v)
        Fila(z, sel, if (estado.enCuadros) 88.dp else if (!LocalGrande.current) 126.dp else 122.dp) { i, m -> estado.filaFavoritos.getOrNull(i)?.let { Portada(it, i == sel, m, conTitulo = false) { estado.tocar(Estado.Z_FAVORITOS, i) } } }
        Spacer(Modifier.height(10.dp))
    }
    zonas.de(Estado.Z_FICHAS)?.let { z ->
        val sel = estado.seleccion(Estado.Z_FICHAS, v)
        Fila(z, sel, 46.dp) { i, m ->
            estado.carpetas.getOrNull(i)?.let { k ->
                val activa = i == estado.ficha
                // La consola abierta lleva el acento aunque el cursor esté en sus juegos; el marco dice dónde está el mando.
                Box(m.marco(i == sel, 12, true).background(if (activa && i == sel) c.bg else Color.Transparent, esquina(9)).background(if (activa) acentuada() else Color.Transparent, esquina(9)).toque(k.nombre, activa, null) { estado.tocar(Estado.Z_FICHAS, i) }.padding(horizontal = 11.dp), Alignment.Center) {
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (Caratulas.conIcono(k.id)) DibujoConsola(Consolas.porId(k.id)!!, Arte.ICONO, Modifier.size(24.dp))
                        Texto(if (k.id == Estado.RECIENTES && !estado.doble) k.nombre else k.corto, 15f, color = if (i == sel && LocalEstilo.current.marca == com.bisel.launcher.Marca.RELLENO && !activa) c.so else c.fg, peso = if (activa) 700 else 600, lineas = 1)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
    zonas.de(Estado.Z_CONSOLAS)?.let { z ->
        if (tema == Tema.ESCAPARATE && estado.repartida) Texto("Consolas", 16f, Modifier.padding(bottom = 4.dp), c.mu, peso = 600)
        val sel = estado.seleccion(Estado.Z_CONSOLAS, v)
        Rejilla(z, sel, if (tema == Tema.CARTEL) 3.dp else 5.dp, Modifier.weight(1f).fillMaxWidth(), cuadrada = estado.enCuadros) { i, m ->
            estado.carpetas.getOrNull(i)?.let { k ->
                val toque = { estado.tocar(Estado.Z_CONSOLAS, i) }
                when (tema) {
                    Tema.CARTEL -> if (z.columnas > 2) Casilla(k, i == sel, m, toque) else Linea(if (z.columnas == 1) k.nombre else k.corto, cuantos(k.juegos.size), k.juegos, i == sel, z.columnas == 1, m, 19f, false, k, toque)
                    Tema.PANORAMICO -> Ancha(k.nombre, cuantos(k.juegos.size), k.juegos, i == sel, m, k, toque)
                    Tema.TIPOGRAFICO -> Letra(k, i == sel, z.columnas == 1, m, toque)
                    else -> Casilla(k, i == sel, m, toque)
                }
            }
        }
    }
    val filtros = estado.filtros(v)
    if (filtros.isNotEmpty() && (LocalGrande.current || v !is Vista.Carpeta)) Row(Modifier.fillMaxWidth().padding(bottom = 2.dp).height(if (LocalGrande.current) 48.dp else 56.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        Lateral("L2") { estado.otroFiltro(-1) }
        filtros.forEach { (f, n) ->
            val esta = f == estado.filtro
            // Se toca toda la altura; la placa sigue siendo la pequeña.
            Row(Modifier.fillMaxHeight().toque(leido(f.nombre, "$n"), esta, null) { estado.ponerFiltro(f) }.padding(vertical = if (LocalGrande.current) 8.dp else 12.dp).background(if (esta) acentuada() else Color.Transparent, CircleShape).padding(horizontal = if (!LocalGrande.current) 9.dp else 13.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                Texto(f.nombre, 15f, color = if (esta) c.fg else c.mu, peso = if (esta) 700 else 600, lineas = 1)
                if (LocalGrande.current || esta) Texto("$n", 14f, color = if (esta) c.fg else c.mu, peso = 650, lineas = 1)
            }
        }
        Lateral("R2") { estado.otroFiltro(1) }
    }
    zonas.de(Estado.Z_JUEGOS)?.let { z ->
        val sel = estado.seleccion(Estado.Z_JUEGOS, v)
        val lista = estado.listaJuegos(v)
        val enLista = estado.ajustes.enLista((v as? Vista.Carpeta)?.categoria ?: estado.carpetas.getOrNull(estado.ficha)?.id)
        // Con una sola fila a la vista, asoma la siguiente.
        val asoma = v is Vista.Carpeta && estado.asoma(v.categoria, z)
        Rejilla(z, sel, if (enLista) 3.dp else 6.dp, Modifier.weight(1f).fillMaxWidth(), asoma = if (asoma) 128.dp else 0.dp) { i, m ->
            lista.getOrNull(i)?.let { j ->
                val toque = { estado.tocar(Estado.Z_JUEGOS, i) }
                val detalle = if (j.remoto != null) "En RomM" else tiempo(estado, j)
                when (tema) {
                    Tema.CARTEL -> if (z.columnas > 2) Portada(j, i == sel, m, alTocar = toque) else Linea(j.titulo, detalle, listOf(j), i == sel, z.columnas == 1, m, 18f, j.remoto != null, null, toque)
                    Tema.TIPOGRAFICO -> Linea(j.titulo, detalle, null, i == sel, z.columnas == 1, m, if (z.columnas == 1) 25f else 18f, j.remoto != null, null, toque)
                    Tema.PANORAMICO -> if (enLista) Linea(j.titulo, detalle, listOf(j), i == sel, true, m, 18f, j.remoto != null, null, toque, conIcono = true) else Ancha(j.titulo, detalle, listOf(j), i == sel, m, null, toque, !estado.repartida && estado.ajustes.logosPanorama)
                    else -> if (enLista) Linea(j.titulo, detalle, listOf(j), i == sel, true, m, 18f, j.remoto != null, null, toque, conIcono = true) else Portada(j, i == sel, m, alTocar = toque)
                }
            }
        }
    }
}

/** Una fila del inicio. */
private class Tira(val zona: String, val nombre: String, val juegos: List<Juego>?)

/**
 * El inicio de Escaparate: varias filas, una encima de otra. La fila en la que se está manda y se ve grande; la
 * siguiente asoma en pequeño y las demás esperan fuera. Lo elegido se queda a la izquierda y es la fila la que corre.
 */
@Composable
private fun ColumnScope.Cintas(estado: Estado, v: Vista) {
    val a = LocalAjustes.current
    val s = estado.seccionDe(v)
    val suyos = if (v.deAparatos) remember(a, s) { a.para(s) } else a
    CompositionLocalProvider(LocalAjustes provides suyos) { Tiras(estado, v, suyos) }
}

@Composable
private fun ColumnScope.Tiras(estado: Estado, v: Vista, ajustes: com.bisel.launcher.Ajustes) {
    val zonas = estado.zonas(v)
    // PC, Streaming y PS5 usan lo mismo, con sus juegos, sus aparatos y sus apps.
    val pc = v.deAparatos
    val tiras = (if (pc) listOf(
        Tira(Estado.Z_PC, when (v) { Vista.Pc -> "Juegos en la consola"; Vista.Streaming -> "Juegos en tu PC"; else -> "Juegos de PS5" }, estado.juegosDe(v)),
        Tira(Estado.Z_EQUIPOS, when (v) { Vista.Pc -> "Añadir juegos"; Vista.Streaming -> "Tus PC"; else -> "Tu PS5" }, null), Tira(Estado.Z_APPS, "Apps", null)
    ) else listOf(
        Tira(Estado.Z_RECIENTES, "Seguir jugando", estado.filaReciente), Tira(Estado.Z_CONSOLAS, "Consolas", null),
        Tira(Estado.Z_FAVORITOS, "Favoritos", estado.filaFavoritos), Tira(Estado.Z_EMPEZAR, "Por empezar", estado.filaEmpezar), Tira(Estado.Z_MAS_JUGADOS, "Más jugados", estado.filaMas)
    )).filter { t -> zonas.any { it.nombre == t.zona && it.total > 0 } }.sortedBy { t -> zonas.indexOfFirst { it.nombre == t.zona } }
    val seccion = estado.seccionDe(v)
    val activa = tiras.indexOfFirst { estado.seleccion(it.zona, v) >= 0 }.coerceAtLeast(0)
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val unica = !pc && estado.inicioEspecial == "Signature"
        val dos = !unica && tiras.size > 1
        val chicas = !LocalGrande.current
        val chica = if (!dos) 0.dp else if (!LocalGrande.current) 92.dp else 74.dp
        val rotulo = 25.dp
        val cabe = maxHeight - chica - rotulo * (if (dos) 2 else 1) - (if (dos) 8.dp else 0.dp)
        val enRejilla = pc && seccion.cuadros && tiras[activa].zona == Estado.Z_PC
        val grande = if (enRejilla) cabe.coerceAtLeast(90.dp) else (cabe.coerceIn(90.dp, if (!LocalGrande.current) 250.dp else 236.dp) * (if (pc) seccion.tamano / 100f else 1f)).coerceAtLeast(76.dp)
        // Con las filas más bajas cabe también la tercera.
        val vistas = if (unica) 1 else 2 + if (pc && !enRejilla) ((cabe - grande) / (rotulo + chica.coerceAtLeast(1.dp))).toInt().coerceAtLeast(0) else 0
        // Siempre dos a la vista: la activa y la siguiente o, en la última, la anterior.
        val primera = activa.coerceAtMost((tiras.size - vistas).coerceAtLeast(0))
        Column(Modifier.fillMaxSize()) {
            tiras.forEachIndexed { n, t ->
                val esta = n == activa
                val fuera = n < primera || n >= primera + vistas
                key(t.zona) {
                    val sitio = if (fuera) 0.dp else rotulo + (if (esta) grande else chica) + if (n == primera && dos) 8.dp else 0.dp
                    val alto by animateDpAsState(sitio, tween(LocalEstilo.current.recorre, easing = FastOutSlowInEasing), label = "tira")
                    if (alto > .5.dp || !fuera) Box(Modifier.fillMaxWidth().height(alto).alpha(if (fuera) (alto / (rotulo + chica)).coerceIn(0f, 1f) * .6f else 1f)) {
                        val h = if (esta) grande else chica
                        val sel = estado.seleccion(t.zona, v)
                        val total = zonas.first { it.nombre == t.zona }.total
                        if (t.juegos != null && esta && enRejilla) Column {
                            Row(Modifier.height(rotulo).padding(start = 5.dp), Arrangement.spacedBy(8.dp)) {
                                Texto(t.nombre, 15f, peso = 700, lineas = 1)
                                if (total > 1) Texto("${estado.lugarEn(t.zona, v) + 1} de $total", 14f, color = LocalColores.current.mu, peso = 550, alto = 1.4f, lineas = 1)
                            }
                            Rejilla(zonas.first { it.nombre == t.zona }, sel, 6.dp, Modifier.height(h).fillMaxWidth()) { i, m -> t.juegos.getOrNull(i)?.let { j -> Portada(j, i == sel, m) { estado.tocar(t.zona, i) } } }
                        }
                        else if (t.juegos != null) Cinta(estado, t.nombre, total, sel, estado.lugarEn(t.zona, v), esta, h, rotulo, { i, a -> (a - MARCO) * (t.juegos.getOrNull(i)?.let { Caratulas.proporcion(ajustes, it.consola) } ?: .7f) + MARCO }) { i, s, m ->
                            t.juegos.getOrNull(i)?.let { j -> Portada(j, s, m, conTitulo = unica && ajustes.titulosVisibles) { estado.tocar(t.zona, i) } }
                        }
                        else Cinta(estado, t.nombre, total, sel, estado.lugarEn(t.zona, v), esta, h, rotulo, { _, a ->
                            // Al elegirla crece, pero nunca se estrecha: se veía como si la casilla se deformara.
                            if (t.zona == Estado.Z_EQUIPOS) (if (chicas) 1.85f else 2.5f).let { k -> if (a > 110.dp) maxOf(a * 1.2f, 110.dp * k) else a * k }
                            else if (a <= 110.dp) a * 1.45f else if (pc) maxOf(a * .76f, 110.dp * 1.45f) else a * .76f
                        }) { i, s, m ->
                            if (t.zona == Estado.Z_EQUIPOS) estado.fichasDe(v).getOrNull(i)?.let { f -> CasillaAparato(f, s, m) { estado.tocar(t.zona, i) } }
                            else if (pc) estado.appsDe(v).getOrNull(i)?.let { app -> CasillaApp(app, s, m) { estado.tocar(t.zona, i) } } else estado.carpetas.getOrNull(i)?.let { k -> Casilla(k, s, m) { estado.tocar(t.zona, i) } }
                        }
                    }
                }
            }
        }
    }
}

/** Un PC, una PS5 o algo que hacer con ellos. La marca dice si está encendido. */
@Composable
private fun CasillaAparato(f: com.bisel.launcher.FichaAparato, elegida: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val c = LocalColores.current
    val suyo = if (f.clave.isEmpty()) null else LocalDatos.current(Juego("${Consolas.ANDROID}:${f.clave}", "", Consolas.ANDROID, f.clave))
    val portada = suyo?.portada?.takeIf { it.startsWith("/") }?.let { java.io.File(it) }
    val propio = suyo?.icono?.takeIf { it.startsWith("/") }?.let { java.io.File(it) }
    BoxWithConstraints(modifier.marco(elegida, 14).redondo(10).background(c.s1).toque(leido(f.titulo, f.detalle), elegida, alTocar = alTocar)) {
        if (portada != null) {
            // Con imagen propia, la casilla es la imagen: el nombre va debajo, sobre un velo.
            AsyncImage(portada, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(.45f to Color.Transparent, 1f to Color.Black.copy(alpha = .82f))))
            // Sobre una imagen cualquiera, la marca necesita su propio fondo.
            if (f.estado != null) Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(24.dp).background(c.bg.copy(alpha = .92f), CircleShape), Alignment.Center) { MarcaEstado(f.estado, 13.dp) }
            Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 12.dp, vertical = 9.dp)) {
                Texto(f.titulo, if (this@BoxWithConstraints.maxHeight < 110.dp) 15f else 20f, color = Color.White, peso = 700, alto = 1.15f, lineas = 1)
                if (elegida && f.estado != null) Texto(f.detalle, 14f, color = Color.White, peso = 600, alto = 1.2f, lineas = 1)
            }
        } else if (maxHeight < 110.dp) Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            if (propio != null) AsyncImage(propio, null, Modifier.size(30.dp).redondo(6), contentScale = ContentScale.Fit) else if (f.icono != null) Signo(f.icono, 22.dp, if (f.estado != null) c.fg else c.ac)
            // Aquí no cabe todo: el estado se lee al elegirla y, mientras, lo dice la forma de la marca.
            Column(Modifier.weight(1f)) {
                val conEstado = elegida && f.estado != null
                Texto(f.titulo, 15f, peso = 650, alto = 1.15f, lineas = if (conEstado) 1 else 2)
                if (conEstado) Texto(f.detalle, 14f, color = c.mu, peso = 600, alto = 1.2f, lineas = 1)
            }
            if (f.estado != null) MarcaEstado(f.estado, 13.dp)
        } else Column(Modifier.fillMaxSize().padding(18.dp), Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { if (propio != null) AsyncImage(propio, null, Modifier.size(64.dp).redondo(8), contentScale = ContentScale.Fit) else if (f.icono != null) Signo(f.icono, 38.dp, if (f.estado != null) c.fg else c.ac) else Spacer(Modifier.size(1.dp)); if (f.estado != null) MarcaEstado(f.estado, 15.dp) }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Texto(f.titulo, 20f, peso = 700, alto = 1.12f, lineas = 2)
                if (f.detalle.isNotEmpty() && (elegida || f.estado != null)) Texto(f.detalle, 15f, color = c.mu, alto = 1.25f, lineas = if (this@BoxWithConstraints.maxHeight < 170.dp) 1 else 2)
            }
        }
    }
}

/** El estado de un aparato por su forma: lleno, a medias, hueco o de puntos. El color solo lo refuerza. */
@Composable
private fun MarcaEstado(estado: com.bisel.nucleo.EstadoEquipo, lado: Dp) {
    val c = LocalColores.current
    Canvas(Modifier.size(lado)) {
        val g = size.minDimension * .17f
        val aro = Size(size.width - g, size.height - g)
        fun aro(color: Color, trazos: androidx.compose.ui.graphics.PathEffect? = null) = drawArc(color, -90f, 360f, false, Offset(g / 2, g / 2), aro, style = Stroke(g, pathEffect = trazos))
        when (estado) {
            com.bisel.nucleo.EstadoEquipo.ENCENDIDO -> drawCircle(c.vivo)
            com.bisel.nucleo.EstadoEquipo.REPOSO -> { aro(c.espera); drawArc(c.espera, 90f, 180f, true) }
            com.bisel.nucleo.EstadoEquipo.APAGADO -> aro(c.mu)
            com.bisel.nucleo.EstadoEquipo.SIN_COMPROBAR -> (Math.PI.toFloat() * aro.width / 12).let { aro(c.mu, androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(it, it))) }
        }
    }
}

@Composable
private fun CasillaApp(app: com.bisel.launcher.AppInstalada, elegida: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    BoxWithConstraints(modifier.marco(elegida, 14).redondo(10).background(LocalColores.current.s1).toque(app.nombre, elegida, alTocar = alTocar), Alignment.Center) {
        val baja = maxHeight < 110.dp
        val lado = if (baja) maxHeight * .66f else minOf(maxWidth * .52f, maxHeight * .46f)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (maxHeight < 150.dp) 8.dp else 12.dp)) {
            IconoPaquete(app.paquete, Modifier.size(lado))
            if (!baja) Texto(com.bisel.nucleo.Textos.tal(app.nombre), if (app.nombre.split(' ').any { it.length > 13 }) 14f else 16f, Modifier.padding(horizontal = 6.dp), peso = 650, alto = 1.15f, lineas = 2, alinear = TextAlign.Center)
        }
    }
}

/** Lo que ocupa el marco de la selección alrededor de una carátula. */
internal val MARCO = 12.dp

@Composable
internal fun Cinta(
    estado: Estado, nombre: String, total: Int, elegido: Int, recordado: Int, activa: Boolean, alto: Dp, altoRotulo: Dp, ancho: (Int, Dp) -> Dp, celda: @Composable (Int, Boolean, Modifier) -> Unit
) {
    val c = LocalColores.current
    val milis = LocalEstilo.current.recorre
    val margen = if (!LocalGrande.current) 14.dp else 40.dp
    val s = rememberScrollState()
    val densidad = LocalDensity.current
    val hueco = 4.dp
    // Lo que no está elegido, algo más bajo: así destaca sin cambiar de sitio.
    fun altoDe(i: Int) = if (activa && i != elegido) alto * .88f else alto
    LaunchedEffect(recordado, total, activa, alto) {
        val destino = with(densidad) { (0 until recordado.coerceIn(0, (total - 1).coerceAtLeast(0))).sumOf { (ancho(it, altoDe(it)) + hueco).toPx().toDouble() }.toFloat() }
        deslizar(milis, { destino.coerceAtMost(s.maxValue.toFloat()) - s.value }) { d -> s.scrollBy(d) }
        // Mientras la fila crece, aún no se sabe hasta dónde llega: se remata cuando ha terminado.
        delay(milis + 40L)
        deslizar(milis, { destino.coerceAtMost(s.maxValue.toFloat()) - s.value }) { d -> s.scrollBy(d) }
    }
    Column {
        val firma = estado.inicioEspecial == "Signature" && estado.vista == Vista.Inicio && activa
        Row((if (firma) Modifier.fillMaxWidth() else Modifier).height(altoRotulo).padding(start = 5.dp), Arrangement.spacedBy(8.dp)) {
            Texto(nombre, 15f, color = if (activa) c.fg else c.mu, peso = if (activa) 700 else 600, lineas = 1)
            if (activa && total > 1) Texto("${recordado + 1} de $total", 14f, color = c.mu, peso = 550, alto = 1.4f, lineas = 1)
            if (firma) {
                val filas = estado.zonas().filter { it.total > 0 }
                val aqui = filas.indexOfFirst { it.nombre == estado.zonaDe(Vista.Inicio)?.first }
                Spacer(Modifier.weight(1f))
                if (aqui > 0) Texto("↑", 17f, Modifier.toque("Fila anterior") { estado.irAFilaInicio(filas[aqui - 1].nombre) }.padding(horizontal = 10.dp), peso = 700)
                if (aqui >= 0 && aqui < filas.lastIndex) Texto("↓", 17f, Modifier.toque("Fila siguiente") { estado.irAFilaInicio(filas[aqui + 1].nombre) }.padding(horizontal = 10.dp), peso = 700)
                if (filas.any { it.nombre == Estado.Z_CONSOLAS } && filas.getOrNull(aqui)?.nombre != Estado.Z_CONSOLAS) {
                    Texto("Biblioteca  ›", 15f, Modifier.toque("Biblioteca") { estado.irAFilaInicio(Estado.Z_CONSOLAS) }.padding(horizontal = 6.dp), peso = 650)
                }
            }
        }
        val altura by animateDpAsState(alto, tween(milis, easing = FastOutSlowInEasing), label = "cinta")
        val medio = with(densidad) { (ancho(0, alto * .88f) + hueco).toPx() }.coerceAtLeast(1f)
        val cerca by remember(medio, total) { androidx.compose.runtime.derivedStateOf { (s.value / medio).toInt().let { it - it / 4 - 10..it + it / 4 + 22 } } }
        Row(Modifier.height(altura).desborda(margen).horizontalScroll(s).padding(horizontal = margen), Arrangement.spacedBy(hueco), Alignment.Bottom) {
            for (i in 0 until total) {
                // Con cientos de juegos solo se dibujan los que están cerca de la vista; los demás guardan su sitio.
                if (total > 40 && i !in cerca) { Spacer(Modifier.width(ancho(i, altoDe(i))).height(altoDe(i))); continue }
                val h by animateDpAsState(altoDe(i), tween(if (LocalEstilo.current.reducido) 0 else LocalEstilo.current.ritmo.foco, easing = FastOutSlowInEasing), label = "alto")
                // El turno es el de al entrar: moverse por la fila no lo cambia.
                val orden = remember { ((i - recordado).coerceAtLeast(0) + if (activa) 0 else 3).coerceAtMost(12) }
                EnSuTurno(orden, .1f) { celda(i, i == elegido, it.width(ancho(i, h)).height(h)) }
            }
        }
    }
}

/** Ocupa también los márgenes de la pantalla, para que la fila llegue hasta el borde. */
internal fun Modifier.desborda(margen: Dp) = layout { pieza, limites ->
    val m = margen.roundToPx()
    val p = pieza.measure(limites.copy(minWidth = limites.maxWidth + m * 2, maxWidth = limites.maxWidth + m * 2))
    layout(limites.maxWidth, p.height) { p.place(-m, 0) }
}

/** Fila que se desplaza en horizontal, con celdas del ancho de su contenido. */
@Composable
fun Fila(zona: Zona, elegido: Int, alto: Dp, celda: @Composable (Int, Modifier) -> Unit) {
    val s = rememberLazyListState()
    val milis = LocalEstilo.current.recorre
    val sangre = sangre()
    LaunchedEffect(elegido, zona.total) {
        if (elegido < 0) return@LaunchedEffect
        deslizar(milis, {
            val info = s.layoutInfo
            val v = info.visibleItemsInfo.firstOrNull { it.index == elegido }
            when {
                info.visibleItemsInfo.isEmpty() -> 1f
                v == null -> (info.viewportEndOffset - info.viewportStartOffset) * if (elegido < info.visibleItemsInfo.first().index) -.9f else .9f
                v.offset < 0 -> v.offset.toFloat()
                v.offset + v.size > info.viewportEndOffset - info.afterContentPadding -> (v.offset + v.size - info.viewportEndOffset + info.afterContentPadding).toFloat()
                else -> 0f
            }
        }) { d -> s.scrollBy(d) }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().height(alto)) {
        LazyRow(Modifier.fillMaxSize().rebosa(sangre).orla(sangre, maxWidth, false, s.canScrollBackward, s.canScrollForward), s, PaddingValues(sangre), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            items(zona.total) { i -> EnSuTurno(i.coerceAtMost(9), .1f) { celda(i, it.fillMaxHeight()) } }
        }
    }
}

@Composable
fun Portada(juego: Juego, elegida: Boolean, modifier: Modifier, conTitulo: Boolean = LocalAjustes.current.titulosVisibles, alTocar: () -> Unit) {
    val a = LocalAjustes.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f, false), Alignment.Center) {
            Box(Modifier.aspectRatio(Caratulas.proporcion(a, juego.consola), matchHeightConstraintsFirst = true).marco(elegida).toque(juego.titulo, elegida, alTocar = alTocar)) {
                val apagado = if (juego.remoto != null && !elegida) .5f else 1f
                when (a.imagenJuegos) {
                    // El logo va sobre una placa lisa; si no hay, el título escrito.
                    Arte.LOGO -> ImagenJuego(juego, Arte.LOGO, Modifier.fillMaxSize().redondo(7).background(LocalColores.current.s1).padding(10.dp).alpha(apagado), contentScale = ContentScale.Fit) {
                        Texto(juego.titulo, 15f, Modifier.align(Alignment.Center), peso = 700, alto = 1.1f, lineas = 3, alinear = TextAlign.Center)
                    }
                    else -> ImagenJuego(juego, a.imagenJuegos, Modifier.fillMaxSize().redondo(7).alpha(apagado)) { PortadaEscrita(juego, corto(juego)) }
                }
                if (juego.remoto != null) Bajar(Modifier.align(Alignment.BottomEnd).padding(6.dp))
                LocalAbierto.current?.takeIf { it.first == juego.id }?.let { (_, pausado) -> BoxWithConstraints(Modifier.fillMaxSize()) { SelloAbierto(pausado, maxWidth > 78.dp * (LocalEstilo.current.letra.coerceAtLeast(100) / 100f), Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp)) } }
            }
        }
        if (conTitulo) Texto(juego.titulo, 15f, Modifier.padding(horizontal = 6.dp), if (elegida) LocalColores.current.fg else LocalColores.current.mu, peso = 600, alto = 1.25f, lineas = 1, alinear = TextAlign.Center)
    }
}

/** El juego que sigue abierto y si está en pausa, para marcar su carátula. Nulo donde no se marca. */
internal val LocalAbierto = androidx.compose.runtime.compositionLocalOf<Pair<String, Boolean>?> { null }

/** Marca del juego que sigue abierto. Con palabra si cabe, para que no dependa solo del color. */
@Composable
private fun SelloAbierto(pausado: Boolean, conTexto: Boolean, modifier: Modifier = Modifier) {
    val c = LocalColores.current
    Row(modifier.background(c.bg.copy(alpha = .9f), CircleShape).padding(horizontal = if (conTexto) 7.dp else 6.dp, vertical = if (conTexto) 4.dp else 6.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        if (pausado) Signo(Icono.PAUSA, 9.dp, c.espera) else Box(Modifier.size(8.dp).background(c.vivo, CircleShape))
        if (conTexto) Texto(if (pausado) "En pausa" else "Abierto", 13f, color = c.fg, peso = 700, alto = 1.1f, lineas = 1)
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
private fun Casilla(k: Categoria, elegida: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val c = LocalColores.current
    val como = Caratulas.modo(k.id, LocalAjustes.current)
    val suya = Consolas.porId(k.id)
    BoxWithConstraints(modifier.marco(elegida, 14).redondo(10).background(c.s1).toque(k.nombre, elegida, alTocar = alTocar)) {
        val estrecha = maxWidth < 84.dp
        // Esperando en pequeño: solo la imagen.
        if (maxHeight < 110.dp && maxWidth > maxHeight * 1.15f) return@BoxWithConstraints Box(Modifier.fillMaxSize(), Alignment.Center) {
            if (suya != null && como != ImagenConsola.NOMBRE) DibujoConsola(suya, Caratulas.arte(como), Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 6.dp))
            else Texto(k.corto, 15f, Modifier.padding(horizontal = 6.dp), peso = 700, lineas = 1, alinear = TextAlign.Center)
        }
        if (suya != null && como != ImagenConsola.JUEGOS) return@BoxWithConstraints ConsolaDibujada(k, suya, como, maxHeight > maxWidth * .9f, estrecha)
        if (maxHeight > maxWidth * .9f) Column(Modifier.fillMaxSize()) {
            // Más alta que ancha: el arte arriba y el nombre debajo, para que quepa entero.
            Mosaico(k, Modifier.weight(1f).fillMaxWidth(), if (estrecha) 12f else 14f)
            Column(Modifier.padding(horizontal = if (estrecha) 7.dp else 11.dp, vertical = if (estrecha) 6.dp else 8.dp)) {
                Texto(k.corto, if (!estrecha) 18f else if (k.corto.length > 7) 12.5f else 15f, peso = 750, alto = 1.1f, juntar = -.02f, lineas = 1)
                Texto(if (estrecha) k.juegos.size.toString() else cuantos(k.juegos.size), 15f, color = c.mu, alto = 1.2f, lineas = 1)
            }
        } else {
            ImagenJuego(k.juegos.first(), Arte.FONDO, Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(maxWidth * .72f).fundido(0f to Color.Transparent, .8f to Color.Black), k.juegos)
            Column(Modifier.fillMaxHeight().padding(start = 12.dp, top = 10.dp, bottom = 9.dp), Arrangement.SpaceBetween) {
                Texto(k.corto, if (k.corto.length > 8) 16f else 19f, peso = 750, alto = 1f, juntar = -.02f, lineas = 1)
                Texto(cuantos(k.juegos.size), 15f, color = c.mu, lineas = 1)
            }
        }
    }
}

/** La casilla de una consola con su dibujo, su foto, su logo o solo el nombre. */
@Composable
private fun BoxScope.ConsolaDibujada(k: Categoria, consola: Consola, como: ImagenConsola, alta: Boolean, estrecha: Boolean) {
    val c = LocalColores.current
    // En la pequeña, cuántos juegos hay ya se lee en la otra pantalla.
    val conCuantos = LocalGrande.current
    val n = if (estrecha) k.juegos.size.toString() else cuantos(k.juegos.size)
    @Composable fun nombre(tam: Float, centrado: Boolean = false) = Texto(k.corto, if (k.corto.length > 7) tam * .84f else tam, peso = 750, alto = 1.1f, juntar = -.02f, lineas = 1, alinear = if (centrado) TextAlign.Center else TextAlign.Start)
    when (como) {
        ImagenConsola.LOGO -> Column(Modifier.fillMaxSize().padding(horizontal = if (estrecha) 9.dp else 16.dp, vertical = 10.dp), Arrangement.spacedBy(6.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
            DibujoConsola(consola, Arte.LOGO, Modifier.weight(1f).fillMaxWidth().padding(vertical = if (alta) 8.dp else 2.dp)) { Box(Modifier.align(Alignment.Center)) { nombre(if (estrecha) 16f else 21f, true) } }
            if (conCuantos) Texto(n, 15f, color = c.mu, lineas = 1)
        }
        ImagenConsola.FOTO_LOGO -> Column(Modifier.fillMaxSize().padding(if (estrecha) 7.dp else 10.dp), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
            DibujoConsola(consola, Arte.PORTADA, Modifier.weight(1f).fillMaxWidth())
            DibujoConsola(consola, Arte.LOGO, Modifier.fillMaxWidth(.82f).height(if (estrecha) 16.dp else 26.dp)) { Box(Modifier.align(Alignment.Center)) { nombre(if (estrecha) 14f else 17f, true) } }
        }
        ImagenConsola.NOMBRE -> Column(Modifier.fillMaxSize().padding(if (estrecha) 9.dp else 14.dp), Arrangement.SpaceBetween) {
            nombre(if (estrecha) 17f else 25f)
            if (conCuantos) Texto(n, 15f, color = c.mu, lineas = 1)
        }
        else -> if (alta) Column(Modifier.fillMaxSize()) {
            DibujoConsola(consola, Caratulas.arte(como), Modifier.weight(1f).fillMaxWidth().padding(if (estrecha) 7.dp else 11.dp))
            Column(Modifier.padding(horizontal = if (estrecha) 7.dp else 11.dp, vertical = if (estrecha) 6.dp else 8.dp)) { nombre(if (estrecha) 15f else 18f); if (conCuantos) Texto(n, 15f, color = c.mu, alto = 1.2f, lineas = 1) }
        } else {
            DibujoConsola(consola, Caratulas.arte(como), Modifier.align(Alignment.CenterEnd).fillMaxHeight().aspectRatio(1.05f, matchHeightConstraintsFirst = true).padding(8.dp))
            Column(Modifier.fillMaxHeight().padding(start = 12.dp, top = 10.dp, bottom = 9.dp), Arrangement.SpaceBetween) { nombre(19f); if (conCuantos) Texto(n, 15f, color = c.mu, lineas = 1) }
        }
    }
}

/** Cuatro carátulas de una categoría, enteras. Recortar una sola para llenar la casilla la dejaría a medias. */
@Composable
private fun Mosaico(k: Categoria, modifier: Modifier, tam: Float) {
    if (k.juegos.size < 4) return ImagenJuego(k.juegos.first(), Arte.PORTADA, modifier, k.juegos) { Titulos(k, tam) }
    Column(modifier) {
        for (f in 0..1) Row(Modifier.weight(1f).fillMaxWidth()) {
            for (n in 0..1) k.juegos[f * 2 + n].let { j -> ImagenJuego(j, Arte.PORTADA, Modifier.weight(1f).fillMaxHeight()) { PortadaEscrita(j, "") } }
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
private fun Ancha(titulo: String, detalle: String, juegos: List<Juego>, elegida: Boolean, modifier: Modifier, categoria: Categoria?, alTocar: () -> Unit, superponer: Boolean = false) {
    val c = LocalColores.current
    val j = juegos.first()
    Column(modifier.toque(titulo, elegida, alTocar = alTocar)) {
        Box(Modifier.weight(1f).fillMaxWidth().marco(elegida)) {
            val como = categoria?.let { Caratulas.modo(it.id, LocalAjustes.current) } ?: ImagenConsola.JUEGOS
            val suya = categoria?.let { Consolas.porId(it.id) }?.takeIf { como != ImagenConsola.JUEGOS }
            if (suya != null) Box(Modifier.fillMaxSize().redondo(7).background(c.s1), Alignment.Center) {
                if (como == ImagenConsola.NOMBRE) Texto(categoria.corto, 26f, peso = 750, lineas = 1)
                else DibujoConsola(suya, Caratulas.arte(como), Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp)) { Texto(categoria.corto, 26f, Modifier.align(Alignment.Center), peso = 750, lineas = 1) }
            } else if (j.consola == Consolas.ANDROID) ImagenJuego(j, Arte.FONDO, Modifier.fillMaxSize().redondo(7), juegos) { PortadaEscrita(j, "") }
            else ImagenJuego(j, if (LocalAjustes.current.imagenJuegos == Arte.LOGO) Arte.LOGO else Arte.FONDO, Modifier.fillMaxSize().redondo(7).background(c.s1).alpha(if (j.remoto != null) .5f else 1f), juegos, if (LocalAjustes.current.imagenJuegos == Arte.LOGO) ContentScale.Fit else ContentScale.Crop) { Box(Modifier.fillMaxSize().background(c.s2).padding(12.dp), Alignment.CenterStart) { Texto(categoria?.corto ?: j.titulo, 20f, peso = 700, alto = 1.1f, lineas = 2) } }
            if (superponer && (LocalAjustes.current.imagenJuegos != Arte.LOGO || j.consola == Consolas.ANDROID)) {
                key(j.id) {
                    var visible by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                    if (visible) Box(Modifier.fillMaxSize().redondo(7).background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Transparent, .42f to Color.Transparent, 1f to Color.Black.copy(alpha = .64f))))
                    ImagenJuego(j, Arte.LOGO, Modifier.align(Alignment.BottomStart).fillMaxWidth(.56f).fillMaxHeight(.46f)
                        .padding(start = 10.dp, bottom = 8.dp), contentScale = ContentScale.Fit, alEstar = { visible = it })
                }
            }
        }
        Column(Modifier.padding(start = 6.dp, end = 4.dp, top = 1.dp)) {
            Texto(titulo, 15f, peso = 600, alto = 1.2f, lineas = 1)
            Texto(detalle, 15f, color = c.mu, alto = 1.2f, lineas = 1)
        }
    }
}

/** Las veces que pasa entero el nombre elegido que no cabe. Sin fin, la pantalla se redibujaría entera mientras nadie la toca. */
private const val VUELTAS = 2

@Composable
private fun Linea(titulo: String, detalle: String, juegos: List<Juego>?, elegido: Boolean, conDetalle: Boolean, modifier: Modifier, tam: Float, apagado: Boolean, categoria: Categoria?, alTocar: () -> Unit, /** Con el icono del juego y no con su carátula. */ conIcono: Boolean = LocalAjustes.current.imagenJuegos == Arte.ICONO) {
    val c = LocalColores.current
    val color = tintaFila(elegido, if (apagado) c.mu else c.fg)
    Row(
        modifier.fila(elegido).toque(titulo, elegido, alTocar = alTocar).padding(start = if (juegos != null) 6.dp else 14.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically
    ) {
        val suya = categoria?.takeIf { Caratulas.conIcono(it.id) }?.let { Consolas.porId(it.id) }
        if (suya != null) DibujoConsola(suya, Arte.ICONO, Modifier.fillMaxHeight().aspectRatio(1.1f, matchHeightConstraintsFirst = true).padding(2.dp))
        else if (categoria != null && juegos != null) Box(Modifier.fillMaxHeight().aspectRatio(1.1f, matchHeightConstraintsFirst = true), Alignment.Center) {
            // Una categoría que no es una consola lleva su señal, no la carátula de uno de sus juegos.
            Signo(when (categoria.id) { Estado.RECIENTES -> Icono.RELOJ; Estado.FAVORITOS -> Icono.ESTRELLA; Consolas.ANDROID -> Icono.ANDROID; else -> Icono.CARPETA }, 24.dp, color)
        }
        else if (juegos != null) ImagenJuego(juegos.first(), if (conIcono) Arte.ICONO else Arte.PORTADA, Modifier.fillMaxHeight().aspectRatio(if (conIcono) 1f else .75f, matchHeightConstraintsFirst = true).redondo(5), juegos) { if (juegos.first().consola == Consolas.ANDROID) PortadaEscrita(juegos.first(), "") else Box(Modifier.fillMaxSize().background(c.s2)) }
        // Con dos columnas el nombre va en dos líneas; con una, el elegido que no cabe se desliza.
        val junto = !conDetalle
        Texto(titulo, if (junto) minOf(tam, 15f) else tam, Modifier.weight(1f).let { if (elegido && !junto) it.basicMarquee(VUELTAS, initialDelayMillis = 900) else it }, color, peso = 650, alto = 1.12f, juntar = -.01f, lineas = if (junto) 2 else 1)
        if (conDetalle) Texto(detalle, 14f, color = color.copy(alpha = .75f), lineas = 1)
    }
}

@Composable
private fun Letra(k: Categoria, elegida: Boolean, enLista: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    if (enLista) return Linea(k.nombre, cuantos(k.juegos.size), null, elegida, true, modifier, 21f, false, null, alTocar)
    val color = tintaFila(elegida)
    Row(
        modifier.fila(elegida, 10).toque(k.nombre, elegida, alTocar = alTocar).padding(horizontal = 14.dp, vertical = 8.dp),
        Arrangement.spacedBy(8.dp), Alignment.Bottom
    ) {
        Texto(k.corto, if (k.corto.length > 8) 34f else 46f, Modifier.weight(1f), color, peso = 750, alto = 1f, juntar = -.04f, lineas = 1)
        Texto(k.juegos.size.toString(), 15f, Modifier.padding(bottom = 7.dp), color, alto = 1f)
    }
}

// Apps

@Composable
private fun Apps(estado: Estado, sistema: Sistema, lista: List<com.bisel.launcher.AppInstalada>, modifier: Modifier, v: Vista) {
    val zona = estado.zonas(v).de(Estado.Z_APPS) ?: return
    val sel = estado.seleccion(Estado.Z_APPS, v)
    Rejilla(zona, sel, 4.dp, modifier.fillMaxWidth()) { i, m ->
        lista.getOrNull(i)?.let { app ->
            Column(m.marco(i == sel).toque(app.nombre, i == sel) { estado.tocar(Estado.Z_APPS, i) }, Arrangement.spacedBy(6.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                IconoApp(sistema, app, Modifier.size(if (!LocalGrande.current) 52.dp else 66.dp))
                Texto(com.bisel.nucleo.Textos.tal(app.nombre), 15f, lineas = 1, alinear = TextAlign.Center)
            }
        }
    }
}

// Listas de opciones

/** Una página de opciones. Con dos pantallas, abajo va también su ruta: el título grande está en la otra. */
@Composable
private fun ColumnScope.Renglones(estado: Estado, v: Vista) {
    val sel = estado.seleccion(Estado.Z_RENGLONES, v)
    val lista = estado.renglones(v)
    // Arriba están los grupos: aquí, solo el elegido.
    if (estado.repartida && Paginas.enGrupos(v)) {
        val g = Paginas.gruposDe(lista).firstOrNull { sel in it.de until it.hasta } ?: return
        androidx.compose.runtime.key(g.nombre) {
            val suyos = remember(lista, g.de) { lista.subList(g.de, g.hasta) }
            Lista(suyos, sel - g.de, Modifier.weight(1f).fillMaxWidth(), sinNombres = true, alCambiar = { i, p -> estado.tocarValor(g.de + i, p) }) { i -> estado.tocar(Estado.Z_RENGLONES, g.de + i) }
        }
        return Explica(lista.getOrNull(sel)?.explicacion.orEmpty(), Modifier.fillMaxWidth().height(48.dp).padding(start = 4.dp))
    }
    if (estado.repartida && v is Vista.Lista && v != Estado.AJUSTES && (estado.enHoja(v) || Paginas.seccionDe(v) != null)) {
        Column(Modifier.padding(start = 4.dp, bottom = 8.dp), Arrangement.spacedBy(1.dp)) {
            Migas(estado.camino(v))
            Texto(if (estado.enHoja(v)) Paginas.nombreEnHoja(v) ?: Paginas.rotulo(estado, v).first else Paginas.rotulo(estado, v).first, 22f, peso = 700, alto = 1.2f, lineas = 1)
        }
    }
    // Un color se elige viéndolo.
    (v as? Vista.Lista)?.takeIf { it.id == "color" }?.let { Paleta(estado, it.dato) }
    if (v == Estado.VISTA_JUEGO) { PanelJuego(estado); if (estado.acompana) BotonesPantalla(estado, v) }
    if (lista.isNotEmpty()) Lista(lista, sel, Modifier.weight(1f).fillMaxWidth(), alCambiar = estado::tocarValor) { i -> estado.tocar(Estado.Z_RENGLONES, i) }
    // Arriba sigue el juego del que se trata, así que lo que hace cada opción se explica aquí.
    if (estado.repartida && estado.enHoja(v)) Explica(lista.getOrNull(sel)?.explicacion.orEmpty(), Modifier.fillMaxWidth().height(48.dp).padding(start = 4.dp))
}

// Escribir y buscar

@Composable
private fun Campo(t: String, secreto: Boolean, vacio: String) {
    val c = LocalColores.current
    // De una clave no se dice ni se dibuja ninguna letra, tampoco la última: la otra pantalla la ve cualquiera.
    Row(Modifier.fillMaxWidth().height(52.dp).then(if (secreto) Modifier.semantics { password() } else Modifier).background(c.s1, esquina(10)).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        // Se ve siempre el final, que es donde se está escribiendo: lo que no cabe se sale por la izquierda.
        if (t.isEmpty()) Texto(vacio, 20f, color = c.mu, peso = 600, lineas = 1)
        else Box(Modifier.weight(1f, false).clipToBounds(), Alignment.CenterEnd) {
            Texto(com.bisel.nucleo.Textos.tal(if (secreto) "•".repeat(t.length.coerceAtMost(80)) else com.bisel.nucleo.Tecleo.fin(t, 120)), 20f, Modifier.wrapContentWidth(Alignment.End, unbounded = true), peso = 600, lineas = 1)
        }
        if (t.isNotEmpty()) Box(Modifier.padding(start = 2.dp).width(2.dp).height(24.dp).background(c.ac))
    }
}

@Composable
private fun Teclas(estado: Estado, v: Vista) {
    val c = LocalColores.current
    val zona = estado.zonas(v).de(Estado.Z_TECLAS) ?: return
    val sel = estado.seleccion(Estado.Z_TECLAS, v)
    Rejilla(zona, sel, 4.dp, Modifier.fillMaxWidth().height(232.dp), junta = true) { i, m ->
        val t = Teclado.tecla(estado.teclado, i)
        val larga = t.length > 1
        val puesta = (t == Teclado.MAYUSCULAS && estado.teclado == 1) || (t == Teclado.SIGNOS && estado.teclado == 2)
        BoxWithConstraints(
            m.background(if (i == sel) c.se else if (t == Teclado.HECHO || puesta) c.ac else if (larga) c.s2 else c.s1, esquina(7)).toque(t, i == sel) { estado.tocar(Estado.Z_TECLAS, i) },
            Alignment.Center
        ) {
            val tam = if (!larga) 20f else if (t.length > 6 && !LocalGrande.current) 12.5f else 14f
            // El nombre de una tecla tiene que leerse entero: con la letra grande, encoge hasta caber.
            val sobra = if (larga) anchoDe(listOf(com.bisel.nucleo.Textos.de(t)), tam, 600) / (maxWidth.value - 6f) else 0f
            Texto(t, if (sobra > 1f) tam / sobra else tam, color = if (i == sel) c.so else if (t == Teclado.HECHO || puesta) c.ao else c.fg, peso = 600, lineas = 1)
        }
    }
}

@Composable
private fun ColumnScope.Escribir(estado: Estado, campo: com.bisel.launcher.navegacion.Escritura?) {
    Spacer(Modifier.weight(1f))
    Campo(campo?.texto.orEmpty(), campo?.secreto == true, "")
    Spacer(Modifier.height(12.dp))
    Teclas(estado, Vista.Escribir)
    Spacer(Modifier.height(10.dp))
}

/**
 * Con el menú entero en una pantalla: a la izquierda se escribe y a la derecha sale todo lo que coincide, por clases. El orden es el de
 * [com.bisel.launcher.navegacion.CaminoBuscar].
 */
@Composable
private fun ColumnScope.BuscarTodo(estado: Estado, sistema: Sistema) {
    val c = LocalColores.current
    val zonas = estado.zonas(Vista.Buscar)
    val juegos = zonas.de(Estado.Z_ENCONTRADOS)
    val hallados = estado.hallados
    val ultimas = estado.ultimasBusquedas
    @Composable fun Titulillo(t: String) = Texto(t, 15f, Modifier.padding(start = 2.dp), c.mu, peso = 600, lineas = 1)
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(top = 6.dp)) {
        val lado = minOf(430.dp, maxWidth * .5f)
        Row(Modifier.fillMaxSize(), Arrangement.spacedBy(32.dp)) {
            val enUltimas = estado.seleccion(Estado.Z_ULTIMAS, Vista.Buscar)
            val s = rememberScrollState()
            LaunchedEffect(enUltimas >= 0) { s.animateScrollTo(if (enUltimas >= 0) s.maxValue else 0) }
            Column(Modifier.width(lado).fillMaxHeight().verticalScroll(s, false), Arrangement.spacedBy(10.dp)) {
                Campo(estado.busqueda, false, "Juegos, consolas, apps y ajustes")
                Teclas(estado, Vista.Buscar)
                if (ultimas.isNotEmpty()) { Titulillo("Últimas búsquedas"); Ultimas(estado, ultimas, enUltimas) }
            }
            if (estado.busqueda.isBlank()) Texto("Empieza a escribir. Con las iniciales también vale: gta, mgs, ff10.", 16f, Modifier.weight(1f).padding(top = 14.dp), c.mu)
            else if (juegos == null && hallados.isEmpty()) Texto("Sin coincidencias · X borra", 16f, Modifier.weight(1f).padding(top = 14.dp), c.mu)
            else Encontrado(estado, sistema, juegos, hallados, Modifier.weight(1f).fillMaxHeight()) { Titulillo(it) }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun Encontrado(estado: Estado, sistema: Sistema, juegos: Zona?, hallados: List<Estado.Hallado>, modifier: Modifier, titulillo: @Composable (String) -> Unit) {
    val c = LocalColores.current
    val s = rememberScrollState()
    val enJuegos = estado.seleccion(Estado.Z_ENCONTRADOS, Vista.Buscar)
    val sel = estado.seleccion(Estado.Z_HALLADOS, Vista.Buscar)
    // Con otra búsqueda, o de vuelta en el teclado, se ve desde arriba.
    LaunchedEffect(estado.busqueda, sel <= 0) { if (sel <= 0) s.animateScrollTo(0) }
    Column(modifier.verticalScroll(s), Arrangement.spacedBy(8.dp)) {
        if (juegos != null) {
            titulillo("Juegos")
            Fila(juegos, enJuegos, 178.dp) { i, m -> estado.encontrados.getOrNull(i)?.let { Portada(it, i == enJuegos, m, conTitulo = false) { estado.tocar(Estado.Z_ENCONTRADOS, i) } } }
            // El nombre del elegido, o del primero, que las carátulas no siempre se leen.
            estado.encontrados.getOrNull(enJuegos.coerceAtLeast(0))?.let { j -> Texto(listOf(com.bisel.nucleo.Textos.tal(j.titulo), corto(j)).joinToString(" · "), 15f, Modifier.padding(start = 2.dp), if (enJuegos >= 0) c.fg else c.mu, peso = 600, lineas = 1) }
        }
        hallados.forEachIndexed { i, h ->
            if (i == 0 || hallados[i - 1].clase != h.clase) Box(Modifier.padding(top = if (i == 0 && juegos == null) 0.dp else 6.dp)) { titulillo(h.clase) }
            val vista = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
            LaunchedEffect(i == sel) { if (i == sel && i > 0) vista.bringIntoView() }
            Coincide(estado, sistema, h, i, i == sel, Modifier.bringIntoViewRequester(vista).height(46.dp), LocalGrande.current)
        }
    }
}

/** Una consola, una app o un ajuste que coincide. En lo estrecho, lo que tiene que leerse es el nombre. */
@Composable
private fun Coincide(estado: Estado, sistema: Sistema, h: Estado.Hallado, i: Int, elegido: Boolean, modifier: Modifier, conDetalle: Boolean) {
    val c = LocalColores.current
    val tinta = tintaFila(elegido)
    Row(modifier.fillMaxWidth().fila(elegido, 10, c.s1).toque(h.titulo, elegido) { estado.tocar(Estado.Z_HALLADOS, i) }.padding(horizontal = 14.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Box(Modifier.size(32.dp), Alignment.Center) {
            val suya = h.consola?.let { Consolas.porId(it.id) }
            if (suya != null) DibujoConsola(suya, Arte.PORTADA, Modifier.fillMaxSize())
            else if (h.app != null) IconoApp(sistema, h.app, Modifier.fillMaxSize())
            else Signo(h.icono ?: Icono.CARPETA, 20.dp, if (elegido) tinta else c.mu)
        }
        Texto(h.titulo, 16f, Modifier.weight(1f), tinta, peso = 650, lineas = 1)
        if (conDetalle) Texto(h.detalle, 14f, color = if (elegido) tinta.copy(alpha = .75f) else c.mu, lineas = 1)
    }
}

@Composable
private fun Ultimas(estado: Estado, ultimas: List<String>, sel: Int) {
    val c = LocalColores.current
    Row(Modifier.fillMaxWidth().height(40.dp), Arrangement.spacedBy(8.dp)) {
        repeat(Estado.BUSQUEDAS) { i ->
            val t = ultimas.getOrNull(i)
            if (t == null) Spacer(Modifier.weight(1f))
            else Box(Modifier.weight(1f).fillMaxHeight().fila(i == sel, 20, c.s1).toque(t, i == sel) { estado.tocar(Estado.Z_ULTIMAS, i) }.padding(horizontal = 14.dp), Alignment.Center) { Texto(com.bisel.nucleo.Textos.tal(t), 15f, color = tintaFila(i == sel), peso = 600, lineas = 1) }
        }
    }
}

/** Lo mismo cuando el arte va en la otra pantalla: el teclado, abajo, y lo que coincide, entre él y lo escrito. */
@Composable
private fun ColumnScope.BuscarApilado(estado: Estado, sistema: Sistema) {
    val c = LocalColores.current
    val juegos = estado.zonas(Vista.Buscar).de(Estado.Z_ENCONTRADOS)
    val hallados = estado.hallados
    val ultimas = estado.ultimasBusquedas
    Campo(estado.busqueda, false, "Juegos, consolas, apps y ajustes")
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp), Alignment.CenterStart) {
        val alto = maxHeight
        if (estado.busqueda.isBlank() && ultimas.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Texto("Últimas búsquedas", 15f, Modifier.padding(start = 2.dp), c.mu, peso = 600, lineas = 1)
            Ultimas(estado, ultimas, estado.seleccion(Estado.Z_ULTIMAS, Vista.Buscar))
        }
        else if (juegos == null && hallados.isEmpty()) Texto(if (estado.busqueda.isBlank()) "Empieza a escribir. Con las iniciales también vale: gta, mgs, ff10." else "Sin coincidencias · X borra", 16f, color = c.mu)
        else Row(Modifier.fillMaxSize(), Arrangement.spacedBy(14.dp)) {
            if (juegos != null) Box(Modifier.weight(1f).fillMaxHeight()) {
                val sel = estado.seleccion(Estado.Z_ENCONTRADOS, Vista.Buscar)
                Fila(juegos, sel, alto) { i, m -> estado.encontrados.getOrNull(i)?.let { Portada(it, i == sel, m, conTitulo = false) { estado.tocar(Estado.Z_ENCONTRADOS, i) } } }
            }
            if (hallados.isNotEmpty()) {
                val sel = estado.seleccion(Estado.Z_HALLADOS, Vista.Buscar)
                val s = rememberLazyListState()
                val caben = (alto / 42.dp).toInt().coerceAtLeast(2)
                val fila = (alto - 4.dp * (caben - 1)) / caben
                LaunchedEffect(estado.busqueda, sel) { s.animateScrollToItem((sel - caben + 1).coerceAtLeast(0)) }
                androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(1f).fillMaxHeight(), s, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(hallados.size) { i -> hallados.getOrNull(i)?.let { Coincide(estado, sistema, it, i, i == sel, Modifier.height(fila), juegos == null) } }
                }
            }
        }
    }
    Teclas(estado, Vista.Buscar)
    Spacer(Modifier.height(8.dp))
}

// Logros

@Composable
private fun ColumnScope.Logros(estado: Estado, v: Vista.Logros) {
    val c = LocalColores.current
    val p = estado.biblioteca.progreso[v.juego] ?: return Mensaje("Consultando logros", "RetroAchievements a veces tarda unos segundos.")
    if (p.logros.isEmpty()) return Mensaje("Sin logros", "RetroAchievements todavía no tiene logros para este juego.")
    val sel = estado.seleccion(Estado.Z_LOGROS, v)
    Rejilla(estado.zonas(v).first(), sel, 3.dp, Modifier.weight(1f).fillMaxWidth()) { i, m ->
        p.logros.getOrNull(i)?.let { l ->
            val hecho = l.conseguido > 0
            val color = tintaFila(i == sel)
            Row(m.fila(i == sel).toque(l.titulo, i == sel) { estado.tocar(Estado.Z_LOGROS, i) }.padding(horizontal = 10.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                AsyncImage(l.insignia, null, Modifier.size(46.dp).redondo(6).alpha(if (hecho) 1f else .35f))
                Column(Modifier.weight(1f)) {
                    Texto(l.titulo, 16f, color = color, peso = 650, alto = 1.2f, lineas = 1)
                    Texto(l.descripcion, 14f, color = color.copy(alpha = .75f), alto = 1.2f, lineas = 1)
                }
                Texto(if (hecho) "Conseguido" else "${l.puntos} puntos", 14f, color = if (hecho && i != sel) c.ac else color, peso = 600, lineas = 1)
            }
        }
    }
}

// Elegir imágenes

@Composable
private fun ColumnScope.Imagenes(estado: Estado, v: Vista.Imagenes) {
    val c = LocalColores.current
    val arriba = estado.seleccion(Estado.Z_ARTES, v)
    Pulsadores(Arte.entries.map { if (v.deConsola && it == Arte.PORTADA) "Imagen" else it.nombre }, arriba, Arte.entries.indexOf(v.arte), Modifier.fillMaxWidth().height(50.dp)) { estado.tocar(Estado.Z_ARTES, it) }
    Spacer(Modifier.height(8.dp))
    val lista = estado.hallazgos
    val sobreLiso = v.arte == Arte.LOGO || v.arte == Arte.ICONO || v.deConsola
    Box(Modifier.weight(1f).fillMaxWidth()) {
        if (lista.isEmpty()) Column(Modifier.fillMaxSize()) {
            if (estado.buscandoImagenes) Mensaje("Buscando", if (v.deConsola) "Pregunto a cada sitio." else "Pregunto a cada sitio por \"${estado.consulta}\".")
            else Mensaje("No hay imágenes", if (v.deConsola) "Conecta más fuentes en Ajustes, Cuentas, o pon una imagen tuya." else "Prueba con otro título, conecta más fuentes en Ajustes, Cuentas, o pon una imagen tuya.")
        }
        val zona = estado.zonas(v).de(Estado.Z_OPCIONES)
        val sel = estado.seleccion(Estado.Z_OPCIONES, v)
        if (zona != null) Rejilla(zona, sel, 5.dp, Modifier.fillMaxSize()) { i, m ->
            lista.getOrNull(i)?.let { h ->
                Column(m.marco(i == sel).toque(h.titulo.ifEmpty { v.arte.nombre } + ", " + h.fuente, i == sel) { estado.tocar(Estado.Z_OPCIONES, i) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    AsyncImage(h.miniatura ?: h.url, null, Modifier.weight(1f).fillMaxWidth().redondo(6).background(if (sobreLiso) c.s2 else c.s1).padding(if (sobreLiso) 6.dp else 0.dp), contentScale = if (v.arte == Arte.FONDO && !v.deConsola) ContentScale.Crop else ContentScale.Fit)
                    Texto(h.fuente, 14f, color = if (i == sel) c.fg else c.mu, lineas = 1)
                }
            }
        }
    }
    val pie = estado.seleccion(Estado.Z_PIE, v)
    Pulsadores(listOf(if (v.deConsola || v.id.startsWith("android:equipo")) "Otra búsqueda" else "Otro título", "Elegir archivo", "Dejar vacía", "Automática"), pie, -1, Modifier.fillMaxWidth().height(54.dp).padding(top = 4.dp)) { estado.tocar(Estado.Z_PIE, it) }
}

/** Cabecera del panel que acompaña al juego: qué se juega, desde cuándo y cómo va la consola. */
@Composable
private fun PanelJuego(estado: Estado) {
    val c = LocalColores.current
    val s = estado.sesion ?: return
    // Con la consola dormida u otra app encima no hay a quién enseñarle los datos.
    LifecycleStartEffect(s.paquete) { estado.medidor.mirar("panel", s.paquete); onStopOrDispose { estado.medidor.dejar("panel") } }
    val m = estado.medidor
    // Se lee aquí para que la cabecera se redibuje con cada medida.
    val medidas = m.medidas
    val minutos = ((System.currentTimeMillis() - s.inicio) / 60_000).toInt()
    Column(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 10.dp), Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp), Alignment.Bottom) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
                Texto("Desde las " + java.time.Instant.ofEpochMilli(s.inicio).atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("H:mm")) + (if (minutos > 0) ", " + duracion(minutos) else ""), 14f, color = c.mu, peso = 600, lineas = 1)
                Titular(s.juego.titulo, if (s.juego.titulo.length > 24) 26f else 32f, lineas = 2)
            }
            if (medidas.fps != null) Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Texto(medidas.fps.toString(), 54f, peso = 750, alto = 1f, juntar = -.04f, lineas = 1)
                Texto("FPS", 14f, Modifier.padding(bottom = 7.dp), c.mu, peso = 700)
            }
        }
        // Los que se hayan elegido en Ajustes y, si son pocos, los que más se miran. En dos filas caben ocho.
        val elegidos = Dato.entries.filter { it in estado.ajustes.encimaDatos && it != Dato.FPS && it != Dato.HORA && it != Dato.SESION }
        // La última es siempre el tiempo de batería, debajo de su tanto por ciento.
        val fichas = (elegidos + listOf(Dato.GRADOS, Dato.CPU, Dato.GPU, Dato.VATIOS, Dato.MEMORIA, Dato.BATERIA)).distinct().filter { it != Dato.RESTA && m.texto(it) != null }.take(if (elegidos.size > 4) 7 else 3) + Dato.RESTA
        if (estado.ajustes.encimaGrafica && m.trazo.size > 1) TrazoFotogramas(m.trazo, Modifier.fillMaxWidth().height(34.dp))
        fichas.chunked(4).forEach { fila -> Row(Modifier.fillMaxWidth().height(if (fichas.size > 4) 60.dp else 72.dp), Arrangement.spacedBy(8.dp)) {
            fila.forEach { d ->
                Column(Modifier.weight(1f).fillMaxHeight().background(c.s1, esquina(10)).padding(horizontal = 11.dp, vertical = 8.dp), Arrangement.SpaceBetween) {
                    val (nombre, valor) = if (d == Dato.RESTA) m.autonomia() else breve(d) to (m.conUnidad(d) ?: "")
                    Texto(nombre, 14f, color = c.mu, peso = 600, lineas = 1)
                    Texto(valor, if (valor.length > 9) 16f else 18f, peso = 700, alto = 1.1f, lineas = 1)
                    val parte = m.parte(d)
                    Box(Modifier.fillMaxWidth().height(3.dp).background(if (parte != null) c.ln else Color.Transparent, CircleShape)) { if (parte != null) Box(Modifier.fillMaxWidth(parte).fillMaxHeight().background(c.ac, CircleShape)) }
                }
            }
            repeat(4 - fila.size) { Spacer(Modifier.weight(1f)) }
        } }
    }
}

/** Atenuar o apagar la pantalla que acompaña al juego. */
@Composable
private fun BotonesPantalla(estado: Estado, v: Vista) {
    val c = LocalColores.current
    val sel = estado.seleccion(Estado.Z_PIE, v)
    val botones = estado.botonesPantalla
    BoxWithConstraints(Modifier.fillMaxWidth().height(64.dp).padding(bottom = 8.dp)) {
        // Con la letra y la interfaz al máximo no caben los tres nombres: quedan los dibujos, y el nombre del elegido se lee abajo.
        val caben = maxWidth / botones.size > 59.dp + (botones.maxOf { com.bisel.nucleo.Textos.de(it.second).length } * 9.2f * LocalDensity.current.fontScale).dp
        Row(Modifier.fillMaxSize(), Arrangement.spacedBy(8.dp)) {
            botones.forEachIndexed { i, (icono, texto) ->
                val puesto = i == 0 && estado.luz == Estado.Luz.ATENUADA
                Row(
                    Modifier.weight(1f).fillMaxHeight().marco(i == sel, 10, true).redondo(10).background(c.s1).then(if (puesto) Modifier.background(acentuada()) else Modifier)
                        .toque(texto, puesto, if (i == sel) LocalVerbo.current else null) { estado.tocar(Estado.Z_PIE, i) }.padding(horizontal = 12.dp),
                    Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically
                ) {
                    Signo(icono, if (caben) 19.dp else 24.dp, c.fg)
                    if (caben) Texto(texto, 16f, Modifier.weight(1f, false), c.fg, peso = 600, lineas = 1)
                }
            }
        }
    }
}

/** El nombre de cada dato cuando solo hay sitio para una palabra o dos. */
private fun breve(d: Dato) = when (d) {
    Dato.BAJO -> "Mínimo 1 %"; Dato.MILIS -> "Fotograma"; Dato.CPU -> "CPU"; Dato.RELOJ -> "CPU, reloj"; Dato.GRADOS -> "CPU, grados"; Dato.GPU -> "GPU"; Dato.RELOJ_GPU -> "GPU, reloj"; Dato.GRADOS_GPU -> "GPU, grados"
    Dato.MEMORIA -> "Memoria"; Dato.MEMORIA_JUEGO -> "Del juego"; Dato.GASTO -> "Batería"; Dato.RESTA -> "Queda"; Dato.GRADOS_BATERIA -> "Bat., grados"; Dato.DESCARGA -> "Descarga"; else -> d.nombre
}

/** Lo que ha tardado cada fotograma. La raya fina marca 60 por segundo. */
@Composable
private fun TrazoFotogramas(trazo: List<Float>, modifier: Modifier) {
    val c = LocalColores.current
    Canvas(modifier) {
        val techo = maxOf(40f, trazo.max())
        fun y(ms: Float) = size.height * (1f - (ms / techo).coerceIn(0f, 1f))
        drawLine(c.ln, Offset(0f, y(16.7f)), Offset(size.width, y(16.7f)), 1.dp.toPx())
        for (i in 1 until trazo.size) drawLine(c.ac, Offset(size.width * (i - 1) / (trazo.size - 1), y(trazo[i - 1])), Offset(size.width * i / (trazo.size - 1), y(trazo[i])), 1.8.dp.toPx())
    }
}

/** Muestra del color que se está mezclando y barra de tonos con el suyo señalado. */
@Composable
fun Paleta(estado: Estado, cual: String) {
    val c = LocalColores.current
    val (h, s, b) = estado.mezclaDe(cual)
    val elegido = if (cual == "acento") c.ac else c.se
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp).height(74.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Box(Modifier.fillMaxHeight().width(150.dp).background(elegido, esquina(12)), Alignment.Center) { Texto("Aa", 28f, color = if (cual == "acento") c.ao else c.so, peso = 700) }
        Canvas(Modifier.weight(1f).height(40.dp)) {
            val n = 72
            for (i in 0 until n) drawRect(Color(0xFF000000 or Rgb.deHsv(i * 360 / n, s.coerceAtLeast(12), b.coerceAtLeast(35)).toLong()), Offset(size.width * i / n, size.height * .25f), Size(size.width / n + 1f, size.height * .5f))
            val x = size.width * (h / 360f + .5f / n)
            drawRoundRect(c.fg, Offset(x - 4.dp.toPx(), 0f), Size(8.dp.toPx(), size.height), CornerRadius(4.dp.toPx()))
            drawRoundRect(elegido, Offset(x - 2.dp.toPx(), 2.dp.toPx()), Size(4.dp.toPx(), size.height - 4.dp.toPx()), CornerRadius(2.dp.toPx()))
        }
    }
}

// Ficha

/** Una fila de botones iguales. Si con la letra elegida no caben enteros, la fila corre y el que lleva el mando queda siempre a la vista. */
@Composable
private fun Pulsadores(textos: List<String>, elegido: Int, puesto: Int, modifier: Modifier, alTocar: (Int) -> Unit) = BoxWithConstraints(modifier) {
    val a = LocalEstilo.current
    // El margen de dentro, el del marco y el aire de los lados.
    val anchos = textos.map { (anchoDe(listOf(com.bisel.nucleo.Textos.de(it)), 15f, 700) + 24 + (3 + a.grosor) * 2 + 2).dp }
    val caben = anchos.all { it <= maxWidth / textos.size }
    val s = rememberScrollState()
    val donde = if (elegido >= 0) elegido else puesto
    val d = LocalDensity.current
    LaunchedEffect(donde, caben, anchos) {
        if (caben || donde < 0) return@LaunchedEffect
        val (de, hasta, hueco) = with(d) { Triple(anchos.take(donde).sumOf { it.toPx().toDouble() }.toFloat(), anchos.take(donde + 1).sumOf { it.toPx().toDouble() }.toFloat(), maxWidth.toPx()) }
        deslizar(a.recorre, { (if (de < s.value) de else if (hasta > s.value + hueco) hasta - hueco else s.value.toFloat()) - s.value }) { s.scrollBy(it) }
    }
    Row(if (caben) Modifier.fillMaxSize() else Modifier.fillMaxHeight().fundido(0f to if (s.canScrollBackward) Color.Transparent else Color.Black, .05f to Color.Black, .95f to Color.Black, 1f to if (s.canScrollForward) Color.Transparent else Color.Black).horizontalScroll(s)) {
        textos.forEachIndexed { i, t -> Pulsador(t, i == elegido, i == puesto, if (caben) Modifier.weight(1f) else Modifier.width(anchos[i])) { alTocar(i) } }
    }
}

/** [puesto]: es el que se está viendo. Lleva el acento y una raya debajo; el color del foco queda solo para el mando. */
@Composable
private fun Pulsador(texto: String, elegido: Boolean, puesto: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val c = LocalColores.current
    Box(modifier.fillMaxHeight().marco(elegido, 14, true).redondo(10).background(c.s1).then(if (puesto) Modifier.background(acentuada()).drawBehind { drawRect(c.ac, Offset(0f, size.height - 3.dp.toPx()), Size(size.width, 3.dp.toPx())) } else Modifier)
        .toque(texto, puesto, if (elegido) LocalVerbo.current else null, alTocar), Alignment.Center) {
        Texto(texto, 15f, Modifier.padding(horizontal = 12.dp), c.fg, peso = if (puesto) 700 else 600, lineas = 1)
    }
}

/** Si el detalle del botón principal cabe entero a su lado. Cortado no dice nada: entonces se escribe con los datos del juego. */
@Composable
fun cabeDetalle(a: Estado.AccionFicha): Boolean = anchoDe(listOf(com.bisel.nucleo.Textos.de(a.texto)), 19f, 750) + anchoDe(listOf(com.bisel.nucleo.Textos.de(a.detalle)), 15f, 600) <= 250 - 32 - 19 - 20 - (3 + LocalEstilo.current.grosor) * 2 - 2

/** Botones de la ficha. El primero lleva el color y dice lo que va a pasar. */
@Composable
fun BotonFicha(a: Estado.AccionFicha, elegido: Boolean, principal: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val c = LocalColores.current
    CajaMedida(modifier.fillMaxHeight().then(if (principal) Modifier else Modifier.impulso(a.activa)).marco(elegido, if (principal) 16 else 14, true).then(if (principal) Modifier.lugar(true) else Modifier).redondo(if (principal) 12 else 10).background(if (principal || a.activa) c.ac else c.s2).toque(a.texto, a.activa, alTocar = alTocar), Alignment.CenterStart) { ancho ->
        val color = if (principal || a.activa) c.ao else c.fg
        if (a.avance != null) Box(Modifier.fillMaxWidth(a.avance.coerceIn(0f, 1f)).fillMaxHeight().background(c.ao.copy(alpha = .28f)))
        if (principal) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            if (a.avance == null) Signo(if (a.texto == "Jugar" || a.texto == "Seguir") Icono.JUGAR else Icono.DESCARGA, 19.dp, color)
            Texto(a.texto, 19f * encoge(listOf(a.texto), 19f, 750, ancho - 34f - (if (a.avance == null) 29f else 0f)), color = color, peso = 750, lineas = 1)
            if (LocalGrande.current && cabeDetalle(a)) Texto(a.detalle, 15f, Modifier.weight(1f), color.copy(alpha = .82f), peso = 600, lineas = 1, alinear = TextAlign.End)
        } else Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Texto(a.texto, 16f * encoge(listOf(a.texto), 16f, 650, ancho - 14f), color = color, peso = 650, alto = 1.2f, lineas = 1)
            if (a.detalle.isNotEmpty()) Texto(a.detalle, 14f, color = color.copy(alpha = .75f), alto = 1.2f, lineas = 1)
        }
    }
}

/** Cuántos logros se llevan. Se abre como un botón. */
@Composable
fun BotonLogros(estado: Estado, v: Vista.Ficha, modifier: Modifier = Modifier) {
    val c = LocalColores.current
    val (van, hay) = estado.juegoDe(v)?.let(estado::premio) ?: return
    val esta = estado.seleccion(Estado.Z_PREMIO, v) == 0
    Column(modifier.fillMaxWidth().height(62.dp).marco(esta, 14, true).redondo(10).background(c.s1).toque(leido("Logros", "$van de $hay"), esta) { estado.tocar(Estado.Z_PREMIO, 0) }.padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Signo(Icono.TROFEO, 18.dp, c.ac)
            Texto("Logros", 16f, Modifier.weight(1f), peso = 650, alto = 1.2f, lineas = 1)
            Texto("$van de $hay", 15f, color = c.mu, peso = 600, alto = 1.2f, lineas = 1)
        }
        Box(Modifier.fillMaxWidth().height(4.dp).background(c.ln, esquina(2))) { if (van > 0) Box(Modifier.fillMaxWidth(van.toFloat() / hay).fillMaxHeight().background(c.ac, esquina(2))) }
    }
}

/** La ficha con dos pantallas: arriba, qué juego es y jugar; aquí, a la vez, todo lo demás. Jugando a otro arriba, también jugar. */
@Composable
private fun ColumnScope.Ficha(estado: Estado, v: Vista.Ficha) {
    val c = LocalColores.current
    val juego = estado.juegoDe(v) ?: return
    if (estado.sesion != null) {
        val primera = estado.botonesDe(Estado.Z_ACCIONES, juego).first()
        Row(Modifier.fillMaxWidth().height(60.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            BotonFicha(primera, estado.enJugar(v), true, Modifier.llega(0, 6, 18.dp).widthIn(min = 168.dp, max = 300.dp)) { estado.tocar(Estado.Z_ACCIONES, 0) }
            Column(Modifier.weight(1f).llega(1, 6, 18.dp), Arrangement.spacedBy(1.dp)) {
                Texto(primera.detalle.ifEmpty { Consolas.porId(juego.consola)?.nombre ?: "" }, 17f, peso = 650, alto = 1.2f, lineas = 1)
                Texto(juego.remoto?.let { estado.descargas.de(it)?.fallo } ?: if (primera.detalle.isEmpty()) "" else Consolas.porId(juego.consola)?.nombre ?: "", 15f, color = c.mu, alto = 1.25f, lineas = 2)
            }
        }
    }
    Column(Modifier.weight(1f).fillMaxWidth().padding(start = 6.dp, top = 8.dp, end = 6.dp, bottom = 10.dp), Arrangement.spacedBy(14.dp)) {
        val texto = if (com.bisel.launcher.DatoFicha.DESCRIPCION in estado.ajustes.datosFicha) estado.datos(juego)?.resumen.orEmpty() else ""
        if (texto.isNotEmpty()) Texto(texto.replace("\n\n", " "), 17f, Modifier.weight(1f, false).llega(1, 6, 18.dp), c.fg.copy(alpha = .92f), alto = 1.4f, lineas = estado.ajustes.lineasResumen + 1)
        estado.ajustes.notas[juego.id]?.let { Texto("Nota: $it", 16f, Modifier.llega(2, 6, 18.dp), c.fg.copy(alpha = .9f), 600, alto = 1.35f, lineas = 2) }
        DatosFicha(estado, juego, Modifier.llega(2, 6, 18.dp).fillMaxWidth(), if (estado.sesion == null) yaDichos(estado, juego) else emptySet())
    }
    if (estado.premio(juego) != null) BotonLogros(estado, v, Modifier.llega(3, 6, 18.dp).padding(bottom = 4.dp))
    val mas = estado.zonas(v).de(Estado.Z_MAS)
    val botones = estado.botonesDe(Estado.Z_MAS, juego)
    if (mas != null) Rejilla(mas, estado.seleccion(Estado.Z_MAS, v), 2.dp, Modifier.llega(4, 6, 18.dp).fillMaxWidth().height(54.dp * mas.filas), junta = true) { i, m ->
        botones.getOrNull(i)?.let { a -> BotonFicha(a, i == estado.seleccion(Estado.Z_MAS, v), false, m) { estado.tocar(Estado.Z_MAS, i) } }
    }
    val sel = estado.seleccion(Estado.Z_VALORES, v)
    val valores = estado.valoresFicha(juego)
    if (valores.isNotEmpty()) Column(Modifier.llega(5, 6, 18.dp).padding(horizontal = 6.dp).padding(top = 8.dp, bottom = 4.dp).fillMaxWidth().background(c.s1, esquina(12))) {
        valores.forEachIndexed { i, x ->
            val esta = i == sel
            val t = tintaFila(esta)
            Row(Modifier.fillMaxWidth().height(50.dp).fila(esta, 12, atenua = false).toque(leido(x.nombre, x.valor), esta) { estado.tocar(Estado.Z_VALORES, i) }.padding(start = 16.dp, end = 12.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                Texto(x.nombre, 16f, color = t, peso = 600, lineas = 1)
                Texto(x.nota, 14f, Modifier.weight(1f), t.copy(alpha = .62f), lineas = 1)
                Texto("‹", 19f, color = t.copy(alpha = .7f), peso = 600, lineas = 1)
                Texto(x.valor, 16f, Modifier.widthIn(max = 230.dp), t, peso = 650, lineas = 1)
                Texto("›", 19f, color = t.copy(alpha = .7f), peso = 600, lineas = 1)
            }
        }
    }
}
