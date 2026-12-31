package com.bisel.launcher

import android.provider.Settings
import com.bisel.launcher.descargas.Descarga
import com.bisel.launcher.descargas.Descargas
import com.bisel.launcher.sesiones.Sincronia
import com.bisel.nucleo.respuesta.Caracter
import com.bisel.nucleo.Arte
import com.bisel.nucleo.Consolas
import com.bisel.nucleo.Desplazamiento
import com.bisel.nucleo.Dibujo
import com.bisel.nucleo.Equipos
import com.bisel.nucleo.FilaInicio
import com.bisel.nucleo.Ganas
import com.bisel.nucleo.OrdenJuegos
import com.bisel.nucleo.Rato
import com.bisel.nucleo.Idioma
import com.bisel.nucleo.Origen
import com.bisel.nucleo.Romm
import com.bisel.nucleo.Steam
import com.bisel.nucleo.SteamGridDb
import com.bisel.nucleo.Consulta
import com.bisel.nucleo.Requisitos
import com.bisel.nucleo.RetroLogros
import com.bisel.nucleo.Textos
import com.bisel.samba.Samba
import java.io.File

/** Contenido de todas las listas: ajustes, menús de cada juego y asistente de configuración. */
object Paginas {
    /** Cómo se reparten las dos pantallas. Solo con dos. */
    private fun reparto(e: Estado, a: Ajustes): Renglon? = if (!e.doble) null else Renglon(
        "Reparto de las pantallas", if (a.menuEntero) "Menú arriba, arte abajo" else "Arte arriba, listas abajo",
        if (a.menuEntero) "Arriba, los formatos de una pantalla. Abajo, el arte y los datos de lo que elijas." else "Los diseños para dos pantallas.", cambiar = { e.ponerMenuEntero(!a.menuEntero) }
    )

    /** Todos los que se pueden elegir con dos pantallas, también los de una. */
    private fun formatos(e: Estado): List<Renglon> = if (!e.doble) formatoUna(e).let { puesto ->
        TODOS_UNA.map { n -> Renglon(n, if (n == puesto) "Puesto" else "", lemaUna(n), verbo = "Poner", abrir = { e.ponerFormatoUna(n) }) }
    } else e.ajustes.formatoDoble.let { puesto ->
        TODOS_DOBLE.map { f ->
            Renglon(f.nombre, if (f == puesto) "Puesto" else "", f.lema, id = f.nombre + f.menuEntero, verbo = "Poner", abrir = { e.ponerFormato(f) })
                .apply { if (TODOS_DOBLE.first { it.menuEntero == f.menuEntero } == f) grupo = if (f.menuEntero) "Menú arriba, arte abajo" else "Arte arriba, listas abajo" }
        }
    }

    private fun formatoUna(e: Estado) = e.inicioEspecial.ifEmpty { e.ajustes.tema.nombre }
    private fun lemaUna(n: String) = FORMATOS_UNA[n] ?: Tema.entries.first { it.nombre == n }.lema

    /** Lo que se ve en la pantalla de abajo con el menú entero arriba. */
    private fun abajo(e: Estado): List<Renglon> = e.ajustes.abajo.let { o ->
        fun poner(f: AbajoUna.() -> AbajoUna) = e.cambiar { copy(abajo = abajo.f().enOrden()) }
        listOfNotNull(
            Renglon("Imagen", o.imagen.nombre, o.imagen.lema, cambiar = { p -> poner { copy(imagen = imagen.gira(p, ImagenAbajo.entries)) } }),
            Renglon("Título", o.titulo.nombre, "Si no hay logo, se ve el nombre.", cambiar = { p -> poner { copy(titulo = titulo.gira(p, TituloAbajo.entries)) } }),
            Renglon("Tamaño del logo", "${o.logoTamano} %", id = "logoAbajo", repite = true, cambiar = { p -> poner { copy(logoTamano = logoTamano + p * 10) } }).takeIf { o.titulo == TituloAbajo.LOGO }
        ) + DatoFicha.entries.flatMap { d ->
            listOfNotNull(
                Renglon(d.nombre, siNo(d in o.datos), "", cambiar = { poner { copy(datos = if (d in datos) datos - d else datos + d) } }),
                Renglon("Renglones de la descripción", o.renglones.toString(), "Entera se lee siempre en Datos.", repite = true, cambiar = { p -> poner { copy(renglones = renglones + p) } }).takeIf { d == DatoFicha.DESCRIPCION && d in o.datos }
            )
        } + Renglon("Volver a los valores de serie", "", verbo = "Restablecer", abrir = { e.cambiar { copy(abajo = AbajoUna()) }; e.avisar("Valores de serie") })
    }

    private fun <T> T.gira(paso: Int, todos: List<T>): T = todos[(todos.indexOf(this) + paso).mod(todos.size)]

    private fun siNo(b: Boolean) = if (b) "Sí" else "No"
    private fun auto(n: Int) = if (n == 0) "Automático" else n.toString()
    private fun vuelta(actual: Int, paso: Int) = (actual + paso).coerceIn(0, 10)
    private val columnas = "Cuántos elementos se ven a la vez en cada fila. En Automático decide el tema."

    /** Dirección para aportar dinero a Bisel. Vacía, no aparece nada en Ajustes. */
    private const val CAFE = "https://ko-fi.com/aguado23"

    /** Sección de Ajustes a la que pertenece cada página: su lista se sigue viendo a un lado. */
    private val secciones = mapOf(
        "aspecto" to listOf("aspecto", "temas", "colores", "color", "letra", "fondos", "enpantalla", "mosca"),
        "rejillas" to listOf("rejillas", "formatos", "formato", "abajo", "categorias", "pestanas", "filasInicio", "cuadricula", "porConsola", "seccion"),
        "imagenes" to listOf("imagenes", "titulo", "datosFicha"), "movimiento" to listOf("movimiento"),
        "biblioteca" to listOf("biblioteca", "red", "ocultos"), "fuentes" to listOf("fuentes", "regiones", "paquete"), "romm" to listOf("romm", "partidas", "conocidas"), "cuentas" to listOf("cuentas"),
        "apps" to listOf("apps", "app", "listaApps", "instalar"), "equipos" to listOf("equipos", "equipo", "steam", "pcLocal", "pcRemoto", "ps5", "widgetsPs5", "widgetPs5", "cliente"), "alJugar" to listOf("alJugar", "datosJuego", "consolaAyn"),
        "pantallas" to listOf("pantallas"), "sistema" to listOf("sistema", "bisel", "arranque"), "apoyar" to listOf("apoyar")
    ).flatMap { (s, l) -> l.map { it to s } }.toMap()

    fun seccionDe(v: Vista): String? = (v as? Vista.Lista)?.let { secciones[it.id] }

    /** El renglón que enseña lo que guarda una página larga. */
    const val MAS = "mas"

    /** Páginas largas: con una pantalla, de primeras se ve lo que más se toca, y lo demás, al pedirlo. */
    private val LARGAS = setOf("aspecto", "imagenes", "formatos")

    private fun primeros(e: Estado, id: String, l: List<Renglon>): List<Renglon> = when (id) {
        "aspecto" -> listOf("Tema", "Claro u oscuro", "Color y selección", "Texto y tamaño", "Fondo de pantalla").let { p -> l.filter { it.id in p } }
        "imagenes" -> listOf("Cada juego se ve con", "Forma de las carátulas", "Carátulas grandes", "Título bajo la carátula", "Cada consola se ve con").let { p -> l.filter { it.id in p }.take(4) }
        // El puesto, siempre a la vista.
        else -> listOf("Signature", "Estantería", "Índice").let { p -> l.filter { it.valor == "Puesto" && it.id !in p } + p.mapNotNull { n -> l.firstOrNull { it.id == n } } }
    }

    /** Una página larga en dos: lo primero y lo guardado. */
    private fun partir(e: Estado, id: String): Pair<List<Renglon>, List<Renglon>> {
        val l = vestir(id, lista(e, Vista.Lista(id)))
        var g: String? = null
        val suyo = l.associateWith { r -> r.grupo?.let { g = it }; g }
        fun agrupar(x: List<Renglon>, nombre: String?) { var antes: String? = null; x.forEach { r -> val n = nombre ?: suyo[r]; r.grupo = n.takeIf { it != antes }; antes = n } }
        val antes = primeros(e, id, l)
        val luego = l - antes.toSet()
        agrupar(antes, when (id) { "imagenes" -> "Lo que más se toca"; "formatos" -> "Para empezar"; else -> null })
        agrupar(luego, if (id == "formatos") "Todos los demás" else null)
        return antes to luego
    }

    private fun larga(e: Estado, id: String): List<Renglon> {
        val (antes, luego) = partir(e, id)
        if (e.desplegada == id) return antes + luego
        val mas = if (id == "formatos") Renglon("Ver todos", "${luego.size} más", luego.map { it.titulo }.distinct().joinToString(", "), id = MAS, verbo = "Ver", abrir = { e.desplegar(id) })
            else Renglon("Más", "${luego.size} ajustes", luego.joinToString("  ·  ") { it.titulo }, id = MAS, verbo = "Ver", abrir = { e.desplegar(id) })
        mas.entra = true
        if (antes.any { it.icono != null }) mas.icono = Icono.LISTA
        return antes + mas
    }

    /** Páginas en las que se ve cómo va quedando el inicio. */
    fun conMuestra(v: Vista): Boolean = v is Vista.Lista && seccionDe(v) in listOf("aspecto", "rejillas", "imagenes", "movimiento")

    /** Una vista de Bisel en pequeño. [zonas]: lo que sale elegido en ella, o como se dejó. [solo]: con dos pantallas, basta la que lleva las listas. */
    class Muestrario(val vista: Vista, val zonas: List<String> = emptyList(), val solo: Boolean = false)

    /** Lo que enseña la muestra: la parte de Bisel que cambia el ajuste elegido o, si abre otra página, la que cambia esa. */
    fun muestrario(e: Estado, v: Vista): Muestrario {
        if (v !is Vista.Lista) return Muestrario(Vista.Inicio)
        val r = e.renglones(v).getOrNull(e.seleccion(Estado.Z_RENGLONES, v))
        val abre = (r?.abrir as? Entrar)?.a?.takeIf { it.id == "consola" || conMuestra(it) }
        return muestrario(e, abre ?: v, if (abre == null) r?.id.orEmpty() else "")
    }

    private fun muestrario(e: Estado, v: Vista.Lista, ajuste: String): Muestrario {
        val a = e.ajustes
        val menu = !e.repartida
        // La consola con más juegos de aquellas en las que juegas: es donde mejor se ven las filas y las carátulas.
        fun laMejor() = e.carpetas.filter { it.id != Estado.FAVORITOS && it.juegos.isNotEmpty() }.let { l ->
            val juega = a.historial.keys.mapNotNullTo(HashSet()) { e.porId[it]?.consola }
            (l.filter { it.id in juega }.ifEmpty { l }).maxByOrNull { it.juegos.size }
        }
        fun carpeta(id: String? = null, solo: Boolean = true) =
            Muestrario((if (id != null) e.carpetas.firstOrNull { it.id == id } else laMejor())?.let { Vista.Carpeta(it.id) } ?: Vista.Inicio, solo = solo)
        // En Cartel, Panorámico y Tipográfico el inicio son solo consolas: los juegos se ven al abrir una.
        fun juego(solo: Boolean = false) = if (e.inicioEspecial.isEmpty() && a.tema != Tema.ESCAPARATE) carpeta(solo = solo)
            else Muestrario(Vista.Inicio, listOf(Estado.Z_RECIENTES, Estado.Z_FAVORITOS, Estado.Z_JUEGOS), solo)
        fun consola(solo: Boolean = false) = Muestrario(Vista.Inicio, listOf(Estado.Z_CONSOLAS, Estado.Z_FICHAS), solo)
        return when (v.id) {
            "seccion" -> Muestrario(e.vistaDe(Pestana.valueOf(v.dato)), solo = true)
            "consola" -> carpeta(v.dato)
            "porConsola" -> carpeta()
            "categorias" -> consola(true)
            "cuadricula" -> if ("onsolas" in ajuste) consola(true) else carpeta()
            "rejillas" -> if (ajuste == "Logos en tarjetas") carpeta() else Muestrario(Vista.Inicio)
            "pestanas", "filasInicio" -> Muestrario(Vista.Inicio, solo = true)
            "formato" -> if (e.inicioEspecial == "Signature" && "onsola" in ajuste) consola(true) else juego(true)
            "enpantalla", "mosca" -> Muestrario(Vista.Inicio, solo = menu)
            "titulo" -> juego()
            "datosFicha" -> (a.historial.filterKeys { it in e.porId }.maxByOrNull { it.value.ultima }?.let { e.porId[it.key] } ?: e.carpetas.firstNotNullOfOrNull { it.juegos.firstOrNull() })?.let { Muestrario(Vista.Ficha(it.id), solo = menu) } ?: Muestrario(Vista.Inicio)
            "imagenes" -> when (ajuste) {
                "Cada consola se ve con", "Estilo del dibujo" -> consola(true)
                "En grande, de cada consola", "Tamaño de la consola", "Tamaño de su logo" -> consola()
                "Cada juego se ve con", "Forma de las carátulas" -> juego(true)
                "Título bajo la carátula", "Carátulas grandes" -> carpeta()
                else -> juego()
            }
            else -> Muestrario(Vista.Inicio)
        }
    }

    /** Título grande y texto de cada página. */
    fun rotulo(e: Estado, v: Vista): Pair<String, String> = when (v) {
        is Vista.Lista -> when (v.id) {
            "ajustes" -> "Ajustes" to "Todo lo que se puede cambiar en Bisel."
            "aspecto" -> "Aspecto" to "Los cambios se ven al momento en la muestra."
            "colores" -> "Color y selección" to "Cómo se señala lo que tienes elegido."
            "color" -> (if (v.dato == "acento") "Color de acento" else "Color de la selección") to "Tono, saturación y brillo. Si apenas se distinguiera del fondo, Bisel lo ajusta."
            "formatos" -> "Formato" to if (e.doble) "Cómo se reparten las dos pantallas. Con el menú arriba tienes los formatos de una pantalla, y abajo eliges qué se ve." else "Cómo se reparte la pantalla."
            "formato" -> e.inicioEspecial.ifEmpty { "Formato" } to "Solo cambia este formato. Lo que comparten todos está en Carátulas y logos."
            "abajo" -> "Pantalla de abajo" to "Lo que se ve de cada juego y de cada consola. Los cambios se ven en ella al momento."
            "temas" -> "Temas" to "Fondo, colores, letra y formas de una vez. El formato no cambia, y lo que no te guste se retoca después."
            "letra" -> "Texto y tamaño" to "Lo que mide todo y el tipo de letra."
            "movimiento" -> "Movimiento y sonido" to "La muestra repite la transición elegida."
            "jugando" -> ((e.sesion?.juego ?: e.quedado)?.titulo ?: "Jugando") to ""
            "alJugar" -> "Al jugar" to if (e.doble) "Datos sobre el juego y panel en la otra pantalla." else "Datos sobre el juego."
            "datosJuego" -> "Datos" to "Los que no conozca tu consola no se enseñan."
            "consolaAyn" -> "Controles de la consola" to "Los mismos que en el asistente de AYN. En pruebas."
            "fondos" -> "Fondo de pantalla" to if (e.doble) "Fijo o animado, y distinto en cada pantalla si quieres." else "Fijo o animado."
            "imagenes" -> "Carátulas y logos" to "Qué se enseña de cada juego y de cada consola."
            "titulo" -> "Logo y título" to "Dónde va y cómo se ve sobre el arte del juego."
            "enpantalla" -> "Reloj, batería y ayuda" to "Lo que se ve siempre, además de tus juegos."
            "explorar" -> (e.exploracion?.titulo ?: "Elegir") to (e.exploracion?.explicacion ?: "")
            "laapp" -> (e.app(v.dato)?.nombre ?: "App") to e.sistema.version(v.dato)
            "rejillas" -> "Inicio y formato" to "Cómo se reparte la pantalla y qué aparece en ella."
            "cuadricula" -> "Filas y columnas" to "Cuántos se ven a la vez y cómo se recorren."
            "porConsola" -> "Cada consola por su cuenta" to "Lo que cambies en una solo vale para ella."
            "consola" -> (e.todas.firstOrNull { it.id == v.dato }?.nombre ?: Consolas.porId(v.dato)?.nombre ?: "Consola") to "Lo que cambies aquí solo vale para ella."
            "filasInicio" -> "Filas del inicio" to "Las que no tengan juegos no se ven."
            "categorias" -> "Consolas que se ven" to "Elige qué se ve en el inicio y en qué orden."
            "seccion" -> Pestana.valueOf(v.dato).nombre to "Cómo se reparten sus juegos, sus aparatos y sus apps."
            "pestanas" -> "Secciones" to "Lo que aparece arriba, entre L1 y R1."
            "biblioteca" -> "Biblioteca" to "Cada subcarpeta con nombre de consola se convierte en una categoría."
            "red" -> "Carpeta de red" to "/" + v.dato
            "ocultos" -> "Ocultos" to "Elige uno para que vuelva a verse."
            "fuentes" -> "Imágenes y datos" to "Se pregunta a los sitios en este orden hasta tenerlo todo. Izquierda y derecha los mueven."
            "romm" -> "RomM" to "Tu servidor: catálogo, descargas, carátulas y partidas."
            "aprobar" -> "Apruébalo en el móvil" to "Apunta con la cámara, entra en RomM si te lo pide y pulsa aprobar. Bisel se conecta solo."
            "guiaIgdb" -> "Conectar IGDB" to "Una sola vez, en tres pasos. Los dos primeros se hacen mejor en el móvil: apunta al código con la cámara."
            "cuentas" -> "Cuentas" to "Las claves se guardan cifradas en esta consola."
            "apps" -> "Emuladores y apps" to "Se descargan de donde los publica cada proyecto."
            "app" -> (e.actualizador.apps.firstOrNull { it.paquete == v.dato }?.nombre ?: "App") to (e.actualizador.apps.firstOrNull { it.paquete == v.dato }?.version?.let { "Instalada: $it" } ?: "Sin instalar")
            "conocidas" -> "Partidas conocidas" to "Qué partida corresponde a cada juego."
            "partidas" -> "Partidas guardadas" to "Bisel guarda en RomM lo que cambia mientras juegas y hace una copia antes de sustituir nada."
            "equipos" -> "PC, streaming y PS5" to "Tres formas de jugar: en la consola, desde tu PC o desde tu PS5."
            "widgetsPs5" -> "Añadir un juego de PS5" to "Elige la clase de widget. PXPlay te deja luego escoger la consola o el juego."
            "widgetPs5" -> (e.porId[v.dato]?.titulo ?: "Widget de PXPlay") to "Bisel pulsa en el widget de PXPlay por ti."
            "cliente" -> "Traer los juegos de ${e.cliente?.let(e::nombre) ?: "Nightjar"}" to "Elige una forma. Se pueden mezclar: los repetidos no se duplican."
            "pcLocal" -> "Juegos de PC en la consola" to "Los ejecuta GameNative, DroidDeck o GameHub. Bisel los enseña con los demás y los abre directamente."
            "pcRemoto" -> "Streaming desde tu PC" to "El juego corre en tu PC, con Sunshine o Apollo, y la consola lo enseña."
            "ps5" -> "PS5" to "La PS5 tiene que tener activado el uso a distancia."
            "regiones" -> "Regiones preferidas" to "Con varias ediciones, se usan la carátula, el nombre y la fecha de la primera que exista. Izquierda y derecha cambian el orden."
            "datosFicha" -> "Qué se ve de cada juego" to "Lo que elijas sale en su ficha, si se sabe. En Datos está siempre todo."
            "mosca" -> "Aviso de actividad" to "Un aviso pequeño en una esquina mientras Bisel hace algo."
            "paquete" -> "Cargar un paquete" to "Imágenes hechas por la comunidad para Cocoon, iiSU y otros."
            "modelo" -> "Modelo 3D" to (Consolas.porId(v.dato)?.nombre ?: "")
            "modelos" -> "Elige un modelo" to "Los más valorados, primero."
            "bisel" -> "Actualizar Bisel" to "Tus ajustes, favoritos y partidas se conservan."
            "instalar" -> "Instalar emuladores y apps" to "Marca las que quieras. Bisel las baja de donde las publica cada proyecto y las instala una detrás de otra."
            "listaApps" -> "Lista de apps en JSON" to "Las apps que quieres que Bisel instale y tenga al día."
            "actividad" -> "Actividad" to "Lo que Bisel está haciendo ahora. Sigue mientras juegas."
            "equipo" -> (e.ajustes.equipos.getOrNull(v.dato.toIntOrNull() ?: -1)?.nombre ?: "Equipo") to ""
            "steam" -> "¿Cuál es?" to "El mismo que tienes instalado en GameNative, DroidDeck o GameHub."
            "pantallas" -> "Pantallas y controles" to ""
            "arranque" -> "Al encender" to "Qué pasa cuando arranca la consola."
            "sistema" -> "Sistema" to ""
            "apoyar" -> "Apoyar Bisel" to "Bisel es gratis y lo seguirá siendo. No cambia nada si no aportas."
            "falta" -> (e.porId[v.dato]?.titulo ?: "Juego") to "Qué puede faltar"
            "juego" -> (e.porId[v.dato]?.titulo ?: "Juego") to "Más opciones"
            "partida" -> (e.porId[v.dato]?.titulo ?: "Juego") to "Partida guardada"
            "guias", "quitarguia" -> (e.porId[v.dato]?.titulo ?: "Juego") to "Manual y guías"
            "ponme" -> "Nada que proponer" to "Ningún juego encaja con lo que pides. Prueba a cambiarlo."
            "descargas" -> "Descargas" to "Siguen mientras juegas."
            "descarga" -> e.descargas.de(v.dato).let { d -> (d?.titulo ?: "Descarga") to (if (d?.procede.isNullOrEmpty()) "" else "Viene de ${d?.procede}. ") + "Sigue aunque salgas de aquí." }
            "avisos" -> "Avisos" to "Lo último que ha dicho Bisel."
            "copias" -> "Copias" to "Al recuperar una, la partida actual también se guarda aquí."
            "perfil" -> "Rendimiento" to "Se aplica al abrir el juego y al salir vuelve a como estaba."
            else -> "" to ""
        }
        is Vista.Asistente -> pasos(e).getOrNull(v.paso)?.let { it.titulo to it.texto } ?: ("Bisel" to "")
        else -> "" to ""
    }

    fun renglones(e: Estado, v: Vista): List<Renglon> = when (v) {
        is Vista.Lista -> if (v.id in LARGAS && !e.doble) larga(e, v.id) else vestir(v.id, lista(e, v))
        is Vista.Asistente -> vestir("asistente", asistente(e, v.paso))
        else -> emptyList()
    }

    /** Abre otra página. Es una clase para que se note en el renglón que lleva a otro sitio. */
    class Entrar(private val e: Estado, val a: Vista.Lista) : () -> Unit { override fun invoke() = e.ir(a) }

    /** Donde se busca un ajuste. No están las listas de cosas tuyas, como carpetas u ocultos. */
    private val buscables = listOf("ajustes", "aspecto", "colores", "letra", "movimiento", "fondos", "enpantalla", "rejillas", "cuadricula", "imagenes", "titulo", "biblioteca", "fuentes", "cuentas", "partidas", "alJugar", "pantallas", "sistema", "arranque")

    /** Los ajustes que se llaman así. Cada uno abre su página, con él elegido, o la página a la que lleva. */
    fun buscar(e: Estado, casa: (String) -> Boolean): List<Estado.Hallado> = buscables.flatMap { p ->
        val v = Vista.Lista(p)
        // También lo que esa página guarda.
        (if (p in LARGAS && !e.doble) partir(e, p).let { (a, b) -> a + b } else renglones(e, v)).mapNotNull { r ->
            // Los que se ordenan son cosas de una lista, no ajustes.
            if (r.mueve || !casa(r.titulo)) null
            else Estado.Hallado("Ajustes", p + ":" + r.id, r.titulo, rotulo(e, v).first, "Abrir", icono = r.icono ?: dibujos[r.titulo] ?: Icono.AJUSTES) { (r.abrir as? Entrar)?.invoke() ?: irA(e, p, r.id) }
        }
    }.distinctBy { it.titulo }

    /** A una página, con ese ajuste elegido aunque esté entre lo que guarda. */
    private fun irA(e: Estado, p: String, id: String) {
        if (p in LARGAS && !e.doble && partir(e, p).second.any { it.id == id }) e.desplegar(p, false)
        val v = Vista.Lista(p)
        e.ir(v, renglones(e, v).indexOfFirst { it.id == id }.coerceAtLeast(0))
    }

    /** Páginas en las que solo se ve entero el grupo en el que se está. */
    fun enGrupos(v: Vista): Boolean = v is Vista.Lista && v.id == "juego"

    /** Un grupo de una lista: cómo se llama, qué renglones ocupa y qué hay en él. */
    class Grupo(val nombre: String, val de: Int, val hasta: Int, val resumen: String)

    fun gruposDe(l: List<Renglon>): List<Grupo> = l.indices.filter { it == 0 || l[it].grupo != null }.let { s ->
        s.mapIndexed { k, de ->
            val hasta = s.getOrElse(k + 1) { l.size }
            Grupo(l[de].grupo.orEmpty(), de, hasta, l.subList(de, hasta).mapIndexed { i, r -> if (i == 0) r.titulo else r.titulo.replaceFirstChar { it.lowercase() } }.joinToString(", "))
        }
    }

    fun iconoDeGrupo(nombre: String): Icono = when (nombre) { "Jugar" -> Icono.MANDO; "Cómo se ve" -> Icono.IMAGEN; "Archivo" -> Icono.ARCHIVO; "En pausa" -> Icono.PAUSA; else -> Icono.JUGAR }

    private fun ir(e: Estado, id: String, dato: String = ""): () -> Unit = Entrar(e, Vista.Lista(id, dato))

    /** Con qué renglón empieza cada grupo de una página, y cómo se llama. */
    private val grupos: Map<String, Map<String, String>> = mapOf(
        "ajustes" to mapOf("Aspecto" to "Cómo se ve", "Biblioteca" to "Tus juegos", "Emuladores y apps" to "Jugar", "Pantallas y controles" to "La consola"),
        "aspecto" to mapOf("Tema" to "Estilo", "Guardar este estilo" to "Tus estilos"),
        "colores" to mapOf("Esquinas" to "Formas", "Tono del fondo" to "Colores", "Color de la selección" to "Lo que tienes elegido"),
        "letra" to mapOf("Tamaño de la interfaz" to "Tamaño", "Tipo de letra" to "Estilo del texto"),
        "movimiento" to mapOf("Perfil" to "De una vez", "Transición" to "Movimiento", "Sonidos" to "Sonido", "Vibración" to "Vibración", "Probar" to "Cómo queda"),
        "imagenes" to mapOf("Cada juego se ve con" to "Juegos", "Cada consola se ve con" to "Consolas", "Logo y título" to "Nombre y datos"),
        "abajo" to mapOf("Imagen" to "Qué se ve", "Descripción" to "Datos", "Volver a los valores de serie" to "Empezar de nuevo"),
        "titulo" to mapOf("Logo en lugar del título" to "Qué se ve", "Dónde" to "Cómo"),
        "enpantalla" to mapOf("Ayuda de botones" to "Siempre a la vista"),
        "mosca" to mapOf("Enseñar el aviso de actividad" to "Aviso", "Imágenes y datos" to "De qué avisa"),
        "paquete" to mapOf("Elegir un archivo" to "Reconocer solo", "Todo son fondos" to "Decir qué contiene", "Quitar los sonidos del tema" to "Sonidos"),
        "fondos" to mapOf("Fondo distinto en cada pantalla" to "Dos pantallas", "Fondo" to "Fondo", "Fondo de la pequeña" to "Pantalla pequeña"),
        "rejillas" to mapOf("Formato" to "Formato", "Consolas que se ven" to "Qué aparece", "Filas y columnas" to "Tamaño y orden", "PC" to "PC, Streaming y PS5"),
        "biblioteca" to mapOf("Volver a buscar juegos" to "Carpetas", "Orden" to "Juegos"),
        "fuentes" to mapOf("Buscar lo que falta" to "Conseguir imágenes", "Parar la búsqueda" to "Conseguir imágenes", "Buscar al añadir juegos" to "Automático", "Regiones preferidas" to "Qué prefieres"),
        "romm" to mapOf("Aprobar en el móvil" to "Conectar", "Actualizar catálogo" to "Catálogo", "Partidas guardadas" to "Partidas", "Desconectar" to "Cuenta"),
        "cuentas" to mapOf("RetroAchievements" to "Logros", "SteamGridDB" to "Imágenes y datos"),
        "apps" to mapOf("Instalar emuladores y apps" to "Instalar", "Buscar versiones nuevas" to "Versiones nuevas", "Lista de apps en JSON" to "Tu lista"),
        "listaApps" to mapOf("Desde un archivo" to "Cargar", "Guardar la mía" to "Compartir"),
        "partidas" to mapOf("Subir al terminar de jugar" to "Automático", "Partidas conocidas" to "Ver"),
        "equipos" to mapOf("Juegos de PC en la consola" to "Tres formas de jugar", "Foto en grande" to "Cómo se ven", "Cómo funciona" to "Ayuda"),
        "pantallas" to mapOf("Pantallas" to "Dos pantallas", "Botones A y B" to "Mando"),
        "alJugar" to mapOf("Datos sobre el juego" to "Encima del juego", "Panel en la otra pantalla" to "La otra pantalla", "Botón AYN" to "Consola AYN"),
        "datosJuego" to mapOf("Conjunto" to "De una vez", "Imágenes por segundo" to "Fluidez", "Uso del procesador" to "Procesador y gráfica", "Batería" to "Batería"),
        "arranque" to mapOf("Usar Bisel como inicio" to "Inicio", "Vídeo de bienvenida" to "Bienvenida", "Repetir la configuración inicial" to "Empezar de nuevo"),
        "sistema" to mapOf("Idioma" to "Bisel", "Ajustes de Android" to "Consola", "Guardar copia de los ajustes" to "Copia de seguridad", "Último cierre" to "Si algo falla"),
        "consola" to mapOf("Imágenes" to "Cómo se ve", "Emulador" to "Jugar", "Columnas" to "Cuadrícula", "Lugar en el inicio" to "Inicio"),
        "laapp" to mapOf("Imágenes" to "En Bisel", "Información de la app" to "En Android"),
        "modelo" to mapOf("Buscar en Sketchfab" to "Poner un modelo", "Autor" to "El de ahora"),
        "partida" to mapOf("Traer de RomM" to "RomM", "Copias en la consola" to "En la consola"),
        "rapido" to mapOf("Volumen" to "Ahora", "Actividad" to "Bisel", "Ajustes de Android" to "Consola"),
        "jugando" to mapOf("Captura de las dos pantallas" to "Juego")
    )

    /** El dibujo de cada renglón. Solo en las páginas de [conDibujo]: en las demás no ayudaría a encontrar nada. */
    private val dibujos = mapOf(
        "Aspecto" to Icono.PALETA, "Inicio y formato" to Icono.COLUMNAS, "Carátulas y logos" to Icono.IMAGEN, "Biblioteca" to Icono.CARPETA, "Imágenes y datos" to Icono.LUPA, "RomM" to Icono.SERVIDOR, "Cuentas" to Icono.PERSONA, "Emuladores y apps" to Icono.DESCARGA, "Idioma" to Icono.LIBRO, "Último cierre" to Icono.INFO, "Comprobar el consumo" to Icono.MEDIDOR,
        "PC, streaming y PS5" to Icono.MONITOR, "Intercambiar pantallas" to Icono.CAMBIO, "Pantallas y controles" to Icono.MANDO, "Al jugar" to Icono.MEDIDOR, "Al encender" to Icono.ENCENDER, "Sistema" to Icono.CHIP, "Apoyar Bisel" to Icono.CAFE, "Invitar a un café" to Icono.CAFE,
        "Tema" to Icono.PALETA, "Claro u oscuro" to Icono.SOL, "Color y selección" to Icono.GOTA, "Texto y tamaño" to Icono.LETRA, "Movimiento y sonido" to Icono.MOVER, "Fondo de pantalla" to Icono.MURO, "Imágenes" to Icono.IMAGEN, "Reloj, batería y ayuda" to Icono.OJO, "Guardar este estilo" to Icono.GUARDAR, "Cargar un estilo" to Icono.CARGAR, "Volver al aspecto original" to Icono.VOLVER,
        "Jugar con" to Icono.MANDO, "Empezar de nuevo" to Icono.REFRESCAR, "Ver su ficha" to Icono.INFO, "Favorito" to Icono.ESTRELLA, "Buscar sus datos" to Icono.LUPA, "Usar de fondo de pantalla" to Icono.MURO, "Cambiar título" to Icono.LAPIZ, "Emulador para toda la consola" to Icono.CHIP, "Rendimiento" to Icono.RAYO, "Partida" to Icono.GUARDAR, "Manual y guías" to Icono.LIBRO, "Nota" to Icono.NOTA,
        "Ocultar" to Icono.OCULTAR, "Archivo" to Icono.ARCHIVO, "No es un juego" to Icono.REJILLA, "Información de la app" to Icono.INFO, "Desinstalar" to Icono.BASURA, "Modelo 3D" to Icono.CUBO, "Emulador" to Icono.MANDO, "Columnas" to Icono.COLUMNAS, "Filas" to Icono.FILAS, "Filas y columnas como las demás" to Icono.VOLVER, "Lugar en el inicio" to Icono.LISTA, "En el inicio" to Icono.OJO,
        "Abrir" to Icono.ABRIR, "Es un juego" to Icono.MANDO, "Ocultar en Apps" to Icono.OCULTAR, "Volumen" to Icono.VOLUMEN, "Actividad" to Icono.ACTIVIDAD, "Avisos" to Icono.CAMPANA, "Ajustes de Android" to Icono.ANDROID, "Suspender" to Icono.LUNA, "Ventilador" to Icono.VIENTO, "Listas en la pantalla de" to Icono.CAMBIO,
        "Juegos de PC en la consola" to Icono.MANDO, "Streaming desde tu PC" to Icono.MONITOR, "PS5" to Icono.ESTELA, "Cómo funciona" to Icono.INFO, "Foto en grande" to Icono.IMAGEN, "Foto de PC y Streaming" to Icono.LAPIZ, "Foto de PS5" to Icono.LAPIZ, "Actualizar Bisel" to Icono.DESCARGA, "Guardar copia de los ajustes" to Icono.GUARDAR, "Recuperar copia de los ajustes" to Icono.CARGAR
    )
    private val conDibujo = setOf("ajustes", "aspecto", "juego", "consola", "laapp", "rapido", "equipos", "sistema", "apoyar")

    /** Renglones que llevan a otra pantalla sin ser una página de opciones. */
    private val entran = setOf("Imágenes", "Ver su ficha", "Manual y guías", "Juegos de Android", "Cambiar título", "Nota", "Copiar de una carpeta de red", "Archivo de arriba", "Archivo de abajo", "Archivo", "Elegir un archivo", "Cargar un paquete", "Escribir su código", "Desde un archivo", "Desde una dirección", "Añadir carpeta", "Añadir una guía", "Cargar un estilo")

    /** Listas de cosas entre las que se elige: ahí el color no diría nada. */
    private val sinTinta = setOf("formatos", "explorar", "modelos", "steam", "conocidas", "guias", "copias", "avisos", "descargas", "actividad", "red", "ocultos", "biblioteca", "asistente", "ponme", "regiones", "fuentes", "categorias", "jugando", "rapido", "ajustes")

    private val variasOpciones = setOf("Esperar antes de actualizar", "Sonidos", "Agrandar lo elegido", "Atenuar lo demás", "Oscurecer", "Desenfocar", "Fondo de los datos", "Vídeo de bienvenida", "Datos sobre el juego")

    private val graves = setOf("Desinstalar", "Volver al aspecto original", "Desconectar", "Olvidar la lista cargada", "Quitar", "Quitar el modelo", "Quitar una guía", "Cerrar el juego", "Cancelar descarga")

    private fun vestir(id: String, l: List<Renglon>): List<Renglon> {
        val suyos = grupos[id].orEmpty()
        val vistos = HashSet<String>()
        l.forEachIndexed { i, r ->
            r.grupo = if (r.grupo != null) r.grupo else suyos[r.titulo]?.takeIf { vistos.add(it) } ?: if (id == "apps" && i > 0 && r.abrir is Entrar && (r.abrir as Entrar).a.id == "app") "Tus apps".takeIf { vistos.add(it) } else if (id == "fuentes" && r.mueve) "De dónde salen, por orden".takeIf { vistos.add(it) } else null
            if (id in conDibujo) r.icono = r.icono ?: dibujos[r.titulo] ?: if (r.titulo.startsWith("Brillo")) Icono.BRILLO else null
            r.entra = r.titulo in entran && r.abrir != null || id == "explorar" && r.valor == "Abrir" || r.verbo == "Abrir" && r.abrir != null && id != "laapp"
            r.grave = r.titulo in graves
            r.varias = r.titulo in variasOpciones
            r.tinta = id !in sinTinta && !r.principal
        }
        return l
    }

    /** Dentro del panel de opciones el nombre del juego ya está arriba: aquí, el de la página. */
    fun nombreEnHoja(v: Vista): String? = when ((v as? Vista.Lista)?.id) { "partida" -> "Partida"; "guias" -> "Manual y guías"; "falta" -> "Qué puede faltar"; "quitarguia" -> "Quitar una guía"; "copias" -> "Copias"; "perfil" -> "Rendimiento"; "modelo" -> "Modelo 3D"; "descarga" -> "Descarga"; else -> null }

    private fun lista(e: Estado, v: Vista.Lista): List<Renglon> {
        val a = e.ajustes
        return when (v.id) {
            "ajustes" -> listOfNotNull(
                Renglon("Aspecto", a.conTema?.nombre ?: if (a.oscuro) "Oscuro" else "Claro", "Tema, colores, letra, fondo de pantalla y lo que se ve siempre.", pagina = "aspecto", verbo = "Abrir", abrir = ir(e, "aspecto")),
                Renglon("Inicio y formato", if (e.doble) a.formatoDoble.nombre else e.inicioEspecial.ifBlank { a.tema.nombre }, "Cómo se reparte la pantalla, qué consolas y secciones se ven, y cuántas filas y columnas.", pagina = "rejillas", verbo = "Abrir", abrir = ir(e, "rejillas")),
                Renglon("Carátulas y logos", a.imagenJuegos.nombre, "Qué imagen lleva cada juego y cada consola, su logo, su título y sus datos.", pagina = "imagenes", verbo = "Abrir", abrir = ir(e, "imagenes")),
                Renglon("Movimiento y sonido", perfil(a), "Transiciones, sonidos y vibración, con cuatro perfiles.", pagina = "movimiento", verbo = "Abrir", abrir = ir(e, "movimiento")),
                Renglon("Biblioteca", if (e.buscando) "Buscando" else "${e.cuantosLocales} juegos", "Carpetas de ROMs, orden y juegos ocultos.", pagina = "biblioteca", verbo = "Abrir", abrir = ir(e, "biblioteca")),
                Renglon("Imágenes y datos", e.biblioteca.actividad ?: "", "Buscar lo que falta y de dónde se baja.", pagina = "fuentes", verbo = "Abrir", abrir = ir(e, "fuentes")),
                Renglon("RomM", if (e.biblioteca.cuentas.romm != null) "${e.biblioteca.romm.size} juegos" else "Sin conectar", "Tu servidor de juegos y las partidas guardadas en él.", pagina = "romm", verbo = "Abrir", abrir = ir(e, "romm")),
                Renglon("Cuentas", "", "RetroAchievements, SteamGridDB, IGDB y ScreenScraper.", pagina = "cuentas", verbo = "Abrir", abrir = ir(e, "cuentas")),
                Renglon("Emuladores y apps", e.actualizador.novedades.let { if (it > 0) "$it por actualizar" else "" }, "Instalar y poner al día los emuladores.", pagina = "apps", verbo = "Abrir", abrir = ir(e, "apps")),
                Renglon("PC, streaming y PS5", "", "Juegos de PC, tu PC a distancia y tu PS5.", pagina = "equipos", verbo = "Abrir", abrir = ir(e, "equipos")),
                Renglon("Al jugar", a.encima.nombre.let { if (a.encima == Encima.NO) "" else it }, if (e.doble) "Imágenes por segundo, temperatura y consumo sobre el juego, panel en la otra pantalla y controles de la consola." else "Imágenes por segundo, temperatura y consumo sobre el juego, y controles de la consola.", pagina = "alJugar", verbo = "Abrir", abrir = ir(e, "alJugar")),
                Renglon("Pantallas y controles", "", if (e.segunda != null) "Reparto de pantallas y botones del mando." else "Botones del mando y escritura desde el móvil.", pagina = "pantallas", verbo = "Abrir", abrir = ir(e, "pantallas")),
                Renglon("Sistema", BuildConfig.VERSION_NAME, "Idioma, versión nueva, qué pasa al encender y copia de seguridad.", pagina = "sistema", verbo = "Abrir", abrir = ir(e, "sistema")),
                if (CAFE.isEmpty()) null else Renglon("Apoyar Bisel", "", "Si te gusta y quieres aportar algo.", pagina = "apoyar", verbo = "Abrir", abrir = ir(e, "apoyar"))
            )
            "aspecto" -> listOf(
                Renglon("Tema", a.conTema?.nombre ?: "Ninguno", "Fondos, colores y letra inspirados en videojuegos y consolas.", abrir = ir(e, "temas")),
                claridad(e),
                Renglon("Color y selección", a.acento.nombre, "Acento, color y forma de lo elegido, y esquinas.", abrir = ir(e, "colores")),
                Renglon("Texto y tamaño", "${a.interfaz} %", "Lo que mide la interfaz, y el tamaño, tipo y grosor de la letra.", abrir = ir(e, "letra")),
                Renglon("Fondo de pantalla", a.fondo.nombre, "Liso, con el arte del juego, una imagen o vídeo tuyos, animado o el de Android.", abrir = ir(e, "fondos")),
                Renglon("Reloj, batería y ayuda", "", "Reloj, wifi, Bluetooth, batería, ayuda de botones y el aviso de actividad.", abrir = ir(e, "enpantalla")),
                Renglon("Guardar este estilo", "", "Crea un archivo en la carpeta Bisel que puedes copiar a otra consola o compartir.", abrir = { guardarEstilo(e) }),
                Renglon("Cargar un estilo", "", "Elige un archivo de estilo guardado antes. Solo cambia cómo se ve Bisel.", abrir = { e.elegirArchivo("estilo") }),
                Renglon("Volver al aspecto original", "", "Deja el aspecto y la distribución como el primer día.", verbo = "Restablecer", abrir = { e.preguntar("¿Volver al aspecto original?", "El de ahora se guarda antes en Bisel, estilos, por si quieres recuperarlo.", "Volver al original") { escribirEstilo(e, "antes-del-original"); e.cambiar { conAspecto(Ajustes()) }; e.avisar("Aspecto original") } })
            )
            "formatos" -> formatos(e)
            "formato" -> formato(e)
            "abajo" -> abajo(e)
            "colores" -> colores(e)
            "color" -> color(e, v.dato)
            "letra" -> letra(e)
            "temas" -> listOf(Renglon("Sin tema", if (a.conTema == null) "Puesto" else "", "Vuelve a como lo tenías antes de poner uno.", verbo = "Quitar", abrir = { if (a.conTema != null) e.cambiar { quitarTema() } })) +
                Lamina.entries.map { l -> Renglon(l.nombre, if (a.conTema == l) "Puesto" else "", l.lema, id = l.name, verbo = "Poner", abrir = { e.cambiar { poner(l) } }) }
            "movimiento" -> movimiento(e)
            "fondos" -> fondos(e)
            "imagenes" -> imagenes(e)
            "titulo" -> listOfNotNull(
                Renglon("Logo en lugar del título", siNo(a.logos), when (e.inicioEspecial) { "" -> "Cuando el juego o la consola lo tienen."; "Signature" -> "En este formato, el de la consola elegida. El de los juegos se pone en Inicio y formato, Personalizar formato."; "Inmersivo" -> "Vale para la ficha y las demás vistas. El de este formato se pone en Inicio y formato, Personalizar formato."; else -> "Este formato enseña siempre el nombre. Vale para la ficha y las demás vistas." }, cambiar = { e.cambiar { copy(logos = !logos) } }),
                Renglon("Datos debajo", siNo(a.logoDatos), "Cuánto has jugado o cuántos juegos hay.", cambiar = { e.cambiar { copy(logoDatos = !logoDatos) } }),
                Renglon("Dónde", a.logoSitio.nombre, if (!e.repartida && a.tema != Tema.CARTEL && a.tema != Tema.PANORAMICO) "Con una sola pantalla, en este tema va siempre arriba: debajo están las listas." else if (a.tema == Tema.VITRINA || a.tema == Tema.TIPOGRAFICO) "Este tema no pone el arte detrás, así que tiene su propio sitio." else "Sobre el arte del juego o de la consola.", cambiar = { p -> e.cambiar { copy(logoSitio = logoSitio.gira(p, Sitio.entries)) } }),
                Renglon("Tamaño del logo", "${a.logoTamano} %", repite = true, cambiar = { p -> e.cambiar { copy(logoTamano = (logoTamano + p * 10).coerceIn(Ajustes.LOGO)) } }),
                Renglon("Tamaño de la carátula", "${a.caratulaTamano} %", "Al 100 % ocupa todo el alto de la pantalla.", id = "caratula", repite = true, cambiar = { p -> e.cambiar { copy(caratulaTamano = (caratulaTamano + p * 5).coerceIn(Ajustes.CARATULA)) } }).takeIf { a.tema == Tema.VITRINA },
                Renglon("Franja oscura", if (a.franja == 0) "Sin franja" else "${a.franja} %", "Lo que se oscurece el arte por la izquierda, donde va el título. Cuanto más estrecha, más imagen se ve.", id = "franja", cambiar = { p -> e.cambiar { copy(franja = (franja + p * 5).coerceIn(0, 40)) } }).takeIf { e.repartida && a.logoSitio == Sitio.TEMA && a.tema != Tema.ESCAPARATE && a.tema != Tema.CARTEL },
                Renglon("Placa detrás", siNo(a.logoPlaca), "Un recuadro liso, para que se lea sobre cualquier imagen. Sin ella se oscurece un poco el arte.", cambiar = { e.cambiar { copy(logoPlaca = !logoPlaca) } })
            )
            "enpantalla" -> listOfNotNull(
                Renglon("Ayuda de botones", siNo(a.pistas), "La línea de abajo que dice qué hace cada botón.", cambiar = { e.cambiar { copy(pistas = !pistas) } }),
                Renglon("Ayuda en las listas", siNo(a.pistasSiempre), "Con dos pantallas, también en el inicio, en las consolas y en la ficha. Sin ella, ese sitio es para las carátulas.", cambiar = { e.cambiar { copy(pistasSiempre = !pistasSiempre) } }).takeIf { a.pistas && e.repartida },
                Renglon("Reloj", siNo(a.reloj), cambiar = { e.cambiar { copy(reloj = !reloj) } }),
                Renglon("Wifi", siNo(a.wifi), "Con cuánta fuerza llega. Si te quedas sin red, se avisa aunque lo quites.", cambiar = { e.cambiar { copy(wifi = !wifi) } }),
                Renglon("Bluetooth", siNo(a.bluetooth), "Se ve cuando está encendido, y con un punto a cada lado si hay algo conectado.", cambiar = { e.cambiar { copy(bluetooth = !bluetooth) } }),
                Renglon("Notar los mandos Bluetooth", "Dar permiso", "Sin él, Bisel solo nota los auriculares y los altavoces. Android lo llama dispositivos cercanos.", verbo = "Dar permiso", abrir = { e.pedirBluetooth() }).takeIf { a.bluetooth && !e.veBluetooth },
                Renglon("Batería", siNo(a.bateria), cambiar = { e.cambiar { copy(bateria = !bateria) } }),
                Renglon("Aviso de actividad", if (a.mosca) "Sí" else "No", "El aviso pequeño que dice qué está haciendo Bisel y cuánto le falta.", abrir = ir(e, "mosca"))
            )
            "mosca" -> listOf(Renglon("Enseñar el aviso de actividad", siNo(a.mosca), "Aunque lo quites, todo sigue estando en Start, Actividad.", cambiar = { e.cambiar { copy(mosca = !mosca) } })) +
                if (!a.mosca) emptyList() else Cosa.entries.map { c -> Renglon(c.nombre, siNo(c in a.moscaCosas), c.lema, cambiar = { e.cambiar { copy(moscaCosas = if (c in moscaCosas) moscaCosas - c else moscaCosas + c) } }) }
            "jugando" -> jugando(e)
            "alJugar" -> alJugar(e)
            "datosJuego" -> listOf(
                Renglon("Conjunto", Conjunto.entries.firstOrNull { it.datos == a.encimaDatos }?.nombre ?: "A tu gusto", "Un punto de partida. Debajo se quita o se pone cada dato.", cambiar = { p -> e.cambiar { copy(encimaDatos = (Conjunto.entries.firstOrNull { it.datos == encimaDatos } ?: if (p > 0) Conjunto.entries.last() else Conjunto.entries.first()).gira(p, Conjunto.entries).datos) } }),
                Renglon("Gráfica de fotogramas", siNo(a.encimaGrafica), if (Consola.disponible) "Una línea con lo que tarda cada uno. Recta, va fluido; cada pico es un tirón." else "Android no deja saberlo en este aparato.", cambiar = { e.cambiar { copy(encimaGrafica = !encimaGrafica) } })
            ) + Dato.entries.map { d ->
                Renglon(d.nombre, siNo(d in a.encimaDatos), if (d.privado && !Consola.disponible) "Android no deja saberlo en este aparato." else listOfNotNull(d.lema.ifEmpty { null }, e.medidor.conUnidad(d)?.let { "Ahora: $it." }).joinToString(" "), cambiar = { e.cambiar { copy(encimaDatos = if (d in encimaDatos) encimaDatos - d else encimaDatos + d) } })
            }
            "consolaAyn" -> controles(e)
            "explorar" -> explorar(e, v.dato)
            "laapp" -> laApp(e, v.dato)
            "filasInicio" -> FilaInicio.entries.map { f -> Renglon(f.nombre, siNo(f in a.filasInicio), f.lema, cambiar = { e.cambiar { copy(filasInicio = if (f in filasInicio) filasInicio - f else filasInicio + f) } }) }
            "rejillas" -> listOfNotNull(
                if (e.doble) Renglon("Formato", a.formatoDoble.nombre, if (a.menuEntero) "Menú arriba, arte abajo" else "Arte arriba, listas abajo", abrir = ir(e, "formatos")) else Renglon("Formato", formatoUna(e), lemaUna(formatoUna(e)), abrir = ir(e, "formatos")),
                if (e.inicioEspecial.isNotEmpty()) Renglon("Personalizar formato", e.inicioEspecial, "Lo que se ve y lo que mide cada parte de este formato. Los demás no cambian.", abrir = ir(e, "formato")) else null,
                if (e.doble && a.menuEntero) Renglon("Pantalla de abajo", a.abajo.imagen.nombre, "La imagen, el logo o el nombre, la descripción y los datos que quieras.", abrir = ir(e, "abajo")) else null,
                if (!e.repartida && a.tema == Tema.PANORAMICO) Renglon("Logos en tarjetas", siNo(a.logosPanorama), "Superpone el logo en la esquina inferior izquierda del arte de cada juego cuando esté disponible.", cambiar = { e.cambiar { copy(logosPanorama = !logosPanorama) } }) else null,
                Renglon("Consolas que se ven", "${e.categoriasVisibles.size} de ${e.todas.size}", "Cuáles y en qué orden, en todos los formatos.", abrir = ir(e, "categorias")),
                Renglon("Secciones", "${e.pestanas.count { it != Pestana.JUGANDO }} de ${Pestana.entries.size - 1}", "Quita las pestañas que no uses.", abrir = ir(e, "pestanas")),
                Renglon("Filas del inicio", "${a.filasInicio.size + 2}", if (e.repartida) "Además de Seguir jugando y Consolas. En el tema Escaparate." else "Además de Seguir jugando y Consolas.", abrir = ir(e, "filasInicio")).takeIf { e.repartida || e.inicioEspecial == "Signature" || e.inicioEspecial.isEmpty() && a.tema == Tema.ESCAPARATE },
                cuadricula(e).size.takeIf { it > 0 }?.let { Renglon("Filas y columnas", "", "Cuántos juegos y consolas se ven a la vez, y cómo se recorren.", abrir = ir(e, "cuadricula")) },
                Renglon("Cada consola por su cuenta", (a.rejillaConsola.keys + a.vistaConsola.keys).size.let { if (it == 0) "" else if (it == 1) "1 distinta" else "$it distintas" }, "Imágenes, emulador, filas y columnas propias. También con Y sobre la consola.", abrir = ir(e, "porConsola"))
            ) + aparatos.map { p ->
                val s = a.secciones[p.name] ?: Seccion()
                Renglon(p.nombre, if (s == Seccion()) "Automático" else if (s.cuadros) "${auto(s.columnas)} × ${auto(s.filas)}" else "En una fila", "Filas, columnas, tamaño y qué se ve en esta sección.", id = "seccion" + p.name, abrir = ir(e, "seccion", p.name))
            }
            "cuadricula" -> cuadricula(e)
            "porConsola" -> e.todas.filter { Consolas.porId(it.id) != null }.map { c ->
                Renglon(c.nombre, a.rejillaConsola[c.id]?.let { "${auto(it[0])} × ${auto(it[1])}" } ?: "Como las demás", "Imágenes, emulador, filas y columnas propias.", id = c.id, abrir = ir(e, "consola", c.id))
            }.ifEmpty { listOf(Renglon("Todavía no hay consolas", "", "Aparecen al añadir juegos.")) }
            "consola" -> consola(e, v.dato)
            "seccion" -> seccion(e, Pestana.valueOf(v.dato))
            "modelo" -> buildList {
                val nombre = Consolas.porId(v.dato)?.nombre ?: ""
                add(Renglon("Buscar en Sketchfab", "", "Modelos hechos por gente, con su autor y su licencia. Hace falta una cuenta gratuita.", verbo = "Buscar", abrir = { e.buscarModelos(v.dato, nombre + " console") }))
                add(Renglon("Buscar con otras palabras", "", "En inglés salen más.", verbo = "Buscar", abrir = { e.escribir("Buscar un modelo", "Por ejemplo, $nombre slim console.", nombre) { t -> if (t.isNotEmpty()) e.buscarModelos(v.dato, t) } }))
                add(Renglon("Elegir un archivo", ".glb", "Un modelo que tengas en la consola.", abrir = { e.modeloPropio(v.dato) }))
                if (Caratulas.modelo(v.dato) != null) { add(Renglon("Autor", "", e.biblioteca.creditoModelo(v.dato))); add(Renglon("Quitar el modelo", "", "Vuelve la foto.", verbo = "Quitar", abrir = { e.quitarModelo(v.dato) })) }
            }
            "paquete" -> buildList {
                add(Renglon("Elegir un archivo", ".zip", "Temas de Cocoon, paquetes de iiSU y colecciones sueltas. Bisel mira qué es cada imagen.", verbo = "Buscar", abrir = { e.cargarPaquete(null) }))
                e.paquetesCerca.forEach { (n, f) -> add(Renglon(n, if (f.path.contains("iisulauncher")) "iiSU" else "Cocoon", "Está en esta consola. Se copia a Bisel sin tocar el original.", verbo = "Usar", abrir = { e.leerPaquete(f, null) })) }
                add(Renglon("Todo son fondos", "", "Si Bisel no acierta: lo que se ve en grande. Valen los animados en GIF o WebP.", abrir = { e.cargarPaquete(Arte.FONDO) }))
                add(Renglon("Todo son fotos de consolas", "", "La imagen de su casilla en el inicio.", abrir = { e.cargarPaquete(Arte.PORTADA) }))
                add(Renglon("Todo son iconos", "", "De consolas, y también de las apps y los juegos que se llamen igual.", abrir = { e.cargarPaquete(Arte.ICONO) }))
                add(Renglon("Todo son logos", "", "Sustituyen al nombre en grande.", abrir = { e.cargarPaquete(Arte.LOGO) }))
                if (e.sonidosDelTema.puestos) add(Renglon("Quitar los sonidos del tema", "", "Vuelven los de Bisel. Los del tema se guardan.", verbo = "Quitar", abrir = { e.quitarSonidos() }))
                else if (e.sonidosDelTema.guardados) add(Renglon("Volver a poner los sonidos del tema", "", "Los últimos que quitaste.", verbo = "Poner", abrir = { e.volverASonidosDelTema() }))
            }
            "modelos" -> e.modelos.map { m -> Renglon(m.nombre, if (m.tamano > 0) Descargas.tamano(m.tamano) else "", "${m.autor}. ${m.licencia}.", imagen = m.miniatura, id = m.id, verbo = "Poner", abrir = { if (e.bajandoModelo == null) e.ponerModelo(v.dato, m) }) }
            "categorias" -> e.todas.map { c ->
                val lema = if (c.id == Estado.FAVORITOS && a.tema == Tema.ESCAPARATE && !e.enCintas) "Los que marcas con X. Si ocultas Seguir jugando, ocupan su sitio arriba; si no, salen entre tus consolas." else "Pulsa para mostrarla u ocultarla. Izquierda la sube y derecha la baja."
                val oculta = c.id in a.ocultas
                Renglon(c.nombre, if (oculta) "Oculta" else "Visible", lema,
                    cambiar = { p -> moverCategoria(e, c.id, p) }, mueve = true, id = c.id, verbo = "Mostrar u ocultar", abrir = { e.cambiar { copy(ocultas = if (oculta) ocultas - c.id else ocultas + c.id) } })
            }.let { l ->
                // Antes de marcar el primero también se tiene que poder elegir.
                if (e.todas.isEmpty() || e.todas.any { it.id == Estado.FAVORITOS }) l else {
                    val oculta = Estado.FAVORITOS in a.ocultas
                    val f = Renglon("Favoritos", if (oculta) "Oculta" else "Visible", "Aún no hay ninguno. Pulsa X sobre un juego para marcarlo y aparecerá en el inicio.", id = Estado.FAVORITOS, verbo = "Mostrar u ocultar",
                        cambiar = { e.cambiar { copy(ocultas = if (oculta) ocultas - Estado.FAVORITOS else ocultas + Estado.FAVORITOS) } })
                    (if (e.todas.first().id == Estado.RECIENTES) 1 else 0).let { n -> l.take(n) + f + l.drop(n) }
                }
            }
            "pestanas" -> Pestana.entries.filter { it != Pestana.JUEGOS && it != Pestana.AJUSTES && it != Pestana.JUGANDO }.map { p ->
                val oculta = p in a.pestanasOcultas
                Renglon(p.nombre, if (oculta) "Oculta" else "Visible", cambiar = { e.cambiar { copy(pestanasOcultas = if (oculta) pestanasOcultas - p else pestanasOcultas + p) } })
            } + listOf(Renglon("Ver todos los nombres", siNo(a.nombresBarra), "Si no, solo se ve el de la sección en la que estás.", cambiar = { e.cambiar { copy(nombresBarra = !nombresBarra) } }))
            "biblioteca" -> listOf(
                Renglon("Volver a buscar juegos", if (e.buscando) "Buscando" else "${e.cuantosLocales} juegos", "Al volver a Bisel ya se miran las carpetas. Úsalo si falta alguno.", verbo = "Buscar", abrir = { e.avisar("Buscando juegos"); e.escanear(Estado.Motivo.PEDIDA) }),
                Renglon("Añadir carpeta", abrir = { e.elegirCarpetaDeRoms() })
            ) + a.raices.map { r -> Renglon(lugar(r), "Quitar", r, verbo = "Quitar", abrir = { quitarCarpeta(e, r) }) } + listOf(
                Renglon("Copiar de una carpeta de red", e.secretos["red.direccion"].substringAfterLast('/'), "ROMs que tengas en un PC o servidor, por Samba.", abrir = { conectarRed(e) }),
                Renglon("Orden", a.ordenJuegos.nombre, "Dentro de cada consola.", cambiar = { p -> e.cambiar { copy(ordenJuegos = ordenJuegos.gira(p, OrdenJuegos.entries)) } }),
                Renglon("Juegos de Android", e.todas.firstOrNull { it.id == Consolas.ANDROID }?.juegos?.size?.toString() ?: "0", "Los que tienes instalados. Si falta alguno, búscalo en Apps, pulsa Y y di que es un juego.", abrir = { e.abrir(Pestana.APPS) }),
                Renglon("Ocultos", (a.ocultos.size + a.appsOcultas.size).toString(), "Juegos y apps que has escondido.", abrir = ir(e, "ocultos"))
            )
            "red" -> red(e, v.dato)
            "ocultos" -> (a.appsOcultas.map { p -> Renglon(e.app(p)?.nombre ?: p, "App", abrir = { e.cambiar { copy(appsOcultas = appsOcultas - p) } }) } + a.ocultos.map { id -> Renglon(e.porId[id]?.titulo ?: id.substringAfter(':'), Consolas.porId(id.substringBefore(':'))?.corto ?: "", abrir = { e.cambiar { copy(ocultos = ocultos - id) } }) })
                .ifEmpty { listOf(Renglon("No hay ninguno", "", "Para ocultar un juego, abre su ficha y entra en Más opciones.")) }
            "fuentes" -> listOf(
                buscarFaltan(e),
                Renglon("Buscar todo otra vez", "", "Para aplicar otra región u otro idioma a lo que ya tenías. Las imágenes que hayas elegido a mano no se tocan.", verbo = "Buscar", abrir = { e.preguntar("¿Buscar todo otra vez?", "Se vuelven a pedir las imágenes y los datos de ${e.cuantosLocales} juegos. Puede tardar un buen rato; mientras, se puede jugar. Lo que elegiste a mano se queda como está.", "Buscar todo") { e.biblioteca.parar(); e.completarImagenes(Busqueda.TODO) } }),
                Renglon("Cargar un paquete", "", "Temas de Cocoon, paquetes de iiSU y colecciones con un archivo por consola. También GIF animados.", abrir = { e.buscarPaquetes(); e.ir(Vista.Lista("paquete")) }),
                Renglon("Buscar al añadir juegos", siNo(a.caratulasSolas), "Al encontrar juegos nuevos, busca sus imágenes y sus datos sin preguntar.", cambiar = { e.cambiar { copy(caratulasSolas = !caratulasSolas) } }),
                Renglon("Buscar descripciones", siNo(a.buscarTexto), "Además de las imágenes: el texto, el estudio, el género, los jugadores y la fecha.", cambiar = { e.cambiar { copy(buscarTexto = !buscarTexto) } }),
                Renglon("Regiones preferidas", a.regiones.take(3).joinToString(", ") { it.nombre }, "De qué edición se prefieren la carátula, el nombre y la fecha.", abrir = ir(e, "regiones")),
                Renglon("Idioma de las descripciones", a.idioma.nombre, "Si un juego no la tiene en este idioma, se usa la que haya en inglés.", cambiar = { p -> e.cambiar { copy(idioma = idioma.gira(p, Idioma.entries)) } })
            ) + a.fuentes.mapIndexed { i, f ->
                val lista = f == "romm" && e.biblioteca.cuentas.romm != null || f in listOf("libretro", "wikipedia", "libretrodb") || e.biblioteca.cuentas.fuente(f) != null
                Renglon("${i + 1}. ${e.biblioteca.nombre(f)}", if (f in a.fuentesApagadas) "No usar" else if (lista) "Usar" else "Falta la cuenta", fuente(f),
                    cambiar = { p -> e.cambiar { copy(fuentes = fuentes.toMutableList().apply { val n = (i + p).coerceIn(indices); add(n, removeAt(i)) }) } }, mueve = true, id = f, verbo = if (lista) "Usar o no" else "Conectar",
                    abrir = { if (!lista) e.ir(Vista.Lista(if (f == "romm") "romm" else "cuentas")) else e.cambiar { copy(fuentesApagadas = if (f in fuentesApagadas) fuentesApagadas - f else fuentesApagadas + f) } })
            }
            "regiones" -> a.regiones.mapIndexed { i, r -> Renglon("${i + 1}. ${r.nombre}", "", "La usan ScreenScraper, Libretro y Wikidata. RomM y SteamGridDB no distinguen ediciones.", cambiar = { p -> e.cambiar { copy(regiones = regiones.toMutableList().apply { val n = (i + p).coerceIn(indices); add(n, removeAt(i)) }) } }, mueve = true, id = r.name, verbo = "Poner la primera", abrir = { e.cambiar { copy(regiones = listOf(r) + (regiones - r)) } }) }
            "datosFicha" -> DatoFicha.entries.flatMap { d ->
                listOfNotNull(
                    Renglon(d.nombre, siNo(d in a.datosFicha), "", cambiar = { e.cambiar { copy(datosFicha = if (d in datosFicha) datosFicha - d else datosFicha + d) } }),
                    if (d == DatoFicha.DESCRIPCION && d in a.datosFicha) Renglon("Renglones de la descripción", a.lineasResumen.toString(), "Entera se lee siempre en Datos.", repite = true, cambiar = { p -> e.cambiar { copy(lineasResumen = (lineasResumen + p).coerceIn(1, 6)) } }) else null
                )
            }
            "actividad" -> actividad(e)
            "romm" -> romm(e)
            "aprobar" -> aprobar(e)
            "guiaIgdb" -> guiaIgdb(e)
            "cuentas" -> cuentas(e)
            "apps" -> buildList {
                val n = e.actualizador.novedades
                if (n > 0) add(Renglon(if (n == 1) "Actualizar 1 app" else "Actualizar las $n", e.actualizador.enCola.size.let { if (it > 0) "$it en cola" else "" }, "Se instalan de una en una. Puedes seguir usando la consola.", principal = true, verbo = "Actualizar", abrir = { e.actualizarTodas() }))
                add(Renglon("Instalar emuladores y apps", "", "Elige varias de una lista y Bisel las instala una detrás de otra.", abrir = ir(e, "instalar")))
                add(Renglon("Buscar versiones nuevas", if (e.actualizador.buscando) "Buscando" else "", "Pregunta a cada proyecto por su última versión.", abrir = {
                    e.buscarNovedades { respondidas, preguntadas ->
                        val hay = e.actualizador.novedades
                        e.avisar(if (preguntadas > 0 && respondidas == 0) "Ningún proyecto ha respondido. Revisa la conexión." else (if (hay == 0) "Todo está al día" else "$hay por actualizar") + if (respondidas < preguntadas) ". ${preguntadas - respondidas} sin datos" else "")
                    }
                }))
                add(Renglon("Avisar de versiones nuevas", siNo(a.avisarNovedades), "De Bisel y de las demás apps. Se mira dos veces al día y se dice con el aviso de actividad.", cambiar = { e.cambiar { copy(avisarNovedades = !avisarNovedades) } }))
                add(Renglon("Esperar antes de actualizar", if (a.espera == 0) "No" else "${a.espera} días", "Ignora lo publicado hace menos de esos días, por si sale con fallos.", cambiar = { p -> e.cambiar { copy(espera = espera.gira(p, listOf(0, 3, 7, 14))) } }))
                add(Renglon("Lista de apps en JSON", if (a.importadas.isEmpty()) "" else "${a.importadas.size} apps", "Carga desde un archivo o una dirección las apps que quieras seguir, o guarda las tuyas.", abrir = ir(e, "listaApps")))
            } + e.actualizador.apps.filter { it.version != null || e.actualizador.enMarcha(it.paquete) }.map { g ->
                val estado = when {
                    e.actualizador.progreso?.first == g.paquete -> e.actualizador.progreso!!.second.let { if (it >= 100) "Instalando" else "$it %" }
                    e.actualizador.enCola.any { it.first == g.paquete } -> "En cola"
                    g.version == null -> "Sin instalar"
                    g.nueva -> "Hay ${g.ultima?.etiqueta?.take(18)}"
                    g.paquete in a.fijadas -> "Fijada"
                    g.fallo != null -> "Sin datos"
                    g.ultima != null -> "Al día"
                    else -> g.version.take(18)
                }
                Renglon(g.nombre, estado, g.fallo ?: listOfNotNull(g.version?.let { "Instalada: $it" }, g.ultima?.let { "Publicada: ${it.etiqueta}" }, g.consolas.mapNotNull { Consolas.porId(it)?.corto }.take(4).joinToString(", ").ifEmpty { null }).joinToString("\n"), parte = e.actualizador.progreso?.takeIf { it.first == g.paquete }?.let { it.second / 100f }, abrir = ir(e, "app", g.paquete))
            } + a.importadas.filter { it.value.tipo == Origen.Tipo.OBTAINIUM }.map { (_, o) ->
                Renglon(o.nombre, "No se puede seguir", "Viene de ${o.url.substringAfter("//").substringBefore('/')}, que no deja bajar apps desde fuera. Busca si el proyecto publica en GitHub o en F-Droid.")
            }
            "listaApps" -> buildList {
                add(Renglon("Desde un archivo", "", "Un .json que tengas en la consola: en Descargas, en la tarjeta o donde lo hayas copiado.", abrir = { e.elegirArchivo("apps") }))
                add(Renglon("Desde una dirección", a.listaUrl.substringAfter("//").take(26), "Un JSON en GitHub, en un gist o en tu servidor. Si añades apps a la lista, Bisel se entera solo.", abrir = { e.importarDeUrl() }))
                add(Renglon("Guardar la mía", "", "Crea Bisel/apps.json con todo lo que sigue Bisel, para llevarlo a otra consola.", abrir = { e.exportarApps() }))
                add(Renglon("Qué tiene que llevar", "", "", verbo = "Leer", abrir = { e.preguntar(Dialogo("El archivo JSON", "Una lista \"apps\" y, de cada una, \"id\" (el paquete), \"name\" y \"url\" (GitHub, GitLab, Codeberg, F-Droid, IzzyOnDroid, una web o un .apk directo). Es el mismo formato que exporta Obtainium, así que ese archivo también vale tal cual, con sus filtros.", listOf("Entendido" to {}))) }))
                if (a.importadas.isNotEmpty()) add(Renglon("Olvidar la lista cargada", "${a.importadas.size}", "No desinstala nada. Bisel vuelve a seguir solo las que ya conoce.", verbo = "Olvidar", abrir = { e.preguntar("¿Olvidar la lista cargada?", "No se desinstala nada: esas apps dejan de aparecer aquí.", "Olvidar") { e.cambiar { copy(importadas = emptyMap(), listaUrl = "") }; e.actualizarSistema() } }))
            }
            "app" -> app(e, v.dato)
            "instalar" -> paraInstalar(e)
            "partidas" -> buildList {
                add(Renglon("Subir al terminar de jugar", siNo(a.partidasSolas), "Si en RomM hay una más nueva, no la sustituye: te pregunta en la ficha del juego.", cambiar = { e.cambiar { copy(partidasSolas = !partidasSolas) } }))
                add(Renglon("Compartir favoritos y tiempos", siNo(a.compartir), "Lleva favoritos, tiempo jugado y títulos a tus otras consolas con Bisel. Necesita un RomM reciente.", cambiar = { e.cambiar { copy(compartir = !compartir) }; if (e.ajustes.compartir) e.compartirPronto(true) }))
                if (Consola.disponible) add(Renglon("Leer carpetas protegidas", siNo(a.protegidas), "En pruebas. Usa el servicio de AYN para llegar a las partidas que Eden, Peanuts o ARMSX3 guardan en Android/data.", cambiar = { e.cambiar { copy(protegidas = !protegidas) } }))
                add(Renglon("Partidas conocidas", a.partidas.size.toString(), "Juegos cuya partida ya sabe localizar Bisel.", abrir = ir(e, "conocidas")))
            }
            "conocidas" -> a.partidas.entries.sortedBy { e.porId[it.key]?.titulo ?: it.key }.map { (id, p) ->
                Renglon(e.porId[id]?.titulo ?: id.substringAfter(':'), if (p.conflicto) "Por elegir" else p.codigo.take(18), "${e.catalogo.firstOrNull { it.id == p.emulador }?.nombre ?: p.emulador}: ${p.codigo}. Pulsa para olvidarla si no es la suya; no se borra nada y se vuelve a reconocer al jugar.",
                    verbo = "Olvidar", abrir = { e.preguntar("¿Olvidar esta partida?", "No se borra: solo deja de estar unida a este juego. Se vuelve a reconocer al jugar.", "Olvidar") { e.cambiar { copy(partidas = partidas - id) }; e.avisar("Olvidada") } })
            }.ifEmpty { listOf(Renglon("Todavía no hay ninguna", "", "Aparecen al volver de un juego en el que has guardado.")) }
            "equipos" -> listOf(
                Renglon("Juegos de PC en la consola", if (e.juegosPc.isEmpty()) "" else "${e.juegosPc.size} juegos", "Corren en la propia consola, con GameNative, DroidDeck o GameHub. Aquí los añades a Bisel.", verbo = "Abrir", abrir = ir(e, "pcLocal")),
                Renglon("Streaming desde tu PC", a.equipos.filter { !it.ps5 }.joinToString(", ") { it.nombre }, "Corren en tu PC y la consola los enseña, con Moonlight o Nightjar.", verbo = "Abrir", abrir = ir(e, "pcRemoto")),
                Renglon("PS5", a.equipos.filter { it.ps5 }.joinToString(", ") { it.nombre }, "Uso a distancia, con PXPlay o la app de PlayStation.", verbo = "Abrir", abrir = ir(e, "ps5"))
            ) + fotoGrande(e) + listOf(
                Renglon("Cómo funciona", "", "Qué hace Bisel y qué hace cada app.", verbo = "Leer", abrir = { comoFunciona(e) })
            )
            "pcLocal" -> pcLocal(e)
            "pcRemoto" -> pcRemoto(e)
            "ps5" -> buildList {
                add(Renglon("Buscar mi PS5", if (e.buscandoRed) "Buscando" else "", "Tiene que estar encendida o en reposo, en la misma red.", principal = true, verbo = "Buscar", abrir = { e.buscarPs5() }))
                a.equipos.withIndex().filter { it.value.ps5 }.forEach { (i, q) -> add(Renglon(q.nombre, e.vivos[q.direccion]?.let { x -> x.juego ?: x.estado.nombre } ?: q.direccion, "Ver cómo está y abrirla.", id = "ps$i", abrir = ir(e, "equipo", i.toString()))) }
                addAll(deApps(e, Estado.PXPLAY, "com.playstation.remoteplay"))
                add(Renglon("Añadir un juego", if (a.juegosPs5.isEmpty()) "" else "${a.juegosPs5.size}", "PXPlay ofrece un widget por consola y por juego. Bisel los convierte en juegos con su carátula. Hace falta PXPlay 9 para los juegos.", abrir = ir(e, "widgetsPs5")))
                add(Renglon("Escribir su dirección", "", "Si no aparece al buscarla.", abrir = { nuevoEquipo(e, true) }))
            }
            "widgetsPs5" -> e.widgets.de(listOf(Estado.PXPLAY)).map { w -> Renglon(e.widgets.nombre(w), "", "Android te pedirá permiso la primera vez.", id = w.provider.className, verbo = "Elegir", abrir = { e.pedirWidget(w) }) }
                .ifEmpty { listOf(Renglon(if (e.app(Estado.PXPLAY) == null) "Falta PXPlay" else "Esta versión de PXPlay no tiene widgets", if (e.app(Estado.PXPLAY) == null) "Instalar" else "Actualizar", "Los tiene desde la 8, y los de juegos desde la 9.", abrir = ir(e, "app", Estado.PXPLAY))) }
            "widgetPs5" -> widgetPs5(e, v.dato)
            "cliente" -> delCliente(e)
            "equipo" -> equipo(e, v.dato.toIntOrNull() ?: -1)
            "steam" -> encontradosSteam.map { s -> Renglon(s.titulo, "", abrir = { anadirSteam(e, s) }, imagen = Steam.portada(s.app)) }.ifEmpty { listOf(Renglon("No hay resultados", "", abrir = { e.volver() })) }
            "pantallas" -> buildList {
                if (e.segunda != null) {
                    add(Renglon("Pantallas", if (a.dosPantallas) "Las dos" else "Solo una", "Con una sola, la otra queda libre para otra app.", cambiar = { e.cambiar { copy(dosPantallas = !dosPantallas) } }))
                    reparto(e, a)?.let(::add)
                    if (a.dosPantallas && !a.menuEntero) add(Renglon("Controles", if (a.intercambiar) "Arriba" else "Abajo", "En qué pantalla están las listas. Se cambia en cualquier momento con Select. Los ajustes y el menú rápido salen siempre en la grande.", cambiar = { e.cambiar { copy(intercambiar = !intercambiar) } }))
                }
                add(Renglon("Botones A y B", if (a.botonesCambiados) "B acepta" else "A acepta", "Cámbialo si tu consola los tiene al revés.", cambiar = { e.cambiar { copy(botonesCambiados = !botonesCambiados) } }))
                add(Renglon("Escribir desde el móvil", siNo(a.escribirMovil), "Al escribir sale un código para abrir el teclado en tu móvil. Cómodo con las claves largas.", cambiar = { e.cambiar { copy(escribirMovil = !escribirMovil) } }))
                add(Renglon("A sobre un juego", if (a.jugarDirecto) "Jugar" else "Abrir su ficha", "En Seguir jugando siempre juega. Las opciones están en Y.", cambiar = { e.cambiar { copy(jugarDirecto = !jugarDirecto) } }))
            }
            "arranque" -> listOf(
                Renglon("Usar Bisel como inicio", if (e.esInicio) "Puesto" else "", "La consola arranca en Bisel y el botón de inicio vuelve aquí.", abrir = { e.sistema.abrir(Settings.ACTION_HOME_SETTINGS) }),
                Renglon("Vídeo de bienvenida", a.bienvenida.nombre, "Se ve una vez al encender la consola. Cualquier botón lo salta.", cambiar = { p -> e.cambiar { copy(bienvenida = bienvenida.gira(p, Bienvenida.entries)) } }),
                Renglon("Ver el vídeo", "", "Para usar el tuyo, guárdalo como Bisel/bienvenida.mp4.", abrir = { e.verVideo?.invoke() }),
                Renglon("Repetir la configuración inicial", abrir = { e.raiz(Vista.Asistente(0)) })
            )
            "sistema" -> listOf(
                Renglon("Idioma", a.lengua.nombre, "El de la consola o el que elijas. Las descripciones se buscan en ese idioma.", cambiar = { p -> e.cambiar { copy(lengua = lengua.gira(p, Lengua.entries)) }; e.ponerLengua(true) }),
                Renglon("Actualizar Bisel", e.bisel?.let { b -> if (b.nueva) "Hay ${b.ultima?.version?.removePrefix("v")}" else if (b.ultima != null) "Al día" else BuildConfig.VERSION_NAME } ?: "", "Se descarga e instala desde aquí, sin salir de la consola.", principal = e.bisel?.nueva == true, abrir = ir(e, "bisel")),
                Renglon("Al encender", if (e.esInicio) "Arranca en Bisel" else "", "Usar Bisel como inicio, el vídeo de bienvenida y repetir la configuración inicial.", abrir = ir(e, "arranque")),
                Renglon("Ajustes de Android", abrir = { e.sistema.abrir(Settings.ACTION_SETTINGS) }),
                Renglon("Guardar copia de los ajustes", "", "Todo menos las claves de tus cuentas, en la carpeta Bisel.", abrir = {
                    e.probar("Guardando", { File(Biblioteca.publica, "ajustes.json").apply { parentFile?.mkdirs(); writeText(e.copiaAjustes()) }; "Copia guardada en Bisel/ajustes.json" })
                }),
                Renglon("Recuperar copia de los ajustes", "", "Elige el archivo ajustes.json. Los actuales se guardan antes en la carpeta Bisel.", abrir = { e.elegirArchivo("ajustes") }),
                Renglon("Último cierre", Cierres.ultimo(e.sistema.contexto)?.substringBefore("  ") ?: "Ninguno", "Si Bisel se cierra solo, aquí queda el motivo. Hazle una foto y con eso se arregla.", verbo = "Ver", abrir = { e.verCierre() }),
                Renglon("Comprobar el consumo", "", "Qué trabaja en la consola cuando no la tocas, por si se calienta. Tarda un minuto.", verbo = "Comprobar", abrir = { e.comprobarConsumo() })
            )
            "apoyar" -> listOf(Renglon("Invitar a un café", com.bisel.nucleo.Textos.tal(CAFE.removePrefix("https://")), "Se abre en el navegador. También puedes escribir la dirección en el móvil.", verbo = "Abrir", abrir = { e.sistema.abrirWeb(CAFE).onFailure { e.avisar("No se ha podido abrir el navegador") } }))
            "bisel" -> bisel(e)
            "juego" -> juego(e, v.dato)
            "partida" -> partida(e, v.dato)
            "ponme" -> ponme(e)
            "descargas" -> descargas(e)
            "descarga" -> descarga(e, v.dato)
            "avisos" -> avisos(e)
            "guias" -> guias(e, v.dato)
            "falta" -> falta(e, v.dato)
            "quitarguia" -> e.porId[v.dato]?.let { j -> val raiz = Guias.propias(j).path; e.guiasDe(j).filter { it.path.startsWith(raiz) }.map { f -> Renglon(Guias.nombre(j, f), "", "Se borra la copia de Bisel.", verbo = "Quitar", abrir = { e.preguntar("¿Quitar ${Guias.nombre(j, f)}?", "Se borra el archivo de la carpeta de Bisel.", "Quitar") { e.quitarGuia(j, f) } }) } }.orEmpty().ifEmpty { listOf(Renglon("No queda ninguna")) }
            "copias" -> e.porId[v.dato]?.let { j -> e.infoPartida?.takeIf { it.juego == j.id }?.copias.orEmpty().map { c -> if (c.danada) Renglon(e.sincronia.fecha(c.fecha), "Dañada", "No se puede leer, así que no se puede recuperar. Bisel no la borra.", id = c.archivo.name) else Renglon(e.sincronia.fecha(c.fecha), "", id = c.archivo.name, verbo = "Recuperar", abrir = { e.preguntar("¿Recuperar esta copia?", "Sustituye la partida de ahora, que también se guarda como copia.", "Recuperar") { e.recuperarCopia(j, c.archivo); e.volver() } }) } }.orEmpty()
                .ifEmpty { listOf(Renglon("Todavía no hay copias", "", "Se crean solas antes de sustituir una partida.")) }
            "perfil" -> perfil(e, v.dato)
            else -> emptyList()
        }
    }

    /** Cuántos se ven a la vez y cómo se recorren. Vacía en los formatos que lo deciden todo ellos. */
    private fun cuadricula(e: Estado): List<Renglon> {
        val a = e.ajustes
        val rejillaLibre = e.inicioEspecial.isEmpty() || e.inicioEspecial == "Signature"
        val consolasLibres = e.repartida || e.inicioEspecial.isEmpty() && a.tema != Tema.VITRINA
        val permiteColumnas = e.repartida || a.tema != Tema.CARTEL
        val permiteFilas = e.repartida || a.tema != Tema.PANORAMICO
        fun con(nombre: String, l: List<Renglon>) = l.also { it.firstOrNull()?.grupo = nombre }
        return con("Juegos", listOfNotNull(
            Renglon("Los juegos se ven en", a.vistaJuegos.nombre, "En horizontal, las carátulas se pasan hacia los lados. La lista lleva el icono de cada juego. Para una sola consola, ponte encima y pulsa Y.", cambiar = { p -> e.cambiar { copy(vistaJuegos = vistaJuegos.gira(p, VistaJuegos.entries), vistaConsola = emptyMap()) } }).takeIf { a.tema != Tema.CARTEL && a.tema != Tema.TIPOGRAFICO }?.takeIf { rejillaLibre },
            Renglon("Columnas de juegos", auto(a.columnasJuegos), columnas, cambiar = { p -> e.cambiar { copy(columnasJuegos = vuelta(columnasJuegos, p)) } }).takeIf { rejillaLibre && permiteColumnas },
            Renglon("Filas de juegos", auto(a.filasJuegos), "El resto se alcanza desplazando.", cambiar = { p -> e.cambiar { copy(filasJuegos = vuelta(filasJuegos, p)) } }).takeIf { rejillaLibre && permiteFilas },
            Renglon("Filtros en cada consola", siNo(a.filtros), "Todos, jugados, favoritos y sin empezar, con L2 y R2. Salen a partir de 13 juegos.", cambiar = { e.cambiar { copy(filtros = !filtros) } }).takeIf { rejillaLibre && (e.repartida || a.tema != Tema.VITRINA) }
        )) + con("Consolas", listOfNotNull(
            Renglon("Consolas en Escaparate", a.consolasEn.nombre, if (e.repartida) "En automático, en cuadrados." else "En automático, en una fila.", cambiar = { p -> e.cambiar { copy(consolasEn = consolasEn.gira(p, Colocacion.entries)) } }).takeIf { e.repartida || a.tema == Tema.ESCAPARATE && e.inicioEspecial.isEmpty() },
            Renglon("Columnas de consolas", auto(a.columnasConsolas), columnas, cambiar = { p -> e.cambiar { copy(columnasConsolas = vuelta(columnasConsolas, p)) } }).takeIf { consolasLibres && permiteColumnas },
            Renglon("Filas de consolas", auto(a.filasConsolas), cambiar = { p -> e.cambiar { copy(filasConsolas = vuelta(filasConsolas, p)) } }).takeIf { consolasLibres && permiteFilas }
        )) + con("Al recorrerlos", listOfNotNull(
            Renglon("Desplazamiento", nombre(a.desplazamiento), "En vertical, en horizontal o pasando páginas enteras.", cambiar = { p -> e.cambiar { copy(desplazamiento = desplazamiento.gira(p, Desplazamiento.entries)) } }).takeIf { rejillaLibre }
        ))
    }

    private fun nombre(d: Desplazamiento) = when (d) {
        Desplazamiento.VERTICAL -> "Vertical"
        Desplazamiento.HORIZONTAL -> "Horizontal"
        Desplazamiento.PAGINAS -> "Por páginas"
    }

    private fun claridad(e: Estado) = Renglon("Claro u oscuro", if (e.ajustes.oscuro) "Oscuro" else "Claro", cambiar = { e.cambiar { copy(oscuro = !oscuro) } })

    private fun colores(e: Estado): List<Renglon> = e.ajustes.let { a ->
        buildList {
            add(Renglon("Tono del fondo", if (a.oscuro && a.tono == Tono.PURO) "Negro OLED" else a.tono.nombre, "En puro, el negro apaga los píxeles de la pantalla OLED.", cambiar = { p -> e.cambiar { copy(tono = tono.gira(p, Tono.entries)) } }))
            add(Renglon("Acento", a.acento.nombre, "El color de lo que destaca: favoritos, avisos y el título en Tipográfico.", cambiar = { p -> e.cambiar { copy(acento = acento.gira(p, Acento.entries)) } }))
            if (a.acento == Acento.PROPIO) add(Renglon("Ajustar el acento", codigo(a.acentoPropio), "Mezcla el color a tu gusto o escribe su código.", abrir = ir(e, "color", "acento")))
            add(Renglon("Color de la selección", a.seleccion.nombre, "El de aquello que tienes elegido.", cambiar = { p -> e.cambiar { copy(seleccion = seleccion.gira(p, Tinte.entries)) } }))
            if (a.seleccion == Tinte.PALETA) add(Renglon("Color", a.seleccionPaleta.nombre, cambiar = { p -> e.cambiar { copy(seleccionPaleta = seleccionPaleta.gira(p, Acento.entries - Acento.PROPIO)) } }))
            if (a.seleccion == Tinte.PROPIO) add(Renglon("Ajustar la selección", codigo(a.seleccionPropia), "Mezcla el color a tu gusto o escribe su código.", abrir = ir(e, "color", "seleccion")))
            add(Renglon("Forma de señalarlo", a.marca.nombre, a.marca.lema, cambiar = { p -> e.cambiar { copy(marca = marca.gira(p, Marca.entries)) } }))
            add(Renglon("Grosor", a.grosor.toString(), "Del marco, la línea o el resplandor.", repite = true, cambiar = { p -> e.cambiar { copy(grosor = (grosor + p).coerceIn(Ajustes.GROSOR)) } }))
            add(Renglon("Agrandar lo elegido", if (a.aumento == 0) "No" else "${a.aumento} %", "Lo demás se ve un poco más pequeño.", repite = true, cambiar = { p -> e.cambiar { copy(aumento = (aumento + p * 3).coerceIn(Ajustes.AUMENTO)) } }))
            add(Renglon("Atenuar lo demás", if (a.atenuar == 0) "No" else "${a.atenuar} %", repite = true, cambiar = { p -> e.cambiar { copy(atenuar = (atenuar + p * 10).coerceIn(Ajustes.ATENUAR)) } }))
            add(Renglon("Esquinas", a.esquinas.nombre, cambiar = { p -> e.cambiar { copy(esquinas = esquinas.gira(p, Esquinas.entries)) } }))
        }
    }

    private fun codigo(rgb: Int) = "#%06X".format(rgb and 0xFFFFFF)

    private fun color(e: Estado, cual: String): List<Renglon> {
        val (h, s, b) = e.mezclaDe(cual)
        val nombres = listOf("Rojo", "Naranja", "Amarillo", "Lima", "Verde", "Esmeralda", "Turquesa", "Celeste", "Azul", "Violeta", "Magenta", "Rosa")
        return listOf(
            Renglon("Tono", nombres[((h + 15) / 30).mod(12)], "Izquierda y derecha recorren todos los colores.", repite = true, cambiar = { p -> e.ponerColor(cual, Triple((h + p * 6).mod(360), s, b)) }),
            Renglon("Saturación", "$s %", "Menos es más gris.", repite = true, cambiar = { p -> e.ponerColor(cual, Triple(h, (s + p * 5).coerceIn(0, 100), b)) }),
            Renglon("Brillo", "$b %", "Menos es más oscuro.", repite = true, cambiar = { p -> e.ponerColor(cual, Triple(h, s, (b + p * 5).coerceIn(10, 100))) }),
            Renglon("Escribir su código", codigo(e.color(cual)), "Seis letras y números, como FF7033.", abrir = {
                e.escribir("Código del color", "Seis letras y números, como FF7033.", codigo(e.color(cual)).drop(1)) { t ->
                    val n = t.trim().removePrefix("#").takeIf { it.length == 6 }?.toIntOrNull(16)
                    if (n != null) e.ponerColor(cual, n) else if (t.isNotEmpty()) e.avisar("Ese código no es de un color")
                }
            }),
            Renglon("Partir de la paleta", "", "Copia el siguiente color de la lista para ajustarlo.", cambiar = { p ->
                val lista = (Acento.entries - Acento.PROPIO).map { (it.oscuro and 0xFFFFFF).toInt() }
                val i = lista.indexOf(e.color(cual))
                e.ponerColor(cual, lista[(if (i < 0) 0 else i + p).mod(lista.size)])
            })
        )
    }

    /** Lo que se puede cambiar en el formato de una pantalla que se está usando, solo lo suyo: lo que comparte con los demás tiene su página. */
    private fun formato(e: Estado): List<Renglon> = e.ajustes.let { a ->
        val o = a.opcionesUna
        fun poner(f: OpcionesUna.() -> OpcionesUna) = e.cambiar { copy(opcionesUna = opcionesUna.f().enOrden()) }
        fun medida(titulo: String, valor: Int, explicacion: String, cambio: OpcionesUna.(Int) -> OpcionesUna) = Renglon(titulo, "$valor %", explicacion, repite = true, cambiar = { p -> poner { cambio(p * 5) } })
        val boton = Renglon("Botón de acción", siNo(o.boton), "El que dice lo que hace A. Sin él, A hace lo mismo.", cambiar = { poner { copy(boton = !boton) } })
        val deLogos = o.logos(e.inicioEspecial)?.let { l ->
            fun ponerLogos(f: LogosUna.() -> LogosUna) = poner { conLogos(e.inicioEspecial, f) }
            val consola = o.consola(e.inicioEspecial) ?: MarcaConsola.NOMBRE
            listOfNotNull(
                Renglon("Logo del juego", siNo(l.juego), "En lugar de su nombre. Si un juego no tiene logo, se ve el nombre.", cambiar = { ponerLogos { copy(juego = !juego) } }),
                Renglon("Tamaño del logo del juego", "${l.juegoTamano} %", repite = true, cambiar = { p -> ponerLogos { copy(juegoTamano = juegoTamano + p * 10) } }).takeIf { l.juego },
                Renglon("Consola del juego", consola.nombre, if (e.inicioEspecial == "Signature") "Arriba a la derecha. Si una consola no tiene logo, se ve su nombre." else "Arriba, en el centro. Si una consola no tiene logo, se ve su nombre.", cambiar = { p -> ponerLogos { copy(consola = consola.gira(p, MarcaConsola.entries)) } }),
                Renglon("Tamaño de la consola", "${l.consolaTamano} %", "De su logo o su icono.", id = "tamanoMarca", repite = true, cambiar = { p -> ponerLogos { copy(consolaTamano = consolaTamano + p * 10) } }).takeIf { consola != MarcaConsola.NOMBRE }
            )
        }.orEmpty()
        when (e.inicioEspecial) {
            "Signature" -> deLogos + listOf(
                boton, medida("Alto de la fila", o.fila, "Las carátulas de abajo. Lo que crecen se lo quitan al juego en grande.") { copy(fila = fila + it) }
            )
            "Inmersivo" -> deLogos + listOf(
                boton, medida("Alto de la tira", o.tira, "Los juegos de abajo.") { copy(tira = tira + it) },
                medida("Sombra del fondo", o.sombra, "Cuanta menos, más se ve la imagen. Detrás del texto siempre queda algo.") { copy(sombra = sombra + it) }
            )
            "Carrusel" -> listOf(
                Renglon("Carátulas a la vista", "${o.lados * 2 + 1}", "Cuantas menos, más grandes.", cambiar = { p -> poner { copy(lados = lados + p) } }),
                medida("Tamaño de las de los lados", o.ladosTamano, "La del centro no cambia.") { copy(ladosTamano = ladosTamano + it) }
            )
            "Estantería" -> listOf(
                Renglon("Filas a la vista", auto(o.estantes), "Cuantas menos, más grandes las carátulas.", cambiar = { p -> poner { copy(estantes = estantes + p) } }),
                Renglon("Fila de seguir jugando", siNo(o.estanteReciente), "La primera, con lo último que has abierto.", cambiar = { poner { copy(estanteReciente = !estanteReciente) } })
            )
            "Índice" -> listOf(
                Renglon("Renglones a la vista", "${o.renglones}", "En las dos listas. El resto se alcanza desplazando.", cambiar = { p -> poner { copy(renglones = renglones + p) } }),
                Renglon("Carátula en cada renglón", siNo(o.miniaturas), "En pequeño, junto al nombre del juego.", cambiar = { poner { copy(miniaturas = !miniaturas) } }),
                Renglon("Ficha a la derecha", siNo(o.ficha), "La carátula en grande y los datos del juego. Sin ella, las listas son más anchas.", cambiar = { poner { copy(ficha = !ficha) } })
            )
            else -> return@let emptyList()
        } + listOf(
            Renglon("Volver a los valores de serie", "", "Solo los de este formato. Los ajustes que comparte con los demás se quedan.", verbo = "Restablecer", abrir = { poner { deSerie(e.inicioEspecial) }; e.avisar("Valores de serie") })
        )
    }

    private fun letra(e: Estado): List<Renglon> = e.ajustes.let { a ->
        listOfNotNull(
            Renglon("Tamaño de la interfaz", "${a.interfaz} %", if (e.doble) "Encoge o agranda todo lo de la pantalla grande: textos, menús y carátulas." else "Encoge o agranda todo: textos, menús y carátulas.", repite = true, cambiar = { p -> e.cambiar { copy(interfaz = (interfaz + p * 5).coerceIn(Ajustes.INTERFAZ)) } }),
            if (e.doble) Renglon("Tamaño en la pequeña", "${a.interfazChica} %", "Lo mismo en la pantalla pequeña.", repite = true, cambiar = { p -> e.cambiar { copy(interfazChica = (interfazChica + p * 5).coerceIn(Ajustes.INTERFAZ)) } }) else null,
            Renglon("Tamaño del texto", "${a.letra} %", "De menús, listas y avisos.", repite = true, cambiar = { p -> e.cambiar { copy(letra = (letra + p * 5).coerceIn(Ajustes.LETRA)) } }),
            Renglon("Tamaño de los títulos", "${a.titulares} %", "El nombre grande del juego, la consola o la página.", repite = true, cambiar = { p -> e.cambiar { copy(titulares = (titulares + p * 10).coerceIn(Ajustes.TITULARES)) } }),
            Renglon("Tipo de letra", a.tipografia.nombre, cambiar = { p -> e.cambiar { copy(tipografia = tipografia.gira(p, Tipografia.entries)) } }),
            Renglon("Trazo", a.trazo.nombre, cambiar = { p -> e.cambiar { copy(trazo = trazo.gira(p, Trazo.entries)) } })
        )
    }

    private fun movimiento(e: Estado): List<Renglon> = e.ajustes.let { a ->
        listOfNotNull(
            // Sin esto se probarían todas las transiciones sin ver ninguna.
            if (e.sistema.sinAnimaciones) Renglon("Android tiene las animaciones quitadas", explicacion = "Por eso en Bisel no se mueve nada, elijas lo que elijas. Se activan en Accesibilidad, en Quitar animaciones, o en Opciones para desarrolladores.", verbo = "Abrir", abrir = { e.sistema.abrir(Settings.ACTION_ACCESSIBILITY_SETTINGS) }) else null,
            Renglon("Perfil", perfil(a), "Ajusta de una vez la velocidad, la profundidad, los sonidos y la vibración. No enciende lo que tengas quitado.", id = "Perfil", cambiar = { p -> e.cambiar { conRespuestas(Caracter.de(respuestas).gira(p, Caracter.entries).sobre(respuestas)) } }),
            Renglon("Transición", a.transicion.nombre, a.transicion.lema, cambiar = { p -> e.cambiar { copy(transicion = transicion.gira(p, Transicion.entries)) } }),
            Renglon("Al cambiar de juego", a.cambioArte.nombre, "Cómo pasa la imagen grande de un juego al siguiente.", cambiar = { p -> e.cambiar { copy(cambioArte = cambioArte.gira(p, CambioArte.entries)) } }),
            Renglon("Velocidad", a.ritmo.nombre, "De transiciones, menús, avisos y desplazamientos.", cambiar = { p -> e.cambiar { copy(ritmo = ritmo.gira(p, Ritmo.entries)) } }),
            Renglon("Profundidad", if (a.profundidad == 0) "No" else "${a.profundidad} %", "La sombra de lo elegido. Se ve en claro o con un fondo.", repite = true, cambiar = { p -> e.cambiar { copy(profundidad = (profundidad + p * 25).coerceIn(0, 100)) } }),
            Renglon("Movimiento reducido", siNo(a.reducido), "Nada se desplaza ni cambia de tamaño: solo se funde.", cambiar = { e.cambiar { copy(reducido = !reducido) } }),
            Renglon("Sonidos", if (a.volumenInterfaz == 0) "No" else "${a.volumenInterfaz} %", "Al moverse, aceptar, volver y llegar al final.", cambiar = { p -> e.cambiar { copy(volumenInterfaz = (volumenInterfaz + p * 25).coerceIn(0, 100)) } }),
            if (a.volumenInterfaz > 0) e.volumenDeAbajo?.let { v ->
                Renglon("Volumen de la pantalla de abajo", "$v %", "La consola lo aplica a todo lo que suena de Bisel, también arriba.", repite = Consola.disponible,
                    cambiar = if (Consola.disponible) { p -> e.ponerVolumenDeAbajo((v + p * 7).coerceIn(0, 100)) } else null)
            } else null,
            if (e.sonidosDelTema.puestos) Renglon("Quitar los sonidos del tema", "", "Vuelven los de Bisel. Los del tema se guardan.", verbo = "Quitar", abrir = { e.quitarSonidos() })
            else if (e.sonidosDelTema.guardados) Renglon("Volver a poner los sonidos del tema", "", "Los últimos que quitaste.", verbo = "Poner", abrir = { e.volverASonidosDelTema() }) else null,
            Renglon("Vibración", siNo(a.vibracion), if (a.vibracion && e.sistema.sinVibracion) "No se nota porque Android tiene quitada la respuesta al tocar. Se activa en sus ajustes, en Sonido y vibración." else "", cambiar = { e.cambiar { copy(vibracion = !vibracion) } }),
            if (a.vibracion) Renglon("Intensidad", "${a.intensidad} %", "Hay motores que no dejan elegirla.", repite = true, cambiar = { p -> e.cambiar { copy(intensidad = (intensidad + p * 20).coerceIn(20, 100)) } }) else null,
            if (a.vibracion) Renglon("Vibrar al navegar", siNo(a.vibrarAlNavegar), "Al moverse, al cambiar de sección y al llegar al final. Si no, solo al confirmar.", cambiar = { e.cambiar { copy(vibrarAlNavegar = !vibrarAlNavegar) } }) else null,
            Renglon("Probar", "", "Tres pasos, activar, favorito y tope. Lo que esté quitado no suena ni vibra.", verbo = "Probar", abrir = { e.probarRespuesta() })
        )
    }

    /** El perfil que más se parece a lo elegido. */
    private fun perfil(a: Ajustes): String = Caracter.de(a.respuestas).let { if (it.cambios(a.respuestas) == 0) it.nombre else "${it.nombre}, con cambios" }

    private fun archivo(ruta: String) = if (ruta.isEmpty()) "Elegir" else ruta.substringAfterLast('/')

    private fun fondos(e: Estado): List<Renglon> = e.ajustes.let { a ->
        val propio = a.fondoPequena?.takeIf { e.doble }
        buildList {
            if (e.doble) add(Renglon("Fondo distinto en cada pantalla", siNo(propio != null), "Cada una con su tipo de fondo, su archivo y lo que se oscurece.", cambiar = { e.fondosDistintos() }))
            add(Renglon("Fondo", a.fondo.nombre, a.fondo.lema, cambiar = { p -> e.cambiar { copy(fondo = fondo.gira(p, Fondo.entries)) } }))
            if (a.fondo == Fondo.IMAGEN) {
                add(Renglon("Archivo", archivo(a.fondoArriba), "También puedes abrir las opciones de un juego y usar su imagen.", abrir = { e.elegirFondo(true) }))
                if (e.doble && propio == null) add(Renglon("Archivo de la pequeña", if (a.fondoAbajo.isEmpty()) "El mismo" else archivo(a.fondoAbajo), abrir = { e.elegirFondo(false) }))
            }
            if (a.fondo == Fondo.LAMINA) add(Renglon("Dibujo", a.lamina.nombre, a.lamina.lema, cambiar = { p -> e.cambiar { copy(lamina = lamina.gira(p, Lamina.entries)) } }))
            if (a.fondo == Fondo.ANIMADO) add(Renglon("Animación", a.fondoAnimado.nombre, "Se detiene mientras juegas y con el ahorro de batería.", cambiar = { p -> e.cambiar { copy(fondoAnimado = fondoAnimado.gira(p, Animado.entries)) } }))
            if (a.fondo == Fondo.ANDROID) add(Renglon("Elegir en Android", "", "Abre el selector de fondos de la consola.", abrir = { e.sistema.abrir(android.content.Intent.ACTION_SET_WALLPAPER) }))
            if (a.fondo != Fondo.LISO) {
                add(Renglon("Oscurecer", if (a.fondoVelo == 0) "No" else "${a.fondoVelo} %", "Más, para que el texto se lea mejor encima.", repite = true, cambiar = { p -> e.cambiar { copy(fondoVelo = (fondoVelo + p * 5).coerceIn(Ajustes.VELO)) } }))
                if (a.fondo == Fondo.IMAGEN) add(Renglon("Desenfocar", if (a.fondoDesenfoque == 0) "No" else a.fondoDesenfoque.toString(), repite = true, cambiar = { p -> e.cambiar { copy(fondoDesenfoque = (fondoDesenfoque + p * 5).coerceIn(Ajustes.DESENFOQUE)) } }))
                if (e.doble && propio == null) add(Renglon("Se ve en", a.fondoLugar.nombre, cambiar = { p -> e.cambiar { copy(fondoLugar = fondoLugar.gira(p, Lugar.entries)) } }))
            }
            if (propio != null) {
                fun suyo(f: FondoPropio.() -> FondoPropio) = e.cambiar { copy(fondoPequena = (fondoPequena ?: FondoPropio()).f()) }
                add(Renglon("Fondo de la pequeña", propio.fondo.nombre, propio.fondo.lema, cambiar = { p -> suyo { copy(fondo = fondo.gira(p, Fondo.entries)) } }))
                if (propio.fondo == Fondo.IMAGEN) add(Renglon("Archivo de la pequeña", if (a.fondoAbajo.isEmpty()) "El de la grande" else archivo(a.fondoAbajo), abrir = { e.elegirFondo(false) }))
                if (propio.fondo == Fondo.LAMINA) add(Renglon("Dibujo de la pequeña", propio.lamina.nombre, propio.lamina.lema, cambiar = { p -> suyo { copy(lamina = lamina.gira(p, Lamina.entries)) } }))
                if (propio.fondo == Fondo.ANIMADO) add(Renglon("Animación de la pequeña", propio.animado.nombre, cambiar = { p -> suyo { copy(animado = animado.gira(p, Animado.entries)) } }))
                if (propio.fondo != Fondo.LISO) add(Renglon("Oscurecer la pequeña", if (propio.velo == 0) "No" else "${propio.velo} %", repite = true, cambiar = { p -> suyo { copy(velo = (velo + p * 5).coerceIn(Ajustes.VELO)) } }))
                if (propio.fondo == Fondo.IMAGEN) add(Renglon("Desenfocar la pequeña", if (propio.desenfoque == 0) "No" else propio.desenfoque.toString(), repite = true, cambiar = { p -> suyo { copy(desenfoque = (desenfoque + p * 5).coerceIn(Ajustes.DESENFOQUE)) } }))
            }
        }
    }

    private fun imagenes(e: Estado): List<Renglon> = e.ajustes.let { a ->
        buildList {
            add(Renglon("Cada juego se ve con", a.imagenJuegos.nombre, "Si a un juego le falta esa imagen, se usa su carátula.", cambiar = { p -> e.cambiar { copy(imagenJuegos = imagenJuegos.gira(p, Arte.entries)) } }))
            if (a.imagenJuegos == Arte.PORTADA) add(Renglon("Forma de las carátulas", a.forma.nombre, "La caja original cambia con cada consola: cuadrada en PS1, alta en Switch, ancha en Super Nintendo.", cambiar = { p -> e.cambiar { copy(forma = forma.gira(p, Forma.entries)) } }))
            if (a.tema == Tema.ESCAPARATE) add(Renglon("Carátulas grandes", siNo(a.caratulasGrandes), "Al abrir una consola se ven menos juegos a la vez, con la carátula mucho mayor. Si has elegido filas o columnas, mandan ellas.", cambiar = { e.cambiar { copy(caratulasGrandes = !caratulasGrandes) } }))
            add(Renglon("Título bajo la carátula", siNo(a.titulosVisibles), "El nombre de cada juego, debajo de su imagen.", cambiar = { e.cambiar { copy(titulosVisibles = !titulosVisibles) } }))
            add(Renglon("Recorte de la imagen ancha", a.encuadre.nombre, a.encuadre.lema + " Para uno solo, ponte encima y pulsa Y.", cambiar = { p -> e.cambiar { copy(encuadre = encuadre.gira(p, Encuadre.entries)) } }))
            add(Renglon("Si un juego no tiene imagen ancha", a.sinHero.nombre, a.sinHero.lema, cambiar = { p -> e.cambiar { copy(sinHero = sinHero.gira(p, SinHero.entries)) } }))
            add(Renglon("Cada consola se ve con", a.imagenConsolas.nombre, "Para cambiar la de una sola, ponte encima y pulsa Y.", cambiar = { p -> e.cambiar { copy(imagenConsolas = imagenConsolas.gira(p, ImagenConsola.entries)) } }))
            if (a.imagenConsolas == ImagenConsola.DIBUJO) add(Renglon("Estilo del dibujo", a.dibujo.nombre, "Son los iconos libres de RetroArch.", cambiar = { p -> e.cambiar { copy(dibujo = dibujo.gira(p, Dibujo.entries)) } }))
            add(Renglon("En grande, de cada consola", a.fondoConsolas.nombre, "Lo que se ve detrás al ponerte sobre ella. Para elegir su imagen o ponerle un modelo 3D, pulsa Y encima.", cambiar = { p -> e.cambiar { copy(fondoConsolas = fondoConsolas.gira(p, FondoConsola.entries)) } }))
            add(Renglon("Tamaño de la consola", "${a.consolaTamano} %", "La foto que se ve en grande.", repite = true, cambiar = { p -> e.cambiar { copy(consolaTamano = (consolaTamano + p * 10).coerceIn(Ajustes.LOGO)) } }))
            add(Renglon("Tamaño de su logo", "${a.consolaLogo} %", "El logo de la consola, aparte del de los juegos.", repite = true, cambiar = { p -> e.cambiar { copy(consolaLogo = (consolaLogo + p * 10).coerceIn(Ajustes.LOGO)) } }))
            add(Renglon("Logo y título", a.logoSitio.nombre, "Dónde va, su tamaño y lo que lo acompaña.", abrir = ir(e, "titulo")))
            add(Renglon("Qué se ve de cada juego", "${a.datosFicha.size} datos", "Descripción, género, jugadores, duración, logros y más.", abrir = ir(e, "datosFicha")))
        }
    }

    // Mientras se juega

    private fun alJugar(e: Estado): List<Renglon> = e.ajustes.let { a ->
        buildList {
            add(Renglon("Datos sobre el juego", a.encima.nombre, a.encima.lema, cambiar = { p -> e.ponerEncima(a.encima.gira(p, Encima.entries)) }))
            if (a.encima != Encima.NO) {
                if (!e.sistema.puedeEncima()) add(Renglon("Falta un permiso", "Dar", "Android tiene que dejar a Bisel mostrarse sobre otras apps.", principal = true, abrir = { e.ponerEncima(a.encima) }))
                if (a.encima != Encima.FPS) add(Renglon("Qué datos", "${a.encimaDatos.size}", a.encimaDatos.sorted().joinToString(", ") { it.nombre.lowercase() }.replaceFirstChar { it.uppercase() }, abrir = ir(e, "datosJuego")))
                add(Renglon("Rincón", if (a.encimaSitio.isEmpty()) a.encimaRincon.nombre else "Donde lo dejaste", cambiar = { p -> e.cambiar { copy(encimaRincon = if (encimaSitio.isEmpty()) encimaRincon.gira(p, Rincon.entries) else encimaRincon, encimaSitio = emptyList()) } }))
                add(Renglon("Se toca", siNo(a.encimaTocable), "Mientras juegas, toca los datos para abrir sus opciones o arrástralos a otro sitio. Si dices que no, los toques pasan al juego.", cambiar = { e.cambiar { copy(encimaTocable = !encimaTocable) } }))
                if (e.doble) add(Renglon("En qué pantalla", if (a.encimaOtra) "En la otra" else "En la del juego", cambiar = { e.cambiar { copy(encimaOtra = !encimaOtra) } }))
                add(Renglon("Tamaño", "${a.encimaTamano} %", repite = true, cambiar = { p -> e.cambiar { copy(encimaTamano = (encimaTamano + p * 10).coerceIn(70, 200)) } }))
                add(Renglon("Fondo de los datos", if (a.encimaPlaca == 0) "No" else "${a.encimaPlaca} %", "Una placa negra detrás, más o menos transparente.", repite = true, cambiar = { p -> e.cambiar { copy(encimaPlaca = (encimaPlaca + p * 5).coerceIn(0, 100)) } }))
                if (!Consola.disponible) add(Renglon("Sobre los FPS", "", "Las imágenes por segundo, la gráfica y el ventilador solo se pueden leer con el servicio de las consolas AYN. Aquí verás el resto."))
            }
            if (e.doble) add(Renglon("Panel en la otra pantalla", siNo(a.panelJuego), "Con el juego en una pantalla, la otra enseña datos, controles y logros.", cambiar = { e.cambiar { copy(panelJuego = !panelJuego) } }))
            if (Consola.disponible) {
                if (e.doble) add(Renglon("Botón AYN", if (a.botonAyn) "Lleva los mandos al panel" else "Sin cambiar", "Durante un juego pasa los botones de una pantalla a otra. En pruebas: si usas otro asistente, él también lo recibe.", cambiar = { e.cambiar { copy(botonAyn = !botonAyn) } }))
                add(Renglon("Controles de la consola", "", "Rendimiento, ventilador, hercios, carga, gatillos y brillo de cada pantalla.", abrir = { e.leerControles(); e.ir(Vista.Lista("consolaAyn")) }))
            }
        }
    }

    private fun escala(e: Estado, nombre: String, actual: Int, paso: Int = 5, poner: (Int) -> Unit) = Renglon(nombre, "$actual %", repite = true, cambiar = { p -> e.controlar { poner((actual + p * paso).coerceIn(0, 100)) } })

    private fun controles(e: Estado): List<Renglon> {
        val s = e.controles
        if (s.isEmpty()) return listOf(Renglon("Preguntando a la consola"))
        return buildList {
            Consola.controles.forEach { c -> Consola.valor(c, s)?.let { v -> add(Renglon(c.nombre, c.valores.firstOrNull { it.first == v }?.second ?: "Otro", c.explicacion, cambiar = { p -> val n = c.valores.indexOfFirst { it.first == v }; e.controlar { Consola.poner(c, c.valores[(n + p).mod(c.valores.size)].first, s) } })) } }
            Consola.brillo(s, false)?.let { b -> add(escala(e, if (e.doble) "Brillo de arriba" else "Brillo", b) { Consola.ponerBrillo(it, false) }) }
            if (e.doble) {
                Consola.brillo(s, true)?.let { b -> add(escala(e, "Brillo de abajo", b) { Consola.ponerBrillo(it, true) }) }
                Consola.volumenAbajo(s)?.let { x -> add(escala(e, "Volumen de abajo", x, 7) { Consola.ponerVolumenAbajo(it) }) }
            }
        }
    }

    /** Lo que se puede hacer con el juego que sigue abierto detrás de Bisel. [enPagina]: en la suya, donde solo está él. */
    private fun elAbierto(e: Estado, enPagina: Boolean = false): List<Renglon> = listOfNotNull(
        Renglon("Seguir jugando", "", "Vuelve al juego tal como lo dejaste.", verbo = "Seguir", principal = enPagina, abrir = { e.volverAlAbierto() }).also { it.icono = Icono.JUGAR },
        // En la página, izquierda y derecha pasan de un botón a otro: aquí no puede ser un interruptor.
        if (enPagina) Renglon(if (e.pausado) "Quitar la pausa" else "Pausar", "", "Mientras estés en Bisel, deja de gastar y de calentar. En pruebas.", verbo = if (e.pausado) "Quitar la pausa" else "Pausar", id = "pausar", abrir = { e.pausar() }).also { it.icono = Icono.PAUSA }
        else Renglon("Pausar el juego", siNo(e.pausado), "Mientras estés en Bisel, deja de gastar y de calentar. En pruebas.", cambiar = { e.pausar() }).also { it.icono = Icono.PAUSA },
        Renglon(if (enPagina) "Cerrar" else "Cerrar el juego", "", "Guarda antes la partida dentro del juego.", verbo = "Cerrar", id = "Cerrar el juego", abrir = { e.cerrarJuego() }).also { it.icono = Icono.EQUIS }
    )

    /** Lo que se puede hacer desde la pantalla libre sin dejar el juego. */
    private fun jugando(e: Estado): List<Renglon> {
        val s = e.sesion ?: return if (e.quedado != null) elAbierto(e, true) else emptyList()
        return buildList {
            add(volumen(e))
            if (Consola.disponible) addAll(controles(e).filter { it.cambiar != null })
            if (Consola.disponible && e.doble) {
                add(Renglon("Captura de las dos pantallas", "", "Se guarda en la carpeta de capturas de Android.", abrir = { e.capturar() }))
                add(Renglon("Pasar el juego a la otra pantalla", abrir = { e.pasarDePantalla() }))
            }
            add(Renglon("Datos sobre el juego", e.ajustes.encima.nombre, cambiar = { p -> e.ponerEncima(e.ajustes.encima.gira(p, Encima.entries)); if (e.ajustes.encima != Encima.NO) e.sistema.encima(true) }))
            // De un emulador abierto por su cuenta no se sabe el juego.
            if (!s.suelta) add(Renglon("Manual y guías", e.guiasDe(s.juego).size.let { if (it == 0) "" else it.toString() }, "Se leen aquí, con el juego en marcha, y recuerdan la página.", abrir = { e.abrirGuias(s.juego) }))
            if (!s.suelta) add(nota(e, s.juego.id))
            if (Consola.disponible) add(Renglon("Pausar el juego", siNo(e.pausado), "Lo congela sin cerrarlo: deja de gastar y de calentar. En pruebas.", cambiar = { e.pausar() }))
            add(Renglon("Cerrar el juego", "", "Guarda antes la partida dentro del juego.", verbo = "Cerrar", abrir = { e.cerrarJuego() }))
            if (e.biblioteca.progreso[s.juego.id]?.logros?.isNotEmpty() == true) add(Renglon("Logros", e.biblioteca.progreso[s.juego.id]!!.let { "${it.conseguidos} de ${it.logros.size}" }, abrir = { e.ir(Vista.Logros(s.juego.id)) }))
        }
    }

    // Explorador

    private fun explorar(e: Estado, ruta: String): List<Renglon> {
        val x = e.exploracion ?: return emptyList()
        if (ruta.isEmpty()) {
            val publica = Biblioteca.publica
            return e.sistema.volumenes().map { v -> Renglon(if (v.absolutePath.startsWith("/storage/emulated")) "Memoria de la consola" else "Tarjeta ${v.name}", "Abrir", v.absolutePath, abrir = { e.entrar(v.absolutePath) }) } +
                listOf("Download" to "Descargas", "DCIM" to "Fotos y capturas", "Pictures" to "Imágenes", "Movies" to "Vídeos").filter { x.extensiones.isNotEmpty() }
                    .map { (d, n) -> File(publica.parentFile, d) to n }.filter { it.first.isDirectory }.map { (d, n) -> Renglon(n, "Abrir", d.absolutePath, abrir = { e.entrar(d.absolutePath) }) } +
                listOf(publica).filter { it.isDirectory && x.extensiones.isNotEmpty() }.map { d -> Renglon("Carpeta Bisel", "Abrir", d.absolutePath, abrir = { e.entrar(d.absolutePath) }) }
        }
        val carpeta = File(ruta)
        val lista = e.carpetaVista.takeIf { it.first == ruta }?.second
        return buildList {
            if (x.extensiones.isEmpty()) add(Renglon("Usar esta carpeta", (lista?.count { Consolas.porCarpeta(it.name) != null } ?: 0).let { if (it == 1) "1 consola" else if (it > 1) "$it consolas" else "" }, ruta, principal = true, abrir = { e.elegido(carpeta) }))
            if (lista == null) add(Renglon("Leyendo la carpeta"))
            lista?.forEach { f ->
                add(
                    if (f.isDirectory) Renglon(f.name, "Abrir", ruta, abrir = { e.entrar(f.absolutePath) })
                    else Renglon(f.name, Descargas.tamano(f.length()), ruta, imagen = f.takeIf { it.extension.lowercase() in Estado.IMAGENES + "gif" }, abrir = { e.elegido(f) })
                )
            }
            if (lista != null && lista.isEmpty()) add(Renglon("Aquí no hay nada", "", if (x.extensiones.isEmpty()) ruta else "Busco archivos " + x.extensiones.joinToString(", ")))
            if (x.extensiones.isNotEmpty()) add(Renglon("Ver toda la consola", abrir = { e.entrar("") }))
        }
    }

    // Opciones de una consola, de una app y de los juegos de Android

    private val aparatos = listOf(Pestana.PC, Pestana.STREAMING, Pestana.PS5)

    /** Cómo se ve PC, Streaming o PS5. */
    private fun seccion(e: Estado, p: Pestana): List<Renglon> {
        val s = e.ajustes.secciones[p.name] ?: Seccion()
        fun pon(n: Seccion) { e.cambiar { copy(secciones = secciones + (p.name to n)) }; e.aSusJuegos(e.vistaDe(p)) }
        val suyos = when (p) { Pestana.PC -> "Añadir juegos"; Pestana.STREAMING -> "Tus PC"; else -> "Tu PS5" }
        return buildList {
            add(Renglon("Los juegos se ven en", if (s.cuadros) "Cuadrícula" else "Una fila", "La cuadrícula enseña más juegos a la vez.", cambiar = { pon(s.copy(cuadros = !s.cuadros)) }))
            add(Renglon("Imagen de los juegos", s.arte.nombre, s.arte.lema, id = "arte", cambiar = { d -> pon(s.copy(arte = s.arte.gira(d, ArteSeccion.entries))) }))
            if (s.cuadros) {
                add(Renglon("Columnas", auto(s.columnas), "Cuántos juegos se ven a la vez en cada fila.", cambiar = { d -> pon(s.copy(columnas = vuelta(s.columnas, d))) }))
                add(Renglon("Filas", auto(s.filas), "El resto se alcanza desplazando.", cambiar = { d -> pon(s.copy(filas = vuelta(s.filas, d))) }))
            } else add(Renglon("Tamaño", "${s.tamano} %", "Con las carátulas más pequeñas caben más y se ven más filas.", cambiar = { d -> pon(s.copy(tamano = (s.tamano + d * 10).coerceIn(Seccion.TAMANO))) }))
            if (s.cuadros) add(Renglon("Nombre debajo", when (s.nombres) { null -> "Como los demás"; else -> siNo(s.nombres) }, "El nombre de cada juego, debajo de su imagen.", id = "nombres", cambiar = { d -> pon(s.copy(nombres = s.nombres.gira(d, listOf(null, true, false)))) }))
            add(Renglon("Enseñar «$suyos»", siNo(s.aparatos), "Sin juegos se ve siempre, para poder añadirlos.", id = "aparatos", cambiar = { pon(s.copy(aparatos = !s.aparatos)) }))
            if (s.aparatos) add(Renglon("Qué va primero", if (s.aparatosAntes) suyos else "Los juegos", cambiar = { pon(s.copy(aparatosAntes = !s.aparatosAntes)) }))
            add(Renglon("Enseñar sus apps", siNo(s.apps), "Aunque las quites, siguen en la sección Apps.", cambiar = { pon(s.copy(apps = !s.apps)) }))
            add(Renglon("Usar lo mismo en las tres", "", "Copia estos valores a PC, Streaming y PS5.", verbo = "Copiar", abrir = { e.cambiar { copy(secciones = secciones + aparatos.associate { it.name to s }) }; e.avisar("Las tres se ven igual") }))
            if (s != Seccion()) add(Renglon("Como venía", "", "Vuelve al reparto automático.", verbo = "Volver", abrir = { e.cambiar { copy(secciones = secciones - p.name) } }))
        }
    }

    private fun consola(e: Estado, id: String): List<Renglon> {
        val a = e.ajustes
        val deVerdad = Consolas.porId(id) != null
        val r = a.rejillaConsola[id]
        val oculta = id in a.ocultas
        return buildList {
            if (deVerdad) {
                add(Renglon("Imágenes", "", "Foto o dibujo, fondo, logo e icono, a elegir entre lo que ofrecen tus fuentes o un archivo tuyo.", abrir = { e.abrirImagenes(id) }))
                add(Renglon("Modelo 3D", if (e.bajandoModelo != null) "Bajando" else if (Caratulas.modelo(id) != null) "Puesto" else "", "La consola girando en grande cuando te pones sobre ella.", abrir = ir(e, "modelo", id)))
                val hay = e.emuladores(id)
                val puesto = hay.firstOrNull { it.paquete == a.emuladorConsola[id] } ?: hay.firstOrNull()
                if (puesto != null) add(Renglon("Emulador", e.nombre(puesto), "Con el que se abren sus juegos, salvo los que tengan uno propio.", cambiar = { d -> e.cambiar { copy(emuladorConsola = emuladorConsola + (id to puesto.gira(d, hay).paquete)) } }))
            }
            if (e.repartida || (e.inicioEspecial in setOf("", "Signature"))) if (a.tema != Tema.CARTEL && a.tema != Tema.TIPOGRAFICO) add(Renglon("Sus juegos se ven en", a.vistaDe(id).nombre, "En horizontal, las carátulas se pasan hacia los lados. La lista lleva el icono de cada juego.", cambiar = { p -> e.cambiarVista(id, p) }))
            if (e.repartida || (e.inicioEspecial in setOf("", "Signature") && a.tema != Tema.CARTEL)) if (!a.enLista(id) || a.tema == Tema.CARTEL || a.tema == Tema.TIPOGRAFICO) add(Renglon("Columnas", auto(r?.get(0) ?: a.columnasJuegos), columnas, cambiar = { p -> e.ponerRejilla(id, columnas = vuelta(r?.get(0) ?: a.columnasJuegos, p)) }))
            if (e.repartida || (e.inicioEspecial in setOf("", "Signature") && a.tema != Tema.PANORAMICO)) if (!a.enLista(id) || a.tema == Tema.CARTEL || a.tema == Tema.TIPOGRAFICO) add(Renglon("Filas", auto(r?.get(1) ?: a.filasJuegos), cambiar = { p -> e.ponerRejilla(id, filas = vuelta(r?.get(1) ?: a.filasJuegos, p)) }))
            if (e.repartida || (e.inicioEspecial in setOf("", "Signature"))) if (r != null) add(Renglon("Filas y columnas como las demás", "", "Olvida los valores propios de esta consola.", abrir = { e.cambiar { copy(rejillaConsola = rejillaConsola - id) } }))
            add(Renglon("Lugar en el inicio", "${e.todas.indexOfFirst { it.id == id } + 1} de ${e.todas.size}", "Izquierda la adelanta y derecha la atrasa.", cambiar = { p -> moverCategoria(e, id, p) }))
            add(Renglon("En el inicio", if (oculta) "Oculta" else "Visible", "Oculta, sus juegos siguen saliendo al buscar.", cambiar = { e.cambiar { copy(ocultas = if (oculta) ocultas - id else ocultas + id) } }))
        }
    }

    private fun laApp(e: Estado, paquete: String): List<Renglon> {
        val x = e.app(paquete) ?: return listOf(Renglon("Ya no está instalada"))
        return listOf(
            Renglon("Abrir", principal = true, abrir = { e.abrirApp(x) }),
            Renglon("Imágenes", "", "Icono, portada, fondo y logo, de SteamGridDB y los demás sitios o de un archivo tuyo.", abrir = { e.abrirImagenes(e.comoJuego(x)) }),
            Renglon("Es un juego", siNo(e.esJuego(x)), "Los juegos salen en la categoría Android, con carátula, tiempo jugado y favoritos.", cambiar = { val era = e.esJuego(x); e.cambiar { copy(juegosAndroid = juegosAndroid + (paquete to !era)) } }),
            Renglon("Ocultar en Apps", siNo(paquete in e.ajustes.appsOcultas), "Para volver a verla, Ajustes, Biblioteca, Ocultos.", cambiar = { e.cambiar { copy(appsOcultas = if (paquete in appsOcultas) appsOcultas - paquete else appsOcultas + paquete) } }),
            Renglon("Información de la app", "", "Los permisos y el almacenamiento, en los ajustes de Android.", abrir = { e.sistema.informacion(paquete) }),
            Renglon("Desinstalar", "", "Android pide confirmación.", abrir = { e.sistema.desinstalar(paquete) })
        )
    }

    private fun moverCategoria(e: Estado, id: String, paso: Int) {
        val orden = e.todas.map { it.id }.toMutableList()
        val i = orden.indexOf(id)
        val n = i + paso
        if (n !in orden.indices) return
        orden.add(n, orden.removeAt(i))
        e.cambiar { copy(ordenCategorias = orden + ordenCategorias.filter { it !in orden }) }
    }

    private fun conectarRed(e: Estado) {
        if (e.samba() != null) return e.abrirRed(Samba.partes(e.secretos["red.direccion"])!!.third)
        cambiarRed(e)
    }

    private fun cambiarRed(e: Estado) = e.escribir("Carpeta de red", "El servidor y la carpeta compartida, por ejemplo 192.168.1.20/juegos", e.secretos["red.direccion"]) { d ->
        if (Samba.partes(d) == null) { if (d.isNotEmpty()) e.avisar("Falta el nombre de la carpeta compartida"); return@escribir }
        e.escribir("Usuario", "Déjalo vacío si la carpeta es pública.", e.secretos["red.usuario"]) { u ->
            fun listo(clave: String) = e.conectarRed(d, u, clave)
            if (u.isEmpty()) listo("") else e.escribir("Contraseña", "Para $u", secreto = true, alTerminar = ::listo)
        }
    }

    private fun red(e: Estado, ruta: String): List<Renglon> {
        val v = e.red.de(ruta)
        val lista = v?.entradas ?: return listOf(Renglon("Leyendo la carpeta"))
        val archivos = lista.filter { !it.carpeta }
        return buildList {
            if (archivos.size > 1) add(Renglon("Copiar los ${archivos.size} archivos", Descargas.tamano(archivos.sumOf { it.tamano }), principal = true, abrir = { e.copiarDeRed(v, archivos) }))
            lista.forEach { f ->
                val dentro = if (ruta.isEmpty()) f.nombre else "$ruta/${f.nombre}"
                val copia = e.descargas.de(v.fuente.id(dentro))
                add(if (f.carpeta) Renglon(f.nombre, "Abrir", abrir = { e.abrirRed(dentro) })
                else Renglon(f.nombre, copia?.estado ?: Descargas.tamano(f.tamano), "Se guarda en la carpeta de su consola.", abrir = { if (copia != null) e.verDescarga(copia.id) else e.copiarDeRed(v, listOf(f)) }))
            }
            add(Renglon("Cambiar de carpeta de red", abrir = { cambiarRed(e) }))
        }
    }

    private fun fuente(id: String) = when (id) {
        "romm" -> "Las carátulas y fichas que ya tiene tu servidor."
        "steamgriddb" -> "Carátulas verticales y fondos anchos. Clave gratuita. La mejor opción para Switch."
        "screenscraper" -> "Fichas en español. Pide cuenta y, además, una clave de desarrollador."
        "igdb" -> "Fichas completas. Pide una aplicación gratuita de Twitch."
        "wikipedia" -> "Sin cuenta. Descripción en tu idioma, estudio, género y fecha. No tiene carátulas."
        "libretrodb" -> "Sin cuenta. Género, estudio, año y jugadores de las consolas de cartucho y de PSP."
        else -> "Sin cuenta. Carátulas de las consolas clásicas; no tiene Switch."
    }

    private fun romm(e: Estado): List<Renglon> {
        val a = e.ajustes
        val partidas = Renglon("Partidas guardadas", if (a.partidasSolas) "Automáticas" else "A mano", "Guardarlas en RomM y seguir en otra consola.", abrir = ir(e, "partidas"))
        if (e.biblioteca.cuentas.romm == null) return conectarRomm(e) + partidas
        return listOf(
            Renglon("Actualizar catálogo", e.biblioteca.actividad ?: "${e.biblioteca.romm.size} juegos", e.secretos["romm.url"], abrir = { e.traerRomm() }),
            Renglon("Ver juegos sin descargar", siNo(a.rommSinDescargar), "Aparece en cada consola, más apagado, y se descarga desde su ficha.", cambiar = { e.cambiar { copy(rommSinDescargar = !rommSinDescargar) } }),
            partidas,
            Renglon("Desconectar", "", "Olvida el servidor. No borra juegos ni partidas.", verbo = "Desconectar", abrir = { e.preguntar("¿Desconectar RomM?", "Los juegos que no estén en la consola dejarán de verse. No se borra ningún juego ni ninguna partida.", "Desconectar") { e.servidorRomm.olvidar(); e.biblioteca.olvidarRomm(); e.avisar("RomM desconectado"); e.volver() } })
        )
    }

    private fun conectarRomm(e: Estado): List<Renglon> {
        fun direccion(escrita: String = e.secretos["romm.url"], sigue: (Romm.Companion.Servidor) -> Unit): Unit = e.escribir("Dirección de RomM", "La misma que usas en el navegador, por ejemplo 192.168.1.20:8080 o romm.midominio.es", escrita) { t ->
            if (t.isEmpty()) return@escribir
            var visto: Romm.Companion.Servidor? = null
            fun vale(s: Romm.Companion.Servidor) { e.secretos["romm.url"] = s.url; sigue(s) }
            val corregir = "Corregir" to { direccion(t, sigue) }
            e.probar("Buscando RomM", { Romm.buscar(t).let { visto = it; "RomM ${it.version} encontrado" } }, cuadro = { f, otra ->
                if (f is Romm.Companion.SinCifrar) Dialogo("RomM responde sin cifrar", "Está en ${f.servidor.url}, sin https. Tu clave viajará a la vista, así que úsalo solo en tu red de casa.", listOf("Cancelar" to {}, corregir, "Usar sin cifrar" to { vale(f.servidor) }))
                else Dialogo("No encuentro RomM", e.explicar(f), listOf("Cerrar" to {}, corregir, "Reintentar" to otra), 1)
            }) { visto?.let(::vale) }
        }
        return listOf(
            Renglon("Aprobar en el móvil", "", "Lo más cómodo. Aquí sale un código, lo abres con la cámara del móvil, entras en RomM y pulsas aprobar. No hay que copiar ninguna clave.", abrir = { direccion { s -> e.aprobarRomm(s) } }),
            Renglon("Con una clave o un código", "", "En RomM: tu usuario, Tokens de API de cliente, crear token. Vale pegar la clave entera, que empieza por rmm_, o el código de ocho letras de Emparejar dispositivo.", abrir = {
                direccion { s -> e.escribir("Clave o código de RomM", "La clave entera, que empieza por rmm_, o el código de ocho letras, que solo dura un minuto.", secreto = true, recorta = true) { c -> if (c.isNotEmpty()) e.probar("Conectando", { e.servidorRomm.guardar(Romm.conClave(s.url, c, s.version)) }, "RomM no ha dejado entrar", alAcertar = e::rommListo) } }
            }),
            Renglon("Con usuario y contraseña", "", "Bisel la cambia por una clave propia que puedes anular desde RomM. La contraseña no se guarda si tu versión lo admite.", abrir = {
                direccion { s -> e.escribir("Usuario de RomM", "El mismo con el que entras en la web.") { n -> if (n.isNotEmpty()) e.escribir("Contraseña de RomM", "Para $n", secreto = true) { c -> if (c.isNotEmpty()) e.probar("Conectando", { e.servidorRomm.guardar(Romm.entrar(s.url, n, c), n) }, "RomM no ha dejado entrar", alAcertar = e::rommListo) } } }
            })
        )
    }

    /** Mientras se espera a que alguien lo apruebe. El código grande y el QR van al lado. */
    private fun aprobar(e: Estado): List<Renglon> {
        val m = e.servidorRomm.emparejando ?: return listOf(Renglon("Pidiendo un código a RomM"))
        return listOf(
            Renglon("Código", m.codigo.chunked(4).joinToString("-"), "Si la cámara no lo abre, entra en ${m.url.substringAfter("//")}/pair/device desde el móvil y escribe el código.", abrir = {}),
            Renglon("Usar una clave", "", "Vuelve atrás para elegir otra forma de entrar.", verbo = "Volver", abrir = { e.volver() })
        )
    }

    private fun cuentas(e: Estado): List<Renglon> {
        val s = e.secretos
        fun estado(vararg k: String) = if (k.all { s[it].isNotEmpty() }) "Conectada" else "Sin conectar"
        return listOf(
            Renglon("RetroAchievements", estado("ra.usuario", "ra.clave"), "Tu usuario y la clave web de retroachievements.org, en Ajustes, Claves. Puedes copiarla en el navegador y pegarla aquí.", abrir = { conectarLogros(e) }),
            Renglon("SteamGridDB", estado("sgdb.clave"), "La clave está en tu perfil de steamgriddb.com, en Preferencias, API.", abrir = { conectarSteamGrid(e) }),
            Renglon("Sketchfab", estado("sketchfab.clave"), "Para los modelos 3D de las consolas. La clave está en tu perfil: Settings, Password & API.", abrir = { e.escribir("Clave de Sketchfab", "API token", secreto = true, recorta = true) { c -> s["sketchfab.clave"] = c; e.avisar(if (c.isEmpty()) "Clave quitada" else "Guardada") } }),
            Renglon("IGDB", estado("igdb.id", "igdb.secreto"), "Lo que dura cada juego, aunque no uses RomM, y fichas completas. Es gratis y se conecta en tres pasos.", verbo = "Abrir", abrir = { e.ir(Estado.GUIA_IGDB) }),
            Renglon("ScreenScraper", estado("ss.usuario", "ss.clave"), "Tu cuenta de screenscraper.fr.", abrir = {
                e.escribir("Usuario de ScreenScraper", "", s["ss.usuario"]) { u -> s["ss.usuario"] = u; if (u.isNotEmpty()) e.escribir("Contraseña de ScreenScraper", "", secreto = true) { c -> s["ss.clave"] = c; e.avisar(if (s["ss.dev"].isEmpty()) "Guardada. Falta la clave de desarrollador" else "Guardada") } }
            }),
            Renglon("ScreenScraper: desarrollador", estado("ss.dev", "ss.devclave"), "Sin ella el sitio no responde. Se pide gratis en su foro, para el programa \"bisel\".", abrir = {
                e.escribir("Identificador de desarrollador", "devid", s["ss.dev"]) { u -> s["ss.dev"] = u; if (u.isNotEmpty()) e.escribir("Clave de desarrollador", "devpassword", secreto = true, recorta = true) { c -> s["ss.devclave"] = c; e.avisar("Guardada") } }
            })
        )
    }

    private val websIgdb = listOf("https://www.twitch.tv/settings/security", "https://dev.twitch.tv/console/apps/create")

    /** Dónde se hace cada paso, si no es en Bisel. */
    fun webIgdb(paso: Int): String? = websIgdb.getOrNull(paso)

    /** IGDB no deja que Bisel lleve una clave para todos: cada uno saca la suya, y aquí se le acompaña. */
    private fun guiaIgdb(e: Estado): List<Renglon> {
        val conectada = listOf("igdb.id", "igdb.secreto").all { e.secretos[it].isNotEmpty() }
        fun abre(paso: Int) = { e.sistema.abrirWeb(websIgdb[paso]).onFailure { e.avisar("No se ha podido abrir el navegador") }; Unit }
        return listOfNotNull(
            Renglon("1. Tu cuenta de Twitch", "", "IGDB es de Twitch y usa la misma cuenta. Entra o crea una y activa la autenticación en dos pasos, que pide un teléfono.", verbo = "Abrir", abrir = abre(0)),
            Renglon("2. Registrar una aplicación", "", "Ponle un nombre que no use nadie, como «bisel» y unos números. En la dirección escribe http://localhost, en la categoría elige Application Integration y en el tipo de cliente, Confidencial.", verbo = "Abrir", abrir = abre(1)),
            Renglon("3. Copiar las dos claves", if (conectada) "Conectada" else "Sin conectar", "Al abrir la aplicación que has registrado salen el identificador y, con New Secret, el secreto. Bisel te da un QR para pegarlos desde el móvil.", principal = !conectada, verbo = "Escribir", abrir = { conectarIgdb(e) }),
            // Lo que ya estaba en la biblioteca no se vuelve a preguntar solo.
            if (conectada) buscarFaltan(e) else null
        )
    }

    private fun conectarIgdb(e: Estado) = e.escribir("Identificador de Twitch", "Client ID", e.secretos["igdb.id"]) { i ->
        e.secretos["igdb.id"] = i
        if (i.isNotEmpty()) e.escribir("Secreto de Twitch", "Client Secret", secreto = true, recorta = true) { c ->
            e.secretos["igdb.secreto"] = c
            if (c.isNotEmpty()) e.probar("Comprobando IGDB", { e.biblioteca.cuentas.fuente("igdb")!!.opciones(Consulta("Gran Turismo", Consolas.porId("ps2")!!)); "IGDB conectado" })
        }
    }

    private fun conectarLogros(e: Estado) = e.escribir("Usuario de RetroAchievements", "", e.secretos["ra.usuario"]) { u ->
        e.secretos["ra.usuario"] = u
        if (u.isNotEmpty()) e.escribir("Clave web", "La clave web de tu página de ajustes, no la contraseña.", secreto = true, recorta = true) { c ->
            e.secretos["ra.clave"] = c
            if (c.isNotEmpty()) e.probar("Comprobando", { "RetroAchievements conectado: ${RetroLogros(u, c).comprobar()} puntos" })
        }
    }

    private fun conectarSteamGrid(e: Estado) = e.escribir("Clave de SteamGridDB", "Son 32 letras y números.", secreto = true, recorta = true) { c ->
        e.secretos["sgdb.clave"] = c
        if (c.isNotEmpty()) e.probar("Comprobando", { SteamGridDb(c).datos(Consulta("Portal 2", Consolas.porId("pc")!!)); "SteamGridDB conectado" })
    }

    private fun app(e: Estado, paquete: String): List<Renglon> {
        val g = e.actualizador.apps.firstOrNull { it.paquete == paquete } ?: return emptyList()
        val a = e.ajustes
        val emulador = e.catalogo.firstOrNull { paquete in it.origenes }
        return buildList {
            val bajando = e.actualizador.progreso?.takeIf { it.first == paquete }
            e.app(paquete)?.takeIf { !g.nueva && paquete != e.sistema.yo }?.let { x -> add(Renglon("Abrir", "", "Para ajustarla por dentro.", principal = true, verbo = "Abrir", abrir = { e.abrirApp(x) })) }
            add(Renglon(if (g.version == null) "Instalar" else if (g.nueva) "Actualizar" else "Volver a instalar", bajando?.let { if (it.second >= 100) "Instalando" else "${it.second} %" } ?: g.ultima?.etiqueta?.take(20) ?: "", parte = bajando?.let { it.second / 100f }, explicacion =
                g.fallo?.replaceFirstChar { it.uppercase() } ?: "Android pide confirmación la primera vez. Si la versión instalada viene de otro sitio con otra firma, no se puede sustituir.", abrir = {
                    e.conInstalar("Permite a Bisel instalar apps y vuelve a pulsar") { e.instalar(g) }
                }))
            add(Renglon("Buscar versión nueva", if (e.actualizador.buscando) "Buscando" else "", g.fallo ?: "", abrir = { e.actualizador.buscar(a, paquete) { _, _ -> e.avisar(e.actualizador.apps.firstOrNull { it.paquete == paquete }?.let { it.fallo ?: if (it.nueva) "Hay una versión nueva" else "Está al día" } ?: "") } }))
            add(Renglon("Quedarse en esta versión", siNo(paquete in a.fijadas), "Deja de avisar de versiones nuevas de esta app.", cambiar = { e.cambiar { copy(fijadas = if (paquete in fijadas) fijadas - paquete else fijadas + paquete) }; e.actualizarSistema() }))
            if (emulador?.partidas != null) add(Renglon("Carpeta de partidas", a.carpetaPartidas[paquete]?.substringAfterLast('/') ?: "Automática", a.carpetaPartidas[paquete] ?: "Indícala si cambiaste la carpeta dentro del emulador. Bisel busca dentro la que tiene las partidas.", abrir = {
                if (paquete in a.carpetaPartidas) e.cambiar { copy(carpetaPartidas = carpetaPartidas - paquete) } else e.elegirCarpetaDePartidas(paquete)
            }))
            add(Renglon("De dónde viene", g.origen.url.substringAfter("//").substringBefore('/').removePrefix("www."), g.origen.url))
        }
    }

    // PC y PS5

    fun equipoAMano(e: Estado, ps5: Boolean): Unit = nuevoEquipo(e, ps5)

    fun anadirDePc(e: Estado) { pcLocal(e).first { it.id == "anadir" }.abrir?.invoke() }

    /** Cómo se conecta cada app de PC. Los nombres de los menús son los suyos, en inglés. */
    fun comoExportar(e: Estado): Unit = e.preguntar(Dialogo("No hay juegos exportados", "GameNative y DroidDeck escriben un archivo por juego y lo mantienen al día solos. Solo hay que activarlo una vez.\n\nGameNative: en sus ajustes, Interface, Frontend Sync, elige una carpeta para cada tienda.\n\nDroidDeck: en Games, el botón de sincronizar de arriba, Frontend files, elige una carpeta.\n\nVale cualquier carpeta. Después, vuelve a buscar.", listOf("Cerrar" to {}, "Buscar otra vez" to { e.buscarExportados() })))

    private fun nuevoEquipo(e: Estado, ps5: Boolean): Unit = e.escribir(if (ps5) "Nombre de la PS5" else "Nombre del PC", "", if (ps5) "PS5" else "PC") { n ->
        if (n.isNotEmpty()) e.escribir("Dirección de $n", "La IP en tu red, por ejemplo 192.168.1.30") { d ->
            if (d.isNotEmpty()) { e.cambiar { copy(equipos = equipos + EquipoGuardado(n, ps5, d)) }; e.avisar("$n añadido") }
        }
    }

    /** La foto grande de PC, Streaming y PS5: quitarla o poner otra. */
    private fun fotoGrande(e: Estado): List<Renglon> = listOf(Renglon("Foto en grande", siNo(e.ajustes.fotoAparatos), "La de la consola, en PC, Streaming y PS5. Sin ella queda solo el nombre.", cambiar = { e.cambiar { copy(fotoAparatos = !fotoAparatos) } })) +
        if (!e.ajustes.fotoAparatos) emptyList() else listOf("pc" to "Foto de PC y Streaming", "ps5" to "Foto de PS5").map { (k, n) -> Renglon(n, "", "También la de su casilla en el inicio. Imagen ancha la llena a pantalla completa.", id = "fotoDe$k", verbo = "Elegir", abrir = { e.abrirImagenes(k) }) }

    private fun delCliente(e: Estado): List<Renglon> = buildList {
        val app = e.cliente?.let(e::nombre) ?: "Nightjar"
        val nightjar = e.cliente?.paquete?.startsWith("com.butterpollo") == true
        val inicio = if (e.esInicio) "Ver cómo" else "Falta Bisel como inicio"
        fun conInicio(g: Guia): () -> Unit = { if (e.esInicio) e.guiar(g) else e.sistema.abrir(android.provider.Settings.ACTION_HOME_SETTINGS).let { } }
        val clave = "Bisel se la pide a Sunshine o Apollo, con el usuario y la contraseña de su página. Salen todos y la lista se actualiza sola."
        val pcs = e.ajustes.equipos.withIndex().filter { !it.value.ps5 }
        if (pcs.isEmpty()) add(Renglon("La lista de tu PC", if (e.buscandoRed) "Buscando" else "", clave, id = "lista", principal = true, verbo = "Buscar", abrir = { e.buscarPc() }))
        pcs.forEachIndexed { n, (i, q) -> add(Renglon("La lista de ${q.nombre}", "", clave, id = "lista$i", principal = n == 0, verbo = "Traer", abrir = { e.traerDePc(i) })) }
        if (nightjar) add(Renglon("Todos desde Nightjar", "Ver cómo", "Nightjar deja un archivo por juego en tu carpeta de ROMs y Bisel los recoge. No hace falta contraseña.", id = "todos", verbo = "Abrir", abrir = { e.guiar(Guia("Todos desde Nightjar", listOf(
            "Mantén pulsado tu PC y entra en «Ajustes del PC».", "Baja hasta «Añadir juegos a un lanzador».", "Elige tu carpeta de ROMs.", "Si pregunta por ES-DE, «Omitir».", "Vuelve a Bisel: aparecen en Streaming."))) }))
        add(Renglon("Uno a uno", inicio, "Con el acceso directo de cada juego. Bisel tiene que ser la pantalla de inicio.", id = "uno", verbo = "Abrir", abrir = conInicio(Guia("Uno a uno", listOf(
            "Entra en tu PC, donde están sus juegos.", "Mantén pulsado uno y elige «Crear acceso directo».", "Bisel lo guarda en Streaming al momento.")))))
        if (nightjar) add(Renglon("Los últimos que has jugado", inicio, "Unos pocos, los que Nightjar enseña en su icono. Bisel tiene que ser la pantalla de inicio.", id = "ultimos", verbo = "Abrir", abrir = conInicio(Guia("Los últimos que has jugado", listOf(
            "Abre los ajustes de Nightjar.", "Activa «Mostrar juegos fuera de Nightjar». Con su bloqueo por PIN puesto no funciona.", "Vuelve a Bisel: aparecen en Streaming.")))))
        add(Renglon("Buscar otra vez", if (e.buscandoRed) "Buscando" else "", "Mira de nuevo lo que haya sacado $app. Al volver de $app se hace solo.", id = "otra", verbo = "Buscar", abrir = { e.traerDeCliente() }))
    }

    /** Cómo se ve el widget de un juego de PS5 y qué parte abre el juego. */
    private fun widgetPs5(e: Estado, id: String): List<Renglon> {
        val j = e.porId[id] ?: return emptyList()
        val g = e.ajustes.juegosPs5.firstOrNull { "ps5:${it.widget}" == id } ?: return emptyList()
        val l = e.widgets.toques[g.widget].orEmpty()
        val n = if (g.toque in l.indices) g.toque else e.widgets.laDeJugar(l)
        val valor = if (l.isEmpty()) "Aún no ha cargado" else if (l.size == 1) "Todo el widget" else "${n + 1} de ${l.size}"
        return listOfNotNull(
            Renglon("Probar", principal = true, verbo = "Jugar", explicacion = "Pulsa en la parte marcada.", abrir = { e.jugar(j) }),
            Renglon("Qué pulsa", valor, l.getOrNull(n)?.texto?.takeIf { it.isNotEmpty() }?.let { "Ahora, «$it»." } ?: "Si no abre el juego, prueba con otra parte.", cambiar = if (l.size > 1) { d ->
                e.cambiar { copy(juegosPs5 = juegosPs5.map { if (it.widget == g.widget) it.copy(toque = (n + d).mod(l.size)) else it }) }
            } else null),
            Renglon("Volver a cargarlo", "", "Pide a PXPlay que lo dibuje otra vez.", verbo = "Cargar", abrir = { e.widgets.recargar(g.widget); e.avisar("Cargando el widget") }),
            if (e.widgets.info(g.widget)?.configure != null) Renglon("Elegir otro juego o consola", "", "Abre la lista de PXPlay.", verbo = "Elegir", abrir = { e.repetirWidget(g.widget) }) else null,
            Renglon("Quitar de Bisel", "", "El juego sigue en tu PS5 y en PXPlay.", verbo = "Quitar", abrir = { e.quitarPs5(j) })
        )
    }

    private val dibujosEquipo = listOf("" to "El de siempre", "MONITOR" to "Monitor", "TORRE" to "Caja de PC", "SERVIDOR" to "Servidor", "MANDO" to "Mando", "CHIP" to "Chip", "RAYO" to "Rayo", "ESTRELLA" to "Estrella", "ninguno" to "Sin icono")

    private fun equipo(e: Estado, i: Int): List<Renglon> {
        val q = e.ajustes.equipos.getOrNull(i) ?: return emptyList()
        fun cambiar(f: EquipoGuardado.() -> EquipoGuardado) = e.cambiar { copy(equipos = equipos.mapIndexed { n, x -> if (n == i) x.f() else x }) }
        return buildList {
            if (!q.ps5) {
                add(Renglon("Traer sus juegos", if (q.traidos == 0L) "" else com.bisel.nucleo.Elegir.ultimaVez(q.traidos, System.currentTimeMillis()), "Lee la lista de Sunshine o Apollo y pone cada juego en Streaming. Después se actualiza sola.", principal = true, verbo = "Traer", abrir = { e.traerDePc(i) }))
                if (q.usuario.isNotEmpty()) add(Renglon("Usuario y contraseña", q.usuario, "Los de la página de Sunshine o Apollo de ese PC.", abrir = { cambiar { copy(usuario = "") }; e.traerDePc(i) }))
            }
            val n = dibujosEquipo.indexOfFirst { it.first == q.icono }.coerceAtLeast(0)
            add(Renglon("Imagen", "", "Carátula llena su casilla, Icono cambia solo el dibujo e Imagen ancha es lo que se ve en grande. De un archivo tuyo, buscada por nombre o vacía.", verbo = "Elegir", abrir = { e.abrirImagenes(i) }))
            add(Renglon("Dibujo", dibujosEquipo[n].second, "Si no le has puesto imagen. Sin icono, queda solo el nombre.", cambiar = { d -> cambiar { copy(icono = dibujosEquipo[(n + d).mod(dibujosEquipo.size)].first) } }))
            add(Renglon("Nombre", q.nombre, abrir = { e.escribir("Nombre", "Cómo se llama en Bisel.", q.nombre) { t -> if (t.isNotEmpty()) cambiar { copy(nombre = t) } } }))
            add(Renglon("Comprobar si está encendido", q.direccion, abrir = { e.probar("Preguntando a ${q.nombre}", { "${q.nombre}: ${Equipos.estado(q.equipo).nombre.lowercase()}" }) }))
            if (!q.ps5) add(Renglon("Encender", if (q.mac.isEmpty()) "Falta la dirección MAC" else "", "El PC debe tener activado el encendido por red (Wake on LAN).", abrir = { if (q.mac.isEmpty()) e.avisar("Escribe antes la dirección MAC") else e.probar("Encendiendo", { Equipos.despertar(q.equipo); "Señal enviada a ${q.nombre}" }) }))
            else add(Renglon("Encender y jugar", "", "PXPlay la despierta al conectar.", abrir = { e.abrirEquipo(i) }))
            add(Renglon("Cambiar dirección", q.direccion, abrir = { e.escribir("Dirección de ${q.nombre}", "", q.direccion) { t -> if (t.isNotEmpty()) cambiar { copy(direccion = t) } } }))
            if (!q.ps5) add(Renglon("Dirección MAC", q.mac.ifEmpty { "Sin escribir" }, "Doce letras y números, por ejemplo A0:B1:C2:D3:E4:F5.", abrir = { e.escribir("MAC de ${q.nombre}", "", q.mac) { t -> if (t.isEmpty() || Equipos.mac(t) != null) cambiar { copy(mac = t) } else e.avisar("Esa dirección MAC no es válida") } }))
            add(Renglon("Quitar", verbo = "Quitar", abrir = { e.preguntar("¿Quitar ${q.nombre}?", "Tendrás que escribir otra vez su dirección si lo vuelves a añadir.", "Quitar") { e.volver(); e.cambiar { copy(equipos = equipos.filterIndexed { n, _ -> n != i }) } } }))
        }
    }

    private var encontradosSteam: List<Steam.Encontrado> = emptyList()

    private fun buscarSteam(e: Estado) = e.escribir("Juego de PC", "Escribe el nombre como aparece en Steam.") { t ->
        if (t.isNotEmpty()) e.probar("Buscando en Steam", { encontradosSteam = Steam.buscar(t); "${encontradosSteam.size} resultados" }) { e.ir(Vista.Lista("steam")) }
    }

    private fun anadirSteam(e: Estado, s: Steam.Encontrado) {
        // Sin carpeta de ROMs todavía, los de PC van a la de Bisel.
        val raiz = e.ajustes.raices.firstOrNull() ?: Biblioteca.publica.absolutePath.also { r -> e.cambiar { copy(raices = listOf(r)) } }
        e.volver()
        val con = e.emuladores("pc").let { l -> l.firstOrNull { it.paquete == e.ajustes.emuladorConsola["pc"] } ?: l.firstOrNull() }
        e.probar("Añadiendo ${s.titulo}", { com.bisel.nucleo.JuegosPc.crear(File(raiz, "steam"), s.titulo, s.app); "${s.titulo} está ahora en PC" + (con?.let { ". Se abre con ${e.nombre(it)}" } ?: "") }) { e.escanear(Estado.Motivo.CALLADA) }
    }

    // Menús de un juego

    private fun juego(e: Estado, id: String): List<Renglon> {
        val j = e.porId[id] ?: return emptyList()
        val a = e.ajustes
        return buildList {
            val android = j.consola == Consolas.ANDROID
            if (e.quedado?.id == id) addAll(elAbierto(e).onEachIndexed { n, r -> if (n == 0) r.grupo = if (e.pausado) "En pausa" else "Abierto ahora" })
            val hay = if (j.remoto == null) e.emuladores(j) else emptyList()
            val propio = j.remoto == null && !android && j.consola != "ps5"
            // Tres grupos: jugar, cómo se ve y lo que toca al archivo. Lo de cada día, lo primero.
            fun grupo(nombre: String, f: MutableList<Renglon>.() -> Unit) { addAll(buildList(f).onEachIndexed { n, r -> r.grupo = nombre.takeIf { n == 0 } }) }
            grupo("Jugar") {
                e.emulador(j)?.takeIf { hay.isNotEmpty() }?.let { puesto -> add(Renglon("Jugar con", e.nombre(puesto), when (puesto.paquete) { a.emuladorJuego[id] -> "Solo en este juego."; a.emuladorConsola[j.consola] -> "El habitual de ${Consolas.porId(j.consola)?.nombre}."; else -> "El primero de los instalados." }, cambiar = { d -> e.cambiar { copy(emuladorJuego = emuladorJuego + (id to puesto.gira(d, hay).paquete)) } })) }
                if (e.seguir(j)) add(Renglon("Empezar de nuevo", "", "Cierra la partida que hay abierta y arranca el juego desde el principio.", verbo = "Empezar", abrir = { e.jugar(j, true) }))
                if (!e.vieneDeFicha) add(Renglon("Ver su ficha", "", "Datos, logros y partida.", verbo = "Abrir", abrir = { e.abrirFicha(j) }))
                add(Renglon("Favorito", siNo(id in a.favoritos), cambiar = { e.cambiar { copy(favoritos = if (id in favoritos) favoritos - id else favoritos + id) }; e.compartirPronto() }))
                if (propio && e.biblioteca.cuentas.romm == null) add(Renglon("Partida", "", "Conecta RomM para guardarla en tu servidor.", abrir = ir(e, "romm")))
                if (Consola.disponible && (android || propio)) add(Renglon("Rendimiento", a.perfiles[id]?.rendimiento?.let { Consola.rendimientos.getOrNull(it) } ?: "Sin cambios", abrir = ir(e, "perfil", id)))
                if (hay.isNotEmpty() && !android) add(Renglon("No arranca", "", "Lo que suele faltar y lo que puedes probar.", verbo = "Ver", abrir = ir(e, "falta", id)))
                add(Renglon("Manual y guías", if (j.remoto != null) "" else e.guiasDe(j).size.let { if (it == 0) "" else it.toString() }, "PDF o texto. También se pueden leer en la pantalla libre mientras juegas.", abrir = { e.mirarGuias(j); e.ir(Vista.Lista("guias", id)) }))
                add(nota(e, id))
            }
            grupo("Cómo se ve") {
                add(Renglon("Imágenes", "", "Carátula, fondo, logo e icono, a elegir entre lo que ofrecen tus fuentes o un archivo tuyo.", abrir = { e.abrirImagenes(j) }))
                add(Renglon("Recorte", a.encuadres[id]?.nombre ?: "Como los demás", a.encuadres[id]?.lema ?: "Qué parte se ve cuando la imagen no cabe entera.", cambiar = { p ->
                    val todos = listOf<Encuadre?>(null) + Encuadre.entries
                    val n = todos[(todos.indexOf(a.encuadres[id]) + p).mod(todos.size)]
                    e.cambiar { copy(encuadres = if (n == null) encuadres - id else encuadres + (id to n)) }
                }))
                add(Renglon("Usar de fondo de pantalla", "", "Pone su imagen ancha detrás de todo el launcher.", abrir = { e.usarDeFondo(j) }))
                add(Renglon("Cambiar título", j.titulo, abrir = { e.escribir("Título", "Solo cambia cómo se ve en Bisel.", j.titulo) { t -> e.cambiar { copy(titulos = if (t.isEmpty()) titulos - id else titulos + (id to t)) }; e.compartirPronto() } }))
            }
            grupo("Archivo") {
                if (!android) add(Renglon("Buscar sus datos", "", "Imágenes, descripción y ficha otra vez, con tus regiones y tu idioma.", verbo = "Buscar", abrir = { e.buscarDatos(j) }))
                if (propio) add(Renglon("Emulador para toda la consola", e.emulador(j)?.let(e::nombre) ?: "", "Usa el emulador de este juego en todos los de ${Consolas.porId(j.consola)?.nombre}.", abrir = { e.emulador(j)?.let { i -> e.cambiar { copy(emuladorConsola = emuladorConsola + (j.consola to i.paquete), emuladorJuego = emuladorJuego - id) }; e.avisar("${e.nombre(i)} es ahora el habitual") } }))
                if (android) add(Renglon("No es un juego", "", "Lo pasa a la sección Apps.", abrir = { e.cambiar { copy(juegosAndroid = juegosAndroid + (j.ruta to false)) }; e.volver(); e.avisar("${j.titulo} está ahora en Apps") }))
                if (android) add(Renglon("Información de la app", "", "Los permisos y el almacenamiento, en los ajustes de Android.", abrir = { e.sistema.informacion(j.ruta) }))
                if (android) add(Renglon("Desinstalar", "", "Android pide confirmación.", abrir = { e.sistema.desinstalar(j.ruta) }))
                if (e.deWidget(j)) add(Renglon("Widget de PXPlay", "", "Cómo se ve y qué parte pulsa Bisel para abrirlo.", abrir = ir(e, "widgetPs5", id)))
                add(Renglon("Ocultar", "", "Deja de verse en Bisel. El archivo no se toca.", abrir = { e.cambiar { copy(ocultos = ocultos + id) }; e.volver(); e.avisar("${j.titulo} oculto"); e.compartirPronto() }))
                if (e.deWidget(j)) add(Renglon("Quitar de Bisel", "", "El juego sigue en tu PS5 y en PXPlay.", verbo = "Quitar", abrir = { e.quitarPs5(j) }))
                else if (!android) add(Renglon("Archivo", j.ruta.substringAfterLast('/'), j.ruta))
            }
        }
    }

    /** Un juego que no arranca: lo que Bisel puede comprobar y lo que suele faltar. */
    private fun falta(e: Estado, id: String): List<Renglon> {
        val j = e.porId[id] ?: return emptyList()
        val i = e.emulador(j) ?: return emptyList()
        val hay = e.emuladores(j)
        val nombre = e.nombre(i)
        return buildList {
            add(Renglon("Reintentar", "", "Lo abre otra vez desde el principio.", principal = true, abrir = { e.jugar(j, true) }))
            if (hay.size > 1) add(Renglon("Jugar con", nombre, "Prueba con otro: puede que a ese no le falte nada.", cambiar = { d -> e.elegirEmulador(j, i.gira(d, hay)) }))
            val f = File(j.ruta)
            if (j.ruta.startsWith("/") && !f.exists()) add(Renglon("El archivo", "No está", j.ruta))
            else if (Requisitos.comprimido(j.consola, j.ruta)) add(Renglon("El archivo", "Comprimido", "Casi ningún emulador abre estos juegos dentro de un ${f.extension.uppercase()}. Descomprímelo en la misma carpeta."))
            Requisitos.de(j.consola)?.let { add(Renglon(it.nombre, if (it.siempre) "Imprescindible" else "Puede faltar", it.explicacion)) }
            e.primeraVuelta.nucleo(j.consola, i.paquete)?.let { add(Renglon("Núcleo de RetroArch", it, "Hay que descargarlo una vez, dentro de RetroArch.")) }
            e.app(i.paquete)?.let { a -> add(Renglon("Abrir $nombre", "", "Sin juego. Ahí se ponen la BIOS, las claves y los permisos, y suele decir qué falla.", verbo = "Abrir", abrir = { e.abrirApp(a) })) }
        }
    }

    private fun volumen(e: Estado) = Renglon("Volumen", "${e.volumen} %", repite = true, cambiar = { p -> e.ponerVolumen(e.volumen + p * 7) })

    /** El menú de Start: lo que se necesita sin salir de donde se está. */
    fun rapido(e: Estado): List<Renglon> = vestir("rapido", rapidos(e))

    /** El de cada pantalla que tenga la consola, por el camino que esa consola permita. */
    private fun brillos(e: Estado): List<Renglon> = buildList {
        val s = e.controles
        val dos = e.doble
        val arriba = Consola.brillo(s, false)
        val nombre = if (dos) "Brillo de arriba" else "Brillo"
        if (arriba != null) add(escala(e, nombre, arriba) { Consola.ponerBrillo(it, false) })
        else if (e.sistema.brillo.permitido) add(Renglon(nombre, "${e.brillo} %", repite = true, cambiar = { p -> e.ponerBrillo((e.brillo + p * 5).coerceIn(1, 100)) }))
        else add(Renglon(nombre, "Dar permiso", "Android tiene que dejar a Bisel cambiar ajustes del sistema.", verbo = "Abrir", abrir = { e.sistema.pedirAjustes() }))
        if (dos) {
            val abajo = Consola.brillo(s, true)
            if (abajo != null) add(escala(e, "Brillo de abajo", abajo) { Consola.ponerBrillo(it, true) })
            else add(Renglon("Brillo de abajo", if (e.ajustes.brilloSegunda == 0) "El suyo" else "${e.ajustes.brilloSegunda} %", "Mientras se vea Bisel en ella.", repite = true, cambiar = { p -> e.cambiar { copy(brilloSegunda = ((if (brilloSegunda == 0 && p < 0) 105 else brilloSegunda) + p * 5).coerceIn(0, 100)) } }))
        }
    }

    private fun rapidos(e: Estado): List<Renglon> = buildList {
        add(volumen(e))
        val c = controles(e).filter { it.cambiar != null }
        addAll(brillos(e))
        if (e.repartida) add(Renglon("Intercambiar pantallas", "", "También con Select.", verbo = "Cambiar", abrir = { e.cambiarPantallas() }))
        addAll(c.filter { it.titulo in listOf("Rendimiento", "Ventilador") })
        val hace = e.actividades.firstOrNull()
        add(Renglon("Actividad", hace?.detalle?.substringBefore(',')?.ifEmpty { "En marcha" } ?: e.actualizador.novedades.let { if (it > 0) "$it por actualizar" else "Nada" }, parte = hace?.parte, verbo = "Abrir", abrir = ir(e, "actividad")))
        add(Renglon("Avisos", e.avisos.size.toString(), verbo = "Abrir", abrir = ir(e, "avisos")))
        add(Renglon("Ajustes de Android", verbo = "Abrir", abrir = { e.sistema.abrir(Settings.ACTION_SETTINGS) }))
        if (Consola.disponible) add(Renglon("Suspender", verbo = "Suspender", abrir = { e.dormir() }))
    }

    /** Todo lo que hay en marcha, con su barra, y lo que está esperando a que alguien lo decida. */
    private fun actividad(e: Estado): List<Renglon> = buildList {
        e.actividades.filter { it.cosa != Cosa.DESCARGAS }.forEach { x ->
            val deDatos = x.cosa == Cosa.DATOS
            add(Renglon(x.titulo, x.detalle.ifEmpty { "En marcha" }, if (deDatos) e.biblioteca.avance?.detalle?.let { "Ahora, $it" } ?: "" else "", id = x.cosa.name, parte = x.parte, verbo = if (deDatos) "Parar" else null, abrir = if (deDatos) ({ e.biblioteca.parar(); e.avisar("Búsqueda parada. Sigue cuando quieras en Imágenes y datos") }) else null))
        }
        if (e.descargas.cola.isNotEmpty()) addAll(descargas(e))
        e.actualizador.enCola.forEach { (p, _) -> add(Renglon(e.actualizador.apps.firstOrNull { it.paquete == p }?.nombre ?: p, "En cola", id = "cola$p")) }
        val nuevas = e.actualizador.apps.filter { it.nueva }
        if (nuevas.isNotEmpty()) add(Renglon(if (nuevas.size == 1) "1 app por actualizar" else "${nuevas.size} apps por actualizar", "", nuevas.joinToString(", ") { it.nombre }, principal = true, verbo = "Ver", abrir = ir(e, "apps")))
        if (isEmpty()) add(Renglon("Bisel no está haciendo nada", "", "Aquí salen las descargas de RomM, la búsqueda de imágenes y las apps por actualizar."))
        add(Renglon("Avisos anteriores", e.avisos.size.toString(), abrir = ir(e, "avisos")))
    }

    /** Buscar lo que falta o parar lo que se está buscando, con su barra. */
    private fun buscarFaltan(e: Estado): Renglon {
        val a = e.biblioteca.avance?.takeIf { it.que != "RomM" }
        return if (a != null) Renglon("Parar la búsqueda", "${a.hecho} de ${a.total}", listOf("Ahora, ${a.detalle}.", a.quedan.let { if (it.isEmpty()) "" else "Quedan $it." }).joinToString(" ").trim(), id = "buscar", parte = a.parte, verbo = "Parar", abrir = { e.biblioteca.parar() })
        else Renglon("Buscar lo que falta", e.biblioteca.actividad ?: "", "Imágenes, descripción y datos de los juegos que no los tengan. Se guardan en la consola.", id = "buscar", verbo = "Buscar", abrir = { if (e.biblioteca.actividad == null) e.completarImagenes(Busqueda.FALTAN) })
    }

    private fun bisel(e: Estado): List<Renglon> = buildList {
        val b = e.bisel ?: return@buildList
        val p = b.ultima
        val bajando = e.actualizador.progreso?.takeIf { it.first == b.paquete }?.second
        if (b.nueva && p != null) {
            add(Renglon(if (bajando == null) "Actualizar a la ${p.version.removePrefix("v")}" else if (bajando >= 100) "Instalando" else "Descargando", bajando?.let { if (it < 100) "$it %" else "" } ?: Descargas.tamano(p.paquete.tamano), b.fallo?.replaceFirstChar { it.uppercase() } ?: "Bisel se cierra un momento y vuelve a abrirse. La primera vez, Android pide confirmación.", id = "actualizar", principal = true, parte = bajando?.let { it / 100f }, verbo = "Actualizar", abrir = { if (bajando == null) e.actualizarBisel() }))
            if (p.notas.isNotBlank()) add(Renglon("Qué trae", "", "", verbo = "Leer", abrir = { e.preguntar(Dialogo("Bisel ${p.version.removePrefix("v")}", e.resumir(p.notas.split("**En español**").let { if (Textos.ingles) it.first() else it.last() }), listOf("Cerrar" to {}, "Actualizar" to { e.actualizarBisel() }))) }))
        }
        add(Renglon("Buscar versión nueva", if (e.actualizador.buscando) "Buscando" else if (p != null && !b.nueva) "Al día" else "", b.fallo ?: "Bisel también mira solo cada pocas horas.", verbo = "Buscar", abrir = { e.buscarBisel(true) }))
        add(Renglon("Qué trae esta versión", BuildConfig.VERSION_NAME, "Código abierto, GPL-3.0. github.com/aguado2323-rgb/bisel", verbo = "Leer", abrir = { e.verNovedades() }))
    }

    // PC

    private fun comoFunciona(e: Estado) = e.preguntar(Dialogo("Cómo funciona", "Bisel no ejecuta juegos de PC: los abre en la app que sí lo hace.\n\n1. Instalas GameNative, DroidDeck o GameHub y, dentro de ella, tu juego de Steam.\n2. Aquí buscas ese juego por su nombre. Bisel guarda en ROMs/steam un archivo pequeño con el número que tiene en Steam.\n3. Al pulsar Jugar, le pasa ese número a la app y el juego arranca sin más menús.\n\nGameNative y DroidDeck también saben crear esos archivos: si exportas ahí tus juegos, aparecen solos.", listOf("Entendido" to {})))

    /** Una app que hace falta: abrirla si está, instalarla si Bisel sabe de dónde. */
    private fun deApps(e: Estado, vararg paquetes: String): List<Renglon> = paquetes.mapNotNull { p ->
        val puesta = e.apps.firstOrNull { com.bisel.nucleo.Emuladores.coincide(p, it.paquete) }
        val g = e.actualizador.apps.firstOrNull { com.bisel.nucleo.Emuladores.coincide(p, it.paquete) }
        if (puesta != null) Renglon(puesta.nombre, "Instalada", "", id = p, verbo = "Abrir", abrir = { e.abrirApp(puesta) })
        else g?.let { Renglon(it.nombre, "Instalar", "", id = p, verbo = "Instalar", abrir = ir(e, "app", it.paquete)) }
    }

    private fun pcLocal(e: Estado): List<Renglon> = buildList {
        val hay = e.emuladores("pc").filter { it.emulador.entrega != com.bisel.nucleo.Entrega.ENTRADA }
        add(Renglon("Buscar mis juegos", if (e.buscandoRed) "Buscando" else if (e.juegosPc.isEmpty()) "" else "${e.juegosPc.size}", "Los que exportan GameNative y DroidDeck, estén en la carpeta que estén.", verbo = "Buscar", principal = true, abrir = { e.buscarExportados() }))
        add(Renglon("Cómo exportarlos", "", "Se activa una vez en cada app y luego va solo.", verbo = "Leer", abrir = { comoExportar(e) }))
        add(Renglon("Añadir por nombre", "", "Búscalo por su nombre, como sale en Steam. Tiene que estar ya instalado dentro de GameNative, DroidDeck o GameHub.", id = "anadir", verbo = "Buscar", abrir = {
            if (hay.isNotEmpty()) buscarSteam(e) else e.preguntar(Dialogo("Primero, la app", "Los juegos de PC los ejecuta otra app, y aún no tienes ninguna. GameNative es libre y entra con tu cuenta de Steam.", listOf("Ahora no" to {}, "Instalar GameNative" to { e.ir(Vista.Lista("app", "app.gamenative")) })))
        }))
        val puesto = hay.firstOrNull { it.paquete == e.ajustes.emuladorConsola["pc"] } ?: hay.firstOrNull()
        if (puesto != null) add(Renglon("Abrirlos con", e.nombre(puesto), "Vale para todos. En cada juego se puede elegir otra.", cambiar = { d -> e.cambiar { copy(emuladorConsola = emuladorConsola + ("pc" to puesto.gira(d, hay).paquete)) } }))
        addAll(deApps(e, "app.gamenative", "com.droiddeck.launcher", "gamehub.lite*"))
    }

    private fun pcRemoto(e: Estado): List<Renglon> = buildList {
        add(Renglon("Buscar mi PC", if (e.buscandoRed) "Buscando" else "", "Encendido, en la misma red y con Sunshine, Apollo o Vibepollo.", principal = true, verbo = "Buscar", abrir = { e.buscarPc() }))
        e.ajustes.equipos.forEachIndexed { i, q -> if (!q.ps5) add(Renglon(q.nombre, e.vivos[q.direccion]?.estado?.nombre ?: q.direccion, "Traer sus juegos, encenderlo y cambiar sus datos.", id = "pc$i", abrir = ir(e, "equipo", i.toString()))) }
        val hay = com.bisel.nucleo.Emuladores.disponibles(e.catalogo, "pc", e.apps.map { it.paquete }).filter { it.emulador.entrega == com.bisel.nucleo.Entrega.ENTRADA }
        val puesto = e.cliente
        if (puesto != null) add(Renglon("Abrir los juegos con", e.nombre(puesto), if (hay.size > 1) "El PC tiene que estar emparejado en esa app." else "El PC tiene que estar emparejado en ella.", cambiar = { d -> e.cambiar { copy(emuladorConsola = emuladorConsola + (Estado.STREAMING to puesto.gira(d, hay).paquete)) } }))
        addAll(deApps(e, "com.butterpollo.client*", "com.limelight.noir*", "com.limelight").map { r -> Renglon(r.titulo, r.valor, "Ahí se empareja el PC, una sola vez.", id = r.id, verbo = r.verbo, abrir = r.abrir) })
        add(Renglon("Escribir su dirección", "", "Si no aparece al buscarlo, o si está en otra red.", abrir = { nuevoEquipo(e, false) }))
        if (e.cliente != null) add(Renglon("Traer los de ${e.nombre(e.cliente!!)}", "", "Sin contraseñas: con sus accesos directos o con lo que exporte.", id = "cliente", abrir = ir(e, "cliente")))
    }

    private fun descargas(e: Estado): List<Renglon> = e.descargas.prefijo.let { p -> e.descargas.cola.map { d ->
        Renglon(d.titulo, d.estado, listOf(Consolas.porId(d.consola)?.nombre ?: "", como(e, d)).filter { it.isNotEmpty() }.joinToString(". "), id = d.id,
            parte = d.parte, verbo = "Ver descarga", juego = e.porId.values.firstOrNull { it.remoto?.let { r -> "$p${r.id}" } == d.id }, abrir = { e.verDescarga(d.id) })
    } }.ifEmpty { listOf(Renglon("No hay descargas", "", "Lo que bajes de RomM o de una carpeta de red aparece aquí.")) }

    private fun como(e: Estado, d: Descarga): String = d.fallo ?: listOf(
        if (d.hecho > 0 && d.total > 0) "${Descargas.tamano(d.hecho)} de ${Descargas.tamano(d.total)}" else if (d.hecho > 0) "${Descargas.tamano(d.hecho)} bajados. El servidor no dice cuánto falta" else if (d.total > 0) Descargas.tamano(d.total) else "",
        if (d.fase == Descarga.Fase.EXTRAYENDO) "Sacando los archivos del paquete" else e.descargas.ritmo(d)
    ).filter { it.isNotEmpty() }.joinToString(". ")

    /** Una descarga por dentro: primero lo que toca hacer con ella, y aparte cancelarla. */
    private fun descarga(e: Estado, id: String): List<Renglon> {
        val d = e.descargas.de(id) ?: return listOf(Renglon("Ya está en la consola", "", "La descarga ha terminado.", id = "sigue", principal = true, verbo = "Volver", abrir = e::volver))
        return buildList {
            if (d.fallo == null) add(Renglon("Seguir descargando", d.estado, como(e, d), id = "sigue", parte = d.parte, principal = true, verbo = "Volver", abrir = e::volver))
            else {
                add(Renglon("Reintentar", d.estado, como(e, d), id = "sigue", principal = true, verbo = "Reintentar", abrir = { e.reintentar(d) }))
                if (d.causa == Descarga.Causa.CARPETA) add(Renglon("Carpetas de ROMs", "", "Comprueba que la tarjeta está puesta y que Bisel sigue usando esa carpeta.", verbo = "Abrir", abrir = ir(e, "biblioteca")))
            }
            add(Renglon(if (d.fallo == null) "Cancelar descarga" else "Quitar", "", if (d.seBorraria > 0) "Se borrarían los ${Descargas.tamano(d.seBorraria)} que ya están en la consola." else "No hay nada suyo guardado en la consola.", id = "quitar", verbo = if (d.fallo == null) "Cancelar" else "Quitar", abrir = { e.cancelarDescarga(d) }))
            if (e.descargas.cola.size > 1) add(Renglon("Todas las descargas", e.descargas.cola.size.toString(), "", verbo = "Abrir", abrir = ir(e, "descargas")))
        }
    }

    private fun avisos(e: Estado): List<Renglon> = e.avisos.map { a ->
        Renglon(a.texto, java.time.Instant.ofEpochMilli(a.cuando).atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("H:mm")), a.texto, id = a.cuando.toString(), verbo = "Ver", abrir = a.ver?.takeIf(e::sigueAhi)?.let { v -> { e.ir(v) } })
    }.ifEmpty { listOf(Renglon("Sin avisos")) }

    /** Por dónde ibas, para cuando lo retomes dentro de un mes. */
    private fun nota(e: Estado, id: String) = Renglon("Nota", e.ajustes.notas[id] ?: "Escribir", "Por dónde ibas o qué te falta. Se ve en la ficha del juego.", abrir = {
        e.escribir("Nota", "Por dónde ibas o qué te falta.", e.ajustes.notas[id] ?: "") { t -> e.cambiar { copy(notas = if (t.isEmpty()) notas - id else notas + (id to t)) } }
    })

    private fun guias(e: Estado, id: String): List<Renglon> {
        val j = e.porId[id] ?: return emptyList()
        // La que se está leyendo, la primera.
        val leidas = e.ajustes.lecturas.keys.toList()
        val lista = e.guiasDe(j).sortedByDescending { leidas.indexOf(it.path) }
        return buildList {
            lista.forEach { f -> val l = e.ajustes.lecturas[f.path]; add(Renglon(Guias.nombre(j, f), if (l == null) "Sin abrir" else "Página ${l.pagina + 1} de ${l.paginas}", f.name, principal = true, abrir = { e.leer(j, f) })) }
            if (lista.none { it.nameWithoutExtension == j.nombreArchivo }) add(Renglon("Buscar el manual", "", "En Nintendo, Internet Archive, tu RomM y, con cuenta, ScreenScraper.", abrir = { e.traerManual(j) }))
            add(Renglon("Buscar guías", "", "En GameFAQs, sin salir de Bisel. Al abrir una puedes leer solo el texto.", abrir = { e.buscarGuias(j) }))
            add(Renglon("Añadir una guía", "", "Un PDF o un archivo de texto que tengas en la consola.", abrir = { e.anadirGuia(j) }))
            if (lista.any { it.path.startsWith(Guias.propias(j).path) }) add(Renglon("Quitar una guía", abrir = ir(e, "quitarguia", id)))
        }
    }

    private fun ponme(e: Estado): List<Renglon> = buildList {
        val j = e.propuesta?.let { e.porId[it.id] }
        if (j != null) {
            e.paso(j).let { p -> add(Renglon(p.verbo, e.emulador(j)?.let(e::nombre) ?: "", principal = true, verbo = p.verbo, abrir = p.orden)) }
            add(Renglon("Otro", "", "También con X.", verbo = "Buscar otro", abrir = { e.otra() }))
            add(Renglon("Ver su ficha", abrir = { e.abrirFicha(j) }))
        }
        add(Renglon("Tengo", e.rato.nombre, cambiar = { p -> e.otra(r = e.rato.gira(p, Rato.entries)) }))
        add(Renglon("Me apetece", e.ganas.nombre, cambiar = { p -> e.otra(g = e.ganas.gira(p, Ganas.entries)) }))
        val sitios = listOf<String?>(null) + e.todas.filter { k -> k.juegos.any { it.remoto == null } }.map { it.id }
        add(Renglon("De", e.todas.firstOrNull { it.id == e.deCual }?.nombre ?: "Todas las consolas", cambiar = { p -> e.otra(de = (e.deCual?.takeIf { it in sitios }).gira(p, sitios)) }))
    }

    private fun partida(e: Estado, id: String): List<Renglon> {
        val j = e.porId[id] ?: return emptyList()
        val info = e.infoPartida?.takeIf { it.juego == id } ?: return listOf(Renglon("Mirando la partida"))
        if (info.cargando) return listOf(Renglon("Mirando la partida"))
        val copias = Renglon("Copias en la consola", info.copias.count { !it.danada }.toString(), "Lo que había antes de cada cambio. Bisel conserva las diez últimas de cada emulador.", abrir = ir(e, "copias", id))
        if (info.impedimento != null) return listOf(Renglon("No se puede sincronizar", "", info.impedimento), copias)
        val aviso = if (e.hayOtraPartida(j)) "En RomM hay otra partida más nueva que la que conoce esta consola. " else ""
        return listOf(
            Renglon("Traer de RomM", info.remota, verbo = "Traer", explicacion = aviso + "Sustituye la partida de esta consola. Antes guarda una copia. Cierra el emulador para que no la pise al salir.", abrir = { e.preguntar("¿Traer la partida de RomM?", "Sustituye la de esta consola. Antes se guarda una copia, que puedes recuperar en Copias.", "Traer") { e.moverPartida(j, Sincronia.Orden.BAJAR) } }),
            Renglon("Subir a RomM", "", aviso + "Guarda la partida de esta consola como la más reciente. RomM conserva las anteriores.", abrir = { e.moverPartida(j, Sincronia.Orden.SUBIR) }),
            copias,
            Renglon("Subir al terminar de jugar", siNo(e.ajustes.partidasSolas), "Vale para todos los juegos.", cambiar = { e.cambiar { copy(partidasSolas = !partidasSolas) } })
        )
    }

    private fun perfil(e: Estado, id: String): List<Renglon> {
        val j = e.porId[id] ?: return emptyList()
        val p = e.ajustes.perfiles[id] ?: Perfil()
        fun poner(n: Perfil) = e.cambiar { copy(perfiles = if (n == Perfil()) perfiles - id else perfiles + (id to n)) }
        return listOf(
            Renglon("Rendimiento", p.rendimiento?.let { Consola.rendimientos.getOrNull(it) } ?: "Sin cambios", cambiar = { d -> poner(p.copy(rendimiento = p.rendimiento.gira(d, listOf(null, 0, 1, 2)))) }),
            Renglon("Ventilador", p.ventilador?.let { Consola.ventiladores[it] } ?: "Sin cambios", cambiar = { d -> poner(p.copy(ventilador = p.ventilador.gira(d, listOf<Int?>(null) + Consola.ventiladores.keys))) }),
            Renglon("Usar en toda la consola", "", "Vale para los juegos de ${Consolas.porId(j.consola)?.nombre} que no tengan uno propio.", abrir = { e.cambiar { copy(perfiles = perfiles + ("consola:" + j.consola to p)) }; e.avisar("Guardado para ${Consolas.porId(j.consola)?.nombre}") })
        )
    }

    private fun guardarEstilo(e: Estado) = e.escribir("Nombre del estilo", "Se guarda en Bisel/estilos.", e.inicioEspecial.ifBlank { e.ajustes.tema.nombre }) { n ->
        if (n.isNotEmpty()) e.probar("Guardando", { escribirEstilo(e, n).getOrThrow(); "Guardado en Bisel/estilos" })
    }

    private fun escribirEstilo(e: Estado, nombre: String) = runCatching {
        val f = File(Biblioteca.publica, "estilos/${Romm.nombreSeguro(nombre)}.json")
        f.parentFile?.mkdirs()
        f.writeText(ArchivoBisel(ArchivoBisel.ESTILO, ajustes = e.ajustes.soloAspecto()).texto())
    }

    /** Una ruta como la diría una persona. */
    private fun lugar(ruta: String): String = when {
        ruta.startsWith("/storage/emulated/0") -> ("Memoria de la consola" + ruta.removePrefix("/storage/emulated/0")).replace("/", " › ")
        ruta.startsWith("/storage/") -> ("Tarjeta" + ruta.removePrefix("/storage/").substringAfter('/', "").let { if (it.isEmpty()) "" else "/$it" }).replace("/", " › ")
        else -> ruta
    }

    private fun quitarCarpeta(e: Estado, r: String) = e.preguntar("¿Quitar esta carpeta de Bisel?", "${lugar(r)}. Sus juegos dejarán de verse aquí. No se borra ningún archivo.", "Quitar de Bisel") { e.cambiar { copy(raices = raices - r) }; e.escanear() }

    // Asistente de configuración

    class Paso(val id: String, val titulo: String, val texto: String)

    fun pasos(e: Estado): List<Paso> = listOf(
        Paso("hola", "Hola", "Son cinco pasos cortos. Todo se puede cambiar después en Ajustes."),
        if (!e.acceso) Paso("juegos", "Tus juegos", "Bisel necesita acceso a los archivos para encontrar tus ROMs, sus carátulas y las partidas.")
        else Paso("juegos", "Tus juegos", "Elige la carpeta que contiene tus consolas. Cada subcarpeta (ps2, switch, 3ds) será una categoría."),
        Paso("usos", "Qué más usas", "Cada uno tiene su propia sección arriba. Bisel solo enseñará las que uses."),
        Paso("emuladores", "Tus emuladores", if (e.buscando) "Bisel está buscando tus juegos. Tus consolas irán saliendo aquí." else "Uno recomendado para cada consola que tienes. Bisel los baja de donde los publica cada proyecto."),
        Paso("fin", "Listo", resumenFinal(e) + "A abre lo elegido y Start, el menú rápido. Si mantienes Start, juegas sin pasar por la ficha. L1 y R1 cambian de sección." + if (e.segunda != null) " Select intercambia las dos pantallas." else "")
    )

    /** Las consolas que tienen juegos y nada con qué abrirlos. */
    private fun sinEmulador(e: Estado) = e.todas.filter { c -> c.id != Consolas.ANDROID && Consolas.porId(c.id) != null && e.emuladores(c.id).isEmpty() && e.primeraVuelta.loQueHaceFalta.none { it.id == c.id && it.resuelto } }

    /** Lo que ha quedado puesto. Solo lo que se sabe: si aún se están buscando los juegos, no se cuentan. */
    private fun resumenFinal(e: Estado): String {
        if (e.buscando) return ""
        val consolas = e.todas.count { it.id != Consolas.ANDROID && Consolas.porId(it.id) != null }
        val faltan = sinEmulador(e).size
        return listOf(
            if (e.cuantosLocales > 0) com.bisel.launcher.ui.cuantos(e.cuantosLocales) else "", e.biblioteca.romm.size.let { if (it > 0) "$it en RomM" else "" },
            if (consolas > 0) com.bisel.launcher.ui.cuantos(consolas, "consola") else "", if (faltan > 0) "$faltan sin emulador" else ""
        ).filter { it.isNotEmpty() }.joinToString("  ·  ").let { if (it.isEmpty()) "" else "$it\n" }
    }

    /** Lo que hace Start en cada paso, que es lo mismo que su primer botón. */
    fun verboDeSeguir(e: Estado, paso: Int): String = when { paso == 0 -> "Empezar"; paso == pasos(e).lastIndex -> "Entrar en Bisel"; porInstalarAqui(e, paso) -> instalarLos(e.primeraVuelta.porInstalar.size); else -> "Siguiente" }

    /** En el paso de los emuladores, mientras falte alguno, seguir es instalarlos. */
    private fun porInstalarAqui(e: Estado, paso: Int) = pasos(e).getOrNull(paso)?.id == "emuladores" && e.primeraVuelta.porInstalar.isNotEmpty()

    private fun instalarLos(n: Int) = if (n == 1) "Instalar el recomendado" else "Instalar los $n recomendados"

    private fun instalarLas(n: Int) = if (n == 1) "Instalar 1 app" else "Instalar $n apps"

    fun siguiente(e: Estado, paso: Int) {
        if (porInstalarAqui(e, paso)) return e.primeraVuelta.instalar()
        pasar(e, paso)
    }

    /** Al paso que viene, sin hacer lo de este. */
    private fun pasar(e: Estado, paso: Int) {
        if (pasos(e).getOrNull(paso)?.id == "usos") e.primeraVuelta.guardarUsos()
        if (paso + 1 < pasos(e).size) return e.raiz(Vista.Asistente(paso + 1))
        acabar(e)
    }

    private fun acabar(e: Estado) {
        e.cambiar { copy(asistenteHecho = true) }
        e.raiz(Vista.Inicio)
        if (e.ajustes.caratulasSolas) e.completarImagenes()
    }

    private val otrosBisel = setOf("com.bisel.launcher", "com.bisel.launcher.pruebas")

    /** Todo lo que Bisel sabe instalar, para marcarlo. En las listas de Obtainium, un número en vez del paquete es algo que solo se sigue. El primer renglón instala lo marcado. */
    private fun paraInstalar(e: Estado): List<Renglon> {
        val conJuegos = e.todas.map { it.id }.toSet() - Consolas.ANDROID
        val nombres = listOf("Para tus juegos", "Más emuladores", "Juegos de PC", "Streaming", "Utilidades", "De tu lista")
        val recomendadas = e.primeraVuelta.recomendadas(conJuegos)
        fun grupo(g: Gestionada) = when {
            g.paquete in recomendadas -> 0
            g.paquete in e.ajustes.importadas && g.consolas.isEmpty() && g.origen.grupo == null -> 5
            g.origen.grupo == "streaming" -> 3
            g.origen.grupo == "utilidad" -> 4
            g.origen.grupo == "pc" || g.consolas == listOf("pc") -> 2
            g.consolas.any { it in conJuegos } -> 0
            else -> 1
        }
        val n = e.marcadas.size
        val hacer = if (n > 0) Renglon(instalarLas(n), "", "Android te pedirá que confirmes cada una.", principal = true, id = "hacer", verbo = "Instalar", abrir = { e.instalarMarcadas() })
            else Renglon("Nada marcado", id = "hacer")
        return listOf(hacer) + e.actualizador.apps.filter { it.paquete != e.sistema.yo && it.paquete !in otrosBisel && '.' in it.paquete }.groupBy(::grupo).toSortedMap().flatMap { (n, l) ->
            l.sortedWith(compareBy({ it.paquete !in recomendadas }, { it.nombre.lowercase() })).mapIndexed { i, g ->
                val bajando = e.actualizador.progreso?.takeIf { it.first == g.paquete }?.second
                val libre = g.version == null && !e.actualizador.enMarcha(g.paquete)
                val para = g.consolas.sortedBy { it !in conJuegos }.mapNotNull { Consolas.porId(it)?.corto }.let { c -> c.take(5).joinToString(", ") + if (c.size > 5) "…" else "" }
                Renglon(
                    g.nombre, if (bajando != null) (if (bajando >= 100) "Instalando" else "$bajando %") else if (!libre && g.version == null) "En cola" else if (g.version != null) "Instalada" else siNo(g.paquete in e.porInstalar),
                    g.fallo?.replaceFirstChar { it.uppercase() } ?: listOfNotNull(
                        recomendadas[g.paquete]?.let { l -> "Recomendado para " + l.mapNotNull { Consolas.porId(it)?.corto }.let { c -> c.take(4).joinToString(", ") + if (c.size > 4) "…" else "" } },
                        g.origen.que ?: para.ifEmpty { null },
                        // Los que no están en el catálogo se instalan igual, pero Bisel no sabe pasarles un juego.
                        if (g.origen.grupo == "emulador") "Sus juegos se abren desde el propio emulador, no desde Bisel." else null,
                        g.origen.url.substringAfter("//").removePrefix("www.").trimEnd('/')
                    ).joinToString("\n"),
                    id = g.paquete, parte = bajando?.let { it / 100f }, verbo = if (!libre) null else if (g.paquete in e.porInstalar) "Quitar" else "Marcar",
                    cambiar = if (libre) { _ -> e.marcarParaInstalar(g.paquete) } else null
                ).apply { if (i == 0) this.grupo = nombres[n] }
            }
        }
    }

    private fun asistente(e: Estado, paso: Int): List<Renglon> {
        val a = e.ajustes
        val p = pasos(e).getOrNull(paso) ?: return emptyList()
        val v = e.primeraVuelta
        fun seguir(texto: String = verboDeSeguir(e, paso), luego: String = "", principal: Boolean = true) = Renglon(texto, "", luego, principal = principal, id = "seguir", abrir = { pasar(e, paso) })
        return when (p.id) {
            "hola" -> listOf(seguir(), Renglon("Saltar todo", "", abrir = { acabar(e) }), Renglon("Idioma", a.lengua.nombre, cambiar = { p -> e.cambiar { copy(lengua = lengua.gira(p, Lengua.entries)) }; e.ponerLengua(true) }))
            "juegos" -> {
                val conRomm = e.biblioteca.cuentas.romm != null
                val romm = Renglon("RomM", if (conRomm) e.biblioteca.actividad ?: "${e.biblioteca.romm.size} juegos" else "Conectar", "Si usas RomM, verás también los juegos que no has descargado, con sus carátulas.", verbo = "Abrir", abrir = ir(e, "romm"))
                if (!e.acceso) listOf(
                    Renglon("Dar permiso", "", if (Consola.disponible) "" else "En la pantalla de Android baja hasta el interruptor, púlsalo con A y vuelve con B.", principal = true, id = "hacer", abrir = { e.darAcceso() }),
                    romm, seguir("Ahora no", "Sin él no se ven tus ROMs. El inicio te lo volverá a ofrecer.", false)
                ) else if (a.raices.isEmpty()) listOf(
                    Renglon("Elegir carpeta", if (e.buscando) "Buscando" else "", "La que tiene dentro una carpeta por consola, en la memoria o en la tarjeta.", principal = true, id = "hacer", verbo = "Elegir", abrir = { e.elegirCarpetaDeRoms() }),
                    romm, if (conRomm) seguir() else seguir("Ahora no", "Se elige cuando quieras en Ajustes, Biblioteca.", false)
                ) else listOf(seguir()) + a.raices.map { r -> Renglon(lugar(r), "", verbo = "Quitar", abrir = { quitarCarpeta(e, r) }) } +
                    listOf(Renglon("Añadir otra", if (e.buscando) "Buscando" else com.bisel.launcher.ui.cuantos(e.cuantosLocales), abrir = { e.elegirCarpetaDeRoms() }), romm)
            }
            "usos" -> listOf(seguir(luego = "Se cambia después en Ajustes, Inicio y formato, Secciones.")) + PrimeraVez.USOS.map { (u, titulo, texto) -> Renglon(titulo, siNo(v.usa(u)), texto, id = u.name, cambiar = { v.cambiarUso(u) }) }
            "emuladores" -> {
                val faltan = v.porInstalar
                val enMarcha = e.actualizador.progreso != null
                (if (faltan.isNotEmpty()) listOf(
                    Renglon(instalarLos(faltan.size), "", faltan.joinToString(", ") { it.nombre } + ".\nAndroid te pedirá que confirmes cada una.", principal = true, id = "hacer", verbo = "Instalar", abrir = { v.instalar() }),
                    seguir("Ahora no", "Sin emulador, los juegos de esa consola se ven pero no se abren. Después, en Ajustes, Emuladores y apps.", false)
                ) else listOf(seguir(luego = if (enMarcha) "La instalación continúa mientras terminas." else ""))) + v.loQueHaceFalta.map { n -> renglonEmulador(e, n) } +
                    Renglon("Ver todos los emuladores y apps", "", "La lista entera, para marcar los que quieras.", verbo = "Abrir", abrir = ir(e, "instalar"))
            }
            else -> sinEmulador(e).let { faltan ->
                fun ir(id: String) = { e.raiz(Vista.Asistente(pasos(e).indexOfFirst { it.id == id }), -1) }
                listOfNotNull(
                    seguir(luego = if (e.actualizador.progreso != null) "La instalación continúa mientras terminas." else ""),
                    // Lo que falta se arregla volviendo a su paso, sin salir de aquí.
                    if (!e.buscando && e.cuantosLocales == 0 && e.biblioteca.romm.isEmpty()) Renglon("Aún no hay juegos", "", "Elige la carpeta de tus ROMs o conecta RomM.", verbo = "Elegir carpeta", abrir = ir("juegos")) else null,
                    if (faltan.isNotEmpty()) Renglon(if (faltan.size == 1) "1 consola sin emulador" else "${faltan.size} consolas sin emulador", "", faltan.joinToString(", ") { it.nombre }, verbo = "Ver emuladores", abrir = ir("emuladores")) else null,
                    Renglon("Usar Bisel como inicio", if (e.esInicio) "Puesto" else "Elegir", "El botón de inicio vuelve aquí. Después, en Ajustes, Sistema, Al encender.", abrir = { e.sistema.abrir(Settings.ACTION_HOME_SETTINGS) }),
                    Renglon("Tu estilo", a.conTema?.nombre ?: "", "Temas, colores y letra. También después, en Ajustes, Aspecto.", verbo = "Abrir", abrir = ir(e, "aspecto")),
                    Renglon("Logros y carátulas", "", "Cuentas opcionales, como RetroAchievements o SteamGridDB. También después, en Ajustes, Cuentas.", verbo = "Abrir", abrir = ir(e, "cuentas"))
                )
            }
        }
    }

    /** Una consola en el paso de los emuladores. Si falta el suyo, izquierda y derecha eligen otro o ninguno. */
    private fun renglonEmulador(e: Estado, n: PrimeraVez.Necesario): Renglon {
        val a = e.ajustes
        if (n.puesto != null) {
            val hay = e.emuladores(n.id).takeIf { n.esConsola }.orEmpty()
            val puesto = hay.firstOrNull { it.paquete == a.emuladorConsola[n.id] } ?: hay.firstOrNull()
            return Renglon(n.nombre, puesto?.let(e::nombre) ?: n.puesto, "Ya instalado.", id = n.id, cambiar = if (hay.size > 1 && puesto != null) { d -> e.cambiar { copy(emuladorConsola = emuladorConsola + (n.id to puesto.gira(d, hay).paquete)) } } else null)
        }
        val g = n.elegido ?: return Renglon(n.nombre, if (n.opciones.isEmpty()) "Falta emulador" else "Ninguno", if (n.opciones.isEmpty()) "Bisel no conoce ninguno que pueda instalar." else "", id = n.id, cambiar = if (n.opciones.isEmpty()) null else { d -> e.primeraVuelta.elegir(n, d) })
        val bajando = e.actualizador.progreso?.takeIf { it.first == g.paquete }?.second
        val valor = if (bajando != null) (if (bajando >= 100) "Instalando" else "$bajando %") else if (n.resuelto) "En cola" else g.nombre
        return Renglon(
            n.nombre, valor, g.fallo?.replaceFirstChar { it.uppercase() } ?: listOfNotNull(
                if (n.resuelto) g.nombre else if (g.paquete == n.recomendado) "Recomendado." else null,
                e.primeraVuelta.nucleo(n.id, g.paquete)?.let { "Dentro de RetroArch hay que descargar una vez su núcleo, $it." },
                if (g.origen.grupo == "emulador") "Sus juegos se abren desde el propio emulador, no desde Bisel." else null
            ).joinToString(" "),
            id = n.id, parte = bajando?.let { it / 100f }, cambiar = if (n.resuelto || n.opciones.isEmpty()) null else { d -> e.primeraVuelta.elegir(n, d) }
        )
    }
}
