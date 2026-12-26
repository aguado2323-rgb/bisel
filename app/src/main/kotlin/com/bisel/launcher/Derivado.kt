package com.bisel.launcher

import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import kotlin.reflect.KProperty

/**
 * Lo mismo que derivedStateOf, sin su carrera: si otro hilo está guardando datos justo al leer, Compose lanza una
 * excepción aunque no pase nada malo (corregido en su versión 1.14). Se vuelve a leer y, si insiste, se calcula sin memoria.
 */
class Derivado<T>(private val cuenta: () -> T) {
    private val valor: State<T> = derivedStateOf(cuenta)

    operator fun getValue(quien: Any?, propiedad: KProperty<*>): T {
        repeat(4) { try { return valor.value } catch (_: IllegalStateException) { Thread.yield() } }
        return cuenta()
    }
}

fun <T> derivado(cuenta: () -> T) = Derivado(cuenta)
