# Buscar una guía dentro de Bisel, quedarse solo con el texto y volver a ella. Con una pantalla y con dos.
rm -rf /tmp/guias; mkdir -p /tmp/guias; python3 - <<'PY'
p='When the court begins, press the witness on every statement and present the Autopsy\nReport as soon as the hour is mentioned. Nothing bad happens if you save first, so\ntake your time and read each line twice.\n\n'
m='+----------+----------+\n|  Lobby   |  Court   |\n+----------+----------+\n\n'
v='<meta name=viewport content="width=device-width">'
open('/tmp/guias/lista.html','w').write(v+'<title>Guides - GameFAQs</title><h1>Guides</h1><p><a href="guia.html">Guide and Walkthrough</a></p><p><a href="https://gamefaqs.gamespot.com/search?game=phoenix+wright">GameFAQs de verdad</a></p>')
open('/tmp/guias/guia.html','w').write(v+'<title>Guide and Walkthrough - iOS - GameFAQs</title><p>'+'<a href="/x">Menu</a> '*20+'</p><button>BOOKMARK</button><div id=faqtext><pre>'+('CASE 1: THE FIRST TURNABOUT\n===========================\n\n'+p*4+m+p*3)*12+'</pre></div>')
PY
(cd /tmp/guias && exec timeout 1500 python3 -m http.server 8097 </dev/null >/dev/null 2>&1 &)
D=0
lee() { for _ in 1 2 3; do adb shell rm -f /sdcard/v.xml; adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1; adb shell cat /sdcard/v.xml 2>/dev/null | tr '>' '\n' > /tmp/v.txt; [ -s /tmp/v.txt ] && return; sleep 1; done; }
hay() { grep -qE "(text|content-desc)=\"$1" /tmp/v.txt; }
sale() { for _ in 1 2 3 4 5 6; do lee; hay "$2" && { anota "$1: BIEN"; return; }; sleep 1.5; done; anota "$1: MAL (no se lee «$2»)"; grep -oE '(text|content-desc)="[^"]+"' /tmp/v.txt | head -15 | tee -a $S/comprobaciones-$PARTE.txt; }
toca() { lee; local L; L=$(grep -E "(text|content-desc)=\"$1" /tmp/v.txt | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | head -1); [ -n "$L" ] || { anota "No se ve $1: MAL"; return 1; }; set -- $(echo "$L" | tr -c '0-9\n' ' '); adb shell input -d $D tap $((($1+$3)/2)) $((($2+$4)/2)); sleep 1.5; }
guardadas() { adb shell "find /sdcard/Bisel -name '*.txt' -path '*manuals*'"; }

adb shell setprop log.tag.BiselWeb DEBUG; sin_asistente; sleep 6; inicio; sleep 2; tecla $A; sleep 2; tecla $Y; sleep 2
for _ in $(seq 1 25); do lee; hay 'Manual y guías' && break; tecla $ABAJO $ABAJO; done
toca 'Manual y guías'; foto u01-lista 1; toca 'Buscar guías'; sleep 5; foto u02-pagina 1; sale 'La lista de guías, dentro de Bisel' 'Guide and Walkthrough'
tecla $ABAJO; foto u03-elegida 1; tecla $A; sleep 4; lee; hay 'BOOKMARK' && anota 'Se abre con el mando: BIEN' || { anota 'Se abre con el mando: MAL'; toca 'Guide and Walkthrough'; sleep 4; }; foto u04-guia 1; sale 'Se ofrece leer solo el texto' 'Leer solo el texto'
tecla $X; sleep 3; foto u05-texto 1; sale 'Se ve el texto' 'CASE 1'; hay 'BOOKMARK' && anota 'Sin lo de alrededor: MAL' || anota 'Sin lo de alrededor: BIEN'
anota "Guardada: $(guardadas)"; [ -n "$(guardadas)" ] && anota 'Se guarda con el juego: BIEN' || anota 'Se guarda con el juego: MAL'
tecla $R1; tecla $R1; sleep 1; foto u06-pagina3 1; sale 'L1 y R1 pasan de página' '3 de'
tecla $B; sleep 2; foto u07-vuelta 1; sale 'B vuelve a la página' 'Leer solo el texto'
tecla $B; sleep 2; sale 'B vuelve a la búsqueda' 'GameFAQs de verdad'
tecla $ABAJO; tecla $ABAJO; foto u13-segunda 1; tecla $A; sleep 15; lee; hay 'Guides - GameFAQs' && { anota 'Se llega al segundo enlace: MAL'; toca 'GameFAQs de verdad'; sleep 15; lee; } || anota 'Se llega al segundo enlace: BIEN'; foto u08-gamefaqs 1; anota "GameFAQs de verdad: $(grep -oE '(text|content-desc)="[^"]+"' /tmp/v.txt | head -12 | tr '\n' ' ' | cut -c1-600)"
adb shell am force-stop $P; abrir; sleep 6; esta

# Con un juego arriba, todo abajo y solo con el dedo.
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 6; inicio; sleep 3; tecla $A; sleep 2; tecla $A; sleep 2; tecla $A; sleep 8; foto u09-jugando 1
D=$(adb shell dumpsys display | grep -oE 'mDisplayId=[0-9]+' | cut -d= -f2 | sort -n | tail -1); anota "Pantalla de abajo: $D"
adb shell input -d $D tap 1200 130; sleep 1.5
for _ in $(seq 1 8); do lee; hay 'Manual y guías' && break; adb shell input -d $D swipe 600 900 600 600 300; sleep 1; done
toca 'Manual y guías'; sale 'Con una sola guía sale la lista' 'Buscar guías'; hay 'Guide and Walkthrough' && anota 'La guardada sigue ahí: BIEN' || anota 'La guardada sigue ahí: MAL'; foto u10-abajo-lista 1
toca 'Guide and Walkthrough'; sleep 2; foto u11-abajo-texto 1; sale 'Sigue por donde iba' '3 de'
adb shell input -d $D swipe 600 800 600 300 400; sleep 1; toca 'R2'; foto u12-abajo-grande 1
toca 'Volver'; sale 'Se vuelve con el dedo' 'Buscar guías'
adb logcat -d | grep BiselWeb | cut -c1-260 | grep -v 'hay() false' | tail -60 | tee $S/web-guias.txt
adb shell dumpsys activity exit-info $P | grep -E 'timestamp|reason|description|importance' | cut -c1-220 | tee $S/salidas-guias.txt; adb logcat -d | grep -E 'ANR in|ActivityManager: Killing.*bisel|lowmemorykiller|WebViewUpdate' | cut -c1-260 | tail -20 | tee -a $S/salidas-guias.txt
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-$PARTE-1.txt)"
adb shell settings put global overlay_display_devices none; sleep 4

# Una vez Bisel se reinició al abrir la web recién instalado. Se repite desde cero y, si pasa, se apunta quién lo cerró.
D=0; bien=0; vueltas=8
for n in $(seq 1 $vueltas); do
  sin_asistente; sleep 5; inicio; sleep 2; tecla $A; sleep 2; tecla $Y; sleep 2; for _ in $(seq 1 25); do lee; hay 'Manual y guías' && break; tecla $ABAJO $ABAJO; done
  toca 'Manual y guías'; antes=$(adb shell pidof $P); toca 'Buscar guías'; sleep 5; lee
  if [ "$(adb shell pidof $P)" = "$antes" ] && hay 'Guide and Walkthrough'; then bien=$((bien+1)); else
    foto r$n-abrir 1; anota "Vuelta $n: antes $antes, ahora $(adb shell pidof $P)"; adb shell dumpsys activity exit-info $P | grep -E 'timestamp|reason|description' | head -6
    adb logcat -d | grep -E "Killing|has died|ANR|Fatal signal|FATAL|WebView|chromium|Force" | tail -40 | cut -c1-260
  fi
done
[ $bien = $vueltas ] && anota "La web se abre $bien de $vueltas veces recién instalado: BIEN" || anota "La web se abre $bien de $vueltas veces recién instalado: MAL"
pkill -f 'http.server 8097'
