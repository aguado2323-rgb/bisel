# Bisel

Launcher para consolas portátiles Android, pensado para la AYN Thor (dos pantallas) y la AYN Odin 3 Portal (una). Se maneja entero con el mando.

![Inicio con el tema Escaparate](docs/inicio.webp)

## Instalar

1. Descarga el APK de la [última versión](../../releases/latest), o añade este repositorio a Obtainium.
2. Ábrelo y sigue la configuración inicial: permiso de archivos, carpeta de ROMs, RomM, emuladores, estilo y cuentas. Todo se puede saltar y cambiar después.
3. En el último paso, ponlo como inicio. En la Thor hace falta para que las dos pantallas arranquen a la vez.

De momento se publica la edición de pruebas. Va firmada con una clave pública (`app/pruebas.jks`) y con su propio nombre de paquete, `com.bisel.launcher.pruebas`, así que no se mezclará con la definitiva.

## Qué hace

**Biblioteca.** Una categoría por consola a partir del nombre de cada carpeta (`ps2`, `switch`, `3ds`…). Agrupa los discos y descarta actualizaciones y DLC sueltos. Busca por título o por iniciales. Copia ROMs desde carpetas de red (Samba).

**RomM.** Muestra también los juegos de tu servidor que no están en la consola y los descarga al elegirlos. Usa sus carátulas y fichas. Se conecta con un código de emparejamiento o con usuario y contraseña.

**Partidas.** Al terminar de jugar puede subir a RomM la partida de ese juego, y traerla en otra consola. Si en el servidor hay una más nueva, avisa y eliges tú. Antes de sustituir una guarda copia de la actual en `Bisel/partidas`.

**Carátulas y datos.** RomM, SteamGridDB, ScreenScraper, IGDB, Libretro y Steam, en el orden que elijas, y también las que ya tengas de ES-DE. La carátula de cada juego se puede cambiar a mano.

**RetroAchievements.** Progreso y logros pendientes de cada juego. En la Thor se ven en la pantalla libre mientras juegas.

**PC y PS5.** Abre juegos concretos en GameNative, DroidDeck, GameHub y Nightjar. Comprueba si el PC o la PS5 están encendidos y despierta el PC por red. Moonlight y PXPlay se abren como app.

**Emuladores al día.** Instala y actualiza los emuladores desde donde los publica cada proyecto. Se puede fijar una versión, esperar unos días antes de actualizar e importar la lista de Obtainium.

**Dos pantallas.** Arriba, el arte del juego; abajo, las listas. Select las intercambia y cada juego puede abrirse en la que quieras.

## Personalizar

![Ajustes de aspecto con muestra en directo](docs/aspecto.webp)

- Cinco temas: Escaparate, Vitrina, Cartel, Panorámico y Tipográfico, en negro OLED o en claro.
- Color de acento, fondo liso o con el arte difuminado, esquinas, tamaño de letra y animaciones.
- Forma de las carátulas, con título o sin él.
- Filas, columnas y desplazamiento, para todas las consolas o para una sola.
- Qué categorías y secciones se ven y en qué orden.
- Vídeo de bienvenida al encender. Para usar el tuyo, guárdalo como `Bisel/bienvenida.mp4`.
- Los estilos se guardan en un archivo para llevarlos a otra consola.

## Límites conocidos

- **Android/data.** Eden, Peanuts, ARMSX3 y otros guardan sus partidas en una carpeta que Android no deja leer. En consolas AYN hay una opción en pruebas que lo resuelve con el servicio del fabricante.
- **DS y RetroArch** pueden guardar en varios sitios. En cada consola hay que jugar una vez desde Bisel y guardar dentro del juego para que sepa cuál es.
- **Tarjetas de memoria comunes.** ARMSX1 y ARMSX2 guardan todos los juegos en la misma tarjeta. Bisel no la sincroniza, porque pisaría las partidas de otros juegos.
- **WatermelonDS y melonDS** solo abren ROMs de carpetas que ya hayan añadido ellos.
- **ScreenScraper** exige una clave de desarrollador además de tu cuenta.
- **PXPlay** no permite abrir un juego concreto de la PS5.

## Emuladores

La lista está en [`emuladores.json`](app/src/main/assets/emuladores.json) y se puede ampliar sin tocar el código: Eden, Peanuts Native, Citron, ARMSX1, ARMSX2, ARMSX3, DuckStation, PPSSPP, Azahar, WatermelonDS, melonDS, Dolphin, Cemu, Flycast, M64Plus FZ, GameNative, DroidDeck, GameHub, Nightjar y RetroArch.

Bisel no incluye juegos, BIOS ni emuladores.

## Compilar

GitHub compila y publica una versión con cada cambio en `main`. En local: `./gradlew :nucleo:test :samba:test :app:assemblePruebas`.

El flujo [Capturas](.github/workflows/capturas.yml) prueba la app en un Android virtual, con una y dos pantallas, contra un RomM y un Samba de verdad y con emuladores de mentira que comprueban lo que reciben.

## Licencia

[GPL-3.0](LICENSE). Los datos de lanzamiento de los emuladores se han contrastado con [Argosy](https://github.com/rommapp/argosy-launcher), también GPL-3.0. La fuente Archivo tiene licencia [OFL](licencias/Archivo-OFL.txt).
