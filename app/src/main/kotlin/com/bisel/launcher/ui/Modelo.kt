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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import com.bisel.launcher.Caratulas
import com.bisel.nucleo.Arte
import com.bisel.nucleo.Consola
import com.google.android.filament.Engine
import com.google.android.filament.IndirectLight
import com.google.android.filament.android.UiHelper
import com.google.android.filament.utils.HDRLoader
import com.google.android.filament.utils.IBLPrefilterContext
import com.google.android.filament.utils.ModelViewer
import com.google.android.filament.utils.Utils
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** La consola en grande: su modelo 3D girando, si lo tiene, y si no su foto. */
@Composable
fun ConsolaGrande(consola: Consola, modifier: Modifier = Modifier, quieta: Boolean = false) {
    val c = LocalColores.current
    val modelo = Caratulas.modelo(consola.id)
    var lista by remember(modelo) { mutableStateOf(false) }
    val paso by animateFloatAsState(if (lista) 1f else 0f, tween(400), label = "modelo")
    Box(modifier.background(Brush.radialGradient(listOf(c.ac.copy(alpha = .20f), Color.Transparent))), Alignment.Center) {
        if (paso < 1f) DibujoConsola(consola, Arte.PORTADA, Modifier.fillMaxSize().alpha(1f - paso), foto = true)
        if (modelo != null && !quieta) {
            // Al pasar deprisa por las consolas no se carga el modelo de todas.
            var toca by remember(modelo) { mutableStateOf(false) }
            LaunchedEffect(modelo) { delay(450); toca = true }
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
        while (true) withFrameNanos { t ->
            if (primero == 0L) primero = t
            v.dibujar(t, (t - primero) / 1e9f)
            if (!dicho && v.listo) { dicho = true; Log.i("Bisel", "Modelo 3D en pantalla: ${archivo.parentFile?.parentFile?.name}"); alEstar(true) }
        }
    }
}

private class Visor(contexto: Context, vista: TextureView) {
    private val motor: Engine
    private val visor: ModelViewer
    private val centro = FloatArray(16)

    init {
        preparar
        motor = Engine.create()
        visor = ModelViewer(vista, motor, UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK).apply { isOpaque = false }, null)
        visor.cameraFocalLength = 36f
        visor.view.blendMode = com.google.android.filament.View.BlendMode.TRANSLUCENT
        visor.scene.skybox = null
        visor.renderer.clearOptions = visor.renderer.clearOptions.apply { clear = true; clearColor = floatArrayOf(0f, 0f, 0f, 0f) }
        motor.lightManager.let { l -> val i = l.getInstance(visor.light); l.setDirection(i, .45f, -1f, -.75f); l.setIntensity(i, 55_000f) }
        runCatching { iluminar(contexto) }.onFailure { Log.w("Bisel", "Sin luz de estudio", it) }
    }

    /** Los plásticos y los metales necesitan algo que reflejar. */
    private fun iluminar(contexto: Context) {
        val b = contexto.assets.open("estudio.hdr").use { it.readBytes() }.let { ByteBuffer.allocateDirect(it.size).order(ByteOrder.nativeOrder()).put(it).also { x -> x.flip() } }
        val plano = HDRLoader.createTexture(motor, b) ?: return
        val filtro = IBLPrefilterContext(motor)
        val aCubo = IBLPrefilterContext.EquirectangularToCubemap(filtro)
        val cubo = aCubo.run(plano)
        val especular = IBLPrefilterContext.SpecularFilter(filtro)
        val reflejos = especular.run(cubo)
        visor.scene.indirectLight = IndirectLight.Builder().reflections(reflejos).intensity(38_000f).build(motor)
        motor.destroyTexture(plano); motor.destroyTexture(cubo)
        especular.destroy(); aCubo.destroy(); filtro.destroy()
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
        Matrix.translateM(m, 0, 0f, 0f, -4f)
        Matrix.rotateM(m, 0, 14f, 1f, 0f, 0f)
        // Una vuelta cada dieciocho segundos, empezando de tres cuartos.
        Matrix.rotateM(m, 0, -28f + segundos * 20f, 0f, 1f, 0f)
        Matrix.multiplyMM(r, 0, m, 0, centro, 0)
        motor.transformManager.let { it.setTransform(it.getInstance(a.root), r) }
        visor.render(t)
        vistos++
    }

    private companion object { val preparar by lazy { Utils.init() } }
}
