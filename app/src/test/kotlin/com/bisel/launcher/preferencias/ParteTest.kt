package com.bisel.launcher.preferencias

import com.bisel.launcher.Acento
import com.bisel.launcher.Ajustes
import com.bisel.launcher.Tema
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

@OptIn(ExperimentalSerializationApi::class)
class ParteTest {
    private val guardados = Ajustes.serializer().descriptor.let { d -> (0 until d.elementsCount).map(d::getElementName) }

    /** Un ajuste nuevo sin parte no despertaría a nadie, y en dos no se sabría de quién es. */
    @Test
    fun cadaAjusteTieneUnaParteYSoloUna() = assertEquals(guardados.sorted(), Parte.entries.flatMap { it.nombres }.sorted())

    /** Cambiar uno solo toca su parte y ninguna más. */
    @Test
    fun cadaCambioTocaLaSuya() {
        val nuevo = Json.parseToJsonElement(muestra()).jsonObject + Json.parseToJsonElement(DESPUES).jsonObject
        guardados.forEach { n ->
            val c = Cambio(Ajustes(), Ajustes.leer(JsonObject(mapOf(n to nuevo.getValue(n))).toString()))
            assertEquals(Parte.entries.filter { n in it.nombres }.toSet(), c.partes, n)
        }
    }

    @Test
    fun elColorNoMueveLasListas() {
        val a = Ajustes()
        assertFalse(Cambio(a, a.copy(acento = Acento.AZUL, volumenInterfaz = 10)).mueveListas)
        listOf(a.copy(tema = Tema.CARTEL), a.copy(letra = 90), a.copy(interfaz = 90), a.copy(dosPantallas = false), a.copy(favoritos = setOf("a"))).forEach { assertTrue(Cambio(a, it).mueveListas) }
    }
}

/** Los que han llegado después de la 0.3.25, también distintos de los de fábrica. */
private const val DESPUES = """{"botonEncima":false,"botonEncimaSitio":[0,900],"panelesEncima":["switch/a.nsp"],"sinBotonEncima":["switch/a.nsp"],"logosPanorama":false,"menuEntero":true,"abajo":{"renglones":5},"opcionesUna":{"lados":2},"porFormatoUna":{"Cartel":{"tema":"CARTEL"}},"individual":{"tema":"CARTEL"},"portadaUna":"Escaparate","profundidad":75,"reducido":true,"intensidad":60,"vibrarAlNavegar":false,"caratulasGrandes":true,"nombresBarra":true,"busquedas":["marea"]}"""

/** Todos los ajustes, distintos de los de fábrica, tal como los escribe la 0.3.25. */
internal fun muestra(): String = ParteTest::class.java.getResource("/ajustes-0.3.25.json")!!.readText()
