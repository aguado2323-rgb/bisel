package com.bisel.launcher.navegacion

import com.bisel.nucleo.Cursor
import com.bisel.nucleo.Desplazamiento
import com.bisel.nucleo.Direccion
import com.bisel.nucleo.Direccion.ABAJO
import com.bisel.nucleo.Direccion.ARRIBA
import com.bisel.nucleo.Direccion.DERECHA
import com.bisel.nucleo.Direccion.IZQUIERDA
import com.bisel.nucleo.Zona
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CaminoBuscarTest {
    private fun zonas(juegos: Int, demas: Int, ultimas: Int) =
        listOf(Zona("j", juegos, juegos.coerceAtLeast(1), 1, Desplazamiento.HORIZONTAL), Zona("t", 50, 10, 5), Zona("d", demas, 1, demas.coerceAtLeast(1)), Zona("u", ultimas, 3))
    private fun va(z: List<Zona>, desde: Cursor, d: Direccion) = CaminoBuscar.paso(d, z, desde, 24)

    @Test
    fun delTecladoALosResultadosYVuelta() {
        val z = zonas(3, 2, 2)
        assertEquals(Cursor(1, 25), va(z, Cursor(1, 24), DERECHA))
        assertEquals(Cursor(0, 0), va(z, Cursor(1, 29), DERECHA))
        assertEquals(Cursor(0, 1), va(z, Cursor(0, 0), DERECHA))
        assertNull(va(z, Cursor(0, 2), DERECHA))
        assertEquals(Cursor(0, 0), va(z, Cursor(0, 1), IZQUIERDA))
        assertEquals(Cursor(1, 24), va(z, Cursor(0, 0), IZQUIERDA))
        assertEquals(Cursor(2, 0), va(z, Cursor(0, 2), ABAJO))
        assertEquals(Cursor(2, 1), va(z, Cursor(2, 0), ABAJO))
        assertNull(va(z, Cursor(2, 1), ABAJO))
        assertEquals(Cursor(0, 0), va(z, Cursor(2, 0), ARRIBA))
        assertEquals(Cursor(1, 24), va(z, Cursor(2, 1), IZQUIERDA))
        assertNull(va(z, Cursor(1, 4), ARRIBA))
    }

    @Test
    fun lasUltimasEstanDebajoDelTeclado() {
        val z = zonas(0, 1, 2)
        assertEquals(Cursor(3, 0), va(z, Cursor(1, 41), ABAJO))
        assertEquals(Cursor(3, 1), va(z, Cursor(1, 49), ABAJO))
        assertEquals(Cursor(1, 24), va(z, Cursor(3, 1), ARRIBA))
        assertEquals(Cursor(2, 0), va(z, Cursor(3, 1), DERECHA))
        assertNull(va(zonas(0, 0, 0), Cursor(1, 45), ABAJO))
    }

    /** Lo que no tiene nada no se pisa. */
    @Test
    fun sinResultadosNoSeSaleDelTeclado() {
        assertNull(va(zonas(0, 0, 3), Cursor(1, 9), DERECHA))
        assertEquals(Cursor(2, 0), va(zonas(0, 4, 0), Cursor(1, 9), DERECHA))
        assertNull(va(zonas(0, 4, 0), Cursor(2, 0), ARRIBA))
        assertNull(va(zonas(2, 0, 0), Cursor(0, 0), ABAJO))
        assertNull(CaminoBuscar.resultados(zonas(0, 0, 3)))
    }

    /** Con el arte en la otra pantalla, los resultados van encima del teclado: los juegos y, a su derecha, lo demás. */
    @Test
    fun conElTecladoDebajoSeSubeALosResultados() {
        fun va(z: List<Zona>, desde: Cursor, d: Direccion) = CaminoBuscar.apilado(d, z, desde) { if (it == 1) 24 else 0 }
        val z = zonas(3, 2, 0)
        assertEquals(Cursor(0, 0), va(z, Cursor(1, 2), ARRIBA))
        assertEquals(Cursor(2, 0), va(z, Cursor(1, 7), ARRIBA))
        assertNull(va(z, Cursor(1, 9), DERECHA))
        assertEquals(Cursor(2, 0), va(z, Cursor(0, 2), DERECHA))
        assertEquals(Cursor(0, 0), va(z, Cursor(2, 1), IZQUIERDA))
        assertEquals(Cursor(2, 1), va(z, Cursor(2, 0), ABAJO))
        assertEquals(Cursor(1, 24), va(z, Cursor(2, 1), ABAJO))
        assertEquals(Cursor(1, 24), va(z, Cursor(0, 1), ABAJO))
        assertEquals(Cursor(0, 0), va(zonas(3, 0, 0), Cursor(1, 9), ARRIBA))
        assertEquals(Cursor(2, 0), va(zonas(0, 3, 0), Cursor(1, 0), ARRIBA))
        assertEquals(Cursor(1, 24), va(zonas(0, 3, 0), Cursor(2, 0), IZQUIERDA))
        // Sin nada escrito, ahí están las últimas.
        assertEquals(Cursor(3, 2), va(zonas(0, 0, 3), Cursor(1, 9), ARRIBA))
        assertEquals(Cursor(1, 24), va(zonas(0, 0, 3), Cursor(3, 1), ABAJO))
        assertNull(va(zonas(0, 0, 0), Cursor(1, 3), ARRIBA))
    }
}
