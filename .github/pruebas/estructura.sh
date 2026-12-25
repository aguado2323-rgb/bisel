# La estructura: dónde se está, qué está elegido, de dónde se viene.
sin_asistente
# Algo de vida: jugados y favoritos
inicio; tecla $DER $DER; tecla $A; sleep 1; tecla $X; tecla $DER $DER; tecla $X; tecla $START; sleep 5; abrir; sleep 4
inicio; foto s01-inicio 8; tecla $DER; foto s02-inicio-otro 1.5; tecla $ABAJO; foto s03-consolas 2; tecla $ABAJO; foto s04-favoritos 2; tecla $ABAJO; foto s05-empezar 2
inicio; tecla $ABAJO; tecla $DER $DER; tecla $A; foto s06-ps2 3; tecla $R2; foto s07-filtro 1.5; tecla $R2; foto s08-filtro 1.5; tecla $Y; foto s09-hoja-juego 1.5; veces 5 $ABAJO; foto s10-hoja-abajo 1
veces 3 $ARRIBA; tecla $B; tecla $B; tecla $Y; foto s11-hoja-consola 1.5; tecla $ABAJO; tecla $A; foto s12-hoja-modelo 1.5; tecla $B; foto s13-hoja-vuelta 1
inicio; tecla $L1; foto s20-ajustes 1.5; veces 6 $ABAJO; foto s21-ajustes-abajo 1.5; abre_ajuste 0; foto s22-aspecto 1.5; tecla $ABAJO $ABAJO; foto s23-aspecto-color 1; tecla $A; foto s24-colores 1.5; tecla $ABAJO; foto s25-colores-otro 1; tecla $B; foto s26-vuelta 1
abre_ajuste 13; foto s27-sistema 1.5; abre_ajuste 9; foto s28-pantallas 1.5; veces 5 $ABAJO; foto s29-interruptor 1; abre_ajuste 6; foto s30-apps 1.5; abre_ajuste 1; tecla $A; foto s31-filas-inicio 1.5
tecla $SEL; foto s32-rapido 1.5; tecla $B; inicio; tecla $R1; foto s33-pc 1.5; tecla $R1; foto s34-apps 1.5; tecla $Y; foto s35-hoja-app 1.5; tecla $B; inicio; tecla $ABAJO; tecla $DER $DER; tecla $A; tecla $A; foto s36-ficha 2; tecla $Y; foto s37-hoja-ficha 1.5
# Claro
abre_ajuste 0; tecla $ABAJO; tecla $A; foto s40-claro 1.5; inicio; foto s41-claro-inicio 2; tecla $ABAJO; tecla $Y; foto s42-claro-hoja 1.5; abre_ajuste 0; tecla $ABAJO; tecla $A
# Dos pantallas
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4; abrir; sleep 3; inicio; foto s50-doble 3; tecla $ABAJO $ABAJO; foto s51-doble-fila 2; tecla $Y; foto s52-doble-hoja 1.5; tecla $B; inicio; tecla $L1; foto s53-doble-ajustes 1.5; tecla $A; tecla $ABAJO $ABAJO; tecla $A; foto s54-doble-colores 1.5; inicio; tecla $ABAJO; tecla $DER $DER; tecla $A; foto s55-doble-ps2 2
adb shell settings put global overlay_display_devices none; fallos 1
