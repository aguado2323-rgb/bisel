# Arquitectura de Bisel

Quién es dueño de cada dato y por dónde se cambia. Se actualiza en cada fase de la migración que saca responsabilidades de `Estado.kt`.

## Seguimiento

| Fase | Qué sale de Estado | Situación |
|---|---|---|
| 1/7 | Preferencias y persistencia | Hecha |
| 2/7 | Biblioteca, índices, filtros y búsqueda | Pendiente |
| 3/7 | Descargas, red y orígenes | Pendiente |
| 4/7 | Sesiones, emuladores y partidas | Pendiente |
| 5/7 | Navegación, mando y doble pantalla | Pendiente |
| 6/7 | Motor de temas y presentación | Pendiente |
| 7/7 | Retirada de adaptadores, rendimiento y validación | Pendiente |

Base de la migración: 0.3.25, código `21e185f`. Mismo paquete `com.bisel.launcher.pruebas` y misma firma en todas.

## Módulos

- `:app`: Android, Compose, servicios y la conexión de las piezas, que se hace en `BiselApp.onCreate`.
- `:nucleo`: reglas y modelos, sin Android. No depende de los demás.
- `:samba`: el adaptador de carpetas de red. Depende de `:nucleo`.
- `:falso`: el emulador falso de las pruebas en el Android virtual. No va en la app.

## Fase 1: preferencias y persistencia

Paquete `com.bisel.launcher.preferencias`. No conoce a `Estado`.

| Pieza | De qué es dueña |
|---|---|
| `RepositorioAjustes` | El valor de los ajustes en memoria. Su `cambiar` es la única vía para modificarlos. |
| `Almacen` | Los archivos `bisel.xml` y `diario.json`, y el orden en que se escriben. |
| `Marcas` | Encendido, versión vista, última búsqueda de novedades. No son ajustes y no viajan con ellos. |
| `Secretos` | Las claves de las cuentas, cifradas, en `secretos.xml`. |
| `Escritor` | Escribir fuera del hilo que dibuja: uno solo, en orden, y repitiendo si falla. |
| `Parte`, `Cambio` | De qué parte es cada ajuste y qué partes toca un cambio. |

### Cómo viaja un cambio

1. `Estado.cambiar { copy(…) }`, desde una página, un importador o una tarea.
2. `RepositorioAjustes.cambiar` calcula lo nuevo a partir de lo último, lo publica y lo manda a guardar, todo con el mismo cerrojo.
3. La pantalla se vuelve a dibujar al momento. `Escritor` serializa y escribe en otro hilo. Lo que solo cambia el aspecto espera hasta un cuarto de segundo a los siguientes; lo demás no espera.
4. `Estado.cambiar` mira qué partes toca el cambio y despierta solo a quien depende de ellas:

| Parte que cambia | Qué provoca |
|---|---|
| `FUENTES` | Se dice a las fuentes de datos el idioma y las regiones |
| `LENGUA` | Se cambian los textos |
| `IMAGENES`, `DISTRIBUCION` | Se buscan las imágenes de una clase que antes no se enseñaba |
| `dosPantallas` | Se abre o se cierra la segunda pantalla |
| Las que mueven listas | El cursor se vuelve a colocar sobre lo que estaba |
| `PINTURA`, `MOVIMIENTO`, `SONIDO`, `LECTURAS`, `AVISOS`, `ENCIMA` | Nada, fuera de las páginas de ajustes |

Ningún cambio de ajustes vuelve a leer las carpetas de juegos por sí solo. Lo pide quien añade una carpeta o recupera una copia.

### Quién escribe cada dato

| Dato | Escritores, todos a través de `Estado.cambiar` |
|---|---|
| Aspecto, distribución, controles, sonido, avisos | Las páginas de `Paginas.kt`; al importar un estilo, `Ajustes.conAspecto` |
| Favoritos, ocultos, títulos, notas | La ficha y su menú; lo que llega de otra consola; el cambio de identidad de un juego que se descarga o se borra |
| Historial | Abrir un juego y cerrar la sesión; lo que llega de otra consola |
| Carpetas de juegos | El asistente, el explorador, los juegos exportados de PC y el primer escaneo |
| Partidas | El cierre de la sesión y la sincronización con RomM |
| Equipos y juegos de PS5 | Sus páginas y la búsqueda en la red |
| Versiones instaladas | El instalador, cuando Android confirma |
| Todo a la vez | Recuperar una copia de los ajustes, después de guardar los de ahora |

### Escrituras de las que depende otra cosa

`RepositorioAjustes.confirmar` espera a que lo de ahora esté en el disco y dice si ha podido.

- El acuerdo con RomM sobre favoritos y tiempos se apunta solo si lo de aquí ya está guardado. Apuntarlo antes haría pasar por borrado lo que faltase tras un cierre, y se borraría en todas las consolas.
- El tiempo de una sesión espera a estar guardado antes de marcarla como contada. Si el disco falla más de cinco segundos se marca igual. Queda para la fase 4.

### Leer solo una parte

`repositorio.mirar { … }` da un valor que no se entera de los cambios en lo demás. Con él, un color o el volumen no vuelven a ordenar la biblioteca.

### Formato y vuelta atrás

El formato en disco es el de la 0.3.25: ni claves nuevas ni valores por defecto distintos. Deshacer la fase es revertir su commit; los datos sirven en las dos direcciones.

### Pruebas

- `RepositorioAjustesTest`: datos de la 0.3.25 (`ajustes-0.3.25.json`, los 132 ajustes, escritos por esa versión), valores ausentes, archivo cortado, cien cambios con un favorito y una nota, disco lento, disco sin sitio, cuatro hilos a la vez y reinicio.
- `ParteTest`: cada ajuste está en una parte y solo en una. Un ajuste nuevo sin clasificar no pasa.
- `FronterasTest`: nadie más toca las preferencias de Android ni guarda ajustes.
- `EscritorTest`: orden, reunir, salir al momento y repetir tras un fallo.
- `respuesta.sh`, en el Android virtual: tiempos y escrituras frente a la versión anterior, y actualización con todos los ajustes cambiados.

### Límites que quedan

- Las pantallas de Compose leen el objeto entero de ajustes y se redibujan con cualquier cambio. Se separa en la fase 6.
- Cifrar una clave se hace en el hilo que la guarda.
