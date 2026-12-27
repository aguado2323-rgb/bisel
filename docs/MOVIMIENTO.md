# Movimiento, sonido y vibración

Nueve versiones, M1 a M9, después de la arquitectura. Aquí está lo que se adelanta mientras tanto y cómo se conecta.

**Está conectado en la rama y no se ha publicado.** Falta la vibración y los perfiles. No entra en `main` hasta que Aldo escriba «R7 OK», y cada versión siguiente espera al «Mn OK» de la anterior.

## Registro

| Fase | Commit | Qué hay | Qué falta | Portal | Thor dos | Thor una |
|---|---|---|---|---|---|---|
| M1 Movimiento común | «M1 (sin publicar)» | `Accion`, `Emisor`, `Muelle`, `Movimientos` | Conectado: emisor, foco, paneles y arte | pendiente | pendiente | pendiente |
| M2 Foco | «M1 a M5» | Muelle al elegir y al dejar de estarlo; corriendo no crece. Sombra difusa en claro o con fondo | Verlo en las consolas | pendiente | pendiente | pendiente |
| M3 Velocidad | «M3 (sin publicar)» | `Velocidad` | Conectada: `Mandado.soltado` y `Rumbo.paso` | pendiente | pendiente | pendiente |
| M4 Consolas y fondos | «M1 a M5» | El arte se funde en 320 ms. El cambio de consola ya duraba 286 y las imágenes tardías ya se descartaban | Hecho: el logo de la consola se posa del 97 al 100 %, y «Posarse» es una forma nueva y opcional de cambiar el fondo. Verlo en las consolas | pendiente | pendiente | pendiente |
| M5 Acciones | «M1 a M5» | Panel 230 y 160 ms, pulsar 97,5 %, tope 5 dp. Pregunta e interruptor ya cumplían | Hecho: Favorito da un impulso del 4 % al marcarlo. Verlo en las consolas | pendiente | pendiente | pendiente |
| M6 Sonido | «M6 (sin publicar)», dos | Signature V2.1 en `res/raw`, `Mezclador`, `Identidad` y `Altavoz`, conectados en `Sonidos` | Escucha aprobada el 27-12-2026; falta probarla en las consolas | pendiente | pendiente | pendiente |
| M7 Vibración | «M7 (sin publicar)» | `Pulsador`, `Vibrador` | Calibrar en cada consola, conectarla | pendiente | pendiente | pendiente |
| M8 Perfiles | «M8 (sin publicar)» | `Caracter` | Ajustes guardados, página, traducción | pendiente | pendiente | pendiente |
| M9 Medición | «M9 (sin publicar)» | `fluidez.py` y el recorrido de cien juegos en `VelocidadTest` | Medir R7 y M9 en la misma consola | pendiente | pendiente | pendiente |

Base: 0.3.26, código `58f198c`. Cada fase va en sus commits, para llevar a cada versión solo los suyos.

## Piezas

- `:nucleo`, paquete `respuesta`: las reglas, sin Android y con sus pruebas.
- `:app`, paquete `respuesta`: `Altavoz` y `Vibrador`, que solo hacen lo que las reglas deciden.

Un suceso sale de `Emisor` una vez, con su hora, y de ahí van a la vez la imagen, el sonido y la vibración. El sonido y la vibración llevan cuentas de tiempo separadas.

## Cómo se conecta

1. **Emisor.** `Estado.sonar` sigue siendo el único sitio, también con dos pantallas. Cada orden del mando o del dedo se envuelve en `emisor.pulsacion(hora) { … }`: si dentro se acepta y además se marca un favorito, responde solo el favorito.
2. **Velocidad.** `Mando` avisa con `Mandado.soltado()`, también al perder el foco. `Estado.avanzar` lleva la cuenta en `Velocidad` y deja el resultado en `Rumbo.paso`.
3. **`avanzar` solo se llama si lo elegido se ha movido.** Al llegar a un tope, pulsar otro botón o cambiar de vista, el recorrido se olvida.
4. **Ritmo.** Desde la fase 6 se lee de `LocalEstilo`, no de `LocalAjustes`.
5. **Ajustes.** Los nuevos nacen con el valor que deja todo como estaba y se clasifican en `Parte`. Al actualizar no se aplica ningún perfil: se enseña el más parecido y cuántas cosas cambian.

6. **Sonidos V2.1.** Ya conectados. Al unir la fase 5 de la arquitectura hay que conservar tres cosas de `Estado`: `sonar(toque, repetida)`, que distingue rápido de mover; `enUnaPulsacion`, que deja un solo sonido por pulsación; y `sonarBienvenida`, que suena una vez por vídeo.

## Lo que se aparta del encargo o de la guía

- **Fin de la ráfaga a los 180 ms, no a los 120.** Entrando con toques a menos de 140 ms y saliendo a los 120, quien pulse cada 130 entraría y saldría en cada toque. Con el botón mantenido manda soltarlo, no el reloj.
- **`DESIGN.md` dice que nada rebota y que el marco no viaja de una carátula a otra.** El encargo pide foco con muelle y marco continuo donde exista. No existe en ninguna lista, así que sigue sin viajar; la guía ya recoge el muelle y la sombra.
- **«Agrandar lo elegido» ya existe y viene al 6 %.** El encargo pide 4 y 5 %. Quien lo tenga guardado lo conserva.
- **El perfil equilibrado se llama Natural, no Bisel.** Es el nombre del encargo de sonido V2, posterior.
- **La vibración respeta la de Android.** Si allí está quitada la respuesta al tocar, Bisel deja de vibrar aunque esté activada. Antes no lo miraba: en M7 hay que decirlo en Ajustes, como con las animaciones.

## Sin comprobar

- El movimiento solo se ha compilado y probado por partes: nadie lo ha visto en una pantalla.
- La vibración no se ha probado en ningún motor. No se sabe qué admiten el de la Thor y el de la Portal.
- `fluidez.py` se ha probado con datos inventados, no con una consola.
