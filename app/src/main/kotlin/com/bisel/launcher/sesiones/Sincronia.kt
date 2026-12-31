package com.bisel.launcher.sesiones

import com.bisel.launcher.Ajustes
import com.bisel.launcher.Compartidos
import com.bisel.launcher.Partida
import com.bisel.nucleo.Acceso
import com.bisel.nucleo.AccesoDirecto
import com.bisel.nucleo.AccesoPorOrdenes
import com.bisel.nucleo.Archivos
import com.bisel.nucleo.Copias
import com.bisel.nucleo.Espacio
import com.bisel.nucleo.FalloRed
import com.bisel.nucleo.Instalado
import com.bisel.nucleo.Juego
import com.bisel.nucleo.JuegoRomm
import com.bisel.nucleo.Marca
import com.bisel.nucleo.PaquetePartida
import com.bisel.nucleo.Partidas
import com.bisel.nucleo.ReglaPartidas
import com.bisel.nucleo.Romm
import com.bisel.nucleo.Temporales
import com.bisel.nucleo.Textos
import com.bisel.nucleo.Unidad
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.UUID
import kotlinx.serialization.encodeToString

/** Partidas con RomM. Siempre se guarda una copia local antes de sustituir una partida. */
class Sincronia(private val sitio: Sitio, private val romm: () -> Romm?, /** Ese juego en RomM. */ private val ficha: (Juego) -> JuegoRomm?, private val temporales: Temporales) {
    /** Las carpetas de esta consola y lo que deja hacer. */
    interface Sitio {
        /** La memoria interna, que solo ve Bisel. */
        val privada: File
        /** Donde se preparan las partidas: la ven tanto Bisel como el servicio de la consola. */
        val trabajo: File
        /** La carpeta de Bisel que ve el usuario, con las copias. */
        val publica: File
        fun volumenes(): List<File>
        /** La consola deja llegar a las carpetas protegidas de Android. */
        val conPermisos: Boolean
        /** Ejecuta unas órdenes con esos permisos y devuelve lo que escriben. */
        fun ejecutar(guion: String): String?
    }

    /** Las operaciones sobre las carpetas de los emuladores van de una en una. La red queda fuera. */
    private val cerrojo = Any()

    private val protegido by lazy { AccesoPorOrdenes(sitio.trabajo, sitio::ejecutar) }

    private fun protegida(ruta: String) = "/Android/data/" in ruta

    private fun acceso(raiz: String): Acceso = if (protegida(raiz)) protegido else AccesoDirecto

    /** Carpetas de partidas que existen y las que seguro que no. De las que no se han podido mirar no se dice nada. */
    class Sitios(val raices: List<String>, val ausentes: List<String> = emptyList())

    fun sitios(i: Instalado, j: Juego, a: Ajustes): Sitios {
        val regla = i.emulador.partidas ?: return Sitios(emptyList())
        a.carpetaPartidas[i.paquete]?.let { r -> return Sitios(listOf(r).filter { File(it).isDirectory }) }
        val (cerradas, abiertas) = regla.rutas
            .flatMap { r -> if (r == "{rom}") listOfNotNull(File(j.ruta).parent) else sitio.volumenes().map { File(it, r.replace("{paquete}", i.paquete)).path } }.distinct().partition(::protegida)
        val estados = abiertas.associateWith { File(it).isDirectory } +
            if (!a.protegidas || !sitio.conPermisos) emptyList() else cerradas.mapNotNull { r -> runCatching { r to protegido.existe(r) }.getOrNull() }
        return Sitios(estados.filterValues { it }.keys.toList(), estados.filterValues { !it }.keys.toList())
    }

    /**
     * La carpeta en la que está la partida de ese juego. Con varias posibles manda la última en la que se guardó.
     * Nulo si no se sabe: escribir en una que el emulador no mira sería perder la partida sin enterarse.
     */
    fun raiz(i: Instalado, j: Juego, a: Ajustes): String? {
        val regla = i.emulador.partidas ?: return null
        val rs = sitios(i, j, a).raices
        if (rs.size <= 1 && regla.modo == ReglaPartidas.Modo.CARPETA) return rs.firstOrNull()
        val codigo = codigo(i, j, a)
        val marcas = rs.associateWith { r -> runCatching { synchronized(cerrojo) { acceso(r).listar(r) } }.getOrDefault(emptyMap()) }
        val suyas = marcas.mapValues { (_, m) -> if (codigo == null) 0L else Partidas.ultima(propias(i, j, a, Partidas.unidades(m.keys, regla, codigo)), m) }
        suyas.maxByOrNull { it.value }?.takeIf { it.value > 0 }?.let { return it.key }
        if (regla.modo == ReglaPartidas.Modo.ARCHIVO) return a.carpetaPartidas[i.paquete]?.takeIf { it in rs }
        return marcas.maxByOrNull { (_, m) -> m.values.maxOfOrNull { it.fecha } ?: 0 }?.key
    }

    /**
     * En los emuladores que nombran la partida como la ROM puede haber dos juegos con el mismo nombre en consolas
     * distintas. Vale la carpeta que se aprendió jugando, la del núcleo de esta consola o la raíz.
     */
    private fun propias(i: Instalado, j: Juego, a: Ajustes, us: Set<Unidad>): Set<Unidad> {
        if (i.emulador.partidas?.modo != ReglaPartidas.Modo.ARCHIVO) return us
        val carpeta = a.partidas[j.id]?.takeIf { it.emulador == i.emulador.id }?.carpeta
        return us.filter { if (carpeta != null) it.perfil == carpeta else it.perfil.isEmpty() || Partidas.esDelNucleo(it.perfil, i.emulador.nucleos[j.consola]) }.toSet()
    }

    /** Por qué no se pueden sincronizar las partidas de este juego, o nulo si se puede. Lee el disco: fuera del hilo principal. */
    fun impedimento(i: Instalado?, j: Juego, a: Ajustes): String? = when {
        i == null -> "Falta el emulador."
        i.emulador.tarjetaComun -> "${i.emulador.nombre} guarda todos los juegos en la misma tarjeta de memoria. Copiarla pisaría las partidas de otros juegos, así que Bisel no la toca."
        i.emulador.partidas == null -> "Bisel todavía no sabe separar las partidas de ${i.emulador.nombre}, así que no las toca."
        romm() == null -> "Conecta RomM para guardar las partidas en tu servidor."
        ficha(j) == null -> "Este juego no está en tu RomM con el mismo nombre de archivo."
        raiz(i, j, a) == null -> when {
            i.paquete in a.carpetaPartidas -> "La carpeta de partidas que elegiste para ${i.emulador.nombre} ya no está. Cámbiala en Emuladores y apps."
            i.emulador.partidas?.modo == ReglaPartidas.Modo.ARCHIVO && sitios(i, j, a).raices.isNotEmpty() -> "Bisel aún no sabe en qué carpeta guarda ${i.emulador.nombre} este juego. Juega una vez desde aquí, guarda dentro del juego y vuelve. También puedes indicarla en Emuladores y apps."
            !a.protegidas && sitio.conPermisos -> "${i.emulador.nombre} guarda en una carpeta protegida de Android. Puedes permitirlo en Ajustes, RomM, Partidas guardadas."
            else -> "No encuentro la carpeta de partidas de ${i.emulador.nombre}. Si guarda en Android/data, Android no deja leerla. Si está en otro sitio, indícalo en Emuladores y apps."
        }
        else -> null
    }

    /** Ese juego puede tener partida en RomM. No mira el disco. */
    fun enRomm(i: Instalado, j: Juego): Boolean = j.remoto == null && i.emulador.partidas != null && romm() != null && ficha(j) != null

    /** El código del juego: el que lee RomM de la ROM, el del nombre del archivo o el que se aprendió jugando. */
    fun codigo(i: Instalado, j: Juego, a: Ajustes): String? {
        val regla = i.emulador.partidas ?: return null
        val tipo = regla.codigo ?: return j.nombreArchivo
        return Partidas.codigo(tipo, ficha(j)?.codigo) ?: Partidas.codigo(tipo, j.nombreArchivo) ?: a.partidas[j.id]?.takeIf { it.emulador == i.emulador.id }?.codigo
    }

    /** Fecha y tamaño de todo lo que hay en esas carpetas. Falla entera si falla una. */
    fun fotos(raices: List<String>): Map<String, Map<String, List<Long>>> = raices.associateWith { r -> synchronized(cerrojo) { acceso(r).listar(r) }.mapValues { listOf(it.value.fecha, it.value.tamano) } }

    /** Al volver del juego: si ha cambiado su partida. Devuelve la ficha actualizada, o nulo si no hay nada que guardar. */
    fun alTerminar(s: SesionGuardada, i: Instalado, j: Juego, a: Ajustes): Partida? {
        val regla = i.emulador.partidas ?: return null
        val antes = s.fotos ?: return null
        val raices = antes.keys + sitios(i, j, a).raices.filter { it in s.ausentes }
        val hallados = raices.mapNotNull { raiz ->
            val ahora = synchronized(cerrojo) { acceso(raiz).listar(raiz) }
            val cambiados = Partidas.cambiados(antes[raiz].orEmpty().mapValues { Marca(it.value[0], it.value[1]) }, ahora)
            val codigo = codigo(i, j, a) ?: Partidas.aprender(cambiados, regla) ?: return@mapNotNull null
            val suyas = Partidas.unidades(cambiados, regla, codigo)
            if (suyas.isEmpty()) null else Triple(codigo, Partidas.elegir(suyas, ahora, regla), Partidas.ultima(suyas, ahora))
        }
        val (codigo, suyas) = hallados.maxByOrNull { it.third } ?: return null
        val vieja = a.partidas[j.id]?.takeIf { it.emulador == i.emulador.id && it.codigo == codigo }
        val carpeta = if (regla.modo == ReglaPartidas.Modo.ARCHIVO) suyas.first().perfil else null
        return Partida(i.emulador.id, codigo, carpeta ?: vieja?.carpeta, vieja?.subida, vieja?.vista ?: 0, vieja?.conflicto ?: false)
    }

    data class Resultado(val texto: String, val partida: Partida)

    enum class Orden { AUTOMATICO, SUBIR, BAJAR }

    private class Local(val unidades: Set<Unidad>, val marcas: Map<String, Marca>, val paquete: PaquetePartida?, val ajenas: Set<String>)

    private var limpio = false

    /** Copias de trabajo que dejó un cierre a mitad. */
    private fun trabajo(nombre: String): File {
        val t = sitio.trabajo
        if (!limpio) { limpio = true; t.deleteRecursively() }
        return File(t, "$nombre-${System.nanoTime()}")
    }

    /** Copia la partida actual a un sitio propio y la empaqueta. Lo que haga después el emulador ya no le afecta. */
    private fun leer(raiz: String, i: Instalado, j: Juego, a: Ajustes, codigo: String): Local = synchronized(cerrojo) {
        val regla = i.emulador.partidas!!
        val marcas = acceso(raiz).listar(raiz)
        val todas = Partidas.unidades(marcas.keys, regla, codigo)
        val mias = propias(i, j, a, todas)
        var us = Partidas.elegir(mias, marcas, regla)
        val copia = trabajo("leer")
        try {
            if (regla.cola == "PSP/SAVEDATA") {
                // Los datos instalados de un juego ocupan mucho y no son la partida.
                val fichas = us.map { it.entera + "/PARAM.SFO" }.filter { it in marcas }
                if (fichas.isNotEmpty()) acceso(raiz).traer(raiz, fichas, copia)
                us = us.filterNot { u -> File(copia, u.entera + "/PARAM.SFO").let { it.isFile && Partidas.esInstalacion(it.readBytes()) } }.toSet()
                copia.deleteRecursively()
            }
            if (Partidas.ocupan(us, marcas) > PaquetePartida.MAXIMO) throw IOException("La partida ocupa demasiado para sincronizarla")
            val ajenas = (todas - mias).map { it.perfil }.toSet()
            if (us.isEmpty()) return Local(us, marcas, null, ajenas)
            acceso(raiz).traer(raiz, us.map { it.entera }, copia)
            Local(us, marcas, Partidas.empaquetar(copia, us, regla, i.emulador.id, codigo).takeIf { it.archivos.isNotEmpty() }, ajenas)
        } finally {
            copia.deleteRecursively()
        }
    }

    /** Pone el paquete en su sitio. Lo que hubiera queda guardado antes en Bisel/partidas; sin copia no se escribe. Devuelve los ajustes con la carpeta usada. */
    private fun poner(raiz: String, i: Instalado, j: Juego, a: Ajustes, p: PaquetePartida, recuperada: File? = null): String? = synchronized(cerrojo) {
        val regla = i.emulador.partidas!!
        // Una vez guardada la copia, lo que había no se conserva en la memoria: aún hay que volver a leer lo que quede puesto.
        val local = leer(raiz, i, j, a, p.codigo).let { l ->
            if (l.unidades.isNotEmpty() && l.paquete == null) throw IOException("No se ha podido leer la partida actual para guardar una copia")
            l.paquete?.let { if (it.huella != p.huella) Copias.guardar(it, copias(j, i.emulador.id), temporales, recuperada = recuperada) }
            Local(l.unidades, l.marcas, null, l.ajenas)
        }
        val destinos = Partidas.colocar(p, regla, local.marcas, local.unidades)
        val donde = destinos.keys.first().substringBeforeLast('/', "").takeIf { regla.modo == ReglaPartidas.Modo.ARCHIVO }
        if (donde in local.ajenas) throw IOException("En $donde hay otra partida con ese nombre y puede ser de otra consola. Juega una vez desde Bisel para saber cuál es.")
        val nuevo = trabajo("poner")
        try {
            destinos.forEach { (ruta, b) -> File(nuevo, ruta).apply { parentFile?.mkdirs(); writeBytes(b) } }
            acceso(raiz).sustituir(raiz, local.unidades.map { it.entera }, nuevo)
        } finally {
            nuevo.deleteRecursively()
        }
        val despues = if (donde == null) a else a.copy(partidas = a.partidas + (j.id to Partida(i.emulador.id, p.codigo, donde)))
        if (leer(raiz, i, j, despues, p.codigo).paquete?.huella != p.huella) throw IOException("La partida no ha quedado bien escrita. Tienes la anterior en Copias en la consola.")
        donde
    }

    /** Un archivo de paso en la memoria interna, nunca en la tarjeta. Si Bisel se cierra a mitad, se limpia al volver a abrirlo. */
    private fun <T> enObra(f: (File) -> T): T {
        val obra = temporales.abrir(File(sitio.privada, "partidas").apply { mkdirs() })
        try { return f(File(obra, "partida.zip")) }
        catch (e: IOException) { throw if (Espacio.lleno(e)) IOException("No hay sitio en la consola para preparar la partida. No se ha cambiado nada.", e) else e }
        finally { temporales.soltar(obra) }
    }

    /** Llamar fuera del hilo principal. */
    fun sincronizar(i: Instalado, j: Juego, a: Ajustes, orden: Orden): Resultado {
        impedimento(i, j, a)?.let { throw IOException(it) }
        val servidor = romm()!!
        val rom = ficha(j)!!
        val raiz = raiz(i, j, a) ?: throw IOException("No encuentro la carpeta de partidas")
        val emulador = i.emulador.id
        val ranura = "bisel-$emulador"
        val remota = servidor.partidas(rom.id).firstOrNull { it.ranura == ranura }
        val traida = if (orden == Orden.BAJAR) enObra { f -> servidor.bajarPartida((remota ?: throw IOException("RomM no tiene partida de este juego guardada con ${i.emulador.nombre}")).id, f); PaquetePartida.leer(f) } else null
        val codigo = codigo(i, j, a) ?: traida?.codigo ?: throw IOException("Bisel aún no sabe cuál es la partida de este juego. Juega una vez desde aquí, guarda dentro del juego y vuelve.")
        val vieja = a.partidas[j.id]?.takeIf { it.emulador == emulador && it.codigo == codigo } ?: Partida(emulador, codigo)
        // Al traer la del servidor no hace falta aquí: ponerla ya lee la de la consola, y tener las dos ocuparía el doble.
        val local by lazy { leer(raiz, i, j, a, codigo) }

        fun bajar(p: PaquetePartida): Resultado {
            if (p.emulador != emulador) throw IOException("Esa partida es de otro emulador")
            if (p.codigo != codigo) throw IOException("Esa partida es de otro juego (${p.codigo})")
            val donde = poner(raiz, i, j, a, p)
            return Resultado("Partida traída de RomM", vieja.copy(carpeta = donde ?: vieja.carpeta, subida = p.huella, vista = remota!!.fecha, conflicto = false))
        }
        fun subir(): Resultado {
            val p = local.paquete ?: throw IOException(
                if (local.ajenas.isEmpty()) "Todavía no hay partida de este juego en esta consola"
                else "Hay una partida con ese nombre en ${local.ajenas.joinToString(", ")}, pero puede ser de otra consola. Juega una vez desde Bisel para saber cuál es."
            )
            val nueva = enObra { f ->
                p.zip(f)
                if (!p.estaEn(f)) throw IOException("No se ha podido preparar la partida para enviarla")
                servidor.subirPartida(rom.id, "${j.nombreArchivo}.zip", f, emulador, ranura)
            }
            return Resultado("Partida guardada en RomM", vieja.copy(subida = p.huella, vista = nueva.fecha, conflicto = false))
        }
        return when (orden) {
            Orden.SUBIR -> subir()
            Orden.BAJAR -> bajar(traida!!)
            Orden.AUTOMATICO -> when (Partidas.decidir(local.paquete?.huella, vieja.subida, remota?.fecha, vieja.vista)) {
                Partidas.Accion.NADA -> Resultado("La partida ya está al día", vieja.copy(conflicto = false))
                Partidas.Accion.SUBIR -> subir()
                // Sin orden expresa nunca se escribe en la consola: se avisa y se elige en la ficha.
                Partidas.Accion.BAJAR, Partidas.Accion.PREGUNTAR -> {
                    val igual = runCatching { enObra { f -> servidor.bajarPartida(remota!!.id, f); local.paquete?.igualQue(f) == true } }.getOrDefault(false)
                    if (igual) Resultado("La partida ya está al día", vieja.copy(subida = local.paquete?.huella, vista = remota!!.fecha, conflicto = false))
                    else Resultado("En RomM hay otra partida más nueva. Elige cuál quieres en la ficha del juego, en Partida.", vieja.copy(conflicto = true))
                }
            }
        }
    }

    /** Fecha de la partida del servidor si es más nueva que la última que vio esta consola. */
    fun hayMasNueva(i: Instalado, j: Juego, a: Ajustes): Long? =
        romm()!!.partidas(ficha(j)!!.id).firstOrNull { it.ranura == "bisel-" + i.emulador.id }?.fecha?.takeIf { it > (a.partidas[j.id]?.takeIf { p -> p.emulador == i.emulador.id }?.vista ?: 0) }

    // Copias locales

    private fun copias(j: Juego, emulador: String) = File(sitio.publica, "partidas/${j.consola}/${j.nombreArchivo}/$emulador")

    /** Lee las copias: fuera del hilo principal. */
    fun listarCopias(j: Juego, emulador: String): List<Copias.Copia> = Copias.listar(copias(j, emulador))

    fun fecha(t: Long): String = SimpleDateFormat("d MMM yyyy, H:mm", Textos.local).format(Date(t))

    fun recuperar(i: Instalado, j: Juego, a: Ajustes, copia: File) {
        val raiz = raiz(i, j, a) ?: throw IOException("No encuentro la carpeta de partidas")
        poner(raiz, i, j, a, PaquetePartida.leer(copia), copia)
    }

    /** Comprueba la carpeta que ha elegido el usuario y devuelve la buena, aunque haya elegido una de más arriba. */
    fun carpetaValida(regla: ReglaPartidas, elegida: String): String? = Partidas.buscarRaiz(File(elegida), regla)?.absolutePath

    // Favoritos, tiempos y títulos entre consolas

    private val archivoBase = File(sitio.privada, "compartido.json")

    /** Mezcla lo de aquí con lo del servidor y lo guarda allí. Hay que llamar a [acordado] cuando ya se haya aplicado aquí. */
    fun compartir(aqui: Compartidos): Compartidos {
        val servidor = romm() ?: throw FalloRed("RomM no está conectado")
        val guardada = runCatching { Ajustes.json.decodeFromString<Compartidos>(archivoBase.readText()) }.getOrNull()
        repeat(3) {
            val remoto = servidor.leerDatos("biblioteca")
            val suyo = remoto?.let { r -> runCatching { Ajustes.json.decodeFromString<Compartidos>(r.first) }.getOrElse { throw IOException("Lo guardado en RomM no se entiende. No se ha cambiado nada.") } }
            // Sin documento en el servidor no hay nada que nadie haya borrado: se empieza de cero con lo de aquí.
            // La base solo vale para ese mismo documento: con otro, lo que falte no es que se haya borrado.
            val nuevo = if (suyo == null) aqui.copy(id = UUID.randomUUID().toString()) else Compartidos.mezclar(guardada?.takeIf { it.id == suyo.id && it.id.isNotEmpty() } ?: Compartidos(), aqui, suyo)
            if (nuevo == suyo || servidor.guardarDatos("biblioteca", Ajustes.json.encodeToString(nuevo), remoto?.second)) return nuevo
        }
        throw IOException("Otra consola está guardando a la vez. Se intentará más tarde.")
    }

    /** Falso si no se ha podido apuntar: entonces sigue valiendo el acuerdo anterior, entero. */
    fun acordado(c: Compartidos): Boolean = runCatching { Archivos.escribir(archivoBase) { it.writeText(Ajustes.json.encodeToString(c)) } }.getOrDefault(false)

    /** Los ajustes han cambiado por otra vía: la próxima vez se suma lo de los dos lados, sin borrar nada. */
    fun olvidarAcuerdo() { archivoBase.delete() }
}
