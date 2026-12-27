package com.bisel.nucleo

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

data class Equipo(val nombre: String, val tipo: Tipo, val direccion: String, val mac: String = "") {
    enum class Tipo(val nombre: String) { PC("PC"), PS5("PS5") }
}

/** [SIN_COMPROBAR]: aún no se le ha preguntado, que no es lo mismo que no haber contestado. */
enum class EstadoEquipo(val nombre: String) { ENCENDIDO("Encendido"), REPOSO("En reposo"), APAGADO("Apagado o sin conexión"), SIN_COMPROBAR("Sin comprobar") }

/** Una PlayStation que ha contestado en la red y, si está encendida, el juego que tiene puesto. */
data class Ps5(val nombre: String, val direccion: String, val estado: EstadoEquipo, val juego: String?, val tipo: String = "PS5")

/** Saber si el PC o la PS5 están encendidos y despertar el PC. */
object Equipos {
    fun mac(texto: String): ByteArray? {
        val limpio = texto.filter { it.isLetterOrDigit() }
        if (limpio.length != 12) return null
        return runCatching { ByteArray(6) { limpio.substring(it * 2, it * 2 + 2).toInt(16).toByte() } }.getOrNull()
    }

    /** Paquete mágico: seis veces FF y dieciséis veces la dirección. */
    fun paquete(mac: ByteArray): ByteArray = ByteArray(102) { if (it < 6) 0xFF.toByte() else mac[(it - 6) % 6] }

    fun despertar(e: Equipo) {
        val datos = paquete(mac(e.mac) ?: throw FalloRed("La dirección MAC no es válida"))
        val red = e.direccion.split('.').takeIf { it.size == 4 }?.take(3)?.joinToString(".")?.plus(".255")
        DatagramSocket().use { s ->
            s.broadcast = true
            listOfNotNull("255.255.255.255", red).forEach { d -> listOf(9, 7).forEach { p -> runCatching { s.send(DatagramPacket(datos, datos.size, InetAddress.getByName(d), p)) } } }
        }
    }

    fun estado(e: Equipo): EstadoEquipo = when (e.tipo) {
        // Puertos de Sunshine, Apollo y GeForce Experience.
        Equipo.Tipo.PC -> if (listOf(47989, 47984, 47990).any { abierto(e.direccion, it) }) EstadoEquipo.ENCENDIDO else EstadoEquipo.APAGADO
        Equipo.Tipo.PS5 -> preguntarPs5(e.direccion)
    }

    private fun abierto(direccion: String, puerto: Int) = runCatching { Socket().use { it.connect(InetSocketAddress(direccion, puerto), 900) }; true }.getOrDefault(false)

    private val PREGUNTA = "SRCH * HTTP/1.1\ndevice-discovery-protocol-version:00030010\n".toByteArray()

    /** Las PS5 que contesten en la red, estén encendidas o en reposo. */
    fun buscarPs5(espera: Int = 2_500, difusion: List<String> = emptyList()): List<Ps5> {
        val halladas = LinkedHashMap<String, Ps5>()
        runCatching {
            DatagramSocket().use { s ->
                s.broadcast = true
                s.soTimeout = 400
                val fin = System.currentTimeMillis() + espera
                var vuelta = 0
                while (System.currentTimeMillis() < fin) {
                    // Por wifi se pierden paquetes: se pregunta varias veces.
                    if (vuelta++ % 2 == 0) (listOf("255.255.255.255") + difusion).forEach { d -> runCatching { s.send(DatagramPacket(PREGUNTA, PREGUNTA.size, InetAddress.getByName(d), 9302)) } }
                    val r = DatagramPacket(ByteArray(1024), 1024)
                    runCatching { s.receive(r) }.onSuccess { leerFichaPs5(String(r.data, 0, r.length), r.address.hostAddress ?: "")?.let { halladas[it.direccion] = it } }
                }
            }
        }
        return halladas.values.toList()
    }

    /** Lo que cuenta de sí misma. Nulo si no contesta. */
    fun verPs5(direccion: String): Ps5? = runCatching {
        DatagramSocket().use { s ->
            s.soTimeout = 1_200
            s.send(DatagramPacket(PREGUNTA, PREGUNTA.size, InetAddress.getByName(direccion), 9302))
            val r = DatagramPacket(ByteArray(1024), 1024)
            s.receive(r)
            leerFichaPs5(String(r.data, 0, r.length), direccion)
        }
    }.getOrNull()

    internal fun leerFichaPs5(respuesta: String, direccion: String): Ps5? {
        val estado = leerPs5(respuesta).takeIf { it != EstadoEquipo.APAGADO } ?: return null
        val v = respuesta.lines().drop(1).mapNotNull { l -> l.split(':', limit = 2).takeIf { it.size == 2 }?.let { it[0].trim().lowercase() to it[1].trim() } }.toMap()
        if (v["host-type"]?.contains("PS", true) == false) return null
        return Ps5(v["host-name"] ?: v["host-type"] ?: "PS5", direccion, estado, v["running-app-name"]?.ifEmpty { null }, v["host-type"] ?: "PS5")
    }

    private fun preguntarPs5(direccion: String): EstadoEquipo = verPs5(direccion)?.estado ?: EstadoEquipo.APAGADO

    internal fun leerPs5(respuesta: String): EstadoEquipo = when (respuesta.lineSequence().first().split(' ').getOrNull(1)) {
        "200" -> EstadoEquipo.ENCENDIDO
        "620" -> EstadoEquipo.REPOSO
        else -> EstadoEquipo.APAGADO
    }
}
