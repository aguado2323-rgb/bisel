# Compara la versión publicada (/tmp/base.apk) y la nueva (/tmp/nuevo.apk) con $JUEGOS juegos, alternándolas.
# Arranque: TotalTime de "am start -W" (primer fotograma). Utilizable: desde la orden de abrir hasta que el juego
# recibe la suya (FALSO), pulsando A sin parar sobre el último jugado; incluye lo que tarda en abrirse el juego.
D=/data/data/$P; J=$D/files/biblioteca/juegos.json
adb shell settings put global window_animation_scale 1; adb shell settings put global transition_animation_scale 1; adb shell settings put global animator_duration_scale 1
adb shell "cd $R; for c in gba nds psp ps2 psx; do i=0; while [ \$i -lt $((JUEGOS/5)) ]; do i=\$((i+1)); echo \"\$c/Juego \$i.\$c\"; done; done | sed 's/\.nds\$/.nds/;s/\.ps2\$/.iso/;s/\.psx\$/.chd/;s/\.psp\$/.iso/' | tr '\n' '\0' | xargs -0 -n 200 touch"
anota "Android virtual x86_64 (KVM en GitHub), API $(adb shell getprop ro.build.version.sdk), $(adb shell nproc) núcleos, archivos en la biblioteca: $(adb shell "find $R -type f | wc -l")"
adb logcat -G 16M
# Con otro inicio, cerrar Bisel lo cierra de verdad.
adb shell pm enable com.google.android.apps.nexuslauncher >/dev/null; adb shell cmd package set-home-activity com.google.android.apps.nexuslauncher/.NexusLauncherActivity
sin_asistente; sleep $((JUEGOS/500+6))
inicio; tecla $R1 $R1 $R1 $R1 $R1; sleep 1; escribir 'orbita'; tecla 66; tecla $A; sleep 2; tecla $A; sleep 5; tecla 4; sleep 5; inicio; foto z-$JUEGOS-inicio 2
adb shell am force-stop $P
PRG='am force-stop '$P'; input keyevent 3; sleep 3; echo vivo=$(pidof '$P'); logcat -c; date +T0=%s%3N; am start -W --display 0 -n '$P'/com.bisel.launcher.PrincipalActivity | grep TotalTime; i=0; while [ $i -lt 60 ]; do i=$((i+1)); input keyevent 96; logcat -d -v epoch -s FALSO:I | grep -m1 accion && break; done; am force-stop org.ppsspp.ppsspp'
arranque() { local o; o=$(adb shell "$PRG" | tr -d '\r'); echo "$o" | python3 -c "
import re,sys; t=sys.stdin.read(); a=re.search(r'TotalTime: (\d+)',t); z=re.search(r'T0=(\d+)',t); f=re.search(r'^\s*(\d+\.\d+).*accion',t,re.M)
print('$1 arranque', a and a[1], 'utilizable', f and z and round(float(f[1])*1000-int(z[1])))" | tee -a $S/medidas-$JUEGOS.txt; }
indice() { # primer recorrido sin índice, hasta que el índice nuevo está escrito
  adb shell "am force-stop $P; sleep 1; rm -f $J; a=\$(date +%s%3N); am start --display 0 -n $P/com.bisel.launcher.PrincipalActivity >/dev/null; while [ ! -s $J ]; do sleep 0.05; done; echo $1 sinindice \$((\$(date +%s%3N)-a))" | tee -a $S/medidas-$JUEGOS.txt; }
recorrido() { # 60 s con mando: consolas, lista entera de una, fichas con L1/R1
  adb shell am force-stop $P; abrir; sleep 5; inicio; sleep 1; adb shell dumpsys gfxinfo $P reset >/dev/null
  local fin=$((SECONDS+60)) pico=0 m
  while [ $SECONDS -lt $fin ]; do inicio; adb shell input keyevent $ABAJO $ABAJO $ABAJO $A; adb shell input keyevent $R1 $R1 $(yes $DER | head -30) $(yes $ABAJO | head -30); adb shell input keyevent $A $(yes $R1 | head -15) $(yes $L1 | head -10) $B $B; done
  adb shell dumpsys gfxinfo $P | tr -d '\r' > /tmp/g.txt; m=$(adb shell "grep VmHWM /proc/\$(pidof $P)/status" | tr -dc 0-9)
  adb shell "rm -f /data/anr/*; kill -3 \$(pidof $P); sleep 3; cat /data/anr/*" | tr -d '\r' | grep -E 'Total GC count|Total GC time|Total blocking GC count|Total bytes allocated' | tr '\n' ' ' > /tmp/gc.txt
  python3 - "$1" "$m" <<'PY' | tee -a $S/medidas-$JUEGOS.txt
import re,sys
t=open('/tmp/g.txt').read(); g=lambda p:(re.search(p,t) or [0,'?'])[1]
print(sys.argv[1],'recorrido fotogramas',g(r'Total frames rendered: (\d+)'),'tarde',g(r'Janky frames: (\d+ \([\d.]+%\))'),'p50',g(r'50th percentile: (\d+)'),'p95',g(r'95th percentile: (\d+)'),'p99',g(r'99th percentile: (\d+)'),'pico_kB',sys.argv[2],open('/tmp/gc.txt').read())
PY
}
for vuelta in 1 2 3; do for q in base nuevo; do
  adb install -r /tmp/$q.apk >/dev/null; adb shell cmd package compile -m speed -f $P >/dev/null; abrir; sleep 8
  for n in $([ $vuelta = 3 ] && echo 1 2 || echo 1 2 3 4); do arranque $q; done
  indice $q; sleep 4; recorrido $q
done; done
foto z-$JUEGOS-final 1; fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-medir-1.txt)"
python3 - "$S/medidas-$JUEGOS.txt" <<'PY' | tee -a $S/comprobaciones-$PARTE.txt
import re,sys,statistics as s
L=open(sys.argv[1]).read().splitlines()
for k in ('arranque','utilizable','sinindice'):
    for q in ('base','nuevo'):
        v=[int(m[1]) for l in L if l.startswith(q+' ') for m in [re.search(k+r' (\d+)',l)] if m]
        if v: print(k,q,f'mediana {s.median(v):.0f} ms, de {min(v)} a {max(v)}, {len(v)} veces')
PY
