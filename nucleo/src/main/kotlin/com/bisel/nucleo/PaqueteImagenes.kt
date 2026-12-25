package com.bisel.nucleo

import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile

/** Colecciones de imágenes hechas por la comunidad, en una carpeta o en un .zip, con un archivo por consola. */
object PaqueteImagenes {
    class Imagen(val ruta: String, val tamano: Long, val abrir: () -> InputStream) {
        val nombre: String get() = ruta.substringAfterLast('/').substringBeforeLast('.')
        val extension: String get() = ruta.substringAfterLast('.').lowercase()
    }

    private val sobran = setOf("pal", "ntsc", "jp", "usa", "eu", "hero", "heroes", "icon", "icons", "logo", "logos", "white", "black", "dark", "light", "console", "system", "alt", "new", "old", "final", "v1", "v2", "by")
    private val otros = mapOf("ps1" to "psx", "playstation1" to "psx", "n3ds" to "3ds", "gamecube" to "gc", "genesis" to "megadrive", "segagenesis" to "megadrive", "wiiware" to "wii", "steam" to "pc", "nsw" to "switch")

    /** Qué consola dice ser un archivo: "snes pal.gif", "Nintendo_3DS-hero.png", "sony/PS3.png". */
    fun consola(nombre: String): Consola? {
        fun de(t: String): Consola? = Consolas.normalizar(t).let { n -> (if (n == Consolas.ANDROID) Consolas.porId(n) else null) ?: Consolas.porCarpeta(n) ?: otros[n]?.let { Consolas.porId(it) } }
        val palabras = nombre.replace(Regex("""\([^)]*\)|\[[^]]*]"""), " ").split(Regex("[\\s_.-]+")).filter { it.isNotEmpty() }
        return de(nombre) ?: de(palabras.filter { it.lowercase() !in sobran }.joinToString(""))
    }

    /** Con varias para la misma consola, delante la que se llama como ella: "snes" antes que "snes alt" y "wii" antes que "wiiware". */
    fun ordenar(l: List<Imagen>): List<Imagen> = l.sortedWith(compareBy({ Consolas.normalizar(it.nombre) != consola(it.nombre)?.id }, { it.nombre.length }, { it.nombre }))

    /** Las imágenes que hay dentro. El .zip se lee sin extraerlo entero. */
    fun <T> leer(f: File, extensiones: Set<String>, usar: (List<Imagen>) -> T): T {
        fun vale(n: String) = n.substringAfterLast('.').lowercase() in extensiones && "__MACOSX" !in n && !n.substringAfterLast('/').startsWith(".")
        if (f.isDirectory) return usar(f.walkTopDown().maxDepth(6).filter { it.isFile && vale(it.name) }.map { x -> Imagen(x.relativeTo(f).path, x.length()) { x.inputStream() } }.toList())
        return ZipFile(f).use { z -> usar(z.entries().asSequence().filter { !it.isDirectory && vale(it.name) }.map { e -> Imagen(e.name, e.size) { z.getInputStream(e) } }.toList()) }
    }
}
