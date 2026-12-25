# Restos de pantallas anteriores con el fondo de Android, y entrada en RomM. Con las animaciones puestas, como en la consola.
adb shell settings put global animator_duration_scale 1; adb shell settings put global transition_animation_scale 1; adb shell settings put global window_animation_scale 1
distinto() { python3 - "$S/$1.png" "$S/$2.png" <<'PY'
import sys, cv2, numpy as np
a,b=(cv2.imread(f).astype(int) for f in sys.argv[1:3]); h=a.shape[0]
d=np.abs(a-b).max(2); d[:int(h*.13),int(a.shape[1]*.7):]=0; d[:int(h*.13),:int(a.shape[1]*.2)]=0
print(f'{(d>12).mean()*100:.2f} % de la pantalla distinta')
PY
}
source .github/pruebas/entrar.sh
foto g01-aspecto 3
tecla $ABAJO $ABAJO $ABAJO $ABAJO; foto g01b-fondo 1; veces 4 $DER; foto g02-android 2
tecla $ABAJO; sleep .3; tecla $ABAJO; sleep .3; tecla $ARRIBA $ARRIBA; foto g03-android-mover 2
tecla $START $START $START $START; sleep 4
paseo() { tecla $R1; sleep .5; tecla $R1; sleep .5; tecla $DER $DER; tecla $R1; sleep .5; tecla $R1; sleep .5; tecla $ABAJO $ABAJO $ABAJO; tecla $A; sleep .5; tecla $ABAJO $ABAJO $B; sleep .5; inicio; tecla $DER $DER $DER; tecla $IZQ $IZQ $IZQ; }
paseo; foto g04-tras-paseo 3; adb shell am force-stop $P; abrir; sleep 4; tecla $B; foto g05-recien-abierto 3
anota "Una pantalla con fondo de Android: $(distinto g04-tras-paseo g05-recien-abierto)"
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4; abrir; sleep 3
paseo; foto g06-doble-tras-paseo 3; adb shell am force-stop $P; abrir; sleep 5; tecla $B; foto g07-doble-recien 3
anota "Dos pantallas con fondo de Android: $(distinto g06-doble-tras-paseo g07-doble-recien)"
abre_ajuste 6; tecla $ABAJO $ABAJO $ABAJO; foto g08-doble-apps 2
adb shell settings put global overlay_display_devices none
fallos 1
