package com.bisel.nucleo

import java.io.IOException
import java.net.InetSocketAddress
import java.net.URL
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.Base64
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Lo que un PC con Sunshine, Apollo o Vibepollo dice de sí mismo sin pedirle permiso. */
data class InfoAnfitrion(val nombre: String, val uuid: String, val mac: String, val ocupado: Boolean)

/** Un juego o programa de los que ofrece el PC. */
data class AppAnfitrion(val nombre: String, val id: String? = null, val uuid: String? = null, private val orden: String = "") {
    /** Lanzadores, apagados y demás: no son juegos. El escritorio sí se queda, porque se usa. */
    val auxiliar: Boolean get() = nombre.trim().lowercase() in AUXILIARES || APAGAR.containsMatchIn(orden)

    private companion object {
        val AUXILIARES = setOf(
            "sleep", "sleep pc", "shutdown", "shutdown pc", "shut down pc", "restart", "restart pc", "reboot pc", "hibernate", "hibernate pc", "lock pc", "log off", "sign out", "terminate", "input only",
            "remote input", "remote monitor", "virtual desktop", "virtual display", "lossless scaling", "wallpaper engine", "msi afterburner", "discord"
        )
        val APAGAR = Regex("""(^|[\s\\/"])(shutdown(\.exe)?\s+/[srhl]|rundll32(\.exe)?\s+powrprof|systemctl\s+(suspend|poweroff|reboot))""", RegexOption.IGNORE_CASE)
    }
}

/** El certificado del PC no es el que tenía cuando se añadió. */
class CertificadoCambiado : IOException("El certificado del PC ha cambiado")

/**
 * La página de administración de Sunshine y sus derivados. Pide el usuario y la contraseña que se pusieron al instalarlo.
 * El certificado lo hace cada PC para sí mismo: se acepta el primero que se ve y, desde entonces, solo ese.
 */
class Anfitrion(private val direccion: String, private val usuario: String, private val clave: String, huella: String? = null, private val puerto: Int = 47990) {
    var huella: String? = huella
        private set
    private var galleta: String? = null

    private inner class SoloElSuyo : X509TrustManager {
        override fun checkClientTrusted(c: Array<out X509Certificate>?, t: String?) = throw CertificateException()
        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        override fun checkServerTrusted(c: Array<out X509Certificate>?, t: String?) {
            val h = MessageDigest.getInstance("SHA-256").digest((c?.firstOrNull() ?: throw CertificateException()).encoded).joinToString("") { "%02x".format(it) }
            if (huella == null) huella = h else if (huella != h) throw CertificateException(CertificadoCambiado())
        }
    }

    private class Contestacion(val codigo: Int, val texto: String, val galleta: String?)

    private fun pedir(ruta: String, metodo: String = "GET", cuerpo: String? = null, conClave: Boolean = true): Contestacion {
        val c = URL("https://$direccion:$puerto$ruta").openConnection(java.net.Proxy.NO_PROXY) as HttpsURLConnection
        try {
            c.sslSocketFactory = SSLContext.getInstance("TLS").apply { init(null, arrayOf(SoloElSuyo()), null) }.socketFactory
            // El nombre de un certificado propio no coincide nunca con la dirección: lo que vale es la huella.
            c.setHostnameVerifier { _, _ -> true }
            c.connectTimeout = 4_000
            c.readTimeout = 10_000
            c.instanceFollowRedirects = false
            c.requestMethod = metodo
            c.setRequestProperty("Accept", "application/json")
            if (galleta != null) c.setRequestProperty("Cookie", galleta) else if (conClave) c.setRequestProperty("Authorization", "Basic " + Base64.getEncoder().encodeToString("$usuario:$clave".toByteArray()))
            if (cuerpo != null) { c.doOutput = true; c.setRequestProperty("Content-Type", "application/json"); c.outputStream.use { it.write(cuerpo.toByteArray()) } }
            val n = c.responseCode
            val t = (if (n < 400) c.inputStream else c.errorStream)?.use { it.readNBytes(4 * 1024 * 1024).toString(Charsets.UTF_8) } ?: ""
            return Contestacion(n, t, c.getHeaderField("Set-Cookie"))
        } catch (e: IOException) {
            if (generateSequence<Throwable>(e) { it.cause }.any { it is CertificadoCambiado }) throw CertificadoCambiado()
            throw e
        } finally {
            c.disconnect()
        }
    }

    /** Sunshine acepta la clave en cada petición; Apollo solo una sesión. Se prueba lo primero y, si no, lo segundo. */
    fun apps(): List<AppAnfitrion> {
        var r = pedir("/api/apps")
        if (r.codigo == 401 || r.codigo in 300..399) {
            val datos = Json.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), kotlinx.serialization.json.JsonObject(mapOf("username" to JsonPrimitive(usuario), "password" to JsonPrimitive(clave))))
            galleta = runCatching { pedir("/api/login", "POST", datos, false) }.getOrNull()?.takeIf { it.codigo in 200..299 }?.galleta?.substringBefore(';')?.takeIf { it.startsWith("auth=") && it.length > 5 }
            if (galleta != null) r = pedir("/api/apps")
        }
        if (r.codigo == 401 || r.codigo in 300..399) throw FalloRed("El PC no acepta ese usuario o esa contraseña. Son los de la página de Sunshine o Apollo", 401)
        if (r.codigo !in 200..299) throw FalloRed("El PC ha contestado con un error (${r.codigo})", r.codigo)
        return leerApps(runCatching { Json.parseToJsonElement(r.texto) }.getOrElse { throw FalloRed("El PC no ha dado su lista de juegos") })
    }

    companion object {
        const val PUERTO = 47989

        internal fun leerApps(j: JsonElement): List<AppAnfitrion> = j.en("apps").lista.mapNotNull { a ->
            AppAnfitrion(
                a.texto("name")?.trim()?.ifEmpty { null } ?: return@mapNotNull null,
                ((a.objeto?.get("id") as? JsonPrimitive)?.contentOrNull)?.takeIf { it.toIntOrNull() != null && it.toInt() > 0 }, a.texto("uuid")?.ifEmpty { null },
                (listOfNotNull(a.texto("cmd")) + a.textos("detached")).joinToString(" ")
            )
        }

        internal fun leerInfo(xml: String): InfoAnfitrion? {
            fun de(que: String) = Regex("<$que>([^<]{0,256})</$que>").find(xml)?.groupValues?.get(1)?.trim()?.replace("&amp;", "&")?.replace("&lt;", "<")?.replace("&gt;", ">")?.replace("&apos;", "'")?.replace("&quot;", "\"")
            val uuid = de("uniqueid")?.ifEmpty { null } ?: return null
            // Solo dice su dirección física a quien ya está emparejado; a los demás, ceros.
            return InfoAnfitrion(de("hostname")?.ifEmpty { null } ?: "PC", uuid, de("mac")?.takeIf { m -> m.any { it.isLetterOrDigit() && it != '0' } } ?: "", de("state")?.endsWith("_BUSY") == true)
        }

        /** Nulo si ahí no hay ningún PC preparado para el streaming. */
        fun info(direccion: String, puerto: Int = PUERTO): InfoAnfitrion? = runCatching {
            java.net.Socket().use { s ->
                s.connect(InetSocketAddress(direccion, puerto), 1_500)
                s.soTimeout = 3_000
                s.getOutputStream().write("GET /serverinfo HTTP/1.0\r\nHost: $direccion:$puerto\r\nConnection: close\r\n\r\n".toByteArray())
                leerInfo(s.getInputStream().readNBytes(64 * 1024).toString(Charsets.UTF_8))
            }
        }.getOrNull()
    }
}

/**
 * Un juego que corre en otro PC, como archivo pequeño. Es el formato .art de Nightjar y Artemis: vale lo mismo lo que
 * exportan ellos que lo que crea Bisel, y otros frontends también lo entienden.
 */
data class EntradaStreaming(val equipo: String, val nombreEquipo: String, val app: String, val id: String? = null, val uuid: String? = null, val deBisel: Boolean = false) {
    fun texto(): String = buildString {
        append("# Juego en otro PC\n")
        fun linea(k: String, v: String?) { if (!v.isNullOrBlank()) append("[$k] ${v.replace(Regex("[\r\n]"), " ").trim()}\n") }
        linea("host_uuid", equipo); linea("host_name", nombreEquipo); linea("app_uuid", uuid); linea("app_name", app); linea("app_id", id)
        if (deBisel) linea("bisel", "1")
    }

    /** Lo que esperan Nightjar, Artemis y Moonlight. */
    val extras: Map<String, Any> get() = buildMap {
        if (equipo.isNotEmpty()) put("UUID", equipo)
        if (nombreEquipo.isNotEmpty()) put("Name", nombreEquipo)
        uuid?.let { put("AppUuid", it) }
        id?.let { put("AppId", it) }
        if (app.isNotEmpty()) put("AppName", app)
    }

    fun mismaApp(o: EntradaStreaming) = equipo.equals(o.equipo, true) && (uuid != null && uuid.equals(o.uuid, true) || id != null && id == o.id || app.equals(o.app, true))

    companion object {
        fun leer(texto: String): EntradaStreaming? {
            val v = texto.removePrefix("\uFEFF").lines().mapNotNull { l -> Regex("""^\s*\[([^\]]+)]\s*(.+?)\s*$""").find(l)?.let { it.groupValues[1].trim().lowercase() to it.groupValues[2] } }.toMap()
            if (v["host_uuid"] == null && v["host_name"] == null) return null
            return EntradaStreaming(v["host_uuid"] ?: "", v["host_name"] ?: "", v["app_name"] ?: "", v["app_id"], v["app_uuid"], v["bisel"] == "1")
        }
    }
}

/** Los accesos directos que crean Nightjar, Artemis y Moonlight. Su identificador dice de qué PC y de qué juego son. */
object AccesoStreaming {
    // Nightjar añade el puerto al PC si no es el de siempre, y marca con «recent:» los últimos que se han jugado.
    private val forma = Regex("""^(recent:)?([0-9a-fA-F-]{36})(#[0-9]{1,5})?(?::app:([^:]+)|:id:(-?[0-9]+)|(-?[0-9]+))$""")

    /** Nulo si no es un juego: el acceso a un PC entero, o el de Continuar. */
    fun leer(id: String, nombre: String): EntradaStreaming? {
        val (reciente, pc, puerto, uuid, num, viejo) = forma.find(id)?.destructured ?: return null
        // Un número pegado al puerto sería el puerto, no un juego.
        if (puerto.isNotEmpty() && viejo.isNotEmpty()) return null
        // «Hades (Torre)» en los que se crean a mano. En los recientes, el paréntesis es del propio título.
        val conPc = reciente.isEmpty() && nombre.endsWith(")") && " (" in nombre
        val titulo = if (conPc) nombre.substringBeforeLast(" (") else nombre
        if (titulo.isBlank()) return null
        return EntradaStreaming(pc + puerto, if (conPc) nombre.substringAfterLast(" (").removeSuffix(")") else "", titulo.trim(), num.ifEmpty { viejo }.ifEmpty { null }, uuid.ifEmpty { null })
    }
}

/** Cómo va cada juego de PC en GameNative, según lo que votan quienes lo usan. Datos públicos de GameNative/gamenative-compat. */
object Compatibilidad {
    const val DIRECCION = "https://raw.githubusercontent.com/GameNative/gamenative-compat/HEAD/data/worklist.json"

    private val veredictos = mapOf(
        "WORKS" to "Funciona", "MIXED" to "A algunos les va", "FIRST_RUN_FRICTION" to "Falla la primera vez, luego va", "FIX_PENDING" to "Recién arreglado", "LIKELY_BROKEN" to "Seguramente no funciona", "BROKEN" to "No funciona"
    )

    /** Por tienda y número, como "STEAM:620". */
    fun leer(j: JsonElement): Map<String, String> = j.en("games").lista.mapNotNull { g ->
        val v = g.texto("verdict")?.takeIf { it in veredictos } ?: return@mapNotNull null
        val app = g.texto("app_id") ?: return@mapNotNull null
        "${g.texto("store") ?: "STEAM"}:${app.substringAfter('_')}" to v
    }.toMap()

    fun texto(veredicto: String): String = veredictos[veredicto] ?: veredicto
}
