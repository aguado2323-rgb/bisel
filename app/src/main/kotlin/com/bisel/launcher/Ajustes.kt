package com.bisel.launcher

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.bisel.nucleo.Arte
import com.bisel.nucleo.Desplazamiento
import com.bisel.nucleo.Dibujo
import com.bisel.nucleo.Destino
import com.bisel.nucleo.Diario
import com.bisel.nucleo.Equipo
import com.bisel.nucleo.Idioma
import com.bisel.nucleo.Origen
import com.bisel.nucleo.Region
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject

enum class Tema(val nombre: String, val lema: String) {
    ESCAPARATE("Escaparate", "El arte del juego manda y se funde con el fondo."),
    VITRINA("Vitrina", "Carátulas grandes sobre fondo liso."),
    CARTEL("Cartel", "El arte entero, como un póster, y listas para elegir."),
    PANORAMICO("Panorámico", "Todo en horizontal, con imágenes anchas."),
    TIPOGRAFICO("Tipográfico", "Sin imágenes: letra enorme y listas.")
}

/** Color de lo que destaca. Cada uno tiene un tono para el negro y otro, más oscuro, para el claro. */
enum class Acento(val nombre: String, val oscuro: Long, val claro: Long) {
    NARANJA("Naranja", 0xFFFF7033, 0xFFB53C06),
    ROJO("Rojo", 0xFFFF5A5F, 0xFFBF2130),
    ROSA("Rosa", 0xFFFF74B1, 0xFFAD2269),
    VIOLETA("Violeta", 0xFFAE92FF, 0xFF6440C9),
    AZUL("Azul", 0xFF62A8FF, 0xFF1B5FBD),
    TURQUESA("Turquesa", 0xFF35D0C0, 0xFF0B7168),
    VERDE("Verde", 0xFF6CD66A, 0xFF25732A),
    AMARILLO("Amarillo", 0xFFFFC83D, 0xFF7E5B00),
    NEUTRO("Sin color", 0xFFF5F5F2, 0xFF131314),
    PROPIO("Propio", 0xFFF5F5F2, 0xFF131314)
}

/** De dónde sale el color de lo seleccionado. */
enum class Tinte(val nombre: String) { TEXTO("Blanco o negro"), ACENTO("Como el acento"), PALETA("De la paleta"), PROPIO("Propio") }

/** Cómo se señala lo seleccionado. Automática: marco en las carátulas y relleno en las listas. */
enum class Marca(val nombre: String, val lema: String) {
    AUTOMATICA("Automática", "Marco en las carátulas y relleno en las listas."), MARCO("Marco", "Un borde alrededor."),
    RELLENO("Relleno", "Una placa de color detrás."), RESPLANDOR("Resplandor", "Un halo suave del color elegido."), LINEA("Línea", "Una raya debajo de las carátulas y a la izquierda en las listas.")
}

enum class Tono(val nombre: String) { PURO("Puro"), GRIS("Gris"), FRIO("Frío"), CALIDO("Cálido") }

enum class Tipografia(val nombre: String) { ARCHIVO("La de Bisel"), ESTRECHA("La de Bisel, estrecha"), ANCHA("La de Bisel, ancha"), SISTEMA("La de Android"), FIJA("De ancho fijo") }

/** El idioma de Bisel. El nombre de cada uno, en el suyo. */
enum class Lengua(val nombre: String) { SISTEMA("El del sistema"), ESPANOL(com.bisel.nucleo.Textos.tal("Español")), INGLES(com.bisel.nucleo.Textos.tal("English")) }

enum class Trazo(val nombre: String, val suma: Int) { FINO("Fino", -100), NORMAL("Normal", 0), GRUESO("Grueso", 120) }

/** Cómo se pasa de una pantalla a otra. */
enum class Transicion(val nombre: String, val lema: String) {
    CASCADA("En cascada", "Las carátulas y los datos llegan uno detrás de otro."),
    FUNDIDO("Fundido", "Una se desvanece mientras aparece la otra."), DESLIZAR("Deslizar", "Entra por un lado y, al volver, por el contrario."),
    SUBIR("Subir", "La nueva sube desde abajo."), ACERCAR("Acercar", "La nueva crece desde dentro; al volver, se aleja."),
    CORTINA("Cortina", "La nueva se descubre de lado a lado."), NINGUNA("Ninguna", "Cambia al instante.")
}

/** Cómo cambia el arte grande al pasar de un juego a otro. */
enum class CambioArte(val nombre: String) { EMPUJAR("Empujar"), FUNDIDO("Fundido"), DESLIZAR("Deslizar"), ACERCAR("Acercar despacio"), CORTE("Al instante") }

/** Qué se ve en la casilla de cada consola. */
/** Lo que se ve en grande al ponerse sobre una consola. */
enum class FondoConsola(val nombre: String) { CONSOLA("La propia consola"), LOGO("Solo su logo"), JUEGOS("Un juego suyo") }

enum class ImagenConsola(val nombre: String) { JUEGOS("Carátula de un juego"), DIBUJO("Dibujo"), FOTO("Foto"), ICONO("Icono"), LOGO("Logo"), FOTO_LOGO("Foto y logo"), NOMBRE("Solo el nombre");
    val conFoto get() = this == FOTO || this == FOTO_LOGO
    val conLogo get() = this == LOGO || this == FOTO_LOGO
}

/** Cómo se ven los juegos dentro de una consola. */
enum class VistaJuegos(val nombre: String) { CUADRICULA("Carátulas"), LISTA("Lista") }

/** Cómo se colocan las consolas en el inicio de Escaparate. */
enum class Colocacion(val nombre: String) { AUTOMATICA("Automático"), FILA("En una fila"), CUADROS("En cuadrados") }

/** Qué se ve detrás de un juego que no tiene hero. */
enum class SinHero(val nombre: String, val lema: String) {
    CARATULA("Su carátula difuminada", "Los colores del juego, sin distraer."), CAPTURA("Una captura", "Una pantalla del juego, si la hay."), CONSOLA("Su consola", "La foto de la consola a la que pertenece.")
}

/** Dónde se pone el logo o el título sobre el arte. */
enum class Sitio(val nombre: String, val h: Float = 0f, val v: Float = 0f) {
    TEMA("Lo decide el tema"), CENTRO("En el centro"), ABAJO("Abajo, en el centro", 0f, 1f), ABAJO_IZQUIERDA("Abajo a la izquierda", -1f, 1f), ABAJO_DERECHA("Abajo a la derecha", 1f, 1f),
    IZQUIERDA("A la izquierda", -1f, 0f), DERECHA("A la derecha", 1f, 0f), ARRIBA("Arriba, en el centro", 0f, -1f), ARRIBA_IZQUIERDA("Arriba a la izquierda", -1f, -1f), ARRIBA_DERECHA("Arriba a la derecha", 1f, -1f)
}

/** Qué parte de un hero se ve cuando no cabe entero. */
enum class Encuadre(val nombre: String, val lema: String, val sesgo: Float = 0f) {
    AUTOMATICO("Automático", "Busca dónde está lo importante de la imagen."), IZQUIERDA("Izquierda", "La parte izquierda de la imagen.", -1f), CENTRO("Centro", "Siempre el centro."),
    DERECHA("Derecha", "La parte derecha de la imagen.", 1f), ENTERO("Entero", "Se ve todo el ancho, con la misma imagen difuminada detrás.")
}

/** Con qué imagen y con qué forma se ven los juegos de una sección. */
enum class ArteSeccion(val nombre: String, val lema: String, val arte: Arte? = null, val forma: Forma? = null) {
    IGUAL("Como los demás", "Lo que esté puesto en Aspecto, Imágenes."),
    CUADRADOS("Cuadrados", "La carátula recortada en un cuadrado.", Arte.PORTADA, Forma.CUADRADA),
    CARATULAS("Carátulas", "La carátula entera, más alta que ancha.", Arte.PORTADA, Forma.ALTA),
    LOGOS("Logos", "Solo el logo de cada juego. Si le falta, su nombre escrito.", Arte.LOGO),
    HEROS("Heros", "La imagen ancha de cada juego. Si le falta, su carátula.", Arte.FONDO),
    ICONOS("Iconos", "El icono de cada juego. Si le falta, su carátula.", Arte.ICONO, Forma.CUADRADA)
}

/** Cómo se reparte PC, Streaming o PS5. */
@Serializable
data class Seccion(
    /** Los juegos, en cuadrícula en vez de en una fila. */
    val cuadros: Boolean = false, val columnas: Int = 0, val filas: Int = 0,
    /** El alto de la fila, en tanto por ciento de lo que cabe. */
    val tamano: Int = 100,
    val aparatos: Boolean = true, val apps: Boolean = true, val aparatosAntes: Boolean = false,
    val arte: ArteSeccion = ArteSeccion.IGUAL,
    /** El nombre debajo de cada juego. Nulo: como en el resto. */
    val nombres: Boolean? = null
) {
    companion object { val TAMANO = 50..100 }
}

/** Un juego de PS5 que se abre con un widget de PXPlay. */
@Serializable
data class JuegoPs5(val widget: Int, val nombre: String, /** Qué parte del widget se pulsa. -1: la que parezca de jugar. */ val toque: Int = -1)

/** Las filas del inicio, además de Seguir jugando y Consolas. */
enum class FilaInicio(val nombre: String, val lema: String) {
    FAVORITOS("Favoritos", "Los que has marcado con X."), EMPEZAR("Por empezar", "Unos cuantos que aún no has abierto. Cambian cada día."), MAS("Más jugados", "A los que has dedicado más tiempo.")
}

/** Qué juegos de una consola se ven. */
enum class Filtro(val nombre: String) { TODOS("Todos"), AQUI("En la consola"), RECIENTES("Jugados"), FAVORITOS("Favoritos"), EMPEZAR("Sin empezar") }

/** Fondos animados que dibuja Bisel, sin archivos. */
enum class Animado(val nombre: String) { ONDAS("Ondas"), AURORA("Aurora"), NIEBLA("Niebla"), LUCES("Luces"), TRAMA("Trama") }

enum class Forma(val nombre: String, val proporcion: Float?) {
    CONSOLA("Como la caja original", null), VERTICAL("Vertical", .75f), ALTA("Alta", .667f), CUADRADA("Cuadrada", 1f), ANCHA("Ancha", 1.45f)
}

enum class Esquinas(val nombre: String, val radio: Int) { RECTAS("Rectas", 0), SUAVES("Suaves", 7), REDONDAS("Redondas", 16) }

enum class Fondo(val nombre: String, val lema: String) {
    LISO("Liso", "Solo el color del tema."), VELADO("Arte difuminado", "Toma el color del juego elegido."), IMAGEN("Imagen o vídeo", "Un archivo tuyo o el fondo de un juego. Admite vídeo, GIF y WebP animado."),
    LAMINA("De Bisel", "Dibujos inspirados en videojuegos y consolas, con una versión para cada pantalla."), ANIMADO("Animado", "Dibujado por Bisel, con el color de acento."), ANDROID("El de Android", "El fondo de pantalla de la consola, también si es animado.")
}

enum class OrdenJuegos(val nombre: String) { TITULO("Por título"), RECIENTE("Último jugado"), TIEMPO("Más jugado"), ANO("Por año") }

enum class Ritmo(val nombre: String, val milis: Int) {
    LENTO("Lentas", 420), NORMAL("Normales", 220), RAPIDO("Rápidas", 110), NINGUNO("Sin animaciones", 0);

    /** Para lo que nunca debe pasar de [tope]: paneles, preguntas y avisos. Sin animaciones, cero. */
    fun hasta(tope: Int): Int = milis.coerceAtMost(tope)

    /** Lo que tarda en destacarse lo elegido. Se ve cien veces al día: la mitad que una transición. */
    val foco: Int get() = milis * 6 / 11

    /** Abrir un juego y volver de él. Al abrir, el emulador se lanza a los 450 ms: tiene que haber acabado antes. */
    val abrir: Int get() = (milis * 3 / 2).coerceAtMost(360)

    /** El arte que pasa de una pantalla a la otra. Es lo que más espacio recorre, y el emulador espera a que llegue. */
    val cruzar: Int get() = (milis * 15 / 8).coerceAtMost(640)

    /**
     * Cuánto se ve el arte antes de llamar al emulador, contando lo que se tarda en prepararlo: con menos parecería un
     * parpadeo. [cruza]: pasa de una pantalla a la otra. Sin animaciones no hay nada que enseñar y no se espera.
     */
    fun hastaLanzar(cruza: Boolean): Int = if (this == NINGUNO) 0 else if (cruza) maxOf(450, cruzar + 90) else 450

    /** Lo que aún hay que esperar cuando prepararlo ha tardado [llevado] milisegundos. */
    fun faltaParaLanzar(llevado: Long, cruza: Boolean): Long = (hastaLanzar(cruza) - llevado).coerceAtLeast(0)
}

/** Los fondos que trae Bisel. Cada uno es también un tema: lleva sus colores, su letra, sus esquinas y su forma de señalar lo elegido. */
enum class Lamina(
    val nombre: String, val lema: String, val color: Int, val oscuro: Boolean = true, val tono: Tono = Tono.PURO, val esquinas: Esquinas = Esquinas.SUAVES,
    val letra: Tipografia = Tipografia.ARCHIVO, val marca: Marca = Marca.AUTOMATICA, /** Cuánto se oscurece para que se lea lo de encima. */ val velo: Int = 35
) {
    PORTATIL("Portátil de 8 bits", "Unos pocos verdes y puntos que se ven.", 0xB7C46A, esquinas = Esquinas.RECTAS, letra = Tipografia.FIJA, marca = Marca.MARCO, velo = 45),
    PLATAFORMAS("Plataformas", "Un nivel de 16 bits al anochecer.", 0x4FD8E8, tono = Tono.FRIO, esquinas = Esquinas.RECTAS, velo = 40),
    RECREATIVA("Recreativa", "Naves en un monitor de tubo.", 0xFF5B7F, esquinas = Esquinas.RECTAS, letra = Tipografia.ESTRECHA, velo = 20),
    CARRERAS("Carreras", "Última curva con el sol de frente.", 0xFF9A5A, letra = Tipografia.ANCHA, velo = 40),
    VECTORIAL("Vectorial", "Líneas de luz sobre negro puro.", 0x2EE6A0, esquinas = Esquinas.RECTAS, letra = Tipografia.ESTRECHA, marca = Marca.LINEA, velo = 15),
    POLIGONOS("32 bits", "Un valle de pocos polígonos y mucha niebla.", 0xF5B58E, tono = Tono.FRIO, esquinas = Esquinas.RECTAS, velo = 50),
    MAZMORRA("Mazmorra", "Antorchas, piedra y algún cofre.", 0xFFB53A, tono = Tono.CALIDO, marca = Marca.MARCO, velo = 30),
    ESTRATEGIA("Estrategia", "Un tablero por turnos, casilla a casilla.", 0xFFCF5A, tono = Tono.FRIO, velo = 35),
    RADAR("Radar", "La interfaz de una misión.", 0x7FE3FF, tono = Tono.FRIO, esquinas = Esquinas.RECTAS, letra = Tipografia.ESTRECHA, marca = Marca.LINEA, velo = 15),
    DISCO("Disco", "El brillo de un juego recién sacado de la caja.", 0xC9B8FF, tono = Tono.GRIS, esquinas = Esquinas.REDONDAS, velo = 20),
    PLACA("Placa base", "Lo que hay dentro de una consola.", 0xFFC14A, esquinas = Esquinas.RECTAS, letra = Tipografia.FIJA, velo = 35),
    VIDRIO("Vidrio", "Las tarjetas de una interfaz de ahora.", 0xC4AEFF, tono = Tono.FRIO, esquinas = Esquinas.REDONDAS, marca = Marca.RESPLANDOR, velo = 20),
    MAPA("Mapa del mundo", "Claro. El plano que venía con el juego.", 0x9C3423, oscuro = false, tono = Tono.CALIDO, velo = 45),
    COLECCION("Colección", "Claro. Cartuchos, mandos, discos y monedas.", 0x2F5FD0, oscuro = false, tono = Tono.FRIO, esquinas = Esquinas.REDONDAS, velo = 40);

    fun archivo(grande: Boolean) = "file:///android_asset/fondos/${name.lowercase()}${if (grande) "" else "-2"}.webp"
}

/** Lo que un tema cambia, para poder volver a como estaba. */
@Serializable
data class SinTema(
    val fondo: Fondo, val oscuro: Boolean, val tono: Tono, val acento: Acento, val acentoPropio: Int, val seleccion: Tinte, val esquinas: Esquinas, val tipografia: Tipografia, val marca: Marca,
    val velo: Int, val desenfoque: Int, val lugar: Lugar, val pequena: FondoPropio?
)

/** El fondo de la pantalla pequeña cuando no es el mismo que el de la grande. */
@Serializable
data class FondoPropio(val fondo: Fondo = Fondo.LISO, val animado: Animado = Animado.ONDAS, val velo: Int = 35, val desenfoque: Int = 0, val lamina: Lamina = Lamina.PORTATIL)

enum class Lugar(val nombre: String) { TODAS("Las dos"), ARRIBA("Solo arriba"), ABAJO("Solo abajo") }

enum class Bienvenida(val nombre: String) { SONIDO("Con sonido"), SILENCIO("Sin sonido"), NO("No") }

/** Lo que se puede enseñar de un juego en su ficha. */
enum class DatoFicha(val nombre: String, val corto: String) {
    DESCRIPCION("Descripción", ""), JUGADO("Tiempo jugado", "Jugado"), ULTIMA("Última vez que jugaste", "Última vez"), DURA("Cuánto dura", "Dura"), LOGROS("Logros", "Logros"), PARTIDA("Estado de la partida", "Partida"),
    ANO("Año o fecha de salida", "Salió"), ESTUDIO("Estudio", "Estudio"), EDITORA("Editora", "Editora"), GENERO("Género", "Género"), JUGADORES("Jugadores", "Jugadores"), NOTA("Valoración", "Valoración"), EDAD("Edad recomendada", "Edad"), SAGA("Saga", "Saga"),
    REGION("Región del archivo", "Región"), EMULADOR("Emulador", "Emulador"), TAMANO("Tamaño del archivo", "Ocupa");

    companion object { val normales = setOf(DESCRIPCION, JUGADO, ULTIMA, DURA, LOGROS, PARTIDA, ANO, ESTUDIO, GENERO, JUGADORES, NOTA) }
}

/** De qué avisa la mosca. */
enum class Cosa(val nombre: String, val lema: String) {
    DATOS("Imágenes y datos", "Cuántos juegos lleva y cuántos le faltan."), DESCARGAS("Descargas", "Lo que baja de RomM o de la red, con su barra."),
    APPS("Emuladores y apps", "Lo que se está instalando y cuántas versiones nuevas hay."), CATALOGO("Catálogo de RomM", "Mientras lee tu servidor.")
}

@Serializable
data class Registro(
    val ultima: Long,
    /** Minutos en esta consola. */
    val minutos: Int,
    /** Minutos en las demás, por identificador de consola. */
    val otras: Map<String, Int> = emptyMap()
) {
    val total: Int get() = minutos + otras.values.sum()
}

/** Rendimiento y ventilador de las consolas AYN. Nulo: no tocar. */
@Serializable
data class Perfil(val rendimiento: Int? = null, val ventilador: Int? = null)

/** La partida de un juego y en qué punto coincidió con RomM por última vez. */
@Serializable
data class Partida(
    val emulador: String,
    /** Cómo se llama el juego en las carpetas del emulador. */
    val codigo: String = "",
    /** RetroArch y parecidos: la carpeta en la que está, cuando hay varias con el mismo nombre. */
    val carpeta: String? = null,
    val subida: String? = null, val vista: Long = 0,
    /** Ha cambiado aquí y en el servidor: tiene que elegir el usuario. */
    val conflicto: Boolean = false
)

@Serializable
data class EquipoGuardado(
    val nombre: String, val ps5: Boolean, val direccion: String, val mac: String = "",
    /** El que usan Nightjar, Artemis y Moonlight para reconocer al PC. */ val uuid: String = "", val usuario: String = "", /** Del certificado de su página. */ val huella: String = "",
    /** Cuándo se trajeron sus juegos. */ val traidos: Long = 0,
    /** Con qué nombre se guardan sus imágenes. Vacío: no tiene. */ val clave: String = "",
    /** El dibujo de su casilla: el nombre de un [Icono], «ninguno», o vacío para el de siempre. */ val icono: String = ""
) {
    val equipo get() = Equipo(nombre, if (ps5) Equipo.Tipo.PS5 else Equipo.Tipo.PC, direccion, mac)
}

@Serializable
data class OrigenGuardado(val nombre: String, val url: String, val tipo: Origen.Tipo, val apk: String? = null, val titulo: String? = null, val preliminares: Boolean = false, val version: String? = null) {
    val origen get() = Origen(url, tipo, apk, titulo, preliminares, version)
}

/** Lo jugado a un juego entre todas las consolas. Cada una solo cambia su cuenta, así que sumar dos veces es imposible. */
@Serializable
data class RegistroComun(val ultima: Long, val minutos: Map<String, Int>)

/** Lo que tiene sentido llevar de una consola a otra. */
@Serializable
data class Compartidos(
    val favoritos: Set<String> = emptySet(),
    val historial: Map<String, RegistroComun> = emptyMap(),
    val titulos: Map<String, String> = emptyMap(),
    val ocultos: Set<String> = emptySet(),
    /** Identifica el documento del servidor. */
    val id: String = ""
) {
    companion object {
        /** Mezcla a tres: lo que cada lado ha añadido o quitado desde la última vez que coincidieron. */
        fun mezclar(base: Compartidos, aqui: Compartidos, alli: Compartidos): Compartidos {
            fun conjunto(b: Set<String>, x: Set<String>, y: Set<String>) = (x + y) - (b - x) - (b - y)
            val titulos = (aqui.titulos.keys + alli.titulos.keys).mapNotNull { k ->
                val b = base.titulos[k]; val x = aqui.titulos[k]; val y = alli.titulos[k]
                (if (x != b) x else y)?.let { k to it }
            }.toMap()
            val historial = (aqui.historial.keys + alli.historial.keys).associateWith { k ->
                val x = aqui.historial[k]; val y = alli.historial[k]
                val consolas = x?.minutos.orEmpty().keys + y?.minutos.orEmpty().keys
                RegistroComun(maxOf(x?.ultima ?: 0, y?.ultima ?: 0), consolas.associateWith { c -> maxOf(x?.minutos?.get(c) ?: 0, y?.minutos?.get(c) ?: 0) })
            }
            return Compartidos(conjunto(base.favoritos, aqui.favoritos, alli.favoritos), historial, titulos, conjunto(base.ocultos, aqui.ocultos, alli.ocultos), alli.id)
        }
    }
}

/** Un archivo de ajustes o de estilo. Lleva escrito lo que es, para no confundir uno con otro. */
@Serializable
data class ArchivoBisel(val bisel: String, val consola: String = "", val ajustes: Ajustes) {
    fun texto(): String = Ajustes.json.encodeToString(this)

    companion object {
        const val AJUSTES = "ajustes"
        const val ESTILO = "estilo"

        fun leer(texto: String, tipo: String): ArchivoBisel? = runCatching { Ajustes.json.decodeFromString<ArchivoBisel>(texto) }.getOrNull()?.takeIf { it.bisel == tipo }
    }
}

/** Todo lo que el usuario puede cambiar, más favoritos e historial. Cero en filas o columnas es automático. */
@Serializable
data class Ajustes(
    // Aspecto
    val tema: Tema = Tema.ESCAPARATE,
    val oscuro: Boolean = true,
    val acento: Acento = Acento.NARANJA,
    val acentoPropio: Int = 0xFF7033,
    val tono: Tono = Tono.PURO,
    val fondo: Fondo = Fondo.LISO,
    val esquinas: Esquinas = Esquinas.SUAVES,
    // Selección
    val seleccion: Tinte = Tinte.TEXTO,
    val seleccionPaleta: Acento = Acento.AZUL,
    val seleccionPropia: Int = 0x62A8FF,
    val marca: Marca = Marca.AUTOMATICA,
    val grosor: Int = 3,
    /** Cuánto más pequeño se ve lo que no está seleccionado, y cuánto más apagado. En tanto por ciento. */
    val aumento: Int = 6,
    val atenuar: Int = 0,
    // Letra
    val letra: Int = 100,
    /** El dibujo de Bisel que se usa de fondo. */
    val lamina: Lamina = Lamina.PORTATIL,
    /** Cómo estaba todo antes de poner un tema. */
    val sinTema: SinTema? = null,
    /** Lo que mide todo, en tanto por ciento: textos, menús y carátulas. */
    val interfaz: Int = 100,
    /** Lo mismo en la pantalla pequeña, cuando se usan las dos. */
    val interfazChica: Int = 100,
    /** En PC, Streaming y PS5, la foto de la consola en grande. */
    val fotoAparatos: Boolean = true,
    val titulares: Int = 100,
    val tipografia: Tipografia = Tipografia.ARCHIVO,
    val trazo: Trazo = Trazo.NORMAL,
    // Movimiento
    val transicion: Transicion = Transicion.CASCADA,
    val cambioArte: CambioArte = CambioArte.EMPUJAR,
    val ritmo: Ritmo = Ritmo.NORMAL,
    // Fondo de pantalla
    val fondoAnimado: Animado = Animado.ONDAS,
    val fondoVelo: Int = 35,
    val fondoDesenfoque: Int = 0,
    val fondoLugar: Lugar = Lugar.TODAS,
    val fondoPequena: FondoPropio? = null,
    // Imágenes
    val imagenJuegos: Arte = Arte.PORTADA,
    val imagenConsolas: ImagenConsola = ImagenConsola.FOTO,
    val fondoConsolas: FondoConsola = FondoConsola.CONSOLA,
    val sinHero: SinHero = SinHero.CARATULA,
    val encuadre: Encuadre = Encuadre.AUTOMATICO,
    /** Los que llevan otro encuadre, por juego. */
    val encuadres: Map<String, Encuadre> = emptyMap(),
    val logoSitio: Sitio = Sitio.TEMA,
    val logoTamano: Int = 100,
    val logoPlaca: Boolean = false,
    val logoDatos: Boolean = true,
    /** Tamaño, en la pantalla grande, de la foto de cada consola y de su logo. */
    val consolaTamano: Int = 100,
    val consolaLogo: Int = 100,
    /** Alto de la carátula en grande del formato Vitrina, en tanto por ciento de lo que cabe. */
    val caratulaTamano: Int = 100,
    /** Cuánto se oscurece por la izquierda el arte de la pantalla grande, en tanto por ciento del ancho. */
    val franja: Int = 20,
    val dibujo: Dibujo = Dibujo.PLANO,
    val logos: Boolean = true,
    // Lo que se ve
    val pistas: Boolean = true,
    /** Con dos pantallas, también en el inicio, en las consolas y en la ficha. */
    val pistasSiempre: Boolean = false,
    val reloj: Boolean = true,
    val bateria: Boolean = true,
    val wifi: Boolean = true,
    val bluetooth: Boolean = true,
    // Distribución
    val columnasJuegos: Int = 0,
    val filasJuegos: Int = 0,
    val columnasConsolas: Int = 0,
    val consolasEn: Colocacion = Colocacion.AUTOMATICA,
    val filasConsolas: Int = 0,
    val desplazamiento: Desplazamiento = Desplazamiento.VERTICAL,
    val forma: Forma = Forma.CONSOLA,
    val titulosVisibles: Boolean = false,
    val rejillaConsola: Map<String, List<Int>> = emptyMap(),
    val vistaJuegos: VistaJuegos = VistaJuegos.CUADRICULA,
    /** Cómo se reparten PC, Streaming y PS5, por el nombre de su pestaña. */
    val secciones: Map<String, Seccion> = emptyMap(),
    /** Las consolas que se ven de otra manera. */
    val vistaConsola: Map<String, VistaJuegos> = emptyMap(),
    val ocultas: Set<String> = emptySet(),
    val ordenCategorias: List<String> = emptyList(),
    val ordenJuegos: OrdenJuegos = OrdenJuegos.TITULO,
    val pestanasOcultas: Set<Pestana> = emptySet(),
    val filasInicio: Set<FilaInicio> = setOf(FilaInicio.FAVORITOS, FilaInicio.EMPEZAR),
    /** Las pestañas para ver solo una parte de los juegos de una consola. */
    val filtros: Boolean = true,
    // Pantallas y controles
    val dosPantallas: Boolean = true,
    val intercambiar: Boolean = false,
    val botonesCambiados: Boolean = false,
    val escribirMovil: Boolean = true,
    /** Volumen de los sonidos de la interfaz. Cero: sin sonidos. */
    val volumenInterfaz: Int = 50,
    val vibracion: Boolean = false,
    /** A sobre un juego lo abre directamente, sin pasar por su ficha. */
    val jugarDirecto: Boolean = false,
    // Fondos elegidos, uno por pantalla. Son rutas de esta consola.
    val fondoArriba: String = "",
    val fondoAbajo: String = "",
    // Biblioteca
    /** Lo que el usuario ha dicho a mano: true, es un juego de Android; false, es una app. */
    val juegosAndroid: Map<String, Boolean> = emptyMap(),
    val appsOcultas: Set<String> = emptySet(),
    val raices: List<String> = emptyList(),
    val emuladorConsola: Map<String, String> = emptyMap(),
    val emuladorJuego: Map<String, String> = emptyMap(),
    val destinoJuego: Map<String, Destino> = emptyMap(),
    val perfiles: Map<String, Perfil> = emptyMap(),
    val favoritos: Set<String> = emptySet(),
    val historial: Map<String, Registro> = emptyMap(),
    val titulos: Map<String, String> = emptyMap(),
    val ocultos: Set<String> = emptySet(),
    /** Lo que el usuario quiere recordar de cada juego. */
    val notas: Map<String, String> = emptyMap(),
    /** Por dónde va cada manual o guía, por ruta. */
    val lecturas: Map<String, Lectura> = emptyMap(),
    // Carátulas y datos
    val fuentes: List<String> = listOf("romm", "steamgriddb", "screenscraper", "igdb", "libretro", "wikipedia", "libretrodb"),
    /** De más a menos preferida: carátulas, fechas y nombres de esa edición. */
    val regiones: List<Region> = Region.entries,
    val lengua: Lengua = Lengua.SISTEMA,
    /** En qué idioma se quieren las descripciones. Si no la hay, en inglés. */
    val idioma: Idioma = Idioma.ESPANOL,
    /** Buscar también la descripción y los datos, no solo las imágenes. */
    val buscarTexto: Boolean = true,
    /** Lo que enseña la ficha de un juego. */
    val datosFicha: Set<DatoFicha> = DatoFicha.normales,
    /** Renglones de la descripción en la ficha. */
    val lineasResumen: Int = 3,
    val fuentesApagadas: Set<String> = emptySet(),
    val caratulasSolas: Boolean = true,
    // RomM y partidas
    val rommSinDescargar: Boolean = true,
    val compartir: Boolean = false,
    val partidasSolas: Boolean = false,
    val partidas: Map<String, Partida> = emptyMap(),
    val carpetaPartidas: Map<String, String> = emptyMap(),
    val protegidas: Boolean = false,
    // Emuladores y apps
    val espera: Int = 0,
    val avisarNovedades: Boolean = true,
    val fijadas: Set<String> = emptySet(),
    val instaladas: Map<String, String> = emptyMap(),
    val importadas: Map<String, OrigenGuardado> = emptyMap(),
    /** Si la lista de apps viene de una dirección, se vuelve a leer al buscar novedades. */
    val listaUrl: String = "",
    // La mosca: el aviso pequeño que dice qué está haciendo Bisel
    val mosca: Boolean = true,
    val moscaCosas: Set<Cosa> = Cosa.entries.toSet(),
    // Mientras se juega
    val encima: Encima = Encima.NO,
    val encimaDatos: Set<Dato> = Conjunto.NORMAL.datos,
    /** Dibujar también el tiempo de cada fotograma. */
    val encimaGrafica: Boolean = false,
    val encimaRincon: Rincon = Rincon.ARRIBA_IZQUIERDA,
    val encimaTamano: Int = 100,
    val encimaPlaca: Int = 55,
    /** Dónde se ha arrastrado, en milésimas de la pantalla. Vacío, en su rincón. */
    val encimaSitio: List<Int> = emptyList(),
    /** En la otra pantalla, no en la del juego. */
    val encimaOtra: Boolean = false,
    /** Al tocar los datos se abren sus opciones. Si no, los toques pasan al juego. */
    val encimaTocable: Boolean = true,
    val panelJuego: Boolean = true,
    val botonAyn: Boolean = false,
    // PC, streaming y PS5
    val juegosPs5: List<JuegoPs5> = emptyList(),
    /** Brillo de la segunda pantalla cuando la consola no deja cambiar el suyo. Cero, el que tenga. */
    val brilloSegunda: Int = 0,
    val equipos: List<EquipoGuardado> = emptyList(),
    // Arranque
    val bienvenida: Bienvenida = Bienvenida.SONIDO,
    val asistenteHecho: Boolean = false
) {
    /** RomM está encendido y delante de los demás sitios. */
    val rommPrimero: Boolean get() = "romm" !in fuentesApagadas && fuentes.indexOf("romm") <= (fuentes.indexOfFirst { it != "romm" && it !in fuentesApagadas }.takeIf { it >= 0 } ?: 99)

    fun compartidos(consola: String) = Compartidos(favoritos, historial.mapValues { (_, r) -> RegistroComun(r.ultima, r.otras + (consola to r.minutos)) }, titulos, ocultos)

    fun conCompartidos(c: Compartidos, consola: String) = copy(
        favoritos = c.favoritos, historial = c.historial.mapValues { (_, r) -> Registro(r.ultima, r.minutos[consola] ?: 0, r.minutos - consola) }, titulos = c.titulos, ocultos = c.ocultos
    )

    /** Ajustes que vienen de otra consola: lo que solo vale allí se queda fuera. */
    fun deOtraConsola(cual: String) = copy(
        fondoArriba = "", fondoAbajo = "", partidas = emptyMap(), carpetaPartidas = emptyMap(), instaladas = emptyMap(), raices = emptyList(),
        historial = historial.mapValues { (_, r) -> Registro(r.ultima, 0, r.otras + (cual to r.minutos)) }
    )

    /** El tema puesto. Si después se le cambia el fondo, deja de serlo. */
    val conTema: Lamina? get() = lamina.takeIf { fondo == Fondo.LAMINA && fondoPequena == null }

    fun poner(l: Lamina) = copy(
        sinTema = if (conTema != null && sinTema != null) sinTema else SinTema(fondo, oscuro, tono, acento, acentoPropio, seleccion, esquinas, tipografia, marca, fondoVelo, fondoDesenfoque, fondoLugar, fondoPequena),
        fondo = Fondo.LAMINA, lamina = l, oscuro = l.oscuro, tono = l.tono, acento = Acento.PROPIO, acentoPropio = l.color, seleccion = Tinte.ACENTO, esquinas = l.esquinas, tipografia = l.letra, marca = l.marca,
        fondoVelo = l.velo, fondoDesenfoque = 0, fondoLugar = Lugar.TODAS, fondoPequena = null
    )

    fun quitarTema() = (sinTema ?: Ajustes().run { SinTema(fondo, oscuro, tono, acento, acentoPropio, seleccion, esquinas, tipografia, marca, fondoVelo, fondoDesenfoque, fondoLugar, null) }).let { x ->
        copy(sinTema = null, fondo = x.fondo, oscuro = x.oscuro, tono = x.tono, acento = x.acento, acentoPropio = x.acentoPropio, seleccion = x.seleccion, esquinas = x.esquinas, tipografia = x.tipografia, marca = x.marca,
            fondoVelo = x.velo, fondoDesenfoque = x.desenfoque, fondoLugar = x.lugar, fondoPequena = x.pequena)
    }

    fun medida(grande: Boolean): Float = (if (grande) interfaz else interfazChica).coerceIn(INTERFAZ) / 100f

    /** Los mismos ajustes con el fondo que toca en cada pantalla. */
    fun para(grande: Boolean): Ajustes = fondoPequena?.takeIf { !grande }?.let { copy(fondo = it.fondo, fondoAnimado = it.animado, fondoVelo = it.velo, fondoDesenfoque = it.desenfoque, lamina = it.lamina) } ?: this

    fun enLista(consola: String?): Boolean = tema == Tema.CARTEL || tema == Tema.TIPOGRAFICO || (vistaConsola[consola] ?: vistaJuegos) == VistaJuegos.LISTA

    /** En alguna parte hacen falta los iconos de los juegos. */
    /** Estos ajustes tal como los ve una sección con su propia imagen. */
    fun para(s: Seccion): Ajustes = if (s.arte == ArteSeccion.IGUAL && s.nombres == null) this else
        copy(imagenJuegos = s.arte.arte ?: imagenJuegos, forma = s.arte.forma ?: forma, titulosVisibles = s.nombres ?: titulosVisibles)

    /** Alguna parte de Bisel enseña los juegos con esa imagen. */
    fun ensena(arte: Arte): Boolean = imagenJuegos == arte || secciones.values.any { it.arte.arte == arte }

    val conIconos: Boolean get() = ensena(Arte.ICONO) || vistaJuegos == VistaJuegos.LISTA || VistaJuegos.LISTA in vistaConsola.values

    /** El aspecto, sin nada personal, para guardarlo o pasárselo a alguien. */
    fun soloAspecto() = Ajustes(
        tema = tema, oscuro = oscuro, acento = acento, acentoPropio = acentoPropio, tono = tono, fondo = if (fondo == Fondo.IMAGEN) Fondo.LISO else fondo, esquinas = esquinas,
        seleccion = seleccion, seleccionPaleta = seleccionPaleta, seleccionPropia = seleccionPropia, marca = marca, grosor = grosor, aumento = aumento, atenuar = atenuar,
        lamina = lamina, letra = letra, interfaz = interfaz, interfazChica = interfazChica, titulares = titulares, tipografia = tipografia, trazo = trazo, transicion = transicion, cambioArte = cambioArte, ritmo = ritmo,
        fondoAnimado = fondoAnimado, fondoVelo = fondoVelo, fondoDesenfoque = fondoDesenfoque, fondoLugar = fondoLugar, fondoPequena = fondoPequena?.let { if (it.fondo == Fondo.IMAGEN) it.copy(fondo = Fondo.LISO) else it },
        imagenJuegos = imagenJuegos, imagenConsolas = imagenConsolas, fondoConsolas = fondoConsolas, sinHero = sinHero, encuadre = encuadre, logoSitio = logoSitio, logoTamano = logoTamano, logoPlaca = logoPlaca, logoDatos = logoDatos, consolaTamano = consolaTamano, consolaLogo = consolaLogo, franja = franja, caratulaTamano = caratulaTamano, pistasSiempre = pistasSiempre, dibujo = dibujo, logos = logos, pistas = pistas, reloj = reloj, bateria = bateria, wifi = wifi, bluetooth = bluetooth,
        columnasJuegos = columnasJuegos, filasJuegos = filasJuegos, columnasConsolas = columnasConsolas, consolasEn = consolasEn, filasConsolas = filasConsolas, desplazamiento = desplazamiento,
        forma = forma, titulosVisibles = titulosVisibles, rejillaConsola = rejillaConsola, secciones = secciones, vistaJuegos = vistaJuegos, vistaConsola = vistaConsola, ocultas = ocultas, ordenCategorias = ordenCategorias, ordenJuegos = ordenJuegos,
        pestanasOcultas = pestanasOcultas, filasInicio = filasInicio, filtros = filtros
    )

    /** De estos a [a] solo cambia el aspecto. Ante la duda, no. */
    fun soloCambiaElAspecto(a: Ajustes): Boolean = conAspecto(a) == a

    fun conAspecto(a: Ajustes) = copy(
        tema = a.tema, oscuro = a.oscuro, acento = a.acento, acentoPropio = a.acentoPropio and 0xFFFFFF, tono = a.tono, fondo = a.fondo, esquinas = a.esquinas,
        seleccion = a.seleccion, seleccionPaleta = a.seleccionPaleta, seleccionPropia = a.seleccionPropia and 0xFFFFFF, marca = a.marca, grosor = a.grosor.coerceIn(GROSOR), aumento = a.aumento.coerceIn(AUMENTO), atenuar = a.atenuar.coerceIn(ATENUAR),
        lamina = a.lamina, letra = a.letra.coerceIn(LETRA), interfaz = a.interfaz.coerceIn(INTERFAZ), interfazChica = a.interfazChica.coerceIn(INTERFAZ), titulares = a.titulares.coerceIn(TITULARES), tipografia = a.tipografia, trazo = a.trazo, transicion = a.transicion, cambioArte = a.cambioArte, ritmo = a.ritmo,
        fondoAnimado = a.fondoAnimado, fondoVelo = a.fondoVelo.coerceIn(VELO), fondoDesenfoque = a.fondoDesenfoque.coerceIn(DESENFOQUE), fondoLugar = a.fondoLugar, fondoPequena = a.fondoPequena?.let { it.copy(velo = it.velo.coerceIn(VELO), desenfoque = it.desenfoque.coerceIn(DESENFOQUE)) },
        imagenJuegos = a.imagenJuegos, franja = a.franja.coerceIn(0, 40), caratulaTamano = a.caratulaTamano.coerceIn(CARATULA), imagenConsolas = a.imagenConsolas, fondoConsolas = a.fondoConsolas, sinHero = a.sinHero, encuadre = a.encuadre, logoSitio = a.logoSitio, logoTamano = a.logoTamano.coerceIn(LOGO), logoPlaca = a.logoPlaca, logoDatos = a.logoDatos, consolaTamano = a.consolaTamano.coerceIn(LOGO), consolaLogo = a.consolaLogo.coerceIn(LOGO), pistasSiempre = a.pistasSiempre, dibujo = a.dibujo, logos = a.logos, pistas = a.pistas, reloj = a.reloj, bateria = a.bateria, wifi = a.wifi, bluetooth = a.bluetooth,
        columnasJuegos = a.columnasJuegos.coerceIn(0, 10), filasJuegos = a.filasJuegos.coerceIn(0, 10), columnasConsolas = a.columnasConsolas.coerceIn(0, 10), consolasEn = a.consolasEn, filasConsolas = a.filasConsolas.coerceIn(0, 10),
        desplazamiento = a.desplazamiento, forma = a.forma, titulosVisibles = a.titulosVisibles,
        secciones = a.secciones.mapValues { (_, s) -> s.copy(columnas = s.columnas.coerceIn(0, 10), filas = s.filas.coerceIn(0, 10), tamano = s.tamano.coerceIn(Seccion.TAMANO)) },
        vistaJuegos = a.vistaJuegos, vistaConsola = a.vistaConsola,
        rejillaConsola = a.rejillaConsola.filterValues { it.size == 2 }.mapValues { r -> r.value.map { it.coerceIn(0, 10) } }, ocultas = a.ocultas, ordenCategorias = a.ordenCategorias,
        ordenJuegos = a.ordenJuegos, pestanasOcultas = a.pestanasOcultas, filasInicio = a.filasInicio, filtros = a.filtros
    )

    companion object {
        val LETRA = 60..150
        val INTERFAZ = 60..140
        val TITULARES = 40..160
        val LOGO = 50..200
        val CARATULA = 40..100
        val GROSOR = 1..6
        val AUMENTO = 0..15
        val ATENUAR = 0..70
        val VELO = 0..90
        val DESENFOQUE = 0..60
        val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; encodeDefaults = false }

        /** Si un ajuste no se entiende, por venir de otra versión, se pierde ese y no todos. */
        fun leer(texto: String): Ajustes = runCatching { json.decodeFromString<Ajustes>(texto) }.getOrElse {
            val todo = json.parseToJsonElement(texto).jsonObject
            json.decodeFromJsonElement<Ajustes>(JsonObject(todo.filter { (k, v) -> runCatching { json.decodeFromJsonElement<Ajustes>(JsonObject(mapOf(k to v))) }.isSuccess }))
        }.let { a ->
            // Las fuentes y regiones que no existían cuando se guardó van al final.
            a.copy(partidas = a.partidas.filterValues { it.codigo.isNotEmpty() }, fuentes = a.fuentes + (Ajustes().fuentes - a.fuentes.toSet()), regiones = a.regiones + (Region.entries - a.regiones.toSet()))
        }
    }

    fun texto(): String = json.encodeToString(this)
}

class Almacen(contexto: Context) {
    private val prefs = contexto.getSharedPreferences("bisel", Context.MODE_PRIVATE)
    /** No entra en las copias de Android: así se nota que los ajustes han llegado de otra consola. */
    private val aparte = contexto.getSharedPreferences("consola", Context.MODE_PRIVATE)

    /** Identifica esta consola en los archivos de ajustes. */
    val consola: String by lazy { aparte.getString("id", null) ?: java.util.UUID.randomUUID().toString().also { aparte.edit().putString("id", it).apply() } }

    /** Había ajustes y no se han podido leer. */
    var perdidos = false
        private set

    fun leer(): Ajustes = prefs.getString("ajustes", null)?.let { t ->
        runCatching { Ajustes.leer(t) }.onFailure { perdidos = true; prefs.edit().putString("ajustes_rotos", t).apply() }.getOrNull()
    }?.let { a -> val suya = prefs.getString("consola", null) ?: consola; if (suya == consola) a else a.deOtraConsola(suya) } ?: Ajustes()

    /** Los ajustes no se han podido guardar. Se seguirá intentando. */
    @Volatile var alFallar: () -> Unit = {}

    // Un solo hilo para los dos. commit y no apply: dice si ha podido, y Android no detiene la pantalla al salir para esperarlo.
    private val ambito = CoroutineScope(SupervisorJob())
    private val hilo = Dispatchers.IO.limitedParallelism(1)
    private val deAjustes = Escritor<Ajustes>(ambito, hilo, { alFallar() }) { prefs.edit().putString("ajustes", it.texto()).putString("consola", consola).commit() }
    private val deDiario = Escritor<Diario>(ambito, hilo) { d -> com.bisel.nucleo.Archivos.escribir(archivoDiario) { it.writeText(Ajustes.json.encodeToString(d.dias)) }; true }

    /** [conCalma]: solo cambia el aspecto, y al mantener la cruceta llegan muchos seguidos. */
    fun guardar(a: Ajustes, conCalma: Boolean = false) = deAjustes.poner(a, conCalma)

    /** Bisel deja de verse: lo que esperase a reunirse se escribe ya. No detiene a quien llama. */
    fun urgir() { deAjustes.urgir(); deDiario.urgir() }

    suspend fun confirmar(plazo: Long = 5_000): Boolean = deAjustes.confirmar(plazo) && deDiario.confirmar(plazo)

    private val archivoDiario = File(contexto.filesDir, "diario.json")

    fun leerDiario(): Diario = Diario(runCatching { Ajustes.json.decodeFromString<Map<String, Map<String, Int>>>(archivoDiario.readText()) }.getOrDefault(emptyMap()))

    fun guardarDiario(d: Diario) = deDiario.poner(d)

    /** Número de encendido de la consola en el que ya se vio el vídeo de bienvenida. */
    var arranque: Int
        get() = prefs.getInt("arranque", -1)
        set(v) = prefs.edit().putInt("arranque", v).apply()

    /** Última vez que se miró si hay un Bisel nuevo, la versión que ya se ha ofrecido y la que se abrió la vez anterior. */
    var biselRevisado: Long
        get() = prefs.getLong("biselRevisado", 0)
        set(v) = prefs.edit().putLong("biselRevisado", v).apply()
    var ofrecida: String
        get() = prefs.getString("ofrecida", "") ?: ""
        set(v) = prefs.edit().putString("ofrecida", v).apply()
    var version: String
        get() = aparte.getString("version", "") ?: ""
        set(v) = aparte.edit().putString("version", v).apply()

    var revisado: Long
        get() = prefs.getLong("revisado", 0)
        set(v) = prefs.edit().putLong("revisado", v).apply()
}

/** Claves de las cuentas, cifradas con una llave que no sale del almacén seguro de Android. */
class Secretos(contexto: Context) {
    private val prefs = contexto.getSharedPreferences("secretos", Context.MODE_PRIVATE)

    private fun llave(): SecretKey {
        val almacen = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (almacen.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build()
            )
        }.generateKey()
    }

    /** Para que las pantallas se enteren de que se ha conectado o quitado una cuenta. */
    private var version by mutableIntStateOf(0)
    private val leidas = java.util.concurrent.ConcurrentHashMap<String, String>()

    operator fun get(clave: String): String {
        version
        return leidas.getOrPut(clave) { descifrar(clave) }
    }

    private fun descifrar(clave: String): String = runCatching {
        val (iv, datos) = (prefs.getString(clave, null) ?: return "").split(':').map { Base64.decode(it, Base64.NO_WRAP) }
        String(Cipher.getInstance(MODO).apply { init(Cipher.DECRYPT_MODE, llave(), GCMParameterSpec(128, iv)) }.doFinal(datos))
    }.getOrDefault("")

    operator fun set(clave: String, valor: String) {
        leidas[clave] = valor
        version++
        if (valor.isEmpty()) return prefs.edit().remove(clave).apply()
        val c = Cipher.getInstance(MODO).apply { init(Cipher.ENCRYPT_MODE, llave()) }
        val datos = c.doFinal(valor.toByteArray())
        prefs.edit().putString(clave, Base64.encodeToString(c.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(datos, Base64.NO_WRAP)).apply()
    }

    private companion object {
        const val ALIAS = "bisel"
        const val MODO = "AES/GCM/NoPadding"
    }
}
