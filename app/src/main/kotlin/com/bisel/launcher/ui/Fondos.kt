package com.bisel.launcher.ui

import android.graphics.ImageDecoder
import android.graphics.RuntimeShader
import android.graphics.SurfaceTexture
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import android.widget.ImageView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import coil.compose.AsyncImage
import com.bisel.launcher.Animado
import com.bisel.launcher.Estado
import com.bisel.launcher.Fondo
import com.bisel.launcher.Lugar
import com.bisel.nucleo.Qr
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Hay algo detrás de la interfaz: las piezas no deben pintar su propio fondo opaco. */
fun hayFondo(estado: Estado, arriba: Boolean): Boolean = estado.ajustes.para(arriba || !estado.doble).let { a ->
    a.fondo != Fondo.LISO && !com.bisel.launcher.Arranque.seguro && (!estado.doble || a.fondo == Fondo.VELADO || a.fondoPequena != null || a.fondoLugar == Lugar.TODAS || (a.fondoLugar == Lugar.ARRIBA) == arriba)
}

/**
 * Fondo de pantalla. [quieto] es para la muestra de Ajustes, que no reproduce vídeo. El arte difuminado no
 * se dibuja aquí porque depende de lo que se esté viendo.
 */
@Composable
fun FondoPantalla(estado: Estado, arriba: Boolean, quieto: Boolean = false) {
    val a = LocalAjustes.current
    val c = LocalColores.current
    if (a.fondo == Fondo.LISO || a.fondo == Fondo.VELADO || !hayFondo(estado, arriba)) return
    Box(Modifier.fillMaxSize()) {
        when (a.fondo) {
            Fondo.IMAGEN -> (if (arriba) a.fondoArriba else a.fondoAbajo.ifEmpty { a.fondoArriba }).takeIf { it.isNotEmpty() }?.let { ruta ->
                val m = if (a.fondoDesenfoque > 0) Modifier.fillMaxSize().blur(a.fondoDesenfoque.dp) else Modifier.fillMaxSize()
                key(ruta) { FondoArchivo(ruta, m, quieto || estado.sesion != null) }
            }
            Fondo.LAMINA -> AsyncImage(a.lamina.archivo(LocalGrande.current), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Fondo.ANIMADO -> FondoDibujado(a.fondoAnimado, estado.sesion == null && !estado.sistema.ahorro())
            else -> Unit
        }
        if (a.fondoVelo > 0) Box(Modifier.fillMaxSize().background(c.bg.copy(alpha = a.fondoVelo / 100f)))
    }
}

@Composable
private fun FondoArchivo(ruta: String, modifier: Modifier, parado: Boolean) {
    val ext = ruta.substringBefore('?').substringAfterLast('.').lowercase()
    when {
        ext in Estado.VIDEOS -> if (parado) Box(modifier.background(LocalColores.current.s1)) else VideoEnBucle(ruta, modifier)
        (ext == "gif" || ext == "webp") && ruta.startsWith("/") -> ImagenAnimada(File(ruta), modifier, parada = parado)
        else -> AsyncImage(if (ruta.startsWith("/")) File(ruta) else ruta, null, modifier, contentScale = ContentScale.Crop)
    }
}

/** GIF y WebP: Android los anima solo. Si es una imagen quieta, se ve igual. */
@Composable
fun ImagenAnimada(f: File, modifier: Modifier, tope: Int = 1920, parada: Boolean = false) {
    val dibujo by produceState<Drawable?>(null, f) {
        value = withContext(Dispatchers.IO) {
            runCatching { ImageDecoder.decodeDrawable(ImageDecoder.createSource(f)) { d, info, _ -> val lado = maxOf(info.size.width, info.size.height); if (lado > tope) d.setTargetSampleSize((lado + tope - 1) / tope) } }.getOrNull()
        }
    }
    val d = dibujo ?: return
    DisposableEffect(d, parada) { if (!parada) (d as? AnimatedImageDrawable)?.start(); onDispose { (d as? AnimatedImageDrawable)?.stop() } }
    AndroidView({ ImageView(it).apply { scaleType = ImageView.ScaleType.CENTER_CROP } }, modifier, update = { it.setImageDrawable(d) })
}

/** Vídeo sin sonido y en bucle. Se para cuando Bisel no está a la vista. */
@Composable
private fun VideoEnBucle(ruta: String, modifier: Modifier) {
    val caja = remember { arrayOfNulls<MediaPlayer>(1) }
    val vida = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(vida) {
        val o = LifecycleEventObserver { _, e -> runCatching { if (e == Lifecycle.Event.ON_RESUME) caja[0]?.start() else if (e == Lifecycle.Event.ON_PAUSE) caja[0]?.pause() } }
        vida.addObserver(o)
        onDispose { vida.removeObserver(o); caja[0]?.release(); caja[0] = null }
    }
    AndroidView({ contexto ->
        val lienzo = TextureView(contexto)
        lienzo.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(s: SurfaceTexture, ancho: Int, alto: Int) {
                runCatching {
                    caja[0]?.release()
                    caja[0] = MediaPlayer().apply {
                        setDataSource(ruta)
                        setSurface(Surface(s))
                        setVolume(0f, 0f)
                        isLooping = true
                        setOnVideoSizeChangedListener { _, w, h -> if (w > 0 && h > 0) llenar(lienzo, ancho, alto, w, h) }
                        setOnPreparedListener { it.start() }
                        setOnErrorListener { _, _, _ -> true }
                        prepareAsync()
                    }
                }
            }
            override fun onSurfaceTextureSizeChanged(s: SurfaceTexture, ancho: Int, alto: Int) = Unit
            override fun onSurfaceTextureDestroyed(s: SurfaceTexture): Boolean { caja[0]?.release(); caja[0] = null; return true }
            override fun onSurfaceTextureUpdated(s: SurfaceTexture) = Unit
        }
        lienzo
    }, modifier)
}

/** Recorta lo que sobra para que el vídeo cubra toda la pantalla sin deformarse. */
private fun llenar(v: TextureView, ancho: Int, alto: Int, w: Int, h: Int) {
    val escala = maxOf(ancho.toFloat() / w, alto.toFloat() / h)
    v.setTransform(android.graphics.Matrix().apply { setScale(w * escala / ancho, h * escala / alto, ancho / 2f, alto / 2f) })
}

private const val COMUN = """
uniform float2 tam; uniform float t; uniform float claro;
layout(color) uniform half4 fondo; layout(color) uniform half4 tinta;
float azar(float2 p) { return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453); }
float ruido(float2 p) { float2 i = floor(p); float2 f = fract(p); f = f * f * (3.0 - 2.0 * f);
  return mix(mix(azar(i), azar(i + float2(1, 0)), f.x), mix(azar(i + float2(0, 1)), azar(i + float2(1, 1)), f.x), f.y); }
float nube(float2 p) { float s = 0.0; float a = 0.5; for (int i = 0; i < 4; i++) { s += a * ruido(p); p = p * 2.03 + 17.0; a *= 0.5; } return s; }
half4 mezcla(float k) { return half4(mix(fondo.rgb, tinta.rgb, half(clamp(k, 0.0, 1.0) * mix(0.62, 0.34, claro))), 1.0); }
"""

/** Cada animación devuelve cuánto color de acento hay en cada punto. */
private fun fuente(a: Animado) = COMUN + when (a) {
    Animado.ONDAS -> """
half4 main(float2 xy) { float2 p = xy / tam.y; float k = 0.0;
  for (int i = 0; i < 5; i++) { float n = float(i);
    float y = 0.52 + n * 0.085 + 0.055 * sin(p.x * (1.7 + n * 0.35) + t * (0.22 + n * 0.05) + n * 1.9) + 0.03 * sin(p.x * 4.1 - t * 0.31 + n);
    float d = p.y - y; k += smoothstep(0.0, 0.003, d) * exp(-d * 7.0) * 0.3; }
  return mezcla(k); }"""
    Animado.AURORA -> """
half4 main(float2 xy) { float2 p = xy / tam.y; float k = 0.0;
  for (int i = 0; i < 3; i++) { float n = float(i);
    float x = p.x * 0.8 + n * 0.7; float c = 0.26 + 0.16 * nube(float2(x * 1.3 + t * 0.05, n * 5.0 + t * 0.03));
    float d = p.y - c; float rayos = 0.55 + 0.45 * nube(float2(p.x * 7.0 + t * 0.12 + n * 9.0, t * 0.1));
    k += (d > 0.0 ? exp(-d * 4.2) : exp(d * 26.0)) * rayos * 0.42; }
  return mezcla(k * 0.95); }"""
    Animado.NIEBLA -> """
half4 main(float2 xy) { float2 p = xy / tam.y * 1.5; float2 q = float2(nube(p + t * 0.035), nube(p + 5.2 - t * 0.028));
  float k = nube(p + 1.9 * q + t * 0.02); return mezcla(smoothstep(0.38, 0.86, k)); }"""
    // Una luz por casilla de una cuadrícula que sube: cada punto solo mira la suya, en vez de recorrerlas todas.
    Animado.LUCES -> """
float luces(float2 p, float capa) { float2 q = p * (2.6 + capa * 1.1) + float2(capa * 7.3, t * (0.035 + capa * 0.02)); float2 i = floor(q); float2 f = fract(q) - 0.5;
  float a = azar(i + capa * 13.0); float b = azar(i + 41.0 + capa); float r = 0.1 + 0.2 * a;
  float d = length(f - (float2(b, azar(i + 77.0)) - 0.5) * (0.9 - 2.0 * r));
  return (smoothstep(r, r * 0.84, d) * 0.2 + smoothstep(0.03, 0.0, abs(d - r * 0.92)) * 0.12) * (0.45 + 0.55 * sin(t * 0.4 + b * 40.0)) * step(0.35, a + b * 0.5); }
half4 main(float2 xy) { float2 p = xy / tam.y; return mezcla(max(luces(p, 0.0), 0.0) + max(luces(p, 1.0), 0.0)); }"""
    Animado.TRAMA -> """
half4 main(float2 xy) { float2 p = xy / tam.y * 26.0; float2 i = floor(p); float2 f = fract(p) - 0.5;
  float o = 0.5 + 0.5 * sin(i.x * 0.33 + i.y * 0.21 + t * 0.7) * cos(i.y * 0.29 - t * 0.43 + i.x * 0.08);
  float r = 0.06 + 0.3 * o * o; return mezcla(smoothstep(r + 0.05, r - 0.05, length(f)) * (0.25 + 0.75 * o)); }"""
}

/** Fondo animado que se calcula en la gráfica, a media velocidad para gastar poco. */
@Composable
private fun FondoDibujado(tipo: Animado, mueve: Boolean) {
    val c = LocalColores.current
    val oscuro = LocalAjustes.current.oscuro
    val sombra = remember(tipo) { runCatching { RuntimeShader(fuente(tipo)) }.onFailure { android.util.Log.e("Bisel", "Fondo ${tipo.name}: ${it.message}") }.getOrNull() } ?: return
    val brocha = remember(sombra) { ShaderBrush(sombra) }
    var t by remember { mutableFloatStateOf(12f) }
    if (mueve) LaunchedEffect(Unit) {
        var antes = 0L
        while (true) withFrameNanos { n -> if (antes == 0L) antes = n; if (n - antes > 30_000_000L) { t += ((n - antes) / 1e9f).coerceAtMost(.1f); antes = n } }
    }
    Box(Modifier.fillMaxSize().drawBehind {
        sombra.setFloatUniform("tam", size.width, size.height)
        sombra.setFloatUniform("t", t)
        sombra.setFloatUniform("claro", if (oscuro) 0f else 1f)
        sombra.setColorUniform("fondo", android.graphics.Color.rgb(c.bg.red, c.bg.green, c.bg.blue))
        sombra.setColorUniform("tinta", android.graphics.Color.rgb(c.ac.red, c.ac.green, c.ac.blue))
        drawRect(brocha)
    })
}

/** Código para abrir una dirección con la cámara del móvil. Siempre negro sobre blanco: así lo lee cualquiera. */
@Composable
fun CodigoQr(texto: String, modifier: Modifier) {
    val q = remember(texto) { Qr.crear(texto) }
    Canvas(modifier.background(Color.White, esquina(10)).padding(14.dp)) {
        val u = size.minDimension / q.size
        q.forEachIndexed { f, fila -> fila.forEachIndexed { x, negro -> if (negro) drawRect(Color.Black, Offset(x * u, f * u), Size(u + .6f, u + .6f)) } }
    }
}
