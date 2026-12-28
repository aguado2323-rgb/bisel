package com.bisel.nucleo

import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * El idioma de la interfaz. Bisel está escrita en español y se traduce justo antes de dibujar cada texto, con un
 * diccionario de frases. Las que llevan datos dentro están con huecos: "{0} juegos". Lo que no esté en el diccionario,
 * como el nombre de un juego, sale tal cual.
 */
object Textos {
    private const val TAL_CUAL = '\u2060'

    private class Frase(val patron: Regex, val pista: String, val traduccion: String, val soloDentro: Boolean, /** Cuánto texto fijo lleva: a igual pista, gana la más concreta. */ val fijo: Int)

    @Volatile var ingles = false
        private set
    private var exactas: Map<String, String> = emptyMap()
    private var sinMayusculas: Map<String, String> = emptyMap()
    private var frases: List<Frase> = emptyList()
    private val hechas = ConcurrentHashMap<String, String>()

    /** Nombres de juegos: nunca se traducen, aunque sean también una palabra de Bisel. «Celeste» es un color y un juego. */
    @Volatile var nombres: Set<String> = emptySet()
        set(n) { if (n != field) { field = n; hechas.clear() } }

    val local: Locale get() = if (ingles) Locale.US else Locale("es", "ES")

    fun poner(ingles: Boolean) { this.ingles = ingles; hechas.clear() }

    /** Un texto que no hay que traducir aunque se parezca a una frase de Bisel. */
    fun tal(texto: String) = TAL_CUAL + texto

    /** Cada renglón: la frase, un tabulador y su traducción. Con @ delante, solo vale dentro de otra. */
    fun cargar(renglones: Sequence<String>) {
        val solas = HashMap<String, String>()
        val conHuecos = ArrayList<Frase>()
        fun frase(de: String, a: String, dentro: Boolean) {
            val trozos = de.split(hueco)
            val orden = hueco.findAll(de).map { it.groupValues[1].toInt() }.toList()
            // En el resultado, cada hueco pasa a ser el lugar que ocupa en la frase original.
            val destino = hueco.replace(a) { m -> "{${orden.indexOf(m.groupValues[1].toInt())}}" }
            val numeros = hueco.findAll(de).map { it.groupValues[2] == "#" }.toList()
            val patron = trozos.withIndex().joinToString("") { (i, t) -> Regex.escape(t) + (numeros.getOrNull(i)?.let { if (it) "(\\d[\\d.,]*)" else "(.+?)" } ?: "") }
            conHuecos += Frase(Regex(patron, RegexOption.DOT_MATCHES_ALL), trozos.maxBy { it.length }, destino, dentro, trozos.sumOf { it.length })
        }
        renglones.forEach { r ->
            val p = r.split('\t').takeIf { it.size == 2 } ?: return@forEach
            val (de, a) = p.map { it.replace("\\n", "\n") }
            val dentro = de.startsWith("@")
            val clave = de.removePrefix("@")
            when {
                hueco.containsMatchIn(clave) -> frase(clave, a, dentro)
                // Se le pega algo detrás: "Seguir con " y el nombre del juego.
                clave.endsWith(" ") -> { solas[clave.trim()] = a.trim(); frase("$clave{0}", "$a{0}", false) }
                else -> solas[clave] = a
            }
            // Empieza donde acaba otra frase.
            if (clave.startsWith(". ") || clave.startsWith(" ")) {
                val k = clave.removePrefix(".").trim()
                if (hueco.containsMatchIn(k)) frase(k, a.removePrefix(".").trim(), false) else solas[k] = a.removePrefix(".").trim()
            }
        }
        exactas = solas
        sinMayusculas = solas.entries.associate { it.key.lowercase() to it.value }
        // Primero las más concretas.
        frases = conHuecos.sortedWith(compareByDescending<Frase> { it.pista.length }.thenByDescending { it.fijo })
        hechas.clear()
    }

    /** Con # solo admite números. */
    private val hueco = Regex("""\{(\d+)(#?)\}""")
    private val finDeFrase = Regex("""(?<=[.!?])\s+""")

    /** El texto en el idioma elegido. */
    fun de(texto: String): String {
        if (texto.isNotEmpty() && texto[0] == TAL_CUAL) return texto.drop(1)
        if (!ingles || texto.length < 2 || texto.none { it.isLetter() }) return texto
        hechas[texto]?.let { return it }
        if (hechas.size > 5_000) hechas.clear()
        return (traducir(texto, 0) ?: texto).also { hechas[texto] = it }
    }

    private fun suelta(t: String): String? = exactas[t] ?: sinMayusculas[t.lowercase()]?.let { x -> if (t[0].isLowerCase()) x.replaceFirstChar { it.lowercase() } else x }

    private fun traducir(t: String, hondo: Int): String? {
        if (t.isBlank() || t in nombres) return null
        suelta(t)?.let { return it }
        val limpio = t.trim()
        if (limpio.length != t.length) return traducir(limpio, hondo)?.let { t.replace(limpio, it) }
        if (hondo > 2 || t.length > 900) return null
        for (f in frases) {
            // Una pista corta aparece en cualquier texto largo: ahí solo cuentan las frases reconocibles.
            if (f.soloDentro && hondo == 0 || f.pista !in t || t.length > 60 && f.pista.length < 7) continue
            val m = f.patron.matchEntire(t) ?: continue
            return hueco.replace(f.traduccion) { h -> m.groupValues[h.groupValues[1].toInt() + 1].let { traducir(it, hondo + 1) ?: it } }
        }
        // Varias cosas juntas: se intenta por renglones, por frases y por elementos de una lista.
        return partes(t, "\n", hondo) ?: partes(t, "  ·  ", hondo) ?: porFrases(t, hondo) ?: partes(t, ", ", hondo, true)
    }

    private fun partes(t: String, por: String, hondo: Int, lista: Boolean = false): String? {
        if (por !in t) return null
        val p = t.split(por)
        // Una lista son elementos cortos; una frase con comas no se trocea.
        if (lista && p.any { it.length > 34 }) return null
        val q = p.map { traducir(it, hondo + 1) }
        return if (q.all { it == null }) null else p.indices.joinToString(por) { q[it] ?: p[it] }
    }

    private fun porFrases(t: String, hondo: Int): String? {
        val p = t.split(finDeFrase)
        if (p.size < 2) return null
        val q = p.map { x -> traducir(x, hondo + 1) ?: x.removeSuffix(".").takeIf { it != x }?.let { traducir(it, hondo + 1) }?.plus(".") }
        return if (q.all { it == null }) null else p.indices.joinToString(" ") { q[it] ?: p[it] }
    }
}
