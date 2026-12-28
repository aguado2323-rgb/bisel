# El volumen que la Thor guarda aparte para la pantalla de abajo: Bisel lo enseña y «Probar» avisa si está a cero.
sin_asistente; sleep 15
K=secondary_screen_volume_level
pagina() { abre_ajuste 0; sleep 1; adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1; L=$(adb shell cat /sdcard/v.xml | tr '>' '\n' | grep "$P" | grep 'text="Movimiento y sonido"' | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | head -1); set -- $(echo "$L" | tr -c '0-9\n' ' '); adb shell input -d 0 tap $((($1+$3)/2)) $((($2+$4)/2)); sleep 1; }
dice() { adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1; adb shell cat /sdcard/v.xml | grep -q "$2" && anota "$1: BIEN" || anota "$1: MAL"; }
nodice() { adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1; adb shell cat /sdcard/v.xml | grep -q "$2" && anota "$1: MAL" || anota "$1: BIEN"; }
adb shell cmd media_session volume --stream 3 --set 8 >/dev/null 2>&1
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4; abrir; sleep 3
# Una consola sin ese volumen no lo enseña
adb shell settings delete system $K >/dev/null; pagina; veces 9 $ABAJO; foto a0-sin-el 1; nodice 'Sin volumen aparte no sale el renglón' 'Volumen de la pantalla de abajo'
adb shell settings put system $K 0; pagina; veces 9 $ABAJO; foto a1-renglon 1; dice 'A cero, se ve en la página' 'Volumen de la pantalla de abajo'
veces 8 $ABAJO; tecla $A; sleep 3; foto a2-probar-cero 0; dice 'A cero, Probar lo dice' 'pantalla de abajo está a cero'
adb shell settings put system $K 12; sleep 5; tecla $A; sleep 3; foto a3-probar-alto 0; dice 'Al 80 %, Probar lo dice' 'está al 80 %'
adb shell settings put global overlay_display_devices none; adb shell settings delete system $K >/dev/null
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-abajo-1.txt)"
