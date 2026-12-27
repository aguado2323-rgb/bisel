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

}
