#!/usr/bin/env bash
# Lo que comparten las pruebas en el Android virtual: preparar la biblioteca, instalar y manejar la app
# solo con botones. Uso: capturas.sh uso | aspecto | temas | revision | diseno
# En español, salvo que BISEL_IDIOMA diga otra cosa (en-US): Bisel sigue el idioma del sistema.
PARTE=$1
P=com.bisel.launcher.pruebas
S=capturas; mkdir -p $S; : > $S/comprobaciones-$1.txt
foto() { sleep "${2:-1.5}"; adb exec-out screencap -p > "$S/$1.png"; }
# Varios botones en una sola orden: arrancar "input" es lo que más tarda.
tecla() { adb shell input keyevent "$@"; sleep 0.35; }
veces() { adb shell input keyevent $(yes "$2" | head -n "$1" | tr '\n' ' '); sleep 0.35; }
escribir() { adb shell input text "'$1'"; sleep 0.6; }
# Start sin soltar: juega sin pasar por la ficha.
jugar() { adb shell input keyevent --longpress 108; sleep 0.5; }
abrir() { adb shell am start -W --display 0 -n $P/com.bisel.launcher.PrincipalActivity >/dev/null; }
anota() { echo "$*" | tee -a $S/comprobaciones-$PARTE.txt; }
api() { curl -s -u admin:Bisel-1234 -H 'Content-Type: application/json' "$@"; }
L2=104; R2=105; ARRIBA=19; ABAJO=20; IZQ=21; DER=22; A=96; B=97; X=99; Y=100; L1=102; R1=103; SEL=109; START=108; PAG=92

adb root; sleep 3; adb wait-for-device
# Si el Android virtual se atasca, se sigue con lo demás y queda escrito.
ADB=$(type -P adb)
rm -f /tmp/atascos
adb() { [ "$(cat /tmp/atascos 2>/dev/null | wc -l )" -ge 4 ] && return 124; timeout 60 "$ADB" "$@"; local r=$?; [ $r = 124 ] && echo x >> /tmp/atascos && echo "ATASCADO: adb $*" | cut -c1-160 >> "$S/comprobaciones-$PARTE.txt"; return $r; }
IDIOMA=${BISEL_IDIOMA:-es-ES}
if [ "$(adb shell getprop persist.sys.locale)" != "$IDIOMA" ]; then
  # Android solo lee el idioma al arrancar: se reinicia lo de encima, sin apagar la máquina virtual.
  adb shell "setprop persist.sys.locale $IDIOMA; setprop sys.boot_completed 0; stop; sleep 2; start"
  for _ in $(seq 1 60); do sleep 2; [ "$(adb shell getprop sys.boot_completed)" = 1 ] && adb shell ls /sdcard/Download >/dev/null 2>&1 && break; done; sleep 6
fi
adb shell input keyevent 224; adb shell wm dismiss-keyguard
anota "Idioma: $(adb shell am get-config | head -1 | grep -oE '[a-z]{2}-r[A-Z]{2}')"
adb shell wm size 1920x1080; adb shell wm density 320
adb shell settings put system accelerometer_rotation 0
# Al Android virtual le cuesta arrancar: que sus propios avisos no se coman pulsaciones.
adb shell settings put global hide_error_dialogs 1
adb shell pm disable-user --user 0 com.google.android.apps.nexuslauncher >/dev/null 2>&1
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
  if [ -f .github/pruebas/arte/$3-l.webp ]; then adb shell mkdir -p $M/$1/marquees; adb push .github/pruebas/arte/$3-l.webp "$M/$1/marquees/$2.webp" >/dev/null; fi
  if [ -f .github/pruebas/arte/$3-i.webp ]; then adb shell mkdir -p $M/$1/icons; adb push .github/pruebas/arte/$3-i.webp "$M/$1/icons/$2.webp" >/dev/null; fi
}
arte switch 'Cordillera [0100000000010000][v0]' cordillera; arte switch 'Vias muertas' vias
arte ps2 'Marea baja (Spain)' marea; arte ps2 'Kilometro Cero (Europe)' km0; arte ps2 Salitre salitre; arte ps2 'Turno de noche' turno
arte ps2 Contraluz contraluz; arte ps2 'Fiebre blanca' fiebre; arte ps2 'Plaza Mayor' plaza; arte ps2 Nudo nudo
arte psx 'Hojalata (Disc 1)' hojalata; arte psp Orbita orbita; arte psp 'Vertigo solar' vertigo; arte n3ds Kites nortada; arte nds Invernadero invernadero
arte pc 'Contraluz PC' contraluz; arte pc 'Salitre PC' salitre

# «memoria» y «actualiza» empiezan con la versión de antes y ponen esta encima a mitad.
APK=$(ls app/build/outputs/apk/pruebas/*.apk); cp "$APK" /tmp/nueva.apk; [[ ! "$PARTE" =~ ^(memoria|actualiza)$ ]] || APK=$(ls /tmp/antes/app/build/outputs/apk/pruebas/*.apk)
adb install -r "$APK" || { anota 'No se instala'; exit 1; }
for f in falso/build/outputs/apk/*/debug/*.apk; do adb install -r "$f"; done
for p in org.ppsspp.ppsspp; do adb shell appops set --uid $p MANAGE_EXTERNAL_STORAGE allow; done
adb shell settings put secure immersive_mode_confirmations confirmed
adb logcat -c; adb logcat -G 16M

# Como el botón de inicio de la consola: arriba del todo, sin preguntas ni menús abiertos.
inicio() { adb shell am start --display 0 -a android.intent.action.MAIN -c android.intent.category.HOME -n $P/com.bisel.launcher.PrincipalActivity >/dev/null; sleep .6; }
# Cada sección recuerda dónde se dejó: se sube antes de contar.
abre_ajuste() { inicio; tecla $L1; tecla $PAG $PAG $PAG; [ "$1" = 0 ] || veces "$1" $ABAJO; tecla $A; [ "$1" != 0 ] || tecla $ABAJO; }
fallos() { adb logcat -d | grep -iE "filament|FEngine|modelo-en|Abort message|Sin 3D" | cut -c1-300 | tail -40 > "$S/tres-$PARTE.txt"; adb logcat -b crash -d | head -120 > "$S/fallos-$PARTE-$1.txt"; }
# Si Bisel no llega a dibujar, se guarda qué estaba haciendo cada hilo: sin eso no se sabe si es suyo o del Android virtual.
esta() {
  # Recién encendido, el Android virtual va tan cargado que a veces no llega a abrirlo: se le vuelve a pedir.
  for i in $(seq 1 60); do adb shell dumpsys window | grep mCurrentFocus | grep -q "$P" && return; [ $((i % 15)) != 0 ] || abrir; sleep 1; done
  anota "Bisel no se ve tras 60 s. Proceso: $(adb shell pidof $P), carga: $(adb shell cat /proc/loadavg)"
  { adb shell "for p in \$(pidof $P system_server); do debuggerd -j \$p; done"; adb shell dumpsys activity processes $P; adb logcat -d | tail -400; } > "$S/parado-$PARTE.txt" 2>&1
}
# Salta la configuración inicial con el permiso ya dado
sin_asistente() {
  adb shell am force-stop $P; adb shell pm clear $P >/dev/null; adb shell appops set --uid $P MANAGE_EXTERNAL_STORAGE allow
  abrir; sleep 4; esta
  # Recién abierto puede perderse una pulsación: se insiste hasta que Bisel lo da por hecho.
  for _ in 1 2 3 4; do
    tecla $B; tecla $ABAJO $A; sleep 6; adb shell cat /data/data/$P/shared_prefs/bisel.xml 2>/dev/null | grep -q 'asistenteHecho&quot;:true' && return
    adb shell am force-stop $P; abrir; sleep 8; esta
  done
  anota "No se sale de la configuración inicial: MAL"
}
# El mismo guion de sensores que lleva la app
python3 - <<'PY'
t=open('nucleo/src/main/kotlin/com/bisel/nucleo/Telemetria.kt').read()
open('/tmp/medir.sh','w').write(t[t.index('val guion = """')+15:t.index('""".trimIndent()')].replace("${'$'}","$"))
PY
source ".github/pruebas/${PARTE%[0-9]}.sh"
adb logcat -d -s Bisel:I | cut -c1-250 > "$S/mensajes-$PARTE.txt"
adb logcat -d | grep -E "FATAL|AndroidRuntime|bisel" | tail -60 > "$S/registro-$PARTE.txt"
cat "$S/comprobaciones-$PARTE.txt"
# Un trabajo en verde tiene que haber comprobado algo: el Android virtual a veces no llega a abrir Bisel.
! grep -qE "\bMAL\b|^Bisel no se ve tras|^Al actualizarse desde Bisel: $" "$S/comprobaciones-$PARTE.txt"; exit
