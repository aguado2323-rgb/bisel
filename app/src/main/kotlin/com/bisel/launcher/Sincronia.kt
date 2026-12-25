package com.bisel.launcher

import android.content.Context
import com.bisel.nucleo.Acceso
import com.bisel.nucleo.AccesoDirecto
import com.bisel.nucleo.AccesoPorOrdenes
import com.bisel.nucleo.FalloRed
import com.bisel.nucleo.Instalado
import com.bisel.nucleo.Juego
import com.bisel.nucleo.Marca
import com.bisel.nucleo.PaquetePartida
import com.bisel.nucleo.Partidas
import com.bisel.nucleo.ReglaPartidas
import com.bisel.nucleo.Unidad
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
    val juego: String, val pantalla: Int, val inicio: Long, val paquete: String = "",
    /** Encendido de la consola y tiempo despierta al empezar: el reposo no cuenta como tiempo jugado. */
    val encendido: Int = 0, val despierta: Long = 0,
    val raiz: String? = null,
    /** Archivos de partidas antes de jugar: fecha y tamaño. Nulo si no se pudieron mirar. */
    val foto: Map<String, List<Long>>? = null,
    /** El emulador aún no tenía carpeta de partidas: si aparece al volver, todo lo que haya es de esta sesión. */
    val sinCarpeta: Boolean = false,
    val anterior: Perfil? = null
)

/** Partidas con RomM. Siempre se guarda una copia local antes de sustituir una partida. */
class Sincronia(private val contexto: Context, private val biblioteca: Biblioteca, private val volumenes: () -> List<File>) {
    private val archivoSesion = File(contexto.filesDir, "sesion.json")

    /** Las operaciones sobre las carpetas de los emuladores van de una en una. La red queda fuera. */
    private val cerrojo = Any()

    fun recordar(s: SesionGuardada) = runCatching { archivoSesion.writeText(Ajustes.json.encodeToString(s)) }
    fun recordada(): SesionGuardada? = runCatching { Ajustes.json.decodeFromString<SesionGuardada>(archivoSesion.readText()) }.getOrNull()
    /** Solo si sigue siendo la guardada: mientras se cerraba puede haber empezado otra. */
    fun olvidar(s: SesionGuardada) { if (recordada()?.inicio == s.inicio) archivoSesion.delete() }

    private val protegido by lazy { AccesoPorOrdenes(Consola.carpetaTrabajo(contexto)) { Consola.guion(contexto, it) } }

    private fun protegida(ruta: String) = "/Android/data/" in ruta

    private fun acceso(raiz: String): Acceso = if (protegida(raiz)) protegido else AccesoDirecto

    /** Carpeta de partidas de ese emulador para ese juego, si se sabe y se puede leer. */
    fun raiz(i: Instalado, j: Juego, a: Ajustes): String? {
        val regla = i.emulador.partidas ?: return null
        a.carpetaPartidas[i.paquete]?.let { return it.takeIf { r -> acceso(r).existe(r) } }
        val posibles = regla.rutas.flatMap { r -> if (r == "{rom}") listOfNotNull(File(j.ruta).parentFile) else volumenes().map { File(it, r.replace("{paquete}", i.paquete)) } }
        val legibles = posibles.filter { !protegida(it.path) && it.isDirectory }
        if (regla.modo == ReglaPartidas.Modo.ARCHIVO) legibles.firstOrNull { r -> tiene(r, j.nombreArchivo, regla) }?.let { return it.absolutePath }
        return legibles.firstOrNull()?.absolutePath ?: if (a.protegidas && Consola.disponible) posibles.firstOrNull { protegida(it.path) && protegido.existe(it.path) }?.path else null
    }

    /** Busca solo en la carpeta y en las de dentro: la de ROMs puede tener miles de archivos. */
    private fun tiene(r: File, nombre: String, regla: ReglaPartidas) =
        (listOf(r) + (r.listFiles()?.filter { it.isDirectory } ?: emptyList())).any { d -> regla.extensiones.any { File(d, "$nombre.$it").isFile } }

    /** Por qué no se pueden sincronizar las partidas de este juego, o nulo si se puede. Lee el disco: fuera del hilo principal. */
    fun impedimento(i: Instalado?, j: Juego, a: Ajustes): String? = when {
        i == null -> "Falta el emulador."
        i.emulador.tarjetaComun -> "${i.emulador.nombre} guarda todos los juegos en la misma tarjeta de memoria. Copiarla pisaría las partidas de otros juegos, así que Bisel no la toca."
        i.emulador.partidas == null -> "Bisel todavía no sabe separar las partidas de ${i.emulador.nombre}, así que no las toca."
        biblioteca.cuentas.romm == null -> "Conecta RomM para guardar las partidas en tu servidor."
        biblioteca.deRomm(j) == null -> "Este juego no está en tu RomM con el mismo nombre de archivo."
        raiz(i, j, a) == null -> when {
            i.paquete in a.carpetaPartidas -> "La carpeta de partidas que elegiste para ${i.emulador.nombre} ya no está. Cámbiala en Emuladores y apps."
            !a.protegidas && Consola.disponible -> "${i.emulador.nombre} guarda en una carpeta protegida de Android. Puedes permitirlo en Ajustes, Partidas."
            else -> "No encuentro la carpeta de partidas de ${i.emulador.nombre}. Si guarda en Android/data, Android no deja leerla. Si está en otro sitio, indícalo en Emuladores y apps."
        }
        else -> null
    }

    /** El código del juego: el que lee RomM de la ROM, el del nombre del archivo o el que se aprendió jugando. */
    fun codigo(i: Instalado, j: Juego, a: Ajustes): String? {
        val regla = i.emulador.partidas ?: return null
        val tipo = regla.codigo ?: return j.nombreArchivo
        return Partidas.codigo(tipo, biblioteca.deRomm(j)?.codigo) ?: Partidas.codigo(tipo, j.nombreArchivo) ?: a.partidas[j.id]?.takeIf { it.emulador == i.emulador.id }?.codigo
    }

    fun foto(raiz: String): Map<String, List<Long>> = synchronized(cerrojo) { acceso(raiz).listar(raiz) }.mapValues { listOf(it.value.fecha, it.value.tamano) }

    /** Al volver del juego: si ha cambiado su partida. Devuelve la ficha actualizada, o nulo si no hay nada que guardar. */
    fun alTerminar(s: SesionGuardada, i: Instalado, j: Juego, a: Ajustes): Partida? {
        val regla = i.emulador.partidas ?: return null
        val raiz = s.raiz ?: (if (s.sinCarpeta) raiz(i, j, a) else null) ?: return null
        val antes = if (s.raiz == null) emptyMap() else (s.foto ?: return null).mapValues { Marca(it.value[0], it.value[1]) }
        val ahora = synchronized(cerrojo) { acceso(raiz).listar(raiz) }
        val cambiados = Partidas.cambiados(antes, ahora)
        val codigo = codigo(i, j, a) ?: Partidas.aprender(cambiados, regla) ?: return null
        val suyas = Partidas.unidades(cambiados, regla, codigo)
        if (suyas.isEmpty()) return null
        val vieja = a.partidas[j.id]?.takeIf { it.emulador == i.emulador.id && it.codigo == codigo }
        val carpeta = if (regla.modo == ReglaPartidas.Modo.ARCHIVO) Partidas.elegir(suyas, ahora, regla).first().perfil else null
        return Partida(i.emulador.id, codigo, carpeta ?: vieja?.carpeta, vieja?.subida, vieja?.vista ?: 0, vieja?.conflicto ?: false)
    }

    data class Resultado(val texto: String, val partida: Partida)

    enum class Orden { AUTOMATICO, SUBIR, BAJAR }

    private class Local(val unidades: Set<Unidad>, val marcas: Map<String, Marca>, val paquete: PaquetePartida?)

    /** Copia la partida actual a un sitio propio y la empaqueta. Lo que haga después el emulador ya no le afecta. */
    private fun leer(raiz: String, regla: ReglaPartidas, emulador: String, codigo: String, carpeta: String?): Local = synchronized(cerrojo) {
        val marcas = acceso(raiz).listar(raiz)
        var us = Partidas.unidades(marcas.keys, regla, codigo)
        if (regla.modo == ReglaPartidas.Modo.ARCHIVO && us.map { it.perfil }.distinct().size > 1) {
            us = us.filter { it.perfil == carpeta }.toSet().ifEmpty { throw IOException("Hay varias partidas con ese nombre (${us.map { it.perfil }.distinct().joinToString(", ")}). Juega una vez desde Bisel para saber cuál es.") }
        }
        us = Partidas.elegir(us, marcas, regla)
        if (us.isEmpty()) return Local(us, marcas, null)
        val copia = File(Consola.carpetaTrabajo(contexto), "leer-${System.nanoTime()}")
        try {
            acceso(raiz).traer(raiz, us.map { it.entera }, copia)
            Local(us, marcas, Partidas.empaquetar(copia, us, regla, emulador, codigo).takeIf { it.archivos.isNotEmpty() })
        } finally {
            copia.deleteRecursively()
        }
    }

    /** Pone el paquete en su sitio. Lo que hubiera queda guardado antes en Bisel/partidas; sin copia no se escribe. */
    private fun poner(raiz: String, regla: ReglaPartidas, j: Juego, emulador: String, carpeta: String?, p: PaquetePartida): String? = synchronized(cerrojo) {
        val local = leer(raiz, regla, emulador, p.codigo, carpeta)
        if (local.unidades.isNotEmpty() && local.paquete == null) throw IOException("No se ha podido leer la partida actual para guardar una copia")
        local.paquete?.let { if (it.huella != p.huella) Partidas.copiar(it, copias(j, emulador)) }
        val destinos = Partidas.colocar(p, regla, local.marcas, local.unidades)
        val nuevo = File(Consola.carpetaTrabajo(contexto), "poner-${System.nanoTime()}")
        try {
            destinos.forEach { (ruta, b) -> File(nuevo, ruta).apply { parentFile?.mkdirs(); writeBytes(b) } }
            acceso(raiz).sustituir(raiz, local.unidades.map { it.entera }, nuevo)
        } finally {
            nuevo.deleteRecursively()
        }
        val donde = destinos.keys.first().substringBeforeLast('/', "").takeIf { regla.modo == ReglaPartidas.Modo.ARCHIVO }
        if (leer(raiz, regla, emulador, p.codigo, donde).paquete?.huella != p.huella) throw IOException("La partida no ha quedado bien escrita. Tienes la anterior en Copias en la consola.")
        donde
    }

    /** Llamar fuera del hilo principal. */
    fun sincronizar(i: Instalado, j: Juego, a: Ajustes, orden: Orden): Resultado {
        impedimento(i, j, a)?.let { throw IOException(it) }
        val servidor = biblioteca.cuentas.romm!!
        val rom = biblioteca.deRomm(j)!!
        val regla = i.emulador.partidas!!
        val raiz = raiz(i, j, a)!!
        val emulador = i.emulador.id
        val ranura = "bisel-$emulador"
        val remota = servidor.partidas(rom.id).firstOrNull { it.ranura == ranura }
        val traida = if (orden == Orden.BAJAR) PaquetePartida.leer(servidor.bajarPartida((remota ?: throw IOException("RomM no tiene partida de este juego guardada con ${i.emulador.nombre}")).id)) else null
        val codigo = codigo(i, j, a) ?: traida?.codigo ?: throw IOException("Bisel aún no sabe cuál es la partida de este juego. Juega una vez desde aquí, guarda dentro del juego y vuelve.")
        val vieja = a.partidas[j.id]?.takeIf { it.emulador == emulador && it.codigo == codigo } ?: Partida(emulador, codigo)
        val local = leer(raiz, regla, emulador, codigo, vieja.carpeta).paquete

        fun bajar(p: PaquetePartida): Resultado {
            if (p.emulador != emulador) throw IOException("Esa partida es de otro emulador")
            if (p.codigo != codigo) throw IOException("Esa partida es de otro juego (${p.codigo})")
            val donde = poner(raiz, regla, j, emulador, vieja.carpeta, p)
            return Resultado("Partida traída de RomM", vieja.copy(carpeta = donde ?: vieja.carpeta, subida = p.huella, vista = remota!!.fecha, conflicto = false))
        }
        fun subir(): Resultado {
            val p = local ?: throw IOException("Todavía no hay partida de este juego en esta consola")
            val nueva = servidor.subirPartida(rom.id, "${j.nombreArchivo}.zip", p.zip(), emulador, ranura)
            return Resultado("Partida guardada en RomM", vieja.copy(subida = p.huella, vista = nueva.fecha, conflicto = false))
        }
        return when (orden) {
            Orden.SUBIR -> subir()
            Orden.BAJAR -> bajar(traida!!)
            Orden.AUTOMATICO -> when (Partidas.decidir(local?.huella, vieja.subida, remota?.fecha, vieja.vista)) {
                Partidas.Accion.NADA -> Resultado("La partida ya está al día", vieja.copy(conflicto = false))
                Partidas.Accion.SUBIR -> subir()
                // Sin orden expresa nunca se escribe en la consola: se avisa y se elige en la ficha.
                Partidas.Accion.BAJAR, Partidas.Accion.PREGUNTAR -> {
                    val igual = runCatching { PaquetePartida.leer(servidor.bajarPartida(remota!!.id)).huella == local?.huella }.getOrDefault(false)
                    if (igual) Resultado("La partida ya está al día", vieja.copy(subida = local?.huella, vista = remota!!.fecha, conflicto = false))
                    else Resultado("En RomM hay otra partida más nueva. Elige cuál quieres en la ficha del juego, en Partida.", vieja.copy(conflicto = true))
                }
            }
        }
    }

    /** Fecha de la partida del servidor si es más nueva que la última que vio esta consola. */
    fun hayMasNueva(i: Instalado, j: Juego, a: Ajustes): Long? =
        biblioteca.cuentas.romm!!.partidas(biblioteca.deRomm(j)!!.id).firstOrNull { it.ranura == "bisel-" + i.emulador.id }?.fecha?.takeIf { it > (a.partidas[j.id]?.takeIf { p -> p.emulador == i.emulador.id }?.vista ?: 0) }

    // Copias locales

    private fun copias(j: Juego, emulador: String) = File(Biblioteca.publica, "partidas/${j.consola}/${j.nombreArchivo}/$emulador")

    fun listarCopias(j: Juego, emulador: String): List<File> = copias(j, emulador).listFiles()?.filter { it.extension == "zip" }?.sortedByDescending { it.name } ?: emptyList()

    fun fecha(t: Long): String = SimpleDateFormat("d MMM yyyy, H:mm", Locale("es", "ES")).format(Date(t))

    fun recuperar(i: Instalado, j: Juego, a: Ajustes, copia: File) {
        val regla = i.emulador.partidas ?: throw IOException("Este emulador no admite copias")
        val raiz = raiz(i, j, a) ?: throw IOException("No encuentro la carpeta de partidas")
        poner(raiz, regla, j, i.emulador.id, a.partidas[j.id]?.carpeta, PaquetePartida.leer(copia.readBytes()))
    }

    /** Comprueba la carpeta que ha elegido el usuario y devuelve la buena, aunque haya elegido una de más arriba. */
    fun carpetaValida(regla: ReglaPartidas, elegida: String): String? = Partidas.buscarRaiz(File(elegida), regla)?.absolutePath

    // Favoritos, tiempos y títulos entre consolas

    private val archivoBase = File(contexto.filesDir, "compartido.json")

    /** Mezcla lo de aquí con lo del servidor y lo guarda allí. Hay que llamar a [acordado] cuando ya se haya aplicado aquí. */
    fun compartir(aqui: Compartidos, cuenta: String): Compartidos {
        val servidor = biblioteca.cuentas.romm ?: throw FalloRed("RomM no está conectado")
        val base = runCatching { Ajustes.json.decodeFromString<BaseCompartida>(archivoBase.readText()) }.getOrNull()?.takeIf { it.cuenta == cuenta }?.datos ?: Compartidos()
        repeat(3) {
            val remoto = servidor.leerDatos("biblioteca")
            val suyo = remoto?.let { r -> runCatching { Ajustes.json.decodeFromString<Compartidos>(r.first) }.getOrElse { throw IOException("Lo guardado en RomM no se entiende. No se ha cambiado nada.") } }
            // Sin documento en el servidor no hay nada que nadie haya borrado: se empieza de cero con lo de aquí.
            val nuevo = if (suyo == null) aqui else Compartidos.mezclar(base, aqui, suyo)
            if (nuevo == suyo || servidor.guardarDatos("biblioteca", Ajustes.json.encodeToString(nuevo), remoto?.second)) return nuevo
        }
        throw IOException("Otra consola está guardando a la vez. Se intentará más tarde.")
    }

    fun acordado(c: Compartidos, cuenta: String) = runCatching { archivoBase.writeText(Ajustes.json.encodeToString(BaseCompartida(cuenta, c))) }
}

@Serializable
private data class BaseCompartida(val cuenta: String, val datos: Compartidos)
