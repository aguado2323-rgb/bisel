# Filas y columnas: todos los valores, en todos los temas, con una biblioteca grande y con una y dos pantallas.
adb shell "cd $R/gba && for n in \$(seq 1 700); do echo > \"Juego \$n (Europe).gba\"; done; cd $R/switch && for n in \$(seq 1 150); do echo > \"Otro \$n.nsp\"; done; cd $R/nds && for n in \$(seq 1 280); do echo > \"Tercero \$n.nds\"; done"
sin_asistente; sleep 15
pid() { adb shell pidof $P | tr -d '\r'; }
mira() { local n=$(pid); [ "$n" = "$Q" ] || { anota "CIERRE en $1 ($Q -> $n)"; adb logcat -b crash -d | grep -E "Exception|Error|at " | head -14 | while read -r l; do anota "   $l"; done; adb logcat -b crash -c; abrir; sleep 5; Q=$(pid); }; }
mover_todo() { # etiqueta
  abre_ajuste 1; veces 2 $ABAJO
  for r in cj fj cc fc; do for n in 1 2 3 4 5 6 7 8 9 10; do tecla $DER; done; mira "$1 $r subiendo"; tecla $IZQ $IZQ $IZQ $IZQ $IZQ $IZQ $IZQ; mira "$1 $r bajando"; tecla $ABAJO; done
  [ -n "$2" ] && foto "c-$1" 1; inicio; sleep 1; tecla $ABAJO $ABAJO $DER; tecla $A; sleep 1; veces 12 $ABAJO; mira "$1 dentro"; [ -n "$2" ] && foto "d-$1" 1
  abre_ajuste 1; veces 2 $ABAJO; for r in 1 2 3 4; do tecla $IZQ $IZQ $IZQ $IZQ $IZQ; tecla $ABAJO; done; mira "$1 vuelta"
}
Q=$(pid)
for pant in una doble; do
  [ $pant = doble ] && { adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4; abrir; sleep 3; Q=$(pid); }
  for t in escaparate vitrina cartel panoramico tipografico; do
    mover_todo "$pant-$t" si
    if [ $t = cartel ]; then for d in horizontal paginas; do abre_ajuste 1; veces 6 $ABAJO; tecla $DER; mover_todo "$pant-$t-$d"; done; abre_ajuste 1; veces 6 $ABAJO; tecla $DER; fi
    abre_ajuste 0; tecla $DER; mira "$pant-$t cambio de tema"
  done
done
adb shell settings put global overlay_display_devices none; fallos 1; anota "Hecho"
