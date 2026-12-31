package com.bisel.launcher

import android.annotation.SuppressLint
import android.content.Context
import android.net.http.SslError
import android.util.Log
import android.view.ViewGroup
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bisel.nucleo.Direccion
import com.bisel.nucleo.Juego
import kotlinx.serialization.json.Json

/**
 * Una página web abierta dentro de Bisel para buscar la guía de un juego. La navega quien la lee, y si trae una
 * guía se puede quedar solo con el texto. La página no puede tocar nada de Bisel ni de los archivos.
 */
class Navegando(val juego: Juego, private val inicio: String) {
    var titulo by mutableStateOf("")
        private set
    var cargando by mutableStateOf(true)
        private set
    /** La página trae una guía que se puede leer sin lo demás. */
    var conTexto by mutableStateOf(false)
        private set
    var fallo by mutableStateOf(false)
        private set
    /** Ya hay algo que ver. El título llega antes, y mientras tanto la página está en blanco o en negro. */
    var seVe by mutableStateOf(false)
        private set
    /** Cuántas páginas se han empezado a cargar. */
    var vueltas by mutableStateOf(0)
        private set
    var direccion = inicio
        private set

    private var web: WebView? = null
    private var cerrada = false

    /** Las páginas donde se abrió algo con el mando, por orden. La web cree que ahí nadie ha tocado nada y al volver se las saltaría. */
    private val abiertas = mutableListOf<String>()

    /** Se ha vuelto cargando otra vez la página: lo que queda detrás es de donde se viene, y B no debe llevar ahí. */
    private var olvidar = false

    /** La página, para ponerla en pantalla. Es la misma al volver de leer, para seguir donde se estaba. Nula si la consola no trae con qué verla. */
    @SuppressLint("SetJavaScriptEnabled")
    fun vista(contexto: Context): WebView? {
        web?.let { w ->
            (w.parent as? ViewGroup)?.removeView(w)
            if (w.context === contexto) return w
            // Ha pasado a la otra pantalla, y allí tiene otra densidad.
            w.destroy()
        }
        web = runCatching {
            WebView(contexto).apply {
                settings.apply { javaScriptEnabled = true; domStorageEnabled = true; allowFileAccess = false; allowContentAccess = false; builtInZoomControls = true; displayZoomControls = false; setGeolocationEnabled(false) }
                isVerticalScrollBarEnabled = true
                // Sin medida propia, la página cree que mide cero de alto y el mando no encuentra ningún enlace a la vista.
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                webViewClient = Cliente()
                loadUrl(direccion)
            }
        }.getOrNull()
        return web
    }

    /** Ya no se ve. Si además se ha salido, se suelta. */
    fun quitada() { if (cerrada) { web?.destroy(); web = null } }

    fun cerrar() { cerrada = true; if (web?.parent == null) quitada() }

    fun atras(): Boolean {
        val w = web ?: return false
        while (abiertas.isNotEmpty() && abiertas.last() == w.url) abiertas.removeAt(abiertas.lastIndex)
        val de = abiertas.lastOrNull()
        val visto = w.copyBackForwardList()
        val anterior = visto.currentIndex.takeIf { it > 0 }?.let { visto.getItemAtIndex(it - 1).url }
        traza { "atras de=$de anterior=$anterior ${visto.currentIndex}/${visto.size} uno=${w.canGoBackOrForward(-1)} normal=${w.canGoBack()}" }
        when {
            w.canGoBack() && (de == null || anterior != de) -> w.goBack()
            de == null -> return false
            else -> {
                abiertas.removeAt(abiertas.lastIndex)
                if (anterior == de && w.canGoBackOrForward(-1)) w.goBackOrForward(-1) else { olvidar = true; w.loadUrl(de) }
            }
        }
        return true
    }

    fun reintentar() { fallo = false; cargando = true; seVe = false; vueltas++; web?.loadUrl(direccion) }

    /** Lo que hace el mando, que en una página no tiene dónde ponerse: va de enlace en enlace y, si no hay más a la vista, la página avanza. */
    fun mover(d: Direccion, alAcabar: (Boolean) -> Unit) = pedir("bisel.mover('${d.name}')") { alAcabar(it == "true") }

    fun saltar(paso: Int, alAcabar: (Boolean) -> Unit) = pedir("bisel.saltar($paso)") { alAcabar(it == "true") }

    fun pulsar(alAcabar: (Boolean) -> Unit) = web?.url.let { en -> pedir("bisel.pulsar()") { if (it == "true" && en != null) abiertas += en; alAcabar(it == "true") } }

    fun mirar() = pedir("bisel.hay()") { conTexto = it == "true" }

    fun mirarSiSeVe() { val v = vueltas; pedir("bisel.seVe()") { if (it == "true" && v == vueltas) seVe = true } }

    /** Ha tardado demasiado. Si trae algo, aunque quede más abajo, se enseña; si no, se dice. */
    fun rendirse() { val v = vueltas; pedir("bisel.trae()") { if (v == vueltas && !seVe) { if (it == "true") seVe = true else { cargando = false; fallo = true } } } }

    /** El texto de la guía que se está viendo, o nulo si no hay ninguna. */
    fun texto(alAcabar: (String?) -> Unit) = pedir("bisel.texto()") { r -> alAcabar(runCatching { Json.decodeFromString<String?>(r ?: "null") }.getOrNull()?.takeIf { it.isNotBlank() }) }

    private fun pedir(orden: String, alAcabar: (String?) -> Unit) {
        val w = web ?: return alAcabar(null)
        w.evaluateJavascript("$GUION;$orden") {
            traza { "$orden ${it?.take(60)}" }
            alAcabar(it)
        }
    }

    /** Para verlo en la consola: adb shell setprop log.tag.BiselWeb DEBUG */
    private inline fun traza(que: () -> String) { if (Log.isLoggable(TRAZA, Log.DEBUG)) Log.d(TRAZA, que()) }

    private inner class Cliente : WebViewClient() {
        override fun shouldOverrideUrlLoading(w: WebView, p: WebResourceRequest): Boolean = p.url.scheme?.lowercase().let { it != "https" && it != "http" }

        override fun onPageStarted(w: WebView, url: String?, icono: android.graphics.Bitmap?) { cargando = true; conTexto = false; fallo = false; seVe = false; titulo = ""; vueltas++ }

        override fun doUpdateVisitedHistory(w: WebView, url: String?, otraVez: Boolean) { if (url != null && url.startsWith("http")) direccion = url }

        override fun onPageCommitVisible(w: WebView, url: String?) { cargando = false; titulo = w.title.orEmpty(); mirar() }

        override fun onPageFinished(w: WebView, url: String?) { if (olvidar) { olvidar = false; w.clearHistory() }; cargando = false; titulo = w.title.orEmpty(); mirar() }

        override fun onReceivedError(w: WebView, p: WebResourceRequest, e: WebResourceError) { if (p.isForMainFrame) { cargando = false; fallo = true } }

        override fun onReceivedSslError(w: WebView, h: SslErrorHandler, e: SslError) = h.cancel()

        /** El proceso que dibuja la página se ha caído: sin esto, se llevaría a Bisel. */
        override fun onRenderProcessGone(w: WebView, d: android.webkit.RenderProcessGoneDetail): Boolean {
            (w.parent as? ViewGroup)?.removeView(w)
            w.destroy()
            if (web === w) web = null
            cargando = false; conTexto = false; fallo = true
            return true
        }
    }

    companion object {
        private const val TRAZA = "BiselWeb"

        /** Se pone en cada página la primera vez que hace falta. Se prueba en .github/pruebas/lectura-web.js. */
        val GUION: String by lazy { Navegando::class.java.getResourceAsStream("/guias.js")!!.use { it.readBytes().decodeToString() }.trim().trimEnd(';') }
    }
}
