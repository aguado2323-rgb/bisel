# Sonidos de la interfaz

> Lo de abajo describe la V1, que está en `herramientas/v1`. La app lleva **Signature V2.1**, aprobada por Aldo el 27-12-2026 y aún sin publicar: los seis rehechos los hace `herramientas/sonidos_v21.py` y los once restantes son los de la V2. `python3 herramientas/sonidos_v21.py CARPETA` crea el ZIP con las comparativas, las medidas y lo que falta por probar en la consola.

Los hace `herramientas/sonidos.py`. Son WAV mono de 16 bits a 48 kHz y están en `herramientas/v1/`. No viajan en la app.

> **Sin verificar en la consola.** Ni en el altavoz de una consola, ni con auriculares, ni por Bluetooth. Lo que sigue son medidas, y no dicen si un sonido gusta o cansa. Tampoco se ha medido el retardo con que suenan.

## Los nuevos

| Archivo | Acción | Duración (ms) | Pico (dBFS) | RMS corto (dBFS) | Nivel (dBA) | Centro (Hz) |
|---|---|---:|---:|---:|---:|---:|
| `ui_mover_1.wav` | mover el foco | 35,0 | −9,9 | −23,3 | −25,0 | 671 |
| `ui_mover_2.wav` | mover el foco | 35,0 | −10,1 | −23,3 | −25,0 | 670 |
| `ui_mover_3.wav` | mover el foco | 35,0 | −9,6 | −23,3 | −25,0 | 675 |
| `ui_rapido.wav` | mover el foco muy deprisa | 22,0 | −11,2 | −25,6 | −29,0 | 488 |
| `ui_seccion.wav` | cambiar de sección | 150,0 | −18,0 | −22,0 | −23,0 | 805 |
| `ui_aceptar.wav` | aceptar | 90,0 | −9,7 | −19,4 | −20,0 | 886 |
| `ui_volver.wav` | volver | 85,0 | −7,9 | −19,5 | −22,0 | 605 |
| `ui_abrir_menu.wav` | abrir un menú | 130,0 | −15,8 | −23,0 | −23,0 | 1088 |
| `ui_cerrar_menu.wav` | cerrar un menú | 100,0 | −13,9 | −21,9 | −23,0 | 810 |
| `ui_activar.wav` | activar un ajuste | 75,0 | −12,8 | −22,9 | −22,0 | 1601 |
| `ui_desactivar.wav` | desactivar un ajuste | 65,0 | −7,7 | −20,8 | −23,0 | 602 |
| `ui_favorito.wav` | marcar un favorito | 180,0 | −10,8 | −20,4 | −20,0 | 1102 |
| `ui_tope.wav` | llegar al final | 55,0 | −8,6 | −20,7 | −24,0 | 542 |
| `ui_error.wav` | algo no se puede hacer | 160,0 | −5,6 | −17,8 | −21,0 | 498 |
| `ui_completado.wav` | tarea terminada | 220,0 | −9,0 | −17,4 | −19,0 | 731 |
| `ui_lanzar.wav` | abrir un juego | 320,0 | −9,4 | −16,1 | −18,0 | 687 |
| `ui_bienvenida.wav` | bienvenida, opcional | 1000,0 | −10,1 | −16,9 | −19,0 | 576 |

- **RMS corto**: el mayor de todas las ventanas de 50 ms. Lo que dura menos se completa con silencio.
- **Nivel**: lo mismo con la curva A, que imita la sensibilidad del oído. Es relativo al máximo digital, no el volumen real en la consola, y se aproxima a lo que se percibe sin serlo.
- **Centro**: centro de gravedad del espectro; más alto, más brillante.

## Los de ahora, que no se han tocado

| Archivo | Acción | Duración (ms) | Pico (dBFS) | RMS corto (dBFS) | Nivel (dBA) | Centro (Hz) |
|---|---|---:|---:|---:|---:|---:|
| `mover.wav` | mover el foco | 60,0 | −9,3 | −21,6 | −23,4 | 654 |
| `aceptar.wav` | aceptar | 160,0 | −8,5 | −17,6 | −18,0 | 778 |

`mover.wav` es una nota de 620 Hz con su octava, que se apaga. `aceptar.wav` son dos toques, 620 y 930 Hz. Los nuevos conservan esa nota, y al mover y al aceptar suenan unos 2 dB más bajos.

## Cómo están hechos

Son síntesis original: sumas de senos y ruido con semilla fija. No hay grabaciones, muestras ni material de terceros, y no se ha partido de la melodía de nadie. Las notas son proporciones sencillas de 620 Hz. `ui_completado`, `ui_lanzar` y `ui_bienvenida` son acordes que se mueven o crecen, no una sucesión de notas.

```
python3 herramientas/sonidos.py              # los escribe y los comprueba
python3 herramientas/sonidos.py --comprobar  # solo comprueba; sale con 1 si algo falla
```

## Qué se comprueba

- Formato, duración (±2 ms), pico de −3 dBFS como mucho y ninguna muestra recortada.
- Principio y final en cero, sin saltos en el primer y el último milisegundo, y sin componente continua.
- Nivel a ±1 dB del buscado, que está en la tabla `SONIDOS` del programa: de menos a más, navegación, secundarios y confirmaciones. El error queda por debajo de aceptar. Las tres variantes de mover, a menos de 0,5 dB entre sí.
- Al menos el 95 % de la energía entre 250 Hz y 5 kHz. En un altavoz pequeño supuesto (un corte de 12 dB por octava bajo 500 Hz) no se pierden más de 6 dB.
- Que la forma cumple lo que promete el nombre: aceptar sube, favorito tiene dos pulsos, el error es grave y doble, etcétera.
- Que cada archivo coincide con lo que genera el programa.
