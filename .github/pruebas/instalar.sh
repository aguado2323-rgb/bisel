# Son dos sin código para un procesador concreto: casi todas las demás solo valen para arm64 y este Android es x86.
# La primera vez: se marcan dos apps de la lista, se instalan de verdad y se comprueba que Android pregunta por ellas de una en una.
boton() { adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1; adb shell cat /sdcard/v.xml | tr '>' '\n' | grep "$1" | grep -iE "text=\"$2\"" | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | head -1; }
centro() { set -- $(echo "$1" | tr -c '0-9\n' ' '); adb shell input tap $((($1+$3)/2)) $((($2+$4)/2)); sleep 1; }
marca() { for _ in $(seq 1 30); do local L; L=$(boton "$P" "$1"); [ -n "$L" ] && { centro "$L"; return; }; veces 4 $ABAJO; done; anota "No sale en la lista: $1. MAL"; }
adb uninstall com.ubercharged.driverdriver >/dev/null 2>&1; adb uninstall com.med.sleepmanager >/dev/null 2>&1
adb shell am force-stop $P; adb shell pm clear $P >/dev/null; adb shell appops set --uid $P MANAGE_EXTERNAL_STORAGE allow; adb shell appops set --uid $P REQUEST_INSTALL_PACKAGES allow
abrir; sleep 4; esta; tecla $B; sleep 2
# Recién encendido, el Android virtual puede no resolver aún los nombres: sin eso no se prueba la instalación.
for _ in $(seq 1 30); do D=$(adb shell ping -c1 -W1 api.github.com 2>/dev/null | grep -oE "\([0-9.]+\)" | head -1); [ -n "$D" ] && [[ "$D" != "(127."* ]] && break; sleep 3; done; anota "api.github.com: $D"
# Hola, juegos y qué se usa; en los emuladores, el último renglón abre la lista entera.
foto i00-hola 1; tecla $START; foto i00-juegos 1; tecla $START; foto i00-usos 1; tecla $START; foto i00-emuladores 2; veces 20 $ABAJO; tecla $A; foto i01-lista 2
marca "Driver Driver"; foto i02-una 1; marca SleepManager; foto i03-dos 1
adb shell cat /data/data/$P/shared_prefs/*.xml | grep -q 'com.med.sleepmanager' && anota 'Marcadas guardadas: BIEN' || anota 'Marcadas guardadas: MAL'
veces 90 $ARRIBA; tecla $A; foto i04-bajando 3
hay() { adb shell pm list packages "$1" | grep -q "$1"; }
for n in 1 2; do
  for _ in $(seq 1 60); do B=$(boton 'packageinstaller"' '(install|instalar)'); [ -n "$B" ] && break; sleep 2; done
  [ -n "$B" ] || { anota "Android no pregunta por la $n: MAL"; break; }
  # Con la primera pregunta abierta, la segunda no puede haber salido encima.
  sleep 6; foto i05-pregunta-$n 0
  anota "Preguntas a la vez: $(adb shell dumpsys activity activities | grep -cE '^ +\* Hist.*(PackageInstallerActivity|InstallStart|InstallLaunch)')"
  B=$(boton 'packageinstaller"' '(install|instalar)'); centro "$B"; sleep 6
done
for _ in $(seq 1 20); do hay com.ubercharged.driverdriver && hay com.med.sleepmanager && break; sleep 2; done; foto i06-puestas 2
hay com.ubercharged.driverdriver && hay com.med.sleepmanager && anota 'Las dos instaladas: BIEN' || anota "Instaladas: MAL ($(adb shell pm list packages | grep -E 'driverdriver|com.med.sleepmanager' | tr '\n' ' '))"
tecla $B; foto i07-emuladores 2
anota "$(adb logcat -d -s Bisel:I | tail -4 | cut -c1-200)"
fallos 1
