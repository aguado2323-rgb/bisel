# Los casos extremos de DESIGN.md: arte casi blanco y casi negro detrás del título, errores con el acento verde y poca batería.
F=/data/data/$P/shared_prefs/bisel.xml
# Cambia ajustes sin pasar por los menús. Se le da un JSON con los que cambian. Primero se escriben y después se cierra:
# Bisel es la pantalla de inicio, así que Android lo vuelve a abrir en cuanto se cierra.
pon() {
  sleep 1; adb shell cat $F > /tmp/a.xml
  python3 - "$1" <<'PY'
import json, sys, xml.etree.ElementTree as E
t = E.parse('/tmp/a.xml'); r = t.getroot()
n = next((x for x in r if x.get('name') == 'ajustes'), None)
if n is None: n = E.SubElement(r, 'string', name='ajustes'); n.text = '{}'
n.text = json.dumps({**json.loads(n.text), **json.loads(sys.argv[1])}, ensure_ascii=False)
t.write('/tmp/a.xml', encoding='utf-8', xml_declaration=True)
PY
  adb push /tmp/a.xml /data/local/tmp/a.xml >/dev/null; adb shell "cat /data/local/tmp/a.xml > $F"; adb shell am force-stop $P; sleep 2; abrir; sleep 4; inicio; sleep 1
}
# Tres juegos de una consola sin emulador, con un motivo en el centro del arte, donde estaría una cara.
adb shell "rm -rf $R/*; mkdir -p $R/psvita $M/psvita/fanart; cd $R/psvita && touch 'Arena blanca.vpk' 'Noche cerrada.vpk' 'Un nombre bastante largo para que ocupe dos lineas.vpk'"
python3 - <<'PY'
import cv2, numpy as np
def arte(archivo, fondo, trazo):
    i = np.full((620, 1920, 3), fondo, np.uint8)
    for x in range(60, 1920, 150): cv2.line(i, (x, 0), (x - 200, 620), trazo, 5, cv2.LINE_AA)
    cv2.circle(i, (960, 270), 170, trazo, 12, cv2.LINE_AA)
    for x in (900, 1020): cv2.circle(i, (x, 230), 16, trazo, -1, cv2.LINE_AA)
    cv2.ellipse(i, (960, 310), (70, 40), 0, 10, 170, trazo, 10, cv2.LINE_AA)
    cv2.imwrite(archivo, i)
arte('/tmp/blanco.png', (250, 252, 253), (214, 222, 230)); arte('/tmp/negro.png', (6, 5, 5), (44, 36, 34))
PY
adb push /tmp/blanco.png "$M/psvita/fanart/Arena blanca.png" >/dev/null; adb push /tmp/negro.png "$M/psvita/fanart/Noche cerrada.png" >/dev/null
adb push /tmp/blanco.png "$M/psvita/fanart/Un nombre bastante largo para que ocupe dos lineas.png" >/dev/null
sin_asistente; pon '{"asistenteHecho":true}'; tecla $A; foto y00-carpeta 3; inicio

adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4
ver() { local s=${3:-$DER}; pon "$2"; tecla $A; sleep 1; foto y-$1-1blanco 3; tecla $s; foto y-$1-2negro 3; tecla $s; foto y-$1-3largo 3; }
ver tema-oscuro '{"tema":"ESCAPARATE","oscuro":true,"acento":"VERDE","logoSitio":"TEMA"}'
ver tema-claro '{"oscuro":false}'
ver centro-oscuro '{"oscuro":true,"logoSitio":"CENTRO"}'
ver centro-claro '{"oscuro":false}'
ver izquierda-oscuro '{"oscuro":true,"logoSitio":"IZQUIERDA"}'
ver cartel-oscuro '{"logoSitio":"TEMA","tema":"CARTEL"}' $ABAJO
adb shell settings put global overlay_display_devices none; sleep 3

# Con el acento en verde, lo que va mal tiene que verse rojo.
adb emu power ac off >/dev/null; adb emu power status discharging >/dev/null; adb emu power capacity 9 >/dev/null
for m in oscuro:true claro:false; do
  pon "{\"tema\":\"ESCAPARATE\",\"oscuro\":${m#*:}}"; tecla $A; sleep 7; foto y-bateria-${m%:*} 1; jugar; foto y-error-${m%:*} .6
  sleep 5; abre_ajuste 0; veces 25 $ABAJO; tecla $ARRIBA; foto y-borrar-${m%:*} 1.5
done
adb emu power capacity 100 >/dev/null; adb emu power ac on >/dev/null
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-diseno-1.txt)"
