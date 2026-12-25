package com.bisel.nucleo

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/** De dónde sale cada app. Los mismos datos que usa Obtainium. */
data class Origen(
    val url: String,
    /** GITHUB también vale para Gitea y Forgejo, que responden igual. */
    val tipo: Tipo = Tipo.GITHUB,
    val filtroApk: String? = null,
    val filtroTitulo: String? = null,
    val preliminares: Boolean = false,
    /** Dónde está el número de versión dentro de la etiqueta, si no es lo primero. */
    val version: String? = null,
    /** Cómo se llama la app, para enseñarla antes de instalarla. */
    val nombre: String? = null
) {
    enum class Tipo { GITHUB, RELEASE_JSON, WEB, OBTAINIUM }
}

data class Paquete(val nombre: String, val url: String, val tamano: Long, val fecha: Long = 0)

data class Publicacion(val etiqueta: String, val titulo: String, val fecha: Long, val preliminar: Boolean, val paquete: Paquete, val version: String = etiqueta) {
    /** Hay proyectos que publican siempre con la misma etiqueta ("nightly"): la fecha distingue una de otra. */
    val marca: String get() = "$etiqueta@$fecha"
}

object Actualizar {
    private val numeros = Regex("""\d+""")
    private val otraArquitectura = Regex("""x86|x64|armeabi|armv7|arm32|v7a|32bit|[-_.]ra32""", RegexOption.IGNORE_CASE)
    private val estaArquitectura = Regex("""arm64|aarch64|v8a|armv8""", RegexOption.IGNORE_CASE)

    /** Clave de GitHub, opcional: solo sirve para tener más consultas por hora. */
    var clave: String? = null

    internal fun cabeceras(url: String) = mapOf("Accept" to "application/json") + (clave?.takeIf { url.startsWith("https://api.github.com/") }?.let { mapOf("Authorization" to "Bearer $it") } ?: emptyMap())

    /** La publicación más reciente que sirve para esta consola, o nulo si no hay ninguna con APK. */
    fun ultima(o: Origen, minimoDias: Int = 0, ahora: Long = System.currentTimeMillis()): Publicacion? = when (o.tipo) {
        Origen.Tipo.GITHUB -> elegir(o, publicaciones(api(o.url).let { Red.exigir(it, cabeceras = cabeceras(it)) }.json), minimoDias, ahora)
        Origen.Tipo.RELEASE_JSON -> Red.exigir(o.url).json.let { r -> elegir(o.copy(preliminares = true), listOf(r), minimoDias, ahora) }
        Origen.Tipo.WEB -> enWeb(o, Red.exigir(o.url).texto)
        Origen.Tipo.OBTAINIUM -> null
    }

    /** https://github.com/a/b y https://git.sitio.dev/a/b a la dirección de su API. */
    internal fun api(url: String): String {
        val u = java.net.URI(url)
        val repo = u.path.trim('/').split('/').take(2).joinToString("/").removeSuffix(".git")
        return if (u.host == "github.com") "https://api.github.com/repos/$repo/releases?per_page=20" else "${u.scheme}://${u.host}/api/v1/repos/$repo/releases?limit=20"
    }

    private fun publicaciones(j: JsonElement): List<JsonElement> = j.lista.ifEmpty { listOf(j) }

    internal fun elegir(o: Origen, lista: List<JsonElement>, minimoDias: Int, ahora: Long): Publicacion? {
        val titulo = o.filtroTitulo?.let { Regex(it, RegexOption.IGNORE_CASE) }
        return lista.asSequence()
            .filter { !it.si("draft") && (o.preliminares || !it.si("prerelease")) }
            .filter { r -> titulo == null || titulo.containsMatchIn((r.texto("name") ?: "") + " " + (r.texto("tag_name") ?: "")) }
            .mapNotNull { r ->
                val apk = apk(r.en("assets").lista.mapNotNull { a ->
                    val url = a.texto("browser_download_url") ?: a.texto("url") ?: return@mapNotNull null
                    Paquete(a.texto("name") ?: url.substringAfterLast('/'), url, a.largo("size") ?: 0, Romm.fecha(a.texto("updated_at") ?: a.texto("created_at")))
                }, o.filtroApk) ?: return@mapNotNull null
                val etiqueta = r.texto("tag_name") ?: return@mapNotNull null
                Publicacion(etiqueta, r.texto("name") ?: etiqueta, maxOf(Romm.fecha(r.texto("published_at") ?: r.texto("created_at")), apk.fecha), r.si("prerelease"), apk, o.version?.let { Regex(it).find(etiqueta)?.groupValues?.getOrNull(1) } ?: etiqueta)
            }
            .firstOrNull { minimoDias == 0 || it.fecha == 0L || ahora - it.fecha >= minimoDias * 86_400_000L }
    }

    /** El APK para arm64: antes el que lo dice que el universal, y nunca uno de otra arquitectura. */
    fun apk(archivos: List<Paquete>, filtro: String?): Paquete? {
        val f = filtro?.let { Regex(it) }
        return archivos.filter { it.nombre.endsWith(".apk", true) && (f == null || f.containsMatchIn(it.nombre)) }
            .filter { !otraArquitectura.containsMatchIn(it.nombre) || estaArquitectura.containsMatchIn(it.nombre) }
            .minWithOrNull(compareBy({ if (estaArquitectura.containsMatchIn(it.nombre)) 0 else 1 }, { if (it.nombre.contains("debug", true)) 1 else 0 }, { it.nombre.length }))
    }

    internal fun enWeb(o: Origen, html: String): Publicacion? {
        val filtro = Regex(o.filtroApk ?: """\.apk$""")
        val enlace = Regex("""href="([^"]+)"""").findAll(html).map { it.groupValues[1] }.firstOrNull { filtro.containsMatchIn(it) } ?: return null
        val url = java.net.URI(o.url).resolve(enlace).toString()
        val version = Regex("""\d+(?:[._]\d+)+""").find(enlace)?.value?.replace('_', '.') ?: return null
        return Publicacion(version, version, 0, false, Paquete(url.substringAfterLast('/'), url, 0))
    }

    /**
     * Si lo publicado es más nuevo que lo instalado. [anterior] es la marca de lo que instaló Bisel, si fue
     * él: compara etiqueta con etiqueta, porque muchas apps no ponen el mismo número dentro y fuera.
     */
    fun hayNueva(instalada: String, publicada: Publicacion, anterior: String?, instaladaEl: Long): Boolean {
        if (anterior == publicada.marca) return false
        val numero = comparar(instalada, publicada.version) ?: comparar(instalada, publicada.titulo)
        if (anterior != null) {
            val etiqueta = anterior.substringBeforeLast('@')
            val fecha = anterior.substringAfterLast('@').toLongOrNull() ?: 0
            // El mismo número y puesta después de publicarse: la actualizó otra app.
            if (instaladaEl > publicada.fecha && publicada.fecha > 0 && (numero == 0 || etiqueta == publicada.etiqueta)) return false
            if (numero == 0 && publicada.fecha == 0L) return false
            val orden = if (etiqueta == publicada.etiqueta) 0 else comparar(etiqueta, publicada.etiqueta) ?: 0
            return if (orden != 0) orden < 0 else publicada.fecha > fecha
        }
        if (numero != null) return numero < 0
        if (instalada.contains(publicada.etiqueta.removePrefix("v"), true)) return false
        return publicada.fecha > 0 && publicada.fecha > instaladaEl
    }

    /** Negativo si [a] es anterior a [b]. Nulo si no se pueden comparar. */
    private fun comparar(a: String, b: String): Int? {
        val x = partes(a)
        val y = partes(b)
        if (x.size < 2 || y.size < 2) {
            // "nightly-20261224" y "nightly-20261225": el mismo texto alrededor de los números. Una huella de git no cuenta.
            val huella = Regex("^[0-9a-f]{7,40}$")
            if (huella.matches(a) || huella.matches(b) || a.replace(numeros, "#") != b.replace(numeros, "#")) return null
            return compararListas(numeros.findAll(a).mapNotNull { it.value.toLongOrNull() }.toList(), numeros.findAll(b).mapNotNull { it.value.toLongOrNull() }.toList())
        }
        compararListas(x, y).let { if (it != 0) return it }
        // Mismo número: decide el final (rc.5 y rc.6), si los dos lo llevan escrito igual.
        val p = final(a)
        val q = final(b)
        return if (p != null && q != null && p.first == q.first) p.second.compareTo(q.second) else 0
    }

    private fun compararListas(x: List<Long>, y: List<Long>): Int {
        for (i in 0 until maxOf(x.size, y.size)) x.getOrElse(i) { 0 }.compareTo(y.getOrElse(i) { 0 }).let { if (it != 0) return it }
        return 0
    }

    private fun final(v: String): Pair<String, Long>? = Regex("""\d+(?:\.\d+)+[-_ ]?([A-Za-z]*)[-_. ]?(\d+)$""").find(v)?.let { it.groupValues[1].lowercase() to it.groupValues[2].toLong() }

    private fun partes(v: String): List<Long> {
        val inicio = Regex("""\d+(?:\.\d+)+""").find(v)?.value ?: return numeros.find(v)?.value?.toLongOrNull()?.let(::listOf) ?: emptyList()
        return inicio.split('.').mapNotNull { it.toLongOrNull() }
    }

    data class DeObtainium(val paquete: String, val nombre: String, val origen: Origen)

    /** Lee la exportación de Obtainium, para no volver a configurar lo que ya sigue el usuario. */
    fun leerObtainium(texto: String): List<DeObtainium> {
        val raiz = Json.parseToJsonElement(texto)
        return raiz.en("apps").lista.ifEmpty { raiz.lista }.mapNotNull { a ->
            val url = a.texto("url") ?: return@mapNotNull null
            val bruto = a.en("additionalSettings")
            val ajustes = bruto.objeto ?: runCatching { Json.parseToJsonElement(a.texto("additionalSettings") ?: "{}") }.getOrNull()
            val anfitrion = runCatching { java.net.URI(url).host }.getOrNull() ?: return@mapNotNull null
            val fuente = a.texto("overrideSource")
            val tipo = if (anfitrion == "github.com" || fuente == "GitHub" || fuente == "Codeberg" || anfitrion == "codeberg.org") Origen.Tipo.GITHUB else Origen.Tipo.OBTAINIUM
            DeObtainium(
                a.texto("id") ?: return@mapNotNull null, ajustes.texto("appName") ?: a.texto("name") ?: a.texto("id")!!,
                Origen(url, tipo, ajustes.texto("apkFilterRegEx"), ajustes.texto("filterReleaseTitlesByRegEx"), ajustes.si("includePrereleases"))
            )
        }
    }
}
