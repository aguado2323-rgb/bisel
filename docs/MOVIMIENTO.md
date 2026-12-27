# Movimiento, sonido y vibración

El encargo son nueve fases, M1 a M9, sobre la arquitectura ya terminada (0.3.32). Van en tres publicaciones:

| Publicación | Fases | Qué cambia |
|---|---|---|
| Movimiento 1/3 | M1 a M5 | Foco con muelle y sombra, velocidad del mando, logo que se posa, fondo «Posarse», paneles, favorito y tope |
| Movimiento 2/3 | M6 y M7 | Signature V2.1 y vibración según el motor |
| Movimiento 3/3 | M8 y M9 | Perfiles, ajustes en una página, movimiento reducido y medición |

## Piezas

- `:nucleo`, paquete `respuesta`: las reglas, sin Android y con sus pruebas.
- `:app`, paquete `respuesta`: `Altavoz` y `Vibrador`, que solo hacen lo que las reglas deciden.

Un suceso sale de `Emisor` una vez, con su hora, y de ahí van a la vez la imagen, el sonido y la vibración. El sonido y la vibración llevan cuentas de tiempo separadas.

## Cómo se conecta

1. **Emisor.** `Estado.sonar` es el único sitio del que sale una respuesta, también con dos pantallas. Cada orden va dentro de `enUnaPulsacion`: si se acepta y además se marca un favorito, responde solo el favorito.
2. **Velocidad.** `Mando` avisa con `Mandado.soltado()`, también al perder el foco. `Estado.avanzar` lleva la cuenta en `Velocidad` y deja el resultado en `Rumbo.paso`. Solo se llama si lo elegido se ha movido: en un tope, con otro botón o al cambiar de vista, el recorrido se olvida.
3. **Imagen.** `Modifier.presencia` pide el muelle a `Movimientos` según el paso. Lo que lleva cada pantalla (sombra, movimiento reducido, lo que tarda en desplazarse una lista) sale de `Estilo`.
4. **Sonido y vibración.** `Sonidos`, en `Actividades.kt`, pasa cada suceso al `Mezclador` y al `Pulsador`, que llevan cuentas de tiempo separadas.
5. **Perfiles.** `Caracter` cambia varios ajustes a la vez y no se guarda cuál está puesto: se sabe mirando los valores. Al actualizar no se aplica ninguno, y ninguno enciende lo que está quitado.

Para ver qué suena y qué vibra en una consola: `adb shell setprop log.tag.BiselSonido DEBUG` y `adb logcat -s BiselSonido`.

## Lo que se aparta del encargo o de la guía

- **Fin de la ráfaga a los 180 ms, no a los 120.** Entrando con toques a menos de 140 ms y saliendo a los 120, quien pulse cada 130 entraría y saldría en cada toque. Con el botón mantenido manda soltarlo, no el reloj.
- **`DESIGN.md` dice que nada rebota y que el marco no viaja de una carátula a otra.** El encargo pide foco con muelle y marco continuo donde exista. No existe en ninguna lista, así que sigue sin viajar; la guía ya recoge el muelle y la sombra.
- **«Agrandar lo elegido» ya existe y viene al 6 %.** El encargo pide 4 y 5 %. Los ajustes de fábrica no se escriben en el archivo, así que bajarlo lo habría cambiado a quien nunca lo tocó: Natural se queda en el 6 %.
- **El perfil equilibrado se llama Natural, no Bisel.** Es el nombre del encargo de sonido V2, posterior.
- **La vibración respeta la de Android.** Si allí está quitada la respuesta al tocar, Bisel deja de vibrar aunque esté activada. Antes no lo miraba. Se dice en el renglón de la vibración, como con las animaciones.

## Sin comprobar

- La Thor y la Portal de verdad. En el Android virtual se ve el movimiento, pero no se oye ni vibra, y su fluidez solo sirve para comparar dos versiones.
- La vibración no se ha probado en ningún motor. No se sabe qué admiten el de la Thor y el de la Portal, y la fuerza está sin calibrar.
- Los fotogramas a 60, 90 y 120 Hz y la espera entre pulsar y ver el cambio. Para medirlos en la consola: recorrer los mismos cien juegos tres veces en cada versión, guardar `dumpsys gfxinfo PAQUETE framestats` y compararlos con `herramientas/fluidez.py`.
