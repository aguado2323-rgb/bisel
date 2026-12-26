# Temporal: Cartel en una y dos pantallas, entrando y saliendo de Ajustes, para ver si el Android virtual se cuelga.
(while [ ! -f /tmp/fin ]; do date +%T; timeout 20 "$ADB" shell "top -b -n 1 -m 7 | head -14; cat /proc/meminfo | head -3" 2>&1; sleep 6; done) > $S/top-$PARTE.txt &
sin_asistente
eval "$(sed -n '/^F=/p; /^pon()/,/^}/p' .github/pruebas/diseno.sh)"
pon '{"tema":"CARTEL"}'; foto t-$PARTE-inicio 2
for n in 1 2 3 4 5; do abre_ajuste 0; foto t-$PARTE-$n-ajuste 1; veces 12 $ABAJO; inicio; tecla $DER $ABAJO $DER; foto t-$PARTE-$n-inicio 1; tecla $A; foto t-$PARTE-$n-dentro 2; veces 6 $ABAJO; anota "$PARTE vuelta $n"; done
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4; abrir; sleep 3
for n in 6 7 8; do abre_ajuste 0; foto t-$PARTE-$n-ajuste 1; inicio; tecla $ABAJO $ABAJO; foto t-$PARTE-$n-inicio 1; tecla $A; foto t-$PARTE-$n-dentro 2; anota "$PARTE vuelta $n"; done
touch /tmp/fin
