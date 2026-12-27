# Cuánto trabaja Bisel sin que nadie toque nada: fotogramas y procesador en un minuto, en la versión de antes y en esta.
F=/data/data/$P/shared_prefs/bisel.xml
adb shell settings put global window_animation_scale 1; adb shell settings put global transition_animation_scale 1; adb shell settings put global animator_duration_scale 1
adb shell svc wifi disable; adb shell svc data disable
consume() { adb shell "cat /proc/\$(pidof $P)/stat" | awk '{print $14+$15}'; }
minuto() { # qué
  adb shell dumpsys gfxinfo $P reset >/dev/null; local a=$(consume); sleep 55; local b=$(consume)
  anota "$1: $(( b-a )) centésimas de procesador y $(adb shell dumpsys gfxinfo $P | grep -oE 'Total frames rendered: [0-9]+' | grep -oE '[0-9]+$') fotogramas en 55 s"; }
mide() { # versión
  inicio; sleep 20; minuto "$1, inicio"; tecla $DER $DER; tecla $A; sleep 10; minuto "$1, lista de juegos"; tecla $A; sleep 10; minuto "$1, ficha"; foto "q-$1-ficha" 1; abre_ajuste 0; sleep 5; minuto "$1, ajustes"; }
adb uninstall $P >/dev/null; adb install /tmp/antes/app/build/outputs/apk/pruebas/*.apk >/dev/null || anota 'No se instala la de antes'
sin_asistente; sleep 10; mide antes
adb install -r /tmp/nueva.apk >/dev/null || anota 'No se instala encima'; abrir; sleep 10; mide ahora
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-quieto-1.txt)"
