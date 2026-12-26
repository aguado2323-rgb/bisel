# Ficha, lista, ajustes, fondos y datos sobre el juego.
sin_asistente; adb shell pm grant $P android.permission.POST_NOTIFICATIONS; sleep 12
inicio; tecla $A; tecla $A; tecla $A; sleep 4; abrir; sleep 2
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4; abrir; sleep 3
inicio; tecla $ABAJO $ABAJO; tecla $A; foto q10-carpeta 3; tecla $A; foto q11-ficha 4; veces 3 $ABAJO; foto q12-ficha-valores 1; tecla $DER; foto q13-ficha-cambiado 1
inicio; tecla $ABAJO $ABAJO; tecla $Y; foto q14-opciones 1; veces 3 $ABAJO; tecla $DER; tecla $B; tecla $A; foto q15-lista 4; inicio
abre_ajuste 0; veces 5 $ABAJO; tecla $A; sleep 1; tecla $DER; tecla $ABAJO; veces 3 $DER; foto q16b-fondos 2; veces 5 $ABAJO; tecla $DER $DER; foto q16c-fondos 2; inicio; foto q16d-fondos 3; abre_ajuste 0; foto q16-aspecto 2; tecla $A; tecla $DER; foto q17-dentro 2; tecla $IZQ $IZQ; tecla $B; tecla $ABAJO $ABAJO $ABAJO $ABAJO $ABAJO $ABAJO; foto q18-otra 1
inicio; tecla $SEL; foto q19-cambiadas 3; tecla $ABAJO $ABAJO; tecla $A; foto q20-cambiadas-carpeta 3; tecla $SEL; inicio
# Datos sobre el juego: tocarlos, moverlos y ocultarlos
adb shell appops set $P SYSTEM_ALERT_WINDOW allow; abre_ajuste 10; tecla $DER $DER $DER; foto q21-alJugar 1
adb shell settings put global overlay_display_devices none; sleep 3; inicio; foto q06-una 2; fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-fichas-1.txt)"
inicio; jugar; sleep 7; foto q22-encima 2; adb shell input tap 60 60; foto q23-panel 2; adb shell input tap 1900 1000; sleep 1; adb shell input swipe 70 70 1500 700 600; foto q24-movido 2; adb shell input tap 1520 720; foto q25-panel 2; abrir; sleep 2
# Azahar recibe el archivo, no la ruta
inicio; tecla $ABAJO; tecla $DER $DER $DER $DER $DER; foto q26-3ds 1; tecla $A; sleep 1; tecla $A; sleep 1; adb logcat -c; tecla $A; sleep 5; anota "Azahar: $(adb logcat -d -s FALSO:I | sed 's/.*FALSO *: //' | tail -6 | tr '\n' ';')"; abrir; sleep 2; fallos 1
