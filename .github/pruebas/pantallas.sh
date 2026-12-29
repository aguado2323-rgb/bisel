# Cambiar las pantallas de sitio sin perder lo que se estaba haciendo: con Select, con R3 y al quitar la segunda.
# La segunda pantalla se dibuja como una ventana sobre la primera, así que cada foto lleva los dos paneles.
F=/data/data/$P/shared_prefs/bisel.xml; R3=107
vale() { adb shell cat $F | python3 -c "
import html,json,re,sys
a=json.loads(html.unescape(re.search(r'name=\"ajustes\">(.*?)</string>', sys.stdin.read(), re.S).group(1)))
print($1)"; }
pon() {
  sleep 1; adb shell cat $F > /tmp/a.xml
  python3 - "$1" <<'PY'
import json, sys, xml.etree.ElementTree as E
t = E.parse('/tmp/a.xml'); r = t.getroot(); n = next(x for x in r if x.get('name') == 'ajustes')
n.text = json.dumps({**json.loads(n.text), **json.loads(sys.argv[1])}, ensure_ascii=False); t.write('/tmp/a.xml', encoding='utf-8', xml_declaration=True)
PY
  adb push /tmp/a.xml /data/local/tmp/a.xml >/dev/null; adb shell "cat /data/local/tmp/a.xml > $F"; adb shell am force-stop $P; sleep 2; abrir; sleep 5; inicio; sleep 1
}
# Lo que hay en la principal: textos, sitio y elegido, sin la hora ni la batería ni los avisos que pasan
mira() { # archivo
  adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1; adb shell cat /sdcard/v.xml | tr '>' '\n' | grep "$P" | python3 -c '
import re,sys
for l in sys.stdin:
    c = dict(re.findall(r"(text|content-desc|selected|focused|bounds)=\"([^\"]*)\"", l)); t = c.get("text") or c.get("content-desc")
    y = int(re.findall(r"\d+", c.get("bounds", "[0,0]"))[1])
    if t and 110 < y < 900 and not re.fullmatch(r"\d+:\d+|\d+ ?%", t): print(t, c.get("selected"), c.get("focused"), c.get("bounds"), sep=" | ")' > /tmp/m-$1.txt; }
igual() { # qué, uno, otro
  if [ -s /tmp/m-$2.txt ] && cmp -s /tmp/m-$2.txt /tmp/m-$3.txt; then anota "$1: BIEN"; else anota "$1: MAL"; diff /tmp/m-$2.txt /tmp/m-$3.txt | head -12 >> $S/comprobaciones-pantallas.txt; fi; }
sale() { grep -q "$2" /tmp/m-$3.txt && anota "$1: BIEN" || anota "$1: MAL (no se lee «$2»)"; }
lado() { vale "a.get('intercambiar', False)"; }
quieto() { [ "$2" = "$(lado)" ] && anota "$1 no cambia las pantallas: BIEN" || anota "$1 no cambia las pantallas: MAL"; }
doble() { adb shell settings put global overlay_display_devices "${1:-1240x1080/320}"; sleep 4; }

# El árbol sale de la pantalla que manda, y esa es la que se toca: la principal mide 1920
cual() { grep -q 'bounds="\[0,0\]\[1920' <(adb shell cat /sdcard/v.xml) && echo 0 || adb shell dumpsys display | grep -oE 'mDisplayId=[0-9]+' | cut -d= -f2 | sort -n | tail -1; }
# Bisel guarda sus primeros ajustes al acabar de leer la biblioteca: escribir antes los perdería.
sin_asistente; sleep 15; doble; pon '{"ritmo":"NINGUNO","favoritos":["ps2:Nudo.iso","ps2:Marea baja (Spain).chd","ps2:Salitre.iso","ps2:Plaza Mayor.iso"]}'
recorrido() { # nombre, aceptar, volver
  A=$2; ps2; sleep 2; tecla $R2 $R2 $R2; sleep 1; tecla $DER $DER; sleep 2; foto p-$1-1lista 1; mira lista
  tecla $2; sleep 2; foto p-$1-2ficha 1; mira ficha; local l=$(lado)
  tecla $SEL; sleep 2; foto p-$1-3cambiadas 1; mira cambiadas; [ "$l" != "$(lado)" ] && anota "$1, Select cambia las pantallas: BIEN" || anota "$1, Select cambia las pantallas: MAL"
  tecla $R3; sleep 2; foto p-$1-4devueltas 1; mira devueltas; igual "$1, la ficha es la misma al volver con R3" ficha devueltas
  tecla $3; sleep 2; foto p-$1-5lista 1; mira lista2; igual "$1, filtro, fila y juego al volver a la lista" lista lista2
}
# Con favoritos, las consolas son la segunda fila. Una pulsación se puede perder: se avanza hasta que la grande dice la que toca.
hasta() { local i t; for i in $(seq 0 8); do sleep 1.5; t=$(adb exec-out uiautomator dump /dev/tty 2>/dev/null); echo "$t" | grep -qE "(text|content-desc)=\"($1)[^\"]*\"" && return 0; tecla $DER; done; anota "MAL: no se llega a $1"; echo "$t" | grep -oE 'text="[^"]+"' | head -12; return 1; }
ps2() { inicio; tecla $ABAJO; hasta 'PlayStation 2|PS2'; tecla $A; }
# En la pequeña las consolas van en rejilla de a cuatro: PSP es la primera de la segunda fila
psp() { inicio; tecla $ABAJO; foto p-consolas 1; tecla $ABAJO; hasta 'PlayStation Portable|PSP'; tecla $A; }
recorrido normal $A $B
pon '{"botonesCambiados":true}'; recorrido invertidos 97 96; A=96; pon '{"botonesCambiados":false}'

# Una pregunta delante: ni Select ni R3 tocan lo de detrás
ps2; sleep 2; tecla $Y; sleep 1; foto p-opciones 1; tecla $B
l=$(lado); tecla $START; sleep 1; foto p-menu 1; tecla $R3; sleep 2; foto p-menu-r3 1; [ "$l" != "$(lado)" ] && anota 'Con el menú rápido, R3 lo cierra y cambia: BIEN' || anota 'Con el menú rápido, R3 lo cierra y cambia: MAL'; tecla $B; tecla $R3; sleep 1
# Escribiendo una dirección o una contraseña
abre_ajuste 7; foto p-ajuste7 1; inicio; tecla $L1; tecla $PAG $PAG $PAG; adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1
toca() { adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1
  local L; L=$(adb shell cat /sdcard/v.xml | tr '>' '\n' | grep "$P" | grep -iE "text=\"$1\"" | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | head -1)
  [ -n "$L" ] || { anota "No se ve: $1"; return 1; }; set -- $(echo "$L" | tr -c '0-9\n' ' '); adb shell input -d $(cual) tap $((($1+$3)/2)) $((($2+$4)/2)); sleep 1; }
abre_ajuste 4; toca 'Copiar de una carpeta de red'; sleep 2; escribir '10.0.2.2/juegos'; foto p-escribir 1; mira escribir; l=$(lado); tecla $R3; tecla $SEL; sleep 1; quieto 'Escribiendo' "$l"; mira escribir2; igual 'Lo escrito sigue ahí' escribir escribir2; tecla $B

# Jugando: el panel de la otra pantalla, y ni R3 ni Select cierran el juego
pon '{"ritmo":"NORMAL"}'; psp; foto p-psp 2; l=$(lado); jugar; tecla $R3; sleep 6; foto p-jugando 1; quieto 'Abriendo un juego, R3' "$l"
anota "Juego en marcha: $(adb shell pidof org.ppsspp.ppsspp | wc -w) (1 es correcto)"
D2=$(adb shell dumpsys display | grep -oE 'mDisplayId=[0-9]+' | cut -d= -f2 | sort -n | tail -1); adb shell input -d $D2 keyevent $SEL; sleep 2; adb shell input -d $D2 keyevent $R3; sleep 3; foto p-jugando-r3 1
quieto 'Jugando' "$l"; anota "El juego sigue tras Select y R3 en el panel: $(adb shell pidof org.ppsspp.ppsspp | wc -w) (1 es correcto)"
# Se va la segunda pantalla con el juego abierto, y al volver manda una sola
adb shell settings put global overlay_display_devices none; sleep 4; foto p-sin-segunda-jugando 1; anota "El juego sigue sin la segunda pantalla: $(adb shell pidof org.ppsspp.ppsspp | wc -w) (1 es correcto)"
adb shell input -d 0 keyevent 4; sleep 4; foto p-vuelta 1
doble
# La misma secuencia grabada con los dos paneles a la vista: lista, ficha, Select, R3, volver y jugar con dos toques seguidos
adb shell am force-stop org.ppsspp.ppsspp; adb shell input -d 0 keyevent 4; sleep 4; abrir; sleep 2; psp; sleep 2
adb shell screenrecord --bit-rate 4000000 --time-limit 40 /sdcard/p-video.mp4 & V=$!
sleep 2; tecla $A; sleep 2; tecla $SEL; sleep 3; tecla $R3; sleep 3; tecla $B; sleep 2; tecla $A; sleep 2
# El mismo juego de antes: con otro, Bisel pregunta si se cierra el que estaba abierto, y las A de más contestan que no.
foto p-video-ficha 1; adb logcat -c; adb shell input keyevent $A $A $A; sleep 8; foto p-video-jugando 1
n=$(adb logcat -d | grep -c 'START u0.*org.ppsspp'); [ "$n" = 1 ] && anota 'Tres A seguidas en la ficha, un solo lanzamiento: BIEN' || anota "Tres A seguidas en la ficha, un solo lanzamiento: MAL ($n)"
adb shell input -d 0 keyevent 4; sleep 4; wait $V; adb pull /sdcard/p-video.mp4 $S/p-video.mp4 >/dev/null; anota "Vídeo: $(stat -c %s $S/p-video.mp4) bytes"

# Se va la segunda con las pantallas cambiadas y una ficha abierta: todo queda en la que hay
doble; abrir; sleep 3; ps2; sleep 2; tecla $DER; tecla $A; sleep 2; tecla $SEL; sleep 2; foto p-antes-de-quitar 1
adb shell settings put global overlay_display_devices none; sleep 4; foto p-una 1; mira una; sale 'Con una pantalla, la ficha sigue' 'Jugar\|Emulador\|emulador\|Instalar' una
l=$(lado); tecla $SEL; sleep 1; foto p-una-select 1; quieto 'Con una pantalla, Select' "$l"; mira una2; tecla $R3; tecla 106; sleep 1; mira una3; igual 'Con una pantalla, apretar los sticks no elige nada' una2 una3; tecla $B $B; tecla $L1; sleep 1; foto p-una-ajustes 1
# El asistente no cambia nada de sitio
doble; adb shell am force-stop $P; adb shell pm clear $P >/dev/null; adb shell appops set --uid $P MANAGE_EXTERNAL_STORAGE allow; abrir; sleep 5; foto p-asistente 1; mira a1; tecla $R3; tecla $SEL; sleep 1; mira a2; foto p-asistente-r3 1; igual 'En el asistente, R3 y Select no hacen nada' a1 a2
adb shell settings put global overlay_display_devices none; sleep 2
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-pantallas-1.txt)"
