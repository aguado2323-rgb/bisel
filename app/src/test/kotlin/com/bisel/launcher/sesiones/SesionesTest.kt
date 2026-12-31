package com.bisel.launcher.sesiones

import com.bisel.launcher.Ajustes
import com.bisel.launcher.AppInstalada
import com.bisel.launcher.Perfil
import com.bisel.launcher.enCarpeta
import com.bisel.nucleo.Emuladores
import com.bisel.nucleo.Instalado
import com.bisel.nucleo.Juego
import java.io.File
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Delay
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.SupervisorJob

/** Un hilo con su reloj: las esperas pasan cuando la prueba adelanta la hora. */
@OptIn(InternalCoroutinesApi::class)
class HiloConReloj : CoroutineDispatcher(), Delay {
    var ahora = 0L
        private set
    private var orden = 0L
    private val cola = java.util.PriorityQueue<Triple<Long, Long, () -> Unit>>(compareBy<Triple<Long, Long, () -> Unit>> { it.first }.thenBy { it.second })
    private fun poner(cuando: Long, f: () -> Unit) { cola += Triple(cuando, orden++, f) }
    override fun dispatch(context: CoroutineContext, block: Runnable) = poner(ahora) { block.run() }
    override fun scheduleResumeAfterDelay(timeMillis: Long, continuation: CancellableContinuation<Unit>) = poner(ahora + timeMillis) { with(continuation) { resumeUndispatched(Unit) } }
    fun pasar(ms: Long) { val fin = ahora + ms; while (cola.isNotEmpty() && cola.peek()!!.first <= fin) { val (t, _, f) = cola.poll()!!; ahora = maxOf(ahora, t); f() }; ahora = fin }
}

class SesionesTest {
    private val falso = Emuladores.leer("""{"emuladores":[{"id":"falso","nombre":"Falso","consolas":["ps2"],"paquetes":["com.falso"],"actividad":".A"},{"id":"otro","nombre":"Otro","consolas":["ps2"],"paquetes":["com.otro"],"actividad":".A"}]}""")
    private val a = Juego("ps2:a", "A", "ps2", "/roms/ps2/a.iso")
    private val b = Juego("ps2:b", "B", "ps2", "/roms/ps2/b.iso")
    private val normal = Perfil(0, 4)
    private val fuerte = Perfil(2, 5)

    /** Lo que no se pierde aunque Android mate a Bisel: los archivos, el historial guardado y la consola. */
    private inner class Mundo(val carpeta: File) {
        val hilo = HiloConReloj()
        var encendido = 1
        var perfil = normal
        var hora = 1_800_000_000_000L
        val pantallas = mutableSetOf(0, 2)
        val lanzados = ArrayList<String>()
        val pedidas = ArrayList<String>()
        var rechaza: Throwable? = null
        var mueve = true
        var alMover: () -> Unit = {}
        var discoBien = true
        var sigue: Boolean? = null
        var encendida = true
        /** Lo que se ve en la pantalla principal, si la consola lo dice. */
        var delante: String? = null
        var atiende = true
        /** En el disco. */
        var guardado = mapOf<String, Pair<Long, Int>>()
        fun registro() = RegistroDeSesion(File(carpeta, "sesion.json"))
    }

    private inner class Bisel(val m: Mundo) : Casa, Aparato {
        var historial = m.guardado
        val dicho = ArrayList<String>()
        var terminadas = 0
        var tarda = 0L
        val sesiones = Sesiones(CoroutineScope(SupervisorJob() + m.hilo), m.registro(), this, this, m.hilo)

        override fun hora() = m.hora + m.hilo.ahora
        override fun despierta() = m.hilo.ahora
        override fun encendido() = m.encendido
        override fun existePantalla(pantalla: Int) = pantalla in m.pantallas
        override fun lanzar(p: Pedido): Result<Unit> = m.rechaza?.let { Result.failure(it) } ?: Result.success(Unit).also { m.lanzados += p.juego.id }
        override fun cerrar(paquete: String) = true
        override fun congelar(paquete: String, si: Boolean) = true.also { m.pedidas += "congelar $si" }
        override fun sigue(paquete: String) = m.sigue
        override fun encendida() = m.encendida
        override fun delante(pantalla: Int) = m.delante
        override fun atiende() = m.atiende
        override fun hallado(s: Sesion) { dicho += "hallado ${s.juego.titulo}" }
        override suspend fun pedido(juego: String, paquete: String, pantalla: Int) = listOf(a, b).firstOrNull { it.id == juego }?.let { Pedido(it, Instalado(falso.first { e -> paquete in e.paquetes }, paquete), null, pantalla, true, perfilSuyo) }
        override fun deFuera(paquete: String) = if (falso.any { paquete in it.paquetes }) Juego("android:$paquete", "Emulador", "android", paquete) else null
        var perfilSuyo: Perfil? = null
        override fun noArranca(s: SesionGuardada) { dicho += "no arranca" }
        override fun yaNoSigue() { dicho += "ya no sigue" }
        override fun mover(paquete: String, pantalla: Int): Boolean { m.alMover(); return m.mueve }
        override fun poner(p: Perfil) = m.perfil.also { m.perfil = p }

        override fun mirarPartidas(p: Pedido) = mapOf("/partidas" to mapOf("a.srm" to listOf(1L, 2L))) to listOf("/otra")
        override fun abierto(s: Sesion, p: Pedido) { historial = historial + (s.juego.id to (s.inicio to (historial[s.juego.id]?.second ?: 0))) }
        override fun noAbre(p: Pedido, porque: Throwable) { dicho += "no abre: ${porque.message}" }
        override fun dejado(s: Sesion) { dicho += "dejado ${s.juego.titulo}" }
        override fun vuelve(juego: String, pantalla: Int) { dicho += "vuelve" }
        override fun contar(juego: String, fin: Long, minutos: Int, avisa: Boolean) { historial = historial + (juego to (fin to (historial[juego]?.second ?: 0) + minutos)); if (avisa) dicho += "jugado $minutos" }
        override fun ultima(juego: String) = historial[juego]?.first ?: 0
        override suspend fun confirmar(): Boolean { if (!m.discoBien) kotlinx.coroutines.delay(5_000); if (m.discoBien) m.guardado = historial; return m.discoBien }
        override suspend fun terminada(s: SesionGuardada) { kotlinx.coroutines.delay(tarda); terminadas++ }
        override fun cerrada() {}

        fun minutos(j: Juego) = historial[j.id]?.second ?: 0
        fun pedir(j: Juego, pantalla: Int = 0, paquete: String = "com.falso", perfil: Perfil? = null, seguir: Boolean = false, falta: Long = 0) =
            sesiones.abrir(Pedido(j, Instalado(falso.first { paquete in it.paquetes }, paquete), null, pantalla, seguir, perfil) { falta })
        /** Abre, y el emulador tapa a Bisel. */
        fun jugar(j: Juego, pantalla: Int = 0, perfil: Perfil? = null, paquete: String = "com.falso") { assertTrue(pedir(j, pantalla, paquete, perfil)); m.hilo.pasar(10); sesiones.alSalir(pantalla); m.hilo.pasar(5_000) }
    }

    private fun probar(f: Mundo.() -> Unit) = enCarpeta { Mundo(it).f() }
    private val minuto = 60_000L

    @Test fun deJugarAVolver() = probar {
        val x = Bisel(this); x.sesiones.alVolver(0)
        assertEquals(Fase.NINGUNA, x.sesiones.fase)
        x.pedir(a, falta = 400); assertEquals(Fase.PREPARANDO, x.sesiones.fase); hilo.pasar(399); assertEquals(emptyList(), lanzados)
        hilo.pasar(1); assertEquals(Fase.ABRIENDO, x.sesiones.fase); assertEquals("A", x.sesiones.abierta!!.juego.titulo)
        x.sesiones.alSalir(0); hilo.pasar(600); assertEquals(Fase.JUGANDO, x.sesiones.fase)
        hilo.pasar(12 * minuto); x.tarda = 100; x.sesiones.alVolver(0); hilo.pasar(1); assertEquals(Fase.CERRANDO, x.sesiones.fase)
        hilo.pasar(100); assertEquals(Fase.NINGUNA, x.sesiones.fase)
        assertEquals(12, x.minutos(a)); assertEquals(listOf("vuelve", "dejado A", "jugado 12"), x.dicho); assertEquals(1, x.terminadas); assertNull(registro().recordada())
        assertEquals("ps2:a", x.sesiones.ultimo("com.falso"))
    }

    /** Con ritmo Ninguno no se espera nada: se lanza en cuanto está preparado. */
    @Test fun sinEsperaVisual() = probar { Bisel(this).pedir(a); hilo.pasar(0); assertEquals(listOf("ps2:a"), lanzados) }

    @Test fun dosPulsacionesUnLanzamiento() = probar {
        val x = Bisel(this); assertTrue(x.pedir(a, falta = 300)); assertFalse(x.pedir(a)); assertFalse(x.pedir(b)); hilo.pasar(1_000)
        assertEquals(listOf("ps2:a"), lanzados); assertFalse(x.sesiones.ocupada)
    }

    @Test fun siElEmuladorNoAceptaTodoQuedaComoEstaba() = probar {
        rechaza = SecurityException("no exportada")
        val x = Bisel(this); x.pedir(a, perfil = fuerte); hilo.pasar(10)
        assertEquals(normal, perfil); assertNull(registro().recordada()); assertNull(x.sesiones.abierta); assertNull(x.sesiones.abriendo); assertFalse(x.sesiones.ocupada)
        assertEquals(listOf("no abre: no exportada"), x.dicho); assertEquals(0, x.minutos(a)); assertNull(x.sesiones.ultimo("com.falso"))
        rechaza = null; assertTrue(x.pedir(a)); hilo.pasar(10); assertEquals(listOf("ps2:a"), lanzados)
    }

    /** El emulador pasa un instante por Bisel al abrirse. */
    @Test fun unParpadeoNoEsVolver() = probar {
        val x = Bisel(this); x.pedir(a); hilo.pasar(10); x.sesiones.alSalir(0); x.sesiones.alVolver(0); hilo.pasar(500); x.sesiones.alSalir(0)
        hilo.pasar(10 * minuto); assertNotNull(x.sesiones.abierta); x.sesiones.alVolver(0); hilo.pasar(10); assertEquals(10, x.minutos(a))
    }

    /** Se cierra solo nada más abrirse. */
    @Test fun siSeCaeAlAbrirNoCuenta() = probar {
        val x = Bisel(this); x.pedir(a, perfil = fuerte); hilo.pasar(10); x.sesiones.alSalir(0); hilo.pasar(100); x.sesiones.alVolver(0); x.sesiones.alVolver(0); hilo.pasar(3_000)
        assertNull(x.sesiones.abierta); assertEquals(normal, perfil); assertNull(registro().recordada()); assertEquals(0, x.terminadas); assertNull(x.sesiones.ultimo("com.falso"))
    }

    /** Se vuelve a ver Bisel mientras prepara: aún no se ha lanzado nada. */
    @Test fun volverAntesDeLanzarNoCierra() = probar {
        val x = Bisel(this); x.pedir(a, falta = 4_000); hilo.pasar(10); x.sesiones.alSalir(0); x.sesiones.alVolver(0); hilo.pasar(3_900); assertEquals(emptyList(), lanzados)
        hilo.pasar(200); assertEquals(listOf("ps2:a"), lanzados); assertNotNull(registro().recordada()); assertNotNull(x.sesiones.abierta)
    }

    @Test fun dosAvisosDeVueltaCuentanUnaVez() = probar {
        val x = Bisel(this).also { it.jugar(a, perfil = fuerte) }; hilo.pasar(5 * minuto); x.tarda = 2_000
        x.sesiones.alVolver(0); x.sesiones.alVolver(0); hilo.pasar(50); x.sesiones.alVolver(0); x.sesiones.alSalir(0); x.sesiones.alVolver(0); hilo.pasar(5_000); x.sesiones.alVolver(0); hilo.pasar(100)
        assertEquals(5, x.minutos(a)); assertEquals(1, x.terminadas); assertEquals(1, x.dicho.count { it == "vuelve" }); assertEquals(normal, perfil)
    }

    /** La otra pantalla se pausa y vuelve: el juego sigue. */
    @Test fun loQuePaseEnLaOtraPantallaNoCierra() = probar {
        val x = Bisel(this).also { it.jugar(a, 2) }; repeat(3) { x.sesiones.alSalir(0); hilo.pasar(minuto); x.sesiones.alVolver(0); hilo.pasar(minuto) }
        assertNotNull(x.sesiones.abierta); x.sesiones.alVolver(2); hilo.pasar(10); assertEquals(6, x.minutos(a))
    }

    /** Se quita la pantalla en la que se jugaba. */
    @Test fun siSeVaSuPantallaSeCierra() = probar {
        val x = Bisel(this).also { it.jugar(a, 2) }; hilo.pasar(3 * minuto); pantallas -= 2; x.sesiones.alVolver(0); hilo.pasar(10); assertNull(x.sesiones.abierta); assertEquals(3, x.minutos(a))
    }

    /** Al pasar el juego a la otra pantalla, Bisel asoma donde estaba, antes o después de que la consola conteste. */
    @Test fun cambiarDePantallaNoEsVolver() = probar {
        val x = Bisel(this).also { it.jugar(a) }; hilo.pasar(4 * minuto)
        alMover = { x.sesiones.alVolver(0); x.sesiones.alSalir(2) }
        var hecho: Boolean? = null; x.sesiones.mover(2) { hecho = it }; hilo.pasar(10); x.sesiones.alVolver(0); hilo.pasar(4 * minuto)
        assertEquals(true, hecho); assertEquals(2, x.sesiones.abierta!!.pantalla); assertEquals(2, registro().recordada()!!.pantalla); assertEquals(0, x.terminadas)
        x.sesiones.alVolver(2); hilo.pasar(10); assertEquals(8, x.minutos(a)); assertNull(x.sesiones.abierta)
    }

    @Test fun siNoSeMueveYHaTerminadoSeCierra() = probar {
        val x = Bisel(this).also { it.jugar(a) }; hilo.pasar(2 * minuto); mueve = false; alMover = { x.sesiones.alVolver(0) }
        x.sesiones.mover(2) {}; hilo.pasar(10); assertNull(x.sesiones.abierta); assertEquals(2, x.minutos(a))
    }

    /** Android mata a Bisel mientras se juega. */
    @Test fun alVolverSinMemoria() = probar {
        Bisel(this).jugar(a, perfil = fuerte); guardado = mapOf(a.id to (hora to 7)); hilo.pasar(9 * minuto)
        val y = Bisel(this); y.sesiones.alVolver(0); hilo.pasar(10)
        assertEquals(16, y.minutos(a)); assertEquals(1, y.terminadas); assertEquals(normal, perfil); assertNull(registro().recordada())
    }

    /** La otra pantalla se crea de nuevo con el juego en marcha. */
    @Test fun volverAEmpezarEnLaOtraPantallaNoCierra() = probar {
        Bisel(this).jugar(a, 2); hilo.pasar(minuto); val y = Bisel(this); y.sesiones.alVolver(0); hilo.pasar(10); assertNotNull(registro().recordada()); assertEquals(0, y.terminadas)
    }

    /** Se apagó con el juego abierto: no se sabe cuánto se jugó. */
    @Test fun trasApagarseNoInventaTiempo() = probar {
        Bisel(this).jugar(a, perfil = fuerte); hilo.pasar(minuto); encendido++; val y = Bisel(this); y.sesiones.alVolver(0); hilo.pasar(10)
        assertEquals(0, y.minutos(a)); assertEquals(normal, perfil); assertNull(registro().recordada())
    }

    /** Bisel se cierra entre sumar el tiempo y acabar, con lo sumado ya en el disco o sin llegar a él. */
    @Test fun unCierreAMitadNoCuentaDosVecesNiPierde() {
        probar {
            val x = Bisel(this).also { it.jugar(a) }; hilo.pasar(6 * minuto); x.tarda = 1_000_000; x.sesiones.alVolver(0); hilo.pasar(10); assertEquals(6, guardado[a.id]!!.second)
            registro().cambiar(registro().recordada()!!.inicio) { it.copy(contada = false) }
            val y = Bisel(this); y.sesiones.alVolver(0); hilo.pasar(10); assertEquals(6, y.minutos(a)); assertEquals(1, y.terminadas)
        }
        probar {
            val x = Bisel(this).also { it.jugar(a) }; hilo.pasar(6 * minuto); discoBien = false; x.sesiones.alVolver(0); hilo.pasar(1_000)
            // Nada de lo sumado llegó. Pasa una hora hasta que se vuelve a abrir: cuentan los 6 minutos y no la hora.
            hilo.pasar(60 * minuto); discoBien = true
            val y = Bisel(this); y.sesiones.alVolver(0); hilo.pasar(10); assertEquals(6, y.minutos(a)); assertNull(registro().recordada())
        }
    }

    /** El disco falla más de cinco segundos: la sesión se queda apuntada, sin contarse dos veces, hasta que se puede. */
    @Test fun discoSinSitio() = probar {
        val x = Bisel(this).also { it.jugar(a) }; hilo.pasar(6 * minuto); discoBien = false; x.sesiones.alVolver(0); hilo.pasar(30_000)
        assertFalse(registro().recordada()!!.contada); x.sesiones.alSalir(0); x.sesiones.alVolver(0); hilo.pasar(100); assertEquals(6, x.minutos(a)); assertEquals(1, x.terminadas)
        discoBien = true; hilo.pasar(20_000); assertNull(registro().recordada()); assertEquals(6, guardado[a.id]!!.second)
    }

    /** Se abre otro juego sin haber acabado de cerrar el anterior: cada uno con su tiempo, y la consola acaba como estaba. */
    @Test fun otroJuegoMientrasSeCierraElAnterior() = probar {
        val x = Bisel(this).also { it.jugar(a, perfil = fuerte) }; hilo.pasar(5 * minuto); x.tarda = 500
        x.sesiones.alVolver(0); x.pedir(b, paquete = "com.otro", perfil = Perfil(1, 1)); hilo.pasar(200); assertEquals(Perfil(1, 1), perfil); x.sesiones.alSalir(0); hilo.pasar(3 * minuto)
        assertEquals("ps2:b", registro().recordada()!!.juego); x.sesiones.alVolver(0); hilo.pasar(1_000)
        assertEquals(listOf(5, 3), listOf(x.minutos(a), x.minutos(b))); assertEquals(normal, perfil); assertEquals(2, x.terminadas)
    }

    /** Sin pasar por Bisel, desde la otra pantalla: antes de abrir el segundo se cierra el primero. */
    @Test fun cambiarDeJuegoDesdeElPanel() = probar {
        val x = Bisel(this).also { it.jugar(a, 2) }; hilo.pasar(5 * minuto); x.pedir(b, 2); hilo.pasar(10)
        assertEquals(5, x.minutos(a)); assertEquals("B", x.sesiones.abierta!!.juego.titulo); assertEquals("ps2:b", x.sesiones.ultimo("com.falso"))
    }

    @Test fun pausarYSeguir() = probar {
        val x = Bisel(this).also { it.jugar(a, 2) }; x.sesiones.pausar {}; hilo.pasar(1); assertTrue(x.sesiones.pausada)
        x.sesiones.alVolver(2); hilo.pasar(10); assertFalse(x.sesiones.pausada); assertEquals("congelar false", pedidas.last())
        x.pedir(a, seguir = true); hilo.pasar(10); assertTrue(registro().recordada()!!.seguida)
    }

    @Test fun cerrarloDesdeElPanel() = probar {
        val x = Bisel(this).also { it.jugar(a, 2) }; hilo.pasar(2 * minuto); x.sesiones.terminar {}; hilo.pasar(10); x.sesiones.alVolver(2); hilo.pasar(4_000)
        assertEquals(2, x.minutos(a)); assertEquals(1, x.terminadas); assertNull(x.sesiones.ultimo("com.falso"))
    }

    /** Los de Android se abren con su app y no quedan como último juego de un emulador. */
    @Test fun unaApp() = probar {
        val x = Bisel(this); x.sesiones.abrir(Pedido(Juego("android:x", "X", "android", "com.x"), null, AppInstalada("com.x", ".M", "X", true), 0)); hilo.pasar(10); x.sesiones.alSalir(0); hilo.pasar(4 * minuto)
        x.sesiones.alVolver(0); hilo.pasar(10); assertEquals(4, x.historial["android:x"]!!.second); assertNull(x.sesiones.ultimo("com.x"))
    }

    /** Lo de PS5 se da por abierto solo si algo tapa a Bisel. */
    @Test fun loQueSeAbrePorSuCuenta() = probar {
        val x = Bisel(this); val r = ArrayList<Boolean>()
        assertTrue(x.sesiones.abrirSuelto(a, 450, { true }) { r += it }); assertFalse(x.pedir(b)); hilo.pasar(500); x.sesiones.alSalir(0); hilo.pasar(3_000); assertEquals(listOf(true), r); assertNull(x.sesiones.abriendo)
        x.sesiones.abrirSuelto(a, 0, { true }) { r += it }; hilo.pasar(6_000); x.sesiones.abrirSuelto(a, 0, { false }) { r += it }; hilo.pasar(10); assertEquals(listOf(true, false, false), r); assertNull(registro().recordada())
    }

    /** Lo apuntado por la 0.3.25 se cierra igual, y lo de ahora lo entiende la 0.3.25. */
    @Test fun apuntadoPorLaVersionAnterior() = probar {
        File(carpeta, "sesion.json").writeText("""{"juego":"ps2:a","pantalla":0,"inicio":${hora - 1},"paquete":"com.falso","encendido":1,"despierta":0,"fotos":{"/p":{"a":[1,2]}},"anterior":{"rendimiento":0,"ventilador":4}}""")
        perfil = fuerte; hilo.pasar(3 * minuto); val x = Bisel(this); x.sesiones.alVolver(0); hilo.pasar(10); assertEquals(3, x.minutos(a)); assertEquals(normal, perfil)
        x.pedir(a); hilo.pasar(10); assertFalse(File(carpeta, "sesion.json").readText().let { "\"fin\"" in it || "\"minutos\"" in it }); assertTrue(Ajustes.json.configuration.ignoreUnknownKeys)
    }

    // El juego que se queda abierto detrás de Bisel

    private fun Mundo.volverConElJuegoAbierto(): Bisel { sigue = true; return Bisel(this).also { it.jugar(a); hilo.pasar(5 * minuto); it.sesiones.alVolver(0); hilo.pasar(1_000) } }

    @Test fun alVolverSeSabeSiSigueAbierto() = probar {
        val x = volverConElJuegoAbierto(); assertNull(x.sesiones.abierta); assertEquals("ps2:a", x.sesiones.quedado!!.juego); assertEquals(5, x.minutos(a))
        // Se cierra por su cuenta mientras se está en otra app.
        x.sesiones.alSalir(0); hilo.pasar(minuto); sigue = false; x.sesiones.alVolver(0); hilo.pasar(500); assertNull(x.sesiones.quedado); assertEquals("ya no sigue", x.dicho.last())
    }

    /** Sin el servicio de AYN no se promete nada. */
    @Test fun siNoSePuedeSaberNoSeDice() = probar { val x = Bisel(this).also { it.jugar(a) }; x.sesiones.alVolver(0); hilo.pasar(2_000); assertNull(x.sesiones.quedado) }

    @Test fun elQueSigueSePausaYSeCierra() = probar {
        val x = volverConElJuegoAbierto(); var hecho: Boolean? = null
        x.sesiones.pausar { hecho = it }; hilo.pasar(10); assertEquals(true, hecho); assertTrue(x.sesiones.quedado!!.pausado); assertEquals("congelar true", pedidas.last())
        x.sesiones.terminar { hecho = it }; hilo.pasar(10); assertNull(x.sesiones.quedado); assertNull(x.sesiones.ultimo("com.falso")); assertNull(registro().quedado())
    }

    /** En reposo sigue en pausa. Al irse a otra app, no: nadie sabría por qué no responde. */
    @Test fun enPausaSoloMientrasSeVeBisel() = probar {
        val x = volverConElJuegoAbierto(); x.sesiones.pausar {}; hilo.pasar(10)
        encendida = false; x.sesiones.alSalir(0); hilo.pasar(1_000); assertTrue(x.sesiones.quedado!!.pausado)
        encendida = true; x.sesiones.alVolver(0); hilo.pasar(1_000); assertTrue(x.sesiones.quedado!!.pausado)
        x.sesiones.alSalir(0); hilo.pasar(1_000); assertFalse(x.sesiones.quedado!!.pausado); assertEquals("congelar false", pedidas.last())
    }

    @Test fun seguirReanudaYAlVolverSigueAhi() = probar {
        val x = volverConElJuegoAbierto(); x.sesiones.pausar {}; hilo.pasar(10); assertTrue(x.pedir(a, seguir = true)); hilo.pasar(10)
        assertEquals("congelar false", pedidas.last()); assertNull(x.sesiones.quedado); assertFalse("ya no sigue" in x.dicho)
        // Una ojeada de un segundo: ni es una partida ni es que no haya arrancado.
        x.sesiones.alSalir(0); hilo.pasar(1_000); x.sesiones.alVolver(0); hilo.pasar(4_000)
        assertEquals("ps2:a", x.sesiones.quedado!!.juego); assertFalse("no arranca" in x.dicho); assertEquals(5, x.minutos(a))
    }

    @Test fun abrirOtroNoDejaElPrimeroCongelado() = probar {
        val x = volverConElJuegoAbierto(); x.sesiones.pausar {}; hilo.pasar(10); x.jugar(b, paquete = "com.otro")
        assertEquals(listOf("congelar true", "congelar false"), pedidas); assertNull(x.sesiones.quedado); assertEquals("B", x.sesiones.abierta!!.juego.titulo)
    }

    /** Android mata a Bisel, o se actualiza, con un juego detrás. */
    @Test fun elQueSigueSobreviveABisel() = probar {
        volverConElJuegoAbierto().sesiones.pausar {}; hilo.pasar(10)
        val y = Bisel(this); y.sesiones.alVolver(0); hilo.pasar(500); assertEquals(Quedado("ps2:a", "com.falso", 0, 1, true), y.sesiones.quedado); assertEquals("ps2:a", y.sesiones.ultimo("com.falso"))
        encendido = 2; val z = Bisel(this); z.sesiones.alVolver(0); hilo.pasar(500); assertNull(z.sesiones.quedado)
    }

    // El juego que ya está delante sin que Bisel lo haya abierto ahora

    /** Lo que hace la pantalla de abajo mientras otra app tapa la de arriba. */
    private fun Bisel.acompana(supuesta: String? = null) { sesiones.alVolver(2); sesiones.buscar(0, supuesta) }

    /** Android mata a Bisel mientras se juega y la pantalla de abajo se abre sola: el panel vuelve y el tiempo no empieza de nuevo. */
    @Test fun trasMorirVuelveElPanel() = probar {
        Bisel(this).jugar(a, perfil = fuerte); hilo.pasar(5 * minuto)
        val y = Bisel(this); y.acompana(); hilo.pasar(1_500)
        assertEquals("A", y.sesiones.abierta!!.juego.titulo); assertFalse(y.sesiones.abierta!!.suelta); assertEquals(listOf("hallado A"), y.dicho)
        hilo.pasar(5 * minuto); y.sesiones.alVolver(0); hilo.pasar(1_000)
        assertNull(y.sesiones.abierta); assertEquals(10, y.minutos(a)); assertEquals(normal, perfil); assertEquals(1, y.terminadas)
    }

    @Test fun trasMorirNoSeInventaElJuego() = probar {
        Bisel(this).jugar(a); delante = "com.navegador"
        val y = Bisel(this); y.acompana(); hilo.pasar(minuto); assertNull(y.sesiones.abierta)
        encendido++; delante = null; val z = Bisel(this); z.acompana(); hilo.pasar(minuto); assertNull(z.sesiones.abierta)
    }

    /** Se vuelve al juego por recientes: cuenta como otra sesión del mismo juego, con su perfil. */
    @Test fun volverPorFueraSiguePanelYTiempo() = probar {
        val x = volverConElJuegoAbierto(); x.perfilSuyo = fuerte; x.sesiones.alVolver(2)
        delante = "com.falso"; x.sesiones.alSalir(0); x.sesiones.buscar(0); hilo.pasar(1_500)
        assertEquals("A", x.sesiones.abierta!!.juego.titulo); assertNull(x.sesiones.quedado); assertEquals(fuerte, perfil); assertTrue(registro().recordada()!!.seguida)
        hilo.pasar(4 * minuto); x.sesiones.alVolver(0); hilo.pasar(1_000); assertEquals(9, x.minutos(a)); assertEquals(normal, perfil); assertEquals("ps2:a", x.sesiones.quedado!!.juego)
    }

    /** El emulador abierto por su cuenta: hay panel, pero ni se apunta ni se cuenta. */
    @Test fun elEmuladorSinPasarPorBisel() = probar {
        val x = Bisel(this); x.sesiones.alVolver(0); x.sesiones.alVolver(2); hilo.pasar(1_000)
        // Primero se ve recientes, y luego el emulador.
        delante = "com.android.recientes"; x.sesiones.alSalir(0); x.sesiones.buscar(0); hilo.pasar(1_500); assertNull(x.sesiones.abierta)
        delante = "com.otro"; hilo.pasar(2_000); assertTrue(x.sesiones.abierta!!.suelta); assertNull(registro().recordada())
        hilo.pasar(3 * minuto); x.sesiones.alVolver(0); hilo.pasar(1_000)
        assertNull(x.sesiones.abierta); assertTrue(x.historial.isEmpty()); assertEquals(listOf("hallado Emulador", "dejado Emulador"), x.dicho); assertEquals(0, x.terminadas)
    }

    /** Sin el servicio de AYN solo se sabe si se ha abierto desde Bisel. */
    @Test fun sinPreguntarValeLoQueSeAcabaDeAbrir() = probar {
        val x = Bisel(this); x.sesiones.alVolver(0); x.sesiones.alVolver(2); hilo.pasar(1_000); x.sesiones.alSalir(0); x.sesiones.buscar(0, "com.otro"); hilo.pasar(1_500); assertNotNull(x.sesiones.abierta)
        val y = Bisel(this); y.acompana(); hilo.pasar(minuto); assertNull(y.sesiones.abierta)
        val z = Bisel(this); z.acompana("com.navegador"); hilo.pasar(minuto); assertNull(z.sesiones.abierta)
    }

    /** Un emulador con dos pantallas ocupa las dos, o solo la pequeña al volver a Bisel: no se le quita ninguna. */
    @Test fun loQueUsaLasDosPantallasNoSeToca() = probar {
        delante = "com.falso"; val x = Bisel(this); x.sesiones.alVolver(0); x.sesiones.alVolver(2); hilo.pasar(1_000)
        x.sesiones.alSalir(0); x.sesiones.alSalir(2); x.sesiones.buscar(0); hilo.pasar(minuto); assertNull(x.sesiones.abierta)
        x.sesiones.alVolver(0); x.sesiones.buscar(2); hilo.pasar(minuto); assertNull(x.sesiones.abierta); assertEquals(emptyList(), x.dicho)
    }

    /** Se escribe algo abajo: no se le cambia la pantalla a nadie. Y si se vuelve antes de mirar, tampoco. */
    @Test fun soloCuandoNoMolesta() = probar {
        delante = "com.otro"; atiende = false; val x = Bisel(this); x.acompana(); hilo.pasar(1_500); assertNull(x.sesiones.abierta)
        atiende = true; hilo.pasar(2_000); assertNotNull(x.sesiones.abierta)
        val y = Bisel(this); y.acompana(); hilo.pasar(500); y.sesiones.alVolver(0); hilo.pasar(minuto); assertNull(y.sesiones.abierta)
    }

    @Test fun siNoArrancaSeDice() = probar {
        val x = Bisel(this); x.pedir(a); hilo.pasar(10); x.sesiones.alSalir(0); hilo.pasar(500); x.sesiones.alVolver(0); hilo.pasar(3_000); assertEquals("no arranca", x.dicho.last()); assertNull(x.sesiones.quedado)
        val y = Bisel(this).also { it.jugar(a) }; y.sesiones.alVolver(0); hilo.pasar(2_000); assertFalse("no arranca" in y.dicho)
    }
}
