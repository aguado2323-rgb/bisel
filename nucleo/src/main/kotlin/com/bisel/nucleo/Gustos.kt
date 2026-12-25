package com.bisel.nucleo

/** Ediciones de un juego. Cada sitio llama a cada una de una forma. */
enum class Region(val nombre: String, internal val screenscraper: String, /** Como salen entre paréntesis en los catálogos No-Intro y Redump. */ internal val marcas: List<String>) {
    ESPANA("España", "sp", listOf("spain")), EUROPA("Europa", "eu", listOf("europe")), MUNDO("Mundo", "wor", listOf("world")), USA("Estados Unidos", "us", listOf("usa")), JAPON("Japón", "jp", listOf("japan")),
    REINO_UNIDO("Reino Unido", "uk", listOf("uk", "united kingdom")), FRANCIA("Francia", "fr", listOf("france")), ALEMANIA("Alemania", "de", listOf("germany")), ITALIA("Italia", "it", listOf("italy")),
    PORTUGAL("Portugal", "pt", listOf("portugal")), BRASIL("Brasil", "br", listOf("brazil")), AUSTRALIA("Australia", "au", listOf("australia")), COREA("Corea", "kr", listOf("korea")), ASIA("Asia", "asi", listOf("asia", "china", "taiwan", "hong kong"));

    companion object {
        private val parentesis = Regex("""[(\[]([^)\]]+)[)\]]""")

        /** Las regiones que dice el nombre de un archivo: "Juego (USA, Europe).iso". */
        fun de(nombre: String): List<Region> {
            val partes = parentesis.findAll(nombre.lowercase()).flatMap { it.groupValues[1].split(',') }.map { it.trim() }.toSet()
            return entries.filter { r -> r.marcas.any { it in partes } }
        }
    }
}

enum class Idioma(val nombre: String, val codigo: String, private val frecuentes: String) {
    ESPANOL("Español", "es", "el la los las de del que y en un una por con para su es al como"), INGLES("Inglés", "en", "the of and to in is a for on with as was by it its that you from"),
    FRANCES("Francés", "fr", "le la les des du et est un une dans pour que qui sur au avec par"), ALEMAN("Alemán", "de", "der die das und ist ein eine den dem mit für von im auf zu sich"),
    ITALIANO("Italiano", "it", "il lo la gli di che e un una per con del della nel sono è"), PORTUGUES("Portugués", "pt", "o a os as de do da que e em um uma por com para é ao no na");

    companion object {
        private val listas by lazy { entries.associateWith { it.frecuentes.split(' ').toSet() } }

        /** En qué idioma está escrito un texto, por sus palabras más corrientes. Nulo si no se ve claro. */
        fun de(texto: String): Idioma? {
            val palabras = texto.lowercase().split(Regex("[^\\p{L}]+")).filter { it.isNotEmpty() }.take(80)
            if (palabras.size < 5) return null
            val puntos = listas.mapValues { (_, l) -> palabras.count { it in l } }
            return puntos.maxByOrNull { it.value }?.takeIf { it.value * 8 >= palabras.size }?.key
        }
    }
}

/** Lo que prefiere el usuario al buscar datos. Es de toda la app: lo consultan las fuentes desde cualquier hilo. */
object Gustos {
    @Volatile var regiones: List<Region> = Region.entries
    @Volatile var idioma: Idioma = Idioma.ESPANOL

    /** Cuanto más bajo, mejor. Lo que no dice de dónde es va detrás de lo elegido. */
    fun puesto(r: Region?): Int = if (r == null) regiones.size else regiones.indexOf(r).let { if (it < 0) regiones.size else it }

    fun puesto(nombre: String): Int = Region.de(nombre).minOfOrNull { puesto(it) } ?: regiones.size

    internal val screenscraper: List<String> get() = regiones.map { it.screenscraper }.let { l -> l + listOf("ss", "wor", "eu", "us", "jp").filter { it !in l } }
}
