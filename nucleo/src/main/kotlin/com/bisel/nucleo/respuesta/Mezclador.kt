package com.bisel.nucleo.respuesta

/** Las muestras de Bisel. El archivo de cada una es res/raw/ui_ y su nombre en minúsculas. */
enum class Sonido { MOVER_1, MOVER_2, MOVER_3, RAPIDO, SECCION, ACEPTAR, VOLVER, ABRIR_MENU, CERRAR_MENU, ACTIVAR, DESACTIVAR, FAVORITO, TOPE, ERROR, COMPLETADO, LANZAR, BIENVENIDA }

/** Lo que hay que hacer sonar. [propio]: el sonido importado que sustituye al de Bisel, si lo hay. */
data class Voz(val sonido: Sonido, val propio: String?, val ganancia: Float)

/**
 * Decide qué suena con cada suceso. Lo que se repite al recorrer una lista se espacia y baja; lo que confirma algo suena
 * siempre. Lleva su propia cuenta del tiempo: que algo no suene no impide que vibre.
 */
class Mezclador {
    private var navego: Long? = null
    private var confirmo: Long? = null
    private var variante = 0

    /** [volumen] de 0 a 100. [propios]: los sonidos importados que hay, con sus nombres de Cocoon. */
    fun decide(s: Suceso, volumen: Int, propios: Set<String> = emptySet()): Voz? {
        if (volumen <= 0 || s.accion == Accion.PARAR) return null
        if (s.accion.navega) {
            if (navego?.let { s.cuando - it < ESPACIO } == true || confirmo?.let { s.cuando - it < RESPETO } == true) return null
            navego = s.cuando
        } else confirmo = s.cuando
        val corre = s.accion == Accion.MOVER && s.paso != Paso.TOQUE
        val cual = sonido(s.accion, corre)
        val v = volumen.coerceAtMost(100) / 100f
        val propio = nombre(s.accion)?.takeIf { it in propios }
        // Los importados traen su propio nivel: solo se les aplica el volumen, como siempre.
        val nivel = if (propio != null) 1f else nivel(s.accion)
        return Voz(cual, propio, v * nivel * if (corre) .8f else 1f)
    }

    private fun sonido(a: Accion, corre: Boolean): Sonido = when (a) {
        Accion.PARAR, Accion.MOVER, Accion.AJUSTAR -> if (corre) Sonido.RAPIDO else MOVER[variante].also { variante = (variante + 1) % MOVER.size }
        Accion.SECCION -> Sonido.SECCION
        Accion.ACEPTAR -> Sonido.ACEPTAR
        Accion.VOLVER -> Sonido.VOLVER
        Accion.ABRIR_MENU -> Sonido.ABRIR_MENU
        Accion.CERRAR_MENU -> Sonido.CERRAR_MENU
        Accion.ACTIVAR -> Sonido.ACTIVAR
        Accion.DESACTIVAR -> Sonido.DESACTIVAR
        Accion.FAVORITO -> Sonido.FAVORITO
        Accion.TOPE -> Sonido.TOPE
        Accion.ERROR -> Sonido.ERROR
        Accion.COMPLETADO -> Sonido.COMPLETADO
        Accion.LANZAR -> Sonido.LANZAR
        Accion.BIENVENIDA -> Sonido.BIENVENIDA
    }

    companion object {
        /** Lo mínimo entre dos sonidos de navegación. Más juntos serían un zumbido. */
        const val ESPACIO = 95L
        /** Justo después de confirmar algo, la navegación calla para que se oiga. */
        const val RESPETO = 60L
        private val MOVER = listOf(Sonido.MOVER_1, Sonido.MOVER_2, Sonido.MOVER_3)

        /** Las muestras ya van niveladas entre sí. Con esto, al 50 % moverse y aceptar quedan al nivel de la 0.3.26. */
        fun nivel(a: Accion): Float = when (a) {
            Accion.PARAR, Accion.MOVER, Accion.AJUSTAR -> .6f
            Accion.SECCION, Accion.VOLVER, Accion.TOPE, Accion.ABRIR_MENU, Accion.CERRAR_MENU, Accion.ACTIVAR, Accion.DESACTIVAR -> .8f
            else -> 1f
        }

        /** Con qué nombre lo trae un tema de Cocoon. Lo que antes sonaba a aceptar sigue sonando al suyo. */
        fun nombre(a: Accion): String? = when (a) {
            Accion.MOVER, Accion.AJUSTAR, Accion.SECCION -> "navigate"
            Accion.ACEPTAR, Accion.ABRIR_MENU, Accion.ACTIVAR, Accion.DESACTIVAR, Accion.FAVORITO, Accion.LANZAR -> "select"
            Accion.VOLVER, Accion.CERRAR_MENU -> "back"
            Accion.ERROR -> "error"
            Accion.PARAR, Accion.TOPE, Accion.COMPLETADO, Accion.BIENVENIDA -> null
        }
    }
}
