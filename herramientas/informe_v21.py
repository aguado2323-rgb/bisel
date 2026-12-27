"""Los textos que acompañan a la V2.1. Lo llama sonidos_v21.py, que hace los sonidos y las medidas."""
import collections,os
from sonidos_v2 import HZ,db,reloj
import numpy as np

PARTIDA='4aa0d36'
CAMBIOS={
 'bienvenida':'Los mismos tres gestos y en el mismo orden. Se quitan las voces sostenidas, que eran lo que recordaba a un instrumento de viento; el cuerpo lo ponen golpes que se apagan solos. El tercer gesto entra 64 ms más tarde y la luz final, 70.',
 'seccion':'Más larga. La capa con tono baja al 60 % de amplitud y casi no se desliza; sube el aire filtrado. Después de equilibrar, 2 dB menos.',
 'rapido':'El tono ya no cae mientras suena, que es lo que hacía de burbuja. Queda un contacto seco. 2 dB menos.',
 'abrir_menu':'El toque del principio es más ligero, el aire sube y la capa con tono baja a la mitad.',
 'cerrar_menu':'La misma textura de aire que abrir, más grave y un 20 % más corta. El contacto final es blando. Tiene su propia envolvente: no es abrir al revés.',
 'lanzar':'Conserva el contacto cristalino de los primeros 30 ms. Fuera las voces que crecían, que eran la trompeta. En su lugar, cuerpo que se apaga, aire en estéreo y las dos notas de completado, suaves, al final.'}
def reparto(filas,v):
    f=[x for x in filas if x['version']==v]; return collections.Counter(x['hueco_ms'] for x in f if x['decision']=='suena' and x['paso']=='MANTENIDA' and x['hueco_ms']!=300)
def escribe(raiz,s,s2,res,tabla,W,m1,m2,topes,comp):
    from sonidos_v21 import ORDEN,TITULO
    def pon(ruta,t):
        with open(os.path.join(raiz,ruta),'w',encoding='utf-8') as a: a.write(t.strip()+'\n')
    dura=lambda n:reloj(len(W[n])/HZ)
    r2,r1=reparto(tabla,'V2'),reparto(tabla,'V2.1'); lista=lambda c:', '.join(f'{k} ms ({n} veces)' for k,n in sorted(c.items()))
    pon('README.md',f"""# Bisel · Signature V2.1, para escuchar

Candidata para decidir. **No está publicada** y no cambia nada en tu Bisel hasta que apruebes la escucha.

Revisión de partida: `{PARTIDA}` de la rama `claude/project-thread-nq6ye9`, que es la V2.

## Escucha de dos minutos

1. `01_Comparativas/V2_vs_V2.1_Seis_Efectos.wav` ({dura('01_Comparativas/V2_vs_V2.1_Seis_Efectos')}). Cada efecto: dos veces la V2, una pausa de algo más de un segundo y dos veces la V2.1.
2. `01_Comparativas/Coherencia_Signature.wav` ({dura('01_Comparativas/Coherencia_Signature')}). Bienvenida, completado y lanzar, seguidos y dos veces: ¿parecen de la misma familia?
3. `03_Sesiones/Full_Session_Signature_V2.1.wav` ({dura('03_Sesiones/Full_Session_Signature_V2.1')}). La sesión de siempre. Al lado está la de la V2.

Escúchalos al mismo volumen, sin tocarlo entre uno y otro. Si puede ser, con el altavoz de la Thor y de la Portal.

| Efecto | V2 | V2.1 | Qué escuchar |
|---|---|---|---|
"""+'\n'.join(f"| {TITULO[n]} | {reloj(m1[4*i])} | {reloj(m1[4*i+2])} | {q} |" for i,(n,q) in enumerate(zip(ORDEN,('Tres gestos claros y un final que se apaga sin zumbido','Cristal que se desliza, sin voz ni silbido','Ritmo parejo y seco, sin burbuja','Toque leve y aire que sube','El mismo panel, recogiéndose','Un toque inmediato y profundidad, sin trompeta'))))+f"""

## Montajes y ganancias

| Archivo | Dura | Perfil | Ganancia |
|---|---|---|---|
| `01_Comparativas/V2_vs_V2.1_Seis_Efectos.wav` | {dura('01_Comparativas/V2_vs_V2.1_Seis_Efectos')} | ninguno | 0 dB: la diferencia de nivel es real |
| `01_Comparativas/V2_vs_V2.1_Compensada.wav` | {dura('01_Comparativas/V2_vs_V2.1_Compensada')} | ninguno | La V2.1 subida para igualar a la V2: {', '.join(f'{TITULO[n].lower()} {db(comp[n]):+.1f} dB' for n in ORDEN if abs(db(comp[n]))>.05)}; el resto, 0 dB. Solo para comparar timbres |
| `01_Comparativas/Coherencia_Signature.wav` | {dura('01_Comparativas/Coherencia_Signature')} | ninguno | 0 dB |
| `03_Sesiones/Full_Session_Signature_V2.wav` | {dura('03_Sesiones/Full_Session_Signature_V2')} | ninguno | 0 dB |
| `03_Sesiones/Full_Session_Signature_V2.1.wav` | {dura('03_Sesiones/Full_Session_Signature_V2.1')} | ninguno | 0 dB |
| `03_Sesiones/…_Perfil_Natural.wav` | {dura('03_Sesiones/Full_Session_Signature_V2.1')} | Natural | Volumen al 50 %: −6,0 dB |
| `03_Sesiones/…_Perfil_Expressive.wav` | {dura('03_Sesiones/Full_Session_Signature_V2.1')} | Expressive | Volumen al 75 %: −2,5 dB |
| `04_Pruebas/*.wav` | | ninguno | 0 dB |

Los perfiles se diferencian solo en la presencia: el sonido es el mismo archivo. Expressive no gana anchura propia, porque para eso haría falta otro juego de sonidos.

## La sesión

Las dos versiones tienen las mismas pulsaciones, en los mismos instantes y con las mismas variantes de mover. Cambian dos cosas dentro de rápido, a propósito:

- Los pulsos caen en otros momentos, porque la cadencia es nueva. El botón está pulsado el mismo tiempo.
- El primer movimiento después de correr vuelve a su nivel normal. En la V2 seguía atenuado.

| Segundo | Acción |
|---|---|
| 0–5 | Bienvenida y siete movimientos |
| 6–8 | Sección, cuatro movimientos y sección |
| 9–14 | Rápido durante cuatro segundos y tres movimientos |
| 15–17 | Abrir menú, tres movimientos y aceptar |
| 18–21 | Dos movimientos, activar, desactivar, activar, volver y cerrar |
| 22–24 | Cinco movimientos y favorito |
| 25–29 | Rápido, tope y cuatro movimientos |
| 30–33 | Completado, tres movimientos y lanzar |

## Pruebas para escuchar

- `Navigation_Sustained_60s.wav`: un minuto corriendo por listas. De rápido a tope y vuelta al movimiento normal en {', '.join(reloj(t) for t in topes)}.
- `Menu_Open_Close_5x.wav`: abrir y cerrar cinco veces.
- `Error_Control.wav`: error tres veces; después de aceptar, y después de tope. Es el de la V2.
- `rapido_tiempos.csv`: cada paso del foco, si sonó, por qué y a qué distancia del anterior.

## Carpetas

- `02_Recursos`: los seis nuevos; en `conservados`, los once que no cambian. `manifiesto.csv` dice qué archivo suena con cada evento y lleva la huella de cada uno.
- `05_QA`: cambios, medidas, pruebas hechas, lo que falta y cómo volver atrás.
""")
    f=lambda n:(res[n][1],res[n][0])
    pon('05_QA/CHANGELOG.md',f"""# De Signature V2 a V2.1

| Efecto | Qué cambia | Duración útil (ms) | Pico (dBFS) | Nivel |
|---|---|---:|---:|---:|
"""+'\n'.join(f"| {TITULO[n]} | {CAMBIOS[n]} | {a['util_ms']:.0f} → {b['util_ms']:.0f} | {a['pico_dBFS']:.1f} → {b['pico_dBFS']:.1f} | {round(b['nivel_dBA']-a['nivel_dBA'],1)+0.:+.1f} dB |" for n in ORDEN for a,b in [f(n)])+f"""

El nivel es la media de los 125 ms más fuertes con la curva A. En lanzar el nivel es el mismo y el pico sube, porque la energía ya no está en una nota larga sino en el contacto.

**Sin cambios, muestra a muestra:** los tres mover, aceptar, volver, activar, desactivar, favorito, tope, error y completado.

## Cadencia de rápido

- **Causa de los huecos.** El foco avanza cada 110 ms al principio, después cada 70 y después cada 45. El limitador de la V2 pedía entre 95 y 140 ms según lo que hubiera bajado el volumen. Cuando pedía 115, el paso de 110 no llegaba y se esperaba al siguiente: 220. Cuando pedía 140, el tercer paso de 45 (135) tampoco llegaba: 180. No era la velocidad del foco ni el montaje.
- **V2:** {lista(r2)}.
- **V2.1:** {lista(r1)}. Sale de pedir siempre 95 ms. En cuatro segundos suenan {sum(r1.values())-sum(r2.values())} pulsos más que en la V2.
- La caída sigue siendo gradual, de 4,5 dB, desde un inicio 2 dB más bajo. Se aplica una sola vez.
- La pulsación que sigue a soltar el botón vuelve al nivel normal. Tope suena una vez por intento.
- La velocidad del foco y la vibración no dependen de esto.

## Signature en Bisel

| Situación | Qué pasa |
|---|---|
| Instalación nueva | Signature V2.1 desde el primer arranque |
| Actualización sin sonidos importados | Signature V2.1. Bisel nunca tuvo un ajuste de identidad, así que no hay elección que se pueda perder ni valor dudoso que migrar |
| Sonidos de Cocoon o importados | Siguen mandando, acción por acción. En lo que no traen suena Signature |
| Volumen a cero | Nada suena, tampoco la bienvenida de Bisel. Bajar a cero corta lo que esté sonando |
| Bienvenida en «Sin sonido» o «No» | Se respeta |
| Vídeo de bienvenida propio | Conserva su sonido; la firma no se le suma |
| Quitar los sonidos del tema | Vuelve Signature. **Ya no los borra:** quedan guardados y se pueden volver a poner |
| No se puede leer un archivo | Suena el de antes para esa acción y se apunta en el registro de Android |

El vídeo de bienvenida de Bisel pasa a ir en silencio. La firma empieza a los 1,9 s, cuando se forma la B, y suena una vez.

## Cambios en el código

Tres cambios separados, cada uno reversible:

1. **Recursos:** `res/raw/ui_*.wav`, `herramientas/sonidos_v21.py`, `herramientas/v1/` (la V1, que estaba en `res/raw`), `Mezclador.kt` (el nivel ya va dentro de cada archivo).
2. **Cadencia:** `Mezclador.kt` y sus pruebas.
3. **Signature de serie:** `Identidad.kt`, `Altavoz.kt`, `SonidosDelTema.kt`, `Actividades.kt`, `Estado.kt`, `Paginas.kt`, `Video.kt`, `en.txt` y sus pruebas.

## Volver atrás

En la rama, `git revert` del cambio que sobre: el 3 devuelve los sonidos actuales de Bisel; el 2, la cadencia de la V2. Para volver solo a los archivos de la V2, se copian los de `02_Individual_V2/App_16bit` de su ZIP a `app/src/main/res/raw`. La V2 se rehace con `herramientas/sonidos_v2.py` y la V1, con `herramientas/sonidos.py`.
""")
    pon('05_QA/AUDIO_QA.md',"""# Control de la V2.1

**Nadie ha escuchado estos sonidos todavía.** Se han hecho mirando medidas y espectrogramas. Si la trompeta ha desaparecido al oído, si la firma se reconoce y si rápido cansa lo decide la escucha.

## 1. Medido sobre los archivos

| Efecto | Versión | Útil (ms) | Pico (dBFS) | Energía (dB) | Resonancia (dB) | En mono (dB) | Altavoz pequeño (dB) | Canales |
|---|---|---:|---:|---:|---:|---:|---:|---:|
"""+'\n'.join(f"| {TITULO[n]} | {v} | {x['util_ms']:.0f} | {x['pico_dBFS']:.1f} | {x['energia_dB']:.1f} | {x['resonancia_dB']:.0f} | {x['perdida_en_mono_dB']:.1f} | {x['altavoz_pequeno_dB']:.1f} | {x['canales']} |" for n in ORDEN for v,x in (('V2',res[n][1]),('V2.1',res[n][0])))+f"""

- **Útil:** desde que supera −40 dB respecto a su pico hasta que deja de hacerlo. Por eso sección, de 160 ms de archivo, da {res['seccion'][0]['util_ms']:.0f}, y rápido, de 20, da {res['rapido'][0]['util_ms']:.0f}.
- **Resonancia:** cuánto sobresale la nota más fuerte entre 600 y 3000 Hz. En bienvenida no baja, porque sus notas de cristal son la firma; lo que se ha quitado son las que crecían y se sostenían.
- **Altavoz pequeño:** lo que se pierde en uno supuesto, con corte bajo 500 Hz. No es el de la Thor ni el de la Portal.
- **Integridad:** once archivos iguales a los de la V2 por la huella SHA-256 de sus muestras.
- **Saturación:** ningún montaje pasa de {max(db(np.abs(x).max()) for x in W.values()):.1f} dBFS.

`measurements.csv` tiene el resto de columnas y los 17 sonidos.

## 2. Simulado

- Las sesiones, `Navigation_Sustained_60s`, `Menu_Open_Close_5x` y las ráfagas de la comparativa. Un programa repite las reglas de Bisel; **no son grabaciones de la consola**.
- `rapido_tiempos.csv`. Sus decisiones coinciden paso a paso con las del código de la app. «Despacho» es cuándo se decide, no cuándo se oye: la latencia no está medida.
- Los perfiles Natural y Expressive, como el volumen que pone cada uno. En Bisel todavía no se pueden elegir.

## 3. Pruebas automáticas

En la rama, con Java 17: 195 de `nucleo`, 11 de `samba` y 120 de `app`, todas bien. En la primera pasada falló `nombresLargos` porque la máquina no tenía puesto el idioma; repetida con él, pasa. El paquete de la app se compila y lleva los 17 sonidos.

| Qué | Cómo |
|---|---|
| Instalación limpia | Sin nada importado, todas las acciones resuelven a Signature |
| Actualización | Con sonidos importados siguen puestos; el silencio y la bienvenida apagada se conservan |
| Dos arranques seguidos | El resultado es el mismo y no se escribe nada nuevo |
| Restaurar los de Bisel | Vuelve Signature, no se borra nada y se puede deshacer |
| Sustitución por acción | Con solo «back» importado, cambian volver y cerrar menú, y nada más |
| Archivo que falta o aún carga | Pasa al respaldo; mientras carga, calla |
| Perfiles | Cambian el volumen una vez, nunca el sonido, y no encienden lo apagado |
| Cadencia | De 110 a 140 ms durante un minuto; con retrasos del reloj de hasta 8 ms, sin huecos |
| Prioridad | Aceptar, volver y tope suenan enteros en plena carrera |

Comprueban las reglas, no la app entera funcionando en Android.

## 4. Pendiente en la consola

Necesita la V2.1 instalada, así que irá después de aprobar la escucha.

| Prueba | Thor | Portal |
|---|---|---|
| Cruceta y joystick: un solo sonido por acción | pendiente | pendiente |
| Dos pantallas y foco entre paneles, sin sonidos dobles | pendiente | no aplica |
| Encender: la firma cae con la B y no se repite al volver de un juego o de la suspensión | pendiente | pendiente |
| Abrir un juego que tarda poco y otro que tarda mucho: el toque se entiende aunque se corte | pendiente | pendiente |
| Biblioteca grande, desplazamiento sostenido y táctil | pendiente | pendiente |
| Altavoz, auriculares y Bluetooth | pendiente | pendiente |
| Bisel en silencio, 25, 50 y 75 %; al 10 %, con el volumen de la consola | pendiente | pendiente |
| Vibración sí y no, movimiento reducido, Cocoon e importados | pendiente | pendiente |
| Diez minutos navegando, cambiar de paquete y bajar a cero | pendiente | pendiente |

**Medir la cadencia real.** Con la consola conectada: `adb shell setprop log.tag.BiselSonido DEBUG`, reiniciar Bisel, `adb logcat -s BiselSonido` y mantener abajo diez segundos en una lista larga. Cada línea da la hora del cambio de foco, la del despacho, la decisión, el motivo y de dónde sale el sonido. La hora de la pulsación no sale ahí: se ve con `adb shell getevent -lt`.
""")
