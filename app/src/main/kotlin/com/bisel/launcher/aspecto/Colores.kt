package com.bisel.launcher.aspecto

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.bisel.launcher.Acento
import com.bisel.launcher.Ajustes
import com.bisel.launcher.Tinte
import com.bisel.launcher.Tono
import com.bisel.nucleo.Rgb

/**
 * Fondo, dos superficies, texto, texto apagado, línea, acento y texto sobre el color del texto. [ao] es lo
 * que se lee sobre el acento; [se] y [so], la selección y lo que se lee encima. [gr] es lo que va mal: errores, borrar
 * y batería baja. Nunca es el acento, que el usuario puede poner verde.
 */
data class Colores(
    val bg: Color, val s1: Color, val s2: Color, val fg: Color, val mu: Color, val ln: Color, val ac: Color, val on: Color,
    val ao: Color = on, val se: Color = fg, val so: Color = on, val gr: Color = Color(0xFFFF6B60),
    /** Encendido, conectado. */ val vivo: Color = Color(0xFF4CCB78), /** En reposo, pendiente. */ val espera: Color = Color(0xFFE8AE45)
)

val Oled = Colores(Color.Black, Color(0xFF121214), Color(0xFF1E1E21), Color(0xFFF5F5F2), Color(0xFFA5A5A1), Color(0xFF2B2B2E), Color(0xFFFF7033), Color.Black)
val Claro = Colores(Color(0xFFF7F7F5), Color.White, Color(0xFFE8E8E4), Color(0xFF131314), Color(0xFF5C5C58), Color(0xFFD8D8D3), Color(0xFFB53C06), Color.White, gr = Color(0xFFB3261E), vivo = Color(0xFF176B30), espera = Color(0xFF7A5200))

private fun rgb(c: Color) = c.toArgb() and 0xFFFFFF
private fun color(rgb: Int) = Color(0xFF000000 or rgb.toLong())

internal fun colores(a: Ajustes): Colores {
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
