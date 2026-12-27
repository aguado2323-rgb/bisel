package com.bisel.launcher.red

import com.bisel.launcher.HiloManual
import com.bisel.launcher.descargas.Descarga
import com.bisel.launcher.descargas.Descargas
import com.bisel.launcher.descargas.Vigia
import com.bisel.launcher.descargas.baja
import com.bisel.launcher.enCarpeta
import com.bisel.launcher.nombres
import com.bisel.nucleo.Temporales
import com.bisel.samba.Compartida
import com.bisel.samba.Samba
import java.io.File
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.SupervisorJob
import org.junit.Test
import kotlin.coroutines.CoroutineContext

/** Dos servidores con las mismas rutas, que contestan cuando la prueba quiere y en el orden que quiere. */
class CarpetaDeRedTest {
    /** Lo que se lee de la red: cada lectura espera a que se le dé paso. */
    private class Lento : CoroutineDispatcher() {
        val esperando = ArrayList<Runnable>()
        override fun dispatch(context: CoroutineContext, block: Runnable) { esperando += block }
    }

    private class Servidor(override val quien: String, private val contenido: String, var clave: String = "", var falla: Boolean = false) : Compartida {
        override val nombre = "$quien/juegos"
        val copiados = ArrayList<String>()
        val tirados = ArrayList<String>()
        override fun listar(ruta: String): List<Samba.Entrada> { if (falla) throw IOException("fallo de $quien"); return listOf(Samba.Entrada("Juego.iso", false, contenido.length.toLong()), Samba.Entrada("de $quien", true, 0)) }
        override fun copiar(ruta: String, destino: File, seguir: () -> Boolean, avance: (Long, Long) -> Unit) { copiados += ruta; if (falla) throw IOException("fallo de $quien"); destino.writeText(contenido) }
        override fun aMedias(ruta: String, destino: File) = 0L
        override fun descartar(ruta: String, destino: File) { tirados += destino.name }
    }

    private class Banco(val dir: File) {
        val hilo = HiloManual()
        val red = Lento()
        val a = Servidor("A", "contenido de A")
        val b = Servidor("B", "lo de B")
        var puesta: Compartida? = a
        val fallos = ArrayList<String>()
        val avisos = ArrayList<String>()
        private val ambito = CoroutineScope(SupervisorJob() + hilo)
        val carpeta = CarpetaDeRed(ambito, { puesta }, red) { fallos += it.message!! }
        val sd = File(dir, "sd").apply { mkdirs() }
        val descargas = Descargas(ambito, { null }, Temporales(File(dir, "t")), object : Vigia { override fun empieza() {}; override fun va(titulo: String, tanto: Int?, cuantas: Int) {}; override fun acaba() {} }, hilo, { Long.MAX_VALUE }, {}, {})
        fun abrir(s: Compartida, ruta: String = "") { puesta = s; carpeta.leer(ruta); hilo.correr() }
        fun contesta(n: Int) { red.esperando.removeAt(n).run(); hilo.correr() }
        fun nombres(ruta: String = "") = carpeta.de(ruta)?.entradas?.map { it.nombre }
        fun pedir(d: Descarga) = descargas.pedir(d, listOf(sd.path)) { avisos += it }
        fun descarga(ruta: String = "PSP") = carpeta.de(ruta)!!.let { v -> carpeta.descarga(v, v.entradas!!.first(), "psp") }
    }

    private fun banco(f: Banco.() -> Unit) = enCarpeta { Banco(it).f() }

    @Test fun loQueTardaElDeAntesNoSeVeEnElNuevo() = banco {
        abrir(a); abrir(b)
        contesta(0)
        assertNotNull(carpeta.de("")); assertNull(nombres(), "Sigue leyendo B, aunque la raíz se llame igual")
        contesta(0)
        assertEquals(listOf("Juego.iso", "de B"), nombres())
    }

    @Test fun idaYVuelta() = banco {
        abrir(a); abrir(b); abrir(a)
        contesta(2); assertEquals(listOf("Juego.iso", "de A"), nombres())
        a.falla = true
        contesta(0); contesta(0)
        assertEquals(listOf("Juego.iso", "de A"), nombres()); assertTrue(fallos.isEmpty(), "Un fallo de una petición vieja no se avisa: $fallos")
    }

    @Test fun elFalloDeAhoraSiSeAvisa() = banco { a.falla = true; abrir(a); contesta(0); assertEquals(listOf("fallo de A"), fallos); assertEquals(emptyList(), nombres()) }

    /** Entre guardar la conexión nueva y volver a leer, lo de la anterior ya no vale. */
    @Test fun alCambiarDeCuentaLoVistoYaNoVale() = banco {
        abrir(a); contesta(0); assertNotNull(nombres())
        puesta = b; assertNull(carpeta.de(""))
        puesta = null; assertNull(carpeta.de(""))
    }

    /** El fallo de BIS-15: en B se veía el progreso de A y al pulsar se abría la descarga de A. */
    @Test fun laMismaRutaEnOtroServidorEsOtraDescarga() = banco {
        abrir(a, "PSP"); contesta(0); val deA = descarga()
        abrir(b, "PSP"); contesta(0); val deB = descarga()
        pedir(deA)
        assertNull(descargas.de(deB.id)); assertEquals(deA.id, descargas.choca(deB)?.id)
        pedir(descargas.conOtroNombre(deB))
        assertEquals(2, descargas.cola.size); assertEquals(listOf("A/juegos", "B/juegos"), descargas.cola.map { it.procede })
        hilo.correr()
        assertEquals("contenido de A", File(sd, "psp/Juego.iso").readText()); assertEquals("lo de B", File(sd, "psp/Juego (2).iso").readText())
        assertEquals(listOf("PSP/Juego.iso"), a.copiados); assertEquals(listOf("PSP/Juego.iso"), b.copiados)
    }

    @Test fun cancelarElDeBNoTocaElDeA() = banco {
        abrir(a, "PSP"); contesta(0); val deA = descarga()
        abrir(b, "PSP"); contesta(0); val suya = descarga()
        pedir(deA); val deB = descargas.conOtroNombre(suya); pedir(deB)
        descargas.cancelar(deB.id); hilo.correr()
        assertEquals(listOf("Juego (2).iso"), b.tirados); assertTrue(a.tirados.isEmpty())
        assertEquals(setOf("psp", "psp/Juego.iso"), sd.nombres()); assertEquals("contenido de A", File(sd, "psp/Juego.iso").readText())
    }

    /** Aunque se pidan sin preguntar, la segunda no pisa a la primera ni se mezcla con ella. */
    @Test fun dosConElMismoDestinoNoSePisan() = banco {
        abrir(a, "PSP"); contesta(0); pedir(descarga())
        abrir(b, "PSP"); contesta(0); val deB = descarga(); pedir(deB); hilo.correr()
        assertEquals("contenido de A", File(sd, "psp/Juego.iso").readText()); assertEquals("Ya hay un Juego.iso en la carpeta de esa consola", descargas.de(deB.id)?.fallo)
    }

    @Test fun reintentarVuelveASuServidorConLaClaveDeAhora() = banco {
        a.falla = true
        abrir(a, "PSP"); contesta(0)
        a.falla = false; abrir(a, "PSP"); contesta(0); a.falla = true
        val d = descarga(); pedir(d); hilo.correr(); assertEquals("fallo de A", descargas.de(d.id)?.fallo)
        // Se cambia a B: el de A sigue siendo de A.
        puesta = b; descargas.reintentar(descargas.de(d.id)!!, listOf(sd.path)) {}; hilo.correr()
        assertTrue(b.copiados.isEmpty()); assertEquals("fallo de A", descargas.de(d.id)?.fallo)
        // Vuelve A con la contraseña corregida.
        val corregido = Servidor("A", "contenido de A"); puesta = corregido
        descargas.reintentar(descargas.de(d.id)!!, listOf(sd.path)) {}; hilo.correr()
        assertEquals(listOf("PSP/Juego.iso"), corregido.copiados); assertEquals("contenido de A", File(sd, "psp/Juego.iso").readText())
    }

    @Test fun elOtroNombreEsLibreYConservaLaExtension() = banco {
        fun d(id: String, archivo: String) = baja(id, id, "psp", archivo, 1) { _, _, _ -> }
        pedir(d("1", "Juego.iso")); pedir(d("2", "juego (2).ISO"))
        assertEquals("1", descargas.choca(d("3", "JUEGO.iso"))?.id)
        assertEquals("Juego (3).iso", descargas.conOtroNombre(d("3", "Juego.iso")).archivo)
        assertNull(descargas.choca(d("3", "Juego.iso").copy(consola = "ps2")))
    }

    /** La consola sale de la carpeta o de la extensión; lo que no se sabe de qué es no se pide. */
    @Test fun cadaArchivoConSuConsola() = banco {
        fun de(ruta: String, vararg n: String) = carpeta.descargas(CarpetaDeRed.Visto(a, ruta, null), n.map { Samba.Entrada(it, false, 1) }).map { it.archivo to it.consola }
        assertEquals(listOf("x.iso" to "psp", "y.bin" to "psp"), de("roms/PSP/varios", "x.iso", "y.bin"))
        assertEquals(listOf("z.gba" to "gba"), de("cosas", "z.gba", "notas.txt"))
    }
}
