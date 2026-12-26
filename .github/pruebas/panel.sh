# El panel de la pantalla libre mientras se juega, con la consola enchufada y sin enchufar.
sin_asistente; sleep 10
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4; abrir; sleep 3
inicio; tecla $ABAJO $ABAJO; tecla $A; sleep 2; tecla $A; sleep 2; tecla $A; sleep 10; foto x01-enchufada 1
adb shell dumpsys battery unplug; adb shell dumpsys battery set level 34; foto x02-sin-cargador 9; anota "$(adb shell dumpsys battery | tr '\n' ' ')"
adb shell dumpsys battery reset
# Un juego de PS5: nunca pide emulador
adb shell appwidget grantbind --package $P --user 0; abrir; sleep 2
seccion() { inicio; for _ in $(seq 1 $1); do tecla $R1; done; sleep .8; }
seccion 3; foto x03-ps5 2; tecla $A; sleep 2; foto x04-widgets 1; tecla $A; sleep 5; tecla $START; sleep 10
seccion 3; tecla $ARRIBA; foto x05-ps5-juego 2; tecla $A; foto x06-ps5-ficha 3; adb logcat -c; tecla $A; sleep 7; foto x07-ps5-abierto 1; anota "PS5: $(adb logcat -d -s FALSO:I | sed 's/.*FALSO *: //' | tail -4 | tr '\n' ';')"; abrir; sleep 2
# Traer los juegos de Nightjar, con los pasos en la otra pantalla
adb shell cmd package set-home-activity $P/com.bisel.launcher.PrincipalActivity; abrir; sleep 2
seccion 2; foto x08-streaming 2; tecla $A; sleep 9; foto x09-formas 1; tecla $ABAJO; foto x10-todos 1; tecla $A; foto x11-pasos 1.5; tecla $A; sleep 4; foto x12-nightjar 1; abrir; sleep 8; foto x13-vuelta 1
adb shell settings put global overlay_display_devices none; fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-panel-1.txt)"
