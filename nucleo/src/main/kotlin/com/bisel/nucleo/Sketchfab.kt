package com.bisel.nucleo

import java.io.File
import kotlinx.serialization.json.JsonElement

/** Un modelo 3D que se puede bajar, con su autor y su licencia, que hay que enseñar siempre. */
data class Modelo3d(val id: String, val nombre: String, val autor: String, val licencia: String, val miniatura: String?, val tamano: Long, val caras: Long) {
    val credito: String get() = listOf("\"$nombre\"", autor, licencia, "sketchfab.com/3d-models/$id").filter { it.isNotEmpty() }.joinToString(", ")
}

/** Sketchfab: buscar no pide cuenta; bajar pide la clave gratuita del perfil. */
class Sketchfab(private val clave: String, private val leer: (String, Map<String, String>) -> JsonElement = { u, c -> Red.exigir(u, cabeceras = c, espera = 30_000).json }) {
    fun buscar(texto: String): List<Modelo3d> = leer("https://api.sketchfab.com/v3/search?" + Red.consulta("type" to "models", "downloadable" to "true", "q" to texto, "sort_by" to "-likeCount", "count" to 24), emptyMap())
        .en("results").lista.mapNotNull { m ->
            val glb = m.en("archives").en("glb")
            Modelo3d(
                m.texto("uid") ?: return@mapNotNull null, m.texto("name") ?: "", m.en("user").let { it.texto("displayName") ?: it.texto("username") } ?: "", m.en("license").texto("label") ?: "",
                m.en("thumbnails").en("images").lista.filter { (it.entero("width") ?: 0) >= 200 }.minByOrNull { it.entero("width") ?: 0 }.texto("url"), glb.largo("size") ?: 0, m.largo("faceCount") ?: 0
            )
        }.filter { it.tamano <= MAXIMO }

    fun bajar(m: Modelo3d, destino: File, avance: (Long, Long) -> Unit) {
        val r = leer("https://api.sketchfab.com/v3/models/${m.id}/download", mapOf("Authorization" to "Token $clave"))
        val url = r.en("glb").texto("url") ?: throw FalloRed("Ese modelo no se puede bajar en formato GLB")
        Red.descargar(url, destino, avance = avance)
    }

    companion object {
        const val MAXIMO = 80L * 1024 * 1024

        /** Los archivos .glb empiezan siempre igual. */
        fun vale(f: File): Boolean = f.length() in 20..MAXIMO && f.inputStream().use { it.readNBytes(4) }.toString(Charsets.US_ASCII) == "glTF"
    }
}
