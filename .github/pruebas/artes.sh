# La imagen de los juegos en PC, Streaming y PS5, el formato Vitrina con datos, la franja oscura y las casillas de apps.
eval "$(sed -n '/^F=/p; /^pon()/,/^}/p' .github/pruebas/diseno.sh)"
adb shell "mkdir -p /sdcard/Documents/GameNative/juegos; cd /sdcard/Documents/GameNative/juegos; printf 1145350 > 'Hades II.steam'; printf 367520 > 'Hollow Knight.steam'; printf 504230 > 'Celeste.steam'; printf 413150 > 'Stardew Valley.steam'; printf 620 > 'Portal 2.steam'; printf 105600 > 'Terraria.steam'; printf 632470 > 'Disco Elysium.steam'; printf 268910 > 'Cuphead.steam'; printf 646570 > 'Slay the Spire.steam'"
sin_asistente; sleep 6; seccion() { inicio; for _ in $(seq 1 $1); do tecla $R1; done; sleep .8; }
seccion 1; tecla $ABAJO; tecla $A; sleep 75
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4
n=2; for x in CUADRADOS CARATULAS LOGOS HEROS ICONOS; do
  pon "{\"secciones\":{\"PC\":{\"cuadros\":true,\"arte\":\"$x\"}}}"; [ $x != LOGOS ] || sleep 45; seccion 1; foto t0$n-$x 3; tecla $SEL; foto t0$n-$x-grande 2; tecla $SEL; n=$((n+1))
done
abre_ajuste 1; veces 11 $ABAJO; tecla $A; foto t07-ajuste 1.5
pon '{"secciones":{"PC":{"tamano":50}}}'; seccion 1; veces 6 $ABAJO; foto t08-apps 2; tecla $SEL; foto t09-apps-grande 1.5; tecla $SEL
# Vitrina, con juegos que tienen datos. PC es la novena consola.
pon '{"secciones":{},"tema":"VITRINA"}'; veces 8 $DER; tecla $ABAJO; tecla $DER; foto t10-vitrina 9; tecla $DER; tecla $DER; foto t11-vitrina 9; tecla $SEL; foto t12-vitrina-cambiada 2; tecla $SEL
seccion 1; foto t13-franja-20 3; tecla $DER; tecla $DER; foto t13b-franja-20 3; tecla $SEL; foto t13c-cambiada 2; tecla $SEL
pon '{"franja":0}'; seccion 1; foto t14-franja-0 3; pon '{"franja":40}'; seccion 1; foto t14b-franja-40 3; pon '{"franja":20,"oscuro":false}'; seccion 1; foto t14c-claro 3
abre_ajuste 0; tecla $DER; pon '{"oscuro":true,"tema":"CARTEL"}'; foto t15-cartel 3; abre_ajuste 0; foto t15b-cartel-ajustes 2
adb shell settings put global overlay_display_devices none; sleep 4; pon '{"tema":"VITRINA"}'; veces 8 $DER; tecla $ABAJO; tecla $DER; foto t16-una-vitrina 4
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-artes-1.txt)"
