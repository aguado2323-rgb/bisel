package com.bisel.launcher.red

import com.bisel.launcher.HiloManual
import com.bisel.nucleo.CuentaRomm
import com.bisel.nucleo.FalloRed
import com.bisel.nucleo.Romm
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

class ServidorRommTest {
    private class Banco(vararg respuestas: () -> CuentaRomm?) {
        val hilo = HiloManual()
        val claves = HashMap<String, String>()
        val dicho = ArrayList<Result<String>>()
        val aparatos = ArrayList<String>()
        var ahora = 0L
        private val quedan = ArrayDeque(respuestas.toList())
        val romm = ServidorRomm(CoroutineScope(SupervisorJob() + hilo), { claves[it].orEmpty() }, { k, v -> claves[k] = v }, { url, aparato ->
            aparatos += aparato
            Romm.Companion.Emparejamiento(url, "ABCD", "$url/pair", 1, 100) { ahora += 10; quedan.removeFirstOrNull()?.invoke() }
        }, { "Jugador" }, hilo) { ahora }

        /** La espera entre pregunta y pregunta es de verdad, de un milisegundo. */
        fun correr(hasta: () -> Boolean) { val fin = System.nanoTime() + 5_000_000_000; while (!hasta()) { hilo.correr(); check(System.nanoTime() < fin) { "No termina" }; Thread.sleep(1) } }
        fun aprobar() = romm.aprobar("http://casa") { dicho += it }
    }

    private val buena = CuentaRomm("http://casa", "Bearer x")

    /** La red se cae un momento y luego lo aprueban. */
    @Test fun seApruebaAunqueSeCorte() = Banco({ null }, { throw IOException("sin red") }, { buena }).run {
        aprobar(); correr { romm.emparejando != null }; assertEquals("ABCD", romm.emparejando!!.codigo)
        correr { dicho.isNotEmpty() }
        assertEquals("Hola, Jugador", dicho.single().getOrNull()); assertEquals(listOf("http://casa", "Jugador", "Bearer x"), listOf("romm.url", "romm.usuario", "romm.acceso").map { claves[it] })
        romm.olvidar(); assertTrue(listOf("romm.url", "romm.usuario", "romm.acceso").all { claves[it] == "" }); assertTrue(claves["aparato"]!!.isNotEmpty())
    }

    @Test fun siSeRechazaNoSeGuardaNada() = Banco({ throw FalloRed("Lo has rechazado en RomM.", 400) }).run {
        aprobar(); correr { dicho.isNotEmpty() }
        assertEquals("Lo has rechazado en RomM.", dicho.single().exceptionOrNull()?.message); assertNull(claves["romm.acceso"])
    }

    @Test fun elCodigoCaduca() = Banco().run { aprobar(); correr { dicho.isNotEmpty() }; assertEquals("El código ha caducado. Pide otro.", dicho.single().exceptionOrNull()?.message) }

    /** Salir de la página y volver a entrar: lo de antes no contesta, y el aparato es el mismo. */
    @Test fun alSalirDejaDePreguntar() = Banco({ null }, { null }, { buena }).run {
        aprobar(); correr { romm.emparejando != null }; romm.dejar(); assertNull(romm.emparejando)
        aprobar(); correr { dicho.isNotEmpty() }
        assertEquals(1, dicho.size); assertEquals(1, aparatos.toSet().size); assertEquals(2, aparatos.size)
    }
}
