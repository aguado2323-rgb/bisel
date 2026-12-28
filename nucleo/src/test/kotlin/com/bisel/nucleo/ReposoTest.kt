package com.bisel.nucleo

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReposoTest {
    @Test
    fun repartoEntreProcesos() {
        val antes = Reposo.procesos("p 10 1 100 0 un (raro) x\np 11 1 0 0 y\np 12 1 10 0 b\np 13 1 2 0 s\np 15 13 40 5 se va\nbasura\np a b c d e")
        val ahora = Reposo.procesos("p 10 1 180 0 un (raro) x\np 11 1 20 0 y\np 12 1 505 0 b\np 13 1 22 75 s\np 14 13 5 0 nuevo")
        assertEquals(Reposo.Proceso("un (raro) x", 100, 1, 0), antes[10]); assertEquals(5, antes.size)
        val t = Reposo.trabajo(antes, ahora)
        // Al 13 se le apunta lo que hizo el que arrancó y ya no está, menos lo que llevaba hecho antes.
        assertEquals(mapOf(10 to 80L, 11 to 20L, 12 to 495L, 13 to 50L, 14 to 5L), t)
        val nombres = ahora.mapValues { it.value.nombre } + Reposo.nombres("10 org.dolphin\n 11 org.dolphin:fondo\n12 com.bisel\n13 /system/bin/surfaceflinger")
        val g = Reposo.gastos(t, nombres, 1000, "com.bisel") { if (it == "org.dolphin") "Dolphin" else null }
        assertEquals(listOf(Reposo.Gasto("Dolphin", 10.0, true), Reposo.Gasto("surfaceflinger", 5.0, false), Reposo.Gasto("nuevo", .5, false)), g)
        assertEquals(emptyList(), Reposo.gastos(t, nombres, 0, "x") { null }); assertEquals(emptyMap(), Reposo.procesos(""))
    }

    @Test
    fun cuentaDeAndroid() {
        val s = "Load: 9.1 / 8.2 / 7.3\nCPU usage from 90000ms to 30000ms ago (2026-12-28 11:40:00.000 to 2026-12-28 11:41:00.000):\n  96% 812/system_server: 60% user + 36% kernel / faults: 1200 minor\n  +8% 9001/org.dolphin:fondo: 8% user + 0% kernel\n  4% 5/com.bisel: 4% user\n120% TOTAL: 60% user + 40% kernel"
        assertEquals(listOf(Reposo.Gasto("system_server", 12.0, false), Reposo.Gasto("org.dolphin", 1.0, false)), Reposo.deAndroid(s, 8, "com.bisel") { null })
        assertEquals(emptyList(), Reposo.deAndroid("", 8, "x") { null })
    }

    @Test
    fun queCalienta() {
        val quieto = Reposo(.2, .1, procesador = 4, compone = .2, rendimiento = 0)
        fun app(t: Double) = listOf(Reposo.Gasto("surfaceflinger", 9.0, false), Reposo.Gasto("Dolphin", t, true))
        assertEquals(Reposo.Causa.NADA, quieto.causa)
        assertEquals(Reposo.Causa.RENDIMIENTO, quieto.copy(rendimiento = 2).causa)
        assertEquals(Reposo.Causa.NADA, quieto.copy(compone = 5.2).causa)
        // Lo que salió en la Thor de verdad: nadie dibuja y el procesador va a 84 grados.
        val thor = quieto.copy(bisel = .9, dibuja = 1.5, compone = 1.5, procesador = 16, grafica = 0)
        assertEquals(Reposo.Causa.SISTEMA, thor.causa)
        assertTrue("No se ha podido ver qué más trabaja." in thor.texto); assertEquals("Bisel: 0,9 %\nSin identificar: 15,1 %", thor.detalle)
        assertEquals(null, Reposo(.1, .1).detalle)
        // La misma Thor, ya con nombres: un servicio atascado, y después de reiniciarla.
        val atascada = quieto.copy(bisel = 0.0, dibuja = 0.0, compone = 13.2, procesador = 17, grafica = 1, otros = listOf(Reposo.Gasto("pasrmanager", 12.6, false), Reposo.Gasto("pservice", .7, false)))
        assertEquals(Reposo.Causa.SISTEMA, atascada.causa); assertTrue(atascada.texto.startsWith("Lo que más trabaja es pasrmanager, que no es de Bisel."))
        assertEquals(Reposo.Causa.SISTEMA, atascada.copy(compone = 60.0).causa)
        assertEquals(Reposo.Causa.NADA, atascada.copy(procesador = 10, otros = listOf(Reposo.Gasto("pservice", 2.0, false))).causa)
        assertEquals(Reposo.Causa.OTRA_DIBUJA, atascada.copy(compone = 60.0, otros = listOf(Reposo.Gasto("surfaceflinger", 7.0, false))).causa)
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
        val r = Reposo(.2, 30.0, false, 12, 40, 60.0, listOf(Reposo.Gasto("Dolphin", 1.0, true), Reposo.Gasto("surfaceflinger", .5, false)), false, 50, 55, 6.1, 1, "Alto", listOf(120, 60), "Animado", "Escaparate")
        assertTrue("Bisel gasta el 0,2 % del procesador y dibuja 30,0 veces por segundo." in r.texto)
        assertEquals(10, r.texto.lines().size)
        val casos = listOf(r, r.copy(seMueve = true), r.copy(dibuja = 0.0), r.copy(dibuja = 0.0, compone = 0.0, procesador = 20), r.copy(dibuja = 0.0, compone = 0.0, procesador = 5), r.copy(dibuja = 0.0, compone = 0.0, rendimiento = 0, procesador = 5), r.copy(dibuja = 0.0, bisel = 5.0), r.copy(otros = listOf(Reposo.Gasto("Dolphin", 9.0, true))),
            r.copy(dibuja = 0.0, otros = listOf(Reposo.Gasto("vendor.qti.memory.pasrmanager@1.0-service", 12.6, false))))
        assertEquals(8, casos.map { it.causa }.toSet().size)
        try {
            f.useLines { Textos.cargar(it) }
            Textos.poner(true)
            casos.forEach { c -> assertTrue(Textos.de(c.titulo) != c.titulo, c.titulo); c.texto.lines().zip(Textos.de(c.texto).lines()).forEach { (es, en) -> assertTrue(es != en, es) } }
            val en = Textos.de(r.texto)
            assertTrue("Performance mode: High." in en && "Background: Animated. Format: Showcase." in en && "Others using the most: Dolphin 1.0 %, surfaceflinger 0.5 %." in en, en)
        } finally { Textos.poner(false) }
    }
}
