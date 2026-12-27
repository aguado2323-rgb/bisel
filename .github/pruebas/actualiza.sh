# Bisel se actualiza a sí mismo desde una versión servida aquí.
(cd /tmp/pub && exec sudo timeout 900 python3 -m http.server 80 </dev/null >/tmp/servidor.txt 2>&1 &)
sleep 2
adb shell appops set --uid $P REQUEST_INSTALL_PACKAGES allow
v() { adb shell dumpsys package $P | grep -m1 versionName | tr -d ' '; }
anota "Antes: $(v)"
adb shell settings put global animator_duration_scale 1
adb shell cmd package set-home-activity $P/com.bisel.launcher.PrincipalActivity >/dev/null
sin_asistente; adb shell input keyevent 3; sleep 2
for _ in $(seq 1 20); do adb logcat -d -s Bisel:I | grep -q "Ofrecida" && break; sleep 3; done; foto x01-ofrecida 1
tecla $B; abre_ajuste 13; foto x02-sistema 1; tecla $A; foto x03-pagina 1; tecla $ABAJO; tecla $A; foto x04-notas 1; tecla $B; tecla $ARRIBA; tecla $A; foto x05-descargando 1; foto x06-mosca 1
for _ in $(seq 1 30); do sleep 2; adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1; B=$(adb shell cat /sdcard/v.xml | tr '>' '\n' | grep 'packageinstaller"' | grep -iE 'text="(update|install|actualizar|instalar)"' | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | head -1); [ -n "$B" ] && { foto x07-android 0; set -- $(echo "$B" | tr -c '0-9\n' ' '); adb shell input tap $((($1+$3)/2)) $((($2+$4)/2)); break; }; done
for _ in $(seq 1 20); do sleep 2; [ "$(v)" != "versionName=0.3.0" ] && break; done; foto x08-despues 5; anota "Después: $(v)"
anota "Delante: $(adb shell dumpsys activity activities | grep -m1 -E 'topResumedActivity|mResumedActivity' | tr -s ' ')"
sudo pkill -f 'http.server 80'; fallos 1
cat /tmp/servidor.txt | tail -20 | sed 's/^/SERVIDOR /'; adb logcat -d -s Bisel:I | tail -30 | cut -c1-250 | sed 's/^/APP /'
adb logcat -d | grep -iE "PackageInstaller|InstallSession" | tail -10 | cut -c1-250 | sed 's/^/INSTALA /'; adb shell cat /sdcard/v.xml | tr '>' '\n' | grep -oE '(text|package)="[^"]+"' | sort -u | head -30 | sed 's/^/PANTALLA /'
