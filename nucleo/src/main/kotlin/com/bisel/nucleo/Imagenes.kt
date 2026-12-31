package com.bisel.nucleo

import kotlinx.serialization.json.JsonElement

/** Para qué sirve una imagen. Es igual para los juegos que para las consolas. */
enum class Arte(val nombre: String, /** Subcarpeta, con los mismos nombres que usa ES-DE. */ val carpeta: String) {
    PORTADA("Carátula", "covers"), FONDO("Imagen ancha", "fanart"), LOGO("Logo", "marquees"), ICONO("Icono", "icons")
}

/** Se añade al nombre del sitio cuando la imagen es una captura y no arte. */
const val CAPTURA = ", captura"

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
            (c.id == "ps3" || c.id == "ps5") && (d == Dibujo.DETALLE || d == Dibujo.LINEAS) -> Dibujo.PLANO
            c.id == Consolas.ANDROID && (d == Dibujo.CLASICO || d == Dibujo.LINEAS) -> Dibujo.PLANO
            else -> d
        }
        val nombre = when (c.id) {
            "switch", "switch2" -> "Nintendo - Switch"
            "arcade" -> "MAME"
            "pc" -> "DOS"
            // Aún no la han dibujado. La foto es la suya.
            "ps5" -> "Sony - PlayStation 3"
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

    /** Fotos escogidas de cada consola, casi todas recortadas sobre transparente. La primera es la que se pone sola. */
    internal val fotos = mapOf(
        "switch2" to "Nintendo Switch 2.png|Nintendo Switch 2 console.png|Nintendo Switch 2 with Joy-Con 2.png",
        "switch" to "Nintendo-Switch-wJoyCons-BlRd-Standing-FL.png|Nintendo-Switch-Console-Docked-wJoyConRB.png|Nintendo-Switch-wJoyCons-Gray-Standing-FL.png",
        "ps3" to "PS3-slim-console.png|Ps3-fat-console.png|PS3-Fat-Console-Vert.png|PS3-Slim-Console-Vert.png|PS3 controller.png",
        "xbox360" to "Xbox-360-Pro-wController.png|Xbox-360-Elite-Console-Set.png",
        "ps2" to "PS2-Fat-Console-Set.png|PS2-Versions.png|PS2-Slim-Console-Set.png|PS2-slim-console.png",
        "psx" to "PSX-Console-wController.png|PSone-Console-Set-NoLCD.png|PSX-Original-Controller.png|PSX-DualShock.png|PSX-Memory-Card.png",
        "psp" to "Sony-PSP-1000-Body.png|PSP-2000-trans.png|PSP-3000-Silver.png|PSP-Go-FL-Open.png|PSP-1000.png",
        "vita" to "PlayStation-Vita-1101-FL.png|PlayStation-Vita-1101-FL.jpg|PlayStation-Vita-2001-FL.jpg|PlayStation-Vita-1101-FR.jpg",
        "3ds" to "Nintendo-3DS-AquaOpen.png|Nintendo-3DS-XL-angled.png|New-Nintendo-3DS-XL-Black.png",
        "nds" to "Nintendo-DS-Lite-Black-Open.png|Nintendo-DS-Fat-Blue.png|Nintendo-DS-Lite-w-stylus.png|Nintendo DS montage.png",
        "gba" to "Nintendo-Game-Boy-Advance-Purple-FL.png|Nintendo-Game-Boy-Advance-Milky-Blue-FL.png|Nintendo-Game-Boy-Advance-Black-FL.png|Game-Boy-Advance-SP-Mk1-Blue.png|Game-Boy-Advance-SP-Mk2.png|Game-Boy-Micro.png",
        "gbc" to "Nintendo-Game-Boy-Color-FL.png|Game-Boy-Color-Purple.png|Nintendo Game Boy Color.png|Game-Boy-Color-Yellow.jpg",
        "gb" to "Game-Boy-FL.png|Game-Boy-Original.png|Game-Boy-Pocket-FL.png|Game-Boy-Light-FL.png",
        "wiiu" to "Wii U Console and Gamepad.png|Wii-U-Console-and-Gamepad.png|Nintendo-Wii-U-Console-FL.jpg|Nintendo Wii U Pro Controller Transparent.png",
        "wii" to "Wii-Console.png|Wii-console.png|Wii-console.jpg|Nintendo-Wii-Mini-Console-FL.jpg",
        "gc" to "GameCube-Console-Set.png|Gamecube-console.png|GameCube controller.png|GameCube-WaveBird-Silver.png",
        "n64" to "N64-Console-Set.png|Nintendo-64-Console-FL.png|N64-Console-Orange.jpg",
        "snes" to "SNES-Mod1-Console-Set.png|SNES-Model-2-Set.png|Nintendo-Super-Famicom-Set-FL.png|SNES US.png|Nintendo-Super-Famicom-Set-FL.jpg",
        "nes" to "NES-Console-Set.png|NES-Console-Set.jpg|Nintendo-Famicom-Console-Set-FL.png|Nintendo-Famicom-Console-Set-FL.jpg",
        "dreamcast" to "Dreamcast-Console-Set.png|Dreamcast-set.png|Dreamcast-Console-Set.jpg",
        "saturn" to "Sega-Saturn-Console-Set-Mk1.png|Sega-Saturn-JP-Mk1-Console-Set.png|Sega-Saturn-JP-Mk2-Console-Set.png|Sega-Saturn-Console-Set-Mk2.png",
        "megadrive" to "Sega-Mega-Drive-EU-Mk1-wController-FL.png|Sega-Mega-Drive-JP-Mk1-Console-Set.png|Mega-Drive-Genesis-Infobox.png|Sega-Genesis-Mod1-Set.png",
        "mastersystem" to "Sega-Master-System-Set.png|Sega-Master-System-Console-FL.png|Sega-Master-System-MkII-Console-FL.png",
        "gamegear" to "Sega-Game-Gear-WB.png|Game-Gear-Handheld.jpg",
        "arcade" to "Arcade cabinets.png|NAMCO's Pac-Man arcade.png|Donkey Kong arcade.jpg|Arcade game cabinets.jpg",
        "ps5" to "PlayStation 5 and DualSense with transparent background.png|PlayStation 5 with DualSense.png|Black and white Playstation 5 base edition with controller.png",
        "pc" to "Steam Deck (front).png|Steam Deck front.png|Desktop personal computer.jpg|Gaming PC.png",
        "android" to "Android robot.png|Android Robot POTY 2009.png|Android robot 2014.png"
    ).mapValues { it.value.split('|') }

    internal val logos = mapOf(
        "switch2" to "Nintendo Switch 2 logo.svg|Nintendo Switch 2 Logo.svg",
        "switch" to "Nintendo Switch logo.svg|Nintendo Switch Logo (without text).svg|Nintendo Switch Logo.svg",
        "ps3" to "PlayStation 3 logo on white (2009).svg|PlayStation 3 Logo.svg|Logo of the PlayStation 3 (2006–2009).svg",
        "xbox360" to "Xbox 360 logo.svg|Xbox 360 full logo.svg",
        "ps2" to "PlayStation 2 logo.svg", "psx" to "PlayStation wordmark (1994-2009).svg|PlayStation logo and wordmark.svg|Playstation logo colour.svg",
        "psp" to "PSP Logo.svg|PSP Go logo.svg", "vita" to "PlayStation Vita logo.svg", "3ds" to "Nintendo 3DS logo.svg|New Nintendo 3DS logo.svg|Nintendo 3DS XL logo.svg",
        "nds" to "Nintendo DS Logo.svg|Nintendo DS Lite logo.svg", "gba" to "Game Boy Advance logo.svg|Game Boy Advance SP logo.svg", "gbc" to "Game Boy Color logo.svg|Game Boy Color logo horizontal.svg",
        "gb" to "Nintendo Game Boy Logo.svg|Gameboy logo.svg|Game Boy Pocket Logo.svg", "wiiu" to "WiiU.svg|Nintendo-Wii-U-Logo.png", "wii" to "Wii.svg",
        "gc" to "Nintendo GameCube Official Logo.svg|Nintendo GameCube symbol logo.svg", "n64" to "Nintendo 64 wordmark.svg|Nintendo 64 logo.png|N64 logo.svg",
        "snes" to "Super Nintendo Entertainment System logo.svg|SNES logo.svg|Super Nintendo logo.svg|Super Famicom logo.svg", "nes" to "NES logo.svg|Nintendo Entertainment System logo.svg",
        "dreamcast" to "Dreamcast logo PAL.svg|Dreamcast logo Japan.svg|Dreamcast logo.svg", "saturn" to "Sega Saturn USA logo.svg|Sega Saturn Japanese logo with blue planet.svg|Sega Saturn Black Logo.svg",
        "megadrive" to "Sega Mega Drive Logo.svg|Mega Drive logo.svg|Sega Mega Drive logo.svg|Sega genesis logo.svg", "mastersystem" to "Master System Logo.svg|Sega Master System logo.svg",
        "gamegear" to "Game gear us-jp logo.svg|Game gear eu logo.svg",
        "ps5" to "PlayStation 5 logo and wordmark.svg|PlayStation 5 logo.svg",
        "pc" to "Steam icon logo.svg|Steam 2016 logo black.svg|Windows 11 logo.svg", "android" to "Android 2023 3D logo and wordmark.svg|Android logo 2019.svg|Android logo 2023 (stacked).svg|Android logo (2014-2019).svg"
    ).mapValues { it.value.split('|') }

    private fun pedir(ancho: Int, vararg datos: Pair<String, Any?>): JsonElement {
        repeat(3) { vez ->
            val j = Red.exigir(
                "$API?" + Red.consulta(
                    "action" to "query", "format" to "json", "formatversion" to 2, "prop" to "imageinfo", "iiprop" to "url|size|mime|extmetadata", "iiurlwidth" to ancho,
                    "iiextmetadatafilter" to "Artist|LicenseShortName", *datos
                ), espera = 30_000
            ).json
            // El buscador contesta a menudo que está ocupado, y al momento ya no lo está.
            if (j.en("error") == null) return j
            Thread.sleep(700L * (vez + 1))
        }
        throw FalloRed("El buscador de Wikimedia está saturado. Prueba dentro de un rato.", 503)
    }

    fun buscar(texto: String, ancho: Int, limite: Int = 24): List<Hallazgo> = leer(pedir(ancho, "generator" to "search", "gsrsearch" to texto, "gsrnamespace" to 6, "gsrlimit" to limite))

    /** Archivos concretos, en el orden pedido. Los que ya no existan se omiten. */
    fun archivos(nombres: List<String>, ancho: Int): List<Hallazgo> {
        val r = leer(pedir(ancho, "titles" to nombres.joinToString("|") { "File:$it" }))
        val orden = nombres.map { it.substringBeforeLast('.').replace('_', ' ') }
        return r.sortedWith(compareBy({ h -> orden.indexOfFirst { it.equals(h.titulo, true) }.let { if (it < 0) 99 else it } }, { if (it.url.endsWith(".png")) 0 else 1 }))
    }

    internal fun leer(j: JsonElement): List<Hallazgo> = j.en("query").en("pages").lista.sortedBy { it.entero("index") ?: 99 }.mapNotNull { p ->
        val i = p.en("imageinfo").lista.firstOrNull() ?: return@mapNotNull null
        if (i.texto("mime") !in listOf("image/png", "image/jpeg", "image/svg+xml", "image/webp")) return@mapNotNull null
        val url = i.texto("thumburl") ?: i.texto("url") ?: return@mapNotNull null
        val m = i.en("extmetadata")
        val autor = m.en("Artist").texto("value")?.replace(Regex("<[^>]+>"), "")?.replace(Regex("\\s+"), " ")?.trim()?.take(40)
        Hallazgo(url, "Wikimedia", p.texto("title")?.removePrefix("File:")?.substringBeforeLast('.')?.replace('_', ' ') ?: "", credito = listOfNotNull(autor?.ifEmpty { null }, m.en("LicenseShortName").texto("value")).joinToString(", "))
    }

    /** Solo las escogidas, sin pasar por el buscador. */
    fun elegidas(c: Consola, arte: Arte): List<Hallazgo> = (if (arte == Arte.LOGO) logos else fotos)[c.id]?.let { archivos(it, 960) }.orEmpty()

    /** Lo que escriba el usuario, tal cual. */
    fun libre(texto: String, arte: Arte): List<Hallazgo> = buscar(texto + if (arte == Arte.LOGO) " logo filetype:drawing" else " filetype:bitmap", if (arte == Arte.FONDO) 1600 else 960)

    fun consola(c: Consola, arte: Arte): List<Hallazgo> {
        val ancho = if (arte == Arte.FONDO) 1600 else 960
        val (elegidas, buscar) = when (arte) {
            Arte.PORTADA, Arte.FONDO -> fotos[c.id].orEmpty() to "intitle:\"${c.nombre}\" \"Evan-Amos\" -intitle:motherboard -intitle:board -intitle:cartridge"
            Arte.LOGO -> logos[c.id].orEmpty() to "intitle:\"${c.nombre}\" intitle:logo filetype:drawing"
            Arte.ICONO -> return emptyList()
        }
        val fijas = if (elegidas.isEmpty()) emptyList() else archivos(elegidas, ancho)
        // Lo buscado es un añadido: si el buscador no responde, quedan las escogidas.
        val mas = runCatching { buscar(buscar, ancho) }.getOrElse { if (fijas.isEmpty()) throw it else emptyList() }
        return (fijas + mas).distinctBy { it.titulo.lowercase() }
    }
}
