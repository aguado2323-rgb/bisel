package com.bisel.launcher.respuesta

import com.bisel.launcher.Ajustes
import com.bisel.launcher.Bienvenida
import com.bisel.launcher.preferencias.Almacen
import com.bisel.launcher.preferencias.PrefsFalsas
import com.bisel.launcher.preferencias.RepositorioAjustes
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking

class SonidosDelTemaTest {
    private val publica = File.createTempFile("bisel", "").apply { delete(); mkdirs() }
    private val carpeta = File(publica, "sonidos")
    private val ambito = CoroutineScope(SupervisorJob())

    @AfterTest fun recoger() { ambito.cancel(); publica.deleteRecursively() }

    private fun importa(vararg nombres: String) { carpeta.mkdirs(); nombres.forEach { File(carpeta, "$it.wav").writeText(it) } }
    private fun hay() = carpeta.list().orEmpty().toSet()

    @Test fun instalacionLimpia() = SonidosDelTema(carpeta).let { assertFalse(it.puestos || it.guardados || it.volverAPoner()); assertTrue(it.quitar()) }

    /** Lo importado con una versión anterior sigue puesto, arranque tras arranque, sin escribir nada. */
    @Test fun alActualizarSeConservaLoImportado() {
        importa("navigate", "back")
        repeat(2) { assertTrue(SonidosDelTema(carpeta).puestos); assertEquals(setOf("navigate.wav", "back.wav"), hay()) }
        assertEquals(setOf("sonidos"), publica.list()!!.toSet())
    }

    @Test fun volverALosDeBiselNoBorraNada() {
        importa("navigate", "back")
        assertTrue(SonidosDelTema(carpeta).quitar())
        repeat(2) { SonidosDelTema(carpeta).let { assertFalse(it.puestos); assertTrue(it.guardados) } }
        assertTrue(SonidosDelTema(carpeta).volverAPoner())
        assertEquals("back", File(carpeta, "back.wav").readText())
        assertFalse(SonidosDelTema(carpeta).guardados)
    }

    @Test fun variosTemasNoSePisan() {
        val s = SonidosDelTema(carpeta)
        for (n in listOf("navigate", "back", "select")) { importa(n); assertTrue(s.quitar()) }
        assertEquals(3, publica.list()!!.size)
        // Con otro puesto, se aparta y vuelve el último que se quitó.
        importa("error")
        assertTrue(s.volverAPoner())
        assertEquals(setOf("select.wav"), hay())
        assertEquals(4, publica.list()!!.size)
    }

    /** Silencio y bienvenida: lo que guardó la versión anterior, tras dos arranques. */
    @Test fun elSilencioSobreviveALaActualizacion() {
        val prefs = PrefsFalsas("ajustes" to """{"volumenInterfaz":0,"bienvenida":"NO"}""", "consola" to "thor")
        repeat(2) { i ->
            val r = RepositorioAjustes(Almacen(prefs, PrefsFalsas("id" to "thor"), File(publica, "diario.json"), ambito))
            assertEquals(0 to Bienvenida.NO, r.valor.volumenInterfaz to r.valor.bienvenida)
            r.cambiar { copy(letra = 90 + i) }
            assertTrue(runBlocking { r.confirmar() })
        }
        assertEquals(50 to Bienvenida.SONIDO, Ajustes().let { it.volumenInterfaz to it.bienvenida })
    }
}
