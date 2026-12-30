package com.bisel.launcher.navegacion

import com.bisel.launcher.Paginas
import com.bisel.launcher.Renglon
import com.bisel.launcher.ui.primeraFrase
import kotlin.test.Test
import kotlin.test.assertEquals

class MenosTest {
    private fun r(t: String, g: String? = null) = Renglon(t).apply { grupo = g }

    @Test
    fun losGruposCubrenLaListaEntera() {
        val g = Paginas.gruposDe(listOf(r("Jugar con", "Jugar"), r("Favorito"), r("Imágenes", "Cómo se ve"), r("Ocultar", "Archivo"), r("Archivo")))
        assertEquals(listOf("Jugar", "Cómo se ve", "Archivo"), g.map { it.nombre })
        assertEquals(listOf(0 to 2, 2 to 3, 3 to 5), g.map { it.de to it.hasta })
        assertEquals("Jugar con, favorito", g[0].resumen)
    }

    @Test
    fun sinTitulosEsUnSoloGrupo() {
        assertEquals(listOf(0 to 2), Paginas.gruposDe(listOf(r("A"), r("B"))).map { it.de to it.hasta })
        assertEquals(emptyList(), Paginas.gruposDe(emptyList()))
    }

    @Test
    fun laPrimeraFraseNoSeCortaEnUnaAbreviaturaNiEnUnNumero() {
        assertEquals("Un viaje al sur.", primeraFrase("Un viaje al sur. Después, al norte."))
        assertEquals("¿Quién apagó el faro?", primeraFrase("¿Quién apagó el faro? ¡Corre!"))
        assertEquals("Incluye la versión 1.5 del original.", primeraFrase("Incluye la versión 1.5 del original.\n\nOtra cosa"))
        assertEquals("Los años de 1980 a. de la crisis", primeraFrase("Los años de 1980 a. de la crisis"))
        assertEquals("", primeraFrase(""))
    }
}
