# Imágenes, personalización, fondos, Android como consola y manejo completo con un mando de verdad.

lento() { adb shell settings put global animator_duration_scale "$1"; }

# Un mando virtual, con palancas y gatillos analógicos como los de la consola.
coproc MANDO { adb shell uinput - > $S/mando.txt 2>&1; }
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
boton 304; foto a02-permiso; boton 304; foto a03-permiso-android 4
cruz abajo; foto a04-permiso-foco 1; boton 304; foto a05-permiso-dado 2
anota "Permiso dado con el mando: $(adb shell appops get $P MANAGE_EXTERNAL_STORAGE | tr '\n' ' ')"
boton 305; sleep 3; foto a06-vuelta 2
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
veces 7 $B; veces 12 $DER; foto b01-android 3; tecla $A; foto b02-android-dentro 3; tecla $A; foto b03-ficha-android 3
adb logcat -c; tecla $START; sleep 4; foto b04-jugando 1; adb shell input keyevent 4; sleep 5; foto b05-vuelta 1
tecla $Y; foto b06-opciones-android 2; veces 7 $B
tecla $L1 $L1 $L1; foto b07-apps 3
anota "Remontada no sale en Apps y Tablero sí: ver b07"
tecla $Y; foto b08-opciones-app 2; veces 7 $B

# Datos sobre el juego: aquí no hay servicio de AYN, así que salen los que Android enseña a cualquiera
adb shell appops set --uid $P SYSTEM_ALERT_WINDOW allow
abre_ajuste 10; foto b10-al-jugar 2; tecla $DER $DER; foto b11-una-linea 1; tecla $ABAJO $A; foto b12-datos 2; tecla $ABAJO $ABAJO $DER; tecla $B
veces 7 $B; tecla $A; foto b13-linea-sobre-juego 6
adb push /tmp/medir.sh /data/local/tmp/medir.sh >/dev/null 2>&1; adb shell sh /data/local/tmp/medir.sh com.ejemplo.remontada > $S/medidas.txt 2>&1; adb shell dumpsys SurfaceFlinger --list | grep -i remontada > $S/capas.txt
adb shell input keyevent 4; sleep 5
abre_ajuste 10; tecla $DER; veces 2 $ABAJO; tecla $DER $DER; tecla $ABAJO $DER $DER $DER $DER; foto b14-columna 1; veces 7 $B; tecla $A; foto b15-columna-sobre-juego 6; adb shell input keyevent 4; sleep 5; foto b16-despues 1
abre_ajuste 10; tecla $DER; veces 7 $B

# Imágenes: juegos con carátula, icono, fondo o logo; consolas con dibujo, foto, logo o nombre
abre_ajuste 0; veces 6 $ABAJO; tecla $A; foto c01-imagenes 3
for t in fondo logo icono; do tecla $DER; foto "c02-$t-muestra" 2; veces 7 $B; tecla $ABAJO; veces 12 $IZQ; tecla $DER $DER $A; foto "c03-$t" 3; abre_ajuste 0; veces 6 $ABAJO; tecla $A; done
tecla $DER; tecla $ABAJO $ABAJO; foto c04-consolas 1
for t in logo nombre juegos dibujo foto; do tecla $DER; foto "c05-$t-muestra" 6; veces 7 $B; tecla $ABAJO; foto "c06-$t" 4; abre_ajuste 0; veces 6 $ABAJO; tecla $A $ABAJO $ABAJO; done
# Elegir las de una consola y las de un juego
veces 7 $B; tecla $ABAJO; veces 12 $IZQ; tecla $DER $DER $Y; foto c10-menu-consola 2; tecla $A; foto c11-consola-imagen 9; tecla $ABAJO $DER $DER; foto c12-elegida 3; tecla $A; sleep 4
tecla $R1 $R1; foto c13-consola-logo 8; tecla $ABAJO $A; sleep 4; foto c14-puesto 1; veces 7 $B; tecla $ABAJO; foto c15-inicio 3
tecla $A $DER $A; foto c16-ficha 3; tecla $Y; for _ in 1 2 3 4 5; do adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1; done; veces 1 $ABAJO; tecla $A; foto c17-juego-imagenes 8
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
veces 7 $B
fallos 1

# Color de la selección, forma y letra
abre_ajuste 0; tecla $ABAJO $ABAJO $A; foto d01-colores 2
tecla $ABAJO $ABAJO; veces 4 $DER; tecla $ABAJO $DER; foto d02-seleccion-acento 2; tecla $DER $DER; tecla $ABAJO $A; foto d03-mezcla 2; veces 12 $DER; tecla $ABAJO; veces 4 $DER; foto d04-mezclado 2; tecla $B
tecla $ABAJO; for m in marco relleno resplandor linea; do tecla $DER; foto "d05-$m" 1; veces 7 $B; foto "d06-$m-inicio" 2; tecla $ABAJO; veces 12 $IZQ; tecla $DER $DER $A $DER; foto "d07-$m-juegos" 3; abre_ajuste 0; tecla $ABAJO $ABAJO $A; veces 5 $ABAJO; done
tecla $ABAJO $DER $DER; tecla $ABAJO $DER $DER; tecla $ABAJO $DER $DER $DER; foto d08-agrandar 2; veces 7 $B; tecla $ABAJO $A $DER $DER; foto d09-agrandar-juegos 3
abre_ajuste 0; veces 3 $ABAJO; tecla $A; veces 6 $DER; foto d10-letra-130 2; tecla $ABAJO $DER $DER; tecla $ABAJO $DER; foto d11-estrecha 1; tecla $DER; foto d12-ancha 1; tecla $DER; foto d13-android 1; tecla $DER; foto d14-fija 1; tecla $R1; foto d15-fija-inicio 2; tecla $L1; foto d16-ajustes-grandes 2
abre_ajuste 0; veces 3 $ABAJO; tecla $A; veces 10 $IZQ; foto d17-letra-80 1; veces 4 $DER; tecla $ABAJO $IZQ $IZQ; tecla $ABAJO $DER; foto d18-normal 1

# Transiciones, a cámara lenta para verlas a medias
abre_ajuste 0; veces 4 $ABAJO; tecla $A; foto e01-movimiento 2
for t in fundido deslizar subir acercar cortina; do lento 6; sleep 1; veces 7 $B; sleep 5; tecla $ABAJO; sleep 3; tecla $A; foto "e02-$t" .4; sleep 4; tecla $B; foto "e03-$t-vuelta" .4; sleep 4; lento 0; abre_ajuste 0; veces 4 $ABAJO; tecla $A; tecla $DER; done
fallos 2

# Fondos de pantalla
lento 1; adb shell mkdir -p /sdcard/Download
adb push .github/pruebas/arte/nortada-w.webp /sdcard/Download/Mi\ fondo.webp >/dev/null
ffmpeg -loglevel error -y -f lavfi -i "gradients=s=1280x720:c0=0x102040:c1=0x803010:d=3:speed=0.05" -pix_fmt yuv420p /tmp/fondo.mp4 && adb push /tmp/fondo.mp4 "/sdcard/Download/Un video.mp4" >/dev/null
ffmpeg -loglevel error -y -f lavfi -i "testsrc2=s=480x270:d=2:r=10" /tmp/fondo.gif && adb push /tmp/fondo.gif "/sdcard/Download/Un gif.gif" >/dev/null
abre_ajuste 0; veces 5 $ABAJO; tecla $A $DER; foto f01-velado 2; tecla $DER $DER; foto f02-animado 3
tecla $ABAJO; for t in aurora niebla luces trama ondas; do veces 7 $B; foto "f03-$t-inicio" 3; abre_ajuste 0; veces 5 $ABAJO; tecla $A $ABAJO $DER; done
veces 7 $B; tecla $ABAJO; foto f03-aurora-inicio-2 3; tecla $A; foto f04-animado-carpeta 3; tecla $A; foto f05-animado-ficha 3
abre_ajuste 0; veces 5 $ABAJO; tecla $A $IZQ; foto f06-imagen 1; tecla $ABAJO $A; foto f07-elegir 2; tecla $ABAJO $A; foto f08-descargas 2; tecla $A; foto f09-puesto 3; veces 7 $B; foto f10-imagen-inicio 3
abre_ajuste 0; veces 5 $ABAJO; tecla $A $ABAJO $A $ABAJO $A $ABAJO $A; foto f11-gif 3; veces 7 $B; foto f12-gif-inicio 3
abre_ajuste 0; veces 5 $ABAJO; tecla $A $ABAJO $A $ABAJO $A $ABAJO $ABAJO $A; sleep 2; veces 7 $B; foto f13-video-inicio 4; foto f14-video-inicio-2 1
abre_ajuste 0; veces 5 $ABAJO; tecla $A $DER $DER; sleep 2; veces 7 $B; foto f15-fondo-android 4
abre_ajuste 0; veces 10 $ABAJO; tecla $A $DER $A; foto f16-original 2
fallos 3

# Los cinco temas, en oscuro y con fondo; y en claro
abre_ajuste 0
for t in vitrina cartel panoramico tipografico; do tecla $DER; foto "g01-$t-muestra" 2; veces 7 $B; tecla $DER $ABAJO; foto "g02-$t" 3; tecla $A; foto "g03-$t-dentro" 3; abre_ajuste 0; done
tecla $DER $ABAJO $DER; foto g04-claro 3; veces 7 $B; foto g05-claro-inicio 3; tecla $ABAJO $A; foto g06-claro-carpeta 4; tecla $DER $A; foto g07-claro-ficha 3

# Dos pantallas
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 3
sin_asistente; foto h01-doble 4; tecla $DER $DER $A; foto h02-doble-carpeta 3
abre_ajuste 0; foto h03-doble-aspecto 3; veces 6 $ABAJO; tecla $A $ABAJO $ABAJO; foto h04-doble-fotos 3; veces 7 $B; foto h05-doble-inicio 3
tecla $DER $Y $A; foto h06-doble-imagenes 9; veces 7 $B
abre_ajuste 0; veces 5 $ABAJO; tecla $A $DER $DER $DER; foto h07-doble-animado 3; veces 7 $B; foto h08-doble-animado-inicio 3
abre_ajuste 5; tecla $ABAJO $A; foto h09-doble-escribir 3
adb shell settings put global overlay_display_devices none; sleep 2
exec {MANDO[1]}>&- 2>/dev/null
fallos 4
