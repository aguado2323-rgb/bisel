#!/usr/bin/env bash
# Recorre la app con el mando en un Android virtual y hace capturas de todo.
P=com.bisel.launcher.pruebas
S=capturas; mkdir -p $S; : > $S/comprobaciones.txt
foto() { sleep "${2:-1.5}"; adb exec-out screencap -p > "$S/$1.png"; }
tecla() { for k in "$@"; do adb shell input keyevent "$k"; sleep 0.3; done; }
veces() { for _ in $(seq 1 "$1"); do tecla "$2"; done; }
escribir() { adb shell input text "'$1'"; sleep 0.6; }
abrir() { adb shell am start -W -n $P/com.bisel.launcher.PrincipalActivity >/dev/null; }
anota() { echo "$*" | tee -a $S/comprobaciones.txt; }
api() { curl -s -u admin:Bisel-1234 -H 'Content-Type: application/json' "$@"; }
ARRIBA=19; ABAJO=20; IZQ=21; DER=22; A=96; B=97; X=99; Y=100; L1=102; R1=103; SEL=109; START=108

adb root; sleep 3; adb wait-for-device
adb shell wm size 1920x1080; adb shell wm density 320
adb shell settings put system accelerometer_rotation 0
R=/sdcard/ROMs
adb shell "mkdir -p $R/switch $R/ps3/Muestra.ps3/PS3_GAME $R/ps2 $R/psx $R/psp $R/n3ds $R/nds $R/gba $R/steam"
adb shell "cd $R/switch && touch 'Cordillera [0100000000010000][v0].nsp' 'Cordillera [0100000000010800][v65536].nsp' 'Nortada.xci' 'Vias muertas.nsp'"
adb shell "cd $R/ps2 && touch 'Marea baja (Spain).chd' 'Kilometro Cero (Europe).iso' 'Salitre.iso' 'Turno de noche.iso' 'Contraluz.iso' 'Fiebre blanca.iso' 'Plaza Mayor.iso' 'Nudo.iso' 'Faro Sur.iso' 'Un titulo realmente largo para ver como se corta.iso'"
adb shell "cd $R/psx && touch 'Hojalata (Disc 1).chd' 'Hojalata (Disc 2).chd' 'Orbita 9.chd'"
adb push /tmp/romm/library/roms/psp/Orbita.iso $R/psp/Orbita.iso >/dev/null
adb shell "cd $R/psp && touch 'Vertigo solar.cso'; cd $R/n3ds && touch 'Kites.cci' 'Brisa.3ds'; cd $R/nds && touch 'Invernadero.nds' 'Jardin.nds'; cd $R/gba && touch 'Uno.gba' 'Dos.gba' 'Tres.gba'"
adb shell "printf 1145350 > '$R/steam/Contraluz PC.steam'; printf 400 > '$R/steam/Salitre PC.steam'"

M=/sdcard/ES-DE/downloaded_media
arte() { # sistema, archivo sin extensión, imagen
  adb shell mkdir -p $M/$1/covers $M/$1/fanart
  adb push .github/pruebas/arte/$3-c.webp "$M/$1/covers/$2.webp" >/dev/null
  adb push .github/pruebas/arte/$3-w.webp "$M/$1/fanart/$2.webp" >/dev/null
}
arte switch 'Cordillera [0100000000010000][v0]' cordillera; arte switch 'Vias muertas' vias
arte ps2 'Marea baja (Spain)' marea; arte ps2 'Kilometro Cero (Europe)' km0; arte ps2 Salitre salitre; arte ps2 'Turno de noche' turno
arte ps2 Contraluz contraluz; arte ps2 'Fiebre blanca' fiebre; arte ps2 'Plaza Mayor' plaza; arte ps2 Nudo nudo
arte psx 'Hojalata (Disc 1)' hojalata; arte psp Orbita orbita; arte psp 'Vertigo solar' vertigo; arte n3ds Kites nortada; arte nds Invernadero invernadero
arte pc 'Contraluz PC' contraluz; arte pc 'Salitre PC' salitre

adb install -r app/build/outputs/apk/pruebas/*.apk || { anota 'No se instala'; exit 1; }
for f in falso/build/outputs/apk/*/debug/*.apk; do adb install -r "$f"; done
for p in org.ppsspp.ppsspp; do adb shell appops set --uid $p MANAGE_EXTERNAL_STORAGE allow; done
adb shell settings put secure immersive_mode_confirmations confirmed
adb logcat -c; adb logcat -G 16M

# Configuración inicial
abrir; foto 01-hola 4
tecla $START; foto 02-permiso
adb shell appops set --uid $P MANAGE_EXTERNAL_STORAGE allow
adb shell input keyevent 3; sleep 1; abrir; sleep 4
tecla $START; foto 03-carpetas 2
tecla $START; foto 04-romm
tecla $A; escribir '10.0.2.2:8080'; foto 05-escribir
tecla $START; sleep 4
T=$(api -X POST -d '{"name":"Consola de prueba","scopes":["me.read","me.write","roms.read","platforms.read","assets.read","assets.write","roms.user.read","roms.user.write"]}' http://localhost:8080/api/client-tokens | python3 -c "import json,sys; print(json.load(sys.stdin)['id'])")
C=$(api -X POST http://localhost:8080/api/client-tokens/$T/pair | python3 -c "import json,sys; print(json.load(sys.stdin)['code'])")
escribir "$C"; foto 06-codigo 1; tecla $START; sleep 5; foto 07-romm-conectado
tecla $START; foto 08-emuladores
tecla $START; foto 09-aspecto 3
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
tecla $R1; tecla $DER $DER $DER $DER; foto 20-psp; tecla $A $A; foto 21-ficha-psp 3
tecla $START; foto 22-jugando 4
adb logcat -d -s FALSO:I | sed 's/.*FALSO *: //' > $S/lanzado-psp.txt
tecla 4; sleep 7; foto 23-vuelta 1
anota "PSP leído: $(grep -c 'leido=Success(2048)' $S/lanzado-psp.txt) (1 es correcto)"
RID=$(api "http://localhost:8080/api/roms?limit=10" | python3 -c "import json,sys; print([r['id'] for r in json.load(sys.stdin)['items'] if r['fs_name']=='Orbita.iso'][0])")
anota "Partidas en RomM: $(api "http://localhost:8080/api/saves?rom_id=$RID" | python3 -c "import json,sys; print([(s['file_name'],s['slot'],s['emulator']) for s in json.load(sys.stdin) if (s['slot'] or '').startswith('bisel')])")"
# Se estropea la partida local y se trae la del servidor
adb shell "printf 99 > /sdcard/PSP/SAVEDATA/ULES00001DATA/DATA.BIN"
tecla $ABAJO $ABAJO; foto 24-ficha-mas; tecla $A; foto 25-partida 3
tecla $A; sleep 5; foto 26-partida-traida 1
anota "Partida tras traerla: $(adb shell cat /sdcard/PSP/SAVEDATA/ULES00001DATA/DATA.BIN) (1 es correcto)"
anota "Copias locales: $(adb shell 'ls /sdcard/Bisel/partidas/psp/Orbita/ppsspp/' | tr '\n' ' ')"
tecla $B; tecla $DER $DER; foto 27-ficha-opciones; tecla $A; foto 28-menu-juego
tecla $B $B $B $B
# Android cierra Bisel mientras se juega: al volver tiene que guardar la partida igual
tecla $A $A; foto 28b-seguir 2; tecla $START; sleep 5
adb shell "printf 77 > /sdcard/PSP/SAVEDATA/ULES00001DATA/DATA.BIN; mkdir -p /sdcard/PSP/SAVEDATA/ULES00001SLOT1; printf 5 > /sdcard/PSP/SAVEDATA/ULES00001SLOT1/DATA.BIN"
adb root >/dev/null; adb shell "kill -9 \$(pidof $P)"; sleep 2; anota "Bisel cerrado: [$(adb shell pidof $P)] (vacío es correcto)"
tecla 4; sleep 1; abrir; sleep 10; foto 28c-vuelta-en-frio 1
SID=$(api "http://localhost:8080/api/saves?rom_id=$RID" | python3 -c "import json,sys; print(max((s['id'] for s in json.load(sys.stdin) if (s['slot'] or '').startswith('bisel')), default=0))")
api -o /tmp/partida.zip "http://localhost:8080/api/saves/$SID/content"
anota "Partida subida tras cerrarse Bisel: $(python3 -c "import zipfile; z=zipfile.ZipFile('/tmp/partida.zip'); print({n: z.read(n).decode() for n in z.namelist() if n.endswith('DATA.BIN')})") (77 o 78 y la ranura 5)"
veces 6 $B
# Un juego de varios discos, desde la búsqueda
tecla $R1 $R1 $R1; sleep 1; escribir 'dos discos'; tecla 66; tecla $A; foto 28d-varios 2; tecla $START; sleep 8; foto 28e-varios-descargado 1
anota "Dos discos: $(adb shell "ls '$R/ps2/Dos discos'" | tr '\n' ' ')"
veces 6 $B; tecla $ABAJO; veces 4 $DER
# Descarga desde RomM
tecla $DER $DER $DER $DER $DER $DER $DER $DER; foto 29-inicio-gba; tecla $A; foto 30-carpeta-gba 2
tecla $DER $DER $DER; foto 31-remoto; tecla $A; foto 32-ficha-remota 2; tecla $START; foto 33-descargando 1; sleep 8; foto 34-descargado 1
anota "Cometa descargado: $(adb shell sha1sum $R/gba/Cometa.gba | cut -d' ' -f1) esperado $(sha1sum /tmp/romm/library/roms/gba/Cometa.gba | cut -d' ' -f1)"
veces 6 $B
# Buscar, PC, apps
tecla $L1 $L1; escribir 'con'; foto 35-buscar 2
tecla $L1 $L1; foto 36-pc 3
tecla $A; foto 37-ficha-pc 2; adb logcat -c; tecla $START; sleep 3; adb logcat -d -s FALSO:I | sed 's/.*FALSO *: //' > $S/lanzado-pc.txt; tecla 4; sleep 2
anota "GameNative: $(grep -c 'app_id=.*Integer' $S/lanzado-pc.txt) entero, $(grep 'game_source' $S/lanzado-pc.txt)"
tecla $B; tecla $R1; foto 38-apps 2
# Ajustes, uno a uno
abre_ajuste() { veces 7 $B; sleep .4; tecla $L1; veces "$1" $ABAJO; tecla $A; }
n=40; for i in 0 1 2 3 4 5 6 8 9 10 11; do abre_ajuste $i; foto "$n-ajuste-$i" 2; n=$((n+1)); done
abre_ajuste 1; veces 5 $ABAJO; tecla $A; foto 51-categorias 2; tecla $ABAJO $ABAJO $DER; foto 52-categoria-movida 1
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
veces 7 $B; tecla $R1 $R1 $R1; sleep 1; escribir 'orbita'; tecla 66; tecla $A; foto 52e-ficha 2; tecla $START; foto 52f-ppsspp-real 12
anota "Delante: $(adb shell dumpsys activity activities | grep -m1 -E 'topResumedActivity|mResumedActivity' | tr -s ' ')"
adb shell am force-stop org.ppsspp.ppsspp; abrir; sleep 4; veces 7 $B
# Temas, colores y formas
abre_ajuste 0
for t in vitrina cartel panoramico tipografico; do tecla $DER; foto "53-$t-muestra" 2; tecla $R1 $DER $DER; foto "54-$t" 3; tecla $A; foto "55-$t-dentro" 3; tecla $B $B $L1 $A; done
tecla $DER $ABAJO $DER $ABAJO $DER $DER $DER $DER $ABAJO $DER $ABAJO $DER $ABAJO $DER $ABAJO $DER; foto 56-claro-muestra 3
tecla $R1; foto 57-claro 3; tecla $DER $DER $A; foto 58-claro-carpeta 4; tecla $DER $A; foto 59-claro-ficha 3
adb logcat -b crash -d | head -120 > $S/fallos-1.txt; adb logcat -d -s Bisel:I | cut -c1-250 > $S/mensajes.txt

# Dos pantallas: Android dibuja la segunda como una ventana sobre la primera.
adb shell am force-stop $P; adb shell pm clear $P >/dev/null; adb shell appops set --uid $P MANAGE_EXTERNAL_STORAGE allow
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 3
abrir; foto 60-doble-hola 6
veces 5 $START; foto 61-doble-aspecto 4
veces 5 $START; foto 62-doble-inicio 5
tecla $DER $DER; foto 63-doble-mando 2
tecla $A $DER $A; foto 64-doble-ficha 3
tecla $B $B $SEL; foto 65-doble-intercambio 3
tecla $SEL $L1 $A; foto 66-doble-ajustes 3
tecla $B $B $B; tecla $ABAJO $ABAJO $A $A; adb logcat -c; tecla $START; foto 67-doble-jugando 4
adb logcat -d -s FALSO:I | sed 's/.*FALSO *: //' > $S/lanzado-doble.txt
tecla 4; sleep 5; foto 68-doble-vuelta 1
veces 6 $B; tecla $R1 $R1 $R1; escribir 'orb'; foto 69-doble-buscar 2
adb shell settings put global overlay_display_devices none; sleep 2; foto 69b-sin-segunda 3
adb logcat -b crash -d | head -120 > $S/fallos-2.txt

# Encendido con Bisel como inicio: tiene que verse el vídeo
adb shell am force-stop $P; adb shell cmd appops write-settings
adb shell cmd package set-home-activity $P/com.bisel.launcher.PrincipalActivity | tee -a $S/comprobaciones.txt; sleep 15
anota "Inicio: $(adb shell cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN | tail -1)"
adb reboot; adb wait-for-device
for n in $(seq 1 90); do [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break; sleep 1; done
for n in 1 2 3 4 5 6 7 8; do adb exec-out screencap -p > "$S/70-encendido-$n.png"; sleep .4; done
sleep 6; foto 71-tras-video 2
adb root; sleep 2; adb wait-for-device
adb logcat -b crash -d | head -120 > $S/fallos-3.txt
adb logcat -d | grep -E "FATAL|AndroidRuntime|bisel" | tail -60 > $S/registro.txt
cat $S/comprobaciones.txt; exit 0
