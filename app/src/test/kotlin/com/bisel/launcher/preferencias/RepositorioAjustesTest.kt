package com.bisel.launcher.preferencias

import com.bisel.launcher.Acento
import com.bisel.launcher.Ajustes
import com.bisel.launcher.Registro
import com.bisel.launcher.derivado
import java.io.File
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

class RepositorioAjustesTest {
    private val carpeta = File.createTempFile("ajustes", "").apply { delete(); mkdirs() }
    private val ambitos = ArrayList<CoroutineScope>()

    @AfterTest
    fun recoger() { ambitos.forEach { it.cancel() }; carpeta.deleteRecursively() }

    /** Como arrancar Bisel: con lo que haya quedado en [prefs]. */
    private fun almacen(prefs: PrefsFalsas, aparte: PrefsFalsas = PrefsFalsas("id" to "thor")) =
        Almacen(prefs, aparte, File(carpeta, "diario.json"), CoroutineScope(SupervisorJob()).also { ambitos += it })

    /** Ajustes que ya no existen: se leen sin quejarse y dejan de escribirse. */
    private fun vigentes() = JsonObject(Json.parseToJsonElement(muestra()).jsonObject - "brilloSegunda")

    /** Lo que guardó la versión anterior se lee entero y se vuelve a escribir igual. */
    @Test
    fun datosDeLaVersionAnterior() {
        val prefs = PrefsFalsas("ajustes" to muestra(), "consola" to "thor", "arranque" to 7, "ofrecida" to "v0.3.25", "revisado" to 5L)
        val x = almacen(prefs)
        val r = RepositorioAjustes(x)
        assertEquals(vigentes(), Json.parseToJsonElement(r.valor.texto()))
        assertFalse(x.perdidos)
        assertEquals(listOf<Any>(7, "v0.3.25", 5L), listOf(x.marcas.arranque, x.marcas.ofrecida, x.marcas.revisado))
        // Cambiar uno deja los demás como estaban, también en el disco.
        r.cambiar { copy(grosor = 1) }
        assertTrue(runBlocking { r.confirmar() })
        val antes = vigentes()
        val ahora = Json.parseToJsonElement(prefs["ajustes"] as String).jsonObject
        assertEquals(setOf("grosor"), (antes.keys + ahora.keys).filterTo(HashSet()) { antes[it] != ahora[it] })
        assertEquals(7, prefs["arranque"])
    }

    @Test
    fun valoresQueFaltanORotos() {
        assertEquals(Ajustes(), RepositorioAjustes(almacen(PrefsFalsas())).valor)
        assertEquals(Ajustes(letra = 90), RepositorioAjustes(almacen(PrefsFalsas("ajustes" to """{"letra":90,"de otra versión":[1]}""", "consola" to "thor"))).valor)
        // Cortado a mitad: se empieza de cero y lo que había se aparta.
        val cortado = muestra().take(900)
        val prefs = PrefsFalsas("ajustes" to cortado)
        val x = almacen(prefs)
        assertEquals(Ajustes(), RepositorioAjustes(x).valor)
        assertTrue(x.perdidos)
        assertEquals(cortado, prefs["ajustes_rotos"])
        // Los de otra consola, por una copia de Android: lo que solo valía allí se queda fuera.
        val otra = RepositorioAjustes(almacen(PrefsFalsas("ajustes" to muestra(), "consola" to "odin"))).valor
        assertTrue(otra.raices.isEmpty() && otra.partidas.isEmpty())
        assertEquals(Ajustes.leer(muestra()).favoritos, otra.favoritos)
    }

    /** Cien cambios seguidos con un favorito y una nota por medio, un disco lento, y se vuelve a arrancar. */
    @Test
    fun cienCambiosYReinicio() {
        val prefs = PrefsFalsas("ajustes" to muestra(), "consola" to "thor").apply { tarda = 20 }
        val r = RepositorioAjustes(almacen(prefs))
        val t = System.nanoTime()
        repeat(100) { i ->
            r.cambiar { copy(grosor = 1 + i % 6, acento = Acento.entries[i % Acento.entries.size]) }
            if (i == 40) r.cambiar { copy(favoritos = favoritos + "gba:Dos.gba") }
            if (i == 70) r.cambiar { copy(notas = notas + ("gba:Dos.gba" to "Nivel 3")) }
        }
        assertTrue((System.nanoTime() - t) / 1_000_000 < 1_000, "quien cambia no espera al disco")
        assertTrue(runBlocking { r.confirmar(10_000) })
        assertEquals(Ajustes.leer(muestra()).let { it.copy(grosor = 4, acento = Acento.entries[99 % Acento.entries.size], favoritos = it.favoritos + "gba:Dos.gba", notas = it.notas + ("gba:Dos.gba" to "Nivel 3")) }, r.valor)
        assertEquals(r.valor, RepositorioAjustes(almacen(prefs)).valor)
        assertTrue(prefs.escrituras < 60, "Se ha escrito ${prefs.escrituras} veces")
    }

    /** Dos hilos a la vez: ninguno pisa lo del otro, ni en la memoria ni en el disco. */
    @Test
    fun dosHilos() {
        val prefs = PrefsFalsas("consola" to "thor")
        val r = RepositorioAjustes(almacen(prefs))
        val salida = CountDownLatch(1)
        val hilos = (0 until 4).map { h -> thread { salida.await(); repeat(250) { i -> r.cambiar { copy(favoritos = favoritos + "$h-$i") } } } }
        salida.countDown(); hilos.forEach { it.join() }
        assertEquals(1000, r.valor.favoritos.size)
        assertTrue(runBlocking { r.confirmar(10_000) })
        assertEquals(1000, RepositorioAjustes(almacen(prefs)).valor.favoritos.size)
    }

    /** Sin sitio no se da por guardado, lo de antes sigue entero en el disco y, cuando se puede, llega lo último. */
    @Test
    fun discoQueFalla() {
        val prefs = PrefsFalsas("ajustes" to muestra(), "consola" to "thor").apply { falla = true }
        val aviso = CountDownLatch(1)
        val x = almacen(prefs).apply { alFallar = { aviso.countDown() } }
        val r = RepositorioAjustes(x)
        r.cambiar { copy(favoritos = favoritos + "gba:Dos.gba") }
        assertFalse(runBlocking { r.confirmar(300) })
        assertTrue(aviso.await(2, TimeUnit.SECONDS))
        assertTrue("gba:Dos.gba" in r.valor.favoritos)
        assertEquals(muestra(), prefs["ajustes"])
        r.cambiar { copy(letra = 77) }
        prefs.falla = false
        assertTrue(runBlocking { r.confirmar(10_000) })
        assertEquals(r.valor, RepositorioAjustes(almacen(prefs)).valor)
        assertEquals(77, r.valor.letra)
    }

    @Test
    fun loMismoNoSeEscribe() {
        val prefs = PrefsFalsas()
        val r = RepositorioAjustes(almacen(prefs))
        assertNull(r.cambiar { copy(letra = letra) })
        assertNotNull(r.cambiar { copy(letra = 90) })
        assertTrue(runBlocking { r.confirmar() })
        assertEquals(1, prefs.escrituras)
    }

    /** Lo que se calcula con una parte no se rehace por las demás. */
    @Test
    fun leerSoloUnaParte() {
        val r = RepositorioAjustes(almacen(PrefsFalsas()))
        val historial by r.mirar { historial }
        var veces = 0
        val ordenados by derivado { veces++; historial.entries.sortedBy { it.value.ultima } }
        ordenados
        repeat(100) { i -> r.cambiar { copy(acento = Acento.entries[(i + 1) % Acento.entries.size], volumenInterfaz = i) }; ordenados }
        assertEquals(1, veces)
        r.cambiar { copy(historial = mapOf("a" to Registro(1, 1))) }
        assertEquals(1, ordenados.size)
        assertEquals(2, veces)
    }
}
