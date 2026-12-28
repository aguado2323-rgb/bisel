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

internal fun Ajustes.visible(dos: Boolean): Ajustes {
    if (dos) return this
    val p = individual ?: perfil()
    return conPerfil(if (p.tema == Tema.TIPOGRAFICO) p.copy(tema = Tema.ESCAPARATE) else p)
}

internal fun Ajustes.editarVista(dos: Boolean, f: Ajustes.() -> Ajustes): Ajustes {
    val actual = visible(dos)
    val nuevo = actual.f()
    if (dos) {
        val una = if (individual == null && nuevo.perfil() != perfil()) perfil() else individual
        return nuevo.copy(individual = una, logosPanorama = logosPanorama, portadaUna = portadaUna, porFormatoUna = porFormatoUna)
    }
    val guardado = if (actual.perfil() == nuevo.perfil()) nuevo.individual else nuevo.perfil()
    return nuevo.conPerfil(perfil()).copy(individual = guardado)
}
