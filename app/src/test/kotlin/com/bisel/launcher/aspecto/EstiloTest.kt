package com.bisel.launcher.aspecto

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.bisel.launcher.Acento
import com.bisel.launcher.Ajustes
import com.bisel.launcher.Animado
import com.bisel.launcher.Esquinas
import com.bisel.launcher.Fondo
import com.bisel.launcher.FondoPropio
import com.bisel.launcher.Lamina
import com.bisel.launcher.Lugar
import com.bisel.launcher.Marca
import com.bisel.launcher.Ritmo
import com.bisel.launcher.Tema
import com.bisel.launcher.Tinte
import com.bisel.launcher.Tipografia
import com.bisel.launcher.Tono
import com.bisel.nucleo.Rgb
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Los cálculos de la 0.3.26, tal cual estaban en la interfaz. */
private object DeLa0326 {
    private fun rgb(c: Color) = c.toArgb() and 0xFFFFFF
    private fun color(rgb: Int) = Color(0xFF000000 or rgb.toLong())

    private fun colores(a: Ajustes): Colores {
        fun con(bg: Long, s1: Long, s2: Long, ln: Long) = (if (a.oscuro) Oled else Claro).copy(bg = Color(bg), s1 = Color(s1), s2 = Color(s2), ln = Color(ln))
        val base = when (a.tono) {
            Tono.PURO -> if (a.oscuro) Oled else Claro
            Tono.GRIS -> if (a.oscuro) con(0xFF161617, 0xFF212123, 0xFF2C2C2F, 0xFF3A3A3D) else con(0xFFEAEAEB, 0xFFF7F7F8, 0xFFDCDCDE, 0xFFCACACD)
            Tono.FRIO -> if (a.oscuro) con(0xFF0B1019, 0xFF141B27, 0xFF1F2938, 0xFF2D3A4D) else con(0xFFEDF2F8, 0xFFFBFDFF, 0xFFDBE4EF, 0xFFC6D2E1)
            Tono.CALIDO -> if (a.oscuro) con(0xFF15100C, 0xFF201A15, 0xFF2D251E, 0xFF3E342B) else con(0xFFF8F1E6, 0xFFFFFCF6, 0xFFECE2D2, 0xFFD9CCB7)
        }
        val fondo = rgb(base.bg)
        // Un color propio puede confundirse con el fondo: se aclara u oscurece lo justo.
        val ac = when (a.acento) { Acento.PROPIO -> Rgb.visible(a.acentoPropio, fondo, 3.0); else -> rgb(Color(if (a.oscuro) a.acento.oscuro else a.acento.claro)) }
        val se = when (a.seleccion) {
            Tinte.TEXTO -> rgb(base.fg)
            Tinte.ACENTO -> ac
            Tinte.PALETA -> rgb(Color(if (a.oscuro) a.seleccionPaleta.oscuro else a.seleccionPaleta.claro))
            Tinte.PROPIO -> Rgb.visible(a.seleccionPropia, fondo)
        }
        return base.copy(ac = color(ac), ao = color(Rgb.encima(ac)), se = color(se), so = if (a.seleccion == Tinte.TEXTO) base.on else color(Rgb.encima(se)))
    }

    fun hayFondo(ajustes: Ajustes, doble: Boolean, arriba: Boolean): Boolean = ajustes.para(arriba || !doble).let { a ->
        a.fondo != Fondo.LISO && (!doble || a.fondo == Fondo.VELADO || a.fondoPequena != null || a.fondoLugar == Lugar.TODAS || (a.fondoLugar == Lugar.ARRIBA) == arriba)
    }

    fun deUnaPantalla(todos: Ajustes, doble: Boolean, arriba: Boolean): Pair<Colores, Boolean> {
        val a = todos.para(arriba || !doble)
        val sobreImagen = a.fondo != Fondo.LISO && a.fondo != Fondo.VELADO && hayFondo(todos, doble, arriba)
        return colores(a).let { if (sobreImagen) it.copy(mu = it.fg.copy(alpha = .86f)) else it } to sobreImagen
    }
}

class EstiloTest {
    private val pantallas = listOf(Superficie(true, false), Superficie(true, true), Superficie(false, true), Superficie(true, false, grande = false))

    private fun igual(a: Ajustes, que: String) = pantallas.forEach { p ->
        val e = Estilo.de(a, p)
        val (c, imagen) = DeLa0326.deUnaPantalla(a, p.doble, p.arriba)
        assertEquals(c, e.colores, "$que, $p")
        assertEquals(imagen, e.fondo.imagen, "$que, $p")
        assertEquals(DeLa0326.hayFondo(a, p.doble, p.arriba), e.fondo.hay, "$que, $p")
        val suyo = a.para(p.arriba || !p.doble)
        if (e.fondo.hay) assertEquals(listOf(suyo.fondo, suyo.lamina, suyo.fondoAnimado, suyo.fondoDesenfoque, suyo.fondoVelo / 100f), e.fondo.run { listOf(clase, lamina, animado, desenfoque, velo) }, "$que, $p")
        assertEquals(suyo.medida(p.grande), e.escala)
        listOf(300, 400, 600, 750, 850).forEach { assertEquals((it + a.trazo.suma).coerceIn(300, 850), e.peso(it)) }
    }

    @Test
    fun losCatorceTemasEnLosCincoFormatosIgualQueAntes() {
        assertEquals(14, Lamina.entries.size); assertEquals(5, Tema.entries.size)
        Lamina.entries.forEach { l -> Tema.entries.forEach { t -> igual(Ajustes(tema = t).poner(l), "${l.nombre}, ${t.nombre}") } }
    }

    @Test
    fun losColoresAManoIgualQueAntes() {
        for (oscuro in listOf(true, false)) for (tono in Tono.entries) for (acento in Acento.entries) for (tinte in Tinte.entries) for (propio in listOf(0x000000, 0xFFFFFF, 0x808080, 0xFF0000))
            igual(Ajustes(oscuro = oscuro, tono = tono, acento = acento, acentoPropio = propio, seleccion = tinte, seleccionPaleta = acento, seleccionPropia = propio), "$oscuro $tono $acento $tinte $propio")
    }

    @Test
    fun losFondosDeCadaPantallaIgualQueAntes() {
        for (f in Fondo.entries) for (lugar in Lugar.entries) for (pequena in listOf(null, FondoPropio(Fondo.ANIMADO, Animado.AURORA, 10, 5), FondoPropio(Fondo.LISO)))
            igual(Ajustes(fondo = f, fondoLugar = lugar, fondoPequena = pequena, fondoArriba = "/a.webp", fondoVelo = 33, fondoDesenfoque = 12), "$f $lugar $pequena")
    }

    @Test
    fun conLoMismoSaleLoMismo() = Lamina.entries.forEach { l -> pantallas.forEach { p -> assertEquals(Estilo.de(Ajustes().poner(l), p), Estilo.de(Ajustes().poner(l), p)) } }

    @Test
    fun cadaPantallaLaSuya() {
        val a = Ajustes(fondo = Fondo.LAMINA, fondoLugar = Lugar.ARRIBA)
        assertTrue(Estilo.de(a, Superficie(true, true)).fondo.imagen)
        assertEquals(Fondo.LISO, Estilo.de(a, Superficie(false, true)).fondo.clase)
        assertEquals("/a.webp", Estilo.de(Ajustes(fondo = Fondo.IMAGEN, fondoArriba = "/a.webp"), Superficie(false, true)).fondo.archivo)
        assertEquals("/b.webp", Estilo.de(Ajustes(fondo = Fondo.IMAGEN, fondoArriba = "/a.webp", fondoAbajo = "/b.webp"), Superficie(false, true)).fondo.archivo)
    }

    /** Tras varios cierres seguidos no se dibuja ningún fondo, que puede ser la causa, pero el resto se conserva. */
    @Test
    fun aSalvoNoHayFondos() = Lamina.entries.forEach { l ->
        val a = Ajustes().poner(l)
        val e = Estilo.de(a, Superficie(true, false, segura = true))
        assertEquals(Fondo.LISO, e.fondo.clase)
        assertEquals(Estilo.de(a, Superficie(true, false)).colores.ac, e.colores.ac)
    }

    /** Quitar un tema devuelve lo que había, aunque se hayan probado varios. El formato y lo demás no los toca. */
    @Test
    fun quitarElTemaDejaLoDeAntes() {
        val mio = Ajustes(tema = Tema.CARTEL, oscuro = false, tono = Tono.CALIDO, acento = Acento.PROPIO, acentoPropio = 0x336699, seleccion = Tinte.PALETA, esquinas = Esquinas.REDONDAS, tipografia = Tipografia.SISTEMA, marca = Marca.LINEA,
            fondo = Fondo.ANIMADO, fondoAnimado = Animado.TRAMA, fondoVelo = 12, fondoDesenfoque = 3, fondoLugar = Lugar.ABAJO, letra = 130, ritmo = Ritmo.LENTO, favoritos = setOf("snes:a"))
        val con = Lamina.entries.fold(mio) { a, l -> a.poner(l).also { assertEquals(l, it.conTema); assertEquals(Tema.CARTEL, it.tema); assertEquals(130, it.letra) } }
        val sin = con.quitarTema()
        assertEquals(mio, sin.copy(lamina = mio.lamina))
        pantallas.forEach { assertEquals(Estilo.de(mio, it).copy(fondo = Telon()), Estilo.de(sin, it).copy(fondo = Telon())) }
        // Lo que se cambia a mano manda sobre el tema puesto.
        val tocado = mio.poner(Lamina.CARRERAS).copy(tipografia = Tipografia.FIJA)
        assertEquals(Tipografia.FIJA, Estilo.de(tocado, Superficie(true, false)).tipografia)
    }

    private fun luz(c: Color): Double = listOf(c.red, c.green, c.blue).map { it.toDouble() }.map { if (it <= .04045) it / 12.92 else Math.pow((it + .055) / 1.055, 2.4) }.let { (r, g, b) -> .2126 * r + .7152 * g + .0722 * b }
    private fun contraste(a: Color, b: Color): Double = (maxOf(luz(a), luz(b)) + .05) / (minOf(luz(a), luz(b)) + .05)

    /** Lo que se lee sobre el color del tema se distingue, y el color del tema, del fondo. */
    @Test
    fun enTodosLosTemasSeLee() = Lamina.entries.forEach { l ->
        val c = Estilo.de(Ajustes().poner(l), Superficie(true, false)).colores
        assertTrue(contraste(c.fg, c.bg) >= 7, "${l.nombre}, texto")
        assertTrue(contraste(c.so, c.se) >= 4.5, "${l.nombre}, elegido: ${contraste(c.so, c.se)}")
        assertTrue(contraste(c.ao, c.ac) >= 4.5, "${l.nombre}, acento: ${contraste(c.ao, c.ac)}")
        assertTrue(contraste(c.ac, c.bg) >= 3, "${l.nombre}, acento sobre el fondo")
    }

    @Test
    fun lasEscalasDeCadaPantallaSonSuyas() {
        val a = Ajustes(interfaz = 140, interfazChica = 60)
        assertEquals(1.4f, Estilo.de(a, Superficie(true, true)).escala); assertEquals(.6f, Estilo.de(a, Superficie(false, true)).escala)
        assertNotEquals(Estilo.de(a, Superficie(true, false)), Estilo.de(a, Superficie(true, false, grande = false)))
    }

    /** En negro liso no se vería; el resplandor y la línea ya señalan por su cuenta. */
    @Test
    fun laSombraSoloDondeSeVe() {
        fun sombra(a: Ajustes) = Estilo.de(a, Superficie(doble = false, arriba = true)).sombra
        val negro = Ajustes(oscuro = true, fondo = Fondo.LISO, marca = Marca.AUTOMATICA)
        assertEquals(false, sombra(negro))
        assertEquals(true, sombra(negro.copy(oscuro = false)))
        assertEquals(true, sombra(negro.copy(fondo = Fondo.VELADO)))
        assertEquals(false, sombra(negro.copy(oscuro = false, marca = Marca.RESPLANDOR)))
        assertEquals(false, sombra(negro.copy(oscuro = false, marca = Marca.LINEA)))
    }

    /** Con el movimiento reducido se sigue fundiendo, pero nada crece ni se desplaza. */
    @Test
    fun movimientoReducido() {
        val e = Estilo.de(Ajustes(reducido = true), Superficie(arriba = true, doble = false))
        assertEquals(listOf<Any>(0, 0, 0, com.bisel.launcher.Transicion.FUNDIDO, com.bisel.launcher.CambioArte.FUNDIDO, Ritmo.NORMAL), listOf(e.aumento, e.recorre, e.abrir, e.transicion, e.cambioArte, e.ritmo))
        assertEquals(com.bisel.launcher.CambioArte.CORTE, Estilo.de(Ajustes(reducido = true, cambioArte = com.bisel.launcher.CambioArte.CORTE), Superficie(arriba = true, doble = false)).cambioArte)
    }
}
