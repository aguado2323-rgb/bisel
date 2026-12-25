package com.bisel.nucleo

import java.time.LocalDate

/** Minutos jugados cada día a cada juego: "2026-12-25" a identificador a minutos. */
data class Diario(val dias: Map<String, Map<String, Int>> = emptyMap()) {
    fun con(dia: LocalDate, juego: String, minutos: Int): Diario {
        if (minutos <= 0) return this
        val hoy = dias[dia.toString()].orEmpty()
        return Diario(dias + (dia.toString() to hoy + (juego to (hoy[juego] ?: 0) + minutos)))
    }

    /** Una sesión que pasa de medianoche se reparte entre los días. [fin] en minutos desde el comienzo de [dia]. */
    fun sesion(dia: LocalDate, fin: Int, juego: String, minutos: Int): Diario {
        val deHoy = minutos.coerceAtMost(fin.coerceAtLeast(0))
        val antes = minutos - deHoy
        val con = con(dia, juego, deHoy)
        return if (antes > 0) con.sesion(dia.minusDays(1), 1440, juego, antes) else con
    }

    fun total(dia: LocalDate): Int = dias[dia.toString()]?.values?.sum() ?: 0

    /** Los últimos [n] días, el de hoy al final. */
    fun ultimos(n: Int, hoy: LocalDate): List<Pair<LocalDate, Int>> = (n - 1 downTo 0).map { hoy.minusDays(it.toLong()).let { d -> d to total(d) } }

    /** Lo jugado a cada juego en los últimos [n] días, de más a menos. */
    fun porJuego(n: Int, hoy: LocalDate): List<Pair<String, Int>> {
        val suma = HashMap<String, Int>()
        for (i in 0 until n) dias[hoy.minusDays(i.toLong()).toString()]?.forEach { (j, m) -> suma.merge(j, m, Int::plus) }
        return suma.entries.sortedByDescending { it.value }.map { it.key to it.value }
    }
}
