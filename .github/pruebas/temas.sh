# Colores, letra, transiciones, fondos, temas y dos pantallas.

lento() { adb shell settings put global animator_duration_scale "$1"; }
sin_asistente
# Con algo jugado, para que exista la fila de Seguir jugando
tecla $DER $DER $DER $DER $A $A $START; sleep 6; adb shell input keyevent 4; sleep 5

# Color de la selección, forma y letra
abre_ajuste 0; tecla $ABAJO $ABAJO $A; foto d01-colores 2
tecla $ABAJO $ABAJO; veces 4 $DER; tecla $ABAJO $DER; foto d02-seleccion-acento 2; tecla $DER $DER; tecla $ABAJO $A; foto d03-mezcla 2; veces 12 $DER; tecla $ABAJO; veces 4 $DER; foto d04-mezclado 2; tecla $B
tecla $ABAJO; for m in marco relleno resplandor linea; do tecla $DER; foto "d05-$m" 1; inicio; foto "d06-$m-inicio" 2; tecla $ABAJO; tecla $PAG; tecla $DER $DER $A $DER; foto "d07-$m-juegos" 3; abre_ajuste 0; tecla $ABAJO $ABAJO $A; veces 5 $ABAJO; done
tecla $ABAJO $DER $DER; tecla $ABAJO $DER $DER; tecla $ABAJO $DER $DER $DER; foto d08-agrandar 2; inicio; tecla $ABAJO $A $DER $DER; foto d09-agrandar-juegos 3
abre_ajuste 0; veces 3 $ABAJO; tecla $A; veces 6 $DER; foto d10-letra-130 2; tecla $ABAJO $DER $DER; tecla $ABAJO $DER; foto d11-estrecha 1; tecla $DER; foto d12-ancha 1; tecla $DER; foto d13-android 1; tecla $DER; foto d14-fija 1; tecla $R1; foto d15-fija-inicio 2; tecla $L1; foto d16-ajustes-grandes 2
abre_ajuste 0; veces 3 $ABAJO; tecla $A; veces 10 $IZQ; foto d17-letra-80 1; veces 4 $DER; tecla $ABAJO $IZQ $IZQ; tecla $ABAJO $DER; foto d18-normal 1

# Transiciones, a cámara lenta para verlas a medias
abre_ajuste 0; veces 4 $ABAJO; tecla $A; foto e01-movimiento 2
for t in fundido deslizar subir acercar cortina; do lento 6; sleep 1; inicio; sleep 5; tecla $ABAJO; sleep 3; tecla $A; foto "e02-$t" .4; sleep 4; tecla $B; foto "e03-$t-vuelta" .4; sleep 4; lento 0; abre_ajuste 0; veces 4 $ABAJO; tecla $A; tecla $DER; done
fallos 2

# Fondos de pantalla
lento 1; adb shell mkdir -p /sdcard/Download
adb push .github/pruebas/arte/nortada-w.webp /sdcard/Download/Mi\ fondo.webp >/dev/null
ffmpeg -loglevel error -y -f lavfi -i "gradients=s=1280x720:c0=0x102040:c1=0x803010:d=3:speed=0.05" -pix_fmt yuv420p /tmp/fondo.mp4 && adb push /tmp/fondo.mp4 "/sdcard/Download/Un video.mp4" >/dev/null
ffmpeg -loglevel error -y -f lavfi -i "testsrc2=s=480x270:d=2:r=10" /tmp/fondo.gif && adb push /tmp/fondo.gif "/sdcard/Download/Un gif.gif" >/dev/null
abre_ajuste 0; veces 5 $ABAJO; tecla $A $DER; foto f01-velado 2; tecla $DER $DER; foto f02-animado 3
tecla $ABAJO; for t in aurora niebla luces trama ondas; do inicio; foto "f03-$t-inicio" 3; abre_ajuste 0; veces 5 $ABAJO; tecla $A $ABAJO $DER; done
inicio; tecla $ABAJO; foto f03-aurora-inicio-2 3; tecla $A; foto f04-animado-carpeta 3; tecla $A; foto f05-animado-ficha 3
abre_ajuste 0; veces 5 $ABAJO; tecla $A $IZQ; foto f06-imagen 1; tecla $ABAJO $A; foto f07-elegir 2; tecla $ABAJO $A; foto f08-descargas 2; tecla $A; foto f09-puesto 3; inicio; foto f10-imagen-inicio 3
abre_ajuste 0; veces 5 $ABAJO; tecla $A $ABAJO $A $ABAJO $A $ABAJO $A; foto f11-gif 3; inicio; foto f12-gif-inicio 3
abre_ajuste 0; veces 5 $ABAJO; tecla $A $ABAJO $A $ABAJO $A $ABAJO $ABAJO $A; sleep 2; inicio; foto f13-video-inicio 4; foto f14-video-inicio-2 1
abre_ajuste 0; veces 5 $ABAJO; tecla $A $DER $DER; sleep 2; inicio; foto f15-fondo-android 4
abre_ajuste 0; veces 10 $ABAJO; tecla $A $DER $A; foto f16-original 2
fallos 3

# Los cinco temas, en oscuro y con fondo; y en claro
abre_ajuste 0
for t in vitrina cartel panoramico tipografico; do tecla $DER; foto "g01-$t-muestra" 2; inicio; tecla $DER $ABAJO; foto "g02-$t" 3; tecla $A; foto "g03-$t-dentro" 3; abre_ajuste 0; done
tecla $DER $ABAJO $DER; foto g04-claro 3; inicio; foto g05-claro-inicio 3; tecla $ABAJO $A; foto g06-claro-carpeta 4; tecla $DER $A; foto g07-claro-ficha 3

# Dos pantallas
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 3
sin_asistente; foto h01-doble 4; tecla $DER $DER $A; foto h02-doble-carpeta 3
abre_ajuste 0; foto h03-doble-aspecto 3; veces 6 $ABAJO; tecla $A $ABAJO $ABAJO; foto h04-doble-fotos 3; inicio; foto h05-doble-inicio 3
tecla $DER $Y $A; foto h06-doble-imagenes 9; inicio
abre_ajuste 0; veces 5 $ABAJO; tecla $A $DER $DER $DER; foto h07-doble-animado 3; inicio; foto h08-doble-animado-inicio 3
abre_ajuste 5; tecla $ABAJO $A; foto h09-doble-escribir 3
adb shell settings put global overlay_display_devices none; sleep 2
fallos 4
