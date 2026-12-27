package com.bisel.nucleo.respuesta

import com.bisel.nucleo.Repeticion
import com.bisel.nucleo.respuesta.Accion.*
import java.io.File
import java.security.MessageDigest
import javax.sound.sampled.AudioSystem
import kotlin.random.Random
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
    }

    @Test fun conToquesSueltosSoloLaPausaDevuelveElNivel() {
        for (i in 0L until 30) m.decide(Suceso(MOVER, i * 110), 50)
        assertEquals(4.5f, m.bajada)
        // Medio segundo parado recupera una parte; uno más, todo.
        m.decide(Suceso(MOVER, 29 * 110 + 500), 50)
        assertEquals(2.4f, m.bajada, .01f)
        m.decide(Suceso(MOVER, 29 * 110 + 1_500), 50)
        assertEquals(0f, m.bajada)
    }

    /** Pasos del foco con el botón mantenido, como los da la app: el reloj de Android llega siempre algo tarde. */
    private fun mantenida(desde: Long, dura: Long, retraso: () -> Long = { 0 }): List<Suceso> = buildList {
        var t = desde
        while (t - desde < dura) { add(Suceso(MOVER, t, if (isEmpty()) Paso.TOQUE else Paso.MANTENIDA)); t += Repeticion.espera(t - desde, Repeticion.Tipo.LISTA) + retraso() }
    }

    @Test fun mantenidaSuenaConRitmoParejo() {
        val huecos = mantenida(0, 60_000).filter { m.decide(it, 50) != null }.zipWithNext { a, b -> b.cuando - a.cuando }
        assertEquals(300, huecos.first())
        assertTrue(huecos.drop(1).all { it in 110..140 }, huecos.toString())
        assertEquals(4.5f, m.bajada)
    }

    @Test fun losRetrasosDelRelojNoDejanHuecos() {
        val azar = Random(3)
        val huecos = mantenida(0, 60_000) { azar.nextLong(0, 9) }.filter { m.decide(it, 50) != null }.zipWithNext { a, b -> b.cuando - a.cuando }
        assertTrue(huecos.drop(1).all { it in 95..160 }, huecos.toString())
    }

    @Test fun trasCorrerLaSiguientePulsacionSuenaASuNivel() {
        mantenida(0, 4_000).forEach { m.decide(it, 50) }
        val v = m.decide(Suceso(MOVER, 4_200), 50)!!
        assertEquals(0f, m.bajada)
        assertTrue(v.sonido.name.startsWith("MOVER") && v.ganancia > .46f)
    }

    @Test fun confirmarEnPlenaCarreraNoEspera() {
        mantenida(0, 3_000).forEach { m.decide(it, 50) }
        for (a in listOf(ACEPTAR, VOLVER, TOPE)) assertEquals(.5f, Mezclador().also { x -> mantenida(0, 3_000).forEach { x.decide(it, 50) } }.decide(Suceso(a, 3_001), 50)?.ganancia)
    }

    @Test fun diceSiempreElMotivo() {
        fun de(a: Accion, t: Long, v: Int = 50) = m.run { decide(Suceso(a, t), v); motivo }
        assertEquals(listOf(Motivo.SUENA, Motivo.MUY_JUNTO, Motivo.SUENA, Motivo.FALLO_REPETIDO, Motivo.TRAS_CONFIRMAR, Motivo.EN_SILENCIO, Motivo.NO_SUENA),
            listOf(de(MOVER, 0), de(MOVER, 50), de(ERROR, 60), de(ERROR, 90), de(MOVER, 110), de(MOVER, 900, 0), de(PARAR, 901)))
    }

    /** Deja en build/cadencia.csv lo que decide la app con cada paso: cuatro segundos corriendo, el tope y tres pulsaciones. */
    @Test fun tablaDeCadencia() {
        val x = Mezclador(Random(1))
        val pasos = mantenida(0, 4_000)
        val fin = pasos.last().cuando
        val todos = pasos + Suceso(TOPE, fin + 45) + listOf(500L, 900, 1_300).map { Suceso(MOVER, fin + it) }
        var antes: Long? = null
        val filas = todos.map { s ->
            val v = x.decide(s, 50)
            val hueco = if (v != null) antes?.let { s.cuando - it } else null
            if (v != null) antes = s.cuando
            listOf(0, s.cuando, s.accion, s.paso, if (v != null) "suena" else "omite", x.motivo, v?.sonido ?: "", hueco ?: "", "%.2f".format(java.util.Locale.ROOT, -x.bajada), v?.ganancia?.let { "%.4f".format(java.util.Locale.ROOT, it) } ?: "").joinToString(",")
        }
        File("build/cadencia.csv").apply { parentFile.mkdirs() }.writeText("entrada_ms,cambio_de_foco_ms,accion,paso,decision,motivo,sonido,hueco_ms,bajada_dB,ganancia_al_50\n" + filas.joinToString("\n") + "\n")
        assertEquals("suena", filas[pasos.size].split(",")[4])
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
