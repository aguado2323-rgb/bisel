package com.bisel.nucleo

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import kotlin.random.Random

/** Un juego entre los que elegir, con lo poco que hace falta saber de él. */
data class Candidato(
    val id: String, val jugado: Int = 0, /** Marca de tiempo de la última vez. Cero: nunca. */ val ultima: Long = 0,
    /** Minutos que dura la historia, si se sabe. */ val dura: Int? = null, val favorito: Boolean = false, val generos: List<String> = emptyList()
)

enum class Rato(val nombre: String, val minutos: Int) { POCO("Un rato", 25), HORA("Una hora", 60), TARDE("Toda la tarde", 240) }

enum class Ganas(val nombre: String) { LO_QUE_SEA("Lo que sea"), SEGUIR("Seguir algo"), EMPEZAR("Empezar algo"), RETOMAR("Algo olvidado") }

data class Propuesta(val id: String, val motivo: String)

/** Decide a qué jugar cuando no se sabe. Es una lotería en la que cada juego lleva más o menos papeletas. */
object Elegir {
    private const val DIA = 86_400_000L

    /** Géneros en los que una partida cabe en un rato, y los que piden tiempo. En español y en inglés, como los dan las fuentes. */
    private val cortos = listOf("arcade", "puzzle", "puzle", "plataform", "platform", "carrera", "racing", "conducc", "driving", "lucha", "fight", "pelea", "deport", "sport", "dispar", "shoot", "pinball", "música", "music", "ritmo", "rhythm", "party", "cart", "card", "beat", "indie")
    private val largos = listOf("rol", "rpg", "role", "aventura", "adventure", "estrateg", "strateg", "simul", "visual novel")

    private fun dia(momento: Long, zona: ZoneId): LocalDate = Instant.ofEpochMilli(momento).atZone(zona).toLocalDate()

    /** Días del calendario, no ratos de 24 horas: lo de anoche es de ayer aunque hayan pasado diez horas. */
    private fun dias(ultima: Long, ahora: Long, zona: ZoneId) = ChronoUnit.DAYS.between(dia(ultima, zona), dia(ahora, zona)).toInt().coerceAtLeast(0)

    /** Cuándo se jugó, como se dice hablando: "ayer", "el sábado", "en marzo". */
    fun cuando(ultima: Long, ahora: Long, zona: ZoneId = ZoneId.systemDefault()): String {
        val dia = dia(ultima, zona)
        return when (val dias = dias(ultima, ahora, zona)) {
            0 -> "hoy"
            1 -> "ayer"
            in 2..6 -> "el " + dia.dayOfWeek.getDisplayName(TextStyle.FULL, Textos.local)
            in 7..59 -> "hace " + (dias / 7).let { if (it == 1) "1 semana" else "$it semanas" }
            else -> "en " + dia.month.getDisplayName(TextStyle.FULL, Textos.local) + if (dia.year == dia(ahora, zona).year) "" else " de ${dia.year}"
        }
    }

    fun ultimaVez(ultima: Long, ahora: Long, zona: ZoneId = ZoneId.systemDefault()): String = when (val dias = dias(ultima, ahora, zona)) {
        0 -> "hoy"
        1 -> "ayer"
        in 2..13 -> "hace $dias días"
        in 14..59 -> "hace ${dias / 7} semanas"
        in 60..364 -> "hace ${dias / 30} meses"
        in 365..729 -> "hace un año"
        else -> "hace ${dias / 365} años"
    }

    private fun horas(minutos: Int) = if (minutos < 60) "$minutos min" else ((minutos + 30) / 60).let { if (it == 1) "1 hora" else "$it horas" }

    private fun Candidato.esDe(lista: List<String>) = generos.any { g -> lista.any { it in g.lowercase() } }

    private fun vale(c: Candidato, ganas: Ganas, ahora: Long): Boolean = when (ganas) {
        Ganas.LO_QUE_SEA -> true
        Ganas.EMPEZAR -> c.ultima == 0L
        // Lo que ya se ha acabado no hace falta seguirlo.
        Ganas.SEGUIR -> c.ultima > 0 && ahora - c.ultima < 45 * DIA && (c.dura == null || c.jugado < c.dura)
        Ganas.RETOMAR -> c.ultima > 0 && ahora - c.ultima >= 21 * DIA && (c.dura == null || c.jugado < c.dura)
    }

    private fun peso(c: Candidato, rato: Rato, ahora: Long): Double {
        var p = 1.0
        if (c.favorito) p *= 1.7
        val aMedias = c.ultima > 0 && (c.dura == null || c.jugado < c.dura)
        if (aMedias) p *= 1.5
        if (ahora - c.ultima < DIA / 2) p *= .4
        val corto = c.esDe(cortos) || (c.dura ?: 9_999) <= 6 * 60
        val largo = c.esDe(largos) || (c.dura ?: 0) >= 20 * 60
        when (rato) {
            Rato.POCO -> { if (corto) p *= 3.0; if (largo && c.ultima == 0L) p *= .15 else if (largo) p *= .6 }
            Rato.HORA -> if (largo && c.ultima == 0L) p *= .7
            Rato.TARDE -> { if (largo) p *= 2.5; if (corto && !largo) p *= .7 }
        }
        // Lo que cabe entero en el rato que hay es una apuesta segura.
        if (c.dura != null && c.dura - c.jugado in 1..rato.minutos) p *= 2.5
        return p
    }

    private fun motivo(c: Candidato, rato: Rato, ahora: Long): String {
        val falta = c.dura?.minus(c.jugado)
        return when {
            c.ultima > 0 && falta != null && falta in 1..rato.minutos -> "Con ${horas(falta)} más te lo acabas."
            c.ultima > 0 && c.dura != null && c.jugado >= c.dura -> "Ya te lo pasaste. La última vez, ${ultimaVez(c.ultima, ahora)}."
            c.ultima > 0 -> {
                val cuando = ultimaVez(c.ultima, ahora)
                val queda = falta?.takeIf { it > 0 }?.let(::horas)
                // Frases enteras: a trozos no se podrían traducir.
                if (c.jugado > 0 && queda != null) "Lo dejaste $cuando, y llevas ${horas(c.jugado)}. Te queda alrededor de $queda."
                else if (c.jugado > 0) "Lo dejaste $cuando, y llevas ${horas(c.jugado)}."
                else if (queda != null) "Lo dejaste $cuando. Te queda alrededor de $queda."
                else "Lo dejaste $cuando."
            }
            c.dura != null && c.dura <= rato.minutos -> "Sin empezar, y cabe entero en el rato que tienes."
            c.dura != null -> "Sin empezar. Dura alrededor de ${horas(c.dura)}."
            rato == Rato.POCO && c.esDe(cortos) -> "Sin empezar, y es de partidas cortas."
            c.favorito -> "Es uno de tus favoritos y aún no lo has empezado."
            else -> "Está sin empezar."
        }
    }

    /** Uno al azar entre los que encajan. [vistos] son los ya propuestos: no se repiten hasta que se acaban. Nulo si ninguno encaja. */
    fun proponer(todos: List<Candidato>, rato: Rato, ganas: Ganas, ahora: Long, vistos: Set<String> = emptySet(), azar: Random = Random.Default): Propuesta? {
        val valen = todos.filter { vale(it, ganas, ahora) }
        val quedan = valen.filter { it.id !in vistos }.ifEmpty { valen }
        if (quedan.isEmpty()) return null
        val pesos = quedan.map { peso(it, rato, ahora) }
        var bola = azar.nextDouble() * pesos.sum()
        val i = pesos.indexOfFirst { bola -= it; bola < 0 }.let { if (it < 0) quedan.lastIndex else it }
        return Propuesta(quedan[i].id, motivo(quedan[i], rato, ahora))
    }
}
