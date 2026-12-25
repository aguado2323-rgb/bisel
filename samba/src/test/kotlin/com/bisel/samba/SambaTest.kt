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
        val s = Samba(servidor, "juegos", "aldo", "clave-1")
        println("Samba: " + s.listar("").joinToString { it.nombre + if (it.carpeta) "/" else " ${it.tamano}" })
        assertTrue(s.listar("").any { it.nombre == "gba" && it.carpeta })
        val d = File(Files.createTempDirectory("smb").toFile(), "Cometa.gba")
        var pasos = 0
        assertTrue(runCatching { s.copiar("gba/Cometa.gba", d, { pasos++ < 2 }) { _, _ -> } }.isFailure)
        s.copiar("gba/Cometa.gba", d, { true }) { _, _ -> }
        assertEquals(System.getenv("BISEL_COMETA"), java.security.MessageDigest.getInstance("SHA-1").digest(d.readBytes()).joinToString("") { "%02x".format(it) })
        assertEquals("Usuario o contraseña incorrectos", runCatching { Samba(servidor, "juegos", "aldo", "mala").listar("") }.exceptionOrNull()?.message)
        assertEquals("No existe la carpeta compartida \"nada\"", runCatching { Samba(servidor, "nada", "aldo", "clave-1").listar("") }.exceptionOrNull()?.message)
        println("Samba BIEN")
    }
}
