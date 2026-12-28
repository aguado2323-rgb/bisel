package com.bisel.nucleo

/**
 * Lo que pasa en la consola mientras nadie la toca, para saber si lo que la calienta es Bisel, otra app o el modo de
 * rendimiento. Los tantos por ciento del procesador son de todos sus núcleos juntos.
 */
data class Reposo(
    /** Procesador que gasta Bisel. */
    val bisel: Double,
    /** Veces por segundo que Bisel ha dibujado, entre todas sus pantallas. */
    val dibuja: Double,
    /** Fondo animado, en vídeo o consola en 3D: lo que se mueve porque alguien lo ha elegido. */
    val seMueve: Boolean = false,
    /** Lo que siguen es solo para las consolas que dejan leerlo. */
    val procesador: Int? = null, val grafica: Int? = null,
    /** Imágenes por segundo que ha compuesto la consola, sean de quien sean. */
    val compone: Double? = null,
    /** Lo que gastan los demás, de más a menos. */
    val otros: List<Gasto> = emptyList(),
    val gradosAntes: Int? = null, val grados: Int? = null,
    val vatios: Double? = null,
    /** Cero es el normal. */
    val rendimiento: Int? = null, val nombreRendimiento: String = "",
    val hercios: List<Int> = emptyList(),
    val fondo: String = "", val formato: String = ""
) {
    /** [app]: tiene nombre propio y se puede cerrar. Lo demás es de Android. */
    data class Gasto(val nombre: String, val tanto: Double, val app: Boolean)

    enum class Causa { FONDO, DIBUJA, TRABAJA, OTRA_APP, OTRA_DIBUJA, RENDIMIENTO, NADA }

    val causa: Causa get() {
        val otra = otros.firstOrNull { it.app }?.tanto ?: 0.0
        return when {
            otra >= MUCHO && otra > bisel -> Causa.OTRA_APP
            dibuja >= SEGUIDO -> if (seMueve) Causa.FONDO else Causa.DIBUJA
            bisel >= MUCHO -> Causa.TRABAJA
            (compone ?: 0.0) - dibuja >= AJENO -> Causa.OTRA_DIBUJA
            (rendimiento ?: 0) > 0 -> Causa.RENDIMIENTO
            else -> Causa.NADA
        }
    }

    val titulo: String get() = when (causa) {
        Causa.OTRA_APP -> "Lo que más trabaja es otra app"
        Causa.FONDO -> "Trabaja lo que se mueve en Bisel"
        Causa.DIBUJA -> "Bisel no para de dibujar"
        Causa.TRABAJA -> "Bisel no para de trabajar"
        Causa.OTRA_DIBUJA -> "Bisel está quieto, pero otra app dibuja"
        Causa.RENDIMIENTO, Causa.NADA -> "Bisel está casi parado"
    }

    private val consejo: String get() = when (causa) {
        Causa.OTRA_APP -> "Ciérrala del todo y repite la prueba."
        Causa.FONDO -> "Con el fondo liso y sin consolas en 3D gasta mucho menos."
        Causa.DIBUJA, Causa.TRABAJA -> "No debería pasar: hazle una foto a esto y con eso se arregla."
        Causa.OTRA_DIBUJA -> "Cierra las apps recientes y repite la prueba."
        Causa.RENDIMIENTO -> "El rendimiento no está en Normal, y eso calienta aunque no se haga nada."
        Causa.NADA -> "Si la consola se calienta así, no es por Bisel."
    }

    /** Un dato por renglón, y pocos: tiene que caber en la pantalla pequeña y en una foto. */
    val texto: String get() = listOfNotNull(
        consejo,
        "Bisel gasta el ${n(bisel)} % del procesador y dibuja ${n(dibuja)} veces por segundo.",
        procesador?.let { "Toda la consola gasta el $it % del procesador." },
        grafica?.let { "La gráfica está ocupada al $it %." },
        compone?.let { "La consola compone ${n(it)} imágenes por segundo." },
        otros.filter { it.tanto >= POCO }.take(3).takeIf { it.isNotEmpty() }?.joinToString(", ") { "${it.nombre} ${n(it.tanto)} %" }?.let { "Los demás que más gastan: $it." },
        grados?.let { g -> "Procesador a $g grados, y ${gradosAntes ?: g} al empezar." },
        vatios?.let { "Consumo de la batería: ${n(it)} W." },
        listOfNotNull(
            nombreRendimiento.ifEmpty { null }?.let { "Modo de rendimiento: $it." },
            hercios.takeIf { it.isNotEmpty() }?.joinToString(" / ") { "$it Hz" }?.let { "Pantallas a $it." }
        ).joinToString(" ").ifEmpty { null },
        "Fondo: $fondo. Formato: $formato.".takeIf { fondo.isNotEmpty() }
    ).joinToString("\n")

    private fun n(v: Double) = "%.1f".format(Textos.local, v)

    /** Un proceso y lo que ha trabajado desde que empezó, en centésimas de segundo. */
    data class Proceso(val nombre: String, val centesimas: Long)

    companion object {
        /** Una app quieta no llega al 0,5 %; el 3 % de ocho núcleos es la cuarta parte de uno, todo el rato. */
        private const val MUCHO = 3.0
        private const val POCO = .3
        private const val SEGUIDO = 5.0
        /** Más alto: con la segunda pantalla encendida, Android compone por su cuenta unas cinco veces por segundo aunque nadie dibuje. */
        private const val AJENO = 12.0

        /** Lo que ha trabajado cada proceso y cómo se llama. Lo lee el servicio de la consola: Android no se lo enseña a las apps. */
        val guion = """
            for p in /proc/[0-9]*; do s=; read -r s < ${'$'}p/stat && echo "p ${'$'}s"; done 2>/dev/null
            ps -A -o PID,NAME 2>/dev/null
        """.trimIndent()

        fun procesos(salida: String): Map<Int, Proceso> {
            val (cuentas, nombres) = salida.lines().map { it.trim() }.partition { it.startsWith("p ") }
            val como = nombres.mapNotNull { l -> l.split(Regex("\\s+"), limit = 2).takeIf { it.size == 2 }?.let { p -> p[0].toIntOrNull()?.let { it to p[1] } } }.toMap()
            return cuentas.mapNotNull { l ->
                val id = l.drop(2).substringBefore(' ').toIntOrNull() ?: return@mapNotNull null
                // El nombre va entre paréntesis y puede llevar espacios: lo demás se cuenta desde el último.
                val d = l.substringAfterLast(") ", "").split(' ')
                val t = (d.getOrNull(11)?.toLongOrNull() ?: return@mapNotNull null) + (d.getOrNull(12)?.toLongOrNull() ?: return@mapNotNull null)
                id to Proceso(como[id] ?: l.substringAfter('(').substringBeforeLast(')'), t)
            }.toMap()
        }

        /** Lo que ha gastado cada nombre entre dos lecturas, de más a menos y sin [propio]. [total]: centésimas de todos los núcleos en ese rato. */
        fun gastos(antes: Map<Int, Proceso>, ahora: Map<Int, Proceso>, total: Long, propio: String, comoSeLlama: (String) -> String?): List<Gasto> {
            if (total <= 0) return emptyList()
            return ahora.mapNotNull { (id, p) ->
                val a = antes[id]
                // El que ha nacido a mitad empieza de cero.
                p.nombre.takeIf { it.substringBefore(':') != propio }?.let { it to p.centesimas - (a?.centesimas ?: 0) }
            }.groupBy({ it.first.substringBefore(':') }, { it.second }).map { (nombre, t) ->
                val app = comoSeLlama(nombre)
                Gasto(app ?: nombre.substringAfterLast('/'), t.sum() * 100.0 / total, app != null)
            }.filter { it.tanto > 0 }.sortedByDescending { it.tanto }
        }
    }
}
