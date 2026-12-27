# UX-02, UX-05 y UX-09 en vídeo y en fotos: Start corto y largo, B en un inicio vacío y PC sin comprobar.
eval "$(sed -n '/^F=/p; /^pon()/,/^}/p' .github/pruebas/diseno.sh)"
eval "$(sed -n '/^graba()/p; /^guarda()/p' .github/pruebas/movimiento.sh)"
for x in animator_duration_scale window_animation_scale transition_animation_scale; do adb shell settings put global $x 1; done
sin_asistente
for _ in 1 2 3; do pon '{"asistenteHecho":true}'; adb shell cat $F | grep -qE 'asistenteHecho[^,]*true' && break; done
vivo() { anota "$1: vivo=$(adb shell pidof $P | tr -d '\r') delante=$(adb shell dumpsys activity activities | grep -m1 -E 'topResumedActivity' | grep -oE '[a-z.]+/[A-Za-z.]+')"; }
inicio; veces 4 $DER; tecla $A; sleep 3; foto s0-lista 1
graba s1-corto 7; tecla $START; sleep 1.5; tecla $B; guarda s1-corto; vivo "Start corto abre y cierra el menú"
graba s2-largo 9; jugar; guarda s2-largo; vivo "Start largo juega"
adb shell input -d 0 keyevent 4; sleep 4; foto s3-vuelta 1; vivo "Al volver"
pon '{"raices":["/sdcard/NoExiste"],"ocultas":["android"]}'; sleep 3; inicio; foto s4-vacio 3; tecla $B; tecla $B; tecla $B; foto s5-vacio-b 1; vivo "B tres veces en el inicio vacío"
tecla $A; foto s6-vacio-a 2; tecla $B; foto s7-vacio-vuelta 1
fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-$PARTE-1.txt) (0 es correcto)"
