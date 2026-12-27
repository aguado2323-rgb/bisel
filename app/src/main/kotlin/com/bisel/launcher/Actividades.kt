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
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.bisel.launcher.descargas.Descargas
import com.bisel.launcher.descargas.ServicioDescargas
import com.bisel.launcher.preferencias.Almacen
import com.bisel.launcher.preferencias.Secretos
import com.bisel.launcher.sesiones.Sincronia
import com.bisel.launcher.sesiones.SitioAndroid
import com.bisel.launcher.ui.Pantalla
import com.bisel.nucleo.Direccion
import com.bisel.nucleo.Emuladores
import com.bisel.nucleo.Mantenida
import com.bisel.nucleo.Repeticion
import com.bisel.nucleo.Temporales
import kotlinx.coroutines.launch
import kotlin.math.abs

class BiselApp : Application(), coil.ImageLoaderFactory {
    /** Wikimedia rechaza las peticiones que no dicen de qué programa vienen. */
    override fun newImageLoader() = coil.ImageLoader.Builder(this).okHttpClient {
        okhttp3.OkHttpClient.Builder().addInterceptor { c -> c.proceed(c.request().newBuilder().header("User-Agent", com.bisel.nucleo.Red.agente).build()) }.build()
    }.build()

    lateinit var sistema: Sistema
        private set
    lateinit var estado: Estado
        private set

    /** Se ha cambiado el idioma de Android. */
    override fun onConfigurationChanged(nueva: Configuration) { super.onConfigurationChanged(nueva); if (::estado.isInitialized) estado.ponerLengua() }

    override fun onCreate() {
        super.onCreate()
        sistema = Sistema(this)
        val ambito = Estado.ambito()
        val json = assets.open("emuladores.json").bufferedReader().use { it.readText() }
        val secretos = Secretos(this)
        val cuentas = Cuentas(secretos)
        val temporales = Temporales(java.io.File(filesDir, "temporales"))
        val biblioteca = Biblioteca(this, ambito, cuentas, temporales)
        estado = Estado(
            sistema, Almacen(this), secretos, Emuladores.leer(json), Emuladores.leerApps(json), biblioteca,
            Sincronia(SitioAndroid(sistema), { cuentas.romm }, biblioteca::deRomm, temporales), Actualizador(this, ambito), ambito
        )
        estado.descargas = Descargas(ambito, { cuentas.deRomm }, temporales, ServicioDescargas.vigia(this), alTerminar = { estado.avisar("${it.titulo} ya está en la consola") }, alAcabar = { estado.escanear() })
        estado.descargas.alMoverse = estado::recolocar
        estado.medidor = Medidor(this, ambito).apply { descarga = { estado.descargas.cola.firstOrNull { it.fallo == null }?.porcentaje }; desde = { estado.sesion?.inicio } }
        runCatching { assets.open("en.txt").bufferedReader().useLines { com.bisel.nucleo.Textos.cargar(it) } }
        estado.ponerLengua()
        Sonidos.preparar(this, estado)
        // Las consolas AYN anuncian así las pulsaciones de su botón propio.
        if (Consola.disponible) registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(contexto: Context, intent: Intent) { if (!intent.getBooleanExtra("key_action_down", true) && !intent.getBooleanExtra("key_isLongPress", false)) estado.botonAyn() }
        }, IntentFilter("action.tcc.button.key.event"), Context.RECEIVER_EXPORTED)
        // Poner o quitar la tarjeta cambia la biblioteca.
        registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(contexto: Context, intent: Intent) { estado.actualizarSistema(); estado.escanear() }
        }, IntentFilter().apply { addAction(Intent.ACTION_MEDIA_MOUNTED); addAction(Intent.ACTION_MEDIA_UNMOUNTED); addDataScheme("file") })
        // Con el día cambian algunas filas del inicio.
        registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(contexto: Context, intent: Intent) = estado.mirarDia()
        }, IntentFilter().apply { addAction(Intent.ACTION_DATE_CHANGED); addAction(Intent.ACTION_TIME_CHANGED); addAction(Intent.ACTION_TIMEZONE_CHANGED) })
        estado.widgets = Widgets(this)
        ambito.launch { biblioteca.leerCompatibles() }
        estado.actualizarSistema()
        // Android avisa al registrarse, si ya hay red, y cada vez que vuelve.
        runCatching {
            getSystemService(ConnectivityManager::class.java).registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(red: Network) = estado.alHaberRed()
                override fun onLost(red: Network) = estado.alPerderRed()
            })
        }
    }
}

/** Sonidos y vibración de la interfaz. Con dos muestras y distinta altura basta para que cada cosa suene a lo que es. */
object Sonidos {
    private class Golpe(val acepta: Boolean, val altura: Float, val fuerza: Float, val vibra: Int?)

    private val golpes = mapOf(
        Toque.MOVER to Golpe(false, 1f, .25f, VibrationEffect.EFFECT_TICK), Toque.SECCION to Golpe(false, 1.25f, .3f, VibrationEffect.EFFECT_TICK),
        Toque.TOPE to Golpe(false, .6f, .3f, VibrationEffect.EFFECT_DOUBLE_CLICK), Toque.ACEPTAR to Golpe(true, 1f, .4f, VibrationEffect.EFFECT_CLICK),
        Toque.VOLVER to Golpe(true, .8f, .35f, VibrationEffect.EFFECT_CLICK), Toque.ERROR to Golpe(true, .6f, .45f, VibrationEffect.EFFECT_DOUBLE_CLICK)
    )
    private var anterior = 0L

    /** Sonidos de un tema de Cocoon que Bisel sabe usar, con sus nombres. */
    val nombres = setOf("navigate", "select", "back", "error", "folder_open")

    fun preparar(contexto: Context, estado: Estado) {
        val sonidos = SoundPool.Builder().setMaxStreams(4)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
        val mover = sonidos.load(contexto, R.raw.mover, 1)
        val aceptar = sonidos.load(contexto, R.raw.aceptar, 1)
        val propios = HashMap<String, Int>()
        fun leerPropios() {
            propios.values.forEach(sonidos::unload); propios.clear()
            java.io.File(Biblioteca.publica, "sonidos").listFiles()?.forEach { f -> val n = f.nameWithoutExtension; if (n in nombres) sonidos.load(f.path, 1).let { if (it != 0) propios[n] = it } }
        }
        runCatching { leerPropios() }
        estado.alCambiarSonidos = { runCatching { leerPropios() } }
        val vibrador = contexto.getSystemService(VibratorManager::class.java).defaultVibrator
        estado.alTocar = tocar@{ t ->
            val g = golpes.getValue(t)
            val ahora = SystemClock.uptimeMillis()
            // Corriendo por una lista, uno de cada dos: seguidos serían un zumbido.
            if (t == Toque.MOVER && ahora - anterior < 95) return@tocar
            anterior = ahora
            val v = g.fuerza * estado.ajustes.volumenInterfaz / 50f
            val suyo = when (t) { Toque.MOVER, Toque.SECCION -> propios["navigate"]; Toque.ACEPTAR -> propios["select"]; Toque.VOLVER -> propios["back"]; Toque.ERROR -> propios["error"]; Toque.TOPE -> null }
            if (v > 0 && suyo != null) (estado.ajustes.volumenInterfaz / 100f).let { sonidos.play(suyo, it, it, 1, 0, 1f) }
            else if (v > 0) sonidos.play(if (g.acepta) aceptar else mover, v.coerceAtMost(1f), v.coerceAtMost(1f), 1, 0, g.altura)
            if (estado.ajustes.vibracion && g.vibra != null) vibrador.vibrate(VibrationEffect.createPredefined(g.vibra))
        }
    }
}

/** Traduce los botones de la consola a órdenes. Funciona igual desde cualquiera de las dos pantallas. */
object Mando {
    private val reloj = Handler(Looper.getMainLooper())

    // Lo que se mantiene pulsado se repite con reloj propio: el de Android va a 20 por segundo desde el principio.

    /** Lo que está pulsado, para dejar de repetir al soltarlo o al cambiar de sitio. */
    private var pulsado = 0
    private var turno = 0

    private fun repetir(estado: Estado, que: Int, tipo: () -> Repeticion.Tipo, paso: (Boolean) -> Unit) {
        val mio = ++turno
        pulsado = que
        val desde = SystemClock.uptimeMillis()
        paso(false)
        val vista = estado.vista
        val encima = estado.dialogo != null || estado.rapido
        fun otra() {
            // Si el paso ha llevado a otra vista, no se sigue corriendo por ella sin querer.
            if (turno != mio || pulsado != que || estado.vista != vista || (estado.dialogo != null || estado.rapido) != encima || estado.abriendo != null) return
            paso(true)
            reloj.postDelayed(::otra, Repeticion.espera(SystemClock.uptimeMillis() - desde, tipo()))
        }
        reloj.postDelayed(::otra, Repeticion.espera(0, tipo()))
    }

    fun soltar(que: Int = pulsado) { if (que == pulsado) { pulsado = 0; turno++ } }

    private fun tipo(estado: Estado, d: Direccion): Repeticion.Tipo = when {
        estado.vista == Vista.Escribir || estado.vista == Vista.Buscar -> Repeticion.Tipo.TECLADO
        (d == Direccion.IZQUIERDA || d == Direccion.DERECHA) && (estado.vista is Vista.Lista || estado.rapido) -> Repeticion.Tipo.VALOR
        else -> Repeticion.Tipo.LISTA
    }

    // Gatillos y stick derecho

    /** Última vez que L2 o R2 llegaron como botón: hay mandos que los mandan además como eje. */
    private var gatilloPulsado = 0L
    private var izquierdo = false
    private var derecho = false
    private var stick = 0

    /**
     * El stick izquierdo lo convierte Android en cruceta; el derecho y los gatillos llegan aquí. Según el
     * mando, el derecho es Z y RZ, o RX y RY con los gatillos en Z y RZ.
     */
    fun eje(estado: Estado, e: MotionEvent) {
        if (!e.isFromSource(InputDevice.SOURCE_JOYSTICK) || e.action != MotionEvent.ACTION_MOVE || estado.video) return
        val d = e.device
        fun hay(eje: Int) = d?.getMotionRange(eje, InputDevice.SOURCE_JOYSTICK) != null
        val gatillos = hay(MotionEvent.AXIS_LTRIGGER) || hay(MotionEvent.AXIS_BRAKE)
        val enRx = !gatillos && hay(MotionEvent.AXIS_RX) && hay(MotionEvent.AXIS_RY)
        val l = if (enRx) e.getAxisValue(MotionEvent.AXIS_Z) else maxOf(e.getAxisValue(MotionEvent.AXIS_LTRIGGER), e.getAxisValue(MotionEvent.AXIS_BRAKE))
        val r = if (enRx) e.getAxisValue(MotionEvent.AXIS_RZ) else maxOf(e.getAxisValue(MotionEvent.AXIS_RTRIGGER), e.getAxisValue(MotionEvent.AXIS_GAS))
        val porEje = SystemClock.uptimeMillis() - gatilloPulsado > 400
        if (l > .6f && !izquierdo) { izquierdo = true; if (porEje) boton(estado, Boton.L2, KeyEvent.KEYCODE_BUTTON_L2) } else if (l < .4f && izquierdo) { izquierdo = false; soltar(KeyEvent.KEYCODE_BUTTON_L2) }
        if (r > .6f && !derecho) { derecho = true; if (porEje) boton(estado, Boton.R2, KeyEvent.KEYCODE_BUTTON_R2) } else if (r < .4f && derecho) { derecho = false; soltar(KeyEvent.KEYCODE_BUTTON_R2) }
        val x = e.getAxisValue(if (enRx) MotionEvent.AXIS_RX else MotionEvent.AXIS_Z)
        val y = e.getAxisValue(if (enRx) MotionEvent.AXIS_RY else MotionEvent.AXIS_RZ)
        val nuevo = when { abs(x) < .6f && abs(y) < .6f -> 0; abs(y) >= abs(x) -> if (y > 0) 1 else 2; x > 0 -> 3; else -> 4 }
        if (nuevo == stick) return
        stick = nuevo
        if (nuevo == 0) return soltar(-1)
        repetir(estado, -1, { Repeticion.Tipo.VALOR }) { otra -> when (nuevo) { 1 -> estado.saltar(1, otra); 2 -> estado.saltar(-1, otra); 3 -> estado.saltarLetra(1, otra); else -> estado.saltarLetra(-1, otra) } }
    }

    /** L2, R2 y Borrar siguen mientras se mantienen; lo demás, una vez por pulsación. */
    private fun boton(estado: Estado, b: Boton, tecla: Int) {
        val borrando = b == Boton.X && (estado.vista == Vista.Escribir || estado.vista == Vista.Buscar && estado.seleccion(Estado.Z_TECLAS) >= 0)
        val corriendo = (b == Boton.L2 || b == Boton.R2) && estado.vista is Vista.Carpeta
        if (borrando || corriendo) repetir(estado, tecla, { if (borrando) Repeticion.Tipo.TECLADO else Repeticion.Tipo.VALOR }) { estado.pulsar(b) } else estado.pulsar(b)
    }

    private val direcciones = mapOf(KeyEvent.KEYCODE_DPAD_UP to Direccion.ARRIBA, KeyEvent.KEYCODE_DPAD_DOWN to Direccion.ABAJO, KeyEvent.KEYCODE_DPAD_LEFT to Direccion.IZQUIERDA, KeyEvent.KEYCODE_DPAD_RIGHT to Direccion.DERECHA)
    private val botones = mapOf(
        KeyEvent.KEYCODE_BUTTON_A to Boton.A, KeyEvent.KEYCODE_DPAD_CENTER to Boton.A, KeyEvent.KEYCODE_ENTER to Boton.A,
        KeyEvent.KEYCODE_BUTTON_B to Boton.B, KeyEvent.KEYCODE_BACK to Boton.B, KeyEvent.KEYCODE_ESCAPE to Boton.B,
        KeyEvent.KEYCODE_BUTTON_X to Boton.X, KeyEvent.KEYCODE_BUTTON_Y to Boton.Y, KeyEvent.KEYCODE_BUTTON_START to Boton.START, KeyEvent.KEYCODE_BUTTON_SELECT to Boton.SELECT,
        KeyEvent.KEYCODE_BUTTON_L1 to Boton.L1, KeyEvent.KEYCODE_BUTTON_R1 to Boton.R1, KeyEvent.KEYCODE_BUTTON_L2 to Boton.L2, KeyEvent.KEYCODE_BUTTON_R2 to Boton.R2
    )

    // Start abre el menú al soltarlo; si se mantiene, juega a lo que estaba elegido al apretarlo.
    private var deStart: Mantenida<*>? = null

    private fun start(estado: Estado, e: KeyEvent): Boolean {
        if (e.action == KeyEvent.ACTION_DOWN) {
            if (e.repeatCount == 0) deStart = Mantenida({ ms, f -> val r = Runnable(f); reloj.postDelayed(r, ms); { reloj.removeCallbacks(r) } }, estado::queMantiene, { estado.pulsar(Boton.JUGAR) }, { estado.pulsar(Boton.START) }).also { olvidarStart(); it.aprieta() }
            else if (e.isLongPress) deStart?.cumple()
        } else { deStart?.suelta(e.isCanceled); deStart = null }
        return true
    }

    /** Sin el foco, la pulsación ya no se sabe cómo acaba. */
    fun olvidarStart() { deStart?.olvida() }

    fun tecla(estado: Estado, e: KeyEvent): Boolean {
        val baja = e.action == KeyEvent.ACTION_DOWN
        if (!estado.video && estado.segunda != null && !estado.enAsistente) {
            if (e.keyCode == KeyEvent.KEYCODE_BUTTON_THUMBR) { if (baja && e.repeatCount == 0) estado.cambiarConStick(); return true }
        }
        if (e.keyCode == KeyEvent.KEYCODE_BUTTON_START && baja && e.repeatCount == 0 && !estado.conJugar()) { olvidarStart(); deStart = null }
        else if (e.keyCode == KeyEvent.KEYCODE_BUTTON_START && !estado.video && (deStart != null || estado.conJugar())) return start(estado, e)
        // Otro botón a la vez: ya no se está manteniendo Start sobre lo mismo.
        if (baja && e.repeatCount == 0) olvidarStart()
        if (estado.video) {
            // Cualquier botón salta el vídeo de bienvenida, menos los del volumen.
            if (e.keyCode == KeyEvent.KEYCODE_VOLUME_UP || e.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || e.keyCode == KeyEvent.KEYCODE_VOLUME_MUTE) return false
            if (baja && e.repeatCount == 0) estado.video = false
            return true
        }
        if (e.action == KeyEvent.ACTION_UP) soltar(e.keyCode)
        val escribiendo = (estado.vista == Vista.Escribir || estado.vista == Vista.Buscar) && estado.dialogo == null && !estado.rapido
        if (escribiendo && !KeyEvent.isGamepadButton(e.keyCode)) {
            // Un teclado de verdad, por cable o Bluetooth, también vale.
            val letra = e.unicodeChar
            if (e.keyCode == KeyEvent.KEYCODE_DEL) { if (baja) estado.borrar(); return true }
            if (e.keyCode == KeyEvent.KEYCODE_ENTER && e.device?.sources?.and(InputDevice.SOURCE_GAMEPAD) != InputDevice.SOURCE_GAMEPAD) { if (baja) estado.terminarEscritura(); return true }
            if (letra >= 32 && !e.isCtrlPressed) { if (baja) estado.teclear(String(Character.toChars(letra))); return true }
        }
        val codigo = if (!estado.ajustes.botonesCambiados) e.keyCode else when (e.keyCode) { KeyEvent.KEYCODE_BUTTON_A -> KeyEvent.KEYCODE_BUTTON_B; KeyEvent.KEYCODE_BUTTON_B -> KeyEvent.KEYCODE_BUTTON_A; else -> e.keyCode }
        val primera = baja && e.repeatCount == 0
        direcciones[codigo]?.let { d ->
            if (primera && estado.abriendo == null) repetir(estado, e.keyCode, { tipo(estado, d) }) { otra -> estado.mover(d, otra) }
            return true
        }
        botones[codigo]?.let { b ->
            if (b == Boton.L2 || b == Boton.R2) gatilloPulsado = SystemClock.uptimeMillis()
            if (primera) boton(estado, b, e.keyCode)
            return true
        }
        // Teclado, por si la consola se usa en un soporte: página arriba y abajo.
        if (codigo == KeyEvent.KEYCODE_PAGE_DOWN || codigo == KeyEvent.KEYCODE_PAGE_UP) { if (baja) estado.saltar(if (codigo == KeyEvent.KEYCODE_PAGE_DOWN) 1 else -1, e.repeatCount > 0); return true }
        // Los que aquí no hacen nada, como los sticks al apretarlos, no se le dejan a Android: los convierte en A y elegiría lo que haya.
        return KeyEvent.isGamepadButton(codigo) && codigo != KeyEvent.KEYCODE_BUTTON_MODE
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

    override fun onCreate(savedInstanceState: Bundle?) {
        // La ventana nace con transparencia y ya no cambia. Si se declara opaca y se vuelve transparente después, Android
        // da por hecho que cada fotograma la tapa entera y no la borra: lo anterior se queda pintado debajo.
        window.setFormat(PixelFormat.TRANSLUCENT)
        super.onCreate(savedInstanceState)
    }

    /** Con el fondo de Android, la ventana deja ver el que pinta el sistema detrás. */
    protected fun aplicarFondo() {
        val suyo = estado.ajustes.para(miPantalla == Display.DEFAULT_DISPLAY).fondo == Fondo.ANDROID
        window.setBackgroundDrawable(ColorDrawable(if (suyo) 0 else 0xFF000000.toInt()))
        if (suyo) window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER) else window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
    }

    protected fun pintar(principal: Boolean) {
        setContent { Todo(principal) }
        // Tras tocar la pantalla, Android se queda con la primera pulsación de la cruceta para buscar a quién dar el foco. Si ya lo tiene alguien, la deja pasar.
        val ancla = View(this).apply { isFocusable = true; isFocusableInTouchMode = true; defaultFocusHighlightEnabled = false }
        addContentView(ancla, ViewGroup.LayoutParams(1, 1))
        ancla.requestFocus()
        ancla.setOnFocusChangeListener { v, tiene -> if (!tiene) v.post { v.requestFocus() } }
    }

    @Composable
    private fun Todo(principal: Boolean) {
        val fondo = estado.ajustes.para(principal || !estado.doble).fondo
        LaunchedEffect(fondo) { aplicarFondo() }
        // Sin el servicio de AYN, el brillo de la segunda pantalla solo se puede pedir para la ventana.
        val brillo = if (miPantalla == Display.DEFAULT_DISPLAY) 0 else estado.ajustes.brilloSegunda
        LaunchedEffect(brillo) { window.attributes = window.attributes.apply { screenBrightness = if (brillo == 0) WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE else brillo / 100f } }
        val video = estado.video
        LaunchedEffect(video) { if (!video) ocultarBarras() }
        Pantalla(estado, app.sistema, principal = principal, pantalla = miPantalla)
    }

    override fun onResume() {
        super.onResume()
        ocultarBarras()
        estado.alVolver(miPantalla)
        if (miPantalla == Display.DEFAULT_DISPLAY) estado.alVolverDelCliente()
    }

    override fun onPause() {
        Mando.soltar(); Mando.olvidarStart()
        estado.alSalir(miPantalla)
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) { Mando.olvidarStart(); return Mando.soltar() }
        ocultarBarras()
        // Al encender, Android vuelve a poner su barra un momento después de dar el foco.
        window.decorView.postDelayed({ ocultarBarras() }, 600)
    }

    private fun ocultarBarras() {
        window.setDecorFitsSystemWindows(false)
        window.insetsController?.apply {
            systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsets.Type.systemBars())
        }
    }
}

/** Después de actualizarse, Bisel vuelve a abrirse. Si es el inicio de la consola, Android lo hace solo; si no, hace falta poder mostrarse encima o tocar el aviso. */
class ReceptorActualizado : BroadcastReceiver() {
    override fun onReceive(contexto: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val abrir = Intent(contexto, PrincipalActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { contexto.startActivity(abrir) }
    }
}

/** Al ser la pantalla de inicio, Android entrega a Bisel los accesos directos que crean otras apps. Se guardan los de juegos a distancia. */
class AccesoActivity : android.app.Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val p = getSystemService(android.content.pm.LauncherApps::class.java).getPinItemRequest(intent)
        val s = p?.takeIf { it.isValid && it.requestType == android.content.pm.LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT }?.shortcutInfo
        val estado = (application as BiselApp).estado
        if (s != null && estado.guardarAcceso(s.`package`, s.id, s.shortLabel?.toString().orEmpty())) p.accept()
        finish()
    }
}

class PrincipalActivity : Base() {
    private companion object { const val CONFIGURAR = 77 }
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

    override fun onStart() { super.onStart(); estado.widgets.escuchar(true); estado.widgets.mantener(estado.ajustes.juegosPs5.map { it.widget }) }

    override fun onStop() { super.onStop(); estado.widgets.escuchar(false); Arranque.bien(this) }

    private val unirWidget = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { r -> if (r.resultCode == RESULT_OK) configurarWidget() else dejarWidget() }

    /** Si el widget tiene su propia pantalla para elegir el juego, se abre; si no, ya está. */
    private fun configurarWidget() {
        val w = estado.widgets
        if (w.info(w.nuevo)?.configure == null) return estado.widgetListo(w.nuevo)
        runCatching { w.configurar(this, w.nuevo, CONFIGURAR) }.onFailure { android.util.Log.w("Bisel", "configurar widget", it); dejarWidget(); estado.avisar("PXPlay no ha abierto su lista", true) }
    }

    private fun dejarWidget() { estado.widgets.let { if (!it.repite) it.quitar(it.nuevo) } }

    @Deprecated("Android solo avisa por aquí de los widgets")
    override fun onActivityResult(peticion: Int, resultado: Int, datos: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(peticion, resultado, datos)
        if (peticion != CONFIGURAR) return
        // Si Android cerró Bisel mientras tanto, el número lo trae la respuesta.
        if (estado.widgets.nuevo == 0) estado.widgets.nuevo = datos?.getIntExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, 0) ?: 0
        if (estado.widgets.nuevo == 0) return
        if (resultado == RESULT_OK) estado.widgetListo(estado.widgets.nuevo) else dejarWidget()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        Arranque.empieza(this)
        Cierres.vigilar(this)
        super.onCreate(savedInstanceState)
        if (Arranque.seguro && savedInstanceState == null) estado.contarCierres()
        estado.verVideo = { estado.video = true }
        estado.pedirWidget = { i ->
            val w = estado.widgets
            w.nuevoDe = i
            w.repite = false
            w.nuevo = w.reservar()
            if (w.unir(w.nuevo, i)) configurarWidget()
            else unirWidget.launch(Intent(android.appwidget.AppWidgetManager.ACTION_APPWIDGET_BIND).putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, w.nuevo).putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, i.provider))
        }
        estado.repetirWidget = { id -> estado.widgets.nuevo = id; estado.widgets.repite = true; configurarWidget() }
        estado.revisarPantallas = ::asegurarSecundaria
        if (savedInstanceState == null && intent.hasCategory(Intent.CATEGORY_HOME)) estado.alEncender()
        estado.pedirAcceso = {
            val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.fromParts("package", packageName, null))
            runCatching { startActivity(intent) }.recoverCatching { startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
        }
        estado.pedirBluetooth = { requestPermissions(arrayOf(android.Manifest.permission.BLUETOOTH_CONNECT), 6) }
        estado.pedirAvisos = { if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 5) }
        pantallas.registerDisplayListener(alCambiar, null)
        pintar(true)
        estado.widgets.sitio = android.widget.FrameLayout(this).also { addContentView(it, ViewGroup.LayoutParams(1, 1)) }
    }

    override fun onRequestPermissionsResult(codigo: Int, permisos: Array<String>, dados: IntArray) {
        super.onRequestPermissionsResult(codigo, permisos, dados)
        if (codigo != 6) return
        estado.veBluetooth = Senales.puedeVerBluetooth(this)
        // Tras negarlo dos veces, Android ya no pregunta: hay que ir a sus ajustes.
        if (!estado.veBluetooth && !shouldShowRequestPermissionRationale(android.Manifest.permission.BLUETOOTH_CONNECT))
            runCatching { startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", packageName, null))) }
    }

    override fun onResume() {
        super.onResume()
        // Abierta desde la otra pantalla, Android la lleva allí: su sitio es la principal.
        if (miPantalla != Display.DEFAULT_DISPLAY) app.sistema.abrirPrincipal()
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
        if (id == null || !estado.doble) SecundariaActivity.actual?.finish() else if (SecundariaActivity.actual.let { it == null || it.isFinishing }) app.sistema.abrirSecundaria(id)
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
