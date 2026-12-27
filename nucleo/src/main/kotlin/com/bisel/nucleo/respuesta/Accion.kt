package com.bisel.nucleo.respuesta

/**
 * Lo que acaba de pasar, para que la imagen, el sonido y la vibración respondan a lo mismo. [peso]: en una misma pulsación
 * solo responde la que más pesa, así que marcar un favorito no suena además a aceptar.
 */
enum class Accion(val peso: Int) {
    /** Se ha parado después de correr por una lista. Solo se nota en la mano. */
    PARAR(0),
    MOVER(1),
    /** Un valor que cambia sin salir de su renglón. */
    AJUSTAR(2),
    SECCION(3), ACEPTAR(3), VOLVER(3),
    ABRIR_MENU(4), CERRAR_MENU(4), ACTIVAR(4), DESACTIVAR(4), FAVORITO(4),
    TOPE(5), COMPLETADO(5), LANZAR(6), ERROR(7),
    BIENVENIDA(0);

    /** Lo que se repite al recorrer una lista: puede perderse si molesta. Lo demás confirma algo y tiene que llegar. */
    val navega: Boolean get() = this == MOVER || this == AJUSTAR
}

/** Cómo se está avanzando: un toque suelto, varios muy seguidos o el botón mantenido. */
enum class Paso { TOQUE, RAFAGA, MANTENIDA }

/** Una acción con su hora, en milisegundos de un reloj que nunca retrocede. */
data class Suceso(val accion: Accion, val cuando: Long, val paso: Paso = Paso.TOQUE)

/**
 * El único sitio del que salen los sucesos, haya una pantalla o dos. Las pantallas miran el estado y no emiten nada. Se
 * usa desde un solo hilo.
 */
class Emisor(private val reloj: () -> Long, private val alSuceder: (Suceso) -> Unit) {
    private var dentro = 0
    private var mejor: Suceso? = null
    private var ultimo: Suceso? = null

    fun emite(accion: Accion, paso: Paso = Paso.TOQUE, cuando: Long = reloj()) {
        val s = Suceso(accion, cuando, paso)
        if (dentro == 0) return reparte(s)
        if (accion.peso > (mejor?.accion?.peso ?: -1)) mejor = s
    }

    /**
     * Una pulsación. De todo lo que emita [orden] sale una sola respuesta, con la hora a la que se pulsó. No añade espera:
     * se reparte en cuanto la orden termina, y la orden no carga nada.
     */
    fun <T> pulsacion(cuando: Long = reloj(), orden: () -> T): T {
        dentro++
        try { return orden() } finally {
            if (--dentro == 0) { val s = mejor; mejor = null; if (s != null) reparte(s.copy(cuando = cuando)) }
        }
    }

    /** El mismo suceso puede llegar por las dos pantallas: a la misma hora, solo cuenta una vez. */
    private fun reparte(s: Suceso) { if (s != ultimo) { ultimo = s; alSuceder(s) } }
}
