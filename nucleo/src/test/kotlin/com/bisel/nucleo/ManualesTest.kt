package com.bisel.nucleo

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json

/** Los títulos y nombres de archivo son de entradas reales de Internet Archive. */
class ManualesTest {
    private fun consulta(titulo: String, consola: String) = Consulta(titulo, Consolas.porId(consola)!!)
    private fun docs(vararg d: String) = Json.parseToJsonElement("""{"response":{"docs":[${d.joinToString(",")}]}}""")
    private fun doc(id: String, titulo: String, idioma: String? = "eng", colecciones: String = "manuals", temas: String = "\"x\"") =
        """{"identifier":"$id","title":"$titulo","collection":["$colecciones"],"subject":$temas${idioma?.let { ",\"language\":\"$it\"" } ?: ""}}"""

    @AfterTest fun reponer() { Gustos.idioma = Idioma.ESPANOL }

    @Test
    fun quitaLoQueAnadeQuienLoSube() {
        assertEquals("final fantasy viii", Manuales.limpio("PSX - Final Fantasy VIII (JP) Game Scans / Disc / Manual", "psx"))
        assertEquals("final fantasy ix", Manuales.limpio("Final Fantasy IX (2000)(Squaresoft)(US)[SLUS-01251]", "psx"))
        assertEquals("phoenix wright ace attorney", Manuales.limpio("Phoenix Wright Ace Attorney manual (USA)", "nds"))
        assertEquals("saturn", Manuales.limpio("Saturn", "saturn"))
    }

    @Test
    fun eligeElDeEseJuegoYEsaConsola() {
        val j = docs(
            doc("final-fantasy-viii-manual-scan-jp-play-station-psx", "Final Fantasy VIII (Manual)(Scan)(JP)(PlayStation)(PSX)", "jpn", "playstationmanuals"),
            doc("Final_Fantasy_VII_English_update", "Final Fantasy VII [English] update", colecciones = "playstationmanuals"),
            doc("Final_Fantasy_VIII_BradyGames_Mini_Walkthrough_English", "Final Fantasy VIII [BradyGames' Mini Walkthrough] [English]", colecciones = "playstationmanuals"),
            doc("Final_Fantasy_VIII_1999_Squaresoft_US_SLUS-00892", "Final Fantasy VIII (1999)(Squaresoft)(US)[SLUS-00892]", colecciones = "playstationmanuals"),
            doc("ff8-pc", "Final Fantasy VIII manual (PC)")
        )
        assertEquals(
            listOf("Final_Fantasy_VIII_1999_Squaresoft_US_SLUS-00892" to 1, "final-fantasy-viii-manual-scan-jp-play-station-psx" to 2),
            Manuales.leer(j, consulta("Final Fantasy VIII", "psx")).map { it.id to it.idioma }
        )
        val pw = docs(doc("pwaa-ds-dmnl-en", "Phoenix Wright Ace Attorney manual (USA)", "English", temas = """["Ace Attorney"]"""))
        assertEquals("pwaa-ds-dmnl-en", Manuales.leer(pw, consulta("Phoenix Wright: Ace Attorney", "nds")).single().id)
        assertTrue(Manuales.leer(pw, consulta("Phoenix Wright: Ace Attorney", "3ds")).isEmpty())
        assertTrue(Manuales.leer(pw, consulta("Phoenix Wright: Ace Attorney - Justice for All", "nds")).isEmpty())
    }

    @Test
    fun primeroElIdiomaDelUsuario() {
        val j = docs(doc("a", "Juego (SNES)"), doc("b", "Juego (SNES)", "spa"), doc("c", "Juego (SNES)", null), doc("d", "Juego (SNES)(JP)", null))
        assertEquals(listOf("b", "a", "c", "d"), Manuales.leer(j, consulta("Juego", "snes")).map { it.id })
    }

    @Test
    fun consolasQueSeParecen() {
        fun es(titulo: String, consola: String) = Manuales.leer(docs(doc("x", titulo)), consulta("Juego", consola)).isNotEmpty()
        assertTrue(es("Juego (PlayStation)", "psx") && !es("Juego (PlayStation 2)", "psx") && es("Juego (PlayStation 2)", "ps2"))
        assertTrue(es("Juego (Nintendo 3DS)", "3ds") && !es("Juego (Nintendo 3DS)", "nds") && !es("Juego (Nintendo 3 DS)", "nds"))
        assertTrue(es("Juego (Wii)", "wii") && !es("Juego (Wii U)", "wii") && es("Juego (Wii U)", "wiiu"))
        assertTrue(es("Juego (Game Boy)", "gb") && !es("Juego (Game Boy Advance)", "gb") && !es("Juego (Game Boy Color)", "gb"))
        assertTrue(!es("Juego (Super Famicom)", "nes") && es("Juego (Super Famicom)", "snes"))
    }

    @Test
    fun loQueSePide() {
        val b = Manuales.busqueda("The Legend of Zelda: Link's Awakening 2 (USA)")!!
        assertTrue("title%3A%28legend%20AND%20zelda%20AND%20awakening%29" in b, b)
        assertTrue("title%3A%28pokemon%20AND%20rojo%29" in Manuales.busqueda("Pokémon Rojo")!!)
        assertNull(Manuales.busqueda("1942"))
        assertTrue(Manuales.de(consulta("Juego", "pc")).none())
    }

    @Test
    fun elPdfDeCadaEntrada() {
        val uno = Json.parseToJsonElement("""[{"name":"Caja.pdf","source":"original","size":"10"},{"name":"El manual_text.pdf","source":"derivative","size":"5"},
            {"name":"El manual.pdf","source":"original","size":"900"},{"name":"El manual.epub"},{"name":"manual enorme.pdf","source":"original","size":"900000000"}]""")
        assertEquals("https://archive.org/download/id/El%20manual.pdf", Manuales.pdf(uno, "id")!!.url)
        assertNull(Manuales.pdf(Json.parseToJsonElement("""[{"name":"a.zip"},{"name":"b.pdf","private":"true"}]"""), "id"))

        val ds = Json.parseToJsonElement("""[{"name":"BeeMovieGameusa.pdf","title":"Bee Movie Game (USA)","source":"original"},{"name":"BigBrainAcademyusa.pdf","title":"Big Brain Academy (USA)","source":"original"},
            {"name":"sub/BigBrainAcademyeur.pdf","title":"Big Brain Academy (Europe)","source":"original"},{"name":"BigBrainAcademyusa_djvu.txt"}]""")
        assertEquals(listOf("https://archive.org/download/P/sub/BigBrainAcademyeur.pdf", "https://archive.org/download/P/BigBrainAcademyusa.pdf"), Manuales.deVarios(ds, "P", consulta("Big Brain Academy", "nds")).map { it.url })
    }

    @Test
    fun lasListasDeNintendo() {
        val html = """<table><tr><th>Juego</th><th>Manual</th></tr>
            <tr class="a"><td><b>Mario Kart&nbsp;8</b></td>
              <td><a href="http://www.nintendo.com/m/MK8.pdf">[ingl&eacute;s]</a> | <a target="_blank" href="http://www.nintendo.com/m/MK8_es.pdf">[espa&ntilde;ol]</a></td></tr>
            <tr><td>Pokémon Ultra Sun / Pokémon Ultra Moon</td><td><a href='https://www.nintendo.com/m/US_en.pdf'>Inglés</a> <a href='https://www.nintendo.com/m/US_es.pdf'>Español</a> <a href='https://www.nintendo.com/m/US_fr.pdf'>Francés</a></td></tr>
            <tr><td>Paper Mario</td><td><a href="https://papermario.nintendo.com/manual/">Inglés</a></td></tr>
            <tr><td>Metroid Prime</td><td><a href="http://www.nintendo.com/m/GCN_Metroid_Prime.pdf">English</a></td></tr></table>"""
        assertEquals(listOf("https://www.nintendo.com/m/MK8_es.pdf" to 0, "https://www.nintendo.com/m/MK8.pdf" to 1), Manuales.leerNintendo(html, consulta("Mario Kart 8", "wiiu")).map { it.url to it.idioma })
        assertEquals(listOf("es", "en", "fr"), Manuales.leerNintendo(html, consulta("Pokémon Ultra Moon", "3ds")).map { it.url.dropLast(4).takeLast(2) })
        assertTrue(Manuales.leerNintendo(html, consulta("Paper Mario", "wiiu")).isEmpty() && Manuales.leerNintendo(html, consulta("Mario Kart 7", "3ds")).isEmpty())
        val movido = """<tr><td><em>Bayonetta</em></td><td><a href="http://www.nintendo.com/consumer/downloads/manual-WiiU-Bayonetta.pdf" target="_blank">inglés</a>, <a href="http://www.nintendo.com/consumer/downloads/manual-WiiU-Bayonetta_es.pdf">francés</a>, <a href="http://www.nintendo.com/consumer/downloads/manual-WiiU-Bayonetta_fr.pdf">español</a></td></tr>"""
        assertEquals(listOf("_es" to 0, "tta" to 1, "_fr" to 2), Manuales.leerNintendo(movido, consulta("Bayonetta", "wiiu")).map { assertTrue(it.url.startsWith("https://csassets.nintendo.com/noaext/image/private/t_KA_PDF/manual-WiiU-Bayonetta")); it.url.takeLast(3) to it.idioma })
        assertEquals(1, Manuales.leerNintendo(html, consulta("Metroid Prime", "gc")).size)
        assertTrue(Manuales.leerNintendo(html, consulta("Metroid Prime", "gba")).isEmpty())
    }

    /** Contra los sitios de verdad: solo si se pide. */
    @Test
    fun deVerdad() {
        if (System.getenv("BISEL_RED") == null) return
        val mal = listOf(
            "Phoenix Wright: Ace Attorney" to "nds", "Super Mario World" to "snes", "Pokémon - Red Version" to "gb", "Metroid Prime" to "gc", "Bionicle Heroes" to "nds",
            "Mario Kart 8" to "wiiu", "Animal Crossing: New Leaf" to "3ds", "Mario Kart Wii" to "wii", "Mario Kart DS" to "nds"
        ).filterNot { (t, c) ->
            val f = java.io.File.createTempFile("manual", ".pdf").apply { delete() }
            runCatching {
                val url = Manuales.de(consulta(t, c)).first()
                Red.descargar(url, f)
                check(f.inputStream().use { it.readNBytes(1024) }.toString(Charsets.ISO_8859_1).contains("%PDF")) { "no es un PDF: $url" }
                println("BIEN manual $t ($c): $url ${f.length()}")
            }.onFailure { println("MAL manual $t ($c): $it") }.also { f.delete() }.isSuccess
        }
        assertEquals(emptyList(), mal)
    }
}
