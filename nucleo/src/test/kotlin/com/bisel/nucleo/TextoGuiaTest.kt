package com.bisel.nucleo

import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.Test

class TextoGuiaTest {
    private val guia = """
        Welcome to the courtroom. This is the first case of the game and it works as a
        short tutorial, so you can take your time. Present the Autopsy Report when the
        witness mentions the hour.
        Then press on every statement.

        +--------+--------+
        | Lobby  | Court  |
        +--------+--------+

        Talk to these people:
        - Mia Fey, who waits by the door with the badge you need before the trial can
          start
        - Larry Butz

        Item            Price     Where
        Potion          300       Any shop
    """.trimIndent()

    @Test fun `los parrafos se unen y los dibujos no`() {
        val b = TextoGuia.bloques(guia)
        assertEquals(listOf(false, true, false, true), b.map { it.fijo })
        assertTrue("it works as a short tutorial" in b[0].texto)
        assertTrue(b[0].texto.endsWith("the hour.\nThen press on every statement."))
        assertEquals(3, b[1].texto.lines().size)
        assertTrue("\n- Larry Butz" in b[2].texto)
        assertTrue("can start" in b[2].texto)
        assertTrue("Item            Price" in b[3].texto)
    }

    @Test fun `no se pierde ni una palabra al partir en paginas`() {
        val largo = (1..700).joinToString("\r\n") { if (it % 7 == 0) "" else "renglon $it de la guia" }
        val p = TextoGuia.paginas(largo)
        assertTrue(p.size in 6..9)
        assertEquals((1..700).filter { it % 7 != 0 }, p.flatMap { Regex("""renglon (\d+)""").findAll(it).map { m -> m.groupValues[1].toInt() } })
        assertEquals(largo.split(Regex("""\s+""")).filter { it.isNotEmpty() }, p.flatMap { TextoGuia.bloques(it) }.flatMap { it.texto.split(Regex("""\s+""")) }.filter { it.isNotEmpty() })
        assertEquals(listOf(""), TextoGuia.paginas("\n\n"))
    }

    @Test fun `el nombre del archivo sale del titulo`() {
        assertEquals("Phoenix Wright Ace Attorney Trilogy - Guide and Walkthrough - iOS", TextoGuia.nombre("Phoenix Wright: Ace Attorney Trilogy - Guide and Walkthrough - iOS - GameFAQs", "https://a/faqs/1"))
        assertEquals("Zelda (3)", TextoGuia.nombre("Zelda", "https://a/faqs/1?page=3"))
        assertEquals("Guide - iOS", TextoGuia.nombre("Phoenix Wright: Ace Attorney - Guide - iOS - GameFAQs", "", "Phoenix Wright Ace Attorney"))
        assertEquals("Final Fantasy VII", TextoGuia.nombre("Final Fantasy VII", "", "Final Fantasy VII"))
        assertFalse('/' in TextoGuia.nombre("a/b\\c", ""))
        val web = "https://gamefaqs.gamespot.com/switch/1-ori/faqs/71410/"
        assertEquals("Walkthrough, chapter 2 the woods", TextoGuia.nombre("Ori - Walkthrough - GameFAQs", web + "chapter-2-the-woods?x=1", "Ori"))
        assertEquals("Walkthrough", TextoGuia.nombre("Ori - Walkthrough - GameFAQs", web + "walkthrough", "Ori"))
        assertEquals("Walkthrough", TextoGuia.nombre("Ori - Walkthrough - GameFAQs", web, "Ori"))
    }
}
