# Lo que gasta Bisel con las dos pantallas encendidas y sin que nadie toque nada: en cada formato, en el inicio y dentro de una consola.
F=/data/data/$P/shared_prefs/bisel.xml
for x in animator_duration_scale window_animation_scale transition_animation_scale; do adb shell settings put global $x 1; done
adb shell svc wifi disable; adb shell svc data disable
pon() {
  adb shell am force-stop $P; sleep 1; adb shell cat $F > /tmp/a.xml
  python3 - "$1" <<'PY'
import json, sys, xml.etree.ElementTree as E
t = E.parse('/tmp/a.xml'); r = t.getroot(); n = next(x for x in r if x.get('name') == 'ajustes')
n.text = json.dumps({**json.loads(n.text), **json.loads(sys.argv[1])}, ensure_ascii=False); t.write('/tmp/a.xml', encoding='utf-8', xml_declaration=True)
PY
  adb push /tmp/a.xml /data/local/tmp/a.xml >/dev/null; adb shell am force-stop $P; adb shell "cat /data/local/tmp/a.xml > $F"; abrir; sleep 8; inicio; sleep 1
}
gastado() { adb shell "cat /proc/\$(pidof $P)/stat" | awk '{print $14+$15}'; }
compuestos() { adb shell service call SurfaceFlinger 1013 | grep -oE '\([0-9a-f]+|: [0-9a-f]+' | head -1 | grep -oE '[0-9a-f]+$'; }
rato() { # qué
  adb shell dumpsys gfxinfo $P reset >/dev/null; local a b c d; a=$(gastado); c=$(compuestos); sleep 20; b=$(gastado); d=$(compuestos)
  anota "$1: $((b-a)) centésimas de procesador, $(adb shell dumpsys gfxinfo $P | grep -oE 'Total frames rendered: [0-9]+' | grep -oE '[0-9]+$' | awk '{s+=$1} END{print s" fotogramas en "NR" ventanas"}'), $((16#${d:-0}-16#${c:-0})) compuestos en 20 s"; }
sin_asistente; sleep 10
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 5
for t in ESCAPARATE CARTEL VITRINA PANORAMICO TIPOGRAFICO; do
  pon "{\"fondo\":\"LISO\",\"tema\":\"$t\"}"; sleep 12; foto "d-$t-inicio" 1; rato "$t, inicio"
  tecla $DER $DER; tecla $A; sleep 12; foto "d-$t-juegos" 1; rato "$t, dentro de una consola"
done
# El menú de una pantalla arriba y, abajo, el arte y los datos.
una() { pon "{\"fondo\":\"LISO\",\"menuEntero\":true,\"individual\":{\"tema\":\"$1\",\"portadaUna\":\"$2\"}}"; tecla $ABAJO; sleep 12; foto "d-entero-$3" 1; rato "Menú entero, $3"; }
una ESCAPARATE '' escaparate; una VITRINA Carrusel carrusel; una VITRINA Inmersivo inmersivo; una ESCAPARATE Estantería estanteria; una VITRINA Índice indice; una ESCAPARATE Signature signature
pon '{"menuEntero":false}'
for f in VELADO LAMINA; do pon "{\"fondo\":\"$f\",\"tema\":\"ESCAPARATE\"}"; sleep 12; rato "Fondo $f, inicio"; done
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-doble-1.txt)"
