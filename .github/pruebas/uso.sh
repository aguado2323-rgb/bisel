# Uso diario: configuración, RomM, jugar, partidas, descargas, emuladores, dos pantallas y encendido.

# Configuración inicial
source .github/pruebas/entrar.sh
tecla $ABAJO $DER $DER; foto 10-aspecto-tema 3
tecla $IZQ $IZQ $START; foto 11-logros
tecla $START; foto 12-inicio
tecla $START; foto 13-fin
tecla $START; foto 14-escaparate 5

# Una pantalla
tecla $DER $DER; foto 15-escaparate-ps2 2
tecla $A; foto 16-carpeta 4
tecla $DER $DER $A; foto 17-ficha 3
tecla $B $B
# Lanzar PSP con RomM: activa las partidas automáticas
tecla $L1; foto 18-ajustes
veces 7 $ABAJO; tecla $A $DER; foto 19-partidas
tecla $R1; tecla $B; tecla $DER $DER $DER $DER; foto 20-psp; tecla $A $A; foto 21-ficha-psp 3
tecla $A; foto 22-jugando 4
adb logcat -d -s FALSO:I | sed 's/.*FALSO *: //' > $S/lanzado-psp.txt
tecla 4; sleep 7; foto 23-vuelta 1
anota "PSP leído: $(grep -c 'leido=Success(2048)' $S/lanzado-psp.txt) (1 es correcto)"
RID=$(api "http://localhost:8080/api/roms?limit=10" | python3 -c "import json,sys; print([r['id'] for r in json.load(sys.stdin)['items'] if r['fs_name']=='Orbita.iso'][0])")
anota "Partidas en RomM: $(api "http://localhost:8080/api/saves?rom_id=$RID" | python3 -c "import json,sys; print([(s['file_name'],s['slot'],s['emulator']) for s in json.load(sys.stdin) if (s['slot'] or '').startswith('bisel')])")"
# Se estropea la partida local y se trae la del servidor
adb shell "printf 99 > /sdcard/PSP/SAVEDATA/ULES00001DATA/DATA.BIN"
# En la carpeta de copias hay ya un .zip de otro y una copia que se quedó a medias
C=/sdcard/Bisel/partidas/psp/Orbita/ppsspp; adb shell "mkdir -p $C; printf ajeno > $C/Mis-fotos.zip; printf cortada > $C/1700000000001.zip"
tecla $DER $DER $DER; foto 24-ficha-mas; tecla $A; foto 25-partida 3
tecla $A; foto 25b-pregunta 1; tecla $DER $A; sleep 5; foto 26-partida-traida 1
anota "Partida tras traerla: $(adb shell cat /sdcard/PSP/SAVEDATA/ULES00001DATA/DATA.BIN) (1 es correcto)"
anota "Copias locales: $(adb shell 'ls /sdcard/Bisel/partidas/psp/Orbita/ppsspp/' | tr '\n' ' ')"
# Y se vuelve a la de antes con la copia local
tecla $ABAJO $ABAJO; tecla $A; foto 26b-copias 2; tecla $A; foto 26c-pregunta 1; tecla $DER $A; sleep 5; foto 26d-recuperada 1
anota "Partida recuperada de la copia: $(adb shell cat /sdcard/PSP/SAVEDATA/ULES00001DATA/DATA.BIN) (99 es correcto)"
rm -rf /tmp/copias; adb pull $C /tmp/copias >/dev/null; anota "Copias que se leen: $(python3 -c "
import glob,zipfile
for f in sorted(glob.glob('/tmp/copias/*.zip')):
    try: z=zipfile.ZipFile(f); print([z.read(n).decode() for n in z.namelist() if n.endswith('DATA.BIN')], z.testzip(), end=' ')
    except Exception: print(f.split('/')[-1], open(f).read(), end=' ')
") (99, 1, y las dos de antes sin tocar)"; anota "Restos: [$(adb shell ls -A $C | grep -v zip | tr '\n' ' ')] (vacío es correcto)"
tecla $B; tecla $DER; foto 27-ficha-opciones; tecla $Y; foto 28-menu-juego
tecla $B $B $B $B
# Android cierra Bisel mientras se juega: al volver tiene que guardar la partida igual
# Desde Seguir jugando, una sola pulsación
foto 28b-seguir 2; tecla $A; sleep 5
adb shell "printf 77 > /sdcard/PSP/SAVEDATA/ULES00001DATA/DATA.BIN; mkdir -p /sdcard/PSP/SAVEDATA/ULES00001SLOT1; printf 5 > /sdcard/PSP/SAVEDATA/ULES00001SLOT1/DATA.BIN"
adb root >/dev/null; adb shell "kill -9 \$(pidof $P)"; sleep 2; anota "Bisel cerrado: [$(adb shell pidof $P)] (vacío es correcto)"
tecla 4; sleep 1; abrir; sleep 10; foto 28c-vuelta-en-frio 1
SID=$(api "http://localhost:8080/api/saves?rom_id=$RID" | python3 -c "import json,sys; print(max((s['id'] for s in json.load(sys.stdin) if (s['slot'] or '').startswith('bisel')), default=0))")
api -o /tmp/partida.zip "http://localhost:8080/api/saves/$SID/content"
anota "Partida subida tras cerrarse Bisel: $(python3 -c "import zipfile; z=zipfile.ZipFile('/tmp/partida.zip'); print({n: z.read(n).decode() for n in z.namelist() if n.endswith('DATA.BIN')})") (77 o 78 y la ranura 5)"
inicio
# Un juego de varios discos, desde la búsqueda
tecla $R1 $R1 $R1 $R1 $R1; sleep 1; escribir 'dos discos'; tecla 66; tecla $A; foto 28d-varios 2; tecla $A; sleep 8; foto 28e-varios-descargado 1
anota "Dos discos: $(adb shell "ls '$R/ps2/Dos discos'" | tr '\n' ' ')"
inicio; tecla $ABAJO; tecla $PAG; veces 7 $DER
# Descarga desde RomM
foto 29-inicio-gba; tecla $A; foto 30-carpeta-gba 2
tecla $DER $DER $DER; foto 31-remoto; tecla $A; foto 32-ficha-remota 2; tecla $A; foto 33-descargando 1; sleep 8; foto 34-descargado 1
anota "Cometa descargado: $(adb shell sha1sum $R/gba/Cometa.gba | cut -d' ' -f1) esperado $(sha1sum /tmp/romm/library/roms/gba/Cometa.gba | cut -d' ' -f1)"
inicio
# Buscar, PC, apps
tecla $L1 $L1; veces 22 $X; escribir 'con'; foto 35-buscar 2
tecla $L1 $L1 $L1 $L1; foto 36-pc 3
tecla $A; foto 37-ficha-pc 2; adb logcat -c; tecla $A; sleep 3; adb logcat -d -s FALSO:I | sed 's/.*FALSO *: //' > $S/lanzado-pc.txt; tecla 4; sleep 2
anota "GameNative: $(grep -c 'app_id=.*Integer' $S/lanzado-pc.txt) entero, $(grep 'game_source' $S/lanzado-pc.txt)"
tecla $B; tecla $R1 $R1 $R1; foto 38-apps 2
# Ajustes, uno a uno
n=40; for i in 0 1 2 3 4 5 6 8 9 10 11 12 13; do abre_ajuste $i; foto "$n-ajuste-$i" 2; n=$((n+1)); done
abre_ajuste 1; veces 7 $ABAJO; tecla $A; foto 51-categorias 2; tecla $ABAJO $ABAJO $DER; foto 52-categoria-movida 1
# Instalar un emulador de verdad, con la confirmación de Android, y abrir un juego con él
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
