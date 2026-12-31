package com.bisel.launcher.preferencias

import com.bisel.launcher.Ajustes
import kotlin.reflect.KProperty1

/**
 * De qué es cada ajuste. Todos están en una parte y solo en una (lo comprueba ParteTest): así un cambio despierta únicamente a
 * quien le toca. Las claves de las cuentas no están aquí: son de [Secretos].
 */
enum class Parte(/** Si al cambiar puede haber que volver a colocar el cursor en una lista de juegos o de consolas. */ val mueveListas: Boolean, private vararg val campos: KProperty1<Ajustes, *>) {
    PINTURA(
        false, Ajustes::oscuro, Ajustes::acento, Ajustes::acentoPropio, Ajustes::tono, Ajustes::fondo, Ajustes::esquinas, Ajustes::seleccion, Ajustes::seleccionPaleta, Ajustes::seleccionPropia,
        Ajustes::marca, Ajustes::grosor, Ajustes::aumento, Ajustes::atenuar, Ajustes::lamina, Ajustes::sinTema, Ajustes::titulares, Ajustes::tipografia, Ajustes::trazo,
        Ajustes::fondoAnimado, Ajustes::fondoVelo, Ajustes::fondoDesenfoque, Ajustes::fondoLugar, Ajustes::fondoPequena, Ajustes::fondoArriba, Ajustes::fondoAbajo,
        Ajustes::fotoAparatos, Ajustes::fondoConsolas, Ajustes::sinHero, Ajustes::encuadre, Ajustes::encuadres, Ajustes::logoSitio, Ajustes::logoTamano, Ajustes::logoPlaca, Ajustes::logoDatos,
        Ajustes::consolaTamano, Ajustes::consolaLogo, Ajustes::caratulaTamano, Ajustes::franja, Ajustes::dibujo, Ajustes::pistas, Ajustes::pistasSiempre,
        Ajustes::reloj, Ajustes::bateria, Ajustes::wifi, Ajustes::bluetooth, Ajustes::datosFicha, Ajustes::lineasResumen
    ),
    MOVIMIENTO(false, Ajustes::transicion, Ajustes::cambioArte, Ajustes::ritmo, Ajustes::profundidad, Ajustes::reducido),
    SONIDO(false, Ajustes::volumenInterfaz, Ajustes::vibracion, Ajustes::intensidad, Ajustes::vibrarAlNavegar),
    /** Qué imagen se enseña de cada cosa: puede haber que buscar las que falten. */
    IMAGENES(true, Ajustes::logosPanorama, Ajustes::abajo, Ajustes::imagenJuegos, Ajustes::imagenConsolas, Ajustes::logos),
    DISTRIBUCION(
        true, Ajustes::porFormatoUna, Ajustes::portadaUna, Ajustes::opcionesUna, Ajustes::individual, Ajustes::tema, Ajustes::letra, Ajustes::interfaz, Ajustes::interfazChica, Ajustes::columnasJuegos, Ajustes::filasJuegos, Ajustes::columnasConsolas, Ajustes::consolasEn, Ajustes::filasConsolas,
        Ajustes::desplazamiento, Ajustes::forma, Ajustes::titulosVisibles, Ajustes::rejillaConsola, Ajustes::vistaJuegos, Ajustes::secciones, Ajustes::vistaConsola,
        Ajustes::ocultas, Ajustes::ordenCategorias, Ajustes::ordenJuegos, Ajustes::pestanasOcultas, Ajustes::nombresBarra, Ajustes::filasInicio, Ajustes::filtros, Ajustes::caratulasGrandes
    ),
    PANTALLAS(true, Ajustes::dosPantallas, Ajustes::menuEntero, Ajustes::intercambiar),
    CONTROLES(true, Ajustes::botonesCambiados, Ajustes::escribirMovil, Ajustes::jugarDirecto, Ajustes::botonAyn),
    /** De dónde salen los juegos y cuáles cuentan como tales. */
    BIBLIOTECA(true, Ajustes::raices, Ajustes::juegosAndroid, Ajustes::appsOcultas, Ajustes::rommSinDescargar, Ajustes::juegosPs5),
    /** Lo que el usuario ha hecho con cada juego. */
    JUEGOS(true, Ajustes::favoritos, Ajustes::historial, Ajustes::titulos, Ajustes::ocultos, Ajustes::notas),
    LECTURAS(false, Ajustes::lecturas),
    BUSQUEDAS(false, Ajustes::busquedas),
    /** Con qué y cómo se abre cada juego. */
    ABRIR(true, Ajustes::emuladorConsola, Ajustes::emuladorJuego, Ajustes::destinoJuego, Ajustes::perfiles, Ajustes::panelJuego, Ajustes::botonEncima, Ajustes::botonEncimaSitio, Ajustes::panelesEncima, Ajustes::sinBotonEncima),
    /** A quién se le piden las imágenes y los datos, y en qué idioma y edición. */
    FUENTES(true, Ajustes::fuentes, Ajustes::fuentesApagadas, Ajustes::regiones, Ajustes::idioma, Ajustes::buscarTexto, Ajustes::caratulasSolas),
    LENGUA(true, Ajustes::lengua),
    PARTIDAS(true, Ajustes::compartir, Ajustes::partidasSolas, Ajustes::partidas, Ajustes::carpetaPartidas, Ajustes::protegidas),
    APPS(true, Ajustes::espera, Ajustes::avisarNovedades, Ajustes::fijadas, Ajustes::instaladas, Ajustes::importadas, Ajustes::listaUrl),
    AVISOS(false, Ajustes::mosca, Ajustes::moscaCosas),
    /** Los datos que se dibujan encima del juego. */
    ENCIMA(
        false, Ajustes::encima, Ajustes::encimaDatos, Ajustes::encimaGrafica, Ajustes::encimaRincon, Ajustes::encimaTamano, Ajustes::encimaPlaca, Ajustes::encimaSitio, Ajustes::encimaOtra, Ajustes::encimaTocable
    ),
    EQUIPOS(true, Ajustes::equipos),
    ARRANQUE(true, Ajustes::bienvenida, Ajustes::asistenteHecho);

    val nombres: List<String> get() = campos.map { it.name }

    fun distinta(a: Ajustes, b: Ajustes): Boolean = campos.any { it.get(a) != it.get(b) }
}
