package com.bisel.nucleo.respuesta

import com.bisel.nucleo.respuesta.Accion.*
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ContratoTest {
    private var hora = 0L
    private val vistos = mutableListOf<Suceso>()
    private val emisor = Emisor({ hora }, vistos::add)

    @Test fun unaPulsacionDaUnaSolaRespuestaYEsLaMasConcreta() {
        emisor.pulsacion { emisor.emite(ACEPTAR); emisor.emite(FAVORITO) }
        assertEquals(listOf(Suceso(FAVORITO, 0)), vistos)
        hora = 500
        emisor.pulsacion { emisor.emite(FAVORITO); emisor.emite(ACEPTAR) }
        assertEquals(Suceso(FAVORITO, 500), vistos.last())
        assertEquals(2, vistos.size)
    }

    @Test fun laRespuestaLlevaLaHoraDeLaPulsacion() {
        emisor.pulsacion(40) { hora = 90; emisor.emite(LANZAR) }
        assertEquals(40, vistos.single().cuando)
    }

    @Test fun unaPulsacionDentroDeOtraNoRespondeDosVeces() {
        emisor.pulsacion { emisor.emite(ACEPTAR); emisor.pulsacion { emisor.emite(ABRIR_MENU) } }
        assertEquals(listOf(ABRIR_MENU), vistos.map { it.accion })
    }

    @Test fun unaOrdenQueFallaNoSeQuedaConLoSuyo() {
        runCatching { emisor.pulsacion { error("roto") } }
        assertTrue(vistos.isEmpty())
        emisor.emite(MOVER)
        assertEquals(listOf(MOVER), vistos.map { it.accion })
    }

    @Test fun loMismoDesdeLasDosPantallasCuentaUnaVez() {
        emisor.emite(MOVER); emisor.emite(MOVER)
        assertEquals(1, vistos.size)
        hora = 45; emisor.emite(MOVER)
        assertEquals(2, vistos.size)
    }

    /** Posición y velocidad de un muelle de Compose (masa 1) a los [ms], con el destino en cero. */
    private fun muelle(m: Muelle, x0: Double, v0: Double, ms: Double): Pair<Double, Double> {
        val z = m.amortiguacion.toDouble(); val w = sqrt(m.rigidez.toDouble()); val t = ms / 1000
        if (z >= 1) { val b = v0 + w * x0; val e = exp(-w * t); return (x0 + b * t) * e to (b - w * (x0 + b * t)) * e }
        val d = w * sqrt(1 - z * z); val b = (v0 + z * w * x0) / d; val e = exp(-z * w * t)
        val x = e * (x0 * cos(d * t) + b * sin(d * t))
        return x to -z * w * x + e * d * (b * cos(d * t) - x0 * sin(d * t))
    }

    @Test fun elMuelleSePosaEnSuTiempo() {
        for (ms in listOf(65, 120, 190, 210)) for (z in listOf(.7f, .9f, 1f)) {
            val m = Muelle(ms, z)
            for (t in ms..ms * 3) assertTrue(abs(muelle(m, 1.0, 0.0, t.toDouble()).first) <= .0101, "$m a los $t")
            assertTrue(abs(muelle(m, 1.0, 0.0, ms / 4.0).first) > .05, "$m no puede llegar de golpe")
        }
    }

    @Test fun alInvertirNoDaSaltos() {
        val m = Movimientos(220).foco()
        val (x, v) = muelle(m, 1.0, 0.0, 60.0)
        // El destino pasa a ser el otro lado: un instante después sigue donde estaba y casi a la misma velocidad.
        val (x2, v2) = muelle(m, x - 1.0, v, .1)
        assertEquals(x - 1.0, x2, .01)
        assertEquals(v, v2, abs(v) * .1)
    }

    @Test fun losRitmos() {
        assertEquals(listOf(190, 120, 65), Paso.entries.map { Movimientos(220).foco(it).asienta })
        assertEquals(listOf(140, 120, 65), Paso.entries.map { Movimientos(220).focoSale(it).asienta })
        val quieto = Movimientos(0)
        assertTrue(quieto.quieto && Paso.entries.all { quieto.foco(it).salta && quieto.focoSale(it).salta })
        assertEquals(listOf(0, 0, 0, 0, 0, 0), quieto.run { listOf(seccion, arte, panelEntra, panelSale, interruptor, presion) })
        // Con las animaciones lentas, lo que responde al mando sigue siendo rápido.
        Movimientos(420).run { assertTrue(foco().asienta <= 210 && presion <= 60 && foco(Paso.MANTENIDA).asienta <= 65) }
        Movimientos(220).run { assertTrue(seccion in 280..340 && foco().asienta in 170..210) }
    }

    @Test fun corriendoSeAgrandaMenos() {
        assertEquals(listOf(1.05f, 1.02f, 1f), Paso.entries.map { Movimientos.escala(1.05f, it) })
        assertEquals(1f, Movimientos.escala(1f, Paso.RAFAGA))
        assertFalse(Movimientos.escala(1.01f, Paso.RAFAGA) > 1.01f)
    }
}
