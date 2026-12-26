package com.bisel.nucleo

import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.SecureRandom
import kotlin.concurrent.thread

/**
 * Página para escribir en la consola desde el móvil, útil con las claves largas. Solo existe mientras se
 * está escribiendo, solo se llega desde la red de casa y la dirección lleva una palabra que cambia cada vez.
 */
class DesdeMovil(private val titulo: String, private val explicacion: String, private val alRecibir: (String) -> Unit) {
    private val palabra = SecureRandom().let { r -> (1..5).map { LETRAS[r.nextInt(LETRAS.length)] }.joinToString("") }
    private val puerta: ServerSocket = (8765..8775).firstNotNullOfOrNull { runCatching { ServerSocket(it) }.getOrNull() } ?: ServerSocket(0)

    val puerto: Int get() = puerta.localPort
    val ruta: String get() = "/$palabra"

    /** Nulo si la consola no está en ninguna red. */
    val direccion: String? = ip()?.let { "http://$it:$puerto$ruta" }

    init {
        thread(isDaemon = true, name = "desde-movil") {
            while (!puerta.isClosed) {
                val s = runCatching { puerta.accept() }.getOrNull() ?: break
                thread(isDaemon = true) { runCatching { s.use(::atender) } }
            }
        }
    }

    fun cerrar() { runCatching { puerta.close() } }

    private fun atender(s: Socket) {
        s.soTimeout = 10_000
        val entrada = s.getInputStream().buffered()
        fun linea(): String {
            val b = StringBuilder()
            while (b.length < 8_000) { val c = entrada.read(); if (c < 0 || c == '\n'.code) break; if (c != '\r'.code) b.append(c.toChar()) }
            return b.toString()
        }
        val (metodo, camino) = linea().split(' ').let { (it.getOrNull(0) ?: "") to (it.getOrNull(1) ?: "") }
        var largo = 0
        var renglones = 0
        while (renglones++ < 100) {
            val l = linea()
            if (l.isEmpty()) break
            if (l.startsWith("content-length:", true)) largo = l.substringAfter(':').trim().toIntOrNull() ?: 0
        }
        fun responder(codigo: String, cuerpo: String) {
            val b = cuerpo.toByteArray()
            s.getOutputStream().apply {
                write("HTTP/1.1 $codigo\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${b.size}\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n".toByteArray())
                write(b)
                flush()
            }
        }
        if (camino.substringBefore('?') != ruta) return responder("404 Not Found", "")
        if (metodo != "POST") return responder("200 OK", pagina())
        val cuerpo = String(entrada.readNBytes(largo.coerceIn(0, 20_000)), Charsets.UTF_8)
        val texto = cuerpo.split('&').firstOrNull { it.startsWith("t=") }?.let { URLDecoder.decode(it.drop(2), "UTF-8") }?.trim()?.take(400) ?: ""
        if (texto.isNotEmpty()) alRecibir(texto)
        responder("200 OK", if (texto.isEmpty()) pagina() else pagina("Enviado. Ya lo tienes en la consola."))
    }

    private fun limpio(t: String) = t.replace("&", "&amp;").replace("<", "&lt;").replace("\"", "&quot;")

    private fun pagina(hecho: String? = null) = """<!doctype html><html lang="${if (Textos.ingles) "en" else "es"}"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Bisel</title>
<style>body{margin:0;background:#000;color:#f5f5f2;font:17px/1.45 system-ui,sans-serif}main{max-width:32rem;margin:0 auto;padding:12vh 24px}h1{font-size:30px;line-height:1.1;margin:0 0 10px}p{color:#a5a5a1;margin:0 0 24px}
input{width:100%;box-sizing:border-box;font:inherit;font-size:18px;padding:16px;border:2px solid #2b2b2e;border-radius:12px;background:#121214;color:inherit}input:focus{outline:0;border-color:#ff7033}
button{margin-top:14px;width:100%;font:inherit;font-weight:700;padding:16px;border:0;border-radius:12px;background:#f5f5f2;color:#000}</style>
<main><h1>${limpio(Textos.de(hecho ?: titulo))}</h1>${if (hecho == null) "<p>${limpio(Textos.de(explicacion))}</p><form method=\"post\"><input name=\"t\" autofocus autocomplete=\"off\" autocapitalize=\"none\" spellcheck=\"false\"><button>${Textos.de("Enviar a la consola")}</button></form>" else "<p>${Textos.de("Puedes cerrar esta página.")}</p>"}</main></html>"""

    companion object {
        private const val LETRAS = "abcdefghjkmnpqrstuvwxyz23456789"

        fun ip(): String? = runCatching {
            NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback && !it.isVirtual }.sortedBy { if (it.name.startsWith("wlan") || it.name.startsWith("eth")) 0 else 1 }
                .flatMap { it.inetAddresses.toList() }.firstOrNull { it is Inet4Address && it.isSiteLocalAddress }?.hostAddress
        }.getOrNull()
    }
}
