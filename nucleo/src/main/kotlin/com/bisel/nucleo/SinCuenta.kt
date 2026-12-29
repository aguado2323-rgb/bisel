package com.bisel.nucleo

import kotlinx.serialization.json.JsonElement

/**
 * Wikipedia para la descripción y Wikidata para la ficha. Sin cuenta, en el idioma elegido y, si no hay
 * artículo, en inglés. El texto es CC BY-SA: se dice de dónde sale allí donde se enseña.
 */
class Wikipedia(private val leer: (String) -> JsonElement = { Red.exigir(it, espera = 25_000).json }) : Fuente {
    override val id = "wikipedia"
    override val nombre = "Wikipedia"
    override val soloDatos = true

    /** Cómo se dice "videojuego", para buscar y para reconocer que el artículo es de uno. */
    private val juego = mapOf(
        Idioma.ESPANOL to listOf("videojuego", "juego"), Idioma.INGLES to listOf("video game", "videogame", "game"), Idioma.FRANCES to listOf("jeu vidéo", "jeu"),
        Idioma.ALEMAN to listOf("computerspiel", "videospiel", "spiel"), Idioma.ITALIANO to listOf("videogioco", "gioco"), Idioma.PORTUGUES to listOf("jogo eletrônico", "jogo", "videojogo")
    )
    private val saga = Regex("""^(una? )?(serie|saga|franquicia|franchise|série|reihe|(video ?game )?series|personaje|character|película|film|banda)\b""", RegexOption.IGNORE_CASE)
    private val entreParentesis = Regex("""\s*\([^)]*\)""")

    private class Articulo(val texto: String, val elemento: String?, val idioma: Idioma)

    /** Años en los que salieron juegos de cada consola: distingue un original de su nueva versión. */
    private val anos = mapOf(
        "ps2" to 2000..2014, "psx" to 1994..2006, "psp" to 2004..2015, "ps3" to 2006..2020, "xbox360" to 2005..2018, "vita" to 2011..2024, "switch" to 2010..2040, "3ds" to 2011..2023, "nds" to 2004..2015, "gba" to 2001..2010, "gbc" to 1998..2003, "gb" to 1989..2001,
        "wiiu" to 2012..2020, "wii" to 2006..2020, "gc" to 2001..2008, "n64" to 1996..2003, "snes" to 1990..2000, "nes" to 1983..1995, "dreamcast" to 1998..2008, "saturn" to 1994..2000, "megadrive" to 1988..1998, "mastersystem" to 1985..1998, "gamegear" to 1990..1998
    )

    private fun buscar(titulo: String, idioma: Idioma, consola: String): Articulo? {
        val palabras = juego.getValue(idioma)
        val r = leer(
            "https://${idioma.codigo}.wikipedia.org/w/api.php?" + Red.consulta(
                "action" to "query", "generator" to "search", "gsrsearch" to "$titulo ${palabras.first()}", "gsrlimit" to 6, "prop" to "extracts|description|pageprops", "exintro" to 1, "explaintext" to 1,
                "exlimit" to "max", "ppprop" to "wikibase_item", "format" to "json", "formatversion" to 2
            )
        )
        val paginas = r.en("query").en("pages").lista.sortedBy { it.entero("index") ?: 99 }
        val llano = Buscar.llano(titulo)
        return paginas.mapNotNull { p ->
            val texto = p.texto("extract")?.trim()?.takeIf { it.length > 40 } ?: return@mapNotNull null
            val dice = p.texto("description") ?: ""
            val principio = texto.take(260)
            if (saga.containsMatchIn(dice) || palabras.none { it in dice.lowercase() || it in principio.lowercase() }) return@mapNotNull null
            val nombre = (p.texto("title") ?: "").replace(entreParentesis, "")
            // En otro idioma el título puede ser distinto, pero el artículo dice el original en la primera frase.
            // "Juego 4 Prologue" no es "Juego 4", aunque lo nombre al empezar.
            val otro = Buscar.llano(nombre).let { it.startsWith("$llano ") }
            val parecido = maxOf(Buscar.parecido(titulo, nombre), if (!otro && llano.length > 5 && llano in Buscar.llano(principio.substringBefore(". "))) .8 else 0.0)
            val salio = Regex("""\b(19[789]\d|20[0-4]\d)\b""").find("$dice $principio")?.value?.toInt()
            val fuera = salio != null && anos[consola]?.contains(salio) == false
            (p to parecido - if (fuera) .15 else 0.0).takeIf { parecido >= .74 && !(otro && parecido < 1) }
        }.maxByOrNull { it.second }?.first?.let { Articulo(limpio(it.texto("extract")!!), it.en("pageprops").texto("wikibase_item"), idioma) }
    }

    /** Los primeros párrafos, sin pronunciaciones ni huecos, hasta donde se lee de una vez. */
    internal fun limpio(texto: String): String {
        val t = texto.replace(Regex("""\s*\([^()]*(\[|[ぁ-んァ-ン一-龥]|escuchar)[^()]*\)"""), "").replace(Regex("""\[\d+]|[\u200B\u00AD]"""), "").replace(Regex("""[ \t\u00A0]+"""), " ").replace(Regex(""" ([,.;:])"""), "$1")
        val salida = StringBuilder()
        for (p in t.split(Regex("\n+")).map { it.trim() }.filter { it.isNotEmpty() }) {
            if (salida.isNotEmpty() && salida.length + p.length > 1_400) break
            if (salida.isNotEmpty()) salida.append("\n\n")
            salida.append(if (p.length > 1_600) p.take(1_600).substringBeforeLast(". ") + "." else p)
        }
        return salida.toString()
    }

    override fun datos(consulta: Consulta): Datos? {
        if (consulta.titulo.length < 2) return null
        val a = listOf(Gustos.idioma, Idioma.INGLES).distinct().firstNotNullOfOrNull { buscar(consulta.titulo, it, consulta.consola.id) } ?: return null
        val base = Datos(resumen = a.texto, fuente = id, credito = "Wikipedia, CC BY-SA 4.0")
        val ficha = a.elemento?.let { e -> runCatching { ficha(e) }.getOrNull() } ?: return base
        return base.con(ficha)
    }

    // Wikidata

    private fun elementos(ids: List<String>, que: String): JsonElement =
        leer("https://www.wikidata.org/w/api.php?" + Red.consulta("action" to "wbgetentities", "ids" to ids.joinToString("|"), "props" to que, "languages" to "${Gustos.idioma.codigo}|en", "format" to "json")).en("entities") ?: throw FalloRed("Wikidata no responde")

    private fun ficha(id: String): Datos {
        val c = elementos(listOf(id), "claims").en(id).en("claims")
        fun valores(p: String) = c.en(p).lista.map { it.en("mainsnak").en("datavalue").en("value") }
        fun ids(p: String, n: Int = 1) = valores(p).mapNotNull { it.texto("id") }.take(n)
        val desarrolla = ids("P178"); val edita = ids("P123"); val genero = ids("P136", 3); val serie = ids("P179").ifEmpty { ids("P8345") }; val pegi = ids("P908"); val esrb = ids("P852")
        val todos = (desarrolla + edita + genero + serie + pegi + esrb).distinct()
        val nombres = if (todos.isEmpty()) null else elementos(todos, "labels")
        fun nombre(l: List<String>) = l.firstOrNull()?.let { nombre(nombres.en(it)) }
        val salida = salida(c.en("P577").lista)
        val maximo = valores("P1873").firstNotNullOfOrNull { it.texto("amount")?.removePrefix("+")?.toIntOrNull() }
        return Datos(
            empresa = nombre(desarrolla), editora = nombre(edita), generos = genero.mapNotNull { nombre(nombres.en(it)) }.map { t -> t.removePrefix("videojuego de ").replaceFirstChar { it.uppercase() } }, saga = nombre(serie),
            edad = nombre(pegi)?.let { if (it.contains("PEGI", true)) it else "PEGI $it" } ?: nombre(esrb)?.let { if (it.contains("ESRB", true)) it else "ESRB $it" },
            jugadores = maximo?.takeIf { it in 1..99 }?.let { if (it == 1) "1" else "1-$it" }, salida = salida?.takeIf { it.length == 10 }, ano = salida?.take(4)?.toIntOrNull(), fuente = this.id
        )
    }

    private fun nombre(e: JsonElement?): String? = e.en("labels").let { l -> l.en(Gustos.idioma.codigo).texto("value") ?: l.en("en").texto("value") }

    private val lugares = mapOf("Q29" to Region.ESPANA, "Q46" to Region.EUROPA, "Q13780930" to Region.MUNDO, "Q30" to Region.USA, "Q49" to Region.USA, "Q2017699" to Region.USA, "Q17" to Region.JAPON, "Q145" to Region.REINO_UNIDO, "Q142" to Region.FRANCIA, "Q183" to Region.ALEMANIA, "Q38" to Region.ITALIA, "Q408" to Region.AUSTRALIA)

    /** La fecha de la región que se prefiera; si no se dice de cuál es, la primera de todas. */
    internal fun salida(l: List<JsonElement>): String? = l.mapNotNull { x ->
        val v = x.en("mainsnak").en("datavalue").en("value")
        val t = v.texto("time")?.removePrefix("+") ?: return@mapNotNull null
        val fecha = if ((v.entero("precision") ?: 11) >= 11) t.take(10) else t.take(4)
        val donde = x.en("qualifiers").en("P291").lista.mapNotNull { q -> lugares[q.en("datavalue").en("value").texto("id")] }
        fecha to (donde.minOfOrNull { Gustos.puesto(it) } ?: Gustos.puesto(null as Region?))
    }.minWithOrNull(compareBy({ it.second }, { it.first }))?.first

    override fun opciones(consulta: Consulta): List<Datos> = emptyList()
    override fun imagenes(consulta: Consulta, arte: Arte): List<Hallazgo> = emptyList()
}

/**
 * La base de datos abierta de Libretro: género, estudio, año y jugadores de las consolas de cartucho. Se baja
 * una lista por consola, así que una biblioteca entera cuesta unas pocas consultas.
 */
class FichasLibretro(private val lista: (String, () -> List<String>) -> List<String> = { _, leer -> leer() }) : Fuente {
    override val id = "libretrodb"
    override val nombre = "Fichas de Libretro"
    override val soloDatos = true

    private val campos = listOf("genre", "developer", "publisher", "releaseyear", "maxusers", "franchise", "esrb")
    private val leidas = HashMap<String, Map<String, String>>()

    private fun campo(sistema: String, campo: String): Map<String, String> = synchronized(leidas) {
        leidas.getOrPut("$sistema/$campo") {
            lista("db/$sistema/$campo") {
                val r = Red.pedir("https://raw.githubusercontent.com/libretro/libretro-database/HEAD/metadat/$campo/${Red.codificar(sistema)}.dat", espera = 40_000)
                if (r.codigo == 404) emptyList() else if (!r.correcta) throw FalloRed(Red.explicar(r.codigo), r.codigo) else extraer(r.texto)
            }.mapNotNull { l -> l.split('\t', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap()
        }
    }

    /** Un renglón por título, "clave<tabulador>valor". Todas las ediciones de un juego comparten estos datos. */
    internal fun extraer(texto: String): List<String> {
        val salida = LinkedHashMap<String, String>()
        var titulo = ""
        texto.lineSequence().map { it.trim() }.forEach { l ->
            when {
                l.startsWith("comment \"") || l.startsWith("name \"") -> titulo = Buscar.clave(Escaner.titulo(l.substringAfter('"').substringBeforeLast('"').replace(": ", " - ")))
                titulo.isNotEmpty() && Regex("""^(genre|developer|publisher|releaseyear|users|franchise|esrb_rating) """).containsMatchIn(l) -> l.substringAfter(' ').trim('"').takeIf { it.isNotBlank() }?.let { salida.putIfAbsent(titulo, it) }
            }
        }
        return salida.map { "${it.key}\t${it.value}" }
    }

    override fun datos(consulta: Consulta): Datos? {
        val sistema = consulta.consola.libretro ?: return null
        if (consulta.consola.id !in cubiertas) return null
        val clave = Buscar.clave(consulta.titulo)
        val v = campos.associateWith { campo(sistema, it)[clave] }
        if (v.values.all { it == null }) return null
        return Datos(
            generos = listOfNotNull(v["genre"]?.takeIf { it !in listOf("Miscellaneous", "Various") }), empresa = v["developer"], editora = v["publisher"], ano = v["releaseyear"]?.toIntOrNull(),
            jugadores = v["maxusers"]?.toIntOrNull()?.let { if (it == 1) "1" else "1-$it" }, saga = v["franchise"], edad = v["esrb"]?.let { "ESRB $it" }, fuente = id
        )
    }

    override fun opciones(consulta: Consulta): List<Datos> = emptyList()
    override fun imagenes(consulta: Consulta, arte: Arte): List<Hallazgo> = emptyList()

    companion object {
        /** En las demás hay cuatro títulos contados. */
        val cubiertas = setOf("gba", "gbc", "gb", "snes", "nes", "n64", "megadrive", "mastersystem", "gamegear", "psp")
    }
}

/** Los géneros llegan en inglés de casi todos los sitios. */
object Generos {
    private val espanol = mapOf(
        "platform" to "Plataformas", "platformer" to "Plataformas", "adventure" to "Aventura", "role-playing (rpg)" to "Rol", "role-playing" to "Rol", "role playing game" to "Rol", "rpg" to "Rol", "sports" to "Deportes", "sport" to "Deportes",
        "action" to "Acción", "racing" to "Carreras", "racing, driving" to "Carreras", "strategy" to "Estrategia", "puzzle" to "Puzles", "puzzle-game" to "Puzles", "miscellaneous" to "Varios", "various" to "Varios", "fighting" to "Lucha", "shooter" to "Disparos",
        "simulation" to "Simulación", "simulator" to "Simulación", "compilation" to "Recopilatorio", "beat'em up" to "Yo contra el barrio", "hack and slash/beat 'em up" to "Yo contra el barrio", "board" to "Tablero", "music" to "Música", "music / dancing" to "Música y baile",
        "card" to "Cartas", "card & board game" to "Cartas y tablero", "educational" to "Educativo", "casual game" to "Casual", "shoot'em up" to "Naves", "pinball" to "Pinball", "hunting and fishing" to "Caza y pesca", "quiz" to "Preguntas", "quiz/trivia" to "Preguntas",
        "gambling" to "Azar", "thinking" to "Pensar", "turn-based strategy (tbs)" to "Estrategia por turnos", "real time strategy (rts)" to "Estrategia en tiempo real", "tactical" to "Táctico", "arcade" to "Arcade", "visual novel" to "Novela visual", "point-and-click" to "Aventura gráfica", "indie" to "Independiente",
        "moba" to "MOBA", "action-adventure" to "Aventura de acción", "survival horror" to "Terror", "horror" to "Terror", "stealth" to "Sigilo", "third-person shooter" to "Disparos en tercera persona", "first-person shooter" to "Disparos en primera persona"
    )

    fun mostrar(genero: String): String = if (Gustos.idioma == Idioma.ESPANOL) espanol[genero.lowercase()] ?: genero.replaceFirstChar { it.uppercase() } else genero
}
