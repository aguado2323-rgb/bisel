package com.bisel.launcher.ui

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import com.bisel.launcher.Biblioteca
import com.bisel.launcher.PaseBienvenida
import com.bisel.launcher.R
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/** Cuándo se forma la B en el vídeo de Bisel. Ahí empieza su firma sonora. */
private const val LOGO = 2_950

/** Lo que la pantalla principal espera a la segunda antes de contar la animación ella sola. Recién encendida la consola, abrir la segunda puede costar más de medio segundo. */
private const val ESPERA = 1_500L

private const val TRAZA = "BiselVideo"

/** Para comprobar en la consola que las dos pantallas van a la vez: adb shell setprop log.tag.BiselVideo DEBUG */
private fun traza(texto: () -> String) { if (Log.isLoggable(TRAZA, Log.DEBUG)) Log.d(TRAZA, texto()) }

/**
 * Vídeo de bienvenida. La pantalla principal lleva el sonido; la segunda, su propia imagen. Si algo
 * falla, se pasa directamente al inicio: nunca debe dejar la consola parada.
 */
@Composable
fun Video(
    principal: Boolean, doble: Boolean, pase: PaseBienvenida, callado: Boolean,
    /** Los sonidos de la interfaz están a cero: el de Bisel no suena, el de cada cual sí. */ sinInterfaz: Boolean,
    /** Hace sonar la firma. Nula si no se ha podido cargar: entonces el vídeo conserva su sonido. */ firma: (() -> Unit)?,
    alAcabar: () -> Unit
) {
    val propio = remember { File(Biblioteca.publica, "bienvenida.mp4").takeIf { it.canRead() } }
    // El vídeo personal solo se proyecta arriba. La pantalla inferior se mantiene negra.
    if (!principal && (propio != null || !doble)) {
        Box(Modifier.fillMaxSize().background(Color.Black).toque("Saltar") { alAcabar() })
        return
    }
    val dos = remember { doble && propio == null }
    var usarDoble by remember { mutableStateOf<Boolean?>(if (principal && dos) null else dos) }
    val llega = remember { SystemClock.uptimeMillis() }
    if (usarDoble == null) {
        Box(Modifier.fillMaxSize().background(Color.Black).toque("Saltar") { alAcabar() })
        LaunchedEffect(pase) {
            // Si Android tarda en abrir la secundaria, mostrar la animación completa arriba.
            val lista = withTimeoutOrNull(ESPERA) { pase.inferiorLista.await() } != null
            traza { "dos=$lista espera=${SystemClock.uptimeMillis() - llega}" }
            usarDoble = lista
        }
        return
    }
    val caja = remember { arrayOfNulls<MediaPlayer>(1) }
    // Pase lo que pase, el vídeo se acaba: a los 15 segundos o, si es propio y más largo, al terminar (un minuto como mucho).
    var limite by remember { mutableLongStateOf(15_000L) }
    LaunchedEffect(limite) { delay(limite); alAcabar() }
    // El vídeo de Bisel va en silencio y suena la firma. El de cada cual conserva su sonido, y nunca se oyen los dos.
    var conFirma by remember { mutableStateOf(false) }
    if (conFirma) LaunchedEffect(Unit) {
        while ((runCatching { caja[0]?.currentPosition }.getOrNull() ?: return@LaunchedEffect) < LOGO) delay(10)
        traza { "firma en=${caja[0]?.currentPosition}" }
        firma?.invoke()
    }
    var preparada by remember { mutableStateOf(false) }
    if (!principal && preparada) LaunchedEffect(pase) {
        pase.inferior = { runCatching { caja[0]?.start() } }
        pase.inferiorLista.complete(Unit)
    }
    // Cuándo empezó de verdad cada una: la hora de ahora menos lo que lleva visto.
    if (Log.isLoggable(TRAZA, Log.DEBUG)) LaunchedEffect(Unit) {
        while (true) { delay(500); runCatching { caja[0]?.takeIf { it.isPlaying }?.let { traza { "${if (principal) "arriba" else "abajo"} empezo=${SystemClock.uptimeMillis() - it.currentPosition} va=${it.currentPosition}" } } } }
    }
    DisposableEffect(Unit) { onDispose { if (!principal) pase.inferior = null; caja[0]?.release(); caja[0] = null } }
    Box(Modifier.fillMaxSize().background(Color.Black).toque("Saltar") { alAcabar() }) {
        AndroidView(
            factory = { contexto ->
                val lienzo = TextureView(contexto)
                lienzo.apply {
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(s: SurfaceTexture, ancho: Int, alto: Int) {
                            val recurso = when {
                                !principal -> R.raw.bienvenida_abajo
                                usarDoble == true -> R.raw.bienvenida
                                else -> R.raw.bienvenida_solo
                            }
                            val origen = propio?.let(Uri::fromFile) ?: Uri.parse("android.resource://${contexto.packageName}/$recurso")
                            runCatching {
                                caja[0] = MediaPlayer().apply {
                                    setDataSource(contexto, origen)
                                    setSurface(Surface(s))
                                    val suena = principal && propio == null && firma != null
                                    if (!principal || suena || callado || propio == null && sinInterfaz) setVolume(0f, 0f)
                                    setOnVideoSizeChangedListener { _, w, h -> if (w > 0 && h > 0) encajar(lienzo, ancho, alto, w, h) }
                                    setOnPreparedListener {
                                        if (principal) {
                                            limite = (it.duration + 2_000L).coerceIn(15_000L, 60_000L)
                                            // Las dos, preparadas de antes, en la misma vuelta: pasando el aviso se irían unos fotogramas.
                                            it.start()
                                            if (usarDoble == true) pase.inferior?.invoke()
                                            conFirma = suena
                                        } else preparada = true
                                    }
                                    setOnCompletionListener { if (principal) alAcabar() }
                                    setOnErrorListener { _, _, _ -> if (principal) alAcabar(); true }
                                    prepareAsync()
                                }
                            }.onFailure { if (principal) alAcabar() }
                        }

                        override fun onSurfaceTextureSizeChanged(s: SurfaceTexture, ancho: Int, alto: Int) = Unit
                        override fun onSurfaceTextureDestroyed(s: SurfaceTexture): Boolean = true
                        override fun onSurfaceTextureUpdated(s: SurfaceTexture) = Unit
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

/** Llena la pantalla sin deformar la imagen: recorta lo que sobre. */
private fun encajar(v: TextureView, ancho: Int, alto: Int, w: Int, h: Int) {
    val escala = maxOf(ancho.toFloat() / w, alto.toFloat() / h)
    v.setTransform(Matrix().apply { setScale(w * escala / ancho, h * escala / alto, ancho / 2f, alto / 2f) })
}
