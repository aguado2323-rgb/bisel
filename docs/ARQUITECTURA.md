# Arquitectura de Bisel

Quién es dueño de cada dato y por dónde se cambia. Se actualiza en cada fase de la migración que saca responsabilidades de `Estado.kt`.

## Seguimiento

| Fase | Qué sale de Estado | Situación |
|---|---|---|
| 1/7 | Preferencias y persistencia | Hecha |
| 2/7 | Biblioteca, índices, filtros y búsqueda | Hecha |
| 3/7 | Descargas, red y orígenes | Hecha |
| 4/7 | Sesiones, emuladores y partidas | Hecha |
| 5/7 | Navegación, mando y doble pantalla | Hecha |
| 6/7 | Motor de temas y presentación | Hecha |
| 7/7 | Retirada de adaptadores, rendimiento y validación | Hecha |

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
- El tiempo de una sesión espera a estar guardado antes de darla por contada. Si el disco falla, sigue apuntada: está en la fase 4.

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

- Las pantallas de Compose leen el objeto entero de ajustes y se redibujan con cualquier cambio. El aspecto ya se lee del estilo resuelto, que solo cambia si cambia lo que se ve.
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

- `Biblioteca.kt` sigue reuniendo lista, datos e imágenes.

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

## Fase 4: sesiones, emuladores y partidas

Paquete `com.bisel.launcher.sesiones`. No conoce a `Estado`.

| Pieza | De qué es dueña |
|---|---|
| `Sesiones` | El juego abierto, de principio a fin. Es la única que abre emuladores y la única que da un juego por terminado |
| `RegistroDeSesion` | `sesion.json`: lo que hace falta para cerrar la sesión aunque Android mate a Bisel |
| `Aparato` | La consola: relojes, pantallas, abrir, cerrar, congelar, mover y perfiles. `AparatoAndroid` es la de verdad |
| `Casa` | Lo que hace Bisel con cada cosa que pasa: el historial, el diario, los avisos y la vista. Lo pone `Estado` |
| `PartidasRomm` | Cuándo se sube o se trae una partida, el conflicto y los favoritos entre consolas |
| `Sincronia` | Cómo se hace: encontrar la partida, copiarla, sustituirla y hablar con RomM. `SitioAndroid` le da las carpetas |

Qué emulador toca, si hay que preguntar antes y en qué pantalla lo decide `Estado.jugar`, que entrega un `Pedido` ya resuelto.

### Transiciones de una sesión

La identidad de una sesión es el momento en que empezó, y no cambia.

| De | A | Cuándo | Qué se hace |
|---|---|---|---|
| Ninguna | Preparando | Se pide un juego. Una segunda pulsación no hace nada | Se cierra la anterior, se miran las partidas, se pone el perfil y se apunta |
| Preparando | Abriendo | Android acepta abrirlo | Se da por abierto. Con ritmo Ninguno, sin espera |
| Preparando | Ninguna | Android o el emulador no aceptan | Se pone el perfil de antes, se borra lo apuntado y se dice |
| Abriendo | Jugando | El emulador tapa a Bisel, o pasan 2,5 segundos | Se quita el arte |
| Abriendo | Ninguna | A los tres segundos sigue viéndose Bisel | No se abrió: no se cuenta tiempo y se pone el perfil de antes |
| Jugando | Jugando | Bisel se pausa o vuelve en la otra pantalla | Nada |
| Jugando | Jugando | El juego pasa a la otra pantalla | Cambia la pantalla apuntada. Que Bisel asome donde estaba no cuenta como volver |
| Jugando | Cerrando | Bisel vuelve a verse donde se jugaba, esa pantalla deja de existir, se cierra a mano o se abre otro juego | Se cuenta el tiempo y se pone el perfil de antes |
| Cerrando | Ninguna | Se ha mirado la partida | Se borra lo apuntado y se sube a RomM aparte |
| Bisel arranca con una apuntada | Jugando | Solo se ve Bisel en la otra pantalla: se sigue jugando | Se recupera la misma, con su hora de empezar |
| Bisel arranca con una apuntada | Cerrando | Vuelve a verse donde se jugaba | Lo mismo. Si la consola se apagó, sin sumar tiempo |

Cerrar dos veces la misma no hace nada la segunda. Si se abre otro juego mientras se cierra el anterior, se espera a que la consola esté como estaba, para no guardar como normal el perfil del primero.

### El juego que sigue abierto

Volver a Bisel cierra la sesión y cuenta su tiempo, pero el juego puede seguir detrás. Eso es `Sesiones.quedado`, aparte de la sesión, y se guarda en `sesion-abierto.json`.

- Se mira al volver de jugar y cada vez que Bisel vuelve a verse. Entre medias nada lo vigila.
- Sigue abierto si el emulador tiene procesos y además una tarea en `am stack list`: Android guarda los procesos un rato después de cerrar el juego. Sin el servicio de AYN no se sabe, y no se dice nada.
- En pausa solo está mientras se ve Bisel o la consola duerme. Al irse a otra app, o al abrir otro juego, se reanuda: congelado parecería colgado.
- Lo que Bisel no puede saber: si se ha salido del juego al menú del propio emulador, cuenta como abierto.

### El juego que ya está delante

Se puede llegar a un juego sin pedírselo a Bisel: por recientes, abriendo el emulador por su cuenta o porque Android haya cerrado Bisel mientras se jugaba. Cuando algo lo tapa en la principal y en la otra se sigue viendo, `Sesiones.buscar` mira qué hay delante, cuatro veces en 20 segundos como mucho.

- La sesión apuntada sigue donde estaba, sin empezar a contar de nuevo.
- El juego que se había quedado abierto empieza otra sesión, como si se hubiera pedido «Seguir jugando».
- De cualquier otro emulador no se sabe el juego: `Sesion.suelta`. Hay panel, pero no se apunta ni se cuenta.
- Qué hay delante lo dice el servicio de AYN con `am stack list`. Sin él solo se sabe lo que se acaba de abrir desde Bisel.
- Lo que tape a Bisel en la pequeña no se mira: puede ser la segunda pantalla de un emulador. Bisel no abre nada encima.

Si una sesión nueva dura menos de tres segundos, `Casa.noArranca` pregunta qué hacer. Volver un momento a un juego que ya estaba abierto no cuenta como fallo.

### El tiempo se cuenta una vez

1. Se escribe en `sesion.json` cuándo se volvió y cuántos minutos fueron.
2. Se suman al historial y al diario, y se espera a que estén en el disco.
3. Se marca como contada y, al acabar, se borra.

Si Bisel se cierra entre medias, al volver se compara el historial con lo apuntado y se sabe si ya estaban sumados. Si el disco no deja guardar, la sesión sigue apuntada y se reintenta cada diez segundos durante diez minutos. `sesion.json` conserva sus campos. Los dos nuevos, `fin` y `minutos`, los ignora la 0.3.25.

### Partidas

- Un juego, una operación a la vez. La segunda subida mira de nuevo si hace falta, y no repite.
- Solo se da por subida cuando el servidor lo confirma.
- Nada se sustituye sin haber guardado y releído antes una copia. Si la copia falla, no se toca.
- Si aquí y en RomM hay cosas distintas, se pregunta.

### Cambios que se notan

- Al pasar el juego de una pantalla a otra, Bisel ya no puede darlo por terminado.
- Si el disco falla al cerrar un juego, el tiempo no se pierde mientras Bisel siga abierto, ni se cuenta dos veces.
- Abrir otro juego justo al volver del anterior ya no deja puesto el rendimiento del primero.

### Pruebas

- `SesionesTest`, con un reloj y una consola de mentira: cada fila de la tabla, doble pulsación, rechazo, dos avisos de vuelta, proceso muerto, apagado, disco sin sitio y lo apuntado por la 0.3.25.
- `PartidasRommTest`, con un emulador inventado y un RomM de mentira: subida única, corte, servidor caído, conflicto, copia previa, copia recuperada, más de 64 MiB y carpeta que falta.
- `uso.sh` y `pantallas.sh`, en el Android virtual, con el emulador falso.

### Límites que quedan

- Si Android mata a Bisel mientras se juega en la otra pantalla, el tiempo y la partida se salvan, pero el panel del juego no vuelve hasta abrir otro.
- Si un emulador acepta abrirse y no llega a tapar a Bisel, sigue contando como abierto hasta que se vuelve o se abre otro. Ya pasaba.
- Congelar, mover y los perfiles solo se pueden comprobar en una consola de AYN.

## Fase 5: navegación, mando y doble pantalla

Paquete `com.bisel.launcher.navegacion`. No conoce a `Estado`.

| Pieza | De qué es dueña |
|---|---|
| `Recorrido` | La vista, lo elegido, el camino de vuelta y qué se dejó elegido en cada sitio. No sabe de botones ni de pantallas |
| `Contenido` | Qué zonas y qué cosas hay en cada vista. Lo pone `Estado` |
| `Mando` | Las teclas, los gatillos, los sticks, la repetición y Start mantenido. No sabe qué hace cada botón |
| `Mandado` | A quien manda el mando. Lo es `Estado` |
| `Texto` | La búsqueda, el campo que se rellena y el teclado de Bisel |
| `Reparto` | Qué va en cada pantalla. Un valor que se calcula entero cada vez, sin nada guardado |
| `Botones` | Qué hace cada botón en cada vista. De ahí salen la barra de ayuda y lo que pasa al pulsar |

`Vista` y `Pestana` están en `Vista.kt`. Solo `Mando` conoce las teclas de Android, y lo mira `FronterasTest`.

### Orden de un botón

1. Se está abriendo un juego: no hace nada.
2. Hay una pregunta delante: A elige y B cancela.
3. Está el menú rápido: A elige, B y Start lo cierran, y Select cambia las pantallas si hay dos.
4. Lo que diga `Botones` para la vista.

R3 cambia las pantallas siempre que haya dos y no se esté en el asistente. El vídeo de bienvenida va antes que todo: cualquier botón lo salta.

### Volver

Se recuerda qué se eligió, no en qué puesto estaba. Si la lista ha cambiado, se busca; si ya no está, se sigue en su puesto. Las vistas que ya no existen se saltan. Un campo a medias no es un sitio al que se vuelva: se tira lo escrito y lo que se iba a hacer con ello.

Cambiar las pantallas de sitio no toca el recorrido: hay una sola selección, se vea donde se vea.

### Qué va en cada pantalla

| Situación | Donde se elige | La otra |
|---|---|---|
| Una pantalla | Todo en ella | Nada |
| Dos | La pequeña, con las listas | La grande, con el arte |
| Dos, cambiadas | La grande | La pequeña |
| Ajustes | La grande | La pequeña enseña cómo queda |
| Jugando | La que queda libre | El juego |
| Pasos en otra app | La grande | La pequeña, con los pasos |

### De primeras, menos

Nada de esto cambia el recorrido, que sigue siendo una lista de zonas con un cursor.

- **Ficha.** `ACCIONES` es solo jugar. Debajo van `PREMIO` (los logros, si se saben), `MAS` y `VALORES`. Con una pantalla, `Estado.enJugar` decide cuál de las dos partes se dibuja; con dos, la primera va arriba y la segunda abajo, a la vez. Con el menú entero arriba los botones siguen en una fila, porque la compañía de abajo ya lleva la descripción y los datos. Jugando arriba, jugar baja con las listas.
- **Opciones de un juego.** `Paginas.gruposDe` parte la lista por sus títulos. Con una pantalla, `Lista` pliega los grupos en los que no está el cursor; con dos, abajo se ve solo el actual y `GruposArriba` los enseña todos.
- **Buscar** (`Estado.encontrados`, `Estado.hallados`): juegos, consolas, apps y ajustes, lo mismo con una y con dos pantallas. Solo cambia el dibujo: `BuscarTodo` con el teclado a un lado y, con las listas en una pantalla y el arte en la otra, `BuscarApilado` con el teclado debajo. Los pasos de cruceta de los dos están en `CaminoBuscar`.
- **Páginas largas de Ajustes** (`Paginas.LARGAS`), solo con una pantalla: `partir` separa lo que más se toca y lo guarda detrás de «Más». `Estado.desplegada` dice cuál está abierta y se olvida al salir. El buscador mira la página entera.

### Cambios que se notan

Ninguno a propósito. Lo recordado de cada vista tiene ahora un tope de 400, para que una sesión larga no lo haga crecer sin fin.

### Pruebas

- `RecorridoTest`: Inicio, consola, ficha y vuelta al mismo juego, listas que cambian, lo que desaparece, búsqueda, campo a medias, renombrar y 5.000 idas y vueltas.
- `MandoTest`, con un reloj de mentira: Start antes, en y después de los 550 ms, lo elegido que cambia mientras se mantiene, foco perdido, repetición, A y B cambiados, teclado de verdad, gatillos dobles, sticks y vídeo.
- `RepartoTest`: las 96 combinaciones de pantallas frente a las reglas de la 0.3.26.
- `TextoTest`: una contraseña a medias no llega a la búsqueda ni se usa.
- `pantallas.sh`, en el Android virtual: el recorrido completo con Select y R3, y un vídeo con los dos paneles.

### Límites que quedan

- `Estado` sigue decidiendo a dónde lleva cada cosa que se elige.
- Un mando desconectado a mitad de una pulsación solo se ha probado como pérdida de foco.

## Fase 6: temas y presentación

Paquete `com.bisel.launcher.aspecto`. No conoce a `Estado` ni dibuja nada.

| Pieza | De qué es dueña |
|---|---|
| `Estilo` | Todo lo que decide cómo se ve una pantalla: colores, letra, esquinas, marca, fondo, ritmo y formato. `Estilo.de` es la única que lo calcula |
| `Superficie` | De qué pantalla se trata: principal o no, si hay dos, qué lienzo usa y si se ha arrancado a salvo |
| `Telon` | El fondo que toca en esa pantalla, con su velo. Liso si el elegido es solo para la otra |
| `Colores` | Los colores, ya con el contraste corregido |

Cuatro cosas distintas que antes se miraban a la vez:

- **Formato** (`Tema`): cómo se reparte la pantalla. Escaparate, Vitrina, Cartel, Panorámico y Tipográfico.
- **Tema** (`Lamina`): los 14 que trae Bisel. Ponerlo escribe unos ajustes y guarda los de antes en `SinTema`; quitarlo los devuelve.
- **Personalización** (`Ajustes`): lo que se cambia a mano. Manda sobre el tema puesto.
- **Pantalla** (`Superficie`): lo que solo vale en una de las dos.

### Quién lo usa

`Pantalla` calcula el estilo de la suya y lo reparte con `LocalEstilo`. Las piezas leen de ahí. `LocalAjustes` queda para lo que se enseña: qué imagen, si hay nombres, qué datos. La muestra de Ajustes calcula uno por miniatura, así que cada una se ve con su propio fondo y su letra, y no ejecuta nada.

Las piezas sueltas (`Piezas`, `Fondos`, `Video`, `Lector`, `Listas`) y los avisos, las preguntas y el menú rápido reciben lo que enseñan y qué hacer al tocarlos, no `Estado`. Lo mira `FronterasTest`.

### Diferencias que se ven

- Con las pantallas cambiadas y el fondo en una sola, las listas usan el fondo de la pantalla en la que están: donde hay imagen, se oscurecen los bordes para que se lean las secciones y la ayuda. Antes miraban siempre el de la pequeña.
- En la muestra de Ajustes, el gris de los textos es el de cada miniatura y no el de la pantalla donde está la muestra.

### Pruebas

- `EstiloTest`: los 14 temas por los cinco formatos, todos los colores a mano y todas las combinaciones de fondo, frente a los cálculos de la 0.3.26. También quitar un tema, el arranque a salvo y el contraste de cada tema.
- 548 pares de capturas de antes y después con la misma biblioteca, comparados punto a punto: los 14 temas y ninguno, en los cinco formatos, con una y dos pantallas, y 14 combinaciones a mano. Son iguales 538. Las otras 10 son las dos diferencias de arriba.
- `aspecto.sh`, en el Android virtual.

### Límites que quedan

- Las vistas enteras (`Pantalla`, `Contenido`) siguen recibiendo `Estado`, porque son las que eligen qué enseñar.
- El fondo de Android lo pinta el sistema: Bisel solo decide si lo deja ver.

## Fase 7: cómo queda

### Quién depende de quién

`ui` mira a todos y nadie mira a `ui`. Entre los paquetes que han salido de `Estado` se depende en un solo sentido:

| Paquete | Depende de |
|---|---|
| `preferencias` | Nada de los demás |
| `aspecto` | Nada de los demás |
| `navegacion` | Nada de los demás |
| `biblioteca` | `preferencias` |
| `descargas` | Nada de los demás |
| `red` | `descargas` |
| `sesiones` | Nada de los demás |

Los modelos (`Ajustes`, `Vista`, `Biblioteca`) y `Estado` están en la raíz. Ningún paquete recibe `Estado`, salvo `ui`. `:nucleo` no conoce Android ni a los demás módulos, y `:samba` solo conoce `:nucleo`. Todo esto lo mira `FronterasTest`.

### De dónde sale cada efecto

| Efecto | Dónde nace | Cuántos hay |
|---|---|---|
| Escribir ajustes | `Escritor`, a través de `RepositorioAjustes` | Uno por proceso |
| Leer las carpetas de juegos | `Escaneo` | Uno a la vez |
| Bajar un juego | `Transferencia`, de una en una | Uno por proceso |
| Abrir y cerrar un emulador | `Sesiones`, a través de `Aparato` | Una sesión |
| Subir o traer una partida | `PartidasRomm` | Una por juego a la vez |
| Teclas, gatillos y sticks | `Mando` | Uno por proceso |
| Pantallas que se conectan o se van | `PrincipalActivity` | Un oyente, que se quita al cerrarla |
| Pantalla encendida, apps que cambian, perfiles de AYN | `BiselApp` | Un oyente de cada |
| Sonido y vibración | `Estado.sonar` | Uno para las dos pantallas |

### Cómo se sustituye cada adaptador en una prueba

| De verdad | En la prueba | Dónde hay un ejemplo |
|---|---|---|
| `Almacen` | Otro `DiscoAjustes` | `RepositorioAjustesTest` |
| `AparatoAndroid`, `EnCasa` | Otro `Aparato` y otra `Casa` | `SesionesTest` |
| `SitioAndroid`, RomM | Otro `Sincronia.Sitio` y un servidor de mentira | `PartidasRommTest` |
| `DeRomm`, la carpeta compartida | Otra `Procedencia` | `DescargasTest` |
| El reloj del mando | Otro `Reloj` | `MandoTest` |
| Lo que hay en cada vista | Otro `Contenido` | `RecorridoTest` |
| Los hilos | El `CoroutineScope` y el `CoroutineDispatcher` del constructor | Todas |

### Lo que se guarda en memoria y hasta dónde crece

| Qué | Límite |
|---|---|
| Lo recordado de cada vista | 400 vistas |
| Textos ya traducidos | 5.000, y se vacía |
| Colores mirados de cada imagen | 800, y se vacía |
| Copias de partidas ya leídas | 256 |
| Turnos por juego | Se quitan al soltarlos |
| Imágenes que han fallado | Hasta que se vuelve a buscar |
| Sesiones cerradas y contadas | Un número por juego abierto, hasta que se cierra Bisel |
| Descargas pedidas que no llegaron | Una línea cada una, hasta que se cierra Bisel |
| Tamaño y logros de los juegos | Uno por juego de la biblioteca |

### Lo que se ha retirado

- Código sin nadie que lo usara y 32 importaciones.
- La vuelta entre `red` y `descargas`: la cuenta con la que se pide un juego está ahora con las descargas.

Se conservan a propósito los lectores de formatos anteriores y lo que Bisel hace cuando la consola no es de AYN, no tiene segunda pantalla o no puede con el 3D.

### Cambios que se notan

- Un juego abierto justo después de actualizar Bisel ya no se tapa. Android puede tardar varios segundos en avisar de que la actualización ha acabado, y Bisel se volvía a abrir encima, daba el juego por no empezado y no subía la partida. Ya pasaba en la 0.3.25.

### Lo que sigue en `Estado`

`Estado.kt` conecta las piezas y decide a dónde lleva cada cosa que se elige, además de las páginas de aparatos, PC y PS5. Separarlo más ya no quita dependencias: sería repartir pantallas.
