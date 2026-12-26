# La carátula en grande del formato Vitrina: alta, cuadrada, con mucho y con poco texto, y su tamaño.
eval "$(sed -n '/^F=/p; /^pon()/,/^}/p' .github/pruebas/diseno.sh)"
adb shell "mkdir -p /sdcard/Documents/GameNative/juegos; cd /sdcard/Documents/GameNative/juegos; printf 632470 > 'Disco Elysium.steam'; printf 268910 > 'Cuphead.steam'; printf 3764200 > 'Resident Evil Requiem.steam'"
sin_asistente; sleep 6; inicio; tecla $R1; tecla $ABAJO; tecla $A; sleep 60
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4
# PC es la novena consola; PS1, la cuarta, con cajas cuadradas.
pc() { inicio; veces 8 $DER; tecla $ABAJO; tecla $DER; }
pon '{"tema":"VITRINA"}'; foto v01-consola 2; pc; foto v02-pc 7; tecla $IZQ; foto v03-pc 5; tecla $SEL; foto v04-cambiada 2; tecla $DER; foto v04b-cambiada 3; inicio; veces 3 $DER; tecla $ABAJO; foto v04c-cambiada-ps1 3; inicio; foto v04d-cambiada-consola 2; tecla $SEL
inicio; veces 3 $DER; tecla $ABAJO; foto v05-ps1 4; inicio; veces 2 $DER; tecla $ABAJO; foto v06-ps2 4
pon '{"caratulaTamano":70}'; pc; foto v07-70 3; pon '{"caratulaTamano":90}'; pc; foto v08-90 3
pon '{"caratulaTamano":100,"letra":150}'; pc; foto v09-letra-150 3; tecla $SEL; foto v09b-letra-150-cambiada 2; tecla $SEL; pon '{"letra":100,"oscuro":false}'; pc; foto v10-claro 3
pon '{"oscuro":true}'; abre_ajuste 0; veces 7 $ABAJO; foto v11-aspecto 1; tecla $A; veces 3 $ABAJO; foto v12-tamano 2; veces 4 $IZQ; foto v13-tamano 2
adb shell settings put global overlay_display_devices none; sleep 4; pon '{"caratulaTamano":100}'; pc; foto v14-una 3; pon '{"caratulaTamano":60}'; pc; foto v15-una-60 3
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-vitrina-1.txt)"
