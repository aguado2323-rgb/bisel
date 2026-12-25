package com.bisel.nucleo

import java.io.File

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

    fun escanear(raices: List<File>): List<Juego> {
        val juegos = LinkedHashMap<String, Juego>()
        // El identificador no lleva la ruta: así favoritos y tiempos valen en otra consola o en otra tarjeta.
        fun anadir(j: Juego) {
            val igual = juegos[j.id]
            when {
                igual == null -> juegos[j.id] = j
                igual.ruta != j.ruta -> (j.id + "@" + j.ruta.substringBeforeLast('/').substringAfterLast('/')).let { juegos.putIfAbsent(it, j.copy(id = it)) }
            }
        }
        raices.distinctBy { it.absolutePath }.filter { it.isDirectory }.forEach { raiz ->
            val propia = Consolas.porCarpeta(raiz.name)
            if (propia != null) {
                deConsola(raiz, propia).forEach(::anadir)
            } else {
                hijos(raiz).filter { it.isDirectory && !esIgnorada(it) }.forEach { carpeta ->
                    Consolas.porCarpeta(carpeta.name)?.let { consola -> deConsola(carpeta, consola).forEach(::anadir) }
                }
                sueltos(raiz).forEach(::anadir)
            }
        }
        return juegos.values.sortedWith(compareBy({ it.consola }, { claveOrden(it.titulo) }))
    }

    /** Archivos en la propia raíz: solo se aceptan si su extensión no deja dudas. */
    private fun sueltos(raiz: File): List<Juego> = hijos(raiz).filter { it.isFile }
        .groupBy { Consolas.porExtensionExclusiva(it.extension) }
        .flatMap { (consola, archivos) -> if (consola == null) emptyList() else agrupar(archivos, consola) }

    private fun deConsola(carpeta: File, consola: Consola): List<Juego> {
        val archivos = mutableListOf<File>()
        val carpetasJuego = mutableListOf<File>()
        reunir(carpeta, consola, PROFUNDIDAD, archivos, carpetasJuego)
        return carpetasJuego.map { juego(consola, it, emptyList()) } + agrupar(archivos, consola)
    }

    private fun reunir(carpeta: File, consola: Consola, profundidad: Int, archivos: MutableList<File>, carpetasJuego: MutableList<File>) {
        hijos(carpeta).sortedBy { it.isDirectory }.forEach { f ->
            when {
                f.isDirectory && esIgnorada(f) -> Unit
                f.isDirectory && consola.id == "ps3" && esJuegoPs3(f) -> carpetasJuego += f
                f.isDirectory -> if (profundidad > 1) reunir(f, consola, profundidad - 1, archivos, carpetasJuego)
                f.extension.lowercase() in consola.extensiones -> archivos += f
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
        titulo = titulo(if (archivo.isDirectory) archivo.name.removeSuffix(".ps3") else archivo.nameWithoutExtension),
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

    fun claveOrden(titulo: String): String = titulo.lowercase().removePrefix("the ").removePrefix("el ").removePrefix("la ")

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

    private fun hijos(f: File): List<File> = f.listFiles()?.filterNot { it.name.startsWith(".") || it.name.endsWith(Zip.TEMPORAL) || it.name.endsWith(".bisel.zip") }?.sortedBy { it.name.lowercase() } ?: emptyList()
}
