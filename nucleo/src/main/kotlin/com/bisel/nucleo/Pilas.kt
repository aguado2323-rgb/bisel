package com.bisel.nucleo

/** Lo que escribe «am stack list»: qué hay abierto en cada pantalla, de delante atrás. */
object Pilas {
    private val pantalla = Regex("\\bdisplayId=(\\d+)")
    private val arriba = Regex("topActivity=ComponentInfo\\{([A-Za-z0-9_.]+)/")
    private val tarea = Regex("taskId=\\d+: ([A-Za-z0-9_.]+)/")

    /** El paquete de la app que se ve en esa pantalla. Nulo si no se ve ninguna. */
    fun delante(texto: String, en: Int): String? {
        var aqui = false
        for (l in texto.lineSequence()) {
            if ("taskId=" !in l) { pantalla.find(l)?.let { aqui = it.groupValues[1].toInt() == en }; continue }
            if (aqui && "visible=true" in l) return (arriba.find(l) ?: tarea.find(l) ?: continue).groupValues[1]
        }
        return null
    }
}
