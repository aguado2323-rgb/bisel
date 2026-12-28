package com.bisel.nucleo

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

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
    val nombre: String? = null,
    /** En qué grupo sale al elegir qué instalar: emulador, pc, streaming o utilidad. */
    val grupo: String? = null,
    /** Para qué sirve, en pocas palabras. */
    val que: String? = null,
    /** Solo sirve en las consolas AYN. */
    val soloAyn: Boolean = false,
    /** En una web, los enlaces que hay que seguir antes de llegar a la página de los APK. De varios, el de la versión más alta. */
    val pasos: List<String> = emptyList()
) {
    /** OBTAINIUM es lo que Bisel no sabe leer: tiendas que no dejan bajar sin su app o sin pasar por anuncios. */
    enum class Tipo { GITHUB, RELEASE_JSON, WEB, OBTAINIUM, FDROID, GITLAB, APK }
}

data class Paquete(val nombre: String, val url: String, val tamano: Long, val fecha: Long = 0)

data class Publicacion(val etiqueta: String, val titulo: String, val fecha: Long, val preliminar: Boolean, val paquete: Paquete, val version: String = etiqueta, /** Lo que cuenta el proyecto de esa versión. */ val notas: String = "") {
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

    /** La lista de apps de una dirección. De la página de un archivo en GitHub, el archivo. */
    fun pedirLista(url: String): String =
        Red.exigir(Regex("^https://github\\.com/([^/]+/[^/]+)/blob/(.+)$").matchEntire(url)?.let { "https://raw.githubusercontent.com/${it.groupValues[1]}/${it.groupValues[2]}" } ?: url).texto

    /** La publicación más reciente que sirve para esta consola, o nulo si no hay ninguna con APK. */
    fun ultima(o: Origen, minimoDias: Int = 0, ahora: Long = System.currentTimeMillis()): Publicacion? = when (o.tipo) {
        Origen.Tipo.GITHUB -> elegir(o, publicaciones(api(o.url).let { Red.exigir(it, cabeceras = cabeceras(it)) }.json), minimoDias, ahora)
        Origen.Tipo.RELEASE_JSON -> Red.exigir(o.url).json.let { r -> elegir(o.copy(preliminares = true), listOf(r), minimoDias, ahora) }
        Origen.Tipo.WEB -> o.pasos.fold(o.url) { url, paso -> seguir(url, Red.exigir(url).texto, paso) ?: return null }.let { enWeb(o.copy(url = it), Red.exigir(it).texto) }
        Origen.Tipo.FDROID -> enFdroid(o.url).let { (api, repo) -> leerFdroid(Red.exigir(api).json, repo) }
        Origen.Tipo.GITLAB -> elegir(o, deGitlab(Red.exigir(gitlab(o.url)).json), minimoDias, ahora)
        Origen.Tipo.APK -> Red.pedir(o.url, "HEAD").let { r ->
            if (!r.correcta) throw FalloRed(Red.explicar(r.codigo), r.codigo)
            val fecha = r.cabecera("last-modified")?.let { runCatching { java.time.ZonedDateTime.parse(it, java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }.getOrNull() } ?: 0
            val nombre = o.url.substringBefore('?').substringAfterLast('/')
            val version = Regex("""\d+(?:[._]\d+)+""").find(nombre)?.value?.replace('_', '.') ?: java.time.Instant.ofEpochMilli(fecha).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString()
            Publicacion(version, version, fecha, false, Paquete(nombre, o.url, r.cabecera("content-length")?.toLongOrNull() ?: 0, fecha))
        }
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
                Publicacion(etiqueta, r.texto("name") ?: etiqueta, maxOf(Romm.fecha(r.texto("published_at") ?: r.texto("created_at")), apk.fecha), r.si("prerelease"), apk, o.version?.let { Regex(it).find(etiqueta)?.groupValues?.getOrNull(1) } ?: etiqueta, (r.texto("body") ?: "").trim().take(2_000))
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

    private fun enlaces(html: String) = Regex("""href=["']([^"']+)["']""").findAll(html).map { it.groupValues[1].replace("&amp;", "&") }

    /** El enlace de la página que cumple [paso]; si hay varios, el de la versión más alta. */
    internal fun seguir(url: String, html: String, paso: String): String? = Regex(paso).let { p ->
        enlaces(html).map { java.net.URI(url).resolve(it.replace(" ", "%20")).toString() }.filter { p.containsMatchIn(it) }.maxWithOrNull { a, b -> compararListas(partes(a), partes(b)) }
    }

    internal fun enWeb(o: Origen, html: String): Publicacion? {
        val filtro = Regex(o.filtroApk ?: """\.apk$""")
        // Con pasos, la versión suele estar en la carpeta y no en el nombre del archivo.
        val enlaces = enlaces(html).map { if (o.pasos.isEmpty()) it else java.net.URI(o.url).resolve(it.replace(" ", "%20")).toString() }.filter { filtro.containsMatchIn(it) }.toList()
        fun version(e: String) = o.version?.let { Regex(it).find(e)?.let { m -> m.groupValues.getOrElse(1) { m.value } } } ?: Regex("""\d+(?:[._]\d+)+""").find(e.substringBefore('?'))?.value?.replace('_', '.')
        // La página puede listar también las anteriores, en cualquier orden.
        val enlace = enlaces.filter { version(it) != null }.maxWithOrNull { a, b -> compararListas(partes(version(a)!!), partes(version(b)!!)) } ?: return null
        val url = java.net.URI(o.url).resolve(enlace.replace(" ", "%20")).toString()
        val version = version(enlace)!!
        return Publicacion(version, version, 0, false, Paquete(url.substringAfterLast('/'), url, 0))
    }

    /** De la página de una app en F-Droid o IzzyOnDroid, dónde preguntar por ella y de dónde se baja. */
    internal fun enFdroid(url: String): Pair<String, String> {
        val u = java.net.URI(url)
        val id = u.path.trim('/').split('/').last { '.' in it }
        return if (u.host.contains("izzysoft")) "https://apt.izzysoft.de/fdroid/api/v1/packages/$id" to "https://apt.izzysoft.de/fdroid/repo/" else "https://f-droid.org/api/v1/packages/$id" to "https://f-droid.org/repo/"
    }

    internal fun leerFdroid(r: JsonElement, repo: String): Publicacion? {
        val id = r.texto("packageName") ?: return null
        val versiones = r.en("packages").lista
        val v = versiones.firstOrNull { it.largo("versionCode") == r.largo("suggestedVersionCode") } ?: versiones.maxByOrNull { it.largo("versionCode") ?: 0 } ?: return null
        val nombre = v.texto("versionName") ?: return null
        return Publicacion(nombre, nombre, 0, false, Paquete("${id}_${v.largo("versionCode")}.apk", "$repo${id}_${v.largo("versionCode")}.apk", 0))
    }

    internal fun gitlab(url: String): String { val u = java.net.URI(url); return "${u.scheme}://${u.host}/api/v4/projects/${Red.codificar(u.path.trim('/').substringBefore("/-/"))}/releases" }

    /** Las publicaciones de GitLab, contadas como las de GitHub. */
    private fun deGitlab(j: JsonElement): List<JsonElement> = j.lista.map { r ->
        buildJsonObject {
            put("tag_name", r.texto("tag_name") ?: ""); put("name", r.texto("name") ?: ""); put("published_at", r.texto("released_at") ?: ""); put("prerelease", r.si("upcoming_release"))
            put("assets", JsonArray(r.en("assets").en("links").lista.map { l -> buildJsonObject { val u = l.texto("direct_asset_url") ?: l.texto("url") ?: ""; put("name", (l.texto("name") ?: "").let { n -> if (n.endsWith(".apk")) n else u.substringAfterLast('/') }); put("browser_download_url", u) } }))
        }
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

    data class DeLista(val paquete: String, val nombre: String, val origen: Origen)

    /**
     * Lee una lista de apps en JSON. Es el mismo formato que exporta Obtainium: {"apps": [{"id", "url", "name",
     * "additionalSettings"}]}. De cada una basta con el identificador y la dirección.
     */
    fun leerLista(texto: String): List<DeLista> {
        val raiz = runCatching { Json.parseToJsonElement(texto.trim().removePrefix("\uFEFF")) }.getOrNull()?.takeIf { it is JsonArray || it.objeto != null } ?: throw FalloRed("Eso no es un archivo JSON")
        val apps = raiz.en("apps").lista.ifEmpty { raiz.lista }
        return apps.mapNotNull { a ->
            val url = a.texto("url")?.trim() ?: return@mapNotNull null
            val bruto = a.en("additionalSettings")
            val ajustes = bruto.objeto ?: runCatching { Json.parseToJsonElement(a.texto("additionalSettings") ?: "{}") }.getOrNull()
            fun regla(k: String) = ajustes.texto(k)?.takeIf { it.isNotBlank() }?.takeIf { r -> runCatching { Regex(r) }.isSuccess }
            val tipo = tipo(url, a.texto("overrideSource")) ?: return@mapNotNull null
            val id = a.texto("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            DeLista(
                id, ajustes.texto("appName")?.takeIf { it.isNotBlank() } ?: a.texto("name")?.takeIf { it.isNotBlank() } ?: id,
                Origen(url, tipo, if (tipo == Origen.Tipo.WEB) regla("customLinkFilterRegex") ?: regla("apkFilterRegEx") else regla("apkFilterRegEx"), regla("filterReleaseTitlesByRegEx"), ajustes.si("includePrereleases"), regla("versionExtractionRegEx"), pasos = ajustes.en("intermediateLink").lista.mapNotNull { it.texto("customLinkFilterRegex")?.takeIf { r -> r.isNotBlank() && runCatching { Regex(r) }.isSuccess } })
            )
        }.distinctBy { it.paquete }
    }

    private fun tipo(url: String, fuente: String?): Origen.Tipo? {
        val sitio = runCatching { java.net.URI(url).host }.getOrNull()?.removePrefix("www.") ?: return null
        return when {
            fuente == "GitHub" || sitio == "github.com" || fuente == "Codeberg" || fuente == "Forgejo (Codeberg)" || sitio == "codeberg.org" -> Origen.Tipo.GITHUB
            fuente == "GitLab" || sitio == "gitlab.com" -> Origen.Tipo.GITLAB
            sitio == "f-droid.org" && "/packages/" in url || sitio.contains("izzysoft.de") -> Origen.Tipo.FDROID
            url.substringBefore('?').endsWith(".apk") -> Origen.Tipo.APK
            fuente == "HTML" -> Origen.Tipo.WEB
            fuente != null || listOf("apkmirror", "apkpure", "aptoide", "uptodown", "t.me", "farsroid", "tencent", "huawei", "coolapk", "rustore").any { it in sitio } -> Origen.Tipo.OBTAINIUM
            else -> Origen.Tipo.WEB
        }
    }

    /** La lista en ese mismo formato, para llevarla a otra consola o abrirla con Obtainium. */
    fun escribirLista(apps: List<DeLista>): String = buildJsonObject {
        put("apps", JsonArray(apps.map { a ->
            buildJsonObject {
                put("id", a.paquete); put("url", a.origen.url); put("name", a.nombre); put("author", runCatching { java.net.URI(a.origen.url).path.trim('/').substringBefore('/') }.getOrDefault(""))
                val ajustes = buildJsonObject {
                    put("includePrereleases", a.origen.preliminares); put("appName", a.nombre)
                    a.origen.filtroApk?.let { put(if (a.origen.tipo == Origen.Tipo.WEB) "customLinkFilterRegex" else "apkFilterRegEx", it) }
                    a.origen.filtroTitulo?.let { put("filterReleaseTitlesByRegEx", it) }; a.origen.version?.let { put("versionExtractionRegEx", it) }
                    if (a.origen.pasos.isNotEmpty()) put("intermediateLink", JsonArray(a.origen.pasos.map { p -> buildJsonObject { put("customLinkFilterRegex", p) } }))
                }
                put("additionalSettings", ajustes.toString())
                if (a.origen.tipo == Origen.Tipo.WEB) put("overrideSource", "HTML")
            }
        }))
    }.toString()
}
