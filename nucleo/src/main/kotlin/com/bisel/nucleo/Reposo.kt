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
    /** [otros] es la cuenta de Android, que puede ser de hace unos minutos. */
    val segunAndroid: Boolean = false,
    val gradosAntes: Int? = null, val grados: Int? = null,
    val vatios: Double? = null,
    /** Cero es el normal. */
    val rendimiento: Int? = null, val nombreRendimiento: String = "",
    val hercios: List<Int> = emptyList(),
    val fondo: String = "", val formato: String = ""
) {
    /** [app]: tiene nombre propio y se puede cerrar. Lo demás es de Android. */
    data class Gasto(val nombre: String, val tanto: Double, val app: Boolean)

    enum class Causa { FONDO, DIBUJA, TRABAJA, OTRA_APP, OTRA_DIBUJA, SISTEMA, RENDIMIENTO, NADA }

    /** El proceso de Android que tiene ocupada la consola él solo. Los que componen la imagen no cuentan: trabajan para quien dibuja. */
    private val culpable: Gasto? get() = otros.firstOrNull { !it.app && it.nombre != "surfaceflinger" && "composer" !in it.nombre }?.takeIf { it.tanto >= ATASCADO && it.tanto > bisel }

    val causa: Causa get() {
        val otra = otros.firstOrNull { it.app }?.tanto ?: 0.0
        return when {
            otra >= MUCHO && otra > bisel -> Causa.OTRA_APP
            dibuja >= SEGUIDO -> if (seMueve) Causa.FONDO else Causa.DIBUJA
            bisel >= MUCHO -> Causa.TRABAJA
            culpable != null -> Causa.SISTEMA
            (compone ?: 0.0) - dibuja >= AJENO -> Causa.OTRA_DIBUJA
            (procesador ?: 0) - bisel >= OCUPADA -> Causa.SISTEMA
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
        Causa.SISTEMA -> "Bisel está casi parado, la consola no"
        Causa.RENDIMIENTO, Causa.NADA -> "Bisel está casi parado"
    }

    private val consejo: String get() = when (causa) {
        Causa.OTRA_APP -> "Ciérrala del todo y repite la prueba."
        Causa.FONDO -> "Con el fondo liso y sin consolas en 3D gasta mucho menos."
        Causa.DIBUJA, Causa.TRABAJA -> "No debería pasar: hazle una foto a esto y con eso se arregla."
        Causa.OTRA_DIBUJA -> "Cierra las apps recientes y repite la prueba."
        Causa.SISTEMA -> culpable?.let { "Lo que más trabaja es ${it.nombre}, que no es de Bisel. Reinicia la consola y repite la prueba." }
            ?: "Algo de fuera de Bisel ocupa el procesador, y eso calienta. Pulsa Ver más."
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
        otros.filter { it.tanto >= POCO }.take(3).takeIf { it.isNotEmpty() }?.joinToString(", ") { "${it.nombre} ${n(it.tanto)} %" }?.let { "Los demás que más gastan: $it." }
            ?: procesador?.let { "No se ha podido ver qué más trabaja." },
        grados?.let { g -> "Procesador a $g grados, y ${gradosAntes ?: g} al empezar." },
        vatios?.let { "Consumo de la batería: ${n(it)} W." },
        listOfNotNull(
            nombreRendimiento.ifEmpty { null }?.let { "Modo de rendimiento: $it." },
            hercios.takeIf { it.isNotEmpty() }?.joinToString(" / ") { "$it Hz" }?.let { "Pantallas a $it." }
        ).joinToString(" ").ifEmpty { null },
        "Fondo: $fondo. Formato: $formato.".takeIf { fondo.isNotEmpty() }
    ).joinToString("\n")

    /** Quién trabaja, uno por renglón, y lo que queda sin saber de quién es. Nulo si no hay nada que enseñar. */
    val detalle: String? get() = procesador?.let { todo ->
        val vistos = otros.take(8)
        val falta = todo - bisel - otros.sumOf { it.tanto }
        (listOfNotNull("Es la cuenta de Android, de los últimos minutos.".takeIf { segunAndroid && vistos.isNotEmpty() }, "Bisel: ${n(bisel)} %") + vistos.map { "${it.nombre}: ${n(it.tanto)} %" } +
            listOfNotNull("Sin identificar: ${n(falta)} %".takeIf { !segunAndroid && falta >= 1 })).joinToString("\n")
    }

    private fun n(v: Double) = "%.1f".format(Textos.local, v)

    /** Un proceso, quién lo arrancó y lo que han trabajado él y los que arrancó y ya han acabado, en centésimas de segundo. */
    data class Proceso(val nombre: String, val centesimas: Long, val padre: Int = 0, val hijos: Long = 0)

    companion object {
        /** Una app quieta no llega al 0,5 %; el 3 % de ocho núcleos es la cuarta parte de uno, todo el rato. */
        private const val MUCHO = 3.0
        private const val POCO = .3
        /** Casi medio núcleo de ocho, todo el rato y para un solo proceso. */
        private const val ATASCADO = 5.0
        /** La Thor recién encendida, fresca y sin nada raro, gasta el 10 % entre todos. */
        private const val OCUPADA = 12.0
        private const val SEGUIDO = 5.0
        /** Más alto: la Thor compone por su cuenta unas trece veces por segundo, aunque ninguna app dibuje. */
        private const val AJENO = 24.0

        /** En cuántas veces se pregunta por los procesos: el servicio de la consola no entrega respuestas largas. */
        const val TROZOS = 8

        /**
         * Lo que ha trabajado cada proceso. Con un número, los que caen en ese trozo; con «nombres» y una lista, cómo se llaman;
         * con «android», la cuenta que lleva Android por su lado, por si aquí no se dejan ver los procesos.
         */
        val guion = """
            case "${'$'}1" in
              nombres) ps -A -o PID,NAME 2>/dev/null | while read -r p n; do case ",${'$'}2," in *",${'$'}p,"*) echo "${'$'}p ${'$'}n";; esac; done;;
              android) dumpsys cpuinfo 2>/dev/null | head -n 14;;
              *) for d in /proc/[0-9]*; do
                  p=${'$'}{d#/proc/}; [ ${'$'}((p % $TROZOS)) = "${'$'}1" ] || continue
                  s=; { read -r s < ${'$'}d/stat; } 2>/dev/null; [ -n "${'$'}s" ] || continue
                  n=${'$'}{s#*\(}; n=${'$'}{n%\)*}; set -- "${'$'}1" ${'$'}{s##*\) }
                  echo "p ${'$'}p ${'$'}3 ${'$'}((${'$'}{13} + ${'$'}{14})) ${'$'}((${'$'}{15} + ${'$'}{16})) ${'$'}n"
                done;;
            esac
        """.trimIndent()

        fun procesos(salida: String): Map<Int, Proceso> = salida.lines().mapNotNull { l ->
            val d = l.trim().split(' ', limit = 6).takeIf { it.size == 6 && it[0] == "p" } ?: return@mapNotNull null
            val n = d.subList(1, 5).map { it.toLongOrNull() ?: return@mapNotNull null }
            n[0].toInt() to Proceso(d[5], n[2], n[1].toInt(), n[3])
        }.toMap()

        fun nombres(salida: String): Map<Int, String> = salida.lines().mapNotNull { l -> l.trim().split(' ', limit = 2).takeIf { it.size == 2 }?.let { p -> p[0].toIntOrNull()?.let { it to p[1].trim() } } }.toMap()

        /** Lo que ha trabajado cada proceso entre dos lecturas. Lo de los que han nacido y acabado a mitad lo lleva la cuenta de quien los arrancó. */
        fun trabajo(antes: Map<Int, Proceso>, ahora: Map<Int, Proceso>): Map<Int, Long> {
            val idos = antes.filterKeys { it !in ahora }.values.groupBy { it.padre }.mapValues { (_, l) -> l.sumOf { it.centesimas + it.hijos } }
            return ahora.mapValues { (id, p) ->
                val a = antes[id]
                p.centesimas - (a?.centesimas ?: 0) + (p.hijos - (a?.hijos ?: 0) - (idos[id] ?: 0)).coerceAtLeast(0)
            }.filterValues { it > 0 }
        }

        /** Por nombres, de más a menos y sin [propio]. [total]: centésimas de todos los núcleos en ese rato. */
        fun gastos(trabajo: Map<Int, Long>, nombres: Map<Int, String>, total: Long, propio: String, comoSeLlama: (String) -> String?): List<Gasto> =
            if (total <= 0) emptyList() else trabajo.entries.map { (nombres[it.key] ?: "?").substringBefore(':') to it.value }.filter { it.first != propio }
                .groupBy({ it.first }, { it.second }).map { (n, t) -> gasto(n, t.sum() * 100.0 / total, comoSeLlama) }.sortedByDescending { it.tanto }

        private fun gasto(nombre: String, tanto: Double, comoSeLlama: (String) -> String?) = comoSeLlama(nombre).let { Gasto(it ?: nombre.substringAfterLast('/'), tanto, it != null) }

        private val renglonAndroid = Regex("""^\+?([\d.]+)% \d+/([^:]+).*""")

        /** De «dumpsys cpuinfo», que cuenta en tantos por ciento de un solo núcleo. */
        fun deAndroid(salida: String, nucleos: Int, propio: String, comoSeLlama: (String) -> String?): List<Gasto> =
            salida.lines().mapNotNull { l -> renglonAndroid.matchEntire(l.trim())?.destructured?.let { (t, n) -> t.toDoubleOrNull()?.let { n to it / nucleos } } }
                .filter { it.first != propio }.groupBy({ it.first }, { it.second }).map { (n, t) -> gasto(n, t.sum(), comoSeLlama) }.sortedByDescending { it.tanto }
    }
}
