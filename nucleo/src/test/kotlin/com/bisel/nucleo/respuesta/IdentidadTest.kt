package com.bisel.nucleo.respuesta

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class IdentidadTest {
    private fun suena(a: Accion, volumen: Int = 50, propios: Set<String> = emptySet()): Pair<Voz, Origen>? =
        Mezclador().decide(Suceso(a, 0), volumen, propios)?.let { v -> v to Identidad.resuelve(if (v.propio == null) Carga.FALTA else Carga.LISTA, Carga.LISTA) }

    @Test fun sinNadaImportadoTodoEsSignature() =
        (Accion.entries - Accion.PARAR).forEach { a -> assertEquals(Origen.SIGNATURE, suena(a)!!.second, a.name) }

    /** Quien solo trae uno conserva ese y oye Signature en lo demás. */
    @Test fun loImportadoMandaAccionPorAccion() {
        val soloVolver = setOf("back")
        assertEquals(setOf(Accion.VOLVER, Accion.CERRAR_MENU), (Accion.entries - Accion.PARAR).filter { suena(it, propios = soloVolver)!!.second == Origen.IMPORTADO }.toSet())
    }

    /** Al arrancar no se oye ni un momento un sonido que no toca. */
    @Test fun loQueSeEstaCargandoNoSeSustituye() {
        assertEquals(Origen.NADA, Identidad.resuelve(Carga.PENDIENTE, Carga.LISTA))
        assertEquals(Origen.NADA, Identidad.resuelve(Carga.FALTA, Carga.PENDIENTE))
    }

    @Test fun loQueNoSeLeePasaAlSiguiente() {
        assertEquals(Origen.SIGNATURE, Identidad.resuelve(Carga.FALLIDA, Carga.LISTA))
        assertEquals(Origen.RESPALDO, Identidad.resuelve(Carga.FALTA, Carga.FALLIDA))
        assertEquals(Origen.RESPALDO, Identidad.resuelve(Carga.FALLIDA, Carga.FALLIDA))
        (Sonido.entries - Sonido.COMPLETADO - Sonido.BIENVENIDA).forEach { assertNotNull(Identidad.respaldo(it), it.name) }
        assertNull(Identidad.respaldo(Sonido.BIENVENIDA))
    }

    /** El perfil cambia cuánto se oye, y una sola vez. Nunca qué se oye. */
    @Test fun losPerfilesSoloCambianElVolumen() {
        val base = Respuestas(220, 5, 50, false, 50, false, 100, true)
        val ganancias = Caracter.entries.associateWith { p -> suena(Accion.LANZAR, p.sobre(base).volumen)!!.first.also { assertEquals(Sonido.LANZAR, it.sonido) }.ganancia }
        assertEquals(mapOf(Caracter.MINIMAL to .25f, Caracter.NATURAL to .5f, Caracter.EXPRESSIVE to .75f, Caracter.INSTANT to .25f), ganancias)
        Caracter.entries.forEach { p ->
            assertEquals("select", suena(Accion.ACEPTAR, p.sobre(base).volumen, setOf("select"))!!.first.propio)
            assertNull(suena(Accion.LANZAR, p.sobre(base.copy(volumen = 0)).volumen))
        }
    }
}
