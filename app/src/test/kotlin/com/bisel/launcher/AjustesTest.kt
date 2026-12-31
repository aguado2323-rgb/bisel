package com.bisel.launcher

import com.bisel.nucleo.OrdenJuegos
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AjustesTest {
    @Test
    fun copiaCompletaConservaAmbosPerfilesYEstilos() {
        for (tema in Tema.entries) {
            val dual = Ajustes(tema = tema, columnasJuegos = 7, filasJuegos = 3, rejillaConsola = mapOf("pc" to listOf(5, 2)))
            val una = dual.editarVista(false) { copy(tema = Tema.PANORAMICO, portadaUna = "", logosPanorama = false,
                columnasJuegos = 3, filasJuegos = 2, porFormatoUna = mapOf("Cartel" to PerfilUna(tema = Tema.CARTEL))) }
            val archivo = ArchivoBisel(ArchivoBisel.AJUSTES, "local", una).texto()
            val copia = assertNotNull(ArchivoBisel.leer(archivo, ArchivoBisel.AJUSTES)).ajustes
            assertEquals(dual.perfil(), copia.visible(true).perfil())
            assertEquals(una.visible(false).perfil(), copia.visible(false).perfil())
            assertEquals(una.porFormatoUna, copia.porFormatoUna)
            val estilo = copia.visible(false).soloAspecto()
            assertEquals(false, Ajustes().conAspecto(estilo).logosPanorama)
            assertEquals(false, copia.editarVista(true) { conAspecto(Ajustes()) }.logosPanorama)
        }
    }

    /** Los nueve, elegidos como en Aspecto: cada uno se reconoce, vuelve como se dejó y no toca lo de dos pantallas. */
    @Test
    fun idaYVueltaEnCadaFormatoDual() {
        for (tema in Tema.entries) {
            val dual = Ajustes(tema = tema, columnasConsolas = 6, filasConsolas = 2, rejillaConsola = mapOf("ps2" to listOf(4, 3)))
            var a = dual
            assertEquals(9, TODOS_UNA.size)
            TODOS_UNA.forEachIndexed { n, f ->
                a = a.editarVista(false) { conFormatoUna(f) }.editarVista(false) { copy(columnasConsolas = n + 1, rejillaConsola = mapOf("ps2" to listOf(n + 1, 2))) }
                a = Ajustes.leer(a.texto())
                assertEquals(f, a.visible(false).run { formatoEspecial(false).ifEmpty { this.tema.nombre } })
                assertEquals("", a.visible(true).formatoEspecial(true))
                assertEquals(dual.perfil(), a.visible(true).perfil())
                val guardado = a.editarVista(true) { conAspecto(Ajustes()) }
                assertEquals(a.visible(false).perfil(), guardado.visible(false).perfil())
            }
            TODOS_UNA.forEachIndexed { n, f ->
                a = a.editarVista(false) { conFormatoUna(f) }
                assertEquals(n + 1, a.visible(false).columnasConsolas, f)
                assertEquals(mapOf("ps2" to listOf(n + 1, 2)), a.visible(false).rejillaConsola, f)
            }
        }
    }

    /** Un nombre de otra versión, o sobre un tema que no es el suyo, no deja la pantalla a medias. */
    @Test
    fun formatosQueNoValen() {
        assertEquals("", Ajustes(portadaUna = "Otro").formatoEspecial(false))
        assertEquals("", Ajustes(tema = Tema.CARTEL, portadaUna = "Inmersivo").formatoEspecial(false))
        assertEquals("", Ajustes(tema = Tema.VITRINA, portadaUna = "Signature").formatoEspecial(false))
        assertEquals(Tema.ESCAPARATE, Ajustes(tema = Tema.TIPOGRAFICO).visible(false).tema)
    }

    /** Una copia completa lleva dos distribuciones. Cargada como estilo da la de la pantalla en la que se está. */
    @Test
    fun unaCopiaCompletaComoEstilo() {
        val a = Ajustes(tema = Tema.CARTEL, columnasJuegos = 7, favoritos = setOf("suyo"), raices = listOf("/suya")).editarVista(false) { conFormatoUna("Inmersivo") }.editarVista(false) { copy(columnasJuegos = 3) }
        val copia = assertNotNull(ArchivoBisel.leer(ArchivoBisel(ArchivoBisel.AJUSTES, "x", a).texto(), ArchivoBisel.AJUSTES))
        val yo = Ajustes(tema = Tema.PANORAMICO, columnasJuegos = 5, favoritos = setOf("mio"))
        val una = yo.editarVista(false) { conAspecto(copia.aspecto(false)) }
        assertEquals("Inmersivo", una.visible(false).formatoEspecial(false)); assertEquals(3, una.visible(false).columnasJuegos); assertEquals(yo.perfil(), una.perfil())
        val dos = yo.editarVista(true) { conAspecto(copia.aspecto(true)) }
        assertEquals(Tema.CARTEL, dos.tema); assertEquals(7, dos.columnasJuegos); assertEquals(yo.visible(false).perfil(), dos.visible(false).perfil())
        listOf(una, dos).forEach { assertEquals(listOf(setOf("mio"), emptyList<String>()), listOf(it.favoritos, it.raices)) }
        // Un estilo lleva una sola: se toma tal cual.
        val estilo = ArchivoBisel(ArchivoBisel.ESTILO, ajustes = a.visible(false).soloAspecto())
        assertEquals("Inmersivo", yo.editarVista(false) { conAspecto(estilo.aspecto(false)) }.visible(false).formatoEspecial(false))
    }

    /** Panorámico pide los logos de sus tarjetas también cuando solo se hereda de las dos pantallas, y nunca por lo que no se ve. */
    @Test
    fun logosDePanoramico() {
        val logo = com.bisel.nucleo.Arte.LOGO
        val heredado = Ajustes(tema = Tema.PANORAMICO, logos = false)
        assertTrue(heredado.visible(false).ensena(logo)); assertEquals(false, heredado.visible(true).ensena(logo))
        assertEquals(false, heredado.copy(logosPanorama = false).visible(false).ensena(logo))
        val propio = Ajustes(logos = false).editarVista(false) { conFormatoUna("Panorámico") }
        assertTrue(propio.visible(false).ensena(logo)); assertEquals(false, propio.editarVista(false) { conFormatoUna("Cartel") }.visible(false).ensena(logo))
        // Mirar no cambia nada: lo heredado sigue heredándose hasta que se toca.
        assertNull(heredado.editarVista(false) { copy(acento = Acento.AZUL) }.individual)
    }

    /** Con dos pantallas se eligen todos en la misma lista: cada uno queda puesto, y los del otro lado no se tocan. */
    @Test
    fun formatosConDosPantallas() {
        Tema.entries.forEach { t ->
            val antes = Ajustes(tema = t, columnasJuegos = 7)
            var a = antes
            TODOS_DOBLE.forEach { f -> a = a.conFormatoDoble(f); assertEquals(f, a.formatoDoble, "$t") }
            TODOS_DOBLE.filter { it.menuEntero }.forEach { f ->
                val b = antes.conFormatoDoble(f)
                assertEquals(antes.perfil(), b.perfil(), "$t, ${f.nombre}"); assertEquals(f, b.formatoDoble)
                assertEquals(antes.perfil(), b.conFormatoDoble(TODOS_DOBLE.first { it.nombre == t.nombre && !it.menuEntero }).perfil())
            }
        }
    }

    /** Al cambiar el reparto siempre se nota: arriba no sale el mismo tema que ya había. */
    @Test
    fun elMenuEnteroNoRepiteElTema() {
        Tema.entries.forEach { t ->
            val a = Ajustes(tema = t).conMenuEntero(true)
            assertEquals("Signature", a.formatoDoble.nombre, "$t"); assertEquals(t, a.conMenuEntero(false).formatoDoble.let { f -> Tema.entries.first { it.nombre == f.nombre } })
        }
        val suyo = Ajustes(tema = Tema.VITRINA).editarVista(false) { conFormatoUna("Cartel") }.conMenuEntero(true)
        assertEquals("Cartel", suyo.formatoDoble.nombre)
    }

    /** En horizontal, para todas o para una; los temas que solo tienen listas siguen con ellas. */
    @Test
    fun juegosEnHorizontal() {
        val a = Ajustes(vistaConsola = mapOf("ps2" to VistaJuegos.HORIZONTAL))
        assertEquals(listOf(VistaJuegos.HORIZONTAL, VistaJuegos.CUADRICULA), listOf(a.vistaDe("ps2"), a.vistaDe("gba")))
        assertEquals(VistaJuegos.LISTA, a.copy(tema = Tema.CARTEL).vistaDe("ps2")); assertEquals(false, a.enLista("ps2"))
        assertEquals(VistaJuegos.HORIZONTAL, a.copy(vistaJuegos = VistaJuegos.HORIZONTAL).vistaDe("gba"))
    }

    /** La pantalla de abajo busca logos solo si acompaña al menú y los enseña. */
    @Test
    fun pantallaDeAbajo() {
        val a = Ajustes(logos = false, imagenConsolas = ImagenConsola.ICONO, menuEntero = true)
        assertEquals(listOf(true, true), listOf(a.logoEnFormato, a.conLogosDeConsola))
        listOf(a.copy(menuEntero = false), a.copy(dosPantallas = false), a.copy(abajo = AbajoUna(titulo = TituloAbajo.NOMBRE))).forEach { assertEquals(listOf(false, false), listOf(it.logoEnFormato, it.conLogosDeConsola)) }
        assertEquals(AbajoUna(logoTamano = 200, renglones = 8), AbajoUna(logoTamano = 999, renglones = 40).enOrden())
        // Va en los estilos, pero cargar uno no cambia el reparto de las pantallas.
        val estilo = a.copy(abajo = AbajoUna(ImagenAbajo.CARATULA, TituloAbajo.NADA, datos = setOf(DatoFicha.ANO)))
        val leido = assertNotNull(ArchivoBisel.leer(ArchivoBisel(ArchivoBisel.ESTILO, "local", estilo.soloAspecto()).texto(), ArchivoBisel.ESTILO)).ajustes
        val puesto = Ajustes().conAspecto(leido)
        assertEquals(estilo.abajo, puesto.abajo); assertEquals(false, puesto.menuEntero)
    }

    /** Signature e Inmersivo llevan sus logos aparte, y solo se buscan si el formato que se ve los enseña. */
    @Test
    fun logosDeSignatureEInmersivo() {
        val logo = com.bisel.nucleo.Arte.LOGO
        val base = Ajustes(logos = false, imagenConsolas = ImagenConsola.DIBUJO, imagenJuegos = com.bisel.nucleo.Arte.PORTADA)
        fun con(formato: String, f: LogosUna.() -> LogosUna = { this }) = base.editarVista(false) { conFormatoUna(formato).let { it.copy(opcionesUna = it.opcionesUna.conLogos(formato, f)) } }
        // De serie: Signature enseña el logo de la consola, Inmersivo su nombre, y los dos el nombre del juego.
        assertEquals(listOf(true, false), con("Signature").visible(false).let { listOf(it.conLogosDeConsola, it.ensena(logo)) })
        assertEquals(listOf(false, false), con("Inmersivo").visible(false).let { listOf(it.conLogosDeConsola, it.ensena(logo)) })
        val yo = con("Inmersivo") { copy(juego = true, consola = MarcaConsola.LOGO) }
        assertEquals(listOf(true, true), yo.visible(false).let { listOf(it.conLogosDeConsola, it.ensena(logo)) })
        assertEquals(LogosUna(), yo.opcionesUna.logosSignature)
        assertEquals(false, yo.editarVista(false) { conFormatoUna("Carrusel") }.visible(false).ensena(logo))
        assertEquals(LogosUna(juegoTamano = 200, consolaTamano = 50), OpcionesUna(logosInmersivo = LogosUna(juegoTamano = 900, consolaTamano = 0)).enOrden().logosInmersivo)
        assertEquals(yo.opcionesUna, Ajustes.leer(yo.texto()).opcionesUna)
    }

    /** Lo propio de cada formato: aguanta cualquier número, viaja en un estilo, no lo toca la Thor y se restablece aparte. */
    @Test
    fun opcionesDeCadaFormato() {
        val raras = Ajustes().conAspecto(Ajustes(opcionesUna = OpcionesUna(fila = 900, tira = -1, sombra = 0, lados = 50, ladosTamano = 0, estantes = 99, renglones = 0))).opcionesUna
        assertEquals(OpcionesUna(fila = 130, tira = 70, sombra = 50, lados = 4, ladosTamano = 50, estantes = 4, renglones = 5), raras)
        val a = Ajustes().editarVista(false) { copy(opcionesUna = OpcionesUna(boton = false, lados = 2, ficha = false)) }
        assertEquals(a.opcionesUna, Ajustes().conAspecto(Ajustes.leer(a.soloAspecto().texto())).opcionesUna)
        assertEquals(a.opcionesUna, a.editarVista(true) { conAspecto(Ajustes()) }.opcionesUna)
        assertEquals(OpcionesUna(boton = false, ficha = false), a.opcionesUna.deSerie("Carrusel"))
        val raros = LogosUna(true, 900, MarcaConsola.ICONO, 0)
        assertEquals(OpcionesUna(), FORMATOS_UNA.keys.fold(OpcionesUna(false, 90, 90, 90, 1, 90, 1, false, 5, false, false, raros, raros)) { o, f -> o.deSerie(f) })
    }

    @Test
    fun editarPrimeroLaThorNoCambiaLaRejillaIndividual() {
        val a = Ajustes(tema = Tema.CARTEL, columnasJuegos = 4)
        val b = a.editarVista(true) { copy(tema = Tema.PANORAMICO, columnasJuegos = 6) }
        assertEquals(a.perfil(), b.visible(false).perfil())
        assertEquals(6, b.visible(true).columnasJuegos)
    }

    @Test
    fun separaLasDosPantallas() {
        val original = Ajustes(tema = Tema.TIPOGRAFICO, columnasConsolas = 7)
        val uno = original.editarVista(false) { copy(tema = Tema.CARTEL, columnasConsolas = 1) }
        assertEquals(Tema.ESCAPARATE, original.visible(false).tema)
        assertEquals(Tema.TIPOGRAFICO, uno.visible(true).tema)
        assertEquals(7, uno.visible(true).columnasConsolas)
        val dos = uno.editarVista(true) { copy(tema = Tema.VITRINA) }
        assertEquals(Tema.CARTEL, dos.visible(false).tema)
        assertEquals(1, dos.visible(false).columnasConsolas)
    }

    /** Un ajuste de otra versión que no se entienda no puede llevarse por delante los demás. */
    @Test
    fun leeLoQueSePuede() {
        val a = Ajustes.leer("""{"tema":"VITRINA","favoritos":["psp:A.iso"],"historial":{"psp:A.iso":{"ultima":5,"minutos":4000}},"partidas":{"psp:A.iso":{"emulador":"ppsspp","raiz":"/x","unidades":["U"]}},"acento":"NO EXISTE","letra":"mucha"}""")
        assertEquals(Tema.VITRINA, a.tema)
        assertEquals(setOf("psp:A.iso"), a.favoritos)
        assertEquals(4000, a.historial["psp:A.iso"]?.total)
        assertEquals(100, a.letra)
        assertTrue(a.partidas.isEmpty())
        assertTrue(runCatching { Ajustes.leer("hola") }.isFailure)
        val b = Ajustes(tema = Tema.CARTEL, partidas = mapOf("x" to Partida("eden", "0100")))
        assertEquals(b, Ajustes.leer(b.texto()))
    }

    @Test
    fun noConfundeUnArchivoConOtro() {
        val copia = ArchivoBisel(ArchivoBisel.AJUSTES, "odin", Ajustes(favoritos = setOf("a"))).texto()
        assertNotNull(ArchivoBisel.leer(copia, ArchivoBisel.AJUSTES))
        assertNull(ArchivoBisel.leer(copia, ArchivoBisel.ESTILO))
        listOf("{}", "{\"apps\":[]}", "hola", ArchivoBisel(ArchivoBisel.ESTILO, ajustes = Ajustes()).texto()).forEach { assertNull(ArchivoBisel.leer(it, ArchivoBisel.AJUSTES), it) }
    }

    @Test
    fun compartirEntreConsolas() {
        val yo = Ajustes(favoritos = setOf("a"), historial = mapOf("j" to Registro(5, 100, mapOf("thor" to 30)))).compartidos("odin")
        val el = Compartidos(setOf("b"), mapOf("j" to RegistroComun(9, mapOf("thor" to 50, "odin" to 60))), id = "d")
        // Sin un acuerdo anterior se suma lo de los dos y no se borra nada.
        val m = Compartidos.mezclar(Compartidos(), yo, el)
        assertEquals(setOf("a", "b"), m.favoritos)
        assertEquals(RegistroComun(9, mapOf("thor" to 50, "odin" to 100)), m.historial["j"])
        assertEquals("d", m.id)
        // Repetirlo, por ejemplo si se perdió la respuesta, no suma tiempo.
        assertEquals(m, Compartidos.mezclar(Compartidos(), yo, m))
        // Con acuerdo, lo que se quita aquí se quita en todas.
        assertEquals(setOf("b"), Compartidos.mezclar(m, yo.copy(favoritos = setOf("b")), m).favoritos)
        val vuelta = Ajustes().conCompartidos(m, "odin").historial["j"]
        assertEquals(Registro(9, 100, mapOf("thor" to 50)), vuelta)
        assertEquals(150, vuelta?.total)
    }

    @Test
    fun ajustesDeOtraConsola() {
        val a = Ajustes(raices = listOf("/x"), partidas = mapOf("j" to Partida("eden", "0100")), historial = mapOf("j" to Registro(5, 7))).deOtraConsola("vieja")
        assertTrue(a.partidas.isEmpty() && a.raices.isEmpty())
        assertEquals(Registro(5, 0, mapOf("vieja" to 7)), a.historial["j"])
    }

    /** Si se añade un ajuste de aspecto y se olvida en un sitio, los estilos guardados lo perderían. */
    @Test
    fun unEstiloVaYVuelveEntero() {
        val a = Ajustes(
            tema = Tema.CARTEL, oscuro = false, acento = Acento.PROPIO, acentoPropio = 0x123456, tono = Tono.FRIO, fondo = Fondo.ANIMADO, esquinas = Esquinas.RECTAS, seleccion = Tinte.PROPIO,
            seleccionPaleta = Acento.VERDE, seleccionPropia = 0xABCDEF, marca = Marca.LINEA, grosor = 5, aumento = 9, atenuar = 40, letra = 120, interfaz = 80, interfazChica = 90, titulares = 80, tipografia = Tipografia.FIJA, trazo = Trazo.GRUESO,
            transicion = Transicion.CORTINA, cambioArte = CambioArte.ACERCAR, ritmo = Ritmo.LENTO, profundidad = 75, fondoAnimado = Animado.TRAMA, fondoVelo = 60, fondoDesenfoque = 20, fondoLugar = Lugar.ABAJO,
            imagenJuegos = com.bisel.nucleo.Arte.ICONO, imagenConsolas = ImagenConsola.LOGO, dibujo = com.bisel.nucleo.Dibujo.PIXELES, logos = false, pistas = false, reloj = false, bateria = false, wifi = false, bluetooth = false,
            columnasJuegos = 7, filasJuegos = 2, columnasConsolas = 3, filasConsolas = 4, desplazamiento = com.bisel.nucleo.Desplazamiento.PAGINAS, forma = Forma.ANCHA, titulosVisibles = true,
            rejillaConsola = mapOf("ps2" to listOf(5, 3)), ocultas = setOf("nes"), ordenCategorias = listOf("gba"), ordenJuegos = OrdenJuegos.TIEMPO, pestanasOcultas = setOf(Pestana.PC), caratulasGrandes = true
        )
        assertEquals(a, a.soloAspecto())
        assertEquals(a, Ajustes().conAspecto(Ajustes.leer(a.texto())))
        // Lo personal no viaja con un estilo, y la imagen de fondo es de esta consola.
        assertEquals(Ajustes(), Ajustes(favoritos = setOf("a"), fondo = Fondo.IMAGEN, fondoArriba = "/x.png", raices = listOf("/r"), busquedas = listOf("marea")).soloAspecto())
        assertEquals(Ajustes.LETRA.last, Ajustes().conAspecto(Ajustes(letra = 900)).letra)
    }

    @Test
    fun fuerzaDelWifi() {
        assertEquals(listOf(3, 3, 2, 1, 0), listOf(-45, -60, -61, -80, -90).map(Senales::nivel))
    }

    @Test
    fun ponerYQuitarUnTema() {
        val a = Ajustes(acento = Acento.VERDE, tono = Tono.CALIDO, fondo = Fondo.ANIMADO, fondoVelo = 10, fondoPequena = FondoPropio(Fondo.LISO))
        val b = a.poner(Lamina.RADAR).poner(Lamina.MAPA)
        assertEquals(Lamina.MAPA, b.conTema)
        assertEquals(false, b.oscuro)
        // Quitarlo deja todo como antes del primero.
        assertEquals(a, b.quitarTema().copy(lamina = a.lamina))
        assertEquals(b, Ajustes.leer(b.texto()))
        assertEquals(Ajustes().copy(lamina = Lamina.DISCO), Ajustes(lamina = Lamina.DISCO, fondo = Fondo.LAMINA).quitarTema())
    }

    /** Sin animaciones no se mueve nada, y abrir un juego acaba siempre antes de que salga el emulador. */
    @Test
    fun ritmos() {
        Ritmo.NINGUNO.run { assertEquals(listOf(0, 0, 0, 0), listOf(hasta(180), foco, abrir, cruzar)) }
        Ritmo.NORMAL.run { assertEquals(listOf(180, 120, 330, 412), listOf(hasta(180), foco, abrir, cruzar)) }
        Ritmo.entries.forEach { assertTrue(it.abrir + 90 <= 450, it.nombre) }
    }

    /** Un perfil cambia varios ajustes a la vez, pero ninguno que no sea suyo, y no enciende lo que está quitado. */
    @Test
    fun ponerUnPerfil() {
        val a = Ajustes(tema = Tema.CARTEL, volumenInterfaz = 0, favoritos = setOf("a"))
        assertEquals(a, a.conRespuestas(a.respuestas))
        com.bisel.nucleo.respuesta.Caracter.entries.forEach { c ->
            val b = a.conRespuestas(c.sobre(a.respuestas))
            assertEquals(listOf(Tema.CARTEL, 0, false, setOf("a")), listOf(b.tema, b.volumenInterfaz, b.vibracion, b.favoritos))
            assertEquals(b, Ajustes.leer(b.texto()))
        }
    }

    /** Con Eden puesto a mano en un juego y Peanuts en los demás, el juego sigue con Eden pase lo que pase con el habitual. */
    @Test
    fun elEmuladorElegidoEnUnJuegoEsSoloSuyoYNoSePierde() {
        val eden = "dev.eden.eden_nightly"
        val peanuts = "dev.nxnative.android.peanuts"
        val a = Ajustes().conEmulador("switch:A.nsp", eden)
        assertEquals(emptyMap(), a.emuladorConsola)
        // Coincide con el habitual, y se guarda igual.
        val b = a.conEmuladorHabitual("switch", eden).conEmulador("switch:A.nsp", peanuts).conEmulador("switch:A.nsp", eden)
        val c = Ajustes.leer(b.conEmuladorHabitual("switch", peanuts).texto())
        assertEquals(mapOf("switch:A.nsp" to eden), c.emuladorJuego)
        assertEquals(mapOf("switch" to peanuts), c.emuladorConsola)
    }
}
