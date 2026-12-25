# Vistazo rápido a las pantallas principales, para revisar el diseño sin esperar a las pruebas completas.
lento() { adb shell settings put global animator_duration_scale "$1"; }
pip install -q --break-system-packages fpdf2 >/dev/null 2>&1
python3 - <<'PY'
from fpdf import FPDF
p=FPDF(format=(120,120))
for n in range(1,9):
    p.add_page(); p.set_font('helvetica','B',26); p.cell(0,14,f'Capitulo {n}',new_x='LMARGIN',new_y='NEXT'); p.set_font('helvetica','',11)
    p.multi_cell(0,6,('Con la cruceta se mueve la nave y con el boton A se dispara. Manten B para frenar. '*9)); p.ellipse(35,85,50,25,style='F' if n%2 else 'D')
p.output('/tmp/manual.pdf')
open('/tmp/guia.txt','w').write('\n'.join(['='*78,'GUIA COMPLETA'.center(78),'='*78]+[f'{i:03d}. Sigue por el pasillo hasta la puerta azul y coge la llave que hay detras.' for i in range(400)]))
PY
adb shell "mkdir -p /sdcard/Bisel/media/psp/manuals/Orbita"
adb push /tmp/manual.pdf /sdcard/Bisel/media/psp/manuals/Orbita.pdf >/dev/null; adb push /tmp/guia.txt "/sdcard/Bisel/media/psp/manuals/Orbita/Guia de la llave.txt" >/dev/null
adb shell am force-stop $P; adb shell pm clear $P >/dev/null; adb shell appops set --uid $P MANAGE_EXTERNAL_STORAGE allow; abrir; sleep 5
adb shell dumpsys activity $P/com.bisel.launcher.PrincipalActivity | grep -E "View\{|AndroidComposeView|mInTouch|View Hier" | head -20 > $S/foco.txt; tecla $ABAJO; foto r00-primera 1; tecla $ABAJO; foto r00b-segunda 1; adb logcat -d -s BiselTecla:I > $S/teclas.txt
adb shell input tap 700 900; tecla $ARRIBA; foto r00c-tras-tocar 1
sin_asistente; foto r01-inicio 4
tecla $DER $DER; foto r02-ps2 1.5; tecla $A; foto r03-carpeta 3; tecla $DER $ABAJO; foto r04-abajo 1.5; tecla $R2; foto r04b-letra .1
tecla $A; foto r05-ficha 3; tecla $R1; foto r06-vecino 2; tecla $DER; foto r06b-boton 1; tecla $Y; foto r07-opciones 2; tecla $B $B; foto r08-vuelta 1.5
tecla $SEL; foto r09-rapido 2; tecla $ABAJO $DER; foto r09b-rapido 1; tecla $B
abre_ajuste 0; foto r10-aspecto 3; tecla $B; foto r11-ajustes 2; veces 13 $ABAJO; foto r11b-ajustes-fin 2; veces 13 $ARRIBA; tecla $A $ABAJO $ABAJO $A; foto r12-colores 2; tecla $B; veces 10 $ABAJO; foto r13-fin 1.5; tecla $A; foto r14-pregunta 1.5; tecla $B
abre_ajuste 6; foto r15-apps 3; abre_ajuste 1; veces 5 $ABAJO; tecla $A; foto r16-categorias 2
veces 7 $B; tecla $X; foto r17-sugerir 2; tecla $X; foto r17b-otro 2; tecla $ABAJO $ABAJO $ABAJO $DER; foto r17c-rato 2; veces 7 $B
# PSP: ficha con manual, jugar y volver
tecla $DER $DER $DER $DER $A $A; foto r20-ficha-psp 3; adb shell input keyevent $START; foto r21-abriendo .05; foto r22-jugando 4; tecla 4; sleep 5; foto r23-vuelta 1
tecla $Y; foto r24-opciones 2; veces 7 $ABAJO; foto r24b-mas 1; tecla $B
veces 7 $B; foto r25-inicio-reciente 2; tecla $ABAJO; foto r26-consolas 2; tecla $DER $DER $DER; foto r26b-consolas 1.5; tecla $ARRIBA; foto r26c-arriba 1.5; tecla $Y; foto r27-opciones-reciente 2; tecla $B
tecla $ABAJO; veces 12 $DER; foto r28-android 1.5; tecla $A $A; foto r28b-ficha-android 2; veces 7 $B
# Manual
tecla $R1 $R1 $R1; sleep .5; escribir orbita; foto r29-buscar 1.5; tecla $START $A; sleep 1; tecla $DER $DER; foto r30-botones 1; tecla $A; foto r31-guias 2; tecla $A; foto r32-manual 3; tecla $ABAJO; foto r33-manual-baja 1; tecla $R1; foto r34-manual-pagina 2; tecla $X; foto r35-manual-entera 2; tecla $B $ABAJO; foto r36-guias 1; tecla $A; foto r37-texto 2; tecla $ABAJO $ABAJO $R2; foto r38-texto-grande 2; tecla $B
veces 7 $B; tecla $R1; foto r40-pc 3; tecla $R1; foto r41-apps 2; tecla $Y; foto r42-app 2; tecla $B
abre_ajuste 11; foto r43-tiempo 3
for t in vitrina cartel panoramico tipografico; do abre_ajuste 0; tecla $DER; veces 7 $B; foto "r5-$t" 3; tecla $DER $ABAJO $DER $A; foto "r5-$t-dentro" 3; done
abre_ajuste 0; tecla $DER; tecla $ABAJO $DER; foto r60-claro-aspecto 3; veces 7 $B; foto r61-claro 3; tecla $ABAJO $DER $DER; foto r62-claro-consolas 2; tecla $A; foto r63-claro-carpeta 3; tecla $A; foto r64-claro-ficha 3
abre_ajuste 0; tecla $ABAJO $DER; veces 7 $B
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4
abrir; foto r70-doble 4; D2=$(adb shell dumpsys display | grep -oE 'mDisplayId=[0-9]+' | cut -d= -f2 | sort -n | tail -1); anota "Segunda pantalla: $D2"; tecla $ABAJO $DER $DER; foto r71-doble-consolas 2; tecla $A; foto r72-doble-carpeta 3; tecla $A; foto r73-doble-ficha 3; tecla $SEL; foto r74-doble-rapido 2; tecla $B; abre_ajuste 0; foto r75-doble-aspecto 3
veces 7 $B; tecla $A; foto r76-doble-jugando 5; en2() { adb shell input -d $D2 keyevent "$@"; sleep .4; }; en2 $ABAJO $ABAJO $A; foto r76b-doble-guias 2; en2 $A; foto r76c-doble-manual-jugando 3; en2 $B $B; adb shell input -d 0 keyevent 4; sleep 5; tecla $R1 $R1 $R1; veces 8 $X; escribir orbita; tecla $START $A; sleep 1; tecla $ABAJO $DER $DER; foto r77-doble-ficha-psp 2; tecla $A $A; foto r78-doble-manual 4
adb shell settings put global overlay_display_devices none; sleep 2
fallos 1
