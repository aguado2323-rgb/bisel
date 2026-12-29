package com.bisel.launcher

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bisel.launcher.preferencias.Marcas
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Emuladores
import com.bisel.nucleo.Entrega

/** Lo que decide la configuración inicial: qué secciones se enseñan y qué emulador se propone para cada consola. */
class PrimeraVez(private val e: Estado, private val marcas: Marcas) {
    /** Una consola, o PC, streaming y PS5, y con qué se abre. */
    class Necesario(
        val id: String, val nombre: String, val esConsola: Boolean,
        /** El nombre de lo que ya hay instalado. */
        val puesto: String?,
        /** Lo que Bisel sabe instalar, con lo recomendado delante. */
        val opciones: List<Gestionada>,
        /** El que se instalaría. Nulo si se ha dicho que ninguno. */
        val elegido: Gestionada?,
        val recomendado: String?,
        /** Ya está o está en camino. */
        val resuelto: Boolean
    )

    // Qué se usa

    private var dichos by mutableStateOf(marcas.usosDichos)

    /** Hasta que se diga, lo que se nota: una app instalada, un juego o un aparato guardado. Quien repite la configuración parte de lo que tiene. */
    fun usa(p: Pestana): Boolean = if (dichos || e.ajustes.asistenteHecho) p !in e.ajustes.pestanasOcultas else when (p) {
        Pestana.PC -> e.appsPc.isNotEmpty() || e.juegosPc.isNotEmpty()
        Pestana.STREAMING -> e.appsStreaming.isNotEmpty() || e.juegosStreaming.isNotEmpty() || e.ajustes.equipos.any { !it.ps5 }
        Pestana.PS5 -> e.appsPs5.isNotEmpty() || e.juegosPs5.isNotEmpty() || e.ajustes.equipos.any { it.ps5 }
        else -> p !in e.ajustes.pestanasOcultas
    }

    fun cambiarUso(p: Pestana) = guardar(USOS.map { it.first }.filter { usa(it) != (it == p) }.toSet())

    fun guardarUsos() = guardar(USOS.map { it.first }.filter(::usa).toSet())

    private fun guardar(usadas: Set<Pestana>) {
        val suyas = USOS.map { it.first }.toSet()
        e.cambiar { copy(pestanasOcultas = pestanasOcultas - suyas + (suyas - usadas)) }
        dichos = true
        marcas.usosDichos = true
    }

    // Con qué se juega

    /** Lo que se ha cambiado a mano, por consola. Vacío: ninguno. */
    private var aMano by mutableStateOf<Map<String, String>>(emptyMap())

    private fun recomendado(id: String): String? = (if (e.segunda != null) e.recomendadosDoble else e.recomendados)[id]

    /** Lo recomendado para [consolas]: qué paquete y para cuáles. */
    fun recomendadas(consolas: Collection<String>): Map<String, List<String>> =
        Consolas.todas.map { it.id }.filter { it in consolas }.mapNotNull { c -> recomendado(c)?.let { it to c } }.groupBy({ it.first }, { it.second })

    private fun necesario(id: String, nombre: String, esConsola: Boolean, puesto: String?, sirven: (Gestionada) -> Boolean): Necesario {
        val suyo = recomendado(id)
        val todas = e.actualizador.apps.filter { it.paquete == suyo || sirven(it) }.sortedBy { it.paquete != suyo }
        val yaEsta = puesto ?: todas.firstOrNull { it.paquete == suyo && it.version != null }?.nombre
        val opciones = todas.filter { it.version == null }
        val elegido = opciones.firstOrNull { e.actualizador.enMarcha(it.paquete) } ?: aMano[id].let { m -> if (m == "") null else opciones.firstOrNull { it.paquete == m } ?: opciones.firstOrNull() }
        return Necesario(id, nombre, esConsola, yaEsta, opciones, elegido, suyo, yaEsta != null || elegido != null && e.actualizador.enMarcha(elegido.paquete))
    }

    val loQueHaceFalta: List<Necesario> get() = buildList {
        // Los clientes de streaming también abren entradas de PC, pero no ejecutan sus juegos.
        val deEntrada = e.catalogo.filter { it.entrega == Entrega.ENTRADA }
        fun remota(g: Gestionada) = g.origen.grupo == "streaming" && g.paquete != recomendado("ps5") || deEntrada.any { x -> x.paquetes.any { Emuladores.coincide(it, g.paquete) } }
        e.todas.filter { c -> c.id != Consolas.ANDROID && c.id != "pc" && c.id != "ps5" && Consolas.porId(c.id) != null }.forEach { c ->
            add(necesario(c.id, c.nombre, true, e.emuladores(c.id).firstOrNull()?.let(e::nombre)) { c.id in it.consolas })
        }
        if (usa(Pestana.PC)) add(necesario("pc", "Juegos de PC", false, e.appsPc.firstOrNull()?.nombre) { "pc" in it.consolas && !remota(it) })
        if (usa(Pestana.STREAMING)) add(necesario("streaming", "Streaming", false, e.appsStreaming.firstOrNull()?.nombre, ::remota))
        if (usa(Pestana.PS5)) add(necesario("ps5", "PlayStation 5", false, e.appsPs5.firstOrNull()?.nombre) { false })
    }

    /** Lo que se instalaría ahora. Un mismo emulador puede servir para varias consolas. */
    val porInstalar: List<Gestionada> get() = loQueHaceFalta.filter { !it.resuelto }.mapNotNull { it.elegido }.distinctBy { it.paquete }

    fun elegir(n: Necesario, d: Int) {
        val l = n.opciones.map { it.paquete } + ""
        aMano = aMano + (n.id to l[(l.indexOf(n.elegido?.paquete ?: "") + d).mod(l.size)])
    }

    fun instalar() {
        val l = porInstalar
        // Si se ha preferido otro, que sea también el que abra sus juegos aunque luego haya más.
        val otros = loQueHaceFalta.filter { it.esConsola && !it.resuelto && it.elegido != null && it.elegido.paquete != it.recomendado }.associate { it.id to it.elegido!!.paquete }
        if (otros.isNotEmpty()) e.cambiar { copy(emuladorConsola = emuladorConsola + otros) }
        e.instalarEstas(l)
    }

    /** RetroArch se instala sin núcleos: hay que bajar el de cada consola desde dentro. */
    fun nucleo(consola: String, paquete: String): String? =
        e.catalogo.firstOrNull { it.nucleos.isNotEmpty() && paquete in it.origenes }?.nucleos?.get(consola)?.let { NUCLEOS[it] ?: it }

    companion object {
        val USOS = listOf(
            Triple(Pestana.PC, "Juegos de PC", "Los de Steam y otras tiendas, ejecutados en esta consola."),
            Triple(Pestana.STREAMING, "Streaming", "Los juegos de tu PC, encendido y en tu red."),
            Triple(Pestana.PS5, "PlayStation 5", "Tu PS5 a distancia, con PXPlay.")
        )

        /** Cómo los llama RetroArch en su lista. */
        val NUCLEOS = mapOf(
            "swanstation" to "SwanStation", "ppsspp" to "PPSSPP", "melondsds" to "melonDS DS", "mgba" to "mGBA", "gambatte" to "Gambatte", "mupen64plus_next_gles3" to "Mupen64Plus-Next GLES3", "snes9x" to "Snes9x",
            "mesen" to "Mesen", "flycast" to "Flycast", "yabasanshiro" to "YabaSanshiro", "genesis_plus_gx" to "Genesis Plus GX", "fbneo" to "FinalBurn Neo"
        )
    }
}
