# La bienvenida, al abrir Bisel de cero como inicio: con una pantalla, con dos, saltada, sin sonido y con un vídeo propio.
eval "$(sed -n '/^F=/p; /^pon()/,/^}/p' .github/pruebas/diseno.sh)"
for x in animator_duration_scale window_animation_scale transition_animation_scale; do adb shell settings put global $x 1; done
adb shell setprop log.tag.BiselVideo DEBUG; adb shell setprop log.tag.BiselSonido DEBUG
sin_asistente
frio() { adb shell am force-stop $P; sleep 2; adb shell am start --display 0 -a android.intent.action.MAIN -c android.intent.category.HOME -n $P/com.bisel.launcher.PrincipalActivity >/dev/null; }
ver() { adb logcat -d --pid=$(adb shell pidof $P | cut -d" " -f1) | grep -E 'BiselVideo|BIENVENIDA|MediaPlayer|FATAL' | sed 's/.*: //' > /tmp/b.txt; { echo "== $1"; cut -c1-160 /tmp/b.txt; } | tee -a $S/comprobaciones-$PARTE.txt; }
graba() { adb shell "rm -f /sdcard/$1.mp4"; adb shell screenrecord --size 1280x720 --bit-rate 12000000 --time-limit 12 /sdcard/$1.mp4 & sleep 1; }
guarda() { wait; adb pull /sdcard/$1.mp4 $S/$1.mp4 >/dev/null 2>&1; }
dice() { [ "$2" = 1 ] && anota "$1: BIEN" || anota "$1: MAL"; }
n() { grep -cE "$1" /tmp/b.txt; }
unaFirma() { [ "$(n 'firma en=')" = 1 ] && [ "$(n 'BIENVENIDA')" = 1 ] && echo 1; }

frio >/dev/null; graba b1-una; guarda b1-una; ver 'Una pantalla'
dice 'Una pantalla: se ve' "$([ "$(n arriba)" -gt 3 ] && [ "$(n abajo)" = 0 ] && echo 1)"; dice 'Una pantalla: una firma' "$(unaFirma)"
frio; for _ in $(seq 1 20); do adb logcat -d --pid=$(adb shell pidof $P) 2>/dev/null | grep -q "arriba empezo" && break; done; tecla $A; sleep 4; ver 'Saltada'; dice 'Saltada: no suena la firma' "$([ "$(n 'BIENVENIDA')" = 0 ] && echo 1)"; foto b2-saltada 1

adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 5
for i in 1 2 3; do
  frio; graba b3-dos-$i; guarda b3-dos-$i; ver "Dos pantallas, $i"
  # Con la ventana de abajo a tiempo van las dos; si no, la de arriba lo cuenta todo.
  if grep -q 'dos=true' /tmp/b.txt; then
    python3 - <<'PY' | tee -a $S/comprobaciones-$PARTE.txt
import re
t=open('/tmp/b.txt').read(); m=lambda q:sorted(int(x) for x in re.findall(q+r' empezo=(\d+)',t))
a,b=m('arriba'),m('abajo')
i=lambda q:[int(x) for x in re.findall(q+r' empezo=(\d+)',t)][:1]
print('Dos pantallas: MAL, falta una' if not a or not b else f'Diferencia al empezar: {i("abajo")[0]-i("arriba")[0]} ms; a mitad: {b[len(b)//2]-a[len(a)//2]} ms (aquí descodifica el procesador)')
PY
  else anota "Dos pantallas, $i: la de abajo no llegó a tiempo y arriba va la animación entera"; dice 'La de abajo no se mueve' "$([ "$(n abajo)" = 0 ] && echo 1)"; fi
  dice "Dos pantallas, $i: una firma" "$(unaFirma)"
done
foto b4-despues 1
pon '{"bienvenida":"SILENCIO"}'; frio; sleep 10; ver 'Sin sonido'; dice 'Sin sonido: callada' "$([ "$(n BIENVENIDA)" = 0 ] && [ "$(n arriba)" -gt 3 ] && echo 1)"
pon '{"bienvenida":"SONIDO"}'; adb shell mkdir -p /sdcard/Bisel; adb push app/src/main/res/raw/bienvenida_solo.mp4 /sdcard/Bisel/bienvenida.mp4 >/dev/null
frio; graba b5-propio; guarda b5-propio; ver 'Vídeo propio'; dice 'Vídeo propio: solo arriba y sin firma' "$([ "$(n arriba)" -gt 3 ] && [ "$(n abajo)" = 0 ] && [ "$(n BIENVENIDA)" = 0 ] && echo 1)"
adb shell rm /sdcard/Bisel/bienvenida.mp4; adb shell settings put global overlay_display_devices none
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-$PARTE-1.txt)"
