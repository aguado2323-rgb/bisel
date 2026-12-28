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

    @Test
    fun idaYVueltaEnCadaFormatoDual() {
        for (tema in Tema.entries) {
            val a = Ajustes(tema = tema, columnasConsolas = 6, filasConsolas = 2,
                rejillaConsola = mapOf("ps2" to listOf(4, 3)))
            for (nombre in listOf("Signature", "Índice", "Estantería", "Carrusel", "Inmersivo", "")) {
                val una = a.editarVista(false) { copy(tema = Tema.VITRINA, portadaUna = nombre,
                    filasConsolas = 1, columnasConsolas = 3, rejillaConsola = emptyMap()) }
                val disco = Ajustes.leer(Ajustes.json.encodeToString(Ajustes.serializer(), una))
                assertEquals(a.perfil(), disco.visible(true).perfil())
                assertEquals(3, disco.visible(false).columnasConsolas)
                assertEquals(nombre, disco.visible(false).portadaUna)
                val guardado = disco.editarVista(true) { conAspecto(Ajustes()) }
                assertEquals(disco.visible(false).perfil(), guardado.visible(false).perfil())
                assertEquals(nombre, guardado.visible(false).portadaUna)
            }
        }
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
            rejillaConsola = mapOf("ps2" to listOf(5, 3)), ocultas = setOf("nes"), ordenCategorias = listOf("gba"), ordenJuegos = OrdenJuegos.TIEMPO, pestanasOcultas = setOf(Pestana.PC)
        )
        assertEquals(a, a.soloAspecto())
        assertEquals(a, Ajustes().conAspecto(Ajustes.leer(a.texto())))
        // Lo personal no viaja con un estilo, y la imagen de fondo es de esta consola.
        assertEquals(Ajustes(), Ajustes(favoritos = setOf("a"), fondo = Fondo.IMAGEN, fondoArriba = "/x.png", raices = listOf("/r")).soloAspecto())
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
}
