package com.bisel.launcher.descargas

import com.bisel.nucleo.FalloRed
import com.bisel.nucleo.JuegoRomm
import com.bisel.nucleo.Romm
import java.io.File

/** La cuenta de RomM de este momento. [quien] la distingue de las demás y no es ninguna clave. */
class CuentaDeRomm(val quien: String, val romm: Romm)

/** Un juego de RomM, con la cuenta con la que se pidió. */
class DeRomm(private val j: JuegoRomm, private val suya: CuentaDeRomm?, private val ahora: () -> CuentaDeRomm?) : Procedencia {
    override val nombre: String get() = "RomM"
    override fun aMedias(destino: File): Long = suya?.romm?.aMedias(j, destino) ?: 0
    override fun descartar(destino: File) { suya?.romm?.descartar(j, destino) }
    override fun traer(destino: File, seguir: () -> Boolean, avance: (Long, Long) -> Unit) {
        val cuenta = ahora()
        if (suya == null) throw FalloRed("RomM no está conectado")
        // El mismo número en otro servidor es otro juego.
        if (cuenta == null || cuenta.quien != suya.quien) throw Pausa("Se pidió con otra cuenta de RomM. Vuelve a conectarla y reinténtalo, o quita la descarga.")
        cuenta.romm.descargar(j, destino, seguir, avance)
    }
}
