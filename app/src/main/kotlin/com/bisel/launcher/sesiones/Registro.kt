package com.bisel.launcher.sesiones

import com.bisel.launcher.Ajustes
import com.bisel.launcher.Perfil
import com.bisel.nucleo.Archivos
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

/** Lo necesario para cerrar la sesión aunque Android haya matado a Bisel mientras se jugaba. */
@Serializable
data class SesionGuardada(
    val juego: String, val pantalla: Int, /** También es su identidad. */ val inicio: Long, val paquete: String = "",
    /** Encendido de la consola y tiempo despierta al empezar: el reposo no cuenta como tiempo jugado. */
    val encendido: Int = 0, val despierta: Long = 0,
    /** Archivos de partidas antes de jugar, por carpeta: fecha y tamaño. Nulo si no se pudieron mirar. */
    val fotos: Map<String, Map<String, List<Long>>>? = null,
    /** Carpetas posibles que seguro que no existían: si al volver hay una, es de esta sesión. */
    val ausentes: List<String> = emptyList(),
    val anterior: Perfil? = null,
    /** El juego ya estaba abierto y solo se trajo delante. */
    val seguida: Boolean = false,
    /** El tiempo ya está apuntado. */
    val contada: Boolean = false,
    /** Cuándo se volvió y cuánto se había jugado. Se deja escrito antes de sumarlo: si Bisel se cierra entre medias, se sabe si ya está sumado. */
    val fin: Long = 0, val minutos: Int = 0
)

/** La sesión que hay que cerrar, en el disco. Se consulta al volver de cada juego, y con las fotos puede ser grande: se lee una vez. */
class RegistroDeSesion(private val archivo: File) {
    private var deMemoria: SesionGuardada? = null
    private var leida = false

    @Synchronized fun recordar(s: SesionGuardada) { deMemoria = s; leida = true; runCatching { Archivos.escribir(archivo) { it.writeText(Ajustes.json.encodeToString(s)) } } }

    @Synchronized fun recordada(): SesionGuardada? {
        if (!leida) { deMemoria = runCatching { Ajustes.json.decodeFromString<SesionGuardada>(archivo.readText()) }.getOrNull(); leida = true }
        return deMemoria
    }

    /** Solo si sigue siendo la guardada: mientras se cerraba puede haber empezado otra. */
    @Synchronized fun cambiar(inicio: Long, f: (SesionGuardada) -> SesionGuardada) { recordada()?.takeIf { it.inicio == inicio }?.let { recordar(f(it)) } }

    @Synchronized fun olvidar(inicio: Long) { if (recordada()?.inicio == inicio) { deMemoria = null; archivo.delete() } }
}
