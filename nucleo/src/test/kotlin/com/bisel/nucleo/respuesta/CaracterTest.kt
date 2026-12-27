package com.bisel.nucleo.respuesta

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CaracterTest {
    /** Quien viene de la 0.3.26 sin haber tocado nada. */
    private val deFabrica = Respuestas(220, 6, 50, false, 50, false, 100, true)

    @Test fun unPerfilNoEnciendeLoApagado() = Caracter.entries.forEach {
        val p = it.sobre(deFabrica.copy(volumen = 0, vibracion = false))
        assertEquals(0, p.volumen); assertFalse(p.vibracion)
    }

    @Test fun laVibracionPuestaSeConservaMenosEnInstant() =
        assertEquals(listOf(true, true, true, false), Caracter.entries.map { it.sobre(deFabrica.copy(vibracion = true)).vibracion })

    @Test fun recienElegidoNoTieneCambiosYSeReconoce() = Caracter.entries.forEach { c ->
        listOf(deFabrica, deFabrica.copy(volumen = 0), deFabrica.copy(vibracion = true)).forEach { a ->
            assertEquals(0, c.cambios(c.sobre(a))); assertEquals(c, Caracter.de(c.sobre(a)))
        }
    }

    /** Natural es Bisel tal como venía: al actualizar nadie ve cambiado lo que no ha tocado, y lo que haya tocado se dice. */
    @Test fun alActualizarNadaCambia() {
        assertEquals(Caracter.NATURAL, Caracter.de(deFabrica))
        assertEquals(0, Caracter.NATURAL.cambios(deFabrica))
        assertEquals(1, Caracter.NATURAL.cambios(deFabrica.copy(aumento = 9)))
    }

    @Test fun instantNoMueveNada() = Caracter.INSTANT.sobre(deFabrica).run { assertTrue(Movimientos(ritmo).quieto && aumento == 0 && reducido) }

    /** Una muestra en Ajustes pasa por las mismas reglas: con el volumen a cero o la vibración quitada, calla. */
    @Test fun laMuestraRespetaElSilencio() = Caracter.entries.forEach { c ->
        val p = c.sobre(deFabrica.copy(volumen = 0))
        assertEquals(null, Mezclador().decide(Suceso(Accion.ACEPTAR, 0), p.volumen))
        assertEquals(null, Pulsador(Capacidades(true, true)).decide(Suceso(Accion.ACEPTAR, 0), p.vibracion, p.intensidad, p.vibrarAlNavegar))
    }
}
