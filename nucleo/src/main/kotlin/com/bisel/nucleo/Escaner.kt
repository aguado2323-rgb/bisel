package com.bisel.nucleo

import java.io.File
import java.text.Normalizer

/** Recorre las carpetas de ROMs y agrupa los juegos por consola. */
object Escaner {
    private const val PROFUNDIDAD = 4

    /** Carpetas que acompañan a las ROMs pero no contienen juegos. */
    private val ignoradas = setOf(
        "media", "images", "videos", "manuals", "downloadedimages", "downloadedmedia", "downloadedvideos", "saves", "savestates",
        "states", "bios", "system", "cheats", "textures", "screenshots", "covers", "marquees", "gamelists", "updates", "update",
        "dlc", "dlcs", "mods", "patches", "firmware", "keys", "android", "lost.dir"
    )

    private val discoEnNombre = Regex("""[\s_\-.]*[(\[]?\b(?:dis[ck]|disco|cd)\s*0?(\d{1,2})(?:\s*(?:of|de)\s*\d+)?\b[)\]]?""", RegexOption.IGNORE_CASE)
    private val etiquetas = Regex("""\s*[(\[][^)\]]*[)\]]""")
    private val espacios = Regex("""\s{2,}""")
    private val articuloFinal = Regex("""^(.+?), (The|A|An|El|La|Los|Las|Le|Les|Der|Die|Das)(?=$| - )(.*)$""")
    private val versionSwitch = Regex("""\[v(\d+)]""", RegexOption.IGNORE_CASE)
    /** Lo que Peanuts Native escribe junto al volcado del mismo juego: con el volcado basta. */
    private fun repetido(f: File, todos: Collection<File>): Boolean {
        if (!JuegoSwitch.preparado(f.name)) return false
        val n = idSwitch.find(f.name)?.groupValues?.get(1) ?: return false
        return todos.any { !JuegoSwitch.preparado(it.name) && it.name.contains(n, true) }
    }

    private val idSwitch = Regex("""\[([0-9A-F]{16})]""", RegexOption.IGNORE_CASE)
    private val etiquetaExtra = Regex("""[(\[](?:upd|update|dlc|patch|demo save)\b[^)\]]*[)\]]""", RegexOption.IGNORE_CASE)

    fun escanear(raices: List<File>): List<Juego> = mirar(raices).juegos

    /** Lo encontrado y las carpetas que no se han dejado leer. Vacía y sin leer no son lo mismo: de estas no se sabe qué hay. */
    class Vuelta(val juegos: List<Juego>, val sinLeer: List<String> = emptyList(), /** Cómo estaba cada carpeta elegida. */ val raices: Map<String, Raiz> = emptyMap())

    /** Una tarjeta que falta, una carpeta que no se deja leer y otra sin juegos dejan la lista igual de vacía, pero no se arreglan igual. */
    enum class Raiz { LEIDA, AUSENTE, ILEGIBLE }

    private class Paseo(val seguir: () -> Boolean, val listar: (File) -> Array<File>?) { val sinLeer = LinkedHashSet<String>() }

    /** Ya no hace falta el resultado. */
    class Interrumpido : RuntimeException("Búsqueda interrumpida")

    /**
     * Busca los juegos de [raices]. [antes] es la biblioteca que ya se tenía: lo que estuviera en una raíz que ahora falta
     * o que no se deja leer se conserva, y cada archivo mantiene su identificador aunque las tarjetas vuelvan en otro orden.
     * En cuanto [seguir] dice que no, lanza [Interrumpido].
     */
    fun mirar(raices: List<File>, antes: List<Juego> = emptyList(), seguir: () -> Boolean = { true }, listar: (File) -> Array<File>? = File::listFiles): Vuelta {
        val p = Paseo(seguir, listar)
        val hallados = mutableListOf<Juego>()
        val (hay, faltan) = raices.distinctBy { it.absolutePath }.partition { it.isDirectory }
        p.sinLeer += faltan.map { it.absolutePath }
        hay.forEach { raiz ->
            val propia = Consolas.porCarpeta(raiz.name)
            if (propia != null) {
                hallados += deConsola(p, raiz, propia)
            } else {
                p.hijos(raiz).filter { it.isDirectory && !esIgnorada(it) }.forEach { carpeta ->
                    Consolas.porCarpeta(carpeta.name)?.let { consola -> hallados += deConsola(p, carpeta, consola) }
                }
                hallados += sueltos(p, raiz)
            }
        }
        if (!seguir()) throw Interrumpido()
        val rutas = hallados.mapTo(HashSet()) { it.ruta }
        val ausentes = antes.filter { j -> j.ruta !in rutas && p.sinLeer.any { j.ruta.startsWith("$it/") } }
        val puestos = identificar(hallados.distinctBy { it.ruta }, antes, ausentes)
        val cogidos = puestos.mapTo(HashSet()) { it.id }
        return Vuelta((puestos + ausentes.filter { it.id !in cogidos }).sortedWith(compareBy({ it.consola }, { claveOrden(it.titulo) }, { it.id })), p.sinLeer.toList(),
            raices.associate { r -> r.absolutePath to (if (r in faltan) Raiz.AUSENTE else if (r.absolutePath in p.sinLeer) Raiz.ILEGIBLE else Raiz.LEIDA) })
    }

    /**
     * El identificador no lleva la ruta: así favoritos y tiempos valen en otra consola o en otra tarjeta. El segundo archivo
     * con el mismo nombre añade su carpeta, y de ahí en adelante, además, una huella de dónde está. El que ya tenía uno
     * lo conserva mientras exista el dueño del nombre corto, aunque su tarjeta no esté puesta. El nombre corto pasa al
     * primero que quede si su dueño ya no existe, o si falta su tarjeta y lo que hay aquí es todo nuevo: son los mismos
     * juegos copiados a otra.
     */
    private fun identificar(juegos: List<Juego>, antes: List<Juego>, ausentes: List<Juego>): List<Juego> {
        val tenian = antes.associate { it.ruta to it.id }
        val cogidos = ausentes.mapTo(HashSet()) { it.id }
        val puestos = HashMap<String, String>()
        juegos.groupBy { it.id }.forEach { (base, iguales) ->
            fun poner(j: Juego, id: String): Boolean = cogidos.add(id).also { if (it) puestos[j.ruta] = id }
            iguales.firstOrNull { tenian[it.ruta] == base }?.let { poner(it, base) }
            val nuevos = iguales.none { j -> tenian[j.ruta].let { it == base || it?.startsWith("$base@") == true } }
            if (nuevos) cogidos -= base
            if (base !in cogidos) poner(iguales.first(), base)
            iguales.filter { it.ruta !in puestos }.forEach { j -> tenian[j.ruta]?.takeIf { it.startsWith("$base@") }?.let { poner(j, it) } }
            iguales.filter { it.ruta !in puestos }.forEach { j ->
                val conCarpeta = base + "@" + j.ruta.substringBeforeLast('/').substringAfterLast('/')
                val huella = Archivos.huella(j.ruta)
                poner(j, conCarpeta) || poner(j, conCarpeta + "@" + huella.take(8)) || poner(j, "$conCarpeta@$huella")
            }
        }
        return juegos.mapNotNull { j -> puestos[j.ruta]?.let { if (it == j.id) j else j.copy(id = it) } }
    }

    /**
     * Si al leer [raiz] se llega a los juegos de PC que hay en [carpeta]. Estar dentro no basta: de una raíz solo se
     * miran sus archivos sueltos y las carpetas con nombre de consola.
     */
    fun alcanzaPc(raiz: File, carpeta: File): Boolean {
        val propia = Consolas.porCarpeta(raiz.name)
        val camino = if (carpeta == raiz) emptyList() else if (carpeta.path.startsWith(raiz.path.trimEnd('/') + "/")) carpeta.relativeTo(raiz).path.split('/') else return false
        if (camino.any { esIgnorada(File(it)) }) return false
        if (propia != null) return propia.id == "pc" && camino.size < PROFUNDIDAD
        return camino.isEmpty() || Consolas.porCarpeta(camino.first())?.id == "pc" && camino.size <= PROFUNDIDAD
    }

    /** Archivos en la propia raíz: solo se aceptan si su extensión no deja dudas. */
    private fun sueltos(p: Paseo, raiz: File): List<Juego> = p.hijos(raiz).filter { it.isFile }
        .groupBy { Consolas.porExtensionExclusiva(it.extension) }
        .flatMap { (consola, archivos) -> if (consola == null) emptyList() else agrupar(archivos, consola) }

    private fun deConsola(p: Paseo, carpeta: File, consola: Consola): List<Juego> {
        val archivos = mutableListOf<File>()
        val carpetasJuego = mutableListOf<File>()
        reunir(p, carpeta, consola, PROFUNDIDAD, archivos, carpetasJuego)
        return carpetasJuego.map { juego(consola, it, emptyList()) } + agrupar(archivos, consola)
    }

    private fun reunir(p: Paseo, carpeta: File, consola: Consola, profundidad: Int, archivos: MutableList<File>, carpetasJuego: MutableList<File>) {
        p.hijos(carpeta).sortedBy { it.isDirectory }.forEach { f ->
            when {
                f.isDirectory && esIgnorada(f) -> Unit
                f.isDirectory && consola.id == "ps3" && esJuegoPs3(f) -> carpetasJuego += f
                f.isDirectory && consola.id == "xbox360" && JuegoXbox360.ejecutable(f) != null -> carpetasJuego += f
                // Los trozos de un juego de la tienda: ya cuenta el archivo que los nombra.
                f.isDirectory && consola.id == "xbox360" && f.extension.equals("data", true) -> Unit
                f.isDirectory -> if (profundidad > 1) reunir(p, f, consola, profundidad - 1, archivos, carpetasJuego)
                f.extension.lowercase() in consola.extensiones -> archivos += f
                consola.id == "xbox360" && '.' !in f.name && JuegoXbox360.esJuego(f) -> archivos += f
            }
        }
    }

    private fun esJuegoPs3(f: File) = f.extension.equals("ps3", true) || File(f, "PS3_GAME").isDirectory

    internal fun agrupar(archivos: List<File>, consola: Consola): List<Juego> {
        val vistos = archivos.toMutableSet()
        val juegos = mutableListOf<Juego>()

        // Una lista .m3u manda sobre los discos que nombra.
        archivos.filter { it.extension.equals("m3u", true) }.forEach { lista ->
            val discos = leerLista(lista)
            vistos.removeAll(discos.toSet())
            vistos.remove(lista)
            juegos += juego(consola, lista, discos)
        }
        // El .cue, .gdi o .ccd es el juego; las pistas que lo acompañan, no.
        val indices = vistos.filter { it.extension.lowercase() in setOf("cue", "gdi", "ccd", "mds") }
        indices.forEach { indice ->
            val pistas = if (indice.extension.lowercase() in setOf("cue", "gdi")) leerPistas(indice) else emptySet()
            vistos.removeAll { it != indice && it.parentFile == indice.parentFile && (it.name.lowercase() in pistas || (it.nameWithoutExtension == indice.nameWithoutExtension && it.extension.lowercase() in setOf("bin", "img", "iso", "mdf", "raw"))) }
        }

        vistos.filterNot { f -> consola.id == "switch" && (esContenidoExtra(f.name) || repetido(f, vistos)) }
            .groupBy { (it.parentFile?.path ?: "") + "/" + limpiarDisco(it.nameWithoutExtension).lowercase() + if (numeroDisco(it.nameWithoutExtension) == null) "/" + it.name else "" }
            .values.forEach { grupo ->
                val orden = grupo.sortedBy { numeroDisco(it.nameWithoutExtension) ?: 0 }
                juegos += juego(consola, orden.first(), if (orden.size > 1) orden else emptyList())
            }
        return juegos
    }

    fun identificador(consola: String, archivo: String) = "$consola:$archivo"

    private fun juego(consola: Consola, archivo: File, discos: List<File>) = Juego(
        id = identificador(consola.id, archivo.name),
        titulo = (if (consola.id == "xbox360" && archivo.isFile && '.' !in archivo.name) JuegoXbox360.titulo(archivo) else null) ?: titulo(if (archivo.isDirectory) archivo.name.removeSuffix(".ps3") else archivo.nameWithoutExtension),
        consola = consola.id,
        ruta = archivo.absolutePath,
        discos = discos.map { it.absolutePath }
    )

    /** "Legend of Zelda, The - Algo (Europe) [v0]" pasa a "The Legend of Zelda - Algo". */
    fun titulo(nombre: String): String {
        val base = limpiarDisco(nombre).replace('_', ' ')
        val sin = base.replace(etiquetas, "").replace(espacios, " ").trim(' ', '-', '.')
        val texto = sin.ifBlank { base.trim() }
        return articuloFinal.matchEntire(texto)?.let { m -> m.groupValues[2] + " " + m.groupValues[1] + m.groupValues[3] } ?: texto
    }

    private val cifras = Regex("""\d+""")
    private val tildes = Regex("""\p{Mn}+""")

    /** Con qué se ordena un título: sin artículo ni tildes, y con los números por lo que valen, así el 2 va antes que el 10. */
    fun claveOrden(titulo: String): String {
        val t = titulo.lowercase().removePrefix("the ").removePrefix("el ").removePrefix("la ")
        val llano = if (t.all { it.code < 128 }) t else Normalizer.normalize(t, Normalizer.Form.NFD).replace(tildes, "")
        return if (llano.none { it in '0'..'9' }) llano else cifras.replace(llano) { it.value.trimStart('0').padStart(8, '0') }
    }

    /** Los que hay ahora y antes no. Un archivo que solo ha cambiado de carpeta conserva su identificador, y no es nuevo. */
    fun nuevos(antes: List<Juego>, ahora: List<Juego>): List<Juego> { val tenia = antes.mapTo(HashSet()) { it.id }; return ahora.filter { it.id !in tenia } }

    /** Cómo están las carpetas elegidas y las de dentro. Si es igual que antes, nadie ha copiado ni borrado juegos: mirarlo cuesta mucho menos que buscarlos. */
    fun huella(raices: List<File>): Map<String, Pair<Long, Int>> = buildMap {
        for (r in raices) {
            val dentro = r.listFiles() ?: continue
            put(r.path, r.lastModified() to dentro.size)
            if (Consolas.porCarpeta(r.name) == null) dentro.filter { it.isDirectory && !esIgnorada(it) }.forEach { put(it.path, it.lastModified() to (it.list()?.size ?: -1)) }
        }
    }

    /** Actualizaciones y contenido descargable de Switch: no son juegos aparte. */
    fun esContenidoExtra(nombre: String): Boolean {
        if (etiquetaExtra.containsMatchIn(nombre)) return true
        val version = versionSwitch.find(nombre)?.groupValues?.get(1)?.toLongOrNull() ?: 0
        val id = idSwitch.find(nombre)?.groupValues?.get(1)
        // Los juegos base terminan en 000; las actualizaciones en 800 y el DLC en cualquier otra cosa.
        return if (id != null) !id.endsWith("000") else version > 0
    }

    private fun numeroDisco(nombre: String) = discoEnNombre.find(nombre)?.groupValues?.get(1)?.toIntOrNull()

    private fun limpiarDisco(nombre: String) = nombre.replace(discoEnNombre, "")

    private fun leerLista(lista: File): List<File> = runCatching {
        lista.readLines().map { it.trim().removePrefix("\uFEFF") }.filter { it.isNotEmpty() && !it.startsWith("#") }
            .map { linea -> linea.replace('\\', '/').let { if (it.startsWith("/")) File(it) else File(lista.parentFile, it) }.normalize() }
    }.getOrDefault(emptyList())

    private fun leerPistas(indice: File): Set<String> = runCatching {
        if (indice.length() > 256 * 1024) return@runCatching emptySet<String>()
        val texto = indice.readText()
        val entreComillas = Regex("\"([^\"]+)\"").findAll(texto).map { it.groupValues[1] }
        val sinComillas = if (indice.extension.equals("gdi", true)) texto.lines().mapNotNull { it.trim().split(Regex("\\s+")).getOrNull(4) } else emptyList()
        (entreComillas + sinComillas).map { it.replace('\\', '/').substringAfterLast('/').lowercase() }.toSet()
    }.getOrDefault(emptySet())

    private fun esIgnorada(f: File) = f.name.startsWith(".") || Consolas.normalizar(f.name) in ignoradas || f.name.lowercase() in ignoradas

    private fun Paseo.hijos(f: File): List<File> {
        if (!seguir()) throw Interrumpido()
        val todos = listar(f) ?: run { sinLeer += f.absolutePath; return emptyList() }
        return todos.filterNot { it.name.startsWith(".") || it.name.endsWith(Zip.TEMPORAL) || it.name.endsWith(".bisel.zip") }.sortedBy { it.name.lowercase() }
    }
}
