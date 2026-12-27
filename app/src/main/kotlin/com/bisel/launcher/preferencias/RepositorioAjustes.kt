package com.bisel.launcher.preferencias

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bisel.launcher.Ajustes
import com.bisel.launcher.Derivado
import com.bisel.launcher.derivadoIgual

/** Donde viven los ajustes entre un arranque y otro. Las pruebas ponen uno lento o que falla. */
interface DiscoAjustes {
    fun leer(): Ajustes

    /** No espera al disco. [conCalma]: solo cambia el aspecto, y al mantener la cruceta llegan muchos seguidos. */
    fun guardar(a: Ajustes, conCalma: Boolean)

    /** Bisel deja de verse: lo que esperase a reunirse se escribe ya. No detiene a quien llama. */
    fun urgir()

    /** Espera a que lo de ahora esté en el disco. Falso si no ha podido ser en [plazo] milisegundos. */
    suspend fun confirmar(plazo: Long): Boolean
}

/**
 * Los ajustes y la única vía para cambiarlos. Lo nuevo se ve al momento y se guarda después, en orden.
 *
 * Lo que solo tiene sentido si un cambio ya está en el disco, como dar por hecho un acuerdo con otra consola, espera antes a
 * [confirmar] y no se hace si devuelve falso.
 */
class RepositorioAjustes(private val disco: DiscoAjustes) {
    var valor by mutableStateOf(disco.leer())
        private set

    private val cerrojo = Any()

    /**
     * Nulo si se queda igual. Leer, cambiar y mandar a guardar van juntos: dos hilos a la vez no se pisan ni llegan al disco en
     * otro orden. [f] parte de lo último y no debe hacer nada más que calcular.
     */
    fun cambiar(f: Ajustes.() -> Ajustes): Cambio? = synchronized(cerrojo) {
        val antes = valor
        val ahora = antes.f()
        if (ahora == antes) return null
        valor = ahora
        disco.guardar(ahora, antes.soloCambiaElAspecto(ahora))
        Cambio(antes, ahora)
    }

    /** Una parte de los ajustes. Quien la lee no se entera de los cambios en las demás. */
    fun <T> mirar(f: Ajustes.() -> T): Derivado<T> = derivadoIgual { valor.f() }

    fun urgir() = disco.urgir()

    suspend fun confirmar(plazo: Long = 5_000): Boolean = disco.confirmar(plazo)
}

/** Lo que ha cambiado de una vez. */
class Cambio(val antes: Ajustes, val ahora: Ajustes) {
    val partes: Set<Parte> by lazy(LazyThreadSafetyMode.NONE) { Parte.entries.filterTo(java.util.EnumSet.noneOf(Parte::class.java)) { it.distinta(antes, ahora) } }

    fun toca(vararg p: Parte): Boolean = p.any { it in partes }

    /** Algo que no es solo cómo se pinta o cómo suena: las listas pueden tener otros elementos, otro orden u otra rejilla. */
    val mueveListas: Boolean get() = partes.any { it.mueveListas }
}
