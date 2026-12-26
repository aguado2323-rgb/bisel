package com.bisel.nucleo

/** Quita el blanco que rodea la foto de una consola, para que no salga dentro de un recuadro. */
object Recorte {
    private const val BLANCO = 244

    private fun claro(p: Int) = p ushr 24 == 255 && minOf(p shr 16 and 255, p shr 8 and 255, p and 255) >= BLANCO

    /** Vacía en [px] el blanco que toca los bordes. Devuelve false, sin tocar nada, si la foto no está sobre blanco. */
    fun quitarBlanco(px: IntArray, ancho: Int, alto: Int): Boolean {
        if (ancho < 8 || alto < 8 || px.size < ancho * alto) return false
        val borde = (0 until ancho).flatMap { listOf(it, (alto - 1) * ancho + it) } + (0 until alto).flatMap { listOf(it * ancho, it * ancho + ancho - 1) }
        if (borde.count { claro(px[it]) } < borde.size * .9f) return false
        val fuera = BooleanArray(ancho * alto)
        val cola = IntArray(ancho * alto)
        var fin = 0
        fun mirar(i: Int) { if (!fuera[i] && claro(px[i])) { fuera[i] = true; cola[fin++] = i } }
        borde.forEach(::mirar)
        var n = 0
        while (n < fin) {
            val i = cola[n++]
            val x = i % ancho
            if (x > 0) mirar(i - 1)
            if (x < ancho - 1) mirar(i + 1)
            if (i >= ancho) mirar(i - ancho)
            if (i < ancho * (alto - 1)) mirar(i + ancho)
        }
        // Si se va casi todo, el blanco se ha colado dentro de una consola que también es blanca.
        if (fin > ancho * alto * .82f) return false
        // El filo mezcla consola y papel: cuanto más claro, más transparente.
        val filo = IntArray(fin * 4).let { sitio ->
            var k = 0
            for (m in 0 until fin) {
                val i = cola[m]; val x = i % ancho
                if (x > 0 && !fuera[i - 1]) sitio[k++] = i - 1
                if (x < ancho - 1 && !fuera[i + 1]) sitio[k++] = i + 1
                if (i >= ancho && !fuera[i - ancho]) sitio[k++] = i - ancho
                if (i < ancho * (alto - 1) && !fuera[i + ancho]) sitio[k++] = i + ancho
            }
            sitio.copyOf(k).distinct()
        }
        for (i in filo) {
            val p = px[i]
            val m = minOf(p shr 16 and 255, p shr 8 and 255, p and 255)
            if (m > 150) px[i] = (p and 0xFFFFFF) or (((255 - m) * 255 / 105).coerceIn(0, 255) shl 24)
        }
        for (m in 0 until fin) px[cola[m]] = 0
        return true
    }
}
