# Con un juego arriba, la pantalla de abajo es su panel, se llegue como se llegue. Y se puede atenuar y apagar.
# El Android virtual no tiene el servicio de AYN: volver por recientes solo se prueba en SesionesTest.
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4
sin_asistente; sleep 12
abajo() { adb shell dumpsys display | grep -oE 'mDisplayId=[0-9]+' | cut -d= -f2 | sort -n | tail -1; }
D=$(abajo); anota "Pantalla de abajo: $D"
# Lo que se lee abajo. Tocar un hueco le da el foco, que es la que cuenta uiautomator.
lee() { adb shell input -d $D tap 1200 130; sleep 1.5; adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1; adb shell cat /sdcard/v.xml | tr '>' '\n' > /tmp/v.txt; }
sale() { grep -qE "(text|content-desc)=\"$2\"" /tmp/v.txt && anota "$1: BIEN" || { anota "$1: MAL (no se lee «$2»)"; grep -oE '(text|content-desc)="[^"]+"' /tmp/v.txt | head -15 | tee -a $S/comprobaciones-$PARTE.txt; }; }
toca() { local L; L=$(grep -E "(text|content-desc)=\"$1\"" /tmp/v.txt | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | head -1); [ -n "$L" ] || { anota "No se ve $1: MAL"; return 1; }; set -- $(echo "$L" | tr -c '0-9\n' ' '); adb shell input -d $D tap $((($1+$3)/2)) $((($2+$4)/2)); sleep 1.5; }
arriba() { adb shell dumpsys activity activities | grep -E 'ResumedActivity' | tr -s ' ' | head -4; }

inicio; sleep 2; foto n01-inicio 1; tecla $A; sleep 2; foto n02-consola 1; tecla $A; sleep 2; foto n03-ficha 1; tecla $A; sleep 7; foto n04-jugando 1; arriba
lee; sale 'Al abrirlo desde Bisel' 'Apagar pantalla'
toca Atenuar; foto n05-atenuada 1; lee; sale 'Atenuada, se sigue usando' 'Quitar atenuado'
toca 'Quitar atenuado'; lee; sale 'Vuelve la luz' 'Atenuar'
toca 'Apagar pantalla'; foto n06-apagada 1; adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1; adb shell cat /sdcard/v.xml | tr '>' '\n' > /tmp/v.txt; sale 'Apagada' 'Encender la pantalla'
adb shell input -d $D tap 600 500; sleep 1.5; foto n07-encendida 1; lee; sale 'Vuelve al tocarla' 'Apagar pantalla'

# Android cierra Bisel mientras se juega
adb shell "kill -9 \$(pidof $P)"; sleep 12; anota "Bisel, otra vez: $(adb shell pidof $P)"; foto n08-tras-cerrarse 1; arriba
[ -n "$(adb shell pidof $P)" ] || { adb shell am start --display $D -n $P/com.bisel.launcher.SecundariaActivity; sleep 12; }
lee; sale 'Tras cerrarse Bisel' 'Apagar pantalla'; foto n09-tras-cerrarse 1
adb shell input -d 0 keyevent 4; sleep 5; foto n10-vuelta 1

# El emulador, abierto como una app más
# El primero de Apps es Ajustes: Peanuts está tres filas más abajo, en la tercera columna.
inicio; tecla $R1 $R1 $R1 $R1; sleep 2; tecla $ABAJO; tecla $ABAJO; tecla $ABAJO; tecla $DER; tecla $DER; sleep 1; foto n11-apps 1; tecla $A; sleep 6; foto n12-emulador-suelto 1
adb shell dumpsys activity activities | grep ResumedActivity | grep -q peanuts && anota "Peanuts, delante: BIEN" || anota "Peanuts, delante: MAL"
lee; sale 'El emulador por su cuenta' 'Apagar pantalla'
adb shell input -d 0 keyevent 4; sleep 5; foto n13-vuelta 1
adb logcat -d -s Bisel:I | grep 'Ya estaba delante' | sed 's/.*Bisel *: //' | tee -a $S/comprobaciones-$PARTE.txt
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-$PARTE-1.txt)"
