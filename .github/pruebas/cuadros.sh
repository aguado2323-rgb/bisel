# Escaparate con dos pantallas: consolas en cuadrados, con cada forma de enseñarlas y de tres a cinco columnas.
sin_asistente; sleep 20
# Peanuts Native recibe el número del juego
inicio; tecla $A; foto q00-switch 2; tecla $A; foto q00b-ficha 2; adb logcat -c; tecla $START; sleep 5; anota "Peanuts: $(adb logcat -d -s FALSO:I | sed 's/.*FALSO *: //' | tail -6 | tr '\n' ';')"; abrir; sleep 2
# Fondos para una consola, de más sitios y con otras palabras
inicio; tecla $DER; tecla $Y; tecla $ABAJO; tecla $A; sleep 1; tecla $B; tecla $ARRIBA; tecla $A; foto q00c-imagenes 6; tecla $R1; foto q00d-imagenes 6; tecla $R1; foto q00e-imagenes 6; veces 14 $ABAJO; foto q00f-pie 1; tecla $A; sleep 1; escribir 'zelda'; tecla $START; foto q00g-zelda 10; inicio
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4; abrir; sleep 3
inicio; foto q01-auto 2; tecla $ABAJO $ABAJO $ABAJO; foto q02-abajo 2
cons() { abre_ajuste 0; veces 6 $ABAJO; tecla $A; sleep 1; veces 4 $ABAJO; }
for n in icono logo fotologo; do cons; tecla $DER; sleep 6; inicio; foto q03-$n 3; done
col() { abre_ajuste 1; sleep .5; veces 5 $ABAJO; tecla $DER; inicio; foto q04-$1 2; }
col tres; col cuatro; col cinco
abre_ajuste 1; veces 4 $ABAJO; foto q05-ajuste 1; adb shell settings put global overlay_display_devices none; sleep 3; inicio; foto q06-una 2; fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-cuadros-1.txt)"
