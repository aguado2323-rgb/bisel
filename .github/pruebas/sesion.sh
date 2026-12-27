# Arranque en frío, fluidez y sesión larga con bibliotecas inventadas, en la versión publicada antes y en esta, en el mismo Android.
# El Android virtual dibuja con el procesador: los números sirven para comparar una versión con otra, no como los de una consola.
F=/data/data/$P/shared_prefs/bisel.xml
adb shell settings put global window_animation_scale 1; adb shell settings put global transition_animation_scale 1; adb shell settings put global animator_duration_scale 1
llena() { adb shell "cd $R/gba && i=\$(ls | wc -l); while [ \$i -lt $1 ]; do echo \"Inventado \$i Águila (Spain).gba\"; i=\$((i+1)); done | tr '\n' '\0' | xargs -0 touch"; }
cuadros() { # qué
  adb shell dumpsys gfxinfo $P | python3 -c "
import re,sys
t=sys.stdin.read(); g=lambda p: (re.search(p,t) or [0,'?'])[1]
print('$1: fotogramas', g(r'Total frames rendered: (\d+)'), '| tarde', g(r'Janky frames: \d+ \(([\d.]+%)\)'), '| p50', g(r'50th percentile: (\d+)ms'), 'ms | p95', g(r'95th percentile: (\d+)ms'), 'ms')" | tee -a $S/comprobaciones-sesion.txt; }
ocupa() { adb shell dumpsys meminfo $P | awk '/Java Heap:/{j=$3} /Native Heap:/{n=$3} /TOTAL PSS:/{t=$3} END{print "Java " j " KB, nativa " n " KB, total " t " KB"}'; }
consume() { adb shell "cat /proc/\$(pidof $P)/stat" | awk '{print $14+$15}'; }
frio() { # quién: con Bisel como único inicio, Android lo vuelve a abrir solo tras cerrarlo
  for _ in $(seq 1 10); do adb logcat -c; adb shell am force-stop $P; sleep 5; adb logcat -d | grep -m1 -oE "Displayed $P/[^:]*PrincipalActivity[^+]*\+[0-9a-z]+" | sed 's/.*+//'; done > /tmp/frio.txt
  python3 - "$1" <<'PY' | tee -a $S/comprobaciones-sesion.txt
import re, statistics as e, sys
v = []
for l in open('/tmp/frio.txt'):
    m = re.match(r'(?:(\d+)s)?(\d+)ms', l.strip())
    if m: v.append(int(m[1] or 0) * 1000 + int(m[2]))
print(sys.argv[1], '| arranque en frío hasta el primer dibujo | n=%d' % len(v), '| p50=%.0f ms | de %d a %d ms' % (e.median(v), min(v), max(v)) if v else 'sin datos')
PY
}
pasea() { # segundos: cruceta, repetición, cambios de sentido, L1 y R1, y vuelta con B
  "$ADB" shell "f=\$((\$(date +%s)+$1)); while [ \$(date +%s) -lt \$f ]; do input keyevent $DER $DER $DER $DER $DER $DER $IZQ $IZQ; input keyevent $ABAJO $ABAJO $DER $DER $ARRIBA; input keyevent $A; sleep .3; input keyevent $PAG $PAG $PAG $PAG $DER $DER $IZQ $R2; input keyevent $B; sleep .2; input keyevent $R1 $R1 $L1 $L1; done"; inicio; }
mide() { # versión
  for n in 10 1000 10000; do
    llena $n; adb logcat -c; abre_ajuste 0; adb shell am force-stop $P; sleep $((n / 200 + 8)); abrir; sleep 5; inicio
    frio "$1, $n juegos"; sleep 3; inicio; sleep 2
    adb shell dumpsys gfxinfo $P reset >/dev/null; pasea 60; cuadros "$1, $n juegos, 60 s con el mando"
    inicio; tecla $R1 $R1 $R1 $R1 $R1; adb shell dumpsys gfxinfo $P reset >/dev/null
    for q in aguila inventado 'inventado 99' zzzz ia 12 orb; do adb shell input text "'$q'"; sleep .8; adb shell input keyevent $(yes $X | head -14 | tr '\n' ' '); sleep .3; done; cuadros "$1, $n juegos, buscando"; foto "s-$1-$n" 1
    anota "$1, $n juegos: $(ocupa)"
  done
  adb shell "rm -f $R/gba/Inventado*"
}
adb uninstall $P >/dev/null; adb install /tmp/antes/app/build/outputs/apk/pruebas/*.apk >/dev/null || anota 'No se instala la de antes'
sin_asistente; for _ in $(seq 1 20); do adb logcat -d -s Bisel:I | grep -q Ofrecida && break; sleep 2; done; sleep 1; tecla $B; mide antes
adb install -r /tmp/nueva.apk >/dev/null || anota 'No se instala encima'; abrir; sleep 6; tecla $B; mide ahora
# Diez minutos sin parar y cinco quieto
llena 1000; adb shell am force-stop $P; sleep 12; abrir; sleep 4; inicio
for i in $(seq 0 10); do anota "Sesión, minuto $i: $(ocupa)"; [ $i = 10 ] || pasea 55; done
adb shell am send-trim-memory $P RUNNING_CRITICAL >/dev/null 2>&1; a=$(consume); sleep 300; b=$(consume); anota "Cinco minutos quieto: $(ocupa), procesador $(( (b-a) )) centésimas de segundo en 300 s"
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-sesion-1.txt)"
