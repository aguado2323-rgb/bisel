package com.bisel.launcher.preferencias

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Lleva a disco lo último que se le da, fuera del hilo que dibuja. Cada [T] es una copia entera e inmutable, así que
 * la última ya lleva dentro todas las de antes: saltarse una intermedia no pierde nada. Escribe uno solo y en orden,
 * de modo que algo viejo nunca acaba encima de algo nuevo. Si falla, lo pendiente se queda y se vuelve a intentar.
 */
class Escritor<T : Any>(
    ambito: CoroutineScope, hilo: CoroutineDispatcher,
    /** Se llama al fallar, una vez por cada racha. Llega desde [hilo]. */
    private val alFallar: () -> Unit = {},
    /** Dice si ha quedado guardado. */
    private val escribir: (T) -> Boolean
) {
    private class Pedido<T>(val numero: Long, val valor: T?, /** Hasta este, no se espera a que lleguen más. */ val urge: Long)

    private val pedido = MutableStateFlow(Pedido<T>(0, null, 0))
    private val hecho = MutableStateFlow(0L)

    init {
        ambito.launch(hilo) {
            var fallos = 0
            while (true) {
                pedido.first { it.numero > hecho.value }
                if (fallos == 0) withTimeoutOrNull(REUNIR) { pedido.first { it.urge > hecho.value } }
                val p = pedido.value
                if (runCatching { escribir(p.valor!!) }.getOrDefault(false)) { hecho.value = p.numero; fallos = 0 }
                else { if (fallos++ == 0) alFallar(); delay((1_000L shl fallos.coerceAtMost(5)).coerceAtMost(30_000)) }
            }
        }
    }

    /** [conCalma]: puede ir junto a los que lleguen en el próximo cuarto de segundo. */
    fun poner(valor: T, conCalma: Boolean = false) { pedido.updateAndGet { p -> Pedido(p.numero + 1, valor, if (conCalma) p.urge else p.numero + 1) } }

    /** Lo pendiente, ya. No espera a que acabe: devuelve el número que hay que ver hecho. */
    fun urgir(): Long = pedido.updateAndGet { p -> if (p.urge == p.numero) p else Pedido(p.numero, p.valor, p.numero) }.numero

    /** Espera a que lo de ahora esté en el disco. Falso si no ha podido ser en [plazo] milisegundos. */
    suspend fun confirmar(plazo: Long): Boolean {
        val n = urgir()
        return withTimeoutOrNull(plazo) { hecho.first { it >= n } } != null
    }

    private companion object { const val REUNIR = 250L }
}
