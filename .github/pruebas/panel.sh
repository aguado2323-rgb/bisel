# El panel de la pantalla libre mientras se juega, con la consola enchufada y sin enchufar.
sin_asistente; sleep 10
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4; abrir; sleep 3
inicio; tecla $ABAJO $ABAJO; tecla $A; sleep 2; tecla $A; sleep 2; tecla $A; sleep 10; foto x01-enchufada 1
adb shell dumpsys battery unplug; adb shell dumpsys battery set level 34; foto x02-sin-cargador 9; anota "$(adb shell dumpsys battery | tr '\n' ' ')"
adb shell dumpsys battery reset; adb shell settings put global overlay_display_devices none; fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-panel-1.txt)"
