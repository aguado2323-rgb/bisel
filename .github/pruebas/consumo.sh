# Lo que gasta Bisel sin que nadie toque nada, en la versión de antes y en esta: con el fondo animado, con un nombre que no cabe en su lista,
# con una consola en 3D y con todo liso. Y el guion de los sensores, que durante un juego se repite cada segundo.
# El Android virtual dibuja con el procesador: sirve para comparar una versión con otra, no como lo que hará una consola.
pip install -q --break-system-packages trimesh numpy >/dev/null 2>&1
F=/data/data/$P/shared_prefs/bisel.xml
for x in animator_duration_scale window_animation_scale transition_animation_scale; do adb shell settings put global $x 1; done
adb shell svc wifi disable; adb shell svc data disable
python3 - <<'PY'
import trimesh, numpy as np
from trimesh.visual.material import PBRMaterial
e=trimesh.Scene(); m=trimesh.creation.box((3,.5,2)); m.visual=trimesh.visual.TextureVisuals(material=PBRMaterial(baseColorFactor=[200,90,60,255],metallicFactor=.1,roughnessFactor=.35)); e.add_geometry(m)
open('/tmp/m.glb','wb').write(e.export(file_type='glb'))
PY
pon() {
  adb shell am force-stop $P; sleep 1; adb shell cat $F > /tmp/a.xml
  python3 - "$1" <<'PY'
import json, sys, xml.etree.ElementTree as E
t = E.parse('/tmp/a.xml'); r = t.getroot(); n = next(x for x in r if x.get('name') == 'ajustes')
n.text = json.dumps({**json.loads(n.text), **json.loads(sys.argv[1])}, ensure_ascii=False); t.write('/tmp/a.xml', encoding='utf-8', xml_declaration=True)
PY
  adb push /tmp/a.xml /data/local/tmp/a.xml >/dev/null; adb shell am force-stop $P; adb shell "cat /data/local/tmp/a.xml > $F"; abrir; sleep 6; inicio; sleep 1
}
gastado() { adb shell "cat /proc/\$(pidof $P)/stat" | awk '{print $14+$15}'; }
rato() { # versión, qué
  foto "c-$1-$2" 1; adb shell dumpsys gfxinfo $P reset >/dev/null; local a b; a=$(gastado); sleep 25; b=$(gastado)
  anota "$1, $2: $((b-a)) centésimas de procesador y $(adb shell dumpsys gfxinfo $P | grep -oE 'Total frames rendered: [0-9]+' | grep -oE '[0-9]+$' | awk '{s+=$1} END{print s}') fotogramas en 25 s"; }
mide() { # versión
  adb shell rm -rf /sdcard/Bisel/media/consolas; sin_asistente; sleep 15
  pon '{"fondo":"LISO"}'; sleep 12; rato "$1" liso
  for a in ONDAS AURORA NIEBLA; do pon "{\"fondo\":\"ANIMADO\",\"fondoAnimado\":\"$a\"}"; sleep 8; rato "$1" "$a"; done
  # Sobre un juego: el arte difuminado sale de él, no de su consola.
  pon '{"fondo":"VELADO","tema":"CARTEL"}'; tecla $DER $DER; tecla $ABAJO $ABAJO; tecla $A; sleep 2; tecla $ABAJO $ABAJO; sleep 6; rato "$1" velado
  adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4; pon '{"fondo":"VELADO","tema":"ESCAPARATE"}'; tecla $DER $DER; tecla $A; sleep 2; tecla $DER; sleep 6; foto "c-$1-doble-velado" 1
  pon '{"fondo":"ANIMADO","fondoAnimado":"AURORA"}'; tecla $DER $DER; tecla $A; sleep 6; foto "c-$1-doble-aurora" 1
  adb shell settings put global overlay_display_devices none; sleep 4
  pon '{"fondo":"LISO","tema":"CARTEL"}'; tecla $DER $DER; tecla $ABAJO $ABAJO; tecla $A; sleep 2; veces 12 $ABAJO; sleep 45; rato "$1" nombre-largo
  adb shell mkdir -p /sdcard/Bisel/media/consolas/ps2/3d; adb push /tmp/m.glb /sdcard/Bisel/media/consolas/ps2/3d/modelo.glb >/dev/null
  pon '{"fondo":"LISO","tema":"ESCAPARATE"}'; tecla $DER $DER; sleep 12; rato "$1" consola-3d
}
python3 -c "
t=open('/tmp/antes/nucleo/src/main/kotlin/com/bisel/nucleo/Telemetria.kt').read()
open('/tmp/medir0.sh','w').write(t[t.index('val guion = \"\"\"')+15:t.index('\"\"\".trimIndent()')].replace(\"\${'\$'}\",'\$'))"
adb push /tmp/medir0.sh /data/local/tmp/medir-antes.sh >/dev/null; adb push /tmp/medir.sh /data/local/tmp/medir-ahora.sh >/dev/null
adb uninstall $P >/dev/null; adb install /tmp/antes/app/build/outputs/apk/pruebas/*.apk >/dev/null || anota 'No se instala la de antes'
mide antes
for v in antes ahora; do
  adb shell "sh /data/local/tmp/medir-$v.sh $P" > $S/sensores-$v.txt 2>&1
  anota "Sensores, $v: $(adb shell "time (for i in 1 2 3 4 5 6 7 8 9 10; do sh /data/local/tmp/medir-$v.sh $P >/dev/null; done)" 2>&1 | tr -s ' \n\t' ' ') para diez; $(grep -v '^[0-9]*$' $S/sensores-$v.txt | cut -d' ' -f1 | sort | uniq -c | tr -s ' \n' ' '), $(grep -c '^[0-9]*$' $S/sensores-$v.txt) tiempos"
done
adb install -r /tmp/nueva.apk >/dev/null || anota 'No se instala encima'; mide ahora
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-consumo-1.txt)"
