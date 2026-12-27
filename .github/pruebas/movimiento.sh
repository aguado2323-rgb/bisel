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
# Con dos pantallas, arriba del todo está «Seguir jugando», y ahí se juega con A.
ultimo() { inicio; sleep 2; }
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
pon '{"oscuro":true}'; ultimo; foto mc-doble 1; graba md-doble-abrir 9; tecla $A; guarda md-doble-abrir; foto me-doble-jugando 1; sleep 2; graba mf-doble-volver 9; atras; guarda mf-doble-volver; foto mg-doble-vuelto 1
pon '{"tema":"VITRINA"}'; ultimo; graba mh-vitrina-abrir 9; jugar; guarda mh-vitrina-abrir; graba mi-vitrina-volver 9; atras; guarda mi-vitrina-volver; foto mj-vitrina 1
# Con las pantallas cambiadas el arte está en la pequeña: al jugar sube y al volver baja.
pon '{"tema":"ESCAPARATE","intercambiar":true}'; ultimo; foto n0-cruce 1; graba n1-cruce-abrir 9; tecla $A; guarda n1-cruce-abrir; foto n1b-cruce-jugando 1; sleep 3; graba n2-cruce-volver 9; atras; guarda n2-cruce-volver; foto n2b-cruce-vuelto 2
# PS2 es la tercera consola y la que más juegos tiene. Encima está «Seguir jugando».
ps2() { inicio; tecla $ABAJO; veces 2 $DER; }
ps2; sleep 1.5; graba n5-cascada 9; tecla $A; sleep 1.8; tecla $A; sleep 1.8; adb shell input keyevent 4; sleep 1.2; adb shell input keyevent 4; guarda n5-cascada
ps2; tecla $A; sleep 2; foto n6a-empuja 1; graba n6-empuja 9; tecla $DER; sleep 1.1; tecla $DER; sleep 1.1; tecla $DER; sleep 1.1; tecla $IZQ; sleep 1.1; adb shell input keyevent $DER $DER $DER; guarda n6-empuja; foto n6b-empuja 1
tecla $A; sleep 1.5; graba n4-vecinos 9; tecla $R1; sleep 1; tecla $R1; sleep 1; tecla $L1; guarda n4-vecinos
pon '{"ritmo":"LENTO"}'; ps2; sleep 1.5; graba n5b-cascada-lenta 9; tecla $A; sleep 4; adb shell input keyevent 4; guarda n5b-cascada-lenta; ultimo; graba n7-lento 9; tecla $A; guarda n7-lento; atras; sleep 3
pon '{"ritmo":"NINGUNO"}'; ultimo; graba n8-sin 9; tecla $A; guarda n8-sin; atras; sleep 2; foto n8b-sin 1
pon '{"ritmo":"NORMAL","intercambiar":false}'; ps2; sleep 1.5; graba n9-derecho 9; tecla $A; sleep 1.5; tecla $DER; sleep 1; tecla $DER; sleep 1; tecla $A; guarda n9-derecho
adb shell settings put global overlay_display_devices none
sleep 3; ps2; sleep 1.5; graba nb-una 9; tecla $A; sleep 1.5; tecla $DER; sleep 1; tecla $DER; sleep 1; tecla $A; guarda nb-una; foto nbb-una 1
# Sin animaciones en Android, la página de Movimiento lo dice.
adb shell settings put global animator_duration_scale 0; pon '{"ritmo":"NORMAL"}'; abre_ajuste 0; veces 4 $ABAJO; tecla $A; foto nc-aviso 2
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-movimiento-1.txt)"
