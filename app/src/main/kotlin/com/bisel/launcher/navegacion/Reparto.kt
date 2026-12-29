package com.bisel.launcher.navegacion

import com.bisel.nucleo.Destino

/** Lo que enseña una pantalla. */
enum class Papel {
    /** La única que hay, o la grande en Ajustes: lleva todo. */ TODO,
    /** Donde se elige. */ LISTAS,
    /** El arte y los datos de lo elegido. */ ARTE,
    /** Qué se puede cambiar en lo que se está ajustando en la otra, y cómo queda. */ MUESTRA,
    /** Los pasos que se están dando en otra app. */ PASOS,
    /** El arte y los datos, con el menú entero en la otra. */ COMPANIA,
    /** Nada: Bisel no se ve en ella. */ NINGUNO
}

/** Qué va en cada pantalla ahora mismo. No sabe por dónde se va navegando, ni la navegación sabe dónde se dibuja. */
data class Reparto(
    /** La segunda pantalla, si la hay. */ val segunda: Int?,
    /** Se quieren usar las dos. */ val dos: Boolean,
    /** Las listas, en la grande. */ val cambiadas: Boolean,
    /** Dónde se está jugando. */ val juego: Int? = null,
    /** Se está en Ajustes, que con dos pantallas se ven en la grande. */ val ajustes: Boolean = false,
    /** Hay pasos que seguir en otra app. */ val pasos: Boolean = false,
    /** La grande lleva el menú entero, como si fuera la única, y la otra acompaña con el arte. */ val menuEntero: Boolean = false
) {
    val doble: Boolean get() = segunda != null && dos

    /** Con un juego en marcha se vuelve al reparto de siempre: en la que queda libre va lo que se maneja. */
    private val entero: Boolean get() = doble && menuEntero && juego == null

    /** Las listas están en la pantalla pequeña. Con las pantallas cambiadas hay casi el doble de ancho. */
    val chica: Boolean get() = doble && !entero && if (juego != null) juego == PRINCIPAL else !cambiadas

    fun papel(pantalla: Int, principal: Boolean): Papel = when {
        // Con un juego en la otra pantalla, en esta va lo que se maneja.
        juego != null && doble && juego != pantalla -> Papel.LISTAS
        pasos && doble && pantalla != PRINCIPAL -> Papel.PASOS
        !doble -> if (principal) Papel.TODO else Papel.NINGUNO
        entero -> if (principal) Papel.TODO else if (ajustes) Papel.MUESTRA else Papel.COMPANIA
        ajustes -> if (principal) Papel.TODO else Papel.MUESTRA
        principal != cambiadas -> Papel.ARTE
        else -> Papel.LISTAS
    }

    /** Avisos y preguntas salen donde se elige; si se está jugando, en la que queda libre. */
    fun avisa(pantalla: Int, principal: Boolean): Boolean = if (!doble) principal else if (juego != null) juego != pantalla else if (ajustes || entero) principal else principal == cambiadas

    /** El menú rápido, siempre en la grande, estén donde estén las listas. */
    fun conMenu(pantalla: Int, principal: Boolean): Boolean = if (doble && juego == null) principal else avisa(pantalla, principal)

    /** Dónde se abre algo. Si esa pantalla no está, en la principal. */
    fun pantallaDe(d: Destino): Int = if (d == Destino.ABAJO) segunda ?: PRINCIPAL else PRINCIPAL

    /** La que no es donde se juega. Nulo si no hay otra. */
    val libre: Int? get() = if (juego == null) null else if (juego == PRINCIPAL) segunda else PRINCIPAL

    enum class Cambio { UNA_SOLA, MUEVE_EL_JUEGO, JUEGO_FIJO, APAGADA, MENU_ARRIBA, CAMBIA }

    /** Lo que pasa al pedir que cambien de sitio. */
    fun alCambiar(mueveJuegos: Boolean): Cambio = when {
        segunda == null -> Cambio.UNA_SOLA
        juego != null -> if (mueveJuegos) Cambio.MUEVE_EL_JUEGO else Cambio.JUEGO_FIJO
        !dos -> Cambio.APAGADA
        // El menú va siempre arriba: no hay nada que cambiar de sitio.
        entero -> Cambio.MENU_ARRIBA
        else -> Cambio.CAMBIA
    }

    companion object { /** La de Android de siempre. */ const val PRINCIPAL = 0 }
}
