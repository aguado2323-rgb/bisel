# La página de movimiento, sonido y vibración, los cuatro perfiles y lo que callan.
eval "$(sed -n '/^F=/p; /^pon()/,/^}/p' .github/pruebas/diseno.sh)"
# Con las animaciones de Android quitadas, la página empieza por ese aviso y no por el perfil.
for x in animator_duration_scale window_animation_scale transition_animation_scale; do adb shell settings put global $x 1; done
sin_asistente; sleep 15
# La página nueva y cada perfil. La vibración empieza quitada y ninguno la enciende.
adb shell setprop log.tag.BiselSonido DEBUG
abre_ajuste 0; sleep 1
adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1; L=$(adb shell cat /sdcard/v.xml | tr '>' '\n' | grep "$P" | grep 'text="Movimiento y sonido"' | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | head -1)
if [ -n "$L" ]; then set -- $(echo "$L" | tr -c '0-9\n' ' '); adb shell input tap $((($1+$3)/2)) $((($2+$4)/2)); sleep 1; else anota 'MAL: no se ve la página de movimiento, sonido y vibración'; fi
que() { adb shell cat $F | python3 -c "import sys,json,xml.etree.ElementTree as E; a=json.loads(next(x.text for x in E.fromstring(sys.stdin.read()) if x.get('name')=='ajustes')); print(*(a.get(k,d) for k,d in (('ritmo','NORMAL'),('aumento',6),('profundidad',50),('reducido',False),('volumenInterfaz',50),('vibracion',False),('intensidad',100),('vibrarAlNavegar',True))))"; }
tecla $PAG $PAG; foto g0-pagina 1; es() { local h; h=$(que); [ "$h" = "$2" ] && anota "$1: BIEN" || anota "$1: MAL «$h», se esperaba «$2»"; }
sleep 1; es Natural 'NORMAL 6 50 False 50 False 100 True'
tecla $DER; foto g1-expressive 1; es Expressive 'NORMAL 6 100 False 75 False 100 True'
tecla $DER; foto g2-instant 1; es Instant 'NINGUNO 0 0 True 25 False 100 False'
tecla $DER; foto g3-minimal 1; es Minimal 'NORMAL 2 25 False 25 False 60 False'
tecla $DER; foto g4-natural 1; es 'Natural otra vez' 'NORMAL 6 50 False 50 False 100 True'
# Movimiento reducido: abrir un panel, un juego y volver
pon '{"reducido":true}'; inicio; tecla $START; foto g5-reducido-panel 1; tecla $B; tecla $DER; tecla $A; foto g6-reducido-lista 2; inicio
# En silencio no sale ningún sonido, tampoco con «Probar»
pon '{"reducido":false,"volumenInterfaz":0}'; adb shell setprop log.tag.BiselSonido DEBUG; adb logcat -c; inicio; tecla $DER $DER $IZQ $A; sleep 1; tecla $B
T=$(adb logcat -d -s BiselSonido:D | grep -c 'foco='); C=$(adb logcat -d -s BiselSonido:D | grep 'foco=' | grep -vcE 'EN_SILENCIO|NO_SUENA')
[ "$T" -gt 0 ] && [ "$C" = 0 ] && anota "En silencio, $T sucesos y ninguno suena: BIEN" || anota "En silencio, $T sucesos y suenan $C: MAL"
adb logcat -d -s BiselSonido:D | grep -q ' vibra ' && anota 'Vibración quitada: MAL' || anota 'Vibración quitada: BIEN'
pon '{"volumenInterfaz":50,"vibracion":true}'; adb logcat -c; inicio; tecla $DER $DER $IZQ; sleep 1; adb logcat -d -s BiselSonido:D | tail -30 | cut -c1-200 | tee -a $S/comprobaciones-$PARTE.txt
# Con el timbre en silencio, el canal del sistema no se oye: Bisel tiene que salir por el multimedia.
adb shell cmd audio set-ringer-mode SILENT >/dev/null 2>&1; adb shell cmd media_session volume --stream 3 --set 8 >/dev/null 2>&1; sleep 1; inicio; tecla $DER $IZQ $DER
adb shell dumpsys audio > /tmp/audio.txt; adb shell dumpsys media.audio_flinger > /tmp/flinger.txt
adb logcat -c; abre_ajuste 0; sleep 1; adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1; L=$(adb shell cat /sdcard/v.xml | tr '>' '\n' | grep "$P" | grep 'text="Movimiento y sonido"' | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | head -1)
set -- $(echo "$L" | tr -c '0-9\n' ' '); adb shell input tap $((($1+$3)/2)) $((($2+$4)/2)); sleep 1; veces 14 $ABAJO; tecla $A; foto g7-probar 4
adb logcat -d -s BiselSonido:D | grep foco= | cut -c1-160 | tee -a $S/comprobaciones-$PARTE.txt
silencio() { awk -v c="- $1:" 'index($0,c){s=1} s&&/Muted:/{print $2; exit}' /tmp/audio.txt; }
anota "Con el timbre en silencio: sistema mudo $(silencio STREAM_SYSTEM), multimedia mudo $(silencio STREAM_MUSIC)"
U=$(adb shell dumpsys package $P | grep -oE 'appId=[0-9]+|userId=[0-9]+' | head -1 | cut -d= -f2); L=$(grep -E "u/pid:$U/" /tmp/audio.txt | tail -3); echo "$L" | cut -c1-260 | tee -a $S/comprobaciones-$PARTE.txt
echo "$L" | grep -q USAGE_GAME && ! echo "$L" | grep -q ASSISTANCE_SONIFICATION && anota 'Los sonidos salen por el volumen multimedia: BIEN' || anota 'Los sonidos salen por el volumen multimedia: MAL'
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-perfiles-1.txt)"
