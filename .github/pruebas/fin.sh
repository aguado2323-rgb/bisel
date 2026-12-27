# Lo último de uso.sh, aparte: un emulador de verdad, dos pantallas y encendido.
sin_asistente
toca() { # texto, filtro de la app
  adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1
  local L; L=$(adb shell cat /sdcard/v.xml | tr '>' '\n' | grep "$2" | grep -iE "text=\"($1)\"" | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | head -1)
  [ -n "$L" ] || return 1
  set -- $(echo "$L" | tr -c '0-9\n' ' '); adb shell input tap $((($1+$3)/2)) $((($2+$4)/2))
}
adb shell appops set --uid $P REQUEST_INSTALL_PACKAGES allow
adb uninstall org.ppsspp.ppsspp >/dev/null; adb shell input keyevent 3; sleep 1; abrir; sleep 3
abre_ajuste 6; for _ in $(seq 1 15); do toca PPSSPP "$P" && break; veces 3 $ABAJO; done
foto 52b-app 2; tecla $A
for _ in $(seq 1 30); do sleep 4; toca 'install|instalar' 'android.packageinstaller"' && break; done
foto 52c-instalando 2
for _ in $(seq 1 30); do adb shell pm path org.ppsspp.ppsspp | grep -q package && break; sleep 2; done
foto 52d-instalado 3
anota "PPSSPP instalado desde Bisel: $(adb shell dumpsys package org.ppsspp.ppsspp | grep -E 'versionName|installerPackageName' | tr -s ' \n' ' ')"
adb shell appops set --uid org.ppsspp.ppsspp MANAGE_EXTERNAL_STORAGE allow
inicio; tecla $R1 $R1 $R1 $R1 $R1; sleep 1; veces 22 $X; escribir 'orbita'; tecla 66; tecla $A; foto 52e-ficha 2; tecla $A; foto 52f-ppsspp-real 12
anota "Delante: $(adb shell dumpsys activity activities | grep -m1 -E 'topResumedActivity|mResumedActivity' | tr -s ' ')"
adb shell am force-stop org.ppsspp.ppsspp; abrir; sleep 4; inicio
fallos 1

# Dos pantallas: Android dibuja la segunda como una ventana sobre la primera.
adb shell am force-stop $P; adb shell pm clear $P >/dev/null; adb shell appops set --uid $P MANAGE_EXTERNAL_STORAGE allow
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 3
adb shell am start -W --display 0 -n $P/com.bisel.launcher.PrincipalActivity >/dev/null; foto 60-doble-hola 6
veces 5 $START; foto 61-doble-aspecto 4
veces 5 $START; foto 62-doble-inicio 5
tecla $DER $DER; foto 63-doble-mando 2
tecla $A $DER $A; foto 64-doble-ficha 3
# Intercambiar pantallas está en el menú rápido
tecla $B $B $START; tecla $ABAJO $ABAJO $ABAJO $A; foto 65-doble-intercambio 3; tecla $B
abre_ajuste 0; foto 66-doble-ajustes 3
inicio; tecla $PAG; veces 8 $DER; tecla $A $A; adb logcat -c; tecla $A; foto 67-doble-jugando 4; adb shell dumpsys battery unplug; foto 67b-sin-cargador 9; adb shell dumpsys battery reset
adb logcat -d -s FALSO:I | sed 's/.*FALSO *: //' > $S/lanzado-doble.txt
adb shell input -d 0 keyevent 4; sleep 5; foto 68-doble-vuelta 1
inicio; tecla $R1 $R1 $R1 $R1 $R1; escribir 'orb'; foto 69-doble-buscar 2
adb shell settings put global overlay_display_devices none; sleep 2; foto 69b-sin-segunda 3
fallos 2

# Encendido con Bisel como inicio: tiene que verse el vídeo
adb shell am force-stop $P; adb shell cmd appops write-settings
adb shell cmd package set-home-activity $P/com.bisel.launcher.PrincipalActivity | tee -a $S/comprobaciones-uso.txt; sleep 15
anota "Inicio: $(adb shell cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN | tail -1)"
adb reboot; adb wait-for-device
for n in $(seq 1 90); do [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break; sleep 1; done
for n in 1 2 3 4 5 6 7 8; do adb exec-out screencap -p > "$S/70-encendido-$n.png"; sleep .4; done
sleep 6; foto 71-tras-video 2
adb root; sleep 2; adb wait-for-device
fallos 3
