package com.bisel.launcher

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.bisel.nucleo.Desplazamiento
import com.bisel.nucleo.Destino
import com.bisel.nucleo.Equipo
import com.bisel.nucleo.Origen
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class Tema(val nombre: String, val lema: String) {
    ESCAPARATE("Escaparate", "El arte del juego manda y se funde con el fondo."),
    VITRINA("Vitrina", "Carátulas grandes sobre fondo liso."),
    CARTEL("Cartel", "El arte entero, como un póster, y listas para elegir."),
    PANORAMICO("Panorámico", "Todo en horizontal, con imágenes anchas."),
    TIPOGRAFICO("Tipográfico", "Sin imágenes: letra enorme y listas.")
}

/** Color de lo que destaca. Cada uno tiene un tono para el negro y otro, más oscuro, para el claro. */
enum class Acento(val nombre: String, val oscuro: Long, val claro: Long) {
    NARANJA("Naranja", 0xFFFF7033, 0xFFB53C06),
    ROJO("Rojo", 0xFFFF5A5F, 0xFFBF2130),
    ROSA("Rosa", 0xFFFF74B1, 0xFFAD2269),
    VIOLETA("Violeta", 0xFFAE92FF, 0xFF6440C9),
    AZUL("Azul", 0xFF62A8FF, 0xFF1B5FBD),
    TURQUESA("Turquesa", 0xFF35D0C0, 0xFF0B7168),
    VERDE("Verde", 0xFF6CD66A, 0xFF25732A),
    AMARILLO("Amarillo", 0xFFFFC83D, 0xFF7E5B00),
    NEUTRO("Sin color", 0xFFF5F5F2, 0xFF131314)
}

enum class Forma(val nombre: String, val proporcion: Float?) {
    CONSOLA("Como la caja original", null), VERTICAL("Vertical", .75f), ALTA("Alta", .667f), CUADRADA("Cuadrada", 1f), ANCHA("Ancha", 1.45f)
}

enum class Esquinas(val nombre: String, val radio: Int) { RECTAS("Rectas", 0), SUAVES("Suaves", 7), REDONDAS("Redondas", 16) }

enum class Fondo(val nombre: String) { LISO("Liso"), VELADO("Arte difuminado") }

enum class OrdenJuegos(val nombre: String) { TITULO("Por título"), RECIENTE("Último jugado"), TIEMPO("Más jugado"), ANO("Por año") }

enum class Ritmo(val nombre: String, val milis: Int) { NORMAL("Normales", 220), RAPIDO("Rápidas", 110), NINGUNO("Sin animaciones", 0) }

enum class Bienvenida(val nombre: String) { SONIDO("Con sonido"), SILENCIO("Sin sonido"), NO("No") }

@Serializable
data class Registro(val ultima: Long, val minutos: Int)

/** Rendimiento y ventilador de las consolas AYN. Nulo: no tocar. */
@Serializable
data class Perfil(val rendimiento: Int? = null, val ventilador: Int? = null)

/** La partida de un juego y en qué punto coincidió con RomM por última vez. */
@Serializable
data class Partida(
    val emulador: String,
    /** Cómo se llama el juego en las carpetas del emulador. */
    val codigo: String,
    /** RetroArch y parecidos: la carpeta en la que está, cuando hay varias con el mismo nombre. */
    val carpeta: String? = null,
    val subida: String? = null, val vista: Long = 0,
    /** Ha cambiado aquí y en el servidor: tiene que elegir el usuario. */
    val conflicto: Boolean = false
)

@Serializable
data class EquipoGuardado(val nombre: String, val ps5: Boolean, val direccion: String, val mac: String = "") {
    val equipo get() = Equipo(nombre, if (ps5) Equipo.Tipo.PS5 else Equipo.Tipo.PC, direccion, mac)
}

@Serializable
data class OrigenGuardado(val nombre: String, val url: String, val tipo: Origen.Tipo, val apk: String? = null, val titulo: String? = null, val preliminares: Boolean = false) {
    val origen get() = Origen(url, tipo, apk, titulo, preliminares)
}

/** Lo que tiene sentido llevar de una consola a otra. */
@Serializable
data class Compartidos(
    val favoritos: Set<String> = emptySet(),
    val historial: Map<String, Registro> = emptyMap(),
    val titulos: Map<String, String> = emptyMap(),
    val ocultos: Set<String> = emptySet()
) {
    companion object {
        /** Mezcla a tres: lo que cada lado ha añadido o quitado desde la última vez que coincidieron. */
        fun mezclar(base: Compartidos, aqui: Compartidos, alli: Compartidos): Compartidos {
            fun conjunto(b: Set<String>, x: Set<String>, y: Set<String>) = (x + y) - (b - x) - (b - y)
            val titulos = (aqui.titulos.keys + alli.titulos.keys).mapNotNull { k ->
                val b = base.titulos[k]; val x = aqui.titulos[k]; val y = alli.titulos[k]
                (if (x != b) x else y)?.let { k to it }
            }.toMap()
            val historial = (aqui.historial.keys + alli.historial.keys).associateWith { k ->
                val b = base.historial[k]?.minutos ?: 0
                val x = aqui.historial[k]; val y = alli.historial[k]
                // Sin un punto en común, dos registros iguales son el mismo y no dos partidas distintas.
                if (k !in base.historial && x == y) x!! else Registro(maxOf(x?.ultima ?: 0, y?.ultima ?: 0), b + maxOf(0, (x?.minutos ?: b) - b) + maxOf(0, (y?.minutos ?: b) - b))
            }
            return Compartidos(conjunto(base.favoritos, aqui.favoritos, alli.favoritos), historial, titulos, conjunto(base.ocultos, aqui.ocultos, alli.ocultos))
        }
    }
}

/** Un archivo de ajustes o de estilo. Lleva escrito lo que es, para no confundir uno con otro. */
@Serializable
data class ArchivoBisel(val bisel: String, val consola: String = "", val ajustes: Ajustes) {
    fun texto(): String = Ajustes.json.encodeToString(this)

    companion object {
        const val AJUSTES = "ajustes"
        const val ESTILO = "estilo"

        fun leer(texto: String, tipo: String): ArchivoBisel? = runCatching { Ajustes.json.decodeFromString<ArchivoBisel>(texto) }.getOrNull()?.takeIf { it.bisel == tipo }
    }
}

/** Todo lo que el usuario puede cambiar, más favoritos e historial. Cero en filas o columnas es automático. */
@Serializable
data class Ajustes(
    // Aspecto
    val tema: Tema = Tema.ESCAPARATE,
    val oscuro: Boolean = true,
    val acento: Acento = Acento.NARANJA,
    val fondo: Fondo = Fondo.LISO,
    val esquinas: Esquinas = Esquinas.SUAVES,
    val letra: Int = 100,
    val ritmo: Ritmo = Ritmo.NORMAL,
    val pistas: Boolean = true,
    val reloj: Boolean = true,
    val bateria: Boolean = true,
    // Distribución
    val columnasJuegos: Int = 0,
    val filasJuegos: Int = 0,
    val columnasConsolas: Int = 0,
    val filasConsolas: Int = 0,
    val desplazamiento: Desplazamiento = Desplazamiento.VERTICAL,
    val forma: Forma = Forma.CONSOLA,
    val titulosVisibles: Boolean = false,
    val rejillaConsola: Map<String, List<Int>> = emptyMap(),
    val ocultas: Set<String> = emptySet(),
    val ordenCategorias: List<String> = emptyList(),
    val ordenJuegos: OrdenJuegos = OrdenJuegos.TITULO,
    val pestanasOcultas: Set<Pestana> = emptySet(),
    // Pantallas y controles
    val dosPantallas: Boolean = true,
    val intercambiar: Boolean = false,
    val botonesCambiados: Boolean = false,
    val sonidos: Boolean = false,
    val vibracion: Boolean = false,
    // Biblioteca
    val raices: List<String> = emptyList(),
    val emuladorConsola: Map<String, String> = emptyMap(),
    val emuladorJuego: Map<String, String> = emptyMap(),
    val destinoJuego: Map<String, Destino> = emptyMap(),
    val perfiles: Map<String, Perfil> = emptyMap(),
    val favoritos: Set<String> = emptySet(),
    val historial: Map<String, Registro> = emptyMap(),
    val titulos: Map<String, String> = emptyMap(),
    val ocultos: Set<String> = emptySet(),
    // Carátulas y datos
    val fuentes: List<String> = listOf("romm", "steamgriddb", "screenscraper", "igdb", "libretro"),
    val fuentesApagadas: Set<String> = emptySet(),
    val caratulasSolas: Boolean = true,
    // RomM y partidas
    val rommSinDescargar: Boolean = true,
    val compartir: Boolean = false,
    val partidasSolas: Boolean = false,
    val partidas: Map<String, Partida> = emptyMap(),
    val carpetaPartidas: Map<String, String> = emptyMap(),
    val protegidas: Boolean = false,
    // Emuladores y apps
    val espera: Int = 0,
    val avisarNovedades: Boolean = true,
    val fijadas: Set<String> = emptySet(),
    val instaladas: Map<String, String> = emptyMap(),
    val importadas: Map<String, OrigenGuardado> = emptyMap(),
    // PC y PS5
    val equipos: List<EquipoGuardado> = emptyList(),
    // Arranque
    val bienvenida: Bienvenida = Bienvenida.SONIDO,
    val asistenteHecho: Boolean = false
) {
    val compartidos get() = Compartidos(favoritos, historial, titulos, ocultos)

    fun conCompartidos(c: Compartidos) = copy(favoritos = c.favoritos, historial = c.historial, titulos = c.titulos, ocultos = c.ocultos)

    /** Ajustes que vienen de otra consola: lo que solo vale allí se queda fuera. */
    fun deOtraConsola() = copy(partidas = emptyMap(), carpetaPartidas = emptyMap(), instaladas = emptyMap(), raices = emptyList())

    /** El aspecto, sin nada personal, para guardarlo o pasárselo a alguien. */
    fun soloAspecto() = Ajustes(
        tema = tema, oscuro = oscuro, acento = acento, fondo = fondo, esquinas = esquinas, letra = letra, ritmo = ritmo, pistas = pistas, reloj = reloj, bateria = bateria,
        columnasJuegos = columnasJuegos, filasJuegos = filasJuegos, columnasConsolas = columnasConsolas, filasConsolas = filasConsolas, desplazamiento = desplazamiento,
        forma = forma, titulosVisibles = titulosVisibles, rejillaConsola = rejillaConsola, ocultas = ocultas, ordenCategorias = ordenCategorias, ordenJuegos = ordenJuegos,
        pestanasOcultas = pestanasOcultas
    )

    fun conAspecto(a: Ajustes) = copy(
        tema = a.tema, oscuro = a.oscuro, acento = a.acento, fondo = a.fondo, esquinas = a.esquinas, letra = a.letra.coerceIn(LETRA), ritmo = a.ritmo, pistas = a.pistas, reloj = a.reloj, bateria = a.bateria,
        columnasJuegos = a.columnasJuegos.coerceIn(0, 10), filasJuegos = a.filasJuegos.coerceIn(0, 10), columnasConsolas = a.columnasConsolas.coerceIn(0, 10), filasConsolas = a.filasConsolas.coerceIn(0, 10),
        desplazamiento = a.desplazamiento, forma = a.forma, titulosVisibles = a.titulosVisibles,
        rejillaConsola = a.rejillaConsola.filterValues { it.size == 2 }.mapValues { r -> r.value.map { it.coerceIn(0, 10) } }, ocultas = a.ocultas, ordenCategorias = a.ordenCategorias,
        ordenJuegos = a.ordenJuegos, pestanasOcultas = a.pestanasOcultas
    )

    companion object {
        val LETRA = 85..115
        val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; encodeDefaults = false }
        fun leer(texto: String): Ajustes = json.decodeFromString(texto)
    }

    fun texto(): String = json.encodeToString(this)
}

class Almacen(contexto: Context) {
    private val prefs = contexto.getSharedPreferences("bisel", Context.MODE_PRIVATE)
    /** No entra en las copias de Android: así se nota que los ajustes han llegado de otra consola. */
    private val aparte = contexto.getSharedPreferences("consola", Context.MODE_PRIVATE)

    /** Identifica esta consola en los archivos de ajustes. */
    val consola: String by lazy { aparte.getString("id", null) ?: java.util.UUID.randomUUID().toString().also { aparte.edit().putString("id", it).apply() } }

    fun leer(): Ajustes = prefs.getString("ajustes", null)?.let { t ->
        runCatching { Ajustes.leer(t) }.onFailure { prefs.edit().putString("ajustes_rotos", t).apply() }.getOrNull()
    }?.let { if (prefs.getString("consola", consola) == consola) it else it.deOtraConsola() } ?: Ajustes()

    fun guardar(a: Ajustes) = prefs.edit().putString("ajustes", a.texto()).putString("consola", consola).apply()

    /** Número de encendido de la consola en el que ya se vio el vídeo de bienvenida. */
    var arranque: Int
        get() = prefs.getInt("arranque", -1)
        set(v) = prefs.edit().putInt("arranque", v).apply()

    var revisado: Long
        get() = prefs.getLong("revisado", 0)
        set(v) = prefs.edit().putLong("revisado", v).apply()
}

/** Claves de las cuentas, cifradas con una llave que no sale del almacén seguro de Android. */
class Secretos(contexto: Context) {
    private val prefs = contexto.getSharedPreferences("secretos", Context.MODE_PRIVATE)

    private fun llave(): SecretKey {
        val almacen = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (almacen.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build()
            )
        }.generateKey()
    }

    /** Para que las pantallas se enteren de que se ha conectado o quitado una cuenta. */
    private var version by mutableIntStateOf(0)
    private val leidas = java.util.concurrent.ConcurrentHashMap<String, String>()

    operator fun get(clave: String): String {
        version
        return leidas.getOrPut(clave) { descifrar(clave) }
    }

    private fun descifrar(clave: String): String = runCatching {
        val (iv, datos) = (prefs.getString(clave, null) ?: return "").split(':').map { Base64.decode(it, Base64.NO_WRAP) }
        String(Cipher.getInstance(MODO).apply { init(Cipher.DECRYPT_MODE, llave(), GCMParameterSpec(128, iv)) }.doFinal(datos))
    }.getOrDefault("")

    operator fun set(clave: String, valor: String) {
        leidas[clave] = valor
        version++
        if (valor.isEmpty()) return prefs.edit().remove(clave).apply()
        val c = Cipher.getInstance(MODO).apply { init(Cipher.ENCRYPT_MODE, llave()) }
        val datos = c.doFinal(valor.toByteArray())
        prefs.edit().putString(clave, Base64.encodeToString(c.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(datos, Base64.NO_WRAP)).apply()
    }

    private companion object {
        const val ALIAS = "bisel"
        const val MODO = "AES/GCM/NoPadding"
    }
}
