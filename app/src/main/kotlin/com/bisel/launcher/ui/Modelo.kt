package com.bisel.launcher.ui

import android.content.Context
import android.opengl.Matrix
import android.util.Log
import android.view.TextureView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.bisel.launcher.Caratulas
import com.bisel.nucleo.Arte
import com.bisel.nucleo.Consola
import com.google.android.filament.Engine
import com.google.android.filament.IndirectLight
import com.google.android.filament.Texture
import com.google.android.filament.android.UiHelper
import com.google.android.filament.utils.ModelViewer
import com.google.android.filament.utils.Utils
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Mientras se prepara un modelo, y sus primeros segundos en pantalla, queda apuntado aquí junto a las veces que ha fallado seguidas. */
private fun seguro(c: Context) = File(c.filesDir, "modelo-en-marcha")

/** La consola en grande: su modelo 3D girando, si lo tiene, y si no su foto. */
@Composable
fun ConsolaGrande(consola: Consola, modifier: Modifier = Modifier, quieta: Boolean = false) {
    val c = LocalColores.current
    val modelo = Caratulas.modelo(consola.id)
    val contexto = LocalContext.current
    var lista by remember(modelo) { mutableStateOf(false) }
    val paso by animateFloatAsState(if (lista) 1f else 0f, tween(LocalEstilo.current.ritmo.hasta(400)), label = "modelo")
    Box(modifier.background(Brush.radialGradient(listOf(c.ac.copy(alpha = .20f), Color.Transparent))), Alignment.Center) {
        if (paso < 1f) DibujoConsola(consola, Arte.PORTADA, Modifier.fillMaxSize().alpha(1f - paso), foto = true)
        if (modelo != null && !quieta && !com.bisel.launcher.Arranque.seguro) {
            // Al pasar deprisa por las consolas no se carga el modelo de todas.
            var toca by remember(modelo) { mutableStateOf(false) }
            // Si la última vez la gráfica no pudo con este modelo, no se vuelve a intentar: Bisel es la pantalla de inicio.
            LaunchedEffect(modelo) {
                delay(450)
                val s = seguro(contexto)
                val veces = withContext(Dispatchers.IO) { runCatching { s.readText().split('|').let { if (it[0] == modelo.path) it[1].toInt() else 0 } }.getOrDefault(0) }
                if (veces >= 2) { Log.w("Bisel", "Sin 3D: ${consola.id} ha fallado dos veces"); return@LaunchedEffect }
                withContext(Dispatchers.IO) { runCatching { s.writeText("${modelo.path}|${veces + 1}") } }
                toca = true
                delay(15_000)
                s.delete()
            }
            DisposableEffect(modelo) { onDispose { if (toca) seguro(contexto).delete() } }
            if (toca) Giratorio(modelo, Modifier.fillMaxSize().alpha(paso)) { lista = it }
        }
    }
}

/** Dibuja un modelo glTF girando despacio, con luz de estudio y fondo transparente. */
@Composable
private fun Giratorio(archivo: File, modifier: Modifier, alEstar: (Boolean) -> Unit) {
    val visor = remember(archivo) { arrayOfNulls<Visor>(1) }
    AndroidView({ contexto -> TextureView(contexto).also { v -> v.isOpaque = false; visor[0] = runCatching { Visor(contexto, v) }.onFailure { Log.e("Bisel", "Sin 3D", it) }.getOrNull() } }, modifier)
    LaunchedEffect(archivo) {
        val datos = withContext(Dispatchers.IO) { runCatching { archivo.inputStream().channel.use { k -> ByteBuffer.allocateDirect(k.size().toInt()).order(ByteOrder.nativeOrder()).also { b -> while (b.hasRemaining() && k.read(b) >= 0) Unit; b.flip() } } }.getOrNull() }
        val v = visor[0]
        if (datos == null || v == null || !v.cargar(datos)) return@LaunchedEffect alEstar(false)
        var primero = 0L
        var dicho = false
        // En las pantallas de 120 Hz, a la mitad: girando tan despacio no se distingue, y cada vuelta redibuja la pantalla entera.
        cadencia(60) { t ->
            if (primero == 0L) primero = t
            v.dibujar(t, (t - primero) / 1e9f)
            if (!dicho && v.listo) { dicho = true; Log.i("Bisel", "Modelo 3D en pantalla: ${archivo.parentFile?.parentFile?.name}"); alEstar(true) }
        }
    }
}

private class Visor(contexto: Context, private val vista: TextureView) {
    private val ayuda = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK).apply { isOpaque = false }
    private var ancho = 0
    private val motor: Engine
    private val visor: ModelViewer
    private val centro = FloatArray(16)

    init {
        preparar
        motor = Engine.create()
        visor = ModelViewer(vista, motor, ayuda, null)
        visor.cameraFocalLength = 36f
        // Opaca sobre un lienzo que ya empieza transparente: mezclarla pediría un paso más.
        visor.view.blendMode = com.google.android.filament.View.BlendMode.OPAQUE
        visor.scene.skybox = null
        visor.view.setShadowingEnabled(false)
        // Sin retoques posteriores: hay controladores que no los compilan, y Filament cierra la app. Los bordes se suavizan dibujando más grande.
        visor.view.isPostProcessingEnabled = false
        visor.renderer.clearOptions = visor.renderer.clearOptions.apply { clear = true; clearColor = floatArrayOf(0f, 0f, 0f, 0f) }
        motor.lightManager.let { l -> val i = l.getInstance(visor.light); l.setDirection(i, .45f, -1f, -.75f); l.setIntensity(i, 55_000f) }
        runCatching { iluminar(contexto) }.onFailure { Log.w("Bisel", "Sin luz de estudio", it) }
    }

    /** Los plásticos y los metales necesitan algo que reflejar. Viene calculado para no cargar a la gráfica. */
    private fun iluminar(contexto: Context) {
        val todo = java.util.zip.GZIPInputStream(contexto.assets.open("estudio.bin")).use { it.readBytes() }
        val t = Texture.Builder().width(64).height(64).levels(7).format(Texture.InternalFormat.RGBA16F).sampler(Texture.Sampler.SAMPLER_CUBEMAP).build(motor)
        var desde = 0
        for (nivel in 0..6) {
            val cara = (64 shr nivel).let { it * it * 8 }
            val b = ByteBuffer.allocateDirect(cara * 6).order(ByteOrder.nativeOrder()).put(todo, desde, cara * 6).also { it.flip() }
            t.setImage(motor, nivel, Texture.PixelBufferDescriptor(b, Texture.Format.RGBA, Texture.Type.HALF), IntArray(6) { it * cara })
            desde += cara * 6
        }
        visor.scene.indirectLight = IndirectLight.Builder().reflections(t).intensity(38_000f).build(motor)
    }

    fun cargar(datos: ByteBuffer): Boolean = runCatching {
        visor.loadModelGlb(datos)
        val caja = visor.asset?.boundingBox ?: return false
        val escala = 1f / caja.halfExtent.max().coerceAtLeast(1e-6f)
        Matrix.setIdentityM(centro, 0)
        Matrix.scaleM(centro, 0, escala, escala, escala)
        Matrix.translateM(centro, 0, -caja.center[0], -caja.center[1], -caja.center[2])
        true
    }.onFailure { Log.e("Bisel", "Modelo ilegible", it) }.getOrDefault(false)

    private var vistos = 0
    /** Las texturas llegan poco a poco: no se enseña hasta que están. */
    val listo: Boolean get() = vistos > 3 && visor.progress >= 1f

    fun dibujar(t: Long, segundos: Float) {
        val a = visor.asset ?: return
        val m = FloatArray(16); val r = FloatArray(16)
        Matrix.setIdentityM(m, 0)
        Matrix.translateM(m, 0, 0f, .12f, -3.5f)
        Matrix.rotateM(m, 0, 14f, 1f, 0f, 0f)
        // Una vuelta cada dieciocho segundos, empezando de tres cuartos.
        Matrix.rotateM(m, 0, -28f + segundos * 20f, 0f, 1f, 0f)
        Matrix.multiplyMM(r, 0, m, 0, centro, 0)
        motor.transformManager.let { it.setTransform(it.getInstance(a.root), r) }
        if (vista.width > 0 && vista.width != ancho) {
            ancho = vista.width
            val mas = (2400f / maxOf(vista.width, vista.height)).coerceIn(1f, 1.75f)
            ayuda.setDesiredSize((vista.width * mas).toInt(), (vista.height * mas).toInt())
        }
        visor.render(t)
        vistos++
    }

    private companion object { val preparar by lazy { Utils.init() } }
}
