package com.bisel.launcher.navegacion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TextoTest {
    private val avisos = mutableListOf<String>()
    private val texto = Texto { avisos += it }
    private val hecho = mutableListOf<String>()

    private fun campo(secreto: Boolean = false, valor: String = "") = Escritura("Contraseña", "De la carpeta", secreto, !secreto, valor) { hecho += it }

    @Test
    fun dejarUnaContrasenaAMediasNoLlegaABuscarNiSeUsa() {
        texto.teclear("zelda")
        val e = campo(secreto = true)
        texto.abrir(e)
        texto.teclear("s3creta")
        texto.cerrar()
        assertEquals("zelda", texto.busqueda)
        assertEquals("", e.texto)
        assertNull(e.entregar())
        assertNull(texto.campo)
        assertEquals(emptyList(), hecho)
    }

    @Test
    fun seEntregaUnaSolaVez() {
        val e = campo(valor = " nas ")
        texto.abrir(e)
        e.entregar()!!()
        assertNull(e.entregar())
        assertEquals(listOf("nas"), hecho)
    }

    @Test
    fun abrirOtroCampoTiraElDeAntes() {
        val uno = campo()
        texto.abrir(uno); texto.teclear("a medias"); texto.mayusculas()
        texto.abrir(campo())
        assertEquals("", uno.texto)
        assertNull(uno.entregar())
        assertEquals("", texto.campo!!.texto)
        assertEquals(0, texto.teclado)
    }

    @Test
    fun borrarVaDondeSeEscribe() {
        texto.teclear("mario")
        texto.abrir(campo(valor = "ab"))
        texto.borrar()
        assertEquals("a", texto.campo!!.texto)
        texto.cerrar()
        texto.borrar()
        assertEquals("mari", texto.busqueda)
    }

    @Test
    fun laMayusculaValeParaUna() {
        texto.mayusculas(); texto.letra("A")
        assertEquals(0, texto.teclado)
        texto.signos(); texto.letra("-"); texto.letra("!")
        assertEquals(2, texto.teclado)
    }

    @Test
    fun loQueNoCabeSeDice() {
        texto.teclear("a".repeat(5_000))
        texto.abrir(campo())
        texto.teclear("a".repeat(50_000))
        assertEquals("", texto.campo!!.texto)
        assertEquals(2, avisos.size)
    }
}
