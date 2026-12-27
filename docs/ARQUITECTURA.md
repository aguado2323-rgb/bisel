# Arquitectura de Bisel

Quién es dueño de cada dato y por dónde se cambia. Se actualiza en cada fase de la migración que saca responsabilidades de `Estado.kt`.

## Seguimiento

| Fase | Qué sale de Estado | Situación |
|---|---|---|
| 1/7 | Preferencias y persistencia | Hecha |
| 2/7 | Biblioteca, índices, filtros y búsqueda | Hecha |
| 3/7 | Descargas, red y orígenes | Hecha |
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

## Fase 2: biblioteca, índices, filtros y búsqueda

| Pieza | De qué es dueña |
|---|---|
| `Escaner` (`:nucleo`) | Leer las carpetas, dar a cada juego su identificador y decir cómo estaba cada carpeta: leída, ausente o ilegible |
| `Escaneo` | Que se busque de una en una. Lo que se pida mientras tanto se junta en una sola búsqueda más. Es uno por proceso, también con dos pantallas |
| `Biblioteca` | Los archivos: la lista guardada, los datos de cada juego, las imágenes y el catálogo de RomM |
| `Catalogo` (`com.bisel.launcher.biblioteca`) | Los juegos que hay ahora y todas las listas que salen de ellos. No conoce a `Estado` |
| `Listas`, `Buscar.Indice` (`:nucleo`) | Las cuentas: ordenar, agrupar, filtrar y buscar. No guardan nada ni saben quién dibuja |

`Estado` conserva los nombres de siempre (`visibles`, `todas`, `porId`…), que solo preguntan al catálogo, y lo que es de la pantalla: qué filtro está puesto, qué se ha escrito en la búsqueda y dónde está el cursor.

### De las carpetas a la pantalla

1. Lo de la vez anterior se lee del disco aparte. Si una búsqueda acaba antes, se descarta.
2. `Escaneo` entrega juegos y carpetas juntos, y `Catalogo.publicar` los cambia de una vez, con un número de versión que solo sube.
3. Los de RomM que no están en la consola, los de Android y los de PS5 se añaden al unir. Los títulos cambiados se ponen al final.
4. De esa unión salen las listas, cada una cuando alguien la mira.

### Qué invalida cada lista

| Lista | Se rehace si cambia |
|---|---|
| `juegos`, `porId` | Los juegos encontrados, el catálogo de RomM, las apps, los títulos puestos a mano o si se enseñan los no descargados |
| `visibles` y el índice de búsqueda | Lo anterior o los juegos ocultos |
| `todas`, `favoritos`, `recientes`, `masJugados`, los de PC y PS5 | Lo anterior, los favoritos, el historial, el orden o las categorías ocultas |
| `porEmpezar` | Lo anterior o el día |

El volumen, los colores, las notas y el resto de ajustes no rehacen ninguna.

### Cambios que se notan

- La búsqueda parte los títulos en palabras una sola vez, y no en cada tecla.
- Si las carpetas están pero no se dejan leer, se dice así. Antes ponía que no había juegos en ellas.
- Un juego oculto de RomM sigue oculto cuando pasa a estar en la consola con otro nombre de archivo. Antes volvía a aparecer.

### Pruebas

- `CatalogoTest` compara cada lista, cada filtro y quince búsquedas con las de la 0.3.25 (`ListasDeLa0325`, copiadas de aquella versión), con 0, 1, 1.000 y 10.000 juegos, cuatro órdenes y dos días.
- También: la tarjeta que se va y vuelve, tres carpetas con el mismo archivo, lo guardado que llega tarde, RomM que llega después, y que un cambio de aspecto no rehace nada.
- `FronterasTest`: las listas solo se hacen en el catálogo, y lo que ha salido de `Estado` no lo conoce.

### Límites que quedan

- `Biblioteca.kt` sigue reuniendo lista, datos e imágenes. La búsqueda de imágenes se separa en la fase 6.
- Qué se elige y dónde queda el cursor sigue en `Estado` hasta la fase 5.

## Fase 3: descargas, red y orígenes

Paquetes `com.bisel.launcher.descargas` y `com.bisel.launcher.red`. Ninguno conoce a `Estado`.

| Pieza | De qué es dueña |
|---|---|
| `Descargas` | La cola: qué se pide, en qué orden, a qué carpeta y qué pasa al terminar, cancelar o fallar. Una por proceso |
| `Transferencia` | Bajar una cosa: el espacio, el paquete, los restos y dejarla en su sitio |
| `Procedencia` | De dónde viene: `DeRomm` o el archivo de una carpeta compartida. Lleva el servidor y la cuenta con los que se pidió |
| `Ritmo` | Velocidad y tiempo que queda |
| `ServicioDescargas` | La notificación de Android y que Bisel siga vivo. Solo refleja la cola |
| `Fallos` | De una excepción, la causa y lo que se le dice al usuario |
| `CarpetaDeRed` | La carpeta compartida que se está mirando. Lo que contesta tarde se tira |
| `ServidorRomm` | Conectarse a RomM, el código que se aprueba en el móvil y olvidar la cuenta |

### Identidad

El identificador de una descarga es la clase de origen, una huella del servidor y la cuenta, y el juego: `romm:huella:7` o `red:huella:PSP/Juego.iso`. La huella no lleva claves. Dos servidores con la misma ruta, o dos cuentas con el mismo número, son descargas distintas.

### Cómo pasa de una fase a otra

| De | A | Cuándo |
|---|---|---|
| En cola | Preparando | Le toca. El sitio se decidió al pedirla y no cambia |
| Preparando | Bajando | Llega el primer bloque |
| Bajando | Extrayendo | Era un paquete y ya está entero |
| Cualquiera | Fuera de la cola, en la consola | El archivo está en su sitio. Cancelar después de eso llega tarde y el juego se queda |
| Cualquiera | Fuera de la cola, sin restos | Se cancela antes de estar en su sitio |
| Cualquiera | Fallo, con su causa | Falta espacio, red o carpeta, se corta u otra cosa. Se puede reintentar |
| Cualquiera | Pausa | Falta la tarjeta o la cuenta con la que se pidió |

La biblioteca se actualiza una vez por tanda si algo ha llegado, aunque la última falle. La cola no se guarda entre arranques; lo bajado a medias, sí.

### Cambios que se notan

- «Copiar los archivos» de una carpeta de red vuelve a intentar los que habían fallado. Antes decía que los copiaba y no hacía nada.
- Un juego de varios discos conserva su nota al descargarse aunque no se estén enseñando los de RomM, y si entre medias se cambia de cuenta no se confunde con otro que tenga el mismo número.

### Pruebas

- `DescargasTest`, `CarpetaDeRedTest` y `ServidorRommTest`, con hilos y relojes de mentira; `IntegridadTest` para 200, 206, 416, cortes y el cierre tras el último byte.
- `integridad.sh`, en el Android virtual, con dos servidores Samba de verdad y la misma ruta en los dos.

### Límites que quedan

- La recuperación automática de la cola tras un cierre no existe, y no se ha añadido aquí a propósito.
- El catálogo de RomM lo guarda `Biblioteca`, y cuándo se vuelve a leer lo decide `Estado`.
- Las conexiones con PC y PS5 y las tiendas de apps siguen en `Estado` y `Actualizador`.
