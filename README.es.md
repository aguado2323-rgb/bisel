<p align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/logo-oscuro.svg"><img src="docs/logo.svg" alt="Bisel" height="72"></picture></p>

<p align="center"><b>Un launcher para tus juegos, en una pantalla o en dos.</b><br>
Gratis y de código abierto, para consolas portátiles Android. Hecho pensando en la AYN Thor y la AYN Odin 3 Portal.</p>

<p align="center"><a href="README.md">English</a> · <b>Español</b></p>

<p align="center"><a href="../../releases/latest">Descargar</a> · <a href="#qué-hace">Qué hace</a> · <a href="#botones">Botones</a> · <a href="#compatibilidad">Compatibilidad</a> · <a href="#seguridad-y-privacidad">Seguridad y privacidad</a> · <a href="#créditos">Créditos</a></p>

<p align="center"><img src="docs/img/two-screens.gif" width="560" alt="Bisel en dos pantallas: juegos recientes, una consola, la ficha de un juego y el intercambio de pantallas con Select"></p>

<p align="center"><sub>Pantallas reales de Bisel, dibujadas con el propio código de la app. Las consolas son dibujos y todos los juegos son inventados.</sub></p>

Bisel junta en un solo sitio tus ROMs, los juegos de Android, el catálogo de [RomM](https://romm.app), los juegos de PC y el streaming, y todo se maneja con el mando. No tiene anuncios ni estadísticas de uso, y no hay que crear ninguna cuenta de Bisel. **No incluye juegos, BIOS ni emuladores.**

También te puede servir para configurar una consola desde cero. En la configuración inicial, Bisel propone un emulador para cada consola de la que tengas juegos, baja cada uno de su propio proyecto y los instala uno detrás de otro. Puedes cambiar cualquiera o marcar más en la lista entera. Android te pide confirmar cada instalación.

Es un proyecto personal y todavía es una versión temprana. Si lo pruebas, me encantará [saber qué te parece](../../issues/new/choose), para bien o para mal.

## Instalar

Hace falta Android 13 o posterior.

1. Descarga el APK de la [última versión](../../releases/latest). Las siguientes se instalan desde Ajustes, Sistema, Actualizar Bisel.
2. Ábrelo y sigue la configuración inicial: tus juegos, qué usas (PC, streaming, PS5) y los emuladores recomendados. Son cinco pasos. Todo se puede saltar y cambiar después.
3. Ponlo como inicio si quieres que la consola arranque ahí. En la Thor hace falta para que las dos pantallas arranquen a la vez.

Las versiones publicadas se llaman `com.bisel.launcher` y van firmadas con una clave privada. Las anteriores eran la edición de pruebas, `com.bisel.launcher.pruebas`, firmada con una clave pública. Si la tienes, [pásate a la nueva](docs/FIRMA.md#pasar-de-la-edición-de-pruebas).

## Una pantalla o dos

Con dos pantallas puedes tener el arte arriba y las listas abajo, o el menú entero arriba y abajo el arte y los datos que elijas. Select las cambia de sitio, y cada juego puede abrirse en la que quieras.

![Ocho de los formatos de dos pantallas](docs/img/formats-two-screens.webp)

Con una pantalla hay nueve formatos. Unos la llenan con el arte del juego y otros son listas sencillas. La mayoría tiene sus propias opciones.

<p align="center"><img src="docs/img/one-screen.gif" width="720" alt="Los nueve formatos de una pantalla en marcha sobre un dibujo de la AYN Odin 3 Portal: Signature, Inmersivo, Escaparate, Estantería, Carrusel, Cartel, Panorámico, Vitrina e Índice"></p>

![Los nueve formatos de una pantalla](docs/img/formats-one-screen.webp)

La página de cada consola también cambia con el formato:

![Las cuatro páginas de consola: ilustración, carátulas, lista y panorámica](docs/img/console-one-screen.webp)

<p align="center"><sub>Dibujo basado en la AYN Odin 3 Portal, con cada pantalla tal como la enseña Bisel. Bisel no tiene relación con AYN.</sub></p>

## Qué hace

### Biblioteca

- Cada consola tiene su categoría, a partir del nombre de la carpeta (`ps2`, `switch`, `3ds`…). Agrupa los discos y descarta actualizaciones y DLC sueltos.
- Tú eliges qué filas se ven en el inicio: seguir jugando, consolas, favoritos, por empezar y más jugados.
- Puedes buscar por título o iniciales, saltar por letra y filtrar por jugados, favoritos o sin empezar.
- Los juegos de Android van en su propia consola, con carátula, favoritos y tiempo jugado. Lo que no es un juego va a Apps.
- Puedes copiar ROMs desde una carpeta de red (Samba).
- Si no te decides, di cuánto rato tienes y si te apetece empezar, seguir o retomar algo, y Bisel elige un juego.
- Mi tiempo enseña cuánto has jugado en la última semana, el último mes o el último año, qué días y a qué.

### RomM y partidas

- Los juegos de tu servidor RomM salen junto a los de la consola, y los descargas cuando quieras.
- Para conectarlo puedes aprobarlo desde el móvil con un QR, usar una clave o un código, o escribir usuario y contraseña.
- Al terminar, Bisel puede subir la partida de ese juego y traerla en otra consola. Si en el servidor hay una más nueva, pregunta. Antes de sustituir una, guarda copia de la tuya.

### Imágenes y datos

- Cada juego enseña su descripción, estudio, género, jugadores, fecha, valoración, edad, saga y duración. Los que están en tu RomM traen los tiempos de HowLongToBeat (historia, con extras y al 100 %), e IGDB tiene los suyos. Sin ninguna cuenta, eso sale de Wikipedia, Wikidata y Libretro.
- Las carátulas, los fondos, los logos y los iconos de juegos, consolas y apps pueden venir de RomM, SteamGridDB, ScreenScraper, IGDB, Libretro, Steam, RetroAchievements, Wikimedia Commons o tus archivos. También usa lo que ya tengas de ES-DE.
- Las consolas pueden verse en 3D: pon tu modelo `.glb` o busca uno en Sketchfab. Se enseñan su autor y su licencia.
- Lee temas de Cocoon y paquetes de iiSU.

### Mientras juegas

- Puedes ver sobre el juego los datos que elijas: imágenes por segundo, mínimo del 1 %, tiempos de fotograma, uso y temperatura de procesador y gráfica, memoria, batería, consumo, ventilador y red.
- En la otra pantalla hay un panel con esos datos, el volumen, los controles de la consola, los logros, el manual y tus notas.
- Abre manuales y guías en PDF o texto. Busca el manual en tu RomM, en ScreenScraper, en Nintendo y en Internet Archive, y recuerda por qué página ibas. También puedes buscar una guía en GameFAQs sin salir de Bisel, leer solo su texto y guardarla con el juego.
- Enseña tu progreso en RetroAchievements y lo que te queda por desbloquear.
- En consolas AYN, rendimiento y ventilador por juego, pausa y captura de las dos pantallas.

### PC, streaming y PS5

- Juega a tus juegos de PC en la consola con GameNative, DroidDeck o GameHub. Bisel busca el juego en Steam por su nombre y nunca te pide tu cuenta de Steam.
- Juega en streaming desde tu PC con Nightjar, Artemis o Moonlight. Bisel dice si el PC está encendido y puede despertarlo.
- Juega a distancia a tu PS5 con PXPlay.

### Emuladores

- En la configuración inicial, o después en Ajustes, Emuladores y apps, puedes marcar los emuladores y las apps que quieras, de una lista de unas 75, e instalarlos de una vez.
- Las instalaciones y las actualizaciones vienen de donde las publica cada proyecto: GitHub, GitLab, Codeberg, F-Droid, IzzyOnDroid, webs y APK directos.
- Puedes fijar una versión, esperar unos días antes de actualizar y cargar o compartir listas de apps con el formato de Obtainium.

### A tu gusto

<p align="center"><img src="docs/img/themes.gif" width="640" alt="El aspecto de serie y los catorce temas, uno detrás de otro"></p>

- Catorce temas inspirados en juegos y consolas, en oscuro o en claro, con un fondo para cada pantalla.
- Color de acento y de selección, letra, tamaño del texto y de la interfaz, esquinas, filas y columnas.
- Fondo de pantalla liso, animado, con el arte del juego o con una imagen, un GIF o un vídeo tuyos.
- Movimiento, sonido y vibración, con cuatro perfiles y un ajuste para cada cosa.
- Guarda tu estilo en un archivo y llévalo a otra consola.
- En español y en inglés.

![Ficha de un juego, menú rápido, aspecto, movimiento y sonido, emuladores y búsqueda](docs/img/screens.webp)

### Cuidar la consola

- Deja la consola quieta un minuto y Comprobar el consumo te dice qué la tiene trabajando.
- Las descargas, las imágenes, las instalaciones y las versiones nuevas están en una sola lista, Actividad, y siguen mientras juegas.
- En la Thor puedes cambiar el volumen de la pantalla de abajo, que Android guarda aparte.
- Si Bisel se cierra tres veces seguidas al abrirse, arranca sin fondo de pantalla ni 3D para que puedas quitar la causa.

## Botones

| Botón | Qué hace |
|---|---|
| A, B | Abrir y volver. En Seguir jugando, A empieza el juego |
| Start | Menú rápido: volumen, brillo, rendimiento y actividad. Mantenido, juega |
| Select | Cambia las pantallas de sitio. Con una, abre el menú rápido |
| X | Favorito. Sobre una consola, sugiere un juego |
| Y | Opciones del juego, la consola o la app |
| L1, R1 | Sección anterior y siguiente, o juego dentro de una ficha |
| L2, R2 | Filtrar dentro de una consola, o saltar de letra |
| Stick derecho | Página arriba y abajo, y salto de letra |

La línea de abajo dice siempre lo que hace cada botón en ese momento.

## Compatibilidad

Uso Bisel en mi propia AYN Thor. Las vistas de una pantalla están pensadas para la Odin 3 Portal y comprobadas a su resolución, pero todavía no en la consola: la mía está en camino. Bisel debería funcionar en otras portátiles con Android 13 o posterior, sin las funciones propias de AYN. Estas son las apps que sabe abrir:

<details><summary><b>Emuladores por sistema</b></summary>

| Sistema | Apps |
|---|---|
| Switch | Eden, Asterwake, Peanuts Native, Citron |
| Switch 2 | Asterwake |
| PlayStation | ARMSX1, DuckStation, RetroArch |
| PlayStation 2 | ARMSX2 |
| PlayStation 3 | ARMSX3 |
| Xbox 360 | XenDroid, aX360e |
| PSP | PPSSPP, RetroArch |
| Nintendo 3DS | Azahar |
| Nintendo DS | WatermelonDS, melonDS, RetroArch |
| GameCube, Wii | Dolphin |
| Wii U | Cemu |
| Nintendo 64 | M64Plus FZ, RetroArch |
| Dreamcast | Flycast, RetroArch |
| GB, GBC, GBA, NES, SNES | RetroArch |
| Saturn, Mega Drive, Master System, Game Gear, arcade | RetroArch |
| PC | GameNative, DroidDeck, GameHub |
| Streaming | Nightjar, Artemis, Moonlight |

La lista está en [`emuladores.json`](app/src/main/assets/emuladores.json).

</details>

### Límites conocidos

- Las imágenes por segundo, el uso de la gráfica, el ventilador, el rendimiento, la captura de las dos pantallas y la pausa usan un servicio que solo traen esas consolas.
- Eden, Peanuts, ARMSX3 y otros guardan sus partidas en `Android/data`, una carpeta que Android no deja leer a otras apps. En consolas AYN hay una opción en pruebas que lo resuelve.
- Los emuladores de DS y RetroArch pueden guardar en varios sitios. Juega una vez desde Bisel y guarda dentro del juego para que sepa cuál es.
- ARMSX1 y ARMSX2 guardan todos los juegos en la misma tarjeta, así que Bisel no la sincroniza.
- WatermelonDS y melonDS solo abren ROMs de carpetas que hayas añadido en ellos.
- ScreenScraper exige una clave de desarrollador además de tu cuenta.
- Las carátulas de Switch necesitan RomM o una clave gratuita de SteamGridDB.
- PXPlay no puede abrir un juego concreto de la PS5.

## Seguridad y privacidad

- **No ha pasado ninguna auditoría independiente.** Haz copia de tus partidas antes de activar la sincronización.
- Todas las cuentas son opcionales. Las contraseñas y las claves se cifran con AES-GCM, con una clave guardada en el Android Keystore. No entran en las copias de Android ni en la copia de los ajustes de Bisel.
- Cada clave va solo a su servicio. No hay ningún servidor de Bisel.
- Para buscar imágenes y datos, Bisel envía los títulos de los juegos, y a veces el nombre y el tamaño de los archivos. La búsqueda automática se puede quitar. También comprueba si hay versiones nuevas.
- Pide acceso a todos los archivos, para encontrar ROMs y partidas; permiso para instalar apps, para actualizar emuladores; y para mostrarse sobre otras apps, para los datos sobre el juego. Si dices que no, solo pierdes esa función.
- En consolas AYN usa el servicio del fabricante, que ejecuta órdenes con permisos elevados.
- RomM por `http` y escribir desde el móvil van sin cifrar por la red de casa. No los uses en una wifi pública.

[SECURITY.md](SECURITY.md#en-español) tiene la lista completa, lo que se comprueba y cómo avisar de un problema.

## Preguntas

**¿Es gratis?** Sí. El código es GPL-3.0: puedes leerlo, cambiarlo y compartirlo.

**¿Necesito RomM o alguna cuenta?** No. Basta con una carpeta de ROMs.

**¿Cambia mis ROMs?** No. Bisel solo añade archivos cuando descargas o copias juegos, o cuando añades uno de PC.

**Algo falla.** [Abre un aviso](../../issues/new/choose) con tu consola, la versión y los pasos. En Ajustes, Sistema, Último cierre pone por qué se cerró Bisel.

## Compilar

```sh
./gradlew :nucleo:test :samba:test :app:assemblePruebas
```

Hacen falta JDK 17 y el SDK 35 de Android. GitHub compila y publica una versión con cada cambio en `main`, y un [Android virtual](.github/workflows/capturas.yml) prueba la app con una y dos pantallas contra un RomM y un Samba de verdad. Más detalles: [arquitectura](docs/ARQUITECTURA.md), [diseño](DESIGN.md), [movimiento](docs/MOVIMIENTO.md) y [sonido](docs/SONIDOS.md).

## Créditos

**Hecho por** [aguado2323-rgb](https://github.com/aguado2323-rgb) con dos asistentes de IA: **Claude**, de Anthropic, y **Codex**, de OpenAI. Han escrito la mayor parte del código, así que tenlo en cuenta antes de confiarle una cuenta.

**Lenguajes:** Kotlin para la app, y Python y shell para las pruebas y las herramientas.

| Qué | Para qué | Licencia |
|---|---|---|
| [Jetpack Compose y AndroidX](https://developer.android.com/jetpack) | Interfaz | Apache 2.0 |
| [Kotlin, coroutines y serialization](https://github.com/Kotlin) | Lenguaje y datos | Apache 2.0 |
| [Coil](https://github.com/coil-kt/coil) | Imágenes | Apache 2.0 |
| [Filament](https://github.com/google/filament) | Consolas en 3D | Apache 2.0 |
| [smbj](https://github.com/hierynomus/smbj) | Carpetas de Samba | Apache 2.0 |
| [Bouncy Castle](https://www.bouncycastle.org) | Cifrado que usa smbj | Tipo MIT |
| [Lucide](https://lucide.dev) | Dibujos de los menús | [ISC](licencias/Lucide-ISC.txt) |
| [Archivo](https://github.com/Omnibus-Type/Archivo) | Letra | [OFL](licencias/Archivo-OFL.txt) |
| [Iconos de RetroArch](https://github.com/libretro/retroarch-assets) | Dibujos de las consolas | CC BY 4.0 |

**Datos e imágenes,** que se descargan cuando hacen falta: [libretro-database](https://github.com/libretro/libretro-database) y las miniaturas de Libretro, Wikipedia (CC BY-SA 4.0, con su fuente), Wikidata, Wikimedia Commons, SteamGridDB, ScreenScraper, IGDB, Steam, RetroAchievements, Sketchfab, Nintendo e Internet Archive (manuales).

**Proyectos de los que ha aprendido o con los que funciona:** [Argosy](https://github.com/rommapp/argosy-launcher) (GPL-3.0), para contrastar cómo se abre cada emulador; [Better Dual-Screen Assistant](https://github.com/stormpanda/better-dual-screen-assistant), cuya documentación explica los ajustes de AYN (no lleva código suyo); [Obtainium Emulation Pack](https://github.com/RJNY/Obtainium-Emulation-Pack), de RJNY y sus colaboradores (dominio público, Unlicense), de donde salen las direcciones y los filtros de los emuladores y las apps; [Obtainium](https://github.com/ImranR98/Obtainium), cuyo formato de listas usa Bisel; [RomM](https://github.com/rommapp/romm), ES-DE, Cocoon e iiSU.

Bisel es un proyecto independiente, sin relación con AYN, Nintendo, Sony, Valve ni ningún emulador. Los nombres y las marcas son de sus dueños y solo se usan para decir con qué funciona.

## Apoyar Bisel

Bisel es gratis y lo seguirá siendo. Si lo disfrutas y te apetece aportar algo, puedes [invitarme a un café en Ko-fi](https://ko-fi.com/aguado23). Nada de la app depende de ello.

## Licencia

[GPL-3.0](LICENSE).
