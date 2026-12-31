package com.bisel.launcher.navegacion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bisel.nucleo.Tecleo

/**
 * Un campo que se está rellenando. Lo escrito vive solo aquí: no pasa por la búsqueda, y al salir se tira junto con lo
 * que se iba a hacer con ello.
 */
class Escritura(val titulo: String, val explicacion: String, val secreto: Boolean, /** Quita los espacios de los lados. En una contraseña también cuentan. */ private val recorta: Boolean, valor: String, alTerminar: (String) -> Unit) {
    var texto by mutableStateOf(valor)
        private set
    private var alTerminar: ((String) -> Unit)? = alTerminar

    /** Falso si no cabe: medio valor sería otro valor. */
    fun anadir(t: String): Boolean { texto = Tecleo.anadir(texto, t, Tecleo.CAMPO) ?: return false; return true }
    fun borrar() { texto = Tecleo.borrar(texto) }

    /** Lo que llega entero desde el móvil. */
    fun poner(t: String): Boolean { texto = Tecleo.anadir("", t, Tecleo.CAMPO) ?: return false; return true }

    /** Lo que hay que hacer con lo escrito. Se entrega una sola vez, y después aquí ya no queda nada. */
    fun entregar(): (() -> Unit)? {
        val f = alTerminar ?: return null
        val valor = if (recorta) texto.trim() else texto
        cerrar()
        return { f(valor) }
    }

    fun cerrar() { alTerminar = null; texto = "" }
}

/** Lo que se escribe con el teclado de Bisel, con uno de verdad o desde el móvil: la búsqueda o un campo, nunca los dos. */
class Texto(private val noCabe: (String) -> Unit) {
    /** Lo que se busca. Rellenar un campo no lo toca. */
    var busqueda by mutableStateOf("")
        private set
    var campo by mutableStateOf<Escritura?>(null)
        private set
    /** Cómo se llama el último campo y para qué es: mientras su vista se va, se sigue leyendo. */
    var rotulo by mutableStateOf("" to "")
        private set
    /** 0, letras; 1, una mayúscula; 2, signos. */
    var teclado by mutableStateOf(0)
        private set

    fun abrir(e: Escritura) { cerrar(); campo = e; rotulo = e.titulo to e.explicacion; teclado = 0 }

    /** Se tira lo escrito y lo que se iba a hacer con ello. */
    fun cerrar() { campo?.cerrar(); campo = null }

    fun teclear(t: String) {
        campo?.let { if (!it.anadir(t)) noCabe("No cabe entero, así que no se ha escrito nada"); return }
        val todo = busqueda + Tecleo.limpio(t)
        busqueda = Tecleo.principio(todo, Tecleo.BUSQUEDA)
        if (busqueda.length < todo.length) noCabe("La búsqueda no admite más letras")
    }

    /** Una búsqueda de antes, entera. */
    fun buscar(t: String) { busqueda = Tecleo.principio(Tecleo.limpio(t), Tecleo.BUSQUEDA) }

    fun borrar() { campo?.borrar() ?: run { busqueda = Tecleo.borrar(busqueda) } }

    fun mayusculas() { teclado = if (teclado == 1) 0 else 1 }
    fun signos() { teclado = if (teclado == 2) 0 else 2 }
    /** Una letra del teclado de Bisel. La mayúscula vale para una. */
    fun letra(t: String) { teclear(t); if (teclado == 1) teclado = 0 }
}
