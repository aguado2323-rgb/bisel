package com.bisel.nucleo

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReposoTest {
    private fun stat(id: Int, nombre: String, u: Int, s: Int) = "p $id ($nombre) S 1 1 0 0 -1 4 0 0 0 0 $u $s 0 0 20 0 9 0 100"

    @Test
    fun repartoEntreProcesos() {
        val nombres = "  PID NAME\n   10 org.dolphin\n   11 org.dolphin:fondo\n   12 com.bisel\n   13 /system/bin/surfaceflinger\n"
        val antes = Reposo.procesos(listOf(stat(10, "un (raro) x", 100, 0), stat(11, "y", 0, 0), stat(12, "b", 5, 5), stat(13, "s", 1, 1)).joinToString("\n") + "\n" + nombres)
        val ahora = Reposo.procesos(listOf(stat(10, "un (raro) x", 150, 30), stat(11, "y", 10, 10), stat(12, "b", 500, 5), stat(13, "s", 11, 11), stat(14, "nuevo", 2, 3)).joinToString("\n") + "\n" + nombres)
        assertEquals(Reposo.Proceso("org.dolphin", 100), antes[10])
        val g = Reposo.gastos(antes, ahora, 1000, "com.bisel") { if (it == "org.dolphin") "Dolphin" else null }
        assertEquals(listOf(Reposo.Gasto("Dolphin", 10.0, true), Reposo.Gasto("surfaceflinger", 2.0, false), Reposo.Gasto("nuevo", .5, false)), g)
        assertEquals(emptyList(), Reposo.gastos(antes, ahora, 0, "x") { null })
        assertEquals(emptyMap(), Reposo.procesos(""))
    }

    @Test
    fun queCalienta() {
        val quieto = Reposo(.2, .1, procesador = 4, compone = .2, rendimiento = 0)
        fun app(t: Double) = listOf(Reposo.Gasto("surfaceflinger", 9.0, false), Reposo.Gasto("Dolphin", t, true))
        assertEquals(Reposo.Causa.NADA, quieto.causa)
        assertEquals(Reposo.Causa.RENDIMIENTO, quieto.copy(rendimiento = 2).causa)
        assertEquals(Reposo.Causa.NADA, quieto.copy(compone = 5.2).causa)
        assertEquals(Reposo.Causa.OTRA_DIBUJA, quieto.copy(compone = 60.0, rendimiento = 2).causa)
        assertEquals(Reposo.Causa.OTRA_APP, quieto.copy(otros = app(8.0), compone = 60.0).causa)
        assertEquals(Reposo.Causa.NADA, quieto.copy(otros = app(1.0)).causa)
        assertEquals(Reposo.Causa.TRABAJA, quieto.copy(bisel = 6.0, otros = app(4.0)).causa)
        assertEquals(Reposo.Causa.DIBUJA, quieto.copy(dibuja = 30.0).causa)
        assertEquals(Reposo.Causa.FONDO, quieto.copy(dibuja = 30.0, seMueve = true).causa)
    }

    @Test
    fun seLeeEnIngles() {
        val f = File("../app/src/main/assets/en.txt").let { if (it.isFile) it else File("app/src/main/assets/en.txt") }
        val r = Reposo(.2, 30.0, false, 12, 40, 60.0, listOf(Reposo.Gasto("Dolphin", 1.0, true), Reposo.Gasto("surfaceflinger", .5, false)), 50, 55, 6.1, 1, "Alto", listOf(120, 60), "Animado", "Escaparate")
        assertTrue("Bisel gasta el 0,2 % del procesador y dibuja 30,0 veces por segundo." in r.texto)
        assertEquals(10, r.texto.lines().size)
        val casos = listOf(r, r.copy(seMueve = true), r.copy(dibuja = 0.0), r.copy(dibuja = 0.0, compone = 0.0), r.copy(dibuja = 0.0, compone = 0.0, rendimiento = 0), r.copy(dibuja = 0.0, bisel = 5.0), r.copy(otros = listOf(Reposo.Gasto("Dolphin", 9.0, true))))
        assertEquals(7, casos.map { it.causa }.toSet().size)
        try {
            f.useLines { Textos.cargar(it) }
            Textos.poner(true)
            casos.forEach { c -> assertTrue(Textos.de(c.titulo) != c.titulo, c.titulo); c.texto.lines().zip(Textos.de(c.texto).lines()).forEach { (es, en) -> assertTrue(es != en, es) } }
            val en = Textos.de(r.texto)
            assertTrue("Performance mode: High." in en && "Background: Animated. Format: Showcase." in en && "Others using the most: Dolphin 1.0 %, surfaceflinger 0.5 %." in en, en)
        } finally { Textos.poner(false) }
    }
}
