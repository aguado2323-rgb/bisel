package com.bisel.nucleo

import java.io.File

/**
 * Juegos de PC como archivos pequeños: el mismo formato que exportan GameNative y DroidDeck (el número
 * del juego en su tienda) y Nightjar (una entrada .art con el equipo y la app).
 */
object JuegosPc {
    private val tiendas = mapOf("steam" to "STEAM", "gog" to "GOG", "epic" to "EPIC", "amazon" to "AMAZON", "pcgame" to "CUSTOM_GAME")

    val extensiones = tiendas.keys + "art"

    fun numero(contenido: String): String? = Regex("""\d{1,20}""").find(contenido.lineSequence().firstOrNull { it.isNotBlank() } ?: "")?.value

    fun tienda(ruta: String): String = tiendas[ruta.substringAfterLast('.').lowercase()] ?: "STEAM"

    /** Crea la entrada de un juego de Steam. */
    fun crear(carpeta: File, titulo: String, app: Int): File {
        carpeta.mkdirs()
        val nombre = Romm.nombreSeguro(titulo.replace('/', ' ').replace('\\', ' '))
        return File(carpeta, "$nombre.steam").also { it.writeText(app.toString()) }
    }
}
