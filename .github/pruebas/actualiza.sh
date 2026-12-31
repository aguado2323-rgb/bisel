# La versión publicada antes se actualiza a esta desde sus propios ajustes, con todo cambiado y mil juegos jugados.
source .github/pruebas/ajustes.sh
(cd /tmp/pub && exec sudo timeout 900 python3 -m http.server 80 </dev/null >/dev/null 2>&1 &)
sleep 2
toca() { # texto
  adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1
  local L; L=$(adb shell cat /sdcard/v.xml | tr '>' '\n' | grep "$P" | grep -iE "text=\"$1\"" | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | head -1)
  [ -n "$L" ] || { anota "No se ve: $1"; return 1; }
  set -- $(echo "$L" | tr -c '0-9\n' ' '); adb shell input tap $((($1+$3)/2)) $((($2+$4)/2)); sleep 1
}
adb shell appops set --uid $P REQUEST_INSTALL_PACKAGES allow
v() { adb shell dumpsys package $P | grep -m1 versionName | tr -d ' '; }
V0=$(v); anota "Antes: $V0"
adb shell settings put global animator_duration_scale 1
adb shell cmd package set-home-activity $P/com.bisel.launcher.PrincipalActivity >/dev/null
sin_asistente; adb shell input keyevent 3; sleep 2
for _ in $(seq 1 20); do adb logcat -d -s Bisel:I | grep -q "Ofrecida" && break; sleep 3; done; foto x01-ofrecida 1
tecla $B; muestra
abre_ajuste 12; foto x02-sistema 1; toca 'Actualizar Bisel'; foto x03-pagina 1; toca 'Buscar versión nueva'; foto x03b-buscar 4; tecla $B; toca 'Qué trae'; foto x04-notas 1; tecla $B; toca 'Actualizar a la 0.3.99'; foto x05-descargando 1; foto x06-mosca 1
for _ in $(seq 1 30); do sleep 2; adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1; B=$(adb shell cat /sdcard/v.xml | tr '>' '\n' | grep 'packageinstaller"' | grep -iE 'text="(update|install|actualizar|instalar)"' | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | head -1); [ -n "$B" ] && { foto x07-android 0; set -- $(echo "$B" | tr -c '0-9\n' ' '); adb shell input tap $((($1+$3)/2)) $((($2+$4)/2)); break; }; done
for _ in $(seq 1 20); do sleep 2; [ "$(v)" != "$V0" ] && break; done; foto x08-despues 5; anota "Después: $(v)"
anota "Delante: $(adb shell dumpsys activity activities | grep -m1 -E 'topResumedActivity|mResumedActivity' | tr -s ' ')"
abrir; sleep 5; foto x09-novedades 1; tecla $B; inicio; sigue_todo 'Al actualizarse desde Bisel'
abre_ajuste 12; toca 'Actualizar Bisel'; toca 'Buscar versión nueva'; foto x10-al-dia 4
sudo pkill -f 'http.server 80'
# Sin red: la biblioteca de la vez anterior sale entera, y se busca por iniciales.
cuantas() { adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1; adb shell cat /sdcard/v.xml | tr '>' '\n' | grep -oE ' text="[^"]+"' | grep -vE '[0-9]:[0-9]{2}|%' | sort -u | tr '\n' ','; }
tecla $B $B $B; inicio; C1=$(cuantas); adb shell cmd connectivity airplane-mode enable; adb shell am force-stop $P; sleep 3; abrir; sleep 6; C2=$(cuantas); foto x11-sin-red 1
anota "Lo que se ve sin red: $([ -n "$C1" ] && [ "$C1" = "$C2" ] && echo BIEN || echo "MAL «$C1» «$C2»")"
adb shell cmd connectivity airplane-mode disable; fallos 1
