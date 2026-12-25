package com.bisel.launcher

import android.content.Context
import com.bisel.nucleo.Desplazamiento
import com.bisel.nucleo.Destino
import org.json.JSONArray
import org.json.JSONObject

enum class Tema(val nombre: String, val lema: String) {
    ESCAPARATE("Escaparate", "El arte del juego manda y se funde con el fondo."),
    VITRINA("Vitrina", "Carátulas grandes sobre fondo liso."),
    CARTEL("Cartel", "El arte entero, como un póster, y listas para elegir."),
    PANORAMICO("Panorámico", "Todo en horizontal, con imágenes anchas."),
    TIPOGRAFICO("Tipográfico", "Sin imágenes: letra enorme y listas.")
}

data class Registro(val ultima: Long, val minutos: Int)

/** Todo lo que el usuario puede cambiar, más favoritos e historial. Cero en filas o columnas es automático. */
data class Ajustes(
    val tema: Tema = Tema.ESCAPARATE,
    val oscuro: Boolean = true,
    val dosPantallas: Boolean = true,
    val intercambiar: Boolean = false,
    val columnasJuegos: Int = 0,
    val filasJuegos: Int = 0,
    val columnasConsolas: Int = 0,
    val filasConsolas: Int = 0,
    val desplazamiento: Desplazamiento = Desplazamiento.VERTICAL,
    val ocultas: Set<String> = emptySet(),
    val raices: List<String> = emptyList(),
    val emuladorConsola: Map<String, String> = emptyMap(),
    val emuladorJuego: Map<String, String> = emptyMap(),
    val destinoJuego: Map<String, Destino> = emptyMap(),
    val favoritos: Set<String> = emptySet(),
    val historial: Map<String, Registro> = emptyMap()
)

class Almacen(contexto: Context) {
    private val prefs = contexto.getSharedPreferences("bisel", Context.MODE_PRIVATE)

    fun leer(): Ajustes = runCatching {
        val o = JSONObject(prefs.getString("ajustes", null) ?: return Ajustes())
        val base = Ajustes()
        Ajustes(
            tema = o.enumerado("tema", base.tema),
            oscuro = o.optBoolean("oscuro", base.oscuro),
            dosPantallas = o.optBoolean("dosPantallas", base.dosPantallas),
            intercambiar = o.optBoolean("intercambiar", base.intercambiar),
            columnasJuegos = o.optInt("columnasJuegos"),
            filasJuegos = o.optInt("filasJuegos"),
            columnasConsolas = o.optInt("columnasConsolas"),
            filasConsolas = o.optInt("filasConsolas"),
            desplazamiento = o.enumerado("desplazamiento", base.desplazamiento),
            ocultas = o.textos("ocultas").toSet(),
            raices = o.textos("raices"),
            emuladorConsola = o.mapa("emuladorConsola") { it.toString() },
            emuladorJuego = o.mapa("emuladorJuego") { it.toString() },
            destinoJuego = o.mapa("destinoJuego") { Destino.valueOf(it.toString()) },
            favoritos = o.textos("favoritos").toSet(),
            historial = o.mapa("historial") { v -> (v as JSONObject).let { Registro(it.getLong("u"), it.getInt("m")) } }
        )
    }.getOrDefault(Ajustes())

    fun guardar(a: Ajustes) {
        val o = JSONObject()
            .put("tema", a.tema.name).put("oscuro", a.oscuro)
            .put("dosPantallas", a.dosPantallas).put("intercambiar", a.intercambiar)
            .put("columnasJuegos", a.columnasJuegos).put("filasJuegos", a.filasJuegos)
            .put("columnasConsolas", a.columnasConsolas).put("filasConsolas", a.filasConsolas)
            .put("desplazamiento", a.desplazamiento.name)
            .put("ocultas", JSONArray(a.ocultas.toList()))
            .put("raices", JSONArray(a.raices))
            .put("emuladorConsola", JSONObject(a.emuladorConsola as Map<*, *>))
            .put("emuladorJuego", JSONObject(a.emuladorJuego as Map<*, *>))
            .put("destinoJuego", JSONObject(a.destinoJuego.mapValues { it.value.name } as Map<*, *>))
            .put("favoritos", JSONArray(a.favoritos.toList()))
            .put("historial", JSONObject().also { h -> a.historial.forEach { (k, r) -> h.put(k, JSONObject().put("u", r.ultima).put("m", r.minutos)) } })
        prefs.edit().putString("ajustes", o.toString()).apply()
    }

    private inline fun <reified E : Enum<E>> JSONObject.enumerado(clave: String, defecto: E): E =
        runCatching { enumValueOf<E>(getString(clave)) }.getOrDefault(defecto)

    private fun JSONObject.textos(clave: String): List<String> = optJSONArray(clave)?.let { a -> List(a.length()) { a.getString(it) } } ?: emptyList()

    private fun <T> JSONObject.mapa(clave: String, valor: (Any) -> T): Map<String, T> = optJSONObject(clave)?.let { m ->
        buildMap { m.keys().forEach { k -> runCatching { put(k, valor(m.get(k))) } } }
    } ?: emptyMap()
}
