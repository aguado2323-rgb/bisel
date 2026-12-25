package com.bisel.nucleo

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

data class Equipo(val nombre: String, val tipo: Tipo, val direccion: String, val mac: String = "") {
    enum class Tipo(val nombre: String) { PC("PC"), PS5("PS5") }
}

enum class EstadoEquipo(val nombre: String) { ENCENDIDO("Encendido"), REPOSO("En reposo"), APAGADO("Apagado o sin conexión") }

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

    private fun preguntarPs5(direccion: String): EstadoEquipo = runCatching {
        DatagramSocket().use { s ->
            s.soTimeout = 1_200
            val pregunta = "SRCH * HTTP/1.1\ndevice-discovery-protocol-version:00030010\n".toByteArray()
            s.send(DatagramPacket(pregunta, pregunta.size, InetAddress.getByName(direccion), 9302))
            val r = DatagramPacket(ByteArray(1024), 1024)
            s.receive(r)
            leerPs5(String(r.data, 0, r.length))
        }
    }.getOrDefault(EstadoEquipo.APAGADO)

    internal fun leerPs5(respuesta: String): EstadoEquipo = when (respuesta.lineSequence().first().split(' ').getOrNull(1)) {
        "200" -> EstadoEquipo.ENCENDIDO
        "620" -> EstadoEquipo.REPOSO
        else -> EstadoEquipo.APAGADO
    }
}
