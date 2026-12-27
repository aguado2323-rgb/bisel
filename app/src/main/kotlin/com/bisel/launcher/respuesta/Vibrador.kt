package com.bisel.launcher.respuesta

import android.content.Context
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.bisel.nucleo.respuesta.Capacidades
import com.bisel.nucleo.respuesta.Efecto
import com.bisel.nucleo.respuesta.Primitiva
import com.bisel.nucleo.respuesta.Vibracion

/** Pregunta al motor de la consola qué sabe hacer y le pide lo que decide el Pulsador. Si algo falla, no vibra. */
class Vibrador(contexto: Context) {
    private val motor: Vibrator? = runCatching { contexto.getSystemService(VibratorManager::class.java)?.defaultVibrator }.getOrNull()

    /** Son varias preguntas a Android: la primera vez se hacen fuera del hilo que dibuja. */
    val capacidades: Capacidades by lazy { runCatching {
        val m = motor?.takeIf { it.hasVibrator() } ?: return@runCatching Capacidades(false)
        val efectos = m.areEffectsSupported(*EFECTOS.values.toIntArray())
        val primitivas = m.arePrimitivesSupported(*PRIMITIVAS.values.toIntArray())
        Capacidades(
            true, m.hasAmplitudeControl(),
            EFECTOS.keys.filterIndexed { i, _ -> efectos[i] == Vibrator.VIBRATION_EFFECT_SUPPORT_YES }.toSet(),
            PRIMITIVAS.keys.filterIndexed { i, _ -> primitivas[i] }.toSet()
        )
    }.getOrDefault(Capacidades(false)) }

    fun vibra(v: Vibracion) {
        val e = when (v) {
            is Vibracion.DeSerie -> VibrationEffect.createPredefined(EFECTOS.getValue(v.efecto))
            is Vibracion.Compuesta -> VibrationEffect.startComposition().apply { repeat(v.veces) { addPrimitive(PRIMITIVAS.getValue(v.primitiva), v.fuerza, if (it == 0) 0 else v.pausa) } }.compose()
            is Vibracion.Onda -> v.tiempos.toLongArray().let { t ->
                val a = v.amplitud
                if (a == null) VibrationEffect.createWaveform(t, -1) else VibrationEffect.createWaveform(t, IntArray(t.size) { if (it % 2 == 1) a else 0 }, -1)
            }
        }
        // Como respuesta a un toque: si en Android está quitada, aquí tampoco vibra.
        runCatching { motor?.vibrate(e, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH)) }
    }

    fun calla() { runCatching { motor?.cancel() } }

    private companion object {
        val EFECTOS = linkedMapOf(Efecto.TIC to VibrationEffect.EFFECT_TICK, Efecto.CLIC to VibrationEffect.EFFECT_CLICK, Efecto.DOBLE to VibrationEffect.EFFECT_DOUBLE_CLICK, Efecto.PESADO to VibrationEffect.EFFECT_HEAVY_CLICK)
        val PRIMITIVAS = linkedMapOf(Primitiva.ROCE to VibrationEffect.Composition.PRIMITIVE_LOW_TICK, Primitiva.TIC to VibrationEffect.Composition.PRIMITIVE_TICK, Primitiva.CLIC to VibrationEffect.Composition.PRIMITIVE_CLICK)
    }
}
