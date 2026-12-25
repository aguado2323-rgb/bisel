package com.bisel.launcher

import android.annotation.SuppressLint
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.hardware.display.DisplayManager
import android.media.AudioAttributes
import android.media.SoundPool
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.VibratorManager
import android.provider.Settings
import android.view.Display
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import com.bisel.launcher.ui.Pantalla
import com.bisel.nucleo.Direccion
import com.bisel.nucleo.Emuladores
import kotlin.math.abs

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
        estado.medidor = Medidor(this, ambito)
        Sonidos.preparar(this, estado)
        // Las consolas AYN anuncian así las pulsaciones de su botón propio.
        if (Consola.disponible) registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(contexto: Context, intent: Intent) { if (!intent.getBooleanExtra("key_action_down", true) && !intent.getBooleanExtra("key_isLongPress", false)) estado.botonAyn() }
        }, IntentFilter("action.tcc.button.key.event"), Context.RECEIVER_EXPORTED)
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
    /** Última vez que L2 o R2 llegaron como botón: hay mandos que los mandan además como eje. */
    private var gatilloPulsado = 0L
    private var izquierdo = false
    private var derecho = false
    private var stick = 0
    private var desde = 0L

    /** Gatillos analógicos y stick derecho. El izquierdo lo convierte Android en cruceta. */
    fun eje(estado: Estado, e: MotionEvent) {
        if (!e.isFromSource(InputDevice.SOURCE_JOYSTICK) || e.action != MotionEvent.ACTION_MOVE || estado.video) return
        val l = maxOf(e.getAxisValue(MotionEvent.AXIS_LTRIGGER), e.getAxisValue(MotionEvent.AXIS_BRAKE)) > .5f
        val r = maxOf(e.getAxisValue(MotionEvent.AXIS_RTRIGGER), e.getAxisValue(MotionEvent.AXIS_GAS)) > .5f
        val porEje = SystemClock.uptimeMillis() - gatilloPulsado > 400
        if (l && !izquierdo && porEje) estado.densidad(1)
        if (r && !derecho && porEje) estado.densidad(-1)
        izquierdo = l
        derecho = r
        val x = e.getAxisValue(MotionEvent.AXIS_Z)
        val y = e.getAxisValue(MotionEvent.AXIS_RZ)
        val nuevo = when { abs(x) < .6f && abs(y) < .6f -> 0; abs(y) >= abs(x) -> if (y > 0) 1 else 2; x > 0 -> 3; else -> 4 }
        if (nuevo != stick) { stick = nuevo; desde = SystemClock.uptimeMillis(); if (nuevo != 0) empujar(estado) }
    }

    /** Con el stick echado se repite, cada vez más deprisa, hasta soltarlo. */
    private fun empujar(estado: Estado) {
        val cual = stick
        val turno = desde
        fun paso() {
            if (stick != cual || desde != turno) return
            when (cual) { 1 -> estado.saltar(1); 2 -> estado.saltar(-1); 3 -> estado.saltarLetra(1); 4 -> estado.saltarLetra(-1) }
            val lleva = SystemClock.uptimeMillis() - turno
            reloj.postDelayed(::paso, if (lleva < 100) 420 else if (lleva < 1500) 220 else 120)
        }
        paso()
    }

    private val reloj = Handler(Looper.getMainLooper())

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
            KeyEvent.KEYCODE_BUTTON_START -> ({ estado.jugar() })
            // Teclado, por si la consola se usa en un soporte: página arriba y abajo.
            KeyEvent.KEYCODE_PAGE_DOWN -> ({ estado.saltar(1) })
            KeyEvent.KEYCODE_PAGE_UP -> ({ estado.saltar(-1) })
            else -> null
        }
        if (codigo == KeyEvent.KEYCODE_BUTTON_L2 || codigo == KeyEvent.KEYCODE_BUTTON_R2) gatilloPulsado = SystemClock.uptimeMillis()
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

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        Mando.eje(estado, event)
        return super.dispatchGenericMotionEvent(event)
    }

    /** Con el fondo de Android, la ventana se vuelve transparente y el sistema lo pinta detrás. */
    protected fun aplicarFondo() {
        val suyo = estado.ajustes.fondo == Fondo.ANDROID
        window.setFormat(if (suyo) PixelFormat.TRANSLUCENT else PixelFormat.OPAQUE)
        window.setBackgroundDrawable(ColorDrawable(if (suyo) 0 else 0xFF000000.toInt()))
        if (suyo) window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER) else window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
    }

    protected fun pintar(principal: Boolean) = setContent {
        val fondo = estado.ajustes.fondo
        LaunchedEffect(fondo) { aplicarFondo() }
        Pantalla(estado, app.sistema, principal = principal, pantalla = miPantalla)
    }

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        estado.verVideo = { estado.video = true }
        estado.revisarPantallas = ::asegurarSecundaria
        if (savedInstanceState == null && intent.hasCategory(Intent.CATEGORY_HOME)) estado.alEncender()
        estado.pedirAcceso = {
            val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.fromParts("package", packageName, null))
            runCatching { startActivity(intent) }.recoverCatching { startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
        }
        pantallas.registerDisplayListener(alCambiar, null)
        pintar(true)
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
}

class SecundariaActivity : Base() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (sobra()) return
        actual = this
        pintar(false)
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
