package com.bisel.launcher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.net.Uri
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.util.Log
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.RemoteViews
import android.widget.TextView
import androidx.compose.runtime.mutableStateMapOf
import com.bisel.nucleo.Anfitrion
import com.bisel.nucleo.Arte
import com.bisel.nucleo.Emuladores
import com.bisel.nucleo.EntradaStreaming
import com.bisel.nucleo.EstadoEquipo
import com.bisel.nucleo.InfoAnfitrion
import com.bisel.nucleo.JuegosPc
import com.bisel.nucleo.Romm
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** Una casilla de PC, Streaming o PS5 que no es un juego ni una app: un aparato o algo que hacer. */
class FichaAparato(
    val id: String, val titulo: String, val detalle: String, /** Nulo: sin dibujo. */ val icono: Icono?, /** Nulo: no es un aparato. */ val estado: EstadoEquipo? = null, val verbo: String = "Abrir",
    /** Página con lo demás que se puede hacer. */ val pagina: Vista? = null, /** De quién son las imágenes que se le hayan puesto. */ val clave: String = "", val orden: () -> Unit
)

/** Lo último que se sabe de un aparato. */
data class Vivo(val estado: EstadoEquipo, val juego: String? = null)

/** Encontrar en la red los PC preparados para el streaming. */
object Busca {
    private fun redes(): List<Inet4Address> = runCatching {
        NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback }.flatMap { it.inetAddresses.toList() }.filterIsInstance<Inet4Address>().filter { it.isSiteLocalAddress }
    }.getOrDefault(emptyList())

    /** Dirección de difusión de cada red, por si el router no reparte la general. */
    fun difusion(): List<String> = redes().map { it.hostAddress!!.substringBeforeLast('.') + ".255" }.distinct()

    private suspend fun anunciados(contexto: Context): List<Pair<String, Int>> = withContext(Dispatchers.Main) {
        val halladas = java.util.concurrent.ConcurrentHashMap<String, Int>()
        val nsd = contexto.getSystemService(NsdManager::class.java)
        // Android 13 solo resuelve uno a la vez: los demás esperan su turno.
        val cola = ArrayDeque<NsdServiceInfo>()
        var ocupado = false
        fun siguiente() {
            val s = cola.removeFirstOrNull() ?: return run { ocupado = false }
            ocupado = true
            runCatching {
                @Suppress("DEPRECATION")
                nsd.resolveService(s, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(s: NsdServiceInfo?, e: Int) = synchronized(cola) { siguiente() }
                    override fun onServiceResolved(r: NsdServiceInfo) { (r.host as? Inet4Address)?.hostAddress?.let { halladas[it] = r.port }; synchronized(cola) { siguiente() } }
                })
            }.onFailure { siguiente() }
        }
        val oye = object : NsdManager.DiscoveryListener {
            override fun onStartDiscoveryFailed(t: String?, e: Int) {}
            override fun onStopDiscoveryFailed(t: String?, e: Int) {}
            override fun onDiscoveryStarted(t: String?) {}
            override fun onDiscoveryStopped(t: String?) {}
            override fun onServiceLost(s: NsdServiceInfo?) {}
            override fun onServiceFound(s: NsdServiceInfo) = synchronized(cola) { cola.addLast(s); if (!ocupado) siguiente() }
        }
        if (runCatching { nsd.discoverServices("_nvstream._tcp", NsdManager.PROTOCOL_DNS_SD, oye) }.isFailure) return@withContext emptyList()
        delay(3_000)
        runCatching { nsd.stopServiceDiscovery(oye) }
        halladas.toList()
    }

    /** Primero se escucha a los que se anuncian. Si no hay ninguno, se pregunta dirección por dirección. */
    suspend fun pcs(contexto: Context): List<Pair<String, InfoAnfitrion>> {
        val a = anunciados(contexto).mapNotNull { (d, p) -> withContext(Dispatchers.IO) { Anfitrion.info(d, p) }?.let { d to it } }
        if (a.isNotEmpty()) return a.distinctBy { it.second.uuid }
        val turno = Semaphore(48)
        return coroutineScope {
            redes().map { it.hostAddress!! }.distinct().flatMap { mia -> (1..254).map { mia.substringBeforeLast('.') + ".$it" }.filter { it != mia } }.distinct().map { d ->
                async(Dispatchers.IO) { turno.withPermit { Anfitrion.info(d)?.let { d to it } } }
            }.awaitAll().filterNotNull().distinctBy { it.second.uuid }
        }
    }
}

/** Los archivos que GameNative y DroidDeck escriben para los frontends, y los que escribe Bisel. */
object Exportados {
    private val propias = JuegosPc.extensiones

    /** Carpetas con juegos exportados en cualquier sitio del almacenamiento, sin entrar en las de las apps. */
    fun buscar(volumenes: List<File>): List<File> = volumenes.flatMap { v ->
        v.walkTopDown().maxDepth(6).onEnter { d -> !d.name.startsWith('.') && d != File(v, "Android") && d.name !in setOf("DCIM", "Pictures", "Movies", "Music") }
            .filter { it.isFile && it.extension.lowercase() in propias && it.length() in 1..16_384 }.mapNotNull { it.parentFile }.distinct().toList()
    }

    /**
     * Escribe un archivo por cada juego del PC y quita los que ya no estén. Los que haya exportado Nightjar no se tocan
     * ni se repiten. Devuelve cuántos juegos hay.
     */
    fun escribir(raiz: File, q: EquipoGuardado, apps: List<com.bisel.nucleo.AppAnfitrion>, yaHay: List<File>): Int {
        val carpeta = File(raiz, "streaming").apply { mkdirs() }
        val juegos = apps.filter { !it.auxiliar }.map { EntradaStreaming(q.uuid, q.nombre, it.nombre, it.id, it.uuid, true) }
        val puestos = (yaHay + carpeta.listFiles().orEmpty()).filter { it.extension.equals("art", true) }.distinctBy { it.path }.mapNotNull { f -> runCatching { EntradaStreaming.leer(f.readText()) }.getOrNull()?.let { f to it } }
        puestos.filter { (_, e) -> e.deBisel && e.equipo.equals(q.uuid, true) && juegos.none { it.mismaApp(e) } }.forEach { (f, _) -> f.delete() }
        juegos.filter { j -> puestos.none { (_, e) -> e.mismaApp(j) } }.forEach { j ->
            val nombre = Romm.nombreSeguro(j.app.replace('/', ' ').replace('\\', ' '))
            val f = File(carpeta, "$nombre.art").let { if (it.exists()) File(carpeta, "$nombre (${Romm.nombreSeguro(q.nombre)}).art") else it }
            f.writeText(j.texto())
        }
        return juegos.size
    }

    /** Guarda juegos sueltos, los de los accesos directos. Devuelve cuántos no estaban. */
    fun anadir(raiz: File, juegos: List<EntradaStreaming>, yaHay: List<File>): Int {
        val carpeta = File(raiz, "streaming").apply { mkdirs() }
        val puestos = (yaHay + carpeta.listFiles().orEmpty()).filter { it.extension.equals("art", true) }.distinctBy { it.path }.mapNotNull { f -> runCatching { EntradaStreaming.leer(f.readText()) }.getOrNull() }.toMutableList()
        var nuevos = 0
        juegos.forEach { j ->
            if (puestos.any { it.mismaApp(j) }) return@forEach
            val nombre = Romm.nombreSeguro(j.app.replace('/', ' ').replace('\\', ' '))
            // El mismo juego en dos PC son dos archivos.
            val f = generateSequence(1) { it + 1 }.map { n -> File(carpeta, if (n == 1) "$nombre.art" else "$nombre ($n).art") }.first { !it.exists() }
            f.writeText(j.texto())
            puestos += j
            nuevos++
        }
        return nuevos
    }

    /** Los juegos que otra app ofrece como accesos directos. Android solo los deja ver a la pantalla de inicio. */
    fun accesos(contexto: Context, paquetes: List<String>): List<EntradaStreaming> {
        val l = contexto.getSystemService(LauncherApps::class.java)
        if (!l.hasShortcutHostPermission()) return emptyList()
        return paquetes.flatMap { p ->
            val pregunta = LauncherApps.ShortcutQuery().setPackage(p).setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
            runCatching { l.getShortcuts(pregunta, android.os.Process.myUserHandle()) }.getOrNull().orEmpty().mapNotNull { com.bisel.nucleo.AccesoStreaming.leer(it.id, it.shortLabel?.toString().orEmpty()) }
        }
    }

    /** La carátula de un juego suelto, si el cliente de streaming la tiene. */
    fun caratula(contexto: Context, e: EntradaStreaming, clientes: List<String>) {
        val f = File(Biblioteca.publica, "media/pc/${Arte.PORTADA.carpeta}/${Romm.nombreSeguro(e.app.replace('/', ' ').replace('\\', ' '))}.png")
        if (f.exists()) return
        clientes.firstNotNullOfOrNull { p ->
            listOfNotNull(e.uuid, e.id).firstNotNullOfOrNull { id ->
                val u = Uri.Builder().scheme("content").authority("poster.$p").appendPath("boxart").appendPath(e.equipo).appendPath(id).build()
                runCatching { contexto.contentResolver.openInputStream(u)?.use { it.readBytes() } }.getOrNull()?.takeIf { it.size > 2_000 }
            }
        }?.let { f.parentFile?.mkdirs(); f.writeBytes(it) }
    }

    /** Las carátulas que ya tiene guardadas el cliente de streaming. */
    fun caratulas(contexto: Context, q: EquipoGuardado, apps: List<com.bisel.nucleo.AppAnfitrion>, clientes: List<String>) {
        apps.filter { it.id != null && !it.auxiliar }.forEach { a ->
            val nombre = Romm.nombreSeguro(a.nombre.replace('/', ' ').replace('\\', ' '))
            val f = File(Biblioteca.publica, "media/pc/${Arte.PORTADA.carpeta}/$nombre.png")
            if (f.exists()) return@forEach
            clientes.firstNotNullOfOrNull { p ->
                runCatching { contexto.contentResolver.openInputStream(Uri.parse("content://poster.$p/boxart/${q.uuid}/${a.id}"))?.use { it.readBytes() } }.getOrNull()?.takeIf { it.size > 2_000 }
            }?.let { f.parentFile?.mkdirs(); f.writeBytes(it) }
        }
    }

    /** Donde Bisel deja los suyos. Dentro de la carpeta de otra consola no se leerían. */
    fun raiz(a: Ajustes): File = a.raices.map(::File).firstOrNull { r -> com.bisel.nucleo.Consolas.porCarpeta(r.name).let { it == null || it.id == "pc" } } ?: File(Environment.getExternalStorageDirectory(), "ROMs")
}

/** Una parte de un widget que se puede pulsar. */
class ParteWidget(val texto: String, val marco: android.graphics.Rect, val pulsar: () -> Boolean)

/**
 * Widgets de otras apps usados como accesos. PXPlay pone así cada consola y cada juego: Bisel los tiene colgados sin que
 * se vean, guarda una foto de cada uno y, al abrir el juego, pulsa en él.
 */
class Widgets(private val app: Context) {
    enum class Pulsado { SI, VACIO, NO_EXISTE }

    companion object {
        /** Cómo se ve cada widget, por su número. */
        val fotos = mutableStateMapOf<Int, File>()
        private val jugar = Regex("""\b(play|jugar|start|iniciar|launch|connect|conectar|stream|transmitir)\b""", RegexOption.IGNORE_CASE)
        private val otraCosa = Regex("""\b(wake|despertar|activar|standby|reposo|rest|refresh|actualizar|settings|ajustes|configur\w*)\b""", RegexOption.IGNORE_CASE)
        private val relleno = Regex("""widget|loading|cargando|pxplay|psplay|^\W*$""", RegexOption.IGNORE_CASE)
    }

    private inner class Colgado(c: Context) : AppWidgetHostView(c) {
        override fun updateAppWidget(vistas: RemoteViews?) { super.updateAppWidget(vistas); if (appWidgetId > 0) mirar(appWidgetId) }
    }

    private val host = object : AppWidgetHost(app, 1977) {
        override fun onCreateView(c: Context, id: Int, i: AppWidgetProviderInfo?): AppWidgetHostView = Colgado(c)
    }
    private val gestor get() = AppWidgetManager.getInstance(app)
    private val carpeta = File(app.filesDir, "widgets").apply { mkdirs() }
    private val vivos = mutableMapOf<Int, AppWidgetHostView>()
    /** Lo que se puede pulsar en cada uno. */
    val toques = mutableStateMapOf<Int, List<ParteWidget>>()

    /** El widget que se está añadiendo. No lo guarda la actividad porque la pantalla de PXPlay puede hacer que se cierre. */
    var nuevo = 0
    var nuevoDe: AppWidgetProviderInfo? = null
    /** Se está cambiando lo que abre uno que ya estaba. */
    var repite = false

    /** Dónde se cuelgan los widgets. Lo pone la actividad principal. */
    var sitio: ViewGroup? = null
        set(v) { vivos.values.forEach { (it.parent as? ViewGroup)?.removeView(it) }; vivos.clear(); field = v }

    init {
        // La última foto de cada uno, para no esperar a que vuelvan a cargar.
        carpeta.listFiles().orEmpty().sortedBy { it.lastModified() }.forEach { f -> f.name.substringBefore('-').toIntOrNull()?.let { fotos[it] = f } }
    }

    fun escuchar(si: Boolean) { runCatching { if (si) host.startListening() else host.stopListening() } }

    fun de(paquetes: List<String>): List<AppWidgetProviderInfo> = gestor.installedProviders.filter { i -> paquetes.any { Emuladores.coincide(it, i.provider.packageName) } }

    fun nombre(i: AppWidgetProviderInfo): String = i.loadLabel(app.packageManager)

    fun reservar(): Int = host.allocateAppWidgetId()

    fun quitar(id: Int) {
        vivos.remove(id)?.let { v -> (v.parent as? ViewGroup)?.removeView(v) }
        toques.remove(id); fotos.remove(id)
        carpeta.listFiles().orEmpty().filter { it.name.startsWith("$id-") }.forEach { it.delete() }
        runCatching { host.deleteAppWidgetId(id) }
    }

    fun unir(id: Int, i: AppWidgetProviderInfo): Boolean = runCatching { gestor.bindAppWidgetIdIfAllowed(id, i.provider) }.getOrDefault(false)

    fun configurar(a: android.app.Activity, id: Int, peticion: Int) {
        // Desde Android 14, quien abre la pantalla de otra app tiene que decir que lo permite.
        val o = if (android.os.Build.VERSION.SDK_INT >= 34) android.app.ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle() else null
        host.startAppWidgetConfigureActivityForResult(a, id, 0, peticion, o)
    }

    fun info(id: Int): AppWidgetProviderInfo? = gestor.getAppWidgetInfo(id)

    /** Cuelga los que falten y los deja cargando. */
    fun mantener(ids: List<Int>) { ids.forEach { runCatching { viva(it) }.onFailure { f -> Log.w("Bisel", "widget", f) } } }

    private fun viva(id: Int): AppWidgetHostView? {
        vivos[id]?.let { return it }
        val en = sitio ?: return null
        val i = info(id) ?: return null
        val d = en.resources.displayMetrics.density
        val ancho = (i.minWidth / d).coerceIn(320f, 480f)
        val alto = (i.minHeight / d).coerceIn(180f, 320f)
        val v = host.createView(en.context, id, i)
        vivos[id] = v
        v.visibility = View.INVISIBLE
        en.addView(v, ViewGroup.LayoutParams((ancho * d).toInt(), (alto * d).toInt()))
        // Hay widgets que no se dibujan hasta saber cuánto sitio tienen.
        v.updateAppWidgetSize(Bundle(), listOf(SizeF(ancho, alto)))
        mirar(id)
        return v
    }

    /** Pide a la app que lo dibuje otra vez. */
    fun recargar(id: Int) {
        vivos.remove(id)?.let { v -> (v.parent as? ViewGroup)?.removeView(v) }
        val v = viva(id) ?: return
        val d = v.resources.displayMetrics.density
        v.postDelayed({ v.updateAppWidgetSize(Bundle(), listOf(SizeF(v.width / d - 1, v.height / d))) }, 300)
    }

    /** Las imágenes de un widget llegan después que él: se mira varias veces. */
    private fun mirar(id: Int) { sitio?.let { en -> listOf(350L, 1_500L, 5_000L).forEach { t -> en.postDelayed({ runCatching { retratar(id) }.onFailure { Log.w("Bisel", "foto del widget $id", it) } }, t) } } }

    private fun retratar(id: Int) {
        val v = vivos[id] ?: return
        if (v.width <= 0 || v.height <= 0) return
        toques[id] = partes(v)
        // Como imagen grabada: así entran también los mapas de bits que viven en la tarjeta gráfica.
        val p = android.graphics.Picture()
        v.draw(p.beginRecording(v.width, v.height))
        p.endRecording()
        val m = Bitmap.createBitmap(p).let { if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it }
        val px = IntArray(m.width * m.height)
        m.getPixels(px, 0, m.width, 0, 0, m.width, m.height)
        if (px.all { it == px[0] }) return
        val f = File(carpeta, "$id-${Integer.toHexString(px.contentHashCode())}.png")
        if (fotos[id] == f && f.exists()) return
        val antes = carpeta.listFiles().orEmpty().filter { it.name.startsWith("$id-") && it != f }
        f.outputStream().use { m.compress(Bitmap.CompressFormat.PNG, 100, it) }
        fotos[id] = f
        antes.forEach { it.delete() }
    }

    private fun textos(v: View): String {
        val l = ArrayList<String>()
        fun lee(x: View) {
            if (x.visibility != View.VISIBLE && x !is AppWidgetHostView) return
            (x.contentDescription ?: (x as? TextView)?.text)?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { l += it }
            if (x is ViewGroup) for (n in 0 until x.childCount) lee(x.getChildAt(n))
        }
        lee(v)
        return l.distinct().joinToString(", ").take(48)
    }

    private fun partes(v: AppWidgetHostView): List<ParteWidget> {
        val todas = ArrayList<ParteWidget>()
        fun mira(x: View, dx: Int, dy: Int) {
            if (x.visibility != View.VISIBLE || x.width <= 0 || x.height <= 0) return
            val m = android.graphics.Rect(dx + x.left, dy + x.top, dx + x.right, dy + x.bottom)
            // Una lista de juegos o consolas: se pulsa en cada elemento.
            if (x is AdapterView<*>) {
                if (x.onItemClickListener != null) for (n in 0 until x.childCount) {
                    val h = x.getChildAt(n)
                    todas += ParteWidget(textos(h), android.graphics.Rect(m.left + h.left, m.top + h.top, m.left + h.right, m.top + h.bottom)) { val en = x.getPositionForView(h); x.performItemClick(h, en, x.getItemIdAtPosition(en)) }
                }
                return
            }
            if (x.isClickable && x.hasOnClickListeners()) todas += ParteWidget(textos(x), m) { x.performClick() }
            if (x is ViewGroup) for (n in 0 until x.childCount) mira(x.getChildAt(n), m.left - x.scrollX, m.top - x.scrollY)
        }
        for (n in 0 until v.childCount) mira(v.getChildAt(n), 0, 0)
        return todas
    }

    /** La parte que parece abrir el juego: un botón de jugar o, si no lo hay, lo más grande que no sea otra cosa. */
    fun laDeJugar(l: List<ParteWidget>): Int {
        fun area(t: ParteWidget) = t.marco.width().toLong() * t.marco.height()
        val n = l.indices.filter { jugar.containsMatchIn(l[it].texto) && !otraCosa.containsMatchIn(l[it].texto) }.minByOrNull { area(l[it]) }
        return n ?: l.indices.filterNot { otraCosa.containsMatchIn(l[it].texto) }.maxByOrNull { area(l[it]) } ?: l.indices.maxByOrNull { area(l[it]) } ?: -1
    }

    /** El nombre que pone el widget: su texto más grande. */
    suspend fun titulo(id: Int): String {
        repeat(12) {
            val l = ArrayList<TextView>()
            fun mira(x: View) { if (x is TextView && x.visibility == View.VISIBLE && x.text.length in 2..60 && !relleno.containsMatchIn(x.text)) l += x; if (x is ViewGroup) for (n in 0 until x.childCount) mira(x.getChildAt(n)) }
            viva(id)?.let(::mira)
            l.filterNot { jugar.containsMatchIn(it.text) && it.text.length < 12 || otraCosa.containsMatchIn(it.text) }.maxByOrNull { it.textSize }?.let { return it.text.toString().trim() }
            delay(200)
        }
        return ""
    }

    /** Pulsa en el widget. Si aún está cargando, le da unos segundos. */
    suspend fun pulsar(id: Int, toque: Int): Pulsado {
        if (info(id) == null) return Pulsado.NO_EXISTE
        repeat(30) {
            val l = viva(id)?.let(::partes).orEmpty()
            val cual = l.getOrNull(toque) ?: l.getOrNull(laDeJugar(l))
            if (cual != null) {
                Log.i("Bisel", "widget $id: ${l.size} sitios que pulsar, «${cual.texto}»")
                if (cual.pulsar()) return Pulsado.SI
            }
            delay(200)
        }
        return Pulsado.VACIO
    }
}

/** Brillo de cada pantalla. Con el servicio de AYN, el de verdad; sin él, el de Android y, en la segunda pantalla, solo mientras se ve Bisel. */
class Brillo(private val contexto: Context) {
    val permitido: Boolean get() = Settings.System.canWrite(contexto)

    fun leer(): Int = (Settings.System.getInt(contexto.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) * 100 + 127) / 255

    fun poner(tanto: Int) {
        val c = contexto.contentResolver
        Settings.System.putInt(c, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        Settings.System.putInt(c, Settings.System.SCREEN_BRIGHTNESS, (tanto.coerceIn(1, 100) * 255 + 50) / 100)
    }
}
