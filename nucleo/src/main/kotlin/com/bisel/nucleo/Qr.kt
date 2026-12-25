package com.bisel.nucleo

/** Código QR para textos cortos, como la dirección de una página: hasta 84 letras. Nivel de corrección M. */
object Qr {
    /** Datos por bloque, corrección por bloque y número de bloques de las versiones 1 a 5. */
    private val tablas = listOf(Triple(16, 10, 1), Triple(28, 16, 1), Triple(44, 26, 1), Triple(32, 18, 2), Triple(43, 24, 2))

    private val exp = IntArray(512)
    private val log = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) { exp[i] = x; log[x] = i; x = x shl 1; if (x and 0x100 != 0) x = x xor 0x11D }
        for (i in 255 until 512) exp[i] = exp[i - 255]
    }

    private fun por(a: Int, b: Int) = if (a == 0 || b == 0) 0 else exp[log[a] + log[b]]

    /** Resto de Reed-Solomon. */
    private fun correccion(datos: IntArray, n: Int): IntArray {
        var g = intArrayOf(1)
        for (i in 0 until n) {
            val s = IntArray(g.size + 1)
            for (j in g.indices) { s[j] = s[j] xor g[j]; s[j + 1] = s[j + 1] xor por(g[j], exp[i]) }
            g = s
        }
        val r = IntArray(n)
        for (d in datos) {
            val f = d xor r[0]
            System.arraycopy(r, 1, r, 0, n - 1)
            r[n - 1] = 0
            for (j in 0 until n) r[j] = r[j] xor por(g[j + 1], f)
        }
        return r
    }

    /** Cuadrícula de módulos: verdadero es negro. Sin el margen blanco, que tiene que ser de cuatro módulos. */
    fun crear(texto: String): Array<BooleanArray> {
        val bytes = texto.toByteArray()
        val version = tablas.indexOfFirst { (d, _, b) -> d * b - 2 >= bytes.size } + 1
        require(version > 0) { "Texto demasiado largo para el código" }
        val (porBloque, extra, bloques) = tablas[version - 1]
        val total = porBloque * bloques

        val bits = ArrayList<Boolean>()
        fun meter(v: Int, n: Int) { for (i in n - 1 downTo 0) bits += v shr i and 1 == 1 }
        meter(4, 4); meter(bytes.size, 8); bytes.forEach { meter(it.toInt() and 255, 8) }
        repeat(minOf(4, total * 8 - bits.size)) { bits += false }
        while (bits.size % 8 != 0) bits += false
        val datos = IntArray(total)
        for (i in 0 until bits.size / 8) for (k in 0 until 8) if (bits[i * 8 + k]) datos[i] = datos[i] or (128 shr k)
        for ((k, i) in (bits.size / 8 until total).withIndex()) datos[i] = if (k % 2 == 0) 0xEC else 0x11
        val trozos = (0 until bloques).map { datos.copyOfRange(it * porBloque, (it + 1) * porBloque) }
        val correcciones = trozos.map { correccion(it, extra) }
        val cadena = (0 until porBloque).flatMap { i -> trozos.map { it[i] } } + (0 until extra).flatMap { i -> correcciones.map { it[i] } }

        val n = 17 + 4 * version
        val fijo = Array(n) { BooleanArray(n) }
        val m = Array(n) { BooleanArray(n) }
        fun poner(f: Int, c: Int, v: Boolean) { if (f in 0 until n && c in 0 until n) { m[f][c] = v; fijo[f][c] = true } }
        listOf(0 to 0, 0 to n - 7, n - 7 to 0).forEach { (f, c) ->
            for (i in -1..7) for (j in -1..7) poner(f + i, c + j, i in 0..6 && j in 0..6 && (i == 0 || i == 6 || j == 0 || j == 6 || (i in 2..4 && j in 2..4)))
        }
        for (i in 8 until n - 8) { poner(6, i, i % 2 == 0); poner(i, 6, i % 2 == 0) }
        if (version > 1) { val p = n - 7; for (i in -2..2) for (j in -2..2) poner(p + i, p + j, maxOf(kotlin.math.abs(i), kotlin.math.abs(j)) != 1) }
        poner(n - 8, 8, true)
        for (i in 0..8) { if (!fijo[8][i]) poner(8, i, false); if (!fijo[i][8]) poner(i, 8, false) }
        for (i in 0..7) { if (!fijo[8][n - 1 - i]) poner(8, n - 1 - i, false); if (!fijo[n - 1 - i][8]) poner(n - 1 - i, 8, false) }

        var k = 0
        var sube = true
        var c = n - 1
        while (c > 0) {
            if (c == 6) c--
            for (t in 0 until n) {
                val f = if (sube) n - 1 - t else t
                for (x in c downTo c - 1) if (!fijo[f][x]) { m[f][x] = k / 8 < cadena.size && cadena[k / 8] shr (7 - k % 8) and 1 == 1; k++ }
            }
            sube = !sube
            c -= 2
        }

        return (0..7).map { mascara ->
            val r = Array(n) { m[it].copyOf() }
            for (f in 0 until n) for (x in 0 until n) if (!fijo[f][x] && tapa(mascara, f, x)) r[f][x] = !r[f][x]
            formato(r, mascara, n)
            r
        }.minBy(::castigo)
    }

    private fun tapa(m: Int, f: Int, c: Int) = when (m) {
        0 -> (f + c) % 2 == 0
        1 -> f % 2 == 0
        2 -> c % 3 == 0
        3 -> (f + c) % 3 == 0
        4 -> (f / 2 + c / 3) % 2 == 0
        5 -> f * c % 2 + f * c % 3 == 0
        6 -> (f * c % 2 + f * c % 3) % 2 == 0
        else -> ((f + c) % 2 + f * c % 3) % 2 == 0
    }

    private fun formato(m: Array<BooleanArray>, mascara: Int, n: Int) {
        // Nivel M es 00, así que solo cuenta la máscara.
        var r = mascara shl 10
        for (i in 14 downTo 10) if (r shr i and 1 == 1) r = r xor (0x537 shl (i - 10))
        val b = (mascara shl 10 or r) xor 0x5412
        fun bit(i: Int) = b shr i and 1 == 1
        for (i in 0..5) m[i][8] = bit(i)
        m[7][8] = bit(6); m[8][8] = bit(7); m[8][7] = bit(8)
        for (i in 9..14) m[8][14 - i] = bit(i)
        for (i in 0..7) m[8][n - 1 - i] = bit(i)
        for (i in 8..14) m[n - 15 + i][8] = bit(i)
    }

    /** Cuanto más bajo, más fácil de leer. */
    private fun castigo(m: Array<BooleanArray>): Int {
        val n = m.size
        var p = 0
        fun linea(v: (Int) -> Boolean) {
            var racha = 1
            for (i in 1..n) if (i < n && v(i) == v(i - 1)) racha++ else { if (racha >= 5) p += racha - 2; racha = 1 }
        }
        for (i in 0 until n) { linea { m[i][it] }; linea { m[it][i] } }
        for (f in 0 until n - 1) for (c in 0 until n - 1) if (m[f][c] == m[f][c + 1] && m[f][c] == m[f + 1][c] && m[f][c] == m[f + 1][c + 1]) p += 3
        val negros = m.sumOf { f -> f.count { it } } * 100 / (n * n)
        return p + kotlin.math.abs(negros - 50) / 5 * 10
    }
}
