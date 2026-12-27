package com.bisel.launcher.descargas

import java.io.File

private class DeMentira(private val medias: (File) -> Long, private val tirar: (File) -> Unit, private val bajar: (File, () -> Boolean, (Long, Long) -> Unit) -> Unit) : Procedencia {
    override val nombre = "la prueba"
    override fun aMedias(destino: File) = medias(destino)
    override fun descartar(destino: File) = tirar(destino)
    override fun traer(destino: File, seguir: () -> Boolean, avance: (Long, Long) -> Unit) = bajar(destino, seguir, avance)
}

/** Una descarga que hace lo que diga la prueba. */
fun baja(id: String, titulo: String, consola: String, archivo: String, total: Long, varios: Boolean = false, aMedias: (File) -> Long = { 0 }, descartar: (File) -> Unit = {}, traer: (File, () -> Boolean, (Long, Long) -> Unit) -> Unit) =
    Descarga(id, titulo, consola, archivo, total, varios, origen = DeMentira(aMedias, descartar, traer))
