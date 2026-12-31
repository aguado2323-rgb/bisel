package com.bisel.nucleo

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class VentanasTest {
    private fun ventana(pantalla: Int, paquete: String, tipo: String = "BASE_APPLICATION", seVe: Boolean = true) = """
  Window #7 Window{a1b2c u0 $paquete/$paquete.Una}:
    mDisplayId=$pantalla rootTaskId=1 mSession=Session{8d1 4242:u0a10199} mClient=android.os.BinderProxy@77
    mOwnerUid=10199 showForAllUsers=false package=$paquete appop=NONE
    mAttrs={(0,0)(fillxfill) sim={adjust=pan} ty=$tipo fmt=TRANSLUCENT wanim=0x1
    isOnScreen=$seVe
    isVisible=$seVe"""

    private val juego = "dev.nxnative.android.peanuts"
    private val bisel = ventana(4, "com.bisel.launcher")

    /** El guion de verdad, con un «dumpsys» que escribe [texto]. */
    private fun tapa(texto: String): Boolean? {
        val dir = kotlin.io.path.createTempDirectory().toFile()
        try {
            File(dir, "lista").writeText(texto)
            File(dir, "dumpsys").apply { writeText("#!/bin/sh\ncat '${dir.path}/lista'\n"); setExecutable(true) }
            val g = File(dir, "g.sh").apply { writeText(Ventanas.guion) }
            val p = ProcessBuilder("sh", g.path, juego, "4", "com.bisel.launcher").redirectErrorStream(true).apply { environment()["PATH"] = dir.path + ":" + System.getenv("PATH") }.start()
            return Ventanas.leer(p.inputStream.bufferedReader().readText())
        } finally { dir.deleteRecursively() }
    }

    @Test fun loQueEnseñaElJuegoEnEsaPantalla() {
        val arriba = ventana(0, juego)
        assertEquals(false, tapa(arriba + bisel))
        assertEquals(true, tapa(arriba + ventana(4, juego, "PRESENTATION") + bisel))
        assertEquals(true, tapa(ventana(4, juego, "APPLICATION_OVERLAY") + bisel))
        assertEquals(false, tapa(arriba + ventana(4, juego, seVe = false) + bisel))
        assertEquals(false, tapa(ventana(14, juego) + bisel))
        assertEquals(false, tapa(arriba + bisel + ventana(4, juego)))
    }

    @Test fun loQueEnseñaOtraApp() {
        assertEquals(true, tapa(ventana(4, "com.otra.app") + bisel))
        assertEquals(true, tapa(ventana(4, "com.otra.app") + ventana(4, "com.bisel.launcher", seVe = false)))
        assertEquals(false, tapa(ventana(4, "com.otra.app", "APPLICATION_OVERLAY") + ventana(4, "com.android.systemui", "NAVIGATION_BAR") + bisel))
        assertEquals(false, tapa(bisel + ventana(4, "com.otra.app")))
    }

    /** Con el panel encima, lo que tapa a Bisel sigue ahí. */
    @Test fun loQueBiselTieneEncimaNoCuenta() {
        val panel = ventana(4, "com.bisel.launcher", "APPLICATION_OVERLAY")
        assertEquals(true, tapa(panel + ventana(4, juego, "PRESENTATION") + bisel))
        assertEquals(false, tapa(panel + bisel))
    }

    @Test fun siNoSePuedeMirarNoSeSabe() = assertEquals(null, tapa(""))
}
