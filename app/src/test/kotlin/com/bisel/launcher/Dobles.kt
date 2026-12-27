package com.bisel.launcher

import java.io.File
import java.nio.file.Files
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable

/** Un hilo de mentira: lo pedido espera a que la prueba diga [correr], y siempre pasa en el mismo orden. */
class HiloManual : CoroutineDispatcher() {
    private val cola = ArrayDeque<Runnable>()
    override fun dispatch(context: CoroutineContext, block: Runnable) { synchronized(cola) { cola += block } }
    fun correr() { while (true) (synchronized(cola) { cola.removeFirstOrNull() } ?: return).run() }
}

fun <T> enCarpeta(f: (File) -> T): T { val d = Files.createTempDirectory("bisel").toFile().canonicalFile; try { return f(d) } finally { com.bisel.nucleo.Archivos.borrar(d) } }

fun File.nombres(): Set<String> = walk().filter { it != this }.mapTo(java.util.TreeSet()) { it.relativeTo(this).path }
