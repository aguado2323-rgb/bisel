package com.bisel.launcher.navegacion

import android.view.KeyEvent
import com.bisel.launcher.Boton
import com.bisel.launcher.Vista
import com.bisel.nucleo.Direccion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class RelojDeMano : Reloj {
    private class Aviso(val a: Long, val que: () -> Unit)
    private val avisos = mutableListOf<Aviso>()
    private var hora = 10_000L

    override fun ahora() = hora
    override fun programar(espera: Long, que: () -> Unit): () -> Unit { val a = Aviso(hora + espera, que); avisos += a; return { avisos -= a } }

    fun pasan(ms: Long) {
        val fin = hora + ms
        while (true) { val a = avisos.filter { it.a <= fin }.minByOrNull { it.a } ?: break; avisos -= a; hora = a.a; a.que() }
        hora = fin
    }
}

private class Apuntador : Mandado {
    val hecho = mutableListOf<String>()
    var elegido: String? = "Cometa"
    override var vista: Vista = Vista.Inicio
    override var tapado = false
    override var rapido = false
    override var ocupado = false
    override var video = false
    override var puedeCambiar = true
    override var cambiados = false
    override var enTeclas = false
    override fun queMantiene(): Any? = elegido
    override fun pulsar(b: Boton) { hecho += b.name }
    override fun mover(d: Direccion, repetida: Boolean) { hecho += d.name + if (repetida) "+" else "" }
    override fun saltar(paso: Int, repetida: Boolean) { hecho += "página $paso" }
    override fun saltarLetra(paso: Int, repetida: Boolean) { hecho += "letra $paso" }
    var soltados = 0
    override fun soltado() { soltados++ }
    override fun cambiarConStick() { hecho += "cambiar" }
    override fun teclear(t: String) { hecho += "«$t»" }
    override fun borrar() { hecho += "borrar" }
    override fun terminarEscritura() { hecho += "terminar" }
}

class MandoTest {
    private val reloj = RelojDeMano()
    private val quien = Apuntador()
    private val mando = Mando(quien, reloj)

    private fun baja(k: Int, deMando: Boolean = true, letra: Int = 0, repeticion: Int = 0) = mando.tecla(Pulsada(k, true, repeticion, letra = letra, deMando = deMando))
    private fun sube(k: Int, deMando: Boolean = true) = mando.tecla(Pulsada(k, false, deMando = deMando))
    private fun toca(k: Int, deMando: Boolean = true, letra: Int = 0) { baja(k, deMando, letra); sube(k, deMando) }
    private fun hecho(vararg que: String) = assertEquals(que.toList(), quien.hecho)

    private val start = KeyEvent.KEYCODE_BUTTON_START

    @Test
    fun startSoltadoAntesDelUmbralAbreElMenu() { baja(start); reloj.pasan(549); hecho(); sube(start); hecho("START"); reloj.pasan(2_000); hecho("START") }

    @Test
    fun startEnElUmbralJuegaUnaSolaVez() { baja(start); reloj.pasan(550); hecho("JUGAR"); reloj.pasan(3_000); sube(start); hecho("JUGAR") }

    @Test
    fun startJuegaUnaVezAunqueAndroidTambienAviseDeQueSeMantiene() {
        baja(start)
        reloj.pasan(500)
        mando.tecla(Pulsada(start, true, 1, larga = true, deMando = true))
        reloj.pasan(100)
        sube(start)
        hecho("JUGAR")
    }

    @Test
    fun siMientrasTantoCambiaLoElegidoNoSeJuegaNiSeAbreElMenu() { baja(start); quien.elegido = "Otro"; reloj.pasan(600); sube(start); hecho() }

    @Test
    fun otroBotonOPerderElFocoDejanStartEnNada() {
        baja(start); toca(KeyEvent.KEYCODE_BUTTON_Y); reloj.pasan(600); sube(start)
        hecho("Y")
        baja(start); mando.perderFoco(); reloj.pasan(600); sube(start)
        hecho("Y")
    }

    @Test
    fun startCanceladoNoAbreNada() { baja(start); mando.tecla(Pulsada(start, false, cancelada = true, deMando = true)); hecho() }

    @Test
    fun dondeNoSePuedeJugarStartRespondeAlApretar() { quien.elegido = null; baja(start); hecho("START"); sube(start); reloj.pasan(600); hecho("START") }

    @Test
    fun loQueSeMantieneSeRepiteYParaAlSoltar() {
        val abajo = KeyEvent.KEYCODE_DPAD_DOWN
        baja(abajo)
        reloj.pasan(299); hecho("ABAJO")
        reloj.pasan(1); hecho("ABAJO", "ABAJO+")
        // Las de Android no cuentan: van a otro ritmo.
        baja(abajo, repeticion = 1); hecho("ABAJO", "ABAJO+")
        sube(abajo); reloj.pasan(5_000); hecho("ABAJO", "ABAJO+")
    }

    @Test
    fun noSeSigueCorriendoPorOtraVistaNiDetrasDeUnaPreguntaNiAlAbrirUnJuego() {
        listOf<() -> Unit>({ quien.vista = Vista.Ficha("a") }, { quien.tapado = true }, { quien.ocupado = true }, { mando.perderFoco() }).forEach { pasa ->
            quien.vista = Vista.Inicio; quien.tapado = false; quien.ocupado = false; quien.hecho.clear()
            baja(KeyEvent.KEYCODE_DPAD_RIGHT); pasa(); reloj.pasan(3_000)
            hecho("DERECHA")
            sube(KeyEvent.KEYCODE_DPAD_RIGHT)
        }
    }

    @Test
    fun conAYBCambiadosSeCambianLosDelMandoYNadaMas() {
        quien.cambiados = true
        toca(KeyEvent.KEYCODE_BUTTON_A); toca(KeyEvent.KEYCODE_BUTTON_B); toca(KeyEvent.KEYCODE_DPAD_CENTER); toca(KeyEvent.KEYCODE_BACK)
        hecho("B", "A", "A", "B")
    }

    @Test
    fun unTecladoDeVerdadEscribe() {
        quien.vista = Vista.Escribir
        toca(KeyEvent.KEYCODE_Z, false, 'z'.code); toca(KeyEvent.KEYCODE_DEL, false); toca(KeyEvent.KEYCODE_ENTER, false)
        hecho("«z»", "borrar", "terminar")
    }

    @Test
    fun elIntroDeUnMandoEsA() { quien.vista = Vista.Escribir; mando.tecla(Pulsada(KeyEvent.KEYCODE_ENTER, true, porMando = true)); hecho("A") }

    @Test
    fun conUnaPreguntaDelanteElTecladoNoEscribe() { quien.vista = Vista.Buscar; quien.tapado = true; toca(KeyEvent.KEYCODE_Z, false, 'z'.code); toca(KeyEvent.KEYCODE_ENTER, false); hecho("A") }

    @Test
    fun cualquierBotonSaltaElVideoMenosElVolumen() {
        quien.video = true
        assertFalse(baja(KeyEvent.KEYCODE_VOLUME_UP)); assertTrue(quien.video)
        assertTrue(baja(start)); assertFalse(quien.video)
        hecho()
    }

    /** Hay mandos que mandan el gatillo como botón y como eje: vale por uno. */
    @Test
    fun elGatilloQueLlegaDosVecesCuentaUna() {
        baja(KeyEvent.KEYCODE_BUTTON_R2); reloj.pasan(20); mando.ejes(Ejes(0f, 1f, 0f, 0f))
        hecho("R2")
        sube(KeyEvent.KEYCODE_BUTTON_R2); mando.ejes(Ejes(0f, 0f, 0f, 0f)); reloj.pasan(1_000)
        mando.ejes(Ejes(0f, 1f, 0f, 0f)); mando.ejes(Ejes(0f, .9f, 0f, 0f))
        hecho("R2", "R2")
    }

    @Test
    fun losGatillosSoloCorrenEnUnaLista() {
        baja(KeyEvent.KEYCODE_BUTTON_L2); reloj.pasan(1_000); sube(KeyEvent.KEYCODE_BUTTON_L2); hecho("L2")
        quien.vista = Vista.Carpeta("snes"); quien.hecho.clear()
        baja(KeyEvent.KEYCODE_BUTTON_L2); reloj.pasan(300); sube(KeyEvent.KEYCODE_BUTTON_L2); reloj.pasan(1_000); hecho("L2", "L2")
    }

    @Test
    fun elStickDerechoParaAlVolverAlCentro() {
        mando.ejes(Ejes(0f, 0f, 0f, 1f)); reloj.pasan(300); mando.ejes(Ejes(0f, 0f, 0f, 0f)); reloj.pasan(2_000)
        hecho("página 1", "página 1")
    }

    @Test
    fun r3CambiaUnaVezYSinOtraPantallaNoLlegaAAndroid() {
        val r3 = KeyEvent.KEYCODE_BUTTON_THUMBR
        baja(r3); baja(r3, repeticion = 1); sube(r3); hecho("cambiar")
        quien.puedeCambiar = false
        assertTrue(baja(r3)); hecho("cambiar")
    }

    /** Select y luego R3, sin soltar el primero: cada uno hace lo suyo una vez. */
    @Test
    fun selectYLuegoR3() { baja(KeyEvent.KEYCODE_BUTTON_SELECT); baja(KeyEvent.KEYCODE_BUTTON_THUMBR); sube(KeyEvent.KEYCODE_BUTTON_THUMBR); sube(KeyEvent.KEYCODE_BUTTON_SELECT); hecho("SELECT", "cambiar") }

    /** Quien recibe sabe cuándo acaba un recorrido, una sola vez, se suelte o se pierda el foco. */
    @Test
    fun avisaAlSoltar() {
        baja(KeyEvent.KEYCODE_DPAD_DOWN); reloj.pasan(900)
        assertEquals(0, quien.soltados)
        sube(KeyEvent.KEYCODE_DPAD_DOWN); reloj.pasan(900)
        assertEquals(1, quien.soltados)
        baja(KeyEvent.KEYCODE_DPAD_DOWN); mando.perderFoco(); sube(KeyEvent.KEYCODE_DPAD_DOWN)
        assertEquals(2, quien.soltados)
    }
}
