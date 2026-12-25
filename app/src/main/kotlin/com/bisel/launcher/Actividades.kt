package com.bisel.launcher

import android.app.Application
import android.content.Intent
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.Settings
import android.view.Display
import android.view.KeyEvent
import android.view.WindowInsets
import android.view.WindowInsetsController
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import com.bisel.launcher.ui.Pantalla
import com.bisel.nucleo.Direccion
import com.bisel.nucleo.Emuladores
import java.io.File

class BiselApp : Application() {
    lateinit var sistema: Sistema
        private set
    lateinit var estado: Estado
        private set

    override fun onCreate() {
        super.onCreate()
        sistema = Sistema(this)
        val catalogo = assets.open("emuladores.json").bufferedReader().use { Emuladores.leer(it.readText()) }
        estado = Estado(sistema, Almacen(this), catalogo)
        estado.actualizarSistema()
    }
}

/** Traduce los botones de la consola a órdenes. Funciona igual desde cualquiera de las dos pantallas. */
object Mando {
    fun tecla(estado: Estado, e: KeyEvent): Boolean {
        val orden: (() -> Unit)? = when (e.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> ({ estado.mover(Direccion.ARRIBA) })
            KeyEvent.KEYCODE_DPAD_DOWN -> ({ estado.mover(Direccion.ABAJO) })
            KeyEvent.KEYCODE_DPAD_LEFT -> ({ estado.mover(Direccion.IZQUIERDA) })
            KeyEvent.KEYCODE_DPAD_RIGHT -> ({ estado.mover(Direccion.DERECHA) })
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> estado::aceptar
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> estado::volver
            KeyEvent.KEYCODE_BUTTON_X -> estado::jugarCon
            KeyEvent.KEYCODE_BUTTON_Y -> estado::favorito
            KeyEvent.KEYCODE_BUTTON_L1 -> ({ estado.pestana(-1) })
            KeyEvent.KEYCODE_BUTTON_R1 -> ({ estado.pestana(1) })
            KeyEvent.KEYCODE_BUTTON_L2 -> ({ estado.densidad(1) })
            KeyEvent.KEYCODE_BUTTON_R2 -> ({ estado.densidad(-1) })
            KeyEvent.KEYCODE_BUTTON_SELECT -> estado::intercambiar
            KeyEvent.KEYCODE_BUTTON_START -> estado::jugar
            else -> null
        }
        if (orden == null) return false
        val repetible = e.keyCode in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT
        if (e.action == KeyEvent.ACTION_DOWN && (e.repeatCount == 0 || repetible)) orden()
        return true
    }
}

abstract class Base : ComponentActivity() {
    protected val app get() = application as BiselApp
    protected val estado get() = app.estado

    protected val miPantalla: Int get() = display?.displayId ?: Display.DEFAULT_DISPLAY

    override fun dispatchKeyEvent(event: KeyEvent): Boolean = Mando.tecla(estado, event) || super.dispatchKeyEvent(event)

    override fun onResume() {
        super.onResume()
        ocultarBarras()
        estado.alVolver(miPantalla)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) ocultarBarras()
    }

    private fun ocultarBarras() {
        window.setDecorFitsSystemWindows(false)
        window.insetsController?.apply {
            systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsets.Type.systemBars())
        }
    }
}

class PrincipalActivity : Base() {
    private val pantallas by lazy { getSystemService(DisplayManager::class.java) }
    private val alCambiar = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(id: Int) = revisar()
        override fun onDisplayRemoved(id: Int) = revisar()
        override fun onDisplayChanged(id: Int) = Unit
        private fun revisar() {
            estado.actualizarSistema()
            asegurarSecundaria()
        }
    }

    private val carpeta = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val ruta = uri?.let(::rutaDe)
        if (ruta != null) estado.anadirCarpeta(ruta) else if (uri != null) estado.avisar("Esa carpeta no está en la consola ni en la tarjeta")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        estado.pedirCarpeta = { runCatching { carpeta.launch(null) }.onFailure { estado.avisar("Android no ha podido abrir el selector de carpetas") } }
        estado.pedirAcceso = {
            val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.fromParts("package", packageName, null))
            runCatching { startActivity(intent) }.recoverCatching { startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
        }
        pantallas.registerDisplayListener(alCambiar, null)
        setContent { Pantalla(estado, app.sistema, principal = true, pantalla = miPantalla) }
    }

    override fun onResume() {
        super.onResume()
        asegurarSecundaria()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) estado.irAInicio()
    }

    override fun onDestroy() {
        pantallas.unregisterDisplayListener(alCambiar)
        super.onDestroy()
    }

    private fun asegurarSecundaria() {
        val id = estado.segunda ?: return
        if (estado.doble && !SecundariaActivity.viva) app.sistema.abrirSecundaria(id)
    }

    /** Convierte la carpeta elegida en el selector de Android en una ruta normal. */
    private fun rutaDe(uri: Uri): String? {
        val (volumen, resto) = DocumentsContract.getTreeDocumentId(uri).split(':', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
        val base = if (volumen == "primary") Environment.getExternalStorageDirectory() else File("/storage/$volumen")
        return File(base, resto).takeIf { it.isDirectory }?.absolutePath?.trimEnd('/')
    }
}

class SecundariaActivity : Base() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Si Android la abre en la pantalla principal, no pinta nada aquí.
        if (miPantalla == Display.DEFAULT_DISPLAY) {
            finish()
            return
        }
        viva = true
        setContent { Pantalla(estado, app.sistema, principal = false, pantalla = miPantalla) }
    }

    override fun onDestroy() {
        if (miPantalla != Display.DEFAULT_DISPLAY) viva = false
        super.onDestroy()
    }

    companion object {
        var viva = false
            private set
    }
}
