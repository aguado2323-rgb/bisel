package com.bisel.nucleo

/**
 * Un cerrojo por recurso, que existe solo mientras alguien lo tiene o lo espera. Se cuenta a quien va a esperar antes de
 * que espere: si no, el que termina podría quitarlo, el siguiente crearía otro y habría dos dentro a la vez.
 */
class Turnos<C : Any>(private val nuevo: () -> C) {
    @PublishedApi internal class Puesto<C>(val cerrojo: C) { var cuantos = 0 }

    private val puestos = HashMap<String, Puesto<C>>()

    /** Cuántos recursos tienen a alguien dentro o esperando. */
    val activos: Int get() = synchronized(puestos) { puestos.size }

    /** [f] recibe el cerrojo de [recurso] y lo cierra a su manera. */
    inline fun <T> con(recurso: String, f: (C) -> T): T {
        val p = tomar(recurso)
        try { return f(p.cerrojo) } finally { dejar(recurso, p) }
    }

    // El de todos se suelta enseguida y nunca se espera a nada con él: no puede haber interbloqueo por su culpa.
    @PublishedApi internal fun tomar(recurso: String): Puesto<C> = synchronized(puestos) { puestos.getOrPut(recurso) { Puesto(nuevo()) }.also { it.cuantos++ } }

    @PublishedApi internal fun dejar(recurso: String, p: Puesto<C>) = synchronized(puestos) { if (--p.cuantos == 0) puestos -= recurso; Unit }
}
