# La imagen de los juegos en PC, Streaming y PS5: cuadrados, carátulas, logos, heros e iconos.
adb shell "mkdir -p /sdcard/Documents/GameNative/juegos; cd /sdcard/Documents/GameNative/juegos; printf 1145350 > 'Hades II.steam'; printf 367520 > 'Hollow Knight.steam'; printf 504230 > 'Celeste.steam'; printf 413150 > 'Stardew Valley.steam'; printf 620 > 'Portal 2.steam'; printf 105600 > 'Terraria.steam'; printf 632470 > 'Disco Elysium.steam'; printf 268910 > 'Cuphead.steam'; printf 646570 > 'Slay the Spire.steam'; for j in 'CONTROL Resonant' 'Forza Horizon 6' 'Death Stranding 2' 'Half-Life 2 Episode One' 'Crimson Desert'; do echo 1 > \"$j.desktop\"; done"
sin_asistente; sleep 6; seccion() { inicio; for _ in $(seq 1 $1); do tecla $R1; done; sleep .8; }
seccion 1; tecla $ABAJO; tecla $A; sleep 75; seccion 1; foto t01-pc 3
pag() { abre_ajuste 1; sleep .5; veces ${1:-11} $ABAJO; tecla $A; sleep 1; }
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4; abrir; sleep 3
pag; tecla $DER; tecla $ABAJO; n=2
for x in cuadrados caratulas logos heros iconos; do
  pag; tecla $ABAJO; tecla $DER; sleep $([ $x = logos ] && echo 40 || echo 4); foto t0$n-$x-ajuste 1; seccion 1; foto t0$n-$x 2; tecla $SEL; foto t0$n-$x-grande 2; tecla $SEL; n=$((n+1))
done
pag; tecla $ABAJO; veces 2 $IZQ; tecla $ABAJO; tecla $ABAJO; tecla $ABAJO; tecla $DER; foto t07-nombres-ajuste 1; seccion 1; foto t07-nombres 2
adb shell settings put global overlay_display_devices none; sleep 4; abrir; sleep 2; seccion 1; foto t08-una 2
pag; tecla $DER; seccion 1; foto t09-una-fila 2
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-artes-1.txt)"
