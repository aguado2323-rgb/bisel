package com.bisel.nucleo.respuesta

import com.bisel.nucleo.respuesta.Accion.*
import java.io.File
import java.security.MessageDigest
import javax.sound.sampled.AudioSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MezcladorTest {
    private val m = Mezclador()

    @Test fun enSilencioNoSuenaNada() = Accion.entries.forEach { assertNull(m.decide(Suceso(it, 0), 0, setOf("navigate", "select"))) }

    @Test fun moverseSeEspaciaYNoRepiteVariante() {
        val suena = (0L..45L * 400 step 45).mapNotNull { t -> m.decide(Suceso(MOVER, t), 50)?.let { t to it.sonido } }
        assertTrue(suena.zipWithNext().all { (a, b) -> b.first - a.first >= Mezclador.ESPACIO && a.second != b.second })
        assertEquals(setOf(Sonido.MOVER_1, Sonido.MOVER_2, Sonido.MOVER_3), suena.map { it.second }.toSet())
    }

    @Test fun rapidoSoloConElBotonMantenido() {
        assertTrue(m.decide(Suceso(MOVER, 0, Paso.RAFAGA), 50)!!.sonido.name.startsWith("MOVER"))
        assertEquals(Sonido.RAPIDO, m.decide(Suceso(MOVER, 200, Paso.MANTENIDA), 50)!!.sonido)
    }

    @Test fun laNavegacionBajaPocoAPocoYSeRecuperaAlParar() {
        assertEquals(listOf(0f, 1.5f, 1.5f, 3f, 3f, 4.5f), listOf(3, 4, 7, 8, 15, 16).map(Mezclador::atenuacion))
        var antes = 0f
        for (i in 0L until 30) { m.decide(Suceso(MOVER, i * 110, Paso.MANTENIDA), 50); assertTrue(m.bajada - antes in 0f..0.51f); antes = m.bajada }
        assertEquals(4.5f, m.bajada)
        // Medio segundo parado recupera una parte; uno más, todo.
        m.decide(Suceso(MOVER, 29 * 110 + 500), 50)
        assertEquals(2.4f, m.bajada, .01f)
        m.decide(Suceso(MOVER, 29 * 110 + 1_500), 50)
        assertEquals(0f, m.bajada)
    }

    @Test fun mantenidaSeEspaciaMasPeroNuncaEnmudece() {
        val suena = (0L..60_000 step 45).filter { m.decide(Suceso(MOVER, it, Paso.MANTENIDA), 50) != null }
        val huecos = suena.zipWithNext { a, b -> b - a }
        // El paso es de 45 ms: el primero que cumple los 95 cae en 135, y el que cumple los 140, en 180.
        assertEquals(135, huecos.first()); assertEquals(180, huecos.last())
        val v = m.decide(Suceso(MOVER, 61_000, Paso.MANTENIDA), 50)!!
        assertTrue(v.ganancia > .1f)
    }

    @Test fun losFallosSeguidosNoSeAcumulan() = assertEquals(listOf(0L, 300L), listOf(0L, 100, 200, 300).filter { m.decide(Suceso(ERROR, it), 50) != null })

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

    private val raw = listOf("../app/src/main/res/raw", "app/src/main/res/raw").map(::File).first { it.exists() }

    @Test fun cadaSonidoTieneSuArchivo() =
        assertEquals(Sonido.entries.map { "ui_${it.name.lowercase()}.wav" }.toSet(), raw.list()!!.filter { it.startsWith("ui_") }.toSet())

    /** Once sonidos son los de Signature V2 que se escucharon. Si uno cambia, que sea a propósito. */
    @Test fun losConservadosSonLosDeLaV2() {
        val huellas = javaClass.getResource("/signature-v2.sha256")!!.readText().trim().lines().associate { l -> l.split("  ").let { it[1] to it[0] } }
        assertEquals(11, huellas.size)
        huellas.forEach { (n, h) ->
            val muestras = AudioSystem.getAudioInputStream(File(raw, "ui_$n.wav")).use { it.readBytes() }
            assertEquals(h, MessageDigest.getInstance("SHA-256").digest(muestras).joinToString("") { "%02x".format(it) }, n)
        }
    }
}
