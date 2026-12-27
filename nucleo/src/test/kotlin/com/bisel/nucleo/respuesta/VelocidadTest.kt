package com.bisel.nucleo.respuesta

import com.bisel.nucleo.Cursor
import com.bisel.nucleo.Direccion.*
import com.bisel.nucleo.Repeticion
import com.bisel.nucleo.Zona
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VelocidadTest {
    private val v = Velocidad()

    /** Toques sueltos cada [cada] ms: se aprieta, se suelta a los 40 y se mira si ha acabado antes del siguiente. */
    private fun toques(cuantos: Int, cada: Long): Pair<List<Paso>, Int> {
        var paradas = 0
        val pasos = (0 until cuantos).map { i ->
            val t = 1_000 + i * cada
            v.avanza(DERECHA, t, false).also { v.suelta(); if (i < cuantos - 1) for (x in t + 41 until t + cada) if (v.calma(x)) paradas++ }
        }
        return pasos to paradas
    }

    @Test fun despacioSonToques() = assertEquals(List(6) { Paso.TOQUE } to 0, toques(6, 250))

    @Test fun deprisaEsRafagaDesdeElTercero() = assertEquals(listOf(Paso.TOQUE, Paso.TOQUE, Paso.RAFAGA, Paso.RAFAGA, Paso.RAFAGA) to 0, toques(5, 100))

    @Test fun enElLimiteNoEntraYSale() {
        for (cada in 121L..139L) { v.olvida(); val (p, paradas) = toques(30, cada); assertEquals(0, paradas, "cada $cada"); assertTrue(p.drop(2).all { it == Paso.RAFAGA }, "cada $cada") }
    }

    @Test fun unToqueAlgoTardioNoCortaLaRafaga() {
        listOf(0L, 100, 200).forEach { v.avanza(ABAJO, it, false); v.suelta() }
        assertEquals(Paso.RAFAGA, v.avanza(ABAJO, 360, false))
    }

    @Test fun laRafagaAcabaUnaVez() {
        listOf(0L, 100, 200).forEach { v.avanza(ABAJO, it, false) ; v.suelta() }
        assertEquals(Velocidad.CALMA, v.falta(200))
        assertFalse(v.calma(379))
        assertTrue(v.calma(380))
        assertFalse(v.calma(381))
        assertNull(v.falta(400))
    }

    @Test fun mantenidaAcabaAlSoltarYNoAntes() {
        v.avanza(ABAJO, 0, false)
        assertEquals(Paso.MANTENIDA, v.avanza(ABAJO, 300, true))
        // Un fotograma que tarda no la corta.
        assertFalse(v.calma(700))
        assertEquals(Paso.MANTENIDA, v.avanza(ABAJO, 700, true))
        assertTrue(v.suelta())
        assertFalse(v.suelta())
    }

    @Test fun alInvertirSeEmpiezaDeNuevo() {
        listOf(0L, 100, 200).forEach { v.avanza(DERECHA, it, false) }
        assertEquals(Paso.TOQUE, v.avanza(IZQUIERDA, 280, false))
    }

    /** M9: la cruceta mantenida por cien juegos con el reloj de verdad, darse la vuelta y pulsar A. */
    @Test fun cienJuegosSinPerderNiUno() {
        val zonas = listOf(Zona("juegos", 100, 4, 2))
        var c = Cursor(); var t = 0L; var desde = 0L; var pasos = 0
        fun mantiene(d: com.bisel.nucleo.Direccion, cuantos: Int) {
            desde = t
            repeat(cuantos) { i ->
                val p = v.avanza(d, t, i > 0)
                assertEquals(if (i == 0) Paso.TOQUE else Paso.MANTENIDA, p)
                c = c.mover(d, zonas); pasos++
                // El foco ha acabado antes de que llegue el siguiente, menos con la repetición más rápida: ahí manda el nuevo destino.
                val espera = Repeticion.espera(t - desde, Repeticion.Tipo.LISTA)
                if (espera >= 70) assertTrue(Movimientos(220).foco(p).asienta <= espera)
                t += espera
            }
            assertTrue(v.suelta())
        }
        mantiene(ABAJO, 24)
        assertEquals(96, c.indice)
        mantiene(ARRIBA, 10)
        assertEquals(56, c.indice)
        assertEquals(34, pasos)
        assertFalse(v.corre)
    }
}
