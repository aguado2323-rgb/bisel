package com.bisel.nucleo

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

class FalloRed(mensaje: String, val codigo: Int = 0) : IOException(mensaje)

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
class Parte(val nombre: String, val archivo: String?, val datos: ByteArray)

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
    ): Respuesta {
        val c = abrir(url, metodo, cabeceras, cuerpo, tipo, espera)
        try {
            val codigo = c.responseCode
            val entrada = if (codigo >= 400) c.errorStream else c.inputStream
            val datos = entrada?.use { leer(it, limite) } ?: ByteArray(0)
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
        val salida = ByteArrayOutputStream()
        partes.forEach { p ->
            val nombre = p.archivo?.replace("\"", "%22")?.replace("\r", "")?.replace("\n", "")
            salida.write("--$borde\r\nContent-Disposition: form-data; name=\"${p.nombre}\"".toByteArray())
            if (nombre != null) salida.write("; filename=\"$nombre\"\r\nContent-Type: application/octet-stream".toByteArray())
            salida.write("\r\n\r\n".toByteArray())
            salida.write(p.datos)
            salida.write("\r\n".toByteArray())
        }
        salida.write("--$borde--\r\n".toByteArray())
        return pedir(url, metodo, cabeceras, salida.toByteArray(), "multipart/form-data; boundary=$borde", espera)
    }

    /**
     * Descarga a [destino] pasando por un archivo .parte, que se aprovecha si la descarga anterior se
     * cortó. El destino solo aparece cuando está completo.
     */
    fun descargar(url: String, destino: File, cabeceras: Map<String, String> = emptyMap(), seguir: () -> Boolean = { true }, avance: (Long, Long) -> Unit = { _, _ -> }) {
        destino.parentFile?.mkdirs()
        val parte = File(destino.path + ".parte")
        // Solo se continúa si el servidor confirma que el archivo sigue siendo el mismo.
        val sello = File(destino.path + ".sello")
        val marca = if (sello.isFile) sello.readText() else ""
        if (marca.isEmpty()) parte.delete()
        val hecho = if (parte.isFile) parte.length() else 0L
        val extra = if (hecho > 0) mapOf("Range" to "bytes=$hecho-", "If-Range" to marca) else emptyMap()
        val c = abrir(url, "GET", cabeceras + extra, null, null, 60_000)
        try {
            val codigo = c.responseCode
            if (codigo == 416) {
                parte.delete()
                throw FalloRed("La descarga anterior no se podía continuar. Vuelve a intentarlo.", codigo)
            }
            if (codigo !in 200..299) throw FalloRed(explicar(codigo), codigo)
            val desde = if (codigo == 206) hecho else 0L
            if (codigo != 206) (c.getHeaderField("ETag")?.takeIf { it.startsWith("\"") } ?: c.getHeaderField("Last-Modified")).let { if (it != null) sello.writeText(it) else sello.delete() }
            val resto = c.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
            val total = if (resto >= 0) desde + resto else -1L
            RandomAccessFile(parte, "rw").use { archivo ->
                archivo.setLength(desde)
                archivo.seek(desde)
                val trozo = ByteArray(256 * 1024)
                var suma = desde
                c.inputStream.use { entrada ->
                    while (true) {
                        if (!seguir()) throw FalloRed("Descarga cancelada")
                        val n = entrada.read(trozo)
                        if (n < 0) break
                        archivo.write(trozo, 0, n)
                        suma += n
                        avance(suma, total)
                    }
                }
                if (total in 0 until Long.MAX_VALUE && suma != total) throw FalloRed("La descarga se ha cortado")
            }
            if (!parte.renameTo(destino)) throw IOException("No se puede guardar ${destino.name}")
            sello.delete()
        } finally {
            c.disconnect()
        }
    }

    /** Olvida lo que hubiera a medias de una descarga. */
    fun descartar(destino: File) { File(destino.path + ".parte").delete(); File(destino.path + ".sello").delete() }

    private fun abrir(url: String, metodo: String, cabeceras: Map<String, String>, cuerpo: ByteArray?, tipo: String?, espera: Int): HttpURLConnection {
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
                c.setFixedLengthStreamingMode(cuerpo.size)
                if (tipo != null) c.setRequestProperty("Content-Type", tipo)
                c.outputStream.use { it.write(cuerpo) }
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

    private fun leer(entrada: InputStream, limite: Int): ByteArray {
        val salida = ByteArrayOutputStream()
        val trozo = ByteArray(32 * 1024)
        while (true) {
            val n = entrada.read(trozo)
            if (n < 0) return salida.toByteArray()
            salida.write(trozo, 0, n)
            if (salida.size() > limite) throw FalloRed("La respuesta es demasiado grande")
        }
    }
}
