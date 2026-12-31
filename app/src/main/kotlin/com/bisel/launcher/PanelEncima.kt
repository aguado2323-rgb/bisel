package com.bisel.launcher

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.view.Display
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.bisel.launcher.ui.Pantalla
import com.bisel.nucleo.Textos
import kotlin.math.abs
import kotlin.math.hypot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Lo que Bisel dibuja por encima del emulador en la pantalla en la que no se juega. */
enum class Sobre { NADA, /** El botón que pone el panel. */ BOTON, /** El panel del juego entero. */ PANEL }

/**
 * Hay emuladores que ocupan la segunda pantalla con un relleno. Lo hacen con una ventana que Android pone siempre por delante de las actividades:
 * para taparla, el panel tiene que ir en una de las que se dibujan encima de otras apps.
 */
class PanelEncima(private val app: BiselApp, private val estado: Estado) {
    private var puesto: Any? = null
    private var vista: View? = null
    private var vida: Vida? = null
    /** Dónde soltar el botón para quitarlo. Solo se ve mientras se arrastra. */
    private var papelera: View? = null

    fun vigilar(ambito: CoroutineScope) { ambito.launch { snapshotFlow { estado.sobre to estado.reparto.libre }.collect { (que, donde) -> poner(que, donde) } } }

    private fun poner(que: Sobre, donde: Int?) {
        if (puesto == que to donde) return
        quitar()
        puesto = que to donde
        val pantalla = donde?.takeIf { que != Sobre.NADA && app.sistema.puedeEncima() }?.let { app.getSystemService(DisplayManager::class.java).getDisplay(it) } ?: return
        val c = app.createWindowContext(pantalla, LayoutParams.TYPE_APPLICATION_OVERLAY, null)
        runCatching { if (que == Sobre.PANEL) panel(c, donde) else boton(c) }.onFailure { android.util.Log.w("Bisel", "encima del emulador", it); quitar() }
    }

    private fun quitar() {
        vista?.let { v -> runCatching { v.context.getSystemService(WindowManager::class.java).removeViewImmediate(v) } }
        vista = null
        guardarPapelera()
        vida?.acabar()
        vida = null
        puesto = null
    }

    private fun sacarPapelera(c: Context, w: WindowManager, u: Float) {
        if (papelera != null) return
        val v = TextView(c).apply {
            text = "✕"; textSize = 22f; gravity = Gravity.CENTER; setTextColor(0xFFFFFFFF.toInt())
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xCC000000.toInt()); setStroke((1.5f * u).toInt(), 0x99FFFFFF.toInt()) }
            contentDescription = Textos.de("Quitar")
        }
        w.addView(v, ventana((PAPELERA * u).toInt(), LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCHABLE).apply { title = "Quitar el botón de Bisel"; gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL; y = (MARGEN * u).toInt() })
        papelera = v
    }

    private fun guardarPapelera() { papelera?.let { v -> runCatching { v.context.getSystemService(WindowManager::class.java).removeViewImmediate(v) } }; papelera = null }

    private fun panel(c: Context, donde: Int) {
        val suya = Vida()
        val raiz = Raiz(c, app).apply { setViewTreeLifecycleOwner(suya); setViewTreeSavedStateRegistryOwner(suya); setBackgroundColor(0xFF000000.toInt()) }
        raiz.addView(ComposeView(c).apply { setContent { Pantalla(estado, app.sistema, principal = donde == Display.DEFAULT_DISPLAY, pantalla = donde) } }, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        vida = suya
        vista = raiz
        c.getSystemService(WindowManager::class.java).addView(raiz, ventana(LayoutParams.MATCH_PARENT, 0).apply { title = "Panel de Bisel" })
        raiz.requestFocus()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun boton(c: Context) {
        val w = c.getSystemService(WindowManager::class.java)
        val u = c.resources.displayMetrics.density
        val b = w.currentWindowMetrics.bounds
        val lado = (LADO * u).toInt()
        val placa = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xCC000000.toInt()); setStroke((1.5f * u).toInt(), 0x99FFFFFF.toInt()) }
        val v = ImageView(c).apply {
            setImageResource(R.drawable.icono_mono)
            background = InsetDrawable(placa, (6 * u).toInt())
            alpha = OPACIDAD
            contentDescription = Textos.de("Panel de Bisel")
            setOnClickListener { estado.ponerPanelEncima(true) }
        }
        val p = ventana(lado, LayoutParams.FLAG_NOT_FOCUSABLE).apply {
            title = "Botón de Bisel"
            gravity = Gravity.TOP or Gravity.START
            val sitio = estado.ajustes.botonEncimaSitio.takeIf { it.size == 2 } ?: listOf(1000, 500)
            x = (b.width() - lado) * sitio[0] / 1000
            y = (b.height() - lado) * sitio[1] / 1000
        }
        val margen = ViewConfiguration.get(c).scaledTouchSlop
        var x0 = 0f; var y0 = 0f; var px = 0; var py = 0; var mueve = false; var encima = false
        v.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { x0 = e.rawX; y0 = e.rawY; px = p.x; py = p.y; mueve = false; encima = false }
                MotionEvent.ACTION_MOVE -> if (mueve || maxOf(abs(e.rawX - x0), abs(e.rawY - y0)) > margen) {
                    if (!mueve) runCatching { sacarPapelera(c, w, u) }
                    mueve = true
                    p.x = (px + e.rawX - x0).toInt().coerceIn(0, b.width() - lado)
                    p.y = (py + e.rawY - y0).toInt().coerceIn(0, b.height() - lado)
                    encima = hypot(p.x + lado / 2f - b.width() / 2f, p.y + lado / 2f - (b.height() - (MARGEN + PAPELERA / 2) * u)) < PAPELERA * u
                    v.alpha = if (encima) 1f else OPACIDAD
                    papelera?.run { scaleX = if (encima) 1f else .8f; scaleY = scaleX }
                    runCatching { w.updateViewLayout(v, p) }
                }
                MotionEvent.ACTION_CANCEL -> { guardarPapelera(); v.alpha = OPACIDAD }
                MotionEvent.ACTION_UP -> if (encima) estado.esconderBoton() else if (mueve) estado.cambiar { copy(botonEncimaSitio = listOf(p.x * 1000 / (b.width() - lado).coerceAtLeast(1), p.y * 1000 / (b.height() - lado).coerceAtLeast(1))) } else v.performClick()
            }
            if (e.actionMasked == MotionEvent.ACTION_UP) guardarPapelera()
            true
        }
        vista = v
        w.addView(v, p)
    }

    private fun ventana(lado: Int, mas: Int) = LayoutParams(lado, lado, LayoutParams.TYPE_APPLICATION_OVERLAY, LayoutParams.FLAG_LAYOUT_IN_SCREEN or LayoutParams.FLAG_LAYOUT_NO_LIMITS or LayoutParams.FLAG_HARDWARE_ACCELERATED or mas, PixelFormat.TRANSLUCENT).apply {
        layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        fitInsetsTypes = 0
    }

    private companion object {
        /** Lo que se toca, en dp. El círculo mide 12 menos. */
        const val LADO = 40f
        const val OPACIDAD = .4f
        const val PAPELERA = 64f
        const val MARGEN = 24f
    }

    /** Los botones le llegan como a cualquier pantalla de Bisel. */
    @SuppressLint("ViewConstructor")
    private class Raiz(c: Context, private val app: BiselApp) : FrameLayout(c) {
        init { isFocusable = true; isFocusableInTouchMode = true; defaultFocusHighlightEnabled = false }

        override fun onAttachedToWindow() { super.onAttachedToWindow(); windowInsetsController?.hide(WindowInsets.Type.systemBars()) }

        override fun dispatchKeyEvent(event: KeyEvent): Boolean = app.tecla(event) || super.dispatchKeyEvent(event)

        override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean { app.ejes(event); return super.dispatchGenericMotionEvent(event) }

        override fun onWindowFocusChanged(hasWindowFocus: Boolean) { super.onWindowFocusChanged(hasWindowFocus); if (!hasWindowFocus) app.mando.perderFoco() }
    }

    /** Compose pide a quién pertenece lo que dibuja. Aquí no hay actividad que se lo diga. */
    private class Vida : LifecycleOwner, SavedStateRegistryOwner {
        private val registro = LifecycleRegistry(this)
        private val guardado = SavedStateRegistryController.create(this).apply { performRestore(Bundle()) }
        override val lifecycle: Lifecycle get() = registro
        override val savedStateRegistry get() = guardado.savedStateRegistry
        init { registro.currentState = Lifecycle.State.RESUMED }
        fun acabar() { registro.currentState = Lifecycle.State.DESTROYED }
    }
}
