package com.bisel.nucleo.respuesta

import kotlin.math.pow
import kotlin.math.roundToInt

/** Los golpes que trae Android hechos para cada motor. */
enum class Efecto { TIC, CLIC, DOBLE, PESADO }

/** Los golpes sueltos que se pueden graduar y juntar. */
enum class Primitiva { ROCE, TIC, CLIC }

/** Lo que sabe hacer el motor de esta consola. Lo que Android no asegura se cuenta como que no. */
data class Capacidades(val motor: Boolean, val amplitud: Boolean = false, val efectos: Set<Efecto> = emptySet(), val primitivas: Set<Primitiva> = emptySet())

/** Lo que hay que pedirle al motor. */
sealed interface Vibracion {
    data class DeSerie(val efecto: Efecto) : Vibracion
    /** [veces] golpes con la misma [fuerza], de 0 a 1, separados por [pausa] ms. */
    data class Compuesta(val primitiva: Primitiva, val fuerza: Float, val veces: Int, val pausa: Int) : Vibracion
    /** Milisegundos parado y en marcha, por turnos y empezando por parado. [amplitud] de 1 a 255, o nula si no se puede elegir. */
    data class Onda(val tiempos: List<Long>, val amplitud: Int?) : Vibracion
}

/**
 * Decide qué vibra con cada suceso, según lo que sepa hacer el motor. Lleva su propia cuenta del tiempo, aparte de la del
 * sonido.
 */
class Pulsador(private val puede: Capacidades) {
    /** [parte]: de 0 a 1, lo que se debe notar. [menor]: si el motor no lo hace bien, mejor nada que un zumbido. */
    private class Golpe(val parte: Float, val ms: Int, val primitiva: Primitiva, val efecto: Efecto, val veces: Int = 1, val menor: Boolean = false)

    private var ultima: Long? = null

    /** [intensidad] de 0 a 100. [alNavegar]: también al moverse, al cambiar de sección y en los topes. */
    fun decide(s: Suceso, vibracion: Boolean, intensidad: Int = 100, alNavegar: Boolean = true): Vibracion? {
        if (!vibracion || !puede.motor || intensidad <= 0) return null
        val g = GOLPES[s.accion] ?: return null
        if (!alNavegar && s.accion in NAVEGACION) return null
        val hace = ultima?.let { s.cuando - it }
        if (s.accion.navega) {
            if (s.paso == Paso.MANTENIDA) return null
            if (s.paso == Paso.RAFAGA && hace != null && hace < ESPACIO) return null
        }
        // Parar justo después de otro golpe, como el de un tope, se notaría doble.
        if (s.accion == Accion.PARAR && hace != null && hace < SILENCIO) return null
        val parte = g.parte * intensidad.coerceAtMost(100) / 100f * if (s.paso == Paso.RAFAGA && s.accion.navega) .6f else 1f
        return forma(g, parte, intensidad >= 100 && s.paso != Paso.RAFAGA)?.also { ultima = s.cuando }
    }

    private fun forma(g: Golpe, parte: Float, entera: Boolean): Vibracion? = when {
        g.primitiva in puede.primitivas -> Vibracion.Compuesta(g.primitiva, fuerza(parte), g.veces, PAUSA)
        // Los de serie no se pueden graduar. Si se ha pedido menos fuerza y el motor admite amplitud, mejor la onda.
        deSerie(g) in puede.efectos && (entera || !puede.amplitud) -> Vibracion.DeSerie(deSerie(g))
        puede.amplitud -> onda(g, g.ms, (fuerza(parte) * 255).roundToInt().coerceIn(1, 255))
        g.menor -> null
        // Un motor que solo se enciende y se apaga no llega a moverse con menos tiempo.
        else -> onda(g, maxOf(g.ms, ARRANQUE), null)
    }

    private fun deSerie(g: Golpe) = if (g.veces > 1) Efecto.DOBLE else g.efecto

    private fun onda(g: Golpe, ms: Int, amplitud: Int?) =
        Vibracion.Onda(List(g.veces * 2) { i -> (if (i % 2 == 1) ms else if (i == 0) 0 else PAUSA).toLong() }, amplitud)

    companion object {
        /** Lo mínimo entre dos golpes corriendo a toques. */
        const val ESPACIO = 160L
        const val SILENCIO = 120L
        private const val PAUSA = 70
        private const val ARRANQUE = 20

        /** De lo que se debe notar a lo que se pide al motor: con poca fuerza, los motores rinden menos de lo que se les pide. Sin calibrar en ninguna consola. */
        fun fuerza(parte: Float): Float = parte.coerceIn(0f, 1f).pow(.7f)

        private val NAVEGACION = setOf(Accion.MOVER, Accion.PARAR, Accion.AJUSTAR, Accion.SECCION, Accion.TOPE)

        /** Lo que no está aquí no vibra: lo que pasa solo, como acabar una descarga, no da golpes en la mano. */
        private val GOLPES = mapOf(
            Accion.MOVER to Golpe(.12f, 8, Primitiva.ROCE, Efecto.TIC, menor = true),
            Accion.PARAR to Golpe(.15f, 10, Primitiva.TIC, Efecto.TIC, menor = true),
            Accion.AJUSTAR to Golpe(.15f, 10, Primitiva.TIC, Efecto.TIC, menor = true),
            Accion.SECCION to Golpe(.25f, 16, Primitiva.TIC, Efecto.TIC),
            Accion.ACEPTAR to Golpe(.30f, 18, Primitiva.CLIC, Efecto.CLIC),
            Accion.VOLVER to Golpe(.15f, 10, Primitiva.TIC, Efecto.CLIC),
            Accion.ABRIR_MENU to Golpe(.30f, 18, Primitiva.CLIC, Efecto.CLIC),
            Accion.CERRAR_MENU to Golpe(.15f, 10, Primitiva.TIC, Efecto.CLIC),
            Accion.ACTIVAR to Golpe(.22f, 12, Primitiva.CLIC, Efecto.CLIC),
            Accion.DESACTIVAR to Golpe(.15f, 10, Primitiva.TIC, Efecto.TIC),
            Accion.FAVORITO to Golpe(.25f, 12, Primitiva.CLIC, Efecto.CLIC, veces = 2),
            Accion.TOPE to Golpe(.20f, 14, Primitiva.CLIC, Efecto.CLIC),
            Accion.ERROR to Golpe(.40f, 18, Primitiva.CLIC, Efecto.CLIC, veces = 2),
            Accion.LANZAR to Golpe(.45f, 25, Primitiva.CLIC, Efecto.PESADO)
        )
    }
}
