package com.bisel.nucleo

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

open class FalloRed(mensaje: String, val codigo: Int = 0) : IOException(mensaje)

class Respuesta(val codigo: Int, val cuerpo: ByteArray, private val cabeceras: Map<String, String>, /** De dónde ha salido al final, después de las redirecciones. */ val url: String = "") {
    val texto: String get() = cuerpo.toString(Charsets.UTF_8)
    val json: JsonElement get() = runCatching { Json.parseToJsonElement(texto) }.getOrElse { throw FalloRed("La respuesta no se entiende", codigo) }
    val correcta: Boolean get() = codigo in 200..299
    fun cabecera(nombre: String): String? = cabeceras[nombre.lowercase()]

    /** Lo que el propio servidor dice que ha pasado, si lo dice. */
    val motivo: String? get() = runCatching { ((Json.parseToJsonElement(texto) as? JsonObject)?.get("detail") as? JsonPrimitive)?.takeIf { it.isString }?.content }.getOrNull()?.takeIf { it.isNotBlank() }?.take(160)

    /** Ha contestado una página web donde se esperaban datos: casi siempre, una puerta de acceso delante del servidor. */
    val esPagina: Boolean get() = cabecera("content-type")?.contains("text/html") == true || texto.trimStart().startsWith("<")
}

/** Un archivo o un campo dentro de un formulario. */
class Parte(val nombre: String, val archivo: String?, val largo: Long, /** Se le puede pedir otra vez, si hay que repetir el envío. */ val escribir: (OutputStream) -> Unit) {
    constructor(nombre: String, archivo: String?, datos: ByteArray) : this(nombre, archivo, datos.size.toLong(), { it.write(datos) })

    /** El archivo se lee según se envía: no pasa entero por la memoria. */
    constructor(nombre: String, archivo: String?, f: File) : this(nombre, archivo, f.length(), { s -> f.inputStream().use { it.copyTo(s, 64 * 1024) } })
}

/** Lo que se envía, sin tenerlo antes entero. [largo] tiene que ser exacto: el servidor cuenta con él. */
private class Cuerpo(val largo: Long, val escribir: (OutputStream) -> Unit)

/**
 * Peticiones HTTP sin dependencias. Las redirecciones se siguen a mano para que las credenciales
 * nunca viajen a un servidor distinto del que el usuario configuró.
 */
object Red {
    var agente = "Bisel (https://github.com/aguado2323-rgb/bisel)"
    private const val LIMITE = 48 * 1024 * 1024
    private val privadas = setOf("authorization", "cookie", "client-id")

    fun codificar(texto: String): String = URLEncoder.encode(texto, "UTF-8").replace("+", "%20")

    fun consulta(vararg pares: Pair<String, Any?>): String =
        pares.filter { it.second != null && it.second.toString().isNotEmpty() }.joinToString("&") { codificar(it.first) + "=" + codificar(it.second.toString()) }

    fun pedir(
        url: String,
        metodo: String = "GET",
        cabeceras: Map<String, String> = emptyMap(),
        cuerpo: ByteArray? = null,
        tipo: String? = null,
        espera: Int = 20_000,
        limite: Int = LIMITE
    ): Respuesta = pedir(url, metodo, cabeceras, cuerpo?.let { b -> Cuerpo(b.size.toLong()) { it.write(b) } }, tipo, espera, limite)

    private fun pedir(url: String, metodo: String, cabeceras: Map<String, String>, cuerpo: Cuerpo?, tipo: String?, espera: Int, limite: Int): Respuesta {
        val c = abrir(url, metodo, cabeceras, cuerpo, tipo, espera)
        try {
            val codigo = c.responseCode
            val entrada = if (codigo >= 400) c.errorStream else c.inputStream
            val datos = entrada?.use { leer(it, limite, if (metodo == "HEAD") 0 else c.getHeaderField("Content-Length")?.toIntOrNull() ?: 0) } ?: ByteArray(0)
            return Respuesta(codigo, datos, c.headerFields.entries.filter { it.key != null }.associate { it.key.lowercase() to it.value.first() }, c.url.toString())
        } finally {
            c.disconnect()
        }
    }

    /** Igual que [pedir], pero cualquier respuesta que no sea correcta es un fallo. */
    fun exigir(url: String, metodo: String = "GET", cabeceras: Map<String, String> = emptyMap(), cuerpo: ByteArray? = null, tipo: String? = null, espera: Int = 20_000, limite: Int = LIMITE): Respuesta {
        val r = pedir(url, metodo, cabeceras, cuerpo, tipo, espera, limite)
        if (r.codigo in setOf(403, 429) && r.cabecera("x-ratelimit-remaining") == "0") throw FalloRed("Demasiadas consultas en una hora. Prueba más tarde.", 429)
        if (!r.correcta) throw FalloRed(explicar(r.codigo), r.codigo)
        return r
    }

    fun explicar(codigo: Int): String = when (codigo) {
        401 -> "Usuario o clave incorrectos"
        403 -> "El servidor no da permiso para eso"
        404 -> "No existe en el servidor"
        409 -> "Hay una versión más reciente en el servidor"
        413 -> "El archivo es demasiado grande para el servidor"
        429 -> "Demasiadas peticiones seguidas, prueba más tarde"
        in 500..599 -> "El servidor ha fallado ($codigo)"
        else -> "El servidor ha respondido $codigo"
    }

    fun formulario(url: String, metodo: String, cabeceras: Map<String, String>, partes: List<Parte>, espera: Int = 120_000): Respuesta {
        val borde = "bisel" + java.lang.Long.toHexString(System.nanoTime()) + "x"
        val trozos = partes.map { p ->
            val nombre = p.archivo?.replace("\"", "%22")?.replace("\r", "")?.replace("\n", "")
            val archivo = if (nombre != null) "; filename=\"$nombre\"\r\nContent-Type: application/octet-stream" else ""
            "--$borde\r\nContent-Disposition: form-data; name=\"${p.nombre}\"$archivo\r\n\r\n".toByteArray() to p
        }
        val fin = "--$borde--\r\n".toByteArray()
        val cuerpo = Cuerpo(trozos.sumOf { (cabeza, p) -> cabeza.size + p.largo + 2 } + fin.size) { s ->
            trozos.forEach { (cabeza, p) -> s.write(cabeza); p.escribir(s); s.write("\r\n".toByteArray()) }
            s.write(fin)
        }
        return pedir(url, metodo, cabeceras, cuerpo, "multipart/form-data; boundary=$borde", espera, LIMITE)
    }

    /** Trae algo a un archivo propio, de una vez y sin pasar entero por la memoria. Si falla, lo que haya en [destino] no vale. */
    fun guardar(url: String, destino: File, cabeceras: Map<String, String> = emptyMap(), espera: Int = 20_000, limite: Long) {
        val c = abrir(url, "GET", cabeceras, null, null, espera)
        try {
            if (c.responseCode !in 200..299) throw FalloRed(explicar(c.responseCode), c.responseCode)
            val largo = if (c.contentEncoding == null) c.getHeaderField("Content-Length")?.trim()?.toLongOrNull() else null
            if (largo != null && largo > limite) throw FalloRed("La respuesta es demasiado grande")
            var suma = 0L
            c.inputStream.use { e ->
                destino.outputStream().use { s ->
                    val trozo = ByteArray(64 * 1024)
                    while (true) {
                        val n = e.read(trozo)
                        if (n < 0) break
                        suma += n
                        if (suma > limite) throw FalloRed("La respuesta es demasiado grande")
                        s.write(trozo, 0, n)
                    }
                }
            }
            if (largo != null && suma != largo) throw FalloRed("La descarga se ha cortado")
        } finally { c.disconnect() }
    }

    private val secretas = Regex("pass|clave|token|key|secret|sig|auth", RegexOption.IGNORE_CASE)

    /** De dónde es una descarga a medias, sin las claves que lleve la dirección. */
    private fun origen(url: String) = url.substringBefore('?').replace(Regex("//[^/@]*@"), "//") + "?" + url.substringAfter('?', "").split('&').filter { it.isNotEmpty() && !secretas.containsMatchIn(it.substringBefore('=')) }.joinToString("&")

    /** Lo que dice un 206 que trae: "bytes 100-149/200". El total es nulo si el servidor no lo sabe. */
    internal class Tramo(val desde: Long, val hasta: Long, val total: Long?)

    internal fun tramo(texto: String?): Tramo? {
        val m = Regex("""\s*bytes\s+(\d+)-(\d+)/(\d+|\*)\s*""", RegexOption.IGNORE_CASE).matchEntire(texto ?: return null) ?: return null
        val desde = m.groupValues[1].toLongOrNull() ?: return null
        val hasta = m.groupValues[2].toLongOrNull() ?: return null
        val total = m.groupValues[3].let { if (it == "*") null else it.toLongOrNull() ?: return null }
        return Tramo(desde, hasta, total).takeIf { hasta >= desde && (total == null || hasta < total) }
    }

    /**
     * Descarga a [destino] pasando por un [Parcial], que se aprovecha si la descarga anterior se cortó. El destino solo
     * aparece cuando está completo, y nunca encima de otra cosa. Se cancela hasta justo antes de ponerlo en su sitio.
     *
     * [esperado] es lo que mide según el catálogo, y solo vale si son estos mismos bytes: un paquete hecho al vuelo no lo
     * es. Se mira únicamente cuando el servidor no dice el tamaño: si lo dice, el catálogo puede estar atrasado.
     */
    fun descargar(url: String, destino: File, cabeceras: Map<String, String> = emptyMap(), seguir: () -> Boolean = { true }, esperado: Long? = null, avance: (Long, Long) -> Unit = { _, _ -> }) = Parcial.conTurno(destino) {
        if (Archivos.hay(destino)) throw IOException("Ya existe ${destino.name}")
        destino.absoluteFile.parentFile?.mkdirs()
        val p = Parcial(destino, origen(url))
        fun mirar() { if (!seguir()) throw FalloRed("Descarga cancelada") }
        fun publicar(total: Long) { mirar(); p.publicar(total) }
        // Si el servidor no sabe continuar, se empieza de cero una sola vez.
        var reiniciada = false
        fun reiniciar(codigo: Int) { p.tirar(); if (reiniciada) throw FalloRed("La descarga anterior no se podía continuar. Vuelve a intentarlo.", codigo); reiniciada = true }

        while (true) {
            mirar()
            val hecho = p.hecho
            val version = p.previo?.version.orEmpty()
            // Sin comprimir por el camino: los rangos y los tamaños son de los bytes del archivo.
            val c = abrir(url, "GET", cabeceras + mapOf("Accept-Encoding" to "identity") + if (hecho > 0) mapOf("Range" to "bytes=$hecho-", "If-Range" to version) else emptyMap(), null, null, 60_000)
            try {
                val codigo = c.responseCode
                val suya = c.getHeaderField("ETag")?.takeIf { it.startsWith("\"") } ?: c.getHeaderField("Last-Modified").orEmpty()
                val largo = c.getHeaderField("Content-Length")?.trim()?.toLongOrNull() ?: -1L
                if (codigo == 416 && hecho > 0) {
                    // Pedir a partir del final contesta esto. Está entero si mide lo mismo y es la misma versión.
                    val total = Regex("""\s*bytes\s+\*/(\d+)\s*""").matchEntire(c.getHeaderField("Content-Range").orEmpty())?.groupValues?.get(1)?.toLongOrNull()
                    val sellado = p.previo?.total ?: -1
                    if (total == hecho && (sellado < 0 || sellado == total) && !otra(version, c)) return@conTurno publicar(total)
                    reiniciar(codigo)
                    continue
                }
                if (codigo != 200 && codigo != 206) throw FalloRed(explicar(codigo), codigo)

                val desde: Long
                val hasta: Long
                val total: Long
                if (codigo == 206) {
                    val t = tramo(c.getHeaderField("Content-Range"))
                    val sellado = if (hecho > 0) p.previo?.total ?: -1 else -1
                    val vale = t != null && t.desde == hecho && (largo < 0 || largo == t.hasta - t.desde + 1) && (sellado < 0 || t.total == null || t.total == sellado) && (hecho == 0L || !otra(version, c))
                    // Un trozo que no es el que se pidió no se escribe.
                    if (!vale) { reiniciar(codigo); continue }
                    desde = hecho; hasta = t!!.hasta + 1; total = t.total ?: sellado
                    if (hecho == 0L) p.empezar(suya, total)
                } else {
                    desde = 0; hasta = largo; total = largo
                    p.empezar(suya, total)
                }
                val suma = traer(c, p.datos, desde, hasta, total, ::mirar, avance)
                if (codigo == 206) {
                    if (suma == total) return@conTurno publicar(total)
                    // El servidor ha dado menos de lo que queda: se pide lo siguiente. Cada vuelta ha traído algo. Si no hay versión con la que seguir, no se puede.
                    if (p.hecho != suma) throw FalloRed("La descarga se ha cortado")
                    continue
                }
                if (total < 0 && esperado != null && suma < esperado) throw FalloRed("La descarga se ha cortado")
                return@conTurno publicar(suma)
            } finally {
                c.disconnect()
            }
        }
    }

    /** El servidor contesta con otra versión. Si no dice cuál, vale: el If-Range ya lo ha comprobado él. */
    private fun otra(version: String, c: HttpURLConnection): Boolean = (if (version.startsWith("\"")) c.getHeaderField("ETag") else c.getHeaderField("Last-Modified")).let { it != null && it != version }

    /** Escribe a partir de [desde] y devuelve hasta dónde ha llegado. Con [hasta] conocido, ni un byte más ni uno menos. */
    private fun traer(c: HttpURLConnection, parte: File, desde: Long, hasta: Long, total: Long, mirar: () -> Unit, avance: (Long, Long) -> Unit): Long = RandomAccessFile(parte, "rw").use { archivo ->
        archivo.setLength(desde)
        archivo.seek(desde)
        val trozo = ByteArray(256 * 1024)
        var suma = desde
        c.inputStream.use { entrada ->
            while (true) {
                mirar()
                val n = entrada.read(trozo)
                if (n < 0) break
                if (hasta >= 0 && suma + n > hasta) throw FalloRed("La descarga se ha cortado")
                archivo.write(trozo, 0, n)
                suma += n
                avance(suma, total)
            }
        }
        if (hasta >= 0 && suma != hasta) throw FalloRed("La descarga se ha cortado")
        suma
    }

    /** Lo que ya se tiene de una descarga cortada y se puede aprovechar. */
    fun aMedias(url: String, destino: File): Long = Parcial.hecho(destino, origen(url))

    /** Olvida lo que hubiera a medias de una descarga. */
    fun descartar(url: String, destino: File) { Parcial.descartar(destino, origen(url)) }

    private fun abrir(url: String, metodo: String, cabeceras: Map<String, String>, cuerpo: Cuerpo?, tipo: String?, espera: Int): HttpURLConnection {
        var actual = URL(url)
        var actuales = cabeceras
        repeat(6) {
            if (actual.protocol != "https" && actual.protocol != "http") throw FalloRed("Dirección no válida")
            val c = actual.openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = espera.coerceAtMost(15_000)
            c.readTimeout = espera
            c.requestMethod = metodo
            c.setRequestProperty("User-Agent", agente)
            actuales.forEach { (k, v) -> c.setRequestProperty(k, v) }
            if (cuerpo != null) {
                c.doOutput = true
                c.setFixedLengthStreamingMode(cuerpo.largo)
                if (tipo != null) c.setRequestProperty("Content-Type", tipo)
                c.outputStream.use(cuerpo.escribir)
            }
            val codigo = c.responseCode
            if (codigo !in setOf(301, 302, 303, 307, 308)) return c
            val lugar = c.getHeaderField("Location") ?: return c
            c.disconnect()
            val nueva = URI(actual.toString()).resolve(lugar.replace(" ", "%20")).toURL()
            // Pasar de http a https en el mismo servidor es lo normal detrás de un proxy: se repite el envío allí, con las mismas credenciales.
            val aSegura = nueva.host.equals(actual.host, true) && actual.protocol == "http" && nueva.protocol == "https"
            if (aSegura) { actual = nueva; return@repeat }
            if (cuerpo != null) throw FalloRed("El servidor redirige a otra dirección: revisa si es http o https", codigo)
            if (nueva.host != actual.host || nueva.port != actual.port || nueva.protocol != actual.protocol) actuales = actuales.filterKeys { it.lowercase() !in privadas }
            actual = nueva
        }
        throw FalloRed("Demasiadas redirecciones")
    }

    /** [cuanto] es lo que dice el servidor que va a llegar: reservarlo de una vez evita copiar varias veces algo grande. */
    private fun leer(entrada: InputStream, limite: Int, cuanto: Int): ByteArray {
        val salida = ByteArrayOutputStream(cuanto.coerceIn(32, limite))
        val trozo = ByteArray(32 * 1024)
        while (true) {
            val n = entrada.read(trozo)
            if (n < 0) return salida.toByteArray()
            salida.write(trozo, 0, n)
            if (salida.size() > limite) throw FalloRed("La respuesta es demasiado grande")
        }
    }
}
