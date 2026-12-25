package com.bisel.launcher

import android.content.Context
import com.bisel.nucleo.FalloRed
import com.bisel.nucleo.Instalado
import com.bisel.nucleo.Juego
import com.bisel.nucleo.Partidas
import com.bisel.nucleo.ReglaPartidas
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

/** Lo necesario para cerrar la sesión aunque Android haya matado a Bisel mientras se jugaba. */
@Serializable
data class SesionGuardada(
    val juego: String, val pantalla: Int, val inicio: Long, val paquete: String = "", val raiz: String? = null, val foto: Map<String, Long> = emptyMap(), val anterior: Perfil? = null,
    /** El emulador aún no tenía carpeta de partidas: si aparece al volver, todo lo que haya es de esta sesión. */
    val sinCarpeta: Boolean = false
)

/** Partidas con RomM. Siempre se guarda una copia local antes de escribir encima de una partida. */
class Sincronia(private val contexto: Context, private val biblioteca: Biblioteca, private val volumenes: () -> List<File>) {
    private val sesion = File(contexto.filesDir, "sesion.json")

    fun recordar(s: SesionGuardada) = sesion.writeText(Ajustes.json.encodeToString(s))
    fun recordada(): SesionGuardada? = runCatching { Ajustes.json.decodeFromString<SesionGuardada>(sesion.readText()) }.getOrNull()
    fun olvidar() { sesion.delete() }

    private fun protegida(ruta: String) = "/Android/data/" in ruta

    /** Carpeta de partidas de ese emulador para ese juego, si se sabe y se puede leer. */
    fun raiz(i: Instalado, j: Juego, a: Ajustes): String? {
        a.carpetaPartidas[i.paquete]?.let { return it }
        val regla = i.emulador.partidas ?: return null
        val posibles = regla.rutas.flatMap { r -> if (r == "{rom}") listOf(File(j.ruta).parentFile!!) else volumenes().map { File(it, r.replace("{paquete}", i.paquete)) } }
        // Si el juego ya tiene partida en una, esa; si no, la primera que exista.
        val legibles = posibles.filter { !protegida(it.path) && it.isDirectory }
        return (legibles.firstOrNull { Partidas.propias(it, regla, j.nombreArchivo).isNotEmpty() } ?: legibles.firstOrNull { regla.modo == ReglaPartidas.Modo.CARPETA } ?: legibles.firstOrNull())?.absolutePath
            ?: posibles.firstOrNull { protegida(it.path) && a.protegidas && Consola.disponible }?.absolutePath
    }

    /** Por qué no se pueden sincronizar las partidas de este juego, o nulo si se puede. */
    fun impedimento(i: Instalado?, j: Juego, a: Ajustes): String? = when {
        i == null -> "Falta el emulador."
        i.emulador.tarjetaComun -> "${i.emulador.nombre} guarda todos los juegos en la misma tarjeta de memoria. Copiarla pisaría las partidas de otros juegos, así que Bisel no la toca."
        i.emulador.partidas == null && a.carpetaPartidas[i.paquete] == null -> "Bisel no sabe dónde guarda ${i.emulador.nombre}. Puedes indicarlo en Emuladores y apps."
        biblioteca.cuentas.romm == null -> "Conecta RomM para guardar las partidas en tu servidor."
        biblioteca.deRomm(j) == null -> "Este juego no está en tu RomM con el mismo nombre de archivo."
        raiz(i, j, a) == null -> if (!a.protegidas && Consola.disponible) "${i.emulador.nombre} guarda en una carpeta protegida de Android. Puedes permitirlo en Ajustes, Partidas."
        else "No encuentro la carpeta de partidas de ${i.emulador.nombre}. Si guarda en Android/data, Android no deja leerla; si no, indícala en Emuladores y apps."
        else -> null
    }

    private fun regla(i: Instalado) = i.emulador.partidas ?: ReglaPartidas(emptyList())

    /** Trabaja sobre la carpeta real o, si está protegida, sobre una copia que se puede leer. */
    private fun <T> con(raiz: String, escribir: Boolean = false, f: (File) -> T): T {
        if (!protegida(raiz)) return f(File(raiz))
        val copia = File(Consola.carpetaTrabajo(contexto), raiz.hashCode().toUInt().toString(16))
        Consola.sacar(raiz, copia)
        return try { f(copia).also { if (escribir) Consola.meter(copia, raiz) } } finally { copia.deleteRecursively() }
    }

    fun foto(raiz: String): Map<String, Long> = con(raiz) { Partidas.foto(it) }

    /** Al volver del juego: qué ha cambiado. Devuelve la partida actualizada, o nulo si no se ha guardado nada. */
    fun alTerminar(s: SesionGuardada, i: Instalado, j: Juego, a: Ajustes): Partida? {
        val raiz = s.raiz ?: (if (s.sinCarpeta) raiz(i, j, a) else null) ?: return null
        val nuevas = con(raiz) { Partidas.cambiadas(it, s.foto, regla(i), j.nombreArchivo) }
        if (nuevas.isEmpty()) return null
        val antes = a.partidas[j.id]?.takeIf { it.raiz == raiz }
        // Más de tres carpetas distintas en una sesión no es la partida de un juego: mejor no adivinar.
        if (antes == null && nuevas.size > 3) return null
        return Partida(i.emulador.id, raiz, (antes?.unidades ?: emptySet()) + if (antes == null) nuevas else nuevas.intersect(antes.unidades), antes?.subida, antes?.vista ?: 0)
    }

    private fun actual(i: Instalado, j: Juego, a: Ajustes): Partida? {
        val raiz = raiz(i, j, a) ?: return null
        a.partidas[j.id]?.takeIf { it.raiz == raiz && it.unidades.isNotEmpty() }?.let { return it }
        val propias = con(raiz) { Partidas.propias(it, regla(i), j.nombreArchivo) }
        return Partida(i.emulador.id, raiz, propias)
    }

    data class Resultado(val texto: String, val partida: Partida? = null, val conflicto: Boolean = false)

    enum class Orden { AUTOMATICO, SUBIR, BAJAR }

    /** Llamar fuera del hilo principal. */
    fun sincronizar(i: Instalado, j: Juego, a: Ajustes, orden: Orden): Resultado {
        impedimento(i, j, a)?.let { throw IOException(it) }
        val servidor = biblioteca.cuentas.romm!!
        val rom = biblioteca.deRomm(j)!!
        val p = actual(i, j, a) ?: throw IOException("No encuentro la partida")
        val ranura = "bisel-" + i.emulador.id
        val remota = servidor.partidas(rom.id).firstOrNull { it.ranura == ranura }
        return con(p.raiz, orden != Orden.SUBIR) { raiz ->
            val local = if (p.unidades.isNotEmpty() && Partidas.existe(raiz, p.unidades)) Partidas.huella(raiz, p.unidades) else null
            val accion = when (orden) {
                Orden.SUBIR -> if (local == null) throw IOException("Todavía no hay partida guardada en esta consola") else Partidas.Accion.SUBIR
                Orden.BAJAR -> if (remota == null) throw IOException("RomM no tiene partida de este juego") else Partidas.Accion.BAJAR
                Orden.AUTOMATICO -> Partidas.decidir(local, p.subida, remota?.fecha, p.vista)
            }
            when (accion) {
                Partidas.Accion.NADA -> Resultado("La partida ya está al día", p)
                Partidas.Accion.PREGUNTAR -> Resultado("La partida ha cambiado aquí y en RomM. Elige cuál quieres en la ficha del juego.", p, true)
                Partidas.Accion.SUBIR -> {
                    val nueva = servidor.subirPartida(rom.id, "${j.nombreArchivo}.zip", Partidas.empaquetar(raiz, p.unidades), i.emulador.id, ranura)
                    Resultado("Partida guardada en RomM", p.copy(subida = local, vista = nueva.fecha))
                }
                Partidas.Accion.BAJAR -> {
                    val datos = servidor.bajarPartida(remota!!.id)
                    Partidas.copiar(raiz, p.unidades, copias(j))
                    val escritos = Partidas.desempaquetar(datos, raiz)
                    val unidades = p.unidades + if (regla(i).modo == ReglaPartidas.Modo.ARCHIVO) escritos else escritos.map { it.split('/').take(regla(i).nivel).joinToString("/") }
                    Resultado("Partida traída de RomM", p.copy(unidades = unidades, subida = Partidas.huella(raiz, unidades), vista = remota.fecha))
                }
            }
        }
    }

    /** Fecha de la partida del servidor si es más nueva que la última que vio esta consola. */
    fun hayMasNueva(i: Instalado, j: Juego, a: Ajustes): Long? {
        if (impedimento(i, j, a) != null) return null
        val rom = biblioteca.deRomm(j)!!
        return biblioteca.cuentas.romm!!.partidas(rom.id).firstOrNull { it.ranura == "bisel-" + i.emulador.id }?.fecha?.takeIf { it > (a.partidas[j.id]?.vista ?: 0) }
    }

    // Copias locales

    private fun copias(j: Juego) = File(Biblioteca.publica, "partidas/${j.consola}/${j.nombreArchivo}")

    fun listarCopias(j: Juego): List<File> = copias(j).listFiles()?.filter { it.extension == "zip" }?.sortedByDescending { it.name } ?: emptyList()

    fun nombreCopia(f: File): String = f.nameWithoutExtension.toLongOrNull()?.let { SimpleDateFormat("d MMM yyyy, H:mm", Locale("es", "ES")).format(Date(it)) } ?: f.name

    fun recuperar(j: Juego, p: Partida, copia: File) = con(p.raiz, true) { raiz ->
        val datos = copia.readBytes()
        Partidas.copiar(raiz, p.unidades, copias(j))
        Partidas.desempaquetar(datos, raiz)
        Unit
    }

    // Favoritos, tiempos y títulos entre consolas

    /** Mezcla lo de aquí con lo del servidor y lo deja igual en los dos sitios. */
    fun compartir(a: Ajustes): Compartidos {
        val servidor = biblioteca.cuentas.romm ?: throw FalloRed("RomM no está conectado")
        val anterior = File(contexto.filesDir, "compartido.json")
        val base = runCatching { Ajustes.json.decodeFromString<Compartidos>(anterior.readText()) }.getOrDefault(Compartidos())
        repeat(3) {
            val remoto = servidor.leerDatos("biblioteca")
            val suyo = remoto?.let { runCatching { Ajustes.json.decodeFromString<Compartidos>(it.first) }.getOrNull() } ?: Compartidos()
            val nuevo = mezclar(base, a.compartidos, suyo)
            if (nuevo == suyo || servidor.guardarDatos("biblioteca", Ajustes.json.encodeToString(nuevo), remoto?.second)) {
                anterior.writeText(Ajustes.json.encodeToString(nuevo))
                return nuevo
            }
        }
        throw IOException("Otra consola está guardando a la vez. Se intentará más tarde.")
    }

    companion object {
        /** Mezcla a tres: lo que cada lado ha añadido o quitado desde la última vez que coincidieron. */
        fun mezclar(base: Compartidos, aqui: Compartidos, alli: Compartidos): Compartidos {
            fun conjunto(b: Set<String>, x: Set<String>, y: Set<String>) = (x + y) - (b - x) - (b - y)
            fun titulos(): Map<String, String> = (aqui.titulos.keys + alli.titulos.keys).mapNotNull { k ->
                val b = base.titulos[k]; val x = aqui.titulos[k]; val y = alli.titulos[k]
                (if (x != b) x else y)?.let { k to it }
            }.toMap()
            val historial = (aqui.historial.keys + alli.historial.keys).associateWith { k ->
                val b = base.historial[k]?.minutos ?: 0
                val x = aqui.historial[k]; val y = alli.historial[k]
                Registro(maxOf(x?.ultima ?: 0, y?.ultima ?: 0), b + maxOf(0, (x?.minutos ?: b) - b) + maxOf(0, (y?.minutos ?: b) - b))
            }
            return Compartidos(conjunto(base.favoritos, aqui.favoritos, alli.favoritos), historial, titulos(), conjunto(base.ocultos, aqui.ocultos, alli.ocultos))
        }
    }
}
