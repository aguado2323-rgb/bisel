# La imagen de los juegos en PC, Streaming y PS5: cuadrados, carátulas, logos, heros e iconos.
adb shell "mkdir -p /sdcard/Documents/GameNative/juegos; cd /sdcard/Documents/GameNative/juegos; printf 1145350 > 'Hades II.steam'; printf 367520 > 'Hollow Knight.steam'; printf 504230 > 'Celeste.steam'; printf 413150 > 'Stardew Valley.steam'; printf 620 > 'Portal 2.steam'; printf 105600 > 'Terraria.steam'; printf 632470 > 'Disco Elysium.steam'; printf 268910 > 'Cuphead.steam'; printf 646570 > 'Slay the Spire.steam'; for j in 'CONTROL Resonant' 'Forza Horizon 6' 'Death Stranding 2' 'Half-Life 2 Episode One' 'Crimson Desert'; do echo 1 > \"$j.desktop\"; done"
sin_asistente; sleep 6; seccion() { inicio; for _ in $(seq 1 $1); do tecla $R1; done; sleep .8; }
seccion 1; tecla $ABAJO; tecla $A; sleep 75; seccion 1; foto t01-pc 3
pag() { abre_ajuste 1; sleep .5; veces ${1:-11} $ABAJO; tecla $A; sleep 1; }
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4; abrir; sleep 3
pag; tecla $DER; pag; tecla $ABAJO; veces 1 $DER; seccion 1; foto t02-cuadrados 2; tecla $SEL; foto t03-cuadrados-grande 2; tecla $SEL
# Las apps, al elegirlas
seccion 1; veces 6 $ABAJO; foto t04-apps 1.5; tecla $DER; foto t05-apps 1; tecla $SEL; foto t06-apps-grande 1.5; tecla $SEL
pag; tecla $DER; pag; tecla $ABAJO $ABAJO; veces 5 $IZQ; seccion 1; veces 6 $ABAJO; foto t07-apps-fila-baja 1.5
# La franja oscura
seccion 1; veces 2 $DER; foto t08-franja 2.5; tecla $SEL; foto t08b-franja 2; tecla $SEL
# Formato Vitrina, con dos pantallas
abre_ajuste 0; tecla $DER; inicio; veces 2 $DER; tecla $ABAJO; foto t10-vitrina 9; tecla $DER; foto t11-vitrina 9; tecla $SEL; foto t12-vitrina-cambiada 2; tecla $SEL
inicio; foto t13-vitrina-consola 2
adb shell settings put global overlay_display_devices none; sleep 4; abrir; sleep 2; seccion 1; foto t08-una 2
inicio; veces 2 $DER; tecla $ABAJO; foto t09-una-vitrina 4
fallos 1; adb logcat -d | grep -E 'Bisel *:' | sed 's/.*Bisel *: //' | sort | uniq -c | sort -rn | head -12 | while read l; do anota "$l"; done; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-artes-1.txt)"
