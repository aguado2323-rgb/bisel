package com.bisel.launcher

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import kotlin.math.ceil

enum class Encima(val nombre: String, val lema: String) {
    NO("No", "El juego se ve limpio."), FPS("Solo FPS", "Un número en una esquina."), LINEA("Una línea", "Los datos elegidos, en fila."), COLUMNA("Una columna", "Los datos elegidos, uno debajo de otro y con su nombre.")
}

enum class Rincon(val nombre: String, val gravedad: Int) {
    ARRIBA_IZQUIERDA("Arriba a la izquierda", Gravity.TOP or Gravity.START), ARRIBA("Arriba", Gravity.TOP or Gravity.CENTER_HORIZONTAL), ARRIBA_DERECHA("Arriba a la derecha", Gravity.TOP or Gravity.END),
    ABAJO_IZQUIERDA("Abajo a la izquierda", Gravity.BOTTOM or Gravity.START), ABAJO("Abajo", Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL), ABAJO_DERECHA("Abajo a la derecha", Gravity.BOTTOM or Gravity.END)
}

/** Los datos, dibujados sobre el juego. No recibe toques ni botones: el juego no se entera. */
@SuppressLint("ViewConstructor")
private class VistaDatos(contexto: Context, private val estado: Estado) : View(contexto) {
    private val u = resources.displayMetrics.density
    private val letra: Typeface = runCatching { resources.getFont(R.font.archivo) }.getOrDefault(Typeface.DEFAULT_BOLD)
    private val valor = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = letra; fontVariationSettings = "'wght' 650, 'wdth' 92"; fontFeatureSettings = "tnum"; color = 0xFFF5F5F2.toInt() }
    private val nombre = Paint(valor).apply { fontVariationSettings = "'wght' 600, 'wdth' 92" }
    private val placa = Paint(Paint.ANTI_ALIAS_FLAG)

    private var filas: List<Pair<String, String>> = emptyList()
    private var trazo: List<Float> = emptyList()
    private val linea = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND }
    private val camino = android.graphics.Path()
    private val anchoTrazo get() = valor.textSize * 7f
    private val altoTrazo get() = valor.textSize * 1.9f

    fun actualizar() {
        val a = estado.ajustes
        val tam = 16f * u * a.encimaTamano / 100f
        valor.textSize = tam
        nombre.textSize = tam * .82f
        nombre.color = 0xFF000000.toInt() or (if (a.acento == Acento.PROPIO) a.acentoPropio else a.acento.oscuro.toInt() and 0xFFFFFF)
        // Sin placa, una sombra corta para que se lea sobre cualquier imagen.
        val sombra = if (a.encimaPlaca == 0) tam * .22f else 0f
        valor.setShadowLayer(sombra, 0f, 0f, Color.BLACK)
        nombre.setShadowLayer(sombra, 0f, 0f, Color.BLACK)
        placa.color = Color.argb(a.encimaPlaca * 255 / 100, 0, 0, 0)
        val datos = if (a.encima == Encima.FPS) listOf(Dato.FPS) else Dato.entries.filter { it in a.encimaDatos }
        val nuevas = datos.mapNotNull { d -> estado.medidor.texto(d)?.let { d.corto to it } }
        trazo = if (a.encimaGrafica && a.encima != Encima.FPS) estado.medidor.trazo else emptyList()
        val cambiaTamano = nuevas.map { it.second.length } != filas.map { it.second.length } || nuevas.size != filas.size || (trazo.size > 1) != conTrazo
        conTrazo = trazo.size > 1
        filas = nuevas
        if (cambiaTamano || !isLaidOut) requestLayout()
        invalidate()
    }

    private var conTrazo = false

    /** Tiempo entre fotogramas: una línea recta va fluida y cada pico es un tirón. La raya fina marca 60 por segundo. */
    private fun dibujarTrazo(c: Canvas, x: Float, y: Float, w: Float, h: Float) {
        val techo = maxOf(40f, trazo.max())
        fun alto(ms: Float) = y + h - (ms / techo * h).coerceIn(0f, h)
        linea.strokeWidth = u * .8f
        linea.color = 0x55FFFFFF
        alto(16.7f).let { c.drawLine(x, it, x + w, it, linea) }
        camino.rewind()
        trazo.forEachIndexed { i, ms -> val px = x + w * i / (trazo.size - 1); if (i == 0) camino.moveTo(px, alto(ms)) else camino.lineTo(px, alto(ms)) }
        linea.strokeWidth = u * 1.6f
        linea.color = nombre.color
        c.drawPath(camino, linea)
    }

    private val enColumna get() = estado.ajustes.encima == Encima.COLUMNA
    private val margen get() = valor.textSize * .62f
    private val alto get() = valor.textSize * 1.42f
    private val anchoNombre get() = filas.maxOfOrNull { nombre.measureText(it.first) } ?: 0f

    private fun ancho(f: Pair<String, String>) = valor.measureText(f.second) + if (f.first.isEmpty()) 0f else nombre.measureText(f.first) + valor.textSize * .35f

    override fun onMeasure(w: Int, h: Int) {
        if (filas.isEmpty()) return setMeasuredDimension(0, 0)
        val grafica = trazo.size > 1
        val a = if (enColumna) maxOf(anchoNombre + valor.textSize * .8f + filas.maxOf { valor.measureText(it.second) }, if (grafica) anchoTrazo else 0f)
        else filas.sumOf { ancho(it).toDouble() }.toFloat() + valor.textSize * .95f * (filas.size - 1) + if (grafica) anchoTrazo + valor.textSize else 0f
        setMeasuredDimension(ceil(a + margen * 2).toInt(), ceil(if (enColumna) alto * filas.size + margen * .7f + (if (grafica) altoTrazo + margen * .5f else 0f) else alto + margen * .35f).toInt())
    }

    override fun onDraw(c: Canvas) {
        if (filas.isEmpty()) return
        val r = valor.textSize * .5f
        if (placa.alpha > 0) c.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), r, r, placa)
        val arriba = if (enColumna) margen * .35f else margen * .175f
        if (enColumna) filas.forEachIndexed { i, (n, v) ->
            val y = arriba + alto * i + alto * .72f
            c.drawText(n, margen, y - valor.textSize * .03f, nombre)
            c.drawText(v, width - margen - valor.measureText(v), y, valor)
            if (conTrazo && i == filas.lastIndex) dibujarTrazo(c, margen, arriba + alto * filas.size + margen * .35f, width - margen * 2, altoTrazo - margen * .35f)
        } else {
            var x = margen
            val y = arriba + alto * .72f
            filas.forEach { f ->
                c.drawText(f.second, x, y, valor)
                x += valor.measureText(f.second)
                if (f.first.isNotEmpty()) { c.drawText(f.first, x + valor.textSize * .35f, y - valor.textSize * .03f, nombre); x += valor.textSize * .35f + nombre.measureText(f.first) }
                x += valor.textSize * .95f
            }
            if (conTrazo) dibujarTrazo(c, x, height * .16f, anchoTrazo, height * .68f)
        }
    }
}

/** Mantiene los datos sobre el juego mientras dura la partida. */
class ServicioSuperposicion : Service() {
    private val estado get() = (application as BiselApp).estado
    private var vista: VistaDatos? = null
    private var gestor: WindowManager? = null
    private val reloj = Handler(Looper.getMainLooper())
    private val pulso = object : Runnable {
        override fun run() {
            // La partida se da por terminada cuando Bisel vuelve a verse o se cierra el juego.
            if (estado.sesion == null || estado.ajustes.encima == Encima.NO) return stopSelf()
            vista?.actualizar()
            reloj.postDelayed(this, 1_000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val avisos = getSystemService(NotificationManager::class.java)
        avisos.createNotificationChannel(NotificationChannel("juego", "Datos sobre el juego", NotificationManager.IMPORTANCE_MIN))
        val volver = PendingIntent.getActivity(this, 0, Intent(this, PrincipalActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val aviso = Notification.Builder(this, "juego").setSmallIcon(R.drawable.icono_mono).setContentTitle("Midiendo el juego").setContentIntent(volver).setOngoing(true).build()
        runCatching { startForeground(2, aviso, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) }.onFailure { stopSelf(); return START_NOT_STICKY }
        val s = estado.sesion
        if (s == null || !Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
        poner(s.pantalla)
        estado.medidor.mirar("encima", s.paquete)
        reloj.removeCallbacks(pulso)
        reloj.post(pulso)
        return START_NOT_STICKY
    }

    private fun poner(pantalla: Int) {
        quitar()
        val donde = getSystemService(DisplayManager::class.java).getDisplay(pantalla) ?: return
        val c = createWindowContext(donde, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
        val v = VistaDatos(c, estado)
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = estado.ajustes.encimaRincon.gravedad
            val m = (10 * c.resources.displayMetrics.density).toInt()
            x = if (gravity and Gravity.HORIZONTAL_GRAVITY_MASK == Gravity.CENTER_HORIZONTAL) 0 else m
            y = m
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            title = "Datos de Bisel"
        }
        runCatching {
            val w = c.getSystemService(WindowManager::class.java)
            v.actualizar()
            w.addView(v, p)
            gestor = w
            vista = v
        }.onFailure { stopSelf() }
    }

    private fun quitar() { vista?.let { v -> runCatching { gestor?.removeView(v) } }; vista = null }

    override fun onDestroy() {
        reloj.removeCallbacks(pulso)
        quitar()
        estado.medidor.dejar("encima")
        super.onDestroy()
    }

    companion object {
        fun empezar(c: Context) { runCatching { c.startForegroundService(Intent(c, ServicioSuperposicion::class.java)) } }
        fun parar(c: Context) { c.stopService(Intent(c, ServicioSuperposicion::class.java)) }
    }
}
