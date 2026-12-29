# La comprobación de consumo que hace Bisel, desde su renglón en Ajustes, Sistema: con todo quieto, con algo que se mueve y si se toca algo a mitad.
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
ve() { adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1; adb shell cat /sdcard/v.xml | tr '>' '\n' | grep "$P"; }
# Ajustes, Sistema (el decimocuarto) y el séptimo renglón. En la pregunta empieza elegido «Cancelar».
empieza() { abre_ajuste 12; sleep 1; veces 7 $ABAJO; foto "r-$1-renglon" 1; tecla $A; foto "r-$1-pregunta" 1; tecla $DER; tecla $A; foto "r-$1-midiendo" 1; }
dice() { ve | grep -q "$2" && anota "$1: BIEN" || anota "$1: MAL ($(ve | grep -oE 'text="[^"]{12,}"' | head -5 | tr '\n' ' '))"; }
renglones() { ve | grep -oE 'text="[^"]*Bisel gasta[^"]*"' | sed 's/&#10;/ | /g'; }
python3 - <<'PY'
t=open('nucleo/src/main/kotlin/com/bisel/nucleo/Reposo.kt').read(); t=t[t.index('val guion = """')+15:]; open('/tmp/reposo.sh','w').write(t[:t.index('"""')].replace("${'$'}","$").replace("$TROZOS","8"))
PY
adb push /tmp/reposo.sh /data/local/tmp/reposo.sh >/dev/null
adb shell "time (for k in 0 1 2 3 4 5 6 7; do sh /data/local/tmp/reposo.sh \$k; done)" > $S/procesos.txt 2>&1
anota "Procesos leídos: $(grep -cE '^p [0-9]+ [0-9]+ [0-9]+ [0-9]+ .' $S/procesos.txt) de $(adb shell 'ls -d /proc/[0-9]*' | wc -l), el trozo mayor $(for k in 0 1 2 3 4 5 6 7; do adb shell sh /data/local/tmp/reposo.sh $k | wc -c; done | sort -n | tail -1) letras; $(grep real $S/procesos.txt)"
anota "Nombres: $(adb shell sh /data/local/tmp/reposo.sh nombres $(adb shell pidof surfaceflinger),$(adb shell pidof system_server) | tr '\n' ' ')"
adb shell sh /data/local/tmp/reposo.sh android > $S/android.txt; anota "Cuenta de Android: $(grep -cE '^ *\+?[0-9.]+% [0-9]+/' $S/android.txt) renglones"
sin_asistente; sleep 10
pon '{"fondo":"LISO"}'; sleep 5; empieza quieto; sleep 58; foto r-quieto 1; dice 'Quieto, una pantalla' 'casi parado'; anota "$(renglones)"
empieza tocado; sleep 15; tecla $DER; sleep 45; foto r-tocado 1; dice 'Al tocar algo, lo dice' 'La medida no vale'
pon '{"fondo":"ANIMADO","fondoAnimado":"ONDAS"}'; sleep 5; empieza animado; sleep 60; foto r-animado 1; dice 'Con fondo animado' 'se mueve en Bisel'; anota "$(renglones)"
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4
pon '{"fondo":"LISO"}'; sleep 5; empieza dos; sleep 58; foto r-dos 1; anota 'Con dos pantallas, el resultado se mira en r-dos.png'
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-reposo-1.txt)"
