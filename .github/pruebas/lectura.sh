# Que todo se lea y se pueda tocar: dos idiomas, el texto en sus dos topes y tres formas de pantalla, con las cinco marcas.
# De cada pantalla se guarda la foto y se miden, en píxeles reales, los sitios que se tocan. Los que se quedan cortos salen en toques.txt.
F=/data/data/$P/shared_prefs/bisel.xml; : > $S/toques.txt
pon() {
  sleep 1; adb shell cat $F > /tmp/a.xml
  python3 - "$1" <<'PY'
import json, sys, xml.etree.ElementTree as E
t = E.parse('/tmp/a.xml'); r = t.getroot(); n = next(x for x in r if x.get('name') == 'ajustes')
n.text = json.dumps({**json.loads(n.text), **json.loads(sys.argv[1])}, ensure_ascii=False); t.write('/tmp/a.xml', encoding='utf-8', xml_declaration=True)
PY
  adb push /tmp/a.xml /data/local/tmp/a.xml >/dev/null; adb shell "cat /data/local/tmp/a.xml > $F"; adb shell am force-stop $P; sleep 2; abrir; sleep 4; inicio; sleep 1
}
arbol() { adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1; adb shell cat /sdcard/v.xml > /tmp/v.xml; }
toca() { arbol; local L; L=$(tr '>' '\n' < /tmp/v.xml | grep "$P" | grep -iE "(text|content-desc)=\"$1\"" | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | head -1)
  [ -n "$L" ] || { anota "No se ve: $1"; return 1; }; set -- $(echo "$L" | tr -c '0-9\n' ' '); adb shell input tap $((($1+$3)/2)) $((($2+$4)/2)); sleep 1; }
mide() { # nombre: a 320 puntos por pulgada, 48 dp son 96 píxeles
  arbol; python3 - "$1" <<'PY' >> $S/toques.txt
import re, sys, xml.etree.ElementTree as E
try: r = E.parse('/tmp/v.xml').getroot()
except Exception as x: print(sys.argv[1], 'sin árbol', x); sys.exit()
n = c = mudo = 0; cortos = []
raiz = max((tuple(map(int, re.findall(r'\d+', x.get('bounds')))) for x in r.iter('node')), key=lambda b: b[2] * b[3])
for x in r.iter('node'):
    if x.get('clickable') != 'true' or 'bisel' not in x.get('package', ''): continue
    a, b, d, e = map(int, re.findall(r'\d+', x.get('bounds')))
    # Lo que asoma cortado por un borde no es un botón pequeño.
    if a <= 0 or b <= 0 or d >= raiz[2] or e >= raiz[3]: continue
    # Compose cuelga el nombre de un hijo.
    t = next((y.get('content-desc') or y.get('text') for y in x.iter('node') if y.get('content-desc') or y.get('text')), ''); n += 1
    if not t: mudo += 1
    if min(d - a, e - b) < 88: c += 1; cortos.append(f'{t} {(d-a)/2:.0f}x{(e-b)/2:.0f}')
print(f'{sys.argv[1]}: {n} sitios que se tocan, {c} con menos de 44 dp, {mudo} sin nombre', '; '.join(cortos[:12]))
PY
}
una() { foto "$1" 1.2; mide "$1"; }
vuelta() { # nombre
  inicio; una "$1-1inicio"; tecla $PAG; tecla $DER $DER; tecla $A; sleep 1; una "$1-2consola"; tecla $R2; sleep 1; una "$1-3filtro"; tecla $A; sleep 1.5; una "$1-4ficha"; tecla $Y; sleep 1; una "$1-5opciones"
  tecla $B $B $B; inicio; tecla $R1; una "$1-6pc"; tecla $R1; una "$1-7streaming"; tecla $R1; una "$1-8ps5"; tecla $R1; una "$1-9apps"; abre_ajuste 0; una "$1-aspecto"; tecla $START; una "$1-menu"; tecla $B
}
sin_asistente; adb shell settings put global window_animation_scale 0
base='"ritmo":"NINGUNO","favoritos":["ps2:Un titulo realmente largo.iso","ps2:Nudo.iso"]'
for f in "odin 1920x1080" "thor 1240x1080"; do set -- $f; adb shell wm size $2; sleep 2
  for l in ESPANOL INGLES; do for t in 60 100 150; do
    # Los extremos, en las combinaciones que más aprietan; lo normal, en todas.
    [ $t = 60 ] && [ $l = INGLES ] && continue
    pon "{$base,\"lengua\":\"$l\",\"letra\":$t,\"interfaz\":100,\"botonesCambiados\":$([ $l = INGLES ] && echo true || echo false)}"
    [ $l = INGLES ] && { X1=$A; A=$B; B=$X1; }; vuelta "$1-$l-$t"; [ $l = INGLES ] && { X1=$A; A=$B; B=$X1; }
  done; done; done
adb shell wm size 1920x1080; sleep 2
for m in MARCO RELLENO RESPLANDOR LINEA AUTOMATICA; do pon "{$base,\"lengua\":\"ESPANOL\",\"letra\":100,\"botonesCambiados\":false,\"marca\":\"$m\"}"; tecla $PAG; una "marca-$m-1"; abre_ajuste 0; una "marca-$m-2"; done
pon "{$base,\"interfaz\":140,\"letra\":150}"; vuelta todo-grande; pon "{$base,\"interfaz\":60,\"letra\":60}"; vuelta todo-chico; pon "{$base,\"interfaz\":100,\"letra\":100}"
# Una clave no se lee en ningún sitio: ni en el árbol ni en el registro
adb logcat -c; abre_ajuste 0; tecla $B; toca Biblioteca; toca 'Copiar de una carpeta de red'; escribir '10.0.2.2/juegos'; tecla $START; sleep 1; escribir usuario; tecla $START; sleep 1; escribir ClaveSecretaXYZ; una clave
anota "La clave en el árbol: $(grep -c 'ClaveSecretaXYZ' /tmp/v.xml), marcada como clave: $(grep -c 'password="true"' /tmp/v.xml) (0 y 1 es correcto)"; tecla $START; sleep 3
anota "La clave en el registro: $(adb logcat -d | grep -v 'input text' | grep -c ClaveSecretaXYZ) (0 es correcto)"
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-lectura-1.txt)"; cat $S/toques.txt | awk -F'[:,]' '{print}' | cut -c1-200 | head -8 >> $S/comprobaciones-lectura.txt
