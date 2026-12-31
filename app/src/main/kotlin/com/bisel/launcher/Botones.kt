package com.bisel.launcher

import com.bisel.launcher.Estado.Companion as Z

enum class Boton(val rotulo: String) { A("A"), B("B"), X("X"), Y("Y"), START("Start"), SELECT("Select"), /** Start sin soltar. */ JUGAR("Mantén Start"), L1("L1"), R1("R1"), L2("L2"), R2("R2") }

/** Lo que hace un botón ahora mismo. Sin [texto] lo hace, pero la línea de ayuda no lo cuenta. */
class Accion(val texto: String, /** El juego al que se refiere, si no basta con el texto para saberlo. */ val de: String = "", val orden: () -> Unit)

/**
 * Qué hace cada botón en cada sitio. El mando obedece a esta tabla y la línea de ayuda la lee, así que lo
 * que se anuncia y lo que ocurre no pueden ser cosas distintas.
 *
 * A abre, B vuelve, Start saca el menú rápido y, si se mantiene, juega. Y abre las opciones, X marca favorito
 * o sugiere, Select cambia las pantallas de sitio, L1 y R1 cambian de sección y L2 y R2 saltan de letra.
 */
object Botones {
    private const val FICHA = "Ver ficha"

    /** De una descarga se dice también lo que ocupa: es lo que se va a gastar. */
    private fun contado(p: Estado.Paso) = if (p.verbo == "Descargar" && p.detalle.isNotEmpty()) "Descargar · ${p.detalle}" else p.verbo

    /** Lo que hace cada botón en este momento, contando lo que haya delante de la vista: una pregunta va antes que el menú rápido, y los dos, antes que lo demás. */
    fun ahora(e: Estado): Map<Boton, Accion> = when {
        e.dialogo != null -> mapOf(Boton.A to Accion("Elegir") { e.responder(e.eleccion) }, Boton.B to Accion("Cancelar", orden = e::cerrarDialogo))
        e.rapido -> mapOf(
            Boton.A to Accion("Elegir") { e.tocarRapido(e.enRapido) }, Boton.B to Accion("Cerrar", orden = e::cerrarRapido), Boton.START to Accion("Cerrar", orden = e::cerrarRapido),
            Boton.SELECT to if (e.repartida) Accion("Cambiar pantallas", orden = e::cambiarConStick) else Accion("Cerrar", orden = e::cerrarRapido)
        )
        else -> de(e)
    }

    /** Lo que hace cada botón en una vista, sin nada delante. */
    fun de(e: Estado, v: Vista = e.vista): Map<Boton, Accion> = buildMap {
        fun pon(b: Boton, texto: String, de: String = "", orden: () -> Unit) { put(b, Accion(texto, de, orden)) }
        fun letras() { pon(Boton.L2, "") { e.saltarLetra(-1) }; pon(Boton.R2, "Letra") { e.saltarLetra(1) } }
        fun volver(texto: String = "Volver") = pon(Boton.B, texto, orden = e::volver)
        if (v !is Vista.Asistente && !e.enAsistente) {
            pon(Boton.START, "Menú", orden = e::abrirRapido)
            if (e.repartida) pon(Boton.SELECT, "Cambiar pantallas", orden = e::cambiarPantallas) else pon(Boton.SELECT, "", orden = e::abrirRapido)
            pon(Boton.L1, "") { e.pestana(-1) }
            pon(Boton.R1, "") { e.pestana(1) }
        }
        val (zona, i) = e.zonaDe(v) ?: ("" to 0)
        when (v) {
            Vista.Inicio, is Vista.Carpeta, Vista.Pc, Vista.Streaming, Vista.Ps5, Vista.Apps, Vista.Buscar, Vista.MiTiempo -> {
                when (zona) {
                    "" -> if (v == Vista.Inicio) e.vacio(v).let { x -> if (x.orden != null) pon(Boton.A, x.verbo, orden = e::aceptar) }
                    Z.Z_CONSOLAS, Z.Z_FICHAS -> e.carpetas.getOrNull(i)?.let { k ->
                        pon(Boton.A, if (zona == Z.Z_FICHAS) "Ver sus juegos" else "Abrir", orden = e::aceptar)
                        k.juegos.filter { it.id in e.ajustes.historial && it.remoto == null }.maxByOrNull { e.ajustes.historial[it.id]?.ultima ?: 0 }?.let { j -> e.paso(j).let { p -> pon(Boton.JUGAR, if (p.juega) "Seguir con " + j.titulo.let { t -> if (t.length > 22) t.take(20).trimEnd() + "…" else t } else p.verbo, j.id, p.orden) } }
                        pon(Boton.X, "Sugerir juego") { e.ponme(k.id) }
                        pon(Boton.Y, "Opciones", orden = e::opciones)
                    }
                    Z.Z_EQUIPOS -> e.fichasDe(v).getOrNull(i)?.let { f -> pon(Boton.A, f.verbo, orden = e::aceptar); if (f.pagina != null) pon(Boton.Y, "Opciones", orden = e::opciones) }
                    Z.Z_PERIODOS -> if (e.miTiempo.juegos.isNotEmpty()) pon(Boton.A, "Ver los juegos", orden = e::aceptar)
                    Z.Z_APPS -> { pon(Boton.A, "Abrir", orden = e::aceptar); pon(Boton.Y, "Opciones", orden = e::opciones) }
                    Z.Z_TECLAS -> {
                        pon(Boton.A, "Escribir", orden = e::aceptar)
                        pon(Boton.X, "Borrar", orden = e::borrar)
                        pon(Boton.Y, "Espacio") { e.teclear(" ") }
                        // Con algo escrito, Start va a los resultados y, si no hay ninguno, no saca de aquí. El menú sigue a mano.
                        if (e.busqueda.isNotBlank()) {
                            pon(Boton.START, if (e.encontrados.isNotEmpty() || e.hallados.isNotEmpty()) "Resultados" else "", orden = e::terminarEscritura)
                            pon(Boton.JUGAR, "Menú", orden = e::abrirRapido)
                        }
                    }
                    Z.Z_HALLADOS -> e.hallados.getOrNull(i)?.let { pon(Boton.A, it.verbo, orden = e::aceptar) }
                    Z.Z_ULTIMAS -> e.ultimasBusquedas.getOrNull(i)?.let { t -> pon(Boton.A, "Buscar", orden = e::aceptar); pon(Boton.X, "Quitar") { e.olvidarBusqueda(t) } }
                    else -> e.juegoDestacado(v)?.let { j ->
                        val directo = e.juegaAlAceptar(zona, j)
                        val p = e.paso(j)
                        pon(Boton.A, if (directo) p.verbo else FICHA, j.id, e::aceptar)
                        // Si mantener Start haría lo mismo que A, no se cuenta dos veces.
                        if (!directo && p.verbo != FICHA) pon(Boton.JUGAR, p.verbo, j.id, p.orden)
                        pon(Boton.X, "Favorito") { e.marcarFavorito(j) }
                        pon(Boton.Y, "Opciones", orden = e::opciones)
                    }
                }
                volver(if (v is Vista.Carpeta) "Volver" else if (v == Vista.Buscar && zona != Z.Z_TECLAS) "Teclado" else if (v == Vista.Inicio) "" else "Inicio")
                // Dentro de una consola, en la pantalla pequeña no se ven las secciones: L1 y R1 pasan a la consola de al lado.
                if (v is Vista.Carpeta && e.chica && e.carpetas.size > 1) { pon(Boton.L1, "") { e.otraConsola(-1) }; pon(Boton.R1, "Otra consola") { e.otraConsola(1) } }
                if (v == Vista.MiTiempo) { if (zona.isNotEmpty()) { pon(Boton.L2, "") { e.otroPeriodo(-1) }; pon(Boton.R2, "Periodo") { e.otroPeriodo(1) } } }
                else if (e.filtros(v).isNotEmpty()) { pon(Boton.L2, "") { e.otroFiltro(-1) }; pon(Boton.R2, "Filtro") { e.otroFiltro(1) } } else if (zona == Z.Z_JUEGOS) letras()
            }
            is Vista.Ficha -> {
                val j = e.juegoDe(v)
                pon(Boton.A, "Elegir", orden = e::aceptar)
                if (j != null) {
                    pon(Boton.JUGAR, contado(e.paso(j, true)), j.id, e.paso(j, true).orden)
                    pon(Boton.X, "Favorito") { e.marcarFavorito(j) }
                    pon(Boton.Y, "Opciones", orden = e::opciones)
                }
                if (e.vecinos().size > 1) { pon(Boton.L1, "") { e.vecino(-1) }; pon(Boton.R1, "Otro juego") { e.vecino(1) } } else { remove(Boton.L1); remove(Boton.R1) }
                volver()
            }
            is Vista.Logros -> { remove(Boton.L1); remove(Boton.R1); volver() }
            is Vista.Imagenes -> {
                pon(Boton.A, if (zona == Z.Z_OPCIONES) "Poner esta" else "Elegir", orden = e::aceptar)
                pon(Boton.L1, "") { e.otraClase(-1) }
                pon(Boton.R1, "Otra clase") { e.otraClase(1) }
                if (e.sitios.size > 1) { pon(Boton.L2, "") { e.otroSitio(-1) }; pon(Boton.R2, e.sitio.ifEmpty { "Todos los sitios" }) { e.otroSitio(1) } }
                volver()
            }
            is Vista.Navegar -> {
                val n = e.navegando
                if (n?.fallo == true) pon(Boton.A, "Reintentar", orden = n::reintentar) else pon(Boton.A, "Abrir", orden = e::aceptar)
                if (e.navegando?.conTexto == true) pon(Boton.X, "Solo texto", orden = e::soloTexto)
                pon(Boton.Y, "Navegador", orden = e::abrirFuera)
                pon(Boton.L1, "") { e.saltar(-1) }
                pon(Boton.R1, "Página") { e.saltar(1) }
                volver()
            }
            is Vista.Leer -> {
                pon(Boton.A, "") { e.mover(com.bisel.nucleo.Direccion.ABAJO) }
                // El texto se ajusta solo al ancho: verlo entero de un vistazo no tiene sentido.
                if (e.leyendo?.documento?.esTexto != true) pon(Boton.X, "Entera", orden = e::lecturaEntera)
                pon(Boton.L1, "") { e.otraPagina(-1) }
                pon(Boton.R1, "Página") { e.otraPagina(1) }
                pon(Boton.L2, "") { e.ampliarLectura(-1) }
                pon(Boton.R2, "Tamaño") { e.ampliarLectura(1) }
                volver()
            }
            is Vista.Info -> {
                pon(Boton.A, "") { e.mover(com.bisel.nucleo.Direccion.ABAJO) }
                e.juegoDe(v)?.let { j ->
                    pon(Boton.JUGAR, contado(e.paso(j, true)), j.id, e.paso(j, true).orden)
                    pon(Boton.X, "Buscar datos") { e.buscarDatos(j) }
                    pon(Boton.Y, "Opciones", orden = e::opciones)
                }
                remove(Boton.L1); remove(Boton.R1)
                volver()
            }
            Vista.Escribir -> {
                pon(Boton.A, "Escribir", orden = e::aceptar)
                pon(Boton.X, "Borrar", orden = e::borrar)
                pon(Boton.Y, "Espacio") { e.teclear(" ") }
                pon(Boton.START, "Hecho", orden = e::terminarEscritura)
                // Un roce no debe tirar lo que se lleva escrito.
                remove(Boton.L1); remove(Boton.R1); remove(Boton.SELECT); remove(Boton.JUGAR)
                volver("Cancelar")
            }
            is Vista.Asistente -> {
                pon(Boton.A, e.renglones(v).getOrNull(i)?.verbo ?: "Elegir", orden = e::aceptar)
                pon(Boton.START, Paginas.verboDeSeguir(e, v.paso)) { Paginas.siguiente(e, v.paso) }
                if (v.paso > 0) volver("Atrás")
            }
            is Vista.Lista -> {
                val r = if (zona == Z.Z_PIE) null else e.renglones(v).getOrNull(i)
                if (zona == Z.Z_PIE) e.botonesPantalla.getOrNull(i)?.let { pon(Boton.A, it.second, orden = e::aceptar) }
                if (r != null && (r.abrir != null || r.cambiar != null)) pon(Boton.A, r.verbo ?: if (r.abrir != null) "Elegir" else "Cambiar", orden = e::aceptar)
                if (Paginas.enGrupos(v)) { pon(Boton.L1, "") { e.otroGrupo(-1) }; pon(Boton.R1, "Otro grupo") { e.otroGrupo(1) } }
                if (v == Z.PONME) {
                    pon(Boton.X, "Otro") { e.otra() }
                    e.juegoDe(v)?.let { j -> e.paso(j).let { p -> pon(Boton.JUGAR, if (r?.verbo == p.verbo) "" else p.verbo, j.id, p.orden) } }
                }
                if (v == Z.VISTA_JUEGO && e.sesion != null) { if (Consola.disponible) pon(Boton.B, "Volver al juego", orden = e::volverAlJuego) } else volver(if (v == Z.VISTA_JUEGO) "Inicio" else "Volver")
            }
        }
    }

    /** Lo que hacen izquierda y derecha en el renglón elegido. */
    fun lados(e: Estado, v: Vista): String? = when (v) {
        is Vista.Lista, is Vista.Asistente -> e.zonaDe(v)?.takeIf { it.first != Z.Z_PIE }?.let { (_, i) -> e.renglones(v).getOrNull(i) }?.takeIf { it.cambiar != null }?.let { if (it.mueve) "Mover" else "Cambiar" }
        else -> null
    }
}
