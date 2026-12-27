# Dos servidores Samba con las mismas rutas: se cambia de uno a otro con una copia en marcha.
toca() { # texto
  adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1
  local L; L=$(adb shell cat /sdcard/v.xml | tr '>' '\n' | grep "$P" | grep -iE "text=\"$1\"" | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | head -1)
  [ -n "$L" ] || { anota "No se ve: $1"; return 1; }
  set -- $(echo "$L" | tr -c '0-9\n' ' '); adb shell input tap $((($1+$3)/2)) $((($2+$4)/2)); sleep 1
}
A1=$(cat /tmp/smbA.ip); B1=$(cat /tmp/smbB.ip)
# A 5 MB por segundo da tiempo a cambiar de servidor
sudo nsenter -t "$(docker inspect -f '{{.State.Pid}}' sambaA)" -n tc qdisc add dev eth0 root tbf rate 24mbit burst 64kb latency 400ms || anota 'Sin límite de velocidad'
sin_asistente
abre_ajuste 2; toca 'Copiar de una carpeta de red'; foto i01-biblioteca 1; tecla $A
escribir "$A1/juegos"; foto i02-direccion 1; tecla $START; escribir aldo; tecla $START; escribir clave-1; tecla $START; foto i03-raiz-a 3
toca PSP; tecla $A; foto i04-psp-a 3; toca 'Juego.iso'; tecla $A; foto i05-copiando-a 3
toca 'Cambiar de carpeta de red'; tecla $A; veces 30 $X; escribir "$B1/juegos"; tecla $START; tecla $START; escribir clave-1; tecla $START; foto i06-raiz-b 3
toca PSP; tecla $A; foto i07-psp-b 3; toca 'Juego.iso'; tecla $A; foto i08-pregunta 1; tecla $DER; tecla $A; foto i09-los-dos 2
tecla $B; foto i10-atras 2; tecla $B; foto i11-atras 2
abre_ajuste 2; inicio; tecla $SEL; foto i12-rapido 1; tecla $B
for _ in $(seq 1 40); do sleep 3; [ "$(adb shell "ls $R/psp | grep -c '^Juego.*iso$'" | tr -d '\r')" = 2 ] && break; done
anota "PSP: $(adb shell ls -A $R/psp | tr '\n' ' ')"
h() { adb shell "sha1sum '$R/psp/$1'" | cut -d' ' -f1; }
[ "$(h 'Juego.iso')" = "$(cat /tmp/smbA.sha1)" ] && anota 'La de A: BIEN' || anota 'La de A: MAL'
[ "$(h 'Juego (2).iso')" = "$(cat /tmp/smbB.sha1)" ] && anota 'La de B: BIEN' || anota 'La de B: MAL'
inicio; foto i13-inicio 3
anota "La clave en el registro: $(adb logcat -d | grep -c 'clave-1') (0 es correcto)"
fallos 1
