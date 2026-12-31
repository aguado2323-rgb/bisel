package com.bisel.nucleo

/** Una consola que el launcher reconoce a partir del nombre de la carpeta o de la extensión del archivo. */
data class Consola(
    val id: String,
    val nombre: String,
    val corto: String,
    /** Nombres de carpeta aceptados, en minúsculas y sin espacios ni signos. */
    val carpetas: Set<String>,
    val extensiones: Set<String>,
    /** Extensiones que solo usa esta consola: sirven para archivos sueltos fuera de su carpeta. */
    val exclusivas: Set<String> = emptySet(),
    /** La consola original tenía dos pantallas. */
    val dosPantallas: Boolean = false,
    /** Nombre del sistema en el repositorio de miniaturas de Libretro, si existe. */
    val libretro: String? = null
)

data class Juego(
    val id: String,
    val titulo: String,
    val consola: String,
    val ruta: String,
    /** Rutas de todos los discos, en orden, cuando el juego tiene más de uno. */
    val discos: List<String> = emptyList(),
    /** Está en RomM pero no en la consola. */
    val remoto: JuegoRomm? = null
) {
    /** Nombre del archivo sin extensión, tal y como está en el disco. */
    val nombreArchivo: String
        get() = if (consola == Consolas.ANDROID) ruta else ruta.substringAfterLast('/').let { if (it.contains('.')) it.substringBeforeLast('.') else it }
}

/** Cómo recibe el emulador la ROM. */
enum class Entrega {
    /** URI de contenido en los datos del intent, con permiso de lectura. */
    URI,

    /** Ruta absoluta en un extra. */
    RUTA,

    /** RetroArch: ruta, núcleo y configuración en extras. */
    RETROARCH,

    /** Juegos de PC: el archivo contiene el número del juego en su tienda. */
    TIENDA,

    /** Juego que la app ya tiene preparado: se le pide por su número o por el archivo que ella escribió. */
    PREPARADO,

    /** Juego en otro PC: el archivo dice en cuál y qué juego es. */
    ENTRADA,

    /** Solo se abre la app. */
    ABRIR
}

data class Emulador(
    val id: String,
    val nombre: String,
    val consolas: List<String>,
    /** Paquetes por orden de preferencia. Un asterisco final acepta cualquier terminación. */
    val paquetes: List<String>,
    val actividad: String? = null,
    val accion: String = "android.intent.action.VIEW",
    val entrega: Entrega = Entrega.URI,
    /** Tipo con el que hay que mandar el archivo. Desde Android 13, lo que no cuadra con lo que declara la app no le llega. */
    val tipo: String? = null,
    /** Nombre del extra que lleva la ruta o la URI. */
    val extra: String? = null,
    /** La URI va solo en [extra]: la app no declara que abra archivos, y Android no le daría el encargo. */
    val soloExtra: Boolean = false,
    /** El emulador reparte por sí mismo la imagen entre las dos pantallas. */
    val dosPantallas: Boolean = false,
    /** Núcleo de RetroArch por consola. */
    val nucleos: Map<String, String> = emptyMap(),
    /** Si no está vacío, solo abre archivos con estas extensiones. */
    val extensiones: Set<String> = emptySet(),
    /** Extras que se envían siempre. */
    val fijos: Map<String, Any> = emptyMap(),
    /** TIENDA: si el número viaja como entero, y el extra que lleva el nombre de la tienda. */
    val numerico: Boolean = false,
    val extraTienda: String? = null,
    /** De dónde se actualiza, por paquete. */
    val origenes: Map<String, Origen> = emptyMap(),
    val partidas: ReglaPartidas? = null,
    /** Guarda todas las partidas en una tarjeta común: copiarla pisaría las de otros juegos. */
    val tarjetaComun: Boolean = false
) {
    fun abre(juego: Juego): Boolean = juego.consola in consolas && (extensiones.isEmpty() || juego.ruta.substringAfterLast('.').lowercase() in extensiones)
}

enum class Destino { AUTOMATICO, ARRIBA, ABAJO }

/** Lo que hay que pedirle a Android para abrir un juego. No depende de Android, para poder probarlo. */
data class Orden(
    val paquete: String,
    val actividad: String?,
    val accion: String,
    /** Texto, entero o booleano. */
    val extras: Map<String, Any>,
    /** Ruta del archivo que debe viajar como URI de contenido, si procede. */
    val archivoUri: String?,
    /** Extra que repite la URI como texto, si el emulador lo pide. */
    val extraUri: String?,
    /** Tipo del archivo, si hay que decirlo. */
    val tipo: String? = null,
    /** La URI viaja en [extraUri] y no como dato. */
    val soloExtra: Boolean = false
)
