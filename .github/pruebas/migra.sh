# Se usa la versión publicada, se le pone encima la nueva y se comprueba que no se pierde nada.
D=/data/data/$P
v() { adb shell dumpsys package $P | grep -m1 versionName | tr -d ' \r'; }
anota "Antes: $(v)"
# Con otro inicio, cerrar Bisel lo cierra de verdad: siendo el único, Android lo abre otra vez al momento.
adb shell pm enable com.google.android.apps.nexuslauncher >/dev/null; adb shell cmd package set-home-activity com.google.android.apps.nexuslauncher/.NexusLauncherActivity
quieto() { adb shell input keyevent 3; sleep 2; adb shell am force-stop $P; sleep 2; anota "Bisel cerrado: [$(adb shell pidof $P)] (vacío es correcto)"; }
source .github/pruebas/entrar.sh
tecla $START; tecla $START; tecla $START; tecla $START; sleep 8; foto m01-base 2
quieto
# Favoritos, ocultos, notas, horas y gustos: se escriben donde los deja la app y la versión vieja los lee y los vuelve a guardar
adb pull $D/shared_prefs/bisel.xml /tmp/bisel.xml >/dev/null; adb pull $D/files/biblioteca/juegos.json /tmp/juegos.json >/dev/null
python3 .github/pruebas/migra.py siembra
DUENO=$(adb shell stat -c %u:%g $D/shared_prefs/bisel.xml | tr -d '\r')
adb push /tmp/bisel-nuevo.xml $D/shared_prefs/bisel.xml >/dev/null; adb push /tmp/diario.json $D/files/diario.json >/dev/null
adb shell "chown $DUENO $D/shared_prefs/bisel.xml $D/files/diario.json; chmod 660 $D/shared_prefs/bisel.xml; restorecon -R $D"
adb shell "mkdir -p /sdcard/Bisel/media/consolas/ps2/covers /sdcard/Bisel/media/consolas/ps2/3d; printf glTFviejo > /sdcard/Bisel/media/consolas/ps2/3d/modelo-1700000000.glb; printf 'Autor viejo' > /sdcard/Bisel/media/consolas/ps2/3d/credito.txt"
abrir; sleep 8; foto m02-base-con-datos 1
anota "La versión vieja los ha leído: $(adb shell cat $D/shared_prefs/bisel.xml | grep -o "favoritos" | wc -l) (1 es correcto)"
# Una partida guardada en RomM y una descarga hechas con la versión vieja
inicio; tecla $R1 $R1 $R1 $R1 $R1; sleep 1; escribir 'orbita'; tecla 66; tecla $A; foto m02-ficha 2; tecla $A; sleep 5; tecla 4; sleep 8; foto m03-vuelta 1
tecla $B $B; inicio; tecla $B; inicio; tecla $R1 $R1 $R1 $R1 $R1; sleep 1; veces 22 $X; escribir 'cometa'; tecla 66; tecla $A; foto m04-cometa 2; tecla $A; sleep 10; foto m05-descargado 1
inicio; sleep 3
quieto
# Cosas de la persona con nombres como los de Bisel
adb shell "mkdir -p '$R/psx/Coleccion.bisel.zip' '$R/gba/Mia.parte'; echo foto > '$R/psx/Coleccion.bisel.zip/foto.txt'; echo mio > '$R/gba/Mia.parte/algo.txt'; echo nota > '$R/gba/apuntes.bisel-tmp'"
guarda() { # todo lo que hay, con su huella
  rm -rf "/tmp/$1"; mkdir -p "/tmp/$1"; adb pull $D/files "/tmp/$1/files" >/dev/null; adb pull $D/shared_prefs "/tmp/$1/prefs" >/dev/null
  adb shell "find /sdcard/ROMs /sdcard/Bisel /sdcard/PSP /sdcard/ES-DE -type f -exec sha1sum {} +" | tr -d '\r' | sort -k2 > "/tmp/$1/tarjeta.txt"
}
guarda antes
adb install -r /tmp/nuevo.apk || anota "NO SE INSTALA"
anota "Después: $(v)"
adb logcat -c; abrir; sleep 12; foto m10-nueva 1; tecla $B; inicio; foto m11-inicio 2; tecla $DER $DER; sleep 1
quieto
guarda despues; python3 .github/pruebas/migra.py compara | tee -a $S/comprobaciones-$PARTE.txt
# Y la cuenta y las partidas siguen funcionando sin volver a emparejar
RID=$(api "http://localhost:8080/api/roms?limit=10" | python3 -c "import json,sys; print([r['id'] for r in json.load(sys.stdin)['items'] if r['fs_name']=='Orbita.iso'][0])")
cuantas() { api "http://localhost:8080/api/saves?rom_id=$RID" | python3 -c "import json,sys; print(max([s['id'] for s in json.load(sys.stdin)], default=0))"; }
A0=$(cuantas); abrir; sleep 5; inicio; tecla $R1 $R1 $R1 $R1 $R1; sleep 1; veces 22 $X; escribir 'orbita'; tecla 66; tecla $A; foto m12-ficha-nueva 2; tecla $A; sleep 5; tecla 4; sleep 10; foto m13-vuelta-nueva 1
A1=$(cuantas); anota "Última partida en RomM: $A0 y tras jugar con la nueva $A1 (tiene que subir)"
api -o /tmp/partida.zip "http://localhost:8080/api/saves/$A1/content"; anota "Dentro: $(python3 -c "import zipfile; z=zipfile.ZipFile('/tmp/partida.zip'); print({n: z.read(n).decode()[:120] for n in z.namelist()})"), local $(adb shell cat /sdcard/PSP/SAVEDATA/ULES00001DATA/DATA.BIN)"
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-$PARTE-1.txt) (0 es correcto)"
