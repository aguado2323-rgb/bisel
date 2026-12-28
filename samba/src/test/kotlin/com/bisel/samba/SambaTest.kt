package com.bisel.samba

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SambaTest {
    @Test
    fun direcciones() {
        assertEquals(Triple("192.168.1.10", "juegos", "roms/ps2"), Samba.partes("//192.168.1.10/juegos/roms/ps2/"))
        assertEquals(Triple("servidor", "juegos", ""), Samba.partes("\\\\servidor\\juegos"))
        assertEquals(Triple("servidor", "juegos", ""), Samba.partes("smb://servidor/juegos"))
        assertNull(Samba.partes("servidor"))
    }

    /** Contra un Samba de verdad, solo en el flujo de pruebas. */
    @Test
    fun servidorDeVerdad() {
        val servidor = System.getenv("BISEL_SAMBA") ?: return
        val s = Samba(servidor, "juegos", "jugador", "clave-1")
        println("Samba: " + s.listar("").joinToString { it.nombre + if (it.carpeta) "/" else " ${it.tamano}" })
        assertTrue(s.listar("").any { it.nombre == "gba" && it.carpeta })
        val d = File(Files.createTempDirectory("smb").toFile(), "Cometa.gba")
        var pasos = 0
        assertTrue(runCatching { s.copiar("gba/Cometa.gba", d, { pasos++ < 2 }) { _, _ -> } }.isFailure)
        s.copiar("gba/Cometa.gba", d, { true }) { _, _ -> }
        assertEquals(System.getenv("BISEL_COMETA"), java.security.MessageDigest.getInstance("SHA-1").digest(d.readBytes()).joinToString("") { "%02x".format(it) })
        assertEquals("Usuario o contraseña incorrectos", runCatching { Samba(servidor, "juegos", "jugador", "mala").listar("") }.exceptionOrNull()?.message)
        assertEquals("No existe la carpeta compartida \"nada\"", runCatching { Samba(servidor, "nada", "jugador", "clave-1").listar("") }.exceptionOrNull()?.message)
        println("Samba BIEN")
    }

    /** Dos servidores de verdad con la misma ruta y otro contenido, a la vez, y uno cortado y seguido con otra cuenta de por medio. */
    @Test
    fun dosServidoresDeVerdad() {
        val (uno, otro) = (System.getenv("BISEL_SAMBAS") ?: return).split(',')
        val a = Samba(uno, "juegos", "jugador", "clave-1")
        val b = Samba(otro, "juegos", "jugador", "clave-1")
        val sinCuenta = Samba(uno, "juegos", "", "")
        val c = Files.createTempDirectory("smb").toFile()
        val ruta = "PSP/Juego.iso"
        val deA = File(c, "Juego.iso"); val deB = File(c, "Juego (2).iso")
        var pasos = 0
        assertTrue(runCatching { a.copiar(ruta, deA, { pasos++ < 2 }) { _, _ -> } }.isFailure)
        val medio = a.aMedias(ruta, deA)
        assertTrue(medio > 0)
        // Ni otro servidor ni otra cuenta ven o tiran lo que A lleva.
        listOf(b, sinCuenta).forEach { assertEquals(0, it.aMedias(ruta, deA)); it.descartar(ruta, deA) }
        assertEquals(medio, a.aMedias(ruta, deA))
        var primero = -1L
        val hilos = listOf(kotlin.concurrent.thread { a.copiar(ruta, deA, { true }) { h, _ -> if (primero < 0) primero = h } }, kotlin.concurrent.thread { b.copiar(ruta, deB, { true }) { _, _ -> } })
        hilos.forEach { it.join() }
        assertTrue(primero > medio, "A ha seguido donde estaba")
        val (hashA, hashB) = System.getenv("BISEL_HUELLAS").split(',')
        fun sha(f: File) = java.security.MessageDigest.getInstance("SHA-1").also { d -> java.security.DigestInputStream(f.inputStream(), d).use { e -> val t = ByteArray(1 shl 16); while (e.read(t) >= 0) Unit } }.digest().joinToString("") { "%02x".format(it) }
        assertEquals(listOf(hashA, hashB), listOf(sha(deA), sha(deB)))
        assertEquals(setOf("Juego.iso", "Juego (2).iso"), c.list()!!.toSet())
        println("Dos Samba BIEN")
    }
}
