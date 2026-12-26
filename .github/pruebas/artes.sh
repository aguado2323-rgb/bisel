# La imagen de los juegos en PC, Streaming y PS5: cuadrados, carátulas, logos, heros e iconos.
adb shell "mkdir -p /sdcard/Documents/GameNative/juegos; cd /sdcard/Documents/GameNative/juegos; printf 1145350 > 'Hades II.steam'; printf 367520 > 'Hollow Knight.steam'; printf 504230 > 'Celeste.steam'; printf 413150 > 'Stardew Valley.steam'; printf 620 > 'Portal 2.steam'; printf 105600 > 'Terraria.steam'; printf 632470 > 'Disco Elysium.steam'; printf 268910 > 'Cuphead.steam'; printf 646570 > 'Slay the Spire.steam'; for j in 'CONTROL Resonant' 'Forza Horizon 6' 'Death Stranding 2' 'Half-Life 2 Episode One' 'Crimson Desert'; do echo 1 > \"$j.desktop\"; done"
sin_asistente; sleep 6; seccion() { inicio; for _ in $(seq 1 $1); do tecla $R1; done; sleep .8; }
seccion 1; tecla $ABAJO; tecla $A; sleep 75; seccion 1; foto t01-pc 3
pag() { abre_ajuste 1; sleep .5; veces ${1:-11} $ABAJO; tecla $A; sleep 1; }
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4; abrir; sleep 3
seccion 1; foto t08-franja 3; veces 2 $DER; foto t08c-franja 3; tecla $SEL; foto t08b-franja 2; tecla $SEL
# Formato Vitrina con juegos que tienen datos
abre_ajuste 0; tecla $DER; inicio; veces 8 $DER; tecla $ABAJO; tecla $DER; foto t10-vitrina 9; tecla $DER; tecla $DER; foto t11-vitrina 9; tecla $SEL; foto t12-vitrina-cambiada 2; tecla $SEL
adb shell settings put global overlay_display_devices none; sleep 4; abrir; sleep 2; inicio; veces 8 $DER; tecla $ABAJO; tecla $DER; foto t09-una-vitrina 4
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-artes-1.txt)"
