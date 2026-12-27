package com.bisel.nucleo

/**
 * Un botón que hace una cosa al soltarlo y otra si se mantiene. Lo que se mantiene es lo que había al apretar: si
 * mientras tanto cambia el [objetivo], ya no se hace ni lo uno ni lo otro, y soltar no abre nada.
 */
class Mantenida<T : Any>(
    /** Pide que pase algo dentro de un rato y devuelve cómo anularlo. */
    private val programar: (espera: Long, que: () -> Unit) -> () -> Unit,
    /** Sobre qué se actuaría ahora mismo, contando la vista y la zona. Nulo si no se puede. */
    private val objetivo: () -> T?,
    private val larga: () -> Unit, private val corta: () -> Unit
) {
    private var de: T? = null
    private var anular: (() -> Unit)? = null

    /** Está apretado y todavía no ha hecho nada. */
    val pendiente: Boolean get() = anular != null

    fun aprieta() { olvida(); de = objetivo() ?: return; anular = programar(ESPERA, ::cumple) }

    /** Se cumple el tiempo, o Android avisa antes de que se está manteniendo. Solo cuenta la primera vez. */
    fun cumple() {
        val mio = de.takeIf { pendiente } ?: return
        olvida()
        if (objetivo() == mio) larga()
    }

    fun suelta(cancelada: Boolean = false) {
        val mio = de.takeIf { pendiente } ?: return
        olvida()
        if (!cancelada && objetivo() == mio) corta()
    }

    /** Se ha hecho otra cosa sin soltar, o ya no se sabe cómo acaba. */
    fun olvida() { anular?.invoke(); anular = null; de = null }

    companion object { const val ESPERA = 550L }
}
