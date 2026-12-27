package com.bisel.launcher

import androidx.compose.runtime.SnapshotMutationPolicy
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.structuralEqualityPolicy
import kotlin.reflect.KProperty

/**
 * Lo mismo que derivedStateOf, sin su carrera: si otro hilo está guardando datos justo al leer, Compose lanza una
 * excepción aunque no pase nada malo (corregido en su versión 1.14). Se vuelve a leer y, si insiste, se calcula sin memoria.
 */
class Derivado<T>(iguales: SnapshotMutationPolicy<T>?, private val cuenta: () -> T) {
    private val valor: State<T> = if (iguales == null) derivedStateOf(cuenta) else derivedStateOf(iguales, cuenta)

    operator fun getValue(quien: Any?, propiedad: KProperty<*>): T {
        repeat(4) { try { return valor.value } catch (_: IllegalStateException) { Thread.yield() } }
        return cuenta()
    }
}

fun <T> derivado(cuenta: () -> T) = Derivado(null, cuenta)

/** Si al volver a calcularlo sale lo mismo, lo que depende de él no se rehace. */
fun <T> derivadoIgual(cuenta: () -> T) = Derivado(structuralEqualityPolicy(), cuenta)
