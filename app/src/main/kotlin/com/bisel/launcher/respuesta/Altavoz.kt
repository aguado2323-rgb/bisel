package com.bisel.launcher.respuesta

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.bisel.launcher.R
import com.bisel.nucleo.respuesta.Sonido
import com.bisel.nucleo.respuesta.Voz
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor

/** Hace sonar lo que decide el Mezclador. Las muestras se cargan en [aparte], nunca en el hilo que dibuja, y hasta que una no está lista no suena. */
class Altavoz(private val contexto: Context, private val aparte: Executor) {
    private val sonidos = SoundPool.Builder().setMaxStreams(VOCES)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
    private val deBisel = ConcurrentHashMap<Sonido, Int>()
    private val propios = ConcurrentHashMap<String, Int>()
    private val listos = ConcurrentHashMap.newKeySet<Int>()

    /** Las últimas voces que han empezado. Como suena y calla, solo se toca desde un hilo. */
    private val suenan = ArrayDeque<Int>()

    /** Los nombres de los sonidos importados que hay. */
    val importados: Set<String> get() = propios.keys

    init {
        sonidos.setOnLoadCompleteListener { _, id, fallo -> if (fallo == 0) listos += id }
        aparte.execute { ARCHIVOS.forEach { (s, r) -> runCatching { sonidos.load(contexto, r, 1) }.getOrNull()?.takeIf { it != 0 }?.let { deBisel[s] = it } } }
    }

    /** Vuelve a leer los importados de [carpeta]. Solo cuentan los de [nombres]. */
    fun leerImportados(carpeta: File, nombres: Set<String>) = aparte.execute {
        propios.values.toList().also { propios.clear() }.forEach { listos -= it; sonidos.unload(it) }
        carpeta.listFiles()?.forEach { f -> val n = f.nameWithoutExtension; if (n in nombres) runCatching { sonidos.load(f.path, 1) }.getOrNull()?.takeIf { it != 0 }?.let { propios[n] = it } }
    }

    fun suena(v: Voz) {
        // Si el importado no se ha podido leer, suena el de Bisel.
        val id = v.propio?.let(propios::get)?.takeIf { it in listos } ?: deBisel[v.sonido]?.takeIf { it in listos } ?: return
        val voz = sonidos.play(id, v.ganancia, v.ganancia, if (v.sonido == Sonido.RAPIDO || v.sonido.name.startsWith("MOVER")) 0 else 1, 0, 1f)
        if (voz != 0) { suenan += voz; if (suenan.size > VOCES) suenan.removeFirst() }
    }

    /** Corta en el acto lo que esté sonando: al bajar el volumen a cero no queda nada. */
    fun calla() { suenan.forEach(sonidos::stop); suenan.clear() }

    fun suelta() = sonidos.release()

    private companion object {
        const val VOCES = 4
        // Por su nombre de R: buscados por texto, el compilador los daría por no usados y no irían en la app.
        val ARCHIVOS = mapOf(
            Sonido.MOVER_1 to R.raw.ui_mover_1, Sonido.MOVER_2 to R.raw.ui_mover_2, Sonido.MOVER_3 to R.raw.ui_mover_3, Sonido.RAPIDO to R.raw.ui_rapido,
            Sonido.SECCION to R.raw.ui_seccion, Sonido.ACEPTAR to R.raw.ui_aceptar, Sonido.VOLVER to R.raw.ui_volver, Sonido.ABRIR_MENU to R.raw.ui_abrir_menu,
            Sonido.CERRAR_MENU to R.raw.ui_cerrar_menu, Sonido.ACTIVAR to R.raw.ui_activar, Sonido.DESACTIVAR to R.raw.ui_desactivar, Sonido.FAVORITO to R.raw.ui_favorito,
            Sonido.TOPE to R.raw.ui_tope, Sonido.ERROR to R.raw.ui_error, Sonido.COMPLETADO to R.raw.ui_completado, Sonido.LANZAR to R.raw.ui_lanzar, Sonido.BIENVENIDA to R.raw.ui_bienvenida
        )
    }
}
