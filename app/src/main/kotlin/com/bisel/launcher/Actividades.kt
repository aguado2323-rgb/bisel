package com.bisel.launcher

import android.annotation.SuppressLint
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.media.AudioAttributes
import android.media.SoundPool
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.VibrationEffect
import android.os.VibratorManager
import android.provider.DocumentsContract
import android.provider.Settings
import android.view.Display
import android.view.InputDevice
import android.view.KeyEvent
import android.view.WindowInsets
import android.view.WindowInsetsController
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import com.bisel.launcher.ui.Pantalla
import com.bisel.nucleo.Actualizar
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
        val ambito = Estado.ambito()
        val json = assets.open("emuladores.json").bufferedReader().use { it.readText() }
        val secretos = Secretos(this)
        val cuentas = Cuentas(secretos)
        val biblioteca = Biblioteca(this, ambito, cuentas).apply { cargar() }
        estado = Estado(
            sistema, Almacen(this), secretos, Emuladores.leer(json), Emuladores.leerApps(json), biblioteca,
            Sincronia(this, biblioteca) { sistema.volumenes() }, Actualizador(this, ambito), ambito
        )
        estado.descargas = Descargas(this, ambito, cuentas) { d, ultima -> estado.avisar("${d.titulo} ya está en la consola"); if (ultima) estado.escanear() }
        Sonidos.preparar(this, estado)
        // Poner o quitar la tarjeta cambia la biblioteca.
        registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(contexto: Context, intent: Intent) { estado.actualizarSistema(); estado.escanear() }
        }, IntentFilter().apply { addAction(Intent.ACTION_MEDIA_MOUNTED); addAction(Intent.ACTION_MEDIA_UNMOUNTED); addDataScheme("file") })
        estado.actualizarSistema()
        // Android avisa al registrarse, si ya hay red, y cada vez que vuelve.
        runCatching {
            getSystemService(ConnectivityManager::class.java).registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(red: Network) = estado.alHaberRed()
            })
        }
    }
}

/** Golpes suaves al moverse y al aceptar, y vibración corta. Los dos vienen apagados. */
object Sonidos {
    fun preparar(contexto: Context, estado: Estado) {
        val sonidos = SoundPool.Builder().setMaxStreams(3)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
        val mover = sonidos.load(contexto, R.raw.mover, 1)
        val aceptar = sonidos.load(contexto, R.raw.aceptar, 1)
        val vibrador = contexto.getSystemService(VibratorManager::class.java).defaultVibrator
        estado.alMoverse = { acepta ->
            if (estado.ajustes.sonidos) sonidos.play(if (acepta) aceptar else mover, .5f, .5f, 1, 0, 1f)
            if (estado.ajustes.vibracion) vibrador.vibrate(VibrationEffect.createPredefined(if (acepta) VibrationEffect.EFFECT_CLICK else VibrationEffect.EFFECT_TICK))
        }
    }
}

/** Traduce los botones de la consola a órdenes. Funciona igual desde cualquiera de las dos pantallas. */
object Mando {
    fun tecla(estado: Estado, e: KeyEvent): Boolean {
        if (estado.video) {
            // Cualquier botón salta el vídeo de bienvenida.
            if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) estado.video = false
            return true
        }
        val escribiendo = estado.vista == Vista.Escribir || estado.vista == Vista.Buscar
        val deMando = KeyEvent.isGamepadButton(e.keyCode)
        if (escribiendo && !deMando) {
            // Un teclado de verdad, por cable o Bluetooth, también vale.
            val letra = e.unicodeChar
            if (e.keyCode == KeyEvent.KEYCODE_DEL) { if (e.action == KeyEvent.ACTION_DOWN) estado.borrar(); return true }
            if (e.keyCode == KeyEvent.KEYCODE_ENTER && e.device?.sources?.and(InputDevice.SOURCE_GAMEPAD) != InputDevice.SOURCE_GAMEPAD) { if (e.action == KeyEvent.ACTION_DOWN) estado.terminarEscritura(); return true }
            if (letra >= 32 && !e.isCtrlPressed) { if (e.action == KeyEvent.ACTION_DOWN) estado.teclear(String(Character.toChars(letra))); return true }
        }
        val codigo = if (!estado.ajustes.botonesCambiados) e.keyCode else when (e.keyCode) { KeyEvent.KEYCODE_BUTTON_A -> KeyEvent.KEYCODE_BUTTON_B; KeyEvent.KEYCODE_BUTTON_B -> KeyEvent.KEYCODE_BUTTON_A; else -> e.keyCode }
        val orden: (() -> Unit)? = when (codigo) {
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
        val repetible = codigo in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT || (escribiendo && codigo == KeyEvent.KEYCODE_BUTTON_X)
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

    override fun onPause() {
        estado.alSalir(miPantalla)
        super.onPause()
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
        // Al despertar, la de abajo puede encenderse un momento después que la principal.
        override fun onDisplayChanged(id: Int) { if (app.sistema.segundaPantalla()?.displayId != estado.segunda) revisar() }
        private fun revisar() {
            estado.actualizarSistema()
            asegurarSecundaria()
        }
    }

    private val carpeta = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val ruta = uri?.let(::rutaDe)
        if (ruta != null) estado.anadirCarpeta(ruta) else if (uri != null) estado.avisar("Esa carpeta no está en la consola ni en la tarjeta")
    }

    private var paraQue = ""
    private val archivo = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val texto = uri?.let { u -> runCatching { contentResolver.openInputStream(u)?.use { it.readBytes().take(8_000_000).toByteArray().toString(Charsets.UTF_8) } }.getOrNull() } ?: return@registerForActivityResult
        runCatching {
            when (paraQue) {
                "estilo" -> (ArchivoBisel.leer(texto, ArchivoBisel.ESTILO) ?: ArchivoBisel.leer(texto, ArchivoBisel.AJUSTES)).let { f -> if (f != null) estado.cambiar { conAspecto(f.ajustes) }; estado.avisar(if (f != null) "Estilo cargado" else "Ese archivo no es un estilo de Bisel") }
                "ajustes" -> estado.avisar(if (estado.recuperarAjustes(texto)) "Ajustes recuperados. Los de antes están en Bisel/ajustes-anteriores.json" else "Ese archivo no es una copia de los ajustes de Bisel")
                "obtainium" -> Actualizar.leerObtainium(texto).let { l ->
                    estado.cambiar { copy(importadas = l.associate { it.paquete to OrigenGuardado(it.nombre, it.origen.url, it.origen.tipo, it.origen.filtroApk, it.origen.filtroTitulo, it.origen.preliminares) }) }
                    estado.actualizarSistema()
                    estado.avisar(if (l.isEmpty()) "Ese archivo no tiene apps" else "${l.size} apps importadas")
                }
            }
        }.onFailure { estado.avisar("No se entiende ese archivo") }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        estado.pedirArchivo = { tipo -> paraQue = tipo; runCatching { archivo.launch(arrayOf("application/json", "text/*", "application/octet-stream")) }.onFailure { estado.avisar("Android no ha podido abrir el selector de archivos") } }
        estado.verVideo = { estado.video = true }
        estado.revisarPantallas = ::asegurarSecundaria
        if (savedInstanceState == null && intent.hasCategory(Intent.CATEGORY_HOME)) estado.alEncender()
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
        val id = estado.segunda
        // Al quitar una pantalla, Android pasa sus ventanas a la principal: aquí taparía el inicio.
        if (id == null || !estado.doble) SecundariaActivity.actual?.finish() else if (SecundariaActivity.actual == null) app.sistema.abrirSecundaria(id)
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
        if (sobra()) return
        actual = this
        setContent { Pantalla(estado, app.sistema, principal = false, pantalla = miPantalla) }
    }

    override fun onResume() {
        super.onResume()
        sobra()
    }

    override fun onConfigurationChanged(nueva: Configuration) {
        super.onConfigurationChanged(nueva)
        sobra()
    }

    /** En la pantalla principal no pinta nada, venga de donde venga. */
    private fun sobra(): Boolean {
        if (miPantalla != Display.DEFAULT_DISPLAY) return false
        finish()
        return true
    }

    override fun onDestroy() {
        if (actual === this) actual = null
        super.onDestroy()
    }

    companion object {
        @SuppressLint("StaticFieldLeak")
        var actual: SecundariaActivity? = null
            private set
    }
}
