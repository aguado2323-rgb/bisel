package com.bisel.launcher.aspecto

import androidx.compose.runtime.Immutable
import com.bisel.launcher.Ajustes
import com.bisel.launcher.Animado
import com.bisel.launcher.CambioArte
import com.bisel.launcher.Esquinas
import com.bisel.launcher.Fondo
import com.bisel.launcher.Lamina
import com.bisel.launcher.Lugar
import com.bisel.launcher.Marca
import com.bisel.launcher.Ritmo
import com.bisel.launcher.Tema
import com.bisel.launcher.Tipografia
import com.bisel.launcher.Transicion
import com.bisel.launcher.Trazo

/** La pantalla en la que se va a dibujar. Lo que hace falta saber de ella, y nada de lo que se ve dentro. */
data class Superficie(
    /** Es la principal, o la única. */ val arriba: Boolean,
    /** Bisel usa las dos. */ val doble: Boolean,
    /** Se dibuja sobre el lienzo de 960 puntos y no sobre el de 560. */ val grande: Boolean = arriba,
    /** Bisel ha arrancado tras varios cierres: sin fondos, por si son la causa. */ val segura: Boolean = false
)

/** Lo que hay detrás de la interfaz en una pantalla, ya decidido. */
@Immutable
data class Telon(
    /** [Fondo.LISO] también cuando el fondo elegido es solo para la otra pantalla. */ val clase: Fondo = Fondo.LISO,
    val lamina: Lamina = Lamina.CARRERAS, val animado: Animado = Animado.ONDAS,
    /** Tu imagen o tu vídeo. Vacío si no se ha elegido ninguno. */ val archivo: String = "",
    /** Cuánto se tapa con el color del fondo, de 0 a 1. */ val velo: Float = 0f, val desenfoque: Int = 0
) {
    val hay: Boolean get() = clase != Fondo.LISO

    /** El arte del juego elegido, difuminado: lo dibuja cada vista, que es la que sabe cuál es. */
    val velado: Boolean get() = clase == Fondo.VELADO

    /** Una imagen que no depende de lo que se esté viendo. Las letras necesitan ayuda para leerse encima. */
    val imagen: Boolean get() = hay && !velado
}

/**
 * Todo lo que decide cómo se ve una pantalla, resuelto de una vez. Sale solo de los ajustes y de la pantalla, así que con lo
 * mismo sale siempre lo mismo. Las piezas lo leen de aquí y no vuelven a mirar qué tema hay puesto.
 */
@Immutable
data class Estilo(
    /** Cómo se reparte la pantalla. No lo cambia un tema de los que trae Bisel. */ val tema: Tema,
    val oscuro: Boolean, val colores: Colores,
    val tipografia: Tipografia, private val trazo: Trazo, /** Tamaño de la letra, en tanto por ciento. */ val letra: Int, val titulares: Int,
    val esquinas: Esquinas, val marca: Marca, val grosor: Int, val aumento: Int, val atenuar: Int,
    val fondo: Telon, val ritmo: Ritmo, val transicion: Transicion, val cambioArte: CambioArte,
    /** Tamaño de la interfaz en esta pantalla. */ val escala: Float,
    /** Cuánto se despega lo elegido, de 0 a 1. */ val profundidad: Float = .5f, /** Nada se desplaza ni cambia de tamaño. */ val reducido: Boolean = false
) {
    fun peso(pedido: Int): Int = (pedido + trazo.suma).coerceIn(300, 850)

    /** El redondeo de una pieza que por defecto lleva [base]. */
    fun radio(base: Int): Float = when (esquinas) { Esquinas.RECTAS -> 0f; Esquinas.SUAVES -> base.toFloat(); Esquinas.REDONDAS -> base * 1.9f }

    /** Lo elegido en una lista lleva una placa del color del foco, y su letra, la contraria. */
    val rellena: Boolean get() = marca == Marca.AUTOMATICA || marca == Marca.RELLENO

    /** Lo elegido se despega un poco del fondo. Sobre negro liso no se vería, y el resplandor y la línea ya hacen de luz. */
    val sombra: Boolean get() = profundidad > 0f && (rellena || marca == Marca.MARCO) && (!oscuro || fondo.hay)

    /** Lo que tarda en desplazarse una lista. */
    val recorre: Int get() = if (reducido) 0 else ritmo.milis

    /** Lo que tarda el arte en crecer al abrir un juego y en recogerse al volver. */
    val abrir: Int get() = if (reducido) 0 else ritmo.abrir

    companion object {
        /** Primero manda la pantalla, después lo que se haya cambiado a mano y por último el tema, que al ponerse solo escribe esos mismos ajustes. */
        fun de(ajustes: Ajustes, donde: Superficie): Estilo {
            val a = ajustes.para(donde.arriba || !donde.doble)
            val telon = telon(a, donde)
            // Sobre una imagen, el gris de siempre no se leería.
            val c = colores(a).let { if (telon.imagen) it.copy(mu = it.fg.copy(alpha = .86f)) else it }
            return Estilo(a.tema, a.oscuro, c, a.tipografia, a.trazo, a.letra, a.titulares, a.esquinas, a.marca, a.grosor, if (a.reducido) 0 else a.aumento, a.atenuar, telon, a.ritmo,
                if (a.reducido && a.transicion != Transicion.NINGUNA) Transicion.FUNDIDO else a.transicion, if (a.reducido && a.cambioArte != CambioArte.CORTE) CambioArte.FUNDIDO else a.cambioArte,
                a.medida(donde.grande), a.profundidad / 100f, a.reducido)
        }

        private fun telon(a: Ajustes, donde: Superficie): Telon {
            // La pequeña puede tener el suyo; si no, el elegido puede ser para las dos o para una.
            val aqui = !donde.doble || a.fondoPequena != null || a.fondoLugar == Lugar.TODAS || (a.fondoLugar == Lugar.ARRIBA) == donde.arriba
            val clase = if (a.fondo == Fondo.VELADO || aqui && !donde.segura) a.fondo else Fondo.LISO
            return Telon(clase, a.lamina, a.fondoAnimado, if (donde.arriba) a.fondoArriba else a.fondoAbajo.ifEmpty { a.fondoArriba }, a.fondoVelo / 100f, a.fondoDesenfoque)
        }
    }
}
