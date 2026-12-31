# La página donde se busca una guía, con un juego arriba: en la actividad y con el panel encima de lo que enseña el emulador.
# Que se lea no basta: uiautomator ve el texto aunque no se dibuje. Se mira también que la foto salga clara, como la página.
rm -rf /tmp/guias; mkdir -p /tmp/guias; python3 - <<'PY'
v='<meta name=viewport content="width=device-width"><style>body{background:#fff;color:#000}</style>'
open('/tmp/guias/lista.html','w').write(v+'<title>Guides - GameFAQs</title><h1>Guides</h1><p><a href="guia.html">Guide and Walkthrough</a></p><p><a href="lenta.html">Lenta</a></p><p><a href="vacia.html">Hueca</a></p>')
open('/tmp/guias/guia.html','w').write(v+'<title>Walkthrough - GameFAQs</title><button>BOOKMARK</button><div id=faqtext><pre>'+'CASE 1: press the witness on every statement.\n'*200+'</pre></div>')
# Una página que tiene título y no enseña nada hasta pasados unos segundos, y otra que nunca enseña nada.
t='<title>Game Search - GameFAQs</title>'
open('/tmp/guias/lenta.html','w').write(v+t+'<div id=x style="visibility:hidden"><h1>Llega tarde</h1></div><script>setTimeout(()=>x.style.visibility="",15000)</script>')
open('/tmp/guias/vacia.html','w').write(v+t+'<div></div>')
PY
(cd /tmp/guias && exec timeout 1500 python3 -m http.server 8097 </dev/null >/dev/null 2>&1 &)
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4
adb shell setprop log.tag.BiselWeb DEBUG; sin_asistente; sleep 12
D=$(adb shell dumpsys display | grep -oE 'mDisplayId=[0-9]+' | cut -d= -f2 | sort -n | tail -1); anota "Pantalla de abajo: $D"
lee() { adb shell rm -f /sdcard/v.xml; adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1; adb shell cat /sdcard/v.xml 2>/dev/null | tr '>' '\n' > /tmp/v.txt; }
hay() { grep -qE "(text|content-desc)=\"$1" /tmp/v.txt; }
sale() { for _ in 1 2 3 4 5; do lee; hay "$2" && { anota "$1: BIEN"; return; }; sleep 1.5; done; anota "$1: MAL (no se lee «$2»)"; grep -oE '(text|content-desc)="[^"]+"' /tmp/v.txt | head -15 | tee -a $S/comprobaciones-$PARTE.txt; }
toca() { lee; local L; L=$(grep -E "(text|content-desc)=\"$1" /tmp/v.txt | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | head -1); [ -n "$L" ] || { anota "No se ve $1: MAL"; return 1; }; set -- $(echo "$L" | tr -c '0-9\n' ' '); adb shell input -d $D tap $((($1+$3)/2)) $((($2+$4)/2)); sleep 1.5; }
sobre() { adb shell dumpsys window windows | tr -d '\r' | grep -cE "Window #.* $1\}"; }
# La pantalla de abajo sale en la foto arriba a la izquierda, a la mitad.
clara() { foto "$2" 1; local M; M=$(python3 -c "import cv2; print(int(cv2.imread('$S/$2.png')[150:400,60:560].mean()))"); [ "$M" -gt 120 ] && anota "$1: BIEN ($M)" || anota "$1: MAL (claridad $M)"; }
jugar_uno() { inicio; sleep 1; tecla $A; sleep 1; tecla $A; sleep 1; tecla $A; sleep 9; }
buscar() {
  adb shell input -d $D tap 1200 130; sleep 1.5
  for _ in $(seq 1 8); do lee; hay 'Manual y guías' && break; adb shell input -d $D swipe 600 900 600 600 300; sleep 1; done
  toca 'Manual y guías'; toca 'Buscar guías'; sleep 4; sale "$1: llega la página" 'Guide and Walkthrough'; clara "$1: se ve la página" "$2-lista"
  adb shell dumpsys activity top > $S/vistas-$2.txt; adb shell dumpsys window windows | grep -E 'Window #|mDisplayId=|isVisible=|mAttrs' | head -80 > $S/ventanas-$2.txt
  toca 'Guide and Walkthrough'; sleep 3; sale "$1: se abre la guía" 'Leer solo el texto'; clara "$1: se ve la guía" "$2-guia"
}
jugar_uno; buscar 'Sin nada encima' w1
adb shell input -d 0 keyevent 4; sleep 4
adb shell settings put global falso_relleno 1; adb shell pm grant $P android.permission.DUMP; adb shell appops set --uid $P SYSTEM_ALERT_WINDOW allow; adb shell am force-stop dev.nxnative.android.peanuts
jugar_uno; adb shell input -d $D tap 1200 540; sleep 2; [ "$(sobre 'Panel de Bisel')" = 1 ] && anota 'El panel, encima: BIEN' || anota 'El panel, encima: MAL'
buscar 'Con el panel encima' w2
toca 'Leer solo el texto'; sleep 2; sale 'Se lee el texto' 'CASE 1'; foto w3-texto 1; toca 'Volver'; sleep 2; clara 'Y se vuelve a la página' w4-vuelta
toca 'Volver'; sleep 2; toca 'Lenta'; sleep 1; sale 'Con título y sin nada, sigue cargando' 'Cargando la página'; foto w5-lenta 1; sleep 12; sale 'Al llegar, se enseña' 'Llega tarde'; clara 'Y se ve' w6-llega
toca 'Volver'; sleep 2; toca 'Hueca'; sleep 33; sale 'La que no trae nada se puede repetir' 'Reintentar'; foto w7-vacia 1
adb logcat -d | grep -iE 'BiselWeb|chromium|cr_|WebView' | grep -v 'hay() false' | cut -c1-260 | tail -80 > $S/web-$PARTE.txt
adb shell settings delete global falso_relleno; adb shell settings put global overlay_display_devices none; pkill -f 'http.server 8097'
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-$PARTE-1.txt)"
