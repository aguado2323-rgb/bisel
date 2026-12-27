package com.bisel.nucleo.respuesta

import com.bisel.nucleo.respuesta.Accion.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HapticaTest {
    private val bueno = Capacidades(true, true, Efecto.entries.toSet(), Primitiva.entries.toSet())
    private val conAmplitud = Capacidades(true, amplitud = true)
    private val basico = Capacidades(true)

    @Test fun apagadaOSinMotorNoVibra() = Accion.entries.forEach {
        assertNull(Pulsador(bueno).decide(Suceso(it, 0), false))
        assertNull(Pulsador(bueno).decide(Suceso(it, 0), true, 0))
        assertNull(Pulsador(Capacidades(false, true, Efecto.entries.toSet(), Primitiva.entries.toSet())).decide(Suceso(it, 0), true))
    }

    @Test fun seUsaLoMejorQueHaya() {
        fun de(c: Capacidades, fuerza: Int = 100) = Pulsador(c).decide(Suceso(ACEPTAR, 0), true, fuerza)
        assertIs<Vibracion.Compuesta>(de(bueno))
        assertEquals(Vibracion.DeSerie(Efecto.CLIC), de(bueno.copy(primitivas = emptySet())))
        assertIs<Vibracion.Onda>(de(bueno.copy(primitivas = emptySet()), 50))
        assertEquals(Vibracion.Onda(listOf(0, 20), null), de(basico))
    }

    @Test fun unMotorBasicoNoZumbaAlMoverse() {
        val p = Pulsador(basico)
        listOf(MOVER, PARAR, AJUSTAR).forEach { assertNull(p.decide(Suceso(it, 1_000), true)) }
        listOf(ACEPTAR, TOPE, ERROR, LANZAR).forEach { assertNotNull(p.decide(Suceso(it, 1_000), true)) }
    }

    @Test fun lasFuerzasGuardanElOrdenDeLaTabla() {
        val orden = listOf(MOVER, VOLVER, TOPE, ACTIVAR, SECCION, ACEPTAR, ERROR, LANZAR)
        val a = orden.map { (Pulsador(conAmplitud).decide(Suceso(it, 0), true) as Vibracion.Onda).amplitud!! }
        assertEquals(a.sorted().distinct(), a)
        assertTrue(a.all { it in 1..255 })
    }

    @Test fun mantenidaCallaYLaRafagaSeEspacia() {
        val p = Pulsador(bueno)
        assertTrue((0L..2_000 step 45).all { p.decide(Suceso(MOVER, it, Paso.MANTENIDA), true) == null })
        // A 100 ms entre toques, uno de cada dos.
        assertEquals(3, (3_000L until 3_600 step 100).count { p.decide(Suceso(MOVER, it, Paso.RAFAGA), true) != null })
    }

    @Test fun pararNoSeSumaAlTope() {
        val p = Pulsador(bueno)
        assertNotNull(p.decide(Suceso(TOPE, 0), true))
        assertNull(p.decide(Suceso(PARAR, 60), true))
        assertNotNull(p.decide(Suceso(PARAR, 500), true))
    }

    @Test fun sinVibrarAlNavegarSoloLasConfirmaciones() {
        val vibran = Accion.entries.filter { Pulsador(bueno).decide(Suceso(it, 0), true, alNavegar = false) != null }
        assertEquals(setOf(ACEPTAR, VOLVER, ABRIR_MENU, CERRAR_MENU, ACTIVAR, DESACTIVAR, FAVORITO, ERROR, LANZAR), vibran.toSet())
    }

    @Test fun losDobles() {
        assertEquals(Vibracion.Onda(listOf(0, 20, 70, 20), null), Pulsador(basico).decide(Suceso(ERROR, 0), true))
        assertEquals(Vibracion.DeSerie(Efecto.DOBLE), Pulsador(Capacidades(true, efectos = Efecto.entries.toSet())).decide(Suceso(FAVORITO, 0), true))
    }
}
