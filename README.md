<picture><source media="(prefers-color-scheme: dark)" srcset="docs/logo-oscuro.svg"><img src="docs/logo.svg" alt="Bisel" height="72"></picture>

Español · [English](README.en.md)

# Bisel

**Tu biblioteca de juegos en una o dos pantallas.** Bisel es un launcher para portátiles con Android 13 o posterior. Reúne tus ROMs, juegos de Android, catálogo de RomM y accesos a PC y PS5. Puedes recorrer la biblioteca, elegir un juego y volver a él con el mando.

[Descargar la última versión de pruebas](https://github.com/aguado2323-rgb/bisel/releases/latest) · [Primeros pasos](#primeros-pasos) · [Mando](#mando) · [Compatibilidad](#compatibilidad) · [Hoja de ruta](#hoja-de-ruta)

![Inicio de Bisel: lo último que has jugado y tus consolas](docs/inicio.webp)

## Primeros pasos

1. **Instala el APK** de [Releases](https://github.com/aguado2323-rgb/bisel/releases). Para las siguientes versiones, abre **Ajustes → Sistema → Actualizar Bisel**.
2. **Elige de dónde salen tus juegos.** En el asistente, concede acceso a los archivos y elige la carpeta que contiene tus sistemas. Por ejemplo, si tienes `ROMs/ps2` y `ROMs/nds`, selecciona `ROMs`. También puedes conectar RomM o empezar con tus juegos de Android.
3. **Configura los emuladores** que necesites, el estilo y las cuentas opcionales. Puedes saltarte pasos y volver a ellos en Ajustes. Bisel no incluye juegos, BIOS ni emuladores.
4. **Elige Bisel como inicio de Android** si quieres entrar directamente al encender. En la AYN Thor es necesario para que arranquen las dos pantallas a la vez.

> La edición de pruebas usa el paquete `com.bisel.launcher.pruebas` y una clave pública (`app/pruebas.jks`). Descarga el APK desde este repositorio. La edición definitiva tendrá su propio paquete.

## Una o dos pantallas

| | AYN Odin 3 Portal | AYN Thor |
|---|---|---|
| Explorar | Biblioteca, ficha y arte en la misma pantalla | Arte arriba y listas abajo. Select intercambia las vistas |
| Personalizar | Vista previa en la propia pantalla | Ajustes arriba y muestra abajo |
| Jugar | Indicadores opcionales sobre el juego | Elige pantalla por juego y usa la otra para consultar el panel, leer o tomar notas |
| Acceso rápido | Start o Select | Start |

![Esquema de la Thor antes y después de pulsar Select. Órbita sigue seleccionado al intercambiar la lista y el arte.](docs/select.svg)

*Esquema del intercambio con Select. La animación de la flecha se desactiva si el sistema pide reducir el movimiento.*

## Mando

| Botón | Qué hace |
|---|---|
| A, B | Abrir y volver. En Seguir jugando, A juega directamente |
| Start | Menú rápido: volumen, brillo, rendimiento y actividad. Mantenido, juega, o sigue con lo último de esa consola |
| Y | Opciones del juego, la consola o la app |
| X | Favorito. Sobre una consola, te sugiere un juego |
| Select | Con dos pantallas, las cambia de sitio. Con una, menú rápido |
| L1, R1 | Cambiar de sección, en una ficha, de juego, dentro de una consola en la pantalla pequeña, de consola |
| L2, R2 | Filtrar dentro de una consola: todos, jugados, favoritos, sin empezar |
| Stick derecho | Página arriba y abajo, y salto de letra a los lados |

La línea de abajo dice siempre lo que hace cada uno en ese momento.

## Biblioteca

**Inicio a tu medida.** Elige qué filas aparecen entre Seguir jugando, consolas, favoritos, por empezar y más jugados. En Seguir jugando basta con pulsar A. Si tienes diez minutos y ninguna preferencia, pulsa X sobre una consola e indica cuánto tiempo tienes y si quieres empezar, seguir o retomar un juego olvidado.

**ROMs locales y en red.** Bisel reconoce los sistemas por el nombre de carpeta, agrupa discos y descarta actualizaciones y DLC sueltos. Busca por título o iniciales, salta por letras y filtra por progreso o favoritos. Puedes copiar juegos desde Samba. Las tareas distinguen el servidor de origen aunque dos recursos tengan rutas iguales.

**Android como una consola más.** Los juegos instalados tienen su categoría, con carátula, favoritos y tiempo jugado. Lo que no es un juego va a la sección Apps, y cualquiera se puede pasar de un sitio al otro.

**Historial y logros.** Consulta a qué has jugado cada día y durante cuánto tiempo. Con RetroAchievements puedes ver el progreso y los logros pendientes de cada título.

## RomM y partidas guardadas

**RomM.** Muestra también los juegos de tu servidor que no están en la consola y los descarga al elegirlos. Usa sus carátulas, fichas y manuales. Se conecta aprobándolo desde el móvil con un QR, pegando una clave (`rmm_…`) o un código, o con usuario y contraseña.

**Partidas.** Al terminar de jugar puede subir a RomM la partida de ese juego, y traerla en otra consola. Si en el servidor hay una más nueva, avisa y eliges tú. Antes de sustituir una guarda copia de la actual en `Bisel/partidas`.

**Al cambiar de consola**, guarda dentro del juego y deja que termine la subida antes de abrirlo en el otro dispositivo. Si aparece un conflicto, comprueba cuál es la partida que quieres conservar. Bisel verifica las copias antes de darlas por buenas. Consulta las [excepciones de cada emulador](#límites-conocidos) antes de depender de la sincronización.

**Actividad en segundo plano.** Un indicador en la esquina, «la mosca», muestra el avance de las descargas, la obtención de imágenes y datos, las instalaciones y las versiones nuevas. Abre **Start → Actividad** para ver el detalle.

## PC, streaming y PS5

| Quieres jugar… | Cómo lo hace Bisel |
|---|---|
| En la portátil con GameNative, DroidDeck o GameHub | Busca el título en Steam, guarda su identificador en `ROMs/steam` y lo entrega a la aplicación al pulsar Jugar |
| Desde un PC por red | Comprueba si está encendido, puede despertarlo por red y abre la sesión con Nightjar, Artemis o Moonlight |
| Desde una PS5 | Comprueba si está encendida y abre PXPlay. El juego se elige dentro de la sesión |

## Durante la partida

**Manuales y guías.** Lee PDF y texto con el mando y recuerda por qué página ibas. En la Thor, en la pantalla de abajo mientras juegas. Los busca en RomM y ScreenScraper, y puedes añadir los tuyos.

**Mientras juegas.** Sobre el juego, los datos que elijas: imágenes por segundo, mínimo del 1 %, tiempo y gráfica de fotogramas, uso y temperatura de procesador y gráfica, memoria, batería, consumo, lo que queda, ventilador y red. En la Thor, la otra pantalla enseña un panel con esos datos, el volumen, los controles de la consola, los logros, el manual y tus notas.

## Fichas y recursos visuales

**Imágenes y datos.** De cada juego, su descripción, estudio, género, jugadores, fecha, valoración, edad, saga y duración. Sin ninguna cuenta salen de Wikipedia, Wikidata y Libretro. Eliges el idioma, el orden de las regiones (España, Europa, mundo, Estados Unidos, Japón…) y qué datos se ven en la ficha.

Carátula, fondo, logo e icono de cada juego, y foto, dibujo, logo o fondo de cada consola. También de las apps. Se eligen a mano por clase y por sitio. Salen de RomM, SteamGridDB, ScreenScraper, IGDB, Libretro, Steam, RetroAchievements y Wikimedia Commons, o de un archivo tuyo. También usa las que ya tengas de ES-DE.

**Consolas en 3D.** Ponle a cada consola un modelo `.glb`, tuyo o buscado en Sketchfab con una cuenta gratuita, y gira en grande al elegirla. Cada modelo se enseña con su autor y su licencia.

## Personalizar

![Ajustes de aspecto con muestra en directo](docs/aspecto.webp)

- Cinco temas: Escaparate, Vitrina, Cartel, Panorámico y Tipográfico, en negro OLED o en claro, y con cuatro tonos de fondo.
- Color de acento y color de lo seleccionado, de la paleta o el que tú mezcles, y cinco formas de señalarlo.
- Tamaño de la letra y de los títulos, cinco tipos y tres grosores.
- Siete transiciones entre pantallas, cinco cambios de arte y su velocidad.
- Fondo de pantalla fijo o animado: una imagen, un GIF o un vídeo tuyos, cinco animaciones propias, el arte del juego o el fondo de Android. Distinto en cada pantalla si quieres.
- Qué se ve de cada juego y de cada consola, y la forma de las carátulas.
- Juegos en carátulas o en lista con su icono, para todas las consolas o para una sola.
- Interfaz en español o en inglés, sigue el idioma de la consola.
- Catorce temas inspirados en videojuegos y consolas, con un fondo para cada pantalla.
- Tamaño de la interfaz por pantalla, de 60 a 140 %.
- Filas, columnas y desplazamiento, para todas las consolas o para una sola.
- Qué categorías y secciones se ven y en qué orden.
- Vídeo de bienvenida al encender. Para usar el tuyo, guárdalo como `Bisel/bienvenida.mp4`.
- Hora, wifi, Bluetooth y batería en la esquina: cada uno se puede quitar.
- Los estilos se guardan en un archivo para llevarlos a otra consola.

Si Bisel se cierra tres veces seguidas nada más abrirse, arranca sin fondo de pantalla ni 3D para que puedas quitar lo que falla.

**Temas de Cocoon y paquetes de iiSU.** Bisel lee sus .zip y lo que ya tengas de ellos en la consola: iconos, logos y fondos de consolas, juegos y apps, y de los temas de Cocoon también los fondos de pantalla, el color y los sonidos básicos. Los marcos y las carpetas inteligentes de Cocoon no se usan. Vale igual cualquier colección con un archivo por consola (`ps2.png`, `snes pal.gif`), fija o animada.

## Compatibilidad

La configuración de [emuladores y clientes](app/src/main/assets/emuladores.json) se puede ampliar sin recompilar. La primera opción de cada sistema es la predeterminada. Estas asociaciones indican qué aplicaciones sabe abrir Bisel. La compatibilidad con cada juego depende del emulador y del dispositivo.

| Sistema | Aplicaciones configuradas |
|---|---|
| Switch | Eden, Asterwake, Peanuts Native, Citron |
| Switch 2 | Asterwake |
| PlayStation | ARMSX1, DuckStation, RetroArch |
| PS2 | ARMSX2, incluida la variante de Play Store |
| PS3 | ARMSX3 |
| PSP | PPSSPP, RetroArch |
| Nintendo 3DS | Azahar |
| Nintendo DS | WatermelonDS, melonDS, RetroArch |
| GameCube y Wii | Dolphin |
| Wii U | Cemu |
| Nintendo 64 | M64Plus FZ, RetroArch |
| Dreamcast | Flycast, RetroArch |
| GB, GBC, GBA, NES, SNES | RetroArch |
| Saturn, Mega Drive, Master System, Game Gear y arcade | RetroArch |

**Emuladores al día.** Instala y actualiza los emuladores desde donde los publica cada proyecto. Se puede fijar una versión y esperar unos días antes de actualizar. Las apps que quieras seguir se cargan de una lista en JSON, desde un archivo o una dirección. El formato es el de Obtainium. Lee GitHub, GitLab, Codeberg, F-Droid, IzzyOnDroid, webs y APK directos.

## Límites conocidos

- **Funciones de las consolas AYN.** Imágenes por segundo, gráfica, ventilador, rendimiento, captura de las dos pantallas y pausar el juego usan un servicio que solo traen esas consolas. En cualquier otro aparato no aparecen.
- **Android/data.** Eden, Peanuts, ARMSX3 y otros guardan sus partidas en una carpeta que Android no deja leer. En consolas AYN hay una opción en pruebas que lo resuelve con el servicio del fabricante.
- **DS y RetroArch** pueden guardar en varios sitios. En cada consola hay que jugar una vez desde Bisel y guardar dentro del juego para que sepa cuál es.
- **Tarjetas de memoria comunes.** ARMSX1 y ARMSX2 guardan todos los juegos en la misma tarjeta. Bisel no la sincroniza, porque pisaría las partidas de otros juegos.
- **WatermelonDS y melonDS** solo abren ROMs de carpetas que ya hayan añadido ellos.
- **ScreenScraper** exige una clave de desarrollador además de tu cuenta.
- **Carátulas de Switch.** Ningún sitio las da sin cuenta: hace falta RomM o una clave gratuita de SteamGridDB.
- **PXPlay** no permite abrir un juego concreto de la PS5.

## Hoja de ruta

Estado de referencia en [a879bd1](https://github.com/aguado2323-rgb/bisel/commit/a879bd1911724da100609487910b02c1ae455e34). Las siguientes tablas describen el trabajo previsto. Consulta las [notas de cada versión](https://github.com/aguado2323-rgb/bisel/releases) para saber qué incluye tu instalación.

### Consolidación

| Fase | Estado | Qué cambia |
|---|---|---|
| [1 · Partidas y Samba](https://github.com/aguado2323-rgb/bisel/pull/1) | Integrada | Verificación de copias recuperables y separación de trabajos por origen |
| [2 · Lanzamiento y ajustes](https://github.com/aguado2323-rgb/bisel/pull/2) | Integrada | Al desactivar el movimiento se eliminan esperas decorativas. Los ajustes se guardan fuera del hilo de interfaz |
| [3 · Memoria y biblioteca](https://github.com/aguado2323-rgb/bisel/pull/3) | Integrada | Menos duplicación de partidas grandes en memoria, gestión de bloqueos por recurso y menor coste de filtrado |
| 4 · Pantallas y lectura | Pendiente de validar | Conservar selección, filtro y posición al intercambiar vistas y volver. Revisar textos largos, escalado, accesibilidad y temas existentes |

### Arquitectura en siete entregas

El plan prevé una versión por fase, actualizable desde Bisel. Cada entrega debe conservar la configuración y permitir probar los recorridos habituales en ambas consolas.

| Fase | Qué se revisará al actualizar |
|---|---|
| R1 · Preferencias | Que los ajustes se conserven al migrar, cerrar y volver a abrir |
| R2 · Biblioteca | Que índices, búsqueda y filtros mantengan resultados y selección en colecciones grandes |
| R3 · Red | Que las colas, el progreso, la cancelación y la reanudación correspondan al servidor correcto |
| R4 · Sesiones | Que el emulador reciba el juego elegido y la sincronización se asocie a la partida correcta al volver |
| R5 · Navegación | Que el mando, el foco y el intercambio de pantallas se comporten de forma coherente |
| R6 · Temas | Que los estilos guardados y las vistas previas se mantengan al separar presentación y datos |
| R7 · Validación | Comparar arranque, navegación, memoria y estabilidad en sesiones largas y retirar código duplicado |

### Movimiento, sonido y vibración

Tras R7 se prevén nueve entregas. Por ejemplo, al mantener la cruceta para recorrer una colección, el foco acelerará, el sonido se espaciará y la vibración repetitiva se suprimirá. Al soltar, el juego seleccionado quedará destacado.

| Entrega | Cambio previsto |
|---|---|
| M1 · Movimiento | Unificar curvas y tiempos, respetando la reducción de movimiento y el modo sin animaciones |
| M2 · Selección | Realzar la carátula con escala, luz y sombra ajustadas a Thor y Portal sin desplazar las vecinas |
| M3 · Velocidad | Distinguir pulsación, ráfaga y pulsación mantenida |
| M4 · Pantallas | Cambios direccionales de consola, fundidos de fondo y descarte de imágenes que llegan tarde |
| M5 · Acciones | Respuesta al pulsar y soltar, abrir paneles, cambiar interruptores, marcar favoritos o llegar al límite de una lista |
| M6 · Sonido | Efectos propios para navegar, confirmar, volver, lanzar, completar o avisar de errores. Bienvenida opcional y compatibilidad con sonidos importados |
| M7 · Vibración | Pulsos según la acción y las capacidades del motor. Omitir los que el dispositivo no reproduzca bien |
| M8 · Perfiles | Coordinar imagen, sonido y vibración una sola vez por acción, con ajustes individuales y vista previa |
| M9 · Pruebas | Comparar con R7 en recorridos de 100 juegos, midiendo respuesta del mando, tiempos de fotograma y memoria |

**Perfiles previstos**

| Perfil | Sensación al navegar |
|---|---|
| Minimal | Poco relieve, sonido discreto y vibración solo en confirmaciones si está habilitada |
| Bisel | Equilibrio entre movimiento, sonido y respuesta táctil para instalaciones nuevas |
| Expressive | Más profundidad y énfasis visual y sonoro cuando hay espacio |
| Instant | Foco inmediato sin desplazamientos ni cambios de escala, sonidos cortos y vibración apagada |

La actualización deberá conservar los ajustes personales. El silencio y la vibración desactivada también se respetarán en las vistas previas.

## Compilar

Usa JDK 17 y Android SDK 35. Desde la raíz del proyecto ejecuta

```sh
./gradlew :nucleo:test :samba:test :app:assemblePruebas
```

En Windows sustituye `./gradlew` por `.\gradlew.bat`. El comando ejecuta las pruebas de núcleo y Samba y genera la variante de pruebas.

El flujo [Capturas](.github/workflows/capturas.yml) prueba la app en un Android virtual, con una y dos pantallas y con un mando virtual, contra un RomM y un Samba de verdad y con emuladores de mentira que comprueban lo que reciben.

Consulta la [guía de diseño](DESIGN.md) para revisar foco, legibilidad y composición en cada pantalla.

## Licencia y créditos

Los dibujos de los menús son de [Lucide](https://lucide.dev), con licencia [ISC](licencias/Lucide-ISC.txt).

[GPL-3.0](LICENSE). Los datos de lanzamiento de los emuladores se han contrastado con [Argosy](https://github.com/rommapp/argosy-launcher), también GPL-3.0. La fuente Archivo tiene licencia [OFL](licencias/Archivo-OFL.txt).

Las descripciones de Wikipedia son CC BY-SA 4.0 y se enseñan con su fuente. Los géneros, estudios y años de Libretro salen de [libretro-database](https://github.com/libretro/libretro-database).

Los dibujos de consolas son los [iconos de RetroArch](https://github.com/libretro/retroarch-assets), CC BY 4.0. Las fotos y los logos vienen de [Wikimedia Commons](https://commons.wikimedia.org), el autor y la licencia de cada uno se ven al elegirlos. Bisel los descarga cuando hacen falta: no van dentro de la app.

El panel de juego y los controles de la consola cubren lo mismo que [Better Dual-Screen Assistant](https://github.com/stormpanda/better-dual-screen-assistant), cuya documentación explica qué ajustes usa cada consola AYN. Bisel no lleva código suyo, porque su licencia no lo permite. Si prefieres el original, se puede instalar desde Ajustes, Emuladores y apps.
