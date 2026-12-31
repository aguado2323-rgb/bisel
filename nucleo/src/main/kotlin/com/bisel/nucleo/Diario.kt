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

    /** El primer día del que hay algo apuntado. */
    val empieza: LocalDate? by lazy { dias.filterValues { it.isNotEmpty() }.keys.minOrNull()?.let(LocalDate::parse) }

    /** Minutos de los últimos [n] días. */
    fun suma(n: Int, hoy: LocalDate): Int = (0 until n).sumOf { total(hoy.minusDays(it.toLong())) }

    /** Minutos de los [n] días de antes. Nulo si entonces aún no se apuntaba: comparar con medio periodo engaña. */
    fun antes(n: Int, hoy: LocalDate): Int? = hoy.minusDays(n.toLong()).let { fin -> if (empieza?.isAfter(fin.minusDays(n - 1L)) != false) null else suma(n, fin) }

    /** Días seguidos jugando. El de hoy no la corta mientras no se acabe. */
    fun racha(hoy: LocalDate): Int = generateSequence(if (total(hoy) > 0) hoy else hoy.minusDays(1)) { it.minusDays(1) }.takeWhile { total(it) > 0 }.count()

    /** Lo que sale al día, contando desde que se apunta. */
    fun media(n: Int, hoy: LocalDate): Int = empieza?.let { e -> suma(n, hoy) / minOf(n.toLong(), java.time.temporal.ChronoUnit.DAYS.between(e, hoy) + 1).coerceAtLeast(1).toInt() } ?: 0

    /** Lo jugado a cada juego en los últimos [n] días, de más a menos. */
    fun porJuego(n: Int, hoy: LocalDate): List<Pair<String, Int>> {
        val suma = HashMap<String, Int>()
        for (i in 0 until n) dias[hoy.minusDays(i.toLong()).toString()]?.forEach { (j, m) -> suma.merge(j, m, Int::plus) }
        return suma.entries.sortedByDescending { it.value }.map { it.key to it.value }
    }
}
