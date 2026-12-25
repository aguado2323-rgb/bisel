# Logo y encuadre sobre el arte, iconos de consola en las listas, columnas legibles y valores con el dedo.
python3 - <<'PY'
import cv2,numpy as np
def h(n,x,c):
    i=np.zeros((620,1920,3),np.uint8); cv2.ellipse(i,(x,330),(120,220),0,0,360,c,-1); cv2.circle(i,(x-40,250),24,(0,0,0),-1); cv2.circle(i,(x+40,250),24,(0,0,0),-1); cv2.imwrite(f'/tmp/{n}.png',cv2.GaussianBlur(i,(0,0),2))
h('der',1450,(120,230,150)); h('izq',420,(80,120,240))
PY
adb shell "cd $R/psx && touch 'Aaa derecha.chd' 'Aab izquierda.chd'"; adb shell mkdir -p $M/psx/fanart
adb push /tmp/der.png "$M/psx/fanart/Aaa derecha.png" >/dev/null; adb push /tmp/izq.png "$M/psx/fanart/Aab izquierda.png" >/dev/null
sin_asistente; sleep 5
toca() { # descripción, cuál
  adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; local p=$(adb shell cat /sdcard/u.xml | python3 -c "
import re,sys
b=[m.group(1) for n in re.findall(r'<node[^>]*>',sys.stdin.read()) if 'content-desc=\"$1\"' in n for m in [re.search(r'bounds=\"([^\"]*)\"',n)]]
x=list(map(int,re.findall(r'\d+',b[$2]))); print((x[0]+x[2])//2,(x[1]+x[3])//2)"); adb shell input tap $p; sleep .6; }
abre_ajuste 0; veces 3 $ABAJO; tecla $A; toca Menos 0; toca Menos 0; toca Menos 0; foto l01-letra-menos 1; for n in 1 2 3 4 5 6 7 8 9 10; do toca Más 0; done; foto l02-letra-tope 1; tecla $A; foto l03-letra-vuelta 1; veces 4 $DER
a_ps1() { inicio; tecla $ABAJO $ABAJO $ABAJO; tecla $A; }
tema() { abre_ajuste 0; tecla $1; }
tema $DER; inicio; foto l10-vitrina-consola 2; tecla $DER; foto l11-vitrina-otra 2
tema $DER; inicio; foto l12-cartel-consolas 2; tecla $ABAJO $ABAJO $ABAJO; foto l12b-cartel-ps1 2; tecla $A; foto l13-cartel-derecha 3; tecla $ABAJO; foto l14-cartel-izquierda 3
abre_ajuste 0; veces 7 $ABAJO; tecla $A; foto l15-pagina-titulo 1.5; tecla $ABAJO $ABAJO; veces 4 $DER; tecla $ABAJO; tecla $A; foto l16-placa 1.5
for n in 2 4; do abre_ajuste 1; sleep 1; veces 2 $ABAJO; tecla $DER $DER; veces 2 $ABAJO; tecla $DER $DER; inicio; foto l17-cartel-$n-consolas 2; tecla $ABAJO; tecla $A; foto l18-cartel-$n 2; done
abre_ajuste 1; veces 2 $ABAJO; tecla $IZQ $IZQ $IZQ $IZQ; veces 2 $ABAJO; tecla $IZQ $IZQ $IZQ $IZQ
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4; abrir; sleep 3
inicio; foto l20-doble-cartel 2; tecla $ABAJO $ABAJO $ABAJO; foto l21-doble-ps1 2; tecla $A; foto l22-doble-derecha 3; tecla $ABAJO; foto l23-doble-izquierda 3
pagina() { abre_ajuste 0; veces 7 $ABAJO; tecla $A; sleep 1.5; }
pagina; veces 3 $ABAJO; tecla $A; sleep 1; n=0
for s in centro abajo abaizq abader izq der arr arrizq arrder; do pagina; veces 4 $ARRIBA; tecla $ABAJO; tecla $DER; inicio; sleep 1; tecla $A; foto l3$n-$s 2.5; n=$((n+1)); done
abre_ajuste 0; tecla $IZQ; inicio; foto l40-doble-vitrina 2; abre_ajuste 0; tecla $IZQ; inicio; foto l41-doble-escaparate 2
adb shell settings put global overlay_display_devices none; fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-logo-1.txt)"
