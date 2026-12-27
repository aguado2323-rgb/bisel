package com.bisel.nucleo.respuesta

import kotlin.math.pow
import kotlin.random.Random

/** Las muestras de Bisel. El archivo de cada una es res/raw/ui_ y su nombre en minúsculas. */
enum class Sonido { MOVER_1, MOVER_2, MOVER_3, RAPIDO, SECCION, ACEPTAR, VOLVER, ABRIR_MENU, CERRAR_MENU, ACTIVAR, DESACTIVAR, FAVORITO, TOPE, ERROR, COMPLETADO, LANZAR, BIENVENIDA }

/** Lo que hay que hacer sonar. [propio]: el sonido importado que sustituye al de Bisel, si lo hay. */
data class Voz(val sonido: Sonido, val propio: String?, val ganancia: Float)

/**
 * Decide qué suena con cada suceso. Lo que se repite al recorrer una lista se espacia y baja poco a poco; lo que confirma
 * algo suena siempre. Lleva su propia cuenta del tiempo: que algo no suene no impide que vibre ni que se mueva.
 */
class Mezclador(private val azar: Random = Random.Default) {
    private var navego: Long? = null
    private var confirmo: Long? = null
    private var fallo: Long? = null
    private var paso: Long? = null
    private var seguidos = 0
    private var variante = -1

    /** Cuántos decibelios se ha bajado ya la navegación. */
    var bajada = 0f
        private set

    /** [volumen] de 0 a 100. [propios]: los sonidos importados que hay, con sus nombres de Cocoon. */
    fun decide(s: Suceso, volumen: Int, propios: Set<String> = emptySet()): Voz? {
        if (s.accion == Accion.PARAR) return null
        val mantiene = s.paso == Paso.MANTENIDA
        // Los pasos se cuentan aunque no suenen: lo que cansa es lo que se recorre.
        if (s.accion.navega) cuenta(s.cuando)
        if (volumen <= 0) return null
        if (s.accion.navega) {
            val espacio = ESPACIO + if (mantiene) (MAS_ESPACIO * bajada / MAXIMA).toLong() else 0
            if (navego?.let { s.cuando - it < espacio } == true || confirmo?.let { s.cuando - it < RESPETO } == true) return null
            navego = s.cuando
        } else {
            if (s.accion == Accion.ERROR) { if (fallo?.let { s.cuando - it < ENTRE_FALLOS } == true) return null; fallo = s.cuando }
            confirmo = s.cuando
        }
        val cual = sonido(s.accion, s.accion == Accion.MOVER && mantiene)
        val propio = nombre(s.accion)?.takeIf { it in propios }
        // Los importados traen su propio nivel: solo se les aplica el volumen, como siempre.
        val nivel = if (propio != null) 1f else nivel(s.accion)
        val db = if (s.accion.navega) azar.nextFloat() * 2 * VARIA - VARIA - bajada else 0f
        return Voz(cual, propio, (volumen.coerceAtMost(100) / 100f * nivel * 10f.pow(db / 20)).coerceAtMost(1f))
    }

    private fun cuenta(ahora: Long) {
        val hueco = paso?.let { ahora - it }
        paso = ahora
        seguidos = if (hueco != null && hueco <= SEGUIDO) seguidos + 1 else 1
        if (hueco != null) bajada = (bajada - (hueco - DESCANSO).coerceAtLeast(0) * RECUPERA).coerceAtLeast(0f)
        val meta = atenuacion(seguidos)
        // Al empezar otra vez no se vuelve de golpe al nivel normal: solo lo devuelve el tiempo parado.
        if (bajada < meta) bajada = (bajada + ESCALON).coerceAtMost(meta)
    }

    private fun sonido(a: Accion, corre: Boolean): Sonido = when (a) {
        Accion.PARAR, Accion.MOVER, Accion.AJUSTAR -> if (corre) Sonido.RAPIDO else otraVariante()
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

    /** Una cualquiera menos la que acaba de sonar. */
    private fun otraVariante(): Sonido {
        variante = if (variante < 0) azar.nextInt(MOVER.size) else (variante + 1 + azar.nextInt(MOVER.size - 1)) % MOVER.size
        return MOVER[variante]
    }

    companion object {
        /** Lo mínimo entre dos sonidos de navegación. Más juntos serían un zumbido. */
        const val ESPACIO = 95L
        /** Justo después de confirmar algo, la navegación calla para que se oiga. */
        const val RESPETO = 60L
        /** Lo que se añade a [ESPACIO], como mucho, con el botón mantenido. */
        const val MAS_ESPACIO = 45L
        const val ENTRE_FALLOS = 250L
        private const val SEGUIDO = 400L
        /** Decibelios que se baja de una vez, y lo que se recupera por milisegundo pasado el [DESCANSO]. */
        private const val ESCALON = .5f
        private const val RECUPERA = .006f
        private const val DESCANSO = 150L
        private const val MAXIMA = 4.5f
        /** Cada paso suena un poco distinto, en decibelios arriba o abajo. */
        const val VARIA = .6f

        /** Lo que debe bajar la navegación tras [seguidos] pasos. */
        fun atenuacion(seguidos: Int): Float = when { seguidos <= 3 -> 0f; seguidos <= 7 -> 1.5f; seguidos <= 15 -> 3f; else -> MAXIMA }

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
