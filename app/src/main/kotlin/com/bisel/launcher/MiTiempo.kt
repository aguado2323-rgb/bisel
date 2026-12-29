package com.bisel.launcher

import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Diario
import com.bisel.nucleo.Juego
import java.time.LocalDate

/** Cuánto se mira hacia atrás en Mi tiempo. [dias] a cero: todo. */
enum class Periodo(val nombre: String, val dias: Int, /** Con qué se compara. */ val anterior: String) {
    SEMANA("7 días", 7, "los 7 días anteriores"), MES("30 días", 30, "los 30 días anteriores"), ANO("Un año", 365, "el año anterior"), SIEMPRE("Desde siempre", 0, "")
}

/** Lo que cuenta Mi tiempo de un periodo. */
class MiTiempo(
    val periodo: Periodo,
    /** Minutos. Cuenta también lo jugado a lo que ya no está. */ val total: Int,
    /** Lo del periodo de antes, si ya se apuntaba. */ val antes: Int?,
    /** Los que siguen a la vista, de más a menos. */ val juegos: List<Pair<Juego, Int>>,
    /** Por identificador de consola, de más a menos. */ val consolas: List<Pair<String, Int>>,
    /** El de hoy, al final. Vacío si se mira todo. */ val dias: List<Pair<LocalDate, Int>>,
    val racha: Int, val media: Int,
    /** Lo jugado en otras consolas con Bisel. Solo se sabe el total. */ val fuera: Int
) {
    val mejor: Pair<LocalDate, Int>? get() = dias.maxByOrNull { it.second }?.takeIf { it.second > 0 }

    companion object {
        fun de(p: Periodo, diario: Diario, historial: Map<String, Registro>, porId: Map<String, Juego>, ocultos: Set<String>, hoy: LocalDate): MiTiempo {
            val lista = if (p.dias > 0) diario.porJuego(p.dias, hoy) else historial.map { it.key to it.value.total }.filter { it.second > 0 }.sortedByDescending { it.second }
            val juegos = lista.filter { it.first !in ocultos }.mapNotNull { (id, m) -> porId[id]?.let { it to m } }
            return MiTiempo(
                p, lista.sumOf { it.second }, if (p.dias > 0) diario.antes(p.dias, hoy) else null, juegos,
                juegos.groupBy({ it.first.consola }, { it.second }).map { it.key to it.value.sum() }.filter { Consolas.porId(it.first) != null }.sortedByDescending { it.second },
                if (p.dias > 0) diario.ultimos(p.dias, hoy) else emptyList(), diario.racha(hoy), if (p.dias > 0) diario.media(p.dias, hoy) else 0,
                if (p.dias > 0) 0 else historial.values.sumOf { it.total - it.minutos }
            )
        }
    }
}
