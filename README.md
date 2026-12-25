# Bisel

Launcher para consolas portátiles Android, pensado para la AYN Thor (dos pantallas) y la AYN Odin 3 Portal (una).

**Estado: primera versión de pruebas.** Reconoce tus carpetas de ROMs, crea una categoría por consola y abre cada juego con el emulador que elijas.

## Instalar

1. Descarga el APK de la última [versión preliminar](../../releases), o añade este repositorio a Obtainium con la opción de incluir versiones preliminares.
2. Ábrelo y da permiso de acceso a los archivos.
3. En Ajustes, «Usar Bisel como inicio» lo convierte en la pantalla de inicio de la consola. En la Thor hace falta para que las dos pantallas arranquen a la vez.

## Qué hace ya

- Una categoría por consola a partir del nombre de la carpeta (`ps2`, `switch`, `3ds`…), con discos agrupados y sin actualizaciones ni DLC sueltos.
- Cinco temas: Escaparate, Vitrina, Cartel, Panorámico y Tipográfico. Cada uno en negro OLED y en claro.
- Filas y columnas a elegir para juegos y para consolas; desplazamiento vertical, horizontal o por páginas.
- Categorías visibles u ocultas, favoritos, recientes y tiempo jugado.
- Emulador por consola o por juego, y pantalla en la que se abre.

## Emuladores

La lista está en [`emuladores.json`](app/src/main/assets/emuladores.json) y se puede ampliar sin tocar el código. Incluye Eden, Peanuts Native, ARMSX1, ARMSX2, ARMSX3, PPSSPP, Azahar, WatermelonDS, melonDS y RetroArch.

Bisel no incluye juegos, BIOS ni emuladores.

## Compilar

GitHub compila y publica una versión preliminar con cada cambio en `main`. En local: `./gradlew :nucleo:test :app:assemblePruebas`.

La edición de pruebas va firmada con una clave pública (`app/pruebas.jks`) y usa un nombre de paquete propio, así que no se mezcla con la definitiva.

## Licencia

[GPL-3.0](LICENSE). Los datos de lanzamiento de los emuladores se han contrastado con [Argosy](https://github.com/rommapp/argosy-launcher), también GPL-3.0. La fuente Archivo tiene licencia [OFL](licencias/Archivo-OFL.txt).
