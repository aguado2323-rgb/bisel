package com.bisel.nucleo

import java.io.File

/**
 * Juegos de PC como archivos pequeños: el mismo formato que exportan GameNative y DroidDeck (el número
 * del juego en su tienda) y Nightjar (una entrada .art con el equipo y la app).
 */
object JuegosPc {
    private val tiendas = mapOf("steam" to "STEAM", "gog" to "GOG", "epic" to "EPIC", "amazon" to "AMAZON", "pcgame" to "CUSTOM_GAME", "droiddeck" to "STEAM", "steamappid" to "STEAM",
        "xbox" to "XBOX", "ubisoft" to "UBISOFT", "ea" to "EA", "rockstar" to "ROCKSTAR", "battlenet" to "BATTLENET", "itch" to "ITCH", "gamejolt" to "GAMEJOLT")

    val extensiones = tiendas.keys + "art"

    /** El juego no corre aquí sino en otro PC. */
    fun esStreaming(ruta: String) = ruta.endsWith(".art", true)

    /** El número en Steam, si el archivo es de un juego de Steam. Los que DroidDeck da a los añadidos a mano no caben en un entero. */
    fun deSteam(ruta: String, contenido: String): Int? = if (tienda(ruta) != "STEAM" || esStreaming(ruta)) null else numero(contenido)?.toIntOrNull()

    fun numero(contenido: String): String? = Regex("""\[steamappid]\s*(\d{1,20})""", RegexOption.IGNORE_CASE).find(contenido)?.groupValues?.get(1) ?: Regex("""\d{1,20}""").find(contenido.lineSequence().firstOrNull { it.isNotBlank() } ?: "")?.value

    fun tienda(ruta: String): String = tiendas[ruta.substringAfterLast('.').lowercase()] ?: "STEAM"

    /** Crea la entrada de un juego de Steam. */
    fun crear(carpeta: File, titulo: String, app: Int): File {
        carpeta.mkdirs()
        val nombre = Romm.nombreSeguro(titulo.replace('/', ' ').replace('\\', ' '))
        return File(carpeta, "$nombre.steam").also { it.writeText(app.toString()) }
    }
}
