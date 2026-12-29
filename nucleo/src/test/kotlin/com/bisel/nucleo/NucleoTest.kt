package com.bisel.nucleo

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NucleoTest {
    private fun raiz(vararg rutas: Pair<String, String>): File {
        val base = File.createTempFile("bisel", "").apply { delete(); mkdirs(); deleteOnExit() }
        rutas.forEach { (ruta, texto) -> File(base, ruta).apply { parentFile.mkdirs(); if (ruta.endsWith("/")) mkdirs() else writeText(texto) } }
        return base
    }

    private fun vacios(vararg rutas: String) = raiz(*rutas.map { it to "" }.toTypedArray())

    private fun catalogo() = Emuladores.leer(
        listOf("../app/src/main/assets/emuladores.json", "app/src/main/assets/emuladores.json").map(::File).first { it.exists() }.readText()
    )

    @Test fun agrupaPorNombreDeCarpeta() {
        val j = Escaner.escanear(listOf(vacios("switch/Uno.nsp", "PlayStation 2/Dos.iso", "n3ds/Tres.cci", "Nintendo DS/Cuatro.nds", "psx/Cinco.chd", "otra cosa/Seis.iso")))
        assertEquals(listOf("3ds", "nds", "ps2", "psx", "switch"), j.map { it.consola })
    }

    @Test fun aceptaUnaCarpetaDeConsolaComoRaiz() {
        val j = Escaner.escanear(listOf(File(vacios("psp/Uno.iso", "psp/sub/Dos.cso"), "psp")))
        assertEquals(listOf("Dos", "Uno"), j.map { it.titulo })
    }

    @Test fun archivosSueltosSoloSiLaExtensionEsClara() {
        val j = Escaner.escanear(listOf(vacios("Uno.nsp", "Dos.iso", "Tres.gba")))
        assertEquals(setOf("switch", "gba"), j.map { it.consola }.toSet())
    }

    @Test fun lasExportadasDePcSeAlcanzanSoloSiElEscanerLasLee() {
        val r = vacios("PC/Uno.steam", "steam/a/b/c/Dos.steam", "steam/a/b/c/d/No.steam", "Frontend/Tres.steam", "Documents/GameNative/Cuatro.steam", "gamenative/media/Cinco.steam", "Seis.art", "Siete.ea", "switch/Ocho.steam")
        val carpetas = r.walkTopDown().filter { d -> d.isDirectory && d.listFiles().orEmpty().any { it.isFile } }.toList()
        listOf(r, File(r, "steam"), File(r, "Documents"), File(r, "switch")).forEach { raiz ->
            val leidas = Escaner.escanear(listOf(raiz)).map { File(it.ruta).parentFile }.toSet()
            carpetas.forEach { c -> assertEquals(c in leidas, Escaner.alcanzaPc(raiz, c), "$raiz -> $c") }
        }
        // Lo que no se alcanza se lee al añadir su carpeta, aunque ya esté dentro de otra elegida.
        val todas = listOf(r) + carpetas.filter { !Escaner.alcanzaPc(r, it) && it.name != "switch" && it.name != "media" }
        assertEquals(setOf("Uno", "Dos", "No", "Tres", "Cuatro", "Seis", "Siete"), Escaner.escanear(todas).map { it.titulo }.toSet())
    }

    @Test fun ignoraMediosYPartidas() {
        assertEquals(1, Escaner.escanear(listOf(vacios("psx/Uno.chd", "psx/media/Uno.zip", "psx/saves/Uno.bin", "psx/.oculto/Dos.chd"))).size)
    }

    @Test fun elCueTapaSusPistas() {
        val j = Escaner.escanear(listOf(raiz("psx/Uno.cue" to "FILE \"Uno (Track 1).bin\" BINARY\nFILE \"Uno (Track 2).bin\" BINARY", "psx/Uno (Track 1).bin" to "", "psx/Uno (Track 2).bin" to "", "psx/Dos.bin" to "")))
        assertEquals(listOf("Dos", "Uno"), j.map { it.titulo })
        assertTrue(j.last().ruta.endsWith(".cue"))
    }

    @Test fun laListaM3uTapaSusDiscos() {
        val j = Escaner.escanear(listOf(raiz("psx/Saga.m3u" to "Saga (Disc 1).chd\nSaga (Disc 2).chd\n", "psx/Saga (Disc 1).chd" to "", "psx/Saga (Disc 2).chd" to "")))
        assertEquals(1, j.size)
        assertEquals(2, j.single().discos.size)
    }

    @Test fun juntaDiscosSinLista() {
        val j = Escaner.escanear(listOf(vacios("psx/Saga (Spain) (Disc 2).chd", "psx/Saga (Spain) (Disc 1).chd", "psx/Otro.chd"))).single { it.titulo == "Saga" }
        assertTrue(j.ruta.endsWith("(Disc 1).chd"))
        assertEquals(2, j.discos.size)
    }

    @Test fun noJuntaEdicionesDistintas() {
        assertEquals(2, Escaner.escanear(listOf(vacios("gba/Uno (Europe).gba", "gba/Uno (USA).gba"))).size)
    }

    @Test fun descartaActualizacionesDeSwitch() {
        val j = Escaner.escanear(listOf(vacios("switch/Uno [0100AAAABBBB0000][v0].nsp", "switch/Uno [0100AAAABBBB0800][v65536].nsp", "switch/Uno [0100AAAABBBB1001][v0].nsp", "switch/Dos [v131072].nsp", "switch/Tres (DLC).nsp", "switch/Cuatro.xci")))
        assertEquals(listOf("Cuatro", "Uno"), j.map { it.titulo })
        assertFalse(Escaner.esContenidoExtra("Update Quest.nsp"))
    }

    @Test fun reconoceCarpetasDePs3() {
        val j = Escaner.escanear(listOf(vacios("ps3/Uno.ps3/PS3_GAME/", "ps3/BLES00000/PS3_GAME/", "ps3/Tres.iso")))
        assertEquals(listOf("BLES00000", "Tres", "Uno"), j.map { it.titulo })
    }

    @Test fun limpiaTitulos() {
        assertEquals("The Legend of Algo - Dos", Escaner.titulo("Legend of Algo, The - Dos (Europe) (En,Es) [!]"))
        assertEquals("Un juego", Escaner.titulo("Un_juego (Spain)"))
        assertEquals("(Demo)", Escaner.titulo("(Demo)"))
        assertEquals("CD Algo", Escaner.titulo("CD Algo"))
    }

    @Test fun juegosDeXbox360() {
        val r = kotlin.io.path.createTempDirectory("x360").toFile()
        fun nuevo(ruta: String, datos: ByteArray = ByteArray(1)) = File(r, "xbox360/$ruta").apply { parentFile.mkdirs(); writeBytes(datos) }
        fun tienda(clase: Int, titulo: String) = java.nio.ByteBuffer.allocate(0x1800).apply {
            put("LIVE".toByteArray()); putInt(0x344, clase); position(0x1691); put(titulo.toByteArray(Charsets.UTF_16BE))
        }.array()
        nuevo("Uno (Europe).iso"); nuevo("Dos/Default.xex"); nuevo("Dos/otro.xex"); nuevo("Dos/media/datos.xex")
        nuevo("Tres/4D5307E6/00007000/ABCDEF01", tienda(0x7000, "El Tercero")); nuevo("Tres/4D5307E6/00007000/ABCDEF01.data/Data0000", tienda(0x7000, "No"))
        nuevo("Tres/4D5307E6/00000002/EXTRA", tienda(2, "Un extra")); nuevo("LEEME"); nuevo("corto", "LIVE".toByteArray())
        val j = Escaner.escanear(listOf(r)).associateBy { it.titulo }
        assertEquals(setOf("Uno", "Dos", "El Tercero"), j.keys)
        assertEquals("Dos", j.getValue("Dos").nombreArchivo)
        val c = catalogo().associateBy { it.id }
        val xen = Emuladores.orden(Instalado(c.getValue("xendroid"), "xendroid.compose"), j.getValue("Dos"))
        assertEquals(mapOf<String, Any>("game_uri" to File(r, "xbox360/Dos/Default.xex").path), xen.extras)
        assertEquals(null, xen.archivoUri)
        val ax = Emuladores.orden(Instalado(c.getValue("ax360e"), "aenu.ax360e.free"), j.getValue("Uno"))
        assertEquals("game_uri", ax.extraUri); assertTrue(ax.soloExtra)
        r.deleteRecursively()
    }

    @Test fun elCatalogoCubreTusConsolas() {
        val c = catalogo()
        assertEquals(c.size, c.map { it.id }.toSet().size)
        val esperado = mapOf("switch" to "eden", "ps3" to "armsx3", "ps2" to "armsx2", "psx" to "armsx1", "psp" to "ppsspp", "3ds" to "azahar", "nds" to "watermelon")
        esperado.forEach { (consola, id) -> assertEquals(id, c.first { consola in it.consolas }.id, consola) }
        c.flatMap { it.consolas }.forEach { assertTrue(Consolas.porId(it) != null, it) }
        c.filter { it.entrega == Entrega.RETROARCH }.forEach { e -> e.consolas.forEach { assertTrue(it in e.nucleos, it) } }
    }

    @Test fun eligeLosInstaladosEnOrden() {
        val c = catalogo()
        val instalados = listOf("org.azahar_emu.azahar", "io.github.rfandango.azahar", "dev.nxnative.android.peanuts", "dev.eden.eden_emulator", "dev.eden.eden_nightly")
        assertEquals(listOf("io.github.rfandango.azahar", "org.azahar_emu.azahar"), Emuladores.disponibles(c, "3ds", instalados).map { it.paquete })
        assertEquals(listOf("dev.eden.eden_nightly", "dev.eden.eden_emulator", "dev.nxnative.android.peanuts"), Emuladores.disponibles(c, "switch", instalados).map { it.paquete })
        assertTrue(Emuladores.disponibles(c, "ps2", instalados).isEmpty())
    }

    @Test fun preparaCadaTipoDeOrden() {
        val c = catalogo().associateBy { it.id }
        val eden = Emuladores.orden(Instalado(c.getValue("eden"), "dev.eden.eden_nightly"), Juego("a", "Uno", "switch", "/r/Uno.nsp"))
        assertEquals("/r/Uno.nsp", eden.archivoUri)
        assertTrue(eden.extras.isEmpty())
        val azahar = Emuladores.orden(Instalado(c.getValue("azahar"), "io.github.rfandango.azahar"), Juego("b", "Dos", "3ds", "/r/Dos.cci"))
        assertTrue(azahar.extras.isEmpty())
        assertEquals("/r/Dos.cci" to "application/octet-stream", azahar.archivoUri to azahar.tipo)
        val retro = Emuladores.orden(Instalado(c.getValue("retroarch"), "com.retroarch.aarch64"), Juego("c", "Tres", "gba", "/r/Tres.gba"))
        assertEquals("/data/data/com.retroarch.aarch64/cores/mgba_libretro_android.so", retro.extras["LIBRETRO"])
    }

    @Test fun elCursorRecorreZonasYRejillas() {
        val z = listOf(Zona("fila", 6, 6), Zona("rejilla", 7, 4, 2))
        assertEquals(Cursor(0, 0), Cursor(0, 0).mover(Direccion.IZQUIERDA, z))
        assertEquals(Cursor(1, 3), Cursor(0, 5).mover(Direccion.ABAJO, z))
        assertEquals(Cursor(1, 6), Cursor(1, 3).mover(Direccion.ABAJO, z))
        assertEquals(Cursor(1, 6), Cursor(1, 6).mover(Direccion.ABAJO, z))
        assertEquals(Cursor(1, 3), Cursor(1, 3).mover(Direccion.DERECHA, z))
        assertEquals(Cursor(0, 5), Cursor(1, 3).mover(Direccion.ARRIBA, z))
        assertEquals(Cursor(1, 0), Cursor(0, 2).ajustar(listOf(Zona("vacia", 0, 1), Zona("otra", 3, 1))))
        assertEquals(Cursor(), Cursor(2, 9).ajustar(emptyList()))
    }

    @Test fun desplazamientoHorizontal() {
        // Dos filas: 0 2 4 / 1 3
        val z = listOf(Zona("r", 5, 2, 2, Desplazamiento.HORIZONTAL))
        assertEquals(2, Cursor(0, 0).mover(Direccion.DERECHA, z).indice)
        assertEquals(1, Cursor(0, 0).mover(Direccion.ABAJO, z).indice)
        assertEquals(4, Cursor(0, 3).mover(Direccion.DERECHA, z).indice)
        assertEquals(4, Cursor(0, 4).mover(Direccion.DERECHA, z).indice)
        assertEquals(1, Cursor(0, 3).mover(Direccion.IZQUIERDA, z).indice)
    }

    @Test fun desplazamientoPorPaginas() {
        // Páginas de 3 x 2 con 8 elementos: 0 1 2 / 3 4 5 | 6 7
        val z = listOf(Zona("r", 8, 3, 2, Desplazamiento.PAGINAS), Zona("pie", 2, 2))
        assertEquals(6, Cursor(0, 2).mover(Direccion.DERECHA, z).indice)
        assertEquals(2, Cursor(0, 6).mover(Direccion.IZQUIERDA, z).indice)
        assertEquals(7, Cursor(0, 5).mover(Direccion.DERECHA, z).indice)
        assertEquals(Cursor(1, 1), Cursor(0, 5).mover(Direccion.ABAJO, z))
        assertEquals(Cursor(0, 5), Cursor(1, 1).mover(Direccion.ARRIBA, z))
        assertEquals(4, Cursor(0, 1).mover(Direccion.ABAJO, z).indice)
    }

    @Test fun todoElementoSeAlcanzaConElMando() {
        for (flujo in Desplazamiento.entries) for (col in 1..5) for (fil in 1..4) for (n in 1..23) {
            val z = listOf(Zona("r", n, col, fil, flujo))
            val vistos = mutableSetOf(0)
            val cola = ArrayDeque(listOf(Cursor(0, 0)))
            while (cola.isNotEmpty()) {
                val a = cola.removeFirst()
                Direccion.entries.forEach { d -> a.mover(d, z).let { b -> if (vistos.add(b.indice)) cola.add(b) } }
            }
            assertEquals(n, vistos.size, "$flujo $col x $fil con $n")
        }
    }

    @Test
    fun losTitulosVanPorNumeroYSinTildes() {
        val titulos = listOf("Zelda", "Yakuza 10", "Órbita", "Yakuza 2", "The Orden", "Yakuza 0", "Año 007", "Año 8", "Pilotos")
        assertEquals(listOf("Año 007", "Año 8", "Órbita", "The Orden", "Pilotos", "Yakuza 0", "Yakuza 2", "Yakuza 10", "Zelda"), titulos.sortedBy(Escaner::claveOrden))
    }

    @Test
    fun soloEsNuevoLoQueNoEstaba() {
        fun j(id: String, ruta: String) = Juego(id, id, "psp", ruta)
        assertEquals(listOf("c"), Escaner.nuevos(listOf(j("a", "/1/a"), j("b", "/1/b")), listOf(j("a", "/2/a"), j("c", "/1/c"))).map { it.id })
    }

    @Test
    fun copiarUnJuegoCambiaLaHuella() {
        val raiz = java.nio.file.Files.createTempDirectory("huella").toFile()
        try {
            val psp = java.io.File(raiz, "psp").apply { mkdirs() }
            val antes = Escaner.huella(listOf(raiz))
            assertEquals(antes, Escaner.huella(listOf(raiz)))
            java.io.File(psp, "Uno.iso").writeText("x")
            assertTrue(antes != Escaner.huella(listOf(raiz)))
        } finally { raiz.deleteRecursively() }
    }

    @Test
    fun buscarEnAjustesYConsolas() {
        assertTrue(Buscar.casa("Logo y título", "titu"))
        assertTrue(Buscar.casa("Logo y título", "logo y"))
        assertTrue(Buscar.casa("PlayStation 2", "station") .not())
        assertTrue(Buscar.casa("PlayStation 2", "playstation 2"))
        assertTrue(Buscar.casa("Carátulas grandes", " CARATULAS "))
        assertTrue(!Buscar.casa("Carátulas grandes", "grandes caratulas"))
        assertTrue(!Buscar.casa("Reloj", " ") && !Buscar.casa("Reloj", "·"))
    }

    /** Lo que se propone al configurar tiene que poder instalarse y abrir los juegos de esa consola. */
    @Test fun recomendados() {
        val json = listOf("../app/src/main/assets/emuladores.json", "app/src/main/assets/emuladores.json").map(::File).first { it.exists() }.readText()
        val emuladores = Emuladores.leer(json)
        val apps = Emuladores.leerApps(json)
        for (dos in listOf(false, true)) {
            val r = Emuladores.leerRecomendados(json, dos)
            assertEquals((Consolas.todas.map { it.id } - Consolas.ANDROID + "streaming").toSet(), r.keys)
            r.forEach { (consola, paquete) ->
                val e = emuladores.firstOrNull { paquete in it.origenes }
                assertTrue(e != null || apps[paquete]?.nombre != null, "$consola: $paquete no se puede instalar")
                if (e != null) assertTrue(consola in e.consolas, "$paquete no abre $consola")
                if (e != null && e.nucleos.isNotEmpty()) assertTrue(consola in e.nucleos, "$paquete no tiene núcleo de $consola")
            }
        }
        assertEquals("me.magnum.melonds", Emuladores.leerRecomendados(json, false)["nds"])
        assertEquals("me.magnum.melondualds", Emuladores.leerRecomendados(json, true)["nds"])
    }
}
