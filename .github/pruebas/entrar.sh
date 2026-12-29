# Configuración inicial hasta el paso del aspecto, con RomM emparejado desde un "móvil".
# Bisel pregunta al servidor antes de seguir: se espera a lo que sale después, y no un tiempo fijo.
espera() { for _ in $(seq 1 15); do adb exec-out uiautomator dump /dev/tty 2>/dev/null | grep -qF "$1" && return; sleep 1; done; anota "MAL: no sale «$1»"; }
abrir; sleep 3; tecla $B; foto 01-hola 2
tecla $START; foto 02-permiso
adb shell appops set --uid $P MANAGE_EXTERNAL_STORAGE allow
adb shell input keyevent 3; sleep 1; abrir; sleep 10
tecla $START; foto 03-carpetas 2
tecla $START; foto 04-romm
# Una clave mala se explica en un cuadro y se puede volver a intentar
tecla $ABAJO $A; escribir '10.0.2.2:8080'; foto 05-escribir
tecla $START; espera 'Clave o código de RomM'; escribir 'rmm_0000'; foto 06-clave 1; tecla $START; sleep 4; foto 06b-clave-mala 1; tecla $B
# Aprobar desde el móvil: el código que enseña la consola se aprueba en el servidor
tecla $ARRIBA $A; espera 'Dirección de RomM'; tecla $START; for _ in $(seq 1 15); do adb logcat -d -s Bisel:I | grep -qE 'Código [A-Z0-9]{8}' && break; sleep 2; done; foto 06c-aprobar 2
C=$(adb logcat -d -s Bisel:I | grep -oE 'Código [A-Z0-9]{8}' | tail -1 | cut -d' ' -f2)
anota "Código: $C, aprobado: $(api -X POST -d "{\"user_code\":\"$C\",\"approved_scopes\":[\"me.read\",\"me.write\",\"roms.read\",\"platforms.read\",\"assets.read\",\"assets.write\",\"roms.user.read\",\"roms.user.write\"]}" http://localhost:8080/api/auth/device/approve | cut -c1-160)"
sleep 8; foto 07-romm-conectado
tecla $START; foto 08a-instalar 2
tecla $START; foto 08-emuladores
tecla $START; foto 09-aspecto 3
