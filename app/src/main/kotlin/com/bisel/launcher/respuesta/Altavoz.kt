package com.bisel.launcher.respuesta

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.SoundPool
import com.bisel.launcher.R
import com.bisel.nucleo.respuesta.Carga
import com.bisel.nucleo.respuesta.Identidad
import com.bisel.nucleo.respuesta.Origen
import com.bisel.nucleo.respuesta.Sonido
import com.bisel.nucleo.respuesta.Voz
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor

/**
 * Hace sonar lo que decide el Mezclador. Las muestras se cargan en [aparte], nunca en el hilo que dibuja, y hasta que una no
 * está lista no suena. [alFallar] recibe lo que no se ha podido cargar.
 */
class Altavoz(private val contexto: Context, private val aparte: Executor, private val alFallar: (String) -> Unit) {
    // Con el volumen multimedia, el que mueven los botones de la consola. Como sonido del sistema iría con el del timbre, que en una
    // consola suele estar a cero o en silencio sin que se vea.
    private val salida = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    private val sonidos = SoundPool.Builder().setMaxStreams(VOCES).setAudioAttributes(salida).build()
    private val signature = ConcurrentHashMap<Sonido, Int>()
    private val propios = ConcurrentHashMap<String, Int>()
    private val antiguos = ConcurrentHashMap<Boolean, Int>()
    private val cargas = ConcurrentHashMap<Int, Carga>()

    /** Las últimas voces que han empezado. Como suena y calla, solo se toca desde un hilo. */
    private val suenan = ArrayDeque<Int>()

    /** Si Android se negó a empezar la última voz. */
    private var negada = false

    /** Los nombres de los sonidos importados que hay. */
    val importados: Set<String> get() = propios.keys

    init {
        sonidos.setOnLoadCompleteListener { _, id, fallo ->
            cargas[id] = if (fallo == 0) Carga.LISTA else Carga.FALLIDA
            if (fallo != 0) alFallar(propios.entries.firstOrNull { it.value == id }?.key ?: signature.entries.firstOrNull { it.value == id }?.key?.name ?: "$id")
        }
    }

    /** Carga solo el de la bienvenida, que es el único que puede sonar antes que [preparar]. */
    fun prepararBienvenida() = aparte.execute { cargaDeBisel(Sonido.BIENVENIDA) }

    /** Carga los de Bisel. Va después de [leerImportados], para que al arrancar no suene uno que está sustituido. */
    fun preparar() = aparte.execute {
        ARCHIVOS.keys.forEach { if (!signature.containsKey(it)) cargaDeBisel(it) }
        antiguos[false] = carga("mover") { sonidos.load(contexto, R.raw.mover, 1) }
        antiguos[true] = carga("aceptar") { sonidos.load(contexto, R.raw.aceptar, 1) }
    }

    /** Vuelve a leer los importados de [carpeta]. Solo cuentan los de [nombres]. */
    fun leerImportados(carpeta: File, nombres: Set<String>) = aparte.execute {
        propios.values.toList().also { propios.clear() }.forEach { cargas -= it; sonidos.unload(it) }
        carpeta.listFiles()?.forEach { f -> val n = f.nameWithoutExtension; if (n in nombres) carga(n) { sonidos.load(f.path, 1) }.let { if (it != NINGUNA) propios[n] = it } }
    }

    private fun cargaDeBisel(s: Sonido) { signature[s] = carga(s.name) { sonidos.load(contexto, ARCHIVOS.getValue(s), 1) } }

    private fun carga(que: String, abre: () -> Int): Int {
        val id = runCatching(abre).getOrDefault(0)
        if (id == 0) { alFallar(que); return NINGUNA }
        // El aviso de que está lista puede haber llegado ya.
        cargas.putIfAbsent(id, Carga.PENDIENTE)
        return id
    }

    private fun carga(id: Int?): Carga = when (id) { null -> Carga.PENDIENTE; NINGUNA -> Carga.FALLIDA; else -> cargas[id] ?: Carga.PENDIENTE }

    /** Si el sonido de Bisel no se ha podido cargar. Mientras se está cargando, no. */
    fun falta(s: Sonido): Boolean = carga(signature[s]) == Carga.FALLIDA

    /** Dice de dónde ha salido lo que se oye. */
    fun suena(v: Voz): Origen {
        val propio = v.propio?.let(propios::get)
        val origen = Identidad.resuelve(if (propio == null) Carga.FALTA else carga(propio), carga(signature[v.sonido]))
        when (origen) {
            Origen.IMPORTADO -> toca(propio!!, v, v.ganancia, 1f)
            Origen.SIGNATURE -> toca(signature.getValue(v.sonido), v, v.ganancia, 1f)
            Origen.RESPALDO -> Identidad.respaldo(v.sonido)?.let { r -> antiguos[r.acepta]?.takeIf { carga(it) == Carga.LISTA }?.let { toca(it, v, v.ganancia * r.fuerza, r.altura) } }
            Origen.NADA -> Unit
        }
        return origen
    }

    private fun toca(id: Int, v: Voz, ganancia: Float, altura: Float) {
        val voz = sonidos.play(id, ganancia, ganancia, if (v.sonido == Sonido.RAPIDO || v.sonido.name.startsWith("MOVER")) 0 else 1, 0, altura)
        negada = voz == 0
        if (voz != 0) { suenan += voz; if (suenan.size > VOCES) suenan.removeFirst() }
    }

    /**
     * Por dónde sale lo que se oye, o por qué no se oye nada. Bisel no puede saber si suena de verdad: esto lo aclara en la consola.
     * [abajo]: el volumen de la segunda pantalla, si la consola lo lleva aparte.
     */
    fun comoSuena(abajo: Int?): String {
        val audio = contexto.getSystemService(AudioManager::class.java)
        val volumen = audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val por = runCatching { audio.getAudioDevicesForAttributes(salida).firstOrNull() }.getOrNull()
        return when {
            volumen == 0 || audio.isStreamMute(AudioManager.STREAM_MUSIC) -> "El volumen multimedia está a cero"
            abajo == 0 -> "El volumen de la pantalla de abajo está a cero"
            ARCHIVOS.keys.all(::falta) -> "No se han podido cargar los sonidos"
            negada -> "Android no deja sonar a Bisel"
            else -> "Los sonidos salen por ${when (por?.type) { null, AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE -> "el altavoz"; AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_USB_HEADSET -> "los auriculares"; else -> por.productName }}, con el volumen multimedia al $volumen %" + if (abajo == null) "" else "\nEl de la pantalla de abajo está al $abajo %"
        }
    }

    /** Corta en el acto lo que esté sonando: al bajar el volumen a cero no queda nada. */
    fun calla() { suenan.forEach(sonidos::stop); suenan.clear() }

    fun suelta() = sonidos.release()

    private companion object {
        const val VOCES = 4
        const val NINGUNA = -1
        // Por su nombre de R: buscados por texto, el compilador los daría por no usados y no irían en la app.
        val ARCHIVOS = mapOf(
            Sonido.MOVER_1 to R.raw.ui_mover_1, Sonido.MOVER_2 to R.raw.ui_mover_2, Sonido.MOVER_3 to R.raw.ui_mover_3, Sonido.RAPIDO to R.raw.ui_rapido,
            Sonido.SECCION to R.raw.ui_seccion, Sonido.ACEPTAR to R.raw.ui_aceptar, Sonido.VOLVER to R.raw.ui_volver, Sonido.ABRIR_MENU to R.raw.ui_abrir_menu,
            Sonido.CERRAR_MENU to R.raw.ui_cerrar_menu, Sonido.ACTIVAR to R.raw.ui_activar, Sonido.DESACTIVAR to R.raw.ui_desactivar, Sonido.FAVORITO to R.raw.ui_favorito,
            Sonido.TOPE to R.raw.ui_tope, Sonido.ERROR to R.raw.ui_error, Sonido.COMPLETADO to R.raw.ui_completado, Sonido.LANZAR to R.raw.ui_lanzar, Sonido.BIENVENIDA to R.raw.ui_bienvenida
        )
    }
}
