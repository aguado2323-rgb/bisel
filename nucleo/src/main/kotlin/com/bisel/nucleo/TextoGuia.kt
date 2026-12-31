package com.bisel.nucleo

/** Lo que hace falta para leer una guía de texto a gusto: por páginas, con la letra grande y sin descolocar los dibujos hechos con letras. */
object TextoGuia {
    /** Un trozo de la guía. [fijo]: es un mapa, una tabla o un índice y sus columnas tienen que cuadrar. */
    data class Bloque(val texto: String, val fijo: Boolean)

    private const val COLUMNAS = 80
    private const val RENGLONES = 90
    private val huecos = Regex("""\S {3,}\S""")
    private val punto = Regex("""^\s*([-*•o+>]|\d{1,3}[.)]|[a-zA-Z][.)])\s+\S""")

    /** Páginas de unos 90 renglones. Se corta en una línea en blanco, si hay una cerca. */
    fun paginas(texto: String): List<String> {
        val lineas = texto.replace("\r\n", "\n").replace('\r', '\n').replace("\t", "    ").replace('\u00a0', ' ').split('\n').map { it.trimEnd() }
        val hojas = ArrayList<String>()
        var hoja = ArrayList<String>()
        var ocupa = 0
        fun cerrar() { if (hoja.any { it.isNotBlank() }) hojas += hoja.joinToString("\n").trim('\n'); hoja = ArrayList(); ocupa = 0 }
        for (l in lineas) {
            hoja += l
            // Las guías hechas para la web traen el párrafo entero en un renglón.
            ocupa += 1 + l.length / COLUMNAS
            if (ocupa >= RENGLONES && l.isBlank() || ocupa >= RENGLONES + 30) cerrar()
        }
        cerrar()
        return hojas.ifEmpty { listOf("") }
    }

    /** Une los renglones de cada párrafo, para que se ajusten al ancho que haya. Lo dibujado con letras se queda como está. */
    fun bloques(pagina: String): List<Bloque> {
        val salida = ArrayList<Bloque>()
        var grupo = ArrayList<String>()
        fun cerrar() {
            if (grupo.isEmpty()) return
            val g = grupo
            grupo = ArrayList()
            if (dibujo(g)) {
                // Un mapa con renglones en blanco en medio sigue siendo un solo mapa: así todo lleva la misma letra.
                val antes = salida.lastOrNull()
                if (antes?.fijo == true) salida[salida.lastIndex] = Bloque(antes.texto + "\n\n" + g.joinToString("\n"), true) else salida += Bloque(g.joinToString("\n"), true)
            } else salida += Bloque(unir(g), false)
        }
        for (l in pagina.split('\n')) if (l.isBlank()) cerrar() else grupo += l
        cerrar()
        return salida
    }

    private fun dibujo(g: List<String>): Boolean {
        val llenas = g.map { it.trim() }
        val signos = llenas.sumOf { l -> l.count { !it.isLetterOrDigit() && it != ' ' } }
        val todo = llenas.sumOf { it.length }.coerceAtLeast(1)
        return signos > todo * .3 || llenas.any { huecos.containsMatchIn(it) } || llenas.count { '|' in it } > llenas.size / 2
    }

    private fun unir(g: List<String>): String {
        val largo = g.maxOf { it.length }
        val s = StringBuilder(g.first().trim())
        for (i in 1 until g.size) {
            val antes = g[i - 1]
            val esta = g[i].trim()
            // Un renglón que se quedó corto teniendo sitio para la palabra siguiente acabó ahí a propósito.
            val cabia = antes.length + 1 + esta.substringBefore(' ').length <= largo - 6
            s.append(if (cabia || largo < 40 || punto.containsMatchIn(g[i])) '\n' else ' ').append(esta)
        }
        return s.toString()
    }

    /** Con qué nombre se guarda: el de la página, sin el del sitio ni lo que no vale en un archivo. */
    fun nombre(titulo: String, direccion: String, juego: String = ""): String {
        fun liso(t: String) = t.lowercase().filter { it.isLetterOrDigit() }
        // La guía ya está en la página del juego: repetir su nombre no deja ver el de la guía.
        val trozos = titulo.replace(Regex("""\s*[-|–]\s*GameFAQs.*$""", RegexOption.IGNORE_CASE), "").split(" - ")
        val sobra = trozos.size > 1 && juego.isNotEmpty() && liso(trozos[0]).let { a -> liso(juego).let { b -> a.isNotEmpty() && b.isNotEmpty() && (a in b || b in a) } }
        val n = (if (sobra) trozos.drop(1) else trozos).joinToString(" - ").replace(Regex("""[\\/:*?"<>|\u0000-\u001f]+"""), " ").replace(Regex("""\s+"""), " ").trim().trimStart('.').take(90).trim()
        val hoja = Regex("""[?&]page=(\d{1,3})(?=&|#|$)""").find(direccion)?.groupValues?.get(1)?.toInt() ?: 1
        // Las guías hechas para la web tienen una página por capítulo, todas con el mismo título: sin el suyo, uno pisaría a otro.
        val capitulo = Regex("""/faqs/\d+/([^/?#]+)""").find(direccion)?.groupValues?.get(1)?.replace(Regex("[^\\p{L}\\p{N}]+"), " ")?.trim()?.take(50)?.trim()?.takeIf { it.isNotEmpty() && liso(it) !in liso(n) }
        return n.ifEmpty { "Guía" } + (if (capitulo != null) ", $capitulo" else "") + if (hoja > 1) " ($hoja)" else ""
    }
}
