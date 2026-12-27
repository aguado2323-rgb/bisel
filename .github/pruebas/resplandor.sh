# El resplandor en los bordes de las listas, en sus tres formas de desplazarse, y la descripción en la ficha con las pantallas cambiadas.
eval "$(sed -n '/^F=/p; /^pon()/,/^}/p' .github/pruebas/diseno.sh)"
adb shell "mkdir -p /sdcard/Documents/GameNative/juegos; cd /sdcard/Documents/GameNative/juegos; printf 632470 > 'Disco Elysium.steam'; printf 268910 > 'Cuphead.steam'"
sin_asistente; sleep 6; inicio; tecla $R1; tecla $ABAJO; tecla $A; sleep 50
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4
# Se busca por su nombre: es el que tiene descripción, y así da igual cuántas columnas haya.
ficha() { inicio; tecla $R1 $R1 $R1 $R1 $R1; sleep 1; veces 22 $X; escribir 'disco'; tecla 66; sleep 1; tecla $A; }
pon '{"intercambiar":true,"marca":"RESPLANDOR","grosor":3,"acento":"AZUL"}'
ficha; foto x01-ficha 6; tecla $ABAJO; foto x02-ficha-favorito 1
pon '{"lineasResumen":6}'; ficha; foto x03-ficha-seis 3; pon '{"lineasResumen":3,"letra":150}'; ficha; foto x04-ficha-150 3
pon '{"letra":100,"oscuro":false}'; ficha; foto x05-ficha-claro 3; pon '{"oscuro":true,"intercambiar":false}'; ficha; foto x06-ficha-sin-cambiar 3
pon '{"intercambiar":true}'
for d in VERTICAL HORIZONTAL PAGINAS; do
  pon "{\"desplazamiento\":\"$d\",\"grosor\":3,\"columnasConsolas\":3,\"filasConsolas\":2,\"columnasJuegos\":4,\"filasJuegos\":2}"; foto x-$d-1primera 2; tecla $DER $DER; foto x-$d-2derecha 1.5; tecla $ABAJO; foto x-$d-3abajo 1.5; veces 3 $ABAJO; veces 4 $DER; foto x-$d-4final 2; tecla $IZQ; foto x-$d-5vuelta 1.5
  inicio; veces 2 $DER; tecla $A; sleep 1; foto x-$d-6juegos 2
done
pon '{"desplazamiento":"HORIZONTAL","grosor":6}'; foto x-grueso 2; pon '{"desplazamiento":"VERTICAL","grosor":3,"marca":"MARCO"}'; foto x-marco 2; pon '{"marca":"RESPLANDOR"}'
adb shell settings put global overlay_display_devices none; sleep 4; foto x-una 3; tecla $A; foto x-una-dentro 3
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-resplandor-1.txt)"
