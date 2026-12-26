# Distribución de PC, Streaming y PS5, e imagen de una consola sacada de sus juegos.
adb shell "mkdir -p /sdcard/Documents/GameNative/juegos; cd /sdcard/Documents/GameNative/juegos; printf 1145350 > 'Hades II.steam'; printf 367520 > 'Hollow Knight.steam'; printf 504230 > 'Celeste.steam'; printf 413150 > 'Stardew Valley.steam'; printf 620 > 'Portal 2.steam'; printf 105600 > 'Terraria.steam'; printf 632470 > 'Disco Elysium.steam'; printf 268910 > 'Cuphead.steam'; printf 646570 > 'Slay the Spire.steam'"
sin_asistente; sleep 6; seccion() { inicio; for _ in $(seq 1 $1); do tecla $R1; done; sleep .8; }
seccion 1; tecla $ABAJO; tecla $A; sleep 40; seccion 1; foto s01-pc 3
pag() { abre_ajuste 1; sleep .5; veces ${1:-11} $ABAJO; tecla $A; sleep 1; }
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4; abrir; sleep 3; seccion 1; foto s02-doble 3
abre_ajuste 1; veces 11 $ABAJO; foto s03-lista 1; tecla $A; foto s04-pagina 1.5; tecla $ABAJO; tecla $IZQ $IZQ $IZQ; foto s05-tamano 1.5; seccion 1; foto s06-pequeno 2
pag; tecla $DER; foto s07-cuadros 1.5; seccion 1; foto s08-cuadros 2; tecla $DER $DER; tecla $ABAJO; foto s09-abajo 1; veces 4 $ABAJO; foto s10-equipos 1; tecla $SEL; foto s11-grande 2; tecla $SEL
pag; tecla $ABAJO; veces 4 $DER; foto s12-cuatro 1; seccion 1; foto s13-cuatro 2
pag; veces 4 $ABAJO; tecla $DER; foto s14-orden 1; seccion 1; foto s15-orden 2
adb shell settings put global overlay_display_devices none; sleep 4; abrir; sleep 2; seccion 1; foto s16-una 2; tecla $ABAJO; foto s17-una 1; pag; foto s18-una-pagina 1.5
# La imagen de una consola, sacada de sus juegos
inicio; tecla $DER $DER; tecla $Y; tecla $A; sleep 3; tecla $R1; sleep 16; veces 30 $ABAJO; tecla $ARRIBA; foto s20-heros 1.5; tecla $A; sleep 3; foto s21-puesta .5; tecla $B; tecla $B; inicio; foto s22-inicio 2
anota "Imagen: $(adb shell find /sdcard/Bisel -name 'elegida*' | tr '\n' ' ')"
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-secciones-1.txt)"
