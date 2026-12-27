# Lo que tarda Bisel en llamar al emulador y en atender un ajuste, en la versión publicada antes y en esta, en el mismo Android.
# Después se instala la nueva encima de la de antes y se comprueba que todo sigue. Las dos llevan las marcas de medir.py.
F=/data/data/$P/shared_prefs/bisel.xml
toca() { # texto
  adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1
  local L; L=$(adb shell cat /sdcard/v.xml | tr '>' '\n' | grep "$P" | grep -iE "text=\"$1\"" | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | head -1)
  [ -n "$L" ] || { anota "No se ve: $1"; return 1; }
  set -- $(echo "$L" | tr -c '0-9\n' ' '); adb shell input tap $((($1+$3)/2)) $((($2+$4)/2)); sleep 1
}
# Ajustes sin pasar por los menús. HISTORIAL: cuántos juegos jugados se inventan.
pon() {
  sleep 1; adb shell cat $F > /tmp/a.xml
  HISTORIAL=${2:-0} python3 - "$1" <<'PY'
import json, os, sys, xml.etree.ElementTree as E
t = E.parse('/tmp/a.xml'); r = t.getroot()
n = next((x for x in r if x.get('name') == 'ajustes'), None)
if n is None: n = E.SubElement(r, 'string', name='ajustes'); n.text = '{}'
# Siempre con el mismo formato y tamaño: si no, los renglones cambian de sitio y se acaba midiendo otra cosa.
a = {**json.loads(n.text), 'tema': 'ESCAPARATE', 'interfaz': 100, **json.loads(sys.argv[1])}
h = {k: v for k, v in a.get('historial', {}).items() if not k.startswith('ps2:Inventado')}
h.update({f'ps2:Inventado número {i}.iso': {'ultima': 1000 + i, 'minutos': i} for i in range(int(os.environ['HISTORIAL']))})
a['historial'] = h; n.text = json.dumps(a, ensure_ascii=False)
t.write('/tmp/a.xml', encoding='utf-8', xml_declaration=True)
PY
  adb push /tmp/a.xml /data/local/tmp/a.xml >/dev/null; adb shell "cat /data/local/tmp/a.xml > $F"; adb shell am force-stop $P; sleep 2; abrir; sleep 5; inicio; sleep 1
}
vale() { adb shell cat $F | python3 -c "
import html,json,re,sys
a=json.loads(html.unescape(re.search(r'name=\"ajustes\">(.*?)</string>', sys.stdin.read(), re.S).group(1)))
print($1)"; }
resumen() { # quién
  python3 - "$1" <<'PY' | tee -a $S/comprobaciones-respuesta.txt
import re, statistics as e, sys
q = sys.argv[1]; m = {}; pul = emp = pre = None
def pon(k, v): m.setdefault(k, []).append(v)
for l in open('/tmp/medida.txt', errors='replace'):
    c = re.match(r'\s*(\d+\.\d+)\s', l)
    if not c: continue
    t = float(c.group(1)) * 1000
    d = l.split('MEDIDA')[-1].split(':', 1)[-1].split() if 'MEDIDA' in l else []
    if d[:1] == ['pulsado']: pul, pre = t, None
    elif d[:1] == ['preparado'] and pul: pre = t; pon('pulsar a preparado', t - pul)
    elif 'START u0' in l and 'org.ppsspp' in l and pre: pon('preparado a llamar al emulador', t - pre); pon('pulsar a llamar al emulador', t - pul)
    elif 'FALSO' in l and 'accion=' in l and pul: pon('pulsar a emulador en marcha', t - pul); pul = None
    elif d[:1] == ['atras']: vue = t
    elif d[:1] == ['vuelta'] and 'vue' in globals() and vue: pon('atrás a Bisel delante', t - vue); vue = None
    elif d and d[0] in ('cambiar', 'gustos', 'recolocar', 'texto'): pon(d[0] + (' en ' + d[2] if len(d) > 2 else '') + ' (ms)', float(d[1]) / 1000)
for k, v in m.items():
    v.sort(); print(f'{q} | {k} | n={len(v)} | p50={e.median(v):.2f} | p95={v[min(len(v) - 1, int(len(v) * .95))]:.2f} | max={v[-1]:.2f} | suma={sum(v):.1f}')
PY
}
recoge() { adb logcat -d -v epoch | grep -E 'MEDIDA|START u0|FALSO' > /tmp/medida.txt; resumen "$1"; }
# Diez veces: abrir desde «Seguir jugando» y volver
abre() { # quién
  adb logcat -c; for _ in $(seq 1 10); do inicio; sleep 1; tecla $A; sleep 3; adb shell 'log -t MEDIDA atras; input -d 0 keyevent 4'; sleep 2; done; recoge "$1"
}
mueve() { # quién: el tamaño de la interfaz cien veces, con la cruceta, sin llegar a los topes
  abre_ajuste 0; toca 'Texto y tamaño'; sleep 1; adb logcat -c; veces 8 $DER; for _ in 1 2; do veces 16 $IZQ; veces 16 $DER; done; veces 16 $IZQ; veces 12 $DER; sleep 2; recoge "$1"; foto "r-$2-cien" 1
}
todo() { # versión
  for x in animator_duration_scale window_animation_scale transition_animation_scale; do adb shell settings put global $x 1; done
  pon '{"asistenteHecho":true,"ritmo":"NORMAL"}'; psp; jugar; sleep 3; tecla 4; sleep 3; abre "$1 NORMAL"; foto "r-$1-vuelta" 1
  pon '{"ritmo":"NINGUNO"}'; abre "$1 NINGUNO"
  adb shell settings put global animator_duration_scale 0; pon '{"ritmo":"NORMAL"}'; abre "$1 NORMAL sin animaciones de Android"; adb shell settings put global animator_duration_scale 1
  mueve "$1, historial corto" "$1-corto"; pon '{}' 1000; mueve "$1, historial de 1000" "$1-1000"; pon '{}' 10000; mueve "$1, historial de 10000" "$1-10000"
}
# PSP es la quinta consola. Tras jugar, encima de las consolas sale «Seguir jugando».
psp() { inicio; [ -z "$1" ] || tecla $ABAJO; veces 4 $DER; tecla $A; sleep 4; }

adb uninstall $P >/dev/null; adb install /tmp/antes/app/build/outputs/apk/pruebas/*.apk >/dev/null || anota 'No se instala la de antes'
sin_asistente; todo antes

# Encima de la de antes, sin borrar nada
pon '{"favoritos":["psp:Vertigo solar.cso","ps2:Nudo.iso"],"ordenJuegos":"JUGADOS","acento":"VERDE","carpetaPartidas":{"org.ppsspp.ppsspp":"/sdcard/PSP/SAVEDATA"},"letra":110}' 1000
antes=$(vale "json.dumps({k: a.get(k) for k in ('favoritos','ordenJuegos','acento','carpetaPartidas','letra','raices','historial')}, sort_keys=True)")
adb shell dumpsys package $P | grep -m1 versionName; adb install -r app/build/outputs/apk/pruebas/*.apk || anota 'No se instala encima'
abrir; sleep 6; tecla $B; inicio; foto r-encima 2
[ -n "$antes" ] && [ "$antes" = "$(vale "json.dumps({k: a.get(k) for k in ('favoritos','ordenJuegos','acento','carpetaPartidas','letra','raices','historial')}, sort_keys=True)")" ] && anota 'Al instalar encima, todo sigue: BIEN' || anota 'Al instalar encima, todo sigue: MAL'
anota "Versión: $(adb shell dumpsys package $P | grep -m1 versionName | tr -s ' ')"
# Desde cero, como la de antes
sin_asistente; todo ahora

# Dos veces A muy seguidas: se abre una vez
pon '{"ritmo":"NINGUNO","favoritos":[]}'; adb logcat -c; adb shell input keyevent $A $A $A; sleep 3; anota "Veces que se abre con tres A: $(adb logcat -d | grep 'START u0' | grep -c 'org.ppsspp') (1 es correcto)"; tecla 4; sleep 4
# Start mantenido sobre un juego, y al volver el mando sigue mandando
psp 1; adb logcat -c; jugar; sleep 3; anota "Con Start mantenido: $(adb logcat -d | grep 'START u0' | grep -c 'org.ppsspp') (1 es correcto)"; tecla 4; sleep 2; tecla $B; foto r-foco 1
# El último ajuste, y la consola se queda sin Bisel nada más irse de él
pon '{"letra":100}' 1000; abre_ajuste 0; toca 'Texto y tamaño'; veces 3 $DER; en=$(vale "a.get('interfaz',100)")
adb shell "input keyevent $DER; am start -a android.settings.SETTINGS >/dev/null; sleep .4; kill -9 \$(pidof $P)"; sleep 1; anota "Tamaño: $en antes y $(vale "a.get('interfaz',100)") tras cambiarlo y matar a Bisel"
tecla 3; abrir; sleep 6
# Un favorito, y se mata a Bisel sin salir de él
psp 1; n=$(vale "len(a.get('favoritos',[]))"); adb shell "input keyevent $X; sleep .3; kill -9 \$(pidof $P)"; sleep 1; anota "Favoritos: $n antes y $(vale "len(a.get('favoritos',[]))") tras pulsar X y matar a Bisel"
abrir; sleep 6; foto r-final 1
# Sin emulador que abrir: tiene que decirlo y dejar seguir
adb uninstall org.ppsspp.ppsspp >/dev/null; psp 1; tecla $A; foto r-sin-emulador 1
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-respuesta-1.txt)"
