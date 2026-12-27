# Desde la versión de «antes» hasta esta, una publicación detrás de otra y sin borrar nada, con cuenta de RomM, partida, mil juegos jugados y todos los ajustes cambiados.
# Después, en otra instalación limpia de la de «antes», el salto directo a esta.
source .github/pruebas/ajustes.sh
v() { adb shell dumpsys package $P | grep -m1 versionName | tr -d ' \r' | cut -d= -f2; }
# Lo que no puede cambiar: juegos, cuentas, partidas guardadas, partida de la consola y pantalla de inicio.
inventario() {
  adb exec-out cat /data/data/$P/files/biblioteca/juegos.json > /tmp/j.json
  python3 -c "
import json,re
t=open('/tmp/j.json').read(); print('juegos', *sorted(set(re.findall(r'\"((?:switch|ps2|ps3|psx|psp|3ds|nds|gba):[^\"]+)\"', t))), sep='\n')"
  echo "cuentas $(adb exec-out cat /data/data/$P/shared_prefs/secretos.xml | sha1sum)"
  echo "copias $(adb shell 'cd /sdcard/Bisel/partidas && find . -type f | sort | xargs -d "\n" sha1sum' | sha1sum)"
  echo "partida $(adb shell sha1sum /sdcard/PSP/SAVEDATA/ULES00001DATA/DATA.BIN)"
  echo "inicio $(adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tail -1)"
}
prepara() { # quién: una instalación de la de antes, usada
  adb uninstall $P >/dev/null; adb install /tmp/cadena/$PRIMERA.apk >/dev/null || anota "MAL: no se instala la $PRIMERA"
  source .github/pruebas/entrar.sh; veces 7 $START; sleep 2; inicio
  adb shell cmd package set-home-activity $P/com.bisel.launcher.PrincipalActivity >/dev/null
  for _ in $(seq 1 20); do adb logcat -d -s Bisel:I | grep -q Ofrecida && break; sleep 2; done; sleep 1; tecla $B; inicio
  tecla $L1; veces 7 $ABAJO; tecla $A $DER; tecla $B; inicio; veces 4 $DER; tecla $A; sleep 3; jugar; sleep 6; tecla 4; sleep 8
  muestra; inventario > /tmp/i1.txt; anota "$1, $(v): $(grep -c : /tmp/i1.txt) juegos, $(grep -c romm /tmp/i1.txt) de RomM, copias: $(adb shell ls /sdcard/Bisel/partidas/psp/Orbita/ppsspp | wc -l), $(tail -1 /tmp/i1.txt)"
}
pasa() { # quién, versión
  adb install -r /tmp/cadena/$2.apk >/dev/null || anota "$1: MAL, la $2 no se instala encima"
  abrir; sleep 8; tecla $B; inicio; sleep 3; inventario > /tmp/i2.txt
  diff /tmp/i1.txt /tmp/i2.txt > /tmp/di.txt && [ "$(grep -c : /tmp/i2.txt)" -gt 10 ] && anota "$1 a $(v), juegos, cuentas, partidas e inicio: BIEN" || anota "$1 a $(v), juegos, cuentas, partidas e inicio: MAL $(head -6 /tmp/di.txt | cut -c1-120 | tr '\n' ' ')"
  sigue_todo "$1 a $(v), ajustes y tiempos"; foto "k-$1-$2" 1
}
juega() { # quién: que la cuenta y las partidas siguen valiendo de verdad
  api() { curl -s -u admin:Bisel-1234 -H 'Content-Type: application/json' "$@"; }
  local rid antes; rid=$(api "http://localhost:8080/api/roms?limit=10" | python3 -c "import json,sys; print([r['id'] for r in json.load(sys.stdin)['items'] if r['fs_name']=='Orbita.iso'][0])")
  ult() { api "http://localhost:8080/api/saves?rom_id=$rid" | python3 -c "import json,sys; print(max((s['id'] for s in json.load(sys.stdin) if (s['slot'] or '').startswith('bisel')), default=0))"; }
  antes=$(ult); adb shell "printf $2 > /sdcard/PSP/SAVEDATA/ULES00001DATA/DATA.BIN"
  pon '{"tema":"ESCAPARATE"}' 0; abrir; sleep 3; inicio; tecla $A; sleep 2; foto "k-$1-ficha" 1; jugar; sleep 6; tecla 4
  for _ in $(seq 1 20); do sleep 2; [ "$(ult)" != "$antes" ] && break; done; [ "$(ult)" != "$antes" ] && anota "$1, la partida nueva llega a RomM: BIEN" || anota "$1, la partida nueva llega a RomM: MAL"
}
V=$(ls /tmp/cadena | sed 's/.apk//' | sort -V); PRIMERA=$(echo "$V" | head -1); ULTIMA=$(echo "$V" | tail -1)
prepara Seguidas; for x in $(echo "$V" | tail -n +2); do pasa Seguidas $x; done; juega Seguidas 55
prepara Directa; pasa Directa $ULTIMA; juega Directa 66
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-cadena-1.txt)"
