package com.bisel.nucleo

object Consolas {
    const val ANDROID = "android"

    private val comprimidos = setOf("zip", "7z")

    private fun c(
        id: String,
        nombre: String,
        corto: String,
        carpetas: String,
        extensiones: String,
        exclusivas: String = "",
        dosPantallas: Boolean = false,
        libretro: String? = null
    ) = Consola(
        id = id,
        nombre = nombre,
        corto = corto,
        carpetas = (carpetas.split(' ') + id).filter { it.isNotBlank() }.map(::normalizar).toSet(),
        extensiones = extensiones.split(' ').toSet() + comprimidos,
        exclusivas = exclusivas.split(' ').filter { it.isNotBlank() }.toSet(),
        dosPantallas = dosPantallas,
        libretro = libretro
    )

    val todas: List<Consola> = listOf(
        c("switch", "Nintendo Switch", "Switch", "nintendoswitch ns nsw", "nsp xci nsz xcz nro nup nutshell", "nsp xci nsz xcz nup nutshell"),
        c("switch2", "Nintendo Switch 2", "Switch 2", "nintendoswitch2 ns2 nsw2", "nup nutshell nsp xci"),
        c("ps3", "PlayStation 3", "PS3", "playstation3 sonyplaystation3", "iso pkg ps3 chd", libretro = "Sony - PlayStation 3"),
        // Lo descargado de su tienda no lleva extensión: el escáner lo reconoce por dentro.
        c("xbox360", "Xbox 360", "X360", "x360 microsoftxbox360", "iso xex zar", "xex", libretro = "Microsoft - Xbox 360"),
        c("ps2", "PlayStation 2", "PS2", "playstation2 sonyplaystation2", "iso chd cso zso bin cue gz m3u", libretro = "Sony - PlayStation 2"),
        c("psx", "PlayStation", "PS1", "ps ps1 psone psx playstation playstation1 sonyplaystation", "chd cue bin iso img pbp ecm m3u mds ccd", libretro = "Sony - PlayStation"),
        c("psp", "PSP", "PSP", "playstationportable sonyplaystationportable", "iso cso pbp chd zso", "cso", libretro = "Sony - PlayStation Portable"),
        c("vita", "PlayStation Vita", "Vita", "psvita playstationvita", "vpk psvita", "vpk psvita", libretro = "Sony - PlayStation Vita"),
        c("3ds", "Nintendo 3DS", "3DS", "n3ds nintendo3ds newnintendo3ds", "3ds cci cia cxi app 3dsx zcci zcia zcxi", "3ds cci cia cxi 3dsx zcci zcia zcxi", dosPantallas = true, libretro = "Nintendo - Nintendo 3DS"),
        c("nds", "Nintendo DS", "NDS", "ds nintendods dsi nintendodsi", "nds dsi ids srl", "nds dsi ids", dosPantallas = true, libretro = "Nintendo - Nintendo DS"),
        c("gba", "Game Boy Advance", "GBA", "gameboyadvance", "gba agb", "gba agb", libretro = "Nintendo - Game Boy Advance"),
        c("gbc", "Game Boy Color", "GBC", "gameboycolor", "gbc cgb", "gbc cgb", libretro = "Nintendo - Game Boy Color"),
        c("gb", "Game Boy", "GB", "gameboy dmg", "gb sgb", "gb sgb", libretro = "Nintendo - Game Boy"),
        c("wiiu", "Wii U", "Wii U", "nintendowiiu", "wua wux wud rpx", "wua wux wud rpx", libretro = "Nintendo - Wii U"),
        c("wii", "Wii", "Wii", "nintendowii", "wbfs rvz iso wad gcz ciso wia m3u", "wbfs", libretro = "Nintendo - Wii"),
        c("gc", "GameCube", "GC", "gamecube ngc nintendogamecube gcn", "rvz iso gcm gcz ciso wia m3u", "gcm", libretro = "Nintendo - GameCube"),
        c("n64", "Nintendo 64", "N64", "nintendo64", "z64 n64 v64", "z64 n64 v64", libretro = "Nintendo - Nintendo 64"),
        c("snes", "Super Nintendo", "SNES", "supernintendo superfamicom sfc sfam supernes", "sfc smc fig swc", "sfc smc", libretro = "Nintendo - Super Nintendo Entertainment System"),
        c("nes", "NES", "NES", "famicom fc nintendo nintendoentertainmentsystem nesfamicom", "nes fds unf unif", "nes fds", libretro = "Nintendo - Nintendo Entertainment System"),
        c("dreamcast", "Dreamcast", "DC", "dc segadreamcast", "gdi cdi chd cue m3u", "gdi cdi", libretro = "Sega - Dreamcast"),
        c("saturn", "Saturn", "Saturn", "segasaturn", "chd cue bin iso ccd mds m3u", libretro = "Sega - Saturn"),
        c("megadrive", "Mega Drive", "MD", "genesis md segamegadrive segagenesis genesisslashmegadrive segamegadrivegenesis", "md gen smd bin", "md gen smd", libretro = "Sega - Mega Drive - Genesis"),
        c("mastersystem", "Master System", "SMS", "sms segamastersystem segamastersystemmarkiii mastersystemmarkiii", "sms", "sms", libretro = "Sega - Master System - Mark III"),
        c("gamegear", "Game Gear", "GG", "gg segagamegear", "gg", "gg", libretro = "Sega - Game Gear"),
        c("arcade", "Arcade", "Arcade", "mame fbneo fba neogeo cps1 cps2 cps3", "chd"),
        // Sin comprimidos: aquí solo cuentan las entradas que exportan las apps de PC.
        c("pc", "PC", "PC", "windows win steam gog epic amazon gamenative gamehub droiddeck butterpollo nightjar moonlight artemis streaming pcgames", "steam", "steam gog epic amazon pcgame art droiddeck steamappid xbox ubisoft ea rockstar battlenet itch gamejolt")
            .copy(extensiones = JuegosPc.extensiones),
        // Se juega a distancia: sus juegos los pone el usuario desde PXPlay.
        c("ps5", "PlayStation 5", "PS5", "playstation5 sonyplaystation5", "").copy(extensiones = emptySet()),
        // Los juegos instalados en Android. No tiene carpeta: /sdcard/Android no es de ROMs.
        c(ANDROID, "Android", "Android", "", "").copy(carpetas = emptySet(), extensiones = emptySet())
    )

    private val porId = todas.associateBy { it.id }
    private val porCarpeta = buildMap { todas.forEach { k -> k.carpetas.forEach { putIfAbsent(it, k) } } }
    private val porExtension = buildMap { todas.forEach { k -> k.exclusivas.forEach { putIfAbsent(it, k) } } }

    fun porId(id: String): Consola? = porId[id]

    fun porCarpeta(nombre: String): Consola? = porCarpeta[normalizar(nombre)]

    fun porExtensionExclusiva(extension: String): Consola? = porExtension[extension.lowercase()]

    /** "Nintendo 3DS", "nintendo-3ds" y "nintendo_3ds" son la misma carpeta. */
    fun normalizar(nombre: String): String = nombre.lowercase().filter { it.isLetterOrDigit() }
}
