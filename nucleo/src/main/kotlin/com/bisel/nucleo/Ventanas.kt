package com.bisel.nucleo

/** Lo que escribe «dumpsys window windows». Un emulador puede enseñar algo en la otra pantalla sin abrir allí ninguna actividad: solo se ve aquí. */
object Ventanas {
    /** Lo que hace falta de cada ventana. */
    const val FILTRO = "Window #|mDisplayId=|package=|isVisible="

    private val pantalla = Regex("\\bmDisplayId=(\\d+)")
    private val paquete = Regex("\\bpackage=([A-Za-z0-9_.]+)")

    /** [de] enseña algo en esa pantalla. */
    fun tapa(texto: String, en: Int, de: String): Boolean {
        var aqui = false
        var suya = false
        for (l in texto.lineSequence()) {
            if ("Window #" in l) { aqui = false; suya = false }
            pantalla.find(l)?.let { aqui = it.groupValues[1].toInt() == en }
            paquete.find(l)?.let { suya = it.groupValues[1] == de }
            if (aqui && suya && "isVisible=true" in l) return true
        }
        return false
    }
}
