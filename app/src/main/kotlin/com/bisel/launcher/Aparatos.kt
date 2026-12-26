package com.bisel.launcher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.net.Uri
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Environment
import android.provider.Settings
import android.util.Log
import android.view.View
import android.view.ViewGroup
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
    val id: String, val titulo: String, val detalle: String, val icono: Icono, /** Verde, ámbar o apagado. Nulo: no es un aparato. */ val estado: EstadoEquipo? = null, val verbo: String = "Abrir",
    /** Página con lo demás que se puede hacer. */ val pagina: Vista? = null, val orden: () -> Unit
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

    fun raiz(a: Ajustes): File = a.raices.firstOrNull()?.let(::File) ?: File(Environment.getExternalStorageDirectory(), "ROMs")
}

/**
 * Widgets de otras apps usados como accesos. PXPlay pone así cada consola y cada juego: Bisel guarda el widget y, al
 * abrir el juego, pulsa en él. El widget no se llega a ver.
 */
class Widgets(private val app: Context) {
    private val host = AppWidgetHost(app, 1977)
    private val gestor get() = AppWidgetManager.getInstance(app)
    /** Dónde se cuelga el widget para poder pulsarlo. Lo pone la actividad principal. */
    var sitio: ViewGroup? = null

    fun escuchar(si: Boolean) { runCatching { if (si) host.startListening() else host.stopListening() } }

    fun de(paquetes: List<String>): List<AppWidgetProviderInfo> = gestor.installedProviders.filter { i -> paquetes.any { Emuladores.coincide(it, i.provider.packageName) } }

    fun nombre(i: AppWidgetProviderInfo): String = i.loadLabel(app.packageManager)

    fun nuevo(): Int = host.allocateAppWidgetId()

    fun quitar(id: Int) { runCatching { host.deleteAppWidgetId(id) } }

    fun unir(id: Int, i: AppWidgetProviderInfo): Boolean = runCatching { gestor.bindAppWidgetIdIfAllowed(id, i.provider) }.getOrDefault(false)

    fun configurar(a: android.app.Activity, id: Int, peticion: Int) = host.startAppWidgetConfigureActivityForResult(a, id, 0, peticion, null)

    fun paquete(id: Int): String? = gestor.getAppWidgetInfo(id)?.provider?.packageName

    /** Pulsa en el widget. Falso si ya no existe o no tiene nada que pulsar. */
    fun pulsar(id: Int): Boolean {
        val info = gestor.getAppWidgetInfo(id) ?: return false
        val en = sitio ?: return false
        val v = host.createView(en.context, id, info)
        val ancho = 900
        val alto = 600
        v.visibility = View.INVISIBLE
        en.addView(v, ViewGroup.LayoutParams(ancho, alto))
        v.measure(View.MeasureSpec.makeMeasureSpec(ancho, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(alto, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, ancho, alto)
        val todos = ArrayList<View>()
        fun mira(x: View) { if (x.isClickable && x.hasOnClickListeners() && x.width > 0) todos += x; if (x is ViewGroup) for (n in 0 until x.childCount) mira(x.getChildAt(n)) }
        for (n in 0 until v.childCount) mira(v.getChildAt(n))
        // Lo más grande es el juego o la consola; lo pequeño, botones como el de despertarla.
        val cual = todos.maxByOrNull { it.width.toLong() * it.height }
        Log.i("Bisel", "widget $id: ${todos.size} sitios que pulsar")
        val hecho = cual?.performClick() == true
        en.postDelayed({ runCatching { en.removeView(v) } }, 1_500)
        return hecho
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
