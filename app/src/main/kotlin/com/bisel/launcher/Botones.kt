package com.bisel.launcher

import com.bisel.launcher.Estado.Companion as Z

enum class Boton(val rotulo: String) { A("A"), B("B"), X("X"), Y("Y"), START("Start"), SELECT("Select"), /** Start sin soltar. */ JUGAR("Mantén Start"), L1("L1"), R1("R1"), L2("L2"), R2("R2") }

/** Lo que hace un botón ahora mismo. Sin [texto] lo hace, pero la línea de ayuda no lo cuenta. */
class Accion(val texto: String, val orden: () -> Unit)

/**
 * Qué hace cada botón en cada sitio. El mando obedece a esta tabla y la línea de ayuda la lee, así que lo
 * que se anuncia y lo que ocurre no pueden ser cosas distintas.
 *
 * A abre, B vuelve, Start saca el menú rápido y, si se mantiene, juega. Y abre las opciones, X marca favorito
 * o sugiere, Select cambia las pantallas de sitio, L1 y R1 cambian de sección y L2 y R2 saltan de letra.
 */
object Botones {
    fun de(e: Estado, v: Vista = e.vista): Map<Boton, Accion> = buildMap {
        fun pon(b: Boton, texto: String, orden: () -> Unit) { put(b, Accion(texto, orden)) }
        fun letras() { pon(Boton.L2, "") { e.saltarLetra(-1) }; pon(Boton.R2, "Letra") { e.saltarLetra(1) } }
        fun volver(texto: String = "Volver") = pon(Boton.B, texto, e::volver)
        if (v !is Vista.Asistente && !e.enAsistente) {
            pon(Boton.START, "Menú", e::abrirRapido)
            if (e.doble) pon(Boton.SELECT, "Cambiar pantallas", e::cambiarPantallas) else pon(Boton.SELECT, "", e::abrirRapido)
            pon(Boton.L1, "") { e.pestana(-1) }
            pon(Boton.R1, "") { e.pestana(1) }
        }
        val (zona, i) = e.zonaDe(v) ?: ("" to 0)
        when (v) {
            Vista.Inicio, is Vista.Carpeta, Vista.Pc, Vista.Streaming, Vista.Ps5, Vista.Apps, Vista.Buscar -> {
                when (zona) {
                    "" -> if (v == Vista.Inicio && !e.buscando && e.todas.isEmpty()) pon(Boton.A, if (e.acceso) "Elegir carpeta" else "Dar permiso", e::aceptar)
                    Z.Z_CONSOLAS, Z.Z_FICHAS -> e.carpetas.getOrNull(i)?.let { k ->
                        pon(Boton.A, if (zona == Z.Z_FICHAS) "Ver sus juegos" else "Abrir", e::aceptar)
                        k.juegos.filter { it.id in e.ajustes.historial && it.remoto == null }.maxByOrNull { e.ajustes.historial[it.id]?.ultima ?: 0 }?.let { j -> pon(Boton.JUGAR, "Seguir con " + j.titulo.let { t -> if (t.length > 22) t.take(20).trimEnd() + "…" else t }) { e.jugar(j) } }
                        pon(Boton.X, "Sugerir juego") { e.ponme(k.id) }
                        pon(Boton.Y, "Opciones", e::opciones)
                    }
                    Z.Z_EQUIPOS -> e.fichasDe(v).getOrNull(i)?.let { f -> pon(Boton.A, f.verbo, e::aceptar); if (f.pagina != null) pon(Boton.Y, "Opciones", e::opciones) }
                    Z.Z_APPS -> { pon(Boton.A, "Abrir", e::aceptar); pon(Boton.Y, "Opciones", e::opciones) }
                    Z.Z_TECLAS -> {
                        pon(Boton.A, "Escribir", e::aceptar)
                        pon(Boton.X, "Borrar", e::borrar)
                        pon(Boton.Y, "Espacio") { e.teclear(" ") }
                        if (e.encontrados.isNotEmpty()) pon(Boton.START, "Resultados", e::terminarEscritura)
                    }
                    else -> e.juegoDestacado(v)?.let { j ->
                        val directo = e.juegaAlAceptar(zona, j)
                        pon(Boton.A, if (directo) e.verboJugar(j) else "Abrir", e::aceptar)
                        if (!directo) pon(Boton.JUGAR, e.verboJugar(j)) { e.jugar(j) }
                        pon(Boton.X, "Favorito") { e.marcarFavorito(j) }
                        pon(Boton.Y, "Opciones", e::opciones)
                    }
                }
                volver(if (v is Vista.Carpeta) "Volver" else if (v == Vista.Buscar && zona == Z.Z_ENCONTRADOS) "Teclado" else if (v == Vista.Inicio) "" else "Inicio")
                // Dentro de una consola, en la pantalla pequeña no se ven las secciones: L1 y R1 pasan a la consola de al lado.
                if (v is Vista.Carpeta && e.chica && e.carpetas.size > 1) { pon(Boton.L1, "") { e.otraConsola(-1) }; pon(Boton.R1, "Otra consola") { e.otraConsola(1) } }
                if (e.filtros(v).isNotEmpty()) { pon(Boton.L2, "") { e.otroFiltro(-1) }; pon(Boton.R2, "Filtro") { e.otroFiltro(1) } } else if (zona == Z.Z_JUEGOS) letras()
            }
            is Vista.Ficha -> {
                val j = e.juegoDe(v)
                pon(Boton.A, "Elegir", e::aceptar)
                if (j != null) {
                    if (!e.descargando(j)) pon(Boton.JUGAR, e.verboJugar(j)) { e.jugar(j) }
                    pon(Boton.X, "Favorito") { e.marcarFavorito(j) }
                    pon(Boton.Y, "Opciones", e::opciones)
                }
                if (e.vecinos().size > 1) { pon(Boton.L1, "") { e.vecino(-1) }; pon(Boton.R1, "Otro juego") { e.vecino(1) } } else { remove(Boton.L1); remove(Boton.R1) }
                volver()
            }
            is Vista.Logros -> { remove(Boton.L1); remove(Boton.R1); volver() }
            is Vista.Imagenes -> {
                pon(Boton.A, if (zona == Z.Z_OPCIONES) "Poner esta" else "Elegir", e::aceptar)
                pon(Boton.L1, "") { e.otraClase(-1) }
                pon(Boton.R1, "Otra clase") { e.otraClase(1) }
                if (e.sitios.size > 1) { pon(Boton.L2, "") { e.otroSitio(-1) }; pon(Boton.R2, e.sitio.ifEmpty { "Todos los sitios" }) { e.otroSitio(1) } }
                volver()
            }
            is Vista.Leer -> {
                pon(Boton.A, "") { e.mover(com.bisel.nucleo.Direccion.ABAJO) }
                pon(Boton.X, "Entera", e::lecturaEntera)
                pon(Boton.L1, "") { e.saltar(-1) }
                pon(Boton.R1, "Página") { e.saltar(1) }
                pon(Boton.L2, "") { e.ampliarLectura(-1) }
                pon(Boton.R2, "Tamaño") { e.ampliarLectura(1) }
                volver()
            }
            is Vista.Info -> {
                pon(Boton.A, "") { e.mover(com.bisel.nucleo.Direccion.ABAJO) }
                e.juegoDe(v)?.let { j ->
                    if (!e.descargando(j)) pon(Boton.JUGAR, e.verboJugar(j)) { e.jugar(j) }
                    pon(Boton.X, "Buscar datos") { e.buscarDatos(j) }
                    pon(Boton.Y, "Opciones", e::opciones)
                }
                remove(Boton.L1); remove(Boton.R1)
                volver()
            }
            Vista.Escribir -> {
                pon(Boton.A, "Escribir", e::aceptar)
                pon(Boton.X, "Borrar", e::borrar)
                pon(Boton.Y, "Espacio") { e.teclear(" ") }
                pon(Boton.START, "Hecho", e::terminarEscritura)
                // Un roce no debe tirar lo que se lleva escrito.
                remove(Boton.L1); remove(Boton.R1); remove(Boton.SELECT); remove(Boton.JUGAR)
                volver("Cancelar")
            }
            is Vista.Asistente -> {
                pon(Boton.A, "Elegir", e::aceptar)
                pon(Boton.START, "Siguiente") { Paginas.siguiente(e, v.paso) }
                if (v.paso > 0) volver("Atrás")
            }
            is Vista.Lista -> {
                val r = e.renglones(v).getOrNull(i)
                if (r != null && (r.abrir != null || r.cambiar != null)) pon(Boton.A, r.verbo ?: if (r.abrir != null) "Elegir" else "Cambiar", e::aceptar)
                if (v == Z.PONME) {
                    pon(Boton.X, "Otro") { e.otra() }
                    e.juegoDe(v)?.let { j -> pon(Boton.JUGAR, if (r?.verbo == e.verboJugar(j)) "" else e.verboJugar(j)) { e.jugar(j) } }
                }
                if (v == Z.VISTA_JUEGO) { if (Consola.disponible) pon(Boton.B, "Volver al juego", e::volverAlJuego) } else volver()
            }
        }
    }

    /** Lo que hacen izquierda y derecha en el renglón elegido. */
    fun lados(e: Estado, v: Vista): String? = when (v) {
        is Vista.Lista, is Vista.Asistente -> e.zonaDe(v)?.let { (_, i) -> e.renglones(v).getOrNull(i) }?.takeIf { it.cambiar != null }?.let { if (it.mueve) "Mover" else "Cambiar" }
        else -> null
    }
}
