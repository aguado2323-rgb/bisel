package com.bisel.launcher

import android.content.Context
import android.os.Environment
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bisel.nucleo.Buscar
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Consulta
import com.bisel.nucleo.CuentaRomm
import com.bisel.nucleo.Datos
import com.bisel.nucleo.Escaner
import com.bisel.nucleo.FalloRed
import com.bisel.nucleo.Fuente
import com.bisel.nucleo.Igdb
import com.bisel.nucleo.Juego
import com.bisel.nucleo.JuegoRomm
import com.bisel.nucleo.Libretro
import com.bisel.nucleo.Progreso
import com.bisel.nucleo.Red
import com.bisel.nucleo.RetroLogros
import com.bisel.nucleo.Romm
import com.bisel.nucleo.ScreenScraper
import com.bisel.nucleo.Steam
import com.bisel.nucleo.SteamGridDb
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

@Serializable
private data class FichaGuardada(
    val t: String? = null, val p: String? = null, val f: String? = null, val r: String? = null, val a: Int? = null, val g: List<String> = emptyList(),
    val e: String? = null, val n: Int? = null, val l: Int? = null, val o: String? = null
) {
    fun datos() = Datos(t, p, f, r, a, g, e, n, l, o)
}

private fun Datos.guardada() = FichaGuardada(titulo, portada, fondo, resumen, ano, generos, empresa, nota, logros, fuente)

@Serializable
private data class RommGuardado(
    val id: Int, val consola: String, val archivo: String, val titulo: String, val tamano: Long, val varios: Boolean, val datos: FichaGuardada, val carpeta: String? = null, val codigo: String? = null
)

@Serializable
private data class JuegoGuardado(val i: String, val t: String, val c: String, val r: String, val d: List<String> = emptyList())

/** Cuentas del usuario. Cada una devuelve nulo si falta algún dato. */
class Cuentas(private val s: Secretos) {
    val romm: Romm? get() = s["romm.url"].takeIf { it.isNotEmpty() }?.let { url -> s["romm.acceso"].takeIf { it.isNotEmpty() }?.let { Romm(CuentaRomm(url, it)) } }
    val logros: RetroLogros? get() = if (s["ra.usuario"].isNotEmpty() && s["ra.clave"].isNotEmpty()) RetroLogros(s["ra.usuario"], s["ra.clave"]) else null

    /** Se conserva entre juegos: cada una nueva pide otro acceso a Twitch. */
    private var igdb: Pair<String, Igdb>? = null

    private fun igdb(cliente: String, secreto: String): Igdb = synchronized(this) {
        igdb?.takeIf { it.first == "$cliente:$secreto" }?.second ?: Igdb(cliente, secreto).also { igdb = "$cliente:$secreto" to it }
    }

    fun fuente(id: String): Fuente? = when (id) {
        "steamgriddb" -> s["sgdb.clave"].takeIf { it.isNotEmpty() }?.let { SteamGridDb(it) }
        "igdb" -> if (s["igdb.id"].isNotEmpty() && s["igdb.secreto"].isNotEmpty()) igdb(s["igdb.id"], s["igdb.secreto"]) else null
        "screenscraper" -> if (s["ss.dev"].isNotEmpty() && s["ss.devclave"].isNotEmpty() && s["ss.usuario"].isNotEmpty()) ScreenScraper(s["ss.dev"], s["ss.devclave"], s["ss.usuario"], s["ss.clave"]) else null
        else -> null
    }
}

/** Datos de los juegos: catálogo de RomM, fichas y carátulas. Se guarda en disco para funcionar sin red. */
class Biblioteca(private val contexto: Context, private val ambito: CoroutineScope, val cuentas: Cuentas) {
    private val carpeta = File(contexto.filesDir, "biblioteca").apply { mkdirs() }
    private val archivoDatos = File(carpeta, "fichas.json")
    private val archivoRomm = File(carpeta, "romm.json")
    private val archivoJuegos = File(carpeta, "juegos.json")
    private var trabajo: Job? = null
    private var guardado: Job? = null

    /** Fichas propias, por identificador de juego. Mandan sobre las de RomM. */
    val fichas = mutableStateMapOf<String, Datos>()
    var romm by mutableStateOf<List<JuegoRomm>>(emptyList())
        private set
    var actividad by mutableStateOf<String?>(null)
        private set

    private val libretro = Libretro { clave, leer ->
        // La lista de cada consola se guarda una semana: son miles de nombres.
        val f = File(contexto.cacheDir, "libretro/" + clave.replace('/', '_'))
        if (f.isFile && System.currentTimeMillis() - f.lastModified() < 7 * 86_400_000L) f.readLines() else leer().also { f.parentFile?.mkdirs(); f.writeText(it.joinToString("\n")) }
    }

    fun cargar() {
        runCatching { Ajustes.json.decodeFromString<Map<String, FichaGuardada>>(archivoDatos.readText()) }.getOrNull()?.let { m -> fichas.putAll(m.mapValues { it.value.datos() }) }
        romm = runCatching { Ajustes.json.decodeFromString<List<RommGuardado>>(archivoRomm.readText()).map { JuegoRomm(it.id, it.consola, it.archivo, it.titulo, it.tamano, it.varios, it.datos.datos(), it.carpeta, it.codigo) } }.getOrDefault(emptyList())
    }

    /** La última biblioteca encontrada, para enseñarla al momento al encender. */
    fun juegosGuardados(): List<Juego> = runCatching { Ajustes.json.decodeFromString<List<JuegoGuardado>>(archivoJuegos.readText()).map { Juego(it.i, it.t, it.c, it.r, it.d) } }.getOrDefault(emptyList())

    fun guardarJuegos(l: List<Juego>) = runCatching { escribir(archivoJuegos, Ajustes.json.encodeToString(l.map { JuegoGuardado(it.id, it.titulo, it.consola, it.ruta, it.discos) })) }

    private fun guardarFichas() {
        guardado?.cancel()
        guardado = ambito.launch {
            delay(800)
            val copia = fichas.toMap()
            withContext(Dispatchers.IO) { runCatching { escribir(archivoDatos, Ajustes.json.encodeToString(copia.mapValues { it.value.guardada() })) } }
        }
    }

    private fun escribir(destino: File, texto: String) {
        val parte = File(destino.path + ".parte")
        parte.writeText(texto)
        parte.renameTo(destino)
    }

    // RomM

    /** El juego del servidor que corresponde a uno local, por nombre de archivo o de carpeta. */
    fun deRomm(j: Juego): JuegoRomm? = j.remoto ?: porArchivo[j.consola + ":" + j.nombreArchivo.lowercase()]
        ?: porArchivo[j.consola + ":" + j.ruta.substringBeforeLast('/').substringAfterLast('/').lowercase()]

    private var porArchivo: Map<String, JuegoRomm> = emptyMap()
        get() {
            if (indexado !== romm) {
                field = buildMap { romm.forEach { r -> r.nombres.forEach { putIfAbsent(r.consola + ":" + it, r) } } }
                indexado = romm
            }
            return field
        }
    private var indexado: List<JuegoRomm>? = null

    /** Los juegos de RomM que no están en la consola, como un juego más. */
    fun remotos(locales: List<Juego>): List<Juego> {
        val tengo = locales.mapNotNullTo(HashSet()) { deRomm(it)?.id }
        // El servidor puede tener el mismo archivo en dos plataformas que aquí son una sola consola.
        val vistos = locales.mapTo(HashSet()) { it.id }
        return romm.filter { it.id !in tengo }.map { Juego(Escaner.identificador(it.consola, it.archivo), it.titulo, it.consola, it.archivo, remoto = it) }.filter { vistos.add(it.id) }
    }

    /** Trae el catálogo entero. Devuelve cuántos juegos hay. */
    suspend fun traerRomm(): Int {
        val servidor = cuentas.romm ?: throw FalloRed("RomM no está conectado")
        actividad = "Leyendo RomM"
        try {
            val nuevos = withContext(Dispatchers.IO) {
                val plataformas = servidor.plataformas().filter { it.juegos > 0 && it.consola != null }
                plataformas.flatMapIndexed { i, p ->
                    ensureActive()
                    withContext(Dispatchers.Main) { actividad = "RomM: ${p.nombre} (${i + 1} de ${plataformas.size})" }
                    servidor.juegos(p)
                }.also { todos ->
                    escribir(archivoRomm, Ajustes.json.encodeToString(todos.map { RommGuardado(it.id, it.consola, it.archivo, it.titulo, it.tamano, it.varios, it.datos.guardada(), it.carpeta, it.codigo) }))
                }
            }
            romm = nuevos
            return nuevos.size
        } finally {
            actividad = null
        }
    }

    fun olvidarRomm() {
        romm = emptyList()
        archivoRomm.delete()
    }

    private fun CoroutineScope.ensureActive() { if (!isActive) throw CancellationException() }

    // Fichas y carátulas

    fun datos(j: Juego): Datos? {
        val propia = fichas[j.id]
        val servidor = deRomm(j)?.datos
        return propia?.con(servidor) ?: servidor
    }

    fun poner(j: Juego, d: Datos) {
        fichas[j.id] = d
        guardarFichas()
    }

    /** Fuentes que se pueden usar, en el orden elegido. RomM no aparece aquí: ya viene con el catálogo. */
    fun fuentes(a: Ajustes, consola: String): List<Fuente> =
        (if (consola == "pc") listOf<Fuente>(Steam) else emptyList()) + a.fuentes.filter { it !in a.fuentesApagadas }.mapNotNull { if (it == "libretro") libretro else cuentas.fuente(it) }

    private fun consulta(j: Juego, titulo: String) = Consulta(titulo, Consolas.porId(j.consola)!!, j.ruta.substringAfterLast('/').let { if (j.remoto == null && File(j.ruta).isFile) it.substringBeforeLast('.') else it }, File(j.ruta).length())

    /** Busca carátula y datos de los juegos que no los tienen y guarda las imágenes en la consola. */
    fun completar(juegos: List<Juego>, a: () -> Ajustes, avisar: (String) -> Unit, alTerminar: () -> Unit = {}) {
        if (trabajo?.isActive == true) return
        trabajo = ambito.launch {
            var nuevas = 0
            val rotas = HashMap<String, String>()
            try {
                val faltan = withContext(Dispatchers.IO) { juegos.filter { it.remoto == null && fichas[it.id].let { d -> d == null || d.copy(logros = null).vacio } && Caratulas.local(it, Imagen.PORTADA) == null } }
                faltan.forEachIndexed { i, j ->
                    actividad = "Carátulas: ${i + 1} de ${faltan.size}"
                    val servidor = deRomm(j)?.datos
                    val primeroRomm = a().fuentes.indexOf("romm") <= (a().fuentes.indexOfFirst { it != "romm" && it !in a().fuentesApagadas }.takeIf { it >= 0 } ?: 99)
                    if (servidor?.portada != null && "romm" !in a().fuentesApagadas && primeroRomm) return@forEachIndexed
                    var d: Datos? = null
                    for (f in fuentes(a(), j.consola)) {
                        if (f.id in rotas) continue
                        val r = withContext(Dispatchers.IO) { runCatching { f.datos(consulta(j, titulo(j, a()))) } }
                        r.onFailure { e -> if (e is CancellationException) throw e; if ((e as? FalloRed)?.codigo in listOf(401, 403, 429)) rotas[f.id] = e.message ?: "" }
                        d = d?.con(r.getOrNull()) ?: r.getOrNull()
                        if (d?.portada != null && d.resumen != null) break
                    }
                    d?.takeUnless { it.vacio }?.let { hallada -> poner(j, withContext(Dispatchers.IO) { guardarImagenes(j, hallada) }.con(fichas[j.id])); nuevas++ }
                }
            } finally {
                actividad = null
            }
            rotas.forEach { (f, m) -> avisar("${nombre(f)}: $m") }
            if (nuevas > 0) avisar(if (nuevas == 1) "1 carátula nueva" else "$nuevas carátulas nuevas")
            alTerminar()
        }
    }

    fun parar() { trabajo?.cancel(); actividad = null }

    private fun titulo(j: Juego, a: Ajustes) = a.titulos[j.id] ?: j.titulo

    /** Opciones para elegir a mano, de todas las fuentes. */
    suspend fun opciones(j: Juego, texto: String, a: Ajustes): Pair<List<Datos>, List<String>> = withContext(Dispatchers.IO) {
        val fallos = mutableListOf<String>()
        val servidor = romm.filter { it.consola == j.consola && it.datos.portada != null }.map { it to Buscar.parecido(texto, it.titulo) }.filter { it.second > .5 }.sortedByDescending { it.second }.take(4).map { it.first.datos }
        val resto = fuentes(a, j.consola).flatMap { f ->
            runCatching { f.opciones(consulta(j, texto)) }.getOrElse { fallos += "${nombre(f.id)}: ${it.message ?: "sin respuesta"}"; emptyList() }
        }
        (servidor + resto).filter { it.portada != null } to fallos
    }

    suspend fun elegir(j: Juego, d: Datos) = poner(j, withContext(Dispatchers.IO) { guardarImagenes(j, d, true) }.con(fichas[j.id]?.copy(portada = null, fondo = null, titulo = null)))

    /** Descarga las imágenes a Bisel/media, con la misma estructura que usa ES-DE. Si falla, queda la dirección. */
    private fun guardarImagenes(j: Juego, d: Datos, sustituir: Boolean = false): Datos {
        fun bajar(url: String?, tipo: Imagen): String? {
            if (url == null || !url.startsWith("http")) return url
            val ext = url.substringBefore('?').substringAfterLast('.').lowercase().takeIf { it in listOf("png", "jpg", "jpeg", "webp") } ?: "jpg"
            val base = File(Caratulas.propias(j, tipo), j.nombreArchivo)
            // Una marca de tiempo en el nombre evita que la pantalla enseñe la imagen anterior.
            val f = File(base.path + (if (sustituir) "." + System.currentTimeMillis() / 1000 else "") + "." + ext)
            return runCatching {
                val r = Red.exigir(url, espera = 30_000)
                f.parentFile?.mkdirs()
                if (sustituir) f.parentFile?.listFiles()?.filter { esSuya(it.name, j.nombreArchivo) }?.forEach { it.delete() }
                f.writeBytes(r.cuerpo)
                f.absolutePath
            }.getOrDefault(url.takeUnless { "password" in it })
        }
        return d.copy(portada = bajar(d.portada, Imagen.PORTADA), fondo = bajar(d.fondo, Imagen.FONDO))
    }

    /** Imagen de ese juego y no de otro que empieza igual: "Super Smash Bros" y "Super Smash Bros. Melee". */
    private fun esSuya(archivo: String, nombre: String) = archivo.startsWith("$nombre.") && Regex("""(\d+\.)?(png|jpe?g|webp)""").matches(archivo.removePrefix("$nombre."))

    fun nombre(fuente: String) = nombres[fuente] ?: fuente

    // RetroAchievements

    var progreso by mutableStateOf<Map<String, Progreso>>(emptyMap())
        private set
    private val sinLogros = HashSet<String>()
    private val pidiendo = HashSet<String>()

    /** Pide el progreso de un juego. El identificador sale de RomM, de la huella del archivo o del título. */
    fun pedirLogros(j: Juego, forzar: Boolean = false, alFallar: (String) -> Unit = {}) {
        val cuenta = cuentas.logros ?: return
        if (!RetroLogros.admite(j.consola) || (!forzar && (j.id in progreso || j.id in sinLogros)) || !pidiendo.add(j.id)) return
        ambito.launch {
            try {
                val p = withContext(Dispatchers.IO) {
                    val id = datos(j)?.logros ?: buscarLogros(cuenta, j) ?: return@withContext null
                    cuenta.progreso(id)
                }
                if (p == null) sinLogros += j.id else {
                    progreso = progreso + (j.id to p)
                    if (datos(j)?.logros != p.juego) poner(j, (fichas[j.id] ?: Datos()).copy(logros = p.juego))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                alFallar(e.message ?: "RetroAchievements no responde")
            } finally {
                pidiendo -= j.id
            }
        }
    }

    private fun buscarLogros(cuenta: RetroLogros, j: Juego): Int? {
        val consola = Consolas.porId(j.consola) ?: return null
        val f = File(contexto.cacheDir, "logros/${consola.id}.txt")
        val lista = if (f.isFile && System.currentTimeMillis() - f.lastModified() < 7 * 86_400_000L) {
            f.readLines().mapNotNull { l -> l.split('\t').takeIf { it.size >= 2 }?.let { RetroLogros.Entrada(it[0].toInt(), it[1], it.drop(2)) } }
        } else {
            cuenta.lista(consola).also { l -> f.parentFile?.mkdirs(); f.writeText(l.joinToString("\n") { (listOf(it.id.toString(), it.titulo.replace('\t', ' ')) + it.huellas).joinToString("\t") }) }
        }
        val rom = File(j.ruta)
        val huella = if (j.consola in RetroLogros.porArchivo && rom.isFile && rom.length() < 64L * 1024 * 1024 && rom.extension.lowercase() !in listOf("zip", "7z")) {
            MessageDigest.getInstance("MD5").digest(rom.readBytes()).joinToString("") { "%02x".format(it) }
        } else null
        return RetroLogros.emparejar(j.titulo, huella, lista)
    }

    fun admiteLogros(j: Juego) = cuentas.logros != null && RetroLogros.admite(j.consola) && j.id !in sinLogros

    companion object {
        val nombres = mapOf("romm" to "RomM", "steamgriddb" to "SteamGridDB", "screenscraper" to "ScreenScraper", "igdb" to "IGDB", "libretro" to "Libretro", "steam" to "Steam")

        /** Carpeta pública de Bisel: sobrevive a una reinstalación. */
        val publica get() = File(Environment.getExternalStorageDirectory(), "Bisel")
    }
}
