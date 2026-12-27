# Lo de la 0.3 que pidió el usuario: descripciones, regiones, mosca, listas en JSON, datos sobre el juego y PC.
adb shell "cd $R/ps2 && touch 'Gran Turismo 4 (Spain).iso' 'Shadow of the Colossus (Europe).iso'; cd $R/gba && touch 'Advance Wars (Europe) (En,Fr,De,Es).gba' 'Golden Sun (Spain).gba'; cd $R/psx && touch 'Metal Gear Solid (Spain) (Disc 1).chd'; cd $R/switch && touch 'Animal Well [010020D01B890000][v0].nsp'"
adb shell appops set --uid $P SYSTEM_ALERT_WINDOW allow; adb shell appops set --uid $P REQUEST_INSTALL_PACKAGES allow
mkdir -p /tmp/web; cat > /tmp/web/apps.json <<'J'
{"apps":[{"id":"org.ppsspp.ppsspp","url":"https://www.ppsspp.org/download/","name":"PPSSPP","overrideSource":"HTML","additionalSettings":"{\"customLinkFilterRegex\":\"/[0-9]+(?:_[0-9]+){1,2}/ppsspp\\\\.apk$\"}"},
{"id":"org.videolan.vlc","url":"https://f-droid.org/packages/org.videolan.vlc","name":"VLC","additionalSettings":"{}"},
{"id":"dev.imranr.obtainium","url":"https://github.com/ImranR98/Obtainium","name":"Obtainium","additionalSettings":"{}"},
{"id":"com.rara","url":"https://www.apkmirror.com/apk/rara","name":"Rara","overrideSource":"APKMirror","additionalSettings":"{}"}]}
J
(cd /tmp/web && exec timeout 900 python3 -m http.server 8099 </dev/null >/dev/null 2>&1 &)
adb shell mkdir -p /sdcard/Download; adb push /tmp/web/apps.json /sdcard/Download/apps.json >/dev/null
adb shell settings put global animator_duration_scale 1
sin_asistente
# La mosca con la búsqueda en marcha
foto n01-mosca .5; tecla $SEL; foto n02-rapido 1; tecla $ABAJO; tecla $A; foto n03-actividad 1.5; tecla $B
abre_ajuste 3; foto n04-datos 1.5; tecla $ABAJO; tecla $A; foto n05-regiones 1.5; tecla $ABAJO $ABAJO $ABAJO; tecla $IZQ; tecla $IZQ; foto n05b-region-movida 1; tecla $B
tecla $ABAJO $ABAJO; tecla $A; foto n06-ficha-datos 1.5; tecla $B
for _ in $(seq 1 40); do adb logcat -d -s Bisel:I | grep -q "datos nuevos\|con datos" && break; sleep 3; done
anota "Búsqueda: $(adb logcat -d -s Bisel:I | grep -E 'datos nuevos' | tail -1 | cut -d: -f4-)"
buscar() { inicio; tecla $R1 $R1 $R1 $R1 $R1; veces 6 $ABAJO; veces 24 $X; escribir "$1"; tecla $START; tecla $A; sleep 1.5; }
buscar 'gran turismo'; foto n10-ficha-gt4 3; tecla $DER $DER; tecla $A; foto n11-info-gt4 3; veces 3 $ABAJO; foto n12-info-abajo 1.5
buscar 'golden sun'; foto n13-ficha-golden 3; buscar 'advance wars'; foto n14-ficha-aw 2; buscar 'metal gear'; foto n15-ficha-mgs 2; buscar 'animal well'; foto n16-ficha-aw 2
adb shell cat /data/data/$P/files/biblioteca/fichas.json | python3 -c "
import json,sys
for k,v in json.load(sys.stdin).items():
    if any(x in k.lower() for x in ('turismo','colossus','wars','golden','metal','well')): print(k.split('/')[-1][:46],'|',v.get('a'),v.get('sl'),v.get('e'),v.get('ed'),v.get('g'),v.get('j'),v.get('sa'),v.get('x'),'|',v.get('c'),'|',(v.get('r') or '-')[:110].replace(chr(10),' '),'|',(v.get('p') or '-').split('/')[-1][:50])
" | while read -r l; do anota "$l"; done
# Lista de apps en JSON: archivo y dirección
abre_ajuste 6; foto n20-apps 1.5; tecla $ABAJO $ABAJO; tecla $A; foto n21-lista 1.5; tecla $A; foto n22-explorar 1.5; tecla $ABAJO; tecla $A; foto n23-descargas 1.5; tecla $A; foto n24-importada 2; tecla $A; sleep 8; foto n25-lista-puesta 1; tecla $B; foto n26-apps-con-lista 6
abre_ajuste 6; tecla $ABAJO $ABAJO; tecla $A; tecla $ABAJO; tecla $A; escribir 'http://10.0.2.2:8099/apps.json'; tecla $START; for _ in $(seq 1 20); do adb logcat -d -s Bisel:I | grep -q 'Lista leída' && break; sleep 1; done; foto n27-desde-url 3; tecla $A
tecla $ABAJO; tecla $A; sleep 2; anota "Exportadas: $(adb shell cat /sdcard/Bisel/apps.json | python3 -c "import json,sys; a=json.load(sys.stdin)['apps']; print(len(a), [x['id'] for x in a if 'vlc' in x['id'] or 'rara' in x['id']])")"
# PC y PS5
abre_ajuste 8; foto n30-pc 1.5; veces 3 $ABAJO; tecla $A; foto n31-como 1.5; tecla $A; veces 3 $ARRIBA; tecla $A; foto n32-local 1.5; tecla $A; escribir 'hades'; tecla $START; foto n33-steam 5; tecla $A; sleep 4; foto n34-anadido 1
anota "Archivos de PC: $(adb shell ls $R/steam | tr '\n' ' ')"
abre_ajuste 8; tecla $ABAJO; tecla $A; foto n35-streaming 1.5; tecla $B $ABAJO; tecla $A; foto n36-ps5 1.5
# Datos sobre el juego
abre_ajuste 10; tecla $DER; tecla $DER; tecla $DER; foto n40-al-jugar 1.5; tecla $ABAJO; tecla $A; foto n41-que-datos 1.5; veces 2 $DER; foto n42-todo 1; tecla $B
buscar orbita; tecla $START; foto n43-jugando 6; tecla 4; sleep 3
# Con un volcado de verdad de los sensores del Android virtual
adb push /tmp/medir.sh /data/local/tmp/medir.sh >/dev/null; anota "Sensores: $(adb shell sh /data/local/tmp/medir.sh $P | grep -E 'procesador|ocupa|fotogramas' | tr '\n' ';' | cut -c1-200)"
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4; abrir; sleep 3
buscar 'gran turismo'; foto n50-doble-ficha 3; tecla $ABAJO $DER; foto n50b-doble-botones 1; tecla $A; foto n51-doble-info 3
abre_ajuste 3; tecla $A; foto n52-doble-buscando 1.5; inicio; foto n53-doble-inicio 2
buscar orbita; tecla $START; foto n54-doble-jugando 6; adb shell am force-stop org.ppsspp.ppsspp
adb shell settings put global overlay_display_devices none; sleep 2
fallos 1; pkill -f 'http.server 8099'
