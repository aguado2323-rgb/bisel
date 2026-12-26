# Columnas de consolas en las dos pantallas y favoritos en el inicio.
sin_asistente; sleep 20; adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4; abrir; sleep 3
col() { abre_ajuste 1; sleep .5; veces 6 $ABAJO; tecla $DER; [ "$1" != 2 ] || tecla $DER; foto k1-$1-ajuste 1; inicio; foto k1-$1 2; tecla $SEL; foto k2-$1 2; tecla $SEL; sleep .5; }
for n in 2 3 4 5 6; do col $n; done
abre_ajuste 1; veces 9 $ABAJO; tecla $A; foto k3-categorias 1.5; anota "categorias"
# Un favorito: con lo reciente a la vista es una casilla; sin nada reciente, la fila de arriba
inicio; tecla $ABAJO; tecla $A; sleep 1; tecla $X; tecla $DER; tecla $X; tecla $DER; tecla $X; inicio; foto k4-favoritos 2; tecla $SEL; foto k5-favoritos 2; tecla $SEL
inicio; tecla $ABAJO; tecla $A; sleep 1; tecla $A; sleep 1; tecla $A; sleep 6; abrir; sleep 3; inicio; foto k6-reciente 2; tecla $SEL; foto k6b-reciente 2; tecla $SEL
abre_ajuste 1; veces 9 $ABAJO; tecla $A; sleep 1; foto k7-categorias 1; tecla $A; foto k8-oculta 1; inicio; foto k9-fila 2
abre_ajuste 1; veces 6 $ABAJO; veces 6 $IZQ; inicio; foto k10-auto 2
adb shell settings put global overlay_display_devices none; sleep 3; inicio; foto k11-una 2; fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-columnas-1.txt)"
