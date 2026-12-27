# Cien juegos recorridos con la cruceta, tres veces, en la versión de antes y en esta, en el mismo Android. Después, los ajustes nuevos.
# El Android virtual dibuja con el procesador: sirve para comparar una versión con otra, no como lo que hará una consola.
eval "$(sed -n '/^F=/p; /^pon()/,/^}/p' .github/pruebas/diseno.sh)"
for x in animator_duration_scale window_animation_scale transition_animation_scale; do adb shell settings put global $x 1; done
adb shell "cd $R/gba && for i in \$(seq 100 199); do touch \"Inventado \$i (Spain).gba\"; done"
recorre() { # quién, vez. Android guarda los últimos 120 fotogramas: se leen cada pocos pasos.
  local f=/tmp/fluidez/$1/$2.txt; mkdir -p "$(dirname "$f")"; : > "$f"
  adb shell dumpsys gfxinfo $P reset >/dev/null
  # En la cuadrícula, derecha se para al final de la fila: se baja en zigzag y se vuelve a subir.
  for y in $ABAJO $ABAJO $ABAJO $ABAJO $ABAJO $ARRIBA $ARRIBA $ARRIBA $ARRIBA $ARRIBA; do adb shell input keyevent $DER $DER $y $IZQ $IZQ $y $DER $y $IZQ $y; adb shell dumpsys gfxinfo $P framestats >> "$f"; done
}
mide() { # versión
  sin_asistente; tecla $B; inicio; sleep 20
  # GBA es la octava consola.
  inicio; veces 7 $DER; tecla $A; sleep 4; foto "f-$1-lista" 1
  recorre "$1" calienta; rm -f /tmp/fluidez/$1/calienta.txt
  for n in 1 2 3; do recorre "$1" $n; done; foto "f-$1-final" 1
  anota "$1: memoria $(adb shell dumpsys meminfo $P | awk '/TOTAL PSS:/{print $3}') KB"
}
adb uninstall $P >/dev/null; adb install /tmp/antes/app/build/outputs/apk/pruebas/*.apk >/dev/null || anota 'No se instala la de antes'
mide antes
adb install -r /tmp/nueva.apk >/dev/null || anota 'No se instala encima'; mide ahora
anota "$(python3 herramientas/fluidez.py /tmp/fluidez/antes /tmp/fluidez/ahora 2>&1)"
# La página nueva y cada perfil. La vibración empieza quitada y ninguno la enciende.
adb shell setprop log.tag.BiselSonido DEBUG
abre_ajuste 0; sleep 1
adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1; L=$(adb shell cat /sdcard/v.xml | tr '>' '\n' | grep "$P" | grep 'text="Movimiento, sonido y vibración"' | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | head -1)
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
adb shell "rm -f $R/gba/Inventado*"; fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-fluidez-1.txt)"
