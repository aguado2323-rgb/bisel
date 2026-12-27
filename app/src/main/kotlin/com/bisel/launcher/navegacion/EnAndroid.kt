package com.bisel.launcher.navegacion

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent

object RelojAndroid : Reloj {
    private val hilo = Handler(Looper.getMainLooper())
    override fun ahora() = SystemClock.uptimeMillis()
    override fun programar(espera: Long, que: () -> Unit): () -> Unit { val r = Runnable(que); hilo.postDelayed(r, espera); return { hilo.removeCallbacks(r) } }
}

fun KeyEvent.pulsada() = Pulsada(
    keyCode, action == KeyEvent.ACTION_DOWN, repeatCount, isLongPress, isCanceled, unicodeChar, isCtrlPressed,
    KeyEvent.isGamepadButton(keyCode), device?.sources?.and(InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
)

/**
 * El stick izquierdo lo convierte Android en cruceta; el derecho y los gatillos llegan aquí. Según el mando, el derecho es
 * Z y RZ, o RX y RY con los gatillos en Z y RZ. Nulo si no es de un mando.
 */
fun MotionEvent.ejes(): Ejes? {
    if (!isFromSource(InputDevice.SOURCE_JOYSTICK) || action != MotionEvent.ACTION_MOVE) return null
    fun hay(eje: Int) = device?.getMotionRange(eje, InputDevice.SOURCE_JOYSTICK) != null
    val gatillos = hay(MotionEvent.AXIS_LTRIGGER) || hay(MotionEvent.AXIS_BRAKE)
    val enRx = !gatillos && hay(MotionEvent.AXIS_RX) && hay(MotionEvent.AXIS_RY)
    return Ejes(
        if (enRx) getAxisValue(MotionEvent.AXIS_Z) else maxOf(getAxisValue(MotionEvent.AXIS_LTRIGGER), getAxisValue(MotionEvent.AXIS_BRAKE)),
        if (enRx) getAxisValue(MotionEvent.AXIS_RZ) else maxOf(getAxisValue(MotionEvent.AXIS_RTRIGGER), getAxisValue(MotionEvent.AXIS_GAS)),
        getAxisValue(if (enRx) MotionEvent.AXIS_RX else MotionEvent.AXIS_Z), getAxisValue(if (enRx) MotionEvent.AXIS_RY else MotionEvent.AXIS_RZ)
    )
}
