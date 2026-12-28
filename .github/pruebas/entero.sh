# El menú entero en la grande y el arte en la de abajo: por dónde se va, jugar, volver, quitar la segunda pantalla y apagarlo.
eval "$(sed -n '/^F=/p; /^vale()/,/^print/p; /^pon()/,/^}/p; /^lado()/p; /^doble()/p' .github/pruebas/pantallas.sh)"
hay() { adb exec-out uiautomator dump /dev/tty 2>/dev/null | grep -qE "(text|content-desc)=\"($1)[^\"]*\""; }
sin_asistente; sleep 12; doble
pon '{"ritmo":"NINGUNO"}'; foto e01-de-siempre 1
# Como quien ya usa dos pantallas: desde un tema de los de siempre, en Aspecto, Formato, el sexto es Signature con el menú arriba.
pon '{"tema":"VITRINA"}'; foto e01b-vitrina 1; abre_ajuste 0; tecla $A; sleep 1; foto e01c-formatos 1; tecla $ABAJO $ABAJO $ABAJO $ABAJO $ABAJO; tecla $A; sleep 2; foto e01d-elegido 1
[ "$(vale "a.get('menuEntero', False), a.get('tema')")" = 'True VITRINA' ] && anota 'Signature se elige con dos pantallas y Vitrina se conserva: BIEN' || anota "Signature se elige con dos pantallas: MAL ($(vale "a.get('menuEntero', False), a.get('tema')"))"
inicio; foto e02-escaparate 1; tecla $ABAJO; foto e03-consolas 1; tecla $DER; foto e04-otra 1
l=$(lado); tecla $R3; sleep 1; foto e05-r3 1; [ "$l" = "$(lado)" ] && anota 'Con el menú entero, R3 no cambia las pantallas: BIEN' || anota 'Con el menú entero, R3 no cambia las pantallas: MAL'
tecla $A; sleep 2; foto e06-lista 1; tecla $DER; tecla $A; sleep 2; foto e07-ficha 1
abre_ajuste 0; foto e08-ajustes 2; inicio
# PSP y Android, al final de la fila, tienen algo que se abre: con cualquiera de los dos vale. Sin nada jugado, las consolas son la primera fila.
inicio; for _ in $(seq 1 9); do hay 'PlayStation Portable' && break; tecla $DER; sleep .5; done; tecla $A; sleep 2; foto e09-psp 1
jugar; sleep 7; foto e10-jugando 2; adb logcat -d -s Bisel:I | grep -q 'Abrir: preparado' && anota 'Se juega con el menú entero: BIEN' || anota 'Se juega con el menú entero: MAL'
adb shell input -d 0 keyevent 4; sleep 5; foto e11-vuelta 2; [ "$(adb shell pidof $P | wc -w)" = 1 ] && anota 'Bisel sigue al volver de jugar: BIEN' || anota 'Bisel sigue al volver de jugar: MAL'
adb shell am force-stop org.ppsspp.ppsspp
adb shell settings put global overlay_display_devices none; sleep 4; foto e12-sin-segunda 2; doble; abrir; sleep 3; foto e13-con-segunda 2
# Los juegos de una consola, en horizontal: con el menú entero y con el reparto de siempre
pon '{"vistaJuegos":"HORIZONTAL"}'; tecla $ABAJO; for _ in $(seq 1 9); do hay 'PlayStation 2' && break; tecla $DER; sleep .5; done; tecla $A; sleep 2; foto e15-horizontal 1; veces 7 $DER; sleep 1; foto e16-horizontal-lejos 1
pon '{"menuEntero":false}'; foto e14-de-siempre 1; tecla $ABAJO; tecla $A; sleep 2; foto e17-horizontal-pequena 1; tecla $DER $DER; foto e18 1
anota "Cierres: $(adb logcat -b crash -d | grep -c 'Process: com.bisel')"; [ "$(adb logcat -b crash -d | grep -c 'Process: com.bisel')" = 0 ] || anota 'Bisel se ha cerrado: MAL'
fallos 1
