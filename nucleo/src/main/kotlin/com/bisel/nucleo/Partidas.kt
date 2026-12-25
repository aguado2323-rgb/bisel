package com.bisel.nucleo

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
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

    fun zip(): ByteArray {
        val salida = ByteArrayOutputStream()
        ZipOutputStream(salida).use { z ->
            fun poner(nombre: String, b: ByteArray) { z.putNextEntry(ZipEntry(nombre).apply { time = 315_532_800_000L }); z.write(b); z.closeEntry() }
            poner(FICHA, buildJsonObject { put("version", 2); put("emulador", emulador); put("codigo", codigo); put("perfil", perfil) }.toString().toByteArray())
            archivos.toSortedMap().forEach(::poner)
        }
        return salida.toByteArray()
    }

    companion object {
        private const val FICHA = ".bisel.json"
        internal const val MAXIMO = 96L * 1024 * 1024

        /** Se comprueba entero antes de tocar nada: un .zip dañado o tramposo no llega a escribirse. */
        fun leer(datos: ByteArray): PaquetePartida {
            val archivos = LinkedHashMap<String, ByteArray>()
            var total = 0L
            ZipInputStream(ByteArrayInputStream(datos)).use { z ->
                while (true) {
                    val e = z.nextEntry ?: break
                    if (e.isDirectory) continue
                    val nombre = e.name
                    if (nombre.startsWith("/") || '\\' in nombre || '\u0000' in nombre || nombre.split('/').any { it == ".." || it == "." || it.isEmpty() }) throw IOException("El paquete contiene rutas no válidas")
                    val b = z.readBytes()
                    total += b.size
                    if (total > MAXIMO) throw IOException("El paquete es demasiado grande")
                    archivos[nombre] = b
                }
            }
            val ficha = archivos.remove(FICHA)?.let { runCatching { Json.parseToJsonElement(it.toString(Charsets.UTF_8)) }.getOrNull() } ?: throw IOException("Esa partida no la guardó Bisel")
            if (archivos.isEmpty()) throw IOException("La partida del servidor está vacía")
            return PaquetePartida(ficha.texto("emulador") ?: "", ficha.texto("codigo") ?: "", ficha.texto("perfil") ?: "", archivos)
        }
    }
}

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
        if (t.any { it.startsWith(".") }) return null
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

    private fun ultima(marcas: Map<String, Marca>, perfil: String, dentro: List<String>? = null): Long =
        marcas.filterKeys { k -> if (dentro != null) dentro.any { k == it || k.startsWith("$it/") } else perfil.isEmpty() || k.startsWith("$perfil/") }.values.maxOfOrNull { it.fecha } ?: 0

    /** Convierte la copia local [en] de las unidades en un paquete sin rutas propias de la consola. */
    fun empaquetar(en: File, us: Collection<Unidad>, r: ReglaPartidas, emulador: String, codigo: String): PaquetePartida {
        val archivos = LinkedHashMap<String, ByteArray>()
        var total = 0L
        us.forEach { u ->
            val base = File(en, u.entera)
            val papel = if (esComun(u.perfil, r)) COMUN else PERFIL
            (if (base.isDirectory) base.walkTopDown().filter { it.isFile }.toList() else listOf(base).filter { it.isFile }).forEach { f ->
                total += f.length()
                if (total > PaquetePartida.MAXIMO) throw IOException("La partida ocupa demasiado para sincronizarla")
                val resto = f.path.removePrefix(base.path).trimStart('/')
                archivos["$papel/${u.ruta}" + if (resto.isEmpty()) "" else "/$resto"] = f.readBytes()
            }
        }
        return PaquetePartida(emulador, codigo, us.firstOrNull { !esComun(it.perfil, r) }?.perfil ?: "", archivos)
    }

    /** Dónde va cada archivo del paquete en esta consola. */
    fun colocar(p: PaquetePartida, r: ReglaPartidas, marcas: Map<String, Marca>, actuales: Set<Unidad>): Map<String, ByteArray> {
        val mio = actuales.firstOrNull { !esComun(it.perfil, r) }?.perfil ?: if (r.modo == ReglaPartidas.Modo.ARCHIVO) p.perfil else if (r.perfil == 0) "" else {
            marcas.keys.map { it.split('/') }.filter { it.size > r.perfil && it.none { t -> t.startsWith(".") } }.map { it.take(r.perfil).joinToString("/") }.distinct().filter { !esComun(it, r) }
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

    /** Guarda el paquete y conserva los [cuantas] últimos. */
    fun copiar(p: PaquetePartida, carpeta: File, cuantas: Int = 10, ahora: Long = System.currentTimeMillis()): File {
        carpeta.mkdirs()
        val f = File(carpeta, "$ahora.zip")
        val datos = p.zip()
        f.writeBytes(datos)
        if (f.length() != datos.size.toLong()) throw IOException("No se ha podido guardar la copia de seguridad")
        carpeta.listFiles()?.filter { it.extension == "zip" }?.sortedByDescending { it.name }?.drop(cuantas)?.forEach { it.delete() }
        return f
    }

    enum class Accion { NADA, SUBIR, BAJAR, PREGUNTAR }

    /**
     * Qué hacer con lo local y lo del servidor. [subida] y [remotaVista] son la huella y la fecha de la
     * última vez que coincidieron en esta consola.
     */
    fun decidir(local: String?, subida: String?, remota: Long?, remotaVista: Long): Accion {
        val haCambiadoAqui = local != null && local != subida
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

    /** Un corte a mitad de un cambio deja apartado lo viejo: vuelve a su sitio. */
    private fun recuperar(r: File) {
        val vieja = File(r, Acceso.VIEJA)
        if (vieja.isDirectory) Acceso.archivos(vieja).forEach { f -> File(r, f).let { if (!it.exists()) { it.parentFile?.mkdirs(); File(vieja, f).renameTo(it) } } }
        vieja.deleteRecursively()
        File(r, Acceso.NUEVA).deleteRecursively()
    }

    override fun sustituir(raiz: String, quitar: Collection<String>, nuevo: File) {
        val r = File(raiz)
        recuperar(r)
        val nueva = File(r, Acceso.NUEVA)
        val vieja = File(r, Acceso.VIEJA)
        val poner = Acceso.archivos(nuevo)
        val apartados = mutableListOf<String>()
        val puestos = mutableListOf<String>()
        try {
            if (!nuevo.copyRecursively(nueva, true) || poner.any { File(nueva, it).length() != File(nuevo, it).length() }) throw IOException("No hay sitio para la partida")
            quitar.filter { File(r, it).exists() }.forEach { u ->
                File(vieja, u).parentFile?.mkdirs()
                if (!File(r, u).renameTo(File(vieja, u))) throw IOException("El emulador no deja cambiar la partida. Ciérralo y vuelve a intentarlo.")
                apartados += u
            }
            poner.forEach { f ->
                val a = File(r, f)
                a.parentFile?.mkdirs()
                if (a.exists() || !File(nueva, f).renameTo(a)) throw IOException("No se puede escribir ${a.name}")
                puestos += f
            }
        } catch (e: Exception) {
            puestos.forEach { File(r, it).delete() }
            apartados.forEach { u -> File(r, u).let { if (it.isDirectory) it.deleteRecursively() }; File(vieja, u).renameTo(File(r, u)) }
            nueva.deleteRecursively()
            if (apartados.all { File(r, it).exists() }) vieja.deleteRecursively()
            throw e
        }
        nueva.deleteRecursively()
        vieja.deleteRecursively()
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

    override fun existe(raiz: String) = ejecutar("[ -d ${q(raiz)} ] && echo BISEL_HECHO")?.contains("BISEL_HECHO") == true

    override fun listar(raiz: String): Map<String, Marca> {
        val v = q("./" + Acceso.VIEJA)
        val texto = guion(
            "cd ${q(raiz)} || exit 1\n" +
                // Restos de un cambio cortado: lo viejo vuelve a su sitio.
                "if [ -d $v ]; then (cd $v && find . -type f) | while IFS= read -r f; do [ -e \"\$f\" ] || { mkdir -p \"\${f%/*}\" && mv $v/\"\$f\" \"\$f\"; }; done; rm -rf $v; fi\n" +
                "rm -rf ${q("./" + Acceso.NUEVA)}\nfind . -type f -exec stat -c '%Y %s %n' {} + && echo BISEL_HECHO"
        )
        return texto.lineSequence().mapNotNull { l -> Regex("""^(\d+) (\d+) \./(.+)$""").matchEntire(l.trimEnd('\r'))?.let { m -> m.groupValues[3] to Marca(m.groupValues[1].toLong() * 1000, m.groupValues[2].toLong()) } }.toMap()
    }

    override fun traer(raiz: String, unidades: Collection<String>, destino: File) {
        destino.mkdirs()
        val d = destino.absolutePath
        guion("cd ${q(raiz)} && " + unidades.joinToString("") { u -> "mkdir -p ${q("$d/${padre(u)}")} && cp -rp ${q("./$u")} ${q("$d/${padre(u)}/")} && " } + "chmod -R 777 ${q(d)} && echo BISEL_HECHO")
    }

    override fun sustituir(raiz: String, quitar: Collection<String>, nuevo: File) {
        val n = q("./" + Acceso.NUEVA)
        val v = q("./" + Acceso.VIEJA)
        val poner = Acceso.archivos(nuevo)
        val s = StringBuilder("cd ${q(raiz)} || exit 1\nD=\$(stat -c %u:%g .)\nF=\nrm -rf $n $v\n")
        s.append("mkdir -p $n $v && cp -r ${q(nuevo.absolutePath + "/.")} $n/ && chown -R \$D $n && chmod -R u+rwX,g+rwX $n || { rm -rf $n $v; exit 2; }\n")
        poner.forEach { s.append("[ \"\$(stat -c %s ${q("./${Acceso.NUEVA}/$it")})\" = ${File(nuevo, it).length()} ] || F=1\n") }
        quitar.forEach { u -> s.append("if [ -z \"\$F\" ] && [ -e ${q("./$u")} ]; then mkdir -p ${q("./${Acceso.VIEJA}/${padre(u)}")} && mv ${q("./$u")} ${q("./${Acceso.VIEJA}/$u")} || F=1; fi\n") }
        poner.forEach { f -> s.append("if [ -z \"\$F\" ]; then { [ -d ${q("./${padre(f)}")} ] || { mkdir -p ${q("./${padre(f)}")} && chown \$D ${q("./${padre(f)}")}; }; } && mv ${q("./${Acceso.NUEVA}/$f")} ${q("./$f")} || F=1; fi\n") }
        s.append("if [ -n \"\$F\" ]; then\n")
        quitar.forEach { u -> s.append("[ -e ${q("./${Acceso.VIEJA}/$u")} ] && { rm -rf ${q("./$u")}; mv ${q("./${Acceso.VIEJA}/$u")} ${q("./$u")}; }\n") }
        s.append("rm -rf $n $v; exit 3\nfi\nrm -rf $n $v\necho BISEL_HECHO")
        guion(s.toString())
    }
}
