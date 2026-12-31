package com.bisel.launcher

import android.content.Context
import android.graphics.BitmapFactory
import android.os.Environment
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bisel.launcher.preferencias.Secretos
import com.bisel.launcher.descargas.CuentaDeRomm
import com.bisel.nucleo.Archivos
import com.bisel.nucleo.Arte
import com.bisel.nucleo.Buscar
import com.bisel.nucleo.Commons
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Consulta
import com.bisel.nucleo.CuentaRomm
import com.bisel.nucleo.Datos
import com.bisel.nucleo.Escaner
import com.bisel.nucleo.FalloRed
import com.bisel.nucleo.FichasLibretro
import com.bisel.nucleo.Fuente
import com.bisel.nucleo.Hallazgo
import com.bisel.nucleo.Igdb
import com.bisel.nucleo.Ilegible
import com.bisel.nucleo.Juego
import com.bisel.nucleo.JuegoRomm
import com.bisel.nucleo.Libretro
import com.bisel.nucleo.Modelos
import com.bisel.nucleo.PaqueteImagenes
import com.bisel.nucleo.Progreso
import com.bisel.nucleo.Recambio
import com.bisel.nucleo.Red
import com.bisel.nucleo.RetroLogros
import com.bisel.nucleo.Romm
import com.bisel.nucleo.Manuales
import com.bisel.nucleo.ScreenScraper
import com.bisel.nucleo.Steam
import com.bisel.nucleo.SteamGridDb
import com.bisel.nucleo.Temporales
import com.bisel.nucleo.Turnos
import com.bisel.nucleo.Wikipedia
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

@Serializable
private data class FichaGuardada(
    val t: String? = null, val p: String? = null, val f: String? = null, val r: String? = null, val a: Int? = null, val g: List<String> = emptyList(),
    val e: String? = null, val n: Int? = null, val l: Int? = null, val o: String? = null, val s: String? = null, val i: String? = null, val h: Int? = null, val m: String? = null,
    val ed: String? = null, val j: String? = null, val sa: String? = null, val x: String? = null, val sl: String? = null, val c: String? = null, val cp: String? = null,
    /** Con 0, de cuando una captura podía estar guardada como si fuera el hero. */
    val v: Int = 0,
    val he: Int? = null, val ht: Int? = null, val hd: String? = null
) {
    fun datos() = Datos(t, p, f, r, a, g, e, n, l, o, s, i, h, m, ed, j, sa, x, sl, c, cp, he, ht, hd)
}

private fun Datos.guardada(v: Int = 1) = FichaGuardada(titulo, portada, fondo, resumen, ano, generos, empresa, nota, logros, fuente, logo, icono, dura, manual, editora, jugadores, saga, edad, salida, credito, captura, v, duraExtras, duraTodo, duraDe)

/** Si merece la pena preguntar a [fuente] solo por lo que dura el juego. */
internal fun faltaLoQueDura(fuente: String, conTexto: Boolean, hallado: Datos?, servidor: Datos?): Boolean =
    fuente == "igdb" && conTexto && hallado?.conDuracion != true && servidor?.conDuracion != true

@Serializable
private data class RommGuardado(
    val id: Int, val consola: String, val archivo: String, val titulo: String, val tamano: Long, val varios: Boolean, val datos: FichaGuardada, val carpeta: String? = null, val codigo: String? = null
)

@Serializable
private data class JuegoGuardado(val i: String, val t: String, val c: String, val r: String, val d: List<String> = emptyList())

/** Cuentas del usuario. Cada una devuelve nulo si falta algún dato. */
class Cuentas(private val s: Secretos) {
    /** Con una seña de qué servidor y qué usuario son, para no mezclar lo de dos cuentas. */
    val deRomm: CuentaDeRomm? get() = romm?.let { CuentaDeRomm(com.bisel.nucleo.Archivos.huella(s["romm.url"].trimEnd('/') + "\n" + s["romm.usuario"]).take(12), it) }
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

/** Cómo va una tarea larga. */
data class Avance(val que: String, val hecho: Int, val total: Int, val detalle: String = "", val empezo: Long = System.currentTimeMillis()) {
    val parte: Float get() = if (total > 0) hecho.toFloat() / total else 0f
    val texto: String get() = "$que: $hecho de $total"

    /** Cuánto falta, al ritmo que lleva. */
    val quedan: String get() {
        if (hecho < 5 || hecho >= total) return ""
        val s = (System.currentTimeMillis() - empezo) / hecho * (total - hecho) / 1000
        return if (s < 60) "menos de un minuto" else if (s < 3600) "${s / 60} min" else "${s / 3600} h ${s % 3600 / 60} min"
    }
}

/** Qué se busca: lo de los juegos nuevos, todo lo que falte o todo otra vez. */
enum class Busqueda { NUEVOS, FALTAN, TODO }

/** Datos de los juegos: catálogo de RomM, fichas y carátulas. Se guarda en disco para funcionar sin red. */
class Biblioteca(private val contexto: Context, private val ambito: CoroutineScope, val cuentas: Cuentas, private val temporales: Temporales) {
    private val carpeta = File(contexto.filesDir, "biblioteca").apply { mkdirs() }
    private val archivoDatos = File(carpeta, "fichas.json")
    private val archivoRomm = File(carpeta, "romm.json")
    private val archivoJuegos = File(carpeta, "juegos.json")
    private val archivoBuscados = File(carpeta, "buscados.json")
    private var trabajo: Job? = null
    private var guardado: Job? = null

    /** Fichas propias, por identificador de juego. Mandan sobre las de RomM. */
    val fichas = mutableStateMapOf<String, Datos>()
    var romm by mutableStateOf<List<JuegoRomm>>(emptyList())
        private set
    /** Cuándo se buscó cada imagen que no apareció, para no repetir la misma pregunta en cada arranque. */
    private val buscados = java.util.concurrent.ConcurrentHashMap<String, Long>()
    /** Fichas de versiones anteriores, donde el hero puede ser en realidad una captura. */
    private val porSeparar = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private var sinMirar = false
    private var paso by mutableStateOf<String?>(null)

    /** La búsqueda de imágenes y datos o la lectura del catálogo, con su cuenta. */
    var avance by mutableStateOf<Avance?>(null)
        private set

    val actividad: String? get() = avance?.texto ?: paso

    /** La lista de cada consola se guarda una semana: son miles de nombres. */
    private fun guardada(clave: String, leer: () -> List<String>): List<String> {
        val f = File(contexto.cacheDir, "libretro/" + clave.replace('/', '_'))
        return if (f.isFile && System.currentTimeMillis() - f.lastModified() < 7 * 86_400_000L) f.readLines() else leer().also { f.parentFile?.mkdirs(); f.writeText(it.joinToString("\n")) }
    }

    private val libretro = Libretro(::guardada)
    private val fichasLibretro = FichasLibretro(::guardada)
    private val wikipedia = Wikipedia()

    /** Lo guardado de la vez anterior ya está en la memoria. Hasta entonces nadie cambia ni guarda nada: se perdería lo que aún no se ha leído. */
    private val cargada = CompletableDeferred<Unit>()
    private var rommOlvidado = false

    /** Lee lo de la vez anterior sin detener el arranque. Devuelve la última biblioteca encontrada, para enseñarla sin esperar a buscar. */
    suspend fun cargar(): List<Juego> {
        try {
            val (juegos, suyas, delServidor) = withContext(Dispatchers.IO) { leer() }
            fichas.putAll(suyas)
            if (!rommOlvidado) romm = delServidor
            return juegos
        } finally { cargada.complete(Unit) }
    }

    private fun leer(): Triple<List<Juego>, Map<String, Datos>, List<JuegoRomm>> {
        var suyas = emptyMap<String, Datos>()
        runCatching { Ajustes.json.decodeFromString<Map<String, FichaGuardada>>(archivoDatos.readText()) }.getOrNull()?.let { m ->
            suyas = m.mapValues { it.value.datos() }
            m.forEach { (id, f) -> if (f.v == 0 && f.f != null) porSeparar += id }
            sinMirar = m.values.any { it.v == 0 && it.f == null }
        }
        runCatching { Ajustes.json.decodeFromString<Map<String, Long>>(archivoBuscados.readText()) }.getOrNull()?.let(buscados::putAll)
        // Lo que no apareció con la versión anterior merece otra vuelta: ahora se pregunta en más sitios.
        if (sinMirar) buscados.keys.removeAll { it.endsWith("|${Arte.FONDO.name}") }
        val delServidor = runCatching { Ajustes.json.decodeFromString<List<RommGuardado>>(archivoRomm.readText()).map { JuegoRomm(it.id, it.consola, it.archivo, it.titulo, it.tamano, it.varios, it.datos.datos().let { d -> if (it.datos.v == 0) d.copy(fondo = null, captura = d.fondo) else d }, it.carpeta, it.codigo) } }.getOrDefault(emptyList())
        return Triple(juegosGuardados(), suyas, delServidor)
    }

    /** Las imágenes de consolas están en la carpeta pública: hace falta tener el permiso de archivos. */
    suspend fun leerConsolas() = Caratulas.ponerConsolas(withContext(Dispatchers.IO) { Caratulas.leerConsolas() })

    private fun juegosGuardados(): List<Juego> = runCatching { Ajustes.json.decodeFromString<List<JuegoGuardado>>(archivoJuegos.readText()).map { Juego(it.i, it.t, it.c, it.r, it.d) } }.getOrDefault(emptyList())

    /** Falla si no se puede escribir, y entonces sigue estando la de antes. */
    fun guardarJuegos(l: List<Juego>, vigente: () -> Boolean) {
        Archivos.escribir(archivoJuegos, vigente) { f ->
            f.writeText(Ajustes.json.encodeToString(l.map { JuegoGuardado(it.id, it.titulo, it.consola, it.ruta, it.discos) }))
            if (!vigente()) throw Escaner.Interrumpido()
        }
    }

    private fun guardarFichas() {
        guardado?.cancel()
        guardado = ambito.launch { delay(800); runCatching { escribirFichas() }.onFailure { if (it is CancellationException) throw it; Log.w("Bisel", "No se han guardado las fichas", it) } }
    }

    private var tandaFichas = 0L
    private var fichasEscritas = 0L

    /** Al volver, en el disco están las fichas de ahora o unas más nuevas. */
    private suspend fun escribirFichas() {
        cargada.await()
        val tanda = ++tandaFichas
        val copia = fichas.toMap()
        withContext(Dispatchers.IO) {
            synchronized(archivoDatos) {
                if (tanda > fichasEscritas) { escribir(archivoDatos, Ajustes.json.encodeToString(copia.mapValues { it.value.guardada(if (it.key in porSeparar) 0 else 1) })); fichasEscritas = tanda }
            }
        }
    }

    private fun escribir(destino: File, texto: String) { Archivos.escribir(destino) { it.writeText(texto) } }

    // RomM

    /** El juego del servidor que corresponde a uno local, por nombre de archivo o de carpeta. */
    fun deRomm(j: Juego): JuegoRomm? = j.remoto ?: porArchivo[j.consola + ":" + j.nombreArchivo.lowercase()]
        ?: carpetas(j).firstNotNullOfOrNull { porArchivo[j.consola + ":" + it.lowercase()] }

    /** La carpeta de un juego. Lo descargado de la tienda de Xbox 360 va varias más abajo de la que lleva su nombre. */
    private fun carpetas(j: Juego): Sequence<String> = j.ruta.split('/').dropLast(1).asReversed().asSequence()
        .take(if (j.consola == "xbox360") 4 else 1).takeWhile { j.consola != "xbox360" || Consolas.porCarpeta(it)?.id != j.consola }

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
        cargada.await()
        paso = "Leyendo RomM"
        try {
            val nuevos = withContext(Dispatchers.IO) {
                val plataformas = servidor.plataformas().filter { it.juegos > 0 && it.consola != null }
                plataformas.flatMapIndexed { i, p ->
                    ensureActive()
                    withContext(Dispatchers.Main) { avance = Avance("RomM", i + 1, plataformas.size, p.nombre) }
                    servidor.juegos(p)
                }.also { todos ->
                    escribir(archivoRomm, Ajustes.json.encodeToString(todos.map { RommGuardado(it.id, it.consola, it.archivo, it.titulo, it.tamano, it.varios, it.datos.guardada(), it.carpeta, it.codigo) }))
                }
            }
            romm = nuevos
            return nuevos.size
        } finally {
            paso = null
            avance = null
        }
    }

    /** Vuelve a leer un juego del servidor, por si se ha corregido allí. */
    suspend fun refrescar(j: Juego) {
        cargada.await()
        val r = deRomm(j) ?: return
        val c = Consolas.porId(r.consola) ?: return
        val nuevo = withContext(Dispatchers.IO) { runCatching { cuentas.romm?.uno(r.id, c) }.getOrNull() } ?: return
        if (nuevo.datos != r.datos) romm = romm.map { if (it.id == r.id) nuevo else it }
    }

    fun olvidarRomm() {
        rommOlvidado = true
        romm = emptyList()
        archivoRomm.delete()
    }

    private fun CoroutineScope.ensureActive() { if (!isActive) throw CancellationException() }

    // Fichas y carátulas

    /** RomM va el primero entre las fuentes: lo que diga él vale más que lo encontrado aquí. */
    @Volatile var rommManda = true

    fun datos(j: Juego): Datos? {
        val propia = fichas[j.id]
        val servidor = deRomm(j)?.datos
        if (propia == null || servidor == null) return propia ?: servidor
        return if (rommManda) servidor.sobre(propia, elegida(propia.portada, j)) else propia.con(servidor)
    }

    fun poner(j: Juego, d: Datos) {
        fichas[j.id] = d
        guardarFichas()
    }

    /** Cómo va cada juego de PC en GameNative. Se renueva cada semana. */
    var compatibles by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    suspend fun leerCompatibles() {
        val f = File(carpeta, "gamenative.txt")
        withContext(Dispatchers.IO) {
            if (!f.isFile || System.currentTimeMillis() - f.lastModified() > 7 * 86_400_000L) runCatching {
                val m = com.bisel.nucleo.Compatibilidad.leer(Red.exigir(com.bisel.nucleo.Compatibilidad.DIRECCION, espera = 40_000).json)
                if (m.isNotEmpty()) escribir(f, m.entries.joinToString("\n") { "${it.key} ${it.value}" })
            }.onFailure { Log.i("Bisel", "Compatibilidad: ${it.message}") }
            if (f.isFile) f.readLines().mapNotNull { l -> l.split(' ').takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap() else emptyMap()
        }.let { compatibles = it }
    }

    private val claves = java.util.concurrent.ConcurrentHashMap<String, String>()

    /** Lo que dicen de él quienes lo juegan en GameNative. */
    fun compatible(j: Juego): String? {
        if (compatibles.isEmpty() || j.consola != "pc" || com.bisel.nucleo.JuegosPc.esStreaming(j.ruta)) return null
        val k = claves.getOrPut(j.ruta) { runCatching { com.bisel.nucleo.JuegosPc.tienda(j.ruta) + ":" + com.bisel.nucleo.JuegosPc.numero(File(j.ruta).readText()) }.getOrDefault("") }
        return compatibles[k]?.let(com.bisel.nucleo.Compatibilidad::texto)
    }

    /** Fuentes que se pueden usar, en el orden elegido. RomM no aparece aquí: ya viene con el catálogo. */
    fun fuentes(a: Ajustes, consola: String): List<Fuente> =
        (if (consola == "pc") listOf<Fuente>(Steam) else emptyList()) + a.fuentes.filter { it !in a.fuentesApagadas }.mapNotNull { when (it) { "libretro" -> libretro; "wikipedia" -> wikipedia; "libretrodb" -> fichasLibretro; else -> cuentas.fuente(it) } }

    /** Las imágenes que el aspecto elegido va a enseñar. */
    fun artes(a: Ajustes): Set<Arte> = buildSet {
        add(Arte.PORTADA); add(Arte.FONDO)
        if (a.logos || a.ensena(Arte.LOGO)) add(Arte.LOGO)
        if (a.conIconos) add(Arte.ICONO)
    }

    private fun consulta(j: Juego, titulo: String, artes: Set<Arte>): Consulta {
        val archivo = if (j.consola == Consolas.ANDROID) "" else j.ruta.substringAfterLast('/').let { if (j.remoto?.varios == false || j.remoto == null && File(j.ruta).isFile) it.substringBeforeLast('.') else it }
        return Consulta(titulo, Consolas.porId(j.consola)!!, archivo, if (archivo.isEmpty()) 0 else File(j.ruta).length(), artes, if (j.consola == "pc") runCatching { com.bisel.nucleo.JuegosPc.deSteam(j.ruta, File(j.ruta).readText()) }.getOrNull() else null)
    }

    /** Lo que se buscó sin éxito no se repite en unos días. En PC las carátulas llevan otra marca: antes no se encontraban las de los juegos nuevos de Steam. */
    private fun marca(j: Juego, que: String) = if (j.consola == "pc" && que == Arte.PORTADA.name) "${j.id}|2$que" else "${j.id}|$que"

    private class Pendiente(val juego: Juego, val artes: Set<Arte>, val texto: Boolean)

    /** Una imagen puesta a mano lleva la hora en el nombre: esas no se cambian solas. */
    private val conHora = Regex("""\.\d{9,}\.\w+$""")

    private fun elegida(ruta: String?, j: Juego) = ruta != null && conHora.containsMatchIn(ruta) && File(ruta).name.startsWith(j.nombreArchivo)

    private fun pendientes(juegos: List<Juego>, a: Ajustes, modo: Busqueda): List<Pendiente> {
        val quiero = artes(a)
        val hace = System.currentTimeMillis() - 10 * 86_400_000L
        val primeroRomm = a.rommPrimero
        val conIgdb = "igdb" !in a.fuentesApagadas && cuentas.fuente("igdb") != null
        // Primero los que están en la consola.
        return juegos.sortedWith(compareBy({ it.remoto != null }, { fichas[it.id] != null })).mapNotNull { j ->
            val d = fichas[j.id]
            if (modo == Busqueda.TODO) return@mapNotNull Pendiente(j, quiero.filterTo(LinkedHashSet()) { !elegida(d?.de(it), j) }, true)
            val servidor = deRomm(j)?.datos
            fun toca(que: String) = modo == Busqueda.FALTAN || (buscados[marca(j, que)] ?: 0) < hace
            val faltas = quiero.filterTo(LinkedHashSet()) { arte -> d?.de(arte) == null && Caratulas.local(j, arte) == null && toca(arte.name) }
            // Con la carátula ya puesta por otro lado y sin nada más que buscar, no hace falta la ficha. El hero se busca siempre: RomM no suele tenerlo.
            if (primeroRomm) faltas.removeAll { it != Arte.FONDO && servidor?.de(it) != null }
            // El hero de lo que no está descargado se busca al ponerse encima: de una biblioteca entera serían miles.
            if (j.remoto != null && modo == Busqueda.NUEVOS) faltas -= Arte.FONDO
            val junto = d?.con(servidor) ?: servidor
            // Lo que dura no hace buscar a todos solo: se completa cuando se pide.
            val texto = a.buscarTexto && toca(TEXTO) && (junto?.bienDescrito != true || modo == Busqueda.FALTAN && conIgdb && !junto.conDuracion)
            Pendiente(j, faltas, texto).takeIf { faltas.isNotEmpty() || texto }
        }
    }

    /** Los juegos de la búsqueda en marcha. */
    private var enCola: Set<String> = emptySet()
    private var despues: Job? = null

    private fun rezagados(juegos: List<Juego>, a: () -> Ajustes) {
        if (juegos.isEmpty()) return
        enCola = enCola + juegos.map { it.id }
        ambito.launch {
            cargada.await()
            val turno = Semaphore(2)
            val rotas = HashMap<String, String>()
            withContext(Dispatchers.IO) { pendientes(juegos, a(), Busqueda.NUEVOS) }.forEach { p -> launch { turno.withPermit { uno(p, a(), Busqueda.NUEVOS, rotas, HashMap()) } } }
        }
    }

    /** Los que se están buscando ahora mismo: el mismo juego no se busca dos veces a la vez. */
    private val enMarcha = HashSet<String>()

    private suspend fun uno(p: Pendiente, a: Ajustes, modo: Busqueda, rotas: MutableMap<String, String>, seguidos: MutableMap<String, Int>): Boolean {
        if (!enMarcha.add(p.juego.id)) return false
        try {
            // Puede haberse encontrado mientras esperaba su turno.
            val q = if (modo == Busqueda.NUEVOS) withContext(Dispatchers.IO) { pendientes(listOf(p.juego), a, modo) }.firstOrNull() ?: return false else p
            return buscarUno(q, a, modo, rotas, seguidos)
        } finally { enMarcha.remove(p.juego.id) }
    }

    /** Busca lo que le falta a cada juego y guarda las imágenes en la consola. Varios a la vez: casi todo es esperar a los sitios. */
    fun completar(juegos: List<Juego>, a: () -> Ajustes, modo: Busqueda, avisar: (String) -> Unit, alTerminar: () -> Unit = {}) {
        if (trabajo?.isActive == true) {
            // Con una búsqueda larga en marcha, lo recién añadido no espera a que termine; lo demás se deja para después.
            if (modo == Busqueda.NUEVOS) rezagados(juegos.filter { it.id !in enCola }, a) else { despues?.cancel(); despues = ambito.launch { trabajo?.join(); completar(juegos, a, modo, avisar, alTerminar) } }
            return
        }
        enCola = juegos.mapTo(HashSet()) { it.id }
        trabajo = ambito.launch {
            var nuevas = 0
            val rotas = HashMap<String, String>()
            val seguidos = HashMap<String, Int>()
            try {
                cargada.await()
                paso = "Mirando qué falta"
                separarCapturas(juegos)
                val faltan = withContext(Dispatchers.IO) { pendientes(juegos, a(), modo) }
                val que = if (faltan.all { it.artes.isEmpty() }) "Datos" else "Imágenes y datos"
                val empezo = System.currentTimeMillis()
                var hechos = 0
                val turno = Semaphore(3)
                coroutineScope {
                    faltan.forEach { p ->
                        launch {
                            turno.withPermit {
                                avance = Avance(que, hechos, faltan.size, p.juego.titulo, empezo)
                                if (uno(p, a(), modo, rotas, seguidos)) nuevas++
                                hechos++
                                avance = Avance(que, hechos, faltan.size, p.juego.titulo, empezo)
                            }
                        }
                    }
                }
                avance = null
                if (faltan.isNotEmpty()) withContext(Dispatchers.IO) { runCatching { escribir(archivoBuscados, Ajustes.json.encodeToString(buscados.toMap())) } }
                completarConsolas(juegos.map { it.consola }.distinct(), a())
            } finally {
                avance = null
                paso = null
            }
            rotas.forEach { (f, m) -> avisar("${nombre(f)}: $m") }
            if (nuevas > 0) avisar(if (nuevas == 1) "1 juego con datos nuevos" else "$nuevas juegos con datos nuevos")
            alTerminar()
        }
    }

    /** Todo lo de un solo juego, aunque haya otra búsqueda en marcha. [otraVez]: también lo que ya tenía. */
    fun completarUno(j: Juego, a: Ajustes, otraVez: Boolean, alTerminar: (Boolean) -> Unit) {
        ambito.launch {
            refrescar(j)
            val p = withContext(Dispatchers.IO) { pendientes(listOf(j), a, if (otraVez) Busqueda.TODO else Busqueda.FALTAN) }.firstOrNull() ?: return@launch alTerminar(false)
            alTerminar(uno(p, a, if (otraVez) Busqueda.TODO else Busqueda.FALTAN, HashMap(), HashMap()))
        }
    }

    /** Lo que falta de un juego, preguntando por orden hasta tenerlo todo. Dice si ha encontrado algo. */
    private suspend fun buscarUno(p: Pendiente, a: Ajustes, modo: Busqueda, rotas: MutableMap<String, String>, seguidos: MutableMap<String, Int>): Boolean {
        val j = p.juego
        var d: Datos? = null
        // Algún sitio no ha contestado: lo que falte se vuelve a buscar mañana y no en unos días.
        var dudoso = false
        // El hero, primero a los sitios que los tienen de verdad, vayan en el orden que vayan. Lo que den los demás queda de reserva.
        val (hero, seguro) = if (Arte.FONDO in p.artes) hero(j, a, rotas) else null to true
        val artes = if (hero == null) p.artes else p.artes - Arte.FONDO
        fun conImagenes() = artes.all { d?.de(it) != null }
        fun conTexto() = !p.texto || d.let { it != null && it.bienDescrito && it.ano != null && it.generos.isNotEmpty() && it.empresa != null }
        for (f in fuentes(a, j.consola)) {
            if (f.id in rotas) { dudoso = true; continue }
            // Lo que dura solo lo dicen RomM e IGDB: aunque lo demás ya esté, a IGDB se le pregunta.
            if (!faltaLoQueDura(f.id, p.texto, d, deRomm(j)?.datos)) {
                if (conTexto() && (f.soloDatos || conImagenes())) continue
                if (conImagenes() && f.id in soloImagenes) continue
            }
            val r = withContext(Dispatchers.IO) { runCatching { f.datos(consulta(j, titulo(j, a), artes)) } }
            r.onSuccess { seguidos.remove(f.id) }.onFailure { e ->
                if (e is CancellationException) throw e
                Log.i("Bisel", "${f.nombre}, ${j.titulo}: ${e.message}")
                val codigo = (e as? FalloRed)?.codigo
                if (codigo != 404) dudoso = true
                // Un sitio que no deja pasar o que no contesta no se vuelve a preguntar mil veces.
                if (codigo in listOf(401, 403, 429)) rotas[f.id] = e.message ?: "" else if (e is java.io.IOException && codigo == null) seguidos.merge(f.id, 1, Int::plus)?.let { if (it >= 5) rotas[f.id] = "no responde" }
            }
            d = d?.con(r.getOrNull()) ?: r.getOrNull()
        }
        if (Arte.LOGO in p.artes && d?.logo == null) delServidor(j, Arte.LOGO)?.let { d = (d ?: Datos()).copy(logo = it) }
        if (Arte.ICONO in p.artes && d?.icono == null) deLogros(j)?.let { d = (d ?: Datos()).copy(icono = it) }
        if (hero != null) d = (d ?: Datos()).copy(fondo = hero)
        // La dirección de algunos sitios lleva dentro la clave de la cuenta.
        if (d?.captura?.contains("password") == true) d = d?.copy(captura = null)
        var algo = false
        d?.let { hallada ->
            // Solo se cambia lo que faltaba: lo elegido a mano no se toca.
            val soloNuevo = Arte.entries.fold(hallada) { x, arte -> if (arte in p.artes) x else x.poner(arte, null) }
            val lista = withContext(Dispatchers.IO) { guardarImagenes(j, soloNuevo) }
            if (Arte.entries.any { lista.de(it) != null } || lista.soloTexto != Datos()) {
                val antes = fichas[j.id]
                poner(j, if (antes == null) lista else if (modo == Busqueda.TODO) lista.con(antes) else antes.con(lista))
                algo = true
            }
        }
        val ahora = System.currentTimeMillis() - if (dudoso) 9 * 86_400_000L else 0
        p.artes.forEach { arte -> if (arte == Arte.FONDO && !seguro && fichas[j.id]?.fondo == null) Unit else if (fichas[j.id]?.de(arte) == null) buscados[marca(j, arte.name)] = ahora else buscados.remove(marca(j, arte.name)) }
        if (p.texto) buscados[marca(j, TEXTO)] = ahora
        return algo
    }

    /** Busca un hero que se pueda descargar. Dice también si han contestado todos: si no, conviene volver a preguntar. */
    private suspend fun hero(j: Juego, a: Ajustes, rotas: MutableMap<String, String>): Pair<String?, Boolean> = withContext(Dispatchers.IO) {
        val c = consulta(j, titulo(j, a), setOf(Arte.FONDO))
        var seguro = true
        val sitios = fuentes(a, j.consola).filter { it.heros }.map { f -> f.id to { f.datos(c)?.fondo } } + if (j.consola == "pc") emptyList() else listOf(Steam.id to { Steam.hero(c.titulo) })
        for ((id, pedir) in sitios) {
            if (id in rotas) { seguro = false; continue }
            try {
                val url = pedir() ?: continue
                if (Red.pedir(url, "HEAD").correcta) return@withContext url to true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                seguro = false
                Log.i("Bisel", "hero, $id, ${j.titulo}: ${e.message}")
                if ((e as? FalloRed)?.codigo in listOf(401, 403, 429)) rotas[id] = e.message ?: ""
            }
        }
        null to seguro
    }

    private val pidiendoHero = HashSet<String>()

    /** El hero del juego que se está mirando, si aún no se tiene. Así también lo tienen los que solo están en RomM. */
    fun pedirHero(j: Juego, a: Ajustes) {
        if (!pidiendoHero.add(j.id)) return
        ambito.launch {
            cargada.await()
            // De paso, todo lo demás que le falte y que nadie haya buscado aún.
            withContext(Dispatchers.IO) { pendientes(listOf(j), a, Busqueda.NUEVOS) }.firstOrNull()?.let { uno(it, a, Busqueda.NUEVOS, HashMap(), HashMap()) }
            if (fichas[j.id]?.fondo != null) return@launch
            val clave = "${j.id}|${Arte.FONDO.name}"
            val hace = System.currentTimeMillis() - 10 * 86_400_000L
            if ((buscados[clave] ?: 0) > hace || withContext(Dispatchers.IO) { Caratulas.local(j, Arte.FONDO) } != null) return@launch
            val (url, seguro) = hero(j, a, HashMap())
            if (url == null) { if (seguro) buscados[clave] = System.currentTimeMillis(); return@launch }
            val lista = withContext(Dispatchers.IO) { guardarImagenes(j, Datos(fondo = url)) }
            if (lista.fondo != null && fichas[j.id]?.fondo == null) poner(j, (fichas[j.id] ?: Datos()).copy(fondo = lista.fondo))
        }
    }

    /**
     * Antes, a falta de hero se guardaba una captura en su sitio. Se reconocen por la forma, porque un hero es
     * mucho más ancho que una pantalla, y pasan a la carpeta de capturas. Lo elegido a mano no se toca.
     */
    suspend fun separarCapturas(juegos: List<Juego>) {
        if (juegos.none { it.id in porSeparar }) return
        val cambios = withContext(Dispatchers.IO) {
            juegos.filter { it.id in porSeparar }.associateWith { j ->
                val fondo = fichas[j.id]?.fondo
                when {
                    fondo == null || elegida(fondo, j) -> null
                    fondo.startsWith("http") -> if ("hero" in fondo) null else fondo
                    else -> {
                        val f = File(fondo)
                        val m = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(fondo, m)
                        if (m.outHeight > 0 && m.outWidth.toFloat() / m.outHeight > 2.1f) null
                        else File(Caratulas.raiz(j), "screenshots/${f.name}").let { d -> d.parentFile?.mkdirs(); if (f.isFile && f.renameTo(d)) d.absolutePath else "" }
                    }
                }
            }
        }
        cambios.forEach { (j, captura) ->
            porSeparar -= j.id
            buscados.remove("${j.id}|${Arte.FONDO.name}")
            if (captura != null) fichas[j.id]?.let { fichas[j.id] = it.copy(fondo = null, captura = captura.ifEmpty { null }) }
        }
        guardarFichas()
    }

    private suspend fun delServidor(j: Juego, arte: Arte): String? = deRomm(j)?.let { r -> withContext(Dispatchers.IO) { runCatching { cuentas.romm?.imagenes(r.id, arte)?.firstOrNull()?.url }.getOrNull() } }

    private suspend fun deLogros(j: Juego): String? = withContext(Dispatchers.IO) {
        val cuenta = cuentas.logros?.takeIf { RetroLogros.admite(j.consola) } ?: return@withContext null
        runCatching { (datos(j)?.logros ?: buscarLogros(cuenta, j))?.let { cuenta.imagenes(it, Arte.ICONO).firstOrNull()?.url } }.getOrNull()
    }

    fun parar() { trabajo?.cancel(); avance = null; paso = null }

    fun titulo(j: Juego, a: Ajustes) = a.titulos[j.id] ?: j.titulo

    /**
     * Imágenes para elegir a mano, de todas las fuentes a la vez. Las de cada una llegan a [alLlegar] en cuanto
     * responde. Devuelve los fallos.
     */
    suspend fun imagenes(j: Juego, arte: Arte, texto: String, a: Ajustes, alLlegar: (List<Hallazgo>) -> Unit): List<String> {
        val c = consulta(j, texto, setOf(arte))
        val propias = romm.filter { it.consola == j.consola && it.datos.de(arte) != null }.map { it to Buscar.parecido(texto, it.titulo) }.filter { it.second > .5 }.sortedByDescending { it.second }.take(4)
            .map { (r, _) -> Hallazgo(r.datos.de(arte)!!, "RomM", r.titulo, datos = r.datos.takeIf { arte == Arte.PORTADA }) }
        if (propias.isNotEmpty()) alLlegar(propias)
        val servidor = cuentas.romm
        return reunir(buildList {
            if (servidor != null) {
                deRomm(j)?.let { r -> add("RomM" to { servidor.imagenes(r.id, arte).filter { h -> propias.none { it.url == h.url } } }) }
                if (arte == Arte.PORTADA && cuentas.fuente("steamgriddb") == null) add("" to { servidor.buscarCaratulas(texto) })
            }
            fuentes(a, j.consola).filter { !it.soloDatos }.forEach { f -> add(f.nombre to { f.imagenes(c, arte) }) }
            cuentas.logros?.takeIf { arte != Arte.LOGO && RetroLogros.admite(j.consola) }?.let { l -> add("RetroAchievements" to { (datos(j)?.logros ?: buscarLogros(l, j))?.let { l.imagenes(it, arte) }.orEmpty() }) }
        }, alLlegar)
    }

    /** Para una consola, con las palabras que ponga el usuario: vale el nombre de un juego o de un personaje. */
    suspend fun imagenesPorTexto(id: String, arte: Arte, texto: String, a: Ajustes, alLlegar: (List<Hallazgo>) -> Unit): List<String> {
        val c = Consolas.porId(id) ?: return emptyList()
        return reunir(buildList {
            fuentes(a, id).filter { !it.soloDatos && it.id != Steam.id }.forEach { f -> add(f.nombre to { f.imagenes(Consulta(texto, c, artes = setOf(arte)), arte) }) }
            if (arte == Arte.FONDO || arte == Arte.LOGO || arte == Arte.PORTADA) add("Steam" to { Steam.buscar(texto).take(6).let { l -> val suyas = runCatching { Steam.imagenes(l.map { it.app }) }.getOrDefault(emptyMap()); l.map { x -> val i = suyas[x.app]; Hallazgo(if (arte == Arte.FONDO) i?.fondo ?: Steam.fondo(x.app) else if (arte == Arte.LOGO) i?.logo ?: Steam.logo(x.app) else i?.portada ?: Steam.portada(x.app), "Steam", x.titulo) } }.filter { h -> runCatching { Red.pedir(h.url, "HEAD").correcta }.getOrDefault(false) } })
            add("Wikimedia" to { Commons.libre(texto, arte) })
        }, alLlegar)
    }

    suspend fun imagenesConsola(id: String, arte: Arte, a: Ajustes, juegos: List<Juego>, alLlegar: (List<Hallazgo>) -> Unit): List<String> {
        val c = Consolas.porId(id) ?: return emptyList()
        return reunir(buildList {
            // Los heros de tus propios juegos de esa consola suelen ser mejor fondo que una foto.
            if (arte == Arte.FONDO) add("Tus juegos" to { juegos.filter { it.consola == id }.mapNotNull { j -> datos(j)?.fondo?.let { Hallazgo(if (it.startsWith("/")) "file://$it" else it, "Tus juegos", j.titulo) } }.take(60) })
            add("Libretro" to { libretro.imagenesConsola(c, arte) })
            add("Wikimedia" to { Commons.consola(c, arte) })
            cuentas.romm?.let { s -> add("RomM" to { s.imagenesConsola(c, arte) }) }
            fuentes(a, "").filter { it.id != "libretro" && !it.soloDatos }.forEach { f -> add(f.nombre to { f.imagenesConsola(c, arte) }) }
        }, alLlegar)
    }

    private suspend fun reunir(sitios: List<Pair<String, () -> List<Hallazgo>>>, alLlegar: (List<Hallazgo>) -> Unit): List<String> = coroutineScope {
        val fallos = mutableListOf<String>()
        sitios.map { (nombre, pedir) ->
            launch {
                withContext(Dispatchers.IO) { runCatching(pedir) }.onSuccess { if (it.isNotEmpty()) alLlegar(it) }
                    .onFailure { e -> if (e is CancellationException) throw e; if (nombre.isNotEmpty()) fallos += "$nombre: ${e.message ?: "sin respuesta"}" }
            }
        }.joinAll()
        fallos
    }

    /** Pone la imagen elegida. Si la carátula es de otro juego, es que el nuestro estaba mal reconocido: se cambia la ficha entera. */
    suspend fun elegir(j: Juego, arte: Arte, h: Hallazgo) = porTurno(deImagenes(j)) {
        val ficha = fichas[j.id] ?: Datos()
        val nuevos = h.datos?.takeIf { arte == Arte.PORTADA && it.titulo != null && Buscar.clave(it.titulo!!) != Buscar.clave(datos(j)?.titulo ?: "") }
        val pedido = (nuevos ?: Datos()).poner(arte, h.url)
        val listo = withContext(Dispatchers.IO) { guardarImagenes(j, pedido, arte) }
        cambiarFicha(j, if (nuevos != null) listo.con(Datos(logros = ficha.logros)) else (fichas[j.id] ?: Datos()).poner(arte, listo.de(arte)), if (nuevos != null) Arte.entries else listOf(arte))
    }

    /** Dos cambios de lo mismo van uno detrás de otro, y queda el último que se pidió. */
    private val turnos = Turnos { Mutex() }
    private suspend fun <T> porTurno(recurso: String, f: suspend () -> T): T { cargada.await(); return turnos.con(recurso) { it.withLock { f() } } }
    private fun deImagenes(j: Juego) = "${j.consola}/${j.nombreArchivo}"

    /** Pone la ficha, la deja escrita y solo entonces quita las imágenes a las que sustituye. Si no se puede escribir, vuelve la de antes. */
    private suspend fun cambiarFicha(j: Juego, nueva: Datos, artes: List<Arte>) {
        val vieja = fichas[j.id]
        fichas[j.id] = nueva
        try { escribirFichas() } catch (e: Exception) {
            if (fichas[j.id] === nueva) { if (vieja == null) fichas.remove(j.id) else fichas[j.id] = vieja }
            withContext(NonCancellable + Dispatchers.IO) { artes.forEach { a -> nueva.de(a)?.takeIf { it.startsWith("/") && it != vieja?.de(a) }?.let { File(it).delete() } } }
            throw e
        }
        // Dos juegos con el mismo nombre de archivo comparten carpeta: la imagen que use el otro se queda.
        val usadas = fichas.values.flatMapTo(HashSet()) { d -> artes.mapNotNull { a -> d.de(a)?.takeIf { it.startsWith("/") } } }
        withContext(NonCancellable + Dispatchers.IO) { artes.forEach { a -> nueva.de(a)?.takeIf { it.startsWith("/") }?.let { r -> recambio(j, a).retirar(File(r)) { it.path in usadas } } } }
    }

    private fun recambio(j: Juego, arte: Arte) = Recambio(Caratulas.propias(j, arte), temporales) { esSuya(it, j.nombreArchivo) }

    /** Se abre en pequeño, que basta para saber si es una imagen y está entera sin gastar memoria. */
    private fun comprobarImagen(f: File) {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        if (o.outWidth <= 0 || o.outHeight <= 0) throw Ilegible("Ese archivo no es una imagen que Bisel pueda abrir")
        val chica = BitmapFactory.Options().apply { inSampleSize = (maxOf(o.outWidth, o.outHeight) / 128).coerceAtLeast(1) }
        (BitmapFactory.decodeFile(f.path, chica) ?: throw Ilegible("Ese archivo no es una imagen que Bisel pueda abrir")).recycle()
    }

    /** Baja el manual de RomM, de la primera fuente que lo tenga o de los sitios sin cuenta de [Manuales]. Nulo si no está en ninguna; si alguna ha fallado, su fallo. */
    suspend fun traerManual(j: Juego, a: Ajustes, alBajar: () -> Unit = {}): File? = withContext(Dispatchers.IO) {
        val c = consulta(j, titulo(j, a), emptySet())
        var fallo: Throwable? = null
        // Que un sitio no conteste no quita de mirar en los demás.
        fun <T> probar(que: () -> T): T? = runCatching(que).onFailure { if (it !is java.io.IOException) throw it; if (fallo == null) fallo = it }.getOrNull()
        val sitios = sequence {
            datos(j)?.manual?.let { yield(it) }
            fuentes(a, j.consola).forEach { f -> probar { f.manual(c) }?.let { yield(it) } }
            val archivo = Manuales.de(c).iterator()
            while (probar { archivo.hasNext() } == true) yield(archivo.next())
        }
        for (url in sitios) {
            ensureActive()
            alBajar()
            val f = File(Guias.propias(j), "${j.nombreArchivo}.pdf")
            f.parentFile!!.mkdirs()
            val obra = temporales.abrir(f.parentFile!!)
            try {
                val nuevo = File(obra, "manual")
                if (probar { Red.descargar(url, nuevo); true } == true && nuevo.inputStream().use { it.readNBytes(1024) }.toString(Charsets.ISO_8859_1).contains("%PDF")) { Archivos.sustituir(nuevo, f); return@withContext f }
            } finally { temporales.soltar(obra) }
        }
        fallo?.let { throw it }
        null
    }

    /** Copia una guía del usuario a la carpeta de ese juego. */
    suspend fun anadirGuia(j: Juego, f: File) { withContext(Dispatchers.IO) { val d = File(Guias.propias(j), j.nombreArchivo).apply { mkdirs() }; f.copyTo(File(d, f.name), true) } }

    /** Guarda el texto de una guía con ese juego. */
    fun guardarGuia(j: Juego, nombre: String, texto: String): File {
        val f = File(File(Guias.propias(j), j.nombreArchivo).apply { mkdirs() }, "$nombre.txt")
        val parte = File(f.path + ".parte")
        parte.writeText(texto)
        if (!parte.renameTo(f)) { parte.delete(); throw java.io.IOException("no se ha podido guardar la guía") }
        return f
    }

    /** Vuelve a la imagen que encuentre Bisel. */
    suspend fun quitar(j: Juego, arte: Arte) = porTurno(deImagenes(j)) {
        fichas[j.id]?.let { fichas[j.id] = it.poner(arte, null); escribirFichas() }
        buscados.remove(marca(j, arte.name))
        withContext(Dispatchers.IO) { Caratulas.propias(j, arte).listFiles()?.filter { esSuya(it.name, j.nombreArchivo) }?.forEach { it.delete() } }
        Unit
    }

    /** Copia una imagen del usuario a la carpeta de Bisel y la pone. */
    suspend fun propia(j: Juego, arte: Arte, f: File) = porTurno(deImagenes(j)) {
        val nueva = withContext(Dispatchers.IO) { recambio(j, arte).preparar({ "${j.nombreArchivo}.$it.${f.extension.lowercase()}" }, ::comprobarImagen) { f.copyTo(it) } }
        cambiarFicha(j, (fichas[j.id] ?: Datos()).poner(arte, nueva.absolutePath), listOf(arte))
    }

    suspend fun elegirConsola(id: String, arte: Arte, h: Hallazgo) = ponerConsola(id, arte, extension(h.url)) { deDonde(h.url) }

    /** Las imágenes de tus propios juegos ya están en la consola: se copian en vez de pedirse. */
    private fun deDonde(url: String): ByteArray = if (url.startsWith("file://")) File(url.removePrefix("file://")).readBytes() else Red.exigir(url, espera = 30_000).cuerpo

    suspend fun propiaConsola(id: String, arte: Arte, f: File) = ponerConsola(id, arte, f.extension.lowercase()) { f.readBytes() }

    private suspend fun ponerConsola(id: String, arte: Arte, ext: String, leer: () -> ByteArray) {
        porTurno("consola/$id/$arte") { withContext(Dispatchers.IO) { ponerElegida(id, arte, ext) { it.writeBytes(leer()) } } }
        leerConsolas()
    }

    private fun ponerElegida(id: String, arte: Arte, ext: String, llenar: (File) -> Unit) {
        val r = Recambio(File(Caratulas.carpetaConsola(id), arte.carpeta), temporales) { it.startsWith("elegida") }
        r.retirar(r.preparar({ "elegida.$it.$ext" }, ::comprobarImagen, llenar = llenar))
    }

    /** Pone el modelo que [traer] deje en el archivo que se le da. */
    suspend fun ponerModelo(id: String, credito: String, traer: (File) -> Unit) {
        porTurno("modelo/$id") {
            withContext(Dispatchers.IO) { Modelos.poner(File(Caratulas.carpetaConsola(id), "3d"), temporales, credito, traer = traer) }
        }
        leerConsolas()
    }

    /** Lo que se ha puesto de un paquete. */
    class Puesto(val consolas: Map<Arte, Int>, val juegos: Int, val apps: Int) { val total get() = consolas.values.sum() + juegos + apps }

    /** Reparte las imágenes de un paquete de Cocoon, de iiSU o suelto entre consolas, juegos y apps. Con [arte], todas son de esa clase. */
    suspend fun ponerPaquete(f: File, arte: Arte?, oscuro: Boolean, apps: List<Juego>, juegos: List<Juego>, avance: (Int, Int) -> Unit): Puesto {
        val deConsolas = HashMap<Arte, Int>()
        val nuevas = ArrayList<Triple<Juego, Arte, String>>()
        cargada.await()
        try { withContext(Dispatchers.IO) {
            PaqueteImagenes.leer(f, Caratulas.extensiones.toSet() + "gif") { sueltas ->
                val l = PaqueteImagenes.repartir(sueltas, arte, oscuro)
                fun claves(j: Juego) = setOf(Buscar.clave(j.titulo), Buscar.clave(j.nombreArchivo.replace(Regex("""[(\[].*"""), "")))
                val porNombre = HashMap<String, MutableList<Juego>>()
                (juegos + apps).forEach { j -> claves(j).filter { it.isNotEmpty() }.forEach { k -> porNombre.getOrPut(k) { ArrayList() } += j } }
                val porPaquete = (juegos + apps).filter { it.consola == Consolas.ANDROID }.associateBy { it.ruta }
                l.forEachIndexed { i, p ->
                    ensureActive()
                    avance(i, l.size)
                    val x = p.imagen
                    if (x.tamano > 120_000_000) return@forEachIndexed
                    val clase = p.arte ?: porForma(x)
                    val suyos = when {
                        p.app != null -> listOfNotNull(porPaquete[p.app])
                        p.juego != null -> porNombre[Buscar.clave(p.juego!!)].orEmpty().filter { p.consola == null || it.consola == p.consola!!.id }
                        else -> emptyList()
                    }
                    val copiar = { d: File -> x.abrir().use { de -> d.outputStream().use { de.copyTo(it, 256 * 1024) } }; Unit }
                    // Una que no se pueda abrir no estropea el resto del paquete.
                    try {
                        if (p.app == null && p.juego == null && p.consola != null) { ponerElegida(p.consola!!.id, clase, x.extension, copiar); deConsolas.merge(clase, 1, Int::plus) }
                        else suyos.forEach { j -> nuevas += Triple(j, clase, recambio(j, clase).preparar({ "${j.nombreArchivo}.$it.${x.extension}" }, ::comprobarImagen, llenar = copiar).absolutePath) }
                    } catch (e: Ilegible) { Log.i("Bisel", "paquete, ${p.juego ?: p.app ?: p.consola?.id}: ${e.message}") }
                }
            }
        } } catch (e: Exception) {
            // Nadie las usa todavía.
            withContext(NonCancellable + Dispatchers.IO) { nuevas.forEach { File(it.third).delete() } }
            leerConsolas()
            throw e
        }
        nuevas.groupBy { it.first }.forEach { (j, l) -> porTurno(deImagenes(j)) { fichas[j.id] = l.fold(fichas[j.id] ?: Datos()) { d, (_, a, r) -> d.poner(a, r) } } }
        if (nuevas.isNotEmpty()) escribirFichas()
        leerConsolas()
        val (enApps, enJuegos) = nuevas.map { it.first }.distinct().partition { j -> apps.any { it.id == j.id } }
        return Puesto(deConsolas, enJuegos.size, enApps.size)
    }

    /** Sin nada que diga qué es: las cuadradas son iconos, las altas carátulas y las anchas fondos. */
    private fun porForma(x: PaqueteImagenes.Imagen): Arte {
        val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { x.abrir().use { android.graphics.BitmapFactory.decodeStream(it.buffered(), null, o) } }
        val r = if (o.outHeight > 0) o.outWidth.toFloat() / o.outHeight else 1.8f
        return if (r < .85f) Arte.PORTADA else if (r < 1.2f) Arte.ICONO else Arte.FONDO
    }

    /** Copia los fondos y los sonidos de un tema a la carpeta de Bisel. Devuelve los dos fondos: principal y de arriba. */
    suspend fun ponerTema(f: File): Pair<File?, File?> = withContext(Dispatchers.IO) {
        PaqueteImagenes.conTema(f) { t ->
            if (t == null) return@conTema null to null
            val d = File(publica, "temas/${Buscar.clave(t.nombre).ifEmpty { "tema" }}").apply { mkdirs() }
            fun copia(x: PaqueteImagenes.Imagen?, nombre: String): File? = x?.let { i -> File(d, "$nombre.${System.currentTimeMillis() / 1000}.${i.extension}").also { s -> i.abrir().use { de -> s.outputStream().use { de.copyTo(it) } } } }
            if (t.sonidos.isNotEmpty()) {
                val s = File(publica, "sonidos").apply { deleteRecursively(); mkdirs() }
                t.sonidos.forEach { (n, x) -> if (n in Sonidos.nombres) x.abrir().use { de -> File(s, "$n.${x.extension}").outputStream().use { de.copyTo(it) } } }
            }
            copia(t.principal, "abajo") to copia(t.externo, "arriba")
        }
    }

    fun creditoModelo(id: String): String = Caratulas.modelo(id)?.let(Modelos::credito).orEmpty()

    suspend fun quitarModelo(id: String) { porTurno("modelo/$id") { withContext(Dispatchers.IO) { File(Caratulas.carpetaConsola(id), "3d").deleteRecursively() } }; leerConsolas() }

    suspend fun quitarConsola(id: String, arte: Arte) {
        porTurno("consola/$id/$arte") { withContext(Dispatchers.IO) { File(Caratulas.carpetaConsola(id), arte.carpeta).listFiles()?.filter { it.name.startsWith("elegida") }?.forEach { it.delete() } } }
        leerConsolas()
    }

    /** Fotos y logos de las consolas que hay en la biblioteca, si el aspecto los usa. Una vez descargados no se vuelven a pedir. */
    private suspend fun completarConsolas(ids: List<String>, a: Ajustes) {
        val clases = buildList { if (a.imagenConsolas.conFoto) add(Arte.PORTADA); if (a.conLogosDeConsola) add(Arte.LOGO) }
        // Las que se bajaron antes de saber quitarles el blanco.
        if (withContext(Dispatchers.IO) { ids.count { id -> runCatching { sinBlanco(File(Caratulas.carpetaConsola(id), Arte.PORTADA.carpeta)) }.getOrDefault(false) } } > 0) leerConsolas()
        val faltan = clases.flatMap { arte -> ids.mapNotNull { Consolas.porId(it) }.filter { Caratulas.autoConsola(it.id, arte) == null && Caratulas.elegidaConsola(it.id, arte) == null }.map { it to arte } }
        if (faltan.isEmpty()) return
        paso = "Imágenes de consolas"
        withContext(Dispatchers.IO) {
            faltan.forEach { (c, arte) ->
                ensureActive()
                runCatching {
                    val h = Commons.elegidas(c, arte).firstOrNull() ?: return@runCatching
                    val f = File(Caratulas.carpetaConsola(c.id), "${arte.carpeta}/auto.${extension(h.url)}")
                    val datos = Red.exigir(h.url, espera = 30_000).cuerpo
                    Archivos.escribir(f) { it.writeBytes(datos) }
                    if (arte == Arte.PORTADA) { File(f.parentFile, ".sinblanco").delete(); sinBlanco(f.parentFile!!) }
                }
            }
        }
        leerConsolas()
    }

    /** Si la foto que se descargó sola viene sobre un papel blanco, lo recorta. Se mira una vez. */
    private fun sinBlanco(carpeta: File): Boolean {
        val visto = File(carpeta, ".sinblanco")
        val f = carpeta.listFiles()?.firstOrNull { it.name.startsWith("auto.") && it.extension.lowercase() in listOf("png", "jpg", "jpeg", "webp") } ?: return false
        if (visto.exists()) return false
        val m = BitmapFactory.decodeFile(f.path) ?: return false
        val px = IntArray(m.width * m.height)
        m.getPixels(px, 0, m.width, 0, 0, m.width, m.height)
        val hecho = com.bisel.nucleo.Recorte.quitarBlanco(px, m.width, m.height)
        if (hecho) {
            val nueva = File(carpeta, "auto.png")
            Archivos.escribir(nueva) { d -> d.outputStream().use { android.graphics.Bitmap.createBitmap(px, m.width, m.height, android.graphics.Bitmap.Config.ARGB_8888).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
            if (f != nueva) f.delete()
        }
        visto.writeText("")
        return hecho
    }

    /** Al cambiar el aspecto a uno que enseña consolas, se traen sus imágenes sin esperar a la próxima búsqueda. */
    fun completarConsolas(juegos: List<Juego>, a: Ajustes) { ambito.launch { if (trabajo?.isActive != true) try { completarConsolas(juegos.map { it.consola }.distinct(), a) } finally { paso = null } } }

    private fun extension(url: String) = url.substringBefore('?').substringAfterLast('.').lowercase().takeIf { it in Caratulas.extensiones } ?: "jpg"

    /** Descarga las imágenes a Bisel/media, con la misma estructura que usa ES-DE. Si falla la red, queda la dirección. */
    /** [elegida]: la que se ha escogido a mano. Las de esa vez se ponen junto a las de antes, que se retiran luego, y si falla la elegida se sabe por qué. */
    private fun guardarImagenes(j: Juego, d: Datos, elegida: Arte? = null): Datos {
        val sustituir = elegida != null
        fun bajar(url: String?, arte: Arte): String? {
            if (url == null || !url.startsWith("http")) return url
            // De lo que no está en la consola solo se guarda la dirección, para no llenarla de imágenes de juegos sin bajar.
            if (j.remoto != null && !sustituir && "password" !in url) return url
            return try {
                val r = Red.exigir(url, espera = 30_000)
                // Una marca de tiempo en el nombre evita que la pantalla enseñe la imagen anterior.
                if (sustituir) recambio(j, arte).preparar({ "${j.nombreArchivo}.$it.${extension(url)}" }, ::comprobarImagen) { it.writeBytes(r.cuerpo) }.absolutePath
                else File(Caratulas.propias(j, arte), "${j.nombreArchivo}.${extension(url)}").also { f -> Archivos.escribir(f) { it.writeBytes(r.cuerpo) } }.absolutePath
            } catch (e: FalloRed) {
                if (arte == elegida) throw e
                // Si no existe, no hay nada que guardar para luego.
                url.takeUnless { "password" in it || e.codigo in listOf(403, 404, 410) }
            } catch (e: Exception) {
                if (arte == elegida) throw e
                url.takeUnless { "password" in it }
            }
        }
        // La elegida, la primera: si falla, no se ha bajado nada más.
        elegida?.let { a -> val r = bajar(d.de(a), a); return Arte.entries.filter { it != a }.fold(d.poner(a, r)) { x, arte -> x.poner(arte, bajar(x.de(arte), arte)) } }
        return Arte.entries.fold(d) { x, arte -> x.poner(arte, bajar(x.de(arte), arte)) }
    }

    /** Imagen de ese juego y no de otro que empieza igual: "Super Smash Bros" y "Super Smash Bros. Melee". */
    private fun esSuya(archivo: String, nombre: String) = archivo.startsWith("$nombre.") && Regex("""(\d+\.)?(png|jpe?g|webp|gif)""").matches(archivo.removePrefix("$nombre."))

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
                cargada.await()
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
            Archivos.md5(rom)
        } else null
        return RetroLogros.emparejar(j.titulo, huella, lista)
    }

    fun admiteLogros(j: Juego) = cuentas.logros != null && RetroLogros.admite(j.consola) && j.id !in sinLogros

    companion object {
        private const val TEXTO = "TEXTO"

        /** De estas no sale ninguna descripción. */
        private val soloImagenes = setOf("steamgriddb", "libretro")

        val nombres = mapOf("romm" to "RomM", "steamgriddb" to "SteamGridDB", "screenscraper" to "ScreenScraper", "igdb" to "IGDB", "libretro" to "Libretro", "steam" to "Steam", "wikipedia" to "Wikipedia", "libretrodb" to "Fichas de Libretro")

        /** Carpeta pública de Bisel: sobrevive a una reinstalación. */
        val publica get() = File(Environment.getExternalStorageDirectory(), "Bisel")
    }
}
