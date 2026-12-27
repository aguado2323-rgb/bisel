package com.bisel.nucleo

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Cómo se llama un juego en las carpetas de partidas de cada familia de emuladores. */
enum class Codigo(val patron: String) { SWITCH("[0-9A-Fa-f]{16}"), N3DS("[0-9A-Fa-f]{8}"), SONY("[A-Z]{4}[0-9]{5}") }

/** Dónde y cómo guarda sus partidas un emulador. */
data class ReglaPartidas(
    /** Raíces posibles, relativas al almacenamiento. {rom} es la carpeta de la ROM. */
    val rutas: List<String>,
    /** Final de la raíz que la identifica: si el usuario elige una carpeta de más arriba, se busca dentro. */
    val cola: String = "",
    val modo: Modo = Modo.CARPETA,
    /** Niveles que cambian en cada instalación: el usuario en Switch, id0 e id1 en 3DS. */
    val perfil: Int = 0,
    /** Carpetas de un juego dentro del perfil, con {codigo}, {codigo}* o {extra}. */
    val carpetas: List<String> = emptyList(),
    val codigo: Codigo? = null,
    /** El perfil de ceros guarda lo común a todos los usuarios y va aparte. */
    val comun: Boolean = false,
    val extensiones: Set<String> = emptySet()
) {
    enum class Modo { ARCHIVO, CARPETA }

    /** Si esas carpetas tienen la forma de un perfil. Junto a ellos los emuladores guardan también cachés y registros. */
    fun esPerfil(p: String): Boolean = when {
        perfil == 0 -> p.isEmpty()
        codigo == Codigo.SWITCH -> Regex("[0-9A-Fa-f]{16}/([0-9A-Fa-f]{16}|[0-9A-Fa-f]{32})").matches(p)
        codigo == Codigo.N3DS -> Regex("[0-9A-Fa-f]{32}/[0-9A-Fa-f]{32}").matches(p)
        else -> p.count { it == '/' } == perfil - 1
    }
}

data class Marca(val fecha: Long, val tamano: Long)

/** Una carpeta o archivo de partida: [perfil]/[ruta] desde la raíz. */
data class Unidad(val perfil: String, val ruta: String) {
    val entera: String get() = if (perfil.isEmpty()) ruta else "$perfil/$ruta"
}

/** Partida lista para viajar: sin nada que dependa de la consola en la que se creó. */
class PaquetePartida(val emulador: String, val codigo: String, val perfil: String, val archivos: Map<String, ByteArray>) {
    /** Igual contenido, igual huella, en cualquier consola. */
    val huella: String by lazy {
        val d = MessageDigest.getInstance("SHA-1")
        archivos.toSortedMap().forEach { (n, b) -> d.update(n.toByteArray()); d.update(0); d.update(b.size.toString().toByteArray()); d.update(0); d.update(b) }
        d.digest().joinToString("") { "%02x".format(it) }
    }

    /** Lo deja en [f] para enviarlo, sin tener el .zip entero en la memoria. Falla antes de crear algo que luego [leer] no aceptaría o que no cabría en una petición. */
    fun zip(f: File) {
        comprobar(Limites())
        f.outputStream().buffered(64 * 1024).use(::escribir)
        if (f.length() > TRANSPORTE) throw IOException("La partida ocupa demasiado para sincronizarla")
    }

    /** No cierra [salida]. */
    fun escribir(salida: OutputStream) {
        comprobar(Limites())
        val z = ZipOutputStream(salida)
        fun poner(nombre: String, b: ByteArray) { z.putNextEntry(ZipEntry(nombre).apply { time = 315_532_800_000L }); z.write(b); z.closeEntry() }
        poner(FICHA, ficha())
        archivos.toSortedMap().forEach(::poner)
        z.finish()
        z.flush()
    }

    /** Si en [f] se puede leer exactamente esto. Se compara según se lee: no hace falta sitio para otra copia. */
    fun estaEn(f: File): Boolean = comparar(f).let { it != null && it.emulador == emulador && it.codigo == codigo && it.perfil == perfil }

    /** Si lo que lleva dentro [f] es lo mismo, que es cuando las huellas coinciden. No carga la otra partida. */
    fun igualQue(f: File): Boolean = runCatching { comparar(f) }.getOrNull() != null

    private fun comparar(f: File): Ficha? {
        val vistos = HashSet<String>()
        val suya = recorrer(f) { nombre, entrada, _ ->
            val mio = archivos[nombre] ?: throw IOException("El paquete está dañado")
            val trozo = ByteArray(64 * 1024)
            var i = 0
            while (true) {
                val n = entrada.read(trozo)
                if (n < 0) break
                if (i + n > mio.size || (0 until n).any { trozo[it] != mio[i + it] }) throw IOException("El paquete está dañado")
                i += n
            }
            if (i != mio.size) throw IOException("El paquete está dañado")
            vistos += nombre
            i.toLong()
        }
        return suya.takeIf { vistos.size == archivos.size }
    }

    private fun ficha() = buildJsonObject { put("version", 2); put("emulador", emulador); put("codigo", codigo); put("perfil", perfil) }.toString().toByteArray()

    /** Lo que tiene que cumplir un paquete, se esté creando o leyendo. */
    private fun comprobar(l: Limites) {
        if (archivos.isEmpty()) throw IOException("La partida del servidor está vacía")
        if (archivos.keys.any { !segura(it) || it == FICHA } || perfil.isNotEmpty() && !segura(perfil)) throw IOException("El paquete contiene rutas no válidas")
        if (archivos.size > l.archivos || archivos.values.sumOf { it.size.toLong() } > l.datos || ficha().size > l.ficha) throw IOException("El paquete es demasiado grande")
    }

    /** Lo que cabe en un paquete. La ficha va aparte: lo que ocupa no se le quita a la partida. */
    class Limites(val datos: Long = MAXIMO, val ficha: Int = 64 * 1024, val archivos: Int = 16_384)

    /** De quién es un paquete, sin lo que lleva dentro. */
    class Ficha(val emulador: String, val codigo: String, val perfil: String)

    companion object {
        private const val FICHA = ".bisel.json"
        /** De partida, sin contar la ficha. */
        const val MAXIMO = 64L * 1024 * 1024
        /** Del .zip entero, que con datos que no se comprimen ocupa algo más que ellos. */
        const val TRANSPORTE = MAXIMO + 4 * 1024 * 1024

        private fun segura(ruta: String) = !(ruta.startsWith("/") || '\\' in ruta || '\u0000' in ruta || ruta.split('/').any { it == ".." || it == "." || it.isEmpty() })

        fun leer(datos: ByteArray): PaquetePartida = leer(ByteArrayInputStream(datos), cuantas = entradas(datos.copyOfRange((datos.size - COLA).coerceAtLeast(0), datos.size)))

        fun leer(f: File): PaquetePartida {
            val archivos = LinkedHashMap<String, ByteArray>()
            val l = Limites()
            val suya = recorrer(f, l) { nombre, e, queda -> hasta(e, queda).also { archivos[nombre] = it }.size.toLong() }
            return PaquetePartida(suya.emulador, suya.codigo, suya.perfil, archivos).also { it.comprobar(l) }
        }

        /** Se comprueba entero antes de tocar nada: un .zip dañado o tramposo no llega a escribirse. Deja de leer en cuanto se pasa de [l]. */
        internal fun leer(entrada: InputStream, l: Limites = Limites(), cuantas: Int? = null): PaquetePartida {
            val archivos = LinkedHashMap<String, ByteArray>()
            val suya = recorrer(entrada, l, cuantas) { nombre, e, queda -> hasta(e, queda).also { archivos[nombre] = it }.size.toLong() }
            return PaquetePartida(suya.emulador, suya.codigo, suya.perfil, archivos).also { it.comprobar(l) }
        }

        /** Lee el paquete entero, con las mismas exigencias que [leer], y no se queda con nada. Falla si no vale. */
        fun mirar(f: File): Ficha {
            val trozo = ByteArray(64 * 1024)
            var hay = false
            val suya = recorrer(f) { _, e, queda ->
                var suma = 0L
                while (true) { val n = e.read(trozo); if (n < 0) break; suma += n; if (suma > queda) throw IOException("El paquete es demasiado grande") }
                hay = true
                suma
            }
            if (!hay) throw IOException("La partida del servidor está vacía")
            if (suya.perfil.isNotEmpty() && !segura(suya.perfil)) throw IOException("El paquete contiene rutas no válidas")
            return suya
        }

        private fun recorrer(f: File, l: Limites = Limites(), recibir: (String, InputStream, Long) -> Long): Ficha {
            if (f.length() > TRANSPORTE) throw IOException("El paquete es demasiado grande")
            val cola = RandomAccessFile(f, "r").use { r -> ByteArray(minOf(r.length(), COLA.toLong()).toInt()).also { r.seek(r.length() - it.size); r.readFully(it) } }
            return f.inputStream().buffered().use { recorrer(it, l, entradas(cola), recibir) }
        }

        private const val COLA = 22 + 0xFFFF

        /**
         * Cuántas entradas dice tener un .zip, que va escrito al final. Sin ese final está cortado, y hay que mirarlo aparte: a
         * un .zip al que le falta lo último, Java lo lee como si tuviera menos archivos, y una partida a medias parecería buena.
         */
        private fun entradas(cola: ByteArray): Int {
            fun dos(i: Int) = (cola[i].toInt() and 0xFF) or ((cola[i + 1].toInt() and 0xFF) shl 8)
            for (i in cola.size - 22 downTo 0) if (dos(i) == 0x4B50 && dos(i + 2) == 0x0605 && i + 22 + dos(i + 20) == cola.size) return dos(i + 10)
            throw IOException("El paquete está dañado")
        }

        /** Lo que se entrega de cada archivo es su nombre, lo que lleva y cuánto cabe todavía. [recibir] devuelve lo que ha ocupado. */
        private fun recorrer(entrada: InputStream, l: Limites, esperadas: Int?, recibir: (String, InputStream, Long) -> Long): Ficha {
            val nombres = HashSet<String>()
            var ficha: ByteArray? = null
            var total = 0L
            var cuantas = 0
            ZipInputStream(entrada).use { z ->
                while (true) {
                    val e = z.nextEntry ?: break
                    // La ficha no cuenta entre los archivos. Las carpetas sí: también cuesta recorrerlas.
                    if (++cuantas > l.archivos + 1) throw IOException("El paquete es demasiado grande")
                    if (e.isDirectory) { hasta(z, 0); continue }
                    val nombre = e.name
                    if (!segura(nombre)) throw IOException("El paquete contiene rutas no válidas")
                    if (nombre == FICHA) {
                        if (ficha != null) throw IOException("El paquete está dañado")
                        ficha = hasta(z, l.ficha.toLong())
                        continue
                    }
                    if (!nombres.add(nombre)) throw IOException("El paquete está dañado")
                    total += recibir(nombre, z, l.datos - total)
                }
            }
            if (esperadas != null && cuantas != esperadas) throw IOException("El paquete está dañado")
            val f = ficha?.let { runCatching { Json.parseToJsonElement(it.toString(Charsets.UTF_8)) }.getOrNull() }.objeto ?: throw NoEsDeBisel()
            return Ficha(f.texto("emulador") ?: "", f.texto("codigo") ?: "", f.texto("perfil") ?: "")
        }

        /**
         * Lo que queda de una entrada, sin guardar nunca más de [limite]. Por trozos que se sueltan al juntarlos: una lista
         * que crece doblándose llegaría al triple con una partida grande.
         */
        private fun hasta(z: InputStream, limite: Long): ByteArray {
            val trozos = ArrayDeque<ByteArray>()
            val trozo = ByteArray(64 * 1024)
            var suma = 0
            while (true) {
                val n = z.read(trozo)
                if (n < 0) break
                if (suma + n > limite) throw IOException("El paquete es demasiado grande")
                trozos += trozo.copyOf(n)
                suma += n
            }
            if (trozos.size == 1) return trozos.first()
            val todo = ByteArray(suma)
            var i = 0
            while (trozos.isNotEmpty()) trozos.removeFirst().let { it.copyInto(todo, i); i += it.size }
            return todo
        }
    }
}

/** Un .zip que puede estar bien, pero que ha hecho otro. */
class NoEsDeBisel : IOException("Esa partida no la guardó Bisel")

/**
 * Reconoce qué archivos son la partida de un juego. Se guía por el código del juego, que da RomM, el
 * nombre del archivo o lo que cambia mientras se juega. Si no está claro, no se toca nada.
 */
object Partidas {
    private const val PERFIL = "perfil"
    private const val COMUN = "comun"

    /** Saca el código de un texto: el identificador de RomM o el nombre de la ROM. */
    fun codigo(tipo: Codigo, texto: String?): String? {
        if (texto == null) return null
        return when (tipo) {
            Codigo.SWITCH -> Regex("(?<![0-9A-Fa-f])01[0-9A-Fa-f]{14}(?![0-9A-Fa-f])").find(texto)?.value?.uppercase()?.let { id ->
                // Las actualizaciones acaban en 800 y el DLC suma 0x1000: la partida siempre es del juego base.
                val n = id.toULong(16)
                val base = when (id.takeLast(3)) { "000" -> n; "800" -> n - 0x800u; else -> (n and 0xFFFu.toULong().inv()) - 0x1000u }
                "%016X".format(base.toLong())
            }
            Codigo.N3DS -> Regex("(?i)(?<![0-9a-f])0004[0-9a-f]{4}/?([0-9a-f]{8})(?![0-9a-f])").find(texto)?.groupValues?.get(1)?.uppercase()
            Codigo.SONY -> Regex("(?i)(?<![a-z0-9])([a-z]{4})[-_]?([0-9]{5})(?![0-9])").find(texto)?.let { (it.groupValues[1] + it.groupValues[2]).uppercase() }
        }
    }

    private fun extra(codigo: String) = "%08X".format(codigo.toLong(16) shr 8)

    private class Plantilla(val regex: Regex, val trozos: Int, val esExtra: Boolean)

    private fun plantillas(r: ReglaPartidas): List<Plantilla> = r.carpetas.map { c ->
        val patron = c.split('/').joinToString("/") { t ->
            when {
                t == "{extra}" -> "(${r.codigo!!.patron})"
                t.startsWith("{codigo}") -> "(${r.codigo!!.patron})" + t.removePrefix("{codigo}").let { if (it == "*") "[^/]*" else Regex.escape(it) }
                else -> Regex.escape(t)
            }
        }
        Plantilla(Regex(patron), c.count { it == '/' } + 1, "{extra}" in c)
    }

    /** Código y carpeta a los que pertenece un archivo. */
    private fun clasificar(ruta: String, r: ReglaPartidas, ps: List<Plantilla>): Triple<String, Unidad, Boolean>? {
        val t = ruta.split('/')
        if (t.any { it.startsWith(".") } || !r.esPerfil(t.take(r.perfil).joinToString("/"))) return null
        for (p in ps) {
            if (t.size <= r.perfil + p.trozos) continue
            val dentro = t.subList(r.perfil, r.perfil + p.trozos).joinToString("/")
            val m = p.regex.matchEntire(dentro) ?: continue
            return Triple(m.groupValues[1].uppercase(), Unidad(t.take(r.perfil).joinToString("/"), dentro), p.esExtra)
        }
        return null
    }

    /** Todas las carpetas o archivos que son partida de ese juego. */
    fun unidades(archivos: Collection<String>, r: ReglaPartidas, codigo: String): Set<Unidad> {
        if (r.modo == ReglaPartidas.Modo.ARCHIVO) return archivos.filter { esDe(it, r, codigo) }.map { Unidad(it.substringBeforeLast('/', ""), it.substringAfterLast('/')) }.toSet()
        val ps = plantillas(r)
        val e = if (r.codigo == Codigo.N3DS) extra(codigo) else null
        return archivos.mapNotNull { clasificar(it, r, ps) }.filter { (c, _, esExtra) -> if (esExtra) c == e else c == codigo.uppercase() }.map { it.second }.toSet()
    }

    private fun esDe(ruta: String, r: ReglaPartidas, nombre: String) = ruta.substringAfterLast('/').let { a -> a.substringBeforeLast('.') == nombre && a.substringAfterLast('.').lowercase() in r.extensiones }

    fun cambiados(antes: Map<String, Marca>, ahora: Map<String, Marca>): Set<String> = ahora.filter { (k, v) -> antes[k] != v }.keys

    /** El juego al que pertenece lo que ha cambiado. Nulo si no se reconoce o si hay más de uno. */
    fun aprender(cambiados: Collection<String>, r: ReglaPartidas): String? {
        val ps = plantillas(r)
        return cambiados.mapNotNull { clasificar(it, r, ps) }.filter { !it.third }.map { it.first }.distinct().singleOrNull()
    }

    private fun esComun(perfil: String, r: ReglaPartidas) = r.comun && perfil.substringAfterLast('/').all { it == '0' }

    /**
     * De todos los perfiles que tienen partida de este juego, el que se usa: el último en el que se ha
     * escrito. Lo común va siempre.
     */
    fun elegir(us: Set<Unidad>, marcas: Map<String, Marca>, r: ReglaPartidas): Set<Unidad> {
        val (comunes, propias) = us.partition { esComun(it.perfil, r) }
        val perfil = propias.map { it.perfil }.distinct().maxByOrNull { p -> ultima(marcas, p, propias.filter { it.perfil == p }.map { it.entera }) }
        return (comunes + propias.filter { it.perfil == perfil }).toSet()
    }

    /** La última vez que se escribió en esas unidades. Cero si no hay ninguna. */
    fun ultima(us: Collection<Unidad>, marcas: Map<String, Marca>): Long = if (us.isEmpty()) 0 else ultima(marcas, "", us.map { it.entera })

    fun ocupan(us: Collection<Unidad>, marcas: Map<String, Marca>): Long = us.sumOf { u -> marcas.filterKeys { it == u.entera || it.startsWith(u.entera + "/") }.values.sumOf { it.tamano } }

    /**
     * En PSP, los juegos que se instalan en la memoria lo hacen junto a las partidas y con el mismo código.
     * Se distinguen por su PARAM.SFO, que no lleva los campos de una partida.
     */
    fun esInstalacion(sfo: ByteArray): Boolean = String(sfo, Charsets.ISO_8859_1).let { "SAVEDATA_PARAMS" !in it && "SAVEDATA_FILE_LIST" !in it }

    /** RetroArch pone las partidas en una carpeta con el nombre del núcleo, parecido al de su archivo: "Mupen64Plus-Next" y "mupen64plus_next_gles3". */
    fun esDelNucleo(carpeta: String, nucleo: String?): Boolean {
        fun limpio(t: String) = t.lowercase().filter { it.isLetterOrDigit() }
        val c = limpio(carpeta.substringAfterLast('/'))
        return nucleo != null && c.length >= 3 && limpio(nucleo).startsWith(c)
    }

    private fun ultima(marcas: Map<String, Marca>, perfil: String, dentro: List<String>? = null): Long =
        marcas.filterKeys { k -> if (dentro != null) dentro.any { k == it || k.startsWith("$it/") } else perfil.isEmpty() || k.startsWith("$perfil/") }.values.maxOfOrNull { it.fecha } ?: 0

    /** Convierte la copia local [en] de las unidades en un paquete sin rutas propias de la consola. */
    fun empaquetar(en: File, us: Collection<Unidad>, r: ReglaPartidas, emulador: String, codigo: String): PaquetePartida {
        val archivos = LinkedHashMap<String, ByteArray>()
        var total = 0L
        val tope = PaquetePartida.Limites()
        us.forEach { u ->
            val base = File(en, u.entera)
            val papel = if (esComun(u.perfil, r)) COMUN else PERFIL
            (if (base.isDirectory) base.walkTopDown().filter { it.isFile }.toList() else listOf(base).filter { it.isFile }).forEach { f ->
                total += f.length()
                if (total > tope.datos || archivos.size >= tope.archivos) throw IOException("La partida ocupa demasiado para sincronizarla")
                val resto = f.path.removePrefix(base.path).trimStart('/')
                archivos["$papel/${u.ruta}" + if (resto.isEmpty()) "" else "/$resto"] = f.readBytes()
            }
        }
        return PaquetePartida(emulador, codigo, us.firstOrNull { !esComun(it.perfil, r) }?.perfil ?: "", archivos)
    }

    /** Dónde va cada archivo del paquete en esta consola. */
    fun colocar(p: PaquetePartida, r: ReglaPartidas, marcas: Map<String, Marca>, actuales: Set<Unidad>): Map<String, ByteArray> {
        val mio = actuales.firstOrNull { !esComun(it.perfil, r) }?.perfil ?: if (r.modo == ReglaPartidas.Modo.ARCHIVO) p.perfil else if (r.perfil == 0) "" else {
            marcas.keys.map { it.split('/') }.filter { it.size > r.perfil }.map { it.take(r.perfil).joinToString("/") }.distinct().filter { r.esPerfil(it) && !esComun(it, r) }
                .maxByOrNull { ultima(marcas, it) } ?: throw IOException("Abre el juego una vez en esta consola para que el emulador cree su carpeta, y vuelve a intentarlo.")
        }
        return p.archivos.mapKeys { (k, _) ->
            val (papel, ruta) = k.substringBefore('/') to k.substringAfter('/')
            val perfil = when {
                papel == PERFIL -> mio
                papel == COMUN && r.comun -> marcas.keys.firstOrNull { esComun(it.split('/').take(r.perfil).joinToString("/"), r) }?.split('/')?.take(r.perfil)?.joinToString("/") ?: "0".repeat(16) + "/" + "0".repeat(32)
                else -> throw IOException("Esa partida es de otro emulador")
            }
            if (perfil.isEmpty()) ruta else "$perfil/$ruta"
        }.also { destinos ->
            // Lo que llega solo puede escribir en la partida de este juego.
            val validas = unidades(destinos.keys, r, p.codigo)
            if (destinos.keys.any { d -> validas.none { d == it.entera || d.startsWith(it.entera + "/") } }) throw IOException("El paquete contiene archivos que no son de este juego")
        }
    }

    /** La raíz de verdad cuando el usuario elige una carpeta de más arriba o de más abajo. Nulo si no es la buena. */
    fun buscarRaiz(elegida: File, r: ReglaPartidas): File? {
        if (r.cola.isEmpty()) return elegida.takeIf { it.isDirectory }
        val cola = r.cola.split('/')
        for (k in cola.size downTo 0) {
            // La elegida ya contiene los k primeros tramos de la cola.
            val hechos = cola.take(k).joinToString("/")
            if (k > 0 && !(elegida.path.replace('\\', '/') + "/").endsWith("/$hechos/")) continue
            val f = if (k == cola.size) elegida else File(elegida, cola.drop(k).joinToString("/"))
            if (f.isDirectory) return f
        }
        return elegida.listFiles()?.filter { it.isDirectory && !it.name.startsWith(".") }?.map { File(it, r.cola) }?.singleOrNull { it.isDirectory }
    }

    enum class Accion { NADA, SUBIR, BAJAR, PREGUNTAR }

    /**
     * Qué hacer con lo local y lo del servidor. [subida] y [remotaVista] son la huella y la fecha de la
     * última vez que coincidieron en esta consola.
     */
    fun decidir(local: String?, subida: String?, remota: Long?, remotaVista: Long): Accion {
        // Sin nada en el servidor da igual lo que se subiera antes: puede ser otro, o estar recién instalado.
        val haCambiadoAqui = local != null && (local != subida || remota == null)
        val haCambiadoAlli = remota != null && remota > remotaVista
        return when {
            haCambiadoAqui && haCambiadoAlli -> Accion.PREGUNTAR
            haCambiadoAqui -> Accion.SUBIR
            haCambiadoAlli -> Accion.BAJAR
            else -> Accion.NADA
        }
    }
}

/** Lectura y escritura en la carpeta de partidas de un emulador. */
interface Acceso {
    fun existe(raiz: String): Boolean
    fun listar(raiz: String): Map<String, Marca>

    /** Copia esas unidades a [destino], con la misma ruta relativa. */
    fun traer(raiz: String, unidades: Collection<String>, destino: File)

    /**
     * Quita unas unidades y pone lo que hay en [nuevo]. O sale todo bien o queda como estaba: lo nuevo se
     * prepara al lado, lo viejo se aparta y solo se borra al final.
     */
    fun sustituir(raiz: String, quitar: Collection<String>, nuevo: File)

    companion object {
        const val NUEVA = ".bisel-nueva"
        const val VIEJA = ".bisel-vieja"
        /** Dentro de [VIEJA]: lo que se quita y lo que se pone, y la marca de que ya está todo en su sitio. */
        const val LISTA = ".unidades"
        const val LISTO = ".listo"
        const val LIMPIO = ".limpio"

        fun lista(quitar: Collection<String>, poner: Collection<String>) = (quitar.map { "Q $it" } + poner.map { "P $it" }).joinToString("") { it + "\n" }

        fun archivos(f: File): List<String> = f.walkTopDown().filter { it.isFile }.map { it.path.removePrefix(f.path).trimStart('/') }.toList()
    }
}

/** Carpetas que la app puede leer directamente. */
object AccesoDirecto : Acceso {
    override fun existe(raiz: String) = File(raiz).isDirectory

    override fun listar(raiz: String): Map<String, Marca> {
        val r = File(raiz)
        recuperar(r)
        return r.walkTopDown().maxDepth(9).onEnter { it == r || !it.name.startsWith(".bisel-") }.filter { it.isFile }.associate { it.path.removePrefix(r.path).trimStart('/') to Marca(it.lastModified(), it.length()) }
    }

    override fun traer(raiz: String, unidades: Collection<String>, destino: File) = unidades.forEach { u ->
        val de = File(raiz, u)
        val a = File(destino, u)
        a.parentFile?.mkdirs()
        if (de.isDirectory) { if (!de.copyRecursively(a, true)) throw IOException("No se puede leer la partida") } else if (de.isFile) de.copyTo(a, true)
    }

    /**
     * Un corte a mitad de un cambio deja la lista de lo que se iba a mover. Si no se llegó a terminar, se quita
     * lo nuevo y vuelve lo viejo entero, nunca una mezcla de los dos. Lo apartado no se borra hasta conseguirlo.
     */
    private fun recuperar(r: File) {
        val vieja = File(r, Acceso.VIEJA)
        val nueva = File(r, Acceso.NUEVA)
        val lista = File(vieja, Acceso.LISTA)
        if (lista.isFile && !File(vieja, Acceso.LISTO).exists()) {
            val renglones = lista.readLines()
            // Esta parte solo puede hacerse una vez: después de empezar a devolver lo viejo, borraría lo ya devuelto.
            val limpio = File(vieja, Acceso.LIMPIO)
            if (!limpio.exists()) {
                renglones.filter { it.startsWith("P ") }.map { it.drop(2) }.forEach { f -> if (!File(nueva, f).exists()) File(r, f).delete() }
                limpio.writeText("")
            }
            renglones.filter { it.startsWith("Q ") }.map { it.drop(2) }.forEach { u ->
                val apartada = File(vieja, u)
                if (!apartada.exists()) return@forEach
                val sitio = File(r, u)
                sitio.deleteRecursively()
                sitio.parentFile?.mkdirs()
                if (!apartada.renameTo(sitio)) throw IOException("No se ha podido devolver la partida a su sitio. Está en ${apartada.path}")
            }
        }
        lista.delete()
        if (lista.exists()) throw IOException("No se puede escribir en la carpeta de partidas")
        vieja.deleteRecursively()
        nueva.deleteRecursively()
    }

    override fun sustituir(raiz: String, quitar: Collection<String>, nuevo: File) {
        val r = File(raiz)
        recuperar(r)
        val nueva = File(r, Acceso.NUEVA)
        val vieja = File(r, Acceso.VIEJA)
        val poner = Acceso.archivos(nuevo)
        val fuera = quitar.filter { File(r, it).exists() }
        try {
            if (!nuevo.copyRecursively(nueva, true) || poner.any { File(nueva, it).length() != File(nuevo, it).length() }) throw IOException("No hay sitio para la partida")
            vieja.mkdirs()
            val borrador = File(vieja, Acceso.LISTA + ".tmp")
            borrador.writeText(Acceso.lista(fuera, poner))
            if (!borrador.renameTo(File(vieja, Acceso.LISTA))) throw IOException("No se puede escribir en la carpeta de partidas")
            fuera.forEach { u ->
                File(vieja, u).parentFile?.mkdirs()
                if (!File(r, u).renameTo(File(vieja, u))) throw IOException("El emulador no deja cambiar la partida. Ciérralo y vuelve a intentarlo.")
            }
            poner.forEach { f ->
                val a = File(r, f)
                a.parentFile?.mkdirs()
                if (a.exists() || !File(nueva, f).renameTo(a)) throw IOException("No se puede escribir ${a.name}")
            }
            File(vieja, Acceso.LISTO).writeText("")
        } catch (e: Exception) {
            recuperar(r)
            throw e
        }
        recuperar(r)
    }
}

/**
 * Carpetas protegidas, a través de órdenes de shell con más permisos. [ejecutar] recibe un guion y
 * devuelve lo que escribe. [trabajo] es una carpeta que ven tanto la app como la shell.
 */
class AccesoPorOrdenes(private val trabajo: File, private val ejecutar: (String) -> String?) : Acceso {
    private fun q(t: String) = "'" + t.replace("'", "'\\''") + "'"

    private fun guion(cuerpo: String): String {
        val r = ejecutar(cuerpo) ?: throw IOException("La consola no ha respondido")
        if (!r.trimEnd().endsWith("BISEL_HECHO")) throw IOException("La consola no ha podido copiar las partidas")
        return r
    }

    private fun padre(u: String) = u.substringBeforeLast('/', "").let { if (it.isEmpty()) "." else it }

    /** "No" y "no ha respondido" no son lo mismo: confundirlos haría pasar por nuevo todo lo que ya había. */
    override fun existe(raiz: String): Boolean = guion("if [ -d ${q(raiz)} ]; then echo SI; else echo NO; fi; echo BISEL_HECHO").trimStart().startsWith("SI")

    /** Lo mismo que hace [AccesoDirecto] después de un corte. */
    private val recuperar: String = run {
        val v = "./" + Acceso.VIEJA
        val n = "./" + Acceso.NUEVA
        """
        if [ -e $v/${Acceso.LISTA} ] && [ ! -e $v/${Acceso.LISTO} ]; then
          [ -e $v/${Acceso.LIMPIO} ] || while IFS= read -r l; do f="${'$'}{l#??}"
            case "${'$'}l" in "P "*) [ -e "$n/${'$'}f" ] || rm -f "./${'$'}f" ;; esac
          done < $v/${Acceso.LISTA}
          : > $v/${Acceso.LIMPIO} || exit 4
          while IFS= read -r l; do f="${'$'}{l#??}"
            case "${'$'}l" in "Q "*) if [ -e "$v/${'$'}f" ]; then rm -rf "./${'$'}f" && mkdir -p "./${'$'}(dirname "${'$'}f")" && mv "$v/${'$'}f" "./${'$'}f" || exit 4; fi ;; esac
          done < $v/${Acceso.LISTA}
        fi
        rm -f $v/${Acceso.LISTA} && rm -rf $v $n || exit 4
        """.trimIndent() + "\n"
    }

    override fun listar(raiz: String): Map<String, Marca> {
        val texto = guion("cd ${q(raiz)} || exit 1\n" + recuperar + "find . -type f -exec stat -c '%Y %s %n' {} + && echo BISEL_HECHO")
        return texto.lineSequence().mapNotNull { l -> Regex("""^(\d+) (\d+) \./(.+)$""").matchEntire(l.trimEnd('\r'))?.let { m -> m.groupValues[3] to Marca(m.groupValues[1].toLong() * 1000, m.groupValues[2].toLong()) } }.toMap()
    }

    override fun traer(raiz: String, unidades: Collection<String>, destino: File) {
        destino.mkdirs()
        val d = destino.absolutePath
        guion("cd ${q(raiz)} && " + unidades.joinToString("") { u -> "mkdir -p ${q("$d/${padre(u)}")} && cp -rp ${q("./$u")} ${q("$d/${padre(u)}/")} && " } + "chmod -R 777 ${q(d)} && echo BISEL_HECHO")
    }

    override fun sustituir(raiz: String, quitar: Collection<String>, nuevo: File) {
        val n = "./" + Acceso.NUEVA
        val v = "./" + Acceso.VIEJA
        val poner = Acceso.archivos(nuevo)
        val lista = File(nuevo.path + ".lista").apply { writeText(Acceso.lista(quitar, poner)) }
        val s = StringBuilder("cd ${q(raiz)} || exit 1\n" + recuperar + "D=\$(stat -c %u:%g .)\nF=\n" +
            // Cada carpeta que se crea es del dueño de la raíz: si no, el emulador no podría guardar en ella.
            "crea() { [ -d \"\$1\" ] || { crea \"\$(dirname \"\$1\")\" && mkdir \"\$1\" && chown \$D \"\$1\"; }; }\n")
        s.append("mkdir -p $n $v && cp -r ${q(nuevo.absolutePath + "/.")} $n/ && chown -R \$D $n && chmod -R u+rwX,g+rwX $n && cp ${q(lista.absolutePath)} $v/${Acceso.LISTA}.tmp || { rm -rf $n $v; exit 2; }\n")
        poner.forEach { s.append("[ \"\$(stat -c %s ${q("$n/$it")})\" = ${File(nuevo, it).length()} ] || F=1\n") }
        s.append("[ -z \"\$F\" ] && mv $v/${Acceso.LISTA}.tmp $v/${Acceso.LISTA} || F=1\n")
        quitar.forEach { u -> s.append("if [ -z \"\$F\" ] && [ -e ${q("./$u")} ]; then mkdir -p ${q("$v/${padre(u)}")} && mv ${q("./$u")} ${q("$v/$u")} || F=1; fi\n") }
        poner.forEach { f -> s.append("if [ -z \"\$F\" ]; then crea ${q("./${padre(f)}")} && [ ! -e ${q("./$f")} ] && mv ${q("$n/$f")} ${q("./$f")} || F=1; fi\n") }
        s.append("if [ -z \"\$F\" ]; then : > $v/${Acceso.LISTO} || F=1; fi\n").append(recuperar).append("[ -z \"\$F\" ] || exit 3\necho BISEL_HECHO")
        try { guion(s.toString()) } finally { lista.delete() }
    }
}
