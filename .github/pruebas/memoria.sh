# Una partida de 60 MB que no se comprime: subirla sola al volver de jugar y traerla después, con la versión publicada antes y con esta.
source .github/pruebas/entrar.sh
D=/sdcard/PSP/SAVEDATA/ULES00001DATA
anota "Memoria por app: $(adb shell getprop dalvik.vm.heapgrowthlimit) de $(adb shell getprop dalvik.vm.heapsize)"
head -c 60000000 /dev/urandom > /tmp/grande.bin
# Lo más que ha ocupado Bisel mientras se hace algo
vigila() { ( : > /tmp/pss; while [ -f /tmp/vigila ]; do adb shell dumpsys meminfo $P 2>/dev/null | awk '/Dalvik Heap/&&!d{d=$3} /TOTAL PSS:/{t=$3} END{if(t)print d, t}' >> /tmp/pss; sleep .3; done ) & }
maximo() { rm -f /tmp/vigila; wait; anota "$1: montón de Java $(sort -n /tmp/pss | tail -1 | cut -d' ' -f1) KB, PSS $(awk '{print $2}' /tmp/pss | sort -n | tail -1) KB como mucho, $(wc -l < /tmp/pss) muestras"; }
RID=$(api "http://localhost:8080/api/roms?limit=10" | python3 -c "import json,sys; print([r['id'] for r in json.load(sys.stdin)['items'] if r['fs_name']=='Orbita.iso'][0])")
ultima() { api "http://localhost:8080/api/saves?rom_id=$RID" | python3 -c "import json,sys; print(max((s['id'] for s in json.load(sys.stdin) if (s['slot'] or '').startswith('bisel')), default=0))"; }
veces 7 $START; sleep 2; inicio
# La de antes avisa de que hay versión nueva en cuanto puede: se deja salir y se cierra, para que no se lleve ninguna pulsación
for _ in $(seq 1 20); do adb logcat -d -s Bisel:I | grep -q Ofrecida && break; sleep 2; done; sleep 1; tecla $B; inicio
# Partidas automáticas
solas() { adb shell cat /data/data/$P/shared_prefs/bisel.xml | grep -c 'partidasSolas&quot;:true'; }
tecla $L1; veces 7 $ABAJO; tecla $A $DER; foto g-partidas 1; anota "Subir solas: $(solas) (1 es correcto)"; tecla $B; inicio
vuelta() { # quién
  adb push /tmp/grande.bin $D/GRANDE.BIN >/dev/null; adb shell "printf $2 >> $D/GRANDE.BIN"; local antes; antes=$(ultima)
  adb logcat -b crash -c; inicio; sleep 1; [ "$1" = primera ] && { veces 4 $DER; tecla $A; sleep 3; jugar; } || tecla $A
  sleep 4; foto "g-$1-jugando" 1; touch /tmp/vigila; vigila; local t; t=$(date +%s); tecla 4
  for _ in $(seq 1 40); do sleep 2; [ "$(ultima)" != "$antes" ] && break; done
  sleep 2; maximo "$1, subir"; anota "$1: en RomM tras $(($(date +%s)-t)) s: $([ "$(ultima)" != "$antes" ] && echo SÍ || echo NO). Cierres: $(adb logcat -b crash -d | grep -c 'Process: com.bisel')"
  foto "g-$1-subida" 1
  if [ "$(ultima)" != "$antes" ]; then
    api -o /tmp/s.zip "http://localhost:8080/api/saves/$(ultima)/content"
    anota "$1, lo subido es lo mismo: $(python3 -c "
import zipfile,hashlib,sys; z=zipfile.ZipFile('/tmp/s.zip'); n=[x for x in z.namelist() if x.endswith('GRANDE.BIN')][0]; print('BIEN' if z.read(n)==open('/tmp/grande.bin','rb').read()+b'$2' else 'MAL')")"
  fi
}
trae() { # quién
  local h; h=$(adb shell sha1sum $D/GRANDE.BIN | cut -d' ' -f1); adb shell "printf roto > $D/GRANDE.BIN"
  inicio; tecla $ABAJO; veces 4 $DER; tecla $A; sleep 3; tecla $A; sleep 2; tecla $DER $DER $DER; tecla $A; sleep 3; foto "g-$1-pagina" 1; tecla $A; sleep 1; tecla $DER; touch /tmp/vigila; vigila; tecla $A
  for _ in $(seq 1 30); do sleep 2; [ "$(adb shell sha1sum $D/GRANDE.BIN | cut -d' ' -f1)" = "$h" ] && break; done
  sleep 4; maximo "$1, traer"; [ "$(adb shell sha1sum $D/GRANDE.BIN | cut -d' ' -f1)" = "$h" ] && anota "$1, traída igual: BIEN" || anota "$1, traída igual: MAL"; foto "g-$1-traida" 1
  anota "$1, restos: [$(adb shell "ls -A /data/data/$P/files/partidas" 2>/dev/null | tr '\n' ' ')], cierres: $(adb logcat -b crash -d | grep -c 'Process: com.bisel')"; tecla $B $B
}
vuelta primera a; trae primera
adb install -r /tmp/nueva.apk >/dev/null || anota 'No se instala encima'; abrir; sleep 10; esta; tecla $B; inicio; sleep 2
anota "Encima: $(adb shell dumpsys package $P | grep -m1 versionName | tr -s ' ')"
vuelta nueva b; trae nueva
# El servidor deja de contestar a mitad: la partida no se da por subida, y al volver a jugar sale
adb push /tmp/grande.bin $D/GRANDE.BIN >/dev/null; adb shell "printf c >> $D/GRANDE.BIN"; antes=$(ultima); inicio; sleep 1; tecla $A; sleep 4; tecla 4; sleep 1.5; docker stop -t 0 romm >/dev/null; sleep 15; foto g-cortada 1
anota "Con el servidor cortado, restos: [$(adb shell "ls -A /data/data/$P/files/partidas" | tr '\n' ' ')] (vacío es correcto)"
docker start romm >/dev/null; for _ in $(seq 1 60); do curl -sf http://localhost:8080/api/heartbeat >/dev/null && break; sleep 2; done; medio=$(ultima)
inicio; sleep 1; tecla $A; sleep 4; tecla 4; for _ in $(seq 1 40); do sleep 2; [ "$(ultima)" != "$medio" ] && break; done; sleep 2
anota "Antes del corte $antes, tras el corte $medio, al repetir $(ultima) (el último es nuevo)"; foto g-repetida 1
fallos 1
