package com.bisel.nucleo

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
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
            soloExtra = o.si("soloExtra"),
            tipo = o.texto("tipo"),
            dosPantallas = (o["dosPantallas"] as? JsonPrimitive)?.booleanOrNull ?: false,
            nucleos = (o["nucleos"] as? JsonObject)?.mapValues { it.value.jsonPrimitive.content } ?: emptyMap(),
            extensiones = o.lista("extensiones").toSet(),
            fijos = (o["fijos"] as? JsonObject)?.mapValues { (_, v) -> v.jsonPrimitive.let { it.booleanOrNull ?: (if (it.isString) it.content else it.intOrNull ?: it.content) } } ?: emptyMap(),
            numerico = o.si("numerico"),
            extraTienda = o.texto("extraTienda"),
            origenes = (o["origenes"] as? JsonObject)?.mapValues { (_, v) -> origen(v as JsonObject) } ?: emptyMap(),
            partidas = (o["partidas"] as? JsonObject)?.let { p ->
                ReglaPartidas(
                    p.lista("rutas"), p.texto("cola") ?: "", if (p.texto("modo") == "archivo") ReglaPartidas.Modo.ARCHIVO else ReglaPartidas.Modo.CARPETA,
                    p.entero("perfil") ?: 0, p.lista("carpetas"), p.texto("codigo")?.let { Codigo.valueOf(it.uppercase()) }, p.si("comun"), p.lista("extensiones").toSet()
                )
            },
            tarjetaComun = o.si("tarjetaComun")
        )
    }

    /** Las demás apps que Bisel mantiene al día: las de PC, streaming y utilidades. */
    fun leerApps(json: String): Map<String, Origen> =
        (Json.parseToJsonElement(json).jsonObject["apps"] as? JsonObject)?.mapValues { (_, v) -> origen(v as JsonObject) } ?: emptyMap()

    /** Con qué se propone abrir cada consola al configurar Bisel. Con dos pantallas puede ser otro. */
    fun leerRecomendados(json: String, dosPantallas: Boolean): Map<String, String> =
        (Json.parseToJsonElement(json).jsonObject["recomendados"] as? JsonObject)?.mapNotNull { (k, v) ->
            (if (v is JsonObject) v.texto(if (dosPantallas) "dos" else "una") else v.jsonPrimitive.content)?.let { k to it }
        }?.toMap() ?: emptyMap()

    private fun origen(o: JsonObject) = Origen(
        o.texto("url")!!, Origen.Tipo.valueOf((o.texto("tipo") ?: "github").uppercase()), o.texto("apk"), o.texto("titulo"), o.si("preliminares"), o.texto("version"), o.texto("nombre"),
        o.texto("grupo"), o.texto("que"), o.si("soloAyn"), o.lista("pasos")
    )

    fun coincide(patron: String, paquete: String): Boolean =
        if (patron.endsWith("*")) paquete.startsWith(patron.dropLast(1)) else patron == paquete

    /**
     * Emuladores instalados para una consola, en el orden del catálogo. Si hay varias ediciones del
     * mismo emulador (estable y nocturna, por ejemplo) salen todas, para poder elegir.
     */
    fun disponibles(catalogo: List<Emulador>, juego: Juego, instalados: Collection<String>): List<Instalado> =
        instalados(catalogo.filter { it.abre(juego) }, instalados)

    fun disponibles(catalogo: List<Emulador>, consola: String, instalados: Collection<String>): List<Instalado> =
        instalados(catalogo.filter { consola in it.consolas }, instalados)

    private fun instalados(posibles: List<Emulador>, instalados: Collection<String>): List<Instalado> {
        val usados = mutableSetOf<String>()
        return posibles.flatMap { emulador ->
            emulador.paquetes.flatMap { patron -> instalados.filter { coincide(patron, it) }.sorted() }
                .distinct().filter { usados.add(it) }.map { Instalado(emulador, it) }
        }
    }

    fun orden(instalado: Instalado, juego: Juego, almacenamiento: String = "/storage/emulated/0", leer: (String) -> String = { File(it).readText() }): Orden {
        val e = instalado.emulador
        val ruta = if (juego.consola == "xbox360") JuegoXbox360.ejecutable(File(juego.ruta))?.path ?: juego.ruta else juego.ruta
        return when (e.entrega) {
            Entrega.URI -> Orden(instalado.paquete, e.actividad, e.accion, e.fijos, ruta, e.extra, e.tipo, e.soloExtra)
            Entrega.RUTA -> Orden(instalado.paquete, e.actividad, e.accion, e.fijos + ((e.extra ?: "path") to ruta), null, null)
            Entrega.TIENDA -> {
                val numero = JuegosPc.numero(leer(ruta)) ?: error("${juego.nombreArchivo} no contiene el número del juego")
                val extras = LinkedHashMap<String, Any>(e.fijos)
                extras[e.extra ?: "app_id"] = if (e.numerico) numero.toIntOrNull() ?: error("Número de juego no válido") else numero
                e.extraTienda?.let { extras[it] = JuegosPc.tienda(ruta) }
                Orden(instalado.paquete, e.actividad, e.accion, extras, null, null)
            }
            Entrega.PREPARADO -> {
                val actividad = e.actividad?.replace("{paquete}", instalado.paquete)
                val numero = if (JuegoSwitch.preparado(ruta)) null else JuegoSwitch.numero(ruta)
                if (numero == null && ruta.substringAfterLast('.').lowercase() in listOf("nsz", "xcz")) error("${e.nombre} abre los juegos que ha preparado él, y por el nombre de este no se sabe cuál es. Ponle su número entre corchetes, o en ${e.nombre} ve a Settings, Library, Add folder, Frontend y elige tu carpeta de Switch")
                Orden(instalado.paquete, actividad, e.accion, if (numero != null) mapOf("title_id" to numero) else mapOf("game" to ruta), null, null)
            }
            Entrega.ENTRADA -> {
                val x = EntradaStreaming.leer(leer(ruta)) ?: error("${juego.nombreArchivo} no dice en qué PC está el juego")
                Orden(instalado.paquete, e.actividad, e.accion, e.fijos + x.extras, null, null)
            }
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

    private fun JsonObject.lista(clave: String): List<String> = textos(clave)
}
