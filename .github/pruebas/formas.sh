# Los cinco temas, en oscuro y en claro, con una y dos pantallas.
sin_asistente
for t in vitrina cartel panoramico tipografico; do tecla $DER; foto "g01-$t-muestra" 2; inicio; tecla $DER $ABAJO; foto "g02-$t" 3; tecla $A; foto "g03-$t-dentro" 3; abre_ajuste 0; done
tecla $DER $ABAJO $DER; foto g04-claro 3; inicio; foto g05-claro-inicio 3; tecla $ABAJO $A; foto g06-claro-carpeta 4; tecla $DER $A; foto g07-claro-ficha 3

# Dos pantallas
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 3
sin_asistente; foto h01-doble 4; tecla $DER $DER $A; foto h02-doble-carpeta 3
abre_ajuste 0; foto h03-doble-aspecto 3; veces 6 $ABAJO; tecla $A $ABAJO $ABAJO; foto h04-doble-fotos 3; inicio; foto h05-doble-inicio 3
tecla $DER $Y $A; foto h06-doble-imagenes 9; inicio
abre_ajuste 0; veces 5 $ABAJO; tecla $A $DER $DER $DER; foto h07-doble-animado 3; inicio; foto h08-doble-animado-inicio 3
abre_ajuste 5; tecla $ABAJO $A; foto h09-doble-escribir 3
adb shell settings put global overlay_display_devices none; sleep 2
fallos 4
