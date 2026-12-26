# La esquina de estado: con y sin wifi, Bluetooth encendido y apagado, y que las secciones sigan cabiendo.
eval "$(sed -n '/^F=/p; /^pon()/,/^}/p' .github/pruebas/diseno.sh)"
sin_asistente; pon '{"asistenteHecho":true}'
azul() { adb shell cmd bluetooth_manager "$1" >/dev/null 2>&1 || adb shell svc bluetooth "$1"; sleep 5; anota "Bluetooth $1: $(adb shell settings get global bluetooth_on)"; }
red() { adb shell svc wifi "$1"; adb shell svc data "$1"; sleep 7; }
azul enable; foto w-1-todo 6
tecla $START; foto w-2-rapido 2; tecla $B
abre_ajuste 0; veces 25 $ABAJO; tecla $ARRIBA $ARRIBA $ARRIBA; foto w-3-aspecto 1; tecla $A; foto w-4-enpantalla 2; veces 4 $ABAJO; foto w-5-permiso 1; tecla $A; foto w-6-android 3; tecla 4; sleep 1
adb shell pm grant $P android.permission.BLUETOOTH_CONNECT; abrir; sleep 2; abre_ajuste 0; veces 25 $ABAJO; tecla $ARRIBA $ARRIBA $ARRIBA; tecla $A; foto w-7-concedido 2; inicio
adb shell svc wifi disable; sleep 7; foto w-8-sin-wifi 6; red disable; foto w-9-sin-red 6; azul disable; foto w-10-sin-nada 6; red enable; azul enable
pon '{"oscuro":false}'; foto w-11-claro 6; tecla $A $A; foto w-12-claro-ficha 3
pon '{"oscuro":true,"letra":115}'; foto w-13-letra-115 6; pon '{"letra":100,"tipografia":"ANCHA"}'; foto w-14-ancha 6; pon '{"tipografia":"ARCHIVO","interfaz":120}'; foto w-14b-interfaz-120 6; pon '{"interfaz":100}'; pon '{"tipografia":"ARCHIVO","tema":"PANORAMICO"}'; foto w-15-panoramico 6; pon '{"tema":"ESCAPARATE"}'
# Los textos que se cortaban
tecla $DER $DER $A $A; foto w-16-instalar 3; tecla $Y; foto w-17-opciones 2; inicio
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4; abrir; sleep 3; inicio; foto w-20-doble 6; tecla $START; foto w-21-doble-rapido 2; tecla $B; tecla $DER $DER $A $A; foto w-22-doble-ficha 3
adb shell settings put global overlay_display_devices none; fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-esquina-1.txt)"
