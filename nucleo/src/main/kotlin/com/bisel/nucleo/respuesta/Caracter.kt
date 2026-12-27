package com.bisel.nucleo.respuesta

/** Lo que se puede elegir en Movimiento, sonido y vibración. Cada cosa por separado. */
data class Respuestas(
    /** Lo que dura una transición, en milisegundos: 420, 220, 110 o 0. */
    val ritmo: Int,
    /** Cuánto crece lo elegido, en tanto por ciento. */
    val aumento: Int,
    /** Sombras y capas que se separan, de 0 a 100. */
    val profundidad: Int,
    /** Sin desplazamientos ni cambios de tamaño, aunque el ritmo no sea cero. */
    val reducido: Boolean,
    val volumen: Int,
    val vibracion: Boolean,
    val intensidad: Int,
    val vibrarAlNavegar: Boolean
)

/** Un punto de partida para todo lo anterior. No se guarda cuál está puesto: se sabe mirando los valores. */
enum class Caracter(val nombre: String, private val valores: Respuestas) {
    MINIMAL("Minimal", Respuestas(220, 2, 25, false, 25, false, 60, false)),
    NATURAL("Natural", Respuestas(220, 6, 50, false, 50, false, 100, true)),
    EXPRESSIVE("Expressive", Respuestas(220, 6, 100, false, 75, false, 100, true)),
    INSTANT("Instant", Respuestas(0, 0, 0, true, 25, false, 100, false));

    /**
     * Estos valores sobre los que hay. Elegir un perfil nunca enciende lo que está apagado: quien tiene Bisel en silencio
     * sigue en silencio, y la vibración solo la activa su propio ajuste. Instant sí la apaga.
     */
    fun sobre(a: Respuestas): Respuestas = valores.copy(volumen = if (a.volumen == 0) 0 else valores.volumen, vibracion = a.vibracion && this != INSTANT)

    /** Cuántas cosas ha cambiado la persona respecto de este perfil. Silencio y vibración apagada no cuentan: el perfil las respeta. */
    fun cambios(a: Respuestas): Int = sobre(a).let { p ->
        listOf(p.ritmo != a.ritmo, p.aumento != a.aumento, p.profundidad != a.profundidad, p.reducido != a.reducido, p.volumen != a.volumen,
            p.vibracion != a.vibracion, p.intensidad != a.intensidad, p.vibrarAlNavegar != a.vibrarAlNavegar).count { it }
    }

    companion object {
        /** El que más se parece. Si [cambios] no es cero, se dice que está modificado. */
        fun de(a: Respuestas): Caracter = entries.minBy { (if (it == NATURAL) 0 else 1) + it.cambios(a) * 2 }
    }
}
