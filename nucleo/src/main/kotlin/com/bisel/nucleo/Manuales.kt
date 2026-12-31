package com.bisel.nucleo

import java.io.IOException
import kotlinx.serialization.json.JsonElement

/**
 * Manuales de dos sitios que no piden cuenta: las listas oficiales de Nintendo, que son cortas pero a menudo están en español, e
 * Internet Archive. Allí cada uno lo sube quien quiere y lo titula a su manera, así que solo vale el que se llama como el
 * juego y dice de alguna forma que es de esa consola.
 */
object Manuales {
    private const val SITIO = "https://archive.org"
    private const val PARECIDO = .9

    /** Los hay escaneados a tanta resolución que no se podrían leer en una consola. */
    private const val TOPE = 150L * 1024 * 1024

    /** Un archivo del que se puede bajar. */
    internal data class Copia(val url: String, val idioma: Int, val region: Int, val tamano: Long)

    /** Una entrada del catálogo. */
    internal data class Entrada(val id: String, val titulo: String, val idioma: Int)

    /** Cómo se escribe cada consola, qué colecciones son solo suyas y qué entradas llevan dentro los manuales de muchos juegos. */
    private class Sitio(nombres: String, val colecciones: Set<String> = emptySet(), val paquete: String? = null) {
        val nombres = Regex("(?<![a-z0-9])(?:$nombres)(?![a-z0-9])")
    }

    private val sitios = mapOf(
        "ps3" to Sitio("ps3|playstation 3"),
        "xbox360" to Sitio("x360|xbox ?360", setOf("xbox360manuals")),
        "ps2" to Sitio("ps2|playstation 2", setOf("sonyplaystation2manuals", "ps2-kirklands-manual-labor")),
        "psx" to Sitio("psx|ps1|psone|playstation(?! ?(?:[2-5]|portable|vita))", setOf("playstationmanuals"), "SonyPlaystationManuals"),
        "psp" to Sitio("psp|playstation portable", paquete = "SonyPSPManuals"),
        "vita" to Sitio("ps ?vita|playstation vita"),
        "3ds" to Sitio("3 ?ds|n3ds", paquete = "Nintendo3DSManuals"),
        "nds" to Sitio("nds|(?<!3 )ds", paquete = "NintendoDSManuals"),
        "gba" to Sitio("gba|game ?boy advance", setOf("gameboyadvancemanuals", "tabor62gbamanual"), "NintendoGameBoyAdvanceManuals"),
        "gbc" to Sitio("gbc|game ?boy colou?r", paquete = "NintendoGameBoyColorManuals"),
        "gb" to Sitio("gb|game ?boy(?! ?(?:advance|colou?r))", paquete = "NintendoGameBoyManuals"),
        "wiiu" to Sitio("wii ?u"),
        "wii" to Sitio("wii(?! ?u(?![a-z0-9]))"),
        "gc" to Sitio("gc|ngc|gcn|game ?cube", paquete = "NintendoGameCubeManuals"),
        "n64" to Sitio("n64|nintendo 64", setOf("nintendo64manuals"), "Nintendo64GameManuals"),
        "snes" to Sitio("snes|sfc|super nintendo|super nes|super famicom", setOf("manuals_snes", "snes-kirklands-manual-labor")),
        "nes" to Sitio("nes|(?<!super )famicom|nintendo entertainment system", setOf("famicommanuals")),
        "dreamcast" to Sitio("dreamcast", setOf("segadreamcastmanuals")),
        "saturn" to Sitio("saturn", setOf("segasaturnmanuals")),
        "megadrive" to Sitio("genesis|mega ?drive", setOf("segagenesismanuals"), "SEGAGenesisMegaDriveManuals"),
        "mastersystem" to Sitio("master system|sms", setOf("sega_master_system_manuals"), "SEGAMasterSystemManuals"),
        "gamegear" to Sitio("game ?gear", paquete = "SEGAGameGearManuals"),
        "switch" to Sitio("nintendo switch|switch")
    )

    /**
     * Direcciones del manual de un juego, de la que más conviene a la que menos. Es perezosa: cada paso es otra consulta, y casi
     * siempre basta el primero. Lo que está en un idioma que el usuario no ha pedido, ni es inglés, va detrás de todo lo demás.
     * Si una consulta falla se sigue con las demás, y solo cuenta como fallo si al final no hay nada.
     */
    fun de(consulta: Consulta): Sequence<String> {
        val sitio = sitios[consulta.consola.id] ?: return emptySequence()
        return sequence {
            var fallo: IOException? = null
            var hay = false
            fun <T> probar(que: () -> T): T? = try { que() } catch (x: IOException) { if (fallo == null) fallo = x; null }
            suspend fun SequenceScope<String>.dar(l: List<Entrada>) = l.forEach { e -> probar { pdf(archivos(e.id), e.id) }?.let { hay = true; yield(it.url) } }
            val (legibles, resto) = busqueda(consulta.titulo)?.let { b -> probar { leer(Red.exigir(b).json, consulta) } }.orEmpty().partition { it.idioma < 2 }
            val oficiales = probar { deNintendo(consulta) }.orEmpty()
            // Primero lo que está en el idioma del usuario; a igual idioma, lo oficial.
            for (n in 0..1) {
                oficiales.filter { it.idioma == n }.forEach { hay = true; yield(it.url) }
                dar(legibles.filter { it.idioma == n }.take(3))
            }
            sitio.paquete?.let { p -> probar { deVarios(archivos(p), p, consulta) } }.orEmpty().take(2).forEach { hay = true; yield(it.url) }
            dar(resto.take(2))
            if (!hay) fallo?.let { throw it }
        }
    }

    /** Página de soporte con la lista de cada consola. GameCube y Game Boy Advance comparten la suya: ahí se distinguen por el nombre del archivo. */
    private class Lista(val url: String, val archivo: Regex? = null)

    private const val SOPORTE = "americas-support.nintendo.com/app/answers/detail/a_id"

    /** Las listas siguen enlazando a nintendo.com/consumer, que ya no existe: los mismos archivos están aquí, sin el «.pdf». */
    private const val ALMACEN = "https://csassets.nintendo.com/noaext/image/private/t_KA_PDF/"
    private val nintendo = mapOf(
        "3ds" to Lista("https://es-$SOPORTE/51845"), "wiiu" to Lista("https://es-$SOPORTE/51850"), "wii" to Lista("https://es-$SOPORTE/51848"), "nds" to Lista("https://en-$SOPORTE/16905"),
        "gc" to Lista("https://en-$SOPORTE/16961", Regex("/GCN", RegexOption.IGNORE_CASE)), "gba" to Lista("https://en-$SOPORTE/16961", Regex("/(?:AGB|GBA)", RegexOption.IGNORE_CASE))
    )

    private fun deNintendo(consulta: Consulta): List<Copia> = nintendo[consulta.consola.id]?.let { leerNintendo(Red.exigir(it.url).texto, consulta) }.orEmpty()

    private val fila = Regex("<tr[ >].*?</tr>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val enlace = Regex("""<a\s[^>]*?href=["']([^"']+)["'][^>]*>(.*?)</a>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

    /** Las tildes se pierden, que para comparar no hacen falta. */
    private fun llanoDeHtml(t: String) = Steam.sinHtml(t.replace(Regex("<[^>]+>"), " ").replace(Regex("&([a-zA-Z])(?:acute|grave|circ|tilde|uml|cedil);"), "$1")
        .replace(Regex("&#(\\d{1,5});")) { it.groupValues[1].toInt().toChar().toString() }.replace(Regex("&#x([0-9a-fA-F]{1,4});")) { it.groupValues[1].toInt(16).toChar().toString() })

    /** Una fila por juego, con el título y un enlace por idioma. Dos ediciones en la misma fila van separadas por una barra. */
    internal fun leerNintendo(html: String, consulta: Consulta): List<Copia> {
        val id = consulta.consola.id
        val buscado = limpio(consulta.titulo, id)
        return fila.findAll(html).flatMap { f ->
            val titulo = llanoDeHtml(f.value.replace(enlace, " ").replace("|", " "))
            if (titulo.split('/').none { Buscar.parecido(buscado, limpio(it, id)) >= PARECIDO }) return@flatMap emptyList()
            enlace.findAll(f.value).mapNotNull { m ->
                val url = m.groupValues[1].replace("&amp;", "&").replace(Regex("^http:"), "https:").replace(" ", "%20")
                val nombre = url.substringAfterLast('/').replace(Regex("\\.pdf$", RegexOption.IGNORE_CASE), "")
                if (!url.startsWith("https://") || !url.endsWith(".pdf", true) && ALMACEN !in url || nintendo[id]?.archivo?.containsMatchIn(url) == false) return@mapNotNull null
                // Hay enlaces con el francés y el español cambiados: si el archivo dice su idioma, manda él.
                val suyo = Regex("[_-](en|eng|es|esp|fr|fre)$", RegexOption.IGNORE_CASE).find(nombre)?.groupValues?.get(1)?.lowercase()?.take(2)
                Copia(if ("nintendo.com/consumer/" in url) ALMACEN + nombre else url, idioma(listOf(suyo ?: llanoDeHtml(m.groupValues[2])), ""), 0, 0)
            }.toList()
        }.sortedBy { it.idioma }.distinctBy { it.url }.toList()
    }

    private fun archivos(id: String) = Red.exigir("$SITIO/metadata/${Red.codificar(id)}/files", espera = 60_000).json.en("result")

    private val parentesis = Regex("""\([^)]*\)|\[[^\]]*]""")
    private val relleno = Regex("""(?<![a-z0-9])(?:instruction|instructions|manual|manuals|version|booklet|game scans?|scans?|disc|box|cart|\d+ ?dpi)(?![a-z0-9])""")
    private val otraCosa = Regex("""(?<![a-z0-9])(?:walkthrough|strategy|guide|guia|spieleberater|service|repair|magazine|poster|demo)(?![a-z0-9])""")
    private val signos = Regex("[^a-z0-9]+")

    private fun plano(texto: String) = Buscar.llano(texto).replace(signos, " ").trim()

    /** El título sin lo que le añade quien lo sube: «PSX - Juego (JP) Game Scans / Disc / Manual» es «juego». */
    internal fun limpio(titulo: String, consola: String): String {
        val t = plano(titulo.replace(parentesis, " "))
        fun quitar(s: String, r: Regex) = s.replace(r, " ").replace(signos, " ").trim().ifEmpty { s }
        return quitar(quitar(t, sitios.getValue(consola).nombres), relleno)
    }

    /** Las palabras que se piden. Sin números, que unos escriben VII y otros 7, ni lo que lleva apóstrofo. */
    internal fun busqueda(titulo: String): String? {
        val todas = titulo.replace(parentesis, " ").split(Regex("\\s+")).filter { "'" !in it && "’" !in it }.flatMap { plano(it).split(' ') }.filter { it.length > 1 }
        val palabras = todas.filter { p -> p !in setOf("the", "of", "and", "el", "la", "de", "los", "las", "vs") && !p.all(Char::isDigit) && !p.all { it in "ivx" } }.distinct().take(6)
        if (palabras.isEmpty()) return null
        val q = "mediatype:texts AND collection:manuals AND title:(${palabras.joinToString(" AND ")})"
        return "$SITIO/advancedsearch.php?" + Red.consulta("q" to q, "rows" to 300, "output" to "json") +
            listOf("identifier", "title", "language", "collection", "subject", "access-restricted-item").joinToString("") { "&fl%5B%5D=$it" }
    }

    /** Un campo puede venir suelto o en una lista. */
    private fun JsonElement?.sueltos(clave: String): List<String> = textos(clave).ifEmpty { listOfNotNull(texto(clave)) }

    private val idiomas = mapOf(
        Idioma.ESPANOL to setOf("spa", "es", "spanish", "espanol"), Idioma.INGLES to setOf("eng", "en", "english", "ingles"), Idioma.FRANCES to setOf("fre", "fra", "fr", "french", "frances", "francais"),
        Idioma.ALEMAN to setOf("ger", "deu", "de", "german"), Idioma.ITALIANO to setOf("ita", "it", "italian"), Idioma.PORTUGUES to setOf("por", "pt", "portuguese")
    )
    private val japones = Regex("""[(\[](?:jp|jpn|japan|ntsc-j)[)\]]""", RegexOption.IGNORE_CASE)

    /** 0, el del usuario; 1, inglés o sin decir; 2, otro. */
    private fun idioma(l: List<String>, titulo: String): Int {
        val dichos = l.flatMap { plano(it).split(' ') }
        return when {
            dichos.any { it in idiomas.getValue(Gustos.idioma) } -> 0
            dichos.any { it in idiomas.getValue(Idioma.INGLES) } -> 1
            dichos.isEmpty() && !japones.containsMatchIn(titulo) -> 1
            else -> 2
        }
    }

    internal fun leer(j: JsonElement?, consulta: Consulta): List<Entrada> {
        val sitio = sitios[consulta.consola.id] ?: return emptyList()
        val buscado = limpio(consulta.titulo, consulta.consola.id)
        return j.en("response").en("docs").lista.mapNotNull { d ->
            val id = d.texto("identifier") ?: return@mapNotNull null
            val titulo = d.texto("title") ?: return@mapNotNull null
            if (d.texto("access-restricted-item") == "true") return@mapNotNull null
            if (otraCosa.containsMatchIn(plano(titulo)) && !otraCosa.containsMatchIn(plano(consulta.titulo))) return@mapNotNull null
            val suya = d.sueltos("collection").any { it in sitio.colecciones } || (listOf(titulo, id) + d.sueltos("subject")).any { sitio.nombres.containsMatchIn(plano(it)) }
            val parecido = Buscar.parecido(buscado, limpio(titulo, consulta.consola.id))
            if (!suya || parecido < PARECIDO) null else Entrada(id, titulo, idioma(d.sueltos("language"), titulo)) to parecido
        }.sortedWith(compareBy({ it.first.idioma }, { -it.second }, { Gustos.puesto(it.first.titulo) })).map { it.first }
    }

    private fun copias(archivos: JsonElement?, id: String): List<Pair<JsonElement, Copia>> = archivos.lista.mapNotNull { f ->
        val n = f.texto("name")?.takeIf { it.endsWith(".pdf", true) } ?: return@mapNotNull null
        val tamano = f.texto("size")?.toLongOrNull() ?: 0
        if (f.texto("private") == "true" || tamano > TOPE) return@mapNotNull null
        val titulo = f.texto("title") ?: n
        f to Copia("$SITIO/download/${Red.codificar(id)}/" + n.split('/').joinToString("/") { Red.codificar(it) }, 1, Gustos.puesto(titulo), tamano)
    }

    /** El PDF de una entrada de un solo juego. Si trae también la caja o el disco, el que dice que es el manual. */
    internal fun pdf(archivos: JsonElement?, id: String): Copia? = copias(archivos, id)
        .minWithOrNull(compareBy({ if ("manual" in it.first.texto("name")!!.lowercase()) 0 else 1 }, { if (it.first.texto("source") == "original") 0 else 1 }, { it.second.tamano }))?.second

    /** Los de un juego dentro de una entrada con los de toda la consola: ahí cada archivo lleva su título. */
    internal fun deVarios(archivos: JsonElement?, id: String, consulta: Consulta): List<Copia> {
        val buscado = limpio(consulta.titulo, consulta.consola.id)
        return copias(archivos, id).mapNotNull { (f, c) ->
            val titulo = f.texto("title") ?: f.texto("name")!!.substringAfterLast('/').dropLast(4).replace('_', ' ')
            Buscar.parecido(buscado, limpio(titulo, consulta.consola.id)).takeIf { it >= PARECIDO }?.let { c to it }
        }.sortedWith(compareBy({ -it.second }, { it.first.region })).map { it.first }
    }
}
