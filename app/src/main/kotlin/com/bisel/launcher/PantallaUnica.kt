package com.bisel.launcher

import kotlinx.serialization.Serializable
import com.bisel.nucleo.Desplazamiento
import com.bisel.nucleo.FilaInicio

@Serializable
data class PerfilUna(
    val tema: Tema = Tema.ESCAPARATE,
    val columnasJuegos: Int = 0,
    val filasJuegos: Int = 0,
    val columnasConsolas: Int = 0,
    val consolasEn: Colocacion = Colocacion.AUTOMATICA,
    val filasConsolas: Int = 0,
    val desplazamiento: Desplazamiento = Desplazamiento.VERTICAL,
    val rejillaConsola: Map<String, List<Int>> = emptyMap(),
    val vistaJuegos: VistaJuegos = VistaJuegos.CUADRICULA,
    val vistaConsola: Map<String, VistaJuegos> = emptyMap(),
    val filasInicio: Set<FilaInicio> = setOf(FilaInicio.FAVORITOS, FilaInicio.EMPEZAR),
)

internal fun Ajustes.perfil() = PerfilUna(tema, columnasJuegos, filasJuegos, columnasConsolas, consolasEn, filasConsolas, desplazamiento, rejillaConsola, vistaJuegos, vistaConsola, filasInicio)
internal fun Ajustes.conPerfil(p: PerfilUna) = copy(tema = p.tema, columnasJuegos = p.columnasJuegos, filasJuegos = p.filasJuegos, columnasConsolas = p.columnasConsolas, consolasEn = p.consolasEn, filasConsolas = p.filasConsolas, desplazamiento = p.desplazamiento, rejillaConsola = p.rejillaConsola, vistaJuegos = p.vistaJuegos, vistaConsola = p.vistaConsola, filasInicio = p.filasInicio)

/** Cómo se dice de qué consola es un juego. */
enum class MarcaConsola(val nombre: String) { LOGO("Logo"), NOMBRE("Nombre"), ICONO("Icono") }

/** El logo del juego y el de su consola en un formato, y lo que miden en tanto por ciento. */
@Serializable
data class LogosUna(
    /** El logo del juego en lugar de su nombre, si lo tiene. */
    val juego: Boolean = false,
    val juegoTamano: Int = 100,
    /** Nulo: como lo trae el formato. */
    val consola: MarcaConsola? = null,
    val consolaTamano: Int = 100
) {
    fun enOrden() = copy(juegoTamano = juegoTamano.coerceIn(Ajustes.LOGO), consolaTamano = consolaTamano.coerceIn(Ajustes.LOGO))
}

/** Lo que se puede cambiar en cada formato de una pantalla. De serie, como los dibuja Bisel. */
@Serializable
data class OpcionesUna(
    /** Signature e Inmersivo: el botón que dice lo que hace A. */
    val boton: Boolean = true,
    /** Signature: el alto de la fila de abajo, en tanto por ciento. Lo que crece se lo quita al juego en grande. */
    val fila: Int = 100,
    /** Inmersivo: el alto de la tira de juegos y cuánto se oscurece el fondo donde va el texto. */
    val tira: Int = 100,
    val sombra: Int = 100,
    /** Carrusel: cuántas carátulas se ven a cada lado y lo que miden. */
    val lados: Int = 3,
    val ladosTamano: Int = 80,
    /** Estantería: cuántas filas se ven a la vez, o 0 en automático, y si la primera es la de seguir jugando. */
    val estantes: Int = 0,
    val estanteReciente: Boolean = true,
    /** Índice: juegos a la vista en cada columna, sus carátulas y la ficha de la derecha. */
    val renglones: Int = 8,
    val miniaturas: Boolean = true,
    val ficha: Boolean = true,
    /** Los de Signature y los de Inmersivo van aparte: ni el sitio ni el tamaño son los mismos. */
    val logosSignature: LogosUna = LogosUna(),
    val logosInmersivo: LogosUna = LogosUna()
) {
    /** Los de ese formato, o nulo si no los enseña. */
    fun logos(formato: String): LogosUna? = when (formato) { "Signature" -> logosSignature; "Inmersivo" -> logosInmersivo; else -> null }

    fun conLogos(formato: String, f: LogosUna.() -> LogosUna) = when (formato) { "Signature" -> copy(logosSignature = logosSignature.f()); "Inmersivo" -> copy(logosInmersivo = logosInmersivo.f()); else -> this }

    /** Signature pone la consola con su logo en la esquina; Inmersivo, con su nombre en el centro. */
    fun consola(formato: String): MarcaConsola? = logos(formato)?.let { it.consola ?: if (formato == "Signature") MarcaConsola.LOGO else MarcaConsola.NOMBRE }

    /** Un archivo de otra persona puede traer cualquier número. */
    fun enOrden() = copy(fila = fila.coerceIn(FILA), tira = tira.coerceIn(TIRA), sombra = sombra.coerceIn(SOMBRA), lados = lados.coerceIn(LADOS), ladosTamano = ladosTamano.coerceIn(LADOS_TAMANO), estantes = estantes.coerceIn(ESTANTES), renglones = renglones.coerceIn(RENGLONES), logosSignature = logosSignature.enOrden(), logosInmersivo = logosInmersivo.enOrden())

    /** Las de ese formato, como de serie. Las de los demás no se tocan. */
    fun deSerie(formato: String): OpcionesUna = OpcionesUna().let { s ->
        when (formato) {
            "Signature" -> copy(boton = s.boton, fila = s.fila, logosSignature = s.logosSignature)
            "Inmersivo" -> copy(boton = s.boton, tira = s.tira, sombra = s.sombra, logosInmersivo = s.logosInmersivo)
            "Carrusel" -> copy(lados = s.lados, ladosTamano = s.ladosTamano)
            "Estantería" -> copy(estantes = s.estantes, estanteReciente = s.estanteReciente)
            "Índice" -> copy(renglones = s.renglones, miniaturas = s.miniaturas, ficha = s.ficha)
            else -> this
        }
    }

    companion object {
        val FILA = 70..130
        val TIRA = 70..150
        val SOMBRA = 50..100
        val LADOS = 1..4
        val LADOS_TAMANO = 50..100
        val ESTANTES = 0..4
        val RENGLONES = 5..12
    }
}

/** La imagen que llena la pantalla de abajo con el menú entero arriba. */
enum class ImagenAbajo(val nombre: String, val lema: String) {
    HERO("Imagen ancha", "La imagen ancha del juego, a toda la pantalla."), CARATULA("Carátula", "Entera, con el título y los datos al lado."), CAPTURA("Captura", "Una pantalla del juego. Si no hay, su imagen ancha.")
}

enum class TituloAbajo(val nombre: String) { LOGO("Logo"), NOMBRE("Nombre"), NADA("Nada") }

/** Lo que enseña del juego o de la consola la pantalla de abajo con el menú entero arriba. */
@Serializable
data class AbajoUna(
    val imagen: ImagenAbajo = ImagenAbajo.HERO,
    val titulo: TituloAbajo = TituloAbajo.LOGO,
    val logoTamano: Int = 100,
    val datos: Set<DatoFicha> = setOf(DatoFicha.DESCRIPCION, DatoFicha.JUGADO, DatoFicha.ULTIMA, DatoFicha.ANO, DatoFicha.EDITORA, DatoFicha.GENERO),
    /** Renglones de la descripción. */
    val renglones: Int = 3
) {
    fun enOrden() = copy(logoTamano = logoTamano.coerceIn(Ajustes.LOGO), renglones = renglones.coerceIn(RENGLONES))

    companion object { val RENGLONES = 1..8 }
}

/** Los formatos que solo hay con una pantalla. Se guardan por su nombre, en español. */
internal val FORMATOS_UNA = linkedMapOf(
    "Carrusel" to "Carátulas alrededor de la selección.", "Inmersivo" to "Fondo a pantalla completa y una tira de juegos.", "Estantería" to "Una fila por plataforma.",
    "Índice" to "Consolas, títulos y ficha en tres columnas.", "Signature" to "El juego en grande y una fila para seguir jugando."
)

/** Los que reparten los juegos como Vitrina: una consola y, aparte, sus juegos. Los demás van sobre Escaparate. */
private val SOBRE_VITRINA = setOf("Índice", "Carrusel", "Inmersivo")

private val TEMAS_UNA = Tema.entries - Tema.TIPOGRAFICO

/** Todos los que se pueden elegir con una pantalla. */
internal val TODOS_UNA = FORMATOS_UNA.keys.toList() + TEMAS_UNA.map { it.nombre }

/** El formato propio de una pantalla que se está viendo, o vacío si es uno de los de siempre. */
internal fun Ajustes.formatoEspecial(dos: Boolean): String =
    portadaUna.takeIf { !dos && it in FORMATOS_UNA && tema == if (it in SOBRE_VITRINA) Tema.VITRINA else Tema.ESCAPARATE } ?: ""

/** El formato que se ve con una pantalla. Con dos y sin nada propio de una, ninguno. */
private val Ajustes.formatoVisto: String get() = individual?.let { conPerfil(it).formatoEspecial(false) }.orEmpty()

/** La pantalla de abajo acompaña al menú con logos. */
private val Ajustes.logosAbajo: Boolean get() = dosPantallas && menuEntero && abajo.titulo == TituloAbajo.LOGO

/** El formato que se ve, o la pantalla que lo acompaña, enseña el logo de los juegos en lugar de su nombre. */
internal val Ajustes.logoEnFormato: Boolean get() = logosAbajo || opcionesUna.logos(formatoVisto)?.juego == true

/** Alguna parte de Bisel enseña el logo de las consolas. */
internal val Ajustes.conLogosDeConsola: Boolean get() = imagenConsolas.conLogo || logos || logosAbajo || opcionesUna.consola(formatoVisto) == MarcaConsola.LOGO

/** Pasa a otro formato de una pantalla. Lo de este se guarda, y el nuevo vuelve como se dejó. */
internal fun Ajustes.conFormatoUna(nuevo: String): Ajustes {
    val base = if (nuevo in SOBRE_VITRINA) Tema.VITRINA else TEMAS_UNA.find { it.nombre == nuevo } ?: Tema.ESCAPARATE
    val guardados = porFormatoUna + (formatoEspecial(false).ifEmpty { tema.nombre } to perfil())
    val destino = guardados[nuevo] ?: PerfilUna(tema = base, filasInicio = filasInicio)
    return conPerfil(destino.copy(tema = base)).copy(porFormatoUna = guardados, portadaUna = if (nuevo in FORMATOS_UNA) nuevo else "")
}

/** Un formato de los que se eligen con dos pantallas: de los que reparten arte y listas, o de los de una, con el menú entero arriba. */
internal data class FormatoDoble(val nombre: String, val lema: String, val menuEntero: Boolean)

internal val TODOS_DOBLE = Tema.entries.map { FormatoDoble(it.nombre, it.lema, false) } +
    (listOf("Signature") + (TODOS_UNA - "Signature")).map { n -> FormatoDoble(n, FORMATOS_UNA[n] ?: Tema.entries.first { it.nombre == n }.lema, true) }

/** El que está puesto con dos pantallas. */
internal val Ajustes.formatoDoble: FormatoDoble get() {
    val nombre = if (menuEntero) visible(false).let { u -> u.formatoEspecial(false).ifEmpty { u.tema.nombre } } else tema.nombre
    return TODOS_DOBLE.first { it.nombre == nombre && it.menuEntero == menuEntero }
}

/** Pone uno de [TODOS_DOBLE]. Parte de los ajustes guardados y solo toca los de su lado: los del otro se quedan como estaban. */
internal fun Ajustes.conFormatoDoble(f: FormatoDoble): Ajustes =
    (if (f.menuEntero) editarVista(false) { conFormatoUna(f.nombre) } else editarVista(true) { copy(tema = Tema.entries.first { it.nombre == f.nombre }) }).copy(menuEntero = f.menuEntero)

/** Cambia el reparto. Si arriba fuera a verse el mismo tema que ya hay, parecería que solo se cambian las pantallas de sitio: se pone uno de los de una. */
internal fun Ajustes.conMenuEntero(si: Boolean): Ajustes {
    val una = visible(false)
    if (!si || una.formatoEspecial(false).isNotEmpty() || una.tema != tema) return copy(menuEntero = si)
    return conFormatoDoble(TODOS_DOBLE.first { it.menuEntero })
}

/** Los ajustes tal como los ve ese modo de pantalla. Con una, [Ajustes.individual] lleva siempre lo que se está viendo, aunque aún se herede de la otra. */
internal fun Ajustes.visible(dos: Boolean): Ajustes {
    if (dos) return this
    val p = (individual ?: perfil()).let { if (it.tema == Tema.TIPOGRAFICO) it.copy(tema = Tema.ESCAPARATE) else it }
    return conPerfil(p).copy(individual = p)
}

internal fun Ajustes.editarVista(dos: Boolean, f: Ajustes.() -> Ajustes): Ajustes {
    val actual = visible(dos)
    val nuevo = actual.f()
    if (dos) {
        val una = if (individual == null && nuevo.perfil() != perfil()) perfil() else individual
        return nuevo.copy(individual = una, logosPanorama = logosPanorama, portadaUna = portadaUna, porFormatoUna = porFormatoUna, opcionesUna = opcionesUna)
    }
    return nuevo.conPerfil(perfil()).copy(individual = if (actual.perfil() == nuevo.perfil()) individual else nuevo.perfil())
}
