# Los catorce temas en sus dos fondos: la versión de antes, esta, y esta con las letras en magenta para saber dónde están.
F=/data/data/$P/shared_prefs/bisel.xml
pip install -q --break-system-packages opencv-python-headless >/dev/null 2>&1
tema() { # nombre, o nada para quitarlo
  adb shell cat $F > /tmp/a.xml
  python3 - "$1" <<'PY'
import json, re, sys, xml.etree.ElementTree as E
k = open('app/src/main/kotlin/com/bisel/launcher/Ajustes.kt').read()
m = re.search(r'^    ' + sys.argv[1] + r'\("[^"]+", "[^"]+", (0x\w+)(.*)velo = (\d+)\)', k, re.M)
de = lambda c, si: (re.search(c + r'\.(\w+)', m[2]) or [0, si])[1]
a = dict(asistenteHecho=True, ritmo='NINGUNO', fondo='LAMINA', lamina=sys.argv[1], oscuro='oscuro = false' not in m[2], tono=de('Tono', 'PURO'), acento='PROPIO', acentoPropio=int(m[1], 16), seleccion='ACENTO',
         esquinas=de('Esquinas', 'SUAVES'), tipografia=de('Tipografia', 'ARCHIVO'), marca=de('Marca', 'AUTOMATICA'), fondoVelo=int(m[3]), fondoDesenfoque=0)
t = E.parse('/tmp/a.xml'); r = t.getroot(); n = next((x for x in r if x.get('name') == 'ajustes'), None)
if n is None: n = E.SubElement(r, 'string', name='ajustes'); n.text = '{}'
n.text = json.dumps({**json.loads(n.text), **a}); t.write('/tmp/a.xml', encoding='utf-8', xml_declaration=True)
PY
  adb push /tmp/a.xml /data/local/tmp/a.xml >/dev/null; adb shell "cat /data/local/tmp/a.xml > $F"; adb shell am force-stop $P; sleep 1; abrir; sleep 3; inicio
}
TEMAS=$(grep -oE '^    [A-Z]+\("[^"]+", "[^"]+", 0x' app/src/main/kotlin/com/bisel/launcher/Ajustes.kt | grep -oE '^ +[A-Z]+')
# El Android virtual no aguanta los catorce seguidos por tres: van repartidos en cinco trabajos.
TEMAS=$(echo $TEMAS | tr ' ' '\n' | awk -v m=${PARTE#laminas} 'm == "" || NR % 5 == m % 5')
captura() { adb exec-out screencap -p > "$1"; }
pase() { # carpeta
  mkdir -p /tmp/l/$1; sin_asistente
  for m in g p; do
    if [ $m = p ]; then adb shell wm size 1240x1080; adb shell wm density 320; sleep 3; else adb shell wm size 1920x1080; fi
    for t in $TEMAS; do tema $t; sleep 2; captura /tmp/l/$1/$t-$m-1inicio.png; tecla $DER $DER; tecla $A; sleep 2; captura /tmp/l/$1/$t-$m-2consola.png; tecla $A; sleep 2; captura /tmp/l/$1/$t-$m-2ficha.png; abre_ajuste 0; sleep 1.2; captura /tmp/l/$1/$t-$m-3ajustes.png; done
  done; adb shell wm size 1920x1080
}
adb shell cmd appops set com.android.systemui TOAST_WINDOW deny >/dev/null 2>&1
# Sin red: lo que se descarga a medias cambia la imagen de una pasada a otra y no deja comparar
adb shell svc wifi disable; adb shell svc data disable; sleep 5
pase ahora
adb uninstall $P >/dev/null; adb install /tmp/magenta.apk >/dev/null; pase magenta
adb uninstall $P >/dev/null; adb install /tmp/antes/app/build/outputs/apk/pruebas/*.apk >/dev/null; pase antes
for v in antes ahora; do python3 .github/pruebas/contraste.py /tmp/l/$v /tmp/l/magenta | tee "$S/contraste-$v-$PARTE.txt" | tail -1 | tee -a $S/comprobaciones-$PARTE.txt; done
# Para mirarlas: antes a la izquierda, ahora en el centro y la máscara de las letras a la derecha
python3 - "$S" <<'PY'
import cv2, glob, os, sys, numpy as np
for f in glob.glob('/tmp/l/ahora/*.png'):
    t = [cv2.imread(f.replace('ahora', c)) for c in ('antes', 'ahora', 'magenta')]
    a = next(x for x in t if x is not None); t = [np.zeros_like(a) if x is None or x.shape != a.shape else x for x in t]
    cv2.imwrite(f'{sys.argv[1]}/l-{os.path.basename(f)[:-4]}.jpg', np.hstack([cv2.resize(x, None, fx=.5, fy=.5, interpolation=cv2.INTER_AREA) for x in t]), [1, 82])
PY
fallos 1
