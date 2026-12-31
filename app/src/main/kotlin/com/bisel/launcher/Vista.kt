package com.bisel.launcher

import com.bisel.nucleo.Arte
import java.io.File

enum class Pestana(val nombre: String) { JUGANDO("Jugando"), JUEGOS("Juegos"), PC("PC"), STREAMING("Streaming"), PS5("PS5"), APPS("Apps"), BUSCAR("Buscar"), TIEMPO("Mi tiempo"), AJUSTES("Ajustes") }

/** Elegir un archivo o una carpeta con el explorador de Bisel. */
class Exploracion(val titulo: String, val explicacion: String, /** Vacío: se elige una carpeta. */ val extensiones: Set<String>, val alElegir: (File) -> Unit)

sealed interface Vista {
    data object Inicio : Vista
    data class Carpeta(val categoria: String) : Vista
    data class Ficha(val juego: String) : Vista
    data class Logros(val juego: String) : Vista

    /** Elegir las imágenes de un juego o de una consola. */
    data class Imagenes(val id: String, val deConsola: Boolean, val arte: Arte) : Vista
    /** El lector de manuales y guías. Lo que se lee está en [Estado.leyendo]. */
    data class Leer(val juego: String) : Vista
    /** Buscar una guía en la web. La página está en [Estado.navegando]. */
    data class Navegar(val juego: String) : Vista
    /** Todo lo que se sabe de un juego, con su descripción entera. */
    data class Info(val juego: String) : Vista
    data object Pc : Vista
    /** Juegos que corren en otro PC. */
    data object Streaming : Vista
    data object Ps5 : Vista
    data object Apps : Vista
    data object Buscar : Vista
    /** Cuánto se juega y a qué. */
    data object MiTiempo : Vista
    data object Escribir : Vista

    /** Una lista de opciones. Todas las páginas de ajustes y los menús son de este tipo. */
    data class Lista(val id: String, val dato: String = "") : Vista
    data class Asistente(val paso: Int) : Vista
}

/** PC, Streaming y PS5 se ven igual: sus juegos, sus aparatos y sus apps. */
val Vista.deAparatos: Boolean get() = this == Vista.Pc || this == Vista.Streaming || this == Vista.Ps5
