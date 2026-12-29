# Imágenes, personalización, fondos, Android como consola y manejo completo con un mando de verdad.

lento() { adb shell settings put global animator_duration_scale "$1"; }

# Un mando virtual, con palancas y gatillos analógicos como los de la consola. Con el adb de verdad: el de capturas.sh corta al minuto y se llevaría el mando.
coproc MANDO { "$ADB" shell uinput - > $S/mando.txt 2>&1; }
E='{"value":0,"minimum":-32768,"maximum":32767,"fuzz":0,"flat":4096,"resolution":0}'; G='{"value":0,"minimum":0,"maximum":255,"fuzz":0,"flat":0,"resolution":0}'; H='{"value":0,"minimum":-1,"maximum":1,"fuzz":0,"flat":0,"resolution":0}'
manda() { echo "$1" >&"${MANDO[1]}" 2>/dev/null; }
manda '{"id":1,"command":"register","name":"Mando de prueba","vid":1118,"pid":654,"bus":"usb","configuration":[{"type":100,"data":[1,3]},{"type":101,"data":[304,305,307,308,310,311,314,315,316,317,318]},{"type":103,"data":[0,1,2,3,4,5,16,17]}],"abs_info":[{"code":0,"info":'$E'},{"code":1,"info":'$E'},{"code":2,"info":'$G'},{"code":3,"info":'$E'},{"code":4,"info":'$E'},{"code":5,"info":'$G'},{"code":16,"info":'$H'},{"code":17,"info":'$H'}]}'
sleep 5
ev() { manda '{"id":1,"command":"inject","events":['"$1"']}'; sleep "${2:-.25}"; }
boton() { ev "1,$1,1,0,0,0" .08; ev "1,$1,0,0,0,0" .3; }   # 304 A, 305 B, 307 X, 308 Y, 310 L1, 311 R1, 314 Select, 315 Start
cruz() { case $1 in arriba) ev "3,17,-1,0,0,0" .08; ev "3,17,0,0,0,0";; abajo) ev "3,17,1,0,0,0" .08; ev "3,17,0,0,0,0";; izq) ev "3,16,-1,0,0,0" .08; ev "3,16,0,0,0,0";; der) ev "3,16,1,0,0,0" .08; ev "3,16,0,0,0,0";; esac; }
palanca() { ev "3,$1,$2,0,0,0" "${3:-.15}"; ev "3,$1,0,0,0,0" .4; }  # 0/1 izquierda, 3/4 derecha

# La configuración inicial entera sin tocar la pantalla, permiso de Android incluido
adb shell appops set --uid $P MANAGE_EXTERNAL_STORAGE deny 2>/dev/null
abrir; sleep 4; tecla $B; foto a01-hola 2
anota "Mando: $(adb shell dumpsys input | grep -c 'Mando de prueba') apariciones; $(head -c 300 $S/mando.txt | tr '\n' ' ')"
boton 304; foto a02-permiso; PID1=$(adb shell pidof $P); boton 304; foto a03-permiso-android 4
cruz abajo; foto a04-permiso-foco 1; boton 304; foto a05-permiso-dado 2
anota "Permiso dado con el mando: $(adb shell appops get $P MANAGE_EXTERNAL_STORAGE | tr '\n' ' ')"
boton 305; sleep 9; foto a06-vuelta 2
anota "Proceso al dar el permiso: $PID1, después: $(adb shell pidof $P) (tiene que ser otro)"
D=$(adb shell dumpsys activity activities | grep -m1 -E 'topResumedActivity' | grep -c bisel); anota "Bisel delante tras el permiso: $D (1 es correcto)"
adb shell appops set --uid $P MANAGE_EXTERNAL_STORAGE allow; abrir; sleep 3
boton 315; foto a07-carpetas 5
# El explorador propio
cruz abajo; cruz abajo; cruz abajo; foto a08-carpetas-abajo 1; boton 304; foto a09-explorador 2; boton 304; foto a10-explorador-dentro 2; boton 305; boton 305; sleep 1
for n in 1 2 3 4 5 6 7; do boton 315; sleep 1; done; foto a11-inicio 6

# Palancas y gatillos
palanca 0 32000 .2; palanca 0 32000 .2; foto a12-palanca-izquierda 2
boton 304; foto a13-ps2 3; palanca 3 32000 .15; foto a14-salto-letra .1; palanca 4 32000 .15; foto a15-salto-pagina 1
ev "3,5,255,0,0,0" .15; ev "3,5,0,0,0,0" .1; foto a16-gatillo .1
boton 308; foto a17-opciones 2; boton 305; boton 305; sleep 1
boton 308; foto a18-opciones-consola 2; boton 305
# Mantener pulsado corre por la lista, y sobre un ajuste de sí o no solo lo cambia una vez
ev "3,16,1,0,0,0" 1.6; ev "3,16,0,0,0,0" .4; foto a19-mantenido 1; ev "3,16,1,0,0,0" .1; ev "3,16,0,0,0,0" .1; foto a20-tope .05
boton 314; foto a21-rapido 1; boton 305

# Android como consola
inicio; veces 12 $DER; foto b01-android 3; tecla $A; foto b02-android-dentro 3; tecla $A; foto b03-ficha-android 3
adb logcat -c; tecla $START; sleep 4; foto b04-jugando 1; adb shell input keyevent 4; sleep 5; foto b05-vuelta 1
tecla $Y; foto b06-opciones-android 2; inicio
tecla $L1 $L1 $L1; foto b07-apps 3
anota "Remontada no sale en Apps y Tablero sí: ver b07"
tecla $Y; foto b08-opciones-app 2; inicio

# Datos sobre el juego: aquí no hay servicio de AYN, así que salen los que Android enseña a cualquiera
adb shell appops set --uid $P SYSTEM_ALERT_WINDOW allow
abre_ajuste 10; foto b10-al-jugar 2; tecla $DER $DER; foto b11-una-linea 1; tecla $ABAJO $A; foto b12-datos 2; tecla $ABAJO $ABAJO $DER; tecla $B
inicio; tecla $A; foto b13-linea-sobre-juego 6
adb push /tmp/medir.sh /data/local/tmp/medir.sh >/dev/null 2>&1; adb shell sh /data/local/tmp/medir.sh com.ejemplo.remontada > $S/medidas.txt 2>&1; adb shell dumpsys SurfaceFlinger --list | grep -i remontada > $S/capas.txt
adb shell input keyevent 4; sleep 5
abre_ajuste 10; tecla $DER; veces 2 $ABAJO; tecla $DER $DER; tecla $ABAJO $DER $DER $DER $DER; foto b14-columna 1; inicio; tecla $A; foto b15-columna-sobre-juego 6; adb shell input keyevent 4; sleep 5; foto b16-despues 1
abre_ajuste 10; tecla $DER; inicio

# Imágenes: juegos con carátula, icono, fondo o logo; consolas con dibujo, foto, logo o nombre
abre_ajuste 0; veces 6 $ABAJO; tecla $A; foto c01-imagenes 3
for t in fondo logo icono; do tecla $DER; foto "c02-$t-muestra" 2; inicio; tecla $ABAJO; tecla $PAG; tecla $DER $DER $A; foto "c03-$t" 3; abre_ajuste 0; veces 6 $ABAJO; tecla $A; done
tecla $DER; tecla $ABAJO $ABAJO; foto c04-consolas 1
for t in logo nombre juegos dibujo foto; do tecla $DER; foto "c05-$t-muestra" 6; inicio; tecla $ABAJO; foto "c06-$t" 4; abre_ajuste 0; veces 6 $ABAJO; tecla $A $ABAJO $ABAJO; done
# Elegir las de una consola y las de un juego
inicio; tecla $ABAJO; tecla $PAG; tecla $DER $DER $Y; foto c10-menu-consola 2; tecla $A; foto c11-consola-imagen 9; tecla $ABAJO $DER $DER; foto c12-elegida 3; tecla $A; sleep 4
tecla $R1 $R1; foto c13-consola-logo 8; tecla $ABAJO $A; sleep 4; foto c14-puesto 1; inicio; tecla $ABAJO; foto c15-inicio 3
tecla $A $DER $A; foto c16-ficha 3; tecla $Y; veces 1 $ABAJO; tecla $A; foto c17-juego-imagenes 8
veces 6 $ABAJO; tecla $A; foto c18-escribir-movil 3
python3 - <<'PY' > /tmp/qr.txt
import cv2
d=cv2.QRCodeDetector(); t,_,_=d.detectAndDecode(cv2.imread('capturas/c18-escribir-movil.png')); print(t)
PY
QR=$(cat /tmp/qr.txt); anota "El código QR dice: $QR"
adb forward tcp:9977 tcp:$(echo "$QR" | sed 's/.*:\([0-9]*\)\/.*/\1/'); 
curl -s "http://localhost:9977/$(basename "$QR")" -o $S/desde-movil.html; curl -s --data-urlencode 't=Gran Turismo 4' "http://localhost:9977/$(basename "$QR")" >/dev/null
foto c19-resultados 9; veces 4 $ARRIBA; tecla $ABAJO $A; sleep 5; foto c20-puesta 1
tecla $R1 $R1; foto c21-logos 8; tecla $ABAJO $A; sleep 4; tecla $B $B; foto c22-ficha-nueva 3
anota "Imágenes guardadas: $(adb shell 'find /sdcard/Bisel/media -type f | sort' | tr '\n' ' ')"
inicio
fallos 1
exec {MANDO[1]}>&- 2>/dev/null
