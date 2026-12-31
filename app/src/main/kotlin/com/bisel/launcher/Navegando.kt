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
    var direccion = inicio
        private set

    private var web: WebView? = null
    private var cerrada = false

    /** Las páginas donde se abrió algo con el mando. Para la web, ahí nadie ha tocado nada, y al volver se las saltaría. */
    private val pulsadas = mutableSetOf<String>()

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
        val visto = w.copyBackForwardList()
        val anterior = visto.currentIndex.takeIf { it > 0 }?.let { visto.getItemAtIndex(it - 1).url }
        when {
            anterior != null && anterior in pulsadas && w.canGoBackOrForward(-1) -> w.goBackOrForward(-1)
            w.canGoBack() -> w.goBack()
            else -> return false
        }
        return true
    }

    fun reintentar() { fallo = false; cargando = true; web?.loadUrl(direccion) }

    /** Lo que hace el mando, que en una página no tiene dónde ponerse: va de enlace en enlace y, si no hay más a la vista, la página avanza. */
    fun mover(d: Direccion, alAcabar: (Boolean) -> Unit) = pedir("bisel.mover('${d.name}')") { alAcabar(it == "true") }

    fun saltar(paso: Int, alAcabar: (Boolean) -> Unit) = pedir("bisel.saltar($paso)") { alAcabar(it == "true") }

    fun pulsar(alAcabar: (Boolean) -> Unit) = web?.url.let { en -> pedir("bisel.pulsar()") { if (it == "true" && en != null) pulsadas += en; alAcabar(it == "true") } }

    fun mirar() = pedir("bisel.hay()") { conTexto = it == "true" }

    /** El texto de la guía que se está viendo, o nulo si no hay ninguna. */
    fun texto(alAcabar: (String?) -> Unit) = pedir("bisel.texto()") { r -> alAcabar(runCatching { Json.decodeFromString<String?>(r ?: "null") }.getOrNull()?.takeIf { it.isNotBlank() }) }

    private fun pedir(orden: String, alAcabar: (String?) -> Unit) {
        val w = web ?: return alAcabar(null)
        w.evaluateJavascript("$GUION;$orden") {
            // Para verlo en la consola: adb shell setprop log.tag.BiselWeb DEBUG
            if (Log.isLoggable(TRAZA, Log.DEBUG)) Log.d(TRAZA, "$orden ${it?.take(60)}")
            alAcabar(it)
        }
    }

    private inner class Cliente : WebViewClient() {
        override fun shouldOverrideUrlLoading(w: WebView, p: WebResourceRequest): Boolean = p.url.scheme?.lowercase().let { it != "https" && it != "http" }

        override fun onPageStarted(w: WebView, url: String?, icono: android.graphics.Bitmap?) { cargando = true; conTexto = false; fallo = false; titulo = "" }

        override fun doUpdateVisitedHistory(w: WebView, url: String?, otraVez: Boolean) { if (url != null && url.startsWith("http")) direccion = url }

        override fun onPageCommitVisible(w: WebView, url: String?) { cargando = false; titulo = w.title.orEmpty(); mirar() }

        override fun onPageFinished(w: WebView, url: String?) { cargando = false; titulo = w.title.orEmpty(); mirar() }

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
