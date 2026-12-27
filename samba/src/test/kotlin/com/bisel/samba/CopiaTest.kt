package com.bisel.samba

import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** La copia, sin servidor: lo que se lee de la red lo pone la prueba. */
class CopiaTest {
    private val todo = Random(2).nextBytes(3000)
    private val c = Files.createTempDirectory("copia").toFile()
    private val d = File(c, "j.iso")

    private fun copiar(origen: String = "samba s/c/j", fecha: Long = 1, datos: ByteArray = todo, seguir: () -> Boolean = { true }, desdes: MutableList<Long> = mutableListOf(), hasta: Int = Int.MAX_VALUE) =
        Samba.recibir(d, origen, datos.size.toLong(), fecha, seguir, { _, _ -> }) { trozo, desde ->
            desdes += desde
            if (desde >= hasta) throw IOException("sin red")
            minOf(1000, datos.size - desde.toInt()).also { datos.copyInto(trozo, 0, desde.toInt(), desde.toInt() + it) }
        }

    @Test
    fun continuaDondeSeQuedo() {
        assertTrue(runCatching { copiar(hasta = 2000) }.isFailure)
        assertFalse(d.exists())
        val desdes = mutableListOf<Long>()
        copiar(desdes = desdes)
        assertEquals(listOf(2000L), desdes)
        assertContentEquals(todo, d.readBytes())
        assertEquals(listOf("j.iso"), c.list()!!.toList())
    }

    @Test
    fun siHaCambiadoOEsOtroEmpiezaDeCero() {
        assertTrue(runCatching { copiar(hasta = 1000) }.isFailure)
        val nuevo = Random(3).nextBytes(3000)
        copiar(fecha = 2, datos = nuevo)
        assertContentEquals(nuevo, d.readBytes())
        d.delete()
        assertTrue(runCatching { copiar(hasta = 1000) }.isFailure)
        copiar(origen = "samba otro/c/j", datos = nuevo)
        assertContentEquals(nuevo, d.readBytes())
    }

    @Test
    fun noPisaNiBorraLoAjeno() {
        val suyos = listOf("j.iso.parte", "j.iso.sello").map { File(c, it).apply { writeText("mío") } }
        assertTrue(runCatching { copiar(seguir = { d.writeText("ajeno"); true }) }.isFailure)
        assertEquals("ajeno", d.readText())
        assertTrue(suyos.all { it.readText() == "mío" })
    }

    @Test
    fun cancelarConTodoCopiado() {
        var veces = 0
        assertEquals("Copia cancelada", runCatching { copiar(seguir = { veces++ < 3 }) }.exceptionOrNull()?.message)
        assertFalse(d.exists())
    }
}
