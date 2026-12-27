# Movimiento, sonido y vibración

Nueve versiones, M1 a M9, después de la arquitectura. Aquí está lo que se adelanta mientras tanto y cómo se conecta.

**Nada de esto está conectado todavía.** Bisel sigue sonando, vibrando y moviéndose como antes. No entra en `main` hasta que Aldo escriba «R7 OK», y cada versión siguiente espera al «Mn OK» de la anterior.

## Registro

| Fase | Commit | Qué hay | Qué falta | Portal | Thor dos | Thor una |
|---|---|---|---|---|---|---|
| M1 Movimiento común | «M1 (sin publicar)» | `Accion`, `Emisor`, `Muelle`, `Movimientos` | Conectar el emisor y pasar una transición | pendiente | pendiente | pendiente |
| M2 Foco | | | Todo | pendiente | pendiente | pendiente |
| M3 Velocidad | «M3 (sin publicar)» | `Velocidad` | Conectarla a `Mando` | pendiente | pendiente | pendiente |
| M4 Consolas y fondos | | | Todo | pendiente | pendiente | pendiente |
| M5 Acciones | | | Todo | pendiente | pendiente | pendiente |
| M6 Sonido | «M6 (sin publicar)», dos | 17 muestras de la V1, V2 en `sonidos_v2.py`, `Mezclador`, `Altavoz` | Que Aldo elija A, B o C; pasar la V2 a `res/raw` y conectarla | pendiente | pendiente | pendiente |
| M7 Vibración | «M7 (sin publicar)» | `Pulsador`, `Vibrador` | Calibrar en cada consola, conectarla | pendiente | pendiente | pendiente |
| M8 Perfiles | «M8 (sin publicar)» | `Caracter` | Ajustes guardados, página, traducción | pendiente | pendiente | pendiente |
| M9 Medición | «M9 (sin publicar)» | `fluidez.py` y el recorrido de cien juegos en `VelocidadTest` | Medir R7 y M9 en la misma consola | pendiente | pendiente | pendiente |

Base: 0.3.26, código `58f198c`. Cada fase va en sus commits, para llevar a cada versión solo los suyos. Todo son archivos nuevos: la arquitectura no los pisa.

## Piezas

- `:nucleo`, paquete `respuesta`: las reglas, sin Android y con sus pruebas.
- `:app`, paquete `respuesta`: `Altavoz` y `Vibrador`, que solo hacen lo que las reglas deciden.

Un suceso sale de `Emisor` una vez, con su hora, y de ahí van a la vez la imagen, el sonido y la vibración. El sonido y la vibración llevan cuentas de tiempo separadas.

## Cómo se conecta

1. **Emisor.** `Estado.sonar` sigue siendo el único sitio, también con dos pantallas. Cada orden del mando o del dedo se envuelve en `emisor.pulsacion(hora) { … }`: si dentro se acepta y además se marca un favorito, responde solo el favorito.
2. **Velocidad.** `Mandado` (`navegacion/Mando.kt`, desde la fase 5 de la arquitectura) recibe `repetida` pero no se entera de cuándo se suelta: hay que añadirle ese aviso. Los sitios son `soltar` y `perderFoco`.
3. **`Velocidad.avanza` solo se llama si lo elegido se ha movido.** Al llegar a un tope corriendo se emite `TOPE` una vez y se llama a `olvida()`; si no, al soltar contaría como parada. Lo mismo al pulsar otro botón.
4. **Ritmo.** Desde la fase 6 se lee de `LocalEstilo`, no de `LocalAjustes`.
5. **Ajustes.** Los nuevos nacen con el valor que deja todo como estaba y se clasifican en `Parte`. Al actualizar no se aplica ningún perfil: se enseña el más parecido y cuántas cosas cambian.

6. **Sonidos V2.** Cuando Aldo elija, se copian los archivos de `App_16bit` a `res/raw` y `Mezclador.nivel` pasa a 1 para todos: la V2 ya lleva los niveles dentro. La bienvenida suena solo al encender, nunca al volver del emulador ni de segundo plano. Al bajar el volumen a cero se llama a `Altavoz.calla()`.

## Lo que se aparta del encargo o de la guía

- **Fin de la ráfaga a los 180 ms, no a los 120.** Entrando con toques a menos de 140 ms y saliendo a los 120, quien pulse cada 130 entraría y saldría en cada toque. Con el botón mantenido manda soltarlo, no el reloj.
- **`DESIGN.md` dice que nada rebota y que el marco no viaja de una carátula a otra.** El encargo pide foco con muelle y marco continuo cuando exista. Se decide y se corrige la guía en M2.
- **«Agrandar lo elegido» ya existe y viene al 6 %.** El encargo pide 4 y 5 %. Quien lo tenga guardado lo conserva.
- **El perfil equilibrado se llama Natural, no Bisel.** Es el nombre del encargo de sonido V2, posterior.
- **La vibración respeta la de Android.** Si allí está quitada la respuesta al tocar, Bisel deja de vibrar aunque esté activada. Antes no lo miraba: en M7 hay que decirlo en Ajustes, como con las animaciones.

## Sin comprobar

- Aldo ha valorado la V1 con un 7,3 sobre 10. La V2 aún no la ha escuchado nadie.
- La vibración no se ha probado en ningún motor. No se sabe qué admiten el de la Thor y el de la Portal.
- `fluidez.py` se ha probado con datos inventados, no con una consola.
