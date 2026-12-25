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
    val discos: List<String> = emptyList()
) {
    /** Nombre del archivo sin extensión, tal y como está en el disco. */
    val nombreArchivo: String
        get() = ruta.substringAfterLast('/').let { if (it.contains('.')) it.substringBeforeLast('.') else it }
}

/** Cómo recibe el emulador la ROM. */
enum class Entrega {
    /** URI de contenido en los datos del intent, con permiso de lectura. */
    URI,

    /** Ruta absoluta en un extra. */
    RUTA,

    /** RetroArch: ruta, núcleo y configuración en extras. */
    RETROARCH,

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
    /** Nombre del extra que lleva la ruta o la URI. */
    val extra: String? = null,
    /** El emulador reparte por sí mismo la imagen entre las dos pantallas. */
    val dosPantallas: Boolean = false,
    /** Núcleo de RetroArch por consola. */
    val nucleos: Map<String, String> = emptyMap(),
    /** Repositorio desde el que se actualiza, para la pantalla de apps. */
    val origen: String? = null
)

enum class Destino { AUTOMATICO, ARRIBA, ABAJO }

/** Lo que hay que pedirle a Android para abrir un juego. No depende de Android, para poder probarlo. */
data class Orden(
    val paquete: String,
    val actividad: String?,
    val accion: String,
    val extras: Map<String, String>,
    /** Ruta del archivo que debe viajar como URI de contenido, si procede. */
    val archivoUri: String?,
    /** Extra que repite la URI como texto, si el emulador lo pide. */
    val extraUri: String?
)
