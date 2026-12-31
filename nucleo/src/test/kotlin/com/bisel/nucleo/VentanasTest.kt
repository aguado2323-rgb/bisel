package com.bisel.nucleo

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VentanasTest {
    private fun ventana(n: Int, pantalla: Int, paquete: String, seVe: Boolean) = """
  Window #$n Window{a1b2c$n u0 $paquete/$paquete.Una}:
    mDisplayId=$pantalla rootTaskId=1 mSession=Session{8d1 4242:u0a10199} mClient=android.os.BinderProxy@77
    mOwnerUid=10199 showForAllUsers=false package=$paquete appop=NONE
    isOnScreen=$seVe
    isVisible=$seVe"""

    private val juego = "dev.nxnative.android.peanuts"

    @Test fun soloCuentaLoQueEnseñaElJuegoEnEsaPantalla() {
        val arriba = ventana(3, 0, juego, true)
        val bisel = ventana(2, 4, "com.bisel.launcher", true)
        assertFalse(Ventanas.tapa(arriba + bisel, 4, juego))
        assertTrue(Ventanas.tapa(arriba + ventana(1, 4, juego, true) + bisel, 4, juego))
        assertFalse(Ventanas.tapa(arriba + ventana(1, 4, juego, false) + bisel, 4, juego))
        assertFalse(Ventanas.tapa(arriba + ventana(1, 4, "com.otra.app", true) + bisel, 4, juego))
        assertFalse(Ventanas.tapa("", 4, juego))
    }
}
