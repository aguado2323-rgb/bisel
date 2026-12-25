package com.bisel.nucleo

/** Cada cuánto se repite una dirección mientras se mantiene pulsada. Igual en todos los mandos, diga lo que diga Android. */
object Repeticion {
    enum class Tipo { LISTA, TECLADO, VALOR }

    /** Milisegundos hasta el paso siguiente. [lleva]: lo que hace que se pulsó. */
    fun espera(lleva: Long, tipo: Tipo): Long = when {
        lleva < 250 -> 300
        tipo == Tipo.TECLADO -> 90
        tipo == Tipo.VALOR -> 100
        lleva < 1_200 -> 110
        lleva < 2_500 -> 70
        else -> 45
    }
}
