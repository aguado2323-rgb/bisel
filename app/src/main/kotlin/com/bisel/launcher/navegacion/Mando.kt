package com.bisel.launcher.navegacion

import android.view.KeyEvent
import com.bisel.launcher.Boton
import com.bisel.launcher.Vista
import com.bisel.nucleo.Direccion
import com.bisel.nucleo.Mantenida
import com.bisel.nucleo.Repeticion

/** Una tecla, como la cuenta Android. */
class Pulsada(
    val codigo: Int, val baja: Boolean, val repeticion: Int = 0, val larga: Boolean = false, val cancelada: Boolean = false,
    /** Lo que escribiría un teclado. */ val letra: Int = 0, val conCtrl: Boolean = false,
    /** Es un botón de mando. */ val deMando: Boolean = false, /** La manda un mando, aunque la tecla sea de teclado. */ val porMando: Boolean = false
) {
    val primera: Boolean get() = baja && repeticion == 0
}

/** Los gatillos, de 0 a 1, y el stick derecho, de -1 a 1. */
class Ejes(val l2: Float, val r2: Float, val x: Float, val y: Float)

/** A quien manda el mando. */
interface Mandado {
    val vista: Vista
    /** Hay una pregunta o el menú rápido delante. */
    val tapado: Boolean
    val rapido: Boolean
    /** Se está abriendo un juego. */
    val ocupado: Boolean
    /** Se ve el vídeo de bienvenida. */
    var video: Boolean
    /** Hay otra pantalla con la que cambiar, y se puede. */
    val puedeCambiar: Boolean
    /** A y B, al revés. */
    val cambiados: Boolean
    val enTeclas: Boolean

    /** Lo que haría Start mantenido, y sobre qué. Nulo si nada. */
    fun queMantiene(): Any?
    fun pulsar(b: Boton)
    fun mover(d: Direccion, repetida: Boolean = false)
    fun saltar(paso: Int, repetida: Boolean = false)
    fun saltarLetra(paso: Int, repetida: Boolean = false)
    /** Se ha soltado lo que se estaba repitiendo, o ya no se sabe si sigue apretado. */
    fun soltado()
    fun cambiarConStick()
    fun teclear(t: String)
    fun borrar()
    fun terminarEscritura()
}

/** La hora y los avisos para dentro de un rato. */
interface Reloj {
    fun ahora(): Long
    /** Devuelve cómo anularlo. */
    fun programar(espera: Long, que: () -> Unit): () -> Unit
}

/** Traduce los botones de la consola a órdenes. Funciona igual desde cualquiera de las dos pantallas. Qué hace cada botón lo dice quien recibe. */
class Mando(private val quien: Mandado, private val reloj: Reloj) {
    // Lo que se mantiene pulsado se repite con reloj propio: el de Android va a 20 por segundo desde el principio.

    /** Lo que está pulsado, para dejar de repetir al soltarlo o al cambiar de sitio. */
    private var pulsado = 0
    private var turno = 0

    private fun repetir(que: Int, tipo: () -> Repeticion.Tipo, paso: (Boolean) -> Unit) {
        val mio = ++turno
        pulsado = que
        val desde = reloj.ahora()
        paso(false)
        val vista = quien.vista
        val encima = quien.tapado
        fun otra() {
            // Si el paso ha llevado a otra vista, no se sigue corriendo por ella sin querer.
            if (turno != mio || pulsado != que || quien.vista != vista || quien.tapado != encima || quien.ocupado) return
            paso(true)
            reloj.programar(Repeticion.espera(reloj.ahora() - desde, tipo()), ::otra)
        }
        reloj.programar(Repeticion.espera(0, tipo()), ::otra)
    }

    fun soltar(que: Int = pulsado) { if (que == pulsado && que != 0) { pulsado = 0; turno++; quien.soltado() } }

    /** Bisel deja de recibir los botones: lo que estuviera apretado ya no se sabe cómo acaba. */
    fun perderFoco() { olvidarStart(); soltar() }

    private fun tipo(d: Direccion): Repeticion.Tipo = when {
        quien.vista == Vista.Escribir || quien.vista == Vista.Buscar -> Repeticion.Tipo.TECLADO
        (d == Direccion.IZQUIERDA || d == Direccion.DERECHA) && (quien.vista is Vista.Lista || quien.rapido) -> Repeticion.Tipo.VALOR
        else -> Repeticion.Tipo.LISTA
    }

    // Gatillos y stick derecho

    /** Última vez que L2 o R2 llegaron como botón: hay mandos que los mandan además como eje. */
    private var gatilloPulsado = -1_000L
    private var izquierdo = false
    private var derecho = false
    private var stick = 0

    fun ejes(e: Ejes) {
        if (quien.video) return
        val porEje = reloj.ahora() - gatilloPulsado > 400
        if (e.l2 > .6f && !izquierdo) { izquierdo = true; if (porEje) boton(Boton.L2, KeyEvent.KEYCODE_BUTTON_L2) } else if (e.l2 < .4f && izquierdo) { izquierdo = false; soltar(KeyEvent.KEYCODE_BUTTON_L2) }
        if (e.r2 > .6f && !derecho) { derecho = true; if (porEje) boton(Boton.R2, KeyEvent.KEYCODE_BUTTON_R2) } else if (e.r2 < .4f && derecho) { derecho = false; soltar(KeyEvent.KEYCODE_BUTTON_R2) }
        val x = kotlin.math.abs(e.x)
        val y = kotlin.math.abs(e.y)
        val nuevo = when { x < .6f && y < .6f -> 0; y >= x -> if (e.y > 0) 1 else 2; e.x > 0 -> 3; else -> 4 }
        if (nuevo == stick) return
        stick = nuevo
        if (nuevo == 0) return soltar(-1)
        repetir(-1, { Repeticion.Tipo.VALOR }) { otra -> when (nuevo) { 1 -> quien.saltar(1, otra); 2 -> quien.saltar(-1, otra); 3 -> quien.saltarLetra(1, otra); else -> quien.saltarLetra(-1, otra) } }
    }

    /** L2, R2 y Borrar siguen mientras se mantienen; lo demás, una vez por pulsación. */
    private fun boton(b: Boton, tecla: Int) {
        val borrando = b == Boton.X && (quien.vista == Vista.Escribir || quien.vista == Vista.Buscar && quien.enTeclas)
        val corriendo = (b == Boton.L2 || b == Boton.R2) && quien.vista is Vista.Carpeta
        if (borrando || corriendo) repetir(tecla, { if (borrando) Repeticion.Tipo.TECLADO else Repeticion.Tipo.VALOR }) { quien.pulsar(b) } else quien.pulsar(b)
    }

    private val direcciones = mapOf(KeyEvent.KEYCODE_DPAD_UP to Direccion.ARRIBA, KeyEvent.KEYCODE_DPAD_DOWN to Direccion.ABAJO, KeyEvent.KEYCODE_DPAD_LEFT to Direccion.IZQUIERDA, KeyEvent.KEYCODE_DPAD_RIGHT to Direccion.DERECHA)
    private val botones = mapOf(
        KeyEvent.KEYCODE_BUTTON_A to Boton.A, KeyEvent.KEYCODE_DPAD_CENTER to Boton.A, KeyEvent.KEYCODE_ENTER to Boton.A,
        KeyEvent.KEYCODE_BUTTON_B to Boton.B, KeyEvent.KEYCODE_BACK to Boton.B, KeyEvent.KEYCODE_ESCAPE to Boton.B,
        KeyEvent.KEYCODE_BUTTON_X to Boton.X, KeyEvent.KEYCODE_BUTTON_Y to Boton.Y, KeyEvent.KEYCODE_BUTTON_START to Boton.START, KeyEvent.KEYCODE_BUTTON_SELECT to Boton.SELECT,
        KeyEvent.KEYCODE_BUTTON_L1 to Boton.L1, KeyEvent.KEYCODE_BUTTON_R1 to Boton.R1, KeyEvent.KEYCODE_BUTTON_L2 to Boton.L2, KeyEvent.KEYCODE_BUTTON_R2 to Boton.R2
    )

    // Start abre el menú al soltarlo; si se mantiene, juega a lo que estaba elegido al apretarlo.
    private var deStart: Mantenida<*>? = null

    private fun start(e: Pulsada): Boolean {
        if (e.primera) { olvidarStart(); deStart = Mantenida(reloj::programar, quien::queMantiene, { quien.pulsar(Boton.JUGAR) }, { quien.pulsar(Boton.START) }).also { it.aprieta() } }
        else if (e.baja) { if (e.larga) deStart?.cumple() }
        else { deStart?.suelta(e.cancelada); deStart = null }
        return true
    }

    /** Sin el foco, la pulsación ya no se sabe cómo acaba. */
    fun olvidarStart() { deStart?.olvida() }

    /** Verdadero si la tecla era de Bisel. */
    fun tecla(e: Pulsada): Boolean {
        if (e.codigo == KeyEvent.KEYCODE_BUTTON_THUMBR && !quien.video && quien.puedeCambiar) { if (e.primera) quien.cambiarConStick(); return true }
        if (e.codigo == KeyEvent.KEYCODE_BUTTON_START && e.primera && quien.queMantiene() == null) { olvidarStart(); deStart = null }
        else if (e.codigo == KeyEvent.KEYCODE_BUTTON_START && !quien.video && (deStart != null || quien.queMantiene() != null)) return start(e)
        // Otro botón a la vez: ya no se está manteniendo Start sobre lo mismo.
        if (e.primera) olvidarStart()
        if (quien.video) {
            // Cualquier botón salta el vídeo de bienvenida, menos los del volumen.
            if (e.codigo == KeyEvent.KEYCODE_VOLUME_UP || e.codigo == KeyEvent.KEYCODE_VOLUME_DOWN || e.codigo == KeyEvent.KEYCODE_VOLUME_MUTE) return false
            if (e.primera) quien.video = false
            return true
        }
        if (!e.baja) soltar(e.codigo)
        val escribiendo = (quien.vista == Vista.Escribir || quien.vista == Vista.Buscar) && !quien.tapado
        if (escribiendo && !e.deMando) {
            // Un teclado de verdad, por cable o Bluetooth, también vale.
            if (e.codigo == KeyEvent.KEYCODE_DEL) { if (e.baja) quien.borrar(); return true }
            if (e.codigo == KeyEvent.KEYCODE_ENTER && !e.porMando) { if (e.baja) quien.terminarEscritura(); return true }
            if (e.letra >= 32 && !e.conCtrl) { if (e.baja) quien.teclear(String(Character.toChars(e.letra))); return true }
        }
        val codigo = if (!quien.cambiados) e.codigo else when (e.codigo) { KeyEvent.KEYCODE_BUTTON_A -> KeyEvent.KEYCODE_BUTTON_B; KeyEvent.KEYCODE_BUTTON_B -> KeyEvent.KEYCODE_BUTTON_A; else -> e.codigo }
        direcciones[codigo]?.let { d ->
            if (e.primera && !quien.ocupado) repetir(e.codigo, { tipo(d) }) { otra -> quien.mover(d, otra) }
            return true
        }
        botones[codigo]?.let { b ->
            if (b == Boton.L2 || b == Boton.R2) gatilloPulsado = reloj.ahora()
            if (e.primera) boton(b, e.codigo)
            return true
        }
        // Teclado, por si la consola se usa en un soporte: página arriba y abajo.
        if (codigo == KeyEvent.KEYCODE_PAGE_DOWN || codigo == KeyEvent.KEYCODE_PAGE_UP) { if (e.baja) quien.saltar(if (codigo == KeyEvent.KEYCODE_PAGE_DOWN) 1 else -1, e.repeticion > 0); return true }
        // Los que aquí no hacen nada, como los sticks al apretarlos, no se le dejan a Android: los convierte en A y elegiría lo que haya.
        return e.deMando && codigo != KeyEvent.KEYCODE_BUTTON_MODE
    }
}
