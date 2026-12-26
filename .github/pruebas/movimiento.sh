# Lo que se mueve: pulsar, abrir un juego y volver de él. Se graba en vídeo, porque una captura no enseña un movimiento.
eval "$(sed -n '/^F=/p; /^pon()/,/^}/p' .github/pruebas/diseno.sh)"
# Las demás partes van sin animaciones de Android, y eso para también las de Bisel.
for x in animator_duration_scale window_animation_scale transition_animation_scale; do adb shell settings put global $x 1; done
sin_asistente
# Con animaciones, la configuración inicial va más lenta y a veces no llega a saltarse.
for _ in 1 2 3; do pon '{"asistenteHecho":true}'; adb shell cat $F | grep -qE 'asistenteHecho[^,]*true' && break; anota 'La configuración inicial seguía abierta'; done
graba() { adb shell "rm -f /sdcard/$1.mp4"; adb shell screenrecord --size 1280x720 --bit-rate 12000000 --time-limit "$2" /sdcard/$1.mp4 & sleep 1.2; }
guarda() { wait; adb pull /sdcard/$1.mp4 $S/$1.mp4 >/dev/null 2>&1; anota "$1: $(stat -c %s $S/$1.mp4 2>/dev/null || echo 'sin vídeo') bytes"; }
# PSP es la quinta consola: es la que tiene un emulador que se puede abrir. Tras jugar, encima de las consolas sale «Seguir jugando».
psp() { inicio; [ -z "$1" ] || tecla $ABAJO; veces 4 $DER; tecla $A; sleep 4; }
# Con dos pantallas no hay fila de «Seguir jugando»: lo último está en la primera carpeta, Recientes.
ultimo() { inicio; tecla $A; sleep 4; }
atras() { adb shell input -d 0 keyevent 4; }

psp; foto m0-lista 1
graba m1-abrir-lista 9; jugar; guarda m1-abrir-lista
# Más de un minuto, para que lo jugado se cuente.
sleep 62; graba m2-volver-lista 9; atras; guarda m2-volver-lista; foto m2b-vuelto 1
graba m3-ficha 9; tecla $A; sleep 1.2; tecla $A; guarda m3-ficha
sleep 3; graba m4-volver-ficha 9; atras; guarda m4-volver-ficha; foto m4b-vuelto 1
inicio; tecla $ABAJO; veces 2 $DER; tecla $A; sleep 3; graba m5-mover 9; tecla $DER; sleep .4; tecla $DER; sleep .4; adb shell input keyevent $DER $DER $DER; guarda m5-mover
inicio; graba m6-paneles 9; tecla $START; sleep .8; tecla $B; sleep .5; tecla $Y; sleep .8; tecla $B; guarda m6-paneles
pon '{"ritmo":"NINGUNO"}'; graba m7-sin-paneles 9; tecla $START; sleep .8; tecla $B; sleep .5; tecla $Y; sleep .8; tecla $B; guarda m7-sin-paneles
psp 1; graba m8-sin-abrir 9; jugar; guarda m8-sin-abrir; graba m9-sin-volver 9; atras; guarda m9-sin-volver
pon '{"ritmo":"NORMAL","oscuro":false}'; psp 1; graba ma-claro 9; jugar; guarda ma-claro; graba mb-claro-volver 9; atras; guarda mb-claro-volver

adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4
pon '{"oscuro":true}'; ultimo; foto mc-doble 1; graba md-doble-abrir 9; jugar; guarda md-doble-abrir; foto me-doble-jugando 1; sleep 2; graba mf-doble-volver 9; atras; guarda mf-doble-volver; foto mg-doble-vuelto 1
pon '{"tema":"VITRINA"}'; ultimo; graba mh-vitrina-abrir 9; jugar; guarda mh-vitrina-abrir; graba mi-vitrina-volver 9; atras; guarda mi-vitrina-volver; foto mj-vitrina 1
adb shell settings put global overlay_display_devices none
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-movimiento-1.txt)"
