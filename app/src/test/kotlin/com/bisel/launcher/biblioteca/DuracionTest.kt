package com.bisel.launcher.biblioteca

import com.bisel.launcher.faltaLoQueDura
import com.bisel.nucleo.Datos
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test

class DuracionTest {
    /** Con la descripción ya puesta por otro sitio, antes no se llegaba a preguntar a IGDB. */
    @Test
    fun aIgdbSeLePreguntaLoQueDura() {
        val descrito = Datos(resumen = "Un caballero recorre un castillo.", ano = 2001, generos = listOf("Adventure"), empresa = "Team Ico", portada = "p")
        assertTrue(faltaLoQueDura("igdb", true, descrito, null))
        assertTrue(faltaLoQueDura("igdb", true, null, Datos()))
        // Ya se sabe, o solo se buscan imágenes.
        assertFalse(faltaLoQueDura("igdb", true, descrito.copy(dura = 400), null))
        assertFalse(faltaLoQueDura("igdb", true, descrito, Datos(duraTodo = 900, duraDe = "HowLongToBeat")))
        assertFalse(faltaLoQueDura("igdb", false, descrito, null))
        assertFalse(faltaLoQueDura("wikipedia", true, descrito, null))
    }
}
