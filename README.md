<picture><source media="(prefers-color-scheme: dark)" srcset="docs/logo-oscuro.svg"><img src="docs/logo.svg" alt="Bisel" height="72"></picture>

Español · [English](README.en.md)

Launcher para consolas portátiles Android, pensado para la AYN Thor (dos pantallas) y la AYN Odin 3 Portal (una). Se maneja entero con el mando: no hace falta tocar la pantalla para nada.

![Inicio de Bisel: lo último que has jugado y tus consolas](docs/inicio.webp)

## Instalar

1. Descarga el APK de la [última versión](../../releases/latest). Las siguientes se instalan desde Ajustes, Sistema, Actualizar Bisel.
2. Ábrelo y sigue la configuración inicial: permiso de archivos, carpeta de ROMs, RomM, emuladores, estilo y cuentas. Todo se puede saltar y cambiar después.
3. En el penúltimo paso, ponlo como inicio. En la Thor hace falta para que las dos pantallas arranquen a la vez.

De momento se publica la edición de pruebas. Va firmada con una clave pública (`app/pruebas.jks`) y con su propio nombre de paquete, `com.bisel.launcher.pruebas`, así que no se mezclará con la definitiva.

## Botones

| Botón | Qué hace |
|---|---|
| A, B | Abrir y volver. En Seguir jugando, A juega directamente |
| Start | Menú rápido: volumen, brillo, rendimiento y actividad. Mantenido, juega, o sigue con lo último de esa consola |
| Y | Opciones del juego, la consola o la app |
| X | Favorito. Sobre una consola, te sugiere un juego |
| Select | Con dos pantallas, las cambia de sitio. Con una, menú rápido |
| L1, R1 | Cambiar de sección; en una ficha, de juego; dentro de una consola en la pantalla pequeña, de consola |
| L2, R2 | Filtrar dentro de una consola: todos, jugados, favoritos, sin empezar |
| Stick derecho | Página arriba y abajo, y salto de letra a los lados |

La línea de abajo dice siempre lo que hace cada uno en ese momento.

## Qué hace

**Inicio.** Seguir jugando, consolas, favoritos, por empezar y más jugados, cada una en su fila. Eliges cuáles se ven.

**Biblioteca.** Una categoría por consola a partir del nombre de cada carpeta (`ps2`, `switch`, `3ds`…). Agrupa los discos y descarta actualizaciones y DLC sueltos. Busca por título o por iniciales. Copia ROMs desde carpetas de red (Samba).

**Android como una consola más.** Los juegos instalados tienen su categoría, con carátula, favoritos y tiempo jugado. Lo que no es un juego va a la sección Apps, y cualquiera se puede pasar de un sitio al otro.

**RomM.** Muestra también los juegos de tu servidor que no están en la consola y los descarga al elegirlos. Usa sus carátulas, fichas y manuales. Se conecta aprobándolo desde el móvil con un QR, pegando una clave (`rmm_…`) o un código, o con usuario y contraseña.

**Partidas.** Al terminar de jugar puede subir a RomM la partida de ese juego, y traerla en otra consola. Si en el servidor hay una más nueva, avisa y eliges tú. Antes de sustituir una guarda copia de la actual en `Bisel/partidas`.

**Imágenes y datos.** De cada juego, su descripción, estudio, género, jugadores, fecha, valoración, edad, saga y duración. Sin ninguna cuenta salen de Wikipedia, Wikidata y Libretro. Eliges el idioma, el orden de las regiones (España, Europa, mundo, Estados Unidos, Japón…) y qué datos se ven en la ficha.

Carátula, fondo, logo e icono de cada juego, y foto, dibujo, logo o fondo de cada consola. También de las apps. Se eligen a mano por clase y por sitio. Salen de RomM, SteamGridDB, ScreenScraper, IGDB, Libretro, Steam, RetroAchievements y Wikimedia Commons, o de un archivo tuyo. También usa las que ya tengas de ES-DE.

**Temas de Cocoon y paquetes de iiSU.** Bisel lee sus .zip y lo que ya tengas de ellos en la consola: iconos, logos y fondos de consolas, juegos y apps, y de los temas de Cocoon también los fondos de pantalla, el color y los sonidos básicos. Los marcos y las carpetas inteligentes de Cocoon no se usan. Vale igual cualquier colección con un archivo por consola (`ps2.png`, `snes pal.gif`), fija o animada.

**Consolas en 3D.** Ponle a cada consola un modelo `.glb`, tuyo o buscado en Sketchfab con una cuenta gratuita, y gira en grande al elegirla. Cada modelo se enseña con su autor y su licencia.

**Manuales y guías.** Lee PDF y texto con el mando y recuerda por qué página ibas. En la Thor, en la pantalla de abajo mientras juegas. Los busca en RomM y ScreenScraper, y puedes añadir los tuyos.

**Mientras juegas.** Sobre el juego, los datos que elijas: imágenes por segundo, mínimo del 1 %, tiempo y gráfica de fotogramas, uso y temperatura de procesador y gráfica, memoria, batería, consumo, lo que queda, ventilador y red. En la Thor, la otra pantalla enseña un panel con esos datos, el volumen, los controles de la consola, los logros, el manual y tus notas.

**Sugerir juego.** Dile cuánto rato tienes y si te apetece empezar algo, seguirlo o retomar algo olvidado, y elige por ti.

**Tu tiempo.** Cuánto has jugado cada día y a qué.

**RetroAchievements.** Progreso y logros pendientes de cada juego.

**PC, Streaming y PS5.** Una sección para cada uno. Los juegos de PC los ejecuta GameNative, DroidDeck o GameHub. Bisel los busca en Steam por su nombre, guarda su número en `ROMs/steam` y se lo pasa a esa app al pulsar Jugar. Para el streaming, comprueba si el PC o la PS5 están encendidos, despierta el PC por red y abre el juego en Nightjar, Artemis, Moonlight o PXPlay.

**Emuladores al día.** Al empezar, marca en una lista los emuladores y las apps que quieras y Bisel los instala uno detrás de otro; después, en Ajustes, Emuladores y apps. Los baja de donde los publica cada proyecto y los mantiene al día. Se puede fijar una versión y esperar unos días antes de actualizar. Las apps que quieras seguir se cargan de una lista en JSON, desde un archivo o una dirección; el formato es el de Obtainium. Lee GitHub, GitLab, Codeberg, F-Droid, IzzyOnDroid, webs y APK directos.

**La mosca.** Un aviso pequeño en una esquina con lo que Bisel tiene en marcha y su barra: imágenes y datos, descargas de RomM, instalaciones y versiones nuevas. Pulsa Start, Actividad, para verlo todo.

**Dos pantallas.** Arriba, el arte del juego; abajo, las listas. Los ajustes salen arriba, con la muestra de lo que cambias abajo. Se pueden intercambiar con Select y cada juego puede abrirse en la que quieras.


## Personalizar

![Ajustes de aspecto con muestra en directo](docs/aspecto.webp)

- Cinco temas: Escaparate, Vitrina, Cartel, Panorámico y Tipográfico, en negro OLED o en claro, y con cuatro tonos de fondo.
- Color de acento y color de lo seleccionado, de la paleta o el que tú mezcles, y cinco formas de señalarlo.
- Tamaño de la letra y de los títulos, cinco tipos y tres grosores.
- Siete transiciones entre pantallas, cinco cambios de arte y su velocidad.
- Fondo de pantalla fijo o animado: una imagen, un GIF o un vídeo tuyos, cinco animaciones propias, el arte del juego o el fondo de Android. Distinto en cada pantalla si quieres.
- Qué se ve de cada juego y de cada consola, y la forma de las carátulas.
- Juegos en carátulas o en lista con su icono, para todas las consolas o para una sola.
- Interfaz en español o en inglés; sigue el idioma de la consola.
- Catorce temas inspirados en videojuegos y consolas, con un fondo para cada pantalla.
- Tamaño de la interfaz por pantalla, de 60 a 140 %.
- Filas, columnas y desplazamiento, para todas las consolas o para una sola.
- Qué categorías y secciones se ven y en qué orden.
- Vídeo de bienvenida al encender. Para usar el tuyo, guárdalo como `Bisel/bienvenida.mp4`.
- Hora, wifi, Bluetooth y batería en la esquina: cada uno se puede quitar.
- Los estilos se guardan en un archivo para llevarlos a otra consola.

Si Bisel se cierra tres veces seguidas nada más abrirse, arranca sin fondo de pantalla ni 3D para que puedas quitar lo que falla.

## Límites conocidos

- **Funciones de las consolas AYN.** Imágenes por segundo, gráfica, ventilador, rendimiento, captura de las dos pantallas y pausar el juego usan un servicio que solo traen esas consolas. En cualquier otro aparato no aparecen.
- **Android/data.** Eden, Peanuts, ARMSX3 y otros guardan sus partidas en una carpeta que Android no deja leer. En consolas AYN hay una opción en pruebas que lo resuelve con el servicio del fabricante.
- **DS y RetroArch** pueden guardar en varios sitios. En cada consola hay que jugar una vez desde Bisel y guardar dentro del juego para que sepa cuál es.
- **Tarjetas de memoria comunes.** ARMSX1 y ARMSX2 guardan todos los juegos en la misma tarjeta. Bisel no la sincroniza, porque pisaría las partidas de otros juegos.
- **WatermelonDS y melonDS** solo abren ROMs de carpetas que ya hayan añadido ellos.
- **ScreenScraper** exige una clave de desarrollador además de tu cuenta.
- **Carátulas de Switch.** Ningún sitio las da sin cuenta: hace falta RomM o una clave gratuita de SteamGridDB.
- **PXPlay** no permite abrir un juego concreto de la PS5.

## Emuladores

La lista está en [`emuladores.json`](app/src/main/assets/emuladores.json) y se puede ampliar sin tocar el código: Eden, Peanuts Native, Citron, ARMSX1, ARMSX2, ARMSX3, DuckStation, PPSSPP, Azahar, WatermelonDS, melonDS, Dolphin, Cemu, Flycast, M64Plus FZ, GameNative, DroidDeck, GameHub, Nightjar y RetroArch.

En «apps» están las demás que Bisel instala y actualiza, aunque no abra sus juegos: otros emuladores, streaming y utilidades.

Bisel no incluye juegos, BIOS ni emuladores.

## Compilar

GitHub compila y publica una versión con cada cambio en `main`. En local: `./gradlew :nucleo:test :samba:test :app:assemblePruebas`.

El flujo [Capturas](.github/workflows/capturas.yml) prueba la app en un Android virtual, con una y dos pantallas y con un mando virtual, contra un RomM y un Samba de verdad y con emuladores de mentira que comprueban lo que reciben.

## Licencia y créditos

Los dibujos de los menús son de [Lucide](https://lucide.dev), con licencia [ISC](licencias/Lucide-ISC.txt).

[GPL-3.0](LICENSE). Los datos de lanzamiento de los emuladores se han contrastado con [Argosy](https://github.com/rommapp/argosy-launcher), también GPL-3.0. Las direcciones de donde se bajan los emuladores y las apps, y sus filtros, salen de [Obtainium Emulation Pack](https://github.com/RJNY/Obtainium-Emulation-Pack), de RJNY y sus colaboradores, que lo dejan en el dominio público ([Unlicense](https://unlicense.org)). El formato de las listas es el de [Obtainium](https://github.com/ImranR98/Obtainium). La fuente Archivo tiene licencia [OFL](licencias/Archivo-OFL.txt).

Las descripciones de Wikipedia son CC BY-SA 4.0 y se enseñan con su fuente. Los géneros, estudios y años de Libretro salen de [libretro-database](https://github.com/libretro/libretro-database).

Los dibujos de consolas son los [iconos de RetroArch](https://github.com/libretro/retroarch-assets), CC BY 4.0. Las fotos y los logos vienen de [Wikimedia Commons](https://commons.wikimedia.org); el autor y la licencia de cada uno se ven al elegirlos. Bisel los descarga cuando hacen falta: no van dentro de la app.

El panel de juego y los controles de la consola cubren lo mismo que [Better Dual-Screen Assistant](https://github.com/stormpanda/better-dual-screen-assistant), cuya documentación explica qué ajustes usa cada consola AYN. Bisel no lleva código suyo, porque su licencia no lo permite. Si prefieres el original, se puede instalar desde Ajustes, Emuladores y apps.
