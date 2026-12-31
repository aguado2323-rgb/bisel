# Bisel: guía de diseño

Léela antes de tocar cualquier pantalla. Los valores salen del código (`b15491e`, 26-12-2026). Lo marcado **(nuevo)** es una regla propuesta que el código todavía no cumple. Si el código y esta guía no coinciden, corrige uno de los dos en el mismo cambio.

## 1. Principios

1. **El juego manda.** El arte es lo más vistoso de la pantalla; la interfaz es negra, blanca y de un solo color de acento.
2. **Primero el mando.** Todo se alcanza con cruceta y botones. El tacto es un extra.
3. **Un solo foco.** De un vistazo se sabe qué va a pasar al pulsar A.
4. **Nada se mueve sin motivo.** Al pasar por una lista, lo de alrededor no cambia de sitio.
5. **Sobrio, no infantil.** Sin pegatinas, degradados decorativos, sombras de relleno ni mascotas. La única sombra es la de lo elegido.

## 2. Pantallas

Bisel dibuja sobre un lienzo de ancho fijo y sustituye la densidad de Android (`Pantalla.kt`). En el código se escribe `.dp`, pero **1 punto de Bisel no es 1 dp**.

| Pantalla | Píxeles | Lienzo en puntos | 1 punto en dp reales | 48 dp de Material equivalen a |
|---|---|---|---|---|
| Thor, arriba (6") | 1920 × 1080 | 960 × 540 | 0,87 | 55 puntos |
| Thor, abajo (3,92") | 1240 × 1080 | 560 × 488 | 0,84 | 57 puntos |
| Odin 3 Portal (7") | 1920 × 1080 | 960 × 540 | 1,02 | 47 puntos |

- La Odin y la pantalla de arriba de la Thor muestran el mismo diseño, un 17 % más grande en la Odin. **La legibilidad se decide en la Thor.**
- `LocalGrande` distingue la grande de la pequeña. No compares píxeles ni nombres de modelo.
- Margen lateral: 40 en la grande, 14 en la pequeña.
- Cabecera: 60 con una pantalla, 56 en la de listas con dos. Línea de ayuda: 46.
- Todo debe aguantar interfaz de 60 a 140 %, texto de 60 a 150 % y títulos de 40 a 160 %.

## 3. Color

Usa siempre `LocalColores.current`. Ningún color literal en una pantalla, salvo blanco o negro sobre un velo propio.

| Token | Para qué | Oscuro puro | Claro puro |
|---|---|---|---|
| `bg` | Fondo | `#000000` | `#F7F7F5` |
| `s1` | Casillas y grupos | `#121214` | `#FFFFFF` |
| `s2` | Placas, teclas, diálogos | `#1E1E21` | `#E8E8E4` |
| `ln` | Líneas y vías de barras | `#2B2B2E` | `#D8D8D3` |
| `fg` | Texto principal | `#F5F5F2` | `#131314` |
| `mu` | Texto secundario | `#A5A5A1` | `#5C5C58` |
| `ac` | Acento (naranja de serie) | `#FF7033` | `#B53C06` |
| `se` / `so` | Foco y lo que se lee encima | `fg` / `on` | `fg` / `on` |
| `gr` | Error, sin red, borrar, batería ≤ 15 % | `#FF6B60` | `#B3261E` |

Los tonos Gris, Frío y Cálido solo cambian `bg`, `s1`, `s2` y `ln`. En todos, `fg` y `mu` superan 4,5:1.

**El acento significa «aquí estás» o «esto actúa».** Nunca error, aviso ni batería baja: para eso está `gr`, porque el acento puede ser verde. Los avisos van con los colores al revés que la pantalla, así que llevan el `gr` del otro tema.

**Colores de estado.** Como `gr`, superan 4,5:1 sobre `bg`, `s1` y `s2` en los cuatro tonos.

| Token | Para qué | Oscuro | Claro |
|---|---|---|---|
| `vivo` | Encendido, conectado | `#4CCB78` | `#176B30` |
| `espera` | En reposo, pendiente | `#E8AE45` | `#7A5200` |

Un estado nunca se distingue solo por el color: lleva también forma, icono o palabra. De un PC o una PS5 lo dibuja `MarcaEstado`, siempre igual: punto lleno (encendido), medio punto con aro (en reposo), aro vacío (apagado o sin respuesta) y aro a trazos (sin comprobar). «Sin comprobar» no es «No responde»: mientras no se ha preguntado, se dice así.

**Lo aplicado** (filtro, pestaña, sección o consola abierta) lleva `acentuada()`, el acento al 20 % en oscuro y al 16 % en claro, con el texto en `fg`. Nunca `mu` encima: ahí baja de 4,5:1. El color del foco es solo del mando, así que lo aplicado y lo señalado se distinguen aunque estén en sitios distintos.

**Contraste mínimo:** 4,5:1 en texto; 3:1 en títulos desde 34 puntos, iconos y marcas de foco. No bajes la opacidad de `mu` en texto.

**Texto sobre arte.** Tiene que leerse sobre una imagen casi blanca y sobre una casi negra. Lo resuelve `ArteConTitulo`; úsalo en vez de escribir texto sobre una imagen por tu cuenta.

- **Abajo:** degradado de `bg` desde el 34 % de la altura hasta 0,92 en el borde.
- **A media altura:** el arte se oscurece poco y cada texto lleva detrás `respaldo()`, muy suave, y un `cerco` pegado a las letras. Nada de placas ni manchas que se vean.
- En Escaparate con dos pantallas el título va **abajo**, como el de las consolas: así no tapa caras y no salta de sitio al pasar de una consola a un juego.
- Donde el título va a la izquierda sin `ArteConTitulo` (PC, Streaming y PS5 con los formatos Vitrina, Panorámico y Tipográfico), el arte se funde desde `franja` (20 % del ancho de serie, ajustable de 0 a 40) y lleva el mismo degradado de abajo.
- En Vitrina, la carátula ocupa todo el alto entre los márgenes (`caratulaTamano`, de 40 a 100 %) y como mucho media pantalla de ancho. Si llega hasta la hora, la hora se pone a su derecha.
- En los degradados sobre el arte, **dos tramos como mucho**. Con tres, el Android virtual se cerraba al abrir Ajustes con el tema Cartel. En la Thor no se ha comprobado.

## 4. Letra

Archivo variable, siempre con `Texto` o `Titular`, que ya aplican tamaño, grosor y tipografía elegidos.

| Papel | Tamaño | Peso |
|---|---|---|
| Tecla L1/R1 | 13 | 700 |
| Nota, etiqueta de dato | 14 | 600 |
| Apoyo, rótulo de fila | 15 | 600, 700 si está activo |
| Cuerpo | 16 | 400 seguido, 600 suelto |
| Renglón de lista | 17 | 600 |
| Título de casilla o panel | 20 | 700 |
| Título de página | 28 | 720 |
| Titular S / M / L / XL | 34 / 40 / 48 / 58 | 700, ancho 108 |

- **No añadas tamaños (nuevo).** Hoy hay más de 30 distintos. Al tocar una pieza, llévala al más cercano de la tabla.
- La jerarquía sale del peso y de `fg` frente a `mu`, no de un punto más o menos.
- Mínimo 13 al 100 %. El tema Tipográfico es la única excepción por arriba (76 a 380).
- Texto seguido: interlineado de 1,4 y 620 puntos de ancho como mucho.

**Letra grande.** Se comprueba al 60, 100 y 150 %, en español y en inglés. Lo que tiene un alto fijo suma `aireDeLetra()` para no cortar las letras. Si el detalle del botón principal no cabe entero (`cabeDetalle`), se escribe con los datos del juego. En el pie, `Teclitas` no quita la ayuda al azar: se quedan A, B, lo de mantener Start, los menús, y se cae lo demás desde el final.

## 5. Medidas

- **Espacios (nuevo):** 2, 4, 6, 8, 12, 16, 24 y 40, más 14 como margen de la pequeña y de los renglones. No inventes intermedios.
- **Radios:** siempre `esquina(n)`, para respetar Rectas, Suaves y Redondas. Carátula 7, casilla 10, marco 12 a 14, diálogo 18.
- **Píldoras:** secciones, teclas, filtros e interruptores son redondos siempre. Usa `CircleShape`.
- **Renglón:** 51; compacto 45; con imagen 62. Botón de diálogo 54. Botones de la ficha 62.
- **Zona táctil (nuevo):** 56 en la pequeña y 48 en la grande, aunque el dibujo sea menor. Un renglón a todo el ancho puede quedarse en 51.
- **Un dibujo, un significado:** las ondas son el wifi; Streaming lleva la pantalla que emite.
- **Iconos:** Lucide, trazo de 2 sobre 24. Tamaños habituales: 17, 19 y 21; 38 en casillas grandes.

## 6. Foco y estados

| Estado | Cómo se ve | Con qué |
|---|---|---|
| **Foco** | Marco en carátulas y casillas; relleno en renglones. Color `se` | `marco()`, `fila()` |
| **Dónde estoy** (sección, pestaña, página abierta) | Placa de `ac` al 16-20 % e icono o raya en `ac` | Como `Secciones` |
| **Activado** (favorito, acción principal) | Relleno de `ac`, texto `ao` | `BotonFicha` |
| **Sin descargar** | Arte al 50 % y flecha | `Bajar` |

- En cada pantalla hay **un** elemento con `se`. Una pestaña activa nunca va rellena de `fg`.
- `marco()` reserva su hueco esté o no elegido: la vecina no se mueve. No lo sustituyas por un `border` suelto.
- El foco debe verse con las cinco marcas (Automática, Marco, Relleno, Resplandor, Línea).
- El resplandor sale de su casilla. Toda lista que se desplace le deja sitio con `rebosa(sangre())` y ese mismo margen de contenido; si no, se corta de golpe en el borde.
- El foco no cambia solo. Si lo elegido desaparece, pasa al vecino más cercano. Al volver con B, se recupera donde estaba.
- Contra un tope, el contenido cede 9 puntos y vuelve (`cede`).
- La línea de ayuda sale de `Botones.de()`. No escribas ayudas a mano.

**Esquina de estado (`Hora`):** hora, wifi, Bluetooth, tanto por ciento y batería, en ese orden. Lo encendido va en `fg` y lo demás en `mu`. El Bluetooth apagado no se dibuja; conectado lleva un punto a cada lado, y mide igual que sin conectar. Sin red salen los arcos tachados con `gr`, aunque el wifi esté quitado. Si añades algo ahí, súmalo también al rincón que descuentan las secciones (`rincon`, en `Contenido.kt`): si no, la batería se aplasta.

**Mando:** A abre, B vuelve, X favorito o sugerir, Y opciones, Start menú (mantenido, juega), Select cambia las pantallas, L1/R1 sección o vecino, L2/R2 filtro o letra. No reasignes un botón en una sola pantalla.

## 7. Dos pantallas

- **Arriba se mira, abajo se elige.** Arriba, arte, título y datos; abajo, listas y rejillas. En Ajustes se invierte: la lista arriba y la muestra abajo.
- Las dos hablan siempre del mismo juego y cambian a la vez.
- En la ficha, la descripción va **siempre en la grande**: sobre el arte si la grande lo enseña, y entre los datos y los botones si las pantallas están cambiadas. Nunca en las dos.
- No repitas arriba un dato que ya se lee abajo.
- En Mi tiempo, las cifras y las gráficas van donde se mira, y los periodos y los juegos, donde se elige. El acento marca el día de hoy; en el calendario del año, más intenso es más tiempo.
- Diálogos y avisos salen donde están las listas; durante el juego, en la pantalla libre. Con un juego o un emulador en la grande, la otra enseña siempre su panel, se abra como se abra. Si el emulador ocupa las dos, Bisel no toca ninguna. El menú rápido, en la grande.
- Todo lo que se ve con dos pantallas debe poder hacerse con una.
- Si solo queda la pequeña, los ajustes van de panel en panel: primero las secciones y, al entrar, lo de dentro a todo el ancho. En la barra se queda lo que cabe, y la hora es lo último en irse.
- En la barra de la grande se lee el nombre de cada sección. Si no caben, primero se quitan los dibujos y, con letra grande, los nombres de las que no están abiertas.
- Nada importante a menos de 14 puntos del borde de la pequeña.
- Lo que se lee mientras se juega (guías, manuales) se maneja entero con el dedo: volver, página y letra van en la cabecera. El mando es del juego.
- Texto para leer seguido: 17, con 1,45 de alto de línea, 14 de margen y 760 de ancho como mucho. Lo que tenga que cuadrar en columnas va en letra fija y se encoge hasta caber; nunca se recorre de lado.

## 8. Rejillas

- Con filas y columnas en 0, Bisel elige según la forma de la carátula. No fijes números: usa `Zona` y `Rejilla`.
- El usuario puede pedir de 1 a 10 columnas. Prueba siempre 2 y 10.
- Debe asomar parte de la fila siguiente, o verse la barra o los puntos.
- Casilla de consola de menos de 84 puntos: nombre corto y número. Carátula de menos de 56: iniciales.
- Sin carátula se escribe el título sobre `s2`. Nunca un hueco vacío.
- Una fila con pocos juegos agrupa las carátulas al principio; no las reparte por todo el ancho **(nuevo)**.

## 9. Movimiento

- Todas las duraciones salen del ritmo (`ritmo.milis`: 420, 220, 110 o 0). Paneles, preguntas y avisos usan `ritmo.hasta(180)` o menos.
- Con «Sin animaciones» no se mueve nada, tampoco diálogos, avisos ni paneles. El fondo animado y las consolas en 3D tienen su propio ajuste.
- **Cuanto más se repite, menos se anima.** Destacar una carátula usa `ritmo.foco` (120 ms). Con la cruceta mantenida, ni el arte ni el título se lucen. Lo que ocurre pocas veces, como abrir un juego, sí puede.
- **Entrar en una vista** (`Transicion.CASCADA`, la de fábrica): carátulas, consolas y piezas de la ficha llegan una detrás de otra: las carátulas con `EnSuTurno(orden)` y el resto con `llega(orden, de, sube)`. A una carátula no le toca hasta que su imagen ha cargado (`Falta`): si no, saldrían todas a la vez al acabar de cargar. Se la espera 300 ms como mucho, y a todas juntas, 1,2 s. Al entrar en una consola, el arte grande se posa. Los renglones de Ajustes y las teclas salen de una vez.
- **Pasar de un juego a otro** (`CambioArte.EMPUJAR`, el de fábrica): el arte nuevo entra por el lado hacia el que se va, según `Rumbo`, y el anterior se aparta un tercio. El título va con él (`asoma`). El arte de los de al lado se carga antes (`Vecinos`), para que se mueva al momento. Las consolas en foto no tapan lo de debajo: se cruzan.
- **Pulsar A** hunde lo elegido un 2,5 %, o un 1,5 % en los renglones, con `hunde()`. No retrasa la orden. Escribiendo, no.
- **Abrir un juego** (`Abriendo`): el arte crece desde lo pulsado, que se apunta con `lugar()`. Si se ha pulsado en la otra pantalla y el arte ya estaba en esta, da un paso adelante. Dura `ritmo.abrir` y tiene que acabar antes de los 450 ms en que se lanza el emulador. Esos 450 ms cuentan desde la pulsación, con la preparación dentro. Con «Sin animaciones», o con las de Android quitadas, no se espera: el emulador se llama en cuanto todo está preparado.
- **Volver** (`Volviendo`): lo mismo al revés, y un aviso con lo jugado. No tapa los botones.
- **De una pantalla a la otra** (`Cruce`): si el arte del juego está en la otra pantalla, sube o baja hasta la del juego, y al volver regresa. Es una sola imagen sobre las dos pantallas (`Mesa`), con el hueco de la bisagra, y cada pantalla dibuja su trozo. Dura `ritmo.cruzar`, y el emulador espera a que llegue.
- **Bienvenida** (`ui/Video.kt`): 4,8 segundos a 60 imágenes. Con dos pantallas la luz nace abajo y sube a la de arriba, donde forma la B; con una, todo ocurre en ella (`bienvenida_solo`). La principal espera a la segunda 1,5 s como mucho y, si no llega, cuenta la animación entera. La firma suena al formarse la B, a los 2,95 s. Con un vídeo propio, la de abajo se queda en negro. El naranja del símbolo es `#FF8800`, también en el icono.
- Si Android tiene quitadas las animaciones, en Bisel tampoco se mueve nada: Movimiento lo dice en el primer renglón.
- Ninguno de los dos espera a que se cargue nada: usan el arte que ya está en la memoria (`Lugares.visto`, `Recuerdo`). Si no, se ve un destello negro, y eso solo se nota en vídeo.
- La animación con la que Android cambia de Bisel al juego no se puede cambiar desde aquí. Con «Sin animaciones» se quita.
- Lo elegido se destaca con un muelle (`Movimientos.foco`), que al cambiar de idea sigue desde donde está. Mantenido no crece; al soltar, crece una vez. El marco no viaja de una carátula a otra y nada se mueve sin parar.
- Lo elegido lleva una sombra difusa (`Estilo.sombra`) solo en tema claro o con un fondo. En negro liso no hay ninguna.
- Entradas con `FastOutSlowInEasing`; lo que cruza la pantalla, con `POSARSE`. Primero sale lo viejo y luego entra lo nuevo: dos textos nunca se cruzan.
- Mantener la cruceta debe ir fluido: el arte espera 80 ms y el modelo 3D, 450 ms.

## 10. OLED

- Con fondo Liso y tono Puro, el fondo es `#000000` exacto. Nada de velos grises a pantalla completa.
- Blanco pleno solo en texto, foco y avisos.
- No uses `keepScreenOn`: que Android apague la pantalla.
- En el panel del juego, justo debajo de las medidas y siempre a la vista: «Atenuar» la deja al 40 % y todo se sigue usando. «Apagar» la pone en `#000000`, sin dibujar ni medir nada, y vuelve al tocarla. Al salir del juego vuelve sola.
- Si el emulador u otra app tapa la pantalla de abajo, un botón de Bisel sobre lo que haya pone el panel encima, y «Emulador», junto a «Apagar», lo quita. Es un círculo de 28 dp dentro de un toque de 40, negro al 80 % con borde blanco de 1,5 dp al 60 % y todo al 40 % de opacidad. Nace pegado a la derecha, a media altura, y se arrastra. Al arrastrarlo sale abajo, en el centro, una X de 64 dp: soltarlo en ella lo quita en ese juego.
- Panel de la Thor durante el juego **(nuevo)**: tras 5 minutos sin tocarlo, oscurecerlo al 40 %. Es lo que más tiempo pasa fijo.

## 11. Textos

- Español e inglés. Cada texto nuevo va también en `en.txt`.
- Botones de una a tres palabras, sin puntos suspensivos. Si no cabe en los dos idiomas, cambia la palabra, no el tamaño.
- Solo pueden cortarse los títulos de juegos y los valores largos.
- Di qué ha pasado y qué hacer. Sin códigos de error a la vista.

## 12. Fallos conocidos

Ninguno abierto. Los seis del 26-12-2026 están arreglados y comprobados en capturas. Apunta aquí los nuevos con su gravedad, dónde están y cómo se arreglan, y borra cada línea al arreglarla.

## 13. Revisión por capturas

Ningún cambio visual está terminado sin capturas **miradas** una a una. Que compile no cuenta.

### Cómo sacarlas

1. En la rama `capturas`, deja en `matrix.parte` de `capturas.yml` solo las partes de la tabla.
2. Sube el cambio a esa rama. Los PNG llegan a `capturas-salida`.
3. Compara con las anteriores, corrige y repite hasta que no falle ningún punto.

| Si cambias… | Parte | Mira sobre todo |
|---|---|---|
| Cualquier texto sobre arte, avisos o errores | `diseno` | todas: `y-*` |
| La hora, el wifi, el Bluetooth o la batería | `esquina` | todas: `w-*` |
| Inicio, consola, ficha | `revision` | `r01`, `r03`, `r05`, `r25`, `r26`; en claro `r61` a `r64`; con dos `r70` a `r73` |
| Ajustes, opciones, diálogos | `revision` | `r07`, `r10` a `r16`, `r24` |
| Los cinco temas | `revision` | `r5-*` y `r5-*-dentro` |
| Color, foco, letra, movimiento, fondos | `temas` | `d01` a `d18`, `e02`, `e03`, `f01` a `f16` |
| Rejillas y formas | `formas`, `columnas` | `g02`, `g03`, `k1` a `k11` |
| PC, Streaming, PS5 | `secciones`, `pc` | `s02`, `s06`, `s13`, `s16`, `s17` |
| Imagen por sección, franja oscura | `artes` | `t02` a `t06`, `t13` y `t14` |
| Entrar, pasar de juego, abrirlo y volver, con una y dos pantallas | `movimiento` | los vídeos `m*.mp4`, fotograma a fotograma. Las demás partes van sin animaciones de Android, que también paran las de Bisel |
| Vitrina y el tamaño de su carátula | `vitrina` | todas: `v*` |
| Selector de imágenes | `aspecto`, `secciones` | `c11` a `c21`, `s20` |
| El resplandor, o la descripción de la ficha | `resplandor` | todas: `x*` |
| La bienvenida | `bienvenida` | los vídeos `b*.mp4` y `comprobaciones-bienvenida.txt` |
| Buscar una guía y leerla | `guias` | todas: `u01` a `u12` |
| Mientras se juega | `uso`, `revision`, `acompana` | `67-doble-jugando`, `r76` a `r76c`, `n01` a `n13` |

Salen en español. Para el inglés, `BISEL_IDIOMA=en-US`.

Si en `comprobaciones-*.txt` pone `ATASCADO`, el Android virtual se ha caído y faltan capturas: no des la revisión por buena. Repite la parte y compárala con el código anterior antes de culpar al emulador.

**Ojo con la pantalla de abajo.** El Android virtual la pinta a la mitad de tamaño, translúcida y encima de la de arriba. Sirve para la distribución, no para juzgar contraste, nitidez ni negros. Eso se mira en la Thor.

### Qué comprobar en cada captura

- [ ] **Cortes.** Ningún botón, pestaña, rótulo ni ayuda acaba en «…» ni toca su borde.
- [ ] **Foco.** Se encuentra en menos de un segundo, es único y su marco no se corta en los bordes.
- [ ] **Contraste.** Medido, no a ojo, en el texto con el fondo más claro: 4,5:1, o 3:1 en títulos.
- [ ] **Arte.** El título no tapa la cara ni el motivo principal.
- [ ] **Solapes.** Título, casillas, aviso, mosca y ayuda no se pisan.
- [ ] **Márgenes.** 40 en la grande, 14 en la pequeña; lo alineado comparte la misma línea.
- [ ] **Más contenido.** Se nota que la lista sigue.
- [ ] **Ayuda.** Cada botón anunciado hace lo que dice.
- [ ] **Dos pantallas.** Las dos hablan del mismo juego y no repiten datos.
- [ ] **Negro.** Con fondo Liso y tono Puro, el píxel de una zona vacía es `#000000`.
- [ ] **Estados.** En escala de grises se siguen distinguiendo.

### Casos extremos

`diseno` ya prueba arte casi blanco y casi negro, título largo y errores con acento verde, en los dos temas. Del resto, añade una captura de cada uno que afecte al cambio:

- [ ] Español e inglés.
- [ ] Texto al 150 % con interfaz al 140 %, y los dos al 60 %.
- [ ] 2 y 10 columnas.
- [ ] Tema claro con arte oscuro, y oscuro con arte casi blanco.
- [ ] Título de más de 40 letras, y juego sin ninguna imagen.
- [ ] 0, 1 y 3 juegos en una consola, y una consola con cientos.
- [ ] Acento verde con un error en pantalla.
- [ ] Esquinas Rectas y Redondas, y las cinco marcas de foco.
- [ ] «Sin animaciones»: capturar a los 50 ms de abrir un panel; ya debe estar entero.

### En la Thor

```bash
adb shell dumpsys SurfaceFlinger --display-id      # número de cada pantalla
adb exec-out screencap -p -d NUMERO > pantalla.png # una captura por pantalla
```

- [ ] A 35 cm se lee la letra más pequeña de las dos pantallas.
- [ ] Tocar la de abajo no le quita el mando al juego de arriba.
- [ ] Select intercambia las pantallas sin parpadeo ni foco perdido.
- [ ] Cerrar y abrir la tapa deja todo donde estaba.
- [ ] Mantener la cruceta en una consola con cientos de juegos va fluido.
- [ ] En una habitación a oscuras, el fondo no se distingue del marco.

### En la Odin 3 Portal

- [ ] Todo cabe en una pantalla sin perder ninguna función de la Thor.
- [ ] Nada parece agrandado de más: es el mismo lienzo, un 17 % mayor.
- [ ] Los pulgares alcanzan lo que se toca sin soltar el mando.
- [ ] Nada depende de Select para llegar a la segunda pantalla.

## 14. De dónde sale

- **[Material 3](https://m3.material.io/)**: zona táctil de 48 dp, escala de espacios y contraste. No se usan sus componentes, sus colores dinámicos ni su aspecto.
- **[Apple, foco y selección](https://developer.apple.com/design/human-interface-guidelines/focus-and-selection)**: un foco inconfundible, que no se mueve solo, y sitio para que lo elegido crezca. No se copia el aspecto de tvOS.
- Cuando choquen con los principios del apartado 1, ganan los principios.
