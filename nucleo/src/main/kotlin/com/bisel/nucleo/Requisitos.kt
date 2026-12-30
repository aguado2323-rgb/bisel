package com.bisel.nucleo

/** Lo que un emulador puede echar en falta para abrir los juegos de una consola, dicho para quien no lo sabe. */
object Requisitos {
    class Falta(val nombre: String, /** Sin ello no se abre ningún juego. */ val siempre: Boolean, val explicacion: String)

    private val deConsola = mapOf(
        "switch" to Falta("Claves de la Switch", true, "El archivo prod.keys de tu consola, que se carga dentro del emulador. Algunos juegos piden también el firmware."),
        "switch2" to Falta("Claves de la consola", true, "Se cargan dentro del emulador, con el firmware."),
        "ps3" to Falta("Firmware de PS3", true, "Se instala una vez, dentro del emulador."),
        "vita" to Falta("Firmware de PS Vita", true, "Se instala una vez, dentro del emulador."),
        "ps2" to Falta("BIOS de PS2", true, "Se elige una vez, dentro del emulador."),
        "psx" to Falta("BIOS de PlayStation", false, "Muchos emuladores no abren nada sin ella. Se elige una vez, dentro del emulador."),
        "saturn" to Falta("BIOS de Saturn", false, "Muchos juegos no abren sin ella. Va en la carpeta system de RetroArch."),
        "dreamcast" to Falta("BIOS de Dreamcast", false, "Casi todos van sin ella, pero no todos."),
        "arcade" to Falta("Archivos del juego", false, "Muchos necesitan además la BIOS de su placa, como neogeo.zip, en la misma carpeta. Y el juego tiene que ser de la versión que pide el núcleo."),
        "3ds" to Falta("Juego descifrado", true, "El emulador no abre los juegos tal como salen del cartucho: hay que descifrarlos antes."),
        "wiiu" to Falta("Claves de Wii U", false, "Los juegos en WUD y WUX necesitan su clave en el archivo keys.txt del emulador.")
    )

    private val discos = setOf("psx", "ps2", "ps3", "psp", "gc", "wii", "wiiu", "saturn", "dreamcast", "switch", "switch2", "3ds", "xbox360", "vita")

    fun de(consola: String): Falta? = deConsola[consola]

    /** Los juegos grandes hay que sacarlos del paquete: casi ningún emulador los abre dentro de uno. */
    fun comprimido(consola: String, ruta: String): Boolean = consola in discos && ruta.substringAfterLast('.').lowercase() in setOf("zip", "7z", "rar")
}
