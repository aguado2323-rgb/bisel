package com.bisel.nucleo

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

// Lectura tolerante: los servidores cambian y un campo que falta no debe tirar una lista entera.

internal val JsonElement?.objeto: JsonObject? get() = this as? JsonObject
internal val JsonElement?.lista: List<JsonElement> get() = (this as? JsonArray) ?: emptyList()
internal fun JsonElement?.en(clave: String): JsonElement? = (this as? JsonObject)?.get(clave)
internal fun JsonElement?.texto(clave: String): String? = (en(clave) as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
internal fun JsonElement?.entero(clave: String): Int? = (en(clave) as? JsonPrimitive)?.let { it.contentOrNull?.toIntOrNull() ?: it.doubleOrNull?.toInt() }
internal fun JsonElement?.largo(clave: String): Long? = (en(clave) as? JsonPrimitive)?.let { it.contentOrNull?.toLongOrNull() ?: it.doubleOrNull?.toLong() }
internal fun JsonElement?.decimal(clave: String): Double? = (en(clave) as? JsonPrimitive)?.doubleOrNull
internal fun JsonElement?.si(clave: String): Boolean = (en(clave) as? JsonPrimitive)?.booleanOrNull ?: false
internal fun JsonElement?.textos(clave: String): List<String> = en(clave).lista.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { t -> t.isNotBlank() } }
