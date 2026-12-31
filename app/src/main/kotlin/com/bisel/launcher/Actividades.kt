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
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.Display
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
import com.bisel.launcher.navegacion.Mando
import com.bisel.launcher.navegacion.RelojAndroid
import com.bisel.launcher.navegacion.ejes
import com.bisel.launcher.navegacion.pulsada
import com.bisel.launcher.preferencias.Almacen
import com.bisel.launcher.preferencias.Secretos
import com.bisel.launcher.respuesta.Altavoz
import com.bisel.launcher.respuesta.Vibrador
import com.bisel.launcher.sesiones.Sincronia
import com.bisel.launcher.sesiones.SitioAndroid
import com.bisel.launcher.ui.Pantalla
import com.bisel.nucleo.Emuladores
import com.bisel.nucleo.Temporales
import com.bisel.nucleo.respuesta.Accion
import com.bisel.nucleo.respuesta.Emisor
import com.bisel.nucleo.respuesta.Mezclador
import com.bisel.nucleo.respuesta.Paso
import com.bisel.nucleo.respuesta.Pulsador
import com.bisel.nucleo.respuesta.Sonido
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.launch

class BiselApp : Application(), coil.ImageLoaderFactory {
    /** Wikimedia rechaza las peticiones que no dicen de qué programa vienen. */
    override fun newImageLoader() = coil.ImageLoader.Builder(this).okHttpClient {
        okhttp3.OkHttpClient.Builder().addInterceptor { c -> c.proceed(c.request().newBuilder().header("User-Agent", com.bisel.nucleo.Red.agente).build()) }.build()
    }.build()

    lateinit var sistema: Sistema
        private set
    lateinit var estado: Estado
        private set
    lateinit var mando: Mando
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
        estado.recomendados = Emuladores.leerRecomendados(json, false)
        estado.recomendadosDoble = Emuladores.leerRecomendados(json, true)
        mando = Mando(estado, RelojAndroid)
        estado.descargas = Descargas(ambito, { cuentas.deRomm }, temporales, ServicioDescargas.vigia(this), alTerminar = { estado.avisar("${it.titulo} ya está en la consola"); estado.completado() }, alAcabar = { estado.escanear(Estado.Motivo.CALLADA) })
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

/** Sonidos y vibración de la interfaz: une lo que pasa en Estado con lo que deciden el Mezclador y el Pulsador, y con el Altavoz y el Vibrador. */
object Sonidos {
    private const val TRAZA = "BiselSonido"
    private const val TRAS_ARRANCAR = 700L

    /** Sonidos de un tema de Cocoon que Bisel sabe usar, con sus nombres. */
    val nombres = setOf("navigate", "select", "back", "error", "folder_open")

    fun preparar(contexto: Context, estado: Estado) {
        val aparte = Executors.newSingleThreadScheduledExecutor()
        val altavoz = Altavoz(contexto, aparte) { Log.w(TRAZA, "No se ha podido cargar $it") }
        val vibrador = Vibrador(contexto)
        val pulsador by lazy { Pulsador(vibrador.capacidades) }
        // Recién encendida la consola puede tocar el vídeo de bienvenida, que suena desde el principio.
        if (estado.ajustes.bienvenida == Bienvenida.SONIDO && SystemClock.elapsedRealtime() < Estado.TRAS_ENCENDER) altavoz.prepararBienvenida()
        // Leer las muestras a la vez que se dibuja la primera pantalla la retrasa. Antes de verla nadie pulsa nada.
        aparte.schedule({
            altavoz.leerImportados(estado.sonidosDelTema.carpeta, nombres)
            altavoz.preparar()
            pulsador
        }, TRAS_ARRANCAR, TimeUnit.MILLISECONDS)
        estado.alCambiarSonidos = { altavoz.leerImportados(estado.sonidosDelTema.carpeta, nombres) }
        estado.sinBienvenida = { altavoz.falta(Sonido.BIENVENIDA) }
        estado.comoSuena = altavoz::comoSuena
        estado.alCallar = { altavoz.calla(); vibrador.calla() }
        val mezclador = Mezclador()
        val emisor = Emisor(SystemClock::uptimeMillis) { s ->
            val voz = mezclador.decide(s, estado.ajustes.volumenInterfaz, altavoz.importados)
            val origen = voz?.let(altavoz::suena)
            // Para medir la cadencia en la consola: adb shell setprop log.tag.BiselSonido DEBUG
            if (Log.isLoggable(TRAZA, Log.DEBUG)) Log.d(TRAZA, "foco=${s.cuando} despacho=${SystemClock.uptimeMillis()} ${s.accion} ${s.paso} ${mezclador.motivo} ${voz?.sonido ?: "-"} ${origen ?: "-"}")
            // La vibración lleva su propia cuenta: que algo no suene no impide que se note.
            val golpe = estado.ajustes.let { pulsador.decide(s, it.vibracion, it.intensidad, it.vibrarAlNavegar) }
            golpe?.let(vibrador::vibra)
            if (golpe != null && Log.isLoggable(TRAZA, Log.DEBUG)) Log.d(TRAZA, "vibra ${s.accion} ${s.paso} $golpe")
        }
        estado.enUnaPulsacion = { emisor.pulsacion(orden = it) }
        estado.alTocar = { t, repetida -> emisor.emite(Accion.valueOf(t.name), if (repetida) Paso.MANTENIDA else if (estado.rumbo.paso == Paso.RAFAGA) Paso.RAFAGA else Paso.TOQUE) }
    }
}

abstract class Base : ComponentActivity() {
    protected val app get() = application as BiselApp
    protected val estado get() = app.estado

    private companion object { val DE_VOLUMEN = setOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE) }

    protected val miPantalla: Int get() = display?.displayId ?: Display.DEFAULT_DISPLAY

    override fun dispatchKeyEvent(event: KeyEvent): Boolean = if (estado.apagada && event.keyCode !in DE_VOLUMEN) { if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) estado.ponerLuz(Estado.Luz.NORMAL); true } else app.mando.tecla(event.pulsada()) || super.dispatchKeyEvent(event)

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (!estado.apagada) event.ejes()?.let(app.mando::ejes)
        return super.dispatchGenericMotionEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // La ventana nace con transparencia y ya no cambia. Si se declara opaca y se vuelve transparente después, Android
        // da por hecho que cada fotograma la tapa entera y no la borra: lo anterior se queda pintado debajo.
        window.setFormat(PixelFormat.TRANSLUCENT)
        super.onCreate(savedInstanceState)
        Consumo.ventanas += window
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
        // Una página web se lo puede quedar, para escribir en ella. Al soltarlo vuelve aquí, y no a quien se trague esa pulsación.
        window.decorView.viewTreeObserver.addOnGlobalFocusChangeListener { _, _ -> ancla.post { if (!ancla.isFocused && (estado.vista !is Vista.Navegar || currentFocus !is android.webkit.WebView)) ancla.requestFocus() } }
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
        ReceptorActualizado.yaAbierta = true
        ocultarBarras()
        estado.alVolver(miPantalla)
        if (miPantalla == Display.DEFAULT_DISPLAY) estado.alVolverDelCliente()
    }

    override fun onPause() {
        app.mando.perderFoco()
        estado.alSalir(miPantalla)
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) return app.mando.perderFoco()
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
        // El aviso puede tardar varios segundos. Si Bisel ya se ha abierto, volver a abrirlo taparía el juego que se acabe de lanzar.
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED || yaAbierta) return
        val abrir = Intent(contexto, PrincipalActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { contexto.startActivity(abrir) }
    }

    companion object {
        /** Bisel ya se ha visto desde que arrancó este proceso. Actualizarse siempre empieza uno nuevo. */
        var yaAbierta = false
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
        estado.verVideo = estado::verBienvenida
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
