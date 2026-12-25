# El hero de cada juego: que sea el suyo y no una captura, también en los que venían mal de antes.
adb shell "cd $R/ps2 && touch 'Psychonauts.iso' 'Okami (Europe).iso'; cd $R/gba && touch 'Advance Wars (USA).gba'; cd $R/ps3 && touch 'Bastion.iso'"
source .github/pruebas/entrar.sh; veces 5 $START; sleep 4
fichas() { adb shell cat /data/data/$P/files/biblioteca/fichas.json | python3 -c "
import json,sys
for k,v in json.load(sys.stdin).items():
    if any(x in k for x in ('Psycho','Okami','Advance','Bastion','Portal')): print('$1', k,'| hero:',(v.get('f') or '-')[-60:],'| captura:',(v.get('cp') or '-')[-60:],'| v',v.get('v'))" | while read -r l; do anota "$l"; done; }
buscar() { inicio; tecla $R1 $R1 $R1 $R1 $R1; veces 6 $ABAJO; veces 24 $X; escribir "$1"; tecla $START; tecla $A; sleep 1.5; }
for _ in $(seq 1 50); do adb logcat -d -s Bisel:I | grep -q "datos nuevos\|con datos" && break; sleep 3; done; sleep 10
fichas nueva; buscar psychonauts; foto r01-psychonauts 3; buscar okami; foto r02-okami-sin-hero 3; buscar 'advance wars'; foto r03-aw-sin-hero 2
buscar 'portal 2'; sleep 8; foto r04-portal-solo-en-romm 2; fichas remoto
abre_ajuste 0; veces 6 $ABAJO; tecla $A; foto r05-ajuste 1.5; veces 2 $ABAJO; foto r05b-ajuste 1
# Una ficha de antes, con una captura en el sitio del hero
adb shell am force-stop $P; sleep 1
python3 -c "
import cv2,numpy as np; i=np.full((448,640,3),(30,30,200),np.uint8); cv2.putText(i,'CAPTURA',(120,240),0,3,(255,255,255),8); cv2.imwrite('/tmp/vieja.png',i)"
D=/data/data/$P/files/biblioteca; adb shell "rm -f /sdcard/Bisel/media/ps2/fanart/Psychonauts.*"; adb push /tmp/vieja.png /sdcard/Bisel/media/ps2/fanart/Psychonauts.png >/dev/null
adb shell cat $D/fichas.json > /tmp/f.json; python3 -c "
import json; m=json.load(open('/tmp/f.json'))
for k,v in m.items(): v.pop('v',None)
k=[k for k in m if 'Psycho' in k][0]; m[k]['f']='/storage/emulated/0/Bisel/media/ps2/fanart/Psychonauts.png'; m[k].pop('cp',None)
json.dump(m,open('/tmp/f2.json','w'))"
adb push /tmp/f2.json /data/local/tmp/f2.json >/dev/null; adb shell "cat /data/local/tmp/f2.json > $D/fichas.json"
# Al ser la pantalla de inicio, Android la reabre en cuanto se cierra: se cierra otra vez para que lea la ficha nueva.
fichas antes; adb shell am force-stop $P; sleep 1; abrir; sleep 45; fichas despues; anota "Carpetas: $(adb shell ls /sdcard/Bisel/media/ps2/fanart /sdcard/Bisel/media/ps2/screenshots | tr '\n' ' ')"
buscar psychonauts; foto r06-psychonauts-arreglado 3
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-heros-1.txt)"
