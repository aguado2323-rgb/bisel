package com.bisel.nucleo.respuesta

import com.bisel.nucleo.respuesta.Accion.*
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MezcladorTest {
    private val m = Mezclador()

    @Test fun enSilencioNoSuenaNada() = Accion.entries.forEach { assertNull(m.decide(Suceso(it, 0), 0, setOf("navigate", "select"))) }

    @Test fun moverseSeEspaciaYLasVariantesSeTurnan() {
        val suena = (0L..450 step 45).mapNotNull { m.decide(Suceso(MOVER, it), 50) }
        assertEquals(listOf(Sonido.MOVER_1, Sonido.MOVER_2, Sonido.MOVER_3, Sonido.MOVER_1), suena.map { it.sonido })
    }

    @Test fun corriendoSuenaApagadoYMasBajo() {
        val quieto = m.decide(Suceso(MOVER, 0), 50)!!
        val corre = m.decide(Suceso(MOVER, 200, Paso.MANTENIDA), 50)!!
        assertEquals(Sonido.RAPIDO, corre.sonido)
        assertTrue(corre.ganancia < quieto.ganancia)
    }

    @Test fun confirmarSuenaSiempreYCallaALaNavegacion() {
        m.decide(Suceso(MOVER, 0), 50)
        assertEquals(Sonido.ACEPTAR, m.decide(Suceso(ACEPTAR, 5), 50)?.sonido)
        assertEquals(Sonido.ERROR, m.decide(Suceso(ERROR, 10), 50)?.sonido)
        assertNull(m.decide(Suceso(AJUSTAR, 20), 50))
        // Han pasado 95 ms del último movimiento, pero acaba de sonar una confirmación.
        m.decide(Suceso(VOLVER, 200), 50)
        assertNull(m.decide(Suceso(MOVER, 250), 50))
        assertNotNull(m.decide(Suceso(MOVER, 270), 50))
    }

    @Test fun losImportadosSustituyenComoAntes() {
        val propios = setOf("navigate", "select", "back", "error")
        fun de(a: Accion) = Mezclador().decide(Suceso(a, 0), 50, propios)!!
        assertEquals(listOf("navigate", "navigate", "select", "back", "error", null), listOf(MOVER, SECCION, ACEPTAR, VOLVER, ERROR, TOPE).map { de(it).propio })
        assertEquals("select", de(FAVORITO).propio)
        assertEquals(.5f, de(ACEPTAR).ganancia)
        assertNull(Mezclador().decide(Suceso(ACEPTAR, 0), 50)!!.propio)
    }

    @Test fun nuncaSeSatura() = Accion.entries.forEach { a -> Mezclador().decide(Suceso(a, 0), 400)?.let { assertTrue(it.ganancia <= 1f) } }

    @Test fun cadaSonidoTieneSuArchivo() {
        val raw = listOf("../app/src/main/res/raw", "app/src/main/res/raw").map(::File).first { it.exists() }
        assertEquals(Sonido.entries.map { "ui_${it.name.lowercase()}.wav" }.toSet(), raw.list()!!.filter { it.startsWith("ui_") }.toSet())
    }
}
