# PC, Streaming y PS5: juegos exportados, un PC con su lista, los widgets de PXPlay, brillo e intercambio de pantallas.
mkdir -p /tmp/an; openssl req -x509 -newkey rsa:2048 -nodes -keyout /tmp/an/k.pem -out /tmp/an/c.pem -days 30 -subj /CN=sunshine >/dev/null 2>&1
cat > /tmp/an/pc.py <<'PY'
import http.server,ssl,threading,base64,json,socket
U='0A1B2C3D-1111-2222-3333-444455556666'
class I(http.server.BaseHTTPRequestHandler):
    def log_message(s,*a): pass
    def do_GET(s):
        b=f'<?xml version="1.0"?><root status_code="200"><hostname>Torre</hostname><uniqueid>{U}</uniqueid><mac>A0:B1:C2:D3:E4:F5</mac><state>SUNSHINE_SERVER_FREE</state></root>'.encode()
        s.send_response(200); s.send_header('Content-Length',str(len(b))); s.end_headers(); s.wfile.write(b)
class A(http.server.BaseHTTPRequestHandler):
    def log_message(s,*a): pass
    def do_GET(s):
        ok=s.headers.get('Authorization')=='Basic '+base64.b64encode(b'ana:clave-1').decode()
        b=json.dumps({'apps':[{'name':'Desktop'},{'name':'Hades','id':'111','uuid':'aa-1'},{'name':'Portal 2','id':'222'},{'name':'Celeste'},{'name':'Sleep PC','cmd':'x'}]}).encode() if ok else b'{}'
        s.send_response(200 if ok else 401); s.send_header('Content-Length',str(len(b))); s.end_headers(); s.wfile.write(b)
def ps5():
    k=socket.socket(socket.AF_INET,socket.SOCK_DGRAM); k.bind(('0.0.0.0',9302))
    while True:
        d,a=k.recvfrom(1024); k.sendto(b'HTTP/1.1 200 Ok\nhost-id:AABBCC\nhost-type:PS5\nhost-name:Salon\nrunning-app-name:ASTRO BOT\nrunning-app-titleid:PPSA21564\n',a)
threading.Thread(target=ps5,daemon=True).start()
threading.Thread(target=http.server.ThreadingHTTPServer(('0.0.0.0',47989),I).serve_forever,daemon=True).start()
w=http.server.ThreadingHTTPServer(('0.0.0.0',47990),A); c=ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER); c.load_cert_chain('/tmp/an/c.pem','/tmp/an/k.pem'); w.socket=c.wrap_socket(w.socket,server_side=True); w.serve_forever()
PY
python3 /tmp/an/pc.py >/dev/null 2>&1 </dev/null & AN=$!; sleep 1
adb shell "mkdir -p /sdcard/Documents/GameNative/juegos /sdcard/Documents/droiddeck; cd /sdcard/Documents/GameNative/juegos; printf 1145350 > 'Hades II.steam'; printf 367520 > 'Hollow Knight.steam'; cd ../../droiddeck; printf 504230 > 'Celeste.steam'; printf 18446744073709551615 > 'Mi juego.steam'"
# Dentro de la carpeta de ROMs ya elegida, pero en una que no se llama como ninguna consola: también tienen que salir.
adb shell "mkdir -p $R/Frontend $R/Lanzador; printf 590380 > '$R/Frontend/Into the Breach.steam'; printf '[host_uuid] 9F1B2C3D-1111-2222-3333-444455556666\n[host_name] Otro\n[app_name] Braid\n[app_id] 333\n' > $R/Lanzador/Braid.art"
falso() { adb logcat -d -s FALSO:I | sed 's/.*FALSO *: //' | tail -${1:-9} | tr '\n' ';'; adb logcat -c; }
sin_asistente; sleep 6
seccion() { inicio; for _ in $(seq 1 $1); do tecla $R1; done; sleep .8; }
seccion 1; foto p01-pc 2; tecla $ABAJO; foto p02-pc-anadir 1; tecla $A; sleep 25; foto p03-pc-encontrados 2; tecla $ARRIBA; foto p04-pc-juego 3; tecla $A; foto p05-pc-ficha 3; adb logcat -c; tecla $A; sleep 6; anota "PC: $(falso)"; abrir; sleep 2
adb shell am force-stop com.droiddeck.launcher; seccion 1; tecla $ARRIBA; veces 6 $DER; foto p06-pc-otro 2; adb logcat -c; jugar; sleep 6; anota "PC, otro: $(falso)"; abrir; sleep 2
seccion 2; foto p10-streaming 2; tecla $DER; tecla $A; sleep 16; foto p11-pc-hallado 1; tecla $DER; tecla $A; sleep 1; escribir ana; tecla $START; sleep 1; escribir 'clave-1'; tecla $START; sleep 10; foto p12-streaming-juegos 3; tecla $ARRIBA; foto p13-streaming-juego 3
anota "Archivos: $(adb shell ls $R/streaming | tr '\n' ' ')"; adb logcat -c; jugar; sleep 6; anota "Streaming: $(falso 11)"; abrir; sleep 2
seccion 2; tecla $ARRIBA $ARRIBA; tecla $ABAJO; tecla $IZQ $IZQ $IZQ; foto p14-equipo 2; adb logcat -c; tecla $A; sleep 4; foto p14b-abierto 1; anota "Abrir PC: $(falso)"; abrir; sleep 1; seccion 2; tecla $ARRIBA $ARRIBA; tecla $ABAJO; tecla $IZQ $IZQ $IZQ; tecla $Y; foto p15-equipo-opciones 1.5
# Accesos directos de Nightjar e imagen de la casilla
adb shell cmd package set-home-activity $P/com.bisel.launcher.PrincipalActivity; adb logcat -c; adb shell am start -n com.butterpollo.client/com.bisel.falso.FalsaActivity --es acceso 0A1B2C3D-1111-2222-3333-444455556666; sleep 7; foto p16-acceso 1; anota "Acceso: $(adb logcat -d -s FALSO:I | grep -o 'acceso pedido.*' | tail -1) $(adb shell ls $R/streaming | tr '\n' ' ')"
abrir; seccion 2; tecla $ARRIBA $ARRIBA; tecla $ABAJO; tecla $IZQ $IZQ $IZQ; tecla $DER; foto p17-traer 1.5; tecla $A; sleep 9; foto p18-traidos 1.5; anota "Traídos: $(adb shell ls $R/streaming | tr '\n' ' ')"
seccion 2; tecla $ARRIBA $ARRIBA; tecla $ABAJO; tecla $IZQ $IZQ $IZQ $DER; tecla $A; sleep 8; foto p18b-formas 1
seccion 2; tecla $ARRIBA $ARRIBA; tecla $ABAJO; tecla $IZQ $IZQ $IZQ; tecla $Y; tecla $ABAJO $ABAJO; foto p19-imagen 1; tecla $A; sleep 9; foto p19b-imagenes 1; tecla $ABAJO; tecla $A; sleep 5; foto p19c-elegida 1; seccion 2; tecla $ARRIBA $ARRIBA; tecla $ABAJO; tecla $IZQ $IZQ $IZQ; foto p19d-casilla 3
# PS5
seccion 3; foto p20-ps5 2; abre_ajuste 8; tecla $DER; foto p20b-ajustes 1; veces 2 $ABAJO; tecla $A; foto p21-ps5-ajustes 1.5; veces 8 $ABAJO; tecla $A; sleep 1; escribir 'Salon'; tecla $START; sleep 1; escribir '10.0.2.2'; tecla $START; sleep 2; seccion 3; sleep 3; foto p22-ps5-jugando 2
tecla $ABAJO $ABAJO $ARRIBA $IZQ $IZQ $IZQ $DER; foto p22b 1; tecla $A; foto p23-widgets 2; tecla $A; sleep 3; foto p24-permiso 1; adb shell appwidget grantbind --package $P --user 0; tecla $B; sleep 1; seccion 3; tecla $IZQ $IZQ $IZQ $DER; tecla $A; sleep 1; tecla $A; sleep 4; foto p25-nombre 1; tecla $START; sleep 12; seccion 3; foto p26-ps5-juego 3
tecla $ARRIBA; adb logcat -c; jugar; sleep 6; anota "Widget: $(falso)"; abrir; sleep 2; seccion 3; tecla $Y; foto p27-opciones 1; veces 12 $ABAJO; tecla $ARRIBA; foto p27b-opciones 1; tecla $A; foto p28-widget 2; tecla $ABAJO; tecla $DER; foto p29-otra-parte 1; tecla $ARRIBA; adb logcat -c; tecla $A; sleep 6; anota "Widget, otra parte: $(falso)"; abrir; sleep 2
# Menú rápido y pantallas
adb shell appops set $P WRITE_SETTINGS allow; inicio; tecla $START; foto p30-rapido 1; tecla $ABAJO; tecla $IZQ $IZQ $IZQ; foto p31-brillo 1; anota "Brillo: $(adb shell settings get system screen_brightness)"; tecla $B
adb shell settings put global overlay_display_devices "1240x1080/320"; sleep 4; abrir; sleep 3; inicio; foto p40-doble 2; tecla $START; foto p41-doble-rapido 1.5; veces 3 $ABAJO; tecla $IZQ $IZQ; foto p42-brillo-abajo 1; tecla $B
tecla $SEL; foto p44-cambiadas 2; tecla $SEL; foto p45-vuelta 2
seccion 2; tecla $ABAJO; foto p46-doble-streaming 3; seccion 3; foto p47-doble-ps5 3
tam() { abre_ajuste 0; veces 3 $ABAJO; tecla $A; veces $1 $IZQ; foto p50-tamano-$1 1.5; tecla $ABAJO; veces $1 $IZQ; inicio; foto p51-inicio-$1 3; tecla $ABAJO; tecla $A; foto p52-carpeta-$1 3; tecla $B; }
tam 5
adb shell settings put global overlay_display_devices none; sleep 4; abrir; sleep 2; inicio; foto p53-una 3
kill $AN; adb shell settings put global overlay_display_devices none; fallos 1; anota "Cierres: $(grep -c 'Process: com.bisel' $S/fallos-pc-1.txt)"
