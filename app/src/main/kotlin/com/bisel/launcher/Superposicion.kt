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
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.bisel.nucleo.Textos
import kotlin.math.ceil

enum class Encima(val nombre: String, val lema: String) {
    NO("No", "El juego se ve limpio."), FPS("Solo FPS", "Un número en una esquina."), LINEA("Una línea", "Los datos elegidos, en fila."), COLUMNA("Una columna", "Los datos elegidos, uno debajo de otro y con su nombre.")
}

enum class Rincon(val nombre: String, val gravedad: Int) {
    ARRIBA_IZQUIERDA("Arriba a la izquierda", Gravity.TOP or Gravity.START), ARRIBA("Arriba", Gravity.TOP or Gravity.CENTER_HORIZONTAL), ARRIBA_DERECHA("Arriba a la derecha", Gravity.TOP or Gravity.END),
    ABAJO_IZQUIERDA("Abajo a la izquierda", Gravity.BOTTOM or Gravity.START), ABAJO("Abajo", Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL), ABAJO_DERECHA("Abajo a la derecha", Gravity.BOTTOM or Gravity.END)
}

/** Los datos, dibujados sobre el juego. */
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
        // Aunque ese dato no se conozca aquí, tiene que verse algo que tocar para cambiarlo.
        val nuevas = datos.mapNotNull { d -> estado.medidor.texto(d)?.let { Textos.de(d.corto) to it } }.ifEmpty { listOf(Textos.de(datos.firstOrNull()?.corto ?: "FPS") to "–") }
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

/** Las opciones de los datos, sobre el propio juego. Se maneja con el dedo: los botones siguen siendo del juego. */
@SuppressLint("ViewConstructor")
private class PanelDatos(contexto: Context, private val estado: Estado, private val alCerrar: () -> Unit, private val alOcultar: () -> Unit) : LinearLayout(contexto) {
    private val u = resources.displayMetrics.density
    private val letra: Typeface = runCatching { resources.getFont(R.font.archivo) }.getOrDefault(Typeface.DEFAULT)
    private val color get() = 0xFF000000.toInt() or estado.ajustes.let { a -> if (a.acento == Acento.PROPIO) a.acentoPropio else a.acento.oscuro.toInt() and 0xFFFFFF }
    private fun dp(n: Int) = (n * u).toInt()
    private fun fondo(c: Int, r: Int) = GradientDrawable().apply { setColor(c); cornerRadius = r * u }

    init { orientation = VERTICAL; background = fondo(0xF2141416.toInt(), 18); setPadding(dp(16), dp(14), dp(16), dp(16)); pintar() }

    private fun texto(t: String, tam: Float = 15f, c: Int = 0xFFF5F5F2.toInt(), peso: Int = 600) = TextView(context).apply { text = Textos.de(t); textSize = tam; typeface = letra; fontVariationSettings = "'wght' $peso"; setTextColor(c); maxLines = 1 }

    private fun boton(t: String, puesto: Boolean = false, orden: () -> Unit) = texto(t, 14f, if (puesto) 0xFF0A0A0B.toInt() else 0xFFF5F5F2.toInt(), 650).apply {
        gravity = Gravity.CENTER; background = fondo(if (puesto) color else 0xFF2A2A2E.toInt(), 10); setPadding(dp(12), dp(9), dp(12), dp(9)); minWidth = dp(44)
        setOnClickListener { orden(); pintar() }
    }

    private fun renglon(nombre: String, valor: String, menos: () -> Unit, mas: () -> Unit) = addView(LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        addView(texto(nombre), LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        addView(boton("‹", orden = menos)); addView(texto(valor, 14f, color, 650).apply { gravity = Gravity.CENTER }, LayoutParams(dp(112), LayoutParams.WRAP_CONTENT)); addView(boton("›", orden = mas))
    }, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })

    private fun pintar() {
        removeAllViews()
        val a = estado.ajustes
        addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(texto("Datos sobre el juego", 17f, peso = 700), LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
            addView(boton("Cerrar") { alCerrar() })
        })
        val formas = Encima.entries.filter { it != Encima.NO }
        fun gira(p: Int) = estado.cambiar { copy(encima = formas[(formas.indexOf(encima) + p).mod(formas.size)]) }
        renglon("Forma", a.encima.nombre, { gira(-1) }, { gira(1) })
        renglon("Tamaño", "${a.encimaTamano} %", { estado.cambiar { copy(encimaTamano = (encimaTamano - 10).coerceIn(70, 200)) } }, { estado.cambiar { copy(encimaTamano = (encimaTamano + 10).coerceIn(70, 200)) } })
        renglon("Opacidad", if (a.encimaPlaca == 0) "No" else "${a.encimaPlaca} %", { estado.cambiar { copy(encimaPlaca = (encimaPlaca - 15).coerceIn(0, 100)) } }, { estado.cambiar { copy(encimaPlaca = (encimaPlaca + 15).coerceIn(0, 100)) } })
        if (a.encima != Encima.FPS) Dato.entries.filter { it in a.encimaDatos || estado.medidor.texto(it) != null }.chunked(5).forEach { fila ->
            addView(LinearLayout(context).apply {
                fila.forEach { d -> addView(boton(d.corto, d in a.encimaDatos) { estado.cambiar { copy(encimaDatos = if (d in encimaDatos) encimaDatos - d else encimaDatos + d) } }.apply { textSize = 12f; setPadding(dp(4), dp(9), dp(4), dp(9)) }, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(5) }) }
                repeat(5 - fila.size) { addView(View(context), LayoutParams(0, 1, 1f).apply { marginEnd = dp(5) }) }
            }, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })
        }
        addView(LinearLayout(context).apply {
            fun pon(v: View) = addView(v, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) })
            if (estado.doble) pon(boton("Otra pantalla") { estado.cambiar { copy(encimaOtra = !encimaOtra) }; alCerrar() })
            pon(boton(if (a.encimaTocable) "Fijar" else "Soltar", !a.encimaTocable) { estado.cambiar { copy(encimaTocable = !encimaTocable) } })
            pon(boton("Ocultar") { alOcultar() })
        }, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) })
        addView(texto("Arrastra los datos para moverlos. Fijados, los toques pasan al juego.", 12f, 0xB3F5F5F2.toInt(), 450).apply { maxLines = 2 }, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) })
    }

    override fun onTouchEvent(e: MotionEvent): Boolean { if (e.action == MotionEvent.ACTION_OUTSIDE) alCerrar(); return true }
}

/** Mantiene los datos sobre el juego mientras dura la partida. */
class ServicioSuperposicion : Service() {
    private val estado get() = (application as BiselApp).estado
    private var vista: VistaDatos? = null
    private var panel: PanelDatos? = null
    private var gestor: WindowManager? = null
    private var puesta: List<Any>? = null
    private var cerradoEn = 0L
    private val reloj = Handler(Looper.getMainLooper())
    private val pulso = object : Runnable {
        override fun run() {
            // La partida se da por terminada cuando Bisel vuelve a verse o se cierra el juego.
            if (estado.sesion == null || estado.ajustes.encima == Encima.NO) return stopSelf()
            if (puesta != comoVa()) poner()
            vista?.actualizar()
            reloj.postDelayed(this, if (panel != null) 250 else 1_000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun orden(que: String) = PendingIntent.getService(this, que.hashCode(), Intent(this, ServicioSuperposicion::class.java).setAction(que), PendingIntent.FLAG_IMMUTABLE)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            OCULTAR -> { stopSelf(); return START_NOT_STICKY }
            AJUSTAR -> if (vista != null) { abrirPanel(); return START_NOT_STICKY }
        }
        val avisos = getSystemService(NotificationManager::class.java)
        avisos.createNotificationChannel(NotificationChannel("juego", Textos.de("Datos sobre el juego"), NotificationManager.IMPORTANCE_MIN))
        val aviso = Notification.Builder(this, "juego").setSmallIcon(R.drawable.icono_mono).setContentTitle(Textos.de("Datos sobre el juego")).setContentText(Textos.de("Toca para elegir qué se ve y dónde")).setContentIntent(orden(AJUSTAR)).setOngoing(true)
            .addAction(Notification.Action.Builder(null, Textos.de("Ocultar"), orden(OCULTAR)).build()).build()
        runCatching { startForeground(2, aviso, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) }.onFailure { stopSelf(); return START_NOT_STICKY }
        val s = estado.sesion
        if (s == null || !Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
        poner()
        estado.medidor.mirar("encima", s.paquete)
        reloj.removeCallbacks(pulso)
        reloj.post(pulso)
        return START_NOT_STICKY
    }

    /** Lo que obliga a recolocar la ventana cuando cambia. */
    private fun comoVa(): List<Any> = estado.ajustes.let { a -> listOf(donde(), a.encimaRincon, a.encimaSitio, a.encimaTocable) }

    private fun donde(): Int {
        val s = estado.sesion ?: return 0
        val otra = if (s.pantalla == android.view.Display.DEFAULT_DISPLAY) estado.segunda else android.view.Display.DEFAULT_DISPLAY
        return if (estado.ajustes.encimaOtra && estado.doble && otra != null) otra else s.pantalla
    }

    private fun ventana(toca: Boolean, fuera: Boolean = false) = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or (if (toca) WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) or (if (fuera) WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH else 0) or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or if (toca) 0 else WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT
    ).apply { layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS }

    private fun poner() {
        quitar()
        val a = estado.ajustes
        val pantalla = getSystemService(DisplayManager::class.java).getDisplay(donde()) ?: return
        puesta = comoVa()
        val c = createWindowContext(pantalla, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
        val v = VistaDatos(c, estado)
        val w = c.getSystemService(WindowManager::class.java)
        val p = ventana(a.encimaTocable).apply {
            title = "Datos de Bisel"
            if (a.encimaSitio.size == 2) {
                val b = w.currentWindowMetrics.bounds
                gravity = Gravity.TOP or Gravity.START
                x = b.width() * a.encimaSitio[0] / 1000
                y = b.height() * a.encimaSitio[1] / 1000
            } else {
                gravity = a.encimaRincon.gravedad
                val m = (10 * c.resources.displayMetrics.density).toInt()
                x = if (gravity and Gravity.HORIZONTAL_GRAVITY_MASK == Gravity.CENTER_HORIZONTAL) 0 else m
                y = m
            }
        }
        if (a.encimaTocable) v.setOnTouchListener(Arrastre(v, w, p))
        runCatching {
            v.actualizar()
            w.addView(v, p)
            gestor = w
            vista = v
        }.onFailure { stopSelf() }
    }

    /** Un toque abre las opciones; arrastrando, los datos cambian de sitio. */
    private inner class Arrastre(private val v: View, private val w: WindowManager, private val p: WindowManager.LayoutParams) : View.OnTouchListener {
        private var x0 = 0f; private var y0 = 0f; private var px = 0; private var py = 0; private var mueve = false
        private val margen = android.view.ViewConfiguration.get(v.context).scaledTouchSlop

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouch(q: View, e: MotionEvent): Boolean {
            val b = w.currentWindowMetrics.bounds
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val aqui = IntArray(2).also(v::getLocationOnScreen)
                    x0 = e.rawX; y0 = e.rawY; px = aqui[0]; py = aqui[1]; mueve = false
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!mueve && maxOf(kotlin.math.abs(e.rawX - x0), kotlin.math.abs(e.rawY - y0)) < margen) return true
                    mueve = true
                    p.gravity = Gravity.TOP or Gravity.START
                    p.x = (px + e.rawX - x0).toInt().coerceIn(0, (b.width() - v.width).coerceAtLeast(0))
                    p.y = (py + e.rawY - y0).toInt().coerceIn(0, (b.height() - v.height).coerceAtLeast(0))
                    runCatching { w.updateViewLayout(v, p) }
                }
                MotionEvent.ACTION_UP -> if (mueve) {
                    estado.cambiar { copy(encimaSitio = listOf(p.x * 1000 / b.width().coerceAtLeast(1), p.y * 1000 / b.height().coerceAtLeast(1))) }
                    puesta = comoVa()
                } else if (panel != null) cerrarPanel() else if (android.os.SystemClock.uptimeMillis() - cerradoEn > 400) abrirPanel()
            }
            return true
        }
    }

    private fun abrirPanel() {
        cerrarPanel()
        val pantalla = getSystemService(DisplayManager::class.java).getDisplay(donde()) ?: return
        val c = createWindowContext(pantalla, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
        val w = c.getSystemService(WindowManager::class.java)
        val v = PanelDatos(c, estado, ::cerrarPanel) { cerrarPanel(); stopSelf() }
        val b = w.currentWindowMetrics.bounds
        runCatching {
            w.addView(v, ventana(true, true).apply { title = "Opciones de los datos"; gravity = Gravity.CENTER; width = minOf((420 * c.resources.displayMetrics.density).toInt(), b.width() * 94 / 100) })
            panel = v
            reloj.removeCallbacks(pulso); reloj.post(pulso)
        }
    }

    private fun cerrarPanel() { panel?.let { v -> runCatching { v.context.getSystemService(WindowManager::class.java).removeView(v) } }; if (panel != null) cerradoEn = android.os.SystemClock.uptimeMillis(); panel = null }

    private fun quitar() { vista?.let { v -> runCatching { gestor?.removeView(v) } }; vista = null }

    override fun onDestroy() {
        reloj.removeCallbacks(pulso)
        cerrarPanel()
        quitar()
        estado.medidor.dejar("encima")
        super.onDestroy()
    }

    companion object {
        private const val OCULTAR = "ocultar"
        private const val AJUSTAR = "ajustar"
        fun empezar(c: Context) { runCatching { c.startForegroundService(Intent(c, ServicioSuperposicion::class.java)) } }
        fun parar(c: Context) { c.stopService(Intent(c, ServicioSuperposicion::class.java)) }
    }
}
