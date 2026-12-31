package com.bisel.nucleo

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RequisitosTest {
    @Test fun todoTieneConsolaYTraduccion() {
        val frases = File("../app/src/main/assets/en.txt").readLines().map { it.substringBefore('\t') }.toSet()
        val con = Consolas.todas.filter { Requisitos.de(it.id) != null }
        assertTrue(con.size == 11, con.map { it.id }.toString())
        con.forEach { k -> Requisitos.de(k.id)!!.let { assertTrue(it.nombre in frases, it.nombre); assertTrue(it.explicacion in frases, it.explicacion) } }
    }

    @Test fun soloSeAvisaDelPaqueteDondeEstorba() {
        assertTrue(Requisitos.comprimido("ps2", "/roms/ps2/Juego.ZIP")); assertFalse(Requisitos.comprimido("ps2", "/roms/ps2/juego.iso")); assertFalse(Requisitos.comprimido("arcade", "/roms/arcade/mslug.zip")); assertFalse(Requisitos.comprimido("snes", "/roms/snes/a.7z"))
    }
}
