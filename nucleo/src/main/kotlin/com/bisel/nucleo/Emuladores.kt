package com.bisel.nucleo

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Un emulador del catálogo junto al paquete que de verdad está instalado. */
data class Instalado(val emulador: Emulador, val paquete: String)

object Emuladores {
    /** Lee la lista de `emuladores.json`. Se puede ampliar sin tocar el código. */
    fun leer(json: String): List<Emulador> = Json.parseToJsonElement(json).jsonObject.getValue("emuladores").jsonArray.map { e ->
        val o = e.jsonObject
        Emulador(
            id = o.texto("id")!!,
            nombre = o.texto("nombre")!!,
            consolas = o.lista("consolas"),
            paquetes = o.lista("paquetes"),
            actividad = o.texto("actividad"),
            accion = o.texto("accion") ?: "android.intent.action.VIEW",
            entrega = Entrega.valueOf((o.texto("entrega") ?: "uri").uppercase()),
            extra = o.texto("extra"),
            dosPantallas = (o["dosPantallas"] as? JsonPrimitive)?.booleanOrNull ?: false,
            nucleos = (o["nucleos"] as? JsonObject)?.mapValues { it.value.jsonPrimitive.content } ?: emptyMap(),
            origen = o.texto("origen")
        )
    }

    fun coincide(patron: String, paquete: String): Boolean =
        if (patron.endsWith("*")) paquete.startsWith(patron.dropLast(1)) else patron == paquete

    /**
     * Emuladores instalados para una consola, en el orden del catálogo. Si hay varias ediciones del
     * mismo emulador (estable y nocturna, por ejemplo) salen todas, para poder elegir.
     */
    fun disponibles(catalogo: List<Emulador>, consola: String, instalados: Collection<String>): List<Instalado> {
        val usados = mutableSetOf<String>()
        return catalogo.filter { consola in it.consolas }.flatMap { emulador ->
            emulador.paquetes.flatMap { patron -> instalados.filter { coincide(patron, it) }.sorted() }
                .distinct().filter { usados.add(it) }.map { Instalado(emulador, it) }
        }
    }

    fun orden(instalado: Instalado, juego: Juego, almacenamiento: String = "/storage/emulated/0"): Orden {
        val e = instalado.emulador
        val ruta = juego.ruta
        return when (e.entrega) {
            Entrega.URI -> Orden(instalado.paquete, e.actividad, e.accion, emptyMap(), ruta, e.extra)
            Entrega.RUTA -> Orden(instalado.paquete, e.actividad, e.accion, mapOf((e.extra ?: "path") to ruta), null, null)
            Entrega.ABRIR -> Orden(instalado.paquete, null, "android.intent.action.MAIN", emptyMap(), null, null)
            Entrega.RETROARCH -> {
                val nucleo = e.nucleos[juego.consola] ?: error("RetroArch no tiene núcleo para ${juego.consola}")
                val datos = "/data/data/${instalado.paquete}"
                val externo = "$almacenamiento/Android/data/${instalado.paquete}/files"
                Orden(
                    instalado.paquete, e.actividad, e.accion,
                    linkedMapOf(
                        "ROM" to ruta,
                        "LIBRETRO" to "$datos/cores/${nucleo}_libretro_android.so",
                        "CONFIGFILE" to "$externo/retroarch.cfg",
                        "IME" to "com.android.inputmethod.latin/.LatinIME",
                        "DATADIR" to datos,
                        "SDCARD" to almacenamiento,
                        "EXTERNAL" to externo
                    ),
                    null, null
                )
            }
        }
    }

    private fun JsonObject.texto(clave: String): String? = (this[clave] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.lista(clave: String): List<String> = (this[clave] as? JsonArray)?.map { it.jsonPrimitive.content } ?: emptyList()
}
