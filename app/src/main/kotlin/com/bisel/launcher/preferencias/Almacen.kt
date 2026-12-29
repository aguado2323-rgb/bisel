package com.bisel.launcher.preferencias

import android.content.Context
import android.content.SharedPreferences
import com.bisel.launcher.Ajustes
import com.bisel.nucleo.Archivos
import com.bisel.nucleo.Diario
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.encodeToString

/** Los archivos de Android en los que Bisel guarda lo suyo. Aquí se sabe cómo se escriben, y en ningún otro sitio. */
class Almacen(
    private val prefs: SharedPreferences,
    /** No entra en las copias de Android: así se nota que los ajustes han llegado de otra consola. */
    private val aparte: SharedPreferences,
    private val archivoDiario: File,
    ambito: CoroutineScope = CoroutineScope(SupervisorJob())
) : DiscoAjustes {
    constructor(contexto: Context) : this(
        contexto.getSharedPreferences("bisel", Context.MODE_PRIVATE), contexto.getSharedPreferences("consola", Context.MODE_PRIVATE), File(contexto.filesDir, "diario.json")
    )

    /** Identifica esta consola en los archivos de ajustes. */
    val consola: String by lazy { aparte.getString("id", null) ?: UUID.randomUUID().toString().also { aparte.edit().putString("id", it).apply() } }

    val marcas = Marcas(prefs, aparte)

    /** Había ajustes y no se han podido leer. */
    var perdidos = false
        private set

    override fun leer(): Ajustes = prefs.getString("ajustes", null)?.let { t ->
        runCatching { Ajustes.leer(t) }.onFailure { perdidos = true; prefs.edit().putString("ajustes_rotos", t).apply() }.getOrNull()
    }?.let { a -> val suya = prefs.getString("consola", null) ?: consola; if (suya == consola) a else a.deOtraConsola(suya) } ?: Ajustes()

    /** Los ajustes no se han podido guardar. Se seguirá intentando. */
    @Volatile var alFallar: () -> Unit = {}

    // Un solo hilo para los dos. commit y no apply: dice si ha podido, y Android no detiene la pantalla al salir para esperarlo.
    private val hilo = Dispatchers.IO.limitedParallelism(1)
    private val deAjustes = Escritor<Ajustes>(ambito, hilo, { alFallar() }) { prefs.edit().putString("ajustes", it.texto()).putString("consola", consola).commit() }
    private val deDiario = Escritor<Diario>(ambito, hilo) { d -> Archivos.escribir(archivoDiario) { it.writeText(Ajustes.json.encodeToString(d.dias)) }; true }

    override fun guardar(a: Ajustes, conCalma: Boolean) = deAjustes.poner(a, conCalma)

    override fun urgir() { deAjustes.urgir(); deDiario.urgir() }

    override suspend fun confirmar(plazo: Long): Boolean = deAjustes.confirmar(plazo) && deDiario.confirmar(plazo)

    fun leerDiario(): Diario = Diario(runCatching { Ajustes.json.decodeFromString<Map<String, Map<String, Int>>>(archivoDiario.readText()) }.getOrDefault(emptyMap()))

    fun guardarDiario(d: Diario) = deDiario.poner(d)
}

/** Por dónde iba Bisel la vez anterior. No son ajustes: no se copian, no se comparten y perderlas solo repite un aviso. */
class Marcas(private val prefs: SharedPreferences, private val aparte: SharedPreferences) {
    /** Número de encendido de la consola en el que ya se vio el vídeo de bienvenida. */
    var arranque: Int
        get() = prefs.getInt("arranque", -1)
        set(v) = prefs.edit().putInt("arranque", v).apply()

    /** Última vez que se miró si hay versiones nuevas de las apps. */
    var revisado: Long
        get() = prefs.getLong("revisado", 0)
        set(v) = prefs.edit().putLong("revisado", v).apply()

    /** Última vez que se miró si hay un Bisel nuevo, la versión que ya se ha ofrecido y la que se abrió la vez anterior. */
    var biselRevisado: Long
        get() = prefs.getLong("biselRevisado", 0)
        set(v) = prefs.edit().putLong("biselRevisado", v).apply()
    var ofrecida: String
        get() = prefs.getString("ofrecida", "") ?: ""
        set(v) = prefs.edit().putString("ofrecida", v).apply()
    /** Las apps marcadas para instalar. Al dar permiso para instalar, Android puede cerrar Bisel: siguen marcadas. */
    var porInstalar: Set<String>
        get() = aparte.getStringSet("porInstalar", null)?.toSet() ?: emptySet()
        set(v) = aparte.edit().putStringSet("porInstalar", v).apply()
    /** Ya se ha dicho si se usan PC, streaming y PS5. Hasta entonces, la configuración inicial propone lo que ve. */
    var usosDichos: Boolean
        get() = aparte.getBoolean("usosDichos", false)
        set(v) = aparte.edit().putBoolean("usosDichos", v).apply()
    var version: String
        get() = aparte.getString("version", "") ?: ""
        set(v) = aparte.edit().putString("version", v).apply()
}
