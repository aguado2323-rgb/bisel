package com.bisel.launcher

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Lo que cada parte de Bisel no debe saber de las demás. Se mira en el código, así que vale también para lo que se añada. */
class FronterasTest {
    private val raiz = File("src/main/kotlin/com/bisel/launcher")
    private val codigo = raiz.walkTopDown().filter { it.extension == "kt" }.associate { it.relativeTo(raiz).path to it.readText() }

    private fun quien(que: String): Set<String> = Regex(que).let { r -> codigo.filterValues { r.containsMatchIn(it) }.keys }

    @Test
    fun seMiraElCodigo() = assertTrue(codigo.size > 20)

    /** Las preferencias de Android solo se tocan desde aquí. */
    @Test
    fun soloElAlmacenEscribePreferencias() =
        assertEquals(setOf("preferencias/Almacen.kt", "preferencias/Secretos.kt"), quien("""SharedPreferences\(|SharedPreferences\b(?!\()"""))

    /** Los ajustes se guardan por una sola vía: la del repositorio. */
    @Test
    fun soloElRepositorioGuardaAjustes() {
        assertEquals(setOf("preferencias/RepositorioAjustes.kt"), quien("""\b(disco|almacen)\.guardar\("""))
        assertEquals(setOf("Estado.kt"), quien("""RepositorioAjustes\((?!private)"""))
    }

    /** Las listas se calculan en un solo sitio. */
    @Test
    fun soloElCatalogoHaceListas() = assertEquals(setOf("biblioteca/Catalogo.kt"), quien("""\bListas\.\w+\(|\bCriba\("""))

    @Test
    fun loQueHaSalidoDeEstadoNoLoConoce() =
        assertEquals(emptySet(), codigo.filter { (f, t) -> '/' in f && !f.startsWith("ui/") && Regex("""(?<!\[)\bEstado\b""").containsMatchIn(t) }.keys)

    /** Solo una clase baja archivos a las carpetas de juegos, y solo la carpeta de red y su conexión hablan con Samba. */
    @Test
    fun cadaRedConSuDueno() {
        assertEquals(setOf("descargas/Transferencia.kt"), quien("""origen\.traer\("""))
        assertEquals(setOf("descargas/ServicioDescargas.kt"), quien("""startForegroundService\(Intent\(contexto, ServicioDescargas"""))
        assertEquals(emptySet(), codigo.filterKeys { it == "Estado.kt" || it.startsWith("ui/") }.filterValues { Regex("""\bRed\.(pedir|exigir)\(""").containsMatchIn(it) }.keys)
        assertEquals(setOf("red/ServidorRomm.kt"), quien("""(poner\(|secretos\[)"romm\.acceso"[,\]] ?=?"""))
    }

    /** Una sesión se abre y se cierra en un solo sitio, y solo su registro escribe en el disco cuál hay abierta. */
    @Test
    fun soloLasSesionesAbrenYCierranJuegos() {
        assertEquals(setOf("sesiones/EnAndroid.kt"), quien("""sistema\.lanzar\("""))
        assertEquals(setOf("sesiones/Sesiones.kt"), quien("""registro\.(recordar|olvidar|cambiar)\("""))
        assertEquals(setOf("sesiones/EnAndroid.kt"), quien("""Consola\.(aplicar|mover|congelar)\("""))
        assertEquals(setOf("sesiones/PartidasRomm.kt"), quien("""sincronia\.(sincronizar|recuperar|compartir|acordado)\("""))
    }

    /** Qué va en cada pantalla se decide en un solo sitio, y ni ese ni el recorrido se miran entre sí. */
    @Test
    fun cadaPantallaConSuDueno() {
        assertEquals(setOf("navegacion/Recorrido.kt"), quien("""\bcaminos\[|\bidas\[|\brecuerdos\["""))
        assertEquals(emptySet(), codigo.filterKeys { it.startsWith("ui/") }.filterValues { Regex("""ajustes\.(dosPantallas|intercambiar) *(&&|\|\||!=|==)|(&&|\|\||!=|==) *(estado\.)?ajustes\.(dosPantallas|intercambiar)""").containsMatchIn(it) }.keys)
        assertEquals(emptySet(), setOf("navegacion/Recorrido.kt", "navegacion/Mando.kt", "navegacion/Texto.kt").filter { Regex("""\bReparto\b""").containsMatchIn(codigo.getValue(it)) }.toSet())
    }

    /** Las teclas de Android se convierten en botones en un solo sitio. */
    @Test
    fun soloElMandoConoceLasTeclas() = assertEquals(setOf("navegacion/Mando.kt"), quien("""KeyEvent\.KEYCODE_(BUTTON|DPAD)"""))

    /** Las piezas leen cómo se ven del estilo ya resuelto, no de los ajustes: así cada pantalla usa los suyos. */
    @Test
    fun elAspectoSeResuelveEnUnSoloSitio() {
        assertEquals(emptySet(), codigo.filterKeys { it.startsWith("ui/") }.filterValues { Regex("""\b(LocalAjustes\.current|ajustes)\.(oscuro|tono|acento|esquinas|marca|grosor|aumento|atenuar|tipografia|trazo|letra|titulares|ritmo|transicion|cambioArte|fondo|fondoVelo|fondoDesenfoque|fondoLugar|lamina|medida)\b""").containsMatchIn(it) }.keys)
        assertEquals(setOf("aspecto/Estilo.kt"), quien("""\bcolores\(a\)"""))
        assertEquals(setOf("ui/Pantalla.kt", "ui/Piezas.kt"), quien("""\bEstilo\.de\("""))
    }

    /** Lo que se pone encima de todo y las piezas sueltas reciben lo que enseñan, no el estado entero. */
    @Test
    fun lasPiezasNoPidenElEstado() =
        assertEquals(emptySet(), setOf("ui/Piezas.kt", "ui/Fondos.kt", "ui/Video.kt", "ui/Lector.kt", "ui/Listas.kt", "ui/Modelo.kt").filter { Regex("""\bestado: Estado\b""").containsMatchIn(codigo.getValue(it)) }.toSet())

    /** Entre los paquetes que han salido de Estado se depende en un solo sentido: ninguno acaba dependiendo de sí mismo. */
    @Test
    fun noHayVueltasEntrePaquetes() {
        val usa = codigo.filterKeys { '/' in it }.entries.groupBy({ it.key.substringBefore('/') }) { (_, t) -> Regex("""com\.bisel\.launcher\.([a-z]\w*)\.""").findAll(t).map { it.groupValues[1] }.toSet() }
            .mapValues { (p, d) -> d.flatten().toSet() - p }
        fun alcanza(p: String): Set<String> { val hecho = LinkedHashSet<String>(); val cola = ArrayDeque(usa[p].orEmpty()); while (cola.isNotEmpty()) cola.removeFirst().let { if (hecho.add(it)) cola += usa[it].orEmpty() }; return hecho }
        assertEquals(emptySet(), usa.keys.filter { it in alcanza(it) }.toSet())
        // Quien dibuja mira a los demás, y nadie le mira a él.
        assertEquals(emptySet(), usa.filterValues { "ui" in it }.keys)
    }

    /** Las reglas no saben de Android ni de la app, y la carpeta de red solo conoce las reglas. */
    @Test
    fun losModulosNoMiranHaciaArriba() {
        fun modulo(m: String) = File("../$m/src/main").walkTopDown().filter { it.extension == "kt" }.map { it.readText() }.toList().also { assertTrue(it.isNotEmpty()) }
        assertTrue(modulo("nucleo").none { Regex("""^import (android|androidx|com\.bisel\.(launcher|samba))\.""", RegexOption.MULTILINE).containsMatchIn(it) })
        assertTrue(modulo("samba").none { Regex("""^import (android|androidx|com\.bisel\.launcher)\.""", RegexOption.MULTILINE).containsMatchIn(it) })
    }

    /** De cada aviso de Android hay un solo oyente en todo el proceso: dos harían lo mismo dos veces. */
    @Test
    fun cadaAvisoDeAndroidConUnOyente() {
        assertEquals(setOf("Actividades.kt"), quien("""registerDisplayListener\(|registerReceiver\(object"""))
        assertEquals(1, Regex("""\.registerDisplayListener\(""").findAll(codigo.getValue("Actividades.kt")).count())
        assertEquals(setOf("Actividades.kt"), quien("""\b(Estado|Mando|Descargas|Sesiones)\((this|estado|ambito)""") - "Estado.kt")
    }
}
