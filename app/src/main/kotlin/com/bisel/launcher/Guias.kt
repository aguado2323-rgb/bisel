package com.bisel.launcher

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.bisel.nucleo.Direccion
import com.bisel.nucleo.Juego
import java.io.Closeable
import java.io.File
import kotlinx.serialization.Serializable

/** Por dónde se iba leyendo un manual o una guía. */
@Serializable
data class Lectura(val pagina: Int = 0, val paginas: Int = 0, /** De 0 a 1, cuánto se ha bajado dentro de la página. */ val alto: Float = 0f, val tamano: Int = 100)

/** Manuales y guías de cada juego, en PDF o en texto. Se buscan donde los deja ES-DE y en la carpeta de Bisel. */
object Guias {
    val EXTENSIONES = setOf("pdf", "txt")
    private val carpetas = listOf("manuals", "manual", "guides", "guias")

    fun propias(j: Juego) = File(Caratulas.raiz(j), "manuals")

    fun de(j: Juego): List<File> = Caratulas.donde(j, carpetas).flatMap { d ->
        EXTENSIONES.map { File(d, "${j.nombreArchivo}.$it") }.filter { it.isFile } + File(d, j.nombreArchivo).listFiles().orEmpty().filter { it.isFile && it.extension.lowercase() in EXTENSIONES }.sortedBy { it.name.lowercase() }
    }.distinctBy { it.canonicalPath }.toList()

    fun nombre(j: Juego, f: File) = if (f.nameWithoutExtension == j.nombreArchivo) (if (f.extension.lowercase() == "pdf") "Manual" else "Guía") else f.nameWithoutExtension
}

/** Un PDF o un texto abierto para leerlo por páginas. */
class Documento(val archivo: File) : Closeable {
    private val descriptor = if (archivo.extension.lowercase() == "pdf") ParcelFileDescriptor.open(archivo, ParcelFileDescriptor.MODE_READ_ONLY) else null
    private val pdf = descriptor?.let { d -> runCatching { PdfRenderer(d) }.onFailure { d.close() }.getOrThrow() }
    private val hojas: List<String> = if (pdf != null) emptyList() else leerTexto()
    private var cerrado = false

    val paginas: Int = pdf?.pageCount ?: hojas.size
    val esTexto get() = pdf == null

    /** Las guías antiguas no dicen en qué juego de letras están: si no es UTF-8, es Latin-1. */
    private fun leerTexto(): List<String> {
        val datos = archivo.inputStream().use { it.readNBytes(12_000_000) }
        val texto = runCatching { Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(datos)).toString() }.getOrElse { String(datos, Charsets.ISO_8859_1) }
        return com.bisel.nucleo.TextoGuia.paginas(texto)
    }

    fun texto(n: Int): String = hojas.getOrElse(n) { "" }

    /** Dibuja una página con ese ancho. El formato no admite dos a la vez. */
    @Synchronized
    fun dibujar(n: Int, ancho: Int): Bitmap? {
        if (cerrado || pdf == null || n !in 0 until paginas) return null
        return pdf.openPage(n).use { p ->
            val alto = (ancho.toLong() * p.height / p.width.coerceAtLeast(1)).toInt()
            // Una página larguísima a mucho tamaño no cabría en memoria.
            val escala = minOf(1f, 5_000f / alto.coerceAtLeast(1))
            Bitmap.createBitmap((ancho * escala).toInt().coerceAtLeast(1), (alto * escala).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888).also { b ->
                b.eraseColor(Color.WHITE)
                p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            }
        }
    }

    @Synchronized
    override fun close() {
        if (cerrado) return
        cerrado = true
        runCatching { pdf?.close() }
        runCatching { descriptor?.close() }
    }
}

/** Lo que se está leyendo y por dónde se va. Lo mueven los botones y lo dibuja el lector. */
class Leyendo(val juego: Juego, val documento: Documento, desde: Lectura) {
    var pagina by mutableIntStateOf(desde.pagina.coerceIn(0, documento.paginas - 1))
        private set
    var alto by mutableFloatStateOf(desde.alto)
        private set
    var lado by mutableFloatStateOf(.5f)
        private set
    var tamano by mutableIntStateOf(desde.tamano.takeIf { it in TAMANOS } ?: 100)
        private set

    /** Cuántas veces cabe la página en la pantalla, a lo alto y a lo ancho. Lo dice el lector al dibujar. */
    var vecesAlto = 1f
    var vecesAncho = 1f

    val lectura get() = Lectura(pagina, documento.paginas, alto, tamano)

    fun pasar(paso: Int): Boolean {
        val n = (pagina + paso).coerceIn(0, documento.paginas - 1)
        if (n == pagina) return false
        pagina = n
        alto = 0f
        return true
    }

    /** Baja y sube por la página y, al llegar al final, pasa a la siguiente. Ampliada, los lados también se recorren. */
    fun mover(d: Direccion): Boolean {
        val sobra = vecesAlto - 1f
        val sobraLado = vecesAncho - 1f
        when (d) {
            Direccion.ABAJO -> { if (sobra <= .02f || alto >= .999f) return pasar(1); alto = (alto + PASO / sobra).coerceAtMost(1f) }
            Direccion.ARRIBA -> { if (sobra <= .02f || alto <= .001f) return pasar(-1).also { if (it) alto = 1f }; alto = (alto - PASO / sobra).coerceAtLeast(0f) }
            Direccion.DERECHA -> { if (sobraLado <= .02f || lado >= .999f) return pasar(1).also { if (it && sobraLado > .02f) lado = 0f }; lado = (lado + PASO / sobraLado).coerceAtMost(1f) }
            Direccion.IZQUIERDA -> { if (sobraLado <= .02f || lado <= .001f) return pasar(-1).also { if (it && sobraLado > .02f) lado = 1f }; lado = (lado - PASO / sobraLado).coerceAtLeast(0f) }
        }
        return true
    }

    /** Una pantalla más, dejando a la vista un poco de lo anterior. Al final de la página, la siguiente. */
    fun pantalla(paso: Int): Boolean {
        val sobra = vecesAlto - 1f
        if (sobra <= .02f || (if (paso > 0) alto >= .999f else alto <= .001f)) return pasar(paso).also { if (it && paso < 0) alto = 1f }
        alto = (alto + paso * .85f / sobra).coerceIn(0f, 1f)
        return true
    }

    fun alFinal() { alto = 1f }

    /** Con el dedo, la página va con él. [parte]: qué parte de la pantalla ha recorrido. Falso si ya no hay más. */
    fun arrastrar(parte: Float): Boolean {
        val sobra = vecesAlto - 1f
        if (sobra <= .02f) return false
        val n = (alto + parte / sobra).coerceIn(0f, 1f)
        if (n == alto) return false
        alto = n
        return true
    }

    fun ampliar(paso: Int): Boolean {
        // El texto se ajusta siempre al ancho: por debajo de tres cuartos no se leería.
        val l = if (documento.esTexto) TAMANOS.filter { it >= 75 } else TAMANOS
        val n = l[(l.indexOf(tamano.coerceAtLeast(l.first())) + paso).coerceIn(l.indices)]
        if (n == tamano) return false
        tamano = n
        return true
    }

    companion object {
        /** Tanto por ciento del ancho de la pantalla. Cero: la página entera. */
        val TAMANOS = listOf(0, 55, 75, 100, 130, 170, 220)
        private const val PASO = .38f
    }
}
