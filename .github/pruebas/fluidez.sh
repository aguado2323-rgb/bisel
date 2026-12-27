# Cien juegos recorridos con la cruceta, tres veces, en la versión de antes y en esta, en el mismo Android.
# El Android virtual dibuja con el procesador: sirve para comparar una versión con otra, no como lo que hará una consola.
for x in animator_duration_scale window_animation_scale transition_animation_scale; do adb shell settings put global $x 1; done
adb shell "cd $R/gba && for i in \$(seq 100 199); do touch \"Inventado \$i (Spain).gba\"; done"
recorre() { # quién, vez. Android guarda los últimos 120 fotogramas: se leen cada pocos pasos.
  local f=/tmp/fluidez/$1/$2.txt; mkdir -p "$(dirname "$f")"; : > "$f"
  adb shell dumpsys gfxinfo $P reset >/dev/null
  # En la cuadrícula, derecha se para al final de la fila: se baja en zigzag y se vuelve a subir.
  for y in $ABAJO $ABAJO $ABAJO $ABAJO $ABAJO $ARRIBA $ARRIBA $ARRIBA $ARRIBA $ARRIBA; do adb shell input keyevent $DER $DER $y $IZQ $IZQ $y $DER $y $IZQ $y; adb shell dumpsys gfxinfo $P framestats >> "$f"; done
}
mide() { # versión
  # Sin red: si una versión descarga imágenes mientras se mide y la otra no, la comparación no vale.
  adb shell 'svc wifi disable; svc data disable'; sin_asistente; tecla $B; inicio; sleep 30
  # GBA es la octava consola.
  inicio; veces 7 $DER; tecla $A; sleep 4; foto "f-$1-lista" 1
  recorre "$1" calienta; rm -f /tmp/fluidez/$1/calienta.txt
  for n in 1 2 3; do recorre "$1" $n; done; foto "f-$1-final" 1
  anota "$1: memoria $(adb shell dumpsys meminfo $P | awk '/TOTAL PSS:/{print $3}') KB"
}
adb uninstall $P >/dev/null; adb install /tmp/antes/app/build/outputs/apk/pruebas/*.apk >/dev/null || anota 'No se instala la de antes'
mide antes
adb install -r /tmp/nueva.apk >/dev/null || anota 'No se instala encima'; mide ahora
anota "$(python3 herramientas/fluidez.py /tmp/fluidez/antes /tmp/fluidez/ahora 2>&1)"
adb shell "rm -f $R/gba/Inventado*"; fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-fluidez-1.txt)"
