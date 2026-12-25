package com.bisel.nucleo

import kotlinx.serialization.json.JsonElement

/** Para qué sirve una imagen. Es igual para los juegos que para las consolas. */
enum class Arte(val nombre: String, /** Subcarpeta, con los mismos nombres que usa ES-DE. */ val carpeta: String) {
    PORTADA("Carátula", "covers"), FONDO("Fondo", "fanart"), LOGO("Logo", "marquees"), ICONO("Icono", "icons")
}

/** Una imagen que ofrece un sitio para elegirla a mano. */
data class Hallazgo(
    val url: String,
    /** De dónde sale, ya escrito para leerlo. */
    val fuente: String,
    val titulo: String = "",
    /** Versión pequeña para la rejilla, si el sitio la da. */
    val miniatura: String? = null,
    /** Autor y licencia, cuando la hay. */
    val credito: String = "",
    /** Ficha completa del juego: al elegir su carátula se ponen también los datos. */
    val datos: Datos? = null
)

/** Estilos de dibujo de las consolas que publica Libretro. */
enum class Dibujo(val nombre: String, internal val carpeta: String) {
    PLANO("Plano, a color", "flatux"), DETALLE("Detallado", "systematic"), CLASICO("Clásico", "retrosystem"),
    LINEAS("De líneas", "automatic"), PIXELES("Píxeles", "dot-art"), SILUETA("Silueta", "monochrome")
}

/** Dibujos de consolas de RetroArch, sin cuenta. Licencia CC BY 4.0. */
object DibujosLibretro {
    const val CREDITO = "RetroArch, CC BY 4.0"

    fun url(c: Consola, d: Dibujo): String? {
        // A algún estilo le falta la PS3 o un teléfono: ahí se usa el plano.
        val estilo = when {
            c.id == "ps3" && (d == Dibujo.DETALLE || d == Dibujo.LINEAS) -> Dibujo.PLANO
            c.id == Consolas.ANDROID && (d == Dibujo.CLASICO || d == Dibujo.LINEAS) -> Dibujo.PLANO
            else -> d
        }
        val nombre = when (c.id) {
            "switch" -> "Nintendo - Switch"
            "arcade" -> "MAME"
            "pc" -> "DOS"
            Consolas.ANDROID -> if (estilo == Dibujo.PIXELES || estilo == Dibujo.SILUETA) "Google - Android (Misc)" else "Mobile - J2ME"
            else -> c.libretro ?: return null
        }
        return "https://raw.githubusercontent.com/libretro/retroarch-assets/HEAD/xmb/${estilo.carpeta}/png/${Red.codificar(nombre)}.png"
    }

    fun todos(c: Consola): List<Hallazgo> = Dibujo.entries.mapNotNull { d -> url(c, d)?.let { Hallazgo(it, "Libretro", d.nombre, credito = CREDITO) } }.distinctBy { it.url }
}

/** Fotos y logos de consolas de Wikimedia Commons, sin cuenta. Cada imagen trae su autor y su licencia. */
object Commons {
    private const val API = "https://commons.wikimedia.org/w/api.php"

    fun buscar(texto: String, ancho: Int, limite: Int = 24): List<Hallazgo> = leer(
        Red.exigir(
            "$API?" + Red.consulta(
                "action" to "query", "format" to "json", "formatversion" to 2, "generator" to "search", "gsrsearch" to texto, "gsrnamespace" to 6, "gsrlimit" to limite,
                "prop" to "imageinfo", "iiprop" to "url|size|mime|extmetadata", "iiurlwidth" to ancho, "iiextmetadatafilter" to "Artist|LicenseShortName"
            ), espera = 30_000
        ).json
    )

    internal fun leer(j: JsonElement): List<Hallazgo> = j.en("query").en("pages").lista.sortedBy { it.entero("index") ?: 99 }.mapNotNull { p ->
        val i = p.en("imageinfo").lista.firstOrNull() ?: return@mapNotNull null
        if (i.texto("mime") !in listOf("image/png", "image/jpeg", "image/svg+xml", "image/webp")) return@mapNotNull null
        val url = i.texto("thumburl") ?: i.texto("url") ?: return@mapNotNull null
        val m = i.en("extmetadata")
        val autor = m.en("Artist").texto("value")?.replace(Regex("<[^>]+>"), "")?.replace(Regex("\\s+"), " ")?.trim()?.take(40)
        Hallazgo(url, "Wikimedia", p.texto("title")?.removePrefix("File:")?.substringBeforeLast('.')?.replace('_', ' ') ?: "", credito = listOfNotNull(autor?.ifEmpty { null }, m.en("LicenseShortName").texto("value")).joinToString(", "))
    }

    fun consola(c: Consola, arte: Arte): List<Hallazgo> = when (arte) {
        Arte.PORTADA, Arte.FONDO -> buscar("${c.nombre} console \"Evan-Amos\"", if (arte == Arte.FONDO) 1600 else 960)
        Arte.LOGO -> buscar("${c.nombre} logo filemime:svg", 960)
        Arte.ICONO -> emptyList()
    }
}
