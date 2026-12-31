package com.bisel.launcher.navegacion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bisel.launcher.Vista
import com.bisel.nucleo.Cursor
import com.bisel.nucleo.Direccion
import com.bisel.nucleo.Zona
import com.bisel.nucleo.respuesta.Paso

/** Hacia dónde se ha movido lo elegido y si el botón sigue pulsado. [lado] y [corre] solo se miran al empezar un movimiento: no redibujan nada. */
class Rumbo {
    /** 1 adelante, -1 atrás. */
    var lado = 1
    var corre = false
    /** Un toque, varios muy seguidos o el botón mantenido. Lo mira lo elegido, que corriendo se destaca menos. */
    var paso by mutableStateOf(Paso.TOQUE)
}

/** Qué hay en cada vista. */
interface Contenido {
    fun zonas(v: Vista): List<Zona>

    /** Lo identifica aunque cambie de sitio. Nulo si no hay nada en ese puesto o si no tiene más seña que el puesto. */
    fun idDe(zona: String, i: Int, v: Vista): String?

    /** Dónde está ahora, si sigue en esa zona. */
    fun buscar(z: Zona, id: String, v: Vista): Int?

    /** Dónde se empieza en una vista de la que no se recuerda nada. */
    fun entrada(v: Vista): Cursor = Cursor()

    /** Dónde se enseña una vista que ahora mismo solo sale en la muestra de Ajustes. Nulo: como se dejó. */
    fun enMuestra(v: Vista): Cursor? = null

    /** Se va a esa vista y todavía no se ha mirado qué tiene. */
    fun alEntrar(v: Vista)
}

/**
 * Por dónde se va: la vista, lo elegido en ella, el camino de vuelta y qué se dejó elegido en cada sitio. No sabe de botones
 * ni de cuántas pantallas hay: hay una sola selección, se vea donde se vea.
 */
class Recorrido(empieza: Vista, private val contenido: Contenido) {
    var vista by mutableStateOf(empieza)
        private set
    var cursor by mutableStateOf(Cursor())
        private set

    /** Hacia dónde va el último cambio de vista: 1 adelante, -1 atrás. */
    var sentido = 1
        private set

    /** El cambio es entre vistas del mismo nivel, como dos pestañas. */
    var lateral = false
        private set
    val rumbo = Rumbo()

    private val pila = ArrayDeque<Vista>()

    /** La primera a la que se llegó y la última, a la que se vuelve. */
    val primera: Vista? get() = pila.firstOrNull()
    val anterior: Vista? get() = pila.lastOrNull()

    private class Ultimos<K, V>(private val cuantos: Int) : LinkedHashMap<K, V>(16, .75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<K, V>?) = size > cuantos }

    /** Por dónde se llegó a cada vista. Se guarda aparte porque la pila cambia antes de que la vista anterior deje de verse. */
    private val caminos = Ultimos<Vista, List<Vista>>(60)

    /** Dónde estaba el cursor en las últimas vistas: mientras una se va, tiene que seguir viéndose igual. */
    private val idas = Ultimos<Vista, Cursor>(12)

    /** En qué zona se estaba en una vista y qué había elegido en cada zona. Se guarda qué era, no en qué puesto: las listas cambian. */
    private class Sitio { var zona = ""; val elegidos = HashMap<String, Pair<String, Int>>() }

    private val recuerdos = Ultimos<Any, Sitio>(400)

    private fun clave(v: Vista): Any = if (v is Vista.Imagenes) "imagenes" + v.id else v
    private fun sitio(v: Vista) = recuerdos.getOrPut(clave(v)) { Sitio() }
    private fun idDe(zona: String, i: Int, v: Vista) = contenido.idDe(zona, i, v) ?: i.toString()

    fun detras(v: Vista): List<Vista> = caminos[v] ?: emptyList()

    /** Dónde está ahora lo que se había elegido en esa zona. Si ya no está, lo que haya quedado en su puesto. Nulo si nunca se estuvo en ella. */
    fun puesto(z: Zona, v: Vista = vista): Int? {
        val (id, i) = recuerdos[clave(v)]?.elegidos?.get(z.nombre) ?: return null
        if (i < z.total && idDe(z.nombre, i, v) == id) return i
        return contenido.buscar(z, id, v)?.takeIf { it in 0 until z.total } ?: if (v is Vista.Ficha) 0 else i.coerceIn(0, (z.total - 1).coerceAtLeast(0))
    }

    /** La zona en la que se dejó esa vista. */
    fun zonaRecordada(v: Vista): String? = recuerdos[clave(v)]?.zona
    fun conoce(v: Vista): Boolean = clave(v) in recuerdos

    private fun recordar() {
        val (zona, i) = zonaActual() ?: return
        sitio(vista).let { s -> s.zona = zona; s.elegidos[zona] = idDe(zona, i, vista) to i }
    }

    /** Al volver a esa vista, en esa zona estará elegido eso. */
    fun dejar(v: Vista, id: String, i: Int, zona: String = sitio(v).zona) { sitio(v).elegidos[zona] = id to i }
    fun olvidar(v: Vista) { recuerdos.remove(clave(v)) }
    fun olvidar(v: Vista, zona: String) { recuerdos[clave(v)]?.elegidos?.remove(zona) }
    /** Esa vista, que no es la de ahora, se verá con eso elegido. */
    fun verEn(v: Vista, c: Cursor) { olvidar(v); idas[v] = c }

    fun poner(c: Cursor) {
        val n = if (c.zona != cursor.zona) c.zona - cursor.zona else c.indice - cursor.indice
        if (n != 0) rumbo.lado = if (n > 0) 1 else -1
        cursor = c
        recordar()
    }

    /** El cursor que corresponde a una vista según lo que se recuerda de ella. */
    private fun recordado(v: Vista): Cursor {
        val s = recuerdos[clave(v)] ?: return contenido.entrada(v)
        val z = contenido.zonas(v)
        val n = z.indexOfFirst { it.nombre == s.zona && it.total > 0 }
        return if (n < 0) contenido.entrada(v).ajustar(z) else Cursor(n, puesto(z[n], v) ?: 0)
    }

    /** Las listas han cambiado: el cursor sigue sobre lo mismo, esté donde esté ahora. */
    fun recolocar() {
        if (vista == Vista.Escribir) return
        // Recién abierto Bisel aún no había juegos: ahora ya se sabe por dónde se empieza.
        if (!conoce(vista)) { cursor = contenido.entrada(vista); return }
        contenido.alEntrar(vista)
        cursor = recordado(vista)
    }

    /** Dónde está lo elegido en una vista, aunque no sea la de ahora. */
    fun cursorDe(v: Vista): Cursor = if (v == vista) cursor else contenido.enMuestra(v) ?: idas[v] ?: recordado(v)

    /** La zona en la que se está y el puesto. Nulo si no hay nada que elegir. */
    fun zonaActual(v: Vista = vista): Pair<String, Int>? {
        val z = contenido.zonas(v)
        val c = cursorDe(v).ajustar(z)
        return z.getOrNull(c.zona)?.takeIf { it.total > 0 }?.let { it.nombre to c.indice }
    }

    /** Lo elegido en esa zona, o -1 si no se está en ella. */
    fun seleccion(zona: String, v: Vista = vista): Int {
        val z = contenido.zonas(v)
        val c = cursorDe(v).ajustar(z)
        return if (z.getOrNull(c.zona)?.nombre == zona) c.indice else -1
    }

    /** Por dónde va una zona aunque ahora no se esté en ella. */
    fun lugarEn(zona: String, v: Vista): Int = seleccion(zona, v).let { if (it >= 0) it else contenido.zonas(v).firstOrNull { z -> z.nombre == zona }?.let { z -> puesto(z, v) } ?: 0 }

    /** Un paso de cruceta. Nulo si no hay adónde. Al pasar a otra zona se sigue donde se dejó. */
    fun paso(d: Direccion): Cursor? {
        val z = contenido.zonas(vista)
        val antes = cursor.ajustar(z)
        val ahora = antes.mover(d, z)
        return if (ahora == antes) null else if (ahora.zona == antes.zona) ahora else puesto(z[ahora.zona])?.let { ahora.copy(indice = it) } ?: ahora
    }

    /** Una página entera. */
    fun pagina(cuantas: Int): Cursor? {
        val z = contenido.zonas(vista)
        val antes = cursor.ajustar(z)
        val aqui = z.getOrNull(antes.zona)?.takeIf { it.total > 0 } ?: return null
        val n = (antes.indice + cuantas * aqui.porPagina).coerceIn(0, aqui.total - 1)
        return if (n == antes.indice) null else antes.copy(indice = n)
    }

    // De una vista a otra

    /** [c] nulo: como se dejó. */
    private fun cambiar(v: Vista, c: Cursor?, direccion: Int, deLado: Boolean = false) {
        idas[vista] = cursor
        sentido = direccion
        lateral = deLado
        rumbo.lado = direccion
        rumbo.corre = false
        rumbo.paso = Paso.TOQUE
        caminos[v] = pila.toList()
        vista = v
        contenido.alEntrar(v)
        cursor = c ?: recordado(v)
        recordar()
    }

    /** Un campo a medias no es un sitio al que se vuelva. */
    fun entrar(v: Vista, c: Cursor?) { if (vista != Vista.Escribir) pila.addLast(vista); cambiar(v, c, 1) }

    /** Otra vista en el mismo sitio del camino. */
    fun alLado(v: Vista, c: Cursor?, direccion: Int) = cambiar(v, c, direccion, true)

    /** Es la misma vista, que ahora pide otra cosa: lo elegido no se mueve. */
    fun sustituir(v: Vista) { vista = v }

    /** Sin camino de vuelta. */
    fun empezar(v: Vista, c: Cursor?, direccion: Int) { pila.clear(); cambiar(v, c, direccion, true) }

    /** Vuelve a la anterior que siga existiendo. Falso si no queda ninguna. */
    fun atras(existe: (Vista) -> Boolean): Boolean {
        while (pila.isNotEmpty() && !existe(pila.last())) pila.removeLast()
        val v = pila.removeLastOrNull() ?: return false
        cambiar(v, null, -1)
        return true
    }

    /** Quita del camino de vuelta las últimas que cumplan eso. */
    fun saltarse(que: (Vista) -> Boolean) { while (pila.lastOrNull()?.let(que) == true) pila.removeLast() }

    /** Lo que se llamaba de una forma se llama de otra: el camino, la vista y lo elegido van con ello. [de] cambia una vista y [ids], lo elegido. */
    fun renombrar(ids: Map<String, String>, de: (Vista) -> Vista) {
        pila.indices.forEach { pila[it] = de(pila[it]) }
        val nueva = de(vista)
        if (nueva != vista) { caminos[nueva] = pila.toList(); recuerdos[clave(vista)]?.let { recuerdos[clave(nueva)] = it }; vista = nueva }
        recuerdos.values.forEach { s -> s.elegidos.entries.forEach { x -> ids[x.value.first]?.let { x.setValue(it to x.value.second) } } }
    }
}
