package com.bisel.launcher.navegacion

import com.bisel.nucleo.Destino
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

private const val GRANDE = 0
private const val PEQUENA = 4

class RepartoTest {
    private val si = listOf(true, false)

    /** Todo lo que puede pasar: con o sin segunda, apagada, cambiada, jugando en una o en otra, en Ajustes y con pasos. */
    private val todos = listOf(null, PEQUENA).flatMap { s -> si.flatMap { d -> si.flatMap { c -> listOf(null, GRANDE, PEQUENA).flatMap { j -> si.flatMap { a -> si.map { p -> Reparto(s, d, c, j, a, p) } } } } } }

    /** Las reglas que estaban repartidas por la interfaz de la 0.3.26, tal cual. */
    private fun deLa0326(r: Reparto, pantalla: Int, principal: Boolean): Papel = when {
        r.juego != null && r.doble && r.juego != pantalla -> Papel.LISTAS
        r.pasos && r.doble && pantalla != 0 -> Papel.PASOS
        r.doble && r.ajustes -> if (principal) Papel.TODO else Papel.MUESTRA
        r.doble && principal != r.cambiadas -> Papel.ARTE
        r.doble -> Papel.LISTAS
        principal -> Papel.TODO
        else -> Papel.NINGUNO
    }

    @Test
    fun cadaPantallaEnsenaLoMismoQueAntes() = todos.forEach { r ->
        assertEquals(deLa0326(r, GRANDE, true), r.papel(GRANDE, true), "$r, grande")
        assertEquals(deLa0326(r, PEQUENA, false), r.papel(PEQUENA, false), "$r, pequeña")
    }

    @Test
    fun conDosPantallasSeEligeEnUnaSola() = todos.filter { it.doble && it.juego == null && !it.ajustes && !it.pasos }.forEach { r ->
        assertEquals(setOf(Papel.LISTAS, Papel.ARTE), setOf(r.papel(GRANDE, true), r.papel(PEQUENA, false)), "$r")
    }

    @Test
    fun lasPreguntasYElMenuSalenEnUnaPantallaYSoloEnUna() = todos.filter { it.juego == null || it.doble }.forEach { r ->
        assertEquals(1, listOf(r.avisa(GRANDE, true), r.avisa(PEQUENA, false)).count { it }, "avisos: $r")
        assertEquals(1, listOf(r.conMenu(GRANDE, true), r.conMenu(PEQUENA, false)).count { it }, "menú: $r")
    }

    @Test
    fun jugandoTodoVaEnLaQueQuedaLibre() = listOf(GRANDE, PEQUENA).forEach { donde ->
        val r = Reparto(PEQUENA, dos = true, cambiadas = false, juego = donde)
        val otra = if (donde == GRANDE) PEQUENA else GRANDE
        assertEquals(otra, r.libre)
        assertEquals(Papel.LISTAS, r.papel(otra, otra == GRANDE))
        assertEquals(true, r.avisa(otra, otra == GRANDE) && r.conMenu(otra, otra == GRANDE))
        assertFalse(r.avisa(donde, donde == GRANDE) || r.conMenu(donde, donde == GRANDE))
    }

    /** Se desenchufa, o el sistema la quita: todo vuelve a la única que queda. */
    @Test
    fun sinLaSegundaTodoVuelveALaPrincipal() = todos.filter { it.segunda == null }.forEach { r ->
        assertFalse(r.doble || r.chica)
        assertEquals(if (r.juego != null && r.doble) Papel.LISTAS else Papel.TODO, r.papel(GRANDE, true))
        assertEquals(GRANDE, r.pantallaDe(Destino.ABAJO))
        if (r.juego == GRANDE) assertNull(r.libre)
    }

    /** Con el menú entero, la grande es como si fuera la única y la otra acompaña, estén como estén cambiadas. */
    @Test
    fun conElMenuEnteroLaOtraAcompana() = todos.filter { it.doble && it.juego == null }.map { it.copy(menuEntero = true) }.forEach { r ->
        assertEquals(Papel.TODO, r.papel(GRANDE, true), "$r")
        assertEquals(if (r.pasos) Papel.PASOS else if (r.ajustes) Papel.MUESTRA else Papel.COMPANIA, r.papel(PEQUENA, false), "$r")
        assertEquals(listOf(true, false), listOf(r.avisa(GRANDE, true), r.avisa(PEQUENA, false)), "$r")
        assertEquals(listOf(true, false), listOf(r.conMenu(GRANDE, true), r.conMenu(PEQUENA, false)), "$r")
        assertFalse(r.chica)
        assertEquals(Reparto.Cambio.MENU_ARRIBA, r.alCambiar(true))
    }

    /** Jugando, o sin la segunda, el menú entero no cambia nada. */
    @Test
    fun jugandoElMenuEnteroNoCambiaNada() = todos.filter { !it.doble || it.juego != null }.forEach { r ->
        val con = r.copy(menuEntero = true)
        fun Reparto.todo() = listOf(GRANDE, PEQUENA).map { p -> Triple(papel(p, p == GRANDE), avisa(p, p == GRANDE), conMenu(p, p == GRANDE)) } + listOf(chica, libre, alCambiar(true), alCambiar(false))
        assertEquals(r.todo(), con.todo(), "$r")
    }

    @Test
    fun cambiarDeSitio() {
        assertEquals(Reparto.Cambio.UNA_SOLA, Reparto(null, true, false).alCambiar(true))
        assertEquals(Reparto.Cambio.APAGADA, Reparto(PEQUENA, false, false).alCambiar(true))
        assertEquals(Reparto.Cambio.CAMBIA, Reparto(PEQUENA, true, false).alCambiar(false))
        assertEquals(Reparto.Cambio.MUEVE_EL_JUEGO, Reparto(PEQUENA, true, false, GRANDE).alCambiar(true))
        assertEquals(Reparto.Cambio.JUEGO_FIJO, Reparto(PEQUENA, true, false, GRANDE).alCambiar(false))
    }
}
